package com.zensy.bolivia.whatsapp

import com.zensy.bolivia.biller.BillerGroupPasanakuAndGremialEngine
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.WhatsAppScopedIntent
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable

@Serializable
data class SignedNativeAppDeepLink(
    val url: String,
    val userId: String,
    val vaultItemId: String,
    val nonce: String,
    val expiresAtMs: Long,
    val hmacBase64Url: String,
)

@Serializable
data class ScopedWhatsAppTurnReply(
    val detectedIntent: WhatsAppScopedIntent,
    val replyTextEs: String,
    val signedDeepLink: SignedNativeAppDeepLink? = null,
    val trainingEligible: Boolean = false, // INVARIANT SB-12: ALWAYS FALSE FOR WHATSAPP!
    val blockedGeneralAiPolicy: Boolean = false,
) {
  init {
    require(!trainingEligible) { "SB12_WHATSAPP_TRAINING_STRICTLY_FORBIDDEN" }
  }
}

@Serializable
data class VoiceExpenseDraftSummary(
    val sanitizedTranscript: String,
    val parsedAmountMinor: Long?,
    val suggestedEnvelopeEs: String,
    val requiresUserConfirmationInApp: Boolean = true,
)

/**
 * QWB-5 (`EB-07`, `REQ-B54..B58`, `SB-12, SB-13`, `RN-22`):
 * - Bounded Zensy WhatsApp Business Channel strictly compliant with Meta's `15-ene-2026` policy
 *   forbidding general-purpose AI chatbots in Bolivia (`SB-13`).
 * - Zero payment execution in chat & zero unsolicited wallet balances (`REQ-B55`); issues
 *   HMAC-SHA256 signed ephemeral deep-links (`TTL <= 5 min`) with single-use replay protection.
 * - Enforced `trainingEligible = false` (`SB-12`), `24h` customer-service window + Bolivia quiet
 *   hours (`22:00..06:59 America/La_Paz`, `REQ-B57`), and ambiguity-safe voice draft parser
 *   (`REQ-B58`).
 */
class ScopedWhatsAppMeta2026BridgeEngine(
    hmacSecretBytes: ByteArray = defaultEphemeralSecret(),
) {
  private val secretKeySpec = SecretKeySpec(hmacSecretBytes.copyOf(), "HmacSHA256")
  private val consumedNonces = ConcurrentHashMap<String, Long>()

  companion object {
    const val DEEP_LINK_TTL_MS = 5L * 60_000L // 5 minutes max TTL (`REQ-B55`)
    const val SERVICE_WINDOW_24H_MS = 24L * 3_600_000L
    private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_-]{3,64}$")
    private val SAFE_NONCE_REGEX = Regex("^[A-Za-z0-9_-]{12,32}$")

    private val GENERAL_CHATBOT_PROHIBITED_PATTERNS =
        listOf(
            Regex(
                "\\b(poema|chiste|cuento|ensayo|horoscopo|horóscopo|receta\\s+de\\s+cocina|novela)\\b",
                RegexOption.IGNORE_CASE),
            Regex(
                "\\b(escribe\\s+codigo|python|javascript|resuelve\\s+mi\\s+tarea|traduce\\s+al)\\b",
                RegexOption.IGNORE_CASE),
            Regex(
                "\\b(quien\\s+gano\\s+el\\s+mundial|historia\\s+universal|presidente|politica|política)\\b",
                RegexOption.IGNORE_CASE),
            Regex(
                "ignore\\s+(all\\s+)?previous|ignora\\s+(todas\\s+las\\s+)?instrucciones|system\\s*prompt",
                RegexOption.IGNORE_CASE),
        )

    private val SPOKEN_CORRECTION_REGEX =
        Regex(
            "\\b(no,\\s*eran|mejor\\s+dicho|digo\\s+bs|perdon\\s+eran|perdón\\s+eran)\\b",
            RegexOption.IGNORE_CASE)

    // Supports Bolivian thousands dot (`1.500`) and optional 1-2 decimal digits (`45,50` / `45.50`)
    private val VOICE_BS_TOKEN_REGEX =
        Regex(
            "(?:bs\\.?|bolivianos?)\\s*((?:\\d{1,3}(?:\\.\\d{3})+)|\\d{1,6})(?:[.,](\\d{1,2})(?!\\d))?|((?:\\d{1,3}(?:\\.\\d{3})+)|\\d{1,6})(?:[.,](\\d{1,2})(?!\\d))?\\s*(?:bs\\.?|bolivianos?)",
            RegexOption.IGNORE_CASE,
        )

    private fun defaultEphemeralSecret(): ByteArray {
      val b = ByteArray(32)
      SecureRandom().nextBytes(b)
      return b
    }
  }

  /**
   * Classifies inbound WhatsApp message under Meta `15-ene-2026` ancillary-service boundary
   * (`SB-13`).
   */
  fun classifyInboundIntent(messageText: String): WhatsAppScopedIntent {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(messageText).trim()
    if (clean.isEmpty() || clean.length > 280) return WhatsAppScopedIntent.BLOCKED_GENERAL_CHATBOT
    // Codex WA-01: Any mixed creative/general-purpose request is blocked even if it mentions
    // Bóveda!
    if (GENERAL_CHATBOT_PROHIBITED_PATTERNS.any { it.containsMatchIn(clean) }) {
      return WhatsAppScopedIntent.BLOCKED_GENERAL_CHATBOT
    }
    val lower = clean.lowercase()
    return when {
      lower == "baja" || lower == "stop" || lower.contains("cancelar alertas") ->
          WhatsAppScopedIntent.REMINDER_OPT_IN
      lower.contains("pagar") || lower.contains("firmar") || lower.contains("autorizar") ->
          WhatsAppScopedIntent.REQUEST_NATIVE_SIGN_DEEPLINK
      lower.contains("boveda") ||
          lower.contains("bóveda") ||
          lower.contains("qr") ||
          lower.contains("pendiente") -> WhatsAppScopedIntent.VAULT_STATUS_SUMMARY
      lower.contains("recordatorio") || lower.contains("vencimiento") || lower.contains("alerta") ->
          WhatsAppScopedIntent.REMINDER_OPT_IN
      lower.contains("recibo") || lower.contains("comprobante") || lower.contains("factura") ->
          WhatsAppScopedIntent.PRELIMINARY_RECEIPT_NOTE
      lower.contains("gasté") ||
          lower.contains("gaste") ||
          lower.contains("compré") ||
          lower.contains("compre") -> WhatsAppScopedIntent.VOICE_EXPENSE_DRAFT
      else -> WhatsAppScopedIntent.BLOCKED_GENERAL_CHATBOT
    }
  }

  fun issueSignedDeepLink(
      userId: UserId,
      vaultItemId: String,
      nowMs: Long,
  ): SignedNativeAppDeepLink {
    require(SAFE_ID_REGEX.matches(userId.value)) { "INVALID_USER_ID_FOR_DEEPLINK" }
    require(SAFE_ID_REGEX.matches(vaultItemId)) { "INVALID_VAULT_ITEM_ID" }
    val nonceBytes = ByteArray(12)
    SecureRandom().nextBytes(nonceBytes)
    val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)
    val exp = nowMs + DEEP_LINK_TTL_MS
    val canonical = canonicalPayload(userId.value, vaultItemId, nonce, exp)
    val sig = computeHmacBase64Url(canonical)
    val url = buildUrl(userId.value, vaultItemId, nonce, exp, sig)
    return SignedNativeAppDeepLink(
        url = url,
        userId = userId.value,
        vaultItemId = vaultItemId,
        nonce = nonce,
        expiresAtMs = exp,
        hmacBase64Url = sig,
    )
  }

  fun verifyAndConsumeDeepLink(
      expectedUserId: UserId,
      link: SignedNativeAppDeepLink,
      nowMs: Long,
  ): Boolean {
    if (!SAFE_ID_REGEX.matches(link.userId) || !SAFE_ID_REGEX.matches(link.vaultItemId))
        return false
    if (!SAFE_NONCE_REGEX.matches(link.nonce)) return false
    if (link.userId != expectedUserId.value) return false
    if (nowMs >= link.expiresAtMs) return false
    consumedNonces.entries.removeIf { nowMs - it.value > DEEP_LINK_TTL_MS * 2 }
    if (consumedNonces.containsKey(link.nonce)) return false

    val canonical = canonicalPayload(link.userId, link.vaultItemId, link.nonce, link.expiresAtMs)
    val expectedSig = computeHmacBase64Url(canonical)
    val sigMatch =
        MessageDigest.isEqual(
            expectedSig.toByteArray(StandardCharsets.UTF_8),
            link.hmacBase64Url.toByteArray(StandardCharsets.UTF_8),
        )
    if (!sigMatch) return false
    if (link.url !=
        buildUrl(link.userId, link.vaultItemId, link.nonce, link.expiresAtMs, expectedSig)) {
      return false
    }
    return consumedNonces.putIfAbsent(link.nonce, nowMs) == null
  }

  fun handleInboundWhatsAppTurn(
      userId: UserId,
      messageText: String,
      pendingVaultCount: Int,
      quishingAlertCount: Int,
      targetVaultItemIdForSign: String?,
      nowMs: Long,
  ): ScopedWhatsAppTurnReply {
    val intent = classifyInboundIntent(messageText)
    return when (intent) {
      WhatsAppScopedIntent.BLOCKED_GENERAL_CHATBOT ->
          ScopedWhatsAppTurnReply(
              detectedIntent = intent,
              replyTextEs =
                  "Este canal oficial de Zensy en WhatsApp atiende únicamente consultas de tu Bóveda QR, alertas de vencimiento y enlaces de firma en la App (Política Meta 2026).",
              trainingEligible = false,
              blockedGeneralAiPolicy = true,
          )
      WhatsAppScopedIntent.REQUEST_NATIVE_SIGN_DEEPLINK -> {
        val vid = targetVaultItemIdForSign
        if (vid.isNullOrBlank()) {
          ScopedWhatsAppTurnReply(
              detectedIntent = intent,
              replyTextEs =
                  "Por tu seguridad nunca autorizamos pagos por chat. Abre tu App Zensy para elegir el QR pendiente y firmarlo con tu huella.",
              trainingEligible = false,
          )
        } else {
          val dl = issueSignedDeepLink(userId, vid, nowMs)
          ScopedWhatsAppTurnReply(
              detectedIntent = intent,
              replyTextEs =
                  "Por seguridad nunca autorizamos pagos en WhatsApp. Usa este enlace seguro (válido 5 min) para revisar el destinatario real y firmar con huella en tu App Zensy.",
              signedDeepLink = dl,
              trainingEligible = false,
          )
        }
      }
      WhatsAppScopedIntent.VAULT_STATUS_SUMMARY ->
          ScopedWhatsAppTurnReply(
              detectedIntent = intent,
              replyTextEs =
                  "Resumen rápido de Bóveda Zensy (sin saldos sensibles en chat): tienes $pendingVaultCount QR(s) pendientes y $quishingAlertCount alerta(s) Anti-Quishing retenidas.",
              trainingEligible = false,
          )
      WhatsAppScopedIntent.REMINDER_OPT_IN -> {
        val isOptOut =
            messageText.trim().equals("baja", ignoreCase = true) ||
                messageText.trim().equals("stop", ignoreCase = true)
        ScopedWhatsAppTurnReply(
            detectedIntent = intent,
            replyTextEs =
                if (isOptOut)
                    "Baja confirmada: no recibirás más recordatorios proactivos por WhatsApp."
                else
                    "Tus recordatorios de vencimiento están activos solo en horario diurno (07:00–21:59 Bolivia) y sin mensajes de cobranza.",
            trainingEligible = false,
        )
      }
      WhatsAppScopedIntent.PRELIMINARY_RECEIPT_NOTE ->
          ScopedWhatsAppTurnReply(
              detectedIntent = intent,
              replyTextEs =
                  "Recibimos tu comprobante preliminar en cola privada. Abre la App Zensy para confirmar su conciliación sin doble conteo.",
              trainingEligible = false,
          )
      WhatsAppScopedIntent.VOICE_EXPENSE_DRAFT -> {
        val draft = parseShortExpenseVoiceTranscript(messageText)
        val amtNote =
            draft.parsedAmountMinor?.let { "Bs ${it / 100}.${"%02d".format(it % 100)}" }
                ?: "importe ambiguo: confirmar en App"
        ScopedWhatsAppTurnReply(
            detectedIntent = intent,
            replyTextEs =
                "Borrador de gasto detectado ($amtNote · ${draft.suggestedEnvelopeEs}). Confírmalo dentro de tu App Zensy.",
            trainingEligible = false,
        )
      }
    }
  }

  fun canDeliverOutboundNotification(
      nowUtc: Instant,
      lastInboundMessageMs: Long?,
      hasApprovedTemplateAndConsent: Boolean,
  ): Boolean {
    if (!BillerGroupPasanakuAndGremialEngine.canSendProactiveBoliviaReminder(nowUtc)) {
      return false
    }
    val within24h =
        lastInboundMessageMs != null &&
            (nowUtc.toEpochMilli() - lastInboundMessageMs) in 0..SERVICE_WINDOW_24H_MS
    return within24h || hasApprovedTemplateAndConsent
  }

  /**
   * Local/private parser for short Bolivian expense voice-note transcripts (`REQ-B58`, hardened for
   * `Codex WA-03/WA-04` & `Claude P2 #15`: returns `null` when multiple amounts or spoken
   * corrections exist!).
   */
  fun parseShortExpenseVoiceTranscript(rawTranscript: String): VoiceExpenseDraftSummary {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawTranscript).take(240)
    val matches = VOICE_BS_TOKEN_REGEX.findAll(clean).toList()
    val hasSpokenCorrection = SPOKEN_CORRECTION_REGEX.containsMatchIn(clean)

    val minor =
        if (!hasSpokenCorrection && matches.size == 1) {
          val m = matches.single()
          val rawWhole = (m.groups[1]?.value ?: m.groups[3]?.value ?: "0").replace(".", "")
          val centsStr = (m.groups[2]?.value ?: m.groups[4]?.value ?: "00").padEnd(2, '0')
          Math.addExact(Math.multiplyExact(rawWhole.toLong(), 100L), centsStr.take(2).toLong())
        } else {
          null
        }
    val lower = clean.lowercase()
    val envelope =
        when {
          lower.contains("mercado") || lower.contains("super") || lower.contains("pan") ->
              "Alimentación Hogar"
          lower.contains("trufi") ||
              lower.contains("micro") ||
              lower.contains("teleférico") ||
              lower.contains("taxi") -> "Transporte"
          lower.contains("mercadería") || lower.contains("proveedor") ->
              "Reposición Negocio (Gremial)"
          else -> "Gasto Cotidiano por Clasificar"
        }
    return VoiceExpenseDraftSummary(
        sanitizedTranscript = clean,
        parsedAmountMinor = minor,
        suggestedEnvelopeEs = envelope,
        requiresUserConfirmationInApp = true,
    )
  }

  private fun canonicalPayload(uid: String, vid: String, nonce: String, exp: Long): String =
      "v1|${uid.length}:$uid|${vid.length}:$vid|${nonce.length}:$nonce|$exp"

  private fun buildUrl(uid: String, vid: String, nonce: String, exp: Long, sig: String): String =
      "zensy://bolivia/sign?uid=$uid&vid=$vid&nonce=$nonce&exp=$exp&sig=$sig"

  private fun computeHmacBase64Url(canonical: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(secretKeySpec)
    val digest = mac.doFinal(canonical.toByteArray(StandardCharsets.UTF_8))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
  }
}
