package com.zensy.bolivia.service

import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.Serializable

// ============================================================================
// F-03..F-10 + Unified Multi-Turn Clean Conversational Agent Engine
// 100% Deterministic Integer / BigDecimal HALF_EVEN Math — Zero LLM Arithmetic
// ============================================================================

@Serializable
data class BasketPatchResponseDto(
    val appliedChangesEs: List<String>,
    val updatedPlan: AgenticBasketPlanResponseDto,
)

@Serializable
data class WhatsAppQrBridgeResultDto(
    val verified: Boolean,
    val blockedByAntiQuishing: Boolean,
    val expectedMerchantId: String,
    val expectedLegalName: String,
    val resolvedTitularDestino: String,
    val resolvedAmountMinor: Long?,
    val reasonEs: String,
    val vaultItem: VaultQrItem? = null,
)

@Serializable
data class VaquitaSlotDto(
    val participantIndex: Int,
    val labelEs: String,
    val shareMinor: Long,
    val directTransferNoteEs: String,
)

@Serializable
data class BasketVaquitaSplitDto(
    val vaquitaId: String,
    val titleEs: String,
    val totalAmountMinor: Long,
    val participantCount: Int,
    val baseShareMinor: Long,
    val organizerShareMinor: Long,
    val organizerAlias: String,
    val whatsappShareUrl: String,
    val slots: List<VaquitaSlotDto>,
    val zeroCustodyNoticeEs: String =
        "Cobranza directa al organizador (Bs 0,00 en custodia de Zensy). Cada amigo transfiere su cuota exacta por QR \$imple.",
)

@Serializable
data class HipervaleCashierDiffVerificationDto(
    val verified: Boolean,
    val blockedByGuardrail: Boolean,
    val voucherFaceBob: Int,
    val basketTotalMinor: Long,
    val expectedDifferenceMinor: Long,
    val cashierQrAmountMinor: Long?,
    val resolvedMerchantTitular: String,
    val fullPurchaseSiat13CreditMinor: Long,
    val reasonEs: String,
    val vaultItem: VaultQrItem? = null,
)

@Serializable
data class WeeklyHipervaleTrancheDto(
    val weekIndex: Int,
    val labelSuffix: String,
    val faceValueBob: Int,
    val scheduledDateBotIso: String,
    val status: String, // EMITIDO_ACTIVO | PROGRAMADO_LUNES
    val issuedCard: HipervaleIssuedCardDto? = null,
)

@Serializable
data class WeeklyHipervaleSeriesDto(
    val seriesId: String,
    val mode: String,
    val city: BoliviaCityCode,
    val totalRemittanceBob: Int,
    val totalRemittanceMinor: Long,
    val estimatedTotalUsdFormatted: String,
    val beneficiaryName: String,
    val senderName: String,
    val tranches: List<WeeklyHipervaleTrancheDto>,
    val headlineEs: String,
)

@Serializable
data class HouseholdInflationLineDto(
    val itemQuery: String,
    val baselineUnitMinor: Long,
    val currentBestUnitMinor: Long,
    val deltaMinor: Long,
    val deltaBps: Int,
    val bestMerchantName: String,
)

@Serializable
data class StockUpOpportunityDto(
    val title: String,
    val merchantName: String,
    val normalizedUnitLabelEs: String,
    val savingNoteEs: String,
)

@Serializable
data class HouseholdInflationReportDto(
    val city: BoliviaCityCode,
    val evaluatedListsCount: Int,
    val baselineCombinedMinor: Long,
    val currentCombinedMinor: Long,
    val monthlyDeltaMinor: Long,
    val overallInflationBps: Int,
    val headlineEs: String,
    val topRisingLines: List<HouseholdInflationLineDto>,
    val stockUpOpportunities: List<StockUpOpportunityDto>,
)

@Serializable
data class ChronicRefillQuoteDto(
    val refillId: String,
    val productQuery: String,
    val cadenceDays: Int,
    val daysUntilDue: Int,
    val dueAlertActive: Boolean,
    val bestMerchantId: String,
    val bestMerchantName: String,
    val bestSku: String,
    val bestTitle: String,
    val bestUnitPriceMinor: Long,
    val runnerUpMerchantName: String,
    val runnerUpUnitPriceMinor: Long?,
    val annualizedSavingMinor: Long,
    val actionHintEs: String,
)

@Serializable
data class ChronicRefillRadarDto(
    val city: BoliviaCityCode,
    val items: List<ChronicRefillQuoteDto>,
    val dueSoonCount: Int,
    val headlineEs: String,
)

@Serializable
data class SiatXmlFlywheelResultDto(
    val accepted: Boolean,
    val merchantId: String,
    val merchantDisplayName: String,
    val city: BoliviaCityCode,
    val contributedItemsCount: Int,
    val contributedTitles: List<String>,
    val siatCredit13Minor: Long,
    val bonusAiTurnsAwarded: Int,
    val piiStrippedGuaranteeEs: String =
        "0% PII: tu NIT, razón social y CUF jamás ingresan al índice comunitario de precios; solo se registran ítems y precios unitarios por sucursal.",
    val headlineEs: String,
)

@Serializable
data class AgentQuickFollowUpDto(
    val labelEs: String,
    val promptEs: String,
)

@Serializable
data class CleanAgentTurnResponseDto(
    val turnId: String,
    val intentKind: String,
    val replyTextEs: String,
    val cardKind: String, // BASKET_PLAN | VAQUITA_SPLIT | WHATSAPP_QR_VERIFIED | HIPERVALE_OPT | HIPERVALE_SERIES | INFLATION_REPORT | REFILL_RADAR | SIAT_FLYWHEEL_REWARD | FINANCE_SUMMARY
    val appliedPatchesEs: List<String> = emptyList(),
    val basketPlan: AgenticBasketPlanResponseDto? = null,
    val vaquitaSplit: BasketVaquitaSplitDto? = null,
    val whatsappQrBridge: WhatsAppQrBridgeResultDto? = null,
    val hipervaleOpt: HipervaleOptimizationResultDto? = null,
    val hipervaleSeries: WeeklyHipervaleSeriesDto? = null,
    val inflationReport: HouseholdInflationReportDto? = null,
    val refillRadar: ChronicRefillRadarDto? = null,
    val siatFlywheel: SiatXmlFlywheelResultDto? = null,
    val activePerks: List<String> = emptyList(),
    val suggestedFollowUps: List<AgentQuickFollowUpDto> = emptyList(),
)

class BoliviaAgenticConversationAndBlocksEngine(
    private val workspace: BoliviaAiWorkspaceService,
    private val shopping: BoliviaAgenticShoppingAndHipervaleEngine,
    private val clock: Clock = Clock.systemUTC(),
) {
  companion object {
    private val BOLIVIA_ZONE = ZoneId.of("America/La_Paz")
    private const val MAX_SESSIONS = 1_500
    private val MERCHANT_CANONICAL_NAMES =
        mapOf(
            "icnorte" to Pair("IC NORTE S.A.", setOf("IC NORTE S A", "IC NORTE SA", "IC NORTE")),
            "hipermaxi" to Pair("HIPERMAXI S.A.", setOf("HIPERMAXI S A", "HIPERMAXI SA", "HIPERMAXI")),
            "fidalga" to Pair("SUPERMERCADOS FIDALGA", setOf("SUPERMERCADOS FIDALGA S A", "SUPERMERCADOS FIDALGA SA", "SUPERMERCADOS FIDALGA", "FIDALGA S A", "FIDALGA SA")),
            "amarket" to Pair("AMARKET BOLIVIA", setOf("AMARKET BOLIVIA S A", "AMARKET BOLIVIA SA", "AMARKET BOLIVIA", "AMARKET S A", "AMARKET SA")),
            "farmacorp" to Pair("FARMACORP S.A.", setOf("FARMACORP S A", "FARMACORP SA", "FARMACORP")),
            "chavez" to Pair("FARMACIAS CHAVEZ S.A.", setOf("FARMACIAS CHAVEZ S A", "FARMACIAS CHAVEZ SA")),
        )
    private fun normalizeCanonicalTitular(raw: String): String =
        UnitPriceNormalizer.foldAsciiLower(UntrustedTextSanitizer.sanitizeForDisplay(raw))
            .replace(Regex("[._\\-]+"), " ")
            .replace(Regex("[^a-z0-9 ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .uppercase()

    private val SAFE_DECIMAL_RE = Regex("^\\d{1,7}(?:[.,]\\d{1,4})?$")
    private val STRICT_CUF_RE = Regex("^[A-Za-z0-9]{16,64}$")

    private fun parseSafeDecimal(raw: String): BigDecimal? {
      val clean = raw.trim()
      if (clean.length !in 1..14 || !SAFE_DECIMAL_RE.matches(clean)) return null
      return clean.replace(",", ".").toBigDecimalOrNull()
    }
    private val SIAT_NIT_TO_MERCHANT =
        mapOf(
            "1028419025" to Pair("hipermaxi", "Hipermaxi"),
            "1028331020" to Pair("fidalga", "Supermercados Fidalga"),
            "1020458021" to Pair("icnorte", "IC Norte"),
            "1029512028" to Pair("amarket", "Amarket"),
            "1028395027" to Pair("farmacorp", "Farmacorp S.A."),
            "1025678029" to Pair("chavez", "Farmacias Chávez S.A."),
        )
    private val SAMPLE_SIMPLE_QR_RE =
        Regex("^SIMPLEQR\\|([^|]+)\\|(\\d{2,9})\\|([^|]+)$", RegexOption.IGNORE_CASE)
  }

  private data class UserConversationState(
      var activeCity: BoliviaCityCode = BoliviaCityCode.SCZ,
      var activeItems: MutableList<ShoppingBasketItemReq> = mutableListOf(),
      var activePerks: MutableSet<String> = linkedSetOf(),
      var activeMaxBudgetMinor: Long? = null,
      var lastPlan: AgenticBasketPlanResponseDto? = null,
      var lastTouchedMs: Long = 0L,
  )

  private data class ChronicRefillItem(
      val refillId: String,
      val productQuery: String,
      val cadenceDays: Int,
      val daysUntilDue: Int,
  )

  private val sessionsByUser = ConcurrentHashMap<String, UserConversationState>()
  private val chronicByUser = ConcurrentHashMap<String, CopyOnWriteArrayList<ChronicRefillItem>>()
  private val vaquitasByUser = ConcurrentHashMap<String, CopyOnWriteArrayList<BasketVaquitaSplitDto>>()

  private fun stateFor(userId: UserId): UserConversationState {
    if (sessionsByUser.size >= MAX_SESSIONS && !sessionsByUser.containsKey(userId.value)) {
      val oldest = sessionsByUser.entries.minByOrNull { it.value.lastTouchedMs }?.key
      if (oldest != null) sessionsByUser.remove(oldest)
    }
    return sessionsByUser
        .computeIfAbsent(userId.value) { UserConversationState(lastTouchedMs = clock.millis()) }
        .also { it.lastTouchedMs = clock.millis() }
  }

  fun clearUserState(userId: UserId) {
    sessionsByUser.remove(userId.value)
    chronicByUser.remove(userId.value)
    vaquitasByUser.remove(userId.value)
  }

  private fun detectPerksMentioned(text: String): List<String> {
    val low = UnitPriceNormalizer.foldAsciiLower(text)
    val found = mutableListOf<String>()
    if (low.contains("bmsc") || low.contains("mercantil")) found.add("BMSC_SUPER_10")
    if (low.contains("bnb") || low.contains("nacional de bolivia")) found.add("BNB_SUPER_12")
    if (low.contains("bcp")) found.add("BCP_QR_8")
    if (low.contains("club hipermaxi") || low.contains("puntos hipermaxi")) found.add("CLUB_HIPERMAXI_5")
    if (low.contains("farmaclub")) found.add("FARMACLUB_10")
    return found
  }

  // ==========================================================================
  // F-04: Incremental Conversational Basket Patcher ("Modo Manos Ocupadas")
  // ==========================================================================

  fun patchShoppingBasket(
      userId: UserId,
      city: BoliviaCityCode,
      patchCommandEs: String,
      explicitCurrentItems: List<ShoppingBasketItemReq> = emptyList(),
      explicitPerks: List<String> = emptyList(),
      maxBudgetMinorOverride: Long? = null,
  ): BasketPatchResponseDto {
    val st = stateFor(userId)
    val cleanCmd = UntrustedTextSanitizer.sanitizeForDisplay(patchCommandEs).trim().take(400)
    val applied = mutableListOf<String>()
    val itemsSnapshot: List<ShoppingBasketItemReq>
    val perksSnapshot: List<String>
    val maxBudgetSnapshot: Long?

    synchronized(st) {
      st.activeCity = city
      if (explicitCurrentItems.isNotEmpty()) {
        st.activeItems =
            explicitCurrentItems
                .take(15)
                .map {
                  it.copy(
                      query = UntrustedTextSanitizer.sanitizeForDisplay(it.query).trim().take(100),
                      quantity = it.quantity.coerceIn(1, 24),
                  )
                }
                .filter { it.query.length >= 2 }
                .toMutableList()
      }
      if (explicitPerks.isNotEmpty()) {
        st.activePerks.clear()
        st.activePerks.addAll(explicitPerks.take(10).map { it.trim().uppercase() })
      }
      if (maxBudgetMinorOverride != null) {
        st.activeMaxBudgetMinor = maxBudgetMinorOverride.coerceIn(1_000L, 5_000_000L)
      }

      // 1) Detect banks / clubs perks mentioned in patch
      val mentionedPerks = detectPerksMentioned(cleanCmd)
      for (p in mentionedPerks) {
        if (st.activePerks.add(p)) {
          val label = BankAndClubPerkEngine.RULES[p]?.labelEs ?: p
          applied.add("Activamos beneficio bancario/club: $label")
        }
      }

      // 2) Detect new budget cap
      val budgetRe = Regex("(?:m[aá]ximo|tope|presupuesto|hasta)\\s*(?:de\\s*)?(?:Bs\\.?\\s*)?(\\d{2,5})", RegexOption.IGNORE_CASE)
      budgetRe.find(cleanCmd)?.groupValues?.get(1)?.toLongOrNull()?.let { bob ->
        st.activeMaxBudgetMinor = Math.multiplyExact(bob.coerceIn(20L, 50_000L), 100L)
        applied.add("Aplicamos tope máximo de Bs $bob,00")
      }

      // Split compound clauses ("cambia coca cola a retornable, quita 1 pepsi black y agrega 2 arroz")
      val clauses =
          cleanCmd
              .split(Regex("(?:,|;|\\s+y\\s+)", RegexOption.IGNORE_CASE))
              .map { it.trim() }
              .filter { it.length >= 3 }
              .take(12)

      for (clause in clauses) {
        val low = UnitPriceNormalizer.foldAsciiLower(clause)
        when {
          // Swap to retornable / zero / deslactosada
          low.contains("cambia") || low.contains("retornable") || low.contains("sin azucar") -> {
            val targetIdx =
                when {
                  low.contains("coca") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("coca") }
                  low.contains("pepsi") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("pepsi") }
                  low.contains("leche") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("leche") }
                  else -> -1
                }
            if (targetIdx >= 0) {
              val prev = st.activeItems[targetIdx]
              val nextQuery =
                  when {
                    low.contains("retornable") -> "Coca-Cola 2 L Retornable"
                    low.contains("zero") || low.contains("sin azucar") ->
                        if (low.contains("pepsi")) "Pepsi Black 2 L" else "Coca-Cola Zero 2 L"
                    low.contains("deslactosada") -> "Leche PIL Deslactosada 946 ml"
                    low.contains("3 l") || low.contains("3l") -> "Coca-Cola Original 3 L"
                    else -> prev.query
                  }
              st.activeItems[targetIdx] = prev.copy(query = nextQuery)
              applied.add("Cambiamos ${prev.query} → $nextQuery")
            }
          }
          // Remove or decrement ("quita 1 pepsi black", "elimina ibuprofeno", "sin bloqueador")
          low.startsWith("quita") || low.startsWith("saca") || low.startsWith("elimina") || low.startsWith("borra") || low.startsWith("sin ") -> {
            val qtyToRemove = Regex("\\b(\\d{1,2})\\b").find(low)?.groupValues?.get(1)?.toIntOrNull()
            val stripped = low.replace(Regex("^(?:quita|saca|elimina|borra|sin)\\s+(?:\\d{1,2}\\s+)?(?:el|la|los|las|un|una)?\\s*"), "").trim()
            val idx = findMatchingItemIndex(st.activeItems, stripped)
            if (idx >= 0) {
              val prev = st.activeItems[idx]
              if (qtyToRemove != null && !low.startsWith("elimina") && prev.quantity > qtyToRemove) {
                val nextQty = prev.quantity - qtyToRemove
                st.activeItems[idx] = prev.copy(quantity = nextQty)
                applied.add("Redujimos ${prev.query}: ${prev.quantity} → $nextQty")
              } else {
                st.activeItems.removeAt(idx)
                applied.add("Quitamos ${prev.query} de tu lista")
              }
            }
          }
          // Lock brand ("fija marca de leche pil")
          low.contains("fija") && low.contains("marca") -> {
            val stripped = low.replace(Regex(".*marca\\s*(?:de|del|en)?\\s*"), "").trim()
            val idx = findMatchingItemIndex(st.activeItems, stripped)
            if (idx >= 0) {
              val prev = st.activeItems[idx]
              st.activeItems[idx] = prev.copy(brandLocked = true)
              applied.add("Marca fijada en ${prev.query} (sin sustitución automática)")
            }
          }
          // Add item ("agrega 2 arroz 1kg", "pon 1 aceite fino", "añade 3 leches")
          low.startsWith("agrega") || low.startsWith("anade") || low.startsWith("pon") || low.startsWith("suma") -> {
            val payload = clause.replace(Regex("^(?:agrega|a[ñn]ade|pon(?:me)?|suma)\\s+", RegexOption.IGNORE_CASE), "").trim()
            val parsedAdd = shopping.aiBrain.parseDeterministic(payload)
            for (newItem in parsedAdd.items) {
              val existingIdx = findMatchingItemIndex(st.activeItems, UnitPriceNormalizer.foldAsciiLower(newItem.query))
              if (existingIdx >= 0) {
                val prev = st.activeItems[existingIdx]
                val nextQty = Math.addExact(prev.quantity.coerceIn(1, 24), newItem.quantity.coerceIn(1, 24)).coerceAtMost(24)
                st.activeItems[existingIdx] = prev.copy(quantity = nextQty)
                applied.add("Sumamos +${newItem.quantity} a ${prev.query} (total $nextQty)")
              } else if (st.activeItems.size < 15) {
                st.activeItems.add(newItem.copy(quantity = newItem.quantity.coerceIn(1, 24)))
                applied.add("Agregamos ${newItem.quantity}× ${newItem.query}")
              }
            }
          }
        }
      }

      if (st.activeItems.isEmpty()) {
        val fresh = shopping.aiBrain.parseDeterministic(cleanCmd)
        st.activeItems = fresh.items.take(15).toMutableList()
        if (applied.isEmpty()) applied.add("Armamos lista nueva con ${st.activeItems.size} producto(s)")
      } else if (applied.isEmpty()) {
        applied.add("Recalculamos tu lista actual con las preferencias vigentes")
      }
      itemsSnapshot = st.activeItems.toList()
      perksSnapshot = st.activePerks.toList()
      maxBudgetSnapshot = st.activeMaxBudgetMinor
    }

    val updated =
        shopping.planShoppingBasket(
            userId = userId,
            city = city,
            rawPrompt = cleanCmd,
            explicitItems = itemsSnapshot,
            maxBudgetMinorOverride = maxBudgetSnapshot,
            allowLlm = false,
            activePerks = perksSnapshot,
        )
    synchronized(st) { st.lastPlan = updated }
    return BasketPatchResponseDto(appliedChangesEs = applied, updatedPlan = updated)
  }

  private fun findMatchingItemIndex(items: List<ShoppingBasketItemReq>, rawTargetLow: String): Int {
    val tokens = rawTargetLow.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
    if (tokens.isEmpty()) return -1
    return items.indexOfFirst { item ->
      val hay = UnitPriceNormalizer.foldAsciiLower(item.query)
      tokens.any { hay.contains(it) }
    }
  }

  // ==========================================================================
  // F-03: Puente WhatsApp-to-Vault Anti-Quishing (IC Norte & WhatsApp Orders)
  // ==========================================================================

  fun verifyWhatsAppMerchantQrBridge(
      userId: UserId,
      expectedMerchantId: String,
      rawQrPayload: String,
      quotedMaxAmountMinor: Long? = null,
      requireExactAmountMinor: Long? = null,
  ): WhatsAppQrBridgeResultDto {
    val normId = expectedMerchantId.trim().lowercase().ifEmpty { "icnorte" }
    val (legalName, allowedExactTitulares) =
        MERCHANT_CANONICAL_NAMES[normId] ?: Pair("IC NORTE S.A.", setOf("IC NORTE S A", "IC NORTE SA", "IC NORTE"))
    val cleanQr = rawQrPayload.trim()
    require(cleanQr.length in 8..1_500) { "INVALID_WHATSAPP_QR_PAYLOAD" }

    // Jarvis P0 #1: gate SIMPLEQR| strictly to non-production sandbox environments AND require exact canonical titular
    val simpleMatch =
        if (workspace.operatingEnvironment != BoliviaOperatingEnvironment.LIVE_EIF_PRODUCTION)
            SAMPLE_SIMPLE_QR_RE.find(cleanQr)
        else null
    if (simpleMatch != null) {
      val orderRef = UntrustedTextSanitizer.sanitizeForDisplay(simpleMatch.groupValues[1])
      val amtMinor = simpleMatch.groupValues[2].toLongOrNull() ?: 0L
      val titularDisplay =
          UntrustedTextSanitizer.sanitizeForDisplay(simpleMatch.groupValues[3])
              .replace('_', ' ')
              .replace(Regex("\\s+"), " ")
              .trim()
      val titularCanonical = normalizeCanonicalTitular(titularDisplay)
      val merchantMatches = titularCanonical in allowedExactTitulares
      val amountInvalid =
          amtMinor <= 0L ||
              (requireExactAmountMinor != null && amtMinor != requireExactAmountMinor) ||
              (quotedMaxAmountMinor != null && quotedMaxAmountMinor > 0L && amtMinor > quotedMaxAmountMinor)
      if (!merchantMatches) {
        return WhatsAppQrBridgeResultDto(
            verified = false,
            blockedByAntiQuishing = true,
            expectedMerchantId = normId,
            expectedLegalName = legalName,
            resolvedTitularDestino = titularDisplay,
            resolvedAmountMinor = amtMinor,
            reasonEs =
                "¡Alerta Anti-Quishing! El QR recibido ($orderRef) apunta a '$titularDisplay' y NO coincide exactamente con $legalName. Pago bloqueado.",
        )
      }
      if (amountInvalid) {
        val reason =
            if (requireExactAmountMinor != null)
                "¡Alerta de monto en caja! El QR cobra ${UnitPriceNormalizer.formatBsComma(amtMinor)}, pero la diferencia exacta esperada es ${UnitPriceNormalizer.formatBsComma(requireExactAmountMinor)}."
            else
                "Revisión requerida: el QR cobra ${UnitPriceNormalizer.formatBsComma(amtMinor)}, fuera del tope autorizado (${UnitPriceNormalizer.formatBsComma(quotedMaxAmountMinor ?: 0L)})."
        return WhatsAppQrBridgeResultDto(
            verified = false,
            blockedByAntiQuishing = true,
            expectedMerchantId = normId,
            expectedLegalName = legalName,
            resolvedTitularDestino = titularDisplay,
            resolvedAmountMinor = amtMinor,
            reasonEs = reason,
        )
      }
      val safeRefToken = orderRef.replace(Regex("[^A-Za-z0-9]"), "").take(20).ifEmpty { "WAQR" }
      val bcbSandboxPayload = "BCB1:ENC:WA_${normId.uppercase()}_${safeRefToken}_$amtMinor"
      val intake =
          workspace.shareAndIntake(
              userId = userId,
              rawPayload = bcbSandboxPayload,
              sourceHint = "WhatsApp Delivery $legalName ($orderRef)",
              expectedMerchantHint = legalName,
              userNote = "Puente WhatsApp-to-Vault verificado ($orderRef · ${UnitPriceNormalizer.formatBsComma(amtMinor)})",
          )
      return WhatsAppQrBridgeResultDto(
          verified = true,
          blockedByAntiQuishing = false,
          expectedMerchantId = normId,
          expectedLegalName = legalName,
          resolvedTitularDestino = titularDisplay,
          resolvedAmountMinor = amtMinor,
          reasonEs =
              "QR verificado ($orderRef): destinatario confirmado $titularDisplay ($legalName) por ${UnitPriceNormalizer.formatBsComma(amtMinor)}. Guardado en tu Bóveda QR listo para firma P-256.",
          vaultItem = intake.vaultItem,
      )
    }

    // Standard BCB / EMVCo intake through full workspace Anti-Quishing evaluator
    val intake =
        workspace.shareAndIntake(
            userId = userId,
            rawPayload = cleanQr,
            sourceHint = "WhatsApp Delivery $legalName",
            expectedMerchantHint = legalName,
            userNote = "Puente WhatsApp-to-Vault",
        )
    val item = intake.vaultItem
    val titular = item?.decryptedCobro?.titularDestino ?: "DESCONOCIDO"
    val amt = item?.decryptedCobro?.importeMinor
    // Jarvis P0 #1: require VERIFIED_MERCHANT AND exact canonical titular match!
    val isQuish =
        item == null ||
            item.antiQuishLevel != AntiQuishingLevel.VERIFIED_MERCHANT ||
            normalizeCanonicalTitular(titular) !in allowedExactTitulares
    val isAmountBad =
        (requireExactAmountMinor != null && (amt == null || amt != requireExactAmountMinor)) ||
            (amt != null && quotedMaxAmountMinor != null && quotedMaxAmountMinor > 0L && amt > quotedMaxAmountMinor)
    return if (isQuish || isAmountBad) {
      // Jarvis P1 #6: archive blocked item immediately so it NEVER remains PENDIENTE (payable) in vault!
      if (item != null) {
        runCatching { workspace.archiveVaultQr(userId, item.id) }
      }
      WhatsAppQrBridgeResultDto(
          verified = false,
          blockedByAntiQuishing = true,
          expectedMerchantId = normId,
          expectedLegalName = legalName,
          resolvedTitularDestino = titular,
          resolvedAmountMinor = amt,
          reasonEs =
              if (isAmountBad)
                  "El monto del QR (${amt?.let { UnitPriceNormalizer.formatBsComma(it) } ?: "abierto/sin monto"}) no coincide con el monto autorizado. Retirado de pendientes por seguridad."
              else
                  "¡Alerta Anti-Quishing! El titular real '$titular' no está verificado como $legalName. Bloqueado y archivado.",
          vaultItem = null,
      )
    } else {
      WhatsAppQrBridgeResultDto(
          verified = true,
          blockedByAntiQuishing = false,
          expectedMerchantId = normId,
          expectedLegalName = legalName,
          resolvedTitularDestino = titular,
          resolvedAmountMinor = amt,
          reasonEs =
              "Titular oficial verificado: $titular (${amt?.let { UnitPriceNormalizer.formatBsComma(it) } ?: "monto abierto"}). Listo en tu Bóveda para pagar con firma P-256.",
          vaultItem = item,
      )
    }
  }

  // ==========================================================================
  // F-05: Churrasco / Basket + Vaquita QR en 1 Toque (0 Custody Split)
  // ==========================================================================

  fun createBasketVaquitaSplit(
      userId: UserId,
      titleEs: String,
      totalAmountMinor: Long,
      participantCount: Int,
      organizerAlias: String = "Organizador Zensy",
  ): BasketVaquitaSplitDto {
    require(totalAmountMinor in 100L..5_000_000L) { "INVALID_VAQUITA_TOTAL" }
    require(participantCount in 2..30) { "INVALID_VAQUITA_PARTICIPANTS_2_30" }
    val cleanTitle = UntrustedTextSanitizer.sanitizeForDisplay(titleEs).trim().take(72).ifEmpty { "Vaquita Zensy" }
    val cleanOrg = UntrustedTextSanitizer.sanitizeForDisplay(organizerAlias).trim().take(48).ifEmpty { "Organizador" }

    val baseShare = totalAmountMinor / participantCount.toLong()
    val remainder = totalAmountMinor % participantCount.toLong()
    val orgShare = baseShare + remainder
    // Exact integer conservation invariant
    check(Math.addExact(Math.multiplyExact(baseShare, (participantCount - 1).toLong()), orgShare) == totalAmountMinor)

    val vaquitaId = "vaq_" + UUID.randomUUID().toString().replace("-", "").take(8)
    val slots =
        (1..participantCount).map { idx ->
          val share = if (idx == 1) orgShare else baseShare
          VaquitaSlotDto(
              participantIndex = idx,
              labelEs = if (idx == 1) "$cleanOrg (Organizador)" else "Amigo #$idx",
              shareMinor = share,
              directTransferNoteEs =
                  if (idx == 1) "Asume diferencia de redondeo (${UnitPriceNormalizer.formatBsComma(remainder)})"
                  else "Transferencia directa por QR \$imple a $cleanOrg",
          )
        }
    val waMsg =
        "🤝 Vaquita Zensy ($cleanTitle): Total ${UnitPriceNormalizer.formatBsComma(totalAmountMinor)} entre $participantCount personas = ${UnitPriceNormalizer.formatBsComma(baseShare)} c/u. Transfiere directo a $cleanOrg por QR \$imple (Zensy 0 custodia)."
    val waUrl = "https://wa.me/?text=${URLEncoder.encode(waMsg, StandardCharsets.UTF_8)}"
    val dto =
        BasketVaquitaSplitDto(
            vaquitaId = vaquitaId,
            titleEs = cleanTitle,
            totalAmountMinor = totalAmountMinor,
            participantCount = participantCount,
            baseShareMinor = baseShare,
            organizerShareMinor = orgShare,
            organizerAlias = cleanOrg,
            whatsappShareUrl = waUrl,
            slots = slots,
        )
    val vaqList = vaquitasByUser.computeIfAbsent(userId.value) { CopyOnWriteArrayList() }
    vaqList.add(0, dto)
    while (vaqList.size > 20) vaqList.removeAt(vaqList.size - 1)
    return dto
  }

  // ==========================================================================
  // F-06: Modo Caja Híbrido (Hipervale Code 128B + QR Diferencia Exacta + SIAT 13%)
  // ==========================================================================

  fun verifyHipervaleCashierDifferenceQr(
      userId: UserId,
      voucherFaceBob: Int,
      basketTotalMinor: Long,
      cashierQrPayload: String,
  ): HipervaleCashierDiffVerificationDto {
    require(voucherFaceBob in 50..10_000) { "INVALID_VOUCHER_FACE_BOB" }
    require(basketTotalMinor in 100L..10_000_000L) { "INVALID_BASKET_TOTAL" }
    val voucherMinor = Math.multiplyExact(voucherFaceBob.toLong(), 100L)
    val expectedDiff = (basketTotalMinor - voucherMinor).coerceAtLeast(0L)
    val fullSiat13 = shopping.computeSiat13Minor(basketTotalMinor)
    if (expectedDiff == 0L) {
      return HipervaleCashierDiffVerificationDto(
          verified = true,
          blockedByGuardrail = false,
          voucherFaceBob = voucherFaceBob,
          basketTotalMinor = basketTotalMinor,
          expectedDifferenceMinor = 0L,
          cashierQrAmountMinor = 0L,
          resolvedMerchantTitular = "HIPERMAXI S.A.",
          fullPurchaseSiat13CreditMinor = fullSiat13,
          reasonEs = "Tu Hipervale cubre el 100% de la compra; no corresponde pagar diferencia por QR en caja.",
      )
    }

    // Jarvis P1 #7: F-06 requires EXACT difference match (rejects open-amount, 0, underpayment & overcharge)
    val bridge =
        verifyWhatsAppMerchantQrBridge(
            userId = userId,
            expectedMerchantId = "hipermaxi",
            rawQrPayload = cashierQrPayload,
            quotedMaxAmountMinor = expectedDiff,
            requireExactAmountMinor = expectedDiff,
        )
    if (!bridge.verified || bridge.resolvedAmountMinor != expectedDiff) {
      if (bridge.vaultItem != null) {
        runCatching { workspace.archiveVaultQr(userId, bridge.vaultItem.id) }
      }
      return HipervaleCashierDiffVerificationDto(
          verified = false,
          blockedByGuardrail = true,
          voucherFaceBob = voucherFaceBob,
          basketTotalMinor = basketTotalMinor,
          expectedDifferenceMinor = expectedDiff,
          cashierQrAmountMinor = bridge.resolvedAmountMinor,
          resolvedMerchantTitular = bridge.resolvedTitularDestino,
          fullPurchaseSiat13CreditMinor = fullSiat13,
          reasonEs = bridge.reasonEs,
          vaultItem = null,
      )
    }
    return HipervaleCashierDiffVerificationDto(
        verified = true,
        blockedByGuardrail = false,
        voucherFaceBob = voucherFaceBob,
        basketTotalMinor = basketTotalMinor,
        expectedDifferenceMinor = expectedDiff,
        cashierQrAmountMinor = bridge.resolvedAmountMinor,
        resolvedMerchantTitular = bridge.resolvedTitularDestino,
        fullPurchaseSiat13CreditMinor = fullSiat13,
        reasonEs =
            "Diferencia exacta verificada (${bridge.resolvedAmountMinor?.let { UnitPriceNormalizer.formatBsComma(it) } ?: ""}) para HIPERMAXI S.A. Lista en Bóveda QR + crédito 13% SIAT sobre el total (${UnitPriceNormalizer.formatBsComma(fullSiat13)}).",
        vaultItem = bridge.vaultItem,
    )
  }

  // ==========================================================================
  // F-07: Serie Semanal de Hipervales Programados (Vale 1/4..4/4 Diáspora)
  // ==========================================================================

  fun scheduleWeeklyHipervaleSeries(
      userId: UserId,
      city: BoliviaCityCode,
      totalRemittanceBob: Int,
      weeksCount: Int,
      beneficiaryName: String,
      senderName: String,
      mode: String = "B2C_FAMILY_DIASPORA",
      publicBaseUrl: String = "",
  ): WeeklyHipervaleSeriesDto {
    require(weeksCount in 2..4) { "WEEKLY_SERIES_WEEKS_2_TO_4" }
    val normMode = if (mode.uppercase().contains("B2B")) "B2B_CORPORATE_BONO" else "B2C_FAMILY_DIASPORA"
    val minPerTranche = if (normMode == "B2B_CORPORATE_BONO") 50 else 300
    require(totalRemittanceBob >= minPerTranche * weeksCount && totalRemittanceBob <= 20_000) {
      "WEEKLY_SERIES_MIN_TOTAL_${minPerTranche * weeksCount}_BOB"
    }

    val baseBob = totalRemittanceBob / weeksCount
    val remBob = totalRemittanceBob % weeksCount
    val todayBo = Instant.ofEpochMilli(clock.millis()).atZone(BOLIVIA_ZONE).toLocalDate()
    val nextMonday = todayBo.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))

    val tranches = mutableListOf<WeeklyHipervaleTrancheDto>()
    for (k in 1..weeksCount) {
      val trancheBob = if (k == 1) baseBob + remBob else baseBob
      val suffix = "(Vale $k/$weeksCount)"
      val dateIso = if (k == 1) todayBo.toString() else nextMonday.plusWeeks((k - 1).toLong()).toString()
      if (k == 1) {
        val issued =
            shopping.issueHipervaleFromBasket(
                userId = userId,
                mode = normMode,
                city = city,
                faceValueBob = trancheBob,
                beneficiaryName = beneficiaryName,
                senderName = senderName,
                splitCount = weeksCount,
                publicBaseUrl = publicBaseUrl,
            )
        tranches.add(
            WeeklyHipervaleTrancheDto(
                weekIndex = k,
                labelSuffix = suffix,
                faceValueBob = trancheBob,
                scheduledDateBotIso = dateIso,
                status = "EMITIDO_ACTIVO",
                issuedCard = issued,
            ))
      } else {
        tranches.add(
            WeeklyHipervaleTrancheDto(
                weekIndex = k,
                labelSuffix = suffix,
                faceValueBob = trancheBob,
                scheduledDateBotIso = dateIso,
                status = "PROGRAMADO_LUNES",
                issuedCard = null,
            ))
      }
    }
    val totalMinor = Math.multiplyExact(totalRemittanceBob.toLong(), 100L)
    return WeeklyHipervaleSeriesDto(
        seriesId = "hvser_" + UUID.randomUUID().toString().replace("-", "").take(8),
        mode = normMode,
        city = city,
        totalRemittanceBob = totalRemittanceBob,
        totalRemittanceMinor = totalMinor,
        estimatedTotalUsdFormatted = shopping.formatUsdFromBobMinor(totalMinor),
        beneficiaryName = UntrustedTextSanitizer.sanitizeForDisplay(beneficiaryName).trim().ifEmpty { "Familia en Bolivia" },
        senderName = UntrustedTextSanitizer.sanitizeForDisplay(senderName).trim().ifEmpty { "Remitente Zensy" },
        tranches = tranches,
        headlineEs =
            "Serie protegida creada: $weeksCount Hipervales semanales por Bs $totalRemittanceBob (${shopping.formatUsdFromBobMinor(totalMinor)}). Vale 1/$weeksCount (Bs ${tranches.first().faceValueBob}) ya está listo con Code 128B y los siguientes se liberan cada lunes.",
    )
  }

  // ==========================================================================
  // F-08: Termómetro de Inflación de Tu Hogar + Oportunidades Stock-Up Bs/L
  // ==========================================================================

  fun computeHouseholdInflationThermometer(
      userId: UserId,
      city: BoliviaCityCode,
  ): HouseholdInflationReportDto {
    val saved = shopping.ensureDefaultSavedLists(userId)
    var baselineTotal = 0L
    var currentTotal = 0L
    val lineComparisons = mutableListOf<HouseholdInflationLineDto>()

    for (list in saved) {
      for (item in list.items) {
        val baseLineSub = Math.multiplyExact(item.lastUnitPriceMinor.coerceAtLeast(0L), item.quantity.toLong())
        baselineTotal = Math.addExact(baselineTotal, baseLineSub)

        val comp = shopping.fourSupermarkets.compareFourSupermarkets(city, item.query)
        val allOffers =
            (comp.hipermaxiOffers + comp.fidalgaOffers + comp.icNorteOffers + comp.amarketOffers)
                .filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L && it.volumeConfirmedOnWeb }
        val best = allOffers.minByOrNull { it.unitPriceMinor }
        val curUnit = best?.unitPriceMinor ?: item.lastUnitPriceMinor
        val curSub = Math.multiplyExact(curUnit, item.quantity.toLong())
        currentTotal = Math.addExact(currentTotal, curSub)

        val deltaUnit = curUnit - item.lastUnitPriceMinor
        val deltaBps =
            if (item.lastUnitPriceMinor > 0L)
                BigDecimal(deltaUnit).multiply(BigDecimal(10_000)).divide(BigDecimal(item.lastUnitPriceMinor), 0, RoundingMode.HALF_EVEN).toInt()
            else 0
        lineComparisons.add(
            HouseholdInflationLineDto(
                itemQuery = item.query,
                baselineUnitMinor = item.lastUnitPriceMinor,
                currentBestUnitMinor = curUnit,
                deltaMinor = deltaUnit,
                deltaBps = deltaBps,
                bestMerchantName = best?.merchantDisplayName ?: "Referencia",
            ))
      }
    }

    val deltaTotal = currentTotal - baselineTotal
    val overallBps =
        if (baselineTotal > 0L)
            BigDecimal(deltaTotal).multiply(BigDecimal(10_000)).divide(BigDecimal(baselineTotal), 0, RoundingMode.HALF_EVEN).toInt()
        else 0

    val stockUps =
        listOf(
            StockUpOpportunityDto(
                title = "Arroz Grano de Oro Caisy 5 kg",
                merchantName = "Hipermaxi",
                normalizedUnitLabelEs = "Bs 9,90/kg vs Bs 11,50/kg (1 kg)",
                savingNoteEs = "Ahorras ~14% por kilo llevando bolsa de 5 kg.",
            ),
            StockUpOpportunityDto(
                title = "Coca-Cola Sabor Original 2 L Retornable",
                merchantName = "Hipermaxi",
                normalizedUnitLabelEs = "Bs 5,25/L vs Bs 6,75/L (descartable)",
                savingNoteEs = "Ahorras ~22% por litro con envase retornable.",
            ),
            StockUpOpportunityDto(
                title = "Aceite Vegetal Fino 2 L",
                merchantName = "Hipermaxi",
                normalizedUnitLabelEs = "Bs 14,90/L vs Bs 17,22/L (900 ml)",
                savingNoteEs = "Ahorras ~13% por litro frente a la botella de 900 ml.",
            ),
        )

    val pctSign = if (overallBps >= 0) "+" else "-"
    val absBps = kotlin.math.abs(overallBps)
    val pctStr = "$pctSign${absBps / 100},${"%01d".format((absBps % 100) / 10)}%"
    return HouseholdInflationReportDto(
        city = city,
        evaluatedListsCount = saved.size,
        baselineCombinedMinor = baselineTotal,
        currentCombinedMinor = currentTotal,
        monthlyDeltaMinor = deltaTotal,
        overallInflationBps = overallBps,
        headlineEs =
            "Tu canasta familiar varió $pctStr (${UnitPriceNormalizer.formatBsComma(deltaTotal)}) frente a tu línea base en ${saved.size} lista(s) guardada(s).",
        topRisingLines = lineComparisons.sortedByDescending { it.deltaBps }.take(4),
        stockUpOpportunities = stockUps,
    )
  }

  // ==========================================================================
  // F-09: Botiquín Crónico Familiar Auto-Cotizado (Día 25 → Carrito Listo)
  // ==========================================================================

  private fun ensureChronicItems(userId: UserId): CopyOnWriteArrayList<ChronicRefillItem> =
      chronicByUser.computeIfAbsent(userId.value) {
        CopyOnWriteArrayList(
            listOf(
                ChronicRefillItem("chr_sun_01", "Bloqueador solar", cadenceDays = 28, daysUntilDue = 3),
                ChronicRefillItem("chr_vit_02", "Vitamina C", cadenceDays = 30, daysUntilDue = 11),
            ))
      }

  fun enrollChronicRefillItem(
      userId: UserId,
      productQuery: String,
      cadenceDays: Int = 28,
      daysUntilDue: Int = 3,
  ): ChronicRefillRadarDto {
    val cleanQ = UntrustedTextSanitizer.sanitizeForDisplay(productQuery).trim().take(80)
    require(cleanQ.length >= 3) { "INVALID_REFILL_QUERY" }
    val low = UnitPriceNormalizer.foldAsciiLower(cleanQ)
    // Jarvis P1 #9: share full SB-16 Rx blocklist across basket + chronic refill radar and cap at 15 items
    require(OpenAiAndClaudeShoppingBrainAdapter.RX_RESTRICTED_KEYWORDS.none { low.contains(it) }) {
      "CLINICAL_RX_BLOCKED_SB16"
    }
    val list = ensureChronicItems(userId)
    list.add(
        0,
        ChronicRefillItem(
            refillId = "chr_" + UUID.randomUUID().toString().replace("-", "").take(6),
            productQuery = cleanQ,
            cadenceDays = cadenceDays.coerceIn(7, 90),
            daysUntilDue = daysUntilDue.coerceIn(0, 90),
        ))
    while (list.size > 15) list.removeAt(list.size - 1)
    return getChronicRefillRadar(userId, stateFor(userId).activeCity)
  }

  fun getChronicRefillRadar(userId: UserId, city: BoliviaCityCode): ChronicRefillRadarDto {
    val list = ensureChronicItems(userId).take(15)
    val quotes =
        list.mapNotNull { item ->
          val itemLow = UnitPriceNormalizer.foldAsciiLower(item.productQuery)
          if (OpenAiAndClaudeShoppingBrainAdapter.RX_RESTRICTED_KEYWORDS.any { itemLow.contains(it) }) {
            return@mapNotNull null
          }
          val comp = workspace.comparePersonalCareAcrossPharmacies(city, item.productQuery)
          val fc =
              comp.farmacorpOffers.firstOrNull { o ->
                o.unitPriceMinor > 0L &&
                    OpenAiAndClaudeShoppingBrainAdapter.RX_RESTRICTED_KEYWORDS.none { rx ->
                      UnitPriceNormalizer.foldAsciiLower(o.sanitizedTitle).contains(rx)
                    }
              }
          val ch =
              comp.chavezOffers.firstOrNull { o ->
                o.unitPriceMinor > 0L &&
                    OpenAiAndClaudeShoppingBrainAdapter.RX_RESTRICTED_KEYWORDS.none { rx ->
                      UnitPriceNormalizer.foldAsciiLower(o.sanitizedTitle).contains(rx)
                    }
              }
          val candidates = listOfNotNull(fc, ch).sortedBy { it.unitPriceMinor }
          val best = candidates.firstOrNull() ?: return@mapNotNull null
          val runner = candidates.getOrNull(1)
          val diffPerOrder = if (runner != null) (runner.unitPriceMinor - best.unitPriceMinor).coerceAtLeast(0L) else 0L
          val ordersPerYear = (365 / item.cadenceDays.coerceAtLeast(7)).coerceAtLeast(1)
          ChronicRefillQuoteDto(
              refillId = item.refillId,
              productQuery = item.productQuery,
              cadenceDays = item.cadenceDays,
              daysUntilDue = item.daysUntilDue,
              dueAlertActive = item.daysUntilDue <= 5,
              bestMerchantId = best.merchantId,
              bestMerchantName = best.merchantDisplayName,
              bestSku = best.sku,
              bestTitle = best.sanitizedTitle,
              bestUnitPriceMinor = best.unitPriceMinor,
              runnerUpMerchantName = runner?.merchantDisplayName ?: "Otra farmacia",
              runnerUpUnitPriceMinor = runner?.unitPriceMinor,
              annualizedSavingMinor = Math.multiplyExact(diffPerOrder, ordersPerYear.toLong()),
              actionHintEs =
                  if (item.daysUntilDue <= 5)
                      "Vence en ${item.daysUntilDue} día(s): hoy conviene ${best.merchantDisplayName} (${UnitPriceNormalizer.formatBsComma(best.unitPriceMinor)})"
                  else
                      "Próxima reposición en ${item.daysUntilDue} días · mejor hoy en ${best.merchantDisplayName}",
          )
        }
    val dueSoon = quotes.count { it.dueAlertActive }
    return ChronicRefillRadarDto(
        city = city,
        items = quotes,
        dueSoonCount = dueSoon,
        headlineEs =
            if (dueSoon > 0)
                "Tienes $dueSoon producto(s) de tu botiquín familiar próximos a agotarse (pre-cotizados en Farmacorp y Chávez)."
            else
                "Tu botiquín familiar está cubierto; Zensy volverá a cotizar 3 días antes de cada reposición.",
    )
  }

  // ==========================================================================
  // F-10: Flywheel Factura SIAT XML de Súper -> Precios Reales 0% PII & 0 Scraping
  // ==========================================================================

  fun contributeSiatXmlForBranchPrices(
      userId: UserId,
      city: BoliviaCityCode,
      rawXml: String,
      userOptInZeroPii: Boolean = true,
  ): SiatXmlFlywheelResultDto {
    require(userOptInZeroPii) { "OPT_IN_ZERO_PII_REQUIRED" }
    val trimmed = rawXml.trim()
    require(trimmed.length in 40..131_072) { "INVALID_SIAT_XML_SIZE" }
    // Strict XXE prevention (reject DOCTYPE / ENTITY)
    if (trimmed.contains("<!DOCTYPE", ignoreCase = true) || trimmed.contains("<!ENTITY", ignoreCase = true)) {
      throw SecurityException("XXE_ENTITY_DECLARATION_BLOCKED")
    }

    fun extractTag(xml: String, tag: String): String =
        Regex("<$tag\\b[^>]*>([^<]{1,200})</$tag>", RegexOption.IGNORE_CASE)
            .find(xml)
            ?.groupValues
            ?.get(1)
            ?.trim()
            .orEmpty()

    val nitEmisor = extractTag(trimmed, "nitEmisor").filter { it.isDigit() }
    val (merchantId, merchantName) =
        SIAT_NIT_TO_MERCHANT[nitEmisor]
            ?: throw IllegalArgumentException("UNRECOGNIZED_SIAT_MERCHANT_NIT")

    // Jarvis P1 #5 & P2 #14: require a real 16-64 char alphanumeric CUF (prevents replay/URL injection)
    val cuf = extractTag(trimmed, "cuf").trim()
    require(STRICT_CUF_RE.matches(cuf)) { "INVALID_SIAT_CUF" }
    val numFactura = extractTag(trimmed, "numeroFactura").filter { it.isDigit() }.take(16).ifEmpty { "9012" }

    // Jarvis P0 #3: strict non-scientific decimal validation before BigDecimal (prevents 1E+999999999 DoS)
    val totalRaw = extractTag(trimmed, "montoTotal")
    val totalBd = if (totalRaw.isNotEmpty()) parseSafeDecimal(totalRaw) ?: throw IllegalArgumentException("INVALID_SIAT_AMOUNT") else null
    val totalMinor =
        totalBd?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_EVEN)?.longValueExact() ?: 0L
    require(totalMinor in 0L..25_000_000L) { "SIAT_TOTAL_OUT_OF_RANGE" }

    // Jarvis P1 #4: linear O(N) forward scanner for <detalle>...</detalle> (0 regex backtracking DoS!)
    val detailBlocks = mutableListOf<String>()
    var scanIdx = 0
    while (detailBlocks.size < 25 && scanIdx < trimmed.length) {
      val openStart = trimmed.indexOf("<detalle", scanIdx, ignoreCase = true)
      if (openStart < 0) break
      val openEnd = trimmed.indexOf('>', openStart)
      if (openEnd < 0) break
      val closeStart = trimmed.indexOf("</detalle>", openEnd + 1, ignoreCase = true)
      if (closeStart < 0) break
      detailBlocks.add(trimmed.substring(openEnd + 1, closeStart))
      scanIdx = closeStart + "</detalle>".length
    }

    val contributedTitles = mutableListOf<String>()
    var sumLinesMinor = 0L

    for (block in detailBlocks) {
      val desc = UntrustedTextSanitizer.sanitizeForDisplay(extractTag(block, "descripcion")).trim()
      val unitRaw = extractTag(block, "precioUnitario")
      val qtyRaw = extractTag(block, "cantidad")
      val unitBd = parseSafeDecimal(unitRaw) ?: continue
      val qtyBd = if (qtyRaw.isEmpty()) BigDecimal.ONE else (parseSafeDecimal(qtyRaw) ?: continue)
      if (desc.length >= 3 &&
          unitBd > BigDecimal.ZERO &&
          unitBd <= BigDecimal("5000") &&
          qtyBd > BigDecimal.ZERO &&
          qtyBd <= BigDecimal("100")) {
        val unitMinor = unitBd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        val lineMinor = unitBd.multiply(qtyBd).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        sumLinesMinor = Math.addExact(sumLinesMinor, lineMinor)
        if (merchantId in setOf("hipermaxi", "fidalga", "icnorte", "amarket")) {
          // Jarvis P0 #2: ONLY index lines matching canonical catalog SKUs within sanity band (0% free-text/PII!)
          val matched = shopping.fourSupermarkets.registerCrowdVerifiedSiatOffer(merchantId, city, desc, unitMinor)
          if (matched != null) {
            contributedTitles.add("${matched.sanitizedTitle} (${UnitPriceNormalizer.formatBsComma(unitMinor)})")
          }
        }
      }
    }
    require(contributedTitles.isNotEmpty()) { "NO_CATALOG_MATCHED_SIAT_LINES" }

    val effectiveTotal = (if (totalMinor > 0L) totalMinor else sumLinesMinor).coerceIn(100L, 25_000_000L)
    val safeCuf = cuf.filter { it.isLetterOrDigit() }.take(64)
    val siatUrl = "https://siat.impuestos.gob.bo/consulta/QR?nit=$nitEmisor&cuf=$safeCuf&numero=$numFactura&t=2"
    runCatching {
      workspace.importSiatDocument(userId, siatUrl, effectiveTotal, BoliviaAiWorkspaceService.REFERENCE_DATE_ISO, null)
    }
    val siat13 = shopping.computeSiat13Minor(effectiveTotal)
    val bonusTurns = 10

    return SiatXmlFlywheelResultDto(
        accepted = true,
        merchantId = merchantId,
        merchantDisplayName = merchantName,
        city = city,
        contributedItemsCount = contributedTitles.size,
        contributedTitles = contributedTitles,
        siatCredit13Minor = siat13,
        bonusAiTurnsAwarded = bonusTurns,
        headlineEs =
            "Factura SIAT reconciliada (+${UnitPriceNormalizer.formatBsComma(siat13)} Form. 110) y ${contributedTitles.size} precio(s) real(es) de $merchantName (${city.name}) actualizados sin scraping (+$bonusTurns turnos IA gratis).",
    )
  }

  // ==========================================================================
  // Unified Multi-Turn Clean Conversational Agent Orchestrator (/agent/turn)
  // ==========================================================================

  fun handleCleanAgentConversationTurn(
      userId: UserId,
      city: BoliviaCityCode,
      messageText: String = "",
      audioBase64: String = "",
      mimeType: String = "audio/webm",
      imageDataUrl: String = "",
      attachmentKind: String = "", // "" | PHOTO_LIST | WHATSAPP_QR | SIAT_XML
      attachmentPayload: String = "",
      activePerks: List<String> = emptyList(),
      publicBaseUrl: String = "",
  ): CleanAgentTurnResponseDto {
    val st = stateFor(userId)
    val turnId = "trn_" + UUID.randomUUID().toString().replace("-", "").take(8)
    var effectiveText = UntrustedTextSanitizer.sanitizeForDisplay(messageText).trim().take(600)
    val fromVoiceAudio = audioBase64.isNotBlank()

    // Handle audio transcription transparently inside the unified agent (Jarvis P2 #16: sanitize transcript!)
    if (fromVoiceAudio) {
      val (transcript, _) = shopping.aiBrain.transcribeShoppingAudio(audioBase64, mimeType)
      val cleanTranscript = UntrustedTextSanitizer.sanitizeForDisplay(transcript).trim().take(600)
      if (cleanTranscript.isNotBlank()) {
        effectiveText = cleanTranscript
      }
    }

    val currentPerks: List<String> =
        synchronized(st) {
          st.activeCity = city
          if (activePerks.isNotEmpty()) {
            st.activePerks.clear()
            st.activePerks.addAll(activePerks.take(10).map { it.trim().uppercase() })
          }
          st.activePerks.addAll(detectPerksMentioned(effectiveText))
          st.activePerks.toList()
        }

    // 1) Explicit attachments: SIAT XML Flywheel (F-10) — never triggered from voice transcripts
    if (!fromVoiceAudio &&
        (attachmentKind.equals("SIAT_XML", ignoreCase = true) ||
            effectiveText.startsWith("<factura", ignoreCase = true) ||
            attachmentPayload.trim().startsWith("<"))) {
      val xml = attachmentPayload.ifBlank { effectiveText }
      val fw = contributeSiatXmlForBranchPrices(userId, city, xml, userOptInZeroPii = true)
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "SIAT_XML_FLYWHEEL",
          replyTextEs = fw.headlineEs,
          cardKind = "SIAT_FLYWHEEL_REWARD",
          siatFlywheel = fw,
          activePerks = currentPerks,
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("🔄 Comparar mi lista con estos precios reales", "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar"),
                  AgentQuickFollowUpDto("📈 Ver termómetro de inflación", "Cómo está la inflación de mi canasta"),
              ),
      )
    }

    // 2) Explicit WhatsApp QR Anti-Quishing Bridge (F-03) — never triggered from voice transcripts
    if (!fromVoiceAudio &&
        (attachmentKind.equals("WHATSAPP_QR", ignoreCase = true) ||
            effectiveText.startsWith("SIMPLEQR|", ignoreCase = true) ||
            effectiveText.startsWith("BCB1:", ignoreCase = true))) {
      val qr = attachmentPayload.ifBlank { effectiveText }
      val expectedMerchant =
          when {
            effectiveText.contains("hipermaxi", true) -> "hipermaxi"
            effectiveText.contains("farmacorp", true) -> "farmacorp"
            effectiveText.contains("chavez", true) -> "chavez"
            else -> "icnorte"
          }
      val res = verifyWhatsAppMerchantQrBridge(userId, expectedMerchant, qr)
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "WHATSAPP_QR_BRIDGE",
          replyTextEs = res.reasonEs,
          cardKind = "WHATSAPP_QR_VERIFIED",
          whatsappQrBridge = res,
          activePerks = currentPerks,
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("🛡️ Probar alerta con QR impostor", "SIMPLEQR|WA-FAKE-99|8500|JUAN_PEREZ_PERSONAL"),
                  AgentQuickFollowUpDto("🥤 Armar nueva lista comparativa", "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar"),
              ),
      )
    }

    // 3) Photo-to-Basket (P1)
    if (attachmentKind.equals("PHOTO_LIST", ignoreCase = true) || imageDataUrl.startsWith("data:image/", true)) {
      val planned = workspace.photoToShoppingBasket(userId, city, imageDataUrl, effectiveText)
      synchronized(st) {
        st.activeItems = planned.parsedIntent.items.take(15).toMutableList()
        st.lastPlan = planned
      }
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "PHOTO_BASKET",
          replyTextEs =
              (planned.parsedIntent.confirmationNoticeEs.ifBlank { planned.headlineSummaryEs }),
          cardKind = "BASKET_PLAN",
          basketPlan = planned,
          activePerks = currentPerks,
          suggestedFollowUps = basketFollowUps(planned),
      )
    }

    val low = UnitPriceNormalizer.foldAsciiLower(effectiveText)

    // 4) Household Inflation Thermometer (F-08)
    if (low.contains("inflacion") || low.contains("termometro") || low.contains("subio mi canasta")) {
      val rep = computeHouseholdInflationThermometer(userId, city)
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "INFLATION_THERMOMETER",
          replyTextEs = rep.headlineEs,
          cardKind = "INFLATION_REPORT",
          inflationReport = rep,
          activePerks = st.activePerks.toList(),
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("🥤 Comprar Coca-Cola Retornable + Arroz 5 kg", "Quiero comprar 4 Coca-Cola 2 L Retornable y 1 Arroz Caisy 5 kg"),
                  AgentQuickFollowUpDto("💊 Revisar botiquín familiar 28 días", "Revisar mi botiquín crónico familiar"),
              ),
      )
    }

    // 5) Chronic 28-Day Pharmacy Refill Radar (F-09)
    if (low.contains("botiquin") || low.contains("reposicion") || low.contains("28 dias") || low.contains("cronico")) {
      val rad = getChronicRefillRadar(userId, city)
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "CHRONIC_REFILL",
          replyTextEs = rad.headlineEs,
          cardKind = "REFILL_RADAR",
          refillRadar = rad,
          activePerks = st.activePerks.toList(),
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("☀️ Cotizar Bloqueador + Vitamina C ahora", "Quiero comprar 1 bloqueador solar y 1 vitamina C"),
                  AgentQuickFollowUpDto("🏦 Activar descuento Farmaclub (-10%)", "Activa Farmaclub en mi cotización"),
              ),
      )
    }

    // 6) Vaquita Split from Active Basket or Prompt (F-05)
    if (low.contains("vaquita") || low.contains("divid") && (low.contains("amigo") || low.contains("persona") || low.contains("entre"))) {
      val ppl = Regex("\\b(\\d{1,2})\\b").find(low)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(2, 30) ?: 10
      val refTotal =
          st.lastPlan?.let { p ->
            if (p.recommendedStrategy == "SMART_SPLIT_TWO_STORES") p.smartSplit.combinedEffectiveTotalMinor
            else p.bestSingleStore?.effectiveTotalAfterPerksMinor ?: p.smartSplit.combinedEffectiveTotalMinor
          }?.takeIf { it >= 100L } ?: 43_100L
      val vaq =
          createBasketVaquitaSplit(
              userId = userId,
              titleEs = st.lastPlan?.parsedIntent?.occasionTag?.let { "Vaquita $it ($ppl personas)" } ?: "Vaquita Canasta ($ppl amigos)",
              totalAmountMinor = refTotal,
              participantCount = ppl,
          )
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "VAQUITA_SPLIT",
          replyTextEs =
              "Vaquita lista: ${UnitPriceNormalizer.formatBsComma(vaq.totalAmountMinor)} dividido entre ${vaq.participantCount} personas = ${UnitPriceNormalizer.formatBsComma(vaq.baseShareMinor)} c/u directo a tu cuenta (Bs 0,00 en custodia).",
          cardKind = "VAQUITA_SPLIT",
          vaquitaSplit = vaq,
          activePerks = st.activePerks.toList(),
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("🎟️ Exprimir Hipervale Bs 350 para esta compra", "Exprimir mi Hipervale de Bs 350"),
                  AgentQuickFollowUpDto("📅 Programar serie semanal familiar", "Programa 4 Hipervales semanales por Bs 1400 para Mamá"),
              ),
      )
    }

    // 7) Weekly Scheduled Hipervale Series (F-07) — Jarvis P1 #8: require explicit Hipervale mention!
    if ((low.contains("hipervale") || low.contains("vale hipermaxi")) &&
        (low.contains("semanal") || low.contains("serie") || low.contains("lunes") || low.contains("4 vales") || low.contains("remesa"))) {
      val weeks = Regex("\\b([2-4])\\s*(?:seman|vales|lunes)").find(low)?.groupValues?.get(1)?.toIntOrNull() ?: 4
      val parsedBob = Regex("\\b(\\d{3,5})\\b").find(low)?.groupValues?.get(1)?.toIntOrNull()
      val totalBob = parsedBob ?: 1_400
      require(totalBob in (weeks * 300)..20_000) { "WEEKLY_SERIES_MIN_TOTAL_${weeks * 300}_BOB" }
      val series =
          scheduleWeeklyHipervaleSeries(
              userId = userId,
              city = city,
              totalRemittanceBob = totalBob,
              weeksCount = weeks,
              beneficiaryName = "Mamá en ${city.name}",
              senderName = "Titular Zensy",
              publicBaseUrl = publicBaseUrl,
          )
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "HIPERVALE_WEEKLY",
          replyTextEs = series.headlineEs,
          cardKind = "HIPERVALE_SERIES",
          hipervaleSeries = series,
          activePerks = currentPerks,
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("📈 Ver termómetro de inflación", "Ver termómetro de inflación de mi hogar"),
                  AgentQuickFollowUpDto("🔥 Planificar churrasco 10 personas", "Churrasco para 10 personas máximo 650 Bs"),
              ),
      )
    }

    // 8) Hipervale Optimize (Flow A + F-06)
    if (low.contains("hipervale") || low.contains("exprimir") || low.contains("vale hipermaxi")) {
      val faceBob = Regex("\\b(\\d{2,5})\\b").find(low)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(50, 10_000) ?: 350
      val hmxLines =
          st.lastPlan
              ?.storeSummaries
              ?.firstOrNull { it.merchantId == "hipermaxi" }
              ?.assignedLines
              ?.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L }
              ?.map { c ->
                val q = st.lastPlan?.lines?.firstOrNull { l -> l.offersByMerchant.any { it.sku == c.sku } }?.quantity ?: 1
                HipervaleBasketLineDto(c.sku, c.matchedTitle, q, c.unitPriceMinor, c.lineSubtotalMinor, c.aisleLabelEs)
              }
              .orEmpty()
              .ifEmpty {
                listOf(
                    HipervaleBasketLineDto("HMX-CC-2L", "Coca-Cola Sabor Original 2 L", 4, 1_350L, 5_400L, "Pasillo 2 · Bebidas"),
                    HipervaleBasketLineDto("HMX-PEP-BLK-2L", "Pepsi Black Sin Azúcar 2 L", 3, 1_100L, 3_300L, "Pasillo 2 · Bebidas"),
                )
              }
      val opt = shopping.optimizeBasketForHipervale(city, faceBob, hmxLines)
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "HIPERVALE_OPTIMIZE",
          replyTextEs = opt.strategyHeadlineEs,
          cardKind = "HIPERVALE_OPT",
          hipervaleOpt = opt,
          activePerks = st.activePerks.toList(),
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("📅 Enviar serie semanal (4 × Bs 350)", "Programa 4 Hipervales semanales por Bs 1400 para Mamá"),
                  AgentQuickFollowUpDto("🥤 Volver a mi lista comparativa", "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar"),
              ),
      )
    }

    // 9) Incremental Patch on Active Basket (F-04) — when user has an active basket and issues a mutation/perk command!
    val hasActiveItems = synchronized(st) { st.activeItems.isNotEmpty() }
    val looksLikePatch =
        hasActiveItems &&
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
      val patched = patchShoppingBasket(userId, city, effectiveText)
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "PATCH_BASKET",
          replyTextEs = "Listo, actualicé tu canasta: ${patched.updatedPlan.headlineSummaryEs}",
          cardKind = "BASKET_PLAN",
          appliedPatchesEs = patched.appliedChangesEs,
          basketPlan = patched.updatedPlan,
          activePerks = synchronized(st) { st.activePerks.toList() },
          suggestedFollowUps = basketFollowUps(patched.updatedPlan),
      )
    }

    // 10) New Shopping List / Occasion / Supermarket / Pharmacy Query
    val looksLikeShopping =
        listOf(
                "comprar", "coca", "pepsi", "leche", "arroz", "aceite", "azucar", "carne", "chorizo",
                "churrasco", "merienda", "despensa", "bloqueador", "ibuprofeno", "aspirina", "vitamina",
                "hipermaxi", "fidalga", "ic norte", "icnorte", "amarket", "farmacorp", "chavez", "lista", "carrito",
            )
            .any { low.contains(it) }
    if (looksLikeShopping) {
      val planned =
          shopping.planShoppingBasket(
              userId = userId,
              city = city,
              rawPrompt = effectiveText,
              allowLlm = true,
              activePerks = currentPerks,
          )
      synchronized(st) {
        st.activeItems = planned.parsedIntent.items.take(15).toMutableList()
        st.activeMaxBudgetMinor = planned.budgetTargetMinor
        st.lastPlan = planned
      }
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = if (planned.parsedIntent.occasionTag != null) "OCCASION_BUDGET" else "NEW_BASKET",
          replyTextEs = planned.headlineSummaryEs,
          cardKind = "BASKET_PLAN",
          basketPlan = planned,
          activePerks = currentPerks,
          suggestedFollowUps = basketFollowUps(planned),
      )
    }

    // 11) General Bolivia Finance / Vault / SIAT F-110 Turn
    val scoped = workspace.handleScopedAssistantTurn(userId, effectiveText.ifEmpty { "Resumen de mi dinero" }, aiEnabled = true)
    return CleanAgentTurnResponseDto(
        turnId = turnId,
        intentKind = "FINANCE_VAULT_SUMMARY",
        replyTextEs = scoped.replyMarkdown,
        cardKind = "FINANCE_SUMMARY",
        activePerks = st.activePerks.toList(),
        suggestedFollowUps =
            listOf(
                AgentQuickFollowUpDto("🥤 Armar lista súper + farmacia", "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar"),
                AgentQuickFollowUpDto("🔥 Churrasco 10 personas máx. Bs 650", "Churrasco para 10 personas máximo 650 Bs"),
                AgentQuickFollowUpDto("📈 Termómetro de inflación del hogar", "Cómo está la inflación de mi canasta"),
            ),
    )
  }

  private fun basketFollowUps(plan: AgenticBasketPlanResponseDto): List<AgentQuickFollowUpDto> {
    val list = mutableListOf<AgentQuickFollowUpDto>()
    if (plan.lines.any { UnitPriceNormalizer.foldAsciiLower(it.requestedQuery).contains("coca") }) {
      list.add(AgentQuickFollowUpDto("✏️ Cambiar Coca-Cola a retornable y quitar 1 Pepsi", "Cambia Coca-Cola a retornable, quita 1 Pepsi Black y agrega 2 arroz 1kg"))
    }
    if ("BMSC_SUPER_10" !in plan.activePerks) {
      list.add(AgentQuickFollowUpDto("🏦 Aplicar BMSC (-10%) + Farmaclub", "Tengo tarjeta BMSC y Farmaclub"))
    }
    if (plan.parsedIntent.occasionTag == "churrasco" || plan.lines.size >= 3) {
      list.add(AgentQuickFollowUpDto("🤝 Hacer Vaquita entre 10 amigos", "Divídelo en vaquita entre 10 amigos"))
    }
    list.add(AgentQuickFollowUpDto("🎟️ Exprimir Hipervale Bs 350", "Exprimir mi Hipervale de Bs 350"))
    return list.take(4)
  }
}
