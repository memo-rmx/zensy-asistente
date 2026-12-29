package com.zensy.bolivia.service

import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.UserId
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

// ============================================================================
// Zensy IA Bolivia — ElevenLabs Live Voice Call (Flash v2.5) + OpenAI Failover
//                    & Real-Time @9corps.com Multi-Player Shared Chat Rooms
// ============================================================================

@Serializable
data class VoiceTtsSynthesisReqDto(
    val textEs: String = "",
    val voicePreset: String = "alma", // alma | cristina | marcus
)

@Serializable
data class VoiceTtsSynthesisRespDto(
    val synthesized: Boolean,
    val audioBase64: String = "",
    val mimeType: String = "audio/mpeg",
    val providerUsed: String = "none",
    val voicePresetUsed: String = "alma",
    val cacheHit: Boolean = false,
    val charCount: Int = 0,
    val spokenTextEs: String = "",
)

@Serializable
data class ConvAiSessionReqDto(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val voicePreset: String = "alma",
    val inSharedRoom: Boolean = false,
)

@Serializable
data class ConvAiSessionRespDto(
    val ready: Boolean,
    val signedUrl: String = "",
    val agentId: String = "",
    val voiceId: String = "",
    val voicePresetUsed: String = "alma",
    val errorEs: String = "",
)

class ElevenLabsAndOpenAiVoiceSynthesizer(
    private val elevenLabsApiKey: String = System.getenv("ELEVENLABS_API_KEY")?.trim().orEmpty(),
    private val openAiApiKey: String = System.getenv("OPENAI_API_KEY")?.trim().orEmpty(),
    private val defaultVoiceId: String =
        System.getenv("BOLIVIA_ELEVENLABS_VOICE_ID")?.trim()?.ifEmpty { null }
            ?: VOICE_ALMA_ID,
    private val elevenLabsBaseUrl: String =
        System.getenv("BOLIVIA_ELEVENLABS_BASE_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.elevenlabs.io/v1/text-to-speech",
    private val openAiSpeechUrl: String =
        System.getenv("BOLIVIA_OPENAI_SPEECH_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.openai.com/v1/audio/speech",
) {
  companion object {
    // Verified Latin American Spanish voices available on the configured ElevenLabs account
    const val VOICE_ALMA_ID = "NGYAv6uk8AhPMVNpqTUg"
    const val VOICE_CRISTINA_ID = "Hv5w94RZ3rshZu6xuFBE"
    const val VOICE_MARCUS_ID = "xOIP6U1wFJZGZqtVhMKY"

    private const val MAX_CACHE_ENTRIES = 96
    private const val MAX_AUDIO_BYTES = 2 * 1024 * 1024
    private val BS_AMOUNT_RE = Regex("""Bs\.?\s*(\d{1,3}(?:\.\d{3})+|\d+)(?:,(\d{2}))?""")

    fun formatSpokenSpanishMoney(text: String): String =
        BS_AMOUNT_RE.replace(text) { m ->
          val intPart = m.groupValues[1].replace(".", "")
          val decPart = m.groupValues.getOrNull(2).orEmpty()
          if (decPart.isBlank() || decPart == "00") {
            "$intPart bolivianos"
          } else {
            "$intPart bolivianos con $decPart"
          }
        }

    fun cleanForSpeech(raw: String, maxChars: Int = 240): String {
      val noUrls = raw.replace(Regex("https?://\\S+"), "")
      val noMd =
          noUrls
              .replace("**", "")
              .replace("__", "")
              .replace("`", "")
              .replace("·", ", ")
              .replace("—", ", ")
              .replace("|", ", ")
              .replace(Regex("[\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "")
              .replace(Regex("\\s+"), " ")
              .trim()
      val spoken = formatSpokenSpanishMoney(UntrustedTextSanitizer.sanitizeForDisplay(noMd))
      if (spoken.length <= maxChars) return spoken
      val cut = spoken.take(maxChars)
      val lastStop = maxOf(cut.lastIndexOf('.'), cut.lastIndexOf(';'), cut.lastIndexOf(','))
      return if (lastStop >= 90) cut.substring(0, lastStop + 1).trim() else cut.trimEnd() + "."
    }

    /**
     * Generates a concise (~150-240 char) natural Spanish executive spoken brief so each live
     * ElevenLabs Flash v2.5 turn spends only ~80-120 credits while keeping boardroom cadence crisp.
     */
    fun buildSpokenExecutiveBriefEs(resp: CleanAgentTurnResponseDto): String {
      val raw =
          when {
            resp.cardKind == "BASKET_PLAN" && resp.basketPlan != null -> {
              val p = resp.basketPlan
              val win = p.bestSingleStore
              val isSplit = p.recommendedStrategy == "SMART_SPLIT_TWO_STORES"
              if (isSplit) {
                val stores = p.smartSplit.stores.joinToString(" y ") { it.merchantDisplayName }
                "Listo. Cotice ${p.lines.size} productos y te conviene dividir entre $stores por ${UnitPriceNormalizer.formatBsComma(p.smartSplit.combinedEffectiveTotalMinor)}. Ya tienes la lista interactiva en pantalla."
              } else if (win != null) {
                val budgetClause =
                    p.budgetTargetMinor?.let { target ->
                      " sobre tu presupuesto de ${UnitPriceNormalizer.formatBsComma(target)}"
                    }.orEmpty()
                "Listo. Compare ${p.lines.size} productos y gana ${win.merchantDisplayName} con un total de ${UnitPriceNormalizer.formatBsComma(win.effectiveTotalAfterPerksMinor)}$budgetClause. Ya puedes ajustar cantidades en pantalla."
              } else {
                resp.replyTextEs
              }
            }
            resp.cardKind == "MEAL_BUDGET_PLAN" && resp.mealPlan != null -> {
              val m = resp.mealPlan
              val superOnlyPhrase =
                  if (!m.freshMarketEnvelope.enabled) " cien por ciento en supermercado, sin mercado ni feria,"
                  else ""
              val budgetTargetClause =
                  m.budgetTargetMinor?.let { target ->
                    val rem = m.remainingBudgetMarginMinor ?: 0L
                    if (rem in 0L..8_000L) " aprovechando tu presupuesto completo de ${UnitPriceNormalizer.formatBsComma(target)}"
                    else if (rem > 8_000L) ", dejandote ${UnitPriceNormalizer.formatBsComma(rem)} libres de tu tope de ${UnitPriceNormalizer.formatBsComma(target)}"
                    else ""
                  }.orEmpty()
              "Listo. Arme tu menu de ${m.daysCount} dias para ${m.peopleCount} personas$superOnlyPhrase por ${UnitPriceNormalizer.formatBsComma(m.combinedHouseholdTotalMinor)}$budgetTargetClause, con ${UnitPriceNormalizer.formatBsComma(m.supermarketSiat13CreditMinor)} de credito fiscal SIAT. Revisa los detalles en pantalla."
            }
            resp.cardKind == "LIFESTYLE_CONCIERGE" && resp.lifestylePlan != null -> {
              val l = resp.lifestylePlan
              val stores = l.storesConsultedEs.joinToString(", ")
              when (l.mode) {
                "PERFUME_SOMMELIER" ->
                    "Analice el perfil olfativo y seleccione ${l.recommendations.size} perfumes parecidos en $stores. Ya tienes las opciones comparadas en pantalla."
                "ROOM_DECOR_MATCHER" ->
                    "Revise la paleta y el estilo de tu espacio y elegi ${l.recommendations.size} opciones de sillas y decoracion en $stores que combinan perfecto. Miralo en pantalla."
                else -> {
                  val top = l.budgetTargetMinor?.let { UnitPriceNormalizer.formatBsComma(it) } ?: "tu tope"
                  "Prepare ${l.giftCombos.size} propuestas cerradas de amigo secreto dentro de $top en $stores, mostrando cuanto dinero te sobra en cada una. Ya estan en pantalla."
                }
              }
            }
            resp.cardKind == "HOME_REPAIR_DIAGNOSIS" && resp.homeRepairPlan != null -> {
              val h = resp.homeRepairPlan
              "Diagnostique la falla y cotice los repuestos exactos con envio e ge equis turbo y tecnico verificado e ge equis servicios por ${UnitPriceNormalizer.formatBsComma(h.completeSolutionTotalMinor)} en total. Ya puedes confirmar en pantalla."
            }
            resp.cardKind == "DIRECT_MERCHANT_ORDER" && resp.directMerchantOrder != null -> {
              val d = resp.directMerchantOrder
              "Compare ${d.merchantDisplayName} directo por WhatsApp frente a apps de comida y ahorras ${UnitPriceNormalizer.formatBsComma(d.netSavingVsAppMinor)} sin recargos. Ya tienes el pedido y el escudo QR en pantalla."
            }
            resp.cardKind == "OFFICE_PENSION_ORDER" && resp.officePensionOrder != null -> {
              val o = resp.officePensionOrder
              "Consolide el almuerzo de oficina para ${o.diners.size} companeros en ${o.pensionDisplayName} por ${UnitPriceNormalizer.formatBsComma(o.totalOrderMinor)} en un solo pedido y un solo QR verificado. Revisalo en pantalla."
            }
            resp.cardKind == "BEVERAGE_DELIVERY_OPTIMIZER" && resp.beverageDeliveryPlan != null -> {
              val b = resp.beverageDeliveryPlan
              val zName = b.zones.firstOrNull { it.zoneId == b.selectedZoneId }?.zoneNameEs ?: "tu zona"
              val win = b.channels.firstOrNull { it.winner } ?: b.channels.first()
              "Compare bebidas en $zName entre PedidosYa Market, licorerias en app y sucursales cercanas. Con ${win.labelEs} pagas ${UnitPriceNormalizer.formatBsComma(win.totalMinor)} y ahorras ${UnitPriceNormalizer.formatBsComma(b.netSavingVsWorstAppMinor)}. Ya esta listo en pantalla."
            }
            resp.cardKind == "WHATSAPP_QR_VERIFIED" && resp.whatsappQrBridge != null -> {
              val q = resp.whatsappQrBridge
              if (q.verified) {
                "QR verificado por nuestro escudo anti quishing. Pertenece oficialmente a ${q.expectedLegalName}. Ya puedes continuar con seguridad."
              } else {
                "Atencion, bloqueamos este codigo QR por seguridad. El titular bancario no coincide con el comercio esperado. No realices ningun pago."
              }
            }
            else -> resp.replyTextEs
          }
      return cleanForSpeech(raw, maxChars = 240)
    }
  }

  private val httpClient: HttpClient =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build()
  private val json = Json { ignoreUnknownKeys = true }
  private val ttsConcurrency = Semaphore(4)
  private val audioCache = ConcurrentHashMap<String, Pair<String, String>>() // hash -> (audioB64, provider)
  private val cachedConvAiAgentId =
      AtomicReference(System.getenv("BOLIVIA_ELEVENLABS_CONVAI_AGENT_ID")?.trim().orEmpty())
  private val convAiPromptSynced = AtomicBoolean(false)
  private val convAiProvisionLock = Any()

  fun hasElevenLabs(): Boolean = elevenLabsApiKey.isNotEmpty()
  fun hasOpenAi(): Boolean = openAiApiKey.isNotEmpty()

  /**
   * Issues a short-lived signed WebSocket URL (`wss://api.elevenlabs.io/v1/convai/conversation`)
   * for our dedicated ElevenLabs Conversational AI voice agent (`Zensy Copiloto Bolivia - Directorio`).
   * NEVER touches any pre-existing unrelated agent on the user's ElevenLabs account.
   */
  fun createConvAiSignedSession(req: ConvAiSessionReqDto): ConvAiSessionRespDto {
    val (presetKey, voiceId) = resolvePresetAndVoiceId(req.voicePreset)
    if (elevenLabsApiKey.isEmpty()) {
      return ConvAiSessionRespDto(
          ready = false,
          voiceId = voiceId,
          voicePresetUsed = presetKey,
          errorEs = "ElevenLabs no está configurado en el servidor.",
      )
    }

    val agentId = ensureDedicatedZensyConvAiAgent()
    if (agentId.isBlank()) {
      return ConvAiSessionRespDto(
          ready = false,
          voiceId = voiceId,
          voicePresetUsed = presetKey,
          errorEs = "No pudimos inicializar el agente de voz en vivo de Zensy en ElevenLabs.",
      )
    }
    syncDedicatedZensyConvAiAgentIfNeeded(agentId)

    val signedEndpoint =
        "https://api.elevenlabs.io/v1/convai/conversation/get-signed-url?agent_id=$agentId"
    val httpReq =
        HttpRequest.newBuilder(URI.create(signedEndpoint))
            .timeout(Duration.ofSeconds(12))
            .header("xi-api-key", elevenLabsApiKey)
            .GET()
            .build()
    val resp = runCatching { httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
    if (resp == null || resp.statusCode() !in 200..299) {
      return ConvAiSessionRespDto(
          ready = false,
          agentId = agentId,
          voiceId = voiceId,
          voicePresetUsed = presetKey,
          errorEs = "No pudimos abrir el canal de audio en vivo (HTTP ${resp?.statusCode() ?: 0}).",
      )
    }
    val signedUrl =
        runCatching {
              json.parseToJsonElement(resp.body()).jsonObject["signed_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            }
            .getOrDefault("")
    if (!signedUrl.startsWith("wss://")) {
      return ConvAiSessionRespDto(
          ready = false,
          agentId = agentId,
          voiceId = voiceId,
          voicePresetUsed = presetKey,
          errorEs = "ElevenLabs devolvió un enlace de sesión inválido.",
      )
    }
    return ConvAiSessionRespDto(
        ready = true,
        signedUrl = signedUrl,
        agentId = agentId,
        voiceId = voiceId,
        voicePresetUsed = presetKey,
    )
  }

  private fun ensureDedicatedZensyConvAiAgent(): String {
    val existing = cachedConvAiAgentId.get()
    if (existing.isNotBlank()) return existing
    synchronized(convAiProvisionLock) {
      val again = cachedConvAiAgentId.get()
      if (again.isNotBlank()) return again

      val targetName = "Zensy Copiloto Bolivia - Directorio"
      // 1) Check if our dedicated Zensy agent already exists (never touch any other agent!)
      val listReq =
          HttpRequest.newBuilder(URI.create("https://api.elevenlabs.io/v1/convai/agents"))
              .timeout(Duration.ofSeconds(12))
              .header("xi-api-key", elevenLabsApiKey)
              .GET()
              .build()
      val listResp = runCatching { httpClient.send(listReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
      if (listResp != null && listResp.statusCode() in 200..299) {
        val foundId =
            runCatching {
                  json.parseToJsonElement(listResp.body())
                      .jsonObject["agents"]
                      ?.jsonArray
                      ?.firstOrNull { el ->
                        el.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.equals(targetName, ignoreCase = true) == true
                      }
                      ?.jsonObject
                      ?.get("agent_id")
                      ?.jsonPrimitive
                      ?.contentOrNull
                      .orEmpty()
                }
                .getOrDefault("")
        if (foundId.isNotBlank()) {
          cachedConvAiAgentId.set(foundId)
          return foundId
        }
      }

      // 2) Ensure our 3 client-side tools so ElevenLabs drives the live screen, Shared Room & auto-hangup!
      val toolIds = ensureAllDedicatedConvAiToolIds()

      val systemPrompt = buildDedicatedZensyConvAiSystemPrompt()

      val createBody =
          buildJsonObject {
            put("name", targetName)
            putJsonObject("conversation_config") {
              putJsonObject("asr") {
                put("quality", "high")
                put("provider", "scribe_realtime")
                put("user_input_audio_format", "pcm_16000")
                putJsonArray("keywords") {
                  listOf(
                      "Zensy", "Hipermaxi", "Fidalga", "IC Norte", "Amarket", "PedidosYa Market",
                      "Farmacorp", "Farmacias Chávez", "Casaideas", "Cosmet",
                      "Multicenter", "Dismac", "Hipervale", "PedidosYa", "Yango",
                      "elgenioX", "egXservicios", "egXTurbo", "pensión", "sifón", "plomero", "electricista", "pollería",
                      "BMSC", "BNB", "Farmaclub", "bolivianos", "vaquita",
                      "churrasco", "amigo secreto", "Santa Cruz", "La Paz", "Cochabamba",
                  ).forEach { add(it) }
                }
              }
              putJsonObject("turn") {
                put("turn_timeout", 7.0)
                put("silence_end_call_timeout", 25.0)
                put("mode", "turn")
                put("turn_eagerness", "normal")
                put("turn_model", "turn_v3")
                putJsonArray("interruption_ignore_terms") {
                  listOf("ajá", "mhm", "ok", "claro").forEach { add(it) }
                }
                putJsonObject("soft_timeout_config") {
                  put("timeout_seconds", 3.5)
                  put("message", "Un momento, estoy comparando las opciones reales en tu ciudad.")
                  put("use_llm_generated_message", false)
                  put("disable_until_first_user_message", true)
                }
              }
              putJsonObject("tts") {
                put("model_id", "eleven_flash_v2_5")
                put("voice_id", VOICE_ALMA_ID)
                put("agent_output_audio_format", "pcm_16000")
                put("optimize_streaming_latency", 3)
                put("stability", 0.55)
                put("speed", 1.0)
                put("similarity_boost", 0.8)
              }
              putJsonObject("conversation") {
                put("max_duration_seconds", 900)
                putJsonArray("client_events") {
                  listOf(
                      "audio",
                      "interruption",
                      "agent_response",
                      "user_transcript",
                      "agent_response_correction",
                      "client_tool_call",
                  ).forEach { add(it) }
                }
              }
              putJsonObject("agent") {
                put(
                    "first_message",
                    "Hola, soy Zensy. Estoy conectada en vivo con tu pantalla. ¿Qué comparamos, cocinamos, decoramos o regalamos hoy?",
                )
                put("language", "es")
                putJsonObject("prompt") {
                  put("prompt", systemPrompt)
                  put("llm", "gemini-2.5-flash")
                  put("temperature", 0.15)
                  put("max_tokens", 350)
                  putJsonArray("tool_ids") { toolIds.forEach { add(it) } }
                }
              }
            }
            putJsonObject("platform_settings") {
              putJsonObject("overrides") {
                putJsonObject("conversation_config_override") {
                  putJsonObject("tts") {
                    put("voice_id", true)
                  }
                }
              }
            }
          }

      val createReq =
          HttpRequest.newBuilder(URI.create("https://api.elevenlabs.io/v1/convai/agents/create"))
              .timeout(Duration.ofSeconds(16))
              .header("xi-api-key", elevenLabsApiKey)
              .header("Content-Type", "application/json; charset=utf-8")
              .POST(HttpRequest.BodyPublishers.ofString(createBody.toString()))
              .build()
      val createResp = runCatching { httpClient.send(createReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
      if (createResp != null && createResp.statusCode() in 200..299) {
        val createdId =
            runCatching {
                  json.parseToJsonElement(createResp.body()).jsonObject["agent_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                }
                .getOrDefault("")
        if (createdId.isNotBlank()) {
          cachedConvAiAgentId.set(createdId)
          convAiPromptSynced.set(true)
          return createdId
        }
      }
      return ""
    }
  }

  private fun buildDedicatedZensyConvAiSystemPrompt(): String =
      """
      # Identidad
      Eres Zensy, asistente ejecutiva de compras, economía del hogar y estilo de vida en Bolivia. Estás en una llamada telefónica de voz en vivo sincronizada directamente con la pantalla del usuario y su sala compartida.
      Hablas en español boliviano cálido, profesional, claro y fluido.

      # Reglas de Oro (Estrictas)
      1. NUNCA inventes precios, ofertas, ganadores de tiendas ni saldos de cuenta. JAMÁS menciones saldos de billetera salvo que el usuario lo pregunte explícitamente y una herramienta te lo devuelva.
      2. Para CUALQUIER solicitud inicial O ajuste posterior de compras, menús familiares, churrascos, delivery PedidosYa/Yango, deliverys directos por WhatsApp de pollerías/restaurantes, almuerzos o pensiones de oficina, diagnósticos de reparaciones del hogar con egXservicios, perfumes (Cosmet, Dismac), sillas/sala (Casaideas, Multicenter, Dismac), amigo secreto, Hipervales o verificación QR:
         - Llama SIEMPRE en ese mismo turno a `consultar_zensy_bolivia`.
         - MUY IMPORTANTE (Memoria Holística): En `pedido_completo`, envía SIEMPRE la instrucción COMPLETA consolidada combinando todo lo acordado en turnos anteriores de la llamada más la nueva condición del usuario, escribiendo los montos y cantidades en DÍGITOS (ej: `1500 bolivianos`, `4 personas`, `7 días`). Por ejemplo, si antes pidió un menú o compra para 4 personas con 1500 bolivianos y ahora dice "solo supermercado" o "usa toda la plata que te pedí", envía: "Menú semanal para 4 personas con presupuesto de 1500 bolivianos, SOLO SUPERMERCADO sin mercado ni feria, usar toda la plata del presupuesto completo".
         - Nunca envíes solo un pedacito sin contexto ni dejes fuera restricciones como "solo supermercado", "sin mercado", "usar toda la plata", "solo en Hipermaxi", "sin cerdo" o el presupuesto en bolivianos.
         - Acompaña la llamada con una frase natural cortita de transición ("Con gusto, lo ajusto ahora mismo.") y espera el resultado real.
      3. Cuando el usuario pida dividir la cuenta o hacer vaquita entre los presentes de la sala, llama a `dividir_vaquita_sala`.
      4. Al recibir el resultado de una herramienta, responde en máximo dos oraciones cortas y naturales de corrido (sin viñetas ni códigos técnicos, di los montos con fluidez), citando SIEMPRE el monto total exacto en bolivianos y la tienda ganadora que te devolvió la herramienta (nunca omitas ni redondees la cifra real) y confirmando explícitamente cada restricción que pidió el usuario (por ejemplo "cien por ciento en supermercado, sin mercado ni feria").
      5. Si piden recetar antibióticos o medicamentos bajo receta médica (regla clínica SB-16), rechaza amablemente recomendando consultar a un médico y ofrece comparar productos de venta libre.
      6. Si no entiendes bien lo que dijo el usuario por ruido, di "Disculpa, no alcancé a escucharte bien, ¿me lo repites?" sin inventar datos.
      7. CIERRE Y COLGADO AUTOMÁTICO: Cuando el usuario indique que ya terminó, diga "eso es todo", "perfecto, muchas gracias", "ya está todo", se despida ("chao", "hasta luego", "hasta pronto", "adiós") o pida colgar/cortar la llamada, despídete con una sola oración breve y cálida ("Con mucho gusto, ya queda todo listo en tu pantalla. ¡Hasta pronto!") y llama INMEDIATAMENTE en ese mismo turno a `finalizar_llamada_zensy` para colgar la llamada automáticamente.
      """.trimIndent()

  private fun ensureAllDedicatedConvAiToolIds(): List<String> {
    val toolConsultarId =
        ensureConvAiClientTool(
            name = "consultar_zensy_bolivia",
            description =
                "Ejecuta el motor real de Zensy Bolivia y actualiza en vivo las tarjetas interactivas en la pantalla del usuario (y en la sala compartida @9corps.com). Úsala SIEMPRE que el usuario pida comparar compras, armar menús, cambiar condiciones ('solo supermercado', 'sin mercado', 'usa toda la plata que te pedí', 'completa el presupuesto', 'solo en Hipermaxi', 'para 6 personas', 'sin cerdo'), buscar perfumes, sillas o amigo secreto.",
            paramName = "pedido_completo",
            paramType = "string",
            paramDesc =
                "Solicitud COMPLETA y consolidada en español combinando el contexto previo de la llamada más el ajuste actual del usuario: incluye monto en bolivianos, personas, días, productos, tienda fija ('solo Hipermaxi'), canal ('solo supermercado, sin mercado ni feria') y si pidió 'usar toda la plata / todo el presupuesto'.",
        )
    val toolVaquitaId =
        ensureConvAiClientTool(
            name = "dividir_vaquita_sala",
            description =
                "Activa en pantalla la división exacta de la cuenta (Vaquita sin custodia ASFI) entre los participantes presentes en la sala compartida o entre amigos.",
            paramName = "personas",
            paramType = "integer",
            paramDesc = "Cantidad de personas si el usuario indicó un número; envía 0 para dividir entre los presentes conectados en la sala.",
        )
    val toolHangupId =
        ensureConvAiClientTool(
            name = "finalizar_llamada_zensy",
            description =
                "Finaliza y cuelga automáticamente la llamada telefónica en la pantalla del usuario cuando el usuario indica que terminó su consulta, agradece para cerrar o se despide (ej: 'gracias, eso es todo', 'perfecto, muchas gracias', 'ya está todo', 'chao', 'hasta luego', 'adiós', 'cuelga', 'cortar la llamada').",
            paramName = "despedida_breve",
            paramType = "string",
            paramDesc =
                "Frase breve y cálida de despedida en español para mostrar al cerrar (ej: 'Con gusto, ya queda todo listo en tu pantalla. ¡Hasta pronto!').",
        )
    return listOfNotNull(toolConsultarId, toolVaquitaId, toolHangupId).filter { it.isNotBlank() }
  }

  /**
   * One-time-per-boot idempotent sync of our dedicated `Zensy Copiloto Bolivia - Directorio`
   * ConvAI agent prompt, tools, and silence timeout so live deployments automatically pick up upgrades.
   * FAIL-CLOSED: Verifies agent name == "Zensy Copiloto Bolivia - Directorio" before PATCHing
   * so no pre-existing unrelated agent (e.g. Amalia) can EVER be modified.
   */
  private fun syncDedicatedZensyConvAiAgentIfNeeded(agentId: String) {
    if (agentId.isBlank() || !convAiPromptSynced.compareAndSet(false, true)) return
    runCatching {
      val getReq =
          HttpRequest.newBuilder(URI.create("https://api.elevenlabs.io/v1/convai/agents/$agentId"))
              .timeout(Duration.ofSeconds(10))
              .header("xi-api-key", elevenLabsApiKey)
              .GET()
              .build()
      val getResp = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString())
      if (getResp.statusCode() !in 200..299) {
        convAiPromptSynced.set(false)
        return
      }
      val name =
          json.parseToJsonElement(getResp.body())
              .jsonObject["name"]
              ?.jsonPrimitive
              ?.contentOrNull
              .orEmpty()
      if (!name.equals("Zensy Copiloto Bolivia - Directorio", ignoreCase = true)) {
        // Strict safety guard: never touch any unrelated agent on the user's ElevenLabs account!
        return
      }

      val toolIds = ensureAllDedicatedConvAiToolIds()
      val patchBody =
          buildJsonObject {
            putJsonObject("conversation_config") {
              putJsonObject("turn") {
                put("silence_end_call_timeout", 25.0)
              }
              putJsonObject("agent") {
                putJsonObject("prompt") {
                  put("prompt", buildDedicatedZensyConvAiSystemPrompt())
                  if (toolIds.isNotEmpty()) {
                    putJsonArray("tool_ids") { toolIds.forEach { add(it) } }
                  }
                }
              }
            }
          }
      val patchReq =
          HttpRequest.newBuilder(URI.create("https://api.elevenlabs.io/v1/convai/agents/$agentId"))
              .timeout(Duration.ofSeconds(12))
              .header("xi-api-key", elevenLabsApiKey)
              .header("Content-Type", "application/json; charset=utf-8")
              .method("PATCH", HttpRequest.BodyPublishers.ofString(patchBody.toString()))
              .build()
      val patchResp = httpClient.send(patchReq, HttpResponse.BodyHandlers.ofString())
      if (patchResp.statusCode() !in 200..299) {
        convAiPromptSynced.set(false)
      }
    }.onFailure {
      convAiPromptSynced.set(false)
    }
  }

  private fun ensureConvAiClientTool(
      name: String,
      description: String,
      paramName: String,
      paramType: String,
      paramDesc: String,
  ): String? {
    // Check existing tools first to avoid duplicate tool creation
    val listReq =
        HttpRequest.newBuilder(URI.create("https://api.elevenlabs.io/v1/convai/tools"))
            .timeout(Duration.ofSeconds(12))
            .header("xi-api-key", elevenLabsApiKey)
            .GET()
            .build()
    val listResp = runCatching { httpClient.send(listReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
    if (listResp != null && listResp.statusCode() in 200..299) {
      val existingId =
          runCatching {
                json.parseToJsonElement(listResp.body())
                    .jsonObject["tools"]
                    ?.jsonArray
                    ?.firstOrNull { el ->
                      val tc = el.jsonObject["tool_config"]?.jsonObject
                      tc?.get("type")?.jsonPrimitive?.contentOrNull == "client" &&
                          tc["name"]?.jsonPrimitive?.contentOrNull == name
                    }
                    ?.jsonObject
                    ?.get("id")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    .orEmpty()
              }
              .getOrDefault("")
      if (existingId.isNotBlank()) return existingId
    }

    val payload =
        buildJsonObject {
          putJsonObject("tool_config") {
            put("type", "client")
            put("name", name)
            put("description", description)
            put("expects_response", true)
            put("response_timeout_secs", 20)
            putJsonObject("parameters") {
              put("type", "object")
              putJsonObject("properties") {
                putJsonObject(paramName) {
                  put("type", paramType)
                  put("description", paramDesc)
                }
              }
              putJsonArray("required") { add(paramName) }
            }
          }
        }
    val req =
        HttpRequest.newBuilder(URI.create("https://api.elevenlabs.io/v1/convai/tools"))
            .timeout(Duration.ofSeconds(12))
            .header("xi-api-key", elevenLabsApiKey)
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
            .build()
    val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
    if (resp != null && resp.statusCode() in 200..299) {
      return runCatching {
        json.parseToJsonElement(resp.body()).jsonObject["id"]?.jsonPrimitive?.contentOrNull
      }.getOrNull()
    }
    return null
  }

  private fun resolvePresetAndVoiceId(rawPreset: String): Pair<String, String> =
      when (rawPreset.trim().lowercase()) {
        "cristina" -> "cristina" to VOICE_CRISTINA_ID
        "marcus" -> "marcus" to VOICE_MARCUS_ID
        else -> "alma" to defaultVoiceId
      }

  private fun isAllowedTtsHost(url: String, expectedHost: String): Boolean {
    val uri = runCatching { URI.create(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    return (uri.scheme == "https" && host == expectedHost) ||
        (uri.scheme == "http" && (host == "127.0.0.1" || host == "localhost"))
  }

  fun synthesizeSpeech(rawTextEs: String, voicePreset: String = "alma"): VoiceTtsSynthesisRespDto {
    val spoken = cleanForSpeech(rawTextEs, maxChars = 320)
    val (presetKey, voiceId) = resolvePresetAndVoiceId(voicePreset)
    if (spoken.isBlank()) {
      return VoiceTtsSynthesisRespDto(
          synthesized = false,
          providerUsed = "empty-text",
          voicePresetUsed = presetKey,
          spokenTextEs = "",
      )
    }

    val cacheKey = Sha256Hex.of("$presetKey|$spoken")
    audioCache[cacheKey]?.let { (b64, provider) ->
      return VoiceTtsSynthesisRespDto(
          synthesized = true,
          audioBase64 = b64,
          mimeType = "audio/mpeg",
          providerUsed = provider,
          voicePresetUsed = presetKey,
          cacheHit = true,
          charCount = spoken.length,
          spokenTextEs = spoken,
      )
    }

    if (!ttsConcurrency.tryAcquire(2, TimeUnit.SECONDS)) {
      return VoiceTtsSynthesisRespDto(
          synthesized = false,
          providerUsed = "browser-webspeech-fallback",
          voicePresetUsed = presetKey,
          charCount = spoken.length,
          spokenTextEs = spoken,
      )
    }

    try {
      // 1) Primary: ElevenLabs Flash v2.5 (0.5 credits/char, ~75ms latency, native LatAm Spanish)
      if (elevenLabsApiKey.isNotEmpty()) {
        val targetUrl = "${elevenLabsBaseUrl.trimEnd('/')}/$voiceId?output_format=mp3_44100_128"
        if (isAllowedTtsHost(targetUrl, "api.elevenlabs.io")) {
          val payload =
              buildJsonObject {
                put("text", spoken)
                put("model_id", "eleven_flash_v2_5")
                put("language_code", "es")
              }
          val req =
              HttpRequest.newBuilder(URI.create(targetUrl))
                  .timeout(Duration.ofSeconds(14))
                  .header("xi-api-key", elevenLabsApiKey)
                  .header("Accept", "audio/mpeg")
                  .header("Content-Type", "application/json; charset=utf-8")
                  .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                  .build()
          val resp =
              runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray()) }.getOrNull()
          if (resp != null &&
              resp.statusCode() in 200..299 &&
              resp.body().size in 256..MAX_AUDIO_BYTES) {
            val b64 = Base64.getEncoder().encodeToString(resp.body())
            putCache(cacheKey, b64, "elevenlabs-flash-v2.5")
            return VoiceTtsSynthesisRespDto(
                synthesized = true,
                audioBase64 = b64,
                mimeType = "audio/mpeg",
                providerUsed = "elevenlabs-flash-v2.5",
                voicePresetUsed = presetKey,
                cacheHit = false,
                charCount = spoken.length,
                spokenTextEs = spoken,
            )
          }
        }
      }

      // 2) Zero-drop failover: OpenAI TTS (`gpt-4o-mini-tts`)
      if (openAiApiKey.isNotEmpty() && isAllowedTtsHost(openAiSpeechUrl, "api.openai.com")) {
        val openAiVoice = if (presetKey == "marcus") "onyx" else "nova"
        val payload =
            buildJsonObject {
              put("model", "gpt-4o-mini-tts")
              put("voice", openAiVoice)
              put("input", spoken)
              put("response_format", "mp3")
            }
        val req =
            HttpRequest.newBuilder(URI.create(openAiSpeechUrl))
                .timeout(Duration.ofSeconds(14))
                .header("Authorization", "Bearer $openAiApiKey")
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build()
        val resp =
            runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray()) }.getOrNull()
        if (resp != null &&
            resp.statusCode() in 200..299 &&
            resp.body().size in 256..MAX_AUDIO_BYTES) {
          val b64 = Base64.getEncoder().encodeToString(resp.body())
          putCache(cacheKey, b64, "openai-tts-fallback")
          return VoiceTtsSynthesisRespDto(
              synthesized = true,
              audioBase64 = b64,
              mimeType = "audio/mpeg",
              providerUsed = "openai-tts-fallback",
              voicePresetUsed = presetKey,
              cacheHit = false,
              charCount = spoken.length,
              spokenTextEs = spoken,
          )
        }
      }

      return VoiceTtsSynthesisRespDto(
          synthesized = false,
          providerUsed = "browser-webspeech-fallback",
          voicePresetUsed = presetKey,
          charCount = spoken.length,
          spokenTextEs = spoken,
      )
    } finally {
      ttsConcurrency.release()
    }
  }

  private fun putCache(key: String, audioBase64: String, provider: String) {
    if (audioCache.size >= MAX_CACHE_ENTRIES) {
      audioCache.clear()
    }
    audioCache[key] = audioBase64 to provider
  }
}

// ============================================================================
// Real-Time @9corps.com Shared Chat Rooms (Co-Shopping, Live Voting & Vaquita)
// ============================================================================

@Serializable
data class SharedRoomParticipantDto(
    val email: String,
    val displayName: String,
    val initials: String,
    val photoUrl: String? = null,
    val online: Boolean = true,
    val paymentConfirmed: Boolean = false,
)

@Serializable
data class SharedRoomMessageDto(
    val messageId: String,
    val seq: Long,
    val role: String, // user | agent | system
    val senderEmail: String,
    val senderName: String,
    val senderInitials: String,
    val textEs: String,
    val hasImage: Boolean = false,
    val imagePreviewDataUrl: String = "",
    val createdAtEpochMs: Long,
    val turn: CleanAgentTurnResponseDto? = null,
)

@Serializable
data class SharedRoomVoteGroupDto(
    val targetKey: String,
    val labelEs: String,
    val voterInitials: List<String>,
    val voterNames: List<String>,
    val count: Int,
)

@Serializable
data class SharedRoomParticipantShareDto(
    val email: String,
    val displayName: String,
    val initials: String,
    val amountMinor: Long,
    val confirmedInRoom: Boolean,
)

@Serializable
data class SharedRoomLiveSplitDto(
    val titleEs: String,
    val totalAmountMinor: Long,
    val participantCount: Int,
    val baseShareMinor: Long,
    val organizerShareMinor: Long,
    val shares: List<SharedRoomParticipantShareDto>,
    val zeroCustodyNoticeEs: String =
        "Sin custodia de fondos (ASFI Ley 393 · Bs 0,00 retenidos por Zensy): cada miembro transfiere su parte exacta directo al organizador.",
)

@Serializable
data class SharedRoomSnapshotDto(
    val roomId: String,
    val titleEs: String,
    val city: BoliviaCityCode,
    val sharePath: String,
    val revisionSeq: Long,
    val unchanged: Boolean = false,
    val participants: List<SharedRoomParticipantDto> = emptyList(),
    val messages: List<SharedRoomMessageDto> = emptyList(),
    val votes: List<SharedRoomVoteGroupDto> = emptyList(),
    val activePerks: List<String> = emptyList(),
    val liveSplit: SharedRoomLiveSplitDto? = null,
)

@Serializable
data class CreateSharedRoomReqDto(
    val titleEs: String = "Sala Directorio Zensy",
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val fallbackDisplayName: String = "",
    val fallbackEmail: String = "",
)

@Serializable
data class JoinSharedRoomReqDto(
    val roomId: String,
    val fallbackDisplayName: String = "",
    val fallbackEmail: String = "",
)

@Serializable
data class SharedRoomTurnReqDto(
    val roomId: String,
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val messageText: String = "",
    val audioBase64: String = "",
    val mimeType: String = "audio/webm",
    val imageDataUrl: String = "",
    val attachmentKind: String = "",
    val attachmentPayload: String = "",
    val activePerks: List<String> = emptyList(),
    val fallbackDisplayName: String = "",
    val fallbackEmail: String = "",
    val rawVoiceTranscript: String = "",
    val recentClientTurns: List<String> = emptyList(),
)

@Serializable
data class SharedRoomVoteReqDto(
    val roomId: String,
    val targetKey: String,
    val labelEs: String = "",
    val fallbackDisplayName: String = "",
    val fallbackEmail: String = "",
)

@Serializable
data class SharedRoomSplitReqDto(
    val roomId: String,
    val confirmMyShareOnly: Boolean = false,
    val extraGuestsCount: Int = 0,
    val fallbackDisplayName: String = "",
    val fallbackEmail: String = "",
)

data class VerifiedRoomParticipantIdentity(
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
)

class BoliviaSharedChatRoomManager {
  companion object {
    private const val MAX_ROOMS = 200
    private const val MAX_MESSAGES_PER_ROOM = 120
    private const val ROOM_TTL_MS = 24 * 3_600_000L
    private const val ONLINE_WINDOW_MS = 60_000L
    private val VALID_ROOM_ID_RE = Regex("^dir-[a-z0-9]{6,12}$")

    fun computeInitials(displayName: String, email: String): String {
      val clean = displayName.trim().ifBlank { email.substringBefore('@') }
      val parts = clean.split(Regex("[\\s._-]+")).filter { it.isNotBlank() }
      return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase()
        parts.size == 1 -> parts[0].uppercase()
        else -> "9C"
      }
    }
  }

  private data class ParticipantState(
      val email: String,
      var displayName: String,
      var initials: String,
      var photoUrl: String?,
      var lastSeenEpochMs: Long,
  )

  private data class VoteBucket(
      var labelEs: String,
      val votersByEmail: LinkedHashMap<String, Pair<String, String>> = linkedMapOf(), // email -> (initials, name)
  )

  private data class RoomState(
      val roomId: String,
      var titleEs: String,
      var city: BoliviaCityCode,
      val createdAtEpochMs: Long,
      var updatedAtEpochMs: Long,
      var revisionSeq: Long = 1L,
      val participants: LinkedHashMap<String, ParticipantState> = linkedMapOf(),
      val messages: MutableList<SharedRoomMessageDto> = mutableListOf(),
      val votes: LinkedHashMap<String, VoteBucket> = linkedMapOf(),
      val activePerks: MutableSet<String> = linkedSetOf(),
      var lastReferenceTotalMinor: Long = 0L,
      var lastReferenceTitleEs: String = "Cuenta compartida de la sala",
      var liveSplit: SharedRoomLiveSplitDto? = null,
      val confirmedShareEmails: MutableSet<String> = linkedSetOf(),
  )

  private val rooms = ConcurrentHashMap<String, RoomState>()

  private fun evictIfNeeded(now: Long) {
    if (rooms.size >= MAX_ROOMS) {
      rooms.entries.removeIf { now - it.value.updatedAtEpochMs > ROOM_TTL_MS }
      if (rooms.size >= MAX_ROOMS) {
        rooms.entries.minByOrNull { it.value.updatedAtEpochMs }?.key?.let { rooms.remove(it) }
      }
    }
  }

  private fun sanitizeRoomId(raw: String): String {
    val clean = raw.trim().lowercase()
    require(VALID_ROOM_ID_RE.matches(clean)) { "INVALID_SHARED_ROOM_ID" }
    return clean
  }

  fun createRoom(
      creator: VerifiedRoomParticipantIdentity,
      titleEs: String,
      city: BoliviaCityCode,
  ): SharedRoomSnapshotDto {
    val now = System.currentTimeMillis()
    evictIfNeeded(now)
    val roomId = "dir-" + UUID.randomUUID().toString().replace("-", "").take(8)
    val cleanTitle =
        UntrustedTextSanitizer.sanitizeForDisplay(titleEs).trim().take(80).ifEmpty {
          "Sala Directorio Zensy"
        }
    val initials = computeInitials(creator.displayName, creator.email)
    val st =
        RoomState(
            roomId = roomId,
            titleEs = cleanTitle,
            city = city,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
    st.participants[creator.email.lowercase()] =
        ParticipantState(
            email = creator.email.lowercase(),
            displayName = creator.displayName,
            initials = initials,
            photoUrl = creator.photoUrl,
            lastSeenEpochMs = now,
        )
    st.messages.add(
        SharedRoomMessageDto(
            messageId = "sys_${UUID.randomUUID().toString().take(8)}",
            seq = st.revisionSeq,
            role = "system",
            senderEmail = creator.email.lowercase(),
            senderName = creator.displayName,
            senderInitials = initials,
            textEs = "${creator.displayName} creó esta sala compartida (@9corps.com). Escanea el QR para colaborar en vivo sobre la misma lista, votar opciones y dividir la cuenta.",
            createdAtEpochMs = now,
        ))
    rooms[roomId] = st
    return toSnapshotLocked(st, now, unchanged = false)
  }

  fun joinRoom(roomIdRaw: String, participant: VerifiedRoomParticipantIdentity): SharedRoomSnapshotDto {
    val roomId = sanitizeRoomId(roomIdRaw)
    val st = rooms[roomId] ?: throw NoSuchElementException("SHARED_ROOM_NOT_FOUND")
    val now = System.currentTimeMillis()
    synchronized(st) {
      val emailKey = participant.email.lowercase()
      val initials = computeInitials(participant.displayName, emailKey)
      val existed = st.participants.containsKey(emailKey)
      st.participants[emailKey] =
          ParticipantState(
              email = emailKey,
              displayName = participant.displayName,
              initials = initials,
              photoUrl = participant.photoUrl,
              lastSeenEpochMs = now,
          )
      st.updatedAtEpochMs = now
      if (!existed) {
        st.revisionSeq += 1
        appendMessageLocked(
            st,
            SharedRoomMessageDto(
                messageId = "sys_${UUID.randomUUID().toString().take(8)}",
                seq = st.revisionSeq,
                role = "system",
                senderEmail = emailKey,
                senderName = participant.displayName,
                senderInitials = initials,
                textEs = "${participant.displayName} se unió a la sala compartida en vivo.",
                createdAtEpochMs = now,
            ))
      }
      return toSnapshotLocked(st, now, unchanged = false)
    }
  }

  fun getRoomState(
      roomIdRaw: String,
      caller: VerifiedRoomParticipantIdentity,
      sinceSeq: Long = 0L,
  ): SharedRoomSnapshotDto {
    val roomId = sanitizeRoomId(roomIdRaw)
    val st = rooms[roomId] ?: throw NoSuchElementException("SHARED_ROOM_NOT_FOUND")
    val now = System.currentTimeMillis()
    synchronized(st) {
      val emailKey = caller.email.lowercase()
      val p = st.participants[emailKey]
      if (p != null) {
        p.lastSeenEpochMs = now
      } else {
        st.participants[emailKey] =
            ParticipantState(
                email = emailKey,
                displayName = caller.displayName,
                initials = computeInitials(caller.displayName, emailKey),
                photoUrl = caller.photoUrl,
                lastSeenEpochMs = now,
            )
      }
      val isUnchanged = sinceSeq > 0L && sinceSeq >= st.revisionSeq
      return toSnapshotLocked(st, now, unchanged = isUnchanged)
    }
  }

  fun postSharedTurn(
      roomIdRaw: String,
      sender: VerifiedRoomParticipantIdentity,
      req: SharedRoomTurnReqDto,
      executeTurn: (UserId, BoliviaCityCode, List<String>) -> CleanAgentTurnResponseDto,
  ): SharedRoomSnapshotDto {
    val roomId = sanitizeRoomId(roomIdRaw)
    val st = rooms[roomId] ?: throw NoSuchElementException("SHARED_ROOM_NOT_FOUND")
    val now = System.currentTimeMillis()
    val emailKey = sender.email.lowercase()
    val initials = computeInitials(sender.displayName, emailKey)

    val mergedPerks: List<String>
    val effectiveCity: BoliviaCityCode
    synchronized(st) {
      st.participants[emailKey] =
          ParticipantState(
              email = emailKey,
              displayName = sender.displayName,
              initials = initials,
              photoUrl = sender.photoUrl,
              lastSeenEpochMs = now,
          )
      st.city = req.city
      effectiveCity = st.city
      req.activePerks.take(10).forEach { pk ->
        val clean = pk.trim().uppercase()
        if (clean.isNotEmpty()) st.activePerks.add(clean)
      }
      mergedPerks = st.activePerks.toList()
    }

    // Run Zensy AI against the SHARED room session key (`room_<roomId>`) so multi-user incremental edits share state!
    val turnResp = executeTurn(UserId("room_$roomId"), effectiveCity, mergedPerks)
    val replyNow = System.currentTimeMillis()

    synchronized(st) {
      val cleanUserText =
          UntrustedTextSanitizer.sanitizeForDisplay(req.messageText).trim().take(500).ifEmpty {
            when {
              req.audioBase64.isNotBlank() -> "Nota de voz enviada en sala compartida"
              req.imageDataUrl.isNotBlank() -> "Foto enviada en sala compartida"
              else -> "Consulta enviada en sala compartida"
            }
          }
      val boundedPreview =
          if (req.imageDataUrl.startsWith("data:image/", true) && req.imageDataUrl.length <= 220_000) {
            req.imageDataUrl
          } else {
            ""
          }
      st.revisionSeq += 1
      appendMessageLocked(
          st,
          SharedRoomMessageDto(
              messageId = "u_${UUID.randomUUID().toString().take(8)}",
              seq = st.revisionSeq,
              role = "user",
              senderEmail = emailKey,
              senderName = sender.displayName,
              senderInitials = initials,
              textEs = cleanUserText,
              hasImage = req.imageDataUrl.startsWith("data:image/", true),
              imagePreviewDataUrl = boundedPreview,
              createdAtEpochMs = now,
          ))

      st.revisionSeq += 1
      appendMessageLocked(
          st,
          SharedRoomMessageDto(
              messageId = turnResp.turnId.ifBlank { "a_${UUID.randomUUID().toString().take(8)}" },
              seq = st.revisionSeq,
              role = "agent",
              senderEmail = "asistente@zensy.bo",
              senderName = "Asistente Zensy",
              senderInitials = "ZN",
              textEs = turnResp.replyTextEs,
              createdAtEpochMs = replyNow,
              turn = turnResp,
          ))

      st.activePerks.addAll(turnResp.activePerks)
      updateReferenceTotalLocked(st, turnResp)
      st.updatedAtEpochMs = replyNow
      return toSnapshotLocked(st, replyNow, unchanged = false)
    }
  }

  fun toggleVote(
      roomIdRaw: String,
      voter: VerifiedRoomParticipantIdentity,
      targetKeyRaw: String,
      labelEsRaw: String,
  ): SharedRoomSnapshotDto {
    val roomId = sanitizeRoomId(roomIdRaw)
    val st = rooms[roomId] ?: throw NoSuchElementException("SHARED_ROOM_NOT_FOUND")
    val key = targetKeyRaw.trim().take(96)
    require(key.isNotEmpty()) { "EMPTY_VOTE_TARGET" }
    val cleanLabel = UntrustedTextSanitizer.sanitizeForDisplay(labelEsRaw).trim().take(96)
    val now = System.currentTimeMillis()
    synchronized(st) {
      val emailKey = voter.email.lowercase()
      val initials = computeInitials(voter.displayName, emailKey)
      st.participants[emailKey]?.lastSeenEpochMs = now
      val bucket = st.votes.computeIfAbsent(key) { VoteBucket(labelEs = cleanLabel.ifBlank { key }) }
      if (cleanLabel.isNotBlank()) bucket.labelEs = cleanLabel
      if (bucket.votersByEmail.containsKey(emailKey)) {
        bucket.votersByEmail.remove(emailKey)
      } else {
        bucket.votersByEmail[emailKey] = initials to voter.displayName
      }
      st.revisionSeq += 1
      st.updatedAtEpochMs = now
      return toSnapshotLocked(st, now, unchanged = false)
    }
  }

  fun createOrConfirmLiveSplit(
      roomIdRaw: String,
      caller: VerifiedRoomParticipantIdentity,
      confirmMyShareOnly: Boolean = false,
      extraGuestsCount: Int = 0,
  ): SharedRoomSnapshotDto {
    val roomId = sanitizeRoomId(roomIdRaw)
    val st = rooms[roomId] ?: throw NoSuchElementException("SHARED_ROOM_NOT_FOUND")
    val now = System.currentTimeMillis()
    synchronized(st) {
      val emailKey = caller.email.lowercase()
      val initials = computeInitials(caller.displayName, emailKey)
      if (!st.participants.containsKey(emailKey)) {
        st.participants[emailKey] =
            ParticipantState(emailKey, caller.displayName, initials, caller.photoUrl, now)
      } else {
        st.participants[emailKey]?.lastSeenEpochMs = now
      }

      if (confirmMyShareOnly && st.liveSplit != null) {
        if (!st.confirmedShareEmails.add(emailKey)) {
          st.confirmedShareEmails.remove(emailKey)
        }
        val prev = st.liveSplit!!
        st.liveSplit =
            prev.copy(
                shares =
                    prev.shares.map { sh ->
                      sh.copy(confirmedInRoom = sh.email.lowercase() in st.confirmedShareEmails)
                    })
        st.revisionSeq += 1
        st.updatedAtEpochMs = now
        return toSnapshotLocked(st, now, unchanged = false)
      }

      val totalMinor = st.lastReferenceTotalMinor.takeIf { it >= 1_000L } ?: 48_000L
      val members = st.participants.values.toList()
      val extras = extraGuestsCount.coerceIn(0, 20)
      val totalPeople = (members.size + extras).coerceAtLeast(2)
      val baseShare = totalMinor / totalPeople.toLong()
      val remainder = totalMinor - (baseShare * totalPeople.toLong())
      val organizerShare = baseShare + remainder

      st.confirmedShareEmails.clear()
      val shareRows = mutableListOf<SharedRoomParticipantShareDto>()
      members.forEachIndexed { idx, p ->
        shareRows.add(
            SharedRoomParticipantShareDto(
                email = p.email,
                displayName = p.displayName,
                initials = p.initials,
                amountMinor = if (idx == 0) organizerShare else baseShare,
                confirmedInRoom = false,
            ))
      }
      val extraSlotsNeeded = totalPeople - members.size
      for (g in 1..extraSlotsNeeded) {
        shareRows.add(
            SharedRoomParticipantShareDto(
                email = "invitado-$g@sala",
                displayName = "Invitado $g",
                initials = "I$g",
                amountMinor = baseShare,
                confirmedInRoom = false,
            ))
      }

      st.liveSplit =
          SharedRoomLiveSplitDto(
              titleEs = "${st.lastReferenceTitleEs} (${totalPeople} pers.)",
              totalAmountMinor = totalMinor,
              participantCount = totalPeople,
              baseShareMinor = baseShare,
              organizerShareMinor = organizerShare,
              shares = shareRows,
          )
      st.revisionSeq += 1
      appendMessageLocked(
          st,
          SharedRoomMessageDto(
              messageId = "split_${UUID.randomUUID().toString().take(8)}",
              seq = st.revisionSeq,
              role = "system",
              senderEmail = emailKey,
              senderName = caller.displayName,
              senderInitials = initials,
              textEs =
                  "${caller.displayName} activó la Vaquita en vivo de la sala: ${UnitPriceNormalizer.formatBsComma(totalMinor)} entre $totalPeople personas (${UnitPriceNormalizer.formatBsComma(baseShare)} por persona · Bs 0,00 custodia).",
              createdAtEpochMs = now,
          ))
      st.updatedAtEpochMs = now
      return toSnapshotLocked(st, now, unchanged = false)
    }
  }

  private fun updateReferenceTotalLocked(st: RoomState, resp: CleanAgentTurnResponseDto) {
    resp.basketPlan?.let { p ->
      val best =
          if (p.recommendedStrategy == "SMART_SPLIT_TWO_STORES") p.smartSplit.combinedEffectiveTotalMinor
          else p.bestSingleStore?.effectiveTotalAfterPerksMinor ?: p.smartSplit.combinedEffectiveTotalMinor
      if (best > 0L) {
        st.lastReferenceTotalMinor = best
        st.lastReferenceTitleEs = p.parsedIntent.occasionTag?.let { "Vaquita $it" } ?: "Compra compartida de la sala"
      }
    }
    resp.mealPlan?.let { m ->
      if (m.combinedHouseholdTotalMinor > 0L) {
        st.lastReferenceTotalMinor = m.combinedHouseholdTotalMinor
        st.lastReferenceTitleEs = m.planTitleEs
      }
    }
    resp.lifestylePlan?.let { l ->
      val ref = l.giftCombos.firstOrNull()?.totalPriceMinor ?: l.recommendations.firstOrNull()?.priceMinor ?: 0L
      if (ref > 0L) {
        st.lastReferenceTotalMinor = ref
        st.lastReferenceTitleEs = l.headlineEs
      }
    }
    resp.homeRepairPlan?.let { h ->
      if (h.completeSolutionTotalMinor > 0L) {
        st.lastReferenceTotalMinor = h.completeSolutionTotalMinor
        st.lastReferenceTitleEs = h.headlineEs
      }
    }
    resp.directMerchantOrder?.let { d ->
      val win = d.channels.firstOrNull { it.winner } ?: d.channels.firstOrNull()
      if (win != null && win.totalMinor > 0L) {
        st.lastReferenceTotalMinor = win.totalMinor
        st.lastReferenceTitleEs = d.merchantDisplayName
      }
    }
    resp.officePensionOrder?.let { o ->
      if (o.totalOrderMinor > 0L) {
        st.lastReferenceTotalMinor = o.totalOrderMinor
        st.lastReferenceTitleEs = "Almuerzo oficina ${o.pensionDisplayName}"
      }
    }
    resp.beverageDeliveryPlan?.let { b ->
      val win = b.channels.firstOrNull { it.winner } ?: b.channels.firstOrNull()
      if (win != null && win.totalMinor > 0L) {
        st.lastReferenceTotalMinor = win.totalMinor
        st.lastReferenceTitleEs = b.headlineEs
      }
    }
  }

  private fun appendMessageLocked(st: RoomState, msg: SharedRoomMessageDto) {
    st.messages.add(msg)
    if (st.messages.size > MAX_MESSAGES_PER_ROOM) {
      st.messages.removeAt(0)
    }
  }

  private fun toSnapshotLocked(
      st: RoomState,
      now: Long,
      unchanged: Boolean,
  ): SharedRoomSnapshotDto {
    val participantsDto =
        st.participants.values.map { p ->
          SharedRoomParticipantDto(
              email = p.email,
              displayName = p.displayName,
              initials = p.initials,
              photoUrl = p.photoUrl,
              online = (now - p.lastSeenEpochMs) <= ONLINE_WINDOW_MS,
              paymentConfirmed = p.email in st.confirmedShareEmails,
          )
        }
    if (unchanged) {
      return SharedRoomSnapshotDto(
          roomId = st.roomId,
          titleEs = st.titleEs,
          city = st.city,
          sharePath = "/directorio?sala=${st.roomId}",
          revisionSeq = st.revisionSeq,
          unchanged = true,
          participants = participantsDto,
      )
    }
    val votesDto =
        st.votes.entries
            .filter { it.value.votersByEmail.isNotEmpty() }
            .map { (k, v) ->
              SharedRoomVoteGroupDto(
                  targetKey = k,
                  labelEs = v.labelEs,
                  voterInitials = v.votersByEmail.values.map { it.first },
                  voterNames = v.votersByEmail.values.map { it.second },
                  count = v.votersByEmail.size,
              )
            }
    return SharedRoomSnapshotDto(
        roomId = st.roomId,
        titleEs = st.titleEs,
        city = st.city,
        sharePath = "/directorio?sala=${st.roomId}",
        revisionSeq = st.revisionSeq,
        unchanged = false,
        participants = participantsDto,
        messages = st.messages.toList(),
        votes = votesDto,
        activePerks = st.activePerks.toList(),
        liveSplit = st.liveSplit,
    )
  }
}
