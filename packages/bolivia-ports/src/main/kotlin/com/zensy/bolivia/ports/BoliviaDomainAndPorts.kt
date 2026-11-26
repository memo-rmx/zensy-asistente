package com.zensy.bolivia.ports

import kotlinx.serialization.Serializable

@JvmInline
@Serializable
value class UserId(val value: String) {
  init {
    require(value.isNotBlank()) { "UserId cannot be blank" }
  }
}

@JvmInline
@Serializable
value class MoneyMinor(val amountMinor: Long) {
  operator fun plus(other: MoneyMinor): MoneyMinor =
      MoneyMinor(Math.addExact(amountMinor, other.amountMinor))

  operator fun minus(other: MoneyMinor): MoneyMinor =
      MoneyMinor(Math.subtractExact(amountMinor, other.amountMinor))
}

@Serializable
enum class CurrencyCode {
  BOB,
  USD,
}

@Serializable
enum class QrKind {
  BCB_ENCRYPTED_QR,
  SIAT_ONLINE_URL,
  SFC_LEGACY_PIPE,
  EMV_TLV_COMPAT,
  AMBIGUOUS_MULTI_QR,
  UNTRUSTED_URL,
  UNSUPPORTED,
}

/** 6 Canonical Vault States mandated by Dot + MoxaJarvis + PRD REQ-B07. */
@Serializable
enum class VaultState {
  PENDIENTE,
  REQUIERE_REVISION,
  VENCIDO,
  EN_PROCESO,
  PAGADO,
  ARCHIVADO,
}

/** Anti-Quishing Beneficiary Shield levels aligned with ASFI Alert (13-nov-2026). */
@Serializable
enum class AntiQuishingLevel {
  VERIFIED_MERCHANT,
  KNOWN_RECIPIENT,
  NEW_RECIPIENT_REVIEW,
  QUISHING_SUSPECT_MISMATCH,
}

@Serializable
enum class RailSettlementStage {
  NOT_SENT,
  INTERMEDIARY_RECEIVED,
  SETTLED_FINAL,
  TIMEOUT_PENDING_STATUS,
  FAILED,
}

@Serializable
enum class BillerEcosystem {
  LIBELULA_TODOTIX,
  SINTESIS_PAGOSNET,
  PAGOFACIL,
  RED_ENLACE,
  OPEN_BCB,
  RUAT_REMINDER_ONLY,
  UNIVIDA_SOAT_REMINDER_ONLY,
}

@Serializable
enum class GroupCollectionKind {
  CONDO_EXPENSA,
  SCHOOL_FEE_OPAQUE,
}

@Serializable
enum class UnitConciliationState {
  PENDIENTE,
  EN_PROCESO,
  CONCILIADO_DIRECTO,
  EXCEPCION_MONTO,
  VENCIDO,
}

@Serializable
enum class LedgerEnvelopeScope {
  HOUSEHOLD_EXPENSE,
  HOUSEHOLD_INCOME,
  MERCHANT_SALE_QR,
  MERCHANT_RESTOCK_COGS,
  INTERNAL_MARGIN_TO_HOUSEHOLD,
}

@Serializable
enum class BoliviaCityCode {
  SCZ,
  LPZ,
  CBBA,
  ORU,
  PTS,
  TJA,
  CHQ,
  BEN,
  PND,
}

@Serializable
enum class ProductSafetyCategory {
  PERSONAL_CARE,
  WELLNESS_OTC_SAFE,
  RX_PRESCRIPTION_BLOCKED,
}

@Serializable
enum class WhatsAppScopedIntent {
  VAULT_STATUS_SUMMARY,
  REMINDER_OPT_IN,
  PRELIMINARY_RECEIPT_NOTE,
  REQUEST_NATIVE_SIGN_DEEPLINK,
  VOICE_EXPENSE_DRAFT,
  BLOCKED_GENERAL_CHATBOT,
}

/**
 * 1:1 Domain mirror of ZENSY's production `QRProviderQRCobro` (`p2p-exchange.backend` ->
 * `payment-middleware` -> `Tesabiz/CIDRE` `POST api/read-qr`).
 */
@Serializable
data class ProviderDecryptedQrCobro(
    val idQR: String,
    val codMoneda: CurrencyCode,
    val importeMinor: Long,
    val glosa: String,
    val codEIF: String,
    val cuentaDestino: String,
    val cuentaDestinoMasked: String,
    val titularDestino: String,
    val ciDestinatario: String,
    val fechaVencimientoIso: String,
    val usoUnico: Boolean,
    val codigoLectura: String,
)

@Serializable
data class VerifiedMerchantEntry(
    val merchantId: String,
    val version: Int,
    val legalName: String,
    val nit: String,
    val codEIF: String,
    val cuentaDestino: String,
    val brandAliases: Set<String> = emptySet(),
    val gatewayDelegate: String? = null,
    val approvedBy1: String,
    val approvedBy2: String,
    val frozen: Boolean = false,
) {
  init {
    require(version >= 1) { "Merchant version must be >= 1" }
    require(approvedBy1.isNotBlank() && approvedBy2.isNotBlank()) { "4-eyes approvers required" }
    require(approvedBy1 != approvedBy2) { "4-eyes rule: approvedBy1 and approvedBy2 must differ" }
  }
}

@Serializable
data class OfflineQrClassification(
    val qrKind: QrKind,
    val normalizedPayload: String,
    val sha256Hex: String,
    val payableCandidate: Boolean,
    val rejectionCode: String? = null,
    val siatParsed: SiatQrUrlMetadata? = null,
)

@Serializable
data class SiatQrUrlMetadata(
    val nitEmisor: String,
    val cuf: String,
    val numeroFactura: String,
    val sizeParam: String = "1",
    val isPilotHost: Boolean = false,
)

@Serializable
data class VaultQrItem(
    val id: String,
    val userId: String,
    val rawQrSha256: String,
    val encryptedRawQr: String,
    val qrKind: QrKind,
    val usoUnico: Boolean,
    val state: VaultState,
    val antiQuishLevel: AntiQuishingLevel,
    val antiQuishReason: String,
    val decryptedCobro: ProviderDecryptedQrCobro? = null,
    val sourceHint: String,
    val userNote: String = "",
    val plannerCommitmentId: String? = null,
    val railStage: RailSettlementStage = RailSettlementStage.NOT_SENT,
    val atsAfterMinor: Long? = null,
    val atsReliable: Boolean = false,
)

@Serializable
data class DynamicLinkingPayload(
    val v: Int = 1,
    val payerAccountId: String,
    val idQR: String,
    val qrRawSha256: String,
    val importeMinor: Long,
    val codMoneda: CurrencyCode,
    val codEIF: String,
    val cuentaDestino: String,
    val titularDestino: String,
    val ciDestinatario: String,
    val orderRef: String,
    val serverNonce: String,
    val expiresAtMs: Long,
    val deviceKeyId: String,
)

@Serializable
data class DynamicLinkingChallenge(
    val challengeId: String,
    val userId: String,
    val vaultItemId: String,
    val payload: DynamicLinkingPayload,
    val canonicalJson: String,
    val digestSha256Hex: String,
    val requiresStepUp: Boolean = false,
    val stepUpChallengeCode: String? = null,
)

@Serializable
data class RailPayExecutionResult(
    val codTransComercio: String,
    val idTransEIF: String,
    val idTransQRC: String,
    val stage: RailSettlementStage,
    val vaultState: VaultState,
)

@Serializable
data class SiatInvoiceRecord(
    val id: String,
    val userId: String,
    val nitEmisor: String,
    val cuf: String,
    val numeroFactura: String,
    val docKind: String,
    val issuedDateIso: String,
    val totalMinor: Long,
    val rcIvaBaseMinor: Long,
    val credit13Minor: Long,
    val fiscalState: String,
    val within120Days: Boolean,
    val linkedPlannerTxIds: List<String> = emptyList(),
    val nitComprador: String = "",
    val buyerEligibleF110: Boolean = true,
)

// ============================================================================
// Core Hexagonal Ports (KB-01 .. KB-05)
// ============================================================================

interface QrPayloadClassifierPort {
  fun classify(rawInput: String, detectedQrCount: Int = 1): OfflineQrClassification
}

interface QrRailResolutionAndPayPort {
  fun readQr(hashQr: String, sisOrigen: String = "ZENSY_BOLIVIA"): ProviderDecryptedQrCobro?

  fun payQr(
      userId: UserId,
      cobro: ProviderDecryptedQrCobro,
      codTransComercio: String,
  ): RailPayExecutionResult

  fun queryPaymentStatus(
      userId: UserId,
      idQR: String,
      codTransComercio: String,
  ): RailPayExecutionResult
}

interface SiatInvoiceOrganizerPort {
  fun parseAndComputeCredit13(
      userId: UserId,
      rawQrOrPipe: String,
      declaredTotalMinor: Long,
      issuedDateIso: String,
      referenceDateIso: String,
      docKind: String = "SIAT_ONLINE",
  ): SiatInvoiceRecord
}

interface HardwareTransactionSignerVerifierPort {
  fun registerDeviceKey(
      userId: UserId,
      keyId: String,
      platform: String,
      publicKeySpkiBase64: String,
      attestationVerified: Boolean,
      enrolledAtMs: Long,
  )

  fun issueChallenge(
      userId: UserId,
      vaultItem: VaultQrItem,
      deviceKeyId: String,
      orderRef: String,
      nowMs: Long,
  ): DynamicLinkingChallenge

  fun verifySignatureAndConsume(
      userId: UserId,
      challengeId: String,
      vaultItemId: String,
      qrRawSha256: String,
      deviceKeyId: String,
      signatureDerBase64: String,
      currentCobro: ProviderDecryptedQrCobro,
      providedStepUpToken: String?,
      nowMs: Long,
  ): Boolean
}

/** KB-05: Bolivian B2B Biller & Direct-to-Beneficiary Conciliation Port (`0` Zensy custody). */
interface BillerAndGroupConciliationPort {
  fun lookupServiceDebtOrReminder(
      ecosystem: BillerEcosystem,
      billerCode: String,
      customerReference: String,
  ): BillerLookupResult
}

@Serializable
data class BillerLookupResult(
    val ecosystem: BillerEcosystem,
    val billerCode: String,
    val referenceMasked: String,
    val amountMinor: Long?,
    val dueDateIso: String,
    val reminderOnlyPortalUrl: String? = null,
    val directPaymentSupported: Boolean,
)

@Serializable
data class PartnerCartQrOrder(
    val orderRef: String,
    val merchantId: String,
    val importeMinor: Long,
    val codMoneda: CurrencyCode,
    val expiresAtIso: String,
    val rawQr: String,
    val fulfillmentSlaEs: String,
)

/**
 * KB-07: Partner-first Assisted Web-to-QR Port (`Farmacorp` Shopify pilot, `0` anti-bot scraping).
 */
interface AssistedWebToQrPort {
  fun requestPartnerOrderQr(
      merchantId: String,
      city: BoliviaCityCode,
      expectedTotalMinor: Long,
      buyerNit: String,
      buyerName: String,
  ): PartnerCartQrOrder
}
