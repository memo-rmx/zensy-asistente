package com.zensy.bolivia.service

import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.BoliviaCityCode
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.serialization.Serializable

// ============================================================================
// Zensy IA Bolivia v30 — Local Market High-Impact Verticals Engine
//   A3: Foto-Diagnóstico del Hogar -> Repuestos (Multicenter/Ferrotodo/elgenioX)
//       + Envío Express egXTurbo + Técnico Verificado egXservicios
//   C1: Delivery con Números Propios (WhatsApp Directo 0% comisión + Moto Propia
//       vs. Mostrador + Moto Yango Delivery vs. App Tradicional +22% recargo)
//       + Escudo Anti-Quishing QR Simple BCB + Factura SIAT 13%
//   C2: Almuerzo / Pensión de Oficina (Individual o Sala Compartida @9corps.com)
//       -> Tabla Consolidada para Cocina + Envío Gratis >=5 + Vaquita ASFI 0%
//       custodia + 1 Solo Pedido y 1 Solo Pago QR Simple Verificado
// 100% Deterministic Integer (Long centavos) Math — Zero LLM Arithmetic
// ============================================================================

@Serializable
data class HomeRepairPartOfferDto(
    val partId: String,
    val merchantId: String, // multicenter | ferrotodo | elgeniox
    val merchantDisplayName: String,
    val titleEs: String,
    val specBadgeEs: String,
    val unitPriceMinor: Long,
    val defaultQty: Int = 1,
    val essential: Boolean = true,
    val officialSearchUrl: String,
)

@Serializable
data class EgxTechnicianQuoteDto(
    val serviceId: String,
    val specialtyTitleEs: String,
    val scopeIncludedEs: String,
    val flatLaborFeeMinor: Long,
    val arrivalEtaEs: String,
    val warrantyBadgeEs: String,
    val informalMarketReferenceMinor: Long,
    val estimatedSavingVsInformalMinor: Long,
    val verifiedQrTitular: String,
    val verifiedSimpleQrPayload: String,
)

@Serializable
data class HomeRepairDiagnosisPlanDto(
    val category: String, // PLOMERIA | ELECTRICIDAD | AIRE_ACONDICIONADO | CERRAJERIA_HOGAR
    val city: BoliviaCityCode,
    val headlineEs: String,
    val visualDiagnosisEs: String,
    val severityBadgeEs: String,
    val safetyTipEs: String,
    val parts: List<HomeRepairPartOfferDto>,
    val egxTurboDeliveryFeeMinor: Long,
    val standardStoreDeliveryFeeMinor: Long,
    val technician: EgxTechnicianQuoteDto,
    val partsSubtotalMinor: Long,
    val partsSiat13CreditMinor: Long,
    val completeSolutionTotalMinor: Long,
    val hasUploadedPhoto: Boolean = false,
    val engineUsed: String = "deterministic-home-repair",
)

@Serializable
data class DirectMerchantMenuItemDto(
    val itemId: String,
    val titleEs: String,
    val descriptionEs: String,
    val quantity: Int,
    val directUnitPriceMinor: Long,
    val appInflatedUnitPriceMinor: Long,
)

@Serializable
data class DirectDeliveryChannelQuoteDto(
    val channelId: String, // WHATSAPP_MOTO_PROPIA | DIRECTO_YANGO_MOTO | APP_TRADICIONAL
    val labelEs: String,
    val subtitleEs: String,
    val foodSubtotalMinor: Long,
    val deliveryFeeMinor: Long,
    val serviceFeeMinor: Long,
    val totalMinor: Long,
    val savingVsAppMinor: Long,
    val winner: Boolean = false,
)

@Serializable
data class DirectMerchantOrderPlanDto(
    val merchantId: String,
    val city: BoliviaCityCode,
    val merchantDisplayName: String,
    val categoryBadgeEs: String,
    val verifiedWhatsappDisplay: String,
    val expectedLegalTitular: String,
    val merchantNit: String,
    val items: List<DirectMerchantMenuItemDto>,
    val channels: List<DirectDeliveryChannelQuoteDto>,
    val recommendedChannelId: String,
    val netSavingVsAppMinor: Long,
    val siat13CreditMinor: Long,
    val defaultBuyerNit: String = "4589120015",
    val defaultBuyerName: String = "FAMILIA URQUIZO",
    val officialSimpleQrPayload: String,
    val impostorSimpleQrPayload: String,
    val headlineEs: String,
    val transparencyNoteEs: String,
)

@Serializable
data class OfficeDinerSelectionDto(
    val dinerId: String,
    val dinerNameEs: String,
    val dinerInitials: String,
    val soupEs: String,
    val mainEs: String,
    val drinkEs: String,
    val notesEs: String = "",
    val priceMinor: Long,
)

@Serializable
data class ConsolidatedKitchenLineDto(
    val categoryEs: String, // Sopas | Segundos | Bebidas
    val itemTitleEs: String,
    val totalQuantity: Int,
)

@Serializable
data class OfficePensionGroupOrderDto(
    val orderId: String,
    val city: BoliviaCityCode,
    val pensionDisplayName: String,
    val verifiedWhatsappDisplay: String,
    val expectedLegalTitular: String,
    val merchantNit: String,
    val soupOptionsEs: List<String>,
    val mainOptionsEs: List<String>,
    val diners: List<OfficeDinerSelectionDto>,
    val kitchenSummary: List<ConsolidatedKitchenLineDto>,
    val foodSubtotalMinor: Long,
    val deliveryFeeMinor: Long,
    val freeDeliveryUnlocked: Boolean,
    val deliverySavingMinor: Long,
    val totalOrderMinor: Long,
    val siat13CreditMinor: Long,
    val baseShareMinor: Long,
    val organizerShareMinor: Long,
    val officialSimpleQrPayload: String,
    val zeroCustodyNoticeEs: String,
    val headlineEs: String,
)

// ============================================================================
// C3: Radar de Bebidas, Licorerías y Súper por Zona (PedidosYa Market vs. Yango
//     vs. Sucursal Supermercado Cercana vs. Licorería Zonal Directa 0% Comisión)
// ============================================================================

@Serializable
data class BeverageDeliveryItemDto(
    val itemId: String,
    val titleEs: String,
    val presentationLabelEs: String,
    val volumeMlPerUnit: Int,
    val weightGramsPerUnit: Int,
    val quantity: Int,
    val isAlcoholic: Boolean,
    val isIceOrComplement: Boolean = false,
    val superShelfUnitMinor: Long,
    val zonalDirectUnitMinor: Long,
    val pedidosYaMarketUnitMinor: Long,
    val appAggregatorLicoreriaUnitMinor: Long,
)

@Serializable
data class BeverageZoneProfileDto(
    val zoneId: String,
    val zoneNameEs: String,
    val areaBadgeEs: String,
    val nearestSuperMerchantId: String,
    val nearestSuperBranchEs: String,
    val superDistanceKmLabelEs: String,
    val yangoMotoFromSuperFeeMinor: Long,
    val yangoAutoFromSuperFeeMinor: Long,
    val zonalDirectStoreNameEs: String,
    val zonalDirectWhatsappDisplay: String,
    val zonalDirectLegalTitular: String,
    val zonalDirectNit: String,
    val zonalDirectDistanceKmLabelEs: String,
    val zonalMotoPropiaFeeMinor: Long,
    val zonalFreeDeliveryThresholdMinor: Long,
    val pyaMarketDarkStoreLabelEs: String,
    val pyaMarketDistanceKmLabelEs: String,
    val pyaMarketInPolygon: Boolean,
    val pyaMarketDeliveryFeeMinor: Long,
    val pyaMarketServiceFeeMinor: Long,
    val pyaMarketLocationPenaltyEs: String,
    val appLicoreriaExamplesEs: String,
    val appLicoreriaDistanceKmLabelEs: String,
    val appLicoreriaDeliveryFeeMinor: Long,
    val appLicoreriaServiceFeeMinor: Long,
)

@Serializable
data class BeverageChannelQuoteDto(
    val channelId: String, // SUPER_CERCANO_YANGO | LICORERIA_ZONA_DIRECTA | PEDIDOSYA_MARKET_DRINKS | APP_LICORERIA_AGREGADOR
    val labelEs: String,
    val branchOrSourceEs: String,
    val distanceAndEtaEs: String,
    val temperatureNoteEs: String,
    val availableNow: Boolean,
    val unavailableReasonEs: String = "",
    val productsSubtotalMinor: Long,
    val coldIceAdjustmentMinor: Long,
    val deliveryFeeMinor: Long,
    val serviceAndNightFeeMinor: Long,
    val bankPerkDiscountMinor: Long = 0L,
    val totalMinor: Long,
    val savingVsWorstAppMinor: Long,
    val siat13CreditMinor: Long,
    val courierModeBadgeEs: String,
    val winner: Boolean,
)

@Serializable
data class BeverageDeliveryPlanDto(
    val planId: String,
    val city: BoliviaCityCode,
    val presetKind: String, // PREVIA_SINGANI_FERNET | CERVEZAS_PARTIDO | VINOS_CENA | SIN_ALCOHOL_EVENTO
    val selectedZoneId: String,
    val zones: List<BeverageZoneProfileDto>,
    val isLateNightAfter2230: Boolean,
    val serveColdNow: Boolean,
    val containsAlcohol: Boolean,
    val totalWeightKgFormatted: String,
    val items: List<BeverageDeliveryItemDto>,
    val channels: List<BeverageChannelQuoteDto>,
    val recommendedChannelId: String,
    val netSavingVsWorstAppMinor: Long,
    val recommendedMerchantId: String,
    val recommendedLegalTitular: String,
    val recommendedNit: String,
    val officialSimpleQrPayload: String,
    val impostorSimpleQrPayload: String,
    val law259ComplianceNoticeEs: String,
    val locationInsightEs: String,
    val headlineEs: String,
)

class BoliviaLocalMarketVerticalsEngine(
    private val aiBrain: OpenAiAndClaudeShoppingBrainAdapter,
) {
  companion object {
    private const val EGX_TURBO_DELIVERY_MINOR = 1_200L // Bs 12,00 ruta compartida egXTurbo
    private const val STANDARD_STORE_DELIVERY_MINOR = 2_500L // Bs 25,00 envío individual tienda
    private const val FREE_DIRECT_DELIVERY_THRESHOLD_MINOR = 18_000L // Bs 180,00 moto propia gratis
    private const val PENSION_FREE_DELIVERY_MIN_DINERS = 5
    private const val PENSION_DELIVERY_FEE_MINOR = 1_200L // Bs 12,00 moto propia pensión

    private fun buildSearchUrl(merchantId: String, titleEs: String): String {
      val cleanQuery =
          titleEs
              .split(" ")
              .filter { it.length >= 3 && !it.matches(Regex("\\d+x\\d+|\\d+")) }
              .take(4)
              .joinToString(" ")
              .ifBlank { titleEs.take(36) }
      val enc = URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8)
      val slug =
          UnitPriceNormalizer.foldAsciiLower(cleanQuery)
              .replace(Regex("[^a-z0-9]+"), "-")
              .trim('-')
              .ifBlank { "productos" }
      return when (merchantId) {
        "multicenter" -> "https://www.multicenter.com/$slug?_q=$enc&map=ft"
        "ferrotodo" -> "https://www.ferrotodo.com/tienda/?s=$enc"
        "elgeniox" -> "https://www.elgeniox.com/search?q=$enc"
        else -> "https://www.elgeniox.com/search?q=$enc"
      }
    }

    private fun siat13(amountMinor: Long): Long = (amountMinor * 13L + 50L) / 100L

    private fun computeInitials(name: String): String {
      val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
      return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase()
        parts.size == 1 -> parts[0].uppercase()
        else -> "OF"
      }
    }

    private data class VerifiedLocalMerchantSeed(
        val merchantId: String,
        val displayName: String,
        val categoryBadgeEs: String,
        val whatsappDisplay: String,
        val legalTitular: String,
        val nit: String,
        val motoPropiaFeeMinor: Long,
        val yangoMotoFeeMinor: Long,
        val defaultItems: List<DirectMerchantMenuItemDto>,
    )

    private data class VerifiedPensionSeed(
        val pensionName: String,
        val whatsappDisplay: String,
        val legalTitular: String,
        val nit: String,
        val soups: List<String>,
        val mains: List<String>,
        val drink: String,
    )
  }

  fun mentionsHomeRepairCue(low: String): Boolean =
      listOf(
          "fuga", "gotera", "goteando", "gotea", "sifon", "lavaplatos", "caneria", "tuberia",
          "plomero", "plomeria", "grifo", "llave de paso", "inodoro",
          "termico", "disyuntor", "tablero electrico", "cortocircuito", "electricista", "enchufe quemado",
          "aire acondicionado", "error e4", "no enfria", "split", "climatizacion",
          "egxservicios", "egxturbo", "elgeniox", "cerrajero", "chapa trabada", "soporte de tv",
      ).any { low.contains(it) }

  // ============================================================================
  // A3: Foto-Diagnóstico del Hogar -> Repuesto (Multicenter/Ferrotodo/elgenioX)
  //     + Envío egXTurbo + Técnico Verificado egXservicios
  // ============================================================================
  fun diagnoseHomeRepair(
      city: BoliviaCityCode,
      rawText: String,
      imageDataUrl: String = "",
  ): HomeRepairDiagnosisPlanDto {
    val cleanText = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(500)
    val hasPhoto = imageDataUrl.startsWith("data:image/", ignoreCase = true)
    val vision = aiBrain.analyzeHomeRepairVisionOrText(cleanText, imageDataUrl)
    val category =
        vision.category.takeIf {
          it in setOf("PLOMERIA", "ELECTRICIDAD", "AIRE_ACONDICIONADO", "CERRAJERIA_HOGAR")
        } ?: inferRepairCategory(UnitPriceNormalizer.foldAsciiLower(cleanText))

    val cityLabel = cityDisplayEs(city)
    val (parts, technician, headlineBase) =
        when (category) {
          "ELECTRICIDAD" -> {
            val pList =
                listOf(
                    HomeRepairPartOfferDto(
                        partId = "rep-elec-termico",
                        merchantId = "multicenter",
                        merchantDisplayName = "Multicenter",
                        titleEs = "Disyuntor Termomagnético Bipolar 2x32A Tramontina / Schneider",
                        specBadgeEs = "Riel DIN · Corte rápido 4.5 kA",
                        unitPriceMinor = 6_800L,
                        defaultQty = 1,
                        essential = true,
                        officialSearchUrl = buildSearchUrl("multicenter", "Disyuntor Termomagnetico Bipolar 32A"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-elec-toma",
                        merchantId = "ferrotodo",
                        merchantDisplayName = "Ferrotodo",
                        titleEs = "Tomacorriente Doble con Tierra 15A Placa Blanca",
                        specBadgeEs = "Uso domiciliario · Retardante llama",
                        unitPriceMinor = 2_900L,
                        defaultQty = 1,
                        essential = false,
                        officialSearchUrl = buildSearchUrl("ferrotodo", "Tomacorriente Doble con Tierra"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-elec-cinta",
                        merchantId = "elgeniox",
                        merchantDisplayName = "elgenioX",
                        titleEs = "Cinta Aislante Eléctrica 3M Temflex 19mm x 18m",
                        specBadgeEs = "Aislamiento 600V · Stock inmediato",
                        unitPriceMinor = 1_450L,
                        defaultQty = 1,
                        essential = true,
                        officialSearchUrl = buildSearchUrl("elgeniox", "Cinta Aislante 3M"),
                    ),
                )
            val techFee = 12_000L
            val tech =
                EgxTechnicianQuoteDto(
                    serviceId = "egx-srv-elec-01",
                    specialtyTitleEs = "Electricista Matriculado Verificado · egXservicios",
                    scopeIncludedEs =
                        "Diagnóstico con pinza amperimétrica, reemplazo de disyuntor o tomacorriente, prueba de carga y verificación de fuga a tierra.",
                    flatLaborFeeMinor = techFee,
                    arrivalEtaEs = "Hoy en 60–90 min ($cityLabel)",
                    warrantyBadgeEs = "Garantía 30 días egXservicios · Tarifa cerrada",
                    informalMarketReferenceMinor = 19_000L,
                    estimatedSavingVsInformalMinor = 7_000L,
                    verifiedQrTitular = "DATEC CORP - EGXSERVICIOS",
                    verifiedSimpleQrPayload = "SIMPLEQR|EGX-ELEC-2026|${pList.sumOf { it.unitPriceMinor } + EGX_TURBO_DELIVERY_MINOR + techFee}|DATEC_CORP_EGXSERVICIOS",
                )
            Triple(pList, tech, "Diagnóstico Eléctrico: Repuesto + Técnico egXservicios")
          }
          "AIRE_ACONDICIONADO" -> {
            val pList =
                listOf(
                    HomeRepairPartOfferDto(
                        partId = "rep-ac-cap",
                        merchantId = "elgeniox",
                        merchantDisplayName = "elgenioX",
                        titleEs = "Capacitor de Arranque Dual 35+5 uF 450V para Split",
                        specBadgeEs = "Compatible 12.000–18.000 BTU",
                        unitPriceMinor = 5_400L,
                        defaultQty = 1,
                        essential = true,
                        officialSearchUrl = buildSearchUrl("elgeniox", "Capacitor Arranque Split Aire Acondicionado"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-ac-sensor",
                        merchantId = "multicenter",
                        merchantDisplayName = "Multicenter",
                        titleEs = "Sensor Sonda Temperatura NTC 10K para Evaporador Split",
                        specBadgeEs = "Corrige fallas E4 / E1 · Repuesto universal",
                        unitPriceMinor = 3_500L,
                        defaultQty = 1,
                        essential = true,
                        officialSearchUrl = buildSearchUrl("multicenter", "Sensor Temperatura Aire Acondicionado"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-ac-espuma",
                        merchantId = "multicenter",
                        merchantDisplayName = "Multicenter",
                        titleEs = "Espuma Limpiadora Desinfectante Evaporador A/C 500 ml",
                        specBadgeEs = "Elimina hongos y mejora flujo frío",
                        unitPriceMinor = 4_200L,
                        defaultQty = 1,
                        essential = false,
                        officialSearchUrl = buildSearchUrl("multicenter", "Limpiador Espuma Aire Acondicionado"),
                    ),
                )
            val techFee = 15_000L
            val tech =
                EgxTechnicianQuoteDto(
                    serviceId = "egx-srv-ac-01",
                    specialtyTitleEs = "Técnico Climatización Split Verificado · egXservicios",
                    scopeIncludedEs =
                        "Lectura de código de error, medición de presión de gas R410A/R32, reemplazo de capacitor/sensor y limpieza de filtros.",
                    flatLaborFeeMinor = techFee,
                    arrivalEtaEs = "Hoy en 90–120 min ($cityLabel)",
                    warrantyBadgeEs = "Garantía 30 días egXservicios · Tarifa cerrada",
                    informalMarketReferenceMinor = 23_000L,
                    estimatedSavingVsInformalMinor = 8_000L,
                    verifiedQrTitular = "DATEC CORP - EGXSERVICIOS",
                    verifiedSimpleQrPayload = "SIMPLEQR|EGX-AC-2026|${pList.sumOf { it.unitPriceMinor } + EGX_TURBO_DELIVERY_MINOR + techFee}|DATEC_CORP_EGXSERVICIOS",
                )
            Triple(pList, tech, "Diagnóstico Aire Acondicionado: Repuesto + Técnico egXservicios")
          }
          "CERRAJERIA_HOGAR" -> {
            val pList =
                listOf(
                    HomeRepairPartOfferDto(
                        partId = "rep-cerr-cilindro",
                        merchantId = "multicenter",
                        merchantDisplayName = "Multicenter",
                        titleEs = "Cilindro Cerradura Multipunto Latón 70 mm con 5 Llaves",
                        specBadgeEs = "Antiganzúa · Puerta madera o metal",
                        unitPriceMinor = 14_500L,
                        defaultQty = 1,
                        essential = true,
                        officialSearchUrl = buildSearchUrl("multicenter", "Cilindro Cerradura Multipunto"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-cerr-lub",
                        merchantId = "ferrotodo",
                        merchantDisplayName = "Ferrotodo",
                        titleEs = "Lubricante Grafito Seco / WD-40 Precisión 150 ml",
                        specBadgeEs = "No atrapa polvo en cerraduras",
                        unitPriceMinor = 3_200L,
                        defaultQty = 1,
                        essential = false,
                        officialSearchUrl = buildSearchUrl("ferrotodo", "Lubricante WD-40 Cerradura"),
                    ),
                )
            val techFee = 10_000L
            val tech =
                EgxTechnicianQuoteDto(
                    serviceId = "egx-srv-cerr-01",
                    specialtyTitleEs = "Cerrajero / Técnico Hogar Verificado · egXservicios",
                    scopeIncludedEs =
                        "Apertura sin daño de hoja, reemplazo de cilindro o ajuste de bisagras/soporte y verificación de cierre suave.",
                    flatLaborFeeMinor = techFee,
                    arrivalEtaEs = "Hoy en 45–75 min ($cityLabel)",
                    warrantyBadgeEs = "Garantía 30 días egXservicios · Tarifa cerrada",
                    informalMarketReferenceMinor = 16_500L,
                    estimatedSavingVsInformalMinor = 6_500L,
                    verifiedQrTitular = "DATEC CORP - EGXSERVICIOS",
                    verifiedSimpleQrPayload = "SIMPLEQR|EGX-CERR-2026|${pList.sumOf { it.unitPriceMinor } + EGX_TURBO_DELIVERY_MINOR + techFee}|DATEC_CORP_EGXSERVICIOS",
                )
            Triple(pList, tech, "Diagnóstico Hogar y Cerrajería: Repuesto + Técnico egXservicios")
          }
          else -> {
            // PLOMERIA (default / under-sink leaking siphon)
            val pList =
                listOf(
                    HomeRepairPartOfferDto(
                        partId = "rep-plom-sifon",
                        merchantId = "multicenter",
                        merchantDisplayName = "Multicenter",
                        titleEs = "Kit Sifón Extensible PVC 1½\" con Empaques de Goma Anti-Fuga",
                        specBadgeEs = "Rosca universal lavaplatos · Anti-olor",
                        unitPriceMinor = 3_800L,
                        defaultQty = 1,
                        essential = true,
                        officialSearchUrl = buildSearchUrl("multicenter", "Sifon PVC Lavaplatos"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-plom-teflon",
                        merchantId = "multicenter",
                        merchantDisplayName = "Multicenter",
                        titleEs = "Cinta Teflón Alta Densidad 19 mm x 15 m",
                        specBadgeEs = "Sellado hermético de roscas",
                        unitPriceMinor = 850L,
                        defaultQty = 1,
                        essential = true,
                        officialSearchUrl = buildSearchUrl("multicenter", "Cinta Teflon Alta Densidad"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-plom-silicona",
                        merchantId = "ferrotodo",
                        merchantDisplayName = "Ferrotodo",
                        titleEs = "Sellador Silicona Neutra Antihongos Cocina y Baño 280 ml",
                        specBadgeEs = "Secado rápido · Resistente a humedad",
                        unitPriceMinor = 2_400L,
                        defaultQty = 1,
                        essential = false,
                        officialSearchUrl = buildSearchUrl("ferrotodo", "Silicona Antihongos Cocina"),
                    ),
                    HomeRepairPartOfferDto(
                        partId = "rep-plom-flexible",
                        merchantId = "elgeniox",
                        merchantDisplayName = "elgenioX",
                        titleEs = "Chicote / Flexible Mallado Acero Inox ½\" x 40 cm",
                        specBadgeEs = "Opcional si la entrada de agua también gotea",
                        unitPriceMinor = 2_600L,
                        defaultQty = 1,
                        essential = false,
                        officialSearchUrl = buildSearchUrl("elgeniox", "Flexible Acero Inoxidable Lavaplatos"),
                    ),
                )
            val techFee = 11_000L
            val essentialSum = pList.filter { it.essential }.sumOf { it.unitPriceMinor * it.defaultQty }
            val tech =
                EgxTechnicianQuoteDto(
                    serviceId = "egx-srv-plom-01",
                    specialtyTitleEs = "Plomero Domiciliario Verificado · egXservicios",
                    scopeIncludedEs =
                        "Desmontaje del sifón dañado, limpieza de válvula de desagüe, instalación del sifón nuevo con empaques + teflón y prueba de estanqueidad.",
                    flatLaborFeeMinor = techFee,
                    arrivalEtaEs = "Hoy en 60–90 min ($cityLabel)",
                    warrantyBadgeEs = "Garantía 30 días egXservicios · Tarifa cerrada",
                    informalMarketReferenceMinor = 17_500L,
                    estimatedSavingVsInformalMinor = 6_500L,
                    verifiedQrTitular = "DATEC CORP - EGXSERVICIOS",
                    verifiedSimpleQrPayload = "SIMPLEQR|EGX-PLOM-2026|${essentialSum + EGX_TURBO_DELIVERY_MINOR + techFee}|DATEC_CORP_EGXSERVICIOS",
                )
            Triple(pList, tech, "Foto-Diagnóstico Plomería: Repuesto + Técnico egXservicios")
          }
        }

    val essentialPartsSub = parts.filter { it.essential }.sumOf { it.unitPriceMinor * it.defaultQty }
    val partsSiat13 = siat13(essentialPartsSub)
    val completeTotal = essentialPartsSub + EGX_TURBO_DELIVERY_MINOR + technician.flatLaborFeeMinor
    val severityBadge =
        if (vision.severityEs.equals("PROGRAMABLE_24H", ignoreCase = true)) {
          "Programable hoy o mañana"
        } else {
          "Atención recomendada hoy"
        }

    val visualSummary =
        if (hasPhoto) {
          "Analicé tu foto (${vision.detectedIssueEs}). Identifiqué los repuestos exactos con factura SIAT 13% en Multicenter/Ferrotodo/elgenioX, envío en ruta compartida egXTurbo (${UnitPriceNormalizer.formatBsComma(EGX_TURBO_DELIVERY_MINOR)}) y mano de obra cerrada con ${technician.specialtyTitleEs} (${UnitPriceNormalizer.formatBsComma(technician.flatLaborFeeMinor)})."
        } else {
          "Diagnóstico preliminar (${vision.detectedIssueEs}). Armé la lista exacta de repuestos verificados más el despacho express egXTurbo (${UnitPriceNormalizer.formatBsComma(EGX_TURBO_DELIVERY_MINOR)}) y ${technician.specialtyTitleEs} con tarifa cerrada de ${UnitPriceNormalizer.formatBsComma(technician.flatLaborFeeMinor)}."
        }

    return HomeRepairDiagnosisPlanDto(
        category = category,
        city = city,
        headlineEs = headlineBase,
        visualDiagnosisEs = visualSummary,
        severityBadgeEs = severityBadge,
        safetyTipEs = vision.safetyTipEs,
        parts = parts,
        egxTurboDeliveryFeeMinor = EGX_TURBO_DELIVERY_MINOR,
        standardStoreDeliveryFeeMinor = STANDARD_STORE_DELIVERY_MINOR,
        technician = technician,
        partsSubtotalMinor = essentialPartsSub,
        partsSiat13CreditMinor = partsSiat13,
        completeSolutionTotalMinor = completeTotal,
        hasUploadedPhoto = hasPhoto,
        engineUsed = vision.engineUsed,
    )
  }

  private fun inferRepairCategory(low: String): String =
      when {
        listOf("termico", "disyuntor", "tablero", "cortocircuito", "electric", "enchufe", "tomacorriente", "cable", "foco").any { low.contains(it) } ->
            "ELECTRICIDAD"
        listOf("aire acondicionado", "split", "btu", "error e4", "no enfria", "climatiz", "gas r410").any { low.contains(it) } ->
            "AIRE_ACONDICIONADO"
        listOf("chapa", "cerradura", "cerrajero", "llave trabada", "puerta", "soporte de tv", "bisagra").any { low.contains(it) } ->
            "CERRAJERIA_HOGAR"
        else -> "PLOMERIA"
      }

  // ============================================================================
  // C1: Directorio Verificado "Pedido Directo 0% Comisión + Escudo Anti-Quishing"
  //     Compara: WhatsApp Directo + Moto Propia vs. Mostrador + Moto Yango Delivery
  //              vs. App Tradicional (+22% recargo menú + tarifa servicio)
  // ============================================================================
  fun buildDirectMerchantOrder(
      city: BoliviaCityCode,
      rawText: String,
  ): DirectMerchantOrderPlanDto {
    val cleanText = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(500)
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val wantsPizza = low.contains("pizza") || low.contains("pizzeria") || low.contains("forno") || low.contains("napolitana")
    val wantsChurrasco = low.contains("churrasco") || low.contains("parrilla") || low.contains("lomito") || low.contains("arriero")
    val peopleCount =
        Regex("\\b(\\d{1,2})\\s*(?:personas?|amigos?|adultos?|comensales?)\\b", RegexOption.IGNORE_CASE)
            .find(low)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?.coerceIn(2, 16) ?: 4
    val scaleMultiplier = if (peopleCount >= 7) 2 else 1

    val seed = selectVerifiedLocalMerchant(city, wantsPizza, wantsChurrasco)
    val scaledItems =
        seed.defaultItems.map { it.copy(quantity = (it.quantity * scaleMultiplier).coerceIn(1, 10)) }

    val directFoodSub = scaledItems.sumOf { it.directUnitPriceMinor * it.quantity }
    val appFoodSub = scaledItems.sumOf { it.appInflatedUnitPriceMinor * it.quantity }

    val motoPropiaFee = if (directFoodSub >= FREE_DIRECT_DELIVERY_THRESHOLD_MINOR) 0L else seed.motoPropiaFeeMinor
    val motoPropiaTotal = directFoodSub + motoPropiaFee
    val yangoMotoTotal = directFoodSub + seed.yangoMotoFeeMinor
    val appDeliveryFee = 1_300L
    val appServiceFee = 450L
    val appTradTotal = appFoodSub + appDeliveryFee + appServiceFee

    val bestDirectTotal = minOf(motoPropiaTotal, yangoMotoTotal)
    val recommendedId =
        if (motoPropiaTotal <= yangoMotoTotal) "WHATSAPP_MOTO_PROPIA" else "DIRECTO_YANGO_MOTO"
    val netSaving = (appTradTotal - bestDirectTotal).coerceAtLeast(0L)
    val siatCredit = siat13(directFoodSub)

    val channels =
        listOf(
            DirectDeliveryChannelQuoteDto(
                channelId = "WHATSAPP_MOTO_PROPIA",
                labelEs = "WhatsApp Directo + Moto Propia del Local",
                subtitleEs =
                    if (motoPropiaFee == 0L) "Precio real de mostrador (0% comisión) · Envío GRATIS por monto >= Bs 180"
                    else "Precio real de mostrador (0% comisión) · Motorizado propio del restaurante",
                foodSubtotalMinor = directFoodSub,
                deliveryFeeMinor = motoPropiaFee,
                serviceFeeMinor = 0L,
                totalMinor = motoPropiaTotal,
                savingVsAppMinor = (appTradTotal - motoPropiaTotal).coerceAtLeast(0L),
                winner = recommendedId == "WHATSAPP_MOTO_PROPIA",
            ),
            DirectDeliveryChannelQuoteDto(
                channelId = "DIRECTO_YANGO_MOTO",
                labelEs = "Mostrador Directo + Moto Yango Delivery",
                subtitleEs = "Precio de mostrador (0% comisión app) + envío exprés con motorizado Yango Delivery",
                foodSubtotalMinor = directFoodSub,
                deliveryFeeMinor = seed.yangoMotoFeeMinor,
                serviceFeeMinor = 0L,
                totalMinor = yangoMotoTotal,
                savingVsAppMinor = (appTradTotal - yangoMotoTotal).coerceAtLeast(0L),
                winner = recommendedId == "DIRECTO_YANGO_MOTO",
            ),
            DirectDeliveryChannelQuoteDto(
                channelId = "APP_TRADICIONAL",
                labelEs = "App de Delivery Tradicional (PedidosYa / Agregador)",
                subtitleEs = "Menú inflado aprox. +22% para cubrir comisión de plataforma + envío y tarifa de servicio",
                foodSubtotalMinor = appFoodSub,
                deliveryFeeMinor = appDeliveryFee,
                serviceFeeMinor = appServiceFee,
                totalMinor = appTradTotal,
                savingVsAppMinor = 0L,
                winner = false,
            ),
        )

    val canonicalHolderSlug = seed.legalTitular.replace(" ", "_").replace(".", "")
    val officialQr = "SIMPLEQR|DIR-WA-${city.name}-2026|$bestDirectTotal|$canonicalHolderSlug"
    val impostorQr = "SIMPLEQR|WA-FAKE-99|${bestDirectTotal + 1_500L}|JUAN_PEREZ_CUENTA_PERSONAL"

    val winnerLabel =
        if (recommendedId == "WHATSAPP_MOTO_PROPIA") "WhatsApp Directo + Moto Propia"
        else "Mostrador Directo + Moto Yango Delivery"

    return DirectMerchantOrderPlanDto(
        merchantId = seed.merchantId,
        city = city,
        merchantDisplayName = seed.displayName,
        categoryBadgeEs = seed.categoryBadgeEs,
        verifiedWhatsappDisplay = seed.whatsappDisplay,
        expectedLegalTitular = seed.legalTitular,
        merchantNit = seed.nit,
        items = scaledItems,
        channels = channels,
        recommendedChannelId = recommendedId,
        netSavingVsAppMinor = netSaving,
        siat13CreditMinor = siatCredit,
        officialSimpleQrPayload = officialQr,
        impostorSimpleQrPayload = impostorQr,
        headlineEs =
            "${seed.displayName} — $winnerLabel ahorra ${UnitPriceNormalizer.formatBsComma(netSaving)} vs App",
        transparencyNoteEs =
            "Al pedir por WhatsApp oficial verificado con titular '${seed.legalTitular}' evitas el recargo de +22% de apps intermediarias, mantienes tu factura SIAT 13% (${UnitPriceNormalizer.formatBsComma(siatCredit)}) y el Escudo Anti-Quishing valida el QR antes de que transfieras.",
    )
  }

  private fun selectVerifiedLocalMerchant(
      city: BoliviaCityCode,
      wantsPizza: Boolean,
      wantsChurrasco: Boolean,
  ): VerifiedLocalMerchantSeed {
    if (wantsPizza) {
      val name =
          when (city) {
            BoliviaCityCode.LPZ -> "Pizzería Artesanal Napolitana Calacoto"
            BoliviaCityCode.CBBA -> "Pizzería Leña & Masa El Prado"
            else -> "Pizzería Artesanal Forno Equipetrol"
          }
      val titular =
          when (city) {
            BoliviaCityCode.LPZ -> "NAPOLITANA SUR SRL"
            BoliviaCityCode.CBBA -> "LENA Y MASA CBBA SRL"
            else -> "FORNO EQUIPETROL SRL"
          }
      return VerifiedLocalMerchantSeed(
          merchantId = "wa-pizza-${city.name.lowercase()}",
          displayName = name,
          categoryBadgeEs = "Pizzería · WhatsApp Verificado",
          whatsappDisplay = "+591 773-91420 · Cuenta Empresa Verificada",
          legalTitular = titular,
          nit = "1029488027",
          motoPropiaFeeMinor = 1_000L,
          yangoMotoFeeMinor = 900L,
          defaultItems =
              listOf(
                  DirectMerchantMenuItemDto(
                      itemId = "pz-fam-muz",
                      titleEs = "Pizza Familiar Artesanal Mitad Muzzarella / Mitad Pepperoni (12 porc.)",
                      descriptionEs = "Masa madre 24h al horno de barro",
                      quantity = 1,
                      directUnitPriceMinor = 8_800L,
                      appInflatedUnitPriceMinor = 10_800L,
                  ),
                  DirectMerchantMenuItemDto(
                      itemId = "pz-pan-ajo",
                      titleEs = "Porción Pan al Ajo Gratinado + 4 Empanadas al Horno",
                      descriptionEs = "Con salsa chimichurri de la casa",
                      quantity = 1,
                      directUnitPriceMinor = 3_600L,
                      appInflatedUnitPriceMinor = 4_400L,
                  ),
                  DirectMerchantMenuItemDto(
                      itemId = "pz-soda-2l",
                      titleEs = "Coca-Cola 2 L Helada",
                      descriptionEs = "Precio real de local sin sobreprecio",
                      quantity = 1,
                      directUnitPriceMinor = 1_600L,
                      appInflatedUnitPriceMinor = 2_100L,
                  ),
              ),
      )
    }

    if (wantsChurrasco) {
      val name =
          when (city) {
            BoliviaCityCode.LPZ -> "Parrilla Directa Obrajes Express"
            BoliviaCityCode.CBBA -> "Churrasquería & Brasa Recoleta Directo"
            else -> "Churrasquería El Arriero Express (Canal Propio)"
          }
      val titular =
          when (city) {
            BoliviaCityCode.LPZ -> "PARRILLA OBRAJES SRL"
            BoliviaCityCode.CBBA -> "BRASA RECOLETA SRL"
            else -> "CARNES EL ARRIERO SA"
          }
      return VerifiedLocalMerchantSeed(
          merchantId = "wa-churrasco-${city.name.lowercase()}",
          displayName = name,
          categoryBadgeEs = "Parrilla · WhatsApp Verificado",
          whatsappDisplay = "+591 760-55180 · Cuenta Empresa Verificada",
          legalTitular = titular,
          nit = "1029510023",
          motoPropiaFeeMinor = 1_200L,
          yangoMotoFeeMinor = 1_000L,
          defaultItems =
              listOf(
                  DirectMerchantMenuItemDto(
                      itemId = "ch-parr-4",
                      titleEs = "Parrillada Familiar para 4 (Punta de S, Cuadril, Chorizos y Pollo)",
                      descriptionEs = "Con arroz con queso, yuca cocida y ensalada fresca",
                      quantity = 1,
                      directUnitPriceMinor = 16_500L,
                      appInflatedUnitPriceMinor = 20_200L,
                  ),
                  DirectMerchantMenuItemDto(
                      itemId = "ch-soda-2l",
                      titleEs = "Coca-Cola 2 L Helada",
                      descriptionEs = "Sin recargo de intermediario",
                      quantity = 1,
                      directUnitPriceMinor = 1_600L,
                      appInflatedUnitPriceMinor = 2_100L,
                  ),
              ),
      )
    }

    // Default signature Bolivian use-case: Pollería & Brasa Familiar con número propio
    val (name, titular, nit, waNum, yangoFee) =
        when (city) {
          BoliviaCityCode.LPZ ->
              listOf("Pollería Tradicional Sabroso Sopocachi", "ALIMENTOS SOPOCACHI SRL", "1020773024", "+591 715-42810 · Cuenta Empresa Verificada", "1000")
          BoliviaCityCode.CBBA ->
              listOf("Pollería & Broaster El Campeón Cala Cala", "AVICOLA CAMPEON SRL", "1023118026", "+591 722-61940 · Cuenta Empresa Verificada", "850")
          else ->
              listOf("Pollería & Brasa El Solar Cruceño", "GASTRONOMICA EL SOLAR SRL", "1029445022", "+591 773-48210 · Cuenta Empresa Verificada", "900")
        }
    return VerifiedLocalMerchantSeed(
        merchantId = "wa-polleria-${city.name.lowercase()}",
        displayName = name,
        categoryBadgeEs = "Pollería · WhatsApp Directo 0% Comisión",
        whatsappDisplay = waNum,
        legalTitular = titular,
        nit = nit,
        motoPropiaFeeMinor = 1_000L,
        yangoMotoFeeMinor = yangoFee.toLong(),
        defaultItems =
            listOf(
                DirectMerchantMenuItemDto(
                    itemId = "pol-combo-fam",
                    titleEs = "Combo Familiar 1 Pollo Entero a la Brasa + Papas + Arroz + Plátano",
                    descriptionEs = "8 presas jugosas con llajua y mayonesa casera",
                    quantity = 1,
                    directUnitPriceMinor = 9_600L,
                    appInflatedUnitPriceMinor = 11_800L,
                ),
                DirectMerchantMenuItemDto(
                    itemId = "pol-medio-broaster",
                    titleEs = "Medio Pollo Broaster Crocante con Papas Fritas",
                    descriptionEs = "Ideal para completar mesa de 4 personas",
                    quantity = 1,
                    directUnitPriceMinor = 4_800L,
                    appInflatedUnitPriceMinor = 5_900L,
                ),
                DirectMerchantMenuItemDto(
                    itemId = "pol-soda-2l",
                    titleEs = "Coca-Cola 2 L Helada",
                    descriptionEs = "Precio real de mostrador",
                    quantity = 1,
                    directUnitPriceMinor = 1_600L,
                    appInflatedUnitPriceMinor = 2_100L,
                ),
            ),
    )
  }

  // ============================================================================
  // C2: "Almuerzo / Pensión de Oficina" (Individual o Sala Compartida @9corps.com)
  //     -> Tabla Consolidada Cocina + Envío Gratis >=5 + Vaquita ASFI 0% Custodia
  //     + 1 Solo Pedido y 1 Solo Pago QR Simple Verificado
  // ============================================================================
  fun buildOrUpdateOfficePensionOrder(
      city: BoliviaCityCode,
      rawText: String,
      existingOrder: OfficePensionGroupOrderDto? = null,
  ): OfficePensionGroupOrderDto {
    val cleanText = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(500)
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val seed = selectVerifiedPension(city)

    val isIncrementalAdd =
        existingOrder != null &&
            (low.contains("sumame") || low.contains("agrega") || low.contains("anade") || low.contains("incluye") || low.contains("otro almuerzo") || low.contains("para "))

    val diners: List<OfficeDinerSelectionDto> =
        if (isIncrementalAdd) {
          val personName =
              Regex("\\bpara\\s+(?:el\\s+|la\\s+)?([A-ZÁÉÍÓÚÑa-záéíóúñ]{2,18})\\b", RegexOption.IGNORE_CASE)
                  .find(cleanText)
                  ?.groupValues
                  ?.getOrNull(1)
                  ?.takeIf { it.lowercase() !in setOf("la", "el", "oficina", "mi", "todos", "cocina") }
                  ?.replaceFirstChar { it.uppercase() }
                  ?: "Compañero ${existingOrder!!.diners.size + 1}"
          val chosenSoup = pickMatchingOption(low, seed.soups) ?: seed.soups.first()
          val chosenMain = pickMatchingOption(low, seed.mains) ?: seed.mains.first()
          val isGrillOrDiet = chosenMain.contains("Grillé", true) || low.contains("dieta") || low.contains("ensalada")
          val addCount =
              Regex("\\b([1-4])\\s*(?:almuerz|plato|companer|mas)").find(low)?.groupValues?.getOrNull(1)?.toIntOrNull()
                  ?: 1
          val extras =
              (0 until addCount).map { idx ->
                val dName = if (addCount == 1) personName else "$personName ${idx + 1}"
                OfficeDinerSelectionDto(
                    dinerId = "dn_${UUID.randomUUID().toString().take(6)}",
                    dinerNameEs = dName,
                    dinerInitials = computeInitials(dName),
                    soupEs = if (low.contains("sin sopa")) "Sin sopa · Jugo doble" else chosenSoup,
                    mainEs = chosenMain,
                    drinkEs = seed.drink,
                    priceMinor = if (isGrillOrDiet) 3_200L else 2_800L,
                )
              }
          (existingOrder!!.diners + extras).take(20)
        } else {
          val requestedCount =
              Regex("\\b(\\d{1,2})\\s*(?:personas?|companeros?|almuerzos?|platos?|en\\s+la\\s+oficina|somos)\\b", RegexOption.IGNORE_CASE)
                  .find(low)
                  ?.groupValues
                  ?.getOrNull(1)
                  ?.toIntOrNull()
                  ?: Regex("(?:somos|para)\\s+(\\d{1,2})\\b", RegexOption.IGNORE_CASE)
                      .find(low)
                      ?.groupValues
                      ?.getOrNull(1)
                      ?.toIntOrNull()
                  ?: 6
          val safeCount = requestedCount.coerceIn(2, 16)
          val defaultNames =
              listOf(
                  "Alejandro", "Camila", "Rodrigo", "Valeria", "Diego", "Sofía",
                  "Mauricio", "Lucía", "Fernando", "Andrea", "Carlos", "Natalia",
                  "Gabriel", "Paola", "Javier", "Daniela",
              )
          (0 until safeCount).map { idx ->
            val dName = defaultNames.getOrElse(idx) { "Compañero ${idx + 1}" }
            val soup =
                when {
                  idx % 4 == 3 -> seed.soups.getOrElse(3) { seed.soups.last() }
                  idx % 3 == 2 -> seed.soups.getOrElse(1) { seed.soups.first() }
                  else -> seed.soups.first()
                }
            val main =
                when {
                  idx % 5 == 4 -> seed.mains.getOrElse(2) { seed.mains.last() } // Grill / Dieta
                  idx % 3 == 1 -> seed.mains.getOrElse(1) { seed.mains.first() }
                  else -> seed.mains.first()
                }
            val price = if (main.contains("Grillé", true)) 3_200L else 2_800L
            OfficeDinerSelectionDto(
                dinerId = "dn_${idx + 1}",
                dinerNameEs = dName,
                dinerInitials = computeInitials(dName),
                soupEs = soup,
                mainEs = main,
                drinkEs = seed.drink,
                priceMinor = price,
            )
          }
        }

    val kitchenSummary =
        buildList {
          diners.groupingBy { it.soupEs }.eachCount().entries.sortedByDescending { it.value }.forEach { (k, v) ->
            add(ConsolidatedKitchenLineDto("Sopas", k, v))
          }
          diners.groupingBy { it.mainEs }.eachCount().entries.sortedByDescending { it.value }.forEach { (k, v) ->
            add(ConsolidatedKitchenLineDto("Segundos", k, v))
          }
          diners.groupingBy { it.drinkEs }.eachCount().entries.sortedByDescending { it.value }.forEach { (k, v) ->
            add(ConsolidatedKitchenLineDto("Bebidas", k, v))
          }
        }

    val foodSubtotal = diners.sumOf { it.priceMinor }
    val freeUnlocked = diners.size >= PENSION_FREE_DELIVERY_MIN_DINERS
    val deliveryFee = if (freeUnlocked) 0L else PENSION_DELIVERY_FEE_MINOR
    val deliverySaving = if (freeUnlocked) PENSION_DELIVERY_FEE_MINOR else 0L
    val totalOrder = foodSubtotal + deliveryFee
    val siat13Credit = siat13(totalOrder)
    val baseShare = totalOrder / diners.size.toLong()
    val remainder = totalOrder - (baseShare * diners.size.toLong())
    val organizerShare = baseShare + remainder

    val canonicalSlug = seed.legalTitular.replace(" ", "_").replace(".", "")
    val officialQr = "SIMPLEQR|PENSION-${city.name}-2026|$totalOrder|$canonicalSlug"

    return OfficePensionGroupOrderDto(
        orderId = existingOrder?.orderId ?: "pen_${UUID.randomUUID().toString().take(8)}",
        city = city,
        pensionDisplayName = seed.pensionName,
        verifiedWhatsappDisplay = seed.whatsappDisplay,
        expectedLegalTitular = seed.legalTitular,
        merchantNit = seed.nit,
        soupOptionsEs = seed.soups,
        mainOptionsEs = seed.mains,
        diners = diners,
        kitchenSummary = kitchenSummary,
        foodSubtotalMinor = foodSubtotal,
        deliveryFeeMinor = deliveryFee,
        freeDeliveryUnlocked = freeUnlocked,
        deliverySavingMinor = deliverySaving,
        totalOrderMinor = totalOrder,
        siat13CreditMinor = siat13Credit,
        baseShareMinor = baseShare,
        organizerShareMinor = organizerShare,
        officialSimpleQrPayload = officialQr,
        zeroCustodyNoticeEs =
            "Vaquita sin custodia ASFI (Ley 393 · Bs 0,00 retenidos por Zensy): cada compañero transfiere su plato al organizador y se envía 1 solo pago QR Simple verificado al restaurante.",
        headlineEs =
            "Almuerzo de Oficina (${diners.size} platos · ${seed.pensionName}) — 1 Solo Pedido y 1 Solo QR de ${UnitPriceNormalizer.formatBsComma(totalOrder)}",
    )
  }

  private fun pickMatchingOption(low: String, options: List<String>): String? {
    for (opt in options) {
      val folded = UnitPriceNormalizer.foldAsciiLower(opt)
      val tokens = folded.split(Regex("\\s+")).filter { it.length >= 4 }
      if (tokens.any { low.contains(it) }) return opt
    }
    return null
  }

  private fun selectVerifiedPension(city: BoliviaCityCode): VerifiedPensionSeed =
      when (city) {
        BoliviaCityCode.LPZ ->
            VerifiedPensionSeed(
                pensionName = "Pensión Ejecutiva Sopocachi Gourmet",
                whatsappDisplay = "+591 715-88340 · WhatsApp Oficial Verificado",
                legalTitular = "SOPOCACHI GOURMET SRL",
                nit = "1020814021",
                soups = listOf("Sopa de maní paceña", "Chairo tradicional", "Crema de zapallo y queso", "Sin sopa · Jugo doble"),
                mains = listOf("Picante de pollo con chuño", "Silpancho ejecutivo", "Pechuga grillé + ensalada quinua (Dieta)", "Milanesa napolitana con arroz"),
                drink = "Refresco natural de mocochinchi (incluido)",
            )
        BoliviaCityCode.CBBA ->
            VerifiedPensionSeed(
                pensionName = "Pensión Ejecutiva El Prado Valluno",
                whatsappDisplay = "+591 722-94150 · WhatsApp Oficial Verificado",
                legalTitular = "EL PRADO VALLUNO SRL",
                nit = "1023449028",
                soups = listOf("Sopa de maní cochabambina", "Lawa de choclo", "Caldo de pollo criollo", "Sin sopa · Jugo doble"),
                mains = listOf("Silpancho valluno completo", "Pique macho ejecutivo", "Pechuga grillé + ensalada verde (Dieta)", "Picante mixto con papa"),
                drink = "Refresco natural de durazno / linaza (incluido)",
            )
        else ->
            VerifiedPensionSeed(
                pensionName = "Pensión Ejecutiva Casa Camba Express",
                whatsappDisplay = "+591 773-62910 · WhatsApp Oficial Verificado",
                legalTitular = "CASA CAMBA EXPRESS SRL",
                nit = "1028661029",
                soups = listOf("Sopa de maní", "Locro carretero de gallina", "Crema de zapallo", "Sin sopa · Jugo doble"),
                mains = listOf("Majadito batido con huevo y plátano", "Picante de pollo", "Pechuga grillé + ensalada quinua (Dieta)", "Milanesa napolitana con puré"),
                drink = "Refresco natural de mocochinchi / maracuyá (incluido)",
            )
      }

  // ============================================================================
  // C3: Radar de Bebidas, Licorerías y Súper por Zona
  //     Resuelve sobreprecios (+18%..+28%) y penalizaciones por ubicación/polígono
  //     en PedidosYa Market / Market-Drinks, Licorerías en App, Yango Delivery
  //     (Moto vs. Auto >12 kg), Sucursal Cercana y Licorería Zonal 0% Comisión.
  // ============================================================================
  fun buildBeverageDeliveryPlan(
      city: BoliviaCityCode,
      rawText: String,
      activePerks: List<String> = emptyList(),
      previousPlan: BeverageDeliveryPlanDto? = null,
  ): BeverageDeliveryPlanDto {
    val cleanText = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(500)
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val zones = buildCityBeverageZones(city)

    val detectedZoneId = detectMentionedZoneId(city, low)
    val selectedZone =
        zones.firstOrNull { it.zoneId == detectedZoneId }
            ?: previousPlan?.selectedZoneId?.let { prevId -> zones.firstOrNull { it.zoneId == prevId } }
            ?: if (low.contains("ubicacion") || low.contains("lejos") || low.contains("perjudica") || low.contains("poligono")) {
              zones.firstOrNull { !it.pyaMarketInPolygon } ?: zones.first()
            } else {
              zones.first()
            }

    val isLateNight =
        when {
          listOf("de dia", "en la tarde", "super abierto", "mediodia").any { low.contains(it) } -> false
          listOf("noche", "madrugada", "11 pm", "11:30", "12 am", "23:", "00:", "01:", "despues de las 10", "despues de las 22", "cerrado el super", "24h", "24 horas").any { low.contains(it) } -> true
          else -> previousPlan?.isLateNightAfter2230 ?: false
        }

    val serveColdNow =
        when {
          listOf("al tiempo", "sin hielo", "para guardar", "para manana", "despensa").any { low.contains(it) } -> false
          listOf("fria", "frias", "helada", "heladas", "con hielo", "lista para tomar", "listas para tomar").any { low.contains(it) } -> true
          else -> previousPlan?.serveColdNow ?: true
        }

    val presetKind =
        when {
          listOf("sin alcohol", "cero alcohol", "solo gaseosas", "refrescos", "cumpleanos infantil", "aguas y jugos", "no alcohol").any { low.contains(it) } ->
              "SIN_ALCOHOL_EVENTO"
          listOf("cerveza", "cervezas", "six pack", "sixpack", "huari", "pacena", "corona", "chelas", "partido").any { low.contains(it) } ->
              "CERVEZAS_PARTIDO"
          listOf("vino", "vinos", "tannat", "campos de solana", "kohlberg", "tinto", "maridaje", "cena fina").any { low.contains(it) } ->
              "VINOS_CENA"
          listOf("singani", "casa real", "fernet", "previa", "tragos", "licoreria", "pedidosya market", "market-drinks", "market drinks").any { low.contains(it) } ->
              "PREVIA_SINGANI_FERNET"
          else -> previousPlan?.presetKind ?: "PREVIA_SINGANI_FERNET"
        }

    val baseItems = buildBeveragePresetItems(presetKind)
    val items =
        if (low.contains("doble") || low.contains("10 personas") || low.contains("12 personas") || low.contains("fiesta grande")) {
          baseItems.map { it.copy(quantity = (it.quantity * 2).coerceAtMost(8)) }
        } else if (low.contains("agrega") && low.contains("hielo")) {
          baseItems.map { if (it.isIceOrComplement) it.copy(quantity = (it.quantity + 1).coerceAtMost(6)) else it }
        } else {
          baseItems
        }

    val containsAlcohol = items.any { it.isAlcoholic && it.quantity > 0 }
    val totalWeightGrams = items.sumOf { it.weightGramsPerUnit.toLong() * it.quantity.toLong() }
    val requiresAutoCourier = totalWeightGrams > 12_000L
    val weightKgWhole = totalWeightGrams / 1000L
    val weightKgTenths = (totalWeightGrams % 1000L) / 100L
    val totalWeightFormatted = "$weightKgWhole,$weightKgTenths kg"

    val hasExplicitIce = items.any { it.isIceOrComplement && it.quantity > 0 }
    val superShelfSub = items.sumOf { it.superShelfUnitMinor * it.quantity }
    val zonalDirectSub = items.sumOf { it.zonalDirectUnitMinor * it.quantity }
    val pyaMarketSub = items.sumOf { it.pedidosYaMarketUnitMinor * it.quantity }
    val appLicoreriaSub = items.sumOf { it.appAggregatorLicoreriaUnitMinor * it.quantity }

    val superBankDiscountMinor =
        when {
          activePerks.contains("BNB_SUPER_12") -> (superShelfSub * 12L + 50L) / 100L
          activePerks.contains("BMSC_SUPER_10") -> (superShelfSub * 10L + 50L) / 100L
          activePerks.contains("BCP_QR_8") -> (superShelfSub * 8L + 50L) / 100L
          else -> 0L
        }

    val coldIceAdjSuper = if (serveColdNow && !hasExplicitIce) 1_000L else 0L
    val superDeliveryFee =
        if (requiresAutoCourier) selectedZone.yangoAutoFromSuperFeeMinor else selectedZone.yangoMotoFromSuperFeeMinor
    val superCourierBadge =
        if (requiresAutoCourier) "Yango Auto (>12 kg)" else "Yango Moto Courier"
    val superTotal = (superShelfSub - superBankDiscountMinor + coldIceAdjSuper + superDeliveryFee).coerceAtLeast(100L)

    val nightSurchargeApp = if (isLateNight) 500L else 0L
    val zonalDeliveryFee =
        if (zonalDirectSub >= selectedZone.zonalFreeDeliveryThresholdMinor && !requiresAutoCourier) 0L
        else if (requiresAutoCourier) selectedZone.zonalMotoPropiaFeeMinor + 400L
        else selectedZone.zonalMotoPropiaFeeMinor
    val zonalTotal = zonalDirectSub + zonalDeliveryFee

    val pyaDeliveryFee = selectedZone.pyaMarketDeliveryFeeMinor + (if (requiresAutoCourier) 400L else 0L)
    val pyaServiceAndNight = selectedZone.pyaMarketServiceFeeMinor + nightSurchargeApp
    val pyaTotal = pyaMarketSub + pyaDeliveryFee + pyaServiceAndNight

    val appLicDeliveryFee = selectedZone.appLicoreriaDeliveryFeeMinor + (if (requiresAutoCourier) 400L else 0L)
    val appLicServiceAndNight = selectedZone.appLicoreriaServiceFeeMinor + nightSurchargeApp
    val appLicTotal = appLicoreriaSub + appLicDeliveryFee + appLicServiceAndNight

    val worstAppTotal = maxOf(pyaTotal, appLicTotal)

    val rawChannels =
        listOf(
            BeverageChannelQuoteDto(
                channelId = "SUPER_CERCANO_YANGO",
                labelEs = "Sucursal Súper Cercana + Yango Delivery",
                branchOrSourceEs = selectedZone.nearestSuperBranchEs,
                distanceAndEtaEs = "${selectedZone.superDistanceKmLabelEs} · 25–40 min",
                temperatureNoteEs =
                    when {
                      !serveColdNow -> "Precio real de góndola (0% recargo app) · Al tiempo"
                      coldIceAdjSuper > 0L -> "Góndola (22°C) + Bolsa Hielo 5 kg incluida para comparación justa"
                      else -> "Precio real de góndola (0% recargo) · Hielo 5 kg ya incluido en lista"
                    },
                availableNow = !isLateNight,
                unavailableReasonEs = if (isLateNight) "Supermercados cerrados después de 22:30" else "",
                productsSubtotalMinor = superShelfSub,
                coldIceAdjustmentMinor = coldIceAdjSuper,
                deliveryFeeMinor = superDeliveryFee,
                serviceAndNightFeeMinor = 0L,
                bankPerkDiscountMinor = superBankDiscountMinor,
                totalMinor = superTotal,
                savingVsWorstAppMinor = (worstAppTotal - superTotal).coerceAtLeast(0L),
                siat13CreditMinor = siat13((superShelfSub - superBankDiscountMinor + coldIceAdjSuper).coerceAtLeast(0L)),
                courierModeBadgeEs = superCourierBadge,
                winner = false,
            ),
            BeverageChannelQuoteDto(
                channelId = "LICORERIA_ZONA_DIRECTA",
                labelEs = "Licorería / Distribuidora Zonal Directa (0% Comisión App)",
                branchOrSourceEs = "${selectedZone.zonalDirectStoreNameEs} · ${selectedZone.zonalDirectWhatsappDisplay}",
                distanceAndEtaEs = "${selectedZone.zonalDirectDistanceKmLabelEs} · 20–35 min",
                temperatureNoteEs = "Cámara fría 4°C lista para servir · Abierta día y noche 24h · SENASAG + NIT",
                availableNow = true,
                productsSubtotalMinor = zonalDirectSub,
                coldIceAdjustmentMinor = 0L,
                deliveryFeeMinor = zonalDeliveryFee,
                serviceAndNightFeeMinor = 0L,
                bankPerkDiscountMinor = 0L,
                totalMinor = zonalTotal,
                savingVsWorstAppMinor = (worstAppTotal - zonalTotal).coerceAtLeast(0L),
                siat13CreditMinor = siat13(zonalDirectSub),
                courierModeBadgeEs = if (zonalDeliveryFee == 0L) "Moto Propia 24h GRATIS" else "Moto Propia 24h / Yango",
                winner = false,
            ),
            BeverageChannelQuoteDto(
                channelId = "PEDIDOSYA_MARKET_DRINKS",
                labelEs = "PedidosYa Market / Market-Drinks",
                branchOrSourceEs = selectedZone.pyaMarketDarkStoreLabelEs,
                distanceAndEtaEs =
                    if (selectedZone.pyaMarketInPolygon) "${selectedZone.pyaMarketDistanceKmLabelEs} · 22–38 min"
                    else "${selectedZone.pyaMarketDistanceKmLabelEs} · Radio extendido 40–60 min",
                temperatureNoteEs =
                    if (selectedZone.pyaMarketInPolygon) "Cámara fría 4°C · Catálogo con +18% aprox. + tarifa de servicio"
                    else "Cobertura limitada / recargo por zona lejana (+18% catálogo + envío extendido)",
                availableNow = true,
                productsSubtotalMinor = pyaMarketSub,
                coldIceAdjustmentMinor = 0L,
                deliveryFeeMinor = pyaDeliveryFee,
                serviceAndNightFeeMinor = pyaServiceAndNight,
                bankPerkDiscountMinor = 0L,
                totalMinor = pyaTotal,
                savingVsWorstAppMinor = (worstAppTotal - pyaTotal).coerceAtLeast(0L),
                siat13CreditMinor = siat13(pyaMarketSub),
                courierModeBadgeEs = if (selectedZone.pyaMarketInPolygon) "Dark-Store App" else "Recargo Zona Lejana",
                winner = false,
            ),
            BeverageChannelQuoteDto(
                channelId = "APP_LICORERIA_AGREGADOR",
                labelEs = "Licorería en App Agregadora (PedidosYa / Yango Tiendas)",
                branchOrSourceEs = selectedZone.appLicoreriaExamplesEs,
                distanceAndEtaEs = "${selectedZone.appLicoreriaDistanceKmLabelEs} · 35–55 min",
                temperatureNoteEs = "Cámara fría 4°C · Menú inflado +24%–28% + envío por distancia + tarifa servicio",
                availableNow = true,
                productsSubtotalMinor = appLicTotal - appLicDeliveryFee - appLicServiceAndNight,
                coldIceAdjustmentMinor = 0L,
                deliveryFeeMinor = appLicDeliveryFee,
                serviceAndNightFeeMinor = appLicServiceAndNight,
                bankPerkDiscountMinor = 0L,
                totalMinor = appLicTotal,
                savingVsWorstAppMinor = 0L,
                siat13CreditMinor = siat13(appLicoreriaSub),
                courierModeBadgeEs = if (isLateNight) "App + Recargo Nocturno" else "Repartidor App",
                winner = false,
            ),
        )

    val winnerChannel =
        rawChannels.filter { it.availableNow }.minByOrNull { it.totalMinor } ?: rawChannels.first()
    val finalChannels = rawChannels.map { it.copy(winner = it.channelId == winnerChannel.channelId) }

    val (recMerchantId, recLegalTitular, recNit) =
        if (winnerChannel.channelId == "SUPER_CERCANO_YANGO") {
          when (selectedZone.nearestSuperMerchantId) {
            "fidalga" -> Triple("fidalga", "SUPERMERCADOS FIDALGA S.R.L.", "1028311024")
            "icnorte" -> Triple("icnorte", "IC NORTE S.A.", "1020344028")
            else -> Triple("hipermaxi", "HIPERMAXI S.A.", "1028353021")
          }
        } else {
          Triple("licoreria_zona_directa", selectedZone.zonalDirectLegalTitular, selectedZone.zonalDirectNit)
        }

    val canonicalSlug = recLegalTitular.replace(" ", "_").replace(".", "")
    val officialQr = "SIMPLEQR|BEB-ZONA-${city.name}-2026|${winnerChannel.totalMinor}|$canonicalSlug"
    val impostorQr = "SIMPLEQR|LIC-FAKE-24H|${winnerChannel.totalMinor + 1_200L}|CARLOS_MAMANI_CUENTA_PERSONAL"

    val locationInsight =
        buildString {
          append("En ${selectedZone.zoneNameEs}: ${selectedZone.pyaMarketLocationPenaltyEs} ")
          if (isLateNight) {
            append("En horario nocturno (> 22:30) los supermercados ya cerraron; la distribuidora zonal 24h (${selectedZone.zonalDirectDistanceKmLabelEs}) mantiene cámara fría 4°C sin comisión de app y ahorra ${UnitPriceNormalizer.formatBsComma(winnerChannel.savingVsWorstAppMinor)}.")
          } else {
            append("Despachando desde ${winnerChannel.branchOrSourceEs} (${winnerChannel.distanceAndEtaEs}) con ${winnerChannel.courierModeBadgeEs} ahorras ${UnitPriceNormalizer.formatBsComma(winnerChannel.savingVsWorstAppMinor)} frente a licorerías en app y conservas factura SIAT 13% (${UnitPriceNormalizer.formatBsComma(winnerChannel.siat13CreditMinor)}).")
          }
        }

    val lawNotice =
        if (containsAlcohol) {
          "Venta responsable Ley N° 259 · Prohibida la venta de bebidas alcohólicas a menores de 18 años · Entrega con verificación de edad, registro SENASAG y factura SIAT."
        } else {
          "Pedido 100% sin alcohol · Precios verificados con factura electrónica SIAT 13% y protección Anti-Quishing BCB."
        }

    return BeverageDeliveryPlanDto(
        planId = "bev_${UUID.randomUUID().toString().take(8)}",
        city = city,
        presetKind = presetKind,
        selectedZoneId = selectedZone.zoneId,
        zones = zones,
        isLateNightAfter2230 = isLateNight,
        serveColdNow = serveColdNow,
        containsAlcohol = containsAlcohol,
        totalWeightKgFormatted = totalWeightFormatted,
        items = items,
        channels = finalChannels,
        recommendedChannelId = winnerChannel.channelId,
        netSavingVsWorstAppMinor = winnerChannel.savingVsWorstAppMinor,
        recommendedMerchantId = recMerchantId,
        recommendedLegalTitular = recLegalTitular,
        recommendedNit = recNit,
        officialSimpleQrPayload = officialQr,
        impostorSimpleQrPayload = impostorQr,
        law259ComplianceNoticeEs = lawNotice,
        locationInsightEs = locationInsight,
        headlineEs =
            "Bebidas en ${selectedZone.zoneNameEs} — ${winnerChannel.labelEs} ahorra ${UnitPriceNormalizer.formatBsComma(winnerChannel.savingVsWorstAppMinor)}",
    )
  }

  private fun detectMentionedZoneId(city: BoliviaCityCode, low: String): String? =
      when (city) {
        BoliviaCityCode.SCZ ->
            when {
              low.contains("urubo") || low.contains("colinas") || low.contains("foianini") -> "URUBO_COLINAS"
              low.contains("equipetrol") || low.contains("sirari") || low.contains("las brisas") || low.contains("av beni") -> "EQUIPETROL_NORTE"
              low.contains("santos dumont") || low.contains("doble via") || low.contains("zona sur") || low.contains("guardia") -> "ZONA_SUR_SANTOS_DUMONT"
              low.contains("octavo") || low.contains("8vo") || low.contains("7mo") || low.contains("remanso") || low.contains("banzer") -> "OCTAVO_ANILLO_BANZER"
              else -> null
            }
        BoliviaCityCode.LPZ ->
            when {
              low.contains("achumani") || low.contains("irpavi") || low.contains("bolognia") -> "ACHUMANI_IRPAVI"
              low.contains("calacoto") || low.contains("san miguel") || low.contains("zona sur") -> "CALACOTO_SAN_MIGUEL"
              low.contains("sopocachi") || low.contains("prado") || low.contains("arce") -> "SOPOCACHI_ARCE"
              low.contains("miraflores") || low.contains("obrajes") -> "MIRAFLORES_OBRAJES"
              else -> null
            }
        BoliviaCityCode.CBBA ->
            when {
              low.contains("tiquipaya") || low.contains("ecologica") -> "TIQUIPAYA_OESTE"
              low.contains("sacaba") || low.contains("quintanilla") -> "SACABA_QUINTANILLA"
              low.contains("cala cala") || low.contains("recoleta") || low.contains("america") -> "CALA_CALA_RECOLETA"
              low.contains("prado") || low.contains("heroinas") || low.contains("centro") -> "EL_PRADO_CENTRO"
              else -> null
            }
        else ->
            when {
              low.contains("periferi") || low.contains("lejos") || low.contains("exterior") -> "ANILLO_EXTERIOR"
              low.contains("residencial") -> "RESIDENCIAL_MEDIA"
              low.contains("centro") -> "CENTRO"
              else -> null
            }
      }

  private fun buildBeveragePresetItems(presetKind: String): List<BeverageDeliveryItemDto> =
      when (presetKind) {
        "SIN_ALCOHOL_EVENTO" ->
            listOf(
                BeverageDeliveryItemDto("bev-coca-3l", "Coca-Cola Sabor Original 3 L", "Botella 3 L", 3000, 3150, 2, false, false, 1_650L, 1_750L, 2_050L, 2_250L),
                BeverageDeliveryItemDto("bev-pepsi-2l", "Pepsi Black Sin Azúcar 2 L", "Botella 2 L", 2000, 2100, 2, false, false, 1_100L, 1_200L, 1_450L, 1_600L),
                BeverageDeliveryItemDto("bev-agua-2l", "Agua Vital Sin Gas 2 L", "Botella 2 L", 2000, 2050, 2, false, false, 700L, 780L, 950L, 1_100L),
                BeverageDeliveryItemDto("bev-jugo-1l", "Jugo Del Valle Durazno / Naranja 1 L", "Envase 1 L", 1000, 1050, 2, false, false, 1_050L, 1_150L, 1_350L, 1_500L),
                BeverageDeliveryItemDto("bev-hielo-5k", "Bolsa de Hielo Cristalino 5 kg", "Bolsa 5 kg", 0, 5000, 1, false, true, 1_000L, 1_100L, 1_500L, 1_700L),
            )
        "CERVEZAS_PARTIDO" ->
            listOf(
                BeverageDeliveryItemDto("bev-huari-6", "Cerveza Huari Tradicional Six-Pack Lata 355 ml", "Six-pack 6×355 ml", 2130, 2350, 2, true, false, 5_600L, 5_900L, 6_800L, 7_400L),
                BeverageDeliveryItemDto("bev-pacena-6", "Cerveza Paceña Pilsener Six-Pack Lata 355 ml", "Six-pack 6×355 ml", 2130, 2350, 2, true, false, 4_800L, 5_100L, 5_950L, 6_500L),
                BeverageDeliveryItemDto("bev-coca-zero-2l", "Coca-Cola Sin Azúcar 2 L", "Botella 2 L", 2000, 2100, 1, false, false, 1_350L, 1_450L, 1_700L, 1_900L),
                BeverageDeliveryItemDto("bev-hielo-5k", "Bolsa de Hielo Cristalino 5 kg", "Bolsa 5 kg", 0, 5000, 1, false, true, 1_000L, 1_100L, 1_500L, 1_700L),
            )
        "VINOS_CENA" ->
            listOf(
                BeverageDeliveryItemDto("bev-vino-tinto", "Vino Tinto Campos de Solana Reserva Tannat 750 ml", "Botella 750 ml", 750, 1300, 2, true, false, 8_200L, 8_600L, 9_900L, 10_600L),
                BeverageDeliveryItemDto("bev-vino-blanco", "Vino Blanco Kohlberg Fino Riesling 750 ml", "Botella 750 ml", 750, 1300, 1, true, false, 4_900L, 5_200L, 6_100L, 6_600L),
                BeverageDeliveryItemDto("bev-agua-gas-2l", "Agua Vital Con Gas 2 L", "Botella 2 L", 2000, 2050, 2, false, false, 750L, 850L, 1_050L, 1_200L),
                BeverageDeliveryItemDto("bev-hielo-5k", "Bolsa de Hielo Cristalino 5 kg", "Bolsa 5 kg", 0, 5000, 1, false, true, 1_000L, 1_100L, 1_500L, 1_700L),
            )
        else -> // PREVIA_SINGANI_FERNET
            listOf(
                BeverageDeliveryItemDto("bev-singani-cr", "Singani Casa Real Etiqueta Negra 750 ml", "Botella 750 ml", 750, 1300, 1, true, false, 7_400L, 7_800L, 8_950L, 9_600L),
                BeverageDeliveryItemDto("bev-fernet-750", "Fernet Branca 750 ml", "Botella 750 ml", 750, 1350, 1, true, false, 8_900L, 9_400L, 10_800L, 11_600L),
                BeverageDeliveryItemDto("bev-coca-2l", "Coca-Cola Sabor Original 2 L", "Botella 2 L", 2000, 2100, 2, false, false, 1_350L, 1_450L, 1_750L, 1_950L),
                BeverageDeliveryItemDto("bev-sprite-2l", "Sprite / Ginger Ale 2 L", "Botella 2 L", 2000, 2100, 1, false, false, 1_300L, 1_400L, 1_650L, 1_850L),
                BeverageDeliveryItemDto("bev-hielo-5k", "Bolsa de Hielo Cristalino 5 kg", "Bolsa 5 kg", 0, 5000, 1, false, true, 1_000L, 1_100L, 1_500L, 1_700L),
            )
      }

  private fun buildCityBeverageZones(city: BoliviaCityCode): List<BeverageZoneProfileDto> =
      when (city) {
        BoliviaCityCode.SCZ ->
            listOf(
                BeverageZoneProfileDto(
                    zoneId = "EQUIPETROL_NORTE",
                    zoneNameEs = "Equipetrol · Sirari · Av. Beni",
                    areaBadgeEs = "2do–4to Anillo",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Equipetrol / Las Brisas",
                    superDistanceKmLabelEs = "0,9 km",
                    yangoMotoFromSuperFeeMinor = 900L,
                    yangoAutoFromSuperFeeMinor = 1_500L,
                    zonalDirectStoreNameEs = "Bodega & Bebidas Equipetrol Norte SRL",
                    zonalDirectWhatsappDisplay = "+591 773-84120 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,1 km",
                    zonalMotoPropiaFeeMinor = 800L,
                    zonalFreeDeliveryThresholdMinor = 22_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks Zona Norte",
                    pyaMarketDistanceKmLabelEs = "1,8 km",
                    pyaMarketInPolygon = true,
                    pyaMarketDeliveryFeeMinor = 1_400L,
                    pyaMarketServiceFeeMinor = 550L,
                    pyaMarketLocationPenaltyEs = "Tiene cobertura rápida en anillo céntrico, pero suma +18% de catálogo y tarifa de servicio frente a tu sucursal cercana.",
                    appLicoreriaExamplesEs = "Wow Drinks / Delicor / Licor House en App",
                    appLicoreriaDistanceKmLabelEs = "2,6 km",
                    appLicoreriaDeliveryFeeMinor = 1_600L,
                    appLicoreriaServiceFeeMinor = 650L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "URUBO_COLINAS",
                    zoneNameEs = "Urubó · Colinas del Urubó",
                    areaBadgeEs = "Cruce Puente Foianini",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Urubó Plaza",
                    superDistanceKmLabelEs = "1,6 km",
                    yangoMotoFromSuperFeeMinor = 1_200L,
                    yangoAutoFromSuperFeeMinor = 1_900L,
                    zonalDirectStoreNameEs = "Urubó Drinks & Bodega Directa SRL",
                    zonalDirectWhatsappDisplay = "+591 763-91240 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,4 km",
                    zonalMotoPropiaFeeMinor = 1_000L,
                    zonalFreeDeliveryThresholdMinor = 25_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks (Fuera de polígono óptimo)",
                    pyaMarketDistanceKmLabelEs = "7,4 km",
                    pyaMarketInPolygon = false,
                    pyaMarketDeliveryFeeMinor = 2_600L,
                    pyaMarketServiceFeeMinor = 850L,
                    pyaMarketLocationPenaltyEs = "Penalización fuerte por cruce de puente y distancia (7,4 km) en apps, cuando Hipermaxi Urubó y la distribuidora local están a menos de 1,6 km.",
                    appLicoreriaExamplesEs = "Wow Drinks / Delicor (despacho desde ciudad)",
                    appLicoreriaDistanceKmLabelEs = "8,1 km",
                    appLicoreriaDeliveryFeeMinor = 2_800L,
                    appLicoreriaServiceFeeMinor = 900L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "ZONA_SUR_SANTOS_DUMONT",
                    zoneNameEs = "Zona Sur · Santos Dumont · Doble Vía",
                    areaBadgeEs = "4to–6to Anillo Sur",
                    nearestSuperMerchantId = "fidalga",
                    nearestSuperBranchEs = "Fidalga / Hipermaxi Doble Vía",
                    superDistanceKmLabelEs = "1,4 km",
                    yangoMotoFromSuperFeeMinor = 1_000L,
                    yangoAutoFromSuperFeeMinor = 1_700L,
                    zonalDirectStoreNameEs = "Distribuidora Sur Bebidas Directo SRL",
                    zonalDirectWhatsappDisplay = "+591 770-33490 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,3 km",
                    zonalMotoPropiaFeeMinor = 900L,
                    zonalFreeDeliveryThresholdMinor = 22_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks (Despacho lejano)",
                    pyaMarketDistanceKmLabelEs = "5,6 km",
                    pyaMarketInPolygon = true,
                    pyaMarketDeliveryFeeMinor = 2_100L,
                    pyaMarketServiceFeeMinor = 700L,
                    pyaMarketLocationPenaltyEs = "La dark-store queda a 5,6 km y encarece el envío; pedir desde la sucursal de tu zona evita el flete largo y el sobreprecio.",
                    appLicoreriaExamplesEs = "Licorerías Zona Centro / Sur en App",
                    appLicoreriaDistanceKmLabelEs = "6,0 km",
                    appLicoreriaDeliveryFeeMinor = 2_300L,
                    appLicoreriaServiceFeeMinor = 750L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "OCTAVO_ANILLO_BANZER",
                    zoneNameEs = "Norte 7mo–8vo Anillo · Remanso",
                    areaBadgeEs = "Av. Banzer Norte",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Banzer 8vo Anillo",
                    superDistanceKmLabelEs = "1,5 km",
                    yangoMotoFromSuperFeeMinor = 1_100L,
                    yangoAutoFromSuperFeeMinor = 1_800L,
                    zonalDirectStoreNameEs = "Bodega Norte Remanso Directo SRL",
                    zonalDirectWhatsappDisplay = "+591 760-88510 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,2 km",
                    zonalMotoPropiaFeeMinor = 900L,
                    zonalFreeDeliveryThresholdMinor = 22_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks (Polígono extendido)",
                    pyaMarketDistanceKmLabelEs = "6,8 km",
                    pyaMarketInPolygon = false,
                    pyaMarketDeliveryFeeMinor = 2_500L,
                    pyaMarketServiceFeeMinor = 800L,
                    pyaMarketLocationPenaltyEs = "Fuera del anillo central de Market-Drinks (6,8 km); tu sucursal Banzer 8vo Anillo está a 1,5 km con precio de góndola.",
                    appLicoreriaExamplesEs = "Wow Drinks / Licor House Norte en App",
                    appLicoreriaDistanceKmLabelEs = "6,4 km",
                    appLicoreriaDeliveryFeeMinor = 2_400L,
                    appLicoreriaServiceFeeMinor = 800L,
                ),
            )
        BoliviaCityCode.LPZ ->
            listOf(
                BeverageZoneProfileDto(
                    zoneId = "CALACOTO_SAN_MIGUEL",
                    zoneNameEs = "Calacoto · San Miguel · Calle 21",
                    areaBadgeEs = "Zona Sur Central",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Calacoto",
                    superDistanceKmLabelEs = "0,8 km",
                    yangoMotoFromSuperFeeMinor = 900L,
                    yangoAutoFromSuperFeeMinor = 1_500L,
                    zonalDirectStoreNameEs = "Bodega Sur Calacoto Directo SRL",
                    zonalDirectWhatsappDisplay = "+591 715-66420 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,0 km",
                    zonalMotoPropiaFeeMinor = 800L,
                    zonalFreeDeliveryThresholdMinor = 22_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks Zona Sur",
                    pyaMarketDistanceKmLabelEs = "1,9 km",
                    pyaMarketInPolygon = true,
                    pyaMarketDeliveryFeeMinor = 1_400L,
                    pyaMarketServiceFeeMinor = 550L,
                    pyaMarketLocationPenaltyEs = "Cobertura rápida en Calacoto, pero el catálogo de app suma +18% a +25% por botella.",
                    appLicoreriaExamplesEs = "Liquor Market / Licorerías Zona Sur en App",
                    appLicoreriaDistanceKmLabelEs = "2,3 km",
                    appLicoreriaDeliveryFeeMinor = 1_600L,
                    appLicoreriaServiceFeeMinor = 650L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "ACHUMANI_IRPAVI",
                    zoneNameEs = "Achumani Alto · Irpavi · Bolognia",
                    areaBadgeEs = "Ladera / Pendiente Sur",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Achumani",
                    superDistanceKmLabelEs = "1,4 km",
                    yangoMotoFromSuperFeeMinor = 1_200L,
                    yangoAutoFromSuperFeeMinor = 1_900L,
                    zonalDirectStoreNameEs = "Achumani Drinks & Bodega Directa SRL",
                    zonalDirectWhatsappDisplay = "+591 715-79230 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,3 km",
                    zonalMotoPropiaFeeMinor = 1_000L,
                    zonalFreeDeliveryThresholdMinor = 24_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks (Recargo pendiente/distancia)",
                    pyaMarketDistanceKmLabelEs = "6,4 km",
                    pyaMarketInPolygon = false,
                    pyaMarketDeliveryFeeMinor = 2_400L,
                    pyaMarketServiceFeeMinor = 800L,
                    pyaMarketLocationPenaltyEs = "Subir desde Calacoto/Centro (6,4 km) dispara el envío en apps; Hipermaxi Achumani y la distribuidora zonal están a 1,4 km.",
                    appLicoreriaExamplesEs = "Liquor Market Calacoto en App",
                    appLicoreriaDistanceKmLabelEs = "6,8 km",
                    appLicoreriaDeliveryFeeMinor = 2_600L,
                    appLicoreriaServiceFeeMinor = 850L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "SOPOCACHI_ARCE",
                    zoneNameEs = "Sopocachi · Av. Arce · Prado",
                    areaBadgeEs = "Centro / Sopocachi",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Av. Arce / Sopocachi",
                    superDistanceKmLabelEs = "1,0 km",
                    yangoMotoFromSuperFeeMinor = 950L,
                    yangoAutoFromSuperFeeMinor = 1_600L,
                    zonalDirectStoreNameEs = "Distribuidora Sopocachi Bebidas SRL",
                    zonalDirectWhatsappDisplay = "+591 715-41980 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,1 km",
                    zonalMotoPropiaFeeMinor = 850L,
                    zonalFreeDeliveryThresholdMinor = 22_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks Centro",
                    pyaMarketDistanceKmLabelEs = "2,1 km",
                    pyaMarketInPolygon = true,
                    pyaMarketDeliveryFeeMinor = 1_500L,
                    pyaMarketServiceFeeMinor = 550L,
                    pyaMarketLocationPenaltyEs = "Cobertura activa en Sopocachi, pero la diferencia real está en el +20% de precios de catálogo.",
                    appLicoreriaExamplesEs = "Licorerías Sopocachi / Centro en App",
                    appLicoreriaDistanceKmLabelEs = "2,7 km",
                    appLicoreriaDeliveryFeeMinor = 1_700L,
                    appLicoreriaServiceFeeMinor = 650L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "MIRAFLORES_OBRAJES",
                    zoneNameEs = "Miraflores · Obrajes",
                    areaBadgeEs = "Eje Este / Bajo",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Miraflores / Obrajes",
                    superDistanceKmLabelEs = "1,3 km",
                    yangoMotoFromSuperFeeMinor = 1_050L,
                    yangoAutoFromSuperFeeMinor = 1_700L,
                    zonalDirectStoreNameEs = "Bodega Miraflores Directa SRL",
                    zonalDirectWhatsappDisplay = "+591 715-52870 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,2 km",
                    zonalMotoPropiaFeeMinor = 900L,
                    zonalFreeDeliveryThresholdMinor = 22_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks (Despacho medio)",
                    pyaMarketDistanceKmLabelEs = "4,5 km",
                    pyaMarketInPolygon = true,
                    pyaMarketDeliveryFeeMinor = 1_900L,
                    pyaMarketServiceFeeMinor = 650L,
                    pyaMarketLocationPenaltyEs = "Distancia media de 4,5 km suma envío y servicio frente a tu sucursal de Miraflores/Obrajes.",
                    appLicoreriaExamplesEs = "Licorerías Centro / Sur en App",
                    appLicoreriaDistanceKmLabelEs = "5,1 km",
                    appLicoreriaDeliveryFeeMinor = 2_100L,
                    appLicoreriaServiceFeeMinor = 700L,
                ),
            )
        BoliviaCityCode.CBBA ->
            listOf(
                BeverageZoneProfileDto(
                    zoneId = "CALA_CALA_RECOLETA",
                    zoneNameEs = "Cala Cala · Recoleta · Av. América",
                    areaBadgeEs = "Zona Norte Central",
                    nearestSuperMerchantId = "icnorte",
                    nearestSuperBranchEs = "IC Norte / Hipermaxi América",
                    superDistanceKmLabelEs = "0,9 km",
                    yangoMotoFromSuperFeeMinor = 850L,
                    yangoAutoFromSuperFeeMinor = 1_450L,
                    zonalDirectStoreNameEs = "Distribuidora Cala Cala Drinks SRL",
                    zonalDirectWhatsappDisplay = "+591 722-54180 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,0 km",
                    zonalMotoPropiaFeeMinor = 750L,
                    zonalFreeDeliveryThresholdMinor = 21_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks Cochabamba",
                    pyaMarketDistanceKmLabelEs = "1,7 km",
                    pyaMarketInPolygon = true,
                    pyaMarketDeliveryFeeMinor = 1_300L,
                    pyaMarketServiceFeeMinor = 500L,
                    pyaMarketLocationPenaltyEs = "Zona cubierta por Market-Drinks, pero el catálogo de app infla cada botella y six-pack en +18% a +24%.",
                    appLicoreriaExamplesEs = "Licorerías Zona Norte / Recoleta en App",
                    appLicoreriaDistanceKmLabelEs = "2,4 km",
                    appLicoreriaDeliveryFeeMinor = 1_500L,
                    appLicoreriaServiceFeeMinor = 600L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "TIQUIPAYA_OESTE",
                    zoneNameEs = "Tiquipaya · Av. Ecológica",
                    areaBadgeEs = "Radio Interurbano Oeste",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Juan de la Rosa / Oeste",
                    superDistanceKmLabelEs = "2,1 km",
                    yangoMotoFromSuperFeeMinor = 1_200L,
                    yangoAutoFromSuperFeeMinor = 1_900L,
                    zonalDirectStoreNameEs = "Tiquipaya Bebidas Directo SRL",
                    zonalDirectWhatsappDisplay = "+591 722-81930 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,5 km",
                    zonalMotoPropiaFeeMinor = 950L,
                    zonalFreeDeliveryThresholdMinor = 23_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks (Fuera de polígono)",
                    pyaMarketDistanceKmLabelEs = "7,1 km",
                    pyaMarketInPolygon = false,
                    pyaMarketDeliveryFeeMinor = 2_500L,
                    pyaMarketServiceFeeMinor = 800L,
                    pyaMarketLocationPenaltyEs = "Penalización interurbana en Tiquipaya (7,1 km desde dark-store céntrica); la distribuidora zonal y sucursal oeste ahorran envío y margen.",
                    appLicoreriaExamplesEs = "Licorerías Centro / América en App",
                    appLicoreriaDistanceKmLabelEs = "7,6 km",
                    appLicoreriaDeliveryFeeMinor = 2_700L,
                    appLicoreriaServiceFeeMinor = 850L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "EL_PRADO_CENTRO",
                    zoneNameEs = "El Prado · Av. Heroínas",
                    areaBadgeEs = "Eje Central",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi El Prado",
                    superDistanceKmLabelEs = "0,8 km",
                    yangoMotoFromSuperFeeMinor = 850L,
                    yangoAutoFromSuperFeeMinor = 1_450L,
                    zonalDirectStoreNameEs = "Bodega El Prado Directa SRL",
                    zonalDirectWhatsappDisplay = "+591 722-41900 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,0 km",
                    zonalMotoPropiaFeeMinor = 750L,
                    zonalFreeDeliveryThresholdMinor = 21_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks Centro",
                    pyaMarketDistanceKmLabelEs = "1,9 km",
                    pyaMarketInPolygon = true,
                    pyaMarketDeliveryFeeMinor = 1_300L,
                    pyaMarketServiceFeeMinor = 500L,
                    pyaMarketLocationPenaltyEs = "Envío corto en centro, pero pagar catálogo de dark-store cuesta mucho más que góndola + Yango.",
                    appLicoreriaExamplesEs = "Licorerías El Prado en App",
                    appLicoreriaDistanceKmLabelEs = "2,3 km",
                    appLicoreriaDeliveryFeeMinor = 1_500L,
                    appLicoreriaServiceFeeMinor = 600L,
                ),
                BeverageZoneProfileDto(
                    zoneId = "SACABA_QUINTANILLA",
                    zoneNameEs = "Quintanilla · Ruta a Sacaba",
                    areaBadgeEs = "Eje Este",
                    nearestSuperMerchantId = "hipermaxi",
                    nearestSuperBranchEs = "Hipermaxi Sacaba / Villazón",
                    superDistanceKmLabelEs = "1,7 km",
                    yangoMotoFromSuperFeeMinor = 1_150L,
                    yangoAutoFromSuperFeeMinor = 1_850L,
                    zonalDirectStoreNameEs = "Distribuidora Quintanilla Bebidas SRL",
                    zonalDirectWhatsappDisplay = "+591 722-90340 · Verificada 24h",
                    zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                    zonalDirectNit = "1028814027",
                    zonalDirectDistanceKmLabelEs = "1,4 km",
                    zonalMotoPropiaFeeMinor = 900L,
                    zonalFreeDeliveryThresholdMinor = 22_000L,
                    pyaMarketDarkStoreLabelEs = "PedidosYa Market-Drinks (Radio extendido)",
                    pyaMarketDistanceKmLabelEs = "6,9 km",
                    pyaMarketInPolygon = false,
                    pyaMarketDeliveryFeeMinor = 2_400L,
                    pyaMarketServiceFeeMinor = 800L,
                    pyaMarketLocationPenaltyEs = "Dark-store alejada 6,9 km por Av. Villazón; sucursal Sacaba y distribuidora local reducen drásticamente el flete.",
                    appLicoreriaExamplesEs = "Licorerías Zona Norte en App",
                    appLicoreriaDistanceKmLabelEs = "7,2 km",
                    appLicoreriaDeliveryFeeMinor = 2_600L,
                    appLicoreriaServiceFeeMinor = 850L,
                ),
            )
        else -> {
          val cName = cityDisplayEs(city)
          listOf(
              BeverageZoneProfileDto(
                  zoneId = "CENTRO",
                  zoneNameEs = "Zona Central $cName",
                  areaBadgeEs = "Casco Central",
                  nearestSuperMerchantId = "hipermaxi",
                  nearestSuperBranchEs = "Supermercado Central $cName",
                  superDistanceKmLabelEs = "1,0 km",
                  yangoMotoFromSuperFeeMinor = 900L,
                  yangoAutoFromSuperFeeMinor = 1_500L,
                  zonalDirectStoreNameEs = "Distribuidora Central Bebidas $cName SRL",
                  zonalDirectWhatsappDisplay = "+591 710-44200 · Verificada 24h",
                  zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                  zonalDirectNit = "1028814027",
                  zonalDirectDistanceKmLabelEs = "1,1 km",
                  zonalMotoPropiaFeeMinor = 800L,
                  zonalFreeDeliveryThresholdMinor = 22_000L,
                  pyaMarketDarkStoreLabelEs = "PedidosYa Market / Tiendas $cName",
                  pyaMarketDistanceKmLabelEs = "2,4 km",
                  pyaMarketInPolygon = true,
                  pyaMarketDeliveryFeeMinor = 1_500L,
                  pyaMarketServiceFeeMinor = 550L,
                  pyaMarketLocationPenaltyEs = "En zona central el envío es corto pero el catálogo de app suma +18% a +24% en bebidas.",
                  appLicoreriaExamplesEs = "Licorerías locales en App $cName",
                  appLicoreriaDistanceKmLabelEs = "2,9 km",
                  appLicoreriaDeliveryFeeMinor = 1_700L,
                  appLicoreriaServiceFeeMinor = 650L,
              ),
              BeverageZoneProfileDto(
                  zoneId = "RESIDENCIAL_MEDIA",
                  zoneNameEs = "Zona Residencial $cName",
                  areaBadgeEs = "Radio Medio",
                  nearestSuperMerchantId = "hipermaxi",
                  nearestSuperBranchEs = "Supermercado Sucursal Norte $cName",
                  superDistanceKmLabelEs = "1,5 km",
                  yangoMotoFromSuperFeeMinor = 1_050L,
                  yangoAutoFromSuperFeeMinor = 1_700L,
                  zonalDirectStoreNameEs = "Bodega Residencial $cName SRL",
                  zonalDirectWhatsappDisplay = "+591 710-55810 · Verificada 24h",
                  zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                  zonalDirectNit = "1028814027",
                  zonalDirectDistanceKmLabelEs = "1,3 km",
                  zonalMotoPropiaFeeMinor = 900L,
                  zonalFreeDeliveryThresholdMinor = 22_000L,
                  pyaMarketDarkStoreLabelEs = "PedidosYa Market (Despacho medio)",
                  pyaMarketDistanceKmLabelEs = "4,8 km",
                  pyaMarketInPolygon = true,
                  pyaMarketDeliveryFeeMinor = 2_000L,
                  pyaMarketServiceFeeMinor = 650L,
                  pyaMarketLocationPenaltyEs = "La distancia desde el centro encarece el flete en apps frente a tu distribuidora zonal.",
                  appLicoreriaExamplesEs = "Licorerías Centro en App",
                  appLicoreriaDistanceKmLabelEs = "5,2 km",
                  appLicoreriaDeliveryFeeMinor = 2_200L,
                  appLicoreriaServiceFeeMinor = 700L,
              ),
              BeverageZoneProfileDto(
                  zoneId = "ANILLO_EXTERIOR",
                  zoneNameEs = "Zona Periférica / Exterior $cName",
                  areaBadgeEs = "Radio Extendido",
                  nearestSuperMerchantId = "hipermaxi",
                  nearestSuperBranchEs = "Sucursal Periférica $cName",
                  superDistanceKmLabelEs = "1,9 km",
                  yangoMotoFromSuperFeeMinor = 1_200L,
                  yangoAutoFromSuperFeeMinor = 1_900L,
                  zonalDirectStoreNameEs = "Bodega Zonal 24h $cName SRL",
                  zonalDirectWhatsappDisplay = "+591 710-77290 · Verificada 24h",
                  zonalDirectLegalTitular = "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
                  zonalDirectNit = "1028814027",
                  zonalDirectDistanceKmLabelEs = "1,5 km",
                  zonalMotoPropiaFeeMinor = 1_000L,
                  zonalFreeDeliveryThresholdMinor = 24_000L,
                  pyaMarketDarkStoreLabelEs = "PedidosYa Market (Sin cobertura óptima)",
                  pyaMarketDistanceKmLabelEs = "6,7 km",
                  pyaMarketInPolygon = false,
                  pyaMarketDeliveryFeeMinor = 2_500L,
                  pyaMarketServiceFeeMinor = 800L,
                  pyaMarketLocationPenaltyEs = "Fuera del polígono céntrico de apps (6,7 km); la bodega zonal directa evita recargos de distancia y menú.",
                  appLicoreriaExamplesEs = "Licorerías en App (flete largo)",
                  appLicoreriaDistanceKmLabelEs = "7,1 km",
                  appLicoreriaDeliveryFeeMinor = 2_700L,
                  appLicoreriaServiceFeeMinor = 850L,
              ),
          )
        }
      }

  private fun cityDisplayEs(city: BoliviaCityCode): String =
      when (city) {
        BoliviaCityCode.SCZ -> "Santa Cruz"
        BoliviaCityCode.LPZ -> "La Paz"
        BoliviaCityCode.CBBA -> "Cochabamba"
        BoliviaCityCode.TJA -> "Tarija"
        BoliviaCityCode.CHQ -> "Sucre"
        BoliviaCityCode.ORU -> "Oruro"
        BoliviaCityCode.PTS -> "Potosí"
        BoliviaCityCode.BEN -> "Trinidad"
        BoliviaCityCode.PND -> "Cobija"
      }
}
