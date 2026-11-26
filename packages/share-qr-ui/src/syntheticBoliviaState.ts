import {
  BoliviaWorkspaceSnapshot,
  computeSingleLedgerGremialClose,
  DirectBeneficiaryCollection,
  SiatInvoiceRecord,
  TaggedLedgerEntry,
  VaultQrItem,
  VaultState,
  ZeroCustodyPasanakuNotebook
} from "./types";

export const SHARE_PRESETS = {
  BNB_CARD: {
    label: "Compartir QR Tarjeta BNB (Bs 1.450,00)",
    rawPayload: "BCB1:ENC:9F8A7721B01C_TARJETA_BNB_145000",
    sourceHint: "BNB Móvil → Compartir a Zensy",
    expectedMerchantHint: "",
    userNote: "Pago mensual tarjeta Visa"
  },
  FARMACORP_OK: {
    label: "Compartir QR Farmacorp Oficial (Bs 86,50)",
    rawPayload: "BCB1:ENC:4A1190CC8823_FARMACORP_OFICIAL_08650",
    sourceHint: "Farmacorp Web → Simple QR",
    expectedMerchantHint: "Farmacorp",
    userNote: "Cuidado personal y bloqueador solar"
  },
  QUISHING_ATTACK: {
    label: "Simular Quishing WhatsApp (Falsa Promo Farmacorp)",
    rawPayload: "BCB1:ENC:66DEAD991022_PROMO_WHATSAPP_FAKE",
    sourceHint: "WhatsApp Desconocido",
    expectedMerchantHint: "Farmacorp",
    userNote: "Supuesta oferta 50% por mensaje"
  },
  CIDRE_TIMEOUT: {
    label: "Compartir QR CRE Silencio 70s (EN_PROCESO → Conciliar)",
    rawPayload: "BCB1:ENC:50700CIDRE99_CRE_TIMEOUT_TEST_21400",
    sourceHint: "App CRE → Compartir QR",
    expectedMerchantHint: "cre_energia",
    userNote: "Factura luz domicilio noviembre"
  },
  SIAT_INVOICE: {
    label: "Compartir QR Factura SIAT (Ruta Fiscal F-110 v4)",
    rawPayload:
      "https://siat.impuestos.gob.bo/consulta/QR?nit=1028395027&cuf=AA9911223344556677889900AABBCCDD&numero=78901&t=2",
    sourceHint: "PDF Factura Electrónica",
    expectedMerchantHint: "",
    userNote: "Factura electrónica SIAT"
  }
} as const;

export const SAMPLE_SIAT_XML_CRE_HOME = `<facturaElectronicaCompraVenta>
  <cabecera>
    <nitEmisor>1028113024</nitEmisor>
    <numeroFactura>88410</numeroFactura>
    <cuf>EE11223344556677889900AABBCCDDEE112233445566</cuf>
    <fechaEmision>2026-11-22T09:15:00</fechaEmision>
    <numeroDocumento>9001122</numeroDocumento>
    <montoTotal>214.00</montoTotal>
    <montoTotalSujetoIva>198.00</montoTotalSujetoIva>
    <codigoEstado>690</codigoEstado>
  </cabecera>
</facturaElectronicaCompraVenta>`;

export function createInitialSyntheticSnapshot(): BoliviaWorkspaceSnapshot {
  const vaultItems: VaultQrItem[] = [
    {
      id: "vqr_bnb_card_01",
      userId: "persona_elena_scz",
      rawQrSha256: "9f8a7721b01c4400112233445566778899aabbccddeeff001122334455667788",
      encryptedRawQr: "AES256GCM:9f8a7721",
      qrKind: "BCB_ENCRYPTED_QR",
      usoUnico: true,
      state: "PENDIENTE",
      antiQuishLevel: "KNOWN_RECIPIENT",
      antiQuishReason:
        "Destinatario conocido en tu historial verificado: PAGO TARJETA CREDITO TITULAR (BNB).",
      decryptedCobro: {
        idQR: "QRC-BNB-992014",
        codMoneda: "BOB",
        importeMinor: 145_000,
        glosa: "PAGO TARJETA VISA ORO OCT-NOV",
        codEIF: "BNB",
        cuentaDestino: "1050048821",
        cuentaDestinoMasked: "****8821",
        titularDestino: "PAGO TARJETA CREDITO TITULAR",
        ciDestinatario: "4829104",
        fechaVencimientoIso: "2026-11-28T23:59:59-04:00",
        usoUnico: true,
        codigoLectura: "LEC-BNB-992014-OK"
      },
      sourceHint: "BNB Móvil → Compartir a Zensy",
      userNote: "Pago mensual tarjeta Visa",
      plannerCommitmentId: "cmt_bnb_1450",
      railStage: "NOT_SENT",
      atsAfterMinor: 175_000,
      atsReliable: true
    },
    {
      id: "vqr_farmacorp_02",
      userId: "persona_elena_scz",
      rawQrSha256: "4a1190cc88234400112233445566778899aabbccddeeff001122334455667799",
      encryptedRawQr: "AES256GCM:4a1190cc",
      qrKind: "BCB_ENCRYPTED_QR",
      usoUnico: true,
      state: "PENDIENTE",
      antiQuishLevel: "VERIFIED_MERCHANT",
      antiQuishReason:
        "Comercio oficial verificado 4-ojos: FARMACORP S.A. (NIT 1028395027 · BMSC).",
      decryptedCobro: {
        idQR: "QRC-FCORP-774120",
        codMoneda: "BOB",
        importeMinor: 8_650,
        glosa: "FARMACORP PEDIDO CUIDADO PERSONAL #FC-8821",
        codEIF: "BMSC",
        cuentaDestino: "4010998877",
        cuentaDestinoMasked: "****8877",
        titularDestino: "FARMACORP S.A.",
        ciDestinatario: "1028395027",
        fechaVencimientoIso: "2026-11-26T23:30:00-04:00",
        usoUnico: true,
        codigoLectura: "LEC-FCORP-774120-OK"
      },
      sourceHint: "Farmacorp Web → Simple QR",
      userNote: "Cuidado personal y bloqueador solar",
      plannerCommitmentId: "cmt_fcorp_8650",
      railStage: "NOT_SENT",
      atsAfterMinor: 166_350,
      atsReliable: true
    },
    {
      id: "vqr_quishing_03",
      userId: "persona_elena_scz",
      rawQrSha256: "66dead9910224400112233445566778899aabbccddeeff001122334455667700",
      encryptedRawQr: "AES256GCM:66dead99",
      qrKind: "BCB_ENCRYPTED_QR",
      usoUnico: true,
      state: "REQUIERE_REVISION",
      antiQuishLevel: "QUISHING_SUSPECT_MISMATCH",
      antiQuishReason:
        "ALERTA ASFI ANTI-QUISHING: El mensaje/glosa menciona a FARMACORP S.A., pero el banco descifró como destinatario real a 'JUAN CARLOS MAMANI QUISPE' (BUNION ****2345). Posible sustitución fraudulenta de QR.",
      decryptedCobro: {
        idQR: "QRC-FRAUD-661902",
        codMoneda: "BOB",
        importeMinor: 19_900,
        glosa: "FARMACORP PROMO 50% WHATSAPP OFERTA",
        codEIF: "BUNION",
        cuentaDestino: "100009912345",
        cuentaDestinoMasked: "****2345",
        titularDestino: "JUAN CARLOS MAMANI QUISPE",
        ciDestinatario: "8392011",
        fechaVencimientoIso: "2026-11-27T12:00:00-04:00",
        usoUnico: true,
        codigoLectura: "LEC-FRAUD-661902"
      },
      sourceHint: "WhatsApp Desconocido",
      userNote: "Supuesta oferta 50% por mensaje",
      plannerCommitmentId: null,
      railStage: "NOT_SENT",
      atsAfterMinor: 166_350,
      atsReliable: true
    }
  ];

  const siatInvoices: SiatInvoiceRecord[] = [
    {
      id: "siat_init_01",
      userId: "persona_elena_scz",
      nitEmisor: "1028395027",
      cuf: "8723AF9901BC445566778899AABBCCDDEEFF00112233445566778899",
      numeroFactura: "44812",
      docKind: "SIAT_XML_VERIFIED",
      issuedDateIso: "2026-11-18",
      totalMinor: 18_500,
      rcIvaBaseMinor: 18_500,
      credit13Minor: 2_405,
      fiscalState: "VALIDADA",
      within120Days: true,
      linkedPlannerTxIds: ["tx_settled_18500"],
      nitComprador: "4829104",
      buyerEligibleF110: true
    }
  ];

  const directCollections: DirectBeneficiaryCollection[] = [
    {
      collectionId: "grp_condo_eq_11",
      adminUserId: "persona_elena_scz",
      kind: "CONDO_EXPENSA",
      periodKey: "2026-11",
      beneficiaryMerchantId: "condominio_equipetrol",
      beneficiaryLegalName: "CONDOMINIO TORRE EQUIPETROL",
      beneficiaryCodEif: "OPEN_BCB",
      beneficiaryCuentaMasked: "****2233",
      zensyCustodyMinor: 0,
      slots: [
        {
          slotId: "slot_4a",
          opaqueUnitCode: "DPTO-4A",
          expectedMinor: 35_000,
          settledMinor: 35_000,
          directBeneficiaryAccountMasked: "OPEN_BCB ****2233",
          providerQrReference: "DIRECT-CONDO-2026-11-DPTO-4A",
          state: "CONCILIADO_DIRECTO",
          exceptionReasonEs: null
        },
        {
          slotId: "slot_4b",
          opaqueUnitCode: "DPTO-4B",
          expectedMinor: 35_000,
          settledMinor: 0,
          directBeneficiaryAccountMasked: "OPEN_BCB ****2233",
          providerQrReference: "DIRECT-CONDO-2026-11-DPTO-4B",
          state: "PENDIENTE",
          exceptionReasonEs: null
        },
        {
          slotId: "slot_4c",
          opaqueUnitCode: "DPTO-4C",
          expectedMinor: 35_000,
          settledMinor: 30_000,
          directBeneficiaryAccountMasked: "OPEN_BCB ****2233",
          providerQrReference: "DIRECT-CONDO-2026-11-DPTO-4C",
          state: "EXCEPCION_MONTO",
          exceptionReasonEs: "Excepción de importe: esperado Bs 350,00, recibido Bs 300,00."
        }
      ]
    },
    {
      collectionId: "grp_school_sc_11",
      adminUserId: "persona_elena_scz",
      kind: "SCHOOL_FEE_OPAQUE",
      periodKey: "2026-11",
      beneficiaryMerchantId: "colegio_demo_andino",
      beneficiaryLegalName: "UNIDAD EDUCATIVA DEMO ANDINA",
      beneficiaryCodEif: "OPEN_BCB",
      beneficiaryCuentaMasked: "****4433",
      zensyCustodyMinor: 0,
      slots: [
        {
          slotId: "slot_alu1",
          opaqueUnitCode: "ALU-2026A1",
          expectedMinor: 45_000,
          settledMinor: 45_000,
          directBeneficiaryAccountMasked: "OPEN_BCB ****4433",
          providerQrReference: "DIRECT-SCHOOL-2026-11-ALU-2026A1",
          state: "CONCILIADO_DIRECTO",
          exceptionReasonEs: null
        },
        {
          slotId: "slot_alu2",
          opaqueUnitCode: "ALU-2026B2",
          expectedMinor: 45_000,
          settledMinor: 0,
          directBeneficiaryAccountMasked: "OPEN_BCB ****4433",
          providerQrReference: "DIRECT-SCHOOL-2026-11-ALU-2026B2",
          state: "PENDIENTE",
          exceptionReasonEs: null
        }
      ]
    }
  ];

  const pasanakuNotebooks: ZeroCustodyPasanakuNotebook[] = [
    {
      notebookId: "psk_equipetrol_01",
      creatorUserId: "persona_elena_scz",
      groupAlias: "Pasanaku Oficina Equipetrol",
      nonCustodialDisclaimerAccepted: true,
      legalNoticeEs:
        "AVISO REGULATORIO ASFI (Ley 393 Art. 491): Zensy NO recauda, custodia, administra ni rota fondos de pasanakus. Solo calendario y libreta informativa.",
      turns: [
        {
          turnNumber: 1,
          participantAlias: "Elena",
          dueDateIso: "2026-12-05",
          manualPeerReceiptNote: "Transferencia directa entre pares confirmada",
          markedDoneManually: true
        },
        {
          turnNumber: 2,
          participantAlias: "Rodrigo",
          dueDateIso: "2027-01-05",
          manualPeerReceiptNote: "",
          markedDoneManually: false
        }
      ]
    }
  ];

  const gremialEntries: TaggedLedgerEntry[] = [
    {
      txId: "g_sale_1",
      amountMinor: 185_000,
      scope: "MERCHANT_SALE_QR",
      description: "Ventas QR mostrador jornada"
    },
    {
      txId: "g_cogs_1",
      amountMinor: 72_000,
      scope: "MERCHANT_RESTOCK_COGS",
      description: "Reposición mercadería mayorista"
    },
    {
      txId: "g_xfer_1",
      amountMinor: 40_000,
      scope: "INTERNAL_MARGIN_TO_HOUSEHOLD",
      description: "Traspaso margen libre al hogar (0 doble conteo)"
    },
    {
      txId: "g_hh_in",
      amountMinor: 350_000,
      scope: "HOUSEHOLD_INCOME",
      description: "Ingreso mensual hogar"
    },
    {
      txId: "g_hh_out",
      amountMinor: 60_500,
      scope: "HOUSEHOLD_EXPENSE",
      description: "Gastos supermercado y servicios hogar"
    }
  ];

  return recomputeBudgetSnapshot({
    userId: "persona_elena_scz",
    productTitle: "Zensy Asistente Bolivia",
    fastAuthFrozen: false,
    defaultDemoDeviceKeyId: "hw_strongbox_scz01",
    remainingAiTurns: 15,
    maxAiTurns: 15,
    daysUntilF110Deadline: 24,
    budgetView: {
      postedExpensesMinor: 60_500,
      reservedCommitmentsMinor: 153_650,
      fiscalBackedPortionMinor: 18_500,
      availableToSpendMinor: 166_350,
      atsReliable: true
    },
    vaultItems,
    siatInvoices,
    directCollections,
    pasanakuNotebooks,
    gremialEntries,
    gremialSummary: computeSingleLedgerGremialClose(gremialEntries),
    valid120dRcIva13Minor: 2_405
  });
}

export function recomputeBudgetSnapshot(
  snap: BoliviaWorkspaceSnapshot,
  basePostedMinor = 60_500,
  initialWalletMinor = 320_000
): BoliviaWorkspaceSnapshot {
  const paidFromVaultMinor = snap.vaultItems
    .filter((i) => i.state === "PAGADO")
    .reduce((acc, i) => acc + (i.decryptedCobro?.importeMinor ?? 0), 0);

  const reservedCommitmentsMinor = snap.vaultItems
    .filter((i): i is VaultQrItem & { state: Extract<VaultState, "PENDIENTE" | "EN_PROCESO"> } =>
      i.state === "PENDIENTE" || i.state === "EN_PROCESO"
    )
    .reduce((acc, i) => acc + (i.decryptedCobro?.importeMinor ?? 0), 0);

  const postedExpensesMinor = basePostedMinor + paidFromVaultMinor;
  const walletAfterPaid = initialWalletMinor - paidFromVaultMinor;
  const linkedSiatMinor = snap.siatInvoices
    .filter((inv) => inv.linkedPlannerTxIds.length > 0 && inv.fiscalState !== "ANULADA_O_RECTIFICADA")
    .reduce((acc, inv) => acc + inv.totalMinor, 0);

  const valid120dRcIva13Minor = snap.siatInvoices
    .filter(
      (inv) =>
        inv.within120Days &&
        inv.fiscalState !== "ANULADA_O_RECTIFICADA" &&
        inv.buyerEligibleF110 !== false &&
        inv.totalMinor > 0
    )
    .reduce((acc, inv) => acc + inv.credit13Minor, 0);

  return {
    ...snap,
    valid120dRcIva13Minor,
    gremialSummary: computeSingleLedgerGremialClose(snap.gremialEntries),
    budgetView: {
      postedExpensesMinor,
      reservedCommitmentsMinor,
      fiscalBackedPortionMinor: Math.min(linkedSiatMinor, postedExpensesMinor),
      availableToSpendMinor: snap.budgetView.atsReliable
        ? walletAfterPaid - reservedCommitmentsMinor
        : null,
      atsReliable: snap.budgetView.atsReliable
    }
  };
}
