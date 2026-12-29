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
data class MealDayPlanDto(
    val dayIndex: Int,
    val dayLabelEs: String,
    val breakfastEs: String,
    val lunchEs: String,
    val dinnerEs: String,
)

@Serializable
data class FreshMarketProduceLineDto(
    val nameEs: String,
    val quantityLabelEs: String,
    val estimatedMinor: Long,
)

@Serializable
data class FreshMarketEnvelopeDto(
    val enabled: Boolean,
    val envelopeTitleEs: String,
    val suggestedPaymentModeEs: String,
    val reservedMinor: Long,
    val items: List<FreshMarketProduceLineDto> = emptyList(),
    val guidanceEs: String,
    val marketNameEs: String = "",
    val priceSourceBadgeEs: String = "",
    val supermarketEquivalentMinor: Long = 0L,
    val estimatedFeriaSavingMinor: Long = 0L,
)

@Serializable
data class DeliveryDinnerPlatformQuoteDto(
    val platformName: String,
    val foodSubtotalMinor: Long,
    val deliveryFeeMinor: Long,
    val serviceFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val winner: Boolean = false,
    val noteEs: String = "",
)

@Serializable
data class DeliveryDinnersEnvelopeDto(
    val enabled: Boolean = false,
    val nightsCount: Int = 0,
    val winningPlatformEs: String = "",
    val perNightFoodMinor: Long = 0L,
    val perNightDeliveredMinor: Long = 0L,
    val reservedTotalMinor: Long = 0L,
    val plannedNightsEs: List<String> = emptyList(),
    val platformQuotes: List<DeliveryDinnerPlatformQuoteDto> = emptyList(),
    val pickupVsAppSavingTipEs: String = "",
)

@Serializable
data class HouseholdMealBudgetPlanDto(
    val planTitleEs: String,
    val daysCount: Int,
    val peopleCount: Int,
    val budgetTargetMinor: Long? = null,
    val supermarketEffectiveMinor: Long,
    val supermarketSiat13CreditMinor: Long,
    val freshMarketEnvelope: FreshMarketEnvelopeDto,
    val deliveryDinnersEnvelope: DeliveryDinnersEnvelopeDto = DeliveryDinnersEnvelopeDto(),
    val combinedHouseholdTotalMinor: Long,
    val remainingBudgetMarginMinor: Long? = null,
    val budgetSatisfied: Boolean = true,
    val perPersonPerDayMinor: Long,
    val recommendedHipervaleFaceBob: Int,
    val days: List<MealDayPlanDto>,
    val plannerEngineUsed: String,
)

@Serializable
data class CleanAgentTurnResponseDto(
    val turnId: String,
    val intentKind: String,
    val replyTextEs: String,
    val cardKind: String, // BASKET_PLAN | MEAL_BUDGET_PLAN | LIFESTYLE_CONCIERGE | SCOPE_GUIDANCE | VAQUITA_SPLIT | WHATSAPP_QR_VERIFIED | HIPERVALE_OPT | HIPERVALE_SERIES | INFLATION_REPORT | REFILL_RADAR | SIAT_FLYWHEEL_REWARD | FINANCE_SUMMARY
    val appliedPatchesEs: List<String> = emptyList(),
    val basketPlan: AgenticBasketPlanResponseDto? = null,
    val mealPlan: HouseholdMealBudgetPlanDto? = null,
    val lifestylePlan: LifestyleConciergePlanDto? = null,
    val homeRepairPlan: HomeRepairDiagnosisPlanDto? = null,
    val directMerchantOrder: DirectMerchantOrderPlanDto? = null,
    val officePensionOrder: OfficePensionGroupOrderDto? = null,
    val beverageDeliveryPlan: BeverageDeliveryPlanDto? = null,
    val scopeGuidanceCapabilitiesEs: List<String> = emptyList(),
    val vaquitaSplit: BasketVaquitaSplitDto? = null,
    val whatsappQrBridge: WhatsAppQrBridgeResultDto? = null,
    val hipervaleOpt: HipervaleOptimizationResultDto? = null,
    val hipervaleSeries: WeeklyHipervaleSeriesDto? = null,
    val inflationReport: HouseholdInflationReportDto? = null,
    val refillRadar: ChronicRefillRadarDto? = null,
    val siatFlywheel: SiatXmlFlywheelResultDto? = null,
    val activePerks: List<String> = emptyList(),
    val suggestedFollowUps: List<AgentQuickFollowUpDto> = emptyList(),
    val modelEngineUsed: String = "",
    val spokenBriefEs: String = "",
)

class BoliviaAgenticConversationAndBlocksEngine(
    private val workspace: BoliviaAiWorkspaceService,
    private val shopping: BoliviaAgenticShoppingAndHipervaleEngine,
    private val clock: Clock = Clock.systemUTC(),
) {
  private val lifestyleEngine =
      BoliviaLifestyleVisualAndGiftConciergeEngine(
          multiMarketComparator = workspace.multiMarketComparator,
          aiBrain = shopping.aiBrain,
          b2bCatalogProvider = { city, vertical, partners ->
            workspace.phase1And2Engine.queryB2bPartnerCatalog(city, vertical, partners)
          },
      )
  private val localMarketEngine =
      BoliviaLocalMarketVerticalsEngine(
          aiBrain = shopping.aiBrain,
      )
  companion object {
    private val BOLIVIA_ZONE = ZoneId.of("America/La_Paz")
    private const val MAX_SESSIONS = 1_500
    private val MERCHANT_CANONICAL_NAMES =
        mapOf(
            "icnorte" to Pair("IC NORTE S.A.", setOf("IC NORTE S A", "IC NORTE SA", "IC NORTE")),
            "hipermaxi" to Pair("HIPERMAXI S.A.", setOf("HIPERMAXI S A", "HIPERMAXI SA", "HIPERMAXI")),
            "fidalga" to Pair("SUPERMERCADOS FIDALGA", setOf("SUPERMERCADOS FIDALGA S A", "SUPERMERCADOS FIDALGA SA", "SUPERMERCADOS FIDALGA", "FIDALGA S A", "FIDALGA SA")),
            "amarket" to Pair("AMARKET BOLIVIA", setOf("AMARKET BOLIVIA S A", "AMARKET BOLIVIA SA", "AMARKET BOLIVIA", "AMARKET S A", "AMARKET SA")),
            "pedidosya_market" to Pair("PEDIDOSYA BOLIVIA S.R.L.", setOf("PEDIDOSYA BOLIVIA S R L", "PEDIDOSYA BOLIVIA SRL", "PEDIDOSYA BOLIVIA", "PEDIDOSYA MARKET", "PEDIDOS YA MARKET")),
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
            "1029114025" to Pair("pedidosya_market", "PedidosYa Market"),
            "1028395027" to Pair("farmacorp", "Farmacorp S.A."),
            "1025678029" to Pair("chavez", "Farmacias Chávez S.A."),
        )
    private val SAMPLE_SIMPLE_QR_RE =
        Regex("^SIMPLEQR\\|([^|]+)\\|(\\d{2,9})\\|([^|]+)$", RegexOption.IGNORE_CASE)

    private data class CityZonalMarketProfile(
        val marketNameEs: String,
        val shortMarketEs: String,
        val feriaDiscountVsSuperBps: Int, // e.g. 2500 = 25% cheaper than supermarket produce
        val regionalIndexBps: Int, // 10_000 = national baseline
        val specialtyNoteEs: String,
    )

    private val CITY_ZONAL_MARKETS: Map<BoliviaCityCode, CityZonalMarketProfile> =
        mapOf(
            BoliviaCityCode.SCZ to CityZonalMarketProfile(
                marketNameEs = "Mercado Abasto / Feria Barrio Lindo y Mutualista (Santa Cruz)",
                shortMarketEs = "Mercado Abasto / Mutualista",
                feriaDiscountVsSuperBps = 2_500,
                regionalIndexBps = 9_600,
                specialtyNoteEs = "Ventaja regional en yuca, plátano, tomate valluno y frutas tropicales.",
            ),
            BoliviaCityCode.LPZ to CityZonalMarketProfile(
                marketNameEs = "Mercado Rodríguez / Feria El Tejar y Villa Fátima (La Paz)",
                shortMarketEs = "Mercado Rodríguez",
                feriaDiscountVsSuperBps = 2_400,
                regionalIndexBps = 10_000,
                specialtyNoteEs = "Mejor precio en papa imilla, tunta, habas, verduras de valle y marraqueta.",
            ),
            BoliviaCityCode.CBBA to CityZonalMarketProfile(
                marketNameEs = "La Cancha — Mercado Calatayud y Fidel Araníbar (Cochabamba)",
                shortMarketEs = "La Cancha · Calatayud",
                feriaDiscountVsSuperBps = 2_800,
                regionalIndexBps = 9_300,
                specialtyNoteEs = "Despensa de los valles: menor costo en verduras, quesillo, choclo y frutas.",
            ),
            BoliviaCityCode.TJA to CityZonalMarketProfile(
                marketNameEs = "Mercado Campesino y Mercado Central (Tarija)",
                shortMarketEs = "Mercado Campesino TJA",
                feriaDiscountVsSuperBps = 2_600,
                regionalIndexBps = 9_700,
                specialtyNoteEs = "Fuerte oferta de verduras de valle, papa y frutas locales de temporada.",
            ),
            BoliviaCityCode.CHQ to CityZonalMarketProfile(
                marketNameEs = "Mercado Campesino y Mercado Central (Sucre)",
                shortMarketEs = "Mercado Campesino Sucre",
                feriaDiscountVsSuperBps = 2_500,
                regionalIndexBps = 9_800,
                specialtyNoteEs = "Producción directa de Yamparáez y valles chuquisaqueños.",
            ),
            BoliviaCityCode.ORU to CityZonalMarketProfile(
                marketNameEs = "Mercado Campero y Feria Kantuta (Oruro)",
                shortMarketEs = "Mercado Campero / Kantuta",
                feriaDiscountVsSuperBps = 2_400,
                regionalIndexBps = 10_100,
                specialtyNoteEs = "Excelente precio en tubérculos, quinua y abarrotes en feria Kantuta.",
            ),
            BoliviaCityCode.PTS to CityZonalMarketProfile(
                marketNameEs = "Mercado Uyuni y Mercado Chuquimia (Potosí)",
                shortMarketEs = "Mercado Uyuni · Potosí",
                feriaDiscountVsSuperBps = 2_300,
                regionalIndexBps = 10_200,
                specialtyNoteEs = "Tubérculos andinos y pan fresco de horno tradicional.",
            ),
            BoliviaCityCode.BEN to CityZonalMarketProfile(
                marketNameEs = "Mercado Campesino y Mercado Pompeya (Trinidad)",
                shortMarketEs = "Mercado Pompeya · Beni",
                feriaDiscountVsSuperBps = 2_200,
                regionalIndexBps = 10_400,
                specialtyNoteEs = "Plátano, yuca y carnes locales con ajuste por flete de verduras de valle.",
            ),
            BoliviaCityCode.PND to CityZonalMarketProfile(
                marketNameEs = "Mercado Central Abasto (Cobija)",
                shortMarketEs = "Mercado Central Cobija",
                feriaDiscountVsSuperBps = 1_800,
                regionalIndexBps = 11_000,
                specialtyNoteEs = "Canasta amazónica local + flete interdepartamental en hortalizas.",
            ),
        )
  }

  private data class UserConversationState(
      val ownerUserId: UserId,
      var activeCity: BoliviaCityCode = BoliviaCityCode.SCZ,
      var lastCardKind: String = "",
      var activeItems: MutableList<ShoppingBasketItemReq> = mutableListOf(),
      var activePerks: MutableSet<String> = linkedSetOf(),
      var activeMaxBudgetMinor: Long? = null,
      var activeChannelConstraint: String = "AUTO", // AUTO | SUPERMARKET_ONLY | HYBRID_WITH_FERIA | PHARMACY_ONLY
      var activeMaximizeFullBudget: Boolean = false,
      var activeLockedMerchants: MutableSet<String> = linkedSetOf(),
      var activeDietaryExclusions: MutableSet<String> = linkedSetOf(),
      var lastPlan: AgenticBasketPlanResponseDto? = null,
      var lastBasketPrompt: String = "",
      var lastBasketOccasion: String? = null,
      var lastBasketPeople: Int? = null,
      var hasActiveMealPlan: Boolean = false,
      var lastMealPrompt: String = "",
      var lastMealDays: Int = 7,
      var lastMealPeople: Int = 4,
      var lastMealBudgetMinor: Long? = null,
      var lastIncludeFeria: Boolean = true,
      var lastDeliveryDinnerNights: Int = 0,
      var lastPreferredDeliveryApp: String = "",
      var lastCustomFeriaCapMinor: Long? = null,
      var hasActiveLifestylePlan: Boolean = false,
      var lastLifestylePrompt: String = "",
      var lastLifestyleBudgetMinor: Long? = null,
      var lastLifestyleImageDataUrl: String = "",
      var lastLifestyleAnalysis: LifestyleVisionAnalysis? = null,
      var lastOfficePensionOrder: OfficePensionGroupOrderDto? = null,
      var lastBeverageDeliveryPlan: BeverageDeliveryPlanDto? = null,
      val recentTurns: ArrayDeque<Pair<String, String>> = ArrayDeque(),
      var lastTouchedMs: Long = 0L,
  )

  private fun summarizeActiveState(st: UserConversationState): String =
      synchronized(st) {
        buildString {
          if (st.lastCardKind.isNotBlank()) append("Tarjeta activa=${st.lastCardKind}. ")
          if (st.hasActiveMealPlan) {
            append("Menú activo: ${st.lastMealDays} días, ${st.lastMealPeople} personas")
            st.lastMealBudgetMinor?.let { append(", presupuesto Bs ${it / 100}") }
            append(", feria=${st.lastIncludeFeria}, deliveryNights=${st.lastDeliveryDinnerNights}. ")
          } else if (st.activeItems.isNotEmpty()) {
            append("Carrito activo: ${st.activeItems.size} ítems")
            st.activeMaxBudgetMinor?.let { append(", presupuesto Bs ${it / 100}") }
            st.lastBasketOccasion?.let { append(", ocasión=$it") }
            append(". ")
          }
          if (st.activeChannelConstraint != "AUTO") append("Canal=${st.activeChannelConstraint}. ")
          if (st.activeMaximizeFullBudget) append("UsarTodoPresupuesto=true. ")
          if (st.activeLockedMerchants.isNotEmpty()) append("TiendasFijas=${st.activeLockedMerchants.joinToString(",")}. ")
          if (st.activeDietaryExclusions.isNotEmpty()) append("Exclusiones=${st.activeDietaryExclusions.joinToString(",")}. ")
        }
      }

  private fun recordRecentTurn(st: UserConversationState, userMsg: String, agentReply: String) {
    val checkpoint =
        synchronized(st) {
          if (userMsg.isNotBlank() && agentReply.isNotBlank()) {
            st.recentTurns.addLast(userMsg.take(220) to agentReply.take(280))
            while (st.recentTurns.size > 6) {
              st.recentTurns.removeFirst()
            }
          }
          ConversationCheckpointDto(
              city = st.activeCity,
              activePerks = st.activePerks.toList(),
              activeItems = st.activeItems.take(15).toList(),
              lastCardKind = st.lastCardKind,
              activeChannelConstraint = st.activeChannelConstraint,
              recentTurns = st.recentTurns.toList(),
          )
        }
    workspace.phase1And2Engine.saveConversationCheckpoint(st.ownerUserId, checkpoint)
  }

  private fun formatRecentTurns(st: UserConversationState): String =
      synchronized(st) {
        st.recentTurns.joinToString("\n") { (u, a) -> "Usuario: $u\nCopiloto: $a" }
      }

  private fun extractBsAmounts(text: String): Set<String> =
      Regex("Bs\\.?\\s*\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{2})?", RegexOption.IGNORE_CASE)
          .findAll(text)
          .map { it.value.replace(Regex("\\s+"), " ").trim() }
          .toSet()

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
        .computeIfAbsent(userId.value) {
          val fresh = UserConversationState(ownerUserId = userId, lastTouchedMs = clock.millis())
          workspace.phase1And2Engine.loadConversationCheckpoint(userId)?.let { cp ->
            fresh.activeCity = cp.city
            fresh.activePerks.addAll(cp.activePerks)
            fresh.activeItems.addAll(cp.activeItems)
            fresh.lastCardKind = cp.lastCardKind
            fresh.activeChannelConstraint = cp.activeChannelConstraint
            cp.recentTurns.takeLast(6).forEach { fresh.recentTurns.addLast(it) }
          }
          fresh
        }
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
          // Swap to retornable / zero / deslactosada / formato familiar (v31)
          low.contains("cambia") ||
              low.contains("retornable") ||
              low.contains("sin azucar") ||
              low.contains("formato familiar") ||
              low.contains("mas grande") -> {
            val targetIdx =
                when {
                  low.contains("coca") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("coca") }
                  low.contains("pepsi") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("pepsi") }
                  low.contains("leche") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("leche") }
                  low.contains("arroz") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("arroz") }
                  low.contains("aceite") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("aceite") }
                  low.contains("papel") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("papel") }
                  low.contains("huevo") -> st.activeItems.indexOfFirst { UnitPriceNormalizer.foldAsciiLower(it.query).contains("huevo") }
                  else -> -1
                }
            if (targetIdx >= 0) {
              val prev = st.activeItems[targetIdx]
              val isLarger =
                  low.contains("familiar") || low.contains("grande") || low.contains("5 kg") || low.contains("5kg") ||
                      low.contains("2 l") || low.contains("2l") || low.contains("12") || low.contains("maple") || low.contains("30")
              val nextQuery =
                  when {
                    low.contains("retornable") -> "Coca-Cola 2 L Retornable"
                    low.contains("zero") || low.contains("sin azucar") ->
                        if (low.contains("pepsi")) "Pepsi Black 2 L" else "Coca-Cola Zero 2 L"
                    low.contains("deslactosada") -> "Leche PIL Deslactosada 946 ml"
                    low.contains("3 l") || low.contains("3l") -> "Coca-Cola Original 3 L"
                    low.contains("arroz") && isLarger -> "Arroz Grano de Oro Caisy 5 kg"
                    low.contains("aceite") && isLarger -> "Aceite Vegetal Fino 2 L"
                    low.contains("papel") && isLarger -> "Papel Higiénico Elite 12 rollos"
                    low.contains("huevo") && isLarger -> "Maple de Huevos 30 unid."
                    else -> prev.query
                  }
              st.activeItems[targetIdx] = prev.copy(query = nextQuery)
              applied.add("Cambiamos ${prev.query} por $nextQuery")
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

    val onlySuperSnapshot: Boolean
    val lockedMerchantsSnapshot: Set<String>
    val maximizeBudgetSnapshot: Boolean
    val exclusionsSnapshot: Set<String>
    synchronized(st) {
      onlySuperSnapshot = st.activeChannelConstraint == "SUPERMARKET_ONLY"
      lockedMerchantsSnapshot = st.activeLockedMerchants.toSet()
      maximizeBudgetSnapshot = st.activeMaximizeFullBudget
      exclusionsSnapshot = st.activeDietaryExclusions.toSet()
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
            maximizeFullBudget = maximizeBudgetSnapshot,
            onlySupermarket = onlySuperSnapshot,
            lockedMerchants = lockedMerchantsSnapshot,
            dietaryExclusions = exclusionsSnapshot,
        )
    synchronized(st) {
      st.lastPlan = updated
      st.activeItems = updated.parsedIntent.items.take(15).toMutableList()
    }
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
    // Phase 2.4: Schedule real Monday WhatsApp delivery reminders in SQL
    for (tr in tranches.filter { it.weekIndex >= 2 }) {
      val schedOffset =
          runCatching { java.time.LocalDate.parse(tr.scheduledDateBotIso).atTime(9, 0).atOffset(java.time.ZoneOffset.ofHours(-4)) }
              .getOrDefault(java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC))
      workspace.phase1And2Engine.scheduleNotification(
          userId = userId,
          kind = "HIPERVALE_MONDAY",
          templateName = "zensy_hipervale_weekly",
          messagePreviewEs = "Lunes de Hipervale (${tr.labelSuffix}): Bs ${tr.faceValueBob} listo para ${beneficiaryName.take(40)} en Hipermaxi.",
          scheduledFor = schedOffset,
      )
    }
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
            (comp.hipermaxiOffers + comp.fidalgaOffers + comp.icNorteOffers + comp.amarketOffers + comp.pedidosYaMarketOffers)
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
      rawVoiceTranscript: String = "",
      recentClientTurns: List<String> = emptyList(),
  ): CleanAgentTurnResponseDto {
    val st = stateFor(userId)
    val turnId = "trn_" + UUID.randomUUID().toString().replace("-", "").take(8)
    var effectiveText = UntrustedTextSanitizer.sanitizeForDisplay(messageText).trim().take(600)
    val cleanRawVoice = UntrustedTextSanitizer.sanitizeForDisplay(rawVoiceTranscript).trim().take(500)
    // Preserve every spoken constraint even if ElevenLabs summarized `pedido_completo`
    if (cleanRawVoice.isNotBlank() &&
        !UnitPriceNormalizer.foldAsciiLower(effectiveText).contains(UnitPriceNormalizer.foldAsciiLower(cleanRawVoice).take(24))) {
      val voiceLow = UnitPriceNormalizer.foldAsciiLower(cleanRawVoice)
      val textLow = UnitPriceNormalizer.foldAsciiLower(effectiveText)
      val voiceHasExtraConstraint =
          (shopping.aiBrain.detectChannelConstraint(voiceLow).isNotEmpty() &&
              shopping.aiBrain.detectChannelConstraint(textLow).isEmpty()) ||
              (shopping.aiBrain.detectMaximizeFullBudget(voiceLow) &&
                  !shopping.aiBrain.detectMaximizeFullBudget(textLow)) ||
              (shopping.aiBrain.detectLockedMerchants(voiceLow).isNotEmpty() &&
                  shopping.aiBrain.detectLockedMerchants(textLow).isEmpty()) ||
              (shopping.aiBrain.detectDietaryExclusions(voiceLow).isNotEmpty() &&
                  shopping.aiBrain.detectDietaryExclusions(textLow).isEmpty()) ||
              (shopping.aiBrain.extractBudgetBob(cleanRawVoice) != null &&
                  shopping.aiBrain.extractBudgetBob(effectiveText) == null)
      if (effectiveText.isBlank()) {
        effectiveText = cleanRawVoice
      } else if (voiceHasExtraConstraint) {
        effectiveText = "$effectiveText ($cleanRawVoice)".take(680)
      }
    }
    if (recentClientTurns.isNotEmpty()) {
      synchronized(st) {
        if (st.recentTurns.isEmpty()) {
          recentClientTurns.takeLast(6).forEach { line ->
            val sanitized = UntrustedTextSanitizer.sanitizeForDisplay(line).trim().take(220)
            if (sanitized.isNotBlank()) st.recentTurns.addLast(sanitized to "")
          }
        }
      }
    }
    val fromVoiceAudio = audioBase64.isNotBlank()

    // Handle audio transcription transparently inside the unified agent (Jarvis P2 #16: sanitize transcript!)
    if (fromVoiceAudio) {
      val (transcript, _) = shopping.aiBrain.transcribeShoppingAudio(audioBase64, mimeType)
      val cleanTranscript = UntrustedTextSanitizer.sanitizeForDisplay(transcript).trim().take(600)
      val foldedTranscript = UnitPriceNormalizer.foldAsciiLower(cleanTranscript)
      val isSilenceHallucination =
          foldedTranscript.length < 3 ||
              foldedTranscript in setOf("gracias", "gracias.", "ok", "ok.", "...", "you", "thank you", "thank you.") ||
              foldedTranscript.contains("subtitulos") ||
              foldedTranscript.contains("amara.org")
      if (cleanTranscript.isNotBlank() && !isSilenceHallucination) {
        effectiveText = cleanTranscript
      } else if (effectiveText.isBlank()) {
        val noSpeechMsg =
            "No alcancé a escucharte con claridad. Dime qué quieres comparar, cocinar, decorar o regalar y lo cotizo enseguida."
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "VOICE_NO_SPEECH",
            replyTextEs = noSpeechMsg,
            cardKind = "VOICE_PROMPT",
            activePerks = synchronized(st) { st.activePerks.toList() },
            spokenBriefEs = "Disculpa, no te escuché bien. ¿Me repites qué quieres comparar o cotizar?",
        )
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
                  AgentQuickFollowUpDto("Comparar mi lista con estos precios reales", "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar"),
                  AgentQuickFollowUpDto("Ver termómetro de inflación", "Cómo está la inflación de mi canasta"),
              ),
      )
    }

    // 2) Explicit or Embedded WhatsApp QR Anti-Quishing Bridge (F-03) — never triggered from voice transcripts
    val embeddedQrMatch =
        if (!fromVoiceAudio) {
          Regex("(SIMPLEQR\\|[^\\s\"']+|BCB1:[^\\s\"']+)", RegexOption.IGNORE_CASE)
              .find(effectiveText)
              ?.value
        } else null
    if (!fromVoiceAudio &&
        (attachmentKind.equals("WHATSAPP_QR", ignoreCase = true) || embeddedQrMatch != null)) {
      val qr = attachmentPayload.ifBlank { embeddedQrMatch ?: effectiveText }
      val expectedMerchant =
          when {
            effectiveText.contains("hipermaxi", true) -> "hipermaxi"
            effectiveText.contains("farmacorp", true) -> "farmacorp"
            effectiveText.contains("chavez", true) -> "chavez"
            else -> "icnorte"
          }
      val res = verifyWhatsAppMerchantQrBridge(userId, expectedMerchant, qr)
      synchronized(st) { st.lastCardKind = "WHATSAPP_QR_VERIFIED" }
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "WHATSAPP_QR_BRIDGE",
          replyTextEs = res.reasonEs,
          cardKind = "WHATSAPP_QR_VERIFIED",
          whatsappQrBridge = res,
          activePerks = currentPerks,
          suggestedFollowUps =
              listOf(
                  AgentQuickFollowUpDto("Probar alerta con QR impostor", "SIMPLEQR|WA-FAKE-99|8500|JUAN_PEREZ_PERSONAL"),
                  AgentQuickFollowUpDto("Armar nueva lista comparativa", "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar"),
              ),
      )
    }

    // 3) Photo Upload Routing: A3 Home Repair (egXservicios) OR Visual Lifestyle Concierge OR Photo-to-Basket (SB-16 Rx safety)
    val lowForPhoto = UnitPriceNormalizer.foldAsciiLower(effectiveText)
    if (imageDataUrl.startsWith("data:image/", true) &&
        (attachmentKind.equals("HOME_REPAIR", ignoreCase = true) ||
            localMarketEngine.mentionsHomeRepairCue(lowForPhoto))) {
      val repairPlan = localMarketEngine.diagnoseHomeRepair(city, effectiveText, imageDataUrl)
      synchronized(st) { st.lastCardKind = "HOME_REPAIR_DIAGNOSIS" }
      recordRecentTurn(st, effectiveText, repairPlan.headlineEs)
      return CleanAgentTurnResponseDto(
          turnId = turnId,
          intentKind = "HOME_REPAIR_DIAGNOSIS",
          replyTextEs = repairPlan.visualDiagnosisEs,
          cardKind = "HOME_REPAIR_DIAGNOSIS",
          homeRepairPlan = repairPlan,
          activePerks = currentPerks,
          suggestedFollowUps = homeRepairFollowUps(repairPlan),
          modelEngineUsed = repairPlan.engineUsed,
      )
    }

    if (imageDataUrl.startsWith("data:image/", true) &&
        (attachmentKind.equals("VISUAL_CONCIERGE", ignoreCase = true) ||
            lifestyleEngine.mentionsLifestyleCue(lowForPhoto))) {
      when (val outcome =
          lifestyleEngine.analyzeAndRecommend(
              city = city,
              rawText = effectiveText,
              imageDataUrl = imageDataUrl,
              attachmentKind = attachmentKind,
              allowLiveDismac = true,
          )) {
        is LifestyleRoutingOutcome.Handled -> {
          val plan = outcome.plan
          synchronized(st) {
            st.lastCardKind = "LIFESTYLE_CONCIERGE"
            st.hasActiveLifestylePlan = true
            st.lastLifestylePrompt = effectiveText
            st.lastLifestyleBudgetMinor = plan.budgetTargetMinor
            st.lastLifestyleImageDataUrl = imageDataUrl
            st.lastLifestyleAnalysis = outcome.analysis
          }
          recordRecentTurn(st, effectiveText, plan.headlineEs)
          return CleanAgentTurnResponseDto(
              turnId = turnId,
              intentKind = plan.mode,
              replyTextEs = plan.visualOrProfileDiagnosisEs,
              cardKind = "LIFESTYLE_CONCIERGE",
              lifestylePlan = plan,
              activePerks = currentPerks,
              suggestedFollowUps = lifestyleFollowUps(plan),
              modelEngineUsed = plan.engineUsed,
          )
        }
        LifestyleRoutingOutcome.DelegateToHomeRepairPhotoDiagnosis -> {
          val repairPlan = localMarketEngine.diagnoseHomeRepair(city, effectiveText, imageDataUrl)
          synchronized(st) { st.lastCardKind = "HOME_REPAIR_DIAGNOSIS" }
          recordRecentTurn(st, effectiveText, repairPlan.headlineEs)
          return CleanAgentTurnResponseDto(
              turnId = turnId,
              intentKind = "HOME_REPAIR_DIAGNOSIS",
              replyTextEs = repairPlan.visualDiagnosisEs,
              cardKind = "HOME_REPAIR_DIAGNOSIS",
              homeRepairPlan = repairPlan,
              activePerks = currentPerks,
              suggestedFollowUps = homeRepairFollowUps(repairPlan),
              modelEngineUsed = repairPlan.engineUsed,
          )
        }
        LifestyleRoutingOutcome.DelegateToGroceryOrRxPhotoBasket -> {
          // Fall through cleanly to photoToShoppingBasket (keeps SB-16 Rx safety 100% intact)
        }
      }
    }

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
          suggestedFollowUps = basketFollowUps(planned, city, effectiveText),
      )
    }

    val low = UnitPriceNormalizer.foldAsciiLower(effectiveText)
    val activeSummarySnapshot = summarizeActiveState(st)
    val recentTurnsSnapshot = formatRecentTurns(st)
    val (hasActiveItems, hasActiveMeal, hasActiveLifestyle, lastCardSnapshot) =
        synchronized(st) {
          listOf(st.activeItems.isNotEmpty(), st.hasActiveMealPlan, st.hasActiveLifestylePlan, st.lastCardKind)
        }
    val hasActiveItemsBool = hasActiveItems as Boolean
    val hasActiveMealBool = hasActiveMeal as Boolean
    val hasActiveLifestyleBool = hasActiveLifestyle as Boolean
    val lastCardKindStr = lastCardSnapshot as String

    // Capa 1: Holistic Stateful Semantic AI Copilot Intent & Constraint Resolver
    val route =
        shopping.aiBrain.classifyCopilotIntent(
            rawText = effectiveText,
            hasActiveBasket = hasActiveItemsBool,
            hasActiveMealPlan = hasActiveMealBool,
            allowLlm = true,
            hasActiveLifestylePlan = hasActiveLifestyleBool,
            lastCardKind = lastCardKindStr,
            activeStateSummaryEs = activeSummarySnapshot,
            recentTurnsEs = recentTurnsSnapshot,
        )

    // Persist any newly expressed channel, merchant lock, dietary exclusion, or full-budget constraints
    val (effectiveChannelConstraint, effectiveLockedMerchants, effectiveExclusions) =
        synchronized(st) {
          if (route.explicitChannelConstraint.isNotBlank()) {
            st.activeChannelConstraint = route.explicitChannelConstraint
          }
          if (route.clearMerchantLock) {
            st.activeLockedMerchants.clear()
          }
          if (route.lockedMerchants.isNotEmpty()) {
            st.activeLockedMerchants.clear()
            st.activeLockedMerchants.addAll(route.lockedMerchants)
          }
          if (route.dietaryExclusions.isNotEmpty()) {
            st.activeDietaryExclusions.addAll(route.dietaryExclusions)
          }
          if (route.maximizeFullBudget) {
            st.activeMaximizeFullBudget = true
          } else if (!route.isFollowUpOnActivePlan && route.intent in setOf("HOUSEHOLD_MEAL_PLAN", "SHOPPING_BASKET", "LIFESTYLE_VISUAL_CONCIERGE")) {
            st.activeMaximizeFullBudget = false
          }
          Triple(st.activeChannelConstraint, st.activeLockedMerchants.toSet(), st.activeDietaryExclusions.toSet())
        }

    when (route.intent) {
      // 3.1) A3: Foto-Diagnóstico del Hogar -> Repuestos + Envío egXTurbo + Técnico Verificado egXservicios
      "HOME_REPAIR_DIAGNOSIS" -> {
        val repairPlan = localMarketEngine.diagnoseHomeRepair(city, effectiveText, imageDataUrl)
        synchronized(st) { st.lastCardKind = "HOME_REPAIR_DIAGNOSIS" }
        recordRecentTurn(st, effectiveText, repairPlan.headlineEs)
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "HOME_REPAIR_DIAGNOSIS",
            replyTextEs = repairPlan.visualDiagnosisEs,
            cardKind = "HOME_REPAIR_DIAGNOSIS",
            homeRepairPlan = repairPlan,
            activePerks = currentPerks,
            suggestedFollowUps = homeRepairFollowUps(repairPlan),
            modelEngineUsed = repairPlan.engineUsed,
        )
      }

      // 3.2) C1: Delivery con Número Propio (WhatsApp Directo 0% Comisión + Moto Propia / Yango + Escudo Anti-Quishing QR Simple)
      "DIRECT_MERCHANT_ORDER" -> {
        val directPlan = localMarketEngine.buildDirectMerchantOrder(city, effectiveText)
        synchronized(st) { st.lastCardKind = "DIRECT_MERCHANT_ORDER" }
        recordRecentTurn(st, effectiveText, directPlan.headlineEs)
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "DIRECT_MERCHANT_ORDER",
            replyTextEs = directPlan.transparencyNoteEs,
            cardKind = "DIRECT_MERCHANT_ORDER",
            directMerchantOrder = directPlan,
            activePerks = currentPerks,
            suggestedFollowUps =
                listOf(
                    AgentQuickFollowUpDto("Probar con Pizzería Artesanal directa", "Quiero pedir una pizza familiar artesanal por WhatsApp directo sin comisión de app"),
                    AgentQuickFollowUpDto("Probar con Churrasquería canal propio", "Quiero pedir parrillada familiar en churrasquería por WhatsApp directo vs PedidosYa"),
                    AgentQuickFollowUpDto("Armar almuerzo de pensión para la oficina", "Armemos el pedido de almuerzo de pensión para la oficina, somos 6 compañeros"),
                ),
            modelEngineUsed = route.routerEngineUsed,
        )
      }

      // 3.3) C2: Almuerzo / Pensión de Oficina -> Tabla Consolidada Cocina + 1 Solo Pedido + 1 Solo Pago QR Verificado
      "OFFICE_PENSION_ORDER" -> {
        val existingPension = synchronized(st) { st.lastOfficePensionOrder }
        val pensionPlan =
            localMarketEngine.buildOrUpdateOfficePensionOrder(
                city = city,
                rawText = effectiveText,
                existingOrder = if (route.isFollowUpOnActivePlan) existingPension else null,
            )
        synchronized(st) {
          st.lastCardKind = "OFFICE_PENSION_ORDER"
          st.lastOfficePensionOrder = pensionPlan
        }
        recordRecentTurn(st, effectiveText, pensionPlan.headlineEs)
        val freeMsg =
            if (pensionPlan.freeDeliveryUnlocked) "Envío con moto propia GRATIS desbloqueado por volumen (>= 5 platos)."
            else "Agrega ${5 - pensionPlan.diners.size} plato(s) más para desbloquear envío GRATIS."
        val replyPension =
            "Consolidé el almuerzo de oficina (${pensionPlan.diners.size} platos) en ${pensionPlan.pensionDisplayName}: total ${UnitPriceNormalizer.formatBsComma(pensionPlan.totalOrderMinor)} (${UnitPriceNormalizer.formatBsComma(pensionPlan.baseShareMinor)} base c/u · crédito SIAT 13% ${UnitPriceNormalizer.formatBsComma(pensionPlan.siat13CreditMinor)}). $freeMsg"
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "OFFICE_PENSION_ORDER",
            replyTextEs = replyPension,
            cardKind = "OFFICE_PENSION_ORDER",
            officePensionOrder = pensionPlan,
            activePerks = currentPerks,
            suggestedFollowUps =
                listOf(
                    AgentQuickFollowUpDto("Sumar 1 almuerzo dieta para Carlos", "Súmame 1 almuerzo dieta pechuga grillé con sopa de maní para Carlos"),
                    AgentQuickFollowUpDto("Sumar 2 compañeros más (majadito)", "Súmame 2 compañeros más con majadito y sopa de maní para Andrea"),
                    AgentQuickFollowUpDto("Pedir pollo a la brasa por WhatsApp directo", "Quiero pedir pollo a la brasa familiar por WhatsApp directo 0% comisión vs PedidosYa"),
                ),
            modelEngineUsed = route.routerEngineUsed,
        )
      }

      // 3.4) C3: Radar de Bebidas, Licorerías y Súper por Zona (PedidosYa Market vs. Yango vs. Sucursal Cercana)
      "BEVERAGE_DELIVERY_OPTIMIZER" -> {
        val existingBev = synchronized(st) { st.lastBeverageDeliveryPlan }
        val bevPlan =
            localMarketEngine.buildBeverageDeliveryPlan(
                city = city,
                rawText = effectiveText,
                activePerks = currentPerks,
                previousPlan = if (route.isFollowUpOnActivePlan) existingBev else null,
            )
        synchronized(st) {
          st.lastCardKind = "BEVERAGE_DELIVERY_OPTIMIZER"
          st.lastBeverageDeliveryPlan = bevPlan
        }
        recordRecentTurn(st, effectiveText, bevPlan.headlineEs)
        val altZoneFollowUp =
            when (city) {
              BoliviaCityCode.LPZ -> AgentQuickFollowUpDto("Simular ubicación en Achumani Alto", "Cámbiame la zona a Achumani Alto para ver cómo cambia el envío")
              BoliviaCityCode.CBBA -> AgentQuickFollowUpDto("Simular ubicación en Tiquipaya", "Cámbiame la zona a Tiquipaya para ver el recargo de polígono")
              else -> AgentQuickFollowUpDto("Simular ubicación en Urubó", "Cámbiame la zona a Urubó para comparar PedidosYa Market vs Hipermaxi Urubó + Yango")
            }
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "BEVERAGE_DELIVERY_OPTIMIZER",
            replyTextEs = bevPlan.locationInsightEs,
            cardKind = "BEVERAGE_DELIVERY_OPTIMIZER",
            beverageDeliveryPlan = bevPlan,
            activePerks = currentPerks,
            suggestedFollowUps =
                listOf(
                    altZoneFollowUp,
                    AgentQuickFollowUpDto("Simular horario nocturno (> 22:30)", "Necesito pedir bebidas por delivery de noche después de las 11 pm"),
                    AgentQuickFollowUpDto("Cambiar a pack 100% sin alcohol", "Mejor cambia el pedido a bebidas sin alcohol, gaseosas, aguas y hielo"),
                ),
            modelEngineUsed = route.routerEngineUsed,
        )
      }

      // 4) Household Inflation Thermometer (F-08)
      "INFLATION_THERMOMETER" -> {
        val rep = computeHouseholdInflationThermometer(userId, city)
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "INFLATION_THERMOMETER",
            replyTextEs = rep.headlineEs,
            cardKind = "INFLATION_REPORT",
            inflationReport = rep,
            activePerks = synchronized(st) { st.activePerks.toList() },
            suggestedFollowUps =
                buildList {
                  val topOpp = rep.stockUpOpportunities.firstOrNull()
                  if (topOpp != null) {
                    add(AgentQuickFollowUpDto("Cotizar ${topOpp.title} para aprovechar el precio", "Quiero comprar ${topOpp.title}"))
                  }
                  val topRise = rep.topRisingLines.firstOrNull()
                  if (topRise != null) {
                    add(AgentQuickFollowUpDto("Buscar alternativa más barata para ${topRise.itemQuery}", "Quiero comprar ${topRise.itemQuery} buscando la opción más económica"))
                  }
                  add(AgentQuickFollowUpDto("Armar menú semanal cuidando el presupuesto", "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos"))
                },
        )
      }

      // 5) Chronic 28-Day Pharmacy Refill Radar (F-09)
      "CHRONIC_REFILL" -> {
        val rad = getChronicRefillRadar(userId, city)
        synchronized(st) { st.lastCardKind = "REFILL_RADAR" }
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "CHRONIC_REFILL",
            replyTextEs = rad.headlineEs,
            cardKind = "REFILL_RADAR",
            refillRadar = rad,
            activePerks = synchronized(st) { st.activePerks.toList() },
            suggestedFollowUps =
                buildList {
                  val dueItem = rad.items.firstOrNull { it.dueAlertActive } ?: rad.items.firstOrNull()
                  val targetProduct = dueItem?.productQuery ?: "Bloqueador solar FPS 50"
                  if (dueItem != null) {
                    add(AgentQuickFollowUpDto("Cotizar ${dueItem.productQuery} en Farmacorp y Chávez", "Quiero comprar 1 ${dueItem.productQuery} en Farmacorp y Chávez"))
                  }
                  if ("FARMACLUB_10" !in synchronized(st) { st.activePerks }) {
                    add(
                        AgentQuickFollowUpDto(
                            "Calcular con descuento Farmaclub (-10%)",
                            "Quiero comprar 1 $targetProduct en Farmacorp y Chávez aplicando descuento Farmaclub",
                        ))
                  }
                },
        )
      }

      // 6) Vaquita Split from Active Basket or Prompt (F-05)
      "VAQUITA_SPLIT" -> {
        val ppl = Regex("\\b(\\d{1,2})\\b").find(low)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(2, 30) ?: 10
        val refTotal =
            synchronized(st) { st.lastPlan }?.let { p ->
              if (p.recommendedStrategy == "SMART_SPLIT_TWO_STORES") p.smartSplit.combinedEffectiveTotalMinor
              else p.bestSingleStore?.effectiveTotalAfterPerksMinor ?: p.smartSplit.combinedEffectiveTotalMinor
            }?.takeIf { it >= 100L } ?: 43_100L
        val vaq =
            createBasketVaquitaSplit(
                userId = userId,
                titleEs = synchronized(st) { st.lastPlan }?.parsedIntent?.occasionTag?.let { "Vaquita $it ($ppl personas)" } ?: "Vaquita Canasta ($ppl amigos)",
                totalAmountMinor = refTotal,
                participantCount = ppl,
            )
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "VAQUITA_SPLIT",
            replyTextEs =
                "Cuenta dividida: ${UnitPriceNormalizer.formatBsComma(vaq.totalAmountMinor)} entre ${vaq.participantCount} personas sale a ${UnitPriceNormalizer.formatBsComma(vaq.baseShareMinor)} por persona (cada uno te transfiere directo a tu cuenta).",
            cardKind = "VAQUITA_SPLIT",
            vaquitaSplit = vaq,
            activePerks = synchronized(st) { st.activePerks.toList() },
            suggestedFollowUps =
                listOf(
                    AgentQuickFollowUpDto("Cambiar a ${if (vaq.participantCount == 6) 8 else 6} personas", "Divide esta cuenta entre ${if (vaq.participantCount == 6) 8 else 6} personas en vaquita"),
                    AgentQuickFollowUpDto("Cubrir parte de la compra con Vale Hipermaxi", "Exprimir mi Hipervale de Bs ${((vaq.totalAmountMinor / 5_000L) * 50L).coerceIn(300L, 1_500L)}"),
                ),
        )
      }

      // 7) Weekly Scheduled Hipervale Series (F-07) — Jarvis P1 #8: require explicit Hipervale mention!
      "HIPERVALE_WEEKLY" -> {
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
                    AgentQuickFollowUpDto("Armar menú semanal que rinda con Bs ${series.tranches.firstOrNull()?.faceValueBob ?: 350}", "Ármame un menú familiar para una semana ajustado a Bs ${series.tranches.firstOrNull()?.faceValueBob ?: 350}"),
                    AgentQuickFollowUpDto("Ver cuánto rinde el primer vale en Hipermaxi", "Exprimir mi Hipervale de Bs ${series.tranches.firstOrNull()?.faceValueBob ?: 350}"),
                ),
        )
      }

      // 8) Hipervale Optimize (Flow A + F-06)
      "HIPERVALE_OPTIMIZE" -> {
        val faceBob = Regex("\\b(\\d{2,5})\\b").find(low)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(50, 10_000) ?: 350
        val hmxLines =
            synchronized(st) { st.lastPlan }
                ?.storeSummaries
                ?.firstOrNull { it.merchantId == "hipermaxi" }
                ?.assignedLines
                ?.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L }
                ?.map { c ->
                  val q = synchronized(st) { st.lastPlan }?.lines?.firstOrNull { l -> l.offersByMerchant.any { it.sku == c.sku } }?.quantity ?: 1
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
            activePerks = synchronized(st) { st.activePerks.toList() },
            suggestedFollowUps =
                listOf(
                    AgentQuickFollowUpDto("Programar 4 vales semanales de Bs $faceBob", "Programa 4 Hipervales semanales por Bs ${faceBob * 4} para la casa"),
                    AgentQuickFollowUpDto("Ajustar mi vale a Bs ${faceBob + 50}", "Exprimir mi Hipervale de Bs ${faceBob + 50}"),
                ),
        )
      }

      // 9) Copiloto del Hogar: Menú Semanal / Familiar + Carrito 4 Súpers + Mercado Zonal (opcional) + Cenas PedidosYa/Yango!
      "HOUSEHOLD_MEAL_PLAN" -> {
        val isRefiningActiveMeal =
            hasActiveMealBool &&
                (route.isFollowUpOnActivePlan ||
                    route.explicitFeriaToggle != null ||
                    route.explicitDeliveryToggle != null ||
                    route.customFeriaCapBob != null ||
                    route.maximizeFullBudget ||
                    route.lockedMerchants.isNotEmpty() ||
                    route.clearMerchantLock ||
                    route.dietaryExclusions.isNotEmpty()) &&
                !low.contains("armame un menu") &&
                !low.contains("menu familiar") &&
                !low.contains("menu semanal")
        val mealParams =
            synchronized(st) {
              if (isRefiningActiveMeal) {
                val nextIncludeFeria =
                    when (route.explicitFeriaToggle) {
                      false -> false
                      true -> true
                      null ->
                          if (route.explicitChannelConstraint == "SUPERMARKET_ONLY") false
                          else if (route.explicitChannelConstraint == "HYBRID_WITH_FERIA") true
                          else st.lastIncludeFeria
                    }
                val nextBudgetBob = route.budgetBob ?: st.lastMealBudgetMinor?.div(100L)
                val nextMaxBudget = route.maximizeFullBudget || st.activeMaximizeFullBudget
                val nextDeliveryNights =
                    when (route.explicitDeliveryToggle) {
                      false -> 0
                      true -> route.deliveryDinnerNights.coerceAtLeast(1)
                      null -> st.lastDeliveryDinnerNights
                    }
                val nextDeliveryApp = route.preferredDeliveryApp.ifBlank { st.lastPreferredDeliveryApp }
                MealTurnResolvedParams(
                    days = route.explicitDaysCount ?: st.lastMealDays,
                    people = route.explicitPeopleCount ?: st.lastMealPeople,
                    budgetBob = nextBudgetBob,
                    prompt = "${st.lastMealPrompt.ifBlank { effectiveText }} | Ajuste: $effectiveText".take(550),
                    includeFeria = nextIncludeFeria,
                    deliveryNights = nextDeliveryNights,
                    preferredDeliveryApp = nextDeliveryApp,
                    customFeriaCapMinor =
                        when {
                          !nextIncludeFeria -> null
                          route.customFeriaCapBob != null -> Math.multiplyExact(route.customFeriaCapBob, 100L)
                          else -> st.lastCustomFeriaCapMinor
                        },
                    maximizeFullBudget = nextMaxBudget,
                    lockedMerchants = st.activeLockedMerchants.toSet(),
                    dietaryExclusions = st.activeDietaryExclusions.toSet(),
                )
              } else {
                val freshFeria =
                    when {
                      route.explicitChannelConstraint == "SUPERMARKET_ONLY" || route.explicitFeriaToggle == false -> false
                      route.explicitChannelConstraint == "HYBRID_WITH_FERIA" || route.explicitFeriaToggle == true -> true
                      else -> route.includeFreshMarketEnvelope
                    }
                if (freshFeria) st.activeChannelConstraint = "HYBRID_WITH_FERIA"
                else st.activeChannelConstraint = "SUPERMARKET_ONLY"
                st.activeMaximizeFullBudget = route.maximizeFullBudget
                MealTurnResolvedParams(
                    days = route.daysCount,
                    people = route.peopleCount,
                    budgetBob = route.budgetBob,
                    prompt = effectiveText,
                    includeFeria = freshFeria,
                    deliveryNights = route.deliveryDinnerNights,
                    preferredDeliveryApp = route.preferredDeliveryApp,
                    customFeriaCapMinor = if (freshFeria) route.customFeriaCapBob?.let { Math.multiplyExact(it, 100L) } else null,
                    maximizeFullBudget = route.maximizeFullBudget,
                    lockedMerchants = route.lockedMerchants.toSet(),
                    dietaryExclusions = route.dietaryExclusions.toSet(),
                )
              }
            }
        return planHouseholdMealAndBasket(
            turnId = turnId,
            userId = userId,
            city = city,
            rawPrompt = mealParams.prompt,
            daysCount = mealParams.days,
            peopleCount = mealParams.people,
            budgetBob = mealParams.budgetBob,
            includeFreshMarketEnvelope = mealParams.includeFeria,
            deliveryDinnerNights = mealParams.deliveryNights,
            preferredDeliveryApp = mealParams.preferredDeliveryApp,
            customFeriaCapMinor = mealParams.customFeriaCapMinor,
            currentPerks = currentPerks,
            routerTag = route.routerEngineUsed,
            maximizeFullBudget = mealParams.maximizeFullBudget,
            lockedMerchants = mealParams.lockedMerchants,
            dietaryExclusions = mealParams.dietaryExclusions,
        )
      }

      // 10) Incremental Patch on Active Basket (F-04)
      "PATCH_BASKET" -> {
        val patched = patchShoppingBasket(userId, city, effectiveText)
        val onlySuperPatch = synchronized(st) { st.activeChannelConstraint == "SUPERMARKET_ONLY" }
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "PATCH_BASKET",
            replyTextEs = "Listo, actualicé tu lista. ${patched.updatedPlan.headlineSummaryEs}",
            cardKind = "BASKET_PLAN",
            appliedPatchesEs = patched.appliedChangesEs,
            basketPlan = patched.updatedPlan,
            activePerks = synchronized(st) { st.activePerks.toList() },
            suggestedFollowUps = basketFollowUps(patched.updatedPlan, city, effectiveText, onlySuperPatch),
        )
      }

      // 10.5) Lifestyle, Perfumes (Cosmet · Dismac), Sala/Decoración (Casaideas · Multicenter · Dismac) & Amigo Secreto
      "LIFESTYLE_VISUAL_CONCIERGE" -> {
        val (prevLifestyleAnalysis, effectiveLifestyleBudget, effectiveLifestyleMax) =
            synchronized(st) {
              val usePrev = st.hasActiveLifestylePlan && (route.isFollowUpOnActivePlan || st.lastCardKind == "LIFESTYLE_CONCIERGE")
              Triple(
                  if (usePrev) st.lastLifestyleAnalysis else null,
                  route.budgetBob?.let { Math.multiplyExact(it, 100L) },
                  route.maximizeFullBudget || (usePrev && st.activeMaximizeFullBudget),
              )
            }
        val outcome =
            lifestyleEngine.analyzeAndRecommend(
                city = city,
                rawText = effectiveText,
                imageDataUrl = "",
                attachmentKind = "",
                allowLiveDismac = true,
                maximizeFullBudget = effectiveLifestyleMax,
                lockedMerchants = effectiveLockedMerchants,
                budgetMinorOverride = effectiveLifestyleBudget,
                previousAnalysis = prevLifestyleAnalysis,
            )
        if (outcome is LifestyleRoutingOutcome.Handled) {
          val plan = outcome.plan
          synchronized(st) {
            st.lastCardKind = "LIFESTYLE_CONCIERGE"
            st.hasActiveLifestylePlan = true
            st.lastLifestylePrompt = effectiveText
            st.lastLifestyleBudgetMinor = plan.budgetTargetMinor
            st.lastLifestyleAnalysis = outcome.analysis
          }
          recordRecentTurn(st, effectiveText, plan.headlineEs)
          return CleanAgentTurnResponseDto(
              turnId = turnId,
              intentKind = plan.mode,
              replyTextEs = plan.visualOrProfileDiagnosisEs,
              cardKind = "LIFESTYLE_CONCIERGE",
              lifestylePlan = plan,
              activePerks = currentPerks,
              suggestedFollowUps = lifestyleFollowUps(plan),
              modelEngineUsed = plan.engineUsed,
          )
        }
        val replyRx =
            "Por tu seguridad, no puedo recetar ni vender medicamentos bajo receta médica; consulta con un profesional de salud."
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "OUT_OF_SCOPE_REDIRECT",
            replyTextEs = replyRx,
            cardKind = "SCOPE_GUIDANCE",
            activePerks = currentPerks,
        )
      }

      // 11) New Shopping List / Occasion / Supermarket / Pharmacy Query (or Holistic Refinement of Active Basket!)
      "SHOPPING_BASKET" -> {
        val isRefiningActiveBasket = route.isFollowUpOnActivePlan && hasActiveItemsBool
        val onlySuperNow =
            if (isRefiningActiveBasket) effectiveChannelConstraint == "SUPERMARKET_ONLY"
            else route.explicitChannelConstraint == "SUPERMARKET_ONLY" ||
                (route.lockedMerchants.isNotEmpty() && route.lockedMerchants.all { it in setOf("hipermaxi", "fidalga", "icnorte", "amarket", "pedidosya_market") })
        val maxBudgetNow =
            if (isRefiningActiveBasket) synchronized(st) { st.activeMaximizeFullBudget } || route.maximizeFullBudget
            else route.maximizeFullBudget
        val locksNow =
            if (isRefiningActiveBasket) effectiveLockedMerchants
            else route.lockedMerchants.toSet()
        val exclNow =
            if (isRefiningActiveBasket) effectiveExclusions
            else route.dietaryExclusions.toSet()

        val planned =
            if (isRefiningActiveBasket) {
              val (curItems, curBudget, curOcc, curPpl, curPrompt) =
                  synchronized(st) {
                    listOf(st.activeItems.toList(), st.activeMaxBudgetMinor, st.lastBasketOccasion, st.lastBasketPeople, st.lastBasketPrompt)
                  }
              val mergedBudgetMinor = route.budgetBob?.let { Math.multiplyExact(it, 100L) } ?: (curBudget as Long?)
              @Suppress("UNCHECKED_CAST")
              shopping.planShoppingBasket(
                  userId = userId,
                  city = city,
                  rawPrompt = "${curPrompt as String} | $effectiveText".trim(),
                  explicitItems = curItems as List<ShoppingBasketItemReq>,
                  maxBudgetMinorOverride = mergedBudgetMinor,
                  occasionOverride = curOcc as String?,
                  peopleCountOverride = route.explicitPeopleCount ?: (curPpl as Int?),
                  allowLlm = false,
                  activePerks = currentPerks,
                  maximizeFullBudget = maxBudgetNow,
                  onlySupermarket = onlySuperNow,
                  lockedMerchants = locksNow,
                  dietaryExclusions = exclNow,
              )
            } else {
              shopping.planShoppingBasket(
                  userId = userId,
                  city = city,
                  rawPrompt = effectiveText,
                  maxBudgetMinorOverride = route.budgetBob?.let { Math.multiplyExact(it, 100L) },
                  allowLlm = true,
                  activePerks = currentPerks,
                  maximizeFullBudget = maxBudgetNow,
                  onlySupermarket = onlySuperNow,
                  lockedMerchants = locksNow,
                  dietaryExclusions = exclNow,
              )
            }
        synchronized(st) {
          st.lastCardKind = "BASKET_PLAN"
          st.activeItems = planned.parsedIntent.items.take(15).toMutableList()
          st.activeMaxBudgetMinor = planned.budgetTargetMinor ?: st.activeMaxBudgetMinor
          st.lastPlan = planned
          if (!isRefiningActiveBasket) {
            st.lastBasketPrompt = effectiveText
            st.lastBasketOccasion = planned.parsedIntent.occasionTag
            st.lastBasketPeople = planned.parsedIntent.peopleCount
            st.activeChannelConstraint = if (onlySuperNow) "SUPERMARKET_ONLY" else "AUTO"
            st.activeMaximizeFullBudget = maxBudgetNow
          }
        }
        recordRecentTurn(st, effectiveText, planned.headlineSummaryEs)
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = if (planned.parsedIntent.occasionTag != null) "OCCASION_BUDGET" else "NEW_BASKET",
            replyTextEs = planned.headlineSummaryEs,
            cardKind = "BASKET_PLAN",
            appliedPatchesEs = planned.budgetAdjustmentNotesEs,
            basketPlan = planned,
            activePerks = currentPerks,
            suggestedFollowUps = basketFollowUps(planned, city, effectiveText, onlySuperNow),
            modelEngineUsed = planned.parsedIntent.plannerEngineUsed,
        )
      }

      // 11.5) Open Household Economy / Cooking / Savings Copilot Advice (Frontier LLM + Grounded Deterministic Injectors)
      "HOUSEHOLD_COPILOT_ADVICE" -> {
        val snap = workspace.snapshot(userId)
        val atsStr =
            snap.budgetView.availableToSpendMinor?.let { UnitPriceNormalizer.formatBsComma(it) }
                ?: "Saldo por confirmar"
        val siatStr = UnitPriceNormalizer.formatBsComma(snap.f110Pack.totalEligibleCredit13Minor)
        val marketProfile = CITY_ZONAL_MARKETS[city] ?: CITY_ZONAL_MARKETS.getValue(BoliviaCityCode.SCZ)
        val extraDeterministicFacts =
            buildList {
              add("Mercado zonal de referencia en ${city.name}: ${marketProfile.marketNameEs} (ahorro referencial -${marketProfile.feriaDiscountVsSuperBps / 100}% frente a verdulería de supermercado; 0% factura SIAT en feria vs 13% SIAT en súper).")
              if (low.contains("pedidosya") || low.contains("pedidos ya") || low.contains("yango") || low.contains("delivery") || low.contains("patioservice") || low.contains("yummy")) {
                val quotes = workspace.compareCityDelivery(userId, city, 11_000L)
                val qLine = quotes.joinToString(" · ") { q -> "${q.platformName}: ${UnitPriceNormalizer.formatBsComma(q.totalDeliveredMinor)} (envío ${UnitPriceNormalizer.formatBsComma(q.deliveryFeeMinor)} + servicio ${UnitPriceNormalizer.formatBsComma(q.serviceFeeMinor)})" }
                add("Comparativa real delivery ${city.name} sobre pedido de Bs 110,00: $qLine. Recargo típico en apps de comida vs. retiro/WhatsApp directo: +15% a +25%.")
              }
              if (low.contains("kwh") || low.contains("dignidad") || low.contains("cre") || low.contains("delapaz") || low.contains("elfec") || low.contains("luz")) {
                val dist = when {
                  low.contains("delapaz") || city == BoliviaCityCode.LPZ -> "DELAPAZ"
                  low.contains("elfec") || city == BoliviaCityCode.CBBA -> "ELFEC"
                  else -> "CRE"
                }
                val sim68 = workspace.simulateElectricityKwh(userId, dist, 68)
                val sim85 = workspace.simulateElectricityKwh(userId, dist, 85)
                add("Simulación eléctrica $dist: con 68 kWh mantienes Tarifa Dignidad (-25%, factura est. ${UnitPriceNormalizer.formatBsComma(sim68.estimatedTotalBillMinor)}); al pasar a 85 kWh (>70 kWh) pierdes Tarifa Dignidad y sube a ${UnitPriceNormalizer.formatBsComma(sim85.estimatedTotalBillMinor)}.")
              }
              if (low.contains("tea") || low.contains("cuota") || low.contains("sin interes") || low.contains("financiam") || low.contains("electro")) {
                val parsedCash =
                    Regex("(?:contado|vale|cuesta|precio|heladera|televisor|equipo)\\D{0,18}(?:Bs\\.?\\s*)?(\\d{1,2}[.,]?\\d{3})", RegexOption.IGNORE_CASE)
                        .find(effectiveText)?.groupValues?.get(1)?.replace(".", "")?.replace(",", "")?.toLongOrNull()
                val parsedDown =
                    Regex("(?:inicial|enganche)\\D{0,15}(?:Bs\\.?\\s*)?(\\d{2,5})", RegexOption.IGNORE_CASE)
                        .find(effectiveText)?.groupValues?.get(1)?.toLongOrNull()
                        ?: Regex("(?:Bs\\.?\\s*)?(\\d{2,5})\\s*(?:bs\\.?|bolivianos?)?\\s*de\\s*inicial", RegexOption.IGNORE_CASE)
                            .find(effectiveText)?.groupValues?.get(1)?.toLongOrNull()
                val parsedMonths =
                    Regex("(\\d{1,2})\\s*cuotas?", RegexOption.IGNORE_CASE)
                        .find(effectiveText)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(2, 60)
                val parsedMonthly =
                    Regex("cuotas?\\D{0,24}(?:Bs\\.?\\s*)?(\\d{2,5})", RegexOption.IGNORE_CASE)
                        .find(effectiveText)?.groupValues?.get(1)?.toLongOrNull()
                val cashMinor = (parsedCash ?: 4_200L) * 100L
                val downMinor = (parsedDown ?: 300L) * 100L
                val months = parsedMonths ?: 12
                val monthlyMinor = (parsedMonthly ?: 415L) * 100L
                val totalFinancedMinor = downMinor + monthlyMinor * months
                val teaRef = computeEffectiveTeaPct(cashMinor = cashMinor, downMinor = downMinor, monthlyMinor = monthlyMinor, months = months)
                add("Cálculo de TEA real: contado ${UnitPriceNormalizer.formatBsComma(cashMinor)} frente a inicial ${UnitPriceNormalizer.formatBsComma(downMinor)} + $months cuotas de ${UnitPriceNormalizer.formatBsComma(monthlyMinor)} (total ${UnitPriceNormalizer.formatBsComma(totalFinancedMinor)}) equivale a una TEA efectiva de $teaRef.")
              }
              if (low.contains("gremial") || low.contains("puesto") || low.contains("mercader") || low.contains("negocio")) {
                val g = snap.gremialSummary
                add("Separación Gremial vs Hogar (separando el capital del negocio del gasto familiar sin duplicar saldos): ventas QR negocio ${UnitPriceNormalizer.formatBsComma(g.grossMerchantSalesMinor)}, reposición mercadería ${UnitPriceNormalizer.formatBsComma(g.merchantRestockCogsMinor)}, margen libre negocio ${UnitPriceNormalizer.formatBsComma(g.netMerchantMarginMinor)}.")
              }
              if (low.contains("alquiler") || low.contains("nombre del dueno") || low.contains("propietario") || low.contains("110") || low.contains("descuento bancario")) {
                add("Regla práctica SIAT Formulario 110 en Bolivia: las facturas de servicios básicos (luz, agua, gas domiciliario) en vivienda alquilada son válidas para el inquilino aunque figure el nombre del propietario si corresponde al domicilio declarado (RND 10-0033-16) y se declaran dentro de los 120 días; además el 13% de crédito fiscal se calcula sobre el monto efectivamente facturado en caja.")
              }
              if (low.contains("en_proceso") || low.contains("cobro doble") || low.contains("anti-quishing") || low.contains("codigos qr falsos") || low.contains("quishing")) {
                add("Protección QR Simple BCB: antes de pagar verificamos la razón social legal del titular real para bloquear cuentas personales disfrazadas de comercio, y si se corta internet durante un pago en estado EN_PROCESO, Zensy bloquea cualquier segundo débito mientras concilia el resultado real durante 70 segundos.")
              }
              if (low.contains("hipervale") || low.contains("qr de diferencia")) {
                val totalMatch = Regex("Bs\\.?\\s*(\\d{2,5}(?:[.,]\\d{1,2})?)", RegexOption.IGNORE_CASE).findAll(effectiveText).toList()
                val diffHint =
                    if (totalMatch.size >= 2) {
                      val a = totalMatch[0].groupValues[1].replace(",", ".").toDoubleOrNull()
                      val b = totalMatch[1].groupValues[1].replace(",", ".").toDoubleOrNull()
                      if (a != null && b != null && a > b) {
                        val diffMinor = Math.round((a - b) * 100.0)
                        " En tu ejemplo, la diferencia exacta a pagar por QR verificado a HIPERMAXI S.A. es ${UnitPriceNormalizer.formatBsComma(diffMinor)}."
                      } else ""
                    } else ""
                add("Hipervale en caja: primero escaneas el código de barras del vale al 100% y, si tu compra excede el monto del vale, pagas solo la diferencia exacta con QR verificado a HIPERMAXI S.A., recibiendo factura SIAT 13% sobre el total de la compra.$diffHint")
              }
              if (currentPerks.isNotEmpty() && (low.contains("bmsc") || low.contains("bnb") || low.contains("bcp") || low.contains("farmaclub") || low.contains("tarjeta"))) {
                add("Beneficios activos en tu sesión (sin guardar números de tarjeta): ${currentPerks.joinToString(", ")}.")
              }
            }.joinToString(" ")
        val deterministicSummary =
            "Soy tu Copiloto Zensy de Economía y Compras del Hogar en ${city.name}. Hoy tienes $atsStr disponibles (Bs 0,00 en custodia) y $siatStr de crédito fiscal 13% SIAT acumulado. $extraDeterministicFacts"
        val (replyEs, engineTag) =
            shopping.aiBrain.generateCopilotConversationalReply(
                city = city,
                userPrompt = effectiveText,
                deterministicFactsEs = deterministicSummary,
                recentTurnsSummaryEs = formatRecentTurns(st),
                allowLlm = true,
            )
        recordRecentTurn(st, effectiveText, replyEs)
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "HOUSEHOLD_COPILOT_ADVICE",
            replyTextEs = replyEs,
            cardKind = "SCOPE_GUIDANCE",
            scopeGuidanceCapabilitiesEs =
                listOf(
                    "Menús familiares con presupuesto: 5 supermercados + ${marketProfile.shortMarketEs} + cenas opcionales por PedidosYa o Yango",
                    "Comparativa de precios en Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market, Farmacorp y Farmacias Chávez",
                    "Vales digitales Hipermaxi, división de gastos en partes iguales y descuentos bancarios",
                    "Revisión de QRs antes de pagar, facturas para tu Formulario 110 y ahorro en luz o cuotas",
                ),
            activePerks = currentPerks,
            suggestedFollowUps = contextualAdviceFollowUps(low, city, st),
            modelEngineUsed = engineTag,
        )
      }

      // 12) Polite Scope Guidance (SB-13 off-topic & SB-16 clinical Rx safety — never rude, always actionable!)
      "OUT_OF_SCOPE_REDIRECT" -> {
        val isClinicalRx = route.outOfScopeKind == "CLINICAL_RX_SB16"
        val reply =
            if (isClinicalRx) {
              "Por tu seguridad, no puedo recetar antibióticos ni medicamentos bajo receta médica; consulta con un médico. Sí puedo ayudarte a comparar productos de venta libre y cuidado personal en Farmacorp y Farmacias Chávez."
            } else {
              "Ese tema está fuera de lo que manejo, pero con gusto te ayudo a comparar precios de supermercados y farmacias, armar el menú de la semana con presupuesto o revisar un QR antes de pagarlo."
            }
        recordRecentTurn(st, effectiveText, reply)
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "OUT_OF_SCOPE_REDIRECT",
            replyTextEs = reply,
            cardKind = "SCOPE_GUIDANCE",
            scopeGuidanceCapabilitiesEs =
                listOf(
                    "Armar tu lista de compras y mostrar dónde sale más económico",
                    "Planificar el menú de la semana sin pasarte de tu presupuesto",
                    "Revisar códigos QR antes de pagar y guardar tus facturas del 13%",
                    "Calcular descuentos de tu banco o dividir gastos de una reunión",
                ),
            activePerks = currentPerks,
            suggestedFollowUps =
                if (isClinicalRx) {
                  listOf(
                      AgentQuickFollowUpDto("Comparar bloqueador solar y vitaminas (venta libre)", "Quiero comprar 1 bloqueador solar y 1 vitamina C"),
                      AgentQuickFollowUpDto("Revisar mi botiquín familiar", "Revisar mi botiquín crónico familiar"),
                  )
                } else {
                  listOf(
                      AgentQuickFollowUpDto("Armar menú semanal con presupuesto", "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos"),
                      AgentQuickFollowUpDto("Comparar precios de despensa básica", "Quiero comprar 1 arroz 5 kg, 1 aceite 2 L, 4 leche PIL y 1 maple de huevos"),
                  )
                },
            modelEngineUsed = route.routerEngineUsed,
        )
      }

      // 13) General Bolivia Finance / Vault / SIAT F-110 Turn (Frontier Copilot prose grounded on deterministic Kotlin figures)
      else -> {
        if (effectiveText.isBlank()) {
          val emptyReply =
              "Hola, soy tu Asistente Zensy. Dime qué quieres comparar en supermercados o farmacias, qué menú semanal armamos, o si buscas perfumes, sillas para tu sala o ideas de amigo secreto."
          return CleanAgentTurnResponseDto(
              turnId = turnId,
              intentKind = "GREETING_PROMPT",
              replyTextEs = emptyReply,
              cardKind = "SCOPE_GUIDANCE",
              activePerks = currentPerks,
              spokenBriefEs = "Hola, soy Zensy. Dime qué quieres comparar, cocinar, decorar o regalar hoy.",
          )
        }
        val scoped = workspace.handleScopedAssistantTurn(userId, effectiveText, aiEnabled = true)
        var finalReply = scoped.replyMarkdown
        var engineUsed = scoped.modelVersionTag
        if (shopping.aiBrain.hasAnyFrontierLlm() && !scoped.blockedByGuardrail) {
          val expectedAmounts = extractBsAmounts(scoped.replyMarkdown)
          val (candidate, frontierTag) =
              shopping.aiBrain.generateCopilotConversationalReply(
                  city = city,
                  userPrompt = effectiveText.ifEmpty { "Resumen de mi dinero" },
                  deterministicFactsEs = scoped.replyMarkdown,
                  recentTurnsSummaryEs = formatRecentTurns(st),
                  allowLlm = true,
              )
          val candidateAmounts = extractBsAmounts(candidate)
          // Strict zero-hallucination guard: only adopt frontier prose if it never invents a foreign Bs amount
          val inventedNewAmount = candidateAmounts.any { it !in expectedAmounts && !it.equals("Bs 0,00", true) && !it.equals("Bs 0.00", true) }
          if (!inventedNewAmount && candidate.isNotBlank()) {
            finalReply = candidate
            engineUsed = frontierTag
          }
        }
        val cleanFinalReply =
            finalReply
                .replace("**", "")
                .replace("`", "")
                .replace("1 solo ledger, 0 subcuentas", "separando negocio y hogar sin duplicar saldos")
                .replace("4-ojos", "doble confirmación")
        recordRecentTurn(st, effectiveText, cleanFinalReply)
        return CleanAgentTurnResponseDto(
            turnId = turnId,
            intentKind = "FINANCE_VAULT_SUMMARY",
            replyTextEs = cleanFinalReply,
            cardKind = "FINANCE_SUMMARY",
            activePerks = synchronized(st) { st.activePerks.toList() },
            suggestedFollowUps = contextualAdviceFollowUps(low, city, st),
            modelEngineUsed = engineUsed,
        )
      }
    }
  }

  private data class MealTurnResolvedParams(
      val days: Int,
      val people: Int,
      val budgetBob: Long?,
      val prompt: String,
      val includeFeria: Boolean,
      val deliveryNights: Int,
      val preferredDeliveryApp: String = "",
      val customFeriaCapMinor: Long?,
      val maximizeFullBudget: Boolean = false,
      val lockedMerchants: Set<String> = emptySet(),
      val dietaryExclusions: Set<String> = emptySet(),
  )

  private fun computeEffectiveTeaPct(cashMinor: Long, downMinor: Long, monthlyMinor: Long, months: Int): String {
    val principal = (cashMinor - downMinor).toDouble()
    if (principal <= 0.0 || months <= 0 || monthlyMinor * months <= principal) return "0,0%"
    var lo = 0.0
    var hi = 2.0
    repeat(48) {
      val mid = (lo + hi) * 0.5
      var pv = 0.0
      for (k in 1..months) pv += monthlyMinor.toDouble() / Math.pow(1.0 + mid, k.toDouble())
      if (pv > principal) lo = mid else hi = mid
    }
    val tea = (Math.pow(1.0 + (lo + hi) * 0.5, 12.0) - 1.0) * 100.0
    return "${BigDecimal.valueOf(tea).setScale(1, RoundingMode.HALF_EVEN).toPlainString().replace(".", ",")}%"
  }

  private fun buildFreshMarketEnvelope(
      city: BoliviaCityCode,
      daysCount: Int,
      peopleCount: Int,
      budgetTargetMinor: Long?,
      enabled: Boolean,
      customFeriaCapMinor: Long? = null,
      hardCapMinor: Long? = null,
  ): FreshMarketEnvelopeDto {
    val profile = CITY_ZONAL_MARKETS[city] ?: CITY_ZONAL_MARKETS.getValue(BoliviaCityCode.SCZ)
    if (!enabled) {
      return FreshMarketEnvelopeDto(
          enabled = false,
          envelopeTitleEs = "Modo 100% Supermercado (sin mercado ni feria)",
          suggestedPaymentModeEs = "Todo cotizado en supermercados con factura SIAT 13%",
          reservedMinor = 0L,
          items = emptyList(),
          guidanceEs = "Toda tu compra —incluyendo papa, verduras, hortalizas y frutas frescas— quedó cotizada 100% dentro del supermercado con factura SIAT 13%.",
          marketNameEs = "",
          priceSourceBadgeEs = "100% Supermercado con factura SIAT 13%",
      )
    }
    val personDays = (daysCount * peopleCount).coerceIn(1, 160).toLong()
    // Base reference quantities & BOB minor prices for 4 people × 7 days (28 person-days -> Bs 310,00 national base)
    val baseTemplates =
        listOf(
            Triple("Papa harinosa y yuca", "4 kg aprox.", 4_000L),
            Triple("Tomate y cebolla fresca", "3 kg aprox.", 3_500L),
            Triple("Zanahoria, locoto y pimentón", "2 kg aprox.", 3_000L),
            Triple("Verduras de sopa y hojas (lechuga, acelga, apio)", "3 atados", 3_500L),
            Triple("Plátano de freír y frutas de estación", "Surtido semanal", 6_500L),
            Triple("Maní crudo, ajo, quirquiña y hierbas", "Condimentos frescos", 3_500L),
            Triple("Pan fresco / marraqueta de panadería zonal", "Pan del día", 7_000L),
        )
    var scaled =
        baseTemplates.map { (name, qty, baseMinor) ->
          val regionalMinor = (baseMinor * profile.regionalIndexBps) / 10_000L
          val rawScaled = ((regionalMinor * personDays) + 14L) / 28L
          val rounded5Bs = ((rawScaled + 250L) / 500L) * 500L
          FreshMarketProduceLineDto(
              nameEs = name,
              quantityLabelEs = if (daysCount <= 2) "Porción $daysCount día(s)" else qty,
              estimatedMinor = rounded5Bs.coerceAtLeast(500L),
          )
        }
    var sumMinor = scaled.sumOf { it.estimatedMinor }
    val pctCap = budgetTargetMinor?.let { ((it * 25L) / 100L).coerceAtLeast(2_000L) }
    val targetCap =
        when {
          customFeriaCapMinor != null -> listOfNotNull(customFeriaCapMinor, hardCapMinor).minOrNull()
          else -> listOfNotNull(pctCap, hardCapMinor).minOrNull()
        }
    if (targetCap != null && targetCap != sumMinor && (customFeriaCapMinor != null || targetCap < sumMinor)) {
      if (targetCap < 1_000L) {
        scaled = emptyList()
        sumMinor = 0L
      } else {
        val capVal: Long = targetCap
        var remaining: Long = capVal
        scaled =
            scaled.mapIndexed { idx, line ->
              val share =
                  if (idx == scaled.lastIndex) remaining.coerceAtLeast(0L)
                  else {
                    val prop = (line.estimatedMinor * capVal) / sumMinor.coerceAtLeast(1L)
                    ((prop / 100L) * 100L).coerceAtMost(remaining)
                  }
              remaining = (remaining - share).coerceAtLeast(0L)
              line.copy(estimatedMinor = share)
            }.filter { it.estimatedMinor > 0L }
        sumMinor = scaled.sumOf { it.estimatedMinor }
      }
    }
    val superEqMinor =
        if (sumMinor > 0L) {
          val denom = (10_000L - profile.feriaDiscountVsSuperBps).coerceAtLeast(5_000L)
          ((sumMinor * 10_000L) / denom / 100L) * 100L
        } else 0L
    val savingVsSuper = (superEqMinor - sumMinor).coerceAtLeast(0L)
    val discountPct = profile.feriaDiscountVsSuperBps / 100
    return FreshMarketEnvelopeDto(
        enabled = true,
        envelopeTitleEs = "Sobre Frescos · ${profile.shortMarketEs} (${UnitPriceNormalizer.formatBsComma(sumMinor)})",
        suggestedPaymentModeEs = "Reserva QR \$imple o efectivo en ${profile.shortMarketEs} (0% custodia Zensy · sin factura SIAT)",
        reservedMinor = sumMinor,
        items = scaled,
        guidanceEs = "${profile.specialtyNoteEs} Ahorro estimado de ${UnitPriceNormalizer.formatBsComma(savingVsSuper)} frente a comprar esas mismas verduras en supermercado (editable con 1 toque).",
        marketNameEs = profile.marketNameEs,
        priceSourceBadgeEs = "Estimado referencial de feria en tu ciudad (ahorras ~$discountPct% frente al supermercado · editable)",
        supermarketEquivalentMinor = superEqMinor,
        estimatedFeriaSavingMinor = savingVsSuper,
    )
  }

  private fun buildDeliveryDinnersEnvelope(
      userId: UserId,
      city: BoliviaCityCode,
      peopleCount: Int,
      daysCount: Int,
      requestedNights: Int,
      budgetTargetMinor: Long?,
      preferredApp: String,
  ): DeliveryDinnersEnvelopeDto {
    if (requestedNights <= 0) return DeliveryDinnersEnvelopeDto(enabled = false)
    val safeNights = requestedNights.coerceIn(1, daysCount.coerceAtLeast(1))
    // Realistic Bolivian family dinner order food subtotal (~Bs 26/person, e.g. Bs 104 for 4 people: broaster/pizza combo)
    var perNightFoodMinor = (peopleCount.toLong() * 2_600L).coerceIn(4_500L, 28_000L)
    val maxDeliveryBudget = budgetTargetMinor?.let { (it * 28L) / 100L }
    if (maxDeliveryBudget != null && perNightFoodMinor * safeNights > maxDeliveryBudget) {
      perNightFoodMinor = ((maxDeliveryBudget / safeNights) - 1_550L).coerceAtLeast(3_500L)
    }
    val rawQuotes = workspace.compareCityDelivery(userId, city, perNightFoodMinor)
    val preferredMatch =
        if (preferredApp.isNotBlank()) {
          rawQuotes.firstOrNull { UnitPriceNormalizer.foldAsciiLower(it.platformName).contains(preferredApp.lowercase()) }
        } else null
    val winnerQuote = preferredMatch ?: rawQuotes.first()
    val platformQuotes =
        rawQuotes.map { q ->
          DeliveryDinnerPlatformQuoteDto(
              platformName = q.platformName,
              foodSubtotalMinor = q.basketMinor,
              deliveryFeeMinor = q.deliveryFeeMinor,
              serviceFeeMinor = q.serviceFeeMinor,
              totalDeliveredMinor = q.totalDeliveredMinor,
              winner = q.platformName == winnerQuote.platformName,
              noteEs = q.noteEs,
          )
        }
    val perNightDelivered = winnerQuote.totalDeliveredMinor
    val reservedTotal = Math.multiplyExact(perNightDelivered, safeNights.toLong())
    val mostExpensive = rawQuotes.maxByOrNull { it.totalDeliveredMinor } ?: winnerQuote
    val appSwitchSavingTotal = (mostExpensive.totalDeliveredMinor - winnerQuote.totalDeliveredMinor) * safeNights.toLong()
    val nightTemplates =
        listOf(
            "Viernes noche · Combo Familiar Pollo Broaster / Brasa con papas y soda (${winnerQuote.platformName})",
            "Sábado noche · Pizza Familiar + Empanadas o Lomitos para $peopleCount sin cocinar (${winnerQuote.platformName})",
            "Domingo noche · Chifa / Salteñas o hamburguesas familiares sin lavar platos (${winnerQuote.platformName})",
            "Miércoles noche · Cena rápida de media semana por ${winnerQuote.platformName}",
        )
    val plannedNights =
        (0 until safeNights).map { idx ->
          "${nightTemplates[idx % nightTemplates.size]} · ${UnitPriceNormalizer.formatBsComma(perNightDelivered)} c/u"
        }
    val tip =
        "Elegimos ${winnerQuote.platformName} (${UnitPriceNormalizer.formatBsComma(perNightDelivered)}/noche puesto en casa" +
            (if (appSwitchSavingTotal > 0L) "; ahorras ${UnitPriceNormalizer.formatBsComma(appSwitchSavingTotal)} vs ${mostExpensive.platformName}" else "") +
            "). Ojo transparencia: los menús en apps suelen tener +15% a +25% de recargo vs. pedir directo por WhatsApp del restaurante o pasar a recoger."
    return DeliveryDinnersEnvelopeDto(
        enabled = true,
        nightsCount = safeNights,
        winningPlatformEs = winnerQuote.platformName,
        perNightFoodMinor = perNightFoodMinor,
        perNightDeliveredMinor = perNightDelivered,
        reservedTotalMinor = reservedTotal,
        plannedNightsEs = plannedNights,
        platformQuotes = platformQuotes,
        pickupVsAppSavingTipEs = tip,
    )
  }

  private fun planHouseholdMealAndBasket(
      turnId: String,
      userId: UserId,
      city: BoliviaCityCode,
      rawPrompt: String,
      daysCount: Int,
      peopleCount: Int,
      budgetBob: Long?,
      includeFreshMarketEnvelope: Boolean,
      deliveryDinnerNights: Int = 0,
      preferredDeliveryApp: String = "",
      customFeriaCapMinor: Long? = null,
      currentPerks: List<String>,
      routerTag: String,
      maximizeFullBudget: Boolean = false,
      lockedMerchants: Set<String> = emptySet(),
      dietaryExclusions: Set<String> = emptySet(),
  ): CleanAgentTurnResponseDto {
    val safeDays = daysCount.coerceIn(1, 14)
    val safePeople = peopleCount.coerceIn(1, 16)
    val budgetTargetMinor = budgetBob?.let { Math.multiplyExact(it.coerceIn(20L, 50_000L), 100L) }

    val deliveryEnvelope =
        buildDeliveryDinnersEnvelope(
            userId = userId,
            city = city,
            peopleCount = safePeople,
            daysCount = safeDays,
            requestedNights = deliveryDinnerNights,
            budgetTargetMinor = budgetTargetMinor,
            preferredApp = preferredDeliveryApp,
        )

    var freshEnvelope =
        buildFreshMarketEnvelope(
            city = city,
            daysCount = safeDays,
            peopleCount = safePeople,
            budgetTargetMinor = budgetTargetMinor,
            enabled = includeFreshMarketEnvelope,
            customFeriaCapMinor = customFeriaCapMinor,
        )

    val structure =
        shopping.aiBrain.generateHouseholdMealStructure(
            city = city,
            daysCount = safeDays,
            peopleCount = safePeople,
            budgetBob = budgetBob,
            includeFreshMarketEnvelope = includeFreshMarketEnvelope,
            rawPrompt = rawPrompt,
            allowLlm = true,
            dietaryExclusions = dietaryExclusions,
        )

    val nonSuperReserved = Math.addExact(freshEnvelope.reservedMinor, deliveryEnvelope.reservedTotalMinor)
    val superBudgetCapMinor =
        budgetTargetMinor?.let { cap -> (cap - nonSuperReserved).coerceAtLeast(5_000L) }

    val plannedBasket =
        shopping.planShoppingBasket(
            userId = userId,
            city = city,
            rawPrompt = rawPrompt,
            explicitItems = structure.supermarketItems,
            occasionOverride = "menu_familiar_${safeDays}d",
            peopleCountOverride = safePeople,
            maxBudgetMinorOverride = superBudgetCapMinor,
            allowLlm = false,
            activePerks = currentPerks,
            maximizeFullBudget = maximizeFullBudget,
            onlySupermarket = !includeFreshMarketEnvelope,
            lockedMerchants = lockedMerchants,
            dietaryExclusions = dietaryExclusions,
        )

    val superEffectiveMinor =
        when (plannedBasket.recommendedStrategy) {
          "SINGLE_STORE" ->
              plannedBasket.bestSingleStore?.effectiveTotalAfterPerksMinor
                  ?: plannedBasket.smartSplit.combinedEffectiveTotalMinor
          else -> plannedBasket.smartSplit.combinedEffectiveTotalMinor
        }
    val superSiat13Minor =
        when (plannedBasket.recommendedStrategy) {
          "SINGLE_STORE" ->
              plannedBasket.bestSingleStore?.siatCredit13Minor
                  ?: plannedBasket.smartSplit.combinedSiatCredit13Minor
          else -> plannedBasket.smartSplit.combinedSiatCredit13Minor
        }

    // Strict deterministic conservation: if super + feria + delivery slightly exceeds cap, trim feria proportionally
    if (budgetTargetMinor != null &&
        freshEnvelope.enabled &&
        Math.addExact(Math.addExact(superEffectiveMinor, freshEnvelope.reservedMinor), deliveryEnvelope.reservedTotalMinor) > budgetTargetMinor) {
      val allowedFeria = (budgetTargetMinor - superEffectiveMinor - deliveryEnvelope.reservedTotalMinor).coerceAtLeast(0L)
      freshEnvelope =
          buildFreshMarketEnvelope(
              city = city,
              daysCount = safeDays,
              peopleCount = safePeople,
              budgetTargetMinor = budgetTargetMinor,
              enabled = true,
              hardCapMinor = allowedFeria,
          )
    }

    val combinedTotalMinor =
        Math.addExact(
            Math.addExact(superEffectiveMinor, freshEnvelope.reservedMinor),
            deliveryEnvelope.reservedTotalMinor,
        )
    val remainingMarginMinor = budgetTargetMinor?.let { it - combinedTotalMinor }
    val budgetSatisfied = budgetTargetMinor == null || combinedTotalMinor <= budgetTargetMinor
    val divisor = (safeDays.toLong() * safePeople.toLong()).coerceAtLeast(1L)
    val perPersonDayMinor = combinedTotalMinor / divisor
    val hipervaleFaceBob =
        (((superEffectiveMinor / 100L) + 25L) / 50L * 50L)
            .toInt()
            .let { if (superEffectiveMinor >= 30_000L) it.coerceIn(300, 10_000) else it.coerceIn(50, 10_000) }

    val st = stateFor(userId)
    synchronized(st) {
      st.lastCardKind = "MEAL_BUDGET_PLAN"
      st.activeItems = plannedBasket.parsedIntent.items.take(15).toMutableList()
      st.activeMaxBudgetMinor = budgetTargetMinor
      st.lastPlan = plannedBasket
      st.hasActiveMealPlan = true
      st.lastMealPrompt = rawPrompt
      st.lastMealDays = safeDays
      st.lastMealPeople = safePeople
      st.lastMealBudgetMinor = budgetTargetMinor
      st.lastIncludeFeria = includeFreshMarketEnvelope
      st.lastDeliveryDinnerNights = deliveryEnvelope.nightsCount
      st.lastPreferredDeliveryApp = preferredDeliveryApp
      st.lastCustomFeriaCapMinor = if (includeFreshMarketEnvelope) customFeriaCapMinor else null
      st.activeMaximizeFullBudget = maximizeFullBudget
      st.activeChannelConstraint = if (includeFreshMarketEnvelope) "HYBRID_WITH_FERIA" else "SUPERMARKET_ONLY"
    }

    // Inject PedidosYa/Yango no-cook dinner slots into the weekly schedule (Friday/Saturday first!)
    val deliveryDayIndices: Set<Int> =
        if (!deliveryEnvelope.enabled) emptySet()
        else {
          val preferredOrder = listOf(5, 6, 7, 3, 4, 2, 1).filter { it <= structure.days.size }
          preferredOrder.take(deliveryEnvelope.nightsCount).toSet()
        }
    var deliverySlotCounter = 0
    val finalDays =
        structure.days.map { d ->
          val dinnerText =
              if (d.dayIndex in deliveryDayIndices) {
                val label =
                    deliveryEnvelope.plannedNightsEs.getOrNull(deliverySlotCounter++)
                        ?: "Cena Delivery sin cocinar (${deliveryEnvelope.winningPlatformEs})"
                "Delivery: $label"
              } else {
                d.dinnerEs
              }
          MealDayPlanDto(d.dayIndex, d.dayLabelEs, d.breakfastEs, d.lunchEs, dinnerText)
        }

    val mealPlanDto =
        HouseholdMealBudgetPlanDto(
            planTitleEs =
                if (deliveryEnvelope.enabled) {
                  "${structure.planTitleEs} + ${deliveryEnvelope.nightsCount} cena(s) ${deliveryEnvelope.winningPlatformEs}"
                } else {
                  structure.planTitleEs
                },
            daysCount = safeDays,
            peopleCount = safePeople,
            budgetTargetMinor = budgetTargetMinor,
            supermarketEffectiveMinor = superEffectiveMinor,
            supermarketSiat13CreditMinor = superSiat13Minor,
            freshMarketEnvelope = freshEnvelope,
            deliveryDinnersEnvelope = deliveryEnvelope,
            combinedHouseholdTotalMinor = combinedTotalMinor,
            remainingBudgetMarginMinor = remainingMarginMinor,
            budgetSatisfied = budgetSatisfied,
            perPersonPerDayMinor = perPersonDayMinor,
            recommendedHipervaleFaceBob = hipervaleFaceBob,
            days = finalDays,
            plannerEngineUsed = "${structure.engineUsed} ($routerTag)",
        )

    val winnerStoreName =
        plannedBasket.bestSingleStore?.merchantDisplayName
            ?: plannedBasket.smartSplit.stores.joinToString(" + ") { it.merchantDisplayName }.ifBlank { "Hipermaxi" }
    val marginClause =
        when {
          remainingMarginMinor != null && remainingMarginMinor >= 0L ->
              " Te quedan ${UnitPriceNormalizer.formatBsComma(remainingMarginMinor)} libres debajo de tu tope de ${UnitPriceNormalizer.formatBsComma(budgetTargetMinor)}."
          remainingMarginMinor != null ->
              " Supera tu tope por ${UnitPriceNormalizer.formatBsComma(-remainingMarginMinor)}; puedes quitar o cambiar productos abajo."
          else -> ""
        }
    val deliveryClause =
        if (deliveryEnvelope.enabled) {
          " y ${deliveryEnvelope.nightsCount} noche(s) de delivery en ${deliveryEnvelope.winningPlatformEs} (${UnitPriceNormalizer.formatBsComma(deliveryEnvelope.reservedTotalMinor)})"
        } else ""
    val splitClause =
        if (freshEnvelope.enabled) {
          "Comprando abarrotes y carnes en $winnerStoreName (${UnitPriceNormalizer.formatBsComma(superEffectiveMinor)}), verduras frescas en ${freshEnvelope.marketNameEs.substringBefore(" (")} (${UnitPriceNormalizer.formatBsComma(freshEnvelope.reservedMinor)})$deliveryClause, el total es ${UnitPriceNormalizer.formatBsComma(combinedTotalMinor)}."
        } else {
          val maxTag = if (maximizeFullBudget && budgetTargetMinor != null) " aprovechando tu presupuesto completo" else ""
          "Modo 100% Supermercado en $winnerStoreName$maxTag (${UnitPriceNormalizer.formatBsComma(superEffectiveMinor)})$deliveryClause: el total es ${UnitPriceNormalizer.formatBsComma(combinedTotalMinor)} (todo con factura SIAT 13%, sin mercado ni feria)."
        }

    val lowerBudgetBob = ((budgetBob ?: (combinedTotalMinor / 100L)) * 85L / 100L / 50L * 50L).coerceAtLeast(350L)
    val shortMarket = CITY_ZONAL_MARKETS[city]?.shortMarketEs ?: "feria"
    val followUps =
        buildList {
          if (budgetTargetMinor != null && !maximizeFullBudget && remainingMarginMinor != null && remainingMarginMinor > 5_000L) {
            add(AgentQuickFollowUpDto("Usar todo mi presupuesto de ${UnitPriceNormalizer.formatBsComma(budgetTargetMinor)}", "Usa toda la plata que te pedí y completa hasta ${budgetTargetMinor / 100} bolivianos"))
          }
          if (!deliveryEnvelope.enabled) {
            add(AgentQuickFollowUpDto("Incluir viernes y sábado por PedidosYa o Yango", "Incluye 2 cenas de viernes y sábado por PedidosYa o Yango sin pasarme del presupuesto"))
          } else {
            add(AgentQuickFollowUpDto("Volver a cocinar todas las cenas en casa", "Quita las cenas de delivery y vuelve a 100% cenas hechas en casa"))
          }
          if (freshEnvelope.enabled) {
            add(AgentQuickFollowUpDto("Comprar todo en $winnerStoreName (sin ir al mercado)", "Solo supermercado, sin mercado ni feria"))
          } else if ("BMSC_SUPER_10" !in currentPerks && (winnerStoreName.contains("Hipermaxi", true) || winnerStoreName.contains("Fidalga", true))) {
            add(AgentQuickFollowUpDto("Aplicar descuento BMSC (-10%) en $winnerStoreName", "Tengo tarjeta BMSC"))
          } else if ("BNB_SUPER_12" !in currentPerks) {
            add(AgentQuickFollowUpDto("Aplicar descuento BNB (-12%) en supermercado", "Tengo tarjeta BNB"))
          }
          add(AgentQuickFollowUpDto("Cubrir el súper con Vale Hipermaxi de Bs $hipervaleFaceBob", "Exprimir mi Hipervale de Bs $hipervaleFaceBob"))
        }.take(4)

    val replyMeal =
        "Aquí tienes tu menú para $safeDays días ($safePeople personas). $splitClause$marginClause Abajo puedes marcar o quitar los ingredientes que ya tienes en casa."
    recordRecentTurn(st, rawPrompt, replyMeal)
    return CleanAgentTurnResponseDto(
        turnId = turnId,
        intentKind = "HOUSEHOLD_MEAL_PLAN",
        replyTextEs = replyMeal,
        cardKind = "MEAL_BUDGET_PLAN",
        appliedPatchesEs = plannedBasket.budgetAdjustmentNotesEs,
        basketPlan = plannedBasket,
        mealPlan = mealPlanDto,
        activePerks = currentPerks,
        suggestedFollowUps = followUps,
        modelEngineUsed = structure.engineUsed,
    )
  }

  private fun contextualAdviceFollowUps(
      lowPrompt: String,
      city: BoliviaCityCode,
      st: UserConversationState,
  ): List<AgentQuickFollowUpDto> {
    val shortMarket = CITY_ZONAL_MARKETS[city]?.shortMarketEs ?: "mercado zonal"
    return when {
      lowPrompt.contains("heladera") || lowPrompt.contains("tengo en casa") || lowPrompt.contains("con lo que tengo") || lowPrompt.contains("cocin") ->
          listOf(
              AgentQuickFollowUpDto("Cotizar lo que me falta en el supermercado", "Quiero comprar 1 arroz 1 kg, 1 aceite 900 ml y 1 salsa de tomate para completar la comida"),
              AgentQuickFollowUpDto("Armar menú de 3 días cuidando el presupuesto", "Ármame un menú familiar para 3 días, familia de 4, presupuesto 450 bolivianos"),
          )
      lowPrompt.contains("kwh") || lowPrompt.contains("dignidad") || lowPrompt.contains("cre") || lowPrompt.contains("delapaz") || lowPrompt.contains("elfec") || lowPrompt.contains("luz") ->
          listOf(
              AgentQuickFollowUpDto("¿Cómo bajar mi consumo debajo de 70 kWh?", "Dame 3 consejos concretos para bajar mi consumo de luz debajo de 70 kWh y no perder la Tarifa Dignidad"),
              AgentQuickFollowUpDto("Ver mis facturas acumuladas para el 13%", "Resumen de mi dinero y facturas del Formulario 110"),
          )
      lowPrompt.contains("tea") || lowPrompt.contains("cuota") || lowPrompt.contains("sin interes") || lowPrompt.contains("financiam") || lowPrompt.contains("electro") ->
          listOf(
              AgentQuickFollowUpDto("Ver cuánto dinero libre tengo hoy", "Resumen de mi dinero disponible hoy"),
              AgentQuickFollowUpDto("¿Cómo evitar cargos ocultos al comprar en cuotas?", "Qué preguntas debo hacer en tienda antes de aceptar 12 cuotas sin interés en Bolivia"),
          )
      lowPrompt.contains("gremial") || lowPrompt.contains("puesto") || lowPrompt.contains("mercader") || lowPrompt.contains("negocio") ->
          listOf(
              AgentQuickFollowUpDto("¿Cuánto puedo pasar del negocio a mi casa hoy?", "Cómo calculo cuánto margen limpio de mi negocio puedo usar para los gastos de mi casa"),
              AgentQuickFollowUpDto("Separar compra de despensa para mi casa", "Ármame un menú familiar para una semana, familia de 4, presupuesto 1200 bolivianos"),
          )
      lowPrompt.contains("pedidosya") || lowPrompt.contains("pedidos ya") || lowPrompt.contains("yango") || lowPrompt.contains("delivery") || lowPrompt.contains("patioservice") ->
          listOf(
              AgentQuickFollowUpDto("Incluir 2 noches de delivery en mi menú semanal", "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos e incluye 2 cenas viernes y sábado por PedidosYa o Yango"),
              AgentQuickFollowUpDto("Comparar pedir por app vs recoger directo", "Cuánto ahorro al mes si pido directo al restaurante en vez de usar apps de delivery"),
          )
      lowPrompt.contains("feria") || lowPrompt.contains("mercado") || lowPrompt.contains("ahorr") ->
          listOf(
              AgentQuickFollowUpDto("Armar menú combinando Súper + $shortMarket", "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos"),
              AgentQuickFollowUpDto("Comparar compra básica de 8 productos en 5 súpers", "Quiero comprar 1 arroz 5 kg, 1 aceite 2 L, 4 leche PIL, 1 maple de huevos, 1 azúcar 1 kg, 2 fideos, 1 harina 1 kg y 1 sal 1 kg"),
          )
      else -> {
        val lastPlan = synchronized(st) { st.lastPlan }
        if (lastPlan != null && lastPlan.lines.isNotEmpty()) {
          basketFollowUps(lastPlan, city, lowPrompt)
        } else {
          listOf(
              AgentQuickFollowUpDto("Comparar lista básica de supermercado", "Quiero comprar 1 arroz 5 kg, 1 aceite 2 L, 4 leche PIL y 1 maple de huevos"),
              AgentQuickFollowUpDto("Armar menú semanal con presupuesto", "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos"),
          )
        }
      }
    }
  }

  private fun basketFollowUps(
      plan: AgenticBasketPlanResponseDto,
      city: BoliviaCityCode,
      rawPrompt: String = "",
      onlySupermarket: Boolean = false,
  ): List<AgentQuickFollowUpDto> {
    val list = mutableListOf<AgentQuickFollowUpDto>()
    val lowPrompt = UnitPriceNormalizer.foldAsciiLower(rawPrompt)
    val shortMarket = CITY_ZONAL_MARKETS[city]?.shortMarketEs ?: "feria"

    // 1. Contextual item-level optimization grounded in the user's ACTUAL lines
    val cocaLine = plan.lines.firstOrNull {
      val q = UnitPriceNormalizer.foldAsciiLower(it.requestedQuery)
      q.contains("coca") && !q.contains("retornable")
    }
    val smallPantryLine = plan.lines.firstOrNull {
      val q = UnitPriceNormalizer.foldAsciiLower(it.requestedQuery)
      (q.contains("arroz") && q.contains("1 kg")) || (q.contains("aceite") && q.contains("900"))
    }
    val topExpensiveLine = plan.lines
        .filter { !it.unpricedInOnlineStores && (it.bestLineSubtotalMinor ?: 0L) > 0L }
        .maxByOrNull { it.bestLineSubtotalMinor ?: 0L }

    when {
      cocaLine != null ->
          list.add(AgentQuickFollowUpDto("Cambiar ${cocaLine.requestedQuery} a retornable para ahorrar", "Cambia Coca-Cola a retornable"))
      smallPantryLine != null ->
          list.add(AgentQuickFollowUpDto("Cambiar ${smallPantryLine.requestedQuery} a formato familiar", "Cambia ${smallPantryLine.requestedQuery} a formato familiar más grande"))
      topExpensiveLine != null && topExpensiveLine.quantity > 1 ->
          list.add(
              AgentQuickFollowUpDto(
                  "Bajar ${topExpensiveLine.requestedQuery} de ${topExpensiveLine.quantity} a ${topExpensiveLine.quantity - 1} unid.",
                  "Quita 1 ${topExpensiveLine.requestedQuery}",
              ))
      topExpensiveLine != null ->
          list.add(
              AgentQuickFollowUpDto(
                  "Quitar ${topExpensiveLine.requestedQuery} (-${UnitPriceNormalizer.formatBsComma(topExpensiveLine.bestLineSubtotalMinor ?: 0L)})",
                  "Quita ${topExpensiveLine.requestedQuery}",
              ))
    }

    // 2. Store / channel choice grounded in actual comparison
    val winner = plan.bestSingleStore ?: plan.smartSplit.stores.firstOrNull()
    if (plan.recommendedStrategy == "SMART_SPLIT_TWO_STORES" && plan.bestSingleStore != null) {
      val s = plan.bestSingleStore
      list.add(
          AgentQuickFollowUpDto(
              "Pedir todo en 1 sola tienda: ${s.merchantDisplayName} (${UnitPriceNormalizer.formatBsComma(s.effectiveTotalAfterPerksMinor)})",
              "Prefiero comprar toda mi lista en un solo pedido en ${s.merchantDisplayName}",
          ))
    } else if (plan.unpricedItemNamesEs.isNotEmpty() && !onlySupermarket) {
      list.add(
          AgentQuickFollowUpDto(
              "Ver cómo comprar ${plan.unpricedItemNamesEs.first()} en $shortMarket",
              "Cómo conviene comprar ${plan.unpricedItemNamesEs.joinToString(", ")} en $shortMarket frente al supermercado",
          ))
    }

    // 3. Bank / club discount ONLY relevant to the actual stores & verticals in THIS basket
    val hasPharmacy = plan.lines.any { it.routedVertical != "SUPERMERCADO" }
    val winnerId = winner?.merchantId ?: "hipermaxi"
    if (hasPharmacy && "FARMACLUB_10" !in plan.activePerks) {
      list.add(AgentQuickFollowUpDto("Aplicar descuento Farmaclub (-10%) en farmacia", "Activa Farmaclub en mi cotización"))
    } else if (winnerId in setOf("hipermaxi", "fidalga") && "BMSC_SUPER_10" !in plan.activePerks) {
      list.add(AgentQuickFollowUpDto("Aplicar descuento Banco Mercantil (-10%) en ${winner?.merchantDisplayName ?: "Hipermaxi"}", "Tengo tarjeta BMSC"))
    } else if (winnerId in setOf("icnorte", "amarket") && "BNB_SUPER_12" !in plan.activePerks) {
      list.add(AgentQuickFollowUpDto("Aplicar descuento Banco Nacional (-12%) en ${winner?.merchantDisplayName ?: "súper"}", "Tengo tarjeta BNB"))
    }

    // 4. Vaquita ONLY when occasion or prompt is actually a group/gathering; otherwise sized Hipervale if Hipermaxi >= Bs 100
    val isGroupOccasion =
        plan.parsedIntent.occasionTag?.let { it.contains("churrasco", true) || it.contains("cumple", true) || it.contains("reunion", true) } == true ||
            listOf("churrasco", "asado", "amigos", "grupo", "cumple", "invitados", "compartir").any { lowPrompt.contains(it) }
    if (isGroupOccasion) {
      val grp = (plan.parsedIntent.peopleCount ?: 8).coerceIn(2, 20)
      list.add(AgentQuickFollowUpDto("Dividir esta compra entre $grp personas", "Divídelo en vaquita entre $grp amigos"))
    } else if (plan.hipervaleEligibleSubtotalMinor >= 10_000L) {
      val sizedBob = (((plan.hipervaleEligibleSubtotalMinor / 100L) + 25L) / 50L * 50L).toInt().coerceIn(100, 5_000)
      list.add(AgentQuickFollowUpDto("Cubrir compra Hipermaxi con Vale de Bs $sizedBob", "Exprimir mi Hipervale de Bs $sizedBob"))
    }

    return list.distinctBy { it.labelEs }.take(3)
  }

  private fun lifestyleFollowUps(plan: LifestyleConciergePlanDto): List<AgentQuickFollowUpDto> =
      when (plan.mode) {
        "PERFUME_SOMMELIER" ->
            listOf(
                AgentQuickFollowUpDto(
                    "Ver opciones parecidas hasta Bs 450",
                    "Quisiera ver perfumes parecidos a este con tope máximo de 450 bolivianos en Cosmet y Dismac",
                ),
                AgentQuickFollowUpDto(
                    "Probar un perfil más dulce o floral",
                    "Quisiera ver perfumes florales y dulces elegantes en Cosmet y Dismac",
                ),
                AgentQuickFollowUpDto(
                    "Ver estuches listos para regalo en Cosmet",
                    "Tengo que regalar un detalle de perfumería o skincare en Cosmet, tengo 220 bolivianos",
                ),
            )
        "ROOM_DECOR_MATCHER" ->
            listOf(
                AgentQuickFollowUpDto(
                    "Ver opciones de sillas hasta Bs 550",
                    "Quisiera sillas que combinen con mi sala con tope de 550 bolivianos en Casaideas y Multicenter",
                ),
                AgentQuickFollowUpDto(
                    "Sumar lámpara y cojines que hagan juego",
                    "Quisiera lámparas, cojines y mesa auxiliar que combinen con mi sala cálida en Casaideas y Multicenter",
                ),
                AgentQuickFollowUpDto(
                    "Ver estilo industrial con cuero caramelo",
                    "Quisiera sillas estilo industrial moderno en cuero caramelo y negro para mi sala en Multicenter y Dismac",
                ),
            )
        else -> {
          val curBob = ((plan.budgetTargetMinor ?: 25_000L) / 100L).coerceAtLeast(80L)
          val lowerBob = (curBob - 80L).coerceAtLeast(100L)
          val higherBob = curBob + 100L
          listOf(
              AgentQuickFollowUpDto(
                  "Ajustar presupuesto a Bs $lowerBob",
                  "Tengo que jugar amigo secreto, le gusta el café, leer y cosas minimalistas, tengo $lowerBob bolivianos",
              ),
              AgentQuickFollowUpDto(
                  "Subir presupuesto a Bs $higherBob",
                  "Tengo que jugar amigo secreto, le gusta el café, la música y el diseño minimalista, tengo $higherBob bolivianos",
              ),
              AgentQuickFollowUpDto(
                  "Cambiar gustos a vino, asado y hogar",
                  "Tengo que jugar amigo secreto, le gusta el vino, hacer asados y decorar su casa, tengo $curBob bolivianos",
              ),
          )
        }
      }

  private fun homeRepairFollowUps(plan: HomeRepairDiagnosisPlanDto): List<AgentQuickFollowUpDto> =
      when (plan.category) {
        "ELECTRICIDAD" ->
            listOf(
                AgentQuickFollowUpDto("Diagnosticar fuga en sifón (plomería)", "Se está goteando el sifón debajo de mi lavaplatos, cotiza repuesto y técnico egXservicios"),
                AgentQuickFollowUpDto("Diagnosticar Aire Acondicionado error E4", "Mi aire acondicionado split tira error E4 y no enfría, cotiza repuesto y técnico egXservicios"),
            )
        "AIRE_ACONDICIONADO" ->
            listOf(
                AgentQuickFollowUpDto("Diagnosticar térmico eléctrico saltado", "Se saltó el térmico del tablero eléctrico de mi casa, cotiza repuesto y electricista egXservicios"),
                AgentQuickFollowUpDto("Diagnosticar fuga bajo el lavaplatos", "Se está goteando el sifón debajo de mi lavaplatos, cotiza repuesto y plomero egXservicios"),
            )
        else ->
            listOf(
                AgentQuickFollowUpDto("Probar diagnóstico eléctrico (térmico)", "Se saltó el térmico del tablero eléctrico de mi casa, cotiza repuesto y electricista egXservicios"),
                AgentQuickFollowUpDto("Probar Aire Acondicionado (error E4)", "Mi aire acondicionado split tira error E4 y no enfría, cotiza repuesto y técnico egXservicios"),
                AgentQuickFollowUpDto("Comparar delivery directo 0% comisión", "Quiero pedir pollo a la brasa familiar por WhatsApp directo 0% comisión vs PedidosYa"),
            )
      }
}
