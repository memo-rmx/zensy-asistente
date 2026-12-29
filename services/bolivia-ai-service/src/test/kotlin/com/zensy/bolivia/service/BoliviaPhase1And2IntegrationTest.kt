package com.zensy.bolivia.service

import com.sun.net.httpserver.HttpServer
import com.zensy.bolivia.crypto.P256DynamicLinkingEngine
import com.zensy.bolivia.ports.BoliviaCityCode
import com.zensy.bolivia.ports.CurrencyCode
import com.zensy.bolivia.ports.ProviderDecryptedQrCobro
import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultState
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class BoliviaPhase1And2IntegrationTest {

  @Test
  fun `Phase 1 Forge micro-units conversion, payment-middleware HTTP adapter, P-256 checkout BOB and USD FX, idempotency, Anti-Quishing, and SQL conversation rehydration`() {
    // 1) Exact Forge 10^-6 <-> MoneyMinor (10^-2) HALF_EVEN conversion
    assertEquals(485_000L, ForgeMoneyScaleConverter.forgeMicrosToMinorHalfEven(4_850_000_000L))
    assertEquals(12_346L, ForgeMoneyScaleConverter.forgeMicrosToMinorHalfEven(123_455_001L))
    assertEquals(4_850_000_000L, ForgeMoneyScaleConverter.minorToForgeMicros(485_000L))
    val usdForFlexibleRate = ForgeMoneyScaleConverter.convertBobMinorToUsdMinorHalfEven(116_800L, 11_680_000L)
    assertEquals(10_000L, usdForFlexibleRate)

    // 2) Mock upstream Zensy payment-middleware (`POST /api/read-qr`, `/api/pay-qr`, `/api/payment-status`)
    val readQrHits = AtomicInteger(0)
    val payQrBodyRef = AtomicReference<String>("")
    val statusHits = AtomicInteger(0)
    val pmMock = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pmPort = pmMock.address.port
    pmMock.createContext("/api/read-qr") { ex ->
      readQrHits.incrementAndGet()
      val resp =
          """{"message":"Qr leido correctamente","data":{"header":{"codReturn":"00","txtReturn":"OK"},"qrCobro":{"idQR":"QRC-LIVE-991","codMoneda":"BOB","importe":"145.50","glosa":"HIPERMAXI EQUIPETROL","codEIF":"BMSC","cuentaDestino":"4010884411","titularDestino":"HIPERMAXI S.A.","ciDestinatario":"1028353021","fechaVencimiento":"2027-12-31T23:59:59-04:00","usoUnico":true},"codigoLectura":"LEC-LIVE-991"}}"""
              .toByteArray(StandardCharsets.UTF_8)
      ex.sendResponseHeaders(200, resp.size.toLong())
      ex.responseBody.use { it.write(resp) }
    }
    pmMock.createContext("/api/pay-qr") { ex ->
      payQrBodyRef.set(ex.requestBody.readBytes().toString(StandardCharsets.UTF_8))
      val resp =
          """{"message":"Qr pagado correctamente","data":{"header":{"codReturn":"00","txtReturn":"OK"},"infoTx":{"idTransEIF":"EIF-PROD-8821","idTransQRC":"QRC-PROD-8821","estadoTx":"PROCESADO"}}}"""
              .toByteArray(StandardCharsets.UTF_8)
      ex.sendResponseHeaders(200, resp.size.toLong())
      ex.responseBody.use { it.write(resp) }
    }
    pmMock.createContext("/api/payment-status") { ex ->
      statusHits.incrementAndGet()
      val resp =
          """{"message":"ok","data":{"header":{"codReturn":"00","txtReturn":"OK"},"infoTx":{"idTransEIF":"EIF-PROD-8821","idTransQRC":"QRC-PROD-8821","estadoTx":"PAGADO"}}}"""
              .toByteArray(StandardCharsets.UTF_8)
      ex.sendResponseHeaders(200, resp.size.toLong())
      ex.responseBody.use { it.write(resp) }
    }
    pmMock.start()

    try {
      val liveRail = HttpZensyPaymentMiddlewareQrAdapter(baseUrl = "http://127.0.0.1:$pmPort")
      val cobro = liveRail.readQr("BCB1:HASH_LIVE_TEST", "ZENSY")
      assertNotNull(cobro)
      val c = cobro!!
      assertEquals("QRC-LIVE-991", c.idQR)
      assertEquals(14_550L, c.importeMinor)
      assertEquals("HIPERMAXI S.A.", c.titularDestino)
      assertEquals(1, readQrHits.get())

      val payRes = liveRail.payQr(UserId("usr_pm_test"), c, "ZBO-TX-001")
      assertEquals(RailSettlementStage.SETTLED_FINAL, payRes.stage)
      assertEquals(VaultState.PAGADO, payRes.vaultState)
      assertEquals("EIF-PROD-8821", payRes.idTransEIF)
      assertTrue(payQrBodyRef.get().contains("\"codTransComercio\":\"ZBO-TX-001\""))

      val stRes = liveRail.queryPaymentStatus(UserId("usr_pm_test"), "QRC-LIVE-991", "ZBO-TX-001")
      assertEquals(RailSettlementStage.SETTLED_FINAL, stRes.stage)
      assertEquals(1, statusHits.get())

      // 3) Shared SQL DB for Phase 1 Checkout + Multi-instance Conversation Rehydration
      val sharedJdbc =
          "jdbc:h2:mem:phase1_2_${UUID.randomUUID().toString().take(8)};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
      val ws1 = BoliviaAiWorkspaceService(qrRail = liveRail, jdbcUrl = sharedJdbc)
      val uid = UserId("usr_phase1_elena")

      // Connect Zensy Account (SSO)
      val linked =
          ws1.phase1And2Engine.connectZensyAccount(
              uid,
              ZensyConnectAccountReqDto(
                  displayName = "Elena Rojas",
                  nit = "4829104",
                  initialBobMinor = 400_000L,
                  initialUsdMinor = 20_000L,
              ),
          )
      assertTrue(linked.linked)
      assertEquals(400_000L, linked.availableToSpendBobMinor)
      assertEquals(20_000L, linked.usdBalanceMinor)
      // Workspace snapshot reflects live linked Zensy balance minus pending Vault QR commitments (single-count!)
      val snapAfterLink = ws1.snapshot(uid)
      assertEquals(
          400_000L - snapAfterLink.budgetView.reservedCommitmentsMinor,
          snapAfterLink.budgetView.availableToSpendMinor,
      )

      // Anti-Quishing must block personal impostor merchant names
      assertThrows<SecurityException> {
        ws1.phase1And2Engine.prepareCheckout(
            uid,
            AssistantCheckoutPrepareReqDto(
                originCardKind = "DIRECT_MERCHANT_ORDER",
                titleEs = "Pago sospechoso",
                merchantId = "impostor_fake",
                merchantDisplayName = "JUAN PEREZ PERSONAL",
                amountBobMinor = 12_000L,
            ),
        )
      }

      // Prepare & pay real Hipermaxi checkout in BOB with real ECDSA P-256 signature
      val kp =
          KeyPairGenerator.getInstance("EC")
              .apply { initialize(ECGenParameterSpec("secp256r1")) }
              .generateKeyPair()
      val spkiB64 = Base64.getEncoder().encodeToString(kp.public.encoded)
      val prepBob =
          ws1.phase1And2Engine.prepareCheckout(
              uid,
              AssistantCheckoutPrepareReqDto(
                  originCardKind = "BASKET_PLAN",
                  titleEs = "Mi Lista Definitiva Hipermaxi",
                  merchantId = "hipermaxi",
                  merchantDisplayName = "Hipermaxi",
                  amountBobMinor = 50_000L,
                  buyerNit = "4829104",
                  buyerRazonSocial = "Elena Rojas",
                  deviceKeyId = "webcrypto_p256_test_1",
                  devicePublicKeySpkiBase64 = spkiB64,
              ),
          )
      assertTrue(prepBob.antiQuishingVerified)
      assertEquals("HIPERMAXI S.A.", prepBob.merchantLegalName)
      assertTrue(prepBob.signedDeepLinkUrl.startsWith("zensy://pay/qr?"))
      assertTrue(prepBob.emvcoQrPayload.startsWith("000201010212"))

      val sigBob = P256DynamicLinkingEngine.signCanonicalJson(kp.private, prepBob.canonicalLinkingJson)
      val receipt1 =
          ws1.phase1And2Engine.authorizeAndPayCheckout(
              uid,
              AssistantCheckoutAuthorizeReqDto(
                  checkoutId = prepBob.checkoutId,
                  fundingSource = "ZENSY_BOB",
                  deviceKeyId = prepBob.deviceKeyId,
                  signatureBase64 = sigBob,
              ),
              liveRail,
          )
      assertEquals("SETTLED", receipt1.status)
      assertFalse(receipt1.alreadySettled)
      assertEquals(350_000L, receipt1.updatedWallet.availableToSpendBobMinor)
      assertEquals(6_500L, receipt1.siatCredit13Minor) // 13% of Bs 500,00 = Bs 65,00
      assertNotNull(receipt1.siatInvoice)
      assertNotNull(receipt1.b2bOutboxId)
      assertEquals("CONFIRMED", receipt1.b2bOutboxStatus)

      // Strict Idempotency: re-authorizing same checkoutId NEVER double-debits!
      val receiptRetry =
          ws1.phase1And2Engine.authorizeAndPayCheckout(
              uid,
              AssistantCheckoutAuthorizeReqDto(
                  checkoutId = prepBob.checkoutId,
                  fundingSource = "ZENSY_BOB",
                  deviceKeyId = prepBob.deviceKeyId,
                  signatureBase64 = sigBob,
              ),
              liveRail,
          )
      assertTrue(receiptRetry.alreadySettled)
      assertEquals(350_000L, receiptRetry.updatedWallet.availableToSpendBobMinor)

      // Pay second order using ZENSY_USD_FX (Bs 116,80 -> USD 10.00 exact at live flexible TC 11,68!)
      val prepUsd =
          ws1.phase1And2Engine.prepareCheckout(
              uid,
              AssistantCheckoutPrepareReqDto(
                  originCardKind = "LIFESTYLE_CONCIERGE",
                  titleEs = "Regalo Casaideas",
                  merchantId = "casaideas",
                  merchantDisplayName = "Casaideas",
                  amountBobMinor = 11_680L,
                  deviceKeyId = "webcrypto_p256_test_1",
              ),
          )
      val sigUsd = P256DynamicLinkingEngine.signCanonicalJson(kp.private, prepUsd.canonicalLinkingJson)
      val receiptUsd =
          ws1.phase1And2Engine.authorizeAndPayCheckout(
              uid,
              AssistantCheckoutAuthorizeReqDto(
                  checkoutId = prepUsd.checkoutId,
                  fundingSource = "ZENSY_USD_FX",
                  deviceKeyId = prepUsd.deviceKeyId,
                  signatureBase64 = sigUsd,
              ),
              liveRail,
          )
      assertEquals("SETTLED", receiptUsd.status)
      assertEquals(1_000L, receiptUsd.debitedUsdMinor) // USD 10.00
      assertEquals(19_000L, receiptUsd.updatedWallet.usdBalanceMinor) // USD 190.00 remaining
      assertEquals(350_000L, receiptUsd.updatedWallet.availableToSpendBobMinor) // BOB untouched

      // 4) Multi-replica SQL Conversation Checkpoint Rehydration
      val t1 = ws1.handleCleanAgentTurn(uid, BoliviaCityCode.LPZ, "Quiero comprar 4 Coca-Colas 2L y 2 arroz 1 kg")
      assertEquals("BASKET_PLAN", t1.cardKind)
      val wsReplica2 = BoliviaAiWorkspaceService(qrRail = liveRail, jdbcUrl = sharedJdbc)
      val loadedCp = wsReplica2.phase1And2Engine.loadConversationCheckpoint(uid)
      assertNotNull(loadedCp)
      assertEquals(BoliviaCityCode.LPZ, loadedCp!!.city)
      assertTrue(loadedCp.activeItems.isNotEmpty(), "Replica 2 must rehydrate active basket items from SQL checkpoint")
    } finally {
      pmMock.stop(0)
    }
  }

  @Test
  fun `Phase 2 Hipermaxi B2B Outbox, HMAC B2B Catalog Feed, egXservicios Webhook, SIAT Online anti-SSRF, and WhatsApp Cloud API dispatcher`() {
    val hmxBatchBody = AtomicReference<String>("")
    val hmxOrgHeader = AtomicReference<String>("")
    val waGraphBody = AtomicReference<String>("")

    val mockServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val port = mockServer.address.port
    mockServer.createContext("/b2b/v1/batches") { ex ->
      hmxOrgHeader.set(ex.requestHeaders.getFirst("X-Organization-Id").orEmpty())
      hmxBatchBody.set(ex.requestBody.readBytes().toString(StandardCharsets.UTF_8))
      val resp = """{"batchId":"batch-hmx-live-777","status":"ISSUED","totalVouchers":1}""".toByteArray(StandardCharsets.UTF_8)
      ex.sendResponseHeaders(200, resp.size.toLong())
      ex.responseBody.use { it.write(resp) }
    }
    mockServer.createContext("/phone123/messages") { ex ->
      waGraphBody.set(ex.requestBody.readBytes().toString(StandardCharsets.UTF_8))
      val resp = """{"messaging_product":"whatsapp","messages":[{"id":"wamid.HBgMNTkxNzAwMDQ4MjEVAgARGBI"}]}""".toByteArray(StandardCharsets.UTF_8)
      ex.sendResponseHeaders(200, resp.size.toLong())
      ex.responseBody.use { it.write(resp) }
    }
    mockServer.start()

    try {
      val ws = BoliviaAiWorkspaceService()
      val p2 =
          BoliviaPhase1And2ProductionIntegrationEngine(
              workspace = ws,
              db = ws.sqlRepo.db,
              hipermaxiB2bBaseUrl = "http://127.0.0.1:$port",
              hipermaxiB2bOrgId = "11111111-2222-3333-4444-555555555555",
              b2bFeedHmacSecret = "super-secret-b2b-feed-key-32-chars",
              waPhoneNumberId = "phone123",
              waAccessToken = "test_wa_token_live",
              waGraphBaseUrl = "http://127.0.0.1:$port",
          )
      val uid = UserId("usr_phase2_b2b")
      p2.connectZensyAccount(uid, ZensyConnectAccountReqDto(displayName = "Carlos Mendoza", nit = "7744110"))

      // 1) Hipermaxi B2B Outbox -> live HTTP POST /b2b/v1/batches with exact amountBobMicros & X-Organization-Id
      val prepHmx =
          p2.prepareCheckout(
              uid,
              AssistantCheckoutPrepareReqDto(
                  originCardKind = "HIPERVALE_OPT",
                  titleEs = "Hipervale Bs 350",
                  merchantId = "hipermaxi",
                  merchantDisplayName = "Hipermaxi",
                  amountBobMinor = 35_000L,
              ),
          )
      val recHmx =
          p2.authorizeAndPayCheckout(
              uid,
              AssistantCheckoutAuthorizeReqDto(
                  checkoutId = prepHmx.checkoutId,
                  fundingSource = "ZENSY_BOB",
                  useDemoHardwareKey = true,
              ),
              ws.qrRail,
          )
      assertEquals("batch-hmx-live-777", recHmx.b2bUpstreamRef)
      assertEquals("11111111-2222-3333-4444-555555555555", hmxOrgHeader.get())
      assertTrue(hmxBatchBody.get().contains("\"amountBobMicros\":350000000"))

      // 2) Signed HMAC-SHA256 B2B Catalog Feed Ingestion & Lifestyle Priority
      val feedPayload = """{"partnerId":"cosmet","items":[{"partnerId":"cosmet","city":"SCZ","sku":"CSM-B2B-900","titleEs":"Perfume B2B Cosmet Exclusivo 100 ml","categoryEs":"Perfumería","vertical":"PERFUME","priceMinor":31000,"deliveryFeeMinor":1000,"inStock":true,"branchLabelEs":"Sucursal Equipetrol B2B","officialUrl":"https://www.cosmet.com.bo/p/csm-b2b-900"}]}"""
      val validHmac = BolivianEmvCoSimpleQrIssuer.computeWebhookHmacSha256Hex("super-secret-b2b-feed-key-32-chars", feedPayload)
      assertTrue(p2.verifyB2bSignatureIfConfigured(feedPayload, validHmac))
      assertFalse(p2.verifyB2bSignatureIfConfigured(feedPayload, "0000000000000000000000000000000000000000000000000000000000000000"))
      val upsertResp =
          ws.phase1And2Engine.upsertPartnerCatalogFeed(
              B2bCatalogFeedUpsertReqDto(
                  partnerId = "cosmet",
                  items =
                      listOf(
                          B2bPartnerCatalogSkuDto(
                              partnerId = "cosmet",
                              city = BoliviaCityCode.SCZ,
                              sku = "CSM-B2B-900",
                              titleEs = "Perfume B2B Cosmet Exclusivo 100 ml",
                              categoryEs = "Perfumería",
                              vertical = "PERFUME",
                              priceMinor = 31_000L,
                              deliveryFeeMinor = 1_000L,
                              inStock = true,
                              branchLabelEs = "Sucursal Equipetrol B2B",
                              officialUrl = "https://www.cosmet.com.bo/p/csm-b2b-900",
                          )),
              ))
      assertTrue(upsertResp.accepted)
      val perfTurn = ws.handleCleanAgentTurn(uid, BoliviaCityCode.SCZ, "Quisiera ver perfumes parecidos a Sauvage en Cosmet")
      assertTrue(
          perfTurn.lifestylePlan!!.recommendations.any { it.titleEs.contains("Perfume B2B Cosmet Exclusivo") },
          "Live B2B catalog SKU must be prioritized in Lifestyle results",
      )

      // 3) egXservicios Order Outbox + Webhook Transition (RESERVADO -> TECNICO_ASIGNADO -> COMPLETADO)
      val prepEgx =
          p2.prepareCheckout(
              uid,
              AssistantCheckoutPrepareReqDto(
                  originCardKind = "HOME_REPAIR_DIAGNOSIS",
                  titleEs = "Reparación Sifón egXservicios",
                  merchantId = "egxservicios",
                  merchantDisplayName = "EGXSERVICIOS S.R.L.",
                  amountBobMinor = 17_200L,
              ),
          )
      val recEgx =
          p2.authorizeAndPayCheckout(
              uid,
              AssistantCheckoutAuthorizeReqDto(
                  checkoutId = prepEgx.checkoutId,
                  fundingSource = "ZENSY_BOB",
                  useDemoHardwareKey = true,
              ),
              ws.qrRail,
          )
      assertNotNull(recEgx.b2bOutboxId)
      val whRes =
          p2.handleEgxServiciosWebhook(
              EgxServiciosWebhookReqDto(
                  outboxId = recEgx.b2bOutboxId!!,
                  nextStatus = "TECNICO_ASIGNADO",
                  technicianNameEs = "Ing. Marcos Salvatierra",
                  etaMinutes = 25,
                  partnerOrderRef = "EGX-SRV-4421",
              ))
      assertTrue(whRes.accepted)
      assertEquals("TECNICO_ASIGNADO", whRes.status)
      assertNotNull(whRes.notificationDispatchId)

      // 4) SIAT Online Verification + Strict Anti-SSRF Block
      val blockedSiat =
          p2.verifySiatInvoiceOnline(
              uid,
              SiatOnlineVerifyReqDto(
                  siatUrl = "https://evil-attacker.example.com/consulta/QR?nit=1028353021&cuf=ABC",
                  totalMinor = 10_000L,
              ),
          )
      assertFalse(blockedSiat.verified)
      assertEquals("BLOCKED_UNTRUSTED_HOST", blockedSiat.verificationMode)

      val validSiat =
          p2.verifySiatInvoiceOnline(
              uid,
              SiatOnlineVerifyReqDto(
                  siatUrl = "https://siat.impuestos.gob.bo/consulta/QR?nit=1028353021&cuf=9988AA7766BB554433221100AABBCCDDEEFF00112233445566778899&numero=44899",
                  totalMinor = 20_000L,
              ),
          )
      assertTrue(validSiat.verified)
      assertEquals("VALIDA_VERIFICADA_SIAT", validSiat.fiscalState)
      assertEquals(2_600L, validSiat.credit13Minor)

      // 5) Meta WhatsApp Business Cloud API Recurring Dispatcher
      val dispatched = p2.dispatchDueNotifications(uid, "59170004821")
      assertTrue(dispatched.liveWhatsAppEnabled)
      assertTrue(dispatched.dispatchedCount >= 2)
      assertTrue(waGraphBody.get().contains("\"messaging_product\":\"whatsapp\""))
      assertTrue(dispatched.items.all { it.status == "SENT_LIVE" })
    } finally {
      mockServer.stop(0)
    }
  }

  @Test
  fun `v33 C3 Bebidas y Licorerias por Zona resuelve ubicacion Urubo, modo nocturno, sin alcohol, checkout Zensy y preserva carrito supermercado`() {
    val ws = BoliviaAiWorkspaceService()
    val uid = UserId("usr-v33-bev")

    // 1) Urubó location penalty (PedidosYa Market out-of-polygon vs Hipermaxi Urubó + Yango Auto/Moto)
    val uruboTurn =
        ws.handleCleanAgentTurn(
            uid,
            BoliviaCityCode.SCZ,
            "Quiero pedir bebidas y singani por delivery comparando PedidosYa Market, licorerías y Yango en Urubó",
        )
    assertEquals("BEVERAGE_DELIVERY_OPTIMIZER", uruboTurn.cardKind)
    assertNotNull(uruboTurn.beverageDeliveryPlan)
    val uruboPlan = uruboTurn.beverageDeliveryPlan!!
    assertEquals("URUBO_COLINAS", uruboPlan.selectedZoneId)
    assertTrue(uruboPlan.containsAlcohol)
    assertTrue(uruboPlan.netSavingVsWorstAppMinor > 0L)
    assertTrue(uruboPlan.law259ComplianceNoticeEs.contains("Ley N° 259"))
    val uruboZone = uruboPlan.zones.first { it.zoneId == "URUBO_COLINAS" }
    assertFalse(uruboZone.pyaMarketInPolygon)

    // 2) Late night > 22:30 -> Supermarket closed (availableNow == false) -> Zonal Direct 24h wins
    val nightTurn =
        ws.handleCleanAgentTurn(
            uid,
            BoliviaCityCode.SCZ,
            "Necesito pedir bebidas por delivery a las 11:30 pm de noche",
        )
    assertEquals("BEVERAGE_DELIVERY_OPTIMIZER", nightTurn.cardKind)
    assertNotNull(nightTurn.beverageDeliveryPlan)
    val nightPlan = nightTurn.beverageDeliveryPlan!!
    assertTrue(nightPlan.isLateNightAfter2230)
    val superNight = nightPlan.channels.first { it.channelId == "SUPER_CERCANO_YANGO" }
    assertFalse(superNight.availableNow)
    assertEquals("LICORERIA_ZONA_DIRECTA", nightPlan.recommendedChannelId)

    // 3) Checkout via Zensy verified partner `licoreria_zona_directa`
    ws.phase1And2Engine.connectZensyAccount(uid, ZensyConnectAccountReqDto(initialBobMinor = 400_000L))
    val prepBev =
        ws.phase1And2Engine.prepareCheckout(
            uid,
            AssistantCheckoutPrepareReqDto(
                originCardKind = "BEVERAGE_DELIVERY_OPTIMIZER",
                titleEs = "Bebidas 24h Urubó",
                merchantId = "licoreria_zona_directa",
                merchantDisplayName = nightPlan.recommendedLegalTitular,
                amountBobMinor = nightPlan.channels.first { it.winner }.totalMinor,
            ),
        )
    assertTrue(prepBev.antiQuishingVerified)
    assertEquals("DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.", prepBev.merchantLegalName)

    // 4) 100% Non-alcoholic mode
    val noAlcTurn =
        ws.handleCleanAgentTurn(
            uid,
            BoliviaCityCode.SCZ,
            "Quiero delivery de bebidas sin alcohol, gaseosas, aguas y hielo en Equipetrol",
        )
    assertEquals("BEVERAGE_DELIVERY_OPTIMIZER", noAlcTurn.cardKind)
    assertNotNull(noAlcTurn.beverageDeliveryPlan)
    val noAlcPlan = noAlcTurn.beverageDeliveryPlan!!
    assertFalse(noAlcPlan.containsAlcohol)
    assertEquals("EQUIPETROL_NORTE", noAlcPlan.selectedZoneId)

    // 5) Critical regression guard: regular supermarket+pharmacy basket must still route to BASKET_PLAN
    val regularBasket =
        ws.handleCleanAgentTurn(
            uid,
            BoliviaCityCode.SCZ,
            "quiero comprar 4 coca colas, 3 pepsi black, 1 ibuprofeno",
        )
    assertEquals("BASKET_PLAN", regularBasket.cardKind)
    assertNotNull(regularBasket.basketPlan)
  }
}
