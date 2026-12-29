import React, { useRef, useState } from "react";
import { decodeQrFromImageFile } from "./qrImageDecoder";
import { AppetiteAvatarGroup, AppetiteProgressRing } from "./appetite";
import { SAMPLE_SIAT_XML_CRE_HOME } from "./syntheticBoliviaState";
import {
  BoliviaWorkspaceSnapshot,
  formatMoneyMinor,
  parseBoundedDecimalStringToMinor
} from "./types";
import type { MarketPanelColors } from "./ConsumerMarketsAndSavingsPanel";

export interface ConsumerBillsAndGroupsPanelProps {
  snapshot: BoliviaWorkspaceSnapshot;
  buyerNit: string;
  isMobile: boolean;
  colors: MarketPanelColors;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  onRefreshState: () => Promise<unknown>;
  onToast: (msg: string) => void;
  onImportSiatRaw: (raw: string) => Promise<void>;
  onRouteQrToVault: (rawQr: string, sourceHint: string, note: string) => Promise<void>;
  onDownloadF110Zip: () => Promise<void>;
}

type BillsSubTab = "f110" | "services" | "groups" | "topups";

interface OcrPreviewDraft {
  merchantName: string;
  nitEmisor: string;
  numeroFactura: string;
  amountMinor: number;
  issuedDateIso: string;
  isHomeUtility: boolean;
  modelUsed: string;
}

async function stripExifAndResizeToJpegDataUrl(file: File, maxDim = 1600): Promise<string> {
  const url = URL.createObjectURL(file);
  try {
    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error("IMAGE_DECODE_FAILED"));
      el.src = url;
    });
    const scale = Math.min(1, maxDim / Math.max(img.width || 1, img.height || 1));
    const w = Math.max(1, Math.round((img.width || 1) * scale));
    const h = Math.max(1, Math.round((img.height || 1) * scale));
    const canvas = document.createElement("canvas");
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext("2d");
    if (!ctx) throw new Error("NO_CANVAS");
    ctx.drawImage(img, 0, 0, w, h);
    // Canvas re-encode strips EXIF/GPS metadata automatically (Stage-A P0)
    return canvas.toDataURL("image/jpeg", 0.82);
  } finally {
    URL.revokeObjectURL(url);
  }
}

const ConsumerBillsAndGroupsPanel: React.FC<ConsumerBillsAndGroupsPanelProps> = ({
  snapshot,
  buyerNit,
  isMobile,
  colors,
  apiBaseUrl,
  sandboxBearerToken,
  onRefreshState,
  onToast,
  onImportSiatRaw,
  onRouteQrToVault,
  onDownloadF110Zip
}) => {
  const [subTab, setSubTab] = useState<BillsSubTab>("f110");
  const [siatPasteInput, setSiatPasteInput] = useState("");
  const [pendingAmountsById, setPendingAmountsById] = useState<Record<string, string>>({});
  const [ocrBusy, setOcrBusy] = useState(false);
  const [ocrDraft, setOcrDraft] = useState<OcrPreviewDraft | null>(null);
  const [ocrPrivacyAck, setOcrPrivacyAck] = useState(false);

  // Services / RUAT / SOAT
  const [billerEco, setBillerEco] = useState<
    "SINTESIS_PAGOSNET" | "RUAT_REMINDER_ONLY" | "UNIVIDA_SOAT_REMINDER_ONLY"
  >("SINTESIS_PAGOSNET");
  const [billerCode, setBillerCode] = useState("CRE");
  const [billerRef, setBillerRef] = useState("10044229");
  const [billerResult, setBillerResult] = useState<string>("");
  const [billerBusy, setBillerBusy] = useState(false);

  // Groups (Condo / School ALU-* / Pasanaku / Split friends — 0 Custody)
  const [groupKind, setGroupKind] = useState<"CONDO_EXPENSE" | "SCHOOL_FEE_OPAQUE">("CONDO_EXPENSE");
  const [groupAmountBs, setGroupAmountBs] = useState(350);
  const [groupUnits, setGroupUnits] = useState("DPTO-3A, DPTO-3B, DPTO-4A");
  const [pasanakuName, setPasanakuName] = useState("Pasanaku Familia");
  const [pasanakuParticipants, setPasanakuParticipants] = useState("Elena, Carlos, Sofía, Diego");
  const [splitTotalBs, setSplitTotalBs] = useState(240);
  const [splitPeople, setSplitPeople] = useState(4);
  const [splitTitle, setSplitTitle] = useState("Cena con amigos");
  const [groupFeedback, setGroupFeedback] = useState("");

  // Topups & Diaspora
  const [topupOp, setTopupOp] = useState<"ENTEL" | "TIGO" | "VIVA">("ENTEL");
  const [topupPhone, setTopupPhone] = useState("70012345");
  const [topupAmountBs, setTopupAmountBs] = useState(30);
  const [diasporaAlias, setDiasporaAlias] = useState("Mamá en Santa Cruz");
  const [diasporaBillerCode, setDiasporaBillerCode] = useState("CRE_SCZ");
  const [diasporaCustomerRef, setDiasporaCustomerRef] = useState("");
  const [diasporaAmountBs, setDiasporaAmountBs] = useState(180);
  const [secondaryResult, setSecondaryResult] = useState("");

  const receiptPhotoRef = useRef<HTMLInputElement | null>(null);
  const xmlUploadRef = useRef<HTMLInputElement | null>(null);

  async function apiPost<T>(path: string, body: unknown): Promise<T | null> {
    if (apiBaseUrl === undefined) return null;
    const headers: Record<string, string> = { "Content-Type": "application/json" };
    if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
    try {
      const res = await fetch(`${apiBaseUrl}${path}`, {
        method: "POST",
        headers,
        credentials: "same-origin",
        body: JSON.stringify(body)
      });
      if (!res.ok) return null;
      return (await res.json()) as T;
    } catch {
      return null;
    }
  }

  async function handleReceiptPhotoSelected(file: File) {
    if (!ocrPrivacyAck) {
      onToast("Activa la confirmación de lectura visual puntual antes de subir la foto.");
      return;
    }
    setOcrBusy(true);
    try {
      // Stage-A P0 #2 (RN-B02): Check locally for QR first — NEVER send BCB1 payment QR to OpenAI!
      const localQr = await decodeQrFromImageFile(file);
      if (localQr.accepted && localQr.rawPayload) {
        if (/siat\.impuestos\.gob\.bo/i.test(localQr.rawPayload)) {
          await onImportSiatRaw(localQr.rawPayload);
          onToast("QR SIAT leído en tu dispositivo (0 datos enviados a IA). Confirma el monto abajo si falta.");
          return;
        }
        await onRouteQrToVault(
          localQr.rawPayload,
          `Foto QR: ${file.name}`,
          "QR de pago detectado localmente (sin enviar a IA)"
        );
        onToast("Detectamos un QR de pago en tu foto y lo llevamos a Mis QRs sin enviarlo a IA.");
        return;
      }

      const cleanJpeg = await stripExifAndResizeToJpegDataUrl(file);
      const res = await apiPost<{
        accepted: boolean;
        abstainedReasonEs?: string;
        merchantName?: string;
        nitEmisor?: string;
        numeroFactura?: string;
        amountMinor?: number;
        issuedDateIso?: string;
        isHomeUtility?: boolean;
        modelUsed?: string;
      }>("/api/bolivia/v1/receipt-ocr-image", {
        imageDataUrl: cleanJpeg,
        hintEs: "Factura o recibo Bolivia para Formulario 110"
      });

      if (!res) {
        onToast("No pudimos conectar con el lector visual en este momento. Puedes pegar el enlace SIAT o XML.");
        return;
      }
      if (!res.accepted || !res.amountMinor) {
        onToast(res.abstainedReasonEs ?? "Foto poco clara. Toma otra con buena luz o ingresa el monto manual.");
        return;
      }
      setOcrDraft({
        merchantName: res.merchantName || "Comercio Bolivia",
        nitEmisor: res.nitEmisor || "",
        numeroFactura: res.numeroFactura || "",
        amountMinor: res.amountMinor,
        issuedDateIso: res.issuedDateIso || "2026-11-26",
        isHomeUtility: Boolean(res.isHomeUtility),
        modelUsed: res.modelUsed || "openai(store=false)"
      });
      onToast(
        `Recibo leído: ${res.merchantName ?? "Comercio"} · ${formatMoneyMinor(res.amountMinor)}. Revisa y confirma para guardar.`
      );
    } catch {
      onToast("No pudimos leer esa imagen. Usa JPG, PNG o WebP claro.");
    } finally {
      setOcrBusy(false);
    }
  }

  async function handleConfirmPendingSiatAmount(invoiceId: string) {
    const raw = (pendingAmountsById[invoiceId] ?? "").trim().replace(",", ".");
    const minor = parseBoundedDecimalStringToMinor(raw);
    if (!minor || minor < 100) {
      onToast("Ingresa un monto válido en bolivianos (ej. 142.50).");
      return;
    }
    const res = await apiPost("/api/bolivia/v1/siat-confirm-qr-amount", {
      invoiceId,
      declaredTotalMinor: minor
    });
    if (res) {
      await onRefreshState();
      onToast(`Monto confirmado (${formatMoneyMinor(minor)}) y crédito 13% calculado para tu Formulario 110.`);
    } else {
      onToast("No pudimos confirmar el monto en el servidor. Intenta nuevamente.");
    }
  }

  async function handleBillerLookup() {
    setBillerBusy(true);
    try {
      const res = await apiPost<{
        billerDisplayName?: string;
        reminderOnly?: boolean;
        dueAmountMinor?: number;
        dueDateIso?: string;
        guidanceEs?: string;
      }>("/api/bolivia/v1/biller-lookup", {
        ecosystem: billerEco,
        billerCode,
        customerRef: billerRef
      });
      if (res) {
        setBillerResult(
          `${res.billerDisplayName ?? billerCode}: ${
            res.reminderOnly
              ? "Recordatorio oficial (paga en portal autorizado RUAT/UNIVIDA)."
              : `Deuda referencial ${formatMoneyMinor(res.dueAmountMinor ?? 0)} · vence ${res.dueDateIso ?? "pronto"}.`
          } ${res.guidanceEs ?? ""}`
        );
      } else {
        setBillerResult(
          billerEco === "SINTESIS_PAGOSNET"
            ? `${billerCode} (ref. ${billerRef}): servicio consultado en modo referencial. Paga directo desde tu banco.`
            : `${billerCode}: recordatorio programado (RUAT y SOAT son solo recordatorio oficial, 0 intermediación).`
        );
      }
    } finally {
      setBillerBusy(false);
    }
  }

  const cardStyle: React.CSSProperties = {
    backgroundColor: colors.panel,
    border: `${colors.borderWidth} solid ${colors.border}`,
    borderRadius: "16px",
    padding: isMobile ? "16px" : "22px"
  };

  const moneyCardStyle: React.CSSProperties = {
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

  const secondaryBtn: React.CSSProperties = {
    minHeight: "44px",
    padding: "9px 14px",
    borderRadius: "10px",
    border: `${colors.borderWidth} solid ${colors.border}`,
    backgroundColor: colors.solidMoneyBg,
    color: colors.text,
    fontWeight: 600,
    fontSize: "14px",
    cursor: "pointer"
  };

  const perPersonMinor = Math.round((Math.max(1, splitTotalBs) * 100) / Math.max(1, splitPeople));

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: "18px" }}>
      {/* Clean 4 Sub-Pills inside Facturas y Pagos */}
      <div
        role="tablist"
        aria-label="Módulos de Facturas y Pagos"
        style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}
      >
        {[
          { id: "f110" as const, label: "Form. 110 (13%)" },
          { id: "services" as const, label: "Servicios, RUAT y SOAT" },
          { id: "groups" as const, label: "Expensas, Colegio y Amigos" },
          { id: "topups" as const, label: "Recargas y Exterior" }
        ].map((t) => {
          const active = subTab === t.id;
          return (
            <button
              key={t.id}
              type="button"
              role="tab"
              aria-selected={active}
              data-testid={`consumer-bills-subtab-${t.id}`}
              onClick={() => setSubTab(t.id)}
              style={{
                minHeight: "42px",
                padding: "8px 14px",
                borderRadius: "999px",
                border: `${colors.borderWidth} solid ${active ? colors.accent : colors.border}`,
                backgroundColor: active ? colors.accent : colors.panel,
                color: active ? colors.accentText : colors.text,
                fontWeight: 700,
                fontSize: "13px",
                cursor: "pointer"
              }}
            >
              {t.label}
            </button>
          );
        })}
      </div>

      {/* 1. FORMULARIO 110 (13%) + REAL .ZIP + OPENAI VISION + XML UPLOAD + 2x1 */}
      {subTab === "f110" && (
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
                Facturas vigentes (120 días) · Paquete real `.zip` (CSV + JSON + XMLs) sin duplicar gastos
              </div>
            </div>
            <button
              type="button"
              data-testid="consumer-bills-download-zip"
              onClick={() => void onDownloadF110Zip()}
              style={primaryBtn}
            >
              Descargar paquete .ZIP F-110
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

          <div style={{ ...moneyCardStyle, marginBottom: "16px", display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: "12px" }}>
            <AppetiteProgressRing
              percent={
                snapshot.budgetView.postedExpensesMinor > 0
                  ? Math.min(100, (snapshot.budgetView.fiscalBackedPortionMinor / snapshot.budgetView.postedExpensesMinor) * 100)
                  : snapshot.siatInvoices.length > 0
                    ? 100
                    : 0
              }
              label="Respaldo fiscal Form. 110"
              sublabel={`${snapshot.siatInvoices.length} factura(s) vigentes · 13% RC-IVA: ${formatMoneyMinor(snapshot.valid120dRcIva13Minor)}`}
            />
          </div>

          {/* Upload Photo (OpenAI Vision store=false) + Upload .XML */}
          <div style={{ ...moneyCardStyle, marginBottom: "16px", display: "flex", flexDirection: "column", gap: "10px" }}>
            <div style={{ fontWeight: 800, fontSize: "14px" }}>
              Agregar factura o recibo (Foto IA, archivo `.xml` o enlace SIAT)
            </div>
            <label style={{ display: "flex", alignItems: "center", gap: "8px", fontSize: "12px", color: colors.muted }}>
              <input
                type="checkbox"
                data-testid="consumer-bills-ocr-consent-checkbox"
                checked={ocrPrivacyAck}
                onChange={(e) => setOcrPrivacyAck(e.target.checked)}
                style={{ width: "18px", height: "18px" }}
              />
              <span>
                Autorizo lectura visual puntual con `store=false` (sin entrenamiento de modelos; retención operativa máx. 30 días API). Quitamos EXIF/GPS en tu dispositivo y nunca enviamos QRs de pago a IA.
              </span>
            </label>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
              <input
                ref={receiptPhotoRef}
                type="file"
                accept="image/*"
                aria-label="Subir foto de recibo o factura"
                style={{ display: "none" }}
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  if (f) void handleReceiptPhotoSelected(f);
                  e.target.value = "";
                }}
              />
              <button
                type="button"
                data-testid="consumer-bills-ocr-photo-btn"
                disabled={ocrBusy}
                onClick={() => receiptPhotoRef.current?.click()}
                style={primaryBtn}
              >
                {ocrBusy ? "Leyendo foto..." : "📷 Subir foto recibo/factura"}
              </button>

              <input
                ref={xmlUploadRef}
                type="file"
                accept=".xml,text/xml,application/xml"
                aria-label="Subir archivo XML SIAT"
                style={{ display: "none" }}
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  if (!f) return;
                  const reader = new FileReader();
                  reader.onload = () => {
                    const txt = typeof reader.result === "string" ? reader.result : "";
                    if (txt.trim()) void onImportSiatRaw(txt);
                  };
                  reader.readAsText(f, "utf-8");
                  e.target.value = "";
                }}
              />
              <button
                type="button"
                data-testid="consumer-bills-upload-xml-btn"
                onClick={() => xmlUploadRef.current?.click()}
                style={secondaryBtn}
              >
                📄 Subir archivo .XML
              </button>
              <button
                type="button"
                onClick={() => void onImportSiatRaw(SAMPLE_SIAT_XML_CRE_HOME)}
                style={secondaryBtn}
              >
                Probar factura CRE
              </button>
            </div>

            {ocrDraft && (
              <div
                style={{
                  padding: "12px",
                  borderRadius: "10px",
                  backgroundColor: colors.okBg,
                  color: colors.okText,
                  display: "flex",
                  flexWrap: "wrap",
                  justifyContent: "space-between",
                  alignItems: "center",
                  gap: "10px"
                }}
              >
                <div style={{ fontSize: "13px" }}>
                  <strong>Borrador de gasto leído ({ocrDraft.modelUsed}):</strong> {ocrDraft.merchantName} ·{" "}
                  <strong>{formatMoneyMinor(ocrDraft.amountMinor)}</strong>
                  {ocrDraft.nitEmisor ? ` · NIT ${ocrDraft.nitEmisor}` : ""}
                  <div style={{ fontSize: "11px", marginTop: "2px" }}>
                    Se guarda como apunte de gasto (sin crédito fiscal 13%; para F-110 oficial sube el archivo `.xml` o QR SIAT).
                  </div>
                </div>
                <div style={{ display: "flex", gap: "8px" }}>
                  <button
                    type="button"
                    onClick={() => {
                      void apiPost("/api/bolivia/v1/confirm-a1-draft", {
                        rawPrompt: `OCR recibo ${ocrDraft.merchantName}`,
                        kind: "HOME_EXPENSE",
                        titleEs: `${ocrDraft.merchantName}${ocrDraft.numeroFactura ? ` #${ocrDraft.numeroFactura}` : ""}`,
                        amountMinor: ocrDraft.amountMinor,
                        nitOrRef: ocrDraft.nitEmisor
                      }).then((saved) => {
                        if (!saved && apiBaseUrl !== undefined) {
                          onToast("No pudimos guardar el borrador en el servidor. Intenta nuevamente.");
                          return;
                        }
                        setOcrDraft(null);
                        onToast(`Apunte de gasto guardado (${formatMoneyMinor(ocrDraft.amountMinor)}). Para crédito 13% F-110 adjunta tu XML/QR SIAT.`);
                        void onRefreshState();
                      });
                    }}
                    style={primaryBtn}
                  >
                    Guardar como apunte de gasto
                  </button>
                  <button type="button" onClick={() => setOcrDraft(null)} style={secondaryBtn}>
                    Descartar
                  </button>
                </div>
              </div>
            )}

            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
              <label htmlFor="consumer-siat-paste-url" style={{ position: "absolute", left: "-9999px" }}>
                Pegar enlace SIAT o XML
              </label>
              <input
                id="consumer-siat-paste-url"
                type="text"
                value={siatPasteInput}
                onChange={(e) => setSiatPasteInput(e.target.value)}
                placeholder="Pega enlace QR SIAT (https://siat.impuestos.gob.bo/...) o texto XML"
                style={{ ...inputStyle, flex: "1 1 240px" }}
              />
              <button
                type="button"
                onClick={() => {
                  if (!siatPasteInput.trim()) return;
                  void onImportSiatRaw(siatPasteInput).then(() => setSiatPasteInput(""));
                }}
                style={secondaryBtn}
              >
                Guardar enlace
              </button>
            </div>
          </div>

          {/* Invoice List + Inline 2x1 Amount Confirmation for PENDIENTE_MONTO */}
          <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
            {snapshot.siatInvoices.map((inv) => (
              <div
                key={inv.id}
                style={{
                  ...moneyCardStyle,
                  display: "flex",
                  flexDirection: "column",
                  gap: "8px"
                }}
              >
                <div
                  style={{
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
                      Fecha {inv.issuedDateIso} · Estado: <strong>{inv.fiscalState}</strong> ·{" "}
                      {inv.linkedPlannerTxIds.length > 0 ? "Enlazada a tu pago" : "Registrada"}
                    </div>
                  </div>
                  <div style={{ textAlign: isMobile ? "left" : "right" }}>
                    <div style={{ fontWeight: 800, fontSize: "15px" }}>
                      {inv.fiscalState === "PENDIENTE_MONTO"
                        ? "Monto por confirmar"
                        : formatMoneyMinor(inv.totalMinor)}
                    </div>
                    <div style={{ fontSize: "13px", fontWeight: 700, color: colors.okText }}>
                      Crédito 13%: +{formatMoneyMinor(inv.credit13Minor)}
                    </div>
                  </div>
                </div>

                {inv.fiscalState === "PENDIENTE_MONTO" && (
                  <div
                    style={{
                      display: "flex",
                      flexWrap: "wrap",
                      gap: "8px",
                      alignItems: "center",
                      padding: "8px 10px",
                      borderRadius: "10px",
                      backgroundColor: colors.warnBg,
                      color: colors.warnText
                    }}
                  >
                    <span style={{ fontSize: "12px", fontWeight: 700 }}>
                      2×1 SIAT: el QR no incluía monto. Confírmalo en Bs:
                    </span>
                    <input
                      type="number"
                      step="0.01"
                      aria-label={`Confirmar monto en bolivianos para factura ${inv.numeroFactura}`}
                      value={pendingAmountsById[inv.id] ?? ""}
                      onChange={(e) =>
                        setPendingAmountsById((prev) => ({ ...prev, [inv.id]: e.target.value }))
                      }
                      placeholder="Ej. 142.50"
                      style={{ ...inputStyle, width: "120px", minHeight: "38px" }}
                    />
                    <button
                      type="button"
                      onClick={() => void handleConfirmPendingSiatAmount(inv.id)}
                      style={{ ...primaryBtn, minHeight: "38px", padding: "6px 12px", fontSize: "12px" }}
                    >
                      Confirmar monto (13%)
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        </section>
      )}

      {/* 2. SERVICIOS BÁSICOS, RUAT Y SOAT */}
      {subTab === "services" && (
        <section aria-label="Servicios básicos, RUAT y SOAT" data-testid="consumer-bills-services-panel" style={cardStyle}>
          <h2 style={{ margin: "0 0 6px", fontSize: "18px", fontWeight: 800 }}>
            Servicios básicos, RUAT y SOAT
          </h2>
          <p style={{ margin: "0 0 14px", fontSize: "13px", color: colors.muted }}>
            Consulta tus servicios domiciliarios (CRE, DELAPAZ, ELFEC, SAGUAPAC) o programa recordatorios oficiales de RUAT y UNIVIDA SOAT sin intermediación.
          </p>
          <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(3, 1fr)", gap: "10px" }}>
            <label style={{ fontSize: "12px", fontWeight: 700 }}>
              Tipo de consulta
              <select
                value={billerEco}
                onChange={(e) => {
                  const v = e.target.value as typeof billerEco;
                  setBillerEco(v);
                  setBillerCode(
                    v === "SINTESIS_PAGOSNET"
                      ? "CRE"
                      : v === "RUAT_REMINDER_ONLY"
                        ? "RUAT_VEHICULOS"
                        : "UNIVIDA_SOAT"
                  );
                }}
                style={{ ...inputStyle, marginTop: "4px" }}
              >
                <option value="SINTESIS_PAGOSNET">Servicios Básicos (Luz/Agua/Gas)</option>
                <option value="RUAT_REMINDER_ONLY">RUAT Vehículos/Inmuebles (Solo recordatorio)</option>
                <option value="UNIVIDA_SOAT_REMINDER_ONLY">UNIVIDA SOAT (Solo recordatorio)</option>
              </select>
            </label>
            <label style={{ fontSize: "12px", fontWeight: 700 }}>
              Empresa / Ente
              <select
                value={billerCode}
                onChange={(e) => setBillerCode(e.target.value)}
                style={{ ...inputStyle, marginTop: "4px" }}
              >
                {billerEco === "SINTESIS_PAGOSNET" ? (
                  <>
                    <option value="CRE">CRE (Santa Cruz)</option>
                    <option value="DELAPAZ">DELAPAZ (La Paz)</option>
                    <option value="ELFEC">ELFEC (Cochabamba)</option>
                    <option value="SAGUAPAC">SAGUAPAC (Agua SCZ)</option>
                  </>
                ) : billerEco === "RUAT_REMINDER_ONLY" ? (
                  <>
                    <option value="RUAT_VEHICULOS">RUAT Vehículos</option>
                    <option value="RUAT_INMUEBLES">RUAT Inmuebles</option>
                  </>
                ) : (
                  <option value="UNIVIDA_SOAT">UNIVIDA SOAT</option>
                )}
              </select>
            </label>
            <label style={{ fontSize: "12px", fontWeight: 700 }}>
              Código fijo / Placa
              <input
                type="text"
                value={billerRef}
                onChange={(e) => setBillerRef(e.target.value)}
                style={{ ...inputStyle, marginTop: "4px" }}
              />
            </label>
          </div>
          <div style={{ marginTop: "12px" }}>
            <button
              type="button"
              data-testid="consumer-biller-lookup-btn"
              disabled={billerBusy}
              onClick={() => void handleBillerLookup()}
              style={primaryBtn}
            >
              {billerBusy ? "Consultando..." : "Consultar estado / recordatorio"}
            </button>
          </div>
          {billerResult ? (
            <div style={{ ...moneyCardStyle, marginTop: "12px", fontSize: "13px", fontWeight: 600 }}>
              {billerResult}
            </div>
          ) : null}
        </section>
      )}

      {/* 3. EXPENSAS, COLEGIO ALU-*, PASANAKU Y DIVIDIR CUENTA (0 CUSTODIA) */}
      {subTab === "groups" && (
        <section
          aria-label="Expensas, Colegio, Pasanaku y Dividir Cuenta sin custodia"
          data-testid="consumer-bills-groups-panel"
          style={{ display: "flex", flexDirection: "column", gap: "14px" }}
        >
          <div style={{ ...cardStyle, display: "flex", flexDirection: "column", gap: "12px" }}>
            <div>
              <h2 style={{ margin: 0, fontSize: "18px", fontWeight: 800 }}>
                Expensas de Condominio y Cuotas Escolares (Bs 0,00 custodia)
              </h2>
              <p style={{ margin: "4px 0 0", fontSize: "13px", color: colors.muted }}>
                Cada pago va directo a la cuenta del condominio o colegio. En colegios usamos códigos opacos (`ALU-*`) con cero datos personales de menores.
              </p>
            </div>
            <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(3, 1fr)", gap: "10px" }}>
              <label style={{ fontSize: "12px", fontWeight: 700 }}>
                Tipo de libreta
                <select
                  value={groupKind}
                  onChange={(e) => setGroupKind(e.target.value as typeof groupKind)}
                  style={{ ...inputStyle, marginTop: "4px" }}
                >
                  <option value="CONDO_EXPENSE">Expensas Condominio</option>
                  <option value="SCHOOL_FEE_OPAQUE">Colegio (Códigos ALU-* · 0 PII menores)</option>
                </select>
              </label>
              <label style={{ fontSize: "12px", fontWeight: 700 }}>
                Cuota por unidad (Bs)
                <input
                  type="number"
                  value={groupAmountBs}
                  onChange={(e) => setGroupAmountBs(Number(e.target.value))}
                  style={{ ...inputStyle, marginTop: "4px" }}
                />
              </label>
              <label style={{ fontSize: "12px", fontWeight: 700 }}>
                {groupKind === "SCHOOL_FEE_OPAQUE" ? "Cantidad alumnos (auto ALU-*)" : "Departamentos / unidades"}
                <input
                  type="text"
                  value={groupUnits}
                  onChange={(e) => setGroupUnits(e.target.value)}
                  style={{ ...inputStyle, marginTop: "4px" }}
                />
              </label>
            </div>
            <div>
              <button
                type="button"
                data-testid="consumer-create-group-btn"
                onClick={() => {
                  const units = groupUnits
                    .split(",")
                    .map((s) => s.trim())
                    .filter(Boolean);
                  const currentYm = new Date().toISOString().slice(0, 7);
                  const schoolCount = Math.max(1, Math.min(20, Number.parseInt(groupUnits, 10) || units.length || 3));
                  void apiPost("/api/bolivia/v1/group-collection", {
                    kind: groupKind,
                    periodKey: currentYm,
                    beneficiaryMerchantId: groupKind === "SCHOOL_FEE_OPAQUE" ? "colegio-aleman" : "condo-equipetrol",
                    unitCodes: groupKind === "SCHOOL_FEE_OPAQUE" ? [] : units,
                    unitAmountMinor: Math.max(1000, Math.round(groupAmountBs * 100)),
                    serverGeneratedSchoolUnitCount: groupKind === "SCHOOL_FEE_OPAQUE" ? schoolCount : 0
                  }).then((created) => {
                    if (!created && apiBaseUrl !== undefined) {
                      setGroupFeedback("No pudimos crear la libreta en el servidor. Revisa los datos e intenta nuevamente.");
                      return;
                    }
                    setGroupFeedback(
                      groupKind === "SCHOOL_FEE_OPAQUE"
                        ? `Libreta escolar (${currentYm}) creada con ${schoolCount} códigos opacos ALU-* (0 nombres de menores, pago directo).`
                        : `Expensas (${currentYm}) creadas para ${units.length || 3} unidades (pago directo al condominio, Bs 0,00 custodia).`
                    );
                    void onRefreshState();
                  });
                }}
                style={primaryBtn}
              >
                Crear libreta directa
              </button>
            </div>
          </div>

          <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "14px" }}>
            {/* Pasanaku 0 custodia (Ley 393) */}
            <div style={{ ...cardStyle, display: "flex", flexDirection: "column", gap: "10px" }}>
              <h3 style={{ margin: 0, fontSize: "16px", fontWeight: 800 }}>
                Libreta Pasanaku (0 custodia · Ley 393)
              </h3>
              <p style={{ margin: 0, fontSize: "12px", color: colors.muted }}>
                Solo organiza turnos y recordatorios. Zensy jamás recibe ni custodia aportes del grupo.
              </p>
              <input
                aria-label="Nombre del Pasanaku"
                type="text"
                value={pasanakuName}
                onChange={(e) => setPasanakuName(e.target.value)}
                style={inputStyle}
              />
              <input
                aria-label="Participantes separados por coma"
                type="text"
                value={pasanakuParticipants}
                onChange={(e) => setPasanakuParticipants(e.target.value)}
                placeholder="Ej. Elena, Carlos, Sofía, Diego"
                style={inputStyle}
              />
              <AppetiteAvatarGroup
                labels={pasanakuParticipants
                  .split(",")
                  .map((s) => s.trim())
                  .filter(Boolean)}
              />
              <button
                type="button"
                onClick={() => {
                  const aliases = pasanakuParticipants
                    .split(",")
                    .map((s) => s.trim())
                    .filter(Boolean);
                  if (aliases.length < 2) {
                    setGroupFeedback("Ingresa al menos 2 participantes separados por coma.");
                    return;
                  }
                  const todayIso = new Date().toISOString().slice(0, 10);
                  void apiPost("/api/bolivia/v1/pasanaku", {
                    groupAlias: pasanakuName,
                    participantAliases: aliases,
                    startDateIso: todayIso,
                    disclaimerAccepted: true
                  }).then((created) => {
                    if (!created && apiBaseUrl !== undefined) {
                      setGroupFeedback("No pudimos crear la libreta Pasanaku en el servidor. Intenta nuevamente.");
                      return;
                    }
                    setGroupFeedback(
                      `Libreta Pasanaku "${pasanakuName}" creada para ${aliases.length} participantes (0 custodia · Ley 393).`
                    );
                    void onRefreshState();
                  });
                }}
                style={secondaryBtn}
              >
                Crear libreta Pasanaku
              </button>
            </div>

            {/* Dividir cuenta entre amigos (0 custodia) */}
            <div style={{ ...cardStyle, display: "flex", flexDirection: "column", gap: "10px" }}>
              <h3 style={{ margin: 0, fontSize: "16px", fontWeight: 800 }}>
                Dividir cuenta entre amigos (0 custodia)
              </h3>
              <input
                aria-label="Concepto de la cuenta compartida"
                type="text"
                value={splitTitle}
                onChange={(e) => setSplitTitle(e.target.value)}
                style={inputStyle}
              />
              <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "8px" }}>
                <label style={{ fontSize: "12px" }}>
                  Total cuenta (Bs)
                  <input
                    type="number"
                    value={splitTotalBs}
                    onChange={(e) => setSplitTotalBs(Number(e.target.value))}
                    style={inputStyle}
                  />
                </label>
                <label style={{ fontSize: "12px" }}>
                  Personas
                  <input
                    type="number"
                    min={2}
                    max={30}
                    value={splitPeople}
                    onChange={(e) => setSplitPeople(Number(e.target.value))}
                    style={inputStyle}
                  />
                </label>
              </div>
              <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: "8px" }}>
                <div style={{ fontSize: "15px", fontWeight: 800, color: colors.okText }}>
                  Toca {formatMoneyMinor(perPersonMinor)} por persona (directo a tu cuenta)
                </div>
                <AppetiteAvatarGroup
                  labels={Array.from(
                    { length: Math.min(12, Math.max(1, Number(splitPeople) || 1)) },
                    (_, i) => `P${i + 1}`
                  )}
                />
              </div>
              <button
                type="button"
                onClick={() => {
                  const msg = `Cuenta compartida (${splitTitle}): Total ${formatMoneyMinor(splitTotalBs * 100)} entre ${splitPeople} personas = ${formatMoneyMinor(perPersonMinor)} c/u. Transfiere directo por QR Simple (Zensy 0 custodia).`;
                  if (typeof window !== "undefined") {
                    window.open(`https://wa.me/?text=${encodeURIComponent(msg)}`, "_blank", "noopener,noreferrer");
                  }
                  setGroupFeedback(`Resumen de división listo: ${formatMoneyMinor(perPersonMinor)} por persona.`);
                }}
                style={secondaryBtn}
              >
                Compartir monto por WhatsApp
              </button>
            </div>
          </div>

          {groupFeedback ? (
            <div style={{ ...moneyCardStyle, color: colors.okText, fontSize: "13px", fontWeight: 700 }}>
              {groupFeedback}
            </div>
          ) : null}
        </section>
      )}

      {/* 4. RECARGAS Y PAGO FAMILIAR DESDE EL EXTERIOR */}
      {subTab === "topups" && (
        <section aria-label="Recargas móviles y pagos familiares" style={cardStyle}>
          <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "14px" }}>
            <div style={moneyCardStyle}>
              <div style={{ fontWeight: 700, fontSize: "15px", marginBottom: "8px" }}>
                Recarga celular Bolivia (Entel · Tigo · Viva)
              </div>
              <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
                <select
                  aria-label="Operadora móvil"
                  value={topupOp}
                  onChange={(e) => setTopupOp(e.target.value as typeof topupOp)}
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
                    const phoneClean = topupPhone.replace(/\D/g, "");
                    const amtMinor = Math.round(topupAmountBs * 100);
                    if (phoneClean.length !== 8) {
                      setSecondaryResult("Ingresa un número celular boliviano válido de 8 dígitos.");
                      return;
                    }
                    if (!Number.isFinite(amtMinor) || amtMinor < 500 || amtMinor > 50_000) {
                      setSecondaryResult("El monto de recarga debe estar entre Bs 5,00 y Bs 500,00.");
                      return;
                    }
                    void apiPost("/api/bolivia/v1/mobile-topup", {
                      operatorCode: topupOp,
                      boliviaPhone8Digits: phoneClean,
                      packageBobMinor: amtMinor
                    }).then((res) => {
                      if (!res && apiBaseUrl !== undefined) {
                        setSecondaryResult("No pudimos procesar la recarga con el servidor. Tu saldo no fue debitado.");
                        return;
                      }
                      setSecondaryResult(
                        `Recarga ${topupOp} de ${formatMoneyMinor(amtMinor)} al ${phoneClean} procesada.`
                      );
                      void onRefreshState();
                    });
                  }}
                  style={primaryBtn}
                >
                  Recargar ahora
                </button>
              </div>
            </div>

            <div style={moneyCardStyle}>
              <div style={{ fontWeight: 700, fontSize: "15px", marginBottom: "8px" }}>
                Pagar servicio familiar desde el exterior (USD → BOB)
              </div>
              <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
                <input
                  aria-label="Nombre del familiar"
                  type="text"
                  value={diasporaAlias}
                  onChange={(e) => setDiasporaAlias(e.target.value)}
                  style={inputStyle}
                />
                <select
                  aria-label="Empresa de servicio familiar"
                  value={diasporaBillerCode}
                  onChange={(e) => setDiasporaBillerCode(e.target.value)}
                  style={inputStyle}
                >
                  <option value="CRE_SCZ">CRE (Luz Santa Cruz)</option>
                  <option value="DELAPAZ">DELAPAZ (Luz La Paz)</option>
                  <option value="ELFEC">ELFEC (Luz Cochabamba)</option>
                  <option value="SAGUAPAC">SAGUAPAC (Agua Santa Cruz)</option>
                </select>
                <input
                  aria-label="Código fijo o medidor del familiar"
                  type="text"
                  value={diasporaCustomerRef}
                  onChange={(e) => setDiasporaCustomerRef(e.target.value)}
                  placeholder="Código fijo / medidor (ej. 10044229)"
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
                    const cleanRef = diasporaCustomerRef.trim();
                    const amtMinor = Math.round(diasporaAmountBs * 100);
                    if (cleanRef.length < 3) {
                      setSecondaryResult("Ingresa el código fijo o medidor exacto del servicio de tu familiar.");
                      return;
                    }
                    if (!Number.isFinite(amtMinor) || amtMinor < 1_000 || amtMinor > 2_000_000) {
                      setSecondaryResult("El monto debe estar entre Bs 10,00 y Bs 20.000,00.");
                      return;
                    }
                    void apiPost("/api/bolivia/v1/diaspora-bill-pay", {
                      beneficiaryAliasBo: diasporaAlias,
                      ecosystem: "SINTESIS_PAGOSNET",
                      billerCode: diasporaBillerCode,
                      customerReference: cleanRef,
                      billAmountBobMinor: amtMinor
                    }).then((res) => {
                      if (!res && apiBaseUrl !== undefined) {
                        setSecondaryResult("No pudimos completar el pago familiar con el servidor. Verifica el código e intenta de nuevo.");
                        return;
                      }
                      setSecondaryResult(
                        `Servicio ${diasporaBillerCode} (${cleanRef}) para ${diasporaAlias} (${formatMoneyMinor(amtMinor)}) enviado directo al ente recaudador.`
                      );
                      void onRefreshState();
                    });
                  }}
                  style={secondaryBtn}
                >
                  Pagar factura familiar
                </button>
              </div>
            </div>
          </div>
          {secondaryResult ? (
            <div style={{ marginTop: "12px", fontSize: "13px", fontWeight: 700, color: colors.okText }}>
              {secondaryResult}
            </div>
          ) : null}
        </section>
      )}
    </div>
  );
};

export default ConsumerBillsAndGroupsPanel;
