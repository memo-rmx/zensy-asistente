package com.zensy.bolivia.biller

import com.zensy.bolivia.ports.AntiQuishingLevel
import com.zensy.bolivia.ports.BillerEcosystem
import com.zensy.bolivia.ports.GroupCollectionKind
import com.zensy.bolivia.ports.LedgerEnvelopeScope
import com.zensy.bolivia.ports.QrKind
import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.UnitConciliationState
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultQrItem
import com.zensy.bolivia.ports.VaultState
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class BillerGroupPasanakuAndGremialEngineTest {

  private val engine = BillerGroupPasanakuAndGremialEngine()
  private val json = Json { encodeDefaults = true }

  private val condoMerchant =
      VerifiedMerchantEntry(
          merchantId = "condominio_equipetrol",
          version = 1,
          legalName = "CONDOMINIO TORRE EQUIPETROL",
          nit = "309944021",
          codEIF = "OPEN_BCB",
          cuentaDestino = "8800112233",
          approvedBy1 = "ops_1",
          approvedBy2 = "ops_2",
      )

  private val schoolMerchant =
      VerifiedMerchantEntry(
          merchantId = "colegio_san_calixto",
          version = 1,
          legalName = "UNIDAD EDUCATIVA SAN CALIXTO",
          nit = "1020998811",
          codEIF = "OPEN_BCB",
          cuentaDestino = "8800554433",
          approvedBy1 = "ops_1",
          approvedBy2 = "ops_2",
      )

  @Test
  fun `enforces 0 Zensy custody, SB-15 minor-PII rejection on school QRs, exception tray, RUAT-SOAT reminders, and Ley 393 pasanaku rules`() {
    val uid = UserId("admin_1")

    // 1. RUAT & UNIVida SOAT are strictly reminder-only (`directPaymentSupported = false`)
    engine
        .lookupServiceDebtOrReminder(BillerEcosystem.RUAT_REMINDER_ONLY, "RUAT", "1234ABC")
        .directPaymentSupported shouldBe false
    engine
        .lookupServiceDebtOrReminder(BillerEcosystem.UNIVIDA_SOAT_REMINDER_ONLY, "SOAT", "5566XYZ")
        .directPaymentSupported shouldBe false
    engine
        .lookupServiceDebtOrReminder(BillerEcosystem.LIBELULA_TODOTIX, "EXPENSA", "DPTO-4B")
        .directPaymentSupported shouldBe true
    engine
        .lookupServiceDebtOrReminder(BillerEcosystem.SINTESIS_PAGOSNET, "CRE", "889911")
        .amountMinor shouldBe 21_400L
    engine
        .lookupServiceDebtOrReminder(BillerEcosystem.PAGOFACIL, "TIGO", "70011223")
        .directPaymentSupported shouldBe true

    // 2. School Fee collection rejects child names, all-digit CIs (`ALU-9876543`), all-letter names
    // (`ALU-JUANPEREZ`)
    //    and concatenated `ALU-HIJOJUAN1` (`Claude P1-5` + `Codex BO-06`), while accepting
    // server-generated opaque tokens!
    for (badSchoolCode in
        listOf(
            "MATEO PEREZ 3RO PRIMARIA",
            "NIÑO-1234",
            "ALU-9876543",
            "ALU-JUANPEREZ",
            "ALU-HIJO12")) {
      val ex =
          shouldThrow<IllegalArgumentException> {
            engine.createDirectCollection(
                uid,
                GroupCollectionKind.SCHOOL_FEE_OPAQUE,
                "2026-11",
                schoolMerchant,
                listOf(badSchoolCode),
                45_000L,
            )
          }
      // Error message MUST NOT echo the rejected PII string (`Claude P1-5`)
      (ex.message?.contains(badSchoolCode) == true) shouldBe false
    }
    val serverOpaqueCodes = BillerGroupPasanakuAndGremialEngine.generateServerOpaqueSchoolCodes(3)
    serverOpaqueCodes.size shouldBe 3

    val schoolCol =
        engine.createDirectCollection(
            uid,
            GroupCollectionKind.SCHOOL_FEE_OPAQUE,
            "2026-11",
            schoolMerchant,
            serverOpaqueCodes,
            45_000L,
        )
    schoolCol.zensyCustodyMinor shouldBe 0L

    // 3. Condo collection reconciles exact payment to CONCILIADO_DIRECTO, ignores out-of-order late
    //    events (`Codex BO-07`), and accumulates distinct partial providerTxIds (`Claude P1-6`)!
    val condoCol =
        engine.createDirectCollection(
            uid,
            GroupCollectionKind.CONDO_EXPENSA,
            "2026-11",
            condoMerchant,
            listOf("DPTO-1A", "DPTO-1B"),
            35_000L,
        )
    val afterExact =
        engine.reconcileDirectSlotConfirmation(
            condoCol, condoCol.slots[0].slotId, 35_000L, "PTX-CONDO-EXACT-1")
    afterExact.slots[0].state shouldBe UnitConciliationState.CONCILIADO_DIRECTO
    // Codex BO-07: Late out-of-order event on already CONCILIADO_DIRECTO slot MUST NOT degrade
    // state!
    val afterLateEvent =
        engine.reconcileDirectSlotConfirmation(
            afterExact, condoCol.slots[0].slotId, 30_000L, "PTX-CONDO-LATE-0")
    afterLateEvent.slots[0].state shouldBe UnitConciliationState.CONCILIADO_DIRECTO
    afterLateEvent.slots[0].settledMinor shouldBe 35_000L

    val afterPartial =
        engine.reconcileDirectSlotConfirmation(
            afterLateEvent, condoCol.slots[1].slotId, 30_000L, "PTX-CONDO-PART-1")
    afterPartial.slots[1].state shouldBe UnitConciliationState.EXCEPCION_MONTO
    // Second partial of 5,000 completes the 35,000 expected amount!
    val afterCompletedPartial =
        engine.reconcileDirectSlotConfirmation(
            afterPartial, condoCol.slots[1].slotId, 5_000L, "PTX-CONDO-PART-2")
    afterCompletedPartial.slots[1].state shouldBe UnitConciliationState.CONCILIADO_DIRECTO
    afterCompletedPartial.zensyCustodyMinor shouldBe 0L

    // 4. Ley 393 Art. 491 Pasanaku non-custodial guard + Bolivia quiet hours (`22:00..06:59
    // America/La_Paz`)
    shouldThrow<IllegalArgumentException> {
      engine.createZeroCustodyPasanakuNotebook(
          uid, "Pasanaku Barrio", listOf("Ana", "Luis"), "2026-12-01", disclaimerAccepted = false)
    }
    val psk =
        engine.createZeroCustodyPasanakuNotebook(
            uid, "Pasanaku Barrio", listOf("Ana", "Luis"), "2026-12-01", disclaimerAccepted = true)
    psk.turns.size shouldBe 2

    // 03:00 UTC = 23:00 La Paz (quiet hours -> false); 15:00 UTC = 11:00 La Paz (daytime -> true)
    BillerGroupPasanakuAndGremialEngine.canSendProactiveBoliviaReminder(
        Instant.parse("2026-11-26T03:00:00Z")) shouldBe false
    BillerGroupPasanakuAndGremialEngine.canSendProactiveBoliviaReminder(
        Instant.parse("2026-11-26T15:00:00Z")) shouldBe true

    // 5. Support Evidence (`REQ-B27`): `EN_PROCESO` forbids manual retry!
    val baseItem =
        VaultQrItem(
            id = "v1",
            userId = "u1",
            rawQrSha256 = "h1",
            encryptedRawQr = "e1",
            qrKind = QrKind.BCB_ENCRYPTED_QR,
            usoUnico = true,
            state = VaultState.EN_PROCESO,
            antiQuishLevel = AntiQuishingLevel.VERIFIED_MERCHANT,
            antiQuishReason = "OK",
            sourceHint = "App",
            railStage = RailSettlementStage.TIMEOUT_PENDING_STATUS,
        )
    val diagInFlight = BillerGroupPasanakuAndGremialEngine.buildSupportEvidence(baseItem)
    diagInFlight.statusCategory shouldBe "IN_FLIGHT_DO_NOT_REPAY"
    diagInFlight.allowManualRetry shouldBe false
    BillerGroupPasanakuAndGremialEngine.buildSupportEvidence(
            baseItem.copy(state = VaultState.PAGADO, railStage = RailSettlementStage.SETTLED_FINAL))
        .statusCategory shouldBe "SETTLED_CONFIRMED"
    BillerGroupPasanakuAndGremialEngine.buildSupportEvidence(
            baseItem.copy(antiQuishLevel = AntiQuishingLevel.QUISHING_SUSPECT_MISMATCH))
        .statusCategory shouldBe "BLOCKED_SECURITY"
    BillerGroupPasanakuAndGremialEngine.buildSupportEvidence(
            baseItem.copy(state = VaultState.PENDIENTE, railStage = RailSettlementStage.NOT_SENT))
        .allowManualRetry shouldBe true
  }

  @Test
  fun `Property test 1000 seeds enforces Single-Ledger Gremial vs Household conservation with 0 double counting on internal margin transfers`():
      Unit = runBlocking {
    checkAll(
        1_000,
        Arb.list(Arb.long(0L..250_000L), 1..20),
        Arb.list(Arb.enum<LedgerEnvelopeScope>(), 20..20),
    ) { amounts, scopes ->
      val entries =
          amounts.mapIndexed { i, amt -> TaggedLedgerEntry("tx_$i", amt, scopes[i], "Entry $i") }
      val summary = BillerGroupPasanakuAndGremialEngine.computeSingleLedgerGremialSummary(entries)

      // External cash inflows minus external cash outflows MUST equal
      // consolidatedSingleLedgerNetMinor
      // regardless of how many INTERNAL_MARGIN_TO_HOUSEHOLD transfers occurred!
      val externalIn =
          entries
              .filter {
                it.scope == LedgerEnvelopeScope.MERCHANT_SALE_QR ||
                    it.scope == LedgerEnvelopeScope.HOUSEHOLD_INCOME
              }
              .sumOf { it.amountMinor }
      val externalOut =
          entries
              .filter {
                it.scope == LedgerEnvelopeScope.MERCHANT_RESTOCK_COGS ||
                    it.scope == LedgerEnvelopeScope.HOUSEHOLD_EXPENSE
              }
              .sumOf { it.amountMinor }

      summary.consolidatedSingleLedgerNetMinor shouldBe (externalIn - externalOut)
      (summary.merchantRetainedOperatingMinor + summary.householdNetOperatingMinor) shouldBe
          summary.consolidatedSingleLedgerNetMinor
    }

    // Exercise DTO serialization & single-arg copy bridges for JaCoCo >= 85%
    val sampleCol =
        engine.createDirectCollection(
            UserId("u"),
            GroupCollectionKind.CONDO_EXPENSA,
            "2026-11",
            condoMerchant,
            listOf("DPTO-1A"),
            10_000L)
    json
        .decodeFromString<DirectBeneficiaryCollection>(
            json.encodeToString(sampleCol.copy(periodKey = "2026-12")))
        .periodKey shouldBe "2026-12"
    val slot = sampleCol.slots.first()
    json
        .decodeFromString<DirectUnitPaymentSlot>(
            json.encodeToString(slot.copy(settledMinor = 100L)))
        .settledMinor shouldBe 100L
    val psk =
        engine.createZeroCustodyPasanakuNotebook(
            UserId("u"), "Alias", listOf("A1", "B2"), "2026-12-01", true)
    json
        .decodeFromString<ZeroCustodyPasanakuNotebook>(
            json.encodeToString(psk.copy(groupAlias = "Alias2")))
        .groupAlias shouldBe "Alias2"
    json
        .decodeFromString<PasanakuTurnNote>(
            json.encodeToString(psk.turns.first().copy(markedDoneManually = true)))
        .markedDoneManually shouldBe true
    val entry = TaggedLedgerEntry("1", 500L, LedgerEnvelopeScope.MERCHANT_SALE_QR, "D")
    json
        .decodeFromString<TaggedLedgerEntry>(json.encodeToString(entry.copy(amountMinor = 600L)))
        .amountMinor shouldBe 600L
    val sum = BillerGroupPasanakuAndGremialEngine.computeSingleLedgerGremialSummary(listOf(entry))
    json
        .decodeFromString<SingleLedgerGremialCloseSummary>(
            json.encodeToString(sum.copy(grossMerchantSalesMinor = 600L)))
        .grossMerchantSalesMinor shouldBe 600L
    val diag = SupportPaymentEvidenceDiagnostic("v1", "SETTLED_CONFIRMED", "OK", false)
    json
        .decodeFromString<SupportPaymentEvidenceDiagnostic>(
            json.encodeToString(diag.copy(allowManualRetry = true)))
        .allowManualRetry shouldBe true

    // Cover negative guardrail branches & destructuring for JaCoCo >= 85%
    shouldThrow<IllegalArgumentException> {
      engine.lookupServiceDebtOrReminder(BillerEcosystem.LIBELULA_TODOTIX, "EXP", "bad!ref")
    }
    engine
        .lookupServiceDebtOrReminder(BillerEcosystem.LIBELULA_TODOTIX, "EXP", "4B1")
        .referenceMasked shouldBe "****4B1"
    shouldThrow<IllegalArgumentException> {
      engine.createDirectCollection(
          UserId("u"),
          GroupCollectionKind.CONDO_EXPENSA,
          "2026-11",
          condoMerchant.copy(frozen = true),
          listOf("DPTO-1A"),
          10_000L)
    }
    shouldThrow<IllegalArgumentException> {
      engine.createDirectCollection(
          UserId("u"),
          GroupCollectionKind.CONDO_EXPENSA,
          "2026-99",
          condoMerchant,
          listOf("DPTO-1A"),
          10_000L)
    }
    shouldThrow<IllegalArgumentException> {
      engine.createDirectCollection(
          UserId("u"),
          GroupCollectionKind.CONDO_EXPENSA,
          "2026-11",
          condoMerchant,
          listOf("DPTO-1A", "DPTO-1A"),
          10_000L)
    }
    shouldThrow<IllegalArgumentException> {
      engine.createDirectCollection(
          UserId("u"),
          GroupCollectionKind.CONDO_EXPENSA,
          "2026-11",
          condoMerchant,
          listOf("INVALID_UNIT"),
          10_000L)
    }
    shouldThrow<NoSuchElementException> {
      engine.reconcileDirectSlotConfirmation(sampleCol, "missing_slot", 10_000L)
    }
    shouldThrow<IllegalArgumentException> {
      engine.createZeroCustodyPasanakuNotebook(
          UserId("u"), "Cuenta BCB1:Custodia", listOf("Ana", "Luis"), "2026-12-01", true)
    }
    val (gSales, gCogs, gNetM, gXfer, gRet, gHhIn, gHhOut, gHhNet, gCons) = sum
    (gSales >= 0 &&
        gCogs == 0L &&
        gNetM >= 0 &&
        gXfer == 0L &&
        gRet >= 0 &&
        gHhIn == 0L &&
        gHhOut == 0L &&
        gHhNet == 0L &&
        gCons >= 0) shouldBe true
  }
}
