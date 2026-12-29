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
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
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
)

@Serializable data class StepUpOtpHttpReq(val challengeId: String)

@Serializable data class StepUpOtpHttpResp(val simulatedSandboxOtp: String?)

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
    val buyerNit: String = "",
)

@Serializable
data class FarmacorpCartHttpResp(
    val handoff: VerifiedAssistedCartQrHandoff,
    val vaultItem: VaultQrItem,
)

@Serializable
data class CartOrderPolicyHttpReq(
    val minSubtotalMinor: Long,
)

@Serializable
data class CartOrderPolicyHttpResp(
    val minSubtotalMinor: Long,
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

@Serializable
data class ReceiptOcrHttpReq(
    val rawOcrText: String,
    val confidenceBps: Int = 9_200,
)

@Serializable
data class ReceiptOcrImageHttpReq(
    val imageDataUrl: String,
    val hintEs: String = "",
)

@Serializable
data class VoiceDraftHttpReq(
    val transcriptEsBo: String,
)

@Serializable
data class VoiceTranscribeDraftHttpReq(
    val audioBase64: String,
    val mimeType: String = "audio/webm",
)

@Serializable
data class SiatConfirmQrAmountHttpReq(
    val invoiceId: String,
    val declaredTotalMinor: Long,
)

@Serializable
data class DiasporaBillHttpReq(
    val beneficiaryAliasBo: String,
    val ecosystem: BillerEcosystem = BillerEcosystem.SINTESIS_PAGOSNET,
    val billerCode: String = "CRE",
    val customerReference: String,
    val billAmountBobMinor: Long,
)

@Serializable
data class MobileTopUpHttpReq(
    val operatorCode: String = "ENTEL",
    val boliviaPhone8Digits: String,
    val packageBobMinor: Long = 3_000L,
)

@Serializable
data class CartExpiryActionHttpReq(
    val vaultItemId: String,
    val action: String = "REGENERATE",
)

@Serializable
data class RegulatoryGateHttpReq(
    val targetEnvironment: BoliviaOperatingEnvironment =
        BoliviaOperatingEnvironment.SANDBOX_SYNTHETIC,
    val signoffs: RegulatoryComplianceSignoffs = RegulatoryComplianceSignoffs(),
)

@Serializable data class OmnibarParseHttpReq(val rawInputEsBo: String)

@Serializable
data class ConfirmA1DraftHttpReq(
    val rawPrompt: String = "",
    val kind: EditableA1DraftKind,
    val titleEs: String,
    val amountMinor: Long,
    val nitOrRef: String = "",
)

@Serializable
data class MicroProxyEnrollDeviceHttpReq(
    val keyId: String,
    val publicKeySpkiBase64: String,
    val platform: String = "STRONGBOX_ZFOLD7",
    val popTimestampEpochSec: Long = 0L,
    val popSignatureDerBase64: String = "",
)

@Serializable
data class MicroProxyRegisterDeviceResp(
    val registered: Boolean,
    val deviceKeyId: String,
)

@Serializable
data class MicroProxyReadQrHttpReq(
    val deviceKeyId: String,
    val rawQrPayload: String,
    val timestampEpochSec: Long,
    val nonce: String,
    val deviceSignatureDerBase64: String,
    val saveToVault: Boolean = false,
)

@Serializable
data class ZensyOidcStartHttpReq(
    val codeChallenge: String,
    val codeChallengeMethod: String = "S256",
    val linkCurrentAccount: Boolean = false,
    val zensyDisplayNameHint: String = "Titular Zensy Bolivia",
    val acceptMandatoryLegalTerms: Boolean = true,
)

@Serializable
data class ShoppingPlanBasketHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val rawPrompt: String = "",
    val items: List<ShoppingBasketItemReq> = emptyList(),
    val maxBudgetMinor: Long? = null,
    val occasion: String? = null,
    val peopleCount: Int? = null,
    val allowLlm: Boolean = true,
    val activePerks: List<String> = emptyList(),
)

@Serializable
data class CleanAgentTurnHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val messageText: String = "",
    val audioBase64: String = "",
    val mimeType: String = "audio/webm",
    val imageDataUrl: String = "",
    val attachmentKind: String = "",
    val attachmentPayload: String = "",
    val activePerks: List<String> = emptyList(),
    val rawVoiceTranscript: String = "",
    val recentClientTurns: List<String> = emptyList(),
)

@Serializable
data class PatchBasketHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val patchCommandEs: String,
    val currentItems: List<ShoppingBasketItemReq> = emptyList(),
    val activePerks: List<String> = emptyList(),
    val maxBudgetMinor: Long? = null,
)

@Serializable
data class WhatsAppQrBridgeHttpReq(
    val expectedMerchantId: String = "icnorte",
    val rawQrPayload: String,
    val quotedMaxAmountMinor: Long? = null,
)

@Serializable
data class SplitVaquitaHttpReq(
    val titleEs: String = "Vaquita Churrasco",
    val totalAmountMinor: Long,
    val participantCount: Int = 10,
    val organizerAlias: String = "Organizador Zensy",
)

@Serializable
data class ChronicRefillEnrollHttpReq(
    val productQuery: String,
    val cadenceDays: Int = 28,
    val daysUntilDue: Int = 3,
)

@Serializable
data class ContributeSiatXmlHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val rawXml: String,
    val userOptInZeroPii: Boolean = true,
)

@Serializable
data class HipervaleDiffQrHttpReq(
    val voucherFaceBob: Int = 350,
    val basketTotalMinor: Long,
    val cashierQrPayload: String,
)

@Serializable
data class HipervaleWeeklySeriesHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val totalRemittanceBob: Int = 1400,
    val weeksCount: Int = 4,
    val beneficiaryName: String = "Mamá en Santa Cruz",
    val senderName: String = "Remitente Zensy",
    val mode: String = "B2C_FAMILY_DIASPORA",
)

@Serializable
data class ShoppingVoiceToBasketHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val audioBase64: String = "",
    val mimeType: String = "audio/webm",
    val fallbackTranscriptEs: String = "",
)

@Serializable
data class ShoppingPhotoToBasketHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val imageDataUrl: String = "",
    val hintEs: String = "",
)

@Serializable
data class ShoppingOccasionPlanHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val occasion: String = "churrasco",
    val peopleCount: Int = 10,
    val maxBudgetMinor: Long? = 65_000L,
)

@Serializable
data class SaveShoppingListHttpReq(
    val nameEs: String,
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val items: List<SavedShoppingListItemDto>,
)

@Serializable
data class HipervaleOptimizeHttpReq(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val voucherFaceBob: Int = 350,
    val lines: List<HipervaleBasketLineDto> = emptyList(),
)

@Serializable
data class HipervaleIssueHttpReq(
    val mode: String = "B2C_FAMILY_DIASPORA",
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val faceValueBob: Int = 350,
    val beneficiaryName: String = "Familia en Santa Cruz",
    val senderName: String = "Titular Zensy",
    val splitCount: Int = 1,
    val aisleChecklist: List<HipervaleBasketLineDto> = emptyList(),
)

@Serializable
data class ZensyOidcExchangeHttpReq(
    val state: String,
    val code: String,
    val codeVerifier: String,
    val deviceLabel: String = "Navegador Web Bolivia",
)

@Serializable data class OtpRequestHttpReq(val identifier: String)

@Serializable
data class OtpVerifyHttpReq(
    val identifier: String,
    val otpCode: String,
    val displayName: String = "",
    val referralCode: String = "",
    val deviceLabel: String = "Navegador Web Bolivia",
    val acceptMandatoryLegalTerms: Boolean = true,
)

@Serializable
data class PasskeyRegisterHttpReq(
    val credentialId: String,
    val publicKeySpkiBase64: String,
    val challengeId: String,
    val signatureDerBase64: String,
)

@Serializable
data class PasskeyVerifyHttpReq(
    val challengeId: String,
    val credentialId: String,
    val signatureDerBase64: String,
    val deviceLabel: String = "Llave Dispositivo P-256",
)

@Serializable data class LogoutHttpReq(val revokeAllOtherOnly: Boolean = false)

@Serializable
data class SelectPlanHttpReq(
    val planCode: SubscriptionPlanCode,
    val settlementReference: String = "",
    val acceptBillingTerms: Boolean = true,
)

@Serializable
data class PrepaidPackHttpReq(
    val settlementReference: String = "",
    val acceptBillingTerms: Boolean = true,
)

@Serializable
data class CreateBillingQrOrderHttpReq(
    val skuCode: BillingSkuCode,
    val acceptBillingTerms: Boolean = true,
)

@Serializable data class ConfirmSandboxBillingOrderHttpReq(val orderId: String)

@Serializable
data class ContributeDataHttpReq(
    val kind: DataContributionKind = DataContributionKind.A1_CONFIRMED_MODISM,
    val rawSampleEsBo: String,
)

@Serializable data class LegalConsentHttpReq(val docCode: String, val accepted: Boolean)

@Serializable data class DeleteAccountHttpReq(val confirmPhrase: String)

class BoliviaAiHttpBridgeServer(
    private val service: BoliviaAiWorkspaceService = BoliviaAiWorkspaceService(),
    private val port: Int = 8091,
    private val allowDemoSignatureHelper: Boolean = false,
    val sandboxSessionToken: String =
        System.getenv("BOLIVIA_SANDBOX_TOKEN")
            ?: ("zbo_tok_" + UUID.randomUUID().toString().replace("-", "")),
    private val sessionUser: UserId = UserId("persona_elena_scz"),
    private val bindHost: String =
        System.getenv("BOLIVIA_BIND_HOST")?.trim()?.takeIf { it.isNotEmpty() } ?: "127.0.0.1",
    private val extraAllowedHosts: Set<String> =
        System.getenv("BOLIVIA_ALLOWED_HOSTS")
            .orEmpty()
            .split(',')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet(),
    private val extraAllowedOrigins: Set<String> =
        System.getenv("BOLIVIA_ALLOWED_ORIGINS")
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet(),
    private val staticDistDir: java.nio.file.Path? =
        System.getenv("BOLIVIA_STATIC_DIST_DIR")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { java.nio.file.Paths.get(it) },
    private val allowCloudRunHostPattern: Boolean = !System.getenv("K_SERVICE").isNullOrBlank(),
    private val allowEphemeralDemoSessions: Boolean =
        System.getenv("BOLIVIA_EPHEMERAL_DEMO_SESSIONS")?.equals("true", ignoreCase = true) == true,
    private val zfold7EnrollmentCode: String =
        System.getenv("BOLIVIA_ZFOLD7_ENROLLMENT_CODE")?.trim().orEmpty(),
    private val requireCorpSso: Boolean =
        System.getenv("BOLIVIA_REQUIRE_CORP_SSO")?.equals("true", ignoreCase = true) == true,
    private val corpFirebaseProjectId: String =
        System.getenv("BOLIVIA_CORP_FIREBASE_PROJECT_ID")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "boc-presidencia-2611",
    private val corpFirebaseAuthDomain: String =
        System.getenv("BOLIVIA_CORP_FIREBASE_AUTH_DOMAIN")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "boc-presidencia-2611.firebaseapp.com",
    private val corpFirebaseAppId: String =
        System.getenv("BOLIVIA_CORP_FIREBASE_APP_ID")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "1:231434410910:web:7e7bc0b7aa2c875076948f",
    private val corpFirebaseApiKey: String =
        System.getenv("BOLIVIA_CORP_FIREBASE_API_KEY")?.trim().orEmpty(),
    private val corpAllowedDomain: String =
        System.getenv("BOLIVIA_CORP_ALLOWED_DOMAIN")?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            ?: "9corps.com",
    private val corpSsoHmacSecret: String =
        System.getenv("BOLIVIA_CORP_SSO_HMAC_SECRET")?.trim().orEmpty(),
    private val corpVerifierOverride: FirebaseGoogleCorpVerifier? = null,
) {
  private data class EphemeralWebSession(val userId: UserId, val expiresAtMs: Long)

  private val corpVerifier: FirebaseGoogleCorpVerifier?
  private val corpCookieCodec: CorpSsoCookieCodec?

  init {
    if (requireCorpSso) {
      check(corpFirebaseProjectId.isNotBlank()) { "CORP_SSO_MISSING_FIREBASE_PROJECT_ID" }
      check(corpAllowedDomain.isNotBlank()) { "CORP_SSO_MISSING_ALLOWED_DOMAIN" }
      check(corpSsoHmacSecret.length >= 32) { "CORP_SSO_MISSING_OR_WEAK_HMAC_SECRET" }
      check(corpFirebaseApiKey.isNotBlank() || corpVerifierOverride != null) {
        "CORP_SSO_MISSING_FIREBASE_WEB_API_KEY"
      }
      corpVerifier =
          corpVerifierOverride
              ?: FirebaseGoogleCorpVerifier(
                  firebaseProjectId = corpFirebaseProjectId,
                  allowedDomain = corpAllowedDomain,
              )
      corpCookieCodec =
          CorpSsoCookieCodec(
              hmacSecret = corpSsoHmacSecret,
              allowedDomain = corpAllowedDomain,
          )
    } else {
      corpVerifier = corpVerifierOverride
      corpCookieCodec =
          if (corpSsoHmacSecret.length >= 32) {
            CorpSsoCookieCodec(
                hmacSecret = corpSsoHmacSecret,
                allowedDomain = corpAllowedDomain,
            )
          } else {
            null
          }
    }
  }

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
  private var server: HttpServer? = null
  private var executor: java.util.concurrent.ExecutorService? = null
  private val secureRandom = java.security.SecureRandom()
  private val boardLockHmacKeyBytes: ByteArray =
      (corpSsoHmacSecret.takeIf { it.length >= 16 }
              ?: ("boardlock-" + UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString()))
          .toByteArray(StandardCharsets.UTF_8)
  private val webSessions = java.util.concurrent.ConcurrentHashMap<String, EphemeralWebSession>()
  private val enrollmentFailsByUser =
      java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Int>>()
  private val publicEndpointRateBuckets =
      java.util.concurrent.ConcurrentHashMap<String, ArrayDeque<Long>>()

  private fun clientRateKey(ex: HttpExchange, scope: String): String {
    val fwd =
        if (allowCloudRunHostPattern) {
          // On Cloud Run / GFE, the trusted client IP is appended at the right edge of
          // X-Forwarded-For
          ex.requestHeaders
              .getFirst("X-Forwarded-For")
              ?.split(',')
              ?.lastOrNull()
              ?.trim()
              ?.take(64)
              .orEmpty()
        } else {
          ""
        }
    val ip = fwd.ifEmpty { ex.remoteAddress?.address?.hostAddress.orEmpty().ifEmpty { "unknown" } }
    return "$scope:$ip"
  }

  private fun allowKeyedRateLimit(key: String, maxCalls: Int, windowMs: Long): Boolean {
    val now = System.currentTimeMillis()
    if (publicEndpointRateBuckets.size > 2_048) {
      publicEndpointRateBuckets.entries.removeIf { (_, q) ->
        synchronized(q) { q.isEmpty() || now - q.last() > windowMs }
      }
    }
    val q = publicEndpointRateBuckets.computeIfAbsent(key) { ArrayDeque() }
    synchronized(q) {
      while (q.isNotEmpty() && now - q.first() > windowMs) {
        q.removeFirst()
      }
      if (q.size >= maxCalls) return false
      q.addLast(now)
      return true
    }
  }

  private fun allowPublicRateLimit(
      ex: HttpExchange,
      scope: String,
      maxCalls: Int,
      windowMs: Long,
  ): Boolean = allowKeyedRateLimit(clientRateKey(ex, scope), maxCalls, windowMs)

  companion object {
    private const val MAX_REQUEST_BYTES = 32 * 1024
    private const val MAX_WEB_SESSIONS = 256
    private const val WEB_SESSION_TTL_MS = 3_600_000L
    private const val LOCAL_COOKIE_NAME = "zensy_bolivia_sid"
    private const val HOST_LOCKED_COOKIE_NAME = "__Host-zensy_bolivia_sid"
    private const val LOCAL_OP_COOKIE_NAME = "zensy_bolivia_op_sid"
    private const val HOST_LOCKED_OP_COOKIE_NAME = "__Host-zensy_bolivia_op_sid"
    private const val LOCAL_PREAUTH_COOKIE_NAME = "zensy_bolivia_preauth"
    private const val HOST_LOCKED_PREAUTH_COOKIE_NAME = "__Host-zensy_bolivia_preauth"
    private const val LOCAL_CORP_COOKIE_NAME = "zensy_bolivia_corp_sid"
    private const val HOST_LOCKED_CORP_COOKIE_NAME = "__Host-zensy_bolivia_corp_sid"
    private const val LOCAL_BOARD_LOCK_COOKIE_NAME = "zensy_bolivia_board_lock"
    private const val HOST_LOCKED_BOARD_LOCK_COOKIE_NAME = "__Host-zensy_bolivia_board_lock"
    private const val BOARD_LOCK_TTL_SEC = 28_800L
    private val CLOUD_RUN_HOST_REGEX =
        Regex("^zensy-bolivia-[a-z0-9-]+\\.(?:us-central1\\.run\\.app|a\\.run\\.app)$")
  }

  fun start(): Int {
    val srv = HttpServer.create(InetSocketAddress(bindHost, port), 0)
    val pool = java.util.concurrent.Executors.newFixedThreadPool(16)
    srv.executor = pool
    executor = pool
    if (staticDistDir != null) {
      srv.createContext("/") { ex -> handleStaticSpa(ex, staticDistDir) }
    }
    val handleHealth: (HttpExchange) -> Unit = { ex ->
      if (!isAllowedHost(ex)) {
        respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
      } else {
        val brain = service.shoppingAndHipervaleEngine.aiBrain
        val enginesJson =
            brain.activeFrontierEngines().joinToString(prefix = "[", postfix = "]") {
              "\"${it.replace("\"", "")}\""
            }
        respondJson(
            ex,
            200,
            """{"status":"ok","service":"bolivia-ai-service","openAiConfigured":${brain.hasOpenAi()},"claudeConfigured":${brain.hasClaude()},"geminiConfigured":${brain.hasGemini()},"elevenLabsConfigured":${service.voiceSynthesizer.hasElevenLabs()},"sharedRoomsEnabled":true,"zensyPhase1Ready":true,"zensyPhase2B2bReady":true,"copilotFrontierEngines":$enginesJson}""",
        )
      }
    }
    srv.createContext("/health") { ex -> handleHealth(ex) }
    srv.createContext("/api/bolivia/v1/health") { ex -> handleHealth(ex) }
    srv.createContext("/api/bolivia/v1/auth/corp-sso/status") { ex ->
      handleCorpSsoStatus(ex)
    }
    srv.createContext("/api/bolivia/v1/auth/corp-sso/session") { ex ->
      handleCorpSsoSessionCreate(ex)
    }
    srv.createContext("/api/bolivia/v1/auth/corp-sso/logout") { ex ->
      handleCorpSsoLogout(ex)
    }
    srv.createContext("/api/bolivia/v1/state") { ex ->
      handleGet(ex) { uid -> json.encodeToString(service.snapshot(uid)) }
    }
    srv.createContext("/api/bolivia/v1/fx/current") { ex ->
      handleGet(ex) { _ -> json.encodeToString(service.fxRateService.currentQuote()) }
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
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/request-stepup-otp") { ex ->
      handlePost(ex) { uid, body ->
        check(allowDemoSignatureHelper || allowEphemeralDemoSessions) {
          "SANDBOX_STEPUP_SIMULATOR_DISABLED"
        }
        val req = json.decodeFromString<StepUpOtpHttpReq>(body)
        val otp = service.issueSandboxStepUpOtp(uid, req.challengeId)
        json.encodeToString(StepUpOtpHttpResp(simulatedSandboxOtp = otp))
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
                uid, req.city, req.quantitiesBySku, req.buyerRazonSocial, req.buyerNit)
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
    srv.createContext("/api/bolivia/v1/clean-reshare") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<VaultActionReq>(body)
        json.encodeToString(service.prepareCleanReshareToken(uid, req.vaultItemId))
      }
    }
    srv.createContext("/api/bolivia/v1/siat-export-zip") { ex ->
      handleGet(ex) { uid -> json.encodeToString(service.exportF110ZipBundle(uid)) }
    }
    srv.createContext("/api/bolivia/v1/receipt-ocr") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ReceiptOcrHttpReq>(body)
        json.encodeToString(service.ingestSharedReceiptOcr(uid, req.rawOcrText, req.confidenceBps))
      }
    }
    srv.createContext("/api/bolivia/v1/voice-draft") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<VoiceDraftHttpReq>(body)
        json.encodeToString(service.parseVoiceExpenseDraft(uid, req.transcriptEsBo))
      }
    }
    srv.createContext("/api/bolivia/v1/diaspora-bill-pay") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<DiasporaBillHttpReq>(body)
        json.encodeToString(
            service.payDiasporaFamilyBill(
                uid,
                req.beneficiaryAliasBo,
                req.ecosystem,
                req.billerCode,
                req.customerReference,
                req.billAmountBobMinor,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/mobile-topup") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<MobileTopUpHttpReq>(body)
        json.encodeToString(
            service.executeMobileTopUp(
                uid, req.operatorCode, req.boliviaPhone8Digits, req.packageBobMinor))
      }
    }
    srv.createContext("/api/bolivia/v1/chavez-cart-qr") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<FarmacorpCartHttpReq>(body)
        val (handoff, vaultItem) =
            service.buildAndVerifyChavezPaymentLinkQr(
                uid, req.city, req.quantitiesBySku, req.buyerRazonSocial, req.buyerNit)
        json.encodeToString(FarmacorpCartHttpResp(handoff, vaultItem))
      }
    }
    srv.createContext("/api/bolivia/v1/cart-order-policy") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<CartOrderPolicyHttpReq>(body)
        val updated = service.updateCartMinSubtotalMinor(uid, req.minSubtotalMinor)
        json.encodeToString(CartOrderPolicyHttpResp(minSubtotalMinor = updated))
      }
    }
    srv.createContext("/api/bolivia/v1/catalog/personal-care-compare") { ex ->
      if (!isAllowedHost(ex)) {
        respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
        return@createContext
      }
      if (ex.requestMethod != "GET") {
        respondJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
        return@createContext
      }
      if (requireCorpSso &&
          !hasOperatorBearer(ex) &&
          extractVerifiedCorpSession(ex, isStateChangingPost = false) == null) {
        respondJson(
            ex,
            401,
            """{"error":"CORP_SSO_REQUIRED","domain":${json.encodeToString(corpAllowedDomain)}}""")
        return@createContext
      }
      if (!allowPublicRateLimit(ex, "catalog_cmp", maxCalls = 20, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      try {
        val params =
            ex.requestURI.rawQuery
                .orEmpty()
                .split('&')
                .mapNotNull { kv ->
                  val idx = kv.indexOf('=')
                  if (idx <= 0) null
                  else
                      java.net.URLDecoder.decode(kv.substring(0, idx), StandardCharsets.UTF_8) to
                          java.net.URLDecoder.decode(kv.substring(idx + 1), StandardCharsets.UTF_8)
                }
                .toMap()
        val rawCity = params["city"]?.trim()?.uppercase().orEmpty()
        val city =
            runCatching { BoliviaCityCode.valueOf(rawCity) }.getOrDefault(BoliviaCityCode.SCZ)
        val q = params["q"].orEmpty()
        respondJson(
            ex, 200, json.encodeToString(service.comparePersonalCareAcrossPharmacies(city, q)))
      } catch (e: Exception) {
        respondJson(ex, 400, """{"error":${json.encodeToString(sanitizeErrorCode(e))}}""")
      }
    }
    srv.createContext("/api/bolivia/v1/catalog/electro-compare") { ex ->
      if (!allowPublicRateLimit(ex, "electro_cmp", maxCalls = 20, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePublicGet(ex) {
        val params = parseQueryParams(ex)
        val city =
            runCatching { BoliviaCityCode.valueOf(params["city"]?.trim()?.uppercase().orEmpty()) }
                .getOrDefault(BoliviaCityCode.SCZ)
        val q = params["q"].orEmpty()
        json.encodeToString(service.compareElectroLiveAndTea(city, q))
      }
    }
    srv.createContext("/api/bolivia/v1/catalog/supermarket-compare") { ex ->
      if (!allowPublicRateLimit(ex, "super_cmp", maxCalls = 20, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePublicGet(ex) {
        val params = parseQueryParams(ex)
        val city =
            runCatching { BoliviaCityCode.valueOf(params["city"]?.trim()?.uppercase().orEmpty()) }
                .getOrDefault(BoliviaCityCode.SCZ)
        val q = params["q"].orEmpty()
        json.encodeToString(service.compareSupermarketBasket(city, q))
      }
    }
    srv.createContext("/api/bolivia/v1/receipt-ocr-image") { ex ->
      if (!allowPublicRateLimit(ex, "ocr_img", maxCalls = 10, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 5_500_000) { uid, body ->
        if (!allowKeyedRateLimit("ocr_user:${uid.value}", maxCalls = 8, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<ReceiptOcrImageHttpReq>(body)
        json.encodeToString(service.ingestMultimodalReceiptImage(uid, req.imageDataUrl, req.hintEs))
      }
    }
    srv.createContext("/api/bolivia/v1/voice-transcribe-draft") { ex ->
      if (!allowPublicRateLimit(ex, "voice_tr", maxCalls = 10, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 4_500_000) { uid, body ->
        if (!allowKeyedRateLimit("voice_user:${uid.value}", maxCalls = 8, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<VoiceTranscribeDraftHttpReq>(body)
        json.encodeToString(
            service.transcribeAndDraftVoiceAudio(uid, req.audioBase64, req.mimeType))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/plan-basket") { ex ->
      if (!allowPublicRateLimit(ex, "shop_plan", maxCalls = 24, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ShoppingPlanBasketHttpReq>(body)
        json.encodeToString(
            service.planAgenticShoppingBasket(
                userId = uid,
                city = req.city,
                rawPrompt = req.rawPrompt,
                items = req.items,
                maxBudgetMinor = req.maxBudgetMinor,
                occasion = req.occasion,
                peopleCount = req.peopleCount,
                allowLlm = req.allowLlm,
                activePerks = req.activePerks,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/agent/turn") { ex ->
      if (!allowPublicRateLimit(ex, "agent_turn", maxCalls = 30, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 5_500_000) { uid, body ->
        if (!allowKeyedRateLimit("agent_turn_user:${uid.value}", maxCalls = 24, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<CleanAgentTurnHttpReq>(body)
        val host = ex.requestHeaders.getFirst("Host")?.trim().orEmpty()
        val baseUrl = if (isHttpsRequest(ex) && host.isNotEmpty()) "https://$host" else ""
        json.encodeToString(
            service.handleCleanAgentTurn(
                userId = uid,
                city = req.city,
                messageText = req.messageText,
                audioBase64 = req.audioBase64,
                mimeType = req.mimeType,
                imageDataUrl = req.imageDataUrl,
                attachmentKind = req.attachmentKind,
                attachmentPayload = req.attachmentPayload,
                activePerks = req.activePerks,
                publicBaseUrl = baseUrl,
                rawVoiceTranscript = req.rawVoiceTranscript,
                recentClientTurns = req.recentClientTurns,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/agent/tts") { ex ->
      if (!allowPublicRateLimit(ex, "agent_tts", maxCalls = 30, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 16_384) { uid, body ->
        if (!allowKeyedRateLimit("agent_tts_user:${uid.value}", maxCalls = 24, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<VoiceTtsSynthesisReqDto>(body)
        json.encodeToString(service.voiceSynthesizer.synthesizeSpeech(req.textEs, req.voicePreset))
      }
    }
    srv.createContext("/api/bolivia/v1/agent/convai-session") { ex ->
      if (!allowPublicRateLimit(ex, "agent_convai", maxCalls = 20, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 8_192) { uid, body ->
        if (!allowKeyedRateLimit("agent_convai_user:${uid.value}", maxCalls = 12, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req =
            if (body.isBlank()) ConvAiSessionReqDto()
            else json.decodeFromString<ConvAiSessionReqDto>(body)
        json.encodeToString(service.voiceSynthesizer.createConvAiSignedSession(req))
      }
    }
    srv.createContext("/api/bolivia/v1/shared-rooms/create") { ex ->
      if (!allowPublicRateLimit(ex, "shared_room_create", maxCalls = 20, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 16_384) { uid, body ->
        val req = json.decodeFromString<CreateSharedRoomReqDto>(body)
        val actor = resolveRoomParticipant(ex, uid, req.fallbackDisplayName, req.fallbackEmail)
        json.encodeToString(service.sharedRoomManager.createRoom(actor, req.titleEs, req.city))
      }
    }
    srv.createContext("/api/bolivia/v1/shared-rooms/join") { ex ->
      if (!allowPublicRateLimit(ex, "shared_room_join", maxCalls = 40, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 16_384) { uid, body ->
        val req = json.decodeFromString<JoinSharedRoomReqDto>(body)
        val actor = resolveRoomParticipant(ex, uid, req.fallbackDisplayName, req.fallbackEmail)
        json.encodeToString(service.sharedRoomManager.joinRoom(req.roomId, actor))
      }
    }
    srv.createContext("/api/bolivia/v1/shared-rooms/state") { ex ->
      if (!allowPublicRateLimit(ex, "shared_room_state", maxCalls = 180, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handleGet(ex) { uid ->
        val params = parseQueryParams(ex)
        val roomId = params["roomId"].orEmpty()
        val sinceSeq = params["sinceSeq"]?.toLongOrNull() ?: 0L
        val actor =
            resolveRoomParticipant(
                ex, uid, params["displayName"].orEmpty(), params["email"].orEmpty())
        json.encodeToString(service.sharedRoomManager.getRoomState(roomId, actor, sinceSeq))
      }
    }
    srv.createContext("/api/bolivia/v1/shared-rooms/turn") { ex ->
      if (!allowPublicRateLimit(ex, "shared_room_turn", maxCalls = 40, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 6_000_000) { uid, body ->
        val req = json.decodeFromString<SharedRoomTurnReqDto>(body)
        val actor = resolveRoomParticipant(ex, uid, req.fallbackDisplayName, req.fallbackEmail)
        val host = ex.requestHeaders.getFirst("Host")?.trim().orEmpty()
        val baseUrl = if (isHttpsRequest(ex) && host.isNotEmpty()) "https://$host" else ""
        val snap =
            service.sharedRoomManager.postSharedTurn(req.roomId, actor, req) {
                sharedRoomUid,
                roomCity,
                mergedPerks ->
              service.handleCleanAgentTurn(
                  userId = sharedRoomUid,
                  city = roomCity,
                  messageText = req.messageText,
                  audioBase64 = req.audioBase64,
                  mimeType = req.mimeType,
                  imageDataUrl = req.imageDataUrl,
                  attachmentKind = req.attachmentKind,
                  attachmentPayload = req.attachmentPayload,
                  activePerks = mergedPerks,
                  publicBaseUrl = baseUrl,
                  rawVoiceTranscript = req.rawVoiceTranscript,
                  recentClientTurns = req.recentClientTurns,
              )
            }
        json.encodeToString(snap)
      }
    }
    srv.createContext("/api/bolivia/v1/shared-rooms/vote") { ex ->
      if (!allowPublicRateLimit(ex, "shared_room_vote", maxCalls = 60, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 16_384) { uid, body ->
        val req = json.decodeFromString<SharedRoomVoteReqDto>(body)
        val actor = resolveRoomParticipant(ex, uid, req.fallbackDisplayName, req.fallbackEmail)
        json.encodeToString(
            service.sharedRoomManager.toggleVote(req.roomId, actor, req.targetKey, req.labelEs))
      }
    }
    srv.createContext("/api/bolivia/v1/shared-rooms/split") { ex ->
      if (!allowPublicRateLimit(ex, "shared_room_split", maxCalls = 40, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 16_384) { uid, body ->
        val req = json.decodeFromString<SharedRoomSplitReqDto>(body)
        val actor = resolveRoomParticipant(ex, uid, req.fallbackDisplayName, req.fallbackEmail)
        json.encodeToString(
            service.sharedRoomManager.createOrConfirmLiveSplit(
                roomIdRaw = req.roomId,
                caller = actor,
                confirmMyShareOnly = req.confirmMyShareOnly,
                extraGuestsCount = req.extraGuestsCount,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/patch-basket") { ex ->
      if (!allowPublicRateLimit(ex, "patch_basket_ip", maxCalls = 30, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        if (!allowKeyedRateLimit("patch_basket:${uid.value}", maxCalls = 24, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<PatchBasketHttpReq>(body)
        json.encodeToString(
            service.patchActiveShoppingBasket(
                uid, req.city, req.patchCommandEs, req.currentItems, req.activePerks, req.maxBudgetMinor))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/whatsapp-qr-bridge") { ex ->
      if (!allowPublicRateLimit(ex, "wa_qr_ip", maxCalls = 25, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        if (!allowKeyedRateLimit("wa_qr:${uid.value}", maxCalls = 20, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<WhatsAppQrBridgeHttpReq>(body)
        json.encodeToString(
            service.verifyWhatsAppMerchantQr(
                uid, req.expectedMerchantId, req.rawQrPayload, req.quotedMaxAmountMinor))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/split-vaquita") { ex ->
      if (!allowPublicRateLimit(ex, "vaquita_ip", maxCalls = 25, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        if (!allowKeyedRateLimit("vaquita:${uid.value}", maxCalls = 20, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<SplitVaquitaHttpReq>(body)
        json.encodeToString(
            service.createShoppingVaquitaSplit(
                uid, req.titleEs, req.totalAmountMinor, req.participantCount, req.organizerAlias))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/household-inflation") { ex ->
      if (!allowPublicRateLimit(ex, "inflation_ip", maxCalls = 20, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handleGet(ex) { uid ->
        if (!allowKeyedRateLimit("inflation:${uid.value}", maxCalls = 15, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val params = parseQueryParams(ex)
        val city =
            runCatching { BoliviaCityCode.valueOf(params["city"]?.trim()?.uppercase().orEmpty()) }
                .getOrDefault(BoliviaCityCode.SCZ)
        json.encodeToString(service.getHouseholdInflationReport(uid, city))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/chronic-refill-radar") { ex ->
      if (!allowPublicRateLimit(ex, "refill_ip", maxCalls = 20, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      if (ex.requestMethod == "GET") {
        handleGet(ex) { uid ->
          if (!allowKeyedRateLimit("refill_get:${uid.value}", maxCalls = 15, windowMs = 60_000L)) {
            throw SecurityException("RATE_LIMIT_EXCEEDED")
          }
          val params = parseQueryParams(ex)
          val city =
              runCatching { BoliviaCityCode.valueOf(params["city"]?.trim()?.uppercase().orEmpty()) }
                  .getOrDefault(BoliviaCityCode.SCZ)
          json.encodeToString(service.getChronicPharmacyRefillRadar(uid, city))
        }
      } else {
        handlePost(ex) { uid, body ->
          if (!allowKeyedRateLimit("refill_post:${uid.value}", maxCalls = 12, windowMs = 60_000L)) {
            throw SecurityException("RATE_LIMIT_EXCEEDED")
          }
          val req = json.decodeFromString<ChronicRefillEnrollHttpReq>(body)
          json.encodeToString(
              service.enrollChronicPharmacyRefill(
                  uid, req.productQuery, req.cadenceDays, req.daysUntilDue))
        }
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/contribute-siat-xml-prices") { ex ->
      if (!allowPublicRateLimit(ex, "siat_fly_ip", maxCalls = 15, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 200_000) { uid, body ->
        if (!allowKeyedRateLimit("siat_fly:${uid.value}", maxCalls = 10, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<ContributeSiatXmlHttpReq>(body)
        json.encodeToString(
            service.contributeSiatXmlPricesFlywheel(uid, req.city, req.rawXml, req.userOptInZeroPii))
      }
    }
    srv.createContext("/api/bolivia/v1/hipervale/verify-difference-qr") { ex ->
      if (!allowPublicRateLimit(ex, "hv_diff_ip", maxCalls = 25, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        if (!allowKeyedRateLimit("hv_diff:${uid.value}", maxCalls = 20, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<HipervaleDiffQrHttpReq>(body)
        json.encodeToString(
            service.verifyHipervaleCashierDifferenceQr(
                uid, req.voucherFaceBob, req.basketTotalMinor, req.cashierQrPayload))
      }
    }
    srv.createContext("/api/bolivia/v1/hipervale/schedule-weekly-series") { ex ->
      if (!allowPublicRateLimit(ex, "hv_series_ip", maxCalls = 10, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        if (!allowKeyedRateLimit("hv_series:${uid.value}", maxCalls = 5, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<HipervaleWeeklySeriesHttpReq>(body)
        val host = ex.requestHeaders.getFirst("Host")?.trim().orEmpty()
        val baseUrl = if (isHttpsRequest(ex) && host.isNotEmpty()) "https://$host" else ""
        json.encodeToString(
            service.scheduleWeeklyHipervaleSeries(
                uid, req.city, req.totalRemittanceBob, req.weeksCount, req.beneficiaryName, req.senderName, req.mode, baseUrl))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/voice-to-basket") { ex ->
      if (!allowPublicRateLimit(ex, "shop_voice", maxCalls = 10, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 4_500_000) { uid, body ->
        if (!allowKeyedRateLimit("shop_voice_user:${uid.value}", maxCalls = 8, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<ShoppingVoiceToBasketHttpReq>(body)
        json.encodeToString(
            service.voiceToShoppingBasket(
                userId = uid,
                city = req.city,
                audioBase64 = req.audioBase64,
                mimeType = req.mimeType,
                fallbackTranscriptEs = req.fallbackTranscriptEs,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/photo-to-basket") { ex ->
      if (!allowPublicRateLimit(ex, "shop_photo", maxCalls = 10, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex, maxBytes = 5_500_000) { uid, body ->
        if (!allowKeyedRateLimit("shop_photo_user:${uid.value}", maxCalls = 8, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<ShoppingPhotoToBasketHttpReq>(body)
        json.encodeToString(
            service.photoToShoppingBasket(
                userId = uid,
                city = req.city,
                imageDataUrl = req.imageDataUrl,
                hintEs = req.hintEs,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/occasion-plan") { ex ->
      if (!allowPublicRateLimit(ex, "shop_occ", maxCalls = 24, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ShoppingOccasionPlanHttpReq>(body)
        json.encodeToString(
            service.planOccasionShoppingBasket(
                userId = uid,
                city = req.city,
                occasion = req.occasion,
                peopleCount = req.peopleCount,
                maxBudgetMinor = req.maxBudgetMinor,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/shopping/saved-lists") { ex ->
      if (ex.requestMethod == "GET") {
        handleGet(ex) { uid -> json.encodeToString(service.listSavedShoppingBaskets(uid)) }
      } else {
        handlePost(ex) { uid, body ->
          val req = json.decodeFromString<SaveShoppingListHttpReq>(body)
          json.encodeToString(
              service.saveRecurringShoppingBasket(uid, req.nameEs, req.city, req.items))
        }
      }
    }
    srv.createContext("/api/bolivia/v1/hipervale/optimize-basket") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<HipervaleOptimizeHttpReq>(body)
        json.encodeToString(
            service.optimizeHipervaleBasket(uid, req.city, req.voucherFaceBob, req.lines))
      }
    }
    srv.createContext("/api/bolivia/v1/hipervale/issue-from-basket") { ex ->
      if (!allowPublicRateLimit(ex, "hv_issue_ip", maxCalls = 10, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        if (!allowKeyedRateLimit("hv_issue:${uid.value}", maxCalls = 5, windowMs = 60_000L)) {
          throw SecurityException("RATE_LIMIT_EXCEEDED")
        }
        val req = json.decodeFromString<HipervaleIssueHttpReq>(body)
        val host = ex.requestHeaders.getFirst("Host")?.trim().orEmpty()
        val baseUrl =
            if (isHttpsRequest(ex) && host.isNotEmpty()) "https://$host" else ""
        json.encodeToString(
            service.issueHipervaleFromBasket(
                userId = uid,
                mode = req.mode,
                city = req.city,
                faceValueBob = req.faceValueBob,
                beneficiaryName = req.beneficiaryName,
                senderName = req.senderName,
                splitCount = req.splitCount,
                aisleChecklist = req.aisleChecklist,
                publicBaseUrl = baseUrl,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/hipervale/view") { ex ->
      if (!allowPublicRateLimit(ex, "hv_view", maxCalls = 30, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePublicGet(ex) {
        val params = parseQueryParams(ex)
        val token = params["token"].orEmpty()
        json.encodeToString(service.viewSignedHipervalePublic(token))
      }
    }
    // =========================================================================
    // Phase 1 & Phase 2 Production Integration Endpoints
    // (SSO Zensy + Forge Wallet + P-256 Assistant Checkout + B2B Outbox/Feeds + SIAT Online + WhatsApp Jobs)
    // =========================================================================
    srv.createContext("/api/bolivia/v1/zensy/wallet") { ex ->
      handleGet(ex) { uid -> json.encodeToString(service.phase1And2Engine.getWalletStatus(uid)) }
    }
    srv.createContext("/api/bolivia/v1/zensy/connect") { ex ->
      handlePost(ex) { uid, body ->
        val req =
            if (body.isBlank()) ZensyConnectAccountReqDto()
            else json.decodeFromString<ZensyConnectAccountReqDto>(body)
        json.encodeToString(service.phase1And2Engine.connectZensyAccount(uid, req))
      }
    }
    srv.createContext("/api/bolivia/v1/zensy/wallet/topup-demo") { ex ->
      handlePost(ex) { uid, body ->
        val req =
            if (body.isBlank()) ZensyTopUpDemoReqDto()
            else json.decodeFromString<ZensyTopUpDemoReqDto>(body)
        json.encodeToString(service.phase1And2Engine.topUpDemoWallet(uid, req))
      }
    }
    srv.createContext("/api/bolivia/v1/zensy/checkout/prepare") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<AssistantCheckoutPrepareReqDto>(body)
        json.encodeToString(service.phase1And2Engine.prepareCheckout(uid, req))
      }
    }
    srv.createContext("/api/bolivia/v1/zensy/checkout/authorize-and-pay") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<AssistantCheckoutAuthorizeReqDto>(body)
        json.encodeToString(
            service.phase1And2Engine.authorizeAndPayCheckout(uid, req, service.qrRail))
      }
    }
    srv.createContext("/api/bolivia/v1/b2b/status") { ex ->
      handleGet(ex) { json.encodeToString(service.phase1And2Engine.statusOverview()) }
    }
    srv.createContext("/api/bolivia/v1/b2b/catalog-feed/upsert") { ex ->
      handlePost(ex) { _, body ->
        val sig = ex.requestHeaders.getFirst("X-Zensy-B2B-Signature")
        if (!service.phase1And2Engine.verifyB2bSignatureIfConfigured(body, sig)) {
          throw SecurityException("INVALID_B2B_HMAC_SIGNATURE")
        }
        val req = json.decodeFromString<B2bCatalogFeedUpsertReqDto>(body)
        json.encodeToString(service.phase1And2Engine.upsertPartnerCatalogFeed(req))
      }
    }
    srv.createContext("/api/bolivia/v1/b2b/outbox/flush") { ex ->
      handlePost(ex) { _, _ ->
        json.encodeToString(service.phase1And2Engine.flushB2bOutbox(limit = 20))
      }
    }
    srv.createContext("/api/bolivia/v1/b2b/egxservicios/webhook") { ex ->
      handlePost(ex) { _, body ->
        val sig = ex.requestHeaders.getFirst("X-Zensy-B2B-Signature")
        if (!service.phase1And2Engine.verifyB2bSignatureIfConfigured(body, sig)) {
          throw SecurityException("INVALID_B2B_HMAC_SIGNATURE")
        }
        val req = json.decodeFromString<EgxServiciosWebhookReqDto>(body)
        json.encodeToString(service.phase1And2Engine.handleEgxServiciosWebhook(req))
      }
    }
    srv.createContext("/api/bolivia/v1/siat/verify-online") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<SiatOnlineVerifyReqDto>(body)
        json.encodeToString(service.phase1And2Engine.verifySiatInvoiceOnline(uid, req))
      }
    }
    srv.createContext("/api/bolivia/v1/notifications/scheduled") { ex ->
      handleGet(ex) { uid ->
        json.encodeToString(service.phase1And2Engine.listScheduledNotifications(uid))
      }
    }
    srv.createContext("/api/bolivia/v1/jobs/dispatch-due-notifications") { ex ->
      handlePost(ex) { uid, _ ->
        json.encodeToString(service.phase1And2Engine.dispatchDueNotifications(uid))
      }
    }
    srv.createContext("/api/bolivia/v1/siat-confirm-qr-amount") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<SiatConfirmQrAmountHttpReq>(body)
        json.encodeToString(
            service.confirmPendingSiatQrAmount(uid, req.invoiceId, req.declaredTotalMinor))
      }
    }
    srv.createContext("/api/bolivia/v1/cart-expiry-action") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<CartExpiryActionHttpReq>(body)
        json.encodeToString(service.regenerateOrCancelCartQr(uid, req.vaultItemId, req.action))
      }
    }
    srv.createContext("/api/bolivia/v1/cidre-70s-saga") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<VaultActionReq>(body)
        json.encodeToString(service.runDurable70sCidreSaga(uid, req.vaultItemId))
      }
    }
    srv.createContext("/api/bolivia/v1/regulatory-gate") { ex ->
      if (ex.requestMethod == "GET") {
        handleGet(ex) { json.encodeToString(service.currentRegulatoryGateStatus()) }
      } else {
        handlePost(ex) { _, _ -> json.encodeToString(service.currentRegulatoryGateStatus()) }
      }
    }
    srv.createContext("/api/bolivia/v1/omnibar-parse") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<OmnibarParseHttpReq>(body)
        json.encodeToString(service.parseOmnibarMultimodalDrafts(uid, req.rawInputEsBo))
      }
    }
    srv.createContext("/api/bolivia/v1/confirm-a1-draft") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ConfirmA1DraftHttpReq>(body)
        json.encodeToString(
            service.confirmEditableA1Draft(
                uid, req.rawPrompt, req.kind, req.titleEs, req.amountMinor, req.nitOrRef))
      }
    }
    srv.createContext("/api/bolivia/v1/microproxy/register-device") { ex ->
      val authHdr = ex.requestHeaders.getFirst("Authorization")?.trim().orEmpty()
      val enrollHdr = ex.requestHeaders.getFirst("X-ZFold7-Enrollment-Code")?.trim().orEmpty()
      val hasBearer = authHdr.startsWith("Bearer ")
      if (!hasBearer && enrollHdr.isEmpty()) {
        respondJson(ex, 403, """{"error":"OPERATOR_BEARER_REQUIRED_FOR_MICROPROXY_ENROLLMENT"}""")
        return@createContext
      }
      handlePost(ex) { uid, body ->
        if (!hasBearer) {
          val nowHour = System.currentTimeMillis() / 3_600_000L
          val currentFails =
              enrollmentFailsByUser.compute(uid.value) { _, prev ->
                if (prev == null || prev.first != nowHour) nowHour to 0 else prev
              }!!
          if (currentFails.second >= 8) {
            throw SecurityException("MICROPROXY_ENROLLMENT_LOCKED_TRY_NEXT_HOUR")
          }
          val codeOk =
              zfold7EnrollmentCode.length >= 8 &&
                  MessageDigest.isEqual(
                      enrollHdr.toByteArray(StandardCharsets.UTF_8),
                      zfold7EnrollmentCode.toByteArray(StandardCharsets.UTF_8),
                  )
          if (!codeOk) {
            enrollmentFailsByUser.compute(uid.value) { _, prev ->
              val base = if (prev == null || prev.first != nowHour) 0 else prev.second
              nowHour to (base + 1)
            }
            throw SecurityException("OPERATOR_BEARER_REQUIRED_FOR_MICROPROXY_ENROLLMENT")
          }
        }
        val req = json.decodeFromString<MicroProxyEnrollDeviceHttpReq>(body)
        if (!hasBearer) {
          val nowSec = System.currentTimeMillis() / 1_000L
          require(kotlin.math.abs(nowSec - req.popTimestampEpochSec) <= 60L) {
            "ENROLLMENT_POP_TIMESTAMP_EXPIRED"
          }
          val popCanonical = "ENROLL|${uid.value}|${req.keyId}|${req.popTimestampEpochSec}"
          require(
              verifyEcdsaP256Spki(
                  req.publicKeySpkiBase64, popCanonical, req.popSignatureDerBase64)) {
                "INVALID_STRONGBOX_PROOF_OF_POSSESSION"
              }
        }
        service.registerMicroProxyDeviceKey(
            uid, req.keyId, req.publicKeySpkiBase64, allowVerifiedOwnerRebind = true)
        json.encodeToString(
            MicroProxyRegisterDeviceResp(registered = true, deviceKeyId = req.keyId))
      }
    }
    srv.createContext("/api/bolivia/v1/microproxy/read-qr-only") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<MicroProxyReadQrHttpReq>(body)
        json.encodeToString(
            service.resolveQrViaReadOnlyMicroProxy(
                uid,
                req.deviceKeyId,
                req.rawQrPayload,
                req.timestampEpochSec,
                req.nonce,
                req.deviceSignatureDerBase64,
                req.saveToVault,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/flywheel-status") { ex ->
      handleGet(ex) { uid -> json.encodeToString(service.getFlywheelStatus(uid)) }
    }
    srv.createContext("/api/bolivia/v1/legal/catalog") { ex ->
      handlePublicGet(ex) { json.encodeToString(service.operationalEngine.canonicalLegalCatalog) }
    }
    srv.createContext("/api/bolivia/v1/auth/me") { ex ->
      handlePublicGet(ex) {
        val opCookie = extractOperationalCookie(ex)
        val uid = authenticateSessionUser(ex, isStateChangingPost = false)
        if (uid != null) {
          json.encodeToString(
              service.operationalEngine.getAuthMeOverview(uid, opCookie.takeIf { it.isNotEmpty() }))
        } else {
          json.encodeToString(
              OperationalAuthMeResponseDto(
                  authenticated = false,
                  sandboxOtpEnabled = service.operationalEngine.allowSandboxOtpPreview,
                  emailOtpEnabled = service.operationalEngine.isEmailOtpReady(),
                  smsOtpEnabled = service.operationalEngine.isSmsOtpReady(),
                  sandboxBillingEnabled = service.operationalEngine.allowSandboxBillingSimulator,
                  legalDocuments = service.operationalEngine.canonicalLegalCatalog,
              ))
        }
      }
    }
    srv.createContext("/api/bolivia/v1/auth/zensy/start") { ex ->
      handlePublicPost(ex) { body ->
        val req = json.decodeFromString<ZensyOidcStartHttpReq>(body)
        val preAuthTok = getOrIssueBrowserPreAuthCookie(ex)
        val currentUid =
            if (req.linkCurrentAccount) {
              authenticateSessionUser(ex, isStateChangingPost = true)?.takeIf {
                it.value.startsWith("usr_")
              }
            } else null
        json.encodeToString(
            service.operationalEngine.startZensyOidcPkce(
                codeChallenge = req.codeChallenge,
                browserPreAuthToken = preAuthTok,
                codeChallengeMethod = req.codeChallengeMethod,
                linkToAuthenticatedUserId = currentUid,
                displayNamePreference = req.zensyDisplayNameHint,
                acceptMandatoryLegalTerms = req.acceptMandatoryLegalTerms,
            ))
      }
    }
    srv.createContext("/api/bolivia/v1/auth/zensy/exchange") { ex ->
      handlePublicPost(ex) { body ->
        val req = json.decodeFromString<ZensyOidcExchangeHttpReq>(body)
        val preAuthTok = extractBrowserPreAuthCookie(ex)
        val activeLinkUid =
            authenticateSessionUser(ex, isStateChangingPost = true)?.takeIf {
              it.value.startsWith("usr_")
            }
        val issued =
            service.operationalEngine.exchangeZensyOidcPkce(
                state = req.state,
                code = req.code,
                codeVerifier = req.codeVerifier,
                browserPreAuthToken = preAuthTok,
                verifiedActiveLinkUserId = activeLinkUid,
                deviceLabel = req.deviceLabel,
            )
        setOperationalSessionCookie(ex, issued.rawSessionToken)
        clearBrowserPreAuthCookie(ex)
        json.encodeToString(
            service.operationalEngine.getAuthMeOverview(issued.userId, issued.rawSessionToken))
      }
    }
    srv.createContext("/api/bolivia/v1/auth/otp/request") { ex ->
      if (!allowPublicRateLimit(ex, "otp_req", maxCalls = 10, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePublicPost(ex) { body ->
        val req = json.decodeFromString<OtpRequestHttpReq>(body)
        json.encodeToString(service.operationalEngine.requestDirectOtp(req.identifier))
      }
    }
    srv.createContext("/api/bolivia/v1/auth/otp/verify") { ex ->
      if (!allowPublicRateLimit(ex, "otp_verify", maxCalls = 20, windowMs = 300_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      handlePublicPost(ex) { body ->
        val req = json.decodeFromString<OtpVerifyHttpReq>(body)
        val issued =
            service.operationalEngine.verifyDirectOtpAndSignIn(
                rawIdentifier = req.identifier,
                otpCode = req.otpCode,
                displayNameRaw = req.displayName,
                referralCodeUsed = req.referralCode,
                deviceLabel = req.deviceLabel,
                acceptMandatoryLegalTerms = req.acceptMandatoryLegalTerms,
            )
        setOperationalSessionCookie(ex, issued.rawSessionToken)
        json.encodeToString(
            service.operationalEngine.getAuthMeOverview(issued.userId, issued.rawSessionToken))
      }
    }
    srv.createContext("/api/bolivia/v1/auth/passkey/register") { ex ->
      handlePost(ex) { uid, body ->
        require(uid.value.startsWith("usr_")) { "PASSKEY_REQUIRES_OPERATIONAL_ACCOUNT" }
        val req = json.decodeFromString<PasskeyRegisterHttpReq>(body)
        service.operationalEngine.registerPasskeyForUser(
            uid,
            req.credentialId,
            req.publicKeySpkiBase64,
            req.challengeId,
            req.signatureDerBase64,
        )
        json.encodeToString(
            service.operationalEngine.getAuthMeOverview(
                uid, extractOperationalCookie(ex).takeIf { it.isNotEmpty() }))
      }
    }
    srv.createContext("/api/bolivia/v1/auth/passkey/challenge") { ex ->
      handlePublicPost(ex) { _ ->
        val host =
            ex.requestHeaders
                .getFirst("Host")
                ?.substringBefore(':')
                ?.trim()
                ?.lowercase()
                .orEmpty()
                .ifEmpty { "localhost" }
        val optUid =
            authenticateSessionUser(ex, isStateChangingPost = false)?.takeIf {
              it.value.startsWith("usr_")
            }
        json.encodeToString(service.operationalEngine.issuePasskeyChallenge(host, optUid))
      }
    }
    srv.createContext("/api/bolivia/v1/auth/passkey/verify") { ex ->
      handlePublicPost(ex) { body ->
        val req = json.decodeFromString<PasskeyVerifyHttpReq>(body)
        val issued =
            service.operationalEngine.verifyPasskeyAndSignIn(
                challengeId = req.challengeId,
                credentialId = req.credentialId,
                signatureDerBase64 = req.signatureDerBase64,
                deviceLabel = req.deviceLabel,
            )
        setOperationalSessionCookie(ex, issued.rawSessionToken)
        json.encodeToString(
            service.operationalEngine.getAuthMeOverview(issued.userId, issued.rawSessionToken))
      }
    }
    srv.createContext("/api/bolivia/v1/auth/logout") { ex ->
      handlePost(ex) { uid, body ->
        val req =
            if (body.isBlank()) LogoutHttpReq() else json.decodeFromString<LogoutHttpReq>(body)
        val opCookie = extractOperationalCookie(ex).takeIf { it.isNotEmpty() }
        service.operationalEngine.revokeSessions(uid, opCookie, req.revokeAllOtherOnly)
        if (!req.revokeAllOtherOnly) {
          clearOperationalSessionCookie(ex)
        }
        """{"loggedOut":${!req.revokeAllOtherOnly},"revokedOthers":${req.revokeAllOtherOnly}}"""
      }
    }
    srv.createContext("/api/bolivia/v1/billing/select-plan") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<SelectPlanHttpReq>(body)
        json.encodeToString(
            service.operationalEngine.selectSubscriptionPlan(
                uid, req.planCode, req.settlementReference, req.acceptBillingTerms))
      }
    }
    srv.createContext("/api/bolivia/v1/billing/prepaid-qr-pack") { ex ->
      handlePost(ex) { uid, body ->
        val req =
            if (body.isBlank()) PrepaidPackHttpReq()
            else json.decodeFromString<PrepaidPackHttpReq>(body)
        json.encodeToString(
            service.operationalEngine.creditPrepaidQr5BsPack(
                uid, req.settlementReference, req.acceptBillingTerms))
      }
    }
    srv.createContext("/api/bolivia/v1/billing/create-qr-order") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<CreateBillingQrOrderHttpReq>(body)
        json.encodeToString(
            service.operationalEngine.createBillingQrOrder(
                uid, req.skuCode, req.acceptBillingTerms))
      }
    }
    srv.createContext("/api/bolivia/v1/billing/order-status") { ex ->
      handleGet(ex) { uid ->
        val rawQ = ex.requestURI.rawQuery.orEmpty()
        val orderId =
            rawQ
                .split('&')
                .mapNotNull { kv ->
                  val idx = kv.indexOf('=')
                  if (idx > 0 && kv.substring(0, idx) == "orderId")
                      java.net.URLDecoder.decode(kv.substring(idx + 1), StandardCharsets.UTF_8)
                  else null
                }
                .firstOrNull()
                ?.trim()
                .orEmpty()
        require(orderId.startsWith("ORD_") && orderId.length in 8..64) { "INVALID_ORDER_ID" }
        json.encodeToString(service.operationalEngine.getBillingOrderStatus(uid, orderId))
      }
    }
    srv.createContext("/api/bolivia/v1/billing/sandbox-confirm-order") { ex ->
      val authHdr = ex.requestHeaders.getFirst("Authorization")?.trim().orEmpty()
      val hasOpBearer =
          authHdr.startsWith("Bearer ") &&
              MessageDigest.isEqual(
                  authHdr.removePrefix("Bearer ").trim().toByteArray(StandardCharsets.UTF_8),
                  sandboxSessionToken.toByteArray(StandardCharsets.UTF_8),
              )
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ConfirmSandboxBillingOrderHttpReq>(body)
        json.encodeToString(
            service.operationalEngine.confirmBillingOrderInSandbox(
                uid, req.orderId, operatorAuthorized = hasOpBearer))
      }
    }
    srv.createContext("/api/bolivia/v1/billing/webhook/qr-settled") { ex ->
      if (!isAllowedHost(ex)) {
        respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
        return@createContext
      }
      if (ex.requestMethod != "POST") {
        respondJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
        return@createContext
      }
      val ct = ex.requestHeaders.getFirst("Content-Type")?.lowercase().orEmpty()
      if (!ct.startsWith("application/json")) {
        respondJson(ex, 415, """{"error":"UNSUPPORTED_MEDIA_TYPE"}""")
        return@createContext
      }
      if (!allowPublicRateLimit(ex, "billing_wh", maxCalls = 30, windowMs = 60_000L)) {
        respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
        return@createContext
      }
      try {
        val rawBody = readBoundedBody(ex)
        val sigHdr = ex.requestHeaders.getFirst("X-Bolivia-Billing-Signature")
        val tsHdr = ex.requestHeaders.getFirst("X-Bolivia-Billing-Timestamp")
        val outcome = service.operationalEngine.processSignedBillingWebhook(rawBody, sigHdr, tsHdr)
        respondJson(ex, 200, json.encodeToString(outcome))
      } catch (_: NoSuchElementException) {
        respondJson(ex, 404, """{"error":"BILLING_ORDER_NOT_FOUND"}""")
      } catch (se: SecurityException) {
        respondJson(ex, 403, """{"error":${json.encodeToString(sanitizeErrorCode(se))}}""")
      } catch (e: Exception) {
        respondJson(ex, 400, """{"error":${json.encodeToString(sanitizeErrorCode(e))}}""")
      }
    }
    srv.createContext("/api/bolivia/v1/billing/contribute-data") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<ContributeDataHttpReq>(body)
        json.encodeToString(service.contributeCleanDataForQuota(uid, req.kind, req.rawSampleEsBo))
      }
    }
    srv.createContext("/api/bolivia/v1/legal/consent") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<LegalConsentHttpReq>(body)
        json.encodeToString(service.updateOperationalLegalConsent(uid, req.docCode, req.accepted))
      }
    }
    srv.createContext("/api/bolivia/v1/account/export-json") { ex ->
      handleGet(ex) { uid ->
        json.encodeToString(
            service.exportArcoDataBundle(
                uid, extractOperationalCookie(ex).takeIf { it.isNotEmpty() }))
      }
    }
    srv.createContext("/api/bolivia/v1/account/delete") { ex ->
      handlePost(ex) { uid, body ->
        val req = json.decodeFromString<DeleteAccountHttpReq>(body)
        require(req.confirmPhrase.trim().uppercase() == "ELIMINAR MI CUENTA") {
          "INVALID_DELETE_CONFIRMATION_PHRASE"
        }
        service.deleteAccountAndPurgeAllData(uid)
        clearOperationalSessionCookie(ex)
        """{"deleted":true}"""
      }
    }
    srv.start()
    server = srv
    return srv.address.port
  }

  fun stop() {
    server?.stop(0)
    server = null
    executor?.shutdownNow()
    executor = null
  }

  private fun isHttpsRequest(ex: HttpExchange): Boolean =
      ex.requestHeaders.getFirst("X-Forwarded-Proto")?.equals("https", ignoreCase = true) == true

  private fun isAllowedHost(ex: HttpExchange): Boolean {
    val hostHeader = ex.requestHeaders.getFirst("Host")?.lowercase()?.trim().orEmpty()
    val hostOnly = hostHeader.substringBefore(':')
    if (hostOnly == "127.0.0.1" || hostOnly == "localhost") {
      return !allowCloudRunHostPattern
    }
    if (hostOnly in extraAllowedHosts) return true
    return extraAllowedHosts.isEmpty() &&
        allowCloudRunHostPattern &&
        CLOUD_RUN_HOST_REGEX.matches(hostOnly)
  }

  private fun isLoopbackHost(ex: HttpExchange): Boolean {
    val hostOnly =
        ex.requestHeaders.getFirst("Host")?.lowercase()?.trim().orEmpty().substringBefore(':')
    return (hostOnly == "127.0.0.1" || hostOnly == "localhost") && !allowCloudRunHostPattern
  }

  private fun extractOperationalCookie(ex: HttpExchange): String {
    val requireHostPrefix = isHttpsRequest(ex) && !isLoopbackHost(ex)
    val rawCookies = ex.requestHeaders.getFirst("Cookie").orEmpty()
    for (part in rawCookies.split(';')) {
      val trimmed = part.trim()
      if (trimmed.startsWith("$HOST_LOCKED_OP_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
      if (!requireHostPrefix && trimmed.startsWith("$LOCAL_OP_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
    }
    return ""
  }

  private fun extractBrowserPreAuthCookie(ex: HttpExchange): String {
    val requireHostPrefix = isHttpsRequest(ex) && !isLoopbackHost(ex)
    val rawCookies = ex.requestHeaders.getFirst("Cookie").orEmpty()
    for (part in rawCookies.split(';')) {
      val trimmed = part.trim()
      if (trimmed.startsWith("$HOST_LOCKED_PREAUTH_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
      if (!requireHostPrefix && trimmed.startsWith("$LOCAL_PREAUTH_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
    }
    return ""
  }

  private fun getOrIssueBrowserPreAuthCookie(ex: HttpExchange): String {
    val existing = extractBrowserPreAuthCookie(ex)
    if (existing.startsWith("zpre_") && existing.length >= 32) {
      return existing
    }
    val fresh = service.operationalEngine.issueBrowserPreAuthToken()
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_PREAUTH_COOKIE_NAME else LOCAL_PREAUTH_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=$fresh; Path=/; Max-Age=604800; HttpOnly; SameSite=Lax$secureAttr",
    )
    return fresh
  }

  private fun setOperationalSessionCookie(ex: HttpExchange, rawToken: String) {
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_OP_COOKIE_NAME else LOCAL_OP_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=$rawToken; Path=/; Max-Age=604800; HttpOnly; SameSite=Lax$secureAttr",
    )
  }

  private fun clearOperationalSessionCookie(ex: HttpExchange) {
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_OP_COOKIE_NAME else LOCAL_OP_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax$secureAttr",
    )
  }

  private fun clearBrowserPreAuthCookie(ex: HttpExchange) {
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_PREAUTH_COOKIE_NAME else LOCAL_PREAUTH_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax$secureAttr",
    )
  }

  private fun extractWebSessionId(ex: HttpExchange): String {
    val requireHostPrefix = isHttpsRequest(ex) && !isLoopbackHost(ex)
    val rawCookies = ex.requestHeaders.getFirst("Cookie").orEmpty()
    for (part in rawCookies.split(';')) {
      val trimmed = part.trim()
      if (trimmed.startsWith("$HOST_LOCKED_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
      if (!requireHostPrefix && trimmed.startsWith("$LOCAL_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
    }
    return ""
  }

  private fun getOrIssueEphemeralSession(existingSid: String): Pair<String, EphemeralWebSession> {
    val now = System.currentTimeMillis()
    webSessions.entries.removeIf { it.value.expiresAtMs <= now }
    val current = if (existingSid.isNotEmpty()) webSessions[existingSid] else null
    if (current != null && current.expiresAtMs > now) {
      return existingSid to current
    }
    if (webSessions.size >= MAX_WEB_SESSIONS) {
      val oldestKey = webSessions.entries.minByOrNull { it.value.expiresAtMs }?.key
      if (oldestKey != null) webSessions.remove(oldestKey)
    }
    val sidBytes = ByteArray(16)
    secureRandom.nextBytes(sidBytes)
    val newSid = sidBytes.joinToString("") { "%02x".format(it) }
    val visitorBytes = ByteArray(6)
    secureRandom.nextBytes(visitorBytes)
    val visitorHex = visitorBytes.joinToString("") { "%02x".format(it) }
    val session =
        EphemeralWebSession(
            userId = UserId("sandbox_visitor_$visitorHex"),
            expiresAtMs = now + WEB_SESSION_TTL_MS,
        )
    webSessions[newSid] = session
    return newSid to session
  }

  private fun extractCorpCookie(ex: HttpExchange): String {
    val requireHostPrefix = isHttpsRequest(ex) && !isLoopbackHost(ex)
    val rawCookies = ex.requestHeaders.getFirst("Cookie").orEmpty()
    for (part in rawCookies.split(';')) {
      val trimmed = part.trim()
      if (trimmed.startsWith("$HOST_LOCKED_CORP_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
      if (!requireHostPrefix && trimmed.startsWith("$LOCAL_CORP_COOKIE_NAME=")) {
        return trimmed.substringAfter('=').trim()
      }
    }
    return ""
  }

  private fun setCorpSessionCookie(ex: HttpExchange, rawToken: String) {
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_CORP_COOKIE_NAME else LOCAL_CORP_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    val ttl = corpCookieCodec?.ttlSeconds ?: 28_800L
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=$rawToken; Path=/; Max-Age=$ttl; HttpOnly; SameSite=Lax$secureAttr",
    )
  }

  private fun clearCorpSessionCookie(ex: HttpExchange) {
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_CORP_COOKIE_NAME else LOCAL_CORP_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax$secureAttr",
    )
  }

  private fun computeBoardLockHmacHex(expEpochSec: Long): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(boardLockHmacKeyBytes, "HmacSHA256"))
    val digest = mac.doFinal("v1:$expEpochSec:directorio".toByteArray(StandardCharsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  private fun setBoardLockCookie(ex: HttpExchange) {
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_BOARD_LOCK_COOKIE_NAME else LOCAL_BOARD_LOCK_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    val exp = (System.currentTimeMillis() / 1_000L) + BOARD_LOCK_TTL_SEC
    val sig = computeBoardLockHmacHex(exp)
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=v1.$exp.$sig; Path=/; Max-Age=$BOARD_LOCK_TTL_SEC; HttpOnly; SameSite=Strict$secureAttr",
    )
  }

  private fun clearBoardLockCookie(ex: HttpExchange) {
    val https = isHttpsRequest(ex)
    val cookieName = if (https) HOST_LOCKED_BOARD_LOCK_COOKIE_NAME else LOCAL_BOARD_LOCK_COOKIE_NAME
    val secureAttr = if (https) "; Secure" else ""
    ex.responseHeaders.add(
        "Set-Cookie",
        "$cookieName=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict$secureAttr",
    )
  }

  private fun hasValidBoardLockCookie(ex: HttpExchange): Boolean {
    val cookieHeader = ex.requestHeaders.getFirst("Cookie").orEmpty()
    if (cookieHeader.isBlank()) return false
    val requireHostPrefix = isHttpsRequest(ex)
    var raw = ""
    for (part in cookieHeader.split(';')) {
      val trimmed = part.trim()
      if (trimmed.startsWith("$HOST_LOCKED_BOARD_LOCK_COOKIE_NAME=")) {
        raw = trimmed.substringAfter('=').trim()
        break
      }
      if (!requireHostPrefix && trimmed.startsWith("$LOCAL_BOARD_LOCK_COOKIE_NAME=")) {
        raw = trimmed.substringAfter('=').trim()
        break
      }
    }
    if (raw.isBlank()) return false
    val segs = raw.split('.')
    if (segs.size != 3 || segs[0] != "v1") return false
    val exp = segs[1].toLongOrNull() ?: return false
    if (exp < (System.currentTimeMillis() / 1_000L)) return false
    val expected = computeBoardLockHmacHex(exp)
    return MessageDigest.isEqual(
        segs[2].toByteArray(StandardCharsets.UTF_8),
        expected.toByteArray(StandardCharsets.UTF_8),
    )
  }

  private fun isAllowedUnderBoardLock(path: String): Boolean {
    val p = path.lowercase()
    return p == "/health" ||
        p == "/api/bolivia/v1/health" ||
        p == "/api/bolivia/v1/state" ||
        p.startsWith("/api/bolivia/v1/auth/corp-sso/") ||
        p == "/api/bolivia/v1/agent/turn" ||
        p == "/api/bolivia/v1/agent/tts" ||
        p == "/api/bolivia/v1/agent/convai-session" ||
        p.startsWith("/api/bolivia/v1/shared-rooms/") ||
        p.startsWith("/api/bolivia/v1/hipervale/") ||
        p.startsWith("/api/bolivia/v1/shopping/") ||
        p.startsWith("/api/bolivia/v1/supermarkets/") ||
        p.startsWith("/api/bolivia/v1/zensy/") ||
        p.startsWith("/api/bolivia/v1/b2b/") ||
        p == "/api/bolivia/v1/siat/verify-online" ||
        p.startsWith("/api/bolivia/v1/notifications/") ||
        p == "/api/bolivia/v1/jobs/dispatch-due-notifications" ||
        p == "/api/bolivia/v1/compare"
  }

  private fun resolveRoomParticipant(
      ex: HttpExchange,
      uid: UserId,
      fallbackName: String,
      fallbackEmail: String,
  ): VerifiedRoomParticipantIdentity {
    val corp = extractVerifiedCorpSession(ex, isStateChangingPost = false)
    if (corp != null) {
      return VerifiedRoomParticipantIdentity(
          email = corp.email,
          displayName = corp.displayName.ifBlank { corp.email.substringBefore('@') },
          photoUrl = corp.photoUrl,
      )
    }
    val cleanEmail =
        com.zensy.bolivia.engine.UntrustedTextSanitizer.sanitizeForDisplay(fallbackEmail)
            .trim()
            .lowercase()
            .take(64)
            .takeIf { it.contains('@') }
            ?: "${uid.value.lowercase().replace(Regex("[^a-z0-9._-]"), "")}@$corpAllowedDomain"
    val cleanName =
        com.zensy.bolivia.engine.UntrustedTextSanitizer.sanitizeForDisplay(fallbackName)
            .trim()
            .take(48)
            .ifBlank { cleanEmail.substringBefore('@').replaceFirstChar { it.uppercase() } }
    return VerifiedRoomParticipantIdentity(email = cleanEmail, displayName = cleanName)
  }

  private fun hasOperatorBearer(ex: HttpExchange): Boolean {
    val auth = ex.requestHeaders.getFirst("Authorization")?.trim().orEmpty()
    if (!auth.startsWith("Bearer ")) return false
    val provided = auth.removePrefix("Bearer ").trim()
    return MessageDigest.isEqual(
        provided.toByteArray(StandardCharsets.UTF_8),
        sandboxSessionToken.toByteArray(StandardCharsets.UTF_8),
    )
  }

  private fun extractVerifiedCorpSession(
      ex: HttpExchange,
      isStateChangingPost: Boolean = false,
  ): VerifiedCorpCookieSession? {
    val codec = corpCookieCodec ?: return null
    val raw = extractCorpCookie(ex)
    if (raw.isEmpty()) return null
    if (isStateChangingPost && !isSameOriginCookieRequest(ex)) {
      return null
    }
    return codec.verifyToken(raw)
  }

  private fun buildPublicCorpFirebaseConfig(): CorpFirebasePublicConfigDto? {
    if (!requireCorpSso || corpFirebaseApiKey.isBlank()) return null
    return CorpFirebasePublicConfigDto(
        apiKey = corpFirebaseApiKey,
        authDomain = corpFirebaseAuthDomain,
        projectId = corpFirebaseProjectId,
        appId = corpFirebaseAppId,
    )
  }

  private fun handleCorpSsoStatus(ex: HttpExchange) {
    if (!isAllowedHost(ex)) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
      return
    }
    if (ex.requestMethod == "OPTIONS") {
      respondJson(ex, 204, "")
      return
    }
    if (ex.requestMethod != "GET") {
      respondJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
      return
    }
    if (!allowPublicRateLimit(ex, "corp_sso_status", maxCalls = 60, windowMs = 60_000L)) {
      respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
      return
    }
    val corp = extractVerifiedCorpSession(ex, isStateChangingPost = false)
    val resp =
        CorpSsoStatusRespDto(
            required = requireCorpSso,
            authenticated = corp != null,
            allowedDomain = corpAllowedDomain,
            email = corp?.email,
            displayName = corp?.displayName,
            photoUrl = corp?.photoUrl,
            firebaseConfig = buildPublicCorpFirebaseConfig(),
        )
    respondJson(ex, 200, json.encodeToString(resp))
  }

  private fun handleCorpSsoSessionCreate(ex: HttpExchange) {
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
    if (!allowPublicRateLimit(ex, "corp_sso_session", maxCalls = 20, windowMs = 60_000L)) {
      respondJson(ex, 429, """{"error":"RATE_LIMIT_EXCEEDED"}""")
      return
    }
    if (isHttpsRequest(ex) && !isSameOriginCookieRequest(ex)) {
      respondJson(ex, 403, """{"error":"CROSS_ORIGIN_AUTH_BLOCKED"}""")
      return
    }
    val verifier = corpVerifier
    val codec = corpCookieCodec
    if (verifier == null || codec == null) {
      respondJson(ex, 503, """{"error":"CORP_SSO_NOT_CONFIGURED"}""")
      return
    }
    val ct = ex.requestHeaders.getFirst("Content-Type")?.lowercase().orEmpty()
    val rawBody =
        if (ct.startsWith("application/json")) {
          runCatching { readBoundedBody(ex, 16_384) }.getOrDefault("")
        } else {
          ""
        }
    val authHdr = ex.requestHeaders.getFirst("Authorization")?.trim().orEmpty()
    val bodyToken =
        if (rawBody.isNotBlank()) {
          runCatching { json.decodeFromString<CorpSsoSessionReqDto>(rawBody).idToken.trim() }
              .getOrDefault("")
        } else {
          ""
        }
    val idToken =
        when {
          authHdr.startsWith("Bearer ", ignoreCase = true) -> authHdr.substring(7).trim()
          bodyToken.isNotEmpty() -> bodyToken
          else -> ""
        }
    try {
      val identity = verifier.verify(idToken)
      val (rawCookie, corpSession) = codec.issueToken(identity)
      service.snapshot(corpSession.sandboxUserId)
      setCorpSessionCookie(ex, rawCookie)
      respondJson(
          ex,
          200,
          json.encodeToString(
              CorpSsoStatusRespDto(
                  required = requireCorpSso,
                  authenticated = true,
                  allowedDomain = corpAllowedDomain,
                  email = corpSession.email,
                  displayName = corpSession.displayName,
                  photoUrl = corpSession.photoUrl,
                  firebaseConfig = buildPublicCorpFirebaseConfig(),
              )))
    } catch (ce: CorpAuthException) {
      respondJson(
          ex,
          ce.httpStatus,
          """{"error":${json.encodeToString(ce.errorCode)},"detail":${json.encodeToString(ce.detailEs)}}""")
    } catch (e: Exception) {
      respondJson(ex, 401, """{"error":"CORP_SSO_VERIFICATION_FAILED"}""")
    }
  }

  private fun handleCorpSsoLogout(ex: HttpExchange) {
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
    if (isHttpsRequest(ex) && !isSameOriginCookieRequest(ex)) {
      respondJson(ex, 403, """{"error":"CROSS_ORIGIN_AUTH_BLOCKED"}""")
      return
    }
    val rawCorp = extractCorpCookie(ex)
    if (rawCorp.isNotEmpty()) {
      corpCookieCodec?.revokeToken(rawCorp)
    }
    clearCorpSessionCookie(ex)
    clearBoardLockCookie(ex)
    clearOperationalSessionCookie(ex)
    clearBrowserPreAuthCookie(ex)
    respondJson(ex, 200, """{"loggedOut":true}""")
  }

  private fun authenticateSessionUser(
      ex: HttpExchange,
      isStateChangingPost: Boolean = false
  ): UserId? {
    if (hasOperatorBearer(ex)) {
      return sessionUser
    }

    if (requireCorpSso) {
      val corp = extractVerifiedCorpSession(ex, isStateChangingPost) ?: return null
      val opCookie = extractOperationalCookie(ex)
      if (opCookie.isNotEmpty()) {
        val opUser = service.operationalEngine.authenticateOperationalCookie(opCookie)
        if (opUser != null) {
          return opUser
        }
      }
      return corp.sandboxUserId
    }

    val opCookie = extractOperationalCookie(ex)
    if (opCookie.isNotEmpty()) {
      if (isStateChangingPost && !isSameOriginCookieRequest(ex)) {
        return null
      }
      val opUser = service.operationalEngine.authenticateOperationalCookie(opCookie)
      if (opUser != null) {
        return opUser
      }
    }

    if (!allowEphemeralDemoSessions) return null
    val sid = extractWebSessionId(ex)
    if (sid.isEmpty()) return null
    val sess = webSessions[sid] ?: return null
    if (sess.expiresAtMs <= System.currentTimeMillis()) {
      webSessions.remove(sid)
      return null
    }
    if (isStateChangingPost && !isSameOriginCookieRequest(ex)) {
      return null
    }
    return sess.userId
  }

  private fun isSameOriginCookieRequest(ex: HttpExchange): Boolean {
    val host = ex.requestHeaders.getFirst("Host")?.trim()?.lowercase().orEmpty()
    val hostOnly = host.substringBefore(':')
    val isLocal = hostOnly == "127.0.0.1" || hostOnly == "localhost"
    val origin = ex.requestHeaders.getFirst("Origin")?.trim()?.lowercase()
    if (origin != null) {
      return if (isLocal && !isHttpsRequest(ex)) {
        origin == "http://$host" || origin == "https://$host"
      } else {
        origin == "https://$host"
      }
    }
    val secFetch = ex.requestHeaders.getFirst("Sec-Fetch-Site")?.trim()?.lowercase()
    return secFetch == "same-origin"
  }

  private fun handleStaticSpa(ex: HttpExchange, distRoot: java.nio.file.Path) {
    if (!isAllowedHost(ex)) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
      return
    }
    if (ex.requestMethod != "GET" && ex.requestMethod != "HEAD") {
      respondJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
      return
    }
    val uriPath = ex.requestURI.path ?: "/"
    if (uriPath.contains('\u0000') || uriPath.contains("..")) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_PATH"}""")
      return
    }
    val realRoot = distRoot.toRealPath(java.nio.file.LinkOption.NOFOLLOW_LINKS)
    val rel = uriPath.trimStart('/').ifEmpty { "index.html" }
    var candidate = realRoot.resolve(rel).normalize()
    if (!candidate.startsWith(realRoot)) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_PATH"}""")
      return
    }
    var servingIndex = rel == "index.html"
    if (!java.nio.file.Files.isRegularFile(candidate, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      if (!rel.contains('.')) {
        candidate = realRoot.resolve("index.html").normalize()
        servingIndex = true
      } else {
        respondJson(ex, 404, """{"error":"NOT_FOUND"}""")
        return
      }
    }
    if (!java.nio.file.Files.isRegularFile(candidate, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      respondJson(ex, 404, """{"error":"NOT_FOUND"}""")
      return
    }
    val realCandidate =
        try {
          candidate.toRealPath(java.nio.file.LinkOption.NOFOLLOW_LINKS)
        } catch (_: Exception) {
          respondJson(ex, 403, """{"error":"FORBIDDEN_PATH"}""")
          return
        }
    if (!realCandidate.startsWith(realRoot)) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_PATH"}""")
      return
    }

    val isDirectorioPath =
        uriPath.equals("/directorio", ignoreCase = true) ||
            uriPath.startsWith("/directorio/", ignoreCase = true)
    if (servingIndex && !isDirectorioPath && hasValidBoardLockCookie(ex)) {
      val sala = parseQueryParams(ex)["sala"]?.trim()?.takeIf { it.matches(Regex("^dir-[a-z0-9]{6,12}$")) }
      val loc = if (sala != null) "/directorio?sala=$sala" else "/directorio"
      ex.responseHeaders.set("Location", loc)
      ex.responseHeaders.set("Cache-Control", "no-store")
      ex.sendResponseHeaders(302, -1)
      ex.close()
      return
    }

    val contentType =
        when {
          realCandidate.toString().endsWith(".html") -> "text/html; charset=utf-8"
          realCandidate.toString().endsWith(".js") -> "application/javascript; charset=utf-8"
          realCandidate.toString().endsWith(".css") -> "text/css; charset=utf-8"
          realCandidate.toString().endsWith(".svg") -> "image/svg+xml"
          realCandidate.toString().endsWith(".jpg") || realCandidate.toString().endsWith(".jpeg") ->
              "image/jpeg"
          realCandidate.toString().endsWith(".png") -> "image/png"
          realCandidate.toString().endsWith(".webp") -> "image/webp"
          realCandidate.toString().endsWith(".otf") -> "font/otf"
          realCandidate.toString().endsWith(".ttf") -> "font/ttf"
          realCandidate.toString().endsWith(".woff2") -> "font/woff2"
          realCandidate.toString().endsWith(".webmanifest") ->
              "application/manifest+json; charset=utf-8"
          realCandidate.toString().endsWith(".json") -> "application/json; charset=utf-8"
          else -> "application/octet-stream"
        }
    val https = isHttpsRequest(ex)
    ex.responseHeaders.set("Content-Type", contentType)
    ex.responseHeaders.set("X-Robots-Tag", "noindex, nofollow")
    ex.responseHeaders.set("X-Content-Type-Options", "nosniff")
    ex.responseHeaders.set("X-Frame-Options", "DENY")
    ex.responseHeaders.set("Referrer-Policy", "strict-origin-when-cross-origin")
    ex.responseHeaders.set("Cross-Origin-Opener-Policy", "same-origin-allow-popups")
    ex.responseHeaders.set("Permissions-Policy", "camera=(self), microphone=(self), geolocation=()")
    if (https) {
      ex.responseHeaders.set("Strict-Transport-Security", "max-age=63072000; includeSubDomains")
    }
    val firebaseFrameOrigin = "https://$corpFirebaseAuthDomain"
    ex.responseHeaders.set(
        "Content-Security-Policy",
        "default-src 'self'; script-src 'self' https://apis.google.com https://www.gstatic.com; style-src 'self' 'unsafe-inline'; font-src 'self' data:; media-src 'self' data: blob:; img-src 'self' data: blob: https://*.googleusercontent.com https://www.gstatic.com; connect-src 'self' wss://api.elevenlabs.io https://api.elevenlabs.io https://identitytoolkit.googleapis.com https://securetoken.googleapis.com https://firebaseinstallations.googleapis.com https://firebase.googleapis.com https://apis.google.com https://accounts.google.com $firebaseFrameOrigin; frame-src 'self' $firebaseFrameOrigin https://accounts.google.com https://apis.google.com; form-action 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'self'",
    )
    if (servingIndex) {
      if (isDirectorioPath && ex.requestMethod == "GET") {
        setBoardLockCookie(ex)
      }
      val hasActiveOpSession =
          extractOperationalCookie(ex)
              .takeIf { it.isNotEmpty() }
              ?.let { service.operationalEngine.authenticateOperationalCookie(it) } != null
      if (!requireCorpSso && !hasActiveOpSession && allowEphemeralDemoSessions && ex.requestMethod == "GET") {
        val (sid, _) = getOrIssueEphemeralSession(extractWebSessionId(ex))
        val cookieName = if (https) HOST_LOCKED_COOKIE_NAME else LOCAL_COOKIE_NAME
        val secureAttr = if (https) "; Secure" else ""
        ex.responseHeaders.add(
            "Set-Cookie",
            "$cookieName=$sid; Path=/; Max-Age=3600; HttpOnly; SameSite=Strict$secureAttr",
        )
      }
      ex.responseHeaders.set("Cache-Control", "no-store")
    } else if (rel.startsWith("assets/") || rel.startsWith("fonts/")) {
      ex.responseHeaders.set("Cache-Control", "public, max-age=31536000, immutable")
    }

    if (ex.requestMethod == "HEAD") {
      ex.responseHeaders.set("Content-Length", java.nio.file.Files.size(realCandidate).toString())
      ex.sendResponseHeaders(200, -1)
      ex.close()
    } else {
      val bytes = java.nio.file.Files.readAllBytes(realCandidate)
      ex.sendResponseHeaders(200, bytes.size.toLong())
      ex.responseBody.use { it.write(bytes) }
    }
  }

  private fun parseQueryParams(ex: HttpExchange): Map<String, String> =
      ex.requestURI.rawQuery
          .orEmpty()
          .split('&')
          .filter { it.isNotEmpty() }
          .mapNotNull { kv ->
            val idx = kv.indexOf('=')
            if (idx <= 0) null
            else
                java.net.URLDecoder.decode(kv.substring(0, idx), StandardCharsets.UTF_8) to
                    java.net.URLDecoder.decode(kv.substring(idx + 1), StandardCharsets.UTF_8)
          }
          .toMap()

  private fun readBoundedBody(ex: HttpExchange, maxBytes: Int = MAX_REQUEST_BYTES): String {
    val cap = maxBytes.coerceIn(1_024, 6_000_000)
    val buf = ByteArray(cap + 1)
    var total = 0
    ex.requestBody.use { stream ->
      while (total <= cap) {
        val read = stream.read(buf, total, buf.size - total)
        if (read < 0) break
        total += read
      }
    }
    require(total <= cap) { "PAYLOAD_TOO_LARGE" }
    return String(buf, 0, total, StandardCharsets.UTF_8)
  }

  private fun handlePublicGet(ex: HttpExchange, block: () -> String) {
    if (!isAllowedHost(ex)) {
      respondJson(ex, 403, """{"error":"FORBIDDEN_HOST"}""")
      return
    }
    if (ex.requestMethod == "OPTIONS") {
      respondJson(ex, 204, "")
      return
    }
    if (ex.requestMethod != "GET") {
      respondJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
      return
    }
    if (requireCorpSso &&
        !hasOperatorBearer(ex) &&
        extractVerifiedCorpSession(ex, isStateChangingPost = false) == null) {
      respondJson(
          ex,
          401,
          """{"error":"CORP_SSO_REQUIRED","domain":${json.encodeToString(corpAllowedDomain)}}""")
      return
    }
    try {
      respondJson(ex, 200, block())
    } catch (_: NoSuchElementException) {
      respondJson(ex, 404, """{"error":"NOT_FOUND"}""")
    } catch (se: SecurityException) {
      val code = sanitizeErrorCode(se)
      respondJson(
          ex,
          if (code == "RATE_LIMIT_EXCEEDED") 429 else 403,
          """{"error":${json.encodeToString(code)}}""")
    } catch (e: Exception) {
      val code = sanitizeErrorCode(e)
      respondJson(
          ex,
          if (code == "PAYLOAD_TOO_LARGE") 413 else 400,
          """{"error":${json.encodeToString(code)}}""")
    }
  }

  private fun handlePublicPost(ex: HttpExchange, block: (String) -> String) {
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
    if (requireCorpSso &&
        !hasOperatorBearer(ex) &&
        extractVerifiedCorpSession(ex, isStateChangingPost = true) == null) {
      respondJson(
          ex,
          401,
          """{"error":"CORP_SSO_REQUIRED","domain":${json.encodeToString(corpAllowedDomain)}}""")
      return
    }
    val origin = ex.requestHeaders.getFirst("Origin")
    if (isHttpsRequest(ex) && !isSameOriginCookieRequest(ex)) {
      respondJson(ex, 403, """{"error":"CROSS_ORIGIN_AUTH_BLOCKED"}""")
      return
    }
    if (origin != null) {
      val localOrigins =
          if (allowCloudRunHostPattern) emptySet()
          else setOf("http://localhost:5173", "http://127.0.0.1:5173", "http://127.0.0.1:4195")
      if (!isSameOriginCookieRequest(ex) && origin !in (localOrigins + extraAllowedOrigins)) {
        respondJson(ex, 403, """{"error":"CROSS_ORIGIN_AUTH_BLOCKED"}""")
        return
      }
    }
    try {
      val body = readBoundedBody(ex)
      respondJson(ex, 200, block(body))
    } catch (se: SecurityException) {
      val code = sanitizeErrorCode(se)
      respondJson(
          ex,
          if (code == "RATE_LIMIT_EXCEEDED") 429 else 403,
          """{"error":${json.encodeToString(code)}}""")
    } catch (e: Exception) {
      val code = sanitizeErrorCode(e)
      respondJson(
          ex,
          if (code == "PAYLOAD_TOO_LARGE") 413 else 400,
          """{"error":${json.encodeToString(code)}}""")
    }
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
    if (ex.requestMethod != "GET") {
      respondJson(ex, 405, """{"error":"METHOD_NOT_ALLOWED"}""")
      return
    }
    val uid = authenticateSessionUser(ex, isStateChangingPost = false)
    if (uid == null) {
      respondJson(ex, 401, """{"error":"UNAUTHORIZED"}""")
      return
    }
    val reqPath = ex.requestURI?.path.orEmpty()
    if (hasValidBoardLockCookie(ex) && !hasOperatorBearer(ex) && !isAllowedUnderBoardLock(reqPath)) {
      respondJson(
          ex,
          403,
          """{"error":"BOARD_SCOPE_LOCKED","detail":"Acceso restringido exclusivamente al Asistente de Directorio."}""",
      )
      return
    }
    try {
      respondJson(ex, 200, block(uid))
    } catch (_: NoSuchElementException) {
      respondJson(ex, 404, """{"error":"NOT_FOUND"}""")
    } catch (se: SecurityException) {
      val code = sanitizeErrorCode(se)
      respondJson(
          ex,
          if (code == "RATE_LIMIT_EXCEEDED") 429 else 403,
          """{"error":${json.encodeToString(code)}}""")
    } catch (e: Exception) {
      val code = sanitizeErrorCode(e)
      respondJson(
          ex,
          if (code == "PAYLOAD_TOO_LARGE") 413 else 400,
          """{"error":${json.encodeToString(code)}}""")
    }
  }

  private fun handlePost(
      ex: HttpExchange,
      maxBytes: Int = MAX_REQUEST_BYTES,
      block: (UserId, String) -> String,
  ) {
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
    val uid = authenticateSessionUser(ex, isStateChangingPost = true)
    if (uid == null) {
      respondJson(ex, 401, """{"error":"UNAUTHORIZED"}""")
      return
    }
    val reqPath = ex.requestURI?.path.orEmpty()
    if (hasValidBoardLockCookie(ex) && !hasOperatorBearer(ex) && !isAllowedUnderBoardLock(reqPath)) {
      respondJson(
          ex,
          403,
          """{"error":"BOARD_SCOPE_LOCKED","detail":"Acceso restringido exclusivamente al Asistente de Directorio."}""",
      )
      return
    }
    try {
      val body = readBoundedBody(ex, maxBytes)
      respondJson(ex, 200, block(uid, body))
    } catch (_: NoSuchElementException) {
      respondJson(ex, 404, """{"error":"NOT_FOUND"}""")
    } catch (se: SecurityException) {
      val code = sanitizeErrorCode(se)
      respondJson(
          ex,
          if (code == "RATE_LIMIT_EXCEEDED") 429 else 403,
          """{"error":${json.encodeToString(code)}}""")
    } catch (e: Exception) {
      val code = sanitizeErrorCode(e)
      respondJson(
          ex,
          if (code == "PAYLOAD_TOO_LARGE") 413 else 400,
          """{"error":${json.encodeToString(code)}}""")
    }
  }

  private fun sanitizeErrorCode(e: Exception): String {
    val msg = e.message?.trim().orEmpty()
    return if (msg.matches(Regex("^[A-Z0-9_:\\- ]{3,96}$"))) msg else "BAD_REQUEST"
  }

  private fun respondJson(ex: HttpExchange, code: Int, body: String) {
    val origin = ex.requestHeaders.getFirst("Origin")
    val localOrigins =
        if (allowCloudRunHostPattern) emptySet()
        else setOf("http://localhost:5173", "http://127.0.0.1:5173", "http://127.0.0.1:4195")
    val allowedOrigins = localOrigins + extraAllowedOrigins
    if (origin != null && origin in allowedOrigins) {
      ex.responseHeaders.set("Access-Control-Allow-Origin", origin)
      ex.responseHeaders.set("Vary", "Origin")
    }
    if (isHttpsRequest(ex)) {
      ex.responseHeaders.set("Strict-Transport-Security", "max-age=63072000; includeSubDomains")
    }
    ex.responseHeaders.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
    ex.responseHeaders.set(
        "Access-Control-Allow-Headers",
        "Content-Type, Authorization, X-ZFold7-Enrollment-Code",
    )
    ex.responseHeaders.set("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")
    ex.responseHeaders.set("X-Robots-Tag", "noindex, nofollow")
    ex.responseHeaders.set("X-Content-Type-Options", "nosniff")
    ex.responseHeaders.set("Cache-Control", "no-store")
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
  val role = System.getenv("BOLIVIA_SERVER_ROLE")?.trim()?.uppercase().orEmpty()
  if (role == "READ_ONLY_MICROPROXY") {
    val mpx = NonProdReadOnlyQrMicroProxyServer(port = port)
    val boundMpx = mpx.start()
    println("Zensy Read-Only QR Micro-Proxy (pay-qr disabled) listening on port $boundMpx")
    Thread.currentThread().join()
    return
  }
  val srv = BoliviaAiHttpBridgeServer(port = port)
  val bound = srv.start()
  println("Zensy Asistente Bolivia HTTP bridge listening on port $bound")
  Thread.currentThread().join()
}
