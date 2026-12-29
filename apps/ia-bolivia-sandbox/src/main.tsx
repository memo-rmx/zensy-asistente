import React, { Suspense, useCallback, useEffect, useState } from "react";
import ReactDOM from "react-dom/client";
import "@zensy/share-qr-ui/appetite.css";
import { AppetiteThemeProvider } from "@zensy/share-qr-ui/appetite";
import { CorpGoogleAuthGate, CorpVerifiedTopBar } from "./CorpGoogleAuthGate";
import {
  CorpSsoStatus,
  DEFAULT_CORP_ALLOWED_DOMAIN,
  fetchCorpSsoStatus,
  isForcedAuthGateQuery,
  isLoopbackHost,
  signOutCorpSession
} from "./corpSsoClient";

const LazyConsumerApp = React.lazy(() => import("@zensy/share-qr-ui/consumer"));
const LazyBoardDirectorioApp = React.lazy(() => import("@zensy/share-qr-ui/directorio"));
const LazyLabWorkspace = React.lazy(() =>
  import("@zensy/share-qr-ui/lab").then((m) => ({ default: m.ShareQrBoliviaWorkspace }))
);

const apiBase = (import.meta as unknown as { env?: Record<string, string> }).env
  ?.VITE_BOLIVIA_API_BASE;

function isDirectorioRoute(): boolean {
  if (typeof window === "undefined") return false;
  const path = window.location.pathname.toLowerCase();
  return path === "/directorio" || path.startsWith("/directorio/");
}

function isLabRoute(): boolean {
  if (typeof window === "undefined") return false;
  if (isDirectorioRoute()) return false;
  const path = window.location.pathname.toLowerCase();
  const params = new URLSearchParams(window.location.search);
  return (
    path === "/lab" ||
    path.startsWith("/lab/") ||
    params.get("view")?.toLowerCase() === "lab"
  );
}

const LoadingFallback: React.FC = () => (
  <main
    style={{
      minHeight: "100vh",
      display: "flex",
      alignItems: "center",
      justifyContent: "center",
      fontFamily: "system-ui, -apple-system, sans-serif",
      backgroundColor: "#F4F7FA",
      color: "#0F172A",
      fontSize: "15px",
      fontWeight: 600
    }}
  >
    Cargando Zensy Asistente Bolivia...
  </main>
);

const CorpSsoShell: React.FC = () => {
  const loopback = isLoopbackHost();
  const forceGate = isForcedAuthGateQuery();
  const failClosedByHost = !loopback || forceGate;

  const [checking, setChecking] = useState<boolean>(failClosedByHost);
  const [status, setStatus] = useState<CorpSsoStatus | null>(null);
  const [bootError, setBootError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    void (async () => {
      const serverStatus = await fetchCorpSsoStatus(apiBase);
      if (cancelled) return;
      if (serverStatus) {
        setStatus(serverStatus);
        setBootError(null);
      } else if (failClosedByHost) {
        setStatus({
          required: true,
          authenticated: false,
          allowedDomain: DEFAULT_CORP_ALLOWED_DOMAIN,
          email: null,
          displayName: null,
          photoUrl: null,
          firebaseConfig: null
        });
        if (!forceGate) {
          setBootError(
            "No se pudo verificar la sesión corporativa con el servidor. Recarga la página."
          );
        }
      }
      setChecking(false);
    })();
    return () => {
      cancelled = true;
    };
  }, [failClosedByHost, forceGate]);

  const handleAuthenticated = useCallback((verified: CorpSsoStatus) => {
    setBootError(null);
    setStatus(verified);
  }, []);

  const handleSignOut = useCallback(() => {
    void (async () => {
      await signOutCorpSession(apiBase);
      setStatus((prev) => ({
        required: true,
        authenticated: false,
        allowedDomain: prev?.allowedDomain ?? DEFAULT_CORP_ALLOWED_DOMAIN,
        email: null,
        displayName: null,
        photoUrl: null,
        firebaseConfig: prev?.firebaseConfig ?? null
      }));
    })();
  }, []);

  if (checking) {
    return (
      <CorpGoogleAuthGate
        allowedDomain={status?.allowedDomain ?? DEFAULT_CORP_ALLOWED_DOMAIN}
        firebaseConfig={status?.firebaseConfig ?? null}
        apiBaseUrl={apiBase}
        checkingMessage="Verificando sesión corporativa (@9corps.com)…"
        onAuthenticated={handleAuthenticated}
      />
    );
  }

  const mustGate =
    forceGate ||
    Boolean(status?.required && !status.authenticated) ||
    (!loopback && !status?.authenticated);

  if (mustGate) {
    return (
      <CorpGoogleAuthGate
        allowedDomain={status?.allowedDomain ?? DEFAULT_CORP_ALLOWED_DOMAIN}
        firebaseConfig={status?.firebaseConfig ?? null}
        apiBaseUrl={apiBase}
        errorMessage={bootError}
        onAuthenticated={handleAuthenticated}
      />
    );
  }

  return (
    <>
      {status?.required && status.authenticated && status.email && (
        <CorpVerifiedTopBar
          email={status.email}
          allowedDomain={status.allowedDomain}
          onSignOut={handleSignOut}
        />
      )}
      <Suspense fallback={<LoadingFallback />}>
        {isDirectorioRoute() ? (
          <LazyBoardDirectorioApp
            apiBaseUrl={apiBase}
            corpUser={{
              email: status?.email,
              displayName: status?.displayName,
              photoUrl: status?.photoUrl
            }}
          />
        ) : isLabRoute() ? (
          <LazyLabWorkspace apiBaseUrl={apiBase} />
        ) : (
          <LazyConsumerApp apiBaseUrl={apiBase} />
        )}
      </Suspense>
    </>
  );
};

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <AppetiteThemeProvider>
      <CorpSsoShell />
    </AppetiteThemeProvider>
  </React.StrictMode>
);
