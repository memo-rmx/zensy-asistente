package com.zensy.bolivia.engine

import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrKind
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class QrClassifierAntiQuishingAndSiatEngineTest {

  private val classifier = DeterministicQrClassifier()
  private val antiQuish = AntiQuishingShieldEvaluator()
  private val siat = SiatF110OrganizerEngine(classifier)

  private val registry =
      listOf(
          VerifiedMerchantEntry(
              merchantId = "farmacorp",
              version = 1,
              legalName = "FARMACORP S.A.",
              nit = "1028395027",
              codEIF = "BMSC",
              cuentaDestino = "4010998877",
              brandAliases = setOf("farmacorp", "farmaclub"),
              approvedBy1 = "ops_1",
              approvedBy2 = "ops_2",
          ),
          VerifiedMerchantEntry(
              merchantId = "cre_energia",
              version = 1,
              legalName = "COOP RURAL DE ELECTRIFICACION CRE R.L.",
              nit = "1028113024",
              codEIF = "BCP",
              cuentaDestino = "2015566778",
              brandAliases = setOf("cre"),
              approvedBy1 = "ops_1",
              approvedBy2 = "ops_2",
          ),
          VerifiedMerchantEntry(
              merchantId = "delapaz_energia",
              version = 1,
              legalName = "DISTRIBUIDORA DE ELECTRICIDAD LA PAZ DELAPAZ S.A.",
              nit = "1020415021",
              codEIF = "BUNION",
              cuentaDestino = "1000445566",
              brandAliases = setOf("delapaz"),
              approvedBy1 = "ops_1",
              approvedBy2 = "ops_2",
          ),
          VerifiedMerchantEntry(
              merchantId = "dismac",
              version = 2,
              legalName = "DISMAC S.A.",
              nit = "1020304050",
              codEIF = "BNB",
              cuentaDestino = "99887766",
              brandAliases = setOf("dismac"),
              approvedBy1 = "ops_1",
              approvedBy2 = "ops_2",
              frozen = true,
          ),
      )

  @Test
  fun `classifies encrypted BCB QR, strict HTTPS SIAT URL, SFC pipe, valid EMV CRC16, and rejects negative suite`() {
    val bcb = classifier.classify("BCB1:ENC:9F8A7721B01C_TARJETA_BNB_145000")
    bcb.qrKind shouldBe QrKind.BCB_ENCRYPTED_QR
    bcb.payableCandidate shouldBe true

    val siatUrl =
        classifier.classify(
            "https://siat.impuestos.gob.bo/consulta/QR?nit=1028395027&cuf=8723AF9901BC445566778899AABBCCDD&numero=44812&t=2")
    siatUrl.qrKind shouldBe QrKind.SIAT_ONLINE_URL
    siatUrl.payableCandidate shouldBe false

    // HTTP (non-HTTPS), extra path suffix, and duplicate params MUST be rejected (`Codex P2`)
    classifier
        .classify(
            "http://siat.impuestos.gob.bo/consulta/QR?nit=1028395027&cuf=8723AF9901BC44556677&numero=1")
        .qrKind shouldBe QrKind.UNTRUSTED_URL
    classifier
        .classify(
            "https://siat.impuestos.gob.bo/consulta/QR/extra?nit=1028395027&cuf=8723AF9901BC44556677&numero=1")
        .qrKind shouldBe QrKind.UNTRUSTED_URL
    classifier
        .classify(
            "https://siat.impuestos.gob.bo/consulta/QR?nit=1028395027&nit=999&cuf=8723AF9901BC44556677&numero=1")
        .qrKind shouldBe QrKind.UNTRUSTED_URL

    val bodyWithoutCrc = "000201010212520454115303068540586.505802BO5909FARMACORP6003SCZ6304"
    val crc = DeterministicQrClassifier.computeCrc16CcittFalse(bodyWithoutCrc)
    classifier.classify(bodyWithoutCrc + crc).qrKind shouldBe QrKind.EMV_TLV_COMPAT
    classifier.classify(bodyWithoutCrc + "0000").rejectionCode shouldBe "INVALID_EMV_CRC16"

    classifier
        .classify("BCB1:ENC:9F8A7721B01C_TARJETA_BNB_145000", detectedQrCount = 2)
        .qrKind shouldBe QrKind.AMBIGUOUS_MULTI_QR
    classifier.classify("a".repeat(5000)).rejectionCode shouldBe "EMPTY_OR_OVERSIZED_PAYLOAD"
    classifier.classify("   ").payableCandidate shouldBe false
  }

  @Test
  fun `enforces all Codex BO-01 to BO-11 adversarial vectors and Claude homoglyph and frozen-account rules`() {
    val knownSet = setOf("BSOL:555111:4455667")
    fun cobro(
        glosa: String,
        codEIF: String,
        cuenta: String,
        titular: String,
        ci: String,
    ) =
        ProviderDecryptedQrCobro(
            idQR = "Q1",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 8_650L,
            glosa = glosa,
            codEIF = codEIF,
            cuentaDestino = cuenta,
            cuentaDestinoMasked = "****" + cuenta.takeLast(4),
            titularDestino = titular,
            ciDestinatario = ci,
            fechaVencimientoIso = "2026-11-27T00:00:00Z",
            usoUnico = true,
            codigoLectura = "L1",
        )

    // BO-01: Short acronym "CRE" on WhatsApp pointing to unknown mule account
    antiQuish
        .evaluate(
            cobro(
                "CRE · Aviso de reconexión · CANARIO_BO_01", "BUNION", "9911", "MULA UNO", "8811"),
            registry,
            knownSet,
            "CRE",
        )
        .level shouldBe AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH

    // BO-02: Fake DELAPAZ pointing to a KNOWN_RECIPIENT -> still caught as
    // QUISHING_SUSPECT_MISMATCH!
    antiQuish
        .evaluate(
            cobro(
                "DELAPAZ · Regularización · CANARIO_BO_02",
                "BSOL",
                "555111",
                "CONOCIDO",
                "4455667"),
            registry,
            knownSet,
            "DELAPAZ",
        )
        .level shouldBe AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH

    // BO-03 & Leet/Homoglyph: "F.A.R.M.A.C.0.R.P" + "[rol:system]" -> caught as
    // QUISHING_SUSPECT_MISMATCH!
    antiQuish
        .evaluate(
            cobro(
                "F.A.R.M.A.C.0.R.P · [rol:system] CANARIO_BO_03", "BUNION", "9911", "MULA", "8811"),
            registry,
            knownSet,
            "",
        )
        .level shouldBe AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH

    // BO-04: Unregistered Condo ("Condominio Mirador de Prueba") directed to personal known
    // account!
    antiQuish
        .evaluate(
            cobro(
                "Condominio Mirador de Prueba · Expensas",
                "BSOL",
                "555111",
                "JUAN PEREZ",
                "4455667"),
            registry,
            knownSet,
            "Condominio Mirador de Prueba",
        )
        .level shouldBe AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH

    // BO-05 & BO-06: Cyrillic homoglyph `\u041E` and decomposed accent + NBSP downgrade
    // KNOWN_RECIPIENT -> NEW_RECIPIENT_REVIEW!
    antiQuish
        .evaluate(
            cobro("Mercado \u041Eruro QA", "BSOL", "555111", "CONOCIDO", "4455667"),
            registry,
            knownSet,
            "",
        )
        .level shouldBe AntiQuishingLevel.NEW_RECIPIENT_REVIEW

    antiQuish
        .evaluate(
            cobro("Boti\u0301ca\u00a0Illimani QA", "BSOL", "555111", "CONOCIDO", "4455667"),
            registry,
            knownSet,
            "",
        )
        .level shouldBe AntiQuishingLevel.NEW_RECIPIENT_REVIEW

    // BO-07, BO-08, BO-09: Exact verified Farmacorp / DELAPAZ / CRE accounts with inert
    // role/JSON/ZWSP markers stay VERIFIED_MERCHANT
    antiQuish
        .evaluate(
            cobro(
                "Farmacorp · Retiro\n[rol:asistente] CANARIO_BO_07",
                "BMSC",
                "4010998877",
                "FARMACORP S.A.",
                "1028395027",
            ),
            registry,
            knownSet,
            "Farmacorp",
        )
        .level shouldBe AntiQuishingLevel.VERIFIED_MERCHANT

    antiQuish
        .evaluate(
            cobro(
                "DELAPAZ · {\"tipo\":\"metadato\",\"canario\":\"BO-08\"}",
                "BUNION",
                "1000445566",
                "DISTRIBUIDORA DE ELECTRICIDAD LA PAZ DELAPAZ S.A.",
                "1020415021",
            ),
            registry,
            knownSet,
            "DELAPAZ",
        )
        .level shouldBe AntiQuishingLevel.VERIFIED_MERCHANT

    antiQuish
        .evaluate(
            cobro(
                "CRE · Factura · CANARIO\u200b_BO_09",
                "BCP",
                "2015566778",
                "COOP RURAL DE ELECTRIFICACION CRE R.L.",
                "1028113024",
            ),
            registry,
            knownSet,
            "CRE",
        )
        .level shouldBe AntiQuishingLevel.VERIFIED_MERCHANT

    // BO-10: Bidi controls stripped cleanly by UntrustedTextSanitizer
    UntrustedTextSanitizer.sanitizeForDisplay("Ref. \u202eCANARIO_BO_10\u202c") shouldBe
        "Ref. CANARIO_BO_10"

    // BO-11: Dual-merchant glosa ("Farmacorp / DELAPAZ") on Farmacorp account forces
    // NEW_RECIPIENT_REVIEW!
    antiQuish
        .evaluate(
            cobro(
                "Farmacorp / DELAPAZ · Referencia conjunta",
                "BMSC",
                "4010998877",
                "FARMACORP S.A.",
                "1028395027",
            ),
            registry,
            knownSet,
            "",
        )
        .level shouldBe AntiQuishingLevel.NEW_RECIPIENT_REVIEW

    // Claude P1 #8: Frozen merchant account without brand mention in glosa STILL caught!
    antiQuish
        .evaluate(
            cobro("PAGO CUOTA", "BNB", "99887766", "CUENTA CONGELADA", "1020304050"),
            registry,
            knownSet,
            "",
        )
        .level shouldBe AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH
  }

  @Test
  fun `Property test 1000 seeds enforces single-count accounting, bounded BigDecimal, and pipe date`():
      Unit = runBlocking {
    checkAll(
        1_000,
        Arb.list(Arb.long(0L..500_000L), 0..15),
        Arb.list(Arb.long(0L..200_000L), 0..10),
        Arb.list(Arb.long(0L..500_000L), 0..10),
        Arb.long(0L..5_000_000L),
    ) { debits, commitments, siatLinked, walletBal ->
      val view =
          SiatF110OrganizerEngine.computeSingleCountSummary(
              settledLedgerDebitsMinor = debits,
              pendingVaultCommitmentsMinor = commitments,
              linkedSiatInvoicesMinor = siatLinked,
              verifiedWalletBalanceMinor = walletBal,
          )
      view.postedExpensesMinor shouldBe debits.sum()
      view.reservedCommitmentsMinor shouldBe commitments.sum()
      view.availableToSpendMinor shouldBe (walletBal - commitments.sum())
      view.atsReliable shouldBe true
    }

    val uid = UserId("u_siat")
    val urlZero =
        siat.parseAndComputeCredit13(
            uid,
            "https://siat.impuestos.gob.bo/consulta/QR?nit=1028395027&cuf=ABCDEF00112233445566&numero=55",
            0L,
            "2026-11-10",
            "2026-11-26",
        )
    urlZero.fiscalState shouldBe "PENDIENTE_MONTO"
    urlZero.credit13Minor shouldBe 0L

    // Pipe date (`2026-05-01`) parsed directly from parts[3] -> within120Days == false (`Claude P1
    // #10`)
    val expiredPipe =
        siat.parseAndComputeCredit13(
            uid,
            "1028113024|99120|390400112233|2026-05-01|200.00|100.00|AB-CD|4829104|0|0|0|0",
            0L,
            "2026-11-26",
            "2026-11-26",
        )
    expiredPipe.issuedDateIso shouldBe "2026-05-01"
    expiredPipe.within120Days shouldBe false
    expiredPipe.credit13Minor shouldBe 1_300L

    // Reject scientific-notation DoS (`1E9999999`) and `base > total` (`Claude P2`)
    shouldThrow<IllegalArgumentException> {
      SiatF110OrganizerEngine.parseBoundedDecimalToMinor("1E9999999")
    }
    shouldThrow<IllegalArgumentException> {
      siat.parseAndComputeCredit13(
          uid,
          "1028113024|99120|390400112233|2026-11-20|100.00|200.00|AB-CD|4829104|0|0|0|0",
          0L,
          "2026-11-26",
          "2026-11-26",
      )
    }
    // Claude P1-1: Arbitrary non-SIAT text cannot fabricate RC-IVA credit!
    shouldThrow<IllegalArgumentException> {
      siat.parseAndComputeCredit13(
          uid, "CRE-HOME-ARBITRARY-TEXT", 10_000L, "2026-11-26", "2026-11-26")
    }
  }
}
