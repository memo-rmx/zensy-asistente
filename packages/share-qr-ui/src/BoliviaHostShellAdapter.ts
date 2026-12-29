export type BoliviaHostShellKind =
  | "sandbox"
  | "zensy_app_v1"
  | "zensy_app_v2"
  | "standalone_capacitor";

export interface ZensyHostUserContext {
  userId?: string;
  displayName?: string;
  email?: string;
  nit?: string;
  city?: "SCZ" | "LPZ" | "CBBA" | "TJA" | "CHQ" | "ORU" | "PTS" | "BEN" | "PND";
}

export interface NativeShareIntentPayload {
  rawText?: string;
  qrPayload?: string;
  source?: "CAPACITOR_ACTION_SEND" | "IOS_SHARE_EXTENSION" | "PWA_SHARE_TARGET" | "QUERY_PARAM";
}

export interface ZensyCheckoutOrderIntent {
  originCardKind:
    | "BASKET_PLAN"
    | "MEAL_BUDGET_PLAN"
    | "LIFESTYLE_CONCIERGE"
    | "HOME_REPAIR_DIAGNOSIS"
    | "DIRECT_MERCHANT_ORDER"
    | "OFFICE_PENSION_ORDER"
    | "BEVERAGE_DELIVERY_OPTIMIZER"
    | "HIPERVALE_OPT"
    | "WHATSAPP_QR_VERIFIED";
  titleEs: string;
  merchantId: string;
  merchantDisplayName: string;
  amountBobMinor: number;
  itemsSummaryEs?: string;
}

/**
 * Dual-Shell Host Adapter (`zensy-dual-shell-ui`) enabling `@zensy/share-qr-ui`
 * to mount seamlessly across Standalone Web Sandbox, Zensy App 1.x (`HomeContent` /
 * `AdditionalServices`), Zensy App 2.0 Redesign (Zensy Glass kit), and Standalone Capacitor
 * without importing any host router, Redux/Zustand store, or auth singleton directly.
 */
export interface BoliviaHostShellAdapter {
  readonly shellKind: BoliviaHostShellKind;
  getAuthToken(): Promise<string | null>;
  getHostUser(): ZensyHostUserContext | null;
  openNativeZensyPayment(opts: {
    signedDeepLinkUrl: string;
    emvcoQrPayload: string;
    amountBobMinor: number;
    merchantLegalName: string;
  }): Promise<{ launchedNativeApp: boolean }>;
  subscribeNativeShareIntent(handler: (intent: NativeShareIntentPayload) => void): () => void;
}

export function createDefaultBrowserHostShellAdapter(
  shellKind: BoliviaHostShellKind = "sandbox"
): BoliviaHostShellAdapter {
  return {
    shellKind,
    async getAuthToken(): Promise<string | null> {
      if (typeof window === "undefined") return null;
      try {
        const w = window as unknown as { __ZENSY_HOST_TOKEN__?: string };
        return typeof w.__ZENSY_HOST_TOKEN__ === "string" && w.__ZENSY_HOST_TOKEN__.length > 8
          ? w.__ZENSY_HOST_TOKEN__
          : null;
      } catch {
        return null;
      }
    },
    getHostUser(): ZensyHostUserContext | null {
      if (typeof window === "undefined") return null;
      try {
        const w = window as unknown as { __ZENSY_HOST_USER__?: ZensyHostUserContext };
        return w.__ZENSY_HOST_USER__ ?? null;
      } catch {
        return null;
      }
    },
    async openNativeZensyPayment(opts): Promise<{ launchedNativeApp: boolean }> {
      if (typeof window === "undefined") return { launchedNativeApp: false };
      if (navigator.clipboard?.writeText) {
        void navigator.clipboard.writeText(opts.signedDeepLinkUrl).catch(() => {});
      }
      const isCapacitor =
        typeof (window as unknown as { Capacitor?: unknown }).Capacitor !== "undefined";
      if (isCapacitor && opts.signedDeepLinkUrl.startsWith("zensy://")) {
        window.location.href = opts.signedDeepLinkUrl;
        return { launchedNativeApp: true };
      }
      return { launchedNativeApp: false };
    },
    subscribeNativeShareIntent(handler): () => void {
      if (typeof window === "undefined") return () => {};
      // 1) Check PWA Web Share Target / query parameters on mount
      try {
        const params = new URLSearchParams(window.location.search);
        const sharedQr = params.get("sharedQr")?.trim();
        const sharedText = params.get("sharedText")?.trim() || params.get("text")?.trim();
        if (sharedQr || sharedText) {
          window.setTimeout(() => {
            handler({
              qrPayload: sharedQr || undefined,
              rawText: sharedText || undefined,
              source: sharedQr ? "QUERY_PARAM" : "PWA_SHARE_TARGET"
            });
          }, 120);
        }
      } catch {
        // ignore URL parse error
      }
      // 2) Listen for Capacitor ACTION_SEND / iOS Share Extension bridge events
      const onEvent = (ev: Event) => {
        const detail = (ev as CustomEvent<NativeShareIntentPayload>).detail;
        if (detail && (detail.qrPayload || detail.rawText)) {
          handler({
            qrPayload: detail.qrPayload,
            rawText: detail.rawText,
            source: detail.source ?? "CAPACITOR_ACTION_SEND"
          });
        }
      };
      window.addEventListener("zensy:bolivia-share-intent", onEvent);
      return () => window.removeEventListener("zensy:bolivia-share-intent", onEvent);
    }
  };
}
