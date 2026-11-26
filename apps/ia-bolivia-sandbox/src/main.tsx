import React from "react";
import ReactDOM from "react-dom/client";
import { ShareQrBoliviaWorkspace } from "@zensy/share-qr-ui";

const apiBase = (import.meta as unknown as { env?: Record<string, string> }).env
  ?.VITE_BOLIVIA_API_BASE;

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <ShareQrBoliviaWorkspace apiBaseUrl={apiBase} />
  </React.StrictMode>
);
