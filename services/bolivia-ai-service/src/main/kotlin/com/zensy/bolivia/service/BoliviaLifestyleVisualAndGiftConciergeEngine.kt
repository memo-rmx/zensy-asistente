package com.zensy.bolivia.service

import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.BoliviaCityCode
import java.math.BigDecimal
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.serialization.Serializable

// ============================================================================
// Zensy IA Bolivia — Lifestyle, Visual Matching & Secret Santa Concierge Engine
// Stores: Casaideas · Cosmet · Multicenter · Dismac (Polite Live JSON/GraphQL + Verified Curated)
// Flows:
//   1. PERFUME_SOMMELIER   ("Foto / nombre -> perfumes exactos y parecidos en Cosmet y Dismac")
//   2. ROOM_DECOR_MATCHER  ("Foto / descripción de sala -> poltronas, sillas y deco en Casaideas, Multicenter y Dismac")
//   3. SECRET_SANTA_GIFT   ("Amigo secreto / regalo con gustos + presupuesto exacto Bs XX")
// Zero-Scraping Politeness Rule:
//   - NEVER scrape heavy HTML pages.
//   - Use ONLY lightweight JSON APIs: Cosmet AJAX suggest, Multicenter VTEX JSON, Casaideas AWS API, Dismac GraphQL
//     (30m cache, <= 6 req/min, 10m circuit breaker, 512 KB cap).
// ============================================================================

@Serializable
data class LifestyleStoreOfferDto(
    val offerId: String,
    val merchantId: String, // casaideas | cosmet | multicenter | dismac
    val merchantDisplayName: String,
    val titleEs: String,
    val categoryLabelEs: String,
    val priceMinor: Long,
    val deliveryFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val matchReasonEs: String,
    val attributesBadgeEs: String,
    val dataSourceBadgeEs: String,
    val officialUrl: String,
    val installmentsNoteEs: String = "",
    val normalizedUnitLabelEs: String = "",
)

@Serializable
data class GiftComboProposalDto(
    val comboId: String,
    val optionLabelEs: String,
    val titleEs: String,
    val whyItFitsEs: String,
    val items: List<LifestyleStoreOfferDto>,
    val totalPriceMinor: Long,
    val budgetTargetMinor: Long,
    val remainingBudgetMinor: Long,
    val withinBudget: Boolean,
)

@Serializable
data class LifestyleConciergePlanDto(
    val mode: String, // PERFUME_SOMMELIER | ROOM_DECOR_MATCHER | SECRET_SANTA_GIFT
    val city: BoliviaCityCode,
    val headlineEs: String,
    val visualOrProfileDiagnosisEs: String,
    val detectedTagsEs: List<String>,
    val storesConsultedEs: List<String>,
    val budgetTargetMinor: Long? = null,
    val recommendations: List<LifestyleStoreOfferDto>,
    val giftCombos: List<GiftComboProposalDto> = emptyList(),
    val hasUploadedPhoto: Boolean = false,
    val engineUsed: String,
)

data class LifestyleVisionAnalysis(
    val kind: String, // PERFUME_SOMMELIER | ROOM_DECOR_MATCHER | SECRET_SANTA_GIFT | GROCERY_OR_RX_LIST
    val detectedSubjectEs: String = "",
    val detectedBrandEs: String = "",
    val detectedProductNameEs: String = "",
    val similarSearchQueriesEs: List<String> = emptyList(),
    val tailoredDesignRationaleEs: String = "",
    val olfactoryFamily: String = "", // CITRICO_AMADERADO | AMADERADO_ESPECIADO | FLORAL_LUMINOSO | GOURMAND_ORIENTAL | ACUATICO_FRESCO
    val olfactoryNotesEs: List<String> = emptyList(),
    val roomStyle: String = "", // NORDICO_CALIDO | MODERNO_MINIMALISTA | INDUSTRIAL_CONTEMPORANEO | CLASICO_ACOGEDOR
    val roomPaletteEs: List<String> = emptyList(),
    val furnitureFocus: String = "", // SILLAS_SALA | COMEDOR | ESCRITORIO | ILUMINACION_TEXTIL
    val giftInterests: List<String> = emptyList(),
    val genderOrVibe: String = "UNISEX", // MASCULINO | FEMENINO | UNISEX
    val budgetBob: Long? = null,
    val engineUsed: String = "deterministic-lifestyle-matcher",
)

sealed interface LifestyleRoutingOutcome {
  data object DelegateToGroceryOrRxPhotoBasket : LifestyleRoutingOutcome
  data object DelegateToHomeRepairPhotoDiagnosis : LifestyleRoutingOutcome
  data class Handled(
      val plan: LifestyleConciergePlanDto,
      val analysis: LifestyleVisionAnalysis,
  ) : LifestyleRoutingOutcome
}

private data class CuratedLifestyleItem(
    val id: String,
    val merchantId: String,
    val merchantDisplayName: String,
    val titleEs: String,
    val categoryLabelEs: String,
    val vertical: String, // PERFUME | ROOM_CHAIR | ROOM_DECOR | GIFT_GENERAL
    val priceMinor: Long,
    val attributesBadgeEs: String,
    val olfactoryFamily: String = "",
    val genderOrVibe: String = "UNISEX",
    val roomStyles: Set<String> = emptySet(),
    val colorTags: Set<String> = emptySet(),
    val giftTags: Set<String> = emptySet(),
    val matchPitchEs: String,
    val officialUrl: String,
    val usdRefPrice: String? = null,
)

class BoliviaLifestyleVisualAndGiftConciergeEngine(
    private val multiMarketComparator: PoliteBoliviaMultiMarketComparator,
    private val aiBrain: OpenAiAndClaudeShoppingBrainAdapter,
    private val b2bCatalogProvider: (BoliviaCityCode, String, Set<String>) -> List<B2bPartnerCatalogSkuDto> = { _, _, _ -> emptyList() },
) {
  companion object {
    private val DELIVERY_FEE_BY_STORE_MINOR =
        mapOf(
            "casaideas" to 1_800L,
            "cosmet" to 1_500L,
            "multicenter" to 2_500L,
            "dismac" to 2_000L,
        )

    private val OFFICIAL_URLS =
        mapOf(
            "casaideas" to "https://www.casaideas.com.bo",
            "cosmet" to "https://www.cosmet.com.bo",
            "multicenter" to "https://www.multicenter.com",
            "dismac" to "https://www.dismac.com.bo",
        )

    private val STORE_BADGES =
        mapOf(
            "casaideas" to "Referencia catálogo Casaideas Bolivia",
            "cosmet" to "Referencia catálogo Cosmet Bolivia",
            "multicenter" to "Referencia catálogo Multicenter Bolivia",
            "dismac" to "Referencia catálogo Dismac Bolivia",
        )

    private val CURATED_CATALOG: List<CuratedLifestyleItem> =
        listOf(
            // =========================================================================
            // COSMET BOLIVIA (Perfumería original, skincare y estuches de regalo)
            // =========================================================================
            CuratedLifestyleItem(
                id = "csm-bleu-chanel",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Chanel Bleu de Chanel EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 178_704L,
                attributesBadgeEs = "Cítrico amaderado aromático · EDP 100 ml",
                olfactoryFamily = "CITRICO_AMADERADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "lujo", "elegante", "oficina", "noche"),
                matchPitchEs = "Clásico versátil de pomelo, incienso y sándalo con estela pulcra para oficina o noche.",
                officialUrl = "https://www.cosmet.com.bo/bleu-chanel-191ch21.html",
                usdRefPrice = "153.00",
            ),
            CuratedLifestyleItem(
                id = "csm-acqua-di-gio",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Giorgio Armani Acqua di Giò Profondo EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 158_000L,
                attributesBadgeEs = "Acuático mineral fresco · EDP 100 ml",
                olfactoryFamily = "ACUATICO_FRESCO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "fresco", "lujo", "elegante", "diario"),
                matchPitchEs = "Notas marinas minerales, mandarina verde y pachulí limpio; frescura elegante de alta duración.",
                officialUrl = "https://www.cosmet.com.bo/acqua-di-gio-profondo-103g51.html",
            ),
            CuratedLifestyleItem(
                id = "csm-versace-ph",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Versace Pour Homme EDT 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 64_000L,
                attributesBadgeEs = "Cítrico amaderado fresco · EDT 100 ml",
                olfactoryFamily = "CITRICO_AMADERADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "elegante", "fresco", "oficina"),
                matchPitchEs = "Misma salida limpia de bergamota y limón con fondo amaderado suave, ideal para diario y clima cálido.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-ab-blue",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Antonio Banderas Blue Seduction EDT 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 24_500L,
                attributesBadgeEs = "Cítrico acuático fresco · EDT 100 ml",
                olfactoryFamily = "CITRICO_AMADERADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "fresco", "economico", "diario"),
                matchPitchEs = "Alternativa accesible con frescura cítrica y menta limpia, excelente relación precio-calidad para uso diario.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-mb-spirit",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Montblanc Legend Spirit EDT 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 59_000L,
                attributesBadgeEs = "Cítrico aromático blanco · EDT 100 ml",
                olfactoryFamily = "ACUATICO_FRESCO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "fresco", "elegante", "minimalista"),
                matchPitchEs = "Perfil fresco, limpio y pulcro con pomelo, lavanda y maderas blancas; muy fácil de gustar en oficina.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-dg-lightblue",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Dolce & Gabbana Light Blue Pour Femme EDT 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 72_000L,
                attributesBadgeEs = "Cítrico floral fresco · EDT 100 ml",
                olfactoryFamily = "CITRICO_AMADERADO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "fresco", "elegante", "verano"),
                matchPitchEs = "Limón siciliano, manzana verde y cedro suave: el clásico fresco luminoso que rinde todo el día.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-dior-sauvage",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Dior Sauvage Elixir / EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 168_000L,
                attributesBadgeEs = "Amaderado especiado ambroxan · EDP / Elixir",
                olfactoryFamily = "AMADERADO_ESPECIADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "lujo", "elegante", "noche"),
                matchPitchEs = "Referente intenso de bergamota, pimienta y ambroxan con fijación larga para todo tipo de ocasión.",
                officialUrl = "https://www.cosmet.com.bo/sauvage-elixir-d33d207.html",
            ),
            CuratedLifestyleItem(
                id = "csm-1million-royal",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Rabanne 1 Million Royal Parfum 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 149_000L,
                attributesBadgeEs = "Amaderado especiado cardamomo · Parfum 100 ml",
                olfactoryFamily = "AMADERADO_ESPECIADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "lujo", "noche", "especiado"),
                matchPitchEs = "Cardamomo, lavanda y cedro cálido con gran proyección nocturna disponible en Cosmet.",
                officialUrl = "https://www.cosmet.com.bo/1-million-royal-222p20.html",
            ),
            CuratedLifestyleItem(
                id = "csm-ysl-y-parfum",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Yves Saint Laurent Y Le Parfum 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 165_000L,
                attributesBadgeEs = "Aromático amaderado intenso · Le Parfum 100 ml",
                olfactoryFamily = "AMADERADO_ESPECIADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "lujo", "elegante", "oficina", "noche"),
                matchPitchEs = "Manzana crujiente, salvia, lavanda y cedro oscuro; balance moderno entre frescura y presencia.",
                officialUrl = "https://www.cosmet.com.bo/y-le-parfum-105ysl36.html",
            ),
            CuratedLifestyleItem(
                id = "csm-mb-explorer",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Montblanc Explorer Platinum EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 109_000L,
                attributesBadgeEs = "Cítrico amaderado versátil · EDP 100 ml",
                olfactoryFamily = "AMADERADO_ESPECIADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "elegante", "oficina", "noche"),
                matchPitchEs = "Comparte la vibra bergamota-maderas-ambroxan de los grandes perfumes masculinos a casi la mitad del precio.",
                officialUrl = "https://www.cosmet.com.bo/explorer-platinum-mo219mo27.html",
            ),
            CuratedLifestyleItem(
                id = "csm-mb-explorer-blue",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Montblanc Explorer Ultra Blue EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 104_000L,
                attributesBadgeEs = "Cítrico marino fresco · EDP 100 ml",
                olfactoryFamily = "ACUATICO_FRESCO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "fresco", "diario", "oficina"),
                matchPitchEs = "Bergamota italiana, acordes marinos y maderas limpias; ideal para clima cálido boliviano.",
                officialUrl = "https://www.cosmet.com.bo/explorer-ultra-blue-m0219m023.html",
            ),
            CuratedLifestyleItem(
                id = "csm-rabanne-invictus",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Rabanne Invictus Parfum 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 126_000L,
                attributesBadgeEs = "Fresco acuático amaderado · Parfum 100 ml",
                olfactoryFamily = "ACUATICO_FRESCO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "deporte", "fresco"),
                matchPitchEs = "Notas marinas vigorizantes con lavanda y sándalo: gran estela y frescura moderna.",
                officialUrl = "https://www.cosmet.com.bo/invictus-parfum-222p43.html",
            ),
            CuratedLifestyleItem(
                id = "csm-benetton-black",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Benetton Colors Man Black EDT 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 22_500L,
                attributesBadgeEs = "Amaderado especiado · EDT 100 ml",
                olfactoryFamily = "AMADERADO_ESPECIADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "economico", "elegante"),
                matchPitchEs = "Opción sobria y accesible con pimienta negra, ámbar y maderas secas, perfecta para presupuesto moderado.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-lancome-lveb",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Lancome La Vie Est Belle L'Elixir EDP 75 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 154_000L,
                attributesBadgeEs = "Floral dulce iris y frambuesa · EDP 75 ml",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "lujo", "floral", "dulce"),
                matchPitchEs = "Iris luminoso, violeta y fondo aterciopelado con excelente duración en piel.",
                officialUrl = "https://www.cosmet.com.bo/la-vie-est-belle-l-elixir-l102l2.html",
            ),
            CuratedLifestyleItem(
                id = "csm-ysl-libre",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Yves Saint Laurent Libre EDP 90 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 162_000L,
                attributesBadgeEs = "Floral aromático lavanda y vainilla · EDP 90 ml",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "lujo", "elegante", "floral"),
                matchPitchEs = "Flor de azahar, lavanda francesa y vainilla elegante: sofisticado tanto para oficina como para cenas.",
                officialUrl = "https://www.cosmet.com.bo/libre-105ysl27.html",
            ),
            CuratedLifestyleItem(
                id = "csm-olympea-solar",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Rabanne Olympéa Solar EDP Intense 80 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 142_000L,
                attributesBadgeEs = "Floral cítrico solar · EDP Intense 80 ml",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "floral", "lujo", "verano"),
                matchPitchEs = "Flor de tiaré, mandarina brillante y benjuí cálido: floral radiante de gran duración.",
                officialUrl = "https://www.cosmet.com.bo/olympea-solar-222p35.html",
            ),
            CuratedLifestyleItem(
                id = "csm-ch-212-heroes",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Carolina Herrera 212 Heroes For Her EDP 80 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 134_000L,
                attributesBadgeEs = "Floral frutal jazmín y mandarina · EDP 80 ml",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "floral", "moderno", "regalo"),
                matchPitchEs = "Frambuesa chispeante, jazmín y sándalo cremoso para diario con toque juvenil elegante.",
                officialUrl = "https://www.cosmet.com.bo/212-heroes-for-her-62c38.html",
            ),
            CuratedLifestyleItem(
                id = "csm-tous-loveme",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Tous LoveMe EDP 90 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 56_000L,
                attributesBadgeEs = "Floral frutal luminoso · EDP 90 ml",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "floral", "regalo", "elegante"),
                matchPitchEs = "Peonía, rosa y pomelo rosado sobre cedro suave; comparte el brillo floral elegante a precio intermedio.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-shakira-dance",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Shakira Dance Floral EDT 80 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 19_500L,
                attributesBadgeEs = "Floral dulce ligero · EDT 80 ml",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "floral", "economico", "regalo"),
                matchPitchEs = "Alternativa fresca y dulce con flor de azahar y vainilla ligera, muy cómoda para uso diario o regalo.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-ch-goodgirl",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Carolina Herrera Good Girl Blush Elixir 80 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 156_000L,
                attributesBadgeEs = "Gourmand ámbar vainilla y rosa · Elixir 80 ml",
                olfactoryFamily = "GOURMAND_ORIENTAL",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "dulce", "noche", "lujo"),
                matchPitchEs = "Vainilla intensa, rosa y pachulí cremoso: estela envolvente disponible en Cosmet.",
                officialUrl = "https://www.cosmet.com.bo/good-girl-blush-elixir-62c54.html",
            ),
            CuratedLifestyleItem(
                id = "csm-ch-212-vip",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Carolina Herrera 212 VIP EDP 80 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 138_000L,
                attributesBadgeEs = "Gourmand oriental vainilla y ron · EDP 80 ml",
                olfactoryFamily = "GOURMAND_ORIENTAL",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "dulce", "noche", "lujo"),
                matchPitchEs = "Maracuyá, ron suave y vainilla haba tonka: clásico dulce nocturno en Cosmet.",
                officialUrl = "https://www.cosmet.com.bo/212-vip-62c3.html",
            ),
            CuratedLifestyleItem(
                id = "csm-jpg-divine",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Jean Paul Gaultier Gaultier Divine EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 152_000L,
                attributesBadgeEs = "Gourmand floral marino merengue · EDP 100 ml",
                olfactoryFamily = "GOURMAND_ORIENTAL",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "dulce", "lujo", "noche"),
                matchPitchEs = "Azucena, merengue dulce y toque salino moderno con excelente proyección.",
                officialUrl = "https://www.cosmet.com.bo/gaultier-divine-105jpg24.html",
            ),
            CuratedLifestyleItem(
                id = "csm-ag-cloud",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Ariana Grande Cloud EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 54_000L,
                attributesBadgeEs = "Gourmand cremoso vainilla y praliné · EDP 100 ml",
                olfactoryFamily = "GOURMAND_ORIENTAL",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "dulce", "moderno"),
                matchPitchEs = "Perfil dulce, cremoso y adictivo (coco ligero, praliné y almizcle) con gran proyección a precio medio.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-kit-skincare",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Estuche Cosmet Skincare Hidratación Facial + Bruma",
                categoryLabelEs = "Skincare y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 21_000L,
                attributesBadgeEs = "Set regalo 2 pasos · Todo tipo de piel",
                giftTags = setOf("skincare", "cuidado", "belleza", "relax", "regalo"),
                matchPitchEs = "Presentación lista para regalar en Cosmet con fórmula hidratante suave apta para cualquier piel.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-set-mist",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Set Cosmet Body Mist & Crema Vainilla Ámbar",
                categoryLabelEs = "Perfumería y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 16_500L,
                attributesBadgeEs = "Estuche dúo aromático · 200 ml + crema",
                olfactoryFamily = "GOURMAND_ORIENTAL",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "aroma", "skincare", "cuidado", "dulce", "regalo"),
                matchPitchEs = "Dúo aromático cálido y elegante que calza perfecto dentro de presupuestos de amigo secreto.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-difusor-te",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Difusor Aromático Cosmet Té Blanco & Bambú 200 ml",
                categoryLabelEs = "Aromas de Hogar",
                vertical = "GIFT_GENERAL",
                priceMinor = 14_500L,
                attributesBadgeEs = "Aroma limpio de ambiente · Frasco vidrio",
                giftTags = setOf("aroma", "perfume", "hogar", "minimalista", "escritorio", "relax", "te", "regalo"),
                matchPitchEs = "Fragancia limpia de hotel boutique que transforma cualquier escritorio o sala sin ser invasiva.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-set-manos-karite",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Set Cosmet Crema de Manos Karité & Bálsamo Labial",
                categoryLabelEs = "Skincare y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 6_500L,
                attributesBadgeEs = "Dúo hidratante · Presentación regalo",
                giftTags = setOf("skincare", "cuidado", "perfume", "aroma", "practico", "regalo", "relax"),
                matchPitchEs = "Detalle práctico y cuidado con presentación lista para combinar con un aroma o estuche en Cosmet.",
                officialUrl = "https://www.cosmet.com.bo",
            ),
            CuratedLifestyleItem(
                id = "csm-bruma-floral-125",
                merchantId = "cosmet",
                merchantDisplayName = "Cosmet",
                titleEs = "Bruma Corporal Cosmet Floral Fresca 125 ml",
                categoryLabelEs = "Perfumería y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 7_500L,
                attributesBadgeEs = "Spray ligero · Notas florales frescas",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "aroma", "fresco", "skincare", "floral", "regalo"),
                matchPitchEs = "Aroma floral ligero ideal para uso diario o para armar un combo de 2 detalles en Cosmet dentro de tu presupuesto.",
                officialUrl = "https://www.cosmet.com.bo",
            ),

            // =========================================================================
            // DISMAC BOLIVIA (Perfumería original, muebles/sillas, café y audio)
            // =========================================================================
            CuratedLifestyleItem(
                id = "dsm-boucheron-quatre",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Perfume Boucheron Quatre Pour Homme EDT 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 86_900L,
                attributesBadgeEs = "Cítrico amaderado elegante · EDT 100 ml",
                olfactoryFamily = "CITRICO_AMADERADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "elegante", "lujo", "oficina"),
                matchPitchEs = "Lima fresca, hojas de violeta y madera de cedro; alternativa distinguida con respaldo directo en Dismac.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-armaf-cdni",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Perfume Armaf Club de Nuit Intense EDT 105 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 42_900L,
                attributesBadgeEs = "Cítrico amaderado ahumado · EDT 105 ml",
                olfactoryFamily = "CITRICO_AMADERADO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "amaderado", "oficina", "noche"),
                matchPitchEs = "Famoso perfil cítrico-amaderado de alta duración y excelente precio frente a casas de nicho.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-lattafa-khamrah",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Perfume Lattafa Khamrah EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 38_900L,
                attributesBadgeEs = "Gourmand ámbar especiado · EDP 100 ml",
                olfactoryFamily = "GOURMAND_ORIENTAL",
                genderOrVibe = "UNISEX",
                giftTags = setOf("perfume", "dulce", "noche", "especiado"),
                matchPitchEs = "Canela, dátiles, praliné y vainilla cálida: uno de los aromas unisex más elogiados y duraderos.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-lattafa-yara",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Perfume Lattafa Yara EDP 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 34_900L,
                attributesBadgeEs = "Floral gourmand vainilla cremosa · EDP 100 ml",
                olfactoryFamily = "FLORAL_LUMINOSO",
                genderOrVibe = "FEMENINO",
                giftTags = setOf("perfume", "floral", "dulce", "regalo"),
                matchPitchEs = "Orquídea suave, frutas tropicales y vainilla cremosa: perfil femenino luminoso a precio muy conveniente.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-nautica-voyage",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Perfume Nautica Voyage EDT 100 ml",
                categoryLabelEs = "Perfumería",
                vertical = "PERFUME",
                priceMinor = 25_900L,
                attributesBadgeEs = "Acuático fresco manzana verde · EDT 100 ml",
                olfactoryFamily = "ACUATICO_FRESCO",
                genderOrVibe = "MASCULINO",
                giftTags = setOf("perfume", "fresco", "economico", "diario"),
                matchPitchEs = "Frescura limpia de manzana verde, hojas verdes y almizcle para todos los días sin gastar de más.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-butaca-nordica",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Butaca Acento Nórdica Tapiz Lino Beige y Madera",
                categoryLabelEs = "Sillas y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 89_900L,
                attributesBadgeEs = "Tapiz lino beige · Patas madera clara",
                roomStyles = setOf("NORDICO_CALIDO", "CLASICO_ACOGEDOR", "MODERNO_MINIMALISTA"),
                colorTags = setOf("beige", "crema", "madera", "blanco", "calido", "neutro"),
                matchPitchEs = "Su tapiz lino beige y patas en madera clara suavizan el ambiente y combinan con sofás claros u oscuros.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-pack-sillas-gris",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Pack 2 Sillas Comedor/Sala Nórdicas Gris Piedra y Haya",
                categoryLabelEs = "Sillas y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 69_000L,
                attributesBadgeEs = "Set x2 · Gris piedra y madera haya",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA"),
                colorTags = setOf("gris", "blanco", "madera", "neutro", "minimalista"),
                matchPitchEs = "Pack de dos sillas ergonómicas en gris neutro que aportan balance visual sin recargar salas medianas.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-silla-escritorio",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Silla Ejecutiva Ergonómica Minimalista Gris/Negro",
                categoryLabelEs = "Sillas y Escritorio",
                vertical = "ROOM_CHAIR",
                priceMinor = 79_900L,
                attributesBadgeEs = "Malla respirable · Soporte lumbar",
                roomStyles = setOf("MODERNO_MINIMALISTA", "INDUSTRIAL_CONTEMPORANEO"),
                colorTags = setOf("negro", "gris", "oscuro", "moderno"),
                matchPitchEs = "Silueta limpia en gris y negro mate ideal para rincones de estudio integrados a una sala moderna.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-jbl-go4",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Parlante Bluetooth JBL Go 4 Compacto Resistente al Agua",
                categoryLabelEs = "Audio y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 34_900L,
                attributesBadgeEs = "Bluetooth · Resistente al agua IP67",
                giftTags = setOf("musica", "tech", "tecnologia", "viaje", "deporte", "regalo"),
                matchPitchEs = "Regalo seguro y duradero con sonido nítido JBL para escritorio, viajes o reuniones con amigos.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-cafetera-oster",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Cafetera Compacta Oster Programable 4 Tazas",
                categoryLabelEs = "Café y Hogar",
                vertical = "GIFT_GENERAL",
                priceMinor = 29_900L,
                attributesBadgeEs = "Filtro reutilizable · Diseño compacto",
                giftTags = setOf("cafe", "cocina", "hogar", "escritorio", "regalo"),
                matchPitchEs = "Ideal para amantes del café que quieren preparar varias tazas calientes sin ocupar espacio.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-jbl-tune520",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Auriculares Inalámbricos JBL Tune 520BT",
                categoryLabelEs = "Audio y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 39_900L,
                attributesBadgeEs = "Batería hasta 57 h · Plegables",
                giftTags = setOf("musica", "tech", "tecnologia", "oficina", "viaje"),
                matchPitchEs = "Excelente regalo para quienes escuchan música, podcasts o trabajan concentrados todo el día.",
                officialUrl = "https://www.dismac.com.bo",
            ),
            CuratedLifestyleItem(
                id = "dsm-philips-groom",
                merchantId = "dismac",
                merchantDisplayName = "Dismac",
                titleEs = "Kit Cuidado Personal Recortadora Philips Multigroom",
                categoryLabelEs = "Cuidado Personal",
                vertical = "GIFT_GENERAL",
                priceMinor = 23_900L,
                attributesBadgeEs = "Inalámbrica · 6 accesorios lavables",
                giftTags = setOf("cuidado", "practico", "viaje", "tech", "regalo"),
                matchPitchEs = "Útil, durable y con garantía oficial Dismac; entra cómodo en presupuestos desde Bs 240.",
                officialUrl = "https://www.dismac.com.bo",
            ),

            // =========================================================================
            // CASAIDEAS BOLIVIA (Diseño, decoración, textiles, café, lectura, regalos)
            // =========================================================================
            CuratedLifestyleItem(
                id = "cas-banqueta-tejida",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Banqueta Auxiliar Madera Clara con Asiento Tejido Natural",
                categoryLabelEs = "Asientos y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 32_900L,
                attributesBadgeEs = "Madera clara · Tejido fibra natural",
                roomStyles = setOf("NORDICO_CALIDO", "CLASICO_ACOGEDOR", "MODERNO_MINIMALISTA"),
                colorTags = setOf("madera", "beige", "natural", "calido", "blanco"),
                matchPitchEs = "Suma textura orgánica y un asiento extra liviano que armoniza al instante con pisos de madera o porcelanato claro.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-puf-terracota",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Puf Tejido Algodón Crudo / Terracota para Sala",
                categoryLabelEs = "Asientos y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 27_900L,
                attributesBadgeEs = "Algodón tejido · Asiento o reposapiés",
                roomStyles = setOf("NORDICO_CALIDO", "CLASICO_ACOGEDOR"),
                colorTags = setOf("terracota", "beige", "crudo", "calido", "gris"),
                matchPitchEs = "Aporta un punto cálido de color y comodidad sin quitar amplitud visual a tu living.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-cojines-lino",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Set 2 Cojines Lino Texturizado Beige y Verde Salvia 45x45 cm",
                categoryLabelEs = "Textil de Sala",
                vertical = "ROOM_DECOR",
                priceMinor = 15_800L,
                attributesBadgeEs = "Funda lavable · Tonos naturales",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA", "CLASICO_ACOGEDOR"),
                colorTags = setOf("beige", "verde", "salvia", "neutro", "gris", "blanco"),
                giftTags = setOf("hogar", "decoracion", "minimalista", "plantas"),
                matchPitchEs = "Une el color de las sillas nuevas con el sofá actual usando tonos neutros y un toque suave de verde salvia.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-manta-waffle",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Manta Plaid Punto Waffle Algodón Crudo 130x170 cm",
                categoryLabelEs = "Textil de Sala",
                vertical = "ROOM_DECOR",
                priceMinor = 18_900L,
                attributesBadgeEs = "Algodón respirable · Color crudo",
                roomStyles = setOf("NORDICO_CALIDO", "CLASICO_ACOGEDOR", "MODERNO_MINIMALISTA"),
                colorTags = setOf("beige", "crudo", "blanco", "calido"),
                giftTags = setOf("hogar", "relax", "lectura", "decoracion"),
                matchPitchEs = "Viste el respaldo de una butaca o sofá con textura acogedora de revista y cero recargo visual.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-lampara-ceramica",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Lámpara de Mesa Cerámica Minimalista Pantalla Lino",
                categoryLabelEs = "Iluminación",
                vertical = "ROOM_DECOR",
                priceMinor = 21_900L,
                attributesBadgeEs = "Base cerámica arena · Luz cálida",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA", "CLASICO_ACOGEDOR"),
                colorTags = setOf("beige", "blanco", "arena", "calido", "minimalista"),
                giftTags = setOf("hogar", "decoracion", "lectura", "minimalista", "escritorio"),
                matchPitchEs = "Iluminación cálida puntual que realza la madera de las sillas y hace la sala mucho más acogedora de noche.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-mesa-auxiliar",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Mesa Auxiliar Redonda Tapa Madera y Base Blanca",
                categoryLabelEs = "Mesas y Sala",
                vertical = "ROOM_DECOR",
                priceMinor = 29_900L,
                attributesBadgeEs = "Diámetro 45 cm · Liviana y firme",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA"),
                colorTags = setOf("madera", "blanco", "beige", "neutro"),
                matchPitchEs = "Complemento perfecto junto a una butaca de lectura o entre dos sillas de sala.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-cojines-boucle-arena",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Set 2 Cojines Textura Bouclé Marfil y Arena 45x45 cm",
                categoryLabelEs = "Textil de Sala",
                vertical = "ROOM_DECOR",
                priceMinor = 13_800L,
                attributesBadgeEs = "Bouclé suave · Relleno incluido",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA", "CLASICO_ACOGEDOR"),
                colorTags = setOf("beige", "marfil", "arena", "blanco", "calido"),
                giftTags = setOf("hogar", "decoracion", "minimalista"),
                matchPitchEs = "Agrega relieve táctil en tono marfil y arena que se funde con sofás claros y cortinas traslúcidas.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-alfombra-beige-plana",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Alfombra Tejido Plano Algodón Beige Natural 120x170 cm",
                categoryLabelEs = "Alfombras y Textil",
                vertical = "ROOM_DECOR",
                priceMinor = 34_900L,
                attributesBadgeEs = "Algodón tejido · 120x170 cm",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA", "CLASICO_ACOGEDOR"),
                colorTags = setOf("beige", "natural", "madera", "calido", "neutro"),
                matchPitchEs = "Enmarca la mesa de centro y delimita el espacio de estar sobre pisos de madera clara.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "mlt-lampara-pie-tripode",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Lámpara de Pie Trípode Madera Clara y Pantalla Lino 152 cm",
                categoryLabelEs = "Iluminación",
                vertical = "ROOM_DECOR",
                priceMinor = 38_500L,
                attributesBadgeEs = "Base madera roble · Luz cálida E27",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA", "CLASICO_ACOGEDOR"),
                colorTags = setOf("madera", "beige", "lino", "calido", "blanco"),
                matchPitchEs = "Aporta altura y luz ambiental cálida en la esquina del sofá sin ocupar espacio visual.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-mesa-auxiliar-roble",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Mesa Auxiliar Redonda Tapa Roble Natural y Base Negro Mate 45 cm",
                categoryLabelEs = "Mesas y Sala",
                vertical = "ROOM_DECOR",
                priceMinor = 26_500L,
                attributesBadgeEs = "Madera + metal negro · 45x52 cm",
                roomStyles = setOf("NORDICO_CALIDO", "INDUSTRIAL_CONTEMPORANEO", "MODERNO_MINIMALISTA"),
                colorTags = setOf("madera", "negro", "roble", "beige", "industrial"),
                matchPitchEs = "Se apoya fácil al costado del sofá seccional para apoyar café, libros o una lámpara de mesa.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "cas-prensa-francesa",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Prensa Francesa Borosilicato y Bambú 600 ml",
                categoryLabelEs = "Café y Mesa",
                vertical = "GIFT_GENERAL",
                priceMinor = 12_900L,
                attributesBadgeEs = "Vidrio térmico + tapa bambú · 600 ml",
                giftTags = setOf("cafe", "minimalista", "cocina", "hogar", "oficina", "escritorio"),
                matchPitchEs = "Diseño limpio en vidrio y bambú: el favorito indiscutible para amantes del café de especialidad.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-tazas-gres",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Set 2 Tazas Gres Artesanal Esmaltado Arena 380 ml",
                categoryLabelEs = "Café y Mesa",
                vertical = "GIFT_GENERAL",
                priceMinor = 6_900L,
                attributesBadgeEs = "Cerámica gres · Apta microondas",
                giftTags = setOf("cafe", "te", "lectura", "minimalista", "escritorio", "hogar"),
                matchPitchEs = "Textura artesanal de diseño que se combina de maravilla con una prensa francesa o juego de té.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-difusor-vela",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Set Vela Soja en Vaso Vidrio + Difusor Verbena & Cedro",
                categoryLabelEs = "Aromas y Hogar",
                vertical = "GIFT_GENERAL",
                priceMinor = 11_900L,
                attributesBadgeEs = "Cera vegetal · Aroma limpio y relajante",
                giftTags = setOf("aroma", "decoracion", "relax", "hogar", "minimalista", "lectura", "escritorio"),
                matchPitchEs = "Regalo con gran presentación estética que eleva cualquier escritorio o mesa de noche.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-org-escritorio",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Organizador de Escritorio Madera Acacia Minimalista",
                categoryLabelEs = "Escritorio y Orden",
                vertical = "GIFT_GENERAL",
                priceMinor = 10_900L,
                attributesBadgeEs = "Madera acacia · Bandeja + portalápices",
                giftTags = setOf("escritorio", "oficina", "minimalista", "orden", "hogar", "practico"),
                matchPitchEs = "Aporta orden y calidez instantánea en el escritorio sin perder un estilo sobrio y moderno.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-lampara-lectura",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Lámpara de Lectura Recargable Touch Luz Cálida",
                categoryLabelEs = "Lectura y Escritorio",
                vertical = "GIFT_GENERAL",
                priceMinor = 13_900L,
                attributesBadgeEs = "USB-C recargable · 3 niveles de brillo",
                giftTags = setOf("lectura", "libros", "escritorio", "minimalista", "decoracion", "oficina"),
                matchPitchEs = "Súper práctica para leer de noche o iluminar el escritorio sin cables a la vista.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-tabla-quesos",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Tabla de Quesos y Picadas Madera Acacia con 3 Cuchillos",
                categoryLabelEs = "Cocina y Vino",
                vertical = "GIFT_GENERAL",
                priceMinor = 14_900L,
                attributesBadgeEs = "Madera acacia · Accesorios acero inox",
                giftTags = setOf("vino", "cocina", "asado", "hogar", "elegante", "reuniones"),
                matchPitchEs = "Un detalle lucidor para quien disfruta recibir amigos con vinos, quesos o picadas.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-neceser-viaje",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Set Organizador de Viaje y Neceser Impermeable 3 Piezas",
                categoryLabelEs = "Viaje y Orden",
                vertical = "GIFT_GENERAL",
                priceMinor = 11_500L,
                attributesBadgeEs = "Tela impermeable · Compacto y lavable",
                giftTags = setOf("viaje", "orden", "practico", "skincare", "minimalista"),
                matchPitchEs = "Funcional y prolijo para organizar maletas, cables o productos de cuidado personal.",
                officialUrl = "https://www.casaideas.com.bo",
            ),
            CuratedLifestyleItem(
                id = "cas-tetera-vidrio",
                merchantId = "casaideas",
                merchantDisplayName = "Casaideas",
                titleEs = "Tetera de Vidrio con Infusor de Acero Inoxidable 800 ml",
                categoryLabelEs = "Té y Café",
                vertical = "GIFT_GENERAL",
                priceMinor = 13_500L,
                attributesBadgeEs = "Borosilicato · Infusor desmontable",
                giftTags = setOf("te", "cafe", "lectura", "relax", "hogar", "minimalista"),
                matchPitchEs = "Combina estética limpia y ritual relajante para tardes de lectura o trabajo en casa.",
                officialUrl = "https://www.casaideas.com.bo",
            ),

            // =========================================================================
            // MULTICENTER BOLIVIA (Home Center: sillas, butacas, lámparas, alfombras, regalos)
            // =========================================================================
            CuratedLifestyleItem(
                id = "mlt-silla-eames-gris",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Silla Acento Eames Tapizada Gris Perla Patas Madera Haya",
                categoryLabelEs = "Sillas y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 38_900L,
                attributesBadgeEs = "Tapiz gris perla · Patas madera haya",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA"),
                colorTags = setOf("gris", "madera", "beige", "blanco", "neutro", "minimalista"),
                matchPitchEs = "Diseño liviano y atemporal que aporta contraste suave sobre salas claras y dialoga con pisos de madera.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-butaca-boucle",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Butaca Lounge Sala Tapiz Bouclé Marfil Estructura Madera",
                categoryLabelEs = "Sillas y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 119_000L,
                attributesBadgeEs = "Tela bouclé marfil · Brazos madera natural",
                roomStyles = setOf("NORDICO_CALIDO", "CLASICO_ACOGEDOR", "MODERNO_MINIMALISTA"),
                colorTags = setOf("blanco", "marfil", "beige", "madera", "calido"),
                matchPitchEs = "Pieza protagonista con textura bouclé tendencia actual: eleva el nivel estético de cualquier living.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-silla-caramelo",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Silla Sala/Comedor Industrial Cuero Ecológico Caramelo y Metal Negro",
                categoryLabelEs = "Sillas y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 54_900L,
                attributesBadgeEs = "Cuero ecológico caramelo · Base negra",
                roomStyles = setOf("INDUSTRIAL_CONTEMPORANEO", "MODERNO_MINIMALISTA", "NORDICO_CALIDO"),
                colorTags = setOf("caramelo", "cuero", "cafe", "negro", "gris", "calido"),
                matchPitchEs = "El tono caramelo rompe la monotonía en salas grises o blancas y suma calidez sin perder modernidad.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-silla-roble-blanca",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Silla Nórdica Madera Roble Claro y Asiento Blanco Mate",
                categoryLabelEs = "Sillas y Sala",
                vertical = "ROOM_CHAIR",
                priceMinor = 34_900L,
                attributesBadgeEs = "Roble claro · Fácil limpieza",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA"),
                colorTags = setOf("blanco", "madera", "beige", "calido", "minimalista"),
                matchPitchEs = "Limpia, luminosa y muy práctica para comedor diario o rincón de sala con buena luz natural.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-lampara-arco",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Lámpara de Pie Arco Minimalista Negro Mate Luz Cálida",
                categoryLabelEs = "Iluminación",
                vertical = "ROOM_DECOR",
                priceMinor = 59_000L,
                attributesBadgeEs = "Altura 165 cm · Base mármol estable",
                roomStyles = setOf("MODERNO_MINIMALISTA", "INDUSTRIAL_CONTEMPORANEO", "NORDICO_CALIDO"),
                colorTags = setOf("negro", "gris", "blanco", "moderno"),
                matchPitchEs = "Enmarca una silla o butaca de acento creando un rincón de lectura elegante en la sala.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-mesas-nido",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Set 2 Mesas Laterales Nido Madera Natural y Estructura Negra",
                categoryLabelEs = "Mesas y Sala",
                vertical = "ROOM_DECOR",
                priceMinor = 48_000L,
                attributesBadgeEs = "Set x2 encajables · Tapa roble natural",
                roomStyles = setOf("NORDICO_CALIDO", "INDUSTRIAL_CONTEMPORANEO", "MODERNO_MINIMALISTA"),
                colorTags = setOf("madera", "negro", "beige", "gris"),
                matchPitchEs = "Conectan tonos de madera y acentos oscuros en la sala, optimizando el espacio de apoyo.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-alfombra-neutra",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Alfombra Sala Tejido Plano Geométrico Arena/Gris 160x230 cm",
                categoryLabelEs = "Alfombras y Sala",
                vertical = "ROOM_DECOR",
                priceMinor = 65_000L,
                attributesBadgeEs = "160x230 cm · Pelo corto fácil aspirado",
                roomStyles = setOf("NORDICO_CALIDO", "MODERNO_MINIMALISTA", "CLASICO_ACOGEDOR"),
                colorTags = setOf("beige", "arena", "gris", "neutro", "calido"),
                matchPitchEs = "Delimita visualmente el área de conversación y une el sofá con las sillas nuevas.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-set-parrillero",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Set Parrillero Acero Inoxidable 4 Piezas en Estuche Madera",
                categoryLabelEs = "Parrilla y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 18_900L,
                attributesBadgeEs = "Acero inoxidable · Maletín presentación",
                giftTags = setOf("asado", "parrilla", "cocina", "reuniones", "regalo"),
                matchPitchEs = "Regalo con presencia para quien disfruta hacer churrascos o cocinar fines de semana.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-copas-vino",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Set 4 Copas de Vino Cristal Europeo 450 ml",
                categoryLabelEs = "Mesa y Regalos",
                vertical = "GIFT_GENERAL",
                priceMinor = 15_900L,
                attributesBadgeEs = "Cristal fino sin plomo · Caja regalo",
                giftTags = setOf("vino", "elegante", "cocina", "hogar", "reuniones"),
                matchPitchEs = "Detalle clásico, fino y siempre bien recibido para amantes del buen vino o cenas en casa.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-vaso-termico",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Vaso Térmico Acero Inoxidable Doble Pared 590 ml Mate",
                categoryLabelEs = "Café y Oficina",
                vertical = "GIFT_GENERAL",
                priceMinor = 12_500L,
                attributesBadgeEs = "Mantiene 6h caliente / 12h frío",
                giftTags = setOf("cafe", "te", "oficina", "escritorio", "viaje", "deporte", "practico"),
                matchPitchEs = "Compañero diario para llevar café o agua fría a la oficina o en auto sin derrames.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-planta-ceramica",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Planta Decorativa Ficus/Olivo en Maceta Cerámica Blanca",
                categoryLabelEs = "Plantas y Deco",
                vertical = "GIFT_GENERAL",
                priceMinor = 14_500L,
                attributesBadgeEs = "Maceta cerámica mate · Cero mantenimiento",
                giftTags = setOf("plantas", "decoracion", "minimalista", "hogar", "escritorio", "oficina"),
                matchPitchEs = "Suma frescura botánica inmediata a un escritorio o repisa sin preocuparse por riego.",
                officialUrl = "https://www.multicenter.com",
            ),
            CuratedLifestyleItem(
                id = "mlt-caja-herramientas",
                merchantId = "multicenter",
                merchantDisplayName = "Multicenter",
                titleEs = "Kit Compacto Herramientas Hogar 28 Piezas en Estuche",
                categoryLabelEs = "Hogar y Prácticos",
                vertical = "GIFT_GENERAL",
                priceMinor = 17_900L,
                attributesBadgeEs = "Estuche rígido · Uso doméstico",
                giftTags = setOf("practico", "hogar", "oficina", "herramientas", "regalo"),
                matchPitchEs = "Súper útil para alguien práctico que disfruta arreglar o armar cosas en casa.",
                officialUrl = "https://www.multicenter.com",
            ),
        )

    private val GIFT_INTEREST_SYNONYMS: Map<String, List<String>> =
        mapOf(
            "cafe" to listOf("cafe", "cafes", "espresso", "cafetera", "barista", "latte", "capuchino"),
            "te" to listOf("te ", "infusion", "matcha", "mate", "manzanilla"),
            "lectura" to listOf("leer", "lectura", "libro", "libros", "novela", "estudiar"),
            "escritorio" to listOf("escritorio", "oficina", "home office", "trabajo", "estudio", "orden", "papeler"),
            "minimalista" to listOf("minimalista", "minimal", "nordico", "sobrio", "elegante", "diseno", "estetico"),
            "plantas" to listOf("planta", "plantas", "jardin", "verde", "naturaleza", "maceta", "botan"),
            "decoracion" to listOf("decora", "deco", "casa", "hogar", "sala", "departamento", "vela", "velas"),
            "perfume" to listOf("perfume", "fragancia", "aroma", "aromas", "colonia", "oler bien"),
            "skincare" to listOf("skincare", "piel", "crema", "belleza", "maquillaje", "autocuidado", "spa", "relax"),
            "vino" to listOf("vino", "vinos", "copa", "queso", "picada", "coctel", "gin"),
            "asado" to listOf("asado", "churrasco", "parrilla", "cocina", "cocinar", "gastronomia"),
            "musica" to listOf("musica", "audio", "podcast", "parlante", "audifono", "auricular", "spotify"),
            "tech" to listOf("tecnologia", "tech", "gadget", "electronica", "celular"),
            "viaje" to listOf("viaje", "viajar", "maleta", "paseo", "aventura", "gimnasio", "deporte"),
            "practico" to listOf("practico", "util", "herramienta", "funcional"),
        )
  }

  fun analyzeAndRecommend(
      city: BoliviaCityCode,
      rawText: String,
      imageDataUrl: String = "",
      attachmentKind: String = "",
      allowLiveDismac: Boolean = true,
      maximizeFullBudget: Boolean = false,
      lockedMerchants: Set<String> = emptySet(),
      budgetMinorOverride: Long? = null,
      previousAnalysis: LifestyleVisionAnalysis? = null,
  ): LifestyleRoutingOutcome {
    val cleanText = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(600)
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val hasPhoto = imageDataUrl.startsWith("data:image/", ignoreCase = true)

    // Safety first: never intercept clinical Rx prescriptions (SB-16) or explicit grocery list scans
    if (OpenAiAndClaudeShoppingBrainAdapter.RX_RESTRICTED_KEYWORDS.any { low.contains(it) } ||
        low.contains("receta medica") ||
        low.contains("receta retenida")) {
      return LifestyleRoutingOutcome.DelegateToGroceryOrRxPhotoBasket
    }
    if (hasPhoto &&
        (low.contains("lista de compras") ||
            low.contains("lista del super") ||
            low.contains("supermercado") ||
            low.contains("recibo") ||
            low.contains("factura") ||
            (attachmentKind.equals("PHOTO_LIST", ignoreCase = true) && !mentionsLifestyleCue(low)))) {
      return LifestyleRoutingOutcome.DelegateToGroceryOrRxPhotoBasket
    }

    val analysis =
        when {
          hasPhoto -> aiBrain.analyzeLifestyleVisionOrText(cleanText, imageDataUrl)
          previousAnalysis != null -> mergeWithPreviousAnalysis(cleanText, previousAnalysis)
          else -> inferDeterministicAnalysis(cleanText)
        }

    if (analysis.kind == "GROCERY_OR_RX_LIST") {
      return LifestyleRoutingOutcome.DelegateToGroceryOrRxPhotoBasket
    }
    if (analysis.kind == "HOME_REPAIR_DIAGNOSIS") {
      return LifestyleRoutingOutcome.DelegateToHomeRepairPhotoDiagnosis
    }

    val budgetBob = extractFlexibleBudgetBob(cleanText) ?: analysis.budgetBob
    val budgetMinor = budgetMinorOverride ?: budgetBob?.let { Math.multiplyExact(it, 100L) }
    val explicitLocks =
        lockedMerchants
            .map { it.trim().lowercase() }
            .filter { it in setOf("casaideas", "cosmet", "multicenter", "dismac") }
            .toSet()
    val mentionedStores = extractMentionedLifestyleStores(low)
    val cleanLocks = explicitLocks.ifEmpty { mentionedStores }

    val plan =
        when (analysis.kind) {
          "PERFUME_SOMMELIER" ->
              buildPerfumeSommelierPlan(city, cleanText, analysis, budgetMinor, hasPhoto, allowLiveDismac, cleanLocks)
          "ROOM_DECOR_MATCHER" ->
              buildRoomDecorMatcherPlan(city, cleanText, analysis, budgetMinor, hasPhoto, allowLiveDismac, cleanLocks)
          else ->
              buildSecretSantaGiftPlan(city, cleanText, analysis, budgetMinor, hasPhoto, allowLiveDismac, maximizeFullBudget, cleanLocks)
        }
    return LifestyleRoutingOutcome.Handled(plan, analysis)
  }

  private fun extractMentionedLifestyleStores(low: String): Set<String> =
      buildSet {
        if (low.contains("casaideas") || low.contains("casa ideas")) add("casaideas")
        if (low.contains("multicenter")) add("multicenter")
        if (low.contains("dismac")) add("dismac")
        if (low.contains("cosmet") || low.contains("cosmeet")) add("cosmet")
      }

  private fun mergeWithPreviousAnalysis(
      cleanText: String,
      prev: LifestyleVisionAnalysis,
  ): LifestyleVisionAnalysis {
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val fresh = inferDeterministicAnalysis(cleanText)
    // If the follow-up explicitly switches mode (e.g. to gift / perfume), let fresh take over cleanly
    val explicitGiftShift =
        low.contains("amigo secreto") || low.contains("regalar") || low.contains("estuche") || low.contains("intercambio")
    if (explicitGiftShift) return fresh

    if (prev.kind == "ROOM_DECOR_MATCHER" && fresh.kind == "ROOM_DECOR_MATCHER") {
      val explicitStyleChange =
          low.contains("industrial") || low.contains("cuero") || low.contains("negro") ||
              low.contains("minimalista") || low.contains("moderno") || low.contains("gris") ||
              low.contains("clasico") || low.contains("nordico")
      val explicitDecorFocus =
          low.contains("lampara") || low.contains("cojin") || low.contains("alfombra") ||
              low.contains("mesa auxiliar") || low.contains("iluminacion") || low.contains("manta")
      val explicitChairFocus =
          low.contains("silla") || low.contains("butaca") || low.contains("sillon") || low.contains("banqueta")
      val nextStyle = if (explicitStyleChange) fresh.roomStyle else prev.roomStyle.ifBlank { fresh.roomStyle }
      val nextFocus =
          when {
            explicitDecorFocus -> "ILUMINACION_TEXTIL"
            explicitChairFocus -> fresh.furnitureFocus.ifBlank { "SILLAS_SALA" }
            else -> prev.furnitureFocus.ifBlank { fresh.furnitureFocus }
          }
      val nextPalette =
          if (explicitStyleChange && low.contains("cuero")) {
            listOf("Cuero caramelo", "Acentos negro mate", "Madera natural")
          } else {
            prev.roomPaletteEs.ifEmpty { fresh.roomPaletteEs }
          }
      return prev.copy(
          roomStyle = nextStyle,
          roomPaletteEs = nextPalette,
          furnitureFocus = nextFocus,
          budgetBob = fresh.budgetBob,
      )
    }

    if (prev.kind == "PERFUME_SOMMELIER" && fresh.kind == "PERFUME_SOMMELIER") {
      val explicitFamilyChange =
          low.contains("dulce") || low.contains("vainilla") || low.contains("ambar") ||
              low.contains("floral") || low.contains("rosa") || low.contains("jazmin") ||
              low.contains("acuatico") || low.contains("marino") || low.contains("especiad") || low.contains("cuero")
      return prev.copy(
          olfactoryFamily = if (explicitFamilyChange) fresh.olfactoryFamily else prev.olfactoryFamily.ifBlank { fresh.olfactoryFamily },
          olfactoryNotesEs = if (explicitFamilyChange) fresh.olfactoryNotesEs else prev.olfactoryNotesEs.ifEmpty { fresh.olfactoryNotesEs },
          genderOrVibe = if (low.contains("mujer") || low.contains("hombre") || low.contains("femenin") || low.contains("masculin")) fresh.genderOrVibe else prev.genderOrVibe,
          budgetBob = fresh.budgetBob,
      )
    }

    return fresh
  }

  internal fun mentionsLifestyleCue(low: String): Boolean =
      listOf(
          "perfume", "fragancia", "colonia", "aroma", "cosmet", "cosmeet",
          "sala", "silla", "butaca", "sillon", "living", "comedor", "mueble", "decora", "combin",
          "casaideas", "casa ideas", "multicenter", "dismac",
          "amigo secreto", "regalo", "intercambio",
      ).any { low.contains(it) }

  private fun inferDeterministicAnalysis(cleanText: String): LifestyleVisionAnalysis {
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val budgetBob = extractFlexibleBudgetBob(cleanText)

    val isGift =
        low.contains("amigo secreto") ||
            low.contains("intercambio") ||
            low.contains("regalar") ||
            low.contains("regalo para") ||
            (low.contains("le gusta") && (budgetBob != null || low.contains("regalo")))

    val isPerfume =
        !isGift &&
            (low.contains("perfume") ||
                low.contains("fragancia") ||
                low.contains("colonia") ||
                low.contains("eau de") ||
                low.contains("cosmet") ||
                low.contains("cosmeet") ||
                low.contains("sauvage") ||
                low.contains("bleu") ||
                low.contains("acqua di gio") ||
                low.contains("1 million") ||
                low.contains("good girl") ||
                low.contains("212 vip") ||
                low.contains("invictus") ||
                low.contains("la vie est belle") ||
                low.contains("olympea") ||
                low.contains("gaultier divine") ||
                low.contains("libre ysl"))

    val isRoom =
        !isGift &&
            !isPerfume &&
            (low.contains("sala") ||
                low.contains("silla") ||
                low.contains("poltrona") ||
                low.contains("butaca") ||
                low.contains("living") ||
                low.contains("comedor") ||
                low.contains("mueble") ||
                low.contains("decora") ||
                low.contains("alfombra") ||
                low.contains("lampara") ||
                low.contains("casaideas") ||
                low.contains("casa ideas") ||
                low.contains("multicenter") ||
                low.contains("combinen con"))

    if (isPerfume) {
      val (detBrand, detProduct, detQueries) =
          when {
            low.contains("bleu") && (low.contains("chanel") || low.contains("bleu")) ->
                Triple("Chanel", "Bleu de Chanel", listOf("Bleu Chanel", "Explorer", "Acqua di Gio"))
            low.contains("sauvage") ->
                Triple("Dior", "Sauvage", listOf("Sauvage", "Explorer", "Bleu Chanel"))
            low.contains("acqua di gio") ->
                Triple("Giorgio Armani", "Acqua di Giò", listOf("Acqua di Gio", "Invictus", "Explorer Ultra Blue"))
            low.contains("1 million") ->
                Triple("Rabanne", "1 Million", listOf("1 Million", "Sauvage", "Y Le Parfum"))
            low.contains("invictus") ->
                Triple("Rabanne", "Invictus", listOf("Invictus", "Acqua di Gio", "Explorer Ultra Blue"))
            low.contains("explorer") ->
                Triple("Montblanc", "Explorer", listOf("Explorer", "Sauvage", "Bleu Chanel"))
            low.contains("good girl") ->
                Triple("Carolina Herrera", "Good Girl", listOf("Good Girl", "212 VIP", "Gaultier Divine"))
            low.contains("212 vip") ->
                Triple("Carolina Herrera", "212 VIP", listOf("212 VIP", "Good Girl", "212 Heroes"))
            low.contains("la vie est belle") ->
                Triple("Lancome", "La Vie Est Belle", listOf("La Vie Est Belle", "Libre", "Olympea"))
            low.contains("libre") ->
                Triple("Yves Saint Laurent", "Libre", listOf("Libre", "La Vie Est Belle", "Olympea"))
            low.contains("olympea") ->
                Triple("Rabanne", "Olympéa", listOf("Olympea", "Libre", "Gaultier Divine"))
            low.contains("gaultier") || low.contains("divine") ->
                Triple("Jean Paul Gaultier", "Gaultier Divine", listOf("Gaultier Divine", "Good Girl", "Olympea"))
            low.contains("versace") ->
                Triple("Versace", "Versace Pour Homme", listOf("Versace", "Acqua di Gio", "Bleu Chanel"))
            else -> Triple("", "", emptyList())
          }
      val family =
          when {
            low.contains("dulce") || low.contains("vainilla") || low.contains("ambar") || low.contains("good girl") || low.contains("212 vip") || low.contains("cloud") || low.contains("khamrah") || low.contains("divine") ->
                "GOURMAND_ORIENTAL"
            low.contains("floral") || low.contains("rosa") || low.contains("jazmin") || low.contains("la vie") || low.contains("libre") || low.contains("olympea") || low.contains("yara") ->
                "FLORAL_LUMINOSO"
            low.contains("acuatico") || low.contains("marino") || low.contains("invictus") || low.contains("acqua di gio") || low.contains("nautica") || low.contains("sport") ->
                "ACUATICO_FRESCO"
            low.contains("especiad") || low.contains("cuero") || low.contains("intenso") || low.contains("noche") || low.contains("sauvage") || low.contains("1 million") ->
                "AMADERADO_ESPECIADO"
            else -> "CITRICO_AMADERADO"
          }
      val gender =
          when {
            low.contains("mujer") || low.contains("femenin") || low.contains("ella") || low.contains("good girl") || low.contains("212") || low.contains("la vie") || low.contains("libre") || low.contains("olympea") || low.contains("divine") || low.contains("floral") ->
                "FEMENINO"
            low.contains("hombre") || low.contains("masculin") || low.contains("el ") || low.contains("sauvage") || low.contains("invictus") || low.contains("bleu") || low.contains("1 million") || low.contains("acqua di gio") ->
                "MASCULINO"
            else -> "UNISEX"
          }
      val notes =
          when (family) {
            "GOURMAND_ORIENTAL" -> listOf("Vainilla cálida", "Ámbar", "Haba tonka / praliné")
            "FLORAL_LUMINOSO" -> listOf("Flor de azahar / jazmín", "Rosa luminosa", "Fondo suave amaderado")
            "ACUATICO_FRESCO" -> listOf("Notas marinas limpias", "Cítricos frescos", "Maderas blancas")
            "AMADERADO_ESPECIADO" -> listOf("Bergamota intensa", "Pimienta / especias", "Ambroxan y cedro")
            else -> listOf("Bergamota y limón", "Lavanda limpia", "Cedro y almizcle")
          }
      val subjectDesc =
          if (detProduct.isNotBlank()) "$detBrand $detProduct".trim()
          else "Fragancia de referencia consultada"
      return LifestyleVisionAnalysis(
          kind = "PERFUME_SOMMELIER",
          detectedSubjectEs = subjectDesc,
          detectedBrandEs = detBrand,
          detectedProductNameEs = detProduct,
          similarSearchQueriesEs = detQueries,
          olfactoryFamily = family,
          olfactoryNotesEs = notes,
          genderOrVibe = gender,
          budgetBob = budgetBob,
      )
    }

    if (isRoom) {
      val style =
          when {
            low.contains("industrial") || low.contains("metal") || low.contains("ladrillo") || low.contains("cuero") || low.contains("negro") ->
                "INDUSTRIAL_CONTEMPORANEO"
            low.contains("minimalista") || low.contains("moderno") || low.contains("gris") ->
                "MODERNO_MINIMALISTA"
            low.contains("clasico") || low.contains("acogedor") || low.contains("calido") ->
                "CLASICO_ACOGEDOR"
            else -> "NORDICO_CALIDO"
          }
      val palette =
          buildList {
            if (low.contains("beige") || low.contains("crema") || low.contains("arena")) add("Beige / arena")
            if (low.contains("madera") || low.contains("roble") || low.contains("calid")) add("Madera clara")
            if (low.contains("gris") || low.contains("plomo")) add("Gris piedra")
            if (low.contains("blanco") || low.contains("marfil")) add("Blanco cálido")
            if (low.contains("negro") || low.contains("oscuro")) add("Acentos negro mate")
            if (low.contains("verde") || low.contains("planta")) add("Toques verde salvia")
            if (isEmpty()) {
              addAll(listOf("Tonos neutros cálidos", "Madera natural", "Acentos suaves gris/beige"))
            }
          }
      val focus =
          when {
            low.contains("escritorio") || low.contains("oficina") -> "ESCRITORIO"
            low.contains("comedor") -> "COMEDOR"
            low.contains("lampara") || low.contains("cojin") || low.contains("alfombra") || low.contains("mesa auxiliar") -> "ILUMINACION_TEXTIL"
            else -> "SILLAS_SALA"
          }
      val queries =
          when (focus) {
            "ILUMINACION_TEXTIL" -> listOf("lampara", "cojin", "mesa auxiliar", "alfombra")
            "COMEDOR" -> listOf("silla comedor", "silla", "poltrona")
            "ESCRITORIO" -> listOf("silla escritorio", "lampara")
            else -> listOf("poltrona", "silla", "cojin", "lampara")
          }
      return LifestyleVisionAnalysis(
          kind = "ROOM_DECOR_MATCHER",
          detectedSubjectEs = "Sala y espacio de estar consultado",
          similarSearchQueriesEs = queries,
          roomStyle = style,
          roomPaletteEs = palette,
          furnitureFocus = focus,
          budgetBob = budgetBob,
      )
    }

    val interests = extractGiftInterests(low)
    return LifestyleVisionAnalysis(
        kind = "SECRET_SANTA_GIFT",
        detectedSubjectEs = "Regalo / Amigo Secreto",
        giftInterests = interests.ifEmpty { listOf("minimalista", "cafe", "hogar") },
        budgetBob = budgetBob,
    )
  }

  private fun extractDistinctiveBottleTokens(brand: String, product: String): List<String> {
    val stop =
        setOf(
            "eau", "de", "parfum", "toilette", "edp", "edt", "elixir", "intense", "extreme",
            "pour", "homme", "femme", "for", "her", "him", "perfume", "fragancia", "colonia",
            "ml", "100", "90", "80", "75", "50", "150", "200", "spray", "vaporisateur",
            "the", "la", "le", "el", "en", "con", "del", "di",
        )
    return UnitPriceNormalizer.foldAsciiLower("$brand $product")
        .split(Regex("[^a-z0-9]+"))
        .filter { tok -> (tok.length >= 3 || tok == "y") && tok !in stop }
        .distinct()
  }

  private fun matchesDetectedBottle(
      title: String,
      url: String,
      bottleTokens: List<String>,
  ): Boolean {
    if (bottleTokens.isEmpty()) return false
    val itemTokens =
        UnitPriceNormalizer.foldAsciiLower("$title $url")
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
            .toSet()
    val hits =
        bottleTokens.count { bt ->
          if (bt.length <= 2) bt in itemTokens
          else bt in itemTokens || itemTokens.any { it.startsWith(bt) && it.length <= bt.length + 3 }
        }
    return if (bottleTokens.size >= 2) hits >= 2 else hits >= 1
  }

  private fun isValidDismacPerfumeOffer(title: String, url: String): Boolean {
    val folded = UnitPriceNormalizer.foldAsciiLower("$title $url")
    val rejectedAppliances =
        listOf(
            "licuadora", "televisor", "celular", "heladera", "lavadora", "microondas",
            "parlante", "ventilador", "plancha", "aire acondicionado", "horno", "cocina",
            "aspiradora", "cafetera", "batidora", "freidora", "monitor", "laptop",
            "shampoo", "crema facial", "desodorante", "gel de ducha",
        )
    if (rejectedAppliances.any { folded.contains(it) }) return false
    val fragranceSignals =
        listOf(
            "perfume", "edp", "edt", "parfum", "toilette", "fragancia", "colonia", "elixir",
            "sauvage", "chanel", "versace", "armani", "rabanne", "herrera", "montblanc",
            "lattafa", "armaf", "boucheron", "nautica", "lancome", "ysl", "dior", "hugo",
            "calvin", "bvlgari", "givenchy", "dolce", "gaultier", "carolina", "acqua",
        )
    return fragranceSignals.any { folded.contains(it) }
  }

  private fun isValidDismacFurnitureOffer(title: String, url: String, isDecorFocus: Boolean): Boolean {
    val folded = UnitPriceNormalizer.foldAsciiLower("$title $url")
    val rejected =
        listOf(
            "bebe", "infantil", "auto", "vehiculo", "paseo", "bicicleta", "camping",
            "playa", "ruedas medica", "peluqueria", "barbero", "raqueta", "mosquito",
            "mascot", "celular", "televisor", "heladera", "lavadora", "licuadora",
        )
    if (rejected.any { folded.contains(it) }) return false
    val accepted =
        if (isDecorFocus) {
          listOf("lampara", "velador", "cojin", "alfombra", "mesa auxiliar", "mesa lateral", "mesa de centro", "manta")
        } else {
          listOf("silla", "butaca", "poltrona", "sillon", "banqueta", "taburete", "comedor", "sofa", "living")
        }
    return accepted.any { folded.contains(it) }
  }

  private fun buildPerfumeSommelierPlan(
      city: BoliviaCityCode,
      rawText: String,
      analysis: LifestyleVisionAnalysis,
      budgetMinor: Long?,
      hasPhoto: Boolean,
      allowLiveDismac: Boolean,
      lockedMerchants: Set<String> = emptySet(),
  ): LifestyleConciergePlanDto {
    val family = analysis.olfactoryFamily.ifBlank { "CITRICO_AMADERADO" }
    val targetGender = analysis.genderOrVibe.ifBlank { "UNISEX" }
    val familyLabelEs =
        when (family) {
          "AMADERADO_ESPECIADO" -> "Amaderado especiado intenso"
          "FLORAL_LUMINOSO" -> "Floral luminoso y elegante"
          "GOURMAND_ORIENTAL" -> "Gourmand cálido (vainilla y ámbar)"
          "ACUATICO_FRESCO" -> "Fresco acuático limpio"
          else -> "Cítrico amaderado fresco"
        }

    val detectedBrand = analysis.detectedBrandEs.trim()
    val detectedProduct = analysis.detectedProductNameEs.trim()
    val detectedBottleLabel =
        listOf(detectedBrand, detectedProduct)
            .filter { it.isNotBlank() }
            .distinctBy { UnitPriceNormalizer.foldAsciiLower(it) }
            .joinToString(" ")
            .let { combined ->
              if (combined.isNotBlank()) combined
              else analysis.detectedSubjectEs.takeIf { it.isNotBlank() && !it.startsWith("Foto de tu", true) && !it.startsWith("Fragancia de referencia", true) }.orEmpty()
            }
    val bottleTokens = extractDistinctiveBottleTokens(detectedBrand, detectedProduct)
    val notesList = analysis.olfactoryNotesEs.ifEmpty { listOf(familyLabelEs, "Fijación equilibrada") }
    val notesShort = notesList.take(2).joinToString(" y ")
    val rationaleSnippet = analysis.tailoredDesignRationaleEs.trim()

    // Build ordered, polite live store search queries (exact bottle first, then similar perfumes in Bolivia)
    val familyDefaultQueries =
        when (family) {
          "AMADERADO_ESPECIADO" -> listOf("Sauvage", "1 Million", "Explorer")
          "FLORAL_LUMINOSO" -> listOf("La Vie Est Belle", "Libre", "Olympea")
          "GOURMAND_ORIENTAL" -> listOf("Good Girl", "212 VIP", "Gaultier Divine")
          "ACUATICO_FRESCO" -> listOf("Acqua di Gio", "Invictus", "Explorer Ultra Blue")
          else -> listOf("Bleu Chanel", "Explorer", "Acqua di Gio")
        }
    val exactBottleQuery =
        detectedProduct
            .replace(Regex("\\b(?:EDP|EDT|Eau de Parfum|Eau de Toilette|100\\s*ml|90\\s*ml|80\\s*ml|75\\s*ml|50\\s*ml)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { detectedBrand }
    val cosmetQueries =
        (listOfNotNull(exactBottleQuery.takeIf { it.length >= 2 }) +
                analysis.similarSearchQueriesEs +
                familyDefaultQueries)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinctBy { UnitPriceNormalizer.foldAsciiLower(it) }
            .take(3)

    // 1) Live polite Cosmet catalog lookup (`www.cosmet.com.bo/search/ajax/suggest/`)
    val liveCosmetRaw =
        if (allowLiveDismac && (lockedMerchants.isEmpty() || "cosmet" in lockedMerchants)) {
          cosmetQueries
              .flatMapIndexed { qIdx, q ->
                runCatching { multiMarketComparator.queryCosmetLivePolite(city, q, fragrancesOnly = true) }
                    .getOrDefault(emptyList())
                    .map { offer -> offer to qIdx }
              }
              .distinctBy { it.first.officialProductUrl }
              .filter { (offer, _) -> budgetMinor == null || offer.priceMinor <= budgetMinor }
        } else {
          emptyList()
        }

    val liveCosmetOffers =
        liveCosmetRaw
            .map { (live, qIdx) ->
              val isExact = matchesDetectedBottle(live.sanitizedTitle, live.officialProductUrl, bottleTokens)
              val reason =
                  when {
                    isExact && detectedBottleLabel.isNotBlank() ->
                        "Coincidencia exacta con $detectedBottleLabel detectado en tu consulta, disponible hoy en Cosmet Bolivia."
                    detectedBottleLabel.isNotBlank() ->
                        "Disponible hoy en Cosmet Bolivia con perfil $familyLabelEs ($notesShort), alternativa cercana a $detectedBottleLabel."
                    rationaleSnippet.isNotBlank() ->
                        "Disponible hoy en Cosmet Bolivia · $rationaleSnippet"
                    else ->
                        "Disponible hoy en Cosmet Bolivia dentro del perfil $familyLabelEs ($notesShort)."
                  }
              val dto =
                  LifestyleStoreOfferDto(
                      offerId = "csm-live-${live.sku}",
                      merchantId = "cosmet",
                      merchantDisplayName = "Cosmet",
                      titleEs = live.sanitizedTitle,
                      categoryLabelEs = if (isExact) "Perfumería · Coincidencia exacta" else "Perfumería (en línea)",
                      priceMinor = live.priceMinor,
                      deliveryFeeMinor = live.deliveryFeeMinor,
                      totalDeliveredMinor = live.totalDeliveredMinor,
                      matchReasonEs = reason,
                      attributesBadgeEs = live.attributesBadgeEs,
                      dataSourceBadgeEs = live.dataSourceBadgeEs,
                      officialUrl = live.officialProductUrl,
                      normalizedUnitLabelEs = lifestyleUnitLabel(live.sanitizedTitle, live.priceMinor),
                  )
              Triple(dto, isExact, qIdx)
            }
            .sortedWith(
                compareByDescending<Triple<LifestyleStoreOfferDto, Boolean, Int>> { it.second }
                    .thenBy { it.third }
                    .thenBy { it.first.priceMinor })

    // 2) Live polite Dismac Magento GraphQL perfume lookup (strictly filtered to real perfumes!)
    val dismacQueries =
        listOfNotNull(
                exactBottleQuery.takeIf { it.length >= 3 }?.let { "perfume $it" },
                "perfume",
            )
            .distinctBy { UnitPriceNormalizer.foldAsciiLower(it) }
            .take(2)
    val liveDismacOffers =
        if (allowLiveDismac && (lockedMerchants.isEmpty() || "dismac" in lockedMerchants)) {
          dismacQueries
              .flatMap { q ->
                runCatching { multiMarketComparator.queryDismacOnlyPolite(city, q) }
                    .getOrDefault(emptyList())
              }
              .distinctBy { it.officialProductUrl }
              .filter { isValidDismacPerfumeOffer(it.sanitizedTitle, it.officialProductUrl) }
              .filter { it.cashPriceMinor in 10_000L..250_000L }
              .filter { budgetMinor == null || it.cashPriceMinor <= budgetMinor }
              .map { live ->
                val isExact = matchesDetectedBottle(live.sanitizedTitle, live.officialProductUrl, bottleTokens)
                val dto =
                    LifestyleStoreOfferDto(
                        offerId = "dsm-live-perf-${live.sku}",
                        merchantId = "dismac",
                        merchantDisplayName = "Dismac",
                        titleEs = live.sanitizedTitle,
                        categoryLabelEs = if (isExact) "Perfumería · Coincidencia exacta" else "Perfumería (en línea)",
                        priceMinor = live.cashPriceMinor,
                        deliveryFeeMinor = live.deliveryFeeMinor,
                        totalDeliveredMinor = live.totalDeliveredMinor,
                        matchReasonEs =
                            if (isExact && detectedBottleLabel.isNotBlank()) {
                              "Coincidencia directa con $detectedBottleLabel disponible hoy en Dismac Bolivia."
                            } else if (detectedBottleLabel.isNotBlank()) {
                              "Disponible hoy en Dismac Bolivia como alternativa cercana a $detectedBottleLabel ($familyLabelEs)."
                            } else {
                              "Disponible hoy en Dismac Bolivia dentro de la línea de perfumería original ($familyLabelEs)."
                            },
                        attributesBadgeEs = "Perfumería original · $familyLabelEs",
                        dataSourceBadgeEs = "Catálogo Dismac en línea · actualizado hoy",
                        officialUrl = live.officialProductUrl,
                        installmentsNoteEs =
                            if (live.cashPriceMinor >= 40_000L) "MiniCuotas Dismac disponibles" else "",
                        normalizedUnitLabelEs = lifestyleUnitLabel(live.sanitizedTitle, live.cashPriceMinor),
                    )
                dto to isExact
              }
              .sortedByDescending { it.second }
              .take(2)
        } else {
          emptyList()
        }

    // 3) Curated verified Cosmet + Dismac fallback (prioritizing exact bottle match & verified .html links)
    val curatedCandidates =
        CURATED_CATALOG
            .filter { it.vertical == "PERFUME" }
            .filter { lockedMerchants.isEmpty() || it.merchantId in lockedMerchants }
            .map { item ->
              var score = 0
              val isExact = matchesDetectedBottle(item.titleEs, item.officialUrl, bottleTokens)
              if (isExact) score += 200
              if (item.officialUrl.endsWith(".html", ignoreCase = true)) score += 18
              if (item.olfactoryFamily == family) score += 50
              if ((family == "CITRICO_AMADERADO" && item.olfactoryFamily in setOf("AMADERADO_ESPECIADO", "ACUATICO_FRESCO")) ||
                  (family == "AMADERADO_ESPECIADO" && item.olfactoryFamily == "CITRICO_AMADERADO") ||
                  (family == "FLORAL_LUMINOSO" && item.olfactoryFamily == "GOURMAND_ORIENTAL") ||
                  (family == "GOURMAND_ORIENTAL" && item.olfactoryFamily == "FLORAL_LUMINOSO")) {
                score += 24
              }
              if (targetGender == "UNISEX" || item.genderOrVibe == targetGender || item.genderOrVibe == "UNISEX") {
                score += 20
              }
              if (budgetMinor != null && item.priceMinor <= budgetMinor) {
                score += 30
              }
              Triple(item, score, isExact)
            }
            .sortedWith(
                compareByDescending<Triple<CuratedLifestyleItem, Int, Boolean>> { it.second }
                    .thenBy { it.first.priceMinor })

    val filteredCurated =
        if (budgetMinor != null) {
          curatedCandidates.filter { it.first.priceMinor <= budgetMinor }.ifEmpty { curatedCandidates.take(4) }
        } else {
          curatedCandidates
        }

    fun curatedToOffer(entry: Triple<CuratedLifestyleItem, Int, Boolean>): LifestyleStoreOfferDto {
      val base = toOfferDto(entry.first)
      return if (entry.third && detectedBottleLabel.isNotBlank()) {
        base.copy(
            categoryLabelEs = "Perfumería · Coincidencia exacta",
            matchReasonEs = "Coincidencia exacta con $detectedBottleLabel en ${base.merchantDisplayName}. ${base.matchReasonEs}",
        )
      } else {
        base
      }
    }

    val topCosmetCurated = filteredCurated.filter { it.first.merchantId == "cosmet" }.take(4).map(::curatedToOffer)
    val topDismacCurated = filteredCurated.filter { it.first.merchantId == "dismac" }.take(2).map(::curatedToOffer)

    val b2bPerfumes =
        b2bCatalogProvider(city, "PERFUME", lockedMerchants)
            .filter { budgetMinor == null || it.priceMinor <= budgetMinor }
            .take(2)
            .map { b2b ->
              LifestyleStoreOfferDto(
                  offerId = "b2b-${b2b.partnerId}-${b2b.sku}",
                  merchantId = b2b.partnerId,
                  merchantDisplayName = b2b.partnerId.replaceFirstChar { it.uppercase() },
                  titleEs = b2b.titleEs,
                  categoryLabelEs = b2b.categoryEs,
                  priceMinor = b2b.priceMinor,
                  deliveryFeeMinor = b2b.deliveryFeeMinor,
                  totalDeliveredMinor = Math.addExact(b2b.priceMinor, b2b.deliveryFeeMinor),
                  matchReasonEs = "Disponible ahora en ${b2b.branchLabelEs} según feed oficial B2B.",
                  attributesBadgeEs = "Stock B2B confirmado · ${b2b.branchLabelEs}",
                  dataSourceBadgeEs = "Stock B2B verificado · sucursal local",
                  officialUrl = b2b.officialUrl.ifBlank { buildStoreSearchUrl(b2b.partnerId, b2b.titleEs) },
                  normalizedUnitLabelEs = lifestyleUnitLabel(b2b.titleEs, b2b.priceMinor),
              )
            }

    val exactLive =
        (liveCosmetOffers.filter { it.second }.map { it.first } +
            liveDismacOffers.filter { it.second }.map { it.first })
    val otherLiveCosmet = liveCosmetOffers.filter { !it.second }.map { it.first }
    val otherLiveDismac = liveDismacOffers.filter { !it.second }.map { it.first }

    val combined =
        (exactLive +
                b2bPerfumes +
                otherLiveCosmet.take(3) +
                otherLiveDismac.take(2) +
                topCosmetCurated.take(3) +
                topDismacCurated.take(2) +
                otherLiveCosmet.drop(3) +
                topCosmetCurated.drop(3))
            .distinctBy { UnitPriceNormalizer.foldAsciiLower(it.titleEs).take(26) }
            .take(6)

    val budgetNote = budgetMinor?.let { " dentro de tu tope de ${UnitPriceNormalizer.formatBsComma(it)}" }.orEmpty()
    val budgetHeadline = budgetMinor?.let { " hasta ${UnitPriceNormalizer.formatBsComma(it)}" }.orEmpty()
    val activeStoresDisplay =
        combined.map { it.merchantDisplayName }.distinct().ifEmpty {
          listOf("Cosmet", "Dismac").filter { s ->
            lockedMerchants.isEmpty() || s.lowercase() in lockedMerchants
          }.ifEmpty { listOf("Cosmet", "Dismac") }
        }
    val diagnosis =
        buildString {
          if (hasPhoto) {
            val subjectText =
                if (detectedBottleLabel.isNotBlank()) detectedBottleLabel
                else analysis.detectedSubjectEs.ifBlank { "frasco de perfume" }
            append("Analicé tu foto e identifiqué $subjectText con perfil $familyLabelEs (${notesList.joinToString(", ")}). ")
          } else if (detectedBottleLabel.isNotBlank()) {
            append("Para $detectedBottleLabel en perfil $familyLabelEs (${notesList.joinToString(", ")}), ")
          } else {
            append("Para el estilo olfativo $familyLabelEs (${notesList.joinToString(", ")}), ")
          }
          if (rationaleSnippet.isNotBlank()) {
            append("$rationaleSnippet ")
          }
          append("Encontré ${combined.size} opciones en ${activeStoresDisplay.joinToString(" y ")}$budgetNote con enlaces directos verificados.")
        }

    val headlineEs =
        if (detectedBottleLabel.isNotBlank() && hasPhoto) {
          "Opciones en ${activeStoresDisplay.joinToString(" y ")} para $detectedBottleLabel$budgetHeadline"
        } else {
          "Perfumes parecidos$budgetHeadline en ${activeStoresDisplay.joinToString(" y ")} ($familyLabelEs)"
        }

    val tags =
        buildList {
          if (detectedBottleLabel.isNotBlank()) add(detectedBottleLabel.take(36))
          add(familyLabelEs)
          addAll(notesList)
        }.distinct().take(4)

    return LifestyleConciergePlanDto(
        mode = "PERFUME_SOMMELIER",
        city = city,
        headlineEs = headlineEs,
        visualOrProfileDiagnosisEs = diagnosis,
        detectedTagsEs = tags,
        storesConsultedEs = activeStoresDisplay,
        budgetTargetMinor = budgetMinor,
        recommendations = combined,
        hasUploadedPhoto = hasPhoto,
        engineUsed = analysis.engineUsed,
    )
  }

  private fun buildRoomDecorMatcherPlan(
      city: BoliviaCityCode,
      rawText: String,
      analysis: LifestyleVisionAnalysis,
      budgetMinor: Long?,
      hasPhoto: Boolean,
      allowLiveDismac: Boolean,
      lockedMerchants: Set<String> = emptySet(),
  ): LifestyleConciergePlanDto {
    val style = analysis.roomStyle.ifBlank { "NORDICO_CALIDO" }
    val styleLabelEs =
        when (style) {
          "MODERNO_MINIMALISTA" -> "Moderno minimalista"
          "INDUSTRIAL_CONTEMPORANEO" -> "Industrial contemporáneo"
          "CLASICO_ACOGEDOR" -> "Clásico acogedor"
          else -> "Nórdico cálido"
        }
    val low = UnitPriceNormalizer.foldAsciiLower(rawText)
    val isDecorFocus =
        analysis.furnitureFocus == "ILUMINACION_TEXTIL" ||
            low.contains("lampara") ||
            low.contains("cojin") ||
            low.contains("mesa auxiliar") ||
            low.contains("alfombra") ||
            low.contains("manta")
    val paletteWords =
        (analysis.roomPaletteEs.joinToString(" ") + " " + rawText)
            .let { UnitPriceNormalizer.foldAsciiLower(it) }
    val paletteDisplay =
        analysis.roomPaletteEs.ifEmpty { listOf("Madera natural", "Neutros cálidos", "Gris suave / beige") }
    val paletteShort = paletteDisplay.take(2).joinToString(" y ")
    val subjectRef =
        analysis.detectedSubjectEs.takeIf {
          it.isNotBlank() && it != "Sala y espacio de estar consultado" && it != "Foto de tu sala"
        }
    val rationaleSnippet = analysis.tailoredDesignRationaleEs.trim()

    // Polite live catalog queries tailored to photo/text across Multicenter (VTEX), Casaideas (AWS) & Dismac (GraphQL)
    val visionCompactQueries =
        analysis.similarSearchQueriesEs
            .map { q -> q.trim().split(Regex("\\s+")).take(2).joinToString(" ") }
            .filter { it.length >= 3 }
    val multicenterQueries =
        if (isDecorFocus) {
          (buildList {
            if (low.contains("lampara")) add("lampara")
            if (low.contains("mesa")) add("mesa auxiliar")
            if (low.contains("alfombra")) add("alfombra")
            addAll(visionCompactQueries.filter { q ->
              val fq = UnitPriceNormalizer.foldAsciiLower(q)
              listOf("lampara", "mesa", "alfombra", "cojin").any { fq.contains(it) }
            })
            add("lampara")
            add("mesa auxiliar")
          }).distinctBy { UnitPriceNormalizer.foldAsciiLower(it) }.take(2)
        } else {
          (buildList {
            if (analysis.furnitureFocus == "ESCRITORIO") add("silla escritorio")
            addAll(visionCompactQueries.filter { q ->
              val fq = UnitPriceNormalizer.foldAsciiLower(q)
              listOf("poltrona", "silla", "butaca", "sillon", "banqueta").any { fq.contains(it) }
            })
            add("poltrona")
            add("silla")
          }).distinctBy { UnitPriceNormalizer.foldAsciiLower(it) }.take(2)
        }

    val casaideasQueries =
        if (isDecorFocus) {
          (buildList {
            if (low.contains("lampara")) add("lampara")
            if (low.contains("cojin")) add("cojin")
            if (low.contains("alfombra")) add("alfombra")
            addAll(visionCompactQueries)
            add("lampara")
            add("cojin")
          }).distinctBy { UnitPriceNormalizer.foldAsciiLower(it) }.take(2)
        } else {
          (buildList {
            addAll(visionCompactQueries.filter { q ->
              val fq = UnitPriceNormalizer.foldAsciiLower(q)
              listOf("silla", "banqueta", "puf", "cojin", "mesa", "lampara").any { fq.contains(it) }
            })
            add("silla")
            add("cojin")
          }).distinctBy { UnitPriceNormalizer.foldAsciiLower(it) }.take(2)
        }

    fun roomGroundedReason(storeName: String, isLive: Boolean): String =
        buildString {
          if (isLive) append("En stock hoy en $storeName Bolivia. ")
          if (subjectRef != null) {
            append("Elegido para armonizar con $subjectRef ($paletteShort).")
          } else {
            append("Combina con tu espacio $styleLabelEs en paleta $paletteShort.")
          }
          if (rationaleSnippet.isNotBlank() && isLive) {
            append(" ${rationaleSnippet.take(140)}")
          }
        }

    val liveMulticenterOffers =
        if (allowLiveDismac && (lockedMerchants.isEmpty() || "multicenter" in lockedMerchants)) {
          multicenterQueries
              .flatMap { q ->
                runCatching { multiMarketComparator.queryMulticenterLivePolite(city, q, roomDecorOnly = true) }
                    .getOrDefault(emptyList())
              }
              .distinctBy { it.officialProductUrl }
              .filter { budgetMinor == null || it.priceMinor <= budgetMinor }
              .take(3)
              .map { live ->
                LifestyleStoreOfferDto(
                    offerId = "mlt-live-${live.sku}",
                    merchantId = "multicenter",
                    merchantDisplayName = "Multicenter",
                    titleEs = live.sanitizedTitle,
                    categoryLabelEs = if (isDecorFocus) "Decoración (en línea)" else "Sillas y Sala (en línea)",
                    priceMinor = live.priceMinor,
                    deliveryFeeMinor = live.deliveryFeeMinor,
                    totalDeliveredMinor = live.totalDeliveredMinor,
                    matchReasonEs = roomGroundedReason("Multicenter", isLive = true),
                    attributesBadgeEs = live.attributesBadgeEs,
                    dataSourceBadgeEs = live.dataSourceBadgeEs,
                    officialUrl = live.officialProductUrl,
                    normalizedUnitLabelEs = lifestyleUnitLabel(live.sanitizedTitle, live.priceMinor),
                )
              }
        } else {
          emptyList()
        }

    val liveCasaideasOffers =
        if (allowLiveDismac && (lockedMerchants.isEmpty() || "casaideas" in lockedMerchants)) {
          casaideasQueries
              .flatMap { q ->
                runCatching { multiMarketComparator.queryCasaideasLivePolite(city, q, roomDecorOnly = true) }
                    .getOrDefault(emptyList())
              }
              .distinctBy { it.officialProductUrl }
              .filter { budgetMinor == null || it.priceMinor <= budgetMinor }
              .take(3)
              .map { live ->
                LifestyleStoreOfferDto(
                    offerId = "cas-live-${live.sku}",
                    merchantId = "casaideas",
                    merchantDisplayName = "Casaideas",
                    titleEs = live.sanitizedTitle,
                    categoryLabelEs = if (isDecorFocus) "Iluminación y Textil (en línea)" else "Diseño y Sala (en línea)",
                    priceMinor = live.priceMinor,
                    deliveryFeeMinor = live.deliveryFeeMinor,
                    totalDeliveredMinor = live.totalDeliveredMinor,
                    matchReasonEs = roomGroundedReason("Casaideas", isLive = true),
                    attributesBadgeEs = live.attributesBadgeEs,
                    dataSourceBadgeEs = live.dataSourceBadgeEs,
                    officialUrl = live.officialProductUrl,
                    normalizedUnitLabelEs = lifestyleUnitLabel(live.sanitizedTitle, live.priceMinor),
                )
              }
        } else {
          emptyList()
        }

    val liveDismacOffers =
        if (allowLiveDismac && (lockedMerchants.isEmpty() || "dismac" in lockedMerchants)) {
          val dismacQ = if (isDecorFocus) "lampara" else "silla"
          runCatching {
                multiMarketComparator
                    .queryDismacOnlyPolite(city, dismacQ)
                    .filter { isValidDismacFurnitureOffer(it.sanitizedTitle, it.officialProductUrl, isDecorFocus) }
                    .filter { it.cashPriceMinor in 10_000L..350_000L }
                    .filter { budgetMinor == null || it.cashPriceMinor <= budgetMinor }
                    .take(2)
                    .map { live ->
                      LifestyleStoreOfferDto(
                          offerId = "dsm-live-room-${live.sku}",
                          merchantId = "dismac",
                          merchantDisplayName = "Dismac",
                          titleEs = live.sanitizedTitle,
                          categoryLabelEs = if (isDecorFocus) "Decoración (en línea)" else "Sillas y Sala (en línea)",
                          priceMinor = live.cashPriceMinor,
                          deliveryFeeMinor = live.deliveryFeeMinor,
                          totalDeliveredMinor = live.totalDeliveredMinor,
                          matchReasonEs = roomGroundedReason("Dismac", isLive = true),
                          attributesBadgeEs = "Disponible en Dismac · Estilo $styleLabelEs",
                          dataSourceBadgeEs = "Catálogo Dismac en línea · actualizado hoy",
                          officialUrl = live.officialProductUrl,
                          installmentsNoteEs =
                              if (live.cashPriceMinor >= 40_000L) "MiniCuotas Dismac disponibles" else "",
                          normalizedUnitLabelEs = lifestyleUnitLabel(live.sanitizedTitle, live.cashPriceMinor),
                      )
                    }
              }
              .getOrDefault(emptyList())
        } else {
          emptyList()
        }

    val scoredChairs =
        CURATED_CATALOG
            .filter { it.vertical == "ROOM_CHAIR" }
            .filter { lockedMerchants.isEmpty() || it.merchantId in lockedMerchants }
            .map { item ->
              var score = 0
              if (style in item.roomStyles) score += 55
              score += item.colorTags.count { paletteWords.contains(it) } * 18
              if (low.contains("cuero") && item.colorTags.any { it.contains("cuero") || it.contains("caramelo") }) score += 45
              if (budgetMinor != null && item.priceMinor <= budgetMinor) score += 30
              item to score
            }
            .sortedWith(compareByDescending<Pair<CuratedLifestyleItem, Int>> { it.second }.thenBy { it.first.priceMinor })

    val scoredDecor =
        CURATED_CATALOG
            .filter { it.vertical == "ROOM_DECOR" }
            .filter { lockedMerchants.isEmpty() || it.merchantId in lockedMerchants }
            .map { item ->
              var score = 0
              if (style in item.roomStyles) score += 40
              score += item.colorTags.count { paletteWords.contains(it) } * 12
              if (low.contains("lampara") && item.categoryLabelEs.contains("Ilumin", true)) score += 45
              if (low.contains("cojin") && item.titleEs.contains("Cojin", true)) score += 45
              if (low.contains("mesa") && item.categoryLabelEs.contains("Mesa", true)) score += 45
              if (low.contains("alfombra") && item.titleEs.contains("Alfombra", true)) score += 45
              if (budgetMinor != null && item.priceMinor <= budgetMinor) score += 25
              item to score
            }
            .sortedWith(compareByDescending<Pair<CuratedLifestyleItem, Int>> { it.second }.thenBy { it.first.priceMinor })

    val chairPool =
        if (budgetMinor != null) {
          scoredChairs.filter { it.first.priceMinor <= budgetMinor }.ifEmpty { scoredChairs.take(3) }
        } else {
          scoredChairs
        }
    val decorPool =
        if (budgetMinor != null) {
          scoredDecor.filter { it.first.priceMinor <= budgetMinor }.ifEmpty { scoredDecor.take(3) }
        } else {
          scoredDecor
        }

    val combined: List<LifestyleStoreOfferDto> =
        if (isDecorFocus) {
          val mltDecor = decorPool.filter { it.first.merchantId == "multicenter" }.take(2).map { toOfferDto(it.first) }
          val casDecor = decorPool.filter { it.first.merchantId == "casaideas" }.take(4).map { toOfferDto(it.first) }
          val otherDecor = decorPool.filter { it.first.merchantId !in setOf("multicenter", "casaideas") }.take(2).map { toOfferDto(it.first) }
          (liveCasaideasOffers.take(2) + liveMulticenterOffers.take(2) + liveDismacOffers.take(1) + mltDecor + casDecor + otherDecor)
              .distinctBy { UnitPriceNormalizer.foldAsciiLower(it.titleEs).take(26) }
              .take(6)
        } else {
          val pickedMulticenter = chairPool.filter { it.first.merchantId == "multicenter" }.take(3).map { toOfferDto(it.first) }
          val pickedCasaideas =
              if (budgetMinor != null) {
                (chairPool.filter { it.first.merchantId == "casaideas" }.take(2) +
                    decorPool.filter { it.first.merchantId == "casaideas" }.take(1))
                    .map { toOfferDto(it.first) }
              } else {
                (chairPool.filter { it.first.merchantId == "casaideas" }.take(1) +
                    decorPool.filter { it.first.merchantId == "casaideas" }.take(2))
                    .map { toOfferDto(it.first) }
              }
          val pickedDismacCurated = chairPool.filter { it.first.merchantId == "dismac" }.take(2).map { toOfferDto(it.first) }

          val rawList =
              if (style == "INDUSTRIAL_CONTEMPORANEO") {
                (liveMulticenterOffers.take(2) + liveDismacOffers.take(1) + chairPool.take(4).map { toOfferDto(it.first) } + pickedDismacCurated + pickedCasaideas)
              } else {
                (liveMulticenterOffers.take(2) + liveCasaideasOffers.take(2) + liveDismacOffers.take(1) +
                    pickedMulticenter.take(2) + pickedDismacCurated.take(1) + pickedCasaideas + pickedMulticenter.drop(2))
              }
          rawList
              .distinctBy { UnitPriceNormalizer.foldAsciiLower(it.titleEs).take(26) }
              .let { list ->
                if (budgetMinor != null) list.filter { it.priceMinor <= budgetMinor }.ifEmpty { list }
                else list
              }
              .take(6)
        }

    val activeStoresDisplay =
        combined.map { it.merchantDisplayName }.distinct().ifEmpty {
          listOf("Casaideas", "Multicenter", "Dismac").filter { s ->
            lockedMerchants.isEmpty() || s.lowercase() in lockedMerchants
          }.ifEmpty { listOf("Casaideas", "Multicenter", "Dismac") }
        }
    val budgetClause = budgetMinor?.let { " con tope máximo de ${UnitPriceNormalizer.formatBsComma(it)} por producto" }.orEmpty()
    val budgetHeadline = budgetMinor?.let { " hasta ${UnitPriceNormalizer.formatBsComma(it)}" }.orEmpty()
    val harmonyTip =
        when {
          rationaleSnippet.isNotBlank() -> rationaleSnippet
          isDecorFocus ->
              "te seleccioné lámparas de luz cálida (2700K–3000K), cojines con textura natural, alfombra y mesa auxiliar en ${activeStoresDisplay.joinToString(" y ")} para vestir tu sala sin recargarla."
          style == "INDUSTRIAL_CONTEMPORANEO" ->
              "te convienen sillas con cuero ecológico caramelo, madera natural y estructuras en negro mate en ${activeStoresDisplay.joinToString(" y ")} para lograr carácter moderno sin enfriar el ambiente."
          style == "MODERNO_MINIMALISTA" ->
              "te convienen líneas limpias en gris piedra, marfil o madera haya clara en ${activeStoresDisplay.joinToString(" y ")}, acompañadas de una lámpara de luz cálida para dar equilibrio."
          else ->
              "te convienen sillas, poltronas y banquetas en madera clara con tapices lino beige, gris perla o bouclé marfil en ${activeStoresDisplay.joinToString(" y ")}, más textiles neutros que unan el sofá con el espacio."
        }
    val diagnosis =
        if (hasPhoto) {
          "Analicé tu foto (${subjectRef ?: "tu sala"}) y detecté estilo $styleLabelEs con paleta en ${paletteDisplay.joinToString(", ")}$budgetClause. $harmonyTip"
        } else if (subjectRef != null) {
          "Tomando en cuenta tu espacio ($subjectRef) en estilo $styleLabelEs (${paletteDisplay.joinToString(", ")})$budgetClause: $harmonyTip"
        } else {
          "Para una sala de estilo $styleLabelEs (${paletteDisplay.joinToString(", ")})$budgetClause, $harmonyTip"
        }

    val headlineEs =
        when {
          isDecorFocus ->
              "Lámparas, cojines y mesas auxiliares para tu sala$budgetHeadline (${activeStoresDisplay.joinToString(" · ")})"
          budgetMinor != null ->
              "Sillas $styleLabelEs para tu sala$budgetHeadline (${activeStoresDisplay.joinToString(" · ")})"
          style == "INDUSTRIAL_CONTEMPORANEO" ->
              "Sillas estilo Industrial Contemporáneo en cuero y metal (${activeStoresDisplay.joinToString(" · ")})"
          else ->
              "Sillas y decoración que combinan con tu sala (${activeStoresDisplay.joinToString(" · ")})"
        }
    val tags =
        buildList {
          add(if (isDecorFocus) "Iluminación y textiles" else styleLabelEs)
          if (budgetMinor != null) add("Hasta ${UnitPriceNormalizer.formatBsComma(budgetMinor)}")
          addAll(paletteDisplay)
        }.distinct().take(4)

    return LifestyleConciergePlanDto(
        mode = "ROOM_DECOR_MATCHER",
        city = city,
        headlineEs = headlineEs,
        visualOrProfileDiagnosisEs = diagnosis,
        detectedTagsEs = tags,
        storesConsultedEs = activeStoresDisplay,
        budgetTargetMinor = budgetMinor,
        recommendations = combined,
        hasUploadedPhoto = hasPhoto,
        engineUsed = analysis.engineUsed,
    )
  }

  private fun buildSecretSantaGiftPlan(
      city: BoliviaCityCode,
      rawText: String,
      analysis: LifestyleVisionAnalysis,
      budgetMinorOpt: Long?,
      hasPhoto: Boolean,
      allowLiveDismac: Boolean,
      maximizeFullBudget: Boolean = false,
      lockedMerchants: Set<String> = emptySet(),
  ): LifestyleConciergePlanDto {
    val budgetMinor = (budgetMinorOpt ?: 25_000L).coerceIn(5_000L, 500_000L)
    val low = UnitPriceNormalizer.foldAsciiLower(rawText)
    val detectedInterests =
        (analysis.giftInterests + extractGiftInterests(low))
            .map { UnitPriceNormalizer.foldAsciiLower(it).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty { listOf("minimalista", "cafe", "hogar") }

    val scoredAffordable =
        CURATED_CATALOG
            .filter { it.priceMinor <= budgetMinor }
            .filter { lockedMerchants.isEmpty() || it.merchantId in lockedMerchants }
            .filter { it.vertical == "GIFT_GENERAL" || it.vertical == "PERFUME" || it.vertical == "ROOM_DECOR" }
            .map { item ->
              var score = 0
              for (interest in detectedInterests) {
                if (interest in item.giftTags) score += 35
                if (UnitPriceNormalizer.foldAsciiLower(item.titleEs).contains(interest)) score += 20
              }
              // Prefer items that sit comfortably in the sweet spot (40% to 98% of budget) for hero gifts
              val ratio = item.priceMinor.toDouble() / budgetMinor.toDouble()
              if (ratio in 0.45..0.98) score += 12
              if (item.vertical == "GIFT_GENERAL") score += 10
              item to score
            }
            .sortedWith(compareByDescending<Pair<CuratedLifestyleItem, Int>> { it.second }.thenByDescending { it.first.priceMinor })

    val topItems = scoredAffordable.take(8).map { it.first }
    val combos = mutableListOf<GiftComboProposalDto>()
    val usedComboSignatures = mutableSetOf<String>()

    fun tryAddCombo(label: String, title: String, why: String, items: List<CuratedLifestyleItem>) {
      if (items.isEmpty()) return
      val total = items.sumOf { it.priceMinor }
      if (total > budgetMinor) return
      val sig = items.map { it.id }.sorted().joinToString("+")
      if (!usedComboSignatures.add(sig)) return
      val rem = budgetMinor - total
      combos.add(
          GiftComboProposalDto(
              comboId = "gift_combo_${combos.size + 1}",
              optionLabelEs = label,
              titleEs = title,
              whyItFitsEs = why,
              items = items.map { toOfferDto(it) },
              totalPriceMinor = total,
              budgetTargetMinor = budgetMinor,
              remainingBudgetMinor = rem,
              withinBudget = true,
          ))
    }

    // Strategy 0 (when maximizeFullBudget or budget >= Bs 320): Best 3-item curated gift box maximizing budget utilization strictly <= budgetMinor!
    if ((maximizeFullBudget || budgetMinor >= 32_000L) && topItems.size >= 3) {
      var bestTriple: Triple<CuratedLifestyleItem, CuratedLifestyleItem, CuratedLifestyleItem>? = null
      var bestTripleTotal = 0L
      var bestTripleScore = -1L
      for (i in topItems.indices) {
        for (j in (i + 1) until topItems.size) {
          for (k in (j + 1) until topItems.size) {
            val a = topItems[i]
            val b = topItems[j]
            val c = topItems[k]
            val sum = a.priceMinor + b.priceMinor + c.priceMinor
            if (sum <= budgetMinor && sum > bestTripleTotal) {
              val tagHits = (a.giftTags + b.giftTags + c.giftTags).intersect(detectedInterests.toSet()).size
              val sc = sum + (tagHits * 1_500L)
              if (sc > bestTripleScore) {
                bestTripleScore = sc
                bestTripleTotal = sum
                bestTriple = Triple(a, b, c)
              }
            }
          }
        }
      }
      if (bestTriple != null && (maximizeFullBudget || bestTripleTotal >= (budgetMinor * 80L) / 100L)) {
        val (a, b, c) = bestTriple
        val utilPct = ((bestTripleTotal * 100L) / budgetMinor).toInt()
        tryAddCombo(
            label = "Opción 1 · Caja completa ($utilPct% de tu presupuesto)",
            title = "${a.merchantDisplayName} + ${b.merchantDisplayName} + ${c.merchantDisplayName}: trío completo",
            why = "Aprovecha el $utilPct% de tu presupuesto de ${UnitPriceNormalizer.formatBsComma(budgetMinor)} combinando 3 detalles alineados a sus gustos (${detectedInterests.take(3).joinToString(", ")}).",
            items = listOf(a, b, c),
        )
      }
    }

    // Strategy 1: Best 2-item smart combo strictly <= budgetMinor (maximizes perceived value & covers multiple tastes!)
    var bestPair: Pair<CuratedLifestyleItem, CuratedLifestyleItem>? = null
    var bestPairScore = -1
    for (i in topItems.indices) {
      for (j in (i + 1) until topItems.size) {
        val a = topItems[i]
        val b = topItems[j]
        val sum = a.priceMinor + b.priceMinor
        if (sum <= budgetMinor) {
          val combinedTags = (a.giftTags + b.giftTags).intersect(detectedInterests.toSet()).size
          val storeBonus = if (a.merchantId == b.merchantId) 15 else 8
          val fillBonus = ((sum.toDouble() / budgetMinor.toDouble()) * 25).toInt()
          val s = combinedTags * 30 + storeBonus + fillBonus
          if (s > bestPairScore) {
            bestPairScore = s
            bestPair = a to b
          }
        }
      }
    }
    if (bestPair != null) {
      val (a, b) = bestPair
      val sameStore = a.merchantId == b.merchantId
      tryAddCombo(
          label = "Opción 1 · Combo ganador (2 detalles)",
          title = "${a.titleEs.substringBefore(" 600").substringBefore(" 380")} + ${b.titleEs.substringBefore(" 380")}",
          why =
              if (sameStore) {
                "Compras ambos en un solo viaje a ${a.merchantDisplayName}: combinan perfecto con sus gustos (${detectedInterests.take(3).joinToString(", ")}) y aprovechas bien tu tope."
              } else {
                "Mezcla dos tiendas (${a.merchantDisplayName} + ${b.merchantDisplayName}) para armar un regalo completo que se siente mucho más pensado."
              },
          items = listOf(a, b),
      )
    }

    // Strategy 2: Second distinct 2-item combo (different lead item or different store)
    var secondPair: Pair<CuratedLifestyleItem, CuratedLifestyleItem>? = null
    var secondPairScore = -1
    for (i in topItems.indices) {
      for (j in (i + 1) until topItems.size) {
        val a = topItems[i]
        val b = topItems[j]
        val sig = listOf(a.id, b.id).sorted().joinToString("+")
        if (sig in usedComboSignatures) continue
        val sum = a.priceMinor + b.priceMinor
        if (sum <= budgetMinor && a.id != bestPair?.first?.id) {
          val combinedTags = (a.giftTags + b.giftTags).intersect(detectedInterests.toSet()).size
          val diversityBonus = if (a.merchantId != bestPair?.first?.merchantId) 20 else 5
          val fillBonus = ((sum.toDouble() / budgetMinor.toDouble()) * 20).toInt()
          val s = combinedTags * 25 + diversityBonus + fillBonus
          if (s > secondPairScore) {
            secondPairScore = s
            secondPair = a to b
          }
        }
      }
    }
    if (secondPair != null) {
      val (a, b) = secondPair
      tryAddCombo(
          label = "Opción 2 · Combo alternativo",
          title = "${a.merchantDisplayName} + ${b.merchantDisplayName}: dúo curado",
          why = "Alternativa equilibrada que cubre otro ángulo de sus intereses sin pasarte ni un boliviano.",
          items = listOf(a, b),
      )
    }

    // Strategy 3: Strongest single hero gift strictly <= budgetMinor (from a different store if possible)
    val heroCandidates =
        topItems
            .filter { item -> usedComboSignatures.none { it == item.id } }
            .sortedByDescending { item ->
              val diffStore = if (combos.none { c -> c.items.any { it.merchantId == item.merchantId } }) 35 else 0
              val matchCount = item.giftTags.intersect(detectedInterests.toSet()).size * 25
              diffStore + matchCount + ((item.priceMinor.toDouble() / budgetMinor.toDouble()) * 20).toInt()
            }
    for (hero in heroCandidates) {
      if (combos.size >= 3) break
      tryAddCombo(
          label = "Opción ${combos.size + 1} · Regalo protagonista (1 solo ítem)",
          title = "${hero.titleEs} (${hero.merchantDisplayName})",
          why = hero.matchPitchEs,
          items = listOf(hero),
      )
    }

    // Ensure individual recommendation list contains all items from the combos + extra affordable picks
    val comboItemIds = combos.flatMap { c -> c.items.map { it.offerId } }.toSet()
    val recOffers =
        (combos.flatMap { it.items } +
            topItems.filter { it.id !in comboItemIds }.map { toOfferDto(it) })
            .distinctBy { it.offerId }
            .filter { it.priceMinor <= budgetMinor }
            .take(8)

    val storesUsed = recOffers.map { it.merchantDisplayName }.distinct().ifEmpty { listOf("Casaideas", "Cosmet", "Multicenter", "Dismac") }
    val interestLabels = detectedInterests.map { formatInterestLabelEs(it) }.take(4)
    val diagnosis =
        "Con tu presupuesto máximo de ${UnitPriceNormalizer.formatBsComma(budgetMinor)} y gustos en ${interestLabels.joinToString(", ")}, armé ${combos.size} propuestas cerradas entre ${storesUsed.joinToString(", ")}. Todas cumplen estrictamente tu tope y muestran cuánto dinero te sobra."

    return LifestyleConciergePlanDto(
        mode = "SECRET_SANTA_GIFT",
        city = city,
        headlineEs = "3 ideas de Amigo Secreto hasta ${UnitPriceNormalizer.formatBsComma(budgetMinor)}",
        visualOrProfileDiagnosisEs = diagnosis,
        detectedTagsEs = (listOf("Tope ${UnitPriceNormalizer.formatBsComma(budgetMinor)}") + interestLabels).distinct().take(5),
        storesConsultedEs = storesUsed,
        budgetTargetMinor = budgetMinor,
        recommendations = recOffers,
        giftCombos = combos.take(3),
        hasUploadedPhoto = hasPhoto,
        engineUsed = analysis.engineUsed,
    )
  }

  private fun buildStoreSearchUrl(merchantId: String, titleEs: String): String {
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
      "casaideas" -> "https://www.casaideas.com.bo/search/$enc"
      "dismac" -> "https://www.dismac.com.bo/catalogsearch/result/?q=$enc"
      "cosmet" -> "https://www.cosmet.com.bo/categorias-fragancias"
      else -> OFFICIAL_URLS[merchantId] ?: "https://www.casaideas.com.bo"
    }
  }

  private fun effectiveItemPriceMinor(item: CuratedLifestyleItem): Long =
      item.usdRefPrice?.let { usdStr ->
        runCatching {
          multiMarketComparator.fxRateService.convertUsdToBobMinorHalfEven(BigDecimal(usdStr))
        }.getOrNull()
      } ?: item.priceMinor

  private fun toOfferDto(item: CuratedLifestyleItem): LifestyleStoreOfferDto {
    val delivery = DELIVERY_FEE_BY_STORE_MINOR[item.merchantId] ?: 2_000L
    val effectivePrice = effectiveItemPriceMinor(item)
    val fxBadgeSuffix =
        item.usdRefPrice?.let { usdStr ->
          val fx = multiMarketComparator.fxRateService.currentQuote()
          " · USD $usdStr · ${fx.shortBadgeEs}"
        }.orEmpty()
    val resolvedUrl =
        if (item.officialUrl.isBlank() ||
            item.officialUrl in OFFICIAL_URLS.values ||
            item.officialUrl == "https://www.multicenter.com.bo") {
          buildStoreSearchUrl(item.merchantId, item.titleEs)
        } else {
          item.officialUrl
        }
    return LifestyleStoreOfferDto(
        offerId = item.id,
        merchantId = item.merchantId,
        merchantDisplayName = item.merchantDisplayName,
        titleEs = item.titleEs,
        categoryLabelEs = item.categoryLabelEs,
        priceMinor = effectivePrice,
        deliveryFeeMinor = delivery,
        totalDeliveredMinor = Math.addExact(effectivePrice, delivery),
        matchReasonEs = item.matchPitchEs,
        attributesBadgeEs = "${item.attributesBadgeEs}$fxBadgeSuffix",
        dataSourceBadgeEs = STORE_BADGES[item.merchantId] ?: "Referencia catálogo Bolivia",
        officialUrl = resolvedUrl,
        installmentsNoteEs =
            if (item.merchantId == "dismac" && effectivePrice >= 40_000L) "MiniCuotas Dismac disponibles" else "",
        normalizedUnitLabelEs = lifestyleUnitLabel(item.titleEs, effectivePrice),
    )
  }

  private fun lifestyleUnitLabel(titleEs: String, priceMinor: Long): String {
    val q = UnitPriceNormalizer.quote(titleEs, priceMinor)
    return if (q.presentation.measureDeclaredInTitle) q.normalizedUnitLabelEs else ""
  }

  private fun extractGiftInterests(low: String): List<String> =
      GIFT_INTEREST_SYNONYMS.entries
          .filter { (_, kws) -> kws.any { low.contains(it) } }
          .map { it.key }

  private fun formatInterestLabelEs(tag: String): String =
      when (tag) {
        "cafe" -> "Café"
        "te" -> "Té e infusiones"
        "lectura" -> "Lectura"
        "escritorio" -> "Escritorio y orden"
        "minimalista" -> "Diseño minimalista"
        "plantas" -> "Plantas y naturaleza"
        "decoracion" -> "Decoración de hogar"
        "perfume" -> "Perfumería y aromas"
        "skincare" -> "Skincare y relax"
        "vino" -> "Vino y picadas"
        "asado" -> "Cocina y parrilla"
        "musica" -> "Música y audio"
        "tech" -> "Tecnología"
        "viaje" -> "Viajes y deporte"
        "practico" -> "Detalles prácticos"
        else -> tag.replaceFirstChar { it.uppercase() }
      }

  private fun extractFlexibleBudgetBob(rawText: String): Long? {
    aiBrain.extractBudgetBob(rawText)?.let { return it }
    val re =
        Regex(
            "(?:tengo|presupuesto|monto|tope|hasta|maximo|máximo|con|unos?)\\s*(?:de\\s+)?(?:Bs\\.?\\s*)?(\\d{2,5})(?:\\s*(?:bs\\.?|bolivianos?))?",
            RegexOption.IGNORE_CASE,
        )
    return re.find(rawText)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it in 30L..50_000L }
  }
}
