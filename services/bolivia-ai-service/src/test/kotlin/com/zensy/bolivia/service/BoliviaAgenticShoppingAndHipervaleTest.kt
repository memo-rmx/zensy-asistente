package com.zensy.bolivia.service

import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.ProductSafetyCategory
import com.zensy.bolivia.ports.UserId
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class BoliviaAgenticShoppingAndHipervaleTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun `unit price normalizer parses Bolivian volumes, packs, variants and guards mismatches`() {
    val twoL = UnitPriceNormalizer.quote("Coca-Cola Sabor Original 2 L", 1_350L)
    assertEquals(675L, twoL.normalizedUnitPriceMinor) // Bs 6.75 / L
    assertEquals("Bs 6,75/L", twoL.normalizedUnitLabelEs)

    val sixPack = UnitPriceNormalizer.quote("Coca-Cola Original Pack x6 355 ml", 3_150L)
    assertEquals(6, sixPack.presentation.packCount)
    assertEquals(2_130L, sixPack.presentation.totalMeasureValue)
    assertEquals(1_479L, sixPack.normalizedUnitPriceMinor) // 3150 * 1000 / 2130 = 1478.87 -> 1479 HALF_EVEN

    val rice5kg = UnitPriceNormalizer.quote("Arroz Grano de Oro Caisy 5 kg", 4_950L, referenceUnitPriceMinor = 1_150L)
    assertEquals(990L, rice5kg.normalizedUnitPriceMinor)
    assertTrue(rice5kg.formatSavingBadgeEs.contains("Ahorras"), "Expected pack saving badge")

    assertFalse(UnitPriceNormalizer.areVariantsCompatible("Coca-Cola Original 2L", "Coca-Cola Sin Azúcar Zero 2 L"))
    assertFalse(UnitPriceNormalizer.areVariantsCompatible("Pepsi Black 2L", "Pepsi Regular Original 2 L"))
    assertFalse(UnitPriceNormalizer.areVariantsCompatible("Leche PIL Deslactosada", "Leche PIL Entera UHT 946 ml"))
    assertTrue(UnitPriceNormalizer.areVariantsCompatible("Pepsi Black", "Pepsi Black Sin Azúcar 2 L"))

    val warn = UnitPriceNormalizer.sizeMismatchWarning("Coca-Cola 355 ml", "Coca-Cola 2 L")
    assertTrue(warn.contains("presentaciones distintas"))
  }

  @Test
  fun `four supermarkets adapter returns Hipermaxi Fidalga IC Norte Amarket and never lets IC Norte 0 Bs win`() {
    val adapter = PoliteFourSupermarketsCatalogAdapter(enableLiveMarkets = false, sleepOnLiveMissMs = 0L)
    val pepsiComp = adapter.compareFourSupermarkets(BoliviaCityCode.SCZ, "Pepsi Black")
    assertTrue(pepsiComp.hipermaxiOffers.isNotEmpty())
    assertTrue(pepsiComp.fidalgaOffers.isNotEmpty())
    assertTrue(pepsiComp.icNorteOffers.isNotEmpty())
    assertTrue(pepsiComp.amarketOffers.isNotEmpty())

    val icOffer = pepsiComp.icNorteOffers.first()
    assertFalse(icOffer.pricePublicOnWeb)
    assertEquals(0L, icOffer.unitPriceMinor)
    assertNotNull(icOffer.whatsappOrderUrl)
    assertTrue(icOffer.whatsappOrderUrl!!.startsWith("https://wa.me/"))

    val svc = BoliviaAiWorkspaceService()
    val plan =
        svc.planAgenticShoppingBasket(
            userId = UserId("usr_test_ic"),
            city = BoliviaCityCode.SCZ,
            rawPrompt = "3 Pepsi Black",
            allowLlm = false,
        )
    val pepsiLine = plan.lines.first()
    assertTrue(pepsiLine.bestMerchantId != "icnorte", "IC Norte without public price must NEVER win as 0 Bs")
    assertTrue(plan.bestSingleStore?.merchantId != "icnorte")
  }

  @Test
  fun `multi-item voice text hybrid basket routes across 4 supermarkets and pharmacies with smart split and real net cost`() {
    val svc = BoliviaAiWorkspaceService()
    val plan =
        svc.planAgenticShoppingBasket(
            userId = UserId("usr_hybrid_01"),
            city = BoliviaCityCode.SCZ,
            rawPrompt =
                "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar, hazme la lista comparativa y carrito listo",
            allowLlm = false,
        )
    assertEquals("HIBRIDO_CRUZADO", plan.parsedIntent.detectedVerticalRoute)
    assertEquals(4, plan.lines.size)
    assertEquals("SMART_SPLIT_TWO_STORES", plan.recommendedStrategy)
    assertTrue(plan.smartSplit.recommended)
    assertEquals(2, plan.smartSplit.stores.size)
    assertTrue(plan.smartSplit.combinedSiatCredit13Minor > 0L)
    assertTrue(plan.smartSplit.combinedRealNetCostMinor < plan.smartSplit.combinedTotalDeliveredMinor)
    assertTrue(plan.smartSplit.combinedUsdFormatted.startsWith("USD "))
    val sunLine = plan.lines.first { it.requestedQuery.lowercase().contains("bloqueador") }
    assertEquals("CROSS_VERTICAL", sunLine.routedVertical)
    assertTrue(sunLine.crossVerticalSavingEs.isNotEmpty())
  }

  @Test
  fun `occasion budget auto-fitter keeps churrasco for 10 people under Bs 650 and saved lists detect inflation respecting brandLocked`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_occ_01")
    val occ =
        svc.planOccasionShoppingBasket(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            occasion = "churrasco",
            peopleCount = 10,
            maxBudgetMinor = 65_000L,
        )
    assertEquals(65_000L, occ.budgetTargetMinor)
    assertEquals(true, occ.budgetSatisfied)
    val effectiveTotal = occ.bestSingleStore?.totalDeliveredMinor ?: occ.smartSplit.combinedTotalDeliveredMinor
    assertTrue(effectiveTotal <= 65_000L, "Expected total $effectiveTotal <= 65000")

    val saved = svc.listSavedShoppingBaskets(uid)
    assertTrue(saved.isNotEmpty())
    val requoted =
        svc.planAgenticShoppingBasket(
            userId = uid,
            city = BoliviaCityCode.SCZ,
            items =
                listOf(
                    ShoppingBasketItemReq("Leche PIL Entera 946 ml", 2, brandLocked = true, baselineUnitPriceMinor = 650L),
                    ShoppingBasketItemReq("Arroz Caisy 1 kg", 2, brandLocked = false, baselineUnitPriceMinor = 1_000L),
                ),
            allowLlm = false,
        )
    val lockedLine = requoted.lines.first { it.brandLocked }
    assertTrue(lockedLine.antiInflationSubstituteEs.contains("marca fijada"))
    val unlockedLine = requoted.lines.first { !it.brandLocked }
    assertTrue(unlockedLine.antiInflationSubstituteEs.contains("Subió"))
  }

  @Test
  fun `photo to basket blocks restricted Rx medications and requires human confirmation`() {
    val svc = BoliviaAiWorkspaceService()
    val plan =
        svc.photoToShoppingBasket(
            userId = UserId("usr_photo_rx"),
            city = BoliviaCityCode.LPZ,
            imageDataUrl = "",
            hintEs = "Receta médica: 1 amoxicilina 500mg, 1 ibuprofeno 400mg, 1 bloqueador solar",
        )
    assertTrue(plan.parsedIntent.needsHumanConfirmation)
    assertTrue(plan.parsedIntent.blockedRxItems.any { it.lowercase().contains("amoxicilina") })
    assertTrue(plan.lines.none { it.requestedQuery.lowercase().contains("amoxicilina") })
  }

  @Test
  fun `code 128 subset B matches exact ISO 15417 test vector ZHV-2026-0001 checksum 59 and 198 modules with sandbox watermark`() {
    assertEquals(107, Code128SubsetBBarcodeGenerator.PATTERNS.size)
    for (i in 0..105) {
      assertEquals(11, Code128SubsetBBarcodeGenerator.PATTERNS[i].sumOf { it - '0' }, "Pattern $i width != 11")
    }
    assertEquals(13, Code128SubsetBBarcodeGenerator.PATTERNS[106].sumOf { it - '0' })

    val res = Code128SubsetBBarcodeGenerator.generateSvg("ZHV-2026-0001", sandboxDemoWatermark = true)
    assertEquals(59, res.checksumSymbol)
    assertEquals(198, res.totalModules)
    assertTrue(res.sandboxWatermarkIncluded)
    assertTrue(res.svgMarkup.contains(Code128SubsetBBarcodeGenerator.SANDBOX_WATERMARK_TEXT))
    assertTrue(res.svgMarkup.startsWith("<svg "))
  }

  @Test
  fun `hipervale knapsack packs voucher to 95-100 percent and overflow splits exact QR difference with signed viewer read receipt`() {
    val svc = BoliviaAiWorkspaceService()
    val uid = UserId("usr_hv_01")

    // Case A: Under-filled basket -> knapsack packs >= 95% without exceeding Bs 350
    val baseLines =
        listOf(
            HipervaleBasketLineDto("HMX-CC-2L", "Coca-Cola Sabor Original 2 L", 4, 1_350L, 5_400L, "Pasillo 2"),
            HipervaleBasketLineDto("HMX-CAR-1KG", "Corte Parrillero Punta de S 1 kg", 2, 6_800L, 13_600L, "Pasillo 5"),
        )
    val opt = svc.optimizeHipervaleBasket(uid, BoliviaCityCode.SCZ, 350, baseLines)
    assertTrue(opt.optimizedSubtotalMinor <= 35_000L)
    assertTrue(opt.utilizationBps >= 9_500, "Expected utilization >= 95%, got ${opt.utilizationBps} bps")
    assertEquals(0L, opt.extraQrDifferenceMinor)
    assertTrue(opt.addedSuggestions.isNotEmpty())

    // Case B: Overflow basket -> 100% voucher + exact QR difference
    val over = svc.optimizeHipervaleBasket(uid, BoliviaCityCode.SCZ, 150, baseLines)
    assertEquals(15_000L, over.coveredByVoucherMinor)
    assertEquals(4_000L, over.extraQrDifferenceMinor)
    assertEquals(10_000, over.utilizationBps)
    assertEquals(0L, over.unusedForfeitedMinor)

    // Flow B: Issue B2C (Bs 350) & verify signed Zero-App viewer + BOT read receipt + tampered signature block
    val issued =
        svc.issueHipervaleFromBasket(
            userId = uid,
            mode = "B2C_FAMILY_DIASPORA",
            city = BoliviaCityCode.SCZ,
            faceValueBob = 350,
            beneficiaryName = "Mamá en Santa Cruz",
            senderName = "Guillermo",
            aisleChecklist = opt.lines,
        )
    assertEquals("EMITIDO_EN_ESPERA", issued.status)
    assertTrue(issued.maskedCodeDisplay.startsWith("****"))
    assertTrue(issued.barcodeSvg.contains("DEMO / NO VALIDO EN CAJA"))
    assertTrue(issued.whatsappZeroAppShareUrl.startsWith("https://wa.me/"))

    val viewed1 = svc.viewSignedHipervalePublic(issued.viewerToken)
    assertTrue(viewed1.valid)
    assertEquals("ABIERTO_POR_BENEFICIARIO", viewed1.status)
    assertTrue(viewed1.firstOpenRecordedNow)
    assertTrue(viewed1.openedByBeneficiaryAtBotIso.endsWith("-04:00"))

    val viewed2 = svc.viewSignedHipervalePublic(issued.viewerToken)
    assertFalse(viewed2.firstOpenRecordedNow)
    assertEquals(viewed1.openedByBeneficiaryAtBotIso, viewed2.openedByBeneficiaryAtBotIso)

    assertThrows<SecurityException> {
      svc.viewSignedHipervalePublic(issued.viewerToken.dropLast(3) + "XXX")
    }
    // B2C min is Bs 300; B2B min is Bs 50
    assertThrows<IllegalArgumentException> {
      svc.issueHipervaleFromBasket(uid, "B2C_FAMILY_DIASPORA", BoliviaCityCode.SCZ, 100, "A", "B")
    }
    val b2b = svc.issueHipervaleFromBasket(uid, "B2B_CORPORATE_BONO", BoliviaCityCode.SCZ, 100, "Colaborador", "Empresa")
    assertEquals(100, b2b.faceValueBob)

    // Invariant: ALL_24_TOOLS untouched!
    assertEquals(24, BoliviaAgentToolRegistry.ALL_24_TOOLS.size)
  }

  @Test
  fun `http bridge exposes shopping copilot, four supermarkets and no-store signed hipervale viewer`() {
    val svc = BoliviaAiWorkspaceService()
    val token = "test-bearer-token-shopping-hipervale-01"
    val srv = BoliviaAiHttpBridgeServer(service = svc, port = 0, sandboxSessionToken = token)
    val port = srv.start()
    val client = HttpClient.newHttpClient()
    try {
      // 1. Public 4-supermarket compare
      val cmpResp =
          client.send(
              HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port/api/bolivia/v1/catalog/supermarket-compare?city=SCZ&q=coca"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, cmpResp.statusCode())
      val cmpJson = json.parseToJsonElement(cmpResp.body()).jsonObject
      assertTrue(cmpJson["hipermaxiOffers"]!!.jsonArray.isNotEmpty())
      assertTrue(cmpJson["fidalgaOffers"]!!.jsonArray.isNotEmpty())
      assertTrue(cmpJson["icNorteOffers"]!!.jsonArray.isNotEmpty())
      assertTrue(cmpJson["amarketOffers"]!!.jsonArray.isNotEmpty())
      assertTrue(cmpJson["pedidosYaMarketOffers"]!!.jsonArray.isNotEmpty())

      // 2. Plan multi-item hybrid basket
      val planResp =
          client.send(
              HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port/api/bolivia/v1/shopping/plan-basket"))
                  .header("Authorization", "Bearer $token")
                  .header("Content-Type", "application/json")
                  .POST(
                      HttpRequest.BodyPublishers.ofString(
                          """{"city":"SCZ","rawPrompt":"4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar","allowLlm":false}"""))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, planResp.statusCode())
      val planObj = json.parseToJsonElement(planResp.body()).jsonObject
      assertEquals("HIBRIDO_CRUZADO", planObj["parsedIntent"]!!.jsonObject["detectedVerticalRoute"]!!.jsonPrimitive.content)

      // 3. Issue Hipervale + Open Public Signed Viewer (verify Cache-Control: no-store)
      val issueResp =
          client.send(
              HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port/api/bolivia/v1/hipervale/issue-from-basket"))
                  .header("Authorization", "Bearer $token")
                  .header("Content-Type", "application/json")
                  .POST(
                      HttpRequest.BodyPublishers.ofString(
                          """{"mode":"B2C_FAMILY_DIASPORA","city":"SCZ","faceValueBob":350,"beneficiaryName":"Mamá","senderName":"Guillermo"}"""))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, issueResp.statusCode())
      val viewerTok = json.parseToJsonElement(issueResp.body()).jsonObject["viewerToken"]!!.jsonPrimitive.content

      val viewResp =
          client.send(
              HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port/api/bolivia/v1/hipervale/view?token=$viewerTok"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, viewResp.statusCode())
      assertEquals("no-store", viewResp.headers().firstValue("Cache-Control").orElse(""))
      val viewObj = json.parseToJsonElement(viewResp.body()).jsonObject
      assertEquals("ABIERTO_POR_BENEFICIARIO", viewObj["status"]!!.jsonPrimitive.content)
      // Verify zero commercial leak of internal wholesale margin
      assertFalse(issueResp.body().contains("2.5%"))
      assertFalse(viewResp.body().contains("2.5%"))
    } finally {
      srv.stop()
    }
  }

  @Test
  fun `v34 fifth supermarket PedidosYa Market covers dark-store SCZ, honest non-coverage TJA, B2B override, and clean grocery vs drinks routing`() {
    val adapter = PoliteFourSupermarketsCatalogAdapter(enableLiveMarkets = false, sleepOnLiveMissMs = 0L)

    // 1) SCZ dark-store reference pricing strictly above Hipermaxi shelf + Bs 16.50 delivery
    val sczComp = adapter.compareFourSupermarkets(BoliviaCityCode.SCZ, "Pepsi Black")
    assertTrue(sczComp.pedidosYaMarketOffers.isNotEmpty(), "Expected PedidosYa Market offers in SCZ")
    val pyaScz = sczComp.pedidosYaMarketOffers.first()
    val hmxScz = sczComp.hipermaxiOffers.first()
    assertTrue(pyaScz.pricePublicOnWeb)
    assertTrue(pyaScz.available)
    assertEquals(1_200L, pyaScz.unitPriceMinor, "Pepsi Black 2L on PedidosYa Market should be Bs 12,00 (+10% rounded to Bs 0,50, never 100x)")
    assertTrue(pyaScz.unitPriceMinor > hmxScz.unitPriceMinor, "PedidosYa Market quick-commerce unit price should sit above traditional shelf")
    assertTrue(
        pyaScz.unitPriceMinor <= (hmxScz.unitPriceMinor * 125L) / 100L,
        "PedidosYa Market price (${pyaScz.unitPriceMinor}) must stay within realistic +25% cap over shelf (${hmxScz.unitPriceMinor})",
    )
    assertEquals(1_650L, pyaScz.deliveryFeeMinor)
    assertTrue(pyaScz.dataSourceBadgeEs.contains("Dark-Store"))

    // 2) Non-troncal city (TJA) returns honest unavailable notice (zero fabricated prices, zero IC Norte WhatsApp leak)
    val tjaComp = adapter.compareFourSupermarkets(BoliviaCityCode.TJA, "Pepsi Black")
    assertEquals(1, tjaComp.pedidosYaMarketOffers.size)
    val pyaTja = tjaComp.pedidosYaMarketOffers.first()
    assertFalse(pyaTja.pricePublicOnWeb)
    assertFalse(pyaTja.available)
    assertEquals(0L, pyaTja.unitPriceMinor)
    assertTrue(pyaTja.dataSourceBadgeEs.contains("Sin dark-store PedidosYa Market"))
    assertEquals(null, pyaTja.whatsappOrderUrl)

    // 3) Full workspace: grocery prompt routes to BASKET_PLAN with 5th supermarket; drinks/zone prompt still routes to BEVERAGE_DELIVERY_OPTIMIZER
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr_v34_pya")

    val groceryTurn =
        ws.handleCleanAgentTurn(
            uid,
            BoliviaCityCode.SCZ,
            "Quiero comprar leche, arroz y huevos comparando supermercados y PedidosYa Market",
        )
    assertEquals("BASKET_PLAN", groceryTurn.cardKind)
    assertNotNull(groceryTurn.basketPlan)
    val plan = groceryTurn.basketPlan!!
    assertEquals(3, plan.lines.size, "Expected exactly 3 parsed grocery items (leche, arroz, huevos)")
    val pyaSummary = plan.storeSummaries.firstOrNull { it.merchantId == "pedidosya_market" && it.coveredItemCount == 3 }
    assertNotNull(pyaSummary, "Expected PedidosYa Market in storeSummaries covering all 3 items")
    assertTrue(
        pyaSummary!!.totalDeliveredMinor in 5_000L..15_000L,
        "3-item grocery basket on PedidosYa Market must be realistic (~Bs 72,00), got ${pyaSummary.totalDeliveredMinor} centavos",
    )
    assertTrue(
        plan.bestSingleStore?.merchantId != "pedidosya_market",
        "Traditional supermarket must remain cheapest for regular planned basket",
    )

    val drinksTurn =
        ws.handleCleanAgentTurn(
            UserId("usr_v34_drinks"),
            BoliviaCityCode.SCZ,
            "Quiero pedir bebidas y singani por delivery comparando PedidosYa Market, licorerías y Yango en Urubó",
        )
    assertEquals("BEVERAGE_DELIVERY_OPTIMIZER", drinksTurn.cardKind)

    // 4) Live B2B partner catalog override takes precedence over curated reference prices
    val b2bUpsert =
        ws.phase1And2Engine.upsertPartnerCatalogFeed(
            B2bCatalogFeedUpsertReqDto(
                partnerId = "pedidosya_market",
                items =
                    listOf(
                        B2bPartnerCatalogSkuDto(
                            partnerId = "pedidosya_market",
                            city = BoliviaCityCode.SCZ,
                            sku = "PYAM-B2B-PIL-946",
                            titleEs = "Leche PIL Entera UHT 946 ml",
                            categoryEs = "Lácteos",
                            vertical = "SUPERMERCADO",
                            priceMinor = 810L,
                            deliveryFeeMinor = 1_550L,
                            inStock = true,
                            branchLabelEs = "PedidosYa Market SCZ Equipetrol B2B",
                            officialUrl = "https://www.pedidosya.com.bo",
                        )),
            ))
    assertTrue(b2bUpsert.accepted)
    val b2bComp = ws.multiMarketComparator.compareSupermarketBasket(BoliviaCityCode.SCZ, "leche")
    assertTrue(b2bComp.pedidosYaMarketOffers.isNotEmpty())
    val livePya = b2bComp.pedidosYaMarketOffers.first()
    assertEquals(810L, livePya.unitPriceMinor)
    assertEquals(1_550L, livePya.deliveryFeeMinor)
    assertTrue(livePya.dataSourceBadgeEs.contains("B2B"))
  }

  @Test
  fun `v37 cross-merchant unit of measure normalizes sizes, blocks sachets and IV bags, scales fractional pills, and uses 100ml for dermocosmetics`() {
    // 1) Dermocosmetics & Perfumes normalize per 100 ml / 100 g (NEVER per liter / kilogram!)
    val niveaSun = UnitPriceNormalizer.quote("Bloqueador Solar Nivea Sun FPS 50 200 ml", 9_450L)
    assertEquals(4_725L, niveaSun.normalizedUnitPriceMinor)
    assertEquals("Bs 47,25/100ml", niveaSun.normalizedUnitLabelEs)

    val solaris75g = UnitPriceNormalizer.quote("Solaris Bloqueador Solar Fps 80 X 75G", 12_500L)
    assertEquals(16_667L, solaris75g.normalizedUnitPriceMinor)
    assertEquals("Bs 166,67/100g", solaris75g.normalizedUnitLabelEs)

    val perfume100 = UnitPriceNormalizer.quote("Versace Pour Homme EDT 100 ml", 64_000L)
    assertEquals(64_000L, perfume100.normalizedUnitPriceMinor)
    assertEquals("Bs 640,00/100ml", perfume100.normalizedUnitLabelEs)

    // 2) Pharma solid count takes precedence over active-ingredient strength ("1 g 10 comp.") & fractional single pills ("X Tableta")
    val para1g = UnitPriceNormalizer.quote("Paracetamol 1 g 10 comp.", 1_200L)
    assertEquals(NormalizedMeasureKind.COUNT_UNIT, para1g.presentation.measureKind)
    assertEquals(10L, para1g.presentation.totalMeasureValue)
    assertEquals("Bs 1,20/comp.", para1g.normalizedUnitLabelEs)

    val doloTab = UnitPriceNormalizer.quote("Dolo Febrex Ibuprofeno 600Mg Amaria X Tableta", 168L)
    assertEquals(NormalizedMeasureKind.COUNT_UNIT, doloTab.presentation.measureKind)
    assertEquals(1L, doloTab.presentation.totalMeasureValue)
    assertTrue(doloTab.presentation.measureDeclaredInTitle)
    assertTrue(doloTab.presentation.isSingleDoseOrSachet)
    assertEquals("Bs 1,68/comp.", doloTab.normalizedUnitLabelEs)

    // 3) Bolivian retail units (libra, maple, docena)
    val quesoLb = UnitPriceNormalizer.parsePresentation("Queso Criollo 1 libra")
    assertEquals(NormalizedMeasureKind.MASS_G, quesoLb.measureKind)
    assertEquals(454L, quesoLb.totalMeasureValue)

    val mapleHuevos = UnitPriceNormalizer.parsePresentation("Maple de Huevos")
    assertEquals(NormalizedMeasureKind.COUNT_UNIT, mapleHuevos.measureKind)
    assertEquals(30L, mapleHuevos.totalMeasureValue)

    // 4) Variant & safety guards: flavored milk, IV hospital injectables, personal-care sachets
    assertFalse(UnitPriceNormalizer.areVariantsCompatible("Leche PIL", "Leche de Frutlla Pil 946 ml"))
    assertTrue(UnitPriceNormalizer.areVariantsCompatible("Leche PIL", "Leche Fresca Natural Pil UHT 900 Ml"))
    assertFalse(UnitPriceNormalizer.areVariantsCompatible("Ibuprofeno", "Ibuprofeno 600 Mg Solucion Inyectable E.V. X 100 Ml"))
    assertFalse(UnitPriceNormalizer.areVariantsCompatible("Ibuprofeno", "Ibuprofeno 100 Mg X 60 Ml"))
    assertFalse(UnitPriceNormalizer.areVariantsCompatible("Bloqueador solar", "Bloqueador Solar Bahia Faces Spf90 Sobre"))
    assertTrue(UnitPriceNormalizer.areVariantsCompatible("Bloqueador solar", "Bloqueador Solar Bahia Super Block Spf55 X 110G"))

    // 5) Cross-merchant anchor on live-like Shopify stub returning BOTH 250 ml (Bs 3.30) and 2 Lt (Bs 10.20)
    //    for size-less query "3 Pepsi Black" -> MUST pick 2 Lt (Bs 10,20), NEVER 250 ml (Bs 3,30)!
    val mockServer = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
    mockServer.createContext("/search/suggest.json") { ex ->
      val body =
          """{"resources":{"results":{"products":[
            {"id":101,"title":"Gaseosa Pepsi Black X 250Ml","handle":"pepsi-250","price":"3.30","available":true},
            {"id":102,"title":"Gaseosa Pepsi Black X 2 Lt","handle":"pepsi-2l","price":"10.20","available":true}
          ]}}}"""
              .toByteArray(java.nio.charset.StandardCharsets.UTF_8)
      ex.responseHeaders.set("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    mockServer.start()
    try {
      val port = mockServer.address.port
      val adapter =
          PoliteFourSupermarketsCatalogAdapter(
              fidalgaSuggestUrl = "http://127.0.0.1:$port/search/suggest.json",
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
              userId = UserId("usr_v37_anchor"),
              city = BoliviaCityCode.SCZ,
              rawPrompt = "3 Pepsi Black",
              allowLlm = false,
          )
      val fidalgaCell = plan.lines.first().offersByMerchant.first { it.merchantId == "fidalga" }
      assertEquals(1_020L, fidalgaCell.unitPriceMinor, "Size-less query must anchor to 2 Lt (Bs 10,20), NEVER 250 ml (Bs 3,30)!")
      assertTrue(fidalgaCell.matchedTitle.contains("2 Lt", ignoreCase = true))
    } finally {
      mockServer.stop(0)
    }

    // 6) Fractional pharmacy pills ("X Tableta" Bs 1,68) scale cleanly to 10 comp. eq. (Bs 16,80) on "1 ibuprofeno"
    val pharmEngine =
        BoliviaAgenticShoppingAndHipervaleEngine(
            fourSupermarkets = PoliteFourSupermarketsCatalogAdapter(enableLiveMarkets = false, sleepOnLiveMissMs = 0L),
            pharmacyLookup = { city, query ->
              PersonalCareMultiPharmacyComparisonDto(
                  query = query,
                  city = city,
                  cacheHit = false,
                  blockedRxCount = 0,
                  farmacorpOffers =
                      listOf(
                          PharmacyComparedOfferDto(
                              "farmacorp", "Farmacorp S.A.", "FC-DOLO", "7770001",
                              "Dolo Febrex Ibuprofeno 600Mg Amaria X Tableta", 168L, 1_000L, 1_168L, true,
                              "Web Pública Farmacorp", "https://farmacorp.com", ProductSafetyCategory.WELLNESS_OTC_SAFE),
                      ),
                  chavezOffers =
                      listOf(
                          PharmacyComparedOfferDto(
                              "chavez", "Farmacias Chávez S.A.", "CH-IV", "7770002",
                              "Ibuprofeno 600 Mg Solucion Inyectable E.V. X 100 Ml", 25_000L, 1_200L, 26_200L, true,
                              "Web Pública Chávez", "https://www.farmaciaschavez.com.bo", ProductSafetyCategory.WELLNESS_OTC_SAFE),
                          PharmacyComparedOfferDto(
                              "chavez", "Farmacias Chávez S.A.", "CH-SAE", "7770003",
                              "Sae Ibuprofeno 600 Mg X Tableta", 118L, 1_200L, 1_318L, true,
                              "Web Pública Chávez", "https://www.farmaciaschavez.com.bo", ProductSafetyCategory.WELLNESS_OTC_SAFE),
                      ),
                  organicBestTotalOffers = emptyList(),
                  politenessNoticeEs = "Test",
              )
            },
        )
    val ibuPlan =
        pharmEngine.planShoppingBasket(
            userId = UserId("usr_v37_ibu"),
            city = BoliviaCityCode.SCZ,
            rawPrompt = "1 ibuprofeno",
            allowLlm = false,
        )
    val ibuLine = ibuPlan.lines.first()
    val fcIbu = ibuLine.offersByMerchant.first { it.merchantId == "farmacorp" }
    val chIbu = ibuLine.offersByMerchant.first { it.merchantId == "chavez" }
    assertEquals(1_680L, fcIbu.unitPriceMinor, "Farmacorp 1 comp. (Bs 1,68) must scale x10 comp. eq. = Bs 16,80")
    assertEquals(1_180L, chIbu.unitPriceMinor, "Chávez 1 comp. (Bs 1,18) must scale x10 comp. eq. = Bs 11,80 and ignore IV bag")
    assertTrue(fcIbu.matchedTitle.contains("×10"))
    assertTrue(chIbu.matchedTitle.contains("×10"))
  }

  @Test
  fun `v38 ingredient and shopping basket offers always expose deep https product permalinks across all 7 merchants`() {
    val svc = BoliviaAiWorkspaceService()
    val plan =
        svc.planAgenticShoppingBasket(
            userId = UserId("usr_v38_permalinks"),
            city = BoliviaCityCode.SCZ,
            rawPrompt = "Pollo Sofia 2.2 kg, Arroz Caisy 5 kg, 1 ibuprofeno, 1 bloqueador solar",
            allowLlm = false,
        )
    val allCells = plan.lines.flatMap { it.offersByMerchant }
    assertTrue(allCells.isNotEmpty())
    val seenMerchants = allCells.map { it.merchantId }.toSet()
    for (expected in setOf("hipermaxi", "fidalga", "icnorte", "amarket", "pedidosya_market", "farmacorp", "chavez")) {
      assertTrue(expected in seenMerchants, "Expected merchant $expected in cross-vertical basket plan")
    }
    for (cell in allCells) {
      assertTrue(
          cell.officialProductUrl.startsWith("https://"),
          "Expected HTTPS permalink for ${cell.merchantId}/${cell.sku}, got: ${cell.officialProductUrl}")
      val uri = java.net.URI.create(cell.officialProductUrl)
      assertTrue(
          !uri.path.isNullOrBlank() && uri.path != "/",
          "Expected non-root deep permalink for ${cell.merchantId}/${cell.sku}, got: ${cell.officialProductUrl}")
      when (cell.merchantId) {
        "hipermaxi" -> assertTrue(cell.officialProductUrl.contains("/busqueda?q="), cell.officialProductUrl)
        "fidalga" -> assertTrue(
            cell.officialProductUrl.contains("/products/") || cell.officialProductUrl.contains("/search?q="),
            cell.officialProductUrl)
        "icnorte" -> assertTrue(cell.officialProductUrl.contains("/catalogsearch/result/?q="), cell.officialProductUrl)
        "amarket" -> assertTrue(
            cell.officialProductUrl.contains("/products/") || cell.officialProductUrl.contains("/search?q="),
            cell.officialProductUrl)
        "pedidosya_market" -> assertTrue(cell.officialProductUrl.contains("/cadenas/pedidosya-market"), cell.officialProductUrl)
        "farmacorp" -> assertTrue(
            cell.officialProductUrl.contains("/products/") || cell.officialProductUrl.contains("/search?q="),
            cell.officialProductUrl)
        "chavez" -> assertTrue(
            cell.officialProductUrl.contains("/p/") || cell.officialProductUrl.contains("/search?name="),
            cell.officialProductUrl)
      }
    }
  }
}
