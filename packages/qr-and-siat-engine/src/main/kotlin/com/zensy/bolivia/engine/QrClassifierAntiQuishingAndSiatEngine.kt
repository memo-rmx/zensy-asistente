package com.zensy.bolivia.engine

import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.OfflineQrClassification
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrKind
import com.zensy.bolivia.ports.QrPayloadClassifierPort
import com.zensy.bolivia.ports.SiatInvoiceOrganizerPort
import com.zensy.bolivia.ports.SiatInvoiceRecord
import com.zensy.bolivia.ports.SiatQrUrlMetadata
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.Normalizer
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

object Sha256Hex {
  fun of(input: String): String {
    val digest =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }
}

object UntrustedTextSanitizer {
  private val BIDI_AND_INVISIBLE =
      Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF\\u0000-\\u001F\\u007F]")

  private val CYRILLIC_TO_LATIN =
      mapOf(
          'а' to 'a',
          'е' to 'e',
          'о' to 'o',
          'р' to 'p',
          'с' to 'c',
          'у' to 'y',
          'х' to 'x',
          'і' to 'i',
          'ј' to 'j',
          'к' to 'k',
          'м' to 'm',
          'н' to 'h',
          'т' to 't',
          'в' to 'b',
      )

  /**
   * Strips bidi overrides, zero-width chars, and control bytes from untrusted glosa/notes
   * (`BO-10`).
   */
  fun sanitizeForDisplay(raw: String): String =
      raw.replace('\n', ' ')
          .replace('\r', ' ')
          .replace('\u00A0', ' ')
          .replace(BIDI_AND_INVISIBLE, "")

  /**
   * Detects homoglyphs (Cyrillic/Greek mixed script), decomposed combining marks, or NBSP/bidi
   * tricks (`BO-05`, `BO-06`).
   */
  fun hasConfusableOrControlAnomaly(raw: String): Boolean {
    if (raw.contains('\u00A0') || BIDI_AND_INVISIBLE.containsMatchIn(raw)) return true
    // Detect explicit decomposed combining mark in raw input before NFC normalization (`BO-06`)
    if (raw.any { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }) return true
    // Detect Cyrillic or Greek letters (`BO-05`)
    return raw.any { ch ->
      val code = ch.code
      code in 0x0370..0x03FF || code in 0x0400..0x04FF
    }
  }

  /** Produces canonical folded token words AND compact skeleton (`FARMAC0RP` -> `farmacorp`). */
  fun foldForBrandMatching(raw: String): Pair<List<String>, String> {
    val mapped =
        buildString(raw.length) {
          for (c in raw.lowercase()) {
            append(CYRILLIC_TO_LATIN[c] ?: c)
          }
        }
    val nfkd = Normalizer.normalize(mapped, Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
    val leetFolded = nfkd.replace('0', 'o').replace('1', 'i')
    val words = leetFolded.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
    val compact = words.joinToString("")
    return words to compact
  }
}

class DeterministicQrClassifier : QrPayloadClassifierPort {

  override fun classify(rawInput: String, detectedQrCount: Int): OfflineQrClassification {
    // Check bounds BEFORE hashing (`Claude P2` + `Codex P2`)
    if (rawInput.length > 4096) {
      return OfflineQrClassification(
          qrKind = QrKind.UNSUPPORTED,
          normalizedPayload = "",
          sha256Hex = Sha256Hex.of(rawInput.take(256)),
          payableCandidate = false,
          rejectionCode = "EMPTY_OR_OVERSIZED_PAYLOAD",
      )
    }
    val trimmed = rawInput.trim()
    val hash = Sha256Hex.of(trimmed)

    if (detectedQrCount > 1) {
      return OfflineQrClassification(
          qrKind = QrKind.AMBIGUOUS_MULTI_QR,
          normalizedPayload = trimmed,
          sha256Hex = hash,
          payableCandidate = false,
          rejectionCode = "MULTIPLE_QR_DETECTED",
      )
    }

    if (trimmed.isEmpty()) {
      return OfflineQrClassification(
          qrKind = QrKind.UNSUPPORTED,
          normalizedPayload = trimmed,
          sha256Hex = hash,
          payableCandidate = false,
          rejectionCode = "EMPTY_OR_OVERSIZED_PAYLOAD",
      )
    }

    // 1. URLs: Require strict HTTPS + exact path `/consulta/QR` + unique params (`Codex P2`).
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)) {
      val siat = parseSiatUrl(trimmed)
      return if (siat != null) {
        OfflineQrClassification(
            qrKind = QrKind.SIAT_ONLINE_URL,
            normalizedPayload = trimmed,
            sha256Hex = hash,
            payableCandidate = false,
            rejectionCode = "FISCAL_INVOICE_NOT_PAYMENT_QR",
            siatParsed = siat,
        )
      } else {
        OfflineQrClassification(
            qrKind = QrKind.UNTRUSTED_URL,
            normalizedPayload = trimmed,
            sha256Hex = hash,
            payableCandidate = false,
            rejectionCode = "ARBITRARY_URL_BLOCKED",
        )
      }
    }

    // 2. Legacy Bolivian SFC pipe QR
    val pipeParts = trimmed.split("|")
    if (pipeParts.size >= 8 &&
        pipeParts[0].all { it.isDigit() } &&
        pipeParts[1].all { it.isDigit() }) {
      return OfflineQrClassification(
          qrKind = QrKind.SFC_LEGACY_PIPE,
          normalizedPayload = trimmed,
          sha256Hex = hash,
          payableCandidate = false,
          rejectionCode = "FISCAL_SFC_PIPE_NOT_PAYMENT_QR",
      )
    }

    // 3. International EMVCo TLV compatibility with mandatory CRC-16/CCITT-FALSE
    if (trimmed.startsWith("000201") && trimmed.length >= 20) {
      return if (verifyEmvCrc16(trimmed)) {
        OfflineQrClassification(
            qrKind = QrKind.EMV_TLV_COMPAT,
            normalizedPayload = trimmed,
            sha256Hex = hash,
            payableCandidate = true,
        )
      } else {
        OfflineQrClassification(
            qrKind = QrKind.UNSUPPORTED,
            normalizedPayload = trimmed,
            sha256Hex = hash,
            payableCandidate = false,
            rejectionCode = "INVALID_EMV_CRC16",
        )
      }
    }

    // 4. Encrypted Bolivian `$imple` / `QR BCB Bolivia` payload
    val bcbTokenRegex = Regex("^[A-Za-z0-9+/=_:\\-.]{20,2048}$")
    if (bcbTokenRegex.matches(trimmed)) {
      return OfflineQrClassification(
          qrKind = QrKind.BCB_ENCRYPTED_QR,
          normalizedPayload = trimmed,
          sha256Hex = hash,
          payableCandidate = true,
      )
    }

    return OfflineQrClassification(
        qrKind = QrKind.UNSUPPORTED,
        normalizedPayload = trimmed,
        sha256Hex = hash,
        payableCandidate = false,
        rejectionCode = "UNRECOGNIZED_QR_SCHEMA",
    )
  }

  fun parseSiatUrl(url: String): SiatQrUrlMetadata? {
    return try {
      val uri = URI(url)
      if (!"https".equals(uri.scheme, ignoreCase = true)) return null
      val host = (uri.host ?: "").lowercase()
      val allowedHosts = setOf("siat.impuestos.gob.bo", "pilotosiat.impuestos.gob.bo")
      if (host !in allowedHosts || uri.path != "/consulta/QR") return null

      val params = mutableMapOf<String, String>()
      for (pair in (uri.rawQuery ?: "").split("&")) {
        if (pair.isBlank()) continue
        val idx = pair.indexOf('=')
        if (idx <= 0) return null
        val k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8)
        val v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8)
        // Reject duplicate query parameters (`Codex P2`)
        if (params.put(k, v) != null) return null
      }
      val nit = params["nit"]?.trim().orEmpty()
      val cuf = params["cuf"]?.trim().orEmpty()
      val numero = params["numero"]?.trim().orEmpty()
      val validNit = Regex("^\\d{4,16}$").matches(nit)
      val validCuf = Regex("^[A-Za-z0-9]{16,128}$").matches(cuf)
      val validNumero = Regex("^\\d{1,16}$").matches(numero)
      if (!validNit || !validCuf || !validNumero) {
        null
      } else {
        SiatQrUrlMetadata(
            nitEmisor = nit,
            cuf = cuf.uppercase(),
            numeroFactura = numero,
            sizeParam = params["t"] ?: "1",
            isPilotHost = host.startsWith("piloto"),
        )
      }
    } catch (_: Exception) {
      null
    }
  }

  companion object {
    fun computeCrc16CcittFalse(asciiWithoutCrcValue: String): String {
      var crc = 0xFFFF
      for (b in asciiWithoutCrcValue.toByteArray(StandardCharsets.US_ASCII)) {
        crc = crc xor ((b.toInt() and 0xFF) shl 8)
        repeat(8) {
          crc =
              if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x1021) and 0xFFFF
              else (crc shl 1) and 0xFFFF
        }
      }
      return "%04X".format(crc)
    }

    fun verifyEmvCrc16(emvPayload: String): Boolean {
      if (emvPayload.length < 12) return false
      val crcTagIndex = emvPayload.length - 8
      if (emvPayload.substring(crcTagIndex, crcTagIndex + 4) != "6304") return false
      val declaredCrc = emvPayload.substring(crcTagIndex + 4).uppercase()
      val computed = computeCrc16CcittFalse(emvPayload.substring(0, crcTagIndex + 4))
      return declaredCrc == computed
    }
  }
}

data class AntiQuishingEvaluation(
    val level: AntiQuishingLevel,
    val reasonEs: String,
    val matchedMerchantId: String? = null,
)

/**
 * Hardened Anti-Quishing Evaluator (`Claude P1 #6, #7, #8` + `Codex P1 #4` + `BO-01..BO-12`):
 * - Checks frozen merchant accounts/NITs FIRST (`P1 #8`).
 * - Folds NFKD + Cyrillic/leet confusables (`FARMAC0RP`, `F.A.R.M.A.C.O.R.P`, `CRE` 3-char word
 *   boundary).
 * - Evaluates ALL claimed merchants across `expectedMerchantHint`, `glosa`, and `titularDestino`
 *   (`BO-11`).
 * - Detects condo/institution claims directed to unrelated personal accounts (`BO-04`).
 * - Downgrades `KNOWN_RECIPIENT` to `NEW_RECIPIENT_REVIEW` if confusable/invisible Unicode tricks
 *   appear (`BO-05`, `BO-06`).
 */
class AntiQuishingShieldEvaluator {

  fun evaluate(
      cobro: ProviderDecryptedQrCobro,
      registry: List<VerifiedMerchantEntry>,
      knownRecipientKeys: Set<String>,
      expectedMerchantHint: String = "",
  ): AntiQuishingEvaluation {
    // 0. Frozen merchant check by account OR NIT (`Claude P1 #8`)
    val frozenByDestination =
        registry.firstOrNull {
          it.frozen &&
              ((it.codEIF.equals(cobro.codEIF, ignoreCase = true) &&
                  it.cuentaDestino == cobro.cuentaDestino) || it.nit == cobro.ciDestinatario)
        }
    if (frozenByDestination != null) {
      return AntiQuishingEvaluation(
          level = AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH,
          reasonEs =
              "ALERTA ANTI-QUISHING: La cuenta/NIT de ${frozenByDestination.legalName} está congelada pendiente de revalidación 4-ojos.",
      )
    }

    val (hintWords, hintCompact) = UntrustedTextSanitizer.foldForBrandMatching(expectedMerchantHint)
    val (glosaWords, glosaCompact) = UntrustedTextSanitizer.foldForBrandMatching(cobro.glosa)
    val (titularWords, titularCompact) =
        UntrustedTextSanitizer.foldForBrandMatching(cobro.titularDestino)

    val allWords = (hintWords + glosaWords + titularWords).toSet()
    val allCompacts = listOf(hintCompact, glosaCompact, titularCompact).filter { it.isNotEmpty() }

    // 1. Find ALL registered merchants referenced by alias, merchantId, or legalName (`Claude P1
    // #7` + `BO-11`)
    val claimedMerchants =
        registry.filter { entry ->
          val aliases =
              (entry.brandAliases + setOf(entry.merchantId, entry.legalName)).map {
                UntrustedTextSanitizer.foldForBrandMatching(it)
              }
          aliases.any { (aliasWords, aliasCompact) ->
            if (aliasCompact.isEmpty()) false
            else if (aliasWords.size == 1 && aliasCompact.length <= 4) {
              // Short acronym (`CRE`, `BNB`, `BCP`): match exact word boundary (`BO-01`, `BO-09`)
              aliasCompact in allWords
            } else {
              // Longer brand (`farmacorp`, `delapaz`, `torreequipetrol`): match compact substring
              // (`FARMAC0RP`, `F.A.R.M.A.C.O.R.P`)
              aliasCompact.length >= 5 && allCompacts.any { it.contains(aliasCompact) }
            }
          }
        }

    if (claimedMerchants.isNotEmpty()) {
      val mismatched =
          claimedMerchants.filter { entry ->
            entry.frozen ||
                !entry.codEIF.equals(cobro.codEIF, ignoreCase = true) ||
                entry.cuentaDestino != cobro.cuentaDestino ||
                entry.nit != cobro.ciDestinatario
          }
      if (mismatched.isNotEmpty()) {
        // BO-11: If 2 brands are claimed in glosa ("Farmacorp / DELAPAZ") and account matches ONE
        // verified merchant,
        // treat multi-brand ambiguity on a verified merchant as NEW_RECIPIENT_REVIEW; if it matches
        // ZERO verified merchants,
        // it is an outright QUISHING_SUSPECT_MISMATCH!
        val anyExactVerified =
            claimedMerchants.any { entry ->
              !entry.frozen &&
                  entry.codEIF.equals(cobro.codEIF, ignoreCase = true) &&
                  entry.cuentaDestino == cobro.cuentaDestino &&
                  entry.nit == cobro.ciDestinatario
            }
        return if (anyExactVerified && claimedMerchants.size > 1) {
          AntiQuishingEvaluation(
              level = AntiQuishingLevel.NEW_RECIPIENT_REVIEW,
              reasonEs =
                  "Revisión requerida: la glosa menciona múltiples comercios (${claimedMerchants.joinToString { it.legalName }}), aunque la cuenta coincide con uno solo.",
          )
        } else {
          val targetNames = mismatched.joinToString { it.legalName }
          AntiQuishingEvaluation(
              level = AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH,
              reasonEs =
                  "ALERTA ASFI ANTI-QUISHING: Se reclama cobro de $targetNames, pero el banco descifró a '${UntrustedTextSanitizer.sanitizeForDisplay(cobro.titularDestino)}' (${cobro.codEIF} ${cobro.cuentaDestinoMasked}).",
          )
        }
      }
    }

    // 2. Unregistered Condo / Institution impersonation check (`BO-04`: "Condominio Mirador de
    // Prueba" -> personal account!)
    val institutionalKeywords =
        setOf("condominio", "edificio", "cooperativa", "colegio", "universidad")
    val claimsInstitution =
        (hintWords + glosaWords).any { it in institutionalKeywords } &&
            expectedMerchantHint.trim().length >= 6
    if (claimsInstitution) {
      val titularHasInstitution =
          titularWords.any { it in institutionalKeywords } ||
              (hintCompact.length >= 6 && titularCompact.contains(hintCompact))
      if (!titularHasInstitution) {
        return AntiQuishingEvaluation(
            level = AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH,
            reasonEs =
                "ALERTA ASFI ANTI-QUISHING: El cobro dice ser institucional ('${UntrustedTextSanitizer.sanitizeForDisplay(expectedMerchantHint)}'), pero la cuenta destino pertenece a '${UntrustedTextSanitizer.sanitizeForDisplay(cobro.titularDestino)}'.",
        )
      }
    }

    // 3. Exact match against active 4-eyes `VerifiedMerchantRegistry`
    val activeByAccount =
        registry.firstOrNull {
          !it.frozen &&
              it.codEIF.equals(cobro.codEIF, ignoreCase = true) &&
              it.cuentaDestino == cobro.cuentaDestino &&
              it.nit == cobro.ciDestinatario
        }
    if (activeByAccount != null) {
      return AntiQuishingEvaluation(
          level = AntiQuishingLevel.VERIFIED_MERCHANT,
          reasonEs =
              "Comercio oficial verificado 4-ojos: ${activeByAccount.legalName} (NIT ${activeByAccount.nit} · ${cobro.codEIF}).",
          matchedMerchantId = activeByAccount.merchantId,
      )
    }

    // 4. Check Unicode homoglyph / invisible separator anomalies (`BO-05`, `BO-06`) before granting
    // KNOWN_RECIPIENT
    val hasUnicodeAnomaly =
        UntrustedTextSanitizer.hasConfusableOrControlAnomaly(cobro.glosa) ||
            UntrustedTextSanitizer.hasConfusableOrControlAnomaly(cobro.titularDestino) ||
            UntrustedTextSanitizer.hasConfusableOrControlAnomaly(expectedMerchantHint)

    val recipientKey = "${cobro.codEIF.uppercase()}:${cobro.cuentaDestino}:${cobro.ciDestinatario}"
    if (!hasUnicodeAnomaly && recipientKey in knownRecipientKeys) {
      return AntiQuishingEvaluation(
          level = AntiQuishingLevel.KNOWN_RECIPIENT,
          reasonEs =
              "Destinatario conocido en tu historial verificado: ${UntrustedTextSanitizer.sanitizeForDisplay(cobro.titularDestino)} (${cobro.codEIF}).",
      )
    }

    return AntiQuishingEvaluation(
        level = AntiQuishingLevel.NEW_RECIPIENT_REVIEW,
        reasonEs =
            if (hasUnicodeAnomaly)
                "Revisión reforzada: se detectaron caracteres especiales/homógrafos en la glosa o titular '${UntrustedTextSanitizer.sanitizeForDisplay(cobro.titularDestino)}'."
            else
                "Destinatario nuevo descifrado por el riel: '${UntrustedTextSanitizer.sanitizeForDisplay(cobro.titularDestino)}' (CI/NIT ${cobro.ciDestinatario} · ${cobro.codEIF} ${cobro.cuentaDestinoMasked}). Verifica antes de autorizar.",
    )
  }

  companion object {
    fun severityRank(level: AntiQuishingLevel): Int =
        when (level) {
          AntiQuishingLevel.VERIFIED_MERCHANT -> 0
          AntiQuishingLevel.KNOWN_RECIPIENT -> 1
          AntiQuishingLevel.NEW_RECIPIENT_REVIEW -> 2
          AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH -> 3
        }
  }
}

class SiatF110OrganizerEngine(
    private val classifier: DeterministicQrClassifier = DeterministicQrClassifier(),
) : SiatInvoiceOrganizerPort {

  override fun parseAndComputeCredit13(
      userId: UserId,
      rawQrOrPipe: String,
      declaredTotalMinor: Long,
      issuedDateIso: String,
      referenceDateIso: String,
      docKind: String,
  ): SiatInvoiceRecord {
    require(declaredTotalMinor >= 0L) { "Invoice totalMinor must be non-negative" }
    val refDate = LocalDate.parse(referenceDateIso)
    val classified = classifier.classify(rawQrOrPipe)

    val (nit, cuf, nro, effectiveDateIso, baseMinor, effectiveTotal) =
        when (classified.qrKind) {
          QrKind.SIAT_ONLINE_URL -> {
            val meta = requireNotNull(classified.siatParsed)
            // URL-only SIAT carries 0 amount until user/XML provides it (`Claude P1 #10`, `Codex
            // P2`)
            Sext(
                meta.nitEmisor,
                meta.cuf,
                meta.numeroFactura,
                issuedDateIso,
                declaredTotalMinor,
                declaredTotalMinor)
          }
          QrKind.SFC_LEGACY_PIPE -> {
            val parts = rawQrOrPipe.trim().split("|")
            val pNit = parts[0].trim()
            val pNro = parts[1].trim()
            val pAut = parts[2].trim()
            require(
                Regex("^\\d{4,16}$").matches(pNit) &&
                    Regex("^\\d{1,16}$").matches(pNro) &&
                    Regex("^\\d{4,24}$").matches(pAut)) {
                  "INVALID_SFC_PIPE_IDENTIFIERS"
                }
            val pipeDate = parsePipeDateOrFallback(parts[3], issuedDateIso)
            val pipeTotal = parseBoundedDecimalToMinor(parts[4])
            val pipeBase = parseBoundedDecimalToMinor(parts[5])
            require(pipeBase <= pipeTotal) { "SFC base amount cannot exceed total invoice amount" }
            val syntheticCuf = "SFC-$pNit-$pAut-$pNro"
            Sext(pNit, syntheticCuf, pNro, pipeDate, pipeBase, pipeTotal)
          }
          else -> {
            throw IllegalArgumentException("NOT_A_SIAT_DOCUMENT")
          }
        }

    val issued = LocalDate.parse(effectiveDateIso)
    val within120 = ChronoUnit.DAYS.between(issued, refDate) in 0..120
    val credit13 = computeRcIva13Minor(baseMinor)

    return SiatInvoiceRecord(
        id = "siat_" + UUID.randomUUID().toString().replace("-", "").take(12),
        userId = userId.value,
        nitEmisor = nit,
        cuf = cuf,
        numeroFactura = nro,
        docKind = docKind,
        issuedDateIso = effectiveDateIso,
        totalMinor = effectiveTotal,
        rcIvaBaseMinor = baseMinor,
        credit13Minor = credit13,
        // Never claim VALIDADA until an authoritative XML/SIN verification runs (`Claude P1 #10`,
        // `Codex P2`)
        fiscalState = if (effectiveTotal > 0L) "CAPTURADA" else "PENDIENTE_MONTO",
        within120Days = within120,
    )
  }

  private fun parsePipeDateOrFallback(rawDate: String, fallbackIso: String): String {
    val clean = rawDate.trim()
    return runCatching { LocalDate.parse(clean).toString() }.getOrDefault(fallbackIso)
  }

  private data class Sext(
      val nit: String,
      val cuf: String,
      val nro: String,
      val dateIso: String,
      val baseMinor: Long,
      val totalMinor: Long,
  )

  companion object {
    private val SAFE_DECIMAL_REGEX = Regex("^\\d{1,12}(\\.\\d{1,2})?$")

    fun computeRcIva13Minor(rcIvaBaseMinor: Long): Long {
      require(rcIvaBaseMinor >= 0L) { "rcIvaBaseMinor must be >= 0" }
      return BigDecimal.valueOf(rcIvaBaseMinor)
          .multiply(BigDecimal("0.13"))
          .setScale(0, RoundingMode.HALF_EVEN)
          .longValueExact()
    }

    fun parseBoundedDecimalToMinor(amountStr: String): Long {
      val trimmed = amountStr.trim()
      require(SAFE_DECIMAL_REGEX.matches(trimmed)) { "Invalid bounded decimal amount: $trimmed" }
      return BigDecimal(trimmed)
          .movePointRight(2)
          .setScale(0, RoundingMode.HALF_EVEN)
          .longValueExact()
    }

    fun computeSingleCountSummary(
        settledLedgerDebitsMinor: List<Long>,
        pendingVaultCommitmentsMinor: List<Long>,
        linkedSiatInvoicesMinor: List<Long>,
        verifiedWalletBalanceMinor: Long?,
    ): SingleCountBudgetView {
      val postedExpenses = settledLedgerDebitsMinor.fold(0L) { acc, v -> Math.addExact(acc, v) }
      val reservedCommitments =
          pendingVaultCommitmentsMinor.fold(0L) { acc, v -> Math.addExact(acc, v) }
      val fiscalBackedMinor = linkedSiatInvoicesMinor.fold(0L) { acc, v -> Math.addExact(acc, v) }
      val atsMinor =
          verifiedWalletBalanceMinor?.let { bal -> Math.subtractExact(bal, reservedCommitments) }
      return SingleCountBudgetView(
          postedExpensesMinor = postedExpenses,
          reservedCommitmentsMinor = reservedCommitments,
          fiscalBackedPortionMinor = fiscalBackedMinor.coerceAtMost(postedExpenses),
          availableToSpendMinor = atsMinor,
          atsReliable = verifiedWalletBalanceMinor != null,
      )
    }
  }
}

data class SingleCountBudgetView(
    val postedExpensesMinor: Long,
    val reservedCommitmentsMinor: Long,
    val fiscalBackedPortionMinor: Long,
    val availableToSpendMinor: Long?,
    val atsReliable: Boolean,
)
