import React, { useEffect, useMemo, useRef, useState } from "react";
import { QrCodeSvg } from "./QrCodeSvg";
import type { ZensyCheckoutOrderIntent } from "./BoliviaHostShellAdapter";
import { AppetiteBadge, AppetiteIcon, triggerAppetiteHaptic } from "./appetite";
import { formatMoneyMinor } from "./types";

// ============================================================================
// Zensy IA Bolivia v30 — Interactive Liquid Glass Vertical Cards
//   A3: HomeRepairConciergeCard   (Foto-Diagnóstico -> Repuestos + egXservicios + egXTurbo)
//   C1: DirectMerchantOrderCard   (WhatsApp 0% Comisión + Moto Propia / Yango + Escudo QR BCB)
//   C2: OfficePensionGroupCard    (Almuerzo / Pensión de Oficina -> 1 Solo Pedido + 1 Solo QR)
// 100% Webview-Safe (Antigravity/2.43.1) & WCAG 2.2 AA Accessible
// ============================================================================

export interface LocalMarketCardColors {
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

export interface HomeRepairPartOfferUi {
  partId: string;
  merchantId: string;
  merchantDisplayName: string;
  titleEs: string;
  specBadgeEs: string;
  unitPriceMinor: number;
  defaultQty: number;
  essential: boolean;
  officialSearchUrl: string;
}

export interface EgxTechnicianQuoteUi {
  serviceId: string;
  specialtyTitleEs: string;
  scopeIncludedEs: string;
  flatLaborFeeMinor: number;
  arrivalEtaEs: string;
  warrantyBadgeEs: string;
  informalMarketReferenceMinor: number;
  estimatedSavingVsInformalMinor: number;
  verifiedQrTitular: string;
  verifiedSimpleQrPayload: string;
}

export interface HomeRepairDiagnosisPlanUi {
  category: string;
  city: string;
  headlineEs: string;
  visualDiagnosisEs: string;
  severityBadgeEs: string;
  safetyTipEs: string;
  parts: HomeRepairPartOfferUi[];
  egxTurboDeliveryFeeMinor: number;
  standardStoreDeliveryFeeMinor: number;
  technician: EgxTechnicianQuoteUi;
  partsSubtotalMinor: number;
  partsSiat13CreditMinor: number;
  completeSolutionTotalMinor: number;
  hasUploadedPhoto?: boolean;
  engineUsed?: string;
}

export interface DirectMerchantMenuItemUi {
  itemId: string;
  titleEs: string;
  descriptionEs: string;
  quantity: number;
  directUnitPriceMinor: number;
  appInflatedUnitPriceMinor: number;
}

export interface DirectDeliveryChannelQuoteUi {
  channelId: string;
  labelEs: string;
  subtitleEs: string;
  foodSubtotalMinor: number;
  deliveryFeeMinor: number;
  serviceFeeMinor: number;
  totalMinor: number;
  savingVsAppMinor: number;
  winner: boolean;
}

export interface DirectMerchantOrderPlanUi {
  merchantId: string;
  city: string;
  merchantDisplayName: string;
  categoryBadgeEs: string;
  verifiedWhatsappDisplay: string;
  expectedLegalTitular: string;
  merchantNit: string;
  items: DirectMerchantMenuItemUi[];
  channels: DirectDeliveryChannelQuoteUi[];
  recommendedChannelId: string;
  netSavingVsAppMinor: number;
  siat13CreditMinor: number;
  defaultBuyerNit: string;
  defaultBuyerName: string;
  officialSimpleQrPayload: string;
  impostorSimpleQrPayload: string;
  headlineEs: string;
  transparencyNoteEs: string;
}

export interface OfficeDinerSelectionUi {
  dinerId: string;
  dinerNameEs: string;
  dinerInitials: string;
  soupEs: string;
  mainEs: string;
  drinkEs: string;
  notesEs?: string;
  priceMinor: number;
}

export interface ConsolidatedKitchenLineUi {
  categoryEs: string;
  itemTitleEs: string;
  totalQuantity: number;
}

export interface OfficePensionGroupOrderUi {
  orderId: string;
  city: string;
  pensionDisplayName: string;
  verifiedWhatsappDisplay: string;
  expectedLegalTitular: string;
  merchantNit: string;
  soupOptionsEs: string[];
  mainOptionsEs: string[];
  diners: OfficeDinerSelectionUi[];
  kitchenSummary: ConsolidatedKitchenLineUi[];
  foodSubtotalMinor: number;
  deliveryFeeMinor: number;
  freeDeliveryUnlocked: boolean;
  deliverySavingMinor: number;
  totalOrderMinor: number;
  siat13CreditMinor: number;
  baseShareMinor: number;
  organizerShareMinor: number;
  officialSimpleQrPayload: string;
  zeroCustodyNoticeEs: string;
  headlineEs: string;
}

export interface BeverageDeliveryItemUi {
  itemId: string;
  titleEs: string;
  presentationLabelEs: string;
  volumeMlPerUnit: number;
  weightGramsPerUnit: number;
  quantity: number;
  isAlcoholic: boolean;
  isIceOrComplement?: boolean;
  superShelfUnitMinor: number;
  zonalDirectUnitMinor: number;
  pedidosYaMarketUnitMinor: number;
  appAggregatorLicoreriaUnitMinor: number;
}

export interface BeverageZoneProfileUi {
  zoneId: string;
  zoneNameEs: string;
  areaBadgeEs: string;
  nearestSuperMerchantId: string;
  nearestSuperBranchEs: string;
  superDistanceKmLabelEs: string;
  yangoMotoFromSuperFeeMinor: number;
  yangoAutoFromSuperFeeMinor: number;
  zonalDirectStoreNameEs: string;
  zonalDirectWhatsappDisplay: string;
  zonalDirectLegalTitular: string;
  zonalDirectNit: string;
  zonalDirectDistanceKmLabelEs: string;
  zonalMotoPropiaFeeMinor: number;
  zonalFreeDeliveryThresholdMinor: number;
  pyaMarketDarkStoreLabelEs: string;
  pyaMarketDistanceKmLabelEs: string;
  pyaMarketInPolygon: boolean;
  pyaMarketDeliveryFeeMinor: number;
  pyaMarketServiceFeeMinor: number;
  pyaMarketLocationPenaltyEs: string;
  appLicoreriaExamplesEs: string;
  appLicoreriaDistanceKmLabelEs: string;
  appLicoreriaDeliveryFeeMinor: number;
  appLicoreriaServiceFeeMinor: number;
}

export interface BeverageChannelQuoteUi {
  channelId: string;
  labelEs: string;
  branchOrSourceEs: string;
  distanceAndEtaEs: string;
  temperatureNoteEs: string;
  availableNow: boolean;
  unavailableReasonEs?: string;
  productsSubtotalMinor: number;
  coldIceAdjustmentMinor: number;
  deliveryFeeMinor: number;
  serviceAndNightFeeMinor: number;
  bankPerkDiscountMinor?: number;
  totalMinor: number;
  savingVsWorstAppMinor: number;
  siat13CreditMinor: number;
  courierModeBadgeEs: string;
  winner: boolean;
}

export interface BeverageDeliveryPlanUi {
  planId: string;
  city: string;
  presetKind: string;
  selectedZoneId: string;
  zones: BeverageZoneProfileUi[];
  isLateNightAfter2230: boolean;
  serveColdNow: boolean;
  containsAlcohol: boolean;
  totalWeightKgFormatted: string;
  items: BeverageDeliveryItemUi[];
  channels: BeverageChannelQuoteUi[];
  recommendedChannelId: string;
  netSavingVsWorstAppMinor: number;
  recommendedMerchantId: string;
  recommendedLegalTitular: string;
  recommendedNit: string;
  officialSimpleQrPayload: string;
  impostorSimpleQrPayload: string;
  law259ComplianceNoticeEs: string;
  locationInsightEs: string;
  headlineEs: string;
}

function safeHttpsHref(raw: string | null | undefined): string {
  if (!raw) return "#";
  try {
    const u = new URL(raw);
    return u.protocol === "https:" ? u.toString() : "#";
  } catch {
    return "#";
  }
}

function siat13Minor(amountMinor: number): number {
  return Math.round((amountMinor * 13) / 100);
}

// ============================================================================
// A3: HomeRepairConciergeCard (Foto-Diagnóstico -> Repuestos + egXservicios)
// ============================================================================
export const HomeRepairConciergeCard: React.FC<{
  plan: HomeRepairDiagnosisPlanUi;
  isMobile: boolean;
  isGlass: boolean;
  colors: LocalMarketCardColors;
  onPayWithZensy?: (order: ZensyCheckoutOrderIntent) => void;
}> = ({ plan, isMobile, isGlass, colors, onPayWithZensy }) => {
  const [mode, setMode] = useState<"COMPLETE" | "PARTS_ONLY" | "TECH_ONLY">("COMPLETE");
  const [useEgxTurbo, setUseEgxTurbo] = useState(true);
  const [selectedParts, setSelectedParts] = useState<Record<string, boolean>>(() => {
    const init: Record<string, boolean> = {};
    plan.parts.forEach((p) => {
      init[p.partId] = p.essential;
    });
    return init;
  });
  const [qtyMap, setQtyMap] = useState<Record<string, number>>(() => {
    const init: Record<string, number> = {};
    plan.parts.forEach((p) => {
      init[p.partId] = Math.max(1, p.defaultQty || 1);
    });
    return init;
  });
  const [expandedPartId, setExpandedPartId] = useState<string | null>(null);
  const [copiedPartId, setCopiedPartId] = useState<string | null>(null);
  const [showConfirmed, setShowConfirmed] = useState(false);
  const [copiedOrder, setCopiedOrder] = useState(false);
  const confirmRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    const sInit: Record<string, boolean> = {};
    const qInit: Record<string, number> = {};
    plan.parts.forEach((p) => {
      sInit[p.partId] = p.essential;
      qInit[p.partId] = Math.max(1, p.defaultQty || 1);
    });
    setSelectedParts(sInit);
    setQtyMap(qInit);
    setMode("COMPLETE");
    setUseEgxTurbo(true);
    setShowConfirmed(false);
    setExpandedPartId(null);
  }, [plan]);

  const insetStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };
  const pillStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.solidMoneyBg, border: `${colors.borderWidth} solid ${colors.border}` };

  const chosenParts = useMemo(
    () =>
      mode === "TECH_ONLY"
        ? []
        : plan.parts
            .filter((p) => selectedParts[p.partId])
            .map((p) => {
              const qty = qtyMap[p.partId] ?? 1;
              return { part: p, qty, subtotalMinor: p.unitPriceMinor * qty };
            }),
    [mode, plan.parts, selectedParts, qtyMap]
  );

  const partsSubtotal = useMemo(() => chosenParts.reduce((a, r) => a + r.subtotalMinor, 0), [chosenParts]);
  const deliveryFee =
    chosenParts.length === 0
      ? 0
      : useEgxTurbo
        ? plan.egxTurboDeliveryFeeMinor
        : plan.standardStoreDeliveryFeeMinor;
  const laborFee = mode === "PARTS_ONLY" ? 0 : plan.technician.flatLaborFeeMinor;
  const grandTotal = partsSubtotal + deliveryFee + laborFee;
  const siatCredit = siat13Minor(partsSubtotal + laborFee);
  const liveQrPayload = `SIMPLEQR|EGX-${plan.category}-2026|${grandTotal}|DATEC_CORP_EGXSERVICIOS`;

  const buildOrderText = () => {
    const lines: string[] = [
      `Orden Hogar Zensy × elgenioX (${plan.city})`,
      `Diagnóstico: ${plan.headlineEs}`,
      ""
    ];
    if (chosenParts.length > 0) {
      lines.push("Repuestos (con Factura SIAT 13%):");
      chosenParts.forEach((r) =>
        lines.push(`- ${r.qty}x ${r.part.titleEs} [${r.part.merchantDisplayName}] — ${formatMoneyMinor(r.subtotalMinor)}`)
      );
      lines.push(
        `Envío repuestos (${useEgxTurbo ? "egXTurbo ruta compartida" : "Envío tienda"}): ${formatMoneyMinor(deliveryFee)}`
      );
      lines.push("");
    }
    if (laborFee > 0) {
      lines.push(`Técnico verificado: ${plan.technician.specialtyTitleEs} — ${formatMoneyMinor(laborFee)}`);
      lines.push(`Llegada estimada: ${plan.technician.arrivalEtaEs}`);
      lines.push(`Garantía: ${plan.technician.warrantyBadgeEs}`);
      lines.push("");
    }
    lines.push(`Total cerrado: ${formatMoneyMinor(grandTotal)} (Crédito SIAT 13% aprox: ${formatMoneyMinor(siatCredit)})`);
    lines.push(`Titular QR Oficial: ${plan.technician.verifiedQrTitular}`);
    return lines.join("\n");
  };

  const whatsappHref = `https://wa.me/?text=${encodeURIComponent(buildOrderText())}`;

  return (
    <div data-testid="agent-inline-home-repair-card" style={{ display: "flex", flexDirection: "column", gap: "14px", width: "100%" }}>
      {/* Header */}
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: "8px" }}>
        <div style={{ display: "flex", flexDirection: "column", gap: "4px", minWidth: 0 }}>
          <strong style={{ fontSize: "17px", color: colors.text, lineHeight: 1.3 }}>{plan.headlineEs}</strong>
          <span style={{ fontSize: "13px", color: colors.muted }}>
            elgenioX · egXservicios · egXTurbo · Multicenter · Ferrotodo
          </span>
        </div>
        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
          <AppetiteBadge tone="warning">{plan.severityBadgeEs}</AppetiteBadge>
          <AppetiteBadge tone="brand">egXservicios</AppetiteBadge>
        </div>
      </div>

      {/* Safety Tip Inset */}
      <div
        className="ap-glass-inset"
        style={{
          ...insetStyle,
          padding: "12px 14px",
          borderRadius: "16px",
          borderLeft: `4px solid ${colors.accent}`,
          fontSize: "13px",
          color: colors.text,
          lineHeight: 1.45
        }}
      >
        <strong>Recomendación inmediata:</strong> {plan.safetyTipEs}
      </div>

      {/* 3 Service Modes */}
      <div role="group" aria-label="Modalidad de solución hogar" style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
        {(
          [
            { id: "COMPLETE", label: "Solución completa (Repuestos + Técnico)" },
            { id: "PARTS_ONLY", label: "Solo repuestos (lo instalo yo)" },
            { id: "TECH_ONLY", label: "Solo técnico egXservicios" }
          ] as const
        ).map((m) => {
          const active = mode === m.id;
          return (
            <button
              key={m.id}
              type="button"
              data-testid={`home-repair-mode-${m.id}`}
              aria-pressed={active}
              className={active ? undefined : "ap-glass-pill"}
              onClick={() => {
                triggerAppetiteHaptic("selection");
                setMode(m.id);
              }}
              style={{
                ...(active
                  ? { backgroundColor: colors.accent, color: colors.accentText, border: `1px solid ${colors.accent}` }
                  : { ...pillStyle, color: colors.text }),
                minHeight: "38px",
                padding: "6px 14px",
                borderRadius: "999px",
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              {m.label}
            </button>
          );
        })}
      </div>

      {/* Interactive Parts Checklist */}
      {mode !== "TECH_ONLY" && (
        <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "6px" }}>
            <strong style={{ fontSize: "15px", color: colors.text }}>Repuestos exactos cotizados en tu ciudad</strong>
            <button
              type="button"
              data-testid="home-repair-toggle-egxturbo-btn"
              className="ap-glass-pill"
              onClick={() => setUseEgxTurbo((v) => !v)}
              style={{
                ...pillStyle,
                minHeight: "34px",
                padding: "4px 12px",
                borderRadius: "999px",
                color: colors.accent,
                fontSize: "12px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              {useEgxTurbo
                ? `✓ Envío egXTurbo (${formatMoneyMinor(plan.egxTurboDeliveryFeeMinor)} · ahorras ${formatMoneyMinor(plan.standardStoreDeliveryFeeMinor - plan.egxTurboDeliveryFeeMinor)})`
                : `Cambiar a egXTurbo (${formatMoneyMinor(plan.egxTurboDeliveryFeeMinor)})`}
            </button>
          </div>

          {plan.parts.map((part, idx) => {
            const checked = Boolean(selectedParts[part.partId]);
            const qty = qtyMap[part.partId] ?? 1;
            const expanded = expandedPartId === part.partId;
            return (
              <div
                key={part.partId}
                className="ap-glass-inset"
                style={{
                  ...insetStyle,
                  padding: "12px 14px",
                  borderRadius: "16px",
                  border: checked ? `2px solid ${colors.accent}` : `${colors.borderWidth} solid ${colors.border}`,
                  display: "flex",
                  flexDirection: "column",
                  gap: "8px"
                }}
              >
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "10px", flexWrap: "wrap" }}>
                  <div style={{ display: "flex", alignItems: "flex-start", gap: "10px", flex: "1 1 220px", minWidth: 0 }}>
                    <button
                      type="button"
                      role="checkbox"
                      aria-checked={checked}
                      aria-label={`Incluir repuesto ${part.titleEs}`}
                      data-testid={`home-repair-part-check-${idx}`}
                      onClick={() => {
                        triggerAppetiteHaptic("selection");
                        setSelectedParts((prev) => ({ ...prev, [part.partId]: !prev[part.partId] }));
                      }}
                      style={{
                        width: "26px",
                        height: "26px",
                        minWidth: "26px",
                        borderRadius: "8px",
                        border: `2px solid ${checked ? colors.accent : colors.border}`,
                        backgroundColor: checked ? colors.accent : "transparent",
                        color: colors.accentText,
                        display: "inline-flex",
                        alignItems: "center",
                        justifyContent: "center",
                        cursor: "pointer",
                        marginTop: "2px"
                      }}
                    >
                      {checked && <AppetiteIcon name="check" size={15} color={colors.accentText} />}
                    </button>
                    <div style={{ display: "flex", flexDirection: "column", gap: "3px", minWidth: 0 }}>
                      <div style={{ display: "flex", alignItems: "center", gap: "6px", flexWrap: "wrap" }}>
                        <AppetiteBadge tone="brand">{part.merchantDisplayName}</AppetiteBadge>
                        {part.essential && <AppetiteBadge tone="success">Necesario</AppetiteBadge>}
                      </div>
                      <strong
                        style={{
                          fontSize: "14px",
                          color: colors.text,
                          textDecoration: checked ? "none" : "line-through",
                          overflowWrap: "anywhere"
                        }}
                      >
                        {part.titleEs}
                      </strong>
                      <span style={{ fontSize: "12px", color: colors.muted }}>{part.specBadgeEs}</span>
                      <button
                        type="button"
                        data-testid={`home-repair-part-detail-${idx}`}
                        onClick={() => setExpandedPartId((cur) => (cur === part.partId ? null : part.partId))}
                        style={{
                          alignSelf: "flex-start",
                          border: "none",
                          background: "transparent",
                          padding: "2px 0",
                          fontSize: "12px",
                          fontWeight: 700,
                          color: colors.accent,
                          textDecoration: "underline",
                          cursor: "pointer"
                        }}
                      >
                        {expanded ? "Ocultar búsqueda en tienda" : `Ver ficha en ${part.merchantDisplayName}`}
                      </button>
                    </div>
                  </div>
                  <div style={{ display: "flex", flexDirection: "column", alignItems: isMobile ? "flex-start" : "flex-end", gap: "6px" }}>
                    <strong style={{ fontSize: "16px", color: colors.text }}>
                      {formatMoneyMinor(part.unitPriceMinor * qty)}
                    </strong>
                    <div style={{ display: "inline-flex", alignItems: "center", gap: "6px" }}>
                      <button
                        type="button"
                        aria-label={`Restar cantidad de ${part.titleEs}`}
                        className="ap-glass-pill"
                        onClick={() => setQtyMap((p) => ({ ...p, [part.partId]: Math.max(1, (p[part.partId] ?? 1) - 1) }))}
                        style={{ ...pillStyle, width: "32px", height: "32px", borderRadius: "999px", color: colors.text, fontWeight: 700, cursor: "pointer" }}
                      >
                        −
                      </button>
                      <span style={{ minWidth: "20px", textAlign: "center", fontSize: "13px", fontWeight: 700, color: colors.text }}>{qty}</span>
                      <button
                        type="button"
                        aria-label={`Sumar cantidad de ${part.titleEs}`}
                        className="ap-glass-pill"
                        onClick={() => {
                          setQtyMap((p) => ({ ...p, [part.partId]: Math.min(8, (p[part.partId] ?? 1) + 1) }));
                          setSelectedParts((p) => ({ ...p, [part.partId]: true }));
                        }}
                        style={{ ...pillStyle, width: "32px", height: "32px", borderRadius: "999px", color: colors.text, fontWeight: 700, cursor: "pointer" }}
                      >
                        +
                      </button>
                    </div>
                  </div>
                </div>

                {expanded && (
                  <div
                    style={{
                      padding: "10px 12px",
                      borderRadius: "12px",
                      border: `1px solid ${colors.border}`,
                      backgroundColor: colors.solidMoneyBg,
                      display: "flex",
                      flexDirection: "column",
                      gap: "6px",
                      fontSize: "12px"
                    }}
                  >
                    <span style={{ color: colors.muted, wordBreak: "break-all" }}>
                      <strong>Búsqueda directa:</strong> {safeHttpsHref(part.officialSearchUrl)}
                    </span>
                    <button
                      type="button"
                      className="ap-glass-pill"
                      onClick={() => {
                        if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                          void navigator.clipboard.writeText(`${part.titleEs} — ${safeHttpsHref(part.officialSearchUrl)}`).catch(() => {});
                        }
                        setCopiedPartId(part.partId);
                        window.setTimeout(() => setCopiedPartId(null), 2200);
                      }}
                      style={{
                        ...pillStyle,
                        alignSelf: "flex-start",
                        minHeight: "34px",
                        padding: "4px 12px",
                        borderRadius: "999px",
                        color: colors.text,
                        fontSize: "12px",
                        fontWeight: 700,
                        cursor: "pointer"
                      }}
                    >
                      {copiedPartId === part.partId ? "✓ Repuesto y enlace copiados" : "Copiar repuesto y enlace"}
                    </button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      {/* Verified egXservicios Technician Card */}
      {mode !== "PARTS_ONLY" && (
        <div
          className="ap-glass-inset"
          style={{
            ...insetStyle,
            padding: "14px 16px",
            borderRadius: "18px",
            display: "flex",
            flexDirection: "column",
            gap: "6px"
          }}
        >
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
            <strong style={{ fontSize: "15px", color: colors.text }}>{plan.technician.specialtyTitleEs}</strong>
            <strong style={{ fontSize: "17px", color: colors.accent }}>
              {formatMoneyMinor(plan.technician.flatLaborFeeMinor)}
            </strong>
          </div>
          <span style={{ fontSize: "13px", color: colors.text, lineHeight: 1.45 }}>{plan.technician.scopeIncludedEs}</span>
          <div style={{ display: "flex", flexWrap: "wrap", gap: "6px", marginTop: "2px" }}>
            <AppetiteBadge tone="success">{plan.technician.warrantyBadgeEs}</AppetiteBadge>
            <AppetiteBadge tone="neutral">{plan.technician.arrivalEtaEs}</AppetiteBadge>
            <AppetiteBadge tone="brand">
              Ahorras ~{formatMoneyMinor(plan.technician.estimatedSavingVsInformalMinor)} vs visita informal
            </AppetiteBadge>
          </div>
        </div>
      )}

      {/* Total & Confirm CTA */}
      <div
        className="ap-glass-inset"
        style={{
          ...insetStyle,
          padding: "14px 16px",
          borderRadius: "18px",
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          flexWrap: "wrap",
          gap: "12px"
        }}
      >
        <div style={{ display: "flex", flexDirection: "column", gap: "2px" }}>
          <span style={{ fontSize: "12px", color: colors.muted }}>
            Total cerrado (Crédito SIAT 13% aprox: {formatMoneyMinor(siatCredit)})
          </span>
          <strong data-testid="home-repair-live-total" style={{ fontSize: "21px", color: colors.text }}>
            {formatMoneyMinor(grandTotal)}
          </strong>
        </div>
        <button
          type="button"
          data-testid="home-repair-confirm-btn"
          disabled={grandTotal <= 0}
          onClick={() => {
            triggerAppetiteHaptic("impactLight");
            setShowConfirmed(true);
            window.setTimeout(() => confirmRef.current?.scrollIntoView({ behavior: "smooth", block: "nearest" }), 60);
          }}
          style={{
            minHeight: "44px",
            padding: "10px 18px",
            borderRadius: "999px",
            border: "none",
            backgroundColor: colors.accent,
            color: colors.accentText,
            fontSize: "14px",
            fontWeight: 700,
            cursor: grandTotal <= 0 ? "not-allowed" : "pointer"
          }}
        >
          {showConfirmed ? "✓ Orden lista abajo" : "Confirmar Orden y Ver QR Oficial"}
        </button>
      </div>

      {/* Confirmed Order + Verified QR Simple BCB + Webview-Safe WhatsApp Preview */}
      {showConfirmed && grandTotal > 0 && (
        <div
          ref={confirmRef}
          data-testid="home-repair-confirmed-sheet"
          className="ap-glass-inset"
          style={{
            ...insetStyle,
            padding: "16px",
            borderRadius: "20px",
            border: `2px solid ${colors.accent}`,
            display: "flex",
            flexDirection: "column",
            gap: "12px"
          }}
        >
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
            <strong style={{ fontSize: "15px", color: colors.okText }}>
              ✓ QR Simple Verificado · {plan.technician.verifiedQrTitular}
            </strong>
            <strong style={{ fontSize: "17px", color: colors.accent }}>{formatMoneyMinor(grandTotal)}</strong>
          </div>
          <div style={{ display: "flex", flexWrap: "wrap", gap: "14px", alignItems: "center" }}>
            <div style={{ backgroundColor: "#FFFFFF", padding: "10px", borderRadius: "14px", border: `1px solid ${colors.border}` }}>
              <QrCodeSvg
                payload={liveQrPayload}
                sizePx={132}
                ariaLabel={`Código QR oficial de ${plan.technician.verifiedQrTitular} por ${formatMoneyMinor(grandTotal)}`}
                testId="home-repair-qr-svg"
              />
            </div>
            <pre
              style={{
                flex: "1 1 220px",
                margin: 0,
                whiteSpace: "pre-wrap",
                fontFamily: "inherit",
                fontSize: "12px",
                lineHeight: 1.45,
                color: colors.text
              }}
            >
              {buildOrderText()}
            </pre>
          </div>
          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
            {onPayWithZensy && grandTotal > 0 && (
              <button
                type="button"
                data-testid="vertical-pay-with-zensy-btn"
                onClick={() =>
                  onPayWithZensy({
                    originCardKind: "HOME_REPAIR_DIAGNOSIS",
                    titleEs: `egXservicios · ${plan.headlineEs.slice(0, 100)}`,
                    merchantId: "egxservicios",
                    merchantDisplayName: plan.technician.verifiedQrTitular,
                    amountBobMinor: grandTotal
                  })
                }
                style={{
                  minHeight: "40px",
                  padding: "6px 16px",
                  borderRadius: "999px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Pagar con Zensy ({formatMoneyMinor(grandTotal)})
              </button>
            )}
            <button
              type="button"
              className="ap-glass-pill"
              onClick={() => {
                if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                  void navigator.clipboard.writeText(buildOrderText()).catch(() => {});
                }
                setCopiedOrder(true);
                window.setTimeout(() => setCopiedOrder(false), 2400);
              }}
              style={{ ...pillStyle, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
            >
              {copiedOrder ? "✓ Orden copiada" : "Copiar orden completa"}
            </button>
            <a
              href={whatsappHref}
              target="_blank"
              rel="noopener noreferrer"
              onClick={(e) => {
                e.preventDefault();
                if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                  void navigator.clipboard.writeText(buildOrderText()).catch(() => {});
                }
                setCopiedOrder(true);
              }}
              style={{
                minHeight: "40px",
                padding: "6px 16px",
                borderRadius: "999px",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontSize: "13px",
                fontWeight: 700,
                textDecoration: "none",
                display: "inline-flex",
                alignItems: "center"
              }}
            >
              Enviar a WhatsApp egXservicios
            </a>
          </div>
        </div>
      )}
    </div>
  );
};

// ============================================================================
// C1: DirectMerchantOrderCard (WhatsApp 0% Comisión + Moto Yango + Escudo QR)
// ============================================================================
export const DirectMerchantOrderCard: React.FC<{
  plan: DirectMerchantOrderPlanUi;
  isMobile: boolean;
  isGlass: boolean;
  colors: LocalMarketCardColors;
  onPayWithZensy?: (order: ZensyCheckoutOrderIntent) => void;
}> = ({ plan, isMobile, isGlass, colors, onPayWithZensy }) => {
  const [qtyMap, setQtyMap] = useState<Record<string, number>>(() => {
    const m: Record<string, number> = {};
    plan.items.forEach((it) => {
      m[it.itemId] = Math.max(1, it.quantity);
    });
    return m;
  });
  const [selectedChannelId, setSelectedChannelId] = useState<string>(plan.recommendedChannelId || "WHATSAPP_MOTO_PROPIA");
  const [buyerNit, setBuyerNit] = useState<string>(plan.defaultBuyerNit || "4589120015");
  const [buyerName, setBuyerName] = useState<string>(plan.defaultBuyerName || "FAMILIA URQUIZO");
  const [qrVerificationState, setQrVerificationState] = useState<"NONE" | "VERIFIED_OFFICIAL" | "BLOCKED_IMPOSTOR">("NONE");
  const [showWaPreview, setShowWaPreview] = useState(false);
  const [copiedWa, setCopiedWa] = useState(false);

  useEffect(() => {
    const m: Record<string, number> = {};
    plan.items.forEach((it) => {
      m[it.itemId] = Math.max(1, it.quantity);
    });
    setQtyMap(m);
    setSelectedChannelId(plan.recommendedChannelId || "WHATSAPP_MOTO_PROPIA");
    setQrVerificationState("NONE");
    setShowWaPreview(false);
  }, [plan]);

  const insetStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };
  const pillStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.solidMoneyBg, border: `${colors.borderWidth} solid ${colors.border}` };

  const liveChannels = useMemo(() => {
    const directSub = plan.items.reduce((acc, it) => acc + it.directUnitPriceMinor * (qtyMap[it.itemId] ?? 0), 0);
    const appSub = plan.items.reduce((acc, it) => acc + it.appInflatedUnitPriceMinor * (qtyMap[it.itemId] ?? 0), 0);
    const baseMoto = plan.channels.find((c) => c.channelId === "WHATSAPP_MOTO_PROPIA")?.deliveryFeeMinor ?? 1_000;
    const baseYango = plan.channels.find((c) => c.channelId === "DIRECTO_YANGO_MOTO")?.deliveryFeeMinor ?? 900;
    const motoFee = directSub >= 18_000 ? 0 : Math.max(800, baseMoto || 1_000);
    const appTotal = appSub + 1_300 + 450;
    const motoTotal = directSub + motoFee;
    const yangoTotal = directSub + baseYango;
    const bestId = motoTotal <= yangoTotal ? "WHATSAPP_MOTO_PROPIA" : "DIRECTO_YANGO_MOTO";
    return {
      directSub,
      siatCredit: siat13Minor(directSub),
      list: [
        {
          channelId: "WHATSAPP_MOTO_PROPIA",
          labelEs: "WhatsApp Directo + Moto Propia",
          subtitleEs: motoFee === 0 ? "0% comisión · Envío GRATIS (>= Bs 180)" : "0% comisión · Motorizado propio del local",
          foodSubtotalMinor: directSub,
          deliveryFeeMinor: motoFee,
          serviceFeeMinor: 0,
          totalMinor: motoTotal,
          savingVsAppMinor: Math.max(0, appTotal - motoTotal),
          winner: bestId === "WHATSAPP_MOTO_PROPIA"
        },
        {
          channelId: "DIRECTO_YANGO_MOTO",
          labelEs: "Mostrador Directo + Moto Yango Delivery",
          subtitleEs: "0% comisión app + carrera exprés Yango Delivery",
          foodSubtotalMinor: directSub,
          deliveryFeeMinor: baseYango,
          serviceFeeMinor: 0,
          totalMinor: yangoTotal,
          savingVsAppMinor: Math.max(0, appTotal - yangoTotal),
          winner: bestId === "DIRECTO_YANGO_MOTO"
        },
        {
          channelId: "APP_TRADICIONAL",
          labelEs: "App de Delivery Tradicional",
          subtitleEs: "Menú inflado +22% + envío + tarifa de servicio",
          foodSubtotalMinor: appSub,
          deliveryFeeMinor: 1_300,
          serviceFeeMinor: 450,
          totalMinor: appTotal,
          savingVsAppMinor: 0,
          winner: false
        }
      ]
    };
  }, [plan.items, plan.channels, qtyMap]);

  const activeChannel =
    liveChannels.list.find((c) => c.channelId === selectedChannelId) ?? liveChannels.list[0]!;
  const canonicalHolderSlug = plan.expectedLegalTitular.replace(/\s+/g, "_").replace(/\./g, "");
  const liveOfficialQrPayload = `SIMPLEQR|DIR-WA-${plan.city}-2026|${activeChannel.totalMinor}|${canonicalHolderSlug}`;

  const buildWhatsappOrderText = () => {
    const lines: string[] = [
      `Hola ${plan.merchantDisplayName}, envío mi pedido directo (0% comisión):`,
      ""
    ];
    plan.items.forEach((it) => {
      const q = qtyMap[it.itemId] ?? 0;
      if (q > 0) {
        lines.push(`- ${q}x ${it.titleEs} (${formatMoneyMinor(it.directUnitPriceMinor * q)})`);
      }
    });
    lines.push("");
    lines.push(`Entrega elegida: ${activeChannel.labelEs} (${formatMoneyMinor(activeChannel.deliveryFeeMinor)})`);
    lines.push(`Total a pagar por QR Simple: ${formatMoneyMinor(activeChannel.totalMinor)}`);
    lines.push(`Datos Factura SIAT 13%: NIT/CI ${buyerNit.trim() || "0"} · Razón Social: ${buyerName.trim() || "S/N"}`);
    lines.push(`Verificación Zensy: por favor enviar QR Simple oficial a nombre de ${plan.expectedLegalTitular}.`);
    return lines.join("\n");
  };

  const whatsappHref = `https://wa.me/?text=${encodeURIComponent(buildWhatsappOrderText())}`;

  return (
    <div data-testid="agent-inline-direct-merchant-card" style={{ display: "flex", flexDirection: "column", gap: "14px", width: "100%" }}>
      {/* Header */}
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: "8px" }}>
        <div style={{ display: "flex", flexDirection: "column", gap: "3px", minWidth: 0 }}>
          <strong style={{ fontSize: "17px", color: colors.text, lineHeight: 1.3 }}>{plan.merchantDisplayName}</strong>
          <span style={{ fontSize: "12px", color: colors.muted }}>
            {plan.verifiedWhatsappDisplay} · Titular BCB: <strong>{plan.expectedLegalTitular}</strong>
          </span>
        </div>
        <AppetiteBadge tone="success" testId="direct-merchant-saving-badge">
          Ahorras {formatMoneyMinor(activeChannel.savingVsAppMinor)} vs App
        </AppetiteBadge>
      </div>

      {/* 3-Channel Live Arbitrage Comparison */}
      <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))", gap: "8px" }}>
        {liveChannels.list.map((ch) => {
          const isApp = ch.channelId === "APP_TRADICIONAL";
          const isSelected = selectedChannelId === ch.channelId;
          return (
            <button
              key={ch.channelId}
              type="button"
              disabled={isApp}
              data-testid={`direct-channel-${ch.channelId}`}
              aria-pressed={isSelected}
              className="ap-glass-inset"
              onClick={() => {
                if (isApp) return;
                triggerAppetiteHaptic("selection");
                setSelectedChannelId(ch.channelId);
              }}
              style={{
                ...insetStyle,
                padding: "12px",
                borderRadius: "16px",
                border: isSelected
                  ? `2px solid ${colors.accent}`
                  : `${colors.borderWidth} solid ${colors.border}`,
                textAlign: "left",
                cursor: isApp ? "default" : "pointer",
                opacity: isApp ? 0.85 : 1,
                display: "flex",
                flexDirection: "column",
                justifyContent: "space-between",
                gap: "6px",
                minWidth: 0
              }}
            >
              <div style={{ display: "flex", flexDirection: "column", gap: "3px" }}>
                <span style={{ fontSize: "11px", fontWeight: 800, color: ch.winner ? colors.okText : isApp ? colors.dangerText : colors.accent }}>
                  {ch.winner ? "★ Más económico" : isApp ? "Referencia con recargo" : "Opción directa"}
                </span>
                <strong style={{ fontSize: "13px", color: colors.text, lineHeight: 1.3 }}>{ch.labelEs}</strong>
                <span style={{ fontSize: "11px", color: colors.muted, lineHeight: 1.35 }}>{ch.subtitleEs}</span>
              </div>
              <div style={{ borderTop: `1px solid ${colors.border}`, paddingTop: "6px", display: "flex", justifyContent: "space-between", alignItems: "baseline", gap: "6px", flexWrap: "wrap" }}>
                <strong style={{ fontSize: "16px", color: isApp ? colors.muted : colors.text, textDecoration: isApp ? "line-through" : "none" }}>
                  {formatMoneyMinor(ch.totalMinor)}
                </strong>
                {ch.savingVsAppMinor > 0 && (
                  <span style={{ fontSize: "11px", fontWeight: 700, color: colors.okText }}>
                    -{formatMoneyMinor(ch.savingVsAppMinor)}
                  </span>
                )}
              </div>
            </button>
          );
        })}
      </div>

      {/* Editable Menu Items */}
      <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
        <strong style={{ fontSize: "14px", color: colors.text }}>Ajusta tu pedido (precio real de mostrador vs App):</strong>
        {plan.items.map((it, idx) => {
          const qty = qtyMap[it.itemId] ?? 0;
          return (
            <div
              key={it.itemId}
              className="ap-glass-inset"
              style={{
                ...insetStyle,
                padding: "10px 12px",
                borderRadius: "14px",
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                gap: "10px",
                flexWrap: "wrap"
              }}
            >
              <div style={{ display: "flex", flexDirection: "column", gap: "2px", flex: "1 1 200px", minWidth: 0 }}>
                <strong style={{ fontSize: "14px", color: colors.text, overflowWrap: "anywhere" }}>{it.titleEs}</strong>
                <span style={{ fontSize: "12px", color: colors.muted }}>
                  Directo {formatMoneyMinor(it.directUnitPriceMinor)} c/u · en App {formatMoneyMinor(it.appInflatedUnitPriceMinor)}
                </span>
              </div>
              <div style={{ display: "inline-flex", alignItems: "center", gap: "6px" }}>
                <button
                  type="button"
                  data-testid={`direct-item-minus-${idx}`}
                  aria-label={`Restar ${it.titleEs}`}
                  className="ap-glass-pill"
                  onClick={() => setQtyMap((p) => ({ ...p, [it.itemId]: Math.max(0, (p[it.itemId] ?? 0) - 1) }))}
                  style={{ ...pillStyle, width: "32px", height: "32px", borderRadius: "999px", color: colors.text, fontWeight: 700, cursor: "pointer" }}
                >
                  −
                </button>
                <span style={{ minWidth: "22px", textAlign: "center", fontSize: "14px", fontWeight: 700, color: colors.text }}>{qty}</span>
                <button
                  type="button"
                  data-testid={`direct-item-plus-${idx}`}
                  aria-label={`Sumar ${it.titleEs}`}
                  className="ap-glass-pill"
                  onClick={() => setQtyMap((p) => ({ ...p, [it.itemId]: Math.min(10, (p[it.itemId] ?? 0) + 1) }))}
                  style={{ ...pillStyle, width: "32px", height: "32px", borderRadius: "999px", color: colors.text, fontWeight: 700, cursor: "pointer" }}
                >
                  +
                </button>
              </div>
            </div>
          );
        })}
      </div>

      {/* Inline Factura SIAT 13% Inputs */}
      <div
        className="ap-glass-inset"
        style={{
          ...insetStyle,
          padding: "12px 14px",
          borderRadius: "16px",
          display: "grid",
          gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr",
          gap: "10px"
        }}
      >
        <div style={{ display: "flex", flexDirection: "column", gap: "4px" }}>
          <label htmlFor={`direct-nit-${plan.merchantId}`} style={{ fontSize: "12px", fontWeight: 700, color: colors.text }}>
            NIT / CI para Factura SIAT 13% ({formatMoneyMinor(liveChannels.siatCredit)} crédito)
          </label>
          <input
            id={`direct-nit-${plan.merchantId}`}
            data-testid="direct-buyer-nit-input"
            type="text"
            value={buyerNit}
            onChange={(e) => setBuyerNit(e.target.value)}
            style={{
              minHeight: "38px",
              padding: "6px 10px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.panel,
              color: colors.text,
              fontSize: "13px"
            }}
          />
        </div>
        <div style={{ display: "flex", flexDirection: "column", gap: "4px" }}>
          <label htmlFor={`direct-name-${plan.merchantId}`} style={{ fontSize: "12px", fontWeight: 700, color: colors.text }}>
            Razón Social / Apellido Factura
          </label>
          <input
            id={`direct-name-${plan.merchantId}`}
            data-testid="direct-buyer-name-input"
            type="text"
            value={buyerName}
            onChange={(e) => setBuyerName(e.target.value)}
            style={{
              minHeight: "38px",
              padding: "6px 10px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.panel,
              color: colors.text,
              fontSize: "13px"
            }}
          />
        </div>
      </div>

      {/* Interactive Escudo Anti-Quishing QR Simple BCB Verification */}
      <div
        className="ap-glass-inset"
        style={{
          ...insetStyle,
          padding: "14px",
          borderRadius: "18px",
          display: "flex",
          flexDirection: "column",
          gap: "10px"
        }}
      >
        <strong style={{ fontSize: "14px", color: colors.text }}>
          Escudo Anti-Quishing QR Simple BCB (valida el QR que manda el WhatsApp del local)
        </strong>
        <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
          <button
            type="button"
            data-testid="direct-qr-verify-official-btn"
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setQrVerificationState("VERIFIED_OFFICIAL");
            }}
            style={{
              minHeight: "40px",
              padding: "6px 14px",
              borderRadius: "999px",
              border: "none",
              backgroundColor: colors.okBg,
              color: colors.okText,
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            ✓ Verificar QR Oficial del Local
          </button>
          <button
            type="button"
            data-testid="direct-qr-simulate-impostor-btn"
            onClick={() => {
              triggerAppetiteHaptic("impactLight");
              setQrVerificationState("BLOCKED_IMPOSTOR");
            }}
            style={{
              minHeight: "40px",
              padding: "6px 14px",
              borderRadius: "999px",
              border: "none",
              backgroundColor: colors.dangerBg,
              color: colors.dangerText,
              fontSize: "13px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            Simular QR Estafa (Cuenta Personal)
          </button>
          <a
            data-testid="direct-order-whatsapp-btn"
            href={whatsappHref}
            target="_blank"
            rel="noopener noreferrer"
            onClick={(e) => {
              e.preventDefault();
              triggerAppetiteHaptic("impactLight");
              if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                void navigator.clipboard.writeText(buildWhatsappOrderText()).catch(() => {});
              }
              setCopiedWa(true);
              setShowWaPreview(true);
            }}
            style={{
              minHeight: "40px",
              padding: "6px 16px",
              borderRadius: "999px",
              backgroundColor: colors.accent,
              color: colors.accentText,
              fontSize: "13px",
              fontWeight: 700,
              textDecoration: "none",
              display: "inline-flex",
              alignItems: "center"
            }}
          >
            Preparar Pedido para WhatsApp Oficial
          </a>
        </div>

        {qrVerificationState === "VERIFIED_OFFICIAL" && (
          <div
            data-testid="direct-qr-verified-panel"
            style={{
              padding: "12px",
              borderRadius: "14px",
              backgroundColor: colors.okBg,
              color: colors.okText,
              display: "flex",
              flexWrap: "wrap",
              gap: "12px",
              alignItems: "center"
            }}
          >
            <div style={{ backgroundColor: "#FFFFFF", padding: "8px", borderRadius: "12px" }}>
              <QrCodeSvg
                payload={liveOfficialQrPayload}
                sizePx={116}
                ariaLabel={`QR Simple BCB verificado para ${plan.expectedLegalTitular}`}
                testId="direct-official-qr-svg"
              />
            </div>
            <div style={{ flex: "1 1 200px", display: "flex", flexDirection: "column", gap: "4px", fontSize: "13px" }}>
              <strong>✓ TITULAR BANCARIO VERIFICADO POR ZENSY</strong>
              <span>Titular oficial: <strong>{plan.expectedLegalTitular}</strong> (NIT {plan.merchantNit})</span>
              <span>Monto exacto validado: <strong>{formatMoneyMinor(activeChannel.totalMinor)}</strong> · Sin desvío a cuentas personales.</span>
              {onPayWithZensy && activeChannel.totalMinor > 0 && (
                <button
                  type="button"
                  data-testid="vertical-pay-with-zensy-btn"
                  onClick={() =>
                    onPayWithZensy({
                      originCardKind: "DIRECT_MERCHANT_ORDER",
                      titleEs: `Pedido Directo · ${plan.merchantDisplayName}`,
                      merchantId: plan.merchantId || "polleria_directa",
                      merchantDisplayName: plan.expectedLegalTitular,
                      amountBobMinor: activeChannel.totalMinor
                    })
                  }
                  style={{
                    marginTop: "6px",
                    width: "fit-content",
                    minHeight: "38px",
                    padding: "6px 14px",
                    borderRadius: "999px",
                    border: "none",
                    backgroundColor: colors.accent,
                    color: colors.accentText,
                    fontSize: "12px",
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  Pagar con Zensy ({formatMoneyMinor(activeChannel.totalMinor)})
                </button>
              )}
            </div>
          </div>
        )}

        {qrVerificationState === "BLOCKED_IMPOSTOR" && (
          <div
            data-testid="direct-qr-blocked-panel"
            style={{
              padding: "12px 14px",
              borderRadius: "14px",
              backgroundColor: colors.dangerBg,
              color: colors.dangerText,
              display: "flex",
              flexDirection: "column",
              gap: "4px",
              fontSize: "13px",
              lineHeight: 1.45
            }}
          >
            <strong>⛔ PAGO BLOQUEADO POR ESCUDO ANTI-QUISHING BCB</strong>
            <span>
              El QR recibido por WhatsApp apunta a <strong>JUAN PEREZ CUENTA PERSONAL</strong> por{" "}
              <strong>{formatMoneyMinor(activeChannel.totalMinor + 1_500)}</strong> y NO coincide con el titular oficial{" "}
              <strong>{plan.expectedLegalTitular}</strong>. Zensy frenó la transferencia antes de perder tu dinero.
            </span>
          </div>
        )}

        {showWaPreview && (
          <div
            data-testid="direct-whatsapp-preview-sheet"
            style={{
              padding: "12px",
              borderRadius: "14px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              display: "flex",
              flexDirection: "column",
              gap: "8px"
            }}
          >
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
              <strong style={{ fontSize: "13px", color: colors.okText }}>
                {copiedWa ? "✓ Pedido copiado listo para pegar en WhatsApp oficial" : "Mensaje listo para WhatsApp"}
              </strong>
              <a
                href={whatsappHref}
                target="_blank"
                rel="noopener noreferrer"
                style={{ fontSize: "12px", fontWeight: 700, color: colors.accent, textDecoration: "underline" }}
              >
                Abrir WhatsApp Web ↗
              </a>
            </div>
            <pre style={{ margin: 0, whiteSpace: "pre-wrap", fontFamily: "inherit", fontSize: "12px", lineHeight: 1.45, color: colors.text }}>
              {buildWhatsappOrderText()}
            </pre>
          </div>
        )}
      </div>
    </div>
  );
};

const EMPTY_ROOM_PARTICIPANTS: Array<{ displayName: string; initials: string }> = [];

// ============================================================================
// C2: OfficePensionGroupCard (Almuerzo / Pensión de Oficina -> 1 Pedido + 1 QR)
// ============================================================================
export const OfficePensionGroupCard: React.FC<{
  plan: OfficePensionGroupOrderUi;
  isMobile: boolean;
  isGlass: boolean;
  colors: LocalMarketCardColors;
  inSharedRoom?: boolean;
  sharedRoomParticipants?: Array<{ displayName: string; initials: string }>;
  onTriggerRoomSplit?: () => void;
  onPayWithZensy?: (order: ZensyCheckoutOrderIntent) => void;
}> = ({
  plan,
  isMobile,
  isGlass,
  colors,
  inSharedRoom = false,
  sharedRoomParticipants = EMPTY_ROOM_PARTICIPANTS,
  onTriggerRoomSplit,
  onPayWithZensy
}) => {
  const [diners, setDiners] = useState<OfficeDinerSelectionUi[]>(() => {
    if (sharedRoomParticipants.length >= 2) {
      return plan.diners.map((d, idx) => {
        const rp = sharedRoomParticipants[idx];
        return rp ? { ...d, dinerNameEs: rp.displayName, dinerInitials: rp.initials } : d;
      });
    }
    return plan.diners;
  });
  const [paidMap, setPaidMap] = useState<Record<string, boolean>>({});
  const [showConsolidatedSheet, setShowConsolidatedSheet] = useState(false);
  const [copiedSingleOrder, setCopiedSingleOrder] = useState(false);
  const consolidatedRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    setDiners(
      sharedRoomParticipants.length >= 2
        ? plan.diners.map((d, idx) => {
            const rp = sharedRoomParticipants[idx];
            return rp ? { ...d, dinerNameEs: rp.displayName, dinerInitials: rp.initials } : d;
          })
        : plan.diners
    );
    setShowConsolidatedSheet(false);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [plan.orderId]);

  const insetStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };
  const pillStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.solidMoneyBg, border: `${colors.borderWidth} solid ${colors.border}` };

  const computed = useMemo(() => {
    const soupCounts = new Map<string, number>();
    const mainCounts = new Map<string, number>();
    let foodSub = 0;
    diners.forEach((d) => {
      soupCounts.set(d.soupEs, (soupCounts.get(d.soupEs) ?? 0) + 1);
      mainCounts.set(d.mainEs, (mainCounts.get(d.mainEs) ?? 0) + 1);
      foodSub += d.priceMinor;
    });
    const freeDelivery = diners.length >= 5;
    const deliveryFee = freeDelivery ? 0 : 1_200;
    const total = foodSub + deliveryFee;
    const siatCredit = siat13Minor(total);
    return {
      soups: Array.from(soupCounts.entries()).sort((a, b) => b[1] - a[1]),
      mains: Array.from(mainCounts.entries()).sort((a, b) => b[1] - a[1]),
      foodSub,
      freeDelivery,
      deliveryFee,
      total,
      siatCredit
    };
  }, [diners]);

  const addColleague = () => {
    triggerAppetiteHaptic("impactLight");
    const extraNames = ["Carlos", "Natalia", "Gabriel", "Paola", "Javier", "Daniela", "Mateo", "Lucía"];
    const nextIdx = diners.length;
    const name = extraNames[nextIdx % extraNames.length] ?? `Compañero ${nextIdx + 1}`;
    const soup = plan.soupOptionsEs[0] ?? "Sopa de maní";
    const main = plan.mainOptionsEs[nextIdx % plan.mainOptionsEs.length] ?? "Majadito batido";
    const isDiet = main.toLowerCase().includes("grillé") || main.toLowerCase().includes("dieta");
    setDiners((prev) => [
      ...prev,
      {
        dinerId: `dn_ui_${Date.now()}_${nextIdx}`,
        dinerNameEs: name,
        dinerInitials: name.slice(0, 2).toUpperCase(),
        soupEs: soup,
        mainEs: main,
        drinkEs: plan.diners[0]?.drinkEs ?? "Refresco natural (incluido)",
        priceMinor: isDiet ? 3_200 : 2_800
      }
    ]);
  };

  const canonicalSlug = plan.expectedLegalTitular.replace(/\s+/g, "_").replace(/\./g, "");
  const singleQrPayload = `SIMPLEQR|PENSION-${plan.city}-2026|${computed.total}|${canonicalSlug}`;

  const buildConsolidatedWhatsappText = () => {
    const lines: string[] = [
      `Hola ${plan.pensionDisplayName}, envío 1 SOLO PEDIDO CONSOLIDADO DE OFICINA (${diners.length} almuerzos):`,
      "",
      "RESUMEN PARA COCINA:"
    ];
    computed.soups.forEach(([k, v]) => lines.push(`- ${v}x ${k}`));
    computed.mains.forEach(([k, v]) => lines.push(`- ${v}x ${k}`));
    lines.push(`- ${diners.length}x Refresco natural incluido`);
    lines.push("");
    lines.push("DETALLE POR ETIQUETA:");
    diners.forEach((d) => lines.push(`• ${d.dinerNameEs}: ${d.soupEs} + ${d.mainEs}`));
    lines.push("");
    lines.push(
      `Envío moto propia: ${computed.freeDelivery ? "GRATIS (beneficio >= 5 platos)" : formatMoneyMinor(computed.deliveryFee)}`
    );
    lines.push(`1 SOLO PAGO QR SIMPLE (${plan.expectedLegalTitular}): ${formatMoneyMinor(computed.total)}`);
    lines.push(`Factura SIAT 13% (crédito aprox. ${formatMoneyMinor(computed.siatCredit)})`);
    return lines.join("\n");
  };

  const whatsappHref = `https://wa.me/?text=${encodeURIComponent(buildConsolidatedWhatsappText())}`;

  return (
    <div data-testid="agent-inline-office-pension-card" style={{ display: "flex", flexDirection: "column", gap: "14px", width: "100%" }}>
      {/* Header */}
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: "8px" }}>
        <div style={{ display: "flex", flexDirection: "column", gap: "3px", minWidth: 0 }}>
          <strong style={{ fontSize: "17px", color: colors.text, lineHeight: 1.3 }}>
            {plan.pensionDisplayName} · {diners.length} almuerzos
          </strong>
          <span style={{ fontSize: "12px", color: colors.muted }}>
            {plan.verifiedWhatsappDisplay} · 1 solo pedido y 1 solo QR ({plan.expectedLegalTitular})
          </span>
        </div>
        <AppetiteBadge tone={computed.freeDelivery ? "success" : "warning"} testId="pension-volume-perk-badge">
          {computed.freeDelivery
            ? "✓ Envío Moto Propia GRATIS (>= 5)"
            : `Faltan ${Math.max(1, 5 - diners.length)} para envío gratis`}
        </AppetiteBadge>
      </div>

      {/* Consolidated Kitchen Table (What the restaurant actually wants!) */}
      <div
        data-testid="pension-kitchen-summary-box"
        className="ap-glass-inset"
        style={{
          ...insetStyle,
          padding: "12px 14px",
          borderRadius: "16px",
          borderLeft: `4px solid ${colors.accent}`,
          display: "flex",
          flexDirection: "column",
          gap: "6px"
        }}
      >
        <strong style={{ fontSize: "14px", color: colors.text }}>Resumen Consolidado para Cocina (1 solo mensaje)</strong>
        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
          {computed.soups.map(([label, count]) => (
            <AppetiteBadge key={`s-${label}`} tone="neutral">
              {count}× {label}
            </AppetiteBadge>
          ))}
          {computed.mains.map(([label, count]) => (
            <AppetiteBadge key={`m-${label}`} tone="brand">
              {count}× {label}
            </AppetiteBadge>
          ))}
        </div>
      </div>

      {/* Interactive Per-Colleague Selection + Vaquita Payment Status */}
      <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
          <strong style={{ fontSize: "14px", color: colors.text }}>
            Detalle por compañero y Vaquita ({diners.length} personas · Bs 0,00 custodia)
          </strong>
          <button
            type="button"
            data-testid="pension-add-diner-btn"
            className="ap-glass-pill"
            onClick={addColleague}
            style={{
              ...pillStyle,
              minHeight: "36px",
              padding: "4px 12px",
              borderRadius: "999px",
              color: colors.accent,
              fontSize: "12px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            + Agregar compañero
          </button>
        </div>

        {diners.map((diner, idx) => {
          const paid = Boolean(paidMap[diner.dinerId]);
          return (
            <div
              key={diner.dinerId}
              className="ap-glass-inset"
              style={{
                ...insetStyle,
                padding: "10px 12px",
                borderRadius: "14px",
                display: "flex",
                flexDirection: "column",
                gap: "8px"
              }}
            >
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
                <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
                  <span
                    style={{
                      width: "28px",
                      height: "28px",
                      borderRadius: "999px",
                      backgroundColor: colors.accent,
                      color: colors.accentText,
                      fontSize: "11px",
                      fontWeight: 800,
                      display: "inline-flex",
                      alignItems: "center",
                      justifyContent: "center"
                    }}
                  >
                    {diner.dinerInitials}
                  </span>
                  <strong style={{ fontSize: "14px", color: colors.text }}>{diner.dinerNameEs}</strong>
                </div>
                <div style={{ display: "inline-flex", alignItems: "center", gap: "6px" }}>
                  <strong style={{ fontSize: "14px", color: colors.text }}>{formatMoneyMinor(diner.priceMinor)}</strong>
                  <button
                    type="button"
                    data-testid={`pension-paid-toggle-${idx}`}
                    aria-pressed={paid}
                    onClick={() => setPaidMap((p) => ({ ...p, [diner.dinerId]: !p[diner.dinerId] }))}
                    style={{
                      minHeight: "32px",
                      padding: "3px 10px",
                      borderRadius: "999px",
                      border: `1px solid ${paid ? colors.okText : colors.border}`,
                      backgroundColor: paid ? colors.okBg : "transparent",
                      color: paid ? colors.okText : colors.muted,
                      fontSize: "11px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    {paid ? "✓ Pagó su cuota" : "Marcar pagado"}
                  </button>
                </div>
              </div>
              <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "8px" }}>
                <select
                  aria-label={`Sopa para ${diner.dinerNameEs}`}
                  value={diner.soupEs}
                  onChange={(e) => {
                    const val = e.target.value;
                    setDiners((prev) => prev.map((row) => (row.dinerId === diner.dinerId ? { ...row, soupEs: val } : row)));
                  }}
                  style={{
                    minHeight: "36px",
                    padding: "4px 8px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontSize: "12px"
                  }}
                >
                  {plan.soupOptionsEs.map((s) => (
                    <option key={s} value={s}>
                      Sopa: {s}
                    </option>
                  ))}
                </select>
                <select
                  aria-label={`Segundo para ${diner.dinerNameEs}`}
                  value={diner.mainEs}
                  onChange={(e) => {
                    const val = e.target.value;
                    const isDiet = val.toLowerCase().includes("grillé") || val.toLowerCase().includes("dieta");
                    setDiners((prev) =>
                      prev.map((row) =>
                        row.dinerId === diner.dinerId
                          ? { ...row, mainEs: val, priceMinor: isDiet ? 3_200 : 2_800 }
                          : row
                      )
                    );
                  }}
                  style={{
                    minHeight: "36px",
                    padding: "4px 8px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontSize: "12px"
                  }}
                >
                  {plan.mainOptionsEs.map((m) => (
                    <option key={m} value={m}>
                      Segundo: {m}
                    </option>
                  ))}
                </select>
              </div>
            </div>
          );
        })}
      </div>

      {/* Summary & Single Consolidated QR Action */}
      <div
        className="ap-glass-inset"
        style={{
          ...insetStyle,
          padding: "14px 16px",
          borderRadius: "18px",
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          flexWrap: "wrap",
          gap: "12px"
        }}
      >
        <div style={{ display: "flex", flexDirection: "column", gap: "2px" }}>
          <span style={{ fontSize: "12px", color: colors.muted }}>
            1 solo pago consolidado · Crédito SIAT 13%: {formatMoneyMinor(computed.siatCredit)}
          </span>
          <strong data-testid="pension-live-total" style={{ fontSize: "21px", color: colors.text }}>
            {formatMoneyMinor(computed.total)}
          </strong>
        </div>
        <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
          {inSharedRoom && onTriggerRoomSplit && (
            <button
              type="button"
              data-testid="pension-sync-room-vaquita-btn"
              className="ap-glass-pill"
              onClick={() => {
                triggerAppetiteHaptic("selection");
                onTriggerRoomSplit();
              }}
              style={{
                ...pillStyle,
                minHeight: "42px",
                padding: "8px 14px",
                borderRadius: "999px",
                color: colors.accent,
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Vaquita en Sala Compartida
            </button>
          )}
          <button
            type="button"
            data-testid="pension-confirm-single-qr-btn"
            onClick={() => {
              triggerAppetiteHaptic("impactLight");
              setShowConsolidatedSheet(true);
              window.setTimeout(() => consolidatedRef.current?.scrollIntoView({ behavior: "smooth", block: "nearest" }), 60);
            }}
            style={{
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
            Generar 1 Solo Pedido + 1 Solo QR
          </button>
        </div>
      </div>

      {showConsolidatedSheet && (
        <div
          ref={consolidatedRef}
          data-testid="pension-single-qr-sheet"
          className="ap-glass-inset"
          style={{
            ...insetStyle,
            padding: "16px",
            borderRadius: "20px",
            border: `2px solid ${colors.accent}`,
            display: "flex",
            flexDirection: "column",
            gap: "12px"
          }}
        >
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
            <strong style={{ fontSize: "15px", color: colors.okText }}>
              ✓ 1 Solo QR Simple Verificado · {plan.expectedLegalTitular}
            </strong>
            <strong style={{ fontSize: "17px", color: colors.accent }}>{formatMoneyMinor(computed.total)}</strong>
          </div>
          <div style={{ display: "flex", flexWrap: "wrap", gap: "14px", alignItems: "center" }}>
            <div style={{ backgroundColor: "#FFFFFF", padding: "10px", borderRadius: "14px", border: `1px solid ${colors.border}` }}>
              <QrCodeSvg
                payload={singleQrPayload}
                sizePx={132}
                ariaLabel={`QR Simple único de ${plan.expectedLegalTitular} por ${formatMoneyMinor(computed.total)}`}
                testId="pension-single-qr-svg"
              />
            </div>
            <pre
              style={{
                flex: "1 1 220px",
                margin: 0,
                whiteSpace: "pre-wrap",
                fontFamily: "inherit",
                fontSize: "12px",
                lineHeight: 1.45,
                color: colors.text
              }}
            >
              {buildConsolidatedWhatsappText()}
            </pre>
          </div>
          <div style={{ fontSize: "12px", color: colors.muted }}>{plan.zeroCustodyNoticeEs}</div>
          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
            {onPayWithZensy && computed.total > 0 && (
              <button
                type="button"
                data-testid="vertical-pay-with-zensy-btn"
                onClick={() =>
                  onPayWithZensy({
                    originCardKind: "OFFICE_PENSION_ORDER",
                    titleEs: `Pensión Oficina (${diners.length} platos) · ${plan.pensionDisplayName}`,
                    merchantId: "pension_oficina",
                    merchantDisplayName: plan.expectedLegalTitular,
                    amountBobMinor: computed.total
                  })
                }
                style={{
                  minHeight: "40px",
                  padding: "6px 16px",
                  borderRadius: "999px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Pagar con Zensy ({formatMoneyMinor(computed.total)})
              </button>
            )}
            <button
              type="button"
              className="ap-glass-pill"
              onClick={() => {
                if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                  void navigator.clipboard.writeText(buildConsolidatedWhatsappText()).catch(() => {});
                }
                setCopiedSingleOrder(true);
                window.setTimeout(() => setCopiedSingleOrder(false), 2400);
              }}
              style={{ ...pillStyle, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "13px", fontWeight: 700, cursor: "pointer" }}
            >
              {copiedSingleOrder ? "✓ Pedido único copiado" : "Copiar pedido consolidado"}
            </button>
            <a
              data-testid="pension-whatsapp-single-order-btn"
              href={whatsappHref}
              target="_blank"
              rel="noopener noreferrer"
              onClick={(e) => {
                e.preventDefault();
                if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                  void navigator.clipboard.writeText(buildConsolidatedWhatsappText()).catch(() => {});
                }
                setCopiedSingleOrder(true);
              }}
              style={{
                minHeight: "40px",
                padding: "6px 16px",
                borderRadius: "999px",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontSize: "13px",
                fontWeight: 700,
                textDecoration: "none",
                display: "inline-flex",
                alignItems: "center"
              }}
            >
              Enviar 1 Solo Pedido a WhatsApp
            </a>
          </div>
        </div>
      )}
    </div>
  );
};

// ============================================================================
// C3: BeverageDeliveryOptimizerCard
//     PedidosYa Market / Market-Drinks vs. Licorerías en App vs.
//     Sucursal Súper Cercana + Yango Delivery vs. Distribuidora Zonal 0% (24h)
// ============================================================================
const EMPTY_PERKS_LIST: string[] = [];

export const BeverageDeliveryOptimizerCard: React.FC<{
  plan: BeverageDeliveryPlanUi;
  isMobile: boolean;
  isGlass: boolean;
  colors: LocalMarketCardColors;
  activePerks?: string[];
  onPayWithZensy?: (order: ZensyCheckoutOrderIntent) => void;
}> = ({ plan, isMobile, isGlass, colors, activePerks = EMPTY_PERKS_LIST, onPayWithZensy }) => {
  const [selectedZoneId, setSelectedZoneId] = useState<string>(plan.selectedZoneId || plan.zones[0]?.zoneId || "");
  const [isLateNight, setIsLateNight] = useState<boolean>(Boolean(plan.isLateNightAfter2230));
  const [serveColdNow, setServeColdNow] = useState<boolean>(plan.serveColdNow !== false);
  const [checkedMap, setCheckedMap] = useState<Record<string, boolean>>(() => {
    const m: Record<string, boolean> = {};
    plan.items.forEach((it) => {
      m[it.itemId] = true;
    });
    return m;
  });
  const [qtyMap, setQtyMap] = useState<Record<string, number>>(() => {
    const m: Record<string, number> = {};
    plan.items.forEach((it) => {
      m[it.itemId] = Math.max(1, it.quantity);
    });
    return m;
  });
  const [preferredChannelId, setPreferredChannelId] = useState<string | null>(null);
  const [splitPeople, setSplitPeople] = useState<number>(4);
  const [qrState, setQrState] = useState<"NONE" | "VERIFIED_OFFICIAL" | "BLOCKED_IMPOSTOR">("NONE");
  const [showOrderPreview, setShowOrderPreview] = useState<boolean>(false);
  const [copiedOrder, setCopiedOrder] = useState<boolean>(false);

  useEffect(() => {
    setSelectedZoneId(plan.selectedZoneId || plan.zones[0]?.zoneId || "");
    setIsLateNight(Boolean(plan.isLateNightAfter2230));
    setServeColdNow(plan.serveColdNow !== false);
    const cInit: Record<string, boolean> = {};
    const qInit: Record<string, number> = {};
    plan.items.forEach((it) => {
      cInit[it.itemId] = true;
      qInit[it.itemId] = Math.max(1, it.quantity);
    });
    setCheckedMap(cInit);
    setQtyMap(qInit);
    setPreferredChannelId(null);
    setQrState("NONE");
    setShowOrderPreview(false);
  }, [plan.planId]);

  const insetStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };
  const pillStyle: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.solidMoneyBg, border: `${colors.borderWidth} solid ${colors.border}` };

  const activeZone = useMemo(
    () => plan.zones.find((z) => z.zoneId === selectedZoneId) ?? plan.zones[0]!,
    [plan.zones, selectedZoneId]
  );

  const computed = useMemo(() => {
    const activeItems = plan.items
      .filter((it) => checkedMap[it.itemId] !== false)
      .map((it) => ({ ...it, activeQty: Math.max(1, qtyMap[it.itemId] ?? it.quantity) }));

    const containsAlcohol = activeItems.some((it) => it.isAlcoholic);
    const hasExplicitIce = activeItems.some((it) => Boolean(it.isIceOrComplement));
    const totalWeightGrams = activeItems.reduce((acc, it) => acc + it.weightGramsPerUnit * it.activeQty, 0);
    const requiresAuto = totalWeightGrams > 12_000;
    const weightFormatted = `${Math.floor(totalWeightGrams / 1000)},${Math.floor((totalWeightGrams % 1000) / 100)} kg`;

    const superSub = activeItems.reduce((acc, it) => acc + it.superShelfUnitMinor * it.activeQty, 0);
    const zonalSub = activeItems.reduce((acc, it) => acc + it.zonalDirectUnitMinor * it.activeQty, 0);
    const pyaSub = activeItems.reduce((acc, it) => acc + it.pedidosYaMarketUnitMinor * it.activeQty, 0);
    const appLicSub = activeItems.reduce((acc, it) => acc + it.appAggregatorLicoreriaUnitMinor * it.activeQty, 0);

    const bankDiscount = activePerks.includes("BNB_SUPER_12")
      ? Math.round((superSub * 12) / 100)
      : activePerks.includes("BMSC_SUPER_10")
        ? Math.round((superSub * 10) / 100)
        : activePerks.includes("BCP_QR_8")
          ? Math.round((superSub * 8) / 100)
          : 0;

    const coldIceAdjSuper = serveColdNow && !hasExplicitIce && activeItems.length > 0 ? 1_000 : 0;
    const superDelivery = activeItems.length === 0
      ? 0
      : requiresAuto
        ? activeZone.yangoAutoFromSuperFeeMinor
        : activeZone.yangoMotoFromSuperFeeMinor;
    const superTotal = activeItems.length === 0 ? 0 : Math.max(100, superSub - bankDiscount + coldIceAdjSuper + superDelivery);

    const nightAppFee = isLateNight && activeItems.length > 0 ? 500 : 0;
    const zonalDelivery = activeItems.length === 0
      ? 0
      : zonalSub >= activeZone.zonalFreeDeliveryThresholdMinor && !requiresAuto
        ? 0
        : activeZone.zonalMotoPropiaFeeMinor + (requiresAuto ? 400 : 0);
    const zonalTotal = activeItems.length === 0 ? 0 : zonalSub + zonalDelivery;

    const pyaDelivery = activeItems.length === 0 ? 0 : activeZone.pyaMarketDeliveryFeeMinor + (requiresAuto ? 400 : 0);
    const pyaSvcNight = activeItems.length === 0 ? 0 : activeZone.pyaMarketServiceFeeMinor + nightAppFee;
    const pyaTotal = activeItems.length === 0 ? 0 : pyaSub + pyaDelivery + pyaSvcNight;

    const appLicDelivery = activeItems.length === 0 ? 0 : activeZone.appLicoreriaDeliveryFeeMinor + (requiresAuto ? 400 : 0);
    const appLicSvcNight = activeItems.length === 0 ? 0 : activeZone.appLicoreriaServiceFeeMinor + nightAppFee;
    const appLicTotal = activeItems.length === 0 ? 0 : appLicSub + appLicDelivery + appLicSvcNight;

    const worstAppTotal = Math.max(pyaTotal, appLicTotal);

    const rawChannels: BeverageChannelQuoteUi[] = [
      {
        channelId: "SUPER_CERCANO_YANGO",
        labelEs: "Sucursal Súper Cercana + Yango Delivery",
        branchOrSourceEs: activeZone.nearestSuperBranchEs,
        distanceAndEtaEs: `${activeZone.superDistanceKmLabelEs} · 25–40 min`,
        temperatureNoteEs: !serveColdNow
          ? "Precio real de góndola (0% recargo) · Al tiempo"
          : coldIceAdjSuper > 0
            ? "Góndola (22°C) + Bolsa Hielo 5 kg incluida para comparación justa"
            : "Precio real de góndola (0% recargo) · Hielo 5 kg incluido en lista",
        availableNow: !isLateNight,
        unavailableReasonEs: isLateNight ? "Supermercados cerrados después de 22:30" : "",
        productsSubtotalMinor: superSub,
        coldIceAdjustmentMinor: coldIceAdjSuper,
        deliveryFeeMinor: superDelivery,
        serviceAndNightFeeMinor: 0,
        bankPerkDiscountMinor: bankDiscount,
        totalMinor: superTotal,
        savingVsWorstAppMinor: Math.max(0, worstAppTotal - superTotal),
        siat13CreditMinor: siat13Minor(Math.max(0, superSub - bankDiscount + coldIceAdjSuper)),
        courierModeBadgeEs: requiresAuto ? "Yango Auto (>12 kg)" : "Yango Moto Courier",
        winner: false
      },
      {
        channelId: "LICORERIA_ZONA_DIRECTA",
        labelEs: "Licorería / Distribuidora Zonal Directa (0% Comisión App)",
        branchOrSourceEs: `${activeZone.zonalDirectStoreNameEs} · ${activeZone.zonalDirectWhatsappDisplay}`,
        distanceAndEtaEs: `${activeZone.zonalDirectDistanceKmLabelEs} · 20–35 min`,
        temperatureNoteEs: "Cámara fría 4°C lista para tomar · Abierta 24h · SENASAG + NIT",
        availableNow: true,
        productsSubtotalMinor: zonalSub,
        coldIceAdjustmentMinor: 0,
        deliveryFeeMinor: zonalDelivery,
        serviceAndNightFeeMinor: 0,
        bankPerkDiscountMinor: 0,
        totalMinor: zonalTotal,
        savingVsWorstAppMinor: Math.max(0, worstAppTotal - zonalTotal),
        siat13CreditMinor: siat13Minor(zonalSub),
        courierModeBadgeEs: zonalDelivery === 0 && activeItems.length > 0 ? "Moto Propia 24h GRATIS" : "Moto Propia 24h / Yango",
        winner: false
      },
      {
        channelId: "PEDIDOSYA_MARKET_DRINKS",
        labelEs: "PedidosYa Market / Market-Drinks",
        branchOrSourceEs: activeZone.pyaMarketDarkStoreLabelEs,
        distanceAndEtaEs: activeZone.pyaMarketInPolygon
          ? `${activeZone.pyaMarketDistanceKmLabelEs} · 22–38 min`
          : `${activeZone.pyaMarketDistanceKmLabelEs} · Radio extendido 40–60 min`,
        temperatureNoteEs: activeZone.pyaMarketInPolygon
          ? "Cámara fría 4°C · Catálogo con +18% aprox. + tarifa de servicio"
          : "Cobertura limitada / recargo por zona lejana (+18% catálogo + envío extendido)",
        availableNow: true,
        productsSubtotalMinor: pyaSub,
        coldIceAdjustmentMinor: 0,
        deliveryFeeMinor: pyaDelivery,
        serviceAndNightFeeMinor: pyaSvcNight,
        bankPerkDiscountMinor: 0,
        totalMinor: pyaTotal,
        savingVsWorstAppMinor: Math.max(0, worstAppTotal - pyaTotal),
        siat13CreditMinor: siat13Minor(pyaSub),
        courierModeBadgeEs: activeZone.pyaMarketInPolygon ? "Dark-Store App" : "Recargo Zona Lejana",
        winner: false
      },
      {
        channelId: "APP_LICORERIA_AGREGADOR",
        labelEs: "Licorería en App Agregadora (PedidosYa / Yango Tiendas)",
        branchOrSourceEs: activeZone.appLicoreriaExamplesEs,
        distanceAndEtaEs: `${activeZone.appLicoreriaDistanceKmLabelEs} · 35–55 min`,
        temperatureNoteEs: "Cámara fría 4°C · Catálogo inflado +24%–28% + flete distancia + servicio",
        availableNow: true,
        productsSubtotalMinor: appLicSub,
        coldIceAdjustmentMinor: 0,
        deliveryFeeMinor: appLicDelivery,
        serviceAndNightFeeMinor: appLicSvcNight,
        bankPerkDiscountMinor: 0,
        totalMinor: appLicTotal,
        savingVsWorstAppMinor: 0,
        siat13CreditMinor: siat13Minor(appLicSub),
        courierModeBadgeEs: isLateNight ? "App + Recargo Nocturno" : "Repartidor App",
        winner: false
      }
    ];

    const available = rawChannels.filter((c) => c.availableNow);
    const best = available.reduce((min, cur) => (cur.totalMinor < min.totalMinor ? cur : min), available[0] ?? rawChannels[0]!);
    const channels = rawChannels.map((c) => ({ ...c, winner: c.channelId === best.channelId }));

    const chosen =
      (preferredChannelId && channels.find((c) => c.channelId === preferredChannelId && c.availableNow)) || best;

    const checkoutMerchantId =
      chosen.channelId === "SUPER_CERCANO_YANGO" ? activeZone.nearestSuperMerchantId : "licoreria_zona_directa";
    const checkoutLegalTitular =
      chosen.channelId === "SUPER_CERCANO_YANGO"
        ? activeZone.nearestSuperMerchantId === "fidalga"
          ? "SUPERMERCADOS FIDALGA S.R.L."
          : activeZone.nearestSuperMerchantId === "icnorte"
            ? "IC NORTE S.A."
            : "HIPERMAXI S.A."
        : activeZone.zonalDirectLegalTitular;
    const checkoutNit =
      chosen.channelId === "SUPER_CERCANO_YANGO"
        ? activeZone.nearestSuperMerchantId === "fidalga"
          ? "1028311024"
          : activeZone.nearestSuperMerchantId === "icnorte"
            ? "1020344028"
            : "1028353021"
        : activeZone.zonalDirectNit;

    const perPersonShare = splitPeople > 0 ? Math.floor(chosen.totalMinor / splitPeople) : chosen.totalMinor;
    const officialQr = `SIMPLEQR|BEB-${plan.city}-${activeZone.zoneId}|${chosen.totalMinor}|${checkoutLegalTitular.replace(/[^A-Z0-9]+/g, "_")}`;

    return {
      activeItems,
      containsAlcohol,
      requiresAuto,
      weightFormatted,
      channels,
      best,
      chosen,
      checkoutMerchantId,
      checkoutLegalTitular,
      checkoutNit,
      perPersonShare,
      officialQr
    };
  }, [activePerks, activeZone, checkedMap, isLateNight, plan.city, plan.items, preferredChannelId, qtyMap, serveColdNow, splitPeople]);

  const buildOrderText = () => {
    const lines = computed.activeItems.map((it) => `- ${it.activeQty}× ${it.titleEs} (${it.presentationLabelEs})`);
    return [
      `Hola ${computed.chosen.branchOrSourceEs}, envío pedido optimizado por Zensy Bolivia:`,
      `Zona de entrega: ${activeZone.zoneNameEs} (${activeZone.areaBadgeEs})`,
      `Canal: ${computed.chosen.labelEs} · ${computed.chosen.courierModeBadgeEs}`,
      `Temperatura: ${serveColdNow ? "Frío listo para servir (4°C / con hielo)" : "Al tiempo"}`,
      ...lines,
      `Peso estimado: ${computed.weightFormatted}`,
      `Total estimado: ${formatMoneyMinor(computed.chosen.totalMinor)} (ahorro ${formatMoneyMinor(computed.chosen.savingVsWorstAppMinor)} vs. app agregadora)`,
      `Solicito QR Simple a titular verificado ${computed.checkoutLegalTitular} (NIT ${computed.checkoutNit}) con Factura Electrónica SIAT.`
    ].join("\n");
  };

  const whatsappHref = `https://wa.me/?text=${encodeURIComponent(buildOrderText())}`;

  return (
    <div
      data-testid="agent-inline-beverage-delivery-card"
      style={{ display: "flex", flexDirection: "column", gap: "14px", width: "100%", minWidth: 0 }}
    >
      {/* Header & Live Saving Summary */}
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "10px", flexWrap: "wrap" }}>
        <div style={{ minWidth: 0, flex: "1 1 220px" }}>
          <div style={{ display: "flex", alignItems: "center", gap: "6px", flexWrap: "wrap", marginBottom: "4px" }}>
            <AppetiteBadge tone="brand">Bebidas & Licorería por Zona</AppetiteBadge>
            <AppetiteBadge tone="info">{activeZone.areaBadgeEs}</AppetiteBadge>
            <AppetiteBadge tone={computed.requiresAuto ? "warning" : "success"}>
              {computed.weightFormatted} · {computed.requiresAuto ? "Auto Yango (>12 kg)" : "Moto Courier"}
            </AppetiteBadge>
          </div>
          <strong style={{ fontSize: "17px", color: colors.text, display: "block", lineHeight: 1.3 }}>
            {activeZone.zoneNameEs}: {computed.best.labelEs}
          </strong>
          <span style={{ fontSize: "13px", color: colors.muted, display: "block", marginTop: "3px", lineHeight: 1.45 }}>
            {activeZone.pyaMarketLocationPenaltyEs}
          </span>
        </div>
        <div
          data-testid="beverage-saving-badge"
          style={{
            padding: "8px 14px",
            borderRadius: "16px",
            backgroundColor: colors.okBg,
            color: colors.okText,
            fontSize: "13px",
            fontWeight: 800,
            textAlign: "right"
          }}
        >
          Ahorras {formatMoneyMinor(computed.best.savingVsWorstAppMinor)} vs. app
          <span style={{ display: "block", fontSize: "11px", fontWeight: 700 }}>
            SIAT 13%: {formatMoneyMinor(computed.best.siat13CreditMinor)}
          </span>
        </div>
      </div>

      {/* Location / Zone Selector */}
      <div className="ap-glass-inset" style={{ ...insetStyle, padding: "12px", borderRadius: "18px", display: "flex", flexDirection: "column", gap: "8px" }}>
        <span style={{ fontSize: "12px", fontWeight: 800, color: colors.text }}>
          1. Elige tu zona / ubicación real (recalcula polígonos PedidosYa Market y distancia Yango):
        </span>
        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
          {plan.zones.map((z) => {
            const active = z.zoneId === activeZone.zoneId;
            return (
              <button
                key={z.zoneId}
                type="button"
                data-testid={`beverage-zone-${z.zoneId}`}
                aria-pressed={active}
                className={active ? undefined : "ap-glass-pill"}
                onClick={() => {
                  triggerAppetiteHaptic("selection");
                  setSelectedZoneId(z.zoneId);
                  setPreferredChannelId(null);
                  setQrState("NONE");
                }}
                style={{
                  ...(active
                    ? { backgroundColor: colors.accent, color: colors.accentText, border: `1px solid ${colors.accent}` }
                    : { ...pillStyle, color: colors.text }),
                  minHeight: "38px",
                  padding: "6px 12px",
                  borderRadius: "999px",
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                {z.zoneNameEs} {!z.pyaMarketInPolygon ? "· Fuera polígono app" : ""}
              </button>
            );
          })}
        </div>

        {/* Time of Day & Cold-Chain Toggles */}
        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px", marginTop: "4px" }}>
          <button
            type="button"
            data-testid="beverage-time-day-btn"
            aria-pressed={!isLateNight}
            className={!isLateNight ? undefined : "ap-glass-pill"}
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setIsLateNight(false);
              setPreferredChannelId(null);
            }}
            style={{
              ...(!isLateNight
                ? { backgroundColor: colors.accent, color: colors.accentText, border: `1px solid ${colors.accent}` }
                : { ...pillStyle, color: colors.text }),
              minHeight: "38px",
              padding: "6px 12px",
              borderRadius: "999px",
              fontSize: "12px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            Día / Tarde (Súpers abiertos)
          </button>
          <button
            type="button"
            data-testid="beverage-time-night-btn"
            aria-pressed={isLateNight}
            className={isLateNight ? undefined : "ap-glass-pill"}
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setIsLateNight(true);
              setPreferredChannelId(null);
            }}
            style={{
              ...(isLateNight
                ? { backgroundColor: colors.accent, color: colors.accentText, border: `1px solid ${colors.accent}` }
                : { ...pillStyle, color: colors.text }),
              minHeight: "38px",
              padding: "6px 12px",
              borderRadius: "999px",
              fontSize: "12px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            Noche &gt; 22:30 (Súpers cerrados · 24h)
          </button>
          <button
            type="button"
            data-testid="beverage-cold-toggle-btn"
            aria-pressed={serveColdNow}
            className={serveColdNow ? undefined : "ap-glass-pill"}
            onClick={() => {
              triggerAppetiteHaptic("selection");
              setServeColdNow((v) => !v);
            }}
            style={{
              ...(serveColdNow
                ? { backgroundColor: colors.okBg, color: colors.okText, border: `1px solid ${colors.okText}` }
                : { ...pillStyle, color: colors.text }),
              minHeight: "38px",
              padding: "6px 12px",
              borderRadius: "999px",
              fontSize: "12px",
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {serveColdNow ? "✓ Frío 4°C (suma hielo en Súper)" : "Al tiempo (despensa)"}
          </button>
        </div>
      </div>

      {/* 4-Channel Transparent Comparison Matrix */}
      <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(2, minmax(0, 1fr))", gap: "10px" }}>
        {computed.channels.map((ch) => {
          const isChosen = ch.channelId === computed.chosen.channelId;
          return (
            <div
              key={ch.channelId}
              data-testid={`beverage-channel-${ch.channelId}`}
              className="ap-glass-inset"
              style={{
                ...insetStyle,
                padding: "13px",
                borderRadius: "18px",
                border: isChosen
                  ? `2px solid ${colors.accent}`
                  : !ch.availableNow
                    ? `1px dashed ${colors.border}`
                    : `${colors.borderWidth} solid ${colors.border}`,
                opacity: ch.availableNow ? 1 : 0.78,
                display: "flex",
                flexDirection: "column",
                justifyContent: "space-between",
                gap: "8px",
                minWidth: 0
              }}
            >
              <div style={{ display: "flex", flexDirection: "column", gap: "4px" }}>
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "6px", flexWrap: "wrap" }}>
                  <span style={{ fontSize: "11px", fontWeight: 800, color: ch.winner ? colors.okText : colors.muted }}>
                    {ch.winner
                      ? "★ MEJOR OPCIÓN EN TU ZONA"
                      : !ch.availableNow
                        ? "NO DISPONIBLE A ESTA HORA"
                        : ch.courierModeBadgeEs}
                  </span>
                  <strong style={{ fontSize: "16px", color: colors.text }}>
                    {formatMoneyMinor(ch.totalMinor)}
                  </strong>
                </div>
                <strong style={{ fontSize: "14px", color: colors.text, lineHeight: 1.3 }}>{ch.labelEs}</strong>
                <span style={{ fontSize: "12px", color: colors.muted }}>{ch.branchOrSourceEs}</span>
                <span style={{ fontSize: "12px", fontWeight: 700, color: colors.text }}>{ch.distanceAndEtaEs}</span>
                <span style={{ fontSize: "11px", color: colors.muted, lineHeight: 1.4 }}>{ch.temperatureNoteEs}</span>
                {!ch.availableNow && ch.unavailableReasonEs && (
                  <span
                    style={{
                      fontSize: "11px",
                      fontWeight: 700,
                      padding: "4px 8px",
                      borderRadius: "8px",
                      backgroundColor: colors.warnBg,
                      color: colors.warnText
                    }}
                  >
                    {ch.unavailableReasonEs}
                  </span>
                )}
              </div>

              <div style={{ fontSize: "11px", color: colors.muted, borderTop: `1px solid ${colors.border}`, paddingTop: "6px", display: "flex", flexDirection: "column", gap: "2px" }}>
                <span>Productos: {formatMoneyMinor(ch.productsSubtotalMinor)}</span>
                {ch.coldIceAdjustmentMinor > 0 && <span>Hielo 5 kg (ajuste frío justo): +{formatMoneyMinor(ch.coldIceAdjustmentMinor)}</span>}
                <span>Envío ({ch.courierModeBadgeEs}): {ch.deliveryFeeMinor === 0 ? "GRATIS" : formatMoneyMinor(ch.deliveryFeeMinor)}</span>
                {ch.serviceAndNightFeeMinor > 0 && <span>Tarifa servicio / nocturno app: +{formatMoneyMinor(ch.serviceAndNightFeeMinor)}</span>}
                {(ch.bankPerkDiscountMinor ?? 0) > 0 && (
                  <span style={{ color: colors.okText, fontWeight: 700 }}>
                    Descuento banco activo: -{formatMoneyMinor(ch.bankPerkDiscountMinor ?? 0)}
                  </span>
                )}
                {ch.availableNow && (
                  <button
                    type="button"
                    data-testid={`beverage-select-channel-${ch.channelId}`}
                    onClick={() => {
                      triggerAppetiteHaptic("selection");
                      setPreferredChannelId(ch.channelId);
                      setQrState("NONE");
                    }}
                    style={{
                      marginTop: "6px",
                      minHeight: "36px",
                      padding: "4px 10px",
                      borderRadius: "999px",
                      border: `1px solid ${isChosen ? colors.accent : colors.border}`,
                      backgroundColor: isChosen ? colors.accent : colors.solidMoneyBg,
                      color: isChosen ? colors.accentText : colors.text,
                      fontSize: "12px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    {isChosen ? "✓ Canal seleccionado" : "Elegir este canal"}
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>

      {/* Editable Beverage Basket */}
      <div className="ap-glass-inset" style={{ ...insetStyle, padding: "12px", borderRadius: "18px", display: "flex", flexDirection: "column", gap: "8px" }}>
        <strong style={{ fontSize: "13px", color: colors.text }}>
          2. Ajusta tu pedido (precios transparentes por canal):
        </strong>
        {plan.items.map((it) => {
          const checked = checkedMap[it.itemId] !== false;
          const q = Math.max(1, qtyMap[it.itemId] ?? it.quantity);
          const bsPerL =
            it.volumeMlPerUnit > 0
              ? ` · ${formatMoneyMinor(Math.round((it.superShelfUnitMinor * 1000) / it.volumeMlPerUnit))}/L`
              : "";
          return (
            <div
              key={it.itemId}
              style={{
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                gap: "8px",
                flexWrap: "wrap",
                padding: "8px 10px",
                borderRadius: "12px",
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                opacity: checked ? 1 : 0.55
              }}
            >
              <label style={{ display: "flex", alignItems: "flex-start", gap: "8px", flex: "1 1 200px", cursor: "pointer", minWidth: 0 }}>
                <input
                  type="checkbox"
                  checked={checked}
                  onChange={() => setCheckedMap((prev) => ({ ...prev, [it.itemId]: !checked }))}
                  style={{ width: "18px", height: "18px", marginTop: "2px", accentColor: colors.accent }}
                />
                <span style={{ minWidth: 0 }}>
                  <strong style={{ fontSize: "13px", color: colors.text, display: "block" }}>{it.titleEs}</strong>
                  <span style={{ fontSize: "11px", color: colors.muted, display: "block" }}>
                    {it.presentationLabelEs}{bsPerL} · Súper {formatMoneyMinor(it.superShelfUnitMinor)} · Directo {formatMoneyMinor(it.zonalDirectUnitMinor)} · PYa Market {formatMoneyMinor(it.pedidosYaMarketUnitMinor)} · App Lic. {formatMoneyMinor(it.appAggregatorLicoreriaUnitMinor)}
                  </span>
                </span>
              </label>
              <div style={{ display: "inline-flex", alignItems: "center", gap: "6px" }}>
                <button
                  type="button"
                  aria-label={`Quitar uno de ${it.titleEs}`}
                  onClick={() => setQtyMap((prev) => ({ ...prev, [it.itemId]: Math.max(1, q - 1) }))}
                  style={{ ...pillStyle, minWidth: "36px", minHeight: "36px", borderRadius: "999px", color: colors.text, fontWeight: 800, cursor: "pointer" }}
                >
                  −
                </button>
                <span style={{ minWidth: "22px", textAlign: "center", fontSize: "13px", fontWeight: 800, color: colors.text }}>{q}</span>
                <button
                  type="button"
                  aria-label={`Agregar uno de ${it.titleEs}`}
                  onClick={() => setQtyMap((prev) => ({ ...prev, [it.itemId]: Math.min(12, q + 1) }))}
                  style={{ ...pillStyle, minWidth: "36px", minHeight: "36px", borderRadius: "999px", color: colors.text, fontWeight: 800, cursor: "pointer" }}
                >
                  +
                </button>
              </div>
            </div>
          );
        })}
      </div>

      {/* Anti-Quishing Shield + Vaquita Split + Pay with Zensy */}
      <div className="ap-glass-inset" style={{ ...insetStyle, padding: "12px", borderRadius: "18px", display: "flex", flexDirection: "column", gap: "10px" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
          <span style={{ fontSize: "12px", fontWeight: 700, color: colors.text }}>
            Vaquita sin custodia (Bs 0,00 retenidos): dividir entre{" "}
            <strong style={{ color: colors.accent }}>{splitPeople} amigos</strong> ={" "}
            <strong>{formatMoneyMinor(computed.perPersonShare)} c/u</strong>
          </span>
          <div style={{ display: "inline-flex", gap: "6px" }}>
            <button
              type="button"
              aria-label="Menos amigos en vaquita"
              onClick={() => setSplitPeople((n) => Math.max(2, n - 1))}
              style={{ ...pillStyle, minWidth: "36px", minHeight: "36px", borderRadius: "999px", color: colors.text, fontWeight: 800, cursor: "pointer" }}
            >
              −
            </button>
            <button
              type="button"
              aria-label="Más amigos en vaquita"
              onClick={() => setSplitPeople((n) => Math.min(12, n + 1))}
              style={{ ...pillStyle, minWidth: "36px", minHeight: "36px", borderRadius: "999px", color: colors.text, fontWeight: 800, cursor: "pointer" }}
            >
              +
            </button>
          </div>
        </div>

        <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
          {onPayWithZensy && computed.chosen.totalMinor > 0 && (
            <button
              type="button"
              data-testid="beverage-pay-with-zensy-btn"
              onClick={() =>
                onPayWithZensy({
                  originCardKind: "BEVERAGE_DELIVERY_OPTIMIZER",
                  titleEs: `Bebidas ${activeZone.zoneNameEs} · ${computed.chosen.labelEs}`,
                  merchantId: computed.checkoutMerchantId,
                  merchantDisplayName: computed.checkoutLegalTitular,
                  amountBobMinor: computed.chosen.totalMinor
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
                fontWeight: 800,
                cursor: "pointer"
              }}
            >
              Pagar con Zensy ({formatMoneyMinor(computed.chosen.totalMinor)})
            </button>
          )}
          <button
            type="button"
            data-testid="beverage-verify-official-qr-btn"
            className="ap-glass-pill"
            onClick={() => setQrState("VERIFIED_OFFICIAL")}
            style={{ ...pillStyle, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
          >
            Verificar QR Oficial (SENASAG + NIT)
          </button>
          <button
            type="button"
            data-testid="beverage-simulate-impostor-qr-btn"
            className="ap-glass-pill"
            onClick={() => setQrState("BLOCKED_IMPOSTOR")}
            style={{ ...pillStyle, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.dangerText, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
          >
            Probar QR Falso 24h de Redes
          </button>
          <button
            type="button"
            data-testid="beverage-whatsapp-order-btn"
            className="ap-glass-pill"
            onClick={() => setShowOrderPreview((v) => !v)}
            style={{ ...pillStyle, minHeight: "40px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
          >
            {showOrderPreview ? "Ocultar orden WhatsApp / Yango" : "Ver orden WhatsApp / Yango"}
          </button>
        </div>

        {qrState === "VERIFIED_OFFICIAL" && (
          <div
            data-testid="beverage-qr-verified-panel"
            style={{
              padding: "12px",
              borderRadius: "14px",
              backgroundColor: colors.okBg,
              color: colors.okText,
              display: "flex",
              alignItems: "center",
              gap: "12px",
              flexWrap: "wrap"
            }}
          >
            <div style={{ backgroundColor: "#FFFFFF", padding: "8px", borderRadius: "12px" }}>
              <QrCodeSvg payload={computed.officialQr} sizePx={108} testId="beverage-official-qr-svg" />
            </div>
            <div style={{ flex: "1 1 200px", fontSize: "12px", lineHeight: 1.45 }}>
              <strong style={{ display: "block", fontSize: "13px" }}>
                ✓ QR Simple BCB Verificado · Titular Oficial
              </strong>
              <span>Titular: {computed.checkoutLegalTitular} · NIT {computed.checkoutNit}</span>
              <span style={{ display: "block" }}>
                Monto exacto: {formatMoneyMinor(computed.chosen.totalMinor)} · Factura SIAT 13% ({formatMoneyMinor(computed.chosen.siat13CreditMinor)})
              </span>
            </div>
          </div>
        )}

        {qrState === "BLOCKED_IMPOSTOR" && (
          <div
            data-testid="beverage-qr-blocked-panel"
            style={{
              padding: "12px",
              borderRadius: "14px",
              backgroundColor: colors.dangerBg,
              color: colors.dangerText,
              fontSize: "12px",
              lineHeight: 1.45
            }}
          >
            <strong style={{ display: "block", fontSize: "13px" }}>
              ✕ BLOQUEADO POR ESCUDO ANTI-QUISHING (Licorería 24h Impostora)
            </strong>
            <span>
              El QR recibido apunta a cuenta personal &laquo;CARLOS MAMANI CUENTA PERSONAL&raquo; sin NIT ni registro SENASAG y no coincide con &laquo;{computed.checkoutLegalTitular}&raquo;. Zensy bloqueó la transferencia antes de mover tu saldo.
            </span>
          </div>
        )}

        {showOrderPreview && (
          <div data-testid="beverage-order-preview-sheet" style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
            <pre
              style={{
                margin: 0,
                padding: "10px",
                borderRadius: "12px",
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                border: `1px solid ${colors.border}`,
                fontSize: "12px",
                whiteSpace: "pre-wrap",
                fontFamily: "inherit"
              }}
            >
              {buildOrderText()}
            </pre>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
              <button
                type="button"
                className="ap-glass-pill"
                onClick={() => {
                  if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                    void navigator.clipboard.writeText(buildOrderText()).catch(() => {});
                  }
                  setCopiedOrder(true);
                  window.setTimeout(() => setCopiedOrder(false), 2400);
                }}
                style={{ ...pillStyle, minHeight: "38px", padding: "6px 14px", borderRadius: "999px", color: colors.text, fontSize: "12px", fontWeight: 700, cursor: "pointer" }}
              >
                {copiedOrder ? "✓ Orden copiada" : "Copiar orden"}
              </button>
              <a
                href={whatsappHref}
                target="_blank"
                rel="noopener noreferrer"
                onClick={(e) => {
                  e.preventDefault();
                  if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                    void navigator.clipboard.writeText(buildOrderText()).catch(() => {});
                  }
                  setCopiedOrder(true);
                }}
                style={{
                  minHeight: "38px",
                  padding: "6px 14px",
                  borderRadius: "999px",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "12px",
                  fontWeight: 700,
                  textDecoration: "none",
                  display: "inline-flex",
                  alignItems: "center"
                }}
              >
                Enviar a WhatsApp Directo
              </a>
            </div>
          </div>
        )}
      </div>

      {/* Law 259 Responsible Compliance Footer */}
      {computed.containsAlcohol && (
        <div
          data-testid="beverage-law259-badge"
          style={{
            padding: "8px 12px",
            borderRadius: "12px",
            backgroundColor: colors.warnBg,
            color: colors.warnText,
            fontSize: "11px",
            fontWeight: 700,
            lineHeight: 1.4
          }}
        >
          {plan.law259ComplianceNoticeEs ||
            "Venta responsable Ley N° 259 · Solo mayores de 18 años · Entrega con verificación de edad, registro SENASAG y Factura SIAT."}
        </div>
      )}
    </div>
  );
};
