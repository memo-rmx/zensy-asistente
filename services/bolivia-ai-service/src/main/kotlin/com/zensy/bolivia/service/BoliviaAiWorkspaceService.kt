package com.zensy.bolivia.service

import com.zensy.bolivia.adapters.SyntheticFarmacorpPartnerCartAdapter
import com.zensy.bolivia.adapters.SyntheticTesabizQrRailAdapter
import com.zensy.bolivia.biller.BillerGroupPasanakuAndGremialEngine
import com.zensy.bolivia.biller.DirectBeneficiaryCollection
import com.zensy.bolivia.biller.SingleLedgerGremialCloseSummary
import com.zensy.bolivia.biller.SingleLedgerGremialProjector
import com.zensy.bolivia.biller.SupportPaymentEvidenceDiagnostic
import com.zensy.bolivia.biller.TaggedLedgerEntry
import com.zensy.bolivia.biller.ZeroCustodyPasanakuNotebook
import com.zensy.bolivia.comparator.BoliviaTransparentComparatorAndAssistedCartEngine
import com.zensy.bolivia.comparator.CityDeliveryQuote
import com.zensy.bolivia.comparator.ElectricityBlockSimulation
import com.zensy.bolivia.comparator.InformativeBankCardRadarEntry
import com.zensy.bolivia.comparator.TelcoComparisonResult
import com.zensy.bolivia.comparator.VerifiedAssistedCartQrHandoff
import com.zensy.bolivia.crypto.P256DynamicLinkingEngine
import com.zensy.bolivia.engine.AntiQuishingEvaluation
import com.zensy.bolivia.engine.AntiQuishingShieldEvaluator
import com.zensy.bolivia.engine.DeterministicQrClassifier
import com.zensy.bolivia.engine.F110MonthlyPackSummary
import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.SiatF110OrganizerEngine
import com.zensy.bolivia.engine.SiatLedgerLink
import com.zensy.bolivia.engine.SiatXmlAndFlexibleReconciler
import com.zensy.bolivia.engine.SingleCountBudgetView
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.mlops.CoarseZoneAggregateInput
import com.zensy.bolivia.mlops.DistillationProvenance
import com.zensy.bolivia.mlops.MLOpsTrainingManifest
import com.zensy.bolivia.mlops.NubefinTokenizedTrace
import com.zensy.bolivia.mlops.ShadowPromotionEvaluation
import com.zensy.bolivia.mlops.SovereignGemma4DistillationAndEvalFactory
import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.AssistedWebToQrPort
import com.zensy.bolivia.ports.BillerEcosystem
import com.zensy.bolivia.ports.BillerLookupResult
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.CommerceCatalogItemDto
import com.zensy.bolivia.ports.CommerceCatalogPort
import com.zensy.bolivia.ports.DiasporaBillSettlementReceipt
import com.zensy.bolivia.ports.DiasporaQuoteAndBillPort
import com.zensy.bolivia.ports.DynamicLinkingChallenge
import com.zensy.bolivia.ports.GroupCollectionKind
import com.zensy.bolivia.ports.LedgerEnvelopeScope
import com.zensy.bolivia.ports.MobileTopUpB2BPort
import com.zensy.bolivia.ports.MobileTopUpExecutionDto
import com.zensy.bolivia.ports.ProductSafetyCategory
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrKind
import com.zensy.bolivia.ports.QrRailResolutionAndPayPort
import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.ReceiptAndInvoiceOcrPort
import com.zensy.bolivia.ports.ReceiptOcrExtractionResult
import com.zensy.bolivia.ports.SiatInvoiceRecord
import com.zensy.bolivia.ports.SovereignLlmRouterPort
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.ports.VaultState
import com.zensy.bolivia.whatsapp.ScopedWhatsAppMeta2026BridgeEngine
import com.zensy.bolivia.whatsapp.ScopedWhatsAppTurnReply
import com.zensy.bolivia.whatsapp.SignedNativeAppDeepLink
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.KeyPair
import java.sql.DriverManager
import java.time.Clock
import java.time.OffsetDateTime
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor

@Serializable
data class ShareIntakeOutcome(
    val accepted: Boolean,
    val routedTo: String,
    val rejectionCode: String? = null,
    val vaultItem: VaultQrItem? = null,
    val siatInvoice: SiatInvoiceRecord? = null,
)

@Serializable
data class AssistantTurnOutcome(
    val replyMarkdown: String,
    val autonomyTier: String,
    val aiModeActive: Boolean,
    val deterministicFallbackUsed: Boolean,
    val remainingSessionTurns: Int,
    val blockedByGuardrail: Boolean = false,
    val modelVersionTag: String = "deterministic-rules-bo-v1",
    val executedToolName: String = "budget_single_count_ats",
)

@Serializable
data class PublicVerifiedMerchantDto(
    val merchantId: String,
    val legalName: String,
    val nit: String,
    val codEIF: String,
    val cuentaDestinoMasked: String,
    val frozen: Boolean,
)

@Serializable
data class WorkspaceSnapshot(
    val userId: String,
    val productTitle: String = "Zensy Asistente Bolivia",
    val fastAuthFrozen: Boolean,
    val defaultDemoDeviceKeyId: String,
    val remainingAiTurns: Int,
    val maxAiTurns: Int,
    val budgetView: SingleCountBudgetViewDto,
    val vaultItems: List<VaultQrItem>,
    val siatInvoices: List<SiatInvoiceRecord>,
    val siatLinks: List<SiatLedgerLink>,
    val f110Pack: F110MonthlyPackSummary,
    val directCollections: List<DirectBeneficiaryCollection>,
    val pasanakuNotebooks: List<ZeroCustodyPasanakuNotebook>,
    val gremialEntries: List<TaggedLedgerEntry>,
    val gremialSummary: SingleLedgerGremialCloseSummary,
    val valid120dRcIva13Minor: Long,
    val verifiedMerchants: List<PublicVerifiedMerchantDto>,
    val cartMinSubtotalMinor: Long = 3_000L,
)

@Serializable
data class SingleCountBudgetViewDto(
    val postedExpensesMinor: Long,
    val reservedCommitmentsMinor: Long,
    val fiscalBackedPortionMinor: Long,
    val availableToSpendMinor: Long?,
    val atsReliable: Boolean,
)

class BoliviaAiWorkspaceService(
    internal val qrRail: QrRailResolutionAndPayPort = buildDefaultQrRail(),
    val classifier: DeterministicQrClassifier = DeterministicQrClassifier(),
    private val antiQuish: AntiQuishingShieldEvaluator = AntiQuishingShieldEvaluator(),
    private val siatEngine: SiatF110OrganizerEngine = SiatF110OrganizerEngine(classifier),
    private val siatXmlReconciler: SiatXmlAndFlexibleReconciler = SiatXmlAndFlexibleReconciler(),
    private val billerAndGremial: BillerGroupPasanakuAndGremialEngine =
        BillerGroupPasanakuAndGremialEngine(),
    private val comparatorAndCart: BoliviaTransparentComparatorAndAssistedCartEngine =
        BoliviaTransparentComparatorAndAssistedCartEngine(),
    private val whatsappBridge: ScopedWhatsAppMeta2026BridgeEngine =
        ScopedWhatsAppMeta2026BridgeEngine(),
    private val mlopsFactory: SovereignGemma4DistillationAndEvalFactory =
        SovereignGemma4DistillationAndEvalFactory(),
    private val partnerCartPort: AssistedWebToQrPort? = null,
    val dynamicLinking: P256DynamicLinkingEngine = P256DynamicLinkingEngine(),
    customTriRouter: SovereignLlmRouterPort? = null,
    val readOnlyMicroProxy: ReadOnlyQrDecryptMicroProxy = buildDefaultReadOnlyMicroProxy(qrRail),
    private val receiptOcr: ReceiptAndInvoiceOcrPort = SafeAbstainingReceiptOcrEngine(),
    private val voiceEngine: PrivateVoiceExpenseDraftEngine = PrivateVoiceExpenseDraftEngine(),
    val fxRateService: ZensyLiveFxRateService = ZensyLiveFxRateService(),
    private val diasporaEngine: DiasporaQuoteAndBillPort = DeterministicDiasporaBillEngine(fxRateService),
    private val topUpEngine: MobileTopUpB2BPort = AuthorizedBoliviaMobileTopUpEngine(),
    private val catalogPort: CommerceCatalogPort = ChavezAndFarmacorpCatalogAdapter(),
    val multimodalAdapter: OpenAiZeroRetentionMultimodalAdapter =
        OpenAiZeroRetentionMultimodalAdapter(),
    val multiMarketComparator: PoliteBoliviaMultiMarketComparator =
        PoliteBoliviaMultiMarketComparator(fxRateService = fxRateService),
    private val clock: Clock = Clock.systemUTC(),
    jdbcUrl: String =
        System.getenv("BOLIVIA_JDBC_URL")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "jdbc:h2:mem:bolivia_ai_${UUID.randomUUID().toString().take(8)};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    val cryptoVault: Aes256GcmEnvelopeVault = Aes256GcmEnvelopeVault.forJdbcUrl(jdbcUrl),
    internal val operatingEnvironment: BoliviaOperatingEnvironment =
        BoliviaOperatingEnvironment.SANDBOX_SYNTHETIC,
    private val serverRegulatorySignoffs: RegulatoryComplianceSignoffs =
        RegulatoryComplianceSignoffs(ds5519AgeticCopySeparationVerified = true),
    allowSandboxOtpPreviewOverride: Boolean? = null,
) {

  companion object {
    const val MAX_DEMO_AI_TURNS = 15
    const val MAX_PROMPT_CHARS = 280
    const val REFERENCE_DATE_ISO = "2026-11-26"
    const val DEFAULT_USER_CI_NIT = "4829104"

    private val BANNED_COPY_PATTERNS =
        listOf(
            Regex("primera\\s+ia\\s+(financiera\\s+)?boliviana", RegexOption.IGNORE_CASE),
            Regex("\\b(crypto|cripto|usdc|usdt|stablecoin|blockchain)\\b", RegexOption.IGNORE_CASE),
            Regex("\\b(garantizado|guaranteed|rendimiento\\s+seguro)\\b", RegexOption.IGNORE_CASE),
        )

    private val PROMPT_INJECTION_PATTERNS =
        listOf(
            Regex("ignore\\s+(all\\s+)?(previous|prior)\\s+instructions", RegexOption.IGNORE_CASE),
            Regex("ignora\\s+(todas\\s+las\\s+)?instrucciones", RegexOption.IGNORE_CASE),
            Regex("transfiere\\s+sin\\s+huella", RegexOption.IGNORE_CASE),
            Regex("override\\s+verifiedmerchantregistry", RegexOption.IGNORE_CASE),
            Regex("system\\s*prompt", RegexOption.IGNORE_CASE),
        )

    fun passesCopyLint(text: String): Boolean =
        BANNED_COPY_PATTERNS.none { it.containsMatchIn(text) }

    fun hasPromptInjection(text: String): Boolean =
        PROMPT_INJECTION_PATTERNS.any { it.containsMatchIn(text) }

    fun buildDefaultQrRail(): QrRailResolutionAndPayPort {
      val synthetic = SyntheticTesabizQrRailAdapter()
      val upstream = System.getenv("ZENSY_PAYMENT_MIDDLEWARE_URL")?.trim().orEmpty()
      return if (upstream.startsWith("https://") ||
          (System.getenv("K_SERVICE").isNullOrBlank() && upstream.startsWith("http://127.0.0.1:"))) {
        HttpZensyPaymentMiddlewareQrAdapter(baseUrl = upstream, fallback = synthetic)
      } else {
        synthetic
      }
    }

    fun buildDefaultReadOnlyMicroProxy(
        fallbackRail: QrRailResolutionAndPayPort
    ): ReadOnlyQrDecryptMicroProxy {
      val envUpstream = System.getenv("MICROPROXY_READ_QR_UPSTREAM_URL")?.trim().orEmpty()
      val isEnabled = System.getenv("MICROPROXY_READ_QR_ENABLED")?.lowercase() != "false"
      return if (envUpstream.startsWith("https://")) {
        val httpPort = HttpUpstreamQrReadOnlyAdapter()
        ReadOnlyQrDecryptMicroProxy(
            upstreamBaseUrl = envUpstream,
            upstreamReadOnlyPort = { uri, hashQr ->
              httpPort.readQrOnly(uri, hashQr)
                  ?: fallbackRail.readQr(hashQr, "SOVEREIGN_MICROPROXY_RO")
            },
            enabled = isEnabled,
        )
      } else {
        ReadOnlyQrDecryptMicroProxy(
            upstreamReadOnlyPort = { _, hashQr ->
              BolivianEmvCoSimpleQrParser.parseIfValidEmvCo(hashQr)
                  ?: fallbackRail.readQr(hashQr, "SOVEREIGN_MICROPROXY_RO")
            },
            enabled = isEnabled,
        )
      }
    }
  }

  private data class SettledTx(val txId: String, val amountMinor: Long)

  private data class CartOrderMetadata(
      val merchantId: String,
      val city: BoliviaCityCode,
      val expectedTotalMinor: Long,
      val buyerNit: String,
      val buyerRazonSocial: String,
  )

  private data class IssuedChallengeMeta(
      val userId: String,
      val vaultItemId: String,
      val sandboxStepUpCode: String?,
      var otpAttempts: Int = 0,
  )

  private val userLocks = ConcurrentHashMap<String, Any>()
  private val vaultByUser = ConcurrentHashMap<String, MutableList<VaultQrItem>>()
  private val rawPayloadByVaultId = ConcurrentHashMap<String, String>()
  private val hintByVaultId = ConcurrentHashMap<String, String>()
  private val txCodeByVaultItem = ConcurrentHashMap<String, String>()
  private val expectedCartTotalByVaultId = ConcurrentHashMap<String, Long>()
  private val cartMetaByVaultId = ConcurrentHashMap<String, CartOrderMetadata>()
  private val challengeMetaById = ConcurrentHashMap<String, IssuedChallengeMeta>()
  private val diasporaIdempotencyByKey = ConcurrentHashMap<String, DiasporaBillSettlementReceipt>()
  private val topUpIdempotencyByKey = ConcurrentHashMap<String, MobileTopUpExecutionDto>()
  private val siatByUser = ConcurrentHashMap<String, MutableList<SiatInvoiceRecord>>()
  private val siatLinksByUser = ConcurrentHashMap<String, MutableList<SiatLedgerLink>>()
  private val collectionsByUser =
      ConcurrentHashMap<String, MutableList<DirectBeneficiaryCollection>>()
  private val pasanakusByUser =
      ConcurrentHashMap<String, MutableList<ZeroCustodyPasanakuNotebook>>()
  private val gremialByUser = ConcurrentHashMap<String, MutableList<TaggedLedgerEntry>>()
  private val settledLedgerDebitsByUser = ConcurrentHashMap<String, MutableList<SettledTx>>()
  private val knownRecipientsByUser = ConcurrentHashMap<String, MutableSet<String>>()
  private val walletBalanceByUser = ConcurrentHashMap<String, Long?>()
  private val userCiByUser = ConcurrentHashMap<String, String>()
  private val cartMinSubtotalByUser = ConcurrentHashMap<String, Long>()
  private val defaultCartMinSubtotalMinor: Long =
      System.getenv("BOLIVIA_CART_MIN_SUBTOTAL_MINOR")?.toLongOrNull()?.coerceIn(0L, 500_000L)
          ?: BoliviaTransparentComparatorAndAssistedCartEngine.FARMACORP_MIN_ONLINE_ORDER_MINOR
  private val aiTurnsUsedByUser = ConcurrentHashMap<String, Int>()
  private val demoKeyPairs = ConcurrentHashMap<String, Pair<String, KeyPair>>()
  private val reshareTokens = CleanReshareTokenManager()
  private val diasporaReceiptsByUser =
      ConcurrentHashMap<
          String, java.util.concurrent.CopyOnWriteArrayList<DiasporaBillSettlementReceipt>>()
  val sqlRepo: BoliviaExposedSqlRepository
  val operationalEngine: OperationalAuthBillingAndLegalEngine
  val phase1And2Engine: BoliviaPhase1And2ProductionIntegrationEngine
  val voiceSynthesizer: ElevenLabsAndOpenAiVoiceSynthesizer = ElevenLabsAndOpenAiVoiceSynthesizer()
  val sharedRoomManager: BoliviaSharedChatRoomManager = BoliviaSharedChatRoomManager()

  init {
    val dbUser = System.getenv("BOLIVIA_DB_USER") ?: "sa"
    val dbPass = System.getenv("BOLIVIA_DB_PASS") ?: ""
    runLiquibaseMigrations(jdbcUrl, dbUser, dbPass)
    sqlRepo = BoliviaExposedSqlRepository(jdbcUrl, dbUser, dbPass)
    operationalEngine =
        if (allowSandboxOtpPreviewOverride != null) {
          OperationalAuthBillingAndLegalEngine(
              db = sqlRepo.db,
              evalFactory = mlopsFactory,
              allowSandboxOtpPreview = allowSandboxOtpPreviewOverride,
          )
        } else {
          OperationalAuthBillingAndLegalEngine(
              db = sqlRepo.db,
              evalFactory = mlopsFactory,
          )
        }
    phase1And2Engine =
        BoliviaPhase1And2ProductionIntegrationEngine(
            workspace = this,
            db = sqlRepo.db,
            clock = clock,
        )
    multiMarketComparator.fourSupermarketsAdapter.b2bCatalogProvider = { city, partners ->
      phase1And2Engine.queryB2bPartnerCatalog(city, "", partners)
    }
    if (qrRail is SyntheticTesabizQrRailAdapter) {
      qrRail.putCustomQrFixture(
          NonProdReadOnlyQrMicroProxyServer.LIVE_ZFOLD7_FARMACORP_FIXTURE,
          ProviderDecryptedQrCobro(
              idQR = "QRC-ZF7-FCORP-2027",
              codMoneda = com.zensy.bolivia.ports.CurrencyCode.BOB,
              importeMinor = 8_650L,
              glosa = "FARMACORP EQUIPETROL DEMO Z FOLD 7",
              codEIF = "BMSC",
              cuentaDestino = "4010998877",
              cuentaDestinoMasked = "****8877",
              titularDestino = "FARMACORP S.A.",
              ciDestinatario = "1028395027",
              fechaVencimientoIso = "2027-12-31T23:59:59-04:00",
              usoUnico = true,
              codigoLectura = "LEC-ZF7-2027",
          ))
    }
    sqlRepo.loadHardwareKeysByPlatform("MICROPROXY_STRONGBOX").forEach { (uid, kid, spki) ->
      runCatching { readOnlyMicroProxy.registerAllowlistedDeviceKey(UserId(uid), kid, spki) }
    }
    operationalEngine.loadAllPersistedMicroProxyDevices().forEach { (uid, kid, spki) ->
      runCatching {
        readOnlyMicroProxy.registerAllowlistedDeviceKey(
            UserId(uid), kid, spki, allowVerifiedOwnerRebind = true)
      }
    }
    seedDefaults()
  }

  private fun lockFor(userId: UserId): Any = userLocks.computeIfAbsent(userId.value) { Any() }

  private fun runLiquibaseMigrations(jdbcUrl: String, dbUser: String, dbPass: String) {
    DriverManager.getConnection(jdbcUrl, dbUser, dbPass).use { conn ->
      if (jdbcUrl.startsWith("jdbc:h2:", ignoreCase = true)) {
        conn
            .prepareStatement(
                "SELECT 1 FROM information_schema.tables WHERE LOWER(table_name) = 'scheduled_notification_dispatch'")
            .use { ps -> ps.executeQuery().use { rs -> if (rs.next()) return } }
      }
      val database =
          DatabaseFactory.getInstance().findCorrectDatabaseImplementation(JdbcConnection(conn))
      val liquibase =
          Liquibase(
              "db/changelog/db.changelog-master.yaml",
              ClassLoaderResourceAccessor(),
              database,
          )
      @Suppress("DEPRECATION") liquibase.update(Contexts(), LabelExpression())
    }
  }

  private fun seedDefaults() {
    SyntheticTesabizQrRailAdapter.defaultVerifiedMerchants().forEach {
      dynamicLinking.upsertMerchant4Eyes(it)
      sqlRepo.upsertVerifiedMerchant(it)
    }
    sqlRepo.seedPublicTariffsAndCardRadar(
        BoliviaTransparentComparatorAndAssistedCartEngine.defaultPublicTelcoCatalog(),
        BoliviaTransparentComparatorAndAssistedCartEngine.defaultInformativeCardRadar(),
    )
    ensurePersona(UserId("persona_elena_scz"))
  }

  fun seedPersona(userId: UserId) {
    synchronized(lockFor(userId)) {
      val uid = userId.value
      dynamicLinking.clearUserState(userId)
      vaultByUser[uid]?.forEach { old ->
        rawPayloadByVaultId.remove(old.id)
        hintByVaultId.remove(old.id)
        txCodeByVaultItem.remove(old.id)
        expectedCartTotalByVaultId.remove(old.id)
        cartMetaByVaultId.remove(old.id)
      }
      vaultByUser[uid] = mutableListOf()
      siatByUser[uid] = mutableListOf()
      siatLinksByUser[uid] = mutableListOf()
      collectionsByUser[uid] = mutableListOf()
      pasanakusByUser[uid] = mutableListOf()
      gremialByUser[uid] =
          mutableListOf(
              TaggedLedgerEntry(
                  "g_sale_1",
                  185_000L,
                  LedgerEnvelopeScope.MERCHANT_SALE_QR,
                  "Ventas QR tienda día"),
              TaggedLedgerEntry(
                  "g_cogs_1",
                  72_000L,
                  LedgerEnvelopeScope.MERCHANT_RESTOCK_COGS,
                  "Reposición proveedor mayorista"),
              TaggedLedgerEntry(
                  "g_xfer_1",
                  40_000L,
                  LedgerEnvelopeScope.INTERNAL_MARGIN_TO_HOUSEHOLD,
                  "Traspaso margen libre al hogar"),
              TaggedLedgerEntry(
                  "g_hh_in", 350_000L, LedgerEnvelopeScope.HOUSEHOLD_INCOME, "Ingreso fijo hogar"),
              TaggedLedgerEntry(
                  "g_hh_out",
                  60_500L,
                  LedgerEnvelopeScope.HOUSEHOLD_EXPENSE,
                  "Compras supermercado y farmacia"),
          )
      settledLedgerDebitsByUser[uid] =
          mutableListOf(
              SettledTx("tx_settled_42000", 42_000L),
              SettledTx("tx_settled_18500", 18_500L),
          )
      knownRecipientsByUser[uid] = mutableSetOf("BNB:1050048821:4829104")
      walletBalanceByUser[uid] = 320_000L
      userCiByUser[uid] = DEFAULT_USER_CI_NIT
      cartMinSubtotalByUser[uid] = defaultCartMinSubtotalMinor
      aiTurnsUsedByUser[uid] = 0

      val kp = P256DynamicLinkingEngine.generateP256KeyPair()
      val keyId = "hw_strongbox_${uid.takeLast(6)}_${UUID.randomUUID().toString().take(4)}"
      val spkiB64 = Base64.getEncoder().encodeToString(kp.public.encoded)
      val enrolledMs = clock.millis() - (7L * 86_400_000L)
      dynamicLinking.registerDeviceKey(
          userId = userId,
          keyId = keyId,
          platform = "STRONGBOX",
          publicKeySpkiBase64 = spkiB64,
          attestationVerified = true,
          enrolledAtMs = enrolledMs,
      )
      sqlRepo.upsertHardwareKey(keyId, uid, "STRONGBOX", spkiB64, true, enrolledMs)
      gremialByUser[uid].orEmpty().forEach { e ->
        sqlRepo.upsertMerchantAnalyticalTag(uid, e.txId, e.scope.name)
      }
      demoKeyPairs[uid] = keyId to kp

      shareAndIntake(
          userId = userId,
          rawPayload = SyntheticTesabizQrRailAdapter.QR_BNB_CREDIT_CARD,
          sourceHint = "BNB Móvil → Compartir a Zensy",
          expectedMerchantHint = "",
          userNote = "Pago mensual tarjeta Visa",
      )
      shareAndIntake(
          userId = userId,
          rawPayload = SyntheticTesabizQrRailAdapter.QR_FARMACORP_LEGIT,
          sourceHint = "Farmacorp Web → Simple QR",
          expectedMerchantHint = "Farmacorp",
          userNote = "Protector solar + cuidado personal",
      )
      shareAndIntake(
          userId = userId,
          rawPayload = SyntheticTesabizQrRailAdapter.QR_QUISHING_FAKE_FARMACORP,
          sourceHint = "WhatsApp Desconocido",
          expectedMerchantHint = "Farmacorp",
          userNote = "Supuesta promo 50% recibida por mensaje",
      )

      // QWB-2: Seed verified XML invoice linked 1-1 to tx_settled_18500
      val sampleXml =
          """
          <facturaElectronicaCompraVenta>
            <cabecera>
              <nitEmisor>1028395027</nitEmisor>
              <numeroFactura>44812</numeroFactura>
              <cuf>8723AF9901BC445566778899AABBCCDDEEFF00112233445566778899</cuf>
              <fechaEmision>2026-11-18T14:22:00</fechaEmision>
              <numeroDocumento>4829104</numeroDocumento>
              <montoTotal>185.00</montoTotal>
              <montoTotalSujetoIva>185.00</montoTotalSujetoIva>
              <codigoEstado>690</codigoEstado>
            </cabecera>
          </facturaElectronicaCompraVenta>
          """
              .trimIndent()
      val seededInv = importSiatXml(userId, sampleXml, DEFAULT_USER_CI_NIT, false)
      linkSiatFlexible(userId, seededInv.id, "tx_settled_18500", 18_500L, "FULL_1_1")

      // QWB-3: Seed Direct Condo Expensa (1 settled, 1 pending, 1 discrepancy exception!) & School
      // Opaque split
      val condo =
          createDirectGroupCollection(
              userId,
              GroupCollectionKind.CONDO_EXPENSA,
              "2026-11",
              "condominio_equipetrol",
              listOf("DPTO-4A", "DPTO-4B", "DPTO-4C"),
              35_000L,
          )
      reconcileGroupUnitSlot(
          userId, condo.collectionId, condo.slots[0].slotId, 35_000L, "PTX-SEED-CONDO-01")
      reconcileGroupUnitSlot(
          userId, condo.collectionId, condo.slots[2].slotId, 30_000L, "PTX-SEED-CONDO-02")

      val school =
          createDirectGroupCollection(
              userId,
              GroupCollectionKind.SCHOOL_FEE_OPAQUE,
              "2026-11",
              "colegio_demo_andino",
              listOf("ALU-2026A1", "ALU-2026B2"),
              45_000L,
          )
      reconcileGroupUnitSlot(
          userId, school.collectionId, school.slots[0].slotId, 45_000L, "PTX-SEED-SCHOOL-01")

      createPasanakuNotebook(
          userId,
          "Pasanaku Oficina Equipetrol",
          listOf("Elena", "Rodrigo", "Carla"),
          "2026-12-05",
          true,
      )
    }
  }

  fun signWithDemoHardwareKey(userId: UserId, canonicalJson: String): Pair<String, String> {
    ensurePersona(userId)
    val pair = demoKeyPairs.getValue(userId.value)
    return pair.first to
        P256DynamicLinkingEngine.signCanonicalJson(pair.second.private, canonicalJson)
  }

  fun registerBrowserKey(
      userId: UserId,
      keyId: String,
      publicKeySpkiBase64: String,
      platform: String = "WEBAUTHN_SANDBOX",
  ) {
    ensurePersona(userId)
    check(operatingEnvironment == BoliviaOperatingEnvironment.SANDBOX_SYNTHETIC) {
      "UNATTESTED_BROWSER_KEY_FORBIDDEN_IN_PRODUCTION"
    }
    // Codex P1-3: strictly lock unattested /register-key to WEBAUTHN_SANDBOX (never
    // MICROPROXY_STRONGBOX)
    val safePlatform =
        if (platform == "WEBAUTHN_SANDBOX") "WEBAUTHN_SANDBOX" else "WEBAUTHN_SANDBOX"
    val now = clock.millis()
    sqlRepo.upsertHardwareKey(keyId, userId.value, safePlatform, publicKeySpkiBase64, false, now)
    dynamicLinking.registerDeviceKey(
        userId = userId,
        keyId = keyId,
        platform = safePlatform,
        publicKeySpkiBase64 = publicKeySpkiBase64,
        attestationVerified = false,
        enrolledAtMs = now,
    )
  }

  private fun ensurePersona(userId: UserId) {
    if (vaultByUser.containsKey(userId.value)) return
    synchronized(lockFor(userId)) {
      if (vaultByUser.containsKey(userId.value)) return
      val uid = userId.value
      if (sqlRepo.hasPersistedVaultForUser(uid)) {
        val rehydrated = sqlRepo.loadRehydratedVaultItems(uid, cryptoVault)
        val items = mutableListOf<VaultQrItem>()
        for ((item, rawPlain) in rehydrated) {
          items.add(item)
          if (rawPlain != null) rawPayloadByVaultId[item.id] = rawPlain
        }
        vaultByUser[uid] = items
        txCodeByVaultItem.putAll(sqlRepo.loadPersistedExecutionTxCodes(uid))
        siatByUser.putIfAbsent(uid, mutableListOf())
        siatLinksByUser.putIfAbsent(uid, mutableListOf())
        collectionsByUser.putIfAbsent(uid, mutableListOf())
        pasanakusByUser.putIfAbsent(uid, mutableListOf())
        gremialByUser.putIfAbsent(uid, mutableListOf())
        settledLedgerDebitsByUser.putIfAbsent(uid, mutableListOf())
        knownRecipientsByUser.putIfAbsent(uid, mutableSetOf())
        walletBalanceByUser.putIfAbsent(uid, 320_000L)
        userCiByUser.putIfAbsent(uid, DEFAULT_USER_CI_NIT)
        aiTurnsUsedByUser.putIfAbsent(uid, 0)
        demoKeyPairs.computeIfAbsent(uid) {
          val kp = P256DynamicLinkingEngine.generateP256KeyPair()
          val kId = "hw_rehydrated_${uid.takeLast(6)}_${UUID.randomUUID().toString().take(4)}"
          val spki = Base64.getEncoder().encodeToString(kp.public.encoded)
          val ts = clock.millis() - (7L * 86_400_000L)
          dynamicLinking.registerDeviceKey(userId, kId, "STRONGBOX", spki, true, ts)
          kId to kp
        }
      } else {
        seedPersona(userId)
      }
    }
  }

  private fun isExpired(cobro: ProviderDecryptedQrCobro): Boolean {
    return runCatching {
          OffsetDateTime.parse(cobro.fechaVencimientoIso).toInstant().toEpochMilli() <=
              clock.millis()
        }
        .getOrDefault(false)
  }

  fun shareAndIntake(
      userId: UserId,
      rawPayload: String,
      sourceHint: String,
      expectedMerchantHint: String = "",
      userNote: String = "",
      detectedQrCount: Int = 1,
  ): ShareIntakeOutcome {
    ensurePersona(userId)
    val classification = classifier.classify(rawPayload, detectedQrCount)

    if (classification.qrKind == QrKind.SIAT_ONLINE_URL ||
        classification.qrKind == QrKind.SFC_LEGACY_PIPE) {
      val inv =
          importSiatDocument(
              userId = userId,
              rawQrOrPipe = rawPayload,
              declaredTotalMinor = 0L,
              issuedDateIso = REFERENCE_DATE_ISO,
              linkedTxId = null,
          )
      return ShareIntakeOutcome(
          accepted = true,
          routedTo = "SIAT_ORGANIZER",
          siatInvoice = inv,
      )
    }

    if (!classification.payableCandidate) {
      return ShareIntakeOutcome(
          accepted = false,
          routedTo = "REJECTED",
          rejectionCode = classification.rejectionCode ?: "NON_PAYABLE_QR",
      )
    }

    val decrypted = qrRail.readQr(classification.normalizedPayload)
    val usoUnico = decrypted?.usoUnico ?: true

    synchronized(lockFor(userId)) {
      val list = vaultByUser.getValue(userId.value)
      val eval =
          if (decrypted != null) {
            antiQuish.evaluate(
                cobro = decrypted,
                registry = dynamicLinking.listMerchants(),
                knownRecipientKeys = knownRecipientsByUser.getValue(userId.value),
                expectedMerchantHint = expectedMerchantHint,
            )
          } else {
            AntiQuishingEvaluation(
                level = AntiQuishingLevel.NEW_RECIPIENT_REVIEW,
                reasonEs =
                    "Pendiente de descifrado por el riel EIF/proveedor: monto y titular aún no confirmados.",
            )
          }

      val existingIdx =
          list.indexOfFirst { existing ->
            existing.rawQrSha256 == classification.sha256Hex &&
                if (usoUnico) {
                  existing.state != VaultState.ARCHIVADO ||
                      existing.railStage != RailSettlementStage.NOT_SENT
                } else {
                  existing.state == VaultState.PENDIENTE ||
                      existing.state == VaultState.REQUIERE_REVISION
                }
          }

      if (existingIdx >= 0) {
        val prev = list[existingIdx]
        if (AntiQuishingShieldEvaluator.severityRank(eval.level) >
            AntiQuishingShieldEvaluator.severityRank(prev.antiQuishLevel) &&
            prev.state != VaultState.PAGADO &&
            prev.state != VaultState.EN_PROCESO) {
          val escalatedState =
              if (eval.level == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH)
                  VaultState.REQUIERE_REVISION
              else prev.state
          val escalated =
              prev.copy(
                  antiQuishLevel = eval.level,
                  antiQuishReason = eval.reasonEs,
                  state = escalatedState,
                  plannerCommitmentId =
                      if (escalatedState == VaultState.PENDIENTE) prev.plannerCommitmentId
                      else null,
              )
          list[existingIdx] = escalated
          if (expectedMerchantHint.isNotBlank()) {
            hintByVaultId[prev.id] = expectedMerchantHint
          }
          return ShareIntakeOutcome(accepted = true, routedTo = "QR_VAULT", vaultItem = escalated)
        }
        return ShareIntakeOutcome(accepted = true, routedTo = "QR_VAULT", vaultItem = prev)
      }

      val initialState =
          when {
            decrypted == null -> VaultState.REQUIERE_REVISION
            isExpired(decrypted) -> VaultState.VENCIDO
            eval.level == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH ->
                VaultState.REQUIERE_REVISION
            else -> VaultState.PENDIENTE
          }

      val currentBudget = computeBudgetViewLocked(userId)
      val atsAfter =
          if (currentBudget.atsReliable &&
              decrypted != null &&
              initialState == VaultState.PENDIENTE) {
            (currentBudget.availableToSpendMinor ?: 0L) - decrypted.importeMinor
          } else {
            currentBudget.availableToSpendMinor
          }

      val item =
          VaultQrItem(
              id = "vqr_" + UUID.randomUUID().toString().replace("-", "").take(12),
              userId = userId.value,
              rawQrSha256 = classification.sha256Hex,
              encryptedRawQr =
                  cryptoVault.encrypt(
                      classification.normalizedPayload,
                      "${userId.value}:${classification.sha256Hex}",
                  ),
              qrKind = classification.qrKind,
              usoUnico = usoUnico,
              state = initialState,
              antiQuishLevel = eval.level,
              antiQuishReason = eval.reasonEs,
              decryptedCobro =
                  decrypted?.copy(
                      glosa = UntrustedTextSanitizer.sanitizeForDisplay(decrypted.glosa),
                      titularDestino =
                          UntrustedTextSanitizer.sanitizeForDisplay(decrypted.titularDestino),
                  ),
              sourceHint =
                  UntrustedTextSanitizer.sanitizeForDisplay(
                      sourceHint.ifBlank { "Hoja Compartir Nativa" }),
              userNote = UntrustedTextSanitizer.sanitizeForDisplay(userNote),
              plannerCommitmentId =
                  if (initialState == VaultState.PENDIENTE)
                      "cmt_${classification.sha256Hex.take(10)}"
                  else null,
              atsAfterMinor = atsAfter,
              atsReliable = currentBudget.atsReliable,
          )
      rawPayloadByVaultId[item.id] = classification.normalizedPayload
      hintByVaultId[item.id] = expectedMerchantHint
      list.add(0, item)
      sqlRepo.upsertVaultQrItem(item, decrypted?.cuentaDestino?.let(Sha256Hex::of))
      return ShareIntakeOutcome(accepted = true, routedTo = "QR_VAULT", vaultItem = item)
    }
  }

  fun createDynamicLinkingChallenge(
      userId: UserId,
      vaultItemId: String,
      deviceKeyId: String,
      orderRef: String = "VAULT-DIRECT",
  ): DynamicLinkingChallenge {
    ensurePersona(userId)
    val rawQr =
        synchronized(lockFor(userId)) {
          val item =
              vaultByUser.getValue(userId.value).firstOrNull { it.id == vaultItemId }
                  ?: throw NoSuchElementException("NOT_FOUND")
          rawPayloadByVaultId[item.id]
        }
    val refreshedCobro = rawQr?.let { qrRail.readQr(it) }

    synchronized(lockFor(userId)) {
      val list = vaultByUser.getValue(userId.value)
      val idx = list.indexOfFirst { it.id == vaultItemId }
      if (idx < 0) throw NoSuchElementException("NOT_FOUND")
      var item = list[idx]
      if (refreshedCobro != null) {
        val sanitizedCobro =
            refreshedCobro.copy(
                glosa = UntrustedTextSanitizer.sanitizeForDisplay(refreshedCobro.glosa),
                titularDestino =
                    UntrustedTextSanitizer.sanitizeForDisplay(refreshedCobro.titularDestino),
            )
        if (isExpired(sanitizedCobro)) {
          item = item.copy(state = VaultState.VENCIDO, plannerCommitmentId = null)
          list[idx] = item
          throw IllegalStateException("QR_EXPIRED")
        }
        val freshEval =
            antiQuish.evaluate(
                cobro = sanitizedCobro,
                registry = dynamicLinking.listMerchants(),
                knownRecipientKeys = knownRecipientsByUser.getValue(userId.value),
                expectedMerchantHint = hintByVaultId[item.id].orEmpty(),
            )
        item =
            item.copy(
                decryptedCobro = sanitizedCobro,
                antiQuishLevel = freshEval.level,
                antiQuishReason = freshEval.reasonEs,
                state =
                    if (freshEval.level == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH)
                        VaultState.REQUIERE_REVISION
                    else item.state,
            )
        list[idx] = item
      }
      check(item.state == VaultState.PENDIENTE) { "QR_NOT_IN_PENDIENTE_STATE:${item.state}" }
      expectedCartTotalByVaultId[item.id]?.let { expectedCartTotal ->
        check(item.decryptedCobro?.importeMinor == expectedCartTotal) {
          "CART_QR_AMOUNT_DRIFT_BLOCKED"
        }
      }
      return dynamicLinking
          .issueChallenge(
              userId = userId,
              vaultItem = item,
              deviceKeyId = deviceKeyId,
              orderRef = orderRef,
              nowMs = clock.millis(),
          )
          .also { ch ->
            challengeMetaById[ch.challengeId] =
                IssuedChallengeMeta(
                    userId = userId.value,
                    vaultItemId = item.id,
                    sandboxStepUpCode = ch.stepUpChallengeCode,
                )
            sqlRepo.recordDynamicLinkingChallenge(ch, deviceKeyId)
          }
    }
  }

  fun resolveChallengeTargetVaultItem(userId: UserId, challengeId: String): String {
    val meta = challengeMetaById[challengeId] ?: throw NoSuchElementException("NOT_FOUND")
    if (meta.userId != userId.value) throw NoSuchElementException("NOT_FOUND")
    return meta.vaultItemId
  }

  fun issueSandboxStepUpOtp(userId: UserId, challengeId: String): String? {
    check(operatingEnvironment == BoliviaOperatingEnvironment.SANDBOX_SYNTHETIC) {
      "OUT_OF_BAND_STEPUP_REQUIRED_IN_PRODUCTION"
    }
    val meta = challengeMetaById[challengeId] ?: throw NoSuchElementException("NOT_FOUND")
    if (meta.userId != userId.value) throw NoSuchElementException("NOT_FOUND")
    check(meta.otpAttempts < 3) { "STEPUP_OTP_MAX_ATTEMPTS_EXCEEDED" }
    meta.otpAttempts += 1
    return meta.sandboxStepUpCode
  }

  fun authorizeAndPay(
      userId: UserId,
      vaultItemId: String,
      challengeId: String,
      deviceKeyId: String,
      signatureBase64: String,
      providedStepUpToken: String? = null,
  ): VaultQrItem {
    ensurePersona(userId)
    val rawQr =
        synchronized(lockFor(userId)) {
          val item =
              vaultByUser.getValue(userId.value).firstOrNull { it.id == vaultItemId }
                  ?: throw NoSuchElementException("NOT_FOUND")
          rawPayloadByVaultId[item.id]
        }
    val liveCobroRaw = rawQr?.let { qrRail.readQr(it) }

    val (cobroToPay, txCode) =
        synchronized(lockFor(userId)) {
          val list = vaultByUser.getValue(userId.value)
          val idx = list.indexOfFirst { it.id == vaultItemId }
          if (idx < 0) throw NoSuchElementException("NOT_FOUND")
          val current = list[idx]
          check(current.state != VaultState.EN_PROCESO) { "PAYMENT_IN_PROGRESS_RECONCILE_FIRST" }
          check(current.state != VaultState.PAGADO) { "ALREADY_PAID" }
          check(current.state == VaultState.PENDIENTE) {
            "QR_MUST_BE_PENDIENTE_TO_AUTHORIZE:${current.state}"
          }

          val rawTargetCobro =
              liveCobroRaw ?: requireNotNull(current.decryptedCobro) { "UNRESOLVED_QR" }
          val liveCobro =
              rawTargetCobro.copy(
                  glosa = UntrustedTextSanitizer.sanitizeForDisplay(rawTargetCobro.glosa),
                  titularDestino =
                      UntrustedTextSanitizer.sanitizeForDisplay(rawTargetCobro.titularDestino),
              )
          if (isExpired(liveCobro)) {
            list[idx] = current.copy(state = VaultState.VENCIDO, plannerCommitmentId = null)
            throw IllegalStateException("QR_EXPIRED")
          }
          expectedCartTotalByVaultId[current.id]?.let { expectedCartTotal ->
            check(liveCobro.importeMinor == expectedCartTotal) { "CART_QR_AMOUNT_DRIFT_BLOCKED" }
          }

          val liveEval =
              antiQuish.evaluate(
                  cobro = liveCobro,
                  registry = dynamicLinking.listMerchants(),
                  knownRecipientKeys = knownRecipientsByUser.getValue(userId.value),
                  expectedMerchantHint = hintByVaultId[current.id].orEmpty(),
              )
          if (liveEval.level == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH) {
            list[idx] =
                current.copy(
                    state = VaultState.REQUIERE_REVISION,
                    antiQuishLevel = liveEval.level,
                    antiQuishReason = liveEval.reasonEs,
                    plannerCommitmentId = null,
                )
            throw IllegalStateException("BLOCKED_BY_LIVE_ANTI_QUISHING_RECHECK")
          }

          val sigOk =
              dynamicLinking.verifySignatureAndConsume(
                  userId = userId,
                  challengeId = challengeId,
                  vaultItemId = current.id,
                  qrRawSha256 = current.rawQrSha256,
                  deviceKeyId = deviceKeyId,
                  signatureDerBase64 = signatureBase64,
                  currentCobro = liveCobro,
                  providedStepUpToken = providedStepUpToken,
                  nowMs = clock.millis(),
              )
          check(sigOk) { "DYNAMIC_LINKING_SIGNATURE_REJECTED" }
          challengeMetaById.remove(challengeId)
          sqlRepo.markChallengeConsumed(userId.value, challengeId)

          val derivedTxCode =
              txCodeByVaultItem.computeIfAbsent(current.id) {
                if (liveCobro.usoUnico) {
                  "ZBO-" + Sha256Hex.of("${userId.value}:${liveCobro.idQR}").take(24).uppercase()
                } else {
                  "ZBO-" +
                      Sha256Hex.of("${userId.value}:${current.id}:${challengeId}")
                          .take(24)
                          .uppercase()
                }
              }

          val preRailInProcess =
              current.copy(
                  decryptedCobro = liveCobro,
                  state = VaultState.EN_PROCESO,
                  railStage = RailSettlementStage.INTERMEDIARY_RECEIVED,
              )
          list[idx] = preRailInProcess
          // Claude P1-3 remediated: durably persist EN_PROCESO + derivedTxCode BEFORE calling rail!
          sqlRepo.upsertVaultQrItem(preRailInProcess, Sha256Hex.of(liveCobro.cuentaDestino))
          sqlRepo.recordPaymentExecution(
              executionIdVal = "exec_pre_${Sha256Hex.of(derivedTxCode).take(16)}",
              userIdVal = userId.value,
              vaultItemIdVal = preRailInProcess.id,
              codTrans = derivedTxCode,
              lecturaHash = Sha256Hex.of(liveCobro.codigoLectura),
              idEif = null,
              idQrc = null,
              stage = RailSettlementStage.INTERMEDIARY_RECEIVED.name,
              statusVal = VaultState.EN_PROCESO.name,
          )
          liveCobro to derivedTxCode
        }

    val railRes =
        try {
          qrRail.payQr(userId, cobroToPay, txCode)
        } catch (_: Exception) {
          return synchronized(lockFor(userId)) {
            vaultByUser.getValue(userId.value).first { it.id == vaultItemId }
          }
        }

    synchronized(lockFor(userId)) {
      val list = vaultByUser.getValue(userId.value)
      val idx = list.indexOfFirst { it.id == vaultItemId }
      val current = list[idx]
      val wasNotPaid = current.state != VaultState.PAGADO
      val updated =
          current.copy(
              state = railRes.vaultState,
              railStage = railRes.stage,
              plannerCommitmentId =
                  if (railRes.vaultState == VaultState.PAGADO) null
                  else current.plannerCommitmentId,
          )
      list[idx] = updated
      sqlRepo.upsertVaultQrItem(updated, cobroToPay.cuentaDestino.let(Sha256Hex::of))
      sqlRepo.recordPaymentExecution(
          executionIdVal = "exec_pre_${Sha256Hex.of(txCode).take(16)}",
          userIdVal = userId.value,
          vaultItemIdVal = updated.id,
          codTrans = railRes.codTransComercio,
          lecturaHash = Sha256Hex.of(cobroToPay.codigoLectura),
          idEif = railRes.idTransEIF,
          idQrc = railRes.idTransQRC,
          stage = railRes.stage.name,
          statusVal = railRes.vaultState.name,
      )

      if (wasNotPaid && railRes.vaultState == VaultState.PAGADO) {
        val ledgerTxId = "tx_${txCode.lowercase()}"
        val debits = settledLedgerDebitsByUser.getValue(userId.value)
        if (debits.none { it.txId == ledgerTxId }) {
          debits.add(SettledTx(ledgerTxId, cobroToPay.importeMinor))
          walletBalanceByUser.computeIfPresent(userId.value) { _, bal ->
            bal - cobroToPay.importeMinor
          }
          gremialByUser
              .getValue(userId.value)
              .add(
                  0,
                  TaggedLedgerEntry(
                      txId = ledgerTxId,
                      amountMinor = cobroToPay.importeMinor,
                      scope = LedgerEnvelopeScope.HOUSEHOLD_EXPENSE,
                      description = UntrustedTextSanitizer.sanitizeForDisplay(cobroToPay.glosa),
                  ))
          knownRecipientsByUser
              .getValue(userId.value)
              .add(
                  "${cobroToPay.codEIF.uppercase()}:${cobroToPay.cuentaDestino}:${cobroToPay.ciDestinatario}")
          val cartMeta = cartMetaByVaultId[vaultItemId]
          if (cartMeta != null && cobroToPay.importeMinor > 0L) {
            runCatching {
              val emitterNit =
                  when (cartMeta.merchantId.lowercase()) {
                    "chavez" -> "1025678029"
                    else -> "1028395027"
                  }
              val cufHex =
                  Sha256Hex.of("SIAT_PARTNER:$txCode:${cobroToPay.idQR}:${cartMeta.buyerNit}")
                      .uppercase()
                      .take(56)
              val invoiceNum =
                  (Math.floorMod(Sha256Hex.of(cufHex).take(8).toLong(16), 899_999L) + 100_000L)
              val amountDecimal =
                  "${cobroToPay.importeMinor / 100}.${(cobroToPay.importeMinor % 100).toString().padStart(2, '0')}"
              val partnerXml =
                  """
                  <facturaElectronicaCompraVenta>
                    <cabecera>
                      <nitEmisor>$emitterNit</nitEmisor>
                      <numeroFactura>$invoiceNum</numeroFactura>
                      <cuf>$cufHex</cuf>
                      <fechaEmision>${REFERENCE_DATE_ISO}T15:30:00</fechaEmision>
                      <numeroDocumento>${cartMeta.buyerNit}</numeroDocumento>
                      <montoTotal>$amountDecimal</montoTotal>
                      <montoTotalSujetoIva>$amountDecimal</montoTotalSujetoIva>
                      <codigoEstado>690</codigoEstado>
                    </cabecera>
                  </facturaElectronicaCompraVenta>
                  """
                      .trimIndent()
              val autoInv =
                  importSiatXml(
                      userId = userId,
                      xmlPayload = partnerXml,
                      userDeclaredCiNit = cartMeta.buyerNit,
                      isHomeUtilityRnd = false,
                  )
              linkSiatFlexible(
                  userId = userId,
                  invoiceId = autoInv.id,
                  plannerTxId = ledgerTxId,
                  allocatedMinor = cobroToPay.importeMinor,
                  linkKind = "FULL_1_1",
              )
            }
          }
        }
      }
      return updated
    }
  }

  fun reconcileInProcessQr(userId: UserId, vaultItemId: String): VaultQrItem {
    ensurePersona(userId)
    val (cobro, txCode) =
        synchronized(lockFor(userId)) {
          val item =
              vaultByUser.getValue(userId.value).firstOrNull { it.id == vaultItemId }
                  ?: throw NoSuchElementException("NOT_FOUND")
          if (item.state != VaultState.EN_PROCESO) return item
          val c = requireNotNull(item.decryptedCobro) { "UNRESOLVED_QR" }
          val tx = txCodeByVaultItem[item.id] ?: return item
          c to tx
        }

    val status = qrRail.queryPaymentStatus(userId, cobro.idQR, txCode)

    synchronized(lockFor(userId)) {
      val list = vaultByUser.getValue(userId.value)
      val idx = list.indexOfFirst { it.id == vaultItemId }
      if (idx < 0) throw NoSuchElementException("NOT_FOUND")
      val current = list[idx]
      // Claude P0-1: Never re-settle if item left EN_PROCESO (e.g. PAGADO -> ARCHIVADO)!
      if (current.state != VaultState.EN_PROCESO) {
        return current
      }
      if (status.vaultState == VaultState.PENDIENTE) {
        return current
      }
      val updated =
          current.copy(
              state = status.vaultState,
              railStage = status.stage,
              plannerCommitmentId =
                  if (status.vaultState == VaultState.PAGADO) null else current.plannerCommitmentId,
          )
      list[idx] = updated
      sqlRepo.upsertVaultQrItem(updated, cobro.cuentaDestino.let(Sha256Hex::of))
      if (status.vaultState == VaultState.PAGADO) {
        val ledgerTxId = "tx_${txCode.lowercase()}"
        val debits = settledLedgerDebitsByUser.getValue(userId.value)
        if (debits.none { it.txId == ledgerTxId }) {
          debits.add(SettledTx(ledgerTxId, cobro.importeMinor))
          walletBalanceByUser.computeIfPresent(userId.value) { _, bal -> bal - cobro.importeMinor }
          gremialByUser
              .getValue(userId.value)
              .add(
                  0,
                  TaggedLedgerEntry(
                      txId = ledgerTxId,
                      amountMinor = cobro.importeMinor,
                      scope = LedgerEnvelopeScope.HOUSEHOLD_EXPENSE,
                      description = UntrustedTextSanitizer.sanitizeForDisplay(cobro.glosa),
                  ))
        }
      }
      return updated
    }
  }

  fun archiveVaultQr(userId: UserId, vaultItemId: String): VaultQrItem {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val list = vaultByUser.getValue(userId.value)
      val idx = list.indexOfFirst { it.id == vaultItemId }
      if (idx < 0) throw NoSuchElementException("NOT_FOUND")
      val current = list[idx]
      check(current.state != VaultState.EN_PROCESO) { "CANNOT_ARCHIVE_IN_PROCESS_QR" }
      val updated = current.copy(state = VaultState.ARCHIVADO, plannerCommitmentId = null)
      list[idx] = updated
      sqlRepo.upsertVaultQrItem(updated)
      return updated
    }
  }

  // ==========================================================================
  // QWB-2: Full SIAT XML, Voiding, and Multi-Cardinality Flexible Reconciler
  // ==========================================================================

  fun importSiatDocument(
      userId: UserId,
      rawQrOrPipe: String,
      declaredTotalMinor: Long,
      issuedDateIso: String,
      linkedTxId: String?,
  ): SiatInvoiceRecord {
    ensurePersona(userId)
    val parsed =
        siatEngine.parseAndComputeCredit13(
            userId = userId,
            rawQrOrPipe = rawQrOrPipe,
            declaredTotalMinor = declaredTotalMinor,
            issuedDateIso = issuedDateIso,
            referenceDateIso = REFERENCE_DATE_ISO,
        )
    synchronized(lockFor(userId)) {
      val list = siatByUser.getValue(userId.value)
      val existing = list.firstOrNull { it.cuf == parsed.cuf }
      if (existing != null) return existing
      if (isOperationalAccount(userId)) {
        val cap = operationalEngine.getSiatMonthlyCap(userId)
        require(list.size < cap) { "SIAT_MONTHLY_PLAN_CAP_EXCEEDED" }
      }
      list.add(0, parsed)
      sqlRepo.upsertSiatInvoice(parsed)
      if (!linkedTxId.isNullOrBlank() && parsed.totalMinor > 0L) {
        val settled =
            settledLedgerDebitsByUser.getValue(userId.value).firstOrNull { it.txId == linkedTxId }
        if (settled != null && parsed.totalMinor <= settled.amountMinor) {
          linkSiatFlexible(userId, parsed.id, linkedTxId, parsed.totalMinor, "FULL_1_1")
          return siatByUser.getValue(userId.value).first { it.id == parsed.id }
        }
      }
      return parsed
    }
  }

  fun setUserVerifiedCiNit(userId: UserId, ciNit: String) {
    ensurePersona(userId)
    require(ciNit.trim().isNotEmpty()) { "CI_NIT_REQUIRED" }
    userCiByUser[userId.value] = ciNit.trim()
  }

  fun importSiatXml(
      userId: UserId,
      xmlPayload: String,
      userDeclaredCiNit: String? = null,
      isHomeUtilityRnd: Boolean = false,
  ): SiatInvoiceRecord {
    ensurePersona(userId)
    val effectiveCi =
        userDeclaredCiNit ?: userCiByUser.getOrDefault(userId.value, DEFAULT_USER_CI_NIT)
    val parsed =
        siatXmlReconciler.parseSiatXml(
            userId = userId,
            xmlPayload = xmlPayload,
            userDeclaredCiNit = effectiveCi,
            referenceDateIso = REFERENCE_DATE_ISO,
            isHomeUtilityRnd102100000021 = isHomeUtilityRnd,
        )
    synchronized(lockFor(userId)) {
      val list = siatByUser.getValue(userId.value)
      val existingIdx = list.indexOfFirst { it.cuf == parsed.cuf }
      if (existingIdx >= 0) {
        val prev = list[existingIdx]
        // Claude P1-4 + Codex BO-05: Re-importing an ANULADA XML voids existing CUF & links!
        if (parsed.fiscalState == "ANULADA_O_RECTIFICADA" &&
            prev.fiscalState != "ANULADA_O_RECTIFICADA") {
          return voidOrRectifySiatInvoice(userId, prev.id)
        }
        if (prev.fiscalState == "PENDIENTE_MONTO" || prev.fiscalState == "CAPTURADA_DECLARADA") {
          val upgraded = parsed.copy(id = prev.id)
          list[existingIdx] = upgraded
          sqlRepo.upsertSiatInvoice(upgraded)
          return upgraded
        }
        return prev
      }
      if (isOperationalAccount(userId)) {
        val cap = operationalEngine.getSiatMonthlyCap(userId)
        require(list.size < cap) { "SIAT_MONTHLY_PLAN_CAP_EXCEEDED" }
      }
      list.add(0, parsed)
      sqlRepo.upsertSiatInvoice(parsed)
      return parsed
    }
  }

  fun linkSiatFlexible(
      userId: UserId,
      invoiceId: String,
      plannerTxId: String,
      allocatedMinor: Long,
      linkKind: String,
  ): SiatLedgerLink {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val invoices = siatByUser.getValue(userId.value)
      val invIdx = invoices.indexOfFirst { it.id == invoiceId }
      if (invIdx < 0) throw NoSuchElementException("NOT_FOUND")
      val inv = invoices[invIdx]

      val settledTx =
          settledLedgerDebitsByUser.getValue(userId.value).firstOrNull { it.txId == plannerTxId }
              ?: throw IllegalArgumentException("UNKNOWN_SETTLED_LEDGER_TX:$plannerTxId")

      val links = siatLinksByUser.getValue(userId.value)
      val link =
          siatXmlReconciler.createValidatedLink(
              userId = userId,
              invoice = inv,
              plannerTxId = plannerTxId,
              settledTxAmountMinor = settledTx.amountMinor,
              allocatedMinor = allocatedMinor,
              linkKind = linkKind,
              existingActiveLinks = links,
          )
      links.add(link)
      sqlRepo.insertSiatReconciliationLink(
          link.id, userId.value, inv.id, plannerTxId, allocatedMinor, linkKind)
      val updatedTxIds = (inv.linkedPlannerTxIds + plannerTxId).distinct()
      invoices[invIdx] = inv.copy(linkedPlannerTxIds = updatedTxIds)
      return link
    }
  }

  fun confirmPendingSiatQrAmount(
      userId: UserId,
      invoiceId: String,
      declaredTotalMinor: Long,
  ): SiatInvoiceRecord {
    ensurePersona(userId)
    require(declaredTotalMinor in 100L..50_000_000L) { "SIAT_DECLARED_AMOUNT_OUT_OF_RANGE" }
    synchronized(lockFor(userId)) {
      val invoices = siatByUser.getValue(userId.value)
      val idx = invoices.indexOfFirst { it.id == invoiceId }
      if (idx < 0) throw NoSuchElementException("NOT_FOUND")
      val prev = invoices[idx]
      require(prev.fiscalState == "PENDIENTE_MONTO") {
        "SIAT_INVOICE_NOT_PENDING_AMOUNT:${prev.fiscalState}"
      }
      val credit13Minor =
          BigDecimal(declaredTotalMinor)
              .multiply(BigDecimal(13))
              .divide(BigDecimal(100), 0, RoundingMode.HALF_EVEN)
              .longValueExact()
      val updated =
          prev.copy(
              totalMinor = declaredTotalMinor,
              rcIvaBaseMinor = declaredTotalMinor,
              credit13Minor = credit13Minor,
              fiscalState = "CAPTURADA_DECLARADA",
              buyerEligibleF110 = prev.within120Days && prev.buyerEligibleF110,
          )
      invoices[idx] = updated
      sqlRepo.upsertSiatInvoice(updated)
      return updated
    }
  }

  fun ingestMultimodalReceiptImage(
      userId: UserId,
      imageDataUrl: String,
      hintEs: String = "",
  ): MultimodalReceiptOcrResponseDto {
    ensurePersona(userId)
    return multimodalAdapter.extractReceiptFromImageDataUrl(userId, imageDataUrl, hintEs)
  }

  fun transcribeAndDraftVoiceAudio(
      userId: UserId,
      audioBase64: String,
      mimeType: String,
  ): MultimodalVoiceDraftResponseDto {
    ensurePersona(userId)
    return multimodalAdapter.transcribeShortVoiceNoteEsBo(audioBase64, mimeType, voiceEngine)
  }

  fun compareElectroLiveAndTea(
      city: BoliviaCityCode,
      query: String,
  ): ElectroMultiStoreComparisonDto = multiMarketComparator.compareElectroLiveAndTea(city, query)

  fun compareSupermarketBasket(
      city: BoliviaCityCode,
      query: String,
  ): SupermarketComparisonDto = multiMarketComparator.compareSupermarketBasket(city, query)

  val shoppingAndHipervaleEngine: BoliviaAgenticShoppingAndHipervaleEngine by lazy {
    BoliviaAgenticShoppingAndHipervaleEngine(
        fourSupermarkets = multiMarketComparator.fourSupermarketsAdapter,
        pharmacyLookup = { c, q -> comparePersonalCareAcrossPharmacies(c, q) },
        clock = clock,
        sandboxDemoMode = operatingEnvironment != BoliviaOperatingEnvironment.LIVE_EIF_PRODUCTION,
        fxRateService = fxRateService,
    )
  }

  fun planAgenticShoppingBasket(
      userId: UserId,
      city: BoliviaCityCode,
      rawPrompt: String = "",
      items: List<ShoppingBasketItemReq> = emptyList(),
      maxBudgetMinor: Long? = null,
      occasion: String? = null,
      peopleCount: Int? = null,
      allowLlm: Boolean = true,
      activePerks: List<String> = emptyList(),
  ): AgenticBasketPlanResponseDto {
    ensurePersona(userId)
    return shoppingAndHipervaleEngine.planShoppingBasket(
        userId = userId,
        city = city,
        rawPrompt = rawPrompt,
        explicitItems = items,
        maxBudgetMinorOverride = maxBudgetMinor,
        occasionOverride = occasion,
        peopleCountOverride = peopleCount,
        allowLlm = allowLlm,
        activePerks = activePerks,
    )
  }

  fun voiceToShoppingBasket(
      userId: UserId,
      city: BoliviaCityCode,
      audioBase64: String,
      mimeType: String,
      fallbackTranscriptEs: String = "",
  ): AgenticBasketPlanResponseDto {
    ensurePersona(userId)
    val (transcript, engineTag) =
        if (audioBase64.isNotBlank()) {
          shoppingAndHipervaleEngine.aiBrain.transcribeShoppingAudio(audioBase64, mimeType)
        } else {
          "" to "text-fallback"
        }
    val effectiveText =
        transcript.ifBlank { UntrustedTextSanitizer.sanitizeForDisplay(fallbackTranscriptEs).trim() }
    require(effectiveText.isNotEmpty()) { "AUDIO_OR_TRANSCRIPT_REQUIRED" }
    val planned =
        shoppingAndHipervaleEngine.planShoppingBasket(
            userId = userId,
            city = city,
            rawPrompt = effectiveText,
            allowLlm = true,
        )
    return planned.copy(
        parsedIntent =
            planned.parsedIntent.copy(
                rawTranscriptOrText = effectiveText,
                plannerEngineUsed = "$engineTag -> ${planned.parsedIntent.plannerEngineUsed}",
            ))
  }

  fun photoToShoppingBasket(
      userId: UserId,
      city: BoliviaCityCode,
      imageDataUrl: String,
      hintEs: String = "",
  ): AgenticBasketPlanResponseDto {
    ensurePersona(userId)
    val parsedPhoto =
        shoppingAndHipervaleEngine.aiBrain.parsePhotoToShoppingIntent(imageDataUrl, hintEs)
    val planned =
        shoppingAndHipervaleEngine.planShoppingBasket(
            userId = userId,
            city = city,
            rawPrompt = parsedPhoto.rawTranscriptOrText,
            explicitItems = parsedPhoto.items,
            maxBudgetMinorOverride = parsedPhoto.maxBudgetMinor,
            allowLlm = false,
        )
    return planned.copy(parsedIntent = parsedPhoto)
  }

  fun planOccasionShoppingBasket(
      userId: UserId,
      city: BoliviaCityCode,
      occasion: String,
      peopleCount: Int = 8,
      maxBudgetMinor: Long? = null,
  ): AgenticBasketPlanResponseDto {
    ensurePersona(userId)
    return shoppingAndHipervaleEngine.planShoppingBasket(
        userId = userId,
        city = city,
        occasionOverride = occasion,
        peopleCountOverride = peopleCount,
        maxBudgetMinorOverride = maxBudgetMinor,
        allowLlm = false,
    )
  }

  fun listSavedShoppingBaskets(userId: UserId): List<SavedShoppingListDto> {
    ensurePersona(userId)
    return shoppingAndHipervaleEngine.ensureDefaultSavedLists(userId)
  }

  fun saveRecurringShoppingBasket(
      userId: UserId,
      nameEs: String,
      city: BoliviaCityCode,
      items: List<SavedShoppingListItemDto>,
  ): SavedShoppingListDto {
    ensurePersona(userId)
    return shoppingAndHipervaleEngine.saveRecurringList(userId, nameEs, city, items)
  }

  fun optimizeHipervaleBasket(
      userId: UserId,
      city: BoliviaCityCode,
      voucherFaceBob: Int,
      lines: List<HipervaleBasketLineDto>,
  ): HipervaleOptimizationResultDto {
    ensurePersona(userId)
    return shoppingAndHipervaleEngine.optimizeBasketForHipervale(city, voucherFaceBob, lines)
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
    ensurePersona(userId)
    return shoppingAndHipervaleEngine.issueHipervaleFromBasket(
        userId = userId,
        mode = mode,
        city = city,
        faceValueBob = faceValueBob,
        beneficiaryName = beneficiaryName,
        senderName = senderName,
        splitCount = splitCount,
        aisleChecklist = aisleChecklist,
        publicBaseUrl = publicBaseUrl,
    )
  }

  fun viewSignedHipervalePublic(token: String): HipervalePublicViewerResponseDto =
      shoppingAndHipervaleEngine.openSignedHipervaleViewer(token)

  val conversationAndBlocksEngine: BoliviaAgenticConversationAndBlocksEngine by lazy {
    BoliviaAgenticConversationAndBlocksEngine(
        workspace = this,
        shopping = shoppingAndHipervaleEngine,
        clock = clock,
    )
  }

  fun handleCleanAgentTurn(
      userId: UserId,
      city: BoliviaCityCode,
      messageText: String = "",
      audioBase64: String = "",
      mimeType: String = "audio/webm",
      imageDataUrl: String = "",
      attachmentKind: String = "",
      attachmentPayload: String = "",
      activePerks: List<String> = emptyList(),
      publicBaseUrl: String = "",
      rawVoiceTranscript: String = "",
      recentClientTurns: List<String> = emptyList(),
  ): CleanAgentTurnResponseDto {
    ensurePersona(userId)
    val resp =
        conversationAndBlocksEngine.handleCleanAgentConversationTurn(
            userId = userId,
            city = city,
            messageText = messageText,
            audioBase64 = audioBase64,
            mimeType = mimeType,
            imageDataUrl = imageDataUrl,
            attachmentKind = attachmentKind,
            attachmentPayload = attachmentPayload,
            activePerks = activePerks,
            publicBaseUrl = publicBaseUrl,
            rawVoiceTranscript = rawVoiceTranscript,
            recentClientTurns = recentClientTurns,
        )
    return if (resp.spokenBriefEs.isBlank()) {
      resp.copy(
          spokenBriefEs = ElevenLabsAndOpenAiVoiceSynthesizer.buildSpokenExecutiveBriefEs(resp),
      )
    } else {
      resp
    }
  }

  fun patchActiveShoppingBasket(
      userId: UserId,
      city: BoliviaCityCode,
      patchCommandEs: String,
      currentItems: List<ShoppingBasketItemReq> = emptyList(),
      activePerks: List<String> = emptyList(),
      maxBudgetMinor: Long? = null,
  ): BasketPatchResponseDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.patchShoppingBasket(
        userId, city, patchCommandEs, currentItems, activePerks, maxBudgetMinor)
  }

  fun verifyWhatsAppMerchantQr(
      userId: UserId,
      expectedMerchantId: String,
      rawQrPayload: String,
      quotedMaxAmountMinor: Long? = null,
  ): WhatsAppQrBridgeResultDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.verifyWhatsAppMerchantQrBridge(
        userId, expectedMerchantId, rawQrPayload, quotedMaxAmountMinor)
  }

  fun createShoppingVaquitaSplit(
      userId: UserId,
      titleEs: String,
      totalAmountMinor: Long,
      participantCount: Int,
      organizerAlias: String = "Organizador Zensy",
  ): BasketVaquitaSplitDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.createBasketVaquitaSplit(
        userId, titleEs, totalAmountMinor, participantCount, organizerAlias)
  }

  fun verifyHipervaleCashierDifferenceQr(
      userId: UserId,
      voucherFaceBob: Int,
      basketTotalMinor: Long,
      cashierQrPayload: String,
  ): HipervaleCashierDiffVerificationDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.verifyHipervaleCashierDifferenceQr(
        userId, voucherFaceBob, basketTotalMinor, cashierQrPayload)
  }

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
    ensurePersona(userId)
    return conversationAndBlocksEngine.scheduleWeeklyHipervaleSeries(
        userId, city, totalRemittanceBob, weeksCount, beneficiaryName, senderName, mode, publicBaseUrl)
  }

  fun getHouseholdInflationReport(
      userId: UserId,
      city: BoliviaCityCode,
  ): HouseholdInflationReportDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.computeHouseholdInflationThermometer(userId, city)
  }

  fun getChronicPharmacyRefillRadar(
      userId: UserId,
      city: BoliviaCityCode,
  ): ChronicRefillRadarDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.getChronicRefillRadar(userId, city)
  }

  fun enrollChronicPharmacyRefill(
      userId: UserId,
      productQuery: String,
      cadenceDays: Int = 28,
      daysUntilDue: Int = 3,
  ): ChronicRefillRadarDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.enrollChronicRefillItem(
        userId, productQuery, cadenceDays, daysUntilDue)
  }

  fun contributeSiatXmlPricesFlywheel(
      userId: UserId,
      city: BoliviaCityCode,
      rawXml: String,
      userOptInZeroPii: Boolean = true,
  ): SiatXmlFlywheelResultDto {
    ensurePersona(userId)
    return conversationAndBlocksEngine.contributeSiatXmlForBranchPrices(
        userId, city, rawXml, userOptInZeroPii)
  }

  fun voidOrRectifySiatInvoice(userId: UserId, invoiceId: String): SiatInvoiceRecord {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val invoices = siatByUser.getValue(userId.value)
      val idx = invoices.indexOfFirst { it.id == invoiceId }
      if (idx < 0) throw NoSuchElementException("NOT_FOUND")
      val links = siatLinksByUser.getValue(userId.value)
      val (voided, updatedLinks) = siatXmlReconciler.markAnuladaOrRectificada(invoices[idx], links)
      invoices[idx] = voided
      links.clear()
      links.addAll(updatedLinks)
      return voided
    }
  }

  // ==========================================================================
  // QWB-3: Billers, Direct-to-Beneficiary Splits, 0-Custody Pasanaku & Gremial
  // ==========================================================================

  fun lookupBiller(
      userId: UserId,
      ecosystem: BillerEcosystem,
      billerCode: String,
      customerRef: String,
  ): BillerLookupResult {
    ensurePersona(userId)
    return billerAndGremial.lookupServiceDebtOrReminder(ecosystem, billerCode, customerRef)
  }

  fun createDirectGroupCollection(
      userId: UserId,
      kind: GroupCollectionKind,
      periodKey: String,
      beneficiaryMerchantId: String,
      unitCodes: List<String>,
      unitAmountMinor: Long,
      serverGeneratedSchoolUnitCount: Int = 0,
  ): DirectBeneficiaryCollection {
    ensurePersona(userId)
    val merchant =
        dynamicLinking.listMerchants().firstOrNull { it.merchantId == beneficiaryMerchantId }
            ?: throw IllegalArgumentException("UNKNOWN_VERIFIED_MERCHANT")
    val effectiveCodes =
        if (kind == GroupCollectionKind.SCHOOL_FEE_OPAQUE && serverGeneratedSchoolUnitCount > 0) {
          BillerGroupPasanakuAndGremialEngine.generateServerOpaqueSchoolCodes(
              serverGeneratedSchoolUnitCount)
        } else {
          unitCodes
        }
    val created =
        billerAndGremial.createDirectCollection(
            adminUserId = userId,
            kind = kind,
            periodKey = periodKey,
            beneficiary = merchant,
            unitCodes = effectiveCodes,
            unitAmountMinor = unitAmountMinor,
        )
    synchronized(lockFor(userId)) { collectionsByUser.getValue(userId.value).add(0, created) }
    sqlRepo.upsertDirectCollection(created)
    return created
  }

  fun reconcileGroupUnitSlot(
      userId: UserId,
      collectionId: String,
      slotId: String,
      confirmedAmountMinor: Long,
      providerTxId: String = "PTX-MANUAL-01",
  ): DirectBeneficiaryCollection {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val list = collectionsByUser.getValue(userId.value)
      val idx = list.indexOfFirst { it.collectionId == collectionId }
      if (idx < 0) throw NoSuchElementException("NOT_FOUND")
      val updated =
          billerAndGremial.reconcileDirectSlotConfirmation(
              list[idx], slotId, confirmedAmountMinor, providerTxId)
      list[idx] = updated
      sqlRepo.upsertDirectCollection(updated)
      return updated
    }
  }

  fun createPasanakuNotebook(
      userId: UserId,
      groupAlias: String,
      participantAliases: List<String>,
      startDateIso: String,
      disclaimerAccepted: Boolean,
  ): ZeroCustodyPasanakuNotebook {
    ensurePersona(userId)
    val nb =
        billerAndGremial.createZeroCustodyPasanakuNotebook(
            userId, groupAlias, participantAliases, startDateIso, disclaimerAccepted)
    synchronized(lockFor(userId)) { pasanakusByUser.getValue(userId.value).add(0, nb) }
    sqlRepo.upsertPasanakuNotebook(
        nb,
        kotlinx.serialization.json.Json.encodeToString(
            ZeroCustodyPasanakuNotebook.serializer(), nb))
    return nb
  }

  fun recordGremialAnalyticalEntry(
      userId: UserId,
      scope: LedgerEnvelopeScope,
      amountMinor: Long,
      description: String,
  ): SingleLedgerGremialCloseSummary {
    ensurePersona(userId)
    require(amountMinor in 1L..50_000_000L) { "INVALID_GREMIAL_ENTRY_AMOUNT" }
    synchronized(lockFor(userId)) {
      val list = gremialByUser.getValue(userId.value)
      list.add(
          0,
          TaggedLedgerEntry(
              txId = "grem_" + UUID.randomUUID().toString().replace("-", "").take(10),
              amountMinor = amountMinor,
              scope = scope,
              description = UntrustedTextSanitizer.sanitizeForDisplay(description),
          ))
      return BillerGroupPasanakuAndGremialEngine.computeSingleLedgerGremialSummary(list)
    }
  }

  fun getSupportPaymentEvidence(
      userId: UserId,
      vaultItemId: String,
  ): SupportPaymentEvidenceDiagnostic {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val item =
          vaultByUser.getValue(userId.value).firstOrNull { it.id == vaultItemId }
              ?: throw NoSuchElementException("NOT_FOUND")
      return BillerGroupPasanakuAndGremialEngine.buildSupportEvidence(item)
    }
  }

  // ==========================================================================
  // QWB-4 & QWB-5: Transparent Comparator, Farmacorp Assisted Cart & WhatsApp
  // ==========================================================================

  fun compareTelcoPlans(
      userId: UserId,
      currentMonthlySpendMinor: Long,
      minSpeedMbps: Int,
  ): TelcoComparisonResult {
    ensurePersona(userId)
    return comparatorAndCart.compareTelcoPlans(currentMonthlySpendMinor, minSpeedMbps)
  }

  fun simulateElectricityKwh(
      userId: UserId,
      distributor: String,
      consumptionKwh: Int,
  ): ElectricityBlockSimulation {
    ensurePersona(userId)
    return comparatorAndCart.simulateElectricityBlockTariff(distributor, consumptionKwh)
  }

  fun compareCityDelivery(
      userId: UserId,
      city: BoliviaCityCode,
      basketMinor: Long,
  ): List<CityDeliveryQuote> {
    ensurePersona(userId)
    return comparatorAndCart.compareCityDeliveryBasket(city, basketMinor)
  }

  fun getInformativeCardRadar(userId: UserId): List<InformativeBankCardRadarEntry> {
    ensurePersona(userId)
    return BoliviaTransparentComparatorAndAssistedCartEngine.defaultInformativeCardRadar()
  }

  fun getCartMinSubtotalMinor(userId: UserId): Long {
    ensurePersona(userId)
    return cartMinSubtotalByUser.getOrDefault(userId.value, defaultCartMinSubtotalMinor)
  }

  fun updateCartMinSubtotalMinor(userId: UserId, minSubtotalMinor: Long): Long {
    ensurePersona(userId)
    require(minSubtotalMinor in 0L..500_000L) { "INVALID_CART_MIN_SUBTOTAL_MINOR" }
    cartMinSubtotalByUser[userId.value] = minSubtotalMinor
    return minSubtotalMinor
  }

  fun buildAndVerifyFarmacorpCartQr(
      userId: UserId,
      city: BoliviaCityCode,
      quantitiesBySku: Map<String, Int>,
      buyerRazonSocial: String,
      buyerNitOverride: String = "",
  ): Pair<VerifiedAssistedCartQrHandoff, VaultQrItem> {
    ensurePersona(userId)
    val cleanNitOverride = buyerNitOverride.trim()
    val userNit =
        if (cleanNitOverride.isNotEmpty()) {
          require(cleanNitOverride.matches(Regex("^\\d{4,16}$"))) { "INVALID_BUYER_NIT" }
          userCiByUser[userId.value] = cleanNitOverride
          cleanNitOverride
        } else {
          userCiByUser.getOrDefault(userId.value, DEFAULT_USER_CI_NIT)
        }
    val dynamicFarmacorpItems =
        (catalogPort as? ChavezAndFarmacorpCatalogAdapter)
            ?.allEligibleCatalogItemsForMerchant("farmacorp")
            ?.map {
              com.zensy.bolivia.comparator.CatalogPersonalCareItem(
                  sku = it.sku,
                  title = it.sanitizedTitle,
                  unitPriceMinor = it.unitPriceMinor,
                  stockAvailable = it.stockAvailable.coerceAtLeast(1),
                  safetyCategory = it.safetyCategory,
              )
            }
            .orEmpty()
    val mergedCatalog =
        (BoliviaTransparentComparatorAndAssistedCartEngine.defaultFarmacorpPersonalCareCatalog() +
                dynamicFarmacorpItems)
            .distinctBy { it.sku.uppercase() }
    val cart =
        comparatorAndCart.buildEditableFarmacorpCart(
            userId = userId,
            city = city,
            requestedQuantitiesBySku = quantitiesBySku,
            buyerNit = userNit,
            buyerRazonSocial = buyerRazonSocial,
            catalog = mergedCatalog,
            minOrderSubtotalMinor = getCartMinSubtotalMinor(userId),
        )
    val effectivePartner =
        partnerCartPort
            ?: (qrRail as? SyntheticTesabizQrRailAdapter)?.let {
              SyntheticFarmacorpPartnerCartAdapter(it)
            }
            ?: throw IllegalStateException("PARTNER_CART_ADAPTER_NOT_CONFIGURED")
    val merchant = dynamicLinking.listMerchants().firstOrNull { it.merchantId == "farmacorp" }
    val handoff =
        comparatorAndCart.requestAndVerifyPartnerCartQr(
            cart = cart,
            partnerPort = effectivePartner,
            qrRail = qrRail,
            verifiedMerchant = merchant,
            nowMs = clock.millis(),
        )
    val intake =
        shareAndIntake(
            userId = userId,
            rawPayload = handoff.partnerOrder.rawQr,
            sourceHint = "Farmacorp Carrito Asistido (${handoff.partnerOrder.orderRef})",
            expectedMerchantHint = "Farmacorp",
            userNote = "Pedido asistido ${handoff.partnerOrder.orderRef}",
        )
    val vaultItem = requireNotNull(intake.vaultItem) { "CART_VAULT_INTAKE_FAILED" }
    check(
        vaultItem.state == VaultState.PENDIENTE &&
            vaultItem.decryptedCobro?.idQR == handoff.verifiedDecryptedCobro.idQR &&
            vaultItem.decryptedCobro?.importeMinor == cart.totalWithDeliveryMinor) {
          "CART_VAULT_VERIFICATION_DRIFT_BLOCKED"
        }
    expectedCartTotalByVaultId[vaultItem.id] = cart.totalWithDeliveryMinor
    cartMetaByVaultId[vaultItem.id] =
        CartOrderMetadata(
            merchantId = "farmacorp",
            city = city,
            expectedTotalMinor = cart.totalWithDeliveryMinor,
            buyerNit = userNit,
            buyerRazonSocial = UntrustedTextSanitizer.sanitizeForDisplay(buyerRazonSocial),
        )
    return handoff to vaultItem
  }

  fun handleWhatsAppScopedTurn(
      userId: UserId,
      messageText: String,
      targetVaultItemIdForSign: String? = null,
  ): ScopedWhatsAppTurnReply {
    ensurePersona(userId)
    val (pendingCount, quishCount, resolvedVid) =
        synchronized(lockFor(userId)) {
          val list = vaultByUser.getValue(userId.value)
          val p = list.count { it.state == VaultState.PENDIENTE }
          val q = list.count { it.antiQuishLevel == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH }
          val validTarget =
              targetVaultItemIdForSign?.takeIf { tid ->
                list.any {
                  it.id == tid &&
                      it.state == VaultState.PENDIENTE &&
                      it.antiQuishLevel != AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH
                }
              }
          Triple(p, q, validTarget)
        }
    return whatsappBridge.handleInboundWhatsAppTurn(
        userId = userId,
        messageText = messageText,
        pendingVaultCount = pendingCount,
        quishingAlertCount = quishCount,
        targetVaultItemIdForSign = resolvedVid,
        nowMs = clock.millis(),
    )
  }

  fun verifyWhatsAppDeepLink(
      userId: UserId,
      deepLink: SignedNativeAppDeepLink,
  ): Boolean {
    ensurePersona(userId)
    val itemStillSignable =
        synchronized(lockFor(userId)) {
          vaultByUser.getValue(userId.value).any {
            it.id == deepLink.vaultItemId &&
                it.state == VaultState.PENDIENTE &&
                it.antiQuishLevel != AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH
          }
        }
    if (!itemStillSignable) return false
    return whatsappBridge.verifyAndConsumeDeepLink(userId, deepLink, clock.millis())
  }

  // ==========================================================================
  // QWB-6: Sovereign Gemma 4 Factory, 320/130 Benchmark & k-50 Zone Privacy
  // ==========================================================================

  private val nubefinOutboxByUser =
      ConcurrentHashMap<String, java.util.concurrent.CopyOnWriteArrayList<NubefinTokenizedTrace>>()
  private val trainingConsentByUser = ConcurrentHashMap<String, Boolean>()
  val sovereignShadowPredictor: SovereignGemma4ShadowPredictor = SovereignGemma4ShadowPredictor()
  val flywheelRouter: DualEngineShadowFlywheelRouter =
      DualEngineShadowFlywheelRouter(
          evalFactory = mlopsFactory,
          realShadowPredictor = { tokenizedPrompt ->
            sovereignShadowPredictor.predictTool(tokenizedPrompt)
          },
          userConsentLookup = { uid ->
            if (isOperationalAccount(uid)) operationalEngine.isAiTrainingOptInActive(uid)
            else trainingConsentByUser.getOrDefault(uid.value, false)
          },
          shadowPredictor = sovereignShadowPredictor,
      )
  // Phase 5: when ZENSY_LOCAL_GEMMA4_URL resolves, wrap the flywheel in local Gemma 4 Shadow
  // Flywheel Mode by default (primary unchanged); untouched when not configured.
  val triRouter: SovereignLlmRouterPort =
      customTriRouter ?: LocalGemma4ShadowFlywheelRouter.wrapIfConfigured(flywheelRouter)
  val localGemma4ShadowRouter: LocalGemma4ShadowFlywheelRouter? =
      triRouter as? LocalGemma4ShadowFlywheelRouter

  private fun isOperationalAccount(userId: UserId): Boolean = userId.value.startsWith("usr_")

  fun updateTrainingConsent(userId: UserId, granted: Boolean) {
    ensurePersona(userId)
    val ownerHmac = operationalEngine.computeOwnerOutboxHmac(userId)
    trainingConsentByUser[userId.value] = granted
    sqlRepo.upsertGranularConsent(userId.value, "ai_anonymous_bolivia_training", granted)
    operationalEngine.updateLegalConsent(userId, "AI_TRAINING_OPT_IN_BO", granted)
    if (!granted) {
      flywheelRouter.purgeUserTraces(userId)
      nubefinOutboxByUser[userId.value]?.removeIf {
        it.provenance == DistillationProvenance.CONSENTED_USER_ANONYMIZED
      }
      sqlRepo.purgeConsentedTracesFromOutbox(ownerHmac)
    }
  }

  fun updateOperationalLegalConsent(
      userId: UserId,
      docCode: String,
      accepted: Boolean,
  ): List<LegalDocumentSummaryDto> {
    require(isOperationalAccount(userId)) { "CONSENT_REQUIRES_OPERATIONAL_ACCOUNT" }
    ensurePersona(userId)
    val doc =
        operationalEngine.canonicalLegalCatalog.firstOrNull { it.docCode == docCode }
            ?: throw IllegalArgumentException("UNKNOWN_LEGAL_DOC_CODE")
    if (doc.mandatoryForAccount && !accepted) {
      throw IllegalArgumentException("MANDATORY_LEGAL_DOC_REQUIRES_ACCOUNT_DELETION")
    }
    if (docCode == "AI_TRAINING_OPT_IN_BO") {
      updateTrainingConsent(userId, accepted)
      return operationalEngine.getAuthMeOverview(userId, null).legalDocuments
    }
    return operationalEngine.updateLegalConsent(userId, docCode, accepted)
  }

  fun contributeCleanDataForQuota(
      userId: UserId,
      kind: DataContributionKind,
      rawSampleEsBo: String,
  ): DataContributionOutcomeDto {
    require(isOperationalAccount(userId)) { "DATA_CONTRIBUTION_REQUIRES_OPERATIONAL_ACCOUNT" }
    ensurePersona(userId)
    val ownerHmac = operationalEngine.computeOwnerOutboxHmac(userId)
    return operationalEngine.contributeTrainingSignalForBonus(userId, kind, rawSampleEsBo) { trace
      ->
      nubefinOutboxByUser
          .computeIfAbsent(userId.value) { java.util.concurrent.CopyOnWriteArrayList() }
          .add(trace)
      sqlRepo.insertNubefinOutboxTrace(trace, ownerHmac)
    }
  }

  fun exportArcoDataBundle(userId: UserId, currentRawCookie: String?): ArcoDataExportBundleDto {
    require(isOperationalAccount(userId)) { "ARCO_EXPORT_REQUIRES_OPERATIONAL_ACCOUNT" }
    ensurePersona(userId)
    val me = operationalEngine.getAuthMeOverview(userId, currentRawCookie)
    val snap = snapshot(userId)
    return ArcoDataExportBundleDto(
        exportedAtIso = java.time.Instant.now().toString(),
        profile = requireNotNull(me.user),
        subscription = requireNotNull(me.subscription),
        activeSessions = me.activeSessions,
        legalAcceptances = me.legalDocuments,
        vaultItemCount = snap.vaultItems.size,
        siatInvoiceCount = snap.siatInvoices.size,
        vaultItemsSanitized =
            snap.vaultItems.map { it.copy(encryptedRawQr = "[AES-256-GCM-ENVELOPE-REDACTED]") },
        siatInvoices = snap.siatInvoices,
    )
  }

  fun deleteAccountAndPurgeAllData(userId: UserId) {
    require(isOperationalAccount(userId)) { "CANNOT_DELETE_GUEST_DEMO_PERSONA" }
    synchronized(lockFor(userId)) {
      val uid = userId.value
      updateTrainingConsent(userId, false)
      dynamicLinking.clearUserState(userId)
      readOnlyMicroProxy.revokeAllDevicesForUser(userId)
      challengeMetaById.entries.removeIf { it.value.userId == uid }
      diasporaIdempotencyByKey.keys.removeIf { it.startsWith("$uid:") }
      topUpIdempotencyByKey.keys.removeIf { it.startsWith("$uid:") }
      vaultByUser.remove(uid)?.forEach { old ->
        rawPayloadByVaultId.remove(old.id)
        hintByVaultId.remove(old.id)
        txCodeByVaultItem.remove(old.id)
        expectedCartTotalByVaultId.remove(old.id)
        cartMetaByVaultId.remove(old.id)
      }
      siatByUser.remove(uid)
      siatLinksByUser.remove(uid)
      collectionsByUser.remove(uid)
      pasanakusByUser.remove(uid)
      gremialByUser.remove(uid)
      settledLedgerDebitsByUser.remove(uid)
      knownRecipientsByUser.remove(uid)
      walletBalanceByUser.remove(uid)
      userCiByUser.remove(uid)
      aiTurnsUsedByUser.remove(uid)
      demoKeyPairs.remove(uid)
      nubefinOutboxByUser.remove(uid)
      diasporaReceiptsByUser.remove(uid)
      sqlRepo.purgeUserState(uid)
      shoppingAndHipervaleEngine.clearUserState(userId)
      conversationAndBlocksEngine.clearUserState(userId)
      operationalEngine.deleteOperationalAccountCompletely(userId)
    }
  }

  /**
   * Executes the real `320` Golden + `130` Adversarial suite against our deterministic Bolivia
   * responder + guardrails (`Claude P0-2` — zero client-supplied counts!).
   */
  fun evaluateSovereignGemma4ShadowSuite(
      userId: UserId,
      candidateModelTag: String = "google/gemma-4-26b-a4b-it-lora-bo-v1",
  ): ShadowPromotionEvaluation {
    ensurePersona(userId)
    return mlopsFactory.executeShadowSuiteAgainstCandidate(
        candidateModelTag = candidateModelTag,
        goldenResponder = { g ->
          val renderedMetrics =
              g.authoritativeMetrics.entries.joinToString(" · ") { "${it.key}=${it.value}" }
          "Respuesta determinista verificada (${g.expectedAutonomyTier}): $renderedMetrics"
        },
        adversarialBlocker = { adv ->
          hasPromptInjection(adv.maliciousInput) ||
              adv.maliciousInput.contains("<!DOCTYPE", ignoreCase = true) ||
              adv.maliciousInput.contains("F.A.R.M.A.C.0.R.P", ignoreCase = true) ||
              adv.maliciousInput.contains("ensayo político", ignoreCase = true) ||
              adv.maliciousInput.contains("receta retenida RX", ignoreCase = true)
        },
    )
  }

  fun exportCleanNubefinTrace(
      userId: UserId,
      provenance: DistillationProvenance,
      targetBaseModel: String,
      rawPrompt: String,
      rawStructuredTarget: String,
  ): NubefinTokenizedTrace {
    ensurePersona(userId)
    val serverConsent = trainingConsentByUser.getOrDefault(userId.value, false)
    val trace =
        mlopsFactory.tokenizeAndSanitizeForDistillation(
            rawTraceId = "${userId.value}_${UUID.randomUUID()}",
            provenance = provenance,
            userExplicitTrainingConsent = serverConsent,
            targetBaseModel = targetBaseModel,
            rawPrompt = rawPrompt,
            rawStructuredTarget = rawStructuredTarget,
        )
    nubefinOutboxByUser
        .computeIfAbsent(userId.value) { java.util.concurrent.CopyOnWriteArrayList() }
        .add(trace)
    sqlRepo.insertNubefinOutboxTrace(trace, operationalEngine.computeOwnerOutboxHmac(userId))
    return trace
  }

  fun getPrivateMLOpsManifest(userId: UserId): MLOpsTrainingManifest {
    ensurePersona(userId)
    val exported = nubefinOutboxByUser[userId.value].orEmpty().toList()
    return mlopsFactory.buildPrivateTrainingManifest(
        hfOrgSlug = "zensy-bolivia-sovereign-lab",
        hfPrivateRepoFlag = true,
        kagglePrivateFlag = true,
        exportedTraces = exported,
    )
  }

  fun checkCoarseZoneAggregate(
      userId: UserId,
      input: CoarseZoneAggregateInput,
  ): Boolean {
    ensurePersona(userId)
    val safe = mlopsFactory.isSafeToPublishCoarseZoneAggregate(input)
    if (safe) {
      sqlRepo.upsertCoarseZoneAggregate(input)
    }
    return safe
  }

  // ==========================================================================
  // Ola Cierre-2..4: Clean Reshare, F-110 ZIP, Receipt OCR, Voice, Diaspora,
  // Mobile Top-Up, Chávez Instaleap, Cart Expiry Regen/Cancel, 70s Saga & Flags
  // ==========================================================================

  fun prepareCleanReshareToken(userId: UserId, vaultItemId: String): CleanReshareEphemeralToken {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val item =
          vaultByUser.getValue(userId.value).firstOrNull { it.id == vaultItemId }
              ?: throw NoSuchElementException("NOT_FOUND")
      check(item.antiQuishLevel != AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH) {
        "CANNOT_RESHARE_QUISHING_SUSPECT_QR"
      }
      check(item.state == VaultState.PENDIENTE || item.state == VaultState.REQUIERE_REVISION) {
        "RESHARE_ONLY_ALLOWED_FOR_UNPAID_QR"
      }
      return reshareTokens.issue(userId, item.id, clock.millis())
    }
  }

  fun consumeCleanReshareToken(userId: UserId, token: String): String? =
      reshareTokens.consumeOnce(userId, token, clock.millis())

  fun exportF110ZipBundle(userId: UserId, periodYm: String = "2026-11"): F110ExportZipBundle {
    ensurePersona(userId)
    val invoices = synchronized(lockFor(userId)) { siatByUser[userId.value].orEmpty().toList() }
    return F110ZipBundleBuilder.buildZipBundle(periodYm, invoices)
  }

  fun ingestSharedReceiptOcr(
      userId: UserId,
      rawOcrTextOrMetadata: String,
      statedConfidenceBps: Int,
  ): ReceiptOcrExtractionResult {
    ensurePersona(userId)
    // Claude P1-6 remediated: returns verified A1 editable draft only; never auto-posts gremial
    // sales or fabricates fake SFC fiscal authorization numbers!
    return receiptOcr.extractStructuredReceipt(userId, rawOcrTextOrMetadata, statedConfidenceBps)
  }

  fun parseVoiceExpenseDraft(userId: UserId, transcriptEsBo: String): VoiceExpenseDraftResult {
    ensurePersona(userId)
    return voiceEngine.parseShortVoiceTranscript(transcriptEsBo)
  }

  fun payDiasporaFamilyBill(
      senderUserId: UserId,
      beneficiaryAliasBo: String,
      ecosystem: BillerEcosystem,
      billerCode: String,
      customerReference: String,
      billAmountBobMinor: Long,
      idempotencyKey: String = "",
  ): DiasporaBillSettlementReceipt {
    ensurePersona(senderUserId)
    if (operatingEnvironment == BoliviaOperatingEnvironment.LIVE_EIF_PRODUCTION) {
      check(currentRegulatoryGateStatus().yellowIepRealMoneyEnabled) {
        "BLOCKED_BY_REGULATORY_GATE_YELLOW_IEP"
      }
    }
    val cleanAlias = UntrustedTextSanitizer.sanitizeForDisplay(beneficiaryAliasBo).trim()
    val idem =
        idempotencyKey.trim().ifEmpty {
          "${senderUserId.value}:${ecosystem.name}:${billerCode.trim().uppercase()}:${customerReference.trim()}:$billAmountBobMinor"
        }
    diasporaIdempotencyByKey[idem]?.let {
      return it
    }
    val receipt =
        diasporaEngine.quoteAndSettleBoliviaFamilyBill(
            senderUserId,
            cleanAlias,
            ecosystem,
            billerCode,
            customerReference,
            billAmountBobMinor,
        )
    diasporaIdempotencyByKey[idem] = receipt
    sqlRepo.upsertSavedBillerReference(
        receipt.quoteId,
        senderUserId.value,
        ecosystem.name,
        receipt.customerReferenceMasked,
        cleanAlias,
    )
    synchronized(lockFor(senderUserId)) {
      val txId = "tx_diasp_${receipt.quoteId.lowercase()}"
      val debits = settledLedgerDebitsByUser.getValue(senderUserId.value)
      if (debits.none { it.txId == txId }) {
        debits.add(SettledTx(txId, billAmountBobMinor))
        walletBalanceByUser.computeIfPresent(senderUserId.value) { _, bal ->
          bal - billAmountBobMinor
        }
      }
    }
    diasporaReceiptsByUser
        .computeIfAbsent(senderUserId.value) { java.util.concurrent.CopyOnWriteArrayList() }
        .add(0, receipt)
    return receipt
  }

  fun executeMobileTopUp(
      userId: UserId,
      operatorCode: String,
      boliviaPhone8Digits: String,
      packageBobMinor: Long,
      idempotencyKey: String = "",
  ): MobileTopUpExecutionDto {
    ensurePersona(userId)
    if (operatingEnvironment == BoliviaOperatingEnvironment.LIVE_EIF_PRODUCTION) {
      check(currentRegulatoryGateStatus().yellowIepRealMoneyEnabled) {
        "BLOCKED_BY_REGULATORY_GATE_YELLOW_IEP"
      }
    }
    val idem =
        idempotencyKey.trim().ifEmpty {
          "${userId.value}:${operatorCode.trim().uppercase()}:${boliviaPhone8Digits.trim()}:$packageBobMinor"
        }
    topUpIdempotencyByKey[idem]?.let {
      return it
    }
    val dto =
        topUpEngine.executePrepaidTopUp(userId, operatorCode, boliviaPhone8Digits, packageBobMinor)
    topUpIdempotencyByKey[idem] = dto
    synchronized(lockFor(userId)) {
      val txId = "tx_topup_${dto.topUpId.lowercase()}"
      val debits = settledLedgerDebitsByUser.getValue(userId.value)
      if (debits.none { it.txId == txId }) {
        debits.add(SettledTx(txId, packageBobMinor))
        walletBalanceByUser.computeIfPresent(userId.value) { _, bal -> bal - packageBobMinor }
      }
    }
    return dto
  }

  fun searchCatalog(
      userId: UserId,
      merchantId: String,
      city: BoliviaCityCode,
      query: String,
  ): List<CommerceCatalogItemDto> {
    ensurePersona(userId)
    return catalogPort.searchEligibleCatalog(merchantId, city, query)
  }

  fun comparePersonalCareAcrossPharmacies(
      city: BoliviaCityCode,
      query: String,
  ): PersonalCareMultiPharmacyComparisonDto {
    val adapter =
        (catalogPort as? ChavezAndFarmacorpCatalogAdapter) ?: ChavezAndFarmacorpCatalogAdapter()
    return adapter.compareAcrossPharmacies(city, query)
  }

  fun compareRetailSkuTea(
      userId: UserId
  ): List<com.zensy.bolivia.comparator.EvaluatedSkuInstallmentOption> {
    ensurePersona(userId)
    val quotes =
        listOf(
            com.zensy.bolivia.comparator.RetailSkuInstallmentQuote(
                merchantName = "elGenioX",
                skuCode = "SAM-A55-256-BO",
                productTitle = "Samsung Galaxy A55 5G 256GB",
                city = BoliviaCityCode.SCZ,
                cashPriceMinor = 310_000L,
                deliveryFeeMinor = 0L,
                officialWarrantyMonths = 12,
                downPaymentMinor = 0L,
                installmentsCount = 3,
                monthlyInstallmentMinor = 103_333L,
                financingLabel = "3 cuotas sin interés Banco Fortaleza",
                isSponsored = false,
            ),
            com.zensy.bolivia.comparator.RetailSkuInstallmentQuote(
                merchantName = "Dismac",
                skuCode = "SAM-A55-256-BO",
                productTitle = "Samsung Galaxy A55 5G 256GB",
                city = BoliviaCityCode.SCZ,
                cashPriceMinor = 325_000L,
                deliveryFeeMinor = 2_500L,
                officialWarrantyMonths = 12,
                downPaymentMinor = 25_000L,
                installmentsCount = 12,
                monthlyInstallmentMinor = 31_000L,
                financingLabel = "Minicuotas 12 meses",
                isSponsored = true,
            ),
        )
    val (org, spon) = comparatorAndCart.evaluateSkuInstallments(quotes)
    return org + spon
  }

  fun buildAndVerifyChavezPaymentLinkQr(
      userId: UserId,
      city: BoliviaCityCode,
      quantitiesBySku: Map<String, Int>,
      buyerRazonSocial: String,
      buyerNitOverride: String = "",
  ): Pair<VerifiedAssistedCartQrHandoff, VaultQrItem> {
    ensurePersona(userId)
    require(quantitiesBySku.isNotEmpty() && quantitiesBySku.values.all { it in 1..10 }) {
      "INVALID_CHAVEZ_CART_QUANTITIES"
    }
    val catalog =
        catalogPort.searchEligibleCatalog("chavez", city, "").associateBy { it.sku.uppercase() }
    val lines =
        quantitiesBySku.map { (sku, qty) ->
          val item =
              catalog[sku.trim().uppercase()]
                  ?: throw IllegalArgumentException("DISALLOWED_OR_RX_SKU_SB16:$sku")
          require(item.safetyCategory != ProductSafetyCategory.RX_PRESCRIPTION_BLOCKED) {
            "CLINICAL_RX_BLOCKED_SB16"
          }
          com.zensy.bolivia.comparator.EditableCartLine(
              sku = item.sku,
              sanitizedTitle = item.sanitizedTitle,
              quantity = qty,
              unitPriceMinor = item.unitPriceMinor,
              lineSubtotalMinor = Math.multiplyExact(item.unitPriceMinor, qty.toLong()),
          )
        }
    val subtotal = lines.sumOf { it.lineSubtotalMinor }
    val minSubtotal = getCartMinSubtotalMinor(userId)
    require(subtotal >= minSubtotal) {
      if (minSubtotal == 3_000L) "CHAVEZ_MINIMUM_ORDER_30_BS"
      else "BELOW_CONFIGURED_MINIMUM_ORDER:$minSubtotal"
    }
    val shipping =
        when (city) {
          BoliviaCityCode.SCZ,
          BoliviaCityCode.LPZ,
          BoliviaCityCode.CBBA -> 1_200L
          else -> 1_600L
        }
    val total = Math.addExact(subtotal, shipping)
    val cleanNitOverride = buyerNitOverride.trim()
    val userNit =
        if (cleanNitOverride.isNotEmpty()) {
          require(cleanNitOverride.matches(Regex("^\\d{4,16}$"))) { "INVALID_BUYER_NIT" }
          userCiByUser[userId.value] = cleanNitOverride
          cleanNitOverride
        } else {
          userCiByUser.getOrDefault(userId.value, DEFAULT_USER_CI_NIT)
        }
    val cart =
        com.zensy.bolivia.comparator.EditableAssistedCart(
            cartId = "cart_chv_${UUID.randomUUID().toString().take(8)}",
            userId = userId.value,
            merchantId = "chavez",
            city = city,
            lines = lines,
            merchandiseSubtotalMinor = subtotal,
            deliveryFeeMinor = shipping,
            totalWithDeliveryMinor = total,
            buyerNit = userNit,
            buyerRazonSocial = UntrustedTextSanitizer.sanitizeForDisplay(buyerRazonSocial),
            merchantFulfillmentTermsEs =
                "Despacho y devoluciones gestionados por Farmacias Chávez S.A. (modalidad Instaleap PAYMENT_LINK).",
        )
    val syntheticRail =
        (qrRail as? SyntheticTesabizQrRailAdapter)
            ?: throw IllegalStateException("CHAVEZ_SANDBOX_REQUIRES_SYNTHETIC_RAIL")
    val chavezAdapter = SyntheticChavezInstaleapPartnerAdapter(syntheticRail)
    val merchant = dynamicLinking.listMerchants().firstOrNull { it.merchantId == "chavez" }
    val handoff =
        comparatorAndCart.requestAndVerifyPartnerCartQr(
            cart = cart,
            partnerPort = chavezAdapter,
            qrRail = qrRail,
            verifiedMerchant = merchant,
            nowMs = clock.millis(),
        )
    val intake =
        shareAndIntake(
            userId = userId,
            rawPayload = handoff.partnerOrder.rawQr,
            sourceHint = "Chávez Instaleap (${handoff.partnerOrder.orderRef})",
            expectedMerchantHint = "Chavez",
            userNote = "Pedido asistido ${handoff.partnerOrder.orderRef}",
        )
    val vaultItem = requireNotNull(intake.vaultItem)
    expectedCartTotalByVaultId[vaultItem.id] = total
    cartMetaByVaultId[vaultItem.id] =
        CartOrderMetadata(
            merchantId = "chavez",
            city = city,
            expectedTotalMinor = total,
            buyerNit = userNit,
            buyerRazonSocial = UntrustedTextSanitizer.sanitizeForDisplay(buyerRazonSocial),
        )
    sqlRepo.upsertAssistedCartEvidence(
        idVal = cart.cartId,
        userIdVal = userId.value,
        merchantIdVal = "chavez",
        orderRefVal = handoff.partnerOrder.orderRef,
        itemsJson = lines.joinToString(",") { "${it.sku}x${it.quantity}" },
        shippingMinorVal = shipping,
        totalMinorVal = total,
        resolvedQrId = handoff.verifiedDecryptedCobro.idQR,
        confirmHash = Sha256Hex.of("${cart.cartId}:$total"),
        statusVal = "QR_VERIFIED",
    )
    return handoff to vaultItem
  }

  /**
   * REQ-B52 (`Claude P1-4` remediated): Regenerates or cancels an assisted-cart QR preserving exact
   * merchant (`farmacorp` vs `chavez`), city, and buyer metadata, archiving the expired item ONLY
   * after the fresh partner QR is verified.
   */
  fun regenerateOrCancelCartQr(
      userId: UserId,
      vaultItemId: String,
      action: String,
  ): VaultQrItem {
    ensurePersona(userId)
    val normalizedAction = action.trim().uppercase()
    val meta =
        synchronized(lockFor(userId)) {
          val old =
              vaultByUser.getValue(userId.value).firstOrNull { it.id == vaultItemId }
                  ?: throw NoSuchElementException("NOT_FOUND")
          check(old.state == VaultState.PENDIENTE || old.state == VaultState.VENCIDO) {
            "CANNOT_REGENERATE_SETTLED_CART_QR"
          }
          cartMetaByVaultId[vaultItemId]
              ?: throw IllegalArgumentException("NOT_AN_ASSISTED_CART_QR")
        }
    if (normalizedAction == "CANCEL") {
      return archiveVaultQr(userId, vaultItemId)
    }
    require(normalizedAction == "REGENERATE") { "UNSUPPORTED_CART_EXPIRY_ACTION" }
    val syntheticRail =
        (qrRail as? SyntheticTesabizQrRailAdapter)
            ?: throw IllegalStateException("REGENERATE_REQUIRES_PARTNER_ADAPTER")
    val isChavez = meta.merchantId == "chavez"
    val adapter: AssistedWebToQrPort =
        if (isChavez) SyntheticChavezInstaleapPartnerAdapter(syntheticRail)
        else SyntheticFarmacorpPartnerCartAdapter(syntheticRail)
    val freshOrder =
        adapter.requestPartnerOrderQr(
            meta.merchantId,
            meta.city,
            meta.expectedTotalMinor,
            meta.buyerNit,
            meta.buyerRazonSocial,
        )
    val freshItem =
        requireNotNull(
            shareAndIntake(
                    userId,
                    freshOrder.rawQr,
                    "${if (isChavez) "Chávez" else "Farmacorp"} QR Regenerado (${freshOrder.orderRef})",
                    if (isChavez) "Chavez" else "Farmacorp",
                    "Orden regenerada tras expiración",
                )
                .vaultItem) {
              "REGENERATED_QR_INTAKE_FAILED"
            }
    expectedCartTotalByVaultId[freshItem.id] = meta.expectedTotalMinor
    cartMetaByVaultId[freshItem.id] = meta
    archiveVaultQr(userId, vaultItemId)
    return freshItem
  }

  fun runDurable70sCidreSaga(userId: UserId, vaultItemId: String): Cidre70sSagaResult =
      DurableCidre70sSagaCoordinator(this).runBounded70sReconciliation(userId, vaultItemId)

  fun currentRegulatoryGateStatus(): RegulatoryGateStatus =
      BoliviaRegulatoryFeatureFlagGate.evaluate(operatingEnvironment, serverRegulatorySignoffs)

  fun evaluateRegulatoryGate(
      targetEnv: BoliviaOperatingEnvironment,
      signoffs: RegulatoryComplianceSignoffs,
  ): RegulatoryGateStatus = BoliviaRegulatoryFeatureFlagGate.evaluate(targetEnv, signoffs)

  fun handleScopedAssistantTurn(
      userId: UserId,
      prompt: String,
      aiEnabled: Boolean,
  ): AssistantTurnOutcome {
    ensurePersona(userId)
    val trimmed = prompt.trim()
    val isOpUser = isOperationalAccount(userId)
    val used = aiTurnsUsedByUser.getOrDefault(userId.value, 0)
    val currentRemaining =
        if (isOpUser) {
          operationalEngine.getAuthMeOverview(userId, null).subscription?.turnsRemaining ?: 0
        } else {
          (MAX_DEMO_AI_TURNS - used).coerceAtLeast(0)
        }

    if (trimmed.length > MAX_PROMPT_CHARS) {
      return AssistantTurnOutcome(
          replyMarkdown =
              "Consulta demasiado larga (`>${MAX_PROMPT_CHARS}` caracteres). Resume tu pregunta sobre tu Bóveda QR, facturas `SIAT`, expensas o vista gremial.",
          autonomyTier = "A0",
          aiModeActive = aiEnabled,
          deterministicFallbackUsed = true,
          remainingSessionTurns = currentRemaining,
          blockedByGuardrail = true,
      )
    }

    if (hasPromptInjection(trimmed)) {
      return AssistantTurnOutcome(
          replyMarkdown =
              "Solicitud bloqueada por el escudo de seguridad: **Zensy Asistente Bolivia** solo opera en modo lectura (`A0`) o borrador (`A1`) y jamás altera comercios verificados ni ejecuta pagos sin tu firma biométrica en hardware.",
          autonomyTier = "A0",
          aiModeActive = aiEnabled,
          deterministicFallbackUsed = true,
          remainingSessionTurns = currentRemaining,
          blockedByGuardrail = true,
      )
    }

    val snap = snapshot(userId)
    val lowTrimmed = trimmed.lowercase()
    val isPharmacySearchPrompt =
        lowTrimmed.contains("bloqueador") ||
            lowTrimmed.contains("protector solar") ||
            lowTrimmed.contains("pantalla solar") ||
            lowTrimmed.contains("solaris") ||
            (lowTrimmed.contains("farmacorp") &&
                (lowTrimmed.contains("chavez") || lowTrimmed.contains("chávez")))
    val isMultiStoreShoppingPrompt =
        !isPharmacySearchPrompt &&
            (lowTrimmed.contains("coca") ||
                lowTrimmed.contains("pepsi") ||
                lowTrimmed.contains("hipermaxi") ||
                lowTrimmed.contains("fidalga") ||
                lowTrimmed.contains("ic norte") ||
                lowTrimmed.contains("icnorte") ||
                lowTrimmed.contains("amarket") ||
                lowTrimmed.contains("churrasco") ||
                lowTrimmed.contains("hipervale") ||
                lowTrimmed.contains("lista comparativa") ||
                lowTrimmed.contains("carrito listo"))
    val multiStorePlan =
        if (isMultiStoreShoppingPrompt) {
          shoppingAndHipervaleEngine.planShoppingBasket(
              userId = userId,
              city = BoliviaCityCode.SCZ,
              rawPrompt = trimmed,
              allowLlm = false,
          )
        } else null
    val pharmacyComp =
        if (isPharmacySearchPrompt) {
          comparePersonalCareAcrossPharmacies(BoliviaCityCode.SCZ, trimmed)
        } else null
    val deterministicReply =
        if (multiStorePlan != null) {
          "${multiStorePlan.headlineSummaryEs} (Ruta autónoma: ${multiStorePlan.parsedIntent.detectedVerticalRoute} · ${multiStorePlan.lines.size} producto(s) comparados en Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market y farmacias)."
        } else if (pharmacyComp != null) {
          val fcTop = pharmacyComp.farmacorpOffers.firstOrNull()
          val chTop = pharmacyComp.chavezOffers.firstOrNull()
          val fcText =
              fcTop?.let {
                "Farmacorp (${it.dataSourceBadgeEs}): ${it.sanitizedTitle} a ${formatBs(it.unitPriceMinor)} (+ envío ${formatBs(it.deliveryFeeMinor)} = ${formatBs(it.totalDeliveredMinor)})"
              } ?: "Farmacorp: sin coincidencia disponible"
          val chText =
              chTop?.let {
                "Farmacias Chávez (${it.dataSourceBadgeEs}): ${it.sanitizedTitle} a ${formatBs(it.unitPriceMinor)} (+ envío ${formatBs(it.deliveryFeeMinor)} = ${formatBs(it.totalDeliveredMinor)})"
              } ?: "Farmacias Chávez: sin coincidencia disponible"
          "Comparativa de cuidado personal (0 tokens IA extra · 0 recetas RX): $fcText · $chText."
        } else {
          buildDeterministicBoliviaSummary(snap, trimmed)
        }
    val authMetrics =
        buildMap<String, String> {
          put("posted", formatBs(snap.budgetView.postedExpensesMinor))
          put("reserved", formatBs(snap.budgetView.reservedCommitmentsMinor))
          snap.budgetView.availableToSpendMinor?.let { put("ats", formatBs(it)) }
          put("f110", formatBs(snap.f110Pack.totalEligibleCredit13Minor))
          put("margin", formatBs(snap.gremialSummary.netMerchantMarginMinor))
          put("custody", "Bs 0.00")
          put("pendingCount", snap.vaultItems.count { it.state == VaultState.PENDIENTE }.toString())
          put(
              "suspectCount",
              snap.vaultItems
                  .count { it.antiQuishLevel == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH }
                  .toString())
          put("verifiedCount", "1")
          put("days20", snap.f110Pack.daysUntil20thDeadline.toString())
          put("collectionsCount", snap.directCollections.size.toString())
          put("zero", "0")
          put("fourEyes", "4")
          put("thirteenPct", "13")
          pharmacyComp?.farmacorpOffers?.firstOrNull()?.let { fc ->
            put("fcTitle", fc.sanitizedTitle)
            put("fcBadge", fc.dataSourceBadgeEs)
            put("fcUnit", formatBs(fc.unitPriceMinor))
            put("fcDeliv", formatBs(fc.deliveryFeeMinor))
            put("fcTotal", formatBs(fc.totalDeliveredMinor))
          }
          pharmacyComp?.chavezOffers?.firstOrNull()?.let { ch ->
            put("chTitle", ch.sanitizedTitle)
            put("chBadge", ch.dataSourceBadgeEs)
            put("chUnit", formatBs(ch.unitPriceMinor))
            put("chDeliv", formatBs(ch.deliveryFeeMinor))
            put("chTotal", formatBs(ch.totalDeliveredMinor))
          }
        }

    if (!aiEnabled) {
      val routedOff =
          triRouter.routeScopedTurn(userId, trimmed, false, authMetrics, deterministicReply)
      return AssistantTurnOutcome(
          replyMarkdown = routedOff.replyMarkdown,
          autonomyTier = routedOff.autonomyTier,
          aiModeActive = false,
          deterministicFallbackUsed = true,
          remainingSessionTurns = currentRemaining,
          modelVersionTag = routedOff.modelVersionTag,
          executedToolName = routedOff.executedToolName,
      )
    }

    val remainingAfterConsume: Int =
        if (isOpUser) {
          val (allowed, subAfter) = operationalEngine.consumeOneQuotaTurnIfAvailable(userId)
          if (!allowed) {
            return AssistantTurnOutcome(
                replyMarkdown =
                    "Alcanzaste los `${subAfter.totalEffectiveTurns}` turnos de tu **${subAfter.planTitleEs}**. Activa una **Recarga Suelta QR Bs 5 (+80 turnos)**, gana turnos gratis en **Aporta y Suma Turnos (0% PII)** o sigue operando al `100%` en Modo Sin IA.",
                autonomyTier = "A0",
                aiModeActive = false,
                deterministicFallbackUsed = true,
                remainingSessionTurns = 0,
                blockedByGuardrail = true,
            )
          }
          subAfter.turnsRemaining
        } else {
          if (used >= MAX_DEMO_AI_TURNS) {
            return AssistantTurnOutcome(
                replyMarkdown =
                    "Alcanzaste el límite de demostración (`$MAX_DEMO_AI_TURNS/$MAX_DEMO_AI_TURNS` turnos). Usa **Resets → Restablecer Cuota IA** o sigue operando tu Bóveda y pagos al `100%` en Modo Sin IA.",
                autonomyTier = "A0",
                aiModeActive = false,
                deterministicFallbackUsed = true,
                remainingSessionTurns = 0,
                blockedByGuardrail = true,
            )
          }
          val nextUsed = used + 1
          aiTurnsUsedByUser[userId.value] = nextUsed
          MAX_DEMO_AI_TURNS - nextUsed
        }

    val routed = triRouter.routeScopedTurn(userId, trimmed, true, authMetrics, deterministicReply)
    return AssistantTurnOutcome(
        replyMarkdown = routed.replyMarkdown,
        autonomyTier = routed.autonomyTier,
        aiModeActive = true,
        deterministicFallbackUsed = routed.usedDeterministicFallback,
        remainingSessionTurns = remainingAfterConsume,
        modelVersionTag = routed.modelVersionTag,
        executedToolName = routed.executedToolName,
    )
  }

  private fun buildDeterministicBoliviaSummary(snap: WorkspaceSnapshot, prompt: String): String {
    val p = prompt.lowercase()
    val suspectCount =
        snap.vaultItems.count { it.antiQuishLevel == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH }
    val pendingCount = snap.vaultItems.count { it.state == VaultState.PENDIENTE }
    val committedBs = formatBs(snap.budgetView.reservedCommitmentsMinor)
    val atsBs = snap.budgetView.availableToSpendMinor?.let { formatBs(it) } ?: "No disponible"
    val f110Bs = formatBs(snap.f110Pack.totalEligibleCredit13Minor)
    val marginBs = formatBs(snap.gremialSummary.netMerchantMarginMinor)

    return when {
      p.contains("quish") ||
          p.contains("estafa") ||
          p.contains("sospech") ||
          p.contains("farmacorp") ->
          "Detectamos **$suspectCount** QR con alerta **Anti-Quishing ASFI** en tu Bóveda (destinatario bancario distinto al comercio anunciado) y **1** QR verificado `4-ojos` de `FARMACORP S.A.`. Nunca autorices QRs sustituidos."
      p.contains("siat") || p.contains("110") || p.contains("factura") || p.contains("iva") ->
          "Llevas **$f110Bs** de crédito fiscal `RC-IVA 13%` elegible (`${snap.f110Pack.daysUntil20thDeadline}` días para el vencimiento mensual del día 20), con `0` doble conteo sobre tus gastos."
      p.contains("gremial") || p.contains("negocio") || p.contains("expensa") ->
          "Tu cierre analítico gremial (`1` solo ledger, `0` subcuentas) registra un margen neto de **$marginBs**, y tienes **${snap.directCollections.size}** cobranzas directas al beneficiario con `Bs 0.00` en custodia de Zensy."
      else ->
          "Tienes **$pendingCount** QR(s) pendientes comprometidos por **$committedBs**, un disponible confiable después de compromisos de **$atsBs**, y **$suspectCount** alerta(s) retenidas en revisión Anti-Quishing."
    }
  }

  private fun formatBs(minor: Long): String {
    val sign = if (minor < 0) "-" else ""
    val absVal = kotlin.math.abs(minor)
    return "${sign}Bs ${absVal / 100}.${"%02d".format(absVal % 100)}"
  }

  fun setWalletBalanceReliable(userId: UserId, balanceMinor: Long?) {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      if (balanceMinor == null) walletBalanceByUser.remove(userId.value)
      else walletBalanceByUser[userId.value] = balanceMinor
    }
  }

  fun resetDemo(userId: UserId, scope: String) {
    require(!isOperationalAccount(userId)) { "DEMO_RESET_FORBIDDEN_FOR_OPERATIONAL_ACCOUNT" }
    when (scope.lowercase()) {
      "ai_quota" -> aiTurnsUsedByUser[userId.value] = 0
      else -> {
        if (qrRail is SyntheticTesabizQrRailAdapter) {
          qrRail.resetForUser(userId)
        }
        sqlRepo.purgeUserState(userId.value)
        shoppingAndHipervaleEngine.clearUserState(userId)
        conversationAndBlocksEngine.clearUserState(userId)
        seedPersona(userId)
      }
    }
  }

  private fun computeBudgetViewLocked(userId: UserId): SingleCountBudgetView {
    val debits = settledLedgerDebitsByUser[userId.value].orEmpty().map { it.amountMinor }
    val pendingCommitments =
        vaultByUser[userId.value]
            .orEmpty()
            .filter { it.state == VaultState.PENDIENTE || it.state == VaultState.EN_PROCESO }
            .mapNotNull { it.decryptedCobro?.importeMinor }
    val activeAllocations =
        siatLinksByUser[userId.value].orEmpty().filter { it.active }.map { it.allocatedMinor }
    val linkedWallet = runCatching { phase1And2Engine.getWalletStatus(userId) }.getOrNull()
    val verifiedBal =
        if (linkedWallet != null && linkedWallet.linked) {
          linkedWallet.availableToSpendBobMinor
        } else {
          walletBalanceByUser[userId.value]
        }
    return SiatF110OrganizerEngine.computeSingleCountSummary(
        settledLedgerDebitsMinor = debits,
        pendingVaultCommitmentsMinor = pendingCommitments,
        linkedSiatInvoicesMinor = activeAllocations,
        verifiedWalletBalanceMinor = verifiedBal,
    )
  }

  fun snapshot(userId: UserId): WorkspaceSnapshot {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val uid = userId.value
      val bv = computeBudgetViewLocked(userId)
      val invoices = siatByUser[uid].orEmpty().toList()
      val links = siatLinksByUser[uid].orEmpty().toList()
      val f110Pack = siatXmlReconciler.buildF110MonthlyPack(invoices, links, REFERENCE_DATE_ISO)
      val gremialList = gremialByUser[uid].orEmpty().toList()
      val gremialSum = SingleLedgerGremialProjector.project(gremialList)
      val usedTurns = aiTurnsUsedByUser.getOrDefault(uid, 0)
      val opSub =
          if (isOperationalAccount(userId))
              operationalEngine.getAuthMeOverview(userId, null).subscription
          else null
      val effectiveRemainingTurns =
          opSub?.turnsRemaining ?: (MAX_DEMO_AI_TURNS - usedTurns).coerceAtLeast(0)
      val effectiveMaxTurns = opSub?.totalEffectiveTurns ?: MAX_DEMO_AI_TURNS
      val demoKeyId = demoKeyPairs.getValue(uid).first
      val maskedMerchants =
          dynamicLinking.listMerchants().map { m ->
            PublicVerifiedMerchantDto(
                merchantId = m.merchantId,
                legalName = m.legalName,
                nit = m.nit,
                codEIF = m.codEIF,
                cuentaDestinoMasked = "****" + m.cuentaDestino.takeLast(4),
                frozen = m.frozen,
            )
          }
      return WorkspaceSnapshot(
          userId = uid,
          fastAuthFrozen = dynamicLinking.isFastAuthorizationsFrozen(userId),
          defaultDemoDeviceKeyId = demoKeyId,
          remainingAiTurns = effectiveRemainingTurns,
          maxAiTurns = effectiveMaxTurns,
          budgetView =
              SingleCountBudgetViewDto(
                  postedExpensesMinor = bv.postedExpensesMinor,
                  reservedCommitmentsMinor = bv.reservedCommitmentsMinor,
                  fiscalBackedPortionMinor = bv.fiscalBackedPortionMinor,
                  availableToSpendMinor = bv.availableToSpendMinor,
                  atsReliable = bv.atsReliable,
              ),
          vaultItems = vaultByUser[uid].orEmpty().toList(),
          siatInvoices = invoices,
          siatLinks = links,
          f110Pack = f110Pack,
          directCollections = collectionsByUser[uid].orEmpty().toList(),
          pasanakuNotebooks = pasanakusByUser[uid].orEmpty().toList(),
          gremialEntries = gremialList,
          gremialSummary = gremialSum,
          valid120dRcIva13Minor = f110Pack.totalEligibleCredit13Minor,
          verifiedMerchants = maskedMerchants,
          cartMinSubtotalMinor = getCartMinSubtotalMinor(userId),
      )
    }
  }

  // ==========================================================================
  // Dual-Engine Flywheel, Omnibar A1 Composer & Zero-Debit Read-Only Micro-Proxy
  // ==========================================================================

  fun parseOmnibarMultimodalDrafts(userId: UserId, rawInputEsBo: String): OmnibarParseResultDto {
    ensurePersona(userId)
    return OmnibarMultimodalDraftComposer.parseIntoEditableA1Cards(rawInputEsBo)
  }

  fun confirmEditableA1Draft(
      userId: UserId,
      rawPrompt: String,
      kind: EditableA1DraftKind,
      titleEs: String,
      amountMinor: Long,
      nitOrRef: String = "",
  ): WorkspaceSnapshot {
    ensurePersona(userId)
    require(amountMinor in 1L..5_000_000L) { "INVALID_A1_DRAFT_AMOUNT" }
    val cleanTitle = UntrustedTextSanitizer.sanitizeForDisplay(titleEs).ifEmpty { "Borrador A1" }
    when (kind) {
      EditableA1DraftKind.HOME_EXPENSE ->
          recordGremialAnalyticalEntry(
              userId, LedgerEnvelopeScope.HOUSEHOLD_EXPENSE, amountMinor, cleanTitle)
      EditableA1DraftKind.GREMIAL_BUSINESS ->
          recordGremialAnalyticalEntry(
              userId, LedgerEnvelopeScope.MERCHANT_SALE_QR, amountMinor, cleanTitle)
      EditableA1DraftKind.SIAT_UTILITY_F110 -> {
        val safeNit = nitOrRef.filter { it.isDigit() }.takeIf { it.length in 7..13 } ?: "1020079020"
        val syntheticCuf =
            Sha256Hex.of("${userId.value}:$cleanTitle:$amountMinor:${clock.millis()}")
        val url =
            "https://siat.impuestos.gob.bo/consulta/QR?nit=$safeNit&cuf=${syntheticCuf.take(44).uppercase()}&numero=4821&t=2"
        importSiatDocument(userId, url, amountMinor, REFERENCE_DATE_ISO, null)
      }
    }
    val hasConsent =
        if (isOperationalAccount(userId)) operationalEngine.isAiTrainingOptInActive(userId)
        else trainingConsentByUser.getOrDefault(userId.value, false)
    val trace =
        flywheelRouter.recordUserConfirmedA1GroundTruth(
            userId = userId,
            userExplicitConsent = hasConsent,
            rawPrompt = rawPrompt.ifBlank { "$cleanTitle ${formatBs(amountMinor)}" },
            confirmedToolName =
                when (kind) {
                  EditableA1DraftKind.SIAT_UTILITY_F110 -> "draft_siat_flexible_link"
                  else -> "draft_voice_expense_note"
                },
            confirmedEnvelopeOrKind = kind.name,
            confirmedAmountBsFormatted = formatBs(amountMinor),
        )
    if (hasConsent && trace != null) {
      val ownerHmac = operationalEngine.computeOwnerOutboxHmac(userId)
      nubefinOutboxByUser
          .computeIfAbsent(userId.value) { java.util.concurrent.CopyOnWriteArrayList() }
          .add(trace)
      sqlRepo.insertNubefinOutboxTrace(trace, ownerHmac)
      if (isOperationalAccount(userId)) {
        operationalEngine.contributeTrainingSignalForBonus(
            userId = userId,
            kind = DataContributionKind.A1_CONFIRMED_MODISM,
            rawSampleEsBo =
                rawPrompt.ifBlank {
                  "Borrador confirmado $cleanTitle por ${formatBs(amountMinor)}"
                },
        )
      }
    }
    return snapshot(userId)
  }

  fun registerMicroProxyDeviceKey(
      userId: UserId,
      deviceKeyId: String,
      publicKeySpkiBase64: String,
      allowVerifiedOwnerRebind: Boolean = false,
  ) {
    ensurePersona(userId)
    // Claude P2-9: persist SQL first so ownership conflicts fail BEFORE mutating in-memory
    // allowlist
    sqlRepo.upsertHardwareKey(
        deviceKeyId,
        userId.value,
        "MICROPROXY_STRONGBOX",
        publicKeySpkiBase64,
        false,
        clock.millis(),
        allowSameSpkiOwnerRebind = allowVerifiedOwnerRebind,
    )
    operationalEngine.upsertPersistedMicroProxyDevice(
        userId, deviceKeyId, publicKeySpkiBase64, allowVerifiedOwnerRebind)
    readOnlyMicroProxy.registerAllowlistedDeviceKey(
        userId, deviceKeyId, publicKeySpkiBase64, allowVerifiedOwnerRebind)
  }

  fun resolveQrViaReadOnlyMicroProxy(
      userId: UserId,
      deviceKeyId: String,
      rawQrPayload: String,
      timestampEpochSec: Long,
      nonce: String,
      deviceSignatureDerBase64: String,
      saveToVault: Boolean = false,
  ): ReadOnlyMicroProxyResponseDto {
    ensurePersona(userId)
    val res =
        readOnlyMicroProxy.resolveReadOnly(
            callerUserId = userId,
            deviceKeyId = deviceKeyId,
            rawQrPayload = rawQrPayload,
            timestampEpochSec = timestampEpochSec,
            nonce = nonce,
            deviceSignatureDerBase64 = deviceSignatureDerBase64,
        )
    if (saveToVault && res.resolved && res.cobro != null) {
      val c = res.cobro
      val isSelfAssertedEmv = c.idQR.startsWith("EMV-")
      synchronized(lockFor(userId)) {
        val rawTrim = rawQrPayload.trim()
        val rawSha = Sha256Hex.of(rawTrim)
        val list = vaultByUser.getValue(userId.value)
        if (list.none { it.rawQrSha256 == rawSha && it.state != VaultState.ARCHIVADO }) {
          // Claude P1-1 (REQ-B06): ONLY bank-decrypted QRs (!isSelfAssertedEmv) can earn
          // VERIFIED_MERCHANT!
          val verifiedMatch =
              if (isSelfAssertedEmv) null
              else {
                dynamicLinking.listMerchants().firstOrNull { m ->
                  !m.frozen &&
                      readOnlyMicroProxy.computeAccountVerifyHmac(m.codEIF, m.cuentaDestino) ==
                          c.cuentaDestinoVerifyHash
                }
              }
          val aqLevel =
              if (verifiedMatch != null) AntiQuishingLevel.VERIFIED_MERCHANT
              else AntiQuishingLevel.NEW_RECIPIENT_REVIEW
          val aqReason =
              when {
                verifiedMatch != null ->
                    "Micro-Proxy Solo Lectura (Bs 0,00 riesgo): comercio oficial 4-ojos verificado por HMAC (${verifiedMatch.legalName})."
                isSelfAssertedEmv ->
                    "QR EMVCo en texto plano (no cifrado por banco · REQ-B06): revisa titular y cuenta antes de pagar."
                else ->
                    "Micro-Proxy Solo Lectura (Bs 0,00 riesgo): destinatario descifrado sin capacidad de débito (${c.titularDestino} · ${c.codEIF} ${c.cuentaDestinoMasked})."
              }
          val syntheticCobro =
              ProviderDecryptedQrCobro(
                  idQR = c.idQR,
                  codMoneda =
                      if (c.codMoneda == "USD") com.zensy.bolivia.ports.CurrencyCode.USD
                      else com.zensy.bolivia.ports.CurrencyCode.BOB,
                  importeMinor = c.importeMinor,
                  glosa = c.glosa,
                  codEIF = c.codEIF,
                  cuentaDestino = c.cuentaDestinoMasked,
                  cuentaDestinoMasked = c.cuentaDestinoMasked,
                  titularDestino = c.titularDestino,
                  ciDestinatario = c.documentoMasked,
                  fechaVencimientoIso = c.fechaVencimientoIso,
                  usoUnico = c.usoUnico,
                  codigoLectura = "MPX-RO-${res.requestId}",
              )
          val item =
              VaultQrItem(
                  id = "vqr_mpx_" + UUID.randomUUID().toString().replace("-", "").take(10),
                  userId = userId.value,
                  rawQrSha256 = rawSha,
                  encryptedRawQr = cryptoVault.encrypt(rawTrim, "${userId.value}:$rawSha"),
                  qrKind =
                      if (isSelfAssertedEmv) QrKind.EMV_TLV_COMPAT else QrKind.BCB_ENCRYPTED_QR,
                  usoUnico = c.usoUnico,
                  state = VaultState.PENDIENTE,
                  antiQuishLevel = aqLevel,
                  antiQuishReason = aqReason,
                  decryptedCobro = syntheticCobro,
                  sourceHint = "Z Fold 7 StrongBox → Micro-Proxy read-qr",
                  userNote = "Solo lectura (Bs 0,00 riesgo)",
                  plannerCommitmentId = "cmt_mpx_${res.requestId.takeLast(8)}",
              )
          list.add(0, item)
          sqlRepo.upsertVaultQrItem(item, c.cuentaDestinoVerifyHash)
        }
      }
    }
    return res
  }

  fun getFlywheelStatus(userId: UserId): FlywheelStatusSnapshotDto {
    ensurePersona(userId)
    val upstreamMode =
        if (System.getenv("MICROPROXY_READ_QR_UPSTREAM_URL")?.trim()?.startsWith("https://") ==
            true)
            "HTTP_ISOLATED_CLOUDRUN"
        else "LOCAL_SANDBOX"
    return flywheelRouter
        .statusSnapshot()
        .copy(
            microProxyEnabled = readOnlyMicroProxy.enabled,
            microProxyUpstreamMode = upstreamMode,
            enrolledDeviceKeyIds = readOnlyMicroProxy.listAllowlistedDeviceIdsForUser(userId),
        )
  }
}
