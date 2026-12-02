import React, { useMemo, useState } from "react";
import qrcode from "qrcode-generator";
import { createBrowserP256Signer, cryptoRandomHex, formatMoneyMinor } from "./types";

export type BillingSkuCodeUi = "PLAN_PERSONAL_F110" | "PLAN_NEGOCIO_GREMIAL" | "PACK_5BS";

export interface BillingQrOrderUi {
  orderId: string;
  skuCode: BillingSkuCodeUi;
  titleEs: string;
  amountBsMinor: number;
  currency: string;
  emvcoQrPayload: string;
  crc16Hex: string;
  providerQrId: string;
  status: string;
  expiresAtIso: string;
  settledAtIso?: string | null;
  sandboxSimulatorAvailable?: boolean;
  noAutoDebitNoticeEs: string;
}

const SimpleQrSvg: React.FC<{ payload: string; sizePx?: number }> = ({ payload, sizePx = 176 }) => {
  const modules = useMemo(() => {
    try {
      const qr = qrcode(0, "M");
      qr.addData(payload);
      qr.make();
      const count = qr.getModuleCount();
      const rects: Array<{ x: number; y: number }> = [];
      for (let r = 0; r < count; r++) {
        for (let c = 0; c < count; c++) {
          if (qr.isDark(r, c)) rects.push({ x: c, y: r });
        }
      }
      return { count, rects };
    } catch {
      return { count: 21, rects: [] };
    }
  }, [payload]);

  // ISO/IEC 18004 standard 4-module quiet zone for reliable Bolivian bank QR scanners (Codex P2-3)
  const pad = 4;
  const vb = modules.count + pad * 2;
  return (
    <svg
      role="img"
      aria-label="Código QR Simple Bolivia para pago único sin débito automático"
      data-testid="bolivia-billing-qr-svg"
      width={sizePx}
      height={sizePx}
      viewBox={`0 0 ${vb} ${vb}`}
      style={{
        display: "block",
        backgroundColor: "#FFFFFF",
        borderRadius: "10px",
        border: "1px solid #CBD5E1"
      }}
    >
      <rect x={0} y={0} width={vb} height={vb} fill="#FFFFFF" />
      {modules.rects.map((cell, idx) => (
        <rect key={idx} x={cell.x + pad} y={cell.y + pad} width={1} height={1} fill="#0F172A" />
      ))}
    </svg>
  );
};

export type SubscriptionPlanCodeUi = "FREE_BO" | "PERSONAL_F110" | "NEGOCIO_GREMIAL";

export type DataContributionKindUi =
  | "A1_CONFIRMED_MODISM"
  | "RECEIPT_TEMPLATE_BO"
  | "QUISHING_PATTERN_REPORT";

export interface OperationalUserProfileUi {
  userId: string;
  displayName: string;
  emailMasked: string | null;
  phoneBoMasked: string | null;
  authMethod: string;
  zensyLinked: boolean;
  zensyKycTier: string;
  passkeyEnrolled: boolean;
  referralCode: string;
  isGuestDemo: boolean;
}

export interface SubscriptionAndQuotaUi {
  planCode: SubscriptionPlanCodeUi;
  planTitleEs: string;
  effectiveMonthlyPriceBsMinor: number;
  founderSlotNumber: number | null;
  founderLockedUntilYm?: string | null;
  founderSlotsRemainingOf500: number;
  basePlanTurns: number;
  zensyLinkedBonusTurns: number;
  prepaidPackTurns: number;
  prepaidExpiresAtIso?: string | null;
  dataContributionBonusTurns: number;
  referralBonusTurns: number;
  totalEffectiveTurns: number;
  turnsUsed: number;
  turnsRemaining: number;
  siatMonthlyCap?: number;
  maxDataBonusPerMonth: number;
  periodYm: string;
  optionalRenewalQrPreview?: string | null;
}

export interface ActiveSessionInfoUi {
  sessionFingerprint: string;
  deviceLabel: string;
  authMethod: string;
  expiresAtIso: string;
  current: boolean;
}

export interface LegalDocumentSummaryUi {
  docCode: string;
  titleEs: string;
  version: string;
  sha256Hex: string;
  mandatoryForAccount: boolean;
  acceptedByCurrentUser: boolean;
  acceptedAtIso?: string | null;
  summaryBulletsEs: string[];
  fullMarkdownEs: string;
}

export interface OperationalAuthMeUi {
  authenticated: boolean;
  sandboxOtpEnabled?: boolean;
  emailOtpEnabled?: boolean;
  smsOtpEnabled?: boolean;
  sandboxBillingEnabled?: boolean;
  user: OperationalUserProfileUi | null;
  subscription: SubscriptionAndQuotaUi | null;
  activeSessions: ActiveSessionInfoUi[];
  legalDocuments: LegalDocumentSummaryUi[];
}

export interface OperationalModalColors {
  bg: string;
  panel: string;
  solidMoneyBg: string;
  text: string;
  muted: string;
  border: string;
  accent: string;
  accentText: string;
  okBg: string;
  okText: string;
  warnBg: string;
  warnText: string;
  dangerBg: string;
  dangerText: string;
}

export interface OperationalAuthBillingLegalModalProps {
  initialSection: "auth" | "plans" | "legal";
  authMe: OperationalAuthMeUi;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  colors: OperationalModalColors;
  onClose: () => void;
  onAuthMeUpdated: (next: OperationalAuthMeUi, bannerMsg?: string) => void;
  onAccountDeleted: () => void;
}

async function computePkceS256Pair(): Promise<{ verifier: string; challenge: string }> {
  const verifier = `zensy_bo_pkce_${cryptoRandomHex(24)}`;
  const ascii = new TextEncoder().encode(verifier);
  const digest = await globalThis.crypto.subtle.digest("SHA-256", ascii);
  const bytes = new Uint8Array(digest);
  let bin = "";
  for (const b of bytes) bin += String.fromCharCode(b);
  const challenge = btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
  return { verifier, challenge };
}

export const DEFAULT_LEGAL_DOCS_FALLBACK: LegalDocumentSummaryUi[] = [
  {
    docCode: "PRIVACY_POLICY_BO",
    titleEs: "Política de Privacidad y Protección de Datos (Art. 130 CPE · Ley N° 164)",
    version: "LEGAL-BO-PRIV-v1.0.0",
    sha256Hex: "8f3c91a4b2075d16e904a77c52b18d3f64a0219c7e5841d2b6f390e841c72a15",
    mandatoryForAccount: true,
    acceptedByCurrentUser: false,
    summaryBulletsEs: [
      "Cifrado AES-256-GCM en Bóveda QR y retención cero (store=false) en IA rápida externa.",
      "Prohibición técnica de datos de menores (SB-15) y recetas clínicas (SB-16).",
      "Descarga portátil JSON y borrado definitivo de cuenta en 1 clic."
    ],
    fullMarkdownEs:
      "# Política de Privacidad (LEGAL-BO-PRIV-v1.0.0)\n- Responsable: Zensy Asistente Bolivia — Laboratorio Independiente (privacidad-bolivia@zensy-lab.bo, Santa Cruz de la Sierra).\n- Cumplimiento de Art. 21.2 y Art. 130 CPE y Ley N° 164.\n- Tokenización {{metric:*}} (0% PII) antes de cualquier consulta IA.\n- Portabilidad JSON íntegra y eliminación total inmediata en 1 clic."
  },
  {
    docCode: "TERMS_ASFI_SIN_BO",
    titleEs: "Términos del Servicio y Deslinde No-EIF / ASFI / BCB / SIN",
    version: "LEGAL-BO-TOS-v1.0.0",
    sha256Hex: "4a91d20e7b583f1260c49e8a351b77d0f284c961a3e507b8d42f190c6a73e482",
    mandatoryForAccount: true,
    acceptedByCurrentUser: false,
    summaryBulletsEs: [
      "Laboratorio Tecnológico Independiente: Bs 0,00 en custodia (no es EIF ni ESP bajo Ley N° 393).",
      "El Copiloto IA solo informa (A0) o arma borradores (A1); jamás ejecuta pagos.",
      "El paquete Formulario 110 v4 es orientativo; valida siempre tu declaración en SIAT."
    ],
    fullMarkdownEs:
      "# Deslinde Regulatorio (LEGAL-BO-TOS-v1.0.0)\n- Mantenemos Bs 0,00 en custodia y no intermediamos dinero.\n- Verifica siempre titular, banco e importe en tu app bancaria antes de autorizar cualquier pago.\n- El organizador F-110 v4 es apoyo administrativo orientativo y no sustituye al portal oficial SIAT."
  },
  {
    docCode: "AI_TRAINING_OPT_IN_BO",
    titleEs: "Consentimiento Voluntario IA Soberana y Reglas Aporta y Suma Turnos (Opt-In)",
    version: "LEGAL-BO-AIOPT-v1.0.0",
    sha256Hex: "c17e5490a382d6f159b408e72c61a93d80f4521b7e93c064a81d25f73b90e614",
    mandatoryForAccount: false,
    acceptedByCurrentUser: false,
    summaryBulletsEs: [
      "100% opcional y apagado por defecto: tu servicio funciona igual si no lo activas.",
      "Solo conserva estructuras tokenizadas 0% PII ({{metric:*}}), rechazando nombres y direcciones.",
      "Acredita +3 a +10 turnos IA por aporte validado (hasta +60/mes) y purga tus trazas al revocar."
    ],
    fullMarkdownEs:
      "# Consentimiento Granular IA (LEGAL-BO-AIOPT-v1.0.0)\n- Apagado por defecto y revocable en 1 clic.\n- Solo plantillas sanitizadas sin CI, cuentas, teléfonos, direcciones ni nombres propios.\n- Suma hasta +60 turnos/mes por aportes bolivianos limpios y no duplicados."
  },
  {
    docCode: "BILLING_LEY453_BO",
    titleEs: "Condiciones de Suscripción en Bs, Promo Fundadores y Recargas QR (Ley N° 453)",
    version: "LEGAL-BO-BILL-v1.0.0",
    sha256Hex: "7d20b694f158c3e094a721d85b63f09e41c827a56d390b14e78c205f9a641d38",
    mandatoryForAccount: false,
    acceptedByCurrentUser: false,
    summaryBulletsEs: [
      "Precios finales en Bolivianos: Gratis Bs 0 · Personal Bs 19 (500 Fundadores Bs 9,90) · Mi Negocio Bs 39 (Fundadores Bs 25).",
      "Recarga suelta por QR Bs 5 (+80 turnos por 60 días) sin suscripción ni cobro automático.",
      "Baja libre en 1 clic sin penalidad conservando tu Bóveda y tus facturas SIAT."
    ],
    fullMarkdownEs:
      "# Condiciones Comerciales en Bolivianos (LEGAL-BO-BILL-v1.0.0)\n- Todos los precios están expresados en Bs e incluyen impuestos.\n- El pago por QR $imple jamás genera débito automático sorpresa al mes siguiente.\n- Cancelación inmediata en 1 clic pasando al Plan Gratuito sin perder tus datos."
  }
];

export const OperationalAuthBillingLegalModal: React.FC<OperationalAuthBillingLegalModalProps> = ({
  initialSection,
  authMe,
  apiBaseUrl,
  sandboxBearerToken,
  colors,
  onClose,
  onAuthMeUpdated,
  onAccountDeleted
}) => {
  const [section, setSection] = useState<"auth" | "plans" | "legal">(initialSection);
  const [zensyNameHint, setZensyNameHint] = useState<string>("Titular Zensy Bolivia");
  const [mandatoryLegalChecked, setMandatoryLegalChecked] = useState<boolean>(true);
  const [billingTermsChecked, setBillingTermsChecked] = useState<boolean>(true);
  const [otpIdentifier, setOtpIdentifier] = useState<string>("+59170055443");
  const [otpDisplayName, setOtpDisplayName] = useState<string>("Usuario Bolivia");
  const [otpReferralCode, setOtpReferralCode] = useState<string>("");
  const [otpCodeInput, setOtpCodeInput] = useState<string>("");
  const [otpPreviewBanner, setOtpPreviewBanner] = useState<string>("");
  const [contribKind, setContribKind] = useState<DataContributionKindUi>("RECEIPT_TEMPLATE_BO");
  const [contribSample, setContribSample] = useState<string>(
    "recibo cooperativo de energía eléctrica domiciliaria pagado al día por Bs 142,50"
  );
  const [contribFeedback, setContribFeedback] = useState<string>("");
  const [expandedDocCode, setExpandedDocCode] = useState<string | null>("PRIVACY_POLICY_BO");
  const [arcoExportPreview, setArcoExportPreview] = useState<string>("");
  const [deletePhrase, setDeletePhrase] = useState<string>("");
  const [localFeedback, setLocalFeedback] = useState<string>("");
  const [isErrorFeedback, setIsErrorFeedback] = useState<boolean>(false);
  const [pendingQrOrder, setPendingQrOrder] = useState<BillingQrOrderUi | null>(null);
  const [savedPasskeySigner, setSavedPasskeySigner] = useState<Awaited<
    ReturnType<typeof createBrowserP256Signer>
  > | null>(null);

  const docs = authMe.legalDocuments.length > 0 ? authMe.legalDocuments : DEFAULT_LEGAL_DOCS_FALLBACK;
  const sub: SubscriptionAndQuotaUi = authMe.subscription ?? {
    planCode: "FREE_BO",
    planTitleEs: "Plan Gratuito",
    effectiveMonthlyPriceBsMinor: 0,
    founderSlotNumber: null,
    founderSlotsRemainingOf500: 463,
    basePlanTurns: 25,
    zensyLinkedBonusTurns: 0,
    prepaidPackTurns: 0,
    dataContributionBonusTurns: 0,
    referralBonusTurns: 0,
    totalEffectiveTurns: 25,
    turnsUsed: 0,
    turnsRemaining: 25,
    siatMonthlyCap: 15,
    maxDataBonusPerMonth: 60,
    periodYm: "2026-11",
    optionalRenewalQrPreview: null
  };
  const aiOptInAccepted =
    docs.find((d) => d.docCode === "AI_TRAINING_OPT_IN_BO")?.acceptedByCurrentUser ?? false;
  const hasFounderSlotsAvailable = sub.founderSlotsRemainingOf500 > 0 || sub.founderSlotNumber !== null;

  function showNotice(msg: string, isErr = false) {
    setIsErrorFeedback(isErr);
    setLocalFeedback(msg);
  }

  async function callApiResult<T>(
    path: string,
    method: "GET" | "POST",
    body?: unknown
  ): Promise<{ ok: true; data: T } | { ok: false; errorCode: string }> {
    const headers: Record<string, string> = {};
    if (method === "POST") headers["Content-Type"] = "application/json";
    if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;
    try {
      const resp = await fetch(`${apiBaseUrl}${path}`, {
        method,
        headers,
        credentials: "same-origin",
        body: method === "POST" ? JSON.stringify(body ?? {}) : undefined
      });
      if (!resp.ok) {
        let code = `HTTP_${resp.status}`;
        try {
          const j = (await resp.json()) as { error?: string };
          if (j.error) code = j.error;
        } catch {
          // ignore
        }
        return { ok: false, errorCode: code };
      }
      return { ok: true, data: (await resp.json()) as T };
    } catch {
      return { ok: false, errorCode: "NETWORK_UNAVAILABLE" };
    }
  }

  async function handleLoginWithZensy() {
    if (!mandatoryLegalChecked) {
      showNotice(
        "Marca la aceptación de la Política de Privacidad y los Términos No-EIF / SIAT para continuar.",
        true
      );
      return;
    }
    const pkce = await computePkceS256Pair();
    if (apiBaseUrl !== undefined) {
      const startRes = await callApiResult<{
        state: string;
        federationMode: string;
        externalAuthorizeUrl?: string | null;
        sandboxAuthorizationCode?: string | null;
      }>("/api/bolivia/v1/auth/zensy/start", "POST", {
        codeChallenge: pkce.challenge,
        codeChallengeMethod: "S256",
        linkCurrentAccount: authMe.authenticated && !authMe.user?.isGuestDemo,
        zensyDisplayNameHint: zensyNameHint,
        acceptMandatoryLegalTerms: mandatoryLegalChecked
      });
      if (!startRes.ok) {
        showNotice(`No se pudo iniciar Continuar con Zensy (${startRes.errorCode}).`, true);
        return;
      }
      if (startRes.data.externalAuthorizeUrl) {
        try {
          globalThis.sessionStorage?.setItem("zensy_bo_pkce_verifier", pkce.verifier);
          globalThis.sessionStorage?.setItem("zensy_bo_pkce_state", startRes.data.state);
        } catch {
          // ignore
        }
        globalThis.location.assign(startRes.data.externalAuthorizeUrl);
        return;
      }
      if (!startRes.data.sandboxAuthorizationCode) {
        showNotice("Proveedor OIDC Zensy no devolvió código de autorización.", true);
        return;
      }
      const exchRes = await callApiResult<OperationalAuthMeUi>(
        "/api/bolivia/v1/auth/zensy/exchange",
        "POST",
        {
          state: startRes.data.state,
          code: startRes.data.sandboxAuthorizationCode,
          codeVerifier: pkce.verifier,
          deviceLabel: "Web Operacional Bolivia"
        }
      );
      if (!exchRes.ok) {
        showNotice(`Error al verificar sesión con Zensy (${exchRes.errorCode}).`, true);
        return;
      }
      showNotice(
        "Identidad vinculada vía Continuar con Zensy (OAuth 2.1 + PKCE S256) y +50 turnos/mes activos."
      );
      onAuthMeUpdated(
        exchRes.data,
        `Sesión iniciada con Zensy (${exchRes.data.user?.displayName ?? "Titular Zensy"}) · +50 turnos mensuales incluidos.`
      );
      return;
    }

    // Offline standalone mode ONLY (`apiBaseUrl === undefined`)
    const fallbackNext: OperationalAuthMeUi = {
      authenticated: true,
      user: {
        userId: `usr_zsy_${cryptoRandomHex(6)}`,
        displayName: zensyNameHint.trim() || "Titular Zensy Bolivia",
        emailMasked: null,
        phoneBoMasked: null,
        authMethod: "ZENSY_OIDC",
        zensyLinked: true,
        zensyKycTier: "SANDBOX_FEDERATED",
        passkeyEnrolled: false,
        referralCode: "ZSY-BO2026",
        isGuestDemo: false
      },
      subscription: {
        ...sub,
        zensyLinkedBonusTurns: 50,
        totalEffectiveTurns: sub.basePlanTurns + 50 + sub.prepaidPackTurns + sub.dataContributionBonusTurns,
        turnsRemaining:
          sub.basePlanTurns + 50 + sub.prepaidPackTurns + sub.dataContributionBonusTurns - sub.turnsUsed
      },
      activeSessions: [
        {
          sessionFingerprint: "ses_local_pkce",
          deviceLabel: "Navegador Web Bolivia",
          authMethod: "ZENSY_OIDC",
          expiresAtIso: "2026-12-04T00:00:00Z",
          current: true
        }
      ],
      legalDocuments: docs.map((d) =>
        d.mandatoryForAccount ? { ...d, acceptedByCurrentUser: true } : d
      )
    };
    showNotice("Sesión local vinculada con Continuar con Zensy (PKCE S256 · +50 turnos/mes).");
    onAuthMeUpdated(
      fallbackNext,
      `Bienvenido, ${fallbackNext.user?.displayName}: cuenta Zensy activa (+50 turnos/mes incluidos).`
    );
  }

  async function handleRequestOtp() {
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<{
        dispatched: boolean;
        normalizedChannel: string;
        sandboxOtpPreview?: string | null;
      }>("/api/bolivia/v1/auth/otp/request", "POST", { identifier: otpIdentifier });
      if (!res.ok) {
        showNotice(
          res.errorCode === "OTP_SMS_CHANNEL_NOT_CONFIGURED_USE_EMAIL_OR_ZENSY"
            ? "El envío por correo electrónico está activo en vivo: escribe tu correo (ej. tu@correo.com) para recibir tu código de 6 dígitos, o usa 'Continuar con Zensy'."
            : res.errorCode === "OTP_DELIVERY_PROVIDER_NOT_CONFIGURED"
              ? "En la nube pública el envío SMS directo está protegido en modo cerrado: ingresa con tu correo electrónico o con 'Continuar con Zensy' en 1 clic."
              : `No se pudo enviar el código (${res.errorCode}).`,
          true
        );
        return;
      }
      if (res.data.sandboxOtpPreview) setOtpCodeInput(res.data.sandboxOtpPreview);
      setOtpPreviewBanner(
        res.data.sandboxOtpPreview
          ? `Código enviado a ${res.data.normalizedChannel} (entorno local de pruebas: ${res.data.sandboxOtpPreview}).`
          : `Código de 6 dígitos enviado a ${res.data.normalizedChannel}.`
      );
      return;
    }
    setOtpCodeInput("482910");
    setOtpPreviewBanner("Código de verificación local generado: 482910.");
  }

  async function handleVerifyOtp() {
    if (!mandatoryLegalChecked) {
      showNotice("Debes aceptar la Política de Privacidad y los Términos antes de crear tu cuenta.", true);
      return;
    }
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<OperationalAuthMeUi>("/api/bolivia/v1/auth/otp/verify", "POST", {
        identifier: otpIdentifier,
        otpCode: otpCodeInput,
        displayName: otpDisplayName,
        referralCode: otpReferralCode,
        deviceLabel: "Navegador Web Bolivia",
        acceptMandatoryLegalTerms: mandatoryLegalChecked
      });
      if (!res.ok) {
        showNotice(`Código inválido o vencido (${res.errorCode}).`, true);
        return;
      }
      showNotice("Cuenta boliviana verificada y sesión segura iniciada.");
      onAuthMeUpdated(res.data, `Cuenta activa: ${res.data.user?.displayName ?? "Usuario Bolivia"}.`);
      return;
    }
    if (otpCodeInput.trim().length < 6) {
      showNotice("Ingresa el código de 6 dígitos.", true);
      return;
    }
    const fallbackOtp: OperationalAuthMeUi = {
      authenticated: true,
      user: {
        userId: `usr_bo_${cryptoRandomHex(6)}`,
        displayName: otpDisplayName.trim() || "Usuario Bolivia",
        emailMasked: otpIdentifier.includes("@") ? "us•••@correo.bo" : null,
        phoneBoMasked: otpIdentifier.includes("@") ? null : "+591 ••••5443",
        authMethod: "OTP_DIRECT",
        zensyLinked: false,
        zensyKycTier: "UNVERIFIED",
        passkeyEnrolled: false,
        referralCode: "BO-778899",
        isGuestDemo: false
      },
      subscription: sub,
      activeSessions: [
        {
          sessionFingerprint: "ses_otp_01",
          deviceLabel: "Navegador Web Bolivia",
          authMethod: "OTP_DIRECT",
          expiresAtIso: "2026-12-04T00:00:00Z",
          current: true
        }
      ],
      legalDocuments: docs.map((d) =>
        d.mandatoryForAccount ? { ...d, acceptedByCurrentUser: true } : d
      )
    };
    showNotice("Cuenta local creada por código único.");
    onAuthMeUpdated(fallbackOtp, `Sesión iniciada para ${fallbackOtp.user?.displayName}.`);
  }

  async function handleDeviceKeyAction() {
    if (authMe.authenticated && authMe.user && !authMe.user.isGuestDemo && !authMe.user.passkeyEnrolled) {
      const signer = await createBrowserP256Signer();
      const credId = `pk_${signer.keyId}`;
      if (apiBaseUrl !== undefined) {
        const chRes = await callApiResult<{ challengeId: string }>(
          "/api/bolivia/v1/auth/passkey/challenge",
          "POST",
          {}
        );
        if (!chRes.ok) {
          showNotice(`No se pudo obtener reto criptográfico (${chRes.errorCode}).`, true);
          return;
        }
        const regSig = await signer.signCanonical(
          `PASSKEY_REGISTER|${authMe.user.userId}|${chRes.data.challengeId}|${credId}`
        );
        const updated = await callApiResult<OperationalAuthMeUi>(
          "/api/bolivia/v1/auth/passkey/register",
          "POST",
          {
            credentialId: credId,
            publicKeySpkiBase64: signer.publicKeySpkiBase64,
            challengeId: chRes.data.challengeId,
            signatureDerBase64: regSig
          }
        );
        if (!updated.ok) {
          showNotice(`No se pudo registrar la llave P-256 (${updated.errorCode}).`, true);
          return;
        }
        setSavedPasskeySigner(signer);
        showNotice("Llave criptográfica ECDSA P-256 verificada y vinculada a tu cuenta.");
        onAuthMeUpdated(updated.data, "Llave de dispositivo ECDSA P-256 activada.");
        return;
      }
      setSavedPasskeySigner(signer);
      onAuthMeUpdated(
        {
          ...authMe,
          user: { ...authMe.user, passkeyEnrolled: true }
        },
        "Llave criptográfica P-256 vinculada localmente."
      );
      return;
    }

    if (apiBaseUrl !== undefined && savedPasskeySigner) {
      const ch = await callApiResult<{ challengeId: string }>(
        "/api/bolivia/v1/auth/passkey/challenge",
        "POST",
        {}
      );
      if (!ch.ok) {
        showNotice(`No se pudo emitir reto de acceso (${ch.errorCode}).`, true);
        return;
      }
      const credId = `pk_${savedPasskeySigner.keyId}`;
      const sig = await savedPasskeySigner.signCanonical(
        `PASSKEY_LOGIN|${ch.data.challengeId}|${credId}`
      );
      const verified = await callApiResult<OperationalAuthMeUi>(
        "/api/bolivia/v1/auth/passkey/verify",
        "POST",
        {
          challengeId: ch.data.challengeId,
          credentialId: credId,
          signatureDerBase64: sig
        }
      );
      if (!verified.ok) {
        showNotice("No se pudo verificar la firma de la llave de dispositivo.", true);
        return;
      }
      onAuthMeUpdated(verified.data, "Ingreso con llave criptográfica ECDSA P-256 verificado.");
      return;
    }
    showNotice(
      "Primero inicia sesión con Continuar con Zensy para vincular una llave criptográfica P-256 en este navegador.",
      true
    );
  }

  async function handleSelectPlan(planCode: SubscriptionPlanCodeUi) {
    if (!authMe.authenticated || authMe.user?.isGuestDemo) {
      setSection("auth");
      showNotice("Primero inicia sesión con 'Continuar con Zensy' antes de activar un plan.", true);
      return;
    }
    if (planCode === "FREE_BO") {
      setPendingQrOrder(null);
      if (apiBaseUrl !== undefined) {
        const res = await callApiResult<SubscriptionAndQuotaUi>(
          "/api/bolivia/v1/billing/select-plan",
          "POST",
          {
            planCode: "FREE_BO",
            settlementReference: "",
            acceptBillingTerms: true
          }
        );
        if (!res.ok) {
          showNotice(`No se pudo cambiar al Plan Gratuito (${res.errorCode}).`, true);
          return;
        }
        showNotice("Plan cambiado a Gratuito (Bs 0/mes) en 1 clic sin penalidad (Ley N° 453).");
        onAuthMeUpdated(
          { ...authMe, subscription: res.data },
          "Volviste al Plan Gratuito (Bs 0/mes) conservando intactos tus datos."
        );
        return;
      }
      onAuthMeUpdated(
        {
          ...authMe,
          subscription: {
            ...sub,
            planCode: "FREE_BO",
            planTitleEs: "Plan Gratuito",
            effectiveMonthlyPriceBsMinor: 0,
            basePlanTurns: 25,
            siatMonthlyCap: 15
          }
        },
        "Suscripción cancelada en 1 clic: volviste al Plan Gratuito."
      );
      return;
    }

    if (!billingTermsChecked) {
      showNotice("Confirma las Condiciones Comerciales en Bs (Ley N° 453) antes de generar el QR.", true);
      return;
    }
    const skuCode: BillingSkuCodeUi =
      planCode === "PERSONAL_F110" ? "PLAN_PERSONAL_F110" : "PLAN_NEGOCIO_GREMIAL";
    await createSingleUseBillingQrOrder(skuCode);
  }

  async function handlePrepaid5BsPack() {
    if (!authMe.authenticated || authMe.user?.isGuestDemo) {
      setSection("auth");
      showNotice("Inicia sesión con 'Continuar con Zensy' para generar el QR de recarga Bs 5.", true);
      return;
    }
    if (!billingTermsChecked) {
      showNotice("Confirma las Condiciones Comerciales en Bs (Ley N° 453) antes de recargar.", true);
      return;
    }
    await createSingleUseBillingQrOrder("PACK_5BS");
  }

  async function createSingleUseBillingQrOrder(skuCode: BillingSkuCodeUi) {
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<BillingQrOrderUi>(
        "/api/bolivia/v1/billing/create-qr-order",
        "POST",
        { skuCode, acceptBillingTerms: billingTermsChecked }
      );
      if (!res.ok) {
        showNotice(`No se pudo emitir la orden QR $imple (${res.errorCode}).`, true);
        return;
      }
      setPendingQrOrder(res.data);
      showNotice(
        `Orden ${res.data.orderId} generada por ${formatMoneyMinor(res.data.amountBsMinor)} (QR único sin débito automático).`
      );
      return;
    }

    const amountMap: Record<BillingSkuCodeUi, { title: string; minor: number }> = {
      PLAN_PERSONAL_F110: {
        title: "Plan Personal & Form. 110 (Mensual QR único)",
        minor: hasFounderSlotsAvailable ? 990 : 1_900
      },
      PLAN_NEGOCIO_GREMIAL: {
        title: "Plan Mi Negocio / Gremial Pro (Mensual QR único)",
        minor: hasFounderSlotsAvailable ? 2_500 : 3_900
      },
      PACK_5BS: {
        title: "Recarga Suelta QR Bs 5,00 (+80 turnos / 60 días)",
        minor: 500
      }
    };
    const meta = amountMap[skuCode];
    const oid = `ORD_${cryptoRandomHex(6).toUpperCase()}`;
    const decAmt = `${Math.floor(meta.minor / 100)}.${String(meta.minor % 100).padStart(2, "0")}`;
    const demoEmv = `00020101021226250009SIMPLE_BO0110401000202652044816530306854${String(decAmt.length).padStart(2, "0")}${decAmt}5802BO5923ZENSY ASISTENTE BOLIVIA6010SANTA CRUZ623505${String(oid.length).padStart(2, "0")}${oid}0815SIN DEBITO AUTO6304DEMO`;
    setPendingQrOrder({
      orderId: oid,
      skuCode,
      titleEs: meta.title,
      amountBsMinor: meta.minor,
      currency: "BOB",
      emvcoQrPayload: demoEmv,
      crc16Hex: "DEMO",
      providerQrId: `QRC-BILL-${oid.slice(-8)}`,
      status: "PENDING_PAYMENT",
      expiresAtIso: new Date(Date.now() + 15 * 60_000).toISOString(),
      sandboxSimulatorAvailable: true,
      noAutoDebitNoticeEs:
        "Cobro único por QR $imple en Bs (Ley N° 453). Jamás genera débito automático al mes siguiente."
    });
    showNotice(`Orden QR $imple ${oid} lista por ${formatMoneyMinor(meta.minor)} (sin débito automático).`);
  }

  async function handleCheckBillingOrderStatus() {
    if (!pendingQrOrder) return;
    if (apiBaseUrl === undefined) {
      showNotice(`Orden ${pendingQrOrder.orderId}: estado ${pendingQrOrder.status}.`);
      return;
    }
    const res = await callApiResult<{
      order: BillingQrOrderUi;
      subscription?: SubscriptionAndQuotaUi | null;
    }>(`/api/bolivia/v1/billing/order-status?orderId=${encodeURIComponent(pendingQrOrder.orderId)}`, "GET");
    if (!res.ok) {
      showNotice(`No se pudo consultar la orden (${res.errorCode}).`, true);
      return;
    }
    setPendingQrOrder(res.data.order);
    if (res.data.order.status === "SETTLED" && res.data.subscription) {
      showNotice(`¡Abono QR ${res.data.order.orderId} conciliado! Cuota actualizada al instante.`);
      onAuthMeUpdated(
        { ...authMe, subscription: res.data.subscription },
        `${res.data.subscription.planTitleEs} actualizado tras conciliación QR $imple.`
      );
    } else {
      showNotice(`Estado actual de ${res.data.order.orderId}: ${res.data.order.status}.`);
    }
  }

  async function handleConfirmSandboxQrOrder() {
    if (!pendingQrOrder) return;
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<{
        order: BillingQrOrderUi;
        subscription?: SubscriptionAndQuotaUi | null;
      }>("/api/bolivia/v1/billing/sandbox-confirm-order", "POST", {
        orderId: pendingQrOrder.orderId
      });
      if (!res.ok) {
        showNotice(`No se pudo confirmar la orden en laboratorio (${res.errorCode}).`, true);
        return;
      }
      setPendingQrOrder(res.data.order);
      if (res.data.subscription) {
        const u = res.data.subscription;
        showNotice(
          `Orden ${res.data.order.orderId} conciliada (sin débito automático): ${u.planTitleEs} · ${u.turnsRemaining} turnos disponibles.`
        );
        onAuthMeUpdated(
          { ...authMe, subscription: u },
          `${u.planTitleEs} conciliado vía QR $imple (${u.turnsRemaining} turnos disponibles).`
        );
      }
      return;
    }

    const sku = pendingQrOrder.skuCode;
    if (sku === "PACK_5BS") {
      const nextPrepaid = sub.prepaidPackTurns + 80;
      const total =
        sub.basePlanTurns +
        sub.zensyLinkedBonusTurns +
        nextPrepaid +
        sub.dataContributionBonusTurns +
        sub.referralBonusTurns;
      setPendingQrOrder({ ...pendingQrOrder, status: "SETTLED" });
      onAuthMeUpdated(
        {
          ...authMe,
          subscription: {
            ...sub,
            prepaidPackTurns: nextPrepaid,
            totalEffectiveTurns: total,
            turnsRemaining: Math.max(0, total - sub.turnsUsed)
          }
        },
        "Recarga Suelta QR Bs 5,00 acreditada (+80 turnos válidos 60 días)."
      );
      return;
    }

    const planCode: SubscriptionPlanCodeUi =
      sku === "PLAN_PERSONAL_F110" ? "PERSONAL_F110" : "NEGOCIO_GREMIAL";
    const meta =
      planCode === "PERSONAL_F110"
        ? { title: "Plan Personal & Form. 110", founderPrice: 990, regPrice: 1_900, turns: 250, siatCap: 9_999 }
        : { title: "Plan Mi Negocio / Gremial Pro", founderPrice: 2_500, regPrice: 3_900, turns: 600, siatCap: 9_999 };
    const effectivePrice = hasFounderSlotsAvailable ? meta.founderPrice : meta.regPrice;
    const total =
      meta.turns +
      sub.zensyLinkedBonusTurns +
      sub.prepaidPackTurns +
      sub.dataContributionBonusTurns +
      sub.referralBonusTurns;
    setPendingQrOrder({ ...pendingQrOrder, status: "SETTLED" });
    onAuthMeUpdated(
      {
        ...authMe,
        subscription: {
          ...sub,
          planCode,
          planTitleEs: meta.title,
          effectiveMonthlyPriceBsMinor: effectivePrice,
          founderSlotNumber: sub.founderSlotNumber ?? (hasFounderSlotsAvailable ? 38 : null),
          basePlanTurns: meta.turns,
          siatMonthlyCap: meta.siatCap,
          totalEffectiveTurns: total,
          turnsRemaining: Math.max(0, total - sub.turnsUsed)
        }
      },
      `${meta.title} activado vía QR $imple (${formatMoneyMinor(effectivePrice)}/mes · sin cobro automático).`
    );
  }

  async function handleToggleLegalConsent(docCode: string, accepted: boolean) {
    if (!authMe.authenticated || authMe.user?.isGuestDemo) {
      setSection("auth");
      showNotice("Inicia sesión con tu cuenta antes de registrar preferencias de privacidad.", true);
      return;
    }
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<LegalDocumentSummaryUi[]>(
        "/api/bolivia/v1/legal/consent",
        "POST",
        { docCode, accepted }
      );
      if (!res.ok) {
        showNotice(`No se pudo actualizar el consentimiento (${res.errorCode}).`, true);
        return;
      }
      onAuthMeUpdated(
        { ...authMe, legalDocuments: res.data },
        accepted
          ? `Consentimiento ${docCode} activado con huella SHA-256.`
          : `Consentimiento ${docCode} revocado y tus trazas fueron purgadas.`
      );
      return;
    }
    const nextDocs = docs.map((d) =>
      d.docCode === docCode ? { ...d, acceptedByCurrentUser: accepted } : d
    );
    onAuthMeUpdated(
      { ...authMe, legalDocuments: nextDocs },
      accepted
        ? "Consentimiento voluntario 0% PII activado."
        : "Consentimiento voluntario revocado en 1 clic."
    );
  }

  async function handleContributeCleanData() {
    if (!authMe.authenticated || authMe.user?.isGuestDemo) {
      setContribFeedback("Inicia sesión primero con 'Continuar con Zensy' para sumar turnos.");
      return;
    }
    if (!aiOptInAccepted) {
      setContribFeedback(
        "Activa primero el interruptor opcional 'Consentimiento Voluntario 0% PII' arriba para sumar turnos."
      );
      return;
    }
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<{
        accepted: boolean;
        awardedTurns: number;
        reasonEs: string;
        sanitizedPreview?: string | null;
        updatedSubscription?: SubscriptionAndQuotaUi | null;
      }>("/api/bolivia/v1/billing/contribute-data", "POST", {
        kind: contribKind,
        rawSampleEsBo: contribSample
      });
      if (!res.ok) {
        setContribFeedback(`No se pudo procesar el aporte (${res.errorCode}).`);
        return;
      }
      const out = res.data;
      setContribFeedback(
        out.sanitizedPreview
          ? `${out.reasonEs} → Tokenizado: ${out.sanitizedPreview}`
          : out.reasonEs
      );
      if (out.accepted && out.updatedSubscription) {
        onAuthMeUpdated(
          { ...authMe, subscription: out.updatedSubscription },
          `+${out.awardedTurns} turnos acreditados por aporte 0% PII validado.`
        );
      }
      return;
    }
    const trimmed = contribSample.trim();
    if (
      trimmed.split(/\s+/).length < 4 ||
      /\b\d{5,}\b/.test(trimmed) ||
      /[A-ZÁÉÍÓÚÑ][a-záéíóúñ]{2,}\s+[A-ZÁÉÍÓÚÑ][a-záéíóúñ]{2,}/.test(trimmed)
    ) {
      setContribFeedback(
        "Rechazado por validación 0% PII: escribe solo conceptos genéricos sin nombres propios ni cédulas."
      );
      return;
    }
    const grant = contribKind === "A1_CONFIRMED_MODISM" ? 3 : 10;
    const nextBonus = Math.min(60, sub.dataContributionBonusTurns + grant);
    const gained = nextBonus - sub.dataContributionBonusTurns;
    if (gained <= 0) {
      setContribFeedback("Ya alcanzaste el tope mensual de +60 turnos por aportes este mes.");
      return;
    }
    const preview = trimmed.replace(
      /(?:Bs\.?\s*)?\d+(?:[.,]\d{1,2})?(?:\s*Bs\.?)?/gi,
      "{{metric:m_0}}"
    );
    const total =
      sub.basePlanTurns +
      sub.zensyLinkedBonusTurns +
      sub.prepaidPackTurns +
      nextBonus +
      sub.referralBonusTurns;
    setContribFeedback(`¡Aporte 0% PII validado (+${gained} turnos)! Sanitizado: ${preview}`);
    onAuthMeUpdated(
      {
        ...authMe,
        subscription: {
          ...sub,
          dataContributionBonusTurns: nextBonus,
          totalEffectiveTurns: total,
          turnsRemaining: Math.max(0, total - sub.turnsUsed)
        }
      },
      `Sumaste +${gained} turnos IA por aportar un ejemplo limpio 0% PII.`
    );
  }

  async function handleLogout(revokeAllOtherOnly: boolean) {
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult("/api/bolivia/v1/auth/logout", "POST", { revokeAllOtherOnly });
      if (!res.ok) {
        showNotice(`No se pudo cerrar sesión (${res.errorCode}).`, true);
        return;
      }
    }
    if (revokeAllOtherOnly) {
      showNotice("Se revocaron todas las demás sesiones activas.");
      return;
    }
    onAccountDeleted();
  }

  async function handleExportArcoJson() {
    if (!authMe.authenticated || authMe.user?.isGuestDemo) {
      showNotice("Inicia sesión con tu cuenta registrada para exportar tu paquete JSON ARCO.", true);
      return;
    }
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<unknown>("/api/bolivia/v1/account/export-json", "GET");
      if (!res.ok) {
        showNotice(`No se pudo exportar tus datos (${res.errorCode}).`, true);
        return;
      }
      setArcoExportPreview(JSON.stringify(res.data, null, 2));
      return;
    }
    setArcoExportPreview(
      JSON.stringify(
        {
          exportedAtIso: new Date().toISOString(),
          legalBasisEs: "Art. 21.2 y Art. 130 CPE (Acción de Protección de Privacidad) y Ley N° 164",
          profile: authMe.user,
          subscription: sub,
          activeSessions: authMe.activeSessions,
          legalAcceptances: docs
        },
        null,
        2
      )
    );
  }

  async function handleDeleteAccount() {
    if (deletePhrase.trim().toUpperCase() !== "ELIMINAR MI CUENTA") {
      showNotice("Escribe exactamente ELIMINAR MI CUENTA para confirmar el borrado definitivo.", true);
      return;
    }
    if (apiBaseUrl !== undefined) {
      const res = await callApiResult<{ deleted: boolean }>("/api/bolivia/v1/account/delete", "POST", {
        confirmPhrase: deletePhrase
      });
      if (!res.ok || !res.data.deleted) {
        showNotice("Solo las cuentas registradas pueden eliminarse.", true);
        return;
      }
    }
    onAccountDeleted();
  }

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="bolivia-op-hub-title"
      data-testid="bolivia-operational-hub-modal"
      style={{
        position: "fixed",
        inset: 0,
        backgroundColor: "rgba(9, 13, 22, 0.80)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: "12px",
        zIndex: 60,
        overflowY: "auto"
      }}
    >
      <div
        style={{
          backgroundColor: colors.panel,
          color: colors.text,
          border: `2px solid ${colors.border}`,
          borderRadius: "18px",
          padding: "18px",
          maxWidth: "820px",
          width: "100%",
          maxHeight: "90vh",
          overflowY: "auto",
          boxSizing: "border-box"
        }}
      >
        <div
          style={{
            display: "flex",
            flexWrap: "wrap",
            justifyContent: "space-between",
            alignItems: "center",
            gap: "8px",
            marginBottom: "12px"
          }}
        >
          <div>
            <div style={{ fontSize: "11px", fontWeight: 800, color: colors.muted }}>
              ZENSY ASISTENTE BOLIVIA · LABORATORIO INDEPENDIENTE · Bs 0,00 EN CUSTODIA
            </div>
            <h2 id="bolivia-op-hub-title" style={{ margin: "2px 0 0 0", fontSize: "20px" }}>
              Cuenta Zensy, Planes en Bs y Centro de Privacidad Bolivia
            </h2>
          </div>
          <button
            type="button"
            data-testid="bolivia-op-hub-close-btn"
            onClick={onClose}
            style={{
              minHeight: "44px",
              padding: "8px 14px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 800,
              cursor: "pointer"
            }}
          >
            Cerrar ✕
          </button>
        </div>

        <div
          role="tablist"
          aria-label="Secciones de Cuenta, Planes y Privacidad"
          style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "14px" }}
        >
          {(
            [
              ["auth", "1. Ingresar / Continuar con Zensy"],
              ["plans", `2. Planes en Bs & Suma Turnos (${sub.turnsRemaining} disp.)`],
              ["legal", "3. Privacidad, Legal ASFI/SIN y Mis Datos"]
            ] as const
          ).map(([key, label]) => (
            <button
              key={key}
              type="button"
              role="tab"
              aria-selected={section === key}
              data-testid={`bolivia-op-tab-${key}`}
              onClick={() => setSection(key)}
              style={{
                minHeight: "44px",
                padding: "8px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: section === key ? colors.accent : colors.solidMoneyBg,
                color: section === key ? colors.accentText : colors.text,
                fontWeight: 800,
                fontSize: "13px",
                cursor: "pointer"
              }}
            >
              {label}
            </button>
          ))}
        </div>

        {localFeedback && (
          <div
            role="status"
            data-testid="bolivia-op-hub-feedback"
            style={{
              padding: "10px 12px",
              borderRadius: "10px",
              backgroundColor: isErrorFeedback ? colors.dangerBg : colors.okBg,
              color: isErrorFeedback ? colors.dangerText : colors.okText,
              fontSize: "13px",
              fontWeight: 700,
              marginBottom: "12px"
            }}
          >
            {localFeedback}
          </div>
        )}

        {/* SECTION 1: AUTH & "CONTINUAR CON ZENSY" */}
        {section === "auth" && (
          <div style={{ display: "grid", gap: "14px" }}>
            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `2px solid ${colors.accent}`,
                borderRadius: "14px",
                padding: "14px"
              }}
            >
              <div style={{ fontSize: "12px", fontWeight: 800, color: colors.muted }}>
                RECOMENDADO · FEDERACIÓN SEGURA OAUTH 2.1 + PKCE (S256)
              </div>
              <h3 style={{ margin: "4px 0 6px 0", fontSize: "17px" }}>
                Continuar con Zensy (hereda tu perfil + 50 turnos IA gratis cada mes)
              </h3>
              <p style={{ margin: "0 0 10px 0", fontSize: "13px", color: colors.muted }}>
                Nunca entregas tu contraseña de Zensy ni permisos de débito. Se vincula mediante
                cookie segura del navegador y suma <strong>+50 turnos IA mensuales</strong> sobre tu
                plan gratuito o pago.
              </p>
              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "10px" }}>
                <input
                  type="text"
                  aria-label="Nombre o alias para mostrar"
                  data-testid="bolivia-zensy-name-input"
                  value={zensyNameHint}
                  onChange={(e) => setZensyNameHint(e.target.value)}
                  style={{
                    flex: "1 1 220px",
                    minHeight: "44px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    boxSizing: "border-box"
                  }}
                />
              </div>
              <label
                style={{
                  display: "flex",
                  gap: "8px",
                  alignItems: "center",
                  fontSize: "12px",
                  fontWeight: 700,
                  marginBottom: "10px"
                }}
              >
                <input
                  type="checkbox"
                  data-testid="bolivia-mandatory-legal-checkbox"
                  checked={mandatoryLegalChecked}
                  onChange={(e) => setMandatoryLegalChecked(e.target.checked)}
                />
                Acepto la Política de Privacidad (Art. 130 CPE) y los Términos No-EIF / SIAT orientativo.
              </label>
              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                <button
                  type="button"
                  data-testid="bolivia-login-zensy-btn"
                  onClick={() => void handleLoginWithZensy()}
                  style={{
                    minHeight: "48px",
                    padding: "10px 18px",
                    borderRadius: "12px",
                    border: "none",
                    backgroundColor: colors.accent,
                    color: colors.accentText,
                    fontWeight: 800,
                    fontSize: "14px",
                    cursor: "pointer"
                  }}
                >
                  Continuar con Zensy →
                </button>
                <button
                  type="button"
                  data-testid="bolivia-passkey-action-btn"
                  onClick={() => void handleDeviceKeyAction()}
                  style={{
                    minHeight: "48px",
                    padding: "10px 14px",
                    borderRadius: "12px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontWeight: 700,
                    fontSize: "13px",
                    cursor: "pointer"
                  }}
                >
                  {authMe.user?.passkeyEnrolled
                    ? "Llave Dispositivo P-256 Activa ✓"
                    : authMe.authenticated && !authMe.user?.isGuestDemo
                      ? "Vincular Llave Dispositivo (P-256)"
                      : "Ingresar con Llave P-256"}
                </button>
                <button
                  type="button"
                  data-testid="bolivia-guest-continue-btn"
                  onClick={onClose}
                  style={{
                    minHeight: "48px",
                    padding: "10px 14px",
                    borderRadius: "12px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontWeight: 700,
                    fontSize: "13px",
                    cursor: "pointer"
                  }}
                >
                  Probar sin registro (Modo Invitado)
                </button>
              </div>
            </div>

            {/* Direct Bolivia +591 / Email OTP */}
            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "14px",
                padding: "14px"
              }}
            >
              <h3 style={{ margin: "0 0 6px 0", fontSize: "15px" }}>
                Acceso por código único a correo electrónico o celular Bolivia (+591)
              </h3>
              {authMe.emailOtpEnabled && (
                <div
                  data-testid="bolivia-otp-email-live-badge"
                  style={{
                    marginBottom: "8px",
                    padding: "6px 10px",
                    borderRadius: "8px",
                    backgroundColor: colors.okBg,
                    color: colors.okText,
                    fontSize: "12px",
                    fontWeight: 700
                  }}
                >
                  Correo OTP en vivo activo: escribe tu correo electrónico para recibir tu código de 6 dígitos al instante.
                </div>
              )}
              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "8px" }}>
                <input
                  type="text"
                  aria-label="Correo electrónico o celular +591"
                  data-testid="bolivia-otp-identifier-input"
                  placeholder="tu-correo@dominio.com o +59170055443"
                  value={otpIdentifier}
                  onChange={(e) => setOtpIdentifier(e.target.value)}
                  style={{
                    flex: "1 1 190px",
                    minHeight: "44px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    boxSizing: "border-box"
                  }}
                />
                <input
                  type="text"
                  aria-label="Tu nombre o alias"
                  value={otpDisplayName}
                  onChange={(e) => setOtpDisplayName(e.target.value)}
                  placeholder="Tu nombre"
                  style={{
                    flex: "1 1 140px",
                    minHeight: "44px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    boxSizing: "border-box"
                  }}
                />
                <input
                  type="text"
                  aria-label="Código de referido opcional (+30 turnos)"
                  value={otpReferralCode}
                  onChange={(e) => setOtpReferralCode(e.target.value)}
                  placeholder="Código referido (opc.)"
                  style={{
                    flex: "1 1 140px",
                    minHeight: "44px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    boxSizing: "border-box"
                  }}
                />
                <button
                  type="button"
                  data-testid="bolivia-otp-request-btn"
                  onClick={() => void handleRequestOtp()}
                  style={{
                    minHeight: "44px",
                    padding: "8px 14px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  Enviar Código 6 dígitos
                </button>
              </div>
              {otpPreviewBanner && (
                <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 700, marginBottom: "8px" }}>
                  {otpPreviewBanner}
                </div>
              )}
              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                <input
                  type="text"
                  aria-label="Código OTP de 6 dígitos"
                  data-testid="bolivia-otp-code-input"
                  placeholder="Código 6 dígitos"
                  value={otpCodeInput}
                  onChange={(e) => setOtpCodeInput(e.target.value)}
                  style={{
                    width: "160px",
                    minHeight: "44px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text
                  }}
                />
                <button
                  type="button"
                  data-testid="bolivia-otp-verify-btn"
                  onClick={() => void handleVerifyOtp()}
                  style={{
                    minHeight: "44px",
                    padding: "8px 14px",
                    borderRadius: "10px",
                    border: "none",
                    backgroundColor: colors.accent,
                    color: colors.accentText,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  Verificar e Ingresar
                </button>
              </div>
            </div>

            {authMe.authenticated && authMe.user && !authMe.user.isGuestDemo && (
              <div
                data-testid="bolivia-active-account-card"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "14px",
                  padding: "14px",
                  fontSize: "13px"
                }}
              >
                <div>
                  <strong>Cuenta activa:</strong> {authMe.user.displayName} (
                  <code>{authMe.user.authMethod}</code> · Estado: <code>{authMe.user.zensyKycTier}</code>)
                  · Código para invitar (+30 turnos): <code>{authMe.user.referralCode}</code>
                </div>
                <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginTop: "10px" }}>
                  <button
                    type="button"
                    onClick={() => void handleLogout(true)}
                    style={{
                      minHeight: "40px",
                      padding: "6px 12px",
                      borderRadius: "8px",
                      border: `1px solid ${colors.border}`,
                      backgroundColor: colors.panel,
                      color: colors.text,
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    Cerrar otras sesiones ({authMe.activeSessions.length})
                  </button>
                  <button
                    type="button"
                    data-testid="bolivia-logout-btn"
                    onClick={() => void handleLogout(false)}
                    style={{
                      minHeight: "40px",
                      padding: "6px 12px",
                      borderRadius: "8px",
                      border: `1px solid ${colors.border}`,
                      backgroundColor: colors.dangerBg,
                      color: colors.dangerText,
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    Cerrar sesión
                  </button>
                </div>
              </div>
            )}
          </div>
        )}

        {/* SECTION 2: PLANS IN BS + FOUNDER PROMO + PREPAID QR BS 5 + DATA-FOR-QUOTA */}
        {section === "plans" && (
          <div style={{ display: "grid", gap: "14px" }}>
            <div
              data-testid="bolivia-quota-summary-strip"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "14px",
                padding: "14px",
                display: "flex",
                flexWrap: "wrap",
                justifyContent: "space-between",
                gap: "10px"
              }}
            >
              <div>
                <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
                  PLAN Y CUOTA MENSUAL ACTIVA ({sub.periodYm})
                </div>
                <div style={{ fontSize: "19px", fontWeight: 800 }}>
                  {sub.planTitleEs} · {formatMoneyMinor(sub.effectiveMonthlyPriceBsMinor)}/mes
                </div>
                <div style={{ fontSize: "12px", color: colors.muted }}>
                  Base {sub.basePlanTurns} + Bono Zensy {sub.zensyLinkedBonusTurns} + Recarga QR{" "}
                  {sub.prepaidPackTurns} + Bonus Datos {sub.dataContributionBonusTurns} + Referidos{" "}
                  {sub.referralBonusTurns} = <strong>{sub.totalEffectiveTurns} turnos</strong>
                </div>
              </div>
              <div style={{ textAlign: "right" }}>
                <div style={{ fontSize: "22px", fontWeight: 800 }}>
                  {sub.turnsRemaining} disponibles
                </div>
                <div style={{ fontSize: "12px", color: colors.okText, fontWeight: 700 }}>
                  Cupos Fundador restantes: {sub.founderSlotsRemainingOf500}/500
                </div>
              </div>
            </div>

            <label
              style={{
                display: "flex",
                gap: "8px",
                alignItems: "center",
                fontSize: "12px",
                fontWeight: 700
              }}
            >
              <input
                type="checkbox"
                checked={billingTermsChecked}
                onChange={(e) => setBillingTermsChecked(e.target.checked)}
              />
              Confirmo las Condiciones Comerciales en Bs (Ley N° 453 · pago manual QR $imple sin cobro
              automático; en este laboratorio se concilia en modo simulación sin cargo bancario real).
            </label>

            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 220px), 1fr))",
                gap: "12px"
              }}
            >
              {/* Plan Gratis */}
              <div
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "14px",
                  padding: "14px"
                }}
              >
                <div style={{ fontSize: "12px", fontWeight: 800, color: colors.muted }}>
                  ENTRADA SIN TARJETA
                </div>
                <h3 style={{ margin: "4px 0", fontSize: "17px" }}>Gratis · Bs 0/mes</h3>
                <ul style={{ paddingLeft: "18px", fontSize: "12px", margin: "8px 0" }}>
                  <li>Bóveda QR y Escudo Anti-Quishing ilimitados</li>
                  <li>25 turnos Copiloto IA / mes (+50 si vinculas Zensy)</li>
                  <li>Hasta 15 facturas SIAT / mes</li>
                </ul>
                <button
                  type="button"
                  data-testid="bolivia-select-plan-FREE_BO"
                  onClick={() => void handleSelectPlan("FREE_BO")}
                  style={{
                    width: "100%",
                    minHeight: "44px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  {sub.planCode === "FREE_BO" ? "Plan Actual (Bs 0)" : "Pasar a Gratis en 1 clic"}
                </button>
              </div>

              {/* Plan Personal & F-110 */}
              <div
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `2px solid ${colors.accent}`,
                  borderRadius: "14px",
                  padding: "14px"
                }}
              >
                <div style={{ fontSize: "11px", fontWeight: 800, color: colors.accent }}>
                  {hasFounderSlotsAvailable
                    ? "★ PROMO PRIMEROS 500 FUNDADORES (12 MESES)"
                    : "TARIFA ESTÁNDAR MENSUAL"}
                </div>
                <h3 style={{ margin: "4px 0", fontSize: "17px" }}>
                  Personal &amp; F-110 · {hasFounderSlotsAvailable ? "Bs 9,90/mes " : "Bs 19/mes"}
                  {hasFounderSlotsAvailable && (
                    <span style={{ fontSize: "12px", textDecoration: "line-through", color: colors.muted }}>
                      Bs 19
                    </span>
                  )}
                </h3>
                <ul style={{ paddingLeft: "18px", fontSize: "12px", margin: "8px 0" }}>
                  <li>250 turnos Copiloto IA + OCR recibos/voz</li>
                  <li>Facturas SIAT ilimitadas + ZIP Form. 110 v4</li>
                  <li>Pago manual por QR $imple (0 cobro automático)</li>
                </ul>
                <button
                  type="button"
                  data-testid="bolivia-select-plan-PERSONAL_F110"
                  onClick={() => void handleSelectPlan("PERSONAL_F110")}
                  style={{
                    width: "100%",
                    minHeight: "44px",
                    borderRadius: "10px",
                    border: "none",
                    backgroundColor: colors.accent,
                    color: colors.accentText,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  {sub.planCode === "PERSONAL_F110"
                    ? "Plan Personal Activo ✓"
                    : hasFounderSlotsAvailable
                      ? "Activar Fundador Bs 9,90"
                      : "Activar Plan Bs 19"}
                </button>
              </div>

              {/* Plan Mi Negocio / Gremial */}
              <div
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "14px",
                  padding: "14px"
                }}
              >
                <div style={{ fontSize: "11px", fontWeight: 800, color: colors.okText }}>
                  COMERCIANTES, TIENDAS Y ADMINISTRADORES
                </div>
                <h3 style={{ margin: "4px 0", fontSize: "17px" }}>
                  Mi Negocio · {hasFounderSlotsAvailable ? "Bs 25/mes " : "Bs 39/mes"}
                  {hasFounderSlotsAvailable && (
                    <span style={{ fontSize: "12px", textDecoration: "line-through", color: colors.muted }}>
                      Bs 39
                    </span>
                  )}
                </h3>
                <ul style={{ paddingLeft: "18px", fontSize: "12px", margin: "8px 0" }}>
                  <li>600 turnos IA + conciliación váuchers QR</li>
                  <li>Cierre diario Mi Negocio vs. Mi Hogar (1 ledger)</li>
                  <li>Cobranza directa expensas y colegios (0 PII)</li>
                </ul>
                <button
                  type="button"
                  data-testid="bolivia-select-plan-NEGOCIO_GREMIAL"
                  onClick={() => void handleSelectPlan("NEGOCIO_GREMIAL")}
                  style={{
                    width: "100%",
                    minHeight: "44px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  {sub.planCode === "NEGOCIO_GREMIAL"
                    ? "Plan Mi Negocio Activo ✓"
                    : hasFounderSlotsAvailable
                      ? "Activar Fundador Bs 25"
                      : "Activar Plan Bs 39"}
                </button>
              </div>
            </div>

            {/* Active Single-Use QR $imple Billing Order Card (Phase 3 · Ley 453) */}
            {pendingQrOrder && (
              <div
                data-testid="bolivia-billing-qr-order-card"
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `2px solid ${colors.accent}`,
                  borderRadius: "14px",
                  padding: "14px",
                  display: "grid",
                  gap: "12px"
                }}
              >
                <div
                  style={{
                    display: "flex",
                    flexWrap: "wrap",
                    justifyContent: "space-between",
                    alignItems: "center",
                    gap: "8px"
                  }}
                >
                  <div>
                    <div style={{ fontSize: "11px", fontWeight: 800, color: colors.accent }}>
                      ORDEN QR $IMPLE ÚNICA · {pendingQrOrder.orderId} · CRC-16{" "}
                      <code>{pendingQrOrder.crc16Hex}</code>
                    </div>
                    <strong style={{ fontSize: "16px" }}>
                      {pendingQrOrder.titleEs} — {formatMoneyMinor(pendingQrOrder.amountBsMinor)}
                    </strong>
                  </div>
                  <span
                    data-testid="bolivia-billing-qr-order-status"
                    style={{
                      padding: "4px 10px",
                      borderRadius: "999px",
                      fontSize: "12px",
                      fontWeight: 800,
                      backgroundColor:
                        pendingQrOrder.status === "SETTLED" ? colors.okBg : colors.warnBg,
                      color: pendingQrOrder.status === "SETTLED" ? colors.okText : colors.warnText
                    }}
                  >
                    {pendingQrOrder.status === "SETTLED"
                      ? "ABONO CONCILIADO ✓"
                      : "PENDIENTE DE PAGO QR"}
                  </span>
                </div>
                <div
                  style={{
                    display: "flex",
                    flexWrap: "wrap",
                    gap: "14px",
                    alignItems: "center"
                  }}
                >
                  <SimpleQrSvg payload={pendingQrOrder.emvcoQrPayload} sizePx={164} />
                  <div style={{ flex: "1 1 240px", display: "grid", gap: "8px", fontSize: "12px" }}>
                    <div>{pendingQrOrder.noAutoDebitNoticeEs}</div>
                    <div style={{ color: colors.muted }}>
                      Proveedor QR: <code>{pendingQrOrder.providerQrId}</code> · Vence:{" "}
                      <code>{pendingQrOrder.expiresAtIso.slice(0, 19).replace("T", " ")} UTC</code>
                    </div>
                    <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                      <button
                        type="button"
                        data-testid="bolivia-billing-copy-qr-btn"
                        onClick={() => {
                          void globalThis.navigator?.clipboard?.writeText(
                            pendingQrOrder.emvcoQrPayload
                          );
                          showNotice("Cadena EMVCo QR $imple copiada al portapapeles.");
                        }}
                        style={{
                          minHeight: "42px",
                          padding: "8px 12px",
                          borderRadius: "10px",
                          border: `1px solid ${colors.border}`,
                          backgroundColor: colors.panel,
                          color: colors.text,
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        Copiar QR EMVCo
                      </button>
                      <button
                        type="button"
                        data-testid="bolivia-billing-check-status-btn"
                        onClick={() => void handleCheckBillingOrderStatus()}
                        style={{
                          minHeight: "42px",
                          padding: "8px 12px",
                          borderRadius: "10px",
                          border: `1px solid ${colors.border}`,
                          backgroundColor: colors.panel,
                          color: colors.text,
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        Verificar Abono QR
                      </button>
                      {pendingQrOrder.status !== "SETTLED" &&
                        pendingQrOrder.sandboxSimulatorAvailable !== false && (
                          <button
                            type="button"
                            data-testid="bolivia-billing-sandbox-confirm-btn"
                            onClick={() => void handleConfirmSandboxQrOrder()}
                            style={{
                              minHeight: "42px",
                              padding: "8px 14px",
                              borderRadius: "10px",
                              border: "none",
                              backgroundColor: colors.accent,
                              color: colors.accentText,
                              fontWeight: 800,
                              cursor: "pointer"
                            }}
                          >
                            Confirmar Abono QR (Laboratorio)
                          </button>
                        )}
                      <button
                        type="button"
                        onClick={() => setPendingQrOrder(null)}
                        style={{
                          minHeight: "42px",
                          padding: "8px 10px",
                          borderRadius: "10px",
                          border: `1px solid ${colors.border}`,
                          backgroundColor: colors.panel,
                          color: colors.muted,
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        Ocultar QR
                      </button>
                    </div>
                  </div>
                </div>
              </div>
            )}

            {/* Prepaid QR Bs 5 Pack */}
            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "14px",
                padding: "12px 14px",
                display: "flex",
                flexWrap: "wrap",
                justifyContent: "space-between",
                alignItems: "center",
                gap: "10px"
              }}
            >
              <div style={{ fontSize: "13px" }}>
                <strong>¿Solo necesitas turnos puntuales este mes (ej. cierre Form. 110)?</strong>{" "}
                Recarga suelta por QR <strong>Bs 5,00 = +80 turnos IA</strong> válidos 60 días, sin
                suscripción.
              </div>
              <button
                type="button"
                data-testid="bolivia-prepaid-5bs-btn"
                onClick={() => void handlePrepaid5BsPack()}
                style={{
                  minHeight: "44px",
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.panel,
                  color: colors.text,
                  fontWeight: 800,
                  cursor: "pointer"
                }}
              >
                Recargar QR Bs 5 (+80 turnos)
              </button>
            </div>

            {/* Data-for-Quota ("Aporta y Suma Turnos") */}
            <div
              data-testid="bolivia-data-for-quota-card"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "14px",
                padding: "14px"
              }}
            >
              <div
                style={{
                  display: "flex",
                  flexWrap: "wrap",
                  justifyContent: "space-between",
                  alignItems: "center",
                  gap: "8px",
                  marginBottom: "8px"
                }}
              >
                <strong>
                  Programa &ldquo;Aporta y Suma Turnos&rdquo; (hasta +60 turnos gratis/mes · 0% PII)
                </strong>
                <label
                  style={{
                    display: "inline-flex",
                    alignItems: "center",
                    gap: "6px",
                    fontSize: "12px",
                    fontWeight: 700
                  }}
                >
                  <input
                    type="checkbox"
                    data-testid="bolivia-optin-training-toggle"
                    checked={aiOptInAccepted}
                    onChange={(e) =>
                      void handleToggleLegalConsent("AI_TRAINING_OPT_IN_BO", e.target.checked)
                    }
                  />
                  Consentimiento Voluntario 0% PII (Opt-In)
                </label>
              </div>
              <p style={{ margin: "0 0 8px 0", fontSize: "12px", color: colors.muted }}>
                Aporta expresiones genéricas de gastos o servicios (sin nombres propios ni
                direcciones): el filtro tokeniza montos en <code>{"{{metric:*}}"}</code> y suma{" "}
                <strong>+3 a +10 turnos</strong> si pasa validación y no está duplicado.
              </p>
              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
                <select
                  aria-label="Tipo de aporte 0% PII"
                  data-testid="bolivia-contribute-kind-select"
                  value={contribKind}
                  onChange={(e) => setContribKind(e.target.value as DataContributionKindUi)}
                  style={{
                    minHeight: "44px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text
                  }}
                >
                  <option value="RECEIPT_TEMPLATE_BO">Plantilla Recibo Servicio (+10 turnos)</option>
                  <option value="QUISHING_PATTERN_REPORT">Patrón Alerta Quishing (+10 turnos)</option>
                  <option value="A1_CONFIRMED_MODISM">Frase Gasto / Modismo BO (+3 turnos)</option>
                </select>
                <input
                  type="text"
                  aria-label="Ejemplo boliviano limpio sin datos personales"
                  data-testid="bolivia-contribute-input"
                  value={contribSample}
                  onChange={(e) => setContribSample(e.target.value)}
                  style={{
                    flex: "1 1 240px",
                    minHeight: "44px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    boxSizing: "border-box"
                  }}
                />
                <button
                  type="button"
                  data-testid="bolivia-contribute-submit-btn"
                  onClick={() => void handleContributeCleanData()}
                  style={{
                    minHeight: "44px",
                    padding: "8px 14px",
                    borderRadius: "10px",
                    border: "none",
                    backgroundColor: colors.accent,
                    color: colors.accentText,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  Validar 0% PII y Sumar Turnos
                </button>
              </div>
              {contribFeedback && (
                <div
                  data-testid="bolivia-contribute-feedback"
                  style={{ marginTop: "8px", fontSize: "12px", fontWeight: 700 }}
                >
                  {contribFeedback}
                </div>
              )}
            </div>
          </div>
        )}

        {/* SECTION 3: 4 BOLIVIAN LEGAL POLICIES + ARCO EXPORT & ACCOUNT DELETION */}
        {section === "legal" && (
          <div style={{ display: "grid", gap: "12px" }}>
            <div
              style={{
                backgroundColor: colors.warnBg,
                color: colors.warnText,
                borderRadius: "12px",
                padding: "12px",
                fontSize: "12px",
                fontWeight: 700
              }}
            >
              AVISO TRANSPARENTE: Zensy Asistente Bolivia opera como Laboratorio Tecnológico
              Independiente de organización documental y prevención Anti-Quishing (`Bs 0,00` en
              custodia; no es Entidad de Intermediación Financiera bajo Ley N° 393). El organizador
              Formulario 110 v4 es orientativo y debe validarse en el portal oficial SIAT.
            </div>

            {docs.map((doc) => (
              <div
                key={doc.docCode}
                data-testid={`bolivia-legal-doc-${doc.docCode}`}
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div
                  style={{
                    display: "flex",
                    flexWrap: "wrap",
                    justifyContent: "space-between",
                    alignItems: "center",
                    gap: "8px"
                  }}
                >
                  <div>
                    <strong style={{ fontSize: "14px" }}>{doc.titleEs}</strong>
                    <div style={{ fontSize: "11px", color: colors.muted }}>
                      {doc.version} · SHA-256: <code>{doc.sha256Hex.slice(0, 18)}...</code> ·{" "}
                      {doc.mandatoryForAccount ? "Requerido al crear cuenta" : "100% Opcional (Opt-In)"}
                    </div>
                  </div>
                  <div style={{ display: "flex", gap: "8px", alignItems: "center" }}>
                    {!doc.mandatoryForAccount && (
                      <button
                        type="button"
                        onClick={() =>
                          void handleToggleLegalConsent(doc.docCode, !doc.acceptedByCurrentUser)
                        }
                        style={{
                          minHeight: "38px",
                          padding: "6px 10px",
                          borderRadius: "8px",
                          border: `1px solid ${colors.border}`,
                          backgroundColor: doc.acceptedByCurrentUser ? colors.okBg : colors.panel,
                          color: doc.acceptedByCurrentUser ? colors.okText : colors.text,
                          fontSize: "12px",
                          fontWeight: 800,
                          cursor: "pointer"
                        }}
                      >
                        {doc.acceptedByCurrentUser ? "Activo (Revocar)" : "Activar Opt-In"}
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() =>
                        setExpandedDocCode((cur) => (cur === doc.docCode ? null : doc.docCode))
                      }
                      style={{
                        minHeight: "38px",
                        padding: "6px 10px",
                        borderRadius: "8px",
                        border: `1px solid ${colors.border}`,
                        backgroundColor: colors.panel,
                        color: colors.text,
                        fontSize: "12px",
                        fontWeight: 700,
                        cursor: "pointer"
                      }}
                    >
                      {expandedDocCode === doc.docCode ? "Ocultar texto" : "Leer documento"}
                    </button>
                  </div>
                </div>
                <ul style={{ margin: "8px 0 0 0", paddingLeft: "18px", fontSize: "12px" }}>
                  {doc.summaryBulletsEs.map((b, idx) => (
                    <li key={idx}>{b}</li>
                  ))}
                </ul>
                {expandedDocCode === doc.docCode && (
                  <pre
                    style={{
                      marginTop: "8px",
                      padding: "10px",
                      borderRadius: "8px",
                      backgroundColor: colors.panel,
                      border: `1px solid ${colors.border}`,
                      whiteSpace: "pre-wrap",
                      fontSize: "12px"
                    }}
                  >
                    {doc.fullMarkdownEs}
                  </pre>
                )}
              </div>
            ))}

            {/* ARCO Export + Delete */}
            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px",
                display: "grid",
                gap: "10px"
              }}
            >
              <strong style={{ fontSize: "14px" }}>
                Derechos ARCO y Autodeterminación Informativa (Art. 130 CPE Bolivia)
              </strong>
              <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
                <button
                  type="button"
                  data-testid="bolivia-arco-export-btn"
                  onClick={() => void handleExportArcoJson()}
                  style={{
                    minHeight: "42px",
                    padding: "8px 12px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  Descargar mis datos íntegros (JSON)
                </button>
                <input
                  type="text"
                  aria-label="Escribe ELIMINAR MI CUENTA para borrar todo"
                  data-testid="bolivia-account-delete-input"
                  placeholder="Escribe ELIMINAR MI CUENTA"
                  value={deletePhrase}
                  onChange={(e) => setDeletePhrase(e.target.value)}
                  style={{
                    minHeight: "42px",
                    padding: "6px 10px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.panel,
                    color: colors.text
                  }}
                />
                <button
                  type="button"
                  data-testid="bolivia-account-delete-btn"
                  onClick={() => void handleDeleteAccount()}
                  style={{
                    minHeight: "42px",
                    padding: "8px 12px",
                    borderRadius: "10px",
                    border: `1px solid ${colors.border}`,
                    backgroundColor: colors.dangerBg,
                    color: colors.dangerText,
                    fontWeight: 800,
                    cursor: "pointer"
                  }}
                >
                  Eliminar mi cuenta
                </button>
              </div>
              {arcoExportPreview && (
                <pre
                  tabIndex={0}
                  aria-label="Vista previa de exportación JSON ARCO"
                  data-testid="bolivia-arco-export-preview"
                  style={{
                    margin: 0,
                    padding: "10px",
                    borderRadius: "8px",
                    backgroundColor: colors.panel,
                    fontSize: "11px",
                    whiteSpace: "pre-wrap",
                    wordBreak: "break-word"
                  }}
                >
                  {arcoExportPreview}
                </pre>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

export default OperationalAuthBillingLegalModal;
