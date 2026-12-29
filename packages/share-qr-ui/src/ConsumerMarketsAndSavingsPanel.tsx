import React, { useCallback, useEffect, useMemo, useState } from "react";
import { formatMoneyMinor } from "./types";
import { AppetiteChartBarGrouped, AppetiteChartGauge } from "./appetite";

export interface MarketPanelColors {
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
  badgeBg: string;
  badgeText: string;
}

interface LiveElectroOffer {
  merchantId: string;
  merchantDisplayName: string;
  sku: string;
  sanitizedTitle: string;
  cashPriceMinor: number;
  deliveryFeeMinor: number;
  totalDeliveredMinor: number;
  sampleInstallmentsCount: number;
  sampleMonthlyInstallmentMinor: number;
  sampleImplicitTeaBps: number;
  financingNoteEs: string;
  dataSourceBadgeEs: string;
  officialProductUrl: string;
}

interface ElectroCompareResp {
  query: string;
  city: string;
  cacheHit: boolean;
  dismacOffers: LiveElectroOffer[];
  tiendaAmigaOffers: LiveElectroOffer[];
  referenceOffers: LiveElectroOffer[];
  politenessNoticeEs: string;
}

interface LiveSupermarketOffer {
  merchantId: string;
  merchantDisplayName: string;
  sku: string;
  sanitizedTitle: string;
  unitPriceMinor: number;
  deliveryFeeMinor: number;
  totalDeliveredMinor: number;
  available: boolean;
  dataSourceBadgeEs: string;
  officialProductUrl: string;
  pricePublicOnWeb?: boolean;
  volumeConfirmedOnWeb?: boolean;
  normalizedUnitPriceMinor?: number | null;
  normalizedUnitLabelEs?: string;
  formatSavingBadgeEs?: string;
  branchLabelEs?: string;
  cartPermalinkUrl?: string | null;
  whatsappOrderUrl?: string | null;
}

interface SupermarketCompareResp {
  query: string;
  city: string;
  cacheHit: boolean;
  fidalgaOffers: LiveSupermarketOffer[];
  referenceChainOffers: LiveSupermarketOffer[];
  politenessNoticeEs: string;
  hipermaxiOffers?: LiveSupermarketOffer[];
  icNorteOffers?: LiveSupermarketOffer[];
  amarketOffers?: LiveSupermarketOffer[];
  pedidosYaMarketOffers?: LiveSupermarketOffer[];
}

export interface ConsumerMarketsAndSavingsPanelProps {
  mode: "electro" | "super" | "savings";
  city: string;
  cityLabel: string;
  isMobile: boolean;
  colors: MarketPanelColors;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  onLaunchCopilotWithPrompt?: (prompt: string) => void;
  onLaunchHipervaleWow?: () => void;
}

const FALLBACK_ELECTRO: ElectroCompareResp = {
  query: "licuadora",
  city: "SCZ",
  cacheHit: false,
  dismacOffers: [
    {
      merchantId: "dismac",
      merchantDisplayName: "Dismac",
      sku: "DISMAC-REF-1",
      sanitizedTitle: "Licuadora 600W Vaso de Vidrio (Ref. Dismac)",
      cashPriceMinor: 54_900,
      deliveryFeeMinor: 3_500,
      totalDeliveredMinor: 58_400,
      sampleInstallmentsCount: 12,
      sampleMonthlyInstallmentMinor: 5_582,
      sampleImplicitTeaBps: 4_350,
      financingNoteEs: "Ref. 12 cuotas estimadas",
      dataSourceBadgeEs: "Referencia Dismac",
      officialProductUrl: "https://www.dismac.com.bo"
    }
  ],
  tiendaAmigaOffers: [
    {
      merchantId: "tiendaamiga",
      merchantDisplayName: "Tienda Amiga",
      sku: "TIENDAAMIGA-REF-1",
      sanitizedTitle: "Licuadora Clásica 700W (Ref. Tienda Amiga)",
      cashPriceMinor: 52_500,
      deliveryFeeMinor: 3_500,
      totalDeliveredMinor: 56_000,
      sampleInstallmentsCount: 12,
      sampleMonthlyInstallmentMinor: 5_338,
      sampleImplicitTeaBps: 4_350,
      financingNoteEs: "Ref. 12 cuotas estimadas",
      dataSourceBadgeEs: "Referencia Tienda Amiga",
      officialProductUrl: "https://www.tiendaamiga.com.bo"
    }
  ],
  referenceOffers: [
    {
      merchantId: "elgeniox",
      merchantDisplayName: "elGenioX (Ref. 0%)",
      sku: "EGX-REF-3C0",
      sanitizedTitle: "Opción 3 cuotas sin interés (Banco Fortaleza)",
      cashPriceMinor: 85_000,
      deliveryFeeMinor: 0,
      totalDeliveredMinor: 85_000,
      sampleInstallmentsCount: 3,
      sampleMonthlyInstallmentMinor: 28_333,
      sampleImplicitTeaBps: 0,
      financingNoteEs: "3 cuotas sin interés (TEA 0,0%)",
      dataSourceBadgeEs: "Referencia verificada elGenioX",
      officialProductUrl: "https://www.elgeniox.com"
    }
  ],
  politenessNoticeEs: "Precios referenciales · Consulta gentil GraphQL (caché 30 min)."
};

const FALLBACK_SUPER: SupermarketCompareResp = {
  query: "leche",
  city: "SCZ",
  cacheHit: false,
  hipermaxiOffers: [
    {
      merchantId: "hipermaxi",
      merchantDisplayName: "Hipermaxi",
      sku: "HMX-PIL-ENT-946",
      sanitizedTitle: "Leche PIL Entera UHT 946 ml",
      unitPriceMinor: 720,
      deliveryFeeMinor: 1_400,
      totalDeliveredMinor: 2_120,
      available: true,
      pricePublicOnWeb: true,
      normalizedUnitLabelEs: "Bs 7,61/L",
      branchLabelEs: "Hipermaxi SCZ · Equipetrol",
      dataSourceBadgeEs: "Catálogo Sucursal Hipermaxi · Cache 60m",
      officialProductUrl: "https://www.hipermaxi.com"
    }
  ],
  fidalgaOffers: [
    {
      merchantId: "fidalga",
      merchantDisplayName: "Supermercados Fidalga",
      sku: "FID-PIL-ENT-946",
      sanitizedTitle: "Leche PIL Entera UHT 946 ml",
      unitPriceMinor: 760,
      deliveryFeeMinor: 1_500,
      totalDeliveredMinor: 2_260,
      available: true,
      pricePublicOnWeb: true,
      normalizedUnitLabelEs: "Bs 8,03/L",
      branchLabelEs: "Fidalga SCZ · Equipetrol",
      dataSourceBadgeEs: "Web Pública Fidalga · Cache 60m",
      officialProductUrl: "https://www.fidalga.com"
    }
  ],
  icNorteOffers: [
    {
      merchantId: "icnorte",
      merchantDisplayName: "IC Norte",
      sku: "ICN-PIL-ENT-946",
      sanitizedTitle: "Leche PIL Entera UHT 946 ml",
      unitPriceMinor: 740,
      deliveryFeeMinor: 1_500,
      totalDeliveredMinor: 2_240,
      available: true,
      pricePublicOnWeb: true,
      normalizedUnitLabelEs: "Bs 7,82/L",
      branchLabelEs: "IC Norte SCZ · Norte",
      dataSourceBadgeEs: "Referencia Web Pública IC Norte · Cache 60m",
      officialProductUrl: "https://www.icnorte.com",
      whatsappOrderUrl: "https://wa.me/59177001234"
    }
  ],
  amarketOffers: [
    {
      merchantId: "amarket",
      merchantDisplayName: "Amarket",
      sku: "AMK-PIL-ENT-946",
      sanitizedTitle: "Leche PIL Entera UHT 946 ml",
      unitPriceMinor: 790,
      deliveryFeeMinor: 1_200,
      totalDeliveredMinor: 1_990,
      available: true,
      pricePublicOnWeb: true,
      normalizedUnitLabelEs: "Bs 8,35/L",
      branchLabelEs: "Amarket SCZ · Express 24h",
      dataSourceBadgeEs: "Web Pública Amarket · Cache 60m",
      officialProductUrl: "https://amarket.com.bo"
    }
  ],
  pedidosYaMarketOffers: [
    {
      merchantId: "pedidosya_market",
      merchantDisplayName: "PedidosYa Market",
      sku: "PYAM-PIL-ENT-946",
      sanitizedTitle: "Leche PIL Entera UHT 946 ml",
      unitPriceMinor: 800,
      deliveryFeeMinor: 1_650,
      totalDeliveredMinor: 2_450,
      available: true,
      pricePublicOnWeb: true,
      normalizedUnitLabelEs: "Bs 8,46/L",
      branchLabelEs: "PedidosYa Market SCZ · Dark-Store Express 20–35 min",
      dataSourceBadgeEs: "Ref. Dark-Store Express (20–35 min · sin scraping)",
      officialProductUrl: "https://www.pedidosya.com.bo"
    }
  ],
  referenceChainOffers: [
    {
      merchantId: "hipermaxi",
      merchantDisplayName: "Hipermaxi",
      sku: "HMX-REF-01",
      sanitizedTitle: "Leche PIL Entera UHT 946 ml",
      unitPriceMinor: 720,
      deliveryFeeMinor: 1_400,
      totalDeliveredMinor: 2_120,
      available: true,
      dataSourceBadgeEs: "Catálogo Sucursal Hipermaxi",
      officialProductUrl: "https://www.hipermaxi.com"
    }
  ],
  politenessNoticeEs:
    "Consulta gentil en 5 supermercados (Hipermaxi · Fidalga · IC Norte · Amarket · PedidosYa Market; caché 60 min, máx. 6 req/min, 512 KB, 0 scraping invasivo)."
};

function safeHttpsHref(raw: string | null | undefined): string {
  if (!raw) return "#";
  try {
    const u = new URL(raw);
    return u.protocol === "https:" ? u.toString() : "#";
  } catch {
    return "#";
  }
}

const ConsumerMarketsAndSavingsPanel: React.FC<ConsumerMarketsAndSavingsPanelProps> = ({
  mode,
  city,
  cityLabel,
  isMobile,
  colors,
  apiBaseUrl,
  sandboxBearerToken,
  onLaunchCopilotWithPrompt,
  onLaunchHipervaleWow
}) => {
  const [electroQuery, setElectroQuery] = useState("licuadora");
  const [electroData, setElectroData] = useState<ElectroCompareResp | null>(null);
  const [electroBusy, setElectroBusy] = useState(false);
  const [electroError, setElectroError] = useState("");

  const [superQuery, setSuperQuery] = useState("leche");
  const [superData, setSuperData] = useState<SupermarketCompareResp | null>(null);
  const [superBusy, setSuperBusy] = useState(false);
  const [superError, setSuperError] = useState("");
  const electroReqRef = React.useRef(0);
  const superReqRef = React.useRef(0);

  // TEA & Luz calculators
  const [cuotaCashBs, setCuotaCashBs] = useState(2500);
  const [cuotaMonthlyBs, setCuotaMonthlyBs] = useState(260);
  const [cuotaMonths, setCuotaMonths] = useState(12);
  const [kwhInput, setKwhInput] = useState(65);

  // Telco, Delivery & Card Radar
  const [telcoRows, setTelcoRows] = useState<
    Array<{ provider: string; planName: string; speedMbps: number; monthlyMinor: number }>
  >([
    { provider: "Entel Fibra", planName: "Fibra Hogar 100 Mbps", speedMbps: 100, monthlyMinor: 18_500 },
    { provider: "Tigo Hogar", planName: "Internet + TV 120 Mbps", speedMbps: 120, monthlyMinor: 24_900 },
    { provider: "AXS / Comteco", planName: "Fibra Simétrica 150 Mbps", speedMbps: 150, monthlyMinor: 21_500 }
  ]);
  const [deliveryRows, setDeliveryRows] = useState<
    Array<{ appName: string; deliveryFeeMinor: number; serviceFeeMinor: number; etaMin: number }>
  >([
    { appName: "PedidosYa", deliveryFeeMinor: 1_200, serviceFeeMinor: 400, etaMin: 35 },
    { appName: "Yaigo / Yummy", deliveryFeeMinor: 1_000, serviceFeeMinor: 350, etaMin: 40 },
    { appName: "PatioService", deliveryFeeMinor: 1_100, serviceFeeMinor: 250, etaMin: 45 }
  ]);
  const [cardRadar, setCardRadar] = useState<
    Array<{ bankName: string; foreignLimitNote: string; fxCommissionNote: string }>
  >([
    {
      bankName: "BMSC / BNB / BCP (Ref. ASFI)",
      foreignLimitNote: "Límites quincenales/mensuales para compras internet exterior sujetos a política de cada banco.",
      fxCommissionNote: "Verifica comisión por compras digitales en el exterior (USD) antes de suscribir servicios."
    },
    {
      bankName: "Banco Ganadero / Bisa / Unión",
      foreignLimitNote: "Habilitación temporal desde app bancaria para compras internacionales.",
      fxCommissionNote: "Compara recargos vigentes antes de autorizar pagos recurrentes en USD."
    }
  ]);

  const apiFetch = useCallback(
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

  const searchElectro = useCallback(
    async (qOverride?: string) => {
      const q = (qOverride ?? electroQuery).trim() || "licuadora";
      const seq = ++electroReqRef.current;
      setElectroBusy(true);
      setElectroError("");
      try {
        const qs = new URLSearchParams({ city, q }).toString();
        const res = await apiFetch<ElectroCompareResp>(`/api/bolivia/v1/catalog/electro-compare?${qs}`);
        if (seq !== electroReqRef.current) return;
        if (res) {
          setElectroData(res);
        } else if (apiBaseUrl === undefined) {
          setElectroData({ ...FALLBACK_ELECTRO, query: q, city });
        } else {
          setElectroError("Sin conexión temporal con el comparador de electrodomésticos. Intenta nuevamente.");
        }
      } finally {
        if (seq === electroReqRef.current) setElectroBusy(false);
      }
    },
    [apiBaseUrl, apiFetch, city, electroQuery]
  );

  const searchSuper = useCallback(
    async (qOverride?: string) => {
      const q = (qOverride ?? superQuery).trim() || "leche";
      const seq = ++superReqRef.current;
      setSuperBusy(true);
      setSuperError("");
      try {
        const qs = new URLSearchParams({ city, q }).toString();
        const res = await apiFetch<SupermarketCompareResp>(`/api/bolivia/v1/catalog/supermarket-compare?${qs}`);
        if (seq !== superReqRef.current) return;
        if (res) {
          setSuperData(res);
        } else if (apiBaseUrl === undefined) {
          setSuperData({ ...FALLBACK_SUPER, query: q, city });
        } else {
          setSuperError("Sin conexión temporal con el comparador de supermercados. Por seguridad no mostramos precios de otro producto.");
        }
      } finally {
        if (seq === superReqRef.current) setSuperBusy(false);
      }
    },
    [apiBaseUrl, apiFetch, city, superQuery]
  );

  useEffect(() => {
    if (mode === "electro" && !electroData && !electroBusy) {
      void searchElectro();
    } else if (mode === "super" && !superData && !superBusy) {
      void searchSuper();
    } else if (mode === "savings") {
      void apiFetch<
        Array<{ provider?: string; planName?: string; speedMbps?: number; monthlyPriceMinor?: number }>
      >("/api/bolivia/v1/comparator-telco", "POST", {
        currentMonthlySpendMinor: 25_000,
        minSpeedMbps: 80
      }).then((rows) => {
        if (Array.isArray(rows) && rows.length > 0) {
          setTelcoRows(
            rows.slice(0, 4).map((r) => ({
              provider: r.provider ?? "Operador",
              planName: r.planName ?? "Plan Fibra",
              speedMbps: r.speedMbps ?? 100,
              monthlyMinor: r.monthlyPriceMinor ?? 20_000
            }))
          );
        }
      });
      void apiFetch<
        Array<{ appName?: string; deliveryFeeMinor?: number; serviceFeeMinor?: number; etaMinutes?: number }>
      >("/api/bolivia/v1/comparator-delivery", "POST", { city, basketMinor: 8_000 }).then((rows) => {
        if (Array.isArray(rows) && rows.length > 0) {
          setDeliveryRows(
            rows.slice(0, 4).map((r) => ({
              appName: r.appName ?? "App Delivery",
              deliveryFeeMinor: r.deliveryFeeMinor ?? 1_200,
              serviceFeeMinor: r.serviceFeeMinor ?? 300,
              etaMin: r.etaMinutes ?? 35
            }))
          );
        }
      });
      void apiFetch<Array<{ bankName?: string; internationalLimitNoteEs?: string; feeSummaryEs?: string }>>(
        "/api/bolivia/v1/card-radar",
        "GET"
      ).then((rows) => {
        if (Array.isArray(rows) && rows.length > 0) {
          setCardRadar(
            rows.slice(0, 4).map((r) => ({
              bankName: r.bankName ?? "Banco Bolivia",
              foreignLimitNote: r.internationalLimitNoteEs ?? "Consulta cupo vigente en tu banco.",
              fxCommissionNote: r.feeSummaryEs ?? "Revisa comisiones por pagos digitales en USD."
            }))
          );
        }
      });
    }
  }, [mode, city, electroData, electroBusy, superData, superBusy, searchElectro, searchSuper, apiFetch]);

  const teaSummary = useMemo(() => {
    const totalFinanced = cuotaMonthlyBs * cuotaMonths;
    const extraBs = Math.max(0, totalFinanced - cuotaCashBs);
    if (cuotaCashBs <= 0 || cuotaMonths <= 0 || totalFinanced <= cuotaCashBs) {
      return { tea: "0,0%", teaValue: 0, extraMinor: 0 };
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
    const teaNum = (Math.pow(1 + (lo + hi) * 0.5, 12) - 1) * 100;
    return {
      tea: `${teaNum.toFixed(1).replace(".", ",")}%`,
      teaValue: Number.isFinite(teaNum) ? teaNum : 0,
      extraMinor: Math.round(extraBs * 100)
    };
  }, [cuotaCashBs, cuotaMonthlyBs, cuotaMonths]);

  const kwhEstimateMinor = useMemo(() => {
    const k = Math.max(0, Math.min(2000, kwhInput));
    if (k <= 20) return 1_850;
    if (k <= 70) return 1_850 + Math.round((k - 20) * 62);
    if (k <= 120) return 4_950 + Math.round((k - 70) * 78);
    return 8_850 + Math.round((k - 120) * 96);
  }, [kwhInput]);

  const boxStyle: React.CSSProperties = {
    backgroundColor: colors.solidMoneyBg,
    border: `${colors.borderWidth} solid ${colors.border}`,
    borderRadius: "14px",
    padding: "14px 16px"
  };

  const inputStyle: React.CSSProperties = {
    width: "100%",
    minHeight: "44px",
    padding: "9px 12px",
    borderRadius: "10px",
    border: `${colors.borderWidth} solid ${colors.border}`,
    backgroundColor: colors.solidMoneyBg,
    color: colors.text,
    fontSize: "15px"
  };

  const primaryBtn: React.CSSProperties = {
    minHeight: "44px",
    padding: "9px 16px",
    borderRadius: "10px",
    border: "none",
    backgroundColor: colors.accent,
    color: colors.accentText,
    fontWeight: 700,
    fontSize: "14px",
    cursor: "pointer"
  };

  if (mode === "electro") {
    return (
      <div data-testid="consumer-electro-panel" style={{ display: "flex", flexDirection: "column", gap: "16px" }}>
        <div>
          <h3 style={{ margin: 0, fontSize: "17px", fontWeight: 800 }}>
            Electro y Cuotas en {cityLabel} (Dismac · Tienda Amiga)
          </h3>
          <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
            Compara precios al contado en vivo y calcula la TEA real antes de comprar a cuotas.
          </p>
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            void searchElectro();
          }}
          style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}
        >
          <label htmlFor="consumer-electro-q" style={{ position: "absolute", left: "-9999px" }}>
            Buscar electrodoméstico
          </label>
          <input
            id="consumer-electro-q"
            data-testid="consumer-electro-search-input"
            type="text"
            value={electroQuery}
            onChange={(e) => setElectroQuery(e.target.value)}
            placeholder="Ej. licuadora, televisor, refrigerador, microondas"
            style={{ ...inputStyle, flex: "1 1 200px" }}
          />
          <button type="submit" disabled={electroBusy} style={primaryBtn}>
            {electroBusy ? "Buscando..." : "Comparar electro"}
          </button>
        </form>

        {electroError && (
          <div role="alert" style={{ ...boxStyle, backgroundColor: colors.warnBg, color: colors.warnText, fontSize: "13px", fontWeight: 700 }}>
            {electroError}
          </div>
        )}

        {electroData && (
          <>
            <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "14px" }}>
              {[
                { name: "Dismac", items: electroData.dismacOffers },
                { name: "Tienda Amiga", items: electroData.tiendaAmigaOffers }
              ].map((col) => (
                <div key={col.name} style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
                  <div style={{ fontWeight: 800, fontSize: "15px" }}>{col.name}</div>
                  {col.items.length === 0 ? (
                    <div style={{ ...boxStyle, fontSize: "13px", color: colors.muted }}>
                      Sin resultados publicados para “{electroData.query}” en {col.name}.
                    </div>
                  ) : (
                    col.items.map((o) => (
                      <div key={o.sku} style={{ ...boxStyle, display: "flex", flexDirection: "column", gap: "6px" }}>
                        <div style={{ fontWeight: 700, fontSize: "14px" }}>{o.sanitizedTitle}</div>
                        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline" }}>
                          <span style={{ fontSize: "18px", fontWeight: 800 }}>
                            {formatMoneyMinor(o.cashPriceMinor)}
                          </span>
                          <span style={{ fontSize: "12px", color: colors.muted }}>
                            + envío {formatMoneyMinor(o.deliveryFeeMinor)}
                          </span>
                        </div>
                        <div style={{ fontSize: "12px", color: colors.warnText, backgroundColor: colors.warnBg, padding: "4px 8px", borderRadius: "8px" }}>
                          {o.sampleInstallmentsCount} cuotas ref. de {formatMoneyMinor(o.sampleMonthlyInstallmentMinor)} · TEA ~{(o.sampleImplicitTeaBps / 100).toFixed(1).replace(".", ",")}%
                        </div>
                        <div style={{ display: "flex", justifyContent: "space-between", fontSize: "11px", color: colors.muted }}>
                          <span>{o.dataSourceBadgeEs}</span>
                          <a href={safeHttpsHref(o.officialProductUrl)} target="_blank" rel="noopener noreferrer" style={{ color: colors.accent }}>
                            Ver tienda ↗
                          </a>
                        </div>
                      </div>
                    ))
                  )}
                </div>
              ))}
            </div>

            {electroData.referenceOffers.length > 0 && (
              <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "10px" }}>
                {electroData.referenceOffers.map((r) => (
                  <div key={r.sku} style={{ ...boxStyle, backgroundColor: colors.subtleBg }}>
                    <div style={{ fontWeight: 700, fontSize: "13px" }}>{r.merchantDisplayName}</div>
                    <div style={{ fontSize: "13px", marginTop: "2px" }}>{r.sanitizedTitle}</div>
                    <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 700, marginTop: "4px" }}>
                      {r.financingNoteEs}
                    </div>
                  </div>
                ))}
              </div>
            )}
            <div style={{ fontSize: "12px", color: colors.muted }}>{electroData.politenessNoticeEs}</div>
          </>
        )}

        {/* Interactive TEA Calculator */}
        <div style={boxStyle}>
          <div style={{ fontWeight: 800, fontSize: "14px", marginBottom: "8px" }}>
            Calculadora de costo real en cuotas (TEA implícita)
          </div>
          <div style={{ display: "grid", gridTemplateColumns: "repeat(3, minmax(0, 1fr))", gap: "8px" }}>
            <label style={{ fontSize: "12px" }}>
              Contado Bs
              <input
                type="number"
                value={cuotaCashBs}
                onChange={(e) => setCuotaCashBs(Number(e.target.value))}
                style={{ ...inputStyle, minHeight: "40px" }}
              />
            </label>
            <label style={{ fontSize: "12px" }}>
              Cuota mensual Bs
              <input
                type="number"
                value={cuotaMonthlyBs}
                onChange={(e) => setCuotaMonthlyBs(Number(e.target.value))}
                style={{ ...inputStyle, minHeight: "40px" }}
              />
            </label>
            <label style={{ fontSize: "12px" }}>
              Plazo (meses)
              <input
                type="number"
                value={cuotaMonths}
                onChange={(e) => setCuotaMonths(Number(e.target.value))}
                style={{ ...inputStyle, minHeight: "40px" }}
              />
            </label>
          </div>
          <div style={{ marginTop: "12px", display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: "12px" }}>
            <div style={{ fontSize: "14px", fontWeight: 800 }}>
              Interés anual real (TEA): {teaSummary.tea} · Costo financiero extra:{" "}
              {formatMoneyMinor(teaSummary.extraMinor)}
            </div>
            <AppetiteChartGauge
              testId="electro-tea-gauge"
              value={teaSummary.teaValue}
              max={60}
              displayValue={teaSummary.tea}
              caption="TEA implícita"
            />
          </div>
        </div>
      </div>
    );
  }

  if (mode === "super") {
    const superColumns = superData
      ? [
          { id: "hipermaxi", name: "Hipermaxi", items: superData.hipermaxiOffers ?? [], accentBg: "#FEF2F2", badge: "Sucursal + Hipervale" },
          { id: "fidalga", name: "Fidalga", items: superData.fidalgaOffers ?? [], accentBg: colors.solidMoneyBg, badge: "Shopify Web" },
          { id: "icnorte", name: "IC Norte", items: superData.icNorteOffers ?? [], accentBg: colors.solidMoneyBg, badge: "Web / WhatsApp" },
          { id: "amarket", name: "Amarket", items: superData.amarketOffers ?? [], accentBg: colors.solidMoneyBg, badge: "Express 24h" },
          { id: "pedidosya_market", name: "PedidosYa Market", items: superData.pedidosYaMarketOffers ?? [], accentBg: colors.solidMoneyBg, badge: "Express 20–35m · Ref." }
        ]
      : [];

    return (
      <div data-testid="consumer-supermarket-panel" style={{ display: "flex", flexDirection: "column", gap: "16px" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: "10px" }}>
          <div>
            <h3 style={{ margin: 0, fontSize: "17px", fontWeight: 800 }}>
              Supermercados en {cityLabel} (Hipermaxi · Fidalga · IC Norte · Amarket · PedidosYa Market)
            </h3>
            <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
              Compara precio real y Bs/L o Bs/kg en los 5 supermercados (incluye dark-store PedidosYa Market 20–35 min en SCZ/LPZ/CBBA). Si una tienda no publica precio web, te mostramos el canal oficial sin inventar montos.
            </p>
          </div>
          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
            {onLaunchCopilotWithPrompt && (
              <button
                type="button"
                data-testid="super-launch-copilot-btn"
                onClick={() => onLaunchCopilotWithPrompt(`Quiero comprar 4 Coca-Colas 2L, 3 Pepsi Black y 2 ${superQuery}, hazme la lista comparativa y carrito listo`)}
                style={{ ...primaryBtn, minHeight: "38px", padding: "6px 12px", fontSize: "12px" }}
              >
                🎙️ Armar lista multi-producto por voz
              </button>
            )}
            {onLaunchHipervaleWow && (
              <button
                type="button"
                data-testid="super-launch-hipervale-btn"
                onClick={onLaunchHipervaleWow}
                style={{
                  minHeight: "38px",
                  padding: "6px 12px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: "#991B1B",
                  color: "#FFFFFF",
                  fontWeight: 800,
                  fontSize: "12px",
                  cursor: "pointer"
                }}
              >
                🎟️ Hipervale × Zensy
              </button>
            )}
          </div>
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            void searchSuper();
          }}
          style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}
        >
          <label htmlFor="consumer-super-q" style={{ position: "absolute", left: "-9999px" }}>
            Buscar producto de supermercado
          </label>
          <input
            id="consumer-super-q"
            data-testid="consumer-super-search-input"
            type="text"
            value={superQuery}
            onChange={(e) => setSuperQuery(e.target.value)}
            placeholder="Ej. coca cola, pepsi black, leche, arroz, aceite, churrasco"
            style={{ ...inputStyle, flex: "1 1 200px" }}
          />
          <button type="submit" disabled={superBusy} style={primaryBtn}>
            {superBusy ? "Buscando..." : "Comparar 5 súper"}
          </button>
        </form>

        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
          {["Coca-Cola", "Pepsi Black", "Leche PIL", "Arroz", "Aceite Fino", "Bloqueador solar"].map((chip) => (
            <button
              key={chip}
              type="button"
              disabled={superBusy}
              onClick={() => {
                setSuperQuery(chip);
                void searchSuper(chip);
              }}
              style={{
                minHeight: "34px",
                padding: "4px 10px",
                borderRadius: "999px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.subtleBg,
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

        {superError && (
          <div role="alert" style={{ ...boxStyle, backgroundColor: colors.warnBg, color: colors.warnText, fontSize: "13px", fontWeight: 700 }}>
            {superError}
          </div>
        )}

        {superData && (
          <>
            {(() => {
              const chartGroups = superColumns
                .map((col) => {
                  const priced = col.items.find((o) => o.pricePublicOnWeb !== false && o.unitPriceMinor > 0);
                  return {
                    label: col.name,
                    primaryValue: priced ? priced.unitPriceMinor : 0,
                    secondaryValue: priced ? priced.totalDeliveredMinor : 0,
                    primaryLabel: priced ? formatMoneyMinor(priced.unitPriceMinor) : "N/P"
                  };
                })
                .filter((g) => g.primaryValue > 0);
              return chartGroups.length > 0 ? (
                <div style={{ ...boxStyle, padding: "12px 14px" }}>
                  <div style={{ fontSize: "13px", fontWeight: 800, marginBottom: "6px" }}>
                    Comparativa visual de precio publicado vs. con envío ({superData.query})
                  </div>
                  <AppetiteChartBarGrouped
                    testId="super-comparison-chart"
                    groups={chartGroups}
                    primaryLegend="Precio unidad"
                    secondaryLegend="Total con envío"
                    ariaLabel={`Comparativa de precios en 5 supermercados para ${superData.query}`}
                  />
                </div>
              ) : null;
            })()}
            <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(2, minmax(0, 1fr))", gap: "14px" }}>
              {superColumns.map((col) => (
                <div key={col.id} data-testid={`super-col-${col.id}`} style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                    <span style={{ fontWeight: 800, fontSize: "15px" }}>{col.name}</span>
                    <span style={{ fontSize: "11px", color: colors.muted, fontWeight: 700 }}>{col.badge}</span>
                  </div>
                  {col.items.length === 0 ? (
                    <div style={{ ...boxStyle, fontSize: "13px", color: colors.muted }}>
                      Sin coincidencias publicadas en {col.name} para “{superData.query}”.
                    </div>
                  ) : (
                    col.items.slice(0, 3).map((o) => {
                      const hasPublicPrice = o.pricePublicOnWeb !== false && o.unitPriceMinor > 0;
                      return (
                        <div key={o.sku} style={{ ...boxStyle, display: "flex", flexDirection: "column", gap: "5px" }}>
                          <div style={{ fontWeight: 700, fontSize: "14px" }}>{o.sanitizedTitle}</div>
                          {hasPublicPrice ? (
                            <>
                              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline", flexWrap: "wrap", gap: "4px" }}>
                                <span style={{ fontSize: "18px", fontWeight: 800 }}>
                                  {formatMoneyMinor(o.unitPriceMinor)}
                                </span>
                                <span style={{ fontSize: "12px", color: colors.okText, fontWeight: 700 }}>
                                  Con envío: {formatMoneyMinor(o.totalDeliveredMinor)}
                                </span>
                              </div>
                              {o.volumeConfirmedOnWeb === false ? (
                                <div
                                  data-testid={`super-unconfirmed-vol-${col.id}`}
                                  style={{
                                    fontSize: "11px",
                                    fontWeight: 700,
                                    color: colors.warnText,
                                    backgroundColor: colors.warnBg,
                                    padding: "3px 7px",
                                    borderRadius: "6px",
                                    display: "inline-block"
                                  }}
                                >
                                  ⚠️ Tamaño sin confirmar en web (no compite en Bs/L)
                                </div>
                              ) : o.normalizedUnitLabelEs ? (
                                <div style={{ fontSize: "11px", fontWeight: 700, color: colors.accent }}>
                                  Precio normalizado: {o.normalizedUnitLabelEs}
                                  {o.formatSavingBadgeEs ? ` · ${o.formatSavingBadgeEs}` : ""}
                                </div>
                              ) : null}
                            </>
                          ) : (
                            <div
                              data-testid={`super-no-web-price-${col.id}`}
                              style={{
                                padding: "6px 8px",
                                borderRadius: "8px",
                                backgroundColor: colors.warnBg,
                                color: colors.warnText,
                                fontSize: "12px",
                                fontWeight: 700
                              }}
                            >
                              {o.dataSourceBadgeEs ||
                                "Sin precio web público — cotizar/pedir por WhatsApp Delivery"}
                              {o.whatsappOrderUrl && (
                                <div style={{ marginTop: "4px" }}>
                                  <a href={safeHttpsHref(o.whatsappOrderUrl)} target="_blank" rel="noopener noreferrer" style={{ color: colors.accent, fontWeight: 800 }}>
                                    Abrir WhatsApp Delivery {col.name} ↗
                                  </a>
                                </div>
                              )}
                            </div>
                          )}
                          <div style={{ display: "flex", justifyContent: "space-between", fontSize: "11px", color: colors.muted, gap: "6px", flexWrap: "wrap" }}>
                            <span>{o.branchLabelEs || o.dataSourceBadgeEs}</span>
                            <a
                              href={safeHttpsHref(o.cartPermalinkUrl || o.whatsappOrderUrl || o.officialProductUrl)}
                              target="_blank"
                              rel="noopener noreferrer"
                              style={{ color: colors.accent, fontWeight: 700 }}
                            >
                              {o.cartPermalinkUrl ? "Carrito Shopify ↗" : `Ver ${col.name} ↗`}
                            </a>
                          </div>
                        </div>
                      );
                    })
                  )}
                </div>
              ))}
            </div>
            <div style={{ fontSize: "12px", color: colors.muted }}>{superData.politenessNoticeEs}</div>
          </>
        )}
      </div>
    );
  }

  // Savings (Ahorro Hogar): Internet Fibra, Delivery + 15-25% Alert, Luz kWh Dignidad, Radar Tarjetas Exterior ASFI
  return (
    <div data-testid="consumer-savings-panel" style={{ display: "flex", flexDirection: "column", gap: "16px" }}>
      <div>
        <h3 style={{ margin: 0, fontSize: "17px", fontWeight: 800 }}>
          Ahorro Hogar en {cityLabel}
        </h3>
        <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
          Compara fibra óptica, costos reales de delivery, Tarifa Dignidad de luz y límites bancarios en el exterior.
        </p>
      </div>

      {/* Delivery + explicit 15-25% menu markup alert (I-10) */}
      <div style={boxStyle}>
        <div style={{ fontWeight: 800, fontSize: "15px", marginBottom: "8px" }}>
          Comparador de Delivery en {cityLabel}
        </div>
        <div
          data-testid="consumer-delivery-markup-alert"
          style={{
            padding: "10px 12px",
            borderRadius: "10px",
            backgroundColor: colors.warnBg,
            color: colors.warnText,
            fontSize: "13px",
            fontWeight: 700,
            marginBottom: "10px"
          }}
        >
          ⚠️ Aviso de ahorro: muchos restaurantes inflan el menú entre 15% y 25% dentro de apps de delivery además del envío y tarifa de servicio. Pedir directo por WhatsApp del restaurante o recoger suele ahorrarte Bs 18–35 por pedido.
        </div>
        <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(3, 1fr)", gap: "10px" }}>
          {deliveryRows.map((d) => (
            <div key={d.appName} style={{ padding: "10px", borderRadius: "10px", backgroundColor: colors.subtleBg, border: `1px solid ${colors.border}` }}>
              <div style={{ fontWeight: 800, fontSize: "14px" }}>{d.appName}</div>
              <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
                Envío {formatMoneyMinor(d.deliveryFeeMinor)} + servicio {formatMoneyMinor(d.serviceFeeMinor)}
              </div>
              <div style={{ fontSize: "12px", fontWeight: 700, marginTop: "4px" }}>
                Extra app: {formatMoneyMinor(d.deliveryFeeMinor + d.serviceFeeMinor)} · ~{d.etaMin} min
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Internet Fibra */}
      <div style={boxStyle}>
        <div style={{ fontWeight: 800, fontSize: "15px", marginBottom: "8px" }}>
          Internet Fibra Hogar ({cityLabel})
        </div>
        <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(3, 1fr)", gap: "10px" }}>
          {telcoRows.map((t) => (
            <div key={`${t.provider}-${t.planName}`} style={{ padding: "10px", borderRadius: "10px", backgroundColor: colors.subtleBg, border: `1px solid ${colors.border}` }}>
              <div style={{ fontWeight: 800, fontSize: "14px" }}>{t.provider}</div>
              <div style={{ fontSize: "12px", color: colors.muted }}>{t.planName}</div>
              <div style={{ fontSize: "16px", fontWeight: 800, marginTop: "6px" }}>
                {formatMoneyMinor(t.monthlyMinor)} / mes
              </div>
              <div style={{ fontSize: "11px", color: colors.okText, fontWeight: 700 }}>
                {t.speedMbps} Mbps · ~{formatMoneyMinor(Math.round(t.monthlyMinor / Math.max(1, t.speedMbps)))} por Mbps
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Luz kWh Tarifa Dignidad + Radar Tarjetas Exterior */}
      <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "14px" }}>
        <div style={boxStyle}>
          <div style={{ fontWeight: 800, fontSize: "14px", marginBottom: "6px" }}>
            Simulador de luz (Tarifa Dignidad ≤ 70 kWh)
          </div>
          <label htmlFor="consumer-savings-kwh" style={{ fontSize: "13px", color: colors.muted }}>
            Consumo mensual estimado: <strong>{kwhInput} kWh</strong>
          </label>
          <input
            id="consumer-savings-kwh"
            type="range"
            min={15}
            max={350}
            value={kwhInput}
            onChange={(e) => setKwhInput(Number(e.target.value))}
            style={{ width: "100%", marginTop: "8px" }}
          />
          <div style={{ fontSize: "16px", fontWeight: 800, marginTop: "6px" }}>
            Estimado: {formatMoneyMinor(kwhEstimateMinor)}
          </div>
          <div style={{ fontSize: "12px", color: kwhInput <= 70 ? colors.okText : colors.muted, fontWeight: 600, marginTop: "2px" }}>
            {kwhInput <= 70
              ? "✓ Dentro del tramo de Tarifa Dignidad (-25% aplicado en factura domiciliaria)."
              : "Supera el límite de 70 kWh de Tarifa Dignidad."}
          </div>
        </div>

        <div style={boxStyle}>
          <div style={{ fontWeight: 800, fontSize: "14px", marginBottom: "6px" }}>
            Radar de Tarjetas en el Exterior (Ref. ASFI)
          </div>
          <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
            {cardRadar.map((c) => (
              <div key={c.bankName} style={{ fontSize: "12px", paddingBottom: "6px", borderBottom: `1px solid ${colors.border}` }}>
                <div style={{ fontWeight: 700 }}>{c.bankName}</div>
                <div style={{ color: colors.muted }}>{c.foreignLimitNote}</div>
                <div style={{ color: colors.text, marginTop: "2px" }}>{c.fxCommissionNote}</div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};

export default ConsumerMarketsAndSavingsPanel;
