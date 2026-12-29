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
    BillerEcosystem.entries.forEach { assertBothRoundtrips(it) }
    GroupCollectionKind.entries.forEach { assertBothRoundtrips(it) }
    UnitConciliationState.entries.forEach { assertBothRoundtrips(it) }
    LedgerEnvelopeScope.entries.forEach { assertBothRoundtrips(it) }
    BoliviaCityCode.entries.forEach { assertBothRoundtrips(it) }
    ProductSafetyCategory.entries.forEach { assertBothRoundtrips(it) }
    WhatsAppScopedIntent.entries.forEach { assertBothRoundtrips(it) }

    val billerRes =
        BillerLookupResult(
            ecosystem = BillerEcosystem.RUAT_REMINDER_ONLY,
            billerCode = "RUAT",
            referenceMasked = "****1234",
            amountMinor = null,
            dueDateIso = "2026-12-15",
            directPaymentSupported = false,
        )
    assertBothRoundtrips(billerRes)
    assertBothRoundtrips(
        billerRes.copy(reminderOnlyPortalUrl = "https://www.ruat.gob.bo", amountMinor = 100L))
    billerRes.copy(billerCode = "R2").billerCode shouldBe "R2"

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
    invDef.copy(nitComprador = "4829104").nitComprador shouldBe "4829104"
    invDef.copy(buyerEligibleF110 = false).buyerEligibleF110 shouldBe false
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
    val (
        sId,
        sUid,
        sNit,
        sCuf,
        sNum,
        sDoc,
        sDate,
        sTot,
        sBase,
        sCr,
        sFs,
        s120,
        sLinks,
        sNitComp,
        sElig) =
        invDef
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
        sLinks.isEmpty() &&
        sNitComp.isEmpty() &&
        sElig) shouldBe true

    BillerEcosystem.entries.size shouldBe 7
    GroupCollectionKind.entries.size shouldBe 2
    UnitConciliationState.entries.size shouldBe 5
    LedgerEnvelopeScope.entries.size shouldBe 5

    val billerRes2 =
        BillerLookupResult(
            ecosystem = BillerEcosystem.LIBELULA_TODOTIX,
            billerCode = "CONDO_TORRE_SUR",
            referenceMasked = "**4B",
            amountMinor = 35_000L,
            dueDateIso = "2026-12-05",
            directPaymentSupported = true,
        )
    billerRes2.copy(referenceMasked = "**5A").referenceMasked shouldBe "**5A"
    billerRes2
        .copy(reminderOnlyPortalUrl = "https://www.ruat.gob.bo")
        .reminderOnlyPortalUrl shouldBe "https://www.ruat.gob.bo"
    val (bEco, bCode, bRef, bAmt, bDue, bUrl, bDir) = billerRes2
    (bEco == BillerEcosystem.LIBELULA_TODOTIX &&
        bCode.isNotEmpty() &&
        bRef.isNotEmpty() &&
        bAmt == 35_000L &&
        bDue.isNotEmpty() &&
        bUrl == null &&
        bDir) shouldBe true

    val dummyBillerPort =
        object : BillerAndGroupConciliationPort {
          override fun lookupServiceDebtOrReminder(
              ecosystem: BillerEcosystem,
              billerCode: String,
              customerReference: String,
          ): BillerLookupResult = billerRes2
        }
    dummyBillerPort
        .lookupServiceDebtOrReminder(BillerEcosystem.LIBELULA_TODOTIX, "CONDO", "4B")
        .amountMinor shouldBe 35_000L

    val partnerOrder =
        PartnerCartQrOrder(
            orderRef = "FC-2026-9001",
            merchantId = "farmacorp",
            importeMinor = 9_850L,
            codMoneda = CurrencyCode.BOB,
            expiresAtIso = "2026-11-26T23:59:59-04:00",
            rawQr = "BCB1:ENC:FARMACORP_PARTNER_9850",
            fulfillmentSlaEs = "Despacho 24-48h por Farmacorp S.A.",
        )
    assertBothRoundtrips(partnerOrder)
    partnerOrder.copy(orderRef = "FC-2").orderRef shouldBe "FC-2"
    val (oRef, oMer, oImp, oMon, oExp, oQr, oSla) = partnerOrder
    (oRef.isNotEmpty() &&
        oMer == "farmacorp" &&
        oImp == 9_850L &&
        oMon == CurrencyCode.BOB &&
        oExp.isNotEmpty() &&
        oQr.isNotEmpty() &&
        oSla.isNotEmpty()) shouldBe true
    val dummyWebToQr =
        object : AssistedWebToQrPort {
          override fun requestPartnerOrderQr(
              merchantId: String,
              city: BoliviaCityCode,
              expectedTotalMinor: Long,
              buyerNit: String,
              buyerName: String,
          ): PartnerCartQrOrder = partnerOrder
        }
    dummyWebToQr
        .requestPartnerOrderQr("farmacorp", BoliviaCityCode.SCZ, 9_850L, "4829104", "FLORES MAMANI")
        .orderRef shouldBe "FC-2026-9001"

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

    // Ola Cierre-2: Cover KB-06, KB-08..KB-12 + Diaspora (REQ-B35) + MobileTopUp (REQ-B38) DTOs
    val catItem =
        CommerceCatalogItemDto(
            "chavez",
            "CH-DERM-01",
            "7770002000109",
            "Gel Limpiador",
            7_400L,
            10,
            ProductSafetyCategory.PERSONAL_CARE)
    assertBothRoundtrips(catItem)
    catItem.copy(stockAvailable = 5).stockAvailable shouldBe 5

    val snapDto = PlannerSingleCountSnapshotDto(60_500L, 15_000L, 18_500L, 166_350L, true)
    assertBothRoundtrips(snapDto)
    snapDto.copy(atsReliable = false).atsReliable shouldBe false

    val ocrRes =
        ReceiptOcrExtractionResult(
            accepted = true,
            confidenceBps = 9_200,
            docKind = "UTILITY_HOME_OCR_RND",
            nitEmisor = "1028113024",
            numeroDocumentoRef = "8810",
            amountMinor = 18_400L,
            issuedDateIso = "2026-11-26",
        )
    assertBothRoundtrips(ocrRes)
    ocrRes.copy(accepted = false, abstainedReasonCode = "LOW").accepted shouldBe false

    val routedGen =
        RoutedAssistantGeneration(
            "Respuesta",
            "tri-router:gemma-4",
            "vault_list_qrs",
            "A0",
            false,
        )
    assertBothRoundtrips(routedGen)
    routedGen.copy(usedDeterministicFallback = true).usedDeterministicFallback shouldBe true

    val diasp =
        DiasporaBillSettlementReceipt(
            "QT-1",
            "u_ext",
            "Madre SCZ",
            BillerEcosystem.SINTESIS_PAGOSNET,
            "CRE",
            "****4B",
            35_000L,
            116_800L,
            99L,
            3_096L,
            "R-EXT-1",
            "R-BOL-1",
        )
    assertBothRoundtrips(diasp)
    diasp.copy(senderFeeUsdMinor = 120L).senderFeeUsdMinor shouldBe 120L

    val topUp =
        MobileTopUpExecutionDto("TOP-1", "ENTEL", "+591 ****2345", 3_000L, "ACREDITADO_B2B", 390L)
    assertBothRoundtrips(topUp)
    topUp.copy(packageBobMinor = 5_000L).packageBobMinor shouldBe 5_000L
  }
}
