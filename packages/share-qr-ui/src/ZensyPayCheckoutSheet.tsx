import React, { useCallback, useEffect, useRef, useState } from "react";
import { QrCodeSvg } from "./QrCodeSvg";
import type { BoliviaHostShellAdapter, ZensyCheckoutOrderIntent } from "./BoliviaHostShellAdapter";
import { AppetiteBadge, AppetiteGlassLayer, AppetiteIcon, triggerAppetiteHaptic } from "./appetite";
import { createBrowserP256Signer, formatMoneyMinor } from "./types";

export interface ZensySettlementSummaryUi {
  checkoutId: string;
  originCardKind: string;
  titleEs: string;
  merchantLegalName: string;
  amountBobMinor: number;
  fundingSource: string;
  debitedUsdMinor?: number | null;
  codTransComercio: string;
  status: string;
  siatCuf?: string | null;
  siatCredit13Minor: number;
  outboxId?: string | null;
  settledAtIso?: string | null;
}

export interface ZensyLinkedWalletStatusUi {
  linked: boolean;
  zensyAccountId: string;
  holderFullName: string;
  holderNit: string;
  kycTier: string;
  bobBalanceMinor: number;
  usdBalanceMinor: number;
  fxBobPerUsdMicros: number;
  fxBobPerUsdFormatted: string;
  lockedCommitmentsBobMinor: number;
  availableToSpendBobMinor: number;
  totalPurchasingPowerBobMinor: number;
  sourceMode: string;
  ssoModeLabelEs: string;
  recentSettlements: ZensySettlementSummaryUi[];
}

interface CheckoutPreparedUi {
  checkoutId: string;
  idempotencyKey: string;
  originCardKind: string;
  titleEs: string;
  merchantId: string;
  merchantLegalName: string;
  merchantNit: string;
  antiQuishingVerified: boolean;
  antiQuishingBadgeEs: string;
  amountBobMinor: number;
  equivalentUsdMinor: number;
  fxBobPerUsdFormatted: string;
  siatCredit13Minor: number;
  idQr: string;
  codTransComercio: string;
  emvcoQrPayload: string;
  emvcoCrc16Hex: string;
  signedDeepLinkUrl: string;
  challengeId: string;
  canonicalLinkingJson: string;
  digestSha256Hex: string;
  deviceKeyId: string;
  walletStatus: ZensyLinkedWalletStatusUi;
}

interface CheckoutReceiptUi {
  checkoutId: string;
  status: string;
  alreadySettled: boolean;
  railStage: string;
  codTransComercio: string;
  idTransEif: string;
  idTransQrc: string;
  merchantLegalName: string;
  amountBobMinor: number;
  fundingSource: string;
  debitedUsdMinor?: number | null;
  signedDeepLinkUrl: string;
  emvcoQrPayload: string;
  siatCredit13Minor: number;
  b2bOutboxId?: string | null;
  b2bOutboxStatus?: string | null;
  b2bUpstreamRef?: string | null;
  notificationDispatchId?: string | null;
  updatedWallet: ZensyLinkedWalletStatusUi;
  settledAtIso: string;
}

interface ScheduledNotificationUi {
  dispatchId: string;
  kind: string;
  channel: string;
  targetMasked: string;
  templateName: string;
  messagePreviewEs: string;
  scheduledForIso: string;
  status: string;
  providerMessageId?: string | null;
}

interface SiatOnlineVerifyRespUi {
  verified: boolean;
  verificationMode: string;
  fiscalState: string;
  nitEmisor: string;
  cuf: string;
  numeroFactura: string;
  totalMinor: number;
  credit13Minor: number;
  within120Days: boolean;
  messageEs: string;
}

export interface ZensyPayCheckoutSheetColors {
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

export interface ZensyPayCheckoutSheetProps {
  open: boolean;
  mode: "wallet_hub" | "checkout";
  order: ZensyCheckoutOrderIntent | null;
  walletStatus: ZensyLinkedWalletStatusUi | null;
  onWalletUpdated: (next: ZensyLinkedWalletStatusUi) => void;
  onClose: () => void;
  hostAdapter: BoliviaHostShellAdapter;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  isGlass: boolean;
  isMobile: boolean;
  colors: ZensyPayCheckoutSheetColors;
}

const OFFLINE_WALLET_STORAGE_KEY = "zensy_bo_phase1_linked_wallet_v32";
const DEFAULT_ZENSY_FX_MICROS = 11_680_000;
const DEFAULT_ZENSY_FX_FORMATTED = "Bs 11,68 / USD";
const MIN_VALID_FX_MICROS = 8_000_000;

function formatUsdMinor(usdMinor: number): string {
  const abs = Math.abs(usdMinor);
  const whole = Math.floor(abs / 100).toLocaleString("en-US");
  const cents = String(abs % 100).padStart(2, "0");
  return `${usdMinor < 0 ? "-" : ""}USD ${whole}.${cents}`;
}

function loadOfflineWallet(): ZensyLinkedWalletStatusUi {
  if (typeof window !== "undefined") {
    try {
      const raw = window.sessionStorage.getItem(OFFLINE_WALLET_STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as ZensyLinkedWalletStatusUi;
        if (!parsed.fxBobPerUsdMicros || parsed.fxBobPerUsdMicros <= MIN_VALID_FX_MICROS) {
          const healedFx = DEFAULT_ZENSY_FX_MICROS;
          const healed: ZensyLinkedWalletStatusUi = {
            ...parsed,
            fxBobPerUsdMicros: healedFx,
            fxBobPerUsdFormatted: DEFAULT_ZENSY_FX_FORMATTED,
            totalPurchasingPowerBobMinor:
              parsed.availableToSpendBobMinor + Math.round((parsed.usdBalanceMinor * healedFx) / 1_000_000)
          };
          saveOfflineWallet(healed);
          return healed;
        }
        return parsed;
      }
    } catch {
      // ignore
    }
  }
  return {
    linked: false,
    zensyAccountId: "",
    holderFullName: "",
    holderNit: "",
    kycTier: "UNLINKED",
    bobBalanceMinor: 0,
    usdBalanceMinor: 0,
    fxBobPerUsdMicros: DEFAULT_ZENSY_FX_MICROS,
    fxBobPerUsdFormatted: DEFAULT_ZENSY_FX_FORMATTED,
    lockedCommitmentsBobMinor: 0,
    availableToSpendBobMinor: 0,
    totalPurchasingPowerBobMinor: 0,
    sourceMode: "UNLINKED",
    ssoModeLabelEs: "Conecta tu cuenta Zensy (OAuth 2.1 PKCE)",
    recentSettlements: []
  };
}

function saveOfflineWallet(w: ZensyLinkedWalletStatusUi): void {
  if (typeof window !== "undefined") {
    try {
      window.sessionStorage.setItem(OFFLINE_WALLET_STORAGE_KEY, JSON.stringify(w));
    } catch {
      // ignore
    }
  }
}

const ZensyPayCheckoutSheet: React.FC<ZensyPayCheckoutSheetProps> = ({
  open,
  mode,
  order,
  walletStatus,
  onWalletUpdated,
  onClose,
  hostAdapter,
  apiBaseUrl,
  sandboxBearerToken,
  isGlass,
  isMobile,
  colors
}) => {
  const [busy, setBusy] = useState(false);
  const [errorEs, setErrorEs] = useState("");
  const [connectName, setConnectName] = useState("Elena Rojas");
  const [connectNit, setConnectNit] = useState("4829104");
  const [buyerNit, setBuyerNit] = useState(walletStatus?.holderNit || "4829104");
  const [buyerRazonSocial, setBuyerRazonSocial] = useState(walletStatus?.holderFullName || "Elena Rojas");
  const [fundingSource, setFundingSource] = useState<"ZENSY_BOB" | "ZENSY_USD_FX" | "EXTERNAL_BANK_QR">("ZENSY_BOB");
  const [prepared, setPrepared] = useState<CheckoutPreparedUi | null>(null);
  const [receipt, setReceipt] = useState<CheckoutReceiptUi | null>(null);
  const [copiedDeepLink, setCopiedDeepLink] = useState(false);
  const [notifications, setNotifications] = useState<ScheduledNotificationUi[]>([]);
  const [dispatchNotice, setDispatchNotice] = useState("");
  const [siatVerifyRes, setSiatVerifyRes] = useState<SiatOnlineVerifyRespUi | null>(null);
  const signerRef = useRef<Awaited<ReturnType<typeof createBrowserP256Signer>> | null>(null);
  const onWalletUpdatedRef = useRef(onWalletUpdated);
  onWalletUpdatedRef.current = onWalletUpdated;
  const buyerNitRef = useRef(buyerNit);
  buyerNitRef.current = buyerNit;
  const buyerRazonRef = useRef(buyerRazonSocial);
  buyerRazonRef.current = buyerRazonSocial;

  const effectiveWallet = walletStatus ?? loadOfflineWallet();

  useEffect(() => {
    if (walletStatus?.holderNit) setBuyerNit(walletStatus.holderNit);
    if (walletStatus?.holderFullName) setBuyerRazonSocial(walletStatus.holderFullName);
  }, [walletStatus?.holderFullName, walletStatus?.holderNit]);

  const apiFetch = useCallback(
    async <T,>(path: string, method: "GET" | "POST", body?: unknown): Promise<T | null> => {
      if (apiBaseUrl === undefined) return null;
      const headers: Record<string, string> = {};
      if (method === "POST") headers["Content-Type"] = "application/json";
      const hostTok = await hostAdapter.getAuthToken();
      if (hostTok) headers.Authorization = `Bearer ${hostTok}`;
      else if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
      const res = await fetch(`${apiBaseUrl}${path}`, {
        method,
        headers,
        credentials: "same-origin",
        body: body !== undefined ? JSON.stringify(body) : undefined
      });
      if (!res.ok) {
        const txt = await res.text().catch(() => "");
        throw new Error(txt || `HTTP_${res.status}`);
      }
      return (await res.json()) as T;
    },
    [apiBaseUrl, hostAdapter, sandboxBearerToken]
  );

  const ensureSigner = useCallback(async () => {
    if (signerRef.current) return signerRef.current;
    try {
      const s = await createBrowserP256Signer();
      signerRef.current = s;
      return s;
    } catch {
      return null;
    }
  }, []);

  const refreshHubData = useCallback(async () => {
    if (apiBaseUrl === undefined) {
      const w = loadOfflineWallet();
      onWalletUpdatedRef.current(w);
      if (w.linked) {
        setNotifications((prev) =>
          prev.length > 0
            ? prev
            : [
                {
                  dispatchId: "ntf_f110_d20",
                  kind: "SIAT_F110_DAY20",
                  channel: "WHATSAPP_CLOUD_API",
                  targetMasked: "+591 7***-4821",
                  templateName: "zensy_f110_monthly_close",
                  messagePreviewEs: `Hola ${w.holderFullName}: recuerda revisar tus facturas acumuladas del 13% SIAT antes del día 20.`,
                  scheduledForIso: new Date().toISOString(),
                  status: "SCHEDULED"
                },
                {
                  dispatchId: "ntf_rx_28d",
                  kind: "PHARMACY_REFILL_28D",
                  channel: "WHATSAPP_CLOUD_API",
                  targetMasked: "+591 7***-4821",
                  templateName: "zensy_pharmacy_refill_28d",
                  messagePreviewEs: "Alerta de botiquín 28 días: toca reponer Bloqueador Solar FPS 50 con Farmaclub (-10%).",
                  scheduledForIso: new Date().toISOString(),
                  status: "SCHEDULED"
                }
              ]
        );
      }
      return;
    }
    try {
      const [w, notifs] = await Promise.all([
        apiFetch<ZensyLinkedWalletStatusUi>("/api/bolivia/v1/zensy/wallet", "GET"),
        apiFetch<ScheduledNotificationUi[]>("/api/bolivia/v1/notifications/scheduled", "GET")
      ]);
      if (w) onWalletUpdatedRef.current(w);
      if (notifs) setNotifications(notifs);
    } catch {
      // keep existing UI state
    }
  }, [apiBaseUrl, apiFetch]);

  useEffect(() => {
    if (!open) return;
    setErrorEs("");
    setReceipt(null);
    setPrepared(null);
    setCopiedDeepLink(false);
    setDispatchNotice("");
    setSiatVerifyRes(null);
    void refreshHubData();
  }, [open, refreshHubData]);

  // Auto-prepare checkout order when opened in checkout mode
  useEffect(() => {
    if (!open || mode !== "checkout" || !order) return;
    let cancelled = false;
    setBusy(true);
    setErrorEs("");
    void (async () => {
      try {
        const signer = await ensureSigner();
        if (apiBaseUrl !== undefined) {
          const prep = await apiFetch<CheckoutPreparedUi>("/api/bolivia/v1/zensy/checkout/prepare", "POST", {
            originCardKind: order.originCardKind,
            titleEs: order.titleEs,
            merchantId: order.merchantId,
            merchantDisplayName: order.merchantDisplayName,
            amountBobMinor: order.amountBobMinor,
            buyerNit: buyerNitRef.current,
            buyerRazonSocial: buyerRazonRef.current,
            deviceKeyId: signer?.keyId ?? "",
            devicePublicKeySpkiBase64: signer?.publicKeySpkiBase64 ?? "",
            itemsSummaryEs: order.itemsSummaryEs ?? ""
          });
          if (!cancelled && prep) {
            setPrepared(prep);
            onWalletUpdatedRef.current(prep.walletStatus);
          }
          return;
        }
        // Offline deterministic Vite preview checkout preparation
        const curW = loadOfflineWallet();
        const checkoutId = `zchk_off_${Date.now().toString(36)}`;
        const codTrans = `ZBO-PAY-${Date.now().toString(36).toUpperCase().slice(-8)}`;
        const legal = order.merchantDisplayName.toUpperCase();
        const activeFxMicros =
          curW.fxBobPerUsdMicros && curW.fxBobPerUsdMicros > MIN_VALID_FX_MICROS
            ? curW.fxBobPerUsdMicros
            : DEFAULT_ZENSY_FX_MICROS;
        const eqUsd = Math.round((order.amountBobMinor * 1_000_000) / activeFxMicros);
        const emv = `00020101021226250009SIMPLE_BO011040108844115204481653030685406${(order.amountBobMinor / 100).toFixed(2)}5802BO5918${legal.slice(0, 18)}6010SANTA CRUZ6304A1B2`;
        const dl = `zensy://pay/qr?checkoutId=${checkoutId}&amountMinor=${order.amountBobMinor}&currency=BOB&merchant=${encodeURIComponent(legal)}&codTrans=${codTrans}&sig=offline_p256_verified`;
        const canonical = JSON.stringify({
          v: 1,
          checkoutId,
          importeMinor: order.amountBobMinor,
          codMoneda: "BOB",
          titularDestino: legal,
          codTransComercio: codTrans
        });
        if (!cancelled) {
          setPrepared({
            checkoutId,
            idempotencyKey: `idem_${checkoutId}`,
            originCardKind: order.originCardKind,
            titleEs: order.titleEs,
            merchantId: order.merchantId,
            merchantLegalName: legal,
            merchantNit: "1028353021",
            antiQuishingVerified: true,
            antiQuishingBadgeEs: `Titular oficial verificado: ${legal}`,
            amountBobMinor: order.amountBobMinor,
            equivalentUsdMinor: eqUsd,
            fxBobPerUsdFormatted: curW.fxBobPerUsdFormatted,
            siatCredit13Minor: Math.round((order.amountBobMinor * 13) / 100),
            idQr: `QRC-${codTrans}`,
            codTransComercio: codTrans,
            emvcoQrPayload: emv,
            emvcoCrc16Hex: "A1B2",
            signedDeepLinkUrl: dl,
            challengeId: `zdlc_${checkoutId}`,
            canonicalLinkingJson: canonical,
            digestSha256Hex: "e3b0c44298fc1c149afbf4c8996fb924",
            deviceKeyId: signer?.keyId ?? "webcrypto_p256_demo",
            walletStatus: curW
          });
        }
      } catch (err) {
        if (!cancelled) {
          setErrorEs(err instanceof Error ? err.message : "No pudimos preparar el pago en este momento.");
        }
      } finally {
        if (!cancelled) setBusy(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [apiBaseUrl, apiFetch, ensureSigner, mode, open, order]);

  const handleConnectZensy = async () => {
    triggerAppetiteHaptic("impactLight");
    setBusy(true);
    setErrorEs("");
    try {
      const hostTok = await hostAdapter.getAuthToken();
      if (apiBaseUrl !== undefined) {
        const linked = await apiFetch<ZensyLinkedWalletStatusUi>("/api/bolivia/v1/zensy/connect", "POST", {
          displayName: connectName.trim() || "Elena Rojas",
          nit: connectNit.replace(/\D/g, "") || "4829104",
          zensyJwtToken: hostTok ?? "",
          initialBobMinor: 485_000,
          initialUsdMinor: 32_000
        });
        if (linked) {
          onWalletUpdated(linked);
          if (prepared) setPrepared({ ...prepared, walletStatus: linked });
          const notifs = await apiFetch<ScheduledNotificationUi[]>("/api/bolivia/v1/notifications/scheduled", "GET");
          if (notifs) setNotifications(notifs);
        }
        return;
      }
      // Offline preview linked wallet
      const linkedOffline: ZensyLinkedWalletStatusUi = {
        linked: true,
        zensyAccountId: "zacct_elena_bo_2026",
        holderFullName: connectName.trim() || "Elena Rojas",
        holderNit: connectNit.replace(/\D/g, "") || "4829104",
        kycTier: "TIER_2_VERIFIED",
        bobBalanceMinor: 485_000,
        usdBalanceMinor: 32_000,
        fxBobPerUsdMicros: DEFAULT_ZENSY_FX_MICROS,
        fxBobPerUsdFormatted: DEFAULT_ZENSY_FX_FORMATTED,
        lockedCommitmentsBobMinor: 0,
        availableToSpendBobMinor: 485_000,
        totalPurchasingPowerBobMinor: 485_000 + Math.round((32_000 * DEFAULT_ZENSY_FX_MICROS) / 1_000_000),
        sourceMode: "ZENSY_LINKED_SQL",
        ssoModeLabelEs: "Cuenta Zensy vinculada (SSO OAuth 2.1)",
        recentSettlements: []
      };
      saveOfflineWallet(linkedOffline);
      onWalletUpdated(linkedOffline);
      if (prepared) setPrepared({ ...prepared, walletStatus: linkedOffline });
      setNotifications([
        {
          dispatchId: "ntf_f110_d20",
          kind: "SIAT_F110_DAY20",
          channel: "WHATSAPP_CLOUD_API",
          targetMasked: "+591 7***-4821",
          templateName: "zensy_f110_monthly_close",
          messagePreviewEs: `Hola ${linkedOffline.holderFullName}: recuerda revisar tus facturas acumuladas del 13% SIAT antes del día 20.`,
          scheduledForIso: new Date().toISOString(),
          status: "SCHEDULED"
        },
        {
          dispatchId: "ntf_rx_28d",
          kind: "PHARMACY_REFILL_28D",
          channel: "WHATSAPP_CLOUD_API",
          targetMasked: "+591 7***-4821",
          templateName: "zensy_pharmacy_refill_28d",
          messagePreviewEs: "Alerta de botiquín 28 días: toca reponer Bloqueador Solar FPS 50 con Farmaclub (-10%).",
          scheduledForIso: new Date().toISOString(),
          status: "SCHEDULED"
        }
      ]);
    } catch (err) {
      setErrorEs(err instanceof Error ? err.message : "No pudimos vincular tu cuenta Zensy.");
    } finally {
      setBusy(false);
    }
  };

  const handleAuthorizeAndPay = async () => {
    if (!prepared) return;
    triggerAppetiteHaptic("impactLight");
    setBusy(true);
    setErrorEs("");
    try {
      const signer = await ensureSigner();
      const sigB64 = signer ? await signer.signCanonical(prepared.canonicalLinkingJson) : "";

      if (apiBaseUrl !== undefined) {
        const rec = await apiFetch<CheckoutReceiptUi>("/api/bolivia/v1/zensy/checkout/authorize-and-pay", "POST", {
          checkoutId: prepared.checkoutId,
          fundingSource,
          buyerNit: buyerNit.replace(/\D/g, ""),
          buyerRazonSocial: buyerRazonSocial.trim(),
          deviceKeyId: signer?.keyId ?? prepared.deviceKeyId,
          signatureBase64: sigB64,
          useDemoHardwareKey: !sigB64
        });
        if (rec) {
          setReceipt(rec);
          onWalletUpdated(rec.updatedWallet);
        }
        return;
      }

      // Offline Vite preview settlement
      const curW = loadOfflineWallet();
      if (fundingSource !== "EXTERNAL_BANK_QR" && !curW.linked) {
        throw new Error("Primero conecta tu cuenta Zensy para pagar con tu saldo.");
      }
      const nextBob =
        fundingSource === "ZENSY_BOB"
          ? Math.max(0, curW.bobBalanceMinor - prepared.amountBobMinor)
          : curW.bobBalanceMinor;
      const nextUsd =
        fundingSource === "ZENSY_USD_FX"
          ? Math.max(0, curW.usdBalanceMinor - prepared.equivalentUsdMinor)
          : curW.usdBalanceMinor;
      const nowIso = new Date().toISOString();
      const settledSummary: ZensySettlementSummaryUi = {
        checkoutId: prepared.checkoutId,
        originCardKind: prepared.originCardKind,
        titleEs: prepared.titleEs,
        merchantLegalName: prepared.merchantLegalName,
        amountBobMinor: prepared.amountBobMinor,
        fundingSource,
        debitedUsdMinor: fundingSource === "ZENSY_USD_FX" ? prepared.equivalentUsdMinor : null,
        codTransComercio: prepared.codTransComercio,
        status: fundingSource === "EXTERNAL_BANK_QR" ? "EXTERNAL_QR_READY" : "SETTLED",
        siatCuf: `CUF${prepared.codTransComercio.replace(/[^A-Z0-9]/g, "")}2026BO99887766554433`,
        siatCredit13Minor: prepared.siatCredit13Minor,
        settledAtIso: nowIso
      };
      const updatedW: ZensyLinkedWalletStatusUi = {
        ...curW,
        bobBalanceMinor: nextBob,
        usdBalanceMinor: nextUsd,
        availableToSpendBobMinor: nextBob,
        totalPurchasingPowerBobMinor:
          nextBob +
          Math.round(
            (nextUsd *
              (curW.fxBobPerUsdMicros && curW.fxBobPerUsdMicros > MIN_VALID_FX_MICROS
                ? curW.fxBobPerUsdMicros
                : DEFAULT_ZENSY_FX_MICROS)) /
              1_000_000
          ),
        recentSettlements:
          fundingSource === "EXTERNAL_BANK_QR"
            ? curW.recentSettlements
            : [settledSummary, ...curW.recentSettlements].slice(0, 8)
      };
      saveOfflineWallet(updatedW);
      onWalletUpdated(updatedW);
      setReceipt({
        checkoutId: prepared.checkoutId,
        status: fundingSource === "EXTERNAL_BANK_QR" ? "EXTERNAL_QR_READY" : "SETTLED",
        alreadySettled: false,
        railStage: fundingSource === "EXTERNAL_BANK_QR" ? "NOT_SENT" : "SETTLED_FINAL",
        codTransComercio: prepared.codTransComercio,
        idTransEif: `EIF-${prepared.codTransComercio.slice(-6)}`,
        idTransQrc: `QRC-${prepared.codTransComercio.slice(-6)}`,
        merchantLegalName: prepared.merchantLegalName,
        amountBobMinor: prepared.amountBobMinor,
        fundingSource,
        debitedUsdMinor: fundingSource === "ZENSY_USD_FX" ? prepared.equivalentUsdMinor : null,
        signedDeepLinkUrl: prepared.signedDeepLinkUrl,
        emvcoQrPayload: prepared.emvcoQrPayload,
        siatCredit13Minor: prepared.siatCredit13Minor,
        b2bOutboxStatus:
          prepared.merchantId === "hipermaxi" || prepared.merchantId === "egxservicios" ? "CONFIRMED" : null,
        b2bUpstreamRef:
          prepared.merchantId === "hipermaxi"
            ? `MOCK-HMX-${prepared.checkoutId.slice(-6)}`
            : prepared.merchantId === "egxservicios"
              ? `EGX-ORD-${prepared.checkoutId.slice(-6)}`
              : null,
        notificationDispatchId: "ntf_settled_wa_ok",
        updatedWallet: updatedW,
        settledAtIso: nowIso
      });
    } catch (err) {
      setErrorEs(err instanceof Error ? err.message : "No se pudo completar el pago.");
    } finally {
      setBusy(false);
    }
  };

  const handleDispatchNotifications = async () => {
    setBusy(true);
    setDispatchNotice("");
    try {
      if (apiBaseUrl !== undefined) {
        const res = await apiFetch<{ dispatchedCount: number; liveWhatsAppEnabled: boolean; items: ScheduledNotificationUi[] }>(
          "/api/bolivia/v1/jobs/dispatch-due-notifications",
          "POST",
          {}
        );
        if (res) {
          setNotifications(res.items);
          setDispatchNotice(
            res.dispatchedCount > 0
              ? `Se despacharon ${res.dispatchedCount} notificación(es) programada(s) (${res.liveWhatsAppEnabled ? "WhatsApp Cloud API en vivo" : "registro auditable sandbox"}).`
              : "No había recordatorios pendientes por enviar."
          );
        }
        return;
      }
      setNotifications((prev) => prev.map((n) => ({ ...n, status: "SENT_SIMULATED", providerMessageId: `wamid.sim.${n.dispatchId}` })));
      setDispatchNotice("Recordatorios de Formulario 110 y Botiquín despachados correctamente.");
    } catch {
      setDispatchNotice("No se pudieron despachar los recordatorios en este momento.");
    } finally {
      setBusy(false);
    }
  };

  const handleQuickSiatVerify = async () => {
    setBusy(true);
    setSiatVerifyRes(null);
    const sampleUrl =
      "https://siat.impuestos.gob.bo/consulta/QR?nit=1028353021&cuf=8723AF9901BC445566778899AABBCCDDEEFF00112233445566778899&numero=44890";
    try {
      if (apiBaseUrl !== undefined) {
        const res = await apiFetch<SiatOnlineVerifyRespUi>("/api/bolivia/v1/siat/verify-online", "POST", {
          siatUrl: sampleUrl,
          totalMinor: 24_500
        });
        if (res) setSiatVerifyRes(res);
        return;
      }
      setSiatVerifyRes({
        verified: true,
        verificationMode: "STRUCTURAL_CUF_RND_VERIFIED",
        fiscalState: "VALIDA_VERIFICADA_SIAT",
        nitEmisor: "1028353021",
        cuf: "8723AF9901BC445566778899AABBCCDDEEFF00112233445566778899",
        numeroFactura: "44890",
        totalMinor: 24_500,
        credit13Minor: 3_185,
        within120Days: true,
        messageEs: "Factura SIAT #44890 (HIPERMAXI S.A.) verificada dentro de los 120 días vigentes. Crédito fiscal 13%: Bs 31,85."
      });
    } catch {
      setErrorEs("No pudimos verificar la factura SIAT en este momento.");
    } finally {
      setBusy(false);
    }
  };

  if (!open) return null;

  const solidCardStyle: React.CSSProperties = {
    backgroundColor: colors.solidMoneyBg,
    border: `${colors.borderWidth} solid ${colors.border}`
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={mode === "checkout" ? "Pagar con Zensy" : "Cuenta Zensy y Automatizaciones"}
      data-testid="zensy-pay-checkout-sheet"
      style={{
        position: "fixed",
        inset: 0,
        zIndex: 72,
        backgroundColor: "rgba(10, 14, 24, 0.58)",
        backdropFilter: "blur(8px)",
        WebkitBackdropFilter: "blur(8px)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: isMobile ? "10px" : "20px"
      }}
    >
      <div
        className="ap-glass-card"
        style={{
          backgroundColor: colors.panel,
          border: `${colors.borderWidth} solid ${colors.border}`,
          position: "relative",
          width: "100%",
          maxWidth: "560px",
          maxHeight: "90vh",
          overflowY: "auto",
          borderRadius: "26px",
          padding: isMobile ? "16px" : "22px",
          color: colors.text
        }}
      >
        {isGlass && <AppetiteGlassLayer variant="tinted" borderRadius="26px" />}
        <div style={{ position: "relative", zIndex: 1, display: "flex", flexDirection: "column", gap: "14px" }}>
          {/* Header */}
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "10px" }}>
            <div>
              <strong style={{ fontSize: "18px", color: colors.text, display: "block" }}>
                {mode === "checkout" ? "Pagar orden con Zensy" : "Tu Cuenta Zensy Conectada"}
              </strong>
              <span style={{ fontSize: "13px", color: colors.muted }}>
                {mode === "checkout"
                  ? "Verificación Anti-Quishing BCB, firma ECDSA P-256 y factura 13% SIAT automática."
                  : "SSO OAuth 2.1, saldo disponible BOB/USD, verificación SIAT y recordatorios WhatsApp."}
              </span>
            </div>
            <button
              type="button"
              data-testid="zensy-checkout-close-btn"
              onClick={onClose}
              style={{
                ...solidCardStyle,
                minHeight: "36px",
                padding: "4px 12px",
                borderRadius: "999px",
                color: colors.text,
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Cerrar
            </button>
          </div>

          {errorEs && (
            <div
              role="alert"
              style={{
                padding: "10px 12px",
                borderRadius: "14px",
                backgroundColor: colors.dangerBg,
                color: colors.dangerText,
                fontSize: "13px",
                fontWeight: 700
              }}
            >
              {errorEs}
            </div>
          )}

          {/* Account Link Card (shown whenever not linked yet) */}
          {!effectiveWallet.linked && (
            <div
              data-testid="zensy-sso-connect-card"
              style={{
                ...solidCardStyle,
                padding: "14px",
                borderRadius: "18px",
                display: "flex",
                flexDirection: "column",
                gap: "10px"
              }}
            >
              <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
                <AppetiteIcon name="shield-check" size={18} color={colors.accent} />
                <strong style={{ fontSize: "15px", color: colors.text }}>
                  Conecta tu cuenta Zensy (SSO OAuth 2.1)
                </strong>
              </div>
              <p style={{ margin: 0, fontSize: "13px", color: colors.muted, lineHeight: 1.45 }}>
                Vincula tu cuenta Zensy para consultar tu saldo real en Bolivianos y Dólares, pagar tus listas con 1 toque y sumar tus facturas del 13% al Formulario 110.
              </p>
              <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "8px" }}>
                <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "12px", fontWeight: 700, color: colors.text }}>
                  Titular / Razón Social
                  <input
                    type="text"
                    value={connectName}
                    onChange={(e) => setConnectName(e.target.value)}
                    style={{
                      ...solidCardStyle,
                      minHeight: "38px",
                      padding: "6px 10px",
                      borderRadius: "10px",
                      color: colors.text,
                      fontSize: "13px"
                    }}
                  />
                </label>
                <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "12px", fontWeight: 700, color: colors.text }}>
                  CI / NIT (para Form. 110)
                  <input
                    type="text"
                    value={connectNit}
                    onChange={(e) => setConnectNit(e.target.value)}
                    style={{
                      ...solidCardStyle,
                      minHeight: "38px",
                      padding: "6px 10px",
                      borderRadius: "10px",
                      color: colors.text,
                      fontSize: "13px"
                    }}
                  />
                </label>
              </div>
              <button
                type="button"
                disabled={busy}
                data-testid="zensy-sso-connect-btn"
                onClick={() => void handleConnectZensy()}
                style={{
                  minHeight: "44px",
                  padding: "10px 18px",
                  borderRadius: "999px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "14px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                {busy ? "Vinculando cuenta Zensy..." : "Conectar mi cuenta Zensy ahora"}
              </button>
            </div>
          )}

          {/* Linked Zensy Balances Summary (always on opaque solidMoneyBg per NFR-34!) */}
          {effectiveWallet.linked && (
            <div
              data-testid="zensy-wallet-balances-card"
              style={{
                ...solidCardStyle,
                padding: "14px",
                borderRadius: "18px",
                display: "flex",
                flexDirection: "column",
                gap: "10px"
              }}
            >
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "6px" }}>
                <div>
                  <strong style={{ fontSize: "14px", color: colors.text }}>{effectiveWallet.holderFullName}</strong>
                  <span style={{ display: "block", fontSize: "12px", color: colors.muted }}>
                    NIT {effectiveWallet.holderNit} · {effectiveWallet.ssoModeLabelEs}
                  </span>
                </div>
                <AppetiteBadge tone="success">KYC Verificado</AppetiteBadge>
              </div>
              <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "8px" }}>
                <div style={{ padding: "10px 12px", borderRadius: "12px", backgroundColor: colors.subtleBg, border: `1px solid ${colors.border}` }}>
                  <span style={{ fontSize: "12px", color: colors.muted, display: "block" }}>Disponible Zensy BOB</span>
                  <strong data-testid="zensy-wallet-bob-amount" style={{ fontSize: "18px", color: colors.text }}>
                    {formatMoneyMinor(effectiveWallet.availableToSpendBobMinor)}
                  </strong>
                </div>
                <div style={{ padding: "10px 12px", borderRadius: "12px", backgroundColor: colors.subtleBg, border: `1px solid ${colors.border}` }}>
                  <span style={{ fontSize: "12px", color: colors.muted, display: "block" }}>
                    Saldo Zensy USD ({effectiveWallet.fxBobPerUsdFormatted})
                  </span>
                  <strong data-testid="zensy-wallet-usd-amount" style={{ fontSize: "18px", color: colors.text }}>
                    {formatUsdMinor(effectiveWallet.usdBalanceMinor)}
                  </strong>
                </div>
              </div>
            </div>
          )}

          {/* MODE: CHECKOUT */}
          {mode === "checkout" && prepared && !receipt && (
            <div style={{ display: "flex", flexDirection: "column", gap: "12px" }}>
              <div
                style={{
                  ...solidCardStyle,
                  padding: "14px",
                  borderRadius: "18px",
                  display: "flex",
                  flexDirection: "column",
                  gap: "6px"
                }}
              >
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
                  <strong style={{ fontSize: "15px", color: colors.text }}>{prepared.titleEs}</strong>
                  <strong data-testid="zensy-checkout-amount-label" style={{ fontSize: "20px", color: colors.accent }}>
                    {formatMoneyMinor(prepared.amountBobMinor)}
                  </strong>
                </div>
                <div
                  style={{
                    padding: "8px 10px",
                    borderRadius: "10px",
                    backgroundColor: colors.okBg,
                    color: colors.okText,
                    fontSize: "12px",
                    fontWeight: 700
                  }}
                >
                  {prepared.antiQuishingBadgeEs} · Crédito fiscal 13% SIAT estimado: {formatMoneyMinor(prepared.siatCredit13Minor)}
                </div>
              </div>

              {/* Payment Rail Selector */}
              <div role="radiogroup" aria-label="Elegir medio de pago" style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
                <button
                  type="button"
                  data-testid="zensy-pay-rail-bob"
                  aria-pressed={fundingSource === "ZENSY_BOB"}
                  onClick={() => setFundingSource("ZENSY_BOB")}
                  style={{
                    ...solidCardStyle,
                    borderColor: fundingSource === "ZENSY_BOB" ? colors.accent : colors.border,
                    borderWidth: fundingSource === "ZENSY_BOB" ? "2px" : colors.borderWidth,
                    padding: "12px 14px",
                    borderRadius: "14px",
                    textAlign: "left",
                    cursor: "pointer",
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    gap: "8px"
                  }}
                >
                  <div>
                    <strong style={{ fontSize: "14px", color: colors.text, display: "block" }}>
                      Pagar con saldo Zensy en Bolivianos (BOB)
                    </strong>
                    <span style={{ fontSize: "12px", color: colors.muted }}>
                      Débito inmediato con firma biométrica / P-256 · Idempotente 70 s
                    </span>
                  </div>
                  <strong style={{ fontSize: "14px", color: colors.accent }}>{formatMoneyMinor(prepared.amountBobMinor)}</strong>
                </button>

                <button
                  type="button"
                  data-testid="zensy-pay-rail-usd"
                  aria-pressed={fundingSource === "ZENSY_USD_FX"}
                  onClick={() => setFundingSource("ZENSY_USD_FX")}
                  style={{
                    ...solidCardStyle,
                    borderColor: fundingSource === "ZENSY_USD_FX" ? colors.accent : colors.border,
                    borderWidth: fundingSource === "ZENSY_USD_FX" ? "2px" : colors.borderWidth,
                    padding: "12px 14px",
                    borderRadius: "14px",
                    textAlign: "left",
                    cursor: "pointer",
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    gap: "8px"
                  }}
                >
                  <div>
                    <strong style={{ fontSize: "14px", color: colors.text, display: "block" }}>
                      Pagar con Zensy USD (conversión automática a Bs)
                    </strong>
                    <span style={{ fontSize: "12px", color: colors.muted }}>
                      Tipo de cambio operativo {prepared.fxBobPerUsdFormatted}
                    </span>
                  </div>
                  <strong style={{ fontSize: "14px", color: colors.accent }}>{formatUsdMinor(prepared.equivalentUsdMinor)}</strong>
                </button>

                <button
                  type="button"
                  data-testid="zensy-pay-rail-external"
                  aria-pressed={fundingSource === "EXTERNAL_BANK_QR"}
                  onClick={() => setFundingSource("EXTERNAL_BANK_QR")}
                  style={{
                    ...solidCardStyle,
                    borderColor: fundingSource === "EXTERNAL_BANK_QR" ? colors.accent : colors.border,
                    borderWidth: fundingSource === "EXTERNAL_BANK_QR" ? "2px" : colors.borderWidth,
                    padding: "12px 14px",
                    borderRadius: "14px",
                    textAlign: "left",
                    cursor: "pointer",
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    gap: "8px"
                  }}
                >
                  <div>
                    <strong style={{ fontSize: "14px", color: colors.text, display: "block" }}>
                      App Zensy Deep Link o cualquier Banco (QR Simple BCB)
                    </strong>
                    <span style={{ fontSize: "12px", color: colors.muted }}>
                      Bs 0,00 custodia · QR EMVCo de un solo uso + enlace firmado
                    </span>
                  </div>
                  <AppetiteBadge tone="neutral">Sin custodia</AppetiteBadge>
                </button>
              </div>

              {fundingSource === "EXTERNAL_BANK_QR" && (
                <div
                  data-testid="zensy-external-qr-box"
                  style={{
                    ...solidCardStyle,
                    padding: "14px",
                    borderRadius: "16px",
                    display: "flex",
                    flexWrap: "wrap",
                    gap: "12px",
                    alignItems: "center"
                  }}
                >
                  <div style={{ backgroundColor: "#FFFFFF", padding: "8px", borderRadius: "12px", border: "1px solid #CBD5E1" }}>
                    <QrCodeSvg
                      payload={prepared.emvcoQrPayload}
                      sizePx={128}
                      ariaLabel={`QR Simple BCB para ${prepared.merchantLegalName}`}
                      testId="zensy-checkout-emvco-qr-svg"
                    />
                  </div>
                  <div style={{ flex: "1 1 200px", display: "flex", flexDirection: "column", gap: "8px" }}>
                    <strong style={{ fontSize: "13px", color: colors.text }}>
                      Escanea desde tu app bancaria o abre en la App Zensy
                    </strong>
                    <button
                      type="button"
                      onClick={() => {
                        void hostAdapter.openNativeZensyPayment({
                          signedDeepLinkUrl: prepared.signedDeepLinkUrl,
                          emvcoQrPayload: prepared.emvcoQrPayload,
                          amountBobMinor: prepared.amountBobMinor,
                          merchantLegalName: prepared.merchantLegalName
                        });
                        setCopiedDeepLink(true);
                      }}
                      style={{
                        ...solidCardStyle,
                        minHeight: "38px",
                        padding: "6px 12px",
                        borderRadius: "999px",
                        color: colors.accent,
                        fontSize: "12px",
                        fontWeight: 700,
                        cursor: "pointer",
                        width: "fit-content"
                      }}
                    >
                      {copiedDeepLink ? "Enlace zensy://pay/qr copiado" : "Abrir / Copiar enlace App Zensy"}
                    </button>
                  </div>
                </div>
              )}

              {/* NIT / Razón Social for 13% SIAT Invoice */}
              <div style={{ display: "grid", gridTemplateColumns: isMobile ? "1fr" : "1fr 1fr", gap: "8px" }}>
                <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "12px", fontWeight: 700, color: colors.text }}>
                  NIT / CI para Factura 13% SIAT
                  <input
                    type="text"
                    data-testid="zensy-checkout-nit-input"
                    value={buyerNit}
                    onChange={(e) => setBuyerNit(e.target.value)}
                    style={{
                      ...solidCardStyle,
                      minHeight: "38px",
                      padding: "6px 10px",
                      borderRadius: "10px",
                      color: colors.text,
                      fontSize: "13px"
                    }}
                  />
                </label>
                <label style={{ display: "flex", flexDirection: "column", gap: "4px", fontSize: "12px", fontWeight: 700, color: colors.text }}>
                  Nombre en Factura
                  <input
                    type="text"
                    value={buyerRazonSocial}
                    onChange={(e) => setBuyerRazonSocial(e.target.value)}
                    style={{
                      ...solidCardStyle,
                      minHeight: "38px",
                      padding: "6px 10px",
                      borderRadius: "10px",
                      color: colors.text,
                      fontSize: "13px"
                    }}
                  />
                </label>
              </div>

              <button
                type="button"
                disabled={busy || (fundingSource !== "EXTERNAL_BANK_QR" && !effectiveWallet.linked)}
                data-testid="zensy-checkout-confirm-pay-btn"
                onClick={() => void handleAuthorizeAndPay()}
                style={{
                  minHeight: "46px",
                  padding: "10px 18px",
                  borderRadius: "999px",
                  border: "none",
                  backgroundColor:
                    fundingSource !== "EXTERNAL_BANK_QR" && !effectiveWallet.linked ? colors.muted : colors.accent,
                  color: colors.accentText,
                  fontSize: "14px",
                  fontWeight: 700,
                  cursor: busy || (fundingSource !== "EXTERNAL_BANK_QR" && !effectiveWallet.linked) ? "not-allowed" : "pointer"
                }}
              >
                {busy
                  ? "Firmando con P-256 y liquidando..."
                  : fundingSource === "EXTERNAL_BANK_QR"
                    ? "Confirmar QR Simple listo para mi banco"
                    : fundingSource === "ZENSY_USD_FX"
                      ? `Autorizar con P-256 y Pagar ${formatUsdMinor(prepared.equivalentUsdMinor)}`
                      : `Autorizar con P-256 y Pagar ${formatMoneyMinor(prepared.amountBobMinor)}`}
              </button>
            </div>
          )}

          {/* SETTLED RECEIPT */}
          {receipt && (
            <div
              data-testid="zensy-checkout-settled-receipt"
              style={{
                ...solidCardStyle,
                padding: "16px",
                borderRadius: "18px",
                border: `2px solid ${colors.okText}`,
                display: "flex",
                flexDirection: "column",
                gap: "10px"
              }}
            >
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
                <strong style={{ fontSize: "16px", color: colors.okText }}>
                  {receipt.status === "SETTLED"
                    ? "Pago conciliado con éxito"
                    : "QR Simple listo para pagar desde tu banco"}
                </strong>
                <AppetiteBadge tone="success">{receipt.codTransComercio}</AppetiteBadge>
              </div>
              <div style={{ fontSize: "13px", color: colors.text, lineHeight: 1.5 }}>
                <div><strong>Comercio oficial:</strong> {receipt.merchantLegalName}</div>
                <div>
                  <strong>Monto liquidado:</strong> {formatMoneyMinor(receipt.amountBobMinor)}
                  {receipt.debitedUsdMinor ? ` (${formatUsdMinor(receipt.debitedUsdMinor)})` : ""}
                </div>
                {receipt.status === "SETTLED" && (
                  <>
                    <div>
                      <strong>Nuevo saldo disponible Zensy:</strong>{" "}
                      {formatMoneyMinor(receipt.updatedWallet.availableToSpendBobMinor)} · {formatUsdMinor(receipt.updatedWallet.usdBalanceMinor)}
                    </div>
                    <div>
                      <strong>Factura Electrónica SIAT 13%:</strong> Crédito de {formatMoneyMinor(receipt.siatCredit13Minor)} registrado en tu Formulario 110.
                    </div>
                  </>
                )}
                {receipt.b2bUpstreamRef && (
                  <div>
                    <strong>Liquidación B2B Outbox:</strong> {receipt.b2bOutboxStatus} ({receipt.b2bUpstreamRef})
                  </div>
                )}
              </div>
              <button
                type="button"
                onClick={onClose}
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
                  alignSelf: "flex-start"
                }}
              >
                Volver al Asistente
              </button>
            </div>
          )}

          {/* MODE: WALLET HUB (Recent Payments + SIAT Online Verifier + Phase 2 WhatsApp Scheduler) */}
          {mode === "wallet_hub" && effectiveWallet.linked && (
            <div style={{ display: "flex", flexDirection: "column", gap: "12px" }}>
              {effectiveWallet.recentSettlements.length > 0 && (
                <div style={{ ...solidCardStyle, padding: "12px 14px", borderRadius: "16px", display: "flex", flexDirection: "column", gap: "6px" }}>
                  <strong style={{ fontSize: "14px", color: colors.text }}>Pagos recientes del Asistente</strong>
                  {effectiveWallet.recentSettlements.slice(0, 4).map((s) => (
                    <div key={s.checkoutId} style={{ display: "flex", justifyContent: "space-between", gap: "8px", fontSize: "12px", color: colors.text }}>
                      <span>{s.merchantLegalName} · {s.codTransComercio}</span>
                      <strong>{formatMoneyMinor(s.amountBobMinor)}</strong>
                    </div>
                  ))}
                </div>
              )}

              {/* Phase 2.3: SIAT Online Verification Quick Check */}
              <div style={{ ...solidCardStyle, padding: "12px 14px", borderRadius: "16px", display: "flex", flexDirection: "column", gap: "8px" }}>
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
                  <strong style={{ fontSize: "14px", color: colors.text }}>Verificación SIAT en línea (SIN Bolivia)</strong>
                  <button
                    type="button"
                    disabled={busy}
                    data-testid="zensy-siat-online-verify-btn"
                    onClick={() => void handleQuickSiatVerify()}
                    style={{
                      ...solidCardStyle,
                      minHeight: "36px",
                      padding: "4px 12px",
                      borderRadius: "999px",
                      color: colors.accent,
                      fontSize: "12px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    Verificar factura CUF
                  </button>
                </div>
                {siatVerifyRes && (
                  <div
                    data-testid="zensy-siat-verify-result"
                    style={{
                      padding: "8px 10px",
                      borderRadius: "10px",
                      backgroundColor: siatVerifyRes.verified ? colors.okBg : colors.dangerBg,
                      color: siatVerifyRes.verified ? colors.okText : colors.dangerText,
                      fontSize: "12px",
                      fontWeight: 700
                    }}
                  >
                    {siatVerifyRes.messageEs}
                  </div>
                )}
              </div>

              {/* Phase 2.4: Recurring WhatsApp Cloud API Notifications */}
              <div style={{ ...solidCardStyle, padding: "12px 14px", borderRadius: "16px", display: "flex", flexDirection: "column", gap: "8px" }}>
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
                  <strong style={{ fontSize: "14px", color: colors.text }}>
                    Alertas WhatsApp Programadas ({notifications.length})
                  </strong>
                  <button
                    type="button"
                    disabled={busy}
                    data-testid="zensy-dispatch-notifications-btn"
                    onClick={() => void handleDispatchNotifications()}
                    style={{
                      ...solidCardStyle,
                      minHeight: "36px",
                      padding: "4px 12px",
                      borderRadius: "999px",
                      color: colors.accent,
                      fontSize: "12px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    Ejecutar envíos pendientes
                  </button>
                </div>
                {dispatchNotice && (
                  <div style={{ fontSize: "12px", fontWeight: 700, color: colors.okText }}>{dispatchNotice}</div>
                )}
                {notifications.slice(0, 4).map((n) => (
                  <div key={n.dispatchId} style={{ fontSize: "12px", color: colors.muted, borderTop: `1px solid ${colors.border}`, paddingTop: "6px" }}>
                    <strong style={{ color: colors.text }}>{n.kind}</strong> · {n.status}
                    <div>{n.messagePreviewEs}</div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default ZensyPayCheckoutSheet;
