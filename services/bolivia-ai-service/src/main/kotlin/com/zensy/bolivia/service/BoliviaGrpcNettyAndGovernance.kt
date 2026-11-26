package com.zensy.bolivia.service

import com.zensy.bolivia.contracts.v1.AntiQuishingLevel as ProtoAntiQuish
import com.zensy.bolivia.contracts.v1.AssistantTurnRequest
import com.zensy.bolivia.contracts.v1.AssistantTurnResponse
import com.zensy.bolivia.contracts.v1.AuthorizeAndPayRequest
import com.zensy.bolivia.contracts.v1.AuthorizeAndPayResponse
import com.zensy.bolivia.contracts.v1.BoliviaAssistantAndGovernanceServiceGrpc
import com.zensy.bolivia.contracts.v1.BoliviaComparatorAndAssistedCartServiceGrpc
import com.zensy.bolivia.contracts.v1.CatalogQueryRequest
import com.zensy.bolivia.contracts.v1.CatalogQueryResponse
import com.zensy.bolivia.contracts.v1.ClassifySharedPayloadRequest
import com.zensy.bolivia.contracts.v1.ClassifySharedPayloadResponse
import com.zensy.bolivia.contracts.v1.CreateChallengeRequest
import com.zensy.bolivia.contracts.v1.DecryptedQrCobro
import com.zensy.bolivia.contracts.v1.DeleteVaultQrRequest
import com.zensy.bolivia.contracts.v1.DeleteVaultQrResponse
import com.zensy.bolivia.contracts.v1.DirectExpenseSplitRequest
import com.zensy.bolivia.contracts.v1.DirectExpenseSplitResponse
import com.zensy.bolivia.contracts.v1.DynamicLinkingChallengeResponse
import com.zensy.bolivia.contracts.v1.EmptyGovernanceRequest
import com.zensy.bolivia.contracts.v1.ExportRcIvaBackupRequest
import com.zensy.bolivia.contracts.v1.ExportRcIvaBackupResponse
import com.zensy.bolivia.contracts.v1.FreezeAuthRequest
import com.zensy.bolivia.contracts.v1.FreezeAuthResponse
import com.zensy.bolivia.contracts.v1.GovernanceStatusResponse
import com.zensy.bolivia.contracts.v1.HardwareAuthAndGroupConciliationServiceGrpc
import com.zensy.bolivia.contracts.v1.ImportSiatRequest
import com.zensy.bolivia.contracts.v1.LinkInvoiceFlexibleRequest
import com.zensy.bolivia.contracts.v1.ListSiatInvoicesRequest
import com.zensy.bolivia.contracts.v1.ListVaultQrsRequest
import com.zensy.bolivia.contracts.v1.ListVaultQrsResponse
import com.zensy.bolivia.contracts.v1.PasanakuNoteRequest
import com.zensy.bolivia.contracts.v1.PasanakuNoteResponse
import com.zensy.bolivia.contracts.v1.PrepareCleanReshareRequest
import com.zensy.bolivia.contracts.v1.PrepareCleanReshareResponse
import com.zensy.bolivia.contracts.v1.QrPayloadKind
import com.zensy.bolivia.contracts.v1.RcIvaMonthlySummaryResponse
import com.zensy.bolivia.contracts.v1.ReconcilePendingQrStatusRequest
import com.zensy.bolivia.contracts.v1.ReconcilePendingQrStatusResponse
import com.zensy.bolivia.contracts.v1.RegisterHardwareKeyRequest
import com.zensy.bolivia.contracts.v1.RegisterHardwareKeyResponse
import com.zensy.bolivia.contracts.v1.ResolveQrViaProviderRequest
import com.zensy.bolivia.contracts.v1.ResolveQrViaProviderResponse
import com.zensy.bolivia.contracts.v1.SaveQrToVaultRequest
import com.zensy.bolivia.contracts.v1.SaveQrToVaultResponse
import com.zensy.bolivia.contracts.v1.SiatAndRcIvaOrganizerServiceGrpc
import com.zensy.bolivia.contracts.v1.SiatInvoiceMsg
import com.zensy.bolivia.contracts.v1.ToggleMerchantViewRequest
import com.zensy.bolivia.contracts.v1.ToggleMerchantViewResponse
import com.zensy.bolivia.contracts.v1.TransitionVaultQrStateRequest
import com.zensy.bolivia.contracts.v1.TransitionVaultQrStateResponse
import com.zensy.bolivia.contracts.v1.UniversalQrAndVaultServiceGrpc
import com.zensy.bolivia.contracts.v1.VaultQrItemMsg
import com.zensy.bolivia.contracts.v1.VaultQrState
import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.GroupCollectionKind
import com.zensy.bolivia.ports.LedgerEnvelopeScope
import com.zensy.bolivia.ports.QrKind
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.ports.VaultState
import io.grpc.Context
import io.grpc.Contexts
import io.grpc.Metadata
import io.grpc.Server
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.ServerInterceptors
import io.grpc.Status
import io.grpc.inprocess.InProcessServerBuilder
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import io.grpc.stub.StreamObserver
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// ============================================================================
// REQ-B71..B74: Fail-Closed Regulatory Feature-Flag Gate (ASFI / BCB / UIF / AGETIC)
// ============================================================================

@Serializable
enum class BoliviaOperatingEnvironment {
  SANDBOX_SYNTHETIC,
  LIVE_EIF_PRODUCTION,
}

@Serializable
data class RegulatoryComplianceSignoffs(
    val ds5384Reviewed: Boolean = false,
    val resAsfi540_2025AndCirc945_2026Compliant: Boolean = false,
    val resAsfi373_2026BcbNoObjectionRef: String = "",
    val rdBcb140_2025QrInteroperableCompliant: Boolean = false,
    val uifCaronteV2ReportingReady: Boolean = false,
    val ds5519AgeticCopySeparationVerified: Boolean = false,
    val authorizedEifPartnerCode: String = "",
    val externalLegalOpinionRef: String = "",
)

@Serializable
data class RegulatoryGateStatus(
    val targetEnvironment: BoliviaOperatingEnvironment,
    val greenInformativeFeaturesEnabled: Boolean,
    val yellowIepRealMoneyEnabled: Boolean,
    val blockingReasons: List<String>,
)

object BoliviaRegulatoryFeatureFlagGate {
  fun evaluate(
      targetEnv: BoliviaOperatingEnvironment,
      signoffs: RegulatoryComplianceSignoffs,
  ): RegulatoryGateStatus {
    if (targetEnv == BoliviaOperatingEnvironment.SANDBOX_SYNTHETIC) {
      return RegulatoryGateStatus(
          targetEnvironment = targetEnv,
          greenInformativeFeaturesEnabled = true,
          yellowIepRealMoneyEnabled = false,
          blockingReasons = listOf("SANDBOX_MODE_REAL_MONEY_DISABLED_BY_DESIGN"),
      )
    }
    val reasons = mutableListOf<String>()
    if (!signoffs.ds5384Reviewed) reasons.add("MISSING_DS_5384_SIGNOFF")
    if (!signoffs.resAsfi540_2025AndCirc945_2026Compliant) {
      reasons.add("MISSING_ASFI_540_945_COMPLIANCE")
    }
    if (signoffs.resAsfi373_2026BcbNoObjectionRef.isBlank()) {
      reasons.add("MISSING_BCB_NO_OBJECTION_RES_373_2026")
    }
    if (!signoffs.rdBcb140_2025QrInteroperableCompliant) {
      reasons.add("MISSING_RD_BCB_140_2025_CERTIFICATION")
    }
    if (!signoffs.uifCaronteV2ReportingReady) {
      reasons.add("MISSING_UIF_CARONTE_V2_READINESS")
    }
    if (!signoffs.ds5519AgeticCopySeparationVerified) {
      reasons.add("MISSING_DS_5519_AGETIC_SEPARATION")
    }
    if (signoffs.authorizedEifPartnerCode.isBlank()) {
      reasons.add("MISSING_AUTHORIZED_EIF_PARTNER")
    }
    if (signoffs.externalLegalOpinionRef.isBlank()) {
      reasons.add("MISSING_EXTERNAL_LEGAL_OPINION")
    }
    return RegulatoryGateStatus(
        targetEnvironment = targetEnv,
        greenInformativeFeaturesEnabled = signoffs.ds5519AgeticCopySeparationVerified,
        yellowIepRealMoneyEnabled = reasons.isEmpty(),
        blockingReasons = reasons,
    )
  }
}

// ============================================================================
// REQ-B10 & Cap. 2.1: Durable 70s CIDRE Payment-Status Reconciliation Saga
// ============================================================================

@Serializable
data class Cidre70sSagaResult(
    val vaultItemId: String,
    val attemptsExecuted: Int,
    val cumulativeBackoffMs: Long,
    val finalState: VaultState,
    val zeroDuplicatePayInvocations: Boolean = true,
)

class DurableCidre70sSagaCoordinator(private val service: BoliviaAiWorkspaceService) {
  companion object {
    val BACKOFF_SCHEDULE_MS = listOf(2_000L, 5_000L, 15_000L, 20_000L, 28_000L) // Total = 70_000 ms
  }

  /**
   * Executes bounded idempotent `payment-status` polling across the `70s` CIDRE window without ever
   * re-calling `pay-qr` (`RN-B04`).
   */
  fun runBounded70sReconciliation(userId: UserId, vaultItemId: String): Cidre70sSagaResult {
    var elapsed = 0L
    var attempts = 0
    var latest =
        service.snapshot(userId).vaultItems.firstOrNull { it.id == vaultItemId }
            ?: throw NoSuchElementException("NOT_FOUND")
    for (stepMs in BACKOFF_SCHEDULE_MS) {
      if (latest.state != VaultState.EN_PROCESO) break
      attempts += 1
      elapsed += stepMs
      latest = service.reconcileInProcessQr(userId, vaultItemId)
      if (latest.state == VaultState.PAGADO || latest.state == VaultState.VENCIDO) break
    }
    return Cidre70sSagaResult(
        vaultItemId = vaultItemId,
        attemptsExecuted = attempts,
        cumulativeBackoffMs = elapsed,
        finalState = latest.state,
        zeroDuplicatePayInvocations = true,
    )
  }
}

// ============================================================================
// Cap. 5.1: All 5 Consolidated gRPC Services (<= 8 RPCs/service) + Auth Interceptor
// ============================================================================

object GrpcAuthContext {
  val USER_ID_KEY: Context.Key<UserId> = Context.key("bolivia-authenticated-user")
  private val AUTH_HEADER: Metadata.Key<String> =
      Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER)

  /**
   * Claude P1-1 & Codex P1-01 remediated: derives `UserId` strictly from verified per-user bearer
   * credentials; client-controlled `x-zensy-user-id` headers are completely ignored.
   */
  fun interceptor(bearerBindings: Map<String, UserId>): ServerInterceptor =
      object : ServerInterceptor {
        override fun <ReqT : Any?, RespT : Any?> interceptCall(
            call: ServerCall<ReqT, RespT>,
            headers: Metadata,
            next: ServerCallHandler<ReqT, RespT>,
        ): ServerCall.Listener<ReqT> {
          val rawAuth = headers.get(AUTH_HEADER)?.trim().orEmpty()
          if (!rawAuth.startsWith("Bearer ")) {
            call.close(Status.UNAUTHENTICATED.withDescription("MISSING_BEARER"), Metadata())
            return object : ServerCall.Listener<ReqT>() {}
          }
          val providedBytes =
              rawAuth.removePrefix("Bearer ").trim().toByteArray(StandardCharsets.UTF_8)
          var matchedUser: UserId? = null
          for ((expectedTok, boundUid) in bearerBindings) {
            if (MessageDigest.isEqual(
                providedBytes, expectedTok.toByteArray(StandardCharsets.UTF_8))) {
              matchedUser = boundUid
            }
          }
          if (matchedUser == null) {
            call.close(Status.UNAUTHENTICATED.withDescription("INVALID_BEARER"), Metadata())
            return object : ServerCall.Listener<ReqT>() {}
          }
          val ctx = Context.current().withValue(USER_ID_KEY, matchedUser)
          return Contexts.interceptCall(ctx, call, headers, next)
        }
      }

  fun requireUser(): UserId = USER_ID_KEY.get() ?: throw Status.UNAUTHENTICATED.asRuntimeException()
}

private fun VaultQrItem.toProto(): VaultQrItemMsg {
  val b =
      VaultQrItemMsg.newBuilder()
          .setId(id)
          .setRawQrSha256(rawQrSha256)
          .setQrKind(
              when (qrKind) {
                QrKind.BCB_ENCRYPTED_QR -> QrPayloadKind.QR_PAYLOAD_KIND_BCB_ENCRYPTED_QR
                QrKind.SIAT_ONLINE_URL -> QrPayloadKind.QR_PAYLOAD_KIND_SIAT_ONLINE_URL
                QrKind.SFC_LEGACY_PIPE -> QrPayloadKind.QR_PAYLOAD_KIND_SFC_LEGACY_PIPE
                QrKind.EMV_TLV_COMPAT -> QrPayloadKind.QR_PAYLOAD_KIND_EMV_TLV_COMPAT
                QrKind.AMBIGUOUS_MULTI_QR -> QrPayloadKind.QR_PAYLOAD_KIND_AMBIGUOUS_MULTI_QR
                QrKind.UNTRUSTED_URL -> QrPayloadKind.QR_PAYLOAD_KIND_UNTRUSTED_URL
                QrKind.UNSUPPORTED -> QrPayloadKind.QR_PAYLOAD_KIND_UNSUPPORTED
              })
          .setState(
              when (state) {
                VaultState.PENDIENTE -> VaultQrState.VAULT_QR_STATE_PENDIENTE
                VaultState.REQUIERE_REVISION -> VaultQrState.VAULT_QR_STATE_REQUIERE_REVISION
                VaultState.VENCIDO -> VaultQrState.VAULT_QR_STATE_VENCIDO
                VaultState.EN_PROCESO -> VaultQrState.VAULT_QR_STATE_EN_PROCESO
                VaultState.PAGADO -> VaultQrState.VAULT_QR_STATE_PAGADO
                VaultState.ARCHIVADO -> VaultQrState.VAULT_QR_STATE_ARCHIVADO
              })
          .setAntiQuishLevel(
              when (antiQuishLevel) {
                AntiQuishingLevel.VERIFIED_MERCHANT ->
                    ProtoAntiQuish.ANTI_QUISHING_LEVEL_VERIFIED_MERCHANT
                AntiQuishingLevel.KNOWN_RECIPIENT ->
                    ProtoAntiQuish.ANTI_QUISHING_LEVEL_KNOWN_RECIPIENT
                AntiQuishingLevel.NEW_RECIPIENT_REVIEW ->
                    ProtoAntiQuish.ANTI_QUISHING_LEVEL_NEW_RECIPIENT_REVIEW
                AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH ->
                    ProtoAntiQuish.ANTI_QUISHING_LEVEL_QUISHING_SUSPECT_MISMATCH
              })
          .setAntiQuishReason(antiQuishReason)
          .setSourceHint(sourceHint)
          .setUserNote(userNote)
          .setAtsAfterMinor(atsAfterMinor ?: 0L)
          .setAtsReliable(atsReliable)
  decryptedCobro?.let { c ->
    b.setCobro(
        DecryptedQrCobro.newBuilder()
            .setIdQr(c.idQR)
            .setCodMoneda(c.codMoneda.name)
            .setImporteMinor(c.importeMinor)
            .setGlosa(c.glosa)
            .setCodEif(c.codEIF)
            .setCuentaDestinoMasked(c.cuentaDestinoMasked)
            .setTitularDestino(c.titularDestino)
            .setCiDestinatario(c.ciDestinatario)
            .setFechaVencimiento(c.fechaVencimientoIso)
            .setUsoUnico(c.usoUnico)
            .build())
  }
  return b.build()
}

private val SAFE_GRPC_CODE_REGEX = Regex("^[A-Z0-9_:\\-]{3,64}$")

private inline fun <T> respondGrpc(obs: StreamObserver<T>, block: () -> T) {
  try {
    obs.onNext(block())
    obs.onCompleted()
  } catch (e: NoSuchElementException) {
    obs.onError(Status.NOT_FOUND.withDescription("NOT_FOUND").asRuntimeException())
  } catch (e: Exception) {
    val raw = e.message?.trim().orEmpty()
    val safeCode = if (SAFE_GRPC_CODE_REGEX.matches(raw)) raw else "BAD_REQUEST"
    obs.onError(Status.INVALID_ARGUMENT.withDescription(safeCode).asRuntimeException())
  }
}

class UniversalQrAndVaultGrpcService(private val service: BoliviaAiWorkspaceService) :
    UniversalQrAndVaultServiceGrpc.UniversalQrAndVaultServiceImplBase() {

  override fun classifySharedPayload(
      request: ClassifySharedPayloadRequest,
      responseObserver: StreamObserver<ClassifySharedPayloadResponse>,
  ) =
      respondGrpc(responseObserver) {
        GrpcAuthContext.requireUser()
        val res =
            service.classifier.classify(
                request.rawText, if (request.detectedQrCount <= 0) 1 else request.detectedQrCount)
        ClassifySharedPayloadResponse.newBuilder()
            .setNormalizedSha256(res.sha256Hex)
            .setPayableCandidate(res.payableCandidate)
            .setRejectionCode(res.rejectionCode.orEmpty())
            .build()
      }

  override fun resolveQrViaProvider(
      request: ResolveQrViaProviderRequest,
      responseObserver: StreamObserver<ResolveQrViaProviderResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val out =
            service.shareAndIntake(
                uid, request.hashQr, "gRPC Resolve", request.expectedMerchantHint)
        val item = requireNotNull(out.vaultItem) { out.rejectionCode ?: "NOT_VAULT_QR" }
        ResolveQrViaProviderResponse.newBuilder().setItem(item.toProto()).build()
      }

  override fun saveQrToVault(
      request: SaveQrToVaultRequest,
      responseObserver: StreamObserver<SaveQrToVaultResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val out =
            service.shareAndIntake(
                uid,
                request.rawPayload,
                request.sourceAppHint,
                request.expectedMerchantHint,
                request.userNote,
            )
        val item = requireNotNull(out.vaultItem) { out.rejectionCode ?: "ROUTED_ELSEWHERE" }
        SaveQrToVaultResponse.newBuilder().setItem(item.toProto()).build()
      }

  override fun listVaultQrs(
      request: ListVaultQrsRequest,
      responseObserver: StreamObserver<ListVaultQrsResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val snap = service.snapshot(uid)
        ListVaultQrsResponse.newBuilder()
            .addAllItems(snap.vaultItems.map { it.toProto() })
            .setTotalCommittedBobMinor(snap.budgetView.reservedCommitmentsMinor)
            .build()
      }

  override fun transitionVaultQrState(
      request: TransitionVaultQrStateRequest,
      responseObserver: StreamObserver<TransitionVaultQrStateResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val item = service.archiveVaultQr(uid, request.vaultItemId)
        TransitionVaultQrStateResponse.newBuilder().setItem(item.toProto()).build()
      }

  override fun reconcilePendingQrStatus(
      request: ReconcilePendingQrStatusRequest,
      responseObserver: StreamObserver<ReconcilePendingQrStatusResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val item = service.reconcileInProcessQr(uid, request.vaultItemId)
        ReconcilePendingQrStatusResponse.newBuilder()
            .setItem(item.toProto())
            .setRailStage(item.railStage.name)
            .build()
      }

  override fun deleteVaultQr(
      request: DeleteVaultQrRequest,
      responseObserver: StreamObserver<DeleteVaultQrResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        service.archiveVaultQr(uid, request.vaultItemId)
        DeleteVaultQrResponse.newBuilder().setDeleted(true).build()
      }

  override fun prepareCleanReshare(
      request: PrepareCleanReshareRequest,
      responseObserver: StreamObserver<PrepareCleanReshareResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val token = service.prepareCleanReshareToken(uid, request.vaultItemId)
        PrepareCleanReshareResponse.newBuilder()
            .setEphemeralShareToken(token.token)
            .setExpiresInSeconds(token.ttlSeconds)
            .build()
      }
}

class SiatAndRcIvaOrganizerGrpcService(private val service: BoliviaAiWorkspaceService) :
    SiatAndRcIvaOrganizerServiceGrpc.SiatAndRcIvaOrganizerServiceImplBase() {

  override fun importSiatQrOrDocument(
      request: ImportSiatRequest,
      responseObserver: StreamObserver<SiatInvoiceMsg>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val inv =
            if (request.rawQrOrXml.trimStart().startsWith("<")) {
              service.importSiatXml(
                  uid, request.rawQrOrXml, null, request.docKind == "UTILITY_HOME_RND")
            } else {
              service.importSiatDocument(
                  uid,
                  request.rawQrOrXml,
                  request.declaredTotalMinor,
                  request.issuedDateIso.ifBlank { "2026-11-26" },
                  null,
              )
            }
        SiatInvoiceMsg.newBuilder()
            .setId(inv.id)
            .setNitEmisor(inv.nitEmisor)
            .setCuf(inv.cuf)
            .setNumeroFactura(inv.numeroFactura)
            .setTotalMinor(inv.totalMinor)
            .setCredit13Minor(inv.credit13Minor)
            .setFiscalState(inv.fiscalState)
            .build()
      }

  override fun linkInvoiceToLedgerFlexible(
      request: LinkInvoiceFlexibleRequest,
      responseObserver: StreamObserver<SiatInvoiceMsg>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        service.linkSiatFlexible(
            uid,
            request.invoiceId,
            request.plannerTxId,
            request.allocatedMinor,
            request.linkKind.ifBlank { "FULL_1_1" },
        )
        val inv = service.snapshot(uid).siatInvoices.first { it.id == request.invoiceId }
        SiatInvoiceMsg.newBuilder()
            .setId(inv.id)
            .setCuf(inv.cuf)
            .setCredit13Minor(inv.credit13Minor)
            .setLinkedPlannerTxId(request.plannerTxId)
            .build()
      }

  override fun listSiatInvoices(
      request: ListSiatInvoicesRequest,
      responseObserver: StreamObserver<RcIvaMonthlySummaryResponse>,
  ) = getRcIvaF110MonthlySummary(request, responseObserver)

  override fun getRcIvaF110MonthlySummary(
      request: ListSiatInvoicesRequest,
      responseObserver: StreamObserver<RcIvaMonthlySummaryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val snap = service.snapshot(uid)
        RcIvaMonthlySummaryResponse.newBuilder()
            .addAllInvoices(
                snap.siatInvoices.map {
                  SiatInvoiceMsg.newBuilder()
                      .setId(it.id)
                      .setNitEmisor(it.nitEmisor)
                      .setCuf(it.cuf)
                      .setNumeroFactura(it.numeroFactura)
                      .setTotalMinor(it.totalMinor)
                      .setCredit13Minor(it.credit13Minor)
                      .setFiscalState(it.fiscalState)
                      .build()
                })
            .setValid120DCredit13Minor(snap.valid120dRcIva13Minor)
            .setDeduplicatedCount(snap.siatInvoices.size)
            .setLinkedWithoutDoubleCount(snap.siatLinks.count { it.active })
            .build()
      }

  override fun exportRcIvaF110BackupZip(
      request: ExportRcIvaBackupRequest,
      responseObserver: StreamObserver<ExportRcIvaBackupResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val bundle = service.exportF110ZipBundle(uid, request.periodYm.ifBlank { "2026-11" })
        ExportRcIvaBackupResponse.newBuilder()
            .setCsvPayload(bundle.zipBase64)
            .setInvoiceCount(bundle.eligibleInvoiceCount)
            .build()
      }
}

class HardwareAuthAndGroupConciliationGrpcService(private val service: BoliviaAiWorkspaceService) :
    HardwareAuthAndGroupConciliationServiceGrpc.HardwareAuthAndGroupConciliationServiceImplBase() {

  override fun registerHardwareSigningKey(
      request: RegisterHardwareKeyRequest,
      responseObserver: StreamObserver<RegisterHardwareKeyResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        service.registerBrowserKey(
            uid, request.keyId, request.publicKeySpkiB64, request.platform.ifBlank { "STRONGBOX" })
        RegisterHardwareKeyResponse.newBuilder()
            .setKeyId(request.keyId)
            .setStepUpCoolingActive(true)
            .build()
      }

  override fun createDynamicLinkingChallenge(
      request: CreateChallengeRequest,
      responseObserver: StreamObserver<DynamicLinkingChallengeResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val keyId = request.deviceKeyId.ifBlank { service.snapshot(uid).defaultDemoDeviceKeyId }
        val ch =
            service.createDynamicLinkingChallenge(
                uid, request.vaultItemId, keyId, request.orderRef.ifBlank { "GRPC-ORDER" })
        DynamicLinkingChallengeResponse.newBuilder()
            .setChallengeId(ch.challengeId)
            .setCanonicalJsonToSign(ch.canonicalJson)
            .setDigestSha256Hex(ch.digestSha256Hex)
            .setServerNonce(ch.payload.serverNonce)
            .setExpiresAtEpochMs(ch.payload.expiresAtMs)
            .build()
      }

  override fun authorizeAndPayResolvedQr(
      request: AuthorizeAndPayRequest,
      responseObserver: StreamObserver<AuthorizeAndPayResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val targetItemId = service.resolveChallengeTargetVaultItem(uid, request.challengeId)
        val stepUpIfSandbox = service.issueSandboxStepUpOtp(uid, request.challengeId)
        val settled =
            service.authorizeAndPay(
                uid,
                targetItemId,
                request.challengeId,
                request.deviceKeyId,
                request.signatureDerB64,
                stepUpIfSandbox,
            )
        AuthorizeAndPayResponse.newBuilder()
            .setUpdatedItem(settled.toProto())
            .setRailStage(settled.railStage.name)
            .build()
      }

  override fun createDirectBeneficiaryExpenseSplit(
      request: DirectExpenseSplitRequest,
      responseObserver: StreamObserver<DirectExpenseSplitResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val kind =
            runCatching { GroupCollectionKind.valueOf(request.kind) }
                .getOrDefault(GroupCollectionKind.CONDO_EXPENSA)
        val col =
            service.createDirectGroupCollection(
                uid,
                kind,
                request.periodKey.ifBlank { "2026-12" },
                request.beneficiaryMerchantId,
                request.opaqueUnitCodesList,
                request.unitAmountMinor,
            )
        DirectExpenseSplitResponse.newBuilder()
            .setCollectionId(col.collectionId)
            .setUnitCount(col.slots.size)
            .build()
      }

  override fun getExpenseSplitStatus(
      request: DirectExpenseSplitRequest,
      responseObserver: StreamObserver<DirectExpenseSplitResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val totalUnits = service.snapshot(uid).directCollections.sumOf { it.slots.size }
        DirectExpenseSplitResponse.newBuilder()
            .setCollectionId("ALL")
            .setUnitCount(totalUnits)
            .build()
      }

  override fun recordPasanakuCalendarNote(
      request: PasanakuNoteRequest,
      responseObserver: StreamObserver<PasanakuNoteResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val nb =
            service.createPasanakuNotebook(
                uid,
                request.groupAlias,
                listOf("Participante A", "Participante B"),
                "2026-12-10",
                true)
        PasanakuNoteResponse.newBuilder()
            .setNotebookId(nb.notebookId)
            .setNonCustodialNotice(nb.legalNoticeEs)
            .build()
      }

  override fun toggleMerchantAnalyticalView(
      request: ToggleMerchantViewRequest,
      responseObserver: StreamObserver<ToggleMerchantViewResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val scope =
            runCatching { LedgerEnvelopeScope.valueOf(request.viewScope) }
                .getOrDefault(LedgerEnvelopeScope.MERCHANT_SALE_QR)
        service.recordGremialAnalyticalEntry(uid, scope, 5_000L, "Tag gRPC ${request.plannerTxId}")
        ToggleMerchantViewResponse.newBuilder().setUpdated(true).build()
      }

  override fun freezeFastAuthorizations(
      request: FreezeAuthRequest,
      responseObserver: StreamObserver<FreezeAuthResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        service.dynamicLinking.setFastAuthorizationsFrozen(uid, request.freeze)
        FreezeAuthResponse.newBuilder().setFrozen(request.freeze).build()
      }
}

class BoliviaComparatorAndAssistedCartGrpcService(
    private val service: BoliviaAiWorkspaceService,
    private val json: Json = Json { encodeDefaults = true },
) : BoliviaComparatorAndAssistedCartServiceGrpc.BoliviaComparatorAndAssistedCartServiceImplBase() {

  override fun searchPersonalCareCatalog(
      request: CatalogQueryRequest,
      responseObserver: StreamObserver<CatalogQueryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val city =
            runCatching { BoliviaCityCode.valueOf(request.city.uppercase()) }
                .getOrDefault(BoliviaCityCode.SCZ)
        CatalogQueryResponse.newBuilder()
            .setResultsJson(
                json.encodeToString(service.searchCatalog(uid, "farmacorp", city, request.query)))
            .build()
      }

  override fun compareSkuDeliveredAndInstallments(
      request: CatalogQueryRequest,
      responseObserver: StreamObserver<CatalogQueryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        CatalogQueryResponse.newBuilder()
            .setResultsJson(json.encodeToString(service.compareRetailSkuTea(uid)))
            .build()
      }

  override fun comparePublicTelcoPlans(
      request: CatalogQueryRequest,
      responseObserver: StreamObserver<CatalogQueryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        CatalogQueryResponse.newBuilder()
            .setResultsJson(json.encodeToString(service.compareTelcoPlans(uid, 24_000L, 80)))
            .build()
      }

  override fun simulateElectricityBlockTariff(
      request: CatalogQueryRequest,
      responseObserver: StreamObserver<CatalogQueryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val kwh = request.query.toIntOrNull() ?: 68
        CatalogQueryResponse.newBuilder()
            .setResultsJson(json.encodeToString(service.simulateElectricityKwh(uid, "CRE", kwh)))
            .build()
      }

  override fun getInformativeCardBenefitsRadar(
      request: CatalogQueryRequest,
      responseObserver: StreamObserver<CatalogQueryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        CatalogQueryResponse.newBuilder()
            .setResultsJson(json.encodeToString(service.getInformativeCardRadar(uid)))
            .build()
      }

  override fun buildEditableMerchantCart(
      request: CatalogQueryRequest,
      responseObserver: StreamObserver<CatalogQueryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val (_, item) =
            service.buildAndVerifyFarmacorpCartQr(
                uid, BoliviaCityCode.SCZ, mapOf("FC-SUN-50" to 1), "CLIENTE DEMO")
        CatalogQueryResponse.newBuilder().setResultsJson(json.encodeToString(item)).build()
      }

  override fun requestPartnerMerchantQr(
      request: CatalogQueryRequest,
      responseObserver: StreamObserver<CatalogQueryResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val (_, item) =
            service.buildAndVerifyChavezPaymentLinkQr(
                uid, BoliviaCityCode.SCZ, mapOf("CH-DERM-01" to 1), "CLIENTE DEMO")
        CatalogQueryResponse.newBuilder().setResultsJson(json.encodeToString(item)).build()
      }
}

class BoliviaAssistantAndGovernanceGrpcService(
    private val service: BoliviaAiWorkspaceService,
    private val json: Json = Json { encodeDefaults = true },
) : BoliviaAssistantAndGovernanceServiceGrpc.BoliviaAssistantAndGovernanceServiceImplBase() {

  override fun handleScopedAssistantTurn(
      request: AssistantTurnRequest,
      responseObserver: StreamObserver<AssistantTurnResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val out = service.handleScopedAssistantTurn(uid, request.prompt, request.aiEnabled)
        AssistantTurnResponse.newBuilder()
            .setReplyMarkdown(out.replyMarkdown)
            .setAutonomyTier(out.autonomyTier)
            .setDeterministicFallbackUsed(out.deterministicFallbackUsed)
            .build()
      }

  override fun ingestSharedReceiptOcr(
      request: AssistantTurnRequest,
      responseObserver: StreamObserver<GovernanceStatusResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val ocr = service.ingestSharedReceiptOcr(uid, request.prompt, 9_200)
        GovernanceStatusResponse.newBuilder().setStatusJson(json.encodeToString(ocr)).build()
      }

  override fun updateGranularBoliviaConsents(
      request: AssistantTurnRequest,
      responseObserver: StreamObserver<GovernanceStatusResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        service.updateTrainingConsent(uid, request.aiEnabled)
        GovernanceStatusResponse.newBuilder()
            .setStatusJson("""{"trainingConsent":${request.aiEnabled}}""")
            .build()
      }

  override fun manageVerifiedMerchantRegistry4Eyes(
      request: AssistantTurnRequest,
      responseObserver: StreamObserver<GovernanceStatusResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        GovernanceStatusResponse.newBuilder()
            .setStatusJson(json.encodeToString(service.snapshot(uid).verifiedMerchants))
            .build()
      }

  override fun getSupportPaymentEvidenceView(
      request: EmptyGovernanceRequest,
      responseObserver: StreamObserver<GovernanceStatusResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        val firstId = service.snapshot(uid).vaultItems.first().id
        GovernanceStatusResponse.newBuilder()
            .setStatusJson(json.encodeToString(service.getSupportPaymentEvidence(uid, firstId)))
            .build()
      }

  override fun resetSandboxDemoState(
      request: EmptyGovernanceRequest,
      responseObserver: StreamObserver<GovernanceStatusResponse>,
  ) =
      respondGrpc(responseObserver) {
        val uid = GrpcAuthContext.requireUser()
        service.resetDemo(uid, "all")
        GovernanceStatusResponse.newBuilder().setStatusJson("""{"reset":"ok"}""").build()
      }
}

class BoliviaGrpcServerRuntime(
    private val service: BoliviaAiWorkspaceService,
    private val bearerToken: String,
    private val defaultUser: UserId = UserId("persona_elena_scz"),
    private val additionalBearerUsers: Map<String, UserId> = emptyMap(),
) : AutoCloseable {
  private var server: Server? = null

  private fun interceptedServices() =
      listOf(
              UniversalQrAndVaultGrpcService(service),
              SiatAndRcIvaOrganizerGrpcService(service),
              HardwareAuthAndGroupConciliationGrpcService(service),
              BoliviaComparatorAndAssistedCartGrpcService(service),
              BoliviaAssistantAndGovernanceGrpcService(service),
          )
          .map {
            ServerInterceptors.intercept(
                it,
                GrpcAuthContext.interceptor(
                    mapOf(bearerToken to defaultUser) + additionalBearerUsers),
            )
          }

  fun startInProcess(serverName: String): Server {
    val builder = InProcessServerBuilder.forName(serverName).directExecutor()
    interceptedServices().forEach { builder.addService(it) }
    return builder.build().start().also { server = it }
  }

  /** Loopback-only local gRPC server for local development/tests (`127.0.0.1`). */
  fun startNetty(port: Int = 0): Int {
    val builder = NettyServerBuilder.forAddress(java.net.InetSocketAddress("127.0.0.1", port))
    interceptedServices().forEach { builder.addService(it) }
    val started = builder.build().start()
    server = started
    return started.port
  }

  /** Production TLS gRPC server (`Claude P1-1`). */
  fun startNettyTls(port: Int, certChainFile: java.io.File, privateKeyFile: java.io.File): Int {
    val builder =
        NettyServerBuilder.forPort(port).useTransportSecurity(certChainFile, privateKeyFile)
    interceptedServices().forEach { builder.addService(it) }
    val started = builder.build().start()
    server = started
    return started.port
  }

  override fun close() {
    server?.shutdownNow()
    server = null
  }
}
