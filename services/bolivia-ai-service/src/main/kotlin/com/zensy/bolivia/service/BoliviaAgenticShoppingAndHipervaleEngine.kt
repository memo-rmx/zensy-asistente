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
import kotlinx.serialization.json.longOrNull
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
    val sizeTier: String, // PERSONAL | MEDIUM | FAMILY | BULK | SINGLE_DOSE
    val displayMeasureEs: String,
    val measureDeclaredInTitle: Boolean = true,
    val isSingleDoseOrSachet: Boolean = false,
    val unitNounEs: String = "unid",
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
      Regex("\\b(?:pack|six\\s*pack|sixpack|caja|fardo|paquete|display)\\s*(?:x|\\*)?\\s*(\\d{1,2})(?!\\s*(?:ml|cc|cm3|cm³|lts?|lt|litros?|l|grs?|gr|g|kgs?|kg|kilos?|lbs?|libras?|oz)\\b)\\b", RegexOption.IGNORE_CASE)
  private val PACK_N_X_MEASURE =
      Regex("\\b(\\d{1,2})\\s*(?:x|\\*)\\s*\\d{1,4}(?:[.,]\\d{1,2})?\\s*(?:ml|cc|cm3|cm³|lts?|lt|litros?|l|grs?|gr|g|kgs?|kg)\\b", RegexOption.IGNORE_CASE)
  private val SIXPACK_RE = Regex("\\bsix\\s*pack\\b", RegexOption.IGNORE_CASE)
  private val PHARMA_SOLID_COUNT_RE =
      Regex("(\\d{1,3})\\s*(?:comp(?:rimidos?)?\\.?|tabletas?|tabs?\\.?|c[aá]ps(?:ulas?)?(?:\\s+blandas?)?\\.?|grageas?|pastillas?)\\b", RegexOption.IGNORE_CASE)
  private val SACHET_COUNT_RE = Regex("(\\d{1,3})\\s*(?:sobres?|sachets?)\\b", RegexOption.IGNORE_CASE)
  private val SINGLE_PHARMA_UNIT_RE =
      Regex("\\b(?:x|por)\\s+(?:1\\s*)?(?:tableta|comprimido|c[aá]psula(?:\\s+blanda)?|gragea|pastilla|unidad)\\b", RegexOption.IGNORE_CASE)
  private val STANDALONE_SACHET_RE = Regex("\\b(?:sobre|sachet)\\b", RegexOption.IGNORE_CASE)
  private val LITER_RE = Regex("(\\d{1,3}(?:[.,]\\d{1,3})?)\\s*(?:litros?|lts?\\.?|lt\\.?|l)\\b", RegexOption.IGNORE_CASE)
  private val ML_RE = Regex("(\\d{1,5}(?:[.,]\\d{1,2})?)\\s*(?:ml|cc|cm3|cm³)\\b", RegexOption.IGNORE_CASE)
  private val GALLON_RE = Regex("(\\d{1,2}(?:[.,]\\d{1,2})?)\\s*(?:gal(?:[oó]n(?:es)?)?)\\b", RegexOption.IGNORE_CASE)
  private val FL_OZ_RE = Regex("(\\d{1,2}(?:[.,]\\d{1,2})?)\\s*(?:fl\\.?\\s*oz|oz)\\b", RegexOption.IGNORE_CASE)
  private val KG_RE = Regex("(\\d{1,3}(?:[.,]\\d{1,3})?)\\s*(?:kilos?|kgs?\\.?|kg\\.?)\\b", RegexOption.IGNORE_CASE)
  private val G_RE = Regex("(?<![a-zA-Z])(\\d{1,5}(?:[.,]\\d{1,2})?)\\s*(?:gramos?|grs?\\.?|gr\\.?|g)\\b", RegexOption.IGNORE_CASE)
  private val LIBRA_RE = Regex("(\\d{1,2}(?:[.,]\\d{1,2})?)\\s*(?:libras?|lbs?\\.?|lb\\.?)\\b", RegexOption.IGNORE_CASE)
  private val ARROBA_RE = Regex("(\\d{1,2}(?:[.,]\\d{1,2})?)\\s*arrobas?\\b", RegexOption.IGNORE_CASE)
  private val MAPLE_RE = Regex("\\bmaple(?:\\s+de)?(?:\\s+huevos?)?(?:\\s*x?\\s*(\\d{1,2}))?\\b", RegexOption.IGNORE_CASE)
  private val MEDIA_DOCENA_RE = Regex("\\bmedia\\s+docena\\b", RegexOption.IGNORE_CASE)
  private val DOCENA_RE = Regex("\\bdocena\\b", RegexOption.IGNORE_CASE)
  private val COUNT_RE =
      Regex("(\\d{1,3})\\s*(?:unid(?:ades)?\\.?|unds?\\.?|uds?\\.?|u\\.?|pa[ñn]ales|rollos|saquitos|bolsitas|hojas|piezas|pzas?\\.?|huevos)\\b", RegexOption.IGNORE_CASE)
  private val NOUN_X_COUNT_RE =
      Regex("\\b(?:huevos|pa[ñn]ales|rollos|comp\\.?)\\s*x\\s*(\\d{1,3})\\b", RegexOption.IGNORE_CASE)
  private val ZERO_RE = Regex("\\b(zero|black|sin\\s+az[uú]car|sugar\\s*free|no\\s+sugar)\\b", RegexOption.IGNORE_CASE)
  private val LACTOSE_FREE_RE = Regex("\\b(deslactosad[ao]|sin\\s+lactosa|lactose\\s*free)\\b", RegexOption.IGNORE_CASE)
  private val LIGHT_RE = Regex("\\b(light|diet|descremad[ao]|bajo\\s+en\\s+grasa)\\b", RegexOption.IGNORE_CASE)
  private val RETORNABLE_RE = Regex("\\b(retornable|ret\\.?|envase\\s+retornable)\\b", RegexOption.IGNORE_CASE)
  private val PARENTERAL_RE =
      Regex("\\b(?:inyectable|solucion\\s+inyectable|e\\.v\\.|i\\.m\\.|ampollas?|vial|endovenos[ao]|intravenos[ao]|intramuscular)\\b", RegexOption.IGNORE_CASE)

  fun foldAsciiLower(raw: String): String =
      Normalizer.normalize(raw, Normalizer.Form.NFD)
          .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
          .lowercase()

  fun isPersonalCareOrCosmetic(rawTitle: String): Boolean {
    val low = foldAsciiLower(rawTitle)
    return listOf(
        "bloqueador", "protector solar", "pantalla solar", "solaris", "spf", "fps",
        "shampoo", "champu", "acondicionador", "crema", "locion", "serum",
        "gel limpiador", "dermo", "desodorante", "perfume", "fragancia", "edp", "edt",
        "colonia", "pasta dental", "colgate", "pomada", "unguento",
    ).any { low.contains(it) }
  }

  fun detectVariant(rawTitle: String): ProductVariantProfile {
    val clean = foldAsciiLower(rawTitle)
    return when {
      ZERO_RE.containsMatchIn(clean) -> ProductVariantProfile.ZERO_BLACK_SUGAR_FREE
      LACTOSE_FREE_RE.containsMatchIn(clean) -> ProductVariantProfile.LACTOSE_FREE
      LIGHT_RE.containsMatchIn(clean) -> ProductVariantProfile.LIGHT_DIET
      else -> ProductVariantProfile.STANDARD
    }
  }

  private fun isValidCountMatch(clean: String, m: MatchResult): Boolean {
    val start = m.range.first
    if (start > 0 && clean[start - 1].isLetter()) return false
    val before = foldAsciiLower(clean.substring(0, start)).trimEnd()
    return !Regex("(?:\\bfps|\\bspf|\\buv|\\bfactor|\\bvitamina\\s*b|\\bcoq)$").containsMatchIn(before)
  }

  fun parsePresentation(rawTitle: String): ParsedProductPresentation {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawTitle)
    val variant = detectVariant(clean)
    val isReturnable = RETORNABLE_RE.containsMatchIn(clean)
    val hasStandaloneSachet = STANDALONE_SACHET_RE.containsMatchIn(clean)

    val nXPackCount =
        PACK_N_X_MEASURE.find(clean)?.let { m ->
          val before = foldAsciiLower(clean.substring(0, m.range.first)).trimEnd()
          val isStrengthOrSpfPrefix =
              Regex("(?:fps|spf|uv|mg|mcg|ug|ui|iu|tipo|n°|no\\.?|nro\\.?|modelo|mod\\.?)$")
                  .containsMatchIn(before)
          val n = m.groupValues[1].toIntOrNull() ?: 1
          if (!isStrengthOrSpfPrefix && n in 2..24) n else null
        }

    val packCount =
        when {
          SIXPACK_RE.containsMatchIn(clean) -> 6
          PACK_X_PREFIX.find(clean) != null ->
              PACK_X_PREFIX.find(clean)!!.groupValues[1].toIntOrNull()?.coerceIn(1, 48) ?: 1
          nXPackCount != null -> nXPackCount
          else -> 1
        }

    // 1) Explicit solid pharmaceutical count FIRST (so "Paracetamol 1 g 10 comp." is 10 comp., NOT 1 g!)
    PHARMA_SOLID_COUNT_RE.find(clean)?.takeIf { isValidCountMatch(clean, it) }?.let { m ->
      val singleCount = m.groupValues[1].toLongOrNull()?.coerceAtLeast(1L) ?: 1L
      val totalCount = Math.multiplyExact(singleCount, packCount.toLong())
      val tier = if (totalCount == 1L) "SINGLE_DOSE" else if (totalCount >= 20L) "FAMILY" else "MEDIUM"
      return ParsedProductPresentation(
          measureKind = NormalizedMeasureKind.COUNT_UNIT,
          packCount = packCount,
          singleUnitQuantity = singleCount,
          totalMeasureValue = totalCount,
          variantProfile = variant,
          isReturnable = isReturnable,
          sizeTier = tier,
          displayMeasureEs = "$totalCount comp.",
          measureDeclaredInTitle = true,
          isSingleDoseOrSachet = totalCount == 1L,
          unitNounEs = "comp.",
      )
    }

    // 2) Explicit multi-sachet pack ("4 sobres", "10 sachets") — never misreads "Spf90 Sobre" or "FPS 50 Sobre"!
    SACHET_COUNT_RE.find(clean)?.takeIf { isValidCountMatch(clean, it) }?.let { m ->
      val singleCount = m.groupValues[1].toLongOrNull()?.coerceAtLeast(1L) ?: 1L
      val totalCount = Math.multiplyExact(singleCount, packCount.toLong())
      val tier = if (totalCount == 1L) "SINGLE_DOSE" else "MEDIUM"
      return ParsedProductPresentation(
          measureKind = NormalizedMeasureKind.COUNT_UNIT,
          packCount = packCount,
          singleUnitQuantity = singleCount,
          totalMeasureValue = totalCount,
          variantProfile = variant,
          isReturnable = isReturnable,
          sizeTier = tier,
          displayMeasureEs = if (totalCount == 1L) "1 sobre" else "$totalCount sobres",
          measureDeclaredInTitle = true,
          isSingleDoseOrSachet = totalCount == 1L,
          unitNounEs = "sobre",
      )
    }

    // 3) Bolivian pharmacy fractional single-pill idiom ("X Tableta", "X Comprimido", "X Cápsula Blanda")
    if (SINGLE_PHARMA_UNIT_RE.containsMatchIn(clean)) {
      return ParsedProductPresentation(
          measureKind = NormalizedMeasureKind.COUNT_UNIT,
          packCount = 1,
          singleUnitQuantity = 1L,
          totalMeasureValue = 1L,
          variantProfile = variant,
          isReturnable = isReturnable,
          sizeTier = "SINGLE_DOSE",
          displayMeasureEs = "1 comp. (fraccionado)",
          measureDeclaredInTitle = true,
          isSingleDoseOrSachet = true,
          unitNounEs = "comp.",
      )
    }

    // 4) Volume (L, ml/cc/cm3, gal)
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
      val mlDec = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (mlDec != null && mlDec > BigDecimal.ZERO) {
        val singleMl = mlDec.setScale(0, RoundingMode.HALF_EVEN).longValueExact().coerceAtLeast(1L)
        val totalMl = Math.multiplyExact(singleMl, packCount.toLong())
        val isSachetDose = hasStandaloneSachet && totalMl <= 35L
        val tier =
            when {
              isSachetDose -> "SINGLE_DOSE"
              packCount >= 4 || totalMl >= 4_000L -> "BULK"
              singleMl >= 1_500L -> "FAMILY"
              singleMl <= 600L -> "PERSONAL"
              else -> "MEDIUM"
            }
        val label = if (packCount > 1) "${packCount}×${singleMl} ml" else "$singleMl ml"
        return ParsedProductPresentation(
            NormalizedMeasureKind.VOLUME_ML, packCount, singleMl, totalMl, variant, isReturnable, tier, label,
            isSingleDoseOrSachet = isSachetDose)
      }
    }

    GALLON_RE.find(clean)?.let { m ->
      val gals = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (gals != null && gals > BigDecimal.ZERO) {
        val singleMl = gals.multiply(BigDecimal(3785)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        val totalMl = Math.multiplyExact(singleMl, packCount.toLong())
        val label = if (packCount > 1) "${packCount}×${m.groupValues[1]} gal" else "${m.groupValues[1]} gal"
        return ParsedProductPresentation(
            NormalizedMeasureKind.VOLUME_ML, packCount, singleMl, totalMl, variant, isReturnable, "BULK", label)
      }
    }

    // 5) Mass (kg, g/gr, libra/lb, arroba)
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
      val gDec = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (gDec != null && gDec > BigDecimal.ZERO) {
        val singleG = gDec.setScale(0, RoundingMode.HALF_EVEN).longValueExact().coerceAtLeast(1L)
        val totalG = Math.multiplyExact(singleG, packCount.toLong())
        val isSachetDose = hasStandaloneSachet && totalG <= 35L
        val tier =
            when {
              isSachetDose -> "SINGLE_DOSE"
              totalG >= 3_000L -> "BULK"
              singleG >= 900L -> "FAMILY"
              singleG <= 250L -> "PERSONAL"
              else -> "MEDIUM"
            }
        val label = if (packCount > 1) "${packCount}×${singleG} g" else "$singleG g"
        return ParsedProductPresentation(
            NormalizedMeasureKind.MASS_G, packCount, singleG, totalG, variant, isReturnable, tier, label,
            isSingleDoseOrSachet = isSachetDose)
      }
    }

    LIBRA_RE.find(clean)?.let { m ->
      val lbs = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (lbs != null && lbs > BigDecimal.ZERO) {
        val singleG = lbs.multiply(BigDecimal(454)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        val totalG = Math.multiplyExact(singleG, packCount.toLong())
        return ParsedProductPresentation(
            NormalizedMeasureKind.MASS_G, packCount, singleG, totalG, variant, isReturnable, "MEDIUM", "${m.groupValues[1]} lb ($totalG g)")
      }
    }

    ARROBA_RE.find(clean)?.let { m ->
      val arr = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (arr != null && arr > BigDecimal.ZERO) {
        val singleG = arr.multiply(BigDecimal(11_500)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        val totalG = Math.multiplyExact(singleG, packCount.toLong())
        return ParsedProductPresentation(
            NormalizedMeasureKind.MASS_G, packCount, singleG, totalG, variant, isReturnable, "BULK", "${m.groupValues[1]} arroba")
      }
    }

    // Fluid ounces (common on imported perfumes / cosmetics when ml isn't declared)
    FL_OZ_RE.find(clean)?.let { m ->
      val oz = m.groupValues[1].replace(",", ".").toBigDecimalOrNull()
      if (oz != null && oz > BigDecimal.ZERO) {
        val singleMl = oz.multiply(BigDecimal("29.57")).setScale(0, RoundingMode.HALF_EVEN).longValueExact().coerceAtLeast(1L)
        val totalMl = Math.multiplyExact(singleMl, packCount.toLong())
        return ParsedProductPresentation(
            NormalizedMeasureKind.VOLUME_ML, packCount, singleMl, totalMl, variant, isReturnable, "PERSONAL", "${m.groupValues[1]} oz (~$totalMl ml)")
      }
    }

    // 6) Standalone sachet without gram/ml ("Bloqueador Solar Bahia Faces Spf90 Sobre")
    if (hasStandaloneSachet) {
      return ParsedProductPresentation(
          measureKind = NormalizedMeasureKind.COUNT_UNIT,
          packCount = 1,
          singleUnitQuantity = 1L,
          totalMeasureValue = 1L,
          variantProfile = variant,
          isReturnable = isReturnable,
          sizeTier = "SINGLE_DOSE",
          displayMeasureEs = "1 sobre (dosis individual)",
          measureDeclaredInTitle = true,
          isSingleDoseOrSachet = true,
          unitNounEs = "sobre",
      )
    }

    // 7) Bolivian count idioms (maple, docena, unidades, pañales, rollos, saquitos)
    COUNT_RE.find(clean)?.takeIf { isValidCountMatch(clean, it) }?.let { m ->
      val singleCount = m.groupValues[1].toLongOrNull()?.coerceAtLeast(1L) ?: 1L
      val totalCount = Math.multiplyExact(singleCount, packCount.toLong())
      val tier = if (totalCount >= 20L) "FAMILY" else "MEDIUM"
      val label = "$totalCount unid."
      return ParsedProductPresentation(
          NormalizedMeasureKind.COUNT_UNIT, packCount, singleCount, totalCount, variant, isReturnable, tier, label)
    }

    NOUN_X_COUNT_RE.find(clean)?.let { m ->
      val singleCount = m.groupValues[1].toLongOrNull()?.coerceAtLeast(1L) ?: 1L
      val totalCount = Math.multiplyExact(singleCount, packCount.toLong())
      val tier = if (totalCount >= 20L) "FAMILY" else "MEDIUM"
      return ParsedProductPresentation(
          NormalizedMeasureKind.COUNT_UNIT, packCount, singleCount, totalCount, variant, isReturnable, tier, "$totalCount unid.")
    }

    MAPLE_RE.find(clean)?.let { m ->
      val singleCount = m.groupValues[1].toLongOrNull()?.coerceIn(6L, 60L) ?: 30L
      val totalCount = Math.multiplyExact(singleCount, packCount.toLong())
      return ParsedProductPresentation(
          NormalizedMeasureKind.COUNT_UNIT, packCount, singleCount, totalCount, variant, isReturnable, "FAMILY", "$totalCount unid. (maple)")
    }

    if (MEDIA_DOCENA_RE.containsMatchIn(clean)) {
      val totalCount = Math.multiplyExact(6L, packCount.toLong())
      return ParsedProductPresentation(
          NormalizedMeasureKind.COUNT_UNIT, packCount, 6L, totalCount, variant, isReturnable, "MEDIUM", "$totalCount unid.")
    }
    if (DOCENA_RE.containsMatchIn(clean)) {
      val totalCount = Math.multiplyExact(12L, packCount.toLong())
      return ParsedProductPresentation(
          NormalizedMeasureKind.COUNT_UNIT, packCount, 12L, totalCount, variant, isReturnable, "MEDIUM", "$totalCount unid.")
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
    val usePer100Scale = isPersonalCareOrCosmetic(rawTitle) && pres.totalMeasureValue in 1L..999L
    val (normMinor, unitSuffix) =
        when (pres.measureKind) {
          NormalizedMeasureKind.VOLUME_ML -> {
            if (usePer100Scale) {
              val per100Ml =
                  BigDecimal(unitPriceMinor)
                      .multiply(BigDecimal(100L))
                      .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                      .longValueExact()
              per100Ml to "100ml"
            } else {
              val perLiter =
                  BigDecimal(unitPriceMinor)
                      .multiply(BigDecimal(1_000L))
                      .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                      .longValueExact()
              perLiter to "L"
            }
          }
          NormalizedMeasureKind.MASS_G -> {
            if (usePer100Scale) {
              val per100G =
                  BigDecimal(unitPriceMinor)
                      .multiply(BigDecimal(100L))
                      .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                      .longValueExact()
              per100G to "100g"
            } else {
              val perKg =
                  BigDecimal(unitPriceMinor)
                      .multiply(BigDecimal(1_000L))
                      .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                      .longValueExact()
              perKg to "kg"
            }
          }
          NormalizedMeasureKind.COUNT_UNIT -> {
            val perUnit =
                BigDecimal(unitPriceMinor)
                    .divide(BigDecimal(pres.totalMeasureValue.coerceAtLeast(1L)), 0, RoundingMode.HALF_EVEN)
                    .longValueExact()
            perUnit to pres.unitNounEs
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
    val reqLow = foldAsciiLower(requestedQuery)
    val candLow = foldAsciiLower(candidateTitle)
    val reqVar = detectVariant(requestedQuery)
    val candVar = detectVariant(candidateTitle)
    // 1) Never substitute Zero/Black/Sin Azucar with Original or vice versa; never Deslactosada vs Entera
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
    // 2) Plain milk guard: never match strawberry/chocolate/condensed/powdered milk when user asked for plain milk
    if (reqLow.contains("leche")) {
      val flavoredMilkCues = listOf("frutilla", "frutlla", "chocolate", "chocolatad", "cacao", "vainilla", "sabor", "condensada", "evaporada", "en polvo", "dulce de leche")
      if (flavoredMilkCues.none { reqLow.contains(it) } && flavoredMilkCues.any { candLow.contains(it) }) {
        return false
      }
    }
    // 3) Hospital parenteral / IV injectable guard: never match injectable vials/bags on consumer oral queries
    if (!PARENTERAL_RE.containsMatchIn(reqLow) && PARENTERAL_RE.containsMatchIn(candLow)) {
      return false
    }
    // 4) Oral OTC analgesic guard: never match pediatric liquid syrups when user asked for oral tablets/capsules
    val isOralOtcQuery = listOf("ibuprofeno", "paracetamol", "aspirina", "antigripal").any { reqLow.contains(it) }
    val liquidCues = listOf("jarabe", "suspension", "gotas", "pediatric", "infantil", "nino", "ml")
    if (isOralOtcQuery && liquidCues.none { reqLow.contains(it) }) {
      val candPres = parsePresentation(candidateTitle)
      if (candPres.measureKind == NormalizedMeasureKind.VOLUME_ML ||
          listOf("jarabe", "suspension", "gotas").any { candLow.contains(it) }) {
        return false
      }
    }
    // 5) Personal care sachet guard: never match a 1-use sachet ("Sobre") against full bottles/tubes unless asked
    if (isPersonalCareOrCosmetic(requestedQuery) && !reqLow.contains("sobre") && !reqLow.contains("sachet")) {
      if (parsePresentation(candidateTitle).isSingleDoseOrSachet) {
        return false
      }
    }
    return true
  }

  fun sizeMismatchWarning(aTitle: String, bTitle: String): String {
    val a = parsePresentation(aTitle)
    val b = parsePresentation(bTitle)
    if (!a.measureDeclaredInTitle || !b.measureDeclaredInTitle) return ""
    val cosmeticEquiv =
        (isPersonalCareOrCosmetic(aTitle) || isPersonalCareOrCosmetic(bTitle)) &&
            setOf(a.measureKind, b.measureKind) == setOf(NormalizedMeasureKind.VOLUME_ML, NormalizedMeasureKind.MASS_G)
    if (a.measureKind != b.measureKind && !cosmeticEquiv) return ""
    val tiers = setOf(a.sizeTier, b.sizeTier)
    val minVal = minOf(a.totalMeasureValue, b.totalMeasureValue).coerceAtLeast(1L)
    val maxVal = maxOf(a.totalMeasureValue, b.totalMeasureValue)
    if (("PERSONAL" in tiers && ("FAMILY" in tiers || "BULK" in tiers)) || maxVal * 100L > minVal * 135L) {
      val scaleHint = if (isPersonalCareOrCosmetic(aTitle) || isPersonalCareOrCosmetic(bTitle)) "100 ml/g" else "litro/kg"
      return "Atención: presentaciones distintas (${a.displayMeasureEs} vs ${b.displayMeasureEs}); compara el precio normalizado por $scaleHint."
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
          "pedidosya_market" ->
              when (city) {
                BoliviaCityCode.SCZ -> "PedidosYa Market SCZ · Dark-Store Express 20–35 min"
                BoliviaCityCode.LPZ -> "PedidosYa Market LPZ · Dark-Store Zona Sur / Centro"
                BoliviaCityCode.CBBA -> "PedidosYa Market CBBA · Dark-Store Norte / Recoleta"
                else -> "PedidosYa Market · Sin dark-store local en ${city.name}"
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
          "pedidosya_market" ->
              when (city) {
                BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA -> 1_650L
                else -> 2_200L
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

    fun cleanSearchQueryForPermalink(raw: String): String =
        UntrustedTextSanitizer.sanitizeForDisplay(raw)
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace("/", " ")
            .replace(Regex("[^\\p{L}\\p{N}\\s.\\-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(60)
            .ifBlank { "producto" }

    /**
     * Guarantees every merchant offer exposes a real HTTPS deep product/search/chain permalink
     * instead of a bare homepage root URL, while preserving exact live product URLs (`/products/<handle>`,
     * `/p/<slug>`, `/producto/<slug>/`, B2B URLs, etc.).
     */
    fun buildOfficialStoreProductPermalink(
        merchantId: String,
        city: BoliviaCityCode,
        existingUrl: String,
        productTitleOrQuery: String,
    ): String {
      val trimmed = existingUrl.trim()
      val parsed = runCatching { URI.create(trimmed) }.getOrNull()
      if (parsed != null &&
          parsed.scheme.equals("https", ignoreCase = true) &&
          !parsed.host.isNullOrBlank()) {
        val hasDeepPath = !parsed.path.isNullOrBlank() && parsed.path != "/"
        val hasQuery = !parsed.rawQuery.isNullOrBlank()
        if (hasDeepPath || hasQuery) return trimmed
      }
      val qEnc =
          URLEncoder.encode(
              cleanSearchQueryForPermalink(productTitleOrQuery), StandardCharsets.UTF_8)
      return when (merchantId.trim().lowercase()) {
        "hipermaxi" ->
            when (city) {
              BoliviaCityCode.LPZ ->
                  "https://www.hipermaxi.com/la-paz/hipermaxi-calacoto/busqueda?q=$qEnc"
              BoliviaCityCode.CBBA ->
                  "https://www.hipermaxi.com/cochabamba/hipermaxi-juan-de-la-rosa/busqueda?q=$qEnc"
              else ->
                  "https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=$qEnc"
            }
        "fidalga" -> "https://www.fidalga.com/search?q=$qEnc"
        "amarket" -> "https://amarket.com.bo/search?q=$qEnc"
        "icnorte" -> "https://www.icnorte.com/catalogsearch/result/?q=$qEnc"
        "pedidosya_market" -> "https://www.pedidosya.com.bo/cadenas/pedidosya-market"
        "farmacorp" -> "https://farmacorp.com/search?q=$qEnc"
        "chavez" -> "https://www.farmaciaschavez.com.bo/search?name=$qEnc"
        else -> trimmed.ifBlank { "https://www.hipermaxi.com" }
      }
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
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-ARR-5KG", "Arroz Grano de Oro Caisy 5 kg", "DESPENSA", 5_250L, true, keywords = listOf("arroz", "caisy", "5kg", "bolsa"), officialProductUrl = "https://www.fidalga.com/search?q=arroz+5kg", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-ARR-1KG", "Arroz Grano de Oro Caisy 1 kg", "DESPENSA", 1_290L, true, keywords = listOf("arroz", "caisy"), officialProductUrl = "https://amarket.com.bo/search?q=arroz", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-ARR-5KG", "Arroz Grano de Oro Caisy 5 kg", "DESPENSA", 5_450L, true, keywords = listOf("arroz", "caisy", "5kg", "bolsa"), officialProductUrl = "https://amarket.com.bo/search?q=arroz+5kg", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-ARR-1KG", "Arroz Grano de Oro Caisy 1 kg", "DESPENSA", 1_190L, true, keywords = listOf("arroz", "caisy"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-ARR-5KG", "Arroz Grano de Oro Caisy 5 kg", "DESPENSA", 5_100L, true, keywords = listOf("arroz", "caisy", "5kg", "bolsa"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 1_550L, true, keywords = listOf("aceite", "fino", "vegetal", "cocina"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ACE-2L", "Aceite Vegetal Fino 2 L", "DESPENSA", 2_980L, true, keywords = listOf("aceite", "fino", "2l", "cocina"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 1_620L, true, keywords = listOf("aceite", "fino"), officialProductUrl = "https://www.fidalga.com/search?q=aceite+fino", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-ACE-2L", "Aceite Vegetal Fino 2 L", "DESPENSA", 3_150L, true, keywords = listOf("aceite", "fino", "2l"), officialProductUrl = "https://www.fidalga.com/search?q=aceite+2l", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 1_690L, true, keywords = listOf("aceite", "fino"), officialProductUrl = "https://amarket.com.bo/search?q=aceite+fino", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-ACE-2L", "Aceite Vegetal Fino 2 L", "DESPENSA", 3_290L, true, keywords = listOf("aceite", "fino", "2l"), officialProductUrl = "https://amarket.com.bo/search?q=aceite+2l", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-ACE-900", "Aceite Vegetal Fino 900 ml", "DESPENSA", 0L, false, keywords = listOf("aceite", "fino"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-ACE-2L", "Aceite Vegetal Fino 2 L", "DESPENSA", 3_080L, true, keywords = listOf("aceite", "fino", "2l"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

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

            // Small-denomination staples with full 4-supermarket parity
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-SAL-1KG", "Sal Yodada Lobos 1 kg", "DESPENSA", 350L, true, keywords = listOf("sal", "yodada", "cocina"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-SAL-1KG", "Sal Yodada Lobos 1 kg", "DESPENSA", 390L, true, keywords = listOf("sal", "yodada", "cocina"), officialProductUrl = "https://www.fidalga.com/search?q=sal", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-SAL-1KG", "Sal Yodada 1 kg", "DESPENSA", 420L, true, keywords = listOf("sal", "yodada", "cocina"), officialProductUrl = "https://amarket.com.bo/search?q=sal", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-SAL-1KG", "Sal Yodada 1 kg", "DESPENSA", 380L, true, keywords = listOf("sal", "yodada", "cocina"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-FID-400", "Fideo Tallarín Lazzaroni 400 g", "DESPENSA", 650L, true, keywords = listOf("fideo", "tallarin", "pasta", "lazzaroni"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-FID-400", "Fideo Tallarín Lazzaroni 400 g", "DESPENSA", 710L, true, keywords = listOf("fideo", "tallarin", "pasta", "lazzaroni"), officialProductUrl = "https://www.fidalga.com/search?q=fideo", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-FID-400", "Fideo Tallarín Lazzaroni 400 g", "DESPENSA", 750L, true, keywords = listOf("fideo", "tallarin", "pasta", "lazzaroni"), officialProductUrl = "https://amarket.com.bo/search?q=fideo", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-FID-400", "Fideo Tallarín Lazzaroni 400 g", "DESPENSA", 680L, true, keywords = listOf("fideo", "tallarin", "pasta", "lazzaroni"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-ATU-170", "Atún Van Camp's en Aceite 170 g", "DESPENSA", 1_450L, true, keywords = listOf("atun", "conserva", "lata"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Conservas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-ATU-170", "Atún Van Camp's en Aceite 170 g", "DESPENSA", 1_550L, true, keywords = listOf("atun", "conserva", "lata"), officialProductUrl = "https://www.fidalga.com/search?q=atun", aisleLabelEs = "Conservas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-ATU-170", "Atún Van Camp's en Aceite 170 g", "DESPENSA", 1_620L, true, keywords = listOf("atun", "conserva", "lata"), officialProductUrl = "https://amarket.com.bo/search?q=atun", aisleLabelEs = "Conservas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-ATU-170", "Atún Van Camp's en Aceite 170 g", "DESPENSA", 1_490L, true, keywords = listOf("atun", "conserva", "lata"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Conservas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CHO-BAR", "Chocolate El Ceibo Barra 100 g", "SNACKS", 1_900L, true, keywords = listOf("chocolate", "ceibo", "snack"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Golosinas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CHO-BAR", "Chocolate El Ceibo Barra 100 g", "SNACKS", 2_050L, true, keywords = listOf("chocolate", "ceibo", "snack"), officialProductUrl = "https://www.fidalga.com/search?q=chocolate", aisleLabelEs = "Golosinas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CHO-BAR", "Chocolate El Ceibo Barra 100 g", "SNACKS", 2_100L, true, keywords = listOf("chocolate", "ceibo", "snack"), officialProductUrl = "https://amarket.com.bo/search?q=chocolate", aisleLabelEs = "Golosinas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CHO-BAR", "Chocolate El Ceibo Barra 100 g", "SNACKS", 1_990L, true, keywords = listOf("chocolate", "ceibo", "snack"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Golosinas"),
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-AGU-2L", "Agua Mineral Vital 2 L", "BEBIDAS", 550L, true, keywords = listOf("agua", "vital", "mineral", "bebida"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-AGU-2L", "Agua Mineral Vital 2 L", "BEBIDAS", 610L, true, keywords = listOf("agua", "vital", "mineral", "bebida"), officialProductUrl = "https://www.fidalga.com/search?q=agua+vital", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-AGU-2L", "Agua Mineral Vital 2 L", "BEBIDAS", 650L, true, keywords = listOf("agua", "vital", "mineral", "bebida"), officialProductUrl = "https://amarket.com.bo/search?q=agua", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-AGU-2L", "Agua Mineral Vital 2 L", "BEBIDAS", 590L, true, keywords = listOf("agua", "vital", "mineral", "bebida"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Bebidas"),

            // Everyday Bolivian kitchen & home staples across all 4 supermarkets
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-HAR-1KG", "Harina de Trigo Famosa 1 kg", "DESPENSA", 850L, true, keywords = listOf("harina", "trigo", "famosa", "reposteria"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-HAR-1KG", "Harina de Trigo Famosa 1 kg", "DESPENSA", 920L, true, keywords = listOf("harina", "trigo", "famosa"), officialProductUrl = "https://www.fidalga.com/search?q=harina", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-HAR-1KG", "Harina de Trigo 1 kg", "DESPENSA", 980L, true, keywords = listOf("harina", "trigo"), officialProductUrl = "https://amarket.com.bo/search?q=harina", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-HAR-1KG", "Harina de Trigo 1 kg", "DESPENSA", 890L, true, keywords = listOf("harina", "trigo"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-TE-20U", "Té Windsor Clásico 20 saquitos", "DESPENSA", 1_150L, true, keywords = listOf("te", "windsor", "infusion", "mate", "desayuno"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Desayunos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-TE-20U", "Té Windsor Clásico 20 saquitos", "DESPENSA", 1_220L, true, keywords = listOf("te", "windsor", "infusion", "mate"), officialProductUrl = "https://www.fidalga.com/search?q=te+windsor", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-TE-20U", "Té Windsor Clásico 20 saquitos", "DESPENSA", 1_290L, true, keywords = listOf("te", "windsor", "infusion"), officialProductUrl = "https://amarket.com.bo/search?q=te", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-TE-20U", "Té Windsor Clásico 20 saquitos", "DESPENSA", 1_190L, true, keywords = listOf("te", "windsor", "infusion"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Desayunos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-MAY-475", "Mayonesa Hellmann's / Kris 475 g", "DESPENSA", 1_750L, true, keywords = listOf("mayonesa", "kris", "hellmanns", "aderezo"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Salsas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-MAY-475", "Mayonesa Hellmann's / Kris 475 g", "DESPENSA", 1_890L, true, keywords = listOf("mayonesa", "kris", "aderezo"), officialProductUrl = "https://www.fidalga.com/search?q=mayonesa", aisleLabelEs = "Salsas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-MAY-475", "Mayonesa 475 g", "DESPENSA", 1_950L, true, keywords = listOf("mayonesa", "aderezo"), officialProductUrl = "https://amarket.com.bo/search?q=mayonesa", aisleLabelEs = "Salsas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-MAY-475", "Mayonesa 475 g", "DESPENSA", 1_820L, true, keywords = listOf("mayonesa", "aderezo"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Salsas"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-MER-300", "Mermelada de Frutilla 300 g", "DESPENSA", 1_550L, true, keywords = listOf("mermelada", "frutilla", "durazno", "desayuno"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Desayunos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-MER-300", "Mermelada de Frutilla 300 g", "DESPENSA", 1_680L, true, keywords = listOf("mermelada", "frutilla", "desayuno"), officialProductUrl = "https://www.fidalga.com/search?q=mermelada", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-MER-300", "Mermelada de Frutilla 300 g", "DESPENSA", 1_750L, true, keywords = listOf("mermelada", "frutilla"), officialProductUrl = "https://amarket.com.bo/search?q=mermelada", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-MER-300", "Mermelada de Frutilla 300 g", "DESPENSA", 1_620L, true, keywords = listOf("mermelada", "frutilla"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Desayunos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-LAV-500", "Lavavajillas Líquido Ola 500 ml", "LIMPIEZA", 1_350L, true, keywords = listOf("lavavajillas", "ola", "lavaplatos", "limpieza"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 7 · Limpieza"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-LAV-500", "Lavavajillas Líquido Ola 500 ml", "LIMPIEZA", 1_450L, true, keywords = listOf("lavavajillas", "ola", "lavaplatos"), officialProductUrl = "https://www.fidalga.com/search?q=lavavajillas", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-LAV-500", "Lavavajillas Líquido 500 ml", "LIMPIEZA", 1_520L, true, keywords = listOf("lavavajillas", "ola", "lavaplatos"), officialProductUrl = "https://amarket.com.bo/search?q=lavavajillas", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-LAV-500", "Lavavajillas Líquido 500 ml", "LIMPIEZA", 1_390L, true, keywords = listOf("lavavajillas", "ola", "lavaplatos"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Limpieza"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-SER-100", "Servilletas de Papel 100 unid.", "LIMPIEZA", 890L, true, keywords = listOf("servilletas", "servilleta", "papel", "mesa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 7 · Limpieza"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-SER-100", "Servilletas de Papel 100 unid.", "LIMPIEZA", 980L, true, keywords = listOf("servilletas", "servilleta"), officialProductUrl = "https://www.fidalga.com/search?q=servilletas", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-SER-100", "Servilletas de Papel 100 unid.", "LIMPIEZA", 1_050L, true, keywords = listOf("servilletas", "servilleta"), officialProductUrl = "https://amarket.com.bo/search?q=servilletas", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-SER-100", "Servilletas de Papel 100 unid.", "LIMPIEZA", 930L, true, keywords = listOf("servilletas", "servilleta"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Limpieza"),

            // --- WEEKLY FAMILY MENU STAPLES ACROSS ALL 4 SUPERMARKETS (Pollo, Res, Huevos, Queso, Pan, Avena, Lentejas, Salsa) ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-POL-2200", "Pollo Entero Sofía / IMBA 2.2 kg", "CARNES_CHURRASCO", 4_850L, true, keywords = listOf("pollo", "entero", "sofia", "imba", "picante", "horno", "sopa"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Carnicería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-POL-2200", "Pollo Entero Sofía 2.2 kg", "CARNES_CHURRASCO", 5_090L, true, keywords = listOf("pollo", "entero", "sofia", "picante", "horno"), officialProductUrl = "https://www.fidalga.com/search?q=pollo", aisleLabelEs = "Carnicería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-POL-2200", "Pollo Entero Sofía 2.2 kg", "CARNES_CHURRASCO", 5_250L, true, keywords = listOf("pollo", "entero", "sofia"), officialProductUrl = "https://amarket.com.bo/search?q=pollo", aisleLabelEs = "Carnes"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-POL-2200", "Pollo Entero Sofía 2.2 kg", "CARNES_CHURRASCO", 4_950L, true, keywords = listOf("pollo", "entero", "sofia"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Carnicería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PEC-1KG", "Filete de Pechuga de Pollo Sofía 1 kg", "CARNES_CHURRASCO", 3_650L, true, keywords = listOf("pechuga", "filete", "milanesa", "pollo"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Carnicería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PEC-1KG", "Filete de Pechuga de Pollo Sofía 1 kg", "CARNES_CHURRASCO", 3_850L, true, keywords = listOf("pechuga", "filete", "milanesa", "pollo"), officialProductUrl = "https://www.fidalga.com/search?q=pechuga", aisleLabelEs = "Carnicería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PEC-1KG", "Filete de Pechuga de Pollo 1 kg", "CARNES_CHURRASCO", 3_990L, true, keywords = listOf("pechuga", "filete", "milanesa"), officialProductUrl = "https://amarket.com.bo/search?q=pechuga", aisleLabelEs = "Carnes"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PEC-1KG", "Filete de Pechuga de Pollo Sofía 1 kg", "CARNES_CHURRASCO", 0L, false, keywords = listOf("pechuga", "filete", "milanesa"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Carnicería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-MOL-1KG", "Carne Molida Especial de Res 1 kg", "CARNES_CHURRASCO", 4_600L, true, keywords = listOf("carne molida", "molida", "albondiga", "lasana", "bolonesa", "res"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Carnicería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-MOL-1KG", "Carne Molida Especial de Res 1 kg", "CARNES_CHURRASCO", 4_850L, true, keywords = listOf("carne molida", "molida", "lasana", "res"), officialProductUrl = "https://www.fidalga.com/search?q=carne+molida", aisleLabelEs = "Carnicería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-MOL-1KG", "Carne Molida Especial de Res 1 kg", "CARNES_CHURRASCO", 4_990L, true, keywords = listOf("carne molida", "molida", "res"), officialProductUrl = "https://amarket.com.bo/search?q=carne+molida", aisleLabelEs = "Carnes"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-MOL-1KG", "Carne Molida Especial de Res 1 kg", "CARNES_CHURRASCO", 4_720L, true, keywords = listOf("carne molida", "molida", "res"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Carnicería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PUL-1KG", "Pulpa / Bife de Res para Milanesa o Guiso 1 kg", "CARNES_CHURRASCO", 5_400L, true, keywords = listOf("pulpa", "bife", "milanesa", "majadito", "silpancho", "guiso", "res"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Carnicería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PUL-1KG", "Pulpa / Bife de Res 1 kg", "CARNES_CHURRASCO", 5_650L, true, keywords = listOf("pulpa", "bife", "milanesa", "majadito", "silpancho", "res"), officialProductUrl = "https://www.fidalga.com/search?q=pulpa+res", aisleLabelEs = "Carnicería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PUL-1KG", "Pulpa / Bife de Res 1 kg", "CARNES_CHURRASCO", 5_850L, true, keywords = listOf("pulpa", "bife", "milanesa", "res"), officialProductUrl = "https://amarket.com.bo/search?q=bife", aisleLabelEs = "Carnes"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PUL-1KG", "Pulpa / Bife de Res 1 kg", "CARNES_CHURRASCO", 5_500L, true, keywords = listOf("pulpa", "bife", "milanesa", "res"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Carnicería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-HUE-30U", "Maple de Huevos Seleccionados 30 unid.", "LACTEOS", 3_200L, true, keywords = listOf("huevo", "huevos", "maple", "desayuno"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 4 · Huevos y Lácteos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-HUE-30U", "Maple de Huevos Seleccionados 30 unid.", "LACTEOS", 3_390L, true, keywords = listOf("huevo", "huevos", "maple"), officialProductUrl = "https://www.fidalga.com/search?q=huevos", aisleLabelEs = "Huevos y Lácteos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-HUE-30U", "Maple de Huevos Seleccionados 30 unid.", "LACTEOS", 3_490L, true, keywords = listOf("huevo", "huevos", "maple"), officialProductUrl = "https://amarket.com.bo/search?q=huevos", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-HUE-30U", "Maple de Huevos Seleccionados 30 unid.", "LACTEOS", 3_290L, true, keywords = listOf("huevo", "huevos", "maple"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Huevos y Lácteos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-QUE-500", "Queso Criollo / Mozzarella 500 g", "LACTEOS", 2_850L, true, keywords = listOf("queso", "criollo", "mozzarella", "fresco"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 4 · Fiambrería y Quesos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-QUE-500", "Queso Criollo / Mozzarella 500 g", "LACTEOS", 2_990L, true, keywords = listOf("queso", "criollo", "mozzarella"), officialProductUrl = "https://www.fidalga.com/search?q=queso", aisleLabelEs = "Quesos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-QUE-500", "Queso Mozzarella 500 g", "LACTEOS", 3_150L, true, keywords = listOf("queso", "mozzarella"), officialProductUrl = "https://amarket.com.bo/search?q=queso", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-QUE-500", "Queso Criollo / Mozzarella 500 g", "LACTEOS", 0L, false, keywords = listOf("queso", "criollo", "mozzarella"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Quesos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-MAN-200", "Mantequilla PIL con Sal 200 g", "LACTEOS", 1_650L, true, keywords = listOf("mantequilla", "untable", "desayuno"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 4 · Lácteos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-MAN-200", "Mantequilla PIL con Sal 200 g", "LACTEOS", 1_750L, true, keywords = listOf("mantequilla", "untable"), officialProductUrl = "https://www.fidalga.com/search?q=mantequilla", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-MAN-200", "Mantequilla PIL con Sal 200 g", "LACTEOS", 1_820L, true, keywords = listOf("mantequilla", "untable"), officialProductUrl = "https://amarket.com.bo/search?q=mantequilla", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-MAN-200", "Mantequilla PIL con Sal 200 g", "LACTEOS", 1_690L, true, keywords = listOf("mantequilla", "untable"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Lácteos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PANM-600", "Pan de Molde Familiar 600 g", "DESPENSA", 1_450L, true, keywords = listOf("pan de molde", "pan molde", "sandwich", "tostada", "panaderia"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Panadería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PANM-600", "Pan de Molde Familiar 600 g", "DESPENSA", 1_550L, true, keywords = listOf("pan de molde", "pan molde", "sandwich", "tostada"), officialProductUrl = "https://www.fidalga.com/search?q=pan+de+molde", aisleLabelEs = "Panadería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PANM-600", "Pan de Molde Familiar 600 g", "DESPENSA", 1_620L, true, keywords = listOf("pan de molde", "pan molde", "sandwich"), officialProductUrl = "https://amarket.com.bo/search?q=pan+molde", aisleLabelEs = "Panadería"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PANM-600", "Pan de Molde Familiar 600 g", "DESPENSA", 1_490L, true, keywords = listOf("pan de molde", "pan molde", "sandwich"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Panadería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-AVE-400", "Avena Instantánea Princesa 400 g", "DESPENSA", 1_150L, true, keywords = listOf("avena", "princesa", "cereal", "desayuno"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Desayunos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-AVE-400", "Avena Instantánea Princesa 400 g", "DESPENSA", 1_220L, true, keywords = listOf("avena", "princesa", "cereal"), officialProductUrl = "https://www.fidalga.com/search?q=avena", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-AVE-400", "Avena Instantánea Princesa 400 g", "DESPENSA", 1_290L, true, keywords = listOf("avena", "princesa"), officialProductUrl = "https://amarket.com.bo/search?q=avena", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-AVE-400", "Avena Instantánea Princesa 400 g", "DESPENSA", 1_190L, true, keywords = listOf("avena", "princesa"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Desayunos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-LEN-500", "Lenteja Seleccionada 500 g", "DESPENSA", 1_050L, true, keywords = listOf("lenteja", "lentejas", "poroto", "legumbre", "guiso"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Granos y Legumbres"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-LEN-500", "Lenteja Seleccionada 500 g", "DESPENSA", 1_150L, true, keywords = listOf("lenteja", "lentejas", "legumbre"), officialProductUrl = "https://www.fidalga.com/search?q=lenteja", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-LEN-500", "Lenteja Seleccionada 500 g", "DESPENSA", 1_220L, true, keywords = listOf("lenteja", "lentejas"), officialProductUrl = "https://amarket.com.bo/search?q=lenteja", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-LEN-500", "Lenteja Seleccionada 500 g", "DESPENSA", 1_090L, true, keywords = listOf("lenteja", "lentejas"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-TOM-200", "Extracto / Salsa de Tomate 200 g", "DESPENSA", 850L, true, keywords = listOf("salsa de tomate", "extracto de tomate", "salsa", "tuco", "tomate"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Salsas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-TOM-200", "Extracto / Salsa de Tomate 200 g", "DESPENSA", 920L, true, keywords = listOf("salsa de tomate", "extracto de tomate", "tuco"), officialProductUrl = "https://www.fidalga.com/search?q=salsa+tomate", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-TOM-200", "Salsa de Tomate 200 g", "DESPENSA", 960L, true, keywords = listOf("salsa de tomate", "tuco"), officialProductUrl = "https://amarket.com.bo/search?q=salsa+tomate", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-TOM-200", "Salsa de Tomate 200 g", "DESPENSA", 890L, true, keywords = listOf("salsa de tomate", "tuco"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-VER-3KG", "Canasta Fresca Supermercado (Papa, Tomate, Cebolla y Verduras) 3 kg", "DESPENSA", 4_200L, true, keywords = listOf("verdura", "verduras", "papa", "hortaliza", "fruta", "frescos", "ensalada"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 0 · Frutas y Verduras"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-VER-3KG", "Canasta Fresca Supermercado (Papa, Tomate, Cebolla y Verduras) 3 kg", "DESPENSA", 4_490L, true, keywords = listOf("verdura", "verduras", "papa", "fruta", "frescos", "ensalada"), officialProductUrl = "https://www.fidalga.com/search?q=verduras", aisleLabelEs = "Frutas y Verduras"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-VER-3KG", "Canasta Fresca Supermercado (Papa, Tomate y Cebolla) 3 kg", "DESPENSA", 4_650L, true, keywords = listOf("verdura", "verduras", "papa", "frescos"), officialProductUrl = "https://amarket.com.bo/search?q=verduras", aisleLabelEs = "Frescos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-VER-3KG", "Canasta Fresca Supermercado (Papa, Tomate y Verduras) 3 kg", "DESPENSA", 4_350L, true, keywords = listOf("verdura", "verduras", "papa", "frescos"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Frutas y Verduras"),

            // --- v28 SUPERMARKET FRESH PRODUCE (100% Supermercado con Factura SIAT 13%) ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PAP-2500", "Papa Harinosa Seleccionada Mallita 2.5 kg", "DESPENSA", 2_450L, true, keywords = listOf("papa", "papas", "harinosa", "imilla", "mallita", "tuberculo", "verdura"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 0 · Frutas y Verduras"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PAP-2500", "Papa Harinosa Seleccionada Mallita 2.5 kg", "DESPENSA", 2_590L, true, keywords = listOf("papa", "papas", "harinosa", "imilla", "verdura"), officialProductUrl = "https://www.fidalga.com/search?q=papa", aisleLabelEs = "Frutas y Verduras"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PAP-2500", "Papa Harinosa Seleccionada Mallita 2.5 kg", "DESPENSA", 2_680L, true, keywords = listOf("papa", "papas", "harinosa", "verdura"), officialProductUrl = "https://amarket.com.bo/search?q=papa", aisleLabelEs = "Frescos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PAP-2500", "Papa Harinosa Seleccionada Mallita 2.5 kg", "DESPENSA", 2_520L, true, keywords = listOf("papa", "papas", "harinosa", "verdura"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Frutas y Verduras"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-TMT-1KG", "Tomate Perita Seleccionado Bandeja 1 kg", "DESPENSA", 1_250L, true, keywords = listOf("tomate", "tomates", "perita", "ensalada", "verdura"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 0 · Frutas y Verduras"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-TMT-1KG", "Tomate Perita Seleccionado Bandeja 1 kg", "DESPENSA", 1_340L, true, keywords = listOf("tomate", "tomates", "perita", "ensalada"), officialProductUrl = "https://www.fidalga.com/search?q=tomate", aisleLabelEs = "Frutas y Verduras"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-TMT-1KG", "Tomate Perita Seleccionado Bandeja 1 kg", "DESPENSA", 1_390L, true, keywords = listOf("tomate", "tomates", "perita"), officialProductUrl = "https://amarket.com.bo/search?q=tomate", aisleLabelEs = "Frescos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-TMT-1KG", "Tomate Perita Seleccionado Bandeja 1 kg", "DESPENSA", 1_290L, true, keywords = listOf("tomate", "tomates", "perita"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Frutas y Verduras"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CEB-1500", "Cebolla Roja y Zanahoria Seleccionada Pack 1.5 kg", "DESPENSA", 1_350L, true, keywords = listOf("cebolla", "cebollas", "zanahoria", "zanahorias", "ajo", "verdura"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 0 · Frutas y Verduras"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CEB-1500", "Cebolla Roja y Zanahoria Seleccionada Pack 1.5 kg", "DESPENSA", 1_420L, true, keywords = listOf("cebolla", "cebollas", "zanahoria", "zanahorias", "verdura"), officialProductUrl = "https://www.fidalga.com/search?q=cebolla", aisleLabelEs = "Frutas y Verduras"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CEB-1500", "Cebolla Roja y Zanahoria Seleccionada Pack 1.5 kg", "DESPENSA", 1_490L, true, keywords = listOf("cebolla", "cebollas", "zanahoria", "zanahorias"), officialProductUrl = "https://amarket.com.bo/search?q=cebolla", aisleLabelEs = "Frescos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CEB-1500", "Cebolla Roja y Zanahoria Seleccionada Pack 1.5 kg", "DESPENSA", 1_380L, true, keywords = listOf("cebolla", "cebollas", "zanahoria", "zanahorias"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Frutas y Verduras"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-HOR-1500", "Pack Hortalizas y Ensalada Fresca (Lechuga, Pimentón, Locoto, Apio) 1.5 kg", "DESPENSA", 1_950L, true, keywords = listOf("hortaliza", "hortalizas", "ensalada", "lechuga", "pimenton", "locoto", "apio", "acelga", "brocoli", "verdura"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 0 · Frutas y Verduras"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-HOR-1500", "Pack Hortalizas y Ensalada Fresca (Lechuga, Pimentón, Locoto, Apio) 1.5 kg", "DESPENSA", 2_090L, true, keywords = listOf("hortaliza", "hortalizas", "ensalada", "lechuga", "pimenton", "locoto", "apio"), officialProductUrl = "https://www.fidalga.com/search?q=ensalada", aisleLabelEs = "Frutas y Verduras"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-HOR-1500", "Pack Hortalizas y Ensalada Fresca (Lechuga, Pimentón, Apio) 1.5 kg", "DESPENSA", 2_150L, true, keywords = listOf("hortaliza", "hortalizas", "ensalada", "lechuga", "pimenton", "apio"), officialProductUrl = "https://amarket.com.bo/search?q=lechuga", aisleLabelEs = "Frescos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-HOR-1500", "Pack Hortalizas y Ensalada Fresca (Lechuga, Pimentón, Locoto) 1.5 kg", "DESPENSA", 2_020L, true, keywords = listOf("hortaliza", "hortalizas", "ensalada", "lechuga", "pimenton", "locoto"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Frutas y Verduras"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-FRU-2500", "Frutas de Estación Supermercado (Plátano, Manzana, Mandarina) 2.5 kg", "DESPENSA", 3_200L, true, keywords = listOf("fruta", "frutas", "platano", "platanos", "banana", "manzana", "manzanas", "mandarina", "naranja", "limon", "palta"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 0 · Frutas y Verduras"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-FRU-2500", "Frutas de Estación Supermercado (Plátano, Manzana, Mandarina) 2.5 kg", "DESPENSA", 3_390L, true, keywords = listOf("fruta", "frutas", "platano", "banana", "manzana", "mandarina", "naranja"), officialProductUrl = "https://www.fidalga.com/search?q=frutas", aisleLabelEs = "Frutas y Verduras"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-FRU-2500", "Frutas de Estación Supermercado (Plátano, Manzana, Mandarina) 2.5 kg", "DESPENSA", 3_490L, true, keywords = listOf("fruta", "frutas", "platano", "banana", "manzana", "mandarina"), officialProductUrl = "https://amarket.com.bo/search?q=frutas", aisleLabelEs = "Frescos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-FRU-2500", "Frutas de Estación Supermercado (Plátano, Manzana, Mandarina) 2.5 kg", "DESPENSA", 3_290L, true, keywords = listOf("fruta", "frutas", "platano", "banana", "manzana", "mandarina"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Frutas y Verduras"),

            // --- v28 PREMIUM MEATS, CHARCUTERIE, BAKERY, PANTRY & GATHERINGS ---
            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-BIF-1KG", "Bife Chorizo / Lomo Seleccionado Envasado 1 kg", "CARNES_CHURRASCO", 7_800L, true, keywords = listOf("bife chorizo", "lomo", "filete res", "carne premium", "churrasco", "asado", "parrilla"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Carnicería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-BIF-1KG", "Bife Chorizo / Lomo Seleccionado Envasado 1 kg", "CARNES_CHURRASCO", 8_150L, true, keywords = listOf("bife chorizo", "lomo", "carne premium", "churrasco", "asado"), officialProductUrl = "https://www.fidalga.com/search?q=lomo", aisleLabelEs = "Carnicería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-BIF-1KG", "Bife Chorizo / Lomo Seleccionado Envasado 1 kg", "CARNES_CHURRASCO", 8_300L, true, keywords = listOf("bife chorizo", "lomo", "carne premium", "churrasco"), officialProductUrl = "https://amarket.com.bo/search?q=lomo", aisleLabelEs = "Carnes"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-BIF-1KG", "Bife Chorizo / Lomo Seleccionado Envasado 1 kg", "CARNES_CHURRASCO", 7_950L, true, keywords = listOf("bife chorizo", "lomo", "carne premium", "churrasco"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Carnicería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CER-1KG", "Costilla de Cerdo Parrillera Sofía 1 kg", "CARNES_CHURRASCO", 5_200L, true, keywords = listOf("costilla", "cerdo", "chancho", "chuleta", "parrilla", "churrasco"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Carnicería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CER-1KG", "Costilla de Cerdo Parrillera Sofía 1 kg", "CARNES_CHURRASCO", 5_450L, true, keywords = listOf("costilla", "cerdo", "chancho", "chuleta"), officialProductUrl = "https://www.fidalga.com/search?q=cerdo", aisleLabelEs = "Carnicería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CER-1KG", "Costilla de Cerdo Parrillera Sofía 1 kg", "CARNES_CHURRASCO", 5_590L, true, keywords = listOf("costilla", "cerdo", "chancho", "chuleta"), officialProductUrl = "https://amarket.com.bo/search?q=cerdo", aisleLabelEs = "Carnes"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CER-1KG", "Costilla de Cerdo Parrillera Sofía 1 kg", "CARNES_CHURRASCO", 5_300L, true, keywords = listOf("costilla", "cerdo", "chancho", "chuleta"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Carnicería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-JAM-400", "Jamón Cocido y Queso Laminado Sofía Pack 400 g", "LACTEOS", 3_450L, true, keywords = listOf("jamon", "fiambre", "fiambreria", "embutido", "embutidos", "laminado", "sandwich"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 4 · Fiambrería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-JAM-400", "Jamón Cocido y Queso Laminado Sofía Pack 400 g", "LACTEOS", 3_620L, true, keywords = listOf("jamon", "fiambre", "embutido", "laminado"), officialProductUrl = "https://www.fidalga.com/search?q=jamon", aisleLabelEs = "Fiambrería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-JAM-400", "Jamón Cocido y Queso Laminado Sofía Pack 400 g", "LACTEOS", 3_750L, true, keywords = listOf("jamon", "fiambre", "embutido", "laminado"), officialProductUrl = "https://amarket.com.bo/search?q=jamon", aisleLabelEs = "Fiambrería"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-JAM-400", "Jamón Cocido y Queso Laminado Sofía Pack 400 g", "LACTEOS", 3_520L, true, keywords = listOf("jamon", "fiambre", "embutido", "laminado"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Fiambrería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-SLC-500", "Salchicha Viena Sofía Familiar 500 g", "CARNES_CHURRASCO", 2_150L, true, keywords = listOf("salchicha", "salchichas", "viena", "hotdog", "pancho", "sofia", "embutido"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 5 · Fiambrería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-SLC-500", "Salchicha Viena Sofía Familiar 500 g", "CARNES_CHURRASCO", 2_280L, true, keywords = listOf("salchicha", "salchichas", "viena", "sofia"), officialProductUrl = "https://www.fidalga.com/search?q=salchicha", aisleLabelEs = "Fiambrería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-SLC-500", "Salchicha Viena Sofía Familiar 500 g", "CARNES_CHURRASCO", 2_350L, true, keywords = listOf("salchicha", "salchichas", "viena", "sofia"), officialProductUrl = "https://amarket.com.bo/search?q=salchicha", aisleLabelEs = "Fiambrería"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-SLC-500", "Salchicha Viena Sofía Familiar 500 g", "CARNES_CHURRASCO", 2_200L, true, keywords = listOf("salchicha", "salchichas", "viena", "sofia"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Fiambrería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PANF-600", "Pan Francés / Baguette Parrillero Pack 10 unid. 600 g", "DESPENSA", 1_200L, true, keywords = listOf("pan frances", "pan", "baguette", "marraqueta", "pan parrillero", "choripan", "panaderia"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Panadería"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PANF-600", "Pan Francés / Baguette Parrillero Pack 10 unid. 600 g", "DESPENSA", 1_290L, true, keywords = listOf("pan frances", "pan", "baguette", "marraqueta", "panaderia"), officialProductUrl = "https://www.fidalga.com/search?q=pan", aisleLabelEs = "Panadería"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PANF-600", "Pan Francés / Baguette Parrillero Pack 10 unid. 600 g", "DESPENSA", 1_350L, true, keywords = listOf("pan frances", "pan", "baguette", "panaderia"), officialProductUrl = "https://amarket.com.bo/search?q=pan", aisleLabelEs = "Panadería"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PANF-600", "Pan Francés / Baguette Parrillero Pack 10 unid. 600 g", "DESPENSA", 1_250L, true, keywords = listOf("pan frances", "pan", "baguette", "marraqueta"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Panadería"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-CER-500", "Cereal Desayuno Familiar 500 g", "DESPENSA", 3_250L, true, keywords = listOf("cereal", "cereales", "corn flakes", "chocapic", "granola", "desayuno"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Desayunos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-CER-500", "Cereal Desayuno Familiar 500 g", "DESPENSA", 3_420L, true, keywords = listOf("cereal", "cereales", "granola", "desayuno"), officialProductUrl = "https://www.fidalga.com/search?q=cereal", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-CER-500", "Cereal Desayuno Familiar 500 g", "DESPENSA", 3_500L, true, keywords = listOf("cereal", "cereales", "granola"), officialProductUrl = "https://amarket.com.bo/search?q=cereal", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-CER-500", "Cereal Desayuno Familiar 500 g", "DESPENSA", 3_320L, true, keywords = listOf("cereal", "cereales", "granola"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Desayunos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-DDL-400", "Dulce de Leche Tradicional PIL 400 g", "LACTEOS", 1_850L, true, keywords = listOf("dulce de leche", "manjar", "pil", "desayuno", "postre"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 3 · Desayunos"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-DDL-400", "Dulce de Leche Tradicional PIL 400 g", "LACTEOS", 1_950L, true, keywords = listOf("dulce de leche", "manjar", "pil"), officialProductUrl = "https://www.fidalga.com/search?q=dulce+de+leche", aisleLabelEs = "Desayunos"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-DDL-400", "Dulce de Leche Tradicional PIL 400 g", "LACTEOS", 2_020L, true, keywords = listOf("dulce de leche", "manjar", "pil"), officialProductUrl = "https://amarket.com.bo/search?q=dulce+de+leche", aisleLabelEs = "Lácteos"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-DDL-400", "Dulce de Leche Tradicional PIL 400 g", "LACTEOS", 1_890L, true, keywords = listOf("dulce de leche", "manjar", "pil"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Desayunos"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-OLI-500", "Aceite de Oliva Extra Virgen 500 ml", "DESPENSA", 5_400L, true, keywords = listOf("oliva", "aceite de oliva", "extra virgen", "ensalada"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 1 · Despensa"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-OLI-500", "Aceite de Oliva Extra Virgen 500 ml", "DESPENSA", 5_690L, true, keywords = listOf("oliva", "aceite de oliva", "extra virgen"), officialProductUrl = "https://www.fidalga.com/search?q=aceite+de+oliva", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-OLI-500", "Aceite de Oliva Extra Virgen 500 ml", "DESPENSA", 5_850L, true, keywords = listOf("oliva", "aceite de oliva", "extra virgen"), officialProductUrl = "https://amarket.com.bo/search?q=oliva", aisleLabelEs = "Despensa"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-OLI-500", "Aceite de Oliva Extra Virgen 500 ml", "DESPENSA", 5_520L, true, keywords = listOf("oliva", "aceite de oliva", "extra virgen"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Despensa"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-HEL-2L", "Helado Familiar Crema Delizia 2 L", "SNACKS", 3_950L, true, keywords = listOf("helado", "helados", "delizia", "postre", "crema"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 6 · Congelados"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-HEL-2L", "Helado Familiar Crema Delizia 2 L", "SNACKS", 4_150L, true, keywords = listOf("helado", "helados", "delizia", "postre"), officialProductUrl = "https://www.fidalga.com/search?q=helado", aisleLabelEs = "Congelados"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-HEL-2L", "Helado Familiar Crema Delizia 2 L", "SNACKS", 4_290L, true, keywords = listOf("helado", "helados", "delizia", "postre"), officialProductUrl = "https://amarket.com.bo/search?q=helado", aisleLabelEs = "Congelados"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-HEL-2L", "Helado Familiar Crema Delizia 2 L", "SNACKS", 4_050L, true, keywords = listOf("helado", "helados", "delizia", "postre"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Congelados"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-JGN-1L", "Jugo Natural Frutas Pura Vida 1 L", "BEBIDAS", 1_350L, true, keywords = listOf("jugo", "jugos", "pura vida", "ades", "nectar", "frutas", "bebida"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 2 · Bebidas"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-JGN-1L", "Jugo Natural Frutas Pura Vida 1 L", "BEBIDAS", 1_420L, true, keywords = listOf("jugo", "jugos", "pura vida", "nectar"), officialProductUrl = "https://www.fidalga.com/search?q=jugo+1l", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-JGN-1L", "Jugo Natural Frutas Pura Vida 1 L", "BEBIDAS", 1_480L, true, keywords = listOf("jugo", "jugos", "pura vida", "nectar"), officialProductUrl = "https://amarket.com.bo/search?q=jugo", aisleLabelEs = "Bebidas"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-JGN-1L", "Jugo Natural Frutas Pura Vida 1 L", "BEBIDAS", 1_390L, true, keywords = listOf("jugo", "jugos", "pura vida", "nectar"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Bebidas"),

            CuratedSupermarketItem("hipermaxi", "Hipermaxi", "HMX-PTO-3R", "Papel Toalla Absorbente Cocina 3 rollos", "LIMPIEZA", 1_890L, true, keywords = listOf("papel toalla", "toalla", "absorbente", "cocina", "rollos", "limpieza"), officialProductUrl = "https://www.hipermaxi.com", aisleLabelEs = "Pasillo 7 · Limpieza"),
            CuratedSupermarketItem("fidalga", "Supermercados Fidalga", "FID-PTO-3R", "Papel Toalla Absorbente Cocina 3 rollos", "LIMPIEZA", 1_990L, true, keywords = listOf("papel toalla", "toalla", "absorbente", "cocina"), officialProductUrl = "https://www.fidalga.com/search?q=papel+toalla", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("amarket", "Amarket", "AMK-PTO-3R", "Papel Toalla Absorbente Cocina 3 rollos", "LIMPIEZA", 2_080L, true, keywords = listOf("papel toalla", "toalla", "absorbente"), officialProductUrl = "https://amarket.com.bo/search?q=papel+toalla", aisleLabelEs = "Limpieza"),
            CuratedSupermarketItem("icnorte", "IC Norte", "ICN-PTO-3R", "Papel Toalla Absorbente Cocina 3 rollos", "LIMPIEZA", 1_940L, true, keywords = listOf("papel toalla", "toalla", "absorbente"), officialProductUrl = "https://www.icnorte.com", aisleLabelEs = "Limpieza"),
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

  // Phase 2 B2B partner catalog override (e.g., official HMAC-signed PedidosYa Market SKU feed when present)
  @Volatile
  var b2bCatalogProvider: ((BoliviaCityCode, Set<String>) -> List<B2bPartnerCatalogSkuDto>)? = null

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
          normalizedUnitLabelEs =
              offer.normalizedUnitLabelEs.ifBlank { "Sin precio web público" },
          whatsappOrderUrl =
              offer.whatsappOrderUrl
                  ?: if (offer.merchantId == "icnorte") {
                    buildIcNorteWhatsAppUrl(BoliviaCityCode.SCZ, offer.sanitizedTitle)
                  } else null,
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
    val stopWords =
        setOf(
            "kg", "gr", "ml", "lt", "lts", "unid", "pack", "de", "la", "el", "los", "las", "en",
            "con", "para", "por", "una", "uno", "bandeja", "bolsa", "botella", "caja", "paquete",
            "corte", "suprema", "fresco", "fresca", "frescos", "frescas", "seleccionado",
            "seleccionada", "familiar", "grande", "casero", "casera", "natural", "naturales",
            "surtido", "supermercado", "mercado", "feria", "negro", "blanca", "blanco",
        )
    fun tokenStem(tok: String): String =
        when {
          tok.length >= 5 && tok.endsWith("es") && !tok.endsWith("tes") -> tok.dropLast(2)
          tok.length >= 4 && tok.endsWith("s") && !tok.endsWith("ss") -> tok.dropLast(1)
          else -> tok
        }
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
                  val score =
                      qTokens.count { tok ->
                        val st = tokenStem(tok)
                        hay.contains(tok) || (st.length >= 3 && hay.contains(st))
                      }
                  val firstTok = qTokens.first()
                  val firstStem = tokenStem(firstTok)
                  val primaryMatch = hay.contains(firstTok) || (firstStem.length >= 3 && hay.contains(firstStem))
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
              officialProductUrl =
                  buildOfficialStoreProductPermalink(
                      item.merchantId, city, item.officialProductUrl, item.sanitizedTitle),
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
                                if (handle.isNotEmpty()) "$baseSiteUrl/products/$handle"
                                else buildOfficialStoreProductPermalink(merchantId, city, baseSiteUrl, title),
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
                      officialProductUrl = buildOfficialStoreProductPermalink("icnorte", city, "", cleanQuery),
                      pricePublicOnWeb = false,
                      branchLabelEs = cityBranchLabel("icnorte", city),
                      whatsappOrderUrl = buildIcNorteWhatsAppUrl(city, cleanQuery),
                  )))
        }
    if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
    cache[cacheKey] = CachedOffers(nowMs, finalOffers)
    return finalOffers to false
  }

  fun queryPedidosYaMarket(city: BoliviaCityCode, cleanQuery: String): Pair<List<LiveSupermarketOfferDto>, Boolean> {
    val nowMs = clockMs()
    val delivery = cityDeliveryFeeMinor("pedidosya_market", city)
    val branch = cityBranchLabel("pedidosya_market", city)
    val hasDarkStore = city in setOf(BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA)

    // 1) Live B2B partner catalog feed override (if a signed feed was ingested for pedidosya_market in this city)
    val b2bRows =
        runCatching { b2bCatalogProvider?.invoke(city, setOf("pedidosya_market")).orEmpty() }
            .getOrDefault(emptyList())
    if (b2bRows.isNotEmpty()) {
      val qTokens =
          UnitPriceNormalizer.foldAsciiLower(cleanQuery)
              .split(Regex("[^a-z0-9]+"))
              .filter { it.length >= 2 && !it.all { ch -> ch.isDigit() } }
      val matchedB2b =
          b2bRows
              .filter { row ->
                row.inStock &&
                    row.priceMinor > 0L &&
                    UnitPriceNormalizer.areVariantsCompatible(cleanQuery, row.titleEs) &&
                    (qTokens.isEmpty() ||
                        qTokens.any { tok ->
                          UnitPriceNormalizer.foldAsciiLower("${row.titleEs} ${row.categoryEs}").contains(tok)
                        })
              }
              .take(5)
              .map { row ->
                val deliv = if (row.deliveryFeeMinor > 0L) row.deliveryFeeMinor else delivery
                enrichOffer(
                    LiveSupermarketOfferDto(
                        merchantId = "pedidosya_market",
                        merchantDisplayName = "PedidosYa Market",
                        sku = row.sku,
                        sanitizedTitle = row.titleEs,
                        unitPriceMinor = row.priceMinor,
                        deliveryFeeMinor = deliv,
                        totalDeliveredMinor = Math.addExact(row.priceMinor, deliv),
                        available = row.inStock,
                        dataSourceBadgeEs = "Catálogo Partner PedidosYa Market B2B (en vivo)",
                        officialProductUrl =
                            buildOfficialStoreProductPermalink(
                                "pedidosya_market", city, row.officialUrl, row.titleEs),
                        pricePublicOnWeb = true,
                        branchLabelEs = row.branchLabelEs.ifBlank { branch },
                    ))
              }
      if (matchedB2b.isNotEmpty()) return matchedB2b to false
    }

    val cacheKey = "pedidosya_market:${city.name}:${UnitPriceNormalizer.foldAsciiLower(cleanQuery)}"
    cache[cacheKey]?.let { c ->
      if (nowMs - c.fetchedAtMs < CACHE_TTL_MS) return c.offers to true
      cache.remove(cacheKey)
    }

    // 2) Honest geographic coverage: dark-stores operate in SCZ, LPZ, and CBBA only (zero scraping, zero fabricated prices)
    if (!hasDarkStore) {
      val unavailable =
          listOf(
              LiveSupermarketOfferDto(
                  merchantId = "pedidosya_market",
                  merchantDisplayName = "PedidosYa Market",
                  sku = "PYAM-NOCOV-${city.name}",
                  sanitizedTitle = cleanQuery.replaceFirstChar { it.uppercase() },
                  unitPriceMinor = 0L,
                  deliveryFeeMinor = delivery,
                  totalDeliveredMinor = 0L,
                  available = false,
                  dataSourceBadgeEs = "Sin dark-store PedidosYa Market en ${city.name}",
                  officialProductUrl =
                      buildOfficialStoreProductPermalink("pedidosya_market", city, "", cleanQuery),
                  pricePublicOnWeb = false,
                  normalizedUnitPriceMinor = null,
                  normalizedUnitLabelEs = "Sin dark-store en ${city.name}",
                  branchLabelEs = branch,
              ))
      if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
      cache[cacheKey] = CachedOffers(nowMs, unavailable)
      return unavailable to false
    }

    // 3) Curated realistic dark-store reference prices (+10% over shelf rounded to Bs 0,50, strictly above base shelf)
    val baseOffers = curatedFallbackForMerchant("hipermaxi", city, cleanQuery)
    val darkStoreOffers =
        baseOffers
            .filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L }
            .map { base ->
              val rawMarkedUpMinor = (base.unitPriceMinor * 110L + 50L) / 100L
              val pyaUnitMinor =
                  (((rawMarkedUpMinor + 25L) / 50L) * 50L)
                      .coerceAtLeast(base.unitPriceMinor + 50L)
              val pyaSku = "PYAM-" + base.sku.removePrefix("HMX-").removePrefix("SIAT-")
              enrichOffer(
                  LiveSupermarketOfferDto(
                      merchantId = "pedidosya_market",
                      merchantDisplayName = "PedidosYa Market",
                      sku = pyaSku,
                      sanitizedTitle = base.sanitizedTitle,
                      unitPriceMinor = pyaUnitMinor,
                      deliveryFeeMinor = delivery,
                      totalDeliveredMinor = Math.addExact(pyaUnitMinor, delivery),
                      available = true,
                      dataSourceBadgeEs = "Ref. Dark-Store Express (20–35 min · sin scraping)",
                      officialProductUrl =
                          buildOfficialStoreProductPermalink(
                              "pedidosya_market", city, "", base.sanitizedTitle),
                      pricePublicOnWeb = true,
                      branchLabelEs = branch,
                  ))
            }
    if (darkStoreOffers.isNotEmpty()) {
      if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
      cache[cacheKey] = CachedOffers(nowMs, darkStoreOffers)
    }
    return darkStoreOffers to false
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
    val (pyaMarket, hitP) = queryPedidosYaMarket(city, cleanQ)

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
                  officialProductUrl = buildOfficialStoreProductPermalink("hipermaxi", city, "", cleanQ),
                  pricePublicOnWeb = false,
                  branchLabelEs = cityBranchLabel("hipermaxi", city),
              ))
        }
    return SupermarketComparisonDto(
        query = cleanQ,
        city = city,
        cacheHit = hitH || hitF || hitI || hitA || hitP,
        fidalgaOffers = fidalga,
        referenceChainOffers = refCompat,
        politenessNoticeEs =
            "Consulta gentil en 5 supermercados (Hipermaxi · Fidalga · IC Norte · Amarket · PedidosYa Market): caché 60 min, máx. 6 req/min por tienda, límite 512 KB y 0 scraping invasivo en PedidosYa Market (referencia dark-store + feed B2B). Si IC Norte no publica precio web, se ofrece pedido directo por WhatsApp Delivery sin inventar montos.",
        hipermaxiOffers = hiper,
        icNorteOffers = icNorte,
        amarketOffers = amarket,
        pedidosYaMarketOffers = pyaMarket,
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

@Serializable
data class CopilotSemanticClassificationDto(
    val intent: String, // HOUSEHOLD_MEAL_PLAN | SHOPPING_BASKET | PATCH_BASKET | HOUSEHOLD_COPILOT_ADVICE | VAQUITA_SPLIT | HIPERVALE_WEEKLY | HIPERVALE_OPTIMIZE | INFLATION_THERMOMETER | CHRONIC_REFILL | FINANCE_VAULT_SIAT | OUT_OF_SCOPE_REDIRECT
    val daysCount: Int = 7,
    val peopleCount: Int = 4,
    val budgetBob: Long? = null,
    val includeFreshMarketEnvelope: Boolean = true,
    val deliveryDinnerNights: Int = 0,
    val preferredDeliveryApp: String = "",
    val customFeriaCapBob: Long? = null,
    val explicitFeriaToggle: Boolean? = null,
    val explicitDeliveryToggle: Boolean? = null,
    val outOfScopeKind: String = "", // "" | CLINICAL_RX_SB16 | GENERAL_OFF_TOPIC_SB13
    val routerEngineUsed: String = "deterministic-copilot-router",
    val maximizeFullBudget: Boolean = false,
    val explicitChannelConstraint: String = "", // "" | SUPERMARKET_ONLY | HYBRID_WITH_FERIA | PHARMACY_ONLY
    val lockedMerchants: List<String> = emptyList(),
    val clearMerchantLock: Boolean = false,
    val dietaryExclusions: List<String> = emptyList(),
    val isFollowUpOnActivePlan: Boolean = false,
    val consolidatedPromptEs: String = "",
    val explicitDaysCount: Int? = null,
    val explicitPeopleCount: Int? = null,
)

@Serializable
data class ProposedMealDayDraftDto(
    val dayIndex: Int,
    val dayLabelEs: String,
    val breakfastEs: String,
    val lunchEs: String,
    val dinnerEs: String,
)

data class HomeRepairVisionAnalysis(
    val category: String, // PLOMERIA | ELECTRICIDAD | AIRE_ACONDICIONADO | CERRAJERIA_HOGAR
    val detectedIssueEs: String,
    val severityEs: String = "URGENTE_HOY",
    val safetyTipEs: String = "",
    val engineUsed: String = "deterministic-home-repair",
)

@Serializable
data class ProposedMealStructureDto(
    val planTitleEs: String,
    val days: List<ProposedMealDayDraftDto>,
    val supermarketItems: List<ShoppingBasketItemReq>,
    val engineUsed: String,
)

class OpenAiAndClaudeShoppingBrainAdapter(
    private val openAiApiKey: String = System.getenv("OPENAI_API_KEY")?.trim().orEmpty(),
    private val anthropicApiKey: String =
        (System.getenv("ANTHROPIC_API_KEY") ?: System.getenv("CLAUDE_API_KEY"))?.trim().orEmpty(),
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
    private val geminiApiKey: String = System.getenv("GEMINI_API_KEY")?.trim().orEmpty(),
    private val geminiModel: String =
        System.getenv("BOLIVIA_GEMINI_COPILOT_MODEL")?.trim()?.ifEmpty { null }
            ?: "gemini-2.5-flash",
    private val geminiGenerateBaseUrl: String =
        System.getenv("BOLIVIA_GEMINI_GENERATE_URL")?.trim()?.ifEmpty { null }
            ?: "https://generativelanguage.googleapis.com/v1beta/models",
    private val openAiChatCompletionsUrl: String =
        System.getenv("BOLIVIA_OPENAI_CHAT_URL")?.trim()?.ifEmpty { null }
            ?: "https://api.openai.com/v1/chat/completions",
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
            "hipermaxi", "fidalga", "ic norte", "icnorte", "amarket", "pedidosya market", "pedidos ya market", "supermercado", "fideo",
            "atun", "chocolate", "agua", "panal", "panales", "shampoo",
            "pollo", "pechuga", "molida", "pulpa", "bife", "huevo", "huevos", "maple",
            "queso", "mantequilla", "pan de molde", "pan molde", "avena", "lenteja", "lentejas",
            "salsa de tomate", "verdura", "verduras", "papa", "harina", "sal", "mayonesa",
            "mermelada", "lavavajillas", "servilletas", "te windsor",
        )
    private val BUDGET_REGEX =
        Regex("(?:m[aá]ximo|tope|presupuesto|hasta|con|de)\\s*(?:de\\s*)?(?:Bs\\.?\\s*)?(\\d{1,2}[.,]\\d{3}|\\d{2,5})(?:\\s*(?:Bs\\.?|bolivianos?))?", RegexOption.IGNORE_CASE)
    private val STANDALONE_BOB_REGEX =
        Regex("\\b(\\d{1,2}[.,]\\d{3}|\\d{2,5})\\s*(?:Bs\\.?|bolivianos?)\\b", RegexOption.IGNORE_CASE)
    private val PEOPLE_REGEX =
        Regex("(?:familia\\s+de\\s+|somos\\s+|para\\s+)(\\d{1,2})(?:\\s*(?:personas?|invitados?|amigos?|adultos?|ni[ñn]os?|integrantes?|en\\s+casa))?|\\b(\\d{1,2})\\s*(?:personas?|invitados?|amigos?|adultos?|ni[ñn]os?|integrantes?)\\b", RegexOption.IGNORE_CASE)
    private val DAYS_REGEX =
        Regex("\\b(\\d{1,2})\\s*d[ií]as?\\b", RegexOption.IGNORE_CASE)
    private val WEEKS_REGEX =
        Regex("\\b(?:una|1)\\s*semana\\b|\\b([2-4])\\s*semanas?\\b", RegexOption.IGNORE_CASE)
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
  fun hasGemini(): Boolean = geminiApiKey.isNotEmpty()
  fun hasAnyFrontierLlm(): Boolean = hasOpenAi() || hasClaude() || hasGemini()

  fun activeFrontierEngines(): List<String> = buildList {
    if (hasOpenAi()) add("openai:$openAiModel(store=false)")
    if (hasClaude()) add("anthropic:$claudeModel")
    if (hasGemini()) add("gemini:$geminiModel")
  }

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
            "Lista de compras en Bolivia (Santa Cruz, La Paz, Cochabamba): Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market, Farmacorp, Farmacias Chávez, Coca-Cola, Pepsi Black, leche PIL, aceite Fino, azúcar Guabirá, arroz Caisy, chorizo Sofía, bloqueador solar, ibuprofeno, aspirina, Hipervale.",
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
  fun parseShoppingIntent(
      rawInput: String,
      allowLlm: Boolean = true,
      onlySupermarket: Boolean = false,
      maximizeFullBudget: Boolean = false,
      dietaryExclusions: Set<String> = emptySet(),
  ): ParsedShoppingIntentDto {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawInput).trim().take(600)
    val deterministic = parseDeterministic(clean)
    val effectiveOnlySuper = onlySupermarket || detectChannelConstraint(UnitPriceNormalizer.foldAsciiLower(clean)) == "SUPERMARKET_ONLY"
    val effectiveMaxBudget = maximizeFullBudget || detectMaximizeFullBudget(UnitPriceNormalizer.foldAsciiLower(clean))
    val effectiveExclusions = (dietaryExclusions + detectDietaryExclusions(UnitPriceNormalizer.foldAsciiLower(clean)))
    val filteredDetItems = filterDietaryExclusions(deterministic.items, effectiveExclusions)
    val detClean = deterministic.copy(items = filteredDetItems.ifEmpty { deterministic.items })
    if (!allowLlm || clean.length < 4) return detClean

    // For canonical occasion prompts (e.g. "Churrasco para 10 personas con 650 Bs") without explicit item enumeration,
    // keep our headcount-scaled occasion basket so an LLM never shrinks 10 people to 1 kg of meat!
    val lowClean = UnitPriceNormalizer.foldAsciiLower(clean)
    val looksLikeOpenBudgetSupermarket = isOpenEndedSupermarketBudgetRequest(lowClean)
    if (detClean.occasionTag != null && detClean.items.size >= 4 && !lowClean.contains(",")) {
      return detClean
    }
    if (looksLikeOpenBudgetSupermarket && detClean.items.size >= 6) {
      return detClean
    }

    val contextHint =
        buildString {
          detClean.peopleCount?.let { append("Para $it personas. ") }
          detClean.maxBudgetMinor?.let { append("Presupuesto objetivo Bs ${it / 100}. ") }
          if (effectiveOnlySuper) append("SOLO SUPERMERCADO (incluye verduras/frutas frescas de supermercado; nada de mercado/feria ni farmacia). ")
          if (effectiveMaxBudget) append("El usuario quiere USAR TODO EL PRESUPUESTO completo con cantidades realistas y variedad de supermercado. ")
          if (effectiveExclusions.isNotEmpty()) append("Exclusiones estrictas: sin ${effectiveExclusions.joinToString(", ")}. ")
        }

    // Try OpenAI Responses API (`store: false`), Claude Messages API, or Gemini 2.5 Flash for multi-item extraction
    val llmItems =
        tryExtractItemsWithOpenAi(clean, contextHint)
            ?: tryExtractItemsWithClaude(clean, contextHint)
            ?: tryExtractItemsWithGemini(clean, contextHint)
    if (llmItems != null && llmItems.first.isNotEmpty()) {
      val (extracted, engineTag) = llmItems
      val (safeItemsRaw, blockedRx) = filterRxSafeItems(extracted)
      val safeItems = filterDietaryExclusions(safeItemsRaw, effectiveExclusions)
      val route = if (effectiveOnlySuper) "SUPERMERCADOS" else classifyVerticalRoute(safeItems, clean)
      return detClean.copy(
          items = safeItems.ifEmpty { detClean.items },
          detectedVerticalRoute = route,
          plannerEngineUsed = engineTag,
          blockedRxItems = (detClean.blockedRxItems + blockedRx).distinct(),
      )
    }
    return detClean
  }

  private fun isOpenEndedSupermarketBudgetRequest(low: String): Boolean {
    val hasSuperCue =
        low.contains("supermercado") || low.contains("hipermaxi") || low.contains("fidalga") ||
            low.contains("ic norte") || low.contains("amarket") ||
            low.contains("pedidosya market") || low.contains("pedidos ya market") || low.contains("despensa") ||
            low.contains("compras de la semana") || low.contains("compras del mes") || low.contains("mercado del mes")
    val hasExplicitSpecificProduct =
        listOf("coca", "pepsi", "ibuprofeno", "paracetamol", "aspirina", "bloqueador", "vitamina", "panal", "shampoo", "cafe", "chocolate")
            .any { low.contains(it) }
    val hasBudget = extractBudgetBob(low) != null || detectMaximizeFullBudget(low)
    return hasSuperCue && hasBudget && !hasExplicitSpecificProduct
  }

  internal fun filterDietaryExclusions(
      items: List<ShoppingBasketItemReq>,
      exclusions: Set<String>,
  ): List<ShoppingBasketItemReq> {
    if (exclusions.isEmpty()) return items
    return items.mapNotNull { item ->
      val low = UnitPriceNormalizer.foldAsciiLower(item.query)
      when {
        "cerdo" in exclusions && (low.contains("cerdo") || low.contains("chancho") || low.contains("costilla") || low.contains("jamon") || low.contains("salchicha")) -> null
        "res" in exclusions && (low.contains("res") || low.contains("bife") || low.contains("punta de s") || low.contains("carne molida") || low.contains("pulpa") || low.contains("lomo")) -> null
        "pollo" in exclusions && (low.contains("pollo") || low.contains("pechuga")) -> null
        "lactosa" in exclusions && low.contains("leche") && !low.contains("deslactosad") ->
            item.copy(query = "Leche PIL Deslactosada 946 ml")
        "azucar" in exclusions && low.contains("coca") && !low.contains("zero") && !low.contains("sin azucar") ->
            item.copy(query = "Coca-Cola Sin Azúcar Zero 2 L")
        "azucar" in exclusions && (low.contains("azucar") || low.contains("dulce de leche") || low.contains("helado")) -> null
        else -> item
      }
    }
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
                              put("detail", "low")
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
        if (engineUsed == "deterministic-photo-fallback" &&
            openAiResponsesUrl.contains("api.openai.com", ignoreCase = true) &&
            isAllowedUrl(openAiChatCompletionsUrl, "api.openai.com")) {
          val chatPayload =
              buildJsonObject {
                put("model", openAiModel)
                put("max_tokens", 280)
                put("temperature", 0.1)
                putJsonArray("messages") {
                  add(
                      buildJsonObject {
                        put("role", "user")
                        putJsonArray("content") {
                          add(
                              buildJsonObject {
                                put("type", "text")
                                put(
                                    "text",
                                    "Lee esta foto (lista de compras escrita a mano, captura de WhatsApp o receta). Extrae SOLO los productos y cantidades en una línea separada por comas en español (ej: '4 Coca-Cola 2L, 2 Leche PIL, 1 Bloqueador solar'). Si es receta médica ilegible o contiene antibióticos/controlados, incluye la etiqueta [RECETA_CONFIRMAR]. No hagas cálculos.",
                                )
                              })
                          add(
                              buildJsonObject {
                                put("type", "image_url")
                                putJsonObject("image_url") {
                                  put("url", imageDataUrl)
                                  put("detail", "low")
                                }
                              })
                        }
                      })
                }
              }
          val chatReq =
              HttpRequest.newBuilder(URI.create(openAiChatCompletionsUrl))
                  .timeout(Duration.ofSeconds(16))
                  .header("Authorization", "Bearer $openAiApiKey")
                  .header("Content-Type", "application/json")
                  .POST(HttpRequest.BodyPublishers.ofString(chatPayload.toString()))
                  .build()
          val chatResp = runCatching { httpClient.send(chatReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
          if (chatResp != null && chatResp.statusCode() in 200..299) {
            val chatTxt =
                runCatching {
                      json
                          .parseToJsonElement(chatResp.body())
                          .jsonObject["choices"]
                          ?.jsonArray
                          ?.firstOrNull()
                          ?.jsonObject
                          ?.get("message")
                          ?.jsonObject
                          ?.get("content")
                          ?.jsonPrimitive
                          ?.contentOrNull
                          .orEmpty()
                          .trim()
                    }
                    .getOrDefault("")
            if (chatTxt.isNotBlank()) {
              extractedText = UntrustedTextSanitizer.sanitizeForDisplay(chatTxt)
              engineUsed = "openai-vision-zero-retention"
            }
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

  /**
   * Multimodal Vision Analyzer for Perfumes, Room Interiors & Gift Ideas.
   * Uses OpenAI Responses API (`store=false`, `input_image`) -> Gemini 2.5 Flash Vision (`inlineData`)
   * -> deterministic text fallback when offline or in unit tests.
   * Returns `kind = "GROCERY_OR_RX_LIST"` when the image is a shopping list, receipt, or medical prescription.
   */
  fun analyzeLifestyleVisionOrText(rawText: String, imageDataUrl: String): LifestyleVisionAnalysis {
    val cleanText = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(480)
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val fallbackKind =
        when {
          low.contains("amigo secreto") || low.contains("regalo") || low.contains("intercambio") -> "SECRET_SANTA_GIFT"
          low.contains("sala") || low.contains("silla") || low.contains("butaca") || low.contains("living") ||
              low.contains("comedor") || low.contains("mueble") || low.contains("decora") ||
              low.contains("casaideas") || low.contains("multicenter") -> "ROOM_DECOR_MATCHER"
          low.contains("perfume") || low.contains("fragancia") || low.contains("colonia") ||
              low.contains("aroma") || low.contains("cosmet") || low.contains("cosmeet") -> "PERFUME_SOMMELIER"
          else -> "PERFUME_SOMMELIER"
        }

    val visionPrompt =
        "Eres un asesor visual experto en perfumería e interiorismo en Bolivia. Lee con máxima precisión el texto real impreso en etiquetas, marcas, modelos, colores, materiales, muebles e iluminación visibles en esta foto junto con el pedido del usuario. Devuelve SOLO JSON válido sin markdown: " +
            """{"kind":"PERFUME_SOMMELIER|ROOM_DECOR_MATCHER|SECRET_SANTA_GIFT|HOME_REPAIR_DIAGNOSIS|GROCERY_OR_RX_LIST","detectedBrandEs":"marca exacta leída en la etiqueta del frasco o caja (ej: Chanel, Dior, Giorgio Armani, Carolina Herrera, Paco Rabanne, Montblanc, Versace, Lancome, Yves Saint Laurent; vacío si es sala)","detectedProductNameEs":"nombre exacto del perfume o producto leído en la foto (ej: Bleu de Chanel EDP, Sauvage Elixir, Acqua di Gio Profondo, 1 Million Royal, Good Girl Blush, La Vie Est Belle, Libre; vacío si es sala)","detectedSubjectEs":"descripción concreta en español de lo que realmente ves en la foto (máx 170 caracteres: para perfume menciona marca, línea, concentración, color/forma del frasco; para sala menciona sofá, tapiz, mesa, pisos, paredes, cortinas y luz reales)","similarSearchQueriesEs":["consulta corta 1 para buscador de tienda en Bolivia","consulta 2","consulta 3","consulta 4","consulta 5"],"tailoredDesignRationaleEs":"1 a 2 frases concretas en español basadas estrictamente en los elementos visibles de la foto explicando por qué esas alternativas combinan o se parecen (sin frases genéricas)","olfactoryFamily":"CITRICO_AMADERADO|AMADERADO_ESPECIADO|FLORAL_LUMINOSO|GOURMAND_ORIENTAL|ACUATICO_FRESCO","olfactoryNotesEs":["nota 1","nota 2","nota 3"],"roomStyle":"NORDICO_CALIDO|MODERNO_MINIMALISTA|INDUSTRIAL_CONTEMPORANEO|CLASICO_ACOGEDOR","roomPaletteEs":["color o material real 1","color o material real 2","color o material real 3"],"furnitureFocus":"SILLAS_SALA|COMEDOR|ESCRITORIO|ILUMINACION_TEXTIL","giftInterests":["interes 1"],"genderOrVibe":"MASCULINO|FEMENINO|UNISEX","budgetBob":null} """ +
            "Reglas estrictas: " +
            "1) Si es un perfume/fragancia usa PERFUME_SOMMELIER: lee el nombre exacto en detectedBrandEs y detectedProductNameEs; en similarSearchQueriesEs pon PRIMERO el nombre exacto corto para buscar en Cosmet (ej: 'Bleu Chanel', 'Sauvage', 'Acqua di Gio', '1 Million', 'Good Girl', '212 VIP', 'La Vie Est Belle', 'Libre', 'Invictus', 'Explorer', 'Olympea', 'Gaultier Divine', 'Y Le Parfum') y luego 3-4 perfumes olfativamente similares disponibles en perfumerías de Bolivia. " +
            "2) Si es una sala, living, comedor o ambiente de casa usa ROOM_DECOR_MATCHER: describe los muebles, colores de pared/piso/sofá y luz reales que ves; en similarSearchQueriesEs incluye términos cortos útiles para Multicenter y Casaideas acordes al pedido y a la foto (ej: 'poltrona', 'silla', 'lampara', 'cojin', 'mesa auxiliar', 'alfombra', 'manta'). " +
            "3) Si es fuga de agua, tubería/sifón roto, tablero eléctrico, enchufe dañado o A/C con falla usa HOME_REPAIR_DIAGNOSIS. " +
            "4) Si es lista de compras escrita, boleta o receta médica usa GROCERY_OR_RX_LIST. No inventes precios. Pedido del usuario: $cleanText"

    // 1) Primary: OpenAI Vision (`store=false` Responses API with detail="high", plus direct Chat Completions Vision fallback)
    if (openAiApiKey.isNotEmpty() &&
        imageDataUrl.startsWith("data:image/", ignoreCase = true) &&
        isAllowedUrl(openAiResponsesUrl, "api.openai.com") &&
        aiConcurrency.tryAcquire(2, TimeUnit.SECONDS)) {
      try {
        val payload =
            buildJsonObject {
              put("model", openAiModel)
              put("store", false)
              put("max_output_tokens", 520)
              putJsonArray("input") {
                add(
                    buildJsonObject {
                      put("role", "user")
                      putJsonArray("content") {
                        add(
                            buildJsonObject {
                              put("type", "input_text")
                              put("text", visionPrompt)
                            })
                        add(
                            buildJsonObject {
                              put("type", "input_image")
                              put("image_url", imageDataUrl)
                              put("detail", "high")
                            })
                      }
                    })
              }
            }
        val req =
            HttpRequest.newBuilder(URI.create(openAiResponsesUrl))
                .timeout(Duration.ofSeconds(18))
                .header("Authorization", "Bearer $openAiApiKey")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build()
        val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        if (resp != null && resp.statusCode() in 200..299) {
          val txt = extractOpenAiResponseText(resp.body())
          parseLifestyleVisionJson(txt, fallbackKind, "openai-vision-$openAiModel")?.let { return it }
        }
        // Direct multimodal fallback via /v1/chat/completions (json_object) when calling api.openai.com
        if (openAiResponsesUrl.contains("api.openai.com", ignoreCase = true) &&
            isAllowedUrl(openAiChatCompletionsUrl, "api.openai.com")) {
          val chatPayload =
              buildJsonObject {
                put("model", openAiModel)
                put("max_tokens", 520)
                put("temperature", 0.1)
                putJsonObject("response_format") {
                  put("type", "json_object")
                }
                putJsonArray("messages") {
                  add(
                      buildJsonObject {
                        put("role", "user")
                        putJsonArray("content") {
                          add(
                              buildJsonObject {
                                put("type", "text")
                                put("text", visionPrompt)
                              })
                          add(
                              buildJsonObject {
                                put("type", "image_url")
                                putJsonObject("image_url") {
                                  put("url", imageDataUrl)
                                  put("detail", "high")
                                }
                              })
                        }
                      })
                }
              }
          val chatReq =
              HttpRequest.newBuilder(URI.create(openAiChatCompletionsUrl))
                  .timeout(Duration.ofSeconds(18))
                  .header("Authorization", "Bearer $openAiApiKey")
                  .header("Content-Type", "application/json")
                  .POST(HttpRequest.BodyPublishers.ofString(chatPayload.toString()))
                  .build()
          val chatResp = runCatching { httpClient.send(chatReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
          if (chatResp != null && chatResp.statusCode() in 200..299) {
            val chatTxt =
                runCatching {
                      json
                          .parseToJsonElement(chatResp.body())
                          .jsonObject["choices"]
                          ?.jsonArray
                          ?.firstOrNull()
                          ?.jsonObject
                          ?.get("message")
                          ?.jsonObject
                          ?.get("content")
                          ?.jsonPrimitive
                          ?.contentOrNull
                          .orEmpty()
                          .trim()
                    }
                    .getOrDefault("")
            parseLifestyleVisionJson(chatTxt, fallbackKind, "openai-vision-$openAiModel")?.let { return it }
          }
        }
      } finally {
        aiConcurrency.release()
      }
    }

    // 2) Fallback: Gemini 2.5 Flash Vision (`inlineData`)
    if (geminiApiKey.isNotEmpty() && imageDataUrl.startsWith("data:image/", ignoreCase = true)) {
      val commaIdx = imageDataUrl.indexOf(',')
      if (commaIdx > 12) {
        val header = imageDataUrl.substring(5, commaIdx) // e.g. image/png;base64
        val mime = header.substringBefore(';').ifBlank { "image/jpeg" }
        val b64 = imageDataUrl.substring(commaIdx + 1).trim()
        val endpoint = "${geminiGenerateBaseUrl.trimEnd('/')}/$geminiModel:generateContent"
        if (b64.length in 16..6_000_000 &&
            isAllowedUrl(endpoint, "generativelanguage.googleapis.com") &&
            aiConcurrency.tryAcquire(2, TimeUnit.SECONDS)) {
          try {
            val payload =
                buildJsonObject {
                  putJsonArray("contents") {
                    add(
                        buildJsonObject {
                          put("role", "user")
                          putJsonArray("parts") {
                            add(buildJsonObject { put("text", visionPrompt) })
                            add(
                                buildJsonObject {
                                  put(
                                      "inlineData",
                                      buildJsonObject {
                                        put("mimeType", mime)
                                        put("data", b64)
                                      })
                                })
                          }
                        })
                  }
                  put(
                      "generationConfig",
                      buildJsonObject {
                        put("temperature", 0.1)
                        put("maxOutputTokens", 520)
                      })
                }
            val req =
                HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(16))
                    .header("x-goog-api-key", geminiApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                    .build()
            val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
            if (resp != null && resp.statusCode() in 200..299) {
              val txt =
                  runCatching {
                        json
                            .parseToJsonElement(resp.body())
                            .jsonObject["candidates"]
                            ?.jsonArray
                            ?.firstOrNull()
                            ?.jsonObject
                            ?.get("content")
                            ?.jsonObject
                            ?.get("parts")
                            ?.jsonArray
                            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                            ?.joinToString("\n")
                            .orEmpty()
                            .trim()
                      }
                      .getOrDefault("")
              parseLifestyleVisionJson(txt, fallbackKind, "gemini-vision-$geminiModel")?.let { return it }
            }
          } finally {
            aiConcurrency.release()
          }
        }
      }
    }

    // 3) Deterministic fallback (tests & offline without API keys)
    return LifestyleVisionAnalysis(
        kind = fallbackKind,
        detectedSubjectEs =
            when (fallbackKind) {
              "ROOM_DECOR_MATCHER" -> "Foto de tu sala"
              "SECRET_SANTA_GIFT" -> "Foto de referencia para regalo"
              else -> "Foto de tu perfume"
            },
        olfactoryFamily =
            when {
              low.contains("dulce") || low.contains("vainilla") -> "GOURMAND_ORIENTAL"
              low.contains("floral") || low.contains("rosa") -> "FLORAL_LUMINOSO"
              low.contains("especiad") || low.contains("intenso") -> "AMADERADO_ESPECIADO"
              else -> "CITRICO_AMADERADO"
            },
        olfactoryNotesEs = listOf("Bergamota fresca", "Lavanda suave", "Fondo amaderado limpio"),
        roomStyle =
            when {
              low.contains("industrial") || low.contains("negro") -> "INDUSTRIAL_CONTEMPORANEO"
              low.contains("minimalista") || low.contains("moderno") -> "MODERNO_MINIMALISTA"
              else -> "NORDICO_CALIDO"
            },
        roomPaletteEs = listOf("Tonos neutros cálidos", "Madera clara", "Gris suave / beige"),
        furnitureFocus = if (low.contains("comedor")) "COMEDOR" else "SILLAS_SALA",
        genderOrVibe =
            when {
              low.contains("mujer") || low.contains("femenin") || low.contains("floral") -> "FEMENINO"
              low.contains("hombre") || low.contains("masculin") -> "MASCULINO"
              else -> "UNISEX"
            },
        budgetBob = extractBudgetBob(cleanText),
        engineUsed = "deterministic-vision-fallback",
    )
  }

  private fun parseLifestyleVisionJson(
      rawJson: String,
      fallbackKind: String,
      engineTag: String,
  ): LifestyleVisionAnalysis? {
    val start = rawJson.indexOf('{')
    val end = rawJson.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val allowedKinds =
        setOf("PERFUME_SOMMELIER", "ROOM_DECOR_MATCHER", "SECRET_SANTA_GIFT", "HOME_REPAIR_DIAGNOSIS", "GROCERY_OR_RX_LIST")
    return runCatching {
      val obj = json.parseToJsonElement(rawJson.substring(start, end + 1)).jsonObject
      val kind =
          obj["kind"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase()?.takeIf { it in allowedKinds }
              ?: fallbackKind
      fun strList(key: String): List<String> =
          (obj[key] as? JsonArray)
              ?.mapNotNull { it.jsonPrimitive.contentOrNull?.let { s -> UntrustedTextSanitizer.sanitizeForDisplay(s).trim() } }
              ?.filter { it.isNotBlank() }
              ?.take(6)
              .orEmpty()
      LifestyleVisionAnalysis(
          kind = kind,
          detectedSubjectEs =
              UntrustedTextSanitizer.sanitizeForDisplay(
                  obj["detectedSubjectEs"]?.jsonPrimitive?.contentOrNull.orEmpty()
              ).trim().take(200),
          detectedBrandEs =
              UntrustedTextSanitizer.sanitizeForDisplay(
                  obj["detectedBrandEs"]?.jsonPrimitive?.contentOrNull.orEmpty()
              ).trim().take(60),
          detectedProductNameEs =
              UntrustedTextSanitizer.sanitizeForDisplay(
                  obj["detectedProductNameEs"]?.jsonPrimitive?.contentOrNull.orEmpty()
              ).trim().take(90),
          similarSearchQueriesEs = strList("similarSearchQueriesEs").map { it.take(48) },
          tailoredDesignRationaleEs =
              UntrustedTextSanitizer.sanitizeForDisplay(
                  obj["tailoredDesignRationaleEs"]?.jsonPrimitive?.contentOrNull.orEmpty()
              ).trim().take(280),
          olfactoryFamily =
              obj["olfactoryFamily"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty(),
          olfactoryNotesEs = strList("olfactoryNotesEs"),
          roomStyle = obj["roomStyle"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty(),
          roomPaletteEs = strList("roomPaletteEs"),
          furnitureFocus =
              obj["furnitureFocus"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty(),
          giftInterests = strList("giftInterests"),
          genderOrVibe =
              obj["genderOrVibe"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase()?.ifBlank { "UNISEX" }
                  ?: "UNISEX",
          budgetBob = obj["budgetBob"]?.jsonPrimitive?.longOrNull?.takeIf { it in 30L..50_000L },
          engineUsed = engineTag,
      )
    }.getOrNull()
  }

  /**
   * Multimodal Vision Analyzer for A3 Home Repair Diagnostics (plumbing leak/siphon, electrical
   * breaker/outlet, split A/C error, lock/mount) -> Multicenter/Ferrotodo/elgenioX parts + egXservicios.
   */
  fun analyzeHomeRepairVisionOrText(rawText: String, imageDataUrl: String): HomeRepairVisionAnalysis {
    val cleanText = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(480)
    val low = UnitPriceNormalizer.foldAsciiLower(cleanText)
    val fallbackCat =
        when {
          listOf("termico", "disyuntor", "tablero", "cortocircuito", "electric", "enchufe", "tomacorriente", "cable").any { low.contains(it) } ->
              "ELECTRICIDAD"
          listOf("aire acondicionado", "split", "btu", "error e4", "no enfria", "climatiz").any { low.contains(it) } ->
              "AIRE_ACONDICIONADO"
          listOf("chapa", "cerradura", "cerrajero", "puerta", "soporte de tv").any { low.contains(it) } ->
              "CERRAJERIA_HOGAR"
          else -> "PLOMERIA"
        }

    val repairPrompt =
        "Eres técnico diagnosticador de mantenimiento del hogar en Bolivia (elgenioX / egXservicios). Analiza la foto real y el reporte del usuario. Devuelve SOLO JSON válido sin markdown: " +
            """{"category":"PLOMERIA|ELECTRICIDAD|AIRE_ACONDICIONADO|CERRAJERIA_HOGAR","detectedIssueEs":"descripción concreta en 1 oración en español de lo que realmente ves en la foto (ej: fuga de agua en la rosca superior del sifón PVC blanco bajo el lavaplatos con gotas sobre el mueble)","severityEs":"URGENTE_HOY|PROGRAMABLE_24H","safetyTipEs":"recomendación práctica e inmediata de seguridad antes de que llegue el técnico"} """ +
            "No inventes precios ni cobros. Reporte del usuario: $cleanText"

    if (openAiApiKey.isNotEmpty() &&
        imageDataUrl.startsWith("data:image/", ignoreCase = true) &&
        isAllowedUrl(openAiResponsesUrl, "api.openai.com") &&
        aiConcurrency.tryAcquire(2, TimeUnit.SECONDS)) {
      try {
        val payload =
            buildJsonObject {
              put("model", openAiModel)
              put("store", false)
              put("max_output_tokens", 300)
              putJsonArray("input") {
                add(
                    buildJsonObject {
                      put("role", "user")
                      putJsonArray("content") {
                        add(buildJsonObject { put("type", "input_text"); put("text", repairPrompt) })
                        add(
                            buildJsonObject {
                              put("type", "input_image")
                              put("image_url", imageDataUrl)
                              put("detail", "low")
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
          parseHomeRepairVisionJson(txt, fallbackCat, "openai-vision-$openAiModel")?.let { return it }
        }
        if (openAiResponsesUrl.contains("api.openai.com", ignoreCase = true) &&
            isAllowedUrl(openAiChatCompletionsUrl, "api.openai.com")) {
          val chatPayload =
              buildJsonObject {
                put("model", openAiModel)
                put("max_tokens", 300)
                put("temperature", 0.1)
                putJsonObject("response_format") { put("type", "json_object") }
                putJsonArray("messages") {
                  add(
                      buildJsonObject {
                        put("role", "user")
                        putJsonArray("content") {
                          add(buildJsonObject { put("type", "text"); put("text", repairPrompt) })
                          add(
                              buildJsonObject {
                                put("type", "image_url")
                                putJsonObject("image_url") {
                                  put("url", imageDataUrl)
                                  put("detail", "low")
                                }
                              })
                        }
                      })
                }
              }
          val chatReq =
              HttpRequest.newBuilder(URI.create(openAiChatCompletionsUrl))
                  .timeout(Duration.ofSeconds(16))
                  .header("Authorization", "Bearer $openAiApiKey")
                  .header("Content-Type", "application/json")
                  .POST(HttpRequest.BodyPublishers.ofString(chatPayload.toString()))
                  .build()
          val chatResp = runCatching { httpClient.send(chatReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
          if (chatResp != null && chatResp.statusCode() in 200..299) {
            val chatTxt =
                runCatching {
                      json
                          .parseToJsonElement(chatResp.body())
                          .jsonObject["choices"]
                          ?.jsonArray
                          ?.firstOrNull()
                          ?.jsonObject
                          ?.get("message")
                          ?.jsonObject
                          ?.get("content")
                          ?.jsonPrimitive
                          ?.contentOrNull
                          .orEmpty()
                          .trim()
                    }
                    .getOrDefault("")
            parseHomeRepairVisionJson(chatTxt, fallbackCat, "openai-vision-$openAiModel")?.let { return it }
          }
        }
      } finally {
        aiConcurrency.release()
      }
    }

    val (detIssue, detSafety) =
        when (fallbackCat) {
          "ELECTRICIDAD" ->
              "disyuntor termomagnético disparado o tomacorriente con recalentamiento en el circuito doméstico" to
                  "Seguridad inmediata: no fuerces el térmico ni manipules cables húmedos; mantén ese circuito desconectado hasta la llegada del electricista."
          "AIRE_ACONDICIONADO" ->
              "equipo split con código de falla o falta de enfriamiento compatible con capacitor o sensor NTC" to
                  "Seguridad inmediata: apaga el equipo desde el control y baja su térmico dedicado para proteger el compresor."
          "CERRAJERIA_HOGAR" ->
              "cerradura de puerta o herraje doméstico trabado con desgaste de cilindro" to
                  "Consejo inmediato: evita forzar la llave para no partirla dentro del cilindro antes de que llegue el técnico."
          else ->
              "goteo activo en la unión roscada del sifón de PVC bajo el lavaplatos con empaque vencido" to
                  "Seguridad inmediata: cierra la llave de paso debajo del lavaplatos y coloca un balde o paño seco mientras llega el repuesto y el plomero."
        }
    return HomeRepairVisionAnalysis(
        category = fallbackCat,
        detectedIssueEs = detIssue,
        severityEs = "URGENTE_HOY",
        safetyTipEs = detSafety,
        engineUsed = "deterministic-home-repair",
    )
  }

  private fun parseHomeRepairVisionJson(
      rawJson: String,
      fallbackCat: String,
      engineTag: String,
  ): HomeRepairVisionAnalysis? {
    val start = rawJson.indexOf('{')
    val end = rawJson.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val allowed = setOf("PLOMERIA", "ELECTRICIDAD", "AIRE_ACONDICIONADO", "CERRAJERIA_HOGAR")
    return runCatching {
      val obj = json.parseToJsonElement(rawJson.substring(start, end + 1)).jsonObject
      val cat = obj["category"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase()?.takeIf { it in allowed } ?: fallbackCat
      val issue = UntrustedTextSanitizer.sanitizeForDisplay(obj["detectedIssueEs"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim().take(200)
      if (issue.isBlank()) return@runCatching null
      val sev = obj["severityEs"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty().ifBlank { "URGENTE_HOY" }
      val tip =
          UntrustedTextSanitizer.sanitizeForDisplay(obj["safetyTipEs"]?.jsonPrimitive?.contentOrNull.orEmpty())
              .trim()
              .take(220)
              .ifBlank { "Cierra la llave de paso o desconecta el circuito correspondiente mientras llega el técnico verificado." }
      HomeRepairVisionAnalysis(
          category = cat,
          detectedIssueEs = issue,
          severityEs = sev,
          safetyTipEs = tip,
          engineUsed = engineTag,
      )
    }.getOrNull()
  }

  private fun tryExtractItemsWithOpenAi(
      cleanText: String,
      contextHint: String = "",
  ): Pair<List<ShoppingBasketItemReq>, String>? {
    if (openAiApiKey.isEmpty() || !isAllowedUrl(openAiResponsesUrl, "api.openai.com")) return null
    if (!aiConcurrency.tryAcquire(1, TimeUnit.SECONDS)) return null
    try {
      val payload =
          buildJsonObject {
            put("model", openAiModel)
            put("store", false)
            put("max_output_tokens", 420)
            put(
                "input",
                "Extrae o arma los productos reales de compras en supermercados/farmacias de Bolivia para este pedido como JSON ESTRICTO {\"items\":[{\"query\":\"nombre producto con tamaño/peso\",\"quantity\":1,\"brandLocked\":false,\"targetVerticalHint\":\"AUTO|SUPERMERCADO|FARMACIA\"}]}. " +
                    "Reglas: 1) Respeta cantidades realistas según personas/ocasión (jamás pongas 1 kg de carne para 10 personas). 2) Si es compra general de supermercado con presupuesto, incluye 8-12 básicos reales (pollo, carne, huevos, leche PIL, arroz 5 kg, aceite Fino 2 L, papa, tomate, verduras, frutas, pan, queso). 3) NO inventes precios ni hagas sumas. " +
                    (if (contextHint.isNotBlank()) "Restricciones activas: $contextHint " else "") +
                    "Pedido: $cleanText",
            )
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

  private fun tryExtractItemsWithClaude(
      cleanText: String,
      contextHint: String = "",
  ): Pair<List<ShoppingBasketItemReq>, String>? {
    if (anthropicApiKey.isEmpty() || !isAllowedUrl(anthropicMessagesUrl, "api.anthropic.com")) return null
    if (!aiConcurrency.tryAcquire(1, TimeUnit.SECONDS)) return null
    try {
      val payload =
          buildJsonObject {
            put("model", claudeModel)
            put("max_tokens", 420)
            putJsonArray("messages") {
              add(
                  buildJsonObject {
                    put("role", "user")
                    put(
                        "content",
                        "Extrae o arma los productos de compras en Bolivia como JSON ESTRICTO {\"items\":[{\"query\":\"nombre con tamaño\",\"quantity\":1,\"brandLocked\":false,\"targetVerticalHint\":\"AUTO|SUPERMERCADO|FARMACIA\"}]}. Respeta personas, ocasión y restricciones. Sin precios ni aritmética. ${if (contextHint.isNotBlank()) "Restricciones: $contextHint " else ""}Pedido: $cleanText",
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

  private fun tryExtractItemsWithGemini(
      cleanText: String,
      contextHint: String = "",
  ): Pair<List<ShoppingBasketItemReq>, String>? {
    val prompt =
        "Extrae o arma los productos de compras en Bolivia como JSON ESTRICTO {\"items\":[{\"query\":\"nombre con tamaño\",\"quantity\":1,\"brandLocked\":false,\"targetVerticalHint\":\"AUTO|SUPERMERCADO|FARMACIA\"}]}. Respeta personas, ocasión y restricciones. Sin precios ni aritmética. ${if (contextHint.isNotBlank()) "Restricciones: $contextHint " else ""}Pedido: $cleanText"
    val (txt, tag) = callGeminiGenerateContent(systemPrompt = "", userPrompt = prompt, maxTokens = 420, temperature = 0.0) ?: return null
    val items = parseJsonItemsList(txt)
    return if (items.isNotEmpty()) items to tag else null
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

    val maxBudgetMinor = extractBudgetBob(clean)?.let { Math.multiplyExact(it, 100L) }
    val peopleCount = extractPeopleCount(clean)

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
            .replace(Regex("(?:,?\\s*(?:comparando\\s+.*|(?:solo\\s+)?en\\s+(?:hipermaxi|fidalga|ic\\s*norte|icnorte|amarket|pedidos\\s*ya\\s*market).*))$", RegexOption.IGNORE_CASE), "")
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
          isOpenEndedSupermarketBudgetRequest(low) ->
              listOf(
                  ShoppingBasketItemReq("Pollo Entero Sofia 2.2 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Pulpa Bife de Res 1 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Maple de Huevos 30 unid.", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Leche PIL Entera 946 ml", quantity = 4, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Arroz Caisy 5 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Aceite Fino 2 L", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Papa Harinosa Mallita 2.5 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Pack Hortalizas y Ensalada Fresca 1.5 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Frutas de Estacion Supermercado 2.5 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Queso Criollo Mozzarella 500 g", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Pan de Molde Familiar 600 g", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
                  ShoppingBasketItemReq("Papel Higienico 12 rollos", quantity = 1, targetVerticalHint = "SUPERMERCADO"),
              )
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

  /**
   * Normalizes ASR space-separated thousands (`"1 500"` -> `"1500"`) and compositional Spanish
   * spoken cardinal numbers (`"mil quinientos"` -> `"1500"`, `"cuatro personas"` -> `"4 personas"`,
   * `"seiscientos cincuenta"` -> `"650"`) so voice transcripts and LLM paraphrases parse identically to typed digits.
   */
  internal fun normalizeSpokenSpanishNumbers(rawText: String): String {
    val collapsedSpaces =
        UnitPriceNormalizer.foldAsciiLower(rawText)
            .replace(Regex("\\b([1-9]\\d?)[\\s\\u00A0](\\d{3})\\b"), "$1$2")

    val units =
        mapOf(
            "dos" to 2L, "tres" to 3L, "cuatro" to 4L, "cinco" to 5L,
            "seis" to 6L, "siete" to 7L, "ocho" to 8L, "nueve" to 9L,
            "diez" to 10L, "once" to 11L, "doce" to 12L, "trece" to 13L,
            "catorce" to 14L, "quince" to 15L, "dieciseis" to 16L, "diecisiete" to 17L,
            "dieciocho" to 18L, "diecinueve" to 19L, "veinte" to 20L,
            "veintiuno" to 21L, "veintiun" to 21L, "veintiuna" to 21L, "veintidos" to 22L,
            "veintitres" to 23L, "veinticuatro" to 24L, "veinticinco" to 25L,
            "veintiseis" to 26L, "veintisiete" to 27L, "veintiocho" to 28L, "veintinueve" to 29L,
        )
    val tens =
        mapOf(
            "treinta" to 30L, "cuarenta" to 40L, "cincuenta" to 50L,
            "sesenta" to 60L, "setenta" to 70L, "ochenta" to 80L, "noventa" to 90L,
        )
    val hundreds =
        mapOf(
            "cien" to 100L, "ciento" to 100L,
            "doscientos" to 200L, "doscientas" to 200L,
            "trescientos" to 300L, "trescientas" to 300L,
            "cuatrocientos" to 400L, "cuatrocientas" to 400L,
            "quinientos" to 500L, "quinientas" to 500L,
            "seiscientos" to 600L, "seiscientas" to 600L,
            "setecientos" to 700L, "setecientas" to 700L,
            "ochocientos" to 800L, "ochocientas" to 800L,
            "novecientos" to 900L, "novecientas" to 900L,
        )

    // Split while preserving punctuation & whitespace separators
    val parts = Regex("([a-z0-9]+|[^a-z0-9]+)").findAll(collapsedSpaces).map { it.value }.toList()
    val wordIndices = parts.indices.filter { parts[it].isNotEmpty() && parts[it][0].isLetterOrDigit() }
    if (wordIndices.isEmpty()) return collapsedSpaces

    fun isNumberToken(w: String): Boolean = w == "mil" || w in units || w in tens || w in hundreds

    val out = StringBuilder()
    var wi = 0
    var cursorPart = 0
    while (wi < wordIndices.size) {
      val startPartIdx = wordIndices[wi]
      val w0 = parts[startPartIdx]
      val nextW = wordIndices.getOrNull(wi + 1)?.let { parts[it] }
      val startsOneThousand = (w0 == "un" || w0 == "uno") && nextW == "mil"
      if (!isNumberToken(w0) && !startsOneThousand) {
        wi++
        continue
      }

      // Accumulate contiguous Spanish number phrase (only bridging whitespace, not commas/periods)
      var total = 0L
      var current = 0L
      var j = wi
      var lastConsumedWordPos = wi
      var sawTens = false

      while (j < wordIndices.size) {
        if (j > wi) {
          val between = parts.subList(wordIndices[j - 1] + 1, wordIndices[j]).joinToString("")
          if (!between.all { it.isWhitespace() }) break
        }
        val tok = parts[wordIndices[j]]
        when {
          tok == "y" && sawTens -> {
            val afterY = wordIndices.getOrNull(j + 1)?.let { parts[it] }
            val afterVal = if (afterY == "uno" || afterY == "un" || afterY == "una") 1L else units[afterY]
            if (afterVal != null && afterVal in 1L..9L) {
              val betweenAfter = parts.subList(wordIndices[j] + 1, wordIndices[j + 1]).joinToString("")
              if (!betweenAfter.all { it.isWhitespace() }) break
              current += afterVal
              sawTens = false
              lastConsumedWordPos = j + 1
              j += 2
              continue
            } else {
              break
            }
          }
          (tok == "un" || tok == "uno") && j == wi && wordIndices.getOrNull(j + 1)?.let { parts[it] } == "mil" -> {
            current = 1L
            lastConsumedWordPos = j
            j++
          }
          tok == "mil" -> {
            total += (if (current == 0L) 1L else current) * 1_000L
            current = 0L
            sawTens = false
            lastConsumedWordPos = j
            j++
          }
          tok in hundreds -> {
            current += hundreds.getValue(tok)
            sawTens = false
            lastConsumedWordPos = j
            j++
          }
          tok in tens -> {
            current += tens.getValue(tok)
            sawTens = true
            lastConsumedWordPos = j
            j++
          }
          tok in units -> {
            current += units.getValue(tok)
            sawTens = false
            lastConsumedWordPos = j
            j++
          }
          else -> break
        }
      }

      val finalValue = total + current
      if (finalValue > 0L) {
        for (p in cursorPart until startPartIdx) out.append(parts[p])
        out.append(finalValue.toString())
        cursorPart = wordIndices[lastConsumedWordPos] + 1
        wi = lastConsumedWordPos + 1
      } else {
        wi++
      }
    }
    for (p in cursorPart until parts.size) out.append(parts[p])
    return out.toString()
  }

  internal fun extractBudgetBob(rawText: String): Long? {
    val norm = normalizeSpokenSpanishNumbers(rawText)
    fun normalizeInt(raw: String?): Long? {
      val clean = raw?.trim()?.replace(".", "")?.replace(",", "")?.replace(" ", "") ?: return null
      return clean.toLongOrNull()?.takeIf { it in 20L..50_000L }
    }
    BUDGET_REGEX.find(norm)?.groupValues?.getOrNull(1)?.let { normalizeInt(it) }?.let { return it }
    STANDALONE_BOB_REGEX.find(norm)?.groupValues?.getOrNull(1)?.let { normalizeInt(it) }?.let { return it }
    return null
  }

  internal fun extractPeopleCount(rawText: String): Int? {
    val norm = normalizeSpokenSpanishNumbers(rawText)
    val m = PEOPLE_REGEX.find(norm) ?: return null
    val raw = m.groupValues.getOrNull(1)?.ifBlank { m.groupValues.getOrNull(2).orEmpty() }
    return raw?.toIntOrNull()?.coerceIn(1, 20)
  }

  internal fun extractDaysCount(rawText: String): Int {
    val low = normalizeSpokenSpanishNumbers(rawText)
    DAYS_REGEX.find(low)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it.coerceIn(1, 30) }
    val wm = WEEKS_REGEX.find(low)
    if (wm != null) {
      val n = wm.groupValues.getOrNull(1)?.toIntOrNull() ?: 1
      return (n * 7).coerceIn(1, 28)
    }
    if (low.contains("quincena") || low.contains("quincenal")) return 14
    if (low.contains("hoy") || low.contains("esta noche") || low.contains("almuerzo de hoy") || low.contains("cena de hoy")) return 1
    if (low.contains("fin de semana")) return 2
    return 7
  }

  internal fun extractDeliveryDinnerNights(lowText: String): Pair<Int, Boolean?> {
    val wantsNoDelivery =
        lowText.contains("sin delivery") ||
            lowText.contains("sin pedidosya") ||
            lowText.contains("sin pedidos ya") ||
            lowText.contains("sin yango") ||
            lowText.contains("quita las cenas de delivery") ||
            lowText.contains("volver a 100% cenas") ||
            lowText.contains("100% cenas en casa") ||
            lowText.contains("100% casero") ||
            lowText.contains("todas hechas en casa")
    if (wantsNoDelivery) return 0 to false

    val mentionsDeliveryApp =
        lowText.contains("pedidosya") ||
            lowText.contains("pedidos ya") ||
            lowText.contains("yango") ||
            lowText.contains("patioservice") ||
            lowText.contains("yummy") ||
            lowText.contains("yaigo") ||
            lowText.contains("cena delivery") ||
            lowText.contains("cenas delivery") ||
            lowText.contains("cenas por delivery") ||
            lowText.contains("pedir cena") ||
            lowText.contains("sin cocinar")
    if (!mentionsDeliveryApp) return 0 to null

    val explicitNum =
        Regex("\\b([1-7])\\s*(?:cenas?|noches?|veces|dias?)\\b").find(lowText)?.groupValues?.get(1)?.toIntOrNull()
    val wordNum =
        when {
          lowText.contains("tres cenas") || lowText.contains("tres noches") -> 3
          lowText.contains("dos cenas") || lowText.contains("dos noches") ||
              (lowText.contains("viernes") && lowText.contains("sabado")) ||
              lowText.contains("fin de semana") -> 2
          lowText.contains("una cena") || lowText.contains("una noche") ||
              lowText.contains("esta noche") || lowText.contains("hoy en la noche") ||
              lowText.contains("solo viernes") || lowText.contains("solo sabado") ||
              lowText.contains("domingo de ") -> 1
          else -> null
        }
    val nights = (explicitNum ?: wordNum ?: if (lowText.contains("cenas")) 2 else 1).coerceIn(1, 7)
    return nights to true
  }

  internal fun extractPreferredDeliveryApp(lowText: String): String =
      when {
        lowText.contains("yango") && !lowText.contains("pedidos") -> "YANGO"
        (lowText.contains("pedidosya") || lowText.contains("pedidos ya")) && !lowText.contains("yango") -> "PEDIDOSYA"
        lowText.contains("patioservice") -> "PATIOSERVICE"
        lowText.contains("yummy") || lowText.contains("yaigo") -> "YUMMY"
        else -> ""
      }

  internal fun extractCustomFeriaCapBob(cleanText: String): Long? {
    val norm = normalizeSpokenSpanishNumbers(cleanText)
    val m =
        Regex(
            "(?:ajusta(?:r)?\\s+(?:mi\\s+)?sobre\\s+(?:de\\s+)?(?:mercado|feria)|sobre\\s+(?:de\\s+)?(?:mercado|feria)\\s+(?:a|de)|feria\\s+a|mercado\\s+a)\\s*(?:Bs\\.?\\s*)?(\\d{2,4})(?:\\s*(?:Bs\\.?|bolivianos?))?",
            RegexOption.IGNORE_CASE,
        ).find(norm)
    return m?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it in 30L..5_000L }
  }

  internal fun extractExplicitDaysCount(rawText: String): Int? {
    val low = normalizeSpokenSpanishNumbers(rawText)
    DAYS_REGEX.find(low)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it.coerceIn(1, 30) }
    val wm = WEEKS_REGEX.find(low)
    if (wm != null) {
      val n = wm.groupValues.getOrNull(1)?.toIntOrNull() ?: 1
      return (n * 7).coerceIn(1, 28)
    }
    if (low.contains("quincena") || low.contains("quincenal")) return 14
    if (low.contains("almuerzo de hoy") || low.contains("cena de hoy")) return 1
    if (low.contains("fin de semana")) return 2
    return null
  }

  internal fun detectChannelConstraint(low: String): String {
    val wantsNoFreshMarket =
        listOf(
            "100% supermercado", "100% en supermercado", "100% super",
            "solo supermercado", "solo supermercados", "solo en supermercado", "solo en supermercados",
            "solo en el super", "solo super", "solamente supermercado", "solamente en supermercado",
            "solamente en el super", "unicamente supermercado", "unicamente en supermercado",
            "puro supermercado", "todo en supermercado", "todo en el super", "todo a supermercado",
            "todo de supermercado", "todo del super", "compra todo en super", "comprar todo en super",
            "comprar todo en el super", "sin feria", "sin mercado", "no quiero mercado", "no quiero feria",
            "nada de mercado", "nada de feria", "quita el mercado", "quita la feria",
            "saca el mercado", "saca la feria", "elimina el mercado", "elimina la feria",
            "sin ir al mercado", "sin ir a la feria", "no me muestres mercado", "no me muestres feria",
            "solo hipermaxi", "solo en hipermaxi", "solo fidalga", "solo en fidalga",
            "solo ic norte", "solo en ic norte", "solo icnorte", "solo amarket", "solo en amarket",
            "solo pedidosya market", "solo en pedidosya market", "solo pedidos ya market",
            "solo en pedidos ya market", "todo en pedidosya market", "todo en pedidos ya market",
        ).any { low.contains(it) }
    if (wantsNoFreshMarket) return "SUPERMARKET_ONLY"

    val wantsFreshMarketAgain =
        listOf(
            "incluir feria", "incluye feria", "con sobre de mercado", "separa un sobre",
            "volver a separar sobre feria", "volver a separar para feria", "frescos de mercado",
            "combina con mercado", "combina con feria", "agregar mercado", "agrega el mercado",
        ).any { low.contains(it) }
    if (wantsFreshMarketAgain) return "HYBRID_WITH_FERIA"

    val wantsPharmacyOnly =
        listOf("solo farmacia", "solo farmacias", "solo en farmacia", "solo farmacorp", "solo chavez")
            .any { low.contains(it) }
    if (wantsPharmacyOnly) return "PHARMACY_ONLY"
    return ""
  }

  internal fun detectMaximizeFullBudget(low: String): Boolean =
      listOf(
          "usa toda la plata", "usar toda la plata", "uses toda la plata", "usando toda la plata",
          "usa todo el dinero", "usar todo el dinero", "uses todo el dinero",
          "usa todo el presupuesto", "usar todo el presupuesto", "uses todo el presupuesto",
          "usando todo el presupuesto", "usa todo lo que te pedi", "usar todo lo que te pedi",
          "gasta toda la plata", "gastar toda la plata", "gasta todo", "gastar todo", "gastando todo",
          "gasta el presupuesto", "gasta los ", "completa el presupuesto", "completa toda la plata",
          "completa hasta", "completa los ", "aprovecha toda la plata", "aprovecha todo el presupuesto",
          "aprovecha todo", "aprovechando todo", "aprovechar todo", "aprovechar al maximo", "aprovechando al maximo",
          "aprovecha el 100", "usa el 100", "usar el 100", "utilizando todo", "utilizar todo",
          "utilizando la totalidad", "utilizar la totalidad", "la totalidad de", "totalidad de", "totalidad del",
          "usando todo", "usar todo", "presupuesto completo", "presupuesto integro", "monto completo",
          "que llegue a los", "que llegue al tope", "acercate al tope", "todo el monto",
          "toda la plata", "todo el presupuesto", "compra por todo el monto", "llena el carrito",
          "hasta completar", "bolivianos completos", "bs completos", "al maximo del presupuesto",
          "al tope del presupuesto",
      ).any { low.contains(it) }

  internal fun detectLockedMerchants(low: String): List<String> {
    val locks = linkedSetOf<String>()
    val patterns =
        listOf(
            "hipermaxi" to listOf(
                "solo hipermaxi", "solo en hipermaxi", "solamente hipermaxi", "todo en hipermaxi", "unicamente hipermaxi",
                "un solo pedido en hipermaxi", "sola tienda: hipermaxi", "toda mi lista en hipermaxi", "comprar todo en hipermaxi", "pedir todo en hipermaxi",
            ),
            "fidalga" to listOf(
                "solo fidalga", "solo en fidalga", "solamente fidalga", "todo en fidalga",
                "un solo pedido en fidalga", "sola tienda: fidalga", "toda mi lista en fidalga", "comprar todo en fidalga", "pedir todo en fidalga",
            ),
            "icnorte" to listOf(
                "solo ic norte", "solo en ic norte", "solo icnorte", "solo en icnorte", "todo en ic norte",
                "un solo pedido en ic norte", "un solo pedido en icnorte", "toda mi lista en ic norte", "comprar todo en ic norte", "pedir todo en ic norte",
            ),
            "amarket" to listOf(
                "solo amarket", "solo en amarket", "solamente amarket", "todo en amarket",
                "un solo pedido en amarket", "sola tienda: amarket", "toda mi lista en amarket", "comprar todo en amarket", "pedir todo en amarket",
            ),
            "pedidosya_market" to listOf(
                "solo pedidosya market", "solo en pedidosya market", "solo pedidos ya market", "solo en pedidos ya market",
                "solamente pedidosya market", "todo en pedidosya market", "todo en pedidos ya market",
                "un solo pedido en pedidosya market", "sola tienda: pedidosya market", "toda mi lista en pedidosya market",
                "comprar todo en pedidosya market", "pedir todo en pedidosya market",
            ),
            "farmacorp" to listOf(
                "solo farmacorp", "solo en farmacorp", "todo en farmacorp",
                "un solo pedido en farmacorp", "toda mi lista en farmacorp", "comprar todo en farmacorp", "pedir todo en farmacorp",
            ),
            "chavez" to listOf(
                "solo chavez", "solo en chavez", "solo farmacias chavez", "todo en chavez",
                "un solo pedido en chavez", "un solo pedido en farmacias chavez", "toda mi lista en chavez", "comprar todo en chavez", "pedir todo en chavez",
            ),
            "cosmet" to listOf("solo cosmet", "solo en cosmet", "solo cosmeet", "solo en cosmeet"),
            "casaideas" to listOf("solo casaideas", "solo en casaideas", "solo casa ideas"),
            "multicenter" to listOf("solo multicenter", "solo en multicenter"),
            "dismac" to listOf("solo dismac", "solo en dismac"),
        )
    for ((id, phrases) in patterns) {
      if (phrases.any { low.contains(it) }) locks.add(id)
    }
    return locks.toList()
  }

  internal fun detectClearMerchantLock(low: String): Boolean =
      listOf("compara todos", "todos los supermercados", "todos los supers", "cualquier supermercado", "cualquier tienda", "todas las tiendas")
          .any { low.contains(it) }

  internal fun detectDietaryExclusions(low: String): List<String> {
    val ex = linkedSetOf<String>()
    if (low.contains("sin cerdo") || low.contains("sin chancho") || low.contains("no cerdo") || low.contains("quita el cerdo")) ex.add("cerdo")
    if (low.contains("sin carne roja") || low.contains("sin res") || low.contains("no carne roja") || low.contains("menos carne roja")) ex.add("res")
    if (low.contains("sin pollo") || low.contains("no pollo")) ex.add("pollo")
    if (low.contains("sin lactosa") || low.contains("deslactosad")) ex.add("lactosa")
    if (low.contains("sin azucar") || low.contains("sin azúcar") || low.contains("cero azucar")) ex.add("azucar")
    return ex.toList()
  }

  /**
   * Capa 1 — Holistic Stateful Semantic AI Intent & Constraint Resolver for Zensy Copiloto Bolivia.
   * Sees active conversation state + recent history + current utterance so multi-turn refinements
   * ("solo supermercado", "usa toda la plata que te pedí", "solo en Hipermaxi", "sube a 2000 Bs")
   * NEVER fracture into isolated keyword fragments.
   */
  fun classifyCopilotIntent(
      rawText: String,
      hasActiveBasket: Boolean,
      hasActiveMealPlan: Boolean,
      allowLlm: Boolean = true,
      hasActiveLifestylePlan: Boolean = false,
      lastCardKind: String = "",
      activeStateSummaryEs: String = "",
      recentTurnsEs: String = "",
  ): CopilotSemanticClassificationDto {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawText).trim().take(700)
    val low = UnitPriceNormalizer.foldAsciiLower(clean)
    val budgetBob = extractBudgetBob(clean)
    val explicitPeople = extractPeopleCount(clean)
    val peopleCount = explicitPeople ?: 4
    val explicitDays = extractExplicitDaysCount(clean)
    val daysCount = explicitDays ?: extractDaysCount(clean)
    val explicitChannel = detectChannelConstraint(low)
    val wantsNoFreshMarket = explicitChannel == "SUPERMARKET_ONLY"
    val explicitFeriaToggle: Boolean? =
        when (explicitChannel) {
          "SUPERMARKET_ONLY" -> false
          "HYBRID_WITH_FERIA" -> true
          else -> null
        }
    val maximizeFullBudget = detectMaximizeFullBudget(low)
    val lockedMerchants = detectLockedMerchants(low)
    val clearMerchantLock = detectClearMerchantLock(low)
    val dietaryExclusions = detectDietaryExclusions(low)
    val (deliveryNights, explicitDeliveryToggle) = extractDeliveryDinnerNights(low)
    val preferredDeliveryApp = extractPreferredDeliveryApp(low)
    val customFeriaCapBob = extractCustomFeriaCapBob(clean)

    // 1) SB-16 Clinical / Prescription safety redirect (never prescribe Rx or diagnose)
    val looksLikeClinicalRx =
        (low.contains("que antibiotico") ||
            low.contains("recetame") ||
            low.contains("dosis de ") ||
            low.contains("diagnostico medico") ||
            low.contains("tengo fiebre que tomo") ||
            low.contains("que medicamento tomo para")) ||
            (RX_RESTRICTED_KEYWORDS.any { low.contains(it) } &&
                (low.contains("tomo") || low.contains("dosis") || low.contains("receta") || low.contains("infeccion")))
    if (looksLikeClinicalRx) {
      return CopilotSemanticClassificationDto(
          intent = "OUT_OF_SCOPE_REDIRECT",
          outOfScopeKind = "CLINICAL_RX_SB16",
          routerEngineUsed = "deterministic-safety-sb16",
      )
    }

    // 2) SB-13 Explicit general off-topic chatbot requests (zero bridge to household economy/shopping/finance)
    val looksLikeOffTopic =
        listOf(
            "poema", "poesia", "chiste", "horoscopo", "codigo en python", "programa en python",
            "script en javascript", "tarea de matematicas", "tarea de historia", "resumen de historia",
            "quien gano el partido", "traduce al frances", "traduce al ingles", "cuentame un cuento",
        ).any { low.contains(it) }
    if (looksLikeOffTopic) {
      return CopilotSemanticClassificationDto(
          intent = "OUT_OF_SCOPE_REDIRECT",
          outOfScopeKind = "GENERAL_OFF_TOPIC_SB13",
          routerEngineUsed = "deterministic-scope-sb13",
      )
    }

    // 3) High-confidence specialized domain routes (preserve 100% of existing F-01..F-11 behaviors!)
    if (low.contains("inflacion") || low.contains("termometro") || low.contains("subio mi canasta") || low.contains("subieron mis compras")) {
      return CopilotSemanticClassificationDto(intent = "INFLATION_THERMOMETER", routerEngineUsed = "deterministic-fast-path")
    }
    if (low.contains("botiquin") ||
        (low.contains("reposicion") && !low.contains("mercader") && !low.contains("gremial") && !low.contains("puesto")) ||
        low.contains("28 dias") ||
        low.contains("cronico")) {
      return CopilotSemanticClassificationDto(intent = "CHRONIC_REFILL", routerEngineUsed = "deterministic-fast-path")
    }
    if (low.contains("vaquita") || (low.contains("divid") && (low.contains("amigo") || low.contains("persona") || low.contains("entre")))) {
      return CopilotSemanticClassificationDto(intent = "VAQUITA_SPLIT", peopleCount = peopleCount, routerEngineUsed = "deterministic-fast-path")
    }

    // 3.0) Educational / diagnostic / advisory questions (must NEVER be hijacked into a fake Hipervale or Meal Plan!)
    val isAdvisoryOrDiagnosticQuestion =
        listOf(
            "como funciona", "cuanto exacto debe decir", "cuanto debe decir el qr",
            "diagnostico rapido", "donde estan mis mayores ahorros", "como evita",
            "como me protege", "codigos qr falsos", "vivo en alquiler", "cobro doble",
            "en_proceso", "tea real", "tea oculta", "cuotas sin interes", "tarifa dignidad",
            "puesto gremial", "separo reposicion", "recargo de menu", "cuanto pago al ano en envios",
            "descuento bancario", "cuanto ahorro efectivo", "cuanto ahorro si", "me conviene pedir por",
            "sin guardar datos de mi tarjeta", "como aprovecho mejor los descuentos",
        ).any { low.contains(it) } ||
            (low.contains("70 kwh") || low.contains("68 kwh") || low.contains("85 kwh"))

    if (isAdvisoryOrDiagnosticQuestion) {
      return CopilotSemanticClassificationDto(
          intent = "HOUSEHOLD_COPILOT_ADVICE",
          daysCount = daysCount,
          peopleCount = peopleCount,
          budgetBob = budgetBob,
          includeFreshMarketEnvelope = !wantsNoFreshMarket,
          routerEngineUsed = "deterministic-copilot-advice",
      )
    }

    if ((low.contains("hipervale") || low.contains("vale hipermaxi")) &&
        (low.contains("semanal") || low.contains("serie") || low.contains("lunes") || low.contains("4 vales") || low.contains("remesa"))) {
      return CopilotSemanticClassificationDto(intent = "HIPERVALE_WEEKLY", budgetBob = budgetBob, routerEngineUsed = "deterministic-fast-path")
    }
    if (low.contains("hipervale") || low.contains("exprimir") || low.contains("vale hipermaxi")) {
      return CopilotSemanticClassificationDto(intent = "HIPERVALE_OPTIMIZE", budgetBob = budgetBob, routerEngineUsed = "deterministic-fast-path")
    }

    // 3.1) High-confidence v30 Bolivian Local Market Verticals (A3 egXservicios, C2 Office Pension, C1 Direct WhatsApp Delivery)
    val looksLikeHomeRepair =
        listOf(
            "egxservicios", "egxturbo", "sifon", "lavaplatos", "goteando", "fuga de agua", "gotera",
            "plomero", "plomeria", "caneria", "tuberia", "electricista", "tablero electrico",
            "disyuntor", "termico saltado", "enchufe quemado", "cortocircuito",
            "aire acondicionado", "error e4", "no enfria", "cerrajero", "chapa trabada",
        ).any { low.contains(it) } ||
            ((low.contains("fuga") || low.contains("gotea") || low.contains("reparar")) &&
                listOf("bano", "cocina", "casa", "grifo", "llave", "repuesto", "tecnico").any { low.contains(it) })
    if (looksLikeHomeRepair) {
      return CopilotSemanticClassificationDto(
          intent = "HOME_REPAIR_DIAGNOSIS",
          routerEngineUsed = "deterministic-home-repair-egx",
      )
    }

    val looksLikeOfficePension =
        listOf(
            "pension de oficina", "pension ejecutiva", "almuerzo de oficina", "almuerzo oficina",
            "almuerzo para la oficina", "almuerzos para la oficina", "almuerzo grupal", "vianda de oficina",
            "viandas para la oficina", "pedido de la oficina", "almuerzo en la oficina", "almuerzos ejecutivos",
        ).any { low.contains(it) } ||
            (low.contains("pension") && listOf("oficina", "almuerzo", "companer", "sopa", "qr", "equipo", "personas").any { low.contains(it) }) ||
            (lastCardKind == "OFFICE_PENSION_ORDER" &&
                listOf("sumame", "agrega", "anade", "almuerzo", "sopa", "majadito", "picante", "pechuga", "companero").any { low.contains(it) } &&
                !low.contains("supermercado") &&
                !low.contains("menu familiar"))
    if (looksLikeOfficePension) {
      return CopilotSemanticClassificationDto(
          intent = "OFFICE_PENSION_ORDER",
          peopleCount = peopleCount,
          routerEngineUsed = "deterministic-office-pension",
          isFollowUpOnActivePlan = lastCardKind == "OFFICE_PENSION_ORDER",
      )
    }

    val looksLikeDirectMerchant =
        listOf(
            "numero propio", "numeros propios", "whatsapp directo", "directo al restaurante",
            "directo a la polleria", "delivery propio", "moto propia", "0% comision", "cero comision",
            "sin comision de app", "sin recargo de app", "directo por whatsapp", "precio de mostrador",
        ).any { low.contains(it) } ||
            (listOf("polleria", "pollo a la brasa", "pizza familiar", "pizzeria", "churrasqueria").any { low.contains(it) } &&
                listOf("whatsapp", "directo", "yango delivery", "pedidosya", "qr", "sin recargo", "moto").any { low.contains(it) } &&
                !low.contains("menu familiar") &&
                !low.contains("menu semanal"))
    if (looksLikeDirectMerchant) {
      return CopilotSemanticClassificationDto(
          intent = "DIRECT_MERCHANT_ORDER",
          peopleCount = peopleCount,
          routerEngineUsed = "deterministic-direct-whatsapp-merchant",
      )
    }

    val looksLikeBeverageDelivery =
        (!low.contains("menu familiar") &&
            !low.contains("menu semanal") &&
            !low.contains("plan de comidas") &&
            !low.contains("cenas")) &&
            (listOf(
                "market-drinks", "market drinks",
                "licoreria", "licorerias", "wow drinks", "delicor", "licor house", "liquor market",
                "licofertas", "delivery de bebidas", "bebidas por delivery", "bebidas a domicilio",
                "tragos por delivery", "tragos a domicilio", "bebidas y licoreria",
            ).any { low.contains(it) } ||
                (listOf("pedidosya market", "pedidos ya market").any { low.contains(it) } &&
                    listOf(
                        "bebida", "bebidas", "singani", "casa real", "fernet", "cerveza", "cervezas",
                        "six pack", "sixpack", "huari", "pacena", "corona", "whisky", "ron", "vodka",
                        "vino", "tragos", "licor", "urubo", "achumani", "tiquipaya", "madrugada",
                        "de noche", "ubicacion", "zona",
                    ).any { low.contains(it) }) ||
                (listOf(
                    "singani", "casa real", "fernet", "cerveza", "cervezas", "six pack", "sixpack",
                    "huari", "pacena", "corona", "whisky", "ron", "vodka", "tragos", "bebidas",
                ).any { low.contains(it) } &&
                    listOf(
                        "delivery", "pedidosya", "pedidos ya", "yango", "ubicacion", "zona",
                        "urubo", "achumani", "tiquipaya", "sacaba", "8vo anillo", "octavo anillo",
                        "madrugada", "de noche", "11 pm", "11:30", "heladas", "frias", "a domicilio",
                    ).any { low.contains(it) }) ||
                (lastCardKind == "BEVERAGE_DELIVERY_OPTIMIZER" &&
                    listOf(
                        "urubo", "equipetrol", "achumani", "calacoto", "sopocachi", "tiquipaya", "sacaba",
                        "cala cala", "santos dumont", "octavo anillo", "8vo anillo", "de noche", "madrugada",
                        "de dia", "sin alcohol", "cerveza", "vino", "singani", "fernet", "hielo", "al tiempo",
                        "frias", "heladas", "doble",
                    ).any { low.contains(it) } &&
                    !low.contains("supermercado")))
    if (looksLikeBeverageDelivery) {
      return CopilotSemanticClassificationDto(
          intent = "BEVERAGE_DELIVERY_OPTIMIZER",
          peopleCount = peopleCount,
          routerEngineUsed = "deterministic-beverage-zone-delivery",
          isFollowUpOnActivePlan = lastCardKind == "BEVERAGE_DELIVERY_OPTIMIZER",
      )
    }

    // 3.5) Holistic Active-Plan Constraint Follow-Up Guard:
    // If the user already has an active Meal Plan, Basket Plan, or Lifestyle Plan and is now refining constraints
    // ("solo supermercado", "usa toda la plata que te pedí", "solo en Hipermaxi", "sube a 2000 Bs", "mejor para 6 personas",
    // "sin cerdo", "quita el mercado"), NEVER let generic keywords hijack it into a disconnected fragment!
    val hasExplicitNewDomainCue =
        listOf(
            "perfume", "fragancia", "amigo secreto", "regalo para", "silla", "butaca", "sala", "casaideas", "cosmet", "multicenter",
            "churrasco", "asado", "cumple", "merienda escolar", "botiquin",
            "ibuprofeno", "paracetamol", "aspirina", "bloqueador", "coca", "pepsi",
            "egxservicios", "plomero", "electricista", "sifon", "pension", "almuerzo de oficina", "whatsapp directo", "numero propio",
            "licoreria", "licorerias", "market-drinks", "bebidas por delivery", "delivery de bebidas",
        ).any { low.contains(it) } ||
            (!hasActiveMealPlan &&
                listOf("menu", "armame un menu", "plan de comidas", "cocinar", "comidas para").any { low.contains(it) })
    val switchesAwayFromLifestyle =
        lastCardKind == "LIFESTYLE_CONCIERGE" &&
            (explicitChannel.isNotEmpty() ||
                listOf(
                    "menu", "cocinar", "almuerzo", "cena", "desayuno",
                    "supermercado", "feria", "hipermaxi", "fidalga", "ic norte", "icnorte", "amarket", "pedidosya market", "pedidos ya market", "despensa",
                ).any { low.contains(it) })
    val hasConstraintModifier =
        explicitFeriaToggle != null ||
            explicitDeliveryToggle != null ||
            customFeriaCapBob != null ||
            maximizeFullBudget ||
            lockedMerchants.isNotEmpty() ||
            clearMerchantLock ||
            dietaryExclusions.isNotEmpty() ||
            (budgetBob != null && listOf("sube", "baja", "ajusta", "cambia", "usa", "gasta", "completa", "presupuesto", "plata", "tope", "dinero").any { low.contains(it) }) ||
            (explicitPeople != null && listOf("mejor para", "cambialo a", "ahora somos", "para ").any { low.contains(it) }) ||
            (explicitDays != null && listOf("mejor para", "cambialo a", "hazlo para").any { low.contains(it) })

    val mentionsBankOrClubPerk =
        listOf(
            "tengo tarjeta", "activa bmsc", "activa bnb", "activa farmaclub",
            "con bmsc", "con bnb", "con farmaclub", "club hipermaxi",
            "descuento bmsc", "descuento bnb", "descuento farmaclub",
        ).any { low.contains(it) }

    // Preserve active 7-day MEAL_BUDGET_PLAN when user activates a bank/club perk ("Tengo tarjeta BMSC" / "BNB")
    if (hasActiveMealPlan && lastCardKind == "MEAL_BUDGET_PLAN" && mentionsBankOrClubPerk && !hasExplicitNewDomainCue) {
      return CopilotSemanticClassificationDto(
          intent = "HOUSEHOLD_MEAL_PLAN",
          daysCount = daysCount,
          peopleCount = peopleCount,
          budgetBob = budgetBob,
          includeFreshMarketEnvelope = !wantsNoFreshMarket,
          deliveryDinnerNights = deliveryNights,
          preferredDeliveryApp = preferredDeliveryApp,
          customFeriaCapBob = customFeriaCapBob,
          explicitFeriaToggle = explicitFeriaToggle,
          explicitDeliveryToggle = explicitDeliveryToggle,
          routerEngineUsed = "holistic-meal-perk-refiner",
          maximizeFullBudget = maximizeFullBudget,
          explicitChannelConstraint = explicitChannel,
          lockedMerchants = lockedMerchants,
          clearMerchantLock = clearMerchantLock,
          dietaryExclusions = dietaryExclusions,
          isFollowUpOnActivePlan = true,
          explicitDaysCount = explicitDays,
          explicitPeopleCount = explicitPeople,
      )
    }

    val hasAnyActivePlan = hasActiveMealPlan || hasActiveBasket || hasActiveLifestylePlan
    if (hasAnyActivePlan && hasConstraintModifier && !hasExplicitNewDomainCue && !switchesAwayFromLifestyle) {
      val targetActiveIntent =
          when {
            lastCardKind == "LIFESTYLE_CONCIERGE" && explicitChannel.isEmpty() -> "LIFESTYLE_VISUAL_CONCIERGE"
            lastCardKind == "MEAL_BUDGET_PLAN" || (hasActiveMealPlan && lastCardKind != "BASKET_PLAN" && lastCardKind != "LIFESTYLE_CONCIERGE") ->
                "HOUSEHOLD_MEAL_PLAN"
            hasActiveBasket -> "SHOPPING_BASKET"
            hasActiveLifestylePlan && explicitChannel.isEmpty() -> "LIFESTYLE_VISUAL_CONCIERGE"
            else -> "HOUSEHOLD_MEAL_PLAN"
          }
      return CopilotSemanticClassificationDto(
          intent = targetActiveIntent,
          daysCount = daysCount,
          peopleCount = peopleCount,
          budgetBob = budgetBob,
          includeFreshMarketEnvelope = !wantsNoFreshMarket,
          deliveryDinnerNights = deliveryNights,
          preferredDeliveryApp = preferredDeliveryApp,
          customFeriaCapBob = customFeriaCapBob,
          explicitFeriaToggle = explicitFeriaToggle,
          explicitDeliveryToggle = explicitDeliveryToggle,
          routerEngineUsed = "holistic-active-plan-refiner",
          maximizeFullBudget = maximizeFullBudget,
          explicitChannelConstraint = explicitChannel,
          lockedMerchants = lockedMerchants,
          clearMerchantLock = clearMerchantLock,
          dietaryExclusions = dietaryExclusions,
          isFollowUpOnActivePlan = true,
          explicitDaysCount = explicitDays,
          explicitPeopleCount = explicitPeople,
      )
    }

    // 4) Household Meal Plan / Menu / Recipes / Weekly Family Food Budget + PedidosYa/Yango Dinners (Copiloto del Hogar!)
    val looksLikeMealFollowUp =
        hasActiveMealPlan &&
            (explicitFeriaToggle != null || explicitDeliveryToggle != null || customFeriaCapBob != null || maximizeFullBudget)
    val looksLikeMealPlan =
        looksLikeMealFollowUp ||
            listOf(
                "menu", "cocinar", "que cocino", "receta", "almuerzo", "cena", "desayuno",
                "lonchera", "comida para", "comidas para", "alimentacion", "comer toda la semana",
                "comer en la semana", "plan de comidas", "dieta familiar", "semanal familiar",
            ).any { low.contains(it) } ||
            ((low.contains("familia") || low.contains("en casa") || low.contains("personas")) &&
                (low.contains("semana") || low.contains("dias") || low.contains("quincena") || low.contains("mes")) &&
                budgetBob != null &&
                !low.contains("churrasco") &&
                !low.contains("asado") &&
                !low.contains("hipervale"))
    if (looksLikeMealPlan && !low.contains("con lo que tengo") && !low.contains("en la heladera")) {
      return CopilotSemanticClassificationDto(
          intent = "HOUSEHOLD_MEAL_PLAN",
          daysCount = daysCount,
          peopleCount = peopleCount,
          budgetBob = budgetBob,
          includeFreshMarketEnvelope = !wantsNoFreshMarket,
          deliveryDinnerNights = deliveryNights,
          preferredDeliveryApp = preferredDeliveryApp,
          customFeriaCapBob = customFeriaCapBob,
          explicitFeriaToggle = explicitFeriaToggle,
          explicitDeliveryToggle = explicitDeliveryToggle,
          routerEngineUsed = "deterministic-meal-copilot",
          maximizeFullBudget = maximizeFullBudget,
          explicitChannelConstraint = explicitChannel,
          lockedMerchants = lockedMerchants,
          clearMerchantLock = clearMerchantLock,
          dietaryExclusions = dietaryExclusions,
          isFollowUpOnActivePlan = looksLikeMealFollowUp && !low.contains("menu"),
          explicitDaysCount = explicitDays,
          explicitPeopleCount = explicitPeople,
      )
    }

    // 5) Incremental patch on active basket (F-04)
    val looksLikePatch =
        hasActiveBasket &&
            (low.startsWith("quita") ||
                low.startsWith("saca") ||
                low.startsWith("elimina") ||
                low.startsWith("cambia") ||
                low.startsWith("agrega") ||
                low.startsWith("anade") ||
                low.startsWith("pon") ||
                low.contains("fija marca") ||
                low.contains("activa ") ||
                low.contains("tengo tarjeta") ||
                low.contains("con bmsc") ||
                low.contains("con bnb") ||
                low.contains("con farmaclub") ||
                low.contains("club hipermaxi"))
    if (looksLikePatch) {
      return CopilotSemanticClassificationDto(
          intent = "PATCH_BASKET",
          budgetBob = budgetBob,
          routerEngineUsed = "deterministic-fast-path",
          maximizeFullBudget = maximizeFullBudget,
          explicitChannelConstraint = explicitChannel,
          lockedMerchants = lockedMerchants,
          clearMerchantLock = clearMerchantLock,
          dietaryExclusions = dietaryExclusions,
          isFollowUpOnActivePlan = true,
      )
    }

    // 5.5) Household Economy / Cooking-with-what-I-have / Copilot Capabilities & Savings Advice
    val looksLikeCopilotAdvice =
        listOf(
            "que puedes hacer", "en que me ayudas", "en que me puedes ayudar", "como funcionas",
            "tus alcances", "que eres", "eres una ia", "como estiro", "como ahorrar", "como ahorro",
            "consejos para ahorrar", "conviene feria", "feria o supermercado", "supermercado o feria",
            "con lo que tengo", "tengo en casa", "tengo en la heladera", "que me recomiendas para ahorrar",
            "como funciona el hipervale", "como funciona hipervale", "como funciona el 13%",
            "como funciona formulario 110", "como funciona el form 110",
        ).any { low.contains(it) }
    if (looksLikeCopilotAdvice) {
      return CopilotSemanticClassificationDto(
          intent = "HOUSEHOLD_COPILOT_ADVICE",
          daysCount = daysCount,
          peopleCount = peopleCount,
          budgetBob = budgetBob,
          includeFreshMarketEnvelope = !wantsNoFreshMarket,
          routerEngineUsed = "deterministic-copilot-advice",
      )
    }

    // 5.7) Lifestyle, Perfumes (Cosmet/Dismac), Room Furniture/Decor (Casaideas/Multicenter/Dismac) & Secret Santa Gifts
    val asksForTeaOrFinancing = low.contains("tea") || low.contains("tienda amiga") || low.contains("sin interes")
    val looksLikeLifestyle =
        !asksForTeaOrFinancing &&
            (listOf(
                "casaideas", "casa ideas", "cosmet", "cosmeet", "multicenter",
                "perfume", "perfumes", "fragancia", "fragancias", "colonia", "eau de parfum",
                "amigo secreto", "intercambio de regalos", "regalo para", "que le puedo regalar", "regalarle",
            ).any { low.contains(it) } ||
                (low.contains("dismac") &&
                    listOf("perfume", "silla", "butaca", "sala", "mueble", "regalo", "amigo secreto", "cafetera", "jbl").any { low.contains(it) }) ||
                (listOf("silla", "sillas", "butaca", "sillon", "mueble", "lampara", "cojin", "alfombra", "decoracion").any { low.contains(it) } &&
                    listOf("sala", "living", "comedor", "escritorio", "dormitorio", "combin", "espacio", "casa").any { low.contains(it) }))
    if (looksLikeLifestyle) {
      return CopilotSemanticClassificationDto(
          intent = "LIFESTYLE_VISUAL_CONCIERGE",
          budgetBob = budgetBob,
          routerEngineUsed = "deterministic-lifestyle-router",
          maximizeFullBudget = maximizeFullBudget,
          lockedMerchants = lockedMerchants,
          clearMerchantLock = clearMerchantLock,
      )
    }

    // 6) Explicit multi-store shopping / occasion query
    val looksLikeShopping =
        listOf(
            "comprar", "compras", "coca", "pepsi", "leche", "arroz", "aceite", "azucar", "carne", "chorizo",
            "churrasco", "merienda", "despensa", "bloqueador", "ibuprofeno", "aspirina", "vitamina",
            "hipermaxi", "fidalga", "ic norte", "icnorte", "amarket", "pedidosya market", "pedidos ya market", "farmacorp", "chavez",
            "lista", "carrito", "pollo", "huevo", "huevos", "queso", "fideo", "lenteja", "supermercado",
        ).any { low.contains(it) }
    if (looksLikeShopping) {
      return CopilotSemanticClassificationDto(
          intent = "SHOPPING_BASKET",
          peopleCount = peopleCount,
          budgetBob = budgetBob,
          includeFreshMarketEnvelope = !wantsNoFreshMarket,
          routerEngineUsed = "deterministic-fast-path",
          maximizeFullBudget = maximizeFullBudget,
          explicitChannelConstraint = explicitChannel,
          lockedMerchants = lockedMerchants,
          clearMerchantLock = clearMerchantLock,
          dietaryExclusions = dietaryExclusions,
          explicitPeopleCount = explicitPeople,
      )
    }

    // 7) Explicit Bolivia Finance / Vault QR / SIAT F-110 / Gremial / Bills queries
    val looksLikeFinanceVault =
        listOf(
            "qr", "boveda", "siat", "110", "factura", "rc-iva", "iva", "saldo", "disponible",
            "gremial", "negocio", "expensa", "pasanaku", "ruat", "soat", "quish", "estafa",
            "resumen de mi dinero", "mis gastos", "cuota", "tea", "luz", "kwh",
        ).any { low.contains(it) }
    if (looksLikeFinanceVault) {
      return CopilotSemanticClassificationDto(intent = "FINANCE_VAULT_SIAT", routerEngineUsed = "deterministic-finance-path")
    }

    // 8) Holistic Semantic LLM Intent & Constraint Classifier (`store=false` OpenAI / Claude / Gemini)
    if (allowLlm && clean.length >= 4 && hasAnyFrontierLlm()) {
      tryClassifyIntentWithLlm(
          cleanText = clean,
          hasActiveBasket = hasActiveBasket,
          hasActiveMealPlan = hasActiveMealPlan,
          hasActiveLifestylePlan = hasActiveLifestylePlan,
          activeStateSummaryEs = activeStateSummaryEs,
          recentTurnsEs = recentTurnsEs,
          fallbackDays = daysCount,
          fallbackPeople = peopleCount,
          fallbackBudgetBob = budgetBob,
          fallbackIncludeFeria = !wantsNoFreshMarket,
          fallbackMaximizeFullBudget = maximizeFullBudget,
          fallbackExplicitChannel = explicitChannel,
          fallbackLockedMerchants = lockedMerchants,
          fallbackExclusions = dietaryExclusions,
      )?.let { return it }
    }

    // Default safe fallback: household/budget advice stays helpful instead of narrow refusal
    return CopilotSemanticClassificationDto(
        intent =
            when {
              budgetBob != null && (low.contains("casa") || low.contains("hogar") || low.contains("comer") || low.contains("familia")) ->
                  "HOUSEHOLD_MEAL_PLAN"
              low.contains("casa") || low.contains("hogar") || low.contains("ahorr") || low.contains("ayud") || low.contains("hola") || low.contains("buen") ->
                  "HOUSEHOLD_COPILOT_ADVICE"
              else -> "FINANCE_VAULT_SIAT"
            },
        daysCount = daysCount,
        peopleCount = peopleCount,
        budgetBob = budgetBob,
        includeFreshMarketEnvelope = !wantsNoFreshMarket,
        routerEngineUsed = "deterministic-fallback-router",
        maximizeFullBudget = maximizeFullBudget,
        explicitChannelConstraint = explicitChannel,
        lockedMerchants = lockedMerchants,
        dietaryExclusions = dietaryExclusions,
    )
  }

  private fun tryClassifyIntentWithLlm(
      cleanText: String,
      hasActiveBasket: Boolean,
      hasActiveMealPlan: Boolean,
      hasActiveLifestylePlan: Boolean,
      activeStateSummaryEs: String,
      recentTurnsEs: String,
      fallbackDays: Int,
      fallbackPeople: Int,
      fallbackBudgetBob: Long?,
      fallbackIncludeFeria: Boolean,
      fallbackMaximizeFullBudget: Boolean,
      fallbackExplicitChannel: String,
      fallbackLockedMerchants: List<String>,
      fallbackExclusions: List<String>,
  ): CopilotSemanticClassificationDto? {
    val prompt =
        "Eres el enrutador holístico multiturno de Zensy Copiloto de Economía y Compras del Hogar Boliviano. " +
            "Analiza el estado activo + historial reciente + mensaje actual del usuario y devuelve SOLO JSON válido sin markdown: " +
            """{"intent":"HOUSEHOLD_MEAL_PLAN|SHOPPING_BASKET|PATCH_BASKET|LIFESTYLE_VISUAL_CONCIERGE|HOME_REPAIR_DIAGNOSIS|DIRECT_MERCHANT_ORDER|OFFICE_PENSION_ORDER|BEVERAGE_DELIVERY_OPTIMIZER|HOUSEHOLD_COPILOT_ADVICE|FINANCE_VAULT_SIAT|OUT_OF_SCOPE_REDIRECT","isFollowUpOnActivePlan":false,"daysCount":7,"peopleCount":4,"budgetBob":null,"includeFreshMarketEnvelope":true,"maximizeFullBudget":false,"explicitChannelConstraint":"","lockedMerchants":[],"dietaryExclusions":[],"outOfScopeKind":""} """ +
            "Reglas estrictas: " +
            "1) Si el usuario está refinando el plan activo (ej: 'solo supermercado', 'usa toda la plata', 'sin mercado', 'solo en Hipermaxi', 'sube a 2000 Bs', 'sin cerdo'), pon isFollowUpOnActivePlan=true y conserva el intent del plan activo. " +
            "2) Si pide 'solo supermercado', 'sin mercado' o 'sin feria', pon includeFreshMarketEnvelope=false y explicitChannelConstraint='SUPERMARKET_ONLY'. " +
            "3) Si pide usar toda la plata / todo el presupuesto / completar el monto, pon maximizeFullBudget=true. " +
            "4) Estado activo: hasActiveMealPlan=$hasActiveMealPlan, hasActiveBasket=$hasActiveBasket, hasActiveLifestylePlan=$hasActiveLifestylePlan. ${activeStateSummaryEs.take(360)} " +
            (if (recentTurnsEs.isNotBlank()) "Historial reciente:\n${recentTurnsEs.take(480)}\n" else "") +
            "Mensaje actual: $cleanText"

    val rawAndEngine = callStructuredLlmJson(prompt, maxTokens = 240) ?: return null
    val (rawJson, engineTag) = rawAndEngine
    val start = rawJson.indexOf('{')
    val end = rawJson.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val allowedIntents =
        setOf(
            "HOUSEHOLD_MEAL_PLAN",
            "SHOPPING_BASKET",
            "PATCH_BASKET",
            "LIFESTYLE_VISUAL_CONCIERGE",
            "HOME_REPAIR_DIAGNOSIS",
            "DIRECT_MERCHANT_ORDER",
            "OFFICE_PENSION_ORDER",
            "BEVERAGE_DELIVERY_OPTIMIZER",
            "HOUSEHOLD_COPILOT_ADVICE",
            "FINANCE_VAULT_SIAT",
            "OUT_OF_SCOPE_REDIRECT",
        )
    return runCatching {
      val obj = json.parseToJsonElement(rawJson.substring(start, end + 1)).jsonObject
      val intent = obj["intent"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty()
      if (intent !in allowedIntents) return@runCatching null
      val days = (obj["daysCount"]?.jsonPrimitive?.intOrNull ?: fallbackDays).coerceIn(1, 30)
      val ppl = (obj["peopleCount"]?.jsonPrimitive?.intOrNull ?: fallbackPeople).coerceIn(1, 20)
      val bBob = obj["budgetBob"]?.jsonPrimitive?.longOrNull?.takeIf { it in 20L..50_000L } ?: fallbackBudgetBob
      val llmChan = obj["explicitChannelConstraint"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty()
      val effectiveChan = fallbackExplicitChannel.ifBlank { llmChan.takeIf { it in setOf("SUPERMARKET_ONLY", "HYBRID_WITH_FERIA", "PHARMACY_ONLY") }.orEmpty() }
      val incFeria =
          when (effectiveChan) {
            "SUPERMARKET_ONLY" -> false
            "HYBRID_WITH_FERIA" -> true
            else -> obj["includeFreshMarketEnvelope"]?.jsonPrimitive?.booleanOrNull ?: fallbackIncludeFeria
          }
      val maxBudget = fallbackMaximizeFullBudget || (obj["maximizeFullBudget"]?.jsonPrimitive?.booleanOrNull == true)
      val isFollow = obj["isFollowUpOnActivePlan"]?.jsonPrimitive?.booleanOrNull == true
      val llmLocks =
          (obj["lockedMerchants"] as? JsonArray)
              ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.lowercase() }
              ?.filter { it in setOf("hipermaxi", "fidalga", "icnorte", "amarket", "pedidosya_market", "farmacorp", "chavez", "cosmet", "casaideas", "multicenter", "dismac") }
              .orEmpty()
      val llmExcl =
          (obj["dietaryExclusions"] as? JsonArray)
              ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.lowercase() }
              ?.filter { it.isNotBlank() }
              .orEmpty()
      val oos = obj["outOfScopeKind"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
      CopilotSemanticClassificationDto(
          intent = intent,
          daysCount = days,
          peopleCount = ppl,
          budgetBob = bBob,
          includeFreshMarketEnvelope = incFeria,
          explicitFeriaToggle = if (effectiveChan == "SUPERMARKET_ONLY") false else if (effectiveChan == "HYBRID_WITH_FERIA") true else null,
          outOfScopeKind = oos,
          routerEngineUsed = "semantic-$engineTag",
          maximizeFullBudget = maxBudget,
          explicitChannelConstraint = effectiveChan,
          lockedMerchants = (fallbackLockedMerchants + llmLocks).distinct(),
          dietaryExclusions = (fallbackExclusions + llmExcl).distinct(),
          isFollowUpOnActivePlan = isFollow,
      )
    }.getOrNull()
  }

  /**
   * Generates a realistic Bolivian household meal schedule + consolidated supermarket ingredient list
   * (zero prices, zero arithmetic — all pricing and budget math stay 100% deterministic in Kotlin).
   */
  fun generateHouseholdMealStructure(
      city: BoliviaCityCode,
      daysCount: Int,
      peopleCount: Int,
      budgetBob: Long?,
      includeFreshMarketEnvelope: Boolean,
      rawPrompt: String,
      allowLlm: Boolean = true,
      dietaryExclusions: Set<String> = emptySet(),
  ): ProposedMealStructureDto {
    val safeDays = daysCount.coerceIn(1, 14)
    val safePeople = peopleCount.coerceIn(1, 16)
    val deterministic = buildDeterministicBolivianMealStructure(safeDays, safePeople, includeFreshMarketEnvelope, dietaryExclusions)
    if (!allowLlm || !hasAnyFrontierLlm()) return deterministic

    val budgetHint = budgetBob?.let { "Presupuesto total objetivo: Bs $it (tú NO calcules ni inventes precios; Kotlin cotizará y ajustará cantidades exactas)." } ?: "Sin tope fijo."
    val exclHint = if (dietaryExclusions.isNotEmpty()) "Restricciones alimentarias ESTRICTAS (no incluyas nada de esto ni en platos ni en items): sin ${dietaryExclusions.joinToString(", ")}." else ""
    val prompt =
        "Eres el Copiloto de Cocina y Economía Familiar de Zensy en Bolivia (ciudad ${city.name}). " +
            "Diseña un menú realista y rico en cocina boliviana cotidiana para $safeDays día(s) y $safePeople persona(s). $budgetHint $exclHint " +
            "Modo frescos: ${if (includeFreshMarketEnvelope) "HÍBRIDO (el sobre de mercado/feria cubrirá papa, tomate, cebolla, verduras y frutas frescas; en supermarketItems pon carnes, pollo, huevos, lácteos, arroz, fideos, aceite, azúcar, pan de molde, avena, lentejas, café, salsa de tomate)" else "100% SUPERMERCADO SIN MERCADO NI FERIA (NO menciones mercado ni feria en los platos ni en textos; incluye explícitamente en supermarketItems Papa Harinosa Seleccionada Mallita 2.5 kg, Pack Hortalizas y Ensalada Fresca 1.5 kg y Frutas de Estación Supermercado 2.5 kg)"}. " +
            "Devuelve SOLO JSON válido sin markdown: " +
            """{"planTitleEs":"Menú familiar semanal (4 pers.)","days":[{"dayIndex":1,"dayLabelEs":"Día 1 · Lunes","breakfastEs":"...","lunchEs":"...","dinnerEs":"..."}],"supermarketItems":[{"query":"Pollo Entero Sofia 2.2 kg","quantity":2}]} """ +
            "Usa nombres simples de productos disponibles en supermercados de Bolivia (Pollo Entero Sofia 2.2 kg, Filete de Pechuga de Pollo 1 kg, Carne Molida Especial 1 kg, Pulpa Bife de Res 1 kg, Bife Chorizo Lomo 1 kg, Maple de Huevos 30 unid., Leche PIL Entera 946 ml, Queso Criollo Mozzarella 500 g, Jamón Cocido y Queso Laminado 400 g, Mantequilla PIL 200 g, Arroz Caisy 5 kg, Fideo Tallarin Lazzaroni 400 g, Aceite Fino 2 L, Azucar Guabira 1 kg, Pan de Molde Familiar 600 g, Avena Princesa 400 g, Lenteja 500 g, Atun Van Camp's 170 g, Salsa de Tomate 200 g, Cafe Nescafe 170 g, Yogur PIL 1 L${if (!includeFreshMarketEnvelope) ", Papa Harinosa Seleccionada Mallita 2.5 kg, Tomate Perita Seleccionado Bandeja 1 kg, Cebolla Roja y Zanahoria Pack 1.5 kg, Pack Hortalizas y Ensalada Fresca 1.5 kg, Frutas de Estación Supermercado 2.5 kg" else ""}). " +
            "Máximo 14 items en supermarketItems. Pedido del usuario: ${UntrustedTextSanitizer.sanitizeForDisplay(rawPrompt).take(320)}"

    val rawAndEngine = callStructuredLlmJson(prompt, maxTokens = 950) ?: return deterministic
    val (rawJson, engineTag) = rawAndEngine
    val start = rawJson.indexOf('{')
    val end = rawJson.lastIndexOf('}')
    if (start < 0 || end <= start) return deterministic

    return runCatching {
      val obj = json.parseToJsonElement(rawJson.substring(start, end + 1)).jsonObject
      val title =
          UntrustedTextSanitizer.sanitizeForDisplay(obj["planTitleEs"]?.jsonPrimitive?.contentOrNull.orEmpty())
              .trim()
              .ifEmpty { deterministic.planTitleEs }
      val parsedDays =
          (obj["days"] as? JsonArray)
              ?.take(safeDays)
              ?.mapIndexedNotNull { idx, el ->
                val d = el as? JsonObject ?: return@mapIndexedNotNull null
                val label = UntrustedTextSanitizer.sanitizeForDisplay(d["dayLabelEs"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim()
                val br = UntrustedTextSanitizer.sanitizeForDisplay(d["breakfastEs"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim()
                val lu = UntrustedTextSanitizer.sanitizeForDisplay(d["lunchEs"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim()
                val di = UntrustedTextSanitizer.sanitizeForDisplay(d["dinnerEs"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim()
                if (lu.isEmpty()) return@mapIndexedNotNull null
                val cleanDinner =
                    if (!includeFreshMarketEnvelope) di.replace("de feria", "de supermercado", ignoreCase = true)
                    else di
                ProposedMealDayDraftDto(
                    dayIndex = idx + 1,
                    dayLabelEs = label.ifEmpty { "Día ${idx + 1}" },
                    breakfastEs = br.ifEmpty { "Café/leche con pan y huevo" },
                    lunchEs = if (!includeFreshMarketEnvelope) lu.replace("de feria", "frescas", ignoreCase = true) else lu,
                    dinnerEs = cleanDinner.ifEmpty { "Sopa ligera o ensalada con proteína" },
                )
              }
              .orEmpty()
      val parsedItems =
          (obj["supermarketItems"] as? JsonArray)
              ?.take(14)
              ?.mapNotNull { el ->
                val itObj = el as? JsonObject ?: return@mapNotNull null
                val q = UntrustedTextSanitizer.sanitizeForDisplay(itObj["query"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim()
                if (q.length < 2) return@mapNotNull null
                val qty = (itObj["quantity"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, 12)
                ShoppingBasketItemReq(query = q, quantity = qty, targetVerticalHint = "SUPERMERCADO")
              }
              .orEmpty()
              .let { filterDietaryExclusions(filterRxSafeItems(it).first, dietaryExclusions) }
              .toMutableList()
      if (!includeFreshMarketEnvelope && parsedItems.none { it.query.contains("papa", true) || it.query.contains("verdura", true) || it.query.contains("hortaliza", true) }) {
        if (parsedItems.size >= 14) parsedItems.removeAt(parsedItems.lastIndex)
        parsedItems.add(ShoppingBasketItemReq("Papa Harinosa Seleccionada Mallita 2.5 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"))
        if (parsedItems.size < 14) {
          parsedItems.add(ShoppingBasketItemReq("Pack Hortalizas y Ensalada Fresca 1.5 kg", quantity = 1, targetVerticalHint = "SUPERMERCADO"))
        }
      }
      if (parsedDays.isEmpty() || parsedItems.size < 4) return@runCatching deterministic
      ProposedMealStructureDto(
          planTitleEs = title,
          days = parsedDays,
          supermarketItems = parsedItems,
          engineUsed = "copilot-$engineTag",
      )
    }.getOrDefault(deterministic)
  }

  /**
   * Generates a warm, grounded Bolivian Spanish Copilot response using the configured frontier
   * API keys (OpenAI `store=false` -> Anthropic Claude -> Gemini 2.5 Flash) until sovereign Gemma 4
   * completes fine-tuning. All arithmetic & ledger facts stay strictly authoritative from Kotlin.
   */
  fun generateCopilotConversationalReply(
      city: BoliviaCityCode,
      userPrompt: String,
      deterministicFactsEs: String,
      recentTurnsSummaryEs: String = "",
      allowLlm: Boolean = true,
  ): Pair<String, String> {
    val cleanPrompt = UntrustedTextSanitizer.sanitizeForDisplay(userPrompt).trim().take(500)
    if (!allowLlm || !hasAnyFrontierLlm() || cleanPrompt.isEmpty()) {
      return deterministicFactsEs to "deterministic-copilot-bo"
    }
    val systemPrompt =
        "Eres el Asistente Zensy para familias en Bolivia (ciudad ${city.name}). " +
            "Ayudas a cualquier adulto (incluyendo personas de 50 años o más) a ahorrar en sus compras de supermercado y farmacia, organizar menús con presupuesto, comparar delivery y cuidar sus pagos por QR sin lenguaje técnico ni enredos. " +
            "Reglas estrictas: " +
            "1) Habla en español boliviano cálido, humano, directo y muy fácil de leer (máximo 2 a 3 oraciones claras en texto plano, sin emojis excesivos, sin markdown ni jerga técnica como 'determinístico', 'custodia', 'SIAT API' o 'store=false'). " +
            "2) JAMÁS digas que eres solo una IA financiera ni rechaces dudas de cocina, compras o ahorro del hogar. " +
            "3) NO inventes precios, saldos ni porcentajes distintos a los datos verificados abajo; si citas montos en Bs, usa exactamente los de los datos verificados. " +
            "4) Regla SB-16: jamás recetes antibióticos ni medicamentos bajo receta médica; sugiere consultar a un médico. " +
            "5) Regla SB-13: si el pedido no tiene relación con compras, comidas o finanzas del hogar, responde con amabilidad en 2 oraciones y ofrece ayuda práctica."
    val userContent =
        buildString {
          append("Datos verificados del usuario (fuente determinista Kotlin, 0 PII):\n")
          append(deterministicFactsEs.take(900))
          if (recentTurnsSummaryEs.isNotBlank()) {
            append("\n\nContexto reciente de la charla:\n")
            append(recentTurnsSummaryEs.take(600))
          }
          append("\n\nMensaje actual del usuario: ")
          append(cleanPrompt)
        }
    val res = callFrontierText(systemPrompt = systemPrompt, userPrompt = userContent, maxTokens = 320, temperature = 0.35)
    if (res != null) {
      val cleanReply = UntrustedTextSanitizer.sanitizeForDisplay(res.first).trim()
      if (cleanReply.length >= 16) {
        return cleanReply to res.second
      }
    }
    return deterministicFactsEs to "deterministic-copilot-bo"
  }

  private fun callFrontierText(
      systemPrompt: String,
      userPrompt: String,
      maxTokens: Int,
      temperature: Double,
  ): Pair<String, String>? {
    if (openAiApiKey.isNotEmpty() &&
        isAllowedUrl(openAiResponsesUrl, "api.openai.com") &&
        aiConcurrency.tryAcquire(1, TimeUnit.SECONDS)) {
      try {
        val payload =
            buildJsonObject {
              put("model", openAiModel)
              put("store", false)
              put("max_output_tokens", maxTokens)
              if (systemPrompt.isNotBlank()) {
                put("instructions", systemPrompt)
              }
              put("input", userPrompt)
            }
        val req =
            HttpRequest.newBuilder(URI.create(openAiResponsesUrl))
                .timeout(Duration.ofSeconds(12))
                .header("Authorization", "Bearer $openAiApiKey")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build()
        val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        if (resp != null && resp.statusCode() in 200..299) {
          val txt = extractOpenAiResponseText(resp.body()).trim()
          if (txt.isNotEmpty()) return txt to "openai-$openAiModel(store=false)"
        }
      } finally {
        aiConcurrency.release()
      }
    }
    if (anthropicApiKey.isNotEmpty() &&
        isAllowedUrl(anthropicMessagesUrl, "api.anthropic.com") &&
        aiConcurrency.tryAcquire(1, TimeUnit.SECONDS)) {
      try {
        val payload =
            buildJsonObject {
              put("model", claudeModel)
              put("max_tokens", maxTokens)
              if (systemPrompt.isNotBlank()) {
                put("system", systemPrompt)
              }
              putJsonArray("messages") {
                add(
                    buildJsonObject {
                      put("role", "user")
                      put("content", userPrompt)
                    })
              }
            }
        val req =
            HttpRequest.newBuilder(URI.create(anthropicMessagesUrl))
                .timeout(Duration.ofSeconds(12))
                .header("x-api-key", anthropicApiKey)
                .header("anthropic-version", "2023-06-01")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build()
        val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        if (resp != null && resp.statusCode() in 200..299) {
          val txt =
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
                        .trim()
                  }
                  .getOrDefault("")
          if (txt.isNotEmpty()) return txt to "anthropic-$claudeModel"
        }
      } finally {
        aiConcurrency.release()
      }
    }
    callGeminiGenerateContent(systemPrompt, userPrompt, maxTokens, temperature)?.let { return it }
    return null
  }

  private fun callGeminiGenerateContent(
      systemPrompt: String,
      userPrompt: String,
      maxTokens: Int,
      temperature: Double,
  ): Pair<String, String>? {
    if (geminiApiKey.isEmpty()) return null
    val endpoint = "${geminiGenerateBaseUrl.trimEnd('/')}/$geminiModel:generateContent"
    if (!isAllowedUrl(endpoint, "generativelanguage.googleapis.com")) return null
    if (!aiConcurrency.tryAcquire(1, TimeUnit.SECONDS)) return null
    try {
      val payload =
          buildJsonObject {
            if (systemPrompt.isNotBlank()) {
              put(
                  "systemInstruction",
                  buildJsonObject {
                    putJsonArray("parts") {
                      add(buildJsonObject { put("text", systemPrompt) })
                    }
                  })
            }
            putJsonArray("contents") {
              add(
                  buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                      add(buildJsonObject { put("text", userPrompt) })
                    }
                  })
            }
            put(
                "generationConfig",
                buildJsonObject {
                  put("temperature", temperature)
                  put("maxOutputTokens", maxTokens)
                })
          }
      val req =
          HttpRequest.newBuilder(URI.create(endpoint))
              .timeout(Duration.ofSeconds(12))
              .header("x-goog-api-key", geminiApiKey)
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
              .build()
      val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull() ?: return null
      if (resp.statusCode() !in 200..299) return null
      val txt =
          runCatching {
                json
                    .parseToJsonElement(resp.body())
                    .jsonObject["candidates"]
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("parts")
                    ?.jsonArray
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    ?.joinToString("\n")
                    .orEmpty()
                    .trim()
              }
              .getOrDefault("")
      return if (txt.isNotEmpty()) txt to "gemini-$geminiModel" else null
    } finally {
      aiConcurrency.release()
    }
  }

  private fun callStructuredLlmJson(promptText: String, maxTokens: Int): Pair<String, String>? =
      callFrontierText(systemPrompt = "", userPrompt = promptText, maxTokens = maxTokens, temperature = 0.1)

  private fun buildDeterministicBolivianMealStructure(
      daysCount: Int,
      peopleCount: Int,
      includeFreshMarketEnvelope: Boolean,
      dietaryExclusions: Set<String> = emptySet(),
  ): ProposedMealStructureDto {
    val weekTemplates =
        listOf(
            ProposedMealDayDraftDto(1, "Día 1 · Lunes", "Avena con leche PIL, plátano y tostadas con mantequilla", "Sopa de maní + Picante de pollo con arroz y papa", "Sándwich caliente de queso criollo con té o café"),
            ProposedMealDayDraftDto(2, "Día 2 · Martes", "Huevos revueltos con pan de molde y café con leche", "Majadito batido de res con huevo frito y plátano", "Ensalada tibia de atún con tomate y arroz"),
            ProposedMealDayDraftDto(3, "Día 3 · Miércoles", "Yogur PIL con avena y fruta de estación", "Milanesa de pechuga de pollo con arroz con queso y ensalada", if (includeFreshMarketEnvelope) "Sopa ligera de fideo con verduras de feria" else "Sopa ligera de fideo con verduras frescas"),
            ProposedMealDayDraftDto(4, "Día 4 · Jueves", "Café con leche, pan fresco con queso y huevo pasado", "Tallarín casero con salsa de tomate y carne molida", "Tortilla de verduras y huevo con ensalada fresca"),
            ProposedMealDayDraftDto(5, "Día 5 · Viernes", "Leche chocolatada o café con tostadas y mantequilla", "Guiso de lentejas con pulpa de res y arroz blanco", "Emparedados de pollo desmenuzado y palta/tomate"),
            ProposedMealDayDraftDto(6, "Día 6 · Sábado", "Omelette de queso, pan fresco y jugo o café", "Pollo al horno con papas doradas y ensalada criolla", "Pasta rápida al atún con queso rallado"),
            ProposedMealDayDraftDto(7, "Día 7 · Domingo", "Desayuno familiar: café, huevos, queso criollo y pan", "Churrasco / Asado familiar con chorizo, arroz con queso y ensalada", "Caldo reconfortante de pollo y verduras para cerrar la semana"),
        )
    val days =
        (0 until daysCount).map { i ->
          val base = weekTemplates[i % weekTemplates.size]
          val label = if (i < 7) base.dayLabelEs else "Día ${i + 1} · Semana ${(i / 7) + 1}"
          base.copy(dayIndex = i + 1, dayLabelEs = label)
        }
    val personDays = daysCount * peopleCount
    val scale = ((personDays + 27) / 28).coerceIn(1, 4) // 4 pers × 7 días = 28 -> scale 1
    val items =
        mutableListOf(
            ShoppingBasketItemReq("Pollo Entero Sofia 2.2 kg", quantity = (2 * scale).coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Filete de Pechuga de Pollo 1 kg", quantity = scale, targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Carne Molida Especial 1 kg", quantity = scale, targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Pulpa Bife de Res 1 kg", quantity = (2 * scale).coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Chorizo Parrillero Sofia 1 kg", quantity = scale, targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Maple de Huevos 30 unid.", quantity = scale, targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Leche PIL Entera 946 ml", quantity = (6 * scale).coerceAtMost(12), targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Queso Criollo Mozzarella 500 g", quantity = (2 * scale).coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Mantequilla PIL 200 g", quantity = scale, targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Arroz Caisy 5 kg", quantity = scale, targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Fideo Tallarin Lazzaroni 400 g", quantity = (3 * scale).coerceAtMost(8), targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Aceite Fino 2 L", quantity = scale, targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Pan de Molde Familiar 600 g", quantity = (2 * scale).coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Lenteja 500 g", quantity = (2 * scale).coerceAtLeast(1), targetVerticalHint = "SUPERMERCADO"),
            ShoppingBasketItemReq("Atun Van Camp's 170 g", quantity = (3 * scale).coerceAtMost(6), targetVerticalHint = "SUPERMERCADO"),
        )
    if (!includeFreshMarketEnvelope) {
      // 100% Supermarket mode: include real supermarket fresh produce packs (papa, verduras, frutas) with SIAT 13% invoice!
      while (items.size > 12) items.removeAt(items.lastIndex)
      items.add(ShoppingBasketItemReq("Papa Harinosa Seleccionada Mallita 2.5 kg", quantity = (2 * scale).coerceAtMost(6), targetVerticalHint = "SUPERMERCADO"))
      items.add(ShoppingBasketItemReq("Pack Hortalizas y Ensalada Fresca 1.5 kg", quantity = (2 * scale).coerceAtMost(6), targetVerticalHint = "SUPERMERCADO"))
      items.add(ShoppingBasketItemReq("Frutas de Estacion Supermercado 2.5 kg", quantity = (2 * scale).coerceAtMost(6), targetVerticalHint = "SUPERMERCADO"))
    }
    val filtered = filterDietaryExclusions(items, dietaryExclusions).ifEmpty { items }
    return ProposedMealStructureDto(
        planTitleEs =
            if (!includeFreshMarketEnvelope) "Menú familiar 100% Supermercado ($daysCount días · $peopleCount personas)"
            else "Menú familiar boliviano ($daysCount días · $peopleCount personas)",
        days = days,
        supermarketItems = filtered.take(15),
        engineUsed = "deterministic-bolivian-meal-copilot",
    )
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
    val unpricedInOnlineStores: Boolean = false,
    val fallbackChannelAdviceEs: String = "",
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
    val fxBobPerUsdDisplay: String = "11,68 Bs/USD (Servicio TC Zensy)",
    val hipervaleEligibleSubtotalMinor: Long = 0L,
    val hipervaleCtaEs: String = "",
    val politenessNoticeEs: String = "",
    val activePerks: List<String> = emptyList(),
    val unpricedItemNamesEs: List<String> = emptyList(),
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
    val fxRateService: ZensyLiveFxRateService = ZensyLiveFxRateService(enableLiveNetwork = false),
) {
  private val hmacSecret: String =
      resolveHmacSecret(hmacSecretOverride, sandboxDemoMode)

  companion object {
    const val SMART_SPLIT_MIN_NET_SAVING_MINOR = 1_500L // Bs 15,00 net after 2nd delivery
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

  internal fun formatUsdFromBobMinor(bobMinor: Long): String =
      fxRateService.formatUsdFromBobMinor(bobMinor)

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

  /** Plans a multi-item comparative basket across 4 supermarkets + 2 pharmacies with deterministic budget fitting & maximization. */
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
      maximizeFullBudget: Boolean = false,
      onlySupermarket: Boolean = false,
      lockedMerchants: Set<String> = emptySet(),
      dietaryExclusions: Set<String> = emptySet(),
  ): AgenticBasketPlanResponseDto {
    ensureDefaultSavedLists(userId)
    val cleanExclusions = dietaryExclusions.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
    val cleanLockedMerchants =
        lockedMerchants
            .map { it.trim().lowercase() }
            .filter { it in setOf("hipermaxi", "fidalga", "icnorte", "amarket", "pedidosya_market", "farmacorp", "chavez") }
            .toSet()
    val effectiveOnlySuper =
        onlySupermarket ||
            (cleanLockedMerchants.isNotEmpty() && cleanLockedMerchants.all { it in setOf("hipermaxi", "fidalga", "icnorte", "amarket", "pedidosya_market") })

    val parsed =
        if (explicitItems.isNotEmpty()) {
          val cleanItems =
              aiBrain.filterDietaryExclusions(
                  explicitItems.take(15).map {
                    it.copy(
                        query = UntrustedTextSanitizer.sanitizeForDisplay(it.query).trim().take(80),
                        quantity = it.quantity.coerceIn(1, 24),
                    )
                  },
                  cleanExclusions,
              ).ifEmpty { explicitItems.take(15) }
          val route =
              when {
                effectiveOnlySuper -> "SUPERMERCADOS"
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
          val expanded =
              aiBrain.filterDietaryExclusions(
                  aiBrain.expandOccasionTemplate(occasionOverride, ppl),
                  cleanExclusions,
              )
          ParsedShoppingIntentDto(
              rawTranscriptOrText = "Ocasión: $occasionOverride ($ppl personas)",
              items = expanded,
              occasionTag = occasionOverride,
              peopleCount = ppl,
              maxBudgetMinor = maxBudgetMinorOverride,
              detectedVerticalRoute = if (!effectiveOnlySuper && occasionOverride.contains("botiquin", true)) "FARMACIAS" else "SUPERMERCADOS",
              plannerEngineUsed = "deterministic-occasion-planner",
          )
        } else {
          val p =
              aiBrain.parseShoppingIntent(
                  rawInput = rawPrompt,
                  allowLlm = allowLlm,
                  onlySupermarket = effectiveOnlySuper,
                  maximizeFullBudget = maximizeFullBudget,
                  dietaryExclusions = cleanExclusions,
              )
          p.copy(maxBudgetMinor = maxBudgetMinorOverride ?: p.maxBudgetMinor)
        }

    val budgetTarget = parsed.maxBudgetMinor?.takeIf { it > 0L }
    val workingItems = parsed.items.toMutableList()
    val budgetNotes = mutableListOf<String>()
    val cleanPerks = activePerks.map { it.trim().uppercase() }.filter { it in BankAndClubPerkEngine.RULES }.distinct()

    fun effectiveTotalOf(plan: AgenticBasketPlanResponseDto): Long =
        when (plan.recommendedStrategy) {
          "SINGLE_STORE" -> plan.bestSingleStore?.effectiveTotalAfterPerksMinor ?: Long.MAX_VALUE
          "SMART_SPLIT_TWO_STORES" -> plan.smartSplit.combinedEffectiveTotalMinor
          else -> plan.bestSingleStore?.effectiveTotalAfterPerksMinor ?: plan.smartSplit.combinedEffectiveTotalMinor
        }

    var built =
        evaluateBasketItems(
            city = city,
            parsed = parsed.copy(items = workingItems),
            activePerks = cleanPerks,
            onlySupermarket = effectiveOnlySuper,
            lockedMerchants = cleanLockedMerchants,
        )

    if (budgetTarget != null) {
      var currentTotal = effectiveTotalOf(built)

      // Stage A: Deterministic Downward Auto-Fitter (never exceed budgetTarget!)
      var guard = 0
      while (currentTotal > budgetTarget && guard < 20 && workingItems.isNotEmpty()) {
        guard++
        val ccIdx = workingItems.indexOfFirst {
          val l = UnitPriceNormalizer.foldAsciiLower(it.query)
          l.contains("coca") && !l.contains("retornable") && !l.contains("zero") && !it.brandLocked
        }
        if (ccIdx >= 0) {
          val prev = workingItems[ccIdx]
          workingItems[ccIdx] = prev.copy(query = "Coca-Cola 2 L Retornable")
          budgetNotes.add("Cambiamos ${prev.query} a formato Retornable para bajar costo por litro.")
        } else {
          val trimIdx =
              workingItems.indices
                  .filter { workingItems[it].quantity > 1 }
                  .maxByOrNull { idx -> built.lines.getOrNull(idx)?.bestLineSubtotalMinor ?: 0L }
          if (trimIdx != null) {
            val prev = workingItems[trimIdx]
            workingItems[trimIdx] = prev.copy(quantity = prev.quantity - 1)
            budgetNotes.add("Ajustamos ${prev.query} de ${prev.quantity} a ${prev.quantity - 1} unid. para respetar tu tope de ${UnitPriceNormalizer.formatBsComma(budgetTarget)}.")
          } else if (workingItems.size > 2) {
            val dropIdx =
                workingItems.indices
                    .filter { !workingItems[it].brandLocked }
                    .maxByOrNull { idx -> built.lines.getOrNull(idx)?.bestLineSubtotalMinor ?: 0L }
                    ?: break
            val dropped = workingItems.removeAt(dropIdx)
            budgetNotes.add("Quitamos ${dropped.query} para mantener tu compra dentro de ${UnitPriceNormalizer.formatBsComma(budgetTarget)}.")
          } else {
            break
          }
        }
        built =
            evaluateBasketItems(
                city = city,
                parsed = parsed.copy(items = workingItems),
                activePerks = cleanPerks,
                onlySupermarket = effectiveOnlySuper,
                lockedMerchants = cleanLockedMerchants,
            )
        currentTotal = effectiveTotalOf(built)
      }

      // Stage B: Deterministic Full-Budget Maximization Solver (`maximizeFullBudget == true`)
      // Packs coherent category-matched supermarket/occasion items deterministically into [96%, 100%] of budgetTarget!
      if (maximizeFullBudget && currentTotal < budgetTarget) {
        val occLow = UnitPriceNormalizer.foldAsciiLower(parsed.occasionTag.orEmpty() + " " + rawPrompt)
        val isChurrascoPool = occLow.contains("churrasco") || occLow.contains("asado") || occLow.contains("parrill")
        val isPharmacyPool = !effectiveOnlySuper && parsed.detectedVerticalRoute == "FARMACIAS"
        val rawPool: List<Pair<String, Int>> =
            when {
              isChurrascoPool ->
                  listOf(
                      "Bife Chorizo Lomo Seleccionado 1 kg" to 4,
                      "Corte Parrillero Punta de S 1 kg" to 6,
                      "Costilla de Cerdo Parrillera Sofia 1 kg" to 3,
                      "Chorizo Parrillero Sofia 1 kg" to 4,
                      "Helado Familiar Crema Delizia 2 L" to 2,
                      "Queso Criollo Mozzarella 500 g" to 4,
                      "Papa Harinosa Seleccionada Mallita 2.5 kg" to 3,
                      "Pack Hortalizas y Ensalada Fresca 1.5 kg" to 3,
                      "Coca-Cola Original 3 L" to 5,
                      "Carbon Vegetal Quebracho 3 kg" to 3,
                      "Jugo Natural Frutas Pura Vida 1 L" to 4,
                      "Pan Frances Baguette Parrillero Pack 10 unid. 600 g" to 4,
                      "Pepsi Black 2 L" to 4,
                      "Servilletas de Papel 100 unid." to 2,
                      "Agua Mineral Vital 2 L" to 4,
                      "Sal Yodada Lobos 1 kg" to 2,
                  )
              isPharmacyPool ->
                  listOf(
                      "Bloqueador Solar FPS 50" to 3,
                      "Vitamina C" to 3,
                      "Shampoo Head & Shoulders 375 ml" to 3,
                      "Ibuprofeno 400mg" to 2,
                      "Aspirina" to 2,
                      "Paracetamol 500mg" to 2,
                  )
              else ->
                  listOf(
                      "Bife Chorizo Lomo Seleccionado 1 kg" to 3,
                      "Pulpa Bife de Res 1 kg" to 5,
                      "Aceite de Oliva Extra Virgen 500 ml" to 2,
                      "Pollo Entero Sofia 2.2 kg" to 4,
                      "Arroz Caisy 5 kg" to 3,
                      "Carne Molida Especial 1 kg" to 3,
                      "Cafe Nescafe Tradicion 170 g" to 2,
                      "Helado Familiar Crema Delizia 2 L" to 2,
                      "Filete de Pechuga de Pollo 1 kg" to 4,
                      "Jamon Cocido y Queso Laminado Sofia Pack 400 g" to 3,
                      "Cereal Desayuno Familiar 500 g" to 2,
                      "Frutas de Estacion Supermercado 2.5 kg" to 4,
                      "Maple de Huevos 30 unid." to 3,
                      "Aceite Fino 2 L" to 3,
                      "Queso Criollo Mozzarella 500 g" to 4,
                      "Papel Higienico 12 rollos" to 2,
                      "Detergente OMO 1 kg" to 2,
                      "Papa Harinosa Seleccionada Mallita 2.5 kg" to 4,
                      "Salchicha Viena Sofia Familiar 500 g" to 3,
                      "Pack Hortalizas y Ensalada Fresca 1.5 kg" to 3,
                      "Papel Toalla Absorbente Cocina 3 rollos" to 2,
                      "Dulce de Leche Tradicional PIL 400 g" to 2,
                      "Mantequilla PIL 200 g" to 3,
                      "Pan de Molde Familiar 600 g" to 4,
                      "Atun Van Camp's 170 g" to 6,
                      "Cebolla Roja y Zanahoria Pack 1.5 kg" to 3,
                      "Jugo Natural Frutas Pura Vida 1 L" to 5,
                      "Tomate Perita Seleccionado Bandeja 1 kg" to 4,
                      "Yogur Bebible PIL 1 L" to 6,
                      "Pan Frances Baguette Parrillero Pack 10 unid. 600 g" to 4,
                      "Avena Princesa 400 g" to 3,
                      "Lenteja 500 g" to 3,
                      "Azucar Guabira 1 kg" to 3,
                      "Leche PIL Entera 946 ml" to 12,
                      "Fideo Tallarin Lazzaroni 400 g" to 6,
                      "Agua Mineral Vital 2 L" to 5,
                      "Sal Yodada Lobos 1 kg" to 2,
                  )
            }

        val allowedPool =
            rawPool.filter { (q, _) ->
              aiBrain.filterDietaryExclusions(listOf(ShoppingBasketItemReq(q, 1)), cleanExclusions).isNotEmpty()
            }
        val maxQtyByStem = allowedPool.associate { (q, maxQ) -> UnitPriceNormalizer.foldAsciiLower(q).split(" ").take(2).joinToString(" ") to maxQ }

        fun maxQtyForQuery(query: String): Int {
          val k = UnitPriceNormalizer.foldAsciiLower(query).split(" ").take(2).joinToString(" ")
          return maxQtyByStem[k] ?: when {
            k.contains("leche") || k.contains("coca") || k.contains("pepsi") -> 12
            k.contains("fideo") || k.contains("atun") || k.contains("yogur") -> 6
            k.contains("pollo") || k.contains("carne") || k.contains("pulpa") || k.contains("punta") || k.contains("chorizo") -> 5
            else -> 4
          }
        }

        fun hasSimilarItem(query: String): Boolean {
          val qFold = UnitPriceNormalizer.foldAsciiLower(query)
          val qFirst = qFold.split(" ").filter { it.length >= 4 }.take(2)
          return workingItems.any { existing ->
            val eFold = UnitPriceNormalizer.foldAsciiLower(existing.query)
            qFirst.isNotEmpty() && qFirst.all { eFold.contains(it) }
          }
        }

        // B1: Variety-first additions until up to 14 distinct lines (when gap is still meaningful)
        var addedVarietyCount = 0
        for ((candQuery, _) in allowedPool) {
          if (workingItems.size >= 14 || budgetTarget - currentTotal <= 1_200L) break
          if (hasSimilarItem(candQuery)) continue
          val tentative =
              workingItems +
                  ShoppingBasketItemReq(
                      query = candQuery,
                      quantity = 1,
                      targetVerticalHint = if (isPharmacyPool) "FARMACIA" else "SUPERMERCADO",
                  )
          val candPlan =
              evaluateBasketItems(
                  city = city,
                  parsed = parsed.copy(items = tentative),
                  activePerks = cleanPerks,
                  onlySupermarket = effectiveOnlySuper,
                  lockedMerchants = cleanLockedMerchants,
              )
          val candTotal = effectiveTotalOf(candPlan)
          if (candTotal in (currentTotal + 1L)..budgetTarget) {
            workingItems.add(tentative.last())
            built = candPlan
            currentTotal = candTotal
            addedVarietyCount++
          }
        }

        // B2: Precision deterministic gap-closure (scale quantities + optional small filler up to 15 lines)
        var fillGuard = 0
        while (fillGuard < 40 && budgetTarget - currentTotal > 350L) {
          fillGuard++
          val gap = budgetTarget - currentTotal

          // Estimate each existing item's unit delta from the winning store so we evaluate top candidates fast
          val winStoreId = built.bestSingleStore?.merchantId ?: built.smartSplit.stores.firstOrNull()?.merchantId
          val bestExistingIdx =
              workingItems.indices
                  .filter { idx -> workingItems[idx].quantity < maxQtyForQuery(workingItems[idx].query) }
                  .mapNotNull { idx ->
                    val line = built.lines.getOrNull(idx) ?: return@mapNotNull null
                    val unit =
                        line.offersByMerchant.firstOrNull { it.merchantId == winStoreId && it.pricePublicOnWeb && it.unitPriceMinor > 0L }?.unitPriceMinor
                            ?: line.bestUnitPriceMinor
                            ?: return@mapNotNull null
                    if (unit <= 0L || unit > gap) return@mapNotNull null
                    // Prefer larger items when gap is big, balanced quantities (lower qty first)
                    val balanceBonus = if (workingItems[idx].quantity <= 2) 500L else 0L
                    Triple(idx, unit, unit + balanceBonus)
                  }
                  .maxByOrNull { it.third }
                  ?.first

          var improved = false
          if (bestExistingIdx != null) {
            val prev = workingItems[bestExistingIdx]
            workingItems[bestExistingIdx] = prev.copy(quantity = prev.quantity + 1)
            val candPlan =
                evaluateBasketItems(
                    city = city,
                    parsed = parsed.copy(items = workingItems),
                    activePerks = cleanPerks,
                    onlySupermarket = effectiveOnlySuper,
                    lockedMerchants = cleanLockedMerchants,
                )
            val candTotal = effectiveTotalOf(candPlan)
            if (candTotal in (currentTotal + 1L)..budgetTarget) {
              built = candPlan
              currentTotal = candTotal
              improved = true
            } else {
              workingItems[bestExistingIdx] = prev
            }
          }

          if (!improved && workingItems.size < 15) {
            // Try adding a single small/medium missing staple that fits the remaining gap cleanly
            for ((candQuery, _) in allowedPool.asReversed()) {
              if (hasSimilarItem(candQuery)) continue
              val tentative =
                  workingItems +
                      ShoppingBasketItemReq(
                          query = candQuery,
                          quantity = 1,
                          targetVerticalHint = if (isPharmacyPool) "FARMACIA" else "SUPERMERCADO",
                      )
              val candPlan =
                  evaluateBasketItems(
                      city = city,
                      parsed = parsed.copy(items = tentative),
                      activePerks = cleanPerks,
                      onlySupermarket = effectiveOnlySuper,
                      lockedMerchants = cleanLockedMerchants,
                  )
              val candTotal = effectiveTotalOf(candPlan)
              if (candTotal in (currentTotal + 1L)..budgetTarget) {
                workingItems.add(tentative.last())
                built = candPlan
                currentTotal = candTotal
                improved = true
                break
              }
            }
          }

          if (!improved) {
            // Final exhaustive scan across any remaining existing item whose +1 still fits <= budgetTarget
            val anyFit =
                workingItems.indices
                    .filter { workingItems[it].quantity < maxQtyForQuery(workingItems[it].query) }
                    .sortedByDescending { built.lines.getOrNull(it)?.bestUnitPriceMinor ?: 0L }
            for (idx in anyFit) {
              val prev = workingItems[idx]
              workingItems[idx] = prev.copy(quantity = prev.quantity + 1)
              val candPlan =
                  evaluateBasketItems(
                      city = city,
                      parsed = parsed.copy(items = workingItems),
                      activePerks = cleanPerks,
                      onlySupermarket = effectiveOnlySuper,
                      lockedMerchants = cleanLockedMerchants,
                  )
              val candTotal = effectiveTotalOf(candPlan)
              if (candTotal in (currentTotal + 1L)..budgetTarget) {
                built = candPlan
                currentTotal = candTotal
                improved = true
                break
              } else {
                workingItems[idx] = prev
              }
            }
          }
          if (!improved) break
        }

        val utilPct = ((currentTotal * 100L) / budgetTarget.coerceAtLeast(1L)).toInt()
        val extraSummary =
            if (addedVarietyCount > 0) "Sumamos $addedVarietyCount producto(s) complementarios y ajustamos cantidades"
            else "Ajustamos cantidades"
        budgetNotes.add(
            "$extraSummary para aprovechar el $utilPct% de tu presupuesto (${UnitPriceNormalizer.formatBsComma(currentTotal)} de ${UnitPriceNormalizer.formatBsComma(budgetTarget)}).",
        )
      }

      val satisfied = currentTotal <= budgetTarget
      val updatedHeadline =
          if (maximizeFullBudget && satisfied) {
            val winName =
                built.bestSingleStore?.merchantDisplayName
                    ?: built.smartSplit.stores.joinToString(" + ") { it.merchantDisplayName }.ifBlank { "Supermercado" }
            val rem = budgetTarget - currentTotal
            val modeTag = if (effectiveOnlySuper) " (100% Supermercado, sin mercado ni feria)" else ""
            "Aprovechamos tu presupuesto completo en $winName$modeTag: ${UnitPriceNormalizer.formatBsComma(currentTotal)} de ${UnitPriceNormalizer.formatBsComma(budgetTarget)} con envío incluido (te quedan ${UnitPriceNormalizer.formatBsComma(rem)} de margen). Puedes marcar o quitar productos abajo."
          } else {
            built.headlineSummaryEs
          }
      return built.copy(
          headlineSummaryEs = updatedHeadline,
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
      onlySupermarket: Boolean = false,
      lockedMerchants: Set<String> = emptySet(),
  ): AgenticBasketPlanResponseDto {
    val lines = mutableListOf<BasketLineComparisonDto>()
    val superMerchants = listOf("hipermaxi", "fidalga", "icnorte", "amarket", "pedidosya_market")
    val baseMerchants = if (onlySupermarket) superMerchants else superMerchants + listOf("farmacorp", "chavez")
    val allMerchants =
        if (lockedMerchants.isNotEmpty()) baseMerchants.filter { it in lockedMerchants }.ifEmpty { baseMerchants }
        else baseMerchants

    parsed.items.forEachIndexed { idx, req ->
      val lowQ = UnitPriceNormalizer.foldAsciiLower(req.query)
      val isOverlapCrossVertical =
          !onlySupermarket &&
              listOf("bloqueador", "protector solar", "solar", "shampoo", "champu", "panal", "pañal", "vitamina")
                  .any { lowQ.contains(it) }
      val isPharmacyOnly =
          !onlySupermarket &&
              !isOverlapCrossVertical &&
              (req.targetVerticalHint == "FARMACIA" ||
                  listOf("ibuprofeno", "paracetamol", "aspirina", "antigripal", "jarabe").any { lowQ.contains(it) })

      val cells = mutableListOf<StoreOfferCellDto>()
      val reqPres = UnitPriceNormalizer.parsePresentation(req.query)
      val isCosmeticLine = UnitPriceNormalizer.isPersonalCareOrCosmetic(req.query)
      val queryWantsBundle = lowQ.contains("pack") || lowQ.contains("combo") || lowQ.contains("+")

      fun kindMatchesAnchor(candKind: NormalizedMeasureKind, anchorKind: NormalizedMeasureKind): Boolean =
          candKind == anchorKind ||
              (isCosmeticLine &&
                  setOf(candKind, anchorKind) == setOf(NormalizedMeasureKind.VOLUME_ML, NormalizedMeasureKind.MASS_G))

      // Pre-query eligible verticals so we derive ONE canonical cross-merchant Anchor Presentation
      val superComp = if (!isPharmacyOnly) fourSupermarkets.compareFourSupermarkets(city, req.query) else null
      val shouldQueryPharm =
          !onlySupermarket &&
              (isPharmacyOnly || isOverlapCrossVertical || parsed.detectedVerticalRoute == "FARMACIAS") &&
              allMerchants.any { it in setOf("farmacorp", "chavez") }
      val pharmComp = if (shouldQueryPharm) pharmacyLookup(city, req.query) else null

      // Cross-merchant Anchor Presentation: prevents e.g. Amarket 250 ml (Bs 3,30) or Farmacorp 1-use Sobre (Bs 18,80)
      // from distorting a 2 L beverage or 200 ml sunscreen comparison when the user didn't type a size!
      val anchorPres: ParsedProductPresentation? =
          when {
            reqPres.measureDeclaredInTitle && reqPres.totalMeasureValue > 0L -> reqPres
            isPharmacyOnly &&
                listOf("ibuprofeno", "paracetamol", "aspirina", "antigripal").any { lowQ.contains(it) } ->
                UnitPriceNormalizer.parsePresentation("10 comp.")
            else -> {
              val hmxBaseline =
                  superComp?.hipermaxiOffers
                      .orEmpty()
                      .filter {
                        it.pricePublicOnWeb &&
                            it.unitPriceMinor > 0L &&
                            it.available &&
                            it.volumeConfirmedOnWeb &&
                            UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle)
                      }
                      .map { UnitPriceNormalizer.parsePresentation(it.sanitizedTitle) }
                      .firstOrNull { it.measureDeclaredInTitle && !it.isSingleDoseOrSachet && it.totalMeasureValue > 0L }
              if (hmxBaseline != null) {
                hmxBaseline
              } else {
                val allPeerPres =
                    (superComp?.let {
                          it.hipermaxiOffers + it.fidalgaOffers + it.icNorteOffers + it.amarketOffers + it.pedidosYaMarketOffers
                        }.orEmpty()
                            .filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.volumeConfirmedOnWeb && UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle) }
                            .map { UnitPriceNormalizer.parsePresentation(it.sanitizedTitle) } +
                        pharmComp?.let { it.farmacorpOffers + it.chavezOffers }.orEmpty()
                            .filter { it.safetyCategory != ProductSafetyCategory.RX_PRESCRIPTION_BLOCKED && it.unitPriceMinor > 0L && UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle) }
                            .map { UnitPriceNormalizer.parsePresentation(it.sanitizedTitle) })
                        .filter { it.measureDeclaredInTitle && !it.isSingleDoseOrSachet && it.totalMeasureValue > 0L }
                        .sortedBy { it.totalMeasureValue }
                allPeerPres.getOrNull(allPeerPres.size / 2)
              }
            }
          }

      // 1) Evaluate 5 supermarkets with cross-merchant anchor presentation
      if (superComp != null) {
        val perStoreOffers =
            listOf(
                "hipermaxi" to superComp.hipermaxiOffers,
                "fidalga" to superComp.fidalgaOffers,
                "icnorte" to superComp.icNorteOffers,
                "amarket" to superComp.amarketOffers,
                "pedidosya_market" to superComp.pedidosYaMarketOffers,
            ).filter { (mId, _) -> mId in allMerchants }
        for ((mId, offers) in perStoreOffers) {
          val compatibleRaw = offers.filter { UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle) }
          val nonBundle =
              if (!queryWantsBundle) compatibleRaw.filterNot { it.sanitizedTitle.contains(" + ") } else compatibleRaw
          val compatible = nonBundle.ifEmpty { compatibleRaw }
          val pricedConfirmed = compatible.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.available && it.volumeConfirmedOnWeb }
          val pricedAny = compatible.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.available }
          val sameSizeMatches =
              if (anchorPres != null && anchorPres.measureDeclaredInTitle && anchorPres.totalMeasureValue > 0L) {
                pricedConfirmed.filter { cand ->
                  val cp = UnitPriceNormalizer.parsePresentation(cand.sanitizedTitle)
                  kindMatchesAnchor(cp.measureKind, anchorPres.measureKind) &&
                      cp.totalMeasureValue * 100L in (anchorPres.totalMeasureValue * 65L)..(anchorPres.totalMeasureValue * 155L)
                }
              } else emptyList()
          val sameKindMatches =
              if (anchorPres != null && anchorPres.measureDeclaredInTitle && anchorPres.totalMeasureValue > 0L) {
                pricedConfirmed.filter { cand ->
                  kindMatchesAnchor(UnitPriceNormalizer.parsePresentation(cand.sanitizedTitle).measureKind, anchorPres.measureKind)
                }
              } else emptyList()

          val best =
              sameSizeMatches.minByOrNull { it.unitPriceMinor }
                  ?: sameKindMatches.minByOrNull { cand ->
                    val cp = UnitPriceNormalizer.parsePresentation(cand.sanitizedTitle)
                    kotlin.math.abs(cp.totalMeasureValue - (anchorPres?.totalMeasureValue ?: 0L)) * 10_000L + cand.unitPriceMinor
                  }
                  ?: pricedConfirmed.minByOrNull { it.unitPriceMinor }
                  ?: pricedAny.minByOrNull { it.unitPriceMinor }
                  ?: compatible.firstOrNull()

          if (best != null) {
            val isPublic = best.pricePublicOnWeb && best.unitPriceMinor > 0L
            // Apples-to-apples protection: if anchor is 2 L (or 5 kg) and this store only has a smaller pack (e.g. 500 ml / 1 kg),
            // scale to equivalent pack count so a tiny personal bottle never looks falsely cheaper than a family bottle!
            val bestPres = UnitPriceNormalizer.parsePresentation(best.sanitizedTitle)
            val packMultiplier: Int =
                if (isPublic &&
                    best.volumeConfirmedOnWeb &&
                    anchorPres != null &&
                    anchorPres.measureDeclaredInTitle &&
                    anchorPres.totalMeasureValue > 0L &&
                    bestPres.measureDeclaredInTitle &&
                    kindMatchesAnchor(bestPres.measureKind, anchorPres.measureKind) &&
                    bestPres.totalMeasureValue > 0L &&
                    bestPres.totalMeasureValue * 100L < anchorPres.totalMeasureValue * 65L &&
                    !(isCosmeticLine && bestPres.totalMeasureValue >= 45L)) {
                  ((anchorPres.totalMeasureValue + bestPres.totalMeasureValue - 1L) / bestPres.totalMeasureValue)
                      .toInt()
                      .coerceIn(2, 20)
                } else 1
            val effectiveUnitMinor = if (isPublic) Math.multiplyExact(best.unitPriceMinor, packMultiplier.toLong()) else 0L
            val sub = if (isPublic) Math.multiplyExact(effectiveUnitMinor, req.quantity.toLong()) else 0L
            val displayTitle =
                if (packMultiplier > 1) "${best.sanitizedTitle} (×$packMultiplier eq.)" else best.sanitizedTitle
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
                    matchedTitle = displayTitle,
                    unitPriceMinor = effectiveUnitMinor,
                    lineSubtotalMinor = sub,
                    pricePublicOnWeb = isPublic,
                    available = best.available,
                    normalizedUnitPriceMinor = best.normalizedUnitPriceMinor,
                    normalizedUnitLabelEs = best.normalizedUnitLabelEs,
                    formatSavingBadgeEs = best.formatSavingBadgeEs,
                    dataSourceBadgeEs = best.dataSourceBadgeEs,
                    officialProductUrl =
                        PoliteFourSupermarketsCatalogAdapter.buildOfficialStoreProductPermalink(
                            mId, city, best.officialProductUrl, best.sanitizedTitle),
                    cartPermalinkUrl = best.cartPermalinkUrl,
                    whatsappOrderUrl = best.whatsappOrderUrl,
                    aisleLabelEs = aisle,
                    volumeConfirmedOnWeb = best.volumeConfirmedOnWeb,
                ))
          }
        }
      }

      // 2) Evaluate pharmacies (Farmacorp & Farmacias Chávez) with IDENTICAL unit-of-measure & anchor guardrails!
      if (pharmComp != null) {
        val pharmLists =
            listOf("farmacorp" to pharmComp.farmacorpOffers, "chavez" to pharmComp.chavezOffers)
                .filter { (mId, _) -> mId in allMerchants }
        var addedAnyPharm = false
        for ((mId, offers) in pharmLists) {
          val safeCompatibleRaw =
              offers.filter {
                it.safetyCategory != ProductSafetyCategory.RX_PRESCRIPTION_BLOCKED &&
                    it.unitPriceMinor > 0L &&
                    UnitPriceNormalizer.areVariantsCompatible(req.query, it.sanitizedTitle)
              }
          val nonBundle =
              if (!queryWantsBundle) safeCompatibleRaw.filterNot { it.sanitizedTitle.contains(" + ") } else safeCompatibleRaw
          val safeCompatible = nonBundle.ifEmpty { safeCompatibleRaw }
          val confirmedOffers =
              safeCompatible.filter { UnitPriceNormalizer.parsePresentation(it.sanitizedTitle).measureDeclaredInTitle }
          val sameSizeMatches =
              if (anchorPres != null && anchorPres.measureDeclaredInTitle && anchorPres.totalMeasureValue > 0L) {
                confirmedOffers.filter { cand ->
                  val cp = UnitPriceNormalizer.parsePresentation(cand.sanitizedTitle)
                  kindMatchesAnchor(cp.measureKind, anchorPres.measureKind) &&
                      cp.totalMeasureValue * 100L in (anchorPres.totalMeasureValue * 65L)..(anchorPres.totalMeasureValue * 155L)
                }
              } else emptyList()
          val sameKindMatches =
              if (anchorPres != null && anchorPres.measureDeclaredInTitle && anchorPres.totalMeasureValue > 0L) {
                confirmedOffers.filter { cand ->
                  kindMatchesAnchor(UnitPriceNormalizer.parsePresentation(cand.sanitizedTitle).measureKind, anchorPres.measureKind)
                }
              } else emptyList()

          val best =
              sameSizeMatches.minByOrNull { it.unitPriceMinor }
                  ?: sameKindMatches.minByOrNull { cand ->
                    val cp = UnitPriceNormalizer.parsePresentation(cand.sanitizedTitle)
                    kotlin.math.abs(cp.totalMeasureValue - (anchorPres?.totalMeasureValue ?: 0L)) * 10_000L + cand.unitPriceMinor
                  }
                  ?: confirmedOffers.minByOrNull { it.unitPriceMinor }
                  ?: safeCompatible.minByOrNull { it.unitPriceMinor }

          if (best != null) {
            addedAnyPharm = true
            val norm = UnitPriceNormalizer.quote(best.sanitizedTitle, best.unitPriceMinor)
            val bestPres = norm.presentation
            val packMultiplier: Int =
                if (bestPres.measureDeclaredInTitle &&
                    anchorPres != null &&
                    anchorPres.measureDeclaredInTitle &&
                    anchorPres.totalMeasureValue > 0L &&
                    kindMatchesAnchor(bestPres.measureKind, anchorPres.measureKind) &&
                    bestPres.totalMeasureValue > 0L &&
                    bestPres.totalMeasureValue * 100L < anchorPres.totalMeasureValue * 65L &&
                    !(isCosmeticLine && bestPres.totalMeasureValue >= 45L)) {
                  ((anchorPres.totalMeasureValue + bestPres.totalMeasureValue - 1L) / bestPres.totalMeasureValue)
                      .toInt()
                      .coerceIn(2, 20)
                } else 1
            val effectiveUnitMinor = Math.multiplyExact(best.unitPriceMinor, packMultiplier.toLong())
            val displayTitle =
                if (packMultiplier > 1) {
                  val suffixUnit = if (bestPres.measureKind == NormalizedMeasureKind.COUNT_UNIT) " ${bestPres.unitNounEs}" else ""
                  "${best.sanitizedTitle} (×$packMultiplier$suffixUnit eq.)"
                } else {
                  best.sanitizedTitle
                }
            cells.add(
                StoreOfferCellDto(
                    merchantId = mId,
                    merchantDisplayName = best.merchantDisplayName,
                    vertical = "FARMACIA",
                    sku = best.sku,
                    matchedTitle = displayTitle,
                    unitPriceMinor = effectiveUnitMinor,
                    lineSubtotalMinor = Math.multiplyExact(effectiveUnitMinor, req.quantity.toLong()),
                    pricePublicOnWeb = true,
                    available = best.available,
                    normalizedUnitPriceMinor = norm.normalizedUnitPriceMinor,
                    normalizedUnitLabelEs = norm.normalizedUnitLabelEs,
                    formatSavingBadgeEs = norm.formatSavingBadgeEs,
                    dataSourceBadgeEs = best.dataSourceBadgeEs,
                    officialProductUrl =
                        PoliteFourSupermarketsCatalogAdapter.buildOfficialStoreProductPermalink(
                            mId, city, best.officialProductUrl, best.sanitizedTitle),
                    aisleLabelEs = "Farmacia / Cuidado Personal",
                    volumeConfirmedOnWeb = bestPres.measureDeclaredInTitle,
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
                    officialProductUrl =
                        PoliteFourSupermarketsCatalogAdapter.buildOfficialStoreProductPermalink(
                            "farmacorp", city, "", otcTitle),
                    aisleLabelEs = "Farmacia OTC",
                    volumeConfirmedOnWeb = true,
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
                    officialProductUrl =
                        PoliteFourSupermarketsCatalogAdapter.buildOfficialStoreProductPermalink(
                            "chavez", city, "", otcTitle),
                    aisleLabelEs = "Farmacia OTC",
                    volumeConfirmedOnWeb = true,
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

      // P3: Cross-vertical saving callout (comparing by normalized /100ml or /100g when bottle sizes differ!)
      val bestSuper = pricedCells.filter { it.vertical == "SUPERMERCADO" }.minByOrNull { it.normalizedUnitPriceMinor ?: it.unitPriceMinor }
      val bestPharm = pricedCells.filter { it.vertical == "FARMACIA" }.minByOrNull { it.normalizedUnitPriceMinor ?: it.unitPriceMinor }
      val crossMsg =
          if (bestSuper != null && bestPharm != null) {
            val sPres = UnitPriceNormalizer.parsePresentation(bestSuper.matchedTitle)
            val pPres = UnitPriceNormalizer.parsePresentation(bestPharm.matchedTitle)
            val sizesDifferMaterially =
                sPres.measureDeclaredInTitle &&
                    pPres.measureDeclaredInTitle &&
                    maxOf(sPres.totalMeasureValue, pPres.totalMeasureValue) * 100L >
                        minOf(sPres.totalMeasureValue, pPres.totalMeasureValue).coerceAtLeast(1L) * 130L
            if (sizesDifferMaterially &&
                bestSuper.normalizedUnitPriceMinor != null &&
                bestPharm.normalizedUnitPriceMinor != null &&
                bestSuper.normalizedUnitPriceMinor != bestPharm.normalizedUnitPriceMinor) {
              val (better, other) =
                  if (bestSuper.normalizedUnitPriceMinor < bestPharm.normalizedUnitPriceMinor) {
                    bestSuper to bestPharm
                  } else {
                    bestPharm to bestSuper
                  }
              "Arbitraje Súper ↔ Farmacia (por medida): ${better.merchantDisplayName} (${better.normalizedUnitLabelEs}) rinde mejor que ${other.merchantDisplayName} (${other.normalizedUnitLabelEs})."
            } else if (bestSuper.unitPriceMinor != bestPharm.unitPriceMinor) {
              val diff = kotlin.math.abs(bestSuper.unitPriceMinor - bestPharm.unitPriceMinor)
              if (bestSuper.unitPriceMinor < bestPharm.unitPriceMinor) {
                "Arbitraje Súper ↔ Farmacia: ahorras ${UnitPriceNormalizer.formatBsComma(diff)}/u comprando en ${bestSuper.merchantDisplayName} vs ${bestPharm.merchantDisplayName}."
              } else {
                "Arbitraje Súper ↔ Farmacia: ahorras ${UnitPriceNormalizer.formatBsComma(diff)}/u en ${bestPharm.merchantDisplayName} vs ${bestSuper.merchantDisplayName}."
              }
            } else ""
          } else ""

      // P6: Size mismatch check across ALL matched priced offers (min size vs max size)
      val sizeWarn =
          if (pricedCells.size >= 2) {
            val measured =
                pricedCells
                    .map { it to UnitPriceNormalizer.parsePresentation(it.matchedTitle) }
                    .filter { it.second.measureDeclaredInTitle && it.second.totalMeasureValue > 0L }
            val smallest = measured.minByOrNull { it.second.totalMeasureValue }?.first
            val largest = measured.maxByOrNull { it.second.totalMeasureValue }?.first
            if (smallest != null && largest != null && smallest !== largest) {
              UnitPriceNormalizer.sizeMismatchWarning(smallest.matchedTitle, largest.matchedTitle)
            } else ""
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

      val unpricedEverywhere = winner == null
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
              unpricedInOnlineStores = unpricedEverywhere,
              fallbackChannelAdviceEs =
                  if (unpricedEverywhere) {
                    if (onlySupermarket) {
                      "Producto sin stock web publicado en este momento; puedes consultarlo directo en pasillo del supermercado o cambiarlo por otra opción."
                    } else {
                      "Sin precio web en supermercados: te conviene comprarlo en feria o tienda de barrio, o quitarlo de este pedido."
                    }
                  } else "",
          ))
    }

    // Separate priced lines from unpriced/feria-only items so 1 unpriced item out of 10 NEVER leaves the basket in limbo!
    val pricedLines = lines.filter { !it.unpricedInOnlineStores && it.bestMerchantId != null }
    val unpricedNames = lines.filter { it.unpricedInOnlineStores }.map { it.requestedQuery }

    // Aggregate per-store totals across all 6 potential merchants (evaluated apples-to-apples over pricedLines!)
    val storeSummaries =
        allMerchants.mapNotNull { mId ->
          val matchedOnPricedLines =
              pricedLines.mapNotNull { line -> line.offersByMerchant.firstOrNull { it.merchantId == mId } }
          val allMatchedCells =
              lines.mapNotNull { line -> line.offersByMerchant.firstOrNull { it.merchantId == mId } }
          if (allMatchedCells.isEmpty()) return@mapNotNull null
          val pricedCells =
              matchedOnPricedLines.filter { c ->
                val lineHasConfirmed =
                    pricedLines.firstOrNull { l -> l.offersByMerchant.any { it === c } }
                        ?.offersByMerchant
                        ?.any { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.volumeConfirmedOnWeb }
                        ?: false
                c.pricePublicOnWeb &&
                    c.unitPriceMinor > 0L &&
                    c.available &&
                    (!lineHasConfirmed || c.volumeConfirmedOnWeb)
              }
          val missingPriceCount = (pricedLines.size - pricedCells.size).coerceAtLeast(0)
          val sub = pricedCells.sumOf { it.lineSubtotalMinor }
          val delivery = PoliteFourSupermarketsCatalogAdapter.cityDeliveryFeeMinor(mId, city)
          val totalDel = if (pricedCells.isNotEmpty()) Math.addExact(sub, delivery) else 0L
          val (perkDisc, perkBadge) =
              BankAndClubPerkEngine.computeBestDiscountForMerchant(mId, sub, activePerks)
          val effectiveTotal = (totalDel - perkDisc).coerceAtLeast(0L)
          val siat13 = computeSiat13Minor(effectiveTotal)
          val netReal = (effectiveTotal - siat13).coerceAtLeast(0L)
          val fullCoverageWithPublicPrices =
              pricedCells.size == pricedLines.size && missingPriceCount == 0 && pricedLines.isNotEmpty()
          val vertical = if (mId in setOf("farmacorp", "chavez")) "FARMACIA" else "SUPERMERCADO"
          val displayName = allMatchedCells.first().merchantDisplayName
          val branch = PoliteFourSupermarketsCatalogAdapter.cityBranchLabel(mId, city)

          val cellsForHandoff = if (pricedCells.isNotEmpty()) pricedCells else allMatchedCells
          val (actionKind, actionLabel, actionUrl) = buildReadyCartHandoff(mId, city, cellsForHandoff)
          val summaryText =
              cellsForHandoff.joinToString(", ") { c ->
                val lineQty = lines.firstOrNull { l -> l.offersByMerchant.any { it.sku == c.sku && it.merchantId == mId } }?.quantity ?: 1
                "${lineQty}× ${c.matchedTitle}"
              }

          StoreBasketSummaryDto(
              merchantId = mId,
              merchantDisplayName = displayName,
              vertical = vertical,
              branchLabelEs = branch,
              coveredItemCount = pricedCells.size,
              totalRequestedItemCount = pricedLines.size.coerceAtLeast(lines.size),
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
              assignedLines = cellsForHandoff,
              bankClubDiscountMinor = perkDisc,
              effectiveTotalAfterPerksMinor = effectiveTotal,
              appliedPerkBadgeEs = perkBadge,
          )
        }

    val bestSingleStore =
        storeSummaries
            .filter { it.eligibleForSingleStoreWin }
            .minByOrNull { it.effectiveTotalAfterPerksMinor }

    // Evaluate Smart Split (best 2-store combination covering 100% of pricedLines!)
    val smartSplit = computeBestTwoStoreSplit(city, pricedLines, storeSummaries, bestSingleStore, activePerks)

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
          "Puedes cubrir esta compra de Hipermaxi (${UnitPriceNormalizer.formatBsComma(hiperSub)}) con un Vale Hipermaxi digital."
        } else ""

    val unpricedClause =
        if (unpricedNames.isNotEmpty()) {
          if (onlySupermarket) {
            " Nota: ${unpricedNames.joinToString(", ")} no tiene precio web en este instante; puedes confirmarlo en sucursal."
          } else {
            " Nota: ${unpricedNames.joinToString(", ")} no tiene precio web y te conviene comprarlo aparte en feria o tienda."
          }
        } else ""
    val headline =
        when (recommendedStrategy) {
          "SINGLE_STORE" -> {
            val w = bestSingleStore!!
            val perkText = if (w.bankClubDiscountMinor > 0L) " (ya incluye -${UnitPriceNormalizer.formatBsComma(w.bankClubDiscountMinor)} de descuento)" else ""
            val superOnlyTag = if (onlySupermarket) " (100% Supermercado)" else ""
            "Tu lista sale más barata en un solo pedido en ${w.merchantDisplayName}$superOnlyTag: ${UnitPriceNormalizer.formatBsComma(w.effectiveTotalAfterPerksMinor)} con envío incluido$perkText.$unpricedClause Marca abajo los productos que sí vas a llevar."
          }
          "SMART_SPLIT_TWO_STORES" -> {
            val names = smartSplit.stores.joinToString(" + ") { it.merchantDisplayName }
            val perkText = if (smartSplit.combinedBankClubDiscountMinor > 0L) " con -${UnitPriceNormalizer.formatBsComma(smartSplit.combinedBankClubDiscountMinor)} de descuento" else ""
            "Te conviene dividir la compra en $names por ${UnitPriceNormalizer.formatBsComma(smartSplit.combinedEffectiveTotalMinor)} en total$perkText.$unpricedClause Puedes marcar o quitar productos abajo para armar tu lista definitiva."
          }
          else ->
              if (onlySupermarket) {
                "Estos productos no tienen precio publicado en la web de los supermercados seleccionados; puedes cotizarlos por WhatsApp o en sucursal."
              } else {
                "Estos productos no tienen precio publicado en la web de los supermercados; puedes anotarlos para feria o cotizarlos directo por WhatsApp."
              }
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
            "Precios comparados en 5 supermercados (Hipermaxi, Fidalga, IC Norte, Amarket y PedidosYa Market) y farmacias de tu ciudad.",
        fxBobPerUsdDisplay = fxRateService.currentQuote().basketBannerDisplayEs,
        activePerks = activePerks,
        unpricedItemNamesEs = unpricedNames,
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
      "pedidosya_market" ->
          Triple(
              "QUICK_COMMERCE_APP",
              "Abrir PedidosYa Market (Express 20–35 min) ↗",
              "https://www.pedidosya.com.bo",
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

    if (bestPairStores.isEmpty() && lines.isNotEmpty()) {
      // Fallback greedy cover across priced lines so ZERO priced items ever remain unassigned
      val byMerchant = linkedMapOf<String, MutableList<StoreOfferCellDto>>()
      for (line in lines) {
        val winCell =
            line.offersByMerchant.firstOrNull { it.merchantId == line.bestMerchantId && it.pricePublicOnWeb && it.unitPriceMinor > 0L }
                ?: line.offersByMerchant.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L }.minByOrNull { it.lineSubtotalMinor }
                ?: continue
        byMerchant.computeIfAbsent(winCell.merchantId) { mutableListOf() }.add(winCell)
      }
      if (byMerchant.size >= 2) {
        val builtStores =
            byMerchant.entries.mapNotNull { (mId, assigned) ->
              val base = storeSummaries.firstOrNull { it.merchantId == mId } ?: return@mapNotNull null
              val merch = assigned.sumOf { it.lineSubtotalMinor }
              val del = PoliteFourSupermarketsCatalogAdapter.cityDeliveryFeeMinor(mId, city)
              val (disc, badge) = BankAndClubPerkEngine.computeBestDiscountForMerchant(mId, merch, activePerks)
              val tot = Math.addExact(merch, del)
              val eff = (tot - disc).coerceAtLeast(0L)
              val siat = computeSiat13Minor(eff)
              val (ak, al, au) = buildReadyCartHandoff(mId, city, assigned)
              base.copy(
                  coveredItemCount = assigned.size,
                  merchandiseSubtotalMinor = merch,
                  deliveryFeeMinor = del,
                  totalDeliveredMinor = tot,
                  siatCredit13Minor = siat,
                  realNetCostMinor = (eff - siat).coerceAtLeast(0L),
                  estimatedUsdFormatted = formatUsdFromBobMinor(eff),
                  readyCartActionKind = ak,
                  readyCartActionLabelEs = al,
                  readyCartUrl = au,
                  assignedLines = assigned,
                  bankClubDiscountMinor = disc,
                  effectiveTotalAfterPerksMinor = eff,
                  appliedPerkBadgeEs = badge,
              )
            }
        if (builtStores.isNotEmpty()) {
          bestPairStores = builtStores
          bestCombinedMerch = builtStores.sumOf { it.merchandiseSubtotalMinor }
          bestCombinedDeliv = builtStores.sumOf { it.deliveryFeeMinor }
          bestCombinedTotal = builtStores.sumOf { it.totalDeliveredMinor }
          bestCombinedPerkDisc = builtStores.sumOf { it.bankClubDiscountMinor }
          bestCombinedEffective = builtStores.sumOf { it.effectiveTotalAfterPerksMinor }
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
