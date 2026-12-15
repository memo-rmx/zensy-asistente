import React, { useCallback, useEffect, useRef, useState } from "react";
import type { HipervaleLineUi } from "./HipervaleWowModal";
import { formatMoneyMinor } from "./types";

interface AgentFollowUp {
  labelEs: string;
  promptEs: string;
}

interface AgentTurnResp {
  turnId: string;
  intentKind: string;
  replyTextEs: string;
  cardKind: string;
  appliedPatchesEs?: string[];
  activePerks?: string[];
  suggestedFollowUps?: AgentFollowUp[];
  basketPlan?: {
    planId: string;
    recommendedStrategy: string;
    headlineSummaryEs: string;
    activePerks?: string[];
    budgetAdjustmentNotesEs?: string[];
    parsedIntent: { detectedVerticalRoute: string; confirmationNoticeEs?: string };
    bestSingleStore?: {
      merchantId: string;
      merchantDisplayName: string;
      totalDeliveredMinor: number;
      bankClubDiscountMinor?: number;
      effectiveTotalAfterPerksMinor?: number;
      appliedPerkBadgeEs?: string;
      realNetCostMinor: number;
      estimatedUsdFormatted: string;
      readyCartActionLabelEs: string;
      readyCartUrl: string;
      assignedLines: Array<{ sku: string; matchedTitle: string; unitPriceMinor: number; lineSubtotalMinor: number; aisleLabelEs: string; pricePublicOnWeb: boolean }>;
    } | null;
    smartSplit: {
      recommended: boolean;
      reasonEs: string;
      combinedTotalDeliveredMinor: number;
      combinedBankClubDiscountMinor?: number;
      combinedEffectiveTotalMinor?: number;
      combinedRealNetCostMinor: number;
      combinedUsdFormatted: string;
      stores: Array<{
        merchantId: string;
        merchantDisplayName: string;
        vertical: string;
        merchandiseSubtotalMinor: number;
        effectiveTotalAfterPerksMinor?: number;
        bankClubDiscountMinor?: number;
        appliedPerkBadgeEs?: string;
        readyCartActionLabelEs: string;
        readyCartUrl: string;
        assignedLines: Array<{ sku: string; matchedTitle: string; unitPriceMinor: number; lineSubtotalMinor: number; aisleLabelEs: string; pricePublicOnWeb: boolean }>;
      }>;
    };
    storeSummaries: Array<{
      merchantId: string;
      assignedLines: Array<{ sku: string; matchedTitle: string; unitPriceMinor: number; lineSubtotalMinor: number; aisleLabelEs: string; pricePublicOnWeb: boolean }>;
    }>;
    lines: Array<{
      lineId: string;
      requestedQuery: string;
      quantity: number;
      bestMerchantId?: string | null;
      crossVerticalSavingEs?: string;
      offersByMerchant: Array<{
        merchantId: string;
        merchantDisplayName: string;
        sku: string;
        matchedTitle: string;
        unitPriceMinor: number;
        lineSubtotalMinor: number;
        pricePublicOnWeb: boolean;
        volumeConfirmedOnWeb?: boolean;
        normalizedUnitLabelEs?: string;
        whatsappOrderUrl?: string | null;
      }>;
    }>;
  } | null;
  vaquitaSplit?: {
    vaquitaId: string;
    titleEs: string;
    totalAmountMinor: number;
    participantCount: number;
    baseShareMinor: number;
    organizerShareMinor: number;
    whatsappShareUrl: string;
    zeroCustodyNoticeEs: string;
  } | null;
  whatsappQrBridge?: {
    verified: boolean;
    blockedByAntiQuishing: boolean;
    expectedLegalName: string;
    resolvedTitularDestino: string;
    resolvedAmountMinor?: number | null;
    reasonEs: string;
  } | null;
  hipervaleOpt?: {
    voucherFaceBob: number;
    coveredByVoucherMinor: number;
    extraQrDifferenceMinor: number;
    unusedForfeitedMinor: number;
    utilizationBps: number;
    strategyHeadlineEs: string;
    lines: HipervaleLineUi[];
  } | null;
  hipervaleSeries?: {
    seriesId: string;
    totalRemittanceBob: number;
    estimatedTotalUsdFormatted: string;
    beneficiaryName: string;
    headlineEs: string;
    tranches: Array<{
      weekIndex: number;
      labelSuffix: string;
      faceValueBob: number;
      scheduledDateBotIso: string;
      status: string;
      issuedCard?: {
        barcodeSvg: string;
        whatsappZeroAppShareUrl: string;
        maskedCodeDisplay: string;
      } | null;
    }>;
  } | null;
  inflationReport?: {
    headlineEs: string;
    overallInflationBps: number;
    monthlyDeltaMinor: number;
    topRisingLines: Array<{ itemQuery: string; deltaMinor: number; bestMerchantName: string }>;
    stockUpOpportunities: Array<{ title: string; merchantName: string; normalizedUnitLabelEs: string; savingNoteEs: string }>;
  } | null;
  refillRadar?: {
    headlineEs: string;
    dueSoonCount: number;
    items: Array<{
      refillId: string;
      productQuery: string;
      daysUntilDue: number;
      dueAlertActive: boolean;
      bestMerchantName: string;
      bestUnitPriceMinor: number;
      annualizedSavingMinor: number;
      actionHintEs: string;
    }>;
  } | null;
  siatFlywheel?: {
    merchantDisplayName: string;
    contributedItemsCount: number;
    contributedTitles: string[];
    siatCredit13Minor: number;
    bonusAiTurnsAwarded: number;
    piiStrippedGuaranteeEs: string;
    headlineEs: string;
  } | null;
}

export interface AgentChatMessage {
  id: string;
  role: "user" | "agent";
  text: string;
  turn?: AgentTurnResp;
}

type ChatMessage = AgentChatMessage;

function safeHttpsHref(raw: string | null | undefined): string {
  if (!raw) return "#";
  try {
    const u = new URL(raw);
    return u.protocol === "https:" ? u.toString() : "#";
  } catch {
    return "#";
  }
}

export interface AgentChatColors {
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
  dangerBg: string;
  dangerText: string;
}

export interface ZensyAgenticChatScreenProps {
  city: string;
  onChangeCity: (next: "SCZ" | "LPZ" | "CBBA" | "TJA" | "CHQ" | "ORU" | "PTS" | "BEN" | "PND") => void;
  availableMinor: number | null;
  initialPrompt?: string;
  onConsumeInitialPrompt?: () => void;
  messages?: AgentChatMessage[];
  onMessagesChange?: React.Dispatch<React.SetStateAction<AgentChatMessage[]>>;
  activePerks?: string[];
  onActivePerksChange?: React.Dispatch<React.SetStateAction<string[]>>;
  zenMode: boolean;
  onToggleZenMode: () => void;
  onExitToDashboard: () => void;
  onOpenHipervale: (lines: HipervaleLineUi[], tab?: "optimize" | "issue" | "series", faceBob?: number, basketTotalMinor?: number) => void;
  onOpenPharmacySearch: (q: string) => void;
  onOpenVaultQrs: () => void;
  onRefreshState: () => Promise<unknown>;
  isMobile: boolean;
  colors: AgentChatColors;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
}

const PERK_OPTIONS = [
  { code: "BMSC_SUPER_10", label: "BMSC Súper -10%" },
  { code: "BNB_SUPER_12", label: "BNB Martes -12%" },
  { code: "BCP_QR_8", label: "BCP QR -8%" },
  { code: "CLUB_HIPERMAXI_5", label: "Club Hipermaxi -5%" },
  { code: "FARMACLUB_10", label: "Farmaclub -10%" }
];

const SAMPLE_SIAT_SUPER_XML = `<facturaElectronicaCompraVenta><cabecera><nitEmisor>1028419025</nitEmisor><razonSocialEmisor>HIPERMAXI S.A.</razonSocialEmisor><numeroFactura>88412</numeroFactura><cuf>HMX2026SCZ88412AABBCCDD11223344</cuf><montoTotal>108.50</montoTotal></cabecera><detalle><descripcion>Coca-Cola Sabor Original 2 L</descripcion><cantidad>4</cantidad><precioUnitario>13.00</precioUnitario></detalle><detalle><descripcion>Pepsi Black Sin Azúcar 2 L</descripcion><cantidad>3</cantidad><precioUnitario>10.50</precioUnitario></detalle><detalle><descripcion>Arroz Grano de Oro Caisy 1 kg</descripcion><cantidad>2</cantidad><precioUnitario>12.50</precioUnitario></detalle></facturaElectronicaCompraVenta>`;

const SAMPLE_ICNORTE_WA_QR = "SIMPLEQR|ICN-WA-2026-44|8950|IC_NORTE_SA";

function buildOfflineTurn(text: string, perks: string[], attachmentKind: string, attachmentPayload: string): AgentTurnResp {
  const low = text.toLowerCase();
  if (attachmentKind === "SIAT_XML" || attachmentPayload.trim().startsWith("<")) {
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "SIAT_XML_FLYWHEEL",
      cardKind: "SIAT_FLYWHEEL_REWARD",
      replyTextEs: "Factura SIAT reconciliada (+Bs 14,11 Form. 110) y 3 precios reales de Hipermaxi actualizados sin scraping (+10 turnos IA gratis).",
      activePerks: perks,
      siatFlywheel: {
        merchantDisplayName: "Hipermaxi",
        contributedItemsCount: 3,
        contributedTitles: ["Coca-Cola 2 L (Bs 13,00)", "Pepsi Black 2 L (Bs 10,50)", "Arroz Caisy 1 kg (Bs 12,50)"],
        siatCredit13Minor: 1_411,
        bonusAiTurnsAwarded: 10,
        piiStrippedGuaranteeEs: "0% PII: tu NIT, razón social y CUF jamás ingresan al índice comunitario de precios.",
        headlineEs: "3 precios reales aportados a tu ciudad con 0 scraping y +10 turnos IA."
      },
      suggestedFollowUps: [
        { labelEs: "📈 Ver termómetro de inflación", promptEs: "Cómo está la inflación de mi canasta" }
      ]
    };
  }
  if (attachmentKind === "WHATSAPP_QR" || text.startsWith("SIMPLEQR|")) {
    const isFake = (attachmentPayload || text).toUpperCase().includes("FAKE") || (attachmentPayload || text).toUpperCase().includes("PEREZ");
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "WHATSAPP_QR_BRIDGE",
      cardKind: "WHATSAPP_QR_VERIFIED",
      replyTextEs: isFake
        ? "¡Alerta Anti-Quishing! El QR apunta a JUAN PEREZ y NO a IC NORTE S.A. Pago bloqueado."
        : "QR verificado: destinatario confirmado IC NORTE S.A. por Bs 89,50. Guardado en tu Bóveda QR listo para firma P-256.",
      activePerks: perks,
      whatsappQrBridge: {
        verified: !isFake,
        blockedByAntiQuishing: isFake,
        expectedLegalName: "IC NORTE S.A.",
        resolvedTitularDestino: isFake ? "JUAN_PEREZ_PERSONAL" : "IC NORTE S.A.",
        resolvedAmountMinor: isFake ? 8_500 : 8_950,
        reasonEs: isFake
          ? "¡Alerta Anti-Quishing! Destinatario no coincide con IC NORTE S.A."
          : "Destinatario confirmado IC NORTE S.A. por Bs 89,50."
      },
      suggestedFollowUps: [
        { labelEs: "🥤 Armar lista comparativa", promptEs: "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar" }
      ]
    };
  }
  if (low.includes("vaquita") || low.includes("divid")) {
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "VAQUITA_SPLIT",
      cardKind: "VAQUITA_SPLIT",
      replyTextEs: "Vaquita lista: Bs 431,00 entre 10 personas = Bs 43,10 c/u directo a tu cuenta (Bs 0,00 en custodia).",
      activePerks: perks,
      vaquitaSplit: {
        vaquitaId: "vaq_demo_10",
        titleEs: "Vaquita Churrasco (10 amigos)",
        totalAmountMinor: 43_100,
        participantCount: 10,
        baseShareMinor: 4_310,
        organizerShareMinor: 4_310,
        whatsappShareUrl: "https://wa.me/?text=Vaquita%20Churrasco%20Bs%2043,10%20c/u",
        zeroCustodyNoticeEs: "Cobranza directa al organizador (Bs 0,00 en custodia de Zensy)."
      },
      suggestedFollowUps: [
        { labelEs: "📅 Serie semanal Hipervale (4 × Bs 350)", promptEs: "Programa 4 Hipervales semanales por Bs 1400 para Mamá" }
      ]
    };
  }
  if (low.includes("semanal") || low.includes("serie")) {
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "HIPERVALE_WEEKLY",
      cardKind: "HIPERVALE_SERIES",
      replyTextEs: "Serie protegida creada: 4 Hipervales semanales por Bs 1.400 (USD 201.15). Vale 1/4 (Bs 350) activo hoy y los siguientes cada lunes.",
      activePerks: perks,
      hipervaleSeries: {
        seriesId: "hvser_demo_4",
        totalRemittanceBob: 1_400,
        estimatedTotalUsdFormatted: "USD 201.15",
        beneficiaryName: "Mamá en Santa Cruz",
        headlineEs: "4 Hipervales semanales anti-desvío (Vale 1/4 activo ahora).",
        tranches: [
          { weekIndex: 1, labelSuffix: "(Vale 1/4)", faceValueBob: 350, scheduledDateBotIso: "2026-12-15", status: "EMITIDO_ACTIVO", issuedCard: { barcodeSvg: "", whatsappZeroAppShareUrl: "https://wa.me/", maskedCodeDisplay: "****A9K2" } },
          { weekIndex: 2, labelSuffix: "(Vale 2/4)", faceValueBob: 350, scheduledDateBotIso: "2026-12-21", status: "PROGRAMADO_LUNES" },
          { weekIndex: 3, labelSuffix: "(Vale 3/4)", faceValueBob: 350, scheduledDateBotIso: "2026-12-28", status: "PROGRAMADO_LUNES" },
          { weekIndex: 4, labelSuffix: "(Vale 4/4)", faceValueBob: 350, scheduledDateBotIso: "2027-01-04", status: "PROGRAMADO_LUNES" }
        ]
      },
      suggestedFollowUps: [
        { labelEs: "📈 Ver termómetro de inflación", promptEs: "Cómo está la inflación de mi canasta" }
      ]
    };
  }
  if (low.includes("inflaci") || low.includes("term")) {
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "INFLATION_THERMOMETER",
      cardKind: "INFLATION_REPORT",
      replyTextEs: "Tu canasta familiar varió +5,4% (+Bs 20,90) frente a tu línea base en 2 listas guardadas.",
      activePerks: perks,
      inflationReport: {
        headlineEs: "Variación +5,4% vs línea base. Conviene formato familiar en Arroz 5 kg y Coca-Cola Retornable.",
        overallInflationBps: 540,
        monthlyDeltaMinor: 2_090,
        topRisingLines: [
          { itemQuery: "Aceite Fino 900 ml", deltaMinor: 100, bestMerchantName: "Hipermaxi" },
          { itemQuery: "Arroz Caisy 1 kg", deltaMinor: 100, bestMerchantName: "Hipermaxi" }
        ],
        stockUpOpportunities: [
          { title: "Coca-Cola Original 2 L Retornable", merchantName: "Hipermaxi", normalizedUnitLabelEs: "Bs 5,25/L", savingNoteEs: "Ahorras ~22% por litro." },
          { title: "Arroz Caisy 5 kg", merchantName: "Hipermaxi", normalizedUnitLabelEs: "Bs 9,90/kg", savingNoteEs: "Ahorras ~14% por kilo." }
        ]
      },
      suggestedFollowUps: [
        { labelEs: "💊 Ver Botiquín Crónico 28 días", promptEs: "Revisar mi botiquín crónico familiar" }
      ]
    };
  }
  if (low.includes("botiqu") || low.includes("28")) {
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "CHRONIC_REFILL",
      cardKind: "REFILL_RADAR",
      replyTextEs: "Tienes 1 producto de tu botiquín familiar próximo a agotarse (Día 25/28), pre-cotizado en Farmacorp y Chávez.",
      activePerks: perks,
      refillRadar: {
        headlineEs: "Pre-cotizado en vivo para ahorrar en reposiciones mensuales.",
        dueSoonCount: 1,
        items: [
          { refillId: "chr_1", productQuery: "Bloqueador solar", daysUntilDue: 3, dueAlertActive: true, bestMerchantName: "Farmacorp S.A.", bestUnitPriceMinor: 9_800, annualizedSavingMinor: 6_500, actionHintEs: "Vence en 3 días: hoy conviene Farmacorp (Bs 98,00)" }
        ]
      },
      suggestedFollowUps: [
        { labelEs: "🥤 Armar lista súper + farmacia", promptEs: "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar" }
      ]
    };
  }
  const isPatch = low.startsWith("cambia") || low.startsWith("quita") || low.includes("retornable");
  const hasPerks = perks.length > 0 || low.includes("bmsc") || low.includes("farmaclub");
  return {
    turnId: `trn_off_${Date.now()}`,
    intentKind: isPatch ? "PATCH_BASKET" : "NEW_BASKET",
    cardKind: "BASKET_PLAN",
    appliedPatchesEs: isPatch
      ? ["Cambiamos Coca-Cola 2L → Coca-Cola 2 L Retornable", "Redujimos Pepsi Black: 3 → 2", "Agregamos 2× Arroz Caisy 1 kg"]
      : [],
    replyTextEs: isPatch
      ? "Listo, actualicé tu canasta: Carrito Dividido Inteligente (Hipermaxi + Farmacorp) por Bs 212,50 total (Costo neto tras 13% SIAT: Bs 184,88)."
      : "Te conviene Carrito Dividido Inteligente (Hipermaxi + Farmacorp) por Bs 226,00 total (neto Bs 196,62 con 13% SIAT · USD 32.47).",
    activePerks: hasPerks ? [...new Set([...perks, "BMSC_SUPER_10"])] : perks,
    basketPlan: {
      planId: "plan_off_chat",
      recommendedStrategy: "SMART_SPLIT_TWO_STORES",
      headlineSummaryEs: "Carrito Dividido Inteligente (Hipermaxi + Farmacorp)",
      activePerks: hasPerks ? ["BMSC_SUPER_10"] : [],
      parsedIntent: { detectedVerticalRoute: "HIBRIDO_CRUZADO" },
      bestSingleStore: null,
      smartSplit: {
        recommended: true,
        reasonEs: "Combina Supermercado + Farmacia para cubrir el 100% sin comparar tamaños sin confirmar.",
        combinedTotalDeliveredMinor: isPatch ? 21_250 : 22_600,
        combinedBankClubDiscountMinor: hasPerks ? 1_815 : 0,
        combinedEffectiveTotalMinor: hasPerks ? 19_435 : isPatch ? 21_250 : 22_600,
        combinedRealNetCostMinor: hasPerks ? 16_908 : isPatch ? 18_488 : 19_662,
        combinedUsdFormatted: hasPerks ? "USD 27.92" : "USD 32.47",
        stores: [
          {
            merchantId: "hipermaxi",
            merchantDisplayName: "Hipermaxi",
            vertical: "SUPERMERCADO",
            merchandiseSubtotalMinor: 18_150,
            effectiveTotalAfterPerksMinor: hasPerks ? 17_735 : 19_550,
            bankClubDiscountMinor: hasPerks ? 1_815 : 0,
            appliedPerkBadgeEs: hasPerks ? "BMSC Súper -10%" : "",
            readyCartActionLabelEs: "Usar Hipervale / Ir a Hipermaxi",
            readyCartUrl: "https://www.hipermaxi.com",
            assignedLines: [
              { sku: "HMX-CC-2L", matchedTitle: isPatch ? "Coca-Cola Original 2 L Retornable" : "Coca-Cola Sabor Original 2 L", unitPriceMinor: isPatch ? 1_050 : 1_350, lineSubtotalMinor: isPatch ? 4_200 : 5_400, aisleLabelEs: "Pasillo 2 · Bebidas", pricePublicOnWeb: true }
            ]
          },
          {
            merchantId: "farmacorp",
            merchantDisplayName: "Farmacorp S.A.",
            vertical: "FARMACIA",
            merchandiseSubtotalMinor: 1_850,
            effectiveTotalAfterPerksMinor: 3_050,
            readyCartActionLabelEs: "Abrir Farmacorp (QR Verificado)",
            readyCartUrl: "https://farmacorp.com",
            assignedLines: [
              { sku: "FC-IBU-400", matchedTitle: "Ibuprofeno 400 mg 10 comp.", unitPriceMinor: 1_850, lineSubtotalMinor: 1_850, aisleLabelEs: "Farmacia OTC", pricePublicOnWeb: true }
            ]
          }
        ]
      },
      storeSummaries: [],
      lines: [
        {
          lineId: "ln_1",
          requestedQuery: isPatch ? "Coca-Cola 2 L Retornable" : "Coca-Cola 2 L",
          quantity: 4,
          bestMerchantId: "hipermaxi",
          offersByMerchant: [
            { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", sku: "HMX-CC-2L", matchedTitle: isPatch ? "Coca-Cola 2 L Retornable" : "Coca-Cola 2 L", unitPriceMinor: isPatch ? 1_050 : 1_350, lineSubtotalMinor: isPatch ? 4_200 : 5_400, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: isPatch ? "Bs 5,25/L" : "Bs 6,75/L" },
            { merchantId: "icnorte", merchantDisplayName: "IC Norte", sku: "ICN-PEP", matchedTitle: "Pepsi Black 2 L", unitPriceMinor: 0, lineSubtotalMinor: 0, pricePublicOnWeb: false, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Sin precio web público", whatsappOrderUrl: "https://wa.me/59177001234" }
          ]
        }
      ]
    },
    suggestedFollowUps: [
      { labelEs: "✏️ Cambiar Coca-Cola a retornable y quitar 1 Pepsi", promptEs: "Cambia Coca-Cola a retornable, quita 1 Pepsi Black y agrega 2 arroz 1kg" },
      { labelEs: "🤝 Hacer Vaquita entre 10 amigos", promptEs: "Divídelo en vaquita entre 10 amigos" },
      { labelEs: "📅 Serie semanal Hipervale (4 × Bs 350)", promptEs: "Programa 4 Hipervales semanales por Bs 1400 para Mamá" }
    ]
  };
}

const ZensyAgenticChatScreen: React.FC<ZensyAgenticChatScreenProps> = ({
  city,
  onChangeCity,
  availableMinor,
  initialPrompt,
  onConsumeInitialPrompt,
  messages: controlledMessages,
  onMessagesChange,
  activePerks: controlledPerks,
  onActivePerksChange,
  zenMode,
  onToggleZenMode,
  onExitToDashboard,
  onOpenHipervale,
  onOpenPharmacySearch,
  onOpenVaultQrs,
  onRefreshState,
  isMobile,
  colors,
  apiBaseUrl,
  sandboxBearerToken
}) => {
  const [localMessages, setLocalMessages] = useState<ChatMessage[]>([]);
  const messages = controlledMessages ?? localMessages;
  const setMessages = onMessagesChange ?? setLocalMessages;

  const [localPerks, setLocalPerks] = useState<string[]>([]);
  const activePerks = controlledPerks ?? localPerks;
  const setActivePerks = onActivePerksChange ?? setLocalPerks;

  const [input, setInput] = useState("");
  const [busy, setBusy] = useState(false);
  const [recording, setRecording] = useState(false);
  const [showPerksMenu, setShowPerksMenu] = useState(false);
  const [showToolsTray, setShowToolsTray] = useState(false);
  const [expandedDetailByTurn, setExpandedDetailByTurn] = useState<Record<string, boolean>>({});
  const mediaRecRef = useRef<MediaRecorder | null>(null);
  const mediaStreamRef = useRef<MediaStream | null>(null);
  const photoRef = useRef<HTMLInputElement | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);
  const busyRef = useRef(false);
  const reqSeqRef = useRef(0);
  const inputRef = useRef(input);
  inputRef.current = input;

  useEffect(() => {
    return () => {
      if (mediaRecRef.current && mediaRecRef.current.state !== "inactive") {
        try {
          mediaRecRef.current.stop();
        } catch {
          // ignore
        }
      }
      mediaStreamRef.current?.getTracks().forEach((t) => t.stop());
      mediaStreamRef.current = null;
    };
  }, []);

  const sendTurn = useCallback(
    async (opts: {
      text: string;
      displayUserText?: string;
      audioBase64?: string;
      mimeType?: string;
      imageDataUrl?: string;
      attachmentKind?: string;
      attachmentPayload?: string;
      perksOverride?: string[];
    }) => {
      const cleanText = opts.text.trim();
      if (!cleanText && !opts.audioBase64 && !opts.imageDataUrl && !opts.attachmentPayload) return;
      if (busyRef.current) return;
      busyRef.current = true;
      const mySeq = ++reqSeqRef.current;

      const userLabel = opts.displayUserText || cleanText || "Adjunto enviado al asistente";
      const userMsgId = `u_${Date.now()}_${Math.random().toString(16).slice(2, 6)}`;
      setMessages((prev) => [...prev, { id: userMsgId, role: "user", text: userLabel }]);
      setInput("");
      setShowToolsTray(false);
      setBusy(true);
      const perksToSend = opts.perksOverride ?? activePerks;

      try {
        // Jarvis P0 #1: FAIL CLOSED when apiBaseUrl is defined! Never synthesize verified=true on server/network errors.
        if (apiBaseUrl !== undefined) {
          const headers: Record<string, string> = { "Content-Type": "application/json" };
          if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
          const r = await fetch(`${apiBaseUrl}/api/bolivia/v1/agent/turn`, {
            method: "POST",
            headers,
            credentials: "same-origin",
            body: JSON.stringify({
              city,
              messageText: cleanText,
              audioBase64: opts.audioBase64 ?? "",
              mimeType: opts.mimeType ?? "audio/webm",
              imageDataUrl: opts.imageDataUrl ?? "",
              attachmentKind: opts.attachmentKind ?? "",
              attachmentPayload: opts.attachmentPayload ?? "",
              activePerks: perksToSend
            })
          });
          if (mySeq !== reqSeqRef.current) return;
          if (!r.ok) {
            const errTurn: AgentTurnResp = {
              turnId: `err_${Date.now()}`,
              intentKind: "SERVER_ERROR",
              cardKind: opts.attachmentKind === "WHATSAPP_QR" ? "WHATSAPP_QR_VERIFIED" : "ERROR_NOTICE",
              replyTextEs: `No pudimos verificar tu solicitud con el servidor (HTTP ${r.status}). Por seguridad ningún QR ni pago fue validado.`,
              whatsappQrBridge:
                opts.attachmentKind === "WHATSAPP_QR"
                  ? {
                      verified: false,
                      blockedByAntiQuishing: true,
                      expectedLegalName: "Verificación requerida",
                      resolvedTitularDestino: "No verificado (error de servidor)",
                      resolvedAmountMinor: null,
                      reasonEs: "No se pudo verificar el QR contra el registro oficial. Bloqueado por seguridad (fail-closed)."
                    }
                  : null
            };
            setMessages((prev) => [...prev, { id: errTurn.turnId, role: "agent", text: errTurn.replyTextEs, turn: errTurn }]);
            return;
          }
          const resp = (await r.json()) as AgentTurnResp;
          if (mySeq !== reqSeqRef.current) return;
          if (Array.isArray(resp.activePerks)) {
            setActivePerks(resp.activePerks);
          }
          setMessages((prev) => [
            ...prev,
            { id: resp.turnId || `a_${Date.now()}`, role: "agent", text: resp.replyTextEs, turn: resp }
          ]);
          if (
            (resp.cardKind === "WHATSAPP_QR_VERIFIED" && resp.whatsappQrBridge?.verified) ||
            resp.cardKind === "SIAT_FLYWHEEL_REWARD"
          ) {
            void onRefreshState();
          }
          return;
        }

        // Offline standalone preview mode ONLY when apiBaseUrl === undefined
        const finalResp = buildOfflineTurn(cleanText, perksToSend, opts.attachmentKind ?? "", opts.attachmentPayload ?? "");
        if (mySeq !== reqSeqRef.current) return;
        if (Array.isArray(finalResp.activePerks)) {
          setActivePerks(finalResp.activePerks);
        }
        setMessages((prev) => [
          ...prev,
          { id: finalResp.turnId || `a_${Date.now()}`, role: "agent", text: finalResp.replyTextEs, turn: finalResp }
        ]);
      } catch {
        if (mySeq !== reqSeqRef.current) return;
        if (apiBaseUrl === undefined) {
          const fb = buildOfflineTurn(cleanText, perksToSend, opts.attachmentKind ?? "", opts.attachmentPayload ?? "");
          setMessages((prev) => [...prev, { id: fb.turnId, role: "agent", text: fb.replyTextEs, turn: fb }]);
        } else {
          const netErr: AgentTurnResp = {
            turnId: `net_${Date.now()}`,
            intentKind: "NETWORK_ERROR",
            cardKind: opts.attachmentKind === "WHATSAPP_QR" ? "WHATSAPP_QR_VERIFIED" : "ERROR_NOTICE",
            replyTextEs: "Sin conexión con el servidor de Zensy. Por seguridad ningún QR ni operación fue validada.",
            whatsappQrBridge:
              opts.attachmentKind === "WHATSAPP_QR"
                ? {
                    verified: false,
                    blockedByAntiQuishing: true,
                    expectedLegalName: "Verificación requerida",
                    resolvedTitularDestino: "Sin conexión",
                    resolvedAmountMinor: null,
                    reasonEs: "Sin conexión con el registro oficial de comercios. Bloqueado por seguridad."
                  }
                : null
          };
          setMessages((prev) => [...prev, { id: netErr.turnId, role: "agent", text: netErr.replyTextEs, turn: netErr }]);
        }
      } finally {
        if (mySeq === reqSeqRef.current) {
          busyRef.current = false;
          setBusy(false);
        }
      }
    },
    [activePerks, apiBaseUrl, city, onRefreshState, sandboxBearerToken, setActivePerks, setMessages]
  );

  const sendTurnRef = useRef(sendTurn);
  sendTurnRef.current = sendTurn;

  useEffect(() => {
    if (initialPrompt && initialPrompt.trim()) {
      const p = initialPrompt.trim();
      onConsumeInitialPrompt?.();
      void sendTurn({ text: p });
    }
  }, [initialPrompt, onConsumeInitialPrompt, sendTurn]);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [messages.length, busy]);

  const handleVoiceToggle = useCallback(async () => {
    if (recording && mediaRecRef.current) {
      mediaRecRef.current.stop();
      setRecording(false);
      return;
    }
    if (typeof navigator === "undefined" || !navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === "undefined") {
      void sendTurn({
        text: input.trim() || "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar, hazme la lista comparativa y carrito listo"
      });
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      mediaStreamRef.current = stream;
      const mr = new MediaRecorder(stream);
      const chunks: Blob[] = [];
      mediaRecRef.current = mr;
      mr.ondataavailable = (ev) => {
        if (ev.data.size > 0) chunks.push(ev.data);
      };
      mr.onstop = () => {
        stream.getTracks().forEach((t) => t.stop());
        if (mediaStreamRef.current === stream) mediaStreamRef.current = null;
        setRecording(false);
        const blob = new Blob(chunks, { type: mr.mimeType || "audio/webm" });
        const reader = new FileReader();
        reader.onloadend = () => {
          const dataUrl = typeof reader.result === "string" ? reader.result : "";
          const b64 = dataUrl.includes("base64,") ? dataUrl.split("base64,")[1] ?? "" : "";
          void sendTurnRef.current({
            text: inputRef.current.trim(),
            displayUserText: "🎙️ Nota de voz enviada",
            audioBase64: b64,
            mimeType: (mr.mimeType || "audio/webm").split(";")[0]
          });
        };
        reader.readAsDataURL(blob);
      };
      mr.start();
      setRecording(true);
    } catch {
      setMessages((prev) => [
        ...prev,
        { id: `mic_${Date.now()}`, role: "agent", text: "Permiso de micrófono denegado. Puedes escribirme directamente o tocar cualquiera de las opciones rápidas." }
      ]);
    }
  }, [recording, sendTurn, setMessages]);

  const handlePhotoFile = useCallback(
    (file: File) => {
      const reader = new FileReader();
      reader.onloadend = () => {
        const dataUrl = typeof reader.result === "string" ? reader.result : "";
        if (!dataUrl) return;
        void sendTurn({
          text: file.name,
          displayUserText: `📷 Foto adjunta: ${file.name}`,
          imageDataUrl: dataUrl,
          attachmentKind: "PHOTO_LIST"
        });
      };
      reader.readAsDataURL(file);
    },
    [sendTurn]
  );

  const togglePerk = (code: string) => {
    setActivePerks((prev) => (prev.includes(code) ? prev.filter((c) => c !== code) : [...prev, code]));
  };

  const extractHiperLinesFromPlan = (plan: NonNullable<AgentTurnResp["basketPlan"]>): HipervaleLineUi[] => {
    const hmx = plan.storeSummaries.find((s) => s.merchantId === "hipermaxi") ?? plan.smartSplit.stores.find((s) => s.merchantId === "hipermaxi");
    if (!hmx) return [];
    return hmx.assignedLines
      .filter((c) => c.pricePublicOnWeb && c.unitPriceMinor > 0)
      .map((c) => ({
        sku: c.sku,
        title: c.matchedTitle,
        quantity: Math.max(1, Math.round(c.lineSubtotalMinor / Math.max(1, c.unitPriceMinor))),
        unitPriceMinor: c.unitPriceMinor,
        lineSubtotalMinor: c.lineSubtotalMinor,
        aisleLabelEs: c.aisleLabelEs || "Pasillo Hipermaxi"
      }));
  };

  const HeaderTag = zenMode ? "header" : "div";
  const BodyTag = zenMode ? "main" : "div";

  return (
    <div
      data-testid="zensy-clean-agent-screen"
      style={{
        display: "flex",
        flexDirection: "column",
        minHeight: zenMode ? "100vh" : "calc(100vh - 140px)",
        width: "100%",
        backgroundColor: colors.bg,
        color: colors.text
      }}
    >
      {/* Minimal Calm Header */}
      <HeaderTag
        style={{
          display: "flex",
          flexWrap: "wrap",
          alignItems: "center",
          justifyContent: "space-between",
          gap: "8px",
          padding: isMobile ? "10px 12px" : "12px 20px",
          borderBottom: `1px solid ${colors.border}`,
          backgroundColor: colors.panel
        }}
      >
        <div style={{ display: "flex", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
          {zenMode && (
            <button
              type="button"
              data-testid="agent-exit-zen-btn"
              onClick={onExitToDashboard}
              style={{
                minHeight: "36px",
                padding: "4px 10px",
                borderRadius: "999px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontSize: "12px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              ← Paneles
            </button>
          )}
          {zenMode ? (
            <h1 style={{ margin: 0, fontWeight: 800, fontSize: "15px" }}>Zensy IA</h1>
          ) : (
            <span style={{ fontWeight: 800, fontSize: "15px" }}>Zensy IA</span>
          )}
          <label htmlFor="agent-city-select" style={{ position: "absolute", left: "-9999px" }}>
            Ciudad
          </label>
          <select
            id="agent-city-select"
            data-testid="agent-city-select"
            value={city}
            onChange={(e) => onChangeCity(e.target.value as "SCZ" | "LPZ" | "CBBA" | "TJA" | "CHQ" | "ORU" | "PTS" | "BEN" | "PND")}
            style={{
              minHeight: "34px",
              padding: "4px 8px",
              borderRadius: "999px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.subtleBg,
              color: colors.text,
              fontSize: "12px",
              fontWeight: 700
            }}
          >
            <option value="SCZ">📍 Santa Cruz</option>
            <option value="LPZ">📍 La Paz</option>
            <option value="CBBA">📍 Cochabamba</option>
            <option value="TJA">📍 Tarija</option>
            <option value="CHQ">📍 Sucre</option>
            <option value="ORU">📍 Oruro</option>
            <option value="PTS">📍 Potosí</option>
            <option value="BEN">📍 Trinidad</option>
            <option value="PND">📍 Cobija</option>
          </select>
          <button
            type="button"
            data-testid="agent-perks-toggle-btn"
            aria-expanded={showPerksMenu}
            onClick={() => setShowPerksMenu((v) => !v)}
            style={{
              minHeight: "34px",
              padding: "4px 10px",
              borderRadius: "999px",
              border: `1px solid ${activePerks.length > 0 ? colors.accent : colors.border}`,
              backgroundColor: activePerks.length > 0 ? colors.okBg : colors.subtleBg,
              color: activePerks.length > 0 ? colors.okText : colors.text,
              fontSize: "12px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            🏦 Mis Bancos{activePerks.length > 0 ? ` (${activePerks.length})` : ""}
          </button>
        </div>

        <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
          {messages.length > 0 && (
            <button
              type="button"
              data-testid="agent-new-chat-btn"
              onClick={() => {
                reqSeqRef.current += 1;
                busyRef.current = false;
                setBusy(false);
                setMessages([]);
              }}
              style={{
                minHeight: "34px",
                padding: "4px 10px",
                borderRadius: "999px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontSize: "12px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              + Nueva charla
            </button>
          )}
          <button
            type="button"
            data-testid="agent-zen-toggle-btn"
            onClick={onToggleZenMode}
            style={{
              minHeight: "34px",
              padding: "4px 10px",
              borderRadius: "999px",
              border: `1px solid ${colors.border}`,
              backgroundColor: zenMode ? colors.accent : colors.solidMoneyBg,
              color: zenMode ? colors.accentText : colors.text,
              fontSize: "12px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {zenMode ? "Salir Modo Zen" : "Modo Zen"}
          </button>
        </div>
      </HeaderTag>

      <BodyTag style={{ flex: 1, display: "flex", flexDirection: "column", width: "100%" }}>
      {/* Collapsible F-02 Bank & Club Perks Bar (0 card numbers!) */}
      {showPerksMenu && (
        <div
          data-testid="agent-perks-drawer"
          style={{
            padding: "10px 20px",
            backgroundColor: colors.subtleBg,
            borderBottom: `1px solid ${colors.border}`,
            display: "flex",
            flexWrap: "wrap",
            alignItems: "center",
            gap: "8px"
          }}
        >
          <span style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            Tus bancos/clubes (sin datos de tarjeta):
          </span>
          {PERK_OPTIONS.map((pk) => {
            const on = activePerks.includes(pk.code);
            return (
              <button
                key={pk.code}
                type="button"
                data-testid={`agent-perk-${pk.code}`}
                aria-pressed={on}
                onClick={() => togglePerk(pk.code)}
                style={{
                  minHeight: "34px",
                  padding: "4px 10px",
                  borderRadius: "999px",
                  border: `1px solid ${on ? colors.accent : colors.border}`,
                  backgroundColor: on ? colors.accent : colors.panel,
                  color: on ? colors.accentText : colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                {on ? `✓ ${pk.label}` : pk.label}
              </button>
            );
          })}
        </div>
      )}

      {/* Main Conversational Stream */}
      <div
        style={{
          flex: 1,
          width: "100%",
          maxWidth: "780px",
          margin: "0 auto",
          padding: isMobile ? "18px 14px 24px" : "28px 20px 28px",
          display: "flex",
          flexDirection: "column",
          gap: "18px"
        }}
      >
        {messages.length === 0 ? (
          /* Serene Empty State (F-01) */
          <div
            data-testid="agent-empty-state"
            style={{
              margin: "auto 0",
              display: "flex",
              flexDirection: "column",
              alignItems: "center",
              textAlign: "center",
              gap: "16px",
              padding: "16px 0"
            }}
          >
            <h2 style={{ margin: 0, fontSize: isMobile ? "24px" : "30px", fontWeight: 900, letterSpacing: "-0.02em" }}>
              ¿Qué resolvemos hoy?
            </h2>
            <p style={{ margin: 0, fontSize: "14px", color: colors.muted, maxWidth: "540px" }}>
              {availableMinor !== null
                ? `Disponible real hoy: ${formatMoneyMinor(availableMinor)} · `
                : ""}
              Hipermaxi, Fidalga, IC Norte, Amarket, Farmacorp y Chávez · Hipervale · Bs 0,00 en custodia.
            </p>

            <div
              style={{
                width: "100%",
                display: "grid",
                gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                gap: "10px",
                marginTop: "8px",
                textAlign: "left"
              }}
            >
              {[
                {
                  id: "starter-hybrid",
                  title: "🥤 Lista súper y farmacia",
                  sub: "4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar",
                  prompt: "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar, hazme la lista comparativa y carrito listo"
                },
                {
                  id: "starter-churrasco",
                  title: "🔥 Churrasco 10 pers. (tope Bs 650)",
                  sub: "Arma la canasta bajo presupuesto y divídela en Vaquita QR",
                  prompt: "Churrasco para 10 personas máximo 650 Bs"
                },
                {
                  id: "starter-hipervale",
                  title: "🎟️ Hipervale semanal para la familia",
                  sub: "4 vales de Bs 350 (Vale 1/4) con Code 128B y WhatsApp Zero-App",
                  prompt: "Programa 4 Hipervales semanales por Bs 1400 para Mamá"
                },
                {
                  id: "starter-inflation",
                  title: "📈 Termómetro de inflación y botiquín",
                  sub: "Revisa subidas de tu canasta y reposiciones de farmacia",
                  prompt: "Cómo está la inflación de mi canasta"
                }
              ].map((st) => (
                <button
                  key={st.id}
                  type="button"
                  disabled={busy}
                  data-testid={`agent-${st.id}`}
                  onClick={() => void sendTurn({ text: st.prompt })}
                  style={{
                    padding: "14px 16px",
                    borderRadius: "14px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    textAlign: "left",
                    cursor: "pointer",
                    display: "flex",
                    flexDirection: "column",
                    gap: "4px"
                  }}
                >
                  <span style={{ fontWeight: 800, fontSize: "14px" }}>{st.title}</span>
                  <span style={{ fontSize: "12px", color: colors.muted }}>{st.sub}</span>
                </button>
              ))}
            </div>
          </div>
        ) : (
          /* Clean Multi-Turn Thread */
          messages.map((msg, idx) => {
            const isLatestAgent = msg.role === "agent" && idx === messages.length - 1;
            const turn = msg.turn;
            const expanded = turn ? !!expandedDetailByTurn[turn.turnId] : false;

            if (msg.role === "user") {
              return (
                <div key={msg.id} style={{ display: "flex", justifyContent: "flex-end" }}>
                  <div
                    style={{
                      maxWidth: "82%",
                      padding: "11px 16px",
                      borderRadius: "18px 18px 4px 18px",
                      backgroundColor: colors.accent,
                      color: colors.accentText,
                      fontSize: "14px",
                      fontWeight: 600,
                      lineHeight: 1.45
                    }}
                  >
                    {msg.text}
                  </div>
                </div>
              );
            }

            return (
              <div key={msg.id} style={{ display: "flex", flexDirection: "column", gap: "10px", alignItems: "flex-start" }}>
                {/* Concise Conversational Agent Bubble */}
                <div
                  data-testid={isLatestAgent ? "agent-latest-reply" : undefined}
                  style={{
                    maxWidth: "94%",
                    padding: "12px 16px",
                    borderRadius: "4px 18px 18px 18px",
                    backgroundColor: colors.panel,
                    border: `1px solid ${colors.border}`,
                    fontSize: "14px",
                    lineHeight: 1.5
                  }}
                >
                  {turn?.appliedPatchesEs && turn.appliedPatchesEs.length > 0 && (
                    <div data-testid="agent-patch-diffs" style={{ display: "flex", flexWrap: "wrap", gap: "6px", marginBottom: "8px" }}>
                      {turn.appliedPatchesEs.map((d, i) => (
                        <span
                          key={i}
                          style={{
                            padding: "2px 8px",
                            borderRadius: "999px",
                            backgroundColor: colors.okBg,
                            color: colors.okText,
                            fontSize: "11px",
                            fontWeight: 700
                          }}
                        >
                          ✏️ {d}
                        </span>
                      ))}
                    </div>
                  )}
                  <div>{msg.text}</div>
                </div>

                {/* Progressive-Disclosure Inline Card: BASKET_PLAN */}
                {turn?.cardKind === "BASKET_PLAN" && turn.basketPlan && (
                  <div
                    data-testid="agent-inline-basket-card"
                    style={{
                      width: "100%",
                      padding: "14px 16px",
                      borderRadius: "14px",
                      backgroundColor: colors.solidMoneyBg,
                      border: `1px solid ${colors.border}`,
                      display: "flex",
                      flexDirection: "column",
                      gap: "10px"
                    }}
                  >
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                      <span style={{ fontSize: "11px", fontWeight: 800, padding: "3px 8px", borderRadius: "999px", backgroundColor: colors.accent, color: colors.accentText }}>
                        {turn.basketPlan.parsedIntent.detectedVerticalRoute} · {turn.basketPlan.recommendedStrategy === "SMART_SPLIT_TWO_STORES" ? "2 Carritos" : "1 Pedido"}
                      </span>
                      <span style={{ fontSize: "12px", fontWeight: 700, color: colors.okText }}>
                        Neto (-13% SIAT):{" "}
                        {formatMoneyMinor(
                          turn.basketPlan.recommendedStrategy === "SMART_SPLIT_TWO_STORES"
                            ? turn.basketPlan.smartSplit.combinedRealNetCostMinor
                            : turn.basketPlan.bestSingleStore?.realNetCostMinor ?? turn.basketPlan.smartSplit.combinedRealNetCostMinor
                        )}{" "}
                        ·{" "}
                        {turn.basketPlan.recommendedStrategy === "SMART_SPLIT_TWO_STORES"
                          ? turn.basketPlan.smartSplit.combinedUsdFormatted
                          : turn.basketPlan.bestSingleStore?.estimatedUsdFormatted ?? ""}
                      </span>
                    </div>

                    {/* Action Bar: Ready Carts + Vaquita (F-05) + Hipervale (F-06/07) */}
                    <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                      <button
                        type="button"
                        data-testid="agent-card-hipervale-btn"
                        onClick={() => {
                          const hLines = extractHiperLinesFromPlan(turn.basketPlan!);
                          const total = hLines.reduce((a, l) => a + l.lineSubtotalMinor, 0);
                          onOpenHipervale(hLines, "optimize", 350, total);
                        }}
                        style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "9px", border: "none", backgroundColor: "#991B1B", color: "#FFFFFF", fontSize: "12px", fontWeight: 800, cursor: "pointer" }}
                      >
                        🎟️ Hipervale × Zensy
                      </button>
                      <button
                        type="button"
                        data-testid="agent-card-vaquita-btn"
                        disabled={busy}
                        onClick={() => void sendTurn({ text: "Divídelo en vaquita entre 10 amigos" })}
                        style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "9px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
                      >
                        🤝 Vaquita QR (10 amigos)
                      </button>
                      {turn.basketPlan.smartSplit.stores
                        .filter((s) => s.vertical === "FARMACIA")
                        .slice(0, 1)
                        .map((s) => (
                          <button
                            key={s.merchantId}
                            type="button"
                            onClick={() => onOpenPharmacySearch(s.assignedLines[0]?.matchedTitle ?? "Bloqueador solar")}
                            style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "9px", border: "none", backgroundColor: colors.accent, color: colors.accentText, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
                          >
                            💊 {s.merchantDisplayName} QR
                          </button>
                        ))}
                      <button
                        type="button"
                        data-testid="agent-toggle-detail-btn"
                        onClick={() => setExpandedDetailByTurn((p) => ({ ...p, [turn.turnId]: !p[turn.turnId] }))}
                        style={{ minHeight: "38px", padding: "6px 12px", borderRadius: "9px", border: `1px solid ${colors.border}`, backgroundColor: colors.panel, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
                      >
                        {expanded ? "Ocultar detalle ▲" : `Ver detalle (${turn.basketPlan.lines.length} ítems · Bs/L) ▼`}
                      </button>
                    </div>

                    {expanded && (
                      <div style={{ borderTop: `1px solid ${colors.border}`, paddingTop: "10px", display: "flex", flexDirection: "column", gap: "8px" }}>
                        {turn.basketPlan.lines.map((ln) => (
                          <div key={ln.lineId} style={{ fontSize: "12px", padding: "8px", borderRadius: "8px", backgroundColor: colors.subtleBg }}>
                            <div style={{ fontWeight: 800, marginBottom: "4px" }}>
                              {ln.quantity}× {ln.requestedQuery}
                            </div>
                            <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                              {ln.offersByMerchant.map((c) => (
                                <span
                                  key={`${ln.lineId}-${c.merchantId}`}
                                  style={{
                                    padding: "3px 8px",
                                    borderRadius: "6px",
                                    backgroundColor: c.merchantId === ln.bestMerchantId ? colors.okBg : colors.panel,
                                    color: c.merchantId === ln.bestMerchantId ? colors.okText : colors.text,
                                    border: `1px solid ${colors.border}`
                                  }}
                                >
                                  <strong>{c.merchantDisplayName}:</strong>{" "}
                                  {!c.pricePublicOnWeb
                                    ? `WhatsApp Delivery ${c.merchantDisplayName}`
                                    : c.volumeConfirmedOnWeb === false
                                      ? `${formatMoneyMinor(c.lineSubtotalMinor)} (⚠️ Tamaño sin confirmar en web)`
                                      : `${formatMoneyMinor(c.lineSubtotalMinor)} (${c.normalizedUnitLabelEs || "c/u"})`}
                                </span>
                              ))}
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )}

                {/* Inline Card: VAQUITA_SPLIT (F-05) */}
                {turn?.cardKind === "VAQUITA_SPLIT" && turn.vaquitaSplit && (
                  <div data-testid="agent-inline-vaquita-card" style={{ width: "100%", padding: "14px 16px", borderRadius: "14px", backgroundColor: colors.okBg, color: colors.okText, border: `1px solid ${colors.border}`, display: "flex", flexDirection: "column", gap: "8px" }}>
                    <div style={{ fontWeight: 800, fontSize: "15px" }}>
                      🤝 {turn.vaquitaSplit.titleEs} — {formatMoneyMinor(turn.vaquitaSplit.baseShareMinor)} por persona
                    </div>
                    <div style={{ fontSize: "12px" }}>{turn.vaquitaSplit.zeroCustodyNoticeEs}</div>
                    <div>
                      <a
                        href={safeHttpsHref(turn.vaquitaSplit.whatsappShareUrl)}
                        target="_blank"
                        rel="noopener noreferrer"
                        style={{ display: "inline-flex", alignItems: "center", minHeight: "38px", padding: "6px 14px", borderRadius: "9px", backgroundColor: colors.accent, color: colors.accentText, fontSize: "12px", fontWeight: 800, textDecoration: "none" }}
                      >
                        Compartir Vaquita por WhatsApp ↗
                      </a>
                    </div>
                  </div>
                )}

                {/* Inline Card: WHATSAPP_QR_VERIFIED (F-03) */}
                {turn?.cardKind === "WHATSAPP_QR_VERIFIED" && turn.whatsappQrBridge && (
                  <div
                    data-testid="agent-inline-waqr-card"
                    style={{
                      width: "100%",
                      padding: "14px 16px",
                      borderRadius: "14px",
                      backgroundColor: turn.whatsappQrBridge.verified ? colors.okBg : colors.dangerBg,
                      color: turn.whatsappQrBridge.verified ? colors.okText : colors.dangerText,
                      border: `1px solid ${colors.border}`,
                      display: "flex",
                      flexDirection: "column",
                      gap: "6px"
                    }}
                  >
                    <div style={{ fontWeight: 800, fontSize: "14px" }}>
                      {turn.whatsappQrBridge.verified
                        ? `🛡️ Puente WhatsApp-to-Vault Verificado: ${turn.whatsappQrBridge.resolvedTitularDestino}`
                        : `🚫 Bloqueado por Escudo Anti-Quishing: ${turn.whatsappQrBridge.resolvedTitularDestino}`}
                    </div>
                    <div style={{ fontSize: "12px" }}>{turn.whatsappQrBridge.reasonEs}</div>
                    {turn.whatsappQrBridge.verified && (
                      <div>
                        <button
                          type="button"
                          onClick={onOpenVaultQrs}
                          style={{ minHeight: "36px", padding: "5px 12px", borderRadius: "8px", border: "none", backgroundColor: colors.accent, color: colors.accentText, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
                        >
                          Ir a Mis QRs para firmar P-256 →
                        </button>
                      </div>
                    )}
                  </div>
                )}

                {/* Inline Card: HIPERVALE_SERIES (F-07) */}
                {turn?.cardKind === "HIPERVALE_SERIES" && turn.hipervaleSeries && (
                  <div data-testid="agent-inline-hvseries-card" style={{ width: "100%", padding: "14px 16px", borderRadius: "14px", backgroundColor: colors.solidMoneyBg, border: "2px solid #991B1B", display: "flex", flexDirection: "column", gap: "8px" }}>
                    <div style={{ fontWeight: 800, fontSize: "15px", color: colors.text }}>
                      📅 Serie Semanal Hipervale — {turn.hipervaleSeries.beneficiaryName} ({turn.hipervaleSeries.estimatedTotalUsdFormatted})
                    </div>
                    <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr 1fr" : "repeat(4, 1fr)", gap: "8px" }}>
                      {turn.hipervaleSeries.tranches.map((tr) => (
                        <div key={tr.weekIndex} style={{ padding: "8px", borderRadius: "8px", backgroundColor: tr.weekIndex === 1 ? colors.okBg : colors.subtleBg, color: tr.weekIndex === 1 ? colors.okText : colors.text, border: `1px solid ${colors.border}`, fontSize: "12px" }}>
                          <div style={{ fontWeight: 800 }}>{tr.labelSuffix}</div>
                          <div style={{ fontSize: "15px", fontWeight: 900 }}>Bs {tr.faceValueBob}</div>
                          <div style={{ fontSize: "11px", opacity: 0.85 }}>{tr.scheduledDateBotIso}</div>
                          <div style={{ fontSize: "10px", fontWeight: 800 }}>{tr.status}</div>
                        </div>
                      ))}
                    </div>
                    {turn.hipervaleSeries.tranches[0]?.issuedCard?.whatsappZeroAppShareUrl && (
                      <a
                        href={safeHttpsHref(turn.hipervaleSeries.tranches[0].issuedCard.whatsappZeroAppShareUrl)}
                        target="_blank"
                        rel="noopener noreferrer"
                        style={{ display: "inline-flex", alignItems: "center", width: "fit-content", minHeight: "36px", padding: "5px 12px", borderRadius: "8px", backgroundColor: "#166534", color: "#FFFFFF", fontSize: "12px", fontWeight: 700, textDecoration: "none" }}
                      >
                        Enviar Vale 1/{turn.hipervaleSeries.tranches.length} por WhatsApp (Zero-App) ↗
                      </a>
                    )}
                  </div>
                )}

                {/* Inline Card: HIPERVALE_OPT (F-06) */}
                {turn?.cardKind === "HIPERVALE_OPT" && turn.hipervaleOpt && (
                  <div style={{ width: "100%", padding: "14px 16px", borderRadius: "14px", backgroundColor: colors.solidMoneyBg, border: "2px solid #991B1B", display: "flex", flexDirection: "column", gap: "8px" }}>
                    <div style={{ fontWeight: 800, fontSize: "14px" }}>
                      🎟️ Hipervale Bs {turn.hipervaleOpt.voucherFaceBob} · Aprovechamiento {(turn.hipervaleOpt.utilizationBps / 100).toFixed(1)}%
                    </div>
                    <button
                      type="button"
                      onClick={() => onOpenHipervale(turn.hipervaleOpt!.lines, "issue", turn.hipervaleOpt!.voucherFaceBob)}
                      style={{ width: "fit-content", minHeight: "38px", padding: "6px 14px", borderRadius: "9px", border: "none", backgroundColor: "#991B1B", color: "#FFFFFF", fontSize: "12px", fontWeight: 800, cursor: "pointer" }}
                    >
                      Abrir Modo Caja + Código de Barras Code 128B →
                    </button>
                  </div>
                )}

                {/* Inline Card: INFLATION_REPORT (F-08) */}
                {turn?.cardKind === "INFLATION_REPORT" && turn.inflationReport && (
                  <div data-testid="agent-inline-inflation-card" style={{ width: "100%", padding: "14px 16px", borderRadius: "14px", backgroundColor: colors.solidMoneyBg, border: `1px solid ${colors.border}`, display: "flex", flexDirection: "column", gap: "8px" }}>
                    <div style={{ fontWeight: 800, fontSize: "14px" }}>📈 Termómetro de Inflación de Tu Hogar</div>
                    <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "8px" }}>
                      {turn.inflationReport.stockUpOpportunities.slice(0, 2).map((op, i) => (
                        <div key={i} style={{ padding: "8px", borderRadius: "8px", backgroundColor: colors.okBg, color: colors.okText, fontSize: "12px" }}>
                          <strong>{op.title}</strong> ({op.merchantName})<br />
                          {op.normalizedUnitLabelEs} · {op.savingNoteEs}
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {/* Inline Card: REFILL_RADAR (F-09) */}
                {turn?.cardKind === "REFILL_RADAR" && turn.refillRadar && (
                  <div data-testid="agent-inline-refill-card" style={{ width: "100%", padding: "14px 16px", borderRadius: "14px", backgroundColor: colors.solidMoneyBg, border: `1px solid ${colors.border}`, display: "flex", flexDirection: "column", gap: "8px" }}>
                    <div style={{ fontWeight: 800, fontSize: "14px" }}>💊 Botiquín Crónico Familiar (Auto-Cotizado Día 25)</div>
                    {turn.refillRadar.items.map((it) => (
                      <div key={it.refillId} style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px", padding: "8px", borderRadius: "8px", backgroundColor: it.dueAlertActive ? colors.warnBg : colors.subtleBg, color: it.dueAlertActive ? colors.warnText : colors.text, fontSize: "12px" }}>
                        <div>
                          <strong>{it.productQuery}</strong> · {it.actionHintEs}
                        </div>
                        <button
                          type="button"
                          onClick={() => onOpenPharmacySearch(it.productQuery)}
                          style={{ minHeight: "34px", padding: "4px 10px", borderRadius: "8px", border: "none", backgroundColor: colors.accent, color: colors.accentText, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
                        >
                          Pedir con QR Verificado →
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                {/* Inline Card: SIAT_FLYWHEEL_REWARD (F-10) */}
                {turn?.cardKind === "SIAT_FLYWHEEL_REWARD" && turn.siatFlywheel && (
                  <div data-testid="agent-inline-siat-flywheel-card" style={{ width: "100%", padding: "14px 16px", borderRadius: "14px", backgroundColor: colors.okBg, color: colors.okText, border: `1px solid ${colors.border}`, display: "flex", flexDirection: "column", gap: "6px" }}>
                    <div style={{ fontWeight: 800, fontSize: "14px" }}>
                      🧾 +{turn.siatFlywheel.bonusAiTurnsAwarded} turnos IA gratis · {turn.siatFlywheel.contributedItemsCount} precios reales de {turn.siatFlywheel.merchantDisplayName}
                    </div>
                    <div style={{ fontSize: "12px" }}>{turn.siatFlywheel.contributedTitles.join(" · ")}</div>
                    <div style={{ fontSize: "11px" }}>{turn.siatFlywheel.piiStrippedGuaranteeEs}</div>
                  </div>
                )}

                {/* Guided Follow-Up Ghost Pills */}
                {isLatestAgent && turn?.suggestedFollowUps && turn.suggestedFollowUps.length > 0 && (
                  <div style={{ display: "flex", flexWrap: "wrap", gap: "6px", marginTop: "2px" }}>
                    {turn.suggestedFollowUps.map((fu, i) => (
                      <button
                        key={i}
                        type="button"
                        data-testid={`agent-followup-${i}`}
                        disabled={busy}
                        onClick={() => void sendTurn({ text: fu.promptEs })}
                        style={{
                          minHeight: "34px",
                          padding: "5px 11px",
                          borderRadius: "999px",
                          border: `1px solid ${colors.border}`,
                          backgroundColor: colors.panel,
                          color: colors.text,
                          fontSize: "12px",
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        {fu.labelEs}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            );
          })
        )}

        {busy && (
          <div role="status" style={{ fontSize: "13px", color: colors.muted, fontWeight: 600 }}>
            Zensy IA está comparando precios y calculando determinísticamente...
          </div>
        )}
        <div ref={endRef} />
      </div>

      {/* Sticky Bottom Unified Multimodal Composer */}
      <div
        style={{
          position: "sticky",
          bottom: 0,
          width: "100%",
          backgroundColor: colors.bg,
          borderTop: `1px solid ${colors.border}`,
          padding: isMobile ? "10px 12px" : "12px 20px"
        }}
      >
        <div style={{ maxWidth: "780px", margin: "0 auto", display: "flex", flexDirection: "column", gap: "8px" }}>
          {showToolsTray && (
            <div
              data-testid="agent-tools-tray"
              style={{
                display: "flex",
                flexWrap: "wrap",
                gap: "8px",
                padding: "10px",
                borderRadius: "12px",
                backgroundColor: colors.panel,
                border: `1px solid ${colors.border}`
              }}
            >
              <button
                type="button"
                onClick={() => photoRef.current?.click()}
                style={{ minHeight: "36px", padding: "5px 10px", borderRadius: "8px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
              >
                📷 Foto lista / receta
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-waqr-icnorte"
                onClick={() =>
                  void sendTurn({
                    text: "Verificar QR recibido de IC Norte por WhatsApp",
                    displayUserText: "🛡️ Verificar QR WhatsApp IC Norte (Bs 89,50)",
                    attachmentKind: "WHATSAPP_QR",
                    attachmentPayload: SAMPLE_ICNORTE_WA_QR
                  })
                }
                style={{ minHeight: "36px", padding: "5px 10px", borderRadius: "8px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
              >
                🛡️ Verificar QR WhatsApp IC Norte
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-siat-xml"
                onClick={() =>
                  void sendTurn({
                    text: "Aportar factura SIAT XML de Hipermaxi (0% PII)",
                    displayUserText: "🧾 Factura SIAT XML Hipermaxi (0% PII → Precios reales + Turnos)",
                    attachmentKind: "SIAT_XML",
                    attachmentPayload: SAMPLE_SIAT_SUPER_XML
                  })
                }
                style={{ minHeight: "36px", padding: "5px 10px", borderRadius: "8px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
              >
                🧾 Aportar Factura SIAT XML (0% PII)
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-refills"
                onClick={() => void sendTurn({ text: "Revisar mi botiquín crónico familiar 28 días" })}
                style={{ minHeight: "36px", padding: "5px 10px", borderRadius: "8px", border: `1px solid ${colors.border}`, backgroundColor: colors.subtleBg, color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
              >
                💊 Botiquín Crónico 28 días
              </button>
            </div>
          )}

          <input
            ref={photoRef}
            type="file"
            accept="image/*"
            aria-label="Adjuntar foto de lista o receta"
            style={{ display: "none" }}
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (f) handlePhotoFile(f);
              e.target.value = "";
            }}
          />

          <form
            onSubmit={(e) => {
              e.preventDefault();
              void sendTurn({ text: input });
            }}
            style={{
              display: "flex",
              alignItems: "center",
              gap: "8px",
              padding: "6px 8px",
              borderRadius: "16px",
              border: `${colors.borderWidth} solid ${colors.border}`,
              backgroundColor: colors.panel
            }}
          >
            <button
              type="button"
              data-testid="agent-tools-btn"
              aria-label="Adjuntar foto, QR WhatsApp o Factura SIAT"
              aria-expanded={showToolsTray}
              onClick={() => setShowToolsTray((v) => !v)}
              style={{
                minWidth: "40px",
                minHeight: "40px",
                borderRadius: "12px",
                border: `1px solid ${colors.border}`,
                backgroundColor: showToolsTray ? colors.accent : colors.subtleBg,
                color: showToolsTray ? colors.accentText : colors.text,
                fontSize: "18px",
                fontWeight: 800,
                cursor: "pointer"
              }}
            >
              ＋
            </button>
            <label htmlFor="agent-chat-input" style={{ position: "absolute", left: "-9999px" }}>
              Mensaje para Zensy IA
            </label>
            <input
              id="agent-chat-input"
              data-testid="agent-chat-input"
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Escribe o dicta: 4 Coca-Colas, cambia a retornable, vaquita 10 amigos..."
              style={{
                flex: 1,
                minHeight: "40px",
                border: "none",
                borderRadius: "8px",
                padding: "0 6px",
                backgroundColor: "transparent",
                color: colors.text,
                fontSize: "14px",
                minWidth: 0
              }}
            />
            <button
              type="button"
              data-testid="agent-chat-voice-btn"
              aria-label={recording ? "Detener voz" : "Dictar por voz"}
              onClick={() => void handleVoiceToggle()}
              style={{
                minWidth: "40px",
                minHeight: "40px",
                borderRadius: "12px",
                border: `1px solid ${recording ? "#DC2626" : colors.border}`,
                backgroundColor: recording ? "#FEE2E2" : colors.subtleBg,
                color: recording ? "#991B1B" : colors.text,
                fontSize: "16px",
                cursor: "pointer"
              }}
            >
              {recording ? "⏹" : "🎙️"}
            </button>
            <button
              type="submit"
              data-testid="agent-chat-send-btn"
              disabled={busy}
              aria-label="Enviar mensaje"
              style={{
                minWidth: "40px",
                minHeight: "40px",
                padding: "0 14px",
                borderRadius: "12px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 800,
                fontSize: "14px",
                cursor: "pointer"
              }}
            >
              ↑
            </button>
          </form>
        </div>
      </div>
      </BodyTag>
    </div>
  );
};

export default ZensyAgenticChatScreen;
