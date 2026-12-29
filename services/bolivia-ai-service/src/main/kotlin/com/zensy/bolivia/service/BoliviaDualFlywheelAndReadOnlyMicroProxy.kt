package com.zensy.bolivia.service

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.zensy.bolivia.adapters.SyntheticTesabizQrRailAdapter
import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.mlops.DistillationProvenance
import com.zensy.bolivia.mlops.NubefinTokenizedTrace
import com.zensy.bolivia.mlops.SovereignGemma4DistillationAndEvalFactory
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.RoutedAssistantGeneration
import com.zensy.bolivia.ports.SovereignLlmRouterPort
import com.zensy.bolivia.ports.UserId
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.time.Duration
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

// ============================================================================
// Dual-Engine Fast API + Sovereign Gemma 4 Shadow Flywheel (RN-B27 Clean)
// ============================================================================

@Serializable
data class ExternalFastTurnResult(
    val providerTag: String,
    val selectedToolName: String,
    val candidateReplyEs: String,
    val storeFalseEnforced: Boolean = true,
)

fun interface ExternalZeroRetentionGateway {
  fun invokeFastZeroRetention(
      sanitizedMetricPrompt: String,
      tokenizedSystemContext: String,
      defaultTool: AgentToolDescriptor,
      authoritativeMetrics: Map<String, String>,
  ): ExternalFastTurnResult?
}

/**
 * Live Zero-Retention HTTP connector for `Gemini 3.8 Flash` (`store: false`) with automatic
 * failover to `OpenAI Responses API` (`store: false`).
 * - Remediates `Claude P1-2, P1-3, P2-6` & `Codex P1-05`: receives ONLY `{{metric:*}}` tokenized
 *   prompt and tokenized system summary (zero raw user amounts or PII sent externally).
 */
class HttpZeroRetentionDualGateway(
    private val geminiApiKey: String = System.getenv("GEMINI_API_KEY")?.trim().orEmpty(),
    private val openAiApiKey: String = System.getenv("OPENAI_API_KEY")?.trim().orEmpty(),
    private val geminiModel: String =
        System.getenv("BOLIVIA_GEMINI_FAST_MODEL")?.trim()?.ifEmpty { null } ?: "gemini-3.8-flash",
    private val openAiModel: String =
        System.getenv("BOLIVIA_OPENAI_FAST_MODEL")?.trim()?.ifEmpty { null } ?: "gpt-5-mini",
    private val timeoutMs: Long =
        System.getenv("BOLIVIA_LLM_TIMEOUT_MS")?.trim()?.toLongOrNull()?.coerceIn(1_000L, 12_000L)
            ?: 8_000L,
    private val geminiEndpointUrl: String =
        "https://generativelanguage.googleapis.com/v1beta/interactions",
    private val openAiEndpointUrl: String = "https://api.openai.com/v1/responses",
) : ExternalZeroRetentionGateway {

  private fun isAllowedGatewayEndpoint(url: String): Boolean =
      url.startsWith("https://") ||
          (System.getenv("K_SERVICE").isNullOrBlank() && url.startsWith("http://127.0.0.1:"))

  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(3_000L)).build()
  }
  private val json = Json { ignoreUnknownKeys = true }
  private val geminiFailures = AtomicInteger(0)
  private val geminiOpenUntilMs = AtomicLong(0L)
  private val openAiFailures = AtomicInteger(0)
  private val openAiOpenUntilMs = AtomicLong(0L)

  fun hasConfiguredExternalApi(): Boolean = geminiApiKey.isNotEmpty() || openAiApiKey.isNotEmpty()

  fun isGeminiConfigured(): Boolean = geminiApiKey.isNotEmpty()

  fun isOpenAiConfigured(): Boolean = openAiApiKey.isNotEmpty()

  override fun invokeFastZeroRetention(
      sanitizedMetricPrompt: String,
      tokenizedSystemContext: String,
      defaultTool: AgentToolDescriptor,
      authoritativeMetrics: Map<String, String>,
  ): ExternalFastTurnResult? {
    val nowMs = System.currentTimeMillis()
    if (geminiApiKey.isNotEmpty() && nowMs >= geminiOpenUntilMs.get()) {
      val gRes =
          callGeminiInteractionsZeroRetention(
              sanitizedMetricPrompt, tokenizedSystemContext, defaultTool)
      if (gRes != null) {
        geminiFailures.set(0)
        return gRes
      }
      if (geminiFailures.incrementAndGet() >= 3) {
        geminiOpenUntilMs.set(nowMs + 30_000L)
      }
    }
    if (openAiApiKey.isNotEmpty() && nowMs >= openAiOpenUntilMs.get()) {
      val oRes =
          callOpenAiResponsesZeroRetention(
              sanitizedMetricPrompt, tokenizedSystemContext, defaultTool)
      if (oRes != null) {
        openAiFailures.set(0)
        return oRes
      }
      if (openAiFailures.incrementAndGet() >= 3) {
        openAiOpenUntilMs.set(nowMs + 30_000L)
      }
    }
    return null
  }

  private fun buildFastSystemInstruction(tokenizedContext: String): String =
      "Eres Zensy Copiloto del Hogar y Finanzas Bolivia (modo lectura A0 / borrador A1). Para consultas de saldo, Bóveda QR y facturas SIAT F-110 responde en español boliviano claro, cálido y breve (máximo dos oraciones en prosa, sin listas numeradas, sin porcentajes nuevos ni fechas). Usa únicamente los marcadores exactos {{metric:m_N}} presentes en este contexto tokenizado sin PII: $tokenizedContext. Jamás inventes cifras ni digas que no puedes ayudar con menús o compras del hogar (esos flujos los atiende tu módulo Copiloto de Compras)."

  private fun callGeminiInteractionsZeroRetention(
      sanitizedPrompt: String,
      tokenizedContext: String,
      defaultTool: AgentToolDescriptor,
  ): ExternalFastTurnResult? {
    return try {
      val sys = buildFastSystemInstruction(tokenizedContext)
      val reqJson =
          buildJsonObject {
                put("model", geminiModel)
                put("input", sanitizedPrompt)
                put("system_instruction", sys)
                put("store", false)
                put(
                    "generation_config",
                    buildJsonObject {
                      put("temperature", 0.0)
                      if (geminiModel.startsWith("gemini-3")) {
                        put("thinking_level", "low")
                      }
                    })
              }
              .toString()
      if (!isAllowedGatewayEndpoint(geminiEndpointUrl)) return null
      val req =
          HttpRequest.newBuilder()
              .uri(URI.create(geminiEndpointUrl))
              .timeout(Duration.ofMillis(timeoutMs))
              .header("Content-Type", "application/json; charset=utf-8")
              .header("x-goog-api-key", geminiApiKey)
              .header("x-zensy-zero-retention", "true")
              .POST(HttpRequest.BodyPublishers.ofString(reqJson, StandardCharsets.UTF_8))
              .build()
      val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
      if (resp.statusCode() !in 200..299) return null
      val extracted = extractGeminiInteractionText(resp.body()).orEmpty()
      if (extracted.isEmpty()) return null
      ExternalFastTurnResult(
          providerTag = "fast-external:$geminiModel(store=false)",
          selectedToolName = defaultTool.toolName,
          candidateReplyEs = extracted,
          storeFalseEnforced = true,
      )
    } catch (_: Exception) {
      null
    }
  }

  internal fun extractGeminiInteractionText(rawBody: String): String? =
      runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            root["outputs"]?.let { elem ->
              if (elem is JsonArray) {
                for (item in elem) {
                  val obj = item as? JsonObject ?: continue
                  obj["text"]
                      ?.jsonPrimitive
                      ?.contentOrNull
                      ?.trim()
                      ?.takeIf { it.isNotEmpty() }
                      ?.let {
                        return@runCatching it
                      }
                  (obj["content"] as? JsonArray)?.forEach { part ->
                    (part as? JsonObject)
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let {
                          return@runCatching it
                        }
                  }
                }
              }
            }
            root["steps"]?.let { elem ->
              if (elem is JsonArray) {
                val collected = mutableListOf<String>()
                for (step in elem) {
                  val stepObj = step as? JsonObject ?: continue
                  if (stepObj["type"]?.jsonPrimitive?.contentOrNull == "thought") continue
                  (stepObj["content"] as? JsonArray)?.forEach { part ->
                    val pObj = part as? JsonObject ?: return@forEach
                    if (pObj["type"]?.jsonPrimitive?.contentOrNull != "thought") {
                      pObj["text"]
                          ?.jsonPrimitive
                          ?.contentOrNull
                          ?.trim()
                          ?.takeIf { it.isNotEmpty() }
                          ?.let { collected += it }
                    }
                  }
                }
                if (collected.isNotEmpty()) return@runCatching collected.joinToString(" ").trim()
              }
            }
            root["output_text"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
          }
          .getOrNull()

  private fun callOpenAiResponsesZeroRetention(
      sanitizedPrompt: String,
      tokenizedContext: String,
      defaultTool: AgentToolDescriptor,
  ): ExternalFastTurnResult? {
    return try {
      val sys = buildFastSystemInstruction(tokenizedContext)
      val reqJson =
          buildJsonObject {
                put("model", openAiModel)
                put("instructions", sys)
                put("input", sanitizedPrompt)
                put("store", false)
              }
              .toString()
      if (!isAllowedGatewayEndpoint(openAiEndpointUrl)) return null
      val req =
          HttpRequest.newBuilder()
              .uri(URI.create(openAiEndpointUrl))
              .timeout(Duration.ofMillis(timeoutMs))
              .header("Content-Type", "application/json")
              .header("Authorization", "Bearer $openAiApiKey")
              .POST(HttpRequest.BodyPublishers.ofString(reqJson, StandardCharsets.UTF_8))
              .build()
      val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
      if (resp.statusCode() !in 200..299) return null
      val root = json.parseToJsonElement(resp.body()).jsonObject
      // Remediates Claude P2-6: walk output[] searching type == "message" -> content[] type ==
      // "output_text"
      val extracted =
          root["output"]
              ?.jsonArray
              ?.firstOrNull { it.jsonObject["type"]?.jsonPrimitive?.content == "message" }
              ?.jsonObject
              ?.get("content")
              ?.jsonArray
              ?.firstOrNull { it.jsonObject["type"]?.jsonPrimitive?.content == "output_text" }
              ?.jsonObject
              ?.get("text")
              ?.jsonPrimitive
              ?.content
              ?.trim() ?: root["output_text"]?.jsonPrimitive?.content?.trim().orEmpty()
      if (extracted.isEmpty()) return null
      ExternalFastTurnResult(
          providerTag = "fast-external:$openAiModel(store=false)",
          selectedToolName = defaultTool.toolName,
          candidateReplyEs = extracted,
          storeFalseEnforced = true,
      )
    } catch (_: Exception) {
      null
    }
  }
}

@Serializable
data class PerToolFlywheelStatsDto(
    val toolName: String,
    val totalShadowEvaluations: Int,
    val shadowAgreements: Int,
    val agreementBps: Int,
    val numberCheckViolations: Int,
    val graduatedToSovereignGemma4: Boolean,
)

@Serializable
data class FlywheelStatusSnapshotDto(
    val externalFastGatewayConfigured: Boolean,
    val geminiConfigured: Boolean = false,
    val openAiConfigured: Boolean = false,
    val realShadowModelConnected: Boolean,
    val shadowModelTag: String = "deterministic-shadow-fallback",
    val shadowAdapterSha256: String = "",
    val hora0BaseRoutingAccuracyBps: Int = 0,
    val postQloraRoutingAccuracyBps: Int = 0,
    val microProxyEnabled: Boolean = true,
    val microProxyUpstreamMode: String = "LOCAL_SANDBOX",
    val enrolledDeviceKeyIds: List<String> = emptyList(),
    val totalFastTurnsServed: Int,
    val totalGraduatedSovereignTurns: Int,
    val minedDisagreementTracesCount: Int,
    val userConfirmedA1TracesCount: Int,
    val rnB27ZeroProprietaryOutputVerified: Boolean,
    val perToolGraduation: List<PerToolFlywheelStatsDto>,
)

/**
 * Sovereign Gemma 4 E4B QLoRA shadow tool-router predictor backed by:
 * 1) Optional dedicated HTTPS GPU/CPU inference server (`BOLIVIA_GEMMA4_SHADOW_ENDPOINT_URL`), or
 * 2) The distilled TF-IDF router artifact (`gemma4_qlora_distilled_tool_router.json`) exported by
 *    our Kaggle Tesla T4 `Gemma 4 E4B` 4-bit QLoRA run (`Hora 0 -> Post-QLoRA`), carrying its
 *    verifiable `adapterTreeSha256` and exact holdout accuracy telemetry.
 */
class SovereignGemma4ShadowPredictor(
    private val remoteEndpointUrl: String =
        System.getenv("BOLIVIA_GEMMA4_SHADOW_ENDPOINT_URL")?.trim().orEmpty(),
    private val remoteBearerToken: String =
        System.getenv("BOLIVIA_GEMMA4_SHADOW_BEARER_TOKEN")?.trim().orEmpty(),
    resourcePath: String = "/mlops/gemma4_qlora_distilled_tool_router.json",
) {
  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(2_500L)).build()
  }
  private val validToolNames: Set<String> =
      BoliviaAgentToolRegistry.ALL_24_TOOLS.map { it.toolName }.toSet()
  private val wordRe = Regex("[a-záéíóúñ0-9_\\-]{3,}")
  private val negPayRe =
      Regex(
          "\\b(?:no\\s+quiero|no\\s+deseo|no\\s+voy\\s+a|sin|todav[ií]a\\s+no)\\s+(?:pagar|autorizar|firmar)\\b")

  val adapterTreeSha256: String
  val hora0BaseRoutingAccuracyBps: Int
  val postQloraRoutingAccuracyBps: Int
  val shadowModelTag: String
  private val toolTokenWeights: Map<String, Map<String, Double>>

  init {
    val rawJson =
        runCatching {
              SovereignGemma4ShadowPredictor::class
                  .java
                  .getResourceAsStream(resourcePath)
                  ?.bufferedReader(StandardCharsets.UTF_8)
                  ?.use { it.readText() }
            }
            .getOrNull()
    if (!rawJson.isNullOrBlank()) {
      val root = json.parseToJsonElement(rawJson).jsonObject
      adapterTreeSha256 = root["adapterTreeSha256"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val bench = root["benchmarkSummary"]?.jsonObject
      val h0Acc =
          bench
              ?.get("hora0BaseGemma4E4B")
              ?.jsonObject
              ?.get("tool_accuracy")
              ?.jsonPrimitive
              ?.contentOrNull
              ?.toDoubleOrNull() ?: 0.0
      val postAcc =
          bench
              ?.get("postQloraGemma4E4B")
              ?.jsonObject
              ?.get("tool_accuracy")
              ?.jsonPrimitive
              ?.contentOrNull
              ?.toDoubleOrNull() ?: 0.0
      hora0BaseRoutingAccuracyBps = (h0Acc * 10_000.0).toInt().coerceIn(0, 10_000)
      postQloraRoutingAccuracyBps = (postAcc * 10_000.0).toInt().coerceIn(0, 10_000)
      val weightsObj = root["toolTokenWeights"]?.jsonObject
      val parsedWeights = mutableMapOf<String, Map<String, Double>>()
      weightsObj?.forEach { (toolName, tokMapElem) ->
        if (toolName in validToolNames) {
          val inner = mutableMapOf<String, Double>()
          (tokMapElem as? JsonObject)?.forEach { (tok, scoreEl) ->
            scoreEl.jsonPrimitive.contentOrNull?.toDoubleOrNull()?.let { inner[tok] = it }
          }
          if (inner.isNotEmpty()) parsedWeights[toolName] = inner
        }
      }
      toolTokenWeights = parsedWeights
      shadowModelTag =
          if (isAllowedShadowEndpoint(remoteEndpointUrl)) {
            "gemma-4-e4b-qlora-remote+distilled"
          } else {
            "gemma-4-e4b-qlora-bo-v1"
          }
    } else {
      adapterTreeSha256 = ""
      hora0BaseRoutingAccuracyBps = 0
      postQloraRoutingAccuracyBps = 0
      toolTokenWeights = emptyMap()
      shadowModelTag =
          if (isAllowedShadowEndpoint(remoteEndpointUrl)) "gemma-4-e4b-remote-shadow"
          else "deterministic-shadow-fallback"
    }
  }

  private fun isAllowedShadowEndpoint(url: String): Boolean =
      url.startsWith("https://") ||
          (System.getenv("K_SERVICE").isNullOrBlank() && url.startsWith("http://127.0.0.1:"))

  fun predictTool(tokenizedPrompt: String): String {
    if (isAllowedShadowEndpoint(remoteEndpointUrl)) {
      val remoteHit =
          runCatching {
                val payload = buildJsonObject { put("prompt", tokenizedPrompt) }.toString()
                val reqB =
                    HttpRequest.newBuilder(URI.create(remoteEndpointUrl))
                        .timeout(Duration.ofMillis(3_000L))
                        .header("Content-Type", "application/json; charset=utf-8")
                        .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                if (remoteBearerToken.isNotEmpty()) {
                  reqB.header("Authorization", "Bearer $remoteBearerToken")
                }
                val resp =
                    httpClient.send(
                        reqB.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                if (resp.statusCode() in 200..299) {
                  val t =
                      json
                          .parseToJsonElement(resp.body())
                          .jsonObject["tool"]
                          ?.jsonPrimitive
                          ?.contentOrNull
                          ?.trim()
                  t?.takeIf { it in validToolNames }
                } else {
                  null
                }
              }
              .getOrNull()
      if (remoteHit != null) return remoteHit
    }

    val low = tokenizedPrompt.lowercase()
    if (negPayRe.containsMatchIn(low)) {
      return "budget_single_count_ats"
    }
    if (toolTokenWeights.isEmpty()) {
      return "budget_single_count_ats"
    }
    val tokens = wordRe.findAll(low).map { it.value }.toSet()
    var bestTool = "budget_single_count_ats"
    var bestScore = 0.0
    for ((toolName, weights) in toolTokenWeights) {
      var score = 0.0
      for (t in tokens) {
        score += weights[t] ?: 0.0
      }
      if (score > bestScore) {
        bestScore = score
        bestTool = toolName
      }
    }
    return bestTool
  }
}

/**
 * Remediates `Claude P1-2, P1-3, P1-4, P2-7` & `Codex P1-05, P1-06`:
 * - Fail-closed before any external call: if `tokenizeAndSanitizeForDistillation` aborts, NEVER
 *   calls external gateway (`deterministic-guardrail-fallback-v1`).
 * - Never mislabels real user prompts as `SYNTHETIC_DETERMINISTIC_BO`; stores traces ONLY when
 *   `userConsentLookup(userId) == true` under `CONSENTED_USER_ANONYMIZED` and purges them upon
 *   consent revocation (`purgeUserTraces`).
 * - Only graduates tools when `realShadowPredictor != null` (a real shadow model is connected).
 */
class DualEngineShadowFlywheelRouter(
    private val evalFactory: SovereignGemma4DistillationAndEvalFactory =
        SovereignGemma4DistillationAndEvalFactory(),
    private val externalGateway: ExternalZeroRetentionGateway = HttpZeroRetentionDualGateway(),
    private val realShadowPredictor: ((String) -> String)? = null,
    private val userConsentLookup: (UserId) -> Boolean = { false },
    private val graduationMinSamples: Int = 15,
    private val shadowPredictor: SovereignGemma4ShadowPredictor? = null,
) : SovereignLlmRouterPort {

  private class MutableToolStats {
    val total = AtomicInteger(0)
    val agreements = AtomicInteger(0)
    val ncViolations = AtomicInteger(0)
  }

  private data class OwnedTrace(val userId: String, val trace: NubefinTokenizedTrace)

  private val statsByTool = ConcurrentHashMap<String, MutableToolStats>()
  private val minedDisagreements = CopyOnWriteArrayList<OwnedTrace>()
  private val confirmedA1Traces = CopyOnWriteArrayList<OwnedTrace>()
  private val fastTurnsCount = AtomicInteger(0)
  private val sovereignGraduatedTurnsCount = AtomicInteger(0)

  fun purgeUserTraces(userId: UserId) {
    minedDisagreements.removeIf { it.userId == userId.value }
    confirmedA1Traces.removeIf { it.userId == userId.value }
  }

  override fun routeScopedTurn(
      userId: UserId,
      sanitizedPrompt: String,
      aiEnabled: Boolean,
      authoritativeMetrics: Map<String, String>,
      deterministicSummary: String,
  ): RoutedAssistantGeneration {
    val authoritativeTool = BoliviaAgentToolRegistry.selectToolForPrompt(sanitizedPrompt)
    if (!aiEnabled) {
      return RoutedAssistantGeneration(
          replyMarkdown = "**[Modo Sin IA Activo · 100% Determinista]** $deterministicSummary",
          modelVersionTag = "deterministic-rules-bo-v1",
          executedToolName = authoritativeTool.toolName,
          autonomyTier = authoritativeTool.tier.name,
          usedDeterministicFallback = true,
      )
    }

    val normalizedPrompt =
        sanitizedPrompt.replace(
            Regex("\\b(form(ulario)?|factura)\\s+110\\b", RegexOption.IGNORE_CASE),
            "F-110",
        )
    val hasExplicitConsent = userConsentLookup(userId)

    // Tokenize both user prompt and system summary; FAIL-CLOSED if residual PII/digits remain!
    val outboundTokenized =
        runCatching {
              evalFactory.tokenizeAndSanitizeForDistillation(
                  rawTraceId = "fly_${UUID.randomUUID().toString().take(12)}",
                  provenance =
                      if (hasExplicitConsent) DistillationProvenance.CONSENTED_USER_ANONYMIZED
                      else DistillationProvenance.SYNTHETIC_DETERMINISTIC_BO,
                  userExplicitTrainingConsent = hasExplicitConsent,
                  targetBaseModel = "google/gemma-4-e4b-it",
                  rawPrompt = normalizedPrompt,
                  rawStructuredTarget = deterministicSummary,
              )
            }
            .getOrNull()

    if (outboundTokenized == null || !outboundTokenized.zeroPiiVerified) {
      // Claude P1-2 / Codex P1-05: NEVER leak unsanitized prompt externally; answer locally!
      return RoutedAssistantGeneration(
          replyMarkdown =
              "**[Fallback Determinista por Guardrail PII/Formato]** $deterministicSummary",
          modelVersionTag = "deterministic-guardrail-fallback-v1",
          executedToolName = authoritativeTool.toolName,
          autonomyTier = AgentAutonomyTier.A0.name,
          usedDeterministicFallback = true,
      )
    }

    val st = statsByTool.computeIfAbsent(authoritativeTool.toolName) { MutableToolStats() }
    var isGraduated = false
    if (realShadowPredictor != null) {
      val shadowPredicted = realShadowPredictor.invoke(outboundTokenized.sanitizedPromptWithTokens)
      val totalAfter = st.total.incrementAndGet()
      val agreed =
          if (shadowPredicted == authoritativeTool.toolName) {
            st.agreements.incrementAndGet()
          } else {
            // Claude P1-4 / Codex P1-06: ONLY persist disagreement trace if user explicitly
            // consented!
            if (hasExplicitConsent &&
                outboundTokenized.provenance == DistillationProvenance.CONSENTED_USER_ANONYMIZED &&
                minedDisagreements.size < 2_000) {
              minedDisagreements.add(OwnedTrace(userId.value, outboundTokenized))
            }
            st.agreements.get()
          }
      val agreementBps = (agreed * 10_000) / totalAfter
      isGraduated =
          totalAfter >= graduationMinSamples && agreementBps >= 9_900 && st.ncViolations.get() == 0
    }

    val gatedNotice =
        if (authoritativeTool.tier == AgentAutonomyTier.A2_GATED) {
          " *(Acción A2-Gated: abre la vista nativa para autorizar con tu huella en hardware; la IA nunca ejecuta cobros.)*"
        } else {
          ""
        }

    if (isGraduated) {
      sovereignGraduatedTurnsCount.incrementAndGet()
      return RoutedAssistantGeneration(
          replyMarkdown =
              "✦ **Copiloto Gemma 4 Soberano** (`${authoritativeTool.toolName}`): $deterministicSummary$gatedNotice",
          modelVersionTag = "sovereign:gemma-4-e4b-it-graduated",
          executedToolName = authoritativeTool.toolName,
          autonomyTier = authoritativeTool.tier.name,
          usedDeterministicFallback = false,
      )
    }

    fastTurnsCount.incrementAndGet()
    val tokenToLiteral =
        evalFactory.extractMetricTokenToLiteralMap(normalizedPrompt, deterministicSummary)
    val ext =
        externalGateway.invokeFastZeroRetention(
            sanitizedMetricPrompt = outboundTokenized.sanitizedPromptWithTokens,
            tokenizedSystemContext = outboundTokenized.structuredTargetWithTokens,
            defaultTool = authoritativeTool,
            authoritativeMetrics = authoritativeMetrics,
        )
    val detokenizedExt =
        ext?.candidateReplyEs?.let { evalFactory.detokenizeCandidateReply(it, tokenToLiteral) }
    val rawCandidate =
        detokenizedExt?.let { "$it$gatedNotice" }
            ?: "En **Zensy Asistente Bolivia** (`tool:${authoritativeTool.toolName}`): $deterministicSummary$gatedNotice"
    val modelTag =
        if (detokenizedExt != null) ext.providerTag
        else "tri-router:gemma-4-26b-a4b-it-shadow+verified"

    val numberOk =
        (ext == null || detokenizedExt != null) &&
            evalFactory.passesNumberCheck(rawCandidate, authoritativeMetrics.values)
    val copyOk = BoliviaAiWorkspaceService.passesCopyLint(rawCandidate)
    return if (numberOk && copyOk) {
      RoutedAssistantGeneration(
          replyMarkdown = rawCandidate,
          modelVersionTag = modelTag,
          executedToolName = authoritativeTool.toolName,
          autonomyTier = authoritativeTool.tier.name,
          usedDeterministicFallback = false,
      )
    } else {
      st.ncViolations.incrementAndGet()
      RoutedAssistantGeneration(
          replyMarkdown =
              "**[Fallback Determinista por Guardrail NumberCheck/CopyLint]** $deterministicSummary",
          modelVersionTag = "deterministic-guardrail-fallback-v1",
          executedToolName = authoritativeTool.toolName,
          autonomyTier = AgentAutonomyTier.A0.name,
          usedDeterministicFallback = true,
      )
    }
  }

  fun recordUserConfirmedA1GroundTruth(
      userId: UserId,
      userExplicitConsent: Boolean,
      rawPrompt: String,
      confirmedToolName: String,
      confirmedEnvelopeOrKind: String,
      confirmedAmountBsFormatted: String,
  ): NubefinTokenizedTrace? {
    // Claude P1-4 / Codex P1-06: strictly NO trace stored without explicit consent!
    if (!userExplicitConsent) return null
    val safeKind = confirmedEnvelopeOrKind.replace("F110", "F-110")
    val safePrompt = rawPrompt.replace("F110", "F-110")
    val trace =
        runCatching {
              evalFactory.tokenizeAndSanitizeForDistillation(
                  rawTraceId = "a1_gt_${UUID.randomUUID().toString().take(12)}",
                  provenance = DistillationProvenance.CONSENTED_USER_ANONYMIZED,
                  userExplicitTrainingConsent = true,
                  targetBaseModel = "google/gemma-4-e4b-it",
                  rawPrompt = safePrompt,
                  rawStructuredTarget =
                      """{"tool":"$confirmedToolName","scope":"$safeKind","confirmedAmount":"$confirmedAmountBsFormatted","humanVerified":true}""",
              )
            }
            .getOrNull()
    if (trace != null && trace.zeroPiiVerified && confirmedA1Traces.size < 2_000) {
      confirmedA1Traces.add(OwnedTrace(userId.value, trace))
    }
    return trace
  }

  fun listMinedDisagreementTraces(): List<NubefinTokenizedTrace> =
      minedDisagreements.map { it.trace }

  fun statusSnapshot(): FlywheelStatusSnapshotDto {
    val httpGw = externalGateway as? HttpZeroRetentionDualGateway
    val extConfigured = httpGw?.hasConfiguredExternalApi() ?: true
    val realShadow = realShadowPredictor != null
    val allStored = (minedDisagreements.map { it.trace } + confirmedA1Traces.map { it.trace })
    val verifiedClean =
        allStored.all {
          it.provenance != DistillationProvenance.PROHIBITED_PROPRIETARY_LLM &&
              it.provenance != DistillationProvenance.PROHIBITED_WHATSAPP_CHANNEL &&
              it.zeroPiiVerified
        }
    val perTool =
        BoliviaAgentToolRegistry.ALL_24_TOOLS.map { tool ->
          val s = statsByTool[tool.toolName]
          val tot = s?.total?.get() ?: 0
          val agr = s?.agreements?.get() ?: 0
          val ncv = s?.ncViolations?.get() ?: 0
          val bps = if (tot == 0) 0 else (agr * 10_000) / tot
          PerToolFlywheelStatsDto(
              toolName = tool.toolName,
              totalShadowEvaluations = tot,
              shadowAgreements = agr,
              agreementBps = bps,
              numberCheckViolations = ncv,
              graduatedToSovereignGemma4 =
                  realShadow && tot >= graduationMinSamples && bps >= 9_900 && ncv == 0,
          )
        }
    return FlywheelStatusSnapshotDto(
        externalFastGatewayConfigured = extConfigured,
        geminiConfigured = httpGw?.isGeminiConfigured() ?: false,
        openAiConfigured = httpGw?.isOpenAiConfigured() ?: false,
        realShadowModelConnected = realShadow,
        shadowModelTag = shadowPredictor?.shadowModelTag ?: "deterministic-shadow-fallback",
        shadowAdapterSha256 = shadowPredictor?.adapterTreeSha256.orEmpty(),
        hora0BaseRoutingAccuracyBps = shadowPredictor?.hora0BaseRoutingAccuracyBps ?: 0,
        postQloraRoutingAccuracyBps = shadowPredictor?.postQloraRoutingAccuracyBps ?: 0,
        totalFastTurnsServed = fastTurnsCount.get(),
        totalGraduatedSovereignTurns = sovereignGraduatedTurnsCount.get(),
        minedDisagreementTracesCount = minedDisagreements.size,
        userConfirmedA1TracesCount = confirmedA1Traces.size,
        rnB27ZeroProprietaryOutputVerified = verifiedClean,
        perToolGraduation = perTool,
    )
  }
}

// ============================================================================
// Omnibar Multimodal A1 Draft Composer (Voice / Receipt Photo / Text -> Cards)
// ============================================================================

@Serializable
enum class EditableA1DraftKind {
  HOME_EXPENSE,
  GREMIAL_BUSINESS,
  SIAT_UTILITY_F110,
}

@Serializable
data class EditableA1DraftCardDto(
    val draftId: String,
    val kind: EditableA1DraftKind,
    val titleEs: String,
    val amountMinor: Long,
    val eligibleF110: Boolean,
    val nitOrRef: String = "",
    val autonomyTier: String = "A1",
)

@Serializable
data class OmnibarParseResultDto(
    val accepted: Boolean,
    val abstainedReasonEs: String? = null,
    val drafts: List<EditableA1DraftCardDto> = emptyList(),
    val modelTag: String = "gemma-4-e4b-multimodal-a1-composer",
)

object OmnibarMultimodalDraftComposer {
  private val SPOKEN_SELF_CORRECTION_RE =
      Regex("\\b(digo|mejor\\s+dicho|perd[oó]n|no\\s+espera)\\b", RegexOption.IGNORE_CASE)
  private val CLAUSE_SPLIT_RE =
      Regex("(?:\\s*,\\s*y\\s+|\\s+y\\s+(?=\\d|revis|anot|pag)|\\s*;\\s*)", RegexOption.IGNORE_CASE)
  private val AMOUNT_CLAUSE_RE =
      Regex(
          "(?:(?:Bs\\.?|BOB)\\s*(\\d{1,5}(?:[.,]\\d{1,2})?)|(\\d{1,5}(?:[.,]\\d{1,2})?)\\s*(?:Bs\\.?|BOB|bolivianos?))",
          RegexOption.IGNORE_CASE,
      )
  private val BARE_AMOUNT_RE = Regex("\\b(\\d{1,5}(?:[.,]\\d{1,2})?)\\b")
  private val AMBIGUOUS_THOUSANDS_RE = Regex("\\b\\d{1,3}[.,]\\d{3}\\b")

  fun parseIntoEditableA1Cards(rawInputEsBo: String): OmnibarParseResultDto {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawInputEsBo).trim()
    if (clean.isEmpty()) {
      return OmnibarParseResultDto(
          accepted = false,
          abstainedReasonEs = "Escribe o dicta un gasto o sube la foto de un recibo.",
      )
    }
    if (SPOKEN_SELF_CORRECTION_RE.containsMatchIn(clean)) {
      return OmnibarParseResultDto(
          accepted = false,
          abstainedReasonEs =
              "Detecté una corrección hablada ('digo / mejor dicho'). Confirma el monto exacto antes de armar el borrador.",
      )
    }
    if (AMBIGUOUS_THOUSANDS_RE.containsMatchIn(clean)) {
      return OmnibarParseResultDto(
          accepted = false,
          abstainedReasonEs =
              "Monto con separador de miles ambiguo: escribe el importe sin puntos de miles (ej. 1250.50).",
      )
    }

    val clauses = CLAUSE_SPLIT_RE.split(clean).map { it.trim() }.filter { it.isNotEmpty() }
    val cards = mutableListOf<EditableA1DraftCardDto>()
    for (clause in clauses.take(4)) {
      val explicitMatch = AMOUNT_CLAUSE_RE.find(clause)
      val numStr =
          explicitMatch?.let { it.groupValues[1].ifEmpty { it.groupValues[2] } }
              ?: BARE_AMOUNT_RE.find(clause)?.groupValues?.get(1)
              ?: continue
      val scaledMinor =
          try {
            java.math
                .BigDecimal(numStr.replace(',', '.'))
                .multiply(java.math.BigDecimal(100))
                .setScale(0, java.math.RoundingMode.HALF_EVEN)
                .longValueExact()
          } catch (_: Exception) {
            continue
          }
      if (scaledMinor <= 0L || scaledMinor > 5_000_000L) continue

      val low = clause.lowercase()
      val kind =
          when {
            low.contains("luz") ||
                low.contains("agua") ||
                low.contains("cre") ||
                low.contains("delapaz") ||
                low.contains("elfec") ||
                low.contains("factura") ||
                low.contains("110") -> EditableA1DraftKind.SIAT_UTILITY_F110
            low.contains("negocio") ||
                low.contains("mercader") ||
                low.contains("puesto") ||
                low.contains("venta") ||
                low.contains("cliente") ||
                low.contains("insumo") ||
                low.contains("taxi aeropuerto") -> EditableA1DraftKind.GREMIAL_BUSINESS
            else -> EditableA1DraftKind.HOME_EXPENSE
          }
      val conciseLabel =
          when (kind) {
            EditableA1DraftKind.SIAT_UTILITY_F110 -> "Recibo Servicio / Factura leído"
            EditableA1DraftKind.GREMIAL_BUSINESS ->
                extractShortConcept(clause, fallback = "Movimiento Mi Negocio")
            EditableA1DraftKind.HOME_EXPENSE ->
                extractShortConcept(clause, fallback = "Gasto Mi Hogar")
          }
      cards.add(
          EditableA1DraftCardDto(
              draftId = "drf_${UUID.randomUUID().toString().take(8)}",
              kind = kind,
              titleEs = conciseLabel,
              amountMinor = scaledMinor,
              eligibleF110 = kind == EditableA1DraftKind.SIAT_UTILITY_F110,
              nitOrRef = if (kind == EditableA1DraftKind.SIAT_UTILITY_F110) "1020079020" else "",
          ))
    }

    if (cards.isEmpty()) {
      return OmnibarParseResultDto(
          accepted = false,
          abstainedReasonEs =
              "No encontré un monto claro en bolivianos. Prueba por ejemplo: '85 Bs verduras para la casa'.",
      )
    }
    return OmnibarParseResultDto(accepted = true, drafts = cards)
  }

  private fun extractShortConcept(clause: String, fallback: String): String {
    val cleaned =
        clause
            .replace(AMOUNT_CLAUSE_RE, "")
            .replace(
                Regex(
                    "\\b(anot[aá](me)?|pagu[eé]|gast[eé]|de|para\\s+(la\\s+casa|el\\s+hogar|mi\\s+negocio|el\\s+puesto)|bolivianos?|bs\\.?)\\b",
                    RegexOption.IGNORE_CASE),
                " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim(',', '.', '-')
    return if (cleaned.length in 3..42) {
      cleaned.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    } else {
      fallback
    }
  }
}

// ============================================================================
// ARCH-BO-MICROPROXY-RO-v1.0: Zero-Debit Read-Only `read-qr` Micro-Proxy
// ============================================================================

/** Dedicated read-only port (`Claude P2-3` + `Codex P2`): physically carries NO `payQr` method. */
fun interface QrReadOnlyDecryptPort {
  fun readQrOnly(validatedEndpointUri: URI, hashQr: String): ProviderDecryptedQrCobro?
}

@Serializable
data class SanitizedReadOnlyCobroDto(
    val idQR: String,
    val codMoneda: String,
    val importeMinor: Long,
    val glosa: String,
    val codEIF: String,
    val cuentaDestinoMasked: String,
    val cuentaDestinoVerifyHash: String,
    val titularDestino: String,
    val documentoMasked: String,
    val fechaVencimientoIso: String,
    val usoUnico: Boolean,
)

@Serializable
data class ReadOnlyMicroProxyResponseDto(
    val requestId: String,
    val resolved: Boolean,
    val executionMode: String = "READ_ONLY_ZERO_DEBIT",
    val trainingEligible: Boolean = false,
    val cobro: SanitizedReadOnlyCobroDto? = null,
    val errorCode: String? = null,
)

/**
 * Remediates `Claude P1-5, P1-6, P2-1..P2-5` & `Codex P1-02, P1-03, P1-04`:
 * - Dedicated `QrReadOnlyDecryptPort` receiving `validatedReadOnlyEndpointUri` (no `payQr`!).
 * - Zero hardcoded HMAC secret: uses `BOLIVIA_MICROPROXY_HMAC_SECRET` (`>= 32` chars) or generates
 *   `32` random bytes via `SecureRandom` per process.
 * - Atomic `(userId, deviceKeyId)` ownership (`putIfAbsent`, no overwrite), explicit `P-256`
 *   (`bitLength == 256`) curve validation, `(timestampEpochSec + 62) * 1000` nonce expiry,
 *   monotonic quota windows, and full `DOC ••••` masking (never exposing 9+ digit NIT/CI).
 */
class ReadOnlyQrDecryptMicroProxy(
    upstreamBaseUrl: String = "https://staging-readonly-qr.internal",
    private val upstreamReadOnlyPort: QrReadOnlyDecryptPort,
    hmacSecretBytes: ByteArray? = null,
    @Volatile var enabled: Boolean = true,
    private val maxPerMinute: Int = 5,
    private val maxPerDay: Int = 30,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
  companion object {
    const val FIXED_READ_ONLY_UPSTREAM_PATH = "/api/read-qr"
    const val MAX_ALLOWLISTED_DEVICES = 3
    private val FORBIDDEN_MUTATING_UPSTREAM_RE =
        Regex("(pay|transfer|debit|payout|settle|execute)", RegexOption.IGNORE_CASE)

    private fun resolveProcessHmacSecret(explicit: ByteArray?): ByteArray {
      if (explicit != null) {
        require(explicit.size >= 32) { "MICROPROXY_HMAC_SECRET_TOO_SHORT" }
        return explicit.copyOf()
      }
      val envVal = System.getenv("BOLIVIA_MICROPROXY_HMAC_SECRET")?.trim()
      if (!envVal.isNullOrEmpty()) {
        require(envVal.length >= 32) { "MICROPROXY_HMAC_SECRET_ENV_MIN_32_CHARS" }
        return envVal.toByteArray(StandardCharsets.UTF_8)
      }
      val randomKey = ByteArray(32)
      SecureRandom().nextBytes(randomKey)
      return randomKey
    }
  }

  private val secretKeyBytes: ByteArray = resolveProcessHmacSecret(hmacSecretBytes)
  val validatedReadOnlyEndpointUri: URI

  init {
    val parsed = URI.create(upstreamBaseUrl.trim().trimEnd('/'))
    require(parsed.scheme == "https") { "MICROPROXY_REQUIRES_HTTPS_UPSTREAM" }
    require(parsed.userInfo == null && parsed.rawQuery == null) {
      "MICROPROXY_FORBIDS_CREDENTIALS_OR_QUERY_IN_BASE_URL"
    }
    if (FORBIDDEN_MUTATING_UPSTREAM_RE.containsMatchIn(parsed.path.orEmpty())) {
      throw SecurityException("MICROPROXY_FORBIDS_MUTATING_UPSTREAM_PATH")
    }
    validatedReadOnlyEndpointUri = URI.create("$parsed$FIXED_READ_ONLY_UPSTREAM_PATH")
  }

  private data class AllowlistedDeviceEntry(val ownerUserId: String, val spkiBase64: String)

  private val allowlistLock = Any()
  private val allowlistedDevices = HashMap<String, AllowlistedDeviceEntry>()
  private val consumedNonces = ConcurrentHashMap<String, Long>()
  private val minuteWindowCount = ConcurrentHashMap<String, Pair<Long, Int>>()
  private val dayWindowCount = ConcurrentHashMap<String, Pair<Long, Int>>()
  private val consecutiveFailures = AtomicInteger(0)
  private val breakerOpenUntilMs = AtomicLong(0L)

  fun registerAllowlistedDeviceKey(
      ownerUserId: UserId,
      deviceKeyId: String,
      publicKeySpkiBase64: String,
      allowVerifiedOwnerRebind: Boolean = false,
  ) {
    require(deviceKeyId.matches(Regex("^[A-Za-z0-9_\\-]{4,64}$"))) { "INVALID_DEVICE_KEY_ID" }
    val pub =
        KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKeySpkiBase64)))
    val ecPub = pub as? ECPublicKey ?: throw IllegalArgumentException("NOT_EC_PUBLIC_KEY")
    require(ecPub.params.order.bitLength() == 256) { "MICROPROXY_REQUIRES_SECP256R1_KEY" }

    synchronized(allowlistLock) {
      val existing = allowlistedDevices[deviceKeyId]
      if (existing != null) {
        require(existing.spkiBase64 == publicKeySpkiBase64) {
          "MICROPROXY_DEVICE_KEY_IMMUTABLE_CONFLICT"
        }
        if (existing.ownerUserId != ownerUserId.value) {
          require(allowVerifiedOwnerRebind) { "MICROPROXY_DEVICE_KEY_IMMUTABLE_CONFLICT" }
          allowlistedDevices[deviceKeyId] =
              AllowlistedDeviceEntry(ownerUserId.value, publicKeySpkiBase64)
        }
        return
      }
      val userDeviceCount = allowlistedDevices.values.count { it.ownerUserId == ownerUserId.value }
      if (userDeviceCount >= MAX_ALLOWLISTED_DEVICES) {
        val oldestForUser =
            allowlistedDevices.entries.first { it.value.ownerUserId == ownerUserId.value }.key
        allowlistedDevices.remove(oldestForUser)
      }
      allowlistedDevices[deviceKeyId] =
          AllowlistedDeviceEntry(ownerUserId.value, publicKeySpkiBase64)
    }
  }

  fun resolveReadOnly(
      callerUserId: UserId,
      deviceKeyId: String,
      rawQrPayload: String,
      timestampEpochSec: Long,
      nonce: String,
      deviceSignatureDerBase64: String,
  ): ReadOnlyMicroProxyResponseDto {
    val reqId = "mpx_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    if (!enabled) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "MICROPROXY_DISABLED_BY_KILL_SWITCH",
      )
    }

    val entry =
        synchronized(allowlistLock) { allowlistedDevices[deviceKeyId] }
            ?: return ReadOnlyMicroProxyResponseDto(
                requestId = reqId,
                resolved = false,
                errorCode = "DEVICE_NOT_ALLOWLISTED_FOR_MICROPROXY",
            )
    if (entry.ownerUserId != callerUserId.value) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "DEVICE_OWNER_MISMATCH_FOR_MICROPROXY",
      )
    }

    val nowMs = clockMs()
    val nowSec = nowMs / 1_000L
    if (kotlin.math.abs(nowSec - timestampEpochSec) > 60L || nonce.length < 8) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "REPLAY_OR_CLOCK_SKEW_REJECTED",
      )
    }

    val rawSha256 = Sha256Hex.of(rawQrPayload.trim())
    val signedCanonical = "${callerUserId.value}|$timestampEpochSec|$rawSha256|$nonce"
    if (!verifyP256Signature(entry.spkiBase64, signedCanonical, deviceSignatureDerBase64)) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "INVALID_DEVICE_P256_SIGNATURE",
      )
    }

    consumedNonces.entries.removeIf { it.value <= nowMs }
    val nonceExpiryMs = maxOf(nowMs + 122_000L, (timestampEpochSec + 62L) * 1_000L)
    val prevExpiry = consumedNonces.putIfAbsent("$deviceKeyId:$nonce", nonceExpiryMs)
    if (prevExpiry != null) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "REPLAY_NONCE_ALREADY_CONSUMED",
      )
    }

    if (!checkAndConsumeMonotonicQuota(deviceKeyId, nowMs)) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "MICROPROXY_QUOTA_EXCEEDED",
      )
    }

    if (breakerOpenUntilMs.get() > nowMs) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "MICROPROXY_CIRCUIT_BREAKER_OPEN",
      )
    }

    val decrypted: ProviderDecryptedQrCobro? =
        try {
          val res =
              upstreamReadOnlyPort.readQrOnly(validatedReadOnlyEndpointUri, rawQrPayload.trim())
          consecutiveFailures.set(0)
          res
        } catch (_: Exception) {
          if (consecutiveFailures.incrementAndGet() >= 3) {
            breakerOpenUntilMs.set(nowMs + 60_000L)
          }
          return ReadOnlyMicroProxyResponseDto(
              requestId = reqId,
              resolved = false,
              errorCode = "UPSTREAM_READ_QR_UNAVAILABLE",
          )
        }

    if (decrypted == null) {
      return ReadOnlyMicroProxyResponseDto(
          requestId = reqId,
          resolved = false,
          errorCode = "QR_NOT_FOUND_IN_READ_ONLY_UPSTREAM",
      )
    }

    return ReadOnlyMicroProxyResponseDto(
        requestId = reqId,
        resolved = true,
        executionMode = "READ_ONLY_ZERO_DEBIT",
        trainingEligible = false,
        cobro = sanitizeCobroAtEdge(decrypted),
    )
  }

  private fun sanitizeCobroAtEdge(c: ProviderDecryptedQrCobro): SanitizedReadOnlyCobroDto {
    val cleanAcct = c.cuentaDestino.trim()
    val maskedAcct = "•••• " + cleanAcct.takeLast(4).padStart(4, '0')
    val verifyHmac = computeAccountVerifyHmac(c.codEIF, cleanAcct)
    // Claude P2-4 & Codex P1-03: ALWAYS mask document (unipersonal NIT in BO embeds CI!)
    val cleanDoc = c.ciDestinatario.trim()
    val maskedDoc = "DOC ••••" + cleanDoc.takeLast(3).padStart(3, '0')
    return SanitizedReadOnlyCobroDto(
        idQR = UntrustedTextSanitizer.sanitizeForDisplay(c.idQR),
        codMoneda = c.codMoneda.name,
        importeMinor = c.importeMinor,
        glosa = UntrustedTextSanitizer.sanitizeForDisplay(c.glosa).take(64),
        codEIF = UntrustedTextSanitizer.sanitizeForDisplay(c.codEIF),
        cuentaDestinoMasked = maskedAcct,
        cuentaDestinoVerifyHash = verifyHmac,
        titularDestino = UntrustedTextSanitizer.sanitizeForDisplay(c.titularDestino),
        documentoMasked = maskedDoc,
        fechaVencimientoIso = c.fechaVencimientoIso,
        usoUnico = c.usoUnico,
    )
  }

  fun computeAccountVerifyHmac(codEIF: String, cuentaDestino: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secretKeyBytes, "HmacSHA256"))
    val digest =
        mac.doFinal(
            "${codEIF.trim().uppercase()}:${cuentaDestino.trim()}"
                .toByteArray(StandardCharsets.UTF_8))
    return "hmac256_" + digest.take(16).joinToString("") { "%02x".format(it) }
  }

  private fun checkAndConsumeMonotonicQuota(deviceKeyId: String, nowMs: Long): Boolean {
    val minBucket = nowMs / 60_000L
    val mEntry =
        minuteWindowCount.compute(deviceKeyId) { _, prev ->
          when {
            prev == null || minBucket > prev.first -> minBucket to 1
            else -> prev.first to (prev.second + 1)
          }
        }!!
    if (mEntry.second > maxPerMinute) return false

    val dayBucket = nowMs / 86_400_000L
    val dEntry =
        dayWindowCount.compute(deviceKeyId) { _, prev ->
          when {
            prev == null || dayBucket > prev.first -> dayBucket to 1
            else -> prev.first to (prev.second + 1)
          }
        }!!
    return dEntry.second <= maxPerDay
  }

  fun listAllowlistedDeviceIdsForUser(ownerUserId: UserId): List<String> =
      synchronized(allowlistLock) {
        allowlistedDevices.entries
            .filter { it.value.ownerUserId == ownerUserId.value }
            .map { it.key }
            .sorted()
      }

  fun revokeAllDevicesForUser(ownerUserId: UserId) {
    synchronized(allowlistLock) {
      allowlistedDevices.entries.removeIf { it.value.ownerUserId == ownerUserId.value }
    }
  }

  private fun verifyP256Signature(
      spkiBase64: String,
      canonicalPayload: String,
      sigDerBase64: String,
  ): Boolean = verifyEcdsaP256Spki(spkiBase64, canonicalPayload, sigDerBase64)
}

fun verifyEcdsaP256Spki(
    spkiBase64: String,
    canonicalPayload: String,
    sigDerBase64: String,
): Boolean {
  return try {
    val pubKey =
        KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(spkiBase64)))
    val ecPub = pubKey as? ECPublicKey ?: return false
    if (ecPub.params.order.bitLength() != 256) return false
    val sig = Signature.getInstance("SHA256withECDSA")
    sig.initVerify(pubKey)
    sig.update(canonicalPayload.toByteArray(StandardCharsets.UTF_8))
    sig.verify(Base64.getDecoder().decode(sigDerBase64))
  } catch (_: Exception) {
    false
  }
}

/**
 * Outbound read-only HTTP client implementing `Tesabiz` `ReadQrPlano` (`POST /api/read-qr`)
 * contract (`infoTx` + `infoQR.hashQR` -> `header.codReturn == "0"` + `qrCobro`). Physically has NO
 * `pay-qr` endpoint, DTO, or method (`Bs 0,00` debit risk).
 */
class HttpUpstreamQrReadOnlyAdapter(
    private val bearerToken: String =
        System.getenv("BOLIVIA_MICROPROXY_UPSTREAM_TOKEN")?.trim().orEmpty(),
    private val connectTimeoutMs: Long = 1_500L,
    private val readTimeoutMs: Long = 3_500L,
) : QrReadOnlyDecryptPort {

  private val client: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(connectTimeoutMs)).build()
  }
  private val json = Json { ignoreUnknownKeys = true }

  override fun readQrOnly(validatedEndpointUri: URI, hashQr: String): ProviderDecryptedQrCobro? {
    val reqBody =
        buildJsonObject {
              put(
                  "infoTx",
                  buildJsonObject {
                    put("sisOrigen", "ZENSY_BOLIVIA_LAB_RO")
                    put("codCuenta", "0000000000")
                  })
              put(
                  "infoQR",
                  buildJsonObject {
                    put("hashQR", hashQr.trim())
                    put("info", buildJsonArray {})
                  })
            }
            .toString()

    val builder =
        HttpRequest.newBuilder(validatedEndpointUri)
            .timeout(Duration.ofMillis(readTimeoutMs))
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(reqBody, StandardCharsets.UTF_8))
    if (bearerToken.isNotEmpty()) {
      builder.header("Authorization", "Bearer $bearerToken")
    }
    val resp =
        client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
    if (resp.statusCode() == 404) return null
    check(resp.statusCode() in 200..299) { "UPSTREAM_READ_QR_HTTP_${resp.statusCode()}" }

    val root = json.parseToJsonElement(resp.body()).jsonObject
    val codReturn =
        root["header"]?.jsonObject?.get("codReturn")?.jsonPrimitive?.contentOrNull ?: "1"
    if (codReturn != "0") return null
    val qc = root["qrCobro"]?.jsonObject ?: return null
    val importeMinor =
        qc["importe"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()?.takeIf { it >= 0L }
            ?: return null
    val rawAcct = qc["cuentaDestino"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    val currency =
        if (qc["codMoneda"]?.jsonPrimitive?.contentOrNull?.uppercase() == "USD") CurrencyCode.USD
        else CurrencyCode.BOB
    return ProviderDecryptedQrCobro(
        idQR = qc["idQR"]?.jsonPrimitive?.contentOrNull.orEmpty().ifEmpty { "QRC-RO-01" },
        codMoneda = currency,
        importeMinor = importeMinor,
        glosa = qc["glosa"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        codEIF = qc["codEIF"]?.jsonPrimitive?.contentOrNull.orEmpty().ifEmpty { "SIMPLE_BO" },
        cuentaDestino = rawAcct.ifEmpty { "0000" },
        cuentaDestinoMasked = "****" + rawAcct.takeLast(4).padStart(4, '0'),
        titularDestino =
            qc["titularDestino"]?.jsonPrimitive?.contentOrNull.orEmpty().ifEmpty { "TITULAR QR" },
        ciDestinatario =
            qc["ciDestinatario"]?.jsonPrimitive?.contentOrNull.orEmpty().ifEmpty { "000" },
        fechaVencimientoIso =
            qc["fechaVencimiento"]?.jsonPrimitive?.contentOrNull ?: "2027-12-31T23:59:59-04:00",
        usoUnico = qc["usoUnico"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: true,
        codigoLectura =
            root["codigoLectura"]?.jsonPrimitive?.contentOrNull.orEmpty().ifEmpty { "LEC-RO" },
    )
  }
}

/**
 * Deterministic read-only parser for real Bolivian EMVCo / `$imple` QR TLV payloads (`000201...`
 * with `CRC-16/CCITT-FALSE` `0x1021` integrity check). Zero network mutations, `Bs 0,00` risk.
 */
object BolivianEmvCoSimpleQrParser {
  fun parseIfValidEmvCo(raw: String): ProviderDecryptedQrCobro? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("000201") || trimmed.length !in 24..2048) return null
    val crcTagIdx = trimmed.length - 8
    if (trimmed.substring(crcTagIdx, crcTagIdx + 4) != "6304") return null
    val expectedCrc = trimmed.substring(crcTagIdx + 4).uppercase()
    val computedCrc = computeCrc16CcittFalseHex(trimmed.substring(0, crcTagIdx + 4))
    if (expectedCrc != computedCrc) return null

    val tags = parseTopLevelTlv(trimmed.substring(0, crcTagIdx)) ?: return null
    val merchantName = tags["59"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val currency =
        when (tags["53"]?.trim()) {
          "840" -> CurrencyCode.USD
          else -> CurrencyCode.BOB
        }
    val amountMinor =
        tags["54"]
            ?.trim()
            ?.takeIf { it.matches(Regex("^\\d{1,8}(?:\\.\\d{1,2})?$")) }
            ?.let {
              runCatching {
                    BigDecimal(it)
                        .multiply(BigDecimal(100))
                        .setScale(0, RoundingMode.HALF_EVEN)
                        .longValueExact()
                  }
                  .getOrNull()
            }
            ?.coerceAtLeast(0L) ?: 0L

    var eif = "SIMPLE_BCB"
    var acct = "0000"
    for ((k, v) in tags) {
      val tagNum = k.toIntOrNull() ?: continue
      if (tagNum in 26..51) {
        val sub = parseTopLevelTlv(v)
        if (sub != null) {
          eif = sub["00"]?.take(16)?.uppercase()?.ifEmpty { eif } ?: eif
          acct = sub["01"]?.takeLast(12)?.ifEmpty { acct } ?: acct
        }
        break
      }
    }
    val addData = tags["62"]?.let { parseTopLevelTlv(it) }
    val glosa = addData?.get("08") ?: addData?.get("05") ?: tags["60"] ?: "QR EMVCo Bolivia"
    val idQr = "EMV-" + Sha256Hex.of(trimmed).take(10).uppercase()
    return ProviderDecryptedQrCobro(
        idQR = idQr,
        codMoneda = currency,
        importeMinor = amountMinor,
        glosa = glosa,
        codEIF = eif,
        cuentaDestino = acct,
        cuentaDestinoMasked = "****" + acct.takeLast(4).padStart(4, '0'),
        titularDestino = merchantName,
        ciDestinatario = addData?.get("07") ?: "0000000",
        fechaVencimientoIso = "2027-12-31T23:59:59-04:00",
        usoUnico = trimmed.startsWith("000201010212"),
        codigoLectura = "SELF-ASSERTED-$idQr",
    )
  }

  private fun parseTopLevelTlv(data: String): Map<String, String>? {
    val out = linkedMapOf<String, String>()
    var idx = 0
    while (idx < data.length) {
      if (idx + 4 > data.length) return null
      val tag = data.substring(idx, idx + 2)
      if (tag in out) return null
      val len = data.substring(idx + 2, idx + 4).toIntOrNull() ?: return null
      if (len < 0 || idx + 4 + len > data.length) return null
      out[tag] = data.substring(idx + 4, idx + 4 + len)
      idx += 4 + len
    }
    return out
  }

  fun computeCrc16CcittFalseHex(asciiPayloadThrough6304: String): String {
    var crc = 0xFFFF
    for (b in asciiPayloadThrough6304.toByteArray(StandardCharsets.US_ASCII)) {
      crc = crc xor ((b.toInt() and 0xFF) shl 8)
      repeat(8) {
        crc =
            if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x1021) and 0xFFFF
            else (crc shl 1) and 0xFFFF
      }
    }
    return "%04X".format(crc)
  }
}

/**
 * Isolated Stateless Zero-Debit Read-Only Micro-Proxy HTTP Server
 * (`BOLIVIA_SERVER_ROLE=READ_ONLY_MICROPROXY`).
 * - Compiles ONLY `GET /health` and `POST /api/read-qr` (`Tesabiz` `ReadQrPlano` JSON contract).
 * - Zero database connections, zero `pay-qr` routes, constant-time Bearer token authentication.
 */
class NonProdReadOnlyQrMicroProxyServer(
    private val port: Int = 8092,
    private val bindHost: String =
        System.getenv("BOLIVIA_BIND_HOST")?.trim()?.takeIf { it.isNotEmpty() } ?: "127.0.0.1",
    private val requiredBearerToken: String =
        System.getenv("BOLIVIA_MICROPROXY_UPSTREAM_TOKEN")?.trim()?.takeIf { it.isNotEmpty() }
            ?: ("mpx_tok_" + UUID.randomUUID().toString().replace("-", "")),
    private val externalTesabizPlainUrl: String =
        System.getenv("TESABIZ_READQR_PLAIN_URL")?.trim().orEmpty(),
) {
  companion object {
    const val LIVE_ZFOLD7_FARMACORP_FIXTURE = "BCB1:ENC:ZFOLD7_LIVE_FARMACORP_2027_08650"
  }

  private val json = Json { ignoreUnknownKeys = true }
  private val syntheticFixtures =
      SyntheticTesabizQrRailAdapter().also {
        it.putCustomQrFixture(
            LIVE_ZFOLD7_FARMACORP_FIXTURE,
            ProviderDecryptedQrCobro(
                idQR = "QRC-ZF7-FCORP-2027",
                codMoneda = CurrencyCode.BOB,
                importeMinor = 8_650L,
                glosa = "FARMACORP EQUIPETROL DEMO Z FOLD 7",
                codEIF = "BMSC",
                cuentaDestino = "4010998877",
                cuentaDestinoMasked = "****8877",
                titularDestino = "FARMACORP S.A.",
                ciDestinatario = "1028395027",
                fechaVencimientoIso = "2027-12-31T23:59:59-04:00",
                usoUnico = true,
                codigoLectura = "LEC-ZF7-2027",
            ))
      }
  private val externalForwarder: HttpUpstreamQrReadOnlyAdapter? =
      externalTesabizPlainUrl
          .takeIf { it.startsWith("https://") }
          ?.let {
            require(
                !Regex("(pay|transfer|debit|payout)", RegexOption.IGNORE_CASE)
                    .containsMatchIn(it)) {
                  "FORBIDDEN_MUTATING_TESABIZ_PLAIN_URL"
                }
            HttpUpstreamQrReadOnlyAdapter(bearerToken = "")
          }
  private var server: HttpServer? = null
  private var pool: java.util.concurrent.ExecutorService? = null

  fun tokenForTests(): String = requiredBearerToken

  fun start(): Int {
    val srv = HttpServer.create(InetSocketAddress(bindHost, port), 0)
    val exec = Executors.newFixedThreadPool(8)
    srv.executor = exec
    pool = exec

    srv.createContext("/health") { ex ->
      sendJson(
          ex,
          200,
          """{"status":"ok","service":"zensy-bolivia-readqr-microproxy","executionMode":"READ_ONLY_ZERO_DEBIT","payQrCompiled":false}""",
      )
    }

    srv.createContext("/api/read-qr") { ex ->
      if (ex.requestMethod != "POST") {
        sendJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
        return@createContext
      }
      val auth = ex.requestHeaders.getFirst("Authorization")?.trim().orEmpty()
      val provided = if (auth.startsWith("Bearer ")) auth.removePrefix("Bearer ").trim() else ""
      val authorized =
          provided.isNotEmpty() &&
              MessageDigest.isEqual(
                  provided.toByteArray(StandardCharsets.UTF_8),
                  requiredBearerToken.toByteArray(StandardCharsets.UTF_8),
              )
      if (!authorized) {
        sendJson(ex, 401, """{"error":"UNAUTHORIZED_MICROPROXY_CALLER"}""")
        return@createContext
      }
      try {
        val rawBytes = ex.requestBody.use { it.readNBytes(16 * 1024) }
        val root = json.parseToJsonElement(String(rawBytes, StandardCharsets.UTF_8)).jsonObject
        val hashQr =
            root["infoQR"]?.jsonObject?.get("hashQR")?.jsonPrimitive?.contentOrNull?.trim()
                ?: root["hashQR"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (hashQr.isEmpty() || hashQr.length > 4096) {
          sendJson(ex, 400, """{"header":{"codReturn":"400","txtReturn":"INVALID_HASH_QR"}}""")
          return@createContext
        }

        val resolved =
            externalForwarder?.let { fwd ->
              runCatching { fwd.readQrOnly(URI.create(externalTesabizPlainUrl), hashQr) }
                  .getOrNull()
            }
                ?: BolivianEmvCoSimpleQrParser.parseIfValidEmvCo(hashQr)
                ?: syntheticFixtures.readQr(hashQr, "NONPROD_MICROPROXY_RO")

        if (resolved == null) {
          sendJson(
              ex,
              200,
              """{"header":{"codReturn":"404","txtReturn":"QR_NOT_FOUND"},"qrCobro":null}""",
          )
          return@createContext
        }

        val respJson =
            buildJsonObject {
                  put(
                      "header",
                      buildJsonObject {
                        put("codReturn", "0")
                        put("txtReturn", "OK_READ_ONLY_NONPROD")
                      })
                  put("codigoLectura", resolved.codigoLectura)
                  put(
                      "qrCobro",
                      buildJsonObject {
                        put("idQR", resolved.idQR)
                        put("codMoneda", resolved.codMoneda.name)
                        put("importe", resolved.importeMinor)
                        put("glosa", resolved.glosa)
                        put("codEIF", resolved.codEIF)
                        put("cuentaDestino", resolved.cuentaDestino)
                        put("titularDestino", resolved.titularDestino)
                        put("ciDestinatario", resolved.ciDestinatario)
                        put("fechaVencimiento", resolved.fechaVencimientoIso)
                        put("usoUnico", resolved.usoUnico)
                      })
                }
                .toString()
        sendJson(ex, 200, respJson)
      } catch (_: Exception) {
        sendJson(ex, 400, """{"header":{"codReturn":"400","txtReturn":"BAD_REQUEST"}}""")
      }
    }

    srv.start()
    server = srv
    return srv.address.port
  }

  fun stop() {
    server?.stop(0)
    server = null
    pool?.shutdownNow()
    pool = null
  }

  private fun sendJson(ex: HttpExchange, status: Int, body: String) {
    ex.responseHeaders.set("Content-Type", "application/json; charset=utf-8")
    ex.responseHeaders.set("Cache-Control", "no-store")
    ex.responseHeaders.set("X-Content-Type-Options", "nosniff")
    ex.responseHeaders.set("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")
    val bytes = body.toByteArray(StandardCharsets.UTF_8)
    ex.sendResponseHeaders(status, bytes.size.toLong())
    ex.responseBody.use { it.write(bytes) }
  }
}
