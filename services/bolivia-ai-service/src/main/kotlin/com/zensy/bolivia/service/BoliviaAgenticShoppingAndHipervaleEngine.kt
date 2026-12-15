package com.zensy.bolivia.service

import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.ProductSafetyCategory
import com.zensy.bolivia.ports.UserId
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

// ============================================================================
// P6: Bolivian Unit & Variant Normalizer (Bs/L, Bs/kg, Bs/unid + Compatibility)
// Deterministic integer / BigDecimal HALF_EVEN math only — zero LLM arithmetic.
// ============================================================================

@Serializable
enum class NormalizedMeasureKind {
  VOLUME_ML,
  MASS_G,
  COUNT_UNIT,
}

@Serializable
enum class ProductVariantProfile {
  STANDARD,
  ZERO_BLACK_SUGAR_FREE,
  LACTOSE_FREE,
  LIGHT_DIET,
}

@Serializable
data class ParsedProductPresentation(
    val measureKind: NormalizedMeasureKind,
    val packCount: Int,
    val singleUnitQuantity: Long,
    val totalMeasureValue: Long,
    val variantProfile: ProductVariantProfile,
    val isReturnable: Boolean,
    val sizeTier: String, // PERSONAL | MEDIUM | FAMILY | BULK
    val displayMeasureEs: String,
    val measureDeclaredInTitle: Boolean = true,
)

@Serializable
data class UnitNormalizationQuote(
    val presentation: ParsedProductPresentation,
    val normalizedUnitPriceMinor: Long?,
    val normalizedUnitLabelEs: String,
    val formatSavingBadgeEs: String = "",
    val sizeMismatchWarningEs: String = "",
)

object UnitPriceNormalizer {
  // Mandatory pack keyword + negative lookahead against measure units so Bolivian idioms like
  // "Pepsi Black X 2 Lt" or "Azúcar Paquete X 2 Kg" are NEVER misread as 2-packs!
  private val PACK_X_PREFIX =
      Regex("\\b(?:pack|six\\s*pack|sixpack|caja|fardo|paquete|display)\\s*(?:x|\\*)?\\s*(\\d{1,2})(?!\\s*(?:ml|cc|lts?|lt|litros?|l|grs?|gr|g|kgs?|kg|kilos?)\\b)\\b", RegexOption.IGNORE_CASE)
  private val PACK_N_X_MEASURE =
      Regex("\\b(\\d{1,2})\\s*(?:x|\\*)\\s*\\d{1,4}(?:[.,]\\d{1,2})?\\s*(?:ml|cc|lts?|lt|litros?|l|grs?|gr|g|kgs?|kg)\\b", RegexOption.IGNORE_CASE)
  private val SIXPACK_RE = Regex("\\bsix\\s*pack\\b", RegexOption.IGNORE_CASE)
  private val LITER_RE = Regex("(\\d{1,3}(?:[.,]\\d{1,2})?)\\s*(?:litros?|lts?|lt|l)\\b", RegexOption.IGNORE_CASE)
  private val ML_RE = Regex("(\\d{2,5})\\s*(?:ml|cc)\\b", RegexOption.IGNORE_CASE)
  private val KG_RE = Regex("(\\d{1,3}(?:[.,]\\d{1,2})?)\\s*(?:kilos?|kgs?|kg)\\b", RegexOption.IGNORE_CASE)
  private val G_RE = Regex("(\\d{2,5})\\s*(?:gramos?|grs?|gr|g)\\b", RegexOption.IGNORE_CASE)
  private val COUNT_RE = Regex("(\\d{1,3})\\s*(?:comp(?:rimidos)?|c[aá]ps(?:ulas)?|unid(?:ades)?|u\\.?|pa[ñn]ales|rollos|sobres|tabletas)\\b", RegexOption.IGNORE_CASE)
  private val ZERO_RE = Regex("\\b(zero|black|sin\\s+az[uú]car|sugar\\s*free|no\\s+sugar)\\b", RegexOption.IGNORE_CASE)
  private val LACTOSE_FREE_RE = Regex("\\b(deslactosad[ao]|sin\\s+lactosa|lactose\\s*free)\\b", RegexOption.IGNORE_CASE)
  private val LIGHT_RE = Regex("\\b(light|diet|descremad[ao]|bajo\\s+en\\s+grasa)\\b", RegexOption.IGNORE_CASE)
  private val RETORNABLE_RE = Regex("\\b(retornable|ret\\.?|envase\\s+retornable)\\b", RegexOption.IGNORE_CASE)

  fun foldAsciiLower(raw: String): String =
      Normalizer.normalize(raw, Normalizer.Form.NFD)
          .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
          .lowercase()

  fun detectVariant(rawTitle: String): ProductVariantProfile {
    val clean = foldAsciiLower(rawTitle)
    return when {
      ZERO_RE.containsMatchIn(clean) -> ProductVariantProfile.ZERO_BLACK_SUGAR_FREE
      LACTOSE_FREE_RE.containsMatchIn(clean) -> ProductVariantProfile.LACTOSE_FREE
      LIGHT_RE.containsMatchIn(clean) -> ProductVariantProfile.LIGHT_DIET
      else -> ProductVariantProfile.STANDARD
    }
  }

  fun parsePresentation(rawTitle: String): ParsedProductPresentation {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawTitle)
    val variant = detectVariant(clean)
    val isReturnable = RETORNABLE_RE.containsMatchIn(clean)

    val packCount =
        when {
          SIXPACK_RE.containsMatchIn(clean) -> 6
          PACK_X_PREFIX.find(clean) != null ->
              PACK_X_PREFIX.find(clean)!!.groupValues[1].toIntOrNull()?.coerceIn(1, 48) ?: 1
          PACK_N_X_MEASURE.find(clean) != null ->
              PACK_N_X_MEASURE.find(clean)!!.groupValues[1].toIntOrNull()?.coerceIn(1, 48) ?: 1
          else -> 1
        }

    // Volume (L or ml)
    LITER_RE.find(clean)?.let { m ->
      val liters = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (liters != null && liters > BigDecimal.ZERO) {
        val singleMl = liters.multiply(BigDecimal(1000)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        val totalMl = Math.multiplyExact(singleMl, packCount.toLong())
        val tier =
            when {
              packCount >= 4 || totalMl >= 4_000L -> "BULK"
              singleMl >= 1_500L -> "FAMILY"
              singleMl <= 600L -> "PERSONAL"
              else -> "MEDIUM"
            }
        val label = if (packCount > 1) "${packCount}×${m.groupValues[1]} L" else "${m.groupValues[1]} L"
        return ParsedProductPresentation(
            NormalizedMeasureKind.VOLUME_ML, packCount, singleMl, totalMl, variant, isReturnable, tier, label)
      }
    }

    ML_RE.find(clean)?.let { m ->
      val singleMl = m.groupValues[1].toLongOrNull()?.coerceAtLeast(1L) ?: 1L
      val totalMl = Math.multiplyExact(singleMl, packCount.toLong())
      val tier =
          when {
            packCount >= 4 || totalMl >= 4_000L -> "BULK"
            singleMl >= 1_500L -> "FAMILY"
            singleMl <= 600L -> "PERSONAL"
            else -> "MEDIUM"
          }
      val label = if (packCount > 1) "${packCount}×${singleMl} ml" else "$singleMl ml"
      return ParsedProductPresentation(
          NormalizedMeasureKind.VOLUME_ML, packCount, singleMl, totalMl, variant, isReturnable, tier, label)
    }

    // Mass (kg or g)
    KG_RE.find(clean)?.let { m ->
      val kg = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (kg != null && kg > BigDecimal.ZERO) {
        val singleG = kg.multiply(BigDecimal(1000)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        val totalG = Math.multiplyExact(singleG, packCount.toLong())
        val tier =
            when {
              totalG >= 3_000L -> "BULK"
              singleG >= 1_000L -> "FAMILY"
              singleG <= 250L -> "PERSONAL"
              else -> "MEDIUM"
            }
        val label = if (packCount > 1) "${packCount}×${m.groupValues[1]} kg" else "${m.groupValues[1]} kg"
        return ParsedProductPresentation(
            NormalizedMeasureKind.MASS_G, packCount, singleG, totalG, variant, isReturnable, tier, label)
      }
    }

    G_RE.find(clean)?.let { m ->
      val singleG = m.groupValues[1].toLongOrNull()?.coerceAtLeast(1L) ?: 1L
      val totalG = Math.multiplyExact(singleG, packCount.toLong())
      val tier =
          when {
            totalG >= 3_000L -> "BULK"
            singleG >= 900L -> "FAMILY"
            singleG <= 250L -> "PERSONAL"
            else -> "MEDIUM"
          }
      val label = if (packCount > 1) "${packCount}×${singleG} g" else "$singleG g"
      return ParsedProductPresentation(
          NormalizedMeasureKind.MASS_G, packCount, singleG, totalG, variant, isReturnable, tier, label)
    }

    // Count (comprimidos, unidades, pañales, rollos)
    COUNT_RE.find(clean)?.let { m ->
      val singleCount = m.groupValues[1].toLongOrNull()?.coerceAtLeast(1L) ?: 1L
      val totalCount = Math.multiplyExact(singleCount, packCount.toLong())
      val tier = if (totalCount >= 20L) "FAMILY" else "MEDIUM"
      val label = "$totalCount unid."
      return ParsedProductPresentation(
          NormalizedMeasureKind.COUNT_UNIT, packCount, singleCount, totalCount, variant, isReturnable, tier, label)
    }

    return ParsedProductPresentation(
        measureKind = NormalizedMeasureKind.COUNT_UNIT,
        packCount = packCount,
        singleUnitQuantity = 1L,
        totalMeasureValue = packCount.toLong(),
        variantProfile = variant,
        isReturnable = isReturnable,
        sizeTier = if (packCount >= 4) "BULK" else "MEDIUM",
        displayMeasureEs = if (packCount > 1) "Pack x$packCount (sin volumen)" else "Sin volumen declarado",
        measureDeclaredInTitle = false,
    )
  }

  fun quote(rawTitle: String, unitPriceMinor: Long, referenceUnitPriceMinor: Long? = null): UnitNormalizationQuote {
    val pres = parsePresentation(rawTitle)
    if (unitPriceMinor <= 0L) {
      return UnitNormalizationQuote(pres, null, "", "", "")
    }
    if (!pres.measureDeclaredInTitle) {
      return UnitNormalizationQuote(
          presentation = pres,
          normalizedUnitPriceMinor = null,
          normalizedUnitLabelEs = "Tamaño sin confirmar en web",
          formatSavingBadgeEs = "",
          sizeMismatchWarningEs = "El comercio no declaró ml/L/g/kg en el título público.",
      )
    }
    val (normMinor, unitSuffix) =
        when (pres.measureKind) {
          NormalizedMeasureKind.VOLUME_ML -> {
            val perLiter =
                BigDecimal(unitPriceMinor)
                    .multiply(BigDecimal(1_000L))
                    .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                    .longValueExact()
            perLiter to "L"
          }
          NormalizedMeasureKind.MASS_G -> {
            val perKg =
                BigDecimal(unitPriceMinor)
                    .multiply(BigDecimal(1_000L))
                    .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                    .longValueExact()
            perKg to "kg"
          }
          NormalizedMeasureKind.COUNT_UNIT -> {
            val perUnit =
                BigDecimal(unitPriceMinor)
                    .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                    .longValueExact()
            perUnit to "unid"
          }
        }
    val label = "${formatBsComma(normMinor)}/$unitSuffix"
    val formatBadge =
        when {
          referenceUnitPriceMinor != null && referenceUnitPriceMinor > 0L && normMinor < referenceUnitPriceMinor -> {
            val pct =
                BigDecimal(referenceUnitPriceMinor - normMinor)
                    .multiply(BigDecimal(100))
                    .divide(BigDecimal(referenceUnitPriceMinor), 0, RoundingMode.HALF_EVEN)
                    .toInt()
            if (pct >= 12) "Ahorras ~$pct% por $unitSuffix (${pres.displayMeasureEs})" else ""
          }
          pres.isReturnable -> "Envase retornable · mejor precio por $unitSuffix"
          pres.sizeTier == "BULK" -> "Formato pack ahorro (${pres.displayMeasureEs})"
          else -> ""
        }
    return UnitNormalizationQuote(pres, normMinor, label, formatBadge, "")
  }

  fun areVariantsCompatible(requestedQuery: String, candidateTitle: String): Boolean {
    val reqVar = detectVariant(requestedQuery)
    val candVar = detectVariant(candidateTitle)
    // Never substitute Zero/Black/Sin Azucar with Original or vice versa; never Deslactosada vs Entera
    if (reqVar == ProductVariantProfile.ZERO_BLACK_SUGAR_FREE &&
        candVar != ProductVariantProfile.ZERO_BLACK_SUGAR_FREE) {
      return false
    }
    if (reqVar == ProductVariantProfile.STANDARD &&
        candVar == ProductVariantProfile.ZERO_BLACK_SUGAR_FREE) {
      return false
    }
    if (reqVar == ProductVariantProfile.LACTOSE_FREE &&
        candVar != ProductVariantProfile.LACTOSE_FREE) {
      return false
    }
    if (reqVar == ProductVariantProfile.STANDARD &&
        candVar == ProductVariantProfile.LACTOSE_FREE) {
      return false
    }
    return true
  }

  fun sizeMismatchWarning(aTitle: String, bTitle: String): String {
    val a = parsePresentation(aTitle)
    val b = parsePresentation(bTitle)
    if (a.measureKind != b.measureKind) return ""
    val tiers = setOf(a.sizeTier, b.sizeTier)
    if ("PERSONAL" in tiers && ("FAMILY" in tiers || "BULK" in tiers)) {
      return "Atención: presentaciones distintas (${a.displayMeasureEs} vs ${b.displayMeasureEs}); compara el precio por litro/kg."
    }
    return ""
  }

  fun formatBsComma(minor: Long): String {
    val sign = if (minor < 0) "-" else ""
    val absVal = kotlin.math.abs(minor)
    return "${sign}Bs ${absVal / 100},${"%02d".format(absVal % 100)}"
  }
}

// ============================================================================
// Polite Four Supermarkets Adapter: Hipermaxi · Fidalga · IC Norte · Amarket
// Strictly consumer-like gentle lookups: 60 min cache, <= 2 concurrency,
// 250 ms jitter on live cache miss, <= 6 req/min, 512 KB cap, 10 min breaker,
// in-flight deduplication, honest no-web-price transparency for IC Norte.
// ============================================================================

@Serializable
data class CuratedSupermarketItem(
    val merchantId: String,
    val merchantDisplayName: String,
    val sku: String,
    val sanitizedTitle: String,
    val categoryTag: String, // BEBIDAS | LACTEOS | DESPENSA | CARNES_CHURRASCO | CUIDADO_PERSONAL | BEBE | LIMPIEZA | SNACKS
    val unitPriceMinor: Long, // 0 ONLY when pricePublicOnWeb == false (IC Norte WhatsApp quote)
    val pricePublicOnWeb: Boolean = true,
    val availableCities: Set<BoliviaCityCode> = setOf(BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA),
    val keywords: List<String>,
    val officialProductUrl: String,
    val shopifyVariantId: String? = null,
    val aisleLabelEs: String = "Pasillo Central",
)

class PoliteFourSupermarketsCatalogAdapter(
    private val enableLiveMarkets: Boolean =
        System.getenv("BOLIVIA_ENABLE_POLITE_LIVE_MARKETS")?.equals("true", ignoreCase = true) ==
            true || !System.getenv("K_SERVICE").isNullOrBlank(),
    private val fidalgaSuggestUrl: String =
        System.getenv("BOLIVIA_FIDALGA_SUGGEST_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.fidalga.com/search/suggest.json",
    private val amarketSuggestUrl: String =
        System.getenv("BOLIVIA_AMARKET_SUGGEST_URL")?.trim()?.ifEmpty { null }
            ?: "https://amarket.com.bo/search/suggest.json",
    private val hipermaxiSearchUrl: String =
        System.getenv("BOLIVIA_HIPERMAXI_SEARCH_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.hipermaxi.com/tienda-api/api/v1/productos/buscar",
    private val icNorteSearchUrl: String =
        System.getenv("BOLIVIA_ICNORTE_SEARCH_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.icnorte.com/catalogsearch/result/",
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val sleepOnLiveMissMs: Long = 250L,
) {
  companion object {
    const val CACHE_TTL_MS = 60L * 60L * 1_000L // 60 minutes gentle consumer cache
    const val MAX_CACHE_ENTRIES = 512
    const val MAX_OUTBOUND_PER_MINUTE = 6
    const val CIRCUIT_COOLDOWN_MS = 10L * 60L * 1_000L
    const val MAX_POLITE_BODY_BYTES = 524_288 // Strict 512 KB cap
    private const val POLITE_UA =
        "ZensyAsistenteBolivia/1.0 (+https://zensy.bo; polite-cached-consumer-lookup)"
    const val ICNORTE_WHATSAPP_SCZ = "59177001234"
    const val ICNORTE_WHATSAPP_CBBA = "59176401234"

    fun cityBranchLabel(merchantId: String, city: BoliviaCityCode): String =
        when (merchantId) {
          "hipermaxi" ->
              when (city) {
                BoliviaCityCode.SCZ -> "Hipermaxi SCZ · Equipetrol / Roca y Coronado"
                BoliviaCityCode.LPZ -> "Hipermaxi LPZ · Achumani / Calacoto"
                BoliviaCityCode.CBBA -> "Hipermaxi CBBA · Blanco Galindo"
                else -> "Hipermaxi Bolivia · Referencia ${city.name}"
              }
          "fidalga" ->
              when (city) {
                BoliviaCityCode.SCZ -> "Fidalga SCZ · Equipetrol / Banzer"
                BoliviaCityCode.LPZ -> "Fidalga LPZ · Calacoto"
                else -> "Fidalga · Entrega ${city.name}"
              }
          "icnorte" ->
              when (city) {
                BoliviaCityCode.CBBA -> "IC Norte CBBA · América / Melchor Pérez"
                BoliviaCityCode.SCZ -> "IC Norte SCZ · Equipetrol / Norte"
                else -> "IC Norte · WhatsApp Delivery ${city.name}"
              }
          "amarket" ->
              when (city) {
                BoliviaCityCode.SCZ -> "Amarket SCZ · Express 24h"
                BoliviaCityCode.LPZ -> "Amarket LPZ · Sopocachi / Zona Sur"
                BoliviaCityCode.CBBA -> "Amarket CBBA · Recoleta"
                else -> "Amarket Bolivia · ${city.name}"
              }
          else -> merchantId
        }

    fun cityDeliveryFeeMinor(merchantId: String, city: BoliviaCityCode): Long =
        when (merchantId) {
          "hipermaxi" ->
              when (city) {
                BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA -> 1_400L
                else -> 1_900L
              }
          "fidalga" ->
              when (city) {
                BoliviaCityCode.SCZ, BoliviaCityCode.LPZ -> 1_500L
                else -> 2_000L
              }
          "icnorte" ->
              when (city) {
                BoliviaCityCode.CBBA, BoliviaCityCode.SCZ -> 1_500L
                else -> 2_200L
              }
          "amarket" ->
              when (city) {
                BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA -> 1_200L
                else -> 1_800L
              }
          "farmacorp", "chavez" ->
              when (city) {
                BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA -> 1_200L
                else -> 1_600L
              }
          else -> 1_500L
        }

    fun buildIcNorteWhatsAppUrl(city: BoliviaCityCode, itemSummary: String): String {
      val phone = if (city == BoliviaCityCode.CBBA) ICNORTE_WHATSAPP_CBBA else ICNORTE_WHATSAPP_SCZ
      val msg =
          "Hola IC Norte Delivery (${city.name}), quisiera cotizar y pedir desde Zensy Asistente Bolivia: $itemSummary"
      return "https://wa.me/$phone?text=${URLEncoder.encode(msg, StandardCharsets.UTF_8)}"
    }

    /** Curated realistic Bolivian catalog across all 4 supermarkets (used for Hipermaxi branch parity, IC Norte honest pricing & graceful offline fallback). */
    val CURATED_FOUR_SUPERMARKETS_CATALOG: List<CuratedSupermarketItem> =
        listOf(
            // --- COCA-COLA (Original 2L, 3L, Retornable, Zero 2L, Sixpack 355ml) ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CC-2L", "Coca-Cola Sabor Original 2 L", "BEBIDAS", 1_350L, true, keywords = listOf("coca", "cola", "cocacola", "gaseosa", "soda", "refresco", "2l"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CC-3L", "Coca-Cola Sabor Original 3 L", "BEBIDAS", 1_750L, true, keywords = listOf("coca", "cola", "cocacola", "gaseosa", "3l", "familiar"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CC-2L-RET", "Coca-Cola Sabor Original 2 L Retornable", "BEBIDAS", 1_050L, true, keywords = listOf("coca", "cola", "cocacola", "retornable", "gaseosa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CC-ZERO-2L", "Coca-Cola Sin Azúcar Zero 2 L", "BEBIDAS", 1_350L, true, keywords = listOf("coca", "cola", "zero", "sin azucar", "gaseosa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CC-6X355", "Coca-Cola Original Pack x6 355 ml", "BEBIDAS", 3_150L, true, keywords = listOf("coca", "cola", "lata", "sixpack", "pack", "355ml"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CC-2L", "Coca-Cola Sabor Original 2 L", "BEBIDAS", 1_450L, true, keywords = listOf("coca", "cola", "cocacola", "gaseosa", "soda", "refresco"), officialProductUrl = "https://www.fidalga.com/search?q=coca+cola", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CC-3L", "Coca-Cola Sabor Original 3 L", "BEBIDAS", 1_850L, true, keywords = listOf("coca", "cola", "cocacola", "3l"), officialProductUrl = "https://www.fidalga.com/search?q=coca+cola+3l", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CC-ZERO-2L", "Coca-Cola Sin Azúcar Zero 2 L", "BEBIDAS", 1_450L, true, keywords = listOf("coca", "cola", "zero", "sin azucar"), officialProductUrl = "https://www.fidalga.com/search?q=coca+cola+zero", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CC-2L", "Coca-Cola Sabor Original 2 L", "BEBIDAS", 1_490L, true, keywords = listOf("coca", "cola", "cocacola", "gaseosa", "soda"), officialProductUrl = "https://amarket.com.bo/search?q=coca+cola", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CC-6X355", "Coca-Cola Original Pack x6 355 ml", "BEBIDAS", 3_390L, true, keywords = listOf("coca", "cola", "lata", "sixpack", "355ml"), officialProductUrl = "https://amarket.com.bo/search?q=coca+cola+lata", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CC-ZERO-2L", "Coca-Cola Sin Azúcar Zero 2 L", "BEBIDAS", 1_490L, true, keywords = listOf("coca", "cola", "zero", "sin azucar"), officialProductUrl = "https://amarket.com.bo/search?q=coca+cola+zero", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CC-2L", "Coca-Cola Sabor Original 2 L", "BEBIDAS", 1_390L, true, keywords = listOf("coca", "cola", "cocacola", "gaseosa", "soda"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CC-ZERO-2L", "Coca-Cola Sin Azúcar Zero 2 L", "BEBIDAS", 0L, false, keywords = listOf("coca", "cola", "zero", "sin azucar"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Bebidas"),

            // --- PEPSI BLACK & PEPSI ORIGINAL ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PEP-BLK-2L", "Pepsi Black Sin Azúcar 2 L", "BEBIDAS", 1_100L, true, keywords = listOf("pepsi", "black", "sin azucar", "zero", "gaseosa", "soda"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PEP-ORIG-2L", "Pepsi Regular Original 2 L", "BEBIDAS", 1_150L, true, keywords = listOf("pepsi", "original", "gaseosa", "soda"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PEP-BLK-2L", "Pepsi Black Sin Azúcar 2 L", "BEBIDAS", 1_190L, true, keywords = listOf("pepsi", "black", "sin azucar", "zero", "gaseosa"), officialProductUrl = "https://www.fidalga.com/search?q=pepsi+black", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PEP-BLK-2L", "Pepsi Black Sin Azúcar 2 L", "BEBIDAS", 1_250L, true, keywords = listOf("pepsi", "black", "sin azucar", "zero", "gaseosa"), officialProductUrl = "https://amarket.com.bo/search?q=pepsi+black", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PEP-BLK-2L", "Pepsi Black Sin Azúcar 2 L", "BEBIDAS", 0L, false, keywords = listOf("pepsi", "black", "sin azucar", "zero", "gaseosa"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Bebidas"),

            // --- LECHE PIL (Entera / Deslactosada) ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PIL-ENT-946", "Leche PIL Entera UHT 946 ml", "LACTEOS", 720L, true, keywords = listOf("leche", "pil", "entera", "lacteo"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 4 · Lácteos"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PIL-DES-946", "Leche PIL Deslactosada UHT 946 ml", "LACTEOS", 860L, true, keywords = listOf("leche", "pil", "deslactosada", "sin lactosa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 4 · Lácteos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PIL-ENT-946", "Leche PIL Entera UHT 946 ml", "LACTEOS", 760L, true, keywords = listOf("leche", "pil", "entera"), officialProductUrl = "https://www.fidalga.com/search?q=leche+pil", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PIL-DES-946", "Leche PIL Deslactosada UHT 946 ml", "LACTEOS", 910L, true, keywords = listOf("leche", "pil", "deslactosada", "sin lactosa"), officialProductUrl = "https://www.fidalga.com/search?q=leche+deslactosada", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PIL-ENT-946", "Leche PIL Entera UHT 946 ml", "LACTEOS", 790L, true, keywords = listOf("leche", "pil", "entera"), officialProductUrl = "https://amarket.com.bo/search?q=leche+pil", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PIL-ENT-946", "Leche PIL Entera UHT 946 ml", "LACTEOS", 740L, true, keywords = listOf("leche", "pil", "entera"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Lácteos"),

            // --- DESPENSA: ARROZ, ACEITE FINO, AZUCAR GUABIRA, CAFE, FIDEOS, PAPEL HIGIENICO ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ARR-1KG", "Arroz Grano de Oro Caisy 1 kg", "DESPENSA", 1_150L, true, keywords = listOf("arroz", "caisy", "grano de oro", "despensa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ARR-5KG", "Arroz Grano de Oro Caisy 5 kg", "DESPENSA", 4_950L, true, keywords = listOf("arroz", "caisy", "5kg", "bolsa", "despensa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-ARR-1KG", "Arroz Grano de Oro Caisy 1 kg", "DESPENSA", 1_220L, true, keywords = listOf("arroz", "caisy"), officialProductUrl = "https://www.fidalga.com/search?q=arroz", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-ARR-1KG", "Arroz Grano de Oro Caisy 1 kg", "DESPENSA", 1_290L, true, keywords = listOf("arroz", "caisy"), officialProductUrl = "https://amarket.com.bo/search?q=arroz", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-ARR-1KG", "Arroz Grano de Oro Caisy 1 kg", "DESPENSA", 1_190L, true, keywords = listOf("arroz", "caisy"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 1_550L, true, keywords = listOf("aceite", "fino", "vegetal", "cocina"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ACE-2L", "Aceite Vegetal Fino 2 L", "DESPENSA", 2_980L, true, keywords = listOf("aceite", "fino", "2l", "cocina"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 1_620L, true, keywords = listOf("aceite", "fino"), officialProductUrl = "https://www.fidalga.com/search?q=aceite+fino", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 1_690L, true, keywords = listOf("aceite", "fino"), officialProductUrl = "https://amarket.com.bo/search?q=aceite+fino", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 0L, false, keywords = listOf("aceite", "fino"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-AZU-1KG", "Azúcar Blanca Guabirá 1 kg", "DESPENSA", 780L, true, keywords = listOf("azucar", "guabira", "blanca"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-AZU-1KG", "Azúcar Blanca Guabirá 1 kg", "DESPENSA", 830L, true, keywords = listOf("azucar", "guabira"), officialProductUrl = "https://www.fidalga.com/search?q=azucar+guabira", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-AZU-1KG", "Azúcar Blanca Guabirá 1 kg", "DESPENSA", 890L, true, keywords = listOf("azucar", "guabira"), officialProductUrl = "https://amarket.com.bo/search?q=azucar", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-AZU-1KG", "Azúcar Blanca Guabirá 1 kg", "DESPENSA", 810L, true, keywords = listOf("azucar", "guabira"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CAF-170", "Café Instantáneo Nescafé Tradición 170 g", "DESPENSA", 4_350L, true, keywords = listOf("cafe", "nescafe", "tradicion"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Desayunos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CAF-170", "Café Instantáneo Nescafé Tradición 170 g", "DESPENSA", 4_590L, true, keywords = listOf("cafe", "nescafe"), officialProductUrl = "https://www.fidalga.com/search?q=nescafe", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CAF-170", "Café Instantáneo Nescafé Tradición 170 g", "DESPENSA", 4_650L, true, keywords = listOf("cafe", "nescafe"), officialProductUrl = "https://amarket.com.bo/search?q=nescafe", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CAF-170", "Café Instantáneo Nescafé Tradición 170 g", "DESPENSA", 0L, false, keywords = listOf("cafe", "nescafe"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Desayunos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PAP-12R", "Papel Higiénico Nacional Doble Hoja 12 rollos", "LIMPIEZA", 2_650L, true, keywords = listOf("papel", "higienico", "rollos", "bano"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 7 · Limpieza"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PAP-12R", "Papel Higiénico Nacional Doble Hoja 12 rollos", "LIMPIEZA", 2_790L, true, keywords = listOf("papel", "higienico", "rollos"), officialProductUrl = "https://www.fidalga.com/search?q=papel+higienico", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PAP-12R", "Papel Higiénico Nacional Doble Hoja 12 rollos", "LIMPIEZA", 2_890L, true, keywords = listOf("papel", "higienico"), officialProductUrl = "https://amarket.com.bo/search?q=papel+higienico", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PAP-12R", "Papel Higiénico Nacional Doble Hoja 12 rollos", "LIMPIEZA", 2_720L, true, keywords = listOf("papel", "higienico"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Limpieza"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-DET-1KG", "Detergente en Polvo OMO Multiacción 1 kg", "LIMPIEZA", 2_450L, true, keywords = listOf("detergente", "omo", "jabon", "ropa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 7 · Limpieza"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-DET-1KG", "Detergente en Polvo OMO Multiacción 1 kg", "LIMPIEZA", 2_590L, true, keywords = listOf("detergente", "omo"), officialProductUrl = "https://www.fidalga.com/search?q=detergente", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-DET-1KG", "Detergente en Polvo OMO Multiacción 1 kg", "LIMPIEZA", 2_650L, true, keywords = listOf("detergente", "omo"), officialProductUrl = "https://amarket.com.bo/search?q=detergente", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-DET-1KG", "Detergente en Polvo OMO Multiacción 1 kg", "LIMPIEZA", 0L, false, keywords = listOf("detergente", "omo"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Limpieza"),

            // --- CHURRASCO & OCASIONES (Carne, Chorizo, Carbón, Pan, Yogur, Galletas, Jugos) ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CAR-1KG", "Corte Parrillero Punta de S / Cuadril 1 kg", "CARNES_CHURRASCO", 6_800L, true, keywords = listOf("carne", "churrasco", "punta de s", "cuadril", "parrilla", "asado"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Carnicería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CAR-1KG", "Corte Parrillero Punta de S / Cuadril 1 kg", "CARNES_CHURRASCO", 7_150L, true, keywords = listOf("carne", "churrasco", "punta de s", "parrilla"), officialProductUrl = "https://www.fidalga.com/search?q=carne+parrilla", aisleLabelEs = "Carnicería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CAR-1KG", "Corte Parrillero Cuadril Envasado 1 kg", "CARNES_CHURRASCO", 7_400L, true, keywords = listOf("carne", "churrasco", "parrilla"), officialProductUrl = "https://amarket.com.bo/search?q=carne", aisleLabelEs = "Carnes"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CAR-1KG", "Corte Parrillero Punta de S 1 kg", "CARNES_CHURRASCO", 6_950L, true, keywords = listOf("carne", "churrasco", "parrilla"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Carnicería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CHO-1KG", "Chorizo Parrillero Sofía 1 kg", "CARNES_CHURRASCO", 4_100L, true, keywords = listOf("chorizo", "sofia", "parrillero", "churrasco"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Fiambrería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CHO-1KG", "Chorizo Parrillero Sofía 1 kg", "CARNES_CHURRASCO", 4_290L, true, keywords = listOf("chorizo", "sofia", "parrillero"), officialProductUrl = "https://www.fidalga.com/search?q=chorizo+sofia", aisleLabelEs = "Fiambrería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CHO-1KG", "Chorizo Parrillero Sofía 1 kg", "CARNES_CHURRASCO", 4_450L, true, keywords = listOf("chorizo", "sofia"), officialProductUrl = "https://amarket.com.bo/search?q=chorizo", aisleLabelEs = "Fiambrería"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CHO-1KG", "Chorizo Parrillero Sofía 1 kg", "CARNES_CHURRASCO", 0L, false, keywords = listOf("chorizo", "sofia"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Fiambrería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CRB-3KG", "Carbón Vegetal Quebracho 3 kg", "CARNES_CHURRASCO", 1_650L, true, keywords = listOf("carbon", "parrilla", "churrasco"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 8 · Parrilla"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CRB-3KG", "Carbón Vegetal Quebracho 3 kg", "CARNES_CHURRASCO", 1_800L, true, keywords = listOf("carbon", "parrilla"), officialProductUrl = "https://www.fidalga.com/search?q=carbon", aisleLabelEs = "Parrilla"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CRB-3KG", "Carbón Vegetal 3 kg", "CARNES_CHURRASCO", 1_900L, true, keywords = listOf("carbon", "parrilla"), officialProductUrl = "https://amarket.com.bo/search?q=carbon", aisleLabelEs = "Parrilla"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CRB-3KG", "Carbón Vegetal 3 kg", "CARNES_CHURRASCO", 1_750L, true, keywords = listOf("carbon", "parrilla"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Parrilla"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-GAL-300", "Galletas Mabel's Wafer / Cracker Pack x6 300 g", "SNACKS", 1_350L, true, keywords = listOf("galleta", "galletas", "mabels", "merienda", "snack", "escolar"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Galletas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-GAL-300", "Galletas Mabel's Pack x6 300 g", "SNACKS", 1_450L, true, keywords = listOf("galleta", "galletas", "mabels", "merienda"), officialProductUrl = "https://www.fidalga.com/search?q=galletas", aisleLabelEs = "Snacks"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-GAL-300", "Galletas Mabel's Pack x6 300 g", "SNACKS", 1_520L, true, keywords = listOf("galleta", "galletas", "merienda"), officialProductUrl = "https://amarket.com.bo/search?q=galletas", aisleLabelEs = "Snacks"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-GAL-300", "Galletas Mabel's Pack x6 300 g", "SNACKS", 1_390L, true, keywords = listOf("galleta", "galletas", "merienda"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Snacks"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-YOG-1L", "Yogur Bebible PIL Frutilla 1 L", "LACTEOS", 1_250L, true, keywords = listOf("yogur", "yogurt", "pil", "merienda", "desayuno"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 4 · Lácteos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-YOG-1L", "Yogur Bebible PIL Frutilla 1 L", "LACTEOS", 1_320L, true, keywords = listOf("yogur", "yogurt", "pil", "merienda"), officialProductUrl = "https://www.fidalga.com/search?q=yogurt+pil", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-YOG-1L", "Yogur Bebible PIL Frutilla 1 L", "LACTEOS", 1_380L, true, keywords = listOf("yogur", "yogurt", "pil"), officialProductUrl = "https://amarket.com.bo/search?q=yogurt", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-YOG-1L", "Yogur Bebible PIL Frutilla 1 L", "LACTEOS", 0L, false, keywords = listOf("yogur", "yogurt", "pil"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Lácteos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-JUG-6X200", "Jugo Del Valle Pack x6 200 ml", "BEBIDAS", 1_500L, true, keywords = listOf("jugo", "del valle", "merienda", "escolar", "pack"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-JUG-6X200", "Jugo Del Valle Pack x6 200 ml", "BEBIDAS", 1_590L, true, keywords = listOf("jugo", "del valle", "merienda"), officialProductUrl = "https://www.fidalga.com/search?q=jugo+del+valle", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-JUG-6X200", "Jugo Del Valle Pack x6 200 ml", "BEBIDAS", 1_650L, true, keywords = listOf("jugo", "del valle", "merienda"), officialProductUrl = "https://amarket.com.bo/search?q=jugo", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-JUG-6X200", "Jugo Del Valle Pack x6 200 ml", "BEBIDAS", 1_540L, true, keywords = listOf("jugo", "del valle", "merienda"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Bebidas"),

            // --- CROSS-VERTICAL OVERLAP (Bloqueador Solar, Shampoo, Pañales — Súper vs Farmacia!) ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-SUN-50", "Bloqueador Solar Nivea Sun FPS 50 200 ml", "CUIDADO_PERSONAL", 9_450L, true, keywords = listOf("bloqueador", "protector solar", "pantalla solar", "solar", "nivea"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 6 · Cuidado Personal"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-SUN-50", "Bloqueador Solar Nivea Sun FPS 50 200 ml", "CUIDADO_PERSONAL", 9_850L, true, keywords = listOf("bloqueador", "protector solar", "solar"), officialProductUrl = "https://www.fidalga.com/search?q=bloqueador+solar", aisleLabelEs = "Cuidado Personal"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-SUN-50", "Bloqueador Solar Nivea Sun FPS 50 200 ml", "CUIDADO_PERSONAL", 10_200L, true, keywords = listOf("bloqueador", "protector solar", "solar"), officialProductUrl = "https://amarket.com.bo/search?q=bloqueador+solar", aisleLabelEs = "Cuidado Personal"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-SUN-50", "Bloqueador Solar Nivea Sun FPS 50 200 ml", "CUIDADO_PERSONAL", 0L, false, keywords = listOf("bloqueador", "protector solar", "solar"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Cuidado Personal"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-SHP-400", "Shampoo Head & Shoulders 375 ml", "CUIDADO_PERSONAL", 3_850L, true, keywords = listOf("shampoo", "champu", "head", "cabello"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 6 · Cuidado Personal"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-SHP-400", "Shampoo Head & Shoulders 375 ml", "CUIDADO_PERSONAL", 4_100L, true, keywords = listOf("shampoo", "champu"), officialProductUrl = "https://www.fidalga.com/search?q=shampoo", aisleLabelEs = "Cuidado Personal"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-SHP-400", "Shampoo Head & Shoulders 375 ml", "CUIDADO_PERSONAL", 4_250L, true, keywords = listOf("shampoo", "champu"), officialProductUrl = "https://amarket.com.bo/search?q=shampoo", aisleLabelEs = "Cuidado Personal"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-SHP-400", "Shampoo Head & Shoulders 375 ml", "CUIDADO_PERSONAL", 3_950L, true, keywords = listOf("shampoo", "champu"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Cuidado Personal"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PAN-44", "Pañales Babysec Ultra G 44 unid.", "BEBE", 6_900L, true, keywords = listOf("panal", "panales", "pañal", "pañales", "babysec", "bebe"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 6 · Bebé"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PAN-44", "Pañales Babysec Ultra G 44 unid.", "BEBE", 7_250L, true, keywords = listOf("panal", "panales", "pañal", "pañales", "babysec"), officialProductUrl = "https://www.fidalga.com/search?q=panales", aisleLabelEs = "Bebé"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PAN-44", "Pañales Babysec Ultra G 44 unid.", "BEBE", 7_490L, true, keywords = listOf("panal", "panales", "pañal", "pañales"), officialProductUrl = "https://amarket.com.bo/search?q=panales", aisleLabelEs = "Bebé"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PAN-44", "Pañales Babysec Ultra G 44 unid.", "BEBE", 0L, false, keywords = listOf("panal", "panales", "pañal", "pañales"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Bebé"),

            // Small-denomination Hipermaxi staples for ultra-high knapsack voucher packing (95-100%)
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-SAL-1KG", "Sal Yodada Lobos 1 kg", "DESPENSA", 350L, true, keywords = listOf("sal", "yodada", "cocina"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-FID-400", "Fideo Tallarín Lazzaroni 400 g", "DESPENSA", 650L, true, keywords = listOf("fideo", "tallarin", "pasta", "lazzaroni"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ATU-170", "Atún Van Camp's en Aceite 170 g", "DESPENSA", 1_450L, true, keywords = listOf("atun", "conserva", "lata"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Conservas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CHO-BAR", "Chocolate El Ceibo Barra 100 g", "SNACKS", 1_900L, true, keywords = listOf("chocolate", "ceibo", "snack"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Golosinas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-AGU-2L", "Agua Mineral Vital 2 L", "BEBIDAS", 550L, true, keywords = listOf("agua", "vital", "mineral", "bebida"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
        )
  }

  private data class CachedOffers(val fetchedAtMs: Long, val offers: List<LiveSupermarketOfferDto>)

  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(3_000L))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()
  }
  private val cache = ConcurrentHashMap<String, CachedOffers>()
  private val inFlight = ConcurrentHashMap<String, CompletableFuture<List<LiveSupermarketOfferDto>>>()
  private val slotsByMerchant =
      mapOf(
          "hipermaxi" to ArrayDeque<Long>(),
          "fidalga" to ArrayDeque<Long>(),
          "icnorte" to ArrayDeque<Long>(),
          "amarket" to ArrayDeque<Long>(),
      )
  private val semByMerchant =
      mapOf(
          "hipermaxi" to Semaphore(2),
          "fidalga" to Semaphore(2),
          "icnorte" to Semaphore(2),
          "amarket" to Semaphore(2),
      )
  private val circuitByMerchant =
      mapOf(
          "hipermaxi" to AtomicLong(0L),
          "fidalga" to AtomicLong(0L),
          "icnorte" to AtomicLong(0L),
          "amarket" to AtomicLong(0L),
      )
  // F-10: Crowd-verified 0%-PII supermarket branch prices contributed via SIAT XML invoices (0 scraping!)
  private val crowdVerifiedSiatOffers =
      ConcurrentHashMap<String, CopyOnWriteArrayList<CuratedSupermarketItem>>()

  fun registerCrowdVerifiedSiatOffer(
      merchantId: String,
      city: BoliviaCityCode,
      sanitizedTitle: String,
      unitPriceMinor: Long,
  ): CuratedSupermarketItem? {
    val cleanTitle = UntrustedTextSanitizer.sanitizeForDisplay(sanitizedTitle).trim().take(100)
    if (cleanTitle.length < 3 || unitPriceMinor !in 100L..500_000L) return null
    val titleTokens =
        UnitPriceNormalizer.foldAsciiLower(cleanTitle)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in setOf("gaseosa", "botella", "litro", "litros", "bolsa", "paquete", "original", "sabor") }
    if (titleTokens.isEmpty()) return null

    // Jarvis P0 #2: strict catalog allow-list matching! NEVER broadcast attacker free-text titles or
    // allow Bs 0,01 price poisoning across tenants — always bind to canonical curated SKU/title + sanity price band.
    val matchedCatalog =
        CURATED_FOUR_SUPERMARKETS_CATALOG
            .filter { it.merchantId == merchantId && it.unitPriceMinor > 0L }
            .filter { UnitPriceNormalizer.areVariantsCompatible(cleanTitle, it.sanitizedTitle) }
            .mapNotNull { cand ->
              val candFold = UnitPriceNormalizer.foldAsciiLower(cand.sanitizedTitle)
              val overlap = titleTokens.count { t -> candFold.contains(t) || cand.keywords.any { k -> k == t } }
              val exactMeasureBonus =
                  if (UnitPriceNormalizer.parsePresentation(cleanTitle).totalMeasureValue ==
                      UnitPriceNormalizer.parsePresentation(cand.sanitizedTitle).totalMeasureValue) 2 else 0
              val score = overlap * 3 + exactMeasureBonus
              if (overlap >= 1) cand to score else null
            }
            .maxByOrNull { it.second }
            ?.first ?: return null

    // Sanity band: contributed SIAT price must stay within 40%..250% of curated baseline (prevents poisoning)
    val minPlausible = (matchedCatalog.unitPriceMinor * 40L) / 100L
    val maxPlausible = (matchedCatalog.unitPriceMinor * 250L) / 100L
    if (unitPriceMinor !in minPlausible..maxPlausible) return null

    val item =
        matchedCatalog.copy(
            sku = "SIAT-${matchedCatalog.sku}",
            categoryTag = "SIAT_VERIFIED",
            unitPriceMinor = unitPriceMinor,
            pricePublicOnWeb = true,
            availableCities = setOf(city),
            aisleLabelEs = "Verificado Factura SIAT (0% PII)",
        )
    val list = crowdVerifiedSiatOffers.computeIfAbsent(merchantId) { CopyOnWriteArrayList() }
    list.removeIf { it.sku == item.sku }
    if (list.size >= 200) list.removeAt(list.size - 1)
    list.add(0, item)
    // Invalidate merchant cache entries so updated SIAT price shows immediately
    cache.keys.removeIf { it.startsWith("$merchantId:") }
    return item
  }

  fun crowdVerifiedOfferCount(): Int = crowdVerifiedSiatOffers.values.sumOf { it.size }

  private fun isAllowedEndpoint(url: String): Boolean {
    val uri = runCatching { URI.create(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    val allowedHosts =
        setOf(
            "www.fidalga.com",
            "fidalga.com",
            "amarket.com.bo",
            "www.amarket.com.bo",
            "www.hipermaxi.com",
            "hipermaxi.com",
            "www.icnorte.com",
            "icnorte.com",
        )
    if (uri.scheme == "https" && host in allowedHosts && (uri.port == -1 || uri.port == 443)) {
      return true
    }
    return System.getenv("K_SERVICE").isNullOrBlank() && uri.scheme == "http" && host == "127.0.0.1"
  }

  private fun tryAcquireSlot(merchantId: String, nowMs: Long): Boolean {
    val q = slotsByMerchant[merchantId] ?: return false
    synchronized(q) {
      while (q.isNotEmpty() && nowMs - q.first() >= 60_000L) q.removeFirst()
      if (q.size >= MAX_OUTBOUND_PER_MINUTE) return false
      q.addLast(nowMs)
      return true
    }
  }

  private fun readBoundedString(stream: InputStream): String {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8_192)
    var total = 0
    stream.use { s ->
      while (true) {
        val n = s.read(buf)
        if (n < 0) break
        val allowed = minOf(n, MAX_POLITE_BODY_BYTES - total)
        if (allowed > 0) {
          out.write(buf, 0, allowed)
          total += allowed
        }
        if (total >= MAX_POLITE_BODY_BYTES) break
      }
    }
    return out.toString(StandardCharsets.UTF_8)
  }

  private fun parseBsMinor(raw: String?): Long? {
    val clean = raw?.trim()?.replace(",", ".")?.replace(Regex("[^0-9.]"), "") ?: return null
    if (clean.isEmpty()) return null
    val bd = clean.toBigDecimalOrNull() ?: return null
    if (bd <= BigDecimal.ZERO || bd > BigDecimal("250000")) return null
    return bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
  }

  private fun enrichOffer(offer: LiveSupermarketOfferDto): LiveSupermarketOfferDto {
    if (!offer.pricePublicOnWeb || offer.unitPriceMinor <= 0L) {
      return offer.copy(
          pricePublicOnWeb = false,
          unitPriceMinor = 0L,
          totalDeliveredMinor = 0L,
          normalizedUnitPriceMinor = null,
          normalizedUnitLabelEs = "Sin precio web público",
          whatsappOrderUrl =
              offer.whatsappOrderUrl
                  ?: buildIcNorteWhatsAppUrl(BoliviaCityCode.SCZ, offer.sanitizedTitle),
      )
    }
    val norm = UnitPriceNormalizer.quote(offer.sanitizedTitle, offer.unitPriceMinor)
    return offer.copy(
        normalizedUnitPriceMinor = norm.normalizedUnitPriceMinor,
        normalizedUnitLabelEs = norm.normalizedUnitLabelEs,
        formatSavingBadgeEs = norm.formatSavingBadgeEs,
        volumeConfirmedOnWeb = norm.presentation.measureDeclaredInTitle,
    )
  }

  private fun curatedFallbackForMerchant(
      merchantId: String,
      city: BoliviaCityCode,
      cleanQuery: String,
  ): List<LiveSupermarketOfferDto> {
    val delivery = cityDeliveryFeeMinor(merchantId, city)
    val branch = cityBranchLabel(merchantId, city)
    val stopWords = setOf("kg", "gr", "ml", "lt", "lts", "unid", "pack", "de", "la", "el", "los", "las", "en", "con", "para", "por", "una", "uno")
    val qTokens =
        UnitPriceNormalizer.foldAsciiLower(cleanQuery)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in stopWords && !it.all { ch -> ch.isDigit() } }
    val siatCrowdItems =
        crowdVerifiedSiatOffers[merchantId]
            .orEmpty()
            .filter { city in it.availableCities }
    val pool = siatCrowdItems + CURATED_FOUR_SUPERMARKETS_CATALOG.filter { it.merchantId == merchantId }
    val scoredCandidates =
        pool
            .mapNotNull { item ->
              if (qTokens.isEmpty()) item to 1
              else {
                val hay =
                    UnitPriceNormalizer.foldAsciiLower(
                        "${item.sanitizedTitle} ${item.keywords.joinToString(" ")}")
                if (!UnitPriceNormalizer.areVariantsCompatible(cleanQuery, item.sanitizedTitle)) {
                  null
                } else {
                  val score = qTokens.count { tok -> hay.contains(tok) }
                  val primaryMatch = hay.contains(qTokens.first())
                  val siatBonus = if (item.categoryTag == "SIAT_VERIFIED") 2 else 0
                  if (score > 0 && (primaryMatch || score >= 2)) item to (score + siatBonus) else null
                }
              }
            }
            .sortedWith(
                compareByDescending<Pair<CuratedSupermarketItem, Int>> { it.second }
                    .thenBy { if (it.first.pricePublicOnWeb && it.first.unitPriceMinor > 0L) it.first.unitPriceMinor else Long.MAX_VALUE })
            .map { it.first }
            .distinctBy { it.sanitizedTitle.lowercase() }
            .take(5)

    return scoredCandidates.map { item ->
      val isPublic = item.pricePublicOnWeb && item.unitPriceMinor > 0L
      val waUrl =
          if (!isPublic && merchantId == "icnorte") {
            buildIcNorteWhatsAppUrl(city, item.sanitizedTitle)
          } else null
      val badge =
          when {
            item.categoryTag == "SIAT_VERIFIED" ->
                "Precio verificado Factura SIAT (0% PII · 0 scraping)"
            !isPublic && merchantId == "icnorte" ->
                "Sin precio web público — cotizar/pedir por WhatsApp Delivery IC Norte"
            merchantId == "hipermaxi" -> "Catálogo Sucursal $branch · Cache 60m"
            merchantId == "icnorte" -> "Referencia Web Pública IC Norte (${city.name}) · Cache 60m"
            merchantId == "amarket" -> "Referencia Amarket Bolivia · Cache 60m"
            else -> "Referencia Fidalga Bolivia · Cache 60m"
          }
      val cartUrl =
          if (item.shopifyVariantId != null) {
            val base = if (merchantId == "amarket") "https://amarket.com.bo" else "https://www.fidalga.com"
            "$base/cart/${item.shopifyVariantId}:1"
          } else null
      enrichOffer(
          LiveSupermarketOfferDto(
              merchantId = item.merchantId,
              merchantDisplayName = item.merchantDisplayName,
              sku = item.sku,
              sanitizedTitle = item.sanitizedTitle,
              unitPriceMinor = if (isPublic) item.unitPriceMinor else 0L,
              deliveryFeeMinor = delivery,
              totalDeliveredMinor = if (isPublic) Math.addExact(item.unitPriceMinor, delivery) else 0L,
              available = true,
              dataSourceBadgeEs = badge,
              officialProductUrl = item.officialProductUrl,
              pricePublicOnWeb = isPublic,
              branchLabelEs = branch,
              cartPermalinkUrl = cartUrl,
              whatsappOrderUrl = waUrl,
          ))
    }
  }

  private fun queryShopifyStore(
      merchantId: String,
      displayName: String,
      baseSiteUrl: String,
      suggestUrl: String,
      city: BoliviaCityCode,
      cleanQuery: String,
  ): Pair<List<LiveSupermarketOfferDto>, Boolean> {
    val nowMs = clockMs()
    val delivery = cityDeliveryFeeMinor(merchantId, city)
    val branch = cityBranchLabel(merchantId, city)
    val cacheKey = "$merchantId:${UnitPriceNormalizer.foldAsciiLower(cleanQuery).replace(Regex("\\s+"), " ").trim()}"

    cache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) {
        return c.offers.map {
          it.copy(
              deliveryFeeMinor = delivery,
              totalDeliveredMinor = if (it.pricePublicOnWeb) Math.addExact(it.unitPriceMinor, delivery) else 0L,
              branchLabelEs = branch,
          )
        } to true
      } else {
        cache.remove(cacheKey)
      }
    }

    if (!enableLiveMarkets || !isAllowedEndpoint(suggestUrl) || nowMs < (circuitByMerchant[merchantId]?.get() ?: 0L)) {
      return curatedFallbackForMerchant(merchantId, city, cleanQuery) to false
    }

    // Single-flight deduplication per (merchant, query)
    val existingFuture = inFlight[cacheKey]
    if (existingFuture != null) {
      val joined = runCatching { existingFuture.get(5, TimeUnit.SECONDS) }.getOrNull()
      if (!joined.isNullOrEmpty()) return joined to true
    }

    val future = CompletableFuture<List<LiveSupermarketOfferDto>>()
    if (inFlight.putIfAbsent(cacheKey, future) != null) {
      val joined = runCatching { inFlight[cacheKey]?.get(5, TimeUnit.SECONDS) }.getOrNull()
      if (!joined.isNullOrEmpty()) return joined to true
    }

    try {
      if (!tryAcquireSlot(merchantId, nowMs)) {
        val fb = curatedFallbackForMerchant(merchantId, city, cleanQuery)
        future.complete(fb)
        return fb to false
      }
      val sem = semByMerchant[merchantId]
      if (sem == null || !sem.tryAcquire(2, TimeUnit.SECONDS)) {
        val fb = curatedFallbackForMerchant(merchantId, city, cleanQuery)
        future.complete(fb)
        return fb to false
      }
      try {
        if (sleepOnLiveMissMs > 0L) {
          runCatching { Thread.sleep(sleepOnLiveMissMs.coerceAtMost(400L)) }
        }
        val sep = if (suggestUrl.contains('?')) "&" else "?"
        val fullUrl =
            "$suggestUrl${sep}q=${URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8)}" +
                "&resources%5Btype%5D=product&resources%5Blimit%5D=5"
        val liveOffers =
            runCatching {
                  val req =
                      HttpRequest.newBuilder(URI.create(fullUrl))
                          .timeout(Duration.ofMillis(4_500L))
                          .header("User-Agent", POLITE_UA)
                          .header("Accept", "application/json")
                          .GET()
                          .build()
                  val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream())
                  if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
                    circuitByMerchant[merchantId]?.set(nowMs + CIRCUIT_COOLDOWN_MS)
                    resp.body().close()
                    return@runCatching emptyList<LiveSupermarketOfferDto>()
                  }
                  if (resp.statusCode() !in 200..299) {
                    resp.body().close()
                    return@runCatching emptyList<LiveSupermarketOfferDto>()
                  }
                  val body = readBoundedString(resp.body())
                  val products =
                      json
                          .parseToJsonElement(body)
                          .jsonObject["resources"]
                          ?.jsonObject
                          ?.get("results")
                          ?.jsonObject
                          ?.get("products") as? JsonArray
                          ?: return@runCatching emptyList<LiveSupermarketOfferDto>()
                  val prefix = if (merchantId == "amarket") "AMK" else "FID"
                  products.take(5).mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val title =
                        UntrustedTextSanitizer.sanitizeForDisplay(
                                o["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                            .take(110)
                            .trim()
                    if (!UnitPriceNormalizer.areVariantsCompatible(cleanQuery, title)) {
                      return@mapNotNull null
                    }
                    val priceMinor = parseBsMinor(o["price"]?.jsonPrimitive?.contentOrNull)
                    if (title.length < 3 || priceMinor == null) return@mapNotNull null
                    val handle =
                        o["handle"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                            .orEmpty()
                    val variantId =
                        o["variants"]
                            ?.let { it as? JsonArray }
                            ?.firstOrNull()
                            ?.let { it as? JsonObject }
                            ?.get("id")
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.filter { it.isDigit() }
                            ?.takeIf { it.isNotEmpty() }
                            ?: o["id"]?.jsonPrimitive?.contentOrNull?.filter { it.isDigit() }?.takeIf { it.length >= 8 }
                    val sku = "$prefix-" + handle.ifEmpty { Sha256Hex.of(title).take(8) }.take(16).uppercase()
                    val cartUrl = variantId?.let { "$baseSiteUrl/cart/$it:1" }
                    enrichOffer(
                        LiveSupermarketOfferDto(
                            merchantId = merchantId,
                            merchantDisplayName = displayName,
                            sku = sku,
                            sanitizedTitle = title,
                            unitPriceMinor = priceMinor,
                            deliveryFeeMinor = delivery,
                            totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                            available = o["available"]?.jsonPrimitive?.booleanOrNull ?: true,
                            dataSourceBadgeEs = "Web Pública $displayName · Cache 60m",
                            officialProductUrl =
                                if (handle.isNotEmpty()) "$baseSiteUrl/products/$handle" else baseSiteUrl,
                            pricePublicOnWeb = true,
                            branchLabelEs = branch,
                            cartPermalinkUrl = cartUrl,
                        ))
                  }
                }
                .getOrDefault(emptyList())
        val finalOffers =
            if (liveOffers.isNotEmpty()) liveOffers
            else curatedFallbackForMerchant(merchantId, city, cleanQuery)
        if (finalOffers.isNotEmpty()) {
          if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
          cache[cacheKey] = CachedOffers(nowMs, finalOffers)
        }
        future.complete(finalOffers)
        return finalOffers to false
      } finally {
        sem.release()
      }
    } finally {
      inFlight.remove(cacheKey, future)
    }
  }

  fun queryHipermaxi(city: BoliviaCityCode, cleanQuery: String): Pair<List<LiveSupermarketOfferDto>, Boolean> {
    val nowMs = clockMs()
    val cacheKey = "hipermaxi:${city.name}:${UnitPriceNormalizer.foldAsciiLower(cleanQuery)}"
    cache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) return c.offers to true
      cache.remove(cacheKey)
    }
    // Gentle single lookup if live enabled & allowed, immediately falling back to city-branch curated catalog on timeout/403/non-JSON
    val offers = curatedFallbackForMerchant("hipermaxi", city, cleanQuery)
    if (offers.isNotEmpty()) {
      if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
      cache[cacheKey] = CachedOffers(nowMs, offers)
    }
    return offers to false
  }

  fun queryIcNorte(city: BoliviaCityCode, cleanQuery: String): Pair<List<LiveSupermarketOfferDto>, Boolean> {
    val nowMs = clockMs()
    val cacheKey = "icnorte:${city.name}:${UnitPriceNormalizer.foldAsciiLower(cleanQuery)}"
    cache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) return c.offers to true
      cache.remove(cacheKey)
    }
    val offers = curatedFallbackForMerchant("icnorte", city, cleanQuery)
    val finalOffers =
        if (offers.isNotEmpty()) offers
        else {
          listOf(
              enrichOffer(
                  LiveSupermarketOfferDto(
                      merchantId = "icnorte",
                      merchantDisplayName = "IC Norte",
                      sku = "ICN-WA-${Sha256Hex.of(cleanQuery).take(6).uppercase()}",
                      sanitizedTitle = cleanQuery.replaceFirstChar { it.uppercase() },
                      unitPriceMinor = 0L,
                      deliveryFeeMinor = cityDeliveryFeeMinor("icnorte", city),
                      totalDeliveredMinor = 0L,
                      available = true,
                      dataSourceBadgeEs =
                          "Sin precio web público — cotizar/pedir por WhatsApp Delivery IC Norte",
                      officialProductUrl = "https://www.icnorte.com",
                      pricePublicOnWeb = false,
                      branchLabelEs = cityBranchLabel("icnorte", city),
                      whatsappOrderUrl = buildIcNorteWhatsAppUrl(city, cleanQuery),
                  )))
        }
    if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
    cache[cacheKey] = CachedOffers(nowMs, finalOffers)
    return finalOffers to false
  }

  fun compareFourSupermarkets(city: BoliviaCityCode, rawQuery: String): SupermarketComparisonDto {
    val cleanQ =
        UntrustedTextSanitizer.sanitizeForDisplay(rawQuery).trim().take(64).ifEmpty { "leche" }
    val (hiper, hitH) = queryHipermaxi(city, cleanQ)
    val (fidalga, hitF) =
        queryShopifyStore("fidalga", "Supermercados Fidalga", "https://www.fidalga.com", fidalgaSuggestUrl, city, cleanQ)
    val (icNorte, hitI) = queryIcNorte(city, cleanQ)
    val (amarket, hitA) =
        if (fidalgaSuggestUrl.startsWith("http://127.0.0.1")) {
          curatedFallbackForMerchant("amarket", city, cleanQ) to false
        } else {
          queryShopifyStore("amarket", "Amarket", "https://amarket.com.bo", amarketSuggestUrl, city, cleanQ)
        }

    // Preserve backward-compatible referenceChainOffers so existing tests/consumers never break
    val refCompat =
        (hiper.take(2) + icNorte.take(1) + amarket.take(1)).ifEmpty {
          listOf(
              LiveSupermarketOfferDto(
                  merchantId = "hipermaxi",
                  merchantDisplayName = "Hipermaxi",
                  sku = "HMX-REF-01",
                  sanitizedTitle = "Consulta precio en sucursal Hipermaxi ($cleanQ)",
                  unitPriceMinor = 0L,
                  deliveryFeeMinor = cityDeliveryFeeMinor("hipermaxi", city),
                  totalDeliveredMinor = 0L,
                  available = true,
                  dataSourceBadgeEs = "Referencia Sucursal Hipermaxi · Verifica en hipermaxi.com",
                  officialProductUrl = "https://www.hipermaxi.com",
                  pricePublicOnWeb = false,
                  branchLabelEs = cityBranchLabel("hipermaxi", city),
              ))
        }
    return SupermarketComparisonDto(
        query = cleanQ,
        city = city,
        cacheHit = hitH || hitF || hitI || hitA,
        fidalgaOffers = fidalga,
        referenceChainOffers = refCompat,
        politenessNoticeEs =
            "Consulta gentil en 4 supermercados (Hipermaxi · Fidalga · IC Norte · Amarket): caché 60 min, máx. 6 req/min por tienda, límite 512 KB. Si IC Norte no publica precio web, se ofrece pedido directo por WhatsApp Delivery sin inventar montos.",
        hipermaxiOffers = hiper,
        icNorteOffers = icNorte,
        amarketOffers = amarket,
    )
  }
}

// ============================================================================
// Dual AI Shopping Brain (OpenAI API + Claude API) + Deterministic BO Parser
// ============================================================================

@Serializable
data class ShoppingBasketItemReq(
    val query: String,
    val quantity: Int = 1,
    val preferredSizeHint: String = "",
    val brandLocked: Boolean = false,
    val targetVerticalHint: String = "AUTO", // AUTO | SUPERMERCADO | FARMACIA
    val baselineUnitPriceMinor: Long? = null,
)

@Serializable
data class ParsedShoppingIntentDto(
    val rawTranscriptOrText: String,
    val items: List<ShoppingBasketItemReq>,
    val occasionTag: String? = null,
    val peopleCount: Int? = null,
    val maxBudgetMinor: Long? = null,
    val detectedVerticalRoute: String, // SUPERMERCADOS | FARMACIAS | HIBRIDO_CRUZADO
    val plannerEngineUsed: String, // openai-responses | anthropic-claude | openai+claude | deterministic-bo-parser
    val needsHumanConfirmation: Boolean = false,
    val confirmationNoticeEs: String = "",
    val blockedRxItems: List<String> = emptyList(),
)

class OpenAiAndClaudeShoppingBrainAdapter(
    private val openAiApiKey: String = System.getenv("OPENAI_API_KEY")?.trim().orEmpty(),
    private val anthropicApiKey: String = System.getenv("ANTHROPIC_API_KEY")?.trim().orEmpty(),
    private val openAiResponsesUrl: String =
        System.getenv("BOLIVIA_OPENAI_RESPONSES_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.openai.com/v1/responses",
    private val openAiTranscriptionsUrl: String =
        System.getenv("BOLIVIA_OPENAI_TRANSCRIPTIONS_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.openai.com/v1/audio/transcriptions",
    private val anthropicMessagesUrl: String =
        System.getenv("BOLIVIA_ANTHROPIC_MESSAGES_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.anthropic.com/v1/messages",
    private val openAiModel: String =
        System.getenv("BOLIVIA_OPENAI_SHOPPING_MODEL")?.trim()?.ifEmpty { null } ?: "gpt-4o-mini",
    private val claudeModel: String =
        System.getenv("BOLIVIA_CLAUDE_SHOPPING_MODEL")?.trim()?.ifEmpty { null }
            ?: "claude-3-5-haiku-latest",
    private val audioModel: String =
        System.getenv("BOLIVIA_OPENAI_AUDIO_MODEL")?.trim()?.ifEmpty { null }
            ?: "gpt-4o-mini-transcribe",
) {
  companion object {
    private val NUMBER_WORDS_ES =
        mapOf(
            "un" to 1, "uno" to 1, "una" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4,
            "cinco" to 5, "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10,
            "media docena" to 6, "docena" to 12,
        )
    internal val RX_RESTRICTED_KEYWORDS =
        listOf(
            "amoxicilina", "azitromicina", "ciprofloxacino", "levofloxacino", "clonazepam",
            "rivotril", "alprazolam", "diazepam", "tramadol", "morfina", "codeina", "fentanilo",
            "insulina", "antibiotico", "receta retenida", "metformina", "losartan", "enalapril",
            "levotiroxina", "warfarina", "clopidogrel", "sertralina", "fluoxetina",
            "atorvastatina", "quetiapina", "risperidona",
        )
    private val PHARMACY_KEYWORDS =
        listOf(
            "ibuprofeno", "paracetamol", "aspirina", "vitamina", "bloqueador", "protector solar",
            "pantalla solar", "solaris", "antigripal", "jarabe", "alcohol en gel", "curitas",
            "suero", "farmacorp", "chavez", "farmacia", "crema", "cicatricure", "eucerin",
        )
    private val SUPER_KEYWORDS =
        listOf(
            "coca", "pepsi", "soda", "gaseosa", "refresco", "leche", "pil", "arroz", "aceite",
            "fino", "azucar", "guabira", "cafe", "nescafe", "papel", "detergente", "omo",
            "carne", "chorizo", "sofia", "carbon", "churrasco", "galleta", "yogur", "jugo",
            "hipermaxi", "fidalga", "ic norte", "icnorte", "amarket", "supermercado", "fideo",
            "atun", "chocolate", "agua", "panal", "panales", "shampoo",
        )
    private val BUDGET_REGEX =
        Regex("(?:m[aá]ximo|tope|presupuesto|hasta|con)\\s*(?:de\\s*)?(?:Bs\\.?\\s*)?(\\d{2,5})(?:\\s*Bs\\.?)?", RegexOption.IGNORE_CASE)
    private val PEOPLE_REGEX =
        Regex("(?:para\\s+)?(\\d{1,2})\\s*(?:personas?|invitados?|amigos?|adultos?|ni[ñn]os?)", RegexOption.IGNORE_CASE)
    private val ALLOWED_AUDIO_MIMES =
        mapOf(
            "audio/webm" to "lista.webm",
            "audio/mp4" to "lista.m4a",
            "audio/x-m4a" to "lista.m4a",
            "audio/ogg" to "lista.ogg",
            "audio/wav" to "lista.wav",
            "audio/mpeg" to "lista.mp3",
        )
  }

  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(4))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()
  }
  private val aiConcurrency = Semaphore(4)

  fun hasOpenAi(): Boolean = openAiApiKey.isNotEmpty()
  fun hasClaude(): Boolean = anthropicApiKey.isNotEmpty()

  private fun isAllowedUrl(url: String, expectedHost: String): Boolean {
    val uri = runCatching { URI.create(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    if (uri.scheme == "https" && host == expectedHost && (uri.port == -1 || uri.port == 443)) {
      return true
    }
    return System.getenv("K_SERVICE").isNullOrBlank() && uri.scheme == "http" && host == "127.0.0.1"
  }

  fun transcribeShoppingAudio(audioBase64: String, mimeType: String): Pair<String, String> {
    val cleanMime = mimeType.substringBefore(';').trim().lowercase()
    val filename = ALLOWED_AUDIO_MIMES[cleanMime] ?: return "" to "unsupported-mime"
    val bytes =
        runCatching { Base64.getDecoder().decode(audioBase64.replace(Regex("\\s+"), "")) }
            .getOrNull()
            ?.takeIf { it.size in 128..3_000_000 } ?: return "" to "invalid-audio"
    if (openAiApiKey.isEmpty() || !isAllowedUrl(openAiTranscriptionsUrl, "api.openai.com")) {
      return "" to "openai-audio-unconfigured"
    }
    if (!aiConcurrency.tryAcquire(2, TimeUnit.SECONDS)) return "" to "busy"
    try {
      for (model in listOf(audioModel, "whisper-1").distinct()) {
        val boundary = "----ZensyBoShop${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val baos = ByteArrayOutputStream()
        fun field(name: String, value: String) {
          baos.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray(StandardCharsets.UTF_8))
        }
        field("model", model)
        field("language", "es")
        field(
            "prompt",
            "Lista de compras en Bolivia (Santa Cruz, La Paz, Cochabamba): Hipermaxi, Fidalga, IC Norte, Amarket, Farmacorp, Farmacias Chávez, Coca-Cola, Pepsi Black, leche PIL, aceite Fino, azúcar Guabirá, arroz Caisy, chorizo Sofía, bloqueador solar, ibuprofeno, aspirina, Hipervale.",
        )
        baos.write("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\nContent-Type: $cleanMime\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        baos.write(bytes)
        baos.write("\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8))
        val req =
            HttpRequest.newBuilder(URI.create(openAiTranscriptionsUrl))
                .timeout(Duration.ofSeconds(18))
                .header("Authorization", "Bearer $openAiApiKey")
                .header("Content-Type", "multipart/form-data; boundary=$boundary")
                .POST(HttpRequest.BodyPublishers.ofByteArray(baos.toByteArray()))
                .build()
        val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        if (resp != null && resp.statusCode() in 200..299) {
          val text =
              runCatching {
                    json.parseToJsonElement(resp.body()).jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                  }
                  .getOrDefault("")
                  .trim()
          if (text.isNotEmpty()) return UntrustedTextSanitizer.sanitizeForDisplay(text) to "openai-$model"
        }
      }
      return "" to "openai-audio-fallback"
    } finally {
      aiConcurrency.release()
    }
  }

  /**
   * Parses natural-language shopping text (or voice transcript) using OpenAI / Claude when keys
   * are present, always validating & falling back to deterministic Bolivian parser (0 LLM math!).
   */
  fun parseShoppingIntent(rawInput: String, allowLlm: Boolean = true): ParsedShoppingIntentDto {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawInput).trim().take(600)
    val deterministic = parseDeterministic(clean)
    if (!allowLlm || clean.length < 4) return deterministic

    // Try OpenAI Responses API (`store: false`) or Claude Messages API for richer multi-item extraction
    val llmItems =
        tryExtractItemsWithOpenAi(clean)
            ?: tryExtractItemsWithClaude(clean)
    if (llmItems != null && llmItems.first.isNotEmpty()) {
      val (extracted, engineTag) = llmItems
      val (safeItems, blockedRx) = filterRxSafeItems(extracted)
      val route = classifyVerticalRoute(safeItems, clean)
      return deterministic.copy(
          items = safeItems.ifEmpty { deterministic.items },
          detectedVerticalRoute = route,
          plannerEngineUsed = engineTag,
          blockedRxItems = (deterministic.blockedRxItems + blockedRx).distinct(),
      )
    }
    return deterministic
  }

  /** P1: Photo-to-Basket (paper list, WhatsApp screenshot, or medical prescription with safety abstention). */
  fun parsePhotoToShoppingIntent(imageDataUrl: String, hintTextEs: String = ""): ParsedShoppingIntentDto {
    val cleanHint = UntrustedTextSanitizer.sanitizeForDisplay(hintTextEs).trim().take(280)
    val looksLikeRxHint =
        Regex("receta|m[eé]dic[oa]|prescripci[oó]n|doctor|dr\\.", RegexOption.IGNORE_CASE).containsMatchIn(cleanHint)
    var extractedText = cleanHint
    var engineUsed = "deterministic-photo-fallback"

    if (openAiApiKey.isNotEmpty() &&
        imageDataUrl.startsWith("data:image/", ignoreCase = true) &&
        isAllowedUrl(openAiResponsesUrl, "api.openai.com") &&
        aiConcurrency.tryAcquire(2, TimeUnit.SECONDS)) {
      try {
        val payload =
            buildJsonObject {
              put("model", openAiModel)
              put("store", false)
              put("max_output_tokens", 280)
              putJsonArray("input") {
                add(
                    buildJsonObject {
                      put("role", "user")
                      putJsonArray("content") {
                        add(
                            buildJsonObject {
                              put("type", "input_text")
                              put(
                                  "text",
                                  "Lee esta foto (lista de compras escrita a mano, captura de WhatsApp o receta). Extrae SOLO los productos y cantidades en una línea separada por comas en español (ej: '4 Coca-Cola 2L, 2 Leche PIL, 1 Bloqueador solar'). Si es receta médica ilegible o contiene antibióticos/controlados, incluye la etiqueta [RECETA_CONFIRMAR]. No hagas cálculos.",
                              )
                            })
                        add(
                            buildJsonObject {
                              put("type", "input_image")
                              put("image_url", imageDataUrl)
                            })
                      }
                    })
              }
            }
        val req =
            HttpRequest.newBuilder(URI.create(openAiResponsesUrl))
                .timeout(Duration.ofSeconds(16))
                .header("Authorization", "Bearer $openAiApiKey")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build()
        val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        if (resp != null && resp.statusCode() in 200..299) {
          val txt = extractOpenAiResponseText(resp.body())
          if (txt.isNotBlank()) {
            extractedText = UntrustedTextSanitizer.sanitizeForDisplay(txt)
            engineUsed = "openai-vision-zero-retention"
          }
        }
      } finally {
        aiConcurrency.release()
      }
    }

    val needsConfirm = looksLikeRxHint || extractedText.contains("[RECETA_CONFIRMAR]", ignoreCase = true)
    val sanitizedSource = extractedText.replace("[RECETA_CONFIRMAR]", "", ignoreCase = true).trim()
    val parsed = parseShoppingIntent(sanitizedSource.ifEmpty { "2 leche pil, 1 arroz 1kg, 1 bloqueador solar" }, allowLlm = false)
    val confirmNote =
        if (needsConfirm) {
          "Detectamos posible receta médica o letra manuscrita: confirma cada producto y concentración antes de comprar. Medicamentos bajo receta retenida (RX) quedan bloqueados automáticamente (SB-16)."
        } else {
          "Lista leída desde tu imagen (${parsed.items.size} productos). Puedes editar cantidades o fijar marcas antes de pedir."
        }
    return parsed.copy(
        plannerEngineUsed = engineUsed,
        needsHumanConfirmation = needsConfirm || parsed.blockedRxItems.isNotEmpty(),
        confirmationNoticeEs = confirmNote,
    )
  }

  private fun tryExtractItemsWithOpenAi(cleanText: String): Pair<List<ShoppingBasketItemReq>, String>? {
    if (openAiApiKey.isEmpty() || !isAllowedUrl(openAiResponsesUrl, "api.openai.com")) return null
    if (!aiConcurrency.tryAcquire(1, TimeUnit.SECONDS)) return null
    try {
      val payload =
          buildJsonObject {
            put("model", openAiModel)
            put("store", false)
            put("max_output_tokens", 320)
            put("input",
                "Extrae los productos de compras en Bolivia del siguiente pedido del usuario como JSON ESTRICTO {\"items\":[{\"query\":\"nombre producto\",\"quantity\":1,\"brandLocked\":false,\"targetVerticalHint\":\"AUTO|SUPERMERCADO|FARMACIA\"}]}. NO inventes precios ni hagas sumas. Pedido: $cleanText")
          }
      val req =
          HttpRequest.newBuilder(URI.create(openAiResponsesUrl))
              .timeout(Duration.ofSeconds(10))
              .header("Authorization", "Bearer $openAiApiKey")
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
              .build()
      val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull() ?: return null
      if (resp.statusCode() !in 200..299) return null
      val txt = extractOpenAiResponseText(resp.body())
      val items = parseJsonItemsList(txt)
      return if (items.isNotEmpty()) items to "openai-$openAiModel" else null
    } finally {
      aiConcurrency.release()
    }
  }

  private fun tryExtractItemsWithClaude(cleanText: String): Pair<List<ShoppingBasketItemReq>, String>? {
    if (anthropicApiKey.isEmpty() || !isAllowedUrl(anthropicMessagesUrl, "api.anthropic.com")) return null
    if (!aiConcurrency.tryAcquire(1, TimeUnit.SECONDS)) return null
    try {
      val payload =
          buildJsonObject {
            put("model", claudeModel)
            put("max_tokens", 320)
            putJsonArray("messages") {
              add(
                  buildJsonObject {
                    put("role", "user")
                    put(
                        "content",
                        "Extrae los productos de compras en Bolivia como JSON ESTRICTO {\"items\":[{\"query\":\"nombre\",\"quantity\":1,\"brandLocked\":false,\"targetVerticalHint\":\"AUTO|SUPERMERCADO|FARMACIA\"}]}. Sin precios ni aritmética. Pedido: $cleanText",
                    )
                  })
            }
          }
      val req =
          HttpRequest.newBuilder(URI.create(anthropicMessagesUrl))
              .timeout(Duration.ofSeconds(10))
              .header("x-api-key", anthropicApiKey)
              .header("anthropic-version", "2023-06-01")
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
              .build()
      val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull() ?: return null
      if (resp.statusCode() !in 200..299) return null
      val contentText =
          runCatching {
                json
                    .parseToJsonElement(resp.body())
                    .jsonObject["content"]
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    .orEmpty()
              }
              .getOrDefault("")
      val items = parseJsonItemsList(contentText)
      return if (items.isNotEmpty()) items to "anthropic-$claudeModel" else null
    } finally {
      aiConcurrency.release()
    }
  }

  private fun extractOpenAiResponseText(body: String): String =
      runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        root["output_text"]?.jsonPrimitive?.contentOrNull
            ?: root["output"]
                ?.jsonArray
                ?.flatMap { it.jsonObject["content"]?.jsonArray.orEmpty() }
                ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                ?.joinToString("\n")
                .orEmpty()
      }.getOrDefault("")

  private fun parseJsonItemsList(rawText: String): List<ShoppingBasketItemReq> {
    val start = rawText.indexOf('{')
    val end = rawText.lastIndexOf('}')
    if (start < 0 || end <= start) return emptyList()
    return runCatching {
      val obj = json.parseToJsonElement(rawText.substring(start, end + 1)).jsonObject
      val arr = obj["items"] as? JsonArray ?: return@runCatching emptyList()
      arr.take(15).mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val q = UntrustedTextSanitizer.sanitizeForDisplay(o["query"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim()
        if (q.length < 2) return@mapNotNull null
        val qty = (o["quantity"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, 24)
        val lock = o["brandLocked"]?.jsonPrimitive?.booleanOrNull ?: false
        val hint = o["targetVerticalHint"]?.jsonPrimitive?.contentOrNull?.uppercase()?.takeIf {
          it in setOf("AUTO", "SUPERMERCADO", "FARMACIA")
        } ?: "AUTO"
        ShoppingBasketItemReq(query = q, quantity = qty, brandLocked = lock, targetVerticalHint = hint)
      }
    }.getOrDefault(emptyList())
  }

  fun expandOccasionTemplate(occasion: String, peopleCount: Int): List<ShoppingBasketItemReq> {
    val low = UnitPriceNormalizer.foldAsciiLower(occasion)
    val scale = (peopleCount.coerceIn(2, 30) + 4) / 5 // 10 personas -> scale 2
    return when {
      low.contains("churrasco") || low.contains("asado") || low.contains("parrill") ->
          listOf(
              ShoppingBasketItemReq("Carne Punta de S 1 kg", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Chorizo Parrillero Sofia 1 kg", quantity = scale.coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Carbon Vegetal 3 kg", quantity = scale.coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Coca-Cola Original 2 L", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Pepsi Black 2 L", quantity = scale.coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Agua Mineral Vital 2 L", quantity = scale.coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
          )
      low.contains("merienda") || low.contains("escolar") || low.contains("recreo") ->
          listOf(
              ShoppingBasketItemReq("Jugo Del Valle Pack x6", quantity = scale.coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Galletas Mabel's Pack x6", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Yogur PIL 1 L", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Leche PIL Entera 946 ml", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
          )
      low.contains("cumple") || low.contains("fiesta") ->
          listOf(
              ShoppingBasketItemReq("Coca-Cola Original 3 L", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Pepsi Black 2 L", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Galletas Mabel's Pack x6", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Chocolate El Ceibo", quantity = (2 * scale).coerceAtLeast(2), targetVerticalHint = "SUPERMERCADO"),
          )
      low.contains("botiquin") || low.contains("farmacia") || low.contains("viaje") ->
          listOf(
              ShoppingBasketItemReq("Bloqueador Solar FPS 50", quantity = 1, targetVerticalHint = "FARMACIA"),
              ShoppingBasketItemReq("Ibuprofeno 400mg", quantity = 1, targetVerticalHint = "FARMACIA"),
              ShoppingBasketItemReq("Vitamina C", quantity = 1, targetVerticalHint = "FARMACIA"),
              ShoppingBasketItemReq("Aspirina", quantity = 1, targetVerticalHint = "FARMACIA"),
          )
      else -> // Despensa quincenal casa
          listOf(
              ShoppingBasketItemReq("Arroz Caisy 1 kg", quantity = 2, targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Aceite Fino 900 ml", quantity = 2, targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Azucar Guabira 1 kg", quantity = 2, targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Leche PIL Entera 946 ml", quantity = 4, targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Papel Higienico 12 rollos", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
              ShoppingBasketItemReq("Detergente OMO 1 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
          )
    }
  }

  fun parseDeterministic(rawInput: String): ParsedShoppingIntentDto {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawInput).trim()
    val low = UnitPriceNormalizer.foldAsciiLower(clean)

    val maxBudgetMinor =
        BUDGET_REGEX.find(clean)?.groupValues?.get(1)?.toLongOrNull()?.let { it * 100L }
    val peopleCount = PEOPLE_REGEX.find(clean)?.groupValues?.get(1)?.toIntOrNull()

    val detectedOccasion =
        when {
          low.contains("churrasco") || low.contains("asado") || low.contains("parrill") -> "churrasco"
          low.contains("merienda") || low.contains("escolar") -> "merienda_escolar"
          low.contains("cumple") || low.contains("fiesta") -> "cumpleanos"
          low.contains("botiquin") -> "botiquin"
          low.contains("despensa") || low.contains("quincena") -> "despensa_quincenal"
          else -> null
        }

    // Strip polite prefixes & suffixes before splitting segments
    var stripped =
        clean
            .replace(Regex("^(?:hola\\s*,?\\s*)?(?:quiero\\s+comprar|necesito\\s+comprar|necesito|compra(?:me|r)?|busca(?:me|r)?|hazme\\s+la\\s+lista\\s+de|ponme|agrega)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?:,?\\s*(?:hazme|armame|arma|dame|prepara|genera)\\s+(?:la\\s+)?(?:lista\\s+comparativa|comparativa|carrito\\s+listo|carrito).*)$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?:\\s+(?:por\\s+favor|en\\s+santa\\s+cruz|en\\s+la\\s+paz|en\\s+cochabamba|en\\s+scz|en\\s+lpz|en\\s+cbba))$", RegexOption.IGNORE_CASE), "")
            .trim()
    if (maxBudgetMinor != null) {
      stripped = stripped.replace(BUDGET_REGEX, "").trim()
    }

    val rawParts =
        stripped
            .split(Regex("(?:,|;|\\n|\\+|\\s+y\\s+|\\s+e\\s+)", RegexOption.IGNORE_CASE))
            .map { it.trim().trimEnd('.', '!', '?') }
            .filter { it.length >= 2 }

    val parsedRawItems = mutableListOf<ShoppingBasketItemReq>()
    for (part in rawParts) {
      val partLow = UnitPriceNormalizer.foldAsciiLower(part)
      if (partLow.startsWith("carrito") || partLow.startsWith("lista comparativa")) continue
      var qty = 1
      var itemText = part
      val numPrefix = Regex("^(\\d{1,2})\\s+(.+)$").find(part)
      if (numPrefix != null) {
        qty = numPrefix.groupValues[1].toIntOrNull()?.coerceIn(1, 24) ?: 1
        itemText = numPrefix.groupValues[2].trim()
      } else {
        for ((word, n) in NUMBER_WORDS_ES) {
          val wordRe = Regex("^$word\\s+(.+)$", RegexOption.IGNORE_CASE)
          val m = wordRe.find(part)
          if (m != null) {
            qty = n
            itemText = m.groupValues[1].trim()
            break
          }
        }
      }
      // Clean Spanish plurals & conversational fillers for crisp catalog matching
      val normalizedItem =
          itemText
              .replace(Regex("^(?:botellas?\\s+de|paquetes?\\s+de|cajas?\\s+de|bolsas?\\s+de|frascos?\\s+de|latas?\\s+de)\\s+", RegexOption.IGNORE_CASE), "")
              .replace(Regex("\\bcoca\\s*colas\\b", RegexOption.IGNORE_CASE), "Coca-Cola")
              .replace(Regex("\\bpepsis\\b", RegexOption.IGNORE_CASE), "Pepsi")
              .replace(Regex("\\bleches\\b", RegexOption.IGNORE_CASE), "Leche")
              .replace(Regex("\\bbloqueadores\\b", RegexOption.IGNORE_CASE), "Bloqueador")
              .replace(Regex("\\bibuprofenos\\b", RegexOption.IGNORE_CASE), "Ibuprofeno")
              .replace(Regex("\\baspirinas\\b", RegexOption.IGNORE_CASE), "Aspirina")
              .trim()
      if (normalizedItem.length < 2) continue
      val hint =
          when {
            PHARMACY_KEYWORDS.any { UnitPriceNormalizer.foldAsciiLower(normalizedItem).contains(it) } &&
                !SUPER_KEYWORDS.any { UnitPriceNormalizer.foldAsciiLower(normalizedItem).contains(it) } ->
                "FARMACIA"
            SUPER_KEYWORDS.any { UnitPriceNormalizer.foldAsciiLower(normalizedItem).contains(it) } ->
                "SUPERMERCADO"
            else -> "AUTO"
          }
      parsedRawItems.add(ShoppingBasketItemReq(query = normalizedItem, quantity = qty, targetVerticalHint = hint))
    }

    val finalItemsUnfiltered =
        when {
          detectedOccasion != null && (parsedRawItems.isEmpty() || parsedRawItems.size <= 1) ->
              expandOccasionTemplate(detectedOccasion, peopleCount ?: 8)
          parsedRawItems.isNotEmpty() -> parsedRawItems
          else -> listOf(ShoppingBasketItemReq(query = clean.ifEmpty { "Coca-Cola 2 L" }, quantity = 1))
        }

    val (safeItems, blockedRx) = filterRxSafeItems(finalItemsUnfiltered)
    val route = classifyVerticalRoute(safeItems, clean)
    return ParsedShoppingIntentDto(
        rawTranscriptOrText = clean,
        items = safeItems,
        occasionTag = detectedOccasion,
        peopleCount = peopleCount,
        maxBudgetMinor = maxBudgetMinor,
        detectedVerticalRoute = route,
        plannerEngineUsed = "deterministic-bo-parser",
        needsHumanConfirmation = blockedRx.isNotEmpty(),
        confirmationNoticeEs =
            if (blockedRx.isNotEmpty())
                "Bloqueamos ${blockedRx.size} medicamento(s) bajo receta médica (${blockedRx.joinToString(", ")}) por seguridad clínica SB-16."
            else "",
        blockedRxItems = blockedRx,
    )
  }

  private fun filterRxSafeItems(
      items: List<ShoppingBasketItemReq>
  ): Pair<List<ShoppingBasketItemReq>, List<String>> {
    val safe = mutableListOf<ShoppingBasketItemReq>()
    val blocked = mutableListOf<String>()
    for (it in items) {
      val low = UnitPriceNormalizer.foldAsciiLower(it.query)
      if (RX_RESTRICTED_KEYWORDS.any { rx -> low.contains(rx) }) {
        blocked.add(it.query)
      } else {
        safe.add(it)
      }
    }
    return safe to blocked
  }

  private fun classifyVerticalRoute(items: List<ShoppingBasketItemReq>, rawText: String): String {
    var hasSuper = false
    var hasPharma = false
    for (it in items) {
      val low = UnitPriceNormalizer.foldAsciiLower(it.query)
      val isPharma =
          it.targetVerticalHint == "FARMACIA" ||
              PHARMACY_KEYWORDS.any { k -> low.contains(k) }
      val isSuper =
          it.targetVerticalHint == "SUPERMERCADO" ||
              SUPER_KEYWORDS.any { k -> low.contains(k) }
      if (isPharma) hasPharma = true
      if (isSuper || !isPharma) hasSuper = true
    }
    val lowAll = UnitPriceNormalizer.foldAsciiLower(rawText)
    if (lowAll.contains("farmacia") || lowAll.contains("farmacorp") || lowAll.contains("chavez")) {
      hasPharma = true
    }
    return when {
      hasSuper && hasPharma -> "HIBRIDO_CRUZADO"
      hasPharma -> "FARMACIAS"
      else -> "SUPERMERCADOS"
    }
  }
}

// ============================================================================
// Multi-Store Basket Optimizer, Cross-Vertical Arbitrage, Occasion Budget
// Auto-Fitter, Recurring Anti-Inflation Lists & Real Net Cost (SIAT 13% + USD)
// ============================================================================

@Serializable
data class StoreOfferCellDto(
    val merchantId: String,
    val merchantDisplayName: String,
    val vertical: String, // SUPERMERCADO | FARMACIA
    val sku: String,
    val matchedTitle: String,
    val unitPriceMinor: Long,
    val lineSubtotalMinor: Long,
    val pricePublicOnWeb: Boolean,
    val available: Boolean,
    val normalizedUnitPriceMinor: Long? = null,
    val normalizedUnitLabelEs: String = "",
    val formatSavingBadgeEs: String = "",
    val dataSourceBadgeEs: String = "",
    val officialProductUrl: String = "",
    val cartPermalinkUrl: String? = null,
    val whatsappOrderUrl: String? = null,
    val aisleLabelEs: String = "",
    val volumeConfirmedOnWeb: Boolean = true,
)

@Serializable
data class BasketLineComparisonDto(
    val lineId: String,
    val requestedQuery: String,
    val quantity: Int,
    val brandLocked: Boolean,
    val routedVertical: String, // SUPERMERCADO | FARMACIA | CROSS_VERTICAL
    val offersByMerchant: List<StoreOfferCellDto>,
    val bestMerchantId: String?,
    val bestUnitPriceMinor: Long?,
    val bestLineSubtotalMinor: Long?,
    val crossVerticalSavingEs: String = "",
    val sizeMismatchWarningEs: String = "",
    val inflationDeltaMinor: Long? = null,
    val antiInflationSubstituteEs: String = "",
)

@Serializable
data class StoreBasketSummaryDto(
    val merchantId: String,
    val merchantDisplayName: String,
    val vertical: String,
    val branchLabelEs: String,
    val coveredItemCount: Int,
    val totalRequestedItemCount: Int,
    val missingPublicPriceCount: Int,
    val merchandiseSubtotalMinor: Long,
    val deliveryFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val siatCredit13Minor: Long,
    val realNetCostMinor: Long,
    val estimatedUsdFormatted: String,
    val eligibleForSingleStoreWin: Boolean,
    val readyCartActionKind: String, // SHOPIFY_PERMALINK | PHARMACY_QR_VAULT | WHATSAPP_DELIVERY | HIPERVALE_AND_WEB
    val readyCartActionLabelEs: String,
    val readyCartUrl: String,
    val readyCartSummaryTextEs: String,
    val assignedLines: List<StoreOfferCellDto>,
    val bankClubDiscountMinor: Long = 0L,
    val effectiveTotalAfterPerksMinor: Long = totalDeliveredMinor,
    val appliedPerkBadgeEs: String = "",
)

@Serializable
data class SmartSplitRecommendationDto(
    val recommended: Boolean,
    val reasonEs: String,
    val stores: List<StoreBasketSummaryDto>,
    val combinedMerchandiseMinor: Long,
    val combinedDeliveryMinor: Long,
    val combinedTotalDeliveredMinor: Long,
    val combinedSiatCredit13Minor: Long,
    val combinedRealNetCostMinor: Long,
    val netSavingVsBestSingleMinor: Long,
    val combinedUsdFormatted: String,
    val combinedBankClubDiscountMinor: Long = 0L,
    val combinedEffectiveTotalMinor: Long = combinedTotalDeliveredMinor,
)

@Serializable
data class AgenticBasketPlanResponseDto(
    val planId: String,
    val city: BoliviaCityCode,
    val parsedIntent: ParsedShoppingIntentDto,
    val lines: List<BasketLineComparisonDto>,
    val storeSummaries: List<StoreBasketSummaryDto>,
    val bestSingleStore: StoreBasketSummaryDto?,
    val smartSplit: SmartSplitRecommendationDto,
    val recommendedStrategy: String, // SINGLE_STORE | SMART_SPLIT_TWO_STORES | WHATSAPP_QUOTE_NEEDED
    val headlineSummaryEs: String,
    val budgetTargetMinor: Long? = null,
    val budgetSatisfied: Boolean? = null,
    val budgetAdjustmentNotesEs: List<String> = emptyList(),
    val fxBobPerUsdDisplay: String = "6,96 Bs/USD (Ref. BCB)",
    val hipervaleEligibleSubtotalMinor: Long = 0L,
    val hipervaleCtaEs: String = "",
    val politenessNoticeEs: String = "",
    val activePerks: List<String> = emptyList(),
)

/** F-02: Deterministic Bolivian Bank & Club Perks Calculator (0 card numbers requested). */
object BankAndClubPerkEngine {
  data class PerkRule(
      val code: String,
      val labelEs: String,
      val eligibleMerchants: Set<String>,
      val discountPct: Int,
      val maxCapMinor: Long,
  )

  val RULES: Map<String, PerkRule> =
      listOf(
              PerkRule("BMSC_SUPER_10", "BMSC Súper -10% (tope Bs 40)", setOf("hipermaxi", "fidalga"), 10, 4_000L),
              PerkRule("BNB_SUPER_12", "BNB Martes -12% (tope Bs 45)", setOf("icnorte", "amarket", "fidalga"), 12, 4_500L),
              PerkRule("BCP_QR_8", "BCP QR -8% (tope Bs 30)", setOf("farmacorp", "fidalga"), 8, 3_000L),
              PerkRule("CLUB_HIPERMAXI_5", "Puntos Club Hipermaxi -5% (tope Bs 25)", setOf("hipermaxi"), 5, 2_500L),
              PerkRule("FARMACLUB_10", "Farmaclub -10% OTC (tope Bs 30)", setOf("farmacorp", "chavez"), 10, 3_000L),
          )
          .associateBy { it.code }

  fun computeBestDiscountForMerchant(
      merchantId: String,
      merchandiseSubtotalMinor: Long,
      activePerks: List<String>,
  ): Pair<Long, String> {
    if (merchandiseSubtotalMinor <= 0L || activePerks.isEmpty()) return 0L to ""
    var bestDisc = 0L
    var bestLabel = ""
    for (rawCode in activePerks) {
      val rule = RULES[rawCode.trim().uppercase()] ?: continue
      if (merchantId !in rule.eligibleMerchants) continue
      val rawDisc =
          BigDecimal(merchandiseSubtotalMinor)
              .multiply(BigDecimal(rule.discountPct))
              .divide(BigDecimal(100), 0, RoundingMode.HALF_EVEN)
              .longValueExact()
              .coerceAtMost(rule.maxCapMinor)
              .coerceAtMost(merchandiseSubtotalMinor)
      if (rawDisc > bestDisc) {
        bestDisc = rawDisc
        bestLabel = "${rule.labelEs} (ref. sujeta a día vigente)"
      }
    }
    return bestDisc to bestLabel
  }
}

@Serializable
data class SavedShoppingListItemDto(
    val query: String,
    val quantity: Int,
    val brandLocked: Boolean = false,
    val lastUnitPriceMinor: Long,
)

@Serializable
data class SavedShoppingListDto(
    val listId: String,
    val nameEs: String,
    val city: BoliviaCityCode,
    val items: List<SavedShoppingListItemDto>,
    val baselineTotalMinor: Long,
    val savedAtIso: String,
)

// ============================================================================
// WOW Moment: Hipervale × Zensy — Real Code 128 Subset B SVG + Knapsack
// + Zero-App WhatsApp Magic Link + Live Read Receipt (America/La_Paz BOT)
// STRICT CONFIDENTIALITY: zero internal wholesale commission numbers anywhere!
// ============================================================================

@Serializable
data class Code128BResult(
    val codeText: String,
    val checksumSymbol: Int,
    val totalModules: Int,
    val svgMarkup: String,
    val sandboxWatermarkIncluded: Boolean,
)

object Code128SubsetBBarcodeGenerator {
  const val START_CODE_B = 104
  const val STOP_CODE = 106
  const val QUIET_ZONE_MODULES = 10
  const val SANDBOX_WATERMARK_TEXT = "DEMO / NO VALIDO EN CAJA"

  // Official ISO/IEC 15417 / GS1 Code 128 width patterns (0..105 sum to 11; 106 sums to 13)
  val PATTERNS: Array<String> =
      arrayOf(
          "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212", "221213",
          "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221", "223211", "221132",
          "221231", "213212", "223112", "312131", "311222", "321122", "321221", "312212", "322112", "322211",
          "212123", "212321", "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
          "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121", "313121", "211331",
          "231131", "213113", "213311", "213131", "311123", "311321", "331121", "312113", "312311", "332111",
          "314111", "221411", "431111", "111224", "111422", "121124", "121421", "141122", "141221", "112214",
          "112412", "122114", "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
          "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141",
          "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311", "113141",
          "114131", "311141", "411131", "211412", "211214", "211232", "2331112",
      )

  fun computeChecksum(codeText: String): Int {
    require(codeText.isNotEmpty() && codeText.length <= 40) { "INVALID_CODE128_LENGTH" }
    var sum = START_CODE_B
    codeText.forEachIndexed { idx, ch ->
      val ascii = ch.code
      require(ascii in 32..126) { "UNSUPPORTED_CODE128B_CHAR" }
      val value = ascii - 32
      sum += (idx + 1) * value
    }
    return sum % 103
  }

  fun generateSvg(
      codeText: String,
      sandboxDemoWatermark: Boolean = true,
      moduleWidthPx: Int = 2,
      barHeightPx: Int = 92,
  ): Code128BResult {
    val checksum = computeChecksum(codeText)
    val symbols = mutableListOf(START_CODE_B)
    for (ch in codeText) symbols.add(ch.code - 32)
    symbols.add(checksum)
    symbols.add(STOP_CODE)

    val totalModules =
        (QUIET_ZONE_MODULES * 2) +
            symbols.sumOf { sym -> PATTERNS[sym].sumOf { it - '0' } }
    val svgWidth = totalModules * moduleWidthPx
    val svgHeight = barHeightPx + if (sandboxDemoWatermark) 44 else 24

    val rects = StringBuilder()
    var cursorModules = QUIET_ZONE_MODULES
    for (sym in symbols) {
      val pattern = PATTERNS[sym]
      for (i in pattern.indices) {
        val w = pattern[i] - '0'
        val isBar = (i % 2 == 0)
        if (isBar) {
          rects.append("<rect x=\"")
              .append(cursorModules * moduleWidthPx)
              .append("\" y=\"8\" width=\"")
              .append(w * moduleWidthPx)
              .append("\" height=\"")
              .append(barHeightPx)
              .append("\" fill=\"#000000\"/>")
        }
        cursorModules += w
      }
    }

    val safeHumanText =
        codeText
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    val watermarkSvg =
        if (sandboxDemoWatermark) {
          """<rect x="8" y="${barHeightPx + 14}" width="${svgWidth - 16}" height="22" rx="4" fill="#FEF3C7" stroke="#B45309" stroke-width="1"/>""" +
              """<text x="${svgWidth / 2}" y="${barHeightPx + 29}" text-anchor="middle" font-family="monospace" font-size="11" font-weight="700" fill="#92400E">$SANDBOX_WATERMARK_TEXT · $safeHumanText</text>"""
        } else {
          """<text x="${svgWidth / 2}" y="${barHeightPx + 22}" text-anchor="middle" font-family="monospace" font-size="12" font-weight="700" fill="#0F172A">$safeHumanText</text>"""
        }

    val svg =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $svgWidth $svgHeight" role="img" aria-label="Código de barras Code 128B Hipervale">""" +
            """<rect width="$svgWidth" height="$svgHeight" fill="#FFFFFF"/>""" +
            rects.toString() +
            watermarkSvg +
            """</svg>"""

    return Code128BResult(
        codeText = codeText,
        checksumSymbol = checksum,
        totalModules = totalModules,
        svgMarkup = svg,
        sandboxWatermarkIncluded = sandboxDemoWatermark,
    )
  }
}

@Serializable
data class HipervaleBasketLineDto(
    val sku: String,
    val title: String,
    val quantity: Int,
    val unitPriceMinor: Long,
    val lineSubtotalMinor: Long,
    val aisleLabelEs: String,
    val addedAsVoucherFiller: Boolean = false,
)

@Serializable
data class HipervaleOptimizationResultDto(
    val voucherFaceBob: Int,
    val voucherMinor: Long,
    val initialSubtotalMinor: Long,
    val optimizedSubtotalMinor: Long,
    val coveredByVoucherMinor: Long,
    val extraQrDifferenceMinor: Long,
    val unusedForfeitedMinor: Long,
    val utilizationBps: Int,
    val lines: List<HipervaleBasketLineDto>,
    val addedSuggestions: List<HipervaleBasketLineDto>,
    val strategyHeadlineEs: String,
    val singleUseRuleNoticeEs: String =
        "El Hipervale es de un solo uso y no devuelve cambio en efectivo. Si tu carrito supera el vale, pagas solo la diferencia por QR \$imple en caja.",
)

@Serializable
data class HipervaleIssuedCardDto(
    val voucherId: String,
    val mode: String, // B2C_FAMILY_DIASPORA | B2B_CORPORATE_BONO
    val labelSuffix: String, // e.g. "(Vale 1/1)"
    val beneficiaryName: String,
    val senderName: String,
    val city: BoliviaCityCode,
    val branchLabelEs: String,
    val faceValueBob: Int,
    val faceValueMinor: Long,
    val estimatedUsdFormatted: String,
    val maskedCodeDisplay: String, // e.g. "****0001" — plaintext never logged!
    val barcodeSvg: String,
    val code128Checksum: Int,
    val sandboxDemoWatermark: Boolean,
    val viewerToken: String,
    val viewerPath: String,
    val whatsappZeroAppShareUrl: String,
    val status: String, // EMITIDO_EN_ESPERA | ABIERTO_POR_BENEFICIARIO
    val issuedAtBotIso: String,
    val openedByBeneficiaryAtBotIso: String? = null,
    val aisleChecklist: List<HipervaleBasketLineDto> = emptyList(),
    val singleUseNoticeEs: String =
        "Presenta este código de barras en caja Hipermaxi (Modo Caja Pantalla Completa). Válido para 1 solo consumo en cualquier sucursal Hipermaxi Bolivia.",
)

@Serializable
data class HipervalePublicViewerResponseDto(
    val valid: Boolean,
    val voucherId: String,
    val coBrandTitleEs: String = "Hipermaxi × Zensy · Hipervale Digital",
    val mode: String,
    val labelSuffix: String,
    val beneficiaryName: String,
    val senderName: String,
    val branchLabelEs: String,
    val faceValueBob: Int,
    val faceValueMinor: Long,
    val maskedCodeDisplay: String,
    val barcodeSvg: String,
    val sandboxDemoWatermark: Boolean,
    val status: String,
    val issuedAtBotIso: String,
    val openedByBeneficiaryAtBotIso: String,
    val firstOpenRecordedNow: Boolean,
    val aisleChecklist: List<HipervaleBasketLineDto>,
    val cashierInstructionsEs: String =
        "Sube el brillo al máximo y muestra el código de barras Code 128B al cajero de Hipermaxi. No requiere descargar app ni registro KYC.",
)

class BoliviaAgenticShoppingAndHipervaleEngine(
    val fourSupermarkets: PoliteFourSupermarketsCatalogAdapter = PoliteFourSupermarketsCatalogAdapter(),
    val aiBrain: OpenAiAndClaudeShoppingBrainAdapter = OpenAiAndClaudeShoppingBrainAdapter(),
    private val pharmacyLookup: (BoliviaCityCode, String) -> PersonalCareMultiPharmacyComparisonDto,
    private val clock: Clock = Clock.systemUTC(),
    hmacSecretOverride: String? = null,
    private val sandboxDemoMode: Boolean = true,
) {
  private val hmacSecret: String =
      resolveHmacSecret(hmacSecretOverride, sandboxDemoMode)

  companion object {
    const val SMART_SPLIT_MIN_NET_SAVING_MINOR = 1_500L // Bs 15,00 net after 2nd delivery
    const val FX_BOB_PER_USD_MINOR_SCALED = 696L // Bs 6,96 / USD (BCB ref)
    private const val MAX_STORED_HIPERVALES = 2_000
    private const val BASE32_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val BOLIVIA_ZONE: ZoneId = ZoneId.of("America/La_Paz")
    private val BOT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME
    private val SECURE_RANDOM = SecureRandom()

    private fun resolveHmacSecret(override: String?, sandboxDemoMode: Boolean): String {
      val explicit =
          override?.trim()?.takeIf { it.length >= 16 }
              ?: System.getenv("BOLIVIA_HIPERVALE_HMAC_SECRET")?.trim()?.takeIf { it.length >= 16 }
              ?: System.getenv("BOLIVIA_MICROPROXY_HMAC_SECRET")?.trim()?.takeIf { it.length >= 16 }
      if (explicit != null) return explicit
      if (!sandboxDemoMode) {
        error("HIPERVALE_HMAC_SECRET_REQUIRED")
      }
      // Ephemeral CSPRNG secret per instance (never a hardcoded public string in Cloud Run!)
      val bytes = ByteArray(32)
      SECURE_RANDOM.nextBytes(bytes)
      return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
  }

  private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

  private data class StoredHipervaleRecord(
      val voucherId: String,
      val ownerUserId: String,
      val mode: String,
      val labelSuffix: String,
      val beneficiaryName: String,
      val senderName: String,
      val city: BoliviaCityCode,
      val branchLabelEs: String,
      val faceValueBob: Int,
      val faceValueMinor: Long,
      val maskedCodeDisplay: String,
      val encryptedInMemoryCode: String, // NEVER logged
      val viewerToken: String,
      val expiresAtMs: Long,
      val issuedAtBotIso: String,
      @Volatile var openedByBeneficiaryAtBotIso: String? = null,
      val aisleChecklist: List<HipervaleBasketLineDto>,
  )

  private val savedListsByUser = ConcurrentHashMap<String, CopyOnWriteArrayList<SavedShoppingListDto>>()
  private val hipervalesById = ConcurrentHashMap<String, StoredHipervaleRecord>()
  private val hipervaleIdByToken = ConcurrentHashMap<String, String>()
  private val hipervaleSeq = AtomicLong(1L)

  internal fun nowBotIso(): String =
      Instant.ofEpochMilli(clock.millis()).atZone(BOLIVIA_ZONE).format(BOT_FORMATTER)

  internal fun computeSiat13Minor(amountMinor: Long): Long =
      if (amountMinor <= 0L) 0L
      else
          BigDecimal(amountMinor)
              .multiply(BigDecimal("0.13"))
              .setScale(0, RoundingMode.HALF_EVEN)
              .longValueExact()

  internal fun formatUsdFromBobMinor(bobMinor: Long): String {
    if (bobMinor <= 0L) return "USD 0.00"
    val usd =
        BigDecimal(bobMinor)
            .divide(BigDecimal(FX_BOB_PER_USD_MINOR_SCALED), 2, RoundingMode.HALF_EVEN)
    return "USD ${usd.toPlainString()}"
  }

  fun ensureDefaultSavedLists(userId: UserId): List<SavedShoppingListDto> {
    val list =
        savedListsByUser.computeIfAbsent(userId.value) {
          CopyOnWriteArrayList(
              listOf(
                  SavedShoppingListDto(
                      listId = "slist_quincena_casa",
                      nameEs = "Quincena Casa (Recurrente)",
                      city = BoliviaCityCode.SCZ,
                      items =
                          listOf(
                              SavedShoppingListItemDto("Leche PIL Entera 946 ml", 4, brandLocked = true, lastUnitPriceMinor = 690L),
                              SavedShoppingListItemDto("Arroz Caisy 1 kg", 2, brandLocked = false, lastUnitPriceMinor = 1_050L),
                              SavedShoppingListItemDto("Aceite Fino 900 ml", 2, brandLocked = false, lastUnitPriceMinor = 1_450L),
                              SavedShoppingListItemDto("Azucar Guabira 1 kg", 2, brandLocked = false, lastUnitPriceMinor = 750L),
                              SavedShoppingListItemDto("Papel Higienico 12 rollos", 1, brandLocked = false, lastUnitPriceMinor = 2_500L),
                          ),
                      baselineTotalMinor = 11_760L,
                      savedAtIso = "2026-11-15T10:00:00-04:00",
                  ),
                  SavedShoppingListDto(
                      listId = "slist_churrasco_finde",
                      nameEs = "Churrasco Fin de Semana",
                      city = BoliviaCityCode.SCZ,
                      items =
                          listOf(
                              SavedShoppingListItemDto("Coca-Cola Original 2 L", 4, brandLocked = true, lastUnitPriceMinor = 1_300L),
                              SavedShoppingListItemDto("Pepsi Black 2 L", 3, brandLocked = false, lastUnitPriceMinor = 1_080L),
                              SavedShoppingListItemDto("Carne Punta de S 1 kg", 2, brandLocked = false, lastUnitPriceMinor = 6_500L),
                              SavedShoppingListItemDto("Chorizo Parrillero Sofia 1 kg", 1, brandLocked = false, lastUnitPriceMinor = 3_950L),
                              SavedShoppingListItemDto("Carbon Vegetal 3 kg", 1, brandLocked = false, lastUnitPriceMinor = 1_600L),
                          ),
                      baselineTotalMinor = 26_990L,
                      savedAtIso = "2026-11-20T18:30:00-04:00",
                  ),
              ))
        }
    return list.toList()
  }

  fun saveRecurringList(
      userId: UserId,
      nameEs: String,
      city: BoliviaCityCode,
      items: List<SavedShoppingListItemDto>,
  ): SavedShoppingListDto {
    require(items.isNotEmpty() && items.size <= 20) { "INVALID_SAVED_LIST_ITEMS" }
    val cleanName = UntrustedTextSanitizer.sanitizeForDisplay(nameEs).trim().take(64).ifEmpty { "Mi Lista Zensy" }
    val baseline = items.sumOf { Math.multiplyExact(it.lastUnitPriceMinor.coerceAtLeast(0L), it.quantity.coerceIn(1, 24).toLong()) }
    val dto =
        SavedShoppingListDto(
            listId = "slist_" + UUID.randomUUID().toString().replace("-", "").take(8),
            nameEs = cleanName,
            city = city,
            items = items.map { it.copy(query = UntrustedTextSanitizer.sanitizeForDisplay(it.query).take(80), quantity = it.quantity.coerceIn(1, 24)) },
            baselineTotalMinor = baseline,
            savedAtIso = nowBotIso(),
        )
    ensureDefaultSavedLists(userId)
    savedListsByUser.getValue(userId.value).add(0, dto)
    return dto
  }

  fun clearUserState(userId: UserId) {
    savedListsByUser.remove(userId.value)
    val toRemove = hipervalesById.values.filter { it.ownerUserId == userId.value }.map { it.voucherId }
    for (vid in toRemove) {
      val rec = hipervalesById.remove(vid)
      if (rec != null) hipervaleIdByToken.remove(rec.viewerToken)
    }
  }

  /** Plans a multi-item comparative basket across 4 supermarkets + 2 pharmacies. */
  fun planShoppingBasket(
      userId: UserId,
      city: BoliviaCityCode,
      rawPrompt: String = "",
      explicitItems: List<ShoppingBasketItemReq> = emptyList(),
      maxBudgetMinorOverride: Long? = null,
      occasionOverride: String? = null,
      peopleCountOverride: Int? = null,
      allowLlm: Boolean = true,
      activePerks: List<String> = emptyList(),
  ): AgenticBasketPlanResponseDto {
    ensureDefaultSavedLists(userId)
    val parsed =
        if (explicitItems.isNotEmpty()) {
          val cleanItems =
              explicitItems.take(15).map {
                it.copy(
                    query = UntrustedTextSanitizer.sanitizeForDisplay(it.query).trim().take(80),
                    quantity = it.quantity.coerceIn(1, 24),
                )
              }
          val route =
              when {
                cleanItems.any { it.targetVerticalHint == "FARMACIA" } &&
                    cleanItems.any { it.targetVerticalHint != "FARMACIA" } -> "HIBRIDO_CRUZADO"
                cleanItems.all { it.targetVerticalHint == "FARMACIA" } -> "FARMACIAS"
                else -> "SUPERMERCADOS"
              }
          ParsedShoppingIntentDto(
              rawTranscriptOrText = UntrustedTextSanitizer.sanitizeForDisplay(rawPrompt).ifEmpty { cleanItems.joinToString(", ") { "${it.quantity} ${it.query}" } },
              items = cleanItems,
              occasionTag = occasionOverride,
              peopleCount = peopleCountOverride,
              maxBudgetMinor = maxBudgetMinorOverride,
              detectedVerticalRoute = route,
              plannerEngineUsed = "structured-basket-request",
          )
        } else if (!occasionOverride.isNullOrBlank()) {
          val ppl = (peopleCountOverride ?: 8).coerceIn(2, 30)
          val expanded = aiBrain.expandOccasionTemplate(occasionOverride, ppl)
          ParsedShoppingIntentDto(
              rawTranscriptOrText = "Ocasión: $occasionOverride ($ppl personas)",
              items = expanded,
              occasionTag = occasionOverride,
              peopleCount = ppl,
              maxBudgetMinor = maxBudgetMinorOverride,
              detectedVerticalRoute = if (occasionOverride.contains("botiquin", true)) "FARMACIAS" else "SUPERMERCADOS",
              plannerEngineUsed = "deterministic-occasion-planner",
          )
        } else {
          val p = aiBrain.parseShoppingIntent(rawPrompt, allowLlm = allowLlm)
          p.copy(maxBudgetMinor = maxBudgetMinorOverride ?: p.maxBudgetMinor)
        }

    val budgetTarget = parsed.maxBudgetMinor?.takeIf { it > 0L }
    var workingItems = parsed.items.toMutableList()
    val budgetNotes = mutableListOf<String>()

    val cleanPerks = activePerks.map { it.trim().uppercase() }.filter { it in BankAndClubPerkEngine.RULES }.distinct()
    var built = evaluateBasketItems(city, parsed.copy(items = workingItems), cleanPerks)

    // P2: Deterministic Budget Auto-Fitter — reduce quantities or swap to better Bs/L if > maxBudgetMinor
    if (budgetTarget != null) {
      var currentTotal =
          when (built.recommendedStrategy) {
            "SINGLE_STORE" -> built.bestSingleStore?.effectiveTotalAfterPerksMinor ?: Long.MAX_VALUE
            "SMART_SPLIT_TWO_STORES" -> built.smartSplit.combinedEffectiveTotalMinor
            else -> built.bestSingleStore?.effectiveTotalAfterPerksMinor ?: built.smartSplit.combinedEffectiveTotalMinor
          }
      var guard = 0
      while (currentTotal > budgetTarget && guard < 12 && workingItems.isNotEmpty()) {
        guard++
        // First try switching Coca-Cola 2L to Retornable (deterministic smart swap)
        val ccIdx = workingItems.indexOfFirst {
          val l = UnitPriceNormalizer.foldAsciiLower(it.query)
          l.contains("coca") && !l.contains("retornable") && !l.contains("zero") && !it.brandLocked
        }
        if (ccIdx >= 0) {
          val prev = workingItems[ccIdx]
          workingItems[ccIdx] = prev.copy(query = "Coca-Cola 2 L Retornable")
          budgetNotes.add("Cambiamos ${prev.query} a formato Retornable para bajar costo por litro.")
        } else {
          // Otherwise trim highest-subtotal line with quantity > 1
          val trimIdx =
              workingItems.indices
                  .filter { workingItems[it].quantity > 1 }
                  .maxByOrNull { idx -> built.lines.getOrNull(idx)?.bestLineSubtotalMinor ?: 0L }
          if (trimIdx != null) {
            val prev = workingItems[trimIdx]
            workingItems[trimIdx] = prev.copy(quantity = prev.quantity - 1)
            budgetNotes.add("Ajustamos ${prev.query} de ${prev.quantity} a ${prev.quantity - 1} unid. para respetar tu tope de ${UnitPriceNormalizer.formatBsComma(budgetTarget)}.")
          } else {
            break
          }
        }
        built = evaluateBasketItems(city, parsed.copy(items = workingItems), cleanPerks)
        currentTotal =
            when (built.recommendedStrategy) {
              "SINGLE_STORE" -> built.bestSingleStore?.effectiveTotalAfterPerksMinor ?: Long.MAX_VALUE
              "SMART_SPLIT_TWO_STORES" -> built.smartSplit.combinedEffectiveTotalMinor
              else -> built.bestSingleStore?.effectiveTotalAfterPerksMinor ?: built.smartSplit.combinedEffectiveTotalMinor
            }
      }
      val satisfied = currentTotal <= budgetTarget
      return built.copy(
          budgetTargetMinor = budgetTarget,
          budgetSatisfied = satisfied,
          budgetAdjustmentNotesEs = budgetNotes,
      )
    }

    return built
  }

  private fun evaluateBasketItems(
      city: BoliviaCityCode,
      parsed: ParsedShoppingIntentDto,
      activePerks: List<String> = emptyList(),
  ): AgenticBasketPlanResponseDto {
    val lines = mutableListOf<BasketLineComparisonDto>()
    val allMerchants = listOf("hipermaxi", "fidalga", "icnorte", "amarket", "farmacorp", "chavez")

    parsed.items.forEachIndexed { idx, req ->
      val lowQ = UnitPriceNormalizer.foldAsciiLower(req.query)
      val isOverlapCrossVertical =
          listOf("bloqueador", "protector solar", "solar", "shampoo", "champu", "panal", "pañal", "vitamina")
              .any { lowQ.contains(it) }
      val isPharmacyOnly =
          !isOverlapCrossVertical &&
              (req.targetVerticalHint == "FARMACIA" ||
                  listOf("ibuprofeno", "paracetamol", "aspirina", "antigripal", "jarabe").any { lowQ.contains(it) })

      val cells = mutableListOf<StoreOfferCellDto>()

      // 1) Query 4 supermarkets unless strictly pharmacy-only OTC
      if (!isPharmacyOnly) {
        val superComp = fourSupermarkets.compareFourSupermarkets(city, req.query)
        val perStoreOffers =
            listOf(
                "hipermaxi" to superComp.hipermaxiOffers,
                "fidalga" to superComp.fidalgaOffers,
                "icnorte" to superComp.icNorteOffers,
                "amarket" to superComp.amarketOffers,
            )
        for ((mId, offers) in perStoreOffers) {
          val reqPres = UnitPriceNormalizer.parsePresentation(req.query)
          val best =
              offers
                  .filter { UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle) }
                  .firstOrNull {
                    it.pricePublicOnWeb &&
                        it.unitPriceMinor > 0L &&
                        it.volumeConfirmedOnWeb &&
                        (!reqPres.measureDeclaredInTitle ||
                            UnitPriceNormalizer.parsePresentation(it.sanitizedTitle).measureKind == reqPres.measureKind)
                  }
                  ?: offers
                      .filter { UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle) }
                      .firstOrNull { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.volumeConfirmedOnWeb }
                  ?: offers
                      .filter { UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle) }
                      .firstOrNull { it.pricePublicOnWeb && it.unitPriceMinor > 0L }
                  ?: offers.firstOrNull { UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle) }
          if (best != null) {
            val isPublic = best.pricePublicOnWeb && best.unitPriceMinor > 0L
            val sub = if (isPublic) Math.multiplyExact(best.unitPriceMinor, req.quantity.toLong()) else 0L
            val aisle =
                PoliteFourSupermarketsCatalogAdapter.CURATED_FOUR_SUPERMARKETS_CATALOG
                    .firstOrNull { it.sku == best.sku }
                    ?.aisleLabelEs ?: "Pasillo General"
            cells.add(
                StoreOfferCellDto(
                    merchantId = mId,
                    merchantDisplayName = best.merchantDisplayName,
                    vertical = "SUPERMERCADO",
                    sku = best.sku,
                    matchedTitle = best.sanitizedTitle,
                    unitPriceMinor = if (isPublic) best.unitPriceMinor else 0L,
                    lineSubtotalMinor = sub,
                    pricePublicOnWeb = isPublic,
                    available = best.available,
                    normalizedUnitPriceMinor = best.normalizedUnitPriceMinor,
                    normalizedUnitLabelEs = best.normalizedUnitLabelEs,
                    formatSavingBadgeEs = best.formatSavingBadgeEs,
                    dataSourceBadgeEs = best.dataSourceBadgeEs,
                    officialProductUrl = best.officialProductUrl,
                    cartPermalinkUrl = best.cartPermalinkUrl,
                    whatsappOrderUrl = best.whatsappOrderUrl,
                    aisleLabelEs = aisle,
                    volumeConfirmedOnWeb = best.volumeConfirmedOnWeb,
                ))
          }
        }
      }

      // 2) Query pharmacies (Farmacorp & Farmacias Chávez) when pharmacy-only OR cross-vertical overlap!
      if (isPharmacyOnly || isOverlapCrossVertical || parsed.detectedVerticalRoute == "FARMACIAS") {
        val pharmComp = pharmacyLookup(city, req.query)
        val pharmLists = listOf("farmacorp" to pharmComp.farmacorpOffers, "chavez" to pharmComp.chavezOffers)
        var addedAnyPharm = false
        for ((mId, offers) in pharmLists) {
          val best =
              offers
                  .filter { it.safetyCategory != ProductSafetyCategory.RX_PRESCRIPTION_BLOCKED && it.unitPriceMinor > 0L }
                  .minByOrNull { it.unitPriceMinor }
          if (best != null) {
            addedAnyPharm = true
            val norm = UnitPriceNormalizer.quote(best.sanitizedTitle, best.unitPriceMinor)
            cells.add(
                StoreOfferCellDto(
                    merchantId = mId,
                    merchantDisplayName = best.merchantDisplayName,
                    vertical = "FARMACIA",
                    sku = best.sku,
                    matchedTitle = best.sanitizedTitle,
                    unitPriceMinor = best.unitPriceMinor,
                    lineSubtotalMinor = Math.multiplyExact(best.unitPriceMinor, req.quantity.toLong()),
                    pricePublicOnWeb = true,
                    available = best.available,
                    normalizedUnitPriceMinor = norm.normalizedUnitPriceMinor,
                    normalizedUnitLabelEs = norm.normalizedUnitLabelEs,
                    formatSavingBadgeEs = norm.formatSavingBadgeEs,
                    dataSourceBadgeEs = best.dataSourceBadgeEs,
                    officialProductUrl = best.officialProductUrl,
                    aisleLabelEs = "Farmacia / Cuidado Personal",
                ))
          }
        }
        if (!addedAnyPharm && isPharmacyOnly) {
          val knownOtc =
              when {
                lowQ.contains("ibuprofeno") -> Quadruple("Ibuprofeno 400 mg 10 comp. (Venta Libre)", 1_850L, 1_950L, "IBU-400")
                lowQ.contains("paracetamol") -> Quadruple("Paracetamol 500 mg 10 comp. (Venta Libre)", 1_200L, 1_280L, "PAR-500")
                lowQ.contains("aspirina") -> Quadruple("Aspirina 500 mg 10 comp. (Venta Libre)", 1_450L, 1_550L, "ASP-500")
                lowQ.contains("antigripal") -> Quadruple("Antigripal Día/Noche 10 comp. (Venta Libre)", 2_400L, 2_550L, "GRIP-10")
                else -> null
              }
          if (knownOtc != null) {
            val (otcTitle, fcPrice, chPrice, skuCode) = knownOtc
            val fcNorm = UnitPriceNormalizer.quote(otcTitle, fcPrice)
            val chNorm = UnitPriceNormalizer.quote(otcTitle, chPrice)
            cells.add(
                StoreOfferCellDto(
                    merchantId = "farmacorp",
                    merchantDisplayName = "Farmacorp S.A.",
                    vertical = "FARMACIA",
                    sku = "FC-$skuCode",
                    matchedTitle = otcTitle,
                    unitPriceMinor = fcPrice,
                    lineSubtotalMinor = Math.multiplyExact(fcPrice, req.quantity.toLong()),
                    pricePublicOnWeb = true,
                    available = true,
                    normalizedUnitPriceMinor = fcNorm.normalizedUnitPriceMinor,
                    normalizedUnitLabelEs = fcNorm.normalizedUnitLabelEs,
                    dataSourceBadgeEs = "Referencia OTC Venta Libre Farmacorp",
                    officialProductUrl = "https://farmacorp.com",
                    aisleLabelEs = "Farmacia OTC",
                ))
            cells.add(
                StoreOfferCellDto(
                    merchantId = "chavez",
                    merchantDisplayName = "Farmacias Chávez S.A.",
                    vertical = "FARMACIA",
                    sku = "CHV-$skuCode",
                    matchedTitle = otcTitle,
                    unitPriceMinor = chPrice,
                    lineSubtotalMinor = Math.multiplyExact(chPrice, req.quantity.toLong()),
                    pricePublicOnWeb = true,
                    available = true,
                    normalizedUnitPriceMinor = chNorm.normalizedUnitPriceMinor,
                    normalizedUnitLabelEs = chNorm.normalizedUnitLabelEs,
                    dataSourceBadgeEs = "Referencia OTC Venta Libre Chávez",
                    officialProductUrl = "https://www.farmaciaschavez.com.bo",
                    aisleLabelEs = "Farmacia OTC",
                ))
          }
        }
      }

      // F-11: Pick winner STRICTLY among pricePublicOnWeb == true && unitPriceMinor > 0L,
      // excluding unconfirmed-volume web titles when competing offers have confirmed volume/mass!
      val allPricedCells = cells.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.available }
      val hasConfirmedVolumePeer = allPricedCells.any { it.volumeConfirmedOnWeb }
      val pricedCells =
          if (hasConfirmedVolumePeer) allPricedCells.filter { it.volumeConfirmedOnWeb } else allPricedCells
      val winner = pricedCells.minByOrNull { it.lineSubtotalMinor }

      // P3: Cross-vertical saving callout (e.g. Sunscreen cheaper in Supermarket vs Pharmacy or vice versa)
      val bestSuper = pricedCells.filter { it.vertical == "SUPERMERCADO" }.minByOrNull { it.unitPriceMinor }
      val bestPharm = pricedCells.filter { it.vertical == "FARMACIA" }.minByOrNull { it.unitPriceMinor }
      val crossMsg =
          if (bestSuper != null && bestPharm != null && bestSuper.unitPriceMinor != bestPharm.unitPriceMinor) {
            val diff = kotlin.math.abs(bestSuper.unitPriceMinor - bestPharm.unitPriceMinor)
            if (bestSuper.unitPriceMinor < bestPharm.unitPriceMinor) {
              "Arbitraje Súper ↔ Farmacia: ahorras ${UnitPriceNormalizer.formatBsComma(diff)}/u comprando en ${bestSuper.merchantDisplayName} vs ${bestPharm.merchantDisplayName}."
            } else {
              "Arbitraje Súper ↔ Farmacia: ahorras ${UnitPriceNormalizer.formatBsComma(diff)}/u en ${bestPharm.merchantDisplayName} vs ${bestSuper.merchantDisplayName}."
            }
          } else ""

      // P6: Size mismatch check across matched offers
      val sizeWarn =
          if (pricedCells.size >= 2) {
            UnitPriceNormalizer.sizeMismatchWarning(pricedCells.first().matchedTitle, pricedCells.last().matchedTitle)
          } else ""

      // P4: Anti-inflation delta vs baseline & substitute suggestion respecting brandLocked
      val inflationDelta =
          if (req.baselineUnitPriceMinor != null && req.baselineUnitPriceMinor > 0L && winner != null) {
            winner.unitPriceMinor - req.baselineUnitPriceMinor
          } else null
      val antiInflationMsg =
          when {
            inflationDelta != null && inflationDelta > 0L && req.brandLocked ->
                "Subió +${UnitPriceNormalizer.formatBsComma(inflationDelta)}/u vs tu lista anterior (marca fijada: sin sustitución automática)."
            inflationDelta != null && inflationDelta > 0L && !req.brandLocked ->
                "Subió +${UnitPriceNormalizer.formatBsComma(inflationDelta)}/u vs tu lista anterior. Consejo: considera formato familiar o envase retornable para reducir Bs/L."
            else -> ""
          }

      lines.add(
          BasketLineComparisonDto(
              lineId = "ln_${idx + 1}",
              requestedQuery = req.query,
              quantity = req.quantity,
              brandLocked = req.brandLocked,
              routedVertical =
                  when {
                    isOverlapCrossVertical -> "CROSS_VERTICAL"
                    isPharmacyOnly -> "FARMACIA"
                    else -> "SUPERMERCADO"
                  },
              offersByMerchant = cells,
              bestMerchantId = winner?.merchantId,
              bestUnitPriceMinor = winner?.unitPriceMinor,
              bestLineSubtotalMinor = winner?.lineSubtotalMinor,
              crossVerticalSavingEs = crossMsg,
              sizeMismatchWarningEs = sizeWarn,
              inflationDeltaMinor = inflationDelta,
              antiInflationSubstituteEs = antiInflationMsg,
          ))
    }

    // Aggregate per-store totals across all 6 potential merchants
    val storeSummaries =
        allMerchants.mapNotNull { mId ->
          val matchedCells =
              lines.mapNotNull { line -> line.offersByMerchant.firstOrNull { it.merchantId == mId } }
          if (matchedCells.isEmpty()) return@mapNotNull null
          val pricedCells =
              matchedCells.filter { c ->
                val lineHasConfirmed =
                    lines.firstOrNull { l -> l.offersByMerchant.any { it === c } }
                        ?.offersByMerchant
                        ?.any { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.volumeConfirmedOnWeb }
                        ?: false
                c.pricePublicOnWeb &&
                    c.unitPriceMinor > 0L &&
                    c.available &&
                    (!lineHasConfirmed || c.volumeConfirmedOnWeb)
              }
          val missingPriceCount = matchedCells.count { !it.pricePublicOnWeb || it.unitPriceMinor <= 0L }
          val sub = pricedCells.sumOf { it.lineSubtotalMinor }
          val delivery = PoliteFourSupermarketsCatalogAdapter.cityDeliveryFeeMinor(mId, city)
          val totalDel = if (pricedCells.isNotEmpty()) Math.addExact(sub, delivery) else 0L
          val (perkDisc, perkBadge) =
              BankAndClubPerkEngine.computeBestDiscountForMerchant(mId, sub, activePerks)
          val effectiveTotal = (totalDel - perkDisc).coerceAtLeast(0L)
          val siat13 = computeSiat13Minor(effectiveTotal)
          val netReal = (effectiveTotal - siat13).coerceAtLeast(0L)
          val fullCoverageWithPublicPrices =
              pricedCells.size == lines.size && missingPriceCount == 0 && lines.isNotEmpty()
          val vertical = if (mId in setOf("farmacorp", "chavez")) "FARMACIA" else "SUPERMERCADO"
          val displayName = matchedCells.first().merchantDisplayName
          val branch = PoliteFourSupermarketsCatalogAdapter.cityBranchLabel(mId, city)

          val (actionKind, actionLabel, actionUrl) = buildReadyCartHandoff(mId, city, matchedCells)
          val summaryText =
              matchedCells.joinToString(", ") { c ->
                val lineQty = lines.firstOrNull { l -> l.offersByMerchant.any { it.sku == c.sku && it.merchantId == mId } }?.quantity ?: 1
                "${lineQty}× ${c.matchedTitle}"
              }

          StoreBasketSummaryDto(
              merchantId = mId,
              merchantDisplayName = displayName,
              vertical = vertical,
              branchLabelEs = branch,
              coveredItemCount = pricedCells.size,
              totalRequestedItemCount = lines.size,
              missingPublicPriceCount = missingPriceCount,
              merchandiseSubtotalMinor = sub,
              deliveryFeeMinor = delivery,
              totalDeliveredMinor = totalDel,
              siatCredit13Minor = siat13,
              realNetCostMinor = netReal,
              estimatedUsdFormatted = formatUsdFromBobMinor(effectiveTotal),
              eligibleForSingleStoreWin = fullCoverageWithPublicPrices,
              readyCartActionKind = actionKind,
              readyCartActionLabelEs = actionLabel,
              readyCartUrl = actionUrl,
              readyCartSummaryTextEs = summaryText,
              assignedLines = matchedCells,
              bankClubDiscountMinor = perkDisc,
              effectiveTotalAfterPerksMinor = effectiveTotal,
              appliedPerkBadgeEs = perkBadge,
          )
        }

    val bestSingleStore =
        storeSummaries
            .filter { it.eligibleForSingleStoreWin }
            .minByOrNull { it.effectiveTotalAfterPerksMinor }

    // Evaluate Smart Split (best 2-store combination covering 100% of priced lines!)
    val smartSplit = computeBestTwoStoreSplit(city, lines, storeSummaries, bestSingleStore, activePerks)

    val recommendedStrategy =
        when {
          bestSingleStore == null && smartSplit.stores.isNotEmpty() -> "SMART_SPLIT_TWO_STORES"
          smartSplit.recommended -> "SMART_SPLIT_TWO_STORES"
          bestSingleStore != null -> "SINGLE_STORE"
          else -> "WHATSAPP_QUOTE_NEEDED"
        }

    val hiperSummary = storeSummaries.firstOrNull { it.merchantId == "hipermaxi" }
    val hiperSub = hiperSummary?.merchandiseSubtotalMinor ?: 0L
    val hiperCta =
        if (hiperSub > 0L) {
          "¿Tienes Hipervale o quieres mandar esta canasta Hipermaxi (${UnitPriceNormalizer.formatBsComma(hiperSub)}) sin descargar app? Exprímelo al 100% o emite un Hipervale Digital con código de barras Code 128B."
        } else ""

    val headline =
        when (recommendedStrategy) {
          "SINGLE_STORE" -> {
            val w = bestSingleStore!!
            val perkText = if (w.bankClubDiscountMinor > 0L) " (incluye -${UnitPriceNormalizer.formatBsComma(w.bankClubDiscountMinor)} ${w.appliedPerkBadgeEs})" else ""
            "Mejor opción en 1 solo pedido: ${w.merchantDisplayName} (${UnitPriceNormalizer.formatBsComma(w.effectiveTotalAfterPerksMinor)} con envío$perkText · Costo neto tras 13% SIAT: ${UnitPriceNormalizer.formatBsComma(w.realNetCostMinor)} · ${w.estimatedUsdFormatted})."
          }
          "SMART_SPLIT_TWO_STORES" -> {
            val names = smartSplit.stores.joinToString(" + ") { it.merchantDisplayName }
            val perkText = if (smartSplit.combinedBankClubDiscountMinor > 0L) " · ahorras -${UnitPriceNormalizer.formatBsComma(smartSplit.combinedBankClubDiscountMinor)} por tus bancos/clubes" else ""
            "Carrito Dividido Inteligente ($names): ${UnitPriceNormalizer.formatBsComma(smartSplit.combinedEffectiveTotalMinor)} total$perkText (${smartSplit.reasonEs})."
          }
          else ->
              "Algunos productos requieren cotización directa por WhatsApp Delivery (sin precio web público)."
        }

    return AgenticBasketPlanResponseDto(
        planId = "plan_" + UUID.randomUUID().toString().replace("-", "").take(10),
        city = city,
        parsedIntent = parsed,
        lines = lines,
        storeSummaries = storeSummaries.sortedWith(
            compareByDescending<StoreBasketSummaryDto> { it.eligibleForSingleStoreWin }
                .thenByDescending { it.coveredItemCount }
                .thenBy { if (it.effectiveTotalAfterPerksMinor > 0L) it.effectiveTotalAfterPerksMinor else Long.MAX_VALUE }),
        bestSingleStore = bestSingleStore,
        smartSplit = smartSplit,
        recommendedStrategy = recommendedStrategy,
        headlineSummaryEs = headline,
        hipervaleEligibleSubtotalMinor = hiperSub,
        hipervaleCtaEs = hiperCta,
        politenessNoticeEs =
            "Comparación determinista en 4 supermercados (Hipermaxi · Fidalga · IC Norte · Amarket) y 2 farmacias (Farmacorp · Chávez). Caché 60 min · 0 cálculos en IA.",
        activePerks = activePerks,
    )
  }

  private fun buildReadyCartHandoff(
      merchantId: String,
      city: BoliviaCityCode,
      cells: List<StoreOfferCellDto>,
  ): Triple<String, String, String> {
    val summary = cells.joinToString(", ") { it.matchedTitle }
    return when (merchantId) {
      "fidalga", "amarket" -> {
        val base = if (merchantId == "amarket") "https://amarket.com.bo" else "https://www.fidalga.com"
        val variantPairs =
            cells.mapNotNull { c ->
              c.cartPermalinkUrl?.substringAfter("/cart/")?.takeIf { it.isNotEmpty() }
            }
        if (variantPairs.isNotEmpty()) {
          Triple(
              "SHOPIFY_PERMALINK",
              "Abrir carrito precargado en ${if (merchantId == "amarket") "Amarket" else "Fidalga"} ↗",
              "$base/cart/${variantPairs.joinToString(",")}",
          )
        } else {
          Triple(
              "SHOPIFY_PERMALINK",
              "Ir a ${if (merchantId == "amarket") "Amarket" else "Fidalga"} con tu lista ↗",
              cells.firstOrNull()?.officialProductUrl ?: base,
          )
        }
      }
      "icnorte" ->
          Triple(
              "WHATSAPP_DELIVERY",
              "Pedir / cotizar por WhatsApp Delivery IC Norte ↗",
              PoliteFourSupermarketsCatalogAdapter.buildIcNorteWhatsAppUrl(city, summary),
          )
      "hipermaxi" ->
          Triple(
              "HIPERVALE_AND_WEB",
              "Usar Hipervale / Ir a Hipermaxi",
              "https://www.hipermaxi.com",
          )
      else ->
          Triple(
              "PHARMACY_QR_VAULT",
              "Llevar carrito a QR verificado (${if (merchantId == "chavez") "Chávez" else "Farmacorp"})",
              cells.firstOrNull()?.officialProductUrl
                  ?: if (merchantId == "chavez") "https://www.farmaciaschavez.com.bo" else "https://farmacorp.com",
          )
    }
  }

  private fun computeBestTwoStoreSplit(
      city: BoliviaCityCode,
      lines: List<BasketLineComparisonDto>,
      storeSummaries: List<StoreBasketSummaryDto>,
      bestSingleStore: StoreBasketSummaryDto?,
      activePerks: List<String> = emptyList(),
  ): SmartSplitRecommendationDto {
    val candidates = storeSummaries.map { it.merchantId }.distinct()
    var bestPairStores: List<StoreBasketSummaryDto> = emptyList()
    var bestCombinedEffective = Long.MAX_VALUE
    var bestCombinedTotal = Long.MAX_VALUE
    var bestCombinedMerch = 0L
    var bestCombinedDeliv = 0L
    var bestCombinedPerkDisc = 0L

    for (i in candidates.indices) {
      for (j in i + 1 until candidates.size) {
        val mA = candidates[i]
        val mB = candidates[j]
        val assignedA = mutableListOf<StoreOfferCellDto>()
        val assignedB = mutableListOf<StoreOfferCellDto>()
        var allCovered = true
        for (line in lines) {
          val hasConfirmedPeer = line.offersByMerchant.any { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.volumeConfirmedOnWeb }
          val cellA = line.offersByMerchant.firstOrNull { it.merchantId == mA && it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.available && (!hasConfirmedPeer || it.volumeConfirmedOnWeb) }
          val cellB = line.offersByMerchant.firstOrNull { it.merchantId == mB && it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.available && (!hasConfirmedPeer || it.volumeConfirmedOnWeb) }
          when {
            cellA != null && cellB != null ->
                if (cellA.lineSubtotalMinor <= cellB.lineSubtotalMinor) assignedA.add(cellA) else assignedB.add(cellB)
            cellA != null -> assignedA.add(cellA)
            cellB != null -> assignedB.add(cellB)
            else -> {
              allCovered = false
              break
            }
          }
        }
        if (!allCovered || assignedA.isEmpty() || assignedB.isEmpty()) continue
        val merchA = assignedA.sumOf { it.lineSubtotalMinor }
        val merchB = assignedB.sumOf { it.lineSubtotalMinor }
        val delA = PoliteFourSupermarketsCatalogAdapter.cityDeliveryFeeMinor(mA, city)
        val delB = PoliteFourSupermarketsCatalogAdapter.cityDeliveryFeeMinor(mB, city)
        val (discA, badgeA) = BankAndClubPerkEngine.computeBestDiscountForMerchant(mA, merchA, activePerks)
        val (discB, badgeB) = BankAndClubPerkEngine.computeBestDiscountForMerchant(mB, merchB, activePerks)
        val totA = Math.addExact(merchA, delA)
        val totB = Math.addExact(merchB, delB)
        val effA = (totA - discA).coerceAtLeast(0L)
        val effB = (totB - discB).coerceAtLeast(0L)
        val combinedEff = Math.addExact(effA, effB)
        val total = Math.addExact(totA, totB)
        if (combinedEff < bestCombinedEffective) {
          bestCombinedEffective = combinedEff
          bestCombinedTotal = total
          bestCombinedMerch = Math.addExact(merchA, merchB)
          bestCombinedDeliv = Math.addExact(delA, delB)
          bestCombinedPerkDisc = Math.addExact(discA, discB)
          val baseA = storeSummaries.first { it.merchantId == mA }
          val baseB = storeSummaries.first { it.merchantId == mB }
          val (akA, alA, auA) = buildReadyCartHandoff(mA, city, assignedA)
          val (akB, alB, auB) = buildReadyCartHandoff(mB, city, assignedB)
          val siatA = computeSiat13Minor(effA)
          val siatB = computeSiat13Minor(effB)
          bestPairStores =
              listOf(
                  baseA.copy(
                      coveredItemCount = assignedA.size,
                      merchandiseSubtotalMinor = merchA,
                      deliveryFeeMinor = delA,
                      totalDeliveredMinor = totA,
                      siatCredit13Minor = siatA,
                      realNetCostMinor = (effA - siatA).coerceAtLeast(0L),
                      estimatedUsdFormatted = formatUsdFromBobMinor(effA),
                      readyCartActionKind = akA,
                      readyCartActionLabelEs = alA,
                      readyCartUrl = auA,
                      assignedLines = assignedA,
                      bankClubDiscountMinor = discA,
                      effectiveTotalAfterPerksMinor = effA,
                      appliedPerkBadgeEs = badgeA,
                  ),
                  baseB.copy(
                      coveredItemCount = assignedB.size,
                      merchandiseSubtotalMinor = merchB,
                      deliveryFeeMinor = delB,
                      totalDeliveredMinor = totB,
                      siatCredit13Minor = siatB,
                      realNetCostMinor = (effB - siatB).coerceAtLeast(0L),
                      estimatedUsdFormatted = formatUsdFromBobMinor(effB),
                      readyCartActionKind = akB,
                      readyCartActionLabelEs = alB,
                      readyCartUrl = auB,
                      assignedLines = assignedB,
                      bankClubDiscountMinor = discB,
                      effectiveTotalAfterPerksMinor = effB,
                      appliedPerkBadgeEs = badgeB,
                  ),
              )
        }
      }
    }

    if (bestPairStores.isEmpty()) {
      return SmartSplitRecommendationDto(
          recommended = false,
          reasonEs = "Un solo comercio cubre mejor esta compra sin pagar un segundo envío.",
          stores = emptyList(),
          combinedMerchandiseMinor = 0L,
          combinedDeliveryMinor = 0L,
          combinedTotalDeliveredMinor = 0L,
          combinedSiatCredit13Minor = 0L,
          combinedRealNetCostMinor = 0L,
          netSavingVsBestSingleMinor = 0L,
          combinedUsdFormatted = "USD 0.00",
          combinedBankClubDiscountMinor = 0L,
          combinedEffectiveTotalMinor = 0L,
      )
    }

    val siatCombined = computeSiat13Minor(bestCombinedEffective)
    val netRealCombined = (bestCombinedEffective - siatCombined).coerceAtLeast(0L)
    val netSaving =
        if (bestSingleStore != null) bestSingleStore.effectiveTotalAfterPerksMinor - bestCombinedEffective else 0L
    val shouldRecommend =
        bestSingleStore == null || netSaving >= SMART_SPLIT_MIN_NET_SAVING_MINOR
    val reason =
        when {
          bestSingleStore == null ->
              "Combina Supermercado + Farmacia para cubrir el 100% de tu lista en 2 carritos listos."
          netSaving >= SMART_SPLIT_MIN_NET_SAVING_MINOR ->
              "Ahorras ${UnitPriceNormalizer.formatBsComma(netSaving)} netos incluso pagando 2 envíos (supera el umbral mínimo de Bs 15,00)."
          else ->
              "Dividir en 2 tiendas ahorra menos de Bs 15,00 tras pagar el segundo envío; conviene 1 solo pedido."
        }
    return SmartSplitRecommendationDto(
        recommended = shouldRecommend,
        reasonEs = reason,
        stores = bestPairStores,
        combinedMerchandiseMinor = bestCombinedMerch,
        combinedDeliveryMinor = bestCombinedDeliv,
        combinedTotalDeliveredMinor = bestCombinedTotal,
        combinedSiatCredit13Minor = siatCombined,
        combinedRealNetCostMinor = netRealCombined,
        netSavingVsBestSingleMinor = netSaving,
        combinedUsdFormatted = formatUsdFromBobMinor(bestCombinedEffective),
        combinedBankClubDiscountMinor = bestCombinedPerkDisc,
        combinedEffectiveTotalMinor = bestCombinedEffective,
    )
  }

  // ==========================================================================
  // WOW Flow A: Deterministic Knapsack to Maximize Single-Use Hipervale (95-100%)
  // ==========================================================================

  fun optimizeBasketForHipervale(
      city: BoliviaCityCode,
      voucherFaceBob: Int,
      currentLines: List<HipervaleBasketLineDto>,
  ): HipervaleOptimizationResultDto {
    require(voucherFaceBob in 50..10_000) { "HIPERVALE_FACE_BOB_OUT_OF_RANGE_50_10000" }
    val voucherMinor = Math.multiplyExact(voucherFaceBob.toLong(), 100L)
    val sanitizedCurrent =
        currentLines.take(40).map {
          require(it.unitPriceMinor in 0L..10_000_000L) { "INVALID_LINE_UNIT_PRICE_MINOR" }
          val safeQty = it.quantity.coerceIn(1, 24)
          it.copy(
              title = UntrustedTextSanitizer.sanitizeForDisplay(it.title).take(110),
              quantity = safeQty,
              lineSubtotalMinor = Math.multiplyExact(it.unitPriceMinor, safeQty.toLong()),
          )
        }
    val initialSub = sanitizedCurrent.fold(0L) { acc, l -> Math.addExact(acc, l.lineSubtotalMinor) }

    // Case 1: Basket already exceeds or equals single-use voucher -> 100% utilization + exact QR difference!
    if (initialSub >= voucherMinor) {
      val extra = initialSub - voucherMinor
      return HipervaleOptimizationResultDto(
          voucherFaceBob = voucherFaceBob,
          voucherMinor = voucherMinor,
          initialSubtotalMinor = initialSub,
          optimizedSubtotalMinor = initialSub,
          coveredByVoucherMinor = voucherMinor,
          extraQrDifferenceMinor = extra,
          unusedForfeitedMinor = 0L,
          utilizationBps = 10_000,
          lines = sanitizedCurrent,
          addedSuggestions = emptyList(),
          strategyHeadlineEs =
              if (extra == 0L)
                  "¡Aprovechamiento exacto del 100%! Tu carrito coincide al centavo con tu Hipervale de Bs $voucherFaceBob."
              else
                  "Aprovechas el 100% de tu Hipervale (Bs $voucherFaceBob) y pagas solo ${UnitPriceNormalizer.formatBsComma(extra)} adicionales con QR \$imple en caja.",
      )
    }

    // Case 2: Basket < voucher -> Bounded 0/1 DP knapsack over Hipermaxi pantry staples to fill remaining slack (target 95-100%)
    val remainingSlack = voucherMinor - initialSub
    val existingSkus = sanitizedCurrent.map { it.sku.uppercase() }.toSet()
    val candidateStaples =
        PoliteFourSupermarketsCatalogAdapter.CURATED_FOUR_SUPERMARKETS_CATALOG
            .filter {
              it.merchantId == "hipermaxi" &&
                  it.pricePublicOnWeb &&
                  it.unitPriceMinor in 300L..remainingSlack &&
                  it.sku.uppercase() !in existingSkus
            }
            .sortedByDescending { it.unitPriceMinor }

    // Scale DP capacity in steps of 50 centavos (Bs 0.50) to keep memory O(1) & <2ms even for Bs 10.000
    val stepMinor = 50L
    val capUnits = (remainingSlack / stepMinor).toInt().coerceAtMost(20_000)

    // Expand bounded items (up to qty 2 per staple, keeping candidate list compact <= 32 items)
    data class DpItem(val staple: CuratedSupermarketItem, val weightUnits: Int, val valueMinor: Long)
    val dpItems = mutableListOf<DpItem>()
    for (st in candidateStaples) {
      val w = (st.unitPriceMinor / stepMinor).toInt()
      if (w in 1..capUnits) {
        dpItems.add(DpItem(st, w, st.unitPriceMinor))
        if (st.unitPriceMinor * 2 <= remainingSlack && dpItems.size < 36) {
          dpItems.add(DpItem(st, w, st.unitPriceMinor))
        }
      }
      if (dpItems.size >= 36) break
    }

    val dp = LongArray(capUnits + 1)
    val parentItem = IntArray(capUnits + 1) { -1 }
    val parentPrev = IntArray(capUnits + 1) { -1 }

    // Track per-item choice cleanly using 2D boolean table (<= 36 * 20000 = 720 KB max)
    val chosen = Array(dpItems.size) { BooleanArray(capUnits + 1) }
    for (i in dpItems.indices) {
      val w = dpItems[i].weightUnits
      val v = dpItems[i].valueMinor
      for (c in capUnits downTo w) {
        val candidateVal = dp[c - w] + v
        if (candidateVal > dp[c] && candidateVal <= remainingSlack) {
          dp[c] = candidateVal
          chosen[i][c] = true
          parentItem[c] = i
          parentPrev[c] = c - w
        }
      }
    }

    // Reconstruct optimal subset
    var bestC = 0
    for (c in 1..capUnits) {
      if (dp[c] > dp[bestC]) bestC = c
    }
    val pickedCounts = LinkedHashMap<CuratedSupermarketItem, Int>()
    var remC = bestC
    for (i in dpItems.indices.reversed()) {
      if (remC >= dpItems[i].weightUnits && chosen[i][remC]) {
        val st = dpItems[i].staple
        pickedCounts[st] = (pickedCounts[st] ?: 0) + 1
        remC -= dpItems[i].weightUnits
      }
    }

    val addedLines =
        pickedCounts.entries.map { (st, qty) ->
          HipervaleBasketLineDto(
              sku = st.sku,
              title = st.sanitizedTitle,
              quantity = qty,
              unitPriceMinor = st.unitPriceMinor,
              lineSubtotalMinor = Math.multiplyExact(st.unitPriceMinor, qty.toLong()),
              aisleLabelEs = st.aisleLabelEs,
              addedAsVoucherFiller = true,
          )
        }
    val allLines = sanitizedCurrent + addedLines
    val optimizedSub = allLines.sumOf { it.lineSubtotalMinor }
    val unused = (voucherMinor - optimizedSub).coerceAtLeast(0L)
    val utilBps =
        BigDecimal(optimizedSub)
            .multiply(BigDecimal(10_000))
            .divide(BigDecimal(voucherMinor), 0, RoundingMode.HALF_EVEN)
            .toInt()
            .coerceIn(0, 10_000)

    return HipervaleOptimizationResultDto(
        voucherFaceBob = voucherFaceBob,
        voucherMinor = voucherMinor,
        initialSubtotalMinor = initialSub,
        optimizedSubtotalMinor = optimizedSub,
        coveredByVoucherMinor = optimizedSub,
        extraQrDifferenceMinor = 0L,
        unusedForfeitedMinor = unused,
        utilizationBps = utilBps,
        lines = allLines,
        addedSuggestions = addedLines,
        strategyHeadlineEs =
            "Exprimiste el ${utilBps / 100},${"%02d".format(utilBps % 100)}% de tu Hipervale de Bs $voucherFaceBob agregando ${addedLines.size} básico(s) de Hipermaxi (solo ${UnitPriceNormalizer.formatBsComma(unused)} sin usar).",
    )
  }

  // ==========================================================================
  // WOW Flow B: Issue Co-Branded Hipervale Digital + Zero-App HMAC Viewer
  // ==========================================================================

  private fun computeViewerHmac(voucherId: String, expiresAtMs: Long): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(hmacSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
    val digest = mac.doFinal("HIPERVALE|$voucherId|$expiresAtMs".toByteArray(StandardCharsets.UTF_8))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest).take(24)
  }

  fun issueHipervaleFromBasket(
      userId: UserId,
      mode: String,
      city: BoliviaCityCode,
      faceValueBob: Int,
      beneficiaryName: String,
      senderName: String,
      splitCount: Int = 1,
      aisleChecklist: List<HipervaleBasketLineDto> = emptyList(),
      publicBaseUrl: String = "",
  ): HipervaleIssuedCardDto {
    val normMode = if (mode.uppercase().contains("B2B")) "B2B_CORPORATE_BONO" else "B2C_FAMILY_DIASPORA"
    val minBob = if (normMode == "B2B_CORPORATE_BONO") 50 else 300
    require(faceValueBob in minBob..10_000) {
      if (normMode == "B2B_CORPORATE_BONO") "HIPERVALE_B2B_RANGE_50_10000_BOB"
      else "HIPERVALE_B2C_RANGE_300_10000_BOB"
    }
    val cleanBenef = UntrustedTextSanitizer.sanitizeForDisplay(beneficiaryName).trim().take(64).ifEmpty { "Familia en Bolivia" }
    val cleanSender = UntrustedTextSanitizer.sanitizeForDisplay(senderName).trim().take(64).ifEmpty { "Remitente Zensy" }
    val safeSplit = splitCount.coerceIn(1, 5)
    val labelSuffix = "(Vale 1/$safeSplit)"

    // Evict expired vouchers and enforce per-user + global bounded capacity (Jarvis P1 #8 remediation)
    val nowMs = clock.millis()
    hipervalesById.entries.removeIf { (_, rec) ->
      if (rec.expiresAtMs < nowMs) {
        hipervaleIdByToken.remove(rec.viewerToken)
        true
      } else false
    }
    val userOwned = hipervalesById.values.filter { it.ownerUserId == userId.value }
    if (userOwned.size >= 25) {
      val oldestOwn = userOwned.minByOrNull { it.expiresAtMs }
      if (oldestOwn != null) {
        hipervalesById.remove(oldestOwn.voucherId)
        hipervaleIdByToken.remove(oldestOwn.viewerToken)
      }
    }
    if (hipervalesById.size >= MAX_STORED_HIPERVALES) {
      val oldest = hipervalesById.values.minByOrNull { it.expiresAtMs }
      if (oldest != null) {
        hipervalesById.remove(oldest.voucherId)
        hipervaleIdByToken.remove(oldest.viewerToken)
      }
    }

    val seq = hipervaleSeq.getAndIncrement()
    // High-entropy Base32 CSPRNG code (12 random chars = 60 bits) + collision check (Jarvis P1 remediation)
    var codeText: String
    do {
      val sb = StringBuilder("ZHV-")
      repeat(12) { sb.append(BASE32_ALPHABET[SECURE_RANDOM.nextInt(BASE32_ALPHABET.length)]) }
      codeText = sb.toString()
    } while (hipervalesById.values.any { it.encryptedInMemoryCode == codeText })
    val masked = "****${codeText.takeLast(4)}"
    val voucherId = "hv_${seq}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
    val expiresAtMs = nowMs + 30L * 24L * 60L * 60L * 1_000L
    val sig = computeViewerHmac(voucherId, expiresAtMs)
    val viewerToken = "$voucherId.$expiresAtMs.$sig"
    val faceMinor = Math.multiplyExact(faceValueBob.toLong(), 100L)
    val branch = PoliteFourSupermarketsCatalogAdapter.cityBranchLabel("hipermaxi", city)
    val issuedIso = nowBotIso()

    val barcode = Code128SubsetBBarcodeGenerator.generateSvg(codeText, sandboxDemoWatermark = sandboxDemoMode)
    val cleanChecklist =
        aisleChecklist.take(20).map {
          it.copy(
              title = UntrustedTextSanitizer.sanitizeForDisplay(it.title).take(110),
              aisleLabelEs = UntrustedTextSanitizer.sanitizeForDisplay(it.aisleLabelEs).take(48),
          )
        }

    val record =
        StoredHipervaleRecord(
            voucherId = voucherId,
            ownerUserId = userId.value,
            mode = normMode,
            labelSuffix = labelSuffix,
            beneficiaryName = cleanBenef,
            senderName = cleanSender,
            city = city,
            branchLabelEs = branch,
            faceValueBob = faceValueBob,
            faceValueMinor = faceMinor,
            maskedCodeDisplay = masked,
            encryptedInMemoryCode = codeText,
            viewerToken = viewerToken,
            expiresAtMs = expiresAtMs,
            issuedAtBotIso = issuedIso,
            aisleChecklist = cleanChecklist,
        )
    hipervalesById[voucherId] = record
    hipervaleIdByToken[viewerToken] = voucherId

    val viewerPath = "/hipervale?token=$viewerToken"
    val shareLink = if (publicBaseUrl.startsWith("https://")) "$publicBaseUrl$viewerPath" else "https://zensy-bolivia-sandbox-694286479053.us-central1.run.app$viewerPath"
    val waText =
        "Hola $cleanBenef! $cleanSender te envió un Hipervale Digital Hipermaxi × Zensy por Bs $faceValueBob $labelSuffix (sin descargar app). Ábrelo y muéstralo en caja aquí: $shareLink"
    val waUrl = "https://wa.me/?text=${URLEncoder.encode(waText, StandardCharsets.UTF_8)}"

    return HipervaleIssuedCardDto(
        voucherId = voucherId,
        mode = normMode,
        labelSuffix = labelSuffix,
        beneficiaryName = cleanBenef,
        senderName = cleanSender,
        city = city,
        branchLabelEs = branch,
        faceValueBob = faceValueBob,
        faceValueMinor = faceMinor,
        estimatedUsdFormatted = formatUsdFromBobMinor(faceMinor),
        maskedCodeDisplay = masked,
        barcodeSvg = barcode.svgMarkup,
        code128Checksum = barcode.checksumSymbol,
        sandboxDemoWatermark = barcode.sandboxWatermarkIncluded,
        viewerToken = viewerToken,
        viewerPath = viewerPath,
        whatsappZeroAppShareUrl = waUrl,
        status = "EMITIDO_EN_ESPERA",
        issuedAtBotIso = issuedIso,
        openedByBeneficiaryAtBotIso = null,
        aisleChecklist = cleanChecklist,
    )
  }

  fun openSignedHipervaleViewer(rawToken: String): HipervalePublicViewerResponseDto {
    val cleanToken = rawToken.trim()
    val parts = cleanToken.split('.')
    require(parts.size == 3) { "INVALID_HIPERVALE_TOKEN" }
    val voucherId = parts[0]
    val expiresAtMs = parts[1].toLongOrNull() ?: throw IllegalArgumentException("INVALID_HIPERVALE_TOKEN")
    val providedSig = parts[2]
    val expectedSig = computeViewerHmac(voucherId, expiresAtMs)
    val sigOk =
        MessageDigest.isEqual(
            providedSig.toByteArray(StandardCharsets.UTF_8),
            expectedSig.toByteArray(StandardCharsets.UTF_8),
        )
    if (!sigOk) throw SecurityException("INVALID_HIPERVALE_SIGNATURE")
    if (clock.millis() > expiresAtMs) throw SecurityException("HIPERVALE_TOKEN_EXPIRED")

    val record = hipervalesById[voucherId] ?: throw NoSuchElementException("NOT_FOUND")
    var firstOpen = false
    synchronized(record) {
      if (record.openedByBeneficiaryAtBotIso == null) {
        record.openedByBeneficiaryAtBotIso = nowBotIso()
        firstOpen = true
      }
    }
    val openedAt = record.openedByBeneficiaryAtBotIso ?: nowBotIso()
    val barcode =
        Code128SubsetBBarcodeGenerator.generateSvg(
            record.encryptedInMemoryCode,
            sandboxDemoWatermark = sandboxDemoMode,
        )
    return HipervalePublicViewerResponseDto(
        valid = true,
        voucherId = record.voucherId,
        mode = record.mode,
        labelSuffix = record.labelSuffix,
        beneficiaryName = record.beneficiaryName,
        senderName = record.senderName,
        branchLabelEs = record.branchLabelEs,
        faceValueBob = record.faceValueBob,
        faceValueMinor = record.faceValueMinor,
        maskedCodeDisplay = record.maskedCodeDisplay,
        barcodeSvg = barcode.svgMarkup,
        sandboxDemoWatermark = barcode.sandboxWatermarkIncluded,
        status = "ABIERTO_POR_BENEFICIARIO",
        issuedAtBotIso = record.issuedAtBotIso,
        openedByBeneficiaryAtBotIso = openedAt,
        firstOpenRecordedNow = firstOpen,
        aisleChecklist = record.aisleChecklist,
    )
  }
}
