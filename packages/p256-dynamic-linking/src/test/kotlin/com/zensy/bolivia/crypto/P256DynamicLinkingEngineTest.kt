package com.zensy.bolivia.crypto

import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrKind
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.ports.VaultState
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.junit.jupiter.api.Test

class P256DynamicLinkingEngineTest {

  private val cobro =
      ProviderDecryptedQrCobro(
          idQR = "QRC-FCORP-1",
          codMoneda = CurrencyCode.BOB,
          importeMinor = 8_650L,
          glosa = "FARMACORP",
          codEIF = "BMSC",
          cuentaDestino = "4010998877",
          cuentaDestinoMasked = "****8877",
          titularDestino = "FARMACORP S.A.",
          ciDestinatario = "1028395027",
          fechaVencimientoIso = "2026-11-27T00:00:00Z",
          usoUnico = true,
          codigoLectura = "LEC-1",
      )

  private val vaultItem =
      VaultQrItem(
          id = "v_1",
          userId = "user_a",
          rawQrSha256 = "abcd1234",
          encryptedRawQr = "ENC",
          qrKind = QrKind.BCB_ENCRYPTED_QR,
          usoUnico = true,
          state = VaultState.PENDIENTE,
          antiQuishLevel = AntiQuishingLevel.VERIFIED_MERCHANT,
          antiQuishReason = "OK",
          decryptedCobro = cobro,
          sourceHint = "Test",
      )

  @Test
  fun `verifies DER and WebCrypto P1363, binds vaultItemId and hash, enforces server step-up token, daily accumulator, and curve check`() {
    val engine = P256DynamicLinkingEngine()
    val userA = UserId("user_a")
    val kp = P256DynamicLinkingEngine.generateP256KeyPair()
    val spki = Base64.getEncoder().encodeToString(kp.public.encoded)
    val now = 1_800_000_000_000L

    // Reject non-P256 curve (secp384r1) and duplicate keyId overwrite (`Claude P1 #9`)
    val kp384 =
        KeyPairGenerator.getInstance("EC")
            .apply { initialize(ECGenParameterSpec("secp384r1")) }
            .generateKeyPair()
    shouldThrow<IllegalArgumentException> {
      engine.registerDeviceKey(
          userA,
          "k_bad",
          "STRONGBOX",
          Base64.getEncoder().encodeToString(kp384.public.encoded),
          true,
          now)
    }

    engine.registerDeviceKey(userA, "k1", "STRONGBOX", spki, true, now - 5 * 86_400_000L)
    shouldThrow<IllegalArgumentException> {
      engine.registerDeviceKey(userA, "k1", "STRONGBOX", spki, true, now)
    }
    engine.requiresStepUp(userA, "k1", vaultItem, now) shouldBe false

    val ch1 = engine.issueChallenge(userA, vaultItem, "k1", "ORD-1", now)
    val sigDer = P256DynamicLinkingEngine.signCanonicalJson(kp.private, ch1.canonicalJson)

    // 1. Tampering 1 centavo, wrong vaultItemId, or wrong qrRawSha256 MUST fail WITHOUT burning
    // nonce!
    engine.verifySignatureAndConsume(
        userA,
        ch1.challengeId,
        "v_1",
        "abcd1234",
        "k1",
        sigDer,
        cobro.copy(importeMinor = 8_651L),
        null,
        now + 1_000L) shouldBe false
    engine.verifySignatureAndConsume(
        userA,
        ch1.challengeId,
        "v_other",
        "abcd1234",
        "k1",
        sigDer,
        cobro,
        null,
        now + 1_000L) shouldBe false
    engine.verifySignatureAndConsume(
        userA,
        ch1.challengeId,
        "v_1",
        "wrong_hash",
        "k1",
        sigDer,
        cobro,
        null,
        now + 1_000L) shouldBe false

    // 2. Exact match within TTL succeeds because failed attempts did NOT burn the nonce!
    engine.verifySignatureAndConsume(
        userA, ch1.challengeId, "v_1", "abcd1234", "k1", sigDer, cobro, null, now + 5_000L) shouldBe
        true

    // 3. Replay MUST fail!
    engine.verifySignatureAndConsume(
        userA, ch1.challengeId, "v_1", "abcd1234", "k1", sigDer, cobro, null, now + 6_000L) shouldBe
        false

    // 4. WebCrypto IEEE P1363 platform key (`WEBAUTHN_SANDBOX`) requires server-issued
    // stepUpChallengeCode!
    engine.registerDeviceKey(userA, "k_web", "WEBAUTHN_SANDBOX", spki, false, now)
    val ch2 = engine.issueChallenge(userA, vaultItem, "k_web", "ORD-2", now)
    ch2.requiresStepUp shouldBe true
    val p1363Bytes =
        Signature.getInstance("SHA256withECDSAinP1363Format").run {
          initSign(kp.private)
          update(ch2.canonicalJson.toByteArray(StandardCharsets.UTF_8))
          sign()
        }
    val p1363B64 = Base64.getEncoder().encodeToString(p1363Bytes)
    // Missing or wrong stepUpToken rejected!
    engine.verifySignatureAndConsume(
        userA,
        ch2.challengeId,
        "v_1",
        "abcd1234",
        "k_web",
        p1363B64,
        cobro,
        "wrong_token",
        now + 1_000L) shouldBe false
    engine.verifySignatureAndConsume(
        userA,
        ch2.challengeId,
        "v_1",
        "abcd1234",
        "k_web",
        p1363B64,
        cobro,
        ch2.stepUpChallengeCode,
        now + 1_000L,
    ) shouldBe true

    // 5. Daily fast-limit accumulator (`Bs 400.00` = `40_000` minor): after Bs 86.50 + Bs 350.00 >
    // Bs 400.00 -> requires step-up!
    val item350 = vaultItem.copy(id = "v_350", decryptedCobro = cobro.copy(importeMinor = 35_000L))
    val chDaily = engine.issueChallenge(userA, item350, "k1", "ORD-350", now + 2_000L)
    chDaily.requiresStepUp shouldBe true

    // 6. Control-char escaping in canonicalJson (`Claude P2` + `Codex P2`)
    val escaped = P256DynamicLinkingEngine.escapeJsonString("LINE1\n\r\t\b\u000CLINE2\u0007\"\\")
    escaped shouldContain "\\n"
    escaped shouldContain "\\u0007"

    // 7. Purge expired challenges/nonces, invalid base64 signature, freeze switch, and
    // clearUserState
    val chExp = engine.issueChallenge(userA, vaultItem, "k1", "ORD-EXP", now)
    engine.verifySignatureAndConsume(
        userA,
        chExp.challengeId,
        "v_1",
        "abcd1234",
        "k1",
        "!!!NOT_BASE64!!!",
        cobro,
        chExp.stepUpChallengeCode,
        now + 1_000L) shouldBe false
    engine.verifySignatureAndConsume(
        userA,
        chExp.challengeId,
        "v_1",
        "abcd1234",
        "k1",
        sigDer,
        cobro,
        chExp.stepUpChallengeCode,
        now + 200_000L) shouldBe false

    engine.setFastAuthorizationsFrozen(userA, true)
    engine.isFastAuthorizationsFrozen(userA) shouldBe true
    shouldThrow<IllegalStateException> {
      engine.issueChallenge(userA, vaultItem, "k1", "ORD-FRZ", now)
    }
    engine.setFastAuthorizationsFrozen(userA, false)
    shouldThrow<IllegalStateException> {
      engine.issueChallenge(UserId("other"), vaultItem, "k1", "ORD-X", now)
    }
    shouldThrow<IllegalStateException> {
      engine.issueChallenge(userA, vaultItem.copy(state = VaultState.PAGADO), "k1", "ORD-P", now)
    }
    shouldThrow<IllegalStateException> {
      engine.issueChallenge(
          userA,
          vaultItem.copy(antiQuishLevel = AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH),
          "k1",
          "ORD-Q",
          now,
      )
    }
    shouldThrow<IllegalArgumentException> {
      engine.issueChallenge(userA, vaultItem, "missing_key", "ORD-M", now)
    }
    engine.clearUserState(userA)
    engine.isFastAuthorizationsFrozen(userA) shouldBe false
    engine.requiresStepUp(userA, "k1", vaultItem, now) shouldBe true

    val hk = EnrolledHardwareKey("u", "k", "STRONGBOX", spki, true, now)
    hk.copy(revoked = true).revoked shouldBe true
    hk.toString().isNotBlank() shouldBe true
    hk.hashCode() shouldBe hk.copy().hashCode()
  }

  @Test
  fun `sticky 4-eyes merchant registry stays frozen across repeated upserts and NIT changes until revalidated`() {
    val engine = P256DynamicLinkingEngine()
    val v1 =
        VerifiedMerchantEntry(
            merchantId = "farmacorp",
            version = 1,
            legalName = "FARMACORP S.A.",
            nit = "1028395027",
            codEIF = "BMSC",
            cuentaDestino = "4010998877",
            approvedBy1 = "ops_a",
            approvedBy2 = "risk_b",
        )
    engine.upsertMerchant4Eyes(v1).frozen shouldBe false

    // Account change freezes merchant
    val changed = v1.copy(version = 2, cuentaDestino = "9999000011")
    engine.upsertMerchant4Eyes(changed).frozen shouldBe true

    // Repeating identical upsert (`frozen=false` in input) MUST remain frozen (`Claude P1 #1`)!
    engine.upsertMerchant4Eyes(changed.copy(version = 3, frozen = false)).frozen shouldBe true

    val unfrozen = engine.revalidateFrozenMerchant4Eyes("farmacorp", "dir_1", "dir_2")
    unfrozen.frozen shouldBe false
    unfrozen.version shouldBe 4

    // NIT change also freezes merchant (`Codex P1 #5`)!
    engine.upsertMerchant4Eyes(unfrozen.copy(version = 5, nit = "9999999999")).frozen shouldBe true
  }
}
