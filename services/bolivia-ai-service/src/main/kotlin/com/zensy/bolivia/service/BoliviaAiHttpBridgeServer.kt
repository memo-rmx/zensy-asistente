package com.zensy.bolivia.service

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.zensy.bolivia.comparator.VerifiedAssistedCartQrHandoff
import com.zensy.bolivia.mlops.CoarseZoneAggregateInput
import com.zensy.bolivia.mlops.DistillationProvenance
import com.zensy.bolivia.ports.BillerEcosystem
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.GroupCollectionKind
import com.zensy.bolivia.ports.LedgerEnvelopeScope
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.whatsapp.SignedNativeAppDeepLink
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ShareQrHttpReq(
    val rawPayload: String,
    val sourceHint: String = "Sharesheet",
    val expectedMerchantHint: String = "",
    val userNote: String = "",
    val detectedQrCount: Int = 1,
)

@Serializable
data class RegisterKeyHttpReq(
    val keyId: String,
    val publicKeySpkiBase64: String,
    val platform: String = "WEBAUTHN_SANDBOX",
)

@Serializable
data class ChallengeHttpReq(
    val vaultItemId: String,
    val deviceKeyId: String = "",
    val orderRef: String = "VAULT-DIRECT",
    val includeDemoSignature: Boolean = false,
)

@Serializable
data class ChallengeHttpResp(
    val challengeId: String,
    val canonicalJson: String,
    val digestSha256Hex: String,
    val deviceKeyId: String,
    val demoSignatureBase64: String? = null,
    val requiresStepUp: Boolean,
    val stepUpChallengeCode: String? = null,
)

@Serializable
data class AuthorizePayHttpReq(
    val vaultItemId: String,
    val challengeId: String,
    val deviceKeyId: String,
    val signatureBase64: String,
    val stepUpChallengeCode: String? = null,
)

@Serializable data class VaultActionReq(val vaultItemId: String)

@Serializable
data class SiatImportHttpReq(
    val rawQrOrPipe: String,
    val declaredTotalMinor: Long = 0L,
    val issuedDateIso: String = "2026-11-26",
    val linkedTxId: String? = null,
)

@Serializable
data class SiatXmlHttpReq(
    val xmlPayload: String,
    val isHomeUtilityRnd: Boolean = false,
)

@Serializable data class SiatVoidHttpReq(val invoiceId: String)

@Serializable
data class SiatLinkHttpReq(
    val invoiceId: String,
    val plannerTxId: String,
    val allocatedMinor: Long,
    val linkKind: String = "FULL_1_1",
)

@Serializable
data class BillerLookupHttpReq(
    val ecosystem: BillerEcosystem,
    val billerCode: String,
    val customerRef: String,
)

@Serializable
data class CreateGroupCollectionHttpReq(
    val kind: GroupCollectionKind,
    val periodKey: String,
    val beneficiaryMerchantId: String,
    val unitCodes: List<String> = emptyList(),
    val unitAmountMinor: Long,
    val serverGeneratedSchoolUnitCount: Int = 0,
)

@Serializable
data class ReconcileGroupSlotHttpReq(
    val collectionId: String,
    val slotId: String,
    val confirmedAmountMinor: Long,
    val providerTxId: String = "PTX-HTTP-0001",
)

@Serializable
data class CreatePasanakuHttpReq(
    val groupAlias: String,
    val participantAliases: List<String>,
    val startDateIso: String = "2026-12-05",
    val disclaimerAccepted: Boolean,
)

@Serializable
data class GremialEntryHttpReq(
    val scope: LedgerEnvelopeScope,
    val amountMinor: Long,
    val description: String,
)

@Serializable data class AssistantHttpReq(val prompt: String, val aiEnabled: Boolean = true)

@Serializable data class FreezeHttpReq(val frozen: Boolean)

@Serializable data class ResetHttpReq(val scope: String = "all")

@Serializable
data class TelcoCompareHttpReq(
    val currentMonthlySpendMinor: Long = 24_000L,
    val minSpeedMbps: Int = 80,
)

@Serializable
data class KwhSimHttpReq(
    val distributor: String = "CRE",
    val consumptionKwh: Int = 110,
)

@Serializable
data class DeliveryCompareHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val basketMinor: Long = 8_500L,
)

@Serializable
data class FarmacorpCartHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val quantitiesBySku: Map<String, Int>,
    val buyerRazonSocial: String,
)

@Serializable
data class FarmacorpCartHttpResp(
    val handoff: VerifiedAssistedCartQrHandoff,
    val vaultItem: VaultQrItem,
)

@Serializable
data class WhatsAppTurnHttpReq(
    val messageText: String,
    val targetVaultItemIdForSign: String? = null,
)

@Serializable
data class ShadowEvalHttpReq(
    val candidateModelTag: String = "google/gemma-4-26b-a4b-it-lora-bo-v1",
)

@Serializable
data class NubefinTokenizeHttpReq(
    val provenance: DistillationProvenance = DistillationProvenance.SYNTHETIC_DETERMINISTIC_BO,
    val targetBaseModel: String = "google/gemma-4-e4b-it",
    val rawPrompt: String,
    val rawStructuredTarget: String,
)

class BoliviaAiHttpBridgeServer(
    private val service: BoliviaAiWorkspaceService = BoliviaAiWorkspaceService(),
    private val port: Int = 8091,
    private val allowDemoSignatureHelper: Boolean = false,
    val sandboxSessionToken: String =
        System.getenv("BOLIVIA_SANDBOX_TOKEN")
            ?: ("zbo_tok_" + UUID.randomUUID().toString().replace("-", "")),
    private val sessionUser: UserId = UserId("persona_elena_scz"),
) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
  private var server: HttpServer? = null

  companion object {
    private const val MAX_REQUEST_BYTES = 32 * 1024
  }

  fun start(): Int {
    val srv = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
    srv.createContext("/health") { ex ->
      if (!isAllowedHost(ex)) {
        respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
      } else {
        respondJson(ex, 200, """{"status":"ok","service":"bolivia-ai-service"}""")
      }
    }
    srv.createContext("/api/bolivia/v1/state") { ex ->
      handleGet(ex) { uid -> json.encodeToString(service.snapshot(uid)) }
    }
    srv.createContext("/api/bolivia/v1/share-qr") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ShareQrHttpReq>(body)
        json.encodeToString(
            service.shareAndIntake(
                uid,
                req.rawPayload,
                req.sourceHint,
                req.expectedMerchantHint,
                req.userNote,
                req.detectedQrCount,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/register-key") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<RegisterKeyHttpReq>(body)
        service.registerBrowserKey(uid, req.keyId, req.publicKeySpkiBase64, req.platform)
        json.encodeToString(service.snapshot(uid))
      }
    }
    srv.createContext("/api/bolivia/v1/challenge") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ChallengeHttpReq>(body)
        val snap = service.snapshot(uid)
        val keyId = req.deviceKeyId.ifBlank { snap.defaultDemoDeviceKeyId }
        val ch = service.createDynamicLinkingChallenge(uid, req.vaultItemId, keyId, req.orderRef)
        val demoSig =
            if (allowDemoSignatureHelper &&
                req.includeDemoSignature &&
                keyId == snap.defaultDemoDeviceKeyId) {
              service.signWithDemoHardwareKey(uid, ch.canonicalJson).second
            } else {
              null
            }
        json.encodeToString(
            ChallengeHttpResp(
                challengeId = ch.challengeId,
                canonicalJson = ch.canonicalJson,
                digestSha256Hex = ch.digestSha256Hex,
                deviceKeyId = keyId,
                demoSignatureBase64 = demoSig,
                requiresStepUp = ch.requiresStepUp,
                stepUpChallengeCode = ch.stepUpChallengeCode,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/authorize-pay") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<AuthorizePayHttpReq>(body)
        json.encodeToString(
            service.authorizeAndPay(
                uid,
                req.vaultItemId,
                req.challengeId,
                req.deviceKeyId,
                req.signatureBase64,
                req.stepUpChallengeCode,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/reconcile-qr") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<VaultActionReq>(body)
        json.encodeToString(service.reconcileInProcessQr(uid, req.vaultItemId))
      }
    }
    srv.createContext("/api/bolivia/v1/archive-qr") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<VaultActionReq>(body)
        json.encodeToString(service.archiveVaultQr(uid, req.vaultItemId))
      }
    }
    srv.createContext("/api/bolivia/v1/support-evidence") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<VaultActionReq>(body)
        json.encodeToString(service.getSupportPaymentEvidence(uid, req.vaultItemId))
      }
    }
    srv.createContext("/api/bolivia/v1/siat-import") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<SiatImportHttpReq>(body)
        json.encodeToString(
            service.importSiatDocument(
                uid, req.rawQrOrPipe, req.declaredTotalMinor, req.issuedDateIso, req.linkedTxId))
      }
    }
    srv.createContext("/api/bolivia/v1/siat-xml") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<SiatXmlHttpReq>(body)
        json.encodeToString(
            service.importSiatXml(
                uid,
                req.xmlPayload,
                userDeclaredCiNit = null,
                isHomeUtilityRnd = req.isHomeUtilityRnd))
      }
    }
    srv.createContext("/api/bolivia/v1/siat-link") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<SiatLinkHttpReq>(body)
        json.encodeToString(
            service.linkSiatFlexible(
                uid, req.invoiceId, req.plannerTxId, req.allocatedMinor, req.linkKind))
      }
    }
    srv.createContext("/api/bolivia/v1/siat-void") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<SiatVoidHttpReq>(body)
        json.encodeToString(service.voidOrRectifySiatInvoice(uid, req.invoiceId))
      }
    }
    srv.createContext("/api/bolivia/v1/biller-lookup") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<BillerLookupHttpReq>(body)
        json.encodeToString(
            service.lookupBiller(uid, req.ecosystem, req.billerCode, req.customerRef))
      }
    }
    srv.createContext("/api/bolivia/v1/group-collection") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<CreateGroupCollectionHttpReq>(body)
        json.encodeToString(
            service.createDirectGroupCollection(
                uid,
                req.kind,
                req.periodKey,
                req.beneficiaryMerchantId,
                req.unitCodes,
                req.unitAmountMinor,
                req.serverGeneratedSchoolUnitCount,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/group-reconcile") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ReconcileGroupSlotHttpReq>(body)
        json.encodeToString(
            service.reconcileGroupUnitSlot(
                uid, req.collectionId, req.slotId, req.confirmedAmountMinor, req.providerTxId))
      }
    }
    srv.createContext("/api/bolivia/v1/pasanaku") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<CreatePasanakuHttpReq>(body)
        json.encodeToString(
            service.createPasanakuNotebook(
                uid,
                req.groupAlias,
                req.participantAliases,
                req.startDateIso,
                req.disclaimerAccepted,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/gremial-entry") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<GremialEntryHttpReq>(body)
        json.encodeToString(
            service.recordGremialAnalyticalEntry(uid, req.scope, req.amountMinor, req.description))
      }
    }
    srv.createContext("/api/bolivia/v1/assistant") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<AssistantHttpReq>(body)
        json.encodeToString(service.handleScopedAssistantTurn(uid, req.prompt, req.aiEnabled))
      }
    }
    srv.createContext("/api/bolivia/v1/comparator-telco") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<TelcoCompareHttpReq>(body)
        json.encodeToString(
            service.compareTelcoPlans(uid, req.currentMonthlySpendMinor, req.minSpeedMbps))
      }
    }
    srv.createContext("/api/bolivia/v1/comparator-kwh") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<KwhSimHttpReq>(body)
        json.encodeToString(
            service.simulateElectricityKwh(uid, req.distributor, req.consumptionKwh))
      }
    }
    srv.createContext("/api/bolivia/v1/comparator-delivery") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<DeliveryCompareHttpReq>(body)
        json.encodeToString(service.compareCityDelivery(uid, req.city, req.basketMinor))
      }
    }
    srv.createContext("/api/bolivia/v1/card-radar") { ex ->
      handleGet(ex) { uid -> json.encodeToString(service.getInformativeCardRadar(uid)) }
    }
    srv.createContext("/api/bolivia/v1/farmacorp-cart-qr") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<FarmacorpCartHttpReq>(body)
        val (handoff, vaultItem) =
            service.buildAndVerifyFarmacorpCartQr(
                uid, req.city, req.quantitiesBySku, req.buyerRazonSocial)
        json.encodeToString(FarmacorpCartHttpResp(handoff, vaultItem))
      }
    }
    srv.createContext("/api/bolivia/v1/whatsapp-turn") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<WhatsAppTurnHttpReq>(body)
        json.encodeToString(
            service.handleWhatsAppScopedTurn(uid, req.messageText, req.targetVaultItemIdForSign))
      }
    }
    srv.createContext("/api/bolivia/v1/whatsapp-verify-deeplink") { ex ->
      handlePost(ex) { uid, body ->
        val dl = json.decodeFromString<SignedNativeAppDeepLink>(body)
        val ok = service.verifyWhatsAppDeepLink(uid, dl)
        """{"verified":$ok}"""
      }
    }
    srv.createContext("/api/bolivia/v1/mlops-shadow-eval") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ShadowEvalHttpReq>(body)
        json.encodeToString(service.evaluateSovereignGemma4ShadowSuite(uid, req.candidateModelTag))
      }
    }
    srv.createContext("/api/bolivia/v1/mlops-tokenize") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<NubefinTokenizeHttpReq>(body)
        json.encodeToString(
            service.exportCleanNubefinTrace(
                uid,
                req.provenance,
                req.targetBaseModel,
                req.rawPrompt,
                req.rawStructuredTarget,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/mlops-manifest") { ex ->
      handleGet(ex) { uid -> json.encodeToString(service.getPrivateMLOpsManifest(uid)) }
    }
    srv.createContext("/api/bolivia/v1/zone-k-check") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<CoarseZoneAggregateInput>(body)
        val allowed = service.checkCoarseZoneAggregate(uid, req)
        """{"allowed":$allowed}"""
      }
    }
    srv.createContext("/api/bolivia/v1/freeze-switch") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<FreezeHttpReq>(body)
        service.dynamicLinking.setFastAuthorizationsFrozen(uid, req.frozen)
        json.encodeToString(service.snapshot(uid))
      }
    }
    srv.createContext("/api/bolivia/v1/reset") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ResetHttpReq>(body)
        service.resetDemo(uid, req.scope)
        json.encodeToString(service.snapshot(uid))
      }
    }
    srv.start()
    server = srv
    return srv.address.port
  }

  fun stop() {
    server?.stop(0)
    server = null
  }

  private fun isAllowedHost(ex: HttpExchange): Boolean {
    val hostHeader = ex.requestHeaders.getFirst("Host")?.lowercase()?.trim().orEmpty()
    val hostOnly = hostHeader.substringBefore(':')
    return hostOnly == "127.0.0.1" || hostOnly == "localhost"
  }

  private fun authenticateSessionUser(ex: HttpExchange): UserId? {
    val auth = ex.requestHeaders.getFirst("Authorization")?.trim().orEmpty()
    if (!auth.startsWith("Bearer ")) return null
    val provided = auth.removePrefix("Bearer ").trim()
    val ok =
        MessageDigest.isEqual(
            provided.toByteArray(StandardCharsets.UTF_8),
            sandboxSessionToken.toByteArray(StandardCharsets.UTF_8),
        )
    return if (ok) sessionUser else null
  }

  private fun readBoundedBody(ex: HttpExchange): String {
    val buf = ByteArray(MAX_REQUEST_BYTES + 1)
    var total = 0
    ex.requestBody.use { stream ->
      while (total <= MAX_REQUEST_BYTES) {
        val read = stream.read(buf, total, buf.size - total)
        if (read < 0) break
        total += read
      }
    }
    require(total <= MAX_REQUEST_BYTES) { "PAYLOAD_TOO_LARGE" }
    return String(buf, 0, total, StandardCharsets.UTF_8)
  }

  private fun handleGet(ex: HttpExchange, block: (UserId) -> String) {
    if (!isAllowedHost(ex)) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
      return
    }
    if (ex.requestMethod == "OPTIONS") {
      respondJson(ex, 204, "")
      return
    }
    val uid = authenticateSessionUser(ex)
    if (uid == null) {
      respondJson(ex, 401, """{"error":"UNAUTHORIZED"}""")
      return
    }
    try {
      respondJson(ex, 200, block(uid))
    } catch (_: NoSuchElementException) {
      respondJson(ex, 404, """{"error":"NOT_FOUND"}""")
    } catch (e: Exception) {
      respondJson(ex, 400, """{"error":${json.encodeToString(e.message ?: "BAD_REQUEST")}}""")
    }
  }

  private fun handlePost(ex: HttpExchange, block: (UserId, String) -> String) {
    if (!isAllowedHost(ex)) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
      return
    }
    if (ex.requestMethod == "OPTIONS") {
      respondJson(ex, 204, "")
      return
    }
    if (ex.requestMethod != "POST") {
      respondJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
      return
    }
    val ct = ex.requestHeaders.getFirst("Content-Type")?.lowercase().orEmpty()
    if (!ct.startsWith("application/json")) {
      respondJson(ex, 415, """{"error":"UNSUPPORTED_MEDIA_TYPE"}""")
      return
    }
    val uid = authenticateSessionUser(ex)
    if (uid == null) {
      respondJson(ex, 401, """{"error":"UNAUTHORIZED"}""")
      return
    }
    try {
      val body = readBoundedBody(ex)
      respondJson(ex, 200, block(uid, body))
    } catch (_: NoSuchElementException) {
      respondJson(ex, 404, """{"error":"NOT_FOUND"}""")
    } catch (e: Exception) {
      respondJson(ex, 400, """{"error":${json.encodeToString(e.message ?: "BAD_REQUEST")}}""")
    }
  }

  private fun respondJson(ex: HttpExchange, code: Int, body: String) {
    val origin = ex.requestHeaders.getFirst("Origin")
    val allowedOrigins =
        setOf("http://localhost:5173", "http://127.0.0.1:5173", "http://127.0.0.1:4195")
    if (origin != null && origin in allowedOrigins) {
      ex.responseHeaders.set("Access-Control-Allow-Origin", origin)
      ex.responseHeaders.set("Vary", "Origin")
    }
    ex.responseHeaders.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
    ex.responseHeaders.set("Access-Control-Allow-Headers", "Content-Type, Authorization")
    ex.responseHeaders.set("Content-Type", "application/json; charset=utf-8")
    if (code == 204) {
      ex.sendResponseHeaders(204, -1)
      ex.close()
      return
    }
    val bytes = body.toByteArray(StandardCharsets.UTF_8)
    ex.sendResponseHeaders(code, bytes.size.toLong())
    ex.responseBody.use { it.write(bytes) }
  }
}

fun main() {
  val port = System.getenv("PORT")?.toIntOrNull() ?: 8091
  val srv = BoliviaAiHttpBridgeServer(port = port)
  val bound = srv.start()
  println("Zensy Asistente Bolivia HTTP bridge listening on http://127.0.0.1:$bound")
  Thread.currentThread().join()
}
