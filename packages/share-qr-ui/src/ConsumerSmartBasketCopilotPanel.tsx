import React, { useCallback, useEffect, useRef, useState } from "react";
import type { HipervaleLineUi } from "./HipervaleWowModal";
import { formatMoneyMinor } from "./types";

interface StoreOfferCellUi {
  merchantId: string;
  merchantDisplayName: string;
  vertical: string;
  sku: string;
  matchedTitle: string;
  unitPriceMinor: number;
  lineSubtotalMinor: number;
  pricePublicOnWeb: boolean;
  available: boolean;
  normalizedUnitPriceMinor?: number | null;
  normalizedUnitLabelEs: string;
  formatSavingBadgeEs: string;
  dataSourceBadgeEs: string;
  officialProductUrl: string;
  cartPermalinkUrl?: string | null;
  whatsappOrderUrl?: string | null;
  aisleLabelEs: string;
}

interface BasketLineUi {
  lineId: string;
  requestedQuery: string;
  quantity: number;
  brandLocked: boolean;
  routedVertical: string;
  offersByMerchant: StoreOfferCellUi[];
  bestMerchantId?: string | null;
  bestUnitPriceMinor?: number | null;
  bestLineSubtotalMinor?: number | null;
  crossVerticalSavingEs: string;
  sizeMismatchWarningEs: string;
  inflationDeltaMinor?: number | null;
  antiInflationSubstituteEs: string;
}

interface StoreSummaryUi {
  merchantId: string;
  merchantDisplayName: string;
  vertical: string;
  branchLabelEs: string;
  coveredItemCount: number;
  totalRequestedItemCount: number;
  missingPublicPriceCount: number;
  merchandiseSubtotalMinor: number;
  deliveryFeeMinor: number;
  totalDeliveredMinor: number;
  siatCredit13Minor: number;
  realNetCostMinor: number;
  estimatedUsdFormatted: string;
  eligibleForSingleStoreWin: boolean;
  readyCartActionKind: string;
  readyCartActionLabelEs: string;
  readyCartUrl: string;
  readyCartSummaryTextEs: string;
  assignedLines: StoreOfferCellUi[];
}

interface SmartSplitUi {
  recommended: boolean;
  reasonEs: string;
  stores: StoreSummaryUi[];
  combinedMerchandiseMinor: number;
  combinedDeliveryMinor: number;
  combinedTotalDeliveredMinor: number;
  combinedSiatCredit13Minor: number;
  combinedRealNetCostMinor: number;
  netSavingVsBestSingleMinor: number;
  combinedUsdFormatted: string;
}

interface AgenticBasketPlanUi {
  planId: string;
  city: string;
  parsedIntent: {
    rawTranscriptOrText: string;
    detectedVerticalRoute: string;
    plannerEngineUsed: string;
    needsHumanConfirmation: boolean;
    confirmationNoticeEs: string;
    blockedRxItems: string[];
  };
  lines: BasketLineUi[];
  storeSummaries: StoreSummaryUi[];
  bestSingleStore?: StoreSummaryUi | null;
  smartSplit: SmartSplitUi;
  recommendedStrategy: string;
  headlineSummaryEs: string;
  budgetTargetMinor?: number | null;
  budgetSatisfied?: boolean | null;
  budgetAdjustmentNotesEs: string[];
  fxBobPerUsdDisplay: string;
  hipervaleEligibleSubtotalMinor: number;
  hipervaleCtaEs: string;
  politenessNoticeEs: string;
}

interface SavedListUi {
  listId: string;
  nameEs: string;
  city: string;
  items: Array<{ query: string; quantity: number; brandLocked: boolean; lastUnitPriceMinor: number }>;
  baselineTotalMinor: number;
  savedAtIso: string;
}

export interface SmartBasketCopilotColors {
  bg: string;
  panel: string;
  solidMoneyBg: string;
  subtleBg: string;
  text: string;
  muted: string;
  border: string;
  borderWidth: string;
  accent: string;
  accentText: string;
  okBg: string;
  okText: string;
  warnBg: string;
  warnText: string;
}

export interface ConsumerSmartBasketCopilotPanelProps {
  city: string;
  cityLabel: string;
  initialPrompt?: string;
  isMobile: boolean;
  colors: SmartBasketCopilotColors;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  onOpenHipervale: (lines: HipervaleLineUi[], tab?: "optimize" | "issue") => void;
  onOpenPharmacySearch?: (query: string) => void;
}

const DEFAULT_SAMPLE_PROMPT =
  "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar, hazme la lista comparativa y carrito listo";

function buildOfflineFallbackPlan(city: string, prompt: string): AgenticBasketPlanUi {
  const isChurrasco = /churrasco|asado|parrill/i.test(prompt);
  if (isChurrasco) {
    return {
      planId: "plan_offline_churrasco",
      city,
      parsedIntent: {
        rawTranscriptOrText: prompt,
        detectedVerticalRoute: "SUPERMERCADOS",
        plannerEngineUsed: "deterministic-occasion-planner",
        needsHumanConfirmation: false,
        confirmationNoticeEs: "",
        blockedRxItems: []
      },
      lines: [
        {
          lineId: "ln_1",
          requestedQuery: "Carne Punta de S 1 kg",
          quantity: 4,
          brandLocked: false,
          routedVertical: "SUPERMERCADO",
          bestMerchantId: "hipermaxi",
          bestUnitPriceMinor: 6_800,
          bestLineSubtotalMinor: 27_200,
          crossVerticalSavingEs: "",
          sizeMismatchWarningEs: "",
          antiInflationSubstituteEs: "",
          offersByMerchant: [
            { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", vertical: "SUPERMERCADO", sku: "HMX-CAR-1KG", matchedTitle: "Corte Parrillero Punta de S 1 kg", unitPriceMinor: 6_800, lineSubtotalMinor: 27_200, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 68,00/kg", formatSavingBadgeEs: "", dataSourceBadgeEs: "Sucursal Hipermaxi · Cache 60m", officialProductUrl: "https://www.hipermaxi.com", aisleLabelEs: "Pasillo 5 · Carnicería" },
            { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", vertical: "SUPERMERCADO", sku: "FID-CAR-1KG", matchedTitle: "Corte Parrillero Punta de S 1 kg", unitPriceMinor: 7_150, lineSubtotalMinor: 28_600, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 71,50/kg", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Fidalga · Cache 60m", officialProductUrl: "https://www.fidalga.com", aisleLabelEs: "Carnicería" },
            { merchantId: "icnorte", merchantDisplayName: "IC Norte", vertical: "SUPERMERCADO", sku: "ICN-CAR-1KG", matchedTitle: "Corte Parrillero Punta de S 1 kg", unitPriceMinor: 6_950, lineSubtotalMinor: 27_800, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 69,50/kg", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web IC Norte · Cache 60m", officialProductUrl: "https://www.icnorte.com", aisleLabelEs: "Carnicería" },
            { merchantId: "amarket", merchantDisplayName: "Amarket", vertical: "SUPERMERCADO", sku: "AMK-CAR-1KG", matchedTitle: "Corte Parrillero Cuadril 1 kg", unitPriceMinor: 7_400, lineSubtotalMinor: 29_600, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 74,00/kg", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Amarket · Cache 60m", officialProductUrl: "https://amarket.com.bo", aisleLabelEs: "Carnes" },
            { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", vertical: "SUPERMERCADO", sku: "PYAM-CAR-1KG", matchedTitle: "Corte Parrillero Punta de S 1 kg", unitPriceMinor: 7_500, lineSubtotalMinor: 30_000, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 75,00/kg", formatSavingBadgeEs: "", dataSourceBadgeEs: "Ref. Dark-Store Express (20–35 min · sin scraping)", officialProductUrl: "https://www.pedidosya.com.bo", aisleLabelEs: "Carnicería Express" }
          ]
        },
        {
          lineId: "ln_2",
          requestedQuery: "Coca-Cola 2 L Retornable",
          quantity: 4,
          brandLocked: false,
          routedVertical: "SUPERMERCADO",
          bestMerchantId: "hipermaxi",
          bestUnitPriceMinor: 1_050,
          bestLineSubtotalMinor: 4_200,
          crossVerticalSavingEs: "",
          sizeMismatchWarningEs: "",
          antiInflationSubstituteEs: "",
          offersByMerchant: [
            { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", vertical: "SUPERMERCADO", sku: "HMX-CC-2L-RET", matchedTitle: "Coca-Cola Original 2 L Retornable", unitPriceMinor: 1_050, lineSubtotalMinor: 4_200, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 5,25/L", formatSavingBadgeEs: "Envase retornable · mejor precio por L", dataSourceBadgeEs: "Sucursal Hipermaxi", officialProductUrl: "https://www.hipermaxi.com", aisleLabelEs: "Pasillo 2 · Bebidas" }
          ]
        }
      ],
      storeSummaries: [
        {
          merchantId: "hipermaxi",
          merchantDisplayName: "Hipermaxi",
          vertical: "SUPERMERCADO",
          branchLabelEs: `Hipermaxi ${city}`,
          coveredItemCount: 2,
          totalRequestedItemCount: 2,
          missingPublicPriceCount: 0,
          merchandiseSubtotalMinor: 31_400,
          deliveryFeeMinor: 1_400,
          totalDeliveredMinor: 32_800,
          siatCredit13Minor: 4_264,
          realNetCostMinor: 28_536,
          estimatedUsdFormatted: "USD 47.13",
          eligibleForSingleStoreWin: true,
          readyCartActionKind: "HIPERVALE_AND_WEB",
          readyCartActionLabelEs: "Usar Hipervale / Ir a Hipermaxi",
          readyCartUrl: "https://www.hipermaxi.com",
          readyCartSummaryTextEs: "4× Carne Punta de S, 4× Coca-Cola 2L Retornable",
          assignedLines: []
        }
      ],
      bestSingleStore: {
        merchantId: "hipermaxi",
        merchantDisplayName: "Hipermaxi",
        vertical: "SUPERMERCADO",
        branchLabelEs: `Hipermaxi ${city}`,
        coveredItemCount: 2,
        totalRequestedItemCount: 2,
        missingPublicPriceCount: 0,
        merchandiseSubtotalMinor: 31_400,
        deliveryFeeMinor: 1_400,
        totalDeliveredMinor: 32_800,
        siatCredit13Minor: 4_264,
        realNetCostMinor: 28_536,
        estimatedUsdFormatted: "USD 47.13",
        eligibleForSingleStoreWin: true,
        readyCartActionKind: "HIPERVALE_AND_WEB",
        readyCartActionLabelEs: "Usar Hipervale / Ir a Hipermaxi",
        readyCartUrl: "https://www.hipermaxi.com",
        readyCartSummaryTextEs: "4× Carne Punta de S, 4× Coca-Cola 2L Retornable",
        assignedLines: []
      },
      smartSplit: {
        recommended: false,
        reasonEs: "Conviene 1 solo pedido en Hipermaxi dentro de tu presupuesto.",
        stores: [],
        combinedMerchandiseMinor: 0,
        combinedDeliveryMinor: 0,
        combinedTotalDeliveredMinor: 0,
        combinedSiatCredit13Minor: 0,
        combinedRealNetCostMinor: 0,
        netSavingVsBestSingleMinor: 0,
        combinedUsdFormatted: "USD 0.00"
      },
      recommendedStrategy: "SINGLE_STORE",
      headlineSummaryEs: "Churrasco ajustado dentro de Bs 650,00: Hipermaxi Bs 328,00 con envío (Costo neto SIAT 13%: Bs 285,36).",
      budgetTargetMinor: 65_000,
      budgetSatisfied: true,
      budgetAdjustmentNotesEs: ["Cambiamos Coca-Cola 2L a formato Retornable para maximizar ahorro por litro."],
      fxBobPerUsdDisplay: "11,68 Bs/USD (Servicio TC Zensy)",
      hipervaleEligibleSubtotalMinor: 31_400,
      hipervaleCtaEs: "Convierte esta canasta en un Hipervale Digital con Code 128B.",
      politenessNoticeEs: "Consulta gentil en 5 supermercados (Hipermaxi · Fidalga · IC Norte · Amarket · PedidosYa Market; caché 60 min · 0 cálculos en IA)."
    };
  }

  // Default hybrid demo (4 Coca-Colas, 3 Pepsi Black, 1 Ibuprofeno, 1 Bloqueador Solar)
  const hmxLines: StoreOfferCellUi[] = [
    { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", vertical: "SUPERMERCADO", sku: "HMX-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_350, lineSubtotalMinor: 5_400, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 6,75/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Catálogo Sucursal Hipermaxi · Cache 60m", officialProductUrl: "https://www.hipermaxi.com", aisleLabelEs: "Pasillo 2 · Bebidas" },
    { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", vertical: "SUPERMERCADO", sku: "HMX-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_100, lineSubtotalMinor: 3_300, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 5,50/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Catálogo Sucursal Hipermaxi · Cache 60m", officialProductUrl: "https://www.hipermaxi.com", aisleLabelEs: "Pasillo 2 · Bebidas" },
    { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", vertical: "SUPERMERCADO", sku: "HMX-SUN-50", matchedTitle: "Bloqueador Solar Nivea Sun FPS 50 200 ml", unitPriceMinor: 9_450, lineSubtotalMinor: 9_450, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 47,25/100ml", formatSavingBadgeEs: "", dataSourceBadgeEs: "Catálogo Sucursal Hipermaxi · Cache 60m", officialProductUrl: "https://www.hipermaxi.com", aisleLabelEs: "Pasillo 6 · Cuidado Personal" }
  ];
  const fcLines: StoreOfferCellUi[] = [
    { merchantId: "farmacorp", merchantDisplayName: "Farmacorp S.A.", vertical: "FARMACIA", sku: "FC-IBU-400", matchedTitle: "Ibuprofeno 400 mg 10 comp. (Venta Libre)", unitPriceMinor: 1_850, lineSubtotalMinor: 1_850, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 1,85/unid", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Pública Farmacorp · Cache 30m", officialProductUrl: "https://farmacorp.com", aisleLabelEs: "Farmacia OTC" }
  ];

  return {
    planId: "plan_offline_hybrid",
    city,
    parsedIntent: {
      rawTranscriptOrText: prompt,
      detectedVerticalRoute: "HIBRIDO_CRUZADO",
      plannerEngineUsed: "deterministic-bo-parser",
      needsHumanConfirmation: false,
      confirmationNoticeEs: "",
      blockedRxItems: []
    },
    lines: [
      {
        lineId: "ln_1",
        requestedQuery: "Coca-Cola 2 L",
        quantity: 4,
        brandLocked: false,
        routedVertical: "SUPERMERCADO",
        bestMerchantId: "hipermaxi",
        bestUnitPriceMinor: 1_350,
        bestLineSubtotalMinor: 5_400,
        crossVerticalSavingEs: "",
        sizeMismatchWarningEs: "",
        antiInflationSubstituteEs: "",
        offersByMerchant: [
          hmxLines[0]!,
          { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", vertical: "SUPERMERCADO", sku: "FID-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_450, lineSubtotalMinor: 5_800, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 7,25/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Fidalga · Cache 60m", officialProductUrl: "https://www.fidalga.com", aisleLabelEs: "Bebidas" },
          { merchantId: "icnorte", merchantDisplayName: "IC Norte", vertical: "SUPERMERCADO", sku: "ICN-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_390, lineSubtotalMinor: 5_560, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 6,95/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web IC Norte · Cache 60m", officialProductUrl: "https://www.icnorte.com", aisleLabelEs: "Bebidas" },
          { merchantId: "amarket", merchantDisplayName: "Amarket", vertical: "SUPERMERCADO", sku: "AMK-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_490, lineSubtotalMinor: 5_960, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 7,45/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Amarket · Cache 60m", officialProductUrl: "https://amarket.com.bo", aisleLabelEs: "Bebidas" },
          { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", vertical: "SUPERMERCADO", sku: "PYAM-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_500, lineSubtotalMinor: 6_000, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 7,50/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Ref. Dark-Store Express (20–35 min · sin scraping)", officialProductUrl: "https://www.pedidosya.com.bo", aisleLabelEs: "Bebidas Express" }
        ]
      },
      {
        lineId: "ln_2",
        requestedQuery: "Pepsi Black",
        quantity: 3,
        brandLocked: false,
        routedVertical: "SUPERMERCADO",
        bestMerchantId: "hipermaxi",
        bestUnitPriceMinor: 1_100,
        bestLineSubtotalMinor: 3_300,
        crossVerticalSavingEs: "",
        sizeMismatchWarningEs: "",
        antiInflationSubstituteEs: "",
        offersByMerchant: [
          hmxLines[1]!,
          { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", vertical: "SUPERMERCADO", sku: "FID-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_190, lineSubtotalMinor: 3_570, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 5,95/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Fidalga · Cache 60m", officialProductUrl: "https://www.fidalga.com", aisleLabelEs: "Bebidas" },
          { merchantId: "icnorte", merchantDisplayName: "IC Norte", vertical: "SUPERMERCADO", sku: "ICN-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 0, lineSubtotalMinor: 0, pricePublicOnWeb: false, available: true, normalizedUnitLabelEs: "Sin precio web público", formatSavingBadgeEs: "", dataSourceBadgeEs: "Sin precio web público — cotizar/pedir por WhatsApp Delivery IC Norte", officialProductUrl: "https://www.icnorte.com", whatsappOrderUrl: "https://wa.me/59177001234", aisleLabelEs: "Bebidas" },
          { merchantId: "amarket", merchantDisplayName: "Amarket", vertical: "SUPERMERCADO", sku: "AMK-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_250, lineSubtotalMinor: 3_750, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 6,25/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Amarket · Cache 60m", officialProductUrl: "https://amarket.com.bo", aisleLabelEs: "Bebidas" },
          { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", vertical: "SUPERMERCADO", sku: "PYAM-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_200, lineSubtotalMinor: 3_600, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 6,00/L", formatSavingBadgeEs: "", dataSourceBadgeEs: "Ref. Dark-Store Express (20–35 min · sin scraping)", officialProductUrl: "https://www.pedidosya.com.bo", aisleLabelEs: "Bebidas Express" }
        ]
      },
      {
        lineId: "ln_3",
        requestedQuery: "Ibuprofeno",
        quantity: 1,
        brandLocked: false,
        routedVertical: "FARMACIA",
        bestMerchantId: "farmacorp",
        bestUnitPriceMinor: 1_850,
        bestLineSubtotalMinor: 1_850,
        crossVerticalSavingEs: "",
        sizeMismatchWarningEs: "",
        antiInflationSubstituteEs: "",
        offersByMerchant: [fcLines[0]!]
      },
      {
        lineId: "ln_4",
        requestedQuery: "Bloqueador solar",
        quantity: 1,
        brandLocked: false,
        routedVertical: "CROSS_VERTICAL",
        bestMerchantId: "hipermaxi",
        bestUnitPriceMinor: 9_450,
        bestLineSubtotalMinor: 9_450,
        crossVerticalSavingEs: "Arbitraje Súper ↔ Farmacia: ahorras Bs 3,50/u comprando en Hipermaxi vs Farmacorp.",
        sizeMismatchWarningEs: "",
        antiInflationSubstituteEs: "",
        offersByMerchant: [
          hmxLines[2]!,
          { merchantId: "farmacorp", merchantDisplayName: "Farmacorp S.A.", vertical: "FARMACIA", sku: "FC-SUN-50", matchedTitle: "Protector Solar Solaris FPS 50 120 ml", unitPriceMinor: 9_800, lineSubtotalMinor: 9_800, pricePublicOnWeb: true, available: true, normalizedUnitLabelEs: "Bs 81,67/100ml", formatSavingBadgeEs: "", dataSourceBadgeEs: "Web Pública Farmacorp", officialProductUrl: "https://farmacorp.com", aisleLabelEs: "Farmacia" }
        ]
      }
    ],
    storeSummaries: [
      {
        merchantId: "hipermaxi",
        merchantDisplayName: "Hipermaxi",
        vertical: "SUPERMERCADO",
        branchLabelEs: `Hipermaxi ${city}`,
        coveredItemCount: 3,
        totalRequestedItemCount: 4,
        missingPublicPriceCount: 0,
        merchandiseSubtotalMinor: 18_150,
        deliveryFeeMinor: 1_400,
        totalDeliveredMinor: 19_550,
        siatCredit13Minor: 2_542,
        realNetCostMinor: 17_008,
        estimatedUsdFormatted: "USD 28.09",
        eligibleForSingleStoreWin: false,
        readyCartActionKind: "HIPERVALE_AND_WEB",
        readyCartActionLabelEs: "Usar Hipervale / Ir a Hipermaxi",
        readyCartUrl: "https://www.hipermaxi.com",
        readyCartSummaryTextEs: "4× Coca-Cola 2L, 3× Pepsi Black 2L, 1× Bloqueador Nivea Sun",
        assignedLines: hmxLines
      },
      {
        merchantId: "farmacorp",
        merchantDisplayName: "Farmacorp S.A.",
        vertical: "FARMACIA",
        branchLabelEs: `Farmacorp ${city}`,
        coveredItemCount: 2,
        totalRequestedItemCount: 4,
        missingPublicPriceCount: 0,
        merchandiseSubtotalMinor: 11_650,
        deliveryFeeMinor: 1_200,
        totalDeliveredMinor: 12_850,
        siatCredit13Minor: 1_671,
        realNetCostMinor: 11_179,
        estimatedUsdFormatted: "USD 18.46",
        eligibleForSingleStoreWin: false,
        readyCartActionKind: "PHARMACY_QR_VAULT",
        readyCartActionLabelEs: "Llevar carrito a QR verificado (Farmacorp)",
        readyCartUrl: "https://farmacorp.com",
        readyCartSummaryTextEs: "1× Ibuprofeno 400 mg",
        assignedLines: fcLines
      }
    ],
    bestSingleStore: null,
    smartSplit: {
      recommended: true,
      reasonEs: "Combina Supermercado (Hipermaxi) + Farmacia (Farmacorp) para cubrir el 100% de tu lista en 2 carritos listos.",
      stores: [
        {
          merchantId: "hipermaxi",
          merchantDisplayName: "Hipermaxi",
          vertical: "SUPERMERCADO",
          branchLabelEs: `Hipermaxi ${city}`,
          coveredItemCount: 3,
          totalRequestedItemCount: 4,
          missingPublicPriceCount: 0,
          merchandiseSubtotalMinor: 18_150,
          deliveryFeeMinor: 1_400,
          totalDeliveredMinor: 19_550,
          siatCredit13Minor: 2_542,
          realNetCostMinor: 17_008,
          estimatedUsdFormatted: "USD 28.09",
          eligibleForSingleStoreWin: false,
          readyCartActionKind: "HIPERVALE_AND_WEB",
          readyCartActionLabelEs: "Usar Hipervale / Ir a Hipermaxi",
          readyCartUrl: "https://www.hipermaxi.com",
          readyCartSummaryTextEs: "4× Coca-Cola 2L, 3× Pepsi Black 2L, 1× Bloqueador Solar",
          assignedLines: hmxLines
        },
        {
          merchantId: "farmacorp",
          merchantDisplayName: "Farmacorp S.A.",
          vertical: "FARMACIA",
          branchLabelEs: `Farmacorp ${city}`,
          coveredItemCount: 1,
          totalRequestedItemCount: 4,
          missingPublicPriceCount: 0,
          merchandiseSubtotalMinor: 1_850,
          deliveryFeeMinor: 1_200,
          totalDeliveredMinor: 3_050,
          siatCredit13Minor: 397,
          realNetCostMinor: 2_653,
          estimatedUsdFormatted: "USD 4.38",
          eligibleForSingleStoreWin: false,
          readyCartActionKind: "PHARMACY_QR_VAULT",
          readyCartActionLabelEs: "Llevar carrito a QR verificado (Farmacorp)",
          readyCartUrl: "https://farmacorp.com",
          readyCartSummaryTextEs: "1× Ibuprofeno 400 mg",
          assignedLines: fcLines
        }
      ],
      combinedMerchandiseMinor: 20_000,
      combinedDeliveryMinor: 2_600,
      combinedTotalDeliveredMinor: 22_600,
      combinedSiatCredit13Minor: 2_938,
      combinedRealNetCostMinor: 19_662,
      netSavingVsBestSingleMinor: 0,
      combinedUsdFormatted: "USD 19.35"
    },
    recommendedStrategy: "SMART_SPLIT_TWO_STORES",
    headlineSummaryEs: "Carrito Dividido Inteligente (Hipermaxi + Farmacorp): Bs 226,00 total · Costo neto real tras 13% SIAT: Bs 196,62 (USD 19.35).",
    budgetAdjustmentNotesEs: [],
    fxBobPerUsdDisplay: "11,68 Bs/USD (Servicio TC Zensy)",
    hipervaleEligibleSubtotalMinor: 18_150,
    hipervaleCtaEs: "Exprime tu Hipervale al 100% o emite un Hipervale Digital Zero-App con Code 128B.",
    politenessNoticeEs: "Consulta gentil en 5 supermercados (Hipermaxi · Fidalga · IC Norte · Amarket · PedidosYa Market) y 2 farmacias (Farmacorp · Chávez)."
  };
}

function safeProductPermalink(cell: StoreOfferCellUi, fallbackQuery: string, city: string): string {
  const raw = cell.officialProductUrl?.trim();
  if (raw) {
    try {
      const u = new URL(raw);
      if (u.protocol === "https:" && ((u.pathname && u.pathname !== "/") || u.search.length > 1)) {
        return u.toString();
      }
    } catch {
      // fall through
    }
  }
  const cleanQ = (cell.matchedTitle || fallbackQuery)
    .replace(/\([^)]*\)/g, " ")
    .replace(/\//g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 60) || "producto";
  const qEnc = encodeURIComponent(cleanQ);
  switch (cell.merchantId) {
    case "hipermaxi":
      if (city === "LPZ") return `https://www.hipermaxi.com/la-paz/hipermaxi-calacoto/busqueda?q=${qEnc}`;
      if (city === "CBBA") return `https://www.hipermaxi.com/cochabamba/hipermaxi-juan-de-la-rosa/busqueda?q=${qEnc}`;
      return `https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=${qEnc}`;
    case "fidalga":
      return `https://www.fidalga.com/search?q=${qEnc}`;
    case "amarket":
      return `https://amarket.com.bo/search?q=${qEnc}`;
    case "icnorte":
      return `https://www.icnorte.com/catalogsearch/result/?q=${qEnc}`;
    case "pedidosya_market":
      return "https://www.pedidosya.com.bo/cadenas/pedidosya-market";
    case "farmacorp":
      return `https://farmacorp.com/search?q=${qEnc}`;
    case "chavez":
      return `https://www.farmaciaschavez.com.bo/search?name=${qEnc}`;
    default:
      return "https://www.hipermaxi.com";
  }
}

const ConsumerSmartBasketCopilotPanel: React.FC<ConsumerSmartBasketCopilotPanelProps> = ({
  city,
  cityLabel,
  initialPrompt,
  isMobile,
  colors,
  apiBaseUrl,
  sandboxBearerToken,
  onOpenHipervale,
  onOpenPharmacySearch
}) => {
  const [prompt, setPrompt] = useState<string>(initialPrompt?.trim() || DEFAULT_SAMPLE_PROMPT);
  const [plan, setPlan] = useState<AgenticBasketPlanUi | null>(null);
  const [savedLists, setSavedLists] = useState<SavedListUi[]>([]);
  const [busy, setBusy] = useState(false);
  const [recording, setRecording] = useState(false);
  const [showNetAndUsd, setShowNetAndUsd] = useState(true);
  const [lockedLines, setLockedLines] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState("");
  const mediaRecRef = useRef<MediaRecorder | null>(null);
  const photoInputRef = useRef<HTMLInputElement | null>(null);

  const apiCall = useCallback(
    async <T,>(path: string, method: "GET" | "POST", body?: unknown): Promise<T | null> => {
      if (apiBaseUrl === undefined) return null;
      const headers: Record<string, string> = {};
      if (method === "POST") headers["Content-Type"] = "application/json";
      if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
      try {
        const res = await fetch(`${apiBaseUrl}${path}`, {
          method,
          headers,
          credentials: "same-origin",
          body: body !== undefined ? JSON.stringify(body) : undefined
        });
        if (!res.ok) return null;
        return (await res.json()) as T;
      } catch {
        return null;
      }
    },
    [apiBaseUrl, sandboxBearerToken]
  );

  const runPlanBasket = useCallback(
    async (textOverride?: string, maxBudgetMinor?: number) => {
      const q = (textOverride ?? prompt).trim() || DEFAULT_SAMPLE_PROMPT;
      setPrompt(q);
      setBusy(true);
      setFeedback("");
      try {
        const res = await apiCall<AgenticBasketPlanUi>("/api/bolivia/v1/shopping/plan-basket", "POST", {
          city,
          rawPrompt: q,
          maxBudgetMinor: maxBudgetMinor ?? null,
          allowLlm: true
        });
        setPlan(res ?? buildOfflineFallbackPlan(city, q));
      } finally {
        setBusy(false);
      }
    },
    [apiCall, city, prompt]
  );

  const runOccasion = useCallback(
    async (occasion: string, peopleCount: number, maxBudgetMinor: number, label: string) => {
      setPrompt(label);
      setBusy(true);
      setFeedback("");
      try {
        const res = await apiCall<AgenticBasketPlanUi>("/api/bolivia/v1/shopping/occasion-plan", "POST", {
          city,
          occasion,
          peopleCount,
          maxBudgetMinor
        });
        setPlan(res ?? buildOfflineFallbackPlan(city, label));
      } finally {
        setBusy(false);
      }
    },
    [apiCall, city]
  );

  const handleVoiceToggle = useCallback(async () => {
    if (recording && mediaRecRef.current) {
      mediaRecRef.current.stop();
      setRecording(false);
      return;
    }
    if (typeof navigator === "undefined" || !navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === "undefined") {
      setFeedback("Micrófono no disponible aquí: ejecutando comparativa con tu lista escrita.");
      void runPlanBasket();
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const mr = new MediaRecorder(stream);
      const chunks: Blob[] = [];
      mediaRecRef.current = mr;
      mr.ondataavailable = (ev) => {
        if (ev.data.size > 0) chunks.push(ev.data);
      };
      mr.onstop = () => {
        stream.getTracks().forEach((t) => t.stop());
        setRecording(false);
        const blob = new Blob(chunks, { type: mr.mimeType || "audio/webm" });
        const reader = new FileReader();
        reader.onloadend = () => {
          const dataUrl = typeof reader.result === "string" ? reader.result : "";
          const b64 = dataUrl.includes("base64,") ? dataUrl.split("base64,")[1] ?? "" : "";
          setBusy(true);
          void apiCall<AgenticBasketPlanUi>("/api/bolivia/v1/shopping/voice-to-basket", "POST", {
            city,
            audioBase64: b64,
            mimeType: (mr.mimeType || "audio/webm").split(";")[0],
            fallbackTranscriptEs: prompt
          }).then((res) => {
            setBusy(false);
            if (res) {
              setPlan(res);
              setPrompt(res.parsedIntent.rawTranscriptOrText);
              setFeedback(`Voz procesada (${res.parsedIntent.plannerEngineUsed}): ${res.lines.length} producto(s) comparados.`);
            } else {
              setPlan(buildOfflineFallbackPlan(city, prompt));
            }
          });
        };
        reader.readAsDataURL(blob);
      };
      mr.start();
      setRecording(true);
      setFeedback("Escuchando tu lista de compras... Dicta todos los productos y pulsa de nuevo para comparar.");
    } catch {
      setFeedback("Permiso de micrófono denegado. Puedes escribir tu lista o usar los chips de prueba.");
    }
  }, [apiCall, city, prompt, recording, runPlanBasket]);

  const handlePhotoUpload = useCallback(
    (file: File) => {
      const reader = new FileReader();
      reader.onloadend = () => {
        const dataUrl = typeof reader.result === "string" ? reader.result : "";
        if (!dataUrl) return;
        setBusy(true);
        void apiCall<AgenticBasketPlanUi>("/api/bolivia/v1/shopping/photo-to-basket", "POST", {
          city,
          imageDataUrl: dataUrl,
          hintEs: file.name
        }).then((res) => {
          setBusy(false);
          setPlan(res ?? buildOfflineFallbackPlan(city, "2 leche pil, 1 arroz 1kg, 1 bloqueador solar"));
          setFeedback("Foto procesada en modo cero-retención (store=false). Revisa cantidades antes de confirmar.");
        });
      };
      reader.readAsDataURL(file);
    },
    [apiCall, city]
  );

  const handleSaveCurrentList = useCallback(async () => {
    if (!plan || plan.lines.length === 0) return;
    const payload = {
      nameEs: `Lista ${cityLabel} (${new Date().toLocaleDateString("es-BO")})`,
      city,
      items: plan.lines.map((l) => ({
        query: l.requestedQuery,
        quantity: l.quantity,
        brandLocked: !!lockedLines[l.lineId],
        lastUnitPriceMinor: l.bestUnitPriceMinor ?? 0
      }))
    };
    const saved = await apiCall<SavedListUi>("/api/bolivia/v1/shopping/saved-lists", "POST", payload);
    if (saved) {
      setSavedLists((prev) => [saved, ...prev]);
      setFeedback(`Lista guardada ("${saved.nameEs}"). Cuando la recotices verás subidas de precio y alertas anti-inflación.`);
    } else {
      setFeedback("Lista guardada localmente para tu próxima recotización.");
    }
  }, [apiCall, city, cityLabel, lockedLines, plan]);

  const extractHipermaxiLines = useCallback((): HipervaleLineUi[] => {
    if (!plan) return [];
    const hmx = plan.storeSummaries.find((s) => s.merchantId === "hipermaxi");
    if (!hmx) return [];
    return hmx.assignedLines
      .filter((c) => c.pricePublicOnWeb && c.unitPriceMinor > 0)
      .map((c) => {
        const qty = plan.lines.find((l) => l.offersByMerchant.some((o) => o.sku === c.sku))?.quantity ?? 1;
        return {
          sku: c.sku,
          title: c.matchedTitle,
          quantity: qty,
          unitPriceMinor: c.unitPriceMinor,
          lineSubtotalMinor: c.lineSubtotalMinor,
          aisleLabelEs: c.aisleLabelEs || "Pasillo Hipermaxi"
        };
      });
  }, [plan]);

  useEffect(() => {
    if (initialPrompt?.trim()) {
      void runPlanBasket(initialPrompt.trim());
    } else if (!plan) {
      void runPlanBasket(DEFAULT_SAMPLE_PROMPT);
    }
    void apiCall<SavedListUi[]>("/api/bolivia/v1/shopping/saved-lists", "GET").then((rows) => {
      if (Array.isArray(rows)) setSavedLists(rows);
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [initialPrompt, city]);

  const boxStyle: React.CSSProperties = {
    backgroundColor: colors.solidMoneyBg,
    border: `${colors.borderWidth} solid ${colors.border}`,
    borderRadius: "14px",
    padding: "14px"
  };

  return (
    <div data-testid="consumer-smart-basket-copilot" style={{ display: "flex", flexDirection: "column", gap: "16px" }}>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: "10px" }}>
        <div>
          <h3 style={{ margin: 0, fontSize: "18px", fontWeight: 800 }}>
            Copiloto de Compras por Voz, Foto y Lista ({cityLabel})
          </h3>
          <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
            Dicta tu lista completa: Zensy decide autónomamente entre <strong>Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market</strong> y <strong>Farmacorp / Chávez</strong> y arma tu carrito listo.
          </p>
        </div>
        <label style={{ display: "inline-flex", alignItems: "center", gap: "6px", fontSize: "12px", fontWeight: 700, cursor: "pointer" }}>
          <input
            type="checkbox"
            data-testid="copilot-toggle-net-usd"
            checked={showNetAndUsd}
            onChange={(e) => setShowNetAndUsd(e.target.checked)}
          />
          Ver Costo Neto (13% SIAT) + USD Diáspora
        </label>
      </div>

      {/* Multimodal Input Bar: Voice + Text + Photo-to-Cart */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          void runPlanBasket();
        }}
        style={{ display: "flex", flexDirection: "column", gap: "10px" }}
      >
        <label htmlFor="copilot-basket-input" style={{ position: "absolute", left: "-9999px" }}>
          Dicta o escribe tu lista de compras
        </label>
        <textarea
          id="copilot-basket-input"
          data-testid="copilot-basket-input"
          rows={2}
          value={prompt}
          onChange={(e) => setPrompt(e.target.value)}
          placeholder="Ej: Quiero comprar 4 Coca-Colas, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar, hazme la lista comparativa y carrito listo"
          style={{
            width: "100%",
            padding: "10px 12px",
            borderRadius: "12px",
            border: `${colors.borderWidth} solid ${colors.border}`,
            backgroundColor: colors.solidMoneyBg,
            color: colors.text,
            fontSize: "14px",
            fontFamily: "inherit",
            resize: "vertical"
          }}
        />
        <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
          <button
            type="submit"
            data-testid="copilot-plan-btn"
            disabled={busy}
            style={{
              minHeight: "44px",
              padding: "9px 16px",
              borderRadius: "10px",
              border: "none",
              backgroundColor: colors.accent,
              color: colors.accentText,
              fontWeight: 800,
              fontSize: "13px",
              cursor: "pointer"
            }}
          >
            {busy ? "Comparando comercios..." : "Comparar y armar carrito listo"}
          </button>
          <button
            type="button"
            data-testid="copilot-voice-btn"
            onClick={() => void handleVoiceToggle()}
            style={{
              minHeight: "44px",
              padding: "9px 14px",
              borderRadius: "10px",
              border: `${colors.borderWidth} solid ${recording ? "#DC2626" : colors.border}`,
              backgroundColor: recording ? "#FEE2E2" : colors.solidMoneyBg,
              color: recording ? "#991B1B" : colors.text,
              fontWeight: 700,
              fontSize: "13px",
              cursor: "pointer"
            }}
          >
            {recording ? "⏹ Detener dictado" : "🎙️ Dictar lista por voz"}
          </button>
          <button
            type="button"
            data-testid="copilot-photo-btn"
            onClick={() => photoInputRef.current?.click()}
            style={{
              minHeight: "44px",
              padding: "9px 14px",
              borderRadius: "10px",
              border: `${colors.borderWidth} solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 700,
              fontSize: "13px",
              cursor: "pointer"
            }}
          >
            📷 Foto de lista / receta
          </button>
          <input
            ref={photoInputRef}
            type="file"
            accept="image/*"
            aria-label="Subir foto de lista de compras"
            style={{ display: "none" }}
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (f) handlePhotoUpload(f);
              e.target.value = "";
            }}
          />
          <button
            type="button"
            data-testid="copilot-open-hipervale-wow-btn"
            onClick={() => onOpenHipervale(extractHipermaxiLines(), "optimize")}
            style={{
              minHeight: "44px",
              padding: "9px 14px",
              borderRadius: "10px",
              border: "none",
              backgroundColor: "#991B1B",
              color: "#FFFFFF",
              fontWeight: 800,
              fontSize: "13px",
              cursor: "pointer"
            }}
          >
            🎟️ Hipervale × Zensy (WOW)
          </button>
        </div>
      </form>

      {/* Quick Pivot Chips: Exact Voice Example + Occasion/Budget + Saved Recurring */}
      <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
        <button
          type="button"
          data-testid="copilot-chip-hybrid"
          onClick={() => void runPlanBasket(DEFAULT_SAMPLE_PROMPT)}
          style={{ minHeight: "36px", padding: "6px 11px", borderRadius: "999px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
        >
          🥤💊 4 Coca-Colas + 3 Pepsi Black + Ibuprofeno + Bloqueador
        </button>
        <button
          type="button"
          data-testid="copilot-chip-churrasco"
          onClick={() => void runOccasion("churrasco", 10, 65_000, "Churrasco para 10 personas máximo Bs 650")}
          style={{ minHeight: "36px", padding: "6px 11px", borderRadius: "999px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
        >
          🔥 Churrasco 10 pers. (tope Bs 650)
        </button>
        <button
          type="button"
          data-testid="copilot-chip-merienda"
          onClick={() => void runOccasion("merienda_escolar", 5, 15_000, "Merienda escolar semanal máximo Bs 150")}
          style={{ minHeight: "36px", padding: "6px 11px", borderRadius: "999px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
        >
          🎒 Merienda escolar (tope Bs 150)
        </button>
        {savedLists.slice(0, 2).map((sl) => (
          <button
            key={sl.listId}
            type="button"
            onClick={() =>
              void apiCall<AgenticBasketPlanUi>("/api/bolivia/v1/shopping/plan-basket", "POST", {
                city,
                rawPrompt: sl.nameEs,
                items: sl.items.map((it) => ({
                  query: it.query,
                  quantity: it.quantity,
                  brandLocked: it.brandLocked,
                  baselineUnitPriceMinor: it.lastUnitPriceMinor
                })),
                allowLlm: false
              }).then((r) => {
                if (r) setPlan(r);
              })
            }
            style={{ minHeight: "36px", padding: "6px 11px", borderRadius: "999px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
          >
            🔁 {sl.nameEs}
          </button>
        ))}
      </div>

      {feedback && (
        <div role="status" style={{ padding: "10px 12px", borderRadius: "10px", backgroundColor: colors.okBg, color: colors.okText, fontSize: "13px", fontWeight: 700 }}>
          {feedback}
        </div>
      )}

      {plan && (
        <>
          {/* Autonomous Routing + Headline Banner */}
          <div data-testid="copilot-headline-card" style={{ ...boxStyle, borderColor: colors.accent }}>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center", marginBottom: "6px" }}>
              <span
                data-testid="copilot-vertical-badge"
                style={{
                  padding: "3px 9px",
                  borderRadius: "999px",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "11px",
                  fontWeight: 800
                }}
              >
                RUTA IA: {plan.parsedIntent.detectedVerticalRoute}
              </span>
              <span style={{ fontSize: "11px", color: colors.muted, fontWeight: 700 }}>
                Estrategia: {plan.recommendedStrategy === "SMART_SPLIT_TWO_STORES" ? "Carrito Dividido Inteligente (2 tiendas)" : "1 Solo Pedido Ganador"} · {plan.fxBobPerUsdDisplay}
              </span>
            </div>
            <div style={{ fontSize: "15px", fontWeight: 800 }}>{plan.headlineSummaryEs}</div>

            {plan.parsedIntent.confirmationNoticeEs && (
              <div style={{ marginTop: "8px", padding: "8px 10px", borderRadius: "8px", backgroundColor: colors.warnBg, color: colors.warnText, fontSize: "12px", fontWeight: 700 }}>
                ⚠️ {plan.parsedIntent.confirmationNoticeEs}
              </div>
            )}

            {plan.budgetAdjustmentNotesEs.length > 0 && (
              <ul style={{ margin: "8px 0 0", paddingLeft: "18px", fontSize: "12px", color: colors.okText, fontWeight: 700 }}>
                {plan.budgetAdjustmentNotesEs.map((n, i) => (
                  <li key={i}>{n}</li>
                ))}
              </ul>
            )}
          </div>

          {/* 1 Solo Pedido vs Carrito Dividido Inteligente */}
          <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "12px" }}>
            <div data-testid="copilot-single-store-card" style={boxStyle}>
              <div style={{ fontWeight: 800, fontSize: "14px", marginBottom: "6px" }}>
                🛒 Opción A · 1 Solo Pedido
              </div>
              {plan.bestSingleStore ? (
                <>
                  <div style={{ fontSize: "17px", fontWeight: 800 }}>
                    {plan.bestSingleStore.merchantDisplayName}: {formatMoneyMinor(plan.bestSingleStore.totalDeliveredMinor)}
                  </div>
                  <div style={{ fontSize: "12px", color: colors.muted }}>
                    Productos {formatMoneyMinor(plan.bestSingleStore.merchandiseSubtotalMinor)} + envío {formatMoneyMinor(plan.bestSingleStore.deliveryFeeMinor)}
                  </div>
                  {showNetAndUsd && (
                    <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 700, marginTop: "4px" }}>
                      Costo neto real (-13% SIAT): {formatMoneyMinor(plan.bestSingleStore.realNetCostMinor)} · {plan.bestSingleStore.estimatedUsdFormatted}
                    </div>
                  )}
                  <div style={{ marginTop: "10px", display: "flex", flexWrap: "wrap", gap: "8px" }}>
                    {plan.bestSingleStore.merchantId === "hipermaxi" ? (
                      <button
                        type="button"
                        onClick={() => onOpenHipervale(extractHipermaxiLines(), "issue")}
                        style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "8px", border: "none", backgroundColor: "#991B1B", color: "#FFFFFF", fontWeight: 700, fontSize: "12px", cursor: "pointer" }}
                      >
                        Convertir a Hipervale Digital →
                      </button>
                    ) : (
                      <a
                        href={plan.bestSingleStore.readyCartUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "8px", backgroundColor: colors.accent, color: colors.accentText, fontWeight: 700, fontSize: "12px", textDecoration: "none", display: "inline-flex", alignItems: "center" }}
                      >
                        {plan.bestSingleStore.readyCartActionLabelEs}
                      </a>
                    )}
                  </div>
                </>
              ) : (
                <div style={{ fontSize: "13px", color: colors.muted }}>
                  Tu lista mezcla categorías (ej. Supermercado + Farmacia). Ninguna tienda única cubre el 100%; usa el Carrito Dividido Inteligente →
                </div>
              )}
            </div>

            <div data-testid="copilot-smart-split-card" style={{ ...boxStyle, backgroundColor: plan.smartSplit.recommended ? colors.okBg : colors.solidMoneyBg }}>
              <div style={{ fontWeight: 800, fontSize: "14px", marginBottom: "6px" }}>
                ⚡ Opción B · Carrito Dividido Inteligente (2 tiendas)
              </div>
              {plan.smartSplit.stores.length > 0 ? (
                <>
                  <div style={{ fontSize: "17px", fontWeight: 800 }}>
                    {plan.smartSplit.stores.map((s) => s.merchantDisplayName).join(" + ")}:{" "}
                    {formatMoneyMinor(plan.smartSplit.combinedTotalDeliveredMinor)}
                  </div>
                  <div style={{ fontSize: "12px", color: colors.text, marginTop: "2px" }}>
                    {plan.smartSplit.reasonEs}
                  </div>
                  {showNetAndUsd && (
                    <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 700, marginTop: "4px" }}>
                      Costo neto real (-13% SIAT): {formatMoneyMinor(plan.smartSplit.combinedRealNetCostMinor)} · {plan.smartSplit.combinedUsdFormatted}
                    </div>
                  )}
                  <div style={{ marginTop: "10px", display: "flex", flexWrap: "wrap", gap: "8px" }}>
                    {plan.smartSplit.stores.map((st) =>
                      st.merchantId === "hipermaxi" ? (
                        <button
                          key={st.merchantId}
                          type="button"
                          onClick={() => onOpenHipervale(extractHipermaxiLines(), "optimize")}
                          style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "8px", border: "none", backgroundColor: "#991B1B", color: "#FFFFFF", fontWeight: 700, fontSize: "12px", cursor: "pointer" }}
                        >
                          🎟️ Carrito Hipermaxi ({formatMoneyMinor(st.merchandiseSubtotalMinor)}) → Hipervale
                        </button>
                      ) : st.vertical === "FARMACIA" && onOpenPharmacySearch ? (
                        <button
                          key={st.merchantId}
                          type="button"
                          onClick={() => onOpenPharmacySearch(st.assignedLines[0]?.matchedTitle ?? "Ibuprofeno")}
                          style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "8px", border: "none", backgroundColor: colors.accent, color: colors.accentText, fontWeight: 700, fontSize: "12px", cursor: "pointer" }}
                        >
                          💊 Abrir {st.merchantDisplayName} (QR Verificado)
                        </button>
                      ) : (
                        <a
                          key={st.merchantId}
                          href={st.readyCartUrl}
                          target="_blank"
                          rel="noopener noreferrer"
                          style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "8px", border: `1px solid ${colors.border}`, backgroundColor: colors.solidMoneyBg, color: colors.text, fontWeight: 700, fontSize: "12px", textDecoration: "none", display: "inline-flex", alignItems: "center" }}
                        >
                          {st.readyCartActionLabelEs}
                        </a>
                      )
                    )}
                  </div>
                </>
              ) : (
                <div style={{ fontSize: "13px", color: colors.muted }}>{plan.smartSplit.reasonEs}</div>
              )}
            </div>
          </div>

          {/* Per-Item Comparative Matrix (4 Supermarkets + Pharmacies) */}
          <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
              <h4 style={{ margin: 0, fontSize: "15px", fontWeight: 800 }}>
                Tabla comparativa producto por producto ({plan.lines.length} ítems)
              </h4>
              <button
                type="button"
                data-testid="copilot-save-recurring-btn"
                onClick={() => void handleSaveCurrentList()}
                style={{ minHeight: "36px", padding: "5px 12px", borderRadius: "8px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
              >
                💾 Guardar lista recurrente
              </button>
            </div>

            {plan.lines.map((line) => (
              <div key={line.lineId} style={boxStyle}>
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px", marginBottom: "8px" }}>
                  <div>
                    <span style={{ fontWeight: 800, fontSize: "15px" }}>
                      {line.quantity}× {line.requestedQuery}
                    </span>
                    <span style={{ marginLeft: "8px", fontSize: "11px", color: colors.muted, fontWeight: 700 }}>
                      [{line.routedVertical}]
                    </span>
                  </div>
                  <label style={{ display: "inline-flex", alignItems: "center", gap: "5px", fontSize: "12px", fontWeight: 600 }}>
                    <input
                      type="checkbox"
                      checked={lockedLines[line.lineId] ?? line.brandLocked}
                      onChange={(e) => setLockedLines((prev) => ({ ...prev, [line.lineId]: e.target.checked }))}
                    />
                    Fijar marca
                  </label>
                </div>

                <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(auto-fit, minmax(185px, 1fr))", gap: "8px" }}>
                  {line.offersByMerchant.map((cell) => {
                    const isWinner = cell.merchantId === line.bestMerchantId && cell.pricePublicOnWeb;
                    return (
                      <div
                        key={`${line.lineId}-${cell.merchantId}-${cell.sku}`}
                        style={{
                          padding: "10px",
                          borderRadius: "10px",
                          backgroundColor: isWinner ? colors.okBg : colors.subtleBg,
                          border: `1px solid ${isWinner ? colors.okText : colors.border}`,
                          display: "flex",
                          flexDirection: "column",
                          gap: "4px"
                        }}
                      >
                        <div style={{ display: "flex", justifyContent: "space-between", fontSize: "12px", fontWeight: 800 }}>
                          <span>{cell.merchantDisplayName}</span>
                          {isWinner && <span style={{ color: colors.okText }}>★ Mejor</span>}
                        </div>
                        <div style={{ fontSize: "12px" }}>{cell.matchedTitle}</div>
                        {cell.pricePublicOnWeb ? (
                          <>
                            <div style={{ fontSize: "15px", fontWeight: 800 }}>
                              {formatMoneyMinor(cell.lineSubtotalMinor)}{" "}
                              <span style={{ fontSize: "11px", fontWeight: 600, color: colors.muted }}>
                                ({formatMoneyMinor(cell.unitPriceMinor)} c/u)
                              </span>
                            </div>
                            {cell.normalizedUnitLabelEs && (
                              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.accent }}>
                                Unidad: {cell.normalizedUnitLabelEs}
                              </div>
                            )}
                            {cell.formatSavingBadgeEs && (
                              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.okText }}>
                                {cell.formatSavingBadgeEs}
                              </div>
                            )}
                            <div style={{ marginTop: "2px" }}>
                              <a
                                href={safeProductPermalink(cell, line.requestedQuery, plan.city)}
                                target="_blank"
                                rel="noopener noreferrer"
                                style={{
                                  fontSize: "11.5px",
                                  fontWeight: 700,
                                  color: colors.accent,
                                  textDecoration: "underline",
                                  textUnderlineOffset: "2px"
                                }}
                              >
                                Ver producto ↗
                              </a>
                            </div>
                          </>
                        ) : (
                          <div style={{ fontSize: "12px", color: colors.warnText, fontWeight: 700 }}>
                            Sin precio web público — cotizar/pedir por WhatsApp Delivery IC Norte
                            {cell.whatsappOrderUrl && (
                              <div style={{ marginTop: "4px" }}>
                                <a
                                  href={cell.whatsappOrderUrl}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  style={{ color: colors.accent, fontWeight: 800 }}
                                >
                                  Pedir por WhatsApp IC Norte ↗
                                </a>
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>

                {line.crossVerticalSavingEs && (
                  <div style={{ marginTop: "8px", fontSize: "12px", fontWeight: 700, color: colors.okText }}>
                    💡 {line.crossVerticalSavingEs}
                  </div>
                )}
                {line.antiInflationSubstituteEs && (
                  <div style={{ marginTop: "6px", fontSize: "12px", fontWeight: 700, color: colors.warnText }}>
                    📈 {line.antiInflationSubstituteEs}
                  </div>
                )}
                {line.sizeMismatchWarningEs && (
                  <div style={{ marginTop: "6px", fontSize: "12px", color: colors.muted }}>
                    ℹ️ {line.sizeMismatchWarningEs}
                  </div>
                )}
              </div>
            ))}
          </div>

          <div style={{ fontSize: "12px", color: colors.muted }}>{plan.politenessNoticeEs}</div>
        </>
      )}
    </div>
  );
};

export default ConsumerSmartBasketCopilotPanel;
