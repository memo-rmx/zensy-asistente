import React, { Suspense, useCallback, useEffect, useMemo, useState } from "react";
import type { HipervaleLineUi } from "./HipervaleWowModal";
import ZensyAgenticChatScreen, { type AgentChatColors, type AgentChatMessage } from "./ZensyAgenticChatScreen";
import { AppetiteAmbientCanvas, useAppetiteTheme } from "./appetite";

const LazyHipervaleWowModal = React.lazy(() => import("./HipervaleWowModal"));

export interface BoardDirectorioAppProps {
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  corpUser?: {
    email?: string | null;
    displayName?: string | null;
    photoUrl?: string | null;
  };
}

type BoliviaCity = "SCZ" | "LPZ" | "CBBA" | "TJA" | "CHQ" | "ORU" | "PTS" | "BEN" | "PND";

function boardColorsForTheme(
  theme: "light" | "dark" | "sunlight",
  isGlass: boolean,
  isNative: boolean
): AgentChatColors {
  if (theme === "sunlight") {
    return {
      bg: "#FFFFFF",
      panel: "#FFFFFF",
      solidMoneyBg: "#FFFFFF",
      subtleBg: "#F5F5F5",
      text: "#000000",
      muted: "#1A1A1A",
      border: "#000000",
      borderWidth: "2px",
      accent: "#000000",
      accentText: "#FFFFFF",
      okBg: "#E6F4EA",
      okText: "#003D18",
      warnBg: "#FFF4CC",
      warnText: "#4A2E00",
      dangerBg: "#FCE8E6",
      dangerText: "#6E0000"
    };
  }
  if (theme === "dark") {
    return {
      bg: "#090B14",
      panel: isGlass ? "rgba(21, 24, 42, 0.56)" : "#141827",
      solidMoneyBg: isGlass ? "rgba(28, 32, 54, 0.72)" : "#1A1F33",
      subtleBg: isGlass ? "rgba(22, 26, 46, 0.64)" : "#161B2E",
      text: "#F8FAFC",
      muted: "#CBD5E1",
      border: isGlass ? "rgba(255, 255, 255, 0.22)" : "#2E3650",
      borderWidth: "1px",
      accent: isNative ? "#60A5FA" : "#FF3B8D",
      accentText: "#090B14",
      okBg: "#064E3B",
      okText: "#A7F3D0",
      warnBg: "#78350F",
      warnText: "#FDE68A",
      dangerBg: "#7F1D1D",
      dangerText: "#FECACA"
    };
  }
  return {
    bg: "#F2F4F9",
    panel: isGlass ? "rgba(255, 255, 255, 0.58)" : "#FFFFFF",
    solidMoneyBg: isGlass ? "rgba(255, 255, 255, 0.76)" : "#F8F5FA",
    subtleBg: isGlass ? "rgba(241, 243, 250, 0.66)" : "#F3EFF7",
    text: "#0E0E12",
    muted: "#434654",
    border: isGlass ? "rgba(148, 163, 184, 0.36)" : "#D8D2E1",
    borderWidth: "1px",
    accent: isNative ? "#155DFC" : "#B00048",
    accentText: "#FFFFFF",
    okBg: "#DCFCE7",
    okText: "#065F46",
    warnBg: "#FEF3C7",
    warnText: "#78350F",
    dangerBg: "#FEE2E2",
    dangerText: "#991B1B"
  };
}

/**
 * Hermetic Board Showroom Shell (`/directorio`).
 * Intentionally NEVER imports the 5-tab consumer dashboard or the `/lab` QA/MLOps console.
 * All navigation attempts away from `/directorio` are pinned back in-place.
 */
export const BoardDirectorioApp: React.FC<BoardDirectorioAppProps> = ({
  apiBaseUrl,
  sandboxBearerToken,
  corpUser
}) => {
  const [city, setCity] = useState<BoliviaCity>("SCZ");
  const [messages, setMessages] = useState<AgentChatMessage[]>([]);
  const [activePerks, setActivePerks] = useState<string[]>([]);
  const [viewportWidth, setViewportWidth] = useState<number>(() =>
    typeof window !== "undefined" ? window.innerWidth : 1280
  );

  // Inline Hipervale Code 128B Modal (stays strictly inside /directorio)
  const [hipervaleOpen, setHipervaleOpen] = useState(false);
  const [hipervaleLines, setHipervaleLines] = useState<HipervaleLineUi[]>([]);
  const [hipervaleTab, setHipervaleTab] = useState<"optimize" | "issue" | "series">("optimize");
  const [hipervaleFaceBob, setHipervaleFaceBob] = useState<number | undefined>(undefined);
  const [hipervaleTotalMinor, setHipervaleTotalMinor] = useState<number | undefined>(undefined);

  const { platform, theme, bridge } = useAppetiteTheme();
  const isGlass = platform === "ios" && theme !== "sunlight";
  const isNative = bridge === "native";
  const isMobile = viewportWidth < 760;

  const colors = useMemo(() => boardColorsForTheme(theme, isGlass, isNative), [theme, isGlass, isNative]);

  useEffect(() => {
    if (typeof window === "undefined") return;
    const onResize = () => setViewportWidth(window.innerWidth);
    const pinDirectorio = () => {
      try {
        if (!window.location.pathname.toLowerCase().startsWith("/directorio")) {
          window.history.replaceState({}, "", `/directorio${window.location.search}`);
        }
      } catch {
        // ignore
      }
    };
    pinDirectorio();
    window.addEventListener("resize", onResize);
    window.addEventListener("popstate", pinDirectorio);
    return () => {
      window.removeEventListener("resize", onResize);
      window.removeEventListener("popstate", pinDirectorio);
    };
  }, []);

  const refreshBoardBalance = useCallback(async () => {
    // Board showroom never exposes synthetic wallet balance numbers
  }, []);

  const openHipervaleInline = useCallback(
    (
      lines: HipervaleLineUi[],
      tab: "optimize" | "issue" | "series" = "optimize",
      faceBob?: number,
      basketTotalMinor?: number
    ) => {
      setHipervaleLines(lines);
      setHipervaleTab(tab);
      setHipervaleFaceBob(faceBob);
      setHipervaleTotalMinor(basketTotalMinor);
      setHipervaleOpen(true);
    },
    []
  );

  return (
    <div
      data-testid="zensy-board-directorio-root"
      style={{
        position: "relative",
        minHeight: "100vh",
        width: "100%",
        maxWidth: "100vw",
        overflowX: "hidden",
        backgroundColor: colors.bg,
        color: colors.text,
        fontFamily: "var(--ap-font-body, 'Inter', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif)",
        lineHeight: 1.5,
        boxSizing: "border-box"
      }}
    >
      <AppetiteAmbientCanvas />
      <style>{`
        *, *::before, *::after { box-sizing: border-box; }
        button:focus-visible, a:focus-visible, input:focus-visible, select:focus-visible, summary:focus-visible {
          outline: 3px solid ${colors.accent};
          outline-offset: 2px;
        }
      `}</style>
      <div style={{ position: "relative", zIndex: 1 }}>
        <ZensyAgenticChatScreen
          city={city}
          onChangeCity={(next) => setCity(next)}
          availableMinor={null}
          messages={messages}
          onMessagesChange={setMessages}
          activePerks={activePerks}
          onActivePerksChange={setActivePerks}
          zenMode={true}
          lockedBoardMode={true}
          corpUser={corpUser}
          onToggleZenMode={() => {}}
          onExitToDashboard={() => {}}
          onOpenHipervale={openHipervaleInline}
          onOpenPharmacySearch={() => {}}
          onOpenVaultQrs={() => {}}
          onRefreshState={refreshBoardBalance}
          isMobile={isMobile}
          colors={colors}
          apiBaseUrl={apiBaseUrl}
          sandboxBearerToken={sandboxBearerToken}
        />
      </div>

      {hipervaleOpen && (
        <Suspense fallback={null}>
          <LazyHipervaleWowModal
            open={hipervaleOpen}
            onClose={() => setHipervaleOpen(false)}
            city={city}
            cityLabel={city}
            initialLines={hipervaleLines}
            initialTab={hipervaleTab}
            initialFaceBob={hipervaleFaceBob}
            initialBasketTotalMinor={hipervaleTotalMinor}
            colors={colors}
            apiBaseUrl={apiBaseUrl}
            sandboxBearerToken={sandboxBearerToken}
            isMobile={isMobile}
          />
        </Suspense>
      )}
    </div>
  );
};

export default BoardDirectorioApp;
