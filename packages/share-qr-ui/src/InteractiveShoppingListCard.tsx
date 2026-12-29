import React, { useEffect, useMemo, useRef, useState } from "react";
import type { HipervaleLineUi } from "./HipervaleWowModal";
import type { ZensyCheckoutOrderIntent } from "./BoliviaHostShellAdapter";
import { formatMoneyMinor } from "./types";
import { AppetiteBadge, AppetiteIcon, triggerAppetiteHaptic, useAppetiteTheme } from "./appetite";

export interface BasketOfferCellUi {
  merchantId: string;
  merchantDisplayName: string;
  sku: string;
  matchedTitle: string;
  unitPriceMinor: number;
  lineSubtotalMinor: number;
  pricePublicOnWeb: boolean;
  volumeConfirmedOnWeb?: boolean;
  normalizedUnitLabelEs?: string;
  officialProductUrl?: string;
  cartPermalinkUrl?: string | null;
  whatsappOrderUrl?: string | null;
  aisleLabelEs?: string;
}

export interface BasketLineUi {
  lineId: string;
  requestedQuery: string;
  quantity: number;
  bestMerchantId?: string | null;
  crossVerticalSavingEs?: string;
  sizeMismatchWarningEs?: string;
  unpricedInOnlineStores?: boolean;
  fallbackChannelAdviceEs?: string;
  offersByMerchant: BasketOfferCellUi[];
}

export interface BasketPlanUi {
  planId: string;
  recommendedStrategy: string;
  headlineSummaryEs: string;
  activePerks?: string[];
  budgetAdjustmentNotesEs?: string[];
  unpricedItemNamesEs?: string[];
  parsedIntent: { detectedVerticalRoute: string; confirmationNoticeEs?: string; plannerEngineUsed?: string };
  bestSingleStore?: {
    merchantId: string;
    merchantDisplayName: string;
    totalDeliveredMinor: number;
    bankClubDiscountMinor?: number;
    effectiveTotalAfterPerksMinor?: number;
    appliedPerkBadgeEs?: string;
    realNetCostMinor: number;
    estimatedUsdFormatted: string;
    readyCartActionLabelEs: string;
    readyCartUrl: string;
    assignedLines: Array<{
      sku: string;
      matchedTitle: string;
      unitPriceMinor: number;
      lineSubtotalMinor: number;
      aisleLabelEs: string;
      pricePublicOnWeb: boolean;
    }>;
  } | null;
  smartSplit: {
    recommended: boolean;
    reasonEs: string;
    combinedTotalDeliveredMinor: number;
    combinedBankClubDiscountMinor?: number;
    combinedEffectiveTotalMinor?: number;
    combinedRealNetCostMinor: number;
    combinedUsdFormatted: string;
    stores: Array<{
      merchantId: string;
      merchantDisplayName: string;
      vertical: string;
      merchandiseSubtotalMinor: number;
      effectiveTotalAfterPerksMinor?: number;
      bankClubDiscountMinor?: number;
      appliedPerkBadgeEs?: string;
      readyCartActionLabelEs: string;
      readyCartUrl: string;
      assignedLines: Array<{
        sku: string;
        matchedTitle: string;
        unitPriceMinor: number;
        lineSubtotalMinor: number;
        aisleLabelEs: string;
        pricePublicOnWeb: boolean;
      }>;
    }>;
  };
  storeSummaries: Array<{
    merchantId: string;
    merchantDisplayName?: string;
    assignedLines: Array<{
      sku: string;
      matchedTitle: string;
      unitPriceMinor: number;
      lineSubtotalMinor: number;
      aisleLabelEs: string;
      pricePublicOnWeb: boolean;
    }>;
  }>;
  lines: BasketLineUi[];
}

export interface ChecklistColors {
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

interface LineSelectionState {
  checked: boolean;
  qty: number;
  manualMerchantId: string | null;
}

interface StoreStanding {
  merchantId: string;
  merchantDisplayName: string;
  vertical: "SUPERMERCADO" | "FARMACIA";
  coveredCount: number;
  totalPricedCount: number;
  isComplete: boolean;
  missingNames: string[];
  merchSubtotalMinor: number;
  deliveryFeeMinor: number;
  discountMinor: number;
  discountLabelEs: string;
  effectiveTotalMinor: number;
  items: Array<{
    line: BasketLineUi;
    qty: number;
    offer: BasketOfferCellUi;
    subtotalMinor: number;
  }>;
}

const PERK_RULES: Array<{
  code: string;
  labelEs: string;
  merchants: string[];
  pct: number;
  capMinor: number;
}> = [
  { code: "BMSC_SUPER_10", labelEs: "Banco Mercantil -10%", merchants: ["hipermaxi", "fidalga"], pct: 10, capMinor: 4_000 },
  { code: "BNB_SUPER_12", labelEs: "Banco Nacional -12%", merchants: ["icnorte", "amarket", "fidalga"], pct: 12, capMinor: 4_500 },
  { code: "BCP_QR_8", labelEs: "BCP QR -8%", merchants: ["farmacorp", "fidalga"], pct: 8, capMinor: 3_000 },
  { code: "CLUB_HIPERMAXI_5", labelEs: "Club Hipermaxi -5%", merchants: ["hipermaxi"], pct: 5, capMinor: 2_500 },
  { code: "FARMACLUB_10", labelEs: "Farmaclub -10%", merchants: ["farmacorp", "chavez"], pct: 10, capMinor: 3_000 }
];

function cityDeliveryMinor(merchantId: string, city: string): number {
  const troncal = city === "SCZ" || city === "LPZ" || city === "CBBA";
  switch (merchantId) {
    case "hipermaxi":
      return troncal ? 1_400 : 1_900;
    case "fidalga":
      return city === "SCZ" || city === "LPZ" ? 1_500 : 2_000;
    case "icnorte":
      return city === "SCZ" || city === "CBBA" ? 1_500 : 2_200;
    case "amarket":
      return troncal ? 1_200 : 1_800;
    case "pedidosya_market":
      return troncal ? 1_650 : 2_200;
    case "farmacorp":
    case "chavez":
      return troncal ? 1_200 : 1_600;
    default:
      return 1_500;
  }
}

function computePerkDiscount(merchantId: string, merchSubtotalMinor: number, activePerks: string[]): { discountMinor: number; labelEs: string } {
  if (merchSubtotalMinor <= 0 || activePerks.length === 0) return { discountMinor: 0, labelEs: "" };
  let best = 0;
  let label = "";
  for (const code of activePerks) {
    const rule = PERK_RULES.find((r) => r.code === code.toUpperCase());
    if (!rule || !rule.merchants.includes(merchantId)) continue;
    const raw = Math.min(rule.capMinor, merchSubtotalMinor, Math.round((merchSubtotalMinor * rule.pct) / 100));
    if (raw > best) {
      best = raw;
      label = rule.labelEs;
    }
  }
  return { discountMinor: best, labelEs: label };
}

function merchantShortName(id: string, fallback?: string): string {
  switch (id) {
    case "hipermaxi":
      return "Hipermaxi";
    case "fidalga":
      return "Fidalga";
    case "icnorte":
      return "IC Norte";
    case "amarket":
      return "Amarket";
    case "pedidosya_market":
      return "PedidosYa Market";
    case "farmacorp":
      return "Farmacorp";
    case "chavez":
      return "Farmacias Chávez";
    default:
      return fallback || id;
  }
}

function cleanPermalinkQuery(raw: string): string {
  const cleaned = raw
    .replace(/\([^)]*\)/g, " ")
    .replace(/\//g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 60);
  return cleaned || "producto";
}

function safeHttpsPermalink(raw: string | null | undefined): string | null {
  if (!raw) return null;
  try {
    const u = new URL(raw.trim());
    return u.protocol === "https:" ? u.toString() : null;
  } catch {
    return null;
  }
}

function resolveOfferPermalink(offer: BasketOfferCellUi, fallbackQuery: string, city: string): string {
  const direct = safeHttpsPermalink(offer.officialProductUrl);
  if (direct) {
    try {
      const u = new URL(direct);
      if ((u.pathname && u.pathname !== "/") || u.search.length > 1) {
        return direct;
      }
    } catch {
      // fall through to canonical store permalink
    }
  }
  const qEnc = encodeURIComponent(cleanPermalinkQuery(offer.matchedTitle || fallbackQuery));
  switch (offer.merchantId) {
    case "hipermaxi":
      if (city === "LPZ") return `https://www.hipermaxi.com/la-paz/hipermaxi-calacoto/busqueda?q=${qEnc}`;
      if (city === "CBBA") return `https://www.hipermaxi.com/cochabamba/hipermaxi-juan-de-la-rosa/busqueda?q=${qEnc}`;
      return `https://www.hipermaxi.com/santa-cruz/hipermaxi-roca-y-coronado/busqueda?q=${qEnc}`;
    case "fidalga":
      return `https://www.fidalga.com/search?q=${qEnc}`;
    case "amarket":
      return `https://amarket.com.bo/search?q=${qEnc}`;
    case "icnorte":
      return `https://www.icnorte.com/catalogsearch/result/?q=${qEnc}`;
    case "pedidosya_market":
      return "https://www.pedidosya.com.bo/cadenas/pedidosya-market";
    case "farmacorp":
      return `https://farmacorp.com/search?q=${qEnc}`;
    case "chavez":
      return `https://www.farmaciaschavez.com.bo/search?name=${qEnc}`;
    default:
      return direct ?? "https://www.hipermaxi.com";
  }
}

function getValidOffersForLine(line: BasketLineUi): BasketOfferCellUi[] {
  const publicOffers = line.offersByMerchant.filter((c) => c.pricePublicOnWeb && c.unitPriceMinor > 0);
  const hasConfirmed = publicOffers.some((c) => c.volumeConfirmedOnWeb !== false);
  return hasConfirmed ? publicOffers.filter((c) => c.volumeConfirmedOnWeb !== false) : publicOffers;
}

export const InteractiveShoppingListCard: React.FC<{
  readonly basketPlan: BasketPlanUi;
  readonly city: string;
  readonly activePerks: string[];
  readonly isMobile: boolean;
  readonly isGlass: boolean;
  readonly colors: ChecklistColors;
  readonly busy: boolean;
  readonly embeddedInMealPlan?: boolean;
  readonly onOpenHipervale: (
    lines: HipervaleLineUi[],
    tab?: "optimize" | "issue" | "series",
    faceBob?: number,
    basketTotalMinor?: number
  ) => void;
  readonly onOpenPharmacySearch: (q: string) => void;
  readonly onRequestVaquita: (totalMinor: number) => void;
  readonly onPayWithZensy?: (order: ZensyCheckoutOrderIntent) => void;
}> = ({
  basketPlan,
  city,
  activePerks,
  isMobile,
  isGlass,
  colors,
  busy,
  embeddedInMealPlan = false,
  onOpenHipervale,
  onOpenPharmacySearch,
  onRequestVaquita,
  onPayWithZensy
}) => {
  const { theme } = useAppetiteTheme();
  const isDark = theme === "dark";

  const [selections, setSelections] = useState<Record<string, LineSelectionState>>(() => {
    const init: Record<string, LineSelectionState> = {};
    for (const ln of basketPlan.lines) {
      init[ln.lineId] = {
        checked: true,
        qty: Math.max(1, ln.quantity || 1),
        manualMerchantId: null
      };
    }
    return init;
  });

  useEffect(() => {
    setSelections((prev) => {
      const next: Record<string, LineSelectionState> = {};
      for (const ln of basketPlan.lines) {
        next[ln.lineId] = prev[ln.lineId] ?? {
          checked: true,
          qty: Math.max(1, ln.quantity || 1),
          manualMerchantId: null
        };
      }
      return next;
    });
  }, [basketPlan.planId, basketPlan.lines]);

  const [purchaseMode, setPurchaseMode] = useState<"AUTO" | "SINGLE" | "SPLIT">("AUTO");
  const [showDefinitive, setShowDefinitive] = useState(false);
  const [copiedBanner, setCopiedBanner] = useState(false);
  const [showWhatsappSheet, setShowWhatsappSheet] = useState(false);
  const [showStorePickerForLine, setShowStorePickerForLine] = useState<Record<string, boolean>>({});
  const [mealListExpanded, setMealListExpanded] = useState(!embeddedInMealPlan);
  const definitiveRef = useRef<HTMLDivElement | null>(null);

  const mergedPerks = useMemo(
    () => Array.from(new Set([...(basketPlan.activePerks ?? []), ...activePerks])),
    [basketPlan.activePerks, activePerks]
  );

  const computed = useMemo(() => {
    const checkedPriced: Array<{ line: BasketLineUi; sel: LineSelectionState; validOffers: BasketOfferCellUi[] }> = [];
    const checkedUnpriced: Array<{ line: BasketLineUi; sel: LineSelectionState }> = [];

    for (const ln of basketPlan.lines) {
      const sel = selections[ln.lineId] ?? { checked: true, qty: Math.max(1, ln.quantity || 1), manualMerchantId: null };
      if (!sel.checked) continue;
      const valid = getValidOffersForLine(ln);
      if (ln.unpricedInOnlineStores || valid.length === 0) {
        checkedUnpriced.push({ line: ln, sel });
      } else {
        checkedPriced.push({ line: ln, sel, validOffers: valid });
      }
    }

    const merchantIds = new Set<string>();
    for (const item of checkedPriced) {
      for (const off of item.validOffers) merchantIds.add(off.merchantId);
    }

    const standings: StoreStanding[] = [];
    for (const mId of merchantIds) {
      const items: StoreStanding["items"] = [];
      const missingNames: string[] = [];
      let merchSubtotalMinor = 0;
      let displayName = merchantShortName(mId);

      for (const entry of checkedPriced) {
        const off = entry.validOffers.find((o) => o.merchantId === mId);
        if (!off) {
          missingNames.push(entry.line.requestedQuery);
          continue;
        }
        displayName = off.merchantDisplayName || displayName;
        const sub = off.unitPriceMinor * entry.sel.qty;
        merchSubtotalMinor += sub;
        items.push({ line: entry.line, qty: entry.sel.qty, offer: off, subtotalMinor: sub });
      }
      if (items.length === 0) continue;

      const deliveryFeeMinor = cityDeliveryMinor(mId, city);
      const { discountMinor, labelEs } = computePerkDiscount(mId, merchSubtotalMinor, mergedPerks);
      const effectiveTotalMinor = Math.max(0, merchSubtotalMinor + deliveryFeeMinor - discountMinor);
      const isComplete = items.length === checkedPriced.length && checkedPriced.length > 0;
      standings.push({
        merchantId: mId,
        merchantDisplayName: displayName,
        vertical: mId === "farmacorp" || mId === "chavez" ? "FARMACIA" : "SUPERMERCADO",
        coveredCount: items.length,
        totalPricedCount: checkedPriced.length,
        isComplete,
        missingNames,
        merchSubtotalMinor,
        deliveryFeeMinor,
        discountMinor,
        discountLabelEs: labelEs,
        effectiveTotalMinor,
        items
      });
    }

    // Complete stores ALWAYS rank ahead of incomplete stores!
    standings.sort((a, b) => {
      if (a.isComplete !== b.isComplete) return a.isComplete ? -1 : 1;
      if (a.isComplete && b.isComplete) return a.effectiveTotalMinor - b.effectiveTotalMinor;
      if (a.coveredCount !== b.coveredCount) return b.coveredCount - a.coveredCount;
      return a.effectiveTotalMinor - b.effectiveTotalMinor;
    });

    const bestSingleComplete = standings.find((s) => s.isComplete) ?? null;

    // Build optimal multi-store split (respecting any manual per-item store picks!)
    const splitBuckets = new Map<
      string,
      {
        merchantId: string;
        merchantDisplayName: string;
        vertical: "SUPERMERCADO" | "FARMACIA";
        items: StoreStanding["items"];
      }
    >();

    for (const entry of checkedPriced) {
      const manual = entry.sel.manualMerchantId
        ? entry.validOffers.find((o) => o.merchantId === entry.sel.manualMerchantId)
        : null;
      const cheapest = [...entry.validOffers].sort((a, b) => a.unitPriceMinor - b.unitPriceMinor)[0];
      const chosen = manual ?? cheapest;
      if (!chosen) continue;
      const bucket = splitBuckets.get(chosen.merchantId) ?? {
        merchantId: chosen.merchantId,
        merchantDisplayName: chosen.merchantDisplayName || merchantShortName(chosen.merchantId),
        vertical: chosen.merchantId === "farmacorp" || chosen.merchantId === "chavez" ? "FARMACIA" : "SUPERMERCADO",
        items: []
      };
      bucket.items.push({
        line: entry.line,
        qty: entry.sel.qty,
        offer: chosen,
        subtotalMinor: chosen.unitPriceMinor * entry.sel.qty
      });
      splitBuckets.set(chosen.merchantId, bucket);
    }

    const splitStores: StoreStanding[] = Array.from(splitBuckets.values()).map((b) => {
      const merchSubtotalMinor = b.items.reduce((acc, it) => acc + it.subtotalMinor, 0);
      const deliveryFeeMinor = cityDeliveryMinor(b.merchantId, city);
      const { discountMinor, labelEs } = computePerkDiscount(b.merchantId, merchSubtotalMinor, mergedPerks);
      return {
        merchantId: b.merchantId,
        merchantDisplayName: b.merchantDisplayName,
        vertical: b.vertical,
        coveredCount: b.items.length,
        totalPricedCount: checkedPriced.length,
        isComplete: b.items.length === checkedPriced.length,
        missingNames: [],
        merchSubtotalMinor,
        deliveryFeeMinor,
        discountMinor,
        discountLabelEs: labelEs,
        effectiveTotalMinor: Math.max(0, merchSubtotalMinor + deliveryFeeMinor - discountMinor),
        items: b.items
      };
    });
    const splitCombinedTotal = splitStores.reduce((acc, s) => acc + s.effectiveTotalMinor, 0);
    const hasManualOverride = checkedPriced.some((c) => c.sel.manualMerchantId !== null);

    const splitNetSaving =
      bestSingleComplete !== null ? bestSingleComplete.effectiveTotalMinor - splitCombinedTotal : 0;
    const autoUseSplit =
      hasManualOverride ||
      bestSingleComplete === null ||
      (splitStores.length > 1 && splitNetSaving >= 1_500);

    const effectiveMode: "SINGLE" | "SPLIT" =
      purchaseMode === "SINGLE" && bestSingleComplete
        ? "SINGLE"
        : purchaseMode === "SPLIT"
          ? "SPLIT"
          : autoUseSplit
            ? "SPLIT"
            : "SINGLE";

    const chosenStores: StoreStanding[] =
      effectiveMode === "SINGLE" && bestSingleComplete ? [bestSingleComplete] : splitStores;

    const finalTotalMinor = chosenStores.reduce((acc, s) => acc + s.effectiveTotalMinor, 0);
    const totalDiscountMinor = chosenStores.reduce((acc, s) => acc + s.discountMinor, 0);
    const siat13Minor = Math.round((finalTotalMinor * 13) / 100);

    return {
      checkedPriced,
      checkedUnpriced,
      standings,
      bestSingleComplete,
      splitStores,
      splitCombinedTotal,
      splitNetSaving,
      effectiveMode,
      chosenStores,
      finalTotalMinor,
      totalDiscountMinor,
      siat13Minor,
      totalCheckedCount: checkedPriced.length + checkedUnpriced.length
    };
  }, [basketPlan.lines, city, mergedPerks, purchaseMode, selections]);

  const toggleLine = (lineId: string) => {
    triggerAppetiteHaptic("selection");
    setSelections((prev) => {
      const cur = prev[lineId];
      if (!cur) return prev;
      return { ...prev, [lineId]: { ...cur, checked: !cur.checked } };
    });
  };

  const adjustQty = (lineId: string, delta: number) => {
    triggerAppetiteHaptic("selection");
    setSelections((prev) => {
      const cur = prev[lineId];
      if (!cur) return prev;
      const nextQty = Math.min(24, Math.max(1, cur.qty + delta));
      return { ...prev, [lineId]: { ...cur, qty: nextQty, checked: true } };
    });
  };

  const pickStoreForLine = (lineId: string, merchantId: string | null) => {
    triggerAppetiteHaptic("selection");
    setSelections((prev) => {
      const cur = prev[lineId];
      if (!cur) return prev;
      return { ...prev, [lineId]: { ...cur, manualMerchantId: merchantId, checked: true } };
    });
  };

  const setAllChecked = (checked: boolean) => {
    triggerAppetiteHaptic("selection");
    setSelections((prev) => {
      const next: Record<string, LineSelectionState> = {};
      for (const ln of basketPlan.lines) {
        const cur = prev[ln.lineId] ?? { checked: true, qty: Math.max(1, ln.quantity || 1), manualMerchantId: null };
        next[ln.lineId] = { ...cur, checked };
      }
      return next;
    });
  };

  const buildDefinitivePlainText = (): string => {
    const out: string[] = [];
    out.push(`Mi Lista Definitiva (${computed.totalCheckedCount} productos)`);
    for (const store of computed.chosenStores) {
      out.push("");
      out.push(`• ${store.merchantDisplayName} — Total ${formatMoneyMinor(store.effectiveTotalMinor)} (envío ${formatMoneyMinor(store.deliveryFeeMinor)}):`);
      for (const it of store.items) {
        out.push(`  - ${it.qty} x ${it.offer.matchedTitle} (${formatMoneyMinor(it.subtotalMinor)})`);
      }
    }
    if (computed.checkedUnpriced.length > 0) {
      out.push("");
      out.push("• Para comprar en feria o tienda de barrio:");
      for (const it of computed.checkedUnpriced) {
        out.push(`  - ${it.sel.qty} x ${it.line.requestedQuery}`);
      }
    }
    out.push("");
    out.push(`Total estimado en tiendas: ${formatMoneyMinor(computed.finalTotalMinor)}`);
    return out.join("\n");
  };

  const handleCopyDefinitive = () => {
    const txt = buildDefinitivePlainText();
    if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(txt).catch(() => {});
    }
    setCopiedBanner(true);
    window.setTimeout(() => setCopiedBanner(false), 2600);
  };

  const handleShareWhatsapp = () => {
    triggerAppetiteHaptic("impactLight");
    const txt = buildDefinitivePlainText();
    if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(txt).catch(() => {});
    }
    setCopiedBanner(true);
    setShowWhatsappSheet(true);
    if (typeof navigator !== "undefined" && typeof navigator.share === "function") {
      void navigator.share({ title: "Mi Lista Definitiva Zensy", text: txt }).catch(() => {});
    }
  };

  const handleOpenHipervaleSelected = () => {
    const hmxStore =
      computed.chosenStores.find((s) => s.merchantId === "hipermaxi") ??
      computed.standings.find((s) => s.merchantId === "hipermaxi");
    const hLines: HipervaleLineUi[] = (hmxStore?.items ?? []).map((it) => ({
      sku: it.offer.sku,
      title: it.offer.matchedTitle,
      quantity: it.qty,
      unitPriceMinor: it.offer.unitPriceMinor,
      lineSubtotalMinor: it.subtotalMinor,
      aisleLabelEs: it.offer.aisleLabelEs || "Pasillo Hipermaxi"
    }));
    const sub = hLines.reduce((acc, l) => acc + l.lineSubtotalMinor, 0);
    const face = Math.max(300, Math.round(sub / 5_000) * 50 || 350);
    onOpenHipervale(hLines, "optimize", face, sub);
  };

  const insetStyle: React.CSSProperties = isGlass
    ? {}
    : {
        backgroundColor: colors.subtleBg,
        border: `${colors.borderWidth} solid ${colors.border}`
      };

  const pillSurfaceStyle: React.CSSProperties = isGlass
    ? {}
    : {
        backgroundColor: colors.panel,
        border: `${colors.borderWidth} solid ${colors.border}`
      };

  const whatsappShareHref = `https://wa.me/?text=${encodeURIComponent(buildDefinitivePlainText())}`;
  const pharmacyStore = computed.chosenStores.find((s) => s.vertical === "FARMACIA");

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: "12px", width: "100%" }}>
      {/* Collapsible header only when embedded inside Meal Plan; always open on BASKET_PLAN */}
      {embeddedInMealPlan ? (
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
          <strong style={{ fontSize: "15px", color: colors.text }}>
            Lista de ingredientes ({computed.totalCheckedCount} de {basketPlan.lines.length} marcados)
          </strong>
          <button
            type="button"
            data-testid="agent-meal-toggle-detail-btn"
            className="ap-glass-pill"
            onClick={() => setMealListExpanded((v) => !v)}
            style={{
              ...pillSurfaceStyle,
              minHeight: "40px",
              padding: "6px 14px",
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
            <AppetiteIcon name={mealListExpanded ? "chevron-up" : "chevron-down"} size={15} color={colors.text} />
            <span>{mealListExpanded ? "Ocultar lista" : "Ver ingredientes y enlaces"}</span>
          </button>
        </div>
      ) : (
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
          <div>
            <strong style={{ fontSize: "16px", color: colors.text, display: "block" }}>
              Marca lo que sí vas a comprar
            </strong>
            <span style={{ fontSize: "13px", color: colors.muted }}>
              Quita lo que ya tienes en casa o cambia las cantidades; el total se recalcula solo.
            </span>
          </div>
          {basketPlan.lines.length > 1 && (
            <div style={{ display: "flex", gap: "6px" }}>
              <button
                type="button"
                className="ap-glass-pill"
                onClick={() => setAllChecked(true)}
                style={{
                  ...pillSurfaceStyle,
                  minHeight: "36px",
                  padding: "4px 12px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Marcar todo
              </button>
              <button
                type="button"
                className="ap-glass-pill"
                onClick={() => setAllChecked(false)}
                style={{
                  ...pillSurfaceStyle,
                  minHeight: "36px",
                  padding: "4px 12px",
                  borderRadius: "999px",
                  color: colors.muted,
                  fontSize: "12px",
                  fontWeight: 600,
                  cursor: "pointer"
                }}
              >
                Limpiar
              </button>
            </div>
          )}
        </div>
      )}

      {mealListExpanded && (
        <>
          {/* 1. Interactive Checklist Rows */}
          <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
            {basketPlan.lines.map((ln, idx) => {
              const sel = selections[ln.lineId] ?? {
                checked: true,
                qty: Math.max(1, ln.quantity || 1),
                manualMerchantId: null
              };
              const validOffers = getValidOffersForLine(ln);
              const isUnpriced = ln.unpricedInOnlineStores || validOffers.length === 0;
              const preferredStoreId =
                sel.manualMerchantId ??
                (computed.effectiveMode === "SINGLE" && computed.bestSingleComplete
                  ? computed.bestSingleComplete.merchantId
                  : validOffers.slice().sort((a, b) => a.unitPriceMinor - b.unitPriceMinor)[0]?.merchantId ?? null);
              const activeOffer = validOffers.find((o) => o.merchantId === preferredStoreId) ?? validOffers[0] ?? null;
              const lineTotalMinor = activeOffer ? activeOffer.unitPriceMinor * sel.qty : 0;
              const showPicker = !!showStorePickerForLine[ln.lineId];

              return (
                <div
                  key={ln.lineId}
                  className="ap-glass-inset"
                  style={{
                    ...insetStyle,
                    padding: isMobile ? "12px" : "12px 14px",
                    borderRadius: "16px",
                    display: "flex",
                    flexDirection: "column",
                    gap: "8px"
                  }}
                >
                  <div
                    style={{
                      display: "flex",
                      alignItems: "center",
                      justifyContent: "space-between",
                      gap: "10px",
                      flexWrap: "wrap"
                    }}
                  >
                    <label
                      style={{
                        display: "flex",
                        alignItems: "center",
                        gap: "12px",
                        flex: "1 1 200px",
                        minWidth: 0,
                        cursor: "pointer",
                        minHeight: "44px"
                      }}
                    >
                      <input
                        type="checkbox"
                        data-testid={`agent-line-check-${idx}`}
                        checked={sel.checked}
                        onChange={() => toggleLine(ln.lineId)}
                        aria-label={`Incluir ${ln.requestedQuery} en mi lista definitiva`}
                        style={{
                          width: "22px",
                          height: "22px",
                          flexShrink: 0,
                          accentColor: colors.accent,
                          cursor: "pointer"
                        }}
                      />
                      <span style={{ display: "flex", flexDirection: "column", gap: "2px", minWidth: 0 }}>
                        <span
                          style={{
                            fontSize: "15px",
                            fontWeight: 700,
                            color: colors.text,
                            textDecoration: sel.checked ? "none" : "line-through",
                            overflowWrap: "anywhere"
                          }}
                        >
                          {ln.requestedQuery}
                        </span>
                        {isUnpriced ? (
                          <span style={{ fontSize: "13px", color: colors.warnText, fontWeight: 600 }}>
                            Sin precio en supermercados web · Mejor comprarlo en feria o tienda
                          </span>
                        ) : activeOffer ? (
                          <span style={{ fontSize: "13px", color: colors.muted, overflowWrap: "anywhere" }}>
                            {merchantShortName(activeOffer.merchantId, activeOffer.merchantDisplayName)}
                            {activeOffer.matchedTitle &&
                            activeOffer.matchedTitle.toLowerCase() !== ln.requestedQuery.toLowerCase()
                              ? ` · ${activeOffer.matchedTitle}`
                              : ""}
                            {" · "}
                            {formatMoneyMinor(activeOffer.unitPriceMinor)} c/u
                            {activeOffer.normalizedUnitLabelEs ? ` (${activeOffer.normalizedUnitLabelEs})` : ""}
                          </span>
                        ) : null}
                        {!isUnpriced && ln.sizeMismatchWarningEs && sel.checked && (
                          <span style={{ fontSize: "11px", color: colors.warnText, fontWeight: 600, overflowWrap: "anywhere" }}>
                            {ln.sizeMismatchWarningEs}
                          </span>
                        )}
                      </span>
                    </label>

                    {/* Quantity stepper + line subtotal */}
                    <div style={{ display: "flex", alignItems: "center", gap: "8px", flexShrink: 0 }}>
                      <div
                        style={{
                          display: "inline-flex",
                          alignItems: "center",
                          gap: "4px",
                          padding: "2px",
                          borderRadius: "999px",
                          border: `1px solid ${colors.border}`,
                          backgroundColor: isGlass
                            ? isDark
                              ? "rgba(255,255,255,0.06)"
                              : "rgba(255,255,255,0.68)"
                            : colors.panel
                        }}
                      >
                        <button
                          type="button"
                          data-testid={`agent-line-minus-${idx}`}
                          aria-label={`Reducir cantidad de ${ln.requestedQuery}`}
                          onClick={() => adjustQty(ln.lineId, -1)}
                          disabled={sel.qty <= 1}
                          style={{
                            minWidth: "34px",
                            minHeight: "34px",
                            borderRadius: "999px",
                            border: "none",
                            backgroundColor: "transparent",
                            color: colors.text,
                            fontWeight: 800,
                            fontSize: "16px",
                            cursor: sel.qty <= 1 ? "not-allowed" : "pointer",
                            opacity: sel.qty <= 1 ? 0.4 : 1
                          }}
                        >
                          −
                        </button>
                        <span
                          data-testid={`agent-line-qty-${idx}`}
                          style={{ minWidth: "24px", textAlign: "center", fontSize: "14px", fontWeight: 800, color: colors.text }}
                        >
                          {sel.qty}
                        </span>
                        <button
                          type="button"
                          data-testid={`agent-line-plus-${idx}`}
                          aria-label={`Aumentar cantidad de ${ln.requestedQuery}`}
                          onClick={() => adjustQty(ln.lineId, 1)}
                          style={{
                            minWidth: "34px",
                            minHeight: "34px",
                            borderRadius: "999px",
                            border: "none",
                            backgroundColor: "transparent",
                            color: colors.text,
                            fontWeight: 800,
                            fontSize: "16px",
                            cursor: "pointer"
                          }}
                        >
                          +
                        </button>
                      </div>

                      <div style={{ minWidth: "82px", textAlign: "right" }}>
                        <strong style={{ fontSize: "15px", color: colors.text }}>
                          {isUnpriced ? "Feria" : formatMoneyMinor(lineTotalMinor)}
                        </strong>
                      </div>
                    </div>
                  </div>

                  {/* Permalink to inspect product + compare / override store for this line (kept outside <label> for WCAG 2.2 AA) */}
                  {!isUnpriced && activeOffer && (
                    <div style={{ display: "flex", flexDirection: "column", gap: "6px", paddingLeft: isMobile ? "0" : "34px" }}>
                      <div style={{ display: "flex", flexWrap: "wrap", alignItems: "center", gap: "12px" }}>
                        <a
                          data-testid={`agent-line-permalink-${idx}`}
                          href={resolveOfferPermalink(activeOffer, ln.requestedQuery, city)}
                          target="_blank"
                          rel="noopener noreferrer"
                          title={`Revisar ${activeOffer.matchedTitle || ln.requestedQuery} en ${merchantShortName(activeOffer.merchantId, activeOffer.merchantDisplayName)}`}
                          style={{
                            display: "inline-flex",
                            alignItems: "center",
                            gap: "5px",
                            minHeight: "28px",
                            padding: "2px 0",
                            color: colors.accent,
                            fontSize: "12.5px",
                            fontWeight: 700,
                            textDecoration: "underline",
                            textUnderlineOffset: "2px"
                          }}
                        >
                          <AppetiteIcon name="external-link" size={13} color={colors.accent} />
                          <span>Ver en {merchantShortName(activeOffer.merchantId, activeOffer.merchantDisplayName)}</span>
                        </a>

                        {ln.offersByMerchant.length > 1 && sel.checked && (
                          <button
                            type="button"
                            onClick={() => setShowStorePickerForLine((p) => ({ ...p, [ln.lineId]: !p[ln.lineId] }))}
                            style={{
                              background: "none",
                              border: "none",
                              padding: "2px 0",
                              color: colors.accent,
                              fontSize: "13px",
                              fontWeight: 700,
                              cursor: "pointer"
                            }}
                          >
                            {showPicker
                              ? "Ocultar precios en otras tiendas"
                              : `Ver y cambiar tienda (${ln.offersByMerchant.length} opciones)`}
                          </button>
                        )}
                      </div>

                      {showPicker && ln.offersByMerchant.length > 1 && sel.checked && (
                        <>
                          <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                            {ln.offersByMerchant.map((c) => {
                              const isSelected = activeOffer?.merchantId === c.merchantId;
                              const disabled = !c.pricePublicOnWeb || c.unitPriceMinor <= 0;
                              const sub = c.unitPriceMinor * sel.qty;
                              return (
                                <button
                                  key={`${ln.lineId}-${c.merchantId}`}
                                  type="button"
                                  disabled={disabled}
                                  onClick={() => pickStoreForLine(ln.lineId, c.merchantId)}
                                  style={{
                                    minHeight: "36px",
                                    padding: "5px 11px",
                                    borderRadius: "999px",
                                    border: `1px solid ${isSelected ? colors.accent : colors.border}`,
                                    backgroundColor: isSelected
                                      ? colors.accent
                                      : isGlass
                                        ? isDark
                                          ? "rgba(255,255,255,0.06)"
                                          : "rgba(255,255,255,0.72)"
                                        : colors.panel,
                                    color: isSelected ? colors.accentText : colors.text,
                                    fontSize: "12px",
                                    fontWeight: 700,
                                    cursor: disabled ? "not-allowed" : "pointer",
                                    opacity: disabled ? 0.65 : 1
                                  }}
                                >
                                  {merchantShortName(c.merchantId, c.merchantDisplayName)}:{" "}
                                  {disabled
                                    ? "Sin precio web (WhatsApp)"
                                    : c.volumeConfirmedOnWeb === false
                                      ? `${formatMoneyMinor(sub)} (tamaño sin confirmar)`
                                      : c.normalizedUnitLabelEs
                                        ? `${formatMoneyMinor(sub)} (${c.normalizedUnitLabelEs})`
                                        : formatMoneyMinor(sub)}
                                </button>
                              );
                            })}
                            {sel.manualMerchantId && (
                              <button
                                type="button"
                                onClick={() => pickStoreForLine(ln.lineId, null)}
                                style={{
                                  minHeight: "36px",
                                  padding: "5px 10px",
                                  borderRadius: "999px",
                                  border: `1px solid ${colors.border}`,
                                  backgroundColor: "transparent",
                                  color: colors.muted,
                                  fontSize: "12px",
                                  fontWeight: 600,
                                  cursor: "pointer"
                                }}
                              >
                                Volver a automático
                              </button>
                            )}
                          </div>

                          <div
                            data-testid={`agent-line-all-permalinks-${idx}`}
                            style={{
                              display: "flex",
                              flexWrap: "wrap",
                              alignItems: "center",
                              gap: "8px 12px",
                              fontSize: "12px",
                              color: colors.muted
                            }}
                          >
                            <span style={{ fontWeight: 600 }}>Revisar producto en:</span>
                            {ln.offersByMerchant.map((c) => {
                              const storeName = merchantShortName(c.merchantId, c.merchantDisplayName);
                              const href =
                                !c.pricePublicOnWeb && c.whatsappOrderUrl
                                  ? safeHttpsPermalink(c.whatsappOrderUrl) ?? resolveOfferPermalink(c, ln.requestedQuery, city)
                                  : resolveOfferPermalink(c, ln.requestedQuery, city);
                              return (
                                <a
                                  key={`plink-${ln.lineId}-${c.merchantId}`}
                                  href={href}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  title={`Abrir ${c.matchedTitle || ln.requestedQuery} en ${storeName}`}
                                  style={{
                                    color: colors.accent,
                                    fontWeight: 700,
                                    textDecoration: "underline",
                                    textUnderlineOffset: "2px"
                                  }}
                                >
                                  {storeName} ↗
                                </a>
                              );
                            })}
                          </div>
                        </>
                      )}
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          {/* 2. Honest Head-to-Head Comparison Across Selected Products (Complete Stores ALWAYS Ranked First!) */}
          {computed.standings.length > 0 && (
            <div
              data-testid="agent-fair-store-comparison"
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
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                <strong style={{ fontSize: "15px", color: colors.text }}>
                  ¿Dónde sale más barato comprar estos {computed.checkedPriced.length} productos?
                </strong>
                {computed.bestSingleComplete && computed.splitStores.length > 1 && (
                  <div style={{ display: "flex", gap: "6px", flexWrap: "wrap" }}>
                    <button
                      type="button"
                      onClick={() => setPurchaseMode("SINGLE")}
                      style={{
                        minHeight: "36px",
                        padding: "4px 12px",
                        borderRadius: "999px",
                        border: `1px solid ${computed.effectiveMode === "SINGLE" ? colors.accent : colors.border}`,
                        backgroundColor: computed.effectiveMode === "SINGLE" ? colors.accent : "transparent",
                        color: computed.effectiveMode === "SINGLE" ? colors.accentText : colors.text,
                        fontSize: "12px",
                        fontWeight: 700,
                        cursor: "pointer"
                      }}
                    >
                      1 sola tienda
                    </button>
                    <button
                      type="button"
                      onClick={() => setPurchaseMode("SPLIT")}
                      style={{
                        minHeight: "36px",
                        padding: "4px 12px",
                        borderRadius: "999px",
                        border: `1px solid ${computed.effectiveMode === "SPLIT" ? colors.accent : colors.border}`,
                        backgroundColor: computed.effectiveMode === "SPLIT" ? colors.accent : "transparent",
                        color: computed.effectiveMode === "SPLIT" ? colors.accentText : colors.text,
                        fontSize: "12px",
                        fontWeight: 700,
                        cursor: "pointer"
                      }}
                    >
                      Dividir ({computed.splitStores.length} tiendas)
                    </button>
                  </div>
                )}
              </div>

              <div style={{ display: "flex", flexDirection: "column", gap: "6px" }}>
                {computed.standings.map((st, idx) => {
                  const isCheapestComplete = st.isComplete && idx === 0;
                  const diffFromBest =
                    st.isComplete && computed.bestSingleComplete
                      ? st.effectiveTotalMinor - computed.bestSingleComplete.effectiveTotalMinor
                      : 0;
                  return (
                    <div
                      key={st.merchantId}
                      style={{
                        display: "flex",
                        justifyContent: "space-between",
                        alignItems: "center",
                        flexWrap: "wrap",
                        gap: "8px",
                        padding: "10px 12px",
                        borderRadius: "12px",
                        border: `1px solid ${isCheapestComplete ? colors.accent : colors.border}`,
                        backgroundColor: isGlass
                          ? isDark
                            ? "rgba(255,255,255,0.04)"
                            : "rgba(255,255,255,0.62)"
                          : colors.panel
                      }}
                    >
                      <div style={{ display: "flex", flexDirection: "column", gap: "3px", minWidth: 0 }}>
                        <div style={{ display: "flex", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
                          <strong style={{ fontSize: "14px", color: colors.text }}>
                            {merchantShortName(st.merchantId, st.merchantDisplayName)}
                          </strong>
                          {isCheapestComplete ? (
                            <AppetiteBadge tone="success">
                              Más barato · Lista completa ({st.coveredCount} de {st.totalPricedCount})
                            </AppetiteBadge>
                          ) : st.isComplete ? (
                            <AppetiteBadge tone="neutral">
                              Lista completa ({st.coveredCount} de {st.totalPricedCount})
                            </AppetiteBadge>
                          ) : (
                            <AppetiteBadge tone="warning">
                              Lista incompleta ({st.coveredCount} de {st.totalPricedCount})
                            </AppetiteBadge>
                          )}
                        </div>
                        {!st.isComplete && st.missingNames.length > 0 && (
                          <span style={{ fontSize: "12px", color: colors.muted }}>
                            Le falta: {st.missingNames.slice(0, 3).join(", ")}
                            {st.missingNames.length > 3 ? ` y ${st.missingNames.length - 3} más` : ""}
                          </span>
                        )}
                        {st.discountMinor > 0 && (
                          <span style={{ fontSize: "12px", color: colors.okText, fontWeight: 700 }}>
                            Incluye descuento {st.discountLabelEs} (-{formatMoneyMinor(st.discountMinor)})
                          </span>
                        )}
                      </div>

                      <div style={{ textAlign: "right" }}>
                        <strong style={{ fontSize: "15px", color: colors.text, display: "block" }}>
                          {formatMoneyMinor(st.effectiveTotalMinor)}
                        </strong>
                        <span style={{ fontSize: "12px", color: colors.muted }}>
                          {st.isComplete
                            ? diffFromBest > 0
                              ? `+${formatMoneyMinor(diffFromBest)} vs el más barato`
                              : `Envío ${formatMoneyMinor(st.deliveryFeeMinor)} incluido`
                            : `Solo ${st.coveredCount} productos`}
                        </span>
                      </div>
                    </div>
                  );
                })}
              </div>

              {(() => {
                const pyaStanding = computed.standings.find((s) => s.merchantId === "pedidosya_market");
                const traditionalSuperStandings = computed.standings
                  .filter(
                    (s) =>
                      s.vertical === "SUPERMERCADO" &&
                      s.merchantId !== "pedidosya_market" &&
                      s.coveredCount >= (pyaStanding?.coveredCount ?? 1)
                  )
                  .sort((a, b) => a.effectiveTotalMinor - b.effectiveTotalMinor);
                const cheapestTrad = traditionalSuperStandings[0];
                if (!pyaStanding || !cheapestTrad || pyaStanding.effectiveTotalMinor <= cheapestTrad.effectiveTotalMinor) {
                  return null;
                }
                const extraMinor = pyaStanding.effectiveTotalMinor - cheapestTrad.effectiveTotalMinor;
                const isSmallUrgentBasket = computed.checkedPriced.length <= 3;
                const tradName = merchantShortName(cheapestTrad.merchantId, cheapestTrad.merchantDisplayName);
                return (
                  <div
                    data-testid="agent-pya-market-convenience-note"
                    style={{
                      padding: "10px 12px",
                      borderRadius: "12px",
                      border: `1px solid ${colors.border}`,
                      backgroundColor: isGlass
                        ? isDark
                          ? "rgba(255,255,255,0.06)"
                          : "rgba(255,255,255,0.75)"
                        : colors.subtleBg,
                      fontSize: "13px",
                      color: colors.text,
                      lineHeight: 1.45
                    }}
                  >
                    <strong>PedidosYa Market (20–35 min) vs. {tradName}:</strong>{" "}
                    {isSmallUrgentBasket
                      ? `Entrega rápida por +${formatMoneyMinor(extraMinor)} frente a ${tradName} — conviene solo si necesitas estos ${computed.checkedPriced.length} productos con urgencia hoy.`
                      : `En esta lista de ${computed.checkedPriced.length} productos, ${tradName} te ahorra ${formatMoneyMinor(extraMinor)} frente a PedidosYa Market (Express 20–35 min). Recomendamos ${tradName} para compra planificada.`}
                  </div>
                );
              })()}

              {computed.checkedUnpriced.length > 0 && (
                <div
                  style={{
                    padding: "10px 12px",
                    borderRadius: "12px",
                    border: `1px solid ${colors.border}`,
                    fontSize: "13px",
                    color: colors.text
                  }}
                >
                  <strong>Aparte (sin precio en súper web):</strong>{" "}
                  {computed.checkedUnpriced.map((u) => `${u.sel.qty}× ${u.line.requestedQuery}`).join(", ")}. Lo incluimos
                  en tu lista definitiva como recordatorio para feria o tienda de barrio.
                </div>
              )}
            </div>
          )}

          {/* 3. Live Definitive Total + Primary & Secondary Actions */}
          <div
            style={{
              display: "flex",
              flexDirection: "column",
              gap: "10px",
              paddingTop: "4px"
            }}
          >
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline", flexWrap: "wrap", gap: "8px" }}>
              <div>
                <span style={{ fontSize: "13px", color: colors.muted, display: "block" }}>
                  Total estimado ({computed.totalCheckedCount} productos seleccionados
                  {computed.effectiveMode === "SPLIT" && computed.chosenStores.length > 1
                    ? ` en ${computed.chosenStores.map((s) => merchantShortName(s.merchantId, s.merchantDisplayName)).join(" + ")}`
                    : computed.chosenStores[0]
                      ? ` en ${merchantShortName(computed.chosenStores[0].merchantId, computed.chosenStores[0].merchantDisplayName)}`
                      : ""}
                  )
                </span>
                <strong data-testid="agent-live-selected-total" style={{ fontSize: "20px", color: colors.text }}>
                  {formatMoneyMinor(computed.finalTotalMinor)}
                </strong>
              </div>
              {computed.siat13Minor > 0 && (
                <span style={{ fontSize: "12px", color: colors.muted }}>
                  Crédito fiscal aprox. (13%): {formatMoneyMinor(computed.siat13Minor)}
                </span>
              )}
            </div>

            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
              <button
                type="button"
                data-testid="agent-confirm-definitive-list-btn"
                disabled={computed.totalCheckedCount === 0}
                onClick={() => {
                  triggerAppetiteHaptic("impactLight");
                  setShowDefinitive((v) => {
                    const next = !v;
                    if (next) {
                      setShowWhatsappSheet(false);
                      window.setTimeout(() => {
                        definitiveRef.current?.scrollIntoView({ behavior: "smooth", block: "nearest" });
                      }, 60);
                    }
                    return next;
                  });
                }}
                style={{
                  minHeight: "44px",
                  padding: "8px 18px",
                  borderRadius: "999px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "14px",
                  fontWeight: 700,
                  cursor: computed.totalCheckedCount === 0 ? "not-allowed" : "pointer",
                  opacity: computed.totalCheckedCount === 0 ? 0.5 : 1,
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "8px"
                }}
              >
                <AppetiteIcon name="check" size={16} color={colors.accentText} />
                <span>
                  {showDefinitive
                    ? "Ocultar Lista Definitiva"
                    : `Ver mi Lista Definitiva (${computed.totalCheckedCount})`}
                </span>
              </button>

              {!embeddedInMealPlan && (
                <>
                  <button
                    type="button"
                    data-testid="agent-card-hipervale-btn"
                    className="ap-glass-pill"
                    onClick={handleOpenHipervaleSelected}
                    style={{
                      ...pillSurfaceStyle,
                      minHeight: "44px",
                      padding: "8px 14px",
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
                    <span>Pagar con Vale Hipermaxi</span>
                  </button>

                  <button
                    type="button"
                    data-testid="agent-card-vaquita-btn"
                    className="ap-glass-pill"
                    disabled={busy}
                    onClick={() => onRequestVaquita(computed.finalTotalMinor)}
                    style={{
                      ...pillSurfaceStyle,
                      minHeight: "44px",
                      padding: "8px 14px",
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
                    <span>Dividir entre varios</span>
                  </button>

                  {pharmacyStore && (
                    <button
                      type="button"
                      className="ap-glass-pill"
                      onClick={() => onOpenPharmacySearch(pharmacyStore.items[0]?.line.requestedQuery ?? "Bloqueador solar")}
                      style={{
                        ...pillSurfaceStyle,
                        minHeight: "44px",
                        padding: "8px 14px",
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
                      <span>QR {merchantShortName(pharmacyStore.merchantId, pharmacyStore.merchantDisplayName)}</span>
                    </button>
                  )}
                </>
              )}
            </div>
          </div>

          {/* 4. Confirmed "Mi Lista Definitiva de Compras" Ready-to-Shop Panel */}
          {showDefinitive && computed.totalCheckedCount > 0 && (
            <div
              ref={definitiveRef}
              data-testid="agent-definitive-list-card"
              className="ap-glass-inset"
              style={{
                ...insetStyle,
                padding: "16px",
                borderRadius: "18px",
                border: `2px solid ${colors.accent}`,
                display: "flex",
                flexDirection: "column",
                gap: "12px"
              }}
            >
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
                <strong style={{ fontSize: "16px", color: colors.text }}>
                  Mi Lista Definitiva ({computed.totalCheckedCount} productos)
                </strong>
                <strong style={{ fontSize: "16px", color: colors.accent }}>
                  Total: {formatMoneyMinor(computed.finalTotalMinor)}
                </strong>
              </div>

              {computed.chosenStores.map((st) => (
                <div key={st.merchantId} style={{ display: "flex", flexDirection: "column", gap: "6px" }}>
                  <div style={{ display: "flex", justifyContent: "space-between", fontSize: "14px", fontWeight: 800, color: colors.text }}>
                    <span>{merchantShortName(st.merchantId, st.merchantDisplayName)}</span>
                    <span>
                      {formatMoneyMinor(st.effectiveTotalMinor)} (envío {formatMoneyMinor(st.deliveryFeeMinor)})
                    </span>
                  </div>
                  <ul style={{ margin: 0, paddingLeft: "20px", display: "flex", flexDirection: "column", gap: "4px", fontSize: "14px", color: colors.text }}>
                    {st.items.map((it) => (
                      <li key={it.line.lineId} style={{ overflowWrap: "anywhere" }}>
                        <strong>{it.qty} ×</strong> {it.offer.matchedTitle} — {formatMoneyMinor(it.subtotalMinor)}{" "}
                        <a
                          data-testid={`definitive-item-permalink-${it.line.lineId}`}
                          href={resolveOfferPermalink(it.offer, it.line.requestedQuery, city)}
                          target="_blank"
                          rel="noopener noreferrer"
                          style={{
                            color: colors.accent,
                            fontSize: "12.5px",
                            fontWeight: 700,
                            textDecoration: "underline",
                            textUnderlineOffset: "2px",
                            marginLeft: "4px"
                          }}
                        >
                          Ver producto ↗
                        </a>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}

              {computed.checkedUnpriced.length > 0 && (
                <div style={{ display: "flex", flexDirection: "column", gap: "4px" }}>
                  <strong style={{ fontSize: "14px", color: colors.text }}>En feria o tienda de barrio:</strong>
                  <ul style={{ margin: 0, paddingLeft: "20px", fontSize: "14px", color: colors.text }}>
                    {computed.checkedUnpriced.map((u) => (
                      <li key={u.line.lineId}>
                        <strong>{u.sel.qty} ×</strong> {u.line.requestedQuery}
                      </li>
                    ))}
                  </ul>
                </div>
              )}

              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", paddingTop: "4px" }}>
                {onPayWithZensy && computed.finalTotalMinor > 0 && (
                  <button
                    type="button"
                    data-testid="definitive-pay-with-zensy-btn"
                    onClick={() => {
                      const primaryStore = computed.chosenStores[0];
                      onPayWithZensy({
                        originCardKind: embeddedInMealPlan ? "MEAL_BUDGET_PLAN" : "BASKET_PLAN",
                        titleEs: `Mi Lista Definitiva (${computed.totalCheckedCount} productos)`,
                        merchantId: primaryStore?.merchantId ?? "hipermaxi",
                        merchantDisplayName: primaryStore?.merchantDisplayName ?? "Hipermaxi",
                        amountBobMinor: computed.finalTotalMinor,
                        itemsSummaryEs: buildDefinitivePlainText().slice(0, 320)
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
                      cursor: "pointer",
                      display: "inline-flex",
                      alignItems: "center",
                      gap: "6px"
                    }}
                  >
                    <AppetiteIcon name="shield-check" size={15} color={colors.accentText} />
                    <span>Pagar con Zensy ({formatMoneyMinor(computed.finalTotalMinor)})</span>
                  </button>
                )}
                <button
                  type="button"
                  data-testid="agent-copy-definitive-list-btn"
                  className={onPayWithZensy ? "ap-glass-pill" : undefined}
                  onClick={handleCopyDefinitive}
                  style={{
                    ...(onPayWithZensy
                      ? { ...pillSurfaceStyle, color: colors.text }
                      : { border: "none", backgroundColor: colors.accent, color: colors.accentText }),
                    minHeight: "42px",
                    padding: "8px 16px",
                    borderRadius: "999px",
                    fontSize: "13px",
                    fontWeight: 700,
                    cursor: "pointer",
                    display: "inline-flex",
                    alignItems: "center",
                    gap: "6px"
                  }}
                >
                  <AppetiteIcon name="copy" size={15} color={onPayWithZensy ? colors.accent : colors.accentText} />
                  <span>{copiedBanner ? "Lista copiada" : "Copiar lista"}</span>
                </button>
                <a
                  data-testid="agent-whatsapp-definitive-list-btn"
                  href={whatsappShareHref}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={(e) => {
                    e.preventDefault();
                    handleShareWhatsapp();
                  }}
                  className="ap-glass-pill"
                  style={{
                    ...pillSurfaceStyle,
                    minHeight: "42px",
                    padding: "8px 16px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "13px",
                    fontWeight: 700,
                    textDecoration: "none",
                    cursor: "pointer",
                    display: "inline-flex",
                    alignItems: "center",
                    gap: "6px"
                  }}
                >
                  <AppetiteIcon name="share-2" size={15} color={colors.accent} />
                  <span>Enviar a mi WhatsApp</span>
                </a>
              </div>

              {showWhatsappSheet && (
                <div
                  data-testid="basket-whatsapp-preview-sheet"
                  style={{
                    padding: "12px",
                    borderRadius: "14px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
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
                      href={whatsappShareHref}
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
                    {buildDefinitivePlainText()}
                  </pre>
                </div>
              )}
            </div>
          )}
        </>
      )}
    </div>
  );
};
