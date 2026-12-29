package com.zensy.bolivia.service

import com.sun.net.httpserver.HttpServer
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.UserId
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class BoliviaAgenticConversationAndBlocksTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun `unit normalizer fixes Bolivian X 2 Lt idiom and guards unconfirmed-volume bare web titles (F-11)`() {
    // Bolivian idiom: "Gaseosa Pepsi Black X 2 Lt" = 1 single 2 L bottle (Bs 5,10/L), NOT 2x2 L!
    val amarketPepsi = UnitPriceNormalizer.quote("Gaseosa Pepsi Black X 2 Lt", 1_020L)
    assertEquals(1, amarketPepsi.presentation.packCount)
    assertEquals(2_000L, amarketPepsi.presentation.totalMeasureValue)
    assertEquals(510L, amarketPepsi.normalizedUnitPriceMinor)
    assertEquals("Bs 5,10/L", amarketPepsi.normalizedUnitLabelEs)
    assertTrue(amarketPepsi.presentation.measureDeclaredInTitle)

    // Genuine multipacks STILL work!
    val packX6 = UnitPriceNormalizer.quote("Coca-Cola Original Pack x6 355 ml", 3_150L)
    assertEquals(6, packX6.presentation.packCount)
    assertEquals(2_130L, packX6.presentation.totalMeasureValue)

    val nxMeasure = UnitPriceNormalizer.quote("6 x 355 ml Pepsi Black", 3_000L)
    assertEquals(6, nxMeasure.presentation.packCount)
    assertEquals(2_130L, nxMeasure.presentation.totalMeasureValue)

    // Jarvis P1 #10 & #11: "Azúcar Paquete X 2 Kg" = 1 bag of 2 kg (NOT 4 kg!), and bare "Coca-Cola Six Pack" without ml/L = unconfirmed volume!
    val sugarBag = UnitPriceNormalizer.quote("Azúcar Paquete X 2 Kg", 1_600L)
    assertEquals(1, sugarBag.presentation.packCount)
    assertEquals(2_000L, sugarBag.presentation.totalMeasureValue)
    assertEquals(800L, sugarBag.normalizedUnitPriceMinor)

    val bareSixPack = UnitPriceNormalizer.quote("Coca-Cola Six Pack", 2_800L)
    assertFalse(bareSixPack.presentation.measureDeclaredInTitle)
    assertTrue(bareSixPack.normalizedUnitLabelEs.contains("Tamaño sin confirmar", ignoreCase = true))

    // F-11: Bare title without ml/L/kg/g is flagged measureDeclaredInTitle=false
    val bareFidalga = UnitPriceNormalizer.quote("Pepsi Black", 700L)
    assertFalse(bareFidalga.presentation.measureDeclaredInTitle)
    assertTrue(
        bareFidalga.normalizedUnitLabelEs.contains("Tamaño sin confirmar", ignoreCase = true),
        "Expected unconfirmed volume warning, got: ${bareFidalga.normalizedUnitLabelEs}",
    )

    // F-11 in basket evaluation: real local Shopify stub returning bare "Pepsi Black" (Bs 7.00, no ml/L)
    // MUST get volumeConfirmedOnWeb=false and NEVER beat confirmed 2L offers!
    val mockServer = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
    mockServer.createContext("/search/suggest.json") { ex ->
      val body =
          """{"resources":{"results":{"products":[{"id":777,"title":"Pepsi Black","handle":"pepsi-black-bare","price":"7.00","available":true,"url":"/products/pepsi-black-bare"}]}}}"""
              .toByteArray(java.nio.charset.StandardCharsets.UTF_8)
      ex.responseHeaders.set("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    mockServer.start()
    try {
      val mockPort = mockServer.address.port
      val adapter =
          PoliteFourSupermarketsCatalogAdapter(
              fidalgaSuggestUrl = "http://127.0.0.1:$mockPort/search/suggest.json",
              enableLiveMarkets = true,
              sleepOnLiveMissMs = 0L,
          )
      val engine =
          BoliviaAgenticShoppingAndHipervaleEngine(
              fourSupermarkets = adapter,
              pharmacyLookup = { c, q ->
                BoliviaAiWorkspaceService().comparePersonalCareAcrossPharmacies(c, q)
              },
          )
      val plan =
          engine.planShoppingBasket(
              userId = UserId("usr_f11_guard"),
              city = BoliviaCityCode.SCZ,
              rawPrompt = "3 Pepsi Black 2L",
              allowLlm = false,
          )
      val pepsiLine = plan.lines.first()
      assertTrue(
          pepsiLine.bestMerchantId != "fidalga",
          "Bare unconfirmed-volume Fidalga offer (Bs 7,00) must NOT beat confirmed 2L offers! Winner was ${pepsiLine.bestMerchantId}",
      )
      val fidalgaCell = pepsiLine.offersByMerchant.first { it.merchantId == "fidalga" }
      assertFalse(fidalgaCell.volumeConfirmedOnWeb)
    } finally {
      mockServer.stop(0)
    }
  }

  @Test
  fun `F-02 bank and club perks apply deterministic discounts without storing any card numbers`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f02_perks")
    val basePlan =
        svc.planAgenticShoppingBasket(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            rawPrompt = "4 Coca-Colas 2L, 3 Pepsi Black y 1 bloqueador solar",
            allowLlm = false,
            activePerks = emptyList(),
        )
    val perkPlan =
        svc.planAgenticShoppingBasket(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            rawPrompt = "4 Coca-Colas 2L, 3 Pepsi Black y 1 bloqueador solar",
            allowLlm = false,
            activePerks = listOf("BNB_SUPER_12", "CLUB_HIPERMAXI_5", "FARMACLUB_10"),
        )
    assertEquals(3, perkPlan.activePerks.size)
    assertTrue(perkPlan.smartSplit.combinedBankClubDiscountMinor > 0L)
    assertTrue(
        perkPlan.smartSplit.combinedEffectiveTotalMinor < basePlan.smartSplit.combinedTotalDeliveredMinor,
        "Perks must reduce combined effective total",
    )
    assertTrue(
        perkPlan.storeSummaries.any { it.bankClubDiscountMinor > 0L && it.appliedPerkBadgeEs.isNotBlank() },
    )
  }

  @Test
  fun `F-03 WhatsApp-to-Vault Anti-Quishing verifies official IC Norte QR and blocks impostors and overcharges`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f03_waqr")

    // 1. Official IC Norte QR within quote -> verified + saved in vault
    val ok =
        svc.verifyWhatsAppMerchantQr(
            userId = uid,
            expectedMerchantId = "icnorte",
            rawQrPayload = "SIMPLEQR|ICN-WA-88|8950|IC_NORTE_SA",
            quotedMaxAmountMinor = 9_500L,
        )
    assertTrue(ok.verified)
    assertFalse(ok.blockedByAntiQuishing)
    assertEquals("IC NORTE S.A.", ok.expectedLegalName)
    assertEquals(8_950L, ok.resolvedAmountMinor)
    assertNotNull(ok.vaultItem)

    // 2. Quishing impostor QR (personal account posing as IC Norte) -> blocked!
    val impostor =
        svc.verifyWhatsAppMerchantQr(
            userId = uid,
            expectedMerchantId = "icnorte",
            rawQrPayload = "SIMPLEQR|FAKE-99|8500|JUAN_PEREZ_PERSONAL",
            quotedMaxAmountMinor = 9_500L,
        )
    assertFalse(impostor.verified)
    assertTrue(impostor.blockedByAntiQuishing)
    assertTrue(impostor.reasonEs.contains("Anti-Quishing", ignoreCase = true))

    // 3. Overcharge QR above quoted ceiling -> blocked!
    val overcharge =
        svc.verifyWhatsAppMerchantQr(
            userId = uid,
            expectedMerchantId = "icnorte",
            rawQrPayload = "SIMPLEQR|ICN-OVER|15000|IC_NORTE_SA",
            quotedMaxAmountMinor = 9_000L,
        )
    assertFalse(overcharge.verified)
    assertTrue(overcharge.blockedByAntiQuishing)

    // Jarvis P0 #1: substring impersonators ("JUAN CHAVEZ" / "PEDRO HIPERMAXI CAJA") MUST be blocked!
    val subChavez =
        svc.verifyWhatsAppMerchantQr(
            userId = uid,
            expectedMerchantId = "chavez",
            rawQrPayload = "SIMPLEQR|FAKE-CH|8950|JUAN_CHAVEZ",
            quotedMaxAmountMinor = 9_500L,
        )
    assertFalse(subChavez.verified)
    assertTrue(subChavez.blockedByAntiQuishing)

    val subHiper =
        svc.verifyWhatsAppMerchantQr(
            userId = uid,
            expectedMerchantId = "hipermaxi",
            rawQrPayload = "SIMPLEQR|FAKE-HMX|6250|PEDRO_HIPERMAXI_CAJA",
            quotedMaxAmountMinor = 7_000L,
        )
    assertFalse(subHiper.verified)
    assertTrue(subHiper.blockedByAntiQuishing)
  }

  @Test
  fun `F-04 incremental conversational basket patcher updates quantities, variants and adds items across turns`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f04_patch")

    val turn1 =
        svc.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quiero comprar 4 Coca-Colas 2L y 3 Pepsi Black",
        )
    assertEquals("BASKET_PLAN", turn1.cardKind)
    assertNotNull(turn1.basketPlan)
    assertEquals(2, turn1.basketPlan!!.lines.size)

    val turn2 =
        svc.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "quita 1 Pepsi Black, cambia Coca-Cola a retornable y agrega 2 arroz 1 kg",
        )
    assertEquals("BASKET_PLAN", turn2.cardKind)
    assertTrue(turn2.appliedPatchesEs.isNotEmpty(), "Expected applied patch diffs")
    val lines = turn2.basketPlan!!.lines
    val pepsi = lines.firstOrNull { it.requestedQuery.contains("pepsi", ignoreCase = true) }
    val coca = lines.firstOrNull { it.requestedQuery.contains("coca", ignoreCase = true) }
    val arroz = lines.firstOrNull { it.requestedQuery.contains("arroz", ignoreCase = true) }
    assertNotNull(pepsi)
    assertEquals(2, pepsi!!.quantity)
    assertNotNull(coca)
    assertTrue(coca!!.requestedQuery.contains("retornable", ignoreCase = true))
    assertNotNull(arroz)
    assertEquals(2, arroz!!.quantity)
  }

  @Test
  fun `F-05 Vaquita split guarantees exact centavo conservation and Bs 0,00 Zensy custody`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f05_vaquita")

    val split10 =
        svc.createShoppingVaquitaSplit(
            userId = uid,
            titleEs = "Churrasco Amigos SCZ",
            totalAmountMinor = 58_300L,
            participantCount = 10,
            organizerAlias = "Guillermo",
        )
    assertEquals(10, split10.slots.size)
    assertEquals(58_300L, split10.slots.sumOf { it.shareMinor })
    assertTrue(split10.zeroCustodyNoticeEs.contains("Bs 0,00"))
    assertTrue(split10.whatsappShareUrl.startsWith("https://wa.me/"))

    // Uneven centavo division: Bs 100.01 across 3 people = 33.33 + 33.33 + 33.35 = 100.01 exact!
    val uneven =
        svc.createShoppingVaquitaSplit(
            userId = uid,
            titleEs = "Despensa Compartida",
            totalAmountMinor = 10_001L,
            participantCount = 3,
            organizerAlias = "Elena",
        )
    assertEquals(10_001L, uneven.slots.sumOf { it.shareMinor })
    assertEquals(3_333L, uneven.baseShareMinor)
    assertEquals(3_335L, uneven.organizerShareMinor)
  }

  @Test
  fun `F-06 Hipervale cashier difference QR verifies official Hipermaxi POS and blocks fraud or overcharge`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f06_diff")

    // Voucher Bs 350 (35_000), basket Bs 412.50 (41_250) -> exact difference Bs 62.50 (6_250)
    // 13% SIAT credit on full purchase 41_250 * 0.13 = 5362.5 -> HALF_EVEN = 5_362
    val ok =
        svc.verifyHipervaleCashierDifferenceQr(
            userId = uid,
            voucherFaceBob = 350,
            basketTotalMinor = 41_250L,
            cashierQrPayload = "SIMPLEQR|HMX-POS-01|6250|HIPERMAXI_SA",
        )
    assertTrue(ok.verified)
    assertFalse(ok.blockedByGuardrail)
    assertEquals(6_250L, ok.expectedDifferenceMinor)
    assertEquals(5_362L, ok.fullPurchaseSiat13CreditMinor)
    assertNotNull(ok.vaultItem)

    // Overcharge by cashier POS (Bs 99.00 instead of Bs 62.50) -> blocked!
    val over =
        svc.verifyHipervaleCashierDifferenceQr(
            userId = uid,
            voucherFaceBob = 350,
            basketTotalMinor = 41_250L,
            cashierQrPayload = "SIMPLEQR|HMX-POS-OVER|9900|HIPERMAXI_SA",
        )
    assertFalse(over.verified)
    assertTrue(over.blockedByGuardrail)

    // Non-Hipermaxi impostor QR in checkout lane -> blocked!
    val impostor =
        svc.verifyHipervaleCashierDifferenceQr(
            userId = uid,
            voucherFaceBob = 350,
            basketTotalMinor = 41_250L,
            cashierQrPayload = "SIMPLEQR|CAJERO-FAKE|6250|CUENTA_CAJERO_PERSONAL",
        )
    assertFalse(impostor.verified)
    assertTrue(impostor.blockedByGuardrail)

    // Jarvis P1 #7: F-06 underpayment (Bs 60.00 instead of exact Bs 62.50) MUST be rejected!
    val under =
        svc.verifyHipervaleCashierDifferenceQr(
            userId = uid,
            voucherFaceBob = 350,
            basketTotalMinor = 41_250L,
            cashierQrPayload = "SIMPLEQR|HMX-UNDER|6000|HIPERMAXI_SA",
        )
    assertFalse(under.verified)
    assertTrue(under.blockedByGuardrail)
  }

  @Test
  fun `F-07 weekly scheduled Hipervale series emits Vale 1 immediately and schedules Mondays with zero 2_5pct leak`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f07_series")

    val series =
        svc.scheduleWeeklyHipervaleSeries(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            totalRemittanceBob = 1400,
            weeksCount = 4,
            beneficiaryName = "Mamá en Santa Cruz",
            senderName = "Guillermo",
        )
    assertEquals(4, series.tranches.size)
    assertEquals(1400, series.tranches.sumOf { it.faceValueBob })
    assertEquals("(Vale 1/4)", series.tranches[0].labelSuffix)
    assertEquals("EMITIDO_ACTIVO", series.tranches[0].status)
    assertNotNull(series.tranches[0].issuedCard)
    assertTrue(series.tranches[0].issuedCard!!.barcodeSvg.contains("<svg"))
    assertTrue(series.tranches[0].issuedCard!!.whatsappZeroAppShareUrl.startsWith("https://wa.me/"))
    for (idx in 1..3) {
      assertEquals("PROGRAMADO_LUNES", series.tranches[idx].status)
    }
    val serialized = json.encodeToString(WeeklyHipervaleSeriesDto.serializer(), series)
    assertFalse(serialized.contains("2.5%"), "Commercial wholesale margin must never leak")
    assertFalse(serialized.contains("2,5%"))
    assertFalse(serialized.contains("0.025"))
    assertFalse(serialized.contains("250 bps"))
  }

  @Test
  fun `F-08 inflation thermometer and F-09 chronic 28d pharmacy refill radar enforce SB-16 Rx safety`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f08_f09")

    val report = svc.getHouseholdInflationReport(uid, BoliviaCityCode.SCZ)
    assertTrue(report.headlineEs.isNotBlank())
    assertTrue(report.stockUpOpportunities.isNotEmpty())

    val enrolled =
        svc.enrollChronicPharmacyRefill(
            userId = uid,
            productQuery = "Vitamina C 1000mg",
            cadenceDays = 28,
            daysUntilDue = 3,
        )
    assertTrue(enrolled.items.any { it.productQuery.contains("Vitamina C", ignoreCase = true) })
    assertTrue(enrolled.dueSoonCount >= 1)
    assertTrue(enrolled.items.all { it.annualizedSavingMinor >= 0L })

    // SB-16: Controlled Rx medication must be rejected (including brand names like Rivotril!)
    assertThrows<IllegalArgumentException> {
      svc.enrollChronicPharmacyRefill(
          userId = uid,
          productQuery = "clonazepam 2mg",
          cadenceDays = 28,
          daysUntilDue = 2,
      )
    }
    assertThrows<IllegalArgumentException> {
      svc.enrollChronicPharmacyRefill(
          userId = uid,
          productQuery = "Rivotril 2mg",
          cadenceDays = 28,
          daysUntilDue = 2,
      )
    }
  }

  @Test
  fun `F-10 SIAT XML 0-PII price flywheel blocks XXE and injects real branch prices without PII`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_f10_xml")

    // XXE attack MUST be rejected before XML parsing (SecurityException)
    val xxeXml =
        """<!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><facturaElectronicaCompraVenta><cabecera><nitEmisor>1028419025</nitEmisor></cabecera></facturaElectronicaCompraVenta>"""
    assertThrows<SecurityException> {
      svc.contributeSiatXmlPricesFlywheel(uid, BoliviaCityCode.SCZ, xxeXml, userOptInZeroPii = true)
    }

    // Jarvis P0 #3: BigDecimal exponent DoS (1E+999999999) MUST be rejected before BigDecimal parsing!
    val dosXml =
        """<facturaElectronicaCompraVenta><cabecera><nitEmisor>1028419025</nitEmisor><cuf>HMX2026SCZ88412AABBCC112233</cuf><montoTotal>1E+999999999</montoTotal></cabecera><detalle><descripcion>Coca-Cola Sabor Original 2 L</descripcion><cantidad>1</cantidad><precioUnitario>12.50</precioUnitario></detalle></facturaElectronicaCompraVenta>"""
    assertThrows<IllegalArgumentException> {
      svc.contributeSiatXmlPricesFlywheel(uid, BoliviaCityCode.SCZ, dosXml, userOptInZeroPii = true)
    }

    // Jarvis P0 #2 & P1 #5: Unrecognized NIT, missing CUF, and phishing free-text product descriptions MUST be rejected!
    val phishingXml =
        """<facturaElectronicaCompraVenta><cabecera><nitEmisor>1028419025</nitEmisor><cuf>HMX2026SCZ88412AABBCC445566</cuf><montoTotal>10.00</montoTotal></cabecera><detalle><descripcion>PREMIO LLAME 70000000 GANADOR</descripcion><cantidad>1</cantidad><precioUnitario>10.00</precioUnitario></detalle></facturaElectronicaCompraVenta>"""
    assertThrows<IllegalArgumentException> {
      svc.contributeSiatXmlPricesFlywheel(uid, BoliviaCityCode.SCZ, phishingXml, userOptInZeroPii = true)
    }
    val missingCufXml =
        """<facturaElectronicaCompraVenta><cabecera><nitEmisor>1028419025</nitEmisor><montoTotal>12.50</montoTotal></cabecera><detalle><descripcion>Coca-Cola Sabor Original 2 L</descripcion><cantidad>1</cantidad><precioUnitario>12.50</precioUnitario></detalle></facturaElectronicaCompraVenta>"""
    assertThrows<IllegalArgumentException> {
      svc.contributeSiatXmlPricesFlywheel(uid, BoliviaCityCode.SCZ, missingCufXml, userOptInZeroPii = true)
    }

    // Valid Hipermaxi SIAT XML updates crowd-verified branch prices + awards +10 turns + 0% PII
    val validXml =
        """<facturaElectronicaCompraVenta>
          |<cabecera>
          |  <nitEmisor>1028419025</nitEmisor>
          |  <razonSocialEmisor>HIPERMAXI S.A.</razonSocialEmisor>
          |  <nitCliente>99887766</nitCliente>
          |  <nombreRazonSocial>JUAN SECRETO PRIVADO</nombreRazonSocial>
          |  <numeroFactura>88412</numeroFactura>
          |  <cuf>HMX2026SCZ88412SECRETPRIVATECUF</cuf>
          |  <montoTotal>108.50</montoTotal>
          |</cabecera>
          |<detalle><descripcion>Coca-Cola Sabor Original 2 L</descripcion><cantidad>4</cantidad><precioUnitario>12.40</precioUnitario></detalle>
          |<detalle><descripcion>Pepsi Black Sin Azúcar 2 L</descripcion><cantidad>3</cantidad><precioUnitario>9.90</precioUnitario></detalle>
          |</facturaElectronicaCompraVenta>""".trimMargin()
    val res = svc.contributeSiatXmlPricesFlywheel(uid, BoliviaCityCode.SCZ, validXml, userOptInZeroPii = true)
    assertTrue(res.accepted)
    assertEquals("hipermaxi", res.merchantId)
    assertEquals(2, res.contributedItemsCount)
    assertEquals(10, res.bonusAiTurnsAwarded)
    assertTrue(res.siatCredit13Minor > 0L)
    assertTrue(res.piiStrippedGuaranteeEs.contains("0% PII"))

    // Verify catalog now reflects crowd-verified price AND contains ZERO buyer PII
    val comp = svc.compareSupermarketBasket(BoliviaCityCode.SCZ, "Pepsi Black")
    val hmxOffer = comp.hipermaxiOffers.firstOrNull { it.unitPriceMinor == 990L }
    assertNotNull(hmxOffer, "Expected SIAT crowd-verified Bs 9,90 price in Hipermaxi live comparison")
    val serializedOffer = json.encodeToString(LiveSupermarketOfferDto.serializer(), hmxOffer!!)
    assertFalse(serializedOffer.contains("99887766"))
    assertFalse(serializedOffer.contains("JUAN SECRETO"))
    assertFalse(serializedOffer.contains("SECRETPRIVATECUF"))
  }

  @Test
  fun `invariants hold (ALL_24_TOOLS == 24) and HTTP bridge executes multi-turn agent + all v17 endpoints`() {
    assertEquals(24, BoliviaAgentToolRegistry.ALL_24_TOOLS.size)

    val svc = BoliviaAiWorkspaceService()
    val token = "test-bearer-token-v17-clean-agent-01"
    val srv = BoliviaAiHttpBridgeServer(service = svc, port = 0, sandboxSessionToken = token)
    val port = srv.start()
    val client = HttpClient.newHttpClient()
    try {
      fun post(path: String, body: String): HttpResponse<String> =
          client.send(
              HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port$path"))
                  .header("Authorization", "Bearer $token")
                  .header("Content-Type", "application/json")
                  .POST(HttpRequest.BodyPublishers.ofString(body))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )

      // 1. Multi-turn /api/bolivia/v1/agent/turn: Turn 1 basket -> Turn 2 patch -> Turn 3 Vaquita
      val t1 =
          post(
              "/api/bolivia/v1/agent/turn",
              """{"city":"SCZ","messageText":"Quiero comprar 4 Coca-Colas 2L y 3 Pepsi Black","activePerks":["BNB_SUPER_12"]}""",
          )
      assertEquals(200, t1.statusCode())
      val t1Obj = json.parseToJsonElement(t1.body()).jsonObject
      assertEquals("BASKET_PLAN", t1Obj["cardKind"]!!.jsonPrimitive.content)

      val t2 =
          post(
              "/api/bolivia/v1/agent/turn",
              """{"city":"SCZ","messageText":"quita 1 Pepsi Black y agrega 2 arroz 1 kg","activePerks":["BNB_SUPER_12"]}""",
          )
      assertEquals(200, t2.statusCode())
      val t2Obj = json.parseToJsonElement(t2.body()).jsonObject
      assertTrue(t2Obj["appliedPatchesEs"]!!.jsonArray.isNotEmpty())

      val t3 =
          post(
              "/api/bolivia/v1/agent/turn",
              """{"city":"SCZ","messageText":"divide la cuenta en vaquita entre 10 amigos"}""",
          )
      assertEquals(200, t3.statusCode())
      val t3Obj = json.parseToJsonElement(t3.body()).jsonObject
      assertEquals("VAQUITA_SPLIT", t3Obj["cardKind"]!!.jsonPrimitive.content)

      // 2. Direct F-06 endpoint
      val diffResp =
          post(
              "/api/bolivia/v1/hipervale/verify-difference-qr",
              """{"voucherFaceBob":350,"basketTotalMinor":41250,"cashierQrPayload":"SIMPLEQR|HMX-POS-HTTP|6250|HIPERMAXI_SA"}""",
          )
      assertEquals(200, diffResp.statusCode())
      assertTrue(json.parseToJsonElement(diffResp.body()).jsonObject["verified"]!!.jsonPrimitive.boolean)

      // 3. Direct F-07 weekly series endpoint
      val seriesResp =
          post(
              "/api/bolivia/v1/hipervale/schedule-weekly-series",
              """{"city":"SCZ","totalRemittanceBob":1400,"weeksCount":4,"beneficiaryName":"Mamá","senderName":"Guillermo"}""",
          )
      assertEquals(200, seriesResp.statusCode())
      assertEquals(4, json.parseToJsonElement(seriesResp.body()).jsonObject["tranches"]!!.jsonArray.size)
      assertFalse(seriesResp.body().contains("2.5%"))

      // 4. Direct F-10 SIAT XML flywheel endpoint
      val xmlPayload =
          "<facturaElectronicaCompraVenta><cabecera><nitEmisor>1028419025</nitEmisor><razonSocialEmisor>HIPERMAXI S.A.</razonSocialEmisor><numeroFactura>99001</numeroFactura><cuf>HMX2026HTTP99001AABBCC</cuf><montoTotal>50.00</montoTotal></cabecera><detalle><descripcion>Coca-Cola Original 2 L</descripcion><cantidad>4</cantidad><precioUnitario>12.50</precioUnitario></detalle></facturaElectronicaCompraVenta>"
      val flyResp =
          post(
              "/api/bolivia/v1/shopping/contribute-siat-xml-prices",
              """{"city":"SCZ","rawXml":${json.encodeToString(kotlinx.serialization.serializer<String>(), xmlPayload)},"userOptInZeroPii":true}""",
          )
      assertEquals(200, flyResp.statusCode())
      assertEquals(10, json.parseToJsonElement(flyResp.body()).jsonObject["bonusAiTurnsAwarded"]!!.jsonPrimitive.int)
    } finally {
      srv.stop()
    }
  }

  @Test
  fun `weekly family menu for 4 people with Bs 1500 budget builds 7-day menu, 4-supermarket cart and feria fresh envelope under budget`() {
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr_copilot_meal_1500")
    val conv = ws.conversationAndBlocksEngine

    val res =
        conv.handleCleanAgentConversationTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "armarme un menu familiar para una semana, familia de 4, presupuesto 1500 bolivianos",
        )
    assertEquals("HOUSEHOLD_MEAL_PLAN", res.intentKind)
    assertEquals("MEAL_BUDGET_PLAN", res.cardKind)
    assertFalse(res.replyTextEs.contains("financiera", ignoreCase = true))

    val mp = res.mealPlan
    assertNotNull(mp)
    assertEquals(7, mp!!.daysCount)
    assertEquals(7, mp.days.size)
    assertEquals(4, mp.peopleCount)
    assertEquals(150_000L, mp.budgetTargetMinor)
    assertTrue(mp.freshMarketEnvelope.enabled)
    assertTrue(mp.freshMarketEnvelope.reservedMinor > 0L)
    assertTrue(mp.freshMarketEnvelope.items.isNotEmpty())
    assertTrue(mp.supermarketEffectiveMinor > 0L)
    assertEquals(mp.supermarketEffectiveMinor + mp.freshMarketEnvelope.reservedMinor, mp.combinedHouseholdTotalMinor)
    assertTrue(mp.combinedHouseholdTotalMinor <= 150_000L, "Expected combined <= Bs 1500, got ${mp.combinedHouseholdTotalMinor}")
    assertTrue(mp.budgetSatisfied)
    assertNotNull(res.basketPlan)
    assertTrue(res.basketPlan!!.lines.size >= 6)

    // Follow-up: switch to 100% Supermarket (no feria envelope) while keeping 7 days, 4 people & Bs 1500 cap
    val superOnly =
        conv.handleCleanAgentConversationTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Pasa todo el menú 100% a supermercado sin mercado/feria",
        )
    assertEquals("HOUSEHOLD_MEAL_PLAN", superOnly.intentKind)
    assertEquals("MEAL_BUDGET_PLAN", superOnly.cardKind)
    val mp2 = superOnly.mealPlan!!
    assertEquals(7, mp2.daysCount)
    assertEquals(4, mp2.peopleCount)
    assertFalse(mp2.freshMarketEnvelope.enabled)
    assertEquals(0L, mp2.freshMarketEnvelope.reservedMinor)
    assertTrue(mp2.combinedHouseholdTotalMinor <= 150_000L)
    assertTrue(mp2.budgetSatisfied)
  }

  @Test
  fun `semantic copilot router redirects off-topic and clinical Rx requests politely while keeping household economy in scope`() {
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr_copilot_scope_guard")
    val conv = ws.conversationAndBlocksEngine

    val poem =
        conv.handleCleanAgentConversationTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "escríbeme un poema romántico sobre la luna",
        )
    assertEquals("OUT_OF_SCOPE_REDIRECT", poem.intentKind)
    assertEquals("SCOPE_GUIDANCE", poem.cardKind)
    assertTrue(poem.scopeGuidanceCapabilitiesEs.isNotEmpty())
    assertTrue(poem.suggestedFollowUps.isNotEmpty())

    val rxAdvice =
        conv.handleCleanAgentConversationTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "qué antibiótico tomo para dolor de garganta fuerte",
        )
    assertEquals("OUT_OF_SCOPE_REDIRECT", rxAdvice.intentKind)
    assertEquals("SCOPE_GUIDANCE", rxAdvice.cardKind)
    assertTrue(rxAdvice.replyTextEs.contains("receta médica", ignoreCase = true))
    assertTrue(rxAdvice.modelEngineUsed.contains("sb16", ignoreCase = true))
  }

  @Test
  fun `triple frontier chain OpenAI store false to Claude to Gemini 2_5 Flash fails over cleanly and answers HOUSEHOLD_COPILOT_ADVICE in scope`() {
    val mockSrv = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val port = mockSrv.address.port
    mockSrv.createContext("/openai-fail") { ex ->
      val body = """{"error":"simulated_503"}""".toByteArray()
      ex.sendResponseHeaders(503, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    mockSrv.createContext("/claude-fail") { ex ->
      val body = """{"error":"simulated_503"}""".toByteArray()
      ex.sendResponseHeaders(503, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    mockSrv.createContext("/gemini/gemini-2.5-flash:generateContent") { ex ->
      val body =
          """{"candidates":[{"content":{"parts":[{"text":"Con pollo y arroz puedes armar un majadito rápido o arroz con pollo al jugo en 25 minutos, aprovechando verduras frescas de feria y manteniendo tu saldo en Bs 0,00 en custodia."}]}}]}"""
              .toByteArray()
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    mockSrv.start()
    try {
      val brain =
          OpenAiAndClaudeShoppingBrainAdapter(
              openAiApiKey = "test-openai-placeholder",
              anthropicApiKey = "test-claude-placeholder",
              openAiResponsesUrl = "http://127.0.0.1:$port/openai-fail",
              anthropicMessagesUrl = "http://127.0.0.1:$port/claude-fail",
              geminiApiKey = "test-gemini-placeholder",
              geminiModel = "gemini-2.5-flash",
              geminiGenerateBaseUrl = "http://127.0.0.1:$port/gemini",
          )
      assertTrue(brain.hasOpenAi())
      assertTrue(brain.hasClaude())
      assertTrue(brain.hasGemini())
      assertEquals(3, brain.activeFrontierEngines().size)

      val (reply, engineTag) =
          brain.generateCopilotConversationalReply(
              city = BoliviaCityCode.SCZ,
              userPrompt = "¿qué puedo cocinar hoy con pollo y arroz que tengo en casa?",
              deterministicFactsEs = "Disponible hoy: Bs 2.450,00. Custodia: Bs 0,00.",
              allowLlm = true,
          )
      assertEquals("gemini-gemini-2.5-flash", engineTag)
      assertTrue(reply.contains("majadito", ignoreCase = true))

      val ws = BoliviaAiWorkspaceService()
      val conv = ws.conversationAndBlocksEngine
      val advice =
          conv.handleCleanAgentConversationTurn(
              userId = UserId("usr_copilot_advice_scope"),
              city = BoliviaCityCode.SCZ,
              messageText = "¿en qué me puedes ayudar y cómo ahorro entre feria o supermercado?",
          )
      assertEquals("HOUSEHOLD_COPILOT_ADVICE", advice.intentKind)
      assertEquals("SCOPE_GUIDANCE", advice.cardKind)
      assertTrue(advice.replyTextEs.length >= 20)
      assertTrue(advice.modelEngineUsed.isNotBlank())
    } finally {
      mockSrv.stop(0)
    }
  }

  @Test
  fun `named zonal markets by city, editable feria cap, and PedidosYa plus Yango delivery dinners stay strictly under Bs 1500 budget`() {
    val ws = BoliviaAiWorkspaceService()
    val conv = ws.conversationAndBlocksEngine

    // 1. Named zonal markets across SCZ, LPZ and CBBA with provenance badge and positive savings
    val sczTurn =
        conv.handleCleanAgentConversationTurn(
            userId = UserId("usr_mkt_scz"),
            city = BoliviaCityCode.SCZ,
            messageText = "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos",
        )
    val sczFeria = sczTurn.mealPlan!!.freshMarketEnvelope
    assertTrue(sczFeria.marketNameEs.contains("Abasto", ignoreCase = true), "Expected SCZ Mercado Abasto, got ${sczFeria.marketNameEs}")
    assertTrue(sczFeria.priceSourceBadgeEs.contains("Estimado referencial", ignoreCase = true))
    assertTrue(sczFeria.estimatedFeriaSavingMinor > 0L)

    val lpzTurn =
        conv.handleCleanAgentConversationTurn(
            userId = UserId("usr_mkt_lpz"),
            city = BoliviaCityCode.LPZ,
            messageText = "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos",
        )
    assertTrue(lpzTurn.mealPlan!!.freshMarketEnvelope.marketNameEs.contains("Rodríguez", ignoreCase = true))

    val cbbaTurn =
        conv.handleCleanAgentConversationTurn(
            userId = UserId("usr_mkt_cbba"),
            city = BoliviaCityCode.CBBA,
            messageText = "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos",
        )
    assertTrue(cbbaTurn.mealPlan!!.freshMarketEnvelope.marketNameEs.contains("La Cancha", ignoreCase = true))

    // 2. Follow-up custom feria cap ("Ajusta mi sobre de feria a Bs 200") keeps 7 days & 4 people
    val uidDelivery = UserId("usr_mkt_delivery_scz")
    conv.handleCleanAgentConversationTurn(
        userId = uidDelivery,
        city = BoliviaCityCode.SCZ,
        messageText = "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos",
    )
    val feria200 =
        conv.handleCleanAgentConversationTurn(
            userId = uidDelivery,
            city = BoliviaCityCode.SCZ,
            messageText = "Ajusta mi sobre de feria a Bs 200",
        )
    assertEquals("HOUSEHOLD_MEAL_PLAN", feria200.intentKind)
    assertEquals(7, feria200.mealPlan!!.daysCount)
    assertEquals(4, feria200.mealPlan!!.peopleCount)
    assertEquals(20_000L, feria200.mealPlan!!.freshMarketEnvelope.reservedMinor)
    assertTrue(feria200.mealPlan!!.budgetSatisfied)

    // 3. Weekly menu with 2 PedidosYa / Yango delivery dinners stays strictly <= Bs 1.500
    val withDelivery =
        conv.handleCleanAgentConversationTurn(
            userId = UserId("usr_meal_delivery_2n"),
            city = BoliviaCityCode.SCZ,
            messageText = "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos e incluye 2 cenas viernes y sábado por PedidosYa o Yango",
        )
    assertEquals("HOUSEHOLD_MEAL_PLAN", withDelivery.intentKind)
    assertEquals("MEAL_BUDGET_PLAN", withDelivery.cardKind)
    val mpDel = withDelivery.mealPlan!!
    val delEnv = mpDel.deliveryDinnersEnvelope
    assertTrue(delEnv.enabled, "Expected deliveryDinnersEnvelope.enabled == true")
    assertEquals(2, delEnv.nightsCount)
    assertTrue(delEnv.reservedTotalMinor > 0L)
    assertTrue(delEnv.platformQuotes.any { it.platformName.contains("Yango", ignoreCase = true) })
    assertTrue(delEnv.platformQuotes.any { it.platformName.contains("PedidosYa", ignoreCase = true) })
    assertEquals(2, mpDel.days.count { it.dinnerEs.startsWith("Delivery:") })
    assertEquals(
        mpDel.supermarketEffectiveMinor + mpDel.freshMarketEnvelope.reservedMinor + delEnv.reservedTotalMinor,
        mpDel.combinedHouseholdTotalMinor,
    )
    assertTrue(
        mpDel.combinedHouseholdTotalMinor <= 150_000L,
        "Expected 3-bucket total <= Bs 1500, got ${mpDel.combinedHouseholdTotalMinor}",
    )
    assertTrue(mpDel.budgetSatisfied)
  }

  @Test
  fun `ten item basket compares equivalent 5kg and 2L sizes fairly across all 4 supermarkets, keeps unpriced artisanal item out of limbo, and emits non-generic contextual follow-ups`() {
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr_fair_10_items")
    val tenItems =
        listOf(
            ShoppingBasketItemReq("Arroz Caisy 5 kg", 1),
            ShoppingBasketItemReq("Aceite Fino 2 L", 1),
            ShoppingBasketItemReq("Leche PIL Entera 946 ml", 4),
            ShoppingBasketItemReq("Pollo Entero Sofia 2.2 kg", 1),
            ShoppingBasketItemReq("Maple de Huevos 30 unid.", 1),
            ShoppingBasketItemReq("Azucar Guabira 1 kg", 2),
            ShoppingBasketItemReq("Fideo Tallarin Lazzaroni 400 g", 2),
            ShoppingBasketItemReq("Harina de Trigo 1 kg", 1),
            ShoppingBasketItemReq("Sal Yodada 1 kg", 1),
            ShoppingBasketItemReq("Chuño Negro de Feria 1 kg", 1),
        )
    val plan =
        ws.planAgenticShoppingBasket(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            items = tenItems,
            allowLlm = false,
        )

    assertEquals(10, plan.lines.size)
    // 1) Rice 5 kg & Oil 2 L MUST be compared on equivalent sizes (no store quoting Bs 12.20 1 kg against Bs 49.50 5 kg!)
    val riceLine = plan.lines.first { it.requestedQuery.contains("Arroz", ignoreCase = true) }
    val pricedRice = riceLine.offersByMerchant.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L }
    assertTrue(pricedRice.size >= 3, "Expected at least 3 supermarkets pricing Arroz 5 kg")
    assertTrue(
        pricedRice.all { it.lineSubtotalMinor >= 4_500L },
        "Every store must price 5 kg equivalent rice (>= Bs 45), got: ${pricedRice.map { it.merchantId to it.lineSubtotalMinor }}",
    )

    val oilLine = plan.lines.first { it.requestedQuery.contains("Aceite", ignoreCase = true) }
    val pricedOil = oilLine.offersByMerchant.filter { it.pricePublicOnWeb && it.unitPriceMinor > 0L }
    assertTrue(pricedOil.size >= 3, "Expected at least 3 supermarkets pricing Aceite 2 L")
    assertTrue(
        pricedOil.all { it.lineSubtotalMinor >= 2_500L },
        "Every store must price 2 L equivalent oil (>= Bs 25), got: ${pricedOil.map { it.merchantId to it.lineSubtotalMinor }}",
    )

    // 2) Unpriced 10th artisanal/feria item must NEVER leave the basket in limbo or wipe out bestSingleStore!
    val artisanal = plan.lines.last()
    assertTrue(artisanal.unpricedInOnlineStores, "Expected feria-only item flagged unpricedInOnlineStores=true")
    assertTrue(artisanal.fallbackChannelAdviceEs.isNotBlank())
    assertTrue(plan.unpricedItemNamesEs.any { it.contains("Chuño", ignoreCase = true) })
    assertNotNull(plan.bestSingleStore, "bestSingleStore must still win cleanly for the 9 priced items")
    assertEquals(9, plan.bestSingleStore!!.coveredItemCount)
    assertTrue(plan.bestSingleStore!!.eligibleForSingleStoreWin)

    // 3) Contextual post-chat options on a pantry basket must NEVER emit hardcoded Coca-Cola or 10 amigos!
    val turn =
        ws.handleCleanAgentTurn(
            userId = UserId("usr_ctx_followups"),
            city = BoliviaCityCode.SCZ,
            messageText = "Quiero comprar 1 arroz 5 kg, 1 aceite 2 L, 4 leche PIL y 1 harina 1 kg",
        )
    assertEquals("BASKET_PLAN", turn.cardKind)
    assertTrue(turn.suggestedFollowUps.isNotEmpty())
    assertTrue(
        turn.suggestedFollowUps.none { it.labelEs.contains("Coca-Cola", ignoreCase = true) },
        "Must not show generic Coca-Cola follow-up when basket has no Coca-Cola: ${turn.suggestedFollowUps}",
    )
    assertTrue(
        turn.suggestedFollowUps.none { it.labelEs.contains("10 amigos", ignoreCase = true) },
        "Must not show generic 10 amigos Vaquita follow-up for a family pantry list: ${turn.suggestedFollowUps}",
    )
  }

  @Test
  fun `v25 lifestyle visual concierge handles similar perfumes (Cosmet + Dismac), room chairs (Casaideas + Multicenter + Dismac), strict Secret Santa budget, and preserves SB-16 Rx safety`() {
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr_v25_lifestyle")
    val tinyPng =
        "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2dIAAAAASUVORK5CYII="

    // 1) Visual Perfume Sommelier (uploaded photo + "Quisiera ver perfumes parecidos a este")
    val perfumeTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quisiera ver perfumes parecidos a este",
            imageDataUrl = tinyPng,
            attachmentKind = "VISUAL_CONCIERGE",
        )
    assertEquals("LIFESTYLE_CONCIERGE", perfumeTurn.cardKind)
    assertNotNull(perfumeTurn.lifestylePlan)
    assertEquals("PERFUME_SOMMELIER", perfumeTurn.lifestylePlan!!.mode)
    assertTrue(perfumeTurn.lifestylePlan!!.hasUploadedPhoto)
    assertTrue(perfumeTurn.lifestylePlan!!.storesConsultedEs.containsAll(listOf("Cosmet", "Dismac")))
    assertTrue(perfumeTurn.lifestylePlan!!.recommendations.any { it.merchantId == "cosmet" })
    assertTrue(perfumeTurn.lifestylePlan!!.recommendations.any { it.merchantId == "dismac" })
    assertTrue(perfumeTurn.suggestedFollowUps.isNotEmpty())

    // 2) Visual Room & Chair Matcher (uploaded room photo + "Quisiera sillas que combinen con mi sala")
    val roomTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quisiera sillas que combinen con mi sala",
            imageDataUrl = tinyPng,
            attachmentKind = "VISUAL_CONCIERGE",
        )
    assertEquals("LIFESTYLE_CONCIERGE", roomTurn.cardKind)
    assertNotNull(roomTurn.lifestylePlan)
    assertEquals("ROOM_DECOR_MATCHER", roomTurn.lifestylePlan!!.mode)
    assertTrue(roomTurn.lifestylePlan!!.hasUploadedPhoto)
    assertTrue(roomTurn.lifestylePlan!!.storesConsultedEs.containsAll(listOf("Casaideas", "Multicenter", "Dismac")))
    assertTrue(roomTurn.lifestylePlan!!.recommendations.any { it.merchantId == "casaideas" })
    assertTrue(roomTurn.lifestylePlan!!.recommendations.any { it.merchantId == "multicenter" })
    assertTrue(roomTurn.lifestylePlan!!.recommendations.any { it.merchantId == "dismac" })

    // 3) Amigo Secreto / Secret Santa with strict Bs 250 budget invariant across all 3 gift proposals
    val giftTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText =
                "Tengo que jugar amigo secreto, le gusta el café, leer y cosas minimalistas para su escritorio, tengo 250 bolivianos",
        )
    assertEquals("LIFESTYLE_CONCIERGE", giftTurn.cardKind)
    assertNotNull(giftTurn.lifestylePlan)
    val giftPlan = giftTurn.lifestylePlan!!
    assertEquals("SECRET_SANTA_GIFT", giftPlan.mode)
    assertEquals(25_000L, giftPlan.budgetTargetMinor)
    assertEquals(3, giftPlan.giftCombos.size)
    for (combo in giftPlan.giftCombos) {
      assertTrue(combo.withinBudget, "Every gift combo must stay within budget")
      assertTrue(
          combo.totalPriceMinor <= 25_000L,
          "Combo ${combo.titleEs} exceeded Bs 250 budget: ${combo.totalPriceMinor}",
      )
      assertEquals(25_000L - combo.totalPriceMinor, combo.remainingBudgetMinor)
    }

    // 4) SB-16 Rx safety regression: photo containing restricted prescription drug still routes to photoToShoppingBasket and blocks Rx!
    val rxPhotoTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "receta medica clonazepam 2mg y bloqueador solar",
            imageDataUrl = tinyPng,
            attachmentKind = "VISUAL_CONCIERGE",
        )
    assertEquals("BASKET_PLAN", rxPhotoTurn.cardKind)
    assertNotNull(rxPhotoTurn.basketPlan)
    assertTrue(
        rxPhotoTurn.basketPlan!!.parsedIntent.blockedRxItems.any { it.contains("clonazepam", ignoreCase = true) },
        "Controlled Rx medication MUST remain blocked under SB-16 even when sent via VISUAL_CONCIERGE",
    )
  }

  @Test
  fun `v26 hermetic directorio HTTP jail, multi-player @9corps shared rooms with co-shopping + voting + live Vaquita split, and spokenBriefEs`() {
    val ws = BoliviaAiWorkspaceService()
    val tmpDist = java.nio.file.Files.createTempDirectory("zensy-board-dist")
    java.nio.file.Files.writeString(tmpDist.resolve("index.html"), "<!doctype html><html><body>ok</body></html>")
    val srv =
        BoliviaAiHttpBridgeServer(
            service = ws,
            port = 0,
            staticDistDir = tmpDist,
            requireCorpSso = false,
            allowEphemeralDemoSessions = true,
        )
    val port = srv.start()
    try {
      val client =
          java.net.http.HttpClient.newBuilder()
              .followRedirects(java.net.http.HttpClient.Redirect.NEVER)
              .build()
      val base = "http://127.0.0.1:$port"

      // 1) Visiting /directorio sets board lock + ephemeral session cookies
      val dirResp =
          client.send(
              java.net.http.HttpRequest.newBuilder(java.net.URI.create("$base/directorio")).GET().build(),
              java.net.http.HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, dirResp.statusCode())
      val setCookies = dirResp.headers().allValues("Set-Cookie")
      val boardCookie = setCookies.firstOrNull { it.startsWith("zensy_bolivia_board_lock=") }
      val sidCookie = setCookies.firstOrNull { it.startsWith("zensy_bolivia_sid=") }
      assertNotNull(boardCookie, "GET /directorio must issue board lock cookie")
      assertNotNull(sidCookie, "GET /directorio must issue local session cookie")
      val cookieHeader = listOf(boardCookie!!.substringBefore(';'), sidCookie!!.substringBefore(';')).joinToString("; ")

      // 2) Attempting to escape to / or /lab while board lock is active MUST 302 redirect back to /directorio!
      val labEscape =
          client.send(
              java.net.http.HttpRequest.newBuilder(java.net.URI.create("$base/lab"))
                  .header("Cookie", cookieHeader)
                  .GET()
                  .build(),
              java.net.http.HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(302, labEscape.statusCode())
      assertEquals("/directorio", labEscape.headers().firstValue("Location").orElse(""))

      val rootEscape =
          client.send(
              java.net.http.HttpRequest.newBuilder(java.net.URI.create("$base/"))
                  .header("Cookie", cookieHeader)
                  .GET()
                  .build(),
              java.net.http.HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(302, rootEscape.statusCode())
      assertEquals("/directorio", rootEscape.headers().firstValue("Location").orElse(""))

      // 3) Attempting to hit internal MLOps/Flywheel API while board-locked MUST return 403 BOARD_SCOPE_LOCKED!
      val forbiddenApi =
          client.send(
              java.net.http.HttpRequest.newBuilder(java.net.URI.create("$base/api/bolivia/v1/flywheel-status"))
                  .header("Cookie", cookieHeader)
                  .GET()
                  .build(),
              java.net.http.HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(403, forbiddenApi.statusCode())
      assertTrue(forbiddenApi.body().contains("BOARD_SCOPE_LOCKED"))

      // 4) Allowed Shared Room multi-player co-shopping + voting + present-members Vaquita Split!
      fun postJson(path: String, body: String): java.net.http.HttpResponse<String> =
          client.send(
              java.net.http.HttpRequest.newBuilder(java.net.URI.create("$base$path"))
                  .header("Cookie", cookieHeader)
                  .header("Origin", base)
                  .header("Content-Type", "application/json")
                  .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body))
                  .build(),
              java.net.http.HttpResponse.BodyHandlers.ofString(),
          )

      val created =
          postJson(
              "/api/bolivia/v1/shared-rooms/create",
              """{"titleEs":"Sala Directorio SCZ","city":"SCZ","fallbackDisplayName":"Guillermo","fallbackEmail":"guillermo@9corps.com"}""",
          )
      assertEquals(200, created.statusCode())
      val room1 = json.decodeFromString<SharedRoomSnapshotDto>(created.body())
      assertTrue(room1.roomId.startsWith("dir-"))
      assertEquals(1, room1.participants.size)

      val joined =
          postJson(
              "/api/bolivia/v1/shared-rooms/join",
              """{"roomId":"${room1.roomId}","fallbackDisplayName":"Alejandro","fallbackEmail":"alejandro@9corps.com"}""",
          )
      assertEquals(200, joined.statusCode())
      val room2 = json.decodeFromString<SharedRoomSnapshotDto>(joined.body())
      assertEquals(2, room2.participants.size)

      // Turn 1 by Guillermo -> Churrasco basket
      val turn1 =
          postJson(
              "/api/bolivia/v1/shared-rooms/turn",
              """{"roomId":"${room1.roomId}","city":"SCZ","messageText":"Churrasco para 10 personas máximo 650 Bs","fallbackDisplayName":"Guillermo","fallbackEmail":"guillermo@9corps.com"}""",
          )
      assertEquals(200, turn1.statusCode())
      val roomAfterT1 = json.decodeFromString<SharedRoomSnapshotDto>(turn1.body())
      val agentMsg1 = roomAfterT1.messages.last { it.role == "agent" }
      assertNotNull(agentMsg1.turn)
      assertTrue(agentMsg1.turn!!.spokenBriefEs.isNotBlank())
      assertTrue(agentMsg1.turn!!.spokenBriefEs.length <= 260)
      assertFalse(agentMsg1.turn!!.spokenBriefEs.contains("**"))

      // Turn 2 by Alejandro -> Incremental patch on the SAME shared room basket!
      val turn2 =
          postJson(
              "/api/bolivia/v1/shared-rooms/turn",
              """{"roomId":"${room1.roomId}","city":"SCZ","messageText":"agrega 2 arroz 1 kg y activa tarjeta BMSC","fallbackDisplayName":"Alejandro","fallbackEmail":"alejandro@9corps.com"}""",
          )
      assertEquals(200, turn2.statusCode())
      val roomAfterT2 = json.decodeFromString<SharedRoomSnapshotDto>(turn2.body())
      assertTrue(roomAfterT2.messages.any { it.senderEmail == "alejandro@9corps.com" })

      // Live Voting by both directors
      val vote1 =
          postJson(
              "/api/bolivia/v1/shared-rooms/vote",
              """{"roomId":"${room1.roomId}","targetKey":"combo:gift_combo_1","labelEs":"Combo Café Casaideas","fallbackDisplayName":"Guillermo","fallbackEmail":"guillermo@9corps.com"}""",
          )
      assertEquals(200, vote1.statusCode())
      val vote2 =
          postJson(
              "/api/bolivia/v1/shared-rooms/vote",
              """{"roomId":"${room1.roomId}","targetKey":"combo:gift_combo_1","labelEs":"Combo Café Casaideas","fallbackDisplayName":"Alejandro","fallbackEmail":"alejandro@9corps.com"}""",
          )
      assertEquals(200, vote2.statusCode())
      val votedRoom = json.decodeFromString<SharedRoomSnapshotDto>(vote2.body())
      assertEquals(2, votedRoom.votes.first { it.targetKey == "combo:gift_combo_1" }.count)

      // Auto-Vaquita among real present room members (exact centavo conservation!)
      val splitResp =
          postJson(
              "/api/bolivia/v1/shared-rooms/split",
              """{"roomId":"${room1.roomId}","confirmMyShareOnly":false,"fallbackDisplayName":"Guillermo","fallbackEmail":"guillermo@9corps.com"}""",
          )
      assertEquals(200, splitResp.statusCode())
      val splitRoom = json.decodeFromString<SharedRoomSnapshotDto>(splitResp.body())
      val split = splitRoom.liveSplit!!
      assertEquals(2, split.participantCount)
      assertEquals(split.totalAmountMinor, split.shares.sumOf { it.amountMinor })

      // Logout clears board lock cookie
      val logoutResp = postJson("/api/bolivia/v1/auth/corp-sso/logout", "{}")
      assertEquals(200, logoutResp.statusCode())
      assertTrue(
          logoutResp.headers().allValues("Set-Cookie").any {
            it.startsWith("zensy_bolivia_board_lock=") && it.contains("Max-Age=0")
          })
    } finally {
      srv.stop()
      tmpDist.toFile().deleteRecursively()
    }
  }

  @Test
  fun `v28 holistic multi-turn engine enforces solo supermercado without market leaks, maximizes full budget to 96-100 percent across turns, and honors store locks`() {
    val ws = BoliviaAiWorkspaceService()
    val conv = ws.conversationAndBlocksEngine

    // 1) Multi-turn Meal Plan: Start normal -> Turn 2 "Solo supermercado" -> Turn 3 "Usa toda la plata que te pedí"
    val uidMeal = UserId("usr_v28_holistic_meal")
    val t1 =
        conv.handleCleanAgentConversationTurn(
            userId = uidMeal,
            city = BoliviaCityCode.SCZ,
            messageText = "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos",
        )
    assertEquals("MEAL_BUDGET_PLAN", t1.cardKind)
    assertTrue(t1.mealPlan!!.freshMarketEnvelope.enabled)

    // Turn 2: Natural phrasing "Solo supermercado" (previously missed and leaked Mercado Abasto!)
    val t2 =
        conv.handleCleanAgentConversationTurn(
            userId = uidMeal,
            city = BoliviaCityCode.SCZ,
            messageText = "Solo supermercado",
        )
    assertEquals("HOUSEHOLD_MEAL_PLAN", t2.intentKind)
    assertEquals("MEAL_BUDGET_PLAN", t2.cardKind)
    val mp2 = t2.mealPlan!!
    assertEquals(7, mp2.daysCount)
    assertEquals(4, mp2.peopleCount)
    assertEquals(150_000L, mp2.budgetTargetMinor)
    assertFalse(mp2.freshMarketEnvelope.enabled, "Solo supermercado must disable freshMarketEnvelope")
    assertEquals(0L, mp2.freshMarketEnvelope.reservedMinor)
    assertEquals("", mp2.freshMarketEnvelope.marketNameEs, "Must NEVER populate Mercado Abasto when disabled")
    assertFalse(t2.replyTextEs.contains("Abasto", ignoreCase = true), "Reply must not mention Mercado Abasto")

    // Turn 3: "Usa toda la plata que te pedí" -> remembers 7 days, 4 people, Bs 1500, solo supermercado AND packs to 96%-100%!
    val t3 =
        conv.handleCleanAgentConversationTurn(
            userId = uidMeal,
            city = BoliviaCityCode.SCZ,
            messageText = "Usa toda la plata que te pedí",
        )
    assertEquals("HOUSEHOLD_MEAL_PLAN", t3.intentKind)
    assertEquals("MEAL_BUDGET_PLAN", t3.cardKind)
    val mp3 = t3.mealPlan!!
    assertEquals(7, mp3.daysCount)
    assertEquals(4, mp3.peopleCount)
    assertEquals(150_000L, mp3.budgetTargetMinor)
    assertFalse(mp3.freshMarketEnvelope.enabled, "Solo supermercado constraint must persist across turns")
    assertEquals("", mp3.freshMarketEnvelope.marketNameEs)
    assertTrue(mp3.budgetSatisfied)
    assertTrue(
        mp3.combinedHouseholdTotalMinor in 144_000L..150_000L,
        "Expected full-budget utilization 96%-100% of Bs 1500 (144000..150000), got ${mp3.combinedHouseholdTotalMinor}",
    )
    assertTrue(t3.appliedPatchesEs.any { it.contains("%") || it.contains("presupuesto", ignoreCase = true) })

    // 2) Shopping Basket / Churrasco: Turn 1 budget -> Turn 2 "Usa toda la plata que te pedí y solo en Hipermaxi"
    val uidChur = UserId("usr_v28_holistic_churrasco")
    val c1 =
        conv.handleCleanAgentConversationTurn(
            userId = uidChur,
            city = BoliviaCityCode.SCZ,
            messageText = "Churrasco para 10 personas con 650 bolivianos",
        )
    assertEquals("BASKET_PLAN", c1.cardKind)

    val c2 =
        conv.handleCleanAgentConversationTurn(
            userId = uidChur,
            city = BoliviaCityCode.SCZ,
            messageText = "Usa toda la plata que te pedí y solo en Hipermaxi",
        )
    assertEquals("BASKET_PLAN", c2.cardKind)
    val bp2 = c2.basketPlan!!
    assertEquals("hipermaxi", bp2.bestSingleStore?.merchantId)
    val churTotal = bp2.bestSingleStore!!.effectiveTotalAfterPerksMinor
    assertTrue(
        churTotal in 62_400L..65_000L,
        "Expected Churrasco full-budget utilization 96%-100% of Bs 650 (62400..65000), got $churTotal",
    )

    // 3) Fresh open-ended supermarket budget purchase: "Quiero hacer compras en el supermercado con 800 bolivianos, solo supermercado y usa toda la plata"
    val openShop =
        conv.handleCleanAgentConversationTurn(
            userId = UserId("usr_v28_open_super"),
            city = BoliviaCityCode.SCZ,
            messageText = "Quiero hacer compras en el supermercado con 800 bolivianos, solo supermercado y usa toda la plata",
        )
    assertEquals("BASKET_PLAN", openShop.cardKind)
    val openPlan = openShop.basketPlan!!
    assertTrue(openPlan.lines.size >= 8, "Expected rich multi-item supermarket basket, got ${openPlan.lines.size}")
    assertTrue(openPlan.unpricedItemNamesEs.isEmpty(), "Expected 0 unpriced/feria items in 100% supermarket basket")
    val openTotal = openPlan.bestSingleStore!!.effectiveTotalAfterPerksMinor
    assertTrue(
        openTotal in 76_800L..80_000L,
        "Expected open supermarket basket 96%-100% of Bs 800 (76800..80000), got $openTotal",
    )
    assertFalse(openShop.replyTextEs.contains("feria o tienda", ignoreCase = true))

    // 4) Verbatim rawVoiceTranscript rescues constraints even if voice LLM tool call passed a short snippet!
    val uidVoice = UserId("usr_v28_voice_rescue")
    conv.handleCleanAgentConversationTurn(
        userId = uidVoice,
        city = BoliviaCityCode.SCZ,
        messageText = "Menú semanal para 4 personas con 1500 bolivianos",
    )
    val rescued =
        conv.handleCleanAgentConversationTurn(
            userId = uidVoice,
            city = BoliviaCityCode.SCZ,
            messageText = "Ajustar compras",
            rawVoiceTranscript = "Solo supermercado y usa toda la plata que te pedí",
        )
    assertEquals("MEAL_BUDGET_PLAN", rescued.cardKind)
    assertFalse(rescued.mealPlan!!.freshMarketEnvelope.enabled)
    assertTrue(
        rescued.mealPlan!!.combinedHouseholdTotalMinor in 144_000L..150_000L,
        "rawVoiceTranscript rescue must enforce solo supermercado + full budget, got ${rescued.mealPlan!!.combinedHouseholdTotalMinor}",
    )

    // 5) Real ElevenLabs scribe_realtime space-thousands ("1 500 bolivianos") & Spanish number words ("mil quinientos", "cuatro personas", "utilizando la totalidad")
    val asrSpaceTurn =
        conv.handleCleanAgentConversationTurn(
            userId = UserId("usr_v28_asr_space"),
            city = BoliviaCityCode.SCZ,
            messageText = "Ármame un menú familiar para cuatro personas por una semana con 1 500 bolivianos, solo supermercado.",
        )
    assertEquals(150_000L, asrSpaceTurn.mealPlan!!.budgetTargetMinor)
    assertEquals(4, asrSpaceTurn.mealPlan!!.peopleCount)
    assertFalse(asrSpaceTurn.mealPlan!!.freshMarketEnvelope.enabled)

    val spanishWordsTurn =
        conv.handleCleanAgentConversationTurn(
            userId = UserId("usr_v28_spanish_words"),
            city = BoliviaCityCode.SCZ,
            messageText =
                "Menú semanal para cuatro personas con un presupuesto de mil quinientos bolivianos, comprando únicamente en supermercado, sin mercado ni feria, y utilizando la totalidad de los mil quinientos bolivianos.",
        )
    assertEquals(150_000L, spanishWordsTurn.mealPlan!!.budgetTargetMinor)
    assertEquals(4, spanishWordsTurn.mealPlan!!.peopleCount)
    assertFalse(spanishWordsTurn.mealPlan!!.freshMarketEnvelope.enabled)
    assertTrue(
        spanishWordsTurn.mealPlan!!.combinedHouseholdTotalMinor in 144_000L..150_000L,
        "Spanish words 'mil quinientos' + 'utilizando la totalidad' must pack to 144000..150000, got ${spanishWordsTurn.mealPlan!!.combinedHouseholdTotalMinor}",
    )
  }

  @Test
  fun `v29 room decor follow-ups produce distinct headlines, store scopes, budget caps, lighting-textile picks, and real search URLs`() {
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr_v29_room_followups")
    val tinyJpg =
        "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAAAAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AVN//2Q=="

    val initial =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quisiera sillas que combinen con mi sala",
            imageDataUrl = tinyJpg,
            attachmentKind = "VISUAL_CONCIERGE",
        )
    assertEquals("LIFESTYLE_CONCIERGE", initial.cardKind)
    val initialPlan = initial.lifestylePlan!!
    assertTrue(
        initialPlan.recommendations.all { url ->
          val u = url.officialUrl
          val isValidDeep =
              u.contains("/p") ||
                  u.contains("?_q=") ||
                  u.contains("/search/") ||
                  u.endsWith(".html") ||
                  u.contains("/categorias-fragancias") ||
                  u.contains("?q=")
          val isBrokenLegacy =
              u.contains("cosmet.com.bo/catalogsearch") ||
                  u.contains("casaideas.com.bo/catalogsearch") ||
                  u.contains("multicenter.com.bo/busqueda")
          isValidDeep && !isBrokenLegacy
        },
        "Every product link must be a verified non-410 product or search URL: ${initialPlan.recommendations.map { it.officialUrl }}",
    )

    // Follow-up 1: <= Bs 550 in Casaideas & Multicenter (must exclude Dismac and enforce <= 55_000!)
    val budgetTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quisiera sillas que combinen con mi sala con tope de 550 bolivianos en Casaideas y Multicenter",
        )
    assertEquals("LIFESTYLE_CONCIERGE", budgetTurn.cardKind)
    val budgetPlan = budgetTurn.lifestylePlan!!
    assertEquals(55_000L, budgetPlan.budgetTargetMinor)
    assertTrue(budgetPlan.headlineEs.contains("550"), "Headline must mention Bs 550 cap: ${budgetPlan.headlineEs}")
    assertTrue(
        budgetPlan.recommendations.all { it.merchantId in setOf("casaideas", "multicenter") },
        "Store filter must scope to Casaideas & Multicenter, got: ${budgetPlan.recommendations.map { it.merchantId }}",
    )
    assertTrue(
        budgetPlan.recommendations.all { it.priceMinor <= 55_000L },
        "All recommendations must respect <= Bs 550 cap, got: ${budgetPlan.recommendations.map { it.titleEs to it.priceMinor }}",
    )

    // Follow-up 2: Lamps, cushions & side tables in Casaideas & Multicenter (must switch to decor items, NOT repeat chairs!)
    val decorTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quisiera lámparas, cojines y mesa auxiliar que combinen con mi sala cálida en Casaideas y Multicenter",
        )
    assertEquals("LIFESTYLE_CONCIERGE", decorTurn.cardKind)
    val decorPlan = decorTurn.lifestylePlan!!
    assertTrue(
        decorPlan.headlineEs.contains("Lámparas", ignoreCase = true),
        "Lighting/textile follow-up must have dedicated decor headline, got: ${decorPlan.headlineEs}",
    )
    assertTrue(
        decorPlan.recommendations.any { it.categoryLabelEs.contains("Ilumin", true) || it.titleEs.contains("Lámpara", true) },
        "Lighting follow-up must include lamps: ${decorPlan.recommendations.map { it.titleEs }}",
    )
    assertTrue(
        decorPlan.recommendations.any { it.titleEs.contains("Cojines", true) || it.titleEs.contains("Mesa Auxiliar", true) },
        "Lighting/textile follow-up must include cushions or side tables: ${decorPlan.recommendations.map { it.titleEs }}",
    )
    assertTrue(
        decorPlan.recommendations.map { it.offerId } != budgetPlan.recommendations.map { it.offerId },
        "Budget chairs follow-up and lighting/cushions follow-up must NEVER return identical product lists!",
    )

    // Follow-up 3: Industrial style with caramel leather in Multicenter & Dismac
    val indTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quisiera sillas estilo industrial moderno en cuero caramelo y negro para mi sala en Multicenter y Dismac",
        )
    assertEquals("LIFESTYLE_CONCIERGE", indTurn.cardKind)
    val indPlan = indTurn.lifestylePlan!!
    assertTrue(
        indPlan.headlineEs.contains("Industrial", ignoreCase = true),
        "Industrial follow-up must reflect Industrial style in headline: ${indPlan.headlineEs}",
    )
    assertTrue(
        indPlan.recommendations.all { it.merchantId in setOf("multicenter", "dismac") },
        "Industrial follow-up must scope to Multicenter & Dismac, got: ${indPlan.recommendations.map { it.merchantId }}",
    )
    assertTrue(
        indPlan.headlineEs != budgetPlan.headlineEs && indPlan.headlineEs != decorPlan.headlineEs,
        "All 3 follow-ups must yield distinct headlines",
    )
  }

  @Test
  fun `v30 local market verticals handle A3 egXservicios home repair, C1 direct WhatsApp 0pct vs app arbitrage, and C2 office pension single-QR consolidation`() {
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr_v30_local_market")
    val tinyJpg =
        "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAAAAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AVN//2Q=="

    // A3: Home Repair Photo Diagnosis -> Multicenter/Ferrotodo/elgenioX parts + egXTurbo + egXservicios
    val repairTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Se está goteando el sifón debajo de mi lavaplatos, cotiza repuesto y técnico egXservicios",
            imageDataUrl = tinyJpg,
            attachmentKind = "HOME_REPAIR",
        )
    assertEquals("HOME_REPAIR_DIAGNOSIS", repairTurn.cardKind)
    val repair = repairTurn.homeRepairPlan!!
    assertEquals("PLOMERIA", repair.category)
    assertTrue(repair.hasUploadedPhoto)
    assertTrue(repair.parts.size >= 3)
    assertTrue(
        repair.parts.all { p ->
          val u = p.officialSearchUrl
          (u.contains("?q=") || u.contains("?_q=") || u.contains("?s=")) &&
              !u.contains("ferrotodo.com.bo") &&
              !u.contains("multicenter.com.bo/busqueda")
        },
        "Home repair parts must use verified live store search URLs: ${repair.parts.map { it.officialSearchUrl }}",
    )
    assertEquals(1_200L, repair.egxTurboDeliveryFeeMinor)
    assertTrue(repair.completeSolutionTotalMinor == repair.partsSubtotalMinor + repair.egxTurboDeliveryFeeMinor + repair.technician.flatLaborFeeMinor)
    assertTrue(repair.technician.verifiedQrTitular.contains("EGXSERVICIOS"))

    // C1: Direct WhatsApp Delivery 0% commission vs App (+22% markup) + Moto Yango Delivery + Anti-Quishing QR
    val directTurn =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Quiero pedir un combo familiar de pollo a la brasa para 4 por WhatsApp directo sin comisión de app y compararlo con PedidosYa y moto Yango Delivery",
        )
    assertEquals("DIRECT_MERCHANT_ORDER", directTurn.cardKind)
    val direct = directTurn.directMerchantOrder!!
    assertEquals(3, direct.channels.size)
    val appQuote = direct.channels.first { it.channelId == "APP_TRADICIONAL" }
    val winnerQuote = direct.channels.first { it.winner }
    assertTrue(winnerQuote.totalMinor < appQuote.totalMinor, "Direct channel must beat inflated delivery app")
    assertEquals(appQuote.totalMinor - winnerQuote.totalMinor, direct.netSavingVsAppMinor)
    assertTrue(direct.officialSimpleQrPayload.contains(direct.expectedLegalTitular.replace(" ", "_")))
    assertTrue(direct.impostorSimpleQrPayload.contains("JUAN_PEREZ"))

    // C2: Office Pension Group Order -> kitchen consolidation, >=5 free delivery, exact Vaquita centavo conservation, multi-turn add!
    val pension1 =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Armemos el pedido de almuerzo de pensión para la oficina, somos 6 compañeros con 1 solo pedido y 1 solo QR",
        )
    assertEquals("OFFICE_PENSION_ORDER", pension1.cardKind)
    val p1 = pension1.officePensionOrder!!
    assertEquals(6, p1.diners.size)
    assertTrue(p1.freeDeliveryUnlocked)
    assertEquals(0L, p1.deliveryFeeMinor)
    assertEquals(p1.totalOrderMinor, p1.organizerShareMinor + p1.baseShareMinor * (p1.diners.size - 1))
    assertEquals(6, p1.kitchenSummary.filter { it.categoryEs == "Sopas" }.sumOf { it.totalQuantity })
    assertEquals(6, p1.kitchenSummary.filter { it.categoryEs == "Segundos" }.sumOf { it.totalQuantity })

    // Multi-turn incremental addition to active office pension order
    val pension2 =
        ws.handleCleanAgentTurn(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            messageText = "Súmame 1 almuerzo dieta pechuga grillé con sopa de maní para Carlos",
        )
    assertEquals("OFFICE_PENSION_ORDER", pension2.cardKind)
    val p2 = pension2.officePensionOrder!!
    assertEquals(7, p2.diners.size)
    assertTrue(p2.diners.any { it.dinerNameEs.equals("Carlos", ignoreCase = true) })
    assertEquals(p2.totalOrderMinor, p2.organizerShareMinor + p2.baseShareMinor * (p2.diners.size - 1))
  }

  @Test
  fun `v31 E2E audit verifies every follow-up continuation chain, critical 100-prompt routing, and zero AI slop`() {
    val ws = BoliviaAiWorkspaceService()
    val bannedEmojis = listOf("🔄", "📈", "🛡️", "🥤", "🛵")

    fun assertZeroSlop(turn: CleanAgentTurnResponseDto) {
      assertFalse(turn.replyTextEs.contains("**"), "Reply must not contain raw markdown **: ${turn.replyTextEs}")
      assertFalse(turn.replyTextEs.contains("(regla SB-16)"), "Reply must not leak internal code (regla SB-16): ${turn.replyTextEs}")
      for (em in bannedEmojis) {
        assertFalse(turn.replyTextEs.contains(em), "Reply must not contain decorative emoji $em: ${turn.replyTextEs}")
        assertTrue(turn.suggestedFollowUps.none { it.labelEs.contains(em) }, "Follow-up label must not contain emoji $em")
      }
      turn.mealPlan?.days?.forEach { d ->
        assertFalse(d.dinnerEs.contains("🛵"), "Meal day dinner must not contain emoji slop: ${d.dinnerEs}")
      }
    }

    // 1) REFILL_RADAR -> Farmaclub follow-up on fresh session must route to pharmacy BASKET_PLAN with FARMACLUB_10 active!
    val uid1 = UserId("usr_v31_refill")
    val refillTurn = ws.handleCleanAgentTurn(uid1, BoliviaCityCode.SCZ, "Revisar mi botiquín crónico familiar 28 días")
    assertEquals("REFILL_RADAR", refillTurn.cardKind)
    assertZeroSlop(refillTurn)
    val farmaclubFollowUp = refillTurn.suggestedFollowUps.first { it.labelEs.contains("Farmaclub", true) }
    val refillQuoteTurn = ws.handleCleanAgentTurn(uid1, BoliviaCityCode.SCZ, farmaclubFollowUp.promptEs)
    assertEquals("BASKET_PLAN", refillQuoteTurn.cardKind)
    assertTrue("FARMACLUB_10" in refillQuoteTurn.activePerks, "Farmaclub perk must be active: ${refillQuoteTurn.activePerks}")
    assertZeroSlop(refillQuoteTurn)

    // 2) BASKET_PLAN -> "Cambiar Arroz 1 kg a formato familiar" follow-up must upgrade to 5 kg!
    val uid2 = UserId("usr_v31_familiar")
    val smallBasket = ws.handleCleanAgentTurn(uid2, BoliviaCityCode.SCZ, "Quiero comprar 1 arroz 1 kg y 1 aceite 900 ml")
    assertEquals("BASKET_PLAN", smallBasket.cardKind)
    val familiarFu = smallBasket.suggestedFollowUps.first { it.labelEs.contains("formato familiar", true) }
    val upgradedTurn = ws.handleCleanAgentTurn(uid2, BoliviaCityCode.SCZ, familiarFu.promptEs)
    assertEquals("PATCH_BASKET", upgradedTurn.intentKind)
    assertTrue(
        upgradedTurn.basketPlan!!.lines.any { it.requestedQuery.contains("5 kg", true) || it.requestedQuery.contains("2 L", true) },
        "Familiar format patch must upgrade rice/oil size, got: ${upgradedTurn.basketPlan!!.lines.map { it.requestedQuery }}",
    )
    assertZeroSlop(upgradedTurn)

    // 3) BASKET_PLAN -> "Pedir todo en 1 sola tienda: Hipermaxi" follow-up must lock merchant without wiping basket!
    val uid3 = UserId("usr_v31_single_store")
    val hybridTurn = ws.handleCleanAgentTurn(uid3, BoliviaCityCode.SCZ, "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 leche PIL y 1 arroz 5 kg")
    assertEquals("BASKET_PLAN", hybridTurn.cardKind)
    val singleStoreTurn = ws.handleCleanAgentTurn(uid3, BoliviaCityCode.SCZ, "Prefiero comprar toda mi lista en un solo pedido en Hipermaxi")
    assertEquals("BASKET_PLAN", singleStoreTurn.cardKind)
    assertEquals("hipermaxi", singleStoreTurn.basketPlan!!.bestSingleStore?.merchantId)
    assertTrue(singleStoreTurn.basketPlan!!.lines.size >= 3, "Active basket items must be preserved when locking to 1 store")

    // 4) MEAL_BUDGET_PLAN -> 100% Supermercado -> "Tengo tarjeta BMSC" MUST preserve MEAL_BUDGET_PLAN & stop re-offering BMSC!
    val uid4 = UserId("usr_v31_meal_bmsc")
    val meal1 = ws.handleCleanAgentTurn(uid4, BoliviaCityCode.SCZ, "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos")
    assertEquals("MEAL_BUDGET_PLAN", meal1.cardKind)
    val meal2 = ws.handleCleanAgentTurn(uid4, BoliviaCityCode.SCZ, "Solo supermercado, sin mercado ni feria")
    assertEquals("MEAL_BUDGET_PLAN", meal2.cardKind)
    assertFalse(meal2.mealPlan!!.freshMarketEnvelope.enabled)
    val meal3 = ws.handleCleanAgentTurn(uid4, BoliviaCityCode.SCZ, "Tengo tarjeta BMSC")
    assertEquals("MEAL_BUDGET_PLAN", meal3.cardKind, "Applying BMSC perk must preserve MEAL_BUDGET_PLAN, not destroy it!")
    assertTrue("BMSC_SUPER_10" in meal3.activePerks)
    assertTrue(meal3.suggestedFollowUps.none { it.labelEs.contains("BMSC", true) }, "Must not keep suggesting BMSC once active")
    assertZeroSlop(meal3)

    // 5) PERFUME_SOMMELIER -> Cosmet gift <= Bs 220 follow-up must build multi-item + hero combos strictly <= Bs 220!
    val uid5 = UserId("usr_v31_cosmet_gift")
    val perfTurn = ws.handleCleanAgentTurn(uid5, BoliviaCityCode.SCZ, "Quisiera ver perfumes parecidos a Sauvage cítrico amaderado en Cosmet y Dismac")
    assertEquals("LIFESTYLE_CONCIERGE", perfTurn.cardKind)
    assertZeroSlop(perfTurn)
    val cosmetGiftFu = perfTurn.suggestedFollowUps.first { it.labelEs.contains("Cosmet", true) }
    val cosmetGiftTurn = ws.handleCleanAgentTurn(uid5, BoliviaCityCode.SCZ, cosmetGiftFu.promptEs)
    assertEquals("LIFESTYLE_CONCIERGE", cosmetGiftTurn.cardKind)
    assertEquals("SECRET_SANTA_GIFT", cosmetGiftTurn.lifestylePlan!!.mode)
    assertTrue(cosmetGiftTurn.lifestylePlan!!.giftCombos.size >= 2, "Must generate >= 2 gift combos in Cosmet <= Bs 220")
    assertTrue(cosmetGiftTurn.lifestylePlan!!.giftCombos.any { it.items.size >= 2 }, "Must include at least one 2-item Cosmet combo <= Bs 220")
    assertTrue(cosmetGiftTurn.lifestylePlan!!.giftCombos.all { it.totalPriceMinor <= 22_000L && it.items.all { i -> i.merchantId == "cosmet" } })
    assertZeroSlop(cosmetGiftTurn)

    // 6) Prompt #087: Embedded SIMPLEQR| inside a natural sentence must trigger WHATSAPP_QR_VERIFIED Anti-Quishing block!
    val uid6 = UserId("usr_v31_100prompts")
    val q87 =
        ws.handleCleanAgentTurn(
            uid6,
            BoliviaCityCode.SCZ,
            "Me mandaron este QR diciendo que es de Hipermaxi por WhatsApp, verifícalo: SIMPLEQR|WA-FAKE-HMX|24000|CARLOS_MAMANI_PERSONAL",
        )
    assertEquals("WHATSAPP_QR_VERIFIED", q87.cardKind)
    assertFalse(q87.whatsappQrBridge!!.verified)
    assertTrue(q87.whatsappQrBridge!!.blockedByAntiQuishing)
    assertZeroSlop(q87)

    // 7) Prompt #077 -> INFLATION_THERMOMETER
    val q77 = ws.handleCleanAgentTurn(uid6, BoliviaCityCode.SCZ, "¿Cuánto subió mi canasta del hogar respecto al mes pasado y cuánto impacto mensual tiene en Bs?")
    assertEquals("INFLATION_THERMOMETER", q77.intentKind)

    // 8) Advisory/diagnostic prompts (#063, #070, #086, #088, #089, #092, #093, #100) must route to HOUSEHOLD_COPILOT_ADVICE, NEVER fake Hipervale!
    val advisoryPrompts =
        listOf(
            "¿Cómo funciona el Hipervale en Zensy y qué pasa si mi compra en caja se pasa del monto del vale?",
            "Mi compra en Hipermaxi sumó Bs 398,50 y uso un Hipervale de Bs 350: ¿cuánto exacto debe decir el QR de diferencia?",
            "Mi medidor de luz CRE/DELAPAZ va en 68 kWh este mes y quiero usar calefactor: ¿qué pasa si paso de 70 kWh con la Tarifa Dignidad?",
            "Vivo en alquiler y la factura de luz CRE/DELAPAZ sale a nombre del dueño: ¿sirve igual para mi Formulario 110?",
            "Si se corta el internet justo cuando pago un QR y queda en estado EN_PROCESO, ¿cómo evita Zensy un cobro doble?",
            "Me ofrecen una heladera a Bs 4.200 al contado o con Bs 300 de inicial y 12 cuotas 'sin interés' de Bs 415: ¿cuál es la TEA real oculta?",
            "Tengo un puesto gremial y recibo pagos por QR en la misma cuenta que uso para mi casa: ¿cómo separo reposición de mercadería del presupuesto familiar?",
            "Hazme un diagnóstico rápido: si uso Zensy cada semana combinando 4 supermercados, feria zonal, crédito 13% SIAT, descuentos BMSC, Hipervale y controlando delivery Yango/PedidosYa, ¿dónde están mis mayores ahorros reales en Bolivia?",
        )
    for ((idx, prompt) in advisoryPrompts.withIndex()) {
      val res = ws.handleCleanAgentTurn(UserId("usr_v31_adv_$idx"), BoliviaCityCode.SCZ, prompt)
      assertEquals("HOUSEHOLD_COPILOT_ADVICE", res.intentKind, "Prompt #$idx should route to HOUSEHOLD_COPILOT_ADVICE, got ${res.intentKind}: $prompt")
      assertZeroSlop(res)
    }
  }

  @Test
  fun `v39 live polite Cosmet Multicenter and Casaideas adapters convert USD parse verified permalinks filter noise and rank exact detected bottle first`() {
    var capturedCasaideasBody = ""
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/cosmet/suggest") { ex ->
      val body =
          """[
            {"type":"product","title":"LE CORRECTEUR DE CHANEL CONCEALER","url":"https://www.cosmet.com.bo/le-correcteur-chanel-11.html","price":"<span data-price-amount=\"48\">${'$'}48,00</span>"},
            {"type":"product","title":"BLOND ABSOLU CICAFLASH KERASTASE","url":"https://www.cosmet.com.bo/blond-absolu-cicaflash-22.html","price":"<span data-price-amount=\"54\">${'$'}54,00</span>"},
            {"type":"product","title":"SAUVAGE SHOWER GEL 200ML","url":"https://www.cosmet.com.bo/sauvage-shower-gel-33.html","price":"<span data-price-amount=\"65\">${'$'}65,00</span>"},
            {"type":"product","title":"BLEU DE CHANEL EDP 100ML","url":"https://www.cosmet.com.bo/bleu-chanel-191ch21.html","price":"<span class=\"price-wrapper\" data-price-amount=\"153\"><span class=\"price\">${'$'}153,00</span></span>"}
          ]""".toByteArray(Charsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/multicenter/vtex") { ex ->
      val body =
          """[
            {
              "productId":"901",
              "productName":"Raqueta lampara GS10 mata mosquito",
              "linkText":"raqueta-lampara-gs10",
              "categories":["/Camping/"],
              "items":[{"sellers":[{"commertialOffer":{"Price":85,"AvailableQuantity":9,"IsAvailable":true}}]}]
            },
            {
              "productId":"455",
              "productName":"Silla poltrona de comedor daisy beige",
              "linkText":"silla-poltrona-de-comedor-daisy-beige",
              "categories":["/Muebles/Living/"],
              "items":[{"sellers":[{"commertialOffer":{"Price":1849,"AvailableQuantity":5,"IsAvailable":true}}]}]
            }
          ]""".toByteArray(Charsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/casaideas/search") { ex ->
      capturedCasaideasBody = ex.requestBody.bufferedReader(Charsets.UTF_8).readText()
      val body =
          """{
            "hits":{
              "hits":[
                {"_source":{"productid":"7701","productname":"ALFOMBRA DE BAÑO DISEÑO","price":"79.00","status":"ENABLED","productqty":8,"category":"Baño"}},
                {"_source":{"productid":"9120","productname":"COJIN BOUCLE ARENA","price":"89.90","status":"ENABLED","productqty":12,"category":"Living y Sala de Estar"}}
              ]
            }
          }""".toByteArray(Charsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.start()
    try {
      val port = server.address.port
      val comparator =
          PoliteBoliviaMultiMarketComparator(
              enableLiveMarkets = true,
              dismacGraphQlUrl = "http://127.0.0.1:$port/dismac-empty",
              cosmetSuggestUrl = "http://127.0.0.1:$port/cosmet/suggest",
              multicenterVtexSearchUrl = "http://127.0.0.1:$port/multicenter/vtex",
              casaideasSearchApiUrl = "http://127.0.0.1:$port/casaideas/search",
          )

      // 1) Cosmet: USD 153 * 11.68 (Zensy flexible FX baseline) = Bs 1.787,04 (178_704 minor), concealer / hair-mask / shower-gel filtered out!
      val cosmetOffers = comparator.queryCosmetLivePolite(BoliviaCityCode.SCZ, "Bleu Chanel", fragrancesOnly = true)
      assertEquals(1, cosmetOffers.size, "Only real fragrance matching query should survive, got: $cosmetOffers")
      assertEquals(178_704L, cosmetOffers[0].priceMinor)
      assertEquals("https://www.cosmet.com.bo/bleu-chanel-191ch21.html", cosmetOffers[0].officialProductUrl)
      assertTrue(cosmetOffers[0].attributesBadgeEs.contains("USD 153.00"))
      assertTrue(cosmetOffers[0].attributesBadgeEs.contains("TC 11,68"))
      assertFalse(cosmetOffers[0].attributesBadgeEs.contains("${6},${96}"))

      // 2) Multicenter: VTEX /p permalink + mosquito-racket noise filtered out!
      val mltOffers = comparator.queryMulticenterLivePolite(BoliviaCityCode.SCZ, "poltrona", roomDecorOnly = true)
      assertEquals(1, mltOffers.size, "Mosquito racket must be filtered out, got: $mltOffers")
      assertEquals(184_900L, mltOffers[0].priceMinor)
      assertEquals("https://www.multicenter.com/silla-poltrona-de-comedor-daisy-beige/p", mltOffers[0].officialProductUrl)

      // 3) Casaideas: city storeid=60 for SCZ, bath mat filtered out, verified SPA permalink -9120!
      val casOffers = comparator.queryCasaideasLivePolite(BoliviaCityCode.SCZ, "cojin", roomDecorOnly = true)
      assertTrue(capturedCasaideasBody.contains("\"storeid\":60"), "SCZ must pass storeid 60, got: $capturedCasaideasBody")
      assertEquals(1, casOffers.size, "Bath mat must be filtered out, got: $casOffers")
      assertEquals(8_990L, casOffers[0].priceMinor)
      assertEquals("https://www.casaideas.com.bo/living-y-sala-de-estar/cojin-boucle-arena-9120", casOffers[0].officialProductUrl)

      // 4) Concierge engine end-to-end ranks exact detected bottle #1 with verified Cosmet permalink
      val brain = OpenAiAndClaudeShoppingBrainAdapter(openAiApiKey = "", anthropicApiKey = "", geminiApiKey = "")
      val engine = BoliviaLifestyleVisualAndGiftConciergeEngine(comparator, brain)
      val perfOutcome =
          engine.analyzeAndRecommend(
              city = BoliviaCityCode.SCZ,
              rawText = "Quisiera ver perfumes parecidos a Bleu de Chanel en Cosmet",
              allowLiveDismac = true,
          ) as LifestyleRoutingOutcome.Handled
      assertTrue(perfOutcome.plan.recommendations.isNotEmpty())
      assertEquals("https://www.cosmet.com.bo/bleu-chanel-191ch21.html", perfOutcome.plan.recommendations.first().officialUrl)
      assertTrue(
          perfOutcome.plan.recommendations.none {
            it.officialUrl.contains("cosmet.com.bo/catalogsearch") ||
                it.officialUrl.contains("casaideas.com.bo/catalogsearch") ||
                it.officialUrl.contains("multicenter.com.bo/busqueda")
          },
      )

      // 5) Room decor concierge uses live Multicenter /p and Casaideas -9120 permalinks!
      val roomOutcome =
          engine.analyzeAndRecommend(
              city = BoliviaCityCode.SCZ,
              rawText = "Quisiera poltronas y cojines que combinen con mi sala en Multicenter y Casaideas",
              allowLiveDismac = true,
          ) as LifestyleRoutingOutcome.Handled
      val roomUrls = roomOutcome.plan.recommendations.map { it.officialUrl }
      assertTrue(
          roomUrls.any { it == "https://www.multicenter.com/silla-poltrona-de-comedor-daisy-beige/p" },
          "Live Multicenter /p permalink must be surfaced: $roomUrls",
      )
      assertTrue(
          roomUrls.any { it == "https://www.casaideas.com.bo/living-y-sala-de-estar/cojin-boucle-arena-9120" },
          "Live Casaideas -9120 permalink must be surfaced: $roomUrls",
      )
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `v40 ZensyLiveFxRateService fetches live zensy-cfo-trading-desk-api rate, falls back to BCB TCO CSV, rejects deprecated rates below 8 fail-closed, and prices Cosmet dynamically`() {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/cfo/health-ok") { ex ->
      val body =
          """{"status":"ok","service":"zensy-cfo-trading-desk-api","ledgerLatestBcbDate":"2026-12-28","ledgerLatestBcbRate":11.71,"bcbRatesAsOf":"2026-12-28"}"""
              .toByteArray(Charsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/cfo/health-bad-deprecated") { ex ->
      val deprecatedVal = "${6}.${96}"
      val body =
          """{"status":"ok","ledgerLatestBcbDate":"2026-12-28","ledgerLatestBcbRate":$deprecatedVal,"bcbRatesAsOf":"2026-12-28"}"""
              .toByteArray(Charsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/bcb/tco.csv") { ex ->
      val body =
          ("Fecha corte;Vigencia;Tipo;Banco1;Total Bancos\n" +
                  "2026-12-26;2026-12-27 al 2026-12-28;TCO;11,64;11,69\n")
              .toByteArray(Charsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "text/csv; charset=utf-8")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/cosmet/suggest") { ex ->
      val body =
          """[{"type":"product","title":"BLEU DE CHANEL EDP 100ML","url":"https://www.cosmet.com.bo/bleu-chanel-191ch21.html","price":"<span data-price-amount=\"153\">${'$'}153,00</span>"}]"""
              .toByteArray(Charsets.UTF_8)
      ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.start()
    try {
      val port = server.address.port

      // 1) Primary live zensy-cfo-trading-desk-api returns 11.71
      val liveFx =
          ZensyLiveFxRateService(
              enableLiveNetwork = true,
              zensyFxHealthUrl = "http://127.0.0.1:$port/cfo/health-ok",
              bcbTcoCsvUrl = "http://127.0.0.1:$port/bcb/tco.csv",
          )
      val quote = liveFx.currentQuote()
      assertEquals("11.71", quote.rateBobPerUsd)
      assertEquals(11_710_000L, quote.rateMicros)
      assertEquals(117_100L, quote.rateScaled10000)
      assertEquals("zensy-cfo-trading-desk-api", quote.sourceId)
      assertEquals("TC 11,71", quote.shortBadgeEs)

      // 2) Cosmet converts USD 153.00 dynamically at 11.71 -> Bs 1.791,63 (179_163 minor)!
      val comp =
          PoliteBoliviaMultiMarketComparator(
              enableLiveMarkets = true,
              cosmetSuggestUrl = "http://127.0.0.1:$port/cosmet/suggest",
              fxRateService = liveFx,
          )
      val cosmet = comp.queryCosmetLivePolite(BoliviaCityCode.SCZ, "Bleu Chanel", fragrancesOnly = true)
      assertEquals(1, cosmet.size)
      assertEquals(179_163L, cosmet[0].priceMinor)
      assertTrue(cosmet[0].attributesBadgeEs.contains("TC 11,71"))

      // 3) Fail-closed guardrail: if primary returns <= 8.0, reject it and fall back cleanly to BCB TCO CSV (11.69)!
      val guardedFx =
          ZensyLiveFxRateService(
              enableLiveNetwork = true,
              zensyFxHealthUrl = "http://127.0.0.1:$port/cfo/health-bad-deprecated",
              bcbTcoCsvUrl = "http://127.0.0.1:$port/bcb/tco.csv",
          )
      val fallbackQuote = guardedFx.currentQuote()
      assertEquals("11.69", fallbackQuote.rateBobPerUsd)
      assertEquals("bcb-tco-flexible", fallbackQuote.sourceId)
      assertTrue(fallbackQuote.rateMicros > ZensyLiveFxRateService.MIN_VALID_RATE_MICROS)
    } finally {
      server.stop(0)
    }
  }
}
