import React, { Suspense } from "react";
import ReactDOM from "react-dom/client";

const LazyConsumerApp = React.lazy(() => import("@zensy/share-qr-ui/consumer"));
const LazyLabWorkspace = React.lazy(() =>
  import("@zensy/share-qr-ui/lab").then((m) => ({ default: m.ShareQrBoliviaWorkspace }))
);

const apiBase = (import.meta as unknown as { env?: Record<string, string> }).env
  ?.VITE_BOLIVIA_API_BASE;

function isLabRoute(): boolean {
  if (typeof window === "undefined") return false;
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

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <Suspense fallback={<LoadingFallback />}>
      {isLabRoute() ? (
        <LazyLabWorkspace apiBaseUrl={apiBase} />
      ) : (
        <LazyConsumerApp apiBaseUrl={apiBase} />
      )}
    </Suspense>
  </React.StrictMode>
);
