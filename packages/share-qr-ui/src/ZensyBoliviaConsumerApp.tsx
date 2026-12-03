import React, { Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { OperationalAuthMeUi, OperationalModalColors } from "./OperationalAuthBillingLegalModal";
import { QrCodeSvg } from "./QrCodeSvg";
import { decodeQrFromImageDataUrl, decodeQrFromImageFile } from "./qrImageDecoder";
import {
  createInitialSyntheticSnapshot,
  recomputeBudgetSnapshot,
  SAMPLE_SIAT_XML_CRE_HOME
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

export interface ZensyBoliviaConsumerAppProps {
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
}

type ConsumerTab = "home" | "shop" | "qrs" | "bills";
type ThemeMode = "light" | "dark" | "sunlight";
type BoliviaCity = "SCZ" | "LPZ" | "CBBA" | "TJA" | "CHQ" | "ORU" | "PTS" | "BEN" | "PND";

interface PharmacyOffer {
  merchantId: "farmacorp" | "chavez";
  merchantDisplayName: string;
  sku: string;
  sanitizedTitle: string;
  unitPriceMinor: number;
  deliveryFeeMinor: number;
  totalDeliveredMinor: number;
  available: boolean;
  dataSourceBadgeEs: string;
  officialProductUrl: string;
}

interface PharmacyCompareResp {
  query: string;
  city: string;
  cacheHit: boolean;
  blockedRxCount: number;
  politenessNoticeEs: string;
  farmacorpOffers: PharmacyOffer[];
  chavezOffers: PharmacyOffer[];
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

function getThemeColors(theme: ThemeMode): OperationalModalColors & {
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
      accent: "#003B2F",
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
  if (theme === "dark") {
    return {
      bg: "#0B1120",
      panel: "#111C2E",
      solidMoneyBg: "#0F172A",
      subtleBg: "#162236",
      heroBg: "#111C2E",
      heroBorder: "#24344D",
      navBg: "#0E1729",
      text: "#F8FAFC",
      muted: "#CBD5E1",
      border: "#2A3B55",
      borderWidth: "1px",
      accent: "#34D399",
      accentText: "#042F2E",
      okBg: "#064E3B",
      okText: "#D1FAE5",
      warnBg: "#78350F",
      warnText: "#FEF3C7",
      dangerBg: "#7F1D1D",
      dangerText: "#FEE2E2",
      badgeBg: "#1E293B",
      badgeText: "#E2E8F0"
    };
  }
  return {
    bg: "#F4F7FA",
    panel: "#FFFFFF",
    solidMoneyBg: "#FFFFFF",
    subtleBg: "#F8FAFC",
    heroBg: "#FFFFFF",
    heroBorder: "#D6E2EC",
    navBg: "#FFFFFF",
    text: "#0F172A",
    muted: "#475569",
    border: "#D8E2EC",
    borderWidth: "1px",
    accent: "#0B5E4F",
    accentText: "#FFFFFF",
    okBg: "#E6F7F1",
    okText: "#0B5E4F",
    warnBg: "#FEF3C7",
    warnText: "#78350F",
    dangerBg: "#FEE2E2",
    dangerText: "#991B1B",
    badgeBg: "#EDF2F7",
    badgeText: "#1E293B"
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

export const ZensyBoliviaConsumerApp: React.FC<ZensyBoliviaConsumerAppProps> = ({
  apiBaseUrl,
  sandboxBearerToken
}) => {
  const [activeTab, setActiveTab] = useState<ConsumerTab>("home");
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
  const [step4Receipt, setStep4Receipt] = useState<Step4Receipt | null>(null);

  // Household comparators (collapsible inside Comprar)
  const [kwhInput, setKwhInput] = useState<number>(65);
  const [cuotaCashBs, setCuotaCashBs] = useState<number>(2500);
  const [cuotaMonthlyBs, setCuotaMonthlyBs] = useState<number>(260);
  const [cuotaMonths, setCuotaMonths] = useState<number>(12);

  // Mis QRs state
  const [qrFilter, setQrFilter] = useState<"pending" | "alerts" | "paid">("pending");
  const [qrPasteInput, setQrPasteInput] = useState<string>("");
  const [qrModalChallenge, setQrModalChallenge] = useState<ActivePayChallenge | null>(null);
  const [qrModalStepUpChecked, setQrModalStepUpChecked] = useState<boolean>(false);
  const [qrPayingBusy, setQrPayingBusy] = useState<boolean>(false);

  // Facturas y Pagos state
  const [siatPasteInput, setSiatPasteInput] = useState<string>("");
  const [topupOp, setTopupOp] = useState<"ENTEL" | "TIGO" | "VIVA">("ENTEL");
  const [topupPhone, setTopupPhone] = useState<string>("70012345");
  const [topupAmountBs, setTopupAmountBs] = useState<number>(30);
  const [diasporaAlias, setDiasporaAlias] = useState<string>("Mamá en Santa Cruz");
  const [diasporaAmountBs, setDiasporaAmountBs] = useState<number>(180);
  const [secondaryResult, setSecondaryResult] = useState<string>("");

  const signerRef = useRef<Awaited<ReturnType<typeof createBrowserP256Signer>> | null>(null);
  const registeredKeyIdRef = useRef<string | null>(null);
  const qrUploadInputRef = useRef<HTMLInputElement | null>(null);

  const colors = useMemo(() => getThemeColors(theme), [theme]);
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
    setCartLines((prev) => {
      const sameMerchant = prev.length === 0 || prev[0]?.merchantId === offer.merchantId;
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
          merchantId: offer.merchantId,
          sku: offer.sku,
          title: offer.sanitizedTitle,
          unitPriceMinor: offer.unitPriceMinor,
          qty: 1
        }
      ];
    });
    if (activeCartMerchant && activeCartMerchant !== offer.merchantId) {
      setToast(`Cambiamos tu pedido a ${offer.merchantDisplayName} y agregamos ${offer.sanitizedTitle}.`);
    } else {
      setToast(`Agregado al pedido: ${offer.sanitizedTitle}.`);
    }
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
        totalCredit13Minor?: number;
        csvContent?: string;
        entryFileNames?: string[];
      }>("/api/bolivia/v1/siat-export-zip", "GET");
      if (bundle) {
        const csvText =
          bundle.csvContent ||
          [
            "NIT_EMISOR,NRO_FACTURA,CUF,FECHA,TOTAL_BS,CREDITO_13_BS",
            ...snapshot.siatInvoices.map(
              (inv) =>
                `${inv.nitEmisor},${inv.numeroFactura},${inv.cuf},${inv.issuedDateIso},${(inv.totalMinor / 100).toFixed(2)},${(inv.credit13Minor / 100).toFixed(2)}`
            )
          ].join("\n");
        triggerFileDownload(
          `Formulario110_${bundle.periodYm ?? "2026-11"}_Zensy.csv`,
          csvText,
          "text/csv;charset=utf-8"
        );
        setToast(
          `Respaldo Formulario 110 descargado (${bundle.eligibleInvoiceCount ?? snapshot.siatInvoices.length} facturas · crédito ${formatMoneyMinor(bundle.totalCredit13Minor ?? snapshot.valid120dRcIva13Minor)}).`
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
    setToast("Respaldo del Formulario 110 descargado.");
  }

  // Home Assistant submission
  async function handleAssistantSubmit(overrideText?: string) {
    const prompt = (overrideText ?? assistantInput).trim();
    if (!prompt) return;
    setAssistantInput("");
    setAssistantBusy(true);
    try {
      if (/aspirina|paracetamol|ibuprofeno|vitamina|bloqueador|solar|farmacia|farmacorp|ch[aá]vez/i.test(prompt)) {
        const cleanedQuery = prompt.replace(/^buscar\s+/i, "");
        setShopQuery(cleanedQuery);
        setActiveTab("shop");
        setShopStep(1);
        void runPharmacySearch(cleanedQuery);
        setAssistantReply("Abrí Comprar con el catálogo actualizado de Farmacorp y Farmacias Chávez.");
        return;
      }
      const looksLikeDraft = /\b\d{1,5}(?:[.,]\d{1,2})?\s*(?:bs|bolivianos?)\b/i.test(prompt);
      if (looksLikeDraft) {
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
        const res = await apiCallJson<{ replyEs?: string }>("/api/bolivia/v1/assistant", "POST", {
          prompt,
          aiEnabled: true
        });
        if (res?.replyEs) {
          setAssistantReply(res.replyEs);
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
    if (apiBaseUrl !== undefined) {
      const isXml = clean.startsWith("<");
      const ok = isXml
        ? await apiCallJson("/api/bolivia/v1/siat-import-xml", "POST", {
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
        setSiatPasteInput("");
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
    setSiatPasteInput("");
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

  const teaPercentLabel = useMemo(() => {
    if (cuotaCashBs <= 0 || cuotaMonths <= 0 || cuotaMonthlyBs * cuotaMonths <= cuotaCashBs) {
      return "0,0%";
    }
    let lo = 0;
    let hi = 2;
    for (let i = 0; i < 40; i++) {
      const mid = (lo + hi) * 0.5;
      let pv = 0;
      for (let k = 1; k <= cuotaMonths; k++) pv += cuotaMonthlyBs / Math.pow(1 + mid, k);
      if (pv > cuotaCashBs) lo = mid;
      else hi = mid;
    }
    return `${((Math.pow(1 + (lo + hi) * 0.5, 12) - 1) * 100).toFixed(1).replace(".", ",")}%`;
  }, [cuotaCashBs, cuotaMonthlyBs, cuotaMonths]);

  const kwhEstimateMinor = useMemo(() => {
    const k = Math.max(0, Math.min(2000, kwhInput));
    if (k <= 20) return 1_850;
    if (k <= 70) return 1_850 + Math.round((k - 20) * 62);
    if (k <= 120) return 4_950 + Math.round((k - 70) * 78);
    return 8_850 + Math.round((k - 120) * 96);
  }, [kwhInput]);

  const cycleTheme = () => {
    setTheme((t) => (t === "light" ? "dark" : t === "dark" ? "sunlight" : "light"));
  };
  const themeLabel = theme === "light" ? "Claro" : theme === "dark" ? "Oscuro" : "Modo Sol";

  const navItems: Array<{ id: ConsumerTab; label: string; shortLabel: string; badge?: number }> = [
    { id: "home", label: "Inicio", shortLabel: "Inicio" },
    { id: "shop", label: "Comprar", shortLabel: "Comprar", badge: cartLines.reduce((s, l) => s + l.qty, 0) || undefined },
    { id: "qrs", label: "Mis QRs", shortLabel: "Mis QRs", badge: pendingQrs.length || undefined },
    { id: "bills", label: "Facturas y Pagos", shortLabel: "Facturas", badge: snapshot.siatInvoices.length || undefined }
  ];

  const cardStyle: React.CSSProperties = {
    backgroundColor: colors.panel,
    border: `${colors.borderWidth} solid ${colors.border}`,
    borderRadius: "16px",
    padding: isMobile ? "16px" : "22px",
    boxSizing: "border-box",
    minWidth: 0
  };

  const moneyCardStyle: React.CSSProperties = {
    backgroundColor: colors.solidMoneyBg,
    border: `${colors.borderWidth} solid ${colors.border}`,
    borderRadius: "14px",
    padding: "14px 16px",
    boxSizing: "border-box",
    minWidth: 0
  };

  const primaryBtnStyle: React.CSSProperties = {
    minHeight: "46px",
    padding: "10px 18px",
    borderRadius: "12px",
    border: theme === "sunlight" ? `2px solid ${colors.border}` : "none",
    backgroundColor: colors.accent,
    color: colors.accentText,
    fontWeight: 700,
    fontSize: "14px",
    cursor: "pointer"
  };

  const secondaryBtnStyle: React.CSSProperties = {
    minHeight: "44px",
    padding: "9px 14px",
    borderRadius: "12px",
    border: `${colors.borderWidth} solid ${colors.border}`,
    backgroundColor: colors.solidMoneyBg,
    color: colors.text,
    fontWeight: 600,
    fontSize: "14px",
    cursor: "pointer"
  };

  const inputStyle: React.CSSProperties = {
    width: "100%",
    minHeight: "44px",
    padding: "10px 12px",
    borderRadius: "10px",
    border: `${colors.borderWidth} solid ${colors.border}`,
    backgroundColor: colors.solidMoneyBg,
    color: colors.text,
    fontSize: "15px",
    boxSizing: "border-box"
  };

  return (
    <div
      data-testid="zensy-consumer-app-root"
      style={{
        minHeight: "100vh",
        width: "100%",
        maxWidth: "100vw",
        overflowX: "hidden",
        backgroundColor: colors.bg,
        color: colors.text,
        fontFamily: "system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif",
        lineHeight: 1.5,
        boxSizing: "border-box",
        display: "flex",
        flexDirection: isDesktop ? "row" : "column"
      }}
    >
      <style>{`
        *, *::before, *::after { box-sizing: border-box; }
        button:focus-visible, a:focus-visible, input:focus-visible, select:focus-visible, summary:focus-visible {
          outline: 3px solid ${colors.accent};
          outline-offset: 2px;
        }
      `}</style>

      {/* Desktop Left Sidebar */}
      {isDesktop && (
        <aside
          aria-label="Navegación principal"
          style={{
            width: "248px",
            flexShrink: 0,
            backgroundColor: colors.navBg,
            borderRight: `${colors.borderWidth} solid ${colors.border}`,
            padding: "24px 16px",
            display: "flex",
            flexDirection: "column",
            justifyContent: "space-between",
            position: "sticky",
            top: 0,
            height: "100vh"
          }}
        >
          <div>
            <div style={{ padding: "0 8px 20px" }}>
              <div style={{ fontSize: "18px", fontWeight: 800, letterSpacing: "-0.02em" }}>
                Zensy Asistente
              </div>
              <div style={{ fontSize: "12px", color: colors.muted, marginTop: "2px" }}>
                Bolivia · Bs 0,00 en custodia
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
                    onClick={() => setActiveTab(n.id)}
                    style={{
                      display: "flex",
                      alignItems: "center",
                      justifyContent: "space-between",
                      width: "100%",
                      minHeight: "46px",
                      padding: "10px 14px",
                      borderRadius: "12px",
                      border: active ? `1px solid ${colors.accent}` : "1px solid transparent",
                      backgroundColor: active ? colors.accent : "transparent",
                      color: active ? colors.accentText : colors.text,
                      fontWeight: active ? 700 : 600,
                      fontSize: "14px",
                      cursor: "pointer",
                      textAlign: "left"
                    }}
                  >
                    <span>{n.label}</span>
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

          <div style={{ display: "flex", flexDirection: "column", gap: "10px", paddingTop: "16px", borderTop: `1px solid ${colors.border}` }}>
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
          flex: 1,
          minWidth: 0,
          display: "flex",
          flexDirection: "column",
          paddingBottom: isMobile ? "84px" : "24px"
        }}
      >
        {/* Minimal Clean Header */}
        <header
          style={{
            backgroundColor: colors.navBg,
            borderBottom: `${colors.borderWidth} solid ${colors.border}`,
            padding: isMobile ? "12px 14px" : "14px 28px",
            display: "flex",
            flexWrap: "wrap",
            alignItems: "center",
            justifyContent: "space-between",
            gap: "10px"
          }}
        >
          <div style={{ minWidth: 0 }}>
            <h1 style={{ margin: 0, fontSize: isMobile ? "17px" : "20px", fontWeight: 800 }}>
              Zensy Asistente Bolivia
            </h1>
            <div style={{ fontSize: "12px", color: colors.muted }}>
              Bs 0,00 en custodia · Pagos directos desde tu banco
            </div>
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", alignItems: "center", gap: "8px" }}>
            <button
              type="button"
              data-testid="consumer-theme-cycle-btn"
              onClick={cycleTheme}
              aria-label={`Cambiar tema visual. Tema actual: ${themeLabel}`}
              style={{ ...secondaryBtnStyle, padding: "8px 12px", fontSize: "13px" }}
            >
              Tema: {themeLabel}
            </button>
            <button
              type="button"
              data-testid="consumer-account-btn"
              onClick={() => setAccountModalSection("auth")}
              style={{ ...primaryBtnStyle, padding: "8px 14px", fontSize: "13px" }}
            >
              {authMe.authenticated && authMe.user && !authMe.user.isGuestDemo
                ? authMe.user.displayName
                : "Mi Cuenta"}
            </button>
          </div>
        </header>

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
                      Compara Farmacorp y Chávez y paga con QR verificado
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

              {/* Calm Assistant Card */}
              <section aria-label="Asistente Bolivia" style={cardStyle}>
                <h2 style={{ margin: "0 0 6px", fontSize: "17px", fontWeight: 800 }}>
                  Pregúntale o anota un gasto
                </h2>
                <p style={{ margin: "0 0 12px", fontSize: "13px", color: colors.muted }}>
                  Escribe en español boliviano. Siempre te pediremos confirmación antes de guardar o pagar.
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
                    placeholder="Ej. Anoté 45 Bs de trufi o Buscar bloqueador solar"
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

                <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginTop: "10px" }}>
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

          {/* ======================== 2. COMPRAR (4-STEP FLOW) ======================== */}
          {activeTab === "shop" && (
            <>
              <section aria-label="Compra asistida en farmacias" style={cardStyle}>
                <div style={{ marginBottom: "16px" }}>
                  <h2 style={{ margin: 0, fontSize: "19px", fontWeight: 800 }}>
                    Compra en farmacias con QR verificado
                  </h2>
                  <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
                    Compara precios reales en Farmacorp y Farmacias Chávez, paga con seguridad y guarda tu factura 13%.
                  </p>
                </div>

                {/* 4-Step Progress Indicator */}
                <ol
                  aria-label="Pasos de compra"
                  style={{
                    listStyle: "none",
                    padding: 0,
                    margin: "0 0 20px",
                    display: "grid",
                    gridTemplateColumns: isMobile ? "repeat(2, minmax(0, 1fr))" : "repeat(4, minmax(0, 1fr))",
                    gap: "8px"
                  }}
                >
                  {[
                    { step: 1 as const, label: "1. Buscar" },
                    { step: 2 as const, label: "2. Tu pedido" },
                    { step: 3 as const, label: "3. Pagar QR" },
                    { step: 4 as const, label: "4. Factura 13%" }
                  ].map((s) => {
                    const isCurrent = shopStep === s.step;
                    const isDone = shopStep > s.step;
                    return (
                      <li
                        key={s.step}
                        style={{
                          padding: "8px 10px",
                          borderRadius: "10px",
                          fontSize: "13px",
                          fontWeight: isCurrent || isDone ? 700 : 600,
                          textAlign: "center",
                          backgroundColor: isCurrent
                            ? colors.accent
                            : isDone
                              ? colors.okBg
                              : colors.subtleBg,
                          color: isCurrent
                            ? colors.accentText
                            : isDone
                              ? colors.okText
                              : colors.muted,
                          border: `${colors.borderWidth} solid ${isCurrent ? colors.accent : colors.border}`
                        }}
                      >
                        {isDone ? `✓ ${s.label}` : s.label}
                      </li>
                    );
                  })}
                </ol>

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
                                    <div style={{ display: "flex", flexWrap: "wrap", alignItems: "center", justifyContent: "space-between", gap: "8px" }}>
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

                        <div style={{ display: "flex", flexWrap: "wrap", gap: "10px", marginTop: "4px" }}>
                          <button
                            type="button"
                            data-testid="consumer-pay-cart-qr-btn"
                            disabled={shopBusy}
                            onClick={() => void handleConfirmStep3Payment()}
                            style={primaryBtnStyle}
                          >
                            {shopBusy ? "Autorizando pago..." : "Autorizar y pagar ahora"}
                          </button>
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
                        data-testid="consumer-step4-download-zip-btn"
                        onClick={() => void handleDownloadF110Zip()}
                        style={primaryBtnStyle}
                      >
                        Descargar respaldo Formulario 110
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

              {/* Collapsible Household Comparators */}
              <details style={cardStyle}>
                <summary style={{ cursor: "pointer", fontWeight: 700, fontSize: "15px" }}>
                  Comparadores de ahorro del hogar (Luz, Cuotas reales, Internet)
                </summary>
                <div
                  style={{
                    marginTop: "16px",
                    display: "grid",
                    gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                    gap: "14px"
                  }}
                >
                  <div style={moneyCardStyle}>
                    <div style={{ fontWeight: 700, fontSize: "14px", marginBottom: "8px" }}>
                      Simulador de factura de luz (kWh)
                    </div>
                    <label htmlFor="consumer-kwh-input" style={{ fontSize: "13px", color: colors.muted }}>
                      Consumo mensual estimado (kWh): <strong>{kwhInput} kWh</strong>
                    </label>
                    <input
                      id="consumer-kwh-input"
                      type="range"
                      min={15}
                      max={350}
                      value={kwhInput}
                      onChange={(e) => setKwhInput(Number(e.target.value))}
                      style={{ width: "100%", marginTop: "8px" }}
                    />
                    <div style={{ fontSize: "15px", fontWeight: 800, marginTop: "6px" }}>
                      Estimado: {formatMoneyMinor(kwhEstimateMinor)}
                    </div>
                  </div>
                  <div style={moneyCardStyle}>
                    <div style={{ fontWeight: 700, fontSize: "14px", marginBottom: "8px" }}>
                      Calculadora de costo real en cuotas
                    </div>
                    <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr 1fr", gap: "6px" }}>
                      <label style={{ fontSize: "12px" }}>
                        Contado Bs
                        <input
                          type="number"
                          value={cuotaCashBs}
                          onChange={(e) => setCuotaCashBs(Number(e.target.value))}
                          style={{ ...inputStyle, minHeight: "38px", padding: "6px" }}
                        />
                      </label>
                      <label style={{ fontSize: "12px" }}>
                        Cuota Bs
                        <input
                          type="number"
                          value={cuotaMonthlyBs}
                          onChange={(e) => setCuotaMonthlyBs(Number(e.target.value))}
                          style={{ ...inputStyle, minHeight: "38px", padding: "6px" }}
                        />
                      </label>
                      <label style={{ fontSize: "12px" }}>
                        Meses
                        <input
                          type="number"
                          value={cuotaMonths}
                          onChange={(e) => setCuotaMonths(Number(e.target.value))}
                          style={{ ...inputStyle, minHeight: "38px", padding: "6px" }}
                        />
                      </label>
                    </div>
                    <div style={{ fontSize: "14px", fontWeight: 800, marginTop: "8px" }}>
                      Interés anual real (TEA): {teaPercentLabel}
                    </div>
                  </div>
                </div>
              </details>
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
                                  onClick={() => void handleOpenQrPayModal(item)}
                                  style={{ ...primaryBtnStyle, minHeight: "40px", padding: "6px 14px", fontSize: "13px" }}
                                >
                                  Revisar y pagar
                                </button>
                              )}
                              {item.state === "EN_PROCESO" && (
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
                              )}
                              {item.state === "PAGADO" && (
                                <span style={{ fontSize: "13px", fontWeight: 700, color: colors.okText }}>
                                  ✓ Pagado
                                </span>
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

          {/* ======================== 4. FACTURAS Y PAGOS ======================== */}
          {activeTab === "bills" && (
            <>
              <section aria-label="Formulario 110 y facturas electrónicas" style={cardStyle}>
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
                    <h2 style={{ margin: 0, fontSize: "19px", fontWeight: 800 }}>
                      Formulario 110 · Crédito 13%
                    </h2>
                    <div style={{ fontSize: "13px", color: colors.muted }}>
                      Facturas electrónicas vigentes (últimos 120 días) sin duplicar gastos
                    </div>
                  </div>
                  <button
                    type="button"
                    data-testid="consumer-bills-download-zip"
                    onClick={() => void handleDownloadF110Zip()}
                    style={primaryBtnStyle}
                  >
                    Descargar paquete F-110
                  </button>
                </div>

                <div
                  style={{
                    display: "grid",
                    gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))",
                    gap: "12px",
                    marginBottom: "18px"
                  }}
                >
                  <div style={moneyCardStyle}>
                    <div style={{ fontSize: "12px", color: colors.muted }}>Crédito fiscal 13%</div>
                    <div style={{ fontSize: "22px", fontWeight: 800, color: colors.okText, marginTop: "4px" }}>
                      {formatMoneyMinor(snapshot.valid120dRcIva13Minor)}
                    </div>
                  </div>
                  <div style={moneyCardStyle}>
                    <div style={{ fontSize: "12px", color: colors.muted }}>Facturas guardadas</div>
                    <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
                      {snapshot.siatInvoices.length}
                    </div>
                  </div>
                  <div style={moneyCardStyle}>
                    <div style={{ fontSize: "12px", color: colors.muted }}>Monto respaldado</div>
                    <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
                      {formatMoneyMinor(snapshot.budgetView.fiscalBackedPortionMinor)}
                    </div>
                  </div>
                </div>

                <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
                  {snapshot.siatInvoices.map((inv) => (
                    <div
                      key={inv.id}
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
                        <div style={{ fontWeight: 700, fontSize: "14px" }}>
                          NIT {inv.nitEmisor} · Factura #{inv.numeroFactura}
                        </div>
                        <div style={{ fontSize: "12px", color: colors.muted }}>
                          Fecha {inv.issuedDateIso} · {inv.linkedPlannerTxIds.length > 0 ? "Enlazada a tu pago" : "Registrada"}
                        </div>
                      </div>
                      <div style={{ textAlign: isMobile ? "left" : "right" }}>
                        <div style={{ fontWeight: 800, fontSize: "15px" }}>
                          {formatMoneyMinor(inv.totalMinor)}
                        </div>
                        <div style={{ fontSize: "13px", fontWeight: 700, color: colors.okText }}>
                          Crédito 13%: +{formatMoneyMinor(inv.credit13Minor)}
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </section>

              <details style={cardStyle}>
                <summary style={{ cursor: "pointer", fontWeight: 700, fontSize: "15px" }}>
                  Importar una factura (enlace SIAT o XML)
                </summary>
                <div style={{ marginTop: "14px", display: "flex", flexDirection: "column", gap: "10px" }}>
                  <label htmlFor="consumer-siat-input" style={{ fontSize: "13px", color: colors.muted }}>
                    Pega el enlace QR de Impuestos Nacionales o el texto XML de tu factura:
                  </label>
                  <input
                    id="consumer-siat-input"
                    type="text"
                    value={siatPasteInput}
                    onChange={(e) => setSiatPasteInput(e.target.value)}
                    placeholder="https://siat.impuestos.gob.bo/consulta/QR?..."
                    style={inputStyle}
                  />
                  <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                    <button
                      type="button"
                      onClick={() => void handleImportSiatInvoice(siatPasteInput)}
                      style={primaryBtnStyle}
                    >
                      Guardar factura
                    </button>
                    <button
                      type="button"
                      onClick={() => void handleImportSiatInvoice(SAMPLE_SIAT_XML_CRE_HOME)}
                      style={secondaryBtnStyle}
                    >
                      Probar con factura de luz CRE
                    </button>
                  </div>
                </div>
              </details>

              <details style={cardStyle}>
                <summary style={{ cursor: "pointer", fontWeight: 700, fontSize: "15px" }}>
                  Recargas móviles y pagos familiares
                </summary>
                <div
                  style={{
                    marginTop: "14px",
                    display: "grid",
                    gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
                    gap: "14px"
                  }}
                >
                  <div style={moneyCardStyle}>
                    <div style={{ fontWeight: 700, fontSize: "14px", marginBottom: "8px" }}>
                      Recarga celular Bolivia
                    </div>
                    <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
                      <select
                        aria-label="Operadora móvil"
                        value={topupOp}
                        onChange={(e) => setTopupOp(e.target.value as "ENTEL" | "TIGO" | "VIVA")}
                        style={inputStyle}
                      >
                        <option value="ENTEL">Entel</option>
                        <option value="TIGO">Tigo</option>
                        <option value="VIVA">Viva</option>
                      </select>
                      <input
                        aria-label="Número de celular boliviano"
                        type="tel"
                        value={topupPhone}
                        onChange={(e) => setTopupPhone(e.target.value)}
                        style={inputStyle}
                      />
                      <input
                        aria-label="Monto en bolivianos"
                        type="number"
                        value={topupAmountBs}
                        onChange={(e) => setTopupAmountBs(Number(e.target.value))}
                        style={inputStyle}
                      />
                      <button
                        type="button"
                        onClick={() => {
                          void apiCallJson("/api/bolivia/v1/mobile-topup", "POST", {
                            operatorCode: topupOp,
                            boliviaPhone8Digits: topupPhone.replace(/\D/g, "").slice(0, 8),
                            packageBobMinor: Math.max(500, Math.round(topupAmountBs * 100))
                          }).then(() => {
                            setSecondaryResult(
                              `Recarga ${topupOp} de ${formatMoneyMinor(topupAmountBs * 100)} al ${topupPhone} procesada.`
                            );
                            void refreshState();
                          });
                        }}
                        style={primaryBtnStyle}
                      >
                        Recargar ahora
                      </button>
                    </div>
                  </div>

                  <div style={moneyCardStyle}>
                    <div style={{ fontWeight: 700, fontSize: "14px", marginBottom: "8px" }}>
                      Pagar servicio familiar desde el exterior
                    </div>
                    <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
                      <input
                        aria-label="Nombre del familiar"
                        type="text"
                        value={diasporaAlias}
                        onChange={(e) => setDiasporaAlias(e.target.value)}
                        style={inputStyle}
                      />
                      <input
                        aria-label="Monto de la factura en bolivianos"
                        type="number"
                        value={diasporaAmountBs}
                        onChange={(e) => setDiasporaAmountBs(Number(e.target.value))}
                        style={inputStyle}
                      />
                      <button
                        type="button"
                        onClick={() => {
                          void apiCallJson("/api/bolivia/v1/diaspora-bill-pay", "POST", {
                            beneficiaryAliasBo: diasporaAlias,
                            ecosystem: "SINTESIS_PAGOSNET",
                            billerCode: "CRE_SCZ",
                            customerReference: "10044229",
                            billAmountBobMinor: Math.max(1000, Math.round(diasporaAmountBs * 100))
                          }).then(() => {
                            setSecondaryResult(
                              `Servicio familiar para ${diasporaAlias} (${formatMoneyMinor(diasporaAmountBs * 100)}) enviado directo al ente recaudador.`
                            );
                            void refreshState();
                          });
                        }}
                        style={secondaryBtnStyle}
                      >
                        Pagar factura familiar
                      </button>
                    </div>
                  </div>
                </div>
                {secondaryResult ? (
                  <div style={{ marginTop: "10px", fontSize: "13px", fontWeight: 600, color: colors.okText }}>
                    {secondaryResult}
                  </div>
                ) : null}
              </details>
            </>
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

      {/* Mobile Fixed Bottom Navigation Bar */}
      {isMobile && (
        <nav
          aria-label="Navegación inferior"
          style={{
            position: "fixed",
            bottom: 0,
            left: 0,
            right: 0,
            zIndex: 40,
            backgroundColor: colors.navBg,
            borderTop: `${colors.borderWidth} solid ${colors.border}`,
            display: "grid",
            gridTemplateColumns: "repeat(4, minmax(0, 1fr))",
            padding: "6px 6px"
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
                  minHeight: "48px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: active ? colors.accent : "transparent",
                  color: active ? colors.accentText : colors.text,
                  fontWeight: active ? 800 : 600,
                  fontSize: "12px",
                  cursor: "pointer",
                  padding: "4px 2px"
                }}
              >
                {n.shortLabel}
                {n.badge ? ` (${n.badge})` : ""}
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
            backgroundColor: "rgba(15, 23, 42, 0.65)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            padding: "16px"
          }}
        >
          <div
            style={{
              ...cardStyle,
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
            <div style={{ display: "flex", gap: "10px", justifyContent: "flex-end" }}>
              <button type="button" onClick={() => setQrModalChallenge(null)} style={secondaryBtnStyle}>
                Cancelar
              </button>
              <button
                type="button"
                disabled={qrPayingBusy}
                onClick={() => void handleConfirmQrModalPay()}
                style={primaryBtnStyle}
              >
                {qrPayingBusy ? "Pagando..." : "Confirmar pago"}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Lazy Account / Plans / Legal Modal */}
      {accountModalSection && (
        <Suspense fallback={null}>
          <LazyAccountModal
            initialSection={accountModalSection}
            authMe={authMe}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
            colors={colors}
            onClose={() => setAccountModalSection(null)}
            onAuthMeUpdated={(next, msg) => {
              setAuthMe(next);
              if (msg) setToast(msg);
              void refreshState();
            }}
            onAccountDeleted={() => {
              setAccountModalSection(null);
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
