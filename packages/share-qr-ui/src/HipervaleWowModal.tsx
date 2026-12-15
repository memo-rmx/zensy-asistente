import React, { useCallback, useEffect, useRef, useState } from "react";
import { formatMoneyMinor } from "./types";

export interface HipervaleLineUi {
  sku: string;
  title: string;
  quantity: number;
  unitPriceMinor: number;
  lineSubtotalMinor: number;
  aisleLabelEs: string;
  addedAsVoucherFiller?: boolean;
}

export interface HipervaleOptimizationUi {
  voucherFaceBob: number;
  voucherMinor: number;
  initialSubtotalMinor: number;
  optimizedSubtotalMinor: number;
  coveredByVoucherMinor: number;
  extraQrDifferenceMinor: number;
  unusedForfeitedMinor: number;
  utilizationBps: number;
  lines: HipervaleLineUi[];
  addedSuggestions: HipervaleLineUi[];
  strategyHeadlineEs: string;
  singleUseRuleNoticeEs: string;
}

export interface HipervaleIssuedUi {
  voucherId: string;
  mode: string;
  labelSuffix: string;
  beneficiaryName: string;
  senderName: string;
  city: string;
  branchLabelEs: string;
  faceValueBob: number;
  faceValueMinor: number;
  estimatedUsdFormatted: string;
  maskedCodeDisplay: string;
  barcodeSvg: string;
  code128Checksum: number;
  sandboxDemoWatermark: boolean;
  viewerToken: string;
  viewerPath: string;
  whatsappZeroAppShareUrl: string;
  status: string;
  issuedAtBotIso: string;
  openedByBeneficiaryAtBotIso?: string | null;
  aisleChecklist: HipervaleLineUi[];
  singleUseNoticeEs: string;
}

export interface HipervaleModalColors {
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

export interface HipervaleWowModalProps {
  open: boolean;
  onClose: () => void;
  city: string;
  cityLabel: string;
  initialLines: HipervaleLineUi[];
  initialTab?: "optimize" | "issue" | "viewer";
  publicViewerToken?: string;
  colors: HipervaleModalColors;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  isMobile: boolean;
}

// Offline/local fallback Code 128 Subset B SVG generator (identical ISO/IEC 15417 algorithm)
const C128_FALLBACK_PATTERNS = [
  "212222","222122","222221","121223","121322","131222","122213","122312","132212","221213",
  "221312","231212","112232","122132","122231","113222","123122","123221","223211","221132",
  "221231","213212","223112","312131","311222","321122","321221","312212","322112","322211",
  "212123","212321","232121","111323","131123","131321","112313","132113","132311","211313",
  "231113","231311","112133","112331","132131","113123","113321","133121","313121","211331",
  "231131","213113","213311","213131","311123","311321","331121","312113","312311","332111",
  "314111","221411","431111","111224","111422","121124","121421","141122","141221","112214",
  "112412","122114","122411","142112","142211","241211","221114","413111","241112","134111",
  "111242","121142","121241","114212","124112","124211","411212","421112","421211","212141",
  "214121","412121","111143","111341","131141","114113","114311","411113","411311","113141",
  "114131","311141","411131","211412","211214","211232","2331112"
];

function buildOfflineCode128BSvg(codeText: string): { svg: string; checksum: number } {
  let sum = 104;
  const syms: number[] = [104];
  for (let i = 0; i < codeText.length; i++) {
    const val = codeText.charCodeAt(i) - 32;
    syms.push(val);
    sum += (i + 1) * val;
  }
  const checksum = sum % 103;
  syms.push(checksum, 106);
  const quiet = 10;
  let totalMod = quiet * 2;
  for (const s of syms) {
    const p = C128_FALLBACK_PATTERNS[s] ?? "212222";
    for (let k = 0; k < p.length; k++) totalMod += Number(p[k]);
  }
  const mw = 2;
  const bh = 90;
  const w = totalMod * mw;
  const h = bh + 44;
  let cursor = quiet;
  let rects = "";
  for (const s of syms) {
    const p = C128_FALLBACK_PATTERNS[s] ?? "212222";
    for (let k = 0; k < p.length; k++) {
      const m = Number(p[k]);
      if (k % 2 === 0) {
        rects += `<rect x="${cursor * mw}" y="8" width="${m * mw}" height="${bh}" fill="#000000"/>`;
      }
      cursor += m;
    }
  }
  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="Código de barras Code 128B Hipervale">` +
    `<rect width="${w}" height="${h}" fill="#FFFFFF"/>${rects}` +
    `<rect x="8" y="${bh + 14}" width="${w - 16}" height="22" rx="4" fill="#FEF3C7" stroke="#B45309" stroke-width="1"/>` +
    `<text x="${Math.floor(w / 2)}" y="${bh + 29}" text-anchor="middle" font-family="monospace" font-size="11" font-weight="700" fill="#92400E">DEMO / NO VALIDO EN CAJA · ${codeText}</text>` +
    `</svg>`;
  return { svg, checksum };
}

const DEFAULT_DEMO_LINES: HipervaleLineUi[] = [
  { sku: "HMX-CC-2L", title: "Coca-Cola Sabor Original 2 L", quantity: 4, unitPriceMinor: 1_350, lineSubtotalMinor: 5_400, aisleLabelEs: "Pasillo 2 · Bebidas" },
  { sku: "HMX-PEP-BLK-2L", title: "Pepsi Black Sin Azúcar 2 L", quantity: 3, unitPriceMinor: 1_100, lineSubtotalMinor: 3_300, aisleLabelEs: "Pasillo 2 · Bebidas" },
  { sku: "HMX-CAR-1KG", title: "Corte Parrillero Punta de S 1 kg", quantity: 2, unitPriceMinor: 6_800, lineSubtotalMinor: 13_600, aisleLabelEs: "Pasillo 5 · Carnicería" }
];

const HipervaleWowModal: React.FC<HipervaleWowModalProps> = ({
  open,
  onClose,
  city,
  cityLabel,
  initialLines,
  initialTab = "optimize",
  publicViewerToken,
  colors,
  apiBaseUrl,
  sandboxBearerToken,
  isMobile
}) => {
  const [tab, setTab] = useState<"optimize" | "issue">(initialTab === "issue" || initialTab === "viewer" ? "issue" : "optimize");
  const [voucherFaceBob, setVoucherFaceBob] = useState<number>(350);
  const [issueMode, setIssueMode] = useState<"B2C_FAMILY_DIASPORA" | "B2B_CORPORATE_BONO">("B2C_FAMILY_DIASPORA");
  const [beneficiaryName, setBeneficiaryName] = useState<string>("Mamá en Santa Cruz");
  const [senderName, setSenderName] = useState<string>("Guillermo (Zensy)");
  const [busy, setBusy] = useState(false);
  const [optResult, setOptResult] = useState<HipervaleOptimizationUi | null>(null);
  const [issuedCard, setIssuedCard] = useState<HipervaleIssuedUi | null>(null);
  const [cashierFullscreen, setCashierFullscreen] = useState(false);
  const [checkedSkus, setCheckedSkus] = useState<Record<string, boolean>>({});
  const [statusNotice, setStatusNotice] = useState<string>("");
  const closeBtnRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const effectiveLines = initialLines.length > 0 ? initialLines : DEFAULT_DEMO_LINES;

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

  const runOptimize = useCallback(async () => {
    setBusy(true);
    setStatusNotice("");
    try {
      const safeBob = Math.max(50, Math.min(10_000, Math.round(voucherFaceBob)));
      const res = await apiCall<HipervaleOptimizationUi>("/api/bolivia/v1/hipervale/optimize-basket", "POST", {
        city,
        voucherFaceBob: safeBob,
        lines: effectiveLines
      });
      if (res) {
        setOptResult(res);
        return;
      }
      // Offline deterministic fallback for Vite/Playwright standalone preview
      const vMinor = safeBob * 100;
      const initSub = effectiveLines.reduce((acc, l) => acc + l.lineSubtotalMinor, 0);
      if (initSub >= vMinor) {
        setOptResult({
          voucherFaceBob: safeBob,
          voucherMinor: vMinor,
          initialSubtotalMinor: initSub,
          optimizedSubtotalMinor: initSub,
          coveredByVoucherMinor: vMinor,
          extraQrDifferenceMinor: initSub - vMinor,
          unusedForfeitedMinor: 0,
          utilizationBps: 10_000,
          lines: effectiveLines,
          addedSuggestions: [],
          strategyHeadlineEs: `Aprovechas el 100% de tu Hipervale (Bs ${safeBob}) y pagas solo ${formatMoneyMinor(initSub - vMinor)} adicionales por QR $imple.`,
          singleUseRuleNoticeEs: "El Hipervale es de un solo uso y no devuelve cambio en efectivo."
        });
      } else {
        const fillers: HipervaleLineUi[] = [
          { sku: "HMX-ARR-5KG", title: "Arroz Grano de Oro Caisy 5 kg", quantity: 1, unitPriceMinor: 4_950, lineSubtotalMinor: 4_950, aisleLabelEs: "Pasillo 1 · Despensa", addedAsVoucherFiller: true },
          { sku: "HMX-ACE-2L", title: "Aceite Vegetal Fino 2 L", quantity: 1, unitPriceMinor: 2_980, lineSubtotalMinor: 2_980, aisleLabelEs: "Pasillo 1 · Despensa", addedAsVoucherFiller: true },
          { sku: "HMX-CAF-170", title: "Café Instantáneo Nescafé 170 g", quantity: 1, unitPriceMinor: 4_350, lineSubtotalMinor: 4_350, aisleLabelEs: "Pasillo 3 · Desayunos", addedAsVoucherFiller: true }
        ].filter((_, idx) => idx === 0 || initSub + 4_950 < vMinor);
        let running = initSub;
        const kept: HipervaleLineUi[] = [];
        for (const f of fillers) {
          if (running + f.lineSubtotalMinor <= vMinor) {
            kept.push(f);
            running += f.lineSubtotalMinor;
          }
        }
        const util = Math.min(10_000, Math.round((running * 10_000) / vMinor));
        setOptResult({
          voucherFaceBob: safeBob,
          voucherMinor: vMinor,
          initialSubtotalMinor: initSub,
          optimizedSubtotalMinor: running,
          coveredByVoucherMinor: running,
          extraQrDifferenceMinor: 0,
          unusedForfeitedMinor: Math.max(0, vMinor - running),
          utilizationBps: util,
          lines: [...effectiveLines, ...kept],
          addedSuggestions: kept,
          strategyHeadlineEs: `Exprimiste el ${(util / 100).toFixed(2).replace(".", ",")}% de tu Hipervale de Bs ${safeBob} agregando ${kept.length} básico(s) de Hipermaxi.`,
          singleUseRuleNoticeEs: "El Hipervale es de un solo uso y no devuelve cambio en efectivo."
        });
      }
    } finally {
      setBusy(false);
    }
  }, [apiCall, city, effectiveLines, voucherFaceBob]);

  const runIssueVoucher = useCallback(async () => {
    setBusy(true);
    setStatusNotice("");
    try {
      const minBob = issueMode === "B2B_CORPORATE_BONO" ? 50 : 300;
      const safeBob = Math.max(minBob, Math.min(10_000, Math.round(voucherFaceBob)));
      const checklist = optResult?.lines ?? effectiveLines;
      const res = await apiCall<HipervaleIssuedUi>("/api/bolivia/v1/hipervale/issue-from-basket", "POST", {
        mode: issueMode,
        city,
        faceValueBob: safeBob,
        beneficiaryName,
        senderName,
        splitCount: 1,
        aisleChecklist: checklist
      });
      if (res) {
        setIssuedCard(res);
        setTab("issue");
        return;
      }
      // Offline deterministic fallback with real ISO Code 128B SVG
      const { svg, checksum } = buildOfflineCode128BSvg("ZHV-2026-0001");
      const nowIso = new Date().toISOString();
      const waText = encodeURIComponent(
        `Hola ${beneficiaryName}! ${senderName} te envió un Hipervale Digital Hipermaxi × Zensy por Bs ${safeBob} (Vale 1/1) sin descargar app.`
      );
      setIssuedCard({
        voucherId: "hv_demo_0001",
        mode: issueMode,
        labelSuffix: "(Vale 1/1)",
        beneficiaryName,
        senderName,
        city,
        branchLabelEs: `Hipermaxi ${cityLabel}`,
        faceValueBob: safeBob,
        faceValueMinor: safeBob * 100,
        estimatedUsdFormatted: `USD ${((safeBob * 100) / 696).toFixed(2)}`,
        maskedCodeDisplay: "****0001",
        barcodeSvg: svg,
        code128Checksum: checksum,
        sandboxDemoWatermark: true,
        viewerToken: "hv_demo_0001.demo.sig",
        viewerPath: "/hipervale?token=hv_demo_0001.demo.sig",
        whatsappZeroAppShareUrl: `https://wa.me/?text=${waText}`,
        status: "EMITIDO_EN_ESPERA",
        issuedAtBotIso: nowIso,
        openedByBeneficiaryAtBotIso: null,
        aisleChecklist: checklist,
        singleUseNoticeEs: "Presenta este código de barras en caja Hipermaxi (Modo Caja Pantalla Completa)."
      });
      setTab("issue");
    } finally {
      setBusy(false);
    }
  }, [apiCall, beneficiaryName, city, cityLabel, effectiveLines, issueMode, optResult, senderName, voucherFaceBob]);

  const simulateBeneficiaryOpen = useCallback(
    async (tokenOverride?: string) => {
      const tok = tokenOverride ?? issuedCard?.viewerToken;
      if (!tok) return;
      setBusy(true);
      try {
        const viewed = await apiCall<{
          valid: boolean;
          voucherId: string;
          mode: string;
          labelSuffix: string;
          beneficiaryName: string;
          senderName: string;
          branchLabelEs: string;
          faceValueBob: number;
          faceValueMinor: number;
          maskedCodeDisplay: string;
          barcodeSvg: string;
          sandboxDemoWatermark: boolean;
          status: string;
          issuedAtBotIso: string;
          openedByBeneficiaryAtBotIso: string;
          aisleChecklist: HipervaleLineUi[];
        }>(`/api/bolivia/v1/hipervale/view?token=${encodeURIComponent(tok)}`, "GET");

        if (viewed && viewed.valid) {
          setIssuedCard((prev) => ({
            voucherId: viewed.voucherId,
            mode: viewed.mode,
            labelSuffix: viewed.labelSuffix,
            beneficiaryName: viewed.beneficiaryName,
            senderName: viewed.senderName,
            city,
            branchLabelEs: viewed.branchLabelEs,
            faceValueBob: viewed.faceValueBob,
            faceValueMinor: viewed.faceValueMinor,
            estimatedUsdFormatted: `USD ${(viewed.faceValueMinor / 696).toFixed(2)}`,
            maskedCodeDisplay: viewed.maskedCodeDisplay,
            barcodeSvg: viewed.barcodeSvg,
            code128Checksum: prev?.code128Checksum ?? 59,
            sandboxDemoWatermark: viewed.sandboxDemoWatermark,
            viewerToken: tok,
            viewerPath: `/hipervale?token=${tok}`,
            whatsappZeroAppShareUrl: prev?.whatsappZeroAppShareUrl ?? "https://wa.me/",
            status: viewed.status,
            issuedAtBotIso: viewed.issuedAtBotIso,
            openedByBeneficiaryAtBotIso: viewed.openedByBeneficiaryAtBotIso,
            aisleChecklist: viewed.aisleChecklist,
            singleUseNoticeEs: "Presenta este código de barras Code 128B en caja Hipermaxi."
          }));
          setStatusNotice(`Confirmación de lectura en vivo: ABIERTO_POR_BENEFICIARIO (${viewed.openedByBeneficiaryAtBotIso}).`);
          return;
        }
        // Offline fallback read receipt
        const botNow = new Date().toISOString().replace("Z", "-04:00");
        setIssuedCard((prev) =>
          prev
            ? { ...prev, status: "ABIERTO_POR_BENEFICIARIO", openedByBeneficiaryAtBotIso: botNow }
            : prev
        );
        setStatusNotice(`Confirmación de lectura en vivo: ABIERTO_POR_BENEFICIARIO (${botNow}).`);
      } finally {
        setBusy(false);
      }
    },
    [apiCall, city, issuedCard?.viewerToken]
  );

  useEffect(() => {
    if (!open) {
      setOptResult(null);
      setIssuedCard(null);
      setCashierFullscreen(false);
      setStatusNotice("");
      if (previousFocusRef.current) {
        previousFocusRef.current.focus();
        previousFocusRef.current = null;
      }
      return;
    }
    previousFocusRef.current = document.activeElement as HTMLElement | null;
    window.setTimeout(() => closeBtnRef.current?.focus(), 0);
    if (publicViewerToken) {
      setTab("issue");
      void simulateBeneficiaryOpen(publicViewerToken);
    } else {
      void runOptimize();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, publicViewerToken]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onClose]);

  if (!open) return null;

  const inputStyle: React.CSSProperties = {
    width: "100%",
    minHeight: "42px",
    padding: "8px 10px",
    borderRadius: "10px",
    border: `${colors.borderWidth} solid ${colors.border}`,
    backgroundColor: colors.solidMoneyBg,
    color: colors.text,
    fontSize: "14px"
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="hipervale-modal-title"
      data-testid="hipervale-wow-modal"
      style={{
        position: "fixed",
        inset: 0,
        zIndex: 90,
        backgroundColor: "rgba(15, 23, 42, 0.72)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: cashierFullscreen ? "0" : isMobile ? "10px" : "24px",
        overflowY: "auto"
      }}
    >
      <div
        style={{
          width: "100%",
          maxWidth: cashierFullscreen ? "100vw" : "680px",
          minHeight: cashierFullscreen ? "100vh" : "auto",
          maxHeight: cashierFullscreen ? "100vh" : "92vh",
          overflowY: "auto",
          backgroundColor: cashierFullscreen ? "#FFFFFF" : colors.panel,
          color: cashierFullscreen ? "#0F172A" : colors.text,
          borderRadius: cashierFullscreen ? "0" : "18px",
          border: cashierFullscreen ? "none" : `${colors.borderWidth} solid ${colors.border}`,
          padding: isMobile ? "16px" : "22px",
          display: "flex",
          flexDirection: "column",
          gap: "14px"
        }}
      >
        {/* Co-Branded Header */}
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "12px" }}>
          <div>
            <div style={{ display: "inline-flex", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
              <span
                style={{
                  backgroundColor: "#991B1B",
                  color: "#FFFFFF",
                  padding: "3px 9px",
                  borderRadius: "999px",
                  fontSize: "11px",
                  fontWeight: 800
                }}
              >
                HIPERMAXI × ZENSY
              </span>
              <span
                style={{
                  backgroundColor: colors.warnBg,
                  color: colors.warnText,
                  padding: "3px 9px",
                  borderRadius: "999px",
                  fontSize: "11px",
                  fontWeight: 800
                }}
              >
                MODO SANDBOX · DEMO
              </span>
            </div>
            <h2 id="hipervale-modal-title" style={{ margin: "6px 0 0", fontSize: "19px", fontWeight: 800 }}>
              {cashierFullscreen ? "Modo Caja Hipermaxi — Código de Barras Láser" : "Hipervale Digital Inteligente"}
            </h2>
            <p style={{ margin: "3px 0 0", fontSize: "13px", color: cashierFullscreen ? "#334155" : colors.muted }}>
              {cashierFullscreen
                ? "Sube el brillo al máximo y muestra el código Code 128B al cajero."
                : "Exprime tu vale de un solo uso al 100% o envía un Hipervale Zero-App por WhatsApp."}
            </p>
          </div>
          <button
            ref={closeBtnRef}
            type="button"
            data-testid="hipervale-close-btn"
            aria-label="Cerrar Hipervale"
            onClick={() => {
              setCashierFullscreen(false);
              onClose();
            }}
            style={{
              minHeight: "40px",
              minWidth: "40px",
              borderRadius: "10px",
              border: `${colors.borderWidth} solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            ✕
          </button>
        </div>

        {/* Mode Switcher Tabs (hidden in cashier fullscreen) */}
        {!cashierFullscreen && (
          <div style={{ display: "flex", gap: "8px", flexWrap: "wrap" }}>
            <button
              type="button"
              data-testid="hipervale-tab-optimize"
              onClick={() => setTab("optimize")}
              style={{
                minHeight: "40px",
                padding: "7px 14px",
                borderRadius: "999px",
                border: `${colors.borderWidth} solid ${tab === "optimize" ? colors.accent : colors.border}`,
                backgroundColor: tab === "optimize" ? colors.accent : colors.solidMoneyBg,
                color: tab === "optimize" ? colors.accentText : colors.text,
                fontWeight: 700,
                fontSize: "13px",
                cursor: "pointer"
              }}
            >
              1. Exprimir mi Vale (95–100%)
            </button>
            <button
              type="button"
              data-testid="hipervale-tab-issue"
              onClick={() => setTab("issue")}
              style={{
                minHeight: "40px",
                padding: "7px 14px",
                borderRadius: "999px",
                border: `${colors.borderWidth} solid ${tab === "issue" ? colors.accent : colors.border}`,
                backgroundColor: tab === "issue" ? colors.accent : colors.solidMoneyBg,
                color: tab === "issue" ? colors.accentText : colors.text,
                fontWeight: 700,
                fontSize: "13px",
                cursor: "pointer"
              }}
            >
              2. Emitir Hipervale + Código de Barras
            </button>
          </div>
        )}

        {/* TAB 1: WOW FLOW A — KNAPSACK OPTIMIZER */}
        {tab === "optimize" && !cashierFullscreen && (
          <div data-testid="hipervale-optimize-section" style={{ display: "flex", flexDirection: "column", gap: "12px" }}>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "10px", alignItems: "flex-end" }}>
              <label style={{ flex: "1 1 180px", fontSize: "13px", fontWeight: 700 }}>
                Valor entero de tu Hipervale (Bs)
                <input
                  type="number"
                  data-testid="hipervale-face-input"
                  min={50}
                  max={10000}
                  step={10}
                  value={voucherFaceBob}
                  onChange={(e) => setVoucherFaceBob(Number(e.target.value))}
                  style={{ ...inputStyle, marginTop: "4px" }}
                />
              </label>
              <button
                type="button"
                data-testid="hipervale-run-optimize-btn"
                disabled={busy}
                onClick={() => void runOptimize()}
                style={{
                  minHeight: "42px",
                  padding: "8px 16px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  fontSize: "13px",
                  cursor: "pointer"
                }}
              >
                {busy ? "Optimizando..." : "Exprimir mi Vale al 100%"}
              </button>
            </div>

            {optResult && (
              <div
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `${colors.borderWidth} solid ${colors.border}`,
                  borderRadius: "14px",
                  padding: "14px",
                  display: "flex",
                  flexDirection: "column",
                  gap: "10px"
                }}
              >
                <div style={{ fontWeight: 800, fontSize: "15px", color: colors.okText }} data-testid="hipervale-opt-headline">
                  {optResult.strategyHeadlineEs}
                </div>
                <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr 1fr" : "repeat(4, 1fr)", gap: "8px" }}>
                  <div style={{ backgroundColor: colors.subtleBg, padding: "8px", borderRadius: "10px" }}>
                    <div style={{ fontSize: "11px", color: colors.muted }}>Aprovechamiento</div>
                    <div style={{ fontSize: "16px", fontWeight: 800 }}>{(optResult.utilizationBps / 100).toFixed(1)}%</div>
                  </div>
                  <div style={{ backgroundColor: colors.subtleBg, padding: "8px", borderRadius: "10px" }}>
                    <div style={{ fontSize: "11px", color: colors.muted }}>Cubierto por Vale</div>
                    <div style={{ fontSize: "16px", fontWeight: 800 }}>{formatMoneyMinor(optResult.coveredByVoucherMinor)}</div>
                  </div>
                  <div style={{ backgroundColor: colors.subtleBg, padding: "8px", borderRadius: "10px" }}>
                    <div style={{ fontSize: "11px", color: colors.muted }}>Diferencia QR $imple</div>
                    <div style={{ fontSize: "16px", fontWeight: 800 }}>{formatMoneyMinor(optResult.extraQrDifferenceMinor)}</div>
                  </div>
                  <div style={{ backgroundColor: colors.subtleBg, padding: "8px", borderRadius: "10px" }}>
                    <div style={{ fontSize: "11px", color: colors.muted }}>Saldo sin usar</div>
                    <div style={{ fontSize: "16px", fontWeight: 800 }}>{formatMoneyMinor(optResult.unusedForfeitedMinor)}</div>
                  </div>
                </div>

                <div style={{ fontSize: "12px", fontWeight: 700 }}>Canasta Hipermaxi lista por pasillo:</div>
                <ul style={{ margin: 0, paddingLeft: "18px", fontSize: "13px", display: "flex", flexDirection: "column", gap: "4px" }}>
                  {optResult.lines.map((l) => (
                    <li key={`${l.sku}-${l.addedAsVoucherFiller ? "f" : "b"}`}>
                      <strong>{l.quantity}× {l.title}</strong> ({formatMoneyMinor(l.lineSubtotalMinor)}) ·{" "}
                      <span style={{ color: colors.muted }}>{l.aisleLabelEs}</span>
                      {l.addedAsVoucherFiller && (
                        <span style={{ marginLeft: "6px", color: colors.okText, fontWeight: 700 }}>[+ Sugerido para exprimir vale]</span>
                      )}
                    </li>
                  ))}
                </ul>

                <div style={{ fontSize: "12px", color: colors.muted }}>{optResult.singleUseRuleNoticeEs}</div>

                <button
                  type="button"
                  data-testid="hipervale-convert-to-voucher-btn"
                  onClick={() => void runIssueVoucher()}
                  style={{
                    minHeight: "44px",
                    padding: "10px 16px",
                    borderRadius: "10px",
                    border: "none",
                    backgroundColor: colors.accent,
                    color: colors.accentText,
                    fontWeight: 800,
                    fontSize: "14px",
                    cursor: "pointer"
                  }}
                >
                  Generar Hipervale Digital + Código de Barras Code 128B →
                </button>
              </div>
            )}
          </div>
        )}

        {/* TAB 2: WOW FLOW B — ISSUE & ZERO-APP LASER CODE 128B */}
        {(tab === "issue" || cashierFullscreen) && (
          <div data-testid="hipervale-issue-section" style={{ display: "flex", flexDirection: "column", gap: "12px" }}>
            {!cashierFullscreen && (
              <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "10px" }}>
                <label style={{ fontSize: "12px", fontWeight: 700 }}>
                  Modalidad
                  <select
                    value={issueMode}
                    onChange={(e) => {
                      const next = e.target.value as "B2C_FAMILY_DIASPORA" | "B2B_CORPORATE_BONO";
                      setIssueMode(next);
                      if (next === "B2C_FAMILY_DIASPORA" && voucherFaceBob < 300) setVoucherFaceBob(350);
                    }}
                    style={{ ...inputStyle, marginTop: "4px" }}
                  >
                    <option value="B2C_FAMILY_DIASPORA">Familia / Diáspora USD→BOB (Bs 300–10.000)</option>
                    <option value="B2B_CORPORATE_BONO">Bono / Canastón Empresa (Bs 50–10.000)</option>
                  </select>
                </label>
                <label style={{ fontSize: "12px", fontWeight: 700 }}>
                  Monto entero BOB (Bs)
                  <input
                    type="number"
                    min={issueMode === "B2B_CORPORATE_BONO" ? 50 : 300}
                    max={10000}
                    value={voucherFaceBob}
                    onChange={(e) => setVoucherFaceBob(Number(e.target.value))}
                    style={{ ...inputStyle, marginTop: "4px" }}
                  />
                </label>
                <label style={{ fontSize: "12px", fontWeight: 700 }}>
                  Beneficiario en Bolivia
                  <input
                    type="text"
                    value={beneficiaryName}
                    onChange={(e) => setBeneficiaryName(e.target.value)}
                    style={{ ...inputStyle, marginTop: "4px" }}
                  />
                </label>
                <label style={{ fontSize: "12px", fontWeight: 700 }}>
                  Enviado por
                  <input
                    type="text"
                    value={senderName}
                    onChange={(e) => setSenderName(e.target.value)}
                    style={{ ...inputStyle, marginTop: "4px" }}
                  />
                </label>
              </div>
            )}

            {!cashierFullscreen && (
              <button
                type="button"
                data-testid="hipervale-emit-now-btn"
                disabled={busy}
                onClick={() => void runIssueVoucher()}
                style={{
                  minHeight: "44px",
                  padding: "10px 16px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 800,
                  fontSize: "14px",
                  cursor: "pointer"
                }}
              >
                {busy ? "Generando código Code 128B..." : "Emitir Hipervale Digital (Zero-App)"}
              </button>
            )}

            {issuedCard && (
              <div
                data-testid="hipervale-issued-card"
                style={{
                  backgroundColor: "#FFFFFF",
                  color: "#0F172A",
                  border: "2px solid #991B1B",
                  borderRadius: "16px",
                  padding: "16px",
                  display: "flex",
                  flexDirection: "column",
                  gap: "12px"
                }}
              >
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                  <div>
                    <div style={{ fontSize: "12px", fontWeight: 800, color: "#991B1B" }}>
                      HIPERVALE DIGITAL {issuedCard.labelSuffix} · {issuedCard.branchLabelEs}
                    </div>
                    <div style={{ fontSize: "24px", fontWeight: 900 }}>
                      {formatMoneyMinor(issuedCard.faceValueMinor)}{" "}
                      <span style={{ fontSize: "13px", fontWeight: 700, color: "#475569" }}>
                        ({issuedCard.estimatedUsdFormatted})
                      </span>
                    </div>
                    <div style={{ fontSize: "13px", color: "#334155" }}>
                      Para: <strong>{issuedCard.beneficiaryName}</strong> · De: {issuedCard.senderName} · Ref: {issuedCard.maskedCodeDisplay}
                    </div>
                  </div>
                  <div
                    data-testid="hipervale-status-badge"
                    style={{
                      padding: "6px 10px",
                      borderRadius: "999px",
                      fontSize: "12px",
                      fontWeight: 800,
                      backgroundColor: issuedCard.status === "ABIERTO_POR_BENEFICIARIO" ? "#DCFCE7" : "#E0F2FE",
                      color: issuedCard.status === "ABIERTO_POR_BENEFICIARIO" ? "#166534" : "#075985"
                    }}
                  >
                    {issuedCard.status === "ABIERTO_POR_BENEFICIARIO"
                      ? `✓ ABIERTO POR BENEFICIARIO`
                      : "● EMITIDO · EN ESPERA DE APERTURA"}
                  </div>
                </div>

                {/* Real Code 128 Subset B SVG */}
                <div
                  data-testid="hipervale-code128-svg"
                  style={{
                    backgroundColor: "#FFFFFF",
                    padding: "10px",
                    borderRadius: "10px",
                    border: "1px solid #CBD5E1",
                    display: "flex",
                    justifyContent: "center",
                    overflowX: "auto"
                  }}
                  dangerouslySetInnerHTML={{ __html: issuedCard.barcodeSvg }}
                />

                {issuedCard.openedByBeneficiaryAtBotIso && (
                  <div style={{ fontSize: "12px", fontWeight: 700, color: "#166534" }}>
                    Confirmación de lectura (hora Bolivia BOT): {issuedCard.openedByBeneficiaryAtBotIso}
                  </div>
                )}

                {statusNotice && (
                  <div role="status" style={{ fontSize: "12px", fontWeight: 700, color: "#166534" }}>
                    {statusNotice}
                  </div>
                )}

                <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                  <button
                    type="button"
                    data-testid="hipervale-cashier-mode-btn"
                    onClick={() => setCashierFullscreen((v) => !v)}
                    style={{
                      minHeight: "42px",
                      padding: "8px 14px",
                      borderRadius: "10px",
                      border: "none",
                      backgroundColor: "#0F172A",
                      color: "#FFFFFF",
                      fontWeight: 700,
                      fontSize: "13px",
                      cursor: "pointer"
                    }}
                  >
                    {cashierFullscreen ? "Salir de Modo Caja" : "Modo Caja Pantalla Completa"}
                  </button>
                  <a
                    href={issuedCard.whatsappZeroAppShareUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    data-testid="hipervale-whatsapp-share-link"
                    style={{
                      minHeight: "42px",
                      padding: "8px 14px",
                      borderRadius: "10px",
                      border: "1px solid #15803D",
                      backgroundColor: "#DCFCE7",
                      color: "#166534",
                      fontWeight: 700,
                      fontSize: "13px",
                      textDecoration: "none",
                      display: "inline-flex",
                      alignItems: "center"
                    }}
                  >
                    Enviar por WhatsApp (Zero-App) ↗
                  </a>
                  <button
                    type="button"
                    data-testid="hipervale-simulate-open-btn"
                    disabled={busy}
                    onClick={() => void simulateBeneficiaryOpen()}
                    style={{
                      minHeight: "42px",
                      padding: "8px 14px",
                      borderRadius: "10px",
                      border: "1px solid #1E40AF",
                      backgroundColor: "#EFF6FF",
                      color: "#1E3A8A",
                      fontWeight: 700,
                      fontSize: "13px",
                      cursor: "pointer"
                    }}
                  >
                    Probar apertura del beneficiario
                  </button>
                </div>

                {/* Interactive Aisle Checklist */}
                {issuedCard.aisleChecklist.length > 0 && (
                  <div style={{ borderTop: "1px solid #E2E8F0", paddingTop: "10px" }}>
                    <div style={{ fontSize: "12px", fontWeight: 800, marginBottom: "6px" }}>
                      Checklist por pasillo en Hipermaxi:
                    </div>
                    <div style={{ display: "flex", flexDirection: "column", gap: "6px" }}>
                      {issuedCard.aisleChecklist.map((it) => {
                        const checked = !!checkedSkus[it.sku];
                        return (
                          <label
                            key={it.sku}
                            style={{
                              display: "flex",
                              alignItems: "center",
                              gap: "8px",
                              fontSize: "13px",
                              textDecoration: checked ? "line-through" : "none",
                              color: checked ? "#64748B" : "#0F172A"
                            }}
                          >
                            <input
                              type="checkbox"
                              checked={checked}
                              onChange={() =>
                                setCheckedSkus((prev) => ({ ...prev, [it.sku]: !prev[it.sku] }))
                              }
                            />
                            <span>
                              <strong>{it.quantity}× {it.title}</strong> ({it.aisleLabelEs})
                            </span>
                          </label>
                        );
                      })}
                    </div>
                  </div>
                )}

                <div style={{ fontSize: "11px", color: "#475569" }}>{issuedCard.singleUseNoticeEs}</div>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};

export default HipervaleWowModal;
