import type { Auth, GoogleAuthProvider, User } from "@firebase/auth";

export const DEFAULT_CORP_ALLOWED_DOMAIN = "9corps.com";

export interface CorpFirebasePublicConfig {
  readonly apiKey: string;
  readonly authDomain: string;
  readonly projectId: string;
  readonly appId: string;
}

export interface CorpSsoStatus {
  readonly required: boolean;
  readonly authenticated: boolean;
  readonly allowedDomain: string;
  readonly email: string | null;
  readonly displayName: string | null;
  readonly photoUrl: string | null;
  readonly firebaseConfig: CorpFirebasePublicConfig | null;
}

interface LoadedFirebaseClient {
  readonly auth: Auth;
  readonly provider: GoogleAuthProvider;
  readonly authMod: typeof import("@firebase/auth");
  readonly configKey: string;
}

let cachedClient: LoadedFirebaseClient | null = null;
let loadingPromise: Promise<LoadedFirebaseClient> | null = null;

function buildApiUrl(apiBaseUrl: string | undefined, path: string): string {
  const base = (apiBaseUrl ?? "").trim().replace(/\/+$/, "");
  return `${base}${path}`;
}

export function isLoopbackHost(): boolean {
  if (typeof window === "undefined") return false;
  const host = window.location.hostname.toLowerCase();
  return host === "localhost" || host === "127.0.0.1";
}

export function isForcedAuthGateQuery(): boolean {
  if (typeof window === "undefined") return false;
  try {
    return new URLSearchParams(window.location.search).get("authGate") === "1";
  } catch {
    return false;
  }
}

export function isAllowedCorpEmail(email: string | null | undefined, allowedDomain: string): boolean {
  const normalized = (email ?? "").trim().toLowerCase();
  const domain = allowedDomain.trim().toLowerCase() || DEFAULT_CORP_ALLOWED_DOMAIN;
  return Boolean(normalized && normalized.endsWith(`@${domain}`));
}

export async function fetchCorpSsoStatus(apiBaseUrl?: string): Promise<CorpSsoStatus | null> {
  try {
    const resp = await fetch(buildApiUrl(apiBaseUrl, "/api/bolivia/v1/auth/corp-sso/status"), {
      method: "GET",
      credentials: "same-origin",
      headers: { Accept: "application/json" }
    });
    const ct = resp.headers.get("content-type")?.toLowerCase() ?? "";
    if (!resp.ok || !ct.includes("application/json")) {
      return null;
    }
    const raw = (await resp.json()) as Partial<CorpSsoStatus>;
    if (typeof raw.required !== "boolean") return null;
    return {
      required: raw.required,
      authenticated: Boolean(raw.authenticated),
      allowedDomain: (raw.allowedDomain || DEFAULT_CORP_ALLOWED_DOMAIN).toLowerCase(),
      email: raw.email ?? null,
      displayName: raw.displayName ?? null,
      photoUrl: raw.photoUrl ?? null,
      firebaseConfig: raw.firebaseConfig ?? null
    };
  } catch {
    return null;
  }
}

export async function preloadCorpFirebaseAuth(
  config: CorpFirebasePublicConfig,
  allowedDomain: string
): Promise<LoadedFirebaseClient> {
  const key = `${config.projectId}|${config.authDomain}|${config.apiKey}|${allowedDomain}`;
  if (cachedClient && cachedClient.configKey === key) {
    return cachedClient;
  }
  if (loadingPromise) {
    return loadingPromise;
  }
  loadingPromise = (async () => {
    const [{ getApps, initializeApp }, authMod] = await Promise.all([
      import("@firebase/app"),
      import("@firebase/auth")
    ]);
    const app = getApps().length > 0 ? getApps()[0]! : initializeApp(config);
    const auth = authMod.getAuth(app);
    const provider = new authMod.GoogleAuthProvider();
    provider.setCustomParameters({
      hd: allowedDomain || DEFAULT_CORP_ALLOWED_DOMAIN,
      prompt: "select_account"
    });
    const client: LoadedFirebaseClient = { auth, provider, authMod, configKey: key };
    cachedClient = client;
    return client;
  })();
  try {
    return await loadingPromise;
  } finally {
    loadingPromise = null;
  }
}

async function exchangeVerifiedFirebaseUser(
  user: User,
  allowedDomain: string,
  authMod: typeof import("@firebase/auth"),
  auth: Auth,
  apiBaseUrl?: string
): Promise<CorpSsoStatus> {
  const email = (user.email ?? "").trim().toLowerCase();
  if (!user.emailVerified || !isAllowedCorpEmail(email, allowedDomain)) {
    const shown = email || "cuenta sin correo";
    try {
      await authMod.signOut(auth);
    } catch {
      // ignore sign-out error
    }
    throw new Error(
      `Acceso denegado para ${shown}. Este entorno solo permite cuentas corporativas de Google @${allowedDomain}.`
    );
  }

  const idToken = await user.getIdToken(true);
  const resp = await fetch(buildApiUrl(apiBaseUrl, "/api/bolivia/v1/auth/corp-sso/session"), {
    method: "POST",
    credentials: "same-origin",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
      Authorization: `Bearer ${idToken}`
    },
    body: JSON.stringify({})
  });

  if (!resp.ok) {
    let detail = `Error de autorización corporativa (${resp.status}).`;
    try {
      const body = (await resp.json()) as { detail?: string; error?: string };
      if (body.detail) detail = body.detail;
      else if (body.error) detail = body.error;
    } catch {
      // ignore non-JSON error
    }
    try {
      await authMod.signOut(auth);
    } catch {
      // ignore sign-out error
    }
    throw new Error(detail);
  }

  const data = (await resp.json()) as CorpSsoStatus;
  return {
    required: true,
    authenticated: Boolean(data.authenticated),
    allowedDomain: data.allowedDomain || allowedDomain,
    email: data.email ?? email,
    displayName: data.displayName ?? user.displayName ?? email.split("@")[0] ?? "9Corps",
    photoUrl: data.photoUrl ?? user.photoURL ?? null,
    firebaseConfig: data.firebaseConfig ?? null
  };
}

export async function consumePendingRedirectSignIn(
  config: CorpFirebasePublicConfig,
  allowedDomain: string,
  apiBaseUrl?: string
): Promise<CorpSsoStatus | null> {
  const client = await preloadCorpFirebaseAuth(config, allowedDomain);
  const result = await client.authMod.getRedirectResult(client.auth);
  if (!result?.user) return null;
  return exchangeVerifiedFirebaseUser(
    result.user,
    allowedDomain,
    client.authMod,
    client.auth,
    apiBaseUrl
  );
}

/**
 * Starts Google Workspace `@9corps.com` Sign-In. Uses already-preloaded Firebase Auth when warm so
 * `signInWithPopup` runs inside the synchronous user click gesture (avoiding popup blockers).
 */
export async function signInWithCorpGoogle(
  config: CorpFirebasePublicConfig,
  allowedDomain: string,
  apiBaseUrl?: string
): Promise<CorpSsoStatus | null> {
  const client =
    cachedClient && cachedClient.configKey === `${config.projectId}|${config.authDomain}|${config.apiKey}|${allowedDomain}`
      ? cachedClient
      : await preloadCorpFirebaseAuth(config, allowedDomain);

  try {
    const cred = await client.authMod.signInWithPopup(client.auth, client.provider);
    return await exchangeVerifiedFirebaseUser(
      cred.user,
      allowedDomain,
      client.authMod,
      client.auth,
      apiBaseUrl
    );
  } catch (err: unknown) {
    const code = (err as { code?: string } | null)?.code ?? "";
    if (code === "auth/popup-blocked") {
      await client.authMod.signInWithRedirect(client.auth, client.provider);
      return null;
    }
    if (code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request") {
      return null;
    }
    throw err;
  }
}

export async function signOutCorpSession(apiBaseUrl?: string): Promise<void> {
  try {
    await fetch(buildApiUrl(apiBaseUrl, "/api/bolivia/v1/auth/corp-sso/logout"), {
      method: "POST",
      credentials: "same-origin",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({})
    });
  } catch {
    // proceed to client cleanup regardless
  }
  if (cachedClient) {
    try {
      await cachedClient.authMod.signOut(cachedClient.auth);
    } catch {
      // ignore firebase signout error
    }
  }
}
