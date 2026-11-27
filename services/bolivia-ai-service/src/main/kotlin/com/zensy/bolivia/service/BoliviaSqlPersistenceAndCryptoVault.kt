package com.zensy.bolivia.service

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.upsert

/**
 * REQ-B11: Authenticated envelope encryption (`AES-256-GCM`, 96-bit random IV, 128-bit auth tag,
 * bound via AAD to `userId:rawQrSha256`) so plaintext QR strings are never stored at rest in SQL.
 */
class Aes256GcmEnvelopeVault(keyBytes: ByteArray = defaultKeyFromEnvOrEphemeral()) {
  private val secretKey: SecretKey
  private val secureRandom = SecureRandom()

  init {
    require(keyBytes.size == 32) { "AES_256_KEY_MUST_BE_32_BYTES" }
    secretKey = SecretKeySpec(keyBytes.copyOf(), "AES")
  }

  companion object {
    private const val PREFIX = "AES256GCMv1:"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val FALLBACK_PROCESS_KEY: ByteArray by lazy {
      val b = ByteArray(32)
      SecureRandom().nextBytes(b)
      b
    }

    fun defaultKeyFromEnvOrEphemeral(): ByteArray {
      val b64 = System.getenv("BOLIVIA_VAULT_KEK_B64")?.trim().orEmpty()
      if (b64.isNotEmpty()) {
        val decoded = Base64.getDecoder().decode(b64)
        require(decoded.size == 32) { "BOLIVIA_VAULT_KEK_B64_MUST_DECODE_TO_32_BYTES" }
        return decoded
      }
      return FALLBACK_PROCESS_KEY.copyOf()
    }

    fun forJdbcUrl(jdbcUrl: String): Aes256GcmEnvelopeVault {
      val b64 = System.getenv("BOLIVIA_VAULT_KEK_B64")?.trim().orEmpty()
      if (!jdbcUrl.startsWith("jdbc:h2:mem:", ignoreCase = true) && b64.isEmpty()) {
        throw IllegalStateException("MISSING_BOLIVIA_VAULT_KEK_B64_FOR_PERSISTENT_DB")
      }
      return Aes256GcmEnvelopeVault(defaultKeyFromEnvOrEphemeral())
    }
  }

  fun encrypt(plaintext: String, aadContext: String): String {
    val iv = ByteArray(IV_BYTES)
    secureRandom.nextBytes(iv)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
    cipher.updateAAD(aadContext.toByteArray(StandardCharsets.UTF_8))
    val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
    val b64 = Base64.getEncoder()
    return "$PREFIX${b64.encodeToString(iv)}:${b64.encodeToString(ct)}"
  }

  fun decrypt(envelope: String, aadContext: String): String {
    require(envelope.startsWith(PREFIX)) { "UNSUPPORTED_CIPHERTEXT_ENVELOPE" }
    val parts = envelope.removePrefix(PREFIX).split(':', limit = 2)
    require(parts.size == 2) { "MALFORMED_CIPHERTEXT_ENVELOPE" }
    val b64 = Base64.getDecoder()
    val iv = b64.decode(parts[0])
    val ct = b64.decode(parts[1])
    require(iv.size == IV_BYTES) { "INVALID_GCM_IV_LENGTH" }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
    cipher.updateAAD(aadContext.toByteArray(StandardCharsets.UTF_8))
    return String(cipher.doFinal(ct), StandardCharsets.UTF_8)
  }
}

// ============================================================================
// Exposed 0.57 Table Definitions matching `001-bolivia-ai-18-tables.sql` (18 tables)
// ============================================================================

object HardwareSigningKeyTable : Table("bolivia_ai.hardware_signing_key") {
  val keyId = varchar("key_id", 96)
  val userId = varchar("user_id", 64)
  val platform = varchar("platform", 32)
  val publicKeySpki = varchar("public_key_spki", 1024)
  val attestationVerified = bool("attestation_verified")
  val enrolledAt = timestampWithTimeZone("enrolled_at")
  val revokedAt = timestampWithTimeZone("revoked_at").nullable()
  override val primaryKey = PrimaryKey(keyId)
}

object VerifiedMerchantRegistryTable : Table("bolivia_ai.verified_merchant_registry") {
  val merchantId = varchar("merchant_id", 64)
  val version = integer("version")
  val legalName = varchar("legal_name", 160)
  val nit = varchar("nit", 32)
  val codEif = varchar("cod_eif", 32)
  val cuentaDestino = varchar("cuenta_destino", 64)
  val gatewayDelegate = varchar("gateway_delegate", 64).nullable()
  val approvedBy1 = varchar("approved_by_1", 64)
  val approvedBy2 = varchar("approved_by_2", 64)
  val frozen = bool("frozen")
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(merchantId, version)
}

object QrVaultItemTable : Table("bolivia_ai.qr_vault_item") {
  val id = varchar("id", 64)
  val userId = varchar("user_id", 64)
  val rawQrSha256 = varchar("raw_qr_sha256", 64)
  val encryptedRawQr = varchar("encrypted_raw_qr", 4096)
  val qrKind = varchar("qr_kind", 40)
  val usoUnico = bool("uso_unico")
  val state = varchar("state", 32)
  val idQrProvider = varchar("id_qr_provider", 96).nullable()
  val codigoLectura = varchar("codigo_lectura", 256).nullable()
  val importeMinor = long("importe_minor").nullable()
  val codMoneda = varchar("cod_moneda", 8).nullable()
  val glosa = varchar("glosa", 256).nullable()
  val codEif = varchar("cod_eif", 32).nullable()
  val cuentaDestinoMasked = varchar("cuenta_destino_masked", 64).nullable()
  val cuentaDestinoHash = varchar("cuenta_destino_hash", 64).nullable()
  val titularDestino = varchar("titular_destino", 160).nullable()
  val ciDestinatario = varchar("ci_destinatario", 32).nullable()
  val antiQuishLevel = varchar("anti_quish_level", 40)
  val antiQuishReason = varchar("anti_quish_reason", 512)
  val sourceHint = varchar("source_hint", 64)
  val userNote = varchar("user_note", 256)
  val expiresAt = timestampWithTimeZone("expires_at").nullable()
  val plannerCommitmentId = varchar("planner_commitment_id", 64).nullable()
  val createdAt = timestampWithTimeZone("created_at")
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(id)
}

object DynamicLinkingChallengeTable : Table("bolivia_ai.dynamic_linking_challenge") {
  val challengeId = varchar("challenge_id", 64)
  val userId = varchar("user_id", 64)
  val vaultItemId = varchar("vault_item_id", 64)
  val deviceKeyId = varchar("device_key_id", 96)
  val canonicalJson = varchar("canonical_json", 2048)
  val digestSha256 = varchar("digest_sha256", 64)
  val serverNonce = varchar("server_nonce", 96)
  val expiresAt = timestampWithTimeZone("expires_at")
  val signatureVerified = bool("signature_verified")
  val consumedAt = timestampWithTimeZone("consumed_at").nullable()
  override val primaryKey = PrimaryKey(challengeId)
}

object QrPaymentExecutionLogTable : Table("bolivia_ai.qr_payment_execution_log") {
  val executionId = varchar("execution_id", 64)
  val userId = varchar("user_id", 64)
  val vaultItemId = varchar("vault_item_id", 64)
  val codTransComercio = varchar("cod_trans_comercio", 96)
  val codigoLecturaHash = varchar("codigo_lectura_hash", 64)
  val idTransEif = varchar("id_trans_eif", 96).nullable()
  val idTransQrc = varchar("id_trans_qrc", 96).nullable()
  val railStage = varchar("rail_stage", 40)
  val status = varchar("status", 32)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(executionId)
}

object SiatInvoiceDocumentTable : Table("bolivia_ai.siat_invoice_document") {
  val id = varchar("id", 64)
  val userId = varchar("user_id", 64)
  val nitEmisor = varchar("nit_emisor", 32)
  val cuf = varchar("cuf", 128)
  val numeroFactura = varchar("numero_factura", 32)
  val docKind = varchar("doc_kind", 32)
  val issuedDate = date("issued_date")
  val totalMinor = long("total_minor")
  val rcIvaBaseMinor = long("rc_iva_base_minor")
  val credit13Minor = long("credit_13_minor")
  val fiscalState = varchar("fiscal_state", 32)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(id)
}

object SiatLedgerReconciliationLinkTable : Table("bolivia_ai.siat_ledger_reconciliation_link") {
  val id = varchar("id", 64)
  val userId = varchar("user_id", 64)
  val invoiceId = varchar("invoice_id", 64)
  val plannerTxId = varchar("planner_tx_id", 64)
  val allocatedMinor = long("allocated_minor")
  val linkKind = varchar("link_kind", 32)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(id)
}

object SavedBillerReferenceTable : Table("bolivia_ai.saved_biller_reference") {
  val id = varchar("id", 64)
  val userId = varchar("user_id", 64)
  val ecosystemKey = varchar("ecosystem_key", 40)
  val referenceMasked = varchar("reference_masked", 64)
  val alias = varchar("alias", 96)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(id)
}

object DirectExpenseCollectionTable : Table("bolivia_ai.direct_expense_collection") {
  val id = varchar("id", 64)
  val adminUserId = varchar("admin_user_id", 64)
  val kind = varchar("kind", 32)
  val beneficiaryMerchantId = varchar("beneficiary_merchant_id", 64)
  val periodKey = varchar("period_key", 32)
  val status = varchar("status", 32)
  val createdAt = timestampWithTimeZone("created_at")
  override val primaryKey = PrimaryKey(id)
}

object DirectExpenseUnitRequestTable : Table("bolivia_ai.direct_expense_unit_request") {
  val id = varchar("id", 64)
  val collectionId = varchar("collection_id", 64)
  val opaqueUnitCode = varchar("opaque_unit_code", 48)
  val amountMinor = long("amount_minor")
  val providerQrId = varchar("provider_qr_id", 96).nullable()
  val state = varchar("state", 32)
  val reconciledTxRef = varchar("reconciled_tx_ref", 96).nullable()
  override val primaryKey = PrimaryKey(id)
}

object PasanakuCalendarNotebookTable : Table("bolivia_ai.pasanaku_calendar_notebook") {
  val id = varchar("id", 64)
  val creatorUserId = varchar("creator_user_id", 64)
  val groupAlias = varchar("group_alias", 96)
  val turnScheduleJson = varchar("turn_schedule_json", 2048)
  val disclaimerAcceptedAt = timestampWithTimeZone("disclaimer_accepted_at")
  override val primaryKey = PrimaryKey(id)
}

object MerchantAnalyticalTagTable : Table("bolivia_ai.merchant_analytical_tag") {
  val plannerTxId = varchar("planner_tx_id", 64)
  val userId = varchar("user_id", 64)
  val viewScope = varchar("view_scope", 32)
  val dailyCloseBatchId = varchar("daily_close_batch_id", 64).nullable()
  override val primaryKey = PrimaryKey(userId, plannerTxId)
}

object AssistedCartOrderEvidenceTable : Table("bolivia_ai.assisted_cart_order_evidence") {
  val id = varchar("id", 64)
  val userId = varchar("user_id", 64)
  val merchantId = varchar("merchant_id", 64)
  val orderRef = varchar("order_ref", 96)
  val itemsSnapshotJson = varchar("items_snapshot_json", 2048)
  val shippingMinor = long("shipping_minor")
  val totalMinor = long("total_minor")
  val resolvedIdQr = varchar("resolved_id_qr", 96).nullable()
  val confirmationHash = varchar("confirmation_hash", 64)
  val status = varchar("status", 32)
  override val primaryKey = PrimaryKey(id)
}

object PublicTariffCatalogTable : Table("bolivia_ai.public_tariff_catalog") {
  val id = varchar("id", 64)
  val sector = varchar("sector", 32)
  val provider = varchar("provider", 64)
  val city = varchar("city", 64)
  val planName = varchar("plan_name", 128)
  val monthlyMinor = long("monthly_minor")
  val detailsJson = varchar("details_json", 1024)
  val sourceUrl = varchar("source_url", 256)
  val verifiedAt = timestampWithTimeZone("verified_at")
  override val primaryKey = PrimaryKey(id)
}

object InformativeCardRadarTable : Table("bolivia_ai.informative_card_radar") {
  val id = varchar("id", 64)
  val bankCode = varchar("bank_code", 32)
  val foreignCapUsdMinor = long("foreign_cap_usd_minor")
  val periodDays = integer("period_days")
  val commissionBps = integer("commission_bps")
  val publicPerksSummary = varchar("public_perks_summary", 512)
  val asfiTariffDate = date("asfi_tariff_date")
  override val primaryKey = PrimaryKey(id)
}

object CoarseZoneAggregateInternalTable : Table("bolivia_ai.coarse_zone_aggregate_internal") {
  val zoneCode = varchar("zone_code", 32)
  val periodMonth = varchar("period_month", 16)
  val nonSensitiveCategory = varchar("non_sensitive_category", 48)
  val distinctUsers = integer("distinct_users")
  val distinctMerchants = integer("distinct_merchants")
  val medianMinor = long("median_minor")
  override val primaryKey = PrimaryKey(zoneCode, periodMonth, nonSensitiveCategory)
}

object GranularBoliviaConsentTable : Table("bolivia_ai.granular_bolivia_consent") {
  val userId = varchar("user_id", 64)
  val purpose = varchar("purpose", 48)
  val granted = bool("granted")
  val policyVersion = varchar("policy_version", 32)
  val updatedAt = timestampWithTimeZone("updated_at")
  override val primaryKey = PrimaryKey(userId, purpose)
}

object NubefinDistillationOutboxTable : Table("bolivia_ai.nubefin_distillation_outbox") {
  val traceId = varchar("trace_id", 64)
  val provenance = varchar("provenance", 40)
  val sanitizedPrompt = varchar("sanitized_prompt", 1024)
  val structuredTargetJson = varchar("structured_target_json", 2048)
  val exportedAt = timestampWithTimeZone("exported_at").nullable()
  val ownerHmac = varchar("owner_hmac", 64).nullable()
  override val primaryKey = PrimaryKey(traceId)
}

data class SqlTableRowCounts(
    val qrVaultItems: Long,
    val siatDocuments: Long,
    val siatLinks: Long,
    val directCollections: Long,
    val pasanakuNotebooks: Long,
    val merchantTags: Long,
    val hardwareKeys: Long,
    val verifiedMerchants: Long,
    val nubefinOutbox: Long,
)

/**
 * Real HikariCP + Exposed 0.57 SQL Repository over the `18` `bolivia_ai.*` tables (`Ola Cierre-1`).
 */
class BoliviaExposedSqlRepository(
    jdbcUrl: String,
    dbUser: String = System.getenv("BOLIVIA_DB_USER") ?: "sa",
    dbPass: String = System.getenv("BOLIVIA_DB_PASS") ?: "",
) : AutoCloseable {

  private val dataSource: HikariDataSource =
      HikariDataSource(
          HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            this.username = dbUser
            this.password = dbPass
            this.maximumPoolSize = 8
            this.isAutoCommit = false
          })

  val db: Database = Database.connect(dataSource)

  private fun nowUtc(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)

  fun upsertHardwareKey(
      keyId: String,
      userId: String,
      platform: String,
      spki: String,
      attested: Boolean,
      enrolledEpochMs: Long,
      allowSameSpkiOwnerRebind: Boolean = false,
  ) {
    require(keyId.length in 1..96 && spki.length in 1..1024) { "INVALID_KEY_METADATA_LENGTH" }
    transaction(db) {
      val existingRow =
          HardwareSigningKeyTable.selectAll()
              .where { HardwareSigningKeyTable.keyId eq keyId }
              .firstOrNull()
      val existingOwner = existingRow?.get(HardwareSigningKeyTable.userId)
      val existingSpki = existingRow?.get(HardwareSigningKeyTable.publicKeySpki)
      if (existingOwner != null && existingOwner != userId) {
        if (!allowSameSpkiOwnerRebind || existingSpki != spki) {
          throw IllegalArgumentException("KEY_ID_OWNERSHIP_CONFLICT")
        }
      }
      HardwareSigningKeyTable.upsert {
        it[HardwareSigningKeyTable.keyId] = keyId
        it[HardwareSigningKeyTable.userId] = userId.take(64)
        it[HardwareSigningKeyTable.platform] = platform.take(32)
        it[HardwareSigningKeyTable.publicKeySpki] = spki
        it[HardwareSigningKeyTable.attestationVerified] = attested
        it[HardwareSigningKeyTable.enrolledAt] =
            OffsetDateTime.ofInstant(Instant.ofEpochMilli(enrolledEpochMs), ZoneOffset.UTC)
      }
    }
  }

  fun loadHardwareKeysByPlatform(platformFilter: String): List<Triple<String, String, String>> =
      transaction(db) {
        HardwareSigningKeyTable.selectAll()
            .where { HardwareSigningKeyTable.platform eq platformFilter.take(32) }
            .map {
              Triple(
                  it[HardwareSigningKeyTable.userId],
                  it[HardwareSigningKeyTable.keyId],
                  it[HardwareSigningKeyTable.publicKeySpki],
              )
            }
      }

  fun upsertVerifiedMerchant(m: com.zensy.bolivia.ports.VerifiedMerchantEntry) {
    transaction(db) {
      VerifiedMerchantRegistryTable.upsert {
        it[merchantId] = m.merchantId.take(64)
        it[version] = m.version
        it[legalName] = m.legalName.take(160)
        it[nit] = m.nit.take(32)
        it[codEif] = m.codEIF.take(32)
        it[cuentaDestino] = m.cuentaDestino.take(64)
        it[gatewayDelegate] = m.gatewayDelegate?.take(64)
        it[approvedBy1] = m.approvedBy1.take(64)
        it[approvedBy2] = m.approvedBy2.take(64)
        it[frozen] = m.frozen
        it[createdAt] = nowUtc()
      }
    }
  }

  fun upsertVaultQrItem(
      item: com.zensy.bolivia.ports.VaultQrItem,
      cuentaDestinoHashHex: String? = null,
  ) {
    require(item.encryptedRawQr.length <= 4096) { "ENCRYPTED_QR_EXCEEDS_COLUMN_LIMIT" }
    transaction(db) {
      val cobro = item.decryptedCobro
      val exp =
          cobro?.fechaVencimientoIso?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
      QrVaultItemTable.upsert {
        it[id] = item.id.take(64)
        it[userId] = item.userId.take(64)
        it[rawQrSha256] = item.rawQrSha256.take(64)
        it[encryptedRawQr] = item.encryptedRawQr
        it[qrKind] = item.qrKind.name.take(40)
        it[usoUnico] = item.usoUnico
        it[state] = item.state.name.take(32)
        it[idQrProvider] = cobro?.idQR?.take(96)
        it[codigoLectura] = cobro?.codigoLectura?.take(256)
        it[importeMinor] = cobro?.importeMinor
        it[codMoneda] = cobro?.codMoneda?.name?.take(8)
        it[glosa] = cobro?.glosa?.take(256)
        it[codEif] = cobro?.codEIF?.take(32)
        it[cuentaDestinoMasked] = cobro?.cuentaDestinoMasked?.take(64)
        it[cuentaDestinoHash] = cuentaDestinoHashHex?.take(64)
        it[titularDestino] = cobro?.titularDestino?.take(160)
        it[ciDestinatario] = cobro?.ciDestinatario?.take(32)
        it[antiQuishLevel] = item.antiQuishLevel.name.take(40)
        it[antiQuishReason] = item.antiQuishReason.take(512)
        it[sourceHint] = item.sourceHint.take(64)
        it[userNote] = item.userNote.take(256)
        it[expiresAt] = exp
        it[plannerCommitmentId] = item.plannerCommitmentId?.take(64)
        it[createdAt] = nowUtc()
        it[updatedAt] = nowUtc()
      }
    }
  }

  fun loadEncryptedRawQrById(userId: String, vaultItemId: String): String? =
      transaction(db) {
        QrVaultItemTable.selectAll()
            .where { (QrVaultItemTable.id eq vaultItemId) and (QrVaultItemTable.userId eq userId) }
            .firstOrNull()
            ?.get(QrVaultItemTable.encryptedRawQr)
      }

  fun recordDynamicLinkingChallenge(
      ch: com.zensy.bolivia.ports.DynamicLinkingChallenge,
      deviceKeyIdVal: String,
  ) {
    transaction(db) {
      DynamicLinkingChallengeTable.upsert {
        it[challengeId] = ch.challengeId.take(64)
        it[userId] = ch.userId.take(64)
        it[vaultItemId] = ch.vaultItemId.take(64)
        it[deviceKeyId] = deviceKeyIdVal.take(96)
        it[canonicalJson] = ch.canonicalJson.take(2048)
        it[digestSha256] = ch.digestSha256Hex.take(64)
        it[serverNonce] = ch.payload.serverNonce.take(96)
        it[expiresAt] =
            OffsetDateTime.ofInstant(Instant.ofEpochMilli(ch.payload.expiresAtMs), ZoneOffset.UTC)
        it[signatureVerified] = false
        it[consumedAt] = null
      }
    }
  }

  fun loadRehydratedVaultItems(
      userIdVal: String,
      cryptoVault: Aes256GcmEnvelopeVault,
  ): List<Pair<com.zensy.bolivia.ports.VaultQrItem, String?>> =
      transaction(db) {
        QrVaultItemTable.selectAll()
            .where { QrVaultItemTable.userId eq userIdVal }
            .map { row ->
              val vid = row[QrVaultItemTable.id]
              val sha = row[QrVaultItemTable.rawQrSha256]
              val enc = row[QrVaultItemTable.encryptedRawQr]
              val rawPlain = runCatching { cryptoVault.decrypt(enc, "$userIdVal:$sha") }.getOrNull()
              val cobro =
                  row[QrVaultItemTable.idQrProvider]?.let { idQr ->
                    com.zensy.bolivia.ports.ProviderDecryptedQrCobro(
                        idQR = idQr,
                        codMoneda =
                            runCatching {
                                  com.zensy.bolivia.ports.CurrencyCode.valueOf(
                                      row[QrVaultItemTable.codMoneda] ?: "BOB")
                                }
                                .getOrDefault(com.zensy.bolivia.ports.CurrencyCode.BOB),
                        importeMinor = row[QrVaultItemTable.importeMinor] ?: 0L,
                        glosa = row[QrVaultItemTable.glosa].orEmpty(),
                        codEIF = row[QrVaultItemTable.codEif].orEmpty(),
                        cuentaDestino = row[QrVaultItemTable.cuentaDestinoMasked].orEmpty(),
                        cuentaDestinoMasked = row[QrVaultItemTable.cuentaDestinoMasked].orEmpty(),
                        titularDestino = row[QrVaultItemTable.titularDestino].orEmpty(),
                        ciDestinatario = row[QrVaultItemTable.ciDestinatario].orEmpty(),
                        fechaVencimientoIso =
                            row[QrVaultItemTable.expiresAt]?.toString()
                                ?: "2026-12-31T23:59:59-04:00",
                        usoUnico = row[QrVaultItemTable.usoUnico],
                        codigoLectura = row[QrVaultItemTable.codigoLectura].orEmpty(),
                    )
                  }
              com.zensy.bolivia.ports.VaultQrItem(
                  id = vid,
                  userId = userIdVal,
                  rawQrSha256 = sha,
                  encryptedRawQr = enc,
                  qrKind =
                      runCatching {
                            com.zensy.bolivia.ports.QrKind.valueOf(row[QrVaultItemTable.qrKind])
                          }
                          .getOrDefault(com.zensy.bolivia.ports.QrKind.BCB_ENCRYPTED_QR),
                  usoUnico = row[QrVaultItemTable.usoUnico],
                  state =
                      runCatching {
                            com.zensy.bolivia.ports.VaultState.valueOf(row[QrVaultItemTable.state])
                          }
                          .getOrDefault(com.zensy.bolivia.ports.VaultState.PENDIENTE),
                  antiQuishLevel =
                      runCatching {
                            com.zensy.bolivia.ports.AntiQuishingLevel.valueOf(
                                row[QrVaultItemTable.antiQuishLevel])
                          }
                          .getOrDefault(
                              com.zensy.bolivia.ports.AntiQuishingLevel.NEW_RECIPIENT_REVIEW),
                  antiQuishReason = row[QrVaultItemTable.antiQuishReason],
                  decryptedCobro = cobro,
                  sourceHint = row[QrVaultItemTable.sourceHint],
                  userNote = row[QrVaultItemTable.userNote],
                  plannerCommitmentId = row[QrVaultItemTable.plannerCommitmentId],
              ) to rawPlain
            }
      }

  fun hasPersistedVaultForUser(userIdVal: String): Boolean =
      transaction(db) {
        QrVaultItemTable.selectAll().where { QrVaultItemTable.userId eq userIdVal }.limit(1).any()
      }

  fun loadPersistedExecutionTxCodes(userIdVal: String): Map<String, String> =
      transaction(db) {
        QrPaymentExecutionLogTable.selectAll()
            .where { QrPaymentExecutionLogTable.userId eq userIdVal }
            .associate {
              it[QrPaymentExecutionLogTable.vaultItemId] to
                  it[QrPaymentExecutionLogTable.codTransComercio]
            }
      }

  fun markChallengeConsumed(userIdVal: String, challengeIdVal: String) {
    transaction(db) {
      val existing =
          DynamicLinkingChallengeTable.selectAll()
              .where {
                (DynamicLinkingChallengeTable.challengeId eq challengeIdVal) and
                    (DynamicLinkingChallengeTable.userId eq userIdVal)
              }
              .firstOrNull()
      if (existing != null && existing[DynamicLinkingChallengeTable.consumedAt] == null) {
        DynamicLinkingChallengeTable.upsert {
          it[challengeId] = existing[challengeId]
          it[userId] = existing[userId]
          it[vaultItemId] = existing[vaultItemId]
          it[deviceKeyId] = existing[deviceKeyId]
          it[canonicalJson] = existing[canonicalJson]
          it[digestSha256] = existing[digestSha256]
          it[serverNonce] = existing[serverNonce]
          it[expiresAt] = existing[expiresAt]
          it[signatureVerified] = true
          it[consumedAt] = nowUtc()
        }
      }
    }
  }

  fun recordPaymentExecution(
      executionIdVal: String,
      userIdVal: String,
      vaultItemIdVal: String,
      codTrans: String,
      lecturaHash: String,
      idEif: String?,
      idQrc: String?,
      stage: String,
      statusVal: String,
  ) {
    transaction(db) {
      QrPaymentExecutionLogTable.upsert {
        it[executionId] = executionIdVal.take(64)
        it[userId] = userIdVal.take(64)
        it[vaultItemId] = vaultItemIdVal.take(64)
        it[codTransComercio] = codTrans.take(96)
        it[codigoLecturaHash] = lecturaHash.take(64)
        it[idTransEif] = idEif?.take(96)
        it[idTransQrc] = idQrc?.take(96)
        it[railStage] = stage.take(40)
        it[status] = statusVal.take(32)
        it[createdAt] = nowUtc()
      }
    }
  }

  fun upsertSiatInvoice(inv: com.zensy.bolivia.ports.SiatInvoiceRecord) {
    transaction(db) {
      val parsedDate =
          runCatching { LocalDate.parse(inv.issuedDateIso.take(10)) }
              .getOrDefault(LocalDate.of(2026, 11, 26))
      SiatInvoiceDocumentTable.upsert {
        it[id] = inv.id.take(64)
        it[userId] = inv.userId.take(64)
        it[nitEmisor] = inv.nitEmisor.take(32)
        it[cuf] = inv.cuf.take(128)
        it[numeroFactura] = inv.numeroFactura.take(32)
        it[docKind] = inv.docKind.take(32)
        it[issuedDate] = parsedDate
        it[totalMinor] = inv.totalMinor
        it[rcIvaBaseMinor] = inv.rcIvaBaseMinor
        it[credit13Minor] = inv.credit13Minor
        it[fiscalState] = inv.fiscalState.take(32)
        it[createdAt] = nowUtc()
      }
    }
  }

  fun insertSiatReconciliationLink(
      linkId: String,
      userIdVal: String,
      invoiceIdVal: String,
      plannerTxIdVal: String,
      allocatedMinorVal: Long,
      linkKindVal: String,
  ) {
    transaction(db) {
      SiatLedgerReconciliationLinkTable.upsert {
        it[id] = linkId.take(64)
        it[userId] = userIdVal.take(64)
        it[invoiceId] = invoiceIdVal.take(64)
        it[plannerTxId] = plannerTxIdVal.take(64)
        it[allocatedMinor] = allocatedMinorVal
        it[linkKind] = linkKindVal.take(32)
        it[createdAt] = nowUtc()
      }
    }
  }

  fun upsertSavedBillerReference(
      idVal: String,
      userIdVal: String,
      eco: String,
      refMasked: String,
      aliasVal: String
  ) {
    transaction(db) {
      SavedBillerReferenceTable.upsert {
        it[id] = idVal.take(64)
        it[userId] = userIdVal.take(64)
        it[ecosystemKey] = eco.take(40)
        it[referenceMasked] = refMasked.take(64)
        it[alias] = aliasVal.take(96)
        it[createdAt] = nowUtc()
      }
    }
  }

  fun upsertDirectCollection(col: com.zensy.bolivia.biller.DirectBeneficiaryCollection) {
    transaction(db) {
      DirectExpenseCollectionTable.upsert {
        it[id] = col.collectionId.take(64)
        it[adminUserId] = col.adminUserId.take(64)
        it[kind] = col.kind.name.take(32)
        it[beneficiaryMerchantId] = col.beneficiaryMerchantId.take(64)
        it[periodKey] = col.periodKey.take(32)
        it[status] = "ACTIVE"
        it[createdAt] = nowUtc()
      }
      for (slot in col.slots) {
        DirectExpenseUnitRequestTable.upsert {
          it[id] = slot.slotId.take(64)
          it[collectionId] = col.collectionId.take(64)
          it[opaqueUnitCode] = slot.opaqueUnitCode.take(48)
          it[amountMinor] = slot.expectedMinor
          it[providerQrId] = slot.providerQrReference.take(96)
          it[state] = slot.state.name.take(32)
          it[reconciledTxRef] = slot.appliedProviderTxIds.lastOrNull()?.take(96)
        }
      }
    }
  }

  fun upsertPasanakuNotebook(
      nb: com.zensy.bolivia.biller.ZeroCustodyPasanakuNotebook,
      turnsJson: String
  ) {
    transaction(db) {
      PasanakuCalendarNotebookTable.upsert {
        it[id] = nb.notebookId.take(64)
        it[creatorUserId] = nb.creatorUserId.take(64)
        it[groupAlias] = nb.groupAlias.take(96)
        it[turnScheduleJson] = turnsJson.take(2048)
        it[disclaimerAcceptedAt] = nowUtc()
      }
    }
  }

  fun upsertMerchantAnalyticalTag(
      userIdVal: String,
      txId: String,
      scope: String,
      batchId: String? = null
  ) {
    transaction(db) {
      MerchantAnalyticalTagTable.upsert {
        it[plannerTxId] = txId.take(64)
        it[userId] = userIdVal.take(64)
        it[viewScope] = scope.take(32)
        it[dailyCloseBatchId] = batchId?.take(64)
      }
    }
  }

  fun upsertAssistedCartEvidence(
      idVal: String,
      userIdVal: String,
      merchantIdVal: String,
      orderRefVal: String,
      itemsJson: String,
      shippingMinorVal: Long,
      totalMinorVal: Long,
      resolvedQrId: String?,
      confirmHash: String,
      statusVal: String,
  ) {
    transaction(db) {
      AssistedCartOrderEvidenceTable.upsert {
        it[id] = idVal.take(64)
        it[userId] = userIdVal.take(64)
        it[merchantId] = merchantIdVal.take(64)
        it[orderRef] = orderRefVal.take(96)
        it[itemsSnapshotJson] = itemsJson.take(2048)
        it[shippingMinor] = shippingMinorVal
        it[totalMinor] = totalMinorVal
        it[resolvedIdQr] = resolvedQrId?.take(96)
        it[confirmationHash] = confirmHash.take(64)
        it[status] = statusVal.take(32)
      }
    }
  }

  fun seedPublicTariffsAndCardRadar(
      telcos: List<com.zensy.bolivia.comparator.PublicTelcoPlanOption>,
      cards: List<com.zensy.bolivia.comparator.InformativeBankCardRadarEntry>,
  ) {
    transaction(db) {
      for (t in telcos) {
        PublicTariffCatalogTable.upsert {
          it[id] = t.planId.take(64)
          it[sector] = "TELCO"
          it[provider] = t.operatorName.take(64)
          it[city] = "NACIONAL"
          it[planName] = t.planName.take(128)
          it[monthlyMinor] = t.monthlyFeeMinor
          it[detailsJson] =
              """{"speedMbps":${t.speedMbps},"installMinor":${t.installationFeeMinor}}"""
          it[sourceUrl] = t.officialSourceUrl.take(256)
          it[verifiedAt] = nowUtc()
        }
      }
      for ((idx, c) in cards.withIndex()) {
        InformativeCardRadarTable.upsert {
          it[id] = "card_${c.bankCode}_$idx".take(64)
          it[bankCode] = c.bankCode.take(32)
          it[foreignCapUsdMinor] = c.foreignUsdMonthlyCapMinor
          it[periodDays] = 30
          it[commissionBps] = c.foreignCommissionBps
          it[publicPerksSummary] = c.publicHighlightEs.take(512)
          it[asfiTariffDate] =
              runCatching { LocalDate.parse(c.verifiedTariffDateIso.take(10)) }
                  .getOrDefault(LocalDate.of(2026, 11, 1))
        }
      }
    }
  }

  fun upsertCoarseZoneAggregate(input: com.zensy.bolivia.mlops.CoarseZoneAggregateInput) {
    transaction(db) {
      CoarseZoneAggregateInternalTable.upsert {
        it[zoneCode] = input.zoneMacroCode.take(32)
        it[periodMonth] = input.periodMonth.take(16)
        it[nonSensitiveCategory] = input.category.name.take(48)
        it[distinctUsers] = input.distinctUsers
        it[distinctMerchants] = input.distinctMerchants
        it[medianMinor] = input.medianSpendMinor
      }
    }
  }

  fun upsertGranularConsent(
      userIdVal: String,
      purposeVal: String,
      grantedVal: Boolean,
      version: String = "v1.1"
  ) {
    transaction(db) {
      GranularBoliviaConsentTable.upsert {
        it[userId] = userIdVal.take(64)
        it[purpose] = purposeVal.take(48)
        it[granted] = grantedVal
        it[policyVersion] = version.take(32)
        it[updatedAt] = nowUtc()
      }
    }
  }

  fun isConsentGranted(userIdVal: String, purposeVal: String): Boolean =
      transaction(db) {
        GranularBoliviaConsentTable.selectAll()
            .where {
              (GranularBoliviaConsentTable.userId eq userIdVal) and
                  (GranularBoliviaConsentTable.purpose eq purposeVal)
            }
            .firstOrNull()
            ?.get(GranularBoliviaConsentTable.granted) ?: false
      }

  fun insertNubefinOutboxTrace(
      trace: com.zensy.bolivia.mlops.NubefinTokenizedTrace,
      ownerHmacVal: String? = null,
  ) {
    transaction(db) {
      NubefinDistillationOutboxTable.upsert {
        it[traceId] = trace.traceId.take(64)
        it[provenance] = trace.provenance.name.take(40)
        it[sanitizedPrompt] = trace.sanitizedPromptWithTokens.take(1024)
        it[structuredTargetJson] = trace.structuredTargetWithTokens.take(2048)
        it[exportedAt] = nowUtc()
        it[ownerHmac] = ownerHmacVal?.take(64)
      }
    }
  }

  fun purgeConsentedTracesFromOutbox(ownerHmacVal: String? = null) {
    transaction(db) {
      if (ownerHmacVal != null) {
        NubefinDistillationOutboxTable.deleteWhere {
          (NubefinDistillationOutboxTable.provenance eq
              com.zensy.bolivia.mlops.DistillationProvenance.CONSENTED_USER_ANONYMIZED.name) and
              (NubefinDistillationOutboxTable.ownerHmac eq ownerHmacVal)
        }
      } else {
        NubefinDistillationOutboxTable.deleteWhere {
          NubefinDistillationOutboxTable.provenance eq
              com.zensy.bolivia.mlops.DistillationProvenance.CONSENTED_USER_ANONYMIZED.name
        }
      }
    }
  }

  fun purgeUserState(userIdVal: String) {
    transaction(db) {
      DynamicLinkingChallengeTable.deleteWhere { DynamicLinkingChallengeTable.userId eq userIdVal }
      QrPaymentExecutionLogTable.deleteWhere { QrPaymentExecutionLogTable.userId eq userIdVal }
      SiatLedgerReconciliationLinkTable.deleteWhere {
        SiatLedgerReconciliationLinkTable.userId eq userIdVal
      }
      val colIds =
          DirectExpenseCollectionTable.selectAll()
              .where { DirectExpenseCollectionTable.adminUserId eq userIdVal }
              .map { it[DirectExpenseCollectionTable.id] }
      for (cid in colIds) {
        DirectExpenseUnitRequestTable.deleteWhere {
          DirectExpenseUnitRequestTable.collectionId eq cid
        }
      }
      DirectExpenseCollectionTable.deleteWhere {
        DirectExpenseCollectionTable.adminUserId eq userIdVal
      }
      SavedBillerReferenceTable.deleteWhere { SavedBillerReferenceTable.userId eq userIdVal }
      AssistedCartOrderEvidenceTable.deleteWhere {
        AssistedCartOrderEvidenceTable.userId eq userIdVal
      }
      QrVaultItemTable.deleteWhere { QrVaultItemTable.userId eq userIdVal }
      SiatInvoiceDocumentTable.deleteWhere { SiatInvoiceDocumentTable.userId eq userIdVal }
      PasanakuCalendarNotebookTable.deleteWhere {
        PasanakuCalendarNotebookTable.creatorUserId eq userIdVal
      }
      MerchantAnalyticalTagTable.deleteWhere { MerchantAnalyticalTagTable.userId eq userIdVal }
      GranularBoliviaConsentTable.deleteWhere { GranularBoliviaConsentTable.userId eq userIdVal }
      HardwareSigningKeyTable.deleteWhere { HardwareSigningKeyTable.userId eq userIdVal }
    }
  }

  fun countPersistedRowsForUser(userIdVal: String): SqlTableRowCounts =
      transaction(db) {
        SqlTableRowCounts(
            qrVaultItems =
                QrVaultItemTable.selectAll().where { QrVaultItemTable.userId eq userIdVal }.count(),
            siatDocuments =
                SiatInvoiceDocumentTable.selectAll()
                    .where { SiatInvoiceDocumentTable.userId eq userIdVal }
                    .count(),
            siatLinks =
                SiatLedgerReconciliationLinkTable.selectAll()
                    .where { SiatLedgerReconciliationLinkTable.userId eq userIdVal }
                    .count(),
            directCollections =
                DirectExpenseCollectionTable.selectAll()
                    .where { DirectExpenseCollectionTable.adminUserId eq userIdVal }
                    .count(),
            pasanakuNotebooks =
                PasanakuCalendarNotebookTable.selectAll()
                    .where { PasanakuCalendarNotebookTable.creatorUserId eq userIdVal }
                    .count(),
            merchantTags =
                MerchantAnalyticalTagTable.selectAll()
                    .where { MerchantAnalyticalTagTable.userId eq userIdVal }
                    .count(),
            hardwareKeys =
                HardwareSigningKeyTable.selectAll()
                    .where { HardwareSigningKeyTable.userId eq userIdVal }
                    .count(),
            verifiedMerchants = VerifiedMerchantRegistryTable.selectAll().count(),
            nubefinOutbox = NubefinDistillationOutboxTable.selectAll().count(),
        )
      }

  override fun close() {
    dataSource.close()
  }
}
