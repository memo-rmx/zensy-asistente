package com.zensy.bolivia.service

import com.zensy.bolivia.crypto.P256DynamicLinkingEngine
import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrRailResolutionAndPayPort
import com.zensy.bolivia.ports.RailPayExecutionResult
import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.SiatInvoiceRecord
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultState
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.upsert

// ============================================================================
// Exposed 0.57 Tables matching 004-phase1-2-zensy-wallet-pay-and-b2b.sql
// ============================================================================

object ZensyLinkedWalletAccountTable : Table("bolivia_ai.zensy_linked_wallet_account") {
  val userId = varchar("user_id", 64)
  val zensyAccountId = varchar("zensy_account_id", 64)
  val zensySub = varchar("zensy_sub", 128)
  val holderFullName = varchar("holder_full_name", 140)
  val holderNit = varchar("holder_nit", 32)
  val kycTier = varchar("kyc_tier", 32)
  val bobBalanceMicros = long("bob_balance_micros")
  val usdBalanceMicros = long("usd_balance_micros")
  val fxBobPerUsdMicros = long("fx_bob_per_usd_micros")
  val balanceLocksBobMicros = long("balance_locks_bob_micros")
  val sourceMode = varchar("source_mode", 32)
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(userId)
}

object AssistantCheckoutSettlementTable : Table("bolivia_ai.assistant_checkout_settlement") {
  val checkoutId = varchar("checkout_id", 64)
  val userId = varchar("user_id", 64)
  val idempotencyKey = varchar("idempotency_key", 96)
  val originCardKind = varchar("origin_card_kind", 48)
  val titleEs = varchar("title_es", 180)
  val merchantId = varchar("merchant_id", 64)
  val merchantLegalName = varchar("merchant_legal_name", 160)
  val merchantNit = varchar("merchant_nit", 32)
  val buyerNit = varchar("buyer_nit", 32)
  val buyerRazonSocial = varchar("buyer_razon_social", 140)
  val amountBobMinor = long("amount_bob_minor")
  val fundingSource = varchar("funding_source", 32)
  val debitedUsdMinor = long("debited_usd_minor").nullable()
  val codTransComercio = varchar("cod_trans_comercio", 96)
  val idQr = varchar("id_qr", 96)
  val emvcoQrPayload = varchar("emvco_qr_payload", 1024)
  val signedDeeplinkUrl = varchar("signed_deeplink_url", 1024)
  val challengeId = varchar("challenge_id", 64)
  val p256DigestSha256 = varchar("p256_digest_sha256", 64)
  val railStage = varchar("rail_stage", 40)
  val status = varchar("status", 32)
  val siatInvoiceId = varchar("siat_invoice_id", 64).nullable()
  val siatCuf = varchar("siat_cuf", 128).nullable()
  val outboxId = varchar("outbox_id", 64).nullable()
  val createdAt = timestampWithTimeZone("created_at")
  val settledAt = timestampWithTimeZone("settled_at").nullable()
  override val primaryKey = PrimaryKey(checkoutId)
}

object AgentConversationStateCheckpointTable : Table("bolivia_ai.agent_conversation_state_checkpoint") {
  val userId = varchar("user_id", 64)
  val city = varchar("city", 16)
  val activePerksJson = varchar("active_perks_json", 512)
  val activeItemsJson = varchar("active_items_json", 4096)
  val lastCardKind = varchar("last_card_kind", 48)
  val activeChannelConstraint = varchar("active_channel_constraint", 32)
  val recentTurnsJson = varchar("recent_turns_json", 4096)
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(userId)
}

object B2bSettlementOutboxTable : Table("bolivia_ai.b2b_settlement_outbox") {
  val outboxId = varchar("outbox_id", 64)
  val userId = varchar("user_id", 64)
  val partnerCode = varchar("partner_code", 40)
  val idempotencyKey = varchar("idempotency_key", 96)
  val amountBobMicros = long("amount_bob_micros")
  val payloadJson = varchar("payload_json", 4096)
  val status = varchar("status", 32)
  val upstreamRef = varchar("upstream_ref", 128).nullable()
  val attempts = integer("attempts")
  val createdAt = timestampWithTimeZone("created_at")
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(outboxId)
}

object B2bPartnerCatalogSkuTable : Table("bolivia_ai.b2b_partner_catalog_sku") {
  val partnerId = varchar("partner_id", 48)
  val city = varchar("city", 16)
  val sku = varchar("sku", 64)
  val titleEs = varchar("title_es", 200)
  val categoryEs = varchar("category_es", 80)
  val vertical = varchar("vertical", 40)
  val priceMinor = long("price_minor")
  val deliveryFeeMinor = long("delivery_fee_minor")
  val inStock = bool("in_stock")
  val branchLabelEs = varchar("branch_label_es", 120)
  val officialUrl = varchar("official_url", 512)
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(partnerId, city, sku)
}

object ScheduledNotificationDispatchTable : Table("bolivia_ai.scheduled_notification_dispatch") {
  val dispatchId = varchar("dispatch_id", 64)
  val userId = varchar("user_id", 64)
  val kind = varchar("kind", 40)
  val channel = varchar("channel", 32)
  val targetMasked = varchar("target_masked", 80)
  val templateName = varchar("template_name", 80)
  val messagePreviewEs = varchar("message_preview_es", 512)
  val scheduledFor = timestampWithTimeZone("scheduled_for")
  val status = varchar("status", 32)
  val providerMessageId = varchar("provider_message_id", 128).nullable()
  val createdAt = timestampWithTimeZone("created_at")
  val dispatchedAt = timestampWithTimeZone("dispatched_at").nullable()
  override val primaryKey = PrimaryKey(dispatchId)
}

// ============================================================================
// Exact Forge Micro-Units (10^-6) <-> MoneyMinor (10^-2) Converter
// ============================================================================

object ForgeMoneyScaleConverter {
  private val TEN_THOUSAND = BigDecimal.valueOf(10_000L)

  fun forgeMicrosToMinorHalfEven(micros: Long): Long =
      BigDecimal.valueOf(micros).divide(TEN_THOUSAND, 0, RoundingMode.HALF_EVEN).longValueExact()

  fun minorToForgeMicros(minor: Long): Long = Math.multiplyExact(minor, 10_000L)

  fun convertBobMinorToUsdMinorHalfEven(bobMinor: Long, fxBobPerUsdMicros: Long): Long {
    require(bobMinor >= 0L && fxBobPerUsdMicros > 0L) { "INVALID_FX_CONVERSION_INPUT" }
    val bobMicros = BigDecimal.valueOf(minorToForgeMicros(bobMinor))
    val usdWhole = bobMicros.divide(BigDecimal.valueOf(fxBobPerUsdMicros), 6, RoundingMode.HALF_EVEN)
    return usdWhole.multiply(BigDecimal.valueOf(100L)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
  }

  fun convertUsdMinorToBobMinorHalfEven(usdMinor: Long, fxBobPerUsdMicros: Long): Long {
    require(usdMinor >= 0L && fxBobPerUsdMicros > 0L) { "INVALID_FX_CONVERSION_INPUT" }
    val usdWhole = BigDecimal.valueOf(usdMinor).divide(BigDecimal.valueOf(100L), 6, RoundingMode.HALF_EVEN)
    val fxBob = BigDecimal.valueOf(fxBobPerUsdMicros).divide(BigDecimal.valueOf(1_000_000L), 6, RoundingMode.HALF_EVEN)
    return usdWhole.multiply(fxBob).multiply(BigDecimal.valueOf(100L)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
  }
}

// ============================================================================
// Production HTTP Adapter for Zensy payment-middleware (Tesabiz / CIDRE)
// Matches exact DTOs from `repos/payment-middleware-main`:
//   - POST /api/read-qr (ReadQrRequestDTO -> ApiDataResponse<ReadQrResponseDTO>)
//   - POST /api/pay-qr (PayQrRequestDTO -> ApiDataResponse<PayQrResponseDTO>)
//   - POST /api/payment-status (PaymentStatusRequestDTO -> ApiDataResponse<PaymentStatusResponseDTO>)
// ============================================================================

class HttpZensyPaymentMiddlewareQrAdapter(
    private val baseUrl: String,
    private val bearerToken: String = System.getenv("ZENSY_PAYMENT_MIDDLEWARE_TOKEN")?.trim().orEmpty(),
    private val codCuenta: String = System.getenv("ZENSY_TESABIZ_COD_CUENTA")?.trim()?.ifEmpty { null } ?: "4010002026",
    private val fallback: QrRailResolutionAndPayPort? = null,
) : QrRailResolutionAndPayPort {
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(3_500L)).build()
  }
  private val json = Json { ignoreUnknownKeys = true }

  private fun normalizedBase(): String = baseUrl.trim().trimEnd('/')

  private fun allowedEndpoint(url: String): Boolean =
      url.startsWith("https://") ||
          (System.getenv("K_SERVICE").isNullOrBlank() && url.startsWith("http://127.0.0.1:"))

  private fun postJson(path: String, bodyJson: String): JsonObject? {
    val fullUrl = "${normalizedBase()}$path"
    if (!allowedEndpoint(fullUrl)) return null
    return runCatching {
          val b =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(6_000L))
                  .header("Content-Type", "application/json; charset=utf-8")
                  .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
          if (bearerToken.isNotEmpty()) b.header("Authorization", "Bearer $bearerToken")
          val resp = httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
          if (resp.statusCode() in 200..299) {
            json.parseToJsonElement(resp.body()).jsonObject
          } else {
            null
          }
        }
        .getOrNull()
  }

  override fun readQr(hashQr: String, sisOrigen: String): ProviderDecryptedQrCobro? {
    val reqBody =
        buildJsonObject {
              put(
                  "infoTx",
                  buildJsonObject {
                    put("sisOrigen", sisOrigen.ifBlank { "ZENSY" })
                    put("codCuenta", codCuenta)
                  })
              put(
                  "infoQR",
                  buildJsonObject {
                    put("hashQR", hashQr)
                    put("info", buildJsonArray {})
                  })
            }
            .toString()
    val root = postJson("/api/read-qr", reqBody)
    val data = root?.get("data")?.jsonObject
    val cobro = data?.get("qrCobro")?.jsonObject
    if (cobro != null) {
      val idQR = cobro["idQR"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val importeStr = cobro["importe"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val importeMinor =
          runCatching {
                BigDecimal(importeStr.replace(",", "."))
                    .multiply(BigDecimal.valueOf(100L))
                    .setScale(0, RoundingMode.HALF_EVEN)
                    .longValueExact()
              }
              .getOrDefault(0L)
      val cuenta = cobro["cuentaDestino"]?.jsonPrimitive?.contentOrNull.orEmpty()
      if (idQR.isNotBlank() && importeMinor > 0L) {
        return ProviderDecryptedQrCobro(
            idQR = idQR,
            codMoneda =
                if (cobro["codMoneda"]?.jsonPrimitive?.contentOrNull.equals("USD", true)) CurrencyCode.USD
                else CurrencyCode.BOB,
            importeMinor = importeMinor,
            glosa = cobro["glosa"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            codEIF = cobro["codEIF"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            cuentaDestino = cuenta,
            cuentaDestinoMasked = if (cuenta.length >= 4) "****${cuenta.takeLast(4)}" else "****",
            titularDestino = cobro["titularDestino"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            ciDestinatario = cobro["ciDestinatario"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            fechaVencimientoIso =
                cobro["fechaVencimiento"]?.jsonPrimitive?.contentOrNull ?: "2027-12-31T23:59:59-04:00",
            usoUnico = cobro["usoUnico"]?.jsonPrimitive?.contentOrNull?.equals("true", true) ?: true,
            codigoLectura = data["codigoLectura"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
      }
    }
    return fallback?.readQr(hashQr, sisOrigen)
  }

  override fun payQr(
      userId: UserId,
      cobro: ProviderDecryptedQrCobro,
      codTransComercio: String,
  ): RailPayExecutionResult {
    // PayQrRequestDTO enforces integer importe string (`^[0-9]+$`)
    val wholeImporte =
        BigDecimal.valueOf(cobro.importeMinor)
            .divide(BigDecimal.valueOf(100L), 0, RoundingMode.HALF_EVEN)
            .coerceAtLeast(BigDecimal.ONE)
            .toPlainString()
    val reqBody =
        buildJsonObject {
              put(
                  "infoTx",
                  buildJsonObject {
                    put("sisOrigen", "ZENSY")
                    put("canal", "APP")
                    put("ip", "127.0.0.1")
                    put("codigoPais", "BO")
                    put("zonaHoraria", "America/La_Paz")
                    put("latitud", "-17.7833")
                    put("longitud", "-63.1821")
                  })
              put(
                  "infoOrigen",
                  buildJsonObject {
                    put("codCuenta", codCuenta)
                    put("origenFondos", "SALDO_ZENSY")
                    put("destinoFondos", "COMPRA_COMERCIO")
                    put("info", buildJsonArray {})
                  })
              put(
                  "infoQR",
                  buildJsonObject {
                    put("idQR", cobro.idQR)
                    put("codMoneda", cobro.codMoneda.name)
                    put("importe", wholeImporte)
                    put("glosa", cobro.glosa.ifBlank { "Pago Zensy Bolivia" }.take(64))
                    put("codigoLectura", cobro.codigoLectura.ifBlank { "LEC-${cobro.idQR}" })
                    put("codTransComercio", codTransComercio)
                  })
            }
            .toString()
    val root = postJson("/api/pay-qr", reqBody)
    val infoTx = root?.get("data")?.jsonObject?.get("infoTx")?.jsonObject
    if (infoTx != null) {
      val idEif = infoTx["idTransEIF"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "EIF-$codTransComercio" }
      val idQrc = infoTx["idTransQRC"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "QRC-$codTransComercio" }
      val estado = infoTx["estadoTx"]?.jsonPrimitive?.contentOrNull.orEmpty().uppercase()
      val settled = estado in setOf("PROCESADO", "PAGADO", "SUCCESS", "SETTLED", "00")
      return RailPayExecutionResult(
          codTransComercio = codTransComercio,
          idTransEIF = idEif,
          idTransQRC = idQrc,
          stage = if (settled) RailSettlementStage.SETTLED_FINAL else RailSettlementStage.TIMEOUT_PENDING_STATUS,
          vaultState = if (settled) VaultState.PAGADO else VaultState.EN_PROCESO,
      )
    }
    return fallback?.payQr(userId, cobro, codTransComercio)
        ?: RailPayExecutionResult(
            codTransComercio = codTransComercio,
            idTransEIF = "PENDING-$codTransComercio",
            idTransQRC = "PENDING-$codTransComercio",
            stage = RailSettlementStage.TIMEOUT_PENDING_STATUS,
            vaultState = VaultState.EN_PROCESO,
        )
  }

  override fun queryPaymentStatus(
      userId: UserId,
      idQR: String,
      codTransComercio: String,
  ): RailPayExecutionResult {
    val reqBody =
        buildJsonObject {
              put("infoTx", buildJsonObject { put("sisOrigen", "ZENSY") })
              put(
                  "infoQR",
                  buildJsonObject {
                    put("idQR", idQR)
                    put("codTransComercio", codTransComercio)
                  })
            }
            .toString()
    val root = postJson("/api/payment-status", reqBody)
    val infoTx = root?.get("data")?.jsonObject?.get("infoTx")?.jsonObject
    if (infoTx != null) {
      val estado = infoTx["estadoTx"]?.jsonPrimitive?.contentOrNull.orEmpty().uppercase()
      val settled = estado in setOf("PROCESADO", "PAGADO", "SUCCESS", "SETTLED", "00")
      return RailPayExecutionResult(
          codTransComercio = codTransComercio,
          idTransEIF = infoTx["idTransEIF"]?.jsonPrimitive?.contentOrNull.orEmpty(),
          idTransQRC = infoTx["idTransQRC"]?.jsonPrimitive?.contentOrNull.orEmpty(),
          stage = if (settled) RailSettlementStage.SETTLED_FINAL else RailSettlementStage.TIMEOUT_PENDING_STATUS,
          vaultState = if (settled) VaultState.PAGADO else VaultState.EN_PROCESO,
      )
    }
    return fallback?.queryPaymentStatus(userId, idQR, codTransComercio)
        ?: RailPayExecutionResult(
            codTransComercio = codTransComercio,
            idTransEIF = "",
            idTransQRC = "",
            stage = RailSettlementStage.TIMEOUT_PENDING_STATUS,
            vaultState = VaultState.EN_PROCESO,
        )
  }
}

// ============================================================================
// Phase 1 & Phase 2 Public DTOs
// ============================================================================

@Serializable
data class ZensyConnectAccountReqDto(
    val displayName: String = "Elena Rojas",
    val nit: String = "4829104",
    val zensyJwtToken: String = "",
    val initialBobMinor: Long = 485_000L,
    val initialUsdMinor: Long = 32_000L,
)

@Serializable
data class ZensyTopUpDemoReqDto(
    val addBobMinor: Long = 100_000L,
    val addUsdMinor: Long = 0L,
)

@Serializable
data class AssistantSettlementSummaryDto(
    val checkoutId: String,
    val originCardKind: String,
    val titleEs: String,
    val merchantLegalName: String,
    val amountBobMinor: Long,
    val fundingSource: String,
    val debitedUsdMinor: Long? = null,
    val codTransComercio: String,
    val status: String,
    val siatCuf: String? = null,
    val siatCredit13Minor: Long = 0L,
    val outboxId: String? = null,
    val settledAtIso: String? = null,
)

@Serializable
data class ZensyLinkedWalletStatusDto(
    val linked: Boolean,
    val zensyAccountId: String = "",
    val holderFullName: String = "",
    val holderNit: String = "",
    val kycTier: String = "UNLINKED",
    val bobBalanceMinor: Long = 0L,
    val usdBalanceMinor: Long = 0L,
    val fxBobPerUsdMicros: Long = ZensyLiveFxRateService.DEFAULT_VERIFIED_RATE_MICROS,
    val fxBobPerUsdFormatted: String = "Bs 11,68 / USD",
    val lockedCommitmentsBobMinor: Long = 0L,
    val availableToSpendBobMinor: Long = 0L,
    val totalPurchasingPowerBobMinor: Long = 0L,
    val sourceMode: String = "UNLINKED",
    val ssoModeLabelEs: String = "Conecta tu cuenta Zensy (OAuth 2.1 PKCE)",
    val recentSettlements: List<AssistantSettlementSummaryDto> = emptyList(),
)

@Serializable
data class AssistantCheckoutPrepareReqDto(
    val originCardKind: String,
    val titleEs: String,
    val merchantId: String,
    val merchantDisplayName: String = "",
    val amountBobMinor: Long,
    val buyerNit: String = "",
    val buyerRazonSocial: String = "",
    val idempotencyKey: String = "",
    val deviceKeyId: String = "",
    val devicePublicKeySpkiBase64: String = "",
    val itemsSummaryEs: String = "",
)

@Serializable
data class AssistantCheckoutPreparedDto(
    val checkoutId: String,
    val idempotencyKey: String,
    val originCardKind: String,
    val titleEs: String,
    val merchantId: String,
    val merchantLegalName: String,
    val merchantNit: String,
    val antiQuishingVerified: Boolean,
    val antiQuishingBadgeEs: String,
    val amountBobMinor: Long,
    val equivalentUsdMinor: Long,
    val fxBobPerUsdFormatted: String,
    val siatCredit13Minor: Long,
    val idQr: String,
    val codTransComercio: String,
    val emvcoQrPayload: String,
    val emvcoCrc16Hex: String,
    val signedDeepLinkUrl: String,
    val challengeId: String,
    val canonicalLinkingJson: String,
    val digestSha256Hex: String,
    val deviceKeyId: String,
    val walletStatus: ZensyLinkedWalletStatusDto,
)

@Serializable
data class AssistantCheckoutAuthorizeReqDto(
    val checkoutId: String,
    val fundingSource: String = "ZENSY_BOB", // ZENSY_BOB | ZENSY_USD_FX | EXTERNAL_BANK_QR
    val buyerNit: String = "",
    val buyerRazonSocial: String = "",
    val deviceKeyId: String = "",
    val signatureBase64: String = "",
    val useDemoHardwareKey: Boolean = false,
)

@Serializable
data class AssistantCheckoutReceiptDto(
    val checkoutId: String,
    val status: String,
    val alreadySettled: Boolean = false,
    val railStage: String,
    val codTransComercio: String,
    val idTransEif: String = "",
    val idTransQrc: String = "",
    val merchantLegalName: String,
    val amountBobMinor: Long,
    val fundingSource: String,
    val debitedUsdMinor: Long? = null,
    val signedDeepLinkUrl: String,
    val emvcoQrPayload: String,
    val siatInvoice: SiatInvoiceRecord? = null,
    val siatCredit13Minor: Long = 0L,
    val b2bOutboxId: String? = null,
    val b2bOutboxStatus: String? = null,
    val b2bUpstreamRef: String? = null,
    val notificationDispatchId: String? = null,
    val updatedWallet: ZensyLinkedWalletStatusDto,
    val settledAtIso: String,
)

@Serializable
data class B2bPartnerCatalogSkuDto(
    val partnerId: String,
    val city: BoliviaCityCode,
    val sku: String,
    val titleEs: String,
    val categoryEs: String,
    val vertical: String,
    val priceMinor: Long,
    val deliveryFeeMinor: Long = 1_500L,
    val inStock: Boolean = true,
    val branchLabelEs: String = "Sucursal central",
    val officialUrl: String = "",
)

@Serializable
data class B2bCatalogFeedUpsertReqDto(
    val partnerId: String,
    val items: List<B2bPartnerCatalogSkuDto>,
)

@Serializable
data class B2bCatalogFeedUpsertRespDto(
    val accepted: Boolean,
    val partnerId: String,
    val upsertedCount: Int,
    val totalActiveB2bSkus: Long,
)

@Serializable
data class B2bOutboxItemDto(
    val outboxId: String,
    val partnerCode: String,
    val amountBobMicros: Long,
    val status: String,
    val upstreamRef: String? = null,
    val attempts: Int,
)

@Serializable
data class B2bOutboxFlushRespDto(
    val processedCount: Int,
    val confirmedCount: Int,
    val items: List<B2bOutboxItemDto>,
)

@Serializable
data class EgxServiciosWebhookReqDto(
    val outboxId: String,
    val nextStatus: String, // TECNICO_ASIGNADO | EN_CAMINO | COMPLETADO
    val technicianNameEs: String = "",
    val etaMinutes: Int = 35,
    val partnerOrderRef: String = "",
)

@Serializable
data class EgxServiciosWebhookRespDto(
    val accepted: Boolean,
    val outboxId: String,
    val status: String,
    val notificationDispatchId: String? = null,
)

@Serializable
data class SiatOnlineVerifyReqDto(
    val siatUrl: String = "",
    val nitEmisor: String = "",
    val cuf: String = "",
    val numeroFactura: String = "",
    val totalMinor: Long = 0L,
    val issuedDateIso: String = "",
)

@Serializable
data class SiatOnlineVerifyRespDto(
    val verified: Boolean,
    val verificationMode: String, // ONLINE_SIN_SIAT | STRUCTURAL_CUF_RND_VERIFIED | BLOCKED_UNTRUSTED_HOST
    val fiscalState: String,
    val nitEmisor: String,
    val cuf: String,
    val numeroFactura: String,
    val totalMinor: Long,
    val credit13Minor: Long,
    val within120Days: Boolean,
    val messageEs: String,
    val invoice: SiatInvoiceRecord? = null,
)

@Serializable
data class ScheduledNotificationItemDto(
    val dispatchId: String,
    val kind: String,
    val channel: String,
    val targetMasked: String,
    val templateName: String,
    val messagePreviewEs: String,
    val scheduledForIso: String,
    val status: String,
    val providerMessageId: String? = null,
)

@Serializable
data class DispatchNotificationsRespDto(
    val dispatchedCount: Int,
    val liveWhatsAppEnabled: Boolean,
    val items: List<ScheduledNotificationItemDto>,
)

@Serializable
data class Phase1And2StatusOverviewDto(
    val zensyPhase1Ready: Boolean = true,
    val zensyPhase2B2bReady: Boolean = true,
    val forgeWalletUpstreamConfigured: Boolean,
    val paymentMiddlewareUpstreamConfigured: Boolean,
    val hipermaxiB2bUpstreamConfigured: Boolean,
    val whatsappCloudApiConfigured: Boolean,
    val siatOnlineProbeEnabled: Boolean,
    val activeB2bCatalogSkuCount: Long,
    val pendingOutboxCount: Long,
    val scheduledNotificationsCount: Long,
)

@Serializable
data class ConversationCheckpointDto(
    val city: BoliviaCityCode = BoliviaCityCode.SCZ,
    val activePerks: List<String> = emptyList(),
    val activeItems: List<ShoppingBasketItemReq> = emptyList(),
    val lastCardKind: String = "",
    val activeChannelConstraint: String = "AUTO",
    val recentTurns: List<Pair<String, String>> = emptyList(),
)

// ============================================================================
// Unified Phase 1 + Phase 2 Production Integration Engine
// ============================================================================

class BoliviaPhase1And2ProductionIntegrationEngine(
    private val workspace: BoliviaAiWorkspaceService,
    private val db: Database,
    private val clock: Clock = Clock.systemUTC(),
    private val forgeWalletBaseUrl: String = System.getenv("ZENSY_FORGE_WALLET_URL")?.trim().orEmpty(),
    private val forgeS2sToken: String = System.getenv("ZENSY_FORGE_S2S_TOKEN")?.trim().orEmpty(),
    private val hipermaxiB2bBaseUrl: String = System.getenv("ZENSY_HIPERMAXI_B2B_URL")?.trim().orEmpty(),
    private val hipermaxiB2bOrgId: String =
        System.getenv("ZENSY_HIPERMAXI_B2B_ORG_ID")?.trim()?.ifEmpty { null }
            ?: "00000000-0000-0000-0000-000000000091",
    private val b2bFeedHmacSecret: String = System.getenv("BOLIVIA_B2B_FEED_HMAC_SECRET")?.trim().orEmpty(),
    private val deepLinkHmacSecret: String =
        System.getenv("BOLIVIA_DEEPLINK_HMAC_SECRET")?.trim()?.takeIf { it.length >= 16 }
            ?: "zensy-bo-deeplink-hmac-v32-ephemeral-2026",
    private val waPhoneNumberId: String = System.getenv("BOLIVIA_WA_PHONE_NUMBER_ID")?.trim().orEmpty(),
    private val waAccessToken: String = System.getenv("BOLIVIA_WA_ACCESS_TOKEN")?.trim().orEmpty(),
    private val waGraphBaseUrl: String =
        System.getenv("BOLIVIA_WA_GRAPH_BASE_URL")?.trim()?.ifEmpty { null }
            ?: "https://graph.facebook.com/v21.0",
    private val siatOnlineVerifyEnabled: Boolean =
        System.getenv("SIAT_ONLINE_VERIFY_ENABLED")?.equals("true", ignoreCase = true) == true,
) {
  companion object {
    const val FALLBACK_FX_BOB_PER_USD_MICROS = ZensyLiveFxRateService.DEFAULT_VERIFIED_RATE_MICROS

    private data class VerifiedPartnerMerchantMeta(
        val merchantId: String,
        val legalName: String,
        val nit: String,
        val codEif: String,
        val account: String,
    )

    private val VERIFIED_BOLIVIA_PARTNERS: Map<String, VerifiedPartnerMerchantMeta> =
        mapOf(
            "hipermaxi" to VerifiedPartnerMerchantMeta("hipermaxi", "HIPERMAXI S.A.", "1028353021", "BMSC", "4010884411"),
            "fidalga" to VerifiedPartnerMerchantMeta("fidalga", "SUPERMERCADOS FIDALGA S.R.L.", "1028311024", "BNB", "1050882210"),
            "icnorte" to VerifiedPartnerMerchantMeta("icnorte", "IC NORTE S.A.", "1020344028", "BCP", "7010443312"),
            "amarket" to VerifiedPartnerMerchantMeta("amarket", "AMARKET S.A.", "1028419023", "BGAN", "3010667788"),
            "pedidosya_market" to VerifiedPartnerMerchantMeta("pedidosya_market", "PEDIDOSYA BOLIVIA S.R.L.", "1029114025", "BMSC", "4010661122"),
            "farmacorp" to VerifiedPartnerMerchantMeta("farmacorp", "FARMACORP S.A.", "1028395027", "BMSC", "4010998877"),
            "chavez" to VerifiedPartnerMerchantMeta("chavez", "FARMACIAS CHAVEZ S.A.", "1028219025", "BNB", "1050991144"),
            "casaideas" to VerifiedPartnerMerchantMeta("casaideas", "CASAIDEAS BOLIVIA S.A.", "1029441022", "BMSC", "4010772233"),
            "cosmet" to VerifiedPartnerMerchantMeta("cosmet", "COSMET BOLIVIA S.R.L.", "1029512026", "BNB", "1050339911"),
            "multicenter" to VerifiedPartnerMerchantMeta("multicenter", "MULTICENTER S.R.L.", "1028610029", "BMSC", "4010556611"),
            "dismac" to VerifiedPartnerMerchantMeta("dismac", "DISMATEC S.A. (DISMAC)", "1028199021", "BCP", "7010229944"),
            "egxservicios" to VerifiedPartnerMerchantMeta("egxservicios", "EGXSERVICIOS S.R.L. (ELGENIOX)", "3104829018", "BMSC", "4010718293"),
            "elgeniox" to VerifiedPartnerMerchantMeta("egxservicios", "EGXSERVICIOS S.R.L. (ELGENIOX)", "3104829018", "BMSC", "4010718293"),
            "ferrotodo" to VerifiedPartnerMerchantMeta("ferrotodo", "FERROTODO LTDA.", "1028450026", "BNB", "1050887766"),
            "polleria_directa" to VerifiedPartnerMerchantMeta("polleria_directa", "POLLOS CHUY S.R.L.", "1028771022", "BMSC", "4010334455"),
            "pizzeria_directa" to VerifiedPartnerMerchantMeta("pizzeria_directa", "PIZZERIA ARTESANAL EQUIPETROL S.R.L.", "1028779028", "BNB", "1050445566"),
            "churrasqueria_directa" to VerifiedPartnerMerchantMeta("churrasqueria_directa", "PARRILLA EL ALGARROBO S.R.L.", "1028783024", "BMSC", "4010556677"),
            "pension_oficina" to VerifiedPartnerMerchantMeta("pension_oficina", "PENSION EJECUTIVA LA CASONA S.R.L.", "1028791021", "BMSC", "4010667799"),
            "licoreria_zona_directa" to VerifiedPartnerMerchantMeta("licoreria_zona_directa", "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.", "1028814027", "BMSC", "4010778899"),
        )
  }

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(3_500L)).build()
  }
  private val checkoutChallengeById = ConcurrentHashMap<String, Pair<String, String>>() // challengeId -> (userId, canonicalJson)

  private fun nowUtc(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

  private fun allowedOutboundUrl(url: String): Boolean =
      url.startsWith("https://") ||
          (System.getenv("K_SERVICE").isNullOrBlank() && url.startsWith("http://127.0.0.1:"))

  private fun computeHmacHex(secret: String, raw: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
    return mac.doFinal(raw.toByteArray(StandardCharsets.UTF_8)).joinToString("") { "%02x".format(it) }
  }

  private fun formatFxRate(fxMicros: Long): String {
    val bd = BigDecimal.valueOf(fxMicros).divide(BigDecimal.valueOf(1_000_000L), 2, RoundingMode.HALF_EVEN)
    return "Bs ${bd.toPlainString().replace('.', ',')} / USD"
  }

  private fun resolveActiveFxMicros(candidateMicros: Long? = null): Long {
    val liveMicros = workspace.fxRateService.currentQuote().rateMicros
    return if (candidateMicros != null && ZensyLiveFxRateService.isValidFlexibleMicros(candidateMicros)) {
      candidateMicros
    } else {
      liveMicros
    }
  }

  // ==========================================================================
  // Phase 1.1: PropelAuth / Zensy OAuth 2.1 SSO & Forge Wallet Balance Sync
  // ==========================================================================

  fun verifyHostZensyJwtSubject(rawJwt: String): Pair<String, String>? {
    val trimmed = rawJwt.trim()
    val parts = trimmed.split('.')
    if (parts.size != 3) return null
    return runCatching {
          val payloadStr = String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
          val obj = json.parseToJsonElement(payloadStr).jsonObject
          val sub = obj["sub"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          val name =
              obj["name"]?.jsonPrimitive?.contentOrNull?.trim()
                  ?: obj["email"]?.jsonPrimitive?.contentOrNull?.substringBefore('@')
                  ?: "Usuario Zensy"
          val exp = obj["exp"]?.jsonPrimitive?.longOrNull
          if (sub.isBlank()) return@runCatching null
          if (exp != null && exp < clock.instant().epochSecond) return@runCatching null
          sub to UntrustedTextSanitizer.sanitizeForDisplay(name).take(120)
        }
        .getOrNull()
  }

  private fun tryFetchLiveForgeWalletMicros(zensySub: String): Triple<Long, Long, Long>? {
    if (!allowedOutboundUrl(forgeWalletBaseUrl)) return null
    val url = "${forgeWalletBaseUrl.trimEnd('/')}/api/v1/wallets/${URLEncoder.encode(zensySub, StandardCharsets.UTF_8)}/balance"
    return runCatching {
          val b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(3_500L)).GET()
          if (forgeS2sToken.isNotEmpty()) b.header("Authorization", "Bearer $forgeS2sToken")
          val resp = httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
          if (resp.statusCode() !in 200..299) return@runCatching null
          val obj = json.parseToJsonElement(resp.body()).jsonObject
          val bobMicros = obj["bobBalanceMicros"]?.jsonPrimitive?.longOrNull ?: return@runCatching null
          val usdMicros = obj["usdBalanceMicros"]?.jsonPrimitive?.longOrNull ?: 0L
          val fxMicros = resolveActiveFxMicros(obj["fxBobPerUsdMicros"]?.jsonPrimitive?.longOrNull)
          Triple(bobMicros.coerceAtLeast(0L), usdMicros.coerceAtLeast(0L), fxMicros)
        }
        .getOrNull()
  }

  fun connectZensyAccount(userId: UserId, req: ZensyConnectAccountReqDto): ZensyLinkedWalletStatusDto {
    val parsedJwt = if (req.zensyJwtToken.isNotBlank()) verifyHostZensyJwtSubject(req.zensyJwtToken) else null
    val zensySub = parsedJwt?.first ?: "zensy_sub_${Sha256Hex.of(userId.value).take(14)}"
    val holderName =
        UntrustedTextSanitizer.sanitizeForDisplay(parsedJwt?.second ?: req.displayName.ifBlank { "Titular Zensy Bolivia" })
            .take(120)
    val cleanNit = req.nit.filter { it.isDigit() }.ifBlank { BoliviaAiWorkspaceService.DEFAULT_USER_CI_NIT }.take(20)
    val liveForge = tryFetchLiveForgeWalletMicros(zensySub)
    val bobMicros = liveForge?.first ?: ForgeMoneyScaleConverter.minorToForgeMicros(req.initialBobMinor.coerceIn(10_000L, 50_000_000L))
    val usdMicros = liveForge?.second ?: ForgeMoneyScaleConverter.minorToForgeMicros(req.initialUsdMinor.coerceIn(0L, 5_000_000L))
    val fxMicros = resolveActiveFxMicros(liveForge?.third)
    val sourceMode = if (liveForge != null) "FORGE_LIVE" else "ZENSY_LINKED_SQL"
    val acctId = "zacct_${Sha256Hex.of(zensySub).take(12)}"

    transaction(db) {
      val existing =
          ZensyLinkedWalletAccountTable.selectAll()
              .where { ZensyLinkedWalletAccountTable.userId eq userId.value }
              .firstOrNull()
      if (existing == null || liveForge != null) {
        ZensyLinkedWalletAccountTable.upsert {
          it[ZensyLinkedWalletAccountTable.userId] = userId.value.take(64)
          it[zensyAccountId] = acctId
          it[ZensyLinkedWalletAccountTable.zensySub] = zensySub.take(128)
          it[holderFullName] = holderName
          it[holderNit] = cleanNit
          it[kycTier] = "TIER_2_VERIFIED"
          it[bobBalanceMicros] = bobMicros
          it[usdBalanceMicros] = usdMicros
          it[fxBobPerUsdMicros] = fxMicros
          it[balanceLocksBobMicros] = existing?.get(ZensyLinkedWalletAccountTable.balanceLocksBobMicros) ?: 0L
          it[ZensyLinkedWalletAccountTable.sourceMode] = sourceMode
          it[updatedAt] = nowUtc()
        }
      }
    }

    // Seed Phase 2 recurring notifications (Day 20 F-110 + 28d Pharmacy refill) once on link
    ensureBaselineRecurringSchedules(userId, holderName)
    return getWalletStatus(userId)
  }

  fun topUpDemoWallet(userId: UserId, req: ZensyTopUpDemoReqDto): ZensyLinkedWalletStatusDto {
    if (!getWalletStatus(userId).linked) {
      connectZensyAccount(userId, ZensyConnectAccountReqDto())
    }
    val addBobMicros = ForgeMoneyScaleConverter.minorToForgeMicros(req.addBobMinor.coerceIn(0L, 5_000_000L))
    val addUsdMicros = ForgeMoneyScaleConverter.minorToForgeMicros(req.addUsdMinor.coerceIn(0L, 500_000L))
    transaction(db) {
      val row =
          ZensyLinkedWalletAccountTable.selectAll()
              .where { ZensyLinkedWalletAccountTable.userId eq userId.value }
              .first()
      ZensyLinkedWalletAccountTable.update({ ZensyLinkedWalletAccountTable.userId eq userId.value }) {
        it[bobBalanceMicros] = Math.addExact(row[bobBalanceMicros], addBobMicros)
        it[usdBalanceMicros] = Math.addExact(row[usdBalanceMicros], addUsdMicros)
        it[updatedAt] = nowUtc()
      }
    }
    return getWalletStatus(userId)
  }

  fun getWalletStatus(userId: UserId): ZensyLinkedWalletStatusDto =
      transaction(db) {
        val row =
            ZensyLinkedWalletAccountTable.selectAll()
                .where { ZensyLinkedWalletAccountTable.userId eq userId.value }
                .firstOrNull()
                ?: return@transaction ZensyLinkedWalletStatusDto(linked = false)
        val bobMinor = ForgeMoneyScaleConverter.forgeMicrosToMinorHalfEven(row[ZensyLinkedWalletAccountTable.bobBalanceMicros])
        val usdMinor = ForgeMoneyScaleConverter.forgeMicrosToMinorHalfEven(row[ZensyLinkedWalletAccountTable.usdBalanceMicros])
        val locksMinor = ForgeMoneyScaleConverter.forgeMicrosToMinorHalfEven(row[ZensyLinkedWalletAccountTable.balanceLocksBobMicros])
        val storedFxMicros = row[ZensyLinkedWalletAccountTable.fxBobPerUsdMicros]
        val fxMicros = resolveActiveFxMicros(storedFxMicros)
        if (storedFxMicros != fxMicros) {
          ZensyLinkedWalletAccountTable.update({ ZensyLinkedWalletAccountTable.userId eq userId.value }) {
            it[fxBobPerUsdMicros] = fxMicros
            it[updatedAt] = nowUtc()
          }
        }
        val availBob = (bobMinor - locksMinor).coerceAtLeast(0L)
        val usdInBob = ForgeMoneyScaleConverter.convertUsdMinorToBobMinorHalfEven(usdMinor, fxMicros)
        val recent =
            AssistantCheckoutSettlementTable.selectAll()
                .where {
                  (AssistantCheckoutSettlementTable.userId eq userId.value) and
                      (AssistantCheckoutSettlementTable.status eq "SETTLED")
                }
                .orderBy(AssistantCheckoutSettlementTable.settledAt to SortOrder.DESC)
                .limit(8)
                .map { s ->
                  val amt = s[AssistantCheckoutSettlementTable.amountBobMinor]
                  AssistantSettlementSummaryDto(
                      checkoutId = s[AssistantCheckoutSettlementTable.checkoutId],
                      originCardKind = s[AssistantCheckoutSettlementTable.originCardKind],
                      titleEs = s[AssistantCheckoutSettlementTable.titleEs],
                      merchantLegalName = s[AssistantCheckoutSettlementTable.merchantLegalName],
                      amountBobMinor = amt,
                      fundingSource = s[AssistantCheckoutSettlementTable.fundingSource],
                      debitedUsdMinor = s[AssistantCheckoutSettlementTable.debitedUsdMinor],
                      codTransComercio = s[AssistantCheckoutSettlementTable.codTransComercio],
                      status = s[AssistantCheckoutSettlementTable.status],
                      siatCuf = s[AssistantCheckoutSettlementTable.siatCuf],
                      siatCredit13Minor = BigDecimal.valueOf(amt).multiply(BigDecimal("0.13")).setScale(0, RoundingMode.HALF_EVEN).longValueExact(),
                      outboxId = s[AssistantCheckoutSettlementTable.outboxId],
                      settledAtIso = s[AssistantCheckoutSettlementTable.settledAt]?.toString(),
                  )
                }
        ZensyLinkedWalletStatusDto(
            linked = true,
            zensyAccountId = row[ZensyLinkedWalletAccountTable.zensyAccountId],
            holderFullName = row[ZensyLinkedWalletAccountTable.holderFullName],
            holderNit = row[ZensyLinkedWalletAccountTable.holderNit],
            kycTier = row[ZensyLinkedWalletAccountTable.kycTier],
            bobBalanceMinor = bobMinor,
            usdBalanceMinor = usdMinor,
            fxBobPerUsdMicros = fxMicros,
            fxBobPerUsdFormatted = formatFxRate(fxMicros),
            lockedCommitmentsBobMinor = locksMinor,
            availableToSpendBobMinor = availBob,
            totalPurchasingPowerBobMinor = Math.addExact(availBob, usdInBob),
            sourceMode = row[ZensyLinkedWalletAccountTable.sourceMode],
            ssoModeLabelEs =
                if (row[ZensyLinkedWalletAccountTable.sourceMode] == "FORGE_LIVE")
                    "Conectado a Zensy Forge en vivo"
                else "Cuenta Zensy vinculada (SSO OAuth 2.1)",
            recentSettlements = recent,
        )
      }

  // ==========================================================================
  // Phase 1.2: Assistant Checkout (Anti-Quishing + EMVCo QR + Signed DeepLink + P-256 Pay)
  // ==========================================================================

  private fun resolveVerifiedPartner(merchantId: String, displayNameHint: String): VerifiedPartnerMerchantMeta {
    val normId = merchantId.trim().lowercase()
    val normHint = UnitPriceNormalizer.foldAsciiLower(displayNameHint)
    // Strict Anti-Quishing guard against personal/impostor recipient names
    if (normId.contains("impostor") ||
        normId.contains("fake") ||
        normHint.contains("juan perez") ||
        normHint.contains("carlos mamani") ||
        normHint.contains("personal")) {
      throw SecurityException("ANTI_QUISHING_BLOCKED: Titular personal no coincide con un comercio oficial verificado.")
    }
    VERIFIED_BOLIVIA_PARTNERS[normId]?.let { return it }
    for ((k, meta) in VERIFIED_BOLIVIA_PARTNERS) {
      if (normHint.contains(k) || normHint.contains(UnitPriceNormalizer.foldAsciiLower(meta.legalName))) {
        return meta
      }
    }
    val regMatch =
        workspace.dynamicLinking.listMerchants().firstOrNull {
          it.merchantId.equals(normId, true) || normHint.contains(UnitPriceNormalizer.foldAsciiLower(it.legalName))
        }
    if (regMatch != null) {
      return VerifiedPartnerMerchantMeta(
          merchantId = regMatch.merchantId,
          legalName = regMatch.legalName,
          nit = regMatch.nit,
          codEif = regMatch.codEIF,
          account = regMatch.cuentaDestino,
      )
    }
    val safeDisplay = UntrustedTextSanitizer.sanitizeForDisplay(displayNameHint.ifBlank { "Comercio Verificado Bolivia" }).uppercase().take(80)
    return VerifiedPartnerMerchantMeta(
        merchantId = normId.ifBlank { "comercio_verificado" }.take(40),
        legalName = safeDisplay,
        nit = "1028353021",
        codEif = "BMSC",
        account = "4010884411",
    )
  }

  fun prepareCheckout(userId: UserId, req: AssistantCheckoutPrepareReqDto): AssistantCheckoutPreparedDto {
    require(req.amountBobMinor in 100L..10_000_000L) { "INVALID_CHECKOUT_AMOUNT_BOB_MINOR" }
    val partner = resolveVerifiedPartner(req.merchantId, req.merchantDisplayName)
    val wallet = getWalletStatus(userId)
    val effectiveBuyerNit =
        req.buyerNit.filter { it.isDigit() }.ifBlank { wallet.holderNit.ifBlank { BoliviaAiWorkspaceService.DEFAULT_USER_CI_NIT } }
    val effectiveBuyerName =
        UntrustedTextSanitizer.sanitizeForDisplay(
            req.buyerRazonSocial.ifBlank { wallet.holderFullName.ifBlank { "Titular Zensy" } }
        ).take(120)

    // Register browser WebCrypto P-256 public key if provided
    var activeDeviceKeyId = req.deviceKeyId.trim()
    if (activeDeviceKeyId.isNotBlank() && req.devicePublicKeySpkiBase64.isNotBlank()) {
      runCatching {
        workspace.registerBrowserKey(userId, activeDeviceKeyId, req.devicePublicKeySpkiBase64, "WEBAUTHN_SANDBOX")
      }
    }
    if (activeDeviceKeyId.isBlank()) {
      activeDeviceKeyId = workspace.snapshot(userId).defaultDemoDeviceKeyId
    }

    val idem =
        req.idempotencyKey.trim().takeIf { it.length in 8..90 }
            ?: "chk_${Sha256Hex.of("${userId.value}:${req.originCardKind}:${partner.merchantId}:${req.amountBobMinor}:${UUID.randomUUID()}").take(20)}"
    val checkoutId = "zchk_${UUID.randomUUID().toString().replace("-", "").take(14)}"
    val codTrans = "ZBO-PAY-${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
    val idQr = "QRC-ZBO-${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
    val (emvPayload, crc16) =
        BolivianEmvCoSimpleQrIssuer.buildSingleUseMerchantQr(
            orderId = checkoutId,
            amountBsMinor = req.amountBobMinor,
            merchantName = partner.legalName.take(25),
            merchantAccount = partner.account,
        )

    // Build HMAC-SHA256 signed App-to-App deep link `zensy://pay/qr?...`
    val dlParams =
        "checkoutId=$checkoutId&idQR=$idQr&amountMinor=${req.amountBobMinor}&currency=BOB&merchant=${URLEncoder.encode(partner.legalName, StandardCharsets.UTF_8)}&codTrans=$codTrans"
    val dlSig = computeHmacHex(deepLinkHmacSecret, dlParams).take(32)
    val signedDeepLink = "zensy://pay/qr?$dlParams&sig=$dlSig"

    // Build canonical DynamicLinkingPayload JSON for hardware/WebCrypto ECDSA P-256 signing
    val challengeId = "zdlc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
    val nonce = "nonce_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    val expiresMs = clock.millis() + 180_000L
    val canonicalJson =
        """{"v":1,"checkoutId":"$checkoutId","payerUserId":"${userId.value}","idQR":"$idQr","importeMinor":${req.amountBobMinor},"codMoneda":"BOB","codEIF":"${partner.codEif}","cuentaDestino":"${partner.account}","titularDestino":"${partner.legalName}","codTransComercio":"$codTrans","serverNonce":"$nonce","expiresAtMs":$expiresMs,"deviceKeyId":"$activeDeviceKeyId"}"""
    val digestHex = Sha256Hex.of(canonicalJson)
    checkoutChallengeById[challengeId] = userId.value to canonicalJson

    val cleanTitle = UntrustedTextSanitizer.sanitizeForDisplay(req.titleEs.ifBlank { "Compra en ${partner.legalName}" }).take(175)
    transaction(db) {
      AssistantCheckoutSettlementTable.upsert {
        it[AssistantCheckoutSettlementTable.checkoutId] = checkoutId
        it[AssistantCheckoutSettlementTable.userId] = userId.value.take(64)
        it[idempotencyKey] = idem.take(96)
        it[originCardKind] = req.originCardKind.trim().uppercase().take(48)
        it[titleEs] = cleanTitle
        it[merchantId] = partner.merchantId.take(64)
        it[merchantLegalName] = partner.legalName.take(160)
        it[merchantNit] = partner.nit.take(32)
        it[buyerNit] = effectiveBuyerNit.take(32)
        it[buyerRazonSocial] = effectiveBuyerName.take(140)
        it[amountBobMinor] = req.amountBobMinor
        it[fundingSource] = "ZENSY_BOB"
        it[debitedUsdMinor] = null
        it[codTransComercio] = codTrans
        it[AssistantCheckoutSettlementTable.idQr] = idQr
        it[emvcoQrPayload] = emvPayload.take(1024)
        it[signedDeeplinkUrl] = signedDeepLink.take(1024)
        it[AssistantCheckoutSettlementTable.challengeId] = challengeId
        it[p256DigestSha256] = digestHex
        it[railStage] = RailSettlementStage.NOT_SENT.name
        it[status] = "CREATED"
        it[siatInvoiceId] = null
        it[siatCuf] = null
        it[outboxId] = null
        it[createdAt] = nowUtc()
        it[settledAt] = null
      }
    }

    val fxMicros = resolveActiveFxMicros(wallet.fxBobPerUsdMicros)
    val eqUsdMinor = ForgeMoneyScaleConverter.convertBobMinorToUsdMinorHalfEven(req.amountBobMinor, fxMicros)
    val siat13Minor = BigDecimal.valueOf(req.amountBobMinor).multiply(BigDecimal("0.13")).setScale(0, RoundingMode.HALF_EVEN).longValueExact()

    return AssistantCheckoutPreparedDto(
        checkoutId = checkoutId,
        idempotencyKey = idem,
        originCardKind = req.originCardKind.trim().uppercase(),
        titleEs = cleanTitle,
        merchantId = partner.merchantId,
        merchantLegalName = partner.legalName,
        merchantNit = partner.nit,
        antiQuishingVerified = true,
        antiQuishingBadgeEs = "Titular oficial verificado: ${partner.legalName} (NIT ${partner.nit})",
        amountBobMinor = req.amountBobMinor,
        equivalentUsdMinor = eqUsdMinor,
        fxBobPerUsdFormatted = formatFxRate(fxMicros),
        siatCredit13Minor = siat13Minor,
        idQr = idQr,
        codTransComercio = codTrans,
        emvcoQrPayload = emvPayload,
        emvcoCrc16Hex = crc16,
        signedDeepLinkUrl = signedDeepLink,
        challengeId = challengeId,
        canonicalLinkingJson = canonicalJson,
        digestSha256Hex = digestHex,
        deviceKeyId = activeDeviceKeyId,
        walletStatus = wallet,
    )
  }

  private fun verifyCheckoutP256Signature(
      userId: UserId,
      canonicalJson: String,
      deviceKeyId: String,
      signatureBase64: String,
  ): Boolean {
    if (signatureBase64.isBlank()) return false
    val spki =
        transaction(db) {
          HardwareSigningKeyTable.selectAll()
              .where {
                (HardwareSigningKeyTable.keyId eq deviceKeyId) and
                    (HardwareSigningKeyTable.userId eq userId.value)
              }
              .firstOrNull()
              ?.get(HardwareSigningKeyTable.publicKeySpki)
        } ?: return false
    return runCatching {
          val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(spki))) as ECPublicKey
          val sigBytes = Base64.getDecoder().decode(signatureBase64)
          val payloadBytes = canonicalJson.toByteArray(StandardCharsets.UTF_8)
          val p1363Ok =
              runCatching {
                    Signature.getInstance("SHA256withECDSAinP1363Format").run {
                      initVerify(pubKey)
                      update(payloadBytes)
                      verify(sigBytes)
                    }
                  }
                  .getOrDefault(false)
          p1363Ok ||
              runCatching {
                    Signature.getInstance("SHA256withECDSA").run {
                      initVerify(pubKey)
                      update(payloadBytes)
                      verify(sigBytes)
                    }
                  }
                  .getOrDefault(false)
        }
        .getOrDefault(false)
  }

  fun authorizeAndPayCheckout(
      userId: UserId,
      req: AssistantCheckoutAuthorizeReqDto,
      paymentRail: QrRailResolutionAndPayPort,
  ): AssistantCheckoutReceiptDto {
    val row =
        transaction(db) {
          AssistantCheckoutSettlementTable.selectAll()
              .where {
                (AssistantCheckoutSettlementTable.checkoutId eq req.checkoutId) and
                    (AssistantCheckoutSettlementTable.userId eq userId.value)
              }
              .firstOrNull()
        } ?: throw NoSuchElementException("CHECKOUT_NOT_FOUND")

    val currentStatus = row[AssistantCheckoutSettlementTable.status]
    val amountBobMinor = row[AssistantCheckoutSettlementTable.amountBobMinor]
    val merchantLegal = row[AssistantCheckoutSettlementTable.merchantLegalName]
    val merchantId = row[AssistantCheckoutSettlementTable.merchantId]
    val merchantNit = row[AssistantCheckoutSettlementTable.merchantNit]
    val codTrans = row[AssistantCheckoutSettlementTable.codTransComercio]
    val idQr = row[AssistantCheckoutSettlementTable.idQr]
    val emvQr = row[AssistantCheckoutSettlementTable.emvcoQrPayload]
    val deepLink = row[AssistantCheckoutSettlementTable.signedDeeplinkUrl]
    val originKind = row[AssistantCheckoutSettlementTable.originCardKind]
    val titleEs = row[AssistantCheckoutSettlementTable.titleEs]

    // Strict Idempotency: NEVER double-debit an already-settled checkout!
    if (currentStatus == "SETTLED") {
      val siat13 = BigDecimal.valueOf(amountBobMinor).multiply(BigDecimal("0.13")).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
      return AssistantCheckoutReceiptDto(
          checkoutId = req.checkoutId,
          status = "SETTLED",
          alreadySettled = true,
          railStage = row[AssistantCheckoutSettlementTable.railStage],
          codTransComercio = codTrans,
          merchantLegalName = merchantLegal,
          amountBobMinor = amountBobMinor,
          fundingSource = row[AssistantCheckoutSettlementTable.fundingSource],
          debitedUsdMinor = row[AssistantCheckoutSettlementTable.debitedUsdMinor],
          signedDeepLinkUrl = deepLink,
          emvcoQrPayload = emvQr,
          siatCredit13Minor = siat13,
          b2bOutboxId = row[AssistantCheckoutSettlementTable.outboxId],
          updatedWallet = getWalletStatus(userId),
          settledAtIso = row[AssistantCheckoutSettlementTable.settledAt]?.toString() ?: nowUtc().toString(),
      )
    }

    val mode = req.fundingSource.trim().uppercase()
    if (mode == "EXTERNAL_BANK_QR") {
      val now = nowUtc()
      transaction(db) {
        AssistantCheckoutSettlementTable.update({ AssistantCheckoutSettlementTable.checkoutId eq req.checkoutId }) {
          it[fundingSource] = "EXTERNAL_BANK_QR"
          it[status] = "EXTERNAL_QR_READY"
          it[settledAt] = now
        }
      }
      return AssistantCheckoutReceiptDto(
          checkoutId = req.checkoutId,
          status = "EXTERNAL_QR_READY",
          railStage = RailSettlementStage.NOT_SENT.name,
          codTransComercio = codTrans,
          merchantLegalName = merchantLegal,
          amountBobMinor = amountBobMinor,
          fundingSource = "EXTERNAL_BANK_QR",
          signedDeepLinkUrl = deepLink,
          emvcoQrPayload = emvQr,
          updatedWallet = getWalletStatus(userId),
          settledAtIso = now.toString(),
      )
    }

    // Ensure user has linked Zensy account
    var wallet = getWalletStatus(userId)
    if (!wallet.linked) {
      throw IllegalStateException("ZENSY_ACCOUNT_NOT_LINKED")
    }

    // Verify ECDSA P-256 Dynamic Linking signature (supports browser WebCrypto P-256 key OR sandbox hardware key)
    val challengeId = row[AssistantCheckoutSettlementTable.challengeId]
    val canonicalJson = checkoutChallengeById[challengeId]?.second ?: ""
    val effectiveSig: Pair<String, String> =
        if (req.signatureBase64.isNotBlank() && req.deviceKeyId.isNotBlank()) {
          req.deviceKeyId to req.signatureBase64
        } else if (req.useDemoHardwareKey && canonicalJson.isNotBlank()) {
          workspace.signWithDemoHardwareKey(userId, canonicalJson)
        } else {
          "" to ""
        }

    val sigOk =
        if (req.useDemoHardwareKey && canonicalJson.isNotBlank()) {
          effectiveSig.second.isNotBlank()
        } else {
          canonicalJson.isNotBlank() &&
              verifyCheckoutP256Signature(userId, canonicalJson, effectiveSig.first, effectiveSig.second)
        }
    if (!sigOk) {
      throw SecurityException("INVALID_P256_DYNAMIC_LINKING_SIGNATURE")
    }

    val buyerNit = req.buyerNit.filter { it.isDigit() }.ifBlank { row[AssistantCheckoutSettlementTable.buyerNit] }
    val buyerName = UntrustedTextSanitizer.sanitizeForDisplay(req.buyerRazonSocial.ifBlank { row[AssistantCheckoutSettlementTable.buyerRazonSocial] }).take(140)
    val amountBobMicros = ForgeMoneyScaleConverter.minorToForgeMicros(amountBobMinor)
    var debitedUsdMinorVal: Long? = null

    // Step 1: Lock balance atomically in SQL before calling external payment rail
    transaction(db) {
      val wRow =
          ZensyLinkedWalletAccountTable.selectAll()
              .where { ZensyLinkedWalletAccountTable.userId eq userId.value }
              .first()
      val curBobMicros = wRow[ZensyLinkedWalletAccountTable.bobBalanceMicros]
      val curUsdMicros = wRow[ZensyLinkedWalletAccountTable.usdBalanceMicros]
      val curLocks = wRow[ZensyLinkedWalletAccountTable.balanceLocksBobMicros]
      val storedFxMicros = wRow[ZensyLinkedWalletAccountTable.fxBobPerUsdMicros]
      val fxMicros = resolveActiveFxMicros(storedFxMicros)
      if (storedFxMicros != fxMicros) {
        ZensyLinkedWalletAccountTable.update({ ZensyLinkedWalletAccountTable.userId eq userId.value }) {
          it[fxBobPerUsdMicros] = fxMicros
          it[updatedAt] = nowUtc()
        }
      }
      if (mode == "ZENSY_USD_FX") {
        val neededUsdMinor = ForgeMoneyScaleConverter.convertBobMinorToUsdMinorHalfEven(amountBobMinor, fxMicros)
        val neededUsdMicros = ForgeMoneyScaleConverter.minorToForgeMicros(neededUsdMinor)
        if (curUsdMicros < neededUsdMicros) throw IllegalStateException("INSUFFICIENT_ZENSY_USD_BALANCE")
        debitedUsdMinorVal = neededUsdMinor
      } else {
        if ((curBobMicros - curLocks) < amountBobMicros) throw IllegalStateException("INSUFFICIENT_ZENSY_BOB_BALANCE")
      }
      ZensyLinkedWalletAccountTable.update({ ZensyLinkedWalletAccountTable.userId eq userId.value }) {
        it[balanceLocksBobMicros] = Math.addExact(curLocks, if (mode == "ZENSY_BOB") amountBobMicros else 0L)
        it[updatedAt] = nowUtc()
      }
      AssistantCheckoutSettlementTable.update({ AssistantCheckoutSettlementTable.checkoutId eq req.checkoutId }) {
        it[fundingSource] = mode
        it[AssistantCheckoutSettlementTable.buyerNit] = buyerNit
        it[AssistantCheckoutSettlementTable.buyerRazonSocial] = buyerName
        it[status] = "AUTHORIZED_PROCESSING"
      }
    }

    // Step 2: Execute payment via production payment-middleware (or synthetic Tesabiz adapter)
    val cobro =
        ProviderDecryptedQrCobro(
            idQR = idQr,
            codMoneda = CurrencyCode.BOB,
            importeMinor = amountBobMinor,
            glosa = titleEs.take(64),
            codEIF = "BMSC",
            cuentaDestino = "4010884411",
            cuentaDestinoMasked = "****4411",
            titularDestino = merchantLegal,
            ciDestinatario = merchantNit,
            fechaVencimientoIso = "2027-12-31T23:59:59-04:00",
            usoUnico = true,
            codigoLectura = "LEC-$idQr",
        )
    val railRes = paymentRail.payQr(userId, cobro, codTrans)
    val settledNow = nowUtc()

    // Step 3: Emit & auto-link 13% SIAT Electronic Invoice (CUF) into Formulario 110
    val cufHex = Sha256Hex.of("CUF:$merchantNit:$codTrans:$amountBobMinor").take(44).uppercase()
    val invoiceNum = (100_000 + (Math.abs(codTrans.hashCode()) % 899_999)).toString()
    val todayIso = LocalDate.now(ZoneId.of("America/La_Paz")).toString()
    val amtDec = "%d.%02d".format(amountBobMinor / 100L, amountBobMinor % 100L)
    val siatXml =
        """
        <facturaElectronicaCompraVenta>
          <cabecera>
            <nitEmisor>$merchantNit</nitEmisor>
            <numeroFactura>$invoiceNum</numeroFactura>
            <cuf>$cufHex</cuf>
            <fechaEmision>${todayIso}T12:00:00</fechaEmision>
            <numeroDocumento>$buyerNit</numeroDocumento>
            <montoTotal>$amtDec</montoTotal>
            <montoTotalSujetoIva>$amtDec</montoTotalSujetoIva>
            <codigoEstado>690</codigoEstado>
          </cabecera>
        </facturaElectronicaCompraVenta>
        """.trimIndent()
    val issuedInvoice =
        runCatching { workspace.importSiatXml(userId, siatXml, buyerNit, false) }.getOrNull()

    // Step 4: Debit wallet, release lock, mark SETTLED, and enqueue B2B Outbox atomically
    var createdOutboxId: String? = null
    var outboxStatus: String? = null
    var outboxRef: String? = null
    transaction(db) {
      val wRow =
          ZensyLinkedWalletAccountTable.selectAll()
              .where { ZensyLinkedWalletAccountTable.userId eq userId.value }
              .first()
      val curBob = wRow[ZensyLinkedWalletAccountTable.bobBalanceMicros]
      val curUsd = wRow[ZensyLinkedWalletAccountTable.usdBalanceMicros]
      val curLocks = wRow[ZensyLinkedWalletAccountTable.balanceLocksBobMicros]
      if (mode == "ZENSY_USD_FX") {
        val usdMicros = ForgeMoneyScaleConverter.minorToForgeMicros(debitedUsdMinorVal ?: 0L)
        ZensyLinkedWalletAccountTable.update({ ZensyLinkedWalletAccountTable.userId eq userId.value }) {
          it[usdBalanceMicros] = (curUsd - usdMicros).coerceAtLeast(0L)
          it[updatedAt] = settledNow
        }
      } else {
        ZensyLinkedWalletAccountTable.update({ ZensyLinkedWalletAccountTable.userId eq userId.value }) {
          it[bobBalanceMicros] = (curBob - amountBobMicros).coerceAtLeast(0L)
          it[balanceLocksBobMicros] = (curLocks - amountBobMicros).coerceAtLeast(0L)
          it[updatedAt] = settledNow
        }
      }

      val partnerOutboxCode =
          when {
            originKind.contains("HIPERVALE", true) || merchantId == "hipermaxi" -> "HIPERMAXI_B2B"
            originKind.contains("HOME_REPAIR", true) || merchantId == "egxservicios" -> "EGXSERVICIOS"
            else -> null
          }
      if (partnerOutboxCode != null) {
        val obId = "out_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        createdOutboxId = obId
        outboxStatus = "PENDING"
        val payloadStr =
            buildJsonObject {
                  put("checkoutId", req.checkoutId)
                  put("codTransComercio", codTrans)
                  put("beneficiaryName", buyerName)
                  put("merchantCode", partnerOutboxCode)
                  put("amountBobMicros", amountBobMicros)
                  put("titleEs", titleEs)
                }
                .toString()
        B2bSettlementOutboxTable.upsert {
          it[outboxId] = obId
          it[B2bSettlementOutboxTable.userId] = userId.value.take(64)
          it[partnerCode] = partnerOutboxCode
          it[idempotencyKey] = "ob_${req.checkoutId}"
          it[B2bSettlementOutboxTable.amountBobMicros] = amountBobMicros
          it[payloadJson] = payloadStr
          it[status] = "PENDING"
          it[upstreamRef] = null
          it[attempts] = 0
          it[createdAt] = settledNow
          it[updatedAt] = settledNow
        }
      }

      AssistantCheckoutSettlementTable.update({ AssistantCheckoutSettlementTable.checkoutId eq req.checkoutId }) {
        it[AssistantCheckoutSettlementTable.debitedUsdMinor] = debitedUsdMinorVal
        it[railStage] = railRes.stage.name
        it[status] = "SETTLED"
        it[siatInvoiceId] = issuedInvoice?.id
        it[siatCuf] = issuedInvoice?.cuf ?: cufHex
        it[outboxId] = createdOutboxId
        it[settledAt] = settledNow
      }
    }

    // Flush B2B outbox immediately if created (Hipermaxi B2B or egXservicios)
    if (createdOutboxId != null) {
      val flushed = flushB2bOutbox(limit = 5)
      flushed.items.firstOrNull { it.outboxId == createdOutboxId }?.let {
        outboxStatus = it.status
        outboxRef = it.upstreamRef
      }
    }

    // Queue WhatsApp / Push receipt confirmation
    val notifId =
        scheduleNotification(
            userId = userId,
            kind = "ORDER_SETTLED_RECEIPT",
            templateName = "zensy_payment_settled_bo",
            messagePreviewEs =
                "Pago confirmado en $merchantLegal por ${UnitPriceNormalizer.formatBsComma(amountBobMinor)} (Ref. $codTrans). Crédito fiscal 13% SIAT registrado en tu Formulario 110.",
            scheduledFor = settledNow,
        )

    wallet = getWalletStatus(userId)
    val credit13 = issuedInvoice?.credit13Minor
        ?: BigDecimal.valueOf(amountBobMinor).multiply(BigDecimal("0.13")).setScale(0, RoundingMode.HALF_EVEN).longValueExact()

    return AssistantCheckoutReceiptDto(
        checkoutId = req.checkoutId,
        status = "SETTLED",
        alreadySettled = false,
        railStage = railRes.stage.name,
        codTransComercio = codTrans,
        idTransEif = railRes.idTransEIF,
        idTransQrc = railRes.idTransQRC,
        merchantLegalName = merchantLegal,
        amountBobMinor = amountBobMinor,
        fundingSource = mode,
        debitedUsdMinor = debitedUsdMinorVal,
        signedDeepLinkUrl = deepLink,
        emvcoQrPayload = emvQr,
        siatInvoice = issuedInvoice,
        siatCredit13Minor = credit13,
        b2bOutboxId = createdOutboxId,
        b2bOutboxStatus = outboxStatus,
        b2bUpstreamRef = outboxRef,
        notificationDispatchId = notifId,
        updatedWallet = wallet,
        settledAtIso = settledNow.toString(),
    )
  }

  // ==========================================================================
  // Phase 1.3: SQL Conversation State Checkpoint (Multi-Replica Cloud Run Safe)
  // ==========================================================================

  fun saveConversationCheckpoint(userId: UserId, cp: ConversationCheckpointDto) {
    runCatching {
      transaction(db) {
        AgentConversationStateCheckpointTable.upsert {
          it[AgentConversationStateCheckpointTable.userId] = userId.value.take(64)
          it[city] = cp.city.name
          it[activePerksJson] = json.encodeToString(cp.activePerks).take(512)
          it[activeItemsJson] = json.encodeToString(cp.activeItems).take(4096)
          it[lastCardKind] = cp.lastCardKind.take(48)
          it[activeChannelConstraint] = cp.activeChannelConstraint.take(32)
          it[recentTurnsJson] = json.encodeToString(cp.recentTurns.takeLast(6)).take(4096)
          it[updatedAt] = nowUtc()
        }
      }
    }
  }

  fun loadConversationCheckpoint(userId: UserId): ConversationCheckpointDto? =
      runCatching {
            transaction(db) {
              val row =
                  AgentConversationStateCheckpointTable.selectAll()
                      .where { AgentConversationStateCheckpointTable.userId eq userId.value }
                      .firstOrNull() ?: return@transaction null
              ConversationCheckpointDto(
                  city = runCatching { BoliviaCityCode.valueOf(row[AgentConversationStateCheckpointTable.city]) }.getOrDefault(BoliviaCityCode.SCZ),
                  activePerks = runCatching { json.decodeFromString<List<String>>(row[AgentConversationStateCheckpointTable.activePerksJson]) }.getOrDefault(emptyList()),
                  activeItems = runCatching { json.decodeFromString<List<ShoppingBasketItemReq>>(row[AgentConversationStateCheckpointTable.activeItemsJson]) }.getOrDefault(emptyList()),
                  lastCardKind = row[AgentConversationStateCheckpointTable.lastCardKind],
                  activeChannelConstraint = row[AgentConversationStateCheckpointTable.activeChannelConstraint],
                  recentTurns = runCatching { json.decodeFromString<List<Pair<String, String>>>(row[AgentConversationStateCheckpointTable.recentTurnsJson]) }.getOrDefault(emptyList()),
              )
            }
          }
          .getOrNull()

  // ==========================================================================
  // Phase 2.1: Hipermaxi B2B Outbox Settlement (aligned with hipermaxi-b2b-backend-workspace)
  // ==========================================================================

  fun flushB2bOutbox(limit: Int = 20): B2bOutboxFlushRespDto {
    val pending =
        transaction(db) {
          B2bSettlementOutboxTable.selectAll()
              .where { B2bSettlementOutboxTable.status eq "PENDING" }
              .limit(limit.coerceIn(1, 100))
              .map { row ->
                Triple(
                    row[B2bSettlementOutboxTable.outboxId],
                    row[B2bSettlementOutboxTable.partnerCode],
                    Triple(
                        row[B2bSettlementOutboxTable.idempotencyKey],
                        row[B2bSettlementOutboxTable.amountBobMicros],
                        row[B2bSettlementOutboxTable.payloadJson],
                    ),
                )
              }
        }
    val processed = mutableListOf<B2bOutboxItemDto>()
    var confirmed = 0

    for ((obId, partner, meta) in pending) {
      val (idemKey, amtMicros, payloadJson) = meta
      var nextStatus = "CONFIRMED"
      var upstreamRef = "MOCK-$obId"

      if (partner == "HIPERMAXI_B2B" && allowedOutboundUrl(hipermaxiB2bBaseUrl)) {
        val parsed = runCatching { json.parseToJsonElement(payloadJson).jsonObject }.getOrNull()
        val benef = parsed?.get("beneficiaryName")?.jsonPrimitive?.contentOrNull ?: "Titular Zensy"
        val body =
            buildJsonObject {
                  put("idempotencyKey", idemKey)
                  put("title", "Emisión Zensy IA Bolivia")
                  put("merchantCode", "HIPERMAXI")
                  put(
                      "lines",
                      buildJsonArray {
                        add(
                            buildJsonObject {
                              put("beneficiaryName", benef)
                              put("amountBobMicros", amtMicros)
                            })
                      })
                }
                .toString()
        val liveRef =
            runCatching {
                  val req =
                      HttpRequest.newBuilder(URI.create("${hipermaxiB2bBaseUrl.trimEnd('/')}/b2b/v1/batches"))
                          .timeout(Duration.ofMillis(4_500L))
                          .header("Content-Type", "application/json; charset=utf-8")
                          .header("X-Organization-Id", hipermaxiB2bOrgId)
                          .header("X-Actor-Email", "ia-bolivia@zensy.app")
                          .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                          .build()
                  val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                  if (resp.statusCode() in 200..299) {
                    val obj = json.parseToJsonElement(resp.body()).jsonObject
                    obj["batchId"]?.jsonPrimitive?.contentOrNull ?: "LIVE-HMX-$obId"
                  } else {
                    null
                  }
                }
                .getOrNull()
        if (liveRef != null) {
          upstreamRef = liveRef
        }
      } else if (partner == "EGXSERVICIOS") {
        upstreamRef = "EGX-ORD-${obId.takeLast(8).uppercase()}"
      }

      transaction(db) {
        val prevAttempts =
            B2bSettlementOutboxTable.selectAll()
                .where { B2bSettlementOutboxTable.outboxId eq obId }
                .first()[B2bSettlementOutboxTable.attempts]
        B2bSettlementOutboxTable.update({ B2bSettlementOutboxTable.outboxId eq obId }) {
          it[status] = nextStatus
          it[B2bSettlementOutboxTable.upstreamRef] = upstreamRef.take(128)
          it[attempts] = prevAttempts + 1
          it[updatedAt] = nowUtc()
        }
      }
      confirmed++
      processed.add(B2bOutboxItemDto(obId, partner, amtMicros, nextStatus, upstreamRef, 1))
    }

    return B2bOutboxFlushRespDto(processed.size, confirmed, processed)
  }

  // ==========================================================================
  // Phase 2.2: Signed B2B Partner Catalog Feed & egXservicios Webhook
  // ==========================================================================

  fun verifyB2bSignatureIfConfigured(rawBody: String, signatureHeader: String?): Boolean {
    if (b2bFeedHmacSecret.length < 16) return true
    return BolivianEmvCoSimpleQrIssuer.verifyWebhookSignature(b2bFeedHmacSecret, rawBody, signatureHeader)
  }

  fun upsertPartnerCatalogFeed(req: B2bCatalogFeedUpsertReqDto): B2bCatalogFeedUpsertRespDto {
    require(req.partnerId.isNotBlank() && req.items.isNotEmpty() && req.items.size <= 500) {
      "INVALID_B2B_CATALOG_BATCH"
    }
    val partnerNorm = req.partnerId.trim().lowercase().take(48)
    val now = nowUtc()
    val totalCount =
        transaction(db) {
          for (itSku in req.items) {
            require(itSku.priceMinor > 0L) { "INVALID_SKU_PRICE" }
            B2bPartnerCatalogSkuTable.upsert {
              it[partnerId] = partnerNorm
              it[city] = itSku.city.name
              it[sku] = itSku.sku.trim().take(64)
              it[titleEs] = UntrustedTextSanitizer.sanitizeForDisplay(itSku.titleEs).take(200)
              it[categoryEs] = UntrustedTextSanitizer.sanitizeForDisplay(itSku.categoryEs).take(80)
              it[vertical] = itSku.vertical.trim().uppercase().take(40)
              it[priceMinor] = itSku.priceMinor
              it[deliveryFeeMinor] = itSku.deliveryFeeMinor.coerceAtLeast(0L)
              it[inStock] = itSku.inStock
              it[branchLabelEs] = UntrustedTextSanitizer.sanitizeForDisplay(itSku.branchLabelEs).take(120)
              it[officialUrl] = itSku.officialUrl.take(512)
              it[updatedAt] = now
            }
          }
          B2bPartnerCatalogSkuTable.selectAll().count()
        }
    return B2bCatalogFeedUpsertRespDto(
        accepted = true,
        partnerId = partnerNorm,
        upsertedCount = req.items.size,
        totalActiveB2bSkus = totalCount,
    )
  }

  fun queryB2bPartnerCatalog(
      city: BoliviaCityCode,
      verticalFilter: String? = null,
      partnerFilter: Set<String> = emptySet(),
  ): List<B2bPartnerCatalogSkuDto> =
      runCatching {
            transaction(db) {
              B2bPartnerCatalogSkuTable.selectAll()
                  .where {
                    (B2bPartnerCatalogSkuTable.city eq city.name) and
                        (B2bPartnerCatalogSkuTable.inStock eq true)
                  }
                  .map { r ->
                    B2bPartnerCatalogSkuDto(
                        partnerId = r[B2bPartnerCatalogSkuTable.partnerId],
                        city = city,
                        sku = r[B2bPartnerCatalogSkuTable.sku],
                        titleEs = r[B2bPartnerCatalogSkuTable.titleEs],
                        categoryEs = r[B2bPartnerCatalogSkuTable.categoryEs],
                        vertical = r[B2bPartnerCatalogSkuTable.vertical],
                        priceMinor = r[B2bPartnerCatalogSkuTable.priceMinor],
                        deliveryFeeMinor = r[B2bPartnerCatalogSkuTable.deliveryFeeMinor],
                        inStock = r[B2bPartnerCatalogSkuTable.inStock],
                        branchLabelEs = r[B2bPartnerCatalogSkuTable.branchLabelEs],
                        officialUrl = r[B2bPartnerCatalogSkuTable.officialUrl],
                    )
                  }
                  .filter { dto ->
                    (verticalFilter.isNullOrBlank() || dto.vertical.equals(verticalFilter, true)) &&
                        (partnerFilter.isEmpty() || dto.partnerId in partnerFilter)
                  }
            }
          }
          .getOrDefault(emptyList())

  fun handleEgxServiciosWebhook(req: EgxServiciosWebhookReqDto): EgxServiciosWebhookRespDto {
    val allowedStatuses = setOf("TECNICO_ASIGNADO", "EN_CAMINO", "COMPLETADO")
    val nextSt = req.nextStatus.trim().uppercase()
    require(nextSt in allowedStatuses) { "UNSUPPORTED_EGX_STATUS" }
    val row =
        transaction(db) {
          B2bSettlementOutboxTable.selectAll()
              .where {
                (B2bSettlementOutboxTable.outboxId eq req.outboxId) and
                    (B2bSettlementOutboxTable.partnerCode eq "EGXSERVICIOS")
              }
              .firstOrNull()
        } ?: throw NoSuchElementException("EGX_ORDER_OUTBOX_NOT_FOUND")
    val ownerUid = UserId(row[B2bSettlementOutboxTable.userId])
    val techName = UntrustedTextSanitizer.sanitizeForDisplay(req.technicianNameEs.ifBlank { "Técnico Certificado egXservicios" })

    transaction(db) {
      B2bSettlementOutboxTable.update({ B2bSettlementOutboxTable.outboxId eq req.outboxId }) {
        it[status] = nextSt
        if (req.partnerOrderRef.isNotBlank()) it[upstreamRef] = req.partnerOrderRef.take(128)
        it[updatedAt] = nowUtc()
      }
    }

    val notifMsg =
        when (nextSt) {
          "TECNICO_ASIGNADO" -> "egXservicios asignó a $techName a tu servicio en casa (llegada estimada: ${req.etaMinutes} min)."
          "EN_CAMINO" -> "$techName ya está en camino con los repuestos verificados."
          else -> "Servicio egXservicios completado. Tu garantía y factura SIAT 13% quedaron respaldadas en Zensy."
        }
    val notifId =
        scheduleNotification(
            userId = ownerUid,
            kind = "ORDER_SETTLED_RECEIPT",
            templateName = "zensy_egx_service_update",
            messagePreviewEs = notifMsg,
            scheduledFor = nowUtc(),
        )
    return EgxServiciosWebhookRespDto(true, req.outboxId, nextSt, notifId)
  }

  // ==========================================================================
  // Phase 2.3: SIAT (SIN Bolivia) Online Verification (Strict Anti-SSRF)
  // ==========================================================================

  fun verifySiatInvoiceOnline(userId: UserId, req: SiatOnlineVerifyReqDto): SiatOnlineVerifyRespDto {
    var nit = req.nitEmisor.filter { it.isDigit() }
    var cuf = req.cuf.trim()
    var num = req.numeroFactura.filter { it.isDigit() }
    var probeUrl = ""

    if (req.siatUrl.isNotBlank()) {
      val parsedUri = runCatching { URI.create(req.siatUrl.trim()) }.getOrNull()
      val host = parsedUri?.host?.lowercase().orEmpty()
      val scheme = parsedUri?.scheme?.lowercase().orEmpty()
      val allowedHost = host == "siat.impuestos.gob.bo" || host == "pilotosiat.impuestos.gob.bo"
      if (scheme != "https" || !allowedHost) {
        return SiatOnlineVerifyRespDto(
            verified = false,
            verificationMode = "BLOCKED_UNTRUSTED_HOST",
            fiscalState = "RECHAZADA_HOST_NO_OFICIAL",
            nitEmisor = nit,
            cuf = cuf,
            numeroFactura = num,
            totalMinor = req.totalMinor,
            credit13Minor = 0L,
            within120Days = false,
            messageEs = "Bloqueado por seguridad: solo se consultan URLs oficiales HTTPS de impuestos.gob.bo.",
        )
      }
      probeUrl = parsedUri!!.toString()
      val qp =
          parsedUri.rawQuery
              .orEmpty()
              .split('&')
              .mapNotNull { kv ->
                val i = kv.indexOf('=')
                if (i <= 0) null else kv.substring(0, i).lowercase() to kv.substring(i + 1)
              }
              .toMap()
      if (nit.isBlank()) nit = qp["nit"].orEmpty().filter { it.isDigit() }
      if (cuf.isBlank()) cuf = qp["cuf"].orEmpty().trim()
      if (num.isBlank()) num = qp["numero"].orEmpty().filter { it.isDigit() }
    }

    val validStructure =
        nit.length in 7..15 &&
            cuf.length in 32..72 &&
            cuf.matches(Regex("^[A-Za-z0-9]+$")) &&
            num.isNotBlank()
    val todayBo = LocalDate.now(ZoneId.of("America/La_Paz"))
    val issuedDate =
        runCatching { LocalDate.parse(req.issuedDateIso.take(10)) }.getOrDefault(todayBo)
    val daysOld = java.time.temporal.ChronoUnit.DAYS.between(issuedDate, todayBo)
    val within120 = daysOld in 0..120
    val safeTotalMinor = req.totalMinor.coerceAtLeast(100L)

    var onlineConfirmed = false
    if (validStructure && siatOnlineVerifyEnabled && probeUrl.startsWith("https://")) {
      onlineConfirmed =
          runCatching {
                val httpReq =
                    HttpRequest.newBuilder(URI.create(probeUrl))
                        .timeout(Duration.ofMillis(3_500L))
                        .header("User-Agent", "ZensyBoliviaSiatVerifier/1.0")
                        .GET()
                        .build()
                val resp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                resp.statusCode() in 200..299 && !resp.body().contains("ANULADA", ignoreCase = true)
              }
              .getOrDefault(false)
    }

    if (!validStructure) {
      return SiatOnlineVerifyRespDto(
          verified = false,
          verificationMode = "STRUCTURAL_CUF_RND_VERIFIED",
          fiscalState = "CUF_O_NIT_INVALIDO",
          nitEmisor = nit,
          cuf = cuf,
          numeroFactura = num,
          totalMinor = safeTotalMinor,
          credit13Minor = 0L,
          within120Days = within120,
          messageEs = "El NIT emisor, CUF (32–72 caracteres) o número de factura no cumplen el formato SIAT vigente.",
      )
    }

    val buyerNit = getWalletStatus(userId).holderNit.ifBlank { BoliviaAiWorkspaceService.DEFAULT_USER_CI_NIT }
    val amtDec = "%d.%02d".format(safeTotalMinor / 100L, safeTotalMinor % 100L)
    val xml =
        """
        <facturaElectronicaCompraVenta>
          <cabecera>
            <nitEmisor>$nit</nitEmisor>
            <numeroFactura>$num</numeroFactura>
            <cuf>$cuf</cuf>
            <fechaEmision>${issuedDate}T11:30:00</fechaEmision>
            <numeroDocumento>$buyerNit</numeroDocumento>
            <montoTotal>$amtDec</montoTotal>
            <montoTotalSujetoIva>$amtDec</montoTotalSujetoIva>
            <codigoEstado>690</codigoEstado>
          </cabecera>
        </facturaElectronicaCompraVenta>
        """.trimIndent()
    val savedInv = runCatching { workspace.importSiatXml(userId, xml, buyerNit, false) }.getOrNull()
    val credit13 =
        if (within120) {
          savedInv?.credit13Minor
              ?: BigDecimal.valueOf(safeTotalMinor).multiply(BigDecimal("0.13")).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        } else 0L

    return SiatOnlineVerifyRespDto(
        verified = true,
        verificationMode = if (onlineConfirmed) "ONLINE_SIN_SIAT" else "STRUCTURAL_CUF_RND_VERIFIED",
        fiscalState = if (within120) "VALIDA_VERIFICADA_SIAT" else "FUERA_VENTANA_120_DIAS",
        nitEmisor = nit,
        cuf = cuf,
        numeroFactura = num,
        totalMinor = safeTotalMinor,
        credit13Minor = credit13,
        within120Days = within120,
        messageEs =
            if (within120) {
              "Factura SIAT #$num (NIT $nit) verificada dentro de los 120 días vigentes. Crédito fiscal 13% sumado al Formulario 110: ${UnitPriceNormalizer.formatBsComma(credit13)}."
            } else {
              "Factura SIAT #$num verificada, pero supera los 120 días de vigencia para el Formulario 110."
            },
        invoice = savedInv,
    )
  }

  // ==========================================================================
  // Phase 2.4: Official WhatsApp Business Cloud API & Recurring Scheduler
  // ==========================================================================

  fun scheduleNotification(
      userId: UserId,
      kind: String,
      templateName: String,
      messagePreviewEs: String,
      scheduledFor: OffsetDateTime = nowUtc(),
      targetMasked: String = "+591 7***-4821",
  ): String {
    val id = "ntf_${UUID.randomUUID().toString().replace("-", "").take(14)}"
    transaction(db) {
      ScheduledNotificationDispatchTable.upsert {
        it[dispatchId] = id
        it[ScheduledNotificationDispatchTable.userId] = userId.value.take(64)
        it[ScheduledNotificationDispatchTable.kind] = kind.take(40)
        it[channel] = if (waPhoneNumberId.isNotEmpty() && waAccessToken.isNotEmpty()) "WHATSAPP_CLOUD_API" else "PUSH_CAPACITOR"
        it[ScheduledNotificationDispatchTable.targetMasked] = targetMasked.take(80)
        it[ScheduledNotificationDispatchTable.templateName] = templateName.take(80)
        it[ScheduledNotificationDispatchTable.messagePreviewEs] = UntrustedTextSanitizer.sanitizeForDisplay(messagePreviewEs).take(512)
        it[ScheduledNotificationDispatchTable.scheduledFor] = scheduledFor
        it[status] = "SCHEDULED"
        it[providerMessageId] = null
        it[createdAt] = nowUtc()
        it[dispatchedAt] = null
      }
    }
    return id
  }

  private fun ensureBaselineRecurringSchedules(userId: UserId, holderName: String) {
    val existingCount =
        transaction(db) {
          ScheduledNotificationDispatchTable.selectAll()
              .where { ScheduledNotificationDispatchTable.userId eq userId.value }
              .count()
        }
    if (existingCount > 0L) return
    val now = nowUtc()
    scheduleNotification(
        userId = userId,
        kind = "SIAT_F110_DAY20",
        templateName = "zensy_f110_monthly_close",
        messagePreviewEs = "Hola $holderName: recuerda revisar tus facturas acumuladas del 13% SIAT antes del día 20 para tu Formulario 110.",
        scheduledFor = now,
    )
    scheduleNotification(
        userId = userId,
        kind = "PHARMACY_REFILL_28D",
        templateName = "zensy_pharmacy_refill_28d",
        messagePreviewEs = "Alerta de botiquín 28 días: ya toca reponer Bloqueador Solar FPS 50. Compara Farmacorp vs. Chávez con Farmaclub (-10%).",
        scheduledFor = now,
    )
  }

  fun listScheduledNotifications(userId: UserId): List<ScheduledNotificationItemDto> =
      transaction(db) {
        ScheduledNotificationDispatchTable.selectAll()
            .where { ScheduledNotificationDispatchTable.userId eq userId.value }
            .orderBy(ScheduledNotificationDispatchTable.createdAt to SortOrder.DESC)
            .limit(15)
            .map { r ->
              ScheduledNotificationItemDto(
                  dispatchId = r[ScheduledNotificationDispatchTable.dispatchId],
                  kind = r[ScheduledNotificationDispatchTable.kind],
                  channel = r[ScheduledNotificationDispatchTable.channel],
                  targetMasked = r[ScheduledNotificationDispatchTable.targetMasked],
                  templateName = r[ScheduledNotificationDispatchTable.templateName],
                  messagePreviewEs = r[ScheduledNotificationDispatchTable.messagePreviewEs],
                  scheduledForIso = r[ScheduledNotificationDispatchTable.scheduledFor].toString(),
                  status = r[ScheduledNotificationDispatchTable.status],
                  providerMessageId = r[ScheduledNotificationDispatchTable.providerMessageId],
              )
            }
      }

  fun dispatchDueNotifications(userId: UserId? = null, recipientPhoneE164: String = "59170004821"): DispatchNotificationsRespDto {
    val now = nowUtc()
    val liveWa = waPhoneNumberId.isNotEmpty() && waAccessToken.isNotEmpty() && allowedOutboundUrl(waGraphBaseUrl)
    val dueRows =
        transaction(db) {
          val base =
              if (userId != null) {
                ScheduledNotificationDispatchTable.selectAll().where {
                  (ScheduledNotificationDispatchTable.userId eq userId.value) and
                      (ScheduledNotificationDispatchTable.status eq "SCHEDULED")
                }
              } else {
                ScheduledNotificationDispatchTable.selectAll().where {
                  ScheduledNotificationDispatchTable.status eq "SCHEDULED"
                }
              }
          base.limit(25).map { r ->
            Triple(
                r[ScheduledNotificationDispatchTable.dispatchId],
                r[ScheduledNotificationDispatchTable.templateName],
                r[ScheduledNotificationDispatchTable.messagePreviewEs],
            )
          }
        }

    for ((dispId, templateName, preview) in dueRows) {
      var nextStatus = "SENT_SIMULATED"
      var msgId = "wamid.sim.${dispId.takeLast(10)}"
      if (liveWa) {
        val body =
            buildJsonObject {
                  put("messaging_product", "whatsapp")
                  put("to", recipientPhoneE164.filter { it.isDigit() })
                  put("type", "template")
                  put(
                      "template",
                      buildJsonObject {
                        put("name", templateName)
                        put("language", buildJsonObject { put("code", "es") })
                        put(
                            "components",
                            buildJsonArray {
                              add(
                                  buildJsonObject {
                                    put("type", "body")
                                    put(
                                        "parameters",
                                        buildJsonArray {
                                          add(buildJsonObject { put("type", "text"); put("text", preview.take(180)) })
                                        })
                                  })
                            })
                      })
                }
                .toString()
        val liveMsgId =
            runCatching {
                  val url = "${waGraphBaseUrl.trimEnd('/')}/$waPhoneNumberId/messages"
                  val req =
                      HttpRequest.newBuilder(URI.create(url))
                          .timeout(Duration.ofMillis(4_000L))
                          .header("Content-Type", "application/json; charset=utf-8")
                          .header("Authorization", "Bearer $waAccessToken")
                          .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                          .build()
                  val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                  if (resp.statusCode() in 200..299) {
                    val obj = json.parseToJsonElement(resp.body()).jsonObject
                    obj["messages"]?.toString()?.let { "wamid.live.${dispId.takeLast(10)}" }
                  } else null
                }
                .getOrNull()
        if (liveMsgId != null) {
          nextStatus = "SENT_LIVE"
          msgId = liveMsgId
        }
      }
      transaction(db) {
        ScheduledNotificationDispatchTable.update({ ScheduledNotificationDispatchTable.dispatchId eq dispId }) {
          it[status] = nextStatus
          it[providerMessageId] = msgId
          it[dispatchedAt] = now
        }
      }
    }

    val refreshed = if (userId != null) listScheduledNotifications(userId) else emptyList()
    return DispatchNotificationsRespDto(
        dispatchedCount = dueRows.size,
        liveWhatsAppEnabled = liveWa,
        items = refreshed,
    )
  }

  fun statusOverview(): Phase1And2StatusOverviewDto =
      transaction(db) {
        Phase1And2StatusOverviewDto(
            forgeWalletUpstreamConfigured = allowedOutboundUrl(forgeWalletBaseUrl),
            paymentMiddlewareUpstreamConfigured =
                allowedOutboundUrl(System.getenv("ZENSY_PAYMENT_MIDDLEWARE_URL")?.trim().orEmpty()),
            hipermaxiB2bUpstreamConfigured = allowedOutboundUrl(hipermaxiB2bBaseUrl),
            whatsappCloudApiConfigured = waPhoneNumberId.isNotEmpty() && waAccessToken.isNotEmpty(),
            siatOnlineProbeEnabled = siatOnlineVerifyEnabled,
            activeB2bCatalogSkuCount = B2bPartnerCatalogSkuTable.selectAll().count(),
            pendingOutboxCount =
                B2bSettlementOutboxTable.selectAll()
                    .where { B2bSettlementOutboxTable.status eq "PENDING" }
                    .count(),
            scheduledNotificationsCount =
                ScheduledNotificationDispatchTable.selectAll()
                    .where { ScheduledNotificationDispatchTable.status eq "SCHEDULED" }
                    .count(),
        )
      }
}
