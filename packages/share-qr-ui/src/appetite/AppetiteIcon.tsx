import React, { useEffect, useState } from "react";
import { CORE_GLYPHS, TOTAL_APPETITE_ICON_COUNT, type AppetiteGlyph } from "./coreGlyphs";

export { TOTAL_APPETITE_ICON_COUNT };

const ICONS_MIRRORED_IN_RTL = new Set([
  "arrow-left",
  "arrow-right",
  "chevron-left",
  "chevron-right",
  "log-out"
]);

let lazyGlyphCache: Readonly<Record<string, AppetiteGlyph>> | null = null;
let lazyGlyphPromise: Promise<Readonly<Record<string, AppetiteGlyph>>> | null = null;

export async function loadAllAppetiteIcons(): Promise<Readonly<Record<string, AppetiteGlyph>>> {
  if (lazyGlyphCache) return lazyGlyphCache;
  if (!lazyGlyphPromise) {
    lazyGlyphPromise = import("./allGlyphs").then((mod) => {
      lazyGlyphCache = mod.glyphs as unknown as Readonly<Record<string, AppetiteGlyph>>;
      return lazyGlyphCache;
    });
  }
  return lazyGlyphPromise;
}

/** Appetite UI 2.6 optical stroke weight scale from design.md §6. */
export function appetiteOpticalStroke(sizePx: number): number {
  if (sizePx <= 14) return 1.25;
  if (sizePx <= 16) return 1.5;
  if (sizePx <= 20) return 1.75;
  if (sizePx <= 24) return 2;
  if (sizePx <= 34) return 2.25;
  return 2.5;
}

export interface AppetiteIconProps {
  readonly name: string;
  readonly size?: number;
  readonly color?: string;
  readonly strokeWidth?: number;
  readonly label?: string;
  readonly className?: string;
  readonly style?: React.CSSProperties;
}

export const AppetiteIcon: React.FC<AppetiteIconProps> = ({
  name,
  size = 20,
  color = "currentColor",
  strokeWidth,
  label,
  className,
  style
}) => {
  const [resolved, setResolved] = useState<AppetiteGlyph | null>(
    () => CORE_GLYPHS[name] ?? lazyGlyphCache?.[name] ?? null
  );

  useEffect(() => {
    const sync = CORE_GLYPHS[name] ?? lazyGlyphCache?.[name] ?? null;
    if (sync) {
      setResolved(sync);
      return;
    }
    let cancelled = false;
    void loadAllAppetiteIcons().then((all) => {
      if (!cancelled) {
        setResolved(all[name] ?? CORE_GLYPHS["sparkles"] ?? null);
      }
    });
    return () => {
      cancelled = true;
    };
  }, [name]);

  const effectiveStroke = ((strokeWidth ?? appetiteOpticalStroke(size)) * 24) / Math.max(12, size);
  const isRtl =
    typeof document !== "undefined" &&
    document.documentElement.dir === "rtl" &&
    ICONS_MIRRORED_IN_RTL.has(name);

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      aria-hidden={label ? undefined : true}
      aria-label={label}
      role={label ? "img" : undefined}
      className={className}
      style={{
        display: "inline-block",
        flexShrink: 0,
        transform: isRtl ? "scaleX(-1)" : undefined,
        ...style
      }}
    >
      {(resolved?.paths ?? []).map((p, idx) =>
        p.fill ? (
          <path
            key={idx}
            d={p.d}
            fill={color}
            fillRule={p.evenOdd ? "evenodd" : "nonzero"}
            clipRule={p.evenOdd ? "evenodd" : undefined}
          />
        ) : (
          <path
            key={idx}
            d={p.d}
            stroke={color}
            strokeWidth={effectiveStroke}
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        )
      )}
    </svg>
  );
};
