package com.zensy.bolivia.service

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Single Source of Truth for live BOB/USD FX rates across Zensy Asistente Bolivia.
 *
 * Hierarchy (aligned with `Simulaciones CFO, Trading Desk y Contabilidad Odoo`):
 *   1. Primary: Zensy's live Cloud Run service `zensy-cfo-trading-desk-api`
 *      (`GET /api/v1/health` -> `ledgerLatestBcbRate`, `bcbRatesAsOf`), refreshed 6x/day.
 *   2. Secondary fallback: BCB TCO flexible daily CSV (`www.bcb.gob.bo/bcb_tco_publico_descargar_csv.php`).
 *   3. Safe offline/unit-test baseline: last verified flexible rate (`11.68`, `2026-12-28`).
 *
 * Non-negotiable CFO guardrail:
 *   - NEVER accepts, displays, or falls back to any deprecated fixed historical rate (`<= 8.00`).
 *   - Enforces strict `8.00 < rate < 25.00` on every upstream response and baseline.
 */
@Serializable
data class LiveBobPerUsdQuoteDto(
    val rateBobPerUsd: String,
    val rateMicros: Long,
    val rateScaled10000: Long,
    val rateMinorScaled: Long,
    val asOfDateIso: String,
    val sourceId: String,
    val formattedDisplayEs: String,
    val shortBadgeEs: String,
    val basketBannerDisplayEs: String,
)

class ZensyLiveFxRateService(
    private val enableLiveNetwork: Boolean =
        System.getenv("BOLIVIA_ENABLE_LIVE_FX")?.equals("true", ignoreCase = true) == true ||
            !System.getenv("K_SERVICE").isNullOrBlank(),
    private val zensyFxHealthUrl: String =
        System.getenv("ZENSY_FX_SERVICE_URL")?.trim()?.ifEmpty { null }
            ?: "https://zensy-cfo-trading-desk-api-694286479053.us-central1.run.app/api/v1/health",
    private val bcbTcoCsvUrl: String =
        System.getenv("ZENSY_BCB_TCO_CSV_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.bcb.gob.bo/bcb_tco_publico_descargar_csv.php?desde=2026-06-26&hasta=2026-12-31",
    private val fallbackVerifiedRate: BigDecimal = DEFAULT_VERIFIED_FLEX_RATE,
    private val fallbackAsOfDateIso: String = DEFAULT_VERIFIED_AS_OF_DATE,
    private val cacheTtlMs: Long = 30L * 60L * 1_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
  companion object {
    val MIN_VALID_RATE: BigDecimal = BigDecimal("8.00")
    val MAX_VALID_RATE: BigDecimal = BigDecimal("25.00")
    val DEFAULT_VERIFIED_FLEX_RATE: BigDecimal = BigDecimal("11.68")
    const val DEFAULT_VERIFIED_AS_OF_DATE: String = "2026-12-28"
    const val DEFAULT_VERIFIED_RATE_MICROS: Long = 11_680_000L
    const val DEFAULT_VERIFIED_RATE_SCALED_10000: Long = 116_800L
    const val DEFAULT_VERIFIED_RATE_MINOR_SCALED: Long = 1_168L
    const val MIN_VALID_RATE_MICROS: Long = 8_000_000L

    private const val FAILURE_COOLDOWN_MS = 5L * 60L * 1_000L
    private const val MAX_JSON_BYTES = 65_536
    private const val MAX_CSV_BYTES = 262_144
    private val BOLIVIA_ZONE: ZoneId = ZoneId.of("America/La_Paz")
    private val ISO_DATE_RE = Regex("""\b(202[5-9]-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\d|3[01]))\b""")
    private val DMY_SLASH_RE = Regex("""\b(\d{1,2})/(\d{1,2})/(202[5-9])\b""")
    private val POLITE_UA =
        "Mozilla/5.0 (compatible; ZensyAsistenteBoliviaFx/1.0; +https://zensy.bo)"

    fun isValidFlexibleRate(rate: BigDecimal): Boolean =
        rate > MIN_VALID_RATE && rate < MAX_VALID_RATE

    fun isValidFlexibleMicros(micros: Long): Boolean =
        micros > MIN_VALID_RATE_MICROS && micros < 25_000_000L

    fun buildQuote(
        rate: BigDecimal,
        asOfDateIso: String,
        sourceId: String,
    ): LiveBobPerUsdQuoteDto {
      val scaled = rate.setScale(2, RoundingMode.HALF_EVEN)
      require(isValidFlexibleRate(scaled)) { "INVALID_FX_RATE_OUT_OF_FLEX_RANGE:$scaled" }
      val plainDot = scaled.toPlainString()
      val plainComma = plainDot.replace('.', ',')
      val micros = scaled.multiply(BigDecimal(1_000_000L)).longValueExact()
      val scaled10000 = scaled.multiply(BigDecimal(10_000L)).longValueExact()
      val minorScaled = scaled.multiply(BigDecimal(100L)).longValueExact()
      val cleanDate = asOfDateIso.trim().takeIf { ISO_DATE_RE.matches(it) } ?: DEFAULT_VERIFIED_AS_OF_DATE
      return LiveBobPerUsdQuoteDto(
          rateBobPerUsd = plainDot,
          rateMicros = micros,
          rateScaled10000 = scaled10000,
          rateMinorScaled = minorScaled,
          asOfDateIso = cleanDate,
          sourceId = sourceId,
          formattedDisplayEs = "Bs $plainComma / USD",
          shortBadgeEs = "TC $plainComma",
          basketBannerDisplayEs = "$plainComma Bs/USD (Servicio TC Zensy · $cleanDate)",
      )
    }
  }

  init {
    require(isValidFlexibleRate(fallbackVerifiedRate)) {
      "FALLBACK_FX_RATE_MUST_BE_FLEXIBLE_ABOVE_8:$fallbackVerifiedRate"
    }
  }

  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(3_500L))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()
  }

  @Volatile private var cachedQuote: LiveBobPerUsdQuoteDto? = null
  @Volatile private var cachedAtMs: Long = 0L
  private val failureCooldownUntilMs = AtomicLong(0L)
  private val refreshLock = Any()

  private fun isAllowedEndpoint(url: String): Boolean {
    val uri = runCatching { URI.create(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    if (uri.scheme == "https" &&
        (host == "zensy-cfo-trading-desk-api-694286479053.us-central1.run.app" ||
            host.endsWith(".us-central1.run.app") ||
            host == "www.bcb.gob.bo")) {
      return true
    }
    return System.getenv("K_SERVICE").isNullOrBlank() && uri.scheme == "http" && host == "127.0.0.1"
  }

  private fun readBoundedUtf8(stream: InputStream, maxBytes: Int): String {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(4_096)
    var total = 0
    stream.use { s ->
      while (total < maxBytes) {
        val n = s.read(buf, 0, minOf(buf.size, maxBytes - total))
        if (n < 0) break
        out.write(buf, 0, n)
        total += n
      }
    }
    return out.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF")
  }

  private fun parseValidRate(raw: String?): BigDecimal? {
    val clean = raw?.trim()?.replace(" ", "")?.replace(",", ".")?.ifEmpty { null } ?: return null
    val bd = runCatching { BigDecimal(clean).setScale(2, RoundingMode.HALF_EVEN) }.getOrNull() ?: return null
    return if (isValidFlexibleRate(bd)) bd else null
  }

  private fun fetchFromZensyCfoApi(): LiveBobPerUsdQuoteDto? {
    if (!isAllowedEndpoint(zensyFxHealthUrl)) return null
    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(zensyFxHealthUrl))
                  .timeout(Duration.ofMillis(4_000L))
                  .header("User-Agent", POLITE_UA)
                  .header("Accept", "application/json")
                  .GET()
                  .build()
          val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream())
          if (resp.statusCode() !in 200..299) {
            resp.body().close()
            return@runCatching null
          }
          val body = readBoundedUtf8(resp.body(), MAX_JSON_BYTES)
          val obj = json.parseToJsonElement(body).jsonObject
          val rawRate = obj["ledgerLatestBcbRate"]?.jsonPrimitive?.contentOrNull
          val validRate = parseValidRate(rawRate) ?: return@runCatching null
          val asOf =
              obj["bcbRatesAsOf"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { ISO_DATE_RE.matches(it) }
                  ?: obj["ledgerLatestBcbDate"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { ISO_DATE_RE.matches(it) }
                  ?: LocalDate.now(BOLIVIA_ZONE).toString()
          buildQuote(validRate, asOf, "zensy-cfo-trading-desk-api")
        }
        .getOrNull()
  }

  private fun expandVigenciaDates(vigenciaRaw: String): List<LocalDate> {
    val isoMatches = ISO_DATE_RE.findAll(vigenciaRaw).map { it.groupValues[1] }.toList()
    val parsedDates =
        if (isoMatches.isNotEmpty()) {
          isoMatches.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
        } else {
          DMY_SLASH_RE.findAll(vigenciaRaw).mapNotNull { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            val mo = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
            val y = m.groupValues[3].toIntOrNull() ?: return@mapNotNull null
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()
          }.toList()
        }
    if (parsedDates.isEmpty()) return emptyList()
    if (parsedDates.size == 1) return listOf(parsedDates[0])
    val start = minOf(parsedDates[0], parsedDates[1])
    val end = maxOf(parsedDates[0], parsedDates[1])
    val out = mutableListOf<LocalDate>()
    var cur = start
    var guard = 0
    while (!cur.isAfter(end) && guard < 31) {
      out.add(cur)
      cur = cur.plusDays(1)
      guard++
    }
    return out
  }

  private fun fetchFromBcbTcoCsv(): LiveBobPerUsdQuoteDto? {
    if (!isAllowedEndpoint(bcbTcoCsvUrl)) return null
    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(bcbTcoCsvUrl))
                  .timeout(Duration.ofMillis(6_000L))
                  .header("User-Agent", POLITE_UA)
                  .header("Accept", "text/csv,text/plain,*/*;q=0.8")
                  .GET()
                  .build()
          val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream())
          if (resp.statusCode() !in 200..299) {
            resp.body().close()
            return@runCatching null
          }
          val csv = readBoundedUtf8(resp.body(), MAX_CSV_BYTES)
          val todayBot = LocalDate.now(BOLIVIA_ZONE)
          val byDate = mutableMapOf<LocalDate, BigDecimal>()
          for (line in csv.lineSequence()) {
            val cols = line.split(';')
            if (cols.size < 5) continue
            if (!cols[2].trim().equals("TCO", ignoreCase = true)) continue
            val lastNonEmpty = cols.drop(3).map { it.trim() }.lastOrNull { it.isNotEmpty() } ?: continue
            val rate = parseValidRate(lastNonEmpty) ?: continue
            val dates = expandVigenciaDates(cols[1].trim())
            for (d in dates) {
              byDate[d] = rate
            }
          }
          if (byDate.isEmpty()) return@runCatching null
          val bestDate =
              byDate.keys.filter { !it.isAfter(todayBot) }.maxOrNull() ?: byDate.keys.maxOrNull()
                  ?: return@runCatching null
          val bestRate = byDate[bestDate] ?: return@runCatching null
          buildQuote(bestRate, bestDate.toString(), "bcb-tco-flexible")
        }
        .getOrNull()
  }

  fun currentQuote(): LiveBobPerUsdQuoteDto {
    val now = clockMs()
    val currentCached = cachedQuote
    if (currentCached != null && now - cachedAtMs < cacheTtlMs) {
      return currentCached
    }

    if (!enableLiveNetwork) {
      val baseline = buildQuote(fallbackVerifiedRate, fallbackAsOfDateIso, "zensy-verified-baseline")
      cachedQuote = baseline
      cachedAtMs = now
      return baseline
    }

    if (now < failureCooldownUntilMs.get() && currentCached != null) {
      return currentCached
    }

    return synchronized(refreshLock) {
      val again = cachedQuote
      val nowInner = clockMs()
      if (again != null && nowInner - cachedAtMs < cacheTtlMs) {
        return@synchronized again
      }
      if (nowInner < failureCooldownUntilMs.get() && again != null) {
        return@synchronized again
      }
      val fetched = fetchFromZensyCfoApi() ?: fetchFromBcbTcoCsv()
      if (fetched != null) {
        cachedQuote = fetched
        cachedAtMs = nowInner
        fetched
      } else {
        failureCooldownUntilMs.set(nowInner + FAILURE_COOLDOWN_MS)
        val fallback =
            again ?: buildQuote(fallbackVerifiedRate, fallbackAsOfDateIso, "zensy-verified-baseline")
        cachedQuote = fallback
        cachedAtMs = nowInner
        fallback
      }
    }
  }

  fun convertUsdToBobMinorHalfEven(usdAmount: BigDecimal): Long {
    val rate = BigDecimal(currentQuote().rateBobPerUsd)
    return usdAmount
        .multiply(rate)
        .multiply(BigDecimal(100))
        .setScale(0, RoundingMode.HALF_EVEN)
        .longValueExact()
  }

  fun formatUsdFromBobMinor(bobMinor: Long): String {
    if (bobMinor <= 0L) return "USD 0.00"
    val usd =
        BigDecimal(bobMinor)
            .divide(BigDecimal(currentQuote().rateMinorScaled), 2, RoundingMode.HALF_EVEN)
    return "USD ${usd.toPlainString()}"
  }
}
