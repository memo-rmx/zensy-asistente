export type HostShellMode = "sandbox" | "zensy_app_v1" | "zensy_app_v2";

export type WidgetDataState =
  | "loading"
  | "populated"
  | "empty"
  | "insufficient_data"
  | "stale"
  | "error"
  | "partial";

export type VaultState =
  | "PENDIENTE"
  | "REQUIERE_REVISION"
  | "VENCIDO"
  | "EN_PROCESO"
  | "PAGADO"
  | "ARCHIVADO";

export type AntiQuishingLevel =
  | "VERIFIED_MERCHANT"
  | "KNOWN_RECIPIENT"
  | "NEW_RECIPIENT_REVIEW"
  | "QUISHING_SUSPECT_MISMATCH";

export type BillerEcosystem =
  | "LIBELULA_TODOTIX"
  | "SINTESIS_PAGOSNET"
  | "PAGOFACIL"
  | "OPEN_BCB"
  | "RUAT_REMINDER_ONLY"
  | "UNIVIDA_SOAT_REMINDER_ONLY";

export type GroupCollectionKind = "CONDO_EXPENSA" | "SCHOOL_FEE_OPAQUE";

export type UnitConciliationState =
  | "PENDIENTE"
  | "EN_PROCESO"
  | "CONCILIADO_DIRECTO"
  | "EXCEPCION_MONTO"
  | "VENCIDO";

export type LedgerEnvelopeScope =
  | "HOUSEHOLD_EXPENSE"
  | "HOUSEHOLD_INCOME"
  | "MERCHANT_SALE_QR"
  | "MERCHANT_RESTOCK_COGS"
  | "INTERNAL_MARGIN_TO_HOUSEHOLD";

export interface ProviderDecryptedQrCobro {
  idQR: string;
  codMoneda: "BOB" | "USD";
  importeMinor: number;
  glosa: string;
  codEIF: string;
  cuentaDestino: string;
  cuentaDestinoMasked: string;
  titularDestino: string;
  ciDestinatario: string;
  fechaVencimientoIso: string;
  usoUnico: boolean;
  codigoLectura: string;
}

export interface VaultQrItem {
  id: string;
  userId: string;
  rawQrSha256: string;
  encryptedRawQr: string;
  qrKind: string;
  usoUnico: boolean;
  state: VaultState;
  antiQuishLevel: AntiQuishingLevel;
  antiQuishReason: string;
  decryptedCobro: ProviderDecryptedQrCobro | null;
  sourceHint: string;
  userNote: string;
  plannerCommitmentId: string | null;
  railStage: string;
  atsAfterMinor: number | null;
  atsReliable: boolean;
}

export interface SiatInvoiceRecord {
  id: string;
  userId: string;
  nitEmisor: string;
  cuf: string;
  numeroFactura: string;
  docKind: string;
  issuedDateIso: string;
  totalMinor: number;
  rcIvaBaseMinor: number;
  credit13Minor: number;
  fiscalState: string;
  within120Days: boolean;
  linkedPlannerTxIds: string[];
  nitComprador?: string;
  buyerEligibleF110?: boolean;
}

export interface DirectUnitPaymentSlot {
  slotId: string;
  opaqueUnitCode: string;
  expectedMinor: number;
  settledMinor: number;
  directBeneficiaryAccountMasked: string;
  providerQrReference: string;
  state: UnitConciliationState;
  exceptionReasonEs: string | null;
}

export interface DirectBeneficiaryCollection {
  collectionId: string;
  adminUserId: string;
  kind: GroupCollectionKind;
  periodKey: string;
  beneficiaryMerchantId: string;
  beneficiaryLegalName: string;
  beneficiaryCodEif: string;
  beneficiaryCuentaMasked: string;
  zensyCustodyMinor: 0;
  slots: DirectUnitPaymentSlot[];
}

export interface PasanakuTurnNote {
  turnNumber: number;
  participantAlias: string;
  dueDateIso: string;
  manualPeerReceiptNote: string;
  markedDoneManually: boolean;
}

export interface ZeroCustodyPasanakuNotebook {
  notebookId: string;
  creatorUserId: string;
  groupAlias: string;
  nonCustodialDisclaimerAccepted: boolean;
  legalNoticeEs: string;
  turns: PasanakuTurnNote[];
}

export interface TaggedLedgerEntry {
  txId: string;
  amountMinor: number;
  scope: LedgerEnvelopeScope;
  description: string;
}

export interface SingleLedgerGremialCloseSummary {
  grossMerchantSalesMinor: number;
  merchantRestockCogsMinor: number;
  netMerchantMarginMinor: number;
  internalMarginTransferredToHomeMinor: number;
  merchantRetainedOperatingMinor: number;
  householdIncomePlusTransfersMinor: number;
  householdExpensesMinor: number;
  householdNetOperatingMinor: number;
  consolidatedSingleLedgerNetMinor: number;
}

export interface SingleCountBudgetViewDto {
  postedExpensesMinor: number;
  reservedCommitmentsMinor: number;
  fiscalBackedPortionMinor: number;
  availableToSpendMinor: number | null;
  atsReliable: boolean;
}

export interface BoliviaWorkspaceSnapshot {
  userId: string;
  productTitle: string;
  fastAuthFrozen: boolean;
  defaultDemoDeviceKeyId: string;
  remainingAiTurns: number;
  maxAiTurns: number;
  daysUntilF110Deadline: number;
  budgetView: SingleCountBudgetViewDto;
  vaultItems: VaultQrItem[];
  siatInvoices: SiatInvoiceRecord[];
  directCollections: DirectBeneficiaryCollection[];
  pasanakuNotebooks: ZeroCustodyPasanakuNotebook[];
  gremialEntries: TaggedLedgerEntry[];
  gremialSummary: SingleLedgerGremialCloseSummary;
  valid120dRcIva13Minor: number;
  cartMinSubtotalMinor?: number;
}

export interface BoliviaHostShellAdapter {
  mode: HostShellMode;
  onCleanReshare?: (item: VaultQrItem) => void;
  onAuditEvent?: (eventName: string, bucketMeta: Record<string, string>) => void;
}

export function formatMoneyMinor(minor: number, currency: "BOB" | "USD" = "BOB"): string {
  const big = BigInt(Math.trunc(minor));
  const sign = big < 0n ? "-" : "";
  const abs = big < 0n ? -big : big;
  const whole = abs / 100n;
  const cents = String(abs % 100n).padStart(2, "0");
  if (currency === "USD") {
    return `${sign}USD ${Number(whole).toLocaleString("en-US")}.${cents}`;
  }
  return `${sign}Bs ${Number(whole).toLocaleString("es-BO")},${cents}`;
}

export function formatPlainDecimalMinor(minor: number): string {
  const big = BigInt(Math.trunc(minor));
  const abs = big < 0n ? -big : big;
  return `${big < 0n ? "-" : ""}${abs / 100n}.${String(abs % 100n).padStart(2, "0")}`;
}

export function computeRcIva13MinorHalfEven(baseMinor: number): number {
  const b = BigInt(Math.max(0, Math.trunc(baseMinor)));
  const prod = b * 13n;
  const quot = prod / 100n;
  const rem = prod % 100n;
  if (rem > 50n) return Number(quot + 1n);
  if (rem < 50n) return Number(quot);
  return quot % 2n === 0n ? Number(quot) : Number(quot + 1n);
}

export function parseBoundedDecimalStringToMinor(raw: string): number {
  const trimmed = raw.trim();
  const match = /^(\d{1,10})(?:\.(\d{1,2}))?$/.exec(trimmed);
  if (!match) return 0;
  const whole = BigInt(match[1] ?? "0");
  const frac = (match[2] ?? "").padEnd(2, "0");
  return Number(whole * 100n + BigInt(frac));
}

export function computeSingleLedgerGremialClose(
  entries: TaggedLedgerEntry[]
): SingleLedgerGremialCloseSummary {
  let sales = 0;
  let cogs = 0;
  let hhIn = 0;
  let hhOut = 0;
  let xferToHome = 0;
  for (const e of entries) {
    if (e.scope === "MERCHANT_SALE_QR") sales += e.amountMinor;
    else if (e.scope === "MERCHANT_RESTOCK_COGS") cogs += e.amountMinor;
    else if (e.scope === "HOUSEHOLD_INCOME") hhIn += e.amountMinor;
    else if (e.scope === "HOUSEHOLD_EXPENSE") hhOut += e.amountMinor;
    else if (e.scope === "INTERNAL_MARGIN_TO_HOUSEHOLD") xferToHome += e.amountMinor;
  }
  const netMargin = sales - cogs;
  const merchantRetained = netMargin - xferToHome;
  const hhTotalIn = hhIn + xferToHome;
  const hhNet = hhTotalIn - hhOut;
  return {
    grossMerchantSalesMinor: sales,
    merchantRestockCogsMinor: cogs,
    netMerchantMarginMinor: netMargin,
    internalMarginTransferredToHomeMinor: xferToHome,
    merchantRetainedOperatingMinor: merchantRetained,
    householdIncomePlusTransfersMinor: hhTotalIn,
    householdExpensesMinor: hhOut,
    householdNetOperatingMinor: hhNet,
    consolidatedSingleLedgerNetMinor: merchantRetained + hhNet
  };
}

export function escapeCanonicalJsonString(s: string): string {
  let out = "";
  for (let i = 0; i < s.length; i += 1) {
    const ch = s[i]!;
    const code = s.charCodeAt(i);
    if (ch === "\\") out += "\\\\";
    else if (ch === '"') out += '\\"';
    else if (ch === "\b") out += "\\b";
    else if (ch === "\f") out += "\\f";
    else if (ch === "\n") out += "\\n";
    else if (ch === "\r") out += "\\r";
    else if (ch === "\t") out += "\\t";
    else if (code < 0x20) out += `\\u${code.toString(16).padStart(4, "0")}`;
    else out += ch;
  }
  return out;
}

export function buildCanonicalLinkingJson(params: {
  ciDestinatario: string;
  codEIF: string;
  codMoneda: "BOB" | "USD";
  cuentaDestino: string;
  deviceKeyId: string;
  expiresAtMs: number;
  idQR: string;
  importeMinor: number;
  orderRef: string;
  payerAccountId: string;
  qrRawSha256: string;
  serverNonce: string;
  titularDestino: string;
  v?: number;
}): string {
  const esc = escapeCanonicalJsonString;
  return (
    `{"ciDestinatario":"${esc(params.ciDestinatario)}",` +
    `"codEIF":"${esc(params.codEIF)}",` +
    `"codMoneda":"${params.codMoneda}",` +
    `"cuentaDestino":"${esc(params.cuentaDestino)}",` +
    `"deviceKeyId":"${esc(params.deviceKeyId)}",` +
    `"expiresAtMs":${params.expiresAtMs},` +
    `"idQR":"${esc(params.idQR)}",` +
    `"importeMinor":${params.importeMinor},` +
    `"orderRef":"${esc(params.orderRef)}",` +
    `"payerAccountId":"${esc(params.payerAccountId)}",` +
    `"qrRawSha256":"${esc(params.qrRawSha256)}",` +
    `"serverNonce":"${esc(params.serverNonce)}",` +
    `"titularDestino":"${esc(params.titularDestino)}",` +
    `"v":${params.v ?? 1}}`
  );
}

export function cryptoRandomHex(byteLen = 12): string {
  const arr = new Uint8Array(byteLen);
  globalThis.crypto.getRandomValues(arr);
  return Array.from(arr, (b) => b.toString(16).padStart(2, "0")).join("");
}

export async function sha256HexBrowser(text: string): Promise<string> {
  const digest = await globalThis.crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
}

function bytesToBase64(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i] ?? 0);
  }
  return btoa(binary);
}

export async function createBrowserP256Signer(): Promise<{
  keyId: string;
  publicKeySpkiBase64: string;
  signCanonical: (canonicalJson: string) => Promise<string>;
}> {
  const nativeBridge = (
    globalThis as unknown as {
      ZensyNativeBridge?: {
        getOrCreateStrongBoxKeyJson?: () => string;
        signCanonicalDerBase64?: (canonicalJson: string) => string;
      };
    }
  ).ZensyNativeBridge;
  if (
    nativeBridge &&
    typeof nativeBridge.getOrCreateStrongBoxKeyJson === "function" &&
    typeof nativeBridge.signCanonicalDerBase64 === "function"
  ) {
    try {
      const meta = JSON.parse(nativeBridge.getOrCreateStrongBoxKeyJson()) as {
        keyId?: string;
        publicKeySpkiBase64?: string;
      };
      if (meta.keyId && meta.publicKeySpkiBase64) {
        return {
          keyId: meta.keyId,
          publicKeySpkiBase64: meta.publicKeySpkiBase64,
          signCanonical: async (canonicalJson: string) => {
            const sig = nativeBridge.signCanonicalDerBase64!(canonicalJson);
            if (!sig) throw new Error("STRONGBOX_SIGN_FAILED");
            return sig;
          }
        };
      }
    } catch {
      // Fallback to WebCrypto P-256 if native keystore unavailable
    }
  }

  const kp = await globalThis.crypto.subtle.generateKey(
    { name: "ECDSA", namedCurve: "P-256" },
    false,
    ["sign", "verify"]
  );
  const spkiBuf = await globalThis.crypto.subtle.exportKey("spki", kp.publicKey);
  const keyId = `web_p256_${cryptoRandomHex(6)}`;
  return {
    keyId,
    publicKeySpkiBase64: bytesToBase64(new Uint8Array(spkiBuf)),
    signCanonical: async (canonicalJson: string) => {
      const sigBuf = await globalThis.crypto.subtle.sign(
        { name: "ECDSA", hash: "SHA-256" },
        kp.privateKey,
        new TextEncoder().encode(canonicalJson)
      );
      return bytesToBase64(new Uint8Array(sigBuf));
    }
  };
}

export async function createReadOnlyMicroProxyP256Signer(): Promise<{
  keyId: string;
  publicKeySpkiBase64: string;
  hardwareBacked: boolean;
  signPipePayload: (pipePayload: string) => Promise<string>;
}> {
  const nativeBridge = (
    globalThis as unknown as {
      ZensyNativeBridge?: {
        getOrCreateReadOnlyStrongBoxKeyJson?: () => string;
        signReadOnlyMicroProxyDerBase64?: (pipePayload: string) => string;
      };
    }
  ).ZensyNativeBridge;
  if (
    nativeBridge &&
    typeof nativeBridge.getOrCreateReadOnlyStrongBoxKeyJson === "function" &&
    typeof nativeBridge.signReadOnlyMicroProxyDerBase64 === "function"
  ) {
    try {
      const meta = JSON.parse(nativeBridge.getOrCreateReadOnlyStrongBoxKeyJson()) as {
        keyId?: string;
        publicKeySpkiBase64?: string;
        hardwareBacked?: boolean;
      };
      if (meta.keyId && meta.publicKeySpkiBase64) {
        return {
          keyId: meta.keyId,
          publicKeySpkiBase64: meta.publicKeySpkiBase64,
          hardwareBacked: meta.hardwareBacked ?? true,
          signPipePayload: async (pipePayload: string) => {
            const sig = nativeBridge.signReadOnlyMicroProxyDerBase64!(pipePayload);
            if (!sig) throw new Error("STRONGBOX_RO_SIGN_FAILED");
            return sig;
          }
        };
      }
    } catch {
      // Fallback to WebCrypto P-256 on desktop browser
    }
  }

  const kp = await globalThis.crypto.subtle.generateKey(
    { name: "ECDSA", namedCurve: "P-256" },
    false,
    ["sign", "verify"]
  );
  const spkiBuf = await globalThis.crypto.subtle.exportKey("spki", kp.publicKey);
  const keyId = `zfold7_web_ro_${cryptoRandomHex(4)}`;
  return {
    keyId,
    publicKeySpkiBase64: bytesToBase64(new Uint8Array(spkiBuf)),
    hardwareBacked: false,
    signPipePayload: async (pipePayload: string) => {
      // Convert WebCrypto IEEE P1363 (r||s 64 bytes) to ASN.1 DER expected by Java SHA256withECDSA
      const rawSig = new Uint8Array(
        await globalThis.crypto.subtle.sign(
          { name: "ECDSA", hash: "SHA-256" },
          kp.privateKey,
          new TextEncoder().encode(pipePayload)
        )
      );
      return bytesToBase64(p1363ToDerEcdsa(rawSig));
    }
  };
}

function p1363ToDerEcdsa(sig64: Uint8Array): Uint8Array {
  if (sig64.length !== 64) return sig64;
  const encodeInt = (slice: Uint8Array): Uint8Array => {
    let start = 0;
    while (start < slice.length - 1 && slice[start] === 0) start += 1;
    const trimmed = slice.slice(start);
    if ((trimmed[0] ?? 0) >= 0x80) {
      const padded = new Uint8Array(trimmed.length + 1);
      padded[0] = 0;
      padded.set(trimmed, 1);
      return padded;
    }
    return trimmed;
  };
  const r = encodeInt(sig64.slice(0, 32));
  const s = encodeInt(sig64.slice(32, 64));
  const seqLen = 2 + r.length + 2 + s.length;
  const der = new Uint8Array(2 + seqLen);
  let o = 0;
  der[o++] = 0x30;
  der[o++] = seqLen;
  der[o++] = 0x02;
  der[o++] = r.length;
  der.set(r, o);
  o += r.length;
  der[o++] = 0x02;
  der[o++] = s.length;
  der.set(s, o);
  return der;
}

export function isAllowedSiatUrl(raw: string): URL | null {
  try {
    const u = new URL(raw.trim());
    if (u.protocol !== "https:") return null;
    const h = u.hostname.toLowerCase();
    if (h !== "siat.impuestos.gob.bo" && h !== "pilotosiat.impuestos.gob.bo") return null;
    if (u.pathname !== "/consulta/QR") return null;
    return u;
  } catch {
    return null;
  }
}

export function isValidOpaqueSchoolUnit(code: string): boolean {
  const clean = code.trim().toUpperCase();
  if (!/^ALU-[A-Z0-9]{4,12}$/.test(clean)) return false;
  if (/(NIÑO|NINO|NIÑA|NINA|HIJO|HIJA|ALUMN|ESTUD|MENOR|COLEGIO|CURSO)/i.test(clean)) {
    return false;
  }
  const suffix = clean.slice(4);
  return /[A-Z]/.test(suffix) && /[0-9]/.test(suffix);
}
