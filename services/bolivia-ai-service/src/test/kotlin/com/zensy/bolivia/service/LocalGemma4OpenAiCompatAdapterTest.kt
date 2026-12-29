package com.zensy.bolivia.service

import com.sun.net.httpserver.HttpServer
import com.zensy.bolivia.ports.RoutedAssistantGeneration
import com.zensy.bolivia.ports.SovereignLlmRouterPort
import com.zensy.bolivia.ports.UserId
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

/** Phase 5: local Gemma 4 llama-server OpenAI-compat adapter + Shadow Flywheel wiring. */
class LocalGemma4OpenAiCompatAdapterTest {

  private val servers = mutableListOf<HttpServer>()
  private val json = Json { ignoreUnknownKeys = true }
  private val user = UserId("persona_elena_scz")

  @AfterEach
  fun tearDown() {
    servers.forEach { it.stop(0) }
  }

  private class Stub(
      val port: Int,
      val requests: CopyOnWriteArrayList<Pair<String, String>>,
      val paths: CopyOnWriteArrayList<String>,
      val hits: AtomicInteger,
  )

  /** Local llama-server stub: handler receives request body and returns (status, body). */
  private fun startStub(
      delayMs: Long = 0,
      handler: (String) -> Pair<Int, String>,
  ): Stub {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.executor = Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
    val requests = CopyOnWriteArrayList<Pair<String, String>>()
    val paths = CopyOnWriteArrayList<String>()
    val hits = AtomicInteger(0)
    server.createContext("/") { ex ->
      hits.incrementAndGet()
      val body = ex.requestBody.readBytes().toString(StandardCharsets.UTF_8)
      requests.add(ex.requestMethod to body)
      paths.add(ex.requestURI.path)
      if (delayMs > 0) Thread.sleep(delayMs)
      val (status, resp) = handler(body)
      val bytes = resp.toByteArray(StandardCharsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(status, bytes.size.toLong())
      ex.responseBody.use { it.write(bytes) }
    }
    server.start()
    servers.add(server)
    return Stub(server.address.port, requests, paths, hits)
  }

  private fun openAiReply(content: String): String {
    val escaped = JsonPrimitive(content).toString()
    return """{"id":"chatcmpl-stub","object":"chat.completion","choices":[{"index":0,"message":{"role":"assistant","content":$escaped},"finish_reason":"stop"}]}"""
  }

  private fun closedPort(): Int = ServerSocket(0).use { it.localPort }

  private fun config(
      url: String,
      timeoutMs: Long = 2_000L,
      model: String = LocalGemma4RuntimeConfig.DEFAULT_MODEL,
      primary: Boolean = false,
  ) =
      LocalGemma4RuntimeConfig(
          enabled = true,
          chatCompletionsUrl = LocalGemma4RuntimeConfig.normalizeChatCompletionsUrl(url),
          modelName = model,
          timeoutMs = timeoutMs,
          localPrimaryOptIn = primary,
          endpointSource = LocalGemma4RuntimeConfig.ENV_URL,
      )

  private class RecordingPrimary : SovereignLlmRouterPort {
    val calls = AtomicInteger(0)

    override fun routeScopedTurn(
        userId: UserId,
        sanitizedPrompt: String,
        aiEnabled: Boolean,
        authoritativeMetrics: Map<String, String>,
        deterministicSummary: String,
    ): RoutedAssistantGeneration {
      calls.incrementAndGet()
      val tool = BoliviaAgentToolRegistry.selectToolForPrompt(sanitizedPrompt)
      return RoutedAssistantGeneration(
          replyMarkdown = "PRIMARY::$deterministicSummary",
          modelVersionTag = "primary-engine-stub",
          executedToolName = tool.toolName,
          autonomyTier = tool.tier.name,
          usedDeterministicFallback = false,
      )
    }
  }

  private val prompt = "Comparame el precio del te entre IC Norte y La Cancha"
  private val summary = "Disponible para gastar: Bs 1.663,50."
  private val metrics = mapOf("ats" to "Bs 1.663,50")

  @Test
  fun sendsExactOpenAiCompatPayloadWithJsonSchemaTemperatureZeroAndModel() {
    val stub =
        startStub {
          200 to
              openAiReply(
                  """{"task":"TOOL_ROUTE","tool":"comparator_sku_tea","tier":"A0","args":{"city":"CBBA"},"summary":"Consulta de solo lectura A0 completada."}""")
        }
    val adapter =
        LocalGemma4OpenAiCompatAdapter(
            config = config("http://127.0.0.1:${stub.port}", model = "zensy-gemma4-e4b-bolivia-v2"))
    val result = adapter.completeStructured(prompt)
    (result is LocalGemma4CallResult.Success) shouldBe true
    val decision = (result as LocalGemma4CallResult.Success).decision
    decision.task shouldBe "TOOL_ROUTE"
    decision.toolName shouldBe "comparator_sku_tea"

    stub.paths.single() shouldBe "/v1/chat/completions"
    stub.requests.single().first shouldBe "POST"
    val payload = json.parseToJsonElement(stub.requests.single().second).jsonObject
    payload["model"]!!.jsonPrimitive.content shouldBe "zensy-gemma4-e4b-bolivia-v2"
    payload["temperature"]!!.jsonPrimitive.double shouldBe 0.0
    payload["stream"]!!.jsonPrimitive.content shouldBe "false"
    val rf = payload["response_format"]!!.jsonObject
    rf["type"]!!.jsonPrimitive.content shouldBe "json_schema"
    val schema = rf["json_schema"]!!.jsonObject["schema"]!!.jsonObject
    schema["type"]!!.jsonPrimitive.content shouldBe "object"
    schema["required"]!!.jsonArray.map { it.jsonPrimitive.content } shouldBe listOf("task")
    schema["properties"]!!.jsonObject["task"]!!.jsonObject["enum"]!!.jsonArray
        .map { it.jsonPrimitive.content }
        .toSet() shouldBe LocalGemma4OpenAiCompatAdapter.KNOWN_TASKS
    val messages = payload["messages"]!!.jsonArray
    messages.size shouldBe 2
    messages[0].jsonObject["role"]!!.jsonPrimitive.content shouldBe "system"
    messages[1].jsonObject["role"]!!.jsonPrimitive.content shouldBe "user"
    messages[1].jsonObject["content"]!!.jsonPrimitive.content shouldBe prompt
  }

  @Test
  fun urlNormalizationAcceptsBaseV1AndFullChatCompletionsPaths() {
    LocalGemma4RuntimeConfig.normalizeChatCompletionsUrl("http://127.0.0.1:8080") shouldBe
        "http://127.0.0.1:8080/v1/chat/completions"
    LocalGemma4RuntimeConfig.normalizeChatCompletionsUrl("http://127.0.0.1:8080/") shouldBe
        "http://127.0.0.1:8080/v1/chat/completions"
    LocalGemma4RuntimeConfig.normalizeChatCompletionsUrl("http://127.0.0.1:8080/v1") shouldBe
        "http://127.0.0.1:8080/v1/chat/completions"
    LocalGemma4RuntimeConfig.normalizeChatCompletionsUrl(
        "http://127.0.0.1:8080/v1/chat/completions") shouldBe
        "http://127.0.0.1:8080/v1/chat/completions"
  }

  @Test
  fun validJsonParsingFulfillsSovereignLlmRouterPortContractWithKotlinRenderedAmounts() {
    val stub =
        startStub {
          200 to
              openAiReply(
                  """{"task":"TOOL_ROUTE","tool":"budget_single_count_ats","tier":"A0","summary":"Tu disponible verificado es {{metric:m_0}}."}""")
        }
    val port: SovereignLlmRouterPort =
        LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${stub.port}"))
    val out = port.routeScopedTurn(user, "Cuanto puedo gastar este mes?", true, metrics, summary)
    out.usedDeterministicFallback shouldBe false
    out.modelVersionTag shouldBe "local:zensy-gemma4-e4b-bolivia-v2"
    out.replyMarkdown shouldContain "Bs 1.663,50"
    out.executedToolName shouldBe
        BoliviaAgentToolRegistry.selectToolForPrompt("Cuanto puedo gastar este mes?").toolName

    val off = port.routeScopedTurn(user, "Cuanto puedo gastar este mes?", false, metrics, summary)
    off.modelVersionTag shouldBe "deterministic-rules-bo-v1"
    off.usedDeterministicFallback shouldBe true
  }

  @Test
  fun outboundPromptIsTokenizedZeroPiiBeforeReachingLlamaServer() {
    val stub = startStub { 200 to openAiReply("""{"task":"ASISTENTE_BLOCK","cardKind":"FINANCE_SUMMARY"}""") }
    val adapter = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${stub.port}"))
    adapter.routeScopedTurn(user, "Cuanto puedo gastar?", true, metrics, summary)
    val sent = stub.requests.single().second
    sent.contains("1.663") shouldBe false
    sent.contains("Bs 1.663,50") shouldBe false
  }

  @Test
  fun hallucinatedMoneyFromTheLlmIsRejectedByNumberCheckAndFailsSafe() {
    val stub =
        startStub {
          200 to
              openAiReply(
                  """{"task":"TOOL_ROUTE","tool":"budget_single_count_ats","summary":"Tienes Bs 9.999,00 inventados."}""")
        }
    val adapter = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${stub.port}"))
    val out = adapter.routeScopedTurn(user, "Cuanto puedo gastar?", true, metrics, summary)
    out.usedDeterministicFallback shouldBe true
    out.modelVersionTag shouldBe "deterministic-guardrail-fallback-v1"
    out.replyMarkdown.contains("9.999") shouldBe false
    out.replyMarkdown shouldContain summary
  }

  @Test
  fun residualPiiAndUnknownToolsInModelJsonAreRejected() {
    val piiStub =
        startStub {
          200 to
              openAiReply(
                  """{"task":"TOOL_ROUTE","tool":"budget_single_count_ats","summary":"Escribe a cliente@example.com"}""")
        }
    val pii = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${piiStub.port}"))
    pii.routeScopedTurn(user, "Cuanto puedo gastar?", true, metrics, summary)
        .usedDeterministicFallback shouldBe true

    val toolStub = startStub { 200 to openAiReply("""{"task":"TOOL_ROUTE","tool":"transfer_all_funds"}""") }
    val bad = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${toolStub.port}"))
    val res = bad.completeStructured(prompt) as LocalGemma4CallResult.Success
    bad.evaluateDecision(res.decision, prompt, metrics, summary).first shouldBe
        LocalGemma4Outcome.UNKNOWN_TOOL
  }

  @Test
  fun adapterFailsSafeOnUnreachableTimeoutHttpErrorAndMalformedJson() {
    val unreachable =
        LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${closedPort()}"))
    (unreachable.completeStructured(prompt) as LocalGemma4CallResult.Failure).outcome shouldBe
        LocalGemma4Outcome.UNREACHABLE
    val u = unreachable.routeScopedTurn(user, prompt, true, metrics, summary)
    u.usedDeterministicFallback shouldBe true
    u.replyMarkdown shouldContain summary

    val slow = startStub(delayMs = 1_500) { 200 to openAiReply("""{"task":"TOOL_ROUTE"}""") }
    val timeout =
        LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${slow.port}", timeoutMs = 300))
    (timeout.completeStructured(prompt) as LocalGemma4CallResult.Failure).outcome shouldBe
        LocalGemma4Outcome.TIMEOUT
    timeout.routeScopedTurn(user, prompt, true, metrics, summary).usedDeterministicFallback shouldBe
        true

    val err = startStub { 500 to """{"error":"model loading"}""" }
    val httpErr = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${err.port}"))
    (httpErr.completeStructured(prompt) as LocalGemma4CallResult.Failure).outcome shouldBe
        LocalGemma4Outcome.HTTP_ERROR

    val malformed = startStub { 200 to openAiReply("""{"task":"TOOL_ROUTE", "tool": """) }
    val bad = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${malformed.port}"))
    (bad.completeStructured(prompt) as LocalGemma4CallResult.Failure).outcome shouldBe
        LocalGemma4Outcome.JSON_INVALID

    val fenced = startStub { 200 to openAiReply("~~~json\n{\"task\":\"TOOL_ROUTE\"}\n~~~") }
    val noRepair = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${fenced.port}"))
    (noRepair.completeStructured(prompt) as LocalGemma4CallResult.Failure).outcome shouldBe
        LocalGemma4Outcome.JSON_INVALID

    val unknownTask = startStub { 200 to openAiReply("""{"task":"SOMETHING_ELSE"}""") }
    val schema = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${unknownTask.port}"))
    (schema.completeStructured(prompt) as LocalGemma4CallResult.Failure).outcome shouldBe
        LocalGemma4Outcome.SCHEMA_INVALID
  }

  @Test
  fun environmentResolutionEnablesShadowFlywheelByDefaultAndKeepsLegacyCompatibility() {
    val none = LocalGemma4RuntimeConfig.resolve { null }
    none.enabled shouldBe false
    none.mode shouldBe "DISABLED"

    val env1 = mapOf("ZENSY_LOCAL_GEMMA4_URL" to "http://127.0.0.1:8080")
    val shadow = LocalGemma4RuntimeConfig.resolve { env1[it] }
    shadow.enabled shouldBe true
    shadow.mode shouldBe "SHADOW_FLYWHEEL"
    shadow.localPrimaryOptIn shouldBe false
    shadow.modelName shouldBe "zensy-gemma4-e4b-bolivia-v2"
    shadow.timeoutMs shouldBe 2_000L
    shadow.chatCompletionsUrl shouldBe "http://127.0.0.1:8080/v1/chat/completions"
    shadow.endpointSource shouldBe "ZENSY_LOCAL_GEMMA4_URL"

    val env2 =
        mapOf(
            "ZENSY_LOCAL_GEMMA4_URL" to "http://127.0.0.1:8080/v1/chat/completions",
            "ZENSY_LOCAL_GEMMA4_MODEL" to "custom-model",
            "ZENSY_LOCAL_GEMMA4_TIMEOUT_MS" to "1500",
            "ZENSY_LOCAL_GEMMA4_MODE" to "primary",
        )
    val primary = LocalGemma4RuntimeConfig.resolve { env2[it] }
    primary.mode shouldBe "LOCAL_PRIMARY_OPT_IN"
    primary.modelName shouldBe "custom-model"
    primary.timeoutMs shouldBe 1_500L

    val env3 = mapOf("ZENSY_LOCAL_GEMMA4_PRIMARY_ENABLED" to "true")
    LocalGemma4RuntimeConfig.resolve { env3[it] }.localPrimaryOptIn shouldBe false

    // Legacy custom shadow endpoint keeps its existing protocol: NOT hijacked.
    val legacyCustom =
        mapOf("BOLIVIA_GEMMA4_SHADOW_ENDPOINT_URL" to "http://127.0.0.1:9999/gemma4-shadow")
    LocalGemma4RuntimeConfig.resolve { legacyCustom[it] }.enabled shouldBe false

    // Legacy endpoint already OpenAI-compatible is accepted for backwards compatibility.
    val legacyCompat =
        mapOf(
            "BOLIVIA_GEMMA4_SHADOW_ENDPOINT_URL" to "http://127.0.0.1:8080/v1/chat/completions",
            "BOLIVIA_GEMMA4_SHADOW_BEARER_TOKEN" to "tok",
        )
    val legacy = LocalGemma4RuntimeConfig.resolve { legacyCompat[it] }
    legacy.enabled shouldBe true
    legacy.endpointSource shouldBe "BOLIVIA_GEMMA4_SHADOW_ENDPOINT_URL"
    legacy.mode shouldBe "SHADOW_FLYWHEEL"
    legacy.legacyShadowBearerToken shouldBe "tok"

    // Plain HTTP to a non-loopback host is refused.
    val remote = mapOf("ZENSY_LOCAL_GEMMA4_URL" to "http://example.com:8080")
    LocalGemma4RuntimeConfig.resolve { remote[it] }.enabled shouldBe false
  }

  @Test
  fun serviceFactoryHookLeavesPrimaryUntouchedWhenNotConfigured() {
    val primary = RecordingPrimary()
    val wrapped =
        LocalGemma4ShadowFlywheelRouter.wrapIfConfigured(
            primary, LocalGemma4RuntimeConfig.resolve { null })
    (wrapped === primary) shouldBe true

    val stub = startStub { 200 to openAiReply("""{"task":"TOOL_ROUTE"}""") }
    val configured =
        LocalGemma4ShadowFlywheelRouter.wrapIfConfigured(
            primary, config("http://127.0.0.1:${stub.port}"))
    (configured is LocalGemma4ShadowFlywheelRouter) shouldBe true
    (configured as LocalGemma4ShadowFlywheelRouter).mode shouldBe "SHADOW_FLYWHEEL"
  }

  @Test
  fun shadowFlywheelReturnsPrimaryResponseUnchangedAndRecordsTelemetry() {
    val stub =
        startStub {
          200 to
              openAiReply(
                  """{"task":"TOOL_ROUTE","tool":"budget_single_count_ats","tier":"A0","summary":"Consulta A0."}""")
        }
    val primary = RecordingPrimary()
    val router =
        LocalGemma4ShadowFlywheelRouter(
            primary = primary,
            localAdapter = LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${stub.port}")),
        )
    val expected = primary.routeScopedTurn(user, "Cuanto puedo gastar?", true, metrics, summary)
    val actual = router.routeScopedTurn(user, "Cuanto puedo gastar?", true, metrics, summary)
    actual shouldBe expected
    router.awaitShadowQuiescence() shouldBe true

    val rec = router.telemetryRecords().single()
    rec.mode shouldBe "SHADOW_FLYWHEEL"
    rec.jsonValid shouldBe true
    rec.guardrailsPassed shouldBe true
    rec.outcome shouldBe LocalGemma4Outcome.OK_GUARDRAILS_PASSED
    rec.shadowToolName shouldBe "budget_single_count_ats"
    rec.toolParity shouldBe (rec.primaryToolName == "budget_single_count_ats")
    (rec.latencyMs >= 0) shouldBe true
    val snap = router.telemetrySnapshot()
    snap.totalEvaluations shouldBe 1
    snap.jsonValidBps shouldBe 10_000
    snap.zeroPiiTelemetryVerified shouldBe true
    snap.toString().contains("Cuanto") shouldBe false
  }

  @Test
  fun shadowFlywheelIsNonBlockingAndNeverBreaksPrimaryWhenServerDownSlowOrMalformed() {
    val primary = RecordingPrimary()
    val expected = primary.routeScopedTurn(user, prompt, true, metrics, summary)

    val down =
        LocalGemma4ShadowFlywheelRouter(
            primary,
            LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${closedPort()}")))
    down.routeScopedTurn(user, prompt, true, metrics, summary) shouldBe expected
    down.awaitShadowQuiescence() shouldBe true
    down.telemetryRecords().single().outcome shouldBe LocalGemma4Outcome.UNREACHABLE

    val slow = startStub(delayMs = 1_500) { 200 to openAiReply("""{"task":"TOOL_ROUTE"}""") }
    val slowRouter =
        LocalGemma4ShadowFlywheelRouter(
            primary,
            LocalGemma4OpenAiCompatAdapter(
                config = config("http://127.0.0.1:${slow.port}", timeoutMs = 400)))
    val t0 = System.nanoTime()
    slowRouter.routeScopedTurn(user, prompt, true, metrics, summary) shouldBe expected
    val primaryLatencyMs = (System.nanoTime() - t0) / 1_000_000
    (primaryLatencyMs < 350) shouldBe true
    slowRouter.awaitShadowQuiescence() shouldBe true
    slowRouter.telemetryRecords().single().outcome shouldBe LocalGemma4Outcome.TIMEOUT

    val malformed = startStub { 200 to openAiReply("no es json {{{") }
    val badRouter =
        LocalGemma4ShadowFlywheelRouter(
            primary,
            LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${malformed.port}")))
    badRouter.routeScopedTurn(user, prompt, true, metrics, summary) shouldBe expected
    badRouter.awaitShadowQuiescence() shouldBe true
    val rec = badRouter.telemetryRecords().single()
    rec.outcome shouldBe LocalGemma4Outcome.JSON_INVALID
    rec.jsonValid shouldBe false
    badRouter.telemetrySnapshot().failuresCount shouldBe 1
  }

  @Test
  fun explicitLocalPrimaryOptInServesLocalGemma4AndFallsBackToPrimaryOnFailure() {
    val ok = startStub { 200 to openAiReply("""{"task":"ASISTENTE_BLOCK","cardKind":"FINANCE_SUMMARY"}""") }
    val primary = RecordingPrimary()
    val router =
        LocalGemma4ShadowFlywheelRouter(
            primary,
            LocalGemma4OpenAiCompatAdapter(config = config("http://127.0.0.1:${ok.port}", primary = true)),
            localPrimaryOptIn = true,
        )
    router.mode shouldBe "LOCAL_PRIMARY_OPT_IN"
    val before = primary.calls.get()
    val served = router.routeScopedTurn(user, prompt, true, metrics, summary)
    served.modelVersionTag shouldBe "local:zensy-gemma4-e4b-bolivia-v2"
    primary.calls.get() shouldBe before

    val down =
        LocalGemma4ShadowFlywheelRouter(
            primary,
            LocalGemma4OpenAiCompatAdapter(
                config = config("http://127.0.0.1:${closedPort()}", primary = true)),
            localPrimaryOptIn = true,
        )
    val expected = primary.routeScopedTurn(user, prompt, true, metrics, summary)
    down.routeScopedTurn(user, prompt, true, metrics, summary) shouldBe expected
    down.awaitShadowQuiescence() shouldBe true
  }
}
