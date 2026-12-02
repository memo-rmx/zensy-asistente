package com.zensy.bolivia.service

import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.mlops.DistillationProvenance
import com.zensy.bolivia.mlops.SovereignGemma4DistillationAndEvalFactory
import com.zensy.bolivia.ports.SiatInvoiceRecord
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone
import org.jetbrains.exposed.sql.max
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.upsert

// ============================================================================
// Exposed SQL Tables for 002-operational-web-auth-plans-legal.sql
// ============================================================================

object OperationalUserAccountTable : Table("bolivia_ai.operational_user_account") {
  val userId = varchar("user_id", 64)
  val displayName = varchar("display_name", 120)
  val emailNormalized = varchar("email_normalized", 160).nullable()
  val phoneBoE164 = varchar("phone_bo_e164", 24).nullable()
  val authMethod = varchar("auth_method", 32)
  val zensySub = varchar("zensy_sub", 128).nullable()
  val zensyKycTier = varchar("zensy_kyc_tier", 32)
  val passkeyCredentialId = varchar("passkey_credential_id", 128).nullable()
  val passkeyPublicSpki = varchar("passkey_public_spki", 1024).nullable()
  val referralCode = varchar("referral_code", 24)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(userId)
}

object OperationalAuthSessionTable : Table("bolivia_ai.operational_auth_session") {
  val sessionIdHash = varchar("session_id_hash", 64)
  val userId = varchar("user_id", 64)
  val deviceLabel = varchar("device_label", 96)
  val authMethod = varchar("auth_method", 32)
  val expiresAt = timestampWithTimeZone("expires_at")
  val revoked = bool("revoked")
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(sessionIdHash)
}

object UserSubscriptionAndQuotaTable : Table("bolivia_ai.user_subscription_and_quota") {
  val userId = varchar("user_id", 64)
  val planCode = varchar("plan_code", 32)
  val founderSlotNumber = integer("founder_slot_number").nullable()
  val founderLockedPriceMinor = long("founder_locked_price_minor").nullable()
  val founderLockedUntilYm = varchar("founder_locked_until_ym", 16).nullable()
  val zensyLinkedBonusTurns = integer("zensy_linked_bonus_turns")
  val prepaidPackTurns = integer("prepaid_pack_turns")
  val prepaidExpiresAt = timestampWithTimeZone("prepaid_expires_at").nullable()
  val dataContributionBonusTurns = integer("data_contribution_bonus_turns")
  val referralBonusTurns = integer("referral_bonus_turns")
  val turnsUsedCurrentPeriod = integer("turns_used_current_period")
  val periodYm = varchar("period_ym", 16)
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(userId)
}

object DataForQuotaContributionTable : Table("bolivia_ai.data_for_quota_contribution") {
  val contributionId = varchar("contribution_id", 64)
  val userId = varchar("user_id", 64)
  val periodYm = varchar("period_ym", 16)
  val contributionKind = varchar("contribution_kind", 32)
  val normalizedSha256 = varchar("normalized_sha256", 64)
  val awardedTurns = integer("awarded_turns")
  val sanitizedPreview = varchar("sanitized_preview", 512)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(contributionId)
}

object LegalDocumentAcceptanceTable : Table("bolivia_ai.legal_document_acceptance") {
  val userId = varchar("user_id", 64)
  val docCode = varchar("doc_code", 40)
  val docVersion = varchar("doc_version", 32)
  val docSha256 = varchar("doc_sha256", 64)
  val accepted = bool("accepted")
  val acceptedAt = timestampWithTimeZone("accepted_at")
  override val primaryKey = PrimaryKey(userId, docCode)
}

// ============================================================================
// Domain DTOs: Identity, "Continuar con Zensy" OIDC+PKCE, Subscriptions & Legal
// ============================================================================

@Serializable
enum class SubscriptionPlanCode(
    val titleEs: String,
    val regularMonthlyBsMinor: Long,
    val founderMonthlyBsMinor: Long,
    val baseMonthlyAiTurns: Int,
    val siatMonthlyCap: Int,
) {
  FREE_BO("Plan Gratuito", 0L, 0L, 25, 15),
  PERSONAL_F110("Plan Personal & Form. 110", 1_900L, 990L, 250, 9_999),
  NEGOCIO_GREMIAL("Plan Mi Negocio / Gremial Pro", 3_900L, 2_500L, 600, 9_999),
}

@Serializable
enum class DataContributionKind(val rewardTurns: Int, val maxPerMonth: Int) {
  A1_CONFIRMED_MODISM(3, 10),
  RECEIPT_TEMPLATE_BO(10, 2),
  QUISHING_PATTERN_REPORT(10, 1),
}

@Serializable
data class OperationalUserProfileDto(
    val userId: String,
    val displayName: String,
    val emailMasked: String?,
    val phoneBoMasked: String?,
    val authMethod: String,
    val zensyLinked: Boolean,
    val zensyKycTier: String,
    val passkeyEnrolled: Boolean,
    val referralCode: String,
    val isGuestDemo: Boolean,
)

@Serializable
data class ActiveSessionInfoDto(
    val sessionFingerprint: String,
    val deviceLabel: String,
    val authMethod: String,
    val expiresAtIso: String,
    val current: Boolean,
)

@Serializable
data class SubscriptionAndQuotaDto(
    val planCode: SubscriptionPlanCode,
    val planTitleEs: String,
    val effectiveMonthlyPriceBsMinor: Long,
    val founderSlotNumber: Int? = null,
    val founderLockedUntilYm: String? = null,
    val founderSlotsRemainingOf500: Int,
    val basePlanTurns: Int,
    val zensyLinkedBonusTurns: Int,
    val prepaidPackTurns: Int,
    val prepaidExpiresAtIso: String? = null,
    val dataContributionBonusTurns: Int,
    val referralBonusTurns: Int,
    val totalEffectiveTurns: Int,
    val turnsUsed: Int,
    val turnsRemaining: Int,
    val siatMonthlyCap: Int = 15,
    val maxDataBonusPerMonth: Int = 60,
    val periodYm: String,
    val optionalRenewalQrPreview: String? = null,
)

@Serializable
data class LegalDocumentSummaryDto(
    val docCode: String,
    val titleEs: String,
    val version: String,
    val sha256Hex: String,
    val mandatoryForAccount: Boolean,
    val acceptedByCurrentUser: Boolean,
    val acceptedAtIso: String? = null,
    val summaryBulletsEs: List<String>,
    val fullMarkdownEs: String,
)

@Serializable
data class OperationalAuthMeResponseDto(
    val authenticated: Boolean,
    val sandboxOtpEnabled: Boolean = false,
    val emailOtpEnabled: Boolean = false,
    val smsOtpEnabled: Boolean = false,
    val sandboxBillingEnabled: Boolean = false,
    val user: OperationalUserProfileDto? = null,
    val subscription: SubscriptionAndQuotaDto? = null,
    val activeSessions: List<ActiveSessionInfoDto> = emptyList(),
    val legalDocuments: List<LegalDocumentSummaryDto> = emptyList(),
)

@Serializable
data class ZensyOidcPkceStartResponseDto(
    val state: String,
    val federationMode: String,
    val externalAuthorizeUrl: String? = null,
    val sandboxAuthorizationCode: String? = null,
    val inheritedScopes: List<String> = listOf("openid", "profile", "email", "zensy:kyc_tier"),
)

@Serializable
data class OtpDispatchResponseDto(
    val dispatched: Boolean,
    val normalizedChannel: String,
    val expiresInSeconds: Int = 300,
    val sandboxOtpPreview: String? = null,
)

@Serializable
data class PasskeyChallengeResponseDto(
    val challengeId: String,
    val rpId: String,
    val expiresInSeconds: Int = 120,
)

@Serializable
data class DataContributionOutcomeDto(
    val accepted: Boolean,
    val awardedTurns: Int,
    val reasonEs: String,
    val sanitizedPreview: String? = null,
    val updatedSubscription: SubscriptionAndQuotaDto? = null,
)

@Serializable
data class ArcoDataExportBundleDto(
    val exportedAtIso: String,
    val legalBasisEs: String =
        "Art. 21.2 y Art. 130 CPE (Acción de Protección de Privacidad) y Ley N° 164",
    val profile: OperationalUserProfileDto,
    val subscription: SubscriptionAndQuotaDto,
    val activeSessions: List<ActiveSessionInfoDto> = emptyList(),
    val legalAcceptances: List<LegalDocumentSummaryDto>,
    val vaultItemCount: Int,
    val siatInvoiceCount: Int,
    val vaultItemsSanitized: List<VaultQrItem> = emptyList(),
    val siatInvoices: List<SiatInvoiceRecord> = emptyList(),
)

// ============================================================================
// Hardened Engine Implementation (`Claude Code + Codex P0/P1` remediated)
// ============================================================================

class OperationalAuthBillingAndLegalEngine(
    private val db: Database,
    private val evalFactory: SovereignGemma4DistillationAndEvalFactory =
        SovereignGemma4DistillationAndEvalFactory(),
    private val externalZensyIssuerUrl: String =
        System.getenv("ZENSY_OIDC_ISSUER_URL")?.trim().orEmpty(),
    private val externalZensyClientId: String =
        System.getenv("ZENSY_OIDC_CLIENT_ID")?.trim().orEmpty(),
    private val externalZensyClientSecret: String =
        System.getenv("ZENSY_OIDC_CLIENT_SECRET")?.trim().orEmpty(),
    private val externalZensyRedirectUri: String =
        System.getenv("ZENSY_OIDC_REDIRECT_URI")?.trim().orEmpty(),
    val allowSandboxOtpPreview: Boolean =
        System.getenv("BOLIVIA_SANDBOX_OTP_PREVIEW")?.equals("true", ignoreCase = true) == true &&
            System.getenv("K_SERVICE").isNullOrBlank(),
    val allowFederatedZensySandbox: Boolean =
        System.getenv("BOLIVIA_FEDERATED_ZENSY_SANDBOX")?.lowercase() != "false",
    val allowSandboxBillingSimulator: Boolean =
        System.getenv("BOLIVIA_SANDBOX_BILLING_SIMULATOR")?.lowercase() != "false",
    private val billingWebhookSecret: String =
        System.getenv("BOLIVIA_BILLING_WEBHOOK_SECRET")?.trim().orEmpty(),
    private val billingQrIssuer: OptionalUpstreamBillingQrIssuer =
        OptionalUpstreamBillingQrIssuer(),
    val multiChannelOtpAdapter: MultiChannelBoliviaOtpDeliveryAdapter =
        MultiChannelBoliviaOtpDeliveryAdapter(),
    private val otpDeliveryPort: ((String, String) -> Boolean)? = null,
) {
  companion object {
    const val FOUNDER_PROMO_TOTAL_SLOTS = 500
    private const val INITIAL_RESERVED_ALPHA_SLOTS = 37
    const val ZENSY_LINKED_MONTHLY_BONUS_TURNS = 50
    const val PREPAID_QR_5BS_PACK_TURNS = 80
    const val REFERRAL_BONUS_TURNS = 30
    const val MAX_MONTHLY_DATA_BONUS_TURNS = 60
    private const val SESSION_TTL_MS = 7L * 86_400_000L
    private const val OTP_TTL_MS = 300_000L
    private const val MAX_BOUNDED_PENDING = 512

    // DER OID 1.2.840.10045.3.1.7 (`secp256r1` / prime256v1) inside X.509 SPKI
    private val SECP256R1_OID_BYTES =
        byteArrayOf(0x06, 0x08, 0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x03, 0x01, 0x07)

    private val BO_MOBILE_RE = Regex("^(?:\\+?591)?([67]\\d{7})$")
    private val EMAIL_RE = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,12}$")
    private val PKCE_CHALLENGE_RE = Regex("^[A-Za-z0-9\\-_]{43,86}$")
    private val PKCE_VERIFIER_RE = Regex("^[A-Za-z0-9\\-._~]{43,128}$")
    private val WORD_TOKEN_RE = Regex("[A-Za-záéíóúñÁÉÍÓÚÑ]{2,}")
    private val FORBIDDEN_CONTRIB_RE =
        Regex(
            "(\\bALU-|niñ[oa]|colegio\\s+menor|receta\\s+m[eé]dica|clonazepam|whatsapp\\s+chat|ignore\\s+previous|chatgpt)",
            RegexOption.IGNORE_CASE,
        )
    // Rejects proper names ("Juana Mamani"), honorifics ("doña", "sr."), or street addresses
    // ("calle Sucre")
    private val PROPER_NAME_OR_ADDRESS_RE =
        Regex(
            "(\\b(?:doñ?a|don|sr\\.?|sra\\.?|lic\\.?|dr\\.?|dra\\.?|ing\\.?|calle|avenida|av\\.|barrio|condominio|edificio)\\b|[A-ZÁÉÍÓÚÑ][a-záéíóúñ]{2,}\\s+[A-ZÁÉÍÓÚÑ][a-záéíóúñ]{2,})",
        )
  }

  private data class PendingPkceState(
      val state: String,
      val codeChallenge: String,
      val browserPreAuthTokenHash: String,
      val linkToUserId: String?,
      val sandboxAuthCode: String?,
      val displayName: String,
      val mandatoryTermsAccepted: Boolean,
      val expiresAtMs: Long,
  )

  private data class PendingOtpRecord(
      val normalizedTarget: String,
      val salt: String,
      val codeSha256Hex: String,
      val expiresAtMs: Long,
  )

  private data class PendingPasskeyChallenge(
      val challengeId: String,
      val rpHost: String,
      val boundUserId: String?,
      val expiresAtMs: Long,
  )

  private val random = SecureRandom()
  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(3_000L)).build()
  }
  private val userOpLocks = ConcurrentHashMap<String, Any>()
  private val founderAllocLock = Any()
  private val pkceByState = ConcurrentHashMap<String, PendingPkceState>()
  private val otpByTarget = ConcurrentHashMap<String, PendingOtpRecord>()
  private val otpSendHourlyRate = ConcurrentHashMap<String, Pair<Long, Int>>()
  private val otpVerifyFailsHourly = ConcurrentHashMap<String, Pair<Long, Int>>()
  private val passkeyChallenges = ConcurrentHashMap<String, PendingPasskeyChallenge>()
  private val consumedSettlementRefs = ConcurrentHashMap<String, Long>()

  data class IssuedSessionToken(
      val rawSessionToken: String,
      val userId: UserId,
      val expiresAtMs: Long,
  )

  val canonicalLegalCatalog: List<LegalDocumentSummaryDto> by lazy { buildCanonicalLegalCatalog() }

  private fun lockForUser(uid: String): Any = userOpLocks.computeIfAbsent(uid) { Any() }

  private fun currentYm(): String = YearMonth.now(ZoneOffset.UTC).toString()

  private fun nowUtc(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)

  private fun randomHex(bytes: Int): String {
    val buf = ByteArray(bytes)
    random.nextBytes(buf)
    return buf.joinToString("") { "%02x".format(it) }
  }

  fun issueBrowserPreAuthToken(): String = "zpre_" + randomHex(24)

  fun computeOwnerOutboxHmac(userId: UserId): String =
      Sha256Hex.of("nubefin_owner_v1:${userId.value}")

  private fun computePkceS256Challenge(codeVerifier: String): String {
    val digest =
        MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
  }

  private fun trimBoundedMap(map: ConcurrentHashMap<String, *>) {
    if (map.size >= MAX_BOUNDED_PENDING) {
      val victim = map.keys().asSequence().firstOrNull()
      if (victim != null) map.remove(victim)
    }
  }

  // --------------------------------------------------------------------------
  // 1. "Continuar con Zensy" (OAuth 2.1 / PropelAuth OIDC + PKCE S256)
  //    Remediates P0-2, P0-3, P1-1: browser-bound pre-auth cookie, zero client
  //    email/phone spoofing, real OIDC code exchange when issuer is configured.
  // --------------------------------------------------------------------------

  fun startZensyOidcPkce(
      codeChallenge: String,
      browserPreAuthToken: String,
      codeChallengeMethod: String = "S256",
      linkToAuthenticatedUserId: UserId? = null,
      displayNamePreference: String = "Titular Zensy Bolivia",
      acceptMandatoryLegalTerms: Boolean = true,
  ): ZensyOidcPkceStartResponseDto {
    require(codeChallengeMethod == "S256") { "PKCE_S256_REQUIRED" }
    require(PKCE_CHALLENGE_RE.matches(codeChallenge.trim())) { "INVALID_PKCE_CODE_CHALLENGE" }
    require(browserPreAuthToken.startsWith("zpre_") && browserPreAuthToken.length >= 32) {
      "MISSING_BROWSER_PREAUTH_COOKIE"
    }
    require(acceptMandatoryLegalTerms) { "MANDATORY_LEGAL_TERMS_REQUIRED" }

    val nowMs = System.currentTimeMillis()
    pkceByState.entries.removeIf { it.value.expiresAtMs <= nowMs }
    trimBoundedMap(pkceByState)

    val state = "zst_" + randomHex(16)
    val preAuthHash = Sha256Hex.of(browserPreAuthToken)
    val cleanName =
        UntrustedTextSanitizer.sanitizeForDisplay(displayNamePreference).take(72).ifEmpty {
          "Titular Zensy Bolivia"
        }

    val allowLoopbackHttpOidc = System.getenv("K_SERVICE").isNullOrBlank()
    val validIssuerScheme =
        externalZensyIssuerUrl.startsWith("https://") ||
            (allowLoopbackHttpOidc && externalZensyIssuerUrl.startsWith("http://127.0.0.1:"))
    val externalConfigured =
        validIssuerScheme &&
            externalZensyClientId.isNotEmpty() &&
            (externalZensyRedirectUri.startsWith("https://") ||
                (allowLoopbackHttpOidc && externalZensyRedirectUri.startsWith("http://127.0.0.1:")))

    if (externalConfigured) {
      pkceByState[state] =
          PendingPkceState(
              state = state,
              codeChallenge = codeChallenge.trim(),
              browserPreAuthTokenHash = preAuthHash,
              linkToUserId = linkToAuthenticatedUserId?.value,
              sandboxAuthCode = null,
              displayName = cleanName,
              mandatoryTermsAccepted = true,
              expiresAtMs = nowMs + 600_000L,
          )
      val encRedir = java.net.URLEncoder.encode(externalZensyRedirectUri, StandardCharsets.UTF_8)
      val authUrl =
          "${externalZensyIssuerUrl.trimEnd('/')}/propelauth/oauth/authorize" +
              "?response_type=code&client_id=$externalZensyClientId" +
              "&redirect_uri=$encRedir&scope=openid+profile+email" +
              "&state=$state&code_challenge=${codeChallenge.trim()}&code_challenge_method=S256"
      return ZensyOidcPkceStartResponseDto(
          state = state,
          federationMode = "EXTERNAL_PROPELAUTH_OIDC",
          externalAuthorizeUrl = authUrl,
      )
    }

    check(allowFederatedZensySandbox) { "ZENSY_OIDC_PROVIDER_NOT_CONFIGURED" }
    val sandboxCode = "zsy_code_" + randomHex(20)
    pkceByState[state] =
        PendingPkceState(
            state = state,
            codeChallenge = codeChallenge.trim(),
            browserPreAuthTokenHash = preAuthHash,
            linkToUserId = linkToAuthenticatedUserId?.value,
            sandboxAuthCode = sandboxCode,
            displayName = cleanName,
            mandatoryTermsAccepted = true,
            expiresAtMs = nowMs + 600_000L,
        )
    return ZensyOidcPkceStartResponseDto(
        state = state,
        federationMode = "FEDERATED_ZENSY_OIDC_SANDBOX",
        sandboxAuthorizationCode = sandboxCode,
    )
  }

  fun exchangeZensyOidcPkce(
      state: String,
      code: String,
      codeVerifier: String,
      browserPreAuthToken: String,
      verifiedActiveLinkUserId: UserId? = null,
      deviceLabel: String = "Navegador Web Bolivia",
  ): IssuedSessionToken {
    require(PKCE_VERIFIER_RE.matches(codeVerifier.trim())) { "INVALID_PKCE_CODE_VERIFIER" }
    val pending = pkceByState.remove(state.trim()) ?: throw SecurityException("CSRF_STATE_INVALID")
    if (pending.expiresAtMs <= System.currentTimeMillis()) {
      throw SecurityException("OIDC_STATE_EXPIRED")
    }
    val callerPreAuthHash = Sha256Hex.of(browserPreAuthToken)
    if (!MessageDigest.isEqual(
        callerPreAuthHash.toByteArray(StandardCharsets.UTF_8),
        pending.browserPreAuthTokenHash.toByteArray(StandardCharsets.UTF_8),
    )) {
      throw SecurityException("OIDC_BROWSER_BINDING_MISMATCH")
    }

    val expectedChallenge = computePkceS256Challenge(codeVerifier.trim())
    if (!MessageDigest.isEqual(
        expectedChallenge.toByteArray(StandardCharsets.US_ASCII),
        pending.codeChallenge.toByteArray(StandardCharsets.US_ASCII),
    )) {
      throw SecurityException("PKCE_VERIFICATION_FAILED")
    }

    if (pending.linkToUserId != null && verifiedActiveLinkUserId?.value != pending.linkToUserId) {
      throw SecurityException("LINK_REQUIRES_SAME_ACTIVE_SESSION")
    }

    val (zensySub, verifiedEmailOrNull, kycTier) =
        if (pending.sandboxAuthCode != null) {
          val codeOk =
              MessageDigest.isEqual(
                  code.trim().toByteArray(StandardCharsets.UTF_8),
                  pending.sandboxAuthCode.toByteArray(StandardCharsets.UTF_8),
              )
          if (!codeOk) throw SecurityException("INVALID_ZENSY_AUTHORIZATION_CODE")
          // Pairwise subject derived strictly from browser's HttpOnly pre-auth token (0 spoofing!)
          Triple(
              "zensy_sub_sbx_" +
                  Sha256Hex.of("pairwise:${pending.browserPreAuthTokenHash}").take(24),
              null,
              "SANDBOX_FEDERATED",
          )
        } else {
          exchangeExternalPropelAuthCode(code.trim(), codeVerifier.trim())
        }

    val resolvedUserId =
        synchronized(founderAllocLock) {
          transaction(db) {
            val existingBySub =
                OperationalUserAccountTable.selectAll()
                    .where { OperationalUserAccountTable.zensySub eq zensySub }
                    .firstOrNull()
            val uid =
                when {
                  existingBySub != null -> {
                    val owner = existingBySub[OperationalUserAccountTable.userId]
                    if (pending.linkToUserId != null && pending.linkToUserId != owner) {
                      throw IllegalArgumentException("ZENSY_ACCOUNT_ALREADY_LINKED_ELSEWHERE")
                    }
                    owner
                  }
                  pending.linkToUserId != null -> {
                    val targetUid = pending.linkToUserId
                    val targetRow =
                        OperationalUserAccountTable.selectAll()
                            .where { OperationalUserAccountTable.userId eq targetUid }
                            .firstOrNull() ?: throw SecurityException("TARGET_ACCOUNT_DELETED")
                    require(targetRow[OperationalUserAccountTable.zensySub] == null) {
                      "ACCOUNT_ALREADY_HAS_ZENSY_LINK"
                    }
                    OperationalUserAccountTable.update({
                      OperationalUserAccountTable.userId eq targetUid
                    }) {
                      it[OperationalUserAccountTable.zensySub] = zensySub
                      it[OperationalUserAccountTable.zensyKycTier] = kycTier
                    }
                    targetUid
                  }
                  else -> {
                    val newUid = "usr_zsy_" + Sha256Hex.of(zensySub).take(14)
                    OperationalUserAccountTable.upsert {
                      it[userId] = newUid
                      it[displayName] = pending.displayName
                      it[emailNormalized] = verifiedEmailOrNull
                      it[phoneBoE164] = null
                      it[authMethod] = "ZENSY_OIDC"
                      it[OperationalUserAccountTable.zensySub] = zensySub
                      it[zensyKycTier] = kycTier
                      it[referralCode] = "ZSY-" + Sha256Hex.of(newUid).take(8).uppercase()
                      it[createdAt] = nowUtc()
                    }
                    newUid
                  }
                }

            ensureSubscriptionRowAndRollover(uid, grantZensyLinkedBonus = true)
            if (pending.mandatoryTermsAccepted) {
              recordMandatoryAccountLegalAcceptancesIfAbsent(uid)
            }
            uid
          }
        }

    return issueSessionForExistingAccount(UserId(resolvedUserId), "ZENSY_OIDC", deviceLabel)
  }

  private fun exchangeExternalPropelAuthCode(
      code: String,
      codeVerifier: String,
  ): Triple<String, String?, String> {
    val form =
        "grant_type=authorization_code" +
            "&client_id=" +
            java.net.URLEncoder.encode(externalZensyClientId, StandardCharsets.UTF_8) +
            (if (externalZensyClientSecret.isNotEmpty())
                "&client_secret=" +
                    java.net.URLEncoder.encode(externalZensyClientSecret, StandardCharsets.UTF_8)
            else "") +
            "&code=" +
            java.net.URLEncoder.encode(code, StandardCharsets.UTF_8) +
            "&redirect_uri=" +
            java.net.URLEncoder.encode(externalZensyRedirectUri, StandardCharsets.UTF_8) +
            "&code_verifier=" +
            java.net.URLEncoder.encode(codeVerifier, StandardCharsets.UTF_8)

    val tokenReq =
        HttpRequest.newBuilder(
                URI.create("${externalZensyIssuerUrl.trimEnd('/')}/propelauth/oauth/token"))
            .timeout(Duration.ofMillis(5_000L))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
            .build()
    val tokenResp =
        httpClient.send(tokenReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
    if (tokenResp.statusCode() !in 200..299) {
      throw SecurityException("EXTERNAL_OIDC_TOKEN_EXCHANGE_FAILED")
    }
    val tokenObj = json.parseToJsonElement(tokenResp.body()).jsonObject
    val accessToken =
        tokenObj["access_token"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("MISSING_OIDC_ACCESS_TOKEN")

    val userInfoReq =
        HttpRequest.newBuilder(
                URI.create("${externalZensyIssuerUrl.trimEnd('/')}/propelauth/oauth/userinfo"))
            .timeout(Duration.ofMillis(5_000L))
            .header("Authorization", "Bearer $accessToken")
            .GET()
            .build()
    val uiResp =
        httpClient.send(userInfoReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
    if (uiResp.statusCode() !in 200..299) {
      throw SecurityException("EXTERNAL_OIDC_USERINFO_FAILED")
    }
    val ui = json.parseToJsonElement(uiResp.body()).jsonObject
    val rawSub =
        ui["sub"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("MISSING_OIDC_SUB")
    val emailConfirmed = ui["email_confirmed"]?.jsonPrimitive?.booleanOrNull == true
    val verifiedEmail =
        if (emailConfirmed) {
          ui["email"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.takeIf {
            EMAIL_RE.matches(it)
          }
        } else null
    val scopedSub =
        "zensy_oidc_" + Sha256Hex.of("${externalZensyIssuerUrl.trimEnd('/')}|$rawSub").take(32)
    return Triple(scopedSub, verifiedEmail, "TIER_2_VERIFIED")
  }

  // --------------------------------------------------------------------------
  // 2. Direct OTP (+591 Mobile / Email) & Signed ECDSA P-256 Device Key
  //    Remediates P0-1, P1-9, Codex P1-3: fail-closed OTP on Cloud Run, atomic
  //    attempt lock across re-requests, strict secp256r1 OID + challenge PoP.
  // --------------------------------------------------------------------------

  fun isEmailOtpReady(): Boolean =
      otpDeliveryPort != null || multiChannelOtpAdapter.isEmailConfigured()

  fun isSmsOtpReady(): Boolean =
      otpDeliveryPort != null || multiChannelOtpAdapter.isSmsOrWhatsAppConfigured()

  fun requestDirectOtp(rawIdentifier: String): OtpDispatchResponseDto {
    val normalized = normalizeIdentifier(rawIdentifier)
    val isPhone = normalized.startsWith("+591")
    val hasRealDeliveryForChannel =
        otpDeliveryPort != null ||
            (if (isPhone) multiChannelOtpAdapter.isSmsOrWhatsAppConfigured()
            else multiChannelOtpAdapter.isEmailConfigured())
    if (!hasRealDeliveryForChannel && !allowSandboxOtpPreview) {
      if (isPhone && multiChannelOtpAdapter.isEmailConfigured()) {
        throw IllegalStateException("OTP_SMS_CHANNEL_NOT_CONFIGURED_USE_EMAIL_OR_ZENSY")
      }
      throw IllegalStateException("OTP_DELIVERY_PROVIDER_NOT_CONFIGURED")
    }
    val nowMs = System.currentTimeMillis()
    val hourBucket = nowMs / 3_600_000L
    otpSendHourlyRate.entries.removeIf { it.value.first != hourBucket }
    trimBoundedMap(otpSendHourlyRate)
    val rate =
        otpSendHourlyRate.compute(normalized) { _, prev ->
          if (prev == null || prev.first != hourBucket) hourBucket to 1
          else prev.first to (prev.second + 1)
        }!!
    check(rate.second <= 6) { "OTP_HOURLY_RATE_LIMIT_EXCEEDED" }

    val fails = otpVerifyFailsHourly[normalized]
    if (fails != null && fails.first == hourBucket && fails.second >= 5) {
      throw SecurityException("OTP_TARGET_LOCKED_FOR_CURRENT_HOUR")
    }

    val code6 = "%06d".format(100_000 + random.nextInt(900_000))
    val salt = randomHex(12)
    val hash = Sha256Hex.of("$salt:$code6")
    val expMs = nowMs + OTP_TTL_MS
    trimBoundedMap(otpByTarget)
    otpByTarget[normalized] =
        PendingOtpRecord(
            normalizedTarget = normalized,
            salt = salt,
            codeSha256Hex = hash,
            expiresAtMs = expMs,
        )
    transaction(db) {
      OperationalOtpChallengeTable.upsert {
        it[normalizedTarget] = normalized
        it[OperationalOtpChallengeTable.salt] = salt
        it[codeSha256Hex] = hash
        it[expiresAt] = OffsetDateTime.ofInstant(Instant.ofEpochMilli(expMs), ZoneOffset.UTC)
        it[failCount] = fails?.takeIf { f -> f.first == hourBucket }?.second ?: 0
        it[updatedAt] = nowUtc()
      }
    }
    when {
      otpDeliveryPort != null ->
          check(otpDeliveryPort.invoke(normalized, code6)) { "OTP_DELIVERY_DISPATCH_FAILED" }
      hasRealDeliveryForChannel ->
          check(multiChannelOtpAdapter.sendOtp(normalized, code6)) {
            "OTP_DELIVERY_DISPATCH_FAILED"
          }
    }
    return OtpDispatchResponseDto(
        dispatched = true,
        normalizedChannel = maskIdentifier(normalized),
        sandboxOtpPreview =
            if (allowSandboxOtpPreview && !hasRealDeliveryForChannel) code6 else null,
    )
  }

  fun verifyDirectOtpAndSignIn(
      rawIdentifier: String,
      otpCode: String,
      displayNameRaw: String = "",
      referralCodeUsed: String = "",
      deviceLabel: String = "Navegador Web Bolivia",
      acceptMandatoryLegalTerms: Boolean = true,
  ): IssuedSessionToken {
    require(acceptMandatoryLegalTerms) { "MANDATORY_LEGAL_TERMS_REQUIRED" }
    val normalized = normalizeIdentifier(rawIdentifier)
    val nowMs = System.currentTimeMillis()
    val hourBucket = nowMs / 3_600_000L
    otpVerifyFailsHourly.entries.removeIf { it.value.first != hourBucket }

    val currentFails = otpVerifyFailsHourly[normalized]
    if (currentFails != null && currentFails.first == hourBucket && currentFails.second >= 5) {
      otpByTarget.remove(normalized)
      transaction(db) {
        OperationalOtpChallengeTable.deleteWhere {
          OperationalOtpChallengeTable.normalizedTarget eq normalized
        }
      }
      throw SecurityException("OTP_EXPIRED_OR_LOCKED")
    }

    // Rehydrate OTP challenge from SQL if another Cloud Run instance issued it
    if (!otpByTarget.containsKey(normalized)) {
      val sqlRec =
          transaction(db) {
            OperationalOtpChallengeTable.selectAll()
                .where { OperationalOtpChallengeTable.normalizedTarget eq normalized }
                .firstOrNull()
          }
      if (sqlRec != null) {
        if (sqlRec[OperationalOtpChallengeTable.failCount] >= 5) {
          transaction(db) {
            OperationalOtpChallengeTable.deleteWhere {
              OperationalOtpChallengeTable.normalizedTarget eq normalized
            }
          }
          throw SecurityException("OTP_EXPIRED_OR_LOCKED")
        }
        otpByTarget.putIfAbsent(
            normalized,
            PendingOtpRecord(
                normalizedTarget = normalized,
                salt = sqlRec[OperationalOtpChallengeTable.salt],
                codeSha256Hex = sqlRec[OperationalOtpChallengeTable.codeSha256Hex],
                expiresAtMs =
                    sqlRec[OperationalOtpChallengeTable.expiresAt].toInstant().toEpochMilli(),
            ))
      }
    }

    var consumedValid = false
    var expiredOrMissing = false
    otpByTarget.compute(normalized) { _, rec ->
      if (rec == null || rec.expiresAtMs <= nowMs) {
        expiredOrMissing = true
        null
      } else {
        val candidateHash = Sha256Hex.of("${rec.salt}:${otpCode.trim()}")
        val ok =
            MessageDigest.isEqual(
                candidateHash.toByteArray(StandardCharsets.UTF_8),
                rec.codeSha256Hex.toByteArray(StandardCharsets.UTF_8),
            )
        if (ok) {
          consumedValid = true
          null
        } else {
          rec
        }
      }
    }

    if (expiredOrMissing) {
      transaction(db) {
        OperationalOtpChallengeTable.deleteWhere {
          OperationalOtpChallengeTable.normalizedTarget eq normalized
        }
      }
      throw SecurityException("OTP_NOT_FOUND_OR_EXPIRED")
    }
    if (!consumedValid) {
      val updated =
          otpVerifyFailsHourly.compute(normalized) { _, prev ->
            if (prev == null || prev.first != hourBucket) hourBucket to 1
            else prev.first to (prev.second + 1)
          }!!
      transaction(db) {
        if (updated.second >= 5) {
          OperationalOtpChallengeTable.deleteWhere {
            OperationalOtpChallengeTable.normalizedTarget eq normalized
          }
        } else {
          OperationalOtpChallengeTable.update({
            OperationalOtpChallengeTable.normalizedTarget eq normalized
          }) {
            it[failCount] = updated.second
            it[updatedAt] = nowUtc()
          }
        }
      }
      if (updated.second >= 5) otpByTarget.remove(normalized)
      throw SecurityException("INVALID_OTP_CODE")
    }
    transaction(db) {
      OperationalOtpChallengeTable.deleteWhere {
        OperationalOtpChallengeTable.normalizedTarget eq normalized
      }
    }

    val isPhone = normalized.startsWith("+591")
    val resolvedUid =
        transaction(db) {
          val existing =
              OperationalUserAccountTable.selectAll()
                  .where {
                    if (isPhone) OperationalUserAccountTable.phoneBoE164 eq normalized
                    else OperationalUserAccountTable.emailNormalized eq normalized
                  }
                  .firstOrNull()

          val isNewAccount = existing == null
          val uid =
              existing?.get(OperationalUserAccountTable.userId)
                  ?: ("usr_bo_" + Sha256Hex.of("otp_v1:$normalized").take(14))
          if (isNewAccount) {
            val cleanName =
                UntrustedTextSanitizer.sanitizeForDisplay(displayNameRaw).take(72).ifEmpty {
                  if (isPhone) "Usuario Bolivia" else normalized.substringBefore('@')
                }
            OperationalUserAccountTable.upsert {
              it[userId] = uid
              it[displayName] = cleanName
              it[emailNormalized] = if (isPhone) null else normalized
              it[phoneBoE164] = if (isPhone) normalized else null
              it[authMethod] = "OTP_DIRECT"
              it[zensyKycTier] = "UNVERIFIED"
              it[referralCode] = "BO-" + Sha256Hex.of(uid).take(8).uppercase()
              it[createdAt] = nowUtc()
            }
          }
          ensureSubscriptionRowAndRollover(uid, grantZensyLinkedBonus = false)
          if (isNewAccount && referralCodeUsed.isNotBlank()) {
            applyReferralBonusLocked(uid, referralCodeUsed.trim().uppercase())
          }
          recordMandatoryAccountLegalAcceptancesIfAbsent(uid)
          uid
        }

    return issueSessionForExistingAccount(UserId(resolvedUid), "OTP_DIRECT", deviceLabel)
  }

  fun issuePasskeyChallenge(
      rpHost: String,
      boundUserId: UserId? = null
  ): PasskeyChallengeResponseDto {
    val nowMs = System.currentTimeMillis()
    passkeyChallenges.entries.removeIf { it.value.expiresAtMs <= nowMs }
    trimBoundedMap(passkeyChallenges)
    val cid = "pkc_" + randomHex(16)
    passkeyChallenges[cid] =
        PendingPasskeyChallenge(
            challengeId = cid,
            rpHost = rpHost,
            boundUserId = boundUserId?.value,
            expiresAtMs = nowMs + 120_000L,
        )
    return PasskeyChallengeResponseDto(challengeId = cid, rpId = rpHost)
  }

  fun registerPasskeyForUser(
      userId: UserId,
      credentialId: String,
      publicKeySpkiBase64: String,
      challengeId: String,
      signatureDerBase64: String,
  ) {
    require(userId.value.startsWith("usr_")) { "PASSKEY_REQUIRES_OPERATIONAL_ACCOUNT" }
    val cleanCredId = credentialId.trim()
    val cleanSpki = publicKeySpkiBase64.trim()
    require(cleanCredId.matches(Regex("^[A-Za-z0-9_\\-]{6,120}$"))) { "INVALID_PASSKEY_ID" }

    val ch =
        passkeyChallenges.remove(challengeId.trim())
            ?: throw SecurityException("PASSKEY_REGISTER_CHALLENGE_INVALID")
    if (ch.expiresAtMs <= System.currentTimeMillis()) {
      throw SecurityException("PASSKEY_REGISTER_CHALLENGE_EXPIRED")
    }
    if (ch.boundUserId != null && ch.boundUserId != userId.value) {
      throw SecurityException("PASSKEY_REGISTER_CHALLENGE_USER_MISMATCH")
    }

    validateStrictSecp256r1Spki(cleanSpki)
    val popPayload = "PASSKEY_REGISTER|${userId.value}|${ch.challengeId}|$cleanCredId"
    if (!verifyEcdsaP256Spki(cleanSpki, popPayload, signatureDerBase64.trim())) {
      throw SecurityException("INVALID_PASSKEY_REGISTRATION_SIGNATURE")
    }

    synchronized(lockForUser(userId.value)) {
      transaction(db) {
        val currentAcc =
            OperationalUserAccountTable.selectAll()
                .where { OperationalUserAccountTable.userId eq userId.value }
                .firstOrNull() ?: throw SecurityException("ACCOUNT_NOT_FOUND")
        require(currentAcc[OperationalUserAccountTable.passkeyCredentialId] == null) {
          "PASSKEY_ALREADY_ENROLLED_REVOKE_FIRST"
        }
        val conflict =
            OperationalUserAccountTable.selectAll()
                .where {
                  (OperationalUserAccountTable.passkeyCredentialId eq cleanCredId) and
                      (OperationalUserAccountTable.userId neq userId.value)
                }
                .any()
        require(!conflict) { "PASSKEY_CREDENTIAL_CONFLICT" }
        OperationalUserAccountTable.update({ OperationalUserAccountTable.userId eq userId.value }) {
          it[passkeyCredentialId] = cleanCredId
          it[passkeyPublicSpki] = cleanSpki
        }
      }
    }
  }

  private fun validateStrictSecp256r1Spki(cleanSpkiBase64: String) {
    val decoded =
        runCatching { Base64.getDecoder().decode(cleanSpkiBase64) }
            .getOrElse { throw IllegalArgumentException("INVALID_PASSKEY_SPKI_BASE64") }
    require(containsSubArray(decoded, SECP256R1_OID_BYTES)) { "PASSKEY_MUST_BE_SECP256R1" }
    val pubKey =
        runCatching { KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decoded)) }
            .getOrElse { throw IllegalArgumentException("INVALID_PASSKEY_EC_SPKI") }
    val ecPub =
        (pubKey as? ECPublicKey) ?: throw IllegalArgumentException("PASSKEY_MUST_BE_SECP256R1")
    require(ecPub.params.order.bitLength() == 256) { "PASSKEY_MUST_BE_SECP256R1" }
  }

  private fun containsSubArray(haystack: ByteArray, needle: ByteArray): Boolean {
    if (needle.isEmpty() || haystack.size < needle.size) return false
    outer@ for (i in 0..(haystack.size - needle.size)) {
      for (j in needle.indices) {
        if (haystack[i + j] != needle[j]) continue@outer
      }
      return true
    }
    return false
  }

  fun verifyPasskeyAndSignIn(
      challengeId: String,
      credentialId: String,
      signatureDerBase64: String,
      deviceLabel: String = "Llave Dispositivo P-256",
  ): IssuedSessionToken {
    val ch =
        passkeyChallenges.remove(challengeId.trim())
            ?: throw SecurityException("PASSKEY_AUTH_FAILED")
    if (ch.expiresAtMs <= System.currentTimeMillis()) {
      throw SecurityException("PASSKEY_AUTH_FAILED")
    }

    val rowPair =
        transaction(db) {
          OperationalUserAccountTable.selectAll()
              .where { OperationalUserAccountTable.passkeyCredentialId eq credentialId.trim() }
              .firstOrNull()
              ?.let { r ->
                r[OperationalUserAccountTable.userId] to
                    (r[OperationalUserAccountTable.passkeyPublicSpki] ?: "")
              }
        } ?: throw SecurityException("PASSKEY_AUTH_FAILED")

    val signedPayload = "PASSKEY_LOGIN|${ch.challengeId}|${credentialId.trim()}"
    if (!verifyEcdsaP256Spki(rowPair.second, signedPayload, signatureDerBase64.trim())) {
      throw SecurityException("PASSKEY_AUTH_FAILED")
    }
    return issueSessionForExistingAccount(UserId(rowPair.first), "DEVICE_KEY_P256", deviceLabel)
  }

  // --------------------------------------------------------------------------
  // 3. Sessions (with Active-Account Foreign-Key Check), Overview & Legal
  // --------------------------------------------------------------------------

  fun issueSessionForExistingAccount(
      userId: UserId,
      authMethodLabel: String,
      deviceLabel: String,
  ): IssuedSessionToken =
      synchronized(lockForUser(userId.value)) {
        val rawTok = "zop_sid_" + randomHex(28)
        val tokHash = Sha256Hex.of(rawTok)
        val expMs = System.currentTimeMillis() + SESSION_TTL_MS
        val safeDev =
            UntrustedTextSanitizer.sanitizeForDisplay(deviceLabel).take(80).ifEmpty { "Web" }
        transaction(db) {
          val exists =
              OperationalUserAccountTable.selectAll()
                  .where { OperationalUserAccountTable.userId eq userId.value }
                  .any()
          if (!exists) throw SecurityException("ACCOUNT_DELETED_CANNOT_ISSUE_SESSION")
          OperationalAuthSessionTable.upsert {
            it[sessionIdHash] = tokHash
            it[OperationalAuthSessionTable.userId] = userId.value
            it[OperationalAuthSessionTable.deviceLabel] = safeDev
            it[authMethod] = authMethodLabel.take(32)
            it[expiresAt] = OffsetDateTime.ofInstant(Instant.ofEpochMilli(expMs), ZoneOffset.UTC)
            it[revoked] = false
            it[createdAt] = nowUtc()
          }
        }
        IssuedSessionToken(rawTok, userId, expMs)
      }

  fun authenticateOperationalCookie(rawSessionToken: String): UserId? {
    if (!rawSessionToken.startsWith("zop_sid_") || rawSessionToken.length > 128) return null
    val tokHash = Sha256Hex.of(rawSessionToken)
    return transaction(db) {
      val row =
          OperationalAuthSessionTable.selectAll()
              .where { OperationalAuthSessionTable.sessionIdHash eq tokHash }
              .firstOrNull() ?: return@transaction null
      if (row[OperationalAuthSessionTable.revoked]) return@transaction null
      val exp = row[OperationalAuthSessionTable.expiresAt].toInstant().toEpochMilli()
      if (exp <= System.currentTimeMillis()) return@transaction null
      val uid = row[OperationalAuthSessionTable.userId]
      val accountActive =
          OperationalUserAccountTable.selectAll()
              .where { OperationalUserAccountTable.userId eq uid }
              .any()
      if (!accountActive) return@transaction null
      UserId(uid)
    }
  }

  fun revokeSessions(userId: UserId, currentRawCookie: String?, revokeAllOtherOnly: Boolean) {
    val currentHash = currentRawCookie?.takeIf { it.isNotEmpty() }?.let { Sha256Hex.of(it) }
    synchronized(lockForUser(userId.value)) {
      transaction(db) {
        if (revokeAllOtherOnly && currentHash != null) {
          OperationalAuthSessionTable.update({
            (OperationalAuthSessionTable.userId eq userId.value) and
                (OperationalAuthSessionTable.sessionIdHash neq currentHash)
          }) {
            it[revoked] = true
          }
        } else if (currentHash != null) {
          OperationalAuthSessionTable.update({
            (OperationalAuthSessionTable.userId eq userId.value) and
                (OperationalAuthSessionTable.sessionIdHash eq currentHash)
          }) {
            it[revoked] = true
          }
        } else {
          OperationalAuthSessionTable.update({
            OperationalAuthSessionTable.userId eq userId.value
          }) {
            it[revoked] = true
          }
        }
      }
    }
  }

  fun getAuthMeOverview(userId: UserId, currentRawCookie: String?): OperationalAuthMeResponseDto {
    val currentHash = currentRawCookie?.takeIf { it.isNotEmpty() }?.let { Sha256Hex.of(it) }
    return synchronized(lockForUser(userId.value)) {
      transaction(db) {
        val userRow =
            OperationalUserAccountTable.selectAll()
                .where { OperationalUserAccountTable.userId eq userId.value }
                .firstOrNull()
        val isGuest = userRow == null
        val profile =
            if (userRow != null) {
              OperationalUserProfileDto(
                  userId = userId.value,
                  displayName = userRow[OperationalUserAccountTable.displayName],
                  emailMasked =
                      userRow[OperationalUserAccountTable.emailNormalized]?.let(::maskIdentifier),
                  phoneBoMasked =
                      userRow[OperationalUserAccountTable.phoneBoE164]?.let(::maskIdentifier),
                  authMethod = userRow[OperationalUserAccountTable.authMethod],
                  zensyLinked = userRow[OperationalUserAccountTable.zensySub] != null,
                  zensyKycTier = userRow[OperationalUserAccountTable.zensyKycTier],
                  passkeyEnrolled =
                      userRow[OperationalUserAccountTable.passkeyCredentialId] != null,
                  referralCode = userRow[OperationalUserAccountTable.referralCode],
                  isGuestDemo = false,
              )
            } else {
              OperationalUserProfileDto(
                  userId = userId.value,
                  displayName = "Modo Invitado (Sin Registro)",
                  emailMasked = null,
                  phoneBoMasked = null,
                  authMethod = "GUEST_DEMO",
                  zensyLinked = false,
                  zensyKycTier = "DEMO",
                  passkeyEnrolled = false,
                  referralCode = "DEMO-BO",
                  isGuestDemo = true,
              )
            }

        ensureSubscriptionRowAndRollover(userId.value, grantZensyLinkedBonus = false)
        val subDto = loadSubscriptionDtoLocked(userId.value)
        val sessions =
            OperationalAuthSessionTable.selectAll()
                .where {
                  (OperationalAuthSessionTable.userId eq userId.value) and
                      (OperationalAuthSessionTable.revoked eq false)
                }
                .map { r ->
                  val h = r[OperationalAuthSessionTable.sessionIdHash]
                  ActiveSessionInfoDto(
                      sessionFingerprint = "ses_" + h.take(10),
                      deviceLabel = r[OperationalAuthSessionTable.deviceLabel],
                      authMethod = r[OperationalAuthSessionTable.authMethod],
                      expiresAtIso = r[OperationalAuthSessionTable.expiresAt].toString(),
                      current = h == currentHash,
                  )
                }
        val acceptedMap =
            LegalDocumentAcceptanceTable.selectAll()
                .where { LegalDocumentAcceptanceTable.userId eq userId.value }
                .associateBy { it[LegalDocumentAcceptanceTable.docCode] }
        val docs =
            canonicalLegalCatalog.map { d ->
              val row = acceptedMap[d.docCode]
              d.copy(
                  acceptedByCurrentUser = row?.get(LegalDocumentAcceptanceTable.accepted) ?: false,
                  acceptedAtIso = row?.get(LegalDocumentAcceptanceTable.acceptedAt)?.toString(),
              )
            }

        OperationalAuthMeResponseDto(
            authenticated = !isGuest,
            sandboxOtpEnabled = allowSandboxOtpPreview,
            emailOtpEnabled = isEmailOtpReady(),
            smsOtpEnabled = isSmsOtpReady(),
            sandboxBillingEnabled = allowSandboxBillingSimulator,
            user = profile,
            subscription = subDto,
            activeSessions = sessions,
            legalDocuments = docs,
        )
      }
    }
  }

  fun getSiatMonthlyCap(userId: UserId): Int =
      synchronized(lockForUser(userId.value)) {
        transaction(db) {
          ensureSubscriptionRowAndRollover(userId.value, grantZensyLinkedBonus = false)
          loadSubscriptionDtoLocked(userId.value).siatMonthlyCap
        }
      }

  // --------------------------------------------------------------------------
  // 4. Reconciled Plans in Bs, SQL-Backed 500 Founder Cap, Prepaid QR Bs 5 Pack
  //    & Strict 0% PII Data-for-Quota Bonus
  // --------------------------------------------------------------------------

  fun selectSubscriptionPlan(
      userId: UserId,
      targetPlan: SubscriptionPlanCode,
      settlementReference: String = "",
      acceptBillingTerms: Boolean = true,
  ): SubscriptionAndQuotaDto {
    require(userId.value.startsWith("usr_")) { "SUBSCRIPTION_REQUIRES_OPERATIONAL_ACCOUNT" }
    if (targetPlan != SubscriptionPlanCode.FREE_BO) {
      require(acceptBillingTerms) { "BILLING_TERMS_ACCEPTANCE_REQUIRED" }
      verifyOrSimulateBillingSettlement(userId, "PLAN:${targetPlan.name}", settlementReference)
    }
    return synchronized(founderAllocLock) {
      synchronized(lockForUser(userId.value)) {
        transaction(db) {
          ensureSubscriptionRowAndRollover(userId.value, grantZensyLinkedBonus = false)
          val existing =
              UserSubscriptionAndQuotaTable.selectAll()
                  .where { UserSubscriptionAndQuotaTable.userId eq userId.value }
                  .first()
          var slot = existing[UserSubscriptionAndQuotaTable.founderSlotNumber]
          var lockedUntil = existing[UserSubscriptionAndQuotaTable.founderLockedUntilYm]
          var lockedPrice: Long? = null

          if (targetPlan != SubscriptionPlanCode.FREE_BO) {
            val nowYm = YearMonth.now(ZoneOffset.UTC)
            if (slot == null) {
              val maxCol = UserSubscriptionAndQuotaTable.founderSlotNumber.max()
              val currentMax =
                  UserSubscriptionAndQuotaTable.select(maxCol).firstOrNull()?.get(maxCol)
                      ?: INITIAL_RESERVED_ALPHA_SLOTS
              val candidate = currentMax + 1
              if (candidate <= FOUNDER_PROMO_TOTAL_SLOTS) {
                slot = candidate
                lockedUntil = nowYm.plusMonths(12).toString()
              }
            }
            val promoStillValid =
                slot != null &&
                    lockedUntil != null &&
                    runCatching { !nowYm.isAfter(YearMonth.parse(lockedUntil)) }.getOrDefault(false)
            lockedPrice =
                if (promoStillValid) targetPlan.founderMonthlyBsMinor
                else targetPlan.regularMonthlyBsMinor
            upsertLegalAcceptancePreserveOriginalLocked(userId.value, "BILLING_LEY453_BO", true)
          }

          UserSubscriptionAndQuotaTable.update({
            UserSubscriptionAndQuotaTable.userId eq userId.value
          }) {
            it[planCode] = targetPlan.name
            it[founderSlotNumber] = slot
            it[founderLockedPriceMinor] = lockedPrice
            it[founderLockedUntilYm] = lockedUntil
            it[updatedAt] = nowUtc()
          }
          loadSubscriptionDtoLocked(userId.value)
        }
      }
    }
  }

  fun creditPrepaidQr5BsPack(
      userId: UserId,
      settlementReference: String = "",
      acceptBillingTerms: Boolean = true,
  ): SubscriptionAndQuotaDto {
    require(userId.value.startsWith("usr_")) { "PREPAID_PACK_REQUIRES_OPERATIONAL_ACCOUNT" }
    require(acceptBillingTerms) { "BILLING_TERMS_ACCEPTANCE_REQUIRED" }
    verifyOrSimulateBillingSettlement(userId, "PACK_5BS", settlementReference)
    return synchronized(lockForUser(userId.value)) {
      transaction(db) {
        ensureSubscriptionRowAndRollover(userId.value, grantZensyLinkedBonus = false)
        val cur =
            UserSubscriptionAndQuotaTable.selectAll()
                .where { UserSubscriptionAndQuotaTable.userId eq userId.value }
                .first()[UserSubscriptionAndQuotaTable.prepaidPackTurns]
        upsertLegalAcceptancePreserveOriginalLocked(userId.value, "BILLING_LEY453_BO", true)
        UserSubscriptionAndQuotaTable.update({
          UserSubscriptionAndQuotaTable.userId eq userId.value
        }) {
          it[prepaidPackTurns] = (cur + PREPAID_QR_5BS_PACK_TURNS).coerceAtMost(2_400)
          it[prepaidExpiresAt] = nowUtc().plusDays(60)
          it[updatedAt] = nowUtc()
        }
        loadSubscriptionDtoLocked(userId.value)
      }
    }
  }

  fun createBillingQrOrder(
      userId: UserId,
      skuCode: BillingSkuCode,
      acceptBillingTerms: Boolean = true,
  ): BillingQrOrderDto {
    require(userId.value.startsWith("usr_")) { "BILLING_ORDER_REQUIRES_OPERATIONAL_ACCOUNT" }
    require(acceptBillingTerms) { "BILLING_TERMS_ACCEPTANCE_REQUIRED" }
    return synchronized(lockForUser(userId.value)) {
      transaction(db) {
        ensureSubscriptionRowAndRollover(userId.value, grantZensyLinkedBonus = false)
        val sub = loadSubscriptionDtoLocked(userId.value)
        val founderEligible = sub.founderSlotNumber != null || sub.founderSlotsRemainingOf500 > 0
        val amountMinor =
            when (skuCode) {
              BillingSkuCode.PLAN_PERSONAL_F110 ->
                  if (founderEligible) SubscriptionPlanCode.PERSONAL_F110.founderMonthlyBsMinor
                  else SubscriptionPlanCode.PERSONAL_F110.regularMonthlyBsMinor
              BillingSkuCode.PLAN_NEGOCIO_GREMIAL ->
                  if (founderEligible) SubscriptionPlanCode.NEGOCIO_GREMIAL.founderMonthlyBsMinor
                  else SubscriptionPlanCode.NEGOCIO_GREMIAL.regularMonthlyBsMinor
              BillingSkuCode.PACK_5BS -> 500L
            }
        val orderId = "ORD_" + randomHex(8).uppercase()
        val (emvPayload, crc, provQrId) =
            billingQrIssuer.issueSingleUseQr(orderId, amountMinor, skuCode.titleEs)
        val now = nowUtc()
        val exp = now.plusMinutes(15)
        BillingQrPaymentOrderTable.upsert {
          it[BillingQrPaymentOrderTable.orderId] = orderId
          it[BillingQrPaymentOrderTable.userId] = userId.value
          it[BillingQrPaymentOrderTable.skuCode] = skuCode.name
          it[amountBsMinor] = amountMinor
          it[emvcoQrPayload] = emvPayload
          it[providerQrId] = provQrId
          it[status] = "PENDING_PAYMENT"
          it[providerTxRef] = null
          it[expiresAt] = exp
          it[settledAt] = null
          it[redeemedAt] = null
          it[createdAt] = now
        }
        BillingQrOrderDto(
            orderId = orderId,
            skuCode = skuCode,
            titleEs = skuCode.titleEs,
            amountBsMinor = amountMinor,
            emvcoQrPayload = emvPayload,
            crc16Hex = crc,
            providerQrId = provQrId,
            status = "PENDING_PAYMENT",
            expiresAtIso = exp.toString(),
            settledAtIso = null,
            sandboxSimulatorAvailable = allowSandboxBillingSimulator,
        )
      }
    }
  }

  fun getBillingOrderStatus(userId: UserId, orderId: String): BillingOrderStatusResponseDto {
    require(userId.value.startsWith("usr_")) { "BILLING_ORDER_REQUIRES_OPERATIONAL_ACCOUNT" }
    val cleanId = orderId.trim()
    return synchronized(lockForUser(userId.value)) {
      transaction(db) {
        val row =
            BillingQrPaymentOrderTable.selectAll()
                .where {
                  (BillingQrPaymentOrderTable.orderId eq cleanId) and
                      (BillingQrPaymentOrderTable.userId eq userId.value)
                }
                .firstOrNull() ?: throw NoSuchElementException("BILLING_ORDER_NOT_FOUND")
        var st = row[BillingQrPaymentOrderTable.status]
        val exp = row[BillingQrPaymentOrderTable.expiresAt]
        if (st == "PENDING_PAYMENT" && !exp.isAfter(nowUtc())) {
          st = "EXPIRED"
          BillingQrPaymentOrderTable.update({ BillingQrPaymentOrderTable.orderId eq cleanId }) {
            it[status] = "EXPIRED"
          }
        }
        val sku = BillingSkuCode.valueOf(row[BillingQrPaymentOrderTable.skuCode])
        val payload = row[BillingQrPaymentOrderTable.emvcoQrPayload]
        val dto =
            BillingQrOrderDto(
                orderId = cleanId,
                skuCode = sku,
                titleEs = sku.titleEs,
                amountBsMinor = row[BillingQrPaymentOrderTable.amountBsMinor],
                emvcoQrPayload = payload,
                crc16Hex = payload.takeLast(4).uppercase(),
                providerQrId = row[BillingQrPaymentOrderTable.providerQrId],
                status = st,
                expiresAtIso = exp.toString(),
                settledAtIso = row[BillingQrPaymentOrderTable.settledAt]?.toString(),
                sandboxSimulatorAvailable = allowSandboxBillingSimulator,
            )
        val sub = if (st == "SETTLED") loadSubscriptionDtoLocked(userId.value) else null
        BillingOrderStatusResponseDto(order = dto, subscription = sub)
      }
    }
  }

  fun processSignedBillingWebhook(
      rawBody: String,
      signatureHeader: String?,
      timestampHeaderSec: String? = null,
  ): BillingQrWebhookOutcomeDto {
    if (billingWebhookSecret.length < 16) {
      throw SecurityException("BILLING_WEBHOOK_SECRET_NOT_CONFIGURED")
    }
    if (!BolivianEmvCoSimpleQrIssuer.verifyWebhookSignature(
        billingWebhookSecret, rawBody, signatureHeader)) {
      throw SecurityException("INVALID_BILLING_WEBHOOK_HMAC_SIGNATURE")
    }
    val req = json.decodeFromString<BillingQrWebhookSettledReq>(rawBody)
    val tsSec = req.timestampEpochSec ?: timestampHeaderSec?.trim()?.toLongOrNull()
    val nowSec = nowUtc().toEpochSecond()
    if (tsSec == null || kotlin.math.abs(nowSec - tsSec) > 300L) {
      throw SecurityException("BILLING_WEBHOOK_TIMESTAMP_OUT_OF_WINDOW")
    }
    val cleanQrId = req.providerQrId.trim()
    if (cleanQrId.length !in 6..96) {
      throw SecurityException("BILLING_WEBHOOK_QR_ID_REQUIRED")
    }
    require(req.currency.trim().uppercase() == "BOB") { "BILLING_CURRENCY_MUST_BE_BOB" }
    val cleanRef = req.providerTxRef.trim()
    require(cleanRef.matches(Regex("^[A-Za-z0-9_:\\-.]{6,96}$"))) { "INVALID_PROVIDER_TX_REF" }
    return settleAndRedeemBillingOrderInternal(
        orderId = req.orderId.trim(),
        providerTxRef = cleanRef,
        paidAmountBsMinor = req.paidAmountBsMinor,
        expectedOwnerUserId = null,
        expectedProviderQrId = cleanQrId,
    )
  }

  fun confirmBillingOrderInSandbox(
      userId: UserId,
      orderId: String,
      operatorAuthorized: Boolean = false,
  ): BillingOrderStatusResponseDto {
    check(allowSandboxBillingSimulator || operatorAuthorized) {
      "SANDBOX_BILLING_SIMULATOR_DISABLED"
    }
    val cleanId = orderId.trim()
    val (expectedAmount, expectedQrId) =
        transaction(db) {
          val r =
              BillingQrPaymentOrderTable.selectAll()
                  .where {
                    (BillingQrPaymentOrderTable.orderId eq cleanId) and
                        (BillingQrPaymentOrderTable.userId eq userId.value)
                  }
                  .firstOrNull() ?: throw NoSuchElementException("BILLING_ORDER_NOT_FOUND")
          r[BillingQrPaymentOrderTable.amountBsMinor] to r[BillingQrPaymentOrderTable.providerQrId]
        }
    settleAndRedeemBillingOrderInternal(
        orderId = cleanId,
        providerTxRef = "SBX_QR_SETTLED_${cleanId}_${randomHex(4).uppercase()}",
        paidAmountBsMinor = expectedAmount,
        expectedOwnerUserId = userId.value,
        expectedProviderQrId = expectedQrId,
    )
    return getBillingOrderStatus(userId, cleanId)
  }

  private fun settleAndRedeemBillingOrderInternal(
      orderId: String,
      providerTxRef: String,
      paidAmountBsMinor: Long,
      expectedOwnerUserId: String?,
      expectedProviderQrId: String,
  ): BillingQrWebhookOutcomeDto =
      synchronized(founderAllocLock) {
        transaction(db) {
          val row =
              BillingQrPaymentOrderTable.selectAll()
                  .where { BillingQrPaymentOrderTable.orderId eq orderId }
                  .firstOrNull() ?: throw NoSuchElementException("BILLING_ORDER_NOT_FOUND")
          val ownerUid = row[BillingQrPaymentOrderTable.userId]
          if (expectedOwnerUserId != null && ownerUid != expectedOwnerUserId) {
            throw SecurityException("BILLING_ORDER_OWNER_MISMATCH")
          }
          val storedQrId = row[BillingQrPaymentOrderTable.providerQrId]
          if (!MessageDigest.isEqual(
              storedQrId.toByteArray(StandardCharsets.UTF_8),
              expectedProviderQrId.toByteArray(StandardCharsets.UTF_8))) {
            throw SecurityException("BILLING_WEBHOOK_QR_ID_MISMATCH")
          }
          val expectedMinor = row[BillingQrPaymentOrderTable.amountBsMinor]
          val currentStatus = row[BillingQrPaymentOrderTable.status]
          if (currentStatus == "SETTLED") {
            return@transaction BillingQrWebhookOutcomeDto(
                accepted = true,
                orderId = orderId,
                status = "SETTLED",
                alreadySettled = true,
            )
          }
          if (currentStatus != "PENDING_PAYMENT") {
            throw IllegalStateException("BILLING_ORDER_NOT_PAYABLE:$currentStatus")
          }
          if (!row[BillingQrPaymentOrderTable.expiresAt].isAfter(nowUtc())) {
            BillingQrPaymentOrderTable.update({ BillingQrPaymentOrderTable.orderId eq orderId }) {
              it[status] = "EXPIRED"
            }
            throw IllegalStateException("BILLING_ORDER_EXPIRED")
          }
          require(paidAmountBsMinor == expectedMinor) { "BILLING_AMOUNT_MISMATCH_CENTAVO" }
          val dupTx =
              BillingQrPaymentOrderTable.selectAll()
                  .where { BillingQrPaymentOrderTable.providerTxRef eq providerTxRef }
                  .any()
          require(!dupTx) { "DUPLICATE_PROVIDER_TX_REF" }

          val now = nowUtc()
          BillingQrPaymentOrderTable.update({ BillingQrPaymentOrderTable.orderId eq orderId }) {
            it[status] = "SETTLED"
            it[BillingQrPaymentOrderTable.providerTxRef] = providerTxRef
            it[settledAt] = now
            it[redeemedAt] = now
          }

          val sku = BillingSkuCode.valueOf(row[BillingQrPaymentOrderTable.skuCode])
          ensureSubscriptionRowAndRollover(ownerUid, grantZensyLinkedBonus = false)
          when (sku) {
            BillingSkuCode.PLAN_PERSONAL_F110 ->
                applyPaidPlanUpgradeLocked(ownerUid, SubscriptionPlanCode.PERSONAL_F110)
            BillingSkuCode.PLAN_NEGOCIO_GREMIAL ->
                applyPaidPlanUpgradeLocked(ownerUid, SubscriptionPlanCode.NEGOCIO_GREMIAL)
            BillingSkuCode.PACK_5BS -> applyPrepaid5BsPackLocked(ownerUid)
          }

          BillingQrWebhookOutcomeDto(
              accepted = true,
              orderId = orderId,
              status = "SETTLED",
              alreadySettled = false,
          )
        }
      }

  private fun applyPaidPlanUpgradeLocked(uid: String, targetPlan: SubscriptionPlanCode) {
    val existing =
        UserSubscriptionAndQuotaTable.selectAll()
            .where { UserSubscriptionAndQuotaTable.userId eq uid }
            .first()
    var slot = existing[UserSubscriptionAndQuotaTable.founderSlotNumber]
    var lockedUntil = existing[UserSubscriptionAndQuotaTable.founderLockedUntilYm]
    val nowYm = YearMonth.now(ZoneOffset.UTC)
    if (slot == null) {
      val maxCol = UserSubscriptionAndQuotaTable.founderSlotNumber.max()
      val currentMax =
          UserSubscriptionAndQuotaTable.select(maxCol).firstOrNull()?.get(maxCol)
              ?: INITIAL_RESERVED_ALPHA_SLOTS
      val candidate = currentMax + 1
      if (candidate <= FOUNDER_PROMO_TOTAL_SLOTS) {
        slot = candidate
        lockedUntil = nowYm.plusMonths(12).toString()
      }
    }
    val promoStillValid =
        slot != null &&
            lockedUntil != null &&
            runCatching { !nowYm.isAfter(YearMonth.parse(lockedUntil)) }.getOrDefault(false)
    val lockedPrice =
        if (promoStillValid) targetPlan.founderMonthlyBsMinor else targetPlan.regularMonthlyBsMinor
    upsertLegalAcceptancePreserveOriginalLocked(uid, "BILLING_LEY453_BO", true)
    UserSubscriptionAndQuotaTable.update({ UserSubscriptionAndQuotaTable.userId eq uid }) {
      it[planCode] = targetPlan.name
      it[founderSlotNumber] = slot
      it[founderLockedPriceMinor] = lockedPrice
      it[founderLockedUntilYm] = lockedUntil
      it[updatedAt] = nowUtc()
    }
  }

  private fun applyPrepaid5BsPackLocked(uid: String) {
    val cur =
        UserSubscriptionAndQuotaTable.selectAll()
            .where { UserSubscriptionAndQuotaTable.userId eq uid }
            .first()[UserSubscriptionAndQuotaTable.prepaidPackTurns]
    upsertLegalAcceptancePreserveOriginalLocked(uid, "BILLING_LEY453_BO", true)
    UserSubscriptionAndQuotaTable.update({ UserSubscriptionAndQuotaTable.userId eq uid }) {
      it[prepaidPackTurns] = (cur + PREPAID_QR_5BS_PACK_TURNS).coerceAtMost(2_400)
      it[prepaidExpiresAt] = nowUtc().plusDays(60)
      it[updatedAt] = nowUtc()
    }
  }

  private fun verifyOrSimulateBillingSettlement(
      userId: UserId,
      skuTag: String,
      settlementReference: String,
  ) {
    val cleanRef = settlementReference.trim()
    if (cleanRef.startsWith("ORD_")) {
      transaction(db) {
        val row =
            BillingQrPaymentOrderTable.selectAll()
                .where {
                  (BillingQrPaymentOrderTable.orderId eq cleanRef) and
                      (BillingQrPaymentOrderTable.userId eq userId.value)
                }
                .firstOrNull() ?: throw SecurityException("BILLING_ORDER_NOT_FOUND")
        require(row[BillingQrPaymentOrderTable.status] == "SETTLED") {
          "VERIFIED_QR_SETTLEMENT_REQUIRED"
        }
        require(row[BillingQrPaymentOrderTable.redeemedAt] == null) {
          "DUPLICATE_BILLING_SETTLEMENT_REFERENCE"
        }
        BillingQrPaymentOrderTable.update({ BillingQrPaymentOrderTable.orderId eq cleanRef }) {
          it[redeemedAt] = nowUtc()
        }
      }
      return
    }
    // Fail-closed: client-supplied `QR_CONCILIATED:*` strings are ONLY accepted when sandbox
    // simulator is explicitly enabled (never in live production billing mode!).
    check(allowSandboxBillingSimulator) { "VERIFIED_QR_SETTLEMENT_REQUIRED" }
    if (cleanRef.isNotEmpty()) {
      val idemKey = "${userId.value}:$skuTag:$cleanRef"
      val previous = consumedSettlementRefs.putIfAbsent(idemKey, System.currentTimeMillis())
      require(previous == null) { "DUPLICATE_BILLING_SETTLEMENT_REFERENCE" }
    }
  }

  fun upsertPersistedMicroProxyDevice(
      ownerUserId: UserId,
      deviceKeyId: String,
      publicKeySpkiBase64: String,
      allowVerifiedOwnerRebind: Boolean = false,
  ) {
    transaction(db) {
      val existing =
          MicroProxyEnrolledDeviceTable.selectAll()
              .where { MicroProxyEnrolledDeviceTable.deviceKeyId eq deviceKeyId }
              .firstOrNull()
      if (existing != null) {
        require(existing[MicroProxyEnrolledDeviceTable.publicKeySpki] == publicKeySpkiBase64) {
          "MICROPROXY_DEVICE_KEY_IMMUTABLE_CONFLICT"
        }
        if (existing[MicroProxyEnrolledDeviceTable.ownerUserId] != ownerUserId.value) {
          require(allowVerifiedOwnerRebind) { "MICROPROXY_DEVICE_KEY_IMMUTABLE_CONFLICT" }
          MicroProxyEnrolledDeviceTable.update({
            MicroProxyEnrolledDeviceTable.deviceKeyId eq deviceKeyId
          }) {
            it[MicroProxyEnrolledDeviceTable.ownerUserId] = ownerUserId.value
          }
        }
        return@transaction
      }
      MicroProxyEnrolledDeviceTable.upsert {
        it[MicroProxyEnrolledDeviceTable.deviceKeyId] = deviceKeyId
        it[MicroProxyEnrolledDeviceTable.ownerUserId] = ownerUserId.value
        it[publicKeySpki] = publicKeySpkiBase64
        it[createdAt] = nowUtc()
      }
    }
  }

  fun loadAllPersistedMicroProxyDevices(): List<Triple<String, String, String>> =
      transaction(db) {
        MicroProxyEnrolledDeviceTable.selectAll().map { r ->
          Triple(
              r[MicroProxyEnrolledDeviceTable.ownerUserId],
              r[MicroProxyEnrolledDeviceTable.deviceKeyId],
              r[MicroProxyEnrolledDeviceTable.publicKeySpki],
          )
        }
      }

  fun updateLegalConsent(
      userId: UserId,
      docCode: String,
      accepted: Boolean,
  ): List<LegalDocumentSummaryDto> =
      synchronized(lockForUser(userId.value)) {
        transaction(db) {
          require(canonicalLegalCatalog.any { it.docCode == docCode }) { "UNKNOWN_LEGAL_DOC_CODE" }
          upsertLegalAcceptancePreserveOriginalLocked(userId.value, docCode, accepted)
          if (docCode == "AI_TRAINING_OPT_IN_BO" && !accepted) {
            DataForQuotaContributionTable.deleteWhere {
              DataForQuotaContributionTable.userId eq userId.value
            }
          }
          val acceptedMap =
              LegalDocumentAcceptanceTable.selectAll()
                  .where { LegalDocumentAcceptanceTable.userId eq userId.value }
                  .associateBy { it[LegalDocumentAcceptanceTable.docCode] }
          canonicalLegalCatalog.map { d ->
            val row = acceptedMap[d.docCode]
            d.copy(
                acceptedByCurrentUser = row?.get(LegalDocumentAcceptanceTable.accepted) ?: false,
                acceptedAtIso = row?.get(LegalDocumentAcceptanceTable.acceptedAt)?.toString(),
            )
          }
        }
      }

  fun isAiTrainingOptInActive(userId: UserId): Boolean =
      transaction(db) {
        LegalDocumentAcceptanceTable.selectAll()
            .where {
              (LegalDocumentAcceptanceTable.userId eq userId.value) and
                  (LegalDocumentAcceptanceTable.docCode eq "AI_TRAINING_OPT_IN_BO")
            }
            .firstOrNull()
            ?.get(LegalDocumentAcceptanceTable.accepted) ?: false
      }

  fun contributeTrainingSignalForBonus(
      userId: UserId,
      kind: DataContributionKind,
      rawSampleEsBo: String,
      onCleanTraceAcceptedWithinLock: (com.zensy.bolivia.mlops.NubefinTokenizedTrace) -> Unit = {},
  ): DataContributionOutcomeDto {
    require(userId.value.startsWith("usr_")) { "DATA_CONTRIBUTION_REQUIRES_OPERATIONAL_ACCOUNT" }
    val cleaned = UntrustedTextSanitizer.sanitizeForDisplay(rawSampleEsBo).trim()
    if (cleaned.length !in 18..420 || FORBIDDEN_CONTRIB_RE.containsMatchIn(cleaned)) {
      return DataContributionOutcomeDto(
          accepted = false,
          awardedTurns = 0,
          reasonEs =
              "Aporte rechazado por longitud o por incluir categorías excluidas (menores SB-15, recetas médicas SB-16 o WhatsApp SB-12).",
      )
    }
    if (PROPER_NAME_OR_ADDRESS_RE.containsMatchIn(cleaned)) {
      return DataContributionOutcomeDto(
          accepted = false,
          awardedTurns = 0,
          reasonEs =
              "El filtro 0% PII rechazó posibles nombres propios, tratamientos o direcciones físicas; escribe únicamente el concepto genérico del gasto o servicio.",
      )
    }
    val wordList = WORD_TOKEN_RE.findAll(cleaned).map { it.value.lowercase() }.toList()
    if (wordList.distinct().size < 4) {
      return DataContributionOutcomeDto(
          accepted = false,
          awardedTurns = 0,
          reasonEs =
              "Escribe una frase boliviana real y completa (mínimo 4 palabras distintas con sentido) para acreditar turnos.",
      )
    }

    val safeNormalized =
        cleaned.replace(
            Regex("\\b(form(ulario)?|factura)\\s+110\\b", RegexOption.IGNORE_CASE),
            "F-110",
        )
    val trace =
        runCatching {
              evalFactory.tokenizeAndSanitizeForDistillation(
                  rawTraceId = "dfq_${UUID.randomUUID().toString().replace("-", "").take(20)}",
                  provenance = DistillationProvenance.CONSENTED_USER_ANONYMIZED,
                  userExplicitTrainingConsent = true,
                  targetBaseModel = "google/gemma-4-e4b-it",
                  rawPrompt = safeNormalized,
                  rawStructuredTarget =
                      """{"contributionKind":"${kind.name}","verifiedZeroPii":true}""",
              )
            }
            .getOrNull()
    if (trace == null || !trace.zeroPiiVerified) {
      return DataContributionOutcomeDto(
          accepted = false,
          awardedTurns = 0,
          reasonEs =
              "El filtro 0% PII detectó números o datos sensibles residuales; elimina cédulas, cuentas o códigos largos y vuelve a intentar.",
      )
    }

    // Type-independent canonical fingerprint (`Codex P2-2`)
    val canonicalTokens =
        WORD_TOKEN_RE.findAll(trace.sanitizedPromptWithTokens)
            .map { it.value.lowercase() }
            .filter { it != "metric" }
            .joinToString(" ")
    val templateFingerprint = Sha256Hex.of("dfq_canon_v1:$canonicalTokens")
    val ym = currentYm()

    return synchronized(lockForUser(userId.value)) {
      val txOutcome =
          transaction(db) {
            val optInNow =
                LegalDocumentAcceptanceTable.selectAll()
                    .where {
                      (LegalDocumentAcceptanceTable.userId eq userId.value) and
                          (LegalDocumentAcceptanceTable.docCode eq "AI_TRAINING_OPT_IN_BO")
                    }
                    .firstOrNull()
                    ?.get(LegalDocumentAcceptanceTable.accepted) ?: false
            if (!optInNow) {
              return@transaction Triple(
                  false,
                  0,
                  "Activa primero el Consentimiento Granular voluntario ('AI_TRAINING_OPT_IN_BO') para participar en Aporta y Suma Turnos.",
              )
            }

            ensureSubscriptionRowAndRollover(userId.value, grantZensyLinkedBonus = false)
            val alreadyExists =
                DataForQuotaContributionTable.selectAll()
                    .where { DataForQuotaContributionTable.normalizedSha256 eq templateFingerprint }
                    .any()
            if (alreadyExists) {
              return@transaction Triple(
                  false,
                  0,
                  "Este patrón o ejemplo equivalente ya fue registrado previamente (0 duplicados).",
              )
            }

            val kindCountThisMonth =
                DataForQuotaContributionTable.selectAll()
                    .where {
                      (DataForQuotaContributionTable.userId eq userId.value) and
                          (DataForQuotaContributionTable.periodYm eq ym) and
                          (DataForQuotaContributionTable.contributionKind eq kind.name)
                    }
                    .count()
            if (kindCountThisMonth >= kind.maxPerMonth) {
              return@transaction Triple(
                  false,
                  0,
                  "Alcanzaste el tope mensual para ${kind.name} (${kind.maxPerMonth}/mes).",
              )
            }

            val subRow =
                UserSubscriptionAndQuotaTable.selectAll()
                    .where { UserSubscriptionAndQuotaTable.userId eq userId.value }
                    .first()
            val currentDataBonus = subRow[UserSubscriptionAndQuotaTable.dataContributionBonusTurns]
            val roomLeft = (MAX_MONTHLY_DATA_BONUS_TURNS - currentDataBonus).coerceAtLeast(0)
            if (roomLeft <= 0) {
              return@transaction Triple(
                  false,
                  0,
                  "Ya ganaste el máximo de +$MAX_MONTHLY_DATA_BONUS_TURNS turnos extra por aportes este mes.",
              )
            }
            val grant = minOf(kind.rewardTurns, roomLeft)
            DataForQuotaContributionTable.upsert {
              it[contributionId] = "cnt_" + randomHex(10)
              it[DataForQuotaContributionTable.userId] = userId.value
              it[periodYm] = ym
              it[contributionKind] = kind.name
              it[normalizedSha256] = templateFingerprint
              it[awardedTurns] = grant
              it[sanitizedPreview] = trace.sanitizedPromptWithTokens.take(500)
              it[createdAt] = nowUtc()
            }
            UserSubscriptionAndQuotaTable.update({
              UserSubscriptionAndQuotaTable.userId eq userId.value
            }) {
              it[dataContributionBonusTurns] = currentDataBonus + grant
              it[updatedAt] = nowUtc()
            }
            Triple(
                true,
                grant,
                "¡Gracias! Aporte tokenizado 0% PII validado: sumaste +$grant turnos IA inmediatos.",
            )
          }

      if (txOutcome.first) {
        onCleanTraceAcceptedWithinLock(trace)
      }
      val subAfter = transaction(db) { loadSubscriptionDtoLocked(userId.value) }
      DataContributionOutcomeDto(
          accepted = txOutcome.first,
          awardedTurns = txOutcome.second,
          reasonEs = txOutcome.third,
          sanitizedPreview = if (txOutcome.first) trace.sanitizedPromptWithTokens else null,
          updatedSubscription = subAfter,
      )
    }
  }

  fun consumeOneQuotaTurnIfAvailable(userId: UserId): Pair<Boolean, SubscriptionAndQuotaDto> =
      synchronized(lockForUser(userId.value)) {
        transaction(db) {
          ensureSubscriptionRowAndRollover(userId.value, grantZensyLinkedBonus = false)
          val before = loadSubscriptionDtoLocked(userId.value)
          if (before.turnsRemaining <= 0) {
            return@transaction false to before
          }
          UserSubscriptionAndQuotaTable.update({
            UserSubscriptionAndQuotaTable.userId eq userId.value
          }) {
            it[turnsUsedCurrentPeriod] = before.turnsUsed + 1
            it[updatedAt] = nowUtc()
          }
          true to loadSubscriptionDtoLocked(userId.value)
        }
      }

  fun deleteOperationalAccountCompletely(userId: UserId) {
    synchronized(lockForUser(userId.value)) {
      pkceByState.entries.removeIf { it.value.linkToUserId == userId.value }
      passkeyChallenges.entries.removeIf { it.value.boundUserId == userId.value }
      transaction(db) {
        val accRow =
            OperationalUserAccountTable.selectAll()
                .where { OperationalUserAccountTable.userId eq userId.value }
                .firstOrNull()
        val emailTarget = accRow?.get(OperationalUserAccountTable.emailNormalized)
        val phoneTarget = accRow?.get(OperationalUserAccountTable.phoneBoE164)
        if (emailTarget != null) {
          otpByTarget.remove(emailTarget)
          OperationalOtpChallengeTable.deleteWhere {
            OperationalOtpChallengeTable.normalizedTarget eq emailTarget
          }
        }
        if (phoneTarget != null) {
          otpByTarget.remove(phoneTarget)
          OperationalOtpChallengeTable.deleteWhere {
            OperationalOtpChallengeTable.normalizedTarget eq phoneTarget
          }
        }
        MicroProxyEnrolledDeviceTable.deleteWhere {
          MicroProxyEnrolledDeviceTable.ownerUserId eq userId.value
        }
        BillingQrPaymentOrderTable.deleteWhere { BillingQrPaymentOrderTable.userId eq userId.value }
        OperationalAuthSessionTable.deleteWhere {
          OperationalAuthSessionTable.userId eq userId.value
        }
        LegalDocumentAcceptanceTable.deleteWhere {
          LegalDocumentAcceptanceTable.userId eq userId.value
        }
        DataForQuotaContributionTable.deleteWhere {
          DataForQuotaContributionTable.userId eq userId.value
        }
        UserSubscriptionAndQuotaTable.deleteWhere {
          UserSubscriptionAndQuotaTable.userId eq userId.value
        }
        OperationalUserAccountTable.deleteWhere {
          OperationalUserAccountTable.userId eq userId.value
        }
      }
    }
  }

  // --------------------------------------------------------------------------
  // Internal Helpers (Monthly Rollover, Expiration & Non-Overwriting Legal Audit)
  // --------------------------------------------------------------------------

  private fun ensureSubscriptionRowAndRollover(uid: String, grantZensyLinkedBonus: Boolean) {
    val ym = currentYm()
    val now = nowUtc()
    val existing =
        UserSubscriptionAndQuotaTable.selectAll()
            .where { UserSubscriptionAndQuotaTable.userId eq uid }
            .firstOrNull()
    if (existing == null) {
      UserSubscriptionAndQuotaTable.upsert {
        it[userId] = uid
        it[planCode] = SubscriptionPlanCode.FREE_BO.name
        it[founderSlotNumber] = null
        it[founderLockedPriceMinor] = null
        it[founderLockedUntilYm] = null
        it[zensyLinkedBonusTurns] =
            if (grantZensyLinkedBonus) ZENSY_LINKED_MONTHLY_BONUS_TURNS else 0
        it[prepaidPackTurns] = 0
        it[prepaidExpiresAt] = null
        it[dataContributionBonusTurns] = 0
        it[referralBonusTurns] = 0
        it[turnsUsedCurrentPeriod] = 0
        it[periodYm] = ym
        it[updatedAt] = now
      }
      return
    }

    val storedYm = existing[UserSubscriptionAndQuotaTable.periodYm]
    val prepExp = existing[UserSubscriptionAndQuotaTable.prepaidExpiresAt]
    val prepExpired = prepExp != null && !prepExp.isAfter(now)
    val needsZensyGrant =
        grantZensyLinkedBonus && existing[UserSubscriptionAndQuotaTable.zensyLinkedBonusTurns] == 0

    if (storedYm != ym || prepExpired || needsZensyGrant) {
      UserSubscriptionAndQuotaTable.update({ UserSubscriptionAndQuotaTable.userId eq uid }) {
        if (storedYm != ym) {
          it[periodYm] = ym
          it[turnsUsedCurrentPeriod] = 0
          it[dataContributionBonusTurns] = 0
        }
        if (prepExpired) {
          it[prepaidPackTurns] = 0
          it[prepaidExpiresAt] = null
        }
        if (needsZensyGrant) {
          it[zensyLinkedBonusTurns] = ZENSY_LINKED_MONTHLY_BONUS_TURNS
        }
        it[updatedAt] = now
      }
    }
  }

  private fun applyReferralBonusLocked(newUid: String, code: String) {
    val inviter =
        OperationalUserAccountTable.selectAll()
            .where {
              (OperationalUserAccountTable.referralCode eq code) and
                  (OperationalUserAccountTable.userId neq newUid)
            }
            .firstOrNull()
            ?.get(OperationalUserAccountTable.userId) ?: return
    ensureSubscriptionRowAndRollover(inviter, false)
    for (target in listOf(newUid, inviter)) {
      val cur =
          UserSubscriptionAndQuotaTable.selectAll()
              .where { UserSubscriptionAndQuotaTable.userId eq target }
              .first()[UserSubscriptionAndQuotaTable.referralBonusTurns]
      UserSubscriptionAndQuotaTable.update({ UserSubscriptionAndQuotaTable.userId eq target }) {
        it[referralBonusTurns] = (cur + REFERRAL_BONUS_TURNS).coerceAtMost(300)
      }
    }
  }

  private fun loadSubscriptionDtoLocked(uid: String): SubscriptionAndQuotaDto {
    val row =
        UserSubscriptionAndQuotaTable.selectAll()
            .where { UserSubscriptionAndQuotaTable.userId eq uid }
            .first()
    val plan =
        runCatching { SubscriptionPlanCode.valueOf(row[UserSubscriptionAndQuotaTable.planCode]) }
            .getOrDefault(SubscriptionPlanCode.FREE_BO)
    val slot = row[UserSubscriptionAndQuotaTable.founderSlotNumber]
    val lockedUntil = row[UserSubscriptionAndQuotaTable.founderLockedUntilYm]
    val locked = row[UserSubscriptionAndQuotaTable.founderLockedPriceMinor]
    val priceMinor =
        if (plan == SubscriptionPlanCode.FREE_BO) 0L else (locked ?: plan.regularMonthlyBsMinor)
    val zensyBonus = row[UserSubscriptionAndQuotaTable.zensyLinkedBonusTurns]
    val prepaid = row[UserSubscriptionAndQuotaTable.prepaidPackTurns]
    val prepaidExpIso = row[UserSubscriptionAndQuotaTable.prepaidExpiresAt]?.toString()
    val dataBonus = row[UserSubscriptionAndQuotaTable.dataContributionBonusTurns]
    val refBonus = row[UserSubscriptionAndQuotaTable.referralBonusTurns]
    val used = row[UserSubscriptionAndQuotaTable.turnsUsedCurrentPeriod]
    val total = plan.baseMonthlyAiTurns + zensyBonus + prepaid + dataBonus + refBonus

    val maxCol = UserSubscriptionAndQuotaTable.founderSlotNumber.max()
    val highestUsedSlot =
        UserSubscriptionAndQuotaTable.select(maxCol).firstOrNull()?.get(maxCol)
            ?: INITIAL_RESERVED_ALPHA_SLOTS
    val remainingFounders = (FOUNDER_PROMO_TOTAL_SLOTS - highestUsedSlot).coerceAtLeast(0)
    val qrPreview =
        if (plan == SubscriptionPlanCode.FREE_BO) null
        else
            "QR_SIMPLE_BO|ZENSY_ASISTENTE_LAB|${plan.name}|Bs_${priceMinor / 100}.${"%02d".format(priceMinor % 100)}|SIN_DEBITO_AUTO"
    return SubscriptionAndQuotaDto(
        planCode = plan,
        planTitleEs = plan.titleEs,
        effectiveMonthlyPriceBsMinor = priceMinor,
        founderSlotNumber = slot,
        founderLockedUntilYm = lockedUntil,
        founderSlotsRemainingOf500 = remainingFounders,
        basePlanTurns = plan.baseMonthlyAiTurns,
        zensyLinkedBonusTurns = zensyBonus,
        prepaidPackTurns = prepaid,
        prepaidExpiresAtIso = prepaidExpIso,
        dataContributionBonusTurns = dataBonus,
        referralBonusTurns = refBonus,
        totalEffectiveTurns = total,
        turnsUsed = used,
        turnsRemaining = (total - used).coerceAtLeast(0),
        siatMonthlyCap = plan.siatMonthlyCap,
        periodYm = row[UserSubscriptionAndQuotaTable.periodYm],
        optionalRenewalQrPreview = qrPreview,
    )
  }

  private fun recordMandatoryAccountLegalAcceptancesIfAbsent(uid: String) {
    upsertLegalAcceptancePreserveOriginalLocked(uid, "PRIVACY_POLICY_BO", true)
    upsertLegalAcceptancePreserveOriginalLocked(uid, "TERMS_ASFI_SIN_BO", true)
  }

  private fun upsertLegalAcceptancePreserveOriginalLocked(
      uid: String,
      code: String,
      acceptedFlag: Boolean,
  ) {
    val doc = canonicalLegalCatalog.first { it.docCode == code }
    val existing =
        LegalDocumentAcceptanceTable.selectAll()
            .where {
              (LegalDocumentAcceptanceTable.userId eq uid) and
                  (LegalDocumentAcceptanceTable.docCode eq code)
            }
            .firstOrNull()
    if (existing != null &&
        existing[LegalDocumentAcceptanceTable.accepted] == acceptedFlag &&
        existing[LegalDocumentAcceptanceTable.docVersion] == doc.version) {
      return
    }
    LegalDocumentAcceptanceTable.upsert {
      it[userId] = uid
      it[docCode] = code
      it[docVersion] = doc.version
      it[docSha256] = doc.sha256Hex
      it[accepted] = acceptedFlag
      it[acceptedAt] = nowUtc()
    }
  }

  private fun normalizeIdentifier(raw: String): String {
    val trimmed = raw.trim()
    val phoneMatch = BO_MOBILE_RE.matchEntire(trimmed.replace(Regex("[\\s\\-]"), ""))
    if (phoneMatch != null) {
      return "+591${phoneMatch.groupValues[1]}"
    }
    val lower = trimmed.lowercase()
    require(EMAIL_RE.matches(lower)) { "INVALID_BOLIVIA_PHONE_OR_EMAIL" }
    return lower
  }

  private fun maskIdentifier(norm: String): String {
    return if (norm.startsWith("+591")) {
      "+591 ••••" + norm.takeLast(4)
    } else {
      val parts = norm.split('@')
      val local = parts.firstOrNull().orEmpty()
      val dom = parts.getOrNull(1).orEmpty()
      "${local.take(2)}•••@$dom"
    }
  }

  private fun buildCanonicalLegalCatalog(): List<LegalDocumentSummaryDto> {
    fun entry(
        code: String,
        title: String,
        ver: String,
        mandatory: Boolean,
        bullets: List<String>,
        md: String,
    ): LegalDocumentSummaryDto =
        LegalDocumentSummaryDto(
            docCode = code,
            titleEs = title,
            version = ver,
            sha256Hex = Sha256Hex.of(md),
            mandatoryForAccount = mandatory,
            acceptedByCurrentUser = false,
            summaryBulletsEs = bullets,
            fullMarkdownEs = md,
        )

    return listOf(
        entry(
            code = "PRIVACY_POLICY_BO",
            title = "Política de Privacidad y Protección de Datos (Art. 130 CPE · Ley N° 164)",
            ver = "LEGAL-BO-PRIV-v1.0.0",
            mandatory = true,
            bullets =
                listOf(
                    "Cifrado AES-256-GCM en Bóveda QR y retención cero (store=false) en IA rápida externa.",
                    "Prohibición técnica de datos de menores (SB-15) y recetas clínicas (SB-16).",
                    "Descarga portátil JSON y borrado definitivo de cuenta en 1 clic.",
                ),
            md =
                """
                # Política de Privacidad y Protección de Datos (LEGAL-BO-PRIV-v1.0.0)
                - **Responsable del Laboratorio**: Zensy Asistente Bolivia — Laboratorio Tecnológico Independiente (`privacidad-bolivia@zensy-lab.bo`, Santa Cruz de la Sierra, Bolivia).
                - **Normativa**: Art. 21.2 y Art. 130 CPE (Acción de Protección de Privacidad), Ley N° 164 TIC y Ley N° 453.
                - **Interoperabilidad OAuth 2.1 + PKCE**: vinculación segura con Zensy sin recibir contraseñas ni permisos de débito.
                - **Protección en IA**: tokenización `{{metric:*}}` (`0% PII`) y `store=false` antes de cualquier inferencia externa.
                - **Derechos ARCO en 1 clic**: descarga íntegra de registros de cuenta en JSON, cierre de sesiones y eliminación inmediata desde `Privacidad y Legal`.
                """
                    .trimIndent(),
        ),
        entry(
            code = "TERMS_ASFI_SIN_BO",
            title = "Términos del Servicio y Deslinde No-EIF / ASFI / BCB / SIN",
            ver = "LEGAL-BO-TOS-v1.0.0",
            mandatory = true,
            bullets =
                listOf(
                    "Zensy Asistente Bolivia opera como Laboratorio Tecnológico Independiente (Bs 0,00 en custodia, no es EIF ni ESP bajo Ley N° 393).",
                    "El Copiloto IA solo informa (A0) o arma borradores (A1); jamás ejecuta transferencias ni pagos.",
                    "El organizador Formulario 110 v4 es apoyo administrativo orientativo y debe validarse en SIAT.",
                ),
            md =
                """
                # Términos del Servicio y Deslinde Regulatorio (LEGAL-BO-TOS-v1.0.0)
                1. **Sin Intermediación ni Custodia**: esta aplicación web/móvil es un laboratorio independiente de software organizativo; mantiene `Bs 0,00` en custodia y no intermedia fondos.
                2. **Verificación del Usuario**: las alertas Anti-Quishing son preventivas; verifica siempre titular, entidad (`codEIF`), cuenta e importe en tu entidad bancaria autorizada antes de pagar.
                3. **Alcance Tributario**: el paquete CSV/ZIP para Formulario 110 v4 es una ayuda orientativa de ordenamiento; la declaración ante el SIN en SIAT es responsabilidad del contribuyente.
                """
                    .trimIndent(),
        ),
        entry(
            code = "AI_TRAINING_OPT_IN_BO",
            title = "Consentimiento Voluntario IA Soberana y Reglas Aporta y Suma Turnos (Opt-In)",
            ver = "LEGAL-BO-AIOPT-v1.0.0",
            mandatory = false,
            bullets =
                listOf(
                    "100% opcional y apagado por defecto: el servicio funciona igual si decides no activarlo.",
                    "Solo guarda plantillas tokenizadas 0% PII ({{metric:*}}), rechazando nombres propios y direcciones.",
                    "Suma +3 a +10 turnos IA por aporte validado (hasta +60/mes) y purga tus trazas al revocar.",
                ),
            md =
                """
                # Consentimiento Granular Voluntario para IA Soberana (LEGAL-BO-AIOPT-v1.0.0)
                - **Opcionalidad total**: no es requisito para usar ningún plan gratuito o pago.
                - **Tokenización 0% PII**: al activarlo, solo se conservan estructuras sanitizadas sin cuentas, cédulas, teléfonos, CUF, nombres propios, direcciones, datos de menores ni salud, y jamás salidas de modelos propietarios (`RN-B27`).
                - **Programa Aporta y Suma Turnos**: acredita `+3` turnos por borrador A1 confirmado y `+10` por plantilla de recibo o patrón de quishing validado (tope `+60` turnos/mes, sin duplicados). Revocable en 1 clic con purga inmediata de las trazas del usuario.
                """
                    .trimIndent(),
        ),
        entry(
            code = "BILLING_LEY453_BO",
            title = "Condiciones de Suscripción en Bs, Promo Fundadores y Recargas QR (Ley N° 453)",
            ver = "LEGAL-BO-BILL-v1.0.0",
            mandatory = false,
            bullets =
                listOf(
                    "Precios finales en Bolivianos: Gratis Bs 0 · Personal Bs 19 (500 Fundadores Bs 9,90 por 12 meses) · Mi Negocio Bs 39 (Fundadores Bs 25).",
                    "Recarga suelta por QR Bs 5 (+80 turnos válidos 60 días) sin suscripción ni cobro automático.",
                    "Cancelación libre en 1 clic sin penalidad conservando intacta tu Bóveda y tus facturas SIAT.",
                ),
            md =
                """
                # Condiciones Comerciales Transparentes en Bolivianos (LEGAL-BO-BILL-v1.0.0)
                - **Moneda nacional e impuestos incluidos**: Gratis `Bs 0/mes` (hasta 15 facturas SIAT/mes), Personal `Bs 19/mes` (Primeros 500 Fundadores `Bs 9,90/mes` congelado 12 meses), Mi Negocio `Bs 39/mes` (Fundadores `Bs 25/mes`), y Recarga QR prepago `Bs 5` (`+80` turnos válidos 60 días sin renovación automática).
                - **Beneficio Continuar con Zensy**: `+50` turnos mensuales adicionales mientras mantengas vinculada tu cuenta Zensy.
                - **Cero débitos sorpresa y baja en 1 clic**: los pagos por QR `${'$'}imple` nunca debitan automáticamente tu cuenta al mes siguiente; si no renuevas o cancelas en 1 clic, pasas al Plan Gratuito sin perder tus datos.
                """
                    .trimIndent(),
        ),
    )
  }
}
