import React from "react";
import { AppetiteIcon } from "./AppetiteIcon";

const SERIES_VARS = [
  "var(--ap-chart-series-1, #C80053)",
  "var(--ap-chart-series-2, #0D9488)",
  "var(--ap-chart-series-3, #2563EB)",
  "var(--ap-chart-series-4, #D97706)",
  "var(--ap-chart-series-5, #7C3AED)",
  "var(--ap-chart-series-6, #475569)"
];

// ---------------------------------------------------------------------------
// 1. AppetiteChartDonut (Budget Single-Count ATS & F-110 RC-IVA Breakdown)
// ---------------------------------------------------------------------------
export interface DonutSlice {
  readonly label: string;
  readonly value: number;
  readonly displayValue: string;
  readonly color?: string;
}

export const AppetiteChartDonut: React.FC<{
  readonly slices: readonly DonutSlice[];
  readonly centerLabel: string;
  readonly centerValue: string;
  readonly ariaLabel: string;
  readonly size?: number;
  readonly testId?: string;
}> = ({ slices, centerLabel, centerValue, ariaLabel, size = 148, testId }) => {
  const total = Math.max(
    1,
    slices.reduce((sum, s) => sum + Math.max(0, s.value), 0)
  );
  const stroke = 16;
  const r = (size - stroke) / 2;
  const circ = 2 * Math.PI * r;
  let offset = 0;

  return (
    <div
      data-testid={testId}
      style={{
        display: "flex",
        alignItems: "center",
        flexWrap: "wrap",
        gap: "16px",
        minWidth: 0
      }}
    >
      <div style={{ position: "relative", width: size, height: size, flexShrink: 0 }}>
        <svg
          width={size}
          height={size}
          viewBox={`0 0 ${size} ${size}`}
          role="img"
          aria-label={ariaLabel}
        >
          <circle
            cx={size / 2}
            cy={size / 2}
            r={r}
            fill="none"
            stroke="var(--ap-bg-soft-100)"
            strokeWidth={stroke}
          />
          {slices.map((s, idx) => {
            const frac = Math.max(0, s.value) / total;
            const dash = frac * circ;
            const currentOffset = offset;
            offset += dash;
            return (
              <circle
                key={s.label}
                cx={size / 2}
                cy={size / 2}
                r={r}
                fill="none"
                stroke={s.color ?? SERIES_VARS[idx % SERIES_VARS.length]}
                strokeWidth={stroke}
                strokeDasharray={`${Math.max(0, dash - 2)} ${circ}`}
                strokeDashoffset={-currentOffset}
                strokeLinecap="round"
                transform={`rotate(-90 ${size / 2} ${size / 2})`}
              />
            );
          })}
        </svg>
        <div
          style={{
            position: "absolute",
            inset: 0,
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            justifyContent: "center",
            textAlign: "center",
            padding: "16px",
            pointerEvents: "none"
          }}
        >
          <span
            className="ap-text-xs"
            style={{ color: "var(--ap-text-sub-700)", fontSize: "11px" }}
          >
            {centerLabel}
          </span>
          <strong
            className="ap-text-base-emphasized"
            style={{ color: "var(--ap-text-strong-950)", fontSize: "14px", lineHeight: "18px" }}
          >
            {centerValue}
          </strong>
        </div>
      </div>

      <div style={{ display: "flex", flexDirection: "column", gap: "8px", flex: "1 1 160px", minWidth: 0 }}>
        {slices.map((s, idx) => (
          <div
            key={s.label}
            style={{
              display: "flex",
              alignItems: "center",
              justifyContent: "space-between",
              gap: "8px",
              fontSize: "13px"
            }}
          >
            <span style={{ display: "inline-flex", alignItems: "center", gap: "8px", minWidth: 0 }}>
              <span
                aria-hidden="true"
                style={{
                  width: "10px",
                  height: "10px",
                  borderRadius: "999px",
                  backgroundColor: s.color ?? SERIES_VARS[idx % SERIES_VARS.length],
                  flexShrink: 0
                }}
              />
              <span style={{ color: "var(--ap-text-sub-700)" }}>{s.label}</span>
            </span>
            <strong style={{ color: "var(--ap-text-strong-950)", whiteSpace: "nowrap" }}>
              {s.displayValue}
            </strong>
          </div>
        ))}
      </div>
    </div>
  );
};

// ---------------------------------------------------------------------------
// 2. AppetiteChartBarHorizontal (Inline Basket & Supermarket Comparison)
// ---------------------------------------------------------------------------
export interface HorizontalBarItem {
  readonly label: string;
  readonly value: number;
  readonly displayValue: string;
  readonly badge?: string;
  readonly highlight?: boolean;
}

export const AppetiteChartBarHorizontal: React.FC<{
  readonly items: readonly HorizontalBarItem[];
  readonly ariaLabel: string;
  readonly testId?: string;
}> = ({ items, ariaLabel, testId }) => {
  const maxVal = Math.max(
    1,
    ...items.map((i) => (Number.isFinite(i.value) ? Math.max(0, i.value) : 0))
  );
  return (
    <div
      data-testid={testId}
      role="img"
      aria-label={ariaLabel}
      style={{ display: "flex", flexDirection: "column", gap: "10px", width: "100%", minWidth: 0 }}
    >
      {items.map((item, idx) => {
        const pct = item.value > 0 ? Math.max(6, Math.round((item.value / maxVal) * 100)) : 4;
        return (
          <div key={`${item.label}_${idx}`} style={{ display: "flex", flexDirection: "column", gap: "4px" }}>
            <div style={{ display: "flex", justifyContent: "space-between", gap: "8px", fontSize: "12px", flexWrap: "wrap" }}>
              <span style={{ fontWeight: item.highlight ? 700 : 600, color: "var(--ap-text-strong-950)" }}>
                {item.label}
                {item.badge ? (
                  <span
                    style={{
                      marginLeft: "6px",
                      padding: "1px 6px",
                      borderRadius: "999px",
                      fontSize: "10px",
                      fontWeight: 700,
                      backgroundColor: "var(--ap-state-success-lighter-50)",
                      color: "var(--ap-state-success-dark-950)"
                    }}
                  >
                    {item.badge}
                  </span>
                ) : null}
              </span>
              <strong style={{ color: item.highlight ? "var(--ap-brand-fg)" : "var(--ap-text-strong-950)" }}>
                {item.displayValue}
              </strong>
            </div>
            <div
              style={{
                width: "100%",
                height: "10px",
                borderRadius: "999px",
                backgroundColor: "var(--ap-bg-soft-100)",
                overflow: "hidden"
              }}
            >
              <div
                style={{
                  width: `${pct}%`,
                  height: "100%",
                  borderRadius: "999px",
                  backgroundColor: item.highlight
                    ? "var(--ap-brand-solid-fill)"
                    : SERIES_VARS[(idx + 1) % SERIES_VARS.length],
                  transition: "width var(--ap-duration-slow, 320ms) var(--ap-easing-emphasized)"
                }}
              />
            </div>
          </div>
        );
      })}
    </div>
  );
};

// ---------------------------------------------------------------------------
// 3. AppetiteChartBarGrouped (4-Supermarkets & Multi-Series Bar Chart)
// ---------------------------------------------------------------------------
export interface GroupedBarGroup {
  readonly label: string;
  readonly primaryValue: number;
  readonly secondaryValue?: number;
  readonly primaryLabel: string;
  readonly secondaryLabel?: string;
}

export const AppetiteChartBarGrouped: React.FC<{
  readonly groups: readonly GroupedBarGroup[];
  readonly primaryLegend: string;
  readonly secondaryLegend?: string;
  readonly ariaLabel: string;
  readonly testId?: string;
}> = ({ groups, primaryLegend, secondaryLegend, ariaLabel, testId }) => {
  const maxV = Math.max(
    1,
    ...groups.flatMap((g) => [Math.max(0, g.primaryValue), Math.max(0, g.secondaryValue ?? 0)])
  );
  const viewW = Math.max(320, groups.length * 92);
  const viewH = 160;
  const chartBottom = 122;
  const maxBarH = 92;

  return (
    <div data-testid={testId} style={{ width: "100%", minWidth: 0 }}>
      <div style={{ display: "flex", gap: "14px", flexWrap: "wrap", fontSize: "12px", marginBottom: "8px" }}>
        <span style={{ display: "inline-flex", alignItems: "center", gap: "6px", color: "var(--ap-text-sub-700)" }}>
          <span style={{ width: 10, height: 10, borderRadius: 3, backgroundColor: "var(--ap-chart-series-1)" }} />
          {primaryLegend}
        </span>
        {secondaryLegend && (
          <span style={{ display: "inline-flex", alignItems: "center", gap: "6px", color: "var(--ap-text-sub-700)" }}>
            <span style={{ width: 10, height: 10, borderRadius: 3, backgroundColor: "var(--ap-chart-series-2)" }} />
            {secondaryLegend}
          </span>
        )}
      </div>
      <svg
        viewBox={`0 0 ${viewW} ${viewH}`}
        role="img"
        aria-label={ariaLabel}
        style={{ width: "100%", height: "auto", display: "block" }}
      >
        <line x1="8" y1={chartBottom} x2={viewW - 8} y2={chartBottom} stroke="var(--ap-border-sub-200)" strokeWidth="1" />
        {groups.map((g, i) => {
          const slotW = (viewW - 16) / Math.max(1, groups.length);
          const cx = 8 + slotW * i + slotW / 2;
          const h1 = Math.max(4, Math.round((Math.max(0, g.primaryValue) / maxV) * maxBarH));
          const hasSec = g.secondaryValue !== undefined;
          const h2 = hasSec ? Math.max(4, Math.round((Math.max(0, g.secondaryValue ?? 0) / maxV) * maxBarH)) : 0;
          const barW = hasSec ? 20 : 30;
          return (
            <g key={g.label}>
              <rect
                x={hasSec ? cx - barW - 2 : cx - barW / 2}
                y={chartBottom - h1}
                width={barW}
                height={h1}
                rx={6}
                fill="var(--ap-chart-series-1)"
              />
              {hasSec && (
                <rect
                  x={cx + 2}
                  y={chartBottom - h2}
                  width={barW}
                  height={h2}
                  rx={6}
                  fill="var(--ap-chart-series-2)"
                />
              )}
              <text
                x={cx}
                y={chartBottom - Math.max(h1, h2) - 6}
                textAnchor="middle"
                fontSize="10"
                fontWeight="700"
                fill="var(--ap-text-strong-950)"
              >
                {g.primaryLabel}
              </text>
              <text
                x={cx}
                y={chartBottom + 18}
                textAnchor="middle"
                fontSize="11"
                fontWeight="600"
                fill="var(--ap-text-sub-700)"
              >
                {g.label}
              </text>
            </g>
          );
        })}
      </svg>
    </div>
  );
};

// ---------------------------------------------------------------------------
// 4. AppetiteChartBullet (Hipervale 95–100% Optimal Knapsack Fill Meter)
// ---------------------------------------------------------------------------
export const AppetiteChartBullet: React.FC<{
  readonly label: string;
  readonly percent: number;
  readonly targetPercent?: number;
  readonly subtitle?: string;
  readonly testId?: string;
}> = ({ label, percent, targetPercent = 95, subtitle, testId }) => {
  const clamped = Math.max(0, Math.min(100, Math.round(percent)));
  const isOptimal = clamped >= targetPercent;
  return (
    <div
      data-testid={testId}
      role="img"
      aria-label={`${label}: ${clamped}%`}
      style={{ display: "flex", flexDirection: "column", gap: "6px", width: "100%" }}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", fontSize: "13px" }}>
        <strong style={{ color: "var(--ap-text-strong-950)" }}>{label}</strong>
        <strong style={{ color: isOptimal ? "var(--ap-state-success-dark-950)" : "var(--ap-brand-fg)" }}>
          {clamped}%
        </strong>
      </div>
      <div
        style={{
          position: "relative",
          width: "100%",
          height: "14px",
          borderRadius: "999px",
          backgroundColor: "var(--ap-bg-soft-100)",
          overflow: "hidden"
        }}
      >
        <div
          aria-hidden="true"
          style={{
            position: "absolute",
            left: `${targetPercent}%`,
            right: 0,
            top: 0,
            bottom: 0,
            backgroundColor: "var(--ap-state-success-light-200)",
            opacity: 0.7
          }}
        />
        <div
          style={{
            position: "relative",
            width: `${clamped}%`,
            height: "100%",
            borderRadius: "999px",
            backgroundColor: isOptimal ? "var(--ap-state-success-base-500)" : "var(--ap-brand-solid-fill)",
            transition: "width var(--ap-duration-slow, 320ms) var(--ap-easing-emphasized)"
          }}
        />
      </div>
      {subtitle && (
        <span className="ap-text-xs" style={{ color: "var(--ap-text-sub-700)" }}>
          {subtitle}
        </span>
      )}
    </div>
  );
};

// ---------------------------------------------------------------------------
// 5. AppetiteChartGauge (Electro TEA % Cost Semi-Circular Gauge)
// ---------------------------------------------------------------------------
export const AppetiteChartGauge: React.FC<{
  readonly value: number;
  readonly max?: number;
  readonly displayValue: string;
  readonly caption: string;
  readonly testId?: string;
}> = ({ value, max = 60, displayValue, caption, testId }) => {
  const frac = Math.max(0, Math.min(1, value / Math.max(1, max)));
  const r = 54;
  const semiCirc = Math.PI * r;
  const strokeColor =
    value <= 15
      ? "var(--ap-state-success-base-500)"
      : value <= 35
        ? "var(--ap-state-warning-base-500)"
        : "var(--ap-state-error-base-500)";

  return (
    <div
      data-testid={testId}
      style={{ display: "inline-flex", flexDirection: "column", alignItems: "center", gap: "2px" }}
    >
      <svg width="136" height="80" viewBox="0 0 136 80" role="img" aria-label={`${caption}: ${displayValue}`}>
        <path
          d="M 14 70 A 54 54 0 0 1 122 70"
          fill="none"
          stroke="var(--ap-bg-soft-100)"
          strokeWidth="12"
          strokeLinecap="round"
        />
        <path
          d="M 14 70 A 54 54 0 0 1 122 70"
          fill="none"
          stroke={strokeColor}
          strokeWidth="12"
          strokeLinecap="round"
          strokeDasharray={`${frac * semiCirc} ${semiCirc}`}
        />
        <text x="68" y="56" textAnchor="middle" fontSize="16" fontWeight="800" fill="var(--ap-text-strong-950)">
          {displayValue}
        </text>
        <text x="68" y="72" textAnchor="middle" fontSize="10" fontWeight="600" fill="var(--ap-text-sub-700)">
          {caption}
        </text>
      </svg>
    </div>
  );
};

// ---------------------------------------------------------------------------
// 6. AppetiteSparkline & AppetiteTrendChip (F-08 Household Inflation)
// ---------------------------------------------------------------------------
export const AppetiteSparkline: React.FC<{
  readonly points: readonly number[];
  readonly ariaLabel: string;
  readonly color?: string;
  readonly width?: number;
  readonly height?: number;
}> = ({ points, ariaLabel, color = "var(--ap-brand-fg)", width = 120, height = 34 }) => {
  const safe = points.length >= 2 ? points : [100, 102, 101, 105];
  const min = Math.min(...safe);
  const max = Math.max(...safe);
  const span = Math.max(1, max - min);
  const coords = safe.map((v, i) => {
    const x = 4 + (i / (safe.length - 1)) * (width - 8);
    const y = height - 5 - ((v - min) / span) * (height - 10);
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  });
  return (
    <svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} role="img" aria-label={ariaLabel}>
      <polyline
        fill="none"
        stroke={color}
        strokeWidth="2.2"
        strokeLinecap="round"
        strokeLinejoin="round"
        points={coords.join(" ")}
      />
    </svg>
  );
};

export const AppetiteTrendChip: React.FC<{
  readonly direction: "up" | "down" | "flat";
  readonly label: string;
  readonly positiveIsGood?: boolean;
}> = ({ direction, label, positiveIsGood = false }) => {
  const isGood =
    direction === "flat"
      ? true
      : positiveIsGood
        ? direction === "up"
        : direction === "down";
  const bg =
    direction === "flat"
      ? "var(--ap-bg-soft-100)"
      : isGood
        ? "var(--ap-state-success-lighter-50)"
        : "var(--ap-state-warning-lighter-50)";
  const fg =
    direction === "flat"
      ? "var(--ap-text-strong-950)"
      : isGood
        ? "var(--ap-state-success-dark-950)"
        : "var(--ap-state-warning-dark-950)";

  return (
    <span
      className="ap-text-xs-emphasized"
      style={{
        display: "inline-flex",
        alignItems: "center",
        gap: "4px",
        padding: "3px 9px",
        borderRadius: "999px",
        backgroundColor: bg,
        color: fg
      }}
    >
      <AppetiteIcon
        name={direction === "down" ? "trending-down" : direction === "up" ? "trending-up" : "activity"}
        size={13}
        color={fg}
      />
      <span>{label}</span>
    </span>
  );
};

// ---------------------------------------------------------------------------
// 7. AppetiteChartWaterfall (Gremial Single-Ledger Analytical Close)
// ---------------------------------------------------------------------------
export interface WaterfallStep {
  readonly label: string;
  readonly amount: number;
  readonly displayValue: string;
  readonly kind: "positive" | "negative" | "total";
}

export const AppetiteChartWaterfall: React.FC<{
  readonly steps: readonly WaterfallStep[];
  readonly ariaLabel: string;
  readonly testId?: string;
}> = ({ steps, ariaLabel, testId }) => {
  const maxAbs = Math.max(1, ...steps.map((s) => Math.abs(s.amount)));
  const viewW = Math.max(320, steps.length * 88);
  const viewH = 152;
  const baselineY = 114;
  const maxH = 82;

  return (
    <svg
      data-testid={testId}
      viewBox={`0 0 ${viewW} ${viewH}`}
      role="img"
      aria-label={ariaLabel}
      style={{ width: "100%", height: "auto", display: "block" }}
    >
      <line x1="8" y1={baselineY} x2={viewW - 8} y2={baselineY} stroke="var(--ap-border-sub-200)" strokeWidth="1" />
      {steps.map((s, idx) => {
        const slot = (viewW - 16) / Math.max(1, steps.length);
        const cx = 8 + slot * idx + slot / 2;
        const h = Math.max(8, Math.round((Math.abs(s.amount) / maxAbs) * maxH));
        const fill =
          s.kind === "positive"
            ? "var(--ap-state-success-base-500)"
            : s.kind === "negative"
              ? "var(--ap-state-warning-base-500)"
              : "var(--ap-brand-solid-fill)";
        return (
          <g key={s.label}>
            <rect x={cx - 20} y={baselineY - h} width={40} height={h} rx={7} fill={fill} />
            <text x={cx} y={baselineY - h - 6} textAnchor="middle" fontSize="10" fontWeight="700" fill="var(--ap-text-strong-950)">
              {s.displayValue}
            </text>
            <text x={cx} y={baselineY + 18} textAnchor="middle" fontSize="10" fontWeight="600" fill="var(--ap-text-sub-700)">
              {s.label}
            </text>
          </g>
        );
      })}
    </svg>
  );
};
