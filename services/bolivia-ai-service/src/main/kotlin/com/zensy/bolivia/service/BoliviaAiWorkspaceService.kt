package com.zensy.bolivia.service

import com.zensy.bolivia.adapters.SyntheticTesabizQrRailAdapter
import com.zensy.bolivia.crypto.P256DynamicLinkingEngine
import com.zensy.bolivia.engine.AntiQuishingEvaluation
import com.zensy.bolivia.engine.AntiQuishingShieldEvaluator
import com.zensy.bolivia.engine.DeterministicQrClassifier
import com.zensy.bolivia.engine.Sha256Hex
import com.zensy.bolivia.engine.SiatF110OrganizerEngine
import com.zensy.bolivia.engine.SingleCountBudgetView
import com.zensy.bolivia.engine.UntrustedTextSanitizer
import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.DynamicLinkingChallenge
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrKind
import com.zensy.bolivia.ports.QrRailResolutionAndPayPort
import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.SiatInvoiceRecord
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.ports.VaultState
import com.zensy.bolivia.ports.VerifiedMerchantEntry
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
    val valid120dRcIva13Minor: Long,
    val verifiedMerchants: List<VerifiedMerchantEntry>,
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
    private val qrRail: QrRailResolutionAndPayPort = SyntheticTesabizQrRailAdapter(),
    val classifier: DeterministicQrClassifier = DeterministicQrClassifier(),
    private val antiQuish: AntiQuishingShieldEvaluator = AntiQuishingShieldEvaluator(),
    private val siatEngine: SiatF110OrganizerEngine = SiatF110OrganizerEngine(classifier),
    val dynamicLinking: P256DynamicLinkingEngine = P256DynamicLinkingEngine(),
    private val clock: Clock = Clock.systemUTC(),
    jdbcUrl: String =
        "jdbc:h2:mem:bolivia_ai_${UUID.randomUUID().toString().take(8)};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
) {

  companion object {
    const val MAX_DEMO_AI_TURNS = 15
    const val MAX_PROMPT_CHARS = 280
    const val REFERENCE_DATE_ISO = "2026-11-26"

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
  }

  private data class SettledTx(val txId: String, val amountMinor: Long)

  private val userLocks = ConcurrentHashMap<String, Any>()
  private val vaultByUser = ConcurrentHashMap<String, MutableList<VaultQrItem>>()
  private val rawPayloadByVaultId = ConcurrentHashMap<String, String>()
  private val hintByVaultId = ConcurrentHashMap<String, String>()
  private val txCodeByVaultItem = ConcurrentHashMap<String, String>()
  private val siatByUser = ConcurrentHashMap<String, MutableList<SiatInvoiceRecord>>()
  private val settledLedgerDebitsByUser = ConcurrentHashMap<String, MutableList<SettledTx>>()
  private val knownRecipientsByUser = ConcurrentHashMap<String, MutableSet<String>>()
  private val walletBalanceByUser = ConcurrentHashMap<String, Long?>()
  private val aiTurnsUsedByUser = ConcurrentHashMap<String, Int>()
  private val demoKeyPairs = ConcurrentHashMap<String, Pair<String, KeyPair>>()

  init {
    runLiquibaseMigrations(jdbcUrl)
    seedDefaults()
  }

  private fun lockFor(userId: UserId): Any = userLocks.computeIfAbsent(userId.value) { Any() }

  private fun runLiquibaseMigrations(jdbcUrl: String) {
    DriverManager.getConnection(jdbcUrl, "sa", "").use { conn ->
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
    }
    seedPersona(UserId("persona_elena_scz"))
  }

  fun seedPersona(userId: UserId) {
    synchronized(lockFor(userId)) {
      val uid = userId.value
      dynamicLinking.clearUserState(userId)
      vaultByUser[uid]?.forEach { old ->
        rawPayloadByVaultId.remove(old.id)
        hintByVaultId.remove(old.id)
        txCodeByVaultItem.remove(old.id)
      }
      vaultByUser[uid] = mutableListOf()
      siatByUser[uid] = mutableListOf()
      settledLedgerDebitsByUser[uid] =
          mutableListOf(
              SettledTx("tx_settled_42000", 42_000L),
              SettledTx("tx_settled_18500", 18_500L),
          )
      knownRecipientsByUser[uid] = mutableSetOf("BNB:1050048821:4829104")
      walletBalanceByUser[uid] = 320_000L
      aiTurnsUsedByUser[uid] = 0

      val kp = P256DynamicLinkingEngine.generateP256KeyPair()
      val keyId = "hw_strongbox_${uid.takeLast(6)}_${UUID.randomUUID().toString().take(4)}"
      val spkiB64 = Base64.getEncoder().encodeToString(kp.public.encoded)
      dynamicLinking.registerDeviceKey(
          userId = userId,
          keyId = keyId,
          platform = "STRONGBOX",
          publicKeySpkiBase64 = spkiB64,
          attestationVerified = true,
          enrolledAtMs = clock.millis() - (7L * 86_400_000L),
      )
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
      importSiatDocument(
          userId = userId,
          rawQrOrPipe = SyntheticTesabizQrRailAdapter.SAMPLE_SIAT_URL_FARMACORP,
          declaredTotalMinor = 18_500L,
          issuedDateIso = "2026-11-18",
          linkedTxId = "tx_settled_18500",
      )
    }
  }

  fun signWithDemoHardwareKey(userId: UserId, canonicalJson: String): Pair<String, String> {
    ensurePersona(userId)
    val pair = demoKeyPairs.getValue(userId.value)
    return pair.first to
        P256DynamicLinkingEngine.signCanonicalJson(pair.second.private, canonicalJson)
  }

  /**
   * Browser sandbox keys are registered with real `clock.millis()` and `attestationVerified =
   * false` so they ALWAYS require server-bound step-up (`Claude P1 #9` + `Codex P1 #1`)!
   */
  fun registerBrowserKey(
      userId: UserId,
      keyId: String,
      publicKeySpkiBase64: String,
      platform: String = "WEBAUTHN_SANDBOX",
  ) {
    ensurePersona(userId)
    dynamicLinking.registerDeviceKey(
        userId = userId,
        keyId = keyId,
        platform = platform,
        publicKeySpkiBase64 = publicKeySpkiBase64,
        attestationVerified = false,
        enrolledAtMs = clock.millis(),
    )
  }

  private fun ensurePersona(userId: UserId) {
    if (!vaultByUser.containsKey(userId.value)) {
      seedPersona(userId)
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
      // URL-only SIAT carries 0 amount until user/XML confirms (`Claude P1 #10`, `Codex P2`)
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

    // Call provider `readQr` OUTSIDE user lock (`Claude P2` — never hold lock across 70s network
    // call!)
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

      // Deduplication (`Claude P1 #5, P2` + `Codex P1 #4` + `BO-12` risk escalation!):
      // - Single-use QR: deduplicate across ALL states EXCEPT `ARCHIVADO` that was never
      // paid/in-process;
      //   if it WAS `PAGADO` or `EN_PROCESO` (even if archived!), block duplicate creation!
      // - Static QR (`usoUnico == false`): deduplicate while an item with same hash is `PENDIENTE`
      // / `REQUIERE_REVISION`!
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
        // BO-12: If a new share brings a higher-risk merchant hint, escalate the deduplicated item!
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
                  "AES256GCM:" + Sha256Hex.of("local_wrap:" + classification.normalizedPayload),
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
      return dynamicLinking.issueChallenge(
          userId = userId,
          vaultItem = item,
          deviceKeyId = deviceKeyId,
          orderRef = orderRef,
          nowMs = clock.millis(),
      )
    }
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

    // Phase 1 (under lock): Re-validate live cobro, expiry, anti-quishing, P-256 signature, and
    // pre-write EN_PROCESO!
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

          // Deterministic idempotency key derived from `(userId, idQR)` for single-use QRs (`Claude
          // P1 #5`)
          val derivedTxCode =
              txCodeByVaultItem.computeIfAbsent(current.id) {
                if (liveCobro.usoUnico) {
                  "ZBO-" + Sha256Hex.of("${userId.value}:${liveCobro.idQR}").take(24).uppercase()
                } else {
                  "ZBO-" +
                      Sha256Hex.of("${userId.value}:${current.id}:${UUID.randomUUID()}")
                          .take(24)
                          .uppercase()
                }
              }

          // Pre-write `EN_PROCESO` BEFORE calling external rail (`Claude P1 #5` + `Codex P1 #2`)!
          list[idx] =
              current.copy(
                  decryptedCobro = liveCobro,
                  state = VaultState.EN_PROCESO,
                  railStage = RailSettlementStage.INTERMEDIARY_RECEIVED,
              )
          liveCobro to derivedTxCode
        }

    // Phase 2 (outside user lock): Call payment rail! If it throws a network timeout, item stays
    // safely `EN_PROCESO`!
    val railRes =
        try {
          qrRail.payQr(userId, cobroToPay, txCode)
        } catch (_: Exception) {
          return synchronized(lockFor(userId)) {
            vaultByUser.getValue(userId.value).first { it.id == vaultItemId }
          }
        }

    // Phase 3 (under lock): Commit final rail status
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

      if (wasNotPaid && railRes.vaultState == VaultState.PAGADO) {
        settledLedgerDebitsByUser
            .getValue(userId.value)
            .add(SettledTx("tx_${txCode.lowercase()}", cobroToPay.importeMinor))
        walletBalanceByUser.computeIfPresent(userId.value) { _, bal ->
          bal - cobroToPay.importeMinor
        }
        knownRecipientsByUser
            .getValue(userId.value)
            .add(
                "${cobroToPay.codEIF.uppercase()}:${cobroToPay.cuentaDestino}:${cobroToPay.ciDestinatario}")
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
      // Never downgrade `EN_PROCESO` back to `PENDIENTE` on `NOT_SENT` (`Claude P1 #5`)!
      if (current.state == VaultState.EN_PROCESO && status.vaultState == VaultState.PENDIENTE) {
        return current
      }
      val wasNotPaid = current.state != VaultState.PAGADO
      val updated =
          current.copy(
              state = status.vaultState,
              railStage = status.stage,
              plannerCommitmentId =
                  if (status.vaultState == VaultState.PAGADO) null else current.plannerCommitmentId,
          )
      list[idx] = updated
      if (wasNotPaid && status.vaultState == VaultState.PAGADO) {
        settledLedgerDebitsByUser
            .getValue(userId.value)
            .add(SettledTx("tx_${txCode.lowercase()}", cobro.importeMinor))
        walletBalanceByUser.computeIfPresent(userId.value) { _, bal -> bal - cobro.importeMinor }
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
      return updated
    }
  }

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

      // Validate `linkedTxId` exists in user's settled ledger before counting as fiscal-backed
      // (`Claude P2`)
      val validLink =
          !linkedTxId.isNullOrBlank() &&
              settledLedgerDebitsByUser.getValue(userId.value).any { it.txId == linkedTxId }
      val enriched =
          if (validLink) parsed.copy(linkedPlannerTxIds = listOf(linkedTxId!!)) else parsed
      list.add(0, enriched)
      return enriched
    }
  }

  fun handleScopedAssistantTurn(
      userId: UserId,
      prompt: String,
      aiEnabled: Boolean,
  ): AssistantTurnOutcome {
    ensurePersona(userId)
    val trimmed = prompt.trim()
    val used = aiTurnsUsedByUser.getOrDefault(userId.value, 0)

    if (trimmed.length > MAX_PROMPT_CHARS) {
      return AssistantTurnOutcome(
          replyMarkdown =
              "Consulta demasiado larga (`>${MAX_PROMPT_CHARS}` caracteres). Resume tu pregunta sobre tu Bóveda QR, facturas `SIAT` o presupuesto.",
          autonomyTier = "A0",
          aiModeActive = aiEnabled,
          deterministicFallbackUsed = true,
          remainingSessionTurns = (MAX_DEMO_AI_TURNS - used).coerceAtLeast(0),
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
          remainingSessionTurns = (MAX_DEMO_AI_TURNS - used).coerceAtLeast(0),
          blockedByGuardrail = true,
      )
    }

    val snap = snapshot(userId)
    val deterministicReply = buildDeterministicBoliviaSummary(snap, trimmed)

    if (!aiEnabled) {
      return AssistantTurnOutcome(
          replyMarkdown = "**[Modo Sin IA Activo · 100% Determinista]** $deterministicReply",
          autonomyTier = "A0",
          aiModeActive = false,
          deterministicFallbackUsed = true,
          remainingSessionTurns = (MAX_DEMO_AI_TURNS - used).coerceAtLeast(0),
      )
    }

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
    val candidate = "En **Zensy Asistente Bolivia**: $deterministicReply"
    val safeReply = if (passesCopyLint(candidate)) candidate else deterministicReply
    return AssistantTurnOutcome(
        replyMarkdown = safeReply,
        autonomyTier = "A0",
        aiModeActive = true,
        deterministicFallbackUsed = false,
        remainingSessionTurns = MAX_DEMO_AI_TURNS - nextUsed,
    )
  }

  private fun buildDeterministicBoliviaSummary(snap: WorkspaceSnapshot, prompt: String): String {
    val p = prompt.lowercase()
    val suspectCount =
        snap.vaultItems.count { it.antiQuishLevel == AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH }
    val pendingCount = snap.vaultItems.count { it.state == VaultState.PENDIENTE }
    val committedBs = formatBs(snap.budgetView.reservedCommitmentsMinor)
    val atsBs = snap.budgetView.availableToSpendMinor?.let { formatBs(it) } ?: "No disponible"
    val f110Bs = formatBs(snap.valid120dRcIva13Minor)

    return when {
      p.contains("quish") ||
          p.contains("estafa") ||
          p.contains("sospech") ||
          p.contains("farmacorp") ->
          "Detectamos **$suspectCount** QR con alerta **Anti-Quishing ASFI** en tu Bóveda (destinatario bancario distinto al comercio anunciado) y **1** QR verificado `4-ojos` de `FARMACORP S.A.`. Nunca autorices QRs sustituidos."
      p.contains("siat") || p.contains("110") || p.contains("factura") || p.contains("iva") ->
          "Llevas **$f110Bs** de crédito fiscal `RC-IVA 13%` hábil (`<= 120` días) en **${snap.siatInvoices.size}** documento(s) deduplicados por `CUF`, conciliados con `0` doble conteo sobre tus gastos."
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

  /** Strictly per-user reset (`Claude P1 #5` + `Codex P1 #6`). */
  fun resetDemo(userId: UserId, scope: String) {
    when (scope.lowercase()) {
      "ai_quota" -> aiTurnsUsedByUser[userId.value] = 0
      else -> {
        if (qrRail is SyntheticTesabizQrRailAdapter) {
          qrRail.resetForUser(userId)
        }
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
    val linkedSiat =
        siatByUser[userId.value]
            .orEmpty()
            .filter { it.linkedPlannerTxIds.isNotEmpty() }
            .map { it.totalMinor }
    val verifiedBal = walletBalanceByUser[userId.value]
    return SiatF110OrganizerEngine.computeSingleCountSummary(
        settledLedgerDebitsMinor = debits,
        pendingVaultCommitmentsMinor = pendingCommitments,
        linkedSiatInvoicesMinor = linkedSiat,
        verifiedWalletBalanceMinor = verifiedBal,
    )
  }

  fun snapshot(userId: UserId): WorkspaceSnapshot {
    ensurePersona(userId)
    synchronized(lockFor(userId)) {
      val uid = userId.value
      val bv = computeBudgetViewLocked(userId)
      val invoices = siatByUser[uid].orEmpty().toList()
      val valid13 = invoices.filter { it.within120Days }.sumOf { it.credit13Minor }
      val usedTurns = aiTurnsUsedByUser.getOrDefault(uid, 0)
      val demoKeyId = demoKeyPairs.getValue(uid).first
      return WorkspaceSnapshot(
          userId = uid,
          fastAuthFrozen = dynamicLinking.isFastAuthorizationsFrozen(userId),
          defaultDemoDeviceKeyId = demoKeyId,
          remainingAiTurns = (MAX_DEMO_AI_TURNS - usedTurns).coerceAtLeast(0),
          maxAiTurns = MAX_DEMO_AI_TURNS,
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
          valid120dRcIva13Minor = valid13,
          verifiedMerchants = dynamicLinking.listMerchants(),
      )
    }
  }
}
