import React, { Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { HipervaleLineUi } from "./HipervaleWowModal";
import { QrCodeSvg } from "./QrCodeSvg";
import {
  createDefaultBrowserHostShellAdapter,
  type BoliviaHostShellAdapter,
  type ZensyCheckoutOrderIntent
} from "./BoliviaHostShellAdapter";
import type { ZensyLinkedWalletStatusUi } from "./ZensyPayCheckoutSheet";
import { formatMoneyMinor } from "./types";

const LazyZensyPayCheckoutSheet = React.lazy(() => import("./ZensyPayCheckoutSheet"));
import {
  InteractiveShoppingListCard,
  type BasketPlanUi
} from "./InteractiveShoppingListCard";
import {
  LifestyleConciergeCard,
  type LifestyleConciergePlanUi
} from "./LifestyleConciergeCard";
import {
  BeverageDeliveryOptimizerCard,
  DirectMerchantOrderCard,
  HomeRepairConciergeCard,
  OfficePensionGroupCard,
  type BeverageDeliveryPlanUi,
  type DirectMerchantOrderPlanUi,
  type HomeRepairDiagnosisPlanUi,
  type OfficePensionGroupOrderUi
} from "./LocalMarketVerticalCards";
import {
  BoardWowPlaybookDrawer,
  SharedRoomLiveSplitCard,
  SharedRoomModal,
  type SharedRoomSnapshotUi
} from "./SharedRoomPanel";
import { ZensyLiveCallModal, type LiveCallTurnResult } from "./ZensyLiveCallModal";
import {
  MEETING_100_PROMPTS,
  MEETING_CATEGORIES,
  MEETING_JOURNEY_LEVELS,
  type MeetingCategoryId,
  type MeetingJourneyLevel
} from "./boliviaMeeting100Prompts";
import {
  AppetiteAvatarGroup,
  AppetiteBadge,
  AppetiteBrandBackdrop,
  AppetiteButton,
  AppetiteChartBarHorizontal,
  AppetiteChartBullet,
  AppetiteGlassLayer,
  AppetiteIcon,
  AppetiteLiveCardSteps,
  AppetiteNavigationDrawer,
  AppetiteSparkline,
  AppetiteTrendChip,
  AppetiteTypingIndicator,
  AppetiteVoiceWaveform,
  AppetiteWeekStrip,
  triggerAppetiteHaptic,
  useAppetiteTheme
} from "./appetite";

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
  modelEngineUsed?: string;
  spokenBriefEs?: string;
  basketPlan?: BasketPlanUi | null;
  lifestylePlan?: LifestyleConciergePlanUi | null;
  homeRepairPlan?: HomeRepairDiagnosisPlanUi | null;
  directMerchantOrder?: DirectMerchantOrderPlanUi | null;
  officePensionOrder?: OfficePensionGroupOrderUi | null;
  beverageDeliveryPlan?: BeverageDeliveryPlanUi | null;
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
  mealPlan?: {
    planTitleEs: string;
    daysCount: number;
    peopleCount: number;
    budgetTargetMinor?: number | null;
    supermarketEffectiveMinor: number;
    supermarketSiat13CreditMinor: number;
    freshMarketEnvelope: {
      enabled: boolean;
      envelopeTitleEs: string;
      suggestedPaymentModeEs: string;
      reservedMinor: number;
      items: Array<{ nameEs: string; quantityLabelEs: string; estimatedMinor: number }>;
      guidanceEs: string;
      marketNameEs?: string;
      priceSourceBadgeEs?: string;
      supermarketEquivalentMinor?: number;
      estimatedFeriaSavingMinor?: number;
    };
    deliveryDinnersEnvelope?: {
      enabled: boolean;
      nightsCount: number;
      winningPlatformEs: string;
      perNightFoodMinor: number;
      perNightDeliveredMinor: number;
      reservedTotalMinor: number;
      plannedNightsEs: string[];
      platformQuotes: Array<{
        platformName: string;
        foodSubtotalMinor: number;
        deliveryFeeMinor: number;
        serviceFeeMinor: number;
        totalDeliveredMinor: number;
        winner: boolean;
        noteEs: string;
      }>;
      pickupVsAppSavingTipEs: string;
    };
    combinedHouseholdTotalMinor: number;
    remainingBudgetMarginMinor?: number | null;
    budgetSatisfied: boolean;
    perPersonPerDayMinor: number;
    recommendedHipervaleFaceBob: number;
    days: Array<{
      dayIndex: number;
      dayLabelEs: string;
      breakfastEs: string;
      lunchEs: string;
      dinnerEs: string;
    }>;
    plannerEngineUsed: string;
  } | null;
  scopeGuidanceCapabilitiesEs?: string[];
}

export interface AgentChatMessage {
  id: string;
  role: "user" | "agent" | "system";
  text: string;
  senderName?: string;
  senderEmail?: string;
  senderInitials?: string;
  imagePreviewUrl?: string;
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
  lockedBoardMode?: boolean;
  corpUser?: {
    email?: string | null;
    displayName?: string | null;
    photoUrl?: string | null;
  };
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
  hostAdapter?: BoliviaHostShellAdapter;
}

const PERK_OPTIONS = [
  { code: "BMSC_SUPER_10", label: "Banco Mercantil (-10%)" },
  { code: "BNB_SUPER_12", label: "Banco Nacional (-12%)" },
  { code: "BCP_QR_8", label: "BCP QR (-8%)" },
  { code: "CLUB_HIPERMAXI_5", label: "Club Hipermaxi (-5%)" },
  { code: "FARMACLUB_10", label: "Farmaclub (-10%)" }
];

const SAMPLE_SIAT_SUPER_XML = `<facturaElectronicaCompraVenta><cabecera><nitEmisor>1028419025</nitEmisor><razonSocialEmisor>HIPERMAXI S.A.</razonSocialEmisor><numeroFactura>88412</numeroFactura><cuf>HMX2026SCZ88412AABBCCDD11223344</cuf><montoTotal>108.50</montoTotal></cabecera><detalle><descripcion>Coca-Cola Sabor Original 2 L</descripcion><cantidad>4</cantidad><precioUnitario>13.00</precioUnitario></detalle><detalle><descripcion>Pepsi Black Sin Azúcar 2 L</descripcion><cantidad>3</cantidad><precioUnitario>10.50</precioUnitario></detalle><detalle><descripcion>Arroz Grano de Oro Caisy 1 kg</descripcion><cantidad>2</cantidad><precioUnitario>12.50</precioUnitario></detalle></facturaElectronicaCompraVenta>`;

const SAMPLE_ICNORTE_WA_QR = "SIMPLEQR|ICN-WA-2026-44|8950|IC_NORTE_SA";

const OFFLINE_CITY_MARKETS: Record<string, { full: string; short: string; pct: number }> = {
  SCZ: { full: "Mercado Abasto / Feria Barrio Lindo y Mutualista (Santa Cruz)", short: "Mercado Abasto / Mutualista", pct: 25 },
  LPZ: { full: "Mercado Rodríguez / Feria El Tejar y Villa Fátima (La Paz)", short: "Mercado Rodríguez", pct: 24 },
  CBBA: { full: "La Cancha — Mercado Calatayud y Fidel Araníbar (Cochabamba)", short: "La Cancha · Calatayud", pct: 28 },
  TJA: { full: "Mercado Campesino y Mercado Central (Tarija)", short: "Mercado Campesino TJA", pct: 26 },
  CHQ: { full: "Mercado Campesino y Mercado Central (Sucre)", short: "Mercado Campesino Sucre", pct: 25 },
  ORU: { full: "Mercado Campero y Feria Kantuta (Oruro)", short: "Mercado Campero / Kantuta", pct: 24 },
  PTS: { full: "Mercado Uyuni y Mercado Chuquimia (Potosí)", short: "Mercado Uyuni · Potosí", pct: 23 },
  BEN: { full: "Mercado Campesino y Mercado Pompeya (Trinidad)", short: "Mercado Pompeya · Beni", pct: 22 },
  PND: { full: "Mercado Central Abasto (Cobija)", short: "Mercado Central Cobija", pct: 18 }
};

function buildOfflineLifestyleTurn(
  text: string,
  perks: string[],
  cityCode: string,
  hasPhoto: boolean
): AgentTurnResp | null {
  const normalized = text.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
  const asksTea = normalized.includes("tea") || normalized.includes("tienda amiga") || normalized.includes("sin interes");
  if (asksTea) return null;

  const isGift =
    normalized.includes("amigo secreto") ||
    normalized.includes("intercambio") ||
    normalized.includes("regalo para") ||
    normalized.includes("regalarle") ||
    (normalized.includes("le gusta") && (normalized.includes("regalo") || /\d{2,4}/.test(normalized)));

  const isPerfume =
    !isGift &&
    (normalized.includes("perfume") ||
      normalized.includes("fragancia") ||
      normalized.includes("colonia") ||
      normalized.includes("cosmet") ||
      normalized.includes("cosmeet") ||
      normalized.includes("sauvage"));

  const isRoom =
    !isGift &&
    !isPerfume &&
    (normalized.includes("casaideas") ||
      normalized.includes("casa ideas") ||
      normalized.includes("multicenter") ||
      ((normalized.includes("silla") ||
        normalized.includes("butaca") ||
        normalized.includes("mueble") ||
        normalized.includes("decora") ||
        normalized.includes("lampara") ||
        normalized.includes("cojin")) &&
        (normalized.includes("sala") ||
          normalized.includes("living") ||
          normalized.includes("comedor") ||
          normalized.includes("combin") ||
          normalized.includes("espacio"))));

  if (!isGift && !isPerfume && !isRoom) return null;

  const budgetMatch =
    normalized.match(/(?:tengo|presupuesto|monto|tope|hasta|maximo|con)\s*(?:de\s+)?(?:bs\.?\s*)?(\d{2,5})/) ??
    normalized.match(/(\d{2,5})\s*(?:bs\.?|bolivianos?)/);
  const parsedBudgetBob = budgetMatch?.[1] ? Number(budgetMatch[1]) : null;
  const budgetMinor = parsedBudgetBob && parsedBudgetBob >= 50 && parsedBudgetBob <= 50_000 ? parsedBudgetBob * 100 : null;

  if (isPerfume) {
    const allPerfumes = [
      {
        offerId: "dsm-boucheron-quatre",
        merchantId: "dismac",
        merchantDisplayName: "Dismac",
        titleEs: "Perfume Boucheron Quatre Pour Homme EDT 100 ml",
        categoryLabelEs: "Perfumería",
        priceMinor: 86_900,
        deliveryFeeMinor: 2_000,
        totalDeliveredMinor: 88_900,
        matchReasonEs: "Salida limpia de lima y cedro con elegancia diaria, disponible en Dismac con opción de cuotas.",
        attributesBadgeEs: "Cítrico amaderado · EDT 100 ml",
        dataSourceBadgeEs: "Referencia catálogo Dismac Bolivia",
        officialUrl: "https://www.dismac.com.bo/catalogsearch/result/?q=Boucheron+Quatre",
        installmentsNoteEs: "MiniCuotas Dismac disponibles"
      },
      {
        offerId: "csm-mb-explorer",
        merchantId: "cosmet",
        merchantDisplayName: "Cosmet",
        titleEs: "Montblanc Explorer Platinum EDP 100 ml",
        categoryLabelEs: "Perfumería",
        priceMinor: 69_500,
        deliveryFeeMinor: 1_500,
        totalDeliveredMinor: 71_000,
        matchReasonEs: "Comparte la combinación de bergamota, ambroxan y maderas limpias a casi la mitad del precio de lujo.",
        attributesBadgeEs: "Amaderado aromático · EDP 100 ml",
        dataSourceBadgeEs: "Referencia catálogo Cosmet Bolivia",
        officialUrl: "https://www.cosmet.com.bo/explorer-platinum-mo219mo27.html"
      },
      {
        offerId: "csm-bleu-chanel",
        merchantId: "cosmet",
        merchantDisplayName: "Cosmet",
        titleEs: "Chanel Bleu de Chanel EDP 100 ml",
        categoryLabelEs: "Perfumería",
        priceMinor: 178_704,
        deliveryFeeMinor: 1_500,
        totalDeliveredMinor: 180_204,
        matchReasonEs: "Clásico cítrico amaderado versátil para oficina y noche disponible en Cosmet Bolivia.",
        attributesBadgeEs: "Cítrico amaderado · USD 153.00 · TC 11,68",
        dataSourceBadgeEs: "Referencia catálogo Cosmet Bolivia",
        officialUrl: "https://www.cosmet.com.bo/bleu-chanel-191ch21.html"
      },
      {
        offerId: "dsm-armaf-cdni",
        merchantId: "dismac",
        merchantDisplayName: "Dismac",
        titleEs: "Perfume Armaf Club de Nuit Intense EDT 105 ml",
        categoryLabelEs: "Perfumería",
        priceMinor: 42_900,
        deliveryFeeMinor: 2_000,
        totalDeliveredMinor: 44_900,
        matchReasonEs: "Alternativa de gran fijación con salida cítrica y fondo amaderado a precio intermedio.",
        attributesBadgeEs: "Cítrico amaderado · EDT 105 ml",
        dataSourceBadgeEs: "Referencia catálogo Dismac Bolivia",
        officialUrl: "https://www.dismac.com.bo/catalogsearch/result/?q=Armaf+Club+de+Nuit",
        installmentsNoteEs: "MiniCuotas Dismac disponibles"
      },
      {
        offerId: "csm-ab-blue",
        merchantId: "cosmet",
        merchantDisplayName: "Cosmet",
        titleEs: "Antonio Banderas Blue Seduction EDT 100 ml",
        categoryLabelEs: "Perfumería",
        priceMinor: 24_500,
        deliveryFeeMinor: 1_500,
        totalDeliveredMinor: 26_000,
        matchReasonEs: "Opción accesible en Cosmet con frescura cítrica y menta limpia ideal para todos los días.",
        attributesBadgeEs: "Cítrico acuático · EDT 100 ml",
        dataSourceBadgeEs: "Referencia catálogo Cosmet Bolivia",
        officialUrl: "https://www.cosmet.com.bo/categorias-fragancias"
      }
    ];
    const recs = budgetMinor ? allPerfumes.filter((p) => p.priceMinor <= budgetMinor) : allPerfumes;
    const finalRecs = recs.length > 0 ? recs : allPerfumes.slice(-3);
    const diag = hasPhoto
      ? "Analicé la foto de tu perfume y detecté un perfil Cítrico amaderado fresco (bergamota, lavanda limpia y cedro). Aquí tienes opciones parecidas en Cosmet y Dismac en distintos rangos de precio."
      : "Para el perfil Cítrico amaderado fresco (bergamota, maderas limpias y ambroxan), seleccioné opciones muy parecidas en Cosmet y Dismac desde alternativas accesibles hasta líneas de diseñador.";
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "PERFUME_SOMMELIER",
      cardKind: "LIFESTYLE_CONCIERGE",
      replyTextEs: diag,
      lifestylePlan: {
        mode: "PERFUME_SOMMELIER",
        city: cityCode,
        headlineEs: "Perfumes parecidos en Cosmet y Dismac (Cítrico amaderado fresco)",
        visualOrProfileDiagnosisEs: diag,
        detectedTagsEs: ["Cítrico amaderado", "Bergamota", "Cedro limpio", "Uso diario"],
        storesConsultedEs: ["Cosmet", "Dismac"],
        budgetTargetMinor: budgetMinor,
        recommendations: finalRecs,
        hasUploadedPhoto: hasPhoto
      },
      activePerks: perks,
      suggestedFollowUps: [
        { labelEs: "Ver opciones parecidas hasta Bs 450", promptEs: "Quisiera ver perfumes parecidos a este con tope máximo de 450 bolivianos en Cosmet y Dismac" },
        { labelEs: "Ver estuches de regalo en Cosmet", promptEs: "Tengo que jugar amigo secreto, le gusta el perfume y skincare, tengo 220 bolivianos" }
      ]
    };
  }

  if (isRoom) {
    const roomItems = [
      {
        offerId: "mlt-silla-eames-gris",
        merchantId: "multicenter",
        merchantDisplayName: "Multicenter",
        titleEs: "Silla Acento Eames Tapizada Gris Perla Patas Madera Haya",
        categoryLabelEs: "Sillas y Sala",
        priceMinor: 38_900,
        deliveryFeeMinor: 2_500,
        totalDeliveredMinor: 41_400,
        matchReasonEs: "Su tapiz gris perla y patas de madera clara armonizan con salas beige y pisos cálidos sin recargar.",
        attributesBadgeEs: "Tapiz gris perla · Patas madera haya",
        dataSourceBadgeEs: "Referencia catálogo Multicenter Bolivia",
        officialUrl: "https://www.multicenter.com/silla-acento-eames?_q=Silla%20Acento%20Eames&map=ft"
      },
      {
        offerId: "dsm-butaca-nordica",
        merchantId: "dismac",
        merchantDisplayName: "Dismac",
        titleEs: "Butaca Acento Nórdica Tapiz Lino Beige y Madera",
        categoryLabelEs: "Sillas y Sala",
        priceMinor: 89_900,
        deliveryFeeMinor: 2_000,
        totalDeliveredMinor: 91_900,
        matchReasonEs: "Aporta comodidad de lectura y combina con sofás claros u oscuros gracias al lino natural.",
        attributesBadgeEs: "Tapiz lino beige · Patas madera clara",
        dataSourceBadgeEs: "Referencia catálogo Dismac Bolivia",
        officialUrl: "https://www.dismac.com.bo/catalogsearch/result/?q=Butaca+Nordica+Lino",
        installmentsNoteEs: "MiniCuotas Dismac disponibles"
      },
      {
        offerId: "cas-banqueta-tejida",
        merchantId: "casaideas",
        merchantDisplayName: "Casaideas",
        titleEs: "Banqueta Auxiliar Madera Clara con Asiento Tejido Natural",
        categoryLabelEs: "Asientos y Sala",
        priceMinor: 32_900,
        deliveryFeeMinor: 1_800,
        totalDeliveredMinor: 34_700,
        matchReasonEs: "Suma textura orgánica y un asiento extra liviano que dialoga con la madera de tu sala.",
        attributesBadgeEs: "Madera clara · Tejido fibra natural",
        dataSourceBadgeEs: "Referencia catálogo Casaideas Bolivia",
        officialUrl: "https://www.casaideas.com.bo/search/Banqueta%20Madera"
      },
      {
        offerId: "mlt-silla-caramelo",
        merchantId: "multicenter",
        merchantDisplayName: "Multicenter",
        titleEs: "Silla Sala/Comedor Cuero Ecológico Caramelo y Metal Negro",
        categoryLabelEs: "Sillas y Sala",
        priceMinor: 54_900,
        deliveryFeeMinor: 2_500,
        totalDeliveredMinor: 57_400,
        matchReasonEs: "El tono caramelo rompe la monotonía neutra y suma calidez moderna inmediata.",
        attributesBadgeEs: "Cuero ecológico caramelo · Base negra",
        dataSourceBadgeEs: "Referencia catálogo Multicenter Bolivia",
        officialUrl: "https://www.multicenter.com/poltrona-silla-caramelo?_q=Poltrona%20Silla&map=ft"
      },
      {
        offerId: "cas-cojines-lino",
        merchantId: "casaideas",
        merchantDisplayName: "Casaideas",
        titleEs: "Set 2 Cojines Lino Texturizado Beige y Verde Salvia 45x45 cm",
        categoryLabelEs: "Textil de Sala",
        priceMinor: 15_800,
        deliveryFeeMinor: 1_800,
        totalDeliveredMinor: 17_600,
        matchReasonEs: "Conecta visualmente el sofá actual con las sillas nuevas usando neutros suaves.",
        attributesBadgeEs: "Funda lavable · Tonos naturales",
        dataSourceBadgeEs: "Referencia catálogo Casaideas Bolivia",
        officialUrl: "https://www.casaideas.com.bo/search/Cojin%20Lino"
      }
    ];
    const finalItems = budgetMinor ? roomItems.filter((r) => r.priceMinor <= budgetMinor) : roomItems;
    const diag = hasPhoto
      ? "Revisé la foto de tu sala y detecté un estilo Nórdico cálido con tonos neutros y madera natural. Te convienen sillas en lino beige, gris perla o cuero caramelo con patas de madera clara."
      : "Para una sala cálida de tonos neutros y madera clara, te convienen sillas y banquetas en lino beige, gris perla o acento caramelo que mantengan amplitud visual.";
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "ROOM_DECOR_MATCHER",
      cardKind: "LIFESTYLE_CONCIERGE",
      replyTextEs: diag,
      lifestylePlan: {
        mode: "ROOM_DECOR_MATCHER",
        city: cityCode,
        headlineEs: "Sillas y decoración que combinan con tu sala (Casaideas · Multicenter · Dismac)",
        visualOrProfileDiagnosisEs: diag,
        detectedTagsEs: ["Nórdico cálido", "Madera clara", "Lino beige", "Gris perla"],
        storesConsultedEs: ["Casaideas", "Multicenter", "Dismac"],
        budgetTargetMinor: budgetMinor,
        recommendations: finalItems.length > 0 ? finalItems : roomItems,
        hasUploadedPhoto: hasPhoto
      },
      activePerks: perks,
      suggestedFollowUps: [
        { labelEs: "Ver opciones de sillas hasta Bs 550", promptEs: "Quisiera sillas que combinen con mi sala con tope de 550 bolivianos en Casaideas y Multicenter" },
        { labelEs: "Sumar lámpara y cojines que hagan juego", promptEs: "Quisiera lámparas y cojines que combinen con mi sala cálida en Casaideas" }
      ]
    };
  }

  // SECRET_SANTA_GIFT with strict <= budgetMinor math
  const targetMinor = budgetMinor ?? 25_000;
  const giftCatalog = [
    {
      offerId: "cas-prensa-francesa",
      merchantId: "casaideas",
      merchantDisplayName: "Casaideas",
      titleEs: "Prensa Francesa Borosilicato y Bambú 600 ml",
      categoryLabelEs: "Café y Mesa",
      priceMinor: 12_900,
      deliveryFeeMinor: 1_800,
      totalDeliveredMinor: 14_700,
      matchReasonEs: "Diseño minimalista en vidrio y bambú, favorito para amantes del café de especialidad.",
      attributesBadgeEs: "Vidrio térmico + bambú · 600 ml",
      dataSourceBadgeEs: "Referencia catálogo Casaideas Bolivia",
      officialUrl: "https://www.casaideas.com.bo/search/Prensa%20Francesa"
    },
    {
      offerId: "cas-tazas-gres",
      merchantId: "casaideas",
      merchantDisplayName: "Casaideas",
      titleEs: "Set 2 Tazas Gres Artesanal Esmaltado Arena 380 ml",
      categoryLabelEs: "Café y Mesa",
      priceMinor: 6_900,
      deliveryFeeMinor: 1_800,
      totalDeliveredMinor: 8_700,
      matchReasonEs: "Cerámica minimalista que completa el ritual de café o lectura en el escritorio.",
      attributesBadgeEs: "Cerámica gres · 380 ml",
      dataSourceBadgeEs: "Referencia catálogo Casaideas Bolivia",
      officialUrl: "https://www.casaideas.com.bo/search/Tazas%20Gres"
    },
    {
      offerId: "cas-lampara-lectura",
      merchantId: "casaideas",
      merchantDisplayName: "Casaideas",
      titleEs: "Lámpara de Lectura Recargable Touch Luz Cálida",
      categoryLabelEs: "Lectura y Escritorio",
      priceMinor: 13_900,
      deliveryFeeMinor: 1_800,
      totalDeliveredMinor: 15_700,
      matchReasonEs: "Práctica y sin cables a la vista para leer de noche o iluminar un escritorio minimalista.",
      attributesBadgeEs: "USB-C recargable · 3 brillos",
      dataSourceBadgeEs: "Referencia catálogo Casaideas Bolivia",
      officialUrl: "https://www.casaideas.com.bo/search/Lampara%20Lectura"
    },
    {
      offerId: "cas-org-escritorio",
      merchantId: "casaideas",
      merchantDisplayName: "Casaideas",
      titleEs: "Organizador de Escritorio Madera Acacia Minimalista",
      categoryLabelEs: "Escritorio y Orden",
      priceMinor: 10_900,
      deliveryFeeMinor: 1_800,
      totalDeliveredMinor: 12_700,
      matchReasonEs: "Ordena el espacio de trabajo sumando calidez natural en madera acacia.",
      attributesBadgeEs: "Madera acacia · Diseño limpio",
      dataSourceBadgeEs: "Referencia catálogo Casaideas Bolivia",
      officialUrl: "https://www.casaideas.com.bo/search/Organizador%20Escritorio"
    },
    {
      offerId: "csm-difusor-te",
      merchantId: "cosmet",
      merchantDisplayName: "Cosmet",
      titleEs: "Difusor Aromático Cosmet Té Blanco & Bambú 200 ml",
      categoryLabelEs: "Aromas de Hogar",
      priceMinor: 14_500,
      deliveryFeeMinor: 1_500,
      totalDeliveredMinor: 16_000,
      matchReasonEs: "Aroma limpio y discreto de hotel boutique ideal para escritorio o mesa de noche.",
      attributesBadgeEs: "Frasco vidrio · Aroma limpio",
      dataSourceBadgeEs: "Referencia catálogo Cosmet Bolivia",
      officialUrl: "https://www.cosmet.com.bo/categorias-fragancias"
    },
    {
      offerId: "mlt-planta-ceramica",
      merchantId: "multicenter",
      merchantDisplayName: "Multicenter",
      titleEs: "Planta Decorativa Ficus/Olivo en Maceta Cerámica Blanca",
      categoryLabelEs: "Plantas y Deco",
      priceMinor: 14_500,
      deliveryFeeMinor: 2_500,
      totalDeliveredMinor: 17_000,
      matchReasonEs: "Aporta un toque verde minimalista al escritorio sin requerir mantenimiento.",
      attributesBadgeEs: "Maceta cerámica mate",
      dataSourceBadgeEs: "Referencia catálogo Multicenter Bolivia",
      officialUrl: "https://www.multicenter.com/planta-decorativa-maceta?_q=Planta%20Decorativa&map=ft"
    },
    {
      offerId: "dsm-philips-groom",
      merchantId: "dismac",
      merchantDisplayName: "Dismac",
      titleEs: "Kit Cuidado Personal Recortadora Philips Multigroom",
      categoryLabelEs: "Cuidado Personal",
      priceMinor: 23_900,
      deliveryFeeMinor: 2_000,
      totalDeliveredMinor: 25_900,
      matchReasonEs: "Regalo práctico de marca reconocida con respaldo directo en Dismac.",
      attributesBadgeEs: "Inalámbrica · 6 accesorios",
      dataSourceBadgeEs: "Referencia catálogo Dismac Bolivia",
      officialUrl: "https://www.dismac.com.bo/catalogsearch/result/?q=Philips+Multigroom"
    }
  ].filter((it) => it.priceMinor <= targetMinor);

  const combos: NonNullable<LifestyleConciergePlanUi["giftCombos"]> = [];
  const p0 = giftCatalog[0];
  const p1 = giftCatalog[1];
  if (p0 && p1 && p0.priceMinor + p1.priceMinor <= targetMinor) {
    const sum = p0.priceMinor + p1.priceMinor;
    combos.push({
      comboId: "gift_combo_1",
      optionLabelEs: "Opción 1 · Combo ganador (2 detalles)",
      titleEs: "Combo Café Minimalista en Casaideas",
      whyItFitsEs: "Compras ambos en una sola tienda y armas un regalo súper pensado para café y lectura.",
      items: [p0, p1],
      totalPriceMinor: sum,
      budgetTargetMinor: targetMinor,
      remainingBudgetMinor: targetMinor - sum,
      withinBudget: true
    });
  }
  const p2 = giftCatalog[2];
  const p3 = giftCatalog[3];
  if (p2 && p3 && p2.priceMinor + p3.priceMinor <= targetMinor) {
    const sum = p2.priceMinor + p3.priceMinor;
    combos.push({
      comboId: "gift_combo_2",
      optionLabelEs: "Opción 2 · Combo lectura y escritorio",
      titleEs: "Lámpara de Lectura + Organizador Acacia",
      whyItFitsEs: "Eleva su rincón de lectura y escritorio aprovechando casi todo tu presupuesto sin pasarte.",
      items: [p2, p3],
      totalPriceMinor: sum,
      budgetTargetMinor: targetMinor,
      remainingBudgetMinor: targetMinor - sum,
      withinBudget: true
    });
  }
  const p4 = giftCatalog[4];
  if (p4 && p4.priceMinor <= targetMinor) {
    combos.push({
      comboId: "gift_combo_3",
      optionLabelEs: "Opción 3 · Regalo protagonista (1 solo ítem)",
      titleEs: `${p4.titleEs} (${p4.merchantDisplayName})`,
      whyItFitsEs: p4.matchReasonEs,
      items: [p4],
      totalPriceMinor: p4.priceMinor,
      budgetTargetMinor: targetMinor,
      remainingBudgetMinor: targetMinor - p4.priceMinor,
      withinBudget: true
    });
  }

  const diag = `Con tu tope exacto de ${formatMoneyMinor(targetMinor)}, armé ${combos.length} propuestas cerradas entre Casaideas, Cosmet, Multicenter y Dismac. Todas cumplen tu presupuesto y muestran cuánto te sobra.`;
  return {
    turnId: `trn_off_${Date.now()}`,
    intentKind: "SECRET_SANTA_GIFT",
    cardKind: "LIFESTYLE_CONCIERGE",
    replyTextEs: diag,
    lifestylePlan: {
      mode: "SECRET_SANTA_GIFT",
      city: cityCode,
      headlineEs: `3 ideas de Amigo Secreto hasta ${formatMoneyMinor(targetMinor)}`,
      visualOrProfileDiagnosisEs: diag,
      detectedTagsEs: [`Tope ${formatMoneyMinor(targetMinor)}`, "Café", "Lectura", "Diseño minimalista"],
      storesConsultedEs: ["Casaideas", "Cosmet", "Multicenter", "Dismac"],
      budgetTargetMinor: targetMinor,
      recommendations: giftCatalog,
      giftCombos: combos,
      hasUploadedPhoto: hasPhoto
    },
    activePerks: perks,
    suggestedFollowUps: [
      { labelEs: "Ajustar presupuesto a Bs 180", promptEs: "Tengo que jugar amigo secreto, le gusta el café y el diseño minimalista, tengo 180 bolivianos" },
      { labelEs: "Subir presupuesto a Bs 350", promptEs: "Tengo que jugar amigo secreto, le gusta el café, la música y el diseño minimalista, tengo 350 bolivianos" }
    ]
  };
}

function buildOfflineLocalMarketTurn(
  text: string,
  perks: string[],
  attachmentKind: string,
  cityCode: string,
  hasPhoto: boolean
): AgentTurnResp | null {
  const normalized = text.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");

  // A3: Home Repair Photo Diagnosis (egXservicios + egXTurbo + Multicenter/Ferrotodo/elgenioX)
  const isHomeRepair =
    attachmentKind === "HOME_REPAIR" ||
    normalized.includes("egxservicios") ||
    normalized.includes("egxturbo") ||
    normalized.includes("sifon") ||
    normalized.includes("lavaplatos") ||
    normalized.includes("plomero") ||
    normalized.includes("electricista") ||
    normalized.includes("tablero electrico") ||
    normalized.includes("aire acondicionado") ||
    normalized.includes("error e4") ||
    (normalized.includes("fuga") && (normalized.includes("agua") || normalized.includes("gotea") || normalized.includes("repuesto")));

  if (isHomeRepair) {
    const plan: HomeRepairDiagnosisPlanUi = {
      category: "PLOMERIA",
      city: cityCode,
      headlineEs: "Foto-Diagnóstico Plomería: Repuesto + Técnico egXservicios",
      visualDiagnosisEs:
        "Analicé tu foto (goteo activo en la rosca superior del sifón PVC blanco bajo el lavaplatos). Identifiqué los repuestos exactos con factura SIAT 13%, envío egXTurbo (Bs 12,00) y plomero verificado egXservicios (Bs 110,00).",
      severityBadgeEs: "Atención recomendada hoy",
      safetyTipEs:
        "Cierra la llave de paso debajo del lavaplatos y coloca un balde o paño seco mientras llega el repuesto y el plomero.",
      parts: [
        {
          partId: "rep-plom-sifon",
          merchantId: "multicenter",
          merchantDisplayName: "Multicenter",
          titleEs: "Kit Sifón Extensible PVC 1½\" con Empaques de Goma Anti-Fuga",
          specBadgeEs: "Rosca universal lavaplatos · Anti-olor",
          unitPriceMinor: 3_800,
          defaultQty: 1,
          essential: true,
          officialSearchUrl: "https://www.multicenter.com/sifon-pvc-lavaplatos?_q=Sifon%20PVC%20Lavaplatos&map=ft"
        },
        {
          partId: "rep-plom-teflon",
          merchantId: "multicenter",
          merchantDisplayName: "Multicenter",
          titleEs: "Cinta Teflón Alta Densidad 19 mm x 15 m",
          specBadgeEs: "Sellado hermético de roscas",
          unitPriceMinor: 850,
          defaultQty: 1,
          essential: true,
          officialSearchUrl: "https://www.multicenter.com/cinta-teflon?_q=Cinta%20Teflon&map=ft"
        },
        {
          partId: "rep-plom-silicona",
          merchantId: "ferrotodo",
          merchantDisplayName: "Ferrotodo",
          titleEs: "Sellador Silicona Neutra Antihongos Cocina y Baño 280 ml",
          specBadgeEs: "Opcional para sellado de bacha",
          unitPriceMinor: 2_400,
          defaultQty: 1,
          essential: false,
          officialSearchUrl: "https://www.ferrotodo.com/tienda/?s=Silicona+Antihongos"
        }
      ],
      egxTurboDeliveryFeeMinor: 1_200,
      standardStoreDeliveryFeeMinor: 2_500,
      technician: {
        serviceId: "egx-srv-plom-01",
        specialtyTitleEs: "Plomero Domiciliario Verificado · egXservicios",
        scopeIncludedEs:
          "Desmontaje del sifón dañado, limpieza de válvula, instalación del sifón nuevo con empaques + teflón y prueba de estanqueidad.",
        flatLaborFeeMinor: 11_000,
        arrivalEtaEs: `Hoy en 60–90 min (${cityCode})`,
        warrantyBadgeEs: "Garantía 30 días egXservicios · Tarifa cerrada",
        informalMarketReferenceMinor: 17_500,
        estimatedSavingVsInformalMinor: 6_500,
        verifiedQrTitular: "DATEC CORP - EGXSERVICIOS",
        verifiedSimpleQrPayload: "SIMPLEQR|EGX-PLOM-2026|16850|DATEC_CORP_EGXSERVICIOS"
      },
      partsSubtotalMinor: 4_650,
      partsSiat13CreditMinor: 605,
      completeSolutionTotalMinor: 16_850,
      hasUploadedPhoto: hasPhoto,
      engineUsed: "offline-preview"
    };
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "HOME_REPAIR_DIAGNOSIS",
      cardKind: "HOME_REPAIR_DIAGNOSIS",
      replyTextEs: plan.visualDiagnosisEs,
      homeRepairPlan: plan,
      activePerks: perks,
      suggestedFollowUps: [
        { labelEs: "Probar diagnóstico eléctrico (térmico)", promptEs: "Se saltó el térmico del tablero eléctrico, cotiza repuesto y electricista egXservicios" },
        { labelEs: "Probar Delivery Directo 0% comisión", promptEs: "Quiero pedir pollo a la brasa familiar por WhatsApp directo 0% comisión vs PedidosYa" }
      ]
    };
  }

  // C2: Office Pension Group Order (1 Solo Pedido + 1 Solo QR)
  const isOfficePension =
    normalized.includes("pension de oficina") ||
    normalized.includes("pension para la oficina") ||
    normalized.includes("almuerzo de oficina") ||
    normalized.includes("almuerzo oficina") ||
    normalized.includes("almuerzo para la oficina") ||
    normalized.includes("almuerzos ejecutivos") ||
    (normalized.includes("pension") && (normalized.includes("oficina") || normalized.includes("companer") || normalized.includes("solo qr")));

  if (isOfficePension) {
    const soups = ["Sopa de maní", "Locro carretero de gallina", "Crema de zapallo", "Sin sopa · Jugo doble"];
    const mains = ["Majadito batido con huevo y plátano", "Picante de pollo", "Pechuga grillé + ensalada quinua (Dieta)", "Milanesa napolitana con puré"];
    const diners = [
      { dinerId: "dn_1", dinerNameEs: "Alejandro", dinerInitials: "AL", soupEs: soups[0]!, mainEs: mains[0]!, drinkEs: "Refresco natural (incluido)", priceMinor: 2_800 },
      { dinerId: "dn_2", dinerNameEs: "Camila", dinerInitials: "CA", soupEs: soups[0]!, mainEs: mains[1]!, drinkEs: "Refresco natural (incluido)", priceMinor: 2_800 },
      { dinerId: "dn_3", dinerNameEs: "Rodrigo", dinerInitials: "RO", soupEs: soups[1]!, mainEs: mains[0]!, drinkEs: "Refresco natural (incluido)", priceMinor: 2_800 },
      { dinerId: "dn_4", dinerNameEs: "Valeria", dinerInitials: "VA", soupEs: soups[3]!, mainEs: mains[0]!, drinkEs: "Refresco natural (incluido)", priceMinor: 2_800 },
      { dinerId: "dn_5", dinerNameEs: "Diego", dinerInitials: "DI", soupEs: soups[0]!, mainEs: mains[2]!, drinkEs: "Refresco natural (incluido)", priceMinor: 3_200 },
      { dinerId: "dn_6", dinerNameEs: "Sofía", dinerInitials: "SO", soupEs: soups[1]!, mainEs: mains[1]!, drinkEs: "Refresco natural (incluido)", priceMinor: 2_800 }
    ];
    const total = diners.reduce((a, d) => a + d.priceMinor, 0);
    const plan: OfficePensionGroupOrderUi = {
      orderId: `pen_off_${Date.now()}`,
      city: cityCode,
      pensionDisplayName: "Pensión Ejecutiva Casa Camba Express",
      verifiedWhatsappDisplay: "+591 773-62910 · WhatsApp Oficial Verificado",
      expectedLegalTitular: "CASA CAMBA EXPRESS SRL",
      merchantNit: "1028661029",
      soupOptionsEs: soups,
      mainOptionsEs: mains,
      diners,
      kitchenSummary: [
        { categoryEs: "Sopas", itemTitleEs: "Sopa de maní", totalQuantity: 3 },
        { categoryEs: "Sopas", itemTitleEs: "Locro carretero de gallina", totalQuantity: 2 },
        { categoryEs: "Segundos", itemTitleEs: "Majadito batido con huevo y plátano", totalQuantity: 3 },
        { categoryEs: "Segundos", itemTitleEs: "Picante de pollo", totalQuantity: 2 },
        { categoryEs: "Segundos", itemTitleEs: "Pechuga grillé + ensalada quinua (Dieta)", totalQuantity: 1 }
      ],
      foodSubtotalMinor: total,
      deliveryFeeMinor: 0,
      freeDeliveryUnlocked: true,
      deliverySavingMinor: 1_200,
      totalOrderMinor: total,
      siat13CreditMinor: Math.round((total * 13) / 100),
      baseShareMinor: Math.floor(total / diners.length),
      organizerShareMinor: total - Math.floor(total / diners.length) * (diners.length - 1),
      officialSimpleQrPayload: `SIMPLEQR|PENSION-${cityCode}-2026|${total}|CASA_CAMBA_EXPRESS_SRL`,
      zeroCustodyNoticeEs: "Vaquita sin custodia ASFI (Ley 393 · Bs 0,00 retenidos por Zensy): cada compañero transfiere al organizador y se paga 1 solo QR al restaurante.",
      headlineEs: `Almuerzo de Oficina (6 platos · Pensión Ejecutiva Casa Camba Express) — 1 Solo Pedido y 1 Solo QR de ${formatMoneyMinor(total)}`
    };
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "OFFICE_PENSION_ORDER",
      cardKind: "OFFICE_PENSION_ORDER",
      replyTextEs: `Consolidé el almuerzo de oficina (${diners.length} platos) en ${plan.pensionDisplayName}: total ${formatMoneyMinor(total)} con envío GRATIS (>= 5 platos) y 1 solo QR oficial.`,
      officePensionOrder: plan,
      activePerks: perks,
      suggestedFollowUps: [
        { labelEs: "Probar Delivery Directo 0% comisión", promptEs: "Quiero pedir pollo a la brasa familiar por WhatsApp directo 0% comisión vs PedidosYa" }
      ]
    };
  }

  // C1: Direct Merchant WhatsApp 0% Commission + Moto Propia / Yango Delivery + Escudo Anti-Quishing
  const isDirectMerchant =
    normalized.includes("whatsapp directo") ||
    normalized.includes("numero propio") ||
    normalized.includes("0% comision") ||
    normalized.includes("sin comision") ||
    normalized.includes("sin recargo") ||
    normalized.includes("moto propia") ||
    (normalized.includes("pollo a la brasa") && (normalized.includes("whatsapp") || normalized.includes("directo") || normalized.includes("yango")));

  if (isDirectMerchant) {
    const plan: DirectMerchantOrderPlanUi = {
      merchantId: "wa-polleria-scz",
      city: cityCode,
      merchantDisplayName: "Pollería & Brasa El Solar Cruceño",
      categoryBadgeEs: "Pollería · WhatsApp Directo 0% Comisión",
      verifiedWhatsappDisplay: "+591 773-48210 · Cuenta Empresa Verificada",
      expectedLegalTitular: "GASTRONOMICA EL SOLAR SRL",
      merchantNit: "1029445022",
      items: [
        { itemId: "pol-combo-fam", titleEs: "Combo Familiar 1 Pollo Entero a la Brasa + Papas + Arroz", descriptionEs: "8 presas con llajua y mayonesa casera", quantity: 1, directUnitPriceMinor: 9_600, appInflatedUnitPriceMinor: 11_800 },
        { itemId: "pol-medio-broaster", titleEs: "Medio Pollo Broaster Crocante con Papas Fritas", descriptionEs: "Para completar mesa de 4 personas", quantity: 1, directUnitPriceMinor: 4_800, appInflatedUnitPriceMinor: 5_900 },
        { itemId: "pol-soda-2l", titleEs: "Coca-Cola 2 L Helada", descriptionEs: "Precio real de mostrador", quantity: 1, directUnitPriceMinor: 1_600, appInflatedUnitPriceMinor: 2_100 }
      ],
      channels: [
        { channelId: "WHATSAPP_MOTO_PROPIA", labelEs: "WhatsApp Directo + Moto Propia del Local", subtitleEs: "0% comisión · Motorizado propio", foodSubtotalMinor: 16_000, deliveryFeeMinor: 1_000, serviceFeeMinor: 0, totalMinor: 17_000, savingVsAppMinor: 4_550, winner: false },
        { channelId: "DIRECTO_YANGO_MOTO", labelEs: "Mostrador Directo + Moto Yango Delivery", subtitleEs: "0% comisión app + moto Yango Delivery", foodSubtotalMinor: 16_000, deliveryFeeMinor: 900, serviceFeeMinor: 0, totalMinor: 16_900, savingVsAppMinor: 4_650, winner: true },
        { channelId: "APP_TRADICIONAL", labelEs: "App de Delivery Tradicional (PedidosYa)", subtitleEs: "Menú inflado +22% + envío + tarifa servicio", foodSubtotalMinor: 19_800, deliveryFeeMinor: 1_300, serviceFeeMinor: 450, totalMinor: 21_550, savingVsAppMinor: 0, winner: false }
      ],
      recommendedChannelId: "DIRECTO_YANGO_MOTO",
      netSavingVsAppMinor: 4_650,
      siat13CreditMinor: 2_080,
      defaultBuyerNit: "4589120015",
      defaultBuyerName: "FAMILIA URQUIZO",
      officialSimpleQrPayload: "SIMPLEQR|DIR-WA-SCZ-2026|16900|GASTRONOMICA_EL_SOLAR_SRL",
      impostorSimpleQrPayload: "SIMPLEQR|WA-FAKE-99|18400|JUAN_PEREZ_CUENTA_PERSONAL",
      headlineEs: "Pollería & Brasa El Solar Cruceño — Mostrador Directo + Moto Yango ahorra Bs 46,50 vs App",
      transparencyNoteEs:
        "Al pedir por WhatsApp oficial verificado con titular 'GASTRONOMICA EL SOLAR SRL' evitas el +22% de recargo de apps, mantienes tu factura SIAT 13% y el Escudo Anti-Quishing valida el QR antes de transferir."
    };
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "DIRECT_MERCHANT_ORDER",
      cardKind: "DIRECT_MERCHANT_ORDER",
      replyTextEs: plan.transparencyNoteEs,
      directMerchantOrder: plan,
      activePerks: perks,
      suggestedFollowUps: [
        { labelEs: "Armar Almuerzo de Oficina (1 solo QR)", promptEs: "Armemos el pedido de almuerzo de pensión para la oficina, somos 6 compañeros con 1 solo pedido y 1 solo QR" }
      ]
    };
  }

  // C3: Beverage, Licorería & Supermarket Delivery by Zone (PedidosYa Market vs. Yango vs. Nearest Branch)
  const isBeverageZoneDelivery =
    normalized.includes("pedidosya market") ||
    normalized.includes("pedidos ya market") ||
    normalized.includes("market-drinks") ||
    normalized.includes("licoreria") ||
    normalized.includes("bebidas por delivery") ||
    normalized.includes("delivery de bebidas") ||
    ((normalized.includes("singani") || normalized.includes("fernet") || normalized.includes("cerveza") || normalized.includes("bebidas")) &&
      (normalized.includes("delivery") || normalized.includes("urubo") || normalized.includes("pedidosya") || normalized.includes("yango")));

  if (isBeverageZoneDelivery) {
    const isNight = normalized.includes("noche") || normalized.includes("madrugada") || normalized.includes("11:30") || normalized.includes("22:30");
    const zoneId = normalized.includes("urubo") ? "URUBO_COLINAS" : "EQUIPETROL_NORTE";
    const plan: BeverageDeliveryPlanUi = {
      planId: `bev_off_${Date.now()}`,
      city: cityCode,
      presetKind: "PREVIA_SINGANI_FERNET",
      selectedZoneId: zoneId,
      zones: [
        {
          zoneId: "EQUIPETROL_NORTE",
          zoneNameEs: "Equipetrol · Sirari · Av. Beni",
          areaBadgeEs: "2do–4to Anillo",
          nearestSuperMerchantId: "hipermaxi",
          nearestSuperBranchEs: "Hipermaxi Equipetrol / Las Brisas",
          superDistanceKmLabelEs: "0,9 km",
          yangoMotoFromSuperFeeMinor: 900,
          yangoAutoFromSuperFeeMinor: 1_500,
          zonalDirectStoreNameEs: "Bodega & Bebidas Equipetrol Norte SRL",
          zonalDirectWhatsappDisplay: "+591 773-84120 · Verificada 24h",
          zonalDirectLegalTitular: "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
          zonalDirectNit: "1028814027",
          zonalDirectDistanceKmLabelEs: "1,1 km",
          zonalMotoPropiaFeeMinor: 800,
          zonalFreeDeliveryThresholdMinor: 22_000,
          pyaMarketDarkStoreLabelEs: "PedidosYa Market-Drinks Zona Norte",
          pyaMarketDistanceKmLabelEs: "1,8 km",
          pyaMarketInPolygon: true,
          pyaMarketDeliveryFeeMinor: 1_400,
          pyaMarketServiceFeeMinor: 550,
          pyaMarketLocationPenaltyEs: "Cobertura rápida en anillo céntrico, pero con +18% promedio en catálogo + tarifa de servicio.",
          appLicoreriaExamplesEs: "Wow Drinks / Delicor / Licor House en App",
          appLicoreriaDistanceKmLabelEs: "2,6 km",
          appLicoreriaDeliveryFeeMinor: 1_600,
          appLicoreriaServiceFeeMinor: 650
        },
        {
          zoneId: "URUBO_COLINAS",
          zoneNameEs: "Urubó · Colinas del Urubó",
          areaBadgeEs: "Cruce Puente Foianini",
          nearestSuperMerchantId: "hipermaxi",
          nearestSuperBranchEs: "Hipermaxi Urubó Plaza",
          superDistanceKmLabelEs: "1,6 km",
          yangoMotoFromSuperFeeMinor: 1_200,
          yangoAutoFromSuperFeeMinor: 1_900,
          zonalDirectStoreNameEs: "Urubó Drinks & Bodega Directa SRL",
          zonalDirectWhatsappDisplay: "+591 763-91240 · Verificada 24h",
          zonalDirectLegalTitular: "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L.",
          zonalDirectNit: "1028814027",
          zonalDirectDistanceKmLabelEs: "1,4 km",
          zonalMotoPropiaFeeMinor: 1_000,
          zonalFreeDeliveryThresholdMinor: 25_000,
          pyaMarketDarkStoreLabelEs: "PedidosYa Market-Drinks (Fuera de polígono óptimo)",
          pyaMarketDistanceKmLabelEs: "7,4 km",
          pyaMarketInPolygon: false,
          pyaMarketDeliveryFeeMinor: 2_600,
          pyaMarketServiceFeeMinor: 850,
          pyaMarketLocationPenaltyEs: "Penalización fuerte por cruce de puente y radio extendido (7,4 km) en apps, cuando Hipermaxi Urubó está a 1,6 km.",
          appLicoreriaExamplesEs: "Wow Drinks / Delicor (despacho desde ciudad)",
          appLicoreriaDistanceKmLabelEs: "8,1 km",
          appLicoreriaDeliveryFeeMinor: 2_800,
          appLicoreriaServiceFeeMinor: 900
        }
      ],
      isLateNightAfter2230: isNight,
      serveColdNow: true,
      containsAlcohol: true,
      totalWeightKgFormatted: "13,9 kg",
      items: [
        { itemId: "bev-singani-cr", titleEs: "Singani Casa Real Etiqueta Negra 750 ml", presentationLabelEs: "Botella 750 ml", volumeMlPerUnit: 750, weightGramsPerUnit: 1300, quantity: 1, isAlcoholic: true, superShelfUnitMinor: 7_400, zonalDirectUnitMinor: 7_800, pedidosYaMarketUnitMinor: 8_950, appAggregatorLicoreriaUnitMinor: 9_600 },
        { itemId: "bev-fernet-750", titleEs: "Fernet Branca 750 ml", presentationLabelEs: "Botella 750 ml", volumeMlPerUnit: 750, weightGramsPerUnit: 1350, quantity: 1, isAlcoholic: true, superShelfUnitMinor: 8_900, zonalDirectUnitMinor: 9_400, pedidosYaMarketUnitMinor: 10_800, appAggregatorLicoreriaUnitMinor: 11_600 },
        { itemId: "bev-coca-2l", titleEs: "Coca-Cola Sabor Original 2 L", presentationLabelEs: "Botella 2 L", volumeMlPerUnit: 2000, weightGramsPerUnit: 2100, quantity: 2, isAlcoholic: false, superShelfUnitMinor: 1_350, zonalDirectUnitMinor: 1_450, pedidosYaMarketUnitMinor: 1_750, appAggregatorLicoreriaUnitMinor: 1_950 },
        { itemId: "bev-sprite-2l", titleEs: "Sprite / Ginger Ale 2 L", presentationLabelEs: "Botella 2 L", volumeMlPerUnit: 2000, weightGramsPerUnit: 2100, quantity: 1, isAlcoholic: false, superShelfUnitMinor: 1_300, zonalDirectUnitMinor: 1_400, pedidosYaMarketUnitMinor: 1_650, appAggregatorLicoreriaUnitMinor: 1_850 },
        { itemId: "bev-hielo-5k", titleEs: "Bolsa de Hielo Cristalino 5 kg", presentationLabelEs: "Bolsa 5 kg", volumeMlPerUnit: 0, weightGramsPerUnit: 5000, quantity: 1, isAlcoholic: false, isIceOrComplement: true, superShelfUnitMinor: 1_000, zonalDirectUnitMinor: 1_100, pedidosYaMarketUnitMinor: 1_500, appAggregatorLicoreriaUnitMinor: 1_700 }
      ],
      channels: [],
      recommendedChannelId: isNight ? "LICORERIA_ZONA_DIRECTA" : "SUPER_CERCANO_YANGO",
      netSavingVsWorstAppMinor: 8_450,
      recommendedMerchantId: isNight ? "licoreria_zona_directa" : "hipermaxi",
      recommendedLegalTitular: isNight ? "DISTRIBUIDORA ZONAL BEBIDAS VERIFICADA S.R.L." : "HIPERMAXI S.A.",
      recommendedNit: isNight ? "1028814027" : "1028353021",
      officialSimpleQrPayload: "SIMPLEQR|BEB-ZONA-SCZ-2026|22800|HIPERMAXI_SA",
      impostorSimpleQrPayload: "SIMPLEQR|LIC-FAKE-24H|24000|CARLOS_MAMANI_CUENTA_PERSONAL",
      law259ComplianceNoticeEs: "Venta responsable Ley N° 259 · Prohibida la venta de bebidas alcohólicas a menores de 18 años · Entrega con verificación de edad, registro SENASAG y factura SIAT.",
      locationInsightEs: "Comparamos tu ubicación real frente a dark-stores de PedidosYa Market, licorerías en app, tu sucursal de supermercado más cercana con Yango Courier y la distribuidora zonal 24h.",
      headlineEs: "Bebidas por Zona — Comparativa PedidosYa Market vs. Yango vs. Sucursal Cercana"
    };
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "BEVERAGE_DELIVERY_OPTIMIZER",
      cardKind: "BEVERAGE_DELIVERY_OPTIMIZER",
      replyTextEs: plan.locationInsightEs,
      beverageDeliveryPlan: plan,
      activePerks: perks,
      suggestedFollowUps: [
        { labelEs: "Simular ubicación en Urubó", promptEs: "Cámbiame la zona a Urubó para comparar PedidosYa Market vs Hipermaxi Urubó + Yango" },
        { labelEs: "Simular horario nocturno (> 22:30)", promptEs: "Necesito pedir bebidas por delivery de noche después de las 11 pm" }
      ]
    };
  }

  return null;
}

function buildOfflineTurn(
  text: string,
  perks: string[],
  attachmentKind: string,
  attachmentPayload: string,
  cityCode: string = "SCZ",
  hasPhoto: boolean = false
): AgentTurnResp {
  const low = text.toLowerCase();
  const normalized = low.normalize("NFD").replace(/[\u0300-\u036f]/g, "");
  if (
    normalized.includes("poema") ||
    normalized.includes("chiste") ||
    normalized.includes("codigo en python") ||
    normalized.includes("que antibiotico")
  ) {
    const isRx = normalized.includes("antibiotico");
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "OUT_OF_SCOPE_REDIRECT",
      cardKind: "SCOPE_GUIDANCE",
      replyTextEs: isRx
        ? "Por tu seguridad clínica (SB-16), no puedo recetar antibióticos ni diagnosticar; consulta a un médico. Sí puedo cotizar productos OTC y cuidado personal en Farmacorp y Farmacias Chávez."
        : "Soy tu Copiloto Zensy de Economía, Cocina y Compras del Hogar en Bolivia. Ese tema queda fuera de mi alcance, pero puedo armarte un menú semanal con presupuesto, comparar 5 supermercados o revisar tus QRs y Form. 110.",
      scopeGuidanceCapabilitiesEs: [
        "Menús semanales familiares ajustados a tu presupuesto (5 Súpers + mercado zonal + PedidosYa / Yango)",
        "Comparativa en vivo en Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market, Farmacorp y Chávez",
        "Perfumes parecidos, sillas para tu sala y regalos de Amigo Secreto en Casaideas, Cosmet, Multicenter y Dismac",
        "Escudo Anti-Quishing QR, crédito 13% SIAT Form. 110 y control del dinero del hogar"
      ],
      activePerks: perks,
      suggestedFollowUps: [
        { labelEs: "Menú semanal 4 pers. (Bs 1.500)", promptEs: "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos" },
        { labelEs: "Ideas de Amigo Secreto (Bs 250)", promptEs: "Tengo que jugar amigo secreto, le gusta el café, leer y diseño minimalista, tengo 250 bolivianos" }
      ]
    };
  }
  if (attachmentKind !== "WHATSAPP_QR" && attachmentKind !== "SIAT_XML") {
    const localMarketOffline = buildOfflineLocalMarketTurn(text, perks, attachmentKind, cityCode, hasPhoto);
    if (localMarketOffline) return localMarketOffline;
    const lifestyleOffline = buildOfflineLifestyleTurn(text, perks, cityCode, hasPhoto);
    if (lifestyleOffline) return lifestyleOffline;
  }
  const wants100Super =
    normalized.includes("100% supermercado") ||
    normalized.includes("100% a supermercado") ||
    normalized.includes("sin feria") ||
    normalized.includes("sin mercado");
  const wantsNoDelivery =
    normalized.includes("sin delivery") ||
    normalized.includes("quita las cenas de delivery") ||
    normalized.includes("100% cenas") ||
    normalized.includes("sin pedidosya") ||
    normalized.includes("sin yango");
  const wantsDeliveryDinners =
    !wantsNoDelivery &&
    (normalized.includes("pedidosya") ||
      normalized.includes("pedidos ya") ||
      normalized.includes("yango") ||
      normalized.includes("cenas delivery") ||
      normalized.includes("cenas por delivery") ||
      normalized.includes("sin cocinar"));
  const customFeriaMatch = normalized.match(/(?:sobre\s+(?:de\s+)?(?:mercado|feria)|feria|mercado)\s+(?:a|de)\s*(?:bs\.?\s*)?(\d{2,4})/);
  const customFeriaMinor = customFeriaMatch?.[1] ? Math.min(500_000, Math.max(5_000, Number(customFeriaMatch[1]) * 100)) : null;

  const isMealQuery =
    wants100Super ||
    wantsDeliveryDinners ||
    wantsNoDelivery ||
    customFeriaMinor !== null ||
    normalized.includes("menu") ||
    normalized.includes("cocin") ||
    normalized.includes("receta") ||
    normalized.includes("lonchera") ||
    normalized.includes("almuerzo") ||
    normalized.includes("frescos de mercado") ||
    (normalized.includes("familia") && normalized.includes("semana") && !normalized.includes("hipervale"));
  if (isMealQuery) {
    const mkt = OFFLINE_CITY_MARKETS[cityCode] ?? {
      short: "Mercado Abasto",
      full: "Mercado Abasto / Barrio Lindo · Mutualista (SCZ)",
      pct: 24
    };
    const budgetMinor = 150_000;
    const deliveryNights = wantsDeliveryDinners ? 2 : 0;
    const perNightFood = 10_400;
    const deliveryQuotes =
      cityCode === "SCZ"
        ? [
            { platformName: "PatioService", foodSubtotalMinor: perNightFood, deliveryFeeMinor: 1_100, serviceFeeMinor: 0, totalDeliveredMinor: perNightFood + 1_100, winner: true, noteEs: "Cobertura local Santa Cruz sin cargo por servicio." },
            { platformName: "Yango Delivery", foodSubtotalMinor: perNightFood, deliveryFeeMinor: 950, serviceFeeMinor: 200, totalDeliveredMinor: perNightFood + 1_150, winner: false, noteEs: "Tarifa logística urbana eje troncal." },
            { platformName: "Yummy (absorbió Yaigo abr-2026)", foodSubtotalMinor: perNightFood, deliveryFeeMinor: 1_000, serviceFeeMinor: 250, totalDeliveredMinor: perNightFood + 1_250, winner: false, noteEs: "Operación unificada Yummy Bolivia." },
            { platformName: "PedidosYa", foodSubtotalMinor: perNightFood, deliveryFeeMinor: 1_200, serviceFeeMinor: 350, totalDeliveredMinor: perNightFood + 1_550, winner: false, noteEs: "Cobertura activa verificada en SCZ." }
          ]
        : [
            { platformName: "Yango Delivery", foodSubtotalMinor: perNightFood, deliveryFeeMinor: 950, serviceFeeMinor: 200, totalDeliveredMinor: perNightFood + 1_150, winner: true, noteEs: "Tarifa logística urbana eje troncal." },
            { platformName: "Yummy (absorbió Yaigo abr-2026)", foodSubtotalMinor: perNightFood, deliveryFeeMinor: 1_000, serviceFeeMinor: 250, totalDeliveredMinor: perNightFood + 1_250, winner: false, noteEs: "Operación unificada Yummy Bolivia." },
            { platformName: "PedidosYa", foodSubtotalMinor: perNightFood, deliveryFeeMinor: 1_200, serviceFeeMinor: 350, totalDeliveredMinor: perNightFood + 1_550, winner: false, noteEs: `Cobertura activa verificada en ${cityCode}.` }
          ];
    const winDeliv = deliveryQuotes[0]!;
    const deliveryTotalMinor = deliveryNights > 0 ? winDeliv.totalDeliveredMinor * deliveryNights : 0;
    const feriaMinor = wants100Super ? 0 : customFeriaMinor ?? 30_000;
    const superMinor = wants100Super
      ? wantsDeliveryDinners
        ? 92_400
        : 108_200
      : wantsDeliveryDinners
        ? 84_500
        : 95_600;
    const combinedMinor = superMinor + feriaMinor + deliveryTotalMinor;
    const marginMinor = budgetMinor - combinedMinor;
    const siat13 = Math.round((superMinor * 13) / 100);
    const superEqFeria = feriaMinor > 0 ? Math.round((feriaMinor * 100) / (100 - mkt.pct) / 100) * 100 : 0;
    const savingFeria = Math.max(0, superEqFeria - feriaMinor);
    const baseDays = [
      { dayIndex: 1, dayLabelEs: "Día 1 · Lunes", breakfastEs: "Avena con leche PIL y tostadas", lunchEs: "Sopa de maní + Picante de pollo con arroz y papa", dinnerEs: "Sándwich caliente de queso criollo con té" },
      { dayIndex: 2, dayLabelEs: "Día 2 · Martes", breakfastEs: "Huevos revueltos con pan y café", lunchEs: "Majadito batido de res con huevo frito y plátano", dinnerEs: "Ensalada tibia de atún con arroz" },
      { dayIndex: 3, dayLabelEs: "Día 3 · Miércoles", breakfastEs: "Yogur PIL con avena y fruta", lunchEs: "Milanesa de pollo con arroz con queso y ensalada", dinnerEs: "Sopa ligera de fideo con verduras" },
      { dayIndex: 4, dayLabelEs: "Día 4 · Jueves", breakfastEs: "Café con leche, pan fresco y queso", lunchEs: "Tallarín casero con salsa de carne molida", dinnerEs: "Tortilla de verduras y huevo" },
      { dayIndex: 5, dayLabelEs: "Día 5 · Viernes", breakfastEs: "Leche con tostadas y mantequilla", lunchEs: "Guiso de lentejas con pulpa de res y arroz", dinnerEs: deliveryNights > 0 ? `🛵 Viernes noche · Combo Familiar Pollo Broaster (${winDeliv.platformName}) · ${formatMoneyMinor(winDeliv.totalDeliveredMinor)}` : "Emparedados de pollo desmenuzado" },
      { dayIndex: 6, dayLabelEs: "Día 6 · Sábado", breakfastEs: "Omelette de queso y café", lunchEs: "Pollo al horno con papas doradas y ensalada", dinnerEs: deliveryNights > 1 ? `🛵 Sábado noche · Pizza Familiar + Empanadas (${winDeliv.platformName}) · ${formatMoneyMinor(winDeliv.totalDeliveredMinor)}` : "Pasta rápida al atún con queso" },
      { dayIndex: 7, dayLabelEs: "Día 7 · Domingo", breakfastEs: "Desayuno familiar: café, huevos y pan", lunchEs: "Asado familiar con chorizo, arroz con queso y ensalada", dinnerEs: "Caldo reconfortante de pollo y verduras" }
    ];
    return {
      turnId: `trn_off_${Date.now()}`,
      intentKind: "HOUSEHOLD_MEAL_PLAN",
      cardKind: "MEAL_BUDGET_PLAN",
      replyTextEs: wants100Super
        ? `¡Listo! Pasé tu menú familiar de 7 días (4 personas) a modo 100% Supermercado (Hipermaxi): ${formatMoneyMinor(combinedMinor)} total (te sobran ${formatMoneyMinor(marginMinor)} de tus Bs 1.500,00 · crédito SIAT 13%: ${formatMoneyMinor(siat13)}).`
        : `¡Listo! Armé tu menú boliviano de 7 días para 4 personas. Súper (Hipermaxi): ${formatMoneyMinor(superMinor)} + ${mkt.short}: ${formatMoneyMinor(feriaMinor)}${deliveryNights > 0 ? ` + ${deliveryNights} cenas Delivery (${winDeliv.platformName} vs PedidosYa): ${formatMoneyMinor(deliveryTotalMinor)}` : ""} = ${formatMoneyMinor(combinedMinor)} total. Te sobran ${formatMoneyMinor(marginMinor)} debajo de tu tope de Bs 1.500,00.`,
      activePerks: perks,
      modelEngineUsed: "deterministic-bolivian-meal-copilot",
      mealPlan: {
        planTitleEs: deliveryNights > 0
          ? `Menú familiar boliviano (7 días · 4 personas) + ${deliveryNights} cenas ${winDeliv.platformName}`
          : "Menú familiar boliviano (7 días · 4 personas)",
        daysCount: 7,
        peopleCount: 4,
        budgetTargetMinor: budgetMinor,
        supermarketEffectiveMinor: superMinor,
        supermarketSiat13CreditMinor: siat13,
        freshMarketEnvelope: wants100Super
          ? {
              enabled: false,
              envelopeTitleEs: "Modo 100% Supermercado (sin sobre de mercado/feria)",
              suggestedPaymentModeEs: "Todo cotizado con factura SIAT 13% en supermercados",
              reservedMinor: 0,
              items: [],
              guidanceEs: `Incluimos la canasta fresca directamente en tu carrito de supermercado para hacer un solo pedido con factura (sin ir a ${mkt.short}).`,
              marketNameEs: mkt.full,
              priceSourceBadgeEs: "100% Supermercado con factura SIAT 13%"
            }
          : {
              enabled: true,
              envelopeTitleEs: `Sobre Frescos · ${mkt.short} (${formatMoneyMinor(feriaMinor)})`,
              suggestedPaymentModeEs: `Reserva QR $imple o efectivo en ${mkt.short} (0% custodia Zensy · sin factura SIAT)`,
              reservedMinor: feriaMinor,
              items: [
                { nameEs: "Papa harinosa y yuca", quantityLabelEs: "4 kg aprox.", estimatedMinor: Math.round((feriaMinor * 13) / 100) },
                { nameEs: "Tomate y cebolla fresca", quantityLabelEs: "3 kg aprox.", estimatedMinor: Math.round((feriaMinor * 12) / 100) },
                { nameEs: "Zanahoria, locoto y pimentón", quantityLabelEs: "2 kg aprox.", estimatedMinor: Math.round((feriaMinor * 10) / 100) },
                { nameEs: "Verduras de sopa y hojas", quantityLabelEs: "3 atados", estimatedMinor: Math.round((feriaMinor * 12) / 100) },
                { nameEs: "Plátano de freír y frutas de estación", quantityLabelEs: "Surtido semanal", estimatedMinor: Math.round((feriaMinor * 21) / 100) },
                { nameEs: "Maní crudo, ajo y hierbas frescas", quantityLabelEs: "Condimentos", estimatedMinor: Math.round((feriaMinor * 10) / 100) },
                { nameEs: "Pan fresco / marraqueta zonal", quantityLabelEs: "Pan del día", estimatedMinor: Math.round((feriaMinor * 22) / 100) }
              ],
              guidanceEs: `Ahorro estimado de ${formatMoneyMinor(savingFeria)} frente a comprar estas verduras en supermercado (editable con 1 toque).`,
              marketNameEs: mkt.full,
              priceSourceBadgeEs: `Estimado referencial Feria Zonal (-${mkt.pct}% vs. verdulería súper hoy · Base OAP/MDRyT · Editable)`,
              supermarketEquivalentMinor: superEqFeria,
              estimatedFeriaSavingMinor: savingFeria
            },
        deliveryDinnersEnvelope: deliveryNights > 0
          ? {
              enabled: true,
              nightsCount: deliveryNights,
              winningPlatformEs: winDeliv.platformName,
              perNightFoodMinor: perNightFood,
              perNightDeliveredMinor: winDeliv.totalDeliveredMinor,
              reservedTotalMinor: deliveryTotalMinor,
              plannedNightsEs: [
                `Viernes noche · Combo Familiar Pollo Broaster / Brasa (${winDeliv.platformName}) · ${formatMoneyMinor(winDeliv.totalDeliveredMinor)}`,
                `Sábado noche · Pizza Familiar + Empanadas para 4 (${winDeliv.platformName}) · ${formatMoneyMinor(winDeliv.totalDeliveredMinor)}`
              ],
              platformQuotes: deliveryQuotes,
              pickupVsAppSavingTipEs: `Elegimos ${winDeliv.platformName} (${formatMoneyMinor(winDeliv.totalDeliveredMinor)}/noche). Ojo transparencia: los menús en apps suelen tener +15% a +25% de recargo vs. pedir directo por WhatsApp del local o pasar a recoger.`
            }
          : {
              enabled: false,
              nightsCount: 0,
              winningPlatformEs: "",
              perNightFoodMinor: 0,
              perNightDeliveredMinor: 0,
              reservedTotalMinor: 0,
              plannedNightsEs: [],
              platformQuotes: [],
              pickupVsAppSavingTipEs: ""
            },
        combinedHouseholdTotalMinor: combinedMinor,
        remainingBudgetMarginMinor: marginMinor,
        budgetSatisfied: true,
        perPersonPerDayMinor: Math.round(combinedMinor / 28),
        recommendedHipervaleFaceBob: wants100Super ? 1_100 : 950,
        plannerEngineUsed: "deterministic-bolivian-meal-copilot (offline-preview)",
        days: baseDays
      },
      basketPlan: {
        planId: "plan_off_meal_7d",
        recommendedStrategy: "SINGLE_STORE",
        headlineSummaryEs: "Hipermaxi cubre los ingredientes del menú semanal al mejor precio real",
        activePerks: perks,
        parsedIntent: { detectedVerticalRoute: "SUPERMERCADOS" },
        bestSingleStore: {
          merchantId: "hipermaxi",
          merchantDisplayName: "Hipermaxi",
          totalDeliveredMinor: superMinor,
          effectiveTotalAfterPerksMinor: superMinor,
          realNetCostMinor: superMinor - siat13,
          estimatedUsdFormatted: `USD ${(superMinor / 1168).toFixed(2)}`,
          readyCartActionLabelEs: "Usar Hipervale / Ir a Hipermaxi",
          readyCartUrl: "https://www.hipermaxi.com",
          assignedLines: [
            { sku: "HMX-POL-2200", matchedTitle: "Pollo Entero Sofía / IMBA 2.2 kg", unitPriceMinor: 4_850, lineSubtotalMinor: 9_700, aisleLabelEs: "Pasillo 5 · Carnicería", pricePublicOnWeb: true },
            { sku: "HMX-PUL-1KG", matchedTitle: "Pulpa / Bife de Res 1 kg", unitPriceMinor: 5_400, lineSubtotalMinor: 10_800, aisleLabelEs: "Pasillo 5 · Carnicería", pricePublicOnWeb: true },
            { sku: "HMX-HUE-30U", matchedTitle: "Maple de Huevos 30 unid.", unitPriceMinor: 3_200, lineSubtotalMinor: 3_200, aisleLabelEs: "Pasillo 4 · Huevos y Lácteos", pricePublicOnWeb: true },
            { sku: "HMX-ARR-5KG", matchedTitle: "Arroz Grano de Oro Caisy 5 kg", unitPriceMinor: 4_950, lineSubtotalMinor: 4_950, aisleLabelEs: "Pasillo 1 · Despensa", pricePublicOnWeb: true }
          ]
        },
        smartSplit: {
          recommended: false,
          reasonEs: "Conviene concentrar los abarrotes y proteínas en Hipermaxi con un solo envío.",
          combinedTotalDeliveredMinor: superMinor,
          combinedEffectiveTotalMinor: superMinor,
          combinedRealNetCostMinor: superMinor - siat13,
          combinedUsdFormatted: `USD ${(superMinor / 1168).toFixed(2)}`,
          stores: [
            {
              merchantId: "hipermaxi",
              merchantDisplayName: "Hipermaxi",
              vertical: "SUPERMERCADO",
              merchandiseSubtotalMinor: superMinor - 1_400,
              effectiveTotalAfterPerksMinor: superMinor,
              readyCartActionLabelEs: "Usar Hipervale / Ir a Hipermaxi",
              readyCartUrl: "https://www.hipermaxi.com",
              assignedLines: [
                { sku: "HMX-POL-2200", matchedTitle: "Pollo Entero Sofía / IMBA 2.2 kg", unitPriceMinor: 4_850, lineSubtotalMinor: 9_700, aisleLabelEs: "Pasillo 5 · Carnicería", pricePublicOnWeb: true }
              ]
            }
          ]
        },
        storeSummaries: [
          {
            merchantId: "hipermaxi",
            assignedLines: [
              { sku: "HMX-POL-2200", matchedTitle: "Pollo Entero Sofía / IMBA 2.2 kg", unitPriceMinor: 4_850, lineSubtotalMinor: 9_700, aisleLabelEs: "Pasillo 5 · Carnicería", pricePublicOnWeb: true },
              { sku: "HMX-PUL-1KG", matchedTitle: "Pulpa / Bife de Res 1 kg", unitPriceMinor: 5_400, lineSubtotalMinor: 10_800, aisleLabelEs: "Pasillo 5 · Carnicería", pricePublicOnWeb: true }
            ]
          }
        ],
        lines: [
          {
            lineId: "ml_1",
            requestedQuery: "Pollo Entero Sofía 2.2 kg",
            quantity: 2,
            bestMerchantId: "hipermaxi",
            offersByMerchant: [
              { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", sku: "HMX-POL-2200", matchedTitle: "Pollo Entero Sofía / IMBA 2.2 kg", unitPriceMinor: 4_850, lineSubtotalMinor: 9_700, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 22,05/kg", officialProductUrl: "https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=Pollo+Entero+Sofia+2.2+kg" },
              { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", sku: "FID-POL-2200", matchedTitle: "Pollo Entero Sofía 2.2 kg", unitPriceMinor: 5_090, lineSubtotalMinor: 10_180, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 23,14/kg", officialProductUrl: "https://www.fidalga.com/search?q=pollo" },
              { merchantId: "icnorte", merchantDisplayName: "IC Norte", sku: "ICN-POL-2200", matchedTitle: "Pollo Entero Sofía 2.2 kg", unitPriceMinor: 4_950, lineSubtotalMinor: 9_900, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 22,50/kg", officialProductUrl: "https://www.icnorte.com/catalogsearch/result/?q=Pollo+Entero+Sofia" },
              { merchantId: "amarket", merchantDisplayName: "Amarket", sku: "AMK-POL-2200", matchedTitle: "Pollo Entero Sofía 2.2 kg", unitPriceMinor: 5_250, lineSubtotalMinor: 10_500, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 23,86/kg", officialProductUrl: "https://amarket.com.bo/search?q=pollo" },
              { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", sku: "PYAM-POL-2200", matchedTitle: "Pollo Entero Sofía / IMBA 2.2 kg", unitPriceMinor: 5_350, lineSubtotalMinor: 10_700, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 24,32/kg", officialProductUrl: "https://www.pedidosya.com.bo/cadenas/pedidosya-market" }
            ]
          },
          {
            lineId: "ml_2",
            requestedQuery: "Arroz Grano de Oro Caisy 5 kg",
            quantity: 1,
            bestMerchantId: "hipermaxi",
            offersByMerchant: [
              { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", sku: "HMX-ARR-5KG", matchedTitle: "Arroz Grano de Oro Caisy 5 kg", unitPriceMinor: 4_950, lineSubtotalMinor: 4_950, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 9,90/kg", officialProductUrl: "https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=Arroz+Grano+de+Oro+Caisy+5+kg" },
              { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", sku: "FID-ARR-5KG", matchedTitle: "Arroz Grano de Oro Caisy 5 kg", unitPriceMinor: 5_250, lineSubtotalMinor: 5_250, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 10,50/kg", officialProductUrl: "https://www.fidalga.com/search?q=arroz+5kg" },
              { merchantId: "icnorte", merchantDisplayName: "IC Norte", sku: "ICN-ARR-5KG", matchedTitle: "Arroz Grano de Oro Caisy 5 kg", unitPriceMinor: 5_100, lineSubtotalMinor: 5_100, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 10,20/kg", officialProductUrl: "https://www.icnorte.com/catalogsearch/result/?q=Arroz+Caisy+5+kg" },
              { merchantId: "amarket", merchantDisplayName: "Amarket", sku: "AMK-ARR-5KG", matchedTitle: "Arroz Grano de Oro Caisy 5 kg", unitPriceMinor: 5_450, lineSubtotalMinor: 5_450, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 10,90/kg", officialProductUrl: "https://amarket.com.bo/search?q=arroz+5kg" },
              { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", sku: "PYAM-ARR-5KG", matchedTitle: "Arroz Grano de Oro Caisy 5 kg", unitPriceMinor: 5_450, lineSubtotalMinor: 5_450, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 10,90/kg", officialProductUrl: "https://www.pedidosya.com.bo/cadenas/pedidosya-market" }
            ]
          },
          {
            lineId: "ml_3",
            requestedQuery: "Aceite Vegetal Fino 2 L",
            quantity: 1,
            bestMerchantId: "hipermaxi",
            offersByMerchant: [
              { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", sku: "HMX-ACE-2L", matchedTitle: "Aceite Vegetal Fino 2 L", unitPriceMinor: 2_980, lineSubtotalMinor: 2_980, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 14,90/L", officialProductUrl: "https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=Aceite+Vegetal+Fino+2+L" },
              { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", sku: "FID-ACE-2L", matchedTitle: "Aceite Vegetal Fino 2 L", unitPriceMinor: 3_150, lineSubtotalMinor: 3_150, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 15,75/L", officialProductUrl: "https://www.fidalga.com/search?q=aceite+2l" },
              { merchantId: "icnorte", merchantDisplayName: "IC Norte", sku: "ICN-ACE-2L", matchedTitle: "Aceite Vegetal Fino 2 L", unitPriceMinor: 3_080, lineSubtotalMinor: 3_080, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 15,40/L", officialProductUrl: "https://www.icnorte.com/catalogsearch/result/?q=Aceite+Fino+2+L" },
              { merchantId: "amarket", merchantDisplayName: "Amarket", sku: "AMK-ACE-2L", matchedTitle: "Aceite Vegetal Fino 2 L", unitPriceMinor: 3_290, lineSubtotalMinor: 3_290, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 16,45/L", officialProductUrl: "https://amarket.com.bo/search?q=aceite+2l" },
              { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", sku: "PYAM-ACE-2L", matchedTitle: "Aceite Vegetal Fino 2 L", unitPriceMinor: 3_300, lineSubtotalMinor: 3_300, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 16,50/L", officialProductUrl: "https://www.pedidosya.com.bo/cadenas/pedidosya-market" }
            ]
          }
        ]
      },
      suggestedFollowUps: wants100Super
        ? [
            { labelEs: `Separar presupuesto para ${mkt.short}`, promptEs: "Separa un sobre para frescos de mercado y feria en mi menú" },
            { labelEs: "Cubrir compra con Vale Hipermaxi Bs 1100", promptEs: "Exprimir mi Hipervale de Bs 1100" }
          ]
        : [
            { labelEs: "Comprar todo en el supermercado (sin ir al mercado)", promptEs: "Pasa todo el menú 100% a supermercado sin mercado/feria" },
            { labelEs: "Incluir viernes y sábado por PedidosYa o Yango", promptEs: "Incluye 2 cenas viernes y sábado por PedidosYa o Yango sin pasarme del presupuesto" }
          ]
    };
  }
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
          requestedQuery: isPatch ? "Coca-Cola 2 L Retornable" : "Coca-Cola Original 2 L",
          quantity: 4,
          bestMerchantId: "hipermaxi",
          offersByMerchant: [
            { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", sku: "HMX-CC-2L", matchedTitle: isPatch ? "Coca-Cola Original 2 L Retornable" : "Coca-Cola Sabor Original 2 L", unitPriceMinor: isPatch ? 1_050 : 1_350, lineSubtotalMinor: isPatch ? 4_200 : 5_400, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: isPatch ? "Bs 5,25/L" : "Bs 6,75/L", officialProductUrl: "https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=Coca-Cola+2+L" },
            { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", sku: "FID-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_450, lineSubtotalMinor: 5_800, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 7,25/L", officialProductUrl: "https://www.fidalga.com/search?q=coca+cola" },
            { merchantId: "icnorte", merchantDisplayName: "IC Norte", sku: "ICN-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_390, lineSubtotalMinor: 5_560, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 6,95/L", officialProductUrl: "https://www.icnorte.com/catalogsearch/result/?q=Coca-Cola+2+L" },
            { merchantId: "amarket", merchantDisplayName: "Amarket", sku: "AMK-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_490, lineSubtotalMinor: 5_960, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 7,45/L", officialProductUrl: "https://amarket.com.bo/search?q=coca+cola" },
            { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", sku: "PYAM-CC-2L", matchedTitle: "Coca-Cola Sabor Original 2 L", unitPriceMinor: 1_500, lineSubtotalMinor: 6_000, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 7,50/L", officialProductUrl: "https://www.pedidosya.com.bo/cadenas/pedidosya-market" }
          ]
        },
        {
          lineId: "ln_2",
          requestedQuery: "Pepsi Black 2 L",
          quantity: isPatch ? 2 : 3,
          bestMerchantId: "hipermaxi",
          offersByMerchant: [
            { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", sku: "HMX-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_100, lineSubtotalMinor: isPatch ? 2_200 : 3_300, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 5,50/L", officialProductUrl: "https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=Pepsi+Black+2+L" },
            { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", sku: "FID-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_190, lineSubtotalMinor: isPatch ? 2_380 : 3_570, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 5,95/L", officialProductUrl: "https://www.fidalga.com/search?q=pepsi+black" },
            { merchantId: "amarket", merchantDisplayName: "Amarket", sku: "AMK-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_250, lineSubtotalMinor: isPatch ? 2_500 : 3_750, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 6,25/L", officialProductUrl: "https://amarket.com.bo/search?q=pepsi+black" },
            { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", sku: "PYAM-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 1_200, lineSubtotalMinor: isPatch ? 2_400 : 3_600, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 6,00/L", officialProductUrl: "https://www.pedidosya.com.bo/cadenas/pedidosya-market" },
            { merchantId: "icnorte", merchantDisplayName: "IC Norte", sku: "ICN-PEP-BLK-2L", matchedTitle: "Pepsi Black Sin Azúcar 2 L", unitPriceMinor: 0, lineSubtotalMinor: 0, pricePublicOnWeb: false, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Sin precio web público", officialProductUrl: "https://www.icnorte.com/catalogsearch/result/?q=Pepsi+Black", whatsappOrderUrl: "https://wa.me/59177001234" }
          ]
        },
        {
          lineId: "ln_3",
          requestedQuery: "Bloqueador Solar FPS 50",
          quantity: 1,
          bestMerchantId: "hipermaxi",
          offersByMerchant: [
            { merchantId: "hipermaxi", merchantDisplayName: "Hipermaxi", sku: "HMX-SUN-50", matchedTitle: "Bloqueador Solar Nivea Sun FPS 50 200 ml", unitPriceMinor: 9_450, lineSubtotalMinor: 9_450, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 47,25/100ml", officialProductUrl: "https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=Bloqueador+Solar+Nivea+Sun" },
            { merchantId: "fidalga", merchantDisplayName: "Supermercados Fidalga", sku: "FID-SUN-50", matchedTitle: "Bloqueador Solar Nivea Sun FPS 50 200 ml", unitPriceMinor: 9_850, lineSubtotalMinor: 9_850, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 49,25/100ml", officialProductUrl: "https://www.fidalga.com/search?q=bloqueador+solar" },
            { merchantId: "pedidosya_market", merchantDisplayName: "PedidosYa Market", sku: "PYAM-SUN-50", matchedTitle: "Bloqueador Solar Nivea Sun FPS 50 200 ml", unitPriceMinor: 10_400, lineSubtotalMinor: 10_400, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 52,00/100ml", officialProductUrl: "https://www.pedidosya.com.bo/cadenas/pedidosya-market" },
            { merchantId: "farmacorp", merchantDisplayName: "Farmacorp S.A.", sku: "FC-SUN-50", matchedTitle: "Protector Solar FPS 50+ Piel Sensible 120 ml", unitPriceMinor: 9_800, lineSubtotalMinor: 9_800, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 81,67/100ml", officialProductUrl: "https://farmacorp.com/search?q=bloqueador+solar" }
          ]
        },
        {
          lineId: "ln_4",
          requestedQuery: "Ibuprofeno 400 mg (venta libre)",
          quantity: 1,
          bestMerchantId: "farmacorp",
          offersByMerchant: [
            { merchantId: "farmacorp", merchantDisplayName: "Farmacorp S.A.", sku: "FC-IBU-400", matchedTitle: "Ibuprofeno 400 mg 10 comp. (Venta Libre)", unitPriceMinor: 1_850, lineSubtotalMinor: 1_850, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 1,85/comp.", officialProductUrl: "https://farmacorp.com/search?q=ibuprofeno+400+mg" },
            { merchantId: "chavez", merchantDisplayName: "Farmacias Chávez S.A.", sku: "CHV-IBU-400", matchedTitle: "Ibuprofeno 400 mg 10 comp. (Venta Libre)", unitPriceMinor: 1_950, lineSubtotalMinor: 1_950, pricePublicOnWeb: true, volumeConfirmedOnWeb: true, normalizedUnitLabelEs: "Bs 1,95/comp.", officialProductUrl: "https://www.farmaciaschavez.com.bo/search?name=ibuprofeno+400+mg" }
          ]
        }
      ]
    },
    suggestedFollowUps: [
      { labelEs: "Cambiar Coca-Cola a retornable para ahorrar", promptEs: "Cambia Coca-Cola a retornable, quita 1 Pepsi Black y agrega 2 arroz 1kg" },
      { labelEs: "Aplicar descuento Banco Mercantil (-10%)", promptEs: "Tengo tarjeta BMSC" }
    ]
  };
}

function renderCleanChatProse(rawText: string): React.ReactNode {
  const cleaned = rawText
    .replace(/```[a-zA-Z]*\n?/g, "")
    .replace(/`/g, "")
    .replace(/^#{1,4}\s+/gm, "");
  const parts = cleaned.split(/(\*\*[^*]+\*\*)/g);
  if (parts.length === 1) return cleaned;
  return parts.map((segment, idx) => {
    if (segment.startsWith("**") && segment.endsWith("**") && segment.length > 4) {
      return <strong key={idx}>{segment.slice(2, -2)}</strong>;
    }
    return <React.Fragment key={idx}>{segment}</React.Fragment>;
  });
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
  lockedBoardMode = false,
  corpUser,
  onToggleZenMode,
  onExitToDashboard,
  onOpenHipervale,
  onOpenPharmacySearch,
  onOpenVaultQrs,
  onRefreshState,
  isMobile,
  colors,
  apiBaseUrl,
  sandboxBearerToken,
  hostAdapter: providedHostAdapter
}) => {
  const hostAdapter = useMemo(
    () => providedHostAdapter ?? createDefaultBrowserHostShellAdapter("sandbox"),
    [providedHostAdapter]
  );
  const [zensyWallet, setZensyWallet] = useState<ZensyLinkedWalletStatusUi | null>(null);
  const [checkoutSheetState, setCheckoutSheetState] = useState<{
    open: boolean;
    mode: "wallet_hub" | "checkout";
    order: ZensyCheckoutOrderIntent | null;
  }>({ open: false, mode: "wallet_hub", order: null });

  const openPayWithZensy = useCallback((order: ZensyCheckoutOrderIntent) => {
    triggerAppetiteHaptic("impactLight");
    setCheckoutSheetState({ open: true, mode: "checkout", order });
  }, []);
  const [localMessages, setLocalMessages] = useState<ChatMessage[]>([]);
  const messages = controlledMessages ?? localMessages;
  const setMessages = onMessagesChange ?? setLocalMessages;

  const [localPerks, setLocalPerks] = useState<string[]>([]);
  const activePerks = controlledPerks ?? localPerks;
  const setActivePerks = onActivePerksChange ?? setLocalPerks;

  const [input, setInput] = useState("");
  const [pendingPhoto, setPendingPhoto] = useState<{ name: string; dataUrl: string } | null>(null);
  const [busy, setBusy] = useState(false);
  const [recording, setRecording] = useState(false);
  const [showPerksMenu, setShowPerksMenu] = useState(false);
  const [showToolsTray, setShowToolsTray] = useState(false);
  const [showHistoryDrawer, setShowHistoryDrawer] = useState(false);
  const [showMeetingCatalog, setShowMeetingCatalog] = useState(false);
  const [showLiveCall, setShowLiveCall] = useState(false);
  const [showSharedRoomModal, setShowSharedRoomModal] = useState(false);
  const [showBoardPlaybook, setShowBoardPlaybook] = useState(false);
  const [creatingRoom, setCreatingRoom] = useState(false);
  const [sharedRoom, setSharedRoom] = useState<SharedRoomSnapshotUi | null>(null);
  const [speakingMsgId, setSpeakingMsgId] = useState<string | null>(null);
  const [copiedInlineCardId, setCopiedInlineCardId] = useState<string | null>(null);
  const [expandedSeriesBarcodeId, setExpandedSeriesBarcodeId] = useState<string | null>(null);
  const sharedRoomRef = useRef<SharedRoomSnapshotUi | null>(null);
  sharedRoomRef.current = sharedRoom;
  const localParticipantRef = useRef<{ email: string; displayName: string; initials: string }>(
    (() => {
      const email = (corpUser?.email || "").trim().toLowerCase() || `director-${Math.random().toString(16).slice(2, 6)}@9corps.com`;
      const displayName = (corpUser?.displayName || "").trim() || email.split("@")[0] || "Director 9corps";
      const parts = displayName.split(/[\s._-]+/).filter(Boolean);
      const initials =
        parts.length >= 2
          ? `${parts[0]?.[0] ?? "9"}${parts[1]?.[0] ?? "C"}`.toUpperCase()
          : displayName.slice(0, 2).toUpperCase();
      return { email, displayName, initials };
    })()
  );
  useEffect(() => {
    if (corpUser?.email) {
      const email = corpUser.email.trim().toLowerCase();
      const displayName = (corpUser.displayName || "").trim() || email.split("@")[0] || "Director 9corps";
      const parts = displayName.split(/[\s._-]+/).filter(Boolean);
      const initials =
        parts.length >= 2
          ? `${parts[0]?.[0] ?? "9"}${parts[1]?.[0] ?? "C"}`.toUpperCase()
          : displayName.slice(0, 2).toUpperCase();
      localParticipantRef.current = { email, displayName, initials };
    }
  }, [corpUser?.displayName, corpUser?.email]);

  const applyServerRoomSnapshot = useCallback(
    (snap: SharedRoomSnapshotUi & { messages?: Array<{ messageId: string; role: string; senderEmail: string; senderName: string; senderInitials: string; textEs: string; imagePreviewDataUrl?: string; turn?: AgentTurnResp | null }> }) => {
      setSharedRoom((prev) => {
        if (snap.unchanged && prev) {
          return { ...prev, participants: snap.participants, revisionSeq: snap.revisionSeq };
        }
        return {
          roomId: snap.roomId,
          titleEs: snap.titleEs,
          city: snap.city,
          sharePath: snap.sharePath,
          revisionSeq: snap.revisionSeq,
          participants: snap.participants,
          votes: snap.votes ?? [],
          activePerks: snap.activePerks,
          liveSplit: snap.liveSplit ?? null
        };
      });
      if (!snap.unchanged && Array.isArray(snap.messages)) {
        setMessages(
          snap.messages.map((m) => ({
            id: m.messageId,
            role: m.role === "user" ? "user" : m.role === "system" ? "system" : "agent",
            text: m.textEs,
            senderName: m.senderName,
            senderEmail: m.senderEmail,
            senderInitials: m.senderInitials,
            imagePreviewUrl: m.imagePreviewDataUrl || undefined,
            turn: m.turn ?? undefined
          }))
        );
      }
      if (!snap.unchanged && Array.isArray(snap.activePerks)) {
        setActivePerks(snap.activePerks);
      }
    },
    [setActivePerks, setMessages]
  );

  // Offline preview multi-tab mirror helper (for Vite preview Playwright multi-tab tests when apiBaseUrl === undefined)
  const publishOfflineRoomState = useCallback(
    (roomSnap: SharedRoomSnapshotUi, msgs: ChatMessage[]) => {
      if (typeof window === "undefined") return;
      const envelope = { room: roomSnap, messages: msgs };
      try {
        window.localStorage.setItem(`zensy_shared_room_${roomSnap.roomId}`, JSON.stringify(envelope));
      } catch {
        // ignore storage quota
      }
      try {
        if (typeof BroadcastChannel !== "undefined") {
          const ch = new BroadcastChannel(`zensy_shared_room_${roomSnap.roomId}`);
          ch.postMessage(envelope);
          ch.close();
        }
      } catch {
        // ignore
      }
    },
    []
  );

  const createSharedRoom = useCallback(async () => {
    setCreatingRoom(true);
    try {
      const me = localParticipantRef.current;
      if (apiBaseUrl !== undefined) {
        const headers: Record<string, string> = { "Content-Type": "application/json" };
        if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
        const res = await fetch(`${apiBaseUrl}/api/bolivia/v1/shared-rooms/create`, {
          method: "POST",
          headers,
          credentials: "same-origin",
          body: JSON.stringify({
            titleEs: "Sala Directorio Zensy",
            city,
            fallbackDisplayName: me.displayName,
            fallbackEmail: me.email
          })
        });
        if (res.ok) {
          const snap = (await res.json()) as SharedRoomSnapshotUi & { messages?: Array<{ messageId: string; role: string; senderEmail: string; senderName: string; senderInitials: string; textEs: string; imagePreviewDataUrl?: string; turn?: AgentTurnResp | null }> };
          applyServerRoomSnapshot(snap);
          if (typeof window !== "undefined") {
            try {
              const target = lockedBoardMode ? `/directorio?sala=${snap.roomId}` : `${window.location.pathname}?sala=${snap.roomId}`;
              window.history.replaceState({}, "", target);
            } catch {
              // ignore
            }
          }
          return;
        }
      }

      // Offline standalone preview room creation
      const roomId = `dir-${Math.random().toString(36).slice(2, 10)}`;
      const roomSnap: SharedRoomSnapshotUi = {
        roomId,
        titleEs: "Sala Directorio Zensy",
        city,
        sharePath: `/directorio?sala=${roomId}`,
        revisionSeq: 1,
        participants: [{ email: me.email, displayName: me.displayName, initials: me.initials, online: true }],
        votes: [],
        activePerks,
        liveSplit: null
      };
      const sysMsg: ChatMessage = {
        id: `sys_${Date.now()}`,
        role: "system",
        text: `${me.displayName} creó esta sala compartida (@9corps.com). Escanea el QR para colaborar en vivo.`,
        senderName: me.displayName,
        senderEmail: me.email,
        senderInitials: me.initials
      };
      const nextMsgs = messages.length > 0 ? [...messages, sysMsg] : [sysMsg];
      setSharedRoom(roomSnap);
      setMessages(nextMsgs);
      publishOfflineRoomState(roomSnap, nextMsgs);
      if (typeof window !== "undefined") {
        try {
          window.history.replaceState({}, "", `/directorio?sala=${roomId}`);
        } catch {
          // ignore
        }
      }
    } finally {
      setCreatingRoom(false);
    }
  }, [activePerks, apiBaseUrl, applyServerRoomSnapshot, city, lockedBoardMode, messages, publishOfflineRoomState, sandboxBearerToken, setMessages]);

  // Auto-join if URL contains ?sala=dir-...
  useEffect(() => {
    if (typeof window === "undefined") return;
    const sala = new URLSearchParams(window.location.search).get("sala")?.trim().toLowerCase();
    if (!sala || !/^dir-[a-z0-9]{6,12}$/.test(sala)) return;
    if (sharedRoomRef.current?.roomId === sala) return;

    const me = localParticipantRef.current;
    if (apiBaseUrl !== undefined) {
      void (async () => {
        const headers: Record<string, string> = { "Content-Type": "application/json" };
        if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
        const res = await fetch(`${apiBaseUrl}/api/bolivia/v1/shared-rooms/join`, {
          method: "POST",
          headers,
          credentials: "same-origin",
          body: JSON.stringify({ roomId: sala, fallbackDisplayName: me.displayName, fallbackEmail: me.email })
        });
        if (res.ok) {
          const snap = (await res.json()) as SharedRoomSnapshotUi & { messages?: Array<{ messageId: string; role: string; senderEmail: string; senderName: string; senderInitials: string; textEs: string; imagePreviewDataUrl?: string; turn?: AgentTurnResp | null }> };
          applyServerRoomSnapshot(snap);
        }
      })();
      return;
    }

    // Offline Vite preview join from localStorage
    try {
      const raw = window.localStorage.getItem(`zensy_shared_room_${sala}`);
      if (raw) {
        const parsed = JSON.parse(raw) as { room: SharedRoomSnapshotUi; messages: ChatMessage[] };
        const exists = parsed.room.participants.some((p) => p.email === me.email);
        const updatedRoom: SharedRoomSnapshotUi = {
          ...parsed.room,
          revisionSeq: parsed.room.revisionSeq + (exists ? 0 : 1),
          participants: exists
            ? parsed.room.participants
            : [...parsed.room.participants, { email: me.email, displayName: me.displayName, initials: me.initials, online: true }]
        };
        const updatedMsgs = exists
          ? parsed.messages
          : [
              ...parsed.messages,
              {
                id: `sys_join_${Date.now()}`,
                role: "system" as const,
                text: `${me.displayName} se unió a la sala compartida en vivo.`,
                senderName: me.displayName,
                senderEmail: me.email,
                senderInitials: me.initials
              }
            ];
        setSharedRoom(updatedRoom);
        setMessages(updatedMsgs);
        publishOfflineRoomState(updatedRoom, updatedMsgs);
      }
    } catch {
      // ignore
    }
  }, [apiBaseUrl, applyServerRoomSnapshot, publishOfflineRoomState, sandboxBearerToken, setMessages]);

  // Real-time delta sync when a Shared Room is active (1.3s server poll or BroadcastChannel offline)
  useEffect(() => {
    if (!sharedRoom) return;
    const roomId = sharedRoom.roomId;

    if (apiBaseUrl === undefined) {
      let ch: BroadcastChannel | null = null;
      const applyEnvelope = (env: { room?: SharedRoomSnapshotUi; messages?: ChatMessage[] }) => {
        if (!env.room || env.room.roomId !== roomId) return;
        setSharedRoom(env.room);
        if (Array.isArray(env.messages)) setMessages(env.messages);
      };
      try {
        if (typeof BroadcastChannel !== "undefined") {
          ch = new BroadcastChannel(`zensy_shared_room_${roomId}`);
          ch.onmessage = (ev) => applyEnvelope(ev.data as { room?: SharedRoomSnapshotUi; messages?: ChatMessage[] });
        }
      } catch {
        // ignore
      }
      const onStorage = (ev: StorageEvent) => {
        if (ev.key === `zensy_shared_room_${roomId}` && ev.newValue) {
          try {
            applyEnvelope(JSON.parse(ev.newValue) as { room?: SharedRoomSnapshotUi; messages?: ChatMessage[] });
          } catch {
            // ignore
          }
        }
      };
      window.addEventListener("storage", onStorage);
      return () => {
        ch?.close();
        window.removeEventListener("storage", onStorage);
      };
    }

    const timer = window.setInterval(() => {
      if (typeof document !== "undefined" && document.hidden) return;
      const cur = sharedRoomRef.current;
      if (!cur) return;
      const me = localParticipantRef.current;
      const headers: Record<string, string> = {};
      if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
      void fetch(
        `${apiBaseUrl}/api/bolivia/v1/shared-rooms/state?roomId=${encodeURIComponent(cur.roomId)}&sinceSeq=${cur.revisionSeq}&displayName=${encodeURIComponent(me.displayName)}&email=${encodeURIComponent(me.email)}`,
        { method: "GET", headers, credentials: "same-origin" }
      )
        .then((r) => (r.ok ? r.json() : null))
        .then((snap) => {
          if (snap) applyServerRoomSnapshot(snap as SharedRoomSnapshotUi);
        })
        .catch(() => {});
    }, 1300);
    return () => window.clearInterval(timer);
  }, [apiBaseUrl, applyServerRoomSnapshot, sandboxBearerToken, setMessages, sharedRoom?.roomId]);

  const handleToggleSharedVote = useCallback(
    async (targetKey: string, labelEs: string) => {
      const cur = sharedRoomRef.current;
      if (!cur) return;
      const me = localParticipantRef.current;
      if (apiBaseUrl !== undefined) {
        const headers: Record<string, string> = { "Content-Type": "application/json" };
        if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
        const res = await fetch(`${apiBaseUrl}/api/bolivia/v1/shared-rooms/vote`, {
          method: "POST",
          headers,
          credentials: "same-origin",
          body: JSON.stringify({
            roomId: cur.roomId,
            targetKey,
            labelEs,
            fallbackDisplayName: me.displayName,
            fallbackEmail: me.email
          })
        });
        if (res.ok) {
          applyServerRoomSnapshot((await res.json()) as SharedRoomSnapshotUi);
        }
        return;
      }
      const nextVotes = [...cur.votes];
      const idx = nextVotes.findIndex((v) => v.targetKey === targetKey);
      if (idx >= 0) {
        const existing = nextVotes[idx]!;
        const hasMe = existing.voterNames.includes(me.displayName);
        const names = hasMe ? existing.voterNames.filter((n) => n !== me.displayName) : [...existing.voterNames, me.displayName];
        const inits = hasMe ? existing.voterInitials.filter((i) => i !== me.initials) : [...existing.voterInitials, me.initials];
        nextVotes[idx] = { ...existing, voterNames: names, voterInitials: inits, count: names.length };
      } else {
        nextVotes.push({ targetKey, labelEs, voterNames: [me.displayName], voterInitials: [me.initials], count: 1 });
      }
      const nextRoom: SharedRoomSnapshotUi = { ...cur, votes: nextVotes.filter((v) => v.count > 0), revisionSeq: cur.revisionSeq + 1 };
      setSharedRoom(nextRoom);
      publishOfflineRoomState(nextRoom, messages);
    },
    [apiBaseUrl, applyServerRoomSnapshot, messages, publishOfflineRoomState, sandboxBearerToken]
  );

  const handleTriggerRoomSplit = useCallback(
    async (confirmMyShareOnly = false) => {
      const cur = sharedRoomRef.current;
      if (!cur) return;
      const me = localParticipantRef.current;
      if (apiBaseUrl !== undefined) {
        const headers: Record<string, string> = { "Content-Type": "application/json" };
        if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
        const res = await fetch(`${apiBaseUrl}/api/bolivia/v1/shared-rooms/split`, {
          method: "POST",
          headers,
          credentials: "same-origin",
          body: JSON.stringify({
            roomId: cur.roomId,
            confirmMyShareOnly,
            fallbackDisplayName: me.displayName,
            fallbackEmail: me.email
          })
        });
        if (res.ok) {
          applyServerRoomSnapshot((await res.json()) as SharedRoomSnapshotUi);
        }
        return;
      }
      if (confirmMyShareOnly && cur.liveSplit) {
        const nextSplit = {
          ...cur.liveSplit,
          shares: cur.liveSplit.shares.map((sh) =>
            sh.email === me.email ? { ...sh, confirmedInRoom: !sh.confirmedInRoom } : sh
          )
        };
        const nextRoom: SharedRoomSnapshotUi = { ...cur, liveSplit: nextSplit, revisionSeq: cur.revisionSeq + 1 };
        setSharedRoom(nextRoom);
        publishOfflineRoomState(nextRoom, messages);
        return;
      }
      const total = 48_000;
      const ppl = Math.max(2, cur.participants.length);
      const base = Math.floor(total / ppl);
      const org = total - base * (ppl - 1);
      const shares = cur.participants.map((p, idx) => ({
        email: p.email,
        displayName: p.displayName,
        initials: p.initials,
        amountMinor: idx === 0 ? org : base,
        confirmedInRoom: false
      }));
      while (shares.length < ppl) {
        shares.push({
          email: `invitado-${shares.length}@sala`,
          displayName: `Invitado ${shares.length}`,
          initials: `I${shares.length}`,
          amountMinor: base,
          confirmedInRoom: false
        });
      }
      const nextRoom: SharedRoomSnapshotUi = {
        ...cur,
        revisionSeq: cur.revisionSeq + 1,
        liveSplit: {
          titleEs: "Cuenta compartida de la sala",
          totalAmountMinor: total,
          participantCount: ppl,
          baseShareMinor: base,
          organizerShareMinor: org,
          shares,
          zeroCustodyNoticeEs: "Sin custodia de fondos (ASFI Ley 393 · Bs 0,00 retenidos por Zensy)."
        }
      };
      setSharedRoom(nextRoom);
      publishOfflineRoomState(nextRoom, messages);
    },
    [apiBaseUrl, applyServerRoomSnapshot, messages, publishOfflineRoomState, sandboxBearerToken]
  );

  const handleLoadSamplePhoto = useCallback(async (kind: "sala" | "perfume" | "hogar", autoSubmit = true) => {
    const path =
      kind === "sala"
        ? "/demo-assets/sala-demo.jpg"
        : kind === "perfume"
          ? "/demo-assets/perfume-demo.jpg"
          : "/demo-assets/hogar-fuga-demo.jpg";
    const fileLabel =
      kind === "sala"
        ? "sala-moderna-scz.jpg"
        : kind === "perfume"
          ? "perfume-tocador.jpg"
          : "fuga-sifon-lavaplatos.jpg";
    const promptHint =
      kind === "sala"
        ? "Quisiera sillas que combinen con mi sala"
        : kind === "perfume"
          ? "Quisiera ver perfumes parecidos a este"
          : "Se está goteando el sifón debajo de mi lavaplatos, diagnostica la foto y cotízame el repuesto con técnico egXservicios";
    const displayHint =
      kind === "sala"
        ? "Foto de mi sala: Quisiera sillas que combinen con este espacio"
        : kind === "perfume"
          ? "Foto de perfume: Quisiera ver perfumes parecidos a este"
          : "Foto de fuga en mi cocina: Cotizar repuesto + técnico egXservicios";
    const attKind = kind === "hogar" ? "HOME_REPAIR" : "VISUAL_CONCIERGE";
    try {
      const res = await fetch(path);
      if (res.ok) {
        const blob = await res.blob();
        const dataUrl = await new Promise<string>((resolve) => {
          const reader = new FileReader();
          reader.onloadend = () => resolve(typeof reader.result === "string" ? reader.result : "");
          reader.readAsDataURL(blob);
        });
        if (dataUrl) {
          if (autoSubmit) {
            setShowMeetingCatalog(false);
            setShowToolsTray(false);
            await sendTurnRef.current({
              text: promptHint,
              displayUserText: displayHint,
              imageDataUrl: dataUrl,
              imagePreviewUrl: dataUrl,
              attachmentKind: attKind
            });
            return;
          }
          setPendingPhoto({ name: fileLabel, dataUrl });
          setInput(promptHint);
          return;
        }
      }
    } catch {
      // fallback to text prompt cleanly
    }
    if (autoSubmit) {
      await sendTurnRef.current({ text: promptHint, attachmentKind: attKind });
    } else {
      setInput(promptHint);
    }
  }, []);

  const handleListenReply = useCallback(
    async (msgId: string, textToSpeak: string) => {
      if (!textToSpeak.trim()) return;
      setSpeakingMsgId(msgId);
      try {
        if (apiBaseUrl !== undefined) {
          const headers: Record<string, string> = { "Content-Type": "application/json" };
          if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
          const res = await fetch(`${apiBaseUrl}/api/bolivia/v1/agent/tts`, {
            method: "POST",
            headers,
            credentials: "same-origin",
            body: JSON.stringify({ textEs: textToSpeak, voicePreset: "alma" })
          });
          if (res.ok) {
            const data = (await res.json()) as { synthesized?: boolean; audioBase64?: string; mimeType?: string };
            if (data.synthesized && data.audioBase64) {
              await new Promise<void>((resolve) => {
                const audio = new Audio(`data:${data.mimeType || "audio/mpeg"};base64,${data.audioBase64}`);
                audio.onended = () => resolve();
                audio.onerror = () => resolve();
                void audio.play().catch(() => resolve());
              });
              return;
            }
          }
        }
        if (typeof window !== "undefined" && "speechSynthesis" in window && typeof SpeechSynthesisUtterance !== "undefined") {
          window.speechSynthesis.cancel();
          const utt = new SpeechSynthesisUtterance(textToSpeak);
          utt.lang = "es-BO";
          window.speechSynthesis.speak(utt);
        }
      } finally {
        setSpeakingMsgId(null);
      }
    },
    [apiBaseUrl, sandboxBearerToken]
  );
  const [selectedJourneyLevel, setSelectedJourneyLevel] = useState<"ALL" | MeetingJourneyLevel>("ALL");
  const [selectedCategory, setSelectedCategory] = useState<"ALL" | MeetingCategoryId>("ALL");
  const [catalogSearch, setCatalogSearch] = useState("");
  const { platform, bridge, togglePlatform, toggleBridge } = useAppetiteTheme();

  const filteredMeetingPrompts = useMemo(() => {
    const q = catalogSearch.trim().toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
    return MEETING_100_PROMPTS.filter((p) => {
      if (selectedJourneyLevel !== "ALL" && p.level !== selectedJourneyLevel) return false;
      if (selectedCategory !== "ALL" && p.categoryId !== selectedCategory) return false;
      if (!q) return true;
      const hay = `${p.code} ${p.titleEs} ${p.badgeEs} ${p.promptEs} ${p.whyWowEs}`
        .toLowerCase()
        .normalize("NFD")
        .replace(/[\u0300-\u036f]/g, "");
      return hay.includes(q);
    });
  }, [selectedJourneyLevel, selectedCategory, catalogSearch]);
  const mediaRecRef = useRef<MediaRecorder | null>(null);
  const mediaStreamRef = useRef<MediaStream | null>(null);
  const photoRef = useRef<HTMLInputElement | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);
  const busyRef = useRef(false);
  const reqSeqRef = useRef(0);
  const inputRef = useRef(input);
  inputRef.current = input;
  const messagesRef = useRef(messages);
  messagesRef.current = messages;

  useEffect(() => {
    if (apiBaseUrl === undefined) {
      try {
        const raw = typeof window !== "undefined" ? window.sessionStorage.getItem("zensy_bo_phase1_linked_wallet_v32") : null;
        if (raw) setZensyWallet(JSON.parse(raw) as ZensyLinkedWalletStatusUi);
      } catch {
        // ignore
      }
      return;
    }
    const headers: Record<string, string> = {};
    if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
    void fetch(`${apiBaseUrl}/api/bolivia/v1/zensy/wallet`, {
      method: "GET",
      headers,
      credentials: "same-origin"
    })
      .then((r) => (r.ok ? r.json() : null))
      .then((w) => {
        if (w) setZensyWallet(w as ZensyLinkedWalletStatusUi);
      })
      .catch(() => {});
  }, [apiBaseUrl, sandboxBearerToken]);

  useEffect(() => {
    return hostAdapter.subscribeNativeShareIntent((intent) => {
      const payload = (intent.qrPayload || intent.rawText || "").trim();
      if (!payload) return;
      const isQr = /SIMPLEQR\||BCB1:/i.test(payload);
      void sendTurnRef.current({
        text: isQr ? "Verificar QR compartido" : payload,
        displayUserText: isQr ? "QR recibido desde Sharesheet para verificación Anti-Quishing" : payload,
        attachmentKind: isQr ? "WHATSAPP_QR" : "",
        attachmentPayload: isQr ? payload : ""
      });
    });
  }, [hostAdapter]);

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
      rawVoiceTranscript?: string;
      audioBase64?: string;
      mimeType?: string;
      imageDataUrl?: string;
      imagePreviewUrl?: string;
      attachmentKind?: string;
      attachmentPayload?: string;
      perksOverride?: string[];
    }): Promise<LiveCallTurnResult | null> => {
      const cleanText = opts.text.trim();
      const rawVoice = (opts.rawVoiceTranscript ?? "").trim();
      if (!cleanText && !rawVoice && !opts.audioBase64 && !opts.imageDataUrl && !opts.attachmentPayload) return null;
      if (busyRef.current) return null;
      busyRef.current = true;
      const mySeq = ++reqSeqRef.current;

      const recentClientTurns = messagesRef.current
        .slice(-6)
        .map((m) => `${m.role === "user" ? "Usuario" : "Zensy"}: ${m.text.slice(0, 200)}`);

      const me = localParticipantRef.current;
      const activeRoom = sharedRoomRef.current;
      const userLabel = opts.displayUserText || cleanText || "Adjunto enviado al asistente";
      const userMsgId = `u_${Date.now()}_${Math.random().toString(16).slice(2, 6)}`;
      const newUserMsg: ChatMessage = {
        id: userMsgId,
        role: "user",
        text: userLabel,
        senderName: activeRoom ? me.displayName : undefined,
        senderEmail: activeRoom ? me.email : undefined,
        senderInitials: activeRoom ? me.initials : undefined,
        imagePreviewUrl: opts.imagePreviewUrl ?? opts.imageDataUrl
      };
      if (!activeRoom || apiBaseUrl === undefined) {
        setMessages((prev) => [...prev, newUserMsg]);
      }
      setInput("");
      setPendingPhoto(null);
      setShowToolsTray(false);
      setBusy(true);
      const perksToSend = opts.perksOverride ?? activePerks;

      try {
        // Shared Room real backend turn (@9corps.com multi-player)
        if (apiBaseUrl !== undefined && activeRoom) {
          const headers: Record<string, string> = { "Content-Type": "application/json" };
          if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
          const r = await fetch(`${apiBaseUrl}/api/bolivia/v1/shared-rooms/turn`, {
            method: "POST",
            headers,
            credentials: "same-origin",
            body: JSON.stringify({
              roomId: activeRoom.roomId,
              city,
              messageText: cleanText,
              audioBase64: opts.audioBase64 ?? "",
              mimeType: opts.mimeType ?? "audio/webm",
              imageDataUrl: opts.imageDataUrl ?? "",
              attachmentKind: opts.attachmentKind ?? "",
              attachmentPayload: opts.attachmentPayload ?? "",
              activePerks: perksToSend,
              rawVoiceTranscript: rawVoice,
              recentClientTurns,
              fallbackDisplayName: me.displayName,
              fallbackEmail: me.email
            })
          });
          if (mySeq !== reqSeqRef.current) return null;
          if (r.ok) {
            const snap = (await r.json()) as SharedRoomSnapshotUi & { messages?: Array<{ messageId: string; role: string; senderEmail: string; senderName: string; senderInitials: string; textEs: string; imagePreviewDataUrl?: string; turn?: AgentTurnResp | null }> };
            applyServerRoomSnapshot(snap);
            const lastAgent = snap.messages?.slice().reverse().find((m) => m.role === "agent");
            return lastAgent
              ? { replyTextEs: lastAgent.textEs, spokenBriefEs: lastAgent.turn?.spokenBriefEs || lastAgent.textEs }
              : null;
          }
        }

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
              activePerks: perksToSend,
              rawVoiceTranscript: rawVoice,
              recentClientTurns
            })
          });
          if (mySeq !== reqSeqRef.current) return null;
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
            return { replyTextEs: errTurn.replyTextEs };
          }
          const resp = (await r.json()) as AgentTurnResp;
          if (mySeq !== reqSeqRef.current) return null;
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
          return { replyTextEs: resp.replyTextEs, spokenBriefEs: resp.spokenBriefEs || resp.replyTextEs };
        }

        // Offline standalone preview mode ONLY when apiBaseUrl === undefined
        const finalResp = buildOfflineTurn(
          cleanText,
          perksToSend,
          opts.attachmentKind ?? "",
          opts.attachmentPayload ?? "",
          city,
          Boolean(opts.imageDataUrl)
        );
        if (mySeq !== reqSeqRef.current) return null;
        if (Array.isArray(finalResp.activePerks)) {
          setActivePerks(finalResp.activePerks);
        }
        const agentMsg: ChatMessage = {
          id: finalResp.turnId || `a_${Date.now()}`,
          role: "agent",
          text: finalResp.replyTextEs,
          turn: finalResp
        };
        setMessages((prev) => {
          const next = [...prev, agentMsg];
          if (activeRoom) {
            const nextRoom = { ...activeRoom, revisionSeq: activeRoom.revisionSeq + 1 };
            setSharedRoom(nextRoom);
            publishOfflineRoomState(nextRoom, next);
          }
          return next;
        });
        return { replyTextEs: finalResp.replyTextEs, spokenBriefEs: finalResp.spokenBriefEs || finalResp.replyTextEs };
      } catch {
        if (mySeq !== reqSeqRef.current) return null;
        if (apiBaseUrl === undefined) {
          const fb = buildOfflineTurn(
            cleanText,
            perksToSend,
            opts.attachmentKind ?? "",
            opts.attachmentPayload ?? "",
            city,
            Boolean(opts.imageDataUrl)
          );
          setMessages((prev) => [...prev, { id: fb.turnId, role: "agent", text: fb.replyTextEs, turn: fb }]);
          return { replyTextEs: fb.replyTextEs };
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
          return { replyTextEs: netErr.replyTextEs };
        }
      } finally {
        if (mySeq === reqSeqRef.current) {
          busyRef.current = false;
          setBusy(false);
        }
      }
    },
    [activePerks, apiBaseUrl, applyServerRoomSnapshot, city, onRefreshState, publishOfflineRoomState, sandboxBearerToken, setActivePerks, setMessages]
  );

  const sendTurnRef = useRef(sendTurn);
  sendTurnRef.current = sendTurn;

  const handlePharmacyLookup = useCallback(
    (q: string) => {
      if (lockedBoardMode) {
        void sendTurn({ text: `Comparar ${q} en Farmacorp y Farmacias Chávez` });
      } else {
        onOpenPharmacySearch(q);
      }
    },
    [lockedBoardMode, onOpenPharmacySearch, sendTurn]
  );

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

  const handlePhotoFile = useCallback((file: File) => {
    const reader = new FileReader();
    reader.onloadend = () => {
      const rawDataUrl = typeof reader.result === "string" ? reader.result : "";
      if (!rawDataUrl) return;
      setShowToolsTray(false);
      // Preserve tiny synthetic test PNGs (<= 2 KB), but normalize ALL real photos (.avif/.heic/.webp/camera)
      // through canvas -> crisp 1280px JPEG so Vision OCR reads bottle labels & room details cleanly.
      if (file.size <= 2_048 || typeof Image === "undefined") {
        setPendingPhoto({ name: file.name, dataUrl: rawDataUrl });
        return;
      }
      const img = new Image();
      img.onload = () => {
        try {
          const maxSide = 1280;
          const scale = Math.min(1, maxSide / Math.max(img.width || 1, img.height || 1));
          const canvas = document.createElement("canvas");
          canvas.width = Math.max(1, Math.round(img.width * scale));
          canvas.height = Math.max(1, Math.round(img.height * scale));
          const ctx = canvas.getContext("2d");
          if (ctx) {
            ctx.fillStyle = "#FFFFFF";
            ctx.fillRect(0, 0, canvas.width, canvas.height);
            ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
            const normalizedJpeg = canvas.toDataURL("image/jpeg", 0.85);
            setPendingPhoto({ name: file.name, dataUrl: normalizedJpeg || rawDataUrl });
            return;
          }
        } catch {
          // fallback to rawDataUrl
        }
        setPendingPhoto({ name: file.name, dataUrl: rawDataUrl });
      };
      img.onerror = () => setPendingPhoto({ name: file.name, dataUrl: rawDataUrl });
      img.src = rawDataUrl;
    };
    reader.readAsDataURL(file);
  }, []);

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

  const { theme } = useAppetiteTheme();
  const isGlass = platform === "ios" && theme !== "sunlight";
  const glassCardFallback: React.CSSProperties = isGlass
    ? {}
    : {
        backgroundColor: colors.panel,
        border: `${colors.borderWidth} solid ${colors.border}`,
        boxShadow: platform === "android" && theme !== "sunlight" ? "var(--ap-drop-shadow-sm)" : undefined
      };
  const glassInsetFallback: React.CSSProperties = isGlass
    ? {}
    : {
        backgroundColor: colors.subtleBg,
        border: `${colors.borderWidth} solid ${colors.border}`
      };
  const glassPillFallback: React.CSSProperties = isGlass
    ? {}
    : {
        backgroundColor: colors.solidMoneyBg,
        border: `${colors.borderWidth} solid ${colors.border}`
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
        backgroundColor: "transparent",
        color: colors.text
      }}
    >
      {/* Appetite UI 2.6 Navigation Drawer: Chat History, Quick Flows & Platform Switch */}
      <AppetiteNavigationDrawer
        open={showHistoryDrawer}
        onClose={() => setShowHistoryDrawer(false)}
        title="Historial y Contexto"
        subtitle="Appetite UI 2.6 · Zensy IA Bolivia"
        testId="agent-history-drawer"
      >
        <AppetiteButton
          variant="brand"
          size="md"
          fullWidth
          icon="message-square-plus"
          onClick={() => {
            reqSeqRef.current += 1;
            busyRef.current = false;
            setBusy(false);
            setMessages([]);
            setShowHistoryDrawer(false);
          }}
        >
          Nueva conversación
        </AppetiteButton>

        <div style={{ display: "flex", flexDirection: "column", gap: "6px", marginTop: "6px" }}>
          <span className="ap-text-xs-emphasized" style={{ color: "var(--ap-text-sub-700)" }}>
            Turnos en esta sesión ({messages.filter((m) => m.role === "user").length})
          </span>
          {messages.filter((m) => m.role === "user").length === 0 ? (
            <span className="ap-text-xs" style={{ color: "var(--ap-text-sub-700)" }}>
              Aún no enviaste mensajes. Elige un flujo rápido abajo o dicta tu lista.
            </span>
          ) : (
            messages
              .filter((m) => m.role === "user")
              .slice(-6)
              .reverse()
              .map((m) => (
                <div
                  key={m.id}
                  style={{
                    padding: "8px 10px",
                    borderRadius: "10px",
                    backgroundColor: "var(--ap-bg-weak-50)",
                    border: "1px solid var(--ap-border-soft-100)",
                    fontSize: "12px",
                    color: "var(--ap-text-strong-950)",
                    display: "flex",
                    alignItems: "center",
                    gap: "8px"
                  }}
                >
                  <AppetiteIcon name="message-square" size={14} color="var(--ap-brand-fg)" />
                  <span style={{ overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                    {m.text}
                  </span>
                </div>
              ))
          )}
        </div>

        {!lockedBoardMode && (
        <div style={{ display: "flex", flexDirection: "column", gap: "6px", marginTop: "8px", paddingTop: "10px", borderTop: "1px solid var(--ap-border-soft-100)" }}>
          <span className="ap-text-xs-emphasized" style={{ color: "var(--ap-text-sub-700)" }}>
            Convención de Plataforma (Appetite 2.6)
          </span>
          <AppetiteButton variant="outline" size="sm" fullWidth icon="smartphone" onClick={togglePlatform}>
            {platform === "ios" ? "iOS · Liquid Glass" : "Android · Material 3"}
          </AppetiteButton>
          <AppetiteButton variant="outline" size="sm" fullWidth icon="palette" onClick={toggleBridge}>
            Bridge: {bridge === "brand" ? "Zensy #C80053" : "Appetite Native"}
          </AppetiteButton>
        </div>
        )}
      </AppetiteNavigationDrawer>

      {/* Sticky Frosted Liquid Glass Header (Calm & Senior-Friendly) */}
      <HeaderTag
        style={{
          position: "sticky",
          top: 0,
          zIndex: 30,
          display: "flex",
          flexWrap: "wrap",
          alignItems: "center",
          justifyContent: "space-between",
          gap: "8px",
          padding: isMobile ? "10px 12px" : "12px 20px",
          borderBottom: isGlass ? "1px solid rgba(255, 255, 255, 0.35)" : `1px solid ${colors.border}`,
          backgroundColor: isGlass ? "transparent" : colors.panel,
          boxShadow: platform === "android" && theme !== "sunlight" ? "var(--ap-drop-shadow-xs)" : undefined,
          fontFamily: "var(--ap-font-body)"
        }}
      >
        <AppetiteGlassLayer variant="regular" borderRadius="0px" />
        <div style={{ position: "relative", zIndex: 1, display: "flex", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
          <button
            type="button"
            data-testid="agent-history-drawer-btn"
            aria-label="Abrir historial y configuración del asistente"
            className="ap-glass-pill"
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setShowHistoryDrawer(true);
            }}
            style={{
              ...glassPillFallback,
              minWidth: "40px",
              minHeight: "40px",
              padding: "4px 10px",
              borderRadius: "999px",
              color: colors.text,
              display: "inline-flex",
              alignItems: "center",
              justifyContent: "center",
              cursor: "pointer"
            }}
          >
            <AppetiteIcon name="panel-left" size={16} color={colors.text} />
          </button>
          {zenMode && !lockedBoardMode && (
            <button
              type="button"
              data-testid="agent-exit-zen-btn"
              className="ap-glass-pill"
              onClick={onExitToDashboard}
              style={{
                ...glassPillFallback,
                minHeight: "40px",
                padding: "4px 12px",
                borderRadius: "999px",
                color: colors.text,
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer",
                display: "inline-flex",
                alignItems: "center",
                gap: "5px"
              }}
            >
              <AppetiteIcon name="arrow-left" size={15} color={colors.text} />
              <span>Inicio</span>
            </button>
          )}
          {lockedBoardMode && (
            <AppetiteBadge tone="brand" testId="board-locked-badge">
              Directorio · @9corps.com
            </AppetiteBadge>
          )}
          {zenMode ? (
            <h1 className="ap-text-base-emphasized" style={{ margin: 0, fontWeight: 700, fontSize: "16px" }}>Asistente Zensy</h1>
          ) : (
            <span className="ap-text-base-emphasized" style={{ fontWeight: 700, fontSize: "16px" }}>Asistente Zensy</span>
          )}
          <label htmlFor="agent-city-select" style={{ position: "absolute", left: "-9999px" }}>
            Ciudad
          </label>
          <select
            id="agent-city-select"
            data-testid="agent-city-select"
            className="ap-glass-pill"
            value={city}
            onChange={(e) => onChangeCity(e.target.value as "SCZ" | "LPZ" | "CBBA" | "TJA" | "CHQ" | "ORU" | "PTS" | "BEN" | "PND")}
            style={{
              ...glassPillFallback,
              minHeight: "40px",
              padding: "4px 12px",
              borderRadius: "999px",
              color: colors.text,
              fontSize: "13px",
              fontWeight: 700
            }}
          >
            <option value="SCZ">Santa Cruz</option>
            <option value="LPZ">La Paz</option>
            <option value="CBBA">Cochabamba</option>
            <option value="TJA">Tarija</option>
            <option value="CHQ">Sucre</option>
            <option value="ORU">Oruro</option>
            <option value="PTS">Potosí</option>
            <option value="BEN">Trinidad</option>
            <option value="PND">Cobija</option>
          </select>
        </div>

        <div style={{ position: "relative", zIndex: 1, display: "flex", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
          <button
            type="button"
            data-testid="agent-zensy-wallet-pill"
            className="ap-glass-pill"
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setCheckoutSheetState({ open: true, mode: "wallet_hub", order: null });
            }}
            style={{
              ...(zensyWallet?.linked
                ? { border: `1px solid ${colors.okText}`, backgroundColor: colors.okBg, color: colors.okText }
                : { ...glassPillFallback, color: colors.text }),
              minHeight: "40px",
              padding: "4px 12px",
              borderRadius: "999px",
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer",
              display: "inline-flex",
              alignItems: "center",
              gap: "6px"
            }}
          >
            <AppetiteIcon name="shield-check" size={15} color={zensyWallet?.linked ? colors.okText : colors.accent} />
            <span>
              {zensyWallet?.linked
                ? `Zensy · ${formatMoneyMinor(zensyWallet.availableToSpendBobMinor)}`
                : "Conectar Zensy"}
            </span>
          </button>
          <button
            type="button"
            data-testid="agent-start-live-call-btn"
            onClick={() => {
              triggerAppetiteHaptic("impactLight");
              setShowLiveCall(true);
            }}
            style={{
              minHeight: "40px",
              padding: "4px 13px",
              borderRadius: "999px",
              border: "none",
              backgroundColor: colors.accent,
              color: colors.accentText,
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer",
              display: "inline-flex",
              alignItems: "center",
              gap: "6px"
            }}
          >
            <AppetiteIcon name="phone" size={15} color={colors.accentText} />
            <span>Llamar a Zensy</span>
          </button>
          <button
            type="button"
            data-testid="agent-share-room-btn"
            className="ap-glass-pill"
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setShowSharedRoomModal(true);
            }}
            style={{
              ...(sharedRoom
                ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.okBg, color: colors.okText }
                : { ...glassPillFallback, color: colors.text }),
              minHeight: "40px",
              padding: "4px 12px",
              borderRadius: "999px",
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer",
              display: "inline-flex",
              alignItems: "center",
              gap: "6px"
            }}
          >
            <AppetiteIcon name="users" size={15} color={sharedRoom ? colors.okText : colors.accent} />
            <span>{sharedRoom ? `Sala en vivo (${sharedRoom.participants.length})` : "Sala compartida"}</span>
          </button>
          {lockedBoardMode && (
            <button
              type="button"
              data-testid="board-wow-playbook-btn"
              aria-expanded={showBoardPlaybook}
              className="ap-glass-pill"
              onClick={() => {
                triggerAppetiteHaptic("selection");
                setShowBoardPlaybook((v) => !v);
                setShowMeetingCatalog(false);
              }}
              style={{
                ...(showBoardPlaybook
                  ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                  : { ...glassPillFallback, color: colors.text }),
                minHeight: "40px",
                padding: "4px 12px",
                borderRadius: "999px",
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer",
                display: "inline-flex",
                alignItems: "center",
                gap: "6px"
              }}
            >
              <AppetiteIcon name="sparkles" size={15} color={showBoardPlaybook ? colors.accentText : colors.accent} />
              <span>Guion Demo (11)</span>
            </button>
          )}
          <button
            type="button"
            data-testid="agent-perks-toggle-btn"
            aria-expanded={showPerksMenu}
            className="ap-glass-pill"
            onClick={() => setShowPerksMenu((v) => !v)}
            style={{
              ...(activePerks.length > 0
                ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                : { ...glassPillFallback, color: colors.text }),
              minHeight: "40px",
              padding: "4px 12px",
              borderRadius: "999px",
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer",
              display: "inline-flex",
              alignItems: "center",
              gap: "6px"
            }}
          >
            <AppetiteIcon name="credit-card" size={15} color={activePerks.length > 0 ? colors.accentText : colors.accent} />
            <span>Mis descuentos{activePerks.length > 0 ? ` (${activePerks.length})` : ""}</span>
          </button>
          <button
            type="button"
            data-testid="agent-toggle-100-catalog-btn"
            aria-expanded={showMeetingCatalog}
            className="ap-glass-pill"
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setShowMeetingCatalog((v) => !v);
            }}
            style={{
              ...(showMeetingCatalog
                ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                : { ...glassPillFallback, color: colors.text }),
              minHeight: "40px",
              padding: "4px 12px",
              borderRadius: "999px",
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer",
              display: "inline-flex",
              alignItems: "center",
              gap: "6px"
            }}
          >
            <AppetiteIcon name="sparkles" size={15} color={showMeetingCatalog ? colors.accentText : colors.accent} />
            <span>100 Ejemplos</span>
          </button>
          {messages.length > 0 && (
            <button
              type="button"
              data-testid="agent-new-chat-btn"
              className="ap-glass-pill"
              onClick={() => {
                reqSeqRef.current += 1;
                busyRef.current = false;
                setBusy(false);
                setMessages([]);
                setShowMeetingCatalog(false);
              }}
              style={{
                ...glassPillFallback,
                minHeight: "40px",
                padding: "4px 12px",
                borderRadius: "999px",
                color: colors.text,
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Nueva consulta
            </button>
          )}
          {!lockedBoardMode && (
          <button
            type="button"
            data-testid="agent-zen-toggle-btn"
            className="ap-glass-pill"
            onClick={onToggleZenMode}
            style={{
              ...glassPillFallback,
              minHeight: "40px",
              padding: "4px 12px",
              borderRadius: "999px",
              color: colors.text,
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {zenMode ? "Ver menú lateral" : "Pantalla completa"}
          </button>
          )}
        </div>
      </HeaderTag>

      <BodyTag style={{ flex: 1, display: "flex", flexDirection: "column", width: "100%" }}>
      {/* Collapsible Bank & Club Discounts Bar (0 card numbers!) */}
      {showPerksMenu && (
        <div
          data-testid="agent-perks-drawer"
          className="ap-glass-inset"
          style={{
            ...glassInsetFallback,
            padding: "12px 20px",
            display: "flex",
            flexWrap: "wrap",
            alignItems: "center",
            gap: "8px"
          }}
        >
          <span style={{ fontSize: "13px", fontWeight: 700, color: colors.text }}>
            Marca los descuentos que usas (sin pedir números de tarjeta):
          </span>
          {PERK_OPTIONS.map((pk) => {
            const on = activePerks.includes(pk.code);
            return (
              <button
                key={pk.code}
                type="button"
                data-testid={`agent-perk-${pk.code}`}
                aria-pressed={on}
                className={on ? undefined : "ap-glass-pill"}
                onClick={() => togglePerk(pk.code)}
                style={{
                  ...(on
                    ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                    : { ...glassPillFallback, color: colors.text }),
                  minHeight: "38px",
                  padding: "6px 14px",
                  borderRadius: "999px",
                  fontSize: "13px",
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
        {sharedRoom && (
          <div
            data-testid="shared-room-presence-bar"
            className="ap-glass-inset"
            style={{
              ...glassInsetFallback,
              padding: "10px 14px",
              borderRadius: "18px",
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              flexWrap: "wrap",
              gap: "8px"
            }}
          >
            <div style={{ display: "flex", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
              <AppetiteBadge tone="success">Sala {sharedRoom.roomId}</AppetiteBadge>
              <span style={{ fontSize: "13px", fontWeight: 700, color: colors.text }}>
                En vivo ({sharedRoom.participants.length}):{" "}
                {sharedRoom.participants.map((p) => p.displayName).join(" · ")}
              </span>
            </div>
            <div style={{ display: "flex", gap: "6px", flexWrap: "wrap" }}>
              <button
                type="button"
                data-testid="shared-room-bar-qr-btn"
                className="ap-glass-pill"
                onClick={() => setShowSharedRoomModal(true)}
                style={{
                  ...glassPillFallback,
                  minHeight: "34px",
                  padding: "4px 12px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Ver QR
              </button>
              <button
                type="button"
                data-testid="shared-room-bar-split-btn"
                className="ap-glass-pill"
                onClick={() => void handleTriggerRoomSplit(false)}
                style={{
                  ...glassPillFallback,
                  minHeight: "34px",
                  padding: "4px 12px",
                  borderRadius: "999px",
                  color: colors.accent,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Vaquita entre presentes
              </button>
            </div>
          </div>
        )}

        {showBoardPlaybook && (
          <BoardWowPlaybookDrawer
            open={showBoardPlaybook}
            onClose={() => setShowBoardPlaybook(false)}
            isGlass={isGlass}
            isMobile={isMobile}
            colors={colors}
            onStartLiveCall={() => setShowLiveCall(true)}
            onOpenSharedRoom={() => setShowSharedRoomModal(true)}
            onRunPrompt={(p) => void sendTurn({ text: p })}
            onLoadSamplePhoto={(k) => void handleLoadSamplePhoto(k)}
            onRunSampleWaQr={(impostor) =>
              void sendTurn({
                text: impostor ? "Verificar QR impostor recibido por WhatsApp" : "Verificar QR oficial IC Norte",
                displayUserText: impostor
                  ? "Probar Escudo Anti-Quishing con QR impostor"
                  : "Verificar QR de IC Norte (Bs 89,50)",
                attachmentKind: "WHATSAPP_QR",
                attachmentPayload: impostor
                  ? "SIMPLEQR|WA-FAKE-99|8500|JUAN_PEREZ_PERSONAL"
                  : SAMPLE_ICNORTE_WA_QR
              })
            }
          />
        )}

        {sharedRoom?.liveSplit && (
          <SharedRoomLiveSplitCard
            split={sharedRoom.liveSplit}
            isGlass={isGlass}
            colors={colors}
            onConfirmMyShare={() => void handleTriggerRoomSplit(true)}
          />
        )}
        {showMeetingCatalog ? (
          /* On-Demand Liquid Glass 100-Example Catalog Sheet (Opened via '100 Ejemplos' or Welcome CTA) */
          <section
            aria-label="Catálogo de 100 ejemplos prácticos por nivel y categoría"
            data-testid="agent-100-prompts-explorer"
            className="ap-glass-card"
            style={{
              ...glassCardFallback,
              position: "relative",
              zIndex: 1,
              width: "100%",
              padding: isMobile ? "16px 14px" : "22px",
              borderRadius: "24px",
              display: "flex",
              flexDirection: "column",
              gap: "14px",
              textAlign: "left",
              minWidth: 0
            }}
          >
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "10px" }}>
              <div>
                <h2 className="ap-text-xl-emphasized" style={{ margin: 0, fontWeight: 800, fontSize: "20px", color: colors.text }}>
                  100 ejemplos prácticos por categoría
                </h2>
                <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
                  Elige un nivel (de básico a avanzado), una categoría o busca un tema. Toca cualquier ejemplo para probarlo.
                </p>
              </div>
              <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
                <AppetiteBadge tone="brand" testId="agent-100-count-badge">
                  {filteredMeetingPrompts.length} / {MEETING_100_PROMPTS.length} casos
                </AppetiteBadge>
                <button
                  type="button"
                  data-testid="agent-close-100-catalog-btn"
                  className="ap-glass-pill"
                  onClick={() => setShowMeetingCatalog(false)}
                  style={{
                    ...glassPillFallback,
                    minHeight: "38px",
                    padding: "6px 14px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "13px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Volver
                </button>
              </div>
            </div>

            {/* 5-Stage User Journey Pills */}
            <div role="group" aria-label="Nivel de usuario en el recorrido" style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
              <button
                type="button"
                data-testid="agent-journey-ALL"
                aria-pressed={selectedJourneyLevel === "ALL"}
                className={selectedJourneyLevel === "ALL" ? undefined : "ap-glass-pill"}
                onClick={() => setSelectedJourneyLevel("ALL")}
                style={{
                  ...(selectedJourneyLevel === "ALL"
                    ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                    : { ...glassPillFallback, color: colors.text }),
                  minHeight: "36px",
                  padding: "4px 12px",
                  borderRadius: "999px",
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Todos los niveles (100)
              </button>
              {MEETING_JOURNEY_LEVELS.map((lv) => {
                const active = selectedJourneyLevel === lv.level;
                return (
                  <button
                    key={lv.level}
                    type="button"
                    data-testid={`agent-journey-L${lv.level}`}
                    aria-pressed={active}
                    className={active ? undefined : "ap-glass-pill"}
                    onClick={() => setSelectedJourneyLevel(lv.level)}
                    style={{
                      ...(active
                        ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                        : { ...glassPillFallback, color: colors.text }),
                      minHeight: "36px",
                      padding: "4px 12px",
                      borderRadius: "999px",
                      fontSize: "12px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    {lv.shortLabel}
                  </button>
                );
              })}
            </div>

            {selectedJourneyLevel !== "ALL" && (
              <div className="ap-glass-inset" style={{ ...glassInsetFallback, padding: "10px 12px", borderRadius: "12px", fontSize: "13px", color: colors.text }}>
                <strong>{MEETING_JOURNEY_LEVELS.find((l) => l.level === selectedJourneyLevel)?.titleEs}:</strong>{" "}
                {MEETING_JOURNEY_LEVELS.find((l) => l.level === selectedJourneyLevel)?.subtitleEs}
              </div>
            )}

            {/* 10 Domain Categories Filter Chips */}
            <div role="group" aria-label="Categorías de casos prácticos" style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
              <button
                type="button"
                data-testid="agent-cat-ALL"
                aria-pressed={selectedCategory === "ALL"}
                className={selectedCategory === "ALL" ? undefined : "ap-glass-pill"}
                onClick={() => setSelectedCategory("ALL")}
                style={{
                  ...(selectedCategory === "ALL"
                    ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                    : { ...glassPillFallback, color: colors.text }),
                  minHeight: "36px",
                  padding: "4px 12px",
                  borderRadius: "999px",
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Todas (10 categorías)
              </button>
              {MEETING_CATEGORIES.map((cat) => {
                const active = selectedCategory === cat.id;
                return (
                  <button
                    key={cat.id}
                    type="button"
                    data-testid={`agent-cat-${cat.id}`}
                    aria-pressed={active}
                    className={active ? undefined : "ap-glass-pill"}
                    onClick={() => setSelectedCategory(cat.id)}
                    style={{
                      ...(active
                        ? { border: `1px solid ${colors.accent}`, backgroundColor: colors.accent, color: colors.accentText }
                        : { ...glassPillFallback, color: colors.text }),
                      minHeight: "36px",
                      padding: "4px 12px",
                      borderRadius: "999px",
                      fontSize: "12px",
                      fontWeight: 700,
                      cursor: "pointer",
                      display: "inline-flex",
                      alignItems: "center",
                      gap: "5px"
                    }}
                  >
                    <AppetiteIcon name={cat.icon} size={13} color={active ? colors.accentText : colors.accent} />
                    <span>{cat.shortLabelEs} (10)</span>
                  </button>
                );
              })}
            </div>

            {/* Search Input across 100 prompts */}
            <div style={{ display: "flex", gap: "8px", alignItems: "center", flexWrap: "wrap" }}>
              <label htmlFor="agent-100-search" style={{ position: "absolute", left: "-9999px" }}>
                Buscar entre los 100 ejemplos
              </label>
              <input
                id="agent-100-search"
                data-testid="agent-100-search-input"
                type="text"
                value={catalogSearch}
                onChange={(e) => setCatalogSearch(e.target.value)}
                placeholder="Buscar ejemplo: Yango, PedidosYa, mercado, cuotas, luz, farmacia..."
                className="ap-glass-inset"
                style={{
                  ...glassInsetFallback,
                  flex: "1 1 200px",
                  minWidth: 0,
                  minHeight: "42px",
                  padding: "8px 14px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "14px"
                }}
              />
              {(selectedJourneyLevel !== "ALL" || selectedCategory !== "ALL" || catalogSearch.trim()) && (
                <button
                  type="button"
                  className="ap-glass-pill"
                  onClick={() => {
                    setSelectedJourneyLevel("ALL");
                    setSelectedCategory("ALL");
                    setCatalogSearch("");
                  }}
                  style={{
                    ...glassPillFallback,
                    minHeight: "40px",
                    padding: "6px 14px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "13px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Limpiar filtros
                </button>
              )}
            </div>

            {/* Filtered Prompt Cards Grid */}
            <div
              data-testid="agent-100-prompts-grid"
              style={{
                display: "grid",
                gridTemplateColumns: isMobile ? "1fr" : "repeat(2, minmax(0, 1fr))",
                gap: "10px",
                maxHeight: isMobile ? "440px" : "500px",
                overflowY: "auto",
                paddingRight: "2px"
              }}
            >
              {filteredMeetingPrompts.map((ex) => (
                <button
                  key={ex.id}
                  type="button"
                  disabled={busy}
                  data-testid={`agent-demo-prompt-${ex.id}`}
                  className="ap-glass-inset"
                  onClick={() => {
                    triggerAppetiteHaptic("impactLight");
                    setShowMeetingCatalog(false);
                    void sendTurn({ text: ex.promptEs });
                  }}
                  style={{
                    ...glassInsetFallback,
                    padding: "13px 14px",
                    borderRadius: "16px",
                    color: colors.text,
                    textAlign: "left",
                    cursor: "pointer",
                    display: "flex",
                    flexDirection: "column",
                    gap: "5px",
                    minWidth: 0
                  }}
                >
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "6px", flexWrap: "wrap" }}>
                    <span style={{ fontSize: "12px", fontWeight: 800, color: colors.accent }}>
                      {ex.code} · Nivel {ex.level}
                    </span>
                    <span style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                      {ex.badgeEs}
                    </span>
                  </div>
                  <strong style={{ fontSize: "14px", lineHeight: 1.35, overflowWrap: "anywhere" }}>{ex.titleEs}</strong>
                  <span style={{ fontSize: "12px", color: colors.muted, lineHeight: 1.4, overflowWrap: "anywhere" }}>
                    {ex.whyWowEs}
                  </span>
                </button>
              ))}
            </div>
          </section>
        ) : messages.length === 0 ? (
          /* Serene, Senior-Friendly Liquid Glass Welcome Screen (4 Clear Cards — Zero Clutter) */
          <div
            data-testid="agent-empty-state"
            style={{
              position: "relative",
              margin: "auto 0",
              display: "flex",
              flexDirection: "column",
              alignItems: "center",
              textAlign: "center",
              gap: "18px",
              padding: "24px 6px",
              borderRadius: "28px"
            }}
          >
            <AppetiteBrandBackdrop compact />
            <div
              aria-hidden="true"
              style={{
                position: "relative",
                zIndex: 1,
                width: "56px",
                height: "56px",
                borderRadius: "18px",
                backgroundColor: "var(--ap-brand-solid-fill, #C80053)",
                color: "#FFFFFF",
                display: "inline-flex",
                alignItems: "center",
                justifyContent: "center",
                boxShadow: "0 12px 28px -8px rgba(176, 0, 72, 0.45)"
              }}
            >
              <AppetiteIcon name="Icon / Animated / sparkles-twinkle" size={26} color="#FFFFFF" />
            </div>

            <div style={{ position: "relative", zIndex: 1, display: "flex", flexDirection: "column", gap: "6px", alignItems: "center" }}>
              <h2
                className="ap-text-3xl-emphasized"
                style={{
                  margin: 0,
                  fontSize: isMobile ? "24px" : "30px",
                  fontWeight: 700,
                  letterSpacing: "-0.02em",
                  color: colors.text
                }}
              >
                ¿Qué necesitas resolver hoy?
              </h2>
              <p style={{ margin: 0, fontSize: "15px", color: colors.muted, maxWidth: "580px", lineHeight: 1.5 }}>
                {availableMinor !== null ? `Tienes ${formatMoneyMinor(availableMinor)} disponibles hoy. ` : ""}
                Compara súper y farmacias, arma el menú semanal o sube una foto para buscar perfumes, sillas para tu sala o regalos de amigo secreto.
              </p>
            </div>

            {/* 6 Spacious Liquid Glass Primary Cards (Easy for Anyone 50+ to Read and Tap) */}
            <div
              style={{
                position: "relative",
                zIndex: 1,
                width: "100%",
                display: "grid",
                gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                gap: "12px",
                textAlign: "left"
              }}
            >
              {[
                {
                  id: "starter-hybrid",
                  icon: "shopping-cart",
                  title: "Comparar mi lista de súper y farmacia",
                  sub: "Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market, Farmacorp y Chávez en una sola tabla.",
                  prompt: "Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black, 1 ibuprofeno y 1 bloqueador solar, hazme la lista comparativa y carrito listo"
                },
                {
                  id: "starter-weekly-menu",
                  icon: "calendar",
                  title: "Menú familiar para la semana",
                  sub: "Comidas para 7 días (4 personas) ajustadas a Bs 1.500 con súper, feria y delivery.",
                  prompt: "Ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos"
                },
                {
                  id: "starter-perfume-match",
                  icon: "sparkles",
                  title: "Perfumes parecidos (foto o nombre)",
                  sub: "Sube la foto de tu perfume o cuéntame el aroma · Cosmet y Dismac.",
                  prompt: "Quisiera ver perfumes parecidos a Sauvage cítrico amaderado fresco en Cosmet y Dismac"
                },
                {
                  id: "starter-room-decor",
                  icon: "home",
                  title: "Sillas y decoración para mi sala",
                  sub: "Sube foto de tu espacio o dime los tonos · Casaideas, Multicenter y Dismac.",
                  prompt: "Quisiera sillas que combinen con mi sala de tonos beige, madera clara y estilo cálido en Casaideas, Multicenter y Dismac"
                },
                {
                  id: "starter-secret-santa",
                  icon: "gift",
                  title: "Amigo secreto o regalo con tope",
                  sub: "Dime qué le gusta y cuánto quieres gastar · Casaideas, Cosmet, Multicenter y Dismac.",
                  prompt: "Tengo que jugar amigo secreto, le gusta el café de especialidad, leer, las plantas y cosas minimalistas para su escritorio, tengo 250 bolivianos"
                },
                {
                  id: "starter-churrasco",
                  icon: "flame",
                  title: "Churrasco o comida en grupo",
                  sub: "Calcula qué comprar para 10 personas (tope Bs 650) y cuánto pone cada uno.",
                  prompt: "Churrasco para 10 personas máximo 650 Bs"
                }
              ].map((st) => (
                <button
                  key={st.id}
                  type="button"
                  disabled={busy}
                  data-testid={`agent-${st.id}`}
                  className="ap-glass-card"
                  onClick={() => {
                    triggerAppetiteHaptic("impactLight");
                    void sendTurn({ text: st.prompt });
                  }}
                  style={{
                    ...glassCardFallback,
                    padding: "18px",
                    borderRadius: "22px",
                    color: colors.text,
                    textAlign: "left",
                    cursor: "pointer",
                    display: "flex",
                    alignItems: "flex-start",
                    gap: "14px",
                    minWidth: 0
                  }}
                >
                  <span
                    aria-hidden="true"
                    className="ap-glass-pill"
                    style={{
                      ...glassPillFallback,
                      width: "40px",
                      height: "40px",
                      borderRadius: "12px",
                      display: "inline-flex",
                      alignItems: "center",
                      justifyContent: "center",
                      flexShrink: 0
                    }}
                  >
                    <AppetiteIcon name={st.icon} size={20} color={colors.accent} />
                  </span>
                  <span style={{ display: "flex", flexDirection: "column", gap: "4px", minWidth: 0 }}>
                    <span style={{ fontSize: "16px", fontWeight: 700, lineHeight: 1.3, overflowWrap: "anywhere" }}>{st.title}</span>
                    <span style={{ fontSize: "13px", color: colors.muted, lineHeight: 1.4, overflowWrap: "anywhere" }}>{st.sub}</span>
                  </span>
                </button>
              ))}
            </div>

            {/* Calm Secondary Row: Vale Hipermaxi, Precios que subieron & 100 Ejemplos Modal Trigger */}
            <div
              style={{
                position: "relative",
                zIndex: 1,
                width: "100%",
                display: "flex",
                flexWrap: "wrap",
                justifyContent: "center",
                gap: "8px"
              }}
            >
              <button
                type="button"
                disabled={busy}
                data-testid="agent-welcome-upload-photo-btn"
                className="ap-glass-pill"
                onClick={() => photoRef.current?.click()}
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="camera" size={15} color={colors.accent} />
                <span>Subir foto de perfume o sala</span>
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-starter-egx-hogar"
                className="ap-glass-pill"
                onClick={() => void handleLoadSamplePhoto("hogar", true)}
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="wrench" size={15} color={colors.accent} />
                <span>Reparación en casa con foto (egXservicios)</span>
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-starter-direct-wa"
                className="ap-glass-pill"
                onClick={() =>
                  void sendTurn({
                    text: "Quiero pedir un combo familiar de pollo a la brasa para 4 por WhatsApp directo sin comisión de app y compararlo con PedidosYa y moto Yango Delivery"
                  })
                }
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="shield-check" size={15} color={colors.accent} />
                <span>Delivery WhatsApp 0% + Escudo QR</span>
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-starter-office-pension"
                className="ap-glass-pill"
                onClick={() =>
                  void sendTurn({
                    text: "Armemos el pedido de almuerzo de pensión para la oficina, somos 6 compañeros con 1 solo pedido y 1 solo QR"
                  })
                }
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="users" size={15} color={colors.accent} />
                <span>Almuerzo de Oficina (1 solo QR)</span>
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-starter-beverage-zone"
                className="ap-glass-pill"
                onClick={() =>
                  void sendTurn({
                    text: "Quiero pedir bebidas por delivery comparando PedidosYa Market, licorerías, Yango y supermercado cercano según mi zona"
                  })
                }
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="sparkles" size={15} color={colors.accent} />
                <span>Bebidas &amp; Licorería por Zona</span>
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-starter-hipervale"
                className="ap-glass-pill"
                onClick={() => void sendTurn({ text: "Programa 4 Hipervales semanales por Bs 1400 para Mamá" })}
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="ticket" size={15} color={colors.accent} />
                <span>Enviar Vale Hipermaxi a un familiar</span>
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-starter-inflation"
                className="ap-glass-pill"
                onClick={() => void sendTurn({ text: "Cómo está la inflación de mi canasta" })}
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="trending-up" size={15} color={colors.accent} />
                <span>Ver qué productos subieron de precio</span>
              </button>
              <button
                type="button"
                data-testid="agent-open-100-ideas-btn"
                className="ap-glass-pill"
                onClick={() => {
                  triggerAppetiteHaptic("selection");
                  setShowMeetingCatalog(true);
                }}
                style={{
                  ...glassPillFallback,
                  minHeight: "42px",
                  padding: "8px 15px",
                  borderRadius: "999px",
                  color: colors.accent,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "6px"
                }}
              >
                <AppetiteIcon name="sparkles" size={15} color={colors.accent} />
                <span>Ver 100 ideas por categoría</span>
              </button>
            </div>
          </div>
        ) : (
          /* Clean Multi-Turn Liquid Glass Conversation Thread */
          messages.map((msg, idx) => {
            const isLatestAgent = msg.role === "agent" && idx === messages.length - 1;
            const turn = msg.turn;

            if (msg.role === "system") {
              return (
                <div key={msg.id} style={{ display: "flex", justifyContent: "center" }}>
                  <div
                    className="ap-glass-pill"
                    style={{
                      ...glassPillFallback,
                      padding: "6px 14px",
                      borderRadius: "999px",
                      fontSize: "12px",
                      fontWeight: 600,
                      color: colors.muted,
                      textAlign: "center"
                    }}
                  >
                    {msg.text}
                  </div>
                </div>
              );
            }

            if (msg.role === "user") {
              return (
                <div key={msg.id} style={{ display: "flex", justifyContent: "flex-end" }}>
                  <div
                    style={{
                      maxWidth: "82%",
                      padding: "12px 18px",
                      borderRadius: "20px 20px 6px 20px",
                      backgroundColor: colors.accent,
                      color: colors.accentText,
                      fontSize: "15px",
                      fontWeight: 600,
                      lineHeight: 1.45,
                      display: "flex",
                      flexDirection: "column",
                      gap: "6px",
                      boxShadow: isGlass ? "0 10px 24px -8px rgba(176, 0, 72, 0.38)" : undefined
                    }}
                  >
                    {msg.senderName && (
                      <span style={{ fontSize: "11px", fontWeight: 800, letterSpacing: "0.02em" }}>
                        {msg.senderName} ({msg.senderInitials || "9C"})
                      </span>
                    )}
                    {msg.imagePreviewUrl && (
                      <img
                        src={msg.imagePreviewUrl}
                        alt="Foto enviada por el usuario"
                        style={{
                          width: "140px",
                          maxWidth: "100%",
                          height: "104px",
                          objectFit: "cover",
                          borderRadius: "12px",
                          border: "1px solid rgba(255,255,255,0.35)"
                        }}
                      />
                    )}
                    <span>{msg.text}</span>
                  </div>
                </div>
              );
            }

            return (
              <div key={msg.id} style={{ display: "flex", flexDirection: "column", gap: "12px", alignItems: "flex-start" }}>
                {/* Warm, Plain-Spanish Liquid Glass Assistant Bubble */}
                <div
                  data-testid={isLatestAgent ? "agent-latest-reply" : undefined}
                  className="ap-glass-card"
                  style={{
                    ...glassCardFallback,
                    maxWidth: "96%",
                    padding: "15px 18px",
                    borderRadius: "8px 22px 22px 22px",
                    fontSize: "15px",
                    lineHeight: 1.55,
                    color: colors.text
                  }}
                >
                  {turn?.appliedPatchesEs && turn.appliedPatchesEs.length > 0 && (
                    <div data-testid="agent-patch-diffs" style={{ display: "flex", flexWrap: "wrap", gap: "6px", marginBottom: "10px" }}>
                      {turn.appliedPatchesEs.map((d, i) => (
                        <AppetiteBadge key={i} tone="success">
                          {d}
                        </AppetiteBadge>
                      ))}
                    </div>
                  )}
                  <div style={{ whiteSpace: "pre-line" }}>{renderCleanChatProse(msg.text)}</div>
                  {isLatestAgent && (
                    <div style={{ marginTop: "8px", display: "flex", flexWrap: "wrap", gap: "6px", alignItems: "center" }}>
                      <AppetiteBadge tone="neutral" icon="check" testId="agent-engine-badge">
                        Precios verificados en tu ciudad
                      </AppetiteBadge>
                      <button
                        type="button"
                        data-testid="agent-listen-reply-btn"
                        className="ap-glass-pill"
                        onClick={() => void handleListenReply(msg.id, turn?.spokenBriefEs || msg.text)}
                        style={{
                          ...glassPillFallback,
                          minHeight: "32px",
                          padding: "3px 10px",
                          borderRadius: "999px",
                          color: colors.text,
                          fontSize: "12px",
                          fontWeight: 700,
                          cursor: "pointer",
                          display: "inline-flex",
                          alignItems: "center",
                          gap: "5px"
                        }}
                      >
                        <AppetiteIcon name="volume-2" size={13} color={colors.accent} />
                        <span>{speakingMsgId === msg.id ? "Reproduciendo..." : "Escuchar voz"}</span>
                      </button>
                    </div>
                  )}
                </div>

                {/* Inline Card: MEAL_BUDGET_PLAN (Calm Liquid Glass + Interactive Shopping List) */}
                {turn?.cardKind === "MEAL_BUDGET_PLAN" && turn.mealPlan && (
                  <div
                    data-testid="agent-inline-meal-plan-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: isMobile ? "15px" : "20px",
                      borderRadius: "24px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "14px"
                    }}
                  >
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                      <div>
                        <strong style={{ fontSize: "17px", color: colors.text, display: "block" }}>
                          {turn.mealPlan.planTitleEs}
                        </strong>
                        <span style={{ fontSize: "13px", color: colors.muted }}>
                          {turn.mealPlan.daysCount} días · {turn.mealPlan.peopleCount} personas ·{" "}
                          {formatMoneyMinor(turn.mealPlan.perPersonPerDayMinor)} por persona al día
                        </span>
                      </div>
                      <AppetiteBadge tone={turn.mealPlan.budgetSatisfied ? "success" : "warning"}>
                        {turn.mealPlan.remainingBudgetMarginMinor !== null && turn.mealPlan.remainingBudgetMarginMinor !== undefined
                          ? turn.mealPlan.remainingBudgetMarginMinor >= 0
                            ? `Te sobran ${formatMoneyMinor(turn.mealPlan.remainingBudgetMarginMinor)}`
                            : `Supera tu tope por ${formatMoneyMinor(Math.abs(turn.mealPlan.remainingBudgetMarginMinor))}`
                          : formatMoneyMinor(turn.mealPlan.combinedHouseholdTotalMinor)}
                      </AppetiteBadge>
                    </div>

                    {/* Clear 3-Card Budget Summary */}
                    <div
                      style={{
                        display: "grid",
                        gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))",
                        gap: "8px"
                      }}
                    >
                      <div className="ap-glass-inset" style={{ ...glassInsetFallback, padding: "12px 14px", borderRadius: "16px" }}>
                        <span style={{ fontSize: "12px", color: colors.muted, display: "block" }}>Supermercado</span>
                        <strong style={{ fontSize: "18px", color: colors.text }}>
                          {formatMoneyMinor(turn.mealPlan.supermarketEffectiveMinor)}
                        </strong>
                      </div>
                      <div className="ap-glass-inset" style={{ ...glassInsetFallback, padding: "12px 14px", borderRadius: "16px" }}>
                        <span style={{ fontSize: "12px", color: colors.muted, display: "block" }}>
                          {turn.mealPlan.freshMarketEnvelope.enabled ? "Mercado / Feria" : "Crédito fiscal 13% SIAT"}
                        </span>
                        <strong style={{ fontSize: "18px", color: colors.text }}>
                          {formatMoneyMinor(
                            turn.mealPlan.freshMarketEnvelope.enabled
                              ? turn.mealPlan.freshMarketEnvelope.reservedMinor
                              : turn.mealPlan.supermarketSiat13CreditMinor
                          )}
                        </strong>
                      </div>
                      <div className="ap-glass-inset" style={{ ...glassInsetFallback, padding: "12px 14px", borderRadius: "16px" }}>
                        <span style={{ fontSize: "12px", color: colors.muted, display: "block" }}>
                          {turn.mealPlan.deliveryDinnersEnvelope?.enabled
                            ? `Delivery (${turn.mealPlan.deliveryDinnersEnvelope.nightsCount} noches)`
                            : "Total semanal"}
                        </span>
                        <strong style={{ fontSize: "18px", color: colors.accent }}>
                          {formatMoneyMinor(
                            turn.mealPlan.deliveryDinnersEnvelope?.enabled
                              ? turn.mealPlan.deliveryDinnersEnvelope.reservedTotalMinor
                              : turn.mealPlan.combinedHouseholdTotalMinor
                          )}
                        </strong>
                      </div>
                    </div>

                    {/* Budget Breakdown Horizontal Bar */}
                    <AppetiteChartBarHorizontal
                      ariaLabel="Distribución del presupuesto del menú familiar"
                      items={[
                        {
                          label: "Supermercados (con factura)",
                          value: turn.mealPlan.supermarketEffectiveMinor,
                          displayValue: formatMoneyMinor(turn.mealPlan.supermarketEffectiveMinor),
                          highlight: true
                        },
                        ...(turn.mealPlan.freshMarketEnvelope.enabled
                          ? [
                              {
                                label: turn.mealPlan.freshMarketEnvelope.marketNameEs
                                  ? turn.mealPlan.freshMarketEnvelope.marketNameEs.split(" (")[0] ?? "Mercado"
                                  : "Mercado zonal",
                                value: turn.mealPlan.freshMarketEnvelope.reservedMinor,
                                displayValue: formatMoneyMinor(turn.mealPlan.freshMarketEnvelope.reservedMinor),
                                badge: "Editable"
                              }
                            ]
                          : []),
                        ...(turn.mealPlan.deliveryDinnersEnvelope?.enabled
                          ? [
                              {
                                label: `Cenas Delivery (${turn.mealPlan.deliveryDinnersEnvelope.winningPlatformEs})`,
                                value: turn.mealPlan.deliveryDinnersEnvelope.reservedTotalMinor,
                                displayValue: formatMoneyMinor(turn.mealPlan.deliveryDinnersEnvelope.reservedTotalMinor)
                              }
                            ]
                          : []),
                        ...(turn.mealPlan.remainingBudgetMarginMinor && turn.mealPlan.remainingBudgetMarginMinor > 0
                          ? [
                              {
                                label: "Dinero que te sobra",
                                value: turn.mealPlan.remainingBudgetMarginMinor,
                                displayValue: formatMoneyMinor(turn.mealPlan.remainingBudgetMarginMinor),
                                badge: "Ahorro"
                              }
                            ]
                          : [])
                      ]}
                    />

                    {/* 7-Day Readable Bolivian Meal Schedule */}
                    <div
                      data-testid="agent-meal-days-grid"
                      style={{
                        display: "grid",
                        gridTemplateColumns: isMobile ? "1fr" : "repeat(2, minmax(0, 1fr))",
                        gap: "10px"
                      }}
                    >
                      {turn.mealPlan.days.map((day) => (
                        <div
                          key={day.dayIndex}
                          className="ap-glass-inset"
                          style={{
                            ...glassInsetFallback,
                            padding: "12px 14px",
                            borderRadius: "16px",
                            display: "flex",
                            flexDirection: "column",
                            gap: "5px",
                            fontSize: "13px",
                            lineHeight: 1.45,
                            color: colors.text
                          }}
                        >
                          <strong style={{ fontSize: "14px", color: colors.accent }}>{day.dayLabelEs}</strong>
                          <div><strong>Desayuno:</strong> {day.breakfastEs}</div>
                          <div><strong>Almuerzo:</strong> {day.lunchEs}</div>
                          <div><strong>Cena:</strong> {day.dinnerEs}</div>
                        </div>
                      ))}
                    </div>

                    {/* Optional Fresh Market / Feria Envelope (Clean Glass Inset) */}
                    <div
                      data-testid="agent-fresh-market-envelope"
                      className="ap-glass-inset"
                      style={{
                        ...glassInsetFallback,
                        padding: "14px 16px",
                        borderRadius: "18px",
                        color: colors.text,
                        display: "flex",
                        flexDirection: "column",
                        gap: "10px"
                      }}
                    >
                      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                        <strong style={{ fontSize: "15px", color: colors.text }}>
                          {turn.mealPlan.freshMarketEnvelope.envelopeTitleEs}
                        </strong>
                        <button
                          type="button"
                          data-testid="agent-meal-switch-100-super-btn"
                          className="ap-glass-pill"
                          disabled={busy}
                          onClick={() =>
                            void sendTurn({
                              text: turn.mealPlan!.freshMarketEnvelope.enabled
                                ? "Pasa todo el menú 100% a supermercado sin mercado/feria"
                                : "Separa un sobre para frescos de mercado y feria en mi menú"
                            })
                          }
                          style={{
                            ...glassPillFallback,
                            minHeight: "38px",
                            padding: "6px 14px",
                            borderRadius: "999px",
                            color: colors.text,
                            fontSize: "13px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          {turn.mealPlan.freshMarketEnvelope.enabled
                            ? "Comprar todo en Supermercado"
                            : "Volver a separar para feria"}
                        </button>
                      </div>
                      <div style={{ fontSize: "13px", lineHeight: 1.45, color: colors.text }}>
                        {turn.mealPlan.freshMarketEnvelope.enabled && turn.mealPlan.freshMarketEnvelope.marketNameEs && (
                          <div style={{ fontWeight: 700, marginBottom: "2px" }}>
                            Mercado de referencia: {turn.mealPlan.freshMarketEnvelope.marketNameEs}
                          </div>
                        )}
                        {turn.mealPlan.freshMarketEnvelope.priceSourceBadgeEs && (
                          <div style={{ fontSize: "12px", color: colors.muted, marginBottom: "4px" }}>
                            {turn.mealPlan.freshMarketEnvelope.priceSourceBadgeEs}
                          </div>
                        )}
                        {turn.mealPlan.freshMarketEnvelope.guidanceEs}
                      </div>
                      {turn.mealPlan.freshMarketEnvelope.enabled && (
                        <div style={{ display: "flex", flexWrap: "wrap", alignItems: "center", gap: "8px" }}>
                          <span style={{ fontSize: "13px", fontWeight: 700, color: colors.muted }}>Cambiar monto de feria:</span>
                          {[200, 300, 400].map((bob) => (
                            <button
                              key={bob}
                              type="button"
                              disabled={busy}
                              data-testid={`agent-feria-preset-${bob}`}
                              className="ap-glass-pill"
                              onClick={() => void sendTurn({ text: `Ajusta mi sobre de feria a Bs ${bob}` })}
                              style={{
                                ...glassPillFallback,
                                minHeight: "36px",
                                padding: "4px 12px",
                                borderRadius: "999px",
                                color: colors.text,
                                fontSize: "13px",
                                fontWeight: 700,
                                cursor: "pointer"
                              }}
                            >
                              Bs {bob}
                            </button>
                          ))}
                        </div>
                      )}
                      {turn.mealPlan.freshMarketEnvelope.items.length > 0 && (
                        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                          {turn.mealPlan.freshMarketEnvelope.items.map((it, i) => (
                            <span
                              key={i}
                              className="ap-glass-pill"
                              style={{
                                ...glassPillFallback,
                                fontSize: "12px",
                                fontWeight: 600,
                                padding: "4px 10px",
                                borderRadius: "999px",
                                color: colors.text
                              }}
                            >
                              {it.nameEs} · {it.quantityLabelEs} (~{formatMoneyMinor(it.estimatedMinor)})
                            </span>
                          ))}
                        </div>
                      )}
                    </div>

                    {/* Optional PedidosYa / Yango Delivery Dinners Envelope */}
                    <div
                      data-testid="agent-delivery-dinners-envelope"
                      className="ap-glass-inset"
                      style={{
                        ...glassInsetFallback,
                        padding: "14px 16px",
                        borderRadius: "18px",
                        color: colors.text,
                        display: "flex",
                        flexDirection: "column",
                        gap: "10px"
                      }}
                    >
                      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                        <strong style={{ fontSize: "15px" }}>
                          {turn.mealPlan.deliveryDinnersEnvelope?.enabled
                            ? `Cenas sin cocinar (${turn.mealPlan.deliveryDinnersEnvelope.nightsCount} noches · ${turn.mealPlan.deliveryDinnersEnvelope.winningPlatformEs}: ${formatMoneyMinor(turn.mealPlan.deliveryDinnersEnvelope.reservedTotalMinor)})`
                            : "¿Descansar de cocinar viernes y sábado? Agrega PedidosYa o Yango"}
                        </strong>
                        <button
                          type="button"
                          data-testid="agent-meal-toggle-delivery-btn"
                          className={turn.mealPlan.deliveryDinnersEnvelope?.enabled ? "ap-glass-pill" : undefined}
                          disabled={busy}
                          onClick={() =>
                            void sendTurn({
                              text: turn.mealPlan?.deliveryDinnersEnvelope?.enabled
                                ? "Quita las cenas de delivery y vuelve a 100% cenas hechas en casa"
                                : "Incluye 2 cenas viernes y sábado por PedidosYa o Yango sin pasarme del presupuesto"
                            })
                          }
                          style={{
                            ...(turn.mealPlan.deliveryDinnersEnvelope?.enabled
                              ? { ...glassPillFallback, color: colors.text }
                              : { border: "none", backgroundColor: colors.accent, color: colors.accentText }),
                            minHeight: "38px",
                            padding: "6px 14px",
                            borderRadius: "999px",
                            fontSize: "13px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          {turn.mealPlan.deliveryDinnersEnvelope?.enabled
                            ? "Volver a cocinar todas las cenas"
                            : "Incluir 2 cenas PedidosYa / Yango"}
                        </button>
                      </div>
                      {turn.mealPlan.deliveryDinnersEnvelope?.enabled ? (
                        <>
                          <div style={{ fontSize: "13px", color: colors.muted, lineHeight: 1.45 }}>
                            {turn.mealPlan.deliveryDinnersEnvelope.pickupVsAppSavingTipEs}
                          </div>
                          {turn.mealPlan.deliveryDinnersEnvelope.platformQuotes.length > 0 && (
                            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                              {turn.mealPlan.deliveryDinnersEnvelope.platformQuotes.map((q) => (
                                <AppetiteBadge key={q.platformName} tone={q.winner ? "success" : "neutral"}>
                                  {q.platformName}: {formatMoneyMinor(q.totalDeliveredMinor)}/noche (envío {formatMoneyMinor(q.deliveryFeeMinor)})
                                </AppetiteBadge>
                              ))}
                            </div>
                          )}
                        </>
                      ) : (
                        <div style={{ fontSize: "13px", color: colors.muted }}>
                          Puedes reservar viernes y sábado para pedir por Yango Delivery, PedidosYa, PatioService o Yummy dentro de tu mismo presupuesto.
                        </div>
                      )}
                    </div>

                    {/* Interactive Supermarket Checklist + Vale Hipermaxi Button inside Meal Plan */}
                    {turn.basketPlan && (
                      <div style={{ borderTop: `1px solid ${colors.border}`, paddingTop: "12px", display: "flex", flexDirection: "column", gap: "10px" }}>
                        <InteractiveShoppingListCard
                          basketPlan={turn.basketPlan}
                          city={city}
                          activePerks={activePerks}
                          isMobile={isMobile}
                          isGlass={isGlass}
                          colors={colors}
                          busy={busy}
                          embeddedInMealPlan={true}
                          onOpenHipervale={onOpenHipervale}
                          onOpenPharmacySearch={handlePharmacyLookup}
                          onRequestVaquita={() => void sendTurn({ text: "Divídelo en vaquita entre 4 personas" })}
                          onPayWithZensy={openPayWithZensy}
                        />
                        <div>
                          <button
                            type="button"
                            data-testid="agent-meal-hipervale-btn"
                            className="ap-glass-pill"
                            onClick={() => {
                              const hLines = extractHiperLinesFromPlan(turn.basketPlan!);
                              onOpenHipervale(
                                hLines,
                                "optimize",
                                turn.mealPlan!.recommendedHipervaleFaceBob,
                                turn.mealPlan!.supermarketEffectiveMinor
                              );
                            }}
                            style={{
                              ...glassPillFallback,
                              minHeight: "42px",
                              padding: "8px 16px",
                              borderRadius: "999px",
                              color: colors.text,
                              fontSize: "13px",
                              fontWeight: 700,
                              cursor: "pointer",
                              display: "inline-flex",
                              alignItems: "center",
                              gap: "8px"
                            }}
                          >
                            <AppetiteIcon name="ticket" size={16} color={colors.accent} />
                            <span>Cubrir supermercado con Vale Hipermaxi (Bs {turn.mealPlan.recommendedHipervaleFaceBob})</span>
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                )}

                {/* Inline Card: A3 HOME_REPAIR_DIAGNOSIS (elgenioX · egXservicios · egXTurbo · Multicenter) */}
                {turn?.cardKind === "HOME_REPAIR_DIAGNOSIS" && turn.homeRepairPlan && (
                  <div
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: isMobile ? "15px" : "20px",
                      borderRadius: "24px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "14px"
                    }}
                  >
                    <HomeRepairConciergeCard
                      plan={turn.homeRepairPlan}
                      isMobile={isMobile}
                      isGlass={isGlass}
                      colors={colors}
                      onPayWithZensy={openPayWithZensy}
                    />
                  </div>
                )}

                {/* Inline Card: C1 DIRECT_MERCHANT_ORDER (Números Propios WhatsApp 0% + Moto Yango + Escudo QR) */}
                {turn?.cardKind === "DIRECT_MERCHANT_ORDER" && turn.directMerchantOrder && (
                  <div
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: isMobile ? "15px" : "20px",
                      borderRadius: "24px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "14px"
                    }}
                  >
                    <DirectMerchantOrderCard
                      plan={turn.directMerchantOrder}
                      isMobile={isMobile}
                      isGlass={isGlass}
                      colors={colors}
                      onPayWithZensy={openPayWithZensy}
                    />
                  </div>
                )}

                {/* Inline Card: C2 OFFICE_PENSION_ORDER (Almuerzo / Pensión de Oficina -> 1 Solo Pedido y 1 Solo QR) */}
                {turn?.cardKind === "OFFICE_PENSION_ORDER" && turn.officePensionOrder && (
                  <div
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: isMobile ? "15px" : "20px",
                      borderRadius: "24px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "14px"
                    }}
                  >
                    <OfficePensionGroupCard
                      plan={turn.officePensionOrder}
                      isMobile={isMobile}
                      isGlass={isGlass}
                      colors={colors}
                      inSharedRoom={Boolean(sharedRoom)}
                      sharedRoomParticipants={sharedRoom?.participants.map((p) => ({
                        displayName: p.displayName,
                        initials: p.initials
                      }))}
                      onTriggerRoomSplit={sharedRoom ? () => void handleTriggerRoomSplit(false) : undefined}
                      onPayWithZensy={openPayWithZensy}
                    />
                  </div>
                )}

                {/* Inline Card: C3 BEVERAGE_DELIVERY_OPTIMIZER (PedidosYa Market vs. Licorerías vs. Yango + Súper por Zona) */}
                {turn?.cardKind === "BEVERAGE_DELIVERY_OPTIMIZER" && turn.beverageDeliveryPlan && (
                  <div
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: isMobile ? "15px" : "20px",
                      borderRadius: "24px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "14px"
                    }}
                  >
                    <BeverageDeliveryOptimizerCard
                      plan={turn.beverageDeliveryPlan}
                      isMobile={isMobile}
                      isGlass={isGlass}
                      colors={colors}
                      activePerks={activePerks}
                      onPayWithZensy={openPayWithZensy}
                    />
                  </div>
                )}

                {/* Inline Card: LIFESTYLE_CONCIERGE (Casaideas · Cosmet · Multicenter · Dismac) */}
                {turn?.cardKind === "LIFESTYLE_CONCIERGE" && turn.lifestylePlan && (
                  <div
                    data-testid="agent-inline-lifestyle-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: isMobile ? "15px" : "20px",
                      borderRadius: "24px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "14px"
                    }}
                  >
                    <LifestyleConciergeCard
                      plan={turn.lifestylePlan}
                      isMobile={isMobile}
                      isGlass={isGlass}
                      colors={colors}
                      sharedRoomVotes={sharedRoom?.votes}
                      onVoteTarget={sharedRoom ? (k, lbl) => void handleToggleSharedVote(k, lbl) : undefined}
                      onRunFollowUpPrompt={(promptEs, displayUserText) =>
                        void sendTurn({ text: promptEs, displayUserText })
                      }
                      onPayWithZensy={openPayWithZensy}
                    />
                  </div>
                )}

                {/* Inline Card: SCOPE_GUIDANCE */}
                {turn?.cardKind === "SCOPE_GUIDANCE" && turn.scopeGuidanceCapabilitiesEs && turn.scopeGuidanceCapabilitiesEs.length > 0 && (
                  <div
                    data-testid="agent-scope-guidance-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "8px",
                      fontSize: "14px",
                      color: colors.text
                    }}
                  >
                    <strong style={{ fontSize: "15px", color: colors.text }}>
                      En esto te puedo ayudar ahora mismo:
                    </strong>
                    <ul style={{ margin: 0, paddingLeft: "20px", display: "flex", flexDirection: "column", gap: "5px", color: colors.text }}>
                      {turn.scopeGuidanceCapabilitiesEs.map((cap, ci) => (
                        <li key={ci}>{cap}</li>
                      ))}
                    </ul>
                  </div>
                )}

                {/* Interactive Liquid Glass Card: BASKET_PLAN (Checkboxes, Qty Stepper, Fair Store Comparison & Lista Definitiva) */}
                {turn?.cardKind === "BASKET_PLAN" && turn.basketPlan && (
                  <div
                    data-testid="agent-inline-basket-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: isMobile ? "15px" : "20px",
                      borderRadius: "24px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "14px"
                    }}
                  >
                    <InteractiveShoppingListCard
                      basketPlan={turn.basketPlan}
                      city={city}
                      activePerks={activePerks}
                      isMobile={isMobile}
                      isGlass={isGlass}
                      colors={colors}
                      busy={busy}
                      onOpenHipervale={onOpenHipervale}
                      onOpenPharmacySearch={handlePharmacyLookup}
                      onRequestVaquita={() => {
                        if (sharedRoom) {
                          void handleTriggerRoomSplit(false);
                        } else {
                          void sendTurn({ text: "Divídelo en vaquita entre 10 amigos" });
                        }
                      }}
                      onPayWithZensy={openPayWithZensy}
                    />
                  </div>
                )}

                {/* Inline Card: VAQUITA_SPLIT (F-05) */}
                {turn?.cardKind === "VAQUITA_SPLIT" && turn.vaquitaSplit && (
                  <div
                    data-testid="agent-inline-vaquita-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      color: colors.text,
                      display: "flex",
                      flexDirection: "column",
                      gap: "10px"
                    }}
                  >
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                      <strong style={{ fontSize: "16px" }}>
                        {turn.vaquitaSplit.titleEs} — {formatMoneyMinor(turn.vaquitaSplit.baseShareMinor)} por persona
                      </strong>
                      <AppetiteAvatarGroup
                        labels={Array.from(
                          { length: Math.min(12, Math.max(2, turn.vaquitaSplit.participantCount)) },
                          (_, i) => (i === 0 ? "YO" : `A${i}`)
                        )}
                      />
                    </div>
                    <div style={{ fontSize: "13px", color: colors.muted }}>{turn.vaquitaSplit.zeroCustodyNoticeEs}</div>
                    <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
                      <a
                        href={safeHttpsHref(turn.vaquitaSplit.whatsappShareUrl)}
                        target="_blank"
                        rel="noopener noreferrer"
                        onClick={(e) => {
                          e.preventDefault();
                          const copyTxt =
                            `Vaquita Zensy · ${turn.vaquitaSplit!.titleEs}\n` +
                            `Total: ${formatMoneyMinor(turn.vaquitaSplit!.totalAmountMinor)} entre ${turn.vaquitaSplit!.participantCount} personas.\n` +
                            `Cuota por persona: ${formatMoneyMinor(turn.vaquitaSplit!.baseShareMinor)} (directo al organizador, Bs 0,00 custodia).\n` +
                            safeHttpsHref(turn.vaquitaSplit!.whatsappShareUrl);
                          if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                            void navigator.clipboard.writeText(copyTxt);
                          }
                          setCopiedInlineCardId(`vaq_${msg.id}`);
                        }}
                        style={{
                          display: "inline-flex",
                          alignItems: "center",
                          gap: "6px",
                          minHeight: "42px",
                          padding: "8px 16px",
                          borderRadius: "999px",
                          backgroundColor: colors.accent,
                          color: colors.accentText,
                          fontSize: "13px",
                          fontWeight: 700,
                          textDecoration: "none"
                        }}
                      >
                        <AppetiteIcon name="share-2" size={15} color={colors.accentText} />
                        <span>Compartir por WhatsApp</span>
                      </a>
                      {copiedInlineCardId === `vaq_${msg.id}` && (
                        <a
                          href={safeHttpsHref(turn.vaquitaSplit.whatsappShareUrl)}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="ap-glass-pill"
                          style={{
                            ...glassPillFallback,
                            display: "inline-flex",
                            alignItems: "center",
                            minHeight: "38px",
                            padding: "6px 12px",
                            borderRadius: "999px",
                            color: colors.text,
                            fontSize: "12px",
                            fontWeight: 700,
                            textDecoration: "none"
                          }}
                        >
                          Abrir WhatsApp Web
                        </a>
                      )}
                    </div>
                    {copiedInlineCardId === `vaq_${msg.id}` && (
                      <div
                        className="ap-glass-inset"
                        style={{
                          ...glassInsetFallback,
                          padding: "10px 12px",
                          borderRadius: "14px",
                          fontSize: "12px",
                          color: colors.okText,
                          fontWeight: 700
                        }}
                      >
                        Resumen de Vaquita copiado al portapapeles, listo para pegar en el grupo de WhatsApp.
                      </div>
                    )}
                  </div>
                )}

                {/* Inline Card: WHATSAPP_QR_VERIFIED (F-03) */}
                {turn?.cardKind === "WHATSAPP_QR_VERIFIED" && turn.whatsappQrBridge && (
                  <div
                    data-testid="agent-inline-waqr-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      color: colors.text,
                      display: "flex",
                      flexDirection: "column",
                      gap: "10px"
                    }}
                  >
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                      <strong style={{ fontSize: "15px" }}>
                        {turn.whatsappQrBridge.verified
                          ? `QR Verificado: ${turn.whatsappQrBridge.resolvedTitularDestino}`
                          : `QR Bloqueado por seguridad: ${turn.whatsappQrBridge.resolvedTitularDestino}`}
                      </strong>
                      <AppetiteBadge tone={turn.whatsappQrBridge.verified ? "success" : "error"}>
                        {turn.whatsappQrBridge.verified ? "Titular oficial" : "Posible estafa"}
                      </AppetiteBadge>
                    </div>
                    <div style={{ fontSize: "13px", color: colors.muted }}>{turn.whatsappQrBridge.reasonEs}</div>
                    {turn.whatsappQrBridge.verified && (
                      <div
                        className="ap-glass-inset"
                        style={{
                          ...glassInsetFallback,
                          padding: "12px 14px",
                          borderRadius: "16px",
                          display: "flex",
                          alignItems: "center",
                          gap: "14px",
                          flexWrap: "wrap"
                        }}
                      >
                        <div style={{ backgroundColor: "#FFFFFF", padding: "8px", borderRadius: "12px", border: "1px solid rgba(15,23,42,0.12)" }}>
                          <QrCodeSvg
                            payload={`SIMPLEQR|VERIFIED|${turn.whatsappQrBridge.resolvedAmountMinor ?? 0}|${turn.whatsappQrBridge.resolvedTitularDestino}`}
                            sizePx={112}
                            ariaLabel={`Código QR verificado de ${turn.whatsappQrBridge.resolvedTitularDestino}`}
                          />
                        </div>
                        <div style={{ display: "flex", flexDirection: "column", gap: "4px", flex: "1 1 180px" }}>
                          <strong style={{ fontSize: "14px", color: colors.text }}>
                            Titular verificado: {turn.whatsappQrBridge.resolvedTitularDestino}
                          </strong>
                          {typeof turn.whatsappQrBridge.resolvedAmountMinor === "number" && turn.whatsappQrBridge.resolvedAmountMinor > 0 && (
                            <span style={{ fontSize: "15px", fontWeight: 800, color: colors.accent }}>
                              Monto exacto: {formatMoneyMinor(turn.whatsappQrBridge.resolvedAmountMinor)}
                            </span>
                          )}
                          <span style={{ fontSize: "12px", color: colors.muted }}>
                            Aprobado por el Escudo Anti-Quishing · Listo para pagar con biometría o desde tu app bancaria.
                          </span>
                        </div>
                      </div>
                    )}
                    <AppetiteLiveCardSteps
                      title="Revisión de seguridad del QR"
                      steps={[
                        { label: "Leído", state: "done" },
                        { label: "Titular verificado", state: turn.whatsappQrBridge.verified ? "done" : "active" },
                        { label: "Listo para pagar", state: turn.whatsappQrBridge.verified ? "done" : "pending" }
                      ]}
                    />
                    {turn.whatsappQrBridge.verified && (
                      <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                        <button
                          type="button"
                          onClick={() =>
                            openPayWithZensy({
                              originCardKind: "WHATSAPP_QR_VERIFIED",
                              titleEs: `Pago QR Verificado · ${turn.whatsappQrBridge!.resolvedTitularDestino}`,
                              merchantId: turn.whatsappQrBridge!.resolvedTitularDestino.toLowerCase().includes("hipermaxi")
                                ? "hipermaxi"
                                : turn.whatsappQrBridge!.resolvedTitularDestino.toLowerCase().includes("farmacorp")
                                  ? "farmacorp"
                                  : "icnorte",
                              merchantDisplayName: turn.whatsappQrBridge!.resolvedTitularDestino,
                              amountBobMinor: Math.max(100, turn.whatsappQrBridge!.resolvedAmountMinor ?? 8_950)
                            })
                          }
                          style={{
                            minHeight: "42px",
                            padding: "8px 16px",
                            borderRadius: "999px",
                            border: "none",
                            backgroundColor: colors.accent,
                            color: colors.accentText,
                            fontSize: "13px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          Pagar con Zensy
                        </button>
                        {!lockedBoardMode && (
                          <button
                            type="button"
                            className="ap-glass-pill"
                            onClick={onOpenVaultQrs}
                            style={{
                              ...glassPillFallback,
                              minHeight: "42px",
                              padding: "8px 16px",
                              borderRadius: "999px",
                              color: colors.text,
                              fontSize: "13px",
                              fontWeight: 700,
                              cursor: "pointer"
                            }}
                          >
                            Ir a Mis QRs
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                )}

                {/* Inline Card: HIPERVALE_SERIES (F-07) */}
                {turn?.cardKind === "HIPERVALE_SERIES" && turn.hipervaleSeries && (
                  <div
                    data-testid="agent-inline-hvseries-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "10px"
                    }}
                  >
                    <strong style={{ fontSize: "16px", color: colors.text }}>
                      Vales semanales Hipermaxi — {turn.hipervaleSeries.beneficiaryName} ({turn.hipervaleSeries.estimatedTotalUsdFormatted})
                    </strong>
                    <AppetiteWeekStrip
                      slots={turn.hipervaleSeries.tranches.map((tr) => ({
                        badge: tr.labelSuffix,
                        title: `Bs ${tr.faceValueBob}`,
                        subtitle: `${tr.scheduledDateBotIso} · ${tr.status}`,
                        active: tr.weekIndex === 1
                      }))}
                    />
                    <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
                      {turn.hipervaleSeries.tranches[0]?.issuedCard?.whatsappZeroAppShareUrl && (
                        <a
                          href={safeHttpsHref(turn.hipervaleSeries.tranches[0].issuedCard.whatsappZeroAppShareUrl)}
                          target="_blank"
                          rel="noopener noreferrer"
                          onClick={(e) => {
                            e.preventDefault();
                            const tr0 = turn.hipervaleSeries!.tranches[0]!;
                            const copyMsg =
                              `Vale Hipermaxi ${tr0.labelSuffix} (Bs ${tr0.faceValueBob}) para ${turn.hipervaleSeries!.beneficiaryName}\n` +
                              `Código: ${tr0.issuedCard?.maskedCodeDisplay || "Listo en caja"}\n` +
                              safeHttpsHref(tr0.issuedCard?.whatsappZeroAppShareUrl);
                            if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                              void navigator.clipboard.writeText(copyMsg);
                            }
                            setCopiedInlineCardId(`hvs_${msg.id}`);
                          }}
                          style={{
                            display: "inline-flex",
                            alignItems: "center",
                            gap: "6px",
                            width: "fit-content",
                            minHeight: "42px",
                            padding: "8px 16px",
                            borderRadius: "999px",
                            backgroundColor: colors.accent,
                            color: colors.accentText,
                            fontSize: "13px",
                            fontWeight: 700,
                            textDecoration: "none"
                          }}
                        >
                          <AppetiteIcon name="share-2" size={15} color={colors.accentText} />
                          <span>Enviar Vale 1/{turn.hipervaleSeries.tranches.length} por WhatsApp</span>
                        </a>
                      )}
                      {turn.hipervaleSeries.tranches[0]?.issuedCard?.barcodeSvg && (
                        <button
                          type="button"
                          className="ap-glass-pill"
                          onClick={() =>
                            setExpandedSeriesBarcodeId((cur) => (cur === msg.id ? null : msg.id))
                          }
                          style={{
                            ...glassPillFallback,
                            minHeight: "42px",
                            padding: "8px 15px",
                            borderRadius: "999px",
                            color: colors.text,
                            fontSize: "13px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          {expandedSeriesBarcodeId === msg.id
                            ? "Ocultar código de barras"
                            : "Ver código de barras del Vale 1"}
                        </button>
                      )}
                      {!lockedBoardMode && (
                        <button
                          type="button"
                          className="ap-glass-pill"
                          onClick={() =>
                            onOpenHipervale(
                              [],
                              "issue",
                              turn.hipervaleSeries!.tranches[0]?.faceValueBob ?? 350
                            )
                          }
                          style={{
                            ...glassPillFallback,
                            minHeight: "42px",
                            padding: "8px 15px",
                            borderRadius: "999px",
                            color: colors.accent,
                            fontSize: "13px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          Abrir en Modo Caja
                        </button>
                      )}
                    </div>
                    {copiedInlineCardId === `hvs_${msg.id}` && (
                      <div
                        className="ap-glass-inset"
                        style={{
                          ...glassInsetFallback,
                          padding: "10px 12px",
                          borderRadius: "14px",
                          fontSize: "12px",
                          color: colors.okText,
                          fontWeight: 700
                        }}
                      >
                        Vale 1/{turn.hipervaleSeries.tranches.length} copiado al portapapeles, listo para enviar por WhatsApp.
                      </div>
                    )}
                    {expandedSeriesBarcodeId === msg.id && turn.hipervaleSeries.tranches[0]?.issuedCard?.barcodeSvg && (
                      <div
                        className="ap-glass-inset"
                        style={{
                          ...glassInsetFallback,
                          padding: "12px",
                          borderRadius: "16px",
                          display: "flex",
                          flexDirection: "column",
                          gap: "6px"
                        }}
                      >
                        <div style={{ backgroundColor: "#FFFFFF", padding: "10px", borderRadius: "10px", border: "1px solid rgba(15,23,42,0.12)" }}>
                          <img
                            src={`data:image/svg+xml;charset=utf-8,${encodeURIComponent(turn.hipervaleSeries.tranches[0].issuedCard.barcodeSvg)}`}
                            alt={`Código de barras del Vale 1 por Bs ${turn.hipervaleSeries.tranches[0].faceValueBob}`}
                            style={{ maxWidth: "100%", height: "auto", display: "block", margin: "0 auto" }}
                          />
                        </div>
                        <span style={{ fontSize: "12px", color: colors.muted }}>
                          Presenta este código en caja de Hipermaxi · Vale de un solo uso por Bs {turn.hipervaleSeries.tranches[0].faceValueBob}.
                        </span>
                      </div>
                    )}
                  </div>
                )}

                {/* Inline Card: HIPERVALE_OPT (F-06) */}
                {turn?.cardKind === "HIPERVALE_OPT" && turn.hipervaleOpt && (
                  <div
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "12px"
                    }}
                  >
                    <AppetiteChartBullet
                      label={`Vale Hipermaxi de Bs ${turn.hipervaleOpt.voucherFaceBob}`}
                      percent={turn.hipervaleOpt.utilizationBps / 100}
                      targetPercent={95}
                      subtitle={`Cubierto por el vale: ${formatMoneyMinor(turn.hipervaleOpt.coveredByVoucherMinor)} · Diferencia por QR: ${formatMoneyMinor(turn.hipervaleOpt.extraQrDifferenceMinor)}`}
                    />
                    <button
                      type="button"
                      onClick={() => onOpenHipervale(turn.hipervaleOpt!.lines, "issue", turn.hipervaleOpt!.voucherFaceBob)}
                      style={{
                        width: "fit-content",
                        minHeight: "42px",
                        padding: "8px 18px",
                        borderRadius: "999px",
                        border: "none",
                        backgroundColor: colors.accent,
                        color: colors.accentText,
                        fontSize: "13px",
                        fontWeight: 700,
                        cursor: "pointer"
                      }}
                    >
                      Mostrar código de barras en caja
                    </button>
                  </div>
                )}

                {/* Inline Card: INFLATION_REPORT (F-08) */}
                {turn?.cardKind === "INFLATION_REPORT" && turn.inflationReport && (
                  <div
                    data-testid="agent-inline-inflation-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "10px"
                    }}
                  >
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                      <div style={{ fontWeight: 700, fontSize: "15px", display: "inline-flex", alignItems: "center", gap: "6px" }}>
                        <AppetiteIcon name="trending-up" size={16} color={colors.accent} />
                        <span>Cambios de precio en tus compras habituales</span>
                      </div>
                      <div style={{ display: "inline-flex", alignItems: "center", gap: "8px" }}>
                        <AppetiteSparkline
                          points={[100, 101.4, 102.2, 100 + turn.inflationReport.overallInflationBps / 100]}
                          ariaLabel="Tendencia mensual de precios de tu canasta"
                          width={84}
                          height={26}
                        />
                        <AppetiteTrendChip
                          direction={turn.inflationReport.overallInflationBps > 0 ? "up" : turn.inflationReport.overallInflationBps < 0 ? "down" : "flat"}
                          label={`${(turn.inflationReport.overallInflationBps / 100).toFixed(1)}%`}
                        />
                      </div>
                    </div>
                    <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "8px" }}>
                      {turn.inflationReport.stockUpOpportunities.slice(0, 2).map((op, i) => (
                        <div key={i} className="ap-glass-inset" style={{ ...glassInsetFallback, padding: "10px 12px", borderRadius: "14px", fontSize: "13px", color: colors.text }}>
                          <strong>{op.title}</strong> ({op.merchantName})<br />
                          <span style={{ color: colors.muted }}>{op.normalizedUnitLabelEs} · {op.savingNoteEs}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {/* Inline Card: REFILL_RADAR (F-09) */}
                {turn?.cardKind === "REFILL_RADAR" && turn.refillRadar && (
                  <div
                    data-testid="agent-inline-refill-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      display: "flex",
                      flexDirection: "column",
                      gap: "10px"
                    }}
                  >
                    <strong style={{ fontSize: "15px" }}>Recordatorio de botiquín familiar</strong>
                    {turn.refillRadar.items.map((it) => (
                      <div
                        key={it.refillId}
                        className="ap-glass-inset"
                        style={{
                          ...glassInsetFallback,
                          display: "flex",
                          justifyContent: "space-between",
                          alignItems: "center",
                          flexWrap: "wrap",
                          gap: "8px",
                          padding: "10px 12px",
                          borderRadius: "14px",
                          fontSize: "13px",
                          color: colors.text
                        }}
                      >
                        <div>
                          <strong>{it.productQuery}</strong> · {it.actionHintEs}
                        </div>
                        <button
                          type="button"
                          onClick={() => handlePharmacyLookup(it.productQuery)}
                          style={{
                            minHeight: "38px",
                            padding: "6px 14px",
                            borderRadius: "999px",
                            border: "none",
                            backgroundColor: colors.accent,
                            color: colors.accentText,
                            fontSize: "13px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          Ver en farmacia
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                {/* Inline Card: SIAT_FLYWHEEL_REWARD (F-10) */}
                {turn?.cardKind === "SIAT_FLYWHEEL_REWARD" && turn.siatFlywheel && (
                  <div
                    data-testid="agent-inline-siat-flywheel-card"
                    className="ap-glass-card"
                    style={{
                      ...glassCardFallback,
                      width: "100%",
                      padding: "16px 18px",
                      borderRadius: "22px",
                      color: colors.text,
                      display: "flex",
                      flexDirection: "column",
                      gap: "6px"
                    }}
                  >
                    <strong style={{ fontSize: "15px" }}>
                      Factura registrada (+{turn.siatFlywheel.bonusAiTurnsAwarded} consultas gratis · {turn.siatFlywheel.contributedItemsCount} precios de {turn.siatFlywheel.merchantDisplayName})
                    </strong>
                    <div style={{ fontSize: "13px" }}>{turn.siatFlywheel.contributedTitles.join(" · ")}</div>
                    <div style={{ fontSize: "12px", color: colors.muted }}>{turn.siatFlywheel.piiStrippedGuaranteeEs}</div>
                  </div>
                )}

                {/* Contextual Next-Step Options (Never Generic Mockup Pills!) */}
                {isLatestAgent && turn?.suggestedFollowUps && turn.suggestedFollowUps.length > 0 && (
                  <div style={{ display: "flex", flexDirection: "column", gap: "6px", marginTop: "2px", width: "100%" }}>
                    <span style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
                      ¿Qué te gustaría hacer ahora?
                    </span>
                    <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                      {turn.suggestedFollowUps.map((fu, i) => (
                        <button
                          key={i}
                          type="button"
                          data-testid={`agent-followup-${i}`}
                          className="ap-glass-pill"
                          disabled={busy}
                          onClick={() => {
                            const hasRawQrPayload = /SIMPLEQR\||BCB1:/i.test(fu.promptEs);
                            void sendTurn({
                              text: fu.promptEs,
                              displayUserText: hasRawQrPayload ? fu.labelEs : undefined
                            });
                          }}
                          style={{
                            ...glassPillFallback,
                            minHeight: "40px",
                            padding: "7px 14px",
                            borderRadius: "999px",
                            color: colors.text,
                            fontSize: "13px",
                            fontWeight: 600,
                            cursor: "pointer"
                          }}
                        >
                          {fu.labelEs}
                        </button>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            );
          })
        )}

        {busy && <AppetiteTypingIndicator label="Buscando las mejores opciones en tu ciudad…" />}
        <div ref={endRef} />
      </div>

      {/* Sticky Bottom Floating Liquid Glass Composer */}
      <div
        style={{
          position: "sticky",
          bottom: 0,
          zIndex: 25,
          width: "100%",
          backgroundColor: isGlass ? "transparent" : colors.bg,
          borderTop: isGlass ? "none" : `1px solid ${colors.border}`,
          padding: isMobile ? "8px 10px 12px" : "10px 20px 16px"
        }}
      >
        <div style={{ maxWidth: "780px", margin: "0 auto", display: "flex", flexDirection: "column", gap: "8px" }}>
          {showToolsTray && (
            <div
              data-testid="agent-tools-tray"
              className="ap-glass-card"
              style={{
                ...glassCardFallback,
                display: "flex",
                flexWrap: "wrap",
                gap: "8px",
                padding: "12px",
                borderRadius: "20px"
              }}
            >
              <button
                type="button"
                className="ap-glass-pill"
                onClick={() => photoRef.current?.click()}
                style={{ ...glassPillFallback, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
              >
                Subir foto (perfume, sala o lista)
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-demo-photo-sala"
                className="ap-glass-pill"
                onClick={() => void handleLoadSamplePhoto("sala", true)}
                style={{ ...glassPillFallback, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.accent, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
              >
                Probar con foto real de sala
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-demo-photo-perfume"
                className="ap-glass-pill"
                onClick={() => void handleLoadSamplePhoto("perfume", true)}
                style={{ ...glassPillFallback, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.accent, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
              >
                Probar con foto real de perfume
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-demo-photo-hogar"
                className="ap-glass-pill"
                onClick={() => void handleLoadSamplePhoto("hogar", true)}
                style={{ ...glassPillFallback, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.accent, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
              >
                Probar foto fuga hogar (egXservicios)
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-waqr-icnorte"
                className="ap-glass-pill"
                onClick={() =>
                  void sendTurn({
                    text: "Verificar QR recibido de IC Norte por WhatsApp",
                    displayUserText: "Verificar QR de IC Norte (Bs 89,50)",
                    attachmentKind: "WHATSAPP_QR",
                    attachmentPayload: SAMPLE_ICNORTE_WA_QR
                  })
                }
                style={{ ...glassPillFallback, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
              >
                Revisar QR de WhatsApp (IC Norte)
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-siat-xml"
                className="ap-glass-pill"
                onClick={() =>
                  void sendTurn({
                    text: "Aportar factura SIAT XML de Hipermaxi (0% PII)",
                    displayUserText: "Subir factura electrónica de Hipermaxi",
                    attachmentKind: "SIAT_XML",
                    attachmentPayload: SAMPLE_SIAT_SUPER_XML
                  })
                }
                style={{ ...glassPillFallback, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
              >
                Subir factura electrónica
              </button>
              <button
                type="button"
                disabled={busy}
                data-testid="agent-tool-refills"
                className="ap-glass-pill"
                onClick={() => void sendTurn({ text: "Revisar mi botiquín crónico familiar 28 días" })}
                style={{ ...glassPillFallback, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
              >
                Revisar botiquín del mes
              </button>
            </div>
          )}

          <input
            ref={photoRef}
            type="file"
            accept="image/*"
            data-testid="agent-photo-file-input"
            aria-label="Adjuntar foto de perfume, sala, lista o receta"
            style={{ display: "none" }}
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (f) handlePhotoFile(f);
              e.target.value = "";
            }}
          />

          {pendingPhoto && (
            <div
              data-testid="agent-staged-photo-preview"
              className="ap-glass-card"
              style={{
                ...glassCardFallback,
                padding: "12px 14px",
                borderRadius: "20px",
                display: "flex",
                flexDirection: "column",
                gap: "10px"
              }}
            >
              <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: "10px" }}>
                <div style={{ display: "flex", alignItems: "center", gap: "10px", minWidth: 0 }}>
                  <img
                    src={pendingPhoto.dataUrl}
                    alt={`Vista previa de ${pendingPhoto.name}`}
                    style={{
                      width: "48px",
                      height: "48px",
                      borderRadius: "12px",
                      objectFit: "cover",
                      border: `1px solid ${colors.border}`,
                      flexShrink: 0
                    }}
                  />
                  <div style={{ display: "flex", flexDirection: "column", minWidth: 0 }}>
                    <strong style={{ fontSize: "13px", color: colors.text, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                      Foto lista: {pendingPhoto.name}
                    </strong>
                    <span style={{ fontSize: "12px", color: colors.muted }}>
                      Escribe abajo qué buscas con esta foto o toca una opción rápida:
                    </span>
                  </div>
                </div>
                <button
                  type="button"
                  data-testid="agent-clear-staged-photo-btn"
                  className="ap-glass-pill"
                  onClick={() => setPendingPhoto(null)}
                  style={{
                    ...glassPillFallback,
                    minHeight: "34px",
                    padding: "4px 12px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer",
                    flexShrink: 0
                  }}
                >
                  Quitar
                </button>
              </div>
              <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                <button
                  type="button"
                  disabled={busy}
                  data-testid="agent-photo-chip-perfume"
                  className="ap-glass-pill"
                  onClick={() =>
                    void sendTurn({
                      text: "Quisiera ver perfumes parecidos a este",
                      imageDataUrl: pendingPhoto.dataUrl,
                      imagePreviewUrl: pendingPhoto.dataUrl,
                      attachmentKind: "VISUAL_CONCIERGE"
                    })
                  }
                  style={{
                    ...glassPillFallback,
                    minHeight: "36px",
                    padding: "5px 12px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Ver perfumes parecidos a este
                </button>
                <button
                  type="button"
                  disabled={busy}
                  data-testid="agent-photo-chip-room"
                  className="ap-glass-pill"
                  onClick={() =>
                    void sendTurn({
                      text: "Quisiera sillas que combinen con mi sala",
                      imageDataUrl: pendingPhoto.dataUrl,
                      imagePreviewUrl: pendingPhoto.dataUrl,
                      attachmentKind: "VISUAL_CONCIERGE"
                    })
                  }
                  style={{
                    ...glassPillFallback,
                    minHeight: "36px",
                    padding: "5px 12px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Sillas que combinen con mi sala
                </button>
                <button
                  type="button"
                  disabled={busy}
                  data-testid="agent-photo-chip-hogar"
                  className="ap-glass-pill"
                  onClick={() =>
                    void sendTurn({
                      text: "Diagnosticar esta fuga o falla del hogar y cotizar repuesto + técnico egXservicios",
                      imageDataUrl: pendingPhoto.dataUrl,
                      imagePreviewUrl: pendingPhoto.dataUrl,
                      attachmentKind: "HOME_REPAIR"
                    })
                  }
                  style={{
                    ...glassPillFallback,
                    minHeight: "36px",
                    padding: "5px 12px",
                    borderRadius: "999px",
                    color: colors.accent,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Diagnosticar falla hogar (egXservicios)
                </button>
                <button
                  type="button"
                  disabled={busy}
                  data-testid="agent-photo-chip-list"
                  className="ap-glass-pill"
                  onClick={() =>
                    void sendTurn({
                      text: "Leer lista de compras de esta foto",
                      imageDataUrl: pendingPhoto.dataUrl,
                      imagePreviewUrl: pendingPhoto.dataUrl,
                      attachmentKind: "PHOTO_LIST"
                    })
                  }
                  style={{
                    ...glassPillFallback,
                    minHeight: "36px",
                    padding: "5px 12px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Leer lista de compras
                </button>
              </div>
            </div>
          )}

          {recording && (
            <AppetiteVoiceWaveform
              elapsedLabel="Escuchando tu voz..."
              onStop={() => void handleVoiceToggle()}
            />
          )}

          <form
            onSubmit={(e) => {
              e.preventDefault();
              triggerAppetiteHaptic("impactLight");
              if (pendingPhoto) {
                const msgText = input.trim() || "Analiza esta foto y recomiéndame opciones";
                void sendTurn({
                  text: msgText,
                  imageDataUrl: pendingPhoto.dataUrl,
                  imagePreviewUrl: pendingPhoto.dataUrl,
                  attachmentKind: "VISUAL_CONCIERGE"
                });
                return;
              }
              void sendTurn({ text: input });
            }}
            style={{
              position: "relative",
              display: "flex",
              alignItems: "center",
              gap: "8px",
              padding: "8px 10px",
              borderRadius: "28px",
              border: `${colors.borderWidth} solid ${isGlass ? "rgba(255,255,255,0.75)" : colors.border}`,
              backgroundColor: isGlass ? "transparent" : colors.panel,
              boxShadow: platform === "android" && theme !== "sunlight" ? "var(--ap-drop-shadow-sm)" : undefined
            }}
          >
            <AppetiteGlassLayer variant="tinted" borderRadius="28px" />
            <button
              type="button"
              data-testid="agent-tools-btn"
              aria-label="Más opciones: revisar QR, factura o botiquín"
              aria-expanded={showToolsTray}
              onClick={() => setShowToolsTray((v) => !v)}
              style={{
                position: "relative",
                zIndex: 1,
                minWidth: "42px",
                minHeight: "42px",
                borderRadius: "999px",
                border: `1px solid ${colors.border}`,
                backgroundColor: showToolsTray ? colors.accent : "transparent",
                color: showToolsTray ? colors.accentText : colors.text,
                display: "inline-flex",
                alignItems: "center",
                justifyContent: "center",
                cursor: "pointer"
              }}
            >
              <AppetiteIcon name="plus" size={18} color={showToolsTray ? colors.accentText : colors.text} />
            </button>
            <button
              type="button"
              data-testid="agent-attach-photo-btn"
              aria-label="Subir foto de perfume, sala o lista"
              onClick={() => photoRef.current?.click()}
              style={{
                position: "relative",
                zIndex: 1,
                minWidth: "42px",
                minHeight: "42px",
                borderRadius: "999px",
                border: `1px solid ${pendingPhoto ? colors.accent : colors.border}`,
                backgroundColor: pendingPhoto ? colors.accent : "transparent",
                color: pendingPhoto ? colors.accentText : colors.text,
                display: "inline-flex",
                alignItems: "center",
                justifyContent: "center",
                cursor: "pointer"
              }}
            >
              <AppetiteIcon name="camera" size={18} color={pendingPhoto ? colors.accentText : colors.text} />
            </button>
            <label htmlFor="agent-chat-input" style={{ position: "absolute", left: "-9999px" }}>
              Escribe lo que necesitas comprar o consultar
            </label>
            <input
              id="agent-chat-input"
              data-testid="agent-chat-input"
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder={
                pendingPhoto
                  ? "Ej: Quisiera perfumes parecidos a este o sillas para mi sala..."
                  : "Escribe qué quieres comprar, regalar o consultar..."
              }
              style={{
                position: "relative",
                zIndex: 1,
                flex: 1,
                minHeight: "42px",
                border: "none",
                borderRadius: "8px",
                padding: "0 8px",
                backgroundColor: "transparent",
                color: colors.text,
                fontSize: "15px",
                minWidth: 0
              }}
            />
            <button
              type="button"
              data-testid="agent-chat-voice-btn"
              aria-label={recording ? "Detener voz" : "Hablar por micrófono"}
              onClick={() => void handleVoiceToggle()}
              style={{
                position: "relative",
                zIndex: 1,
                minWidth: "42px",
                minHeight: "42px",
                borderRadius: "999px",
                border: `1px solid ${recording ? "#DC2626" : colors.border}`,
                backgroundColor: recording ? "#FEE2E2" : "transparent",
                color: recording ? "#991B1B" : colors.text,
                display: "inline-flex",
                alignItems: "center",
                justifyContent: "center",
                cursor: "pointer"
              }}
            >
              <AppetiteIcon name={recording ? "square" : "mic"} size={17} color={recording ? "#991B1B" : colors.text} />
            </button>
            <button
              type="submit"
              data-testid="agent-chat-send-btn"
              disabled={busy}
              aria-label="Enviar mensaje"
              style={{
                position: "relative",
                zIndex: 1,
                minWidth: "42px",
                minHeight: "42px",
                padding: "0 14px",
                borderRadius: "999px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                display: "inline-flex",
                alignItems: "center",
                justifyContent: "center",
                cursor: "pointer"
              }}
            >
              <AppetiteIcon name="arrow-up" size={18} color={colors.accentText} />
            </button>
          </form>
        </div>
      </div>
      </BodyTag>

      <Suspense fallback={null}>
        {checkoutSheetState.open && (
          <LazyZensyPayCheckoutSheet
            open={checkoutSheetState.open}
            mode={checkoutSheetState.mode}
            order={checkoutSheetState.order}
            walletStatus={zensyWallet}
            onWalletUpdated={(next) => {
              setZensyWallet(next);
              void onRefreshState();
            }}
            onClose={() => setCheckoutSheetState((prev) => ({ ...prev, open: false }))}
            hostAdapter={hostAdapter}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
            isGlass={isGlass}
            isMobile={isMobile}
            colors={colors}
          />
        )}
      </Suspense>

      <ZensyLiveCallModal
        open={showLiveCall}
        onClose={() => setShowLiveCall(false)}
        city={city}
        isGlass={isGlass}
        isMobile={isMobile}
        colors={colors}
        apiBaseUrl={apiBaseUrl}
        sandboxBearerToken={sandboxBearerToken}
        inSharedRoom={Boolean(sharedRoom)}
        onTriggerRoomSplit={() => handleTriggerRoomSplit(false)}
        onExecuteCallTurn={sendTurn}
      />

      <SharedRoomModal
        open={showSharedRoomModal}
        onClose={() => setShowSharedRoomModal(false)}
        room={sharedRoom}
        creating={creatingRoom}
        isGlass={isGlass}
        isMobile={isMobile}
        colors={colors}
        onCreateRoom={() => void createSharedRoom()}
        onTriggerRoomSplit={() => void handleTriggerRoomSplit(false)}
        onLeaveRoom={() => {
          setSharedRoom(null);
          setShowSharedRoomModal(false);
          if (typeof window !== "undefined") {
            try {
              window.history.replaceState({}, "", window.location.pathname);
            } catch {
              // ignore
            }
          }
        }}
      />
    </div>
  );
};

export default ZensyAgenticChatScreen;
