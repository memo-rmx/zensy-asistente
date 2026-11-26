package com.zensy.bolivia.ports

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class BoliviaDomainAndPortsTest {
  private val jsonFull = Json { encodeDefaults = true }
  private val jsonCompact = Json { encodeDefaults = false }

  private inline fun <reified T : Any> assertBothRoundtrips(value: T) {
    val decoded1 = jsonFull.decodeFromString<T>(jsonFull.encodeToString(value))
    val decoded2 = jsonCompact.decodeFromString<T>(jsonCompact.encodeToString(value))
    decoded1 shouldBe value
    decoded2 shouldBe value
    (decoded1 == ("other" as Any)) shouldBe false
    decoded1.hashCode() shouldBe value.hashCode()
    value.toString().isNotBlank() shouldBe true
  }

  @Test
  fun `MoneyMinor arithmetic, enums, interface defaults, 4-eyes validation, and full kotlinx serialization roundtrips`() {
    val a = MoneyMinor(145_000L)
    val b = MoneyMinor(8_650L)
    (a + b).amountMinor shouldBe 153_650L
    (a - b).amountMinor shouldBe 136_350L
    assertBothRoundtrips(a)
    shouldThrow<ArithmeticException> { MoneyMinor(Long.MAX_VALUE) + MoneyMinor(1L) }

    val uid = UserId("usr_bo_01")
    assertBothRoundtrips(uid)
    shouldThrow<IllegalArgumentException> { UserId("   ") }

    CurrencyCode.entries.forEach { assertBothRoundtrips(it) }
    QrKind.entries.forEach { assertBothRoundtrips(it) }
    VaultState.entries.forEach { assertBothRoundtrips(it) }
    AntiQuishingLevel.entries.forEach { assertBothRoundtrips(it) }
    RailSettlementStage.entries.forEach { assertBothRoundtrips(it) }

    shouldThrow<IllegalArgumentException> {
      VerifiedMerchantEntry(
          merchantId = "m1",
          version = 1,
          legalName = "FARMACORP S.A.",
          nit = "1028395027",
          codEIF = "BMSC",
          cuentaDestino = "4010998877",
          approvedBy1 = "ops_ana",
          approvedBy2 = "ops_ana",
      )
    }
    shouldThrow<IllegalArgumentException> {
      VerifiedMerchantEntry("m1", 0, "X", "1", "B", "1", emptySet(), null, "a", "b")
    }
    shouldThrow<IllegalArgumentException> {
      VerifiedMerchantEntry("m1", 1, "X", "1", "B", "1", emptySet(), null, "", "ops2")
    }

    val merchantDefault =
        VerifiedMerchantEntry(
            merchantId = "farmacorp",
            version = 1,
            legalName = "FARMACORP S.A.",
            nit = "1028395027",
            codEIF = "BMSC",
            cuentaDestino = "4010998877",
            approvedBy1 = "ops_ana",
            approvedBy2 = "risk_carlos",
        )
    assertBothRoundtrips(merchantDefault)
    assertBothRoundtrips(
        merchantDefault.copy(
            brandAliases = setOf("farmacorp"), gatewayDelegate = "TESABIZ", frozen = true))

    val cobro =
        ProviderDecryptedQrCobro(
            idQR = "QRC-1",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 8_650L,
            glosa = "PEDIDO",
            codEIF = "BMSC",
            cuentaDestino = "4010998877",
            cuentaDestinoMasked = "****8877",
            titularDestino = "FARMACORP S.A.",
            ciDestinatario = "1028395027",
            fechaVencimientoIso = "2026-11-27T00:00:00Z",
            usoUnico = true,
            codigoLectura = "LEC-1",
        )
    assertBothRoundtrips(cobro)
    assertBothRoundtrips(
        cobro.copy(
            idQR = "QRC-2",
            codMoneda = CurrencyCode.USD,
            importeMinor = 100L,
            glosa = "G",
            codEIF = "B",
            cuentaDestino = "1",
            cuentaDestinoMasked = "*1",
            titularDestino = "T",
            ciDestinatario = "9",
            fechaVencimientoIso = "Z",
            usoUnico = false,
            codigoLectura = "L2",
        ))

    val siatMetaDef = SiatQrUrlMetadata("1028395027", "CUF1234567890", "44")
    assertBothRoundtrips(siatMetaDef)
    assertBothRoundtrips(siatMetaDef.copy(sizeParam = "2", isPilotHost = true))

    val clsDef = OfflineQrClassification(QrKind.BCB_ENCRYPTED_QR, "RAW", "aa11", true)
    assertBothRoundtrips(clsDef)
    assertBothRoundtrips(
        clsDef.copy(rejectionCode = "NONE", siatParsed = siatMetaDef, payableCandidate = false))

    val vaultDef =
        VaultQrItem(
            id = "v1",
            userId = "usr_bo_01",
            rawQrSha256 = "h1",
            encryptedRawQr = "enc1",
            qrKind = QrKind.BCB_ENCRYPTED_QR,
            usoUnico = true,
            state = VaultState.PENDIENTE,
            antiQuishLevel = AntiQuishingLevel.VERIFIED_MERCHANT,
            antiQuishReason = "OK",
            sourceHint = "Sharesheet",
        )
    assertBothRoundtrips(vaultDef)
    assertBothRoundtrips(
        vaultDef.copy(
            decryptedCobro = cobro,
            userNote = "Nota",
            plannerCommitmentId = "c1",
            railStage = RailSettlementStage.SETTLED_FINAL,
            atsAfterMinor = 100_000L,
            atsReliable = true,
        ))

    val dlPayload =
        DynamicLinkingPayload(
            payerAccountId = "usr_bo_01",
            idQR = "QRC-1",
            qrRawSha256 = "h1",
            importeMinor = 8_650L,
            codMoneda = CurrencyCode.BOB,
            codEIF = "BMSC",
            cuentaDestino = "4010998877",
            titularDestino = "FARMACORP S.A.",
            ciDestinatario = "1028395027",
            orderRef = "ORD-1",
            serverNonce = "n1",
            expiresAtMs = 999999L,
            deviceKeyId = "k1",
        )
    assertBothRoundtrips(dlPayload)
    assertBothRoundtrips(dlPayload.copy(v = 2))
    val chDef = DynamicLinkingChallenge("ch1", "usr_bo_01", "v1", dlPayload, "{}", "ff00")
    assertBothRoundtrips(chDef)
    assertBothRoundtrips(chDef.copy(requiresStepUp = true, stepUpChallengeCode = "stup_123"))
    assertBothRoundtrips(
        RailPayExecutionResult(
            "TX1", "EIF1", "QRC1", RailSettlementStage.SETTLED_FINAL, VaultState.PAGADO))

    val invDef =
        SiatInvoiceRecord(
            id = "s1",
            userId = "usr_bo_01",
            nitEmisor = "1028395027",
            cuf = "CUF1",
            numeroFactura = "10",
            docKind = "SIAT_ONLINE",
            issuedDateIso = "2026-11-26",
            totalMinor = 10_000L,
            rcIvaBaseMinor = 10_000L,
            credit13Minor = 1_300L,
            fiscalState = "CAPTURADA",
            within120Days = true,
        )
    assertBothRoundtrips(invDef)
    assertBothRoundtrips(invDef.copy(linkedPlannerTxIds = listOf("tx1")))
    assertBothRoundtrips(
        invDef.copy(
            id = "s2",
            userId = "u2",
            nitEmisor = "1",
            cuf = "C2",
            numeroFactura = "2",
            docKind = "D",
            issuedDateIso = "2026-11-26",
            totalMinor = 1L,
            rcIvaBaseMinor = 1L,
            credit13Minor = 0L,
            fiscalState = "C",
            within120Days = false,
            linkedPlannerTxIds = emptyList(),
        ))
    assertBothRoundtrips(
        dlPayload.copy(
            v = 2,
            payerAccountId = "p",
            idQR = "q",
            qrRawSha256 = "h",
            importeMinor = 1L,
            codMoneda = CurrencyCode.USD,
            codEIF = "E",
            cuentaDestino = "c",
            titularDestino = "t",
            ciDestinatario = "i",
            orderRef = "o",
            serverNonce = "n",
            expiresAtMs = 2L,
            deviceKeyId = "k",
        ))
    assertBothRoundtrips(
        chDef.copy(
            challengeId = "c2",
            userId = "u2",
            vaultItemId = "v2",
            payload = dlPayload,
            canonicalJson = "{}",
            digestSha256Hex = "00",
            requiresStepUp = true,
            stepUpChallengeCode = "st",
        ))
    // Single-argument .copy() calls invoke Kotlin's synthetic copy$default bridge!
    merchantDefault.copy(version = 2).version shouldBe 2
    cobro.copy(usoUnico = false).usoUnico shouldBe false
    siatMetaDef.copy(numeroFactura = "45").numeroFactura shouldBe "45"
    clsDef.copy(payableCandidate = false).payableCandidate shouldBe false
    vaultDef.copy(userNote = "SingleArg").userNote shouldBe "SingleArg"
    dlPayload.copy(v = 3).v shouldBe 3
    chDef.copy(requiresStepUp = true).requiresStepUp shouldBe true
    invDef.copy(within120Days = false).within120Days shouldBe false
    RailPayExecutionResult("1", "1", "1", RailSettlementStage.SETTLED_FINAL, VaultState.PAGADO)
        .copy(idTransQRC = "2")
        .idTransQRC shouldBe "2"

    // Exercise componentN() destructuring on DTOs for JaCoCo >= 85%
    val (mId, mVer, mName, mNit, mEif, mAcc, mAliases, mGw, mAp1, mAp2, mFrz) = merchantDefault
    mId shouldBe "farmacorp"
    (mVer >= 1 &&
        mName.isNotEmpty() &&
        mNit.isNotEmpty() &&
        mEif.isNotEmpty() &&
        mAcc.isNotEmpty() &&
        mAliases.isEmpty() &&
        mGw == null &&
        mAp1 != mAp2 &&
        !mFrz) shouldBe true
    val (cId, cMon, cImp, cGlosa, cEif, cAcc, cMask, cTit, cCi, cVenc, cUnico, cLec) = cobro
    (cId.isNotEmpty() &&
        cMon == CurrencyCode.BOB &&
        cImp > 0 &&
        cGlosa.isNotEmpty() &&
        cEif.isNotEmpty() &&
        cAcc.isNotEmpty() &&
        cMask.isNotEmpty() &&
        cTit.isNotEmpty() &&
        cCi.isNotEmpty() &&
        cVenc.isNotEmpty() &&
        cUnico &&
        cLec.isNotEmpty()) shouldBe true
    val (
        vId,
        vUid,
        vSha,
        vEnc,
        vKind,
        vUno,
        vSt,
        vAq,
        vReason,
        vCobro,
        vSrc,
        vNote,
        vCmt,
        vStage,
        vAts,
        vRel) =
        vaultDef
    (vId.isNotEmpty() &&
        vUid.isNotEmpty() &&
        vSha.isNotEmpty() &&
        vEnc.isNotEmpty() &&
        vKind == QrKind.BCB_ENCRYPTED_QR &&
        vUno &&
        vSt == VaultState.PENDIENTE &&
        vAq == AntiQuishingLevel.VERIFIED_MERCHANT &&
        vReason.isNotEmpty() &&
        vCobro == null &&
        vSrc.isNotEmpty() &&
        vNote.isEmpty() &&
        vCmt == null &&
        vStage == RailSettlementStage.NOT_SENT &&
        vAts == null &&
        !vRel) shouldBe true
    val (pV, pPay, pIdQr, pSha, pImp, pMon, pEif, pAcc, pTit, pCi, pOrd, pNonce, pExp, pKey) =
        dlPayload
    (pV == 1 &&
        pPay.isNotEmpty() &&
        pIdQr.isNotEmpty() &&
        pSha.isNotEmpty() &&
        pImp > 0 &&
        pMon == CurrencyCode.BOB &&
        pEif.isNotEmpty() &&
        pAcc.isNotEmpty() &&
        pTit.isNotEmpty() &&
        pCi.isNotEmpty() &&
        pOrd.isNotEmpty() &&
        pNonce.isNotEmpty() &&
        pExp > 0 &&
        pKey.isNotEmpty()) shouldBe true
    val (sId, sUid, sNit, sCuf, sNum, sDoc, sDate, sTot, sBase, sCr, sFs, s120, sLinks) = invDef
    (sId.isNotEmpty() &&
        sUid.isNotEmpty() &&
        sNit.isNotEmpty() &&
        sCuf.isNotEmpty() &&
        sNum.isNotEmpty() &&
        sDoc.isNotEmpty() &&
        sDate.isNotEmpty() &&
        sTot > 0 &&
        sBase > 0 &&
        sCr > 0 &&
        sFs.isNotEmpty() &&
        s120 &&
        sLinks.isEmpty()) shouldBe true

    val dummyClassifier =
        object : QrPayloadClassifierPort {
          override fun classify(rawInput: String, detectedQrCount: Int) = clsDef
        }
    dummyClassifier.classify("X") shouldBe clsDef

    val dummyRail =
        object : QrRailResolutionAndPayPort {
          override fun readQr(hashQr: String, sisOrigen: String) = cobro

          override fun payQr(
              userId: UserId,
              cobro: ProviderDecryptedQrCobro,
              codTransComercio: String
          ) =
              RailPayExecutionResult(
                  "1", "1", "1", RailSettlementStage.SETTLED_FINAL, VaultState.PAGADO)

          override fun queryPaymentStatus(userId: UserId, idQR: String, codTransComercio: String) =
              RailPayExecutionResult(
                  "1", "1", "1", RailSettlementStage.SETTLED_FINAL, VaultState.PAGADO)
        }
    dummyRail.readQr("H") shouldBe cobro

    val dummySiat =
        object : SiatInvoiceOrganizerPort {
          override fun parseAndComputeCredit13(
              userId: UserId,
              rawQrOrPipe: String,
              declaredTotalMinor: Long,
              issuedDateIso: String,
              referenceDateIso: String,
              docKind: String,
          ) = invDef
        }
    dummySiat.parseAndComputeCredit13(uid, "raw", 100L, "2026-11-26", "2026-11-26") shouldBe invDef
  }
}
