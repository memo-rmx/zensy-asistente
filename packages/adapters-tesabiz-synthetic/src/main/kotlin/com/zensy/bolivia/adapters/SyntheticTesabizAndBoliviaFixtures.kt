package com.zensy.bolivia.adapters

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
import java.util.concurrent.ConcurrentHashMap

class SyntheticTesabizQrRailAdapter : QrRailResolutionAndPayPort {

  private val catalog = ConcurrentHashMap<String, ProviderDecryptedQrCobro>()
  private val executionsByUserAndIdQr =
      ConcurrentHashMap<Pair<String, String>, RailPayExecutionResult>()
  private val executionsByUserAndTxCode =
      ConcurrentHashMap<Pair<String, String>, Pair<String, RailPayExecutionResult>>()

  init {
    seedCatalog()
  }

  private fun seedCatalog() {
    catalog[QR_BNB_CREDIT_CARD] =
        ProviderDecryptedQrCobro(
            idQR = "QRC-BNB-992014",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 145_000L,
            glosa = "PAGO TARJETA VISA ORO OCT-NOV",
            codEIF = "BNB",
            cuentaDestino = "1050048821",
            cuentaDestinoMasked = "****8821",
            titularDestino = "PAGO TARJETA CREDITO TITULAR",
            ciDestinatario = "4829104",
            fechaVencimientoIso = "2026-11-28T23:59:59-04:00",
            usoUnico = true,
            codigoLectura = "LEC-BNB-992014-OK",
        )

    catalog[QR_FARMACORP_LEGIT] =
        ProviderDecryptedQrCobro(
            idQR = "QRC-FCORP-774120",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 8_650L,
            glosa = "FARMACORP PEDIDO CUIDADO PERSONAL #FC-8821",
            codEIF = "BMSC",
            cuentaDestino = "4010998877",
            cuentaDestinoMasked = "****8877",
            titularDestino = "FARMACORP S.A.",
            ciDestinatario = "1028395027",
            fechaVencimientoIso = "2026-11-26T23:30:00-04:00",
            usoUnico = true,
            codigoLectura = "LEC-FCORP-774120-OK",
        )

    catalog[QR_QUISHING_FAKE_FARMACORP] =
        ProviderDecryptedQrCobro(
            idQR = "QRC-FRAUD-661902",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 19_900L,
            glosa = "FARMACORP PROMO 50% WHATSAPP OFERTA",
            codEIF = "BUNION",
            cuentaDestino = "100009912345",
            cuentaDestinoMasked = "****2345",
            titularDestino = "JUAN CARLOS MAMANI QUISPE",
            ciDestinatario = "8392011",
            fechaVencimientoIso = "2026-11-27T12:00:00-04:00",
            usoUnico = true,
            codigoLectura = "LEC-FRAUD-661902",
        )

    catalog[QR_CONDO_EXPENSA_DIRECT] =
        ProviderDecryptedQrCobro(
            idQR = "QRC-OPENBCB-33019",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 35_000L,
            glosa = "EXPENSA NOV-2026 UNIDAD DPTO-4B",
            codEIF = "OPEN_BCB",
            cuentaDestino = "8800112233",
            cuentaDestinoMasked = "****2233",
            titularDestino = "CONDOMINIO TORRE EQUIPETROL",
            ciDestinatario = "309944021",
            fechaVencimientoIso = "2026-11-30T23:59:59-04:00",
            usoUnico = true,
            codigoLectura = "LEC-OPENBCB-33019",
        )

    catalog[QR_CIDRE_SILENT_TIMEOUT] =
        ProviderDecryptedQrCobro(
            idQR = "QRC-CIDRE-50700",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 21_400L,
            glosa = "PAGO SERVICIO CRE ENERGIA ELECTRICA",
            codEIF = "BCP",
            cuentaDestino = "2015566778",
            cuentaDestinoMasked = "****6778",
            titularDestino = "COOP RURAL DE ELECTRIFICACION CRE R.L.",
            ciDestinatario = "1028113024",
            fechaVencimientoIso = "2026-11-29T23:59:59-04:00",
            usoUnico = true,
            codigoLectura = "LEC-CIDRE-50700",
        )

    catalog[QR_STATIC_REUSABLE_MARKET] =
        ProviderDecryptedQrCobro(
            idQR = "QRC-STATIC-11002",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 3_500L,
            glosa = "PUESTO FRUTAS MERCADO ACHUMANI",
            codEIF = "BSOL",
            cuentaDestino = "7700223344",
            cuentaDestinoMasked = "****3344",
            titularDestino = "MARIA ELENA CHOQUE FLORES",
            ciDestinatario = "5910234",
            fechaVencimientoIso = "2027-12-31T23:59:59-04:00",
            usoUnico = false,
            codigoLectura = "LEC-STATIC-11002",
        )

    catalog[QR_EXPIRED_SAMPLE] =
        ProviderDecryptedQrCobro(
            idQR = "QRC-EXP-00991",
            codMoneda = CurrencyCode.BOB,
            importeMinor = 5_000L,
            glosa = "COBRO VENCIDO PRUEBA",
            codEIF = "BNB",
            cuentaDestino = "1050048821",
            cuentaDestinoMasked = "****8821",
            titularDestino = "PAGO TARJETA CREDITO TITULAR",
            ciDestinatario = "4829104",
            fechaVencimientoIso = "2020-01-01T00:00:00-04:00",
            usoUnico = true,
            codigoLectura = "LEC-EXP-00991",
        )
  }

  /** Tenant-scoped reset (`Claude P1 #5` + `Codex P1 #6`): never touches other users' state! */
  fun resetForUser(userId: UserId) {
    val uid = userId.value
    executionsByUserAndIdQr.keys.removeIf { it.first == uid }
    executionsByUserAndTxCode.keys.removeIf { it.first == uid }
  }

  fun putCustomQrFixture(hashQr: String, cobro: ProviderDecryptedQrCobro) {
    catalog[hashQr.trim()] = cobro
  }

  override fun readQr(hashQr: String, sisOrigen: String): ProviderDecryptedQrCobro? =
      catalog[hashQr.trim()]

  override fun payQr(
      userId: UserId,
      cobro: ProviderDecryptedQrCobro,
      codTransComercio: String,
  ): RailPayExecutionResult {
    val txKey = userId.value to codTransComercio
    executionsByUserAndTxCode[txKey]?.let { (boundIdQr, prevResult) ->
      check(boundIdQr == cobro.idQR) { "TX_CODE_REUSED_FOR_DIFFERENT_QR" }
      return prevResult
    }
    if (cobro.usoUnico) {
      executionsByUserAndIdQr[userId.value to cobro.idQR]?.let { existing ->
        if (existing.vaultState == VaultState.PAGADO ||
            existing.vaultState == VaultState.EN_PROCESO) {
          throw IllegalStateException(
              "SINGLE_USE_QR_ALREADY_PROCESSED:${cobro.idQR}:${existing.vaultState}")
        }
      }
    }

    val result =
        if (cobro.idQR == "QRC-CIDRE-50700") {
          RailPayExecutionResult(
              codTransComercio = codTransComercio,
              idTransEIF = "EIF-WAIT-50700",
              idTransQRC = "QRC-WAIT-50700",
              stage = RailSettlementStage.TIMEOUT_PENDING_STATUS,
              vaultState = VaultState.EN_PROCESO,
          )
        } else {
          RailPayExecutionResult(
              codTransComercio = codTransComercio,
              idTransEIF = "EIF-OK-${cobro.idQR.takeLast(5)}",
              idTransQRC = "ACC-${cobro.idQR.takeLast(5)}",
              stage = RailSettlementStage.SETTLED_FINAL,
              vaultState = VaultState.PAGADO,
          )
        }

    executionsByUserAndTxCode[txKey] = cobro.idQR to result
    executionsByUserAndIdQr[userId.value to cobro.idQR] = result
    return result
  }

  override fun queryPaymentStatus(
      userId: UserId,
      idQR: String,
      codTransComercio: String,
  ): RailPayExecutionResult {
    val txKey = userId.value to codTransComercio
    val existing =
        executionsByUserAndTxCode[txKey]?.second
            ?: executionsByUserAndIdQr[userId.value to idQR]
            ?: return RailPayExecutionResult(
                codTransComercio = codTransComercio,
                idTransEIF = "",
                idTransQRC = "",
                stage = RailSettlementStage.NOT_SENT,
                vaultState = VaultState.PENDIENTE,
            )
    if (existing.stage == RailSettlementStage.TIMEOUT_PENDING_STATUS) {
      val reconciled =
          existing.copy(
              idTransEIF = "EIF-RECON-50700",
              idTransQRC = "ACC-RECON-50700",
              stage = RailSettlementStage.SETTLED_FINAL,
              vaultState = VaultState.PAGADO,
          )
      executionsByUserAndTxCode[txKey] = idQR to reconciled
      executionsByUserAndIdQr[userId.value to idQR] = reconciled
      return reconciled
    }
    return existing
  }

  companion object {
    const val QR_BNB_CREDIT_CARD = "BCB1:ENC:9F8A7721B01C_TARJETA_BNB_145000"
    const val QR_FARMACORP_LEGIT = "BCB1:ENC:4A1190CC8823_FARMACORP_OFICIAL_08650"
    const val QR_QUISHING_FAKE_FARMACORP = "BCB1:ENC:66DEAD991022_PROMO_WHATSAPP_FAKE"
    const val QR_CONDO_EXPENSA_DIRECT = "BCB1:ENC:77BC12004911_EXPENSA_TORRE_EQ_35000"
    const val QR_CIDRE_SILENT_TIMEOUT = "BCB1:ENC:50700CIDRE99_CRE_TIMEOUT_TEST_21400"
    const val QR_STATIC_REUSABLE_MARKET = "BCB1:ENC:11002STATIC8_CASERITA_ACHUMANI_03500"
    const val QR_EXPIRED_SAMPLE = "BCB1:ENC:00991EXPIRED_TEST_SAMPLE_05000"

    const val SAMPLE_SIAT_URL_FARMACORP =
        "https://siat.impuestos.gob.bo/consulta/QR?nit=1028395027&cuf=8723AF9901BC445566778899AABBCCDDEEFF00112233445566778899&numero=44812&t=2"
    const val SAMPLE_SFC_PIPE_CRE =
        "1028113024|99120|390400112233|2026-11-20|214.00|198.00|AB-CD-12-34|4829104|0|0|0|0"

    fun defaultVerifiedMerchants(): List<VerifiedMerchantEntry> =
        listOf(
            VerifiedMerchantEntry(
                merchantId = "farmacorp",
                version = 1,
                legalName = "FARMACORP S.A.",
                nit = "1028395027",
                codEIF = "BMSC",
                cuentaDestino = "4010998877",
                brandAliases = setOf("farmacorp", "farmaclub"),
                gatewayDelegate = "TESABIZ_SIMPLE_QR",
                approvedBy1 = "ops_veronica",
                approvedBy2 = "risk_mauricio",
            ),
            VerifiedMerchantEntry(
                merchantId = "condominio_equipetrol",
                version = 1,
                legalName = "CONDOMINIO TORRE EQUIPETROL",
                nit = "309944021",
                codEIF = "OPEN_BCB",
                cuentaDestino = "8800112233",
                brandAliases = setOf("torre equipetrol"),
                gatewayDelegate = "LIBELULA_TODOTIX",
                approvedBy1 = "ops_veronica",
                approvedBy2 = "risk_mauricio",
            ),
            VerifiedMerchantEntry(
                merchantId = "cre_energia",
                version = 1,
                legalName = "COOP RURAL DE ELECTRIFICACION CRE R.L.",
                nit = "1028113024",
                codEIF = "BCP",
                cuentaDestino = "2015566778",
                brandAliases = setOf("cre", "cre energia"),
                gatewayDelegate = "SINTESIS_PAGOSNET",
                approvedBy1 = "ops_veronica",
                approvedBy2 = "risk_mauricio",
            ),
            VerifiedMerchantEntry(
                merchantId = "delapaz_energia",
                version = 1,
                legalName = "DISTRIBUIDORA DE ELECTRICIDAD LA PAZ DELAPAZ S.A.",
                nit = "1020415021",
                codEIF = "BUNION",
                cuentaDestino = "1000445566",
                brandAliases = setOf("delapaz"),
                gatewayDelegate = "SINTESIS_PAGOSNET",
                approvedBy1 = "ops_veronica",
                approvedBy2 = "risk_mauricio",
            ),
            VerifiedMerchantEntry(
                merchantId = "colegio_demo_andino",
                version = 1,
                legalName = "UNIDAD EDUCATIVA DEMO ANDINA",
                nit = "1020998811",
                codEIF = "OPEN_BCB",
                cuentaDestino = "8800554433",
                brandAliases = setOf("demo andina"),
                gatewayDelegate = "LIBELULA_TODOTIX",
                approvedBy1 = "ops_veronica",
                approvedBy2 = "risk_mauricio",
            ),
            VerifiedMerchantEntry(
                merchantId = "chavez",
                version = 1,
                legalName = "FARMACIAS CHAVEZ S.A.",
                nit = "1025678029",
                codEIF = "BNB",
                cuentaDestino = "1040776655",
                brandAliases = setOf("chavez", "farmacias chavez"),
                gatewayDelegate = "INSTALEAP_PAYMENT_LINK",
                approvedBy1 = "ops_veronica",
                approvedBy2 = "risk_mauricio",
            ),
        )
  }
}

/**
 * Partner-first synthetic Shopify/Simple-QR adapter for `Farmacorp` (`QWB-4`, `REQ-B46..B49`, `0`
 * scraping).
 */
class SyntheticFarmacorpPartnerCartAdapter(
    private val qrRail: SyntheticTesabizQrRailAdapter,
) : AssistedWebToQrPort {
  override fun requestPartnerOrderQr(
      merchantId: String,
      city: BoliviaCityCode,
      expectedTotalMinor: Long,
      buyerNit: String,
      buyerName: String,
  ): PartnerCartQrOrder {
    require(merchantId == "farmacorp") { "UNSUPPORTED_PARTNER_MERCHANT" }
    val suffix = java.util.UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
    val orderRef = "FC-$city-$suffix"
    val rawQr = "BCB1:ENC:FARMACORP_CART_${orderRef}_$expectedTotalMinor"
    val expIso = "2026-11-28T23:59:59-04:00"
    qrRail.putCustomQrFixture(
        rawQr,
        ProviderDecryptedQrCobro(
            idQR = "QRC-$orderRef",
            codMoneda = CurrencyCode.BOB,
            importeMinor = expectedTotalMinor,
            glosa = "FARMACORP PEDIDO ASISTIDO $orderRef",
            codEIF = "BMSC",
            cuentaDestino = "4010998877",
            cuentaDestinoMasked = "****8877",
            titularDestino = "FARMACORP S.A.",
            ciDestinatario = "1028395027",
            fechaVencimientoIso = expIso,
            usoUnico = true,
            codigoLectura = "LEC-$suffix",
        ))
    return PartnerCartQrOrder(
        orderRef = orderRef,
        merchantId = merchantId,
        importeMinor = expectedTotalMinor,
        codMoneda = CurrencyCode.BOB,
        expiresAtIso = expIso,
        rawQr = rawQr,
        fulfillmentSlaEs =
            "Despacho, stock y devoluciones (24–48 h hábiles en $city) gestionados por FARMACORP S.A.",
    )
  }
}
