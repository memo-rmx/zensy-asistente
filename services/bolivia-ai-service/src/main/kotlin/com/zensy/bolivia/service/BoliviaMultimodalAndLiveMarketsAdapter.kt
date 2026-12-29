package com.zensy.bolivia.service

import com.zensy.bolivia.comparator.BoliviaTransparentComparatorAndAssistedCartEngine
import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.UserId
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

// ============================================================================
// Front 1: Zero-Retention Multimodal Vision OCR (KB-10) & Voice Transcription (REQ-B58)
// Powered by OpenAI (`store: false`, 0 LLM arithmetic, mandatory safe abstention)
// ============================================================================

@Serializable
data class MultimodalReceiptOcrResponseDto(
    val accepted: Boolean,
    val abstainedReasonEs: String? = null,
    val merchantName: String = "",
    val nitEmisor: String = "",
    val numeroFactura: String = "",
    val amountMinor: Long? = null,
    val issuedDateIso: String = "",
    val isHomeUtility: Boolean = false,
    val confidenceBps: Int = 0,
    val docKind: String = "INCOMPLETE_RECEIPT",
    val modelUsed: String = "deterministic-abstain",
    val autonomyTier: String = "A1",
    val trainingEligible: Boolean = false,
)

@Serializable
data class MultimodalVoiceDraftResponseDto(
    val accepted: Boolean,
    val transcriptEsBo: String = "",
    val draft: VoiceExpenseDraftResult? = null,
    val modelUsed: String = "deterministic-voice",
    val errorEs: String? = null,
)

class OpenAiZeroRetentionMultimodalAdapter(
    private val apiKey: String = System.getenv("OPENAI_API_KEY")?.trim().orEmpty(),
    private val responsesUrl: String =
        System.getenv("BOLIVIA_OPENAI_RESPONSES_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.openai.com/v1/responses",
    private val transcriptionsUrl: String =
        System.getenv("BOLIVIA_OPENAI_TRANSCRIPTIONS_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.openai.com/v1/audio/transcriptions",
    private val primaryVisionModel: String =
        System.getenv("BOLIVIA_OPENAI_VISION_MODEL")?.trim()?.ifEmpty { null } ?: "gpt-4o-mini",
    private val fallbackVisionModel: String = "gpt-5-mini",
    private val primaryAudioModel: String =
        System.getenv("BOLIVIA_OPENAI_AUDIO_MODEL")?.trim()?.ifEmpty { null }
            ?: "gpt-4o-mini-transcribe",
) {
  companion object {
    private const val MAX_IMAGE_BYTES = 4_000_000
    private const val MAX_AUDIO_BYTES = 3_000_000
    private val DATA_URL_RE =
        Regex(
            "^data:(image/(?:jpeg|png|webp));base64,([A-Za-z0-9+/=\\r\\n]+)$",
            RegexOption.IGNORE_CASE)
    private val ALLOWED_AUDIO_MIMES =
        mapOf(
            "audio/webm" to "nota.webm",
            "audio/mp4" to "nota.m4a",
            "audio/x-m4a" to "nota.m4a",
            "audio/ogg" to "nota.ogg",
            "audio/wav" to "nota.wav",
            "audio/mpeg" to "nota.mp3",
        )
    private val ISO_DATE_RE = Regex("^20\\d{2}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\\d|3[01])$")
    private val DIGITS_ONLY_RE = Regex("^\\d{4,16}$")
  }

  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(4))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()
  }
  private val seenReceiptDigests = ConcurrentHashMap.newKeySet<String>()
  // Stage-B P1: cap concurrent blocking OpenAI HTTP calls so QR/pay traffic on the HTTP pool is
  // never starved
  private val openaiConcurrencyCap = Semaphore(4)

  fun isConfigured(): Boolean = apiKey.isNotEmpty()

  private fun isAllowedEndpoint(url: String): Boolean {
    val uri = runCatching { URI.create(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    if (uri.scheme == "https" && host == "api.openai.com" && (uri.port == -1 || uri.port == 443)) {
      return true
    }
    return System.getenv("K_SERVICE").isNullOrBlank() && uri.scheme == "http" && host == "127.0.0.1"
  }

  private fun matchesImageMagicBytes(mime: String, bytes: ByteArray): Boolean {
    if (bytes.size < 12) return false
    return when (mime) {
      "image/jpeg" ->
          (bytes[0].toInt() and 0xFF) == 0xFF &&
              (bytes[1].toInt() and 0xFF) == 0xD8 &&
              (bytes[2].toInt() and 0xFF) == 0xFF
      "image/png" ->
          (bytes[0].toInt() and 0xFF) == 0x89 &&
              bytes[1] == 0x50.toByte() &&
              bytes[2] == 0x4E.toByte() &&
              bytes[3] == 0x47.toByte()
      "image/webp" ->
          bytes[0] == 'R'.code.toByte() &&
              bytes[1] == 'I'.code.toByte() &&
              bytes[2] == 'F'.code.toByte() &&
              bytes[3] == 'F'.code.toByte() &&
              bytes[8] == 'W'.code.toByte() &&
              bytes[9] == 'E'.code.toByte() &&
              bytes[10] == 'B'.code.toByte() &&
              bytes[11] == 'P'.code.toByte()
      else -> false
    }
  }

  private fun matchesAudioMagicBytes(mime: String, bytes: ByteArray): Boolean {
    if (bytes.size < 12) return false
    return when (mime) {
      "audio/webm" ->
          (bytes[0].toInt() and 0xFF) == 0x1A &&
              (bytes[1].toInt() and 0xFF) == 0x45 &&
              (bytes[2].toInt() and 0xFF) == 0xDF &&
              (bytes[3].toInt() and 0xFF) == 0xA3
      "audio/ogg" ->
          bytes[0] == 'O'.code.toByte() &&
              bytes[1] == 'g'.code.toByte() &&
              bytes[2] == 'g'.code.toByte() &&
              bytes[3] == 'S'.code.toByte()
      "audio/wav" ->
          bytes[0] == 'R'.code.toByte() &&
              bytes[1] == 'I'.code.toByte() &&
              bytes[2] == 'F'.code.toByte() &&
              bytes[3] == 'F'.code.toByte() &&
              bytes[8] == 'W'.code.toByte() &&
              bytes[9] == 'A'.code.toByte() &&
              bytes[10] == 'V'.code.toByte() &&
              bytes[11] == 'E'.code.toByte()
      "audio/mp4",
      "audio/x-m4a" ->
          bytes[4] == 'f'.code.toByte() &&
              bytes[5] == 't'.code.toByte() &&
              bytes[6] == 'y'.code.toByte() &&
              bytes[7] == 'p'.code.toByte()
      "audio/mpeg" ->
          (bytes[0] == 'I'.code.toByte() &&
              bytes[1] == 'D'.code.toByte() &&
              bytes[2] == '3'.code.toByte()) ||
              ((bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xE0) == 0xE0)
      else -> false
    }
  }

  private fun parseDecimalBsToMinor(raw: String?): Long? {
    val trimmed = raw?.trim() ?: return null
    // Reject USD / foreign currency tokens explicitly (Stage-A P0)
    if (Regex("(\\\$us|\\busd\\b|d[oó]lar|us\\$|eur|€)", RegexOption.IGNORE_CASE)
        .containsMatchIn(trimmed)) {
      return null
    }
    val clean =
        trimmed
            .replace("Bs.", "", ignoreCase = true)
            .replace("Bs", "", ignoreCase = true)
            .replace("BOB", "", ignoreCase = true)
            .replace(" ", "")
            .let { s ->
              // Handle Bolivian thousand/decimal formats like "1.250,50" vs "142.50" vs "85"
              when {
                s.contains('.') && s.contains(',') && s.lastIndexOf(',') > s.lastIndexOf('.') ->
                    s.replace(".", "").replace(",", ".")
                s.contains(',') && !s.contains('.') -> s.replace(",", ".")
                else -> s.replace(",", "")
              }
            }
    if (!Regex("^\\d{1,7}(?:\\.\\d{1,2})?$").matches(clean)) return null
    return runCatching {
          val bd = BigDecimal(clean).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_EVEN)
          val v = bd.longValueExact()
          if (v in 1L..50_000_000L) v else null
        }
        .getOrNull()
  }

  fun extractReceiptFromImageDataUrl(
      userId: UserId,
      imageDataUrl: String,
      hintEs: String = "",
  ): MultimodalReceiptOcrResponseDto {
    val trimmed = imageDataUrl.trim()
    val match =
        DATA_URL_RE.matchEntire(trimmed)
            ?: return MultimodalReceiptOcrResponseDto(
                accepted = false,
                abstainedReasonEs =
                    "Formato de imagen no admitido. Sube una foto JPG, PNG o WebP clara del recibo o factura.",
            )
    val mime = match.groupValues[1].lowercase()
    val b64Clean = match.groupValues[2].replace("\r", "").replace("\n", "")
    val decoded =
        runCatching { Base64.getDecoder().decode(b64Clean) }.getOrNull()
            ?: return MultimodalReceiptOcrResponseDto(
                accepted = false,
                abstainedReasonEs = "Imagen dañada o ilegible.",
            )
    if (decoded.size !in 64..MAX_IMAGE_BYTES) {
      return MultimodalReceiptOcrResponseDto(
          accepted = false,
          abstainedReasonEs = "La imagen supera el límite de 4 MB o está vacía.",
      )
    }
    if (!matchesImageMagicBytes(mime, decoded)) {
      return MultimodalReceiptOcrResponseDto(
          accepted = false,
          abstainedReasonEs =
              "El archivo no coincide con una foto JPG, PNG o WebP válida (firma binaria rechazada).",
      )
    }

    if (apiKey.isEmpty() || !isAllowedEndpoint(responsesUrl)) {
      return MultimodalReceiptOcrResponseDto(
          accepted = false,
          abstainedReasonEs =
              "El lector visual OpenAI no está activo en este entorno. Puedes ingresar o pegar el XML/QR manualmente.",
      )
    }

    val safeHint = UntrustedTextSanitizer.sanitizeForDisplay(hintEs).take(120)
    val cleanDataUrl = "data:$mime;base64,$b64Clean"
    val instruction =
        "Eres un extractor literal de facturas y recibos de Bolivia (SIAT, CRE, DELAPAZ, SAGUAPAC, ELFEC, comercios). " +
            "Analiza la imagen y responde ÚNICAMENTE con un objeto JSON válido sin markdown ni explicaciones: " +
            """{"abstain":false,"abstainReason":"","multipleAmountsDetected":false,"merchantName":"","nitEmisor":"","numeroFactura":"","totalRawText":"","totalBs":"","issuedDateIso":"YYYY-MM-DD","isHomeUtility":false,"confidenceBps":9200} """ +
            "Reglas estrictas: " +
            "1) Si la foto está borrosa, no es recibo/factura o hay múltiples totales contradictorios sin un importe final inequívoco, pon abstain=true, multipleAmountsDetected=true y confidenceBps<7000. " +
            "2) Nunca inventes NIT, número ni monto ni hagas sumas/restas. " +
            "3) totalRawText debe copiar LITERALMENTE el texto del importe total impreso (ej. 'Bs 142.50' o '1.250,50'). totalBs copia el mismo valor sin cálculos. " +
            "4) Si la moneda está en dólares (USD / \$us), pon abstain=true. " +
            "5) Si es aviso o factura de luz/agua domiciliaria (CRE, DELAPAZ, ELFEC, SAGUAPAC, EPSAS, SEMAPA), pon isHomeUtility=true. " +
            if (safeHint.isNotEmpty()) "Contexto usuario: $safeHint" else ""

    val candidateModels = listOf(primaryVisionModel, fallbackVisionModel).distinct()
    var rawTextOutput: String? = null
    var usedModel = primaryVisionModel

    if (!openaiConcurrencyCap.tryAcquire(2, TimeUnit.SECONDS)) {
      return MultimodalReceiptOcrResponseDto(
          accepted = false,
          abstainedReasonEs =
              "El lector visual está atendiendo varias solicitudes a la vez. Intenta de nuevo en unos segundos.",
      )
    }
    try {
      for ((idx, model) in candidateModels.withIndex()) {
        val payloadObj =
            kotlinx.serialization.json.buildJsonObject {
              put("model", model)
              put("store", false)
              putJsonArray("input") {
                add(
                    kotlinx.serialization.json.buildJsonObject {
                      put("role", "user")
                      putJsonArray("content") {
                        add(
                            kotlinx.serialization.json.buildJsonObject {
                              put("type", "input_text")
                              put("text", instruction)
                            })
                        add(
                            kotlinx.serialization.json.buildJsonObject {
                              put("type", "input_image")
                              put("image_url", cleanDataUrl)
                            })
                      }
                    })
              }
            }
        val bodyStr = json.encodeToString(payloadObj)
        var retryable = false
        val attempt =
            try {
              val req =
                  HttpRequest.newBuilder(URI.create(responsesUrl))
                      .timeout(Duration.ofSeconds(10))
                      .header("Authorization", "Bearer $apiKey")
                      .header("Content-Type", "application/json")
                      .POST(HttpRequest.BodyPublishers.ofString(bodyStr, StandardCharsets.UTF_8))
                      .build()
              val resp =
                  httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
              if (resp.statusCode() in 200..299) {
                extractOpenAiResponseText(resp.body())
              } else {
                // Stage-B P1/P2: fallback only on transient 5xx/429, never duplicate cost on 4xx
                retryable = resp.statusCode() >= 500 || resp.statusCode() == 429
                null
              }
            } catch (_: Exception) {
              retryable = true
              null
            }
        if (!attempt.isNullOrBlank()) {
          rawTextOutput = attempt
          usedModel = model
          break
        }
        if (!retryable && idx == 0) break
      }
    } finally {
      openaiConcurrencyCap.release()
    }

    if (rawTextOutput.isNullOrBlank()) {
      return MultimodalReceiptOcrResponseDto(
          accepted = false,
          abstainedReasonEs =
              "No pudimos procesar la imagen con el lector visual en este momento. Intenta con mejor luz o pega los datos.",
      )
    }

    val jsonSlice = extractJsonObjectFromReply(rawTextOutput)
    val parsed =
        jsonSlice?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }
            ?: return MultimodalReceiptOcrResponseDto(
                accepted = false,
                abstainedReasonEs =
                    "No se pudo interpretar una estructura clara en la foto. Toma otra captura enfocada.",
                modelUsed = "openai:$usedModel(store=false)",
            )

    val abstain = parsed["abstain"]?.jsonPrimitive?.booleanOrNull ?: false
    val multiAmounts = parsed["multipleAmountsDetected"]?.jsonPrimitive?.booleanOrNull ?: false
    val confidence = (parsed["confidenceBps"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 10_000)
    val literalTotal =
        parsed["totalRawText"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: parsed["totalBs"]?.jsonPrimitive?.contentOrNull
    val totalMinor = parseDecimalBsToMinor(literalTotal)
    if (abstain || multiAmounts || confidence < 7_500 || totalMinor == null) {
      val reason =
          UntrustedTextSanitizer.sanitizeForDisplay(
                  parsed["abstainReason"]?.jsonPrimitive?.contentOrNull.orEmpty())
              .ifBlank {
                "La imagen no muestra un único monto en bolivianos legible con suficiente claridad (abstención segura)."
              }
      return MultimodalReceiptOcrResponseDto(
          accepted = false,
          abstainedReasonEs = reason,
          confidenceBps = confidence,
          modelUsed = "openai:$usedModel(store=false)",
      )
    }

    val merchant =
        UntrustedTextSanitizer.sanitizeForDisplay(
                parsed["merchantName"]?.jsonPrimitive?.contentOrNull.orEmpty())
            .take(80)
            .ifBlank { "Comercio / Recibo Bolivia" }
    val rawNit =
        parsed["nitEmisor"]?.jsonPrimitive?.contentOrNull?.replace(Regex("\\D"), "").orEmpty()
    val nit = if (DIGITS_ONLY_RE.matches(rawNit)) rawNit else ""
    val nro =
        UntrustedTextSanitizer.sanitizeForDisplay(
                parsed["numeroFactura"]?.jsonPrimitive?.contentOrNull.orEmpty())
            .replace(Regex("[^A-Za-z0-9\\-]"), "")
            .take(24)
    val rawDate = parsed["issuedDateIso"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    val dateIso =
        if (ISO_DATE_RE.matches(rawDate)) rawDate
        else LocalDate.now(ZoneId.of("America/La_Paz")).toString()
    val isUtility =
        parsed["isHomeUtility"]?.jsonPrimitive?.booleanOrNull == true ||
            Regex("\\b(?:CRE|DELAPAZ|ELFEC|SAGUAPAC|EPSAS|SEMAPA)\\b", RegexOption.IGNORE_CASE)
                .containsMatchIn(merchant)

    val dedupeKey =
        Sha256Hex.of(
            "${userId.value}|$nit|$nro|$totalMinor|$dateIso|${Sha256Hex.of(b64Clean).take(12)}")
    if (seenReceiptDigests.size >= 512) seenReceiptDigests.clear()
    if (!seenReceiptDigests.add(dedupeKey)) {
      return MultimodalReceiptOcrResponseDto(
          accepted = false,
          abstainedReasonEs = "Este recibo ya fue leído hace un momento (evitamos duplicarlo).",
          merchantName = merchant,
          nitEmisor = nit,
          numeroFactura = nro,
          amountMinor = totalMinor,
          issuedDateIso = dateIso,
          isHomeUtility = isUtility,
          confidenceBps = confidence,
          docKind = "DUPLICATE_RECEIPT_DRAFT",
          modelUsed = "openai:$usedModel(store=false)",
      )
    }

    return MultimodalReceiptOcrResponseDto(
        accepted = true,
        merchantName = merchant,
        nitEmisor = nit,
        numeroFactura = nro,
        amountMinor = totalMinor,
        issuedDateIso = dateIso,
        isHomeUtility = isUtility,
        confidenceBps = confidence,
        docKind = if (isUtility) "UTILITY_HOME_OCR_DRAFT_A1" else "MERCHANT_EXTERNAL_QR_DRAFT_A1",
        modelUsed = "openai:$usedModel(store=false)",
        autonomyTier = "A1",
        trainingEligible = false,
    )
  }

  fun transcribeShortVoiceNoteEsBo(
      audioBase64: String,
      mimeType: String,
      voiceEngine: PrivateVoiceExpenseDraftEngine,
  ): MultimodalVoiceDraftResponseDto {
    val baseMime = mimeType.substringBefore(';').trim().lowercase()
    val filename =
        ALLOWED_AUDIO_MIMES[baseMime]
            ?: return MultimodalVoiceDraftResponseDto(
                accepted = false,
                errorEs =
                    "Formato de audio no admitido ($baseMime). Usa micrófono WebM, MP4/M4A, OGG o WAV.",
            )
    val b64Clean =
        audioBase64
            .substringAfter("base64,", audioBase64)
            .replace("\r", "")
            .replace("\n", "")
            .trim()
    val audioBytes =
        runCatching { Base64.getDecoder().decode(b64Clean) }.getOrNull()
            ?: return MultimodalVoiceDraftResponseDto(
                accepted = false,
                errorEs = "Audio inválido o corrupto.",
            )
    if (audioBytes.size !in 100..MAX_AUDIO_BYTES) {
      return MultimodalVoiceDraftResponseDto(
          accepted = false,
          errorEs = "La nota de voz debe pesar entre 100 B y 3 MB.",
      )
    }
    if (!matchesAudioMagicBytes(baseMime, audioBytes)) {
      return MultimodalVoiceDraftResponseDto(
          accepted = false,
          errorEs = "El archivo de audio no tiene una cabecera válida para $baseMime.",
      )
    }
    if (apiKey.isEmpty() || !isAllowedEndpoint(transcriptionsUrl)) {
      return MultimodalVoiceDraftResponseDto(
          accepted = false,
          errorEs = "La transcripción de voz OpenAI no está configurada en este entorno.",
      )
    }

    val models = listOf(primaryAudioModel, "whisper-1").distinct()
    var transcript: String? = null
    var usedModel = primaryAudioModel

    if (!openaiConcurrencyCap.tryAcquire(2, TimeUnit.SECONDS)) {
      return MultimodalVoiceDraftResponseDto(
          accepted = false,
          errorEs = "El servicio de dictado está ocupado por unos segundos. Intenta nuevamente.",
      )
    }
    try {
      for ((idx, model) in models.withIndex()) {
        val boundary = "----ZensyBoAudio${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val bodyBytes = buildMultipartAudio(boundary, model, filename, baseMime, audioBytes)
        var retryableFailure = false
        val attempt =
            try {
              val req =
                  HttpRequest.newBuilder(URI.create(transcriptionsUrl))
                      .timeout(Duration.ofSeconds(10))
                      .header("Authorization", "Bearer $apiKey")
                      .header("Content-Type", "multipart/form-data; boundary=$boundary")
                      .POST(HttpRequest.BodyPublishers.ofByteArray(bodyBytes))
                      .build()
              val resp =
                  httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
              if (resp.statusCode() in 200..299) {
                json
                    .parseToJsonElement(resp.body())
                    .jsonObject["text"]
                    ?.jsonPrimitive
                    ?.contentOrNull
              } else {
                // Stage-A P1: only fallback to whisper-1 on 5xx/429 transient errors, never on 4xx
                retryableFailure = resp.statusCode() >= 500 || resp.statusCode() == 429
                null
              }
            } catch (_: Exception) {
              retryableFailure = true
              null
            }
        if (!attempt.isNullOrBlank()) {
          transcript = UntrustedTextSanitizer.sanitizeForDisplay(attempt).trim().take(240)
          usedModel = model
          break
        }
        if (!retryableFailure && idx == 0) break
      }
    } finally {
      openaiConcurrencyCap.release()
    }

    if (transcript.isNullOrBlank()) {
      return MultimodalVoiceDraftResponseDto(
          accepted = false,
          errorEs =
              "No pudimos escuchar palabras claras en el audio. Intenta dictar de nuevo más cerca del micrófono.",
      )
    }

    val draft = voiceEngine.parseShortVoiceTranscript(transcript)
    return MultimodalVoiceDraftResponseDto(
        accepted = draft.acceptedAsEditableDraft,
        transcriptEsBo = transcript,
        draft = draft,
        modelUsed = "openai:$usedModel(language=es)",
        errorEs = if (draft.acceptedAsEditableDraft) null else draft.sanitizedSummaryEs,
    )
  }

  private fun buildMultipartAudio(
      boundary: String,
      model: String,
      filename: String,
      mimeType: String,
      audioBytes: ByteArray,
  ): ByteArray {
    val out = ByteArrayOutputStream()
    fun writeStr(s: String) = out.write(s.toByteArray(StandardCharsets.UTF_8))
    writeStr("--$boundary\r\n")
    writeStr("Content-Disposition: form-data; name=\"model\"\r\n\r\n$model\r\n")
    writeStr("--$boundary\r\n")
    writeStr("Content-Disposition: form-data; name=\"language\"\r\n\r\nes\r\n")
    writeStr("--$boundary\r\n")
    writeStr(
        "Content-Disposition: form-data; name=\"prompt\"\r\n\r\n" +
            "trufi, micro, pasanaku, bolivianos, Bs, Farmacorp, Farmacias Chávez, SAGUAPAC, CRE, DELAPAZ, ELFEC\r\n")
    writeStr("--$boundary\r\n")
    writeStr("Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\n")
    writeStr("Content-Type: $mimeType\r\n\r\n")
    out.write(audioBytes)
    writeStr("\r\n--$boundary--\r\n")
    return out.toByteArray()
  }

  private fun extractOpenAiResponseText(rawBody: String): String? {
    val root =
        runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull() ?: return null
    val direct = root["output_text"]?.jsonPrimitive?.contentOrNull
    if (!direct.isNullOrBlank()) return direct
    val outputArr = root["output"] as? JsonArray ?: return null
    val parts = mutableListOf<String>()
    for (item in outputArr) {
      val obj = item as? JsonObject ?: continue
      val content = obj["content"] as? JsonArray ?: continue
      for (c in content) {
        val cObj = c as? JsonObject ?: continue
        val t = cObj["text"]?.jsonPrimitive?.contentOrNull
        if (!t.isNullOrBlank()) parts.add(t)
      }
    }
    return parts.joinToString("\n").ifBlank { null }
  }

  private fun extractJsonObjectFromReply(reply: String): String? {
    val start = reply.indexOf('{')
    val end = reply.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return reply.substring(start, end + 1)
  }
}

// ============================================================================
// Front 3: Polite Live Electro (Dismac + Tienda Amiga Magento GraphQL) &
// Live Supermarket (Fidalga Shopify) Comparators (`SB-11`, 30m cache, <= 512 KB)
// ============================================================================

@Serializable
data class LiveElectroOfferDto(
    val merchantId: String,
    val merchantDisplayName: String,
    val sku: String,
    val sanitizedTitle: String,
    val cashPriceMinor: Long,
    val deliveryFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val sampleInstallmentsCount: Int,
    val sampleMonthlyInstallmentMinor: Long,
    val sampleImplicitTeaBps: Int,
    val financingNoteEs: String,
    val dataSourceBadgeEs: String,
    val officialProductUrl: String,
)

@Serializable
data class ElectroMultiStoreComparisonDto(
    val query: String,
    val city: BoliviaCityCode,
    val cacheHit: Boolean,
    val dismacOffers: List<LiveElectroOfferDto>,
    val tiendaAmigaOffers: List<LiveElectroOfferDto>,
    val referenceOffers: List<LiveElectroOfferDto>,
    val politenessNoticeEs: String,
)

@Serializable
data class LiveSupermarketOfferDto(
    val merchantId: String,
    val merchantDisplayName: String,
    val sku: String,
    val sanitizedTitle: String,
    val unitPriceMinor: Long,
    val deliveryFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val available: Boolean,
    val dataSourceBadgeEs: String,
    val officialProductUrl: String,
    val pricePublicOnWeb: Boolean = true,
    val normalizedUnitPriceMinor: Long? = null,
    val normalizedUnitLabelEs: String = "",
    val formatSavingBadgeEs: String = "",
    val branchLabelEs: String = "",
    val cartPermalinkUrl: String? = null,
    val whatsappOrderUrl: String? = null,
    val volumeConfirmedOnWeb: Boolean = true,
)

@Serializable
data class SupermarketComparisonDto(
    val query: String,
    val city: BoliviaCityCode,
    val cacheHit: Boolean,
    val fidalgaOffers: List<LiveSupermarketOfferDto>,
    val referenceChainOffers: List<LiveSupermarketOfferDto>,
    val politenessNoticeEs: String,
    val hipermaxiOffers: List<LiveSupermarketOfferDto> = emptyList(),
    val icNorteOffers: List<LiveSupermarketOfferDto> = emptyList(),
    val amarketOffers: List<LiveSupermarketOfferDto> = emptyList(),
    val pedidosYaMarketOffers: List<LiveSupermarketOfferDto> = emptyList(),
)

@Serializable
data class LiveLifestyleExternalOfferDto(
    val merchantId: String, // cosmet | multicenter | casaideas | dismac
    val merchantDisplayName: String,
    val sku: String,
    val sanitizedTitle: String,
    val priceMinor: Long,
    val deliveryFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val attributesBadgeEs: String,
    val dataSourceBadgeEs: String,
    val officialProductUrl: String,
)

class PoliteBoliviaMultiMarketComparator(
    private val enableLiveMarkets: Boolean =
        System.getenv("BOLIVIA_ENABLE_POLITE_LIVE_MARKETS")?.equals("true", ignoreCase = true) ==
            true || !System.getenv("K_SERVICE").isNullOrBlank(),
    private val dismacGraphQlUrl: String =
        System.getenv("BOLIVIA_DISMAC_GRAPHQL_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.dismac.com.bo/graphql",
    private val tiendaAmigaGraphQlUrl: String =
        System.getenv("BOLIVIA_TIENDAAMIGA_GRAPHQL_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.tiendaamiga.com.bo/graphql",
    private val fidalgaSuggestUrl: String =
        System.getenv("BOLIVIA_FIDALGA_SUGGEST_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.fidalga.com/search/suggest.json",
    private val cosmetSuggestUrl: String =
        System.getenv("BOLIVIA_COSMET_SUGGEST_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.cosmet.com.bo/search/ajax/suggest/",
    private val multicenterVtexSearchUrl: String =
        System.getenv("BOLIVIA_MULTICENTER_VTEX_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.multicenter.com/api/catalog_system/pub/products/search/",
    private val casaideasSearchApiUrl: String =
        System.getenv("BOLIVIA_CASAIDEAS_SEARCH_URL")?.trim()?.ifEmpty { null }
            ?: "https://c37feb3lnj.execute-api.sa-east-1.amazonaws.com/api/search",
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    val fxRateService: ZensyLiveFxRateService =
        ZensyLiveFxRateService(enableLiveNetwork = enableLiveMarkets, clockMs = clockMs),
) {
  companion object {
    private const val CACHE_TTL_MS = 30L * 60L * 1_000L
    private const val MAX_CACHE_ENTRIES = 256
    private const val MAX_OUTBOUND_PER_MINUTE = 6
    private const val CIRCUIT_COOLDOWN_MS = 10L * 60L * 1_000L
    private const val MAX_POLITE_BODY_BYTES = 524_288 // Strict 512 KB cap (`SB-11`)
    private const val POLITE_UA =
        "ZensyAsistenteBolivia/1.0 (+https://zensy.bo; polite-cached-lookup)"
    private const val POLITE_BROWSER_UA =
        "Mozilla/5.0 (compatible; ZensyAsistenteBolivia/1.0; +https://zensy.bo)"
    private val COSMET_PRICE_ATTR_RE = Regex("""data-price-amount=["'](\d+(?:[.,]\d+)?)["']""")
    private val COSMET_PRICE_USD_RE = Regex("""\$\s*(\d+(?:[.,]\d+)?)""")
    private val GENERIC_PERFUME_QUERY_STOPWORDS =
        setOf(
            "perfume",
            "perfumes",
            "fragancia",
            "fragancias",
            "colonia",
            "parecido",
            "parecidos",
            "similar",
            "similares",
            "para",
            "hombre",
            "mujer",
            "unisex",
            "eau",
            "parfum",
            "toilette",
            "edp",
            "edt",
            "cosmet",
            "dismac",
            "aroma",
            "frasco",
            "botella",
        )
    private val NON_FRAGRANCE_KEYWORDS =
        listOf(
            "concealer",
            "correcteur",
            "corrector",
            "foundation",
            "base de maquillaje",
            "teint idole",
            "touche eclat",
            "labial",
            "lipstick",
            "lip gloss",
            "lip balm",
            "rubor",
            "cheek blush",
            "blush stick",
            "blush subtile",
            "eyeshadow",
            "sombras de ojos",
            "delineador",
            "eyeliner",
            "mascara de pestanas",
            "brow",
            "cejas",
            "polvo compacto",
            "powder",
            "primer facial",
            "serum",
            "suero",
            "shampoo",
            "champu",
            "acondicionador",
            "conditioner",
            "cicaflash",
            "kerastase",
            "mascarilla",
            "hair mask",
            "cabello",
            "shower gel",
            "gel de ducha",
            "desodorante",
            "deodorant",
            "deo stick",
            "after shave",
            "aftershave",
            "locion corporal",
            "body lotion",
            "crema corporal",
            "crema facial",
            "crema de ojos",
            "contorno de ojos",
            "cleanser",
            "limpiador",
            "protector solar",
            "brocha",
            "esponja",
            "esmalte",
        )
    private val MULTICENTER_NON_ROOM_KEYWORDS =
        listOf(
            "raqueta",
            "mosquito",
            "insect",
            "camping",
            "playa",
            "auto",
            "vehiculo",
            "motocicleta",
            "infantil",
            "juguete",
            "bebe",
            "escolar",
            "herramienta",
            "taladro",
            "amoladora",
            "linterna",
            "reflector",
            "piscina",
            "inodoro",
            "sanitario",
            "lavamanos",
            "ducha",
        )
    private val CASAIDEAS_NON_ROOM_KEYWORDS =
        listOf(
            "de bano",
            "bano",
            "ducha",
            "inodoro",
            "infantil",
            "nino",
            "nina",
            "mascota",
            "perro",
            "gato",
            "bebe",
            "escolar",
            "lonchera",
            "guante",
            "delantal",
            "escobilla",
            "toalla",
            "juguete",
            "mochila",
            "sarten",
            "olla",
        )
  }

  private data class CachedElectro(val fetchedAtMs: Long, val offers: List<LiveElectroOfferDto>)

  private data class CachedSuper(val fetchedAtMs: Long, val offers: List<LiveSupermarketOfferDto>)

  private data class CachedLifestyle(
      val fetchedAtMs: Long,
      val offers: List<LiveLifestyleExternalOfferDto>,
  )

  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(3_000L))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()
  }
  private val electroCache = ConcurrentHashMap<String, CachedElectro>()
  private val superCache = ConcurrentHashMap<String, CachedSuper>()
  private val lifestyleCache = ConcurrentHashMap<String, CachedLifestyle>()
  private val slotsDismac = ArrayDeque<Long>()
  private val slotsTiendaAmiga = ArrayDeque<Long>()
  private val slotsFidalga = ArrayDeque<Long>()
  private val slotsCosmet = ArrayDeque<Long>()
  private val slotsMulticenter = ArrayDeque<Long>()
  private val slotsCasaideas = ArrayDeque<Long>()
  private val circuitDismac = AtomicLong(0L)
  private val circuitTiendaAmiga = AtomicLong(0L)
  private val circuitFidalga = AtomicLong(0L)
  private val circuitCosmet = AtomicLong(0L)
  private val circuitMulticenter = AtomicLong(0L)
  private val circuitCasaideas = AtomicLong(0L)
  val fourSupermarketsAdapter: PoliteFourSupermarketsCatalogAdapter by lazy {
    PoliteFourSupermarketsCatalogAdapter(
        enableLiveMarkets = enableLiveMarkets,
        fidalgaSuggestUrl = fidalgaSuggestUrl,
        clockMs = clockMs,
        sleepOnLiveMissMs = if (enableLiveMarkets) 250L else 0L,
    )
  }

  private fun foldAsciiLower(raw: String): String =
      Normalizer.normalize(raw, Normalizer.Form.NFD)
          .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
          .lowercase()

  private fun isAllowedEndpoint(url: String): Boolean {
    val uri = runCatching { URI.create(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    if (uri.scheme == "https" &&
        host in
            setOf(
                "www.dismac.com.bo",
                "www.tiendaamiga.com.bo",
                "www.fidalga.com",
                "www.cosmet.com.bo",
                "cosmet.com.bo",
                "www.multicenter.com",
                "multicenter.com",
                "c37feb3lnj.execute-api.sa-east-1.amazonaws.com",
                "www.casaideas.com.bo",
            )) {
      return true
    }
    return System.getenv("K_SERVICE").isNullOrBlank() && uri.scheme == "http" && host == "127.0.0.1"
  }

  private fun tryAcquireSlot(bucket: ArrayDeque<Long>, nowMs: Long): Boolean =
      synchronized(bucket) {
        while (bucket.isNotEmpty() && nowMs - bucket.first() > 60_000L) bucket.removeFirst()
        if (bucket.size >= MAX_OUTBOUND_PER_MINUTE) return false
        bucket.addLast(nowMs)
        true
      }

  private fun readBoundedString(stream: InputStream): String {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8_192)
    var total = 0
    stream.use { s ->
      while (total < MAX_POLITE_BODY_BYTES) {
        val n = s.read(buf, 0, minOf(buf.size, MAX_POLITE_BODY_BYTES - total))
        if (n < 0) break
        out.write(buf, 0, n)
        total += n
      }
    }
    return out.toString(StandardCharsets.UTF_8)
  }

  private fun parseBsMinor(raw: String?): Long? {
    val s = raw?.trim()?.replace(",", ".") ?: return null
    return runCatching {
          val v =
              BigDecimal(s)
                  .multiply(BigDecimal(100))
                  .setScale(0, RoundingMode.HALF_EVEN)
                  .longValueExact()
          if (v in 1L..50_000_000L) v else null
        }
        .getOrNull()
  }

  private fun electroDeliveryFee(city: BoliviaCityCode): Long =
      if (city in setOf(BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA)) 3_500L
      else 6_000L

  private fun queryMagentoGraphQl(
      merchantId: String,
      displayName: String,
      baseSiteUrl: String,
      graphQlUrl: String,
      slots: ArrayDeque<Long>,
      circuitUntil: AtomicLong,
      cleanQuery: String,
      city: BoliviaCityCode,
  ): Pair<List<LiveElectroOfferDto>, Boolean> {
    val nowMs = clockMs()
    val cacheKey = "$merchantId:" + foldAsciiLower(cleanQuery).replace(Regex("\\s+"), " ").trim()
    val delivery = electroDeliveryFee(city)

    electroCache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) {
        val repriced =
            c.offers.map {
              it.copy(
                  deliveryFeeMinor = delivery,
                  totalDeliveredMinor = Math.addExact(it.cashPriceMinor, delivery),
              )
            }
        return repriced to true
      }
      electroCache.remove(cacheKey)
    }

    if (!enableLiveMarkets ||
        !isAllowedEndpoint(graphQlUrl) ||
        nowMs < circuitUntil.get() ||
        !tryAcquireSlot(slots, nowMs)) {
      return emptyList<LiveElectroOfferDto>() to false
    }

    val safeGqlTerm =
        cleanQuery
            .replace(Regex("[^A-Za-z0-9 áéíóúñÁÉÍÓÚÑ\\-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(48)
            .ifEmpty { "licuadora" }
    val gql =
        """{products(search:"$safeGqlTerm",pageSize:4){items{name sku url_key price_range{minimum_price{final_price{value currency}}}}}}"""
    val sep = if (graphQlUrl.contains('?')) "&" else "?"
    val fullUrl = "$graphQlUrl${sep}query=${URLEncoder.encode(gql, StandardCharsets.UTF_8)}"

    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(5_000L))
                  .header("User-Agent", POLITE_UA)
                  .header("Accept", "application/json")
                  .GET()
                  .build()
          val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream())
          if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
            circuitUntil.set(nowMs + CIRCUIT_COOLDOWN_MS)
            resp.body().close()
            return@runCatching emptyList<LiveElectroOfferDto>() to false
          }
          if (resp.statusCode() !in 200..299) {
            resp.body().close()
            return@runCatching emptyList<LiveElectroOfferDto>() to false
          }
          val body = readBoundedString(resp.body())
          val items =
              json
                  .parseToJsonElement(body)
                  .jsonObject["data"]
                  ?.jsonObject
                  ?.get("products")
                  ?.jsonObject
                  ?.get("items") as? JsonArray
                  ?: return@runCatching emptyList<LiveElectroOfferDto>() to false

          val offers =
              items.take(4).mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val title =
                    UntrustedTextSanitizer.sanitizeForDisplay(
                            obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        .take(110)
                        .trim()
                val priceObj =
                    obj["price_range"]
                        ?.jsonObject
                        ?.get("minimum_price")
                        ?.jsonObject
                        ?.get("final_price")
                        ?.jsonObject
                val currency = priceObj?.get("currency")?.jsonPrimitive?.contentOrNull?.uppercase()
                if (currency != null && currency != "BOB" && currency != "BS") {
                  return@mapNotNull null
                }
                val priceMinor = parseBsMinor(priceObj?.get("value")?.jsonPrimitive?.contentOrNull)
                if (title.length < 3 || priceMinor == null || priceMinor < 1_000L)
                    return@mapNotNull null
                val skuRaw =
                    obj["sku"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                        ?.take(24)
                        ?.ifEmpty { null } ?: Sha256Hex.of(title).take(8).uppercase()
                val urlKey =
                    obj["url_key"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                        .orEmpty()
                val prodUrl = if (urlKey.isNotEmpty()) "$baseSiteUrl/$urlKey.html" else baseSiteUrl
                // Transparent 12-month reference installment estimate (+22% total financing factor)
                val monthly12 =
                    BigDecimal(priceMinor)
                        .multiply(BigDecimal("1.22"))
                        .divide(BigDecimal(12), 0, RoundingMode.HALF_EVEN)
                        .longValueExact()
                val teaBps =
                    BoliviaTransparentComparatorAndAssistedCartEngine.computeImplicitAnnualTeaBps(
                        cashPriceMinor = priceMinor,
                        downPaymentMinor = 0L,
                        monthlyInstallmentMinor = monthly12,
                        months = 12,
                    )
                LiveElectroOfferDto(
                    merchantId = merchantId,
                    merchantDisplayName = displayName,
                    sku = "${merchantId.uppercase()}-$skuRaw",
                    sanitizedTitle = title,
                    cashPriceMinor = priceMinor,
                    deliveryFeeMinor = delivery,
                    totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                    sampleInstallmentsCount = 12,
                    sampleMonthlyInstallmentMinor = monthly12,
                    sampleImplicitTeaBps = teaBps,
                    financingNoteEs =
                        "Ejemplo ilustrativo 12 cuotas (+22% ref.) — usa la calculadora con tu cotización real",
                    dataSourceBadgeEs = "Precio referencial Web Pública $displayName · Cache 30m",
                    officialProductUrl = prodUrl,
                )
              }
          if (offers.isNotEmpty()) {
            if (electroCache.size >= MAX_CACHE_ENTRIES) electroCache.clear()
            electroCache[cacheKey] = CachedElectro(nowMs, offers)
          }
          offers to false
        }
        .getOrElse { emptyList<LiveElectroOfferDto>() to false }
  }

  fun queryDismacOnlyPolite(
      city: BoliviaCityCode,
      rawQuery: String,
  ): List<LiveElectroOfferDto> {
    val cleanQ =
        UntrustedTextSanitizer.sanitizeForDisplay(rawQuery).trim().take(64).ifEmpty { "perfume" }
    val (dismac, _) =
        queryMagentoGraphQl(
            merchantId = "dismac",
            displayName = "Dismac",
            baseSiteUrl = "https://www.dismac.com.bo",
            graphQlUrl = dismacGraphQlUrl,
            slots = slotsDismac,
            circuitUntil = circuitDismac,
            cleanQuery = cleanQ,
            city = city,
        )
    return dismac
  }

  private fun parseDecimalToBigDecimal(raw: String?): BigDecimal? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val normalized =
        when {
          trimmed.contains('.') && trimmed.contains(',') &&
              trimmed.lastIndexOf(',') > trimmed.lastIndexOf('.') ->
              trimmed.replace(".", "").replace(",", ".")
          trimmed.contains(',') && !trimmed.contains('.') -> trimmed.replace(",", ".")
          else -> trimmed.replace(",", "")
        }
    return runCatching { BigDecimal(normalized) }.getOrNull()
  }

  private fun formatTitleIfAllCaps(raw: String): String {
    val letters = raw.filter { it.isLetter() }
    if (letters.isEmpty()) return raw
    val upperCount = letters.count { it.isUpperCase() }
    if (upperCount * 10 < letters.length * 7) return raw
    val smallWords = setOf("de", "del", "la", "el", "los", "las", "y", "con", "en", "para", "sin")
    return raw.lowercase()
        .split(Regex("\\s+"))
        .mapIndexed { idx, token ->
          if (idx > 0 && token in smallWords) token
          else token.replaceFirstChar { ch -> ch.titlecase() }
        }
        .joinToString(" ")
  }

  private fun slugifyPathSegment(raw: String): String =
      foldAsciiLower(raw)
          .replace(Regex("[^a-z0-9]+"), "-")
          .trim('-')
          .take(72)
          .ifBlank { "producto" }

  private fun casaideasStoreIdForCity(city: BoliviaCityCode): Int =
      when (city) {
        BoliviaCityCode.SCZ -> 60
        BoliviaCityCode.LPZ -> 59
        BoliviaCityCode.CBBA -> 61
        BoliviaCityCode.CHQ -> 181
        else -> 59
      }

  /**
   * Polite live catalog search on Cosmet Bolivia (`www.cosmet.com.bo/search/ajax/suggest/`).
   * - Lightweight JSON (~4 KB), 30m cache, <= 6 req/min, 10m circuit breaker, 512 KB cap.
   * - Prices on cosmet.com.bo are USD (`$`): converts via Zensy's live flexible FX service
   *   (`zensy-cfo-trading-desk-api` / BCB TCO flexible, `HALF_EVEN`) to BOB centavos — NEVER fixed historical rate.
   * - Rejects non-fragrance makeup/hair/shower-gel items and enforces token overlap against title/URL.
   */
  fun queryCosmetLivePolite(
      city: BoliviaCityCode,
      rawQuery: String,
      fragrancesOnly: Boolean = true,
  ): List<LiveLifestyleExternalOfferDto> {
    val cleanQ =
        UntrustedTextSanitizer.sanitizeForDisplay(rawQuery)
            .replace(Regex("[^A-Za-z0-9 áéíóúñÁÉÍÓÚÑ\\-&]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(56)
    if (cleanQ.length < 2) return emptyList()

    val nowMs = clockMs()
    val delivery = 1_500L
    val cacheKey =
        "cosmet:${if (fragrancesOnly) "frag" else "all"}:" +
            foldAsciiLower(cleanQ).replace(Regex("\\s+"), " ").trim()

    lifestyleCache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) return c.offers
      lifestyleCache.remove(cacheKey)
    }

    if (!enableLiveMarkets ||
        !isAllowedEndpoint(cosmetSuggestUrl) ||
        nowMs < circuitCosmet.get() ||
        !tryAcquireSlot(slotsCosmet, nowMs)) {
      return emptyList()
    }

    val sep = if (cosmetSuggestUrl.contains('?')) "&" else "?"
    val fullUrl = "$cosmetSuggestUrl${sep}q=${URLEncoder.encode(cleanQ, StandardCharsets.UTF_8)}"
    val queryTokens =
        foldAsciiLower(cleanQ)
            .split(Regex("[^a-z0-9]+"))
            .filter { tok ->
              (tok.length >= 3 || tok == "y") && tok !in GENERIC_PERFUME_QUERY_STOPWORDS
            }
            .distinct()

    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(5_000L))
                  .header("User-Agent", POLITE_BROWSER_UA)
                  .header("Accept", "application/json, text/javascript, */*; q=0.01")
                  .header("X-Requested-With", "XMLHttpRequest")
                  .GET()
                  .build()
          val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream())
          if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
            circuitCosmet.set(nowMs + CIRCUIT_COOLDOWN_MS)
            resp.body().close()
            return@runCatching emptyList<LiveLifestyleExternalOfferDto>()
          }
          if (resp.statusCode() !in 200..299) {
            resp.body().close()
            return@runCatching emptyList<LiveLifestyleExternalOfferDto>()
          }
          val body = readBoundedString(resp.body())
          val arr = json.parseToJsonElement(body) as? JsonArray ?: return@runCatching emptyList()
          val seenUrls = mutableSetOf<String>()

          val offers =
              arr.mapNotNull { el ->
                    val obj = el as? JsonObject ?: return@mapNotNull null
                    val type = obj["type"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
                    if (type != "product") return@mapNotNull null

                    val rawTitle =
                        UntrustedTextSanitizer.sanitizeForDisplay(
                                obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                            .trim()
                            .take(110)
                    val title = formatTitleIfAllCaps(rawTitle)
                    val rawUrl = obj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (title.length < 3 ||
                        !rawUrl.startsWith("https://www.cosmet.com.bo/", ignoreCase = true) ||
                        !rawUrl.endsWith(".html", ignoreCase = true)) {
                      return@mapNotNull null
                    }
                    if (!seenUrls.add(rawUrl)) return@mapNotNull null

                    val foldedCombined = foldAsciiLower("$rawTitle $rawUrl")
                    if (fragrancesOnly && NON_FRAGRANCE_KEYWORDS.any { foldedCombined.contains(it) }) {
                      return@mapNotNull null
                    }

                    if (queryTokens.isNotEmpty()) {
                      val itemTokens =
                          foldedCombined.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
                      val hasMatch =
                          queryTokens.any { qt ->
                            if (qt.length <= 2) qt in itemTokens
                            else qt in itemTokens || itemTokens.any { it.startsWith(qt) && it.length <= qt.length + 3 }
                          }
                      if (!hasMatch) return@mapNotNull null
                    }

                    val priceHtml = obj["price"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val usdRaw =
                        COSMET_PRICE_ATTR_RE.find(priceHtml)?.groupValues?.getOrNull(1)
                            ?: COSMET_PRICE_USD_RE.find(priceHtml)?.groupValues?.getOrNull(1)
                    val usdBd = parseDecimalToBigDecimal(usdRaw) ?: return@mapNotNull null
                    if (usdBd < BigDecimal("5") || usdBd > BigDecimal("800")) return@mapNotNull null

                    val fxQuote = fxRateService.currentQuote()
                    val bobMinor = fxRateService.convertUsdToBobMinorHalfEven(usdBd)
                    if (bobMinor < 3_000L || bobMinor > 1_500_000L) return@mapNotNull null

                    val usdFormatted = usdBd.setScale(2, RoundingMode.HALF_EVEN).toPlainString()
                    val skuSlug =
                        rawUrl
                            .substringAfterLast('/')
                            .substringBeforeLast(".html")
                            .replace(Regex("[^A-Za-z0-9_\\-]"), "")
                            .take(28)
                            .ifBlank { Sha256Hex.of(rawUrl).take(10) }

                    LiveLifestyleExternalOfferDto(
                        merchantId = "cosmet",
                        merchantDisplayName = "Cosmet",
                        sku = "CSM-$skuSlug",
                        sanitizedTitle = title,
                        priceMinor = bobMinor,
                        deliveryFeeMinor = delivery,
                        totalDeliveredMinor = Math.addExact(bobMinor, delivery),
                        attributesBadgeEs = "Perfumería original · USD $usdFormatted · ${fxQuote.shortBadgeEs}",
                        dataSourceBadgeEs = "Catálogo Cosmet en línea (${city.name}) · USD $usdFormatted",
                        officialProductUrl = rawUrl,
                    )
                  }
                  .take(6)

          if (offers.isNotEmpty()) {
            if (lifestyleCache.size >= MAX_CACHE_ENTRIES) lifestyleCache.clear()
            lifestyleCache[cacheKey] = CachedLifestyle(nowMs, offers)
          }
          offers
        }
        .getOrDefault(emptyList())
  }

  /**
   * Polite live catalog search on Multicenter Bolivia VTEX JSON API
   * (`www.multicenter.com/api/catalog_system/pub/products/search/?ft=...&_from=0&_to=5`).
   * Emits verified `https://www.multicenter.com/<linkText>/p` permalinks with live BOB stock & price.
   */
  fun queryMulticenterLivePolite(
      city: BoliviaCityCode,
      rawQuery: String,
      roomDecorOnly: Boolean = true,
  ): List<LiveLifestyleExternalOfferDto> {
    val cleanQ =
        UntrustedTextSanitizer.sanitizeForDisplay(rawQuery)
            .replace(Regex("[^A-Za-z0-9 áéíóúñÁÉÍÓÚÑ\\-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(56)
    if (cleanQ.length < 2) return emptyList()

    val nowMs = clockMs()
    val delivery = 2_500L
    val cacheKey =
        "multicenter:${if (roomDecorOnly) "decor" else "all"}:" +
            foldAsciiLower(cleanQ).replace(Regex("\\s+"), " ").trim()

    lifestyleCache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) return c.offers
      lifestyleCache.remove(cacheKey)
    }

    if (!enableLiveMarkets ||
        !isAllowedEndpoint(multicenterVtexSearchUrl) ||
        nowMs < circuitMulticenter.get() ||
        !tryAcquireSlot(slotsMulticenter, nowMs)) {
      return emptyList()
    }

    val sep = if (multicenterVtexSearchUrl.contains('?')) "&" else "?"
    val fullUrl =
        "$multicenterVtexSearchUrl${sep}ft=${URLEncoder.encode(cleanQ, StandardCharsets.UTF_8)}&_from=0&_to=5"

    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(5_000L))
                  .header("User-Agent", POLITE_BROWSER_UA)
                  .header("Accept", "application/json")
                  .GET()
                  .build()
          val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream())
          if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
            circuitMulticenter.set(nowMs + CIRCUIT_COOLDOWN_MS)
            resp.body().close()
            return@runCatching emptyList<LiveLifestyleExternalOfferDto>()
          }
          if (resp.statusCode() !in 200..299) {
            resp.body().close()
            return@runCatching emptyList<LiveLifestyleExternalOfferDto>()
          }
          val body = readBoundedString(resp.body())
          val arr = json.parseToJsonElement(body) as? JsonArray ?: return@runCatching emptyList()
          val seenUrls = mutableSetOf<String>()

          val offers =
              arr.mapNotNull { el ->
                    val obj = el as? JsonObject ?: return@mapNotNull null
                    val rawTitle =
                        UntrustedTextSanitizer.sanitizeForDisplay(
                                obj["productName"]?.jsonPrimitive?.contentOrNull.orEmpty())
                            .trim()
                            .take(110)
                    val title = formatTitleIfAllCaps(rawTitle)
                    val linkText =
                        obj["linkText"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.trim()
                            ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                            .orEmpty()
                    if (title.length < 3 || linkText.isEmpty()) return@mapNotNull null

                    val prodUrl = "https://www.multicenter.com/$linkText/p"
                    if (!seenUrls.add(prodUrl)) return@mapNotNull null

                    val categoriesJoined =
                        (obj["categories"] as? JsonArray)
                            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                            ?.joinToString(" ")
                            .orEmpty()
                    val foldedCheck = foldAsciiLower("$rawTitle $categoriesJoined $linkText")
                    if (roomDecorOnly &&
                        MULTICENTER_NON_ROOM_KEYWORDS.any { foldedCheck.contains(it) }) {
                      return@mapNotNull null
                    }

                    val firstItem = (obj["items"] as? JsonArray)?.firstOrNull() as? JsonObject
                    val firstSeller =
                        (firstItem?.get("sellers") as? JsonArray)?.firstOrNull() as? JsonObject
                    val offerObj = firstSeller?.get("commertialOffer") as? JsonObject
                    val availQty = offerObj?.get("AvailableQuantity")?.jsonPrimitive?.intOrNull ?: 0
                    val isAvail =
                        offerObj?.get("IsAvailable")?.jsonPrimitive?.booleanOrNull ?: (availQty > 0)
                    if (!isAvail || availQty <= 0) return@mapNotNull null

                    val priceMinor =
                        parseBsMinor(offerObj?.get("Price")?.jsonPrimitive?.contentOrNull)
                    if (priceMinor == null || priceMinor < 1_000L || priceMinor > 5_000_000L) {
                      return@mapNotNull null
                    }

                    val pid =
                        obj["productId"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                            ?.take(20)
                            ?.ifEmpty { null } ?: Sha256Hex.of(linkText).take(8).uppercase()

                    LiveLifestyleExternalOfferDto(
                        merchantId = "multicenter",
                        merchantDisplayName = "Multicenter",
                        sku = "MLT-$pid",
                        sanitizedTitle = title,
                        priceMinor = priceMinor,
                        deliveryFeeMinor = delivery,
                        totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                        attributesBadgeEs = "Stock Multicenter confirmado · precio web",
                        dataSourceBadgeEs = "Catálogo Multicenter en línea (${city.name}) · actualizado hoy",
                        officialProductUrl = prodUrl,
                    )
                  }
                  .take(6)

          if (offers.isNotEmpty()) {
            if (lifestyleCache.size >= MAX_CACHE_ENTRIES) lifestyleCache.clear()
            lifestyleCache[cacheKey] = CachedLifestyle(nowMs, offers)
          }
          offers
        }
        .getOrDefault(emptyList())
  }

  /**
   * Polite live city-aware catalog search on Casaideas Bolivia (`POST /api/search`).
   * Maps city (`SCZ=60`, `LPZ=59`, `CBBA=61`, `SRE=181`) and emits verified SPA permalinks
   * `https://www.casaideas.com.bo/<categorySlug>/<slug>-<productid>`.
   */
  fun queryCasaideasLivePolite(
      city: BoliviaCityCode,
      rawQuery: String,
      roomDecorOnly: Boolean = true,
  ): List<LiveLifestyleExternalOfferDto> {
    val cleanQ =
        UntrustedTextSanitizer.sanitizeForDisplay(rawQuery)
            .replace(Regex("[^A-Za-z0-9 áéíóúñÁÉÍÓÚÑ\\-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(56)
    if (cleanQ.length < 2) return emptyList()

    val storeId = casaideasStoreIdForCity(city)
    val nowMs = clockMs()
    val delivery = 1_800L
    val cacheKey =
        "casaideas:$storeId:${if (roomDecorOnly) "decor" else "all"}:" +
            foldAsciiLower(cleanQ).replace(Regex("\\s+"), " ").trim()

    lifestyleCache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) return c.offers
      lifestyleCache.remove(cacheKey)
    }

    if (!enableLiveMarkets ||
        !isAllowedEndpoint(casaideasSearchApiUrl) ||
        nowMs < circuitCasaideas.get() ||
        !tryAcquireSlot(slotsCasaideas, nowMs)) {
      return emptyList()
    }

    val bodyJson =
        kotlinx.serialization.json.buildJsonObject {
          put("name", cleanQ)
          put("storeid", storeId)
          put("size", 6)
          put("from", 0)
        }

    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(casaideasSearchApiUrl))
                  .timeout(Duration.ofMillis(5_000L))
                  .header("User-Agent", POLITE_BROWSER_UA)
                  .header("Accept", "application/json")
                  .header("Content-Type", "application/json")
                  .POST(
                      HttpRequest.BodyPublishers.ofString(
                          json.encodeToString(bodyJson), StandardCharsets.UTF_8))
                  .build()
          val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream())
          if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
            circuitCasaideas.set(nowMs + CIRCUIT_COOLDOWN_MS)
            resp.body().close()
            return@runCatching emptyList<LiveLifestyleExternalOfferDto>()
          }
          if (resp.statusCode() !in 200..299) {
            resp.body().close()
            return@runCatching emptyList<LiveLifestyleExternalOfferDto>()
          }
          val body = readBoundedString(resp.body())
          val hitsArr =
              json
                  .parseToJsonElement(body)
                  .jsonObject["hits"]
                  ?.jsonObject
                  ?.get("hits") as? JsonArray ?: return@runCatching emptyList()
          val seenUrls = mutableSetOf<String>()

          val offers =
              hitsArr.mapNotNull { el ->
                    val hitObj = el as? JsonObject ?: return@mapNotNull null
                    val src = hitObj["_source"] as? JsonObject ?: return@mapNotNull null

                    val status = src["status"]?.jsonPrimitive?.contentOrNull?.uppercase()
                    if (status != null && status != "ENABLED") return@mapNotNull null

                    val qty = src["productqty"]?.jsonPrimitive?.intOrNull ?: 0
                    if (qty <= 0) return@mapNotNull null

                    val productId =
                        src["productid"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.replace(Regex("[^0-9]"), "")
                            .orEmpty()
                    val rawTitle =
                        UntrustedTextSanitizer.sanitizeForDisplay(
                                src["productname"]?.jsonPrimitive?.contentOrNull.orEmpty())
                            .trim()
                            .take(110)
                    val title = formatTitleIfAllCaps(rawTitle)
                    if (productId.isEmpty() || title.length < 3) return@mapNotNull null

                    val rawCat = src["category"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val foldedCheck = foldAsciiLower("$rawTitle $rawCat")
                    if (roomDecorOnly &&
                        CASAIDEAS_NON_ROOM_KEYWORDS.any { foldedCheck.contains(it) }) {
                      return@mapNotNull null
                    }

                    val priceMinor =
                        parseBsMinor(src["price"]?.jsonPrimitive?.contentOrNull)
                    if (priceMinor == null || priceMinor < 500L || priceMinor > 5_000_000L) {
                      return@mapNotNull null
                    }

                    val catSlug =
                        if (rawCat.isNotBlank() && !rawCat.equals("XXX", ignoreCase = true)) {
                          slugifyPathSegment(rawCat)
                        } else {
                          val imgHint = foldAsciiLower(src["image"]?.jsonPrimitive?.contentOrNull.orEmpty())
                          when {
                            imgHint.contains("mueble") || foldedCheck.contains("silla") || foldedCheck.contains("mesa") ->
                                "muebles"
                            roomDecorOnly -> "living-y-sala-de-estar"
                            else -> "accesorios-personales"
                          }
                        }
                    val prodSlug = slugifyPathSegment(rawTitle)
                    val prodUrl = "https://www.casaideas.com.bo/$catSlug/$prodSlug-$productId"
                    if (!seenUrls.add(prodUrl)) return@mapNotNull null

                    LiveLifestyleExternalOfferDto(
                        merchantId = "casaideas",
                        merchantDisplayName = "Casaideas",
                        sku = "CAS-$productId",
                        sanitizedTitle = title,
                        priceMinor = priceMinor,
                        deliveryFeeMinor = delivery,
                        totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                        attributesBadgeEs = "Disponible en Casaideas ${city.name} · stock web",
                        dataSourceBadgeEs = "Catálogo Casaideas en línea (${city.name}) · actualizado hoy",
                        officialProductUrl = prodUrl,
                    )
                  }
                  .take(6)

          if (offers.isNotEmpty()) {
            if (lifestyleCache.size >= MAX_CACHE_ENTRIES) lifestyleCache.clear()
            lifestyleCache[cacheKey] = CachedLifestyle(nowMs, offers)
          }
          offers
        }
        .getOrDefault(emptyList())
  }

  fun compareElectroLiveAndTea(
      city: BoliviaCityCode,
      rawQuery: String,
  ): ElectroMultiStoreComparisonDto {
    val cleanQ =
        UntrustedTextSanitizer.sanitizeForDisplay(rawQuery).trim().take(64).ifEmpty { "licuadora" }
    val (dismac, hitD) =
        queryMagentoGraphQl(
            merchantId = "dismac",
            displayName = "Dismac",
            baseSiteUrl = "https://www.dismac.com.bo",
            graphQlUrl = dismacGraphQlUrl,
            slots = slotsDismac,
            circuitUntil = circuitDismac,
            cleanQuery = cleanQ,
            city = city,
        )
    val (tienda, hitT) =
        queryMagentoGraphQl(
            merchantId = "tiendaamiga",
            displayName = "Tienda Amiga",
            baseSiteUrl = "https://www.tiendaamiga.com.bo",
            graphQlUrl = tiendaAmigaGraphQlUrl,
            slots = slotsTiendaAmiga,
            circuitUntil = circuitTiendaAmiga,
            cleanQuery = cleanQ,
            city = city,
        )
    val delivery = electroDeliveryFee(city)
    val refOffers =
        listOf(
            LiveElectroOfferDto(
                merchantId = "elgeniox",
                merchantDisplayName = "elGenioX (Ejemplo cuotas 0%)",
                sku = "EGX-REF-3C0",
                sanitizedTitle =
                    "Ejemplo ilustrativo: 3 cuotas sin interés (verifica producto y convenio vigente)",
                cashPriceMinor = 85_000L,
                deliveryFeeMinor = 0L,
                totalDeliveredMinor = 85_000L,
                sampleInstallmentsCount = 3,
                sampleMonthlyInstallmentMinor = 28_333L,
                sampleImplicitTeaBps = 0,
                financingNoteEs = "Ejemplo ilustrativo 3 cuotas sin interés (TEA 0,0%)",
                dataSourceBadgeEs = "Ejemplo ilustrativo · Verifica en elgeniox.com",
                officialProductUrl = "https://www.elgeniox.com",
            ),
            LiveElectroOfferDto(
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter (Ejemplo cuotas)",
                sku = "MC-REF-01",
                sanitizedTitle =
                    "Ejemplo ilustrativo de cuotas Multicenter (verifica precio en tienda)",
                cashPriceMinor = 89_000L,
                deliveryFeeMinor = delivery,
                totalDeliveredMinor = 89_000L + delivery,
                sampleInstallmentsCount = 12,
                sampleMonthlyInstallmentMinor = 9_150L,
                sampleImplicitTeaBps =
                    BoliviaTransparentComparatorAndAssistedCartEngine.computeImplicitAnnualTeaBps(
                        89_000L, 0L, 9_150L, 12),
                financingNoteEs = "Ejemplo ilustrativo 12 cuotas con interés (verifica plan real)",
                dataSourceBadgeEs = "Ejemplo ilustrativo · Sin scraping HTML 7MB",
                officialProductUrl = "https://www.multicenter.com",
            ),
        )
    return ElectroMultiStoreComparisonDto(
        query = cleanQ,
        city = city,
        cacheHit = hitD || hitT,
        dismacOffers = dismac,
        tiendaAmigaOffers = tienda,
        referenceOffers = refOffers,
        politenessNoticeEs =
            "Consulta GraphQL gentil (~650 B, caché 30 min, máx. 6 req/min por tienda) en Dismac y Tienda Amiga + cálculo matemático de TEA.",
    )
  }

  fun compareSupermarketBasket(
      city: BoliviaCityCode,
      rawQuery: String,
  ): SupermarketComparisonDto = fourSupermarketsAdapter.compareFourSupermarkets(city, rawQuery)
}
