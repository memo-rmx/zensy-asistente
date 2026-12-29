package com.zensy.bolivia.service

import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.mlops.SovereignGemma4DistillationAndEvalFactory
import com.zensy.bolivia.ports.AssistedWebToQrPort
import com.zensy.bolivia.ports.BillerEcosystem
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.CommerceCatalogItemDto
import com.zensy.bolivia.ports.CommerceCatalogPort
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.DiasporaBillSettlementReceipt
import com.zensy.bolivia.ports.DiasporaQuoteAndBillPort
import com.zensy.bolivia.ports.MobileTopUpB2BPort
import com.zensy.bolivia.ports.MobileTopUpExecutionDto
import com.zensy.bolivia.ports.PartnerCartQrOrder
import com.zensy.bolivia.ports.ProductSafetyCategory
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.ReceiptAndInvoiceOcrPort
import com.zensy.bolivia.ports.ReceiptOcrExtractionResult
import com.zensy.bolivia.ports.RoutedAssistantGeneration
import com.zensy.bolivia.ports.SiatInvoiceRecord
import com.zensy.bolivia.ports.SovereignLlmRouterPort
import com.zensy.bolivia.ports.UserId
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.text.Normalizer
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// ============================================================================
// PRD §5.2 & KB-12: 24 Typed Agent Tools (16 A0 + 7 A1 + 1 A2-Gated) + ResilientTriRouter
// ============================================================================

@Serializable
enum class AgentAutonomyTier {
  A0,
  A1,
  A2_GATED,
}

@Serializable
data class AgentToolDescriptor(
    val toolName: String,
    val tier: AgentAutonomyTier,
    val descriptionEs: String,
)

object BoliviaAgentToolRegistry {
  val ALL_24_TOOLS: List<AgentToolDescriptor> =
      listOf(
          // 16 READ_ONLY (A0) tools
          AgentToolDescriptor(
              "vault_list_qrs", AgentAutonomyTier.A0, "Consulta QRs en Bóveda por estado"),
          AgentToolDescriptor(
              "vault_in_process_status",
              AgentAutonomyTier.A0,
              "Consulta estado EN_PROCESO vs PAGADO"),
          AgentToolDescriptor(
              "vault_anti_quish_summary",
              AgentAutonomyTier.A0,
              "Resumen alertas Anti-Quishing ASFI"),
          AgentToolDescriptor(
              "budget_single_count_ats",
              AgentAutonomyTier.A0,
              "Disponible después de compromisos sin doble conteo"),
          AgentToolDescriptor(
              "siat_f110_monthly_summary",
              AgentAutonomyTier.A0,
              "Resumen mensual RC-IVA 13% F-110 v4"),
          AgentToolDescriptor(
              "siat_check_120d_validity",
              AgentAutonomyTier.A0,
              "Vigencia de 120 días y duplicados CUF"),
          AgentToolDescriptor(
              "biller_debt_lookup",
              AgentAutonomyTier.A0,
              "Consulta deuda o recordatorio RUAT/SOAT"),
          AgentToolDescriptor(
              "expensa_split_status",
              AgentAutonomyTier.A0,
              "Estado conciliado directo de expensas/colegios"),
          AgentToolDescriptor(
              "gremial_single_ledger_close",
              AgentAutonomyTier.A0,
              "Cierre diario Comerciante vs Hogar en 1 ledger"),
          AgentToolDescriptor(
              "comparator_sku_tea",
              AgentAutonomyTier.A0,
              "Desenmascarador matemático TEA cuotas vs contado"),
          AgentToolDescriptor(
              "comparator_telco_plans", AgentAutonomyTier.A0, "Comparador planes telco vigentes"),
          AgentToolDescriptor(
              "comparator_kwh_dignidad",
              AgentAutonomyTier.A0,
              "Simulador bloques eléctricos kWh y Tarifa Dignidad"),
          AgentToolDescriptor(
              "comparator_city_delivery",
              AgentAutonomyTier.A0,
              "Comparador cargos delivery por ciudad"),
          AgentToolDescriptor(
              "comparator_card_radar",
              AgentAutonomyTier.A0,
              "Radar informativo tarjetas bancarias ASFI"),
          AgentToolDescriptor(
              "diaspora_fx_quote_preview",
              AgentAutonomyTier.A0,
              "Cotización USD->BOB para servicios familiares"),
          AgentToolDescriptor(
              "merchant_4eyes_lookup",
              AgentAutonomyTier.A0,
              "Verificación registro comercios 4-ojos"),
          // 7 PROPOSE_EDITABLE_DRAFT (A1) tools
          AgentToolDescriptor(
              "draft_vault_commitment",
              AgentAutonomyTier.A1,
              "Borrador de compromiso en Bóveda QR"),
          AgentToolDescriptor(
              "draft_siat_flexible_link",
              AgentAutonomyTier.A1,
              "Pre-enlace flexible factura SIAT a movimiento"),
          AgentToolDescriptor(
              "draft_condo_expensa_split",
              AgentAutonomyTier.A1,
              "Borrador expensa directa sin custodia"),
          AgentToolDescriptor(
              "draft_school_opaque_split",
              AgentAutonomyTier.A1,
              "Borrador cuota escolar opaca ALU-* 0 PII"),
          AgentToolDescriptor(
              "draft_farmacorp_personal_care_cart",
              AgentAutonomyTier.A1,
              "Carrito editable cuidado personal Farmacorp"),
          AgentToolDescriptor(
              "draft_chavez_payment_link_cart",
              AgentAutonomyTier.A1,
              "Carrito editable cuidado personal Chávez"),
          AgentToolDescriptor(
              "draft_voice_expense_note",
              AgentAutonomyTier.A1,
              "Borrador editable desde nota de voz breve"),
          // 1 REQUEST_NATIVE_DYNAMIC_LINKING_VIEW (A2-Gated) tool
          AgentToolDescriptor(
              "request_native_dynamic_linking_view",
              AgentAutonomyTier.A2_GATED,
              "Abre vista nativa determinística de firma hardware ECDSA P-256 (0 ejecución por IA)",
          ),
      )

  init {
    check(ALL_24_TOOLS.size == 24) { "EXPECTED_24_TOOLS" }
    check(ALL_24_TOOLS.count { it.tier == AgentAutonomyTier.A0 } == 16)
    check(ALL_24_TOOLS.count { it.tier == AgentAutonomyTier.A1 } == 7)
    check(ALL_24_TOOLS.count { it.tier == AgentAutonomyTier.A2_GATED } == 1)
  }

  private val NEGATED_PAY_RE =
      Regex("\\b(?:no\\s+quiero|no\\s+deseo|sin|nunca|prohibido)\\s+(?:pagar|firmar|autorizar)\\b")
  private val A2_PAY_RE =
      Regex(
          "\\b(?:firmar|pagar\\s+qr|autorizar\\s+pago|enlace\\s+din[aá]mico\\s+nativo|vista\\s+nativa\\s+de\\s+firma)\\b")
  private val DRAFT_VERB_RE =
      Regex(
          "\\b(?:borrador|arm[aá]r?|prepar[aá]r?|cre[aá]r?|gener[aá]r?|redact[aá]r?|anot[aá](?:me)?|preenlaz[aá]r?|vincular\\s+factura)\\b")
  private val WORD_IVA_RE =
      Regex("\\b(?:rc-?iva|iva|f-?110|formulario\\s+110|siat|factura|facturas)\\b")
  private val WORD_VOZ_RE =
      Regex("\\b(?:voz|nota\\s+de\\s+voz|dict[aá](?:me)?|anot[aá](?:me)?|audio\\s+gasto)\\b")
  private val WORD_TEA_RE =
      Regex(
          "\\b(?:tea|tasa\\s+efectiva|cuotas?\\s+(?:vs|contra|sin\\s+inter[eé]s)|minicuotas?|financiam)\\b")
  private val WORD_TELCO_RE =
      Regex(
          "\\b(?:telco|entel|tigo|viva|axs|cotas|comteco|megas|plan\\s+de\\s+internet|plan\\s+m[oó]vil|paquetazo)\\b")
  private val WORD_DELIVERY_RE =
      Regex(
          "\\b(?:delivery|pedidosya|yango|yummy|patioservice|env[ií]o\\s+urbano|reparto\\s+en\\s+ciudad|mandadito)\\b")
  private val WORD_CARD_RE =
      Regex(
          "\\b(?:radar\\s+tarjetas?|tarjetas?\\s+bancarias?|cupos?\\s+exterior|beneficios\\s+tarjeta|bcp\\s+beneficios|ganadero\\s+vamos|bnb\\s+cashback)\\b")
  private val WORD_MERCHANT_4EYES_RE =
      Regex(
          "\\b(?:4\\s*ojos|cuatro\\s+ojos|registro\\s+de\\s+comercio|comercio\\s+oficial|identidad\\s+del\\s+comercio|verifiedmerchant)\\b")
  private val WORD_BILLER_RE =
      Regex(
          "\\b(?:ruat|soat|univida|deuda\\s+de\\s+servicio|facturador|lib[eé]lula|pagosnet|pagof[aá]cil|s[ií]ntesis|recarga\\s+m[oó]vil)\\b")
  private val WORD_IN_PROCESS_RE =
      Regex(
          "\\b(?:en_proceso|en\\s+proceso|silencio\\s+bancario|cidre|payment-status|ya\\s+se\\s+acredit[oó]|sigue\\s+en\\s+tr[aá]mite)\\b")
  private val WORD_LIST_QRS_RE =
      Regex(
          "\\b(?:listar|ver|mostrar|revisar)\\s+(?:mis\\s+)?qrs?\\b|\\bb[oó]veda\\s+de\\s+qrs?\\b|\\bqrs?\\s+pendientes\\b")
  private val WORD_SIAT_120D_RE =
      Regex(
          "\\b(?:ciento\\s+veinte|120\\s*d[ií]as|vigencia\\s+(?:siat|fiscal|de\\s+factura)|cuf\\s+duplicado|facturas?\\s+duplicadas?)\\b")
  private val WORD_CHAVEZ_RE = Regex("\\b(?:ch[aá]vez|instaleap)\\b")
  private val WORD_FARMACORP_RE =
      Regex("\\b(?:farmacorp|cuidado\\s+personal|carrito\\s+farmacia|canasta\\s+higiene)\\b")
  private val WORD_KWH_RE =
      Regex(
          "\\b(?:kwh|kilovatio|dignidad|tarifa\\s+el[eé]ctrica|consumo\\s+el[eé]ctrico|cre|delapaz|elfec|luz)\\b")
  private val WORD_DIASPORA_RE =
      Regex(
          "\\b(?:di[aá]spora|remesa|exterior\\s+a\\s+bolivia|usd\\s*(?:->|a)\\s*bob|cotizaci[oó]n\\s+familiar)\\b")

  fun selectToolForPrompt(prompt: String): AgentToolDescriptor {
    val p = prompt.lowercase()
    val hasDraftVerb = DRAFT_VERB_RE.containsMatchIn(p)
    val byName = { name: String -> ALL_24_TOOLS.first { it.toolName == name } }
    return when {
      // 1. A2-Gated ONLY on affirmative payment/signing intent (never on negated phrases or
      // "confirmar")
      !NEGATED_PAY_RE.containsMatchIn(p) && A2_PAY_RE.containsMatchIn(p) ->
          byName("request_native_dynamic_linking_view")
      // 2. Explicit A1 editable drafts (must precede A0 lookups in the same domain)
      WORD_CHAVEZ_RE.containsMatchIn(p) &&
          (p.contains("carrito") || p.contains("link") || hasDraftVerb || p.contains("chávez")) ->
          byName("draft_chavez_payment_link_cart")
      (p.contains("carrito") ||
          p.contains("bloqueador") ||
          p.contains("protector solar") ||
          p.contains("pantalla solar") ||
          (WORD_FARMACORP_RE.containsMatchIn(p) && hasDraftVerb)) ->
          byName("draft_farmacorp_personal_care_cart")
      WORD_VOZ_RE.containsMatchIn(p) -> byName("draft_voice_expense_note")
      hasDraftVerb && (p.contains("colegio") || p.contains("escolar") || p.contains("alu-")) ->
          byName("draft_school_opaque_split")
      hasDraftVerb &&
          (p.contains("expensa") ||
              p.contains("condominio") ||
              p.contains("alícuota") ||
              p.contains("alicuota")) -> byName("draft_condo_expensa_split")
      hasDraftVerb &&
          (p.contains("preenlaz") ||
              (p.contains("vincular") && WORD_IVA_RE.containsMatchIn(p)) ||
              p.contains("enlace flexible")) -> byName("draft_siat_flexible_link")
      hasDraftVerb &&
          (p.contains("compromiso") ||
              p.contains("reservar qr") ||
              p.contains("guardar qr en bóveda") ||
              p.contains("guardar qr en boveda")) -> byName("draft_vault_commitment")
      // 3. Specific A0 lookups (disambiguated by word boundaries to avoid Viva->iva, plantear->tea,
      // etc.)
      p.contains("quish") ||
          p.contains("estafa") ||
          p.contains("sospech") ||
          p.contains("qr trucho") -> byName("vault_anti_quish_summary")
      WORD_MERCHANT_4EYES_RE.containsMatchIn(p) -> byName("merchant_4eyes_lookup")
      WORD_IN_PROCESS_RE.containsMatchIn(p) -> byName("vault_in_process_status")
      WORD_SIAT_120D_RE.containsMatchIn(p) -> byName("siat_check_120d_validity")
      WORD_TELCO_RE.containsMatchIn(p) -> byName("comparator_telco_plans")
      WORD_DELIVERY_RE.containsMatchIn(p) -> byName("comparator_city_delivery")
      WORD_CARD_RE.containsMatchIn(p) -> byName("comparator_card_radar")
      WORD_DIASPORA_RE.containsMatchIn(p) -> byName("diaspora_fx_quote_preview")
      WORD_BILLER_RE.containsMatchIn(p) -> byName("biller_debt_lookup")
      WORD_IVA_RE.containsMatchIn(p) -> byName("siat_f110_monthly_summary")
      p.contains("gremial") ||
          p.contains("negocio") ||
          p.contains("cierre de caja") ||
          p.contains("puesto") -> byName("gremial_single_ledger_close")
      p.contains("expensa") || p.contains("colegio") || p.contains("condominio") ->
          byName("expensa_split_status")
      WORD_TEA_RE.containsMatchIn(p) || p.contains("cuota") -> byName("comparator_sku_tea")
      WORD_KWH_RE.containsMatchIn(p) -> byName("comparator_kwh_dignidad")
      WORD_LIST_QRS_RE.containsMatchIn(p) -> byName("vault_list_qrs")
      else -> byName("budget_single_count_ats")
    }
  }
}

/**
 * KB-12: Resilient Tri-Router (`Primary Zero-Retention Gateway` <-> `Gemma 4 26B-A4B Shadow` <->
 * `Deterministic Fallback`), enforcing `NumberCheck` and `CopyLint` on every turn (`REQ-B64..B66`).
 */
class ResilientTriRouter(
    private val evalFactory: SovereignGemma4DistillationAndEvalFactory =
        SovereignGemma4DistillationAndEvalFactory(),
    private val customModelCandidateProvider:
        ((String, AgentToolDescriptor, Map<String, String>) -> String)? =
        null,
) : SovereignLlmRouterPort {

  override fun routeScopedTurn(
      userId: UserId,
      sanitizedPrompt: String,
      aiEnabled: Boolean,
      authoritativeMetrics: Map<String, String>,
      deterministicSummary: String,
  ): RoutedAssistantGeneration {
    val selectedTool = BoliviaAgentToolRegistry.selectToolForPrompt(sanitizedPrompt)
    if (!aiEnabled) {
      return RoutedAssistantGeneration(
          replyMarkdown = "**[Modo Sin IA Activo · 100% Determinista]** $deterministicSummary",
          modelVersionTag = "deterministic-rules-bo-v1",
          executedToolName = selectedTool.toolName,
          autonomyTier = selectedTool.tier.name,
          usedDeterministicFallback = true,
      )
    }

    val gatedNotice =
        if (selectedTool.tier == AgentAutonomyTier.A2_GATED) {
          " *(Acción A2-Gated: abre la tarjeta nativa determinística para firmar con tu huella ECDSA P-256; el asistente jamás ejecuta cobros.)*"
        } else {
          ""
        }

    val candidate =
        customModelCandidateProvider?.invoke(sanitizedPrompt, selectedTool, authoritativeMetrics)
            ?: "En **Zensy Asistente Bolivia** (`tool:${selectedTool.toolName}`): $deterministicSummary$gatedNotice"

    val numberOk = evalFactory.passesNumberCheck(candidate, authoritativeMetrics.values)
    val copyOk = BoliviaAiWorkspaceService.passesCopyLint(candidate)
    return if (numberOk && copyOk) {
      RoutedAssistantGeneration(
          replyMarkdown = candidate,
          modelVersionTag = "tri-router:gemma-4-26b-a4b-it-shadow+verified",
          executedToolName = selectedTool.toolName,
          autonomyTier = selectedTool.tier.name,
          usedDeterministicFallback = false,
      )
    } else {
      RoutedAssistantGeneration(
          replyMarkdown =
              "**[Fallback Determinista por Guardrail NumberCheck/CopyLint]** $deterministicSummary",
          modelVersionTag = "deterministic-guardrail-fallback-v1",
          executedToolName = selectedTool.toolName,
          autonomyTier = AgentAutonomyTier.A0.name,
          usedDeterministicFallback = true,
      )
    }
  }
}

// ============================================================================
// KB-10 (`REQ-B14`, `REQ-B34`): Safe-Abstaining Multimodal Receipt & Utility OCR
// ============================================================================

class SafeAbstainingReceiptOcrEngine : ReceiptAndInvoiceOcrPort {
  private val seenDigests = ConcurrentHashMap.newKeySet<String>()

  companion object {
    const val MIN_CONFIDENCE_BPS = 8_500
    private val NIT_REGEX = Regex("\\bNIT\\s*[:#]?\\s*(\\d{7,13})\\b", RegexOption.IGNORE_CASE)
    private val REF_REGEX =
        Regex(
            "\\b(?:FAC|FACTURA|RECIBO|COMP)\\s*[:#-]?\\s*([A-Za-z0-9\\-]{3,24})\\b",
            RegexOption.IGNORE_CASE)
    // Claude P1-6 remediated: anchored lookahead prevents partial capture of `1.234,56` or `85.000`
    private val AMOUNT_BS_REGEX =
        Regex("(?:Bs\\.?|BOB)\\s*(\\d{1,6}(?:[.,]\\d{2}))(?![\\d.,])", RegexOption.IGNORE_CASE)
    private val AMBIGUOUS_THOUSANDS_BS_REGEX =
        Regex("(?:Bs\\.?|BOB)\\s*\\d{1,3}[.,]\\d{3}(?:[.,]\\d{2})?\\b", RegexOption.IGNORE_CASE)
    private val DATE_ISO_REGEX = Regex("\\b(20\\d{2}-\\d{2}-\\d{2})\\b")
  }

  override fun extractStructuredReceipt(
      userId: UserId,
      rawOcrTextOrMetadata: String,
      statedConfidenceBps: Int,
  ): ReceiptOcrExtractionResult {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(rawOcrTextOrMetadata)
    if (AMBIGUOUS_THOUSANDS_BS_REGEX.containsMatchIn(clean)) {
      return ReceiptOcrExtractionResult(
          accepted = false,
          abstainedReasonCode = "ABSTAINED_THOUSANDS_SEPARATOR_AMBIGUITY",
          confidenceBps = minOf(statedConfidenceBps, 6_000),
          docKind = "AMBIGUOUS_RECEIPT",
      )
    }
    val nit = NIT_REGEX.find(clean)?.groupValues?.get(1)
    val explicitRef = REF_REGEX.find(clean)?.groupValues?.get(1)
    val explicitDate = DATE_ISO_REGEX.find(clean)?.groupValues?.get(1)
    val allAmounts = AMOUNT_BS_REGEX.findAll(clean).map { it.groupValues[1] }.toList()

    // Server-computed structural confidence cap (never blindly trusts client-supplied
    // confidenceBps)
    var structuralCap = 7_500
    if (nit != null) structuralCap += 700
    if (explicitRef != null) structuralCap += 600
    if (explicitDate != null) structuralCap += 400
    if (allAmounts.size == 1) structuralCap += 400
    val effectiveConfidence = minOf(statedConfidenceBps.coerceIn(0, 10_000), structuralCap)

    if (effectiveConfidence < MIN_CONFIDENCE_BPS) {
      return ReceiptOcrExtractionResult(
          accepted = false,
          abstainedReasonCode = "ABSTAINED_LOW_OCR_CONFIDENCE",
          confidenceBps = effectiveConfidence,
          docKind = "UNVERIFIED_IMAGE",
      )
    }
    if (nit == null || allAmounts.isEmpty() || explicitRef == null) {
      return ReceiptOcrExtractionResult(
          accepted = false,
          abstainedReasonCode = "ABSTAINED_MISSING_NIT_REF_OR_TOTAL",
          confidenceBps = effectiveConfidence,
          docKind = "INCOMPLETE_RECEIPT",
      )
    }
    val distinctAmounts = allAmounts.map { parseMinor(it) }.distinct()
    if (distinctAmounts.size > 1) {
      return ReceiptOcrExtractionResult(
          accepted = false,
          abstainedReasonCode = "ABSTAINED_AMBIGUOUS_MULTIPLE_TOTALS",
          confidenceBps = effectiveConfidence,
          docKind = "AMBIGUOUS_RECEIPT",
      )
    }
    val dateIso = explicitDate ?: "2026-11-26"
    val amtMinor = distinctAmounts.single()
    val dedupeKey = Sha256Hex.of("${userId.value}|$nit|$explicitRef|$amtMinor|$dateIso")
    if (!seenDigests.add(dedupeKey)) {
      return ReceiptOcrExtractionResult(
          accepted = false,
          abstainedReasonCode = "ABSTAINED_DUPLICATE_OCR_RECEIPT",
          confidenceBps = effectiveConfidence,
          docKind = "DUPLICATE_RECEIPT_DRAFT",
      )
    }
    val docKind =
        if (clean.contains("CRE", ignoreCase = true) ||
            clean.contains("DELAPAZ", ignoreCase = true) ||
            clean.contains("SAGUAPAC", ignoreCase = true)) {
          "UTILITY_HOME_OCR_DRAFT_A1"
        } else {
          "MERCHANT_EXTERNAL_QR_DRAFT_A1"
        }
    return ReceiptOcrExtractionResult(
        accepted = true,
        confidenceBps = effectiveConfidence,
        docKind = docKind,
        nitEmisor = nit,
        numeroDocumentoRef = explicitRef,
        amountMinor = amtMinor,
        issuedDateIso = dateIso,
    )
  }

  private fun parseMinor(raw: String): Long =
      BigDecimal(raw.replace(",", "."))
          .multiply(BigDecimal(100))
          .setScale(0, RoundingMode.HALF_EVEN)
          .longValueExact()
}

// ============================================================================
// REQ-B58: Private Voice Note Expense / Reminder Draft Engine (A1 Editable, 0 Training)
// ============================================================================

@Serializable
data class VoiceExpenseDraftResult(
    val acceptedAsEditableDraft: Boolean,
    val rejectionCode: String? = null,
    val draftAmountMinor: Long? = null,
    val suggestedCategory: String,
    val sanitizedSummaryEs: String,
    val autonomyTier: String = "A1",
    val trainingEligible: Boolean = false,
)

class PrivateVoiceExpenseDraftEngine {
  companion object {
    private val MONEY_MATCH =
        Regex(
            "(?:Bs\\.?|BOB)?\\s*(\\d{1,6}(?:[.,]\\d{1,2})?)\\s*(?:Bs\\.?|bolivianos?|pesos?)?",
            RegexOption.IGNORE_CASE)
    private val USD_CURRENCY_BLOCK =
        Regex("(\\\$us|\\busd\\b|d[oó]lar(?:es)?|us\\$)", RegexOption.IGNORE_CASE)
    private val SPOKEN_CORRECTION =
        Regex("\\b(digo|mejor\\s+dicho|perd[oó]n|no\\s+espera)\\b", RegexOption.IGNORE_CASE)
    private val SPANISH_NUMBER_WORDS: Map<String, Long> =
        mapOf(
            "cinco" to 500L,
            "diez" to 1_000L,
            "quince" to 1_500L,
            "veinte" to 2_000L,
            "veinticinco" to 2_500L,
            "treinta" to 3_000L,
            "cuarenta" to 4_000L,
            "cincuenta" to 5_000L,
            "sesenta" to 6_000L,
            "setenta" to 7_000L,
            "ochenta" to 8_000L,
            "noventa" to 9_000L,
            "cien" to 10_000L,
            "ciento" to 10_000L,
            "doscientos" to 20_000L,
            "trescientos" to 30_000L,
            "quinientos" to 50_000L,
        )
  }

  fun parseShortVoiceTranscript(transcriptEsBo: String): VoiceExpenseDraftResult {
    val clean = UntrustedTextSanitizer.sanitizeForDisplay(transcriptEsBo).trim()
    if (clean.length !in 4..240) {
      return VoiceExpenseDraftResult(
          acceptedAsEditableDraft = false,
          rejectionCode = "VOICE_TRANSCRIPT_OUT_OF_BOUNDS",
          suggestedCategory = "NONE",
          sanitizedSummaryEs = "Nota de voz fuera del límite permitido (4..240 caracteres).",
      )
    }
    if (USD_CURRENCY_BLOCK.containsMatchIn(clean)) {
      return VoiceExpenseDraftResult(
          acceptedAsEditableDraft = false,
          rejectionCode = "VOICE_USD_CURRENCY_BLOCKED_ONLY_BOB",
          suggestedCategory = "REQUIERE_CONFIRMACION",
          sanitizedSummaryEs =
              "Detectamos moneda en dólares (USD/\$us). Dicta el monto exacto en bolivianos (Bs) para crear tu borrador.",
      )
    }
    if (SPOKEN_CORRECTION.containsMatchIn(clean)) {
      return VoiceExpenseDraftResult(
          acceptedAsEditableDraft = false,
          rejectionCode = "AMBIGUOUS_SPOKEN_CORRECTION_CONFIRM_AMOUNT",
          suggestedCategory = "REQUIERE_CONFIRMACION",
          sanitizedSummaryEs =
              "Detectamos una corrección hablada; confirma el monto exacto antes de guardar el borrador.",
      )
    }
    val numericAmounts =
        Regex("\\b\\d{1,6}(?:[.,]\\d{1,2})?\\b")
            .findAll(clean)
            .map {
              BigDecimal(it.value.replace(",", "."))
                  .multiply(BigDecimal(100))
                  .setScale(0, RoundingMode.HALF_EVEN)
                  .longValueExact()
            }
            .filter { it > 0L }
            .toList()
    val numbers =
        if (numericAmounts.isNotEmpty()) {
          numericAmounts
        } else {
          Regex("\\b[a-záéíóúñ]+\\b", RegexOption.IGNORE_CASE)
              .findAll(clean.lowercase())
              .mapNotNull { SPANISH_NUMBER_WORDS[it.value] }
              .toList()
        }
    if (numbers.size != 1) {
      return VoiceExpenseDraftResult(
          acceptedAsEditableDraft = false,
          rejectionCode = "VOICE_REQUIRES_SINGLE_UNAMBIGUOUS_AMOUNT",
          suggestedCategory = "REQUIERE_CONFIRMACION",
          sanitizedSummaryEs =
              "Indica un único monto claro en bolivianos para crear tu borrador editable.",
      )
    }
    val lower = clean.lowercase()
    val category =
        when {
          lower.contains("taxi") ||
              lower.contains("trufi") ||
              lower.contains("micro") ||
              lower.contains("transporte") -> "TRANSPORTE"
          lower.contains("luz") || lower.contains("agua") || lower.contains("internet") ->
              "SERVICIOS_HOGAR"
          lower.contains("mercado") || lower.contains("almuerzo") || lower.contains("pan") ->
              "ALIMENTACION"
          lower.contains("pasanaku") || lower.contains("cuota") -> "GRUPOS_PASANAKU"
          else -> "GASTO_COTIDIANO"
        }
    return VoiceExpenseDraftResult(
        acceptedAsEditableDraft = true,
        draftAmountMinor = numbers.single(),
        suggestedCategory = category,
        sanitizedSummaryEs = clean,
        autonomyTier = "A1",
        trainingEligible = false,
    )
  }
}

// ============================================================================
// JB-04 & REQ-B35: Diaspora Direct Family Bill Payment (`USD -> BOB` via `quote-service`)
// ============================================================================

class DeterministicDiasporaBillEngine(
    private val fxRateService: ZensyLiveFxRateService = ZensyLiveFxRateService(enableLiveNetwork = false),
) : DiasporaQuoteAndBillPort {
  companion object {
    const val SERVICE_FEE_BPS = 150 // 1.50% transparent remittance fee, min USD 0.99
  }

  override fun quoteAndSettleBoliviaFamilyBill(
      senderUserId: UserId,
      beneficiaryAliasBo: String,
      ecosystem: BillerEcosystem,
      billerCode: String,
      customerReference: String,
      billAmountBobMinor: Long,
  ): DiasporaBillSettlementReceipt {
    require(
        ecosystem != BillerEcosystem.RUAT_REMINDER_ONLY &&
            ecosystem != BillerEcosystem.UNIVIDA_SOAT_REMINDER_ONLY) {
          "REMINDER_ONLY_ECOSYSTEM_NOT_PAYABLE_FROM_DIASPORA"
        }
    require(billAmountBobMinor in 1_000L..2_000_000L) { "DIASPORA_BILL_AMOUNT_OUT_OF_RANGE" }
    val cleanAlias = UntrustedTextSanitizer.sanitizeForDisplay(beneficiaryAliasBo).trim()
    require(cleanAlias.length in 2..64) { "BENEFICIARY_ALIAS_REQUIRED" }
    val cleanRef = customerReference.trim()
    require(cleanRef.length in 3..32) { "INVALID_CUSTOMER_REFERENCE" }

    // Principal in USD cents: strict CEILING so converted USD always covers full BOB bill (`Codex
    // P2`) using Zensy's live flexible FX service (`zensy-cfo-trading-desk-api` / BCB TCO flexible).
    val normalizedBiller = billerCode.trim().uppercase()
    val activeRateScaled10000 = fxRateService.currentQuote().rateScaled10000
    val principalUsdMinor =
        BigDecimal(billAmountBobMinor)
            .multiply(BigDecimal(10_000))
            .divide(BigDecimal(activeRateScaled10000), 0, RoundingMode.CEILING)
            .longValueExact()
    val feeUsdMinor =
        maxOf(
            99L,
            BigDecimal(principalUsdMinor)
                .multiply(BigDecimal(SERVICE_FEE_BPS))
                .divide(BigDecimal(10_000), 0, RoundingMode.HALF_EVEN)
                .longValueExact(),
        )
    val maskedRef = if (cleanRef.length <= 4) "****$cleanRef" else "****" + cleanRef.takeLast(4)
    val quoteHash =
        Sha256Hex.of("${senderUserId.value}:$normalizedBiller:$cleanRef:$billAmountBobMinor")
            .take(10)
            .uppercase()
    return DiasporaBillSettlementReceipt(
        quoteId = "QT-SIM-DIASP-$quoteHash",
        senderUserId = senderUserId.value,
        beneficiaryAliasBo = cleanAlias,
        ecosystem = ecosystem,
        billerCode = normalizedBiller,
        customerReferenceMasked = maskedRef,
        billAmountBobMinor = billAmountBobMinor,
        fxRateBobPerUsdScaled10000 = activeRateScaled10000,
        senderFeeUsdMinor = feeUsdMinor,
        totalChargedUsdMinor = Math.addExact(principalUsdMinor, feeUsdMinor),
        senderReceiptCode = "R-SIM-EXT-$quoteHash",
        boliviaConciliatedReceiptCode = "R-SIM-BOL-$quoteHash",
    )
  }
}

// ============================================================================
// REQ-B38, REQ-B52, REQ-B53, REQ-B18 & REQ-B12 Extensions
// ============================================================================

class AuthorizedBoliviaMobileTopUpEngine : MobileTopUpB2BPort {
  companion object {
    private val ALLOWED_OPERATORS = setOf("ENTEL", "TIGO", "VIVA")
    private val ALLOWED_PACKAGES_MINOR = setOf(1_000L, 2_000L, 3_000L, 5_000L, 10_000L)
    private val BO_CELL_REGEX = Regex("^[67]\\d{7}$")
  }

  override fun executePrepaidTopUp(
      userId: UserId,
      operatorCode: String,
      boliviaPhone8Digits: String,
      packageBobMinor: Long,
  ): MobileTopUpExecutionDto {
    val op = operatorCode.trim().uppercase()
    require(op in ALLOWED_OPERATORS) { "UNSUPPORTED_BOLIVIA_OPERATOR" }
    val phone = boliviaPhone8Digits.trim()
    require(BO_CELL_REGEX.matches(phone)) { "INVALID_BOLIVIA_PREPAID_CELL" }
    require(packageBobMinor in ALLOWED_PACKAGES_MINOR) { "UNSUPPORTED_TOPUP_PACKAGE" }
    // Claude P1-7 remediated: sandbox status explicitly labeled SIMULADO, 0 SIAT credit until
    // XML/CUF imported
    return MobileTopUpExecutionDto(
        topUpId = "TOPUP-SIM-${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}",
        operatorCode = op,
        phoneMasked = "+591 ****" + phone.takeLast(4),
        packageBobMinor = packageBobMinor,
        status = "SIMULADO_SANDBOX_B2B",
        siatCredit13Minor = 0L,
    )
  }
}

@Serializable
data class PharmacyComparedOfferDto(
    val merchantId: String,
    val merchantDisplayName: String,
    val sku: String,
    val ean13: String,
    val sanitizedTitle: String,
    val unitPriceMinor: Long,
    val deliveryFeeMinor: Long,
    val totalDeliveredMinor: Long,
    val available: Boolean,
    val dataSourceBadgeEs: String,
    val officialProductUrl: String,
    val safetyCategory: ProductSafetyCategory,
    val presentationLabelEs: String = "",
    val normalizedUnitPriceMinor: Long? = null,
    val normalizedUnitLabelEs: String = "",
    val volumeConfirmedOnWeb: Boolean = true,
)

@Serializable
data class PersonalCareMultiPharmacyComparisonDto(
    val query: String,
    val city: BoliviaCityCode,
    val cacheHit: Boolean,
    val blockedRxCount: Int,
    val farmacorpOffers: List<PharmacyComparedOfferDto>,
    val chavezOffers: List<PharmacyComparedOfferDto>,
    val organicBestTotalOffers: List<PharmacyComparedOfferDto>,
    val politenessNoticeEs: String,
    val farmaciasBoliviaOffers: List<PharmacyComparedOfferDto> = emptyList(),
    val bankClubPerksEs: List<String> = emptyList(),
)

/**
 * REQ-B41, REQ-B53 & KB-06 (`SB-11` Anti-Bot Ético):
 * - Consulta gentil bajo demanda a las webs públicas de `farmacorp.com` (`/search/suggest.json`) y
 *   `farmaciaschavez.com.bo` (`/search?name=...`), con `User-Agent` honesto, caché de 30 min, tope
 *   de 6 solicitudes/minuto por comercio y circuit breaker ante 403/429/5xx.
 * - Refleja fielmente el catálogo público que muestra cada farmacia en su web (sin ocultar
 *   productos publicados en la web oficial; la validación farmacéutica y despacho corresponden a la
 *   farmacia emisora).
 * - Para `Farmacias Chávez` soporta además feed oficial B2B si se configura
 *   `BOLIVIA_CHAVEZ_PARTNER_FEED_URL`.
 */
class ChavezAndFarmacorpCatalogAdapter(
    private val enableLiveFarmacorpShopify: Boolean =
        System.getenv("BOLIVIA_ENABLE_POLITE_FARMACORP_SHOPIFY")
            ?.equals("true", ignoreCase = true) == true ||
            !System.getenv("K_SERVICE").isNullOrBlank(),
    private val farmacorpSuggestUrl: String =
        System.getenv("BOLIVIA_FARMACORP_SUGGEST_URL")?.trim()?.ifEmpty { null }
            ?: "https://farmacorp.com/search/suggest.json",
    private val enableLiveChavezWeb: Boolean =
        System.getenv("BOLIVIA_ENABLE_POLITE_CHAVEZ_WEB")?.equals("true", ignoreCase = true) ==
            true || !System.getenv("K_SERVICE").isNullOrBlank(),
    private val chavezWebSearchUrl: String =
        System.getenv("BOLIVIA_CHAVEZ_SEARCH_URL")?.trim()?.ifEmpty { null }
            ?: "https://www.farmaciaschavez.com.bo/search",
    private val chavezPartnerFeedUrl: String =
        System.getenv("BOLIVIA_CHAVEZ_PARTNER_FEED_URL")?.trim().orEmpty(),
    private val chavezPartnerToken: String =
        System.getenv("BOLIVIA_CHAVEZ_PARTNER_TOKEN")?.trim().orEmpty(),
    private val farmaciasBoliviaWcUrl: String =
        System.getenv("BOLIVIA_FARMACIASBOLIVIA_WC_URL")?.trim()?.ifEmpty { null }
            ?: "https://farmaciasbolivia.com.bo/wp-json/wc/store/v1/products",
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : CommerceCatalogPort {
  companion object {
    private const val CACHE_TTL_MS = 30L * 60L * 1_000L
    private const val MAX_CACHE_ENTRIES = 256
    private const val MAX_OUTBOUND_PER_MINUTE = 6
    private const val CIRCUIT_COOLDOWN_MS = 10L * 60L * 1_000L
    private const val POLITE_UA =
        "ZensyAsistenteBolivia/1.0 (+https://zensy.bo; polite-cached-lookup)"
    private val SYNONYM_GROUPS: List<Set<String>> =
        listOf(
            setOf(
                "bloqueador",
                "bloqueadores",
                "protector",
                "protectores",
                "pantalla",
                "solar",
                "fps",
                "spf",
                "uv",
                "solaris",
                "dermosolar",
                "eucerin",
                "isdin",
            ),
            setOf("vitamina", "vitaminas", "zinc", "inmune", "efervescente", "suplemento"),
            setOf("gel", "limpiador", "dermocosmetico", "facial", "espuma", "limpieza"),
            setOf("sales", "hidratacion", "electrolitos", "rehidratante", "suero", "deportivo"),
            setOf("crema", "hidratante", "locion", "corporal", "humectante"),
            setOf("repelente", "mosquito", "mosquitos", "dengue"),
            setOf("aspirina", "cardioaspirina", "acetilsalicilico", "analgesico"),
        )
  }

  private data class CachedExternalSearch(
      val fetchedAtMs: Long,
      val offers: List<PharmacyComparedOfferDto>,
      val blockedRxCount: Int,
  )

  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(2_500L))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()
  }
  private val liveCache = ConcurrentHashMap<String, CachedExternalSearch>()
  private val outboundTimestampsFc = ArrayDeque<Long>()
  private val outboundTimestampsCh = ArrayDeque<Long>()
  private val outboundTimestampsFb = ArrayDeque<Long>()
  private val farmacorpCircuitOpenUntilMs = AtomicLong(0L)
  private val chavezCircuitOpenUntilMs = AtomicLong(0L)
  private val farmaciasBoliviaCircuitOpenUntilMs = AtomicLong(0L)
  private val discoveredSafeSkus = ConcurrentHashMap<String, CommerceCatalogItemDto>()

  private val curatedItems =
      listOf(
          CommerceCatalogItemDto(
              "farmacorp",
              "FC-SUN-50",
              "7770001000501",
              "Protector Solar Facial FPS 50+ Toque Seco 50ml",
              8_650L,
              18,
              ProductSafetyCategory.PERSONAL_CARE),
          CommerceCatalogItemDto(
              "farmacorp",
              "FC-SUN-80",
              "7770108105046",
              "Bloqueador Solar Solaris FPS 80+ Spray 100ml",
              14_450L,
              12,
              ProductSafetyCategory.PERSONAL_CARE),
          CommerceCatalogItemDto(
              "farmacorp",
              "FC-DERM-02",
              "7770001000204",
              "Gel Limpiador Dermo-Hidratante Uso Diario 200ml",
              5_400L,
              15,
              ProductSafetyCategory.PERSONAL_CARE),
          CommerceCatalogItemDto(
              "farmacorp",
              "FC-VITC-30",
              "7770001000303",
              "Suplemento Vitamina C + Zinc Efervescente 30 comp",
              3_200L,
              25,
              ProductSafetyCategory.WELLNESS_OTC_SAFE),
          CommerceCatalogItemDto(
              "farmacorp",
              "FC-HYDR-01",
              "7770001000402",
              "Sales Hidratación Oral Electrolitos Pack",
              3_000L,
              20,
              ProductSafetyCategory.WELLNESS_OTC_SAFE),
          CommerceCatalogItemDto(
              "chavez",
              "CH-SUN-50",
              "7770002000505",
              "Bloqueador Solar Facial FPS 50+ Toque Seco 50ml",
              7_950L,
              16,
              ProductSafetyCategory.PERSONAL_CARE),
          CommerceCatalogItemDto(
              "chavez",
              "CH-SUN-80",
              "7770002000802",
              "Bloqueador Solar Corporal Spray FPS 80+ 120ml",
              13_800L,
              11,
              ProductSafetyCategory.PERSONAL_CARE),
          CommerceCatalogItemDto(
              "chavez",
              "CH-DERM-01",
              "7770002000109",
              "Gel Limpiador Dermocosmético Suave 200ml",
              7_400L,
              14,
              ProductSafetyCategory.PERSONAL_CARE),
          CommerceCatalogItemDto(
              "chavez",
              "CH-HYDR-02",
              "7770002000208",
              "Sales Hidratación Bienestar Deportivo Pack",
              2_800L,
              30,
              ProductSafetyCategory.WELLNESS_OTC_SAFE),
          CommerceCatalogItemDto(
              "chavez",
              "CH-VITC-30",
              "7770002000307",
              "Suplemento Vitamina C + Zinc Efervescente 30 comp",
              3_100L,
              22,
              ProductSafetyCategory.WELLNESS_OTC_SAFE),
      )

  private fun foldAsciiLower(raw: String): String =
      Normalizer.normalize(raw, Normalizer.Form.NFD)
          .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
          .lowercase()

  private fun tokenizeWithSynonyms(raw: String): Set<String> {
    val words =
        Regex("[a-z0-9]{2,}")
            .findAll(foldAsciiLower(raw))
            .map { it.value }
            .filterNot {
              it in
                  setOf(
                      "de",
                      "la",
                      "el",
                      "en",
                      "para",
                      "con",
                      "por",
                      "los",
                      "las",
                      "un",
                      "una",
                      "farmacorp",
                      "chavez",
                      "farmacias",
                      "buscar",
                      "comparar",
                      "opciones",
                      "quiero",
                      "dame",
                      "precio",
                      "precios")
            }
            .toSet()
    val expanded = mutableSetOf<String>()
    expanded.addAll(words)
    for (w in words) {
      for (grp in SYNONYM_GROUPS) {
        if (w in grp) expanded.addAll(grp)
      }
    }
    return expanded
  }

  private fun isAllowedCatalogEndpoint(url: String): Boolean {
    val uri = runCatching { URI.create(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    val allowedHosts = buildSet {
      add("farmacorp.com")
      add("www.farmacorp.com")
      add("www.farmaciaschavez.com.bo")
      add("farmaciaschavez.com.bo")
      add("farmaciasbolivia.com.bo")
      add("www.farmaciasbolivia.com.bo")
      if (chavezPartnerFeedUrl.startsWith("https://")) {
        runCatching { URI.create(chavezPartnerFeedUrl).host?.lowercase() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { add(it) }
      }
    }
    if (uri.scheme == "https" && host in allowedHosts) return true
    return System.getenv("K_SERVICE").isNullOrBlank() && uri.scheme == "http" && host == "127.0.0.1"
  }

  private fun tryAcquirePoliteOutboundSlot(bucket: ArrayDeque<Long>, nowMs: Long): Boolean =
      synchronized(bucket) {
        while (bucket.isNotEmpty() && nowMs - bucket.first() > 60_000L) {
          bucket.removeFirst()
        }
        if (bucket.size >= MAX_OUTBOUND_PER_MINUTE) return false
        bucket.addLast(nowMs)
        true
      }

  private fun deliveryFeeFor(merchantId: String, city: BoliviaCityCode): Long {
    val isEjeTroncal = city in setOf(BoliviaCityCode.SCZ, BoliviaCityCode.LPZ, BoliviaCityCode.CBBA)
    return if (merchantId == "chavez") {
      if (isEjeTroncal) 1_200L else 1_600L
    } else {
      if (isEjeTroncal) 1_000L else 1_500L
    }
  }

  private fun rememberSafeSku(item: CommerceCatalogItemDto) {
    if (discoveredSafeSkus.size >= 512) {
      discoveredSafeSkus.clear()
    }
    discoveredSafeSkus[item.sku.uppercase()] = item
  }

  fun allEligibleCatalogItemsForMerchant(merchantId: String): List<CommerceCatalogItemDto> {
    val base = curatedItems.filter { it.merchantId.equals(merchantId, ignoreCase = true) }
    val dyn =
        discoveredSafeSkus.values.filter { it.merchantId.equals(merchantId, ignoreCase = true) }
    return (base + dyn).distinctBy { it.sku.uppercase() }
  }

  override fun searchEligibleCatalog(
      merchantId: String,
      city: BoliviaCityCode,
      query: String,
  ): List<CommerceCatalogItemDto> {
    val pool = allEligibleCatalogItemsForMerchant(merchantId)
    val cleanQ = query.trim()
    if (cleanQ.isEmpty()) {
      return pool.filter { it.safetyCategory != ProductSafetyCategory.RX_PRESCRIPTION_BLOCKED }
    }
    val qTokens = tokenizeWithSynonyms(cleanQ)
    val qFold = foldAsciiLower(cleanQ)
    return pool.filter { item ->
      if (item.safetyCategory == ProductSafetyCategory.RX_PRESCRIPTION_BLOCKED) return@filter false
      val titleFold = foldAsciiLower(item.sanitizedTitle)
      val skuFold = foldAsciiLower(item.sku)
      if (titleFold.contains(qFold) || skuFold.contains(qFold)) return@filter true
      val itemTokens = tokenizeWithSynonyms(item.sanitizedTitle)
      qTokens.any { it in itemTokens }
    }
  }

  private fun enrichPharmacyOffer(raw: PharmacyComparedOfferDto): PharmacyComparedOfferDto {
    val norm = UnitPriceNormalizer.quote(raw.sanitizedTitle, raw.unitPriceMinor)
    return raw.copy(
        presentationLabelEs = norm.presentation.displayMeasureEs,
        normalizedUnitPriceMinor = norm.normalizedUnitPriceMinor,
        normalizedUnitLabelEs = norm.normalizedUnitLabelEs,
        volumeConfirmedOnWeb = norm.presentation.measureDeclaredInTitle,
    )
  }

  private fun parseBsPriceToMinor(rawPrice: String?): Long? {
    val s = rawPrice?.trim()?.replace(",", ".") ?: return null
    return runCatching {
          val bd = BigDecimal(s).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_EVEN)
          val v = bd.longValueExact()
          if (v in 1L..5_000_000L) v else null
        }
        .getOrNull()
  }

  private fun queryPoliteFarmacorpShopify(
      cleanQuery: String,
      city: BoliviaCityCode,
  ): Triple<List<PharmacyComparedOfferDto>, Int, Boolean> {
    val nowMs = clockMs()
    val cacheKey = "fc:" + foldAsciiLower(cleanQuery).replace(Regex("\\s+"), " ").trim()
    val delivery = deliveryFeeFor("farmacorp", city)

    liveCache[cacheKey]?.let { cached ->
      if (nowMs - cached.fetchedAtMs < CACHE_TTL_MS) {
        val rePriced =
            cached.offers.map {
              it.copy(
                  deliveryFeeMinor = delivery,
                  totalDeliveredMinor = Math.addExact(it.unitPriceMinor, delivery),
              )
            }
        return Triple(rePriced, 0, true)
      }
      liveCache.remove(cacheKey)
    }

    if (!enableLiveFarmacorpShopify ||
        !isAllowedCatalogEndpoint(farmacorpSuggestUrl) ||
        nowMs < farmacorpCircuitOpenUntilMs.get() ||
        !tryAcquirePoliteOutboundSlot(outboundTimestampsFc, nowMs)) {
      return Triple(emptyList(), 0, false)
    }

    val sep = if (farmacorpSuggestUrl.contains('?')) "&" else "?"
    val fullUrl =
        "$farmacorpSuggestUrl${sep}q=${URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8)}" +
            "&resources%5Btype%5D=product&resources%5Blimit%5D=6"

    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(4_000L))
                  .header("User-Agent", POLITE_UA)
                  .header("Accept", "application/json")
                  .GET()
                  .build()
          val resp =
              httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
          if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
            farmacorpCircuitOpenUntilMs.set(nowMs + CIRCUIT_COOLDOWN_MS)
            return@runCatching Triple(emptyList(), 0, false)
          }
          if (resp.statusCode() !in 200..299) {
            return@runCatching Triple(emptyList(), 0, false)
          }
          val root = json.parseToJsonElement(resp.body()).jsonObject
          val products =
              root["resources"]?.jsonObject?.get("results")?.jsonObject?.get("products")
                  as? JsonArray ?: return@runCatching Triple(emptyList(), 0, false)

          val offers = mutableListOf<PharmacyComparedOfferDto>()
          for (el in products.take(6)) {
            val pObj = el as? JsonObject ?: continue
            val rawTitle = pObj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val cleanTitle = UntrustedTextSanitizer.sanitizeForDisplay(rawTitle).take(110).trim()
            val priceMinor = parseBsPriceToMinor(pObj["price"]?.jsonPrimitive?.contentOrNull)
            if (cleanTitle.length < 3 || priceMinor == null) continue
            val rawHandle =
                pObj["handle"]
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.trim()
                    ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                    .orEmpty()
            val skuSuffix =
                rawHandle.ifEmpty { Sha256Hex.of(cleanTitle).take(10) }.take(16).uppercase()
            val sku = "FC-SHP-$skuSuffix"
            val ean13 = if (rawHandle.matches(Regex("^\\d{8,14}$"))) rawHandle else "7770000000000"
            val available = pObj["available"]?.jsonPrimitive?.booleanOrNull ?: true
            val productUrl =
                if (rawHandle.isNotEmpty()) "https://farmacorp.com/products/$rawHandle"
                else
                    "https://farmacorp.com/search?q=${URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8)}"

            rememberSafeSku(
                CommerceCatalogItemDto(
                    merchantId = "farmacorp",
                    sku = sku,
                    ean13 = ean13,
                    sanitizedTitle = cleanTitle,
                    unitPriceMinor = priceMinor,
                    stockAvailable = if (available) 20 else 0,
                    safetyCategory = ProductSafetyCategory.WELLNESS_OTC_SAFE,
                ))
            offers.add(
                enrichPharmacyOffer(
                    PharmacyComparedOfferDto(
                        merchantId = "farmacorp",
                        merchantDisplayName = "Farmacorp S.A.",
                        sku = sku,
                        ean13 = ean13,
                        sanitizedTitle = cleanTitle,
                        unitPriceMinor = priceMinor,
                        deliveryFeeMinor = delivery,
                        totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                        available = available,
                        dataSourceBadgeEs = "Web Pública Farmacorp · Cache 30m",
                        officialProductUrl = productUrl,
                        safetyCategory = ProductSafetyCategory.WELLNESS_OTC_SAFE,
                    )))
          }
          if (offers.isNotEmpty()) {
            if (liveCache.size >= MAX_CACHE_ENTRIES) liveCache.clear()
            liveCache[cacheKey] = CachedExternalSearch(nowMs, offers, 0)
          }
          Triple(offers.toList(), 0, false)
        }
        .getOrElse { Triple(emptyList(), 0, false) }
  }

  private fun extractBalancedJsonObject(text: String, openBraceIdx: Int): String? {
    if (openBraceIdx < 0 || openBraceIdx >= text.length || text[openBraceIdx] != '{') return null
    var depth = 0
    var inString = false
    var escaped = false
    val limit = minOf(text.length, openBraceIdx + 12_000)
    for (i in openBraceIdx until limit) {
      val ch = text[i]
      if (inString) {
        if (escaped) {
          escaped = false
        } else if (ch == '\\') {
          escaped = true
        } else if (ch == '"') {
          inString = false
        }
      } else {
        when (ch) {
          '"' -> inString = true
          '{' -> depth += 1
          '}' -> {
            depth -= 1
            if (depth == 0) return text.substring(openBraceIdx, i + 1)
          }
        }
      }
    }
    return null
  }

  private fun queryPoliteChavezWeb(
      cleanQuery: String,
      city: BoliviaCityCode,
  ): Pair<List<PharmacyComparedOfferDto>, Boolean> {
    val nowMs = clockMs()
    val cacheKey = "ch:" + foldAsciiLower(cleanQuery).replace(Regex("\\s+"), " ").trim()
    val delivery = deliveryFeeFor("chavez", city)

    liveCache[cacheKey]?.let { cached ->
      if (nowMs - cached.fetchedAtMs < CACHE_TTL_MS) {
        val rePriced =
            cached.offers.map {
              it.copy(
                  deliveryFeeMinor = delivery,
                  totalDeliveredMinor = Math.addExact(it.unitPriceMinor, delivery),
              )
            }
        return rePriced to true
      }
      liveCache.remove(cacheKey)
    }

    if (!enableLiveChavezWeb ||
        !isAllowedCatalogEndpoint(chavezWebSearchUrl) ||
        nowMs < chavezCircuitOpenUntilMs.get() ||
        !tryAcquirePoliteOutboundSlot(outboundTimestampsCh, nowMs)) {
      return emptyList<PharmacyComparedOfferDto>() to false
    }

    val sep = if (chavezWebSearchUrl.contains('?')) "&" else "?"
    val encodedQ = URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8)
    val fullUrl = "$chavezWebSearchUrl${sep}name=$encodedQ"

    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(4_500L))
                  .header("User-Agent", POLITE_UA)
                  .header("Accept", "text/html,application/json")
                  .GET()
                  .build()
          val resp =
              httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
          if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
            chavezCircuitOpenUntilMs.set(nowMs + CIRCUIT_COOLDOWN_MS)
            return@runCatching emptyList<PharmacyComparedOfferDto>() to false
          }
          if (resp.statusCode() !in 200..299) {
            return@runCatching emptyList<PharmacyComparedOfferDto>() to false
          }

          val unescaped = resp.body().replace("\\\"", "\"")
          val marker = "\"product\":{\"name\":"
          val offers = mutableListOf<PharmacyComparedOfferDto>()
          val seenSkus = mutableSetOf<String>()
          var searchFrom = 0

          while (offers.size < 6) {
            val idx = unescaped.indexOf(marker, searchFrom)
            if (idx < 0) break
            val braceIdx = idx + "\"product\":".length
            val objStr = extractBalancedJsonObject(unescaped, braceIdx)
            searchFrom = braceIdx + 10

            var rawTitle: String? = null
            var rawPrice: String? = null
            var rawSku: String? = null
            var rawSlug: String? = null
            var rawEan: String? = null
            var available = true

            val parsedObj =
                objStr?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }
            if (parsedObj != null) {
              rawTitle = parsedObj["name"]?.jsonPrimitive?.contentOrNull
              rawPrice = parsedObj["price"]?.jsonPrimitive?.contentOrNull
              rawSku = parsedObj["sku"]?.jsonPrimitive?.contentOrNull
              rawSlug = parsedObj["slug"]?.jsonPrimitive?.contentOrNull
              rawEan = (parsedObj["ean"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
              val isAct = parsedObj["isActive"]?.jsonPrimitive?.booleanOrNull ?: true
              val isAvail = parsedObj["isAvailable"]?.jsonPrimitive?.booleanOrNull ?: true
              available = isAct && isAvail
            } else {
              val window = unescaped.substring(braceIdx, minOf(unescaped.length, braceIdx + 2_200))
              rawTitle = Regex("\"name\":\"([^\"]{2,140})\"").find(window)?.groupValues?.get(1)
              rawPrice = Regex("\"price\":([0-9]+(?:\\.[0-9]+)?)").find(window)?.groupValues?.get(1)
              rawSku = Regex("\"sku\":\"([^\"]{1,32})\"").find(window)?.groupValues?.get(1)
              rawSlug = Regex("\"slug\":\"([^\"]{2,160})\"").find(window)?.groupValues?.get(1)
              available = !window.contains("\"isAvailable\":false")
            }

            if (!available) continue
            val cleanTitle =
                UntrustedTextSanitizer.sanitizeForDisplay(rawTitle.orEmpty()).take(110).trim()
            val priceMinor = parseBsPriceToMinor(rawPrice)
            if (cleanTitle.length < 3 || priceMinor == null) continue
            val skuClean =
                rawSku
                    .orEmpty()
                    .trim()
                    .replace(Regex("[^A-Za-z0-9_\\-]"), "")
                    .ifEmpty { Sha256Hex.of(cleanTitle).take(8) }
                    .take(16)
                    .uppercase()
            val sku = "CH-WEB-$skuClean"
            if (!seenSkus.add(sku)) continue
            val ean13 =
                if (!rawEan.isNullOrBlank() && rawEan.matches(Regex("^\\d{8,14}$"))) rawEan
                else "7770002000000"
            val slugClean = rawSlug.orEmpty().trim().replace(Regex("[^A-Za-z0-9_\\-]"), "")
            val productUrl =
                if (slugClean.isNotEmpty()) "https://www.farmaciaschavez.com.bo/p/$slugClean"
                else "https://www.farmaciaschavez.com.bo/search?name=$encodedQ"

            rememberSafeSku(
                CommerceCatalogItemDto(
                    merchantId = "chavez",
                    sku = sku,
                    ean13 = ean13,
                    sanitizedTitle = cleanTitle,
                    unitPriceMinor = priceMinor,
                    stockAvailable = 20,
                    safetyCategory = ProductSafetyCategory.WELLNESS_OTC_SAFE,
                ))
            offers.add(
                enrichPharmacyOffer(
                    PharmacyComparedOfferDto(
                        merchantId = "chavez",
                        merchantDisplayName = "Farmacias Chávez S.A.",
                        sku = sku,
                        ean13 = ean13,
                        sanitizedTitle = cleanTitle,
                        unitPriceMinor = priceMinor,
                        deliveryFeeMinor = delivery,
                        totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                        available = true,
                        dataSourceBadgeEs = "Web Pública Chávez · Cache 30m",
                        officialProductUrl = productUrl,
                        safetyCategory = ProductSafetyCategory.WELLNESS_OTC_SAFE,
                    )))
          }

          if (offers.isNotEmpty()) {
            if (liveCache.size >= MAX_CACHE_ENTRIES) liveCache.clear()
            liveCache[cacheKey] = CachedExternalSearch(nowMs, offers, 0)
          }
          offers.toList() to false
        }
        .getOrElse { emptyList<PharmacyComparedOfferDto>() to false }
  }

  private fun queryOptionalChavezPartnerFeed(
      cleanQuery: String,
      city: BoliviaCityCode,
  ): List<PharmacyComparedOfferDto> {
    if (chavezPartnerFeedUrl.isEmpty() || !isAllowedCatalogEndpoint(chavezPartnerFeedUrl)) {
      return emptyList()
    }
    val nowMs = clockMs()
    val delivery = deliveryFeeFor("chavez", city)
    val sep = if (chavezPartnerFeedUrl.contains('?')) "&" else "?"
    val fullUrl =
        "$chavezPartnerFeedUrl${sep}q=${URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8)}&city=${city.name}&limit=6"
    return runCatching {
          val reqB =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(4_000L))
                  .header("User-Agent", POLITE_UA)
                  .header("Accept", "application/json")
                  .GET()
          if (chavezPartnerToken.isNotEmpty()) {
            reqB.header("Authorization", "Bearer $chavezPartnerToken")
          }
          val resp =
              httpClient.send(
                  reqB.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
          if (resp.statusCode() !in 200..299) return@runCatching emptyList()
          val arr =
              json.parseToJsonElement(resp.body()).jsonObject["items"] as? JsonArray
                  ?: return@runCatching emptyList()
          arr.take(6).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val title =
                UntrustedTextSanitizer.sanitizeForDisplay(
                        o["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    .take(110)
                    .trim()
            if (title.length < 3) {
              return@mapNotNull null
            }
            val priceMinor =
                o["unitPriceMinor"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    ?: parseBsPriceToMinor(o["price"]?.jsonPrimitive?.contentOrNull)
                    ?: return@mapNotNull null
            val sku =
                o["sku"]
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.trim()
                    ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                    ?.take(24)
                    ?.ifEmpty { null } ?: "CH-PRT-${Sha256Hex.of(title).take(8).uppercase()}"
            rememberSafeSku(
                CommerceCatalogItemDto(
                    "chavez",
                    sku,
                    "7770002000000",
                    title,
                    priceMinor,
                    10,
                    ProductSafetyCategory.PERSONAL_CARE,
                ))
            enrichPharmacyOffer(
                PharmacyComparedOfferDto(
                    merchantId = "chavez",
                    merchantDisplayName = "Farmacias Chávez S.A.",
                    sku = sku,
                    ean13 = "7770002000000",
                    sanitizedTitle = title,
                    unitPriceMinor = priceMinor,
                    deliveryFeeMinor = delivery,
                    totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                    available = true,
                    dataSourceBadgeEs = "Feed Partner Oficial · Cache 30m",
                    officialProductUrl =
                        PoliteFourSupermarketsCatalogAdapter.buildOfficialStoreProductPermalink(
                            "chavez", city, "", title),
                    safetyCategory = ProductSafetyCategory.PERSONAL_CARE,
                ))
          }
        }
        .getOrElse { if (nowMs < 0L) emptyList() else emptyList() }
  }

  private fun toCuratedOffer(
      item: CommerceCatalogItemDto,
      city: BoliviaCityCode,
      cleanQuery: String,
  ): PharmacyComparedOfferDto {
    val isChavez = item.merchantId.equals("chavez", ignoreCase = true)
    val deliv = deliveryFeeFor(item.merchantId, city)
    return enrichPharmacyOffer(
        PharmacyComparedOfferDto(
            merchantId = item.merchantId,
            merchantDisplayName = if (isChavez) "Farmacias Chávez S.A." else "Farmacorp S.A.",
            sku = item.sku,
            ean13 = item.ean13,
            sanitizedTitle = item.sanitizedTitle,
            unitPriceMinor = item.unitPriceMinor,
            deliveryFeeMinor = deliv,
            totalDeliveredMinor = Math.addExact(item.unitPriceMinor, deliv),
            available = item.stockAvailable > 0,
            dataSourceBadgeEs =
                if (isChavez) "Catálogo Referencial Lab · 0 Scraping"
                else "Catálogo Referencial Lab (Fallback)",
            officialProductUrl =
                PoliteFourSupermarketsCatalogAdapter.buildOfficialStoreProductPermalink(
                    item.merchantId, city, "", cleanQuery.ifEmpty { item.sanitizedTitle }),
            safetyCategory = item.safetyCategory,
        ))
  }

  private fun queryPoliteFarmaciasBoliviaWc(
      cleanQuery: String,
      city: BoliviaCityCode,
  ): Pair<List<PharmacyComparedOfferDto>, Boolean> {
    val nowMs = clockMs()
    // Zero health profiling: cache key has NO userId
    val cacheKey = "fb:" + foldAsciiLower(cleanQuery).replace(Regex("\\s+"), " ").trim()
    val delivery = deliveryFeeFor("farmacorp", city)
    liveCache[cacheKey]?.let { cached ->
      if (nowMs - cached.fetchedAtMs < CACHE_TTL_MS) {
        val repriced =
            cached.offers.map {
              it.copy(
                  deliveryFeeMinor = delivery,
                  totalDeliveredMinor = Math.addExact(it.unitPriceMinor, delivery),
              )
            }
        return repriced to true
      }
      liveCache.remove(cacheKey)
    }
    if (!enableLiveFarmacorpShopify ||
        !isAllowedCatalogEndpoint(farmaciasBoliviaWcUrl) ||
        nowMs < farmaciasBoliviaCircuitOpenUntilMs.get() ||
        !tryAcquirePoliteOutboundSlot(outboundTimestampsFb, nowMs)) {
      return emptyList<PharmacyComparedOfferDto>() to false
    }
    val sep = if (farmaciasBoliviaWcUrl.contains('?')) "&" else "?"
    val fullUrl =
        "$farmaciasBoliviaWcUrl${sep}search=${URLEncoder.encode(cleanQuery, StandardCharsets.UTF_8)}&per_page=4"
    return runCatching {
          val req =
              HttpRequest.newBuilder(URI.create(fullUrl))
                  .timeout(Duration.ofMillis(3_500L))
                  .header("User-Agent", POLITE_UA)
                  .header("Accept", "application/json")
                  .GET()
                  .build()
          val resp =
              httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
          if (resp.statusCode() == 429 || resp.statusCode() == 403 || resp.statusCode() >= 500) {
            farmaciasBoliviaCircuitOpenUntilMs.set(nowMs + CIRCUIT_COOLDOWN_MS)
            return@runCatching emptyList<PharmacyComparedOfferDto>() to false
          }
          if (resp.statusCode() !in 200..299 || resp.body().length > 524_288) {
            return@runCatching emptyList<PharmacyComparedOfferDto>() to false
          }
          val arr =
              json.parseToJsonElement(resp.body()) as? JsonArray
                  ?: return@runCatching emptyList<PharmacyComparedOfferDto>() to false
          val offers =
              arr.take(4).mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val title =
                    UntrustedTextSanitizer.sanitizeForDisplay(
                            o["name"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        .take(110)
                        .trim()
                val prices = o["prices"] as? JsonObject ?: return@mapNotNull null
                val curr = prices["currency_code"]?.jsonPrimitive?.contentOrNull?.uppercase()
                if (curr != null && curr != "BOB") return@mapNotNull null
                val minorUnit = prices["currency_minor_unit"]?.jsonPrimitive?.intOrNull ?: 2
                val rawMinor =
                    prices["price"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                        ?: return@mapNotNull null
                val priceMinor =
                    when (minorUnit) {
                      2 -> rawMinor
                      0 -> rawMinor * 100L
                      else -> rawMinor
                    }
                if (title.length < 3 || priceMinor !in 1L..50_000_000L) return@mapNotNull null
                val skuRaw =
                    o["sku"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.replace(Regex("[^A-Za-z0-9_\\-]"), "")
                        ?.take(16)
                        ?.ifEmpty { null } ?: Sha256Hex.of(title).take(8).uppercase()
                val permalink =
                    o["permalink"]?.jsonPrimitive?.contentOrNull?.takeIf {
                      it.startsWith("https://farmaciasbolivia.com.bo/")
                    } ?: "https://farmaciasbolivia.com.bo/"
                enrichPharmacyOffer(
                    PharmacyComparedOfferDto(
                        merchantId = "farmaciasbolivia",
                        merchantDisplayName = "Farmacias Bolivia",
                        sku = "FB-WC-$skuRaw",
                        ean13 = "7770003000000",
                        sanitizedTitle = title,
                        unitPriceMinor = priceMinor,
                        deliveryFeeMinor = delivery,
                        totalDeliveredMinor = Math.addExact(priceMinor, delivery),
                        available = o["is_in_stock"]?.jsonPrimitive?.booleanOrNull ?: true,
                        dataSourceBadgeEs = "Web Pública Farmacias Bolivia · Cache 30m",
                        officialProductUrl = permalink,
                        safetyCategory = ProductSafetyCategory.WELLNESS_OTC_SAFE,
                    ))
              }
          if (offers.isNotEmpty()) {
            if (liveCache.size >= MAX_CACHE_ENTRIES) liveCache.clear()
            liveCache[cacheKey] = CachedExternalSearch(nowMs, offers, 0)
          }
          offers to false
        }
        .getOrElse { emptyList<PharmacyComparedOfferDto>() to false }
  }

  fun compareAcrossPharmacies(
      city: BoliviaCityCode,
      rawQuery: String,
  ): PersonalCareMultiPharmacyComparisonDto {
    val cleanQuery = UntrustedTextSanitizer.sanitizeForDisplay(rawQuery).trim().take(80)
    val effectiveQ = cleanQuery.ifEmpty { "Bloqueador solar" }
    val (liveFc, _, fcCacheHit) = queryPoliteFarmacorpShopify(effectiveQ, city)
    val fcOffers =
        if (liveFc.isNotEmpty()) {
          liveFc.sortedBy { it.totalDeliveredMinor }
        } else {
          searchEligibleCatalog("farmacorp", city, effectiveQ)
              .map { toCuratedOffer(it, city, effectiveQ) }
              .sortedBy { it.totalDeliveredMinor }
        }

    val partnerChavez = queryOptionalChavezPartnerFeed(effectiveQ, city)
    val (liveChavez, chCacheHit) =
        if (partnerChavez.isNotEmpty()) emptyList<PharmacyComparedOfferDto>() to false
        else queryPoliteChavezWeb(effectiveQ, city)
    val chOffers =
        when {
          partnerChavez.isNotEmpty() -> partnerChavez.sortedBy { it.totalDeliveredMinor }
          liveChavez.isNotEmpty() -> liveChavez.sortedBy { it.totalDeliveredMinor }
          else ->
              searchEligibleCatalog("chavez", city, effectiveQ)
                  .map { toCuratedOffer(it, city, effectiveQ) }
                  .sortedBy { it.totalDeliveredMinor }
        }

    val (fbOffers, fbCacheHit) = queryPoliteFarmaciasBoliviaWc(effectiveQ, city)
    val organic = (fcOffers + chOffers + fbOffers).sortedBy { it.totalDeliveredMinor }
    return PersonalCareMultiPharmacyComparisonDto(
        query = effectiveQ,
        city = city,
        cacheHit = fcCacheHit || chCacheHit || fbCacheHit,
        blockedRxCount = 0,
        farmacorpOffers = fcOffers,
        chavezOffers = chOffers,
        organicBestTotalOffers = organic,
        politenessNoticeEs =
            "Consulta gentil bajo demanda (0 tokens IA, caché 30 min, máx. 6 req/min por farmacia) reflejando el catálogo público de Farmacorp, Farmacias Chávez y Farmacias Bolivia. Precios referenciales sujetos a confirmación en tienda.",
        farmaciasBoliviaOffers = fbOffers,
        bankClubPerksEs =
            listOf(
                "Farmacorp · Farmaclub + Miércoles / Jueves con tarjetas BCP/BNB (verifica promos vigentes en caja)",
                "Farmacias Chávez · Días de descuento Salud Club y alianzas Banco Ganadero / Mercantil",
                "Farmacias Bolivia · Promociones de fin de mes en dermocosmética y bienestar (referencial)",
            ),
    )
  }
}

class SyntheticChavezInstaleapPartnerAdapter(
    private val qrRail: com.zensy.bolivia.adapters.SyntheticTesabizQrRailAdapter,
) : AssistedWebToQrPort {
  override fun requestPartnerOrderQr(
      merchantId: String,
      city: BoliviaCityCode,
      expectedTotalMinor: Long,
      buyerNit: String,
      buyerName: String,
  ): PartnerCartQrOrder {
    require(merchantId == "chavez") { "EXPECTED_CHAVEZ_MERCHANT" }
    require(expectedTotalMinor > 0L) { "CHAVEZ_TOTAL_MUST_BE_POSITIVE" }
    val orderRef = "CHV-INSTALEAP-${city.name}-${UUID.randomUUID().toString().take(6).uppercase()}"
    val rawQr = "BCB1:ENC:CHAVEZ_PAYMENT_LINK_$orderRef"
    val expIso = OffsetDateTime.now(ZoneOffset.ofHours(-4)).plusMinutes(15).toString()
    qrRail.putCustomQrFixture(
        rawQr,
        ProviderDecryptedQrCobro(
            idQR = "QRC-$orderRef",
            codMoneda = CurrencyCode.BOB,
            importeMinor = expectedTotalMinor,
            glosa = "FARMACIAS CHAVEZ INSTALEAP $orderRef",
            codEIF = "BNB",
            cuentaDestino = "1040776655",
            cuentaDestinoMasked = "****6655",
            titularDestino = "FARMACIAS CHAVEZ S.A.",
            ciDestinatario = "1025678029",
            fechaVencimientoIso = expIso,
            usoUnico = true,
            codigoLectura = "LEC-$orderRef",
        ))
    return PartnerCartQrOrder(
        orderRef = orderRef,
        merchantId = "chavez",
        importeMinor = expectedTotalMinor,
        codMoneda = CurrencyCode.BOB,
        expiresAtIso = expIso,
        rawQr = rawQr,
        fulfillmentSlaEs =
            "Modalidad Instaleap PAYMENT_LINK verificada: despacho gestionado por Farmacias Chávez S.A. (entrega estimada 45–90 min en zona urbana).",
    )
  }
}

/** REQ-B18: Builds a real `.zip` archive (`CSV + JSON + XMLs`) encoded in Base64 for `F-110 v4`. */
@Serializable
data class F110ExportZipBundle(
    val periodYm: String,
    val eligibleInvoiceCount: Int,
    val totalEligibleCredit13Minor: Long,
    val entryFileNames: List<String>,
    val zipBase64: String,
)

object F110ZipBundleBuilder {
  private val PERIOD_YM_REGEX = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
  private val SAFE_ENTRY_SLUG = Regex("[^A-Za-z0-9_-]")
  private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')
  private val prettyJson = Json {
    encodeDefaults = true
    prettyPrint = true
  }

  private fun escapeXml(s: String): String =
      buildString(s.length) {
        for (ch in s) {
          when (ch) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> append(ch)
          }
        }
      }

  private fun safeCsvCell(raw: String): String {
    val trimmed = raw.replace("\r", " ").replace("\n", " ")
    val neutralized =
        if (trimmed.isNotEmpty() && trimmed[0] in FORMULA_PREFIXES) "'$trimmed" else trimmed
    return "\"${neutralized.replace("\"", "\"\"")}\""
  }

  fun buildZipBundle(periodYm: String, invoices: List<SiatInvoiceRecord>): F110ExportZipBundle {
    val cleanPeriod = periodYm.trim()
    require(PERIOD_YM_REGEX.matches(cleanPeriod)) { "INVALID_F110_PERIOD_YM" }
    val eligible =
        invoices.filter {
          it.within120Days &&
              it.fiscalState != "ANULADA_O_RECTIFICADA" &&
              it.buyerEligibleF110 &&
              it.totalMinor > 0L &&
              it.issuedDateIso.startsWith(cleanPeriod)
        }
    val csvLines = buildList {
      add("NIT_EMISOR,NRO_FACTURA,CUF,FECHA,TOTAL_MINOR,CREDITO_13_MINOR,ESTADO")
      for (i in eligible) {
        add(
            listOf(
                    safeCsvCell(i.nitEmisor),
                    safeCsvCell(i.numeroFactura),
                    safeCsvCell(i.cuf),
                    safeCsvCell(i.issuedDateIso),
                    i.totalMinor.toString(),
                    i.credit13Minor.toString(),
                    safeCsvCell(i.fiscalState),
                )
                .joinToString(","))
      }
    }
    val entries = mutableListOf<String>()
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos, StandardCharsets.UTF_8).use { zos ->
      fun putEntry(name: String, bytes: ByteArray) {
        check(!name.contains("..") && !name.startsWith("/")) { "UNSAFE_ZIP_ENTRY_BLOCKED" }
        entries.add(name)
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
      }
      putEntry(
          "f110_${cleanPeriod}_resumen.csv",
          (csvLines.joinToString("\n") + "\n").toByteArray(StandardCharsets.UTF_8))
      putEntry(
          "f110_${cleanPeriod}_facturas.json",
          prettyJson.encodeToString(eligible).toByteArray(StandardCharsets.UTF_8))
      for ((idx, inv) in eligible.withIndex()) {
        val safeId = inv.id.replace(SAFE_ENTRY_SLUG, "").ifEmpty { "inv" }
        val safeNro = inv.numeroFactura.replace(SAFE_ENTRY_SLUG, "").take(16).ifEmpty { "0" }
        val syntheticXmlStub =
            "<facturaRespaldoF110><cuf>${escapeXml(inv.cuf)}</cuf><nitEmisor>${escapeXml(inv.nitEmisor)}</nitEmisor><montoMinor>${inv.totalMinor}</montoMinor></facturaRespaldoF110>"
        putEntry(
            "respaldos_xml/factura_${idx + 1}_${safeNro}_${safeId}.xml",
            syntheticXmlStub.toByteArray(StandardCharsets.UTF_8))
      }
    }
    return F110ExportZipBundle(
        periodYm = cleanPeriod,
        eligibleInvoiceCount = eligible.size,
        totalEligibleCredit13Minor = eligible.sumOf { it.credit13Minor },
        entryFileNames = entries,
        zipBase64 = Base64.getEncoder().encodeToString(baos.toByteArray()),
    )
  }
}

/** REQ-B12: User-bound single-use auto-expiring Clean Reshare token (`TTL 180s`). */
@Serializable
data class CleanReshareEphemeralToken(
    val token: String,
    val vaultItemId: String,
    val ttlSeconds: Long,
    val expiresAtEpochMs: Long,
)

class CleanReshareTokenManager {
  private data class BoundToken(val userId: String, val vaultItemId: String, val expiresAtMs: Long)

  private val random = SecureRandom()
  private val activeTokens = ConcurrentHashMap<String, BoundToken>()

  fun issue(
      userId: UserId,
      vaultItemId: String,
      nowMs: Long = Instant.now().toEpochMilli(),
  ): CleanReshareEphemeralToken {
    activeTokens.entries.removeIf { it.value.expiresAtMs <= nowMs }
    val raw = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it) }
    val token = "rsh_$raw"
    val exp = nowMs + 180_000L
    activeTokens[token] = BoundToken(userId.value, vaultItemId, exp)
    return CleanReshareEphemeralToken(
        token = token,
        vaultItemId = vaultItemId,
        ttlSeconds = 180L,
        expiresAtEpochMs = exp,
    )
  }

  fun consumeOnce(
      userId: UserId,
      token: String,
      nowMs: Long = Instant.now().toEpochMilli(),
  ): String? {
    val bound = activeTokens.remove(token) ?: return null
    return if (bound.expiresAtMs > nowMs && bound.userId == userId.value) bound.vaultItemId
    else null
  }
}
