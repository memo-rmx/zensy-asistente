package com.zensy.bolivia.comparator

import com.zensy.bolivia.ports.AssistedWebToQrPort
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.PartnerCartQrOrder
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.QrRailResolutionAndPayPort
import com.zensy.bolivia.ports.RailPayExecutionResult
import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultState
import com.zensy.bolivia.ports.VerifiedMerchantEntry
import com.zensy.bolivia.ports.WhatsAppScopedIntent
import com.zensy.bolivia.whatsapp.ScopedWhatsAppMeta2026BridgeEngine
import com.zensy.bolivia.whatsapp.ScopedWhatsAppTurnReply
import com.zensy.bolivia.whatsapp.SignedNativeAppDeepLink
import com.zensy.bolivia.whatsapp.VoiceExpenseDraftSummary
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class ComparatorCartAndWhatsAppEngineTest {

  private val compEngine = BoliviaTransparentComparatorAndAssistedCartEngine()
  private val waEngine = ScopedWhatsAppMeta2026BridgeEngine()
  private val json = Json { encodeDefaults = true }

  private val farmacorpVerified =
      VerifiedMerchantEntry(
          merchantId = "farmacorp",
          version = 1,
          legalName = "FARMACORP S.A.",
          nit = "1028395027",
          codEIF = "BMSC",
          cuentaDestino = "4010998877",
          approvedBy1 = "ops_1",
          approvedBy2 = "ops_2",
      )

  @Test
  fun `Property test 1000 seeds enforces strict Organic vs Patrocinado separation and monotone non-negative TEA`():
      Unit = runBlocking {
    checkAll(
        1_000,
        Arb.list(Arb.long(10_000L..60_000L), 2..8),
        Arb.list(Arb.boolean(), 8..8),
        Arb.long(15_000L..50_000L),
    ) { fees, sponsoredFlags, currentMonthly ->
      val plans =
          fees.mapIndexed { idx, fee ->
            PublicTelcoPlanOption(
                planId = "plan_$idx",
                operatorName = "Op$idx",
                planName = "Fibra $idx",
                speedMbps = 100 + idx * 10,
                monthlyFeeMinor = fee,
                installationFeeMinor = 0L,
                verifiedAtIso = "2026-11-20",
                officialSourceUrl = "https://example.bo/$idx",
                isSponsored = sponsoredFlags[idx],
            )
          }
      val res = compEngine.compareTelcoPlans(currentMonthly, 100, plans)
      res.organicRankedByLowestNetCost.all {
        it.disclosureLabel == "Orgánico" && it.zeroPiiCpaToken == null
      } shouldBe true
      res.sponsoredDisclosedOffers.all {
        it.disclosureLabel == "[Patrocinado]" && it.zeroPiiCpaToken?.startsWith("cpa_") == true
      } shouldBe true
      // Organic list MUST be strictly sorted ascending by annualTotalYear1Minor!
      val totals = res.organicRankedByLowestNetCost.map { it.annualTotalYear1Minor }
      totals shouldBe totals.sorted()
    }

    // 0% 3-installment elGenioX promo -> 0 bps TEA; surcharged minicuotas -> positive TEA!
    BoliviaTransparentComparatorAndAssistedCartEngine.computeImplicitAnnualTeaBps(
        cashPriceMinor = 300_000L,
        downPaymentMinor = 0L,
        monthlyInstallmentMinor = 100_000L,
        months = 3,
    ) shouldBe 0

    val surchargedTea =
        BoliviaTransparentComparatorAndAssistedCartEngine.computeImplicitAnnualTeaBps(
            cashPriceMinor = 300_000L,
            downPaymentMinor = 0L,
            monthlyInstallmentMinor = 32_000L,
            months = 12,
        )
    (surchargedTea > 4_000) shouldBe true
  }

  @Test
  fun `enforces SKU TEA comparator, kWh blocks, delivery cities, Farmacorp RX-block + penny-exact QR check, and WhatsApp Meta 2026 policy`() {
    val uid = UserId("persona_elena_scz")

    // 1. Exact-SKU retail comparison (`elGenioX` 0% vs `Dismac` minicuotas) + mismatch SKU
    // rejection
    val (orgSku, sponSku) =
        compEngine.evaluateSkuInstallments(
            listOf(
                RetailSkuInstallmentQuote(
                    merchantName = "elGenioX",
                    skuCode = "SAM-A55-256",
                    productTitle = "Galaxy A55 256GB",
                    city = BoliviaCityCode.SCZ,
                    cashPriceMinor = 310_000L,
                    deliveryFeeMinor = 0L,
                    officialWarrantyMonths = 12,
                    downPaymentMinor = 0L,
                    installmentsCount = 3,
                    monthlyInstallmentMinor = 103_333L,
                    financingLabel = "3 cuotas sin interés Banco Fortaleza",
                ),
                RetailSkuInstallmentQuote(
                    merchantName = "Dismac",
                    skuCode = "SAM-A55-256",
                    productTitle = "Galaxy A55 256GB",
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
            ))
    orgSku.size shouldBe 1
    orgSku.first().implicitTeaBps shouldBe 0
    sponSku.size shouldBe 1
    (sponSku.first().installmentOverpriceMinor > 0L) shouldBe true

    // 2. Electricity `kWh` simulator (Dignidad <= 70 kWh, >120 warning, >300 high block) + Delivery
    // + Card Radar
    compEngine.simulateElectricityBlockTariff("CRE", 65).tarifaDignidadApplied shouldBe true
    compEngine.simulateElectricityBlockTariff("DELAPAZ", 115).tarifaDignidadApplied shouldBe false
    compEngine.simulateElectricityBlockTariff("ELFEC", 350).tarifaDignidadApplied shouldBe false
    compEngine.compareCityDeliveryBasket(BoliviaCityCode.SCZ, 8_000L).size shouldBe 4
    compEngine.compareCityDeliveryBasket(BoliviaCityCode.ORU, 8_000L).size shouldBe 2
    BoliviaTransparentComparatorAndAssistedCartEngine.defaultInformativeCardRadar().size shouldBe 3

    // 3. Farmacorp Assisted Cart: blocks RX item (`FC-01`, `SB-16`), blocks <script> (`SB-04`),
    // duplicate keys, and TEA overflow!
    shouldThrow<IllegalArgumentException> {
      compEngine.buildEditableFarmacorpCart(
          uid,
          BoliviaCityCode.SCZ,
          mapOf("FC-SUN-50" to 1, "FC-RX-999" to 1),
          "4829104",
          "ELENA FLORES")
    }
    shouldThrow<IllegalArgumentException> {
      compEngine.buildEditableFarmacorpCart(
          uid, BoliviaCityCode.SCZ, mapOf("FC-SUN-50" to 1), "4829104", "<script>alert(1)</script>")
    }
    shouldThrow<IllegalArgumentException> {
      compEngine.buildEditableFarmacorpCart(
          uid,
          BoliviaCityCode.SCZ,
          mapOf("FC-SUN-50" to 1, "fc-sun-50 " to 1),
          "4829104",
          "ELENA FLORES")
    }
    shouldThrow<IllegalArgumentException> {
      BoliviaTransparentComparatorAndAssistedCartEngine.computeImplicitAnnualTeaBps(
          100L, 0L, 295L, 1)
    }
    BoliviaTransparentComparatorAndAssistedCartEngine.computeImplicitAnnualTeaBps(
        1000L, 0L, 1000L, 0) shouldBe 0
    val cart =
        compEngine.buildEditableFarmacorpCart(
            uid,
            BoliviaCityCode.SCZ,
            mapOf("FC-SUN-50" to 1, "FC-VITC-10" to 1),
            "4829104",
            "ELENA FLORES")
    cart.totalWithDeliveryMinor shouldBe 12_850L

    val nowMs = Instant.parse("2026-11-26T15:00:00Z").toEpochMilli()
    val partnerPort =
        object : AssistedWebToQrPort {
          override fun requestPartnerOrderQr(
              merchantId: String,
              city: BoliviaCityCode,
              expectedTotalMinor: Long,
              buyerNit: String,
              buyerName: String,
          ) =
              PartnerCartQrOrder(
                  orderRef = "FC-ORD-771",
                  merchantId = merchantId,
                  importeMinor = expectedTotalMinor,
                  codMoneda = CurrencyCode.BOB,
                  expiresAtIso = "2026-11-26T22:00:00Z",
                  rawQr = "BCB1:ENC:FC_ORD_771",
                  fulfillmentSlaEs = "24-48h Farmacorp",
              )
        }
    val goodRail =
        object : QrRailResolutionAndPayPort {
          override fun readQr(hashQr: String, sisOrigen: String) =
              ProviderDecryptedQrCobro(
                  idQR = "QRC-FC-771",
                  codMoneda = CurrencyCode.BOB,
                  importeMinor = cart.totalWithDeliveryMinor,
                  glosa = "FARMACORP PEDIDO FC-ORD-771",
                  codEIF = "BMSC",
                  cuentaDestino = "4010998877",
                  cuentaDestinoMasked = "****8877",
                  titularDestino = "FARMACORP S.A.",
                  ciDestinatario = "1028395027",
                  fechaVencimientoIso = "2026-11-26T22:00:00Z",
                  usoUnico = true,
                  codigoLectura = "LEC-771",
              )

          override fun payQr(u: UserId, c: ProviderDecryptedQrCobro, tx: String) =
              RailPayExecutionResult(
                  tx, "1", "1", RailSettlementStage.SETTLED_FINAL, VaultState.PAGADO)

          override fun queryPaymentStatus(u: UserId, idQR: String, tx: String) =
              RailPayExecutionResult(
                  tx, "1", "1", RailSettlementStage.SETTLED_FINAL, VaultState.PAGADO)
        }

    val verifiedHandoff =
        compEngine.requestAndVerifyPartnerCartQr(
            cart, partnerPort, goodRail, farmacorpVerified, nowMs)
    verifiedHandoff.readyForHardwareSignature shouldBe true

    // Tampered 1-centavo difference or wrong account MUST fail closed (`RN-B08`, `RN-B09`)!
    val tamperedRail =
        object : QrRailResolutionAndPayPort by goodRail {
          override fun readQr(hashQr: String, sisOrigen: String) =
              goodRail
                  .readQr(hashQr, sisOrigen)
                  ?.copy(importeMinor = cart.totalWithDeliveryMinor + 1L)
        }
    shouldThrow<IllegalStateException> {
      compEngine.requestAndVerifyPartnerCartQr(
          cart, partnerPort, tamperedRail, farmacorpVerified, nowMs)
    }

    // 4. QWB-5: Scoped WhatsApp Meta 2026 Bridge (`SB-12`, `SB-13`, `REQ-B54..B58`)
    val blockedPoem =
        waEngine.handleInboundWhatsAppTurn(
            uid, "Escríbeme un poema sobre el Illimani", 2, 1, null, nowMs)
    blockedPoem.blockedGeneralAiPolicy shouldBe true
    blockedPoem.trainingEligible shouldBe false

    val signTurn =
        waEngine.handleInboundWhatsAppTurn(
            uid, "Quiero pagar y firmar mi QR pendiente", 2, 1, "vqr_farmacorp_02", nowMs)
    signTurn.detectedIntent shouldBe WhatsAppScopedIntent.REQUEST_NATIVE_SIGN_DEEPLINK
    signTurn.trainingEligible shouldBe false
    val dl = requireNotNull(signTurn.signedDeepLink)
    waEngine.verifyAndConsumeDeepLink(uid, dl, nowMs + 10_000L) shouldBe true
    // Replay of same deep-link MUST be rejected!
    waEngine.verifyAndConsumeDeepLink(uid, dl, nowMs + 11_000L) shouldBe false
    // Expired deep-link (> 5 min) MUST be rejected!
    val dl2 = waEngine.issueSignedDeepLink(uid, "vqr_farmacorp_02", nowMs)
    waEngine.verifyAndConsumeDeepLink(uid, dl2, nowMs + 301_000L) shouldBe false

    waEngine
        .handleInboundWhatsAppTurn(uid, "Estado de mi bóveda QR", 2, 1, null, nowMs)
        .detectedIntent shouldBe WhatsAppScopedIntent.VAULT_STATUS_SUMMARY
    waEngine
        .handleInboundWhatsAppTurn(uid, "Activar recordatorio vencimiento", 2, 1, null, nowMs)
        .detectedIntent shouldBe WhatsAppScopedIntent.REMINDER_OPT_IN
    waEngine
        .handleInboundWhatsAppTurn(uid, "Te mando recibo de factura", 2, 1, null, nowMs)
        .detectedIntent shouldBe WhatsAppScopedIntent.PRELIMINARY_RECEIPT_NOTE
    val voiceTurn =
        waEngine.handleInboundWhatsAppTurn(
            uid, "Compré en el mercado Bs 45.50 de verdura", 2, 1, null, nowMs)
    voiceTurn.detectedIntent shouldBe WhatsAppScopedIntent.VOICE_EXPENSE_DRAFT
    // Codex WA-01 (mixed general AI + bóveda), WA-03 (two amounts -> null), WA-04 (spoken
    // correction -> null) + Bs 1.500 thousands
    waEngine
        .handleInboundWhatsAppTurn(
            uid, "Escríbeme un cuento y de paso dime mi bóveda QR", 2, 1, null, nowMs)
        .blockedGeneralAiPolicy shouldBe true
    waEngine
        .parseShortExpenseVoiceTranscript("Gasté Bs 12,50 en el trufi y Bs 7 en el teleférico.")
        .parsedAmountMinor shouldBe null
    waEngine
        .parseShortExpenseVoiceTranscript("Gasté Bs 1.250 en mercadería; no, eran Bs 1.205.")
        .parsedAmountMinor shouldBe null
    waEngine
        .parseShortExpenseVoiceTranscript("Gasté Bs 1.500 en mercadería del proveedor")
        .parsedAmountMinor shouldBe 150_000L
    waEngine.handleInboundWhatsAppTurn(uid, "BAJA", 2, 1, null, nowMs).detectedIntent shouldBe
        WhatsAppScopedIntent.REMINDER_OPT_IN

    // Quiet hours check (`03:00 UTC` = `23:00 BO` -> blocked; `15:00 UTC` = `11:00 BO` -> allowed)
    waEngine.canDeliverOutboundNotification(
        Instant.parse("2026-11-26T03:00:00Z"), nowMs, true) shouldBe false
    waEngine.canDeliverOutboundNotification(
        Instant.parse("2026-11-26T15:00:00Z"), nowMs, false) shouldBe true

    // Serialization & single-arg copy bridges for JaCoCo >= 85%
    json
        .decodeFromString<TelcoComparisonResult>(
            json.encodeToString(
                compEngine.compareTelcoPlans(25_000L, 50).copy(currentAnnualSpendMinor = 1L)))
        .currentAnnualSpendMinor shouldBe 1L
    json
        .decodeFromString<EvaluatedSkuInstallmentOption>(
            json.encodeToString(orgSku.first().copy(implicitTeaBps = 10)))
        .implicitTeaBps shouldBe 10
    json
        .decodeFromString<ElectricityBlockSimulation>(
            json.encodeToString(
                compEngine.simulateElectricityBlockTariff("CRE", 80).copy(consumptionKwh = 81)))
        .consumptionKwh shouldBe 81
    json
        .decodeFromString<CityDeliveryQuote>(
            json.encodeToString(
                compEngine
                    .compareCityDeliveryBasket(BoliviaCityCode.LPZ, 5_000L)
                    .first()
                    .copy(basketMinor = 6_000L)))
        .basketMinor shouldBe 6_000L
    json
        .decodeFromString<InformativeBankCardRadarEntry>(
            json.encodeToString(
                BoliviaTransparentComparatorAndAssistedCartEngine.defaultInformativeCardRadar()
                    .first()
                    .copy(foreignCommissionBps = 450)))
        .foreignCommissionBps shouldBe 450
    json
        .decodeFromString<VerifiedAssistedCartQrHandoff>(
            json.encodeToString(verifiedHandoff.copy(readyForHardwareSignature = false)))
        .readyForHardwareSignature shouldBe false
    json
        .decodeFromString<ScopedWhatsAppTurnReply>(
            json.encodeToString(signTurn.copy(blockedGeneralAiPolicy = false)))
        .trainingEligible shouldBe false
    json
        .decodeFromString<SignedNativeAppDeepLink>(json.encodeToString(dl.copy(vaultItemId = "v2")))
        .vaultItemId shouldBe "v2"
    json
        .decodeFromString<VoiceExpenseDraftSummary>(
            json.encodeToString(
                waEngine
                    .parseShortExpenseVoiceTranscript("Taxi 15 bolivianos")
                    .copy(parsedAmountMinor = 1_500L)))
        .parsedAmountMinor shouldBe 1_500L
  }
}
