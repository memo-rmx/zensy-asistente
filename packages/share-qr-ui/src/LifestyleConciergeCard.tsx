import React, { useEffect, useMemo, useRef, useState } from "react";
import type { ZensyCheckoutOrderIntent } from "./BoliviaHostShellAdapter";
import { AppetiteBadge, AppetiteIcon, triggerAppetiteHaptic } from "./appetite";
import { formatMoneyMinor } from "./types";

export interface LifestyleStoreOfferUi {
  offerId: string;
  merchantId: string;
  merchantDisplayName: string;
  titleEs: string;
  categoryLabelEs: string;
  priceMinor: number;
  deliveryFeeMinor: number;
  totalDeliveredMinor: number;
  matchReasonEs: string;
  attributesBadgeEs: string;
  dataSourceBadgeEs: string;
  officialUrl: string;
  installmentsNoteEs?: string;
  normalizedUnitLabelEs?: string;
}

export interface GiftComboProposalUi {
  comboId: string;
  optionLabelEs: string;
  titleEs: string;
  whyItFitsEs: string;
  items: LifestyleStoreOfferUi[];
  totalPriceMinor: number;
  budgetTargetMinor: number;
  remainingBudgetMinor: number;
  withinBudget: boolean;
}

export interface LifestyleConciergePlanUi {
  mode: string; // PERFUME_SOMMELIER | ROOM_DECOR_MATCHER | SECRET_SANTA_GIFT
  city: string;
  headlineEs: string;
  visualOrProfileDiagnosisEs: string;
  detectedTagsEs: string[];
  storesConsultedEs: string[];
  budgetTargetMinor?: number | null;
  recommendations: LifestyleStoreOfferUi[];
  giftCombos?: GiftComboProposalUi[];
  hasUploadedPhoto?: boolean;
  engineUsed?: string;
}

interface LifestyleColors {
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

export interface SharedRoomVoteSummaryUi {
  targetKey: string;
  labelEs: string;
  voterInitials: string[];
  voterNames: string[];
  count: number;
}

export interface LifestyleConciergeCardProps {
  plan: LifestyleConciergePlanUi;
  isMobile: boolean;
  isGlass: boolean;
  colors: LifestyleColors;
  sharedRoomVotes?: SharedRoomVoteSummaryUi[];
  onVoteTarget?: (targetKey: string, labelEs: string) => void;
  onRunFollowUpPrompt?: (promptEs: string, displayTextEs?: string) => void;
  onPayWithZensy?: (order: ZensyCheckoutOrderIntent) => void;
}

function foldSlug(raw: string): string {
  return raw
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "");
}

function buildCompactQuery(titleEs: string): string {
  const words = titleEs
    .split(/\s+/)
    .filter((w) => w.length >= 3 && !/^\d+x\d+$|^\d+$/.test(w))
    .slice(0, 4);
  return (words.length > 0 ? words.join(" ") : titleEs.slice(0, 36)).trim();
}

function resolveLifestylePermalink(
  item: Pick<LifestyleStoreOfferUi, "merchantId" | "titleEs" | "officialUrl">
): string {
  const q = buildCompactQuery(item.titleEs || "productos");
  const enc = encodeURIComponent(q);
  const slug = foldSlug(q) || "productos";
  const fallbackByMerchant = (): string => {
    switch (item.merchantId) {
      case "cosmet":
        return "https://www.cosmet.com.bo/categorias-fragancias";
      case "multicenter":
        return `https://www.multicenter.com/${slug}?_q=${enc}&map=ft`;
      case "casaideas":
        return `https://www.casaideas.com.bo/search/${enc}`;
      case "dismac":
        return `https://www.dismac.com.bo/catalogsearch/result/?q=${enc}`;
      default:
        return "https://www.casaideas.com.bo";
    }
  };

  const raw = (item.officialUrl || "").trim();
  if (!raw) return fallbackByMerchant();
  try {
    const u = new URL(raw);
    if (u.protocol !== "https:") return fallbackByMerchant();
    const host = u.hostname.toLowerCase();
    const path = u.pathname.toLowerCase();
    const isBareHome = path === "" || path === "/";
    // Heal legacy broken store URLs (from older persisted chats or bare homepages)
    if (host.includes("cosmet.com.bo") && (isBareHome || path.includes("catalogsearch"))) {
      return "https://www.cosmet.com.bo/categorias-fragancias";
    }
    if (
      host.includes("multicenter.com.bo") ||
      (host.includes("multicenter.com") && (isBareHome || path.includes("/busqueda")))
    ) {
      return `https://www.multicenter.com/${slug}?_q=${enc}&map=ft`;
    }
    if (host.includes("casaideas.com.bo") && (isBareHome || path.includes("catalogsearch"))) {
      return `https://www.casaideas.com.bo/search/${enc}`;
    }
    if (host.includes("dismac.com.bo") && isBareHome) {
      return `https://www.dismac.com.bo/catalogsearch/result/?q=${enc}`;
    }
    return u.toString();
  } catch {
    return fallbackByMerchant();
  }
}

function friendlySourceLabel(raw: string): string {
  return raw
    .replace(/GraphQL en vivo/gi, "web oficial hoy")
    .replace(/Caché 30 min/gi, "actualizado");
}

function stripSimpleBold(raw: string): string {
  return raw.replace(/\*\*/g, "");
}

export const LifestyleConciergeCard: React.FC<LifestyleConciergeCardProps> = ({
  plan,
  isMobile,
  isGlass,
  colors,
  sharedRoomVotes = [],
  onVoteTarget,
  onRunFollowUpPrompt,
  onPayWithZensy
}) => {
  const initialSelectedMap = useMemo(() => {
    const m: Record<string, boolean> = {};
    const firstComboIds = new Set(plan.giftCombos?.[0]?.items.map((i) => i.offerId) ?? []);
    plan.recommendations.forEach((item, idx) => {
      if (firstComboIds.size > 0) {
        m[item.offerId] = firstComboIds.has(item.offerId);
      } else {
        m[item.offerId] = idx < 2;
      }
    });
    return m;
  }, [plan]);

  const initialQtyMap = useMemo(() => {
    const m: Record<string, number> = {};
    plan.recommendations.forEach((item) => {
      m[item.offerId] = 1;
    });
    return m;
  }, [plan]);

  const [selectedMap, setSelectedMap] = useState<Record<string, boolean>>(initialSelectedMap);
  const [qtyMap, setQtyMap] = useState<Record<string, number>>(initialQtyMap);
  const [activeComboId, setActiveComboId] = useState<string | null>(plan.giftCombos?.[0]?.comboId ?? null);
  const [showDefinitive, setShowDefinitive] = useState(false);
  const [copiedNotice, setCopiedNotice] = useState(false);
  const [expandedOfferId, setExpandedOfferId] = useState<string | null>(null);
  const [copiedOfferId, setCopiedOfferId] = useState<string | null>(null);
  const [showWhatsappSheet, setShowWhatsappSheet] = useState(false);
  const definitiveRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    setSelectedMap(initialSelectedMap);
    setQtyMap(initialQtyMap);
    setActiveComboId(plan.giftCombos?.[0]?.comboId ?? null);
    setShowDefinitive(false);
    setExpandedOfferId(null);
    setShowWhatsappSheet(false);
  }, [plan, initialSelectedMap, initialQtyMap]);

  const insetFallback: React.CSSProperties = isGlass
    ? {}
    : {
        backgroundColor: colors.subtleBg,
        border: `${colors.borderWidth} solid ${colors.border}`
      };

  const pillFallback: React.CSSProperties = isGlass
    ? {}
    : {
        backgroundColor: colors.solidMoneyBg,
        border: `${colors.borderWidth} solid ${colors.border}`
      };

  const selectedItems = useMemo(
    () =>
      plan.recommendations
        .filter((item) => selectedMap[item.offerId])
        .map((item) => {
          const qty = qtyMap[item.offerId] ?? 1;
          return {
            item,
            qty,
            subtotalMinor: item.priceMinor * qty
          };
        }),
    [plan.recommendations, selectedMap, qtyMap]
  );

  const liveSelectedTotalMinor = useMemo(
    () => selectedItems.reduce((acc, row) => acc + row.subtotalMinor, 0),
    [selectedItems]
  );

  const selectedByStore = useMemo(() => {
    const grouped = new Map<string, { merchantDisplayName: string; rows: typeof selectedItems; subtotalMinor: number }>();
    for (const row of selectedItems) {
      const existing = grouped.get(row.item.merchantId);
      if (existing) {
        existing.rows.push(row);
        existing.subtotalMinor += row.subtotalMinor;
      } else {
        grouped.set(row.item.merchantId, {
          merchantDisplayName: row.item.merchantDisplayName,
          rows: [row],
          subtotalMinor: row.subtotalMinor
        });
      }
    }
    return Array.from(grouped.values());
  }, [selectedItems]);

  const budgetMinor = plan.budgetTargetMinor ?? null;
  const remainingAfterSelection = budgetMinor !== null ? budgetMinor - liveSelectedTotalMinor : null;

  const selectCombo = (combo: GiftComboProposalUi) => {
    triggerAppetiteHaptic("selection");
    const ids = new Set(combo.items.map((i) => i.offerId));
    const nextSel: Record<string, boolean> = {};
    const nextQty: Record<string, number> = { ...qtyMap };
    plan.recommendations.forEach((item) => {
      nextSel[item.offerId] = ids.has(item.offerId);
      if (ids.has(item.offerId)) nextQty[item.offerId] = 1;
    });
    setSelectedMap(nextSel);
    setQtyMap(nextQty);
    setActiveComboId(combo.comboId);
    setShowDefinitive(false);
  };

  const toggleItem = (offerId: string) => {
    triggerAppetiteHaptic("selection");
    setSelectedMap((prev) => ({ ...prev, [offerId]: !prev[offerId] }));
    setActiveComboId(null);
  };

  const stepQty = (offerId: string, delta: number) => {
    triggerAppetiteHaptic("impactLight");
    setQtyMap((prev) => ({
      ...prev,
      [offerId]: Math.max(1, Math.min(12, (prev[offerId] ?? 1) + delta))
    }));
    setSelectedMap((prev) => ({ ...prev, [offerId]: true }));
    setActiveComboId(null);
  };

  const buildPlainListText = () => {
    const lines: string[] = [
      `Mi Lista Definitiva (${plan.headlineEs})`,
      `Ciudad: ${plan.city}`,
      ""
    ];
    for (const group of selectedByStore) {
      lines.push(`${group.merchantDisplayName}:`);
      for (const r of group.rows) {
        const href = resolveLifestylePermalink(r.item);
        lines.push(`- ${r.qty}x ${r.item.titleEs} (${formatMoneyMinor(r.subtotalMinor)}) · ${href}`);
      }
      lines.push(`Subtotal ${group.merchantDisplayName}: ${formatMoneyMinor(group.subtotalMinor)}`);
      lines.push("");
    }
    lines.push(`Total seleccionado: ${formatMoneyMinor(liveSelectedTotalMinor)}`);
    if (remainingAfterSelection !== null && remainingAfterSelection >= 0) {
      lines.push(`Te sobran ${formatMoneyMinor(remainingAfterSelection)} de tu presupuesto.`);
    }
    return lines.join("\n");
  };

  const handleCopy = () => {
    const txt = buildPlainListText();
    if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(txt).catch(() => {});
    }
    setCopiedNotice(true);
    setTimeout(() => setCopiedNotice(false), 2600);
  };

  const handleCopyOfferLink = (item: LifestyleStoreOfferUi) => {
    const href = resolveLifestylePermalink(item);
    const payload = `${item.titleEs} (${item.merchantDisplayName} · ${formatMoneyMinor(item.priceMinor)})\n${href}`;
    if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(payload).catch(() => {});
    }
    setCopiedOfferId(item.offerId);
    window.setTimeout(() => {
      setCopiedOfferId((cur) => (cur === item.offerId ? null : cur));
    }, 2600);
  };

  const handleShareWhatsapp = () => {
    triggerAppetiteHaptic("impactLight");
    const txt = buildPlainListText();
    if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(txt).catch(() => {});
    }
    setCopiedNotice(true);
    setShowWhatsappSheet(true);
    if (typeof navigator !== "undefined" && typeof navigator.share === "function") {
      void navigator.share({ title: plan.headlineEs, text: txt }).catch(() => {});
    }
  };

  const whatsappHref = `https://wa.me/?text=${encodeURIComponent(buildPlainListText())}`;

  const modeSubtitle =
    plan.mode === "PERFUME_SOMMELIER"
      ? "Selección por familia olfativa y rango de precio"
      : plan.mode === "ROOM_DECOR_MATCHER"
        ? "Combinación de colores, madera e iluminación para tu espacio"
        : "Propuestas cerradas que respetan tu presupuesto exacto";

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: "14px", width: "100%" }}>
      {/* Header & Diagnosis Summary */}
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: "10px" }}>
        <div style={{ display: "flex", flexDirection: "column", gap: "4px", minWidth: 0 }}>
          <strong style={{ fontSize: "17px", color: colors.text, lineHeight: 1.3 }}>
            {plan.headlineEs}
          </strong>
          <span style={{ fontSize: "13px", color: colors.muted }}>{modeSubtitle}</span>
        </div>
        <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
          {plan.storesConsultedEs.map((store) => (
            <AppetiteBadge key={store} tone="brand">
              {store}
            </AppetiteBadge>
          ))}
        </div>
      </div>

      {/* Detected Profile / Visual Tags */}
      <div
        className="ap-glass-inset"
        style={{
          ...insetFallback,
          padding: "12px 14px",
          borderRadius: "16px",
          display: "flex",
          flexDirection: "column",
          gap: "8px"
        }}
      >
        <p style={{ margin: 0, fontSize: "14px", color: colors.text, lineHeight: 1.5 }}>
          {stripSimpleBold(plan.visualOrProfileDiagnosisEs)}
        </p>
        {plan.detectedTagsEs.length > 0 && (
          <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
            {plan.detectedTagsEs.map((tag) => (
              <AppetiteBadge key={tag} tone="neutral">
                {tag}
              </AppetiteBadge>
            ))}
          </div>
        )}
      </div>

      {/* Secret Santa / Gift Curated Combos (100% strictly <= Budget) */}
      {plan.mode === "SECRET_SANTA_GIFT" && plan.giftCombos && plan.giftCombos.length > 0 && (
        <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
          <strong style={{ fontSize: "15px", color: colors.text }}>
            3 opciones listas dentro de tu presupuesto
          </strong>
          <div
            style={{
              display: "grid",
              gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))",
              gap: "10px"
            }}
          >
            {plan.giftCombos.map((combo, idx) => {
              const isChosen = activeComboId === combo.comboId;
              return (
                <div
                  key={combo.comboId}
                  data-testid={`lifestyle-gift-combo-${idx}`}
                  className="ap-glass-inset"
                  style={{
                    ...insetFallback,
                    padding: "14px",
                    borderRadius: "18px",
                    border: isChosen
                      ? `2px solid ${colors.accent}`
                      : `${colors.borderWidth} solid ${colors.border}`,
                    display: "flex",
                    flexDirection: "column",
                    justifyContent: "space-between",
                    gap: "10px",
                    minWidth: 0
                  }}
                >
                  <div style={{ display: "flex", flexDirection: "column", gap: "6px" }}>
                    <span style={{ fontSize: "12px", fontWeight: 700, color: colors.accent }}>
                      {combo.optionLabelEs}
                    </span>
                    <strong style={{ fontSize: "14px", color: colors.text, lineHeight: 1.35, overflowWrap: "anywhere" }}>
                      {combo.titleEs}
                    </strong>
                    <span style={{ fontSize: "12px", color: colors.muted, lineHeight: 1.45 }}>
                      {combo.whyItFitsEs}
                    </span>
                    <ul style={{ margin: "4px 0 0", paddingLeft: "16px", fontSize: "12px", color: colors.text, display: "flex", flexDirection: "column", gap: "4px" }}>
                      {combo.items.map((it, itemIdx) => (
                        <li key={it.offerId}>
                          <span>
                            {it.titleEs} ({it.merchantDisplayName} · {formatMoneyMinor(it.priceMinor)})
                          </span>{" "}
                          <a
                            data-testid={`lifestyle-combo-${idx}-item-permalink-${itemIdx}`}
                            href={resolveLifestylePermalink(it)}
                            target="_blank"
                            rel="noopener noreferrer"
                            style={{
                              color: colors.accent,
                              fontWeight: 700,
                              textDecoration: "underline",
                              whiteSpace: "nowrap"
                            }}
                          >
                            Ver en {it.merchantDisplayName} ↗
                          </a>
                        </li>
                      ))}
                    </ul>
                  </div>

                  <div style={{ display: "flex", flexDirection: "column", gap: "8px", paddingTop: "8px", borderTop: `1px solid ${colors.border}` }}>
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline", gap: "6px", flexWrap: "wrap" }}>
                      <strong style={{ fontSize: "17px", color: colors.text }}>
                        {formatMoneyMinor(combo.totalPriceMinor)}
                      </strong>
                      <span
                        style={{
                          fontSize: "12px",
                          fontWeight: 700,
                          padding: "3px 8px",
                          borderRadius: "999px",
                          backgroundColor: colors.okBg,
                          color: colors.okText
                        }}
                      >
                        Te sobran {formatMoneyMinor(combo.remainingBudgetMinor)}
                      </span>
                    </div>
                    <button
                      type="button"
                      data-testid={`lifestyle-select-combo-${idx}`}
                      onClick={() => selectCombo(combo)}
                      className={isChosen ? undefined : "ap-glass-pill"}
                      style={{
                        ...(isChosen
                          ? {
                              backgroundColor: colors.accent,
                              color: colors.accentText,
                              border: `1px solid ${colors.accent}`
                            }
                          : { ...pillFallback, color: colors.text }),
                        minHeight: "40px",
                        padding: "8px 12px",
                        borderRadius: "999px",
                        fontSize: "13px",
                        fontWeight: 700,
                        cursor: "pointer",
                        width: "100%"
                      }}
                    >
                      {isChosen ? "Opción elegida" : "Elegir esta opción"}
                    </button>
                    {onVoteTarget && (() => {
                      const vKey = `combo:${combo.comboId}`;
                      const vBucket = sharedRoomVotes.find((v) => v.targetKey === vKey);
                      return (
                        <button
                          type="button"
                          data-testid={`shared-vote-combo-${idx}`}
                          className="ap-glass-pill"
                          onClick={() => onVoteTarget(vKey, combo.titleEs)}
                          style={{
                            ...pillFallback,
                            minHeight: "36px",
                            padding: "6px 10px",
                            borderRadius: "999px",
                            color: colors.accent,
                            fontSize: "12px",
                            fontWeight: 700,
                            cursor: "pointer",
                            width: "100%"
                          }}
                        >
                          {vBucket && vBucket.count > 0
                            ? `Votar en sala (${vBucket.count}: ${vBucket.voterInitials.join(", ")})`
                            : "Votar por esta opción en sala"}
                        </button>
                      );
                    })()}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Interactive Selectable Product Recommendations */}
      <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "6px" }}>
          <strong style={{ fontSize: "15px", color: colors.text }}>
            {plan.mode === "SECRET_SANTA_GIFT"
              ? "Arma o ajusta tu selección producto por producto"
              : "Marca los productos que te gusten para armar tu lista"}
          </strong>
          <span style={{ fontSize: "12px", color: colors.muted }}>
            Toca el recuadro para incluir o quitar
          </span>
        </div>

        <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
          {plan.recommendations.map((item, idx) => {
            const checked = Boolean(selectedMap[item.offerId]);
            const qty = qtyMap[item.offerId] ?? 1;
            const lineSubtotal = item.priceMinor * qty;
            return (
              <div
                key={item.offerId}
                className="ap-glass-inset"
                style={{
                  ...insetFallback,
                  padding: "13px 14px",
                  borderRadius: "16px",
                  border: checked ? `2px solid ${colors.accent}` : `${colors.borderWidth} solid ${colors.border}`,
                  display: "flex",
                  flexDirection: "column",
                  gap: "8px"
                }}
              >
                <div style={{ display: "flex", alignItems: "flex-start", gap: "12px", justifyContent: "space-between", flexWrap: "wrap" }}>
                  <div style={{ display: "flex", alignItems: "flex-start", gap: "10px", flex: "1 1 240px", minWidth: 0 }}>
                    <button
                      type="button"
                      role="checkbox"
                      aria-checked={checked}
                      aria-label={`Seleccionar ${item.titleEs}`}
                      data-testid={`lifestyle-item-check-${idx}`}
                      onClick={() => toggleItem(item.offerId)}
                      style={{
                        width: "28px",
                        height: "28px",
                        minWidth: "28px",
                        borderRadius: "8px",
                        border: `2px solid ${checked ? colors.accent : colors.border}`,
                        backgroundColor: checked ? colors.accent : "transparent",
                        color: checked ? colors.accentText : colors.text,
                        display: "inline-flex",
                        alignItems: "center",
                        justifyContent: "center",
                        cursor: "pointer",
                        marginTop: "2px"
                      }}
                    >
                      {checked && <AppetiteIcon name="check" size={16} color={colors.accentText} />}
                    </button>

                    <div style={{ display: "flex", flexDirection: "column", gap: "4px", minWidth: 0 }}>
                      <div style={{ display: "flex", alignItems: "center", gap: "6px", flexWrap: "wrap" }}>
                        <AppetiteBadge tone="brand">{item.merchantDisplayName}</AppetiteBadge>
                        <span style={{ fontSize: "12px", fontWeight: 600, color: colors.muted }}>
                          {item.attributesBadgeEs}
                          {item.normalizedUnitLabelEs ? ` · ${item.normalizedUnitLabelEs}` : ""}
                        </span>
                      </div>
                      <strong
                        style={{
                          fontSize: "15px",
                          color: colors.text,
                          lineHeight: 1.35,
                          textDecoration: checked ? "none" : "line-through",
                          overflowWrap: "anywhere"
                        }}
                      >
                        {item.titleEs}
                      </strong>
                      <span style={{ fontSize: "13px", color: colors.muted, lineHeight: 1.45 }}>
                        {item.matchReasonEs}
                      </span>
                      <div style={{ display: "flex", alignItems: "center", gap: "10px", flexWrap: "wrap", marginTop: "2px" }}>
                        <span style={{ fontSize: "12px", color: colors.muted }}>
                          {friendlySourceLabel(item.dataSourceBadgeEs)}
                        </span>
                        {item.installmentsNoteEs && (
                          <span style={{ fontSize: "12px", fontWeight: 700, color: colors.accent }}>
                            {item.installmentsNoteEs}
                          </span>
                        )}
                        <a
                          data-testid={`lifestyle-item-permalink-${idx}`}
                          href={resolveLifestylePermalink(item)}
                          target="_blank"
                          rel="noopener noreferrer"
                          style={{
                            fontSize: "12px",
                            fontWeight: 700,
                            color: colors.accent,
                            textDecoration: "underline",
                            whiteSpace: "nowrap"
                          }}
                        >
                          Ver en {item.merchantDisplayName} ↗
                        </a>
                        <button
                          type="button"
                          data-testid={`lifestyle-item-detail-btn-${idx}`}
                          aria-expanded={expandedOfferId === item.offerId}
                          onClick={() => {
                            triggerAppetiteHaptic("selection");
                            setExpandedOfferId((cur) => (cur === item.offerId ? null : item.offerId));
                          }}
                          style={{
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
                          {expandedOfferId === item.offerId
                            ? "Ocultar ficha"
                            : `Ver ficha · ${item.merchantDisplayName}`}
                        </button>
                      </div>
                    </div>
                  </div>

                  {/* Quantity Stepper & Price */}
                  <div style={{ display: "flex", flexDirection: "column", alignItems: isMobile ? "flex-start" : "flex-end", gap: "6px" }}>
                    <strong style={{ fontSize: "17px", color: colors.text }}>
                      {formatMoneyMinor(lineSubtotal)}
                    </strong>
                    <div style={{ display: "inline-flex", alignItems: "center", gap: "6px" }}>
                      <button
                        type="button"
                        aria-label={`Restar cantidad de ${item.titleEs}`}
                        data-testid={`lifestyle-item-minus-${idx}`}
                        className="ap-glass-pill"
                        onClick={() => stepQty(item.offerId, -1)}
                        style={{
                          ...pillFallback,
                          width: "34px",
                          height: "34px",
                          borderRadius: "999px",
                          color: colors.text,
                          fontSize: "16px",
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        −
                      </button>
                      <span style={{ minWidth: "24px", textAlign: "center", fontSize: "14px", fontWeight: 700, color: colors.text }}>
                        {qty}
                      </span>
                      <button
                        type="button"
                        aria-label={`Sumar cantidad de ${item.titleEs}`}
                        data-testid={`lifestyle-item-plus-${idx}`}
                        className="ap-glass-pill"
                        onClick={() => stepQty(item.offerId, 1)}
                        style={{
                          ...pillFallback,
                          width: "34px",
                          height: "34px",
                          borderRadius: "999px",
                          color: colors.text,
                          fontSize: "16px",
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        +
                      </button>
                    </div>
                  </div>
                </div>

                {/* Interactive In-App Product Detail & Webview-Safe Store Action Sheet */}
                {expandedOfferId === item.offerId && (
                  <div
                    data-testid={`lifestyle-item-detail-sheet-${idx}`}
                    style={{
                      marginTop: "4px",
                      padding: "12px",
                      borderRadius: "14px",
                      border: `1px solid ${colors.border}`,
                      backgroundColor: colors.solidMoneyBg,
                      display: "flex",
                      flexDirection: "column",
                      gap: "10px"
                    }}
                  >
                    <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "repeat(3, minmax(0, 1fr))", gap: "8px", fontSize: "12px" }}>
                      <div>
                        <span style={{ color: colors.muted, display: "block" }}>Precio en {item.merchantDisplayName}</span>
                        <strong style={{ fontSize: "14px", color: colors.text }}>{formatMoneyMinor(item.priceMinor)}</strong>
                      </div>
                      <div>
                        <span style={{ color: colors.muted, display: "block" }}>Envío estimado ({plan.city})</span>
                        <strong style={{ fontSize: "14px", color: colors.text }}>{formatMoneyMinor(item.deliveryFeeMinor)}</strong>
                      </div>
                      <div>
                        <span style={{ color: colors.muted, display: "block" }}>Total puesto en casa</span>
                        <strong style={{ fontSize: "14px", color: colors.accent }}>{formatMoneyMinor(item.totalDeliveredMinor)}</strong>
                      </div>
                    </div>

                    <div style={{ fontSize: "12px", color: colors.muted, wordBreak: "break-all" }}>
                      <strong>Enlace verificado en tienda:</strong>{" "}
                      <a
                        href={resolveLifestylePermalink(item)}
                        target="_blank"
                        rel="noopener noreferrer"
                        style={{ color: colors.accent, textDecoration: "underline", fontWeight: 600 }}
                      >
                        {resolveLifestylePermalink(item)}
                      </a>
                    </div>

                    <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                      <button
                        type="button"
                        data-testid={`lifestyle-item-copy-link-${idx}`}
                        className="ap-glass-pill"
                        onClick={() => handleCopyOfferLink(item)}
                        style={{
                          ...pillFallback,
                          minHeight: "36px",
                          padding: "6px 12px",
                          borderRadius: "999px",
                          color: colors.text,
                          fontSize: "12px",
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        {copiedOfferId === item.offerId ? "✓ Producto y link copiados" : "Copiar producto y link"}
                      </button>

                      {onRunFollowUpPrompt && (
                        <button
                          type="button"
                          data-testid={`lifestyle-item-similar-chat-${idx}`}
                          className="ap-glass-pill"
                          onClick={() =>
                            onRunFollowUpPrompt(
                              `Muéstrame más opciones parecidas a ${item.titleEs} en ${item.merchantDisplayName} o tiendas similares con tope de ${Math.ceil(item.priceMinor / 100)} bolivianos`,
                              `Ver similares a ${item.titleEs}`
                            )
                          }
                          style={{
                            ...pillFallback,
                            minHeight: "36px",
                            padding: "6px 12px",
                            borderRadius: "999px",
                            color: colors.accent,
                            fontSize: "12px",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          Buscar similares en el chat
                        </button>
                      )}

                      <a
                        data-testid={`lifestyle-item-open-store-${idx}`}
                        href={resolveLifestylePermalink(item)}
                        target="_blank"
                        rel="noopener noreferrer"
                        onClick={() => handleCopyOfferLink(item)}
                        style={{
                          minHeight: "36px",
                          padding: "6px 14px",
                          borderRadius: "999px",
                          border: "none",
                          backgroundColor: colors.accent,
                          color: colors.accentText,
                          fontSize: "12px",
                          fontWeight: 700,
                          textDecoration: "none",
                          display: "inline-flex",
                          alignItems: "center",
                          cursor: "pointer"
                        }}
                      >
                        Abrir en {item.merchantDisplayName} ↗
                      </a>
                    </div>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>

      {/* Live Selection Summary & Confirm CTA */}
      <div
        className="ap-glass-inset"
        style={{
          ...insetFallback,
          padding: "14px 16px",
          borderRadius: "18px",
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          flexWrap: "wrap",
          gap: "12px"
        }}
      >
        <div style={{ display: "flex", flexDirection: "column", gap: "3px" }}>
          <span style={{ fontSize: "13px", color: colors.muted }}>
            Tu selección actual ({selectedItems.length} {selectedItems.length === 1 ? "producto" : "productos"})
          </span>
          <div style={{ display: "flex", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
            <strong data-testid="lifestyle-live-selected-total" style={{ fontSize: "20px", color: colors.text }}>
              {formatMoneyMinor(liveSelectedTotalMinor)}
            </strong>
            {remainingAfterSelection !== null && (
              <span
                style={{
                  fontSize: "12px",
                  fontWeight: 700,
                  padding: "3px 10px",
                  borderRadius: "999px",
                  backgroundColor: remainingAfterSelection >= 0 ? colors.okBg : colors.warnBg,
                  color: remainingAfterSelection >= 0 ? colors.okText : colors.warnText
                }}
              >
                {remainingAfterSelection >= 0
                  ? `Dentro de tu presupuesto · Te sobran ${formatMoneyMinor(remainingAfterSelection)}`
                  : `Supera tu tope por ${formatMoneyMinor(Math.abs(remainingAfterSelection))}`}
              </span>
            )}
          </div>
        </div>

        <button
          type="button"
          data-testid="lifestyle-confirm-selection-btn"
          disabled={selectedItems.length === 0}
          onClick={() => {
            triggerAppetiteHaptic("impactLight");
            setShowDefinitive(true);
            setShowWhatsappSheet(false);
            window.setTimeout(() => {
              definitiveRef.current?.scrollIntoView({ behavior: "smooth", block: "nearest" });
            }, 60);
          }}
          style={{
            minHeight: "44px",
            padding: "10px 20px",
            borderRadius: "999px",
            border: "none",
            backgroundColor: colors.accent,
            color: colors.accentText,
            fontSize: "14px",
            fontWeight: 700,
            cursor: selectedItems.length === 0 ? "not-allowed" : "pointer"
          }}
        >
          {showDefinitive ? "✓ Selección confirmada (ver abajo)" : "Confirmar mi selección"}
        </button>
      </div>

      {/* Definitive Selection Card (Webview-Safe Copy + WhatsApp Sheet + Vaquita) */}
      {showDefinitive && selectedItems.length > 0 && (
        <div
          ref={definitiveRef}
          data-testid="agent-definitive-list-card"
          className="ap-glass-inset"
          style={{
            ...insetFallback,
            padding: "16px",
            borderRadius: "20px",
            border: `2px solid ${colors.accent}`,
            display: "flex",
            flexDirection: "column",
            gap: "12px"
          }}
        >
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
            <strong style={{ fontSize: "16px", color: colors.text }}>
              ✓ Mi Lista Definitiva ({selectedItems.length} {selectedItems.length === 1 ? "producto" : "productos"})
            </strong>
            <strong style={{ fontSize: "18px", color: colors.accent }}>
              {formatMoneyMinor(liveSelectedTotalMinor)}
            </strong>
          </div>

          <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
            {selectedByStore.map((group) => (
              <div key={group.merchantDisplayName} style={{ display: "flex", flexDirection: "column", gap: "4px" }}>
                <span style={{ fontSize: "13px", fontWeight: 700, color: colors.text }}>
                  {group.merchantDisplayName} · {formatMoneyMinor(group.subtotalMinor)}
                </span>
                <ul style={{ margin: 0, paddingLeft: "18px", fontSize: "13px", color: colors.text, display: "flex", flexDirection: "column", gap: "4px" }}>
                  {group.rows.map((r) => (
                    <li key={r.item.offerId}>
                      <span>
                        {r.qty}x {r.item.titleEs} — {formatMoneyMinor(r.subtotalMinor)}
                      </span>{" "}
                      <a
                        data-testid={`lifestyle-definitive-permalink-${r.item.offerId}`}
                        href={resolveLifestylePermalink(r.item)}
                        target="_blank"
                        rel="noopener noreferrer"
                        style={{
                          fontSize: "12px",
                          fontWeight: 700,
                          color: colors.accent,
                          textDecoration: "underline",
                          whiteSpace: "nowrap"
                        }}
                      >
                        Ver en {r.item.merchantDisplayName} ↗
                      </a>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
            {onPayWithZensy && liveSelectedTotalMinor > 0 && (
              <button
                type="button"
                data-testid="lifestyle-pay-with-zensy-btn"
                onClick={() => {
                  const firstStore = selectedByStore[0];
                  const firstMerchantId = firstStore?.rows[0]?.item.merchantId ?? "casaideas";
                  onPayWithZensy({
                    originCardKind: "LIFESTYLE_CONCIERGE",
                    titleEs: plan.headlineEs.slice(0, 120),
                    merchantId: firstMerchantId,
                    merchantDisplayName: firstStore?.merchantDisplayName ?? "Casaideas",
                    amountBobMinor: liveSelectedTotalMinor,
                    itemsSummaryEs: buildPlainListText().slice(0, 320)
                  });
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
                Pagar con Zensy ({formatMoneyMinor(liveSelectedTotalMinor)})
              </button>
            )}
            <button
              type="button"
              data-testid="agent-copy-definitive-list-btn"
              className="ap-glass-pill"
              onClick={handleCopy}
              style={{
                ...pillFallback,
                minHeight: "42px",
                padding: "8px 16px",
                borderRadius: "999px",
                color: colors.text,
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              {copiedNotice ? "✓ Lista copiada" : "Copiar lista"}
            </button>
            <a
              data-testid="agent-whatsapp-definitive-list-btn"
              href={whatsappHref}
              target="_blank"
              rel="noopener noreferrer"
              onClick={(e) => {
                e.preventDefault();
                handleShareWhatsapp();
              }}
              style={{
                minHeight: "42px",
                padding: "8px 16px",
                borderRadius: "999px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontSize: "13px",
                fontWeight: 700,
                textDecoration: "none",
                cursor: "pointer",
                display: "inline-flex",
                alignItems: "center",
                gap: "6px"
              }}
            >
              Enviar a mi WhatsApp
            </a>
            {onRunFollowUpPrompt && (
              <button
                type="button"
                data-testid="lifestyle-split-vaquita-btn"
                className="ap-glass-pill"
                onClick={() =>
                  onRunFollowUpPrompt(
                    `Divide ${formatMoneyMinor(liveSelectedTotalMinor)} entre 4 personas en vaquita`,
                    `Dividir ${formatMoneyMinor(liveSelectedTotalMinor)} en vaquita`
                  )
                }
                style={{
                  ...pillFallback,
                  minHeight: "42px",
                  padding: "8px 16px",
                  borderRadius: "999px",
                  color: colors.accent,
                  fontSize: "13px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Dividir en Vaquita
              </button>
            )}
          </div>

          {showWhatsappSheet && (
            <div
              data-testid="lifestyle-whatsapp-preview-sheet"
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
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
                <strong style={{ fontSize: "13px", color: colors.okText }}>
                  ✓ Mensaje copiado listo para pegar en WhatsApp
                </strong>
                <a
                  href={whatsappHref}
                  target="_blank"
                  rel="noopener noreferrer"
                  style={{
                    fontSize: "12px",
                    fontWeight: 700,
                    color: colors.accent,
                    textDecoration: "underline"
                  }}
                >
                  Abrir WhatsApp Web ↗
                </a>
              </div>
              <pre
                style={{
                  margin: 0,
                  whiteSpace: "pre-wrap",
                  fontFamily: "inherit",
                  fontSize: "12px",
                  lineHeight: 1.45,
                  color: colors.text
                }}
              >
                {buildPlainListText()}
              </pre>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
