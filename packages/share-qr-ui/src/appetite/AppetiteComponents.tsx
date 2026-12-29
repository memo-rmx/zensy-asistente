import React, { useEffect, useRef, useState } from "react";
import { AppetiteIcon } from "./AppetiteIcon";
import { triggerAppetiteHaptic, useAppetiteTheme } from "./AppetiteThemeProvider";

// ---------------------------------------------------------------------------
// 1. AppetiteGlassLayer (Rule: NEVER put liquidGlass directly on content frame;
//    always isolate as an empty background layer behind children on iOS, and
//    use Material dropShadow elevation on Android.)
// ---------------------------------------------------------------------------
export const AppetiteGlassLayer: React.FC<{
  readonly variant?: "regular" | "tinted" | "clear";
  readonly borderRadius?: string;
}> = ({ variant = "regular", borderRadius = "inherit" }) => {
  const { platform, theme } = useAppetiteTheme();
  if (platform === "android" || theme === "sunlight") {
    return null;
  }
  const cls =
    variant === "tinted"
      ? "ap-liquid-glass-tinted"
      : variant === "clear"
        ? "ap-liquid-glass-clear"
        : "ap-liquid-glass-regular";
  return (
    <span
      aria-hidden="true"
      className={cls}
      style={{
        position: "absolute",
        inset: 0,
        borderRadius,
        pointerEvents: "none",
        zIndex: 0
      }}
    />
  );
};

// ---------------------------------------------------------------------------
// 2. AppetiteBrandBackdrop & AppetiteAmbientCanvas
//    (Multi-tone luminous ambient canvas behind Liquid Glass surfaces;
//    isolated aria-hidden fixed sibling so Axe WCAG contrast stays deterministic)
// ---------------------------------------------------------------------------
export const AppetiteAmbientCanvas: React.FC = () => {
  const { platform, theme, bridge } = useAppetiteTheme();
  if (platform === "android" || theme === "sunlight") {
    return null;
  }
  const dark = theme === "dark";
  const isNative = bridge === "native";
  const primaryOrb = isNative
    ? dark
      ? "rgba(59, 130, 246, 0.42)"
      : "rgba(37, 99, 235, 0.30)"
    : dark
      ? "rgba(225, 29, 116, 0.44)"
      : "rgba(216, 27, 96, 0.30)";
  const secondaryOrb = dark ? "rgba(56, 189, 248, 0.32)" : "rgba(14, 165, 233, 0.28)";
  const tertiaryOrb = dark ? "rgba(168, 85, 247, 0.30)" : "rgba(139, 92, 246, 0.24)";
  const warmOrb = isNative
    ? dark
      ? "rgba(45, 212, 191, 0.28)"
      : "rgba(13, 148, 136, 0.22)"
    : dark
      ? "rgba(251, 113, 133, 0.32)"
      : "rgba(244, 114, 182, 0.26)";
  const centerGlow = dark ? "rgba(99, 102, 241, 0.18)" : "rgba(236, 72, 153, 0.16)";

  return (
    <div
      aria-hidden="true"
      data-testid="appetite-ambient-canvas"
      style={{
        position: "fixed",
        inset: 0,
        zIndex: 0,
        pointerEvents: "none",
        overflow: "hidden"
      }}
    >
      <div
        style={{
          position: "absolute",
          top: "-14%",
          left: "-10%",
          width: "62vw",
          height: "62vw",
          maxWidth: "820px",
          maxHeight: "820px",
          borderRadius: "999px",
          background: `radial-gradient(circle, ${primaryOrb} 0%, transparent 66%)`
        }}
      />
      <div
        style={{
          position: "absolute",
          top: "-8%",
          right: "-12%",
          width: "58vw",
          height: "58vw",
          maxWidth: "780px",
          maxHeight: "780px",
          borderRadius: "999px",
          background: `radial-gradient(circle, ${secondaryOrb} 0%, transparent 66%)`
        }}
      />
      <div
        style={{
          position: "absolute",
          top: "30%",
          left: "26%",
          width: "48vw",
          height: "48vw",
          maxWidth: "660px",
          maxHeight: "660px",
          borderRadius: "999px",
          background: `radial-gradient(circle, ${centerGlow} 0%, transparent 68%)`
        }}
      />
      <div
        style={{
          position: "absolute",
          top: "42%",
          right: "4%",
          width: "48vw",
          height: "48vw",
          maxWidth: "660px",
          maxHeight: "660px",
          borderRadius: "999px",
          background: `radial-gradient(circle, ${tertiaryOrb} 0%, transparent 68%)`
        }}
      />
      <div
        style={{
          position: "absolute",
          bottom: "-16%",
          left: "8%",
          width: "58vw",
          height: "58vw",
          maxWidth: "780px",
          maxHeight: "780px",
          borderRadius: "999px",
          background: `radial-gradient(circle, ${warmOrb} 0%, transparent 66%)`
        }}
      />
    </div>
  );
};

export const AppetiteBrandBackdrop: React.FC<{ readonly compact?: boolean }> = ({ compact = false }) => {
  const { theme } = useAppetiteTheme();
  if (theme === "sunlight") return null;
  return (
    <div
      aria-hidden="true"
      style={{
        position: "absolute",
        inset: 0,
        pointerEvents: "none",
        overflow: "hidden",
        borderRadius: "inherit",
        zIndex: 0
      }}
    >
      <div
        style={{
          position: "absolute",
          top: compact ? "-60px" : "-110px",
          left: "50%",
          transform: "translateX(-50%)",
          width: compact ? "340px" : "560px",
          height: compact ? "190px" : "290px",
          borderRadius: "999px",
          background: "radial-gradient(circle, var(--ap-brand-alpha-24) 0%, transparent 72%)",
          filter: "blur(24px)"
        }}
      />
    </div>
  );
};

// ---------------------------------------------------------------------------
// 3. AppetiteBadge (Strict AA tinted pattern: lighter-50 + dark-950 in Light;
//    dark-950 + light-200 in Dark — NEVER white on bright base-500!)
// ---------------------------------------------------------------------------
export type AppetiteTone =
  | "brand"
  | "neutral"
  | "success"
  | "warning"
  | "error"
  | "info"
  | "feature"
  | "verified";

function tonePalette(tone: AppetiteTone, theme: string): { bg: string; fg: string; border: string } {
  if (theme === "sunlight") {
    return {
      bg: "#FFFFFF",
      fg: tone === "error" ? "#990000" : "#000000",
      border: "#000000"
    };
  }
  const dark = theme === "dark";
  switch (tone) {
    case "brand":
      return {
        bg: "var(--ap-brand-lighter)",
        fg: dark ? "var(--ap-brand-darker)" : "var(--ap-brand-darker)",
        border: "var(--ap-brand-light)"
      };
    case "success":
      return {
        bg: dark ? "#09361B" : "var(--ap-state-success-lighter-50)",
        fg: dark ? "#BBF7D0" : "var(--ap-state-success-dark-950)",
        border: dark ? "#166534" : "var(--ap-state-success-light-200)"
      };
    case "warning":
      return {
        bg: dark ? "#441306" : "var(--ap-state-warning-lighter-50)",
        fg: dark ? "#FFD6A7" : "var(--ap-state-warning-dark-950)",
        border: dark ? "#9A3412" : "var(--ap-state-warning-light-200)"
      };
    case "error":
      return {
        bg: dark ? "#460809" : "var(--ap-state-error-lighter-50)",
        fg: dark ? "#FFC9C9" : "var(--ap-state-error-dark-950)",
        border: dark ? "#991B1B" : "var(--ap-state-error-light-200)"
      };
    case "info":
      return {
        bg: dark ? "#132150" : "var(--ap-state-information-lighter-50)",
        fg: dark ? "#BEDBFF" : "var(--ap-state-information-dark-950)",
        border: dark ? "#1E40AF" : "var(--ap-state-information-light-200)"
      };
    case "feature":
      return {
        bg: dark ? "#351A75" : "var(--ap-state-feature-lighter-50)",
        fg: dark ? "#E9D5FF" : "var(--ap-state-feature-dark-950)",
        border: dark ? "#6D28D9" : "var(--ap-state-feature-light-200)"
      };
    case "verified":
      return {
        bg: dark ? "#083344" : "var(--ap-state-verified-lighter-50)",
        fg: dark ? "#BAE6FD" : "#0C4A6E",
        border: dark ? "#0E7490" : "var(--ap-state-verified-light-200)"
      };
    default:
      return {
        bg: "var(--ap-bg-soft-100)",
        fg: "var(--ap-text-strong-950)",
        border: "var(--ap-border-sub-200)"
      };
  }
}

export const AppetiteBadge: React.FC<{
  readonly children: React.ReactNode;
  readonly tone?: AppetiteTone;
  readonly icon?: string;
  readonly dot?: boolean;
  readonly testId?: string;
}> = ({ children, tone = "neutral", icon, dot = false, testId }) => {
  const { theme } = useAppetiteTheme();
  const p = tonePalette(tone, theme);
  return (
    <span
      data-testid={testId}
      className="ap-text-xs-emphasized"
      style={{
        display: "inline-flex",
        alignItems: "center",
        gap: "5px",
        padding: "3px 10px",
        borderRadius: "999px",
        backgroundColor: p.bg,
        color: p.fg,
        border: `1px solid ${p.border}`,
        whiteSpace: "nowrap",
        maxWidth: "100%"
      }}
    >
      {dot && (
        <span
          aria-hidden="true"
          style={{ width: 6, height: 6, borderRadius: "999px", backgroundColor: p.fg, flexShrink: 0 }}
        />
      )}
      {icon && <AppetiteIcon name={icon} size={13} color={p.fg} />}
      <span>{children}</span>
    </span>
  );
};

// ---------------------------------------------------------------------------
// 4. AppetiteAlert
// ---------------------------------------------------------------------------
export const AppetiteAlert: React.FC<{
  readonly tone?: AppetiteTone;
  readonly title?: string;
  readonly children: React.ReactNode;
  readonly icon?: string;
  readonly action?: React.ReactNode;
  readonly role?: "alert" | "status";
  readonly testId?: string;
}> = ({ tone = "info", title, children, icon, action, role = "status", testId }) => {
  const { theme } = useAppetiteTheme();
  const p = tonePalette(tone, theme);
  const iconName =
    icon ??
    (tone === "error"
      ? "circle-alert"
      : tone === "warning"
        ? "triangle-alert"
        : tone === "success"
          ? "circle-check"
          : "info");

  return (
    <div
      data-testid={testId}
      role={role}
      style={{
        display: "flex",
        alignItems: "flex-start",
        justifyContent: "space-between",
        gap: "10px",
        flexWrap: "wrap",
        padding: "12px 14px",
        borderRadius: "var(--ap-radius-xl, 12px)",
        backgroundColor: p.bg,
        color: p.fg,
        border: `${theme === "sunlight" ? "2px" : "1px"} solid ${p.border}`,
        boxSizing: "border-box"
      }}
    >
      <div style={{ display: "flex", alignItems: "flex-start", gap: "10px", flex: "1 1 200px", minWidth: 0 }}>
        <AppetiteIcon name={iconName} size={18} color={p.fg} style={{ marginTop: "1px" }} />
        <div style={{ minWidth: 0 }}>
          {title && <div className="ap-text-sm-emphasized" style={{ color: p.fg }}>{title}</div>}
          <div className="ap-text-sm" style={{ color: p.fg }}>{children}</div>
        </div>
      </div>
      {action}
    </div>
  );
};

// ---------------------------------------------------------------------------
// 5. AppetiteButton & AppetiteSocialButton
// ---------------------------------------------------------------------------
export const AppetiteButton: React.FC<{
  readonly children?: React.ReactNode;
  readonly variant?: "brand" | "neutral" | "outline" | "ghost" | "danger";
  readonly size?: "sm" | "md" | "lg";
  readonly icon?: string;
  readonly trailingIcon?: string;
  readonly fullWidth?: boolean;
  readonly disabled?: boolean;
  readonly loading?: boolean;
  readonly onClick?: () => void;
  readonly type?: "button" | "submit";
  readonly ariaLabel?: string;
  readonly testId?: string;
  readonly style?: React.CSSProperties;
}> = ({
  children,
  variant = "brand",
  size = "md",
  icon,
  trailingIcon,
  fullWidth = false,
  disabled = false,
  loading = false,
  onClick,
  type = "button",
  ariaLabel,
  testId,
  style
}) => {
  const { minTouchPx, theme } = useAppetiteTheme();
  const minH = size === "lg" ? Math.max(52, minTouchPx) : size === "sm" ? Math.max(38, minTouchPx - 4) : minTouchPx;

  const isBrand = variant === "brand";
  const isDanger = variant === "danger";
  const isOutline = variant === "outline";
  const isGhost = variant === "ghost";

  const bg = disabled
    ? "var(--ap-bg-soft-100)"
    : isBrand
      ? "var(--ap-brand-solid-fill)"
      : isDanger
        ? "#B91C1C"
        : isOutline || isGhost
          ? "transparent"
          : "var(--ap-bg-weak-50)";
  const fg = disabled
    ? "var(--ap-text-sub-700)"
    : isBrand || isDanger
      ? "var(--ap-text-on-color-strong, #FFFFFF)"
      : "var(--ap-text-strong-950)";
  const border = isOutline
    ? `${theme === "sunlight" ? "2px" : "1px"} solid var(--ap-border-sub-200)`
    : theme === "sunlight"
      ? "2px solid #000000"
      : "1px solid transparent";

  return (
    <button
      type={type}
      data-testid={testId}
      aria-label={ariaLabel}
      disabled={disabled || loading}
      className="ap-focusable"
      onClick={() => {
        if (!disabled && !loading) {
          triggerAppetiteHaptic("impactLight");
          onClick?.();
        }
      }}
      style={{
        display: "inline-flex",
        alignItems: "center",
        justifyContent: "center",
        gap: "8px",
        width: fullWidth ? "100%" : undefined,
        minHeight: `${minH}px`,
        padding: size === "sm" ? "6px 12px" : size === "lg" ? "12px 22px" : "10px 16px",
        borderRadius: "var(--ap-radius-full, 999px)",
        backgroundColor: bg,
        color: fg,
        border,
        fontFamily: "var(--ap-font-body)",
        fontSize: size === "sm" ? "13px" : "14px",
        fontWeight: 600,
        cursor: disabled || loading ? "not-allowed" : "pointer",
        transition: "transform var(--ap-duration-fast, 120ms) var(--ap-easing-standard), background-color var(--ap-duration-fast, 120ms)",
        ...style
      }}
    >
      {icon && <AppetiteIcon name={icon} size={size === "sm" ? 15 : 18} color={fg} />}
      {children}
      {trailingIcon && <AppetiteIcon name={trailingIcon} size={size === "sm" ? 15 : 18} color={fg} />}
    </button>
  );
};

export const AppetiteSocialButton: React.FC<{
  readonly provider: "google" | "zensy";
  readonly label: string;
  readonly disabled?: boolean;
  readonly onClick: () => void;
  readonly testId?: string;
}> = ({ provider, label, disabled = false, onClick, testId }) => {
  const { minTouchPx } = useAppetiteTheme();
  return (
    <button
      type="button"
      data-testid={testId}
      disabled={disabled}
      className="ap-focusable"
      onClick={() => {
        triggerAppetiteHaptic("impactLight");
        onClick();
      }}
      style={{
        width: "100%",
        minHeight: `${Math.max(52, minTouchPx)}px`,
        padding: "12px 20px",
        borderRadius: "var(--ap-radius-full, 999px)",
        border: "1px solid var(--ap-border-strong-950)",
        backgroundColor: provider === "zensy" ? "var(--ap-brand-solid-fill)" : "var(--ap-bg-strong-950)",
        color: "#FFFFFF",
        fontFamily: "var(--ap-font-body)",
        fontSize: "15px",
        fontWeight: 600,
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        gap: "10px",
        cursor: disabled ? "wait" : "pointer",
        opacity: disabled ? 0.78 : 1
      }}
    >
      {provider === "google" ? (
        <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
          <path fill="#FFFFFF" d="M21.8 12.23c0-.72-.06-1.41-.18-2.08H12v3.94h5.5a4.7 4.7 0 0 1-2.04 3.09v2.56h3.3c1.93-1.78 3.04-4.4 3.04-7.51z" />
          <path fill="#FFFFFF" opacity=".85" d="M12 22c2.76 0 5.07-.91 6.76-2.47l-3.3-2.56c-.91.61-2.08.98-3.46.98-2.66 0-4.91-1.8-5.72-4.21H2.87v2.64A10.22 10.22 0 0 0 12 22z" />
          <path fill="#FFFFFF" opacity=".72" d="M6.28 13.74a6.14 6.14 0 0 1 0-3.48V7.62H2.87a10.22 10.22 0 0 0 0 8.76l3.41-2.64z" />
          <path fill="#FFFFFF" opacity=".92" d="M12 6.05c1.5 0 2.85.52 3.91 1.53l2.93-2.93C17.06 2.99 14.75 2 12 2A10.22 10.22 0 0 0 2.87 7.62l3.41 2.64C7.09 7.85 9.34 6.05 12 6.05z" />
        </svg>
      ) : (
        <AppetiteIcon name="shield-check" size={18} color="#FFFFFF" />
      )}
      <span>{label}</span>
    </button>
  );
};

// ---------------------------------------------------------------------------
// 6. AppetiteProgressSteps (4-step Assisted Cart & Checkout Stepper)
// ---------------------------------------------------------------------------
export const AppetiteProgressSteps: React.FC<{
  readonly steps: readonly string[];
  readonly activeIndex: number; // 0-based
  readonly testId?: string;
}> = ({ steps, activeIndex, testId }) => (
  <ol
    data-testid={testId}
    aria-label="Pasos del proceso"
    style={{
      listStyle: "none",
      margin: 0,
      padding: 0,
      display: "grid",
      gridTemplateColumns: `repeat(${steps.length}, minmax(0, 1fr))`,
      gap: "8px",
      width: "100%"
    }}
  >
    {steps.map((label, idx) => {
      const done = idx < activeIndex;
      const active = idx === activeIndex;
      return (
        <li
          key={label}
          aria-current={active ? "step" : undefined}
          style={{ display: "flex", flexDirection: "column", gap: "5px", minWidth: 0 }}
        >
          <div
            style={{
              height: "5px",
              borderRadius: "999px",
              backgroundColor: done || active ? "var(--ap-brand-solid-fill)" : "var(--ap-bg-soft-100)",
              opacity: done ? 0.65 : 1
            }}
          />
          <span
            className="ap-text-xs"
            style={{
              fontWeight: active ? 700 : 500,
              color: active ? "var(--ap-brand-fg)" : "var(--ap-text-sub-700)",
              overflow: "hidden",
              textOverflow: "ellipsis",
              whiteSpace: "nowrap"
            }}
          >
            {idx + 1}. {label}
          </span>
        </li>
      );
    })}
  </ol>
);

// ---------------------------------------------------------------------------
// 7. AppetiteProgressRing (13% F-110 RC-IVA & Hipervale Utilization Ring)
// ---------------------------------------------------------------------------
export const AppetiteProgressRing: React.FC<{
  readonly percent: number;
  readonly size?: number;
  readonly label: string;
  readonly sublabel?: string;
  readonly color?: string;
}> = ({ percent, size = 64, label, sublabel, color = "var(--ap-brand-fg)" }) => {
  const clamped = Math.max(0, Math.min(100, percent));
  const stroke = 6;
  const r = (size - stroke) / 2;
  const circ = 2 * Math.PI * r;
  return (
    <div style={{ display: "inline-flex", alignItems: "center", gap: "10px" }}>
      <div style={{ position: "relative", width: size, height: size, flexShrink: 0 }}>
        <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`} role="img" aria-label={`${label} ${Math.round(clamped)}%`}>
          <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="var(--ap-bg-soft-100)" strokeWidth={stroke} />
          <circle
            cx={size / 2}
            cy={size / 2}
            r={r}
            fill="none"
            stroke={color}
            strokeWidth={stroke}
            strokeDasharray={`${(clamped / 100) * circ} ${circ}`}
            strokeLinecap="round"
            transform={`rotate(-90 ${size / 2} ${size / 2})`}
          />
        </svg>
        <span
          style={{
            position: "absolute",
            inset: 0,
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            fontSize: "12px",
            fontWeight: 700,
            color: "var(--ap-text-strong-950)"
          }}
        >
          {Math.round(clamped)}%
        </span>
      </div>
      <div>
        <div className="ap-text-sm-emphasized" style={{ color: "var(--ap-text-strong-950)" }}>{label}</div>
        {sublabel && <div className="ap-text-xs" style={{ color: "var(--ap-text-sub-700)" }}>{sublabel}</div>}
      </div>
    </div>
  );
};

// ---------------------------------------------------------------------------
// 8. AppetiteAvatarGroup (Vaquita F-05 & Pasanaku Participants)
// ---------------------------------------------------------------------------
export const AppetiteAvatarGroup: React.FC<{
  readonly labels: readonly string[];
  readonly maxVisible?: number;
}> = ({ labels, maxVisible = 6 }) => {
  const shown = labels.slice(0, maxVisible);
  const extra = Math.max(0, labels.length - shown.length);
  const palette = ["#C80053", "#0F766E", "#1D4ED8", "#B45309", "#6D28D9", "#334155"];
  return (
    <div style={{ display: "inline-flex", alignItems: "center" }} aria-label={`${labels.length} participantes`}>
      {shown.map((lbl, idx) => (
        <span
          key={`${lbl}_${idx}`}
          title={lbl}
          style={{
            width: "28px",
            height: "28px",
            borderRadius: "999px",
            backgroundColor: palette[idx % palette.length],
            color: "#FFFFFF",
            border: "2px solid var(--ap-bg-white-0)",
            marginLeft: idx === 0 ? 0 : "-8px",
            display: "inline-flex",
            alignItems: "center",
            justifyContent: "center",
            fontSize: "11px",
            fontWeight: 700
          }}
        >
          {lbl.slice(0, 2).toUpperCase()}
        </span>
      ))}
      {extra > 0 && (
        <span
          style={{
            width: "28px",
            height: "28px",
            borderRadius: "999px",
            backgroundColor: "var(--ap-bg-soft-100)",
            color: "var(--ap-text-strong-950)",
            border: "2px solid var(--ap-bg-white-0)",
            marginLeft: "-8px",
            display: "inline-flex",
            alignItems: "center",
            justifyContent: "center",
            fontSize: "10px",
            fontWeight: 700
          }}
        >
          +{extra}
        </span>
      )}
    </div>
  );
};

// ---------------------------------------------------------------------------
// 9. AppetiteWeekStrip (F-07 Weekly Scheduled Hipervales & F-09 28d Refills)
// ---------------------------------------------------------------------------
export interface WeekStripSlot {
  readonly badge: string;
  readonly title: string;
  readonly subtitle: string;
  readonly active?: boolean;
}

export const AppetiteWeekStrip: React.FC<{
  readonly slots: readonly WeekStripSlot[];
  readonly testId?: string;
}> = ({ slots, testId }) => (
  <div
    data-testid={testId}
    style={{
      display: "grid",
      gridTemplateColumns: "repeat(auto-fit, minmax(115px, 1fr))",
      gap: "8px",
      width: "100%"
    }}
  >
    {slots.map((slot, idx) => (
      <div
        key={`${slot.title}_${idx}`}
        style={{
          padding: "10px 12px",
          borderRadius: "var(--ap-radius-xl, 12px)",
          backgroundColor: slot.active ? "var(--ap-brand-lighter)" : "var(--ap-bg-weak-50)",
          border: `1px solid ${slot.active ? "var(--ap-brand-solid-fill)" : "var(--ap-border-soft-100)"}`,
          display: "flex",
          flexDirection: "column",
          gap: "2px"
        }}
      >
        <span className="ap-text-xs-emphasized" style={{ color: slot.active ? "var(--ap-brand-fg)" : "var(--ap-text-sub-700)" }}>
          {slot.badge}
        </span>
        <strong className="ap-text-sm-emphasized" style={{ color: "var(--ap-text-strong-950)" }}>
          {slot.title}
        </strong>
        <span className="ap-text-xs" style={{ color: "var(--ap-text-sub-700)" }}>
          {slot.subtitle}
        </span>
      </div>
    ))}
  </div>
);

// ---------------------------------------------------------------------------
// 10. AppetitePaymentCard (Hipervale Digital Card & Card Radar Container)
// ---------------------------------------------------------------------------
export const AppetitePaymentCard: React.FC<{
  readonly brandLabel: string;
  readonly amountDisplay: string;
  readonly holderName: string;
  readonly subtitle: string;
  readonly children?: React.ReactNode;
  readonly testId?: string;
}> = ({ brandLabel, amountDisplay, holderName, subtitle, children, testId }) => (
  <div
    data-testid={testId}
    style={{
      position: "relative",
      borderRadius: "20px",
      padding: "18px",
      background: "linear-gradient(135deg, #0E0E0F 0%, #3F0A22 55%, #910034 100%)",
      color: "#FFFFFF",
      boxShadow: "var(--ap-drop-shadow-lg)",
      display: "flex",
      flexDirection: "column",
      gap: "12px",
      overflow: "hidden"
    }}
  >
    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
      <span style={{ fontSize: "12px", fontWeight: 700, letterSpacing: "0.04em", color: "#F9E1E7" }}>
        {brandLabel}
      </span>
      <span style={{ fontSize: "20px", fontWeight: 800, color: "#FFFFFF" }}>{amountDisplay}</span>
    </div>
    <div style={{ fontSize: "13px", color: "#F5CAD6" }}>
      <strong style={{ color: "#FFFFFF" }}>{holderName}</strong> · {subtitle}
    </div>
    {children}
  </div>
);

// ---------------------------------------------------------------------------
// 11. AppetitePlanCard (Planes Fundadores Bolivia)
// ---------------------------------------------------------------------------
export const AppetitePlanCard: React.FC<{
  readonly title: string;
  readonly priceDisplay: string;
  readonly badge?: string;
  readonly bullets: readonly string[];
  readonly active?: boolean;
  readonly ctaLabel: string;
  readonly onSelect: () => void;
  readonly testId?: string;
}> = ({ title, priceDisplay, badge, bullets, active = false, ctaLabel, onSelect, testId }) => (
  <div
    data-testid={testId}
    style={{
      borderRadius: "var(--ap-radius-2xl, 16px)",
      padding: "16px",
      backgroundColor: active ? "var(--ap-brand-lighter)" : "var(--ap-bg-weak-50)",
      border: `${active ? "2px" : "1px"} solid ${active ? "var(--ap-brand-solid-fill)" : "var(--ap-border-sub-200)"}`,
      display: "flex",
      flexDirection: "column",
      gap: "10px"
    }}
  >
    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
      <strong className="ap-text-base-emphasized" style={{ color: "var(--ap-text-strong-950)" }}>
        {title}
      </strong>
      {badge && <AppetiteBadge tone={active ? "brand" : "success"}>{badge}</AppetiteBadge>}
    </div>
    <div className="ap-text-2xl-emphasized" style={{ color: "var(--ap-brand-fg)" }}>
      {priceDisplay}
    </div>
    <ul style={{ margin: 0, paddingLeft: "18px", display: "flex", flexDirection: "column", gap: "4px", fontSize: "13px", color: "var(--ap-text-sub-700)" }}>
      {bullets.map((b) => (
        <li key={b}>{b}</li>
      ))}
    </ul>
    <AppetiteButton variant={active ? "outline" : "brand"} size="md" fullWidth onClick={onSelect}>
      {ctaLabel}
    </AppetiteButton>
  </div>
);

// ---------------------------------------------------------------------------
// 12. AppetiteLiveCardSteps (70s CIDRE QR Reconciliation & Status Tracker)
// ---------------------------------------------------------------------------
export const AppetiteLiveCardSteps: React.FC<{
  readonly title: string;
  readonly steps: readonly { readonly label: string; readonly state: "done" | "active" | "pending" }[];
  readonly testId?: string;
}> = ({ title, steps, testId }) => (
  <div
    data-testid={testId}
    style={{
      padding: "14px 16px",
      borderRadius: "var(--ap-radius-2xl, 16px)",
      backgroundColor: "var(--ap-bg-weak-50)",
      border: "1px solid var(--ap-border-soft-100)",
      display: "flex",
      flexDirection: "column",
      gap: "10px"
    }}
  >
    <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
      <AppetiteIcon name="activity" size={16} color="var(--ap-brand-fg)" />
      <strong className="ap-text-sm-emphasized" style={{ color: "var(--ap-text-strong-950)" }}>{title}</strong>
    </div>
    <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
      {steps.map((st, idx) => (
        <AppetiteBadge
          key={`${st.label}_${idx}`}
          tone={st.state === "done" ? "success" : st.state === "active" ? "brand" : "neutral"}
          icon={st.state === "done" ? "check" : st.state === "active" ? "clock" : undefined}
        >
          {st.label}
        </AppetiteBadge>
      ))}
    </div>
  </div>
);

// ---------------------------------------------------------------------------
// 13. AppetiteDigitInput (6-box OTP Code Input synced with string value)
// ---------------------------------------------------------------------------
export const AppetiteDigitInput: React.FC<{
  readonly value: string;
  readonly onChange: (val: string) => void;
  readonly length?: number;
  readonly ariaLabel?: string;
  readonly testId?: string;
}> = ({ value, onChange, length = 6, ariaLabel = "Código de verificación", testId }) => {
  const refs = useRef<Array<HTMLInputElement | null>>([]);
  const digits = Array.from({ length }, (_, i) => value[i] ?? "");

  return (
    <div
      data-testid={testId}
      role="group"
      aria-label={ariaLabel}
      style={{ display: "flex", gap: "6px", flexWrap: "wrap" }}
    >
      {digits.map((d, idx) => (
        <input
          key={idx}
          ref={(el) => {
            refs.current[idx] = el;
          }}
          type="text"
          inputMode="numeric"
          maxLength={1}
          aria-label={`Dígito ${idx + 1} de ${length}`}
          value={d}
          onChange={(e) => {
            const ch = e.target.value.replace(/\D/g, "").slice(-1);
            const arr = [...digits];
            arr[idx] = ch;
            onChange(arr.join(""));
            if (ch && idx < length - 1) refs.current[idx + 1]?.focus();
          }}
          onKeyDown={(e) => {
            if (e.key === "Backspace" && !digits[idx] && idx > 0) {
              refs.current[idx - 1]?.focus();
            }
          }}
          style={{
            width: "40px",
            height: "46px",
            textAlign: "center",
            fontSize: "18px",
            fontWeight: 700,
            borderRadius: "10px",
            border: "1px solid var(--ap-border-sub-200)",
            backgroundColor: "var(--ap-bg-white-0)",
            color: "var(--ap-text-strong-950)"
          }}
        />
      ))}
    </div>
  );
};

// ---------------------------------------------------------------------------
// 14. AppetiteMotionConfetti (Celebration burst on Step 4 Paid / Hipervale!)
// ---------------------------------------------------------------------------
export const AppetiteMotionConfetti: React.FC<{ readonly active: boolean }> = ({ active }) => {
  if (!active) return null;
  const pieces = [
    { left: "10%", color: "#C80053", delay: "0ms" },
    { left: "24%", color: "#22C55E", delay: "60ms" },
    { left: "38%", color: "#2563EB", delay: "120ms" },
    { left: "52%", color: "#F59E0B", delay: "40ms" },
    { left: "66%", color: "#7C3AED", delay: "90ms" },
    { left: "80%", color: "#C80053", delay: "150ms" },
    { left: "90%", color: "#0D9488", delay: "70ms" }
  ];
  return (
    <div
      aria-hidden="true"
      style={{
        position: "relative",
        width: "100%",
        height: "18px",
        overflow: "visible",
        pointerEvents: "none"
      }}
    >
      {pieces.map((p, i) => (
        <span
          key={i}
          style={{
            position: "absolute",
            left: p.left,
            top: 0,
            width: "8px",
            height: "8px",
            borderRadius: i % 2 === 0 ? "2px" : "999px",
            backgroundColor: p.color,
            animation: `ap-confetti-fall 1100ms var(--ap-easing-decelerate) ${p.delay} forwards`
          }}
        />
      ))}
    </div>
  );
};

// ---------------------------------------------------------------------------
// 15. AppetiteTypingIndicator (AI Generating State)
// ---------------------------------------------------------------------------
export const AppetiteTypingIndicator: React.FC<{ readonly label?: string }> = ({
  label = "Consultando precios y reglas deterministas…"
}) => (
  <div
    role="status"
    style={{
      display: "inline-flex",
      alignItems: "center",
      gap: "8px",
      padding: "10px 14px",
      borderRadius: "16px",
      backgroundColor: "var(--ap-bg-weak-50)",
      border: "1px solid var(--ap-border-soft-100)"
    }}
  >
    {[0, 1, 2].map((i) => (
      <span
        key={i}
        aria-hidden="true"
        style={{
          width: "7px",
          height: "7px",
          borderRadius: "999px",
          backgroundColor: "var(--ap-brand-fg)",
          animation: `ap-pulse-dot 1.2s ease-in-out ${i * 160}ms infinite`
        }}
      />
    ))}
    <span className="ap-text-xs" style={{ color: "var(--ap-text-sub-700)" }}>
      {label}
    </span>
  </div>
);

// ---------------------------------------------------------------------------
// 16. AppetiteNavigationDrawer (Slide-Over AI History & Context Drawer)
// ---------------------------------------------------------------------------
export const AppetiteNavigationDrawer: React.FC<{
  readonly open: boolean;
  readonly onClose: () => void;
  readonly title: string;
  readonly subtitle?: string;
  readonly children: React.ReactNode;
  readonly testId?: string;
}> = ({ open, onClose, title, subtitle, children, testId }) => {
  const { platform, theme } = useAppetiteTheme();
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onClose]);

  if (!open) return null;
  const drawerGlass = platform === "ios" && theme !== "sunlight";
  const drawerBg = drawerGlass
    ? theme === "dark"
      ? "rgba(20, 22, 34, 0.62)"
      : "rgba(255, 255, 255, 0.56)"
    : "var(--ap-bg-raised)";
  return (
    <div
      data-testid={testId}
      role="dialog"
      aria-modal="true"
      aria-label={title}
      style={{
        position: "fixed",
        inset: 0,
        zIndex: 90,
        display: "flex",
        backgroundColor: "var(--ap-bg-scrim, rgba(0,0,0,0.4))",
        backdropFilter: drawerGlass ? "blur(8px)" : undefined,
        WebkitBackdropFilter: drawerGlass ? "blur(8px)" : undefined
      }}
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        style={{
          position: "relative",
          width: "min(320px, 88vw)",
          height: "100%",
          backgroundColor: drawerBg,
          boxShadow: platform === "android" ? "var(--ap-drop-shadow-xl)" : undefined,
          borderRight: "1px solid var(--ap-border-soft-100)",
          padding: "18px 16px",
          boxSizing: "border-box",
          display: "flex",
          flexDirection: "column",
          gap: "14px",
          overflowY: "auto"
        }}
      >
        <AppetiteGlassLayer variant="tinted" borderRadius="0px" />
        <div style={{ position: "relative", zIndex: 1, display: "flex", alignItems: "center", justifyContent: "space-between", gap: "8px" }}>
          <div>
            <h2 className="ap-text-lg-emphasized" style={{ margin: 0, color: "var(--ap-text-strong-950)" }}>
              {title}
            </h2>
            {subtitle && (
              <p className="ap-text-xs" style={{ margin: "2px 0 0", color: "var(--ap-text-sub-700)" }}>
                {subtitle}
              </p>
            )}
          </div>
          <button
            type="button"
            aria-label="Cerrar panel"
            onClick={onClose}
            style={{
              minWidth: "40px",
              minHeight: "40px",
              borderRadius: "999px",
              border: "1px solid var(--ap-border-soft-100)",
              backgroundColor: "var(--ap-bg-weak-50)",
              color: "var(--ap-text-strong-950)",
              cursor: "pointer",
              display: "inline-flex",
              alignItems: "center",
              justifyContent: "center"
            }}
          >
            <AppetiteIcon name="x" size={18} color="var(--ap-text-strong-950)" />
          </button>
        </div>
        <div style={{ position: "relative", zIndex: 1, display: "flex", flexDirection: "column", gap: "10px", flex: 1 }}>
          {children}
        </div>
      </div>
    </div>
  );
};

// ---------------------------------------------------------------------------
// 17. AppetiteVoiceWaveform (Appetite 2.6 Listening State 28-bar waveform)
// ---------------------------------------------------------------------------
export const AppetiteVoiceWaveform: React.FC<{
  readonly elapsedLabel?: string;
  readonly onStop: () => void;
}> = ({ elapsedLabel = "Escuchando…", onStop }) => {
  const heights = [12, 22, 16, 28, 18, 26, 14, 30, 20, 16, 28, 22, 14, 24, 30, 18, 12, 26, 20, 15];
  return (
    <div
      role="status"
      aria-label={`Dictado por voz activo: ${elapsedLabel}`}
      style={{
        display: "flex",
        alignItems: "center",
        justifyContent: "space-between",
        gap: "12px",
        padding: "8px 12px",
        borderRadius: "14px",
        backgroundColor: "var(--ap-brand-lighter)",
        border: "1px solid var(--ap-brand-light)"
      }}
    >
      <div style={{ display: "flex", alignItems: "center", gap: "3px", height: "30px", flex: 1, overflow: "hidden" }}>
        {heights.map((h, i) => (
          <span
            key={i}
            aria-hidden="true"
            style={{
              width: "3px",
              height: `${h}px`,
              borderRadius: "999px",
              backgroundColor: "var(--ap-brand-solid-fill)",
              animation: `ap-wave-bar 700ms ease-in-out ${i * 45}ms infinite`
            }}
          />
        ))}
      </div>
      <span className="ap-text-xs-emphasized" style={{ color: "var(--ap-brand-fg)", whiteSpace: "nowrap" }}>
        {elapsedLabel}
      </span>
      <button
        type="button"
        onClick={onStop}
        aria-label="Detener grabación de voz"
        style={{
          minWidth: "36px",
          minHeight: "36px",
          borderRadius: "999px",
          border: "none",
          backgroundColor: "var(--ap-brand-solid-fill)",
          color: "#FFFFFF",
          display: "inline-flex",
          alignItems: "center",
          justifyContent: "center",
          cursor: "pointer"
        }}
      >
        <AppetiteIcon name="square" size={14} color="#FFFFFF" />
      </button>
    </div>
  );
};

// ---------------------------------------------------------------------------
// 18. AppetiteIconGalleryModal / Panel (Searchable 1,677 Figma Lucide Browser)
// ---------------------------------------------------------------------------
export const AppetiteSystemInspector: React.FC<{ readonly testId?: string }> = ({ testId }) => {
  const { theme, platform, bridge, togglePlatform, toggleBridge } = useAppetiteTheme();
  const [query, setQuery] = useState("");
  const [allNames, setAllNames] = useState<string[]>([]);
  const [loadingIcons, setLoadingIcons] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setLoadingIcons(true);
    void import("./allGlyphs").then((m) => {
      if (!cancelled) {
        setAllNames(Object.keys(m.glyphs));
        setLoadingIcons(false);
      }
    });
    return () => {
      cancelled = true;
    };
  }, []);

  const filtered = allNames
    .filter((n) => !query.trim() || n.toLowerCase().includes(query.trim().toLowerCase()))
    .slice(0, 36);

  return (
    <section
      data-testid={testId}
      aria-label="Inspector del Sistema de Diseño Appetite UI 2.6"
      style={{
        padding: "16px",
        borderRadius: "var(--ap-radius-2xl, 16px)",
        backgroundColor: "var(--ap-bg-weak-50)",
        border: "1px solid var(--ap-border-sub-200)",
        display: "flex",
        flexDirection: "column",
        gap: "12px"
      }}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
        <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
          <AppetiteIcon name="palette" size={18} color="var(--ap-brand-fg)" />
          <strong className="ap-text-base-emphasized" style={{ color: "var(--ap-text-strong-950)" }}>
            Appetite UI 2.6 + Code 1.1.2 · Sistema Activo
          </strong>
        </div>
        <div style={{ display: "flex", gap: "6px", flexWrap: "wrap" }}>
          <AppetiteBadge tone="brand">599 Tokens</AppetiteBadge>
          <AppetiteBadge tone="success">1.677 Íconos</AppetiteBadge>
          <AppetiteBadge tone="info">Inter + Inter Display</AppetiteBadge>
        </div>
      </div>

      <div style={{ display: "flex", gap: "8px", flexWrap: "wrap", alignItems: "center" }}>
        <AppetiteButton variant="outline" size="sm" icon="smartphone" onClick={togglePlatform}>
          Plataforma: {platform === "ios" ? "iOS (Liquid Glass)" : "Android (Material 3)"}
        </AppetiteButton>
        <AppetiteButton variant="outline" size="sm" icon="wand-sparkles" onClick={toggleBridge}>
          Bridge: {bridge === "brand" ? "Zensy #C80053" : "Appetite Native"}
        </AppetiteButton>
        <AppetiteBadge tone="neutral">Tema: {theme}</AppetiteBadge>
      </div>

      <input
        type="search"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="Buscar entre 1.677 íconos Lucide de Appetite (ej: wallet, qr, shield, cart)…"
        aria-label="Buscar íconos Appetite"
        style={{
          width: "100%",
          minHeight: "42px",
          padding: "8px 12px",
          borderRadius: "10px",
          border: "1px solid var(--ap-border-sub-200)",
          backgroundColor: "var(--ap-bg-white-0)",
          color: "var(--ap-text-strong-950)",
          boxSizing: "border-box"
        }}
      />

      {loadingIcons ? (
        <span className="ap-text-xs" style={{ color: "var(--ap-text-sub-700)" }}>
          Cargando catálogo de 1.677 íconos…
        </span>
      ) : (
        <div
          style={{
            display: "grid",
            gridTemplateColumns: "repeat(auto-fill, minmax(92px, 1fr))",
            gap: "8px"
          }}
        >
          {filtered.map((name) => (
            <div
              key={name}
              title={name}
              style={{
                padding: "8px 6px",
                borderRadius: "10px",
                backgroundColor: "var(--ap-bg-white-0)",
                border: "1px solid var(--ap-border-soft-100)",
                display: "flex",
                flexDirection: "column",
                alignItems: "center",
                gap: "4px",
                minWidth: 0
              }}
            >
              <AppetiteIcon name={name} size={20} color="var(--ap-text-strong-950)" />
              <span
                style={{
                  fontSize: "10px",
                  color: "var(--ap-text-sub-700)",
                  maxWidth: "100%",
                  overflow: "hidden",
                  textOverflow: "ellipsis",
                  whiteSpace: "nowrap"
                }}
              >
                {name}
              </span>
            </div>
          ))}
        </div>
      )}
    </section>
  );
};
