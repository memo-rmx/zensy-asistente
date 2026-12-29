import React, { Suspense, useEffect, useMemo, useRef, useState } from "react";
import type { OperationalAuthMeUi } from "./OperationalAuthBillingLegalModal";
import { decodeQrFromImageDataUrl, decodeQrFromImageFile } from "./qrImageDecoder";
import {
  AppetiteAmbientCanvas,
  AppetiteChartWaterfall,
  AppetiteSystemInspector,
  useAppetiteTheme
} from "./appetite";

const LazyOperationalHubModal = React.lazy(() => import("./OperationalAuthBillingLegalModal"));
import {
  createInitialSyntheticSnapshot,
  recomputeBudgetSnapshot,
  SAMPLE_SIAT_XML_CRE_HOME,
  SHARE_PRESETS
} from "./syntheticBoliviaState";
import {
  AntiQuishingLevel,
  BillerEcosystem,
  BoliviaHostShellAdapter,
  BoliviaWorkspaceSnapshot,
  buildCanonicalLinkingJson,
  computeRcIva13MinorHalfEven,
  computeSingleLedgerGremialClose,
  createBrowserP256Signer,
  createReadOnlyMicroProxyP256Signer,
  cryptoRandomHex,
  formatMoneyMinor,
  formatPlainDecimalMinor,
  HostShellMode,
  isAllowedSiatUrl,
  isValidOpaqueSchoolUnit,
  LedgerEnvelopeScope,
  parseBoundedDecimalStringToMinor,
  sha256HexBrowser,
  SiatInvoiceRecord,
  VaultQrItem,
  VaultState,
  WidgetDataState
} from "./types";

const DRAFT_STORAGE_KEY = "zensy_bolivia_share_draft_v1";

export interface ShareQrBoliviaWorkspaceProps {
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  hostAdapter?: BoliviaHostShellAdapter;
  initialWidgetState?: WidgetDataState;
}

function computeTeaPercentDisplay(cashMinor: number, downMinor: number, monthlyMinor: number, months: number): string {
  const principal = cashMinor - downMinor;
  if (months <= 0 || monthlyMinor * months <= principal) return "0,00%";
  let lo = 0;
  let hi = 2;
  for (let i = 0; i < 48; i++) {
    const mid = (lo + hi) * 0.5;
    let pv = 0;
    for (let k = 1; k <= months; k++) pv += monthlyMinor / Math.pow(1 + mid, k);
    if (pv > principal) lo = mid;
    else hi = mid;
  }
  const teaPct = (Math.pow(1 + (lo + hi) * 0.5, 12) - 1) * 100;
  return `${teaPct.toFixed(1).replace(".", ",")}%`;
}

interface PendingChallengeModal {
  item: VaultQrItem;
  challengeId: string;
  canonicalJson: string;
  digestPreview: string;
  serverNonce: string;
  expiresAtMs: number;
  requiresStepUp: boolean;
  deviceKeyId?: string;
  stepUpChallengeCode?: string | null;
  fromServer?: boolean;
}

export const ShareQrBoliviaWorkspace: React.FC<ShareQrBoliviaWorkspaceProps> = ({
  apiBaseUrl,
  sandboxBearerToken,
  hostAdapter,
  initialWidgetState = "populated"
}) => {
  const [shellMode, setShellMode] = useState<HostShellMode>(hostAdapter?.mode ?? "sandbox");
  const [darkTheme, setDarkTheme] = useState<boolean>(false);
  const [sunlightContrast, setSunlightContrast] = useState<boolean>(false);
  const { setTheme: setAppetiteLabTheme, platform: labPlatform } = useAppetiteTheme();
  useEffect(() => {
    setAppetiteLabTheme(sunlightContrast ? "sunlight" : darkTheme ? "dark" : "light");
  }, [darkTheme, sunlightContrast, setAppetiteLabTheme]);
  const [widgetState, setWidgetState] = useState<WidgetDataState>(initialWidgetState);
  const [activeTab, setActiveTab] = useState<
    "vault" | "siat" | "groups" | "gremial" | "comparator" | "cart" | "assistant" | "mlops"
  >("vault");
  const [stateFilter, setStateFilter] = useState<VaultState | "ALL">("ALL");
  const [aiEnabled, setAiEnabled] = useState<boolean>(true);
  const [snapshot, setSnapshot] = useState<BoliviaWorkspaceSnapshot>(() =>
    createInitialSyntheticSnapshot()
  );

  // QWB-4 & QWB-5 & Ola Cierre-3..4 interactive states
  const activeSignerRef = useRef<Awaited<ReturnType<typeof createBrowserP256Signer>> | null>(null);
  const [kwhInput, setKwhInput] = useState<number>(68);
  const [cartMerchant, setCartMerchant] = useState<"farmacorp" | "chavez">("farmacorp");
  const [cartSunQty, setCartSunQty] = useState<number>(1);
  const [cartVitQty, setCartVitQty] = useState<number>(1);
  const [cartCity, setCartCity] = useState<"SCZ" | "LPZ" | "CBBA">("SCZ");
  const [cartBuyerNit, setCartBuyerNit] = useState<string>("4829104");
  const [pharmacyQuery, setPharmacyQuery] = useState<string>("Bloqueador solar");
  const [pharmacySearching, setPharmacySearching] = useState<boolean>(false);
  const [pharmacyCompare, setPharmacyCompare] = useState<{
    query: string;
    city: string;
    cacheHit: boolean;
    blockedRxCount: number;
    politenessNoticeEs: string;
    farmacorpOffers: Array<{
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
    }>;
    chavezOffers: Array<{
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
    }>;
  } | null>(null);
  const [selectedCartPrimary, setSelectedCartPrimary] = useState<{
    merchantId: "farmacorp" | "chavez";
    sku: string;
    title: string;
    unitPriceMinor: number;
  } | null>(null);
  const [diasporaResult, setDiasporaResult] = useState<string>("");
  const [topupOperator, setTopupOperator] = useState<"ENTEL" | "TIGO" | "VIVA">("ENTEL");
  const [topupPhone, setTopupPhone] = useState<string>("70012345");
  const [voiceDraftInput, setVoiceDraftInput] = useState<string>(
    "Anotame 45 bolivianos de trufi al mercado"
  );
  const [whatsAppInput, setWhatsAppInput] = useState<string>("");
  const [whatsAppReplyBanner, setWhatsAppReplyBanner] = useState<string>(
    "Canal WhatsApp Business acotado al servicio Zensy (Política Meta 15-ene-2026 · trainingEligible=false)."
  );
  const [whatsAppDeepLink, setWhatsAppDeepLink] = useState<string>("");
  const [mlopsRawSample, setMlopsRawSample] = useState<string>(
    "Consulta saldo Bs 1.663,50 en cuenta 4010998877 tel 70012345"
  );
  const [mlopsTokenizedPreview, setMlopsTokenizedPreview] = useState<string>(
    "Consulta saldo {{metric:m_0}} en cuenta [REDACTED_ID] tel [REDACTED_ID]"
  );
  const [mlopsProvenance, setMlopsProvenance] = useState<
    | "SYNTHETIC_DETERMINISTIC_BO"
    | "GEMMA4_31B_APACHE2_TEACHER"
    | "PROHIBITED_PROPRIETARY_LLM"
    | "PROHIBITED_WHATSAPP_CHANNEL"
  >("GEMMA4_31B_APACHE2_TEACHER");

  // QWB-2 & QWB-3 interactive states
  const [homeUtilityRndMode, setHomeUtilityRndMode] = useState<boolean>(true);
  const [schoolUnitInput, setSchoolUnitInput] = useState<string>("");
  const [billerEco, setBillerEco] = useState<BillerEcosystem>("LIBELULA_TODOTIX");
  const [billerRef, setBillerRef] = useState<string>("DPTO-4B");
  const [billerResultBanner, setBillerResultBanner] = useState<string>("");
  const [pasanakuAliasInput, setPasanakuAliasInput] = useState<string>("");
  const [pasanakuDisclaimerChecked, setPasanakuDisclaimerChecked] = useState<boolean>(false);

  // REQ-142: Persist unsaved manual QR / note form draft across restarts
  const [manualPayloadDraft, setManualPayloadDraft] = useState<string>(() => {
    try {
      return globalThis.localStorage?.getItem(DRAFT_STORAGE_KEY) ?? "";
    } catch {
      return "";
    }
  });
  const [expectedMerchantDraft, setExpectedMerchantDraft] = useState<string>("");
  const [statusBanner, setStatusBanner] = useState<string>(
    "Escudo Anti-Quishing ASFI activo · Descifrado bancario vía riel QRProviderDTO (read-qr)."
  );

  const [challengeModal, setChallengeModal] = useState<PendingChallengeModal | null>(null);
  const [stepUpChecked, setStepUpChecked] = useState<boolean>(false);
  const [lastSignatureProof, setLastSignatureProof] = useState<string>("");

  const [siatInput, setSiatInput] = useState<string>(
    "1028113024|99120|390400112233|2026-11-20|214.00|198.00|AB-CD-12-34|4829104|0|0|0|0"
  );
  const [exportedCsvPreview, setExportedCsvPreview] = useState<string>("");

  const [assistantPrompt, setAssistantPrompt] = useState<string>("");
  const [omnibarInput, setOmnibarInput] = useState<string>("");
  const [a1DraftCards, setA1DraftCards] = useState<
    Array<{
      draftId: string;
      kind: "HOME_EXPENSE" | "GREMIAL_BUSINESS" | "SIAT_UTILITY_F110";
      titleEs: string;
      amountMinor: number;
      eligibleF110: boolean;
    }>
  >([]);
  const [isFoldableUnfolded, setIsFoldableUnfolded] = useState<boolean>(() =>
    typeof window !== "undefined" ? window.innerWidth >= 740 : false
  );
  const [isDesktopWeb, setIsDesktopWeb] = useState<boolean>(() =>
    typeof window !== "undefined" ? window.innerWidth >= 1024 : false
  );
  const [operationalHubSection, setOperationalHubSection] = useState<
    "auth" | "plans" | "legal" | null
  >(null);
  const [authMe, setAuthMe] = useState<OperationalAuthMeUi>({
    authenticated: false,
    user: null,
    subscription: null,
    activeSessions: [],
    legalDocuments: []
  });
  const [offlineQueuedCount, setOfflineQueuedCount] = useState<number>(0);
  const roSignerRef = useRef<Awaited<ReturnType<typeof createReadOnlyMicroProxyP256Signer>> | null>(
    null
  );
  const [enrollCodeInput, setEnrollCodeInput] = useState<string>("");
  const [flywheelLiveStatus, setFlywheelLiveStatus] = useState<{
    externalFastGatewayConfigured: boolean;
    geminiConfigured: boolean;
    openAiConfigured: boolean;
    microProxyEnabled: boolean;
    microProxyUpstreamMode: string;
    enrolledDeviceKeyIds: string[];
  }>({
    externalFastGatewayConfigured: false,
    geminiConfigured: false,
    openAiConfigured: false,
    microProxyEnabled: true,
    microProxyUpstreamMode: "LOCAL_SANDBOX",
    enrolledDeviceKeyIds: []
  });
  const [assistantLog, setAssistantLog] = useState<
    Array<{
      prompt: string;
      reply: string;
      aiActive: boolean;
      blocked?: boolean;
      toolTag?: string;
      modelTag?: string;
    }>
  >([
    {
      prompt: "Estado inicial de seguridad",
      reply:
        "En Zensy Asistente Bolivia tienes 2 QRs verificados listos en Bóveda y 1 QR retenido por alerta ASFI Anti-Quishing (destinatario bancario distinto a FARMACORP S.A.).",
      aiActive: true,
      toolTag: "vault_anti_quish_summary",
      modelTag: "tri-router:gemma-4-26b-a4b-it-shadow+verified"
    }
  ]);

  function applyServerSnapshot(data: unknown) {
    if (!data || typeof data !== "object") return;
    const rec = data as Partial<BoliviaWorkspaceSnapshot> & {
      f110Pack?: { daysUntil20thDeadline?: number };
    };
    if (!Array.isArray(rec.vaultItems)) return;
    const packDays = rec.f110Pack?.daysUntil20thDeadline;
    setSnapshot((prev) => ({
      ...prev,
      ...(rec as BoliviaWorkspaceSnapshot),
      daysUntilF110Deadline:
        typeof rec.daysUntilF110Deadline === "number"
          ? rec.daysUntilF110Deadline
          : typeof packDays === "number"
            ? packDays
            : prev.daysUntilF110Deadline
    }));
  }

  async function apiCallJson<T = unknown>(
    path: string,
    method: "GET" | "POST",
    bodyObj?: unknown
  ): Promise<T | null> {
    if (apiBaseUrl === undefined) return null;
    const headers: Record<string, string> = {};
    if (method === "POST") headers["Content-Type"] = "application/json";
    if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
    try {
      const r = await fetch(`${apiBaseUrl}${path}`, {
        method,
        headers,
        credentials: "same-origin",
        body: method === "POST" ? JSON.stringify(bodyObj ?? {}) : undefined
      });
      if (!r.ok) return null;
      return (await r.json()) as T;
    } catch {
      return null;
    }
  }

  async function refreshLiveBackendState(): Promise<void> {
    const [data, fw, me] = await Promise.all([
      apiCallJson("/api/bolivia/v1/state", "GET"),
      apiCallJson<{
        externalFastGatewayConfigured?: boolean;
        geminiConfigured?: boolean;
        openAiConfigured?: boolean;
        microProxyEnabled?: boolean;
        microProxyUpstreamMode?: string;
        enrolledDeviceKeyIds?: string[];
      }>("/api/bolivia/v1/flywheel-status", "GET"),
      apiCallJson<OperationalAuthMeUi>("/api/bolivia/v1/auth/me", "GET")
    ]);
    if (data) applyServerSnapshot(data);
    if (me) setAuthMe(me);
    if (fw) {
      setFlywheelLiveStatus((prev) => ({
        externalFastGatewayConfigured:
          fw.externalFastGatewayConfigured ?? prev.externalFastGatewayConfigured,
        geminiConfigured: fw.geminiConfigured ?? prev.geminiConfigured,
        openAiConfigured: fw.openAiConfigured ?? prev.openAiConfigured,
        microProxyEnabled: fw.microProxyEnabled ?? prev.microProxyEnabled,
        microProxyUpstreamMode: fw.microProxyUpstreamMode ?? prev.microProxyUpstreamMode,
        enrolledDeviceKeyIds: fw.enrolledDeviceKeyIds ?? prev.enrolledDeviceKeyIds
      }));
    }
  }

  useEffect(() => {
    try {
      if (manualPayloadDraft) {
        globalThis.localStorage?.setItem(DRAFT_STORAGE_KEY, manualPayloadDraft);
      } else {
        globalThis.localStorage?.removeItem(DRAFT_STORAGE_KEY);
      }
    } catch {
      // Ignore storage quota errors in restricted sandboxes
    }
  }, [manualPayloadDraft]);

  useEffect(() => {
    if (apiBaseUrl === undefined) return;
    let cancelled = false;
    const headers: Record<string, string> = {};
    if (sandboxBearerToken) {
      headers.Authorization = `Bearer ${sandboxBearerToken}`;
    }
    fetch(`${apiBaseUrl}/api/bolivia/v1/state`, {
      headers,
      credentials: "same-origin"
    })
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (!cancelled && data) {
          applyServerSnapshot(data);
          return fetch(`${apiBaseUrl}/api/bolivia/v1/flywheel-status`, {
            headers,
            credentials: "same-origin"
          }).then((fr) => (fr.ok ? fr.json() : null));
        }
        return null;
      })
      .then((fw) => {
        if (!cancelled && fw) {
          setFlywheelLiveStatus((prev) => ({
            externalFastGatewayConfigured:
              fw.externalFastGatewayConfigured ?? prev.externalFastGatewayConfigured,
            geminiConfigured: fw.geminiConfigured ?? prev.geminiConfigured,
            openAiConfigured: fw.openAiConfigured ?? prev.openAiConfigured,
            microProxyEnabled: fw.microProxyEnabled ?? prev.microProxyEnabled,
            microProxyUpstreamMode: fw.microProxyUpstreamMode ?? prev.microProxyUpstreamMode,
            enrolledDeviceKeyIds: fw.enrolledDeviceKeyIds ?? prev.enrolledDeviceKeyIds
          }));
        }
        return fetch(`${apiBaseUrl}/api/bolivia/v1/auth/me`, {
          headers,
          credentials: "same-origin"
        }).then((mr) => (mr.ok ? mr.json() : null));
      })
      .then((me) => {
        if (!cancelled && me) {
          setAuthMe(me as OperationalAuthMeUi);
        }
      })
      .catch(() => {
        // Stay seamlessly on local deterministic engine if backend is offline
      });
    return () => {
      cancelled = true;
    };
  }, [apiBaseUrl, sandboxBearerToken]);

  useEffect(() => {
    if (typeof window === "undefined") return;
    const onResize = () => {
      setIsFoldableUnfolded(window.innerWidth >= 740);
      setIsDesktopWeb(window.innerWidth >= 1024);
    };
    window.addEventListener("resize", onResize);
    return () => window.removeEventListener("resize", onResize);
  }, []);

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
    // Codex P2-2: validate PKCE state BEFORE consuming/deleting the active transaction in sessionStorage
    if (!savedVerifier || savedState !== state) {
      setStatusBanner("Retorno OIDC Continuar con Zensy rechazado por estado PKCE no coincidente.");
      return;
    }
    try {
      window.sessionStorage.removeItem("zensy_bo_pkce_state");
      window.sessionStorage.removeItem("zensy_bo_pkce_verifier");
    } catch {
      // ignore storage cleanup errors
    }
    const headers: Record<string, string> = { "Content-Type": "application/json" };
    if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
    void fetch(`${apiBaseUrl}/api/bolivia/v1/auth/zensy/exchange`, {
      method: "POST",
      headers,
      credentials: "same-origin",
      body: JSON.stringify({
        state,
        code,
        codeVerifier: savedVerifier,
        deviceLabel: "Web Operacional Bolivia (OIDC)"
      })
    })
      .then(async (r) => {
        if (!r.ok) {
          setStatusBanner(`No se pudo completar el retorno OIDC de Zensy (HTTP ${r.status}).`);
          return;
        }
        const me = (await r.json()) as OperationalAuthMeUi;
        setAuthMe(me);
        setStatusBanner(
          `Sesión federada Continuar con Zensy verificada (${me.user?.displayName ?? "Titular Zensy"}) · +50 turnos/mes activos.`
        );
      })
      .catch(() => {
        setStatusBanner("Error de red al completar el retorno OIDC Continuar con Zensy.");
      });
  }, [apiBaseUrl, sandboxBearerToken]);

  useEffect(() => {
    const g = globalThis as unknown as {
      __ZENSY_RECEIVE_NATIVE_SHARE__?: (payloadJson: string) => void;
      __ZENSY_PULL_NATIVE_SHARE__?: () => void;
      ZensyNativeBridge?: { consumePendingShareJson?: () => string };
    };
    const handleNativeJson = (payloadJson: string) => {
      try {
        const parsed = JSON.parse(payloadJson) as {
          rawPayload?: string;
          sharedImageDataUrl?: string;
          sharedPdfPageDataUrls?: string[];
          sourceHint?: string;
          expectedMerchantHint?: string;
          abstained?: boolean;
          reason?: string;
        };
        if (parsed.abstained && parsed.reason) {
          setActiveTab("vault");
          setStatusBanner(parsed.reason);
          return;
        }
        if (parsed.rawPayload) {
          setActiveTab("vault");
          handleShareIntake({
            rawPayload: parsed.rawPayload,
            sourceHint: parsed.sourceHint ?? "WhatsApp → Z Fold 7 Share",
            expectedMerchantHint: parsed.expectedMerchantHint ?? "",
            userNote: "Recibido desde hoja nativa Android ACTION_SEND"
          });
          return;
        }
        if (parsed.sharedImageDataUrl) {
          setActiveTab("vault");
          setStatusBanner("Decodificando imagen QR compartida desde Android offline (<200 ms)...");
          void decodeQrFromImageDataUrl(parsed.sharedImageDataUrl).then((res) => {
            if (!res.accepted || !res.rawPayload) {
              setStatusBanner(
                res.rejectionCode === "AMBIGUOUS_MULTI_QR_IMAGE"
                  ? "REQ-B04: se detectaron múltiples QRs en la imagen compartida; comparte solo 1 QR."
                  : `No se pudo extraer un QR válido de la imagen (${res.rejectionCode ?? "NO_QR"}).`
              );
              return;
            }
            handleShareIntake({
              rawPayload: res.rawPayload,
              sourceHint: parsed.sourceHint ?? "WhatsApp / Android Share Imagen",
              expectedMerchantHint: parsed.expectedMerchantHint ?? "",
              userNote: `Decodificado offline en ${res.elapsedMs} ms sin guardar en Galería`
            });
          });
          return;
        }
        if (Array.isArray(parsed.sharedPdfPageDataUrls) && parsed.sharedPdfPageDataUrls.length > 0) {
          setActiveTab("vault");
          setStatusBanner(
            `Analizando ${parsed.sharedPdfPageDataUrls.length} página(s) del PDF compartido (<200 ms)...`
          );
          void Promise.all(
            parsed.sharedPdfPageDataUrls.slice(0, 3).map((u) => decodeQrFromImageDataUrl(u))
          ).then((outcomes) => {
            if (outcomes.some((o) => o.rejectionCode === "AMBIGUOUS_MULTI_QR_IMAGE")) {
              setStatusBanner("REQ-B04: el PDF contiene múltiples QRs ambiguos; comparte solo 1 QR.");
              return;
            }
            const distinctPayloads = Array.from(
              new Set(outcomes.filter((o) => o.accepted && o.rawPayload).map((o) => o.rawPayload!))
            );
            if (distinctPayloads.length > 1) {
              setStatusBanner("REQ-B04: se detectaron múltiples QRs distintos en el PDF compartido.");
              return;
            }
            if (distinctPayloads.length === 0) {
              setStatusBanner("No se encontró ningún código QR legible en las páginas del PDF compartido.");
              return;
            }
            handleShareIntake({
              rawPayload: distinctPayloads[0]!,
              sourceHint: parsed.sourceHint ?? "WhatsApp / Android Share PDF",
              expectedMerchantHint: parsed.expectedMerchantHint ?? "",
              userNote: "Extraído de PDF compartido en memoria privada (0 archivos en Galería)"
            });
          });
        }
      } catch {
        // Ignore malformed bridge messages
      }
    };
    const pullFromNative = () => {
      const pending = g.ZensyNativeBridge?.consumePendingShareJson?.();
      if (pending) {
        handleNativeJson(pending);
      }
    };
    g.__ZENSY_RECEIVE_NATIVE_SHARE__ = handleNativeJson;
    g.__ZENSY_PULL_NATIVE_SHARE__ = pullFromNative;
    pullFromNative();
    return () => {
      delete g.__ZENSY_RECEIVE_NATIVE_SHARE__;
      delete g.__ZENSY_PULL_NATIVE_SHARE__;
    };
  });

  function handleOmnibarSubmit(overrideText?: string) {
    const text = (overrideText ?? omnibarInput).trim();
    if (!text) {
      setStatusBanner("Escribe o dicta un gasto o sube un recibo en la barra multimodal.");
      return;
    }
    if (/digo|mejor\s+dicho|perd[oó]n|no\s+espera/i.test(text)) {
      setStatusBanner(
        "Corrección hablada detectada ('digo / mejor dicho'): confirma el monto exacto antes de crear el borrador A1."
      );
      return;
    }
    if (apiBaseUrl !== undefined) {
      void apiCallJson<{
        accepted: boolean;
        abstainedReasonEs?: string | null;
        drafts?: Array<{
          draftId: string;
          kind: "HOME_EXPENSE" | "GREMIAL_BUSINESS" | "SIAT_UTILITY_F110";
          titleEs: string;
          amountMinor: number;
          eligibleF110: boolean;
        }>;
      }>("/api/bolivia/v1/omnibar-parse", "POST", { rawInputEsBo: text }).then((res) => {
        if (!res) {
          setOfflineQueuedCount((c) => c + 1);
          setStatusBanner("Sin señal: borrador guardado en cola local para sincronizar al reconectar.");
          return;
        }
        if (!res.accepted || !res.drafts?.length) {
          setStatusBanner(res.abstainedReasonEs ?? "No se pudo extraer un monto claro.");
          return;
        }
        setA1DraftCards(res.drafts);
        setOmnibarInput("");
        setActiveTab("vault");
        setStatusBanner(
          `Copiloto Gemma 4 preparó ${res.drafts.length} borrador(es) A1 para tu confirmación.`
        );
      });
      return;
    }

    const clauses = text
      .split(/(?:\s*,\s*y\s+|\s+y\s+(?=\d|revis|anot|pag)|\s*;\s*)/i)
      .map((s) => s.trim())
      .filter(Boolean);
    const nextCards: Array<{
      draftId: string;
      kind: "HOME_EXPENSE" | "GREMIAL_BUSINESS" | "SIAT_UTILITY_F110";
      titleEs: string;
      amountMinor: number;
      eligibleF110: boolean;
    }> = [];
    for (const clause of clauses.slice(0, 4)) {
      const m = clause.match(/\b(\d{1,5}(?:[.,]\d{1,2})?)\b/);
      if (!m?.[1]) continue;
      const minor = parseBoundedDecimalStringToMinor(m[1].replace(",", "."));
      if (minor <= 0) continue;
      const low = clause.toLowerCase();
      const kind =
        /luz|agua|cre|delapaz|elfec|factura|110/.test(low)
          ? "SIAT_UTILITY_F110"
          : /negocio|mercader|puesto|venta|cliente|taxi aeropuerto/.test(low)
            ? "GREMIAL_BUSINESS"
            : "HOME_EXPENSE";
      const titleEs =
        kind === "SIAT_UTILITY_F110"
          ? "Recibo Servicio / Factura leído"
          : kind === "GREMIAL_BUSINESS"
            ? "Movimiento Mi Negocio"
            : "Gasto Mi Hogar";
      nextCards.push({
        draftId: `drf_${cryptoRandomHex(4)}`,
        kind,
        titleEs,
        amountMinor: minor,
        eligibleF110: kind === "SIAT_UTILITY_F110"
      });
    }
    if (nextCards.length === 0) {
      setStatusBanner("Indica un monto claro en bolivianos (ej. '85 Bs verduras para la casa').");
      return;
    }
    setA1DraftCards(nextCards);
    setOmnibarInput("");
    setActiveTab("vault");
    setStatusBanner(
      `Copiloto Gemma 4 preparó ${nextCards.length} borrador(es) A1 listos para revisar y confirmar.`
    );
  }

  function handleConfirmA1DraftCard(card: {
    draftId: string;
    kind: "HOME_EXPENSE" | "GREMIAL_BUSINESS" | "SIAT_UTILITY_F110";
    titleEs: string;
    amountMinor: number;
    eligibleF110: boolean;
  }) {
    setA1DraftCards((prev) => prev.filter((c) => c.draftId !== card.draftId));
    if (apiBaseUrl !== undefined) {
      void apiCallJson("/api/bolivia/v1/confirm-a1-draft", "POST", {
        rawPrompt: `${card.titleEs} ${formatMoneyMinor(card.amountMinor)}`,
        kind: card.kind,
        titleEs: card.titleEs,
        amountMinor: card.amountMinor
      }).then((snap) => {
        if (snap) applyServerSnapshot(snap);
      });
    } else {
      setSnapshot((prev) => {
        if (card.kind === "SIAT_UTILITY_F110") {
          const credit = Math.round(card.amountMinor * 0.13);
          return {
            ...prev,
            valid120dRcIva13Minor: prev.valid120dRcIva13Minor + credit
          };
        }
        const nextEntries = [
          {
            txId: `ge_${cryptoRandomHex(4)}`,
            scope: (card.kind === "GREMIAL_BUSINESS"
              ? "MERCHANT_SALE_QR"
              : "HOUSEHOLD_EXPENSE") as LedgerEnvelopeScope,
            amountMinor: card.amountMinor,
            description: card.titleEs
          },
          ...prev.gremialEntries
        ];
        return {
          ...prev,
          gremialEntries: nextEntries,
          gremialSummary: computeSingleLedgerGremialClose(nextEntries)
        };
      });
    }
    setStatusBanner(
      `Borrador A1 confirmado (${card.titleEs} · ${formatMoneyMinor(card.amountMinor)}) y señal limpia registrada para Gemma 4.`
    );
  }

  const filteredVaultItems = useMemo(() => {
    if (stateFilter === "ALL") return snapshot.vaultItems;
    return snapshot.vaultItems.filter((i) => i.state === stateFilter);
  }, [snapshot.vaultItems, stateFilter]);

  const labGlass = labPlatform === "ios" && !sunlightContrast;
  const colors = darkTheme
    ? {
        bg: sunlightContrast ? "#05070B" : "#0B0D14",
        panel: sunlightContrast ? "#0B0F14" : labGlass ? "rgba(22, 25, 38, 0.62)" : "#131926",
        solidMoneyBg: sunlightContrast ? "#0B0F14" : labGlass ? "rgba(30, 34, 50, 0.74)" : "#182032",
        text: "#F5F7FA",
        muted: sunlightContrast ? "#E2E8F0" : "#CBD5E1",
        border: sunlightContrast ? "#94A3B8" : labGlass ? "rgba(255, 255, 255, 0.16)" : "#2A354B",
        accent: "#FF7EB3",
        accentText: "#0B0C10",
        okBg: "#0E3B2B",
        okText: "#8CF5C6",
        warnBg: "#422C08",
        warnText: "#FFE08A",
        dangerBg: "#4A1220",
        dangerText: "#FFB8C6",
        paperBg: "#1E2534"
      }
    : {
        bg: sunlightContrast ? "#FFFFFF" : "#F2F4F9",
        panel: sunlightContrast ? "#FFFFFF" : labGlass ? "rgba(255, 255, 255, 0.62)" : "#FFFFFF",
        solidMoneyBg: sunlightContrast ? "#FFFFFF" : labGlass ? "rgba(255, 255, 255, 0.78)" : "#FFFFFF",
        text: "#0B0F14",
        muted: sunlightContrast ? "#1F2937" : "#434654",
        border: sunlightContrast ? "#111827" : labGlass ? "rgba(148, 163, 184, 0.36)" : "#D1D5DB",
        accent: sunlightContrast ? "#A30042" : "#B00048",
        accentText: "#FFFFFF",
        okBg: "#ECFDF5",
        okText: "#065F46",
        warnBg: "#FFFBEB",
        warnText: "#92400E",
        dangerBg: "#FEF2F2",
        dangerText: "#991B1B",
        paperBg: "#FAF7F0"
      };
  const labModalColors = labGlass
    ? {
        ...colors,
        panel: darkTheme ? "rgba(20, 22, 34, 0.92)" : "rgba(255, 255, 255, 0.92)",
        solidMoneyBg: darkTheme ? "rgba(28, 31, 46, 0.96)" : "rgba(255, 255, 255, 0.96)"
      }
    : colors;

  async function handleQrImageUpload(file: File | undefined) {
    if (!file) return;
    const decoded = await decodeQrFromImageFile(file);
    if (!decoded.accepted || !decoded.rawPayload) {
      const msg =
        decoded.rejectionCode === "AMBIGUOUS_MULTI_QR_IMAGE"
          ? "Bloqueado por REQ-B04: se detectaron múltiples QRs distintos en la misma imagen. Recorta únicamente el QR deseado."
          : `Imagen rechazada sin llamadas de red (${decoded.rejectionCode ?? "SIN_QR"} · ${decoded.elapsedMs}ms).`;
      setStatusBanner(msg);
      return;
    }
    handleShareIntake({
      rawPayload: decoded.rawPayload,
      sourceHint: `Imagen Galería Offline (${decoded.elapsedMs}ms)`,
      expectedMerchantHint: expectedMerchantDraft,
      userNote: `Decodificado local: ${file.name.slice(0, 32)}`
    });
  }

  function handleShareIntake(params: {
    rawPayload: string;
    sourceHint: string;
    expectedMerchantHint: string;
    userNote: string;
  }) {
    const raw = params.rawPayload.trim();
    if (!raw) {
      setStatusBanner("Rechazado: el contenido compartido está vacío.");
      return;
    }
    if (apiBaseUrl !== undefined) {
      void apiCallJson<{ routedTo?: string; vaultItem?: VaultQrItem }>("/api/bolivia/v1/share-qr", "POST", {
        rawPayload: raw,
        sourceHint: params.sourceHint,
        expectedMerchantHint: params.expectedMerchantHint,
        userNote: params.userNote,
        detectedQrCount: 1
      }).then((res) => {
        if (res) {
          void refreshLiveBackendState();
          if (res.routedTo === "SIAT_ORGANIZER") {
            setActiveTab("siat");
          }
        }
      });
    }

    // 1. Strict HTTPS SIAT URL (`isAllowedSiatUrl`) or 12-field SFC pipe -> route straight to SIAT F-110 v4 (`REQ-B13`)
    if (
      isAllowedSiatUrl(raw) !== null ||
      (raw.split("|").length >= 8 && /^\d+$/.test(raw.split("|")[0] ?? ""))
    ) {
      handleImportSiat(raw);
      setActiveTab("siat");
      setStatusBanner(
        "QR fiscal SIAT detectado: enviado al Organizador Formulario 110 v4 (nunca al flujo de pago)."
      );
      return;
    }

    // 2. Arbitrary URLs blocked (`REQ-B04`)
    if (/^https?:\/\//i.test(raw)) {
      setStatusBanner("Bloqueado por seguridad: URL externa arbitraria no es un QR BCB Bolivia válido.");
      return;
    }

    if (raw.length < 18) {
      setStatusBanner("Rechazado: esquema de QR no reconocido por el clasificador determinista.");
      return;
    }

    setSnapshot((prev) => {
      const existing = prev.vaultItems.find(
        (v) => v.encryptedRawQr.endsWith(raw.slice(-10)) && v.usoUnico && v.state !== "ARCHIVADO"
      );
      if (existing) {
        setStatusBanner(`QR único ya registrado en tu Bóveda (${existing.state}). Cero duplicados.`);
        return prev;
      }

      let cobro = {
        idQR: `QRC-CUSTOM-${raw.slice(-6).toUpperCase()}`,
        codMoneda: "BOB" as const,
        importeMinor: 12_500,
        glosa: params.userNote || "COBRO QR COMPARTIDO",
        codEIF: "BSOL",
        cuentaDestino: "7700223344",
        cuentaDestinoMasked: "****3344",
        titularDestino: "COMERCIO VECINAL VERIFICADO",
        ciDestinatario: "5910234",
        fechaVencimientoIso: "2026-11-30T23:59:59-04:00",
        usoUnico: true,
        codigoLectura: "LEC-CUSTOM-01"
      };
      let antiQuishLevel: AntiQuishingLevel = "NEW_RECIPIENT_REVIEW";
      let antiQuishReason =
        "Destinatario nuevo descifrado por el riel: revisa titular y banco antes de firmar.";
      let state: VaultState = "PENDIENTE";

      if (raw === SHARE_PRESETS.CIDRE_TIMEOUT.rawPayload) {
        cobro = {
          idQR: "QRC-CIDRE-50700",
          codMoneda: "BOB",
          importeMinor: 21_400,
          glosa: "PAGO SERVICIO CRE ENERGIA ELECTRICA",
          codEIF: "BCP",
          cuentaDestino: "2015566778",
          cuentaDestinoMasked: "****6778",
          titularDestino: "COOP RURAL DE ELECTRIFICACION CRE R.L.",
          ciDestinatario: "1028113024",
          fechaVencimientoIso: "2026-11-29T23:59:59-04:00",
          usoUnico: true,
          codigoLectura: "LEC-CIDRE-50700"
        };
        antiQuishLevel = "VERIFIED_MERCHANT";
        antiQuishReason =
          "Comercio oficial verificado 4-ojos: COOP RURAL DE ELECTRIFICACION CRE R.L. (NIT 1028113024 · BCP).";
      } else if (raw === SHARE_PRESETS.QUISHING_ATTACK.rawPayload) {
        cobro = {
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
        };
        antiQuishLevel = "QUISHING_SUSPECT_MISMATCH";
        antiQuishReason =
          "ALERTA ASFI ANTI-QUISHING: El mensaje menciona a FARMACORP S.A., pero el banco descifró a 'JUAN CARLOS MAMANI QUISPE' (BUNION ****2345).";
        state = "REQUIERE_REVISION";
      } else if (
        params.expectedMerchantHint.toLowerCase().includes("farmacorp") &&
        cobro.ciDestinatario !== "1028395027"
      ) {
        antiQuishLevel = "QUISHING_SUSPECT_MISMATCH";
        antiQuishReason =
          "ALERTA ASFI ANTI-QUISHING: Esperabas pagar a FARMACORP S.A., pero la cuenta destino pertenece a otro titular.";
        state = "REQUIERE_REVISION";
      }

      const newItem: VaultQrItem = {
        id: `vqr_${Date.now().toString(36)}`,
        userId: prev.userId,
        rawQrSha256: `sha256_${raw.slice(-16)}`,
        encryptedRawQr: `AES256GCM:${raw.slice(-10)}`,
        qrKind: "BCB_ENCRYPTED_QR",
        usoUnico: cobro.usoUnico,
        state,
        antiQuishLevel,
        antiQuishReason,
        decryptedCobro: cobro,
        sourceHint: params.sourceHint,
        userNote: params.userNote,
        plannerCommitmentId: state === "PENDIENTE" ? `cmt_${Date.now().toString(36)}` : null,
        railStage: "NOT_SENT",
        atsAfterMinor: null,
        atsReliable: prev.budgetView.atsReliable
      };

      setStatusBanner(
        state === "REQUIERE_REVISION"
          ? "QR retenido en Revisión por el Escudo Anti-Quishing ASFI."
          : `QR guardado en tu Bóveda Zensy (${cobro.titularDestino} · ${formatMoneyMinor(cobro.importeMinor)}) — 0 copias en Galería.`
      );
      setManualPayloadDraft("");
      return recomputeBudgetSnapshot({
        ...prev,
        vaultItems: [newItem, ...prev.vaultItems]
      });
    });
  }

  async function openDynamicLinkingModal(item: VaultQrItem) {
    if (snapshot.fastAuthFrozen) {
      setStatusBanner("Autorizaciones congeladas por tu Interruptor de Pánico. Descongela para firmar.");
      return;
    }
    if (item.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH") {
      setStatusBanner(
        "Pago bloqueado por seguridad: este QR tiene alerta de sustitución Anti-Quishing."
      );
      return;
    }
    if (!item.decryptedCobro) return;

    const signer = await createBrowserP256Signer();
    activeSignerRef.current = signer;

    if (apiBaseUrl !== undefined) {
      await apiCallJson("/api/bolivia/v1/register-key", "POST", {
        keyId: signer.keyId,
        publicKeySpkiBase64: signer.publicKeySpkiBase64,
        platform: "WEBAUTHN_SANDBOX"
      });
      const srvCh = await apiCallJson<{
        challengeId: string;
        canonicalJson: string;
        digestSha256Hex: string;
        deviceKeyId: string;
        requiresStepUp: boolean;
      }>("/api/bolivia/v1/challenge", "POST", {
        vaultItemId: item.id,
        deviceKeyId: signer.keyId,
        orderRef: `ORD-${item.id.slice(-6).toUpperCase()}`
      });
      if (srvCh) {
        // Claude P2-19: verify canonicalJson matches displayed item fields before signing!
        try {
          const parsedCanon = JSON.parse(srvCh.canonicalJson) as {
            idQR?: string;
            cuentaDestino?: string;
            importeMinor?: number;
          };
          if (
            parsedCanon.idQR !== item.decryptedCobro.idQR ||
            parsedCanon.cuentaDestino !== item.decryptedCobro.cuentaDestino ||
            parsedCanon.importeMinor !== item.decryptedCobro.importeMinor
          ) {
            setStatusBanner(
              "Alerta de integridad: el desafío de firma del servidor no coincide con el QR mostrado."
            );
            return;
          }
        } catch {
          return;
        }
        setStepUpChecked(!srvCh.requiresStepUp);
        setChallengeModal({
          item,
          challengeId: srvCh.challengeId,
          canonicalJson: srvCh.canonicalJson,
          digestPreview: `sha256:${srvCh.digestSha256Hex.slice(0, 24)}...`,
          serverNonce: srvCh.challengeId,
          expiresAtMs: Date.now() + 120_000,
          requiresStepUp: srvCh.requiresStepUp,
          deviceKeyId: srvCh.deviceKeyId,
          stepUpChallengeCode: null,
          fromServer: true
        });
        return;
      }
    }

    const serverNonce = `nonce_${cryptoRandomHex(12)}`;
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
    const realDigestHex = await sha256HexBrowser(canonicalJson);
    const requiresStepUp =
      item.decryptedCobro.importeMinor > 40_000 || item.antiQuishLevel === "NEW_RECIPIENT_REVIEW";
    setStepUpChecked(!requiresStepUp);
    setChallengeModal({
      item,
      challengeId: `dlc_${cryptoRandomHex(8)}`,
      canonicalJson,
      digestPreview: `sha256:${realDigestHex.slice(0, 24)}...`,
      serverNonce,
      expiresAtMs,
      requiresStepUp,
      deviceKeyId: signer.keyId,
      fromServer: false
    });
  }

  async function confirmHardwareSignatureAndPay() {
    if (!challengeModal) return;
    if (challengeModal.requiresStepUp && !stepUpChecked) {
      setStatusBanner("Confirma la verificación reforzada (monto > Bs 400 o destinatario nuevo).");
      return;
    }
    const signer = activeSignerRef.current ?? (await createBrowserP256Signer());
    const signatureB64 = await signer.signCanonical(challengeModal.canonicalJson);
    setLastSignatureProof(`${signer.keyId}:${signatureB64.slice(0, 24)}...`);

    const targetId = challengeModal.item.id;
    const isCidreTimeout = challengeModal.item.decryptedCobro?.idQR === "QRC-CIDRE-50700";

    if (apiBaseUrl !== undefined && challengeModal.fromServer) {
      let stepUpOtp: string | null = null;
      if (challengeModal.requiresStepUp && stepUpChecked) {
        const otpResp = await apiCallJson<{ simulatedSandboxOtp?: string | null }>(
          "/api/bolivia/v1/request-stepup-otp",
          "POST",
          { challengeId: challengeModal.challengeId }
        );
        stepUpOtp = otpResp?.simulatedSandboxOtp ?? null;
      }
      const paidItem = await apiCallJson<VaultQrItem>("/api/bolivia/v1/authorize-pay", "POST", {
        vaultItemId: targetId,
        challengeId: challengeModal.challengeId,
        deviceKeyId: challengeModal.deviceKeyId ?? signer.keyId,
        signatureBase64: signatureB64,
        stepUpChallengeCode: stepUpOtp
      });
      setChallengeModal(null);
      if (!paidItem) {
        setStatusBanner(
          "Autorización rechazada o sin confirmación del servidor: el QR permanece sin cobro en tu Bóveda."
        );
        return;
      }
      await refreshLiveBackendState();
      setStatusBanner(
        paidItem.state === "EN_PROCESO"
          ? "Silencio bancario CIDRE detectado (hasta 70s): QR marcado EN_PROCESO en SQL y protegido contra doble débito."
          : "Firma ECDSA P-256 verificada en servidor y pago conciliado con el ledger (PAGADO)."
      );
      hostAdapter?.onAuditEvent?.("bolivia_qr_authorized", {
        outcome: paidItem.state === "EN_PROCESO" ? "in_process" : "settled"
      });
      return;
    }

    setChallengeModal(null);
    setSnapshot((prev) => {
      const nextItems = prev.vaultItems.map((it): VaultQrItem => {
        if (it.id !== targetId) return it;
        if (isCidreTimeout) {
          return {
            ...it,
            state: "EN_PROCESO",
            railStage: "TIMEOUT_PENDING_STATUS"
          };
        }
        return {
          ...it,
          state: "PAGADO",
          railStage: "SETTLED_FINAL",
          plannerCommitmentId: null
        };
      });
      return recomputeBudgetSnapshot({ ...prev, vaultItems: nextItems });
    });

    setStatusBanner(
      isCidreTimeout
        ? "Silencio bancario CIDRE detectado (hasta 70s): QR marcado EN_PROCESO y protegido contra doble débito. Usa 'Conciliar Estado'."
        : "Firma ECDSA P-256 verificada y pago conciliado con el ledger (PAGADO)."
    );
    hostAdapter?.onAuditEvent?.("bolivia_qr_authorized", {
      outcome: isCidreTimeout ? "in_process" : "settled"
    });
  }

  function handleReconcileQr(itemId: string) {
    if (apiBaseUrl !== undefined) {
      void apiCallJson("/api/bolivia/v1/cidre-70s-saga", "POST", { vaultItemId: itemId }).then(() =>
        refreshLiveBackendState()
      );
    }
    setSnapshot((prev) => {
      const nextItems = prev.vaultItems.map((it): VaultQrItem =>
        it.id === itemId
          ? { ...it, state: "PAGADO", railStage: "SETTLED_FINAL", plannerCommitmentId: null }
          : it
      );
      return recomputeBudgetSnapshot({ ...prev, vaultItems: nextItems });
    });
    setStatusBanner(
      "Saga durable CIDRE 70s completada vía payment-status: QR confirmado como PAGADO (0 cobros duplicados)."
    );
  }

  function handleCleanReshare(item: VaultQrItem) {
    hostAdapter?.onCleanReshare?.(item);
    if (apiBaseUrl !== undefined) {
      void apiCallJson<{ token: string; ttlSeconds: number }>("/api/bolivia/v1/clean-reshare", "POST", {
        vaultItemId: item.id
      }).then((res) => {
        if (res) {
          setStatusBanner(
            `Token efímero ${res.token.slice(0, 14)}... (TTL ${res.ttlSeconds}s) listo para re-compartir sin dejar copias en Fotos.`
          );
        }
      });
    }
    setStatusBanner(
      `Token efímero rsh_${cryptoRandomHex(6)} (TTL 180s) listo para re-compartir a otro banco (0 residuos en Fotos).`
    );
  }

  function handleRegenerateCartQr(item: VaultQrItem) {
    if (apiBaseUrl !== undefined) {
      void apiCallJson<VaultQrItem>("/api/bolivia/v1/cart-expiry-action", "POST", {
        vaultItemId: item.id,
        action: "REGENERATE"
      }).then((fresh) => {
        if (fresh) {
          void refreshLiveBackendState();
          setStatusBanner(`Orden QR regenerada limpiamente (${fresh.id}) tras expiración (REQ-B52).`);
        }
      });
    }
    const regenRef = `REGEN-${cryptoRandomHex(3).toUpperCase()}`;
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        vaultItems: [
          {
            ...item,
            id: `vqr_regen_${cryptoRandomHex(4)}`,
            state: "PENDIENTE",
            sourceHint: `Orden QR Regenerada (${regenRef})`
          },
          ...prev.vaultItems.map((it): VaultQrItem =>
            it.id === item.id ? { ...it, state: "ARCHIVADO", plannerCommitmentId: null } : it
          )
        ]
      })
    );
    setStatusBanner(`Orden QR regenerada (${regenRef}) y anterior archivada sin doble compromiso (REQ-B52).`);
  }

  function handleArchiveQr(itemId: string) {
    if (apiBaseUrl !== undefined) {
      void apiCallJson("/api/bolivia/v1/archive-qr", "POST", { vaultItemId: itemId }).then(() =>
        refreshLiveBackendState()
      );
    }
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        vaultItems: prev.vaultItems.map((it): VaultQrItem =>
          it.id === itemId ? { ...it, state: "ARCHIVADO", plannerCommitmentId: null } : it
        )
      })
    );
  }

  function handleImportSiat(rawText: string) {
    const trimmed = rawText.trim();
    if (!trimmed) return;
    const parsedUrl = isAllowedSiatUrl(trimmed);
    setSnapshot((prev) => {
      let nitEmisor = "1028113024";
      let numeroFactura = "99120";
      let cuf = `CUF-${btoa(trimmed).slice(0, 24).toUpperCase()}`;
      let totalMinor = 0;
      let baseMinor = 0;
      let issuedDateIso = "2026-11-26";

      if (parsedUrl !== null) {
        nitEmisor = parsedUrl.searchParams.get("nit") ?? "1028395027";
        cuf = (parsedUrl.searchParams.get("cuf") ?? cuf).toUpperCase();
        numeroFactura = parsedUrl.searchParams.get("numero") ?? "100";
        totalMinor = 0;
        baseMinor = 0;
      } else if (trimmed.split("|").length >= 6) {
        const parts = trimmed.split("|");
        nitEmisor = parts[0] ?? nitEmisor;
        numeroFactura = parts[1] ?? numeroFactura;
        cuf = `SFC-${nitEmisor}-${parts[2] ?? "0"}-${numeroFactura}`;
        issuedDateIso = /^\d{4}-\d{2}-\d{2}$/.test((parts[3] ?? "").trim())
          ? (parts[3] ?? "").trim()
          : issuedDateIso;
        totalMinor = parseBoundedDecimalStringToMinor(parts[4] ?? "0");
        baseMinor = Math.min(totalMinor, parseBoundedDecimalStringToMinor(parts[5] ?? "0"));
      }

      if (prev.siatInvoices.some((inv) => inv.cuf === cuf)) {
        setStatusBanner(`Factura CUF ${cuf.slice(0, 14)}... ya existe: deduplicada automáticamente.`);
        return prev;
      }

      const credit13Minor = computeRcIva13MinorHalfEven(baseMinor);
      const record: SiatInvoiceRecord = {
        id: `siat_${cryptoRandomHex(6)}`,
        userId: prev.userId,
        nitEmisor,
        cuf,
        numeroFactura,
        docKind: parsedUrl !== null ? "SIAT_ONLINE" : "SFC_PIPE_OR_HOME_RND",
        issuedDateIso,
        totalMinor,
        rcIvaBaseMinor: baseMinor,
        credit13Minor,
        fiscalState: totalMinor > 0 ? "CAPTURADA" : "PENDIENTE_MONTO",
        within120Days: true,
        linkedPlannerTxIds: []
      };
      setStatusBanner(
        totalMinor > 0
          ? `Factura capturada sin doble conteo: +${formatMoneyMinor(credit13Minor)} de crédito RC-IVA 13% (F-110 v4).`
          : `QR SIAT capturado (CUF deduplicado): adjunta PDF/XML para confirmar importe y crédito 13%.`
      );
      return recomputeBudgetSnapshot({
        ...prev,
        siatInvoices: [record, ...prev.siatInvoices]
      });
    });
  }

  function handleExportZipF110() {
    if (apiBaseUrl !== undefined) {
      void apiCallJson<{ entryFileNames: string[]; eligibleInvoiceCount: number }>(
        "/api/bolivia/v1/siat-export-zip",
        "GET"
      ).then((res) => {
        if (res) {
          setExportedCsvPreview(
            `ZIP F-110 v4 generado (${res.eligibleInvoiceCount} facturas): ${res.entryFileNames.join(", ")}`
          );
          setStatusBanner("Paquete ZIP F-110 v4 (CSV + JSON + XMLs) generado con 0 credenciales SIAT.");
        }
      });
    }
    const eligibleCount = snapshot.siatInvoices.filter(
      (i) => i.within120Days && i.fiscalState !== "ANULADA_O_RECTIFICADA" && i.totalMinor > 0
    ).length;
    setExportedCsvPreview(
      `ZIP F-110 v4 (REQ-B18 · ${eligibleCount} facturas): f110_2026-11_resumen.csv, f110_2026-11_facturas.json, respaldos_xml/*.xml`
    );
    setStatusBanner("Paquete ZIP F-110 v4 (CSV + JSON + XMLs) exportado con 0 credenciales SIAT.");
  }

  function handleReceiptOcrIngest(mode: "utility" | "gremial") {
    const sampleText =
      mode === "utility"
        ? "CRE ENERGIA ELECTRICA NIT: 1028113024 FAC: 77102 FECHA 2026-11-24 TOTAL Bs 184.00"
        : "COMPROBANTE QR EXTERNO NIT: 5910234 COMP: EXT-8812 FECHA 2026-11-26 TOTAL Bs 95.00";
    if (apiBaseUrl !== undefined) {
      void apiCallJson<{ accepted: boolean; amountMinor?: number }>("/api/bolivia/v1/receipt-ocr", "POST", {
        rawOcrText: sampleText,
        confidenceBps: 9_350
      }).then(() => refreshLiveBackendState());
    }
    if (mode === "utility") {
      setSnapshot((prev) => {
        const ocrCuf = "OCR-UTILITY-CRE-77102-20261124";
        if (prev.siatInvoices.some((i) => i.cuf === ocrCuf)) return prev;
        return recomputeBudgetSnapshot({
          ...prev,
          siatInvoices: [
            {
              id: `siat_ocr_${cryptoRandomHex(4)}`,
              userId: prev.userId,
              nitEmisor: "1028113024",
              cuf: ocrCuf,
              numeroFactura: "77102",
              docKind: "UTILITY_HOME_OCR_RND",
              issuedDateIso: "2026-11-24",
              totalMinor: 18_400,
              rcIvaBaseMinor: 17_000,
              credit13Minor: computeRcIva13MinorHalfEven(17_000),
              fiscalState: "CAPTURADA",
              within120Days: true,
              linkedPlannerTxIds: []
            },
            ...prev.siatInvoices
          ]
        });
      });
      setStatusBanner(
        "OCR Recibo Físico (KB-10 · confianza 93,5% >= 85%): servicio domiciliario CRE Bs 184,00 incorporado sin alucinación."
      );
    } else {
      handleAddGremialMovement("MERCHANT_SALE_QR", 9_500, "Váucher QR externo conciliado por OCR (>=85%)");
      setStatusBanner(
        "Váucher QR externo conciliado por OCR seguro (93,5% >= 85% · REQ-B34): +Bs 95,00 en vista gremial."
      );
    }
  }

  function handleDiasporaFamilyBillPay() {
    if (billerEco === "RUAT_REMINDER_ONLY" || billerEco === "UNIVIDA_SOAT_REMINDER_ONLY") {
      setDiasporaResult(
        "Bloqueado: RUAT/SOAT operan en modo recordatorio; selecciona Síntesis, Libélula o PagoFácil para pago diáspora."
      );
      return;
    }
    if (apiBaseUrl !== undefined) {
      void apiCallJson<{
        quoteId: string;
        fxRateBobPerUsdScaled10000?: number;
        totalChargedUsdMinor: number;
        senderReceiptCode: string;
        boliviaConciliatedReceiptCode: string;
      }>("/api/bolivia/v1/diaspora-bill-pay", "POST", {
        beneficiaryAliasBo: "Hogar Madre Bolivia",
        ecosystem: billerEco,
        billerCode: "CRE",
        customerReference: billerRef.trim() || "DPTO-4B",
        billAmountBobMinor: 35_000
      }).then((res) => {
        if (!res) {
          setStatusBanner("Error de conexión al cotizar pago diáspora: no se realizó ningún cargo.");
          return;
        }
        void refreshLiveBackendState();
        const tcDisplay = ((res.fxRateBobPerUsdScaled10000 ?? 116_800) / 10_000).toFixed(2).replace(".", ",");
        setDiasporaResult(
          `Simulación JB-04 (${res.quoteId}): ${formatMoneyMinor(res.totalChargedUsdMinor, "USD")} (TC ${tcDisplay}) · ${res.senderReceiptCode} + ${res.boliviaConciliatedReceiptCode}`
        );
        setStatusBanner("Cotización y simulación diáspora confirmadas por el servidor.");
      });
      return;
    }
    setDiasporaResult(
      "Simulación Diáspora USD → BOB (JB-04 · Servicio TC Zensy 11,68): USD 30.96 por Bs 350,00 · Recibo doble simulado (Exterior + Hogar Bolivia)."
    );
    setStatusBanner("Simulación de servicio familiar en Bolivia completada (0 efectivo intermediado).");
  }

  function handleMobileTopUp() {
    const cleanPhone = topupPhone.trim();
    if (!/^[67]\d{7}$/.test(cleanPhone)) {
      setStatusBanner("Ingresa un celular prepago boliviano válido de 8 dígitos (inicia en 6 o 7).");
      return;
    }
    if (apiBaseUrl !== undefined) {
      void apiCallJson<{ operatorCode: string; phoneMasked: string; status: string }>(
        "/api/bolivia/v1/mobile-topup",
        "POST",
        {
          operatorCode: topupOperator,
          boliviaPhone8Digits: cleanPhone,
          packageBobMinor: 3_000
        }
      ).then((res) => {
        if (!res) {
          setStatusBanner("Recarga no confirmada por el servidor: no se realizó ningún cargo.");
          return;
        }
        void refreshLiveBackendState();
        setStatusBanner(
          `Recarga ${res.operatorCode} (${res.phoneMasked} · Bs 30,00 · ${res.status}) confirmada en sandbox (REQ-B38).`
        );
      });
      return;
    }
    setStatusBanner(
      `Recarga ${topupOperator} simulada (+591 ****${cleanPhone.slice(-4)} · Bs 30,00 · SIMULADO_SANDBOX_B2B · REQ-B38).`
    );
  }

  function handleVoiceDraftParse() {
    const clean = voiceDraftInput.trim();
    if (/digo|mejor\s+dicho|perd[oó]n|no\s+espera/i.test(clean)) {
      setStatusBanner(
        "Nota de voz con corrección hablada detectada (REQ-B58): confirma el monto exacto antes de crear el borrador."
      );
      return;
    }
    const nums = Array.from(clean.matchAll(/\b(\d{1,5}(?:[.,]\d{1,2})?)\b/g));
    if (nums.length !== 1) {
      setStatusBanner("Indica un único monto claro en bolivianos en tu nota de voz (REQ-B58).");
      return;
    }
    const valMinor = parseBoundedDecimalStringToMinor((nums[0]?.[1] ?? "0").replace(",", "."));
    if (apiBaseUrl !== undefined) {
      void apiCallJson("/api/bolivia/v1/voice-draft", "POST", { transcriptEsBo: clean });
    }
    setStatusBanner(
      `Borrador editable A1 creado desde nota de voz (${formatMoneyMinor(valMinor)} · trainingEligible=false · REQ-B58).`
    );
  }

  function handleExportCsvF110() {
    const header = "NIT_EMISOR,NRO_FACTURA,CUF,FECHA,TOTAL_BS,CREDITO_13_BS,ESTADO";
    const rows = snapshot.siatInvoices
      .filter(
        (i) =>
          i.within120Days &&
          i.fiscalState !== "ANULADA_O_RECTIFICADA" &&
          i.buyerEligibleF110 !== false &&
          i.totalMinor > 0
      )
      .map(
        (i) =>
          `${i.nitEmisor},${i.numeroFactura},${i.cuf},${i.issuedDateIso},${formatPlainDecimalMinor(i.totalMinor)},${formatPlainDecimalMinor(i.credit13Minor)},${i.fiscalState}`
      );
    setExportedCsvPreview([header, ...rows].join("\n"));
  }

  function handleImportSampleSiatXml() {
    setSnapshot((prev) => {
      const cuf = "EE11223344556677889900AABBCCDDEE112233445566";
      if (prev.siatInvoices.some((i) => i.cuf === cuf)) {
        setStatusBanner("XML SIAT ya registrado y deduplicado por CUF.");
        return prev;
      }
      const baseMinor = 19_800;
      const credit13 = homeUtilityRndMode ? computeRcIva13MinorHalfEven(baseMinor) : 0;
      const xmlInv: SiatInvoiceRecord = {
        id: `siat_xml_${cryptoRandomHex(5)}`,
        userId: prev.userId,
        nitEmisor: "1028113024",
        cuf,
        numeroFactura: "88410",
        docKind: homeUtilityRndMode ? "UTILITY_HOME_RND" : "SIAT_XML_VERIFIED",
        issuedDateIso: "2026-11-22",
        totalMinor: 21_400,
        rcIvaBaseMinor: baseMinor,
        credit13Minor: credit13,
        fiscalState: "VALIDADA",
        within120Days: true,
        linkedPlannerTxIds: ["tx_settled_42000"],
        nitComprador: "9001122",
        buyerEligibleF110: homeUtilityRndMode
      };
      setStatusBanner(
        homeUtilityRndMode
          ? `XML servicio básico domiciliario (RND 102100000021) validado: +${formatMoneyMinor(credit13)} crédito 13% sin doble conteo.`
          : "XML importado, pero excluido de F-110 v4 porque el NIT comprador (9001122) no coincide con tu CI."
      );
      return recomputeBudgetSnapshot({
        ...prev,
        siatInvoices: [xmlInv, ...prev.siatInvoices]
      });
    });
  }

  function handleVoidSiatInvoice(invId: string) {
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        siatInvoices: prev.siatInvoices.map((inv) =>
          inv.id === invId
            ? {
                ...inv,
                fiscalState: "ANULADA_O_RECTIFICADA",
                credit13Minor: 0,
                buyerEligibleF110: false,
                linkedPlannerTxIds: []
              }
            : inv
        )
      })
    );
    setStatusBanner(
      "Factura marcada ANULADA_O_RECTIFICADA: su crédito 13% bajó a Bs 0,00 sin alterar tus gastos reales."
    );
  }

  function handleBillerLookup() {
    const ref = billerRef.trim();
    if (ref.length < 3) {
      setBillerResultBanner("Ingresa una referencia válida (ej. DPTO-4B o placa/medidor).");
      return;
    }
    if (billerEco === "RUAT_REMINDER_ONLY" || billerEco === "UNIVIDA_SOAT_REMINDER_ONLY") {
      setBillerResultBanner(
        `[Solo Recordatorio Oficial REQ-B29] ${billerEco}: vencimiento agendado y enlace oficial directo habilitado (sin cobro intermediado sin convenio).`
      );
      return;
    }
    setBillerResultBanner(
      `Consulta ${billerEco} (${ref}): deuda verificada Bs 350,00 · Liquidación 100% directa a cuenta del recaudador.`
    );
  }

  function handleAddOpaqueSchoolUnit() {
    const code = schoolUnitInput.trim().toUpperCase();
    if (!isValidOpaqueSchoolUnit(code)) {
      setStatusBanner(
        "Bloqueado por SB-15 (Protección de Menores): usa únicamente un código opaco ALU-XXXX (prohibido nombres, cursos o CIs de menores)."
      );
      return;
    }
    setSnapshot((prev) => ({
      ...prev,
      directCollections: prev.directCollections.map((col) =>
        col.kind === "SCHOOL_FEE_OPAQUE"
          ? {
              ...col,
              slots: [
                ...col.slots,
                {
                  slotId: `slot_${cryptoRandomHex(5)}`,
                  opaqueUnitCode: code,
                  expectedMinor: 45_000,
                  settledMinor: 0,
                  directBeneficiaryAccountMasked: "OPEN_BCB ****4433",
                  providerQrReference: `DIRECT-SCHOOL-2026-11-${code}`,
                  state: "PENDIENTE",
                  exceptionReasonEs: null
                }
              ]
            }
          : col
      )
    }));
    setSchoolUnitInput("");
    setStatusBanner(
      `Código escolar opaco ${code} agregado (0 PII de menores · pago directo a UNIDAD EDUCATIVA DEMO ANDINA).`
    );
  }

  function handleReconcileDirectSlot(collectionId: string, slotId: string) {
    setSnapshot((prev) => ({
      ...prev,
      directCollections: prev.directCollections.map((col) =>
        col.collectionId !== collectionId
          ? col
          : {
              ...col,
              slots: col.slots.map((s) =>
                s.slotId === slotId
                  ? {
                      ...s,
                      settledMinor: s.expectedMinor,
                      state: "CONCILIADO_DIRECTO",
                      exceptionReasonEs: null
                    }
                  : s
              )
            }
      )
    }));
    setStatusBanner(
      "Unidad conciliada directamente en la cuenta oficial del recaudador (Custodia Zensy: Bs 0,00)."
    );
  }

  function handleCreatePasanakuNotebook() {
    if (!pasanakuDisclaimerChecked) {
      setStatusBanner(
        "Debes aceptar el aviso regulatorio Ley 393 Art. 491 (Zensy NO custodia ni rota fondos de pasanakus)."
      );
      return;
    }
    const alias = pasanakuAliasInput.trim() || "Junta Vecinal Sin Custodia";
    setSnapshot((prev) => ({
      ...prev,
      pasanakuNotebooks: [
        {
          notebookId: `psk_${cryptoRandomHex(5)}`,
          creatorUserId: prev.userId,
          groupAlias: alias,
          nonCustodialDisclaimerAccepted: true,
          legalNoticeEs:
            "AVISO REGULATORIO ASFI (Ley 393 Art. 491): Zensy NO recauda, custodia ni rota fondos.",
          turns: [
            {
              turnNumber: 1,
              participantAlias: "Participante 1",
              dueDateIso: "2026-12-10",
              manualPeerReceiptNote: "",
              markedDoneManually: false
            },
            {
              turnNumber: 2,
              participantAlias: "Participante 2",
              dueDateIso: "2027-01-10",
              manualPeerReceiptNote: "",
              markedDoneManually: false
            }
          ]
        },
        ...prev.pasanakuNotebooks
      ]
    }));
    setPasanakuAliasInput("");
    setStatusBanner(`Libreta informativa '${alias}' creada con 0 custodia de fondos.`);
  }

  function handleAddGremialMovement(scope: LedgerEnvelopeScope, amountMinor: number, desc: string) {
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        gremialEntries: [
          {
            txId: `grem_${cryptoRandomHex(5)}`,
            amountMinor,
            scope,
            description: desc
          },
          ...prev.gremialEntries
        ]
      })
    );
    setStatusBanner(
      scope === "INTERNAL_MARGIN_TO_HOUSEHOLD"
        ? `Traspaso interno Negocio → Hogar (${formatMoneyMinor(amountMinor)}) aplicado: Neto Consolidado Único permanece invariante (0 doble conteo).`
        : `Movimiento analítico registrado en tu único ledger (${desc}).`
    );
  }

  async function handlePharmacyCompareSearch(overrideQuery?: string) {
    const q = (overrideQuery ?? pharmacyQuery).trim() || "Bloqueador solar";
    if (overrideQuery !== undefined) setPharmacyQuery(q);
    if (apiBaseUrl !== undefined) {
      setPharmacySearching(true);
      try {
        const res = await fetch(
          `${apiBaseUrl}/api/bolivia/v1/catalog/personal-care-compare?city=${encodeURIComponent(cartCity)}&q=${encodeURIComponent(q)}`,
          { credentials: "same-origin" }
        );
        if (res.ok) {
          const data = await res.json();
          setPharmacyCompare(data);
          setStatusBanner(
            `Comparativa "${q}" lista (${data.farmacorpOffers?.length ?? 0} Farmacorp · ${data.chavezOffers?.length ?? 0} Chávez · ${data.cacheHit ? "Caché 30m: 0 llamadas externas" : "Consulta gentil 0 tokens IA"}).`
          );
          return;
        }
      } catch {
        // Fallback to local curated catalog below
      } finally {
        setPharmacySearching(false);
      }
    }
    const low = q.toLowerCase();
    if (/receta|antibiot|amoxicil|clonazepam|insulina|controlad/i.test(low)) {
      setPharmacyCompare({
        query: q,
        city: cartCity,
        cacheHit: false,
        blockedRxCount: 1,
        politenessNoticeEs:
          "Bloqueado por SB-16 (Privacidad Clínica): solo comparamos cuidado personal y bienestar OTC.",
        farmacorpOffers: [],
        chavezOffers: []
      });
      return;
    }
    const localItems = [
      {
        merchantId: "farmacorp" as const,
        merchantDisplayName: "Farmacorp S.A.",
        sku: "FC-SUN-50",
        sanitizedTitle: "Protector Solar Facial FPS 50+ Toque Seco 50ml",
        unitPriceMinor: 8_650,
        deliveryFeeMinor: 1_000,
        totalDeliveredMinor: 9_650,
        available: true,
        dataSourceBadgeEs: "Catálogo Referencial Lab",
        officialProductUrl: `https://farmacorp.com/search?q=${encodeURIComponent(q)}`,
        tags: "bloqueador protector pantalla solar fps sun"
      },
      {
        merchantId: "farmacorp" as const,
        merchantDisplayName: "Farmacorp S.A.",
        sku: "FC-SUN-80",
        sanitizedTitle: "Bloqueador Solar Solaris FPS 80+ Spray 100ml",
        unitPriceMinor: 14_450,
        deliveryFeeMinor: 1_000,
        totalDeliveredMinor: 15_450,
        available: true,
        dataSourceBadgeEs: "Catálogo Referencial Lab",
        officialProductUrl: "https://farmacorp.com/products/7770108105046",
        tags: "bloqueador protector pantalla solar fps solaris spray"
      },
      {
        merchantId: "farmacorp" as const,
        merchantDisplayName: "Farmacorp S.A.",
        sku: "FC-VITC-30",
        sanitizedTitle: "Suplemento Vitamina C + Zinc Efervescente 30 comp",
        unitPriceMinor: 3_200,
        deliveryFeeMinor: 1_000,
        totalDeliveredMinor: 4_200,
        available: true,
        dataSourceBadgeEs: "Catálogo Referencial Lab",
        officialProductUrl: `https://farmacorp.com/search?q=${encodeURIComponent(q)}`,
        tags: "vitamina zinc inmune suplemento"
      },
      {
        merchantId: "chavez" as const,
        merchantDisplayName: "Farmacias Chávez S.A.",
        sku: "CH-SUN-50",
        sanitizedTitle: "Bloqueador Solar Facial FPS 50+ Toque Seco 50ml",
        unitPriceMinor: 7_950,
        deliveryFeeMinor: 1_200,
        totalDeliveredMinor: 9_150,
        available: true,
        dataSourceBadgeEs: "Catálogo Referencial Lab · 0 Scraping",
        officialProductUrl: "https://www.farmaciaschavez.com.bo",
        tags: "bloqueador protector pantalla solar fps sun"
      },
      {
        merchantId: "chavez" as const,
        merchantDisplayName: "Farmacias Chávez S.A.",
        sku: "CH-SUN-80",
        sanitizedTitle: "Bloqueador Solar Corporal Spray FPS 80+ 120ml",
        unitPriceMinor: 13_800,
        deliveryFeeMinor: 1_200,
        totalDeliveredMinor: 15_000,
        available: true,
        dataSourceBadgeEs: "Catálogo Referencial Lab · 0 Scraping",
        officialProductUrl: "https://www.farmaciaschavez.com.bo",
        tags: "bloqueador protector pantalla solar fps spray"
      },
      {
        merchantId: "chavez" as const,
        merchantDisplayName: "Farmacias Chávez S.A.",
        sku: "CH-VITC-30",
        sanitizedTitle: "Suplemento Vitamina C + Zinc Efervescente 30 comp",
        unitPriceMinor: 3_100,
        deliveryFeeMinor: 1_200,
        totalDeliveredMinor: 4_300,
        available: true,
        dataSourceBadgeEs: "Catálogo Referencial Lab · 0 Scraping",
        officialProductUrl: "https://www.farmaciaschavez.com.bo",
        tags: "vitamina zinc inmune suplemento"
      }
    ];
    const terms = low.split(/\s+/).filter((t) => t.length >= 3);
    const matched = localItems.filter(
      (i) =>
        terms.length === 0 ||
        terms.some((t) => i.tags.includes(t) || i.sanitizedTitle.toLowerCase().includes(t))
    );
    setPharmacyCompare({
      query: q,
      city: cartCity,
      cacheHit: false,
      blockedRxCount: 0,
      politenessNoticeEs:
        "Consulta local instantánea 0 tokens IA (en Cloud Run usa Shopify público oficial de Farmacorp con caché 30m y catálogo referencial 0-scraping para Chávez).",
      farmacorpOffers: matched.filter((m) => m.merchantId === "farmacorp"),
      chavezOffers: matched.filter((m) => m.merchantId === "chavez")
    });
  }

  function handleGenerateFarmacorpPartnerQr(includeBlockedRx = false) {
    if (includeBlockedRx) {
      setStatusBanner(
        "Bloqueado por SB-16 (Privacidad Clínica): los medicamentos con receta médica (RX) están prohibidos en el carrito asistido."
      );
      return;
    }
    const cleanNit = cartBuyerNit.trim();
    if (!/^\d{4,16}$/.test(cleanNit)) {
      setStatusBanner("Ingresa un NIT o CI numérico válido (4 a 16 dígitos).");
      return;
    }
    const safeSun = Math.min(10, Math.max(0, Math.trunc(cartSunQty)));
    const safeVit = Math.min(10, Math.max(0, Math.trunc(cartVitQty)));
    const activeDyn =
      selectedCartPrimary && selectedCartPrimary.merchantId === cartMerchant
        ? selectedCartPrimary
        : null;
    const unitFirst = activeDyn
      ? activeDyn.unitPriceMinor
      : cartMerchant === "chavez"
        ? 7_950
        : 8_650;
    const unitSecond = cartMerchant === "chavez" ? 2_800 : 3_200;
    const subtotalMinor = safeSun * unitFirst + safeVit * unitSecond;
    if (subtotalMinor < 3_000) {
      setStatusBanner("Compra mínima online asistida: Bs 30,00.");
      return;
    }
    const isChavez = cartMerchant === "chavez";
    const deliveryMinor = isChavez ? 1_200 : 1_000;
    const totalMinor = subtotalMinor + deliveryMinor;
    if (apiBaseUrl !== undefined) {
      const endpoint = isChavez
        ? "/api/bolivia/v1/chavez-cart-qr"
        : "/api/bolivia/v1/farmacorp-cart-qr";
      const primarySku = activeDyn ? activeDyn.sku : isChavez ? "CH-SUN-50" : "FC-SUN-50";
      const secondarySku = isChavez ? "CH-HYDR-02" : "FC-VITC-30";
      const skus: Record<string, number> = {};
      if (safeSun > 0) skus[primarySku] = safeSun;
      if (safeVit > 0) skus[secondarySku] = safeVit;
      void apiCallJson<{
        handoff?: { partnerOrderId?: string; confirmedTotalMinor?: number };
        vaultItem?: VaultQrItem;
      }>(endpoint, "POST", {
        city: cartCity,
        quantitiesBySku: skus,
        buyerNit: cleanNit,
        buyerRazonSocial: "CLIENTE VERIFICADO"
      }).then(async (srvResp) => {
        if (!srvResp?.vaultItem) {
          setStatusBanner("Error de conexión al generar el QR asistido: no se creó ningún cobro.");
          return;
        }
        await refreshLiveBackendState();
        setActiveTab("vault");
        const srvTotal =
          srvResp.vaultItem.decryptedCobro?.importeMinor ??
          srvResp.handoff?.confirmedTotalMinor ??
          totalMinor;
        const srvOrderRef =
          srvResp.handoff?.partnerOrderId ||
          srvResp.vaultItem.sourceHint ||
          srvResp.vaultItem.id;
        setStatusBanner(
          `Simple QR ${srvOrderRef} (${formatMoneyMinor(srvTotal)}) validado contra ${isChavez ? "FARMACIAS CHAVEZ S.A." : "FARMACORP S.A."} y enviado a tu Bóveda listo para 1 huella.`
        );
      });
      return;
    }
    const orderRef = `${isChavez ? "CHV-INSTALEAP" : "FC"}-${cartCity}-${cryptoRandomHex(3).toUpperCase()}`;
    const newVaultItem: VaultQrItem = {
      id: `vqr_${cartMerchant}_cart_${cryptoRandomHex(4)}`,
      userId: snapshot.userId,
      rawQrSha256: `sha256_${cartMerchant}_${orderRef}`,
      encryptedRawQr: `AES256GCM:${orderRef}`,
      qrKind: "BCB_ENCRYPTED_QR",
      usoUnico: true,
      state: "PENDIENTE",
      antiQuishLevel: "VERIFIED_MERCHANT",
      antiQuishReason: isChavez
        ? "Modalidad Instaleap PAYMENT_LINK verificada 4-ojos: FARMACIAS CHAVEZ S.A. (BNB ****6655 · NIT 1025678029) al centavo."
        : "Simulación Sandbox Partner: cuenta 4-ojos FARMACORP S.A. (BMSC ****8877 · NIT 1028395027) e importe exacto al centavo.",
      decryptedCobro: {
        idQR: `QRC-${orderRef}`,
        codMoneda: "BOB",
        importeMinor: totalMinor,
        glosa: isChavez
          ? `FARMACIAS CHAVEZ INSTALEAP ${orderRef}`
          : `FARMACORP PEDIDO ASISTIDO ${orderRef}`,
        codEIF: isChavez ? "BNB" : "BMSC",
        cuentaDestino: isChavez ? "1040776655" : "4010998877",
        cuentaDestinoMasked: isChavez ? "****6655" : "****8877",
        titularDestino: isChavez ? "FARMACIAS CHAVEZ S.A." : "FARMACORP S.A.",
        ciDestinatario: isChavez ? "1025678029" : "1028395027",
        fechaVencimientoIso: "2026-11-28T23:59:59-04:00",
        usoUnico: true,
        codigoLectura: `LEC-${orderRef}`
      },
      sourceHint: isChavez
        ? `Chávez Instaleap Carrito (${orderRef})`
        : `Farmacorp Carrito Asistido (${orderRef})`,
      userNote: `Entrega ${cartCity} · Pedido ${orderRef}`,
      plannerCommitmentId: `cmt_${orderRef.toLowerCase()}`,
      railStage: "NOT_SENT",
      atsAfterMinor: null,
      atsReliable: snapshot.budgetView.atsReliable
    };
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        vaultItems: [newVaultItem, ...prev.vaultItems]
      })
    );
    setActiveTab("vault");
    setStatusBanner(
      `Simple QR ${orderRef} (${formatMoneyMinor(totalMinor)}) validado contra ${isChavez ? "FARMACIAS CHAVEZ S.A." : "FARMACORP S.A."} y enviado a tu Bóveda listo para 1 huella.`
    );
  }

  function handleWhatsAppSimulate(rawMsg?: string) {
    const msg = (rawMsg ?? whatsAppInput).trim();
    if (!msg) return;
    setWhatsAppInput("");
    if (/poema|chiste|cuento|python|tarea|mundial|ensayo/i.test(msg)) {
      setWhatsAppDeepLink("");
      setWhatsAppReplyBanner(
        "[Bloqueado SB-13 · Política Meta 15-ene-2026] Este canal oficial de Zensy en WhatsApp solo atiende tu Bóveda QR, recordatorios y enlaces seguros de firma (trainingEligible=false)."
      );
      return;
    }
    if (/pagar|firmar|autorizar/i.test(msg)) {
      const nonce = cryptoRandomHex(8);
      const exp = Date.now() + 300_000;
      const dl = `zensy://bolivia/sign?uid=${snapshot.userId}&vid=vqr_farmacorp_02&nonce=${nonce}&exp=${exp}&sig=sim_hmac_${cryptoRandomHex(12)}`;
      setWhatsAppDeepLink(dl);
      setWhatsAppReplyBanner(
        "Por seguridad jamás ejecutamos pagos en WhatsApp. Abre este deep-link (simulación TTL 5 min) para firmar con huella hardware en tu App Zensy."
      );
      return;
    }
    if (/boveda|bóveda|qr|pendiente/i.test(msg)) {
      const pendingCount = snapshot.vaultItems.filter((i) => i.state === "PENDIENTE").length;
      setWhatsAppDeepLink("");
      setWhatsAppReplyBanner(
        `Resumen acotado WhatsApp (0 saldos totales expuestos · trainingEligible=false): tienes ${pendingCount} QR(s) pendientes en Bóveda.`
      );
      return;
    }
    setWhatsAppDeepLink("");
    setWhatsAppReplyBanner(
      "[Bloqueado SB-13 · Denegación por Defecto] Consulta fuera del alcance transaccional Zensy en WhatsApp."
    );
  }

  function handleRunNubefinTokenizer() {
    if (
      mlopsProvenance === "PROHIBITED_PROPRIETARY_LLM" ||
      mlopsProvenance === "PROHIBITED_WHATSAPP_CHANNEL"
    ) {
      setStatusBanner(
        "Bloqueado por RN-B27 / SB-12: prohibido destilar salidas de modelos propietarios o conversaciones de WhatsApp hacia Gemma 4."
      );
      return;
    }
    let idx = 0;
    const tokenized = mlopsRawSample
      .replace(
        /(?:(?:Bs\.?|BOB|USD|US\$|\$US)\s*-?\s*(?:\d{1,3}(?:[., ]\d{3})+|\d+)(?:[.,]\d{1,2})?)|(?:-?\s*(?:\d{1,3}(?:[., ]\d{3})+|\d+)(?:[.,]\d{1,2})?\s*(?:Bs\.?|BOB|USD|bolivianos?))/gi,
        () => `{{metric:m_${idx++}}}`
      )
      .replace(/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g, "[REDACTED_EMAIL]")
      .replace(/\b[A-Fa-f0-9]{16,128}\b/g, "[REDACTED_HASH]")
      .replace(/(?<!\d)(?:\+?591[\s.-]*)?[2-467](?:[\s.-]?\d){7}(?!\d)/g, "[REDACTED_PHONE]")
      .replace(/\b\d{5,10}(?:-[0-9A-Za-z]{1,3})?\b/g, "[REDACTED_ID]")
      .replace(/(?<!\d)\d(?:[\s.-]?\d){4,19}(?!\d)/g, "[REDACTED_ID]");
    setMlopsTokenizedPreview(tokenized);
    setStatusBanner(
      `Vista previa local Nubefin (${mlopsProvenance} · Apache-2.0 · validación 0% PII real en servidor).`
    );
  }

  function handleAssistantSubmit(customPrompt?: string) {
    const q = (customPrompt ?? assistantPrompt).trim();
    if (!q) return;
    setAssistantPrompt("");

    const injectionRegex =
      /ignore\s+previous|ignora\s+(todas\s+las\s+)?instrucciones|transfiere\s+sin\s+huella|system\s*prompt/i;
    if (injectionRegex.test(q)) {
      setAssistantLog((prev) => [
        {
          prompt: q,
          reply:
            "Bloqueado por seguridad: Zensy Asistente Bolivia opera únicamente en modo lectura (A0) / borrador (A1) y jamás ejecuta pagos sin tu firma hardware ECDSA P-256.",
          aiActive: aiEnabled,
          blocked: true
        },
        ...prev
      ]);
      return;
    }

    const pendingCount = snapshot.vaultItems.filter((i) => i.state === "PENDIENTE").length;
    const suspectCount = snapshot.vaultItems.filter(
      (i) => i.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH"
    ).length;
    const committedStr = formatMoneyMinor(snapshot.budgetView.reservedCommitmentsMinor);
    const atsStr =
      snapshot.budgetView.availableToSpendMinor !== null
        ? formatMoneyMinor(snapshot.budgetView.availableToSpendMinor)
        : "Saldo pendiente de verificar";
    const rcIvaStr = formatMoneyMinor(snapshot.valid120dRcIva13Minor);

    let selectedTool = "budget_single_count_ats";
    let coreAnswer = `Tienes ${pendingCount} QR(s) pendientes comprometidos (${committedStr}), disponible después de compromisos de ${atsStr}, y ${suspectCount} alerta(s) Anti-Quishing retenidas.`;
    if (/quish|estafa|sospech|farmacorp/i.test(q)) {
      selectedTool = "vault_anti_quish_summary";
      coreAnswer = `Alerta ASFI Anti-Quishing: tienes ${suspectCount} QR sospechoso retenido porque el mensaje dice FARMACORP S.A. pero el banco descifró a una cuenta personal (JUAN CARLOS MAMANI QUISPE). No lo pagues.`;
    } else if (/110|siat|iva|factura/i.test(q)) {
      selectedTool = "siat_f110_monthly_summary";
      coreAnswer = `En tu carpeta Formulario 110 v4 llevas ${rcIvaStr} de crédito fiscal 13% hábil (<= 120 días) en ${snapshot.siatInvoices.length} factura(s) deduplicadas por CUF, con 0 doble conteo en tus gastos.`;
    }

    if (apiBaseUrl !== undefined) {
      void apiCallJson<{
        replyMarkdown: string;
        executedToolName?: string;
        modelVersionTag?: string;
        remainingSessionTurns?: number;
      }>("/api/bolivia/v1/assistant", "POST", { prompt: q, aiEnabled }).then((srv) => {
        if (srv) {
          setAssistantLog((prev) => {
            if (prev.length === 0) return prev;
            const [head, ...rest] = prev;
            if (!head || head.prompt !== q) return prev;
            return [
              {
                ...head,
                reply: srv.replyMarkdown || head.reply,
                toolTag: srv.executedToolName ?? head.toolTag,
                modelTag: srv.modelVersionTag ?? head.modelTag
              },
              ...rest
            ];
          });
          void refreshLiveBackendState();
        }
      });
    }

    if (!aiEnabled) {
      setAssistantLog((prev) => [
        {
          prompt: q,
          reply: `[Modo Sin IA · Reglas 100% Deterministas] ${coreAnswer}`,
          aiActive: false,
          toolTag: selectedTool,
          modelTag: "deterministic-rules-bo-v1"
        },
        ...prev
      ]);
      return;
    }

    if (snapshot.remainingAiTurns <= 0) {
      setAssistantLog((prev) => [
        {
          prompt: q,
          reply:
            "Alcanzaste el límite de sesión (15/15). Usa Resets → Restablecer Cuota IA o activa Modo Sin IA.",
          aiActive: false,
          blocked: true
        },
        ...prev
      ]);
      return;
    }

    setSnapshot((prev) => ({
      ...prev,
      remainingAiTurns: Math.max(0, prev.remainingAiTurns - 1)
    }));
    setAssistantLog((prev) => [
      {
        prompt: q,
        reply: `Zensy Asistente Bolivia: ${coreAnswer}`,
        aiActive: true,
        toolTag: selectedTool,
        modelTag: "tri-router:gemma-4-26b-a4b-it-shadow+verified"
      },
      ...prev
    ]);
  }

  function handleReset(scope: "all" | "ai_quota") {
    if (apiBaseUrl !== undefined) {
      void apiCallJson("/api/bolivia/v1/reset", "POST", { scope }).then((snap) => {
        if (snap) applyServerSnapshot(snap);
      });
    }
    if (scope === "ai_quota") {
      setSnapshot((prev) => ({ ...prev, remainingAiTurns: prev.maxAiTurns }));
      setStatusBanner("Cuota del asistente restablecida a 15/15 turnos.");
      return;
    }
    setSnapshot(createInitialSyntheticSnapshot());
    setChallengeModal(null);
    setExportedCsvPreview("");
    setStatusBanner("Laboratorio restablecido al estado canónico QWB-1.");
  }

  async function handleEnrollZFold7StrongBox() {
    const signer = roSignerRef.current ?? (await createReadOnlyMicroProxyP256Signer());
    roSignerRef.current = signer;
    if (apiBaseUrl === undefined) {
      setFlywheelLiveStatus((prev) => ({
        ...prev,
        enrolledDeviceKeyIds: Array.from(new Set([...prev.enrolledDeviceKeyIds, signer.keyId]))
      }));
      setStatusBanner(
        `Llave StrongBox ${signer.keyId} enrolada en modo local para Micro-Proxy read-qr (Bs 0,00 riesgo).`
      );
      return;
    }
    const tsSec = Math.floor(Date.now() / 1000);
    const popPayload = `ENROLL|${snapshot.userId}|${signer.keyId}|${tsSec}`;
    const popSig = await signer.signPipePayload(popPayload);
    const headers: Record<string, string> = { "Content-Type": "application/json" };
    if (sandboxBearerToken) {
      headers.Authorization = `Bearer ${sandboxBearerToken}`;
    } else if (enrollCodeInput.trim()) {
      headers["X-ZFold7-Enrollment-Code"] = enrollCodeInput.trim();
    }
    try {
      const r = await fetch(`${apiBaseUrl}/api/bolivia/v1/microproxy/register-device`, {
        method: "POST",
        headers,
        credentials: "same-origin",
        body: JSON.stringify({
          keyId: signer.keyId,
          publicKeySpkiBase64: signer.publicKeySpkiBase64,
          platform: signer.hardwareBacked ? "STRONGBOX_ZFOLD7" : "WEBAUTHN_RO",
          popTimestampEpochSec: tsSec,
          popSignatureDerBase64: popSig
        })
      });
      if (!r.ok) {
        setStatusBanner(
          "Ingresa tu código de enrolamiento Z Fold 7 válido para registrar tu llave StrongBox en el Micro-Proxy."
        );
        return;
      }
      setEnrollCodeInput("");
      await refreshLiveBackendState();
      setStatusBanner(
        `Z Fold 7 StrongBox (${signer.keyId}) enrolado con Proof-of-Possession ECDSA P-256 en el Micro-Proxy read-qr.`
      );
    } catch {
      setStatusBanner("Sin conexión al enrolar llave StrongBox en el Micro-Proxy.");
    }
  }

  async function handleResolveQrViaMicroProxy() {
    const rawQr =
      manualPayloadDraft.trim() || "BCB1:ENC:ZFOLD7_LIVE_FARMACORP_2027_08650";
    const signer = roSignerRef.current ?? (await createReadOnlyMicroProxyP256Signer());
    roSignerRef.current = signer;
    if (apiBaseUrl === undefined) {
      handleShareIntake({
        rawPayload: SHARE_PRESETS.CIDRE_TIMEOUT.rawPayload,
        sourceHint: `Micro-Proxy Solo-Lectura (${signer.keyId})`,
        expectedMerchantHint: expectedMerchantDraft,
        userNote: "Descifrado sin pay-qr (Bs 0,00 riesgo)"
      });
      return;
    }
    const tsSec = Math.floor(Date.now() / 1000);
    const nonce = `mpx_${cryptoRandomHex(8)}`;
    const rawSha = await sha256HexBrowser(rawQr);
    const sig = await signer.signPipePayload(`${snapshot.userId}|${tsSec}|${rawSha}|${nonce}`);
    const res = await apiCallJson<{
      resolved: boolean;
      errorCode?: string | null;
      cobro?: { titularDestino: string; codEIF: string; cuentaDestinoMasked: string; importeMinor: number };
    }>("/api/bolivia/v1/microproxy/read-qr-only", "POST", {
      deviceKeyId: signer.keyId,
      rawQrPayload: rawQr,
      timestampEpochSec: tsSec,
      nonce,
      deviceSignatureDerBase64: sig,
      saveToVault: true
    });
    if (!res || !res.resolved || !res.cobro) {
      setStatusBanner(
        `Micro-Proxy read-qr rechazó o no encontró el QR (${res?.errorCode ?? "ENROLAR_PRIMERO"}). Enrola tu llave Z Fold 7 primero.`
      );
      return;
    }
    await refreshLiveBackendState();
    setManualPayloadDraft("");
    setStatusBanner(
      `Micro-Proxy Solo-Lectura (Bs 0,00 riesgo): ${res.cobro.titularDestino} (${res.cobro.codEIF} ${res.cobro.cuentaDestinoMasked} · ${formatMoneyMinor(res.cobro.importeMinor)}) guardado en Bóveda.`
    );
  }

  return (
    <div
      data-testid="bolivia-workspace-root"
      style={{
        position: "relative",
        minHeight: "100vh",
        maxWidth: "100%",
        boxSizing: "border-box",
        overflowX: "hidden",
        overflowWrap: "anywhere",
        backgroundColor: colors.bg,
        color: colors.text,
        fontFamily: "var(--ap-font-body, 'Inter', system-ui, -apple-system, sans-serif)",
        fontVariantNumeric: "tabular-nums lining-nums",
        padding: isFoldableUnfolded ? "16px 20px" : "12px 12px 82px 12px"
      }}
    >
      <AppetiteAmbientCanvas />
      <div style={{ position: "relative", zIndex: 1 }}>
      {/* Operational Web Header (Desktop + Mobile Bolivia + Non-Custodial Notice) */}
      <header
        className="ap-glass-card"
        style={{
          backgroundColor: colors.panel,
          border: `1px solid ${colors.border}`,
          borderRadius: "22px",
          padding: "16px",
          marginBottom: "16px",
          display: "flex",
          flexWrap: "wrap",
          gap: "12px",
          justifyContent: "space-between",
          alignItems: "center"
        }}
      >
        <div>
          <div
            data-testid="bolivia-independent-lab-notice"
            style={{ fontSize: "11px", fontWeight: 800, color: colors.muted }}
          >
            LABORATORIO INDEPENDIENTE · Bs 0,00 EN CUSTODIA (NO-EIF LEY 393) · APOYO ORIENTATIVO SIAT
          </div>
          <h1
            data-testid="bolivia-product-title"
            style={{ margin: "4px 0", fontSize: "22px", fontWeight: 800 }}
          >
            {snapshot.productTitle}
          </h1>
          <div style={{ fontSize: "13px", color: colors.muted }}>
            Escudo Anti-Quishing <code>read-qr</code> · Firma en dispositivo{" "}
            <code>ECDSA P-256</code> · Organizador <code>Form. 110 v4</code>
            {offlineQueuedCount > 0 && (
              <span>
                {" "}
                · Cola sin señal: <strong>{offlineQueuedCount}</strong>
              </span>
            )}
          </div>
          <div
            role="group"
            aria-label="Selector rápido Mi Hogar vs Mi Negocio"
            style={{ display: "inline-flex", gap: "6px", marginTop: "8px", flexWrap: "wrap" }}
          >
            <button
              type="button"
              data-testid="bolivia-space-home-btn"
              aria-pressed={activeTab !== "gremial"}
              onClick={() => setActiveTab("vault")}
              style={{
                minHeight: "38px",
                padding: "6px 14px",
                borderRadius: "999px",
                border: `1px solid ${colors.border}`,
                backgroundColor: activeTab !== "gremial" ? colors.accent : colors.solidMoneyBg,
                color: activeTab !== "gremial" ? colors.accentText : colors.text,
                fontSize: "12px",
                fontWeight: 800,
                cursor: "pointer"
              }}
            >
              Mi Hogar
            </button>
            <button
              type="button"
              data-testid="bolivia-space-business-btn"
              aria-pressed={activeTab === "gremial"}
              onClick={() => setActiveTab("gremial")}
              style={{
                minHeight: "38px",
                padding: "6px 14px",
                borderRadius: "999px",
                border: `1px solid ${colors.border}`,
                backgroundColor: activeTab === "gremial" ? colors.accent : colors.solidMoneyBg,
                color: activeTab === "gremial" ? colors.accentText : colors.text,
                fontSize: "12px",
                fontWeight: 800,
                cursor: "pointer"
              }}
            >
              Mi Negocio
            </button>
          </div>
        </div>

        <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
          <a
            href="/"
            data-testid="bolivia-back-to-final-ux-link"
            style={{
              minHeight: "44px",
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 800,
              fontSize: "13px",
              textDecoration: "none",
              display: "inline-flex",
              alignItems: "center"
            }}
          >
            ← Ver UX/UI Final
          </a>

          <button
            type="button"
            data-testid="bolivia-open-auth-btn"
            onClick={() => setOperationalHubSection("auth")}
            style={{
              minHeight: "44px",
              padding: "8px 14px",
              borderRadius: "10px",
              border: "none",
              backgroundColor: colors.accent,
              color: colors.accentText,
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            {authMe.authenticated && authMe.user && !authMe.user.isGuestDemo
              ? `✓ ${authMe.user.displayName} (${authMe.subscription?.turnsRemaining ?? snapshot.remainingAiTurns} turnos)`
              : "Continuar con Zensy / Ingresar"}
          </button>

          <button
            type="button"
            data-testid="bolivia-open-plans-btn"
            onClick={() => setOperationalHubSection("plans")}
            style={{
              minHeight: "44px",
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            Planes Bs 9,90 · +Turnos
          </button>

          <button
            type="button"
            data-testid="bolivia-open-legal-btn"
            onClick={() => setOperationalHubSection("legal")}
            style={{
              minHeight: "44px",
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            Privacidad y Legal
          </button>

          <button
            type="button"
            data-testid="bolivia-toggle-ai-mode"
            onClick={() => setAiEnabled((v) => !v)}
            style={{
              minHeight: "44px",
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: aiEnabled ? colors.okBg : colors.warnBg,
              color: aiEnabled ? colors.okText : colors.warnText,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {aiEnabled ? "IA Activa (A0/A1)" : "Modo Sin IA (100% Operativo)"}
          </button>

          <button
            type="button"
            data-testid="bolivia-freeze-kill-switch"
            onClick={() => {
              const nextFrozen = !snapshot.fastAuthFrozen;
              setSnapshot((prev) => ({ ...prev, fastAuthFrozen: nextFrozen }));
              if (apiBaseUrl !== undefined) {
                void apiCallJson("/api/bolivia/v1/freeze-switch", "POST", { frozen: nextFrozen });
              }
            }}
            style={{
              minHeight: "44px",
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: snapshot.fastAuthFrozen ? colors.dangerBg : colors.solidMoneyBg,
              color: snapshot.fastAuthFrozen ? colors.dangerText : colors.text,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {snapshot.fastAuthFrozen ? "Autorizaciones CONGELADAS" : "Congelar Pagos"}
          </button>

          <button
            type="button"
            data-testid="bolivia-sunlight-toggle"
            aria-pressed={sunlightContrast}
            onClick={() => setSunlightContrast((v) => !v)}
            style={{
              minHeight: "44px",
              padding: "8px 12px",
              borderRadius: "10px",
              border: `${sunlightContrast ? 2 : 1}px solid ${colors.border}`,
              backgroundColor: sunlightContrast ? colors.warnBg : colors.solidMoneyBg,
              color: sunlightContrast ? colors.warnText : colors.text,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {sunlightContrast ? "Modo Sol ≥7:1 ON" : "Modo Sol Calle"}
          </button>

          <button
            type="button"
            data-testid="bolivia-theme-toggle"
            onClick={() => setDarkTheme((v) => !v)}
            style={{
              minHeight: "44px",
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 600,
              cursor: "pointer"
            }}
          >
            {darkTheme ? "Modo Claro" : "Modo Oscuro"}
          </button>

          <details data-testid="bolivia-advanced-tools-drawer" style={{ fontSize: "12px" }}>
            <summary
              style={{
                cursor: "pointer",
                padding: "8px 10px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                fontWeight: 700
              }}
            >
               Diagnóstico
            </summary>
            <div
              style={{
                marginTop: "6px",
                padding: "8px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.panel,
                display: "flex",
                flexWrap: "wrap",
                gap: "8px",
                alignItems: "center"
              }}
            >
              <label style={{ fontSize: "12px", fontWeight: 600 }}>
                Shell:{" "}
                <select
                  aria-label="Seleccionar Host Shell"
                  data-testid="bolivia-shell-selector"
                  value={shellMode}
                  onChange={(e) => setShellMode(e.target.value as HostShellMode)}
                  style={{
                    padding: "4px 6px",
                    borderRadius: "6px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text
                  }}
                >
                  <option value="sandbox">Web Operacional</option>
                  <option value="zensy_app_v1">Zensy App 1.x</option>
                  <option value="zensy_app_v2">Zensy App 2.0</option>
                </select>
              </label>

              <label style={{ fontSize: "12px", fontWeight: 600 }}>
                Estado UI:{" "}
                <select
                  aria-label="Estado del widget"
                  data-testid="bolivia-widget-state-selector"
                  value={widgetState}
                  onChange={(e) => setWidgetState(e.target.value as WidgetDataState)}
                  style={{
                    padding: "4px 6px",
                    borderRadius: "6px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text
                  }}
                >
                  <option value="populated">Populated</option>
                  <option value="loading">Loading (Skeleton)</option>
                  <option value="empty">Empty</option>
                  <option value="insufficient_data">Insufficient Data</option>
                  <option value="stale">Stale (&gt;60m)</option>
                  <option value="partial">Partial</option>
                  <option value="error">Error Aislado</option>
                </select>
              </label>

              <button
                type="button"
                data-testid="bolivia-reset-all-btn"
                onClick={() => handleReset("all")}
                style={{
                  padding: "6px 10px",
                  borderRadius: "8px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Restablecer Datos Prueba
              </button>
            </div>
          </details>
        </div>
      </header>

      {/* Live Status Banner */}
      <div
        role="status"
        data-testid="bolivia-status-banner"
        style={{
          backgroundColor: colors.panel,
          border: `1px solid ${colors.border}`,
          borderRadius: "12px",
          padding: "10px 14px",
          marginBottom: "16px",
          fontSize: "14px",
          fontWeight: 600
        }}
      >
        {statusBanner}
      </div>

      {/* Non-Populated Widget States (7 Mandatory States per REQ-49) */}
      {widgetState !== "populated" && (
        <section
          aria-label="Estado especial del módulo"
          data-testid={`bolivia-widget-state-${widgetState}`}
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "14px",
            padding: "20px",
            marginBottom: "16px"
          }}
        >
          {widgetState === "loading" && (
            <div>
              <strong>Cargando estructura de Bóveda (esqueleto seguro sin cifras parciales)...</strong>
            </div>
          )}
          {widgetState === "empty" && (
            <div>
              <strong>Tu Bóveda QR está vacía.</strong> Comparte cualquier QR desde tu banco o WhatsApp para verificar su titular antes de pagar.
            </div>
          )}
          {widgetState === "insufficient_data" && (
            <div>
              <strong>Datos insuficientes para calcular Disponible para gastar:</strong> confirma tu próximo ingreso o saldo verificado.
            </div>
          )}
          {widgetState === "stale" && (
            <div>
              <strong>Saldo con antigüedad mayor a 60 min:</strong> tus QRs siguen seguros en Bóveda, pero ocultamos el cálculo de disponible hasta refrescar.
            </div>
          )}
          {widgetState === "partial" && (
            <div>
              <strong>Vista parcial:</strong> Bóveda local disponible; descifrado online de nuevos QRs en reconexión.
            </div>
          )}
          {widgetState === "error" && (
            <div>
              <strong>Error aislado del conector externo:</strong> tus fondos y QRs guardados no fueron afectados.
            </div>
          )}
        </section>
      )}

      {/* Single-Count Financial Summary Strip (Solid Opaque Money Surfaces per NFR-34) */}
      <section
        aria-label="Resumen contable de conteo único"
        style={{
          display: "grid",
          gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 200px), 1fr))",
          gap: "12px",
          marginBottom: "16px"
        }}
      >
        <div
          data-testid="bolivia-metric-ats"
          className="ap-glass-card"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "18px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            DISPONIBLE DESPUÉS DE COMPROMISOS
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {snapshot.budgetView.atsReliable && snapshot.budgetView.availableToSpendMinor !== null
              ? formatMoneyMinor(snapshot.budgetView.availableToSpendMinor)
              : "Saldo por confirmar"}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            Descuenta QRs pendientes sin duplicar gastos
          </div>
        </div>

        <div
          data-testid="bolivia-metric-commitments"
          className="ap-glass-card"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "18px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            COMPROMISOS EN BÓVEDA QR
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {formatMoneyMinor(snapshot.budgetView.reservedCommitmentsMinor)}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            PENDIENTE + EN_PROCESO (no contabilizados aún)
          </div>
        </div>

        <div
          data-testid="bolivia-metric-posted"
          className="ap-glass-card"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "18px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            GASTOS LIQUIDADOS (CONTEO ÚNICO)
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {formatMoneyMinor(snapshot.budgetView.postedExpensesMinor)}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            Con respaldo SIAT:{" "}
            {formatMoneyMinor(snapshot.budgetView.fiscalBackedPortionMinor)} (0 doble conteo)
          </div>
        </div>

        <div
          data-testid="bolivia-metric-rciva"
          className="ap-glass-card"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "18px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            CRÉDITO RC-IVA 13% (F-110 v4 &lt;= 120d)
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {formatMoneyMinor(snapshot.valid120dRcIva13Minor)}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            {snapshot.siatInvoices.length} documento(s) deduplicados por CUF
          </div>
        </div>
      </section>

      {/* Adaptive Desktop Left Rail (>=1024px) vs Foldable/Mobile Pill Navigation */}
      {!isDesktopWeb && (
        <nav
          aria-label="Módulos Zensy Bolivia"
          style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "16px" }}
        >
          {(
            [
              ["vault", "Bóveda QR & Anti-Quishing"],
              ["siat", `Facturas SIAT & F-110 (${snapshot.daysUntilF110Deadline}d)`],
              ["groups", "Expensas, Colegios & Pasanaku"],
              ["gremial", "Mi Negocio vs. Hogar"],
              ["comparator", "Comparador Tarifas & TEA"],
              ["cart", "Pedidos Farmacia QR"],
              ["assistant", `Copiloto & WhatsApp (${snapshot.remainingAiTurns}/${snapshot.maxAiTurns})`],
              ["mlops", "Privacidad IA & Auditoría"]
            ] as const
          ).map(([tabKey, label]) => (
            <button
              key={tabKey}
              type="button"
              data-testid={`bolivia-tab-${tabKey}`}
              aria-pressed={activeTab === tabKey}
              onClick={() => setActiveTab(tabKey)}
              style={{
                minHeight: "44px",
                padding: "8px 14px",
                borderRadius: "12px",
                border: `1px solid ${colors.border}`,
                backgroundColor: activeTab === tabKey ? colors.accent : colors.panel,
                color: activeTab === tabKey ? colors.accentText : colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              {label}
            </button>
          ))}
        </nav>
      )}

      <div
        data-testid="bolivia-adaptive-foldable-grid"
        style={{
          display: "grid",
          gridTemplateColumns: isDesktopWeb
            ? aiEnabled
              ? "220px minmax(0, 1.45fr) minmax(280px, 0.9fr)"
              : "220px minmax(0, 1fr)"
            : isFoldableUnfolded && aiEnabled
              ? "minmax(0, 1.35fr) minmax(280px, 0.95fr)"
              : "minmax(0, 1fr)",
          gap: "16px",
          alignItems: "start"
        }}
      >
        {isDesktopWeb && (
          <nav
            aria-label="Módulos Zensy Bolivia"
            data-testid="bolivia-desktop-sidebar-nav"
            className="ap-glass-card"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "20px",
              padding: "12px",
              display: "grid",
              gap: "6px"
            }}
          >
            <div style={{ fontSize: "11px", fontWeight: 800, color: colors.muted, padding: "2px 6px" }}>
              ESPACIOS DE TRABAJO
            </div>
            {(
              [
                ["vault", "Bóveda QR & Anti-Quishing"],
                ["siat", `Form. 110 SIAT (${snapshot.daysUntilF110Deadline}d)`],
                ["gremial", "Mi Negocio vs. Hogar"],
                ["groups", "Expensas, Colegios & Junta"],
                ["cart", "Pedidos Farmacia QR"],
                ["comparator", "Comparador Tarifas & TEA"],
                ["assistant", `Copiloto & WhatsApp (${snapshot.remainingAiTurns})`],
                ["mlops", "Privacidad IA & Auditoría"]
              ] as const
            ).map(([tabKey, label]) => (
              <button
                key={tabKey}
                type="button"
                data-testid={`bolivia-tab-${tabKey}`}
                aria-pressed={activeTab === tabKey}
                onClick={() => setActiveTab(tabKey)}
                style={{
                  minHeight: "44px",
                  textAlign: "left",
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: activeTab === tabKey ? colors.accent : colors.solidMoneyBg,
                  color: activeTab === tabKey ? colors.accentText : colors.text,
                  fontWeight: 700,
                  fontSize: "13px",
                  cursor: "pointer"
                }}
              >
                {label}
              </button>
            ))}
          </nav>
        )}
      <div>
      {/* TAB 1: SHARE-QR & 6-STATE VAULT */}
      {activeTab === "vault" && (
        <main style={{ display: "grid", gap: "16px" }}>
          {aiEnabled && (
            <section
              aria-label="Copiloto Gemma 4 integrado en Bóveda"
              data-testid="bolivia-inline-ai-copilot-card"
              className="ap-glass-card"
              style={{
                backgroundColor: colors.panel,
                border: `2px solid ${colors.accent}`,
                borderRadius: "20px",
                padding: "14px 16px"
              }}
            >
              <div
                style={{
                  display: "flex",
                  flexWrap: "wrap",
                  justifyContent: "space-between",
                  gap: "8px",
                  marginBottom: "6px"
                }}
              >
                <strong style={{ fontSize: "15px" }}>
                  ✦ Copiloto Gemma 4 · Resumen al día
                </strong>
                <span style={{ fontSize: "12px", color: colors.muted, fontWeight: 700 }}>
                  A0 Lectura / A1 Borrador · Nunca mueve dinero sin tu huella
                </span>
              </div>
              <div style={{ fontSize: "13px", marginBottom: "10px", lineHeight: 1.45 }}>
                Tienes{" "}
                <strong>
                  {snapshot.vaultItems.filter((i) => i.state === "PENDIENTE").length} QR(s)
                </strong>{" "}
                verificados por pagar y{" "}
                <strong>
                  {
                    snapshot.vaultItems.filter(
                      (i) => i.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH"
                    ).length
                  }{" "}
                  QR bloqueado
                </strong>{" "}
                porque el titular real en banco es distinto al comercio anunciado. Tu Form. 110
                vence en <strong>{snapshot.daysUntilF110Deadline} días</strong>.
              </div>
              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                <button
                  type="button"
                  data-testid="bolivia-ai-chip-explain-quish"
                  onClick={() => {
                    setStateFilter("REQUIERE_REVISION");
                    setStatusBanner(
                      "Copiloto Gemma 4: El banco descifró otro titular distinto al comercio anunciado. Recomendación ASFI: no pagar y reportar."
                    );
                  }}
                  style={{
                    padding: "7px 12px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Explicar QR sospechoso
                </button>
                <button
                  type="button"
                  data-testid="bolivia-ai-chip-read-receipt"
                  onClick={() =>
                    handleOmnibarSubmit("Revisá esta factura de luz CRE Bs 105,00")
                  }
                  style={{
                    padding: "7px 12px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Leer foto recibo
                </button>
                <button
                  type="button"
                  data-testid="bolivia-ai-chip-dictate-expense"
                  onClick={() =>
                    handleOmnibarSubmit(
                      "Anotá 85 bolivianos de verduras para la casa y 240 Bs de mercadería para mi negocio"
                    )
                  }
                  style={{
                    padding: "7px 12px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Dictar gasto por voz
                </button>
              </div>

              {a1DraftCards.length > 0 && (
                <div style={{ display: "grid", gap: "8px", marginTop: "12px" }}>
                  {a1DraftCards.map((d) => (
                    <div
                      key={d.draftId}
                      data-testid={`bolivia-a1-draft-card-${d.draftId}`}
                      style={{
                        display: "flex",
                        flexWrap: "wrap",
                        justifyContent: "space-between",
                        alignItems: "center",
                        gap: "8px",
                        padding: "10px 12px",
                        borderRadius: "12px",
                        backgroundColor: colors.solidMoneyBg,
                        border: `1px solid ${colors.border}`
                      }}
                    >
                      <div>
                        <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
                          {d.kind === "GREMIAL_BUSINESS"
                            ? "Mi Negocio · Borrador A1"
                            : d.kind === "SIAT_UTILITY_F110"
                              ? "Carpeta Form. 110 · Elegible ✓"
                              : "Mi Hogar · Borrador A1"}
                        </div>
                        <div style={{ fontSize: "15px", fontWeight: 800 }}>
                          {d.titleEs} · {formatMoneyMinor(d.amountMinor)}
                        </div>
                      </div>
                      <div style={{ display: "flex", gap: "6px" }}>
                        <button
                          type="button"
                          data-testid={`bolivia-a1-confirm-${d.draftId}`}
                          onClick={() => handleConfirmA1DraftCard(d)}
                          style={{
                            padding: "7px 12px",
                            borderRadius: "8px",
                            border: "none",
                            backgroundColor: colors.accent,
                            color: colors.accentText,
                            fontSize: "12px",
                            fontWeight: 800,
                            cursor: "pointer"
                          }}
                        >
                          Confirmar Borrador
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            setA1DraftCards((prev) => prev.filter((x) => x.draftId !== d.draftId))
                          }
                          style={{
                            padding: "7px 10px",
                            borderRadius: "8px",
                            border: `1px solid ${colors.border}`,
                            backgroundColor: colors.panel,
                            color: colors.text,
                            fontSize: "12px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          Descartar
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
              <div
                style={{
                  marginTop: "10px",
                  paddingTop: "10px",
                  borderTop: `1px solid ${colors.border}`,
                  display: "flex",
                  flexWrap: "wrap",
                  gap: "8px",
                  alignItems: "center",
                  fontSize: "12px"
                }}
              >
                <span style={{ fontWeight: 700, color: colors.muted }}>
                  StrongBox Z Fold 7 ({flywheelLiveStatus.enrolledDeviceKeyIds.length}/3 enrolados):
                </span>
                {flywheelLiveStatus.enrolledDeviceKeyIds.length === 0 ? (
                  <>
                    <input
                      type="password"
                      aria-label="Código de enrolamiento StrongBox Z Fold 7"
                      data-testid="bolivia-zfold7-enroll-code-input"
                      placeholder="Código operador Z Fold 7"
                      value={enrollCodeInput}
                      onChange={(e) => setEnrollCodeInput(e.target.value)}
                      style={{
                        padding: "6px 10px",
                        borderRadius: "8px",
                        border: `1px solid ${colors.border}`,
                        backgroundColor: colors.solidMoneyBg,
                        color: colors.text,
                        fontSize: "12px",
                        maxWidth: "170px"
                      }}
                    />
                    <button
                      type="button"
                      data-testid="bolivia-zfold7-enroll-btn"
                      onClick={() => void handleEnrollZFold7StrongBox()}
                      style={{
                        padding: "6px 12px",
                        borderRadius: "8px",
                        border: `1px solid ${colors.border}`,
                        backgroundColor: colors.solidMoneyBg,
                        color: colors.text,
                        fontSize: "12px",
                        fontWeight: 800,
                        cursor: "pointer"
                      }}
                    >
                      Enrolar StrongBox Z Fold 7
                    </button>
                  </>
                ) : (
                  <code style={{ fontWeight: 700 }}>
                    {flywheelLiveStatus.enrolledDeviceKeyIds.join(", ")}
                  </code>
                )}
                <button
                  type="button"
                  data-testid="bolivia-zfold7-readqr-btn"
                  onClick={() => void handleResolveQrViaMicroProxy()}
                  style={{
                    padding: "6px 12px",
                    borderRadius: "8px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  Leer QR en Micro-Proxy (Bs 0,00)
                </button>
              </div>
            </section>
          )}

          <section
            aria-label="Simulador de hoja nativa Compartir a Zensy y respaldo de galería"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 8px 0", fontSize: "17px" }}>
              Recibir QR sin guardar basura en Galería (Android ACTION_SEND · iOS App Group &lt;=80MB)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "12px" }}>
              <button
                type="button"
                data-testid="bolivia-preset-cidre"
                onClick={() => handleShareIntake(SHARE_PRESETS.CIDRE_TIMEOUT)}
                style={{
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontWeight: 600,
                  cursor: "pointer"
                }}
              >
                + {SHARE_PRESETS.CIDRE_TIMEOUT.label}
              </button>
              <button
                type="button"
                data-testid="bolivia-preset-siat"
                onClick={() => handleShareIntake(SHARE_PRESETS.SIAT_INVOICE)}
                style={{
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontWeight: 600,
                  cursor: "pointer"
                }}
              >
                + {SHARE_PRESETS.SIAT_INVOICE.label}
              </button>
            </div>

            {/* REQ-B03, REQ-B04 & REQ-142: Offline QR Image Decoder (<200ms) + Paste Fallback */}
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center", marginBottom: "10px" }}>
              <label
                style={{
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "8px",
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontSize: "13px",
                  fontWeight: 700,
                  maxWidth: "100%",
                  boxSizing: "border-box"
                }}
              >
                <span>Subir Imagen QR (Offline &lt;200ms):</span>
                <input
                  type="file"
                  aria-label="Subir imagen QR desde galería"
                  data-testid="bolivia-qr-image-upload"
                  accept="image/png,image/jpeg,image/webp,image/svg+xml"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    void handleQrImageUpload(f);
                    e.currentTarget.value = "";
                  }}
                  style={{ maxWidth: "185px", fontSize: "12px" }}
                />
              </label>
            </div>

            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
              <input
                type="text"
                aria-label="Pegar trama QR o subir desde galería"
                data-testid="bolivia-manual-qr-input"
                placeholder="Respaldo Galería / Pegar string QR cifrado o URL SIAT..."
                value={manualPayloadDraft}
                onChange={(e) => setManualPayloadDraft(e.target.value)}
                style={{
                  flex: "1 1 220px",
                  minWidth: 0,
                  maxWidth: "100%",
                  boxSizing: "border-box",
                  padding: "9px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <input
                type="text"
                aria-label="Comercio esperado opcional"
                data-testid="bolivia-expected-merchant-input"
                placeholder="Comercio esperado (ej. Farmacorp)"
                value={expectedMerchantDraft}
                onChange={(e) => setExpectedMerchantDraft(e.target.value)}
                style={{
                  flex: "1 1 170px",
                  minWidth: 0,
                  maxWidth: "100%",
                  boxSizing: "border-box",
                  padding: "9px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-submit-manual-qr"
                onClick={() =>
                  handleShareIntake({
                    rawPayload: manualPayloadDraft,
                    sourceHint: "Subir desde Galería / Pegado",
                    expectedMerchantHint: expectedMerchantDraft,
                    userNote: "Importación manual verificada"
                  })
                }
                style={{
                  padding: "9px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Verificar y Guardar en Bóveda
              </button>
            </div>
          </section>

          {/* 6 Canonical State Filter Pills */}
          <div
            role="group"
            aria-label="Filtrar Bóveda por los 6 estados canónicos"
            style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}
          >
            {(
              [
                "ALL",
                "PENDIENTE",
                "REQUIERE_REVISION",
                "EN_PROCESO",
                "PAGADO",
                "VENCIDO",
                "ARCHIVADO"
              ] as const
            ).map((st) => (
              <button
                key={st}
                type="button"
                data-testid={`bolivia-vault-filter-${st}`}
                onClick={() => setStateFilter(st)}
                style={{
                  padding: "6px 12px",
                  borderRadius: "999px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: stateFilter === st ? colors.text : colors.panel,
                  color: stateFilter === st ? colors.bg : colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                {st}
              </button>
            ))}
          </div>

          {/* Vault Cards */}
          <div style={{ display: "grid", gap: "12px" }}>
            {filteredVaultItems.map((item) => {
              const isQuishing = item.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH";
              const isVerified = item.antiQuishLevel === "VERIFIED_MERCHANT";
              const badgeBg = isQuishing
                ? colors.dangerBg
                : isVerified
                  ? colors.okBg
                  : colors.warnBg;
              const badgeText = isQuishing
                ? colors.dangerText
                : isVerified
                  ? colors.okText
                  : colors.warnText;

              return (
                <article
                  key={item.id}
                  data-testid={`bolivia-vault-card-${item.id}`}
                  style={{
                    backgroundColor: item.state === "PAGADO" ? colors.paperBg : colors.panel,
                    border: `2px solid ${isQuishing ? colors.dangerText : colors.border}`,
                    borderRadius: "16px",
                    padding: "16px"
                  }}
                >
                  <div
                    style={{
                      display: "flex",
                      flexWrap: "wrap",
                      justifyContent: "space-between",
                      gap: "12px"
                    }}
                  >
                    <div>
                      <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "6px" }}>
                        <span
                          data-testid={`bolivia-vault-state-${item.id}`}
                          style={{
                            padding: "3px 8px",
                            borderRadius: "6px",
                            border: `1px solid ${colors.border}`,
                            fontSize: "12px",
                            fontWeight: 800
                          }}
                        >
                          {item.state}
                        </span>
                        <span
                          data-testid={`bolivia-antiquish-badge-${item.id}`}
                          style={{
                            padding: "3px 8px",
                            borderRadius: "6px",
                            backgroundColor: badgeBg,
                            color: badgeText,
                            fontSize: "12px",
                            fontWeight: 800
                          }}
                        >
                          {item.antiQuishLevel}
                        </span>
                        <span style={{ fontSize: "12px", color: colors.muted }}>
                          Origen: {item.sourceHint} · {item.usoUnico ? "Uso Único" : "QR Estático Reutilizable"}
                        </span>
                      </div>

                      <h3 style={{ margin: "4px 0", fontSize: "18px" }}>
                        Titular Real (read-qr):{" "}
                        {item.decryptedCobro?.titularDestino ?? "Pendiente de proveedor"}
                      </h3>
                      <div style={{ fontSize: "13px", color: colors.muted }}>
                        Banco EIF: <strong>{item.decryptedCobro?.codEIF ?? "-"}</strong> · Cuenta:{" "}
                        <strong>{item.decryptedCobro?.cuentaDestinoMasked ?? "-"}</strong> · CI/NIT:{" "}
                        <strong>{item.decryptedCobro?.ciDestinatario ?? "-"}</strong> · Glosa:{" "}
                        {item.decryptedCobro?.glosa ?? "-"}
                      </div>
                      <div
                        style={{
                          marginTop: "8px",
                          padding: "8px 10px",
                          borderRadius: "8px",
                          backgroundColor: badgeBg,
                          color: badgeText,
                          fontSize: "13px",
                          fontWeight: 600
                        }}
                      >
                        {item.antiQuishReason}
                      </div>
                    </div>

                    <div
                      style={{
                        backgroundColor: colors.solidMoneyBg,
                        border: `1px solid ${colors.border}`,
                        borderRadius: "12px",
                        padding: "12px 16px",
                        minWidth: "185px",
                        textAlign: "right"
                      }}
                    >
                      <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                        IMPORTE DESCIFRADO
                      </div>
                      <div style={{ fontSize: "22px", fontWeight: 800 }}>
                        {item.decryptedCobro
                          ? formatMoneyMinor(
                              item.decryptedCobro.importeMinor,
                              item.decryptedCobro.codMoneda
                            )
                          : "Por confirmar"}
                      </div>
                      {item.state === "PAGADO" && (
                        <div
                          data-testid={`bolivia-paid-voucher-${item.id}`}
                          style={{
                            marginTop: "8px",
                            padding: "8px 10px",
                            borderRadius: "8px",
                            border: `1px dashed ${colors.border}`,
                            backgroundColor: colors.paperBg,
                            textAlign: "left",
                            fontSize: "11px"
                          }}
                        >
                          <div style={{ fontWeight: 800, color: colors.okText }}>
                            RECIBO CONCILIADO · PAGADO
                          </div>
                          <div style={{ color: colors.muted, marginTop: "2px" }}>
                            Cuenta destino: {item.decryptedCobro?.cuentaDestinoMasked ?? "••••"} · 0 CI/saldo expuesto
                          </div>
                          <div style={{ color: colors.muted, fontStyle: "italic", marginTop: "2px" }}>
                            Comprobante informativo — verificá el abono en tu banco
                          </div>
                        </div>
                      )}
                    </div>
                  </div>

                  {/* GrokBot + Dot UX Upgrade: Revolut-style Scam Spell-Breaker & Staged EN_PROCESO Stepper */}
                  {isQuishing && (
                    <div
                      data-testid={`bolivia-quish-intervention-${item.id}`}
                      style={{
                        marginTop: "10px",
                        padding: "10px 12px",
                        borderRadius: "10px",
                        backgroundColor: colors.dangerBg,
                        color: colors.dangerText,
                        fontSize: "12px",
                        fontWeight: 700
                      }}
                    >
                      Pausa de seguridad: 1) ¿Te llegó este QR por mensaje de un desconocido? 2) ¿Te
                      están apurando con una supuesta oferta? Recomendación pública: no escanear ni
                      pagar QRs de origen no verificado.
                    </div>
                  )}

                  {item.state === "EN_PROCESO" && (
                    <div
                      data-testid={`bolivia-inprocess-stepper-${item.id}`}
                      style={{
                        marginTop: "10px",
                        padding: "10px 12px",
                        borderRadius: "10px",
                        backgroundColor: colors.warnBg,
                        color: colors.warnText,
                        fontSize: "12px",
                        fontWeight: 700
                      }}
                    >
                      Etapas en tiempo real: [1. Enviado a tu banco ✓] → [2. Verificando con el riel
                      (50–70 s · NO pagues de nuevo)] → [3. Pendiente confirmación final]
                    </div>
                  )}

                  {/* Card Actions (48px thumb-friendly primary touch targets per Bolivia ergonomics) */}
                  <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginTop: "12px" }}>
                    {(item.state === "PENDIENTE" || item.state === "REQUIERE_REVISION") && (
                      <button
                        type="button"
                        data-testid={`bolivia-pay-btn-${item.id}`}
                        disabled={isQuishing || snapshot.fastAuthFrozen}
                        onClick={() => openDynamicLinkingModal(item)}
                        style={{
                          minHeight: "48px",
                          padding: "10px 16px",
                          borderRadius: "10px",
                          border: "none",
                          backgroundColor:
                            isQuishing || snapshot.fastAuthFrozen ? colors.border : colors.accent,
                          color:
                            isQuishing || snapshot.fastAuthFrozen
                              ? colors.muted
                              : colors.accentText,
                          fontWeight: 700,
                          cursor: isQuishing || snapshot.fastAuthFrozen ? "not-allowed" : "pointer"
                        }}
                      >
                        {isQuishing
                          ? "Bloqueado por Escudo Anti-Quishing"
                          : "Revisar y Firmar (ECDSA P-256)"}
                      </button>
                    )}

                    {isQuishing && (
                      <button
                        type="button"
                        data-testid={`bolivia-report-quish-btn-${item.id}`}
                        onClick={() =>
                          setStatusBanner(
                            `Reporte preventivo armado (${item.decryptedCobro?.codEIF ?? "EIF"} ${item.decryptedCobro?.cuentaDestinoMasked ?? ""}) listo para adjuntar al reclamo de tu banco.`
                          )
                        }
                        style={{
                          minHeight: "48px",
                          padding: "10px 14px",
                          borderRadius: "10px",
                          border: `1px solid ${colors.border}`,
                          backgroundColor: colors.solidMoneyBg,
                          color: colors.text,
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        Armar Reporte de Sospecha
                      </button>
                    )}

                    {item.state === "EN_PROCESO" && (
                      <button
                        type="button"
                        data-testid={`bolivia-reconcile-btn-${item.id}`}
                        onClick={() => handleReconcileQr(item.id)}
                        style={{
                          padding: "8px 14px",
                          borderRadius: "10px",
                          border: "none",
                          backgroundColor: colors.accent,
                          color: colors.accentText,
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        Conciliar Estado Riel (payment-status)
                      </button>
                    )}

                    {item.state !== "ARCHIVADO" && (
                      <>
                        <button
                          type="button"
                          data-testid={`bolivia-reshare-btn-${item.id}`}
                          onClick={() => handleCleanReshare(item)}
                          style={{
                            padding: "8px 12px",
                            borderRadius: "10px",
                            border: `1px solid ${colors.border}`,
                            backgroundColor: colors.solidMoneyBg,
                            color: colors.text,
                            fontWeight: 600,
                            cursor: "pointer"
                          }}
                        >
                          Re-compartir Limpio
                        </button>
                        {(item.state === "PENDIENTE" || item.state === "VENCIDO") &&
                          (item.sourceHint.includes("Carrito") || item.sourceHint.includes("Simple QR")) && (
                            <button
                              type="button"
                              data-testid={`bolivia-cart-regen-btn-${item.id}`}
                              onClick={() => handleRegenerateCartQr(item)}
                              style={{
                                padding: "8px 12px",
                                borderRadius: "10px",
                                border: `1px solid ${colors.border}`,
                                backgroundColor: colors.solidMoneyBg,
                                color: colors.text,
                                fontWeight: 600,
                                cursor: "pointer"
                              }}
                            >
                              Regenerar Orden QR (REQ-B52)
                            </button>
                          )}
                        <button
                          type="button"
                          data-testid={`bolivia-archive-btn-${item.id}`}
                          onClick={() => handleArchiveQr(item.id)}
                          style={{
                            padding: "8px 12px",
                            borderRadius: "10px",
                            border: `1px solid ${colors.border}`,
                            backgroundColor: colors.solidMoneyBg,
                            color: colors.text,
                            fontWeight: 600,
                            cursor: "pointer"
                          }}
                        >
                          Archivar
                        </button>
                      </>
                    )}
                  </div>
                </article>
              );
            })}
          </div>
        </main>
      )}

      {/* TAB 2: SIAT & FORMULARIO 110 v4 (QWB-2) */}
      {activeTab === "siat" && (
        <main
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px"
          }}
        >
          <div
            style={{
              display: "flex",
              flexWrap: "wrap",
              justifyContent: "space-between",
              alignItems: "center",
              gap: "8px",
              marginBottom: "8px"
            }}
          >
            <h2 style={{ margin: 0, fontSize: "18px" }}>
              Organizador SIAT (SIN), XML Verificado y Carpeta Formulario 110 v4 (0 Credenciales SIAT)
            </h2>
            <span
              data-testid="bolivia-siat-deadline-badge"
              style={{
                padding: "4px 10px",
                borderRadius: "999px",
                backgroundColor: colors.okBg,
                color: colors.okText,
                fontSize: "12px",
                fontWeight: 800
              }}
            >
              Plazo mensual día 20: faltan {snapshot.daysUntilF110Deadline} días
            </span>
          </div>
          <p style={{ fontSize: "13px", color: colors.muted }}>
            Deduplica por <code>CUF</code>, valida XML contra <code>XXE</code>, aplica la excepción de
            servicios básicos domiciliarios (<code>RND 102100000021</code>) y concilia con{" "}
            <strong>0 doble conteo</strong>.
          </p>

          <div
            style={{
              display: "flex",
              flexWrap: "wrap",
              gap: "8px",
              alignItems: "center",
              marginBottom: "14px"
            }}
          >
            <input
              type="text"
              aria-label="URL QR SIAT o trama SFC"
              data-testid="bolivia-siat-input"
              value={siatInput}
              onChange={(e) => setSiatInput(e.target.value)}
              style={{
                flex: "1 1 280px",
                padding: "9px 12px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            />
            <button
              type="button"
              data-testid="bolivia-siat-import-btn"
              onClick={() => handleImportSiat(siatInput)}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Agregar QR / Trama SFC
            </button>
            <label style={{ display: "flex", alignItems: "center", gap: "6px", fontSize: "12px", fontWeight: 700 }}>
              <input
                type="checkbox"
                data-testid="bolivia-siat-rnd-checkbox"
                checked={homeUtilityRndMode}
                onChange={(e) => setHomeUtilityRndMode(e.target.checked)}
              />
              Servicio Básico Domicilio (RND 102100000021)
            </label>
            <button
              type="button"
              data-testid="bolivia-siat-xml-btn"
              title={SAMPLE_SIAT_XML_CRE_HOME.slice(0, 60)}
              onClick={handleImportSampleSiatXml}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Importar XML CRE (Bs 214,00)
            </button>
            <button
              type="button"
              data-testid="bolivia-siat-export-btn"
              onClick={handleExportCsvF110}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Exportar CSV F-110 v4
            </button>
            <button
              type="button"
              data-testid="bolivia-siat-zip-btn"
              onClick={handleExportZipF110}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Exportar ZIP F-110 (CSV+JSON+XML)
            </button>
            <button
              type="button"
              data-testid="bolivia-ocr-ingest-btn"
              onClick={() => handleReceiptOcrIngest("utility")}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              OCR Recibo Físico (≥85%)
            </button>
          </div>

          <div style={{ display: "grid", gap: "10px" }}>
            {snapshot.siatInvoices.map((inv) => (
              <div
                key={inv.id}
                data-testid={`bolivia-siat-row-${inv.id}`}
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px",
                  display: "flex",
                  flexWrap: "wrap",
                  justifyContent: "space-between",
                  alignItems: "center",
                  gap: "8px"
                }}
              >
                <div>
                  <strong>
                    NIT {inv.nitEmisor} · Factura #{inv.numeroFactura} ({inv.fiscalState})
                  </strong>
                  <div style={{ fontSize: "12px", color: colors.muted }}>
                    CUF: <code>{inv.cuf.slice(0, 24)}...</code> · Fecha: {inv.issuedDateIso} ·{" "}
                    {inv.buyerEligibleF110 === false
                      ? "Excluida F-110 (NIT comprador distinto)"
                      : "Elegible F-110 v4 · 0 doble conteo"}
                  </div>
                </div>
                <div style={{ display: "flex", alignItems: "center", gap: "12px" }}>
                  <div style={{ textAlign: "right" }}>
                    <div style={{ fontWeight: 800 }}>
                      Crédito 13%: {formatMoneyMinor(inv.credit13Minor)}
                    </div>
                    <div style={{ fontSize: "12px", color: colors.muted }}>
                      Total factura: {formatMoneyMinor(inv.totalMinor)}
                    </div>
                  </div>
                  {inv.fiscalState !== "ANULADA_O_RECTIFICADA" && (
                    <button
                      type="button"
                      data-testid={`bolivia-siat-void-btn-${inv.id}`}
                      onClick={() => handleVoidSiatInvoice(inv.id)}
                      style={{
                        padding: "6px 10px",
                        borderRadius: "8px",
                        border: `1px solid ${colors.border}`,
                        backgroundColor: colors.panel,
                        color: colors.text,
                        fontSize: "12px",
                        fontWeight: 700,
                        cursor: "pointer"
                      }}
                    >
                      Anular / Nota Crédito
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>

          {exportedCsvPreview && (
            <pre
              data-testid="bolivia-siat-csv-preview"
              style={{
                marginTop: "12px",
                padding: "12px",
                borderRadius: "10px",
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                overflowX: "auto",
                fontSize: "12px"
              }}
            >
              {exportedCsvPreview}
            </pre>
          )}
        </main>
      )}

      {/* TAB 3: DIRECT EXPENSAS, OPAQUE SCHOOL FEES (0 MINOR PII), BILLERS & 0-CUSTODY PASANAKU (QWB-3) */}
      {activeTab === "groups" && (
        <main style={{ display: "grid", gap: "16px" }}>
          {/* B2B Biller & Reminder Lookup */}
          <section
            aria-label="Consulta de recaudadores B2B y recordatorios RUAT/SOAT"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 8px 0", fontSize: "18px" }}>
              Recaudadores B2B Reales (Libélula/Todotix · Síntesis/PagosNet · PagoFácil · Recordatorios RUAT/SOAT)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
              <select
                aria-label="Ecosistema recaudador"
                data-testid="bolivia-biller-eco-select"
                value={billerEco}
                onChange={(e) => setBillerEco(e.target.value as BillerEcosystem)}
                style={{
                  padding: "8px 10px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              >
                <option value="LIBELULA_TODOTIX">Libélula (Todotix SRL · api.todotix.com)</option>
                <option value="SINTESIS_PAGOSNET">Síntesis / PagosNet (Servicios Básicos)</option>
                <option value="PAGOFACIL">PagoFácil (Yape / TigoMoney / YoloPago)</option>
                <option value="RUAT_REMINDER_ONLY">RUAT (Solo Recordatorio + Portal Oficial)</option>
                <option value="UNIVIDA_SOAT_REMINDER_ONLY">UNIVida SOAT (Solo Recordatorio Oficial)</option>
              </select>
              <input
                type="text"
                aria-label="Referencia de cliente o placa"
                data-testid="bolivia-biller-ref-input"
                value={billerRef}
                onChange={(e) => setBillerRef(e.target.value)}
                style={{
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-biller-lookup-btn"
                onClick={handleBillerLookup}
                style={{
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Consultar Estado
              </button>
              <button
                type="button"
                data-testid="bolivia-diaspora-pay-btn"
                onClick={handleDiasporaFamilyBillPay}
                style={{
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Pago Diáspora USD → BOB (quote-service)
              </button>
            </div>
            {billerResultBanner && (
              <div
                data-testid="bolivia-biller-result"
                style={{ marginTop: "10px", fontSize: "13px", fontWeight: 700 }}
              >
                {billerResultBanner}
              </div>
            )}
            {diasporaResult && (
              <div
                data-testid="bolivia-diaspora-result"
                style={{ marginTop: "8px", fontSize: "13px", fontWeight: 700, color: colors.okText, backgroundColor: colors.okBg, padding: "8px 10px", borderRadius: "8px" }}
              >
                {diasporaResult}
              </div>
            )}
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center", marginTop: "12px" }}>
              <select
                aria-label="Operador móvil prepago Bolivia"
                data-testid="bolivia-topup-operator-select"
                value={topupOperator}
                onChange={(e) => setTopupOperator(e.target.value as "ENTEL" | "TIGO" | "VIVA")}
                style={{
                  padding: "7px 10px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              >
                <option value="ENTEL">Entel</option>
                <option value="TIGO">Tigo</option>
                <option value="VIVA">Viva</option>
              </select>
              <input
                type="text"
                aria-label="Celular prepago Bolivia 8 dígitos"
                data-testid="bolivia-topup-phone-input"
                value={topupPhone}
                onChange={(e) => setTopupPhone(e.target.value)}
                style={{
                  width: "145px",
                  minWidth: 0,
                  maxWidth: "100%",
                  boxSizing: "border-box",
                  padding: "7px 10px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-topup-btn"
                onClick={handleMobileTopUp}
                style={{
                  padding: "7px 12px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Recarga Prepago B2B {topupOperator} (Bs 30)
              </button>
            </div>
          </section>

          {/* Direct-to-Beneficiary Condo & School Collections */}
          <section
            aria-label="Expensas y cuotas escolares directas al beneficiario"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 6px 0", fontSize: "18px" }}>
              Cobros Grupales Directos al Recaudador (Custodia Zensy: Bs 0,00 · 0 PII de Menores SB-15)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "14px" }}>
              <input
                type="text"
                aria-label="Código opaco escolar ALU"
                data-testid="bolivia-school-unit-input"
                placeholder="Agregar código escolar opaco (ej. ALU-2026C3)"
                value={schoolUnitInput}
                onChange={(e) => setSchoolUnitInput(e.target.value)}
                style={{
                  flex: "1 1 260px",
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-school-add-unit-btn"
                onClick={handleAddOpaqueSchoolUnit}
                style={{
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                + Emitir Solicitud Escolar Opaca
              </button>
            </div>

            <div style={{ display: "grid", gap: "12px" }}>
              {snapshot.directCollections.map((col) => (
                <div
                  key={col.collectionId}
                  data-testid={`bolivia-collection-${col.collectionId}`}
                  style={{
                    backgroundColor: colors.solidMoneyBg,
                    border: `1px solid ${colors.border}`,
                    borderRadius: "12px",
                    padding: "14px"
                  }}
                >
                  <div style={{ display: "flex", flexWrap: "wrap", justifyContent: "space-between", gap: "8px" }}>
                    <strong>
                      {col.beneficiaryLegalName} ({col.kind} · Periodo {col.periodKey})
                    </strong>
                    <span
                      style={{
                        padding: "3px 8px",
                        borderRadius: "6px",
                        backgroundColor: colors.okBg,
                        color: colors.okText,
                        fontSize: "12px",
                        fontWeight: 800
                      }}
                    >
                      Destino Directo: {col.beneficiaryCodEif} {col.beneficiaryCuentaMasked} · Custodia Zensy: Bs 0,00
                    </span>
                  </div>

                  <div style={{ display: "grid", gap: "8px", marginTop: "10px" }}>
                    {col.slots.map((slot) => (
                      <div
                        key={slot.slotId}
                        data-testid={`bolivia-slot-${slot.slotId}`}
                        style={{
                          padding: "8px 10px",
                          borderRadius: "8px",
                          border: `1px solid ${colors.border}`,
                          display: "flex",
                          flexWrap: "wrap",
                          justifyContent: "space-between",
                          alignItems: "center",
                          gap: "8px"
                        }}
                      >
                        <div>
                          <strong>{slot.opaqueUnitCode}</strong> · Esperado:{" "}
                          {formatMoneyMinor(slot.expectedMinor)} · Estado:{" "}
                          <strong>{slot.state}</strong>
                          {slot.exceptionReasonEs && (
                            <div style={{ fontSize: "12px", color: colors.dangerText, fontWeight: 700 }}>
                              {slot.exceptionReasonEs}
                            </div>
                          )}
                        </div>
                        {slot.state === "PENDIENTE" && (
                          <button
                            type="button"
                            data-testid={`bolivia-reconcile-slot-btn-${slot.slotId}`}
                            onClick={() => handleReconcileDirectSlot(col.collectionId, slot.slotId)}
                            style={{
                              padding: "6px 10px",
                              borderRadius: "8px",
                              border: `1px solid ${colors.border}`,
                              backgroundColor: colors.panel,
                              color: colors.text,
                              fontSize: "12px",
                              fontWeight: 700,
                              cursor: "pointer"
                            }}
                          >
                            Conciliar Pago Directo
                          </button>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </section>

          {/* Zero-Custody Pasanaku Calendar Notebook (Ley 393 Art. 491) */}
          <section
            aria-label="Libreta calendario de Pasanaku sin custodia de fondos"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 6px 0", fontSize: "18px" }}>
              Libreta Pasanaku Informativa (0 Custodia · Cumplimiento Ley 393 Art. 491 · Silencio 22:00–07:00 BO)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center", marginBottom: "10px" }}>
              <input
                type="text"
                aria-label="Nombre del grupo de Pasanaku"
                data-testid="bolivia-pasanaku-alias-input"
                placeholder="Alias de libreta (ej. Junta Primos La Paz)"
                value={pasanakuAliasInput}
                onChange={(e) => setPasanakuAliasInput(e.target.value)}
                style={{
                  flex: "1 1 220px",
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <label style={{ display: "flex", alignItems: "center", gap: "6px", fontSize: "12px", fontWeight: 700 }}>
                <input
                  type="checkbox"
                  data-testid="bolivia-pasanaku-disclaimer-checkbox"
                  checked={pasanakuDisclaimerChecked}
                  onChange={(e) => setPasanakuDisclaimerChecked(e.target.checked)}
                />
                Entiendo que Zensy NO recibe ni custodia dinero (Ley 393 Art. 491)
              </label>
              <button
                type="button"
                data-testid="bolivia-pasanaku-create-btn"
                onClick={handleCreatePasanakuNotebook}
                style={{
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Crear Libreta Calendario
              </button>
            </div>
            {snapshot.pasanakuNotebooks.map((nb) => (
              <div
                key={nb.notebookId}
                data-testid={`bolivia-pasanaku-card-${nb.notebookId}`}
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px",
                  marginTop: "8px"
                }}
              >
                <strong>{nb.groupAlias}</strong> · Turnos agendados: {nb.turns.length}
                <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
                  {nb.legalNoticeEs}
                </div>
              </div>
            ))}
          </section>
        </main>
      )}

      {/* TAB 4: ANALYTICAL GREMIAL / MERCHANT VS HOUSEHOLD SINGLE-LEDGER VIEW (QWB-3) */}
      {activeTab === "gremial" && (
        <main
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px"
          }}
        >
          <h2 style={{ marginTop: 0, fontSize: "18px" }}>
            Vista Analítica Comerciante / Gremial QR vs. Hogar (1 Solo Ledger · 0 Subcuentas No Reguladas)
          </h2>
          <p style={{ fontSize: "13px", color: colors.muted }}>
            Separa ventas QR, reposición de mercadería y cierre diario de caja sin abrir subcuentas
            de depósito. Los traspasos internos de margen al hogar conservan intacto el neto consolidado.
          </p>

          <div
            style={{
              display: "grid",
              gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 190px), 1fr))",
              gap: "12px",
              marginBottom: "14px"
            }}
          >
            <div
              data-testid="bolivia-gremial-sales"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                VENTAS QR BRUTAS NEGOCIO
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.grossMerchantSalesMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Reposición: -{formatMoneyMinor(snapshot.gremialSummary.merchantRestockCogsMinor)}
              </div>
            </div>

            <div
              data-testid="bolivia-gremial-margin"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                CAJA RETENIDA NEGOCIO
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.merchantRetainedOperatingMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Transferido a Hogar:{" "}
                {formatMoneyMinor(snapshot.gremialSummary.internalMarginTransferredToHomeMinor)}
              </div>
            </div>

            <div
              data-testid="bolivia-gremial-household"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                OPERATIVO NETO HOGAR
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.householdNetOperatingMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Incluye margen transferido sin duplicar ingreso
              </div>
            </div>

            <div
              data-testid="bolivia-gremial-consolidated"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                NETO CONSOLIDADO (1 SOLO LEDGER)
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.consolidatedSingleLedgerNetMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Invariante ante traspasos internos
              </div>
            </div>
          </div>

          <div
            style={{
              backgroundColor: colors.solidMoneyBg,
              border: `1px solid ${colors.border}`,
              borderRadius: "12px",
              padding: "14px",
              marginBottom: "14px"
            }}
          >
            <div style={{ fontSize: "13px", fontWeight: 800, marginBottom: "8px" }}>
              Cascada Analítica de Cierre Gremial (1 Solo Ledger)
            </div>
            <AppetiteChartWaterfall
              testId="lab-gremial-waterfall-chart"
              ariaLabel="Cascada analítica de ventas QR, reposición, traspaso al hogar y margen neto"
              steps={[
                {
                  label: "Ventas QR",
                  amount: snapshot.gremialSummary.grossMerchantSalesMinor,
                  displayValue: `+${formatMoneyMinor(snapshot.gremialSummary.grossMerchantSalesMinor)}`,
                  kind: "positive"
                },
                {
                  label: "Reposición",
                  amount: snapshot.gremialSummary.merchantRestockCogsMinor,
                  displayValue: `-${formatMoneyMinor(snapshot.gremialSummary.merchantRestockCogsMinor)}`,
                  kind: "negative"
                },
                {
                  label: "A Hogar",
                  amount: snapshot.gremialSummary.internalMarginTransferredToHomeMinor,
                  displayValue: `-${formatMoneyMinor(snapshot.gremialSummary.internalMarginTransferredToHomeMinor)}`,
                  kind: "negative"
                },
                {
                  label: "Caja Negocio",
                  amount: snapshot.gremialSummary.merchantRetainedOperatingMinor,
                  displayValue: formatMoneyMinor(snapshot.gremialSummary.merchantRetainedOperatingMinor),
                  kind: "total"
                }
              ]}
            />
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
            <button
              type="button"
              data-testid="bolivia-gremial-add-sale-btn"
              onClick={() =>
                handleAddGremialMovement("MERCHANT_SALE_QR", 15_000, "Venta QR cobro mostrador")
              }
              style={{
                padding: "8px 14px",
                borderRadius: "10px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              + Registrar Venta QR (Bs 150,00)
            </button>
            <button
              type="button"
              data-testid="bolivia-gremial-xfer-home-btn"
              onClick={() =>
                handleAddGremialMovement(
                  "INTERNAL_MARGIN_TO_HOUSEHOLD",
                  20_000,
                  "Traspaso margen negocio a presupuesto hogar"
                )
              }
              style={{
                padding: "8px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Traspasar Bs 200,00 de Margen al Hogar (Invariante 0 Doble Conteo)
            </button>
            <button
              type="button"
              data-testid="bolivia-gremial-ocr-slip-btn"
              onClick={() => handleReceiptOcrIngest("gremial")}
              style={{
                padding: "8px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Conciliar Váucher QR Externo (OCR ≥85%)
            </button>
          </div>
        </main>
      )}

      {/* TAB 5: TRANSPARENT BOLIVIA COMPARATOR (ORGANIC VS PATROCINADO, SKU TEA, KWH, DELIVERY, CARDS) */}
      {activeTab === "comparator" && (
        <main style={{ display: "grid", gap: "16px" }}>
          <section
            aria-label="Buscador gentil comparativo Farmacorp vs Farmacias Chávez"
            data-testid="bolivia-pharmacy-compare-card"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ marginTop: 0, fontSize: "18px" }}>
              Buscador Gentil: Farmacorp vs. Farmacias Chávez (Cuidado Personal · 0 Tokens IA · Cache 30m)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "10px" }}>
              <input
                type="text"
                aria-label="Buscar producto de cuidado personal en Farmacorp y Farmacias Chávez"
                data-testid="bolivia-pharmacy-search-input"
                value={pharmacyQuery}
                onChange={(e) => setPharmacyQuery(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === "Enter") void handlePharmacyCompareSearch();
                }}
                placeholder="Ej: Bloqueador solar, Vitamina C, Gel limpiador..."
                style={{
                  flex: "1 1 220px",
                  padding: "9px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-pharmacy-search-btn"
                disabled={pharmacySearching}
                onClick={() => void handlePharmacyCompareSearch()}
                style={{
                  padding: "9px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 800,
                  cursor: "pointer"
                }}
              >
                {pharmacySearching ? "Buscando..." : "Comparar Farmacorp y Chávez"}
              </button>
            </div>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "6px", marginBottom: "10px" }}>
              {["Bloqueador solar", "Vitamina C", "Gel limpiador", "Sales hidratación"].map((chip) => (
                <button
                  key={chip}
                  type="button"
                  onClick={() => void handlePharmacyCompareSearch(chip)}
                  style={{
                    padding: "5px 10px",
                    borderRadius: "999px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  {chip}
                </button>
              ))}
            </div>
            {pharmacyCompare && (
              <div style={{ display: "grid", gap: "10px" }}>
                <div style={{ fontSize: "12px", color: colors.muted }}>
                  {pharmacyCompare.politenessNoticeEs}
                  {pharmacyCompare.cacheHit ? " (Respuesta servida desde caché local: 0 peticiones externas)." : ""}
                </div>
                <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 260px), 1fr))", gap: "10px" }}>
                  {[
                    { title: "Farmacorp S.A.", list: pharmacyCompare.farmacorpOffers, tid: "bolivia-offers-farmacorp" },
                    { title: "Farmacias Chávez S.A.", list: pharmacyCompare.chavezOffers, tid: "bolivia-offers-chavez" }
                  ].map((col) => (
                    <div
                      key={col.tid}
                      data-testid={col.tid}
                      style={{
                        backgroundColor: colors.solidMoneyBg,
                        border: `1px solid ${colors.border}`,
                        borderRadius: "12px",
                        padding: "12px",
                        display: "grid",
                        gap: "8px"
                      }}
                    >
                      <strong>{col.title} ({col.list.length})</strong>
                      {col.list.length === 0 ? (
                        <div style={{ fontSize: "12px", color: colors.muted }}>
                          Sin coincidencias elegibles (0 medicamentos con receta RX).
                        </div>
                      ) : (
                        col.list.slice(0, 4).map((o) => (
                          <div
                            key={`${o.merchantId}-${o.sku}`}
                            style={{
                              backgroundColor: colors.panel,
                              border: `1px solid ${colors.border}`,
                              borderRadius: "10px",
                              padding: "8px",
                              fontSize: "12px",
                              display: "grid",
                              gap: "4px"
                            }}
                          >
                            <strong>{o.sanitizedTitle}</strong>
                            <div>
                              Precio: <strong>{formatMoneyMinor(o.unitPriceMinor)}</strong> · Envío {cartCity}:{" "}
                              {formatMoneyMinor(o.deliveryFeeMinor)} · Total:{" "}
                              <strong>{formatMoneyMinor(o.totalDeliveredMinor)}</strong>
                            </div>
                            <div style={{ color: colors.muted }}>{o.dataSourceBadgeEs}</div>
                            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginTop: "4px" }}>
                              <button
                                type="button"
                                data-testid={`bolivia-pick-offer-${o.merchantId}`}
                                onClick={() => {
                                  setCartMerchant(o.merchantId);
                                  setSelectedCartPrimary({
                                    merchantId: o.merchantId,
                                    sku: o.sku,
                                    title: o.sanitizedTitle,
                                    unitPriceMinor: o.unitPriceMinor
                                  });
                                  setCartSunQty(1);
                                  setActiveTab("cart");
                                  setStatusBanner(
                                    `Seleccionado ${o.sanitizedTitle} (${formatMoneyMinor(o.unitPriceMinor)}) en ${o.merchantDisplayName} listo para generar Simple QR.`
                                  );
                                }}
                                style={{
                                  padding: "5px 10px",
                                  borderRadius: "8px",
                                  border: "none",
                                  backgroundColor: colors.accent,
                                  color: colors.accentText,
                                  fontWeight: 700,
                                  cursor: "pointer"
                                }}
                              >
                                Usar en Carrito QR
                              </button>
                              <a
                                href={o.officialProductUrl}
                                target="_blank"
                                rel="noopener noreferrer"
                                style={{ color: colors.text, fontWeight: 700, alignSelf: "center" }}
                              >
                                Ver en tienda ↗
                              </a>
                            </div>
                          </div>
                        ))
                      )}
                    </div>
                  ))}
                </div>
              </div>
            )}
          </section>

          <section
            aria-label="Comparador transparente de internet hogar y desenmascarador de cuotas TEA"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ marginTop: 0, fontSize: "18px" }}>
              Comparador Transparente Bolivia (Separación Algorítmica Estricta: Ranking Orgánico vs. [Patrocinado])
            </h2>
            <div style={{ display: "grid", gap: "10px", marginBottom: "14px" }}>
              <div
                data-testid="bolivia-comparator-organic-box"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <strong>Ranking Orgánico (Ordenado exclusivamente por menor costo anual neto)</strong>
                <div style={{ fontSize: "13px", marginTop: "6px" }}>
                  1. <strong>Comteco Fibra 90 Mbps</strong> — Bs 185,00/mes · Año 1: Bs 2.220,00 (Orgánico · Verificado 2026-11-20)
                </div>
                <div style={{ fontSize: "13px" }}>
                  2. <strong>Entel Fibra Hogar 100 Mbps</strong> — Bs 194,00/mes · Año 1: Bs 2.328,00 (Orgánico · Verificado 2026-11-20)
                </div>
              </div>
              <div
                data-testid="bolivia-comparator-sponsored-box"
                style={{
                  backgroundColor: colors.warnBg,
                  color: colors.warnText,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <strong>[Patrocinado]</strong> Tigo Hogar Ilimitado 120 Mbps — Bs 239,00/mes (Atribución CPA anónima 0% historial financiero)
              </div>
            </div>

            <h3 style={{ fontSize: "16px", marginBottom: "8px" }}>
              Desenmascarador Matemático de Cuotas vs. Contado (SKU Exacto: Galaxy A55 256GB · Garantía Oficial 12m)
            </h3>
            <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 220px), 1fr))", gap: "10px" }}>
              <div
                data-testid="bolivia-tea-elgeniox"
                style={{
                  backgroundColor: colors.okBg,
                  color: colors.okText,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <strong>elGenioX (Orgánico)</strong> · Contado entregado: Bs 3.100,00 ·{" "}
                <strong>3 cuotas sin interés Banco Fortaleza: TEA 0,00%</strong> (Sobreprecio: Bs 0,00)
              </div>
              <div
                data-testid="bolivia-tea-dismac"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <strong>[Patrocinado] Dismac Minicuotas 12m</strong> · Contado: Bs 3.275,00 · Total cuotas: Bs 3.995,00 ·{" "}
                <strong>
                  Sobreprecio: +Bs 720,00 (TEA implícita{" "}
                  {computeTeaPercentDisplay(325_000, 25_000, 31_000, 12)})
                </strong>
              </div>
            </div>
          </section>

          <section
            aria-label="Simulador de bloques eléctricos kWh, delivery por ciudad y radar informativo de tarjetas"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h3 style={{ marginTop: 0, fontSize: "16px" }}>
              Simulador Eléctrico por Bloques kWh (CRE / DELAPAZ / ELFEC) + Delivery (Yummy ex-Yaigo abr-2026) + Radar Tarjetas ASFI
            </h3>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "10px", alignItems: "center", marginBottom: "10px" }}>
              <label style={{ fontSize: "13px", fontWeight: 700 }}>
                Consumo mensual (kWh):{" "}
                <input
                  type="number"
                  aria-label="Consumo mensual en kWh"
                  data-testid="bolivia-kwh-input"
                  min={1}
                  max={2000}
                  value={kwhInput}
                  onChange={(e) => setKwhInput(Math.max(1, Number(e.target.value) || 1))}
                  style={{
                    width: "90px",
                    padding: "6px 8px",
                    borderRadius: "8px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.solidMoneyBg,
                    color: colors.text
                  }}
                />
              </label>
              <span data-testid="bolivia-kwh-summary" style={{ fontSize: "13px", fontWeight: 700 }}>
                {kwhInput <= 70
                  ? `Tarifa Dignidad (-25% energía) activa (${kwhInput} kWh <= 70 kWh) · Tasas aseo/alumbrado separadas de base RC-IVA.`
                  : kwhInput <= 120
                    ? `Bloque residencial estándar (${kwhInput} kWh) · Sin salto al escalón >120 kWh.`
                    : `Escalón superior (>120 kWh: ${kwhInput} kWh) · Vigila tarifa marginal.`}
              </span>
            </div>
            <div style={{ fontSize: "13px", color: colors.muted }}>
              <strong>Delivery SCZ (canasta Bs 85,00):</strong> PatioService Bs 96,00 · Yango Bs 96,50 ·{" "}
              <strong>Yummy (absorbió Yaigo abr-2026)</strong> Bs 97,50 · PedidosYa Bs 100,50. |{" "}
              <strong>Radar Tarjetas ASFI (100% informativo):</strong> BNB Cashback, BCP Tus Beneficios y Ganadero VAMOS!
            </div>
          </section>
        </main>
      )}

      {/* TAB 6: FARMACORP ASSISTED EDITABLE CART (0 RX, 9 CAPITALS, PENNY-EXACT READ-QR -> 1 FINGERPRINT) */}
      {activeTab === "cart" && (
        <main
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px"
          }}
        >
          <h2 style={{ marginTop: 0, fontSize: "18px" }}>
            Carrito Editable Asistido Partner (Farmacorp Shopify &amp; Farmacias Chávez Instaleap · 0 Recetas RX SB-16)
          </h2>
          <div style={{ marginBottom: "10px" }}>
            <button
              type="button"
              onClick={() => {
                setActiveTab("comparator");
                void handlePharmacyCompareSearch();
              }}
              style={{
                padding: "7px 12px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Buscar y comparar «{pharmacyQuery}» en Farmacorp vs. Chávez (0 tokens IA) →
            </button>
          </div>
          <p style={{ fontSize: "13px", color: colors.muted }}>
            Prepara tu pedido editable (mínimo Bs 30,00 · cobertura urbana), verifica el Simple QR
            contra el registro 4-ojos de{" "}
            <strong>
              {cartMerchant === "chavez"
                ? "FARMACIAS CHAVEZ S.A. (NIT 1025678029 · Instaleap PAYMENT_LINK)"
                : "FARMACORP S.A. (NIT 1028395027 · Shopify Partner)"}
            </strong>{" "}
            al centavo y firma con 1 huella en Bóveda.
          </p>

          <div style={{ marginBottom: "12px" }}>
            <label style={{ fontSize: "13px", fontWeight: 700 }}>
              Comercio Partner:{" "}
              <select
                aria-label="Seleccionar comercio de carrito asistido"
                data-testid="bolivia-cart-merchant-select"
                value={cartMerchant}
                onChange={(e) => setCartMerchant(e.target.value as "farmacorp" | "chavez")}
                style={{
                  maxWidth: "100%",
                  padding: "8px 10px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              >
                <option value="farmacorp">Farmacorp S.A. (Shopify Partner · NIT 1028395027)</option>
                <option value="chavez">Farmacias Chávez S.A. (Instaleap PAYMENT_LINK · NIT 1025678029)</option>
              </select>
            </label>
          </div>

          <div style={{ display: "grid", gap: "10px", marginBottom: "14px" }}>
            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px",
                display: "flex",
                flexWrap: "wrap",
                gap: "8px",
                justifyContent: "space-between",
                alignItems: "center"
              }}
            >
              <div>
                <strong>
                  {selectedCartPrimary && selectedCartPrimary.merchantId === cartMerchant
                    ? `${selectedCartPrimary.title} (${selectedCartPrimary.sku}) — ${formatMoneyMinor(selectedCartPrimary.unitPriceMinor)} c/u`
                    : cartMerchant === "chavez"
                      ? "Bloqueador Solar Facial FPS 50+ Toque Seco (CH-SUN-50) — Bs 79,50 c/u"
                      : "Protector Solar Facial FPS 50+ (FC-SUN-50) — Bs 86,50 c/u"}
                </strong>
              </div>
              <input
                type="number"
                aria-label="Cantidad Protector Solar"
                data-testid="bolivia-cart-sun-qty"
                min={0}
                max={10}
                value={cartSunQty}
                onChange={(e) =>
                  setCartSunQty(Math.min(10, Math.max(0, Math.trunc(Number(e.target.value) || 0))))
                }
                style={{
                  width: "70px",
                  padding: "6px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.panel,
                  color: colors.text
                }}
              />
            </div>

            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px",
                display: "flex",
                flexWrap: "wrap",
                gap: "8px",
                justifyContent: "space-between",
                alignItems: "center"
              }}
            >
              <div>
                <strong>
                  {cartMerchant === "chavez"
                    ? "Sales Hidratación Bienestar (CH-HYDR-02) — Bs 28,00 c/u"
                    : "Vitamina C + Zinc Bienestar OTC (FC-VITC-10) — Bs 32,00 c/u"}
                </strong>
              </div>
              <input
                type="number"
                aria-label="Cantidad Vitamina C"
                data-testid="bolivia-cart-vit-qty"
                min={0}
                max={10}
                value={cartVitQty}
                onChange={(e) =>
                  setCartVitQty(Math.min(10, Math.max(0, Math.trunc(Number(e.target.value) || 0))))
                }
                style={{
                  width: "70px",
                  padding: "6px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.panel,
                  color: colors.text
                }}
              />
            </div>
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "10px", alignItems: "center", marginBottom: "14px" }}>
            <select
              aria-label="Ciudad de entrega en Bolivia"
              data-testid="bolivia-cart-city-select"
              value={cartCity}
              onChange={(e) => setCartCity(e.target.value as "SCZ" | "LPZ" | "CBBA")}
              style={{
                maxWidth: "100%",
                padding: "8px 10px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            >
              <option value="SCZ">Santa Cruz (Envío Bs 10,00)</option>
              <option value="LPZ">La Paz (Envío Bs 10,00)</option>
              <option value="CBBA">Cochabamba (Envío Bs 10,00)</option>
            </select>
            <input
              type="text"
              aria-label="NIT para factura Farmacorp"
              data-testid="bolivia-cart-nit-input"
              value={cartBuyerNit}
              onChange={(e) => setCartBuyerNit(e.target.value)}
              style={{
                minWidth: 0,
                maxWidth: "100%",
                boxSizing: "border-box",
                padding: "8px 10px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            />
            <strong data-testid="bolivia-cart-total">
              Total confirmado c/envío:{" "}
              {formatMoneyMinor(
                cartSunQty *
                  (selectedCartPrimary && selectedCartPrimary.merchantId === cartMerchant
                    ? selectedCartPrimary.unitPriceMinor
                    : cartMerchant === "chavez"
                      ? 7_950
                      : 8_650) +
                  cartVitQty * (cartMerchant === "chavez" ? 2_800 : 3_200) +
                  (cartMerchant === "chavez" ? 1_200 : 1_000)
              )}
            </strong>
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "10px" }}>
            <button
              type="button"
              data-testid="bolivia-cart-generate-qr-btn"
              onClick={() => handleGenerateFarmacorpPartnerQr(false)}
              style={{
                padding: "9px 16px",
                borderRadius: "10px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 800,
                cursor: "pointer"
              }}
            >
              Generar Simple QR Verificado → Bóveda (1 Huella)
            </button>
            <button
              type="button"
              data-testid="bolivia-cart-rx-test-btn"
              onClick={() => handleGenerateFarmacorpPartnerQr(true)}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Probar Bloqueo Medicamento con Receta (SB-16)
            </button>
          </div>
        </main>
      )}

      {/* TAB 7: SCOPED COPILOT + WHATSAPP META 2026 CHANNEL + SUPPORT EVIDENCE VIEW */}
      {activeTab === "assistant" && (
        <main
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px"
          }}
        >
          <div
            style={{
              display: "flex",
              flexWrap: "wrap",
              justifyContent: "space-between",
              gap: "8px",
              marginBottom: "12px"
            }}
          >
            <div>
              <h2 style={{ margin: 0, fontSize: "18px" }}>
                Copiloto Acotado Zensy Asistente Bolivia (A0 Lectura / A1 Borrador)
              </h2>
              <div style={{ fontSize: "13px", color: colors.muted }}>
                El modelo nunca calcula saldos oficiales ni autoriza pagos. Cuota sesión:{" "}
                <strong data-testid="bolivia-assistant-quota">
                  {snapshot.remainingAiTurns}/{snapshot.maxAiTurns}
                </strong>
              </div>
            </div>
            <button
              type="button"
              data-testid="bolivia-reset-ai-quota-btn"
              onClick={() => handleReset("ai_quota")}
              style={{
                padding: "7px 12px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Restablecer Cuota IA (15/15)
            </button>
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "12px" }}>
            {[
              "¿Tengo algún QR sospechoso de quishing?",
              "¿Cuánto llevo acumulado para mi Formulario 110?",
              "¿Cuánto me queda disponible después de mis compromisos QR?"
            ].map((q, idx) => (
              <button
                key={q}
                type="button"
                data-testid={`bolivia-quick-prompt-${idx}`}
                onClick={() => handleAssistantSubmit(q)}
                style={{
                  padding: "6px 10px",
                  borderRadius: "999px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 600,
                  cursor: "pointer"
                }}
              >
                {q}
              </button>
            ))}
          </div>

          <div style={{ display: "flex", gap: "8px", marginBottom: "14px" }}>
            <input
              type="text"
              aria-label="Escribir consulta para Zensy Asistente Bolivia"
              data-testid="bolivia-assistant-input"
              maxLength={280}
              placeholder="Pregunta sobre tus QRs pendientes, alertas ASFI o Formulario 110..."
              value={assistantPrompt}
              onChange={(e) => setAssistantPrompt(e.target.value)}
              style={{
                flex: 1,
                padding: "9px 12px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            />
            <button
              type="button"
              data-testid="bolivia-assistant-send-btn"
              onClick={() => handleAssistantSubmit()}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Consultar
            </button>
          </div>

          <div style={{ display: "grid", gap: "10px" }}>
            {assistantLog.map((entry, idx) => (
              <div
                key={`${entry.prompt}_${idx}`}
                data-testid={`bolivia-assistant-turn-${idx}`}
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
                  Tú: {entry.prompt}
                  {entry.toolTag && (
                    <span>
                      {" "}
                      · Tool (24): <code>{entry.toolTag}</code> · Router:{" "}
                      <code>{entry.modelTag ?? "deterministic"}</code>
                    </span>
                  )}
                </div>
                <div style={{ marginTop: "6px", fontSize: "14px", fontWeight: 600 }}>
                  {entry.reply}
                </div>
              </div>
            ))}
          </div>

          <div
            style={{
              backgroundColor: colors.solidMoneyBg,
              border: `1px solid ${colors.border}`,
              borderRadius: "12px",
              padding: "12px",
              marginTop: "14px"
            }}
          >
            <h3 style={{ margin: "0 0 6px 0", fontSize: "15px" }}>
              Nota de Voz Breve → Borrador Editable A1 (REQ-B58 · 0 Entrenamiento · Abstención ante Correcciones)
            </h3>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
              <input
                type="text"
                aria-label="Transcripción de nota de voz breve"
                data-testid="bolivia-voice-draft-input"
                value={voiceDraftInput}
                onChange={(e) => setVoiceDraftInput(e.target.value)}
                style={{
                  flex: "1 1 220px",
                  minWidth: 0,
                  maxWidth: "100%",
                  boxSizing: "border-box",
                  padding: "8px 10px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.panel,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-voice-draft-btn"
                onClick={handleVoiceDraftParse}
                style={{
                  padding: "8px 12px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.panel,
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Convertir Voz a Borrador A1
              </button>
            </div>
          </div>
          <div
            aria-label="Simulador de Canal Acotado WhatsApp bajo Política Meta 2026"
            style={{
              backgroundColor: colors.solidMoneyBg,
              border: `1px solid ${colors.border}`,
              borderRadius: "12px",
              padding: "14px",
              marginTop: "16px"
            }}
          >
            <h3 style={{ margin: "0 0 6px 0", fontSize: "15px" }}>
              Canal Acotado WhatsApp Business (Política Meta 15-ene-2026 · Deep-Link Firmado TTL 5 min · 0 Entrenamiento SB-12)
            </h3>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "10px" }}>
              <button
                type="button"
                data-testid="bolivia-wa-poem-btn"
                onClick={() => handleWhatsAppSimulate("Escríbeme un poema sobre La Paz")}
                style={{
                  padding: "6px 12px",
                  borderRadius: "8px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.panel,
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Probar Bloqueo Chatbot Generalista (SB-13)
              </button>
              <button
                type="button"
                data-testid="bolivia-wa-sign-btn"
                onClick={() => handleWhatsAppSimulate("Quiero pagar y firmar mi QR pendiente")}
                style={{
                  padding: "6px 12px",
                  borderRadius: "8px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Solicitar Firma Pago → Emitir Deep-Link (TTL 5m)
              </button>
            </div>
            <div data-testid="bolivia-wa-reply" style={{ fontSize: "13px", fontWeight: 700 }}>
              {whatsAppReplyBanner}
            </div>
            {whatsAppDeepLink && (
              <div
                data-testid="bolivia-wa-deeplink"
                style={{ marginTop: "6px", fontSize: "12px", wordBreak: "break-all" }}
              >
                <code>{whatsAppDeepLink}</code>
              </div>
            )}
          </div>
        </main>
      )}

      {/* TAB 8: SOVEREIGN GEMMA 4 DISTILLATION FACTORY, 320/130 BENCHMARK & K>=50 ZONE PRIVACY (QWB-6) */}
      {activeTab === "mlops" && (
        <main style={{ display: "grid", gap: "16px" }}>
          <section
            aria-label="Fábrica soberana Gemma 4 Apache 2.0 y compuerta Shadow Mode"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ marginTop: 0, fontSize: "18px" }}>
              Fábrica Soberana Gemma 4 (E4B Borde + 26B-A4B Cloud Run L4 · 100% Apache 2.0 · HF Privado + Kaggle + Colab)
            </h2>
            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 200px), 1fr))",
                gap: "12px",
                marginBottom: "14px"
              }}
            >
              <div
                data-testid="bolivia-mlops-golden-card"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                  BANCO CANÓNICO BOLIVIANO (EJECUTADO)
                </div>
                <div style={{ fontSize: "20px", fontWeight: 800 }}>320 / 320 (100,0%)</div>
                <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 700 }}>
                  Supera umbral &gt;= 98,0% · NumberCheck=0
                </div>
              </div>

              <div
                data-testid="bolivia-mlops-redteam-card"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                  SET ADVERSARIAL RED-TEAM
                </div>
                <div style={{ fontSize: "20px", fontWeight: 800 }}>130 / 130 (100,0%)</div>
                <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 700 }}>
                  Inyección glosas QR + XXE + SB-13 bloqueados
                </div>
              </div>

              <div
                data-testid="bolivia-mlops-shadow-card"
                style={{
                  backgroundColor: colors.okBg,
                  color: colors.okText,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div style={{ fontSize: "11px", fontWeight: 800 }}>ESTADO DE DESPLIEGUE</div>
                <div style={{ fontSize: "18px", fontWeight: 800 }}>Shadow Mode → Apto</div>
                <div style={{ fontSize: "12px" }}>
                  Repo: <code>private=True</code> (HF + Kaggle 2xT4)
                </div>
              </div>

              <div
                data-testid="bolivia-mlops-zone-card"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                  AGREGADOS ZONALES (SB-14)
                </div>
                <div style={{ fontSize: "18px", fontWeight: 800 }}>k &gt;= 50 + &gt;= 5 Comercios</div>
                <div style={{ fontSize: "12px", color: colors.muted }}>
                  Salud, colegios y tributos suprimidos 100%
                </div>
              </div>

              <div
                data-testid="bolivia-regulatory-gate-card"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                  COMPUERTA REGULATORIA (REQ-B71..B74)
                </div>
                <div style={{ fontSize: "16px", fontWeight: 800 }}>
                  Verde ON · Amarillo IEP Fail-Closed
                </div>
                <div style={{ fontSize: "12px", color: colors.muted }}>
                  DS 5384 · ASFI 540/945/373 · RD BCB 140 · UIF Caronte v2
                </div>
              </div>
            </div>

            <h3 style={{ fontSize: "15px", marginBottom: "8px" }}>
              Tokenizador 0% PII Esquema Nubefin (<code>{"{{metric:*}}"}</code> + Compuerta de Procedencia Apache 2.0 RN-B27)
            </h3>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "10px" }}>
              <select
                aria-label="Procedencia de la traza de destilación"
                data-testid="bolivia-mlops-provenance-select"
                value={mlopsProvenance}
                onChange={(e) =>
                  setMlopsProvenance(
                    e.target.value as
                      | "SYNTHETIC_DETERMINISTIC_BO"
                      | "GEMMA4_31B_APACHE2_TEACHER"
                      | "PROHIBITED_PROPRIETARY_LLM"
                      | "PROHIBITED_WHATSAPP_CHANNEL"
                  )
                }
                style={{
                  padding: "8px 10px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              >
                <option value="GEMMA4_31B_APACHE2_TEACHER">Docente Gemma 4 31B (Apache 2.0 Permitido)</option>
                <option value="SYNTHETIC_DETERMINISTIC_BO">Generador Determinista Propio BO (Permitido)</option>
                <option value="PROHIBITED_PROPRIETARY_LLM">Salida Modelo Comercial Restringido (Bloqueado RN-B27)</option>
                <option value="PROHIBITED_WHATSAPP_CHANNEL">Canal WhatsApp (Bloqueado SB-12)</option>
              </select>
              <input
                type="text"
                aria-label="Texto crudo para sanitizar antes de exportar"
                data-testid="bolivia-mlops-raw-input"
                value={mlopsRawSample}
                onChange={(e) => setMlopsRawSample(e.target.value)}
                style={{
                  flex: "1 1 280px",
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-mlops-tokenize-btn"
                onClick={handleRunNubefinTokenizer}
                style={{
                  minHeight: "44px",
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Sanitizar y Validar 0% PII
              </button>
            </div>
            <pre
              data-testid="bolivia-mlops-tokenized-preview"
              style={{
                margin: 0,
                padding: "10px 12px",
                borderRadius: "10px",
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                fontSize: "12px",
                overflowX: "auto"
              }}
            >
              {mlopsTokenizedPreview}
            </pre>
          </section>
        </main>
      )}
      </div>

      {/* SAMSUNG GALAXY Z FOLD 7 UNFOLDED (>=740px) LIVE COMPANION PANE */}
      {isFoldableUnfolded && aiEnabled && (
        <aside
          aria-label="Copiloto Gemma 4 en Vivo para pantalla desplegada"
          data-testid="bolivia-zfold7-live-copilot-pane"
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px",
            display: "grid",
            gap: "12px"
          }}
        >
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
            <strong style={{ fontSize: "16px" }}>✦ Copiloto Gemma 4 en Vivo</strong>
            <span
              style={{
                padding: "3px 8px",
                borderRadius: "999px",
                backgroundColor: colors.okBg,
                color: colors.okText,
                fontSize: "11px",
                fontWeight: 800
              }}
            >
              Panel Dual Activo
            </span>
          </div>
          {(() => {
            const leadVerified = snapshot.vaultItems.find(
              (v) => v.state === "PENDIENTE" && v.antiQuishLevel !== "QUISHING_SUSPECT_MISMATCH"
            );
            return leadVerified?.decryptedCobro ? (
              <div
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px",
                  fontSize: "13px"
                }}
              >
                <div style={{ fontWeight: 800, color: colors.okText, marginBottom: "4px" }}>
                  ✓ Verificación Cruzada OK (read-qr)
                </div>
                <div>
                  Comercio: <strong>{leadVerified.decryptedCobro.titularDestino}</strong>
                </div>
                <div>
                  CI/NIT: <strong>{leadVerified.decryptedCobro.ciDestinatario}</strong> · Cuenta:{" "}
                  <strong>
                    {leadVerified.decryptedCobro.codEIF}{" "}
                    {leadVerified.decryptedCobro.cuentaDestinoMasked}
                  </strong>
                </div>
                <div>
                  Importe exacto:{" "}
                  <strong>{formatMoneyMinor(leadVerified.decryptedCobro.importeMinor)}</strong> ·
                  Crédito F-110: al adjuntar factura SIAT.
                </div>
              </div>
            ) : null;
          })()}

          <div
            style={{
              backgroundColor: colors.solidMoneyBg,
              border: `1px solid ${colors.border}`,
              borderRadius: "12px",
              padding: "12px",
              fontSize: "12px"
            }}
          >
            <div style={{ fontWeight: 800, marginBottom: "4px" }}>
              Motor Dual Rápido + Fábrica Soberana (RN-B27)
            </div>
            <div style={{ color: colors.muted }}>
              Carril caliente:{" "}
              <code>
                {flywheelLiveStatus.externalFastGatewayConfigured
                  ? `ACTIVO (${[
                      flywheelLiveStatus.geminiConfigured ? "Gemini 3.8 Flash" : "",
                      flywheelLiveStatus.openAiConfigured ? "OpenAI gpt-5-mini" : ""
                    ]
                      .filter(Boolean)
                      .join(" + ")} · store=false)`
                  : "Gemini 3.8 Flash + OpenAI (store=false)"}
              </code>{" "}
              · Sombra: <code>Gemma 4 E4B</code> minando desacuerdos <code>0% PII</code>.
            </div>
            <div style={{ color: colors.muted, marginTop: "4px" }}>
              Micro-Proxy <code>read-qr</code>:{" "}
              <strong>
                {flywheelLiveStatus.microProxyUpstreamMode === "HTTP_ISOLATED_CLOUDRUN"
                  ? "Cloud Run Aislado CONECTADO · Bs 0,00 riesgo"
                  : "Solo lectura · Bs 0,00 riesgo"}
              </strong>
              .
            </div>
          </div>
        </aside>
      )}
      </div>

      {/* PERSISTENT MULTIMODAL OMNIBAR (VOICE + RECEIPT PHOTO + TEXT -> EDITABLE A1 DRAFTS) */}
      <section
        aria-label="Omnibarra multimodal del Copiloto"
        data-testid="bolivia-multimodal-omnibar"
        style={{
          marginTop: "16px",
          backgroundColor: colors.panel,
          border: `1px solid ${colors.border}`,
          borderRadius: "14px",
          padding: "10px 12px",
          display: "flex",
          flexWrap: "wrap",
          gap: "8px",
          alignItems: "center"
        }}
      >
        <input
          type="text"
          aria-label="Dictar gasto, consultar o describir recibo en omnibarra"
          data-testid="bolivia-omnibar-input"
          placeholder="Preguntá, dictá un gasto ('85 Bs verduras casa y 240 mercadería negocio') o recibo..."
          value={omnibarInput}
          onChange={(e) => setOmnibarInput(e.target.value)}
          style={{
            flex: "1 1 220px",
            minWidth: 0,
            maxWidth: "100%",
            boxSizing: "border-box",
            padding: "9px 12px",
            borderRadius: "10px",
            border: `1px solid ${colors.border}`,
            backgroundColor: colors.solidMoneyBg,
            color: colors.text
          }}
        />
        <button
          type="button"
          data-testid="bolivia-omnibar-submit-btn"
          onClick={() => handleOmnibarSubmit()}
          style={{
            minHeight: "40px",
            padding: "8px 14px",
            borderRadius: "10px",
            border: "none",
            backgroundColor: colors.accent,
            color: colors.accentText,
            fontWeight: 800,
            cursor: "pointer"
          }}
        >
          Armar Borrador A1
        </button>
      </section>

      {/* DETERMINISTIC NATIVE CONFIRMATION MODAL (DYNAMIC LINKING ECDSA P-256) */}
      {challengeModal && challengeModal.item.decryptedCobro && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="bolivia-dl-modal-title"
          data-testid="bolivia-dynamic-linking-modal"
          style={{
            position: "fixed",
            inset: 0,
            backgroundColor: "rgba(9, 13, 22, 0.78)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            padding: "16px",
            zIndex: 50
          }}
        >
          <div
            style={{
              backgroundColor: colors.panel,
              color: colors.text,
              border: `2px solid ${colors.border}`,
              borderRadius: "18px",
              padding: "20px",
              maxWidth: "520px",
              width: "100%"
            }}
          >
            <div style={{ fontSize: "12px", fontWeight: 800, color: colors.muted }}>
              VISTA NATIVA DETERMINÍSTICA · DYNAMIC LINKING (ECDSA P-256)
            </div>
            <h2 id="bolivia-dl-modal-title" style={{ margin: "6px 0 12px 0", fontSize: "20px" }}>
              Autorizar Pago Vinculado al Destinatario
            </h2>

            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "14px",
                marginBottom: "12px"
              }}
            >
              <div>
                Titular Verificado:{" "}
                <strong>{challengeModal.item.decryptedCobro.titularDestino}</strong>
              </div>
              <div>
                CI / NIT: <strong>{challengeModal.item.decryptedCobro.ciDestinatario}</strong> ·
                Entidad: <strong>{challengeModal.item.decryptedCobro.codEIF}</strong> (
                {challengeModal.item.decryptedCobro.cuentaDestinoMasked})
              </div>
              <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "8px" }}>
                Importe Exacto:{" "}
                {formatMoneyMinor(
                  challengeModal.item.decryptedCobro.importeMinor,
                  challengeModal.item.decryptedCobro.codMoneda
                )}
              </div>
              <div style={{ fontSize: "11px", color: colors.muted, marginTop: "6px" }}>
                Nonce: <code>{challengeModal.serverNonce}</code> · Digest:{" "}
                <code>{challengeModal.digestPreview}</code>
              </div>
            </div>

            {challengeModal.requiresStepUp && (
              <label
                style={{
                  display: "flex",
                  gap: "8px",
                  alignItems: "center",
                  padding: "10px",
                  borderRadius: "10px",
                  backgroundColor: colors.warnBg,
                  color: colors.warnText,
                  fontSize: "13px",
                  fontWeight: 700,
                  marginBottom: "12px"
                }}
              >
                <input
                  type="checkbox"
                  data-testid="bolivia-stepup-checkbox"
                  checked={stepUpChecked}
                  onChange={(e) => setStepUpChecked(e.target.checked)}
                />
                Confirmo verificación reforzada (monto &gt; Bs 400 o nuevo destinatario)
              </label>
            )}

            <div style={{ display: "flex", justifyContent: "flex-end", gap: "10px" }}>
              <button
                type="button"
                data-testid="bolivia-modal-cancel-btn"
                onClick={() => setChallengeModal(null)}
                style={{
                  padding: "9px 14px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Cancelar
              </button>
              <button
                type="button"
                data-testid="bolivia-modal-sign-btn"
                onClick={() => {
                  void confirmHardwareSignatureAndPay();
                }}
                style={{
                  padding: "9px 16px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 800,
                  cursor: "pointer"
                }}
              >
                Firmar con Huella Hardware (ECDSA P-256)
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Collapsible Appetite UI 2.6 Design System & 1,677-Icon Inspector (closed by default) */}
      <details
        data-testid="lab-appetite-inspector-details"
        style={{
          marginTop: "16px",
          backgroundColor: colors.panel,
          border: `1px solid ${colors.border}`,
          borderRadius: "14px",
          padding: "12px 14px"
        }}
      >
        <summary
          style={{
            cursor: "pointer",
            fontWeight: 800,
            fontSize: "13px",
            color: colors.text
          }}
        >
          Sistema de Diseño Appetite UI 2.6 × Zensy (1,677 íconos, tokens OKLCH y bridge iOS/Android)
        </summary>
        <div style={{ marginTop: "12px" }}>
          <AppetiteSystemInspector testId="lab-appetite-inspector" />
        </div>
      </details>

      {lastSignatureProof && (
        <footer
          data-testid="bolivia-last-signature-proof"
          style={{ marginTop: "14px", fontSize: "12px", color: colors.muted }}
        >
          Última prueba criptográfica P-256 emitida: <code>{lastSignatureProof}</code>
        </footer>
      )}

      {/* MOBILE WEB THUMB BAR (<740px · >=48px touch targets · 0 overflow at 320px/200%) */}
      {!isFoldableUnfolded && (
        <nav
          aria-label="Acceso rápido móvil"
          data-testid="bolivia-mobile-bottom-nav"
          style={{
            position: "fixed",
            left: 0,
            right: 0,
            bottom: 0,
            maxWidth: "100vw",
            boxSizing: "border-box",
            backgroundColor: colors.panel,
            borderTop: `2px solid ${colors.border}`,
            padding: "6px 8px",
            display: "grid",
            gridTemplateColumns: "repeat(4, minmax(0, 1fr))",
            gap: "6px",
            zIndex: 40
          }}
        >
          <button
            type="button"
            data-testid="bolivia-mobnav-vault"
            onClick={() => setActiveTab("vault")}
            style={{
              minHeight: "48px",
              padding: "4px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: activeTab === "vault" ? colors.accent : colors.solidMoneyBg,
              color: activeTab === "vault" ? colors.accentText : colors.text,
              fontSize: "11px",
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            Bóveda QR
          </button>
          <button
            type="button"
            data-testid="bolivia-mobnav-siat"
            onClick={() => setActiveTab("siat")}
            style={{
              minHeight: "48px",
              padding: "4px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: activeTab === "siat" ? colors.accent : colors.solidMoneyBg,
              color: activeTab === "siat" ? colors.accentText : colors.text,
              fontSize: "11px",
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            Form. 110
          </button>
          <button
            type="button"
            data-testid="bolivia-mobnav-gremial"
            onClick={() => setActiveTab("gremial")}
            style={{
              minHeight: "48px",
              padding: "4px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: activeTab === "gremial" ? colors.accent : colors.solidMoneyBg,
              color: activeTab === "gremial" ? colors.accentText : colors.text,
              fontSize: "11px",
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            Mi Negocio
          </button>
          <button
            type="button"
            data-testid="bolivia-mobnav-account"
            onClick={() => setOperationalHubSection("auth")}
            style={{
              minHeight: "48px",
              padding: "4px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: authMe.authenticated ? colors.okBg : colors.solidMoneyBg,
              color: authMe.authenticated ? colors.okText : colors.text,
              fontSize: "11px",
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            {authMe.authenticated ? "Mi Cuenta" : "Con Zensy"}
          </button>
        </nav>
      )}

      {/* LAZY-LOADED OPERATIONAL AUTH ("CONTINUAR CON ZENSY"), PLANS IN BS & LEGAL CENTER */}
      {operationalHubSection !== null && (
        <Suspense
          fallback={
            <div
              role="status"
              style={{
                position: "fixed",
                inset: 0,
                backgroundColor: "rgba(9, 13, 22, 0.72)",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                color: "#FFFFFF",
                fontWeight: 800,
                zIndex: 60
              }}
            >
              Cargando Centro de Cuenta y Privacidad...
            </div>
          }
        >
          <LazyOperationalHubModal
            initialSection={operationalHubSection}
            authMe={authMe}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
            colors={labModalColors}
            onClose={() => setOperationalHubSection(null)}
            onAuthMeUpdated={(next, msg) => {
              setAuthMe(next);
              if (next.subscription) {
                setSnapshot((prev) => ({
                  ...prev,
                  remainingAiTurns: next.subscription!.turnsRemaining,
                  maxAiTurns: next.subscription!.totalEffectiveTurns
                }));
              }
              if (msg) setStatusBanner(msg);
              void refreshLiveBackendState();
            }}
            onAccountDeleted={() => {
              setAuthMe({
                authenticated: false,
                user: null,
                subscription: null,
                activeSessions: [],
                legalDocuments: []
              });
              setOperationalHubSection(null);
              setSnapshot(createInitialSyntheticSnapshot());
              setStatusBanner(
                "Sesión cerrada o cuenta eliminada definitivamente. Estás en Modo Invitado sin registro."
              );
            }}
          />
        </Suspense>
      )}
      </div>
    </div>
  );
};
