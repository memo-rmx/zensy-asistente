package com.zensy.bolivia.engine

import com.zensy.bolivia.ports.SiatInvoiceRecord
import com.zensy.bolivia.ports.UserId
import java.io.StringReader
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.Serializable
import org.xml.sax.InputSource

@Serializable
data class SiatLedgerLink(
    val id: String,
    val userId: String,
    val invoiceId: String,
    val plannerTxId: String,
    val allocatedMinor: Long,
    val linkKind: String, // "FULL_1_1" | "PARTIAL" | "MULTI_ITEM"
    val active: Boolean = true,
)

@Serializable
data class F110MonthlyPackSummary(
    val referenceDateIso: String,
    val daysUntil20thDeadline: Int,
    val eligibleInvoiceCount: Int,
    val excludedBuyerMismatchCount: Int,
    val voidedOrRectifiedCount: Int,
    val totalEligibleCredit13Minor: Long,
    val totalFiscalBackedLedgerMinor: Long,
    val csvContent: String,
)

/**
 * QWB-2 (`EB-02`, `REQ-B13..19`, `JB-02`):
 * - XXE-hardened Bolivian SIAT XML parser with strict root/cabecera/explicit-base validation.
 * - Closed-fail buyer CI/NIT eligibility check + server-side `RND 102100000021` home utility NIT
 *   allowlist (`CRE`, `DELAPAZ`, `SAGUAPAC`, `ENTEL`, `TIGO`, `COMTECO`, `YPFB`).
 * - `CAPTURADA` / `VALIDADA` / `ANULADA_O_RECTIFICADA` lifecycle (`0` credit when voided).
 * - Multi-cardinality (`FULL_1_1`, `PARTIAL`, `MULTI_ITEM`) reconciliation with strict per-invoice
 *   and per-transaction ceiling checks (`0` double counting!).
 */
class SiatXmlAndFlexibleReconciler {

  companion object {
    private const val MAX_XML_CHARS = 64 * 1024
    private val DIGITS_ONLY = Regex("^\\d{4,16}$")
    private val HEX_OR_ALNUM_CUF = Regex("^[A-Za-z0-9]{16,128}$")

    private val ALLOWED_SIAT_ROOT_TAGS =
        setOf(
            "facturaElectronicaCompraVenta",
            "facturaComputarizadaCompraVenta",
            "facturaElectronicaServicioBasico",
            "facturaComputarizadaServicioBasico",
            "facturaElectronicaEntidadFinanciera",
        )

    /**
     * Official Bolivian home-utility issuer NITs eligible for `RND 102100000021` (`Claude P1-3`).
     */
    val HOME_UTILITY_EMISOR_NITS =
        setOf(
            "1028113024", // CRE R.L.
            "1020269020", // DELAPAZ
            "1028457029", // SAGUAPAC R.L.
            "1020703023", // ENTEL S.A.
            "1020597029", // TELECEL / TIGO
            "1020757027", // COMTECO R.L.
            "1020235024", // YPFB Redes de Gas
        )

    fun daysUntilMonthlyF110Deadline(referenceDate: LocalDate): Int {
      val thisMonth20 = referenceDate.withDayOfMonth(20)
      val target =
          if (!referenceDate.isAfter(thisMonth20)) thisMonth20
          else referenceDate.plusMonths(1).withDayOfMonth(20)
      return ChronoUnit.DAYS.between(referenceDate, target).toInt()
    }
  }

  /**
   * Parses an official SIN SIAT XML document safely (`DOCTYPE` and external entities strictly
   * forbidden, root & `<cabecera>` verified, explicit `montoTotalSujetoIva` required per `Codex
   * BO-04`).
   */
  fun parseSiatXml(
      userId: UserId,
      xmlPayload: String,
      userDeclaredCiNit: String,
      referenceDateIso: String,
      isHomeUtilityRnd102100000021: Boolean = false,
  ): SiatInvoiceRecord {
    require(xmlPayload.isNotBlank() && xmlPayload.length <= MAX_XML_CHARS) {
      "SIAT_XML_EMPTY_OR_TOO_LARGE"
    }
    val dbf =
        DocumentBuilderFactory.newInstance().apply {
          setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
          setFeature("http://xml.org/sax/features/external-general-entities", false)
          setFeature("http://xml.org/sax/features/external-parameter-entities", false)
          setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
          setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
          setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
          isXIncludeAware = false
          isExpandEntityReferences = false
        }

    val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(xmlPayload.trim())))
    doc.documentElement.normalize()

    val rootName = doc.documentElement.nodeName.substringAfterLast(':')
    require(rootName in ALLOWED_SIAT_ROOT_TAGS) { "UNSUPPORTED_SIAT_XML_ROOT" }
    require(doc.getElementsByTagName("cabecera").length == 1) { "SIAT_XML_MISSING_UNIQUE_CABECERA" }

    fun tagText(tag: String): String {
      val nodes = doc.getElementsByTagName(tag)
      return if (nodes.length > 0) nodes.item(0).textContent?.trim().orEmpty() else ""
    }

    val nitEmisor = tagText("nitEmisor")
    val cuf = tagText("cuf").uppercase()
    val numeroFactura = tagText("numeroFactura")
    val fechaRaw = tagText("fechaEmision")
    val montoTotalStr = tagText("montoTotal")
    val baseStr = tagText("montoTotalSujetoIva")
    val nitComprador = tagText("numeroDocumento").ifBlank { tagText("nitComprador") }
    val codigoEstado = tagText("codigoEstado") // "690" = VALIDADA, "691" = ANULADA

    require(DIGITS_ONLY.matches(nitEmisor)) { "INVALID_SIAT_NIT_EMISOR" }
    require(HEX_OR_ALNUM_CUF.matches(cuf)) { "INVALID_SIAT_CUF" }
    require(numeroFactura.isNotBlank() && numeroFactura.all { it.isDigit() }) {
      "INVALID_SIAT_NUMERO_FACTURA"
    }
    require(fechaRaw.length >= 10) { "INVALID_SIAT_FECHA_EMISION" }
    require(baseStr.isNotBlank()) { "MISSING_EXPLICIT_MONTO_SUJETO_IVA" }

    val issuedDateIso = LocalDate.parse(fechaRaw.substring(0, 10)).toString()
    val totalMinor = SiatF110OrganizerEngine.parseBoundedDecimalToMinor(montoTotalStr)
    val baseMinor = SiatF110OrganizerEngine.parseBoundedDecimalToMinor(baseStr)
    require(baseMinor <= totalMinor) { "SIAT_BASE_EXCEEDS_TOTAL" }

    val refDate = LocalDate.parse(referenceDateIso)
    val within120 = ChronoUnit.DAYS.between(LocalDate.parse(issuedDateIso), refDate) in 0..120
    val isVoided = codigoEstado == "691" || tagText("estado").equals("ANULADA", ignoreCase = true)

    // Claude P1-3: Server-enforced home utility NIT check + closed-fail buyer CI comparison!
    val effectiveHomeUtility = isHomeUtilityRnd102100000021 && nitEmisor in HOME_UTILITY_EMISOR_NITS
    val normalizedUserCi = userDeclaredCiNit.trim()
    val buyerMatchesUser =
        effectiveHomeUtility ||
            (normalizedUserCi.isNotEmpty() &&
                nitComprador.isNotEmpty() &&
                nitComprador == normalizedUserCi)

    val rawCredit13 = SiatF110OrganizerEngine.computeRcIva13Minor(baseMinor)
    val effectiveCredit13 = if (!isVoided && buyerMatchesUser) rawCredit13 else 0L
    val docKind =
        if (effectiveHomeUtility) "UTILITY_HOME_RND"
        else if (codigoEstado == "690") "SIAT_XML_VERIFIED" else "SIAT_XML_CAPTURED"
    val fiscalState =
        when {
          isVoided -> "ANULADA_O_RECTIFICADA"
          codigoEstado == "690" -> "VALIDADA"
          else -> "CAPTURADA"
        }

    return SiatInvoiceRecord(
        id = "siat_" + UUID.randomUUID().toString().replace("-", "").take(12),
        userId = userId.value,
        nitEmisor = nitEmisor,
        cuf = cuf,
        numeroFactura = numeroFactura,
        docKind = docKind,
        issuedDateIso = issuedDateIso,
        totalMinor = totalMinor,
        rcIvaBaseMinor = baseMinor,
        credit13Minor = effectiveCredit13,
        fiscalState = fiscalState,
        within120Days = within120,
        nitComprador = UntrustedTextSanitizer.sanitizeForDisplay(nitComprador),
        buyerEligibleF110 = buyerMatchesUser && !isVoided,
    )
  }

  /**
   * Marks an invoice as `ANULADA_O_RECTIFICADA` (`0` F-110 credit and deactivates ledger links).
   */
  fun markAnuladaOrRectificada(
      invoice: SiatInvoiceRecord,
      existingLinks: List<SiatLedgerLink>,
  ): Pair<SiatInvoiceRecord, List<SiatLedgerLink>> {
    val voided =
        invoice.copy(
            fiscalState = "ANULADA_O_RECTIFICADA",
            credit13Minor = 0L,
            buyerEligibleF110 = false,
            linkedPlannerTxIds = emptyList(),
        )
    val updatedLinks =
        existingLinks.map { link ->
          if (link.invoiceId == invoice.id) link.copy(active = false) else link
        }
    return voided to updatedLinks
  }

  /**
   * Creates a validated flexible reconciliation link (`FULL_1_1`, `PARTIAL`, `MULTI_ITEM`),
   * enforcing that neither the invoice nor the settled transaction is over-allocated (`RN-B06`)!
   */
  fun createValidatedLink(
      userId: UserId,
      invoice: SiatInvoiceRecord,
      plannerTxId: String,
      settledTxAmountMinor: Long,
      allocatedMinor: Long,
      linkKind: String,
      existingActiveLinks: List<SiatLedgerLink>,
  ): SiatLedgerLink {
    require(invoice.userId == userId.value) { "CROSS_TENANT_SIAT_LINK_DENIED" }
    require(invoice.fiscalState != "ANULADA_O_RECTIFICADA") { "CANNOT_LINK_VOIDED_INVOICE" }
    require(invoice.totalMinor > 0L) { "CANNOT_LINK_UNPRICED_INVOICE" }
    require(allocatedMinor > 0L) { "ALLOCATED_MINOR_MUST_BE_POSITIVE" }
    require(linkKind in setOf("FULL_1_1", "PARTIAL", "MULTI_ITEM")) { "INVALID_LINK_KIND" }

    val alreadyOnInvoice =
        existingActiveLinks
            .filter { it.active && it.invoiceId == invoice.id }
            .fold(0L) { acc, l -> Math.addExact(acc, l.allocatedMinor) }
    if (linkKind == "FULL_1_1") {
      require(alreadyOnInvoice == 0L && allocatedMinor == invoice.totalMinor) {
        "FULL_1_1_REQUIRES_EXACT_UNLINKED_INVOICE_TOTAL"
      }
    }
    require(Math.addExact(alreadyOnInvoice, allocatedMinor) <= invoice.totalMinor) {
      "INVOICE_ALLOCATION_EXCEEDS_INVOICE_TOTAL"
    }

    val alreadyOnTx =
        existingActiveLinks
            .filter { it.active && it.plannerTxId == plannerTxId }
            .fold(0L) { acc, l -> Math.addExact(acc, l.allocatedMinor) }
    require(Math.addExact(alreadyOnTx, allocatedMinor) <= settledTxAmountMinor) {
      "TX_ALLOCATION_EXCEEDS_SETTLED_DEBIT_AMOUNT"
    }

    return SiatLedgerLink(
        id = "slnk_" + UUID.randomUUID().toString().replace("-", "").take(12),
        userId = userId.value,
        invoiceId = invoice.id,
        plannerTxId = plannerTxId,
        allocatedMinor = allocatedMinor,
        linkKind = linkKind,
        active = true,
    )
  }

  fun buildF110MonthlyPack(
      invoices: List<SiatInvoiceRecord>,
      activeLinks: List<SiatLedgerLink>,
      referenceDateIso: String,
  ): F110MonthlyPackSummary {
    val refDate = LocalDate.parse(referenceDateIso)
    val daysLeft = daysUntilMonthlyF110Deadline(refDate)
    val voidedCount = invoices.count { it.fiscalState == "ANULADA_O_RECTIFICADA" }
    val mismatchCount =
        invoices.count { it.fiscalState != "ANULADA_O_RECTIFICADA" && !it.buyerEligibleF110 }

    val eligible =
        invoices.filter { inv ->
          val within120Now =
              runCatching {
                    ChronoUnit.DAYS.between(LocalDate.parse(inv.issuedDateIso), refDate) in 0..120
                  }
                  .getOrDefault(false)
          within120Now &&
              inv.within120Days &&
              inv.buyerEligibleF110 &&
              (inv.fiscalState == "VALIDADA" || inv.fiscalState == "CAPTURADA") &&
              inv.totalMinor > 0L
        }
    val nonVoidedIds =
        invoices.filter { it.fiscalState != "ANULADA_O_RECTIFICADA" }.map { it.id }.toSet()
    val totalCredit13 = eligible.fold(0L) { acc, i -> Math.addExact(acc, i.credit13Minor) }
    val totalBacked =
        activeLinks
            .filter { it.active && it.invoiceId in nonVoidedIds }
            .fold(0L) { acc, l -> Math.addExact(acc, l.allocatedMinor) }

    val header =
        "NIT_EMISOR,NRO_FACTURA,CUF,FECHA,MODALIDAD,TOTAL_BS,BASE_13_BS,CREDITO_13_BS,ESTADO"
    val rows =
        eligible.map { i ->
          "${i.nitEmisor},${i.numeroFactura},${i.cuf},${i.issuedDateIso},${i.docKind}," +
              "${formatDecimal(i.totalMinor)},${formatDecimal(i.rcIvaBaseMinor)},${formatDecimal(i.credit13Minor)},${i.fiscalState}"
        }

    return F110MonthlyPackSummary(
        referenceDateIso = referenceDateIso,
        daysUntil20thDeadline = daysLeft,
        eligibleInvoiceCount = eligible.size,
        excludedBuyerMismatchCount = mismatchCount,
        voidedOrRectifiedCount = voidedCount,
        totalEligibleCredit13Minor = totalCredit13,
        totalFiscalBackedLedgerMinor = totalBacked,
        csvContent = (listOf(header) + rows).joinToString("\n"),
    )
  }

  private fun formatDecimal(minor: Long): String =
      "${minor / 100}.${"%02d".format(kotlin.math.abs(minor % 100))}"
}
