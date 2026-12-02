package com.zensy.bolivia.service

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Duration
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

// ============================================================================
// Exposed SQL Tables for 003-phase3-billing-qr-orders-and-otp.sql
// ============================================================================

object BillingQrPaymentOrderTable : Table("bolivia_ai.billing_qr_payment_order") {
  val orderId = varchar("order_id", 64)
  val userId = varchar("user_id", 64)
  val skuCode = varchar("sku_code", 40)
  val amountBsMinor = long("amount_bs_minor")
  val emvcoQrPayload = varchar("emvco_qr_payload", 1024)
  val providerQrId = varchar("provider_qr_id", 96)
  val status = varchar("status", 24)
  val providerTxRef = varchar("provider_tx_ref", 128).nullable()
  val expiresAt = timestampWithTimeZone("expires_at")
  val settledAt = timestampWithTimeZone("settled_at").nullable()
  val redeemedAt = timestampWithTimeZone("redeemed_at").nullable()
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(orderId)
}

object OperationalOtpChallengeTable : Table("bolivia_ai.operational_otp_challenge") {
  val normalizedTarget = varchar("normalized_target", 160)
  val salt = varchar("salt", 32)
  val codeSha256Hex = varchar("code_sha256_hex", 64)
  val expiresAt = timestampWithTimeZone("expires_at")
  val failCount = integer("fail_count")
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(normalizedTarget)
}

object MicroProxyEnrolledDeviceTable : Table("bolivia_ai.microproxy_enrolled_device") {
  val deviceKeyId = varchar("device_key_id", 64)
  val ownerUserId = varchar("owner_user_id", 64)
  val publicKeySpki = varchar("public_key_spki", 1024)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(deviceKeyId)
}

// ============================================================================
// Phase 3 Billing QR $imple Orders & Signed Webhook DTOs
// ============================================================================

@Serializable
enum class BillingSkuCode(val titleEs: String) {
  PLAN_PERSONAL_F110("Plan Personal & Form. 110 (Mensual QR único)"),
  PLAN_NEGOCIO_GREMIAL("Plan Mi Negocio / Gremial Pro (Mensual QR único)"),
  PACK_5BS("Recarga Suelta QR Bs 5,00 (+80 turnos / 60 días)"),
}

@Serializable
data class BillingQrOrderDto(
    val orderId: String,
    val skuCode: BillingSkuCode,
    val titleEs: String,
    val amountBsMinor: Long,
    val currency: String = "BOB",
    val emvcoQrPayload: String,
    val crc16Hex: String,
    val providerQrId: String,
    val status: String,
    val expiresAtIso: String,
    val settledAtIso: String? = null,
    val sandboxSimulatorAvailable: Boolean = false,
    val noAutoDebitNoticeEs: String =
        "Cobro único por QR \$imple en Bs (Ley N° 453). Jamás genera débito automático al mes siguiente.",
)

@Serializable
data class BillingOrderStatusResponseDto(
    val order: BillingQrOrderDto,
    val subscription: SubscriptionAndQuotaDto? = null,
)

@Serializable
data class BillingQrWebhookSettledReq(
    val orderId: String,
    val providerTxRef: String,
    val providerQrId: String = "",
    val paidAmountBsMinor: Long,
    val currency: String = "BOB",
    val timestampEpochSec: Long? = null,
)

@Serializable
data class BillingQrWebhookOutcomeDto(
    val accepted: Boolean,
    val orderId: String,
    val status: String,
    val alreadySettled: Boolean = false,
)

// ============================================================================
// EMVCo $imple Bolivia Single-Use Merchant QR Issuer + HMAC Webhook Verifier
// ============================================================================

object BolivianEmvCoSimpleQrIssuer {
  private fun tlv(tag: String, value: String): String {
    require(tag.length == 2) { "INVALID_EMV_TAG" }
    val bytesLen = value.length
    require(bytesLen in 0..99) { "INVALID_EMV_VALUE_LEN" }
    return "$tag${"%02d".format(bytesLen)}$value"
  }

  /**
   * Generates a deterministic single-use Bolivian EMVCo `$imple` QR payload
   * (`000201010212...6304<CRC16>`) carrying exact `BOB` (`068`) amount and `orderId`, verifiable by
   * `BolivianEmvCoSimpleQrParser`.
   */
  fun buildSingleUseMerchantQr(
      orderId: String,
      amountBsMinor: Long,
      merchantName: String = "ZENSY ASISTENTE BOLIVIA",
      merchantCity: String = "SANTA CRUZ",
      merchantAccount: String = "4010002026",
  ): Pair<String, String> {
    require(amountBsMinor > 0L) { "BILLING_AMOUNT_MUST_BE_POSITIVE" }
    val cleanOrder = orderId.trim().replace(Regex("[^A-Za-z0-9_\\-]"), "").take(25)
    val amountStr = "%d.%02d".format(amountBsMinor / 100L, amountBsMinor % 100L)
    val merchantAccountInfo = tlv("00", "SIMPLE_BO") + tlv("01", merchantAccount.take(24))
    val additionalData = tlv("05", cleanOrder) + tlv("08", "SIN DEBITO AUTO")

    val bodyWithoutCrc =
        tlv("00", "01") +
            tlv("01", "12") + // Dynamic single-use QR (never recurring!)
            tlv("26", merchantAccountInfo) +
            tlv("52", "4816") +
            tlv("53", "068") + // ISO 4217 Boliviano (BOB)
            tlv("54", amountStr) +
            tlv("58", "BO") +
            tlv("59", merchantName.take(25)) +
            tlv("60", merchantCity.take(15)) +
            tlv("62", additionalData) +
            "6304"

    val crc = BolivianEmvCoSimpleQrParser.computeCrc16CcittFalseHex(bodyWithoutCrc)
    return (bodyWithoutCrc + crc) to crc
  }

  fun computeWebhookHmacSha256Hex(secret: String, rawBody: String): String {
    require(secret.length >= 16) { "BILLING_WEBHOOK_SECRET_TOO_SHORT" }
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
    val digest = mac.doFinal(rawBody.toByteArray(StandardCharsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun verifyWebhookSignature(secret: String, rawBody: String, signatureHeader: String?): Boolean {
    if (secret.length < 16 || signatureHeader.isNullOrBlank()) return false
    val provided =
        signatureHeader.trim().removePrefix("sha256=").removePrefix("SHA256=").lowercase()
    if (!provided.matches(Regex("^[a-f0-9]{64}$"))) return false
    val expected = computeWebhookHmacSha256Hex(secret, rawBody)
    return MessageDigest.isEqual(
        provided.toByteArray(StandardCharsets.US_ASCII),
        expected.toByteArray(StandardCharsets.US_ASCII),
    )
  }
}

private fun isAllowedOutboundEndpoint(url: String): Boolean =
    url.startsWith("https://") ||
        (System.getenv("K_SERVICE").isNullOrBlank() && url.startsWith("http://127.0.0.1:"))

/**
 * Optional upstream QR generator adapter (`Tesabiz generate-qr` / `Libélula` / `PagoFácil`). Falls
 * back cleanly to `BolivianEmvCoSimpleQrIssuer` when no external billing QR issuer URL is
 * configured.
 */
class OptionalUpstreamBillingQrIssuer(
    private val issuerUrl: String =
        System.getenv("BOLIVIA_BILLING_QR_ISSUER_URL")?.trim().orEmpty(),
    private val bearerToken: String =
        System.getenv("BOLIVIA_BILLING_QR_ISSUER_TOKEN")?.trim().orEmpty(),
) {
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(3_000L)).build()
  }
  private val json = Json { ignoreUnknownKeys = true }

  fun issueSingleUseQr(
      orderId: String,
      amountBsMinor: Long,
      glosa: String
  ): Triple<String, String, String> {
    if (isAllowedOutboundEndpoint(issuerUrl)) {
      runCatching {
        val reqJson =
            buildJsonObject {
                  put("orderId", orderId)
                  put("currency", "BOB")
                  put("amountBsMinor", amountBsMinor)
                  put("singleUse", true)
                  put("glosa", glosa.take(64))
                }
                .toString()
        val b =
            HttpRequest.newBuilder(URI.create(issuerUrl))
                .timeout(Duration.ofMillis(5_000L))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(reqJson, StandardCharsets.UTF_8))
        if (bearerToken.isNotEmpty()) b.header("Authorization", "Bearer $bearerToken")
        val resp =
            httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        if (resp.statusCode() in 200..299) {
          val obj = json.parseToJsonElement(resp.body()).jsonObject
          val payload = obj["qrPayload"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          val qrId = obj["providerQrId"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          if (payload.length in 24..1024 && qrId.isNotEmpty()) {
            val crc = payload.takeLast(4).uppercase()
            return Triple(payload, crc, qrId)
          }
        }
      }
    }
    val (emvPayload, crc) =
        BolivianEmvCoSimpleQrIssuer.buildSingleUseMerchantQr(orderId, amountBsMinor)
    val qrId = "QRC-BILL-${orderId.takeLast(8).uppercase()}"
    return Triple(emvPayload, crc, qrId)
  }
}

// ============================================================================
// Multi-Channel Transactional OTP Delivery (`Email SMTPS/HTTPS` + `WhatsApp/SMS`)
// ============================================================================

class MultiChannelBoliviaOtpDeliveryAdapter(
    private val smtpHost: String =
        System.getenv("BOLIVIA_SMTP_HOST")?.trim()?.ifEmpty { null } ?: "smtp.gmail.com",
    private val smtpPort: Int = System.getenv("BOLIVIA_SMTP_PORT")?.trim()?.toIntOrNull() ?: 465,
    private val smtpUser: String = System.getenv("BOLIVIA_SMTP_USER")?.trim().orEmpty(),
    private val smtpAppPassword: String =
        System.getenv("BOLIVIA_SMTP_APP_PASSWORD")?.trim().orEmpty(),
    private val emailHttpUrl: String =
        System.getenv("BOLIVIA_OTP_EMAIL_HTTP_URL")?.trim().orEmpty(),
    private val emailHttpApiKey: String =
        System.getenv("BOLIVIA_OTP_EMAIL_API_KEY")?.trim().orEmpty(),
    private val waPhoneNumberId: String =
        System.getenv("BOLIVIA_WA_PHONE_NUMBER_ID")?.trim().orEmpty(),
    private val waAccessToken: String = System.getenv("BOLIVIA_WA_ACCESS_TOKEN")?.trim().orEmpty(),
    private val waOtpTemplate: String =
        System.getenv("BOLIVIA_WA_OTP_TEMPLATE")?.trim()?.ifEmpty { null } ?: "zensy_bo_otp_auth",
    private val waGraphBaseUrl: String = "https://graph.facebook.com/v21.0",
    private val smsWebhookUrl: String = System.getenv("BOLIVIA_SMS_WEBHOOK_URL")?.trim().orEmpty(),
    private val smsWebhookToken: String =
        System.getenv("BOLIVIA_SMS_WEBHOOK_TOKEN")?.trim().orEmpty(),
    private val sslSocketFactoryProvider: () -> SSLSocketFactory = {
      SSLSocketFactory.getDefault() as SSLSocketFactory
    },
) {
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder().connectTimeout(Duration.ofMillis(3_500L)).build()
  }

  fun isEmailConfigured(): Boolean =
      isAllowedOutboundEndpoint(emailHttpUrl) ||
          (smtpUser.contains('@') && smtpAppPassword.length >= 8)

  fun isSmsOrWhatsAppConfigured(): Boolean =
      (waPhoneNumberId.isNotEmpty() && waAccessToken.isNotEmpty()) ||
          isAllowedOutboundEndpoint(smsWebhookUrl)

  fun isAnyChannelConfigured(): Boolean = isEmailConfigured() || isSmsOrWhatsAppConfigured()

  fun sendOtp(normalizedTarget: String, otpCode6: String): Boolean {
    require(otpCode6.matches(Regex("^\\d{6}$"))) { "INVALID_OTP_CODE_FORMAT" }
    return if (normalizedTarget.startsWith("+591")) {
      sendMobileOtp(normalizedTarget, otpCode6)
    } else {
      sendEmailOtp(normalizedTarget, otpCode6)
    }
  }

  private fun sendMobileOtp(e164Phone: String, otpCode6: String): Boolean {
    if (waPhoneNumberId.isNotEmpty() &&
        waAccessToken.isNotEmpty() &&
        isAllowedOutboundEndpoint(waGraphBaseUrl)) {
      val digitsOnly = e164Phone.removePrefix("+")
      val waBody =
          buildJsonObject {
                put("messaging_product", "whatsapp")
                put("to", digitsOnly)
                put("type", "template")
                put(
                    "template",
                    buildJsonObject {
                      put("name", waOtpTemplate)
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
                                        add(
                                            buildJsonObject {
                                              put("type", "text")
                                              put("text", otpCode6)
                                            })
                                      })
                                })
                          })
                    })
              }
              .toString()
      val req =
          HttpRequest.newBuilder(
                  URI.create("${waGraphBaseUrl.trimEnd('/')}/$waPhoneNumberId/messages"))
              .timeout(Duration.ofMillis(5_500L))
              .header("Authorization", "Bearer $waAccessToken")
              .header("Content-Type", "application/json; charset=utf-8")
              .POST(HttpRequest.BodyPublishers.ofString(waBody, StandardCharsets.UTF_8))
              .build()
      val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
      return resp.statusCode() in 200..299
    }
    if (isAllowedOutboundEndpoint(smsWebhookUrl)) {
      val body =
          buildJsonObject {
                put("to", e164Phone)
                put(
                    "message",
                    "Zensy Asistente Bolivia: tu código único es $otpCode6 (vence en 5 min).")
              }
              .toString()
      val b =
          HttpRequest.newBuilder(URI.create(smsWebhookUrl))
              .timeout(Duration.ofMillis(5_500L))
              .header("Content-Type", "application/json; charset=utf-8")
              .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
      if (smsWebhookToken.isNotEmpty()) b.header("Authorization", "Bearer $smsWebhookToken")
      val resp =
          httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
      return resp.statusCode() in 200..299
    }
    throw IllegalStateException("OTP_SMS_CHANNEL_NOT_CONFIGURED_USE_EMAIL_OR_ZENSY")
  }

  private fun sendEmailOtp(recipientEmail: String, otpCode6: String): Boolean {
    require(!recipientEmail.contains('\r') && !recipientEmail.contains('\n')) {
      "INVALID_EMAIL_HEADER"
    }
    if (isAllowedOutboundEndpoint(emailHttpUrl)) {
      val body =
          buildJsonObject {
                put("from", smtpUser.ifEmpty { "no-reply@zensy-lab.bo" })
                put("to", recipientEmail)
                put("subject", "Tu código de acceso — Zensy Asistente Bolivia")
                put(
                    "text",
                    "Tu código único de 6 dígitos para ingresar a Zensy Asistente Bolivia es: $otpCode6.\nVálido por 5 minutos. Nunca compartas este código con terceros.",
                )
              }
              .toString()
      val b =
          HttpRequest.newBuilder(URI.create(emailHttpUrl))
              .timeout(Duration.ofMillis(5_500L))
              .header("Content-Type", "application/json; charset=utf-8")
              .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
      if (emailHttpApiKey.isNotEmpty()) b.header("Authorization", "Bearer $emailHttpApiKey")
      val resp =
          httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
      return resp.statusCode() in 200..299
    }

    if (smtpUser.contains('@') && smtpAppPassword.length >= 8) {
      return sendViaImplicitTlsSmtp(recipientEmail, otpCode6)
    }
    throw IllegalStateException("OTP_DELIVERY_PROVIDER_NOT_CONFIGURED")
  }

  private fun sendViaImplicitTlsSmtp(recipientEmail: String, otpCode6: String): Boolean {
    require(
        !smtpUser.contains('\r') &&
            !smtpUser.contains('\n') &&
            !smtpUser.contains('<') &&
            !smtpUser.contains('>')) {
          "INVALID_SMTP_SENDER_HEADER"
        }
    require(!recipientEmail.contains('<') && !recipientEmail.contains('>')) {
      "INVALID_EMAIL_HEADER"
    }
    val factory = sslSocketFactoryProvider()
    val socket = factory.createSocket() as SSLSocket
    socket.connect(InetSocketAddress(smtpHost, smtpPort), 4_500)
    socket.soTimeout = 6_000
    socket.use { tls ->
      tls.startHandshake()
      val reader = BufferedReader(InputStreamReader(tls.inputStream, StandardCharsets.UTF_8))
      val writer = OutputStreamWriter(tls.outputStream, StandardCharsets.UTF_8)

      fun readResp(expectedPrefix: String): Boolean {
        var line: String?
        var last = ""
        while (true) {
          line = reader.readLine() ?: return false
          last = line
          if (line.length < 4 || line[3] == ' ') break
        }
        return last.startsWith(expectedPrefix)
      }

      fun cmd(line: String, expectedPrefix: String): Boolean {
        writer.write("$line\r\n")
        writer.flush()
        return readResp(expectedPrefix)
      }

      if (!readResp("220")) return false
      if (!cmd("EHLO zensy-bolivia.local", "250")) return false
      if (!cmd("AUTH LOGIN", "334")) return false
      val userB64 = Base64.getEncoder().encodeToString(smtpUser.toByteArray(StandardCharsets.UTF_8))
      val passB64 =
          Base64.getEncoder().encodeToString(smtpAppPassword.toByteArray(StandardCharsets.UTF_8))
      if (!cmd(userB64, "334")) return false
      if (!cmd(passB64, "235")) return false
      if (!cmd("MAIL FROM:<$smtpUser>", "250")) return false
      if (!cmd("RCPT TO:<$recipientEmail>", "250")) return false
      if (!cmd("DATA", "354")) return false

      val mime =
          "From: Zensy Asistente Bolivia <$smtpUser>\r\n" +
              "To: <$recipientEmail>\r\n" +
              "Subject: =?UTF-8?B?${Base64.getEncoder().encodeToString("Tu código de acceso — Zensy Asistente Bolivia".toByteArray(StandardCharsets.UTF_8))}?=\r\n" +
              "MIME-Version: 1.0\r\n" +
              "Content-Type: text/plain; charset=UTF-8\r\n\r\n" +
              "Hola,\r\n\r\n" +
              "Tu código único de verificación para Zensy Asistente Bolivia es:\r\n\r\n" +
              "    $otpCode6\r\n\r\n" +
              "Este código vence en 5 minutos y es de un solo uso.\r\n" +
              "Si no solicitaste este ingreso, ignora este mensaje.\r\n\r\n" +
              "— Zensy Asistente Bolivia (Laboratorio Independiente · Bs 0,00 en custodia)\r\n."
      if (!cmd(mime, "250")) return false
      runCatching { cmd("QUIT", "221") }
      return true
    }
  }
}
