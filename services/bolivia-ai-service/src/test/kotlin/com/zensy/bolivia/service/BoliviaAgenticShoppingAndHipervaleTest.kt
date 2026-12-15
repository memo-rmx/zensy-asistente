package com.zensy.bolivia.service

import com.zensy.bolivia.ports.BoliviaCityCode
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
}
