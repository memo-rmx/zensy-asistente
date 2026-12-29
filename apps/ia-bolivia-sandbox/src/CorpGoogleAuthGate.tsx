import React, { useEffect, useState } from "react";
import {
  AppetiteAlert,
  AppetiteAmbientCanvas,
  AppetiteBadge,
  AppetiteBrandBackdrop,
  AppetiteGlassLayer,
  AppetiteIcon,
  AppetiteSocialButton,
  useAppetiteTheme
} from "@zensy/share-qr-ui/appetite";
import {
  CorpFirebasePublicConfig,
  CorpSsoStatus,
  DEFAULT_CORP_ALLOWED_DOMAIN,
  consumePendingRedirectSignIn,
  preloadCorpFirebaseAuth,
  signInWithCorpGoogle
} from "./corpSsoClient";

export interface CorpGoogleAuthGateProps {
  readonly allowedDomain?: string;
  readonly firebaseConfig: CorpFirebasePublicConfig | null;
  readonly apiBaseUrl?: string;
  readonly checkingMessage?: string | null;
  readonly errorMessage?: string | null;
  readonly onAuthenticated: (session: CorpSsoStatus) => void;
}

export const CorpGoogleAuthGate: React.FC<CorpGoogleAuthGateProps> = ({
  allowedDomain = DEFAULT_CORP_ALLOWED_DOMAIN,
  firebaseConfig,
  apiBaseUrl,
  checkingMessage = null,
  errorMessage = null,
  onAuthenticated
}) => {
  const { platform } = useAppetiteTheme();
  const [busy, setBusy] = useState(false);
  const [sdkReady, setSdkReady] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);

  const domain = allowedDomain || DEFAULT_CORP_ALLOWED_DOMAIN;
  const effectiveError = localError ?? errorMessage;
  const isBusy = busy || Boolean(checkingMessage);

  useEffect(() => {
    if (!firebaseConfig?.apiKey) return;
    let cancelled = false;
    void (async () => {
      try {
        await preloadCorpFirebaseAuth(firebaseConfig, domain);
        if (!cancelled) setSdkReady(true);
        const redirectSession = await consumePendingRedirectSignIn(
          firebaseConfig,
          domain,
          apiBaseUrl
        );
        if (!cancelled && redirectSession?.authenticated) {
          onAuthenticated(redirectSession);
        }
      } catch (err: unknown) {
        if (!cancelled) {
          const msg =
            (err as { message?: string } | null)?.message ??
            "No se pudo completar el inicio de sesión corporativo con Google.";
          setLocalError(msg);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [firebaseConfig, domain, apiBaseUrl, onAuthenticated]);

  const handleSignIn = async () => {
    setLocalError(null);
    if (!firebaseConfig?.apiKey) {
      setLocalError(
        `Autenticación corporativa @${domain} no disponible en este servidor. Recarga la página o verifica la configuración.`
      );
      return;
    }
    setBusy(true);
    try {
      const session = await signInWithCorpGoogle(firebaseConfig, domain, apiBaseUrl);
      if (session?.authenticated) {
        onAuthenticated(session);
      }
    } catch (err: unknown) {
      const msg =
        (err as { message?: string } | null)?.message ??
        `No se pudo iniciar sesión con tu cuenta corporativa @${domain}.`;
      setLocalError(msg);
    } finally {
      setBusy(false);
    }
  };

  return (
    <main
      data-testid="bolivia-corp-auth-gate"
      aria-label="Inicio de sesión corporativo 9Corps"
      style={{
        position: "relative",
        minHeight: "100dvh",
        width: "100%",
        boxSizing: "border-box",
        display: "grid",
        placeItems: "center",
        padding: "20px 14px",
        backgroundColor: "var(--ap-bg-weak-50, #F4F5F5)",
        color: "var(--ap-text-strong-950, #0E0E0F)",
        fontFamily: "var(--ap-font-body)",
        overflow: "hidden"
      }}
    >
      <AppetiteAmbientCanvas />
      <AppetiteBrandBackdrop />
      <section
        className="ap-sheet-animate"
        style={{
          position: "relative",
          zIndex: 1,
          width: "min(440px, 100%)",
          boxSizing: "border-box",
          borderRadius: "28px",
          padding: "28px 24px",
          backgroundColor: platform === "ios" ? "rgba(255, 255, 255, 0.58)" : "var(--ap-bg-white-0, #FFFFFF)",
          border: platform === "ios" ? "1px solid rgba(255, 255, 255, 0.82)" : "1px solid var(--ap-border-soft-100, #E9E9EA)",
          boxShadow: platform === "android" ? "var(--ap-drop-shadow-xl)" : undefined,
          display: "flex",
          flexDirection: "column",
          gap: "18px"
        }}
      >
        <AppetiteGlassLayer variant="regular" borderRadius="28px" />
        <div
          style={{
            position: "relative",
            zIndex: 1,
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
            flexWrap: "wrap",
            gap: "10px"
          }}
        >
          <div style={{ display: "inline-flex", alignItems: "center", gap: "10px" }}>
            <span
              aria-hidden="true"
              style={{
                width: "38px",
                height: "38px",
                borderRadius: "12px",
                backgroundColor: "var(--ap-brand-solid-fill, #C80053)",
                color: "#FFFFFF",
                display: "inline-flex",
                alignItems: "center",
                justifyContent: "center"
              }}
            >
              <AppetiteIcon name="shield-check" size={20} color="#FFFFFF" />
            </span>
            <span
              className="ap-text-2xl-emphasized"
              style={{
                color: "var(--ap-brand-fg, #C80053)",
                fontWeight: 700,
                letterSpacing: "-0.03em"
              }}
            >
              zensy
            </span>
          </div>
          <AppetiteBadge tone="success" icon="lock">
            ACCESO CORPORATIVO · @{domain.toUpperCase()}
          </AppetiteBadge>
        </div>

        <div style={{ position: "relative", zIndex: 1, display: "flex", flexDirection: "column", gap: "8px" }}>
          <h1
            className="ap-text-2xl-emphasized"
            style={{
              margin: 0,
              color: "var(--ap-text-strong-950, #0E0E0F)"
            }}
          >
            Zensy Asistente Bolivia
          </h1>
          <p
            className="ap-text-sm"
            style={{
              margin: 0,
              color: "var(--ap-text-sub-700, #3B3E4A)"
            }}
          >
            Entorno sandbox interno protegido por SSO corporativo. Inicia sesión con tu cuenta
            verificada de Google Workspace <strong>@{domain}</strong> para acceder a la aplicación y
            a las APIs.
          </p>
        </div>

        {effectiveError && (
          <div style={{ position: "relative", zIndex: 1 }}>
            <AppetiteAlert tone="error" role="alert" testId="bolivia-corp-auth-error">
              {effectiveError}
            </AppetiteAlert>
          </div>
        )}

        {checkingMessage && !effectiveError && (
          <div style={{ position: "relative", zIndex: 1 }}>
            <AppetiteAlert tone="info" role="status" testId="bolivia-corp-auth-status">
              {checkingMessage}
            </AppetiteAlert>
          </div>
        )}

        <div style={{ position: "relative", zIndex: 1 }}>
          <AppetiteSocialButton
            provider="google"
            testId="bolivia-corp-google-signin-btn"
            disabled={isBusy}
            onClick={() => {
              void handleSignIn();
            }}
            label={
              checkingMessage
                ? `Verificando sesión (@${domain})…`
                : busy
                  ? `Abriendo Google (@${domain})…`
                  : `Continuar con Google (@${domain})`
            }
          />
        </div>

        <p
          className="ap-text-xs"
          style={{
            position: "relative",
            zIndex: 1,
            margin: 0,
            paddingTop: "12px",
            borderTop: "1px solid rgba(148, 163, 184, 0.28)",
            color: "var(--ap-text-sub-700, #3B3E4A)",
            textAlign: "center"
          }}
        >
          Appetite UI 2.6 · Liquid Glass · Verificación RS256 en servidor · Solo @{domain}
          {sdkReady ? " · Listo" : ""}
        </p>
      </section>
    </main>
  );
};

export interface CorpVerifiedTopBarProps {
  readonly email: string;
  readonly allowedDomain: string;
  readonly onSignOut: () => void;
}

export const CorpVerifiedTopBar: React.FC<CorpVerifiedTopBarProps> = ({
  email,
  allowedDomain,
  onSignOut
}) => (
  <aside
    data-testid="bolivia-corp-user-bar"
    aria-label="Sesión corporativa verificada"
    style={{
      position: "sticky",
      top: 0,
      zIndex: 55,
      width: "100%",
      boxSizing: "border-box",
      backgroundColor: "rgba(14, 15, 24, 0.78)",
      backdropFilter: "blur(18px) saturate(185%)",
      WebkitBackdropFilter: "blur(18px) saturate(185%)",
      borderBottom: "1px solid rgba(255, 255, 255, 0.16)",
      boxShadow: "inset 0 1px 0 rgba(255,255,255,0.14), inset 0 -1px 0 rgba(200,0,83,0.34)",
      color: "#F8FAFC",
      padding: "6px 14px",
      fontSize: "12px",
      display: "flex",
      alignItems: "center",
      justifyContent: "space-between",
      flexWrap: "wrap",
      gap: "8px",
      fontFamily: "var(--ap-font-body)"
    }}
  >
    <div style={{ display: "flex", alignItems: "center", gap: "8px", minWidth: 0 }}>
      <AppetiteIcon name="shield-check" size={14} color="#4ADE80" />
      <span style={{ fontWeight: 700, color: "#86EFAC" }}>SSO @{allowedDomain}</span>
      <span
        style={{
          color: "#E2E8F0",
          overflow: "hidden",
          textOverflow: "ellipsis",
          whiteSpace: "nowrap"
        }}
        title={email}
      >
        {email}
      </span>
    </div>
    <button
      type="button"
      data-testid="bolivia-corp-signout-btn"
      onClick={onSignOut}
      style={{
        backgroundColor: "transparent",
        color: "#F8FAFC",
        border: "1px solid #48484A",
        borderRadius: "999px",
        padding: "3px 12px",
        fontSize: "12px",
        fontWeight: 600,
        cursor: "pointer",
        display: "inline-flex",
        alignItems: "center",
        gap: "6px"
      }}
    >
      <AppetiteIcon name="log-out" size={13} color="#F8FAFC" />
      <span>Salir</span>
    </button>
  </aside>
);
