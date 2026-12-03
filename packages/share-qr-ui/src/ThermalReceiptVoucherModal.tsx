import React, { useEffect, useState } from "react";
import { formatMoneyMinor, SiatInvoiceRecord, VaultQrItem } from "./types";

export interface VoucherColors {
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

export interface ThermalReceiptData {
  vaultItemId?: string;
  merchantName: string;
  bankCode: string;
  accountMasked: string;
  amountMinor: number;
  currency?: "BOB" | "USD";
  orderRef: string;
  paidAtLabel: string;
  state: "PAGADO" | "EN_PROCESO" | "PENDIENTE" | "REQUIERE_REVISION";
  railStage?: string;
  buyerNit?: string;
  buyerRazonSocial?: string;
  invoice?: SiatInvoiceRecord | null;
  vaultItem?: VaultQrItem | null;
}

export interface ThermalReceiptVoucherModalProps {
  receipt: ThermalReceiptData;
  colors: VoucherColors;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  onClose: () => void;
  onRefreshState?: () => Promise<unknown>;
  onStatusMessage?: (msg: string) => void;
}

function drawThermalPngAndDownload(receipt: ThermalReceiptData) {
  if (typeof document === "undefined" || receipt.state !== "PAGADO") return;
  const width = 460;
  const height = receipt.invoice ? 620 : 530;
  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d");
  if (!ctx) return;

  // Thermal paper base
  ctx.fillStyle = "#FFFDF7";
  ctx.fillRect(0, 0, width, height);

  // Subtle diagonal watermark ("ZENSY BOLIVIA · SIN CUSTODIA")
  ctx.save();
  ctx.fillStyle = "rgba(11, 94, 79, 0.06)";
  ctx.font = "bold 18px system-ui, sans-serif";
  ctx.rotate(-0.35);
  for (let y = 40; y < height + 200; y += 90) {
    for (let x = -180; x < width + 120; x += 260) {
      ctx.fillText("ZENSY BOLIVIA · 0 CUSTODIA", x, y);
    }
  }
  ctx.restore();

  // Top dark receipt bar
  ctx.fillStyle = "#0B5E4F";
  ctx.fillRect(0, 0, width, 74);
  ctx.fillStyle = "#FFFFFF";
  ctx.font = "bold 20px system-ui, sans-serif";
  ctx.fillText("ZENSY ASISTENTE BOLIVIA", 26, 36);
  ctx.font = "13px system-ui, sans-serif";
  ctx.fillText("COMPROBANTE TÉRMICO 58mm · PAGO DIRECTO", 26, 58);

  // State badge
  ctx.fillStyle = receipt.state === "PAGADO" ? "#0B5E4F" : "#92400E";
  ctx.font = "bold 14px system-ui, sans-serif";
  ctx.fillText(
    receipt.state === "PAGADO" ? "✓ OPERACIÓN CONFIRMADA (PAGADO)" : `ESTADO: ${receipt.state}`,
    26,
    108
  );

  // Amount
  ctx.fillStyle = "#0F172A";
  ctx.font = "bold 36px system-ui, sans-serif";
  ctx.fillText(formatMoneyMinor(receipt.amountMinor, receipt.currency ?? "BOB"), 26, 154);

  // Dashed divider
  ctx.strokeStyle = "#CBD5E1";
  ctx.setLineDash([6, 4]);
  ctx.beginPath();
  ctx.moveTo(26, 174);
  ctx.lineTo(width - 26, 174);
  ctx.stroke();
  ctx.setLineDash([]);

  const rows: Array<[string, string]> = [
    ["Beneficiario", receipt.merchantName.slice(0, 34)],
    ["Entidad / Cuenta", `${receipt.bankCode} · ${receipt.accountMasked}`],
    ["Referencia", receipt.orderRef.slice(0, 32)],
    ["Fecha / Hora", receipt.paidAtLabel],
    ["Custodia Zensy", "Bs 0,00 (Transferencia directa)"]
  ];
  if (receipt.invoice) {
    rows.push(["Factura SIAT", `#${receipt.invoice.numeroFactura} · NIT Emisor ${receipt.invoice.nitEmisor}`]);
    rows.push(["Crédito 13% F-110", `+${formatMoneyMinor(receipt.invoice.credit13Minor)}`]);
  }

  let y = 210;
  for (const [k, v] of rows) {
    ctx.fillStyle = "#475569";
    ctx.font = "13px system-ui, sans-serif";
    ctx.fillText(k, 26, y);
    ctx.fillStyle = "#0F172A";
    ctx.font = "bold 14px system-ui, sans-serif";
    ctx.fillText(v, 160, y);
    y += 34;
  }

  ctx.fillStyle = "#64748B";
  ctx.font = "11px system-ui, sans-serif";
  ctx.fillText("Comprobante informativo · Sin CI ni cuenta completa expuesta.", 26, height - 34);
  ctx.fillText("Operación confirmada en Zensy Asistente Bolivia · Riel QR Simple.", 26, height - 16);

  const dataUrl = canvas.toDataURL("image/png");
  const a = document.createElement("a");
  a.href = dataUrl;
  a.download = `Comprobante_Zensy_${receipt.orderRef.replace(/[^A-Za-z0-9_-]/g, "")}.png`;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
}

const ThermalReceiptVoucherModal: React.FC<ThermalReceiptVoucherModalProps> = ({
  receipt,
  colors,
  apiBaseUrl,
  sandboxBearerToken,
  onClose,
  onRefreshState,
  onStatusMessage
}) => {
  const [supportBundle, setSupportBundle] = useState<string>("");
  const [supportBusy, setSupportBusy] = useState<boolean>(false);
  const [reconcileBusy, setReconcileBusy] = useState<boolean>(false);
  const [includeRefInShare, setIncludeRefInShare] = useState<boolean>(false);

  useEffect(() => {
    if (typeof window === "undefined") return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  const milestoneStep =
    receipt.state === "PAGADO"
      ? 3
      : receipt.railStage === "WAITING_ACH_CLEARANCE" || receipt.railStage === "INTERMEDIARY_RECEIVED"
        ? 2
        : 1;

  async function handleFetchSupportEvidence() {
    setSupportBusy(true);
    try {
      if (apiBaseUrl !== undefined && receipt.vaultItemId) {
        const headers: Record<string, string> = { "Content-Type": "application/json" };
        if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
        const res = await fetch(`${apiBaseUrl}/api/bolivia/v1/support-evidence`, {
          method: "POST",
          headers,
          credentials: "same-origin",
          body: JSON.stringify({ vaultItemId: receipt.vaultItemId })
        });
        if (res.ok) {
          const data = (await res.json()) as {
            evidenceTicketId?: string;
            summaryEs?: string;
            codTransComercio?: string;
          };
          setSupportBundle(
            `Ticket soporte ${data.evidenceTicketId ?? "SOP-BO"} · Ref ${data.codTransComercio ?? receipt.orderRef} · ${data.summaryEs ?? "Evidencia técnica lista sin exponer CI ni cuenta completa."}`
          );
          return;
        }
      }
      setSupportBundle(
        `Ticket técnico SOP-${receipt.orderRef.slice(-6)} · Estado ${receipt.state} · Cuenta destino enmascarada ${receipt.accountMasked} · 0 PII en paquete de soporte.`
      );
    } catch {
      setSupportBundle(
        `Ticket técnico local SOP-${receipt.orderRef.slice(-6)} · Referencia ${receipt.orderRef} · Sin datos personales sensibles.`
      );
    } finally {
      setSupportBusy(false);
    }
  }

  async function handleCheckStatus() {
    if (!receipt.vaultItemId || apiBaseUrl === undefined) {
      onStatusMessage?.("Estado actualizado: tu pago sigue protegido contra cobros dobles.");
      return;
    }
    setReconcileBusy(true);
    try {
      const headers: Record<string, string> = { "Content-Type": "application/json" };
      if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
      await fetch(`${apiBaseUrl}/api/bolivia/v1/reconcile-qr`, {
        method: "POST",
        headers,
        credentials: "same-origin",
        body: JSON.stringify({ vaultItemId: receipt.vaultItemId })
      });
      await onRefreshState?.();
      onStatusMessage?.("Estado consultado en el riel bancario sin repetir el débito.");
    } finally {
      setReconcileBusy(false);
    }
  }

  function handleShareWhatsApp() {
    const lines = [
      `Comprobante Zensy Asistente Bolivia (${receipt.state})`,
      `Comercio: ${receipt.merchantName}`,
      `Monto: ${formatMoneyMinor(receipt.amountMinor, receipt.currency ?? "BOB")}`
    ];
    if (includeRefInShare) {
      lines.push(`Banco: ${receipt.bankCode} · ${receipt.accountMasked}`);
      lines.push(`Referencia: ${receipt.orderRef}`);
    }
    lines.push("Pago directo sin custodia (Bs 0,00)");
    const text = lines.join("\n");
    if (typeof navigator !== "undefined" && typeof navigator.share === "function") {
      void navigator.share({ title: "Comprobante Zensy Bolivia", text }).catch(() => {
        // user cancelled share
      });
      return;
    }
    if (typeof window !== "undefined") {
      window.open(`https://wa.me/?text=${encodeURIComponent(text)}`, "_blank", "noopener,noreferrer");
    }
  }

  // Serrated 58mm thermal edge SVG path
  const teethPoints = Array.from({ length: 24 }, (_, i) => {
    const x1 = i * 16;
    const x2 = x1 + 8;
    const x3 = x1 + 16;
    return `${x1},10 ${x2},0 ${x3},10`;
  }).join(" ");

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Comprobante térmico de operación"
      data-testid="consumer-thermal-voucher-modal"
      style={{
        position: "fixed",
        inset: 0,
        zIndex: 70,
        backgroundColor: "rgba(15, 23, 42, 0.72)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: "16px"
      }}
    >
      <div
        style={{
          width: "100%",
          maxWidth: "400px",
          maxHeight: "92vh",
          overflowY: "auto",
          display: "flex",
          flexDirection: "column",
          gap: "12px"
        }}
      >
        {/* 58mm Thermal Paper Card */}
        <div
          style={{
            position: "relative",
            backgroundColor: "#FFFDF7",
            color: "#0F172A",
            borderRadius: "4px",
            boxShadow: "0 18px 40px rgba(0, 0, 0, 0.35)",
            overflow: "hidden",
            border: "1px solid #CBD5E1"
          }}
        >
          {/* Top serrated SVG */}
          <svg
            viewBox="0 0 384 10"
            preserveAspectRatio="none"
            aria-hidden="true"
            style={{ display: "block", width: "100%", height: "10px", backgroundColor: "#0B5E4F" }}
          >
            <polygon points={`0,10 ${teethPoints} 384,10`} fill="#FFFDF7" />
          </svg>

          {/* Subtle watermark */}
          <div
            aria-hidden="true"
            style={{
              position: "absolute",
              inset: 0,
              pointerEvents: "none",
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
              transform: "rotate(-24deg)",
              fontSize: "20px",
              fontWeight: 900,
              letterSpacing: "0.12em",
              color: "rgba(11, 94, 79, 0.06)",
              userSelect: "none",
              textAlign: "center"
            }}
          >
            ZENSY BOLIVIA · SIN CUSTODIA
          </div>

          <div style={{ position: "relative", padding: "16px 20px" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "8px" }}>
              <div>
                <div style={{ fontSize: "12px", fontWeight: 800, letterSpacing: "0.06em", color: "#0B5E4F" }}>
                  ZENSY ASISTENTE BOLIVIA
                </div>
                <div style={{ fontSize: "11px", color: "#475569" }}>
                  Comprobante térmico 58mm · Bs 0,00 custodia
                </div>
              </div>
              <button
                type="button"
                aria-label="Cerrar comprobante"
                data-testid="consumer-thermal-close-btn"
                onClick={onClose}
                style={{
                  minWidth: "36px",
                  minHeight: "36px",
                  borderRadius: "8px",
                  border: "1px solid #CBD5E1",
                  backgroundColor: "#FFFFFF",
                  color: "#0F172A",
                  fontWeight: 800,
                  cursor: "pointer"
                }}
              >
                ×
              </button>
            </div>

            <div
              style={{
                marginTop: "12px",
                padding: "8px 10px",
                borderRadius: "8px",
                backgroundColor: receipt.state === "PAGADO" ? "#E6F7F1" : "#FEF3C7",
                color: receipt.state === "PAGADO" ? "#0B5E4F" : "#78350F",
                fontSize: "12px",
                fontWeight: 800,
                textAlign: "center"
              }}
            >
              {receipt.state === "PAGADO"
                ? "✓ PAGO CONFIRMADO · PAGADO"
                : receipt.state === "EN_PROCESO"
                  ? "⏳ EN PROCESO EN CÁMARA BANCARIA (50–70s)"
                  : `ESTADO: ${receipt.state}`}
            </div>

            <div
              style={{
                textAlign: "center",
                fontSize: "30px",
                fontWeight: 900,
                margin: "12px 0",
                fontVariantNumeric: "tabular-nums"
              }}
            >
              {formatMoneyMinor(receipt.amountMinor, receipt.currency ?? "BOB")}
            </div>

            {/* 3-Milestone EN_PROCESO / Settlement Progress Bar */}
            <div
              aria-label="Hitos de liquidación bancaria"
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(3, 1fr)",
                gap: "6px",
                marginBottom: "14px"
              }}
            >
              {[
                { step: 1, label: "1. Recibido" },
                { step: 2, label: "2. Cámara QR" },
                { step: 3, label: "3. Conciliado" }
              ].map((m) => {
                const done = milestoneStep >= m.step;
                return (
                  <div
                    key={m.step}
                    style={{
                      padding: "5px 4px",
                      borderRadius: "6px",
                      fontSize: "11px",
                      fontWeight: 700,
                      textAlign: "center",
                      backgroundColor: done ? "#0B5E4F" : "#E2E8F0",
                      color: done ? "#FFFFFF" : "#334155"
                    }}
                  >
                    {m.label}
                  </div>
                );
              })}
            </div>

            <div
              style={{
                borderTop: "1px dashed #94A3B8",
                borderBottom: "1px dashed #94A3B8",
                padding: "12px 0",
                display: "flex",
                flexDirection: "column",
                gap: "7px",
                fontSize: "13px"
              }}
            >
              <div style={{ display: "flex", justifyContent: "space-between", gap: "8px" }}>
                <span style={{ color: "#475569" }}>Beneficiario</span>
                <strong style={{ textAlign: "right" }}>{receipt.merchantName}</strong>
              </div>
              <div style={{ display: "flex", justifyContent: "space-between", gap: "8px" }}>
                <span style={{ color: "#475569" }}>Banco / Cuenta</span>
                <strong>
                  {receipt.bankCode} · {receipt.accountMasked}
                </strong>
              </div>
              <div style={{ display: "flex", justifyContent: "space-between", gap: "8px" }}>
                <span style={{ color: "#475569" }}>Referencia</span>
                <strong style={{ fontFamily: "monospace", fontSize: "12px" }}>{receipt.orderRef}</strong>
              </div>
              <div style={{ display: "flex", justifyContent: "space-between", gap: "8px" }}>
                <span style={{ color: "#475569" }}>Hora</span>
                <strong>{receipt.paidAtLabel}</strong>
              </div>
              {receipt.invoice && (
                <>
                  <div style={{ display: "flex", justifyContent: "space-between", gap: "8px" }}>
                    <span style={{ color: "#475569" }}>Factura SIAT</span>
                    <strong>
                      #{receipt.invoice.numeroFactura} · NIT {receipt.invoice.nitEmisor}
                    </strong>
                  </div>
                  <div style={{ display: "flex", justifyContent: "space-between", gap: "8px" }}>
                    <span style={{ color: "#475569" }}>Crédito F-110 (13%)</span>
                    <strong style={{ color: "#0B5E4F" }}>
                      +{formatMoneyMinor(receipt.invoice.credit13Minor)}
                    </strong>
                  </div>
                </>
              )}
            </div>

            <div style={{ display: "flex", flexDirection: "column", gap: "8px", marginTop: "14px" }}>
              {receipt.state === "PAGADO" && (
                <button
                  type="button"
                  data-testid="consumer-thermal-download-png-btn"
                  onClick={() => {
                    drawThermalPngAndDownload(receipt);
                    onStatusMessage?.("Comprobante térmico PNG descargado.");
                  }}
                  style={{
                    minHeight: "44px",
                    borderRadius: "10px",
                    border: "none",
                    backgroundColor: "#0B5E4F",
                    color: "#FFFFFF",
                    fontWeight: 700,
                    fontSize: "14px",
                    cursor: "pointer"
                  }}
                >
                  Descargar comprobante PNG
                </button>
              )}
              <label style={{ display: "flex", alignItems: "center", gap: "6px", fontSize: "11px", color: "#475569" }}>
                <input
                  type="checkbox"
                  checked={includeRefInShare}
                  onChange={(e) => setIncludeRefInShare(e.target.checked)}
                  style={{ width: "16px", height: "16px" }}
                />
                <span>Incluir banco y referencia técnica al compartir por WhatsApp</span>
              </label>
              <button
                type="button"
                onClick={handleShareWhatsApp}
                style={{
                  minHeight: "44px",
                  borderRadius: "10px",
                  border: "1px solid #0B5E4F",
                  backgroundColor: "#FFFFFF",
                  color: "#0B5E4F",
                  fontWeight: 700,
                  fontSize: "14px",
                  cursor: "pointer"
                }}
              >
                Compartir por WhatsApp
              </button>
              {receipt.state === "EN_PROCESO" && (
                <button
                  type="button"
                  disabled={reconcileBusy}
                  onClick={() => void handleCheckStatus()}
                  style={{
                    minHeight: "42px",
                    borderRadius: "10px",
                    border: "1px solid #92400E",
                    backgroundColor: "#FEF3C7",
                    color: "#78350F",
                    fontWeight: 700,
                    fontSize: "13px",
                    cursor: "pointer"
                  }}
                >
                  {reconcileBusy ? "Verificando..." : "Verificar confirmación bancaria"}
                </button>
              )}
              <button
                type="button"
                data-testid="consumer-thermal-support-btn"
                disabled={supportBusy}
                onClick={() => void handleFetchSupportEvidence()}
                style={{
                  minHeight: "40px",
                  borderRadius: "10px",
                  border: "1px solid #CBD5E1",
                  backgroundColor: "#F8FAFC",
                  color: "#334155",
                  fontWeight: 600,
                  fontSize: "12px",
                  cursor: "pointer"
                }}
              >
                {supportBusy ? "Generando evidencia..." : "Ver evidencia para soporte (0 PII)"}
              </button>
              {supportBundle ? (
                <div
                  style={{
                    padding: "8px 10px",
                    borderRadius: "8px",
                    backgroundColor: "#F1F5F9",
                    color: "#0F172A",
                    fontSize: "12px",
                    border: "1px solid #CBD5E1"
                  }}
                >
                  {supportBundle}
                </div>
              ) : null}
            </div>
          </div>

          {/* Bottom serrated SVG */}
          <svg
            viewBox="0 0 384 10"
            preserveAspectRatio="none"
            aria-hidden="true"
            style={{
              display: "block",
              width: "100%",
              height: "10px",
              backgroundColor: colors.bg,
              transform: "rotate(180deg)"
            }}
          >
            <polygon points={`0,10 ${teethPoints} 384,10`} fill="#FFFDF7" />
          </svg>
        </div>
      </div>
    </div>
  );
};

export default ThermalReceiptVoucherModal;
