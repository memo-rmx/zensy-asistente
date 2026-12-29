import React, { createContext, useContext, useEffect, useMemo, useState } from "react";

export type AppetiteThemeMode = "light" | "dark" | "sunlight";
export type AppetitePlatform = "ios" | "android";
export type AppetiteBridge = "brand" | "native";
export type AppetiteHapticKind = "selection" | "impactLight" | "success" | "warning" | "error";

export interface AppetiteThemeContextValue {
  readonly theme: AppetiteThemeMode;
  readonly platform: AppetitePlatform;
  readonly bridge: AppetiteBridge;
  readonly isDuoWide: boolean;
  readonly setTheme: (t: AppetiteThemeMode) => void;
  readonly setPlatform: (p: AppetitePlatform) => void;
  readonly setBridge: (b: AppetiteBridge) => void;
  readonly togglePlatform: () => void;
  readonly toggleBridge: () => void;
  readonly minTouchPx: number;
}

function detectInitialPlatform(): AppetitePlatform {
  // Default to Appetite iOS Liquid Glass across desktop, mobile, and Z Fold 7 web shells
  // so Liquid Glass optics are immediately visible; users can switch to Android M3 anytime.
  return "ios";
}

export function triggerAppetiteHaptic(kind: AppetiteHapticKind = "selection"): void {
  if (typeof navigator === "undefined") return;
  try {
    if (typeof window !== "undefined" && window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) {
      return;
    }
    if (typeof navigator.vibrate === "function") {
      const pattern =
        kind === "success"
          ? [12, 40, 18]
          : kind === "warning"
            ? [18, 30, 18]
            : kind === "error"
              ? [28, 30, 28, 30, 28]
              : kind === "impactLight"
                ? 10
                : 6;
      navigator.vibrate(pattern);
    }
  } catch {
    // Haptics are progressive enhancement only
  }
}

const AppetiteThemeContext = createContext<AppetiteThemeContextValue>({
  theme: "light",
  platform: "ios",
  bridge: "brand",
  isDuoWide: false,
  setTheme: () => {},
  setPlatform: () => {},
  setBridge: () => {},
  togglePlatform: () => {},
  toggleBridge: () => {},
  minTouchPx: 44
});

export interface AppetiteThemeProviderProps {
  readonly theme?: AppetiteThemeMode;
  readonly onThemeChange?: (t: AppetiteThemeMode) => void;
  readonly initialPlatform?: AppetitePlatform;
  readonly initialBridge?: AppetiteBridge;
  readonly children: React.ReactNode;
}

export const AppetiteThemeProvider: React.FC<AppetiteThemeProviderProps> = ({
  theme: controlledTheme,
  onThemeChange,
  initialPlatform,
  initialBridge = "brand",
  children
}) => {
  const [internalTheme, setInternalTheme] = useState<AppetiteThemeMode>(controlledTheme ?? "light");
  const [platform, setPlatform] = useState<AppetitePlatform>(() => initialPlatform ?? detectInitialPlatform());
  const [bridge, setBridge] = useState<AppetiteBridge>(initialBridge);
  const [isDuoWide, setIsDuoWide] = useState<boolean>(() =>
    typeof window !== "undefined" ? window.innerWidth >= 840 : false
  );

  const activeTheme = controlledTheme ?? internalTheme;

  const setTheme = (next: AppetiteThemeMode) => {
    setInternalTheme(next);
    onThemeChange?.(next);
  };

  useEffect(() => {
    if (typeof window === "undefined") return;
    const onResize = () => setIsDuoWide(window.innerWidth >= 840);
    window.addEventListener("resize", onResize);
    return () => window.removeEventListener("resize", onResize);
  }, []);

  useEffect(() => {
    if (typeof document === "undefined") return;
    const el = document.documentElement;
    el.setAttribute("data-theme", activeTheme);
    el.classList.toggle("dark", activeTheme === "dark");
    const platformAttr =
      platform === "android"
        ? "android"
        : isDuoWide
          ? "ios-duo-inner"
          : "ios-md";
    el.setAttribute("data-platform", platformAttr);
    el.setAttribute("data-bridge", bridge);
  }, [activeTheme, platform, bridge, isDuoWide]);

  const value = useMemo<AppetiteThemeContextValue>(
    () => ({
      theme: activeTheme,
      platform,
      bridge,
      isDuoWide,
      setTheme,
      setPlatform,
      setBridge,
      togglePlatform: () => {
        triggerAppetiteHaptic("selection");
        setPlatform((p) => (p === "ios" ? "android" : "ios"));
      },
      toggleBridge: () => {
        triggerAppetiteHaptic("selection");
        setBridge((b) => (b === "brand" ? "native" : "brand"));
      },
      minTouchPx: platform === "android" ? 48 : 44
    }),
    [activeTheme, platform, bridge, isDuoWide]
  );

  return <AppetiteThemeContext.Provider value={value}>{children}</AppetiteThemeContext.Provider>;
};

export function useAppetiteTheme(): AppetiteThemeContextValue {
  return useContext(AppetiteThemeContext);
}
