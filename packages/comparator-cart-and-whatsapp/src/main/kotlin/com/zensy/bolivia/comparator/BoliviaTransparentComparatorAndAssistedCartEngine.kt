package com.zensy.bolivia.comparator

import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.AssistedWebToQrPort
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.PartnerCartQrOrder
import com.zensy.bolivia.ports.ProductSafetyCategory
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrRailResolutionAndPayPort
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.SecureRandom
import java.text.Normalizer
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.math.pow
import kotlinx.serialization.Serializable

@Serializable
data class PublicTelcoPlanOption(
    val planId: String,
    val operatorName: String, // Entel, Tigo, Viva, AXS, Cotas, Comteco
    val planName: String,
    val speedMbps: Int,
    val monthlyFeeMinor: Long,
    val installationFeeMinor: Long,
    val verifiedAtIso: String,
    val officialSourceUrl: String,
    val isSponsored: Boolean = false,
)

@Serializable
data class TelcoPlanComparisonRow(
    val planId: String,
    val operatorName: String,
    val planName: String,
    val speedMbps: Int,
    val monthlyFeeMinor: Long,
    val annualTotalYear1Minor: Long,
    val annualNetSavingsVsCurrentMinor: Long,
    val verifiedAtIso: String,
    val officialSourceUrl: String,
    val disclosureLabel: String, // "Orgánico" | "[Patrocinado]"
    val zeroPiiCpaToken: String? = null,
)

@Serializable
data class TelcoComparisonResult(
    val currentAnnualSpendMinor: Long,
    val organicRankedByLowestNetCost: List<TelcoPlanComparisonRow>,
    val sponsoredDisclosedOffers: List<TelcoPlanComparisonRow>,
)

@Serializable
data class RetailSkuInstallmentQuote(
    val merchantName: String, // Dismac, Tienda Amiga, Multicenter, elGenioX
    val skuCode: String,
    val productTitle: String,
    val city: BoliviaCityCode,
    val cashPriceMinor: Long,
    val deliveryFeeMinor: Long,
    val officialWarrantyMonths: Int,
    val downPaymentMinor: Long,
    val installmentsCount: Int,
    val monthlyInstallmentMinor: Long,
    val financingLabel: String,
    val isSponsored: Boolean = false,
)

@Serializable
data class EvaluatedSkuInstallmentOption(
    val merchantName: String,
    val skuCode: String,
    val cashDeliveredMinor: Long,
    val installmentDeliveredTotalMinor: Long,
    val installmentOverpriceMinor: Long,
    val implicitTeaBps: Int, // 0 = 0.00% TEA; 4250 = 42.50% TEA
    val officialWarrantyMonths: Int,
    val financingLabel: String,
    val disclosureLabel: String,
)

@Serializable
data class ElectricityBlockSimulation(
    val distributor: String, // CRE, DELAPAZ, ELFEC
    val consumptionKwh: Int,
    val tarifaDignidadApplied: Boolean,
    val energyBaseMinor: Long,
    val municipalLightingAndSanitationMinor: Long,
    val estimatedTotalBillMinor: Long,
    val nextTierWarningEs: String,
)

@Serializable
data class CityDeliveryQuote(
    val platformName: String, // PedidosYa, Yango, Yummy (ex-Yaigo abr-2026), PatioService
    val city: BoliviaCityCode,
    val basketMinor: Long,
    val deliveryFeeMinor: Long,
    val serviceFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val noteEs: String,
)

@Serializable
data class InformativeBankCardRadarEntry(
    val bankCode: String,
    val programName: String,
    val foreignUsdMonthlyCapMinor: Long,
    val foreignCommissionBps: Int,
    val publicHighlightEs: String,
    val verifiedTariffDateIso: String,
)

@Serializable
data class CatalogPersonalCareItem(
    val sku: String,
    val title: String,
    val unitPriceMinor: Long,
    val stockAvailable: Int,
    val safetyCategory: ProductSafetyCategory,
)

@Serializable
data class EditableCartLine(
    val sku: String,
    val sanitizedTitle: String,
    val quantity: Int,
    val unitPriceMinor: Long,
    val lineSubtotalMinor: Long,
)

@Serializable
data class EditableAssistedCart(
    val cartId: String,
    val userId: String,
    val merchantId: String,
    val city: BoliviaCityCode,
    val lines: List<EditableCartLine>,
    val merchandiseSubtotalMinor: Long,
    val deliveryFeeMinor: Long,
    val totalWithDeliveryMinor: Long,
    val buyerNit: String,
    val buyerRazonSocial: String,
    val merchantFulfillmentTermsEs: String,
)

@Serializable
data class VerifiedAssistedCartQrHandoff(
    val cart: EditableAssistedCart,
    val partnerOrder: PartnerCartQrOrder,
    val verifiedDecryptedCobro: ProviderDecryptedQrCobro,
    val readyForHardwareSignature: Boolean,
)

/**
 * QWB-4 (`EB-05` + `EB-06`, `REQ-B37..B53`, `RN-B08, B09, B14, B18, B19, B20`, `SB-04, SB-11,
 * SB-16`):
 * - Transparent Bolivian Comparator (Telco, Retail Exact-SKU + `TEA` Installment Unmasker,
 *   Electricity `kWh` Block Simulator, City-Aware Delivery including `Yummy` ex-`Yaigo`, and
 *   Informative ASFI Bank Card Radar) with strict algorithmic Organic vs. `[Patrocinado]`
 *   separation.
 * - Partner-first `Farmacorp` Assisted Editable Cart (`>= Bs 30`, `9` departmental capitals, strict
 *   `SB-16` RX/clinical blocker, `SB-04` untrusted HTML/text sanitization, and fail-closed
 *   penny-exact + `4-eyes` merchant verification via `read-qr`).
 */
class BoliviaTransparentComparatorAndAssistedCartEngine {

  companion object {
    const val FARMACORP_MIN_ONLINE_ORDER_MINOR = 3_000L // Bs 30.00 minimum online purchase
    private val NIT_DIGITS = Regex("^\\d{4,16}$")
    private val SAFE_RAZON_SOCIAL_REGEX = Regex("^[\\p{L}\\p{N} .,&'-]{2,80}$")
    private val ALLOWED_CART_CATEGORIES =
        setOf(ProductSafetyCategory.PERSONAL_CARE, ProductSafetyCategory.WELLNESS_OTC_SAFE)
    private val SECURE_RNG = SecureRandom()

    private fun randomZeroPiiCpaToken(): String {
      val bytes = ByteArray(8)
      SECURE_RNG.nextBytes(bytes)
      return "cpa_" + bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Computes exact implicit Annual Effective Rate (`TEA` in basis points, `HALF_EVEN`) of an
     * installment schedule against cash price (`REQ-B40`, hardened per `Claude P2 #8/#9` & `Codex
     * P1 #3`).
     */
    fun computeImplicitAnnualTeaBps(
        cashPriceMinor: Long,
        downPaymentMinor: Long,
        monthlyInstallmentMinor: Long,
        months: Int,
    ): Int {
      require(cashPriceMinor > 0L) { "CASH_PRICE_MUST_BE_POSITIVE" }
      require(downPaymentMinor in 0L until cashPriceMinor) { "INVALID_DOWN_PAYMENT" }
      if (months == 0) return 0
      require(months in 1..60) { "INSTALLMENT_MONTHS_OUT_OF_RANGE" }
      require(monthlyInstallmentMinor > 0L) { "MONTHLY_INSTALLMENT_MUST_BE_POSITIVE" }

      val principalMinor = Math.subtractExact(cashPriceMinor, downPaymentMinor)
      val totalInstallmentsMinor = Math.multiplyExact(monthlyInstallmentMinor, months.toLong())
      if (totalInstallmentsMinor <= principalMinor) {
        return 0
      }

      val target = principalMinor.toDouble()
      val pmt = monthlyInstallmentMinor.toDouble()
      var pvAtMaxRate = 0.0
      for (k in 1..months) {
        pvAtMaxRate += pmt / 2.0.pow(k.toDouble()) // max monthly rate 100% (TEA <= 409,500%)
      }
      require(pvAtMaxRate <= target) { "IMPLICIT_TEA_OUT_OF_RANGE" }

      var lo = 0.0
      var hi = 1.0
      repeat(64) {
        val mid = (lo + hi) * 0.5
        var pv = 0.0
        for (k in 1..months) {
          pv += pmt / (1.0 + mid).pow(k.toDouble())
        }
        if (pv > target) {
          lo = mid
        } else {
          hi = mid
        }
      }
      val monthlyRate = (lo + hi) * 0.5
      val teaDecimal = (1.0 + monthlyRate).pow(12.0) - 1.0
      return BigDecimal.valueOf(teaDecimal * 10_000.0)
          .setScale(0, RoundingMode.HALF_EVEN)
          .intValueExact()
    }

    fun defaultPublicTelcoCatalog(): List<PublicTelcoPlanOption> =
        listOf(
            PublicTelcoPlanOption(
                planId = "entel_fibra_100",
                operatorName = "Entel",
                planName = "Fibra Hogar 100 Mbps",
                speedMbps = 100,
                monthlyFeeMinor = 19_400L,
                installationFeeMinor = 0L,
                verifiedAtIso = "2026-11-20",
                officialSourceUrl = "https://www.entel.bo/internet-fibra",
            ),
            PublicTelcoPlanOption(
                planId = "axs_fibra_150",
                operatorName = "AXS Bolivia",
                planName = "Internet Fibra 150 Mbps",
                speedMbps = 150,
                monthlyFeeMinor = 21_000L,
                installationFeeMinor = 5_000L,
                verifiedAtIso = "2026-11-20",
                officialSourceUrl = "https://www.axsbolivia.com",
            ),
            PublicTelcoPlanOption(
                planId = "tigo_hogar_120",
                operatorName = "Tigo",
                planName = "Hogar Ilimitado 120 Mbps",
                speedMbps = 120,
                monthlyFeeMinor = 23_900L,
                installationFeeMinor = 0L,
                verifiedAtIso = "2026-11-20",
                officialSourceUrl = "https://www.tigo.com.bo/hogar",
                isSponsored = true,
            ),
            PublicTelcoPlanOption(
                planId = "comteco_fibra_90",
                operatorName = "Comteco",
                planName = "Fibra Óptica 90 Mbps",
                speedMbps = 90,
                monthlyFeeMinor = 18_500L,
                installationFeeMinor = 0L,
                verifiedAtIso = "2026-11-20",
                officialSourceUrl = "https://www.comteco.com.bo",
            ),
        )

    fun defaultInformativeCardRadar(): List<InformativeBankCardRadarEntry> =
        listOf(
            InformativeBankCardRadarEntry(
                bankCode = "BNB",
                programName = "BNB Cashback & Compras Online",
                foreignUsdMonthlyCapMinor = 30_000L, // USD 300.00 referencial tarifario ASFI
                foreignCommissionBps = 500,
                publicHighlightEs =
                    "Tarifario público compras streaming/exterior y programa Cashback.",
                verifiedTariffDateIso = "2026-11-15",
            ),
            InformativeBankCardRadarEntry(
                bankCode = "BCP",
                programName = "Tus Beneficios BCP",
                foreignUsdMonthlyCapMinor = 25_000L,
                foreignCommissionBps = 600,
                publicHighlightEs =
                    "Descuentos públicos en comercios afiliados según tarifario vigente.",
                verifiedTariffDateIso = "2026-11-15",
            ),
            InformativeBankCardRadarEntry(
                bankCode = "BGAN",
                programName = "Banco Ganadero VAMOS!",
                foreignUsdMonthlyCapMinor = 25_000L,
                foreignCommissionBps = 550,
                publicHighlightEs = "Acumulación informativa de puntos y comercios participantes.",
                verifiedTariffDateIso = "2026-11-15",
            ),
        )

    fun defaultFarmacorpPersonalCareCatalog(): List<CatalogPersonalCareItem> =
        listOf(
            CatalogPersonalCareItem(
                sku = "FC-SUN-50",
                title = "Protector Solar Facial FPS 50+ Toque Seco 50ml",
                unitPriceMinor = 8_650L,
                stockAvailable = 14,
                safetyCategory = ProductSafetyCategory.PERSONAL_CARE,
            ),
            CatalogPersonalCareItem(
                sku = "FC-DERM-02",
                title = "Gel Limpiador Dermo-Hidratante Uso Diario 200ml",
                unitPriceMinor = 5_400L,
                stockAvailable = 9,
                safetyCategory = ProductSafetyCategory.PERSONAL_CARE,
            ),
            CatalogPersonalCareItem(
                sku = "FC-VITC-10",
                title = "Suplemento Vitamina C + Zinc Bienestar 30 comp",
                unitPriceMinor = 3_200L,
                stockAvailable = 20,
                safetyCategory = ProductSafetyCategory.WELLNESS_OTC_SAFE,
            ),
            CatalogPersonalCareItem(
                sku = "FC-RX-999",
                title = "Antibiótico Controlado Bajo Receta Médica Retenida",
                unitPriceMinor = 6_800L,
                stockAvailable = 5,
                safetyCategory = ProductSafetyCategory.RX_PRESCRIPTION_BLOCKED,
            ),
        )
  }

  /**
   * Compares Telco/Fiber plans keeping Organic Ranking strictly separated from `[Patrocinado]`
   * offers (`REQ-B37`, `REQ-B44`, `RN-B18..19`).
   */
  fun compareTelcoPlans(
      currentMonthlySpendMinor: Long,
      minSpeedMbps: Int,
      plans: List<PublicTelcoPlanOption> = defaultPublicTelcoCatalog(),
  ): TelcoComparisonResult {
    require(currentMonthlySpendMinor >= 0L) { "INVALID_CURRENT_TELCO_SPEND" }
    require(minSpeedMbps >= 0) { "INVALID_MIN_SPEED" }
    val currentAnnual = Math.multiplyExact(currentMonthlySpendMinor, 12L)

    val filtered = plans.filter { it.speedMbps >= minSpeedMbps }
    val organic =
        filtered
            .filter { !it.isSponsored }
            .map { p ->
              val year1 =
                  Math.addExact(Math.multiplyExact(p.monthlyFeeMinor, 12L), p.installationFeeMinor)
              TelcoPlanComparisonRow(
                  planId = p.planId,
                  operatorName = p.operatorName,
                  planName = p.planName,
                  speedMbps = p.speedMbps,
                  monthlyFeeMinor = p.monthlyFeeMinor,
                  annualTotalYear1Minor = year1,
                  annualNetSavingsVsCurrentMinor = Math.subtractExact(currentAnnual, year1),
                  verifiedAtIso = p.verifiedAtIso,
                  officialSourceUrl = p.officialSourceUrl,
                  disclosureLabel = "Orgánico",
                  zeroPiiCpaToken = null,
              )
            }
            .sortedWith(
                compareBy<TelcoPlanComparisonRow> { it.annualTotalYear1Minor }.thenBy { it.planId })

    val sponsored =
        filtered
            .filter { it.isSponsored }
            .map { p ->
              val year1 =
                  Math.addExact(Math.multiplyExact(p.monthlyFeeMinor, 12L), p.installationFeeMinor)
              TelcoPlanComparisonRow(
                  planId = p.planId,
                  operatorName = p.operatorName,
                  planName = p.planName,
                  speedMbps = p.speedMbps,
                  monthlyFeeMinor = p.monthlyFeeMinor,
                  annualTotalYear1Minor = year1,
                  annualNetSavingsVsCurrentMinor = Math.subtractExact(currentAnnual, year1),
                  verifiedAtIso = p.verifiedAtIso,
                  officialSourceUrl = p.officialSourceUrl,
                  disclosureLabel = "[Patrocinado]",
                  zeroPiiCpaToken = randomZeroPiiCpaToken(),
              )
            }
            .sortedBy { it.annualTotalYear1Minor }

    return TelcoComparisonResult(
        currentAnnualSpendMinor = currentAnnual,
        organicRankedByLowestNetCost = organic,
        sponsoredDisclosedOffers = sponsored,
    )
  }

  /** Evaluates exact-SKU retail quotes & unmasks installment `TEA` (`REQ-B39..B40`). */
  fun evaluateSkuInstallments(
      quotes: List<RetailSkuInstallmentQuote>
  ): Pair<List<EvaluatedSkuInstallmentOption>, List<EvaluatedSkuInstallmentOption>> {
    require(quotes.isNotEmpty()) { "SKU_QUOTES_EMPTY" }
    val distinctSkus = quotes.map { it.skuCode.trim().uppercase() }.distinct()
    require(distinctSkus.size == 1) { "ALL_QUOTES_MUST_MATCH_EXACT_SKU" }

    fun mapQuote(q: RetailSkuInstallmentQuote): EvaluatedSkuInstallmentOption {
      val cashDelivered = Math.addExact(q.cashPriceMinor, q.deliveryFeeMinor)
      val installmentsSum =
          Math.addExact(
              q.downPaymentMinor,
              Math.multiplyExact(q.monthlyInstallmentMinor, q.installmentsCount.toLong()),
          )
      val installmentDelivered = Math.addExact(installmentsSum, q.deliveryFeeMinor)
      val overprice = Math.subtractExact(installmentDelivered, cashDelivered)
      val teaBps =
          computeImplicitAnnualTeaBps(
              cashPriceMinor = q.cashPriceMinor,
              downPaymentMinor = q.downPaymentMinor,
              monthlyInstallmentMinor = q.monthlyInstallmentMinor,
              months = q.installmentsCount,
          )
      return EvaluatedSkuInstallmentOption(
          merchantName = UntrustedTextSanitizer.sanitizeForDisplay(q.merchantName),
          skuCode = q.skuCode.trim().uppercase(),
          cashDeliveredMinor = cashDelivered,
          installmentDeliveredTotalMinor = installmentDelivered,
          installmentOverpriceMinor = overprice,
          implicitTeaBps = teaBps,
          officialWarrantyMonths = q.officialWarrantyMonths,
          financingLabel = UntrustedTextSanitizer.sanitizeForDisplay(q.financingLabel),
          disclosureLabel = if (q.isSponsored) "[Patrocinado]" else "Orgánico",
      )
    }

    val organic =
        quotes.filter { !it.isSponsored }.map(::mapQuote).sortedBy { it.cashDeliveredMinor }
    val sponsored =
        quotes.filter { it.isSponsored }.map(::mapQuote).sortedBy { it.cashDeliveredMinor }
    return organic to sponsored
  }

  /**
   * Simulates Bolivian progressive residential electricity `kWh` blocks (`CRE / DELAPAZ / ELFEC`,
   * `REQ-B43`).
   */
  fun simulateElectricityBlockTariff(
      distributor: String,
      consumptionKwh: Int,
  ): ElectricityBlockSimulation {
    require(consumptionKwh in 0..5_000) { "INVALID_KWH_CONSUMPTION" }
    val dist = distributor.trim().uppercase()
    require(dist in setOf("CRE", "DELAPAZ", "ELFEC")) { "UNSUPPORTED_ELECTRIC_DISTRIBUTOR" }

    // Progressive residential blocks (illustrative transparent block structure in centavos BOB)
    val fixedChargeMinor = 1_500L
    val tier1Kwh = consumptionKwh.coerceAtMost(120)
    val tier2Kwh = (consumptionKwh - 120).coerceIn(0, 180)
    val tier3Kwh = (consumptionKwh - 300).coerceAtLeast(0)

    val rawEnergyMinor = fixedChargeMinor + (tier1Kwh * 68L) + (tier2Kwh * 86L) + (tier3Kwh * 118L)
    val dignidad = consumptionKwh in 1..70
    val effectiveEnergyMinor =
        if (dignidad) {
          BigDecimal.valueOf(rawEnergyMinor)
              .multiply(BigDecimal("0.75"))
              .setScale(0, RoundingMode.HALF_EVEN)
              .toLong()
        } else {
          rawEnergyMinor
        }
    val municipalFeesMinor = 1_850L // Tasa aseo + alumbrado público separadas de base IVA
    val totalMinor = Math.addExact(effectiveEnergyMinor, municipalFeesMinor)

    val warningEs =
        when {
          consumptionKwh in 60..70 ->
              "Atención: estás a ${70 - consumptionKwh} kWh de superar el umbral de Tarifa Dignidad (70 kWh)."
          consumptionKwh in 105..120 ->
              "Atención: estás a ${120 - consumptionKwh} kWh de saltar al segundo escalón tarifario (>120 kWh)."
          consumptionKwh > 300 ->
              "Estás en el bloque alto (>300 kWh, Bs 1.18/kWh marginal). Reducir ${consumptionKwh - 300} kWh baja tu tarifa marginal."
          else -> "Consumo dentro de bloque estable sin salto inminente de escalón."
        }

    return ElectricityBlockSimulation(
        distributor = dist,
        consumptionKwh = consumptionKwh,
        tarifaDignidadApplied = dignidad,
        energyBaseMinor = effectiveEnergyMinor,
        municipalLightingAndSanitationMinor = municipalFeesMinor,
        estimatedTotalBillMinor = totalMinor,
        nextTierWarningEs = warningEs,
    )
  }

  /**
   * City-aware delivery comparison (`PedidosYa`, `Yango`, `Yummy` ex-`Yaigo` Apr-2026,
   * `PatioService`, `REQ-B42`).
   */
  fun compareCityDeliveryBasket(
      city: BoliviaCityCode,
      basketMinor: Long,
  ): List<CityDeliveryQuote> {
    require(basketMinor in 1_000L..500_000L) { "INVALID_DELIVERY_BASKET_MINOR" }
    val quotes =
        mutableListOf(
            CityDeliveryQuote(
                platformName = "PedidosYa",
                city = city,
                basketMinor = basketMinor,
                deliveryFeeMinor = 1_200L,
                serviceFeeMinor = 350L,
                totalDeliveredMinor = basketMinor + 1_550L,
                noteEs = "Cobertura activa verificada en $city.",
            ),
            CityDeliveryQuote(
                platformName = "Yummy (absorbió Yaigo abr-2026)",
                city = city,
                basketMinor = basketMinor,
                deliveryFeeMinor = 1_000L,
                serviceFeeMinor = 250L,
                totalDeliveredMinor = basketMinor + 1_250L,
                noteEs = "Operación unificada Yummy Bolivia.",
            ),
        )
    if (city in setOf(BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA)) {
      quotes.add(
          CityDeliveryQuote(
              platformName = "Yango Delivery",
              city = city,
              basketMinor = basketMinor,
              deliveryFeeMinor = 950L,
              serviceFeeMinor = 200L,
              totalDeliveredMinor = basketMinor + 1_150L,
              noteEs = "Tarifa logística urbana eje troncal.",
          ))
    }
    if (city == BoliviaCityCode.SCZ) {
      quotes.add(
          CityDeliveryQuote(
              platformName = "PatioService",
              city = city,
              basketMinor = basketMinor,
              deliveryFeeMinor = 1_100L,
              serviceFeeMinor = 0L,
              totalDeliveredMinor = basketMinor + 1_100L,
              noteEs = "Cobertura local Santa Cruz sin cargo por servicio.",
          ))
    }
    return quotes.sortedBy { it.totalDeliveredMinor }
  }

  /**
   * Builds a user-editable `Farmacorp` Personal-Care / Wellness cart (`REQ-B41, B46..B51`, `SB-04,
   * SB-16`). Strictly blocks `RX_PRESCRIPTION_BLOCKED` items and enforces `>= Bs 30.00` minimum
   * order.
   */
  fun buildEditableFarmacorpCart(
      userId: UserId,
      city: BoliviaCityCode,
      requestedQuantitiesBySku: Map<String, Int>,
      buyerNit: String,
      buyerRazonSocial: String,
      catalog: List<CatalogPersonalCareItem> = defaultFarmacorpPersonalCareCatalog(),
      minOrderSubtotalMinor: Long = FARMACORP_MIN_ONLINE_ORDER_MINOR,
  ): EditableAssistedCart {
    require(requestedQuantitiesBySku.isNotEmpty()) { "CART_EMPTY" }
    require(minOrderSubtotalMinor in 0L..500_000L) { "INVALID_MIN_ORDER_SUBTOTAL" }
    val cleanNit = buyerNit.trim()
    require(NIT_DIGITS.matches(cleanNit)) { "INVALID_BUYER_NIT" }
    require(!UntrustedTextSanitizer.hasConfusableOrControlAnomaly(buyerRazonSocial)) {
      "UNSAFE_BUYER_RAZON_SOCIAL_CHARS"
    }
    val cleanName =
        Normalizer.normalize(
                UntrustedTextSanitizer.sanitizeForDisplay(buyerRazonSocial), Normalizer.Form.NFKC)
            .trim()
    require(SAFE_RAZON_SOCIAL_REGEX.matches(cleanName)) { "INVALID_BUYER_RAZON_SOCIAL" }

    val normalizedSkuPairs =
        requestedQuantitiesBySku.entries.map { (k, v) -> k.trim().uppercase() to v }
    require(normalizedSkuPairs.map { it.first }.distinct().size == normalizedSkuPairs.size) {
      "DUPLICATE_NORMALIZED_SKU_KEYS"
    }

    val catalogBySku = catalog.associateBy { it.sku.uppercase() }
    val lines = mutableListOf<EditableCartLine>()
    var subtotal = 0L

    for ((normSku, qty) in normalizedSkuPairs) {
      require(qty in 1..20) { "INVALID_ITEM_QUANTITY" }
      val item = catalogBySku[normSku] ?: throw IllegalArgumentException("UNKNOWN_CATALOG_SKU")
      require(item.safetyCategory in ALLOWED_CART_CATEGORIES) {
        "RX_OR_CLINICAL_ITEM_BLOCKED_BY_SB16"
      }
      require(qty <= item.stockAvailable) { "INSUFFICIENT_STOCK_FOR_SKU" }
      val lineSub = Math.multiplyExact(item.unitPriceMinor, qty.toLong())
      subtotal = Math.addExact(subtotal, lineSub)
      lines.add(
          EditableCartLine(
              sku = item.sku,
              sanitizedTitle = UntrustedTextSanitizer.sanitizeForDisplay(item.title),
              quantity = qty,
              unitPriceMinor = item.unitPriceMinor,
              lineSubtotalMinor = lineSub,
          ))
    }

    require(subtotal >= minOrderSubtotalMinor) {
      if (minOrderSubtotalMinor == FARMACORP_MIN_ONLINE_ORDER_MINOR) {
        "BELOW_FARMACORP_MINIMUM_ORDER_BS_30"
      } else {
        "BELOW_MINIMUM_ORDER_SUBTOTAL:$minOrderSubtotalMinor"
      }
    }

    val deliveryFeeMinor =
        if (city in setOf(BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA)) 1_000L
        else 1_500L
    val totalMinor = Math.addExact(subtotal, deliveryFeeMinor)

    return EditableAssistedCart(
        cartId = "cart_" + UUID.randomUUID().toString().replace("-", "").take(12),
        userId = userId.value,
        merchantId = "farmacorp",
        city = city,
        lines = lines,
        merchandiseSubtotalMinor = subtotal,
        deliveryFeeMinor = deliveryFeeMinor,
        totalWithDeliveryMinor = totalMinor,
        buyerNit = cleanNit,
        buyerRazonSocial = cleanName,
        merchantFulfillmentTermsEs =
            "Despacho, stock, entrega (9 capitales) y devoluciones (24–48 h hábiles) gestionados directamente por FARMACORP S.A.",
    )
  }

  /**
   * Requests partner QR and executes fail-closed `read-qr` + `4-eyes` merchant + penny-exact + TTL
   * verification (`REQ-B49, B52`, `RN-B08, B09`).
   */
  fun requestAndVerifyPartnerCartQr(
      cart: EditableAssistedCart,
      partnerPort: AssistedWebToQrPort,
      qrRail: QrRailResolutionAndPayPort,
      verifiedMerchant: VerifiedMerchantEntry?,
      nowMs: Long,
  ): VerifiedAssistedCartQrHandoff {
    require(verifiedMerchant != null && !verifiedMerchant.frozen) {
      "MERCHANT_FROZEN_OR_UNVERIFIED"
    }
    require(verifiedMerchant.merchantId == cart.merchantId) { "MERCHANT_ID_MISMATCH" }

    val order =
        partnerPort.requestPartnerOrderQr(
            merchantId = cart.merchantId,
            city = cart.city,
            expectedTotalMinor = cart.totalWithDeliveryMinor,
            buyerNit = cart.buyerNit,
            buyerName = cart.buyerRazonSocial,
        )
    require(order.merchantId == cart.merchantId) { "PARTNER_ORDER_MERCHANT_MISMATCH" }
    require(order.codMoneda == CurrencyCode.BOB) { "UNSUPPORTED_CART_CURRENCY" }
    require(order.importeMinor == cart.totalWithDeliveryMinor) {
      "PARTNER_ORDER_AMOUNT_MISMATCH_BLOCKED"
    }
    val orderExpMs = OffsetDateTime.parse(order.expiresAtIso).toInstant().toEpochMilli()
    check(orderExpMs > nowMs) { "PARTNER_ORDER_EXPIRED_REGENERATE_REQUIRED" }

    val cobro =
        qrRail.readQr(order.rawQr, "ZENSY_ASSISTED_CART")
            ?: throw IllegalStateException("PARTNER_QR_UNREADABLE_FAIL_CLOSED")

    // Claude P1 #1 + P2 #12 + RN-B08: Single-use + bound orderRef + 4-eyes account/NIT/legalName!
    check(cobro.usoUnico) { "PARTNER_QR_MUST_BE_SINGLE_USE" }
    check(cobro.idQR == "QRC-${order.orderRef}" || cobro.glosa.contains(order.orderRef)) {
      "PARTNER_QR_NOT_BOUND_TO_ORDER_REF"
    }
    fun foldName(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFKC).uppercase().replace(Regex("[^A-Z0-9]"), "")
    check(
        cobro.codEIF.equals(verifiedMerchant.codEIF, ignoreCase = true) &&
            cobro.cuentaDestino == verifiedMerchant.cuentaDestino &&
            cobro.ciDestinatario == verifiedMerchant.nit &&
            foldName(cobro.titularDestino) == foldName(verifiedMerchant.legalName)) {
          "PARTNER_QR_BENEFICIARY_MISMATCH_BLOCKED"
        }

    // RN-B09: Penny-exact total check (0 centavo tolerance)!
    check(
        cobro.importeMinor == cart.totalWithDeliveryMinor && cobro.codMoneda == CurrencyCode.BOB) {
          "PARTNER_QR_AMOUNT_MISMATCH_BLOCKED"
        }

    // REQ-B52: Must not be expired before hardware signature handoff!
    val expMs = OffsetDateTime.parse(cobro.fechaVencimientoIso).toInstant().toEpochMilli()
    check(expMs > nowMs) { "PARTNER_QR_EXPIRED_REGENERATE_REQUIRED" }

    return VerifiedAssistedCartQrHandoff(
        cart = cart,
        partnerOrder = order,
        verifiedDecryptedCobro = cobro,
        readyForHardwareSignature = true,
    )
  }
}
