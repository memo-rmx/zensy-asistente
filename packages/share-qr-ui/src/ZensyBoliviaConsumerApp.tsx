import React, { Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { OperationalAuthMeUi, OperationalModalColors } from "./OperationalAuthBillingLegalModal";
import type { ThermalReceiptData } from "./ThermalReceiptVoucherModal";
import type { HipervaleLineUi } from "./HipervaleWowModal";
import type { AgentChatMessage } from "./ZensyAgenticChatScreen";
import { QrCodeSvg } from "./QrCodeSvg";
import { decodeQrFromImageDataUrl, decodeQrFromImageFile } from "./qrImageDecoder";
import {
  AppetiteAmbientCanvas,
  AppetiteBridge,
  AppetiteChartDonut,
  AppetiteGlassLayer,
  AppetiteIcon,
  AppetiteLiveCardSteps,
  AppetiteMotionConfetti,
  AppetitePlatform,
  AppetiteProgressSteps,
  triggerAppetiteHaptic,
  useAppetiteTheme
} from "./appetite";
import {
  createInitialSyntheticSnapshot,
  recomputeBudgetSnapshot
} from "./syntheticBoliviaState";
import {
  BoliviaWorkspaceSnapshot,
  buildCanonicalLinkingJson,
  computeRcIva13MinorHalfEven,
  createBrowserP256Signer,
  cryptoRandomHex,
  formatMoneyMinor,
  isAllowedSiatUrl,
  parseBoundedDecimalStringToMinor,
  sha256HexBrowser,
  SiatInvoiceRecord,
  VaultQrItem
} from "./types";

const LazyAccountModal = React.lazy(() => import("./OperationalAuthBillingLegalModal"));
const LazyThermalVoucherModal = React.lazy(() => import("./ThermalReceiptVoucherModal"));
const LazyMarketsAndSavingsPanel = React.lazy(() => import("./ConsumerMarketsAndSavingsPanel"));
const LazyBillsAndGroupsPanel = React.lazy(() => import("./ConsumerBillsAndGroupsPanel"));
const LazySmartBasketCopilotPanel = React.lazy(() => import("./ConsumerSmartBasketCopilotPanel"));
const LazyHipervaleWowModal = React.lazy(() => import("./HipervaleWowModal"));
const LazyAgenticChatScreen = React.lazy(() => import("./ZensyAgenticChatScreen"));

export interface ZensyBoliviaConsumerAppProps {
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
}

type ConsumerTab = "assistant" | "home" | "shop" | "qrs" | "bills";
type ThemeMode = "light" | "dark" | "sunlight";
type BoliviaCity = "SCZ" | "LPZ" | "CBBA" | "TJA" | "CHQ" | "ORU" | "PTS" | "BEN" | "PND";

interface PharmacyOffer {
  merchantId: "farmacorp" | "chavez" | "farmaciasbolivia";
  merchantDisplayName: string;
  sku: string;
  sanitizedTitle: string;
  unitPriceMinor: number;
  deliveryFeeMinor: number;
  totalDeliveredMinor: number;
  available: boolean;
  dataSourceBadgeEs: string;
  officialProductUrl: string;
  presentationLabelEs?: string;
  normalizedUnitLabelEs?: string;
  volumeConfirmedOnWeb?: boolean;
}

interface PharmacyCompareResp {
  query: string;
  city: string;
  cacheHit: boolean;
  blockedRxCount: number;
  politenessNoticeEs: string;
  farmacorpOffers: PharmacyOffer[];
  chavezOffers: PharmacyOffer[];
  farmaciasBoliviaOffers?: PharmacyOffer[];
  bankClubPerksEs?: string[];
}

interface CartLineItem {
  merchantId: "farmacorp" | "chavez";
  sku: string;
  title: string;
  unitPriceMinor: number;
  qty: number;
}

interface ActivePayChallenge {
  item: VaultQrItem;
  rawQrPayload: string;
  challengeId: string;
  canonicalJson: string;
  requiresStepUp: boolean;
  deviceKeyId: string;
  fromServer: boolean;
}

interface Step4Receipt {
  merchantName: string;
  orderRef: string;
  amountMinor: number;
  buyerNit: string;
  buyerRazonSocial: string;
  paidAtLabel: string;
  invoice: SiatInvoiceRecord | null;
}

interface AssistantDraftCard {
  draftId: string;
  kind: "HOME_EXPENSE" | "GREMIAL_BUSINESS" | "SIAT_UTILITY_F110";
  titleEs: string;
  amountMinor: number;
  eligibleF110: boolean;
}

const CITY_LABELS: Record<BoliviaCity, string> = {
  SCZ: "Santa Cruz",
  LPZ: "La Paz",
  CBBA: "Cochabamba",
  TJA: "Tarija",
  CHQ: "Sucre",
  ORU: "Oruro",
  PTS: "Potosí",
  BEN: "Trinidad",
  PND: "Cobija"
};

const FALLBACK_OFFERS: PharmacyCompareResp = {
  query: "Bloqueador solar",
  city: "SCZ",
  cacheHit: false,
  blockedRxCount: 0,
  politenessNoticeEs: "Precios referenciales de cuidado personal (venta libre, sin receta).",
  farmacorpOffers: [
    {
      merchantId: "farmacorp",
      merchantDisplayName: "Farmacorp S.A.",
      sku: "FC-SUN-50",
      sanitizedTitle: "Protector Solar FPS 50+ Piel Sensible 120ml",
      unitPriceMinor: 8_650,
      deliveryFeeMinor: 1_000,
      totalDeliveredMinor: 9_650,
      available: true,
      dataSourceBadgeEs: "Farmacorp catálogo verificado",
      officialProductUrl: "https://farmacorp.com"
    },
    {
      merchantId: "farmacorp",
      merchantDisplayName: "Farmacorp S.A.",
      sku: "FC-VITC-30",
      sanitizedTitle: "Vitamina C Efervescente 1000mg x10 (Venta libre)",
      unitPriceMinor: 3_200,
      deliveryFeeMinor: 1_000,
      totalDeliveredMinor: 4_200,
      available: true,
      dataSourceBadgeEs: "Farmacorp catálogo verificado",
      officialProductUrl: "https://farmacorp.com"
    }
  ],
  chavezOffers: [
    {
      merchantId: "chavez",
      merchantDisplayName: "Farmacias Chávez S.A.",
      sku: "CH-SUN-50",
      sanitizedTitle: "Bloqueador Solar FPS 50+ Toque Seco 100ml",
      unitPriceMinor: 7_950,
      deliveryFeeMinor: 1_200,
      totalDeliveredMinor: 9_150,
      available: true,
      dataSourceBadgeEs: "Catálogo Chávez verificado",
      officialProductUrl: "https://farmaciaschavez.com.bo"
    },
    {
      merchantId: "chavez",
      merchantDisplayName: "Farmacias Chávez S.A.",
      sku: "CH-SUN-80",
      sanitizedTitle: "Protector Solar Pediátrico FPS 80 Resistente al Agua",
      unitPriceMinor: 13_800,
      deliveryFeeMinor: 1_200,
      totalDeliveredMinor: 15_000,
      available: true,
      dataSourceBadgeEs: "Catálogo Chávez verificado",
      officialProductUrl: "https://farmaciaschavez.com.bo"
    }
  ]
};

function deliveryFeeFor(merchant: "farmacorp" | "chavez", city: BoliviaCity): number {
  const isTroncal = city === "SCZ" || city === "LPZ" || city === "CBBA";
  if (merchant === "farmacorp") return isTroncal ? 1_000 : 1_500;
  return isTroncal ? 1_200 : 1_600;
}

function getThemeColors(
  theme: ThemeMode,
  platform: AppetitePlatform = "ios",
  bridge: AppetiteBridge = "brand"
): OperationalModalColors & {
  subtleBg: string;
  heroBg: string;
  heroBorder: string;
  navBg: string;
  badgeBg: string;
  badgeText: string;
  borderWidth: string;
} {
  if (theme === "sunlight") {
    return {
      bg: "#FFFFFF",
      panel: "#FFFFFF",
      solidMoneyBg: "#FFFFFF",
      subtleBg: "#F5F5F5",
      heroBg: "#FFFFFF",
      heroBorder: "#000000",
      navBg: "#FFFFFF",
      text: "#000000",
      muted: "#1A1A1A",
      border: "#000000",
      borderWidth: "2px",
      accent: "#000000",
      accentText: "#FFFFFF",
      okBg: "#E6F7ED",
      okText: "#003B2F",
      warnBg: "#FFF4CC",
      warnText: "#000000",
      dangerBg: "#FFE2E2",
      dangerText: "#7F0000",
      badgeBg: "#EFEFEF",
      badgeText: "#000000"
    };
  }
  const isGlass = platform === "ios";
  const isNative = bridge === "native";
  if (theme === "dark") {
    return {
      bg: "#0B0D14",
      panel: isGlass ? "rgba(22, 25, 38, 0.58)" : "#1D1B20",
      solidMoneyBg: isGlass ? "rgba(30, 34, 50, 0.74)" : "#26232B",
      subtleBg: isGlass ? "rgba(38, 43, 62, 0.66)" : "#2B2930",
      heroBg: isGlass ? "rgba(26, 29, 44, 0.62)" : "#1D1B20",
      heroBorder: isNative ? "rgba(124, 180, 255, 0.30)" : "rgba(255, 126, 179, 0.28)",
      navBg: isGlass ? "rgba(16, 18, 28, 0.52)" : "#211F26",
      text: "#F8FAFC",
      muted: "#CBD5E1",
      border: isGlass ? "rgba(255, 255, 255, 0.16)" : "#49454F",
      borderWidth: "1px",
      accent: isNative ? "#7CB4FF" : "#FF7EB3",
      accentText: "#0B0C10",
      okBg: "#064E3B",
      okText: "#D1FAE5",
      warnBg: "#78350F",
      warnText: "#FEF3C7",
      dangerBg: "#7F1D1D",
      dangerText: "#FEE2E2",
      badgeBg: isNative ? "#1E293B" : "#3B1528",
      badgeText: isNative ? "#E2E8F0" : "#FBCFE8"
    };
  }
  return {
    bg: "#F2F4F9",
    panel: isGlass ? "rgba(255, 255, 255, 0.58)" : "#FFFFFF",
    solidMoneyBg: isGlass ? "rgba(255, 255, 255, 0.76)" : "#F8F5FA",
    subtleBg: isGlass ? "rgba(241, 243, 250, 0.66)" : "#F3EFF7",
    heroBg: isGlass ? "rgba(255, 255, 255, 0.62)" : "#FFFFFF",
    heroBorder: isNative ? "rgba(21, 93, 252, 0.24)" : "rgba(200, 0, 83, 0.24)",
    navBg: isGlass ? "rgba(255, 255, 255, 0.48)" : "#F7F2FA",
    text: "#0E0E12",
    muted: "#434654",
    border: isGlass ? "rgba(148, 163, 184, 0.36)" : "#D8D2E1",
    borderWidth: "1px",
    accent: isNative ? "#155DFC" : "#B00048",
    accentText: "#FFFFFF",
    okBg: "#DCFCE7",
    okText: "#065F46",
    warnBg: "#FEF3C7",
    warnText: "#78350F",
    dangerBg: "#FEE2E2",
    dangerText: "#991B1B",
    badgeBg: isNative ? "#DBEAFE" : "#FCE7F0",
    badgeText: isNative ? "#1E3A8A" : "#880036"
  };
}

function humanShieldInfo(item: VaultQrItem): {
  label: string;
  tone: "ok" | "warn" | "danger";
  summary: string;
} {
  if (item.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH" || item.state === "REQUIERE_REVISION") {
    return {
      label: "Bloqueado por seguridad",
      tone: "danger",
      summary: "El comercio o cuenta bancaria de este QR no coincide con el comercio esperado."
    };
  }
  if (item.antiQuishLevel === "VERIFIED_MERCHANT") {
    return {
      label: "Comercio oficial verificado",
      tone: "ok",
      summary: "Cuenta bancaria verificada contra el registro oficial de comercios."
    };
  }
  if (item.antiQuishLevel === "KNOWN_RECIPIENT") {
    return {
      label: "Destinatario frecuente",
      tone: "ok",
      summary: "Ya le pagaste anteriormente a esta misma cuenta bancaria."
    };
  }
  return {
    label: "Destinatario nuevo · Revisar",
    tone: "warn",
    summary: "Verifica el nombre del titular y el banco antes de confirmar tu pago."
  };
}

function triggerFileDownload(filename: string, content: string, mimeType: string) {
  if (typeof document === "undefined") return;
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

function triggerBase64ZipDownload(filename: string, base64Str: string): boolean {
  if (typeof document === "undefined") return false;
  if (!base64Str || base64Str.length > 14_000_000) return false;
  try {
    const bin = atob(base64Str);
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    const blob = new Blob([bytes], { type: "application/zip" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
    return true;
  } catch {
    return false;
  }
}

async function stripExifAndEncodeJpeg(file: File, maxDim = 1600): Promise<string> {
  const url = URL.createObjectURL(file);
  try {
    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error("IMG_ERR"));
      el.src = url;
    });
    const scale = Math.min(1, maxDim / Math.max(img.width || 1, img.height || 1));
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(1, Math.round((img.width || 1) * scale));
    canvas.height = Math.max(1, Math.round((img.height || 1) * scale));
    const ctx = canvas.getContext("2d");
    if (!ctx) throw new Error("NO_CTX");
    ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
    return canvas.toDataURL("image/jpeg", 0.82);
  } finally {
    URL.revokeObjectURL(url);
  }
}

function isAssistantZenInitialRoute(): boolean {
  if (typeof window === "undefined") return false;
  const p = window.location.pathname.toLowerCase();
  const params = new URLSearchParams(window.location.search);
  return p === "/asistente" || p.startsWith("/asistente/") || params.get("view")?.toLowerCase() === "assistant";
}

export const ZensyBoliviaConsumerApp: React.FC<ZensyBoliviaConsumerAppProps> = ({
  apiBaseUrl,
  sandboxBearerToken
}) => {
  const [activeTab, setActiveTab] = useState<ConsumerTab>(() =>
    isAssistantZenInitialRoute() ? "assistant" : "home"
  );
  const [agentZenMode, setAgentZenMode] = useState<boolean>(() => isAssistantZenInitialRoute());
  const [agentInitialPrompt, setAgentInitialPrompt] = useState<string>("");
  // Jarvis P1 #7: lift chat conversation + bank perks so toggling Modo Zen NEVER wipes messages!
  const [agentMessages, setAgentMessages] = useState<AgentChatMessage[]>([]);
  const [agentActivePerks, setAgentActivePerks] = useState<string[]>([]);
  const [theme, setTheme] = useState<ThemeMode>("light");
  const [spaceMode, setSpaceMode] = useState<"personal" | "business">("personal");
  const [viewportWidth, setViewportWidth] = useState<number>(() =>
    typeof window !== "undefined" ? window.innerWidth : 1280
  );

  const [snapshot, setSnapshot] = useState<BoliviaWorkspaceSnapshot>(() =>
    createInitialSyntheticSnapshot()
  );
  const [authMe, setAuthMe] = useState<OperationalAuthMeUi>({
    authenticated: false,
    user: null,
    subscription: null,
    activeSessions: [],
    legalDocuments: []
  });
  const [accountModalSection, setAccountModalSection] = useState<"auth" | "plans" | "legal" | null>(
    null
  );
  const [toast, setToast] = useState<string>("");

  // Home Assistant state
  const [assistantInput, setAssistantInput] = useState<string>("");
  const [assistantBusy, setAssistantBusy] = useState<boolean>(false);
  const [assistantReply, setAssistantReply] = useState<string>("");
  const [draftCards, setDraftCards] = useState<AssistantDraftCard[]>([]);

  // Guided 4-Step Shopping state
  const [shopCategory, setShopCategory] = useState<"farmacias" | "super" | "copilot" | "electro" | "savings">("farmacias");
  const [copilotInitialPrompt, setCopilotInitialPrompt] = useState<string>("");
  const [hipervaleModalOpen, setHipervaleModalOpen] = useState<boolean>(false);
  const [hipervaleInitialLines, setHipervaleInitialLines] = useState<HipervaleLineUi[]>([]);
  const [hipervaleInitialTab, setHipervaleInitialTab] = useState<"optimize" | "issue" | "viewer" | "series">("optimize");
  const [hipervaleInitialFaceBob, setHipervaleInitialFaceBob] = useState<number | undefined>(undefined);
  const [hipervaleBasketTotalMinor, setHipervaleBasketTotalMinor] = useState<number | undefined>(undefined);
  const [hipervaleViewerToken, setHipervaleViewerToken] = useState<string | undefined>(undefined);
  const [shopStep, setShopStep] = useState<1 | 2 | 3 | 4>(1);
  const [shopCity, setShopCity] = useState<BoliviaCity>("SCZ");
  const [shopQuery, setShopQuery] = useState<string>("Bloqueador solar");
  const [shopSearching, setShopSearching] = useState<boolean>(false);
  const [compareData, setCompareData] = useState<PharmacyCompareResp | null>(null);
  const [cartLines, setCartLines] = useState<CartLineItem[]>([]);
  const [buyerNit, setBuyerNit] = useState<string>("4829104");
  const [buyerRazonSocial, setBuyerRazonSocial] = useState<string>("Elena Rojas");
  const [minOrderMinor, setMinOrderMinor] = useState<number>(3_000);
  const [showMinOrderConfig, setShowMinOrderConfig] = useState<boolean>(false);
  const [customMinBsInput, setCustomMinBsInput] = useState<string>("30");
  const [shopBusy, setShopBusy] = useState<boolean>(false);
  const [step3VaultItem, setStep3VaultItem] = useState<VaultQrItem | null>(null);
  const [step3RawQr, setStep3RawQr] = useState<string>("");
  const [step3OrderRef, setStep3OrderRef] = useState<string>("");
  const [step3Challenge, setStep3Challenge] = useState<ActivePayChallenge | null>(null);
  const [step3StepUpConfirmed, setStep3StepUpConfirmed] = useState<boolean>(false);
  const [step3OtherBankReshareInfo, setStep3OtherBankReshareInfo] = useState<string>("");
  const [step3OtherBankLock, setStep3OtherBankLock] = useState<boolean>(false);
  const [step4Receipt, setStep4Receipt] = useState<Step4Receipt | null>(null);

  // Security freeze switch (`REQ-B27`), Thermal voucher, Offline queue (`sessionStorage`, 30m TTL), 28d refill, Voice/OCR
  const [freezeActive, setFreezeActive] = useState<boolean>(false);
  const [thermalVoucherData, setThermalVoucherData] = useState<ThermalReceiptData | null>(null);
  const [voiceRecording, setVoiceRecording] = useState<boolean>(false);
  const [homeOcrBusy, setHomeOcrBusy] = useState<boolean>(false);
  const [offlineQueue, setOfflineQueue] = useState<
    Array<{ id: string; kind: "qr" | "siat"; payload: string; note: string; createdAtMs: number }>
  >(() => {
    if (typeof window === "undefined") return [];
    try {
      const raw = window.sessionStorage.getItem("zensy_bo_offline_queue_v1");
      if (!raw) return [];
      const parsed = JSON.parse(raw) as Array<{
        id: string;
        kind: "qr" | "siat";
        payload: string;
        note: string;
        createdAtMs?: number;
      }>;
      const now = Date.now();
      return parsed
        .map((it) => ({ ...it, createdAtMs: it.createdAtMs ?? now }))
        .filter((it) => now - it.createdAtMs < 30 * 60_000);
    } catch {
      return [];
    }
  });
  const [refillReminders, setRefillReminders] = useState<Record<string, string>>(() => {
    if (typeof window === "undefined") return {};
    try {
      const raw = window.localStorage.getItem("zensy_bo_refill_reminders_v1");
      return raw ? (JSON.parse(raw) as Record<string, string>) : {};
    } catch {
      return {};
    }
  });

  // Mis QRs state
  const [qrFilter, setQrFilter] = useState<"pending" | "alerts" | "paid">("pending");
  const [qrPasteInput, setQrPasteInput] = useState<string>("");
  const [qrModalChallenge, setQrModalChallenge] = useState<ActivePayChallenge | null>(null);
  const [qrModalStepUpChecked, setQrModalStepUpChecked] = useState<boolean>(false);
  const [qrModalReshareInfo, setQrModalReshareInfo] = useState<string>("");
  const [qrPayingBusy, setQrPayingBusy] = useState<boolean>(false);
  const [antiQuishAckById, setAntiQuishAckById] = useState<Record<string, boolean>>({});

  const signerRef = useRef<Awaited<ReturnType<typeof createBrowserP256Signer>> | null>(null);
  const registeredKeyIdRef = useRef<string | null>(null);
  const qrUploadInputRef = useRef<HTMLInputElement | null>(null);
  const homePhotoInputRef = useRef<HTMLInputElement | null>(null);
  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const voiceTimerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (voiceTimerRef.current !== null) window.clearTimeout(voiceTimerRef.current);
      const mr = mediaRecorderRef.current;
      if (mr && mr.state !== "inactive") {
        try {
          mr.stop();
        } catch {
          // ignore
        }
      }
    };
  }, []);

  const { setTheme: setAppetiteTheme, platform, bridge, togglePlatform } = useAppetiteTheme();
  const colors = useMemo(() => getThemeColors(theme, platform, bridge), [theme, platform, bridge]);
  const modalColors = useMemo(
    () =>
      platform === "ios" && theme !== "sunlight"
        ? {
            ...colors,
            panel: theme === "dark" ? "rgba(20, 22, 34, 0.92)" : "rgba(255, 255, 255, 0.92)",
            solidMoneyBg: theme === "dark" ? "rgba(28, 31, 46, 0.96)" : "rgba(255, 255, 255, 0.96)",
            subtleBg: theme === "dark" ? "rgba(38, 43, 62, 0.92)" : "rgba(241, 243, 250, 0.94)"
          }
        : colors,
    [colors, platform, theme]
  );
  const isGlass = platform === "ios" && theme !== "sunlight";
  const isAndroidM3 = platform === "android" && theme !== "sunlight";
  useEffect(() => {
    setAppetiteTheme(theme);
  }, [theme, setAppetiteTheme]);
  const isDesktop = viewportWidth >= 1024;
  const isFoldOrTablet = viewportWidth >= 740 && viewportWidth < 1024;
  const isMobile = viewportWidth < 740;

  useEffect(() => {
    if (typeof window === "undefined") return;
    const onResize = () => setViewportWidth(window.innerWidth);
    window.addEventListener("resize", onResize);
    return () => window.removeEventListener("resize", onResize);
  }, []);

  const apiCallJson = useCallback(
    async <T,>(path: string, method: "GET" | "POST" = "GET", body?: unknown): Promise<T | null> => {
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

  const applyServerSnapshot = useCallback((srv: Partial<BoliviaWorkspaceSnapshot> | null) => {
    if (!srv) return;
    setSnapshot((prev) => ({
      ...prev,
      ...srv,
      budgetView: srv.budgetView ?? prev.budgetView,
      vaultItems: srv.vaultItems ?? prev.vaultItems,
      siatInvoices: srv.siatInvoices ?? prev.siatInvoices,
      directCollections: srv.directCollections ?? prev.directCollections,
      pasanakuNotebooks: srv.pasanakuNotebooks ?? prev.pasanakuNotebooks,
      gremialEntries: srv.gremialEntries ?? prev.gremialEntries,
      gremialSummary: srv.gremialSummary ?? prev.gremialSummary,
      valid120dRcIva13Minor: srv.valid120dRcIva13Minor ?? prev.valid120dRcIva13Minor,
      cartMinSubtotalMinor: srv.cartMinSubtotalMinor ?? prev.cartMinSubtotalMinor
    }));
    if (typeof srv.cartMinSubtotalMinor === "number" && srv.cartMinSubtotalMinor >= 0) {
      setMinOrderMinor(srv.cartMinSubtotalMinor);
      setCustomMinBsInput(String(Math.round(srv.cartMinSubtotalMinor / 100)));
    }
  }, []);

  const refreshState = useCallback(async (): Promise<BoliviaWorkspaceSnapshot | null> => {
    if (apiBaseUrl === undefined) return null;
    const srv = await apiCallJson<BoliviaWorkspaceSnapshot>("/api/bolivia/v1/state", "GET");
    if (srv) applyServerSnapshot(srv);
    return srv;
  }, [apiBaseUrl, apiCallJson, applyServerSnapshot]);

  // Initial load of state + auth/me
  useEffect(() => {
    if (apiBaseUrl === undefined) return;
    let cancelled = false;
    void apiCallJson<BoliviaWorkspaceSnapshot>("/api/bolivia/v1/state", "GET").then((srv) => {
      if (!cancelled && srv) applyServerSnapshot(srv);
    });
    void apiCallJson<OperationalAuthMeUi>("/api/bolivia/v1/auth/me", "GET").then((me) => {
      if (!cancelled && me) setAuthMe(me);
    });
    return () => {
      cancelled = true;
    };
  }, [apiBaseUrl, apiCallJson, applyServerSnapshot]);

  // Zero-App Hipervale magic link detector (/hipervale?token=... or ?hipervaleToken=...)
  useEffect(() => {
    if (typeof window === "undefined") return;
    const params = new URLSearchParams(window.location.search);
    const isHvPath = window.location.pathname.toLowerCase().startsWith("/hipervale");
    const tok = (isHvPath ? params.get("token") : params.get("hipervaleToken"))?.trim();
    if (tok) {
      setHipervaleViewerToken(tok);
      setHipervaleInitialTab("viewer");
      setHipervaleModalOpen(true);
      // Jarvis P2 #15: strip bearer viewer token from URL history immediately after capture
      try {
        window.history.replaceState({}, "", isHvPath ? "/hipervale" : window.location.pathname);
      } catch {
        // ignore
      }
    }
  }, []);

  // OIDC PKCE callback (?code=&state=)
  useEffect(() => {
    if (apiBaseUrl === undefined || typeof window === "undefined") return;
    const params = new URLSearchParams(window.location.search);
    const code = params.get("code")?.trim() ?? "";
    const state = params.get("state")?.trim() ?? "";
    if (!code || !state) return;
    let savedState = "";
    let savedVerifier = "";
    try {
      savedState = window.sessionStorage.getItem("zensy_bo_pkce_state") ?? "";
      savedVerifier = window.sessionStorage.getItem("zensy_bo_pkce_verifier") ?? "";
    } catch {
      return;
    }
    window.history.replaceState({}, "", window.location.pathname);
    if (!savedVerifier || savedState !== state) {
      setToast("No pudimos validar tu ingreso con Zensy. Intenta iniciar sesión nuevamente.");
      return;
    }
    try {
      window.sessionStorage.removeItem("zensy_bo_pkce_state");
      window.sessionStorage.removeItem("zensy_bo_pkce_verifier");
    } catch {
      // ignore
    }
    void apiCallJson<OperationalAuthMeUi>("/api/bolivia/v1/auth/zensy/exchange", "POST", {
      state,
      code,
      codeVerifier: savedVerifier,
      deviceLabel: "Zensy Asistente Bolivia Web"
    }).then((me) => {
      if (!me) {
        setToast("No se pudo completar el acceso con Zensy.");
        return;
      }
      setAuthMe(me);
      setToast(`Bienvenido, ${me.user?.displayName ?? "Titular Zensy"}. Tu cuenta está conectada.`);
      void refreshState();
    });
  }, [apiBaseUrl, apiCallJson, refreshState]);

  const handleIngestRawQr = useCallback(
    async (rawPayload: string, sourceHint: string, userNote: string) => {
      const clean = rawPayload.trim();
      if (!clean) return;
      if (apiBaseUrl !== undefined) {
        const res = await apiCallJson<{ accepted?: boolean; vaultItem?: VaultQrItem }>(
          "/api/bolivia/v1/share-intake",
          "POST",
          { rawPayload: clean, sourceHint, expectedMerchantHint: "", userNote }
        );
        if (res?.accepted) {
          await refreshState();
          setActiveTab("qrs");
          setToast("QR analizado y guardado en Mis QRs.");
          return;
        }
      }
      const fallbackItem: VaultQrItem = {
        id: `vqr_${cryptoRandomHex(5)}`,
        userId: snapshot.userId,
        rawQrSha256: `sha_${cryptoRandomHex(8)}`,
        encryptedRawQr: clean,
        qrKind: "BCB_ENCRYPTED_QR",
        usoUnico: true,
        state: "PENDIENTE",
        antiQuishLevel: "NEW_RECIPIENT_REVIEW",
        antiQuishReason: "Revisa el destinatario antes de autorizar.",
        decryptedCobro: {
          idQR: `QRC-${cryptoRandomHex(4).toUpperCase()}`,
          codMoneda: "BOB",
          importeMinor: 9_500,
          glosa: userNote || "Cobro QR importado",
          codEIF: "BNB",
          cuentaDestino: "1050009911",
          cuentaDestinoMasked: "****9911",
          titularDestino: sourceHint || "Comercio QR",
          ciDestinatario: "4829104",
          fechaVencimientoIso: "2027-12-31T23:59:59-04:00",
          usoUnico: true,
          codigoLectura: `LEC-${cryptoRandomHex(4).toUpperCase()}`
        },
        sourceHint,
        userNote,
        plannerCommitmentId: `cmt_${cryptoRandomHex(4)}`,
        railStage: "NOT_SENT",
        atsAfterMinor: null,
        atsReliable: snapshot.budgetView.atsReliable
      };
      setSnapshot((prev) =>
        recomputeBudgetSnapshot({ ...prev, vaultItems: [fallbackItem, ...prev.vaultItems] })
      );
      setActiveTab("qrs");
      setToast("QR cargado y listo para revisar.");
    },
    [apiBaseUrl, apiCallJson, refreshState, snapshot.budgetView.atsReliable, snapshot.userId]
  );

  // Z Fold 7 native Android ACTION_SEND bridge
  useEffect(() => {
    if (typeof window === "undefined") return;
    const g = window as unknown as {
      ZensyNativeBridge?: { consumePendingShareJson?: () => string };
      __ZENSY_RECEIVE_NATIVE_SHARE__?: (payloadJson: string) => void;
      __ZENSY_PULL_NATIVE_SHARE__?: () => void;
    };
    const handleNativeJson = (payloadJson: string) => {
      try {
        const parsed = JSON.parse(payloadJson) as {
          rawPayload?: string;
          sharedImageDataUrl?: string;
          sharedPdfPageDataUrls?: string[];
          sourceHint?: string;
        };
        if (parsed.rawPayload) {
          void handleIngestRawQr(
            parsed.rawPayload,
            parsed.sourceHint ?? "Compartido desde tu teléfono",
            "Recibido directamente en Zensy"
          );
          return;
        }
        if (parsed.sharedImageDataUrl) {
          setActiveTab("qrs");
          setToast("Leyendo QR de la imagen compartida...");
          void decodeQrFromImageDataUrl(parsed.sharedImageDataUrl).then((res) => {
            if (!res.accepted || !res.rawPayload) {
              setToast("No pudimos detectar un único QR claro en esa imagen.");
              return;
            }
            void handleIngestRawQr(
              res.rawPayload,
              parsed.sourceHint ?? "Imagen compartida",
              `Leído sin guardar en tu galería (${res.elapsedMs} ms)`
            );
          });
          return;
        }
        if (Array.isArray(parsed.sharedPdfPageDataUrls) && parsed.sharedPdfPageDataUrls.length > 0) {
          setActiveTab("qrs");
          setToast("Leyendo QR del documento PDF compartido...");
          void Promise.all(
            parsed.sharedPdfPageDataUrls.slice(0, 3).map((u) => decodeQrFromImageDataUrl(u))
          ).then((outcomes) => {
            const payloads = Array.from(
              new Set(outcomes.filter((o) => o.accepted && o.rawPayload).map((o) => o.rawPayload!))
            );
            if (payloads.length !== 1) {
              setToast("Comparte un PDF con un solo código QR legible.");
              return;
            }
            void handleIngestRawQr(
              payloads[0]!,
              parsed.sourceHint ?? "PDF compartido",
              "Extraído sin dejar archivos en tu galería"
            );
          });
        }
      } catch {
        // ignore
      }
    };
    const pullFromNative = () => {
      const pending = g.ZensyNativeBridge?.consumePendingShareJson?.();
      if (pending) handleNativeJson(pending);
    };
    g.__ZENSY_RECEIVE_NATIVE_SHARE__ = handleNativeJson;
    g.__ZENSY_PULL_NATIVE_SHARE__ = pullFromNative;
    pullFromNative();
    return () => {
      delete g.__ZENSY_RECEIVE_NATIVE_SHARE__;
      delete g.__ZENSY_PULL_NATIVE_SHARE__;
    };
  }, [handleIngestRawQr]);

  // Pharmacy comparison search
  const runPharmacySearch = useCallback(
    async (queryOverride?: string, cityOverride?: BoliviaCity) => {
      const q = (queryOverride ?? shopQuery).trim();
      const city = cityOverride ?? shopCity;
      if (!q) {
        setToast("Escribe el producto que buscas, por ejemplo Aspirina o Bloqueador solar.");
        return;
      }
      setShopSearching(true);
      try {
        if (apiBaseUrl !== undefined) {
          const qs = new URLSearchParams({ city, q }).toString();
          const res = await apiCallJson<PharmacyCompareResp>(
            `/api/bolivia/v1/catalog/personal-care-compare?${qs}`,
            "GET"
          );
          if (res) {
            setCompareData(res);
            return;
          }
        }
        const low = q.toLowerCase();
        const feeFc = deliveryFeeFor("farmacorp", city);
        const feeCh = deliveryFeeFor("chavez", city);
        const matchFn = (o: PharmacyOffer) =>
          low.includes("solar") ||
          low.includes("bloqueador") ||
          low.includes("protector") ||
          o.sanitizedTitle.toLowerCase().includes(low);
        const fc = FALLBACK_OFFERS.farmacorpOffers
          .filter(matchFn)
          .map((o) => ({ ...o, deliveryFeeMinor: feeFc, totalDeliveredMinor: o.unitPriceMinor + feeFc }));
        const ch = FALLBACK_OFFERS.chavezOffers
          .filter(matchFn)
          .map((o) => ({ ...o, deliveryFeeMinor: feeCh, totalDeliveredMinor: o.unitPriceMinor + feeCh }));
        setCompareData({
          ...FALLBACK_OFFERS,
          query: q,
          city,
          farmacorpOffers: fc.length > 0 ? fc : FALLBACK_OFFERS.farmacorpOffers,
          chavezOffers: ch.length > 0 ? ch : FALLBACK_OFFERS.chavezOffers
        });
      } finally {
        setShopSearching(false);
      }
    },
    [apiBaseUrl, apiCallJson, shopCity, shopQuery]
  );

  // Auto-load search results when user opens Comprar for the first time
  useEffect(() => {
    if (activeTab === "shop" && !compareData && !shopSearching) {
      void runPharmacySearch();
    }
  }, [activeTab, compareData, shopSearching, runPharmacySearch]);

  // Ensure a browser P-256 key is created & registered on the backend
  const ensureRegisteredSigner = useCallback(async () => {
    let signer = signerRef.current;
    if (!signer) {
      signer = await createBrowserP256Signer();
      signerRef.current = signer;
    }
    if (apiBaseUrl !== undefined && registeredKeyIdRef.current !== signer.keyId) {
      await apiCallJson("/api/bolivia/v1/register-key", "POST", {
        keyId: signer.keyId,
        publicKeySpkiBase64: signer.publicKeySpkiBase64,
        platform: "WEBCRYPTO"
      });
      registeredKeyIdRef.current = signer.keyId;
    }
    return signer;
  }, [apiBaseUrl, apiCallJson]);

  const preparePaymentChallenge = useCallback(
    async (item: VaultQrItem, rawQrPayload: string): Promise<ActivePayChallenge | null> => {
      if (!item.decryptedCobro) {
        setToast("Este QR todavía no tiene un cobro verificado.");
        return null;
      }
      if (item.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH" || item.state === "REQUIERE_REVISION") {
        setToast("Por tu seguridad, este QR fue bloqueado y no puede pagarse.");
        return null;
      }
      const signer = await ensureRegisteredSigner();
      if (apiBaseUrl !== undefined) {
        const srvCh = await apiCallJson<{
          challengeId: string;
          canonicalJson: string;
          requiresStepUp: boolean;
          deviceKeyId: string;
        }>("/api/bolivia/v1/challenge", "POST", {
          vaultItemId: item.id,
          deviceKeyId: signer.keyId,
          orderRef: `ORD-${item.id.slice(-6).toUpperCase()}`
        });
        if (srvCh) {
          return {
            item,
            rawQrPayload,
            challengeId: srvCh.challengeId,
            canonicalJson: srvCh.canonicalJson,
            requiresStepUp: srvCh.requiresStepUp,
            deviceKeyId: srvCh.deviceKeyId,
            fromServer: true
          };
        }
      }
      const serverNonce = `nonce_${cryptoRandomHex(10)}`;
      const expiresAtMs = Date.now() + 120_000;
      const canonicalJson = buildCanonicalLinkingJson({
        ciDestinatario: item.decryptedCobro.ciDestinatario,
        codEIF: item.decryptedCobro.codEIF,
        codMoneda: item.decryptedCobro.codMoneda,
        cuentaDestino: item.decryptedCobro.cuentaDestino,
        deviceKeyId: signer.keyId,
        expiresAtMs,
        idQR: item.decryptedCobro.idQR,
        importeMinor: item.decryptedCobro.importeMinor,
        orderRef: `ORD-${item.id.slice(-6).toUpperCase()}`,
        payerAccountId: snapshot.userId,
        qrRawSha256: item.rawQrSha256,
        serverNonce,
        titularDestino: item.decryptedCobro.titularDestino
      });
      await sha256HexBrowser(canonicalJson);
      return {
        item,
        rawQrPayload,
        challengeId: `dlc_${cryptoRandomHex(6)}`,
        canonicalJson,
        requiresStepUp:
          item.decryptedCobro.importeMinor > 40_000 || item.antiQuishLevel === "NEW_RECIPIENT_REVIEW",
        deviceKeyId: signer.keyId,
        fromServer: false
      };
    },
    [apiBaseUrl, apiCallJson, ensureRegisteredSigner, snapshot.userId]
  );

  const executeSignedPayment = useCallback(
    async (
      challenge: ActivePayChallenge,
      userConfirmedStepUp: boolean,
      cartContext?: { merchantId: "farmacorp" | "chavez"; buyerNit: string; buyerRazonSocial: string }
    ): Promise<{ paidItem: VaultQrItem | null; freshSnap: BoliviaWorkspaceSnapshot | null }> => {
      if (challenge.requiresStepUp && !userConfirmedStepUp) {
        setToast("Marca la casilla de confirmación antes de autorizar el pago.");
        return { paidItem: null, freshSnap: null };
      }
      const signer = await ensureRegisteredSigner();
      const signatureBase64 = await signer.signCanonical(challenge.canonicalJson);
      if (apiBaseUrl !== undefined && challenge.fromServer) {
        let stepUpCode: string | null = null;
        if (challenge.requiresStepUp) {
          const otp = await apiCallJson<{ simulatedSandboxOtp?: string | null }>(
            "/api/bolivia/v1/request-stepup-otp",
            "POST",
            { challengeId: challenge.challengeId }
          );
          stepUpCode = otp?.simulatedSandboxOtp ?? null;
        }
        const paidItem = await apiCallJson<VaultQrItem>("/api/bolivia/v1/authorize-pay", "POST", {
          vaultItemId: challenge.item.id,
          challengeId: challenge.challengeId,
          deviceKeyId: challenge.deviceKeyId,
          signatureBase64,
          stepUpChallengeCode: stepUpCode
        });
        if (!paidItem) {
          setToast("No pudimos confirmar el pago con el servidor. Tu dinero sigue intacto.");
          return { paidItem: null, freshSnap: null };
        }
        const freshSnap = await refreshState();
        return { paidItem, freshSnap };
      }

      // Deterministic offline fallback (e.g. unit tests without live API)
      const paidItem: VaultQrItem = {
        ...challenge.item,
        state: "PAGADO",
        railStage: "SETTLED_FINAL",
        plannerCommitmentId: null
      };
      let nextSnap: BoliviaWorkspaceSnapshot | null = null;
      setSnapshot((prev) => {
        const nextVault = prev.vaultItems.map((it) => (it.id === paidItem.id ? paidItem : it));
        let nextInvoices = prev.siatInvoices;
        if (cartContext && paidItem.decryptedCobro) {
          const amt = paidItem.decryptedCobro.importeMinor;
          const autoInv: SiatInvoiceRecord = {
            id: `siat_auto_${cryptoRandomHex(5)}`,
            userId: prev.userId,
            nitEmisor: cartContext.merchantId === "chavez" ? "1025678029" : "1028395027",
            cuf: `CUFAUTO${cryptoRandomHex(18).toUpperCase()}`,
            numeroFactura: String(100_000 + Math.floor(Math.random() * 800_000)),
            docKind: "SIAT_XML_ELECTRONICA",
            issuedDateIso: "2026-11-26",
            totalMinor: amt,
            rcIvaBaseMinor: amt,
            credit13Minor: computeRcIva13MinorHalfEven(amt),
            fiscalState: "VALIDADA",
            within120Days: true,
            linkedPlannerTxIds: [`tx_${paidItem.id}`],
            nitComprador: cartContext.buyerNit,
            buyerEligibleF110: true
          };
          nextInvoices = [autoInv, ...prev.siatInvoices];
        }
        nextSnap = recomputeBudgetSnapshot({
          ...prev,
          vaultItems: nextVault,
          siatInvoices: nextInvoices
        });
        return nextSnap;
      });
      return { paidItem, freshSnap: nextSnap };
    },
    [apiBaseUrl, apiCallJson, ensureRegisteredSigner, refreshState]
  );

  // Cart manipulation helpers
  const activeCartMerchant: "farmacorp" | "chavez" | null = cartLines[0]?.merchantId ?? null;
  const cartSubtotalMinor = useMemo(
    () => cartLines.reduce((acc, l) => acc + l.unitPriceMinor * l.qty, 0),
    [cartLines]
  );
  const cartDeliveryMinor = activeCartMerchant ? deliveryFeeFor(activeCartMerchant, shopCity) : 0;
  const cartTotalMinor = cartSubtotalMinor + cartDeliveryMinor;

  function addOfferToCart(offer: PharmacyOffer) {
    if (offer.merchantId !== "farmacorp" && offer.merchantId !== "chavez") {
      setToast(`Para comprar en ${offer.merchantDisplayName}, abre su enlace oficial.`);
      return;
    }
    const cartMerchant: "farmacorp" | "chavez" = offer.merchantId;
    setCartLines((prev) => {
      const sameMerchant = prev.length === 0 || prev[0]?.merchantId === cartMerchant;
      const base = sameMerchant ? prev : [];
      const existing = base.find((l) => l.sku === offer.sku);
      if (existing) {
        return base.map((l) =>
          l.sku === offer.sku ? { ...l, qty: Math.min(10, l.qty + 1) } : l
        );
      }
      return [
        ...base,
        {
          merchantId: cartMerchant,
          sku: offer.sku,
          title: offer.sanitizedTitle,
          unitPriceMinor: offer.unitPriceMinor,
          qty: 1
        }
      ];
    });
    if (activeCartMerchant && activeCartMerchant !== cartMerchant) {
      setToast(`Cambiamos tu pedido a ${offer.merchantDisplayName} y agregamos ${offer.sanitizedTitle}.`);
    } else {
      setToast(`Agregado al pedido: ${offer.sanitizedTitle}.`);
    }
  }

  function handleToggle28dRefill(sku: string, title: string) {
    setRefillReminders((prev) => {
      const next = { ...prev };
      if (next[sku]) {
        delete next[sku];
        setToast(`Recordatorio de reposición desactivado para ${title}.`);
      } else {
        const dueDate = new Date(Date.now() + 28 * 86_400_000).toISOString().slice(0, 10);
        next[sku] = dueDate;
        setToast(`Te recordaremos reponer "${title}" en 28 días (${dueDate}).`);
      }
      try {
        window.localStorage.setItem("zensy_bo_refill_reminders_v1", JSON.stringify(next));
      } catch {
        // ignore storage quota
      }
      return next;
    });
  }

  async function handleToggleFreeze() {
    const next = !freezeActive;
    if (apiBaseUrl !== undefined) {
      const snap = await apiCallJson<BoliviaWorkspaceSnapshot>("/api/bolivia/v1/freeze-switch", "POST", {
        frozen: next
      });
      if (!snap) {
        setToast("No pudimos confirmar el cambio de congelamiento en el servidor. Intenta nuevamente.");
        return;
      }
      applyServerSnapshot(snap);
    }
    setFreezeActive(next);
    setToast(
      next
        ? "Pagos rápidos CONGELADOS en el servidor. Ningún débito con Zensy podrá ejecutarse hasta que lo desactives."
        : "Pagos rápidos reactivados."
    );
  }

  function queueOfflineItem(kind: "qr" | "siat", payload: string, note: string) {
    const entry = { id: `off_${cryptoRandomHex(4)}`, kind, payload, note, createdAtMs: Date.now() };
    setOfflineQueue((prev) => {
      const next = [entry, ...prev].slice(0, 20);
      try {
        window.sessionStorage.setItem("zensy_bo_offline_queue_v1", JSON.stringify(next));
      } catch {
        // ignore
      }
      return next;
    });
  }

  async function handleSyncOfflineQueue() {
    if (offlineQueue.length === 0) return;
    const copy = [...offlineQueue];
    const succeededIds = new Set<string>();
    for (const item of copy) {
      try {
        if (item.kind === "qr") {
          await handleIngestRawQr(item.payload, "Cola sin conexión", item.note);
        } else {
          await handleImportSiatInvoice(item.payload);
        }
        succeededIds.add(item.id);
      } catch {
        // keep failed item in queue
      }
    }
    setOfflineQueue((prev) => {
      const remaining = prev.filter((it) => !succeededIds.has(it.id));
      try {
        if (remaining.length === 0) window.sessionStorage.removeItem("zensy_bo_offline_queue_v1");
        else window.sessionStorage.setItem("zensy_bo_offline_queue_v1", JSON.stringify(remaining));
      } catch {
        // ignore
      }
      return remaining;
    });
    setToast(
      succeededIds.size === copy.length
        ? `Sincronizados ${succeededIds.size} elemento(s) guardados sin conexión.`
        : `Se sincronizaron ${succeededIds.size} de ${copy.length} elemento(s); los pendientes siguen en cola.`
    );
  }

  async function handleVoiceRecordToggle() {
    if (voiceRecording && mediaRecorderRef.current) {
      if (voiceTimerRef.current !== null) {
        window.clearTimeout(voiceTimerRef.current);
        voiceTimerRef.current = null;
      }
      mediaRecorderRef.current.stop();
      setVoiceRecording(false);
      return;
    }
    if (typeof navigator === "undefined" || !navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === "undefined") {
      setToast("Tu navegador no permite micrófono aquí. Escribe tu gasto directamente en la caja.");
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const preferredMime = ["audio/webm", "audio/ogg", "audio/mp4"].find((m) =>
        typeof MediaRecorder.isTypeSupported === "function" ? MediaRecorder.isTypeSupported(m) : false
      );
      const chunks: Blob[] = [];
      const mr = preferredMime ? new MediaRecorder(stream, { mimeType: preferredMime }) : new MediaRecorder(stream);
      const safeMime = (mr.mimeType || preferredMime || "audio/webm").split(";")[0] ?? "audio/webm";
      mediaRecorderRef.current = mr;
      mr.ondataavailable = (ev) => {
        if (ev.data.size > 0) chunks.push(ev.data);
      };
      mr.onstop = () => {
        if (voiceTimerRef.current !== null) {
          window.clearTimeout(voiceTimerRef.current);
          voiceTimerRef.current = null;
        }
        setVoiceRecording(false);
        stream.getTracks().forEach((t) => t.stop());
        const blob = new Blob(chunks, { type: safeMime });
        if (blob.size > 2_800_000) {
          setToast("La nota de voz es demasiado larga (máx. 25 segundos). Intenta un dictado más breve.");
          return;
        }
        const reader = new FileReader();
        reader.onloadend = () => {
          const dataUrl = typeof reader.result === "string" ? reader.result : "";
          const b64 = dataUrl.includes("base64,") ? dataUrl.split("base64,")[1] ?? "" : "";
          if (!b64) return;
          void apiCallJson<{
            accepted?: boolean;
            transcriptEsBo?: string;
            errorEs?: string;
            draft?: { draftAmountMinor?: number; suggestedCategory?: string; sanitizedSummaryEs?: string };
          }>("/api/bolivia/v1/voice-transcribe-draft", "POST", {
            audioBase64: b64,
            mimeType: safeMime
          }).then((res) => {
            if (!res) {
              setToast("No pudimos transcribir el audio en este momento. Intenta escribir tu gasto.");
              return;
            }
            if (!res.accepted || !res.draft?.draftAmountMinor) {
              const transcript = res.transcriptEsBo?.trim() ?? "";
              if (
                transcript &&
                /comprar|coca|pepsi|leche|arroz|aceite|churrasco|hipermaxi|fidalga|ic\s*norte|amarket|pedidos\s*ya\s*market|lista|carrito|bloqueador|ibuprofeno|aspirina|hipervale|men[uú]|semanal|cocin|receta|almuerzo|cena|lonchera|familia\s+de\s+\d|feria/i.test(
                  transcript
                )
              ) {
                enterCleanAssistantZen(transcript);
                setAssistantReply(`Escuchamos tu pedido: "${transcript}". Abrí tu Copiloto Zensy con el plan listo.`);
                return;
              }
              setAssistantReply(res.errorEs ?? "No detectamos un único monto claro en bolivianos.");
              return;
            }
            setDraftCards([
              {
                draftId: `voice_${cryptoRandomHex(4)}`,
                kind: "HOME_EXPENSE",
                titleEs: res.draft.sanitizedSummaryEs || res.transcriptEsBo || "Gasto dictado",
                amountMinor: res.draft.draftAmountMinor,
                eligibleF110: false
              }
            ]);
            setAssistantReply(`Escuchamos: "${res.transcriptEsBo ?? ""}". Revisa y confirma para anotarlo.`);
          });
        };
        reader.readAsDataURL(blob);
      };
      mr.start();
      setVoiceRecording(true);
      voiceTimerRef.current = window.setTimeout(() => {
        if (mr.state !== "inactive") mr.stop();
      }, 25_000);
      setToast("Grabando nota de voz (máx. 25 s)... Pulsa nuevamente para detener y transcribir.");
    } catch {
      setToast("Permiso de micrófono denegado. Puedes escribir tu gasto directamente.");
    }
  }

  async function handleHomeReceiptPhoto(file: File) {
    setHomeOcrBusy(true);
    try {
      // Stage-A P0 #2: Local QR check FIRST before ever calling OpenAI Vision
      const qr = await decodeQrFromImageFile(file);
      if (qr.accepted && qr.rawPayload) {
        if (/siat\.impuestos\.gob\.bo/i.test(qr.rawPayload)) {
          await handleImportSiatInvoice(qr.rawPayload);
          setActiveTab("bills");
          return;
        }
        await handleIngestRawQr(qr.rawPayload, `Foto QR (${file.name})`, "QR leído localmente (0 IA)");
        return;
      }
      if (
        typeof window !== "undefined" &&
        !window.confirm(
          "Enviaremos una copia sin metadatos EXIF/GPS para lectura visual puntual (store=false, sin entrenamiento; retención operativa API máx. 30 días). ¿Deseas continuar?"
        )
      ) {
        setToast("Lectura visual cancelada. Tu foto no salió de tu dispositivo.");
        return;
      }
      const jpegDataUrl = await stripExifAndEncodeJpeg(file);
      const res = await apiCallJson<{
        accepted?: boolean;
        abstainedReasonEs?: string;
        merchantName?: string;
        amountMinor?: number;
      }>("/api/bolivia/v1/receipt-ocr-image", "POST", {
        imageDataUrl: jpegDataUrl,
        hintEs: "Foto de recibo desde Inicio"
      });
      if (!res?.accepted || !res.amountMinor) {
        setAssistantReply(
          res?.abstainedReasonEs ?? "No pudimos leer un monto único claro en la foto. Intenta con mejor luz."
        );
        return;
      }
      // Stage-B P0 #1: Photo OCR is ALWAYS a household expense draft (NEVER synthetic F-110 fiscal credit!)
      setDraftCards([
        {
          draftId: `ocr_${cryptoRandomHex(4)}`,
          kind: "HOME_EXPENSE",
          titleEs: res.merchantName || "Recibo fotografiado",
          amountMinor: res.amountMinor,
          eligibleF110: false
        }
      ]);
      setAssistantReply(
        `Leímos tu recibo (${res.merchantName ?? "Comercio"} · ${formatMoneyMinor(res.amountMinor)}) como borrador de gasto (para crédito 13% F-110 adjunta tu XML/QR SIAT).`
      );
    } finally {
      setHomeOcrBusy(false);
    }
  }

  async function handleCleanReshare(vaultItemId: string, setInfo: (s: string) => void) {
    if (apiBaseUrl !== undefined) {
      const res = await apiCallJson<{
        reshareToken?: string;
        expiresAtIso?: string;
        ttlSeconds?: number;
      }>("/api/bolivia/v1/clean-reshare", "POST", { vaultItemId });
      if (res) {
        setInfo(
          `QR limpio sin PII listo para otro banco · Vence en ${Math.round((res.ttlSeconds ?? 180) / 60)} min (token ${res.reshareToken?.slice(0, 10) ?? "OK"}).`
        );
        setToast("QR limpio (sin tu CI ni titular superpuestos) generado por 3 minutos.");
        return;
      }
    }
    setInfo("QR limpio para otro banco activo por 3 minutos (sin PII superpuesto).");
    setToast("QR limpio listo para escanear desde tu otro banco.");
  }

  async function handleVerifyOtherBankPayment(vaultItemId: string) {
    setStep3OtherBankLock(true);
    if (apiBaseUrl !== undefined) {
      await apiCallJson("/api/bolivia/v1/reconcile-qr", "POST", { vaultItemId });
      await refreshState();
    }
    setToast(
      "Consultamos la cámara bancaria para confirmar tu pago desde otro banco (estado EN_PROCESO hasta confirmación del banco, sin cobro doble)."
    );
  }

  async function handleMicroProxyReadQr() {
    const raw = qrPasteInput.trim() || "BCB1:ENC:ZFOLD7_FARMACORP_2027_DEMO";
    const res = await apiCallJson<{
      resolved?: boolean;
      cobro?: { titularDestino?: string; importeMinor?: number; codEIF?: string };
      error?: string;
    }>("/api/bolivia/v1/microproxy/read-qr", "POST", {
      rawQrPayload: raw,
      saveToVault: true
    });
    if (res?.resolved && res.cobro) {
      await refreshState();
      setToast(
        `Micro-Proxy Bs 0,00 riesgo: leído ${res.cobro.titularDestino ?? "QR"} (${formatMoneyMinor(res.cobro.importeMinor ?? 0)}) sin capacidad de débito.`
      );
      return;
    }
    setToast(
      "Micro-Proxy Solo Lectura (sin capacidad de débito desde este canal): requiere dispositivo StrongBox enrolado, o usa 'Verificar' para lectura estándar."
    );
  }

  function updateCartQty(sku: string, delta: number) {
    setCartLines((prev) =>
      prev
        .map((l) => (l.sku === sku ? { ...l, qty: Math.min(10, l.qty + delta) } : l))
        .filter((l) => l.qty > 0)
    );
  }

  async function handleUpdateMinOrder(nextMinor: number) {
    const safeMinor = Math.max(0, Math.min(500_000, Math.round(nextMinor)));
    setMinOrderMinor(safeMinor);
    setCustomMinBsInput(String(Math.round(safeMinor / 100)));
    if (apiBaseUrl !== undefined) {
      const res = await apiCallJson<{ minSubtotalMinor?: number }>(
        "/api/bolivia/v1/cart-order-policy",
        "POST",
        { minSubtotalMinor: safeMinor }
      );
      if (typeof res?.minSubtotalMinor === "number") {
        setMinOrderMinor(res.minSubtotalMinor);
      }
    }
    setToast(
      safeMinor === 0
        ? "Pedido mínimo ajustado: sin mínimo (puedes pedir desde cualquier monto)."
        : `Pedido mínimo ajustado a ${formatMoneyMinor(safeMinor)}.`
    );
  }

  async function handleGenerateVerifiedCartQr() {
    if (cartLines.length === 0 || !activeCartMerchant) {
      setToast("Agrega al menos un producto antes de continuar.");
      return;
    }
    const cleanNit = buyerNit.trim();
    if (!/^\d{4,16}$/.test(cleanNit)) {
      setToast("Ingresa un NIT o Carnet numérico válido (4 a 16 dígitos).");
      return;
    }
    const cleanRazon = buyerRazonSocial.trim() || "SIN NOMBRE";
    if (cartSubtotalMinor < minOrderMinor) {
      setToast(
        `Tu pedido actual (${formatMoneyMinor(cartSubtotalMinor)}) está por debajo del mínimo configurado (${formatMoneyMinor(minOrderMinor)}). Agrega más unidades o ajusta el mínimo.`
      );
      return;
    }
    setShopBusy(true);
    try {
      const isChavez = activeCartMerchant === "chavez";
      const quantitiesBySku: Record<string, number> = {};
      for (const l of cartLines) quantitiesBySku[l.sku] = l.qty;

      let createdVault: VaultQrItem | null = null;
      let rawQr = "";
      let orderRef = "";

      if (apiBaseUrl !== undefined) {
        const endpoint = isChavez
          ? "/api/bolivia/v1/chavez-cart-qr"
          : "/api/bolivia/v1/farmacorp-cart-qr";
        const resp = await apiCallJson<{
          handoff?: { partnerOrder?: { orderRef?: string; rawQr?: string } };
          vaultItem?: VaultQrItem;
        }>(endpoint, "POST", {
          city: shopCity,
          quantitiesBySku,
          buyerRazonSocial: cleanRazon,
          buyerNit: cleanNit
        });
        if (!resp?.vaultItem) {
          setToast("No pudimos generar el QR verificado del comercio. Intenta de nuevo.");
          return;
        }
        createdVault = resp.vaultItem;
        rawQr = resp.handoff?.partnerOrder?.rawQr || resp.vaultItem.decryptedCobro?.idQR || resp.vaultItem.id;
        orderRef = resp.handoff?.partnerOrder?.orderRef || resp.vaultItem.id;
        await refreshState();
      } else {
        orderRef = `${isChavez ? "CHV" : "FC"}-${shopCity}-${cryptoRandomHex(3).toUpperCase()}`;
        rawQr = `SIMPLEQR|${orderRef}|${cartTotalMinor}|${isChavez ? "CHAVEZ" : "FARMACORP"}`;
        createdVault = {
          id: `vqr_cart_${cryptoRandomHex(5)}`,
          userId: snapshot.userId,
          rawQrSha256: `sha_${orderRef}`,
          encryptedRawQr: rawQr,
          qrKind: "BCB_ENCRYPTED_QR",
          usoUnico: true,
          state: "PENDIENTE",
          antiQuishLevel: "VERIFIED_MERCHANT",
          antiQuishReason: "Comercio oficial verificado.",
          decryptedCobro: {
            idQR: `QRC-${orderRef}`,
            codMoneda: "BOB",
            importeMinor: cartTotalMinor,
            glosa: `${isChavez ? "FARMACIAS CHAVEZ" : "FARMACORP"} PEDIDO ${orderRef}`,
            codEIF: isChavez ? "BNB" : "BMSC",
            cuentaDestino: isChavez ? "1040776655" : "4010998877",
            cuentaDestinoMasked: isChavez ? "****6655" : "****8877",
            titularDestino: isChavez ? "FARMACIAS CHAVEZ S.A." : "FARMACORP S.A.",
            ciDestinatario: isChavez ? "1025678029" : "1028395027",
            fechaVencimientoIso: "2027-12-31T23:59:59-04:00",
            usoUnico: true,
            codigoLectura: `LEC-${orderRef}`
          },
          sourceHint: isChavez ? `Farmacias Chávez (${orderRef})` : `Farmacorp (${orderRef})`,
          userNote: `Entrega ${CITY_LABELS[shopCity]} · NIT ${cleanNit}`,
          plannerCommitmentId: `cmt_${orderRef.toLowerCase()}`,
          railStage: "NOT_SENT",
          atsAfterMinor: null,
          atsReliable: snapshot.budgetView.atsReliable
        };
        setSnapshot((prev) =>
          recomputeBudgetSnapshot({ ...prev, vaultItems: [createdVault!, ...prev.vaultItems] })
        );
      }

      setStep3VaultItem(createdVault);
      setStep3RawQr(rawQr);
      setStep3OrderRef(orderRef);
      const ch = await preparePaymentChallenge(createdVault, rawQr);
      setStep3Challenge(ch);
      setStep3StepUpConfirmed(!ch?.requiresStepUp);
      setShopStep(3);
      setToast("QR oficial verificado. Revisa el comercio y confirma cuando estés listo.");
    } finally {
      setShopBusy(false);
    }
  }

  async function handleConfirmStep3Payment() {
    if (!step3VaultItem || !activeCartMerchant) return;
    setShopBusy(true);
    try {
      const challenge = step3Challenge ?? (await preparePaymentChallenge(step3VaultItem, step3RawQr));
      if (!challenge) return;
      if (challenge.requiresStepUp && !step3StepUpConfirmed) {
        setStep3Challenge(challenge);
        setToast("Marca la casilla de confirmación para autorizar este pago.");
        return;
      }
      const { paidItem, freshSnap } = await executeSignedPayment(challenge, step3StepUpConfirmed, {
        merchantId: activeCartMerchant,
        buyerNit: buyerNit.trim(),
        buyerRazonSocial: buyerRazonSocial.trim() || "SIN NOMBRE"
      });
      if (!paidItem) return;
      const latestInvoices = freshSnap?.siatInvoices ?? snapshot.siatInvoices;
      const expectedEmitter = activeCartMerchant === "chavez" ? "1025678029" : "1028395027";
      const matchedInvoice =
        latestInvoices.find(
          (inv) =>
            inv.nitEmisor === expectedEmitter &&
            inv.totalMinor === (paidItem.decryptedCobro?.importeMinor ?? cartTotalMinor)
        ) ??
        latestInvoices[0] ??
        null;

      setStep4Receipt({
        merchantName:
          paidItem.decryptedCobro?.titularDestino ??
          (activeCartMerchant === "chavez" ? "FARMACIAS CHAVEZ S.A." : "FARMACORP S.A."),
        orderRef: step3OrderRef || paidItem.id,
        amountMinor: paidItem.decryptedCobro?.importeMinor ?? cartTotalMinor,
        buyerNit: buyerNit.trim(),
        buyerRazonSocial: buyerRazonSocial.trim() || "SIN NOMBRE",
        paidAtLabel: new Date().toLocaleTimeString("es-BO", { hour: "2-digit", minute: "2-digit" }),
        invoice: matchedInvoice
      });
      setShopStep(4);
      setToast("¡Pago completado! Tu factura electrónica con 13% de crédito ya está en Facturas y Pagos.");
    } finally {
      setShopBusy(false);
    }
  }

  async function handleDownloadF110Zip() {
    if (apiBaseUrl !== undefined) {
      const bundle = await apiCallJson<{
        periodYm?: string;
        eligibleInvoiceCount?: number;
        totalEligibleCredit13Minor?: number;
        zipBase64?: string;
        entryFileNames?: string[];
      }>("/api/bolivia/v1/siat-export-zip", "GET");
      if (bundle?.zipBase64) {
        triggerBase64ZipDownload(
          `Formulario110_${bundle.periodYm ?? "2026-11"}_Zensy.zip`,
          bundle.zipBase64
        );
        setToast(
          `Paquete .ZIP Formulario 110 descargado (${bundle.eligibleInvoiceCount ?? snapshot.siatInvoices.length} facturas · crédito ${formatMoneyMinor(bundle.totalEligibleCredit13Minor ?? snapshot.valid120dRcIva13Minor)}).`
        );
        return;
      }
    }
    const localCsv = [
      "NIT_EMISOR,NRO_FACTURA,CUF,FECHA,TOTAL_BS,CREDITO_13_BS",
      ...snapshot.siatInvoices.map(
        (inv) =>
          `${inv.nitEmisor},${inv.numeroFactura},${inv.cuf},${inv.issuedDateIso},${(inv.totalMinor / 100).toFixed(2)},${(inv.credit13Minor / 100).toFixed(2)}`
      )
    ].join("\n");
    triggerFileDownload("Formulario110_Zensy.csv", localCsv, "text/csv;charset=utf-8");
    setToast("Respaldo CSV local del Formulario 110 descargado.");
  }

  // Home Assistant submission
  async function handleAssistantSubmit(overrideText?: string) {
    const prompt = (overrideText ?? assistantInput).trim();
    if (!prompt) return;
    setAssistantInput("");
    setAssistantBusy(true);
    try {
      if (/hipervale|vale\s+hipermaxi/i.test(prompt)) {
        setAgentInitialPrompt(prompt);
        setActiveTab("assistant");
        setAgentZenMode(true);
        setAssistantReply("Abrí tu Asistente IA limpio con Hipervale × Zensy.");
        return;
      }
      const isMultiItemOrSuperPrompt =
        /coca\s*cola|pepsi|hipermaxi|fidalga|ic\s*norte|icnorte|amarket|pedidos\s*ya\s*market|supermercado|churrasco|merienda\s+escolar|despensa|lista\s+comparativa|carrito\s+listo|vaquita|inflaci[oó]n|botiqu[ií]n|reposici[oó]n|serie\s+semanal|men[uú]|cocin|receta|almuerzo|cena|desayuno|lonchera|comida\s+para|comer\s+toda\s+la\s+semana|familia\s+de\s+\d|feria/i.test(
          prompt
        ) || (prompt.includes(",") && /comprar|necesito|quiero|carrito|lista|presupuesto|semana|familia/i.test(prompt));
      if (isMultiItemOrSuperPrompt) {
        enterCleanAssistantZen(prompt);
        setAssistantReply(
          "Abrí tu Copiloto del Hogar Zensy (Menús + 5 Supermercados + Sobre Feria + Farmacias + Hipervale) con tu pedido."
        );
        return;
      }
      if (/aspirina|paracetamol|ibuprofeno|vitamina|bloqueador|solar|farmacia|farmacorp|ch[aá]vez/i.test(prompt)) {
        const cleanedQuery = prompt.replace(/^buscar\s+/i, "");
        setShopQuery(cleanedQuery);
        setActiveTab("shop");
        setShopStep(1);
        void runPharmacySearch(cleanedQuery);
        setAssistantReply("Abrí Comprar con el catálogo actualizado de Farmacorp y Farmacias Chávez.");
        return;
      }
      // Only route explicit bookkeeping notes to omnibar-parse (never hijack household budgets like "1500 bolivianos para la semana")
      const looksLikeExpenseNote =
        /\b\d{1,5}(?:[.,]\d{1,2})?\s*(?:bs|bolivianos?)\b/i.test(prompt) &&
        /\b(?:gast[eé]|anot[aá](?:me)?|pagu[eé]|vend[ií]|ingres[oó]|cobr[eé]|apunt[aá]|recibo\s+de\s+luz|mercader[ií]a)\b/i.test(prompt);
      if (looksLikeExpenseNote) {
        if (apiBaseUrl !== undefined) {
          const parsed = await apiCallJson<{
            accepted?: boolean;
            abstainedReasonEs?: string;
            drafts?: AssistantDraftCard[];
          }>("/api/bolivia/v1/omnibar-parse", "POST", { rawInputEsBo: prompt });
          if (parsed?.accepted && parsed.drafts?.length) {
            setDraftCards(parsed.drafts);
            setAssistantReply("Preparé este apunte para que lo revises antes de guardarlo.");
            return;
          }
          if (parsed?.abstainedReasonEs) {
            setAssistantReply(parsed.abstainedReasonEs);
            return;
          }
        }
        const m = prompt.match(/\b(\d{1,5}(?:[.,]\d{1,2})?)\b/);
        const minor = m?.[1] ? parseBoundedDecimalStringToMinor(m[1].replace(",", ".")) : 0;
        if (minor > 0) {
          setDraftCards([
            {
              draftId: `drf_${cryptoRandomHex(4)}`,
              kind: /negocio|venta|mercader/i.test(prompt) ? "GREMIAL_BUSINESS" : "HOME_EXPENSE",
              titleEs: prompt.slice(0, 48),
              amountMinor: minor,
              eligibleF110: /factura|luz|agua|cre/i.test(prompt)
            }
          ]);
          setAssistantReply("Revisa el monto y confirma si deseas guardarlo.");
          return;
        }
      }
      if (apiBaseUrl !== undefined) {
        const agentTurn = await apiCallJson<{
          turnId?: string;
          intentKind?: string;
          replyTextEs?: string;
          cardKind?: string;
        }>("/api/bolivia/v1/agent/turn", "POST", {
          city: shopCity,
          messageText: prompt,
          activePerks: agentActivePerks
        });
        if (agentTurn?.replyTextEs) {
          const richCards = new Set([
            "MEAL_BUDGET_PLAN",
            "BASKET_PLAN",
            "HIPERVALE_SERIES",
            "HIPERVALE_OPT",
            "VAQUITA_SPLIT",
            "INFLATION_REPORT",
            "REFILL_RADAR"
          ]);
          if (agentTurn.cardKind && richCards.has(agentTurn.cardKind)) {
            const nowId = Date.now();
            setAgentMessages((prev) => [
              ...prev,
              { id: `u_${nowId}`, role: "user", text: prompt },
              { id: `a_${nowId + 1}`, role: "agent", text: agentTurn.replyTextEs!, turn: agentTurn as AgentChatMessage["turn"] }
            ]);
            setActiveTab("assistant");
            setAgentZenMode(true);
            if (typeof window !== "undefined") {
              try {
                if (window.location.pathname !== "/asistente") {
                  window.history.pushState({ view: "asistente" }, "", "/asistente");
                }
              } catch {
                // ignore
              }
            }
            return;
          }
          setAssistantReply(agentTurn.replyTextEs);
          return;
        }
      }
      setAssistantReply(
        `Hoy tienes ${formatMoneyMinor(snapshot.budgetView.availableToSpendMinor ?? 0)} disponibles, ${formatMoneyMinor(snapshot.budgetView.reservedCommitmentsMinor)} reservados en QRs pendientes y ${formatMoneyMinor(snapshot.valid120dRcIva13Minor)} en crédito fiscal 13%.`
      );
    } finally {
      setAssistantBusy(false);
    }
  }

  async function handleConfirmDraft(draft: AssistantDraftCard) {
    if (apiBaseUrl !== undefined) {
      const confirmed = await apiCallJson("/api/bolivia/v1/confirm-a1-draft", "POST", {
        draftId: draft.draftId,
        kind: draft.kind,
        titleEs: draft.titleEs,
        amountMinor: draft.amountMinor
      });
      if (confirmed) await refreshState();
    } else {
      setSnapshot((prev) =>
        recomputeBudgetSnapshot({
          ...prev,
          gremialEntries: [
            {
              txId: `tx_${draft.draftId}`,
              amountMinor: draft.amountMinor,
              scope: draft.kind === "GREMIAL_BUSINESS" ? "MERCHANT_RESTOCK_COGS" : "HOUSEHOLD_EXPENSE",
              description: draft.titleEs
            },
            ...prev.gremialEntries
          ]
        })
      );
    }
    setDraftCards((prev) => prev.filter((d) => d.draftId !== draft.draftId));
    setToast(`Anotado: ${draft.titleEs} (${formatMoneyMinor(draft.amountMinor)}).`);
  }

  async function handleOpenQrPayModal(item: VaultQrItem) {
    const ch = await preparePaymentChallenge(item, item.encryptedRawQr || item.decryptedCobro?.idQR || item.id);
    if (!ch) return;
    setQrModalChallenge(ch);
    setQrModalStepUpChecked(!ch.requiresStepUp);
  }

  async function handleConfirmQrModalPay() {
    if (!qrModalChallenge) return;
    setQrPayingBusy(true);
    try {
      const { paidItem } = await executeSignedPayment(qrModalChallenge, qrModalStepUpChecked);
      if (paidItem) {
        setQrModalChallenge(null);
        setToast(
          paidItem.state === "EN_PROCESO"
            ? "Tu banco está terminando de confirmar este pago. No se repetirá el cobro."
            : "Pago confirmado con éxito."
        );
      }
    } finally {
      setQrPayingBusy(false);
    }
  }

  async function handleImportSiatInvoice(raw: string) {
    const clean = raw.trim();
    if (!clean) return;
    if (typeof navigator !== "undefined" && navigator.onLine === false) {
      queueOfflineItem("siat", clean, "Factura guardada sin conexión");
      setToast("Sin conexión: tu factura quedó en la cola local para sincronizar apenas vuelva tu señal.");
      return;
    }
    if (apiBaseUrl !== undefined) {
      const isXml = clean.startsWith("<");
      const ok = isXml
        ? await apiCallJson("/api/bolivia/v1/siat-xml", "POST", {
            xmlPayload: clean,
            userDeclaredCiNit: buyerNit.trim() || "4829104",
            isHomeUtilityRnd: false
          })
        : await apiCallJson("/api/bolivia/v1/siat-import", "POST", {
            rawQrOrPipe: clean,
            declaredTotalMinor: 0,
            issuedDateIso: "2026-11-26",
            linkedTxId: null
          });
      if (ok) {
        await refreshState();
        setToast("Factura registrada en tu Formulario 110 sin duplicar gastos.");
        return;
      }
    }
    const parsedUrl = isAllowedSiatUrl(clean);
    const inv: SiatInvoiceRecord = {
      id: `siat_${cryptoRandomHex(5)}`,
      userId: snapshot.userId,
      nitEmisor: parsedUrl?.searchParams.get("nit") ?? "1028113024",
      cuf: (parsedUrl?.searchParams.get("cuf") ?? `CUF-${cryptoRandomHex(10)}`).toUpperCase(),
      numeroFactura: parsedUrl?.searchParams.get("numero") ?? "48201",
      docKind: parsedUrl ? "SIAT_ONLINE" : "SIAT_XML_ELECTRONICA",
      issuedDateIso: "2026-11-26",
      totalMinor: 12_500,
      rcIvaBaseMinor: 12_500,
      credit13Minor: computeRcIva13MinorHalfEven(12_500),
      fiscalState: "CAPTURADA",
      within120Days: true,
      linkedPlannerTxIds: []
    };
    setSnapshot((prev) => recomputeBudgetSnapshot({ ...prev, siatInvoices: [inv, ...prev.siatInvoices] }));
    setToast("Factura agregada a tu Formulario 110.");
  }

  const pendingQrs = useMemo(
    () =>
      snapshot.vaultItems.filter(
        (v) =>
          (v.state === "PENDIENTE" || v.state === "EN_PROCESO") &&
          v.antiQuishLevel !== "QUISHING_SUSPECT_MISMATCH"
      ),
    [snapshot.vaultItems]
  );
  const alertQrs = useMemo(
    () =>
      snapshot.vaultItems.filter(
        (v) =>
          v.state === "REQUIERE_REVISION" ||
          v.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH" ||
          v.state === "VENCIDO"
      ),
    [snapshot.vaultItems]
  );
  const paidQrs = useMemo(
    () => snapshot.vaultItems.filter((v) => v.state === "PAGADO"),
    [snapshot.vaultItems]
  );
  const visibleQrs = qrFilter === "pending" ? pendingQrs : qrFilter === "alerts" ? alertQrs : paidQrs;

  const cycleTheme = () => {
    setTheme((t) => (t === "light" ? "dark" : t === "dark" ? "sunlight" : "light"));
  };
  const themeLabel = theme === "light" ? "Claro" : theme === "dark" ? "Oscuro" : "Modo Sol";

  const navItems: Array<{ id: ConsumerTab; label: string; shortLabel: string; icon: string; badge?: number }> = [
    { id: "assistant", label: "Asistente IA", shortLabel: "IA", icon: "sparkles" },
    { id: "home", label: "Inicio", shortLabel: "Inicio", icon: "house" },
    { id: "shop", label: "Comprar", shortLabel: "Comprar", icon: "shopping-bag", badge: cartLines.reduce((s, l) => s + l.qty, 0) || undefined },
    { id: "qrs", label: "Mis QRs", shortLabel: "QRs", icon: "qr-code", badge: pendingQrs.length || undefined },
    { id: "bills", label: "Facturas y Pagos", shortLabel: "Facturas", icon: "receipt-text", badge: snapshot.siatInvoices.length || undefined }
  ];

  const glassCardShadow =
    theme === "dark"
      ? "inset 0 1px 0 0 rgba(255,255,255,0.28), inset 1px 0 0 0 rgba(255,255,255,0.13), inset 0 -1px 0 0 rgba(255,126,179,0.14), 0 14px 32px -8px rgba(0,0,0,0.50)"
      : "inset 0 1.5px 0 0 rgba(255,255,255,0.92), inset 1px 0 0 0 rgba(255,255,255,0.50), inset 0 -1px 0 0 rgba(200,0,83,0.10), inset 0 0 22px 0 rgba(255,255,255,0.30), 0 12px 28px -8px rgba(15,23,42,0.11)";

  const glassPillShadow =
    theme === "dark"
      ? "inset 0 1px 0 0 rgba(255,255,255,0.22), 0 4px 12px -4px rgba(0,0,0,0.40)"
      : "inset 0 1px 0 0 rgba(255,255,255,0.88), 0 4px 12px -4px rgba(15,23,42,0.09)";

  const cardStyle: React.CSSProperties = {
    backgroundColor: colors.panel,
    border: `${colors.borderWidth} solid ${colors.border}`,
    borderRadius: "24px",
    padding: isMobile ? "16px" : "22px",
    boxSizing: "border-box",
    minWidth: 0,
    backdropFilter: isGlass ? "blur(20px) saturate(185%)" : undefined,
    WebkitBackdropFilter: isGlass ? "blur(20px) saturate(185%)" : undefined,
    boxShadow: isGlass ? glassCardShadow : isAndroidM3 ? "var(--ap-drop-shadow-sm)" : undefined
  };

  const moneyCardStyle: React.CSSProperties = {
    backgroundColor: colors.solidMoneyBg,
    border: `${colors.borderWidth} solid ${colors.border}`,
    borderRadius: "18px",
    padding: "14px 16px",
    boxSizing: "border-box",
    minWidth: 0,
    backdropFilter: isGlass ? "blur(14px) saturate(175%)" : undefined,
    WebkitBackdropFilter: isGlass ? "blur(14px) saturate(175%)" : undefined,
    boxShadow: isGlass ? glassPillShadow : undefined
  };

  const primaryBtnStyle: React.CSSProperties = {
    minHeight: "46px",
    padding: "10px 18px",
    borderRadius: "999px",
    border: theme === "sunlight" ? `2px solid ${colors.border}` : "none",
    backgroundColor: colors.accent,
    color: colors.accentText,
    fontWeight: 700,
    fontSize: "14px",
    cursor: "pointer",
    boxShadow: isGlass
      ? "inset 0 1px 0 0 rgba(255,255,255,0.36), 0 8px 20px -6px rgba(176,0,72,0.38)"
      : undefined
  };

  const secondaryBtnStyle: React.CSSProperties = {
    minHeight: "44px",
    padding: "9px 14px",
    borderRadius: "999px",
    border: `${colors.borderWidth} solid ${colors.border}`,
    backgroundColor: colors.solidMoneyBg,
    color: colors.text,
    fontWeight: 600,
    fontSize: "14px",
    cursor: "pointer",
    backdropFilter: isGlass ? "blur(12px) saturate(170%)" : undefined,
    WebkitBackdropFilter: isGlass ? "blur(12px) saturate(170%)" : undefined,
    boxShadow: isGlass ? glassPillShadow : undefined
  };

  const inputStyle: React.CSSProperties = {
    width: "100%",
    minHeight: "44px",
    padding: "10px 14px",
    borderRadius: "14px",
    border: `${colors.borderWidth} solid ${colors.border}`,
    backgroundColor: colors.solidMoneyBg,
    color: colors.text,
    fontSize: "15px",
    boxSizing: "border-box"
  };

  const openHipervaleFromAgent = useCallback(
    (
      lines: HipervaleLineUi[],
      tab: "optimize" | "issue" | "series" = "optimize",
      faceBob?: number,
      basketTotalMinor?: number
    ) => {
      setHipervaleInitialLines(lines);
      setHipervaleInitialTab(tab);
      setHipervaleInitialFaceBob(faceBob);
      setHipervaleBasketTotalMinor(basketTotalMinor);
      setHipervaleViewerToken(undefined);
      setHipervaleModalOpen(true);
    },
    []
  );

  const enterCleanAssistantZen = useCallback((prompt?: string) => {
    if (prompt) setAgentInitialPrompt(prompt);
    setActiveTab("assistant");
    setAgentZenMode(true);
    if (typeof window !== "undefined") {
      try {
        if (window.location.pathname !== "/asistente") {
          window.history.pushState({ view: "asistente" }, "", "/asistente");
        }
      } catch {
        // ignore
      }
    }
  }, []);

  const exitCleanAssistantZen = useCallback((targetTab: ConsumerTab = "home") => {
    setAgentZenMode(false);
    setActiveTab(targetTab);
    if (typeof window !== "undefined") {
      try {
        if (window.location.pathname === "/asistente") {
          window.history.replaceState({}, "", "/");
        }
      } catch {
        // ignore
      }
    }
  }, []);

  useEffect(() => {
    if (typeof window === "undefined") return;
    const onPop = () => {
      if (window.location.pathname.toLowerCase().startsWith("/asistente")) {
        setActiveTab("assistant");
        setAgentZenMode(true);
      } else {
        setAgentZenMode(false);
      }
    };
    window.addEventListener("popstate", onPop);
    return () => window.removeEventListener("popstate", onPop);
  }, []);

  // Full-Screen Independent Clean Conversational AI Experience (/asistente or Zen Mode)
  if (activeTab === "assistant" && agentZenMode) {
    return (
      <div
        data-testid="zensy-consumer-app-root"
        style={{
          position: "relative",
          minHeight: "100vh",
          width: "100%",
          maxWidth: "100vw",
          overflowX: "hidden",
          backgroundColor: colors.bg,
          color: colors.text,
          fontFamily: "var(--ap-font-body, 'Inter', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif)",
          lineHeight: 1.5,
          boxSizing: "border-box"
        }}
      >
        <AppetiteAmbientCanvas />
        <style>{`
          *, *::before, *::after { box-sizing: border-box; }
          button:focus-visible, a:focus-visible, input:focus-visible, select:focus-visible, summary:focus-visible {
            outline: 3px solid ${colors.accent};
            outline-offset: 2px;
          }
        `}</style>
        <div style={{ position: "relative", zIndex: 1 }}>
        <Suspense
          fallback={
            <main style={{ minHeight: "100vh", display: "flex", alignItems: "center", justifyContent: "center" }}>
              Cargando Asistente IA Bolivia...
            </main>
          }
        >
          <LazyAgenticChatScreen
            city={shopCity}
            onChangeCity={(next) => setShopCity(next)}
            availableMinor={snapshot.budgetView.availableToSpendMinor}
            initialPrompt={agentInitialPrompt}
            onConsumeInitialPrompt={() => setAgentInitialPrompt("")}
            messages={agentMessages}
            onMessagesChange={setAgentMessages}
            activePerks={agentActivePerks}
            onActivePerksChange={setAgentActivePerks}
            zenMode={true}
            onToggleZenMode={() => exitCleanAssistantZen("assistant")}
            onExitToDashboard={() => exitCleanAssistantZen("home")}
            onOpenHipervale={openHipervaleFromAgent}
            onOpenPharmacySearch={(q) => {
              exitCleanAssistantZen("shop");
              setShopQuery(q);
              setShopCategory("farmacias");
              setShopStep(1);
              void runPharmacySearch(q, shopCity);
            }}
            onOpenVaultQrs={() => exitCleanAssistantZen("qrs")}
            onRefreshState={refreshState}
            isMobile={isMobile}
            colors={colors}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
          />
        </Suspense>
        {hipervaleModalOpen && (
          <Suspense fallback={null}>
            <LazyHipervaleWowModal
              open={hipervaleModalOpen}
              onClose={() => {
                setHipervaleModalOpen(false);
                setHipervaleViewerToken(undefined);
              }}
              city={shopCity}
              cityLabel={CITY_LABELS[shopCity]}
              initialLines={hipervaleInitialLines}
              initialTab={hipervaleInitialTab}
              initialFaceBob={hipervaleInitialFaceBob}
              initialBasketTotalMinor={hipervaleBasketTotalMinor}
              publicViewerToken={hipervaleViewerToken}
              colors={modalColors}
              apiBaseUrl={apiBaseUrl}
              sandboxBearerToken={sandboxBearerToken}
              isMobile={isMobile}
            />
          </Suspense>
        )}
        </div>
      </div>
    );
  }

  return (
    <div
      data-testid="zensy-consumer-app-root"
      style={{
        position: "relative",
        minHeight: "100vh",
        width: "100%",
        maxWidth: "100vw",
        overflowX: "hidden",
        backgroundColor: colors.bg,
        color: colors.text,
        fontFamily: "var(--ap-font-body, 'Inter', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif)",
        lineHeight: 1.5,
        boxSizing: "border-box",
        display: "flex",
        flexDirection: isDesktop ? "row" : "column"
      }}
    >
      <AppetiteAmbientCanvas />
      <style>{`
        *, *::before, *::after { box-sizing: border-box; }
        button:focus-visible, a:focus-visible, input:focus-visible, select:focus-visible, summary:focus-visible {
          outline: 3px solid ${colors.accent};
          outline-offset: 2px;
        }
        html[data-platform^="ios"]:not([data-theme="sunlight"]) [data-testid="zensy-consumer-app-root"] main section {
          -webkit-backdrop-filter: blur(20px) saturate(185%);
          backdrop-filter: blur(20px) saturate(185%);
        }
      `}</style>

      {/* Desktop Left Sidebar */}
      {isDesktop && (
        <aside
          aria-label="Navegación principal"
          style={{
            width: "248px",
            flexShrink: 0,
            backgroundColor: isGlass ? "transparent" : colors.navBg,
            borderRight: `${colors.borderWidth} solid ${colors.border}`,
            padding: "24px 16px",
            display: "flex",
            flexDirection: "column",
            justifyContent: "space-between",
            position: "sticky",
            top: 0,
            zIndex: 30,
            height: "100vh"
          }}
        >
          {isGlass && <AppetiteGlassLayer variant="regular" borderRadius="0px" />}
          <div style={{ position: "relative", zIndex: 1 }}>
            <div style={{ padding: "0 8px 20px", display: "flex", alignItems: "center", gap: "10px" }}>
              <div
                aria-hidden="true"
                style={{
                  width: "36px",
                  height: "36px",
                  borderRadius: "12px",
                  backgroundColor: colors.accent,
                  display: "flex",
                  alignItems: "center",
                  justifyContent: "center",
                  flexShrink: 0
                }}
              >
                <AppetiteIcon name="Icon / Animated / sparkles-twinkle" size={19} color={colors.accentText} />
              </div>
              <div style={{ minWidth: 0 }}>
                <div style={{ fontFamily: "var(--ap-font-heading)", fontSize: "17px", fontWeight: 700, letterSpacing: "-0.02em" }}>
                  Zensy Asistente
                </div>
                <div style={{ fontSize: "12px", color: colors.muted, marginTop: "1px" }}>
                  Bolivia · Bs 0,00 en custodia
                </div>
              </div>
            </div>
            <nav aria-label="Secciones" style={{ display: "flex", flexDirection: "column", gap: "6px" }}>
              {navItems.map((n) => {
                const active = activeTab === n.id;
                return (
                  <button
                    key={n.id}
                    type="button"
                    data-testid={`consumer-nav-${n.id}`}
                    aria-current={active ? "page" : undefined}
                    onClick={() => {
                      triggerAppetiteHaptic("selection");
                      setActiveTab(n.id);
                    }}
                    style={{
                      display: "flex",
                      alignItems: "center",
                      justifyContent: "space-between",
                      width: "100%",
                      minHeight: "46px",
                      padding: "10px 14px",
                      borderRadius: "999px",
                      border: active ? `1px solid ${colors.accent}` : "1px solid transparent",
                      backgroundColor: active ? colors.accent : "transparent",
                      color: active ? colors.accentText : colors.text,
                      fontWeight: active ? 700 : 600,
                      fontSize: "14px",
                      cursor: "pointer",
                      textAlign: "left"
                    }}
                  >
                    <span style={{ display: "inline-flex", alignItems: "center", gap: "10px" }}>
                      <AppetiteIcon name={n.icon} size={18} color={active ? colors.accentText : colors.muted} />
                      <span>{n.label}</span>
                    </span>
                    {n.badge ? (
                      <span
                        style={{
                          fontSize: "12px",
                          fontWeight: 700,
                          padding: "2px 8px",
                          borderRadius: "999px",
                          backgroundColor: active ? "rgba(255,255,255,0.22)" : colors.badgeBg,
                          color: active ? colors.accentText : colors.badgeText
                        }}
                      >
                        {n.badge}
                      </span>
                    ) : null}
                  </button>
                );
              })}
            </nav>
          </div>

          <div style={{ position: "relative", zIndex: 1, display: "flex", flexDirection: "column", gap: "10px", paddingTop: "16px", borderTop: `1px solid ${colors.border}` }}>
            <button
              type="button"
              onClick={() => setAccountModalSection("plans")}
              style={{ ...secondaryBtnStyle, width: "100%", textAlign: "left", fontSize: "13px" }}
            >
              Planes en Bs y beneficios
            </button>
            <a
              href="/lab"
              data-testid="consumer-open-lab-link"
              style={{
                fontSize: "12px",
                color: colors.muted,
                textDecoration: "underline",
                padding: "4px 6px"
              }}
            >
              Modo Pruebas / Consola Lab →
            </a>
          </div>
        </aside>
      )}

      {/* Main Column */}
      <div
        style={{
          position: "relative",
          zIndex: 1,
          flex: 1,
          minWidth: 0,
          display: "flex",
          flexDirection: "column",
          paddingBottom: isMobile ? "92px" : "24px"
        }}
      >
        {/* Sticky Frosted Liquid Glass Header (Appetite 2.6 iOS Glass / Android M3 Elevation) */}
        <header
          style={{
            position: "sticky",
            top: 0,
            zIndex: 35,
            backgroundColor: isGlass ? "transparent" : colors.navBg,
            borderBottom: `${colors.borderWidth} solid ${colors.border}`,
            boxShadow: isAndroidM3 ? "var(--ap-drop-shadow-xs)" : undefined,
            padding: isMobile ? "12px 14px" : "14px 28px",
            display: "flex",
            flexWrap: "wrap",
            alignItems: "center",
            justifyContent: "space-between",
            gap: "10px"
          }}
        >
          {isGlass && <AppetiteGlassLayer variant="regular" borderRadius="0px" />}
          <div style={{ position: "relative", zIndex: 1, minWidth: 0 }}>
            <h1 style={{ margin: 0, fontFamily: "var(--ap-font-heading)", fontSize: isMobile ? "17px" : "20px", fontWeight: 700, letterSpacing: "-0.02em" }}>
              Zensy Asistente Bolivia
            </h1>
            <div style={{ fontSize: "12px", color: colors.muted }}>
              Bs 0,00 en custodia · Pagos directos desde tu banco
            </div>
          </div>

          <div style={{ position: "relative", zIndex: 1, display: "flex", flexWrap: "wrap", alignItems: "center", gap: "8px" }}>
            <button
              type="button"
              data-testid="consumer-freeze-toggle-btn"
              aria-pressed={freezeActive}
              onClick={() => {
                triggerAppetiteHaptic("warning");
                void handleToggleFreeze();
              }}
              style={{
                ...secondaryBtnStyle,
                display: "inline-flex",
                alignItems: "center",
                gap: "6px",
                padding: "8px 12px",
                fontSize: "13px",
                backgroundColor: freezeActive ? colors.dangerBg : colors.solidMoneyBg,
                color: freezeActive ? colors.dangerText : colors.text,
                borderColor: freezeActive ? colors.dangerText : colors.border
              }}
            >
              <AppetiteIcon name={freezeActive ? "lock" : "shield"} size={15} color={freezeActive ? colors.dangerText : colors.text} />
              <span>{freezeActive ? "Pagos congelados" : "Congelar pagos"}</span>
            </button>
            <button
              type="button"
              data-testid="consumer-platform-toggle-btn"
              onClick={() => {
                triggerAppetiteHaptic("selection");
                togglePlatform();
              }}
              aria-label={`Alternar estilo de plataforma. Actual: ${platform === "ios" ? "iOS Glass" : "Android M3"}`}
              style={{
                ...secondaryBtnStyle,
                display: "inline-flex",
                alignItems: "center",
                gap: "6px",
                padding: "8px 12px",
                fontSize: "13px"
              }}
            >
              <AppetiteIcon name={platform === "ios" ? "smartphone" : "tablet-smartphone"} size={15} color={colors.text} />
              <span>{platform === "ios" ? "iOS Glass" : "Android M3"}</span>
            </button>
            <button
              type="button"
              data-testid="consumer-theme-cycle-btn"
              onClick={() => {
                triggerAppetiteHaptic("selection");
                cycleTheme();
              }}
              aria-label={`Cambiar tema visual. Tema actual: ${themeLabel}`}
              style={{
                ...secondaryBtnStyle,
                display: "inline-flex",
                alignItems: "center",
                gap: "6px",
                padding: "8px 12px",
                fontSize: "13px"
              }}
            >
              <AppetiteIcon name={theme === "dark" ? "moon" : "sun"} size={15} color={colors.text} />
              <span>Tema: {themeLabel}</span>
            </button>
            <button
              type="button"
              data-testid="consumer-account-btn"
              onClick={() => setAccountModalSection("auth")}
              style={{
                ...primaryBtnStyle,
                display: "inline-flex",
                alignItems: "center",
                gap: "6px",
                padding: "8px 14px",
                fontSize: "13px"
              }}
            >
              <AppetiteIcon name="user-check" size={15} color={colors.accentText} />
              <span>
                {authMe.authenticated && authMe.user && !authMe.user.isGuestDemo
                  ? authMe.user.displayName
                  : "Mi Cuenta"}
              </span>
            </button>
          </div>
        </header>

        {freezeActive && (
          <div
            role="alert"
            data-testid="consumer-freeze-banner"
            style={{
              backgroundColor: colors.dangerBg,
              color: colors.dangerText,
              padding: "10px 20px",
              fontSize: "13px",
              fontWeight: 700,
              textAlign: "center",
              borderBottom: `${colors.borderWidth} solid ${colors.dangerText}`
            }}
          >
            🔒 Interruptor de emergencia activo: los pagos rápidos con Zensy están congelados hasta que los reactives.
          </div>
        )}

        {/* Tablet / Z Fold 7 Top Nav Pills */}
        {isFoldOrTablet && (
          <nav
            aria-label="Secciones principales"
            style={{
              display: "flex",
              gap: "8px",
              padding: "12px 24px 0",
              flexWrap: "wrap"
            }}
          >
            {navItems.map((n) => {
              const active = activeTab === n.id;
              return (
                <button
                  key={n.id}
                  type="button"
                  data-testid={`consumer-nav-${n.id}`}
                  aria-current={active ? "page" : undefined}
                  onClick={() => setActiveTab(n.id)}
                  style={{
                    minHeight: "44px",
                    padding: "8px 16px",
                    borderRadius: "999px",
                    border: `${colors.borderWidth} solid ${active ? colors.accent : colors.border}`,
                    backgroundColor: active ? colors.accent : colors.panel,
                    color: active ? colors.accentText : colors.text,
                    fontWeight: 700,
                    fontSize: "14px",
                    cursor: "pointer"
                  }}
                >
                  {n.label}
                  {n.badge ? ` (${n.badge})` : ""}
                </button>
              );
            })}
          </nav>
        )}

        {/* Calm Live Status Banner */}
        {toast ? (
          <div
            role="status"
            aria-live="polite"
            data-testid="consumer-status-banner"
            style={{
              maxWidth: "960px",
              width: "100%",
              margin: isMobile ? "12px auto 0" : "16px auto 0",
              padding: isMobile ? "0 14px" : "0 28px"
            }}
          >
            <div
              style={{
                backgroundColor: colors.okBg,
                color: colors.okText,
                border: `${colors.borderWidth} solid ${colors.border}`,
                borderRadius: "12px",
                padding: "10px 14px",
                fontSize: "13px",
                fontWeight: 600,
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                gap: "10px"
              }}
            >
              <span>{toast}</span>
              <button
                type="button"
                aria-label="Cerrar aviso"
                onClick={() => setToast("")}
                style={{
                  background: "transparent",
                  border: "none",
                  color: colors.okText,
                  fontWeight: 800,
                  cursor: "pointer",
                  minWidth: "32px",
                  minHeight: "32px"
                }}
              >
                ×
              </button>
            </div>
          </div>
        ) : null}

        {/* Content Surface */}
        <main
          style={{
            flex: 1,
            width: "100%",
            maxWidth: "960px",
            margin: "0 auto",
            padding: isMobile ? "14px" : "24px 28px",
            display: "flex",
            flexDirection: "column",
            gap: "20px",
            minWidth: 0
          }}
        >
          {/* ======================== 0. ASISTENTE IA (EMBEDDED MODE) ======================== */}
          {activeTab === "assistant" && (
            <Suspense
              fallback={<div style={{ fontSize: "13px", color: colors.muted }}>Cargando Asistente IA...</div>}
            >
              <LazyAgenticChatScreen
                city={shopCity}
                onChangeCity={(next) => setShopCity(next)}
                availableMinor={snapshot.budgetView.availableToSpendMinor}
                initialPrompt={agentInitialPrompt}
                onConsumeInitialPrompt={() => setAgentInitialPrompt("")}
                messages={agentMessages}
                onMessagesChange={setAgentMessages}
                activePerks={agentActivePerks}
                onActivePerksChange={setAgentActivePerks}
                zenMode={false}
                onToggleZenMode={() => enterCleanAssistantZen()}
                onExitToDashboard={() => exitCleanAssistantZen("home")}
                onOpenHipervale={openHipervaleFromAgent}
                onOpenPharmacySearch={(q) => {
                  setShopQuery(q);
                  setActiveTab("shop");
                  setShopCategory("farmacias");
                  setShopStep(1);
                  void runPharmacySearch(q, shopCity);
                }}
                onOpenVaultQrs={() => setActiveTab("qrs")}
                onRefreshState={refreshState}
                isMobile={isMobile}
                colors={colors}
                apiBaseUrl={apiBaseUrl}
                sandboxBearerToken={sandboxBearerToken}
              />
            </Suspense>
          )}

          {/* ======================== 1. INICIO ======================== */}
          {activeTab === "home" && (
            <>
              <section aria-label="Resumen de tu dinero" style={cardStyle}>
                <div
                  style={{
                    display: "flex",
                    flexWrap: "wrap",
                    justifyContent: "space-between",
                    alignItems: "center",
                    gap: "12px",
                    marginBottom: "16px"
                  }}
                >
                  <div>
                    <h2 style={{ margin: 0, fontSize: "18px", fontWeight: 800 }}>Tu resumen de hoy</h2>
                    <div style={{ fontSize: "13px", color: colors.muted }}>
                      Sin duplicar gastos ni facturas
                    </div>
                  </div>
                  <div
                    role="group"
                    aria-label="Espacio financiero"
                    style={{ display: "inline-flex", gap: "6px" }}
                  >
                    <button
                      type="button"
                      data-testid="consumer-space-personal"
                      aria-pressed={spaceMode === "personal"}
                      onClick={() => setSpaceMode("personal")}
                      style={{
                        minHeight: "40px",
                        padding: "6px 14px",
                        borderRadius: "999px",
                        border: `${colors.borderWidth} solid ${colors.border}`,
                        backgroundColor: spaceMode === "personal" ? colors.accent : colors.solidMoneyBg,
                        color: spaceMode === "personal" ? colors.accentText : colors.text,
                        fontWeight: 700,
                        fontSize: "13px",
                        cursor: "pointer"
                      }}
                    >
                      Personal
                    </button>
                    <button
                      type="button"
                      data-testid="consumer-space-business"
                      aria-pressed={spaceMode === "business"}
                      onClick={() => setSpaceMode("business")}
                      style={{
                        minHeight: "40px",
                        padding: "6px 14px",
                        borderRadius: "999px",
                        border: `${colors.borderWidth} solid ${colors.border}`,
                        backgroundColor: spaceMode === "business" ? colors.accent : colors.solidMoneyBg,
                        color: spaceMode === "business" ? colors.accentText : colors.text,
                        fontWeight: 700,
                        fontSize: "13px",
                        cursor: "pointer"
                      }}
                    >
                      Mi Negocio
                    </button>
                  </div>
                </div>

                {spaceMode === "personal" ? (
                  <div
                    style={{
                      display: "grid",
                      gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))",
                      gap: "12px"
                    }}
                  >
                    <div style={moneyCardStyle} data-testid="consumer-kpi-available">
                      <div style={{ fontSize: "12px", color: colors.muted, fontWeight: 600 }}>
                        Disponible real hoy
                      </div>
                      <div style={{ fontSize: "24px", fontWeight: 800, marginTop: "4px" }}>
                        {snapshot.budgetView.availableToSpendMinor !== null
                          ? formatMoneyMinor(snapshot.budgetView.availableToSpendMinor)
                          : "Por actualizar"}
                      </div>
                    </div>
                    <div style={moneyCardStyle}>
                      <div style={{ fontSize: "12px", color: colors.muted, fontWeight: 600 }}>
                        Reservado en QRs pendientes
                      </div>
                      <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
                        {formatMoneyMinor(snapshot.budgetView.reservedCommitmentsMinor)}
                      </div>
                    </div>
                    <div style={moneyCardStyle}>
                      <div style={{ fontSize: "12px", color: colors.muted, fontWeight: 600 }}>
                        Crédito 13% Form. 110
                      </div>
                      <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px", color: colors.okText }}>
                        {formatMoneyMinor(snapshot.valid120dRcIva13Minor)}
                      </div>
                    </div>
                  </div>
                ) : (
                  <div
                    style={{
                      display: "grid",
                      gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))",
                      gap: "12px"
                    }}
                  >
                    <div style={moneyCardStyle}>
                      <div style={{ fontSize: "12px", color: colors.muted, fontWeight: 600 }}>
                        Ventas QR del día
                      </div>
                      <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
                        {formatMoneyMinor(snapshot.gremialSummary.grossMerchantSalesMinor)}
                      </div>
                    </div>
                    <div style={moneyCardStyle}>
                      <div style={{ fontSize: "12px", color: colors.muted, fontWeight: 600 }}>
                        Reposición mercadería
                      </div>
                      <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
                        {formatMoneyMinor(snapshot.gremialSummary.merchantRestockCogsMinor)}
                      </div>
                    </div>
                    <div style={moneyCardStyle}>
                      <div style={{ fontSize: "12px", color: colors.muted, fontWeight: 600 }}>
                        Margen libre de tu negocio
                      </div>
                      <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px", color: colors.okText }}>
                        {formatMoneyMinor(snapshot.gremialSummary.netMerchantMarginMinor)}
                      </div>
                    </div>
                  </div>
                )}

                {/* Appetite Donut Visualization: Single-Count Budget / Gremial Breakdown */}
                <div
                  style={{
                    ...moneyCardStyle,
                    marginTop: "14px",
                    padding: "14px 16px"
                  }}
                >
                  <AppetiteChartDonut
                    testId="consumer-budget-donut-chart"
                    size={132}
                    ariaLabel={
                      spaceMode === "personal"
                        ? "Distribución de tu saldo disponible, QRs pendientes y crédito 13% F-110"
                        : "Distribución de ventas QR, reposición de mercadería y margen libre del negocio"
                    }
                    centerLabel={spaceMode === "personal" ? "Disponible" : "Margen"}
                    centerValue={
                      spaceMode === "personal"
                        ? snapshot.budgetView.availableToSpendMinor !== null
                          ? formatMoneyMinor(snapshot.budgetView.availableToSpendMinor)
                          : "—"
                        : formatMoneyMinor(snapshot.gremialSummary.netMerchantMarginMinor)
                    }
                    slices={
                      spaceMode === "personal"
                        ? [
                            {
                              label: "Disponible para gastar",
                              value: Math.max(0, snapshot.budgetView.availableToSpendMinor ?? 0),
                              displayValue:
                                snapshot.budgetView.availableToSpendMinor !== null
                                  ? formatMoneyMinor(snapshot.budgetView.availableToSpendMinor)
                                  : "Bs 0,00"
                            },
                            {
                              label: "Reservado en QRs",
                              value: Math.max(0, snapshot.budgetView.reservedCommitmentsMinor),
                              displayValue: formatMoneyMinor(snapshot.budgetView.reservedCommitmentsMinor)
                            },
                            {
                              label: "Crédito 13% F-110",
                              value: Math.max(0, snapshot.valid120dRcIva13Minor),
                              displayValue: formatMoneyMinor(snapshot.valid120dRcIva13Minor)
                            }
                          ]
                        : [
                            {
                              label: "Margen libre negocio",
                              value: Math.max(0, snapshot.gremialSummary.netMerchantMarginMinor),
                              displayValue: formatMoneyMinor(snapshot.gremialSummary.netMerchantMarginMinor)
                            },
                            {
                              label: "Reposición mercadería",
                              value: Math.max(0, snapshot.gremialSummary.merchantRestockCogsMinor),
                              displayValue: formatMoneyMinor(snapshot.gremialSummary.merchantRestockCogsMinor)
                            },
                            {
                              label: "Traspaso hogar",
                              value: Math.max(0, snapshot.gremialSummary.internalMarginTransferredToHomeMinor),
                              displayValue: formatMoneyMinor(snapshot.gremialSummary.internalMarginTransferredToHomeMinor)
                            }
                          ]
                    }
                  />
                </div>

                {/* 2 Primary Quick Actions */}
                <div
                  style={{
                    display: "grid",
                    gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                    gap: "12px",
                    marginTop: "18px"
                  }}
                >
                  <button
                    type="button"
                    data-testid="consumer-quick-buy"
                    onClick={() => {
                      setActiveTab("shop");
                      setShopStep(1);
                    }}
                    style={{
                      ...primaryBtnStyle,
                      minHeight: "58px",
                      display: "flex",
                      flexDirection: "column",
                      alignItems: "flex-start",
                      justifyContent: "center",
                      textAlign: "left"
                    }}
                  >
                    <span style={{ fontSize: "15px", fontWeight: 800 }}>Buscar y comprar</span>
                    <span style={{ fontSize: "12px", opacity: 0.92, fontWeight: 500 }}>
                      5 Supermercados (incl. PedidosYa Market), Farmacias, Voz IA e Hipervale
                    </span>
                  </button>
                  <button
                    type="button"
                    data-testid="consumer-quick-qr"
                    onClick={() => setActiveTab("qrs")}
                    style={{
                      ...secondaryBtnStyle,
                      minHeight: "58px",
                      display: "flex",
                      flexDirection: "column",
                      alignItems: "flex-start",
                      justifyContent: "center",
                      textAlign: "left"
                    }}
                  >
                    <span style={{ fontSize: "15px", fontWeight: 800 }}>Escanear o subir QR</span>
                    <span style={{ fontSize: "12px", color: colors.muted, fontWeight: 500 }}>
                      Verificamos el banco antes de pagar ({pendingQrs.length} pendiente{pendingQrs.length === 1 ? "" : "s"})
                    </span>
                  </button>
                </div>
              </section>

              {/* Calm Assistant Card (F-01 unified entry -> independent /asistente Zen screen) */}
              <section aria-label="Asistente Bolivia" style={cardStyle}>
                <div style={{ display: "flex", flexWrap: "wrap", justifyContent: "space-between", alignItems: "center", gap: "8px", marginBottom: "6px" }}>
                  <h2 style={{ margin: 0, fontSize: "17px", fontWeight: 800 }}>
                    Asistente IA · Compras, Voz y Presupuesto
                  </h2>
                  <button
                    type="button"
                    data-testid="consumer-open-clean-assistant-btn"
                    onClick={() => enterCleanAssistantZen()}
                    style={{
                      minHeight: "38px",
                      padding: "6px 12px",
                      borderRadius: "999px",
                      border: `1px solid ${colors.accent}`,
                      backgroundColor: colors.accent,
                      color: colors.accentText,
                      fontWeight: 700,
                      fontSize: "12px",
                      cursor: "pointer"
                    }}
                  >
                    ✨ Pantalla limpia IA →
                  </button>
                </div>
                <p style={{ margin: "0 0 12px", fontSize: "13px", color: colors.muted }}>
                  Pide listas en 5 supermercados (incl. PedidosYa Market) y farmacias, arma vaquitas, exprime Hipervales o anota gastos. Confirmación humana obligatoria.
                </p>
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    void handleAssistantSubmit();
                  }}
                  style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}
                >
                  <label htmlFor="consumer-assistant-input" style={{ position: "absolute", left: "-9999px" }}>
                    Escribe tu consulta o gasto
                  </label>
                  <input
                    id="consumer-assistant-input"
                    data-testid="consumer-assistant-input"
                    type="text"
                    value={assistantInput}
                    onChange={(e) => setAssistantInput(e.target.value)}
                    placeholder="Ej. 4 Coca-Colas, 3 Pepsi Black, churrasco 10 pers. o anotar 45 Bs"
                    style={{ ...inputStyle, flex: "1 1 220px" }}
                  />
                  <button
                    type="submit"
                    data-testid="consumer-assistant-send"
                    disabled={assistantBusy}
                    style={primaryBtnStyle}
                  >
                    {assistantBusy ? "Pensando..." : "Enviar"}
                  </button>
                </form>

                <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginTop: "10px", alignItems: "center" }}>
                  <input
                    ref={homePhotoInputRef}
                    type="file"
                    accept="image/*"
                    aria-label="Subir foto de recibo para lectura visual"
                    style={{ display: "none" }}
                    onChange={(e) => {
                      const f = e.target.files?.[0];
                      if (f) void handleHomeReceiptPhoto(f);
                      e.target.value = "";
                    }}
                  />
                  <button
                    type="button"
                    data-testid="consumer-home-voice-btn"
                    onClick={() => void handleVoiceRecordToggle()}
                    style={{
                      ...secondaryBtnStyle,
                      minHeight: "40px",
                      padding: "6px 12px",
                      fontSize: "13px",
                      backgroundColor: voiceRecording ? colors.dangerBg : colors.solidMoneyBg,
                      color: voiceRecording ? colors.dangerText : colors.text
                    }}
                  >
                    {voiceRecording ? "⏹ Detener dictado" : "🎙️ Hablar con el Asistente"}
                  </button>
                  <button
                    type="button"
                    data-testid="consumer-home-ocr-photo-btn"
                    disabled={homeOcrBusy}
                    onClick={() => homePhotoInputRef.current?.click()}
                    style={{ ...secondaryBtnStyle, minHeight: "40px", padding: "6px 12px", fontSize: "13px" }}
                  >
                    {homeOcrBusy ? "Leyendo foto..." : "📷 Foto recibo"}
                  </button>
                  {offlineQueue.length > 0 && (
                    <button
                      type="button"
                      data-testid="consumer-offline-sync-btn"
                      onClick={() => void handleSyncOfflineQueue()}
                      style={{
                        ...secondaryBtnStyle,
                        minHeight: "40px",
                        padding: "6px 12px",
                        fontSize: "12px",
                        backgroundColor: colors.warnBg,
                        color: colors.warnText
                      }}
                    >
                      Pendientes sin conexión ({offlineQueue.length}) · Sincronizar
                    </button>
                  )}
                  {[
                    "Buscar bloqueador solar",
                    "Anoté 45 Bs de trufi al centro",
                    "¿Cuánto tengo disponible hoy?"
                  ].map((chip) => (
                    <button
                      key={chip}
                      type="button"
                      onClick={() => void handleAssistantSubmit(chip)}
                      style={{
                        minHeight: "38px",
                        padding: "6px 12px",
                        borderRadius: "999px",
                        border: `${colors.borderWidth} solid ${colors.border}`,
                        backgroundColor: colors.subtleBg,
                        color: colors.text,
                        fontSize: "12px",
                        fontWeight: 600,
                        cursor: "pointer"
                      }}
                    >
                      {chip}
                    </button>
                  ))}
                </div>

                {assistantReply ? (
                  <div
                    data-testid="consumer-assistant-reply"
                    style={{
                      marginTop: "12px",
                      padding: "12px 14px",
                      borderRadius: "12px",
                      backgroundColor: colors.subtleBg,
                      border: `${colors.borderWidth} solid ${colors.border}`,
                      fontSize: "14px"
                    }}
                  >
                    {assistantReply}
                  </div>
                ) : null}

                {draftCards.length > 0 && (
                  <div style={{ display: "flex", flexDirection: "column", gap: "10px", marginTop: "12px" }}>
                    {draftCards.map((d) => (
                      <div
                        key={d.draftId}
                        style={{
                          ...moneyCardStyle,
                          display: "flex",
                          flexWrap: "wrap",
                          justifyContent: "space-between",
                          alignItems: "center",
                          gap: "10px"
                        }}
                      >
                        <div>
                          <div style={{ fontWeight: 700, fontSize: "14px" }}>{d.titleEs}</div>
                          <div style={{ fontSize: "13px", color: colors.muted }}>
                            {formatMoneyMinor(d.amountMinor)} ·{" "}
                            {d.kind === "GREMIAL_BUSINESS" ? "Mi Negocio" : "Personal"}
                          </div>
                        </div>
                        <div style={{ display: "flex", gap: "8px" }}>
                          <button
                            type="button"
                            onClick={() => void handleConfirmDraft(d)}
                            style={{ ...primaryBtnStyle, minHeight: "40px", padding: "6px 14px" }}
                          >
                            Confirmar
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              setDraftCards((prev) => prev.filter((x) => x.draftId !== d.draftId))
                            }
                            style={{ ...secondaryBtnStyle, minHeight: "40px", padding: "6px 12px" }}
                          >
                            Descartar
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </section>
            </>
          )}

          {/* ======================== 2. COMPRAR (4-STEP FLOW + MARKETS) ======================== */}
          {activeTab === "shop" && (
            <>
              {/* Category Switcher Pills */}
              <div
                role="tablist"
                aria-label="Categorías de compras y ahorro"
                style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}
              >
                {[
                  { id: "copilot" as const, label: "Lista Voz & IA" },
                  { id: "super" as const, label: "Supermercados (5)" },
                  { id: "farmacias" as const, label: "Farmacias" },
                  { id: "electro" as const, label: "Electro y Cuotas" },
                  { id: "savings" as const, label: "Ahorro Hogar" }
                ].map((cat) => {
                  const active = shopCategory === cat.id;
                  return (
                    <button
                      key={cat.id}
                      type="button"
                      role="tab"
                      aria-selected={active}
                      data-testid={`consumer-shop-cat-${cat.id}`}
                      onClick={() => setShopCategory(cat.id)}
                      style={{
                        minHeight: "42px",
                        padding: "8px 15px",
                        borderRadius: "999px",
                        border: `${colors.borderWidth} solid ${active ? colors.accent : colors.border}`,
                        backgroundColor: active ? colors.accent : colors.panel,
                        color: active ? colors.accentText : colors.text,
                        fontWeight: 700,
                        fontSize: "13px",
                        cursor: "pointer"
                      }}
                    >
                      {cat.label}
                    </button>
                  );
                })}
              </div>

              {shopCategory === "copilot" ? (
                <section aria-label="Copiloto de lista por voz y carrito inteligente" style={cardStyle}>
                  <Suspense fallback={<div style={{ fontSize: "13px", color: colors.muted }}>Cargando copiloto de compras...</div>}>
                    <LazySmartBasketCopilotPanel
                      city={shopCity}
                      cityLabel={CITY_LABELS[shopCity]}
                      initialPrompt={copilotInitialPrompt}
                      isMobile={isMobile}
                      colors={colors}
                      apiBaseUrl={apiBaseUrl}
                      sandboxBearerToken={sandboxBearerToken}
                      onOpenHipervale={(lines, tab = "optimize") => {
                        setHipervaleInitialLines(lines);
                        setHipervaleInitialTab(tab);
                        setHipervaleViewerToken(undefined);
                        setHipervaleModalOpen(true);
                      }}
                      onOpenPharmacySearch={(q) => {
                        setShopQuery(q);
                        setShopCategory("farmacias");
                        setShopStep(1);
                        void runPharmacySearch(q, shopCity);
                      }}
                    />
                  </Suspense>
                </section>
              ) : shopCategory !== "farmacias" ? (
                <section aria-label="Comparador de mercados y ahorro" style={cardStyle}>
                  <Suspense fallback={<div style={{ fontSize: "13px", color: colors.muted }}>Cargando comparador...</div>}>
                    <LazyMarketsAndSavingsPanel
                      mode={shopCategory}
                      city={shopCity}
                      cityLabel={CITY_LABELS[shopCity]}
                      isMobile={isMobile}
                      colors={colors}
                      apiBaseUrl={apiBaseUrl}
                      sandboxBearerToken={sandboxBearerToken}
                      onLaunchCopilotWithPrompt={(p) => {
                        setCopilotInitialPrompt(p);
                        setShopCategory("copilot");
                      }}
                      onLaunchHipervaleWow={() => {
                        setHipervaleInitialLines([]);
                        setHipervaleInitialTab("optimize");
                        setHipervaleViewerToken(undefined);
                        setHipervaleModalOpen(true);
                      }}
                    />
                  </Suspense>
                </section>
              ) : (
                <section aria-label="Compra asistida en farmacias" style={cardStyle}>
                <div style={{ marginBottom: "16px" }}>
                  <h2 style={{ margin: 0, fontSize: "19px", fontWeight: 800 }}>
                    Compra en farmacias con QR verificado
                  </h2>
                  <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
                    Compara precios reales en Farmacorp y Farmacias Chávez, paga con seguridad y guarda tu factura 13%.
                  </p>
                </div>

                {/* 4-Step Progress Indicator (Appetite Progress Steps) */}
                <div style={{ marginBottom: "20px" }}>
                  <AppetiteProgressSteps
                    testId="consumer-farmacias-progress-steps"
                    steps={["Buscar", "Factura NIT", "QR Verificado", "Recibo F-110"]}
                    activeIndex={shopStep - 1}
                  />
                </div>

                {/* STEP 1: SEARCH & COMPARE */}
                {shopStep === 1 && (
                  <div data-testid="consumer-shop-step-1">
                    <form
                      onSubmit={(e) => {
                        e.preventDefault();
                        void runPharmacySearch();
                      }}
                      style={{
                        display: "flex",
                        flexWrap: "wrap",
                        gap: "8px",
                        marginBottom: "16px"
                      }}
                    >
                      <label htmlFor="consumer-shop-search" style={{ position: "absolute", left: "-9999px" }}>
                        Buscar producto en Farmacorp y Farmacias Chávez
                      </label>
                      <input
                        id="consumer-shop-search"
                        data-testid="consumer-shop-search-input"
                        type="text"
                        value={shopQuery}
                        onChange={(e) => setShopQuery(e.target.value)}
                        placeholder="Ej. Aspirina, Bloqueador solar, Vitamina C"
                        style={{ ...inputStyle, flex: "2 1 200px" }}
                      />
                      <label htmlFor="consumer-shop-city" style={{ position: "absolute", left: "-9999px" }}>
                        Ciudad de entrega
                      </label>
                      <select
                        id="consumer-shop-city"
                        data-testid="consumer-shop-city-select"
                        value={shopCity}
                        onChange={(e) => {
                          const nextCity = e.target.value as BoliviaCity;
                          setShopCity(nextCity);
                          void runPharmacySearch(shopQuery, nextCity);
                        }}
                        style={{ ...inputStyle, flex: "0 1 160px" }}
                      >
                        {(Object.keys(CITY_LABELS) as BoliviaCity[]).map((c) => (
                          <option key={c} value={c}>
                            {CITY_LABELS[c]}
                          </option>
                        ))}
                      </select>
                      <button
                        type="submit"
                        data-testid="consumer-shop-search-btn"
                        disabled={shopSearching}
                        style={primaryBtnStyle}
                      >
                        {shopSearching ? "Buscando..." : "Buscar"}
                      </button>
                    </form>

                    {compareData && (
                      <>
                        <div
                          style={{
                            display: "grid",
                            gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                            gap: "16px"
                          }}
                        >
                        {[
                          {
                            title: "Farmacorp",
                            subtitle:
                              compareData.farmacorpOffers[0]?.dataSourceBadgeEs ??
                              (compareData.cacheHit ? "Precios en vivo (caché 30 min)" : "Precios en vivo"),
                            offers: compareData.farmacorpOffers
                          },
                          {
                            title: "Farmacias Chávez",
                            subtitle:
                              compareData.chavezOffers[0]?.dataSourceBadgeEs ??
                              (compareData.cacheHit ? "Precios en vivo (caché 30 min)" : "Precios en vivo"),
                            offers: compareData.chavezOffers
                          }
                        ].map((col) => (
                          <div key={col.title} style={{ display: "flex", flexDirection: "column", gap: "10px", minWidth: 0 }}>
                            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline", gap: "8px" }}>
                              <h3 style={{ margin: 0, fontSize: "16px", fontWeight: 800 }}>{col.title}</h3>
                              <span style={{ fontSize: "12px", color: colors.muted }}>{col.subtitle}</span>
                            </div>
                            {col.offers.length === 0 ? (
                              <div style={{ ...moneyCardStyle, fontSize: "13px", color: colors.muted }}>
                                No encontramos resultados publicados para esa búsqueda en {col.title}.
                              </div>
                            ) : (
                              col.offers.slice(0, 4).map((offer) => {
                                const inCartQty =
                                  cartLines.find((l) => l.sku === offer.sku)?.qty ?? 0;
                                return (
                                  <div
                                    key={`${offer.merchantId}-${offer.sku}`}
                                    style={{
                                      ...moneyCardStyle,
                                      display: "flex",
                                      flexDirection: "column",
                                      gap: "8px"
                                    }}
                                  >
                                    <div style={{ fontWeight: 700, fontSize: "14px" }}>
                                      {offer.sanitizedTitle}
                                    </div>
                                    <div
                                      style={{
                                        display: "flex",
                                        flexWrap: "wrap",
                                        justifyContent: "space-between",
                                        alignItems: "baseline",
                                        gap: "6px"
                                      }}
                                    >
                                      <div>
                                        <span style={{ fontSize: "18px", fontWeight: 800 }}>
                                          {formatMoneyMinor(offer.unitPriceMinor)}
                                        </span>
                                        <span style={{ fontSize: "12px", color: colors.muted, marginLeft: "6px" }}>
                                          + envío {formatMoneyMinor(offer.deliveryFeeMinor)}
                                        </span>
                                      </div>
                                      <span style={{ fontSize: "12px", fontWeight: 700, color: colors.okText }}>
                                        Total {formatMoneyMinor(offer.totalDeliveredMinor)}
                                      </span>
                                    </div>
                                    {offer.volumeConfirmedOnWeb === false ? (
                                      <div style={{ fontSize: "11px", fontWeight: 700, color: colors.warnText }}>
                                        Tamaño sin confirmar en web
                                      </div>
                                    ) : offer.normalizedUnitLabelEs ? (
                                      <div style={{ fontSize: "11px", fontWeight: 700, color: colors.accent }}>
                                        {offer.presentationLabelEs ? `${offer.presentationLabelEs} · ` : ""}
                                        {offer.normalizedUnitLabelEs}
                                      </div>
                                    ) : null}
                                      <div style={{ display: "flex", flexWrap: "wrap", alignItems: "center", justifyContent: "space-between", gap: "8px" }}>
                                        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                                          <button
                                            type="button"
                                            data-testid={`consumer-add-sku-${offer.sku}`}
                                            onClick={() => addOfferToCart(offer)}
                                            style={{
                                              ...(inCartQty > 0 ? primaryBtnStyle : secondaryBtnStyle),
                                              minHeight: "40px",
                                              padding: "6px 12px",
                                              fontSize: "13px"
                                            }}
                                          >
                                            {inCartQty > 0 ? `En tu pedido (${inCartQty}) · +1` : "+ Agregar"}
                                          </button>
                                          <button
                                            type="button"
                                            data-testid={`consumer-refill-28d-${offer.sku}`}
                                            aria-pressed={Boolean(refillReminders[offer.sku])}
                                            onClick={() => handleToggle28dRefill(offer.sku, offer.sanitizedTitle)}
                                            style={{
                                              ...secondaryBtnStyle,
                                              minHeight: "40px",
                                              padding: "6px 10px",
                                              fontSize: "12px",
                                              backgroundColor: refillReminders[offer.sku] ? colors.okBg : colors.solidMoneyBg,
                                              color: refillReminders[offer.sku] ? colors.okText : colors.text
                                            }}
                                          >
                                            {refillReminders[offer.sku] ? "🔁 Recordado 28d" : "🔁 28 días"}
                                          </button>
                                        </div>
                                        {offer.officialProductUrl ? (
                                          <a
                                            href={offer.officialProductUrl}
                                            target="_blank"
                                            rel="noopener noreferrer"
                                            style={{ fontSize: "12px", color: colors.muted }}
                                          >
                                            Ver en tienda ↗
                                          </a>
                                        ) : null}
                                      </div>
                                    </div>
                                  );
                                })
                              )}
                            </div>
                          ))}
                        </div>
                        {compareData.farmaciasBoliviaOffers && compareData.farmaciasBoliviaOffers.length > 0 && (
                          <div style={{ marginTop: "14px", display: "flex", flexDirection: "column", gap: "8px" }}>
                            <h3 style={{ margin: 0, fontSize: "15px", fontWeight: 800 }}>
                              Farmacias Bolivia (Referencia en vivo)
                            </h3>
                            <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "10px" }}>
                              {compareData.farmaciasBoliviaOffers.slice(0, 2).map((o) => (
                                <div key={o.sku} style={moneyCardStyle}>
                                  <div style={{ fontWeight: 700, fontSize: "14px" }}>{o.sanitizedTitle}</div>
                                  <div style={{ fontSize: "15px", fontWeight: 800, marginTop: "4px" }}>
                                    {formatMoneyMinor(o.unitPriceMinor)} · Total {formatMoneyMinor(o.totalDeliveredMinor)}
                                  </div>
                                  {o.normalizedUnitLabelEs && (
                                    <div style={{ fontSize: "11px", fontWeight: 700, color: colors.accent, marginTop: "2px" }}>
                                      {o.presentationLabelEs ? `${o.presentationLabelEs} · ` : ""}
                                      {o.normalizedUnitLabelEs}
                                    </div>
                                  )}
                                  <a href={o.officialProductUrl} target="_blank" rel="noopener noreferrer" style={{ fontSize: "12px", color: colors.accent }}>
                                    Ver en Farmacias Bolivia ↗
                                  </a>
                                </div>
                              ))}
                            </div>
                          </div>
                        )}
                        {compareData.bankClubPerksEs && compareData.bankClubPerksEs.length > 0 && (
                          <details style={{ marginTop: "12px", ...moneyCardStyle }}>
                            <summary style={{ cursor: "pointer", fontWeight: 700, fontSize: "13px" }}>
                              Días de descuento con tarjetas y clubes (informativo)
                            </summary>
                            <ul style={{ margin: "8px 0 0", paddingLeft: "18px", fontSize: "12px", color: colors.muted }}>
                              {compareData.bankClubPerksEs.map((perk) => (
                                <li key={perk} style={{ marginBottom: "4px" }}>{perk}</li>
                              ))}
                            </ul>
                          </details>
                        )}
                      </>
                    )}

                    {/* Bottom Cart Summary Bar */}
                    {cartLines.length > 0 && (
                      <div
                        data-testid="consumer-cart-summary-bar"
                        style={{
                          marginTop: "18px",
                          padding: "14px 16px",
                          borderRadius: "14px",
                          backgroundColor: colors.subtleBg,
                          border: `2px solid ${colors.accent}`,
                          display: "flex",
                          flexWrap: "wrap",
                          justifyContent: "space-between",
                          alignItems: "center",
                          gap: "12px"
                        }}
                      >
                        <div>
                          <div style={{ fontWeight: 800, fontSize: "15px" }}>
                            {activeCartMerchant === "chavez" ? "Farmacias Chávez" : "Farmacorp"} ·{" "}
                            {cartLines.reduce((s, l) => s + l.qty, 0)} producto(s)
                          </div>
                          <div style={{ fontSize: "13px", color: colors.muted }}>
                            Total estimado con envío a {CITY_LABELS[shopCity]}:{" "}
                            <strong style={{ color: colors.text }}>{formatMoneyMinor(cartTotalMinor)}</strong>
                          </div>
                        </div>
                        <button
                          type="button"
                          data-testid="consumer-shop-next-step2"
                          onClick={() => setShopStep(2)}
                          style={primaryBtnStyle}
                        >
                          Continuar al pedido →
                        </button>
                      </div>
                    )}
                  </div>
                )}

                {/* STEP 2: REVIEW ORDER & INVOICE DATA */}
                {shopStep === 2 && (
                  <div data-testid="consumer-shop-step-2" style={{ display: "flex", flexDirection: "column", gap: "16px" }}>
                    <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
                      {cartLines.map((line) => (
                        <div
                          key={line.sku}
                          style={{
                            ...moneyCardStyle,
                            display: "flex",
                            flexWrap: "wrap",
                            justifyContent: "space-between",
                            alignItems: "center",
                            gap: "10px"
                          }}
                        >
                          <div style={{ minWidth: 0, flex: "1 1 180px" }}>
                            <div style={{ fontWeight: 700, fontSize: "14px" }}>{line.title}</div>
                            <div style={{ fontSize: "13px", color: colors.muted }}>
                              {formatMoneyMinor(line.unitPriceMinor)} c/u
                            </div>
                          </div>
                          <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
                            <button
                              type="button"
                              aria-label={`Disminuir cantidad de ${line.title}`}
                              onClick={() => updateCartQty(line.sku, -1)}
                              style={{ ...secondaryBtnStyle, minWidth: "40px", minHeight: "40px", padding: "4px 10px" }}
                            >
                              −
                            </button>
                            <span style={{ fontWeight: 800, minWidth: "24px", textAlign: "center" }}>
                              {line.qty}
                            </span>
                            <button
                              type="button"
                              aria-label={`Aumentar cantidad de ${line.title}`}
                              onClick={() => updateCartQty(line.sku, 1)}
                              style={{ ...secondaryBtnStyle, minWidth: "40px", minHeight: "40px", padding: "4px 10px" }}
                            >
                              +
                            </button>
                            <strong style={{ minWidth: "82px", textAlign: "right" }}>
                              {formatMoneyMinor(line.unitPriceMinor * line.qty)}
                            </strong>
                          </div>
                        </div>
                      ))}
                    </div>

                    <div style={moneyCardStyle}>
                      <div style={{ display: "flex", justifyContent: "space-between", fontSize: "14px", marginBottom: "6px" }}>
                        <span>Subtotal productos</span>
                        <span>{formatMoneyMinor(cartSubtotalMinor)}</span>
                      </div>
                      <div style={{ display: "flex", justifyContent: "space-between", fontSize: "14px", marginBottom: "8px", color: colors.muted }}>
                        <span>Envío a {CITY_LABELS[shopCity]}</span>
                        <span>{formatMoneyMinor(cartDeliveryMinor)}</span>
                      </div>
                      <div
                        style={{
                          display: "flex",
                          justifyContent: "space-between",
                          fontSize: "18px",
                          fontWeight: 800,
                          paddingTop: "8px",
                          borderTop: `1px solid ${colors.border}`
                        }}
                      >
                        <span>Total a pagar</span>
                        <span>{formatMoneyMinor(cartTotalMinor)}</span>
                      </div>
                    </div>

                    {/* Adjustable Minimum Order Feature (Default Bs 30,00) */}
                    <div
                      data-testid="consumer-min-order-card"
                      style={{
                        ...moneyCardStyle,
                        backgroundColor:
                          cartSubtotalMinor < minOrderMinor ? colors.warnBg : colors.subtleBg,
                        color: cartSubtotalMinor < minOrderMinor ? colors.warnText : colors.text,
                        display: "flex",
                        flexDirection: "column",
                        gap: "10px"
                      }}
                    >
                      <div
                        style={{
                          display: "flex",
                          flexWrap: "wrap",
                          justifyContent: "space-between",
                          alignItems: "center",
                          gap: "8px"
                        }}
                      >
                        <div style={{ fontSize: "13px", fontWeight: 700 }}>
                          {minOrderMinor === 0
                            ? "Pedido mínimo: sin mínimo (Bs 0,00)"
                            : cartSubtotalMinor >= minOrderMinor
                              ? `✓ Pedido mínimo cumplido (${formatMoneyMinor(minOrderMinor)})`
                              : `Pedido mínimo: ${formatMoneyMinor(minOrderMinor)} · Te faltan ${formatMoneyMinor(minOrderMinor - cartSubtotalMinor)} en productos`}
                        </div>
                        <button
                          type="button"
                          data-testid="consumer-min-order-toggle"
                          onClick={() => setShowMinOrderConfig((v) => !v)}
                          style={{
                            ...secondaryBtnStyle,
                            minHeight: "38px",
                            padding: "6px 12px",
                            fontSize: "12px"
                          }}
                        >
                          {showMinOrderConfig ? "Ocultar ajuste" : "Ajustar mínimo"}
                        </button>
                      </div>

                      {showMinOrderConfig && (
                        <div
                          data-testid="consumer-min-order-controls"
                          style={{
                            display: "flex",
                            flexDirection: "column",
                            gap: "10px",
                            paddingTop: "8px",
                            borderTop: `1px solid ${colors.border}`
                          }}
                        >
                          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                            {[
                              { minor: 3_000, label: "Bs 30 (Estándar)" },
                              { minor: 0, label: "Sin mínimo (Bs 0)" },
                              { minor: 1_500, label: "Bs 15" },
                              { minor: 5_000, label: "Bs 50" }
                            ].map((p) => {
                              const active = minOrderMinor === p.minor;
                              return (
                                <button
                                  key={p.minor}
                                  type="button"
                                  data-testid={`consumer-min-preset-${p.minor}`}
                                  onClick={() => void handleUpdateMinOrder(p.minor)}
                                  style={{
                                    ...(active ? primaryBtnStyle : secondaryBtnStyle),
                                    minHeight: "38px",
                                    padding: "6px 12px",
                                    fontSize: "12px"
                                  }}
                                >
                                  {p.label}
                                </button>
                              );
                            })}
                          </div>
                          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
                            <label htmlFor="consumer-custom-min-bs" style={{ fontSize: "12px", fontWeight: 700 }}>
                              Otro monto mínimo (Bs):
                            </label>
                            <input
                              id="consumer-custom-min-bs"
                              type="number"
                              min={0}
                              max={5000}
                              value={customMinBsInput}
                              onChange={(e) => setCustomMinBsInput(e.target.value)}
                              style={{ ...inputStyle, width: "110px", minHeight: "38px", padding: "6px 10px" }}
                            />
                            <button
                              type="button"
                              onClick={() => {
                                const parsed = Number(customMinBsInput);
                                if (!Number.isFinite(parsed) || parsed < 0) return;
                                void handleUpdateMinOrder(Math.round(parsed * 100));
                              }}
                              style={{ ...secondaryBtnStyle, minHeight: "38px", padding: "6px 12px", fontSize: "12px" }}
                            >
                              Aplicar
                            </button>
                          </div>
                        </div>
                      )}
                    </div>

                    <div
                      style={{
                        display: "grid",
                        gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                        gap: "12px"
                      }}
                    >
                      <div>
                        <label
                          htmlFor="consumer-cart-nit"
                          style={{ display: "block", fontSize: "13px", fontWeight: 700, marginBottom: "6px" }}
                        >
                          NIT o Carnet (CI) para tu factura 13%
                        </label>
                        <input
                          id="consumer-cart-nit"
                          data-testid="consumer-cart-nit-input"
                          type="text"
                          inputMode="numeric"
                          value={buyerNit}
                          onChange={(e) => setBuyerNit(e.target.value)}
                          style={inputStyle}
                        />
                      </div>
                      <div>
                        <label
                          htmlFor="consumer-cart-razon"
                          style={{ display: "block", fontSize: "13px", fontWeight: 700, marginBottom: "6px" }}
                        >
                          Nombre o Razón Social
                        </label>
                        <input
                          id="consumer-cart-razon"
                          data-testid="consumer-cart-razon-input"
                          type="text"
                          value={buyerRazonSocial}
                          onChange={(e) => setBuyerRazonSocial(e.target.value)}
                          style={inputStyle}
                        />
                      </div>
                    </div>

                    <div style={{ fontSize: "13px", color: colors.muted }}>
                      Al pagar este QR, tu factura electrónica con 13% de crédito fiscal se guardará automáticamente en Facturas y Pagos.
                    </div>

                    <div style={{ display: "flex", flexWrap: "wrap", justifyContent: "space-between", gap: "10px" }}>
                      <button type="button" onClick={() => setShopStep(1)} style={secondaryBtnStyle}>
                        ← Volver a buscar
                      </button>
                      <button
                        type="button"
                        data-testid="consumer-generate-cart-qr-btn"
                        disabled={shopBusy || cartLines.length === 0}
                        onClick={() => void handleGenerateVerifiedCartQr()}
                        style={primaryBtnStyle}
                      >
                        {shopBusy ? "Generando QR verificado..." : "Generar QR verificado"}
                      </button>
                    </div>
                  </div>
                )}

                {/* STEP 3: VERIFIED SIMPLE QR + ESCUDO BANCARIO + PAY */}
                {shopStep === 3 && step3VaultItem?.decryptedCobro && (
                  <div data-testid="consumer-shop-step-3" style={{ display: "flex", flexDirection: "column", gap: "16px" }}>
                    <div
                      style={{
                        display: "grid",
                        gridTemplateColumns: isMobile ? "1fr" : "220px 1fr",
                        gap: "18px",
                        alignItems: "start"
                      }}
                    >
                      <div
                        style={{
                          ...moneyCardStyle,
                          display: "flex",
                          flexDirection: "column",
                          alignItems: "center",
                          gap: "8px"
                        }}
                      >
                        <QrCodeSvg
                          payload={step3RawQr || step3VaultItem.decryptedCobro.idQR}
                          sizePx={184}
                          ariaLabel={`Código QR verificado para pagar a ${step3VaultItem.decryptedCobro.titularDestino}`}
                          testId="consumer-verified-qr-svg"
                        />
                        <span style={{ fontSize: "12px", color: colors.muted, textAlign: "center" }}>
                          QR oficial de un solo uso
                        </span>
                      </div>

                      <div style={{ ...moneyCardStyle, display: "flex", flexDirection: "column", gap: "10px" }}>
                        <span
                          style={{
                            alignSelf: "flex-start",
                            padding: "4px 10px",
                            borderRadius: "999px",
                            backgroundColor: colors.okBg,
                            color: colors.okText,
                            fontSize: "12px",
                            fontWeight: 700
                          }}
                        >
                          ✓ Comercio oficial verificado
                        </span>
                        <div>
                          <div style={{ fontSize: "12px", color: colors.muted }}>Comercio receptor</div>
                          <div style={{ fontSize: "17px", fontWeight: 800 }}>
                            {step3VaultItem.decryptedCobro.titularDestino}
                          </div>
                        </div>
                        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "10px" }}>
                          <div>
                            <div style={{ fontSize: "12px", color: colors.muted }}>Banco y cuenta</div>
                            <div style={{ fontSize: "14px", fontWeight: 700 }}>
                              {step3VaultItem.decryptedCobro.codEIF} · {step3VaultItem.decryptedCobro.cuentaDestinoMasked}
                            </div>
                          </div>
                          <div>
                            <div style={{ fontSize: "12px", color: colors.muted }}>Monto exacto</div>
                            <div style={{ fontSize: "20px", fontWeight: 800 }}>
                              {formatMoneyMinor(step3VaultItem.decryptedCobro.importeMinor)}
                            </div>
                          </div>
                        </div>
                        <div style={{ fontSize: "13px", color: colors.muted }}>
                          Factura a nombre de <strong>{buyerRazonSocial}</strong> · NIT/CI <strong>{buyerNit}</strong>
                        </div>

                        {step3Challenge?.requiresStepUp && (
                          <label
                            style={{
                              display: "flex",
                              alignItems: "flex-start",
                              gap: "10px",
                              padding: "10px 12px",
                              borderRadius: "10px",
                              backgroundColor: colors.warnBg,
                              color: colors.warnText,
                              fontSize: "13px",
                              fontWeight: 600,
                              cursor: "pointer"
                            }}
                          >
                            <input
                              type="checkbox"
                              data-testid="consumer-stepup-confirm-checkbox"
                              checked={step3StepUpConfirmed}
                              onChange={(e) => setStep3StepUpConfirmed(e.target.checked)}
                              style={{ width: "20px", height: "20px", marginTop: "2px", flexShrink: 0 }}
                            />
                            <span>
                              Verificación adicional: confirmo pagar{" "}
                              {formatMoneyMinor(step3VaultItem.decryptedCobro.importeMinor)} directamente a{" "}
                              {step3VaultItem.decryptedCobro.titularDestino}.
                            </span>
                          </label>
                        )}

                        {/* Dual-Rail Payment Choice (I-05, Stage-A P0 #13/#14) */}
                        <div
                          data-testid="consumer-step3-dual-rail"
                          style={{
                            display: "grid",
                            gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                            gap: "10px",
                            marginTop: "6px"
                          }}
                        >
                          <div
                            style={{
                              padding: "12px",
                              borderRadius: "12px",
                              border: `2px solid ${colors.accent}`,
                              backgroundColor: colors.subtleBg,
                              display: "flex",
                              flexDirection: "column",
                              gap: "8px"
                            }}
                          >
                            <div style={{ fontSize: "13px", fontWeight: 800 }}>
                              Opción A · Pagar ahora con Zensy
                            </div>
                            <div style={{ fontSize: "12px", color: colors.muted }}>
                              Autorización única con firma P-256 sin salir de la app y factura 13% al instante.
                            </div>
                            <button
                              type="button"
                              data-testid="consumer-pay-cart-qr-btn"
                              disabled={shopBusy || freezeActive || step3OtherBankLock}
                              onClick={() => void handleConfirmStep3Payment()}
                              style={primaryBtnStyle}
                            >
                              {freezeActive
                                ? "Pagos congelados"
                                : shopBusy
                                  ? "Autorizando pago..."
                                  : "Pagar ahora con Zensy"}
                            </button>
                          </div>

                          <div
                            style={{
                              padding: "12px",
                              borderRadius: "12px",
                              border: `${colors.borderWidth} solid ${colors.border}`,
                              backgroundColor: colors.solidMoneyBg,
                              display: "flex",
                              flexDirection: "column",
                              gap: "8px"
                            }}
                          >
                            <div style={{ fontSize: "13px", fontWeight: 800 }}>
                              Opción B · Pagar desde mi otro banco (QR $imple)
                            </div>
                            <div style={{ fontSize: "12px", color: colors.muted }}>
                              Escanea el QR limpio desde tu app bancaria (sin tu CI ni nombre superpuestos, TTL 3 min).
                            </div>
                            <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                              <button
                                type="button"
                                data-testid="consumer-step3-clean-reshare-btn"
                                onClick={() =>
                                  void handleCleanReshare(step3VaultItem.id, setStep3OtherBankReshareInfo)
                                }
                                style={{ ...secondaryBtnStyle, minHeight: "38px", padding: "6px 10px", fontSize: "12px" }}
                              >
                                QR limpio (3 min)
                              </button>
                              <button
                                type="button"
                                data-testid="consumer-step3-other-bank-verify-btn"
                                onClick={() => void handleVerifyOtherBankPayment(step3VaultItem.id)}
                                style={{ ...secondaryBtnStyle, minHeight: "38px", padding: "6px 10px", fontSize: "12px" }}
                              >
                                Ya pagué en mi banco · Verificar
                              </button>
                            </div>
                            {step3OtherBankReshareInfo ? (
                              <div style={{ fontSize: "11px", color: colors.okText, fontWeight: 600 }}>
                                {step3OtherBankReshareInfo}
                              </div>
                            ) : null}
                          </div>
                        </div>

                        <div style={{ display: "flex", flexWrap: "wrap", gap: "10px", marginTop: "4px" }}>
                          <button
                            type="button"
                            onClick={() => {
                              setActiveTab("qrs");
                              setToast("Tu QR verificado quedó guardado en Mis QRs para pagarlo cuando gustes.");
                            }}
                            style={secondaryBtnStyle}
                          >
                            Guardar en Mis QRs
                          </button>
                        </div>
                      </div>
                    </div>
                  </div>
                )}

                {/* STEP 4: RECEIPT + AUTO-ISSUED 13% SIAT INVOICE */}
                {shopStep === 4 && step4Receipt && (
                  <div data-testid="consumer-shop-step-4" style={{ display: "flex", flexDirection: "column", gap: "16px" }}>
                    <AppetiteMotionConfetti active={true} />
                    <div
                      style={{
                        padding: "18px",
                        borderRadius: "14px",
                        backgroundColor: colors.okBg,
                        color: colors.okText,
                        border: `${colors.borderWidth} solid ${colors.border}`
                      }}
                    >
                      <div style={{ fontSize: "13px", fontWeight: 700, textTransform: "uppercase" }}>
                        ✓ Pago confirmado · PAGADO
                      </div>
                      <div style={{ fontSize: "24px", fontWeight: 800, marginTop: "4px" }}>
                        {formatMoneyMinor(step4Receipt.amountMinor)}
                      </div>
                      <div style={{ fontSize: "14px", marginTop: "4px" }}>
                        {step4Receipt.merchantName} · Referencia {step4Receipt.orderRef} · {step4Receipt.paidAtLabel}
                      </div>
                    </div>

                    <div style={moneyCardStyle} data-testid="consumer-step4-invoice-card">
                      <div style={{ fontWeight: 800, fontSize: "16px", marginBottom: "8px" }}>
                        Factura electrónica 13% guardada automáticamente
                      </div>
                      {step4Receipt.invoice ? (
                        <div
                          style={{
                            display: "grid",
                            gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))",
                            gap: "10px",
                            fontSize: "14px"
                          }}
                        >
                          <div>
                            <div style={{ fontSize: "12px", color: colors.muted }}>NIT Emisor / N° Factura</div>
                            <div style={{ fontWeight: 700 }}>
                              {step4Receipt.invoice.nitEmisor} · #{step4Receipt.invoice.numeroFactura}
                            </div>
                          </div>
                          <div>
                            <div style={{ fontSize: "12px", color: colors.muted }}>Crédito RC-IVA (13%)</div>
                            <div style={{ fontWeight: 800, color: colors.okText }}>
                              +{formatMoneyMinor(step4Receipt.invoice.credit13Minor)}
                            </div>
                          </div>
                          <div>
                            <div style={{ fontSize: "12px", color: colors.muted }}>Estado contable</div>
                            <div style={{ fontWeight: 700 }}>Enlazada sin doble conteo</div>
                          </div>
                        </div>
                      ) : (
                        <div style={{ fontSize: "14px", color: colors.muted }}>
                          Tu comprobante quedó registrado en Facturas y Pagos para tu Formulario 110.
                        </div>
                      )}
                    </div>

                    <div style={{ display: "flex", flexWrap: "wrap", gap: "10px" }}>
                      <button
                        type="button"
                        data-testid="consumer-step4-thermal-btn"
                        onClick={() =>
                          setThermalVoucherData({
                            vaultItemId: step3VaultItem?.id,
                            merchantName: step4Receipt.merchantName,
                            bankCode: step3VaultItem?.decryptedCobro?.codEIF ?? "BMSC",
                            accountMasked: step3VaultItem?.decryptedCobro?.cuentaDestinoMasked ?? "****8877",
                            amountMinor: step4Receipt.amountMinor,
                            orderRef: step4Receipt.orderRef,
                            paidAtLabel: step4Receipt.paidAtLabel,
                            state: "PAGADO",
                            railStage: "SETTLED_FINAL",
                            buyerNit: step4Receipt.buyerNit,
                            buyerRazonSocial: step4Receipt.buyerRazonSocial,
                            invoice: step4Receipt.invoice
                          })
                        }
                        style={primaryBtnStyle}
                      >
                        Ver comprobante térmico (58mm)
                      </button>
                      <button
                        type="button"
                        data-testid="consumer-step4-download-zip-btn"
                        onClick={() => void handleDownloadF110Zip()}
                        style={secondaryBtnStyle}
                      >
                        Descargar .ZIP Formulario 110
                      </button>
                      <button
                        type="button"
                        onClick={() => setActiveTab("bills")}
                        style={secondaryBtnStyle}
                      >
                        Ver en Facturas y Pagos
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setCartLines([]);
                          setStep3VaultItem(null);
                          setStep3Challenge(null);
                          setStep3OtherBankLock(false);
                          setStep3OtherBankReshareInfo("");
                          setStep4Receipt(null);
                          setShopStep(1);
                        }}
                        style={secondaryBtnStyle}
                      >
                        Hacer otra compra
                      </button>
                    </div>
                  </div>
                )}
              </section>
              )}
            </>
          )}

          {/* ======================== 3. MIS QRs ======================== */}
          {activeTab === "qrs" && (
            <>
              <section aria-label="Subir o pegar código QR" style={cardStyle}>
                <h2 style={{ margin: "0 0 6px", fontSize: "18px", fontWeight: 800 }}>
                  Verifica un QR antes de pagar
                </h2>
                <p style={{ margin: "0 0 12px", fontSize: "13px", color: colors.muted }}>
                  Sube la imagen del QR o pega su texto. Revisamos el banco y el titular al instante.
                </p>
                <div style={{ display: "flex", flexWrap: "wrap", gap: "10px", alignItems: "center" }}>
                  <input
                    ref={qrUploadInputRef}
                    type="file"
                    accept="image/*"
                    aria-label="Subir imagen de código QR"
                    style={{ display: "none" }}
                    onChange={(e) => {
                      const file = e.target.files?.[0];
                      if (!file) return;
                      void decodeQrFromImageFile(file).then((res) => {
                        if (!res.accepted || !res.rawPayload) {
                          setToast("No pudimos leer un código QR único en esa imagen.");
                          return;
                        }
                        void handleIngestRawQr(
                          res.rawPayload,
                          `Imagen: ${file.name}`,
                          `Verificado en ${res.elapsedMs} ms`
                        );
                      });
                      e.target.value = "";
                    }}
                  />
                  <button
                    type="button"
                    data-testid="consumer-qr-upload-btn"
                    onClick={() => qrUploadInputRef.current?.click()}
                    style={primaryBtnStyle}
                  >
                    Subir imagen QR
                  </button>
                  <label htmlFor="consumer-qr-paste" style={{ position: "absolute", left: "-9999px" }}>
                    Pegar texto del código QR
                  </label>
                  <input
                    id="consumer-qr-paste"
                    type="text"
                    value={qrPasteInput}
                    onChange={(e) => setQrPasteInput(e.target.value)}
                    placeholder="O pega aquí el texto del QR..."
                    style={{ ...inputStyle, flex: "1 1 200px" }}
                  />
                  <button
                    type="button"
                    onClick={() => {
                      if (!qrPasteInput.trim()) return;
                      void handleIngestRawQr(qrPasteInput, "Pegado manualmente", "Ingresado desde Mis QRs");
                      setQrPasteInput("");
                    }}
                    style={secondaryBtnStyle}
                  >
                    Verificar
                  </button>
                  <button
                    type="button"
                    data-testid="consumer-microproxy-read-btn"
                    onClick={() => void handleMicroProxyReadQr()}
                    style={{ ...secondaryBtnStyle, fontSize: "13px" }}
                  >
                    Lectura segura Bs 0,00 (Micro-Proxy)
                  </button>
                </div>
              </section>

              <section aria-label="Lista de códigos QR" style={cardStyle}>
                <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "16px" }}>
                  {[
                    { id: "pending" as const, label: `Por pagar (${pendingQrs.length})` },
                    { id: "alerts" as const, label: `Alertas de seguridad (${alertQrs.length})` },
                    { id: "paid" as const, label: `Pagados (${paidQrs.length})` }
                  ].map((f) => {
                    const active = qrFilter === f.id;
                    return (
                      <button
                        key={f.id}
                        type="button"
                        onClick={() => setQrFilter(f.id)}
                        style={{
                          minHeight: "40px",
                          padding: "6px 14px",
                          borderRadius: "999px",
                          border: `${colors.borderWidth} solid ${active ? colors.accent : colors.border}`,
                          backgroundColor: active ? colors.accent : colors.solidMoneyBg,
                          color: active ? colors.accentText : colors.text,
                          fontWeight: 700,
                          fontSize: "13px",
                          cursor: "pointer"
                        }}
                      >
                        {f.label}
                      </button>
                    );
                  })}
                </div>

                {visibleQrs.length === 0 ? (
                  <div style={{ ...moneyCardStyle, fontSize: "14px", color: colors.muted }}>
                    No tienes QRs en esta categoría por ahora.
                  </div>
                ) : (
                  <div style={{ display: "flex", flexDirection: "column", gap: "12px" }}>
                    {visibleQrs.map((item) => {
                      const shield = humanShieldInfo(item);
                      const badgeBg =
                        shield.tone === "ok"
                          ? colors.okBg
                          : shield.tone === "danger"
                            ? colors.dangerBg
                            : colors.warnBg;
                      const badgeText =
                        shield.tone === "ok"
                          ? colors.okText
                          : shield.tone === "danger"
                            ? colors.dangerText
                            : colors.warnText;
                      return (
                        <div
                          key={item.id}
                          style={{
                            ...moneyCardStyle,
                            display: "flex",
                            flexWrap: "wrap",
                            justifyContent: "space-between",
                            alignItems: "center",
                            gap: "12px"
                          }}
                        >
                          <div style={{ flex: "1 1 220px", minWidth: 0 }}>
                            <span
                              style={{
                                display: "inline-block",
                                padding: "3px 10px",
                                borderRadius: "999px",
                                backgroundColor: badgeBg,
                                color: badgeText,
                                fontSize: "12px",
                                fontWeight: 700,
                                marginBottom: "6px"
                              }}
                            >
                              {shield.label}
                            </span>
                            <div style={{ fontWeight: 800, fontSize: "15px" }}>
                              {item.decryptedCobro?.titularDestino ?? item.sourceHint}
                            </div>
                            <div style={{ fontSize: "13px", color: colors.muted }}>
                              {item.decryptedCobro
                                ? `${item.decryptedCobro.codEIF} · ${item.decryptedCobro.cuentaDestinoMasked} · ${item.decryptedCobro.glosa}`
                                : item.userNote}
                            </div>
                            {/* Anti-Quishing Revolut/Pix intervention for new or suspect recipients */}
                            {shield.tone === "warn" && item.state === "PENDIENTE" && (
                              <label
                                style={{
                                  display: "flex",
                                  alignItems: "flex-start",
                                  gap: "8px",
                                  marginTop: "8px",
                                  padding: "8px 10px",
                                  borderRadius: "8px",
                                  backgroundColor: colors.warnBg,
                                  color: colors.warnText,
                                  fontSize: "12px",
                                  fontWeight: 600,
                                  cursor: "pointer"
                                }}
                              >
                                <input
                                  type="checkbox"
                                  checked={Boolean(antiQuishAckById[item.id])}
                                  onChange={(e) =>
                                    setAntiQuishAckById((prev) => ({
                                      ...prev,
                                      [item.id]: e.target.checked
                                    }))
                                  }
                                  style={{ width: "18px", height: "18px", marginTop: "1px", flexShrink: 0 }}
                                />
                                <span>
                                  Destinatario nuevo: confirmé por otro canal que la cuenta {item.decryptedCobro?.cuentaDestinoMasked ?? ""} pertenece a {item.decryptedCobro?.titularDestino ?? "este comercio"}.
                                </span>
                              </label>
                            )}
                            {/* 3-Milestone EN_PROCESO (50–70s) Appetite Live Card Steps */}
                            {item.state === "EN_PROCESO" && (
                              <div style={{ marginTop: "10px" }}>
                                <AppetiteLiveCardSteps
                                  title="Conciliación ACH/QR en curso (50–70s)"
                                  steps={[
                                    { label: "1. Recibido", state: "done" },
                                    { label: "2. Cámara ACH/QR", state: "active" },
                                    { label: "3. Conciliado", state: "pending" }
                                  ]}
                                />
                              </div>
                            )}
                          </div>
                          <div style={{ textAlign: isMobile ? "left" : "right" }}>
                            <div style={{ fontSize: "19px", fontWeight: 800 }}>
                              {item.decryptedCobro
                                ? formatMoneyMinor(item.decryptedCobro.importeMinor, item.decryptedCobro.codMoneda)
                                : "Por confirmar"}
                            </div>
                            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginTop: "8px", justifyContent: isMobile ? "flex-start" : "flex-end" }}>
                              {item.state === "PENDIENTE" && shield.tone !== "danger" && (
                                <button
                                  type="button"
                                  disabled={shield.tone === "warn" && !antiQuishAckById[item.id]}
                                  onClick={() => void handleOpenQrPayModal(item)}
                                  style={{ ...primaryBtnStyle, minHeight: "40px", padding: "6px 14px", fontSize: "13px" }}
                                >
                                  Revisar y pagar
                                </button>
                              )}
                              {item.state === "EN_PROCESO" && (
                                <>
                                  <button
                                    type="button"
                                    onClick={() => {
                                      void apiCallJson("/api/bolivia/v1/cidre-70s-saga", "POST", {
                                        vaultItemId: item.id
                                      }).then(() => refreshState());
                                      setToast("Consultando confirmación final con el banco...");
                                    }}
                                    style={{ ...secondaryBtnStyle, minHeight: "40px", padding: "6px 12px", fontSize: "13px" }}
                                  >
                                    Verificar estado
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() =>
                                      setThermalVoucherData({
                                        vaultItemId: item.id,
                                        merchantName: item.decryptedCobro?.titularDestino ?? item.sourceHint,
                                        bankCode: item.decryptedCobro?.codEIF ?? "BNB",
                                        accountMasked: item.decryptedCobro?.cuentaDestinoMasked ?? "****0000",
                                        amountMinor: item.decryptedCobro?.importeMinor ?? 0,
                                        currency: item.decryptedCobro?.codMoneda ?? "BOB",
                                        orderRef: item.decryptedCobro?.idQR ?? item.id,
                                        paidAtLabel: "En proceso",
                                        state: "EN_PROCESO",
                                        railStage: item.railStage
                                      })
                                    }
                                    style={{ ...secondaryBtnStyle, minHeight: "40px", padding: "6px 10px", fontSize: "12px" }}
                                  >
                                    Soporte
                                  </button>
                                </>
                              )}
                              {item.state === "PAGADO" && (
                                <button
                                  type="button"
                                  data-testid={`consumer-qr-thermal-${item.id}`}
                                  onClick={() =>
                                    setThermalVoucherData({
                                      vaultItemId: item.id,
                                      merchantName: item.decryptedCobro?.titularDestino ?? item.sourceHint,
                                      bankCode: item.decryptedCobro?.codEIF ?? "BMSC",
                                      accountMasked: item.decryptedCobro?.cuentaDestinoMasked ?? "****0000",
                                      amountMinor: item.decryptedCobro?.importeMinor ?? 0,
                                      currency: item.decryptedCobro?.codMoneda ?? "BOB",
                                      orderRef: item.decryptedCobro?.idQR ?? item.id,
                                      paidAtLabel: "Confirmado",
                                      state: "PAGADO",
                                      railStage: "SETTLED_FINAL"
                                    })
                                  }
                                  style={{ ...secondaryBtnStyle, minHeight: "38px", padding: "6px 12px", fontSize: "12px", color: colors.okText }}
                                >
                                  ✓ Comprobante térmico
                                </button>
                              )}
                            </div>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>
            </>
          )}

          {/* ======================== 4. FACTURAS Y PAGOS (LAZY PANEL) ======================== */}
          {activeTab === "bills" && (
            <Suspense fallback={<div style={{ fontSize: "13px", color: colors.muted }}>Cargando Facturas y Pagos...</div>}>
              <LazyBillsAndGroupsPanel
                snapshot={snapshot}
                buyerNit={buyerNit}
                isMobile={isMobile}
                colors={colors}
                apiBaseUrl={apiBaseUrl}
                sandboxBearerToken={sandboxBearerToken}
                onRefreshState={refreshState}
                onToast={setToast}
                onImportSiatRaw={handleImportSiatInvoice}
                onRouteQrToVault={handleIngestRawQr}
                onDownloadF110Zip={handleDownloadF110Zip}
              />
            </Suspense>
          )}
        </main>

        {/* Discreet Footer for Mobile & Tablet */}
        {!isDesktop && (
          <footer
            style={{
              maxWidth: "960px",
              width: "100%",
              margin: "0 auto",
              padding: "12px 16px 24px",
              display: "flex",
              flexWrap: "wrap",
              justifyContent: "space-between",
              alignItems: "center",
              gap: "8px",
              fontSize: "12px",
              color: colors.muted
            }}
          >
            <button
              type="button"
              onClick={() => setAccountModalSection("legal")}
              style={{
                background: "transparent",
                border: "none",
                color: colors.muted,
                textDecoration: "underline",
                cursor: "pointer",
                padding: "4px 0",
                fontSize: "12px"
              }}
            >
              Privacidad y términos
            </button>
            <a
              href="/lab"
              data-testid="consumer-open-lab-link"
              style={{ color: colors.muted, textDecoration: "underline" }}
            >
              Modo Pruebas / Consola Lab →
            </a>
          </footer>
        )}
      </div>

      {/* Mobile Fixed Floating Liquid Glass Capsule Dock (iOS Glass) / Edge Bar (Android M3 & Sunlight) */}
      {isMobile && (
        <nav
          aria-label="Navegación inferior"
          style={{
            position: "fixed",
            bottom: isGlass ? "8px" : 0,
            left: isGlass ? "6px" : 0,
            right: isGlass ? "6px" : 0,
            zIndex: 40,
            backgroundColor: isGlass ? "transparent" : colors.navBg,
            border: isGlass ? `1px solid ${colors.border}` : undefined,
            borderTop: isGlass ? undefined : `${colors.borderWidth} solid ${colors.border}`,
            borderRadius: isGlass ? "24px" : "0px",
            boxShadow: isAndroidM3 ? "var(--ap-drop-shadow-lg)" : undefined,
            display: "grid",
            gridTemplateColumns: "repeat(5, minmax(0, 1fr))",
            padding: "6px 4px",
            gap: "2px"
          }}
        >
          {isGlass && <AppetiteGlassLayer variant="tinted" borderRadius="24px" />}
          {navItems.map((n) => {
            const active = activeTab === n.id;
            return (
              <button
                key={n.id}
                type="button"
                data-testid={`consumer-nav-${n.id}`}
                aria-current={active ? "page" : undefined}
                onClick={() => {
                  triggerAppetiteHaptic("selection");
                  setActiveTab(n.id);
                }}
                style={{
                  position: "relative",
                  zIndex: 1,
                  minHeight: "50px",
                  minWidth: 0,
                  overflow: "hidden",
                  borderRadius: isGlass ? "16px" : "10px",
                  border: "none",
                  backgroundColor: active ? colors.accent : "transparent",
                  color: active ? colors.accentText : colors.text,
                  fontWeight: active ? 800 : 600,
                  fontSize: "10px",
                  cursor: "pointer",
                  padding: "4px 2px",
                  display: "flex",
                  flexDirection: "column",
                  alignItems: "center",
                  justifyContent: "center",
                  gap: "2px"
                }}
              >
                <AppetiteIcon name={n.icon} size={16} color={active ? colors.accentText : colors.text} />
                <span style={{ maxWidth: "100%", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                  {n.shortLabel}
                  {n.badge ? ` (${n.badge})` : ""}
                </span>
              </button>
            );
          })}
        </nav>
      )}

      {/* Clean QR Verification & Pay Modal (from Mis QRs) */}
      {qrModalChallenge && qrModalChallenge.item.decryptedCobro && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Confirmar pago QR"
          style={{
            position: "fixed",
            inset: 0,
            zIndex: 60,
            backgroundColor: "rgba(15, 23, 42, 0.58)",
            backdropFilter: isGlass ? "blur(12px)" : undefined,
            WebkitBackdropFilter: isGlass ? "blur(12px)" : undefined,
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            padding: "16px"
          }}
        >
          <div
            style={{
              ...cardStyle,
              backgroundColor: modalColors.panel,
              width: "100%",
              maxWidth: "460px",
              maxHeight: "90vh",
              overflowY: "auto",
              display: "flex",
              flexDirection: "column",
              gap: "14px"
            }}
          >
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
              <h2 style={{ margin: 0, fontSize: "18px", fontWeight: 800 }}>Confirmar pago QR</h2>
              <button
                type="button"
                aria-label="Cerrar ventana"
                onClick={() => setQrModalChallenge(null)}
                style={{ ...secondaryBtnStyle, minHeight: "36px", padding: "4px 10px" }}
              >
                ×
              </button>
            </div>
            <div style={{ display: "flex", justifyContent: "center" }}>
              <QrCodeSvg
                payload={qrModalChallenge.rawQrPayload}
                sizePx={160}
                ariaLabel="Código QR a pagar"
                testId="consumer-modal-qr-svg"
              />
            </div>
            <div style={moneyCardStyle}>
              <div style={{ fontSize: "12px", color: colors.muted }}>Titular verificado</div>
              <div style={{ fontSize: "16px", fontWeight: 800 }}>
                {qrModalChallenge.item.decryptedCobro.titularDestino}
              </div>
              <div style={{ fontSize: "13px", color: colors.muted, marginTop: "2px" }}>
                {qrModalChallenge.item.decryptedCobro.codEIF} ·{" "}
                {qrModalChallenge.item.decryptedCobro.cuentaDestinoMasked}
              </div>
              <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "8px" }}>
                {formatMoneyMinor(
                  qrModalChallenge.item.decryptedCobro.importeMinor,
                  qrModalChallenge.item.decryptedCobro.codMoneda
                )}
              </div>
            </div>
            {qrModalChallenge.requiresStepUp && (
              <label
                style={{
                  display: "flex",
                  gap: "10px",
                  padding: "10px",
                  borderRadius: "10px",
                  backgroundColor: colors.warnBg,
                  color: colors.warnText,
                  fontSize: "13px",
                  fontWeight: 600
                }}
              >
                <input
                  type="checkbox"
                  checked={qrModalStepUpChecked}
                  onChange={(e) => setQrModalStepUpChecked(e.target.checked)}
                  style={{ width: "20px", height: "20px", flexShrink: 0 }}
                />
                <span>Confirmo que verifiqué al destinatario y autorizo este pago único.</span>
              </label>
            )}
            <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
              <button
                type="button"
                disabled={qrPayingBusy || freezeActive}
                onClick={() => void handleConfirmQrModalPay()}
                style={primaryBtnStyle}
              >
                {freezeActive
                  ? "Pagos congelados"
                  : qrPayingBusy
                    ? "Pagando con Zensy..."
                    : "Opción A · Pagar ahora con Zensy (P-256)"}
              </button>
              <button
                type="button"
                onClick={() =>
                  void handleCleanReshare(qrModalChallenge.item.id, setQrModalReshareInfo)
                }
                style={secondaryBtnStyle}
              >
                Opción B · Generar QR limpio para otro banco (3 min)
              </button>
              {qrModalReshareInfo ? (
                <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 600 }}>
                  {qrModalReshareInfo}
                </div>
              ) : null}
              <button
                type="button"
                onClick={() => {
                  setQrModalChallenge(null);
                  setQrModalReshareInfo("");
                }}
                style={{ ...secondaryBtnStyle, fontSize: "13px" }}
              >
                Cancelar
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Lazy Hipervale × Zensy WOW Modal */}
      {hipervaleModalOpen && (
        <Suspense fallback={null}>
          <LazyHipervaleWowModal
            open={hipervaleModalOpen}
            onClose={() => {
              setHipervaleModalOpen(false);
              setHipervaleViewerToken(undefined);
            }}
            city={shopCity}
            cityLabel={CITY_LABELS[shopCity]}
            initialLines={hipervaleInitialLines}
            initialTab={hipervaleInitialTab}
            initialFaceBob={hipervaleInitialFaceBob}
            initialBasketTotalMinor={hipervaleBasketTotalMinor}
            publicViewerToken={hipervaleViewerToken}
            colors={modalColors}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
            isMobile={isMobile}
          />
        </Suspense>
      )}

      {/* Lazy Thermal 58mm Receipt Voucher Modal */}
      {thermalVoucherData && (
        <Suspense fallback={null}>
          <LazyThermalVoucherModal
            receipt={thermalVoucherData}
            colors={modalColors}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
            onClose={() => setThermalVoucherData(null)}
            onRefreshState={refreshState}
            onStatusMessage={setToast}
          />
        </Suspense>
      )}

      {/* Lazy Account / Plans / Legal Modal */}
      {accountModalSection && (
        <Suspense fallback={null}>
          <LazyAccountModal
            initialSection={accountModalSection}
            authMe={authMe}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
            colors={modalColors}
            onClose={() => setAccountModalSection(null)}
            onAuthMeUpdated={(next, msg) => {
              setAuthMe(next);
              if (msg) setToast(msg);
              void refreshState();
            }}
            onAccountDeleted={() => {
              setAccountModalSection(null);
              setOfflineQueue([]);
              setRefillReminders({});
              try {
                window.sessionStorage.removeItem("zensy_bo_offline_queue_v1");
                window.localStorage.removeItem("zensy_bo_refill_reminders_v1");
              } catch {
                // ignore
              }
              setAuthMe({
                authenticated: false,
                user: null,
                subscription: null,
                activeSessions: [],
                legalDocuments: []
              });
              setToast("Tu cuenta fue eliminada correctamente.");
            }}
          />
        </Suspense>
      )}
    </div>
  );
};

export default ZensyBoliviaConsumerApp;
