package com.zensy.bolivia.engine

import com.zensy.bolivia.ports.UserId
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.time.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.xml.sax.SAXParseException

class SiatXmlAndFlexibleReconcilerTest {

  private val reconciler = SiatXmlAndFlexibleReconciler()
  private val json = Json { encodeDefaults = true }

  @Test
  fun `parses valid SIAT XML, blocks XXE DOCTYPE attacks, handles RND 102100000021 buyer CI rules, voiding, and flexible reconciliation`() {
    val uid = UserId("usr_f110")

    // 1. Block XXE / DOCTYPE attack (`SAXParseException`)!
    val xxeAttack =
        """
        <?xml version="1.0"?>
        <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
        <facturaElectronicaCompraVenta><cabecera><nitEmisor>&xxe;</nitEmisor></cabecera></facturaElectronicaCompraVenta>
        """
            .trimIndent()
    shouldThrow<SAXParseException> {
      reconciler.parseSiatXml(uid, xxeAttack, "4829104", "2026-11-26")
    }

    // 2. Valid SIAT XML matching dependent's CI -> buyerEligibleF110 = true, credit13Minor = 1,300
    val validXml =
        """
        <facturaElectronicaCompraVenta>
          <cabecera>
            <nitEmisor>1028395027</nitEmisor>
            <numeroFactura>501</numeroFactura>
            <cuf>ABCDEF00112233445566778899AABBCC</cuf>
            <fechaEmision>2026-11-15T10:00:00</fechaEmision>
            <numeroDocumento>4829104</numeroDocumento>
            <montoTotal>100.00</montoTotal>
            <montoTotalSujetoIva>100.00</montoTotalSujetoIva>
            <codigoEstado>690</codigoEstado>
          </cabecera>
        </facturaElectronicaCompraVenta>
        """
            .trimIndent()
    val inv1 = reconciler.parseSiatXml(uid, validXml, "4829104", "2026-11-26")
    inv1.fiscalState shouldBe "VALIDADA"
    inv1.buyerEligibleF110 shouldBe true
    inv1.credit13Minor shouldBe 1_300L

    // 3. Buyer CI mismatch on regular invoice -> excluded (`credit13Minor = 0`), AND non-utility
    // NIT
    //    cannot abuse `isHomeUtilityRnd102100000021` (`Claude P1-3`), whereas CRE NIT
    // (`1028113024`) IS eligible!
    val otherCiXml =
        validXml
            .replace(
                "<numeroDocumento>4829104</numeroDocumento>",
                "<numeroDocumento>9999999</numeroDocumento>")
            .replace("ABCDEF00112233445566778899AABBCC", "BBBBBB00112233445566778899AABBCC")
    val mismatchInv =
        reconciler.parseSiatXml(
            uid, otherCiXml, "4829104", "2026-11-26", isHomeUtilityRnd102100000021 = true)
    mismatchInv.buyerEligibleF110 shouldBe false
    mismatchInv.credit13Minor shouldBe 0L

    val creUtilityXml =
        otherCiXml
            .replace("<nitEmisor>1028395027</nitEmisor>", "<nitEmisor>1028113024</nitEmisor>")
            .replace("BBBBBB00112233445566778899AABBCC", "CCCCCC00112233445566778899AABBCC")
    val homeUtilityInv =
        reconciler.parseSiatXml(
            uid, creUtilityXml, "4829104", "2026-11-26", isHomeUtilityRnd102100000021 = true)
    homeUtilityInv.buyerEligibleF110 shouldBe true
    homeUtilityInv.credit13Minor shouldBe 1_300L
    homeUtilityInv.docKind shouldBe "UTILITY_HOME_RND"

    // Codex BO-01 (HALF_EVEN tie 0.50 * 0.13 = 0.065 -> 6 minor) & BO-03 (CRE municipal fees
    // excluded) & BO-04 (missing base rejected)
    val bo01Xml =
        validXml
            .replace("<montoTotal>100.00</montoTotal>", "<montoTotal>0.50</montoTotal>")
            .replace(
                "<montoTotalSujetoIva>100.00</montoTotalSujetoIva>",
                "<montoTotalSujetoIva>0.50</montoTotalSujetoIva>")
            .replace("ABCDEF00112233445566778899AABBCC", "DDDDDD00112233445566778899AABBCC")
    reconciler.parseSiatXml(uid, bo01Xml, "4829104", "2026-11-26").credit13Minor shouldBe 6L

    val bo03CreXml =
        creUtilityXml
            .replace("<montoTotal>100.00</montoTotal>", "<montoTotal>228.70</montoTotal>")
            .replace(
                "<montoTotalSujetoIva>100.00</montoTotalSujetoIva>",
                "<montoTotalSujetoIva>207.30</montoTotalSujetoIva>")
            .replace("CCCCCC00112233445566778899AABBCC", "EEEEEE00112233445566778899AABBCC")
    val bo03Parsed = reconciler.parseSiatXml(uid, bo03CreXml, "4829104", "2026-11-26", true)
    bo03Parsed.totalMinor shouldBe 22_870L
    bo03Parsed.rcIvaBaseMinor shouldBe 20_730L
    bo03Parsed.credit13Minor shouldBe 2_695L

    shouldThrow<IllegalArgumentException> {
      reconciler.parseSiatXml(
          uid,
          validXml.replace("<montoTotalSujetoIva>100.00</montoTotalSujetoIva>", ""),
          "4829104",
          "2026-11-26")
    }
    shouldThrow<IllegalArgumentException> {
      reconciler.parseSiatXml(uid, "<fakeRoot><cabecera/></fakeRoot>", "4829104", "2026-11-26")
    }

    // 4. Flexible multi-cardinality reconciliation (`PARTIAL` 60 + 40 = 100 <= settled 120; 3rd
    // link of 10 exceeds invoice!)
    val link1 =
        reconciler.createValidatedLink(uid, inv1, "tx_120", 12_000L, 6_000L, "PARTIAL", emptyList())
    val link2 =
        reconciler.createValidatedLink(
            uid, inv1, "tx_120", 12_000L, 4_000L, "PARTIAL", listOf(link1))
    shouldThrow<IllegalArgumentException> {
      reconciler.createValidatedLink(
          uid, inv1, "tx_120", 12_000L, 1_000L, "PARTIAL", listOf(link1, link2))
    }
    // Over-allocating transaction (`settledTx = 50.00`, trying `60.00`) MUST fail!
    shouldThrow<IllegalArgumentException> {
      reconciler.createValidatedLink(
          uid, homeUtilityInv, "tx_small", 5_000L, 6_000L, "PARTIAL", emptyList())
    }

    // 5. F-110 Monthly Pack before and after voiding (`ANULADA_O_RECTIFICADA`)
    val packBefore =
        reconciler.buildF110MonthlyPack(
            listOf(inv1, mismatchInv, homeUtilityInv), listOf(link1, link2), "2026-11-26")
    packBefore.eligibleInvoiceCount shouldBe 2
    packBefore.excludedBuyerMismatchCount shouldBe 1
    packBefore.totalEligibleCredit13Minor shouldBe 2_600L
    packBefore.totalFiscalBackedLedgerMinor shouldBe 10_000L
    packBefore.csvContent shouldContain "NIT_EMISOR"
    SiatXmlAndFlexibleReconciler.daysUntilMonthlyF110Deadline(
        LocalDate.parse("2026-11-10")) shouldBe 10

    val (voided, linksAfterVoid) = reconciler.markAnuladaOrRectificada(inv1, listOf(link1, link2))
    voided.fiscalState shouldBe "ANULADA_O_RECTIFICADA"
    voided.credit13Minor shouldBe 0L
    val packAfter =
        reconciler.buildF110MonthlyPack(
            listOf(voided, mismatchInv, homeUtilityInv), linksAfterVoid, "2026-11-26")
    packAfter.voidedOrRectifiedCount shouldBe 1
    packAfter.totalEligibleCredit13Minor shouldBe 1_300L
    packAfter.totalFiscalBackedLedgerMinor shouldBe 0L

    // Exercise DTO serialization & single-arg copy bridges
    json
        .decodeFromString<SiatLedgerLink>(json.encodeToString(link1.copy(active = false)))
        .active shouldBe false
    json
        .decodeFromString<F110MonthlyPackSummary>(
            json.encodeToString(packAfter.copy(daysUntil20thDeadline = 5)))
        .daysUntil20thDeadline shouldBe 5
  }
}
