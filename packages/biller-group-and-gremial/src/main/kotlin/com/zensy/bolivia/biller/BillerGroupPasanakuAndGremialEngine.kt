package com.zensy.bolivia.biller

import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.BillerAndGroupConciliationPort
import com.zensy.bolivia.ports.BillerEcosystem
import com.zensy.bolivia.ports.BillerLookupResult
import com.zensy.bolivia.ports.GroupCollectionKind
import com.zensy.bolivia.ports.LedgerEnvelopeScope
import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.UnitConciliationState
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.ports.VaultState
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
data class DirectUnitPaymentSlot(
    val slotId: String,
    val opaqueUnitCode: String,
    val expectedMinor: Long,
    val settledMinor: Long = 0L,
    val directBeneficiaryAccountMasked: String,
    val providerQrReference: String,
    val state: UnitConciliationState = UnitConciliationState.PENDIENTE,
    val exceptionReasonEs: String? = null,
    val appliedProviderTxIds: List<String> = emptyList(),
)

@Serializable
data class DirectBeneficiaryCollection(
    val collectionId: String,
    val adminUserId: String,
    val kind: GroupCollectionKind,
    val periodKey: String,
    val beneficiaryMerchantId: String,
    val beneficiaryLegalName: String,
    val beneficiaryCodEif: String,
    val beneficiaryCuentaMasked: String,
    val zensyCustodyMinor: Long = 0L, // INVARIANT RN-B12: ALWAYS ZERO!
    val slots: List<DirectUnitPaymentSlot>,
)

@Serializable
data class PasanakuTurnNote(
    val turnNumber: Int,
    val participantAlias: String,
    val dueDateIso: String,
    val manualPeerReceiptNote: String = "",
    val markedDoneManually: Boolean = false,
)

@Serializable
data class ZeroCustodyPasanakuNotebook(
    val notebookId: String,
    val creatorUserId: String,
    val groupAlias: String,
    val nonCustodialDisclaimerAccepted: Boolean,
    val legalNoticeEs: String,
    val turns: List<PasanakuTurnNote>,
)

@Serializable
data class TaggedLedgerEntry(
    val txId: String,
    val amountMinor: Long,
    val scope: LedgerEnvelopeScope,
    val description: String,
)

@Serializable
data class SingleLedgerGremialCloseSummary(
    val grossMerchantSalesMinor: Long,
    val merchantRestockCogsMinor: Long,
    val netMerchantMarginMinor: Long,
    val internalMarginTransferredToHomeMinor: Long,
    val merchantRetainedOperatingMinor: Long,
    val householdIncomePlusTransfersMinor: Long,
    val householdExpensesMinor: Long,
    val householdNetOperatingMinor: Long,
    val consolidatedSingleLedgerNetMinor: Long,
)

@Serializable
data class SupportPaymentEvidenceDiagnostic(
    val vaultItemId: String,
    val statusCategory: String,
    val safeAgentInstructionEs: String,
    val allowManualRetry: Boolean,
)

/** Explicit Single-Ledger Gremial vs. Household projector (`Claude P1-8`). */
object SingleLedgerGremialProjector {
  fun project(entries: List<TaggedLedgerEntry>): SingleLedgerGremialCloseSummary =
      BillerGroupPasanakuAndGremialEngine.computeSingleLedgerGremialSummary(entries)
}

/**
 * QWB-3 (`EB-04`, `REQ-B27..36`, `RN-B12..13`, `SB-15`):
 * - Real Bolivian Biller Ecosystems (`Libélula/Todotix SRL`, `Síntesis/PagosNet`, `PagoFácil`,
 *   `Open BCB`, plus `RUAT` & `UNIVida SOAT` reminder-only portals per `Dot`).
 * - Direct-to-Beneficiary Condo Expensas & School Fee Splits (`0` Zensy fund custody, strict opaque
 *   `ALU-*` minor-PII blocker `SB-15` rejecting all-digit CIs and all-letter names + server token
 *   generator, and idempotent `providerTxId` discrepancy exception tray).
 * - Zero-Custody Pasanaku Calendar Notebook (`Ley 393 Art. 491` non-custodial invariant + Bolivia
 *   quiet-hours `22:00..06:59 America/La_Paz` reminder guard `RN-22`).
 * - Analytical `"Comerciante / Gremial QR vs. Hogar"` view over a SINGLE ledger (`0` sub-accounts,
 *   `0` double counting on internal `Negocio -> Hogar` transfers).
 */
class BillerGroupPasanakuAndGremialEngine : BillerAndGroupConciliationPort {

  companion object {
    private val LA_PAZ_ZONE = ZoneId.of("America/La_Paz")
    private val SECURE_RANDOM = SecureRandom()
    private const val LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private val BILLER_CODE_REGEX = Regex("^[A-Za-z0-9_-]{2,32}$")
    private val PROVIDER_TX_REGEX = Regex("^PTX-[A-Za-z0-9_-]{4,40}$")
    private val SCHOOL_OPAQUE_UNIT_REGEX = Regex("^ALU-[A-Z0-9]{4,12}$")
    private val CONDO_UNIT_REGEX = Regex("^(DPTO|CASA|LOCAL|PARQ)-[A-Z0-9]{1,8}$")
    private val PERIOD_KEY_REGEX = Regex("^20\\d{2}-(0[1-9]|1[0-2])$")
    // Substring match (NO \b) so concatenated PII like ALU-HIJOJUAN1 is also caught (`Claude P1-5`)
    private val MINOR_PII_FORBIDDEN_SUBSTRINGS =
        Regex(
            "(niño|nino|niña|nina|hijo|hija|alumn|estud|menor|colegio|curso)",
            RegexOption.IGNORE_CASE)
    private val CUSTODIAL_FORBIDDEN_ALIAS =
        Regex("(\\d{6,}|\\bcta\\b|cuenta|bcb1:|qr\\s*cobro)", RegexOption.IGNORE_CASE)

    const val LEY_393_PASANAKU_NOTICE =
        "AVISO REGULATORIO ASFI (Ley 393 Art. 491): Zensy NO recauda, custodia, administra ni rota fondos de pasanakus. Este módulo funciona exclusivamente como calendario y libreta informativa entre conocidos."

    /**
     * Generates server-issued opaque school slot tokens with zero PII (`Claude P1-5`, `Codex
     * BO-06`).
     */
    fun generateServerOpaqueSchoolCodes(count: Int): List<String> {
      require(count in 1..50) { "UNIT_COUNT_MUST_BE_1_TO_50" }
      val generated = linkedSetOf<String>()
      while (generated.size < count) {
        val l1 = LETTERS[SECURE_RANDOM.nextInt(LETTERS.length)]
        val l2 = LETTERS[SECURE_RANDOM.nextInt(LETTERS.length)]
        val d1 = DIGITS[SECURE_RANDOM.nextInt(DIGITS.length)]
        val d2 = DIGITS[SECURE_RANDOM.nextInt(DIGITS.length)]
        val l3 = LETTERS[SECURE_RANDOM.nextInt(LETTERS.length)]
        val d3 = DIGITS[SECURE_RANDOM.nextInt(DIGITS.length)]
        generated.add("ALU-$d1$d2$l1$l2$d3$l3")
      }
      return generated.toList()
    }

    /**
     * Validates an opaque school token (`SB-15`): must match `^ALU-[A-Z0-9]{4,12}$`, contain at
     * least 1 letter AND 1 digit after `ALU-` (blocking pure CIs `ALU-9876543` and pure names
     * `ALU-JUANPEREZ`), and contain zero forbidden minor-PII substrings.
     */
    fun isStrictOpaqueSchoolCode(rawCode: String): Boolean {
      val code = rawCode.trim().uppercase()
      if (!SCHOOL_OPAQUE_UNIT_REGEX.matches(code)) return false
      if (MINOR_PII_FORBIDDEN_SUBSTRINGS.containsMatchIn(code)) return false
      val suffix = code.removePrefix("ALU-")
      val hasLetter = suffix.any { it in 'A'..'Z' }
      val hasDigit = suffix.any { it in '0'..'9' }
      return hasLetter && hasDigit
    }

    /** Enforces Bolivia quiet hours (`22:00..06:59 America/La_Paz`, `RN-22`). */
    fun canSendProactiveBoliviaReminder(instantUtc: Instant): Boolean {
      val localHour = ZonedDateTime.ofInstant(instantUtc, LA_PAZ_ZONE).hour
      return localHour in 7..21
    }

    fun computeSingleLedgerGremialSummary(
        entries: List<TaggedLedgerEntry>
    ): SingleLedgerGremialCloseSummary {
      var sales = 0L
      var cogs = 0L
      var hhIncome = 0L
      var hhExpense = 0L
      var internalToHome = 0L

      for (e in entries) {
        require(e.amountMinor >= 0L) { "Ledger entry amountMinor must be >= 0" }
        when (e.scope) {
          LedgerEnvelopeScope.MERCHANT_SALE_QR -> sales = Math.addExact(sales, e.amountMinor)
          LedgerEnvelopeScope.MERCHANT_RESTOCK_COGS -> cogs = Math.addExact(cogs, e.amountMinor)
          LedgerEnvelopeScope.HOUSEHOLD_INCOME -> hhIncome = Math.addExact(hhIncome, e.amountMinor)
          LedgerEnvelopeScope.HOUSEHOLD_EXPENSE ->
              hhExpense = Math.addExact(hhExpense, e.amountMinor)
          LedgerEnvelopeScope.INTERNAL_MARGIN_TO_HOUSEHOLD ->
              internalToHome = Math.addExact(internalToHome, e.amountMinor)
        }
      }

      val netMerchantMargin = Math.subtractExact(sales, cogs)
      val merchantRetained = Math.subtractExact(netMerchantMargin, internalToHome)
      val hhOperatingIn = Math.addExact(hhIncome, internalToHome)
      val hhNetOperating = Math.subtractExact(hhOperatingIn, hhExpense)
      val consolidatedNet = Math.addExact(merchantRetained, hhNetOperating)

      return SingleLedgerGremialCloseSummary(
          grossMerchantSalesMinor = sales,
          merchantRestockCogsMinor = cogs,
          netMerchantMarginMinor = netMerchantMargin,
          internalMarginTransferredToHomeMinor = internalToHome,
          merchantRetainedOperatingMinor = merchantRetained,
          householdIncomePlusTransfersMinor = hhOperatingIn,
          householdExpensesMinor = hhExpense,
          householdNetOperatingMinor = hhNetOperating,
          consolidatedSingleLedgerNetMinor = consolidatedNet,
      )
    }

    fun buildSupportEvidence(item: VaultQrItem): SupportPaymentEvidenceDiagnostic {
      return when {
        item.antiQuishLevel == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH ->
            SupportPaymentEvidenceDiagnostic(
                vaultItemId = item.id,
                statusCategory = "BLOCKED_SECURITY",
                safeAgentInstructionEs =
                    "BLOQUEADO POR ESCUDO ANTI-QUISHING: No instruir pago. El titular descifrado no coincide con el comercio anunciado.",
                allowManualRetry = false,
            )
        item.state == VaultState.EN_PROCESO ||
            item.railStage == RailSettlementStage.INTERMEDIARY_RECEIVED ||
            item.railStage == RailSettlementStage.TIMEOUT_PENDING_STATUS ->
            SupportPaymentEvidenceDiagnostic(
                vaultItemId = item.id,
                statusCategory = "IN_FLIGHT_DO_NOT_REPAY",
                safeAgentInstructionEs =
                    "OPERACIÓN EN PROCESO EN RIEL BANCARIO: Prohibido pedir al usuario que vuelva a pagar. Ejecutar reconciliación payment-status primero.",
                allowManualRetry = false,
            )
        item.state == VaultState.PAGADO || item.railStage == RailSettlementStage.SETTLED_FINAL ->
            SupportPaymentEvidenceDiagnostic(
                vaultItemId = item.id,
                statusCategory = "SETTLED_CONFIRMED",
                safeAgentInstructionEs =
                    "PAGO LIQUIDADO Y CONCILIADO: Comprobante confirmado por el proveedor.",
                allowManualRetry = false,
            )
        else ->
            SupportPaymentEvidenceDiagnostic(
                vaultItemId = item.id,
                statusCategory = "SAFE_TO_RETRY_NOT_SENT",
                safeAgentInstructionEs =
                    "NO ENVIADO AL RIEL: Sin débito registrado. Seguro regenerar o autorizar si sigue vigente.",
                allowManualRetry = item.state == VaultState.PENDIENTE,
            )
      }
    }
  }

  override fun lookupServiceDebtOrReminder(
      ecosystem: BillerEcosystem,
      billerCode: String,
      customerReference: String,
  ): BillerLookupResult {
    require(BILLER_CODE_REGEX.matches(billerCode.trim())) { "INVALID_BILLER_CODE" }
    val cleanRef = customerReference.trim()
    require(cleanRef.length in 3..32 && cleanRef.all { it.isLetterOrDigit() || it == '-' }) {
      "INVALID_CUSTOMER_REFERENCE"
    }
    val masked = if (cleanRef.length <= 4) "****$cleanRef" else "****" + cleanRef.takeLast(4)

    return when (ecosystem) {
      BillerEcosystem.RUAT_REMINDER_ONLY ->
          BillerLookupResult(
              ecosystem = ecosystem,
              billerCode = "RUAT_MUNICIPAL",
              referenceMasked = masked,
              amountMinor = null,
              dueDateIso = "2026-12-15",
              reminderOnlyPortalUrl =
                  "https://www.ruat.gob.bo/serviciosdisponibles/pagosqr/InicioPagosQr.jsf",
              directPaymentSupported = false,
          )
      BillerEcosystem.UNIVIDA_SOAT_REMINDER_ONLY ->
          BillerLookupResult(
              ecosystem = ecosystem,
              billerCode = "UNIVIDA_SOAT_2027",
              referenceMasked = masked,
              amountMinor = null,
              dueDateIso = "2026-12-31",
              reminderOnlyPortalUrl = "https://www.univida.bo/soat/precios",
              directPaymentSupported = false,
          )
      BillerEcosystem.LIBELULA_TODOTIX ->
          BillerLookupResult(
              ecosystem = ecosystem,
              billerCode = billerCode.trim().uppercase(),
              referenceMasked = masked,
              amountMinor = 35_000L,
              dueDateIso = "2026-11-30",
              directPaymentSupported = true,
          )
      BillerEcosystem.SINTESIS_PAGOSNET ->
          BillerLookupResult(
              ecosystem = ecosystem,
              billerCode = billerCode.trim().uppercase(),
              referenceMasked = masked,
              amountMinor = 21_400L,
              dueDateIso = "2026-11-29",
              directPaymentSupported = true,
          )
      BillerEcosystem.PAGOFACIL,
      BillerEcosystem.OPEN_BCB ->
          BillerLookupResult(
              ecosystem = ecosystem,
              billerCode = billerCode.trim().uppercase(),
              referenceMasked = masked,
              amountMinor = 14_900L,
              dueDateIso = "2026-11-30",
              directPaymentSupported = true,
          )
      BillerEcosystem.RED_ENLACE ->
          BillerLookupResult(
              ecosystem = ecosystem,
              billerCode = billerCode.trim().uppercase(),
              referenceMasked = masked,
              amountMinor = null,
              dueDateIso = "2026-11-30",
              directPaymentSupported = false,
          )
    }
  }

  fun createDirectCollection(
      adminUserId: UserId,
      kind: GroupCollectionKind,
      periodKey: String,
      beneficiary: VerifiedMerchantEntry,
      unitCodes: List<String>,
      unitAmountMinor: Long,
  ): DirectBeneficiaryCollection {
    require(!beneficiary.frozen) { "BENEFICIARY_MERCHANT_FROZEN" }
    require(PERIOD_KEY_REGEX.matches(periodKey.trim())) { "INVALID_PERIOD_KEY_EXPECTED_YYYY_MM" }
    require(unitCodes.size in 1..50) { "UNIT_COUNT_MUST_BE_1_TO_50" }
    require(unitAmountMinor in 100L..5_000_000L) { "INVALID_UNIT_AMOUNT_MINOR" }

    val normalizedCodes = unitCodes.map { it.trim().uppercase() }
    require(normalizedCodes.distinct().size == normalizedCodes.size) { "DUPLICATE_UNIT_CODES" }

    for (code in normalizedCodes) {
      // Never echo rejected $code in error message (`Claude P1-5`, `Codex BO-06`)
      require(!MINOR_PII_FORBIDDEN_SUBSTRINGS.containsMatchIn(code)) {
        "MINOR_PII_REJECTED_BY_SB15"
      }
      if (kind == GroupCollectionKind.SCHOOL_FEE_OPAQUE) {
        require(isStrictOpaqueSchoolCode(code)) { "SCHOOL_UNIT_CODE_MUST_BE_STRICT_OPAQUE_ALU_ID" }
      } else {
        require(CONDO_UNIT_REGEX.matches(code)) { "CONDO_UNIT_CODE_INVALID_FORMAT" }
      }
    }

    val maskedAcc = "****" + beneficiary.cuentaDestino.takeLast(4)
    val slots =
        normalizedCodes.map { code ->
          DirectUnitPaymentSlot(
              slotId = "slot_" + UUID.randomUUID().toString().replace("-", "").take(10),
              opaqueUnitCode = code,
              expectedMinor = unitAmountMinor,
              directBeneficiaryAccountMasked = "${beneficiary.codEIF} $maskedAcc",
              providerQrReference = "DIRECT-${beneficiary.merchantId.uppercase()}-$periodKey-$code",
          )
        }

    return DirectBeneficiaryCollection(
        collectionId = "grp_" + UUID.randomUUID().toString().replace("-", "").take(12),
        adminUserId = adminUserId.value,
        kind = kind,
        periodKey = periodKey.trim(),
        beneficiaryMerchantId = beneficiary.merchantId,
        beneficiaryLegalName = beneficiary.legalName,
        beneficiaryCodEif = beneficiary.codEIF,
        beneficiaryCuentaMasked = maskedAcc,
        zensyCustodyMinor = 0L,
        slots = slots,
    )
  }

  /**
   * Reconciles a direct-to-beneficiary provider settlement event with `providerTxId` idempotency
   * and terminal-state protection (`Claude P1-6`, `Codex BO-07`):
   * - Already `CONCILIADO_DIRECTO` or duplicate `providerTxId` -> idempotent no-op!
   * - Accumulates distinct partial payments via `Math.addExact`.
   */
  fun reconcileDirectSlotConfirmation(
      collection: DirectBeneficiaryCollection,
      slotId: String,
      confirmedAmountMinor: Long,
      providerTxId: String = "PTX-DEFAULT-01",
  ): DirectBeneficiaryCollection {
    require(confirmedAmountMinor > 0L) { "CONFIRMED_AMOUNT_MUST_BE_POSITIVE" }
    val cleanPtx = providerTxId.trim()
    require(PROVIDER_TX_REGEX.matches(cleanPtx)) { "INVALID_PROVIDER_TX_ID" }

    var found = false
    val updatedSlots =
        collection.slots.map { slot ->
          if (slot.slotId != slotId) {
            slot
          } else {
            found = true
            if (slot.state == UnitConciliationState.CONCILIADO_DIRECTO ||
                cleanPtx in slot.appliedProviderTxIds) {
              slot
            } else {
              val accumulated = Math.addExact(slot.settledMinor, confirmedAmountMinor)
              val nextTxIds = slot.appliedProviderTxIds + cleanPtx
              if (accumulated == slot.expectedMinor) {
                slot.copy(
                    settledMinor = accumulated,
                    state = UnitConciliationState.CONCILIADO_DIRECTO,
                    exceptionReasonEs = null,
                    appliedProviderTxIds = nextTxIds,
                )
              } else {
                slot.copy(
                    settledMinor = accumulated,
                    state = UnitConciliationState.EXCEPCION_MONTO,
                    exceptionReasonEs =
                        "Excepción de importe: esperado Bs ${slot.expectedMinor / 100}.${"%02d".format(slot.expectedMinor % 100)}, acumulado Bs ${accumulated / 100}.${"%02d".format(accumulated % 100)}.",
                    appliedProviderTxIds = nextTxIds,
                )
              }
            }
          }
        }
    if (!found) throw NoSuchElementException("SLOT_NOT_FOUND")
    return collection.copy(zensyCustodyMinor = 0L, slots = updatedSlots)
  }

  fun createZeroCustodyPasanakuNotebook(
      creatorUserId: UserId,
      groupAlias: String,
      participantAliases: List<String>,
      startDateIso: String,
      disclaimerAccepted: Boolean,
  ): ZeroCustodyPasanakuNotebook {
    require(disclaimerAccepted) { "PASANAKU_NON_CUSTODIAL_DISCLAIMER_REQUIRED" }
    val cleanAlias = groupAlias.trim()
    require(cleanAlias.length in 3..64) { "INVALID_PASANAKU_ALIAS" }
    require(participantAliases.size in 2..24) { "PASANAKU_PARTICIPANTS_2_TO_24" }
    require(!CUSTODIAL_FORBIDDEN_ALIAS.containsMatchIn(cleanAlias)) {
      "CUSTODIAL_ACCOUNT_REFERENCE_FORBIDDEN_IN_PASANAKU"
    }

    val baseDate = java.time.LocalDate.parse(startDateIso)
    val turns =
        participantAliases.mapIndexed { idx, p ->
          val alias = p.trim()
          require(alias.length in 2..40) { "INVALID_PARTICIPANT_ALIAS" }
          require(!CUSTODIAL_FORBIDDEN_ALIAS.containsMatchIn(alias)) {
            "CUSTODIAL_ACCOUNT_REFERENCE_FORBIDDEN_IN_PARTICIPANT"
          }
          PasanakuTurnNote(
              turnNumber = idx + 1,
              participantAlias = alias,
              dueDateIso = baseDate.plusMonths(idx.toLong()).toString(),
          )
        }

    return ZeroCustodyPasanakuNotebook(
        notebookId = "psk_" + UUID.randomUUID().toString().replace("-", "").take(12),
        creatorUserId = creatorUserId.value,
        groupAlias = cleanAlias,
        nonCustodialDisclaimerAccepted = true,
        legalNoticeEs = LEY_393_PASANAKU_NOTICE,
        turns = turns,
    )
  }
}
