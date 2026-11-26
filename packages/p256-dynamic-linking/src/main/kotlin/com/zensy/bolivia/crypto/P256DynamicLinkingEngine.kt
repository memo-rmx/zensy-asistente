package com.zensy.bolivia.crypto

import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.DynamicLinkingChallenge
import com.zensy.bolivia.ports.DynamicLinkingPayload
import com.zensy.bolivia.ports.HardwareTransactionSignerVerifierPort
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.ports.VaultState
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class EnrolledHardwareKey(
    val userId: String,
    val keyId: String,
    val platform: String,
    val publicKeySpkiBase64: String,
    val attestationVerified: Boolean,
    val enrolledAtMs: Long,
    val revoked: Boolean = false,
)

/**
 * Hardened KB-04 (`Claude P1 #1..#3, #9, P2` + `Codex P1 #1..#3, #5, P2`):
 * - Verifies `ECPublicKey` is strictly 256-bit P-256 and forbids silent `keyId` overwrite.
 * - Uses `Pair(userId, keyId)` map keys and purges expired challenges/nonces.
 * - Enforces atomic, sticky 4-eyes freeze across `cuentaDestino`, `codEIF`, AND `nit` changes.
 * - Tracks cumulative daily fast-auth spend (`dailyFastLimitBobMinor`) and issues a server-bound
 *   `stepUpChallengeCode` rather than trusting a raw client boolean.
 * - Verifies `vaultItemId`, `qrRawSha256`, `frozenUsers` inside lock, and commits `usedNonces` ONLY
 *   after cryptographic signature verification succeeds!
 */
class P256DynamicLinkingEngine(
    private val challengeTtlMs: Long = 120_000L,
    private val newDeviceCoolingWindowMs: Long = 86_400_000L,
    private val dailyFastLimitBobMinor: Long = 40_000L,
) : HardwareTransactionSignerVerifierPort {

  private val keys = ConcurrentHashMap<Pair<String, String>, EnrolledHardwareKey>()
  private val challenges = ConcurrentHashMap<String, StoredChallenge>()
  private val usedNonces = ConcurrentHashMap<String, Long>() // nonce -> expiresAtMs
  private val frozenUsers = ConcurrentHashMap.newKeySet<String>()
  private val merchants = ConcurrentHashMap<String, VerifiedMerchantEntry>()
  private val dailyFastSpent = ConcurrentHashMap<Pair<String, Long>, Long>()

  private data class StoredChallenge(
      val challenge: DynamicLinkingChallenge,
      val antiQuishLevel: AntiQuishingLevel,
      var consumed: Boolean = false,
  )

  fun setFastAuthorizationsFrozen(userId: UserId, frozen: Boolean) {
    if (frozen) frozenUsers.add(userId.value) else frozenUsers.remove(userId.value)
  }

  fun isFastAuthorizationsFrozen(userId: UserId): Boolean = userId.value in frozenUsers

  fun clearUserState(userId: UserId) {
    val uid = userId.value
    frozenUsers.remove(uid)
    keys.keys.removeIf { it.first == uid }
    challenges.entries.removeIf { it.value.challenge.userId == uid }
    dailyFastSpent.keys.removeIf { it.first == uid }
  }

  /**
   * Sticky, atomic 4-eyes merchant upsert (`Claude P1 #1` + `Codex P1 #5`): Once frozen (or if
   * `cuentaDestino`, `codEIF`, or `nit` changes), `frozen` stays `true` until
   * `revalidateFrozenMerchant4Eyes` is invoked with distinct 4-eyes approvers!
   */
  fun upsertMerchant4Eyes(entry: VerifiedMerchantEntry): VerifiedMerchantEntry {
    return merchants.compute(entry.merchantId) { _, existing ->
      if (existing == null) {
        entry
      } else {
        require(entry.version >= existing.version) { "Non-monotonic merchant version" }
        val sensitiveChanged =
            existing.cuentaDestino != entry.cuentaDestino ||
                !existing.codEIF.equals(entry.codEIF, ignoreCase = true) ||
                existing.nit != entry.nit
        val mustFreeze = existing.frozen || entry.frozen || sensitiveChanged
        entry.copy(frozen = mustFreeze)
      }
    }!!
  }

  fun revalidateFrozenMerchant4Eyes(
      merchantId: String,
      approver1: String,
      approver2: String,
  ): VerifiedMerchantEntry {
    require(approver1.isNotBlank() && approver2.isNotBlank() && approver1 != approver2) {
      "Distinct 4-eyes approvers required to unfreeze merchant"
    }
    return merchants.compute(merchantId) { _, current ->
      requireNotNull(current) { "Unknown merchant $merchantId" }
      current.copy(
          version = current.version + 1,
          approvedBy1 = approver1,
          approvedBy2 = approver2,
          frozen = false,
      )
    }!!
  }

  fun listMerchants(): List<VerifiedMerchantEntry> = merchants.values.sortedBy { it.merchantId }

  override fun registerDeviceKey(
      userId: UserId,
      keyId: String,
      platform: String,
      publicKeySpkiBase64: String,
      attestationVerified: Boolean,
      enrolledAtMs: Long,
  ) {
    val keyBytes = Base64.getDecoder().decode(publicKeySpkiBase64)
    val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
    require(pub is ECPublicKey && pub.params.curve.field.fieldSize == 256) {
      "INVALID_EC_CURVE_MUST_BE_P256"
    }
    val mapKey = userId.value to keyId
    val existing =
        keys.putIfAbsent(
            mapKey,
            EnrolledHardwareKey(
                userId = userId.value,
                keyId = keyId,
                platform = platform,
                publicKeySpkiBase64 = publicKeySpkiBase64,
                attestationVerified = attestationVerified,
                enrolledAtMs = enrolledAtMs,
            ))
    require(existing == null) { "DEVICE_KEY_ID_ALREADY_REGISTERED:$keyId" }
  }

  fun requiresStepUp(
      userId: UserId,
      deviceKeyId: String,
      vaultItem: VaultQrItem,
      nowMs: Long,
  ): Boolean {
    val key = keys[userId.value to deviceKeyId] ?: return true
    val recentlyEnrolled = (nowMs - key.enrolledAtMs) < newDeviceCoolingWindowMs
    val amountMinor = vaultItem.decryptedCobro?.importeMinor ?: Long.MAX_VALUE
    val epochDay = nowMs / 86_400_000L
    val spentToday = dailyFastSpent.getOrDefault(userId.value to epochDay, 0L)
    val exceedsDailyFastCap = Math.addExact(spentToday, amountMinor) > dailyFastLimitBobMinor
    val untrustedRecipient =
        vaultItem.antiQuishLevel == AntiQuishingLevel.NEW_RECIPIENT_REVIEW ||
            vaultItem.antiQuishLevel == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH
    return !key.attestationVerified || recentlyEnrolled || exceedsDailyFastCap || untrustedRecipient
  }

  override fun issueChallenge(
      userId: UserId,
      vaultItem: VaultQrItem,
      deviceKeyId: String,
      orderRef: String,
      nowMs: Long,
  ): DynamicLinkingChallenge {
    purgeExpired(nowMs)
    check(userId.value !in frozenUsers) { "FAST_AUTH_FROZEN_BY_USER_KILL_SWITCH" }
    check(vaultItem.userId == userId.value) { "CROSS_TENANT_VAULT_ACCESS_DENIED" }
    check(
        vaultItem.state == VaultState.PENDIENTE ||
            vaultItem.state == VaultState.REQUIERE_REVISION) {
          "QR_NOT_IN_PAYABLE_STATE:${vaultItem.state}"
        }
    check(vaultItem.antiQuishLevel != AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH) {
      "BLOCKED_BY_ANTI_QUISHING_SHIELD"
    }
    val key = requireNotNull(keys[userId.value to deviceKeyId]) { "UNREGISTERED_DEVICE_KEY" }
    check(!key.revoked) { "REVOKED_DEVICE_KEY" }
    val cobro = requireNotNull(vaultItem.decryptedCobro) { "QR_NOT_DECRYPTED_BY_PROVIDER" }

    val nonce = "nonce_" + UUID.randomUUID().toString().replace("-", "")
    val expiresAt = nowMs + challengeTtlMs
    val stepUpNeeded = requiresStepUp(userId, deviceKeyId, vaultItem, nowMs)
    val stepUpCode =
        if (stepUpNeeded) "stup_" + UUID.randomUUID().toString().replace("-", "").take(16) else null

    val payload =
        DynamicLinkingPayload(
            v = 1,
            payerAccountId = userId.value,
            idQR = cobro.idQR,
            qrRawSha256 = vaultItem.rawQrSha256,
            importeMinor = cobro.importeMinor,
            codMoneda = cobro.codMoneda,
            codEIF = cobro.codEIF,
            cuentaDestino = cobro.cuentaDestino,
            titularDestino = cobro.titularDestino,
            ciDestinatario = cobro.ciDestinatario,
            orderRef = orderRef,
            serverNonce = nonce,
            expiresAtMs = expiresAt,
            deviceKeyId = deviceKeyId,
        )
    val canonical = canonicalJson(payload)
    val digestHex = sha256Hex(canonical)
    val challenge =
        DynamicLinkingChallenge(
            challengeId = "dlc_" + UUID.randomUUID().toString().replace("-", "").take(16),
            userId = userId.value,
            vaultItemId = vaultItem.id,
            payload = payload,
            canonicalJson = canonical,
            digestSha256Hex = digestHex,
            requiresStepUp = stepUpNeeded,
            stepUpChallengeCode = stepUpCode,
        )
    challenges[challenge.challengeId] = StoredChallenge(challenge, vaultItem.antiQuishLevel)
    return challenge
  }

  override fun verifySignatureAndConsume(
      userId: UserId,
      challengeId: String,
      vaultItemId: String,
      qrRawSha256: String,
      deviceKeyId: String,
      signatureDerBase64: String,
      currentCobro: ProviderDecryptedQrCobro,
      providedStepUpToken: String?,
      nowMs: Long,
  ): Boolean {
    purgeExpired(nowMs)
    val stored = challenges[challengeId] ?: return false
    synchronized(stored) {
      if (userId.value in frozenUsers) return false
      if (stored.consumed) return false
      val ch = stored.challenge
      if (ch.userId != userId.value ||
          ch.vaultItemId != vaultItemId ||
          ch.payload.qrRawSha256 != qrRawSha256 ||
          ch.payload.deviceKeyId != deviceKeyId) {
        return false
      }
      if (nowMs > ch.payload.expiresAtMs) return false
      if (usedNonces.containsKey(ch.payload.serverNonce)) return false

      val p = ch.payload
      val exactMatch =
          p.idQR == currentCobro.idQR &&
              p.importeMinor == currentCobro.importeMinor &&
              p.codMoneda == currentCobro.codMoneda &&
              p.codEIF == currentCobro.codEIF &&
              p.cuentaDestino == currentCobro.cuentaDestino &&
              p.titularDestino == currentCobro.titularDestino &&
              p.ciDestinatario == currentCobro.ciDestinatario
      if (!exactMatch) return false

      val key = keys[userId.value to deviceKeyId] ?: return false
      if (key.revoked) return false

      val epochDay = nowMs / 86_400_000L
      val spentToday = dailyFastSpent.getOrDefault(userId.value to epochDay, 0L)
      val needsStepUp =
          ch.requiresStepUp ||
              !key.attestationVerified ||
              (nowMs - key.enrolledAtMs) < newDeviceCoolingWindowMs ||
              Math.addExact(spentToday, currentCobro.importeMinor) > dailyFastLimitBobMinor ||
              stored.antiQuishLevel == AntiQuishingLevel.NEW_RECIPIENT_REVIEW
      if (needsStepUp) {
        val expectedToken = ch.stepUpChallengeCode
        if (expectedToken == null || providedStepUpToken != expectedToken) return false
      }

      val verified =
          try {
            val pubKey =
                KeyFactory.getInstance("EC")
                    .generatePublic(
                        X509EncodedKeySpec(Base64.getDecoder().decode(key.publicKeySpkiBase64)))
            val sigBytes = Base64.getDecoder().decode(signatureDerBase64)
            val payloadBytes = ch.canonicalJson.toByteArray(StandardCharsets.UTF_8)
            if (key.platform == "WEBAUTHN_SANDBOX") {
              Signature.getInstance("SHA256withECDSAinP1363Format").run {
                initVerify(pubKey)
                update(payloadBytes)
                verify(sigBytes)
              }
            } else {
              val derOk =
                  runCatching {
                        Signature.getInstance("SHA256withECDSA").run {
                          initVerify(pubKey)
                          update(payloadBytes)
                          verify(sigBytes)
                        }
                      }
                      .getOrDefault(false)
              derOk ||
                  runCatching {
                        Signature.getInstance("SHA256withECDSAinP1363Format").run {
                          initVerify(pubKey)
                          update(payloadBytes)
                          verify(sigBytes)
                        }
                      }
                      .getOrDefault(false)
            }
          } catch (_: Exception) {
            false
          }

      if (verified) {
        if (usedNonces.putIfAbsent(ch.payload.serverNonce, ch.payload.expiresAtMs) != null) {
          return false
        }
        stored.consumed = true
        if (!needsStepUp) {
          dailyFastSpent.merge(userId.value to epochDay, currentCobro.importeMinor, Math::addExact)
        }
      }
      return verified
    }
  }

  private fun purgeExpired(nowMs: Long) {
    challenges.entries.removeIf { nowMs > it.value.challenge.payload.expiresAtMs }
    usedNonces.entries.removeIf { nowMs > it.value }
  }

  companion object {
    fun generateP256KeyPair(): KeyPair {
      val kpg = KeyPairGenerator.getInstance("EC")
      kpg.initialize(ECGenParameterSpec("secp256r1"))
      return kpg.generateKeyPair()
    }

    fun signCanonicalJson(privateKey: PrivateKey, canonicalJson: String): String {
      val sig = Signature.getInstance("SHA256withECDSA")
      sig.initSign(privateKey)
      sig.update(canonicalJson.toByteArray(StandardCharsets.UTF_8))
      return Base64.getEncoder().encodeToString(sig.sign())
    }

    fun escapeJsonString(s: String): String =
        buildString(s.length + 4) {
          for (ch in s) {
            when (ch) {
              '\\' -> append("\\\\")
              '"' -> append("\\\"")
              '\b' -> append("\\b")
              '\u000C' -> append("\\f")
              '\n' -> append("\\n")
              '\r' -> append("\\r")
              '\t' -> append("\\t")
              else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
          }
        }

    fun canonicalJson(p: DynamicLinkingPayload): String = buildString {
      append("{")
      append("\"ciDestinatario\":\"").append(escapeJsonString(p.ciDestinatario)).append("\",")
      append("\"codEIF\":\"").append(escapeJsonString(p.codEIF)).append("\",")
      append("\"codMoneda\":\"").append(p.codMoneda.name).append("\",")
      append("\"cuentaDestino\":\"").append(escapeJsonString(p.cuentaDestino)).append("\",")
      append("\"deviceKeyId\":\"").append(escapeJsonString(p.deviceKeyId)).append("\",")
      append("\"expiresAtMs\":").append(p.expiresAtMs).append(",")
      append("\"idQR\":\"").append(escapeJsonString(p.idQR)).append("\",")
      append("\"importeMinor\":").append(p.importeMinor).append(",")
      append("\"orderRef\":\"").append(escapeJsonString(p.orderRef)).append("\",")
      append("\"payerAccountId\":\"").append(escapeJsonString(p.payerAccountId)).append("\",")
      append("\"qrRawSha256\":\"").append(escapeJsonString(p.qrRawSha256)).append("\",")
      append("\"serverNonce\":\"").append(escapeJsonString(p.serverNonce)).append("\",")
      append("\"titularDestino\":\"").append(escapeJsonString(p.titularDestino)).append("\",")
      append("\"v\":").append(p.v)
      append("}")
    }

    fun sha256Hex(s: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(s.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
  }
}
