package com.zensy.bolivia.service

import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.UserId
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
}
