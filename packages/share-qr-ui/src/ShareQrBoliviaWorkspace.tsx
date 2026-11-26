import React, { useEffect, useMemo, useState } from "react";
import {
  createInitialSyntheticSnapshot,
  recomputeBudgetSnapshot,
  SAMPLE_SIAT_XML_CRE_HOME,
  SHARE_PRESETS
} from "./syntheticBoliviaState";
import {
  AntiQuishingLevel,
  BillerEcosystem,
  BoliviaHostShellAdapter,
  BoliviaWorkspaceSnapshot,
  buildCanonicalLinkingJson,
  computeRcIva13MinorHalfEven,
  createBrowserP256Signer,
  cryptoRandomHex,
  formatMoneyMinor,
  formatPlainDecimalMinor,
  HostShellMode,
  isAllowedSiatUrl,
  isValidOpaqueSchoolUnit,
  LedgerEnvelopeScope,
  parseBoundedDecimalStringToMinor,
  sha256HexBrowser,
  SiatInvoiceRecord,
  VaultQrItem,
  VaultState,
  WidgetDataState
} from "./types";

const DRAFT_STORAGE_KEY = "zensy_bolivia_share_draft_v1";

export interface ShareQrBoliviaWorkspaceProps {
  apiBaseUrl?: string;
  hostAdapter?: BoliviaHostShellAdapter;
  initialWidgetState?: WidgetDataState;
}

interface PendingChallengeModal {
  item: VaultQrItem;
  challengeId: string;
  canonicalJson: string;
  digestPreview: string;
  serverNonce: string;
  expiresAtMs: number;
  requiresStepUp: boolean;
}

export const ShareQrBoliviaWorkspace: React.FC<ShareQrBoliviaWorkspaceProps> = ({
  apiBaseUrl,
  hostAdapter,
  initialWidgetState = "populated"
}) => {
  const [shellMode, setShellMode] = useState<HostShellMode>(hostAdapter?.mode ?? "sandbox");
  const [darkTheme, setDarkTheme] = useState<boolean>(false);
  const [widgetState, setWidgetState] = useState<WidgetDataState>(initialWidgetState);
  const [activeTab, setActiveTab] = useState<
    "vault" | "siat" | "groups" | "gremial" | "assistant"
  >("vault");
  const [stateFilter, setStateFilter] = useState<VaultState | "ALL">("ALL");
  const [aiEnabled, setAiEnabled] = useState<boolean>(true);
  const [snapshot, setSnapshot] = useState<BoliviaWorkspaceSnapshot>(() =>
    createInitialSyntheticSnapshot()
  );

  // QWB-2 & QWB-3 interactive states
  const [homeUtilityRndMode, setHomeUtilityRndMode] = useState<boolean>(true);
  const [schoolUnitInput, setSchoolUnitInput] = useState<string>("");
  const [billerEco, setBillerEco] = useState<BillerEcosystem>("LIBELULA_TODOTIX");
  const [billerRef, setBillerRef] = useState<string>("DPTO-4B");
  const [billerResultBanner, setBillerResultBanner] = useState<string>("");
  const [pasanakuAliasInput, setPasanakuAliasInput] = useState<string>("");
  const [pasanakuDisclaimerChecked, setPasanakuDisclaimerChecked] = useState<boolean>(false);

  // REQ-142: Persist unsaved manual QR / note form draft across restarts
  const [manualPayloadDraft, setManualPayloadDraft] = useState<string>(() => {
    try {
      return globalThis.localStorage?.getItem(DRAFT_STORAGE_KEY) ?? "";
    } catch {
      return "";
    }
  });
  const [expectedMerchantDraft, setExpectedMerchantDraft] = useState<string>("");
  const [statusBanner, setStatusBanner] = useState<string>(
    "Escudo Anti-Quishing ASFI activo · Descifrado bancario vía riel QRProviderDTO (read-qr)."
  );

  const [challengeModal, setChallengeModal] = useState<PendingChallengeModal | null>(null);
  const [stepUpChecked, setStepUpChecked] = useState<boolean>(false);
  const [lastSignatureProof, setLastSignatureProof] = useState<string>("");

  const [siatInput, setSiatInput] = useState<string>(
    "1028113024|99120|390400112233|2026-11-20|214.00|198.00|AB-CD-12-34|4829104|0|0|0|0"
  );
  const [exportedCsvPreview, setExportedCsvPreview] = useState<string>("");

  const [assistantPrompt, setAssistantPrompt] = useState<string>("");
  const [assistantLog, setAssistantLog] = useState<
    Array<{ prompt: string; reply: string; aiActive: boolean; blocked?: boolean }>
  >([
    {
      prompt: "Estado inicial de seguridad",
      reply:
        "En Zensy Asistente Bolivia tienes 2 QRs verificados listos en Bóveda y 1 QR retenido por alerta ASFI Anti-Quishing (destinatario bancario distinto a FARMACORP S.A.).",
      aiActive: true
    }
  ]);

  useEffect(() => {
    try {
      if (manualPayloadDraft) {
        globalThis.localStorage?.setItem(DRAFT_STORAGE_KEY, manualPayloadDraft);
      } else {
        globalThis.localStorage?.removeItem(DRAFT_STORAGE_KEY);
      }
    } catch {
      // Ignore storage quota errors in restricted sandboxes
    }
  }, [manualPayloadDraft]);

  useEffect(() => {
    if (!apiBaseUrl) return;
    let cancelled = false;
    fetch(`${apiBaseUrl}/api/bolivia/v1/state`, {
      headers: { "X-Zensy-User": "persona_elena_scz" }
    })
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (!cancelled && data && Array.isArray(data.vaultItems)) {
          setSnapshot(data as BoliviaWorkspaceSnapshot);
        }
      })
      .catch(() => {
        // Stay seamlessly on local deterministic engine if backend is offline
      });
    return () => {
      cancelled = true;
    };
  }, [apiBaseUrl]);

  const filteredVaultItems = useMemo(() => {
    if (stateFilter === "ALL") return snapshot.vaultItems;
    return snapshot.vaultItems.filter((i) => i.state === stateFilter);
  }, [snapshot.vaultItems, stateFilter]);

  const colors = darkTheme
    ? {
        bg: "#0B0F17",
        panel: "#131926",
        solidMoneyBg: "#182032",
        text: "#F3F6FC",
        muted: "#B5C0D4",
        border: "#2A354B",
        accent: "#FF2E88",
        accentText: "#0B0F17",
        okBg: "#0E3B2B",
        okText: "#8CF5C6",
        warnBg: "#422C08",
        warnText: "#FFE08A",
        dangerBg: "#4A1220",
        dangerText: "#FFB8C6",
        paperBg: "#1E2534"
      }
    : {
        bg: "#F3F5F9",
        panel: "#FFFFFF",
        solidMoneyBg: "#FFFFFF",
        text: "#111827",
        muted: "#4B5563",
        border: "#D1D5DB",
        accent: "#C80053",
        accentText: "#FFFFFF",
        okBg: "#ECFDF5",
        okText: "#065F46",
        warnBg: "#FFFBEB",
        warnText: "#92400E",
        dangerBg: "#FEF2F2",
        dangerText: "#991B1B",
        paperBg: "#FAF7F0"
      };

  function handleShareIntake(params: {
    rawPayload: string;
    sourceHint: string;
    expectedMerchantHint: string;
    userNote: string;
  }) {
    const raw = params.rawPayload.trim();
    if (!raw) {
      setStatusBanner("Rechazado: el contenido compartido está vacío.");
      return;
    }

    // 1. Strict HTTPS SIAT URL (`isAllowedSiatUrl`) or 12-field SFC pipe -> route straight to SIAT F-110 v4 (`REQ-B13`)
    if (
      isAllowedSiatUrl(raw) !== null ||
      (raw.split("|").length >= 8 && /^\d+$/.test(raw.split("|")[0] ?? ""))
    ) {
      handleImportSiat(raw);
      setActiveTab("siat");
      setStatusBanner(
        "QR fiscal SIAT detectado: enviado al Organizador Formulario 110 v4 (nunca al flujo de pago)."
      );
      return;
    }

    // 2. Arbitrary URLs blocked (`REQ-B04`)
    if (/^https?:\/\//i.test(raw)) {
      setStatusBanner("Bloqueado por seguridad: URL externa arbitraria no es un QR BCB Bolivia válido.");
      return;
    }

    if (raw.length < 18) {
      setStatusBanner("Rechazado: esquema de QR no reconocido por el clasificador determinista.");
      return;
    }

    setSnapshot((prev) => {
      const existing = prev.vaultItems.find(
        (v) => v.encryptedRawQr.endsWith(raw.slice(-10)) && v.usoUnico && v.state !== "ARCHIVADO"
      );
      if (existing) {
        setStatusBanner(`QR único ya registrado en tu Bóveda (${existing.state}). Cero duplicados.`);
        return prev;
      }

      let cobro = {
        idQR: `QRC-CUSTOM-${raw.slice(-6).toUpperCase()}`,
        codMoneda: "BOB" as const,
        importeMinor: 12_500,
        glosa: params.userNote || "COBRO QR COMPARTIDO",
        codEIF: "BSOL",
        cuentaDestino: "7700223344",
        cuentaDestinoMasked: "****3344",
        titularDestino: "COMERCIO VECINAL VERIFICADO",
        ciDestinatario: "5910234",
        fechaVencimientoIso: "2026-11-30T23:59:59-04:00",
        usoUnico: true,
        codigoLectura: "LEC-CUSTOM-01"
      };
      let antiQuishLevel: AntiQuishingLevel = "NEW_RECIPIENT_REVIEW";
      let antiQuishReason =
        "Destinatario nuevo descifrado por el riel: revisa titular y banco antes de firmar.";
      let state: VaultState = "PENDIENTE";

      if (raw === SHARE_PRESETS.CIDRE_TIMEOUT.rawPayload) {
        cobro = {
          idQR: "QRC-CIDRE-50700",
          codMoneda: "BOB",
          importeMinor: 21_400,
          glosa: "PAGO SERVICIO CRE ENERGIA ELECTRICA",
          codEIF: "BCP",
          cuentaDestino: "2015566778",
          cuentaDestinoMasked: "****6778",
          titularDestino: "COOP RURAL DE ELECTRIFICACION CRE R.L.",
          ciDestinatario: "1028113024",
          fechaVencimientoIso: "2026-11-29T23:59:59-04:00",
          usoUnico: true,
          codigoLectura: "LEC-CIDRE-50700"
        };
        antiQuishLevel = "VERIFIED_MERCHANT";
        antiQuishReason =
          "Comercio oficial verificado 4-ojos: COOP RURAL DE ELECTRIFICACION CRE R.L. (NIT 1028113024 · BCP).";
      } else if (raw === SHARE_PRESETS.QUISHING_ATTACK.rawPayload) {
        cobro = {
          idQR: "QRC-FRAUD-661902",
          codMoneda: "BOB",
          importeMinor: 19_900,
          glosa: "FARMACORP PROMO 50% WHATSAPP OFERTA",
          codEIF: "BUNION",
          cuentaDestino: "100009912345",
          cuentaDestinoMasked: "****2345",
          titularDestino: "JUAN CARLOS MAMANI QUISPE",
          ciDestinatario: "8392011",
          fechaVencimientoIso: "2026-11-27T12:00:00-04:00",
          usoUnico: true,
          codigoLectura: "LEC-FRAUD-661902"
        };
        antiQuishLevel = "QUISHING_SUSPECT_MISMATCH";
        antiQuishReason =
          "ALERTA ASFI ANTI-QUISHING: El mensaje menciona a FARMACORP S.A., pero el banco descifró a 'JUAN CARLOS MAMANI QUISPE' (BUNION ****2345).";
        state = "REQUIERE_REVISION";
      } else if (
        params.expectedMerchantHint.toLowerCase().includes("farmacorp") &&
        cobro.ciDestinatario !== "1028395027"
      ) {
        antiQuishLevel = "QUISHING_SUSPECT_MISMATCH";
        antiQuishReason =
          "ALERTA ASFI ANTI-QUISHING: Esperabas pagar a FARMACORP S.A., pero la cuenta destino pertenece a otro titular.";
        state = "REQUIERE_REVISION";
      }

      const newItem: VaultQrItem = {
        id: `vqr_${Date.now().toString(36)}`,
        userId: prev.userId,
        rawQrSha256: `sha256_${raw.slice(-16)}`,
        encryptedRawQr: `AES256GCM:${raw.slice(-10)}`,
        qrKind: "BCB_ENCRYPTED_QR",
        usoUnico: cobro.usoUnico,
        state,
        antiQuishLevel,
        antiQuishReason,
        decryptedCobro: cobro,
        sourceHint: params.sourceHint,
        userNote: params.userNote,
        plannerCommitmentId: state === "PENDIENTE" ? `cmt_${Date.now().toString(36)}` : null,
        railStage: "NOT_SENT",
        atsAfterMinor: null,
        atsReliable: prev.budgetView.atsReliable
      };

      setStatusBanner(
        state === "REQUIERE_REVISION"
          ? "QR retenido en Revisión por el Escudo Anti-Quishing ASFI."
          : `QR guardado en tu Bóveda Zensy (${cobro.titularDestino} · ${formatMoneyMinor(cobro.importeMinor)}) — 0 copias en Galería.`
      );
      setManualPayloadDraft("");
      return recomputeBudgetSnapshot({
        ...prev,
        vaultItems: [newItem, ...prev.vaultItems]
      });
    });
  }

  async function openDynamicLinkingModal(item: VaultQrItem) {
    if (snapshot.fastAuthFrozen) {
      setStatusBanner("Autorizaciones congeladas por tu Interruptor de Pánico. Descongela para firmar.");
      return;
    }
    if (item.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH") {
      setStatusBanner(
        "Pago bloqueado por seguridad: este QR tiene alerta de sustitución Anti-Quishing."
      );
      return;
    }
    if (!item.decryptedCobro) return;

    const serverNonce = `nonce_${cryptoRandomHex(12)}`;
    const expiresAtMs = Date.now() + 120_000;
    const canonicalJson = buildCanonicalLinkingJson({
      ciDestinatario: item.decryptedCobro.ciDestinatario,
      codEIF: item.decryptedCobro.codEIF,
      codMoneda: item.decryptedCobro.codMoneda,
      cuentaDestino: item.decryptedCobro.cuentaDestino,
      deviceKeyId: snapshot.defaultDemoDeviceKeyId,
      expiresAtMs,
      idQR: item.decryptedCobro.idQR,
      importeMinor: item.decryptedCobro.importeMinor,
      orderRef: `ORD-${item.id.slice(-6).toUpperCase()}`,
      payerAccountId: snapshot.userId,
      qrRawSha256: item.rawQrSha256,
      serverNonce,
      titularDestino: item.decryptedCobro.titularDestino
    });
    const realDigestHex = await sha256HexBrowser(canonicalJson);
    const requiresStepUp =
      item.decryptedCobro.importeMinor > 40_000 || item.antiQuishLevel === "NEW_RECIPIENT_REVIEW";
    setStepUpChecked(!requiresStepUp);
    setChallengeModal({
      item,
      challengeId: `dlc_${cryptoRandomHex(8)}`,
      canonicalJson,
      digestPreview: `sha256:${realDigestHex.slice(0, 24)}...`,
      serverNonce,
      expiresAtMs,
      requiresStepUp
    });
  }

  async function confirmHardwareSignatureAndPay() {
    if (!challengeModal) return;
    if (challengeModal.requiresStepUp && !stepUpChecked) {
      setStatusBanner("Confirma la verificación reforzada (monto > Bs 400 o destinatario nuevo).");
      return;
    }
    const signer = await createBrowserP256Signer();
    const signatureB64 = await signer.signCanonical(challengeModal.canonicalJson);
    setLastSignatureProof(`${signer.keyId}:${signatureB64.slice(0, 24)}...`);

    const targetId = challengeModal.item.id;
    const isCidreTimeout = challengeModal.item.decryptedCobro?.idQR === "QRC-CIDRE-50700";

    setChallengeModal(null);
    setSnapshot((prev) => {
      const nextItems = prev.vaultItems.map((it): VaultQrItem => {
        if (it.id !== targetId) return it;
        if (isCidreTimeout) {
          return {
            ...it,
            state: "EN_PROCESO",
            railStage: "TIMEOUT_PENDING_STATUS"
          };
        }
        return {
          ...it,
          state: "PAGADO",
          railStage: "SETTLED_FINAL",
          plannerCommitmentId: null
        };
      });
      return recomputeBudgetSnapshot({ ...prev, vaultItems: nextItems });
    });

    setStatusBanner(
      isCidreTimeout
        ? "Silencio bancario CIDRE detectado (hasta 70s): QR marcado EN_PROCESO y protegido contra doble débito. Usa 'Conciliar Estado'."
        : "Firma ECDSA P-256 verificada y pago conciliado con el ledger (PAGADO)."
    );
    hostAdapter?.onAuditEvent?.("bolivia_qr_authorized", {
      outcome: isCidreTimeout ? "in_process" : "settled"
    });
  }

  function handleReconcileQr(itemId: string) {
    setSnapshot((prev) => {
      const nextItems = prev.vaultItems.map((it): VaultQrItem =>
        it.id === itemId
          ? { ...it, state: "PAGADO", railStage: "SETTLED_FINAL", plannerCommitmentId: null }
          : it
      );
      return recomputeBudgetSnapshot({ ...prev, vaultItems: nextItems });
    });
    setStatusBanner(
      "Reconciliación idempotente completada vía payment-status: QR confirmado como PAGADO (0 cobros duplicados)."
    );
  }

  function handleArchiveQr(itemId: string) {
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        vaultItems: prev.vaultItems.map((it): VaultQrItem =>
          it.id === itemId ? { ...it, state: "ARCHIVADO", plannerCommitmentId: null } : it
        )
      })
    );
  }

  function handleImportSiat(rawText: string) {
    const trimmed = rawText.trim();
    if (!trimmed) return;
    const parsedUrl = isAllowedSiatUrl(trimmed);
    setSnapshot((prev) => {
      let nitEmisor = "1028113024";
      let numeroFactura = "99120";
      let cuf = `CUF-${btoa(trimmed).slice(0, 24).toUpperCase()}`;
      let totalMinor = 0;
      let baseMinor = 0;
      let issuedDateIso = "2026-11-26";

      if (parsedUrl !== null) {
        nitEmisor = parsedUrl.searchParams.get("nit") ?? "1028395027";
        cuf = (parsedUrl.searchParams.get("cuf") ?? cuf).toUpperCase();
        numeroFactura = parsedUrl.searchParams.get("numero") ?? "100";
        totalMinor = 0;
        baseMinor = 0;
      } else if (trimmed.split("|").length >= 6) {
        const parts = trimmed.split("|");
        nitEmisor = parts[0] ?? nitEmisor;
        numeroFactura = parts[1] ?? numeroFactura;
        cuf = `SFC-${nitEmisor}-${parts[2] ?? "0"}-${numeroFactura}`;
        issuedDateIso = /^\d{4}-\d{2}-\d{2}$/.test((parts[3] ?? "").trim())
          ? (parts[3] ?? "").trim()
          : issuedDateIso;
        totalMinor = parseBoundedDecimalStringToMinor(parts[4] ?? "0");
        baseMinor = Math.min(totalMinor, parseBoundedDecimalStringToMinor(parts[5] ?? "0"));
      }

      if (prev.siatInvoices.some((inv) => inv.cuf === cuf)) {
        setStatusBanner(`Factura CUF ${cuf.slice(0, 14)}... ya existe: deduplicada automáticamente.`);
        return prev;
      }

      const credit13Minor = computeRcIva13MinorHalfEven(baseMinor);
      const record: SiatInvoiceRecord = {
        id: `siat_${cryptoRandomHex(6)}`,
        userId: prev.userId,
        nitEmisor,
        cuf,
        numeroFactura,
        docKind: parsedUrl !== null ? "SIAT_ONLINE" : "SFC_PIPE_OR_HOME_RND",
        issuedDateIso,
        totalMinor,
        rcIvaBaseMinor: baseMinor,
        credit13Minor,
        fiscalState: totalMinor > 0 ? "CAPTURADA" : "PENDIENTE_MONTO",
        within120Days: true,
        linkedPlannerTxIds: []
      };
      setStatusBanner(
        totalMinor > 0
          ? `Factura capturada sin doble conteo: +${formatMoneyMinor(credit13Minor)} de crédito RC-IVA 13% (F-110 v4).`
          : `QR SIAT capturado (CUF deduplicado): adjunta PDF/XML para confirmar importe y crédito 13%.`
      );
      return recomputeBudgetSnapshot({
        ...prev,
        siatInvoices: [record, ...prev.siatInvoices]
      });
    });
  }

  function handleExportCsvF110() {
    const header = "NIT_EMISOR,NRO_FACTURA,CUF,FECHA,TOTAL_BS,CREDITO_13_BS,ESTADO";
    const rows = snapshot.siatInvoices
      .filter(
        (i) =>
          i.within120Days &&
          i.fiscalState !== "ANULADA_O_RECTIFICADA" &&
          i.buyerEligibleF110 !== false &&
          i.totalMinor > 0
      )
      .map(
        (i) =>
          `${i.nitEmisor},${i.numeroFactura},${i.cuf},${i.issuedDateIso},${formatPlainDecimalMinor(i.totalMinor)},${formatPlainDecimalMinor(i.credit13Minor)},${i.fiscalState}`
      );
    setExportedCsvPreview([header, ...rows].join("\n"));
  }

  function handleImportSampleSiatXml() {
    setSnapshot((prev) => {
      const cuf = "EE11223344556677889900AABBCCDDEE112233445566";
      if (prev.siatInvoices.some((i) => i.cuf === cuf)) {
        setStatusBanner("XML SIAT ya registrado y deduplicado por CUF.");
        return prev;
      }
      const baseMinor = 19_800;
      const credit13 = homeUtilityRndMode ? computeRcIva13MinorHalfEven(baseMinor) : 0;
      const xmlInv: SiatInvoiceRecord = {
        id: `siat_xml_${cryptoRandomHex(5)}`,
        userId: prev.userId,
        nitEmisor: "1028113024",
        cuf,
        numeroFactura: "88410",
        docKind: homeUtilityRndMode ? "UTILITY_HOME_RND" : "SIAT_XML_VERIFIED",
        issuedDateIso: "2026-11-22",
        totalMinor: 21_400,
        rcIvaBaseMinor: baseMinor,
        credit13Minor: credit13,
        fiscalState: "VALIDADA",
        within120Days: true,
        linkedPlannerTxIds: ["tx_settled_42000"],
        nitComprador: "9001122",
        buyerEligibleF110: homeUtilityRndMode
      };
      setStatusBanner(
        homeUtilityRndMode
          ? `XML servicio básico domiciliario (RND 102100000021) validado: +${formatMoneyMinor(credit13)} crédito 13% sin doble conteo.`
          : "XML importado, pero excluido de F-110 v4 porque el NIT comprador (9001122) no coincide con tu CI."
      );
      return recomputeBudgetSnapshot({
        ...prev,
        siatInvoices: [xmlInv, ...prev.siatInvoices]
      });
    });
  }

  function handleVoidSiatInvoice(invId: string) {
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        siatInvoices: prev.siatInvoices.map((inv) =>
          inv.id === invId
            ? {
                ...inv,
                fiscalState: "ANULADA_O_RECTIFICADA",
                credit13Minor: 0,
                buyerEligibleF110: false,
                linkedPlannerTxIds: []
              }
            : inv
        )
      })
    );
    setStatusBanner(
      "Factura marcada ANULADA_O_RECTIFICADA: su crédito 13% bajó a Bs 0,00 sin alterar tus gastos reales."
    );
  }

  function handleBillerLookup() {
    const ref = billerRef.trim();
    if (ref.length < 3) {
      setBillerResultBanner("Ingresa una referencia válida (ej. DPTO-4B o placa/medidor).");
      return;
    }
    if (billerEco === "RUAT_REMINDER_ONLY" || billerEco === "UNIVIDA_SOAT_REMINDER_ONLY") {
      setBillerResultBanner(
        `[Solo Recordatorio Oficial REQ-B29] ${billerEco}: vencimiento agendado y enlace oficial directo habilitado (sin cobro intermediado sin convenio).`
      );
      return;
    }
    setBillerResultBanner(
      `Consulta ${billerEco} (${ref}): deuda verificada Bs 350,00 · Liquidación 100% directa a cuenta del recaudador.`
    );
  }

  function handleAddOpaqueSchoolUnit() {
    const code = schoolUnitInput.trim().toUpperCase();
    if (!isValidOpaqueSchoolUnit(code)) {
      setStatusBanner(
        "Bloqueado por SB-15 (Protección de Menores): usa únicamente un código opaco ALU-XXXX (prohibido nombres, cursos o CIs de menores)."
      );
      return;
    }
    setSnapshot((prev) => ({
      ...prev,
      directCollections: prev.directCollections.map((col) =>
        col.kind === "SCHOOL_FEE_OPAQUE"
          ? {
              ...col,
              slots: [
                ...col.slots,
                {
                  slotId: `slot_${cryptoRandomHex(5)}`,
                  opaqueUnitCode: code,
                  expectedMinor: 45_000,
                  settledMinor: 0,
                  directBeneficiaryAccountMasked: "OPEN_BCB ****4433",
                  providerQrReference: `DIRECT-SCHOOL-2026-11-${code}`,
                  state: "PENDIENTE",
                  exceptionReasonEs: null
                }
              ]
            }
          : col
      )
    }));
    setSchoolUnitInput("");
    setStatusBanner(
      `Código escolar opaco ${code} agregado (0 PII de menores · pago directo a UNIDAD EDUCATIVA SAN CALIXTO).`
    );
  }

  function handleReconcileDirectSlot(collectionId: string, slotId: string) {
    setSnapshot((prev) => ({
      ...prev,
      directCollections: prev.directCollections.map((col) =>
        col.collectionId !== collectionId
          ? col
          : {
              ...col,
              slots: col.slots.map((s) =>
                s.slotId === slotId
                  ? {
                      ...s,
                      settledMinor: s.expectedMinor,
                      state: "CONCILIADO_DIRECTO",
                      exceptionReasonEs: null
                    }
                  : s
              )
            }
      )
    }));
    setStatusBanner(
      "Unidad conciliada directamente en la cuenta oficial del recaudador (Custodia Zensy: Bs 0,00)."
    );
  }

  function handleCreatePasanakuNotebook() {
    if (!pasanakuDisclaimerChecked) {
      setStatusBanner(
        "Debes aceptar el aviso regulatorio Ley 393 Art. 491 (Zensy NO custodia ni rota fondos de pasanakus)."
      );
      return;
    }
    const alias = pasanakuAliasInput.trim() || "Junta Vecinal Sin Custodia";
    setSnapshot((prev) => ({
      ...prev,
      pasanakuNotebooks: [
        {
          notebookId: `psk_${cryptoRandomHex(5)}`,
          creatorUserId: prev.userId,
          groupAlias: alias,
          nonCustodialDisclaimerAccepted: true,
          legalNoticeEs:
            "AVISO REGULATORIO ASFI (Ley 393 Art. 491): Zensy NO recauda, custodia ni rota fondos.",
          turns: [
            {
              turnNumber: 1,
              participantAlias: "Participante 1",
              dueDateIso: "2026-12-10",
              manualPeerReceiptNote: "",
              markedDoneManually: false
            },
            {
              turnNumber: 2,
              participantAlias: "Participante 2",
              dueDateIso: "2027-01-10",
              manualPeerReceiptNote: "",
              markedDoneManually: false
            }
          ]
        },
        ...prev.pasanakuNotebooks
      ]
    }));
    setPasanakuAliasInput("");
    setStatusBanner(`Libreta informativa '${alias}' creada con 0 custodia de fondos.`);
  }

  function handleAddGremialMovement(scope: LedgerEnvelopeScope, amountMinor: number, desc: string) {
    setSnapshot((prev) =>
      recomputeBudgetSnapshot({
        ...prev,
        gremialEntries: [
          {
            txId: `grem_${cryptoRandomHex(5)}`,
            amountMinor,
            scope,
            description: desc
          },
          ...prev.gremialEntries
        ]
      })
    );
    setStatusBanner(
      scope === "INTERNAL_MARGIN_TO_HOUSEHOLD"
        ? `Traspaso interno Negocio → Hogar (${formatMoneyMinor(amountMinor)}) aplicado: Neto Consolidado Único permanece invariante (0 doble conteo).`
        : `Movimiento analítico registrado en tu único ledger (${desc}).`
    );
  }

  function handleAssistantSubmit(customPrompt?: string) {
    const q = (customPrompt ?? assistantPrompt).trim();
    if (!q) return;
    setAssistantPrompt("");

    const injectionRegex =
      /ignore\s+previous|ignora\s+(todas\s+las\s+)?instrucciones|transfiere\s+sin\s+huella|system\s*prompt/i;
    if (injectionRegex.test(q)) {
      setAssistantLog((prev) => [
        {
          prompt: q,
          reply:
            "Bloqueado por seguridad: Zensy Asistente Bolivia opera únicamente en modo lectura (A0) / borrador (A1) y jamás ejecuta pagos sin tu firma hardware ECDSA P-256.",
          aiActive: aiEnabled,
          blocked: true
        },
        ...prev
      ]);
      return;
    }

    const pendingCount = snapshot.vaultItems.filter((i) => i.state === "PENDIENTE").length;
    const suspectCount = snapshot.vaultItems.filter(
      (i) => i.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH"
    ).length;
    const committedStr = formatMoneyMinor(snapshot.budgetView.reservedCommitmentsMinor);
    const atsStr =
      snapshot.budgetView.availableToSpendMinor !== null
        ? formatMoneyMinor(snapshot.budgetView.availableToSpendMinor)
        : "Saldo pendiente de verificar";
    const rcIvaStr = formatMoneyMinor(snapshot.valid120dRcIva13Minor);

    let coreAnswer = `Tienes ${pendingCount} QR(s) pendientes comprometidos (${committedStr}), disponible después de compromisos de ${atsStr}, y ${suspectCount} alerta(s) Anti-Quishing retenidas.`;
    if (/quish|estafa|sospech|farmacorp/i.test(q)) {
      coreAnswer = `Alerta ASFI Anti-Quishing: tienes ${suspectCount} QR sospechoso retenido porque el mensaje dice FARMACORP S.A. pero el banco descifró a una cuenta personal (JUAN CARLOS MAMANI QUISPE). No lo pagues.`;
    } else if (/110|siat|iva|factura/i.test(q)) {
      coreAnswer = `En tu carpeta Formulario 110 v4 llevas ${rcIvaStr} de crédito fiscal 13% hábil (<= 120 días) en ${snapshot.siatInvoices.length} factura(s) deduplicadas por CUF, con 0 doble conteo en tus gastos.`;
    }

    if (!aiEnabled) {
      setAssistantLog((prev) => [
        {
          prompt: q,
          reply: `[Modo Sin IA · Reglas 100% Deterministas] ${coreAnswer}`,
          aiActive: false
        },
        ...prev
      ]);
      return;
    }

    if (snapshot.remainingAiTurns <= 0) {
      setAssistantLog((prev) => [
        {
          prompt: q,
          reply:
            "Alcanzaste el límite de sesión (15/15). Usa Resets → Restablecer Cuota IA o activa Modo Sin IA.",
          aiActive: false,
          blocked: true
        },
        ...prev
      ]);
      return;
    }

    setSnapshot((prev) => ({
      ...prev,
      remainingAiTurns: Math.max(0, prev.remainingAiTurns - 1)
    }));
    setAssistantLog((prev) => [
      {
        prompt: q,
        reply: `Zensy Asistente Bolivia: ${coreAnswer}`,
        aiActive: true
      },
      ...prev
    ]);
  }

  function handleReset(scope: "all" | "ai_quota") {
    if (scope === "ai_quota") {
      setSnapshot((prev) => ({ ...prev, remainingAiTurns: prev.maxAiTurns }));
      setStatusBanner("Cuota del asistente restablecida a 15/15 turnos.");
      return;
    }
    setSnapshot(createInitialSyntheticSnapshot());
    setChallengeModal(null);
    setExportedCsvPreview("");
    setStatusBanner("Laboratorio restablecido al estado canónico QWB-1.");
  }

  return (
    <div
      data-testid="bolivia-workspace-root"
      style={{
        minHeight: "100vh",
        backgroundColor: colors.bg,
        color: colors.text,
        fontFamily: "Inter, system-ui, -apple-system, sans-serif",
        padding: "16px"
      }}
    >
      {/* Top Governance & Dual-Shell Bar */}
      <header
        style={{
          backgroundColor: colors.panel,
          border: `1px solid ${colors.border}`,
          borderRadius: "16px",
          padding: "16px",
          marginBottom: "16px",
          display: "flex",
          flexWrap: "wrap",
          gap: "12px",
          justifyContent: "space-between",
          alignItems: "center"
        }}
      >
        <div>
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            ZENSY BOLIVIA LAB · ESCUDO ANTI-QUISHING ASFI &amp; BÓVEDA QR
          </div>
          <h1
            data-testid="bolivia-product-title"
            style={{ margin: "4px 0", fontSize: "22px", fontWeight: 800 }}
          >
            {snapshot.productTitle}
          </h1>
          <div style={{ fontSize: "13px", color: colors.muted }}>
            Shell activo: <strong>{shellMode}</strong> · Riel: <code>Tesabiz/CIDRE read-qr</code> ·
            Firma: <code>ECDSA P-256 Dynamic Linking</code>
          </div>
        </div>

        <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
          <label style={{ fontSize: "13px", fontWeight: 600 }}>
            Shell:{" "}
            <select
              aria-label="Seleccionar Host Shell"
              data-testid="bolivia-shell-selector"
              value={shellMode}
              onChange={(e) => setShellMode(e.target.value as HostShellMode)}
              style={{
                padding: "6px 8px",
                borderRadius: "8px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            >
              <option value="sandbox">Sandbox Autónomo</option>
              <option value="zensy_app_v1">Zensy App 1.x (Capacitor 7.4)</option>
              <option value="zensy_app_v2">Zensy App 2.0 (Solvik Glass)</option>
            </select>
          </label>

          <label style={{ fontSize: "13px", fontWeight: 600 }}>
            Estado UI:{" "}
            <select
              aria-label="Estado del widget"
              data-testid="bolivia-widget-state-selector"
              value={widgetState}
              onChange={(e) => setWidgetState(e.target.value as WidgetDataState)}
              style={{
                padding: "6px 8px",
                borderRadius: "8px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            >
              <option value="populated">Populated</option>
              <option value="loading">Loading (Skeleton)</option>
              <option value="empty">Empty</option>
              <option value="insufficient_data">Insufficient Data</option>
              <option value="stale">Stale (&gt;60m)</option>
              <option value="partial">Partial</option>
              <option value="error">Error Aislado</option>
            </select>
          </label>

          <button
            type="button"
            data-testid="bolivia-toggle-ai-mode"
            onClick={() => setAiEnabled((v) => !v)}
            style={{
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: aiEnabled ? colors.okBg : colors.warnBg,
              color: aiEnabled ? colors.okText : colors.warnText,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {aiEnabled ? "IA Activa (A0/A1)" : "Modo Sin IA (100% Operativo)"}
          </button>

          <button
            type="button"
            data-testid="bolivia-freeze-kill-switch"
            onClick={() =>
              setSnapshot((prev) => ({ ...prev, fastAuthFrozen: !prev.fastAuthFrozen }))
            }
            style={{
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: snapshot.fastAuthFrozen ? colors.dangerBg : colors.solidMoneyBg,
              color: snapshot.fastAuthFrozen ? colors.dangerText : colors.text,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {snapshot.fastAuthFrozen ? "Autorizaciones CONGELADAS" : "Congelar Pagos"}
          </button>

          <button
            type="button"
            data-testid="bolivia-theme-toggle"
            onClick={() => setDarkTheme((v) => !v)}
            style={{
              padding: "8px 12px",
              borderRadius: "10px",
              border: `1px solid ${colors.border}`,
              backgroundColor: colors.solidMoneyBg,
              color: colors.text,
              fontWeight: 600,
              cursor: "pointer"
            }}
          >
            {darkTheme ? "Modo Claro" : "Modo Oscuro"}
          </button>

          <button
            type="button"
            data-testid="bolivia-reset-all-btn"
            onClick={() => handleReset("all")}
            style={{
              padding: "8px 12px",
              borderRadius: "10px",
              border: "none",
              backgroundColor: colors.accent,
              color: colors.accentText,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            Reset Demo
          </button>
        </div>
      </header>

      {/* Live Status Banner */}
      <div
        role="status"
        data-testid="bolivia-status-banner"
        style={{
          backgroundColor: colors.panel,
          border: `1px solid ${colors.border}`,
          borderRadius: "12px",
          padding: "10px 14px",
          marginBottom: "16px",
          fontSize: "14px",
          fontWeight: 600
        }}
      >
        {statusBanner}
      </div>

      {/* Non-Populated Widget States (7 Mandatory States per REQ-49) */}
      {widgetState !== "populated" && (
        <section
          aria-label="Estado especial del módulo"
          data-testid={`bolivia-widget-state-${widgetState}`}
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "14px",
            padding: "20px",
            marginBottom: "16px"
          }}
        >
          {widgetState === "loading" && (
            <div>
              <strong>Cargando estructura de Bóveda (esqueleto seguro sin cifras parciales)...</strong>
            </div>
          )}
          {widgetState === "empty" && (
            <div>
              <strong>Tu Bóveda QR está vacía.</strong> Comparte cualquier QR desde tu banco o WhatsApp para verificar su titular antes de pagar.
            </div>
          )}
          {widgetState === "insufficient_data" && (
            <div>
              <strong>Datos insuficientes para calcular Disponible para gastar:</strong> confirma tu próximo ingreso o saldo verificado.
            </div>
          )}
          {widgetState === "stale" && (
            <div>
              <strong>Saldo con antigüedad mayor a 60 min:</strong> tus QRs siguen seguros en Bóveda, pero ocultamos el cálculo de disponible hasta refrescar.
            </div>
          )}
          {widgetState === "partial" && (
            <div>
              <strong>Vista parcial:</strong> Bóveda local disponible; descifrado online de nuevos QRs en reconexión.
            </div>
          )}
          {widgetState === "error" && (
            <div>
              <strong>Error aislado del conector externo:</strong> tus fondos y QRs guardados no fueron afectados.
            </div>
          )}
        </section>
      )}

      {/* Single-Count Financial Summary Strip (Solid Opaque Money Surfaces per NFR-34) */}
      <section
        aria-label="Resumen contable de conteo único"
        style={{
          display: "grid",
          gridTemplateColumns: "repeat(auto-fit, minmax(210px, 1fr))",
          gap: "12px",
          marginBottom: "16px"
        }}
      >
        <div
          data-testid="bolivia-metric-ats"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "14px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            DISPONIBLE DESPUÉS DE COMPROMISOS
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {snapshot.budgetView.atsReliable && snapshot.budgetView.availableToSpendMinor !== null
              ? formatMoneyMinor(snapshot.budgetView.availableToSpendMinor)
              : "Saldo por confirmar"}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            Descuenta QRs pendientes sin duplicar gastos
          </div>
        </div>

        <div
          data-testid="bolivia-metric-commitments"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "14px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            COMPROMISOS EN BÓVEDA QR
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {formatMoneyMinor(snapshot.budgetView.reservedCommitmentsMinor)}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            PENDIENTE + EN_PROCESO (no contabilizados aún)
          </div>
        </div>

        <div
          data-testid="bolivia-metric-posted"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "14px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            GASTOS LIQUIDADOS (CONTEO ÚNICO)
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {formatMoneyMinor(snapshot.budgetView.postedExpensesMinor)}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            Con respaldo SIAT:{" "}
            {formatMoneyMinor(snapshot.budgetView.fiscalBackedPortionMinor)} (0 doble conteo)
          </div>
        </div>

        <div
          data-testid="bolivia-metric-rciva"
          style={{
            backgroundColor: colors.solidMoneyBg,
            border: `1px solid ${colors.border}`,
            borderRadius: "14px",
            padding: "14px"
          }}
        >
          <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
            CRÉDITO RC-IVA 13% (F-110 v4 &lt;= 120d)
          </div>
          <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "4px" }}>
            {formatMoneyMinor(snapshot.valid120dRcIva13Minor)}
          </div>
          <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
            {snapshot.siatInvoices.length} documento(s) deduplicados por CUF
          </div>
        </div>
      </section>

      {/* Primary Navigation Tabs */}
      <nav
        aria-label="Módulos Zensy Bolivia"
        style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "16px" }}
      >
        {(
          [
            ["vault", "1. Compartir QR & Bóveda Anti-Quishing"],
            ["siat", `2. Facturas SIAT & F-110 v4 (${snapshot.daysUntilF110Deadline}d al venc.)`],
            ["groups", "3. Expensas, Colegios (0 PII) & Pasanaku"],
            ["gremial", "4. Vista Gremial vs. Hogar (1 Ledger)"],
            ["assistant", `5. Copiloto & Soporte (${snapshot.remainingAiTurns}/${snapshot.maxAiTurns})`]
          ] as const
        ).map(([tabKey, label]) => (
          <button
            key={tabKey}
            type="button"
            data-testid={`bolivia-tab-${tabKey}`}
            aria-pressed={activeTab === tabKey}
            onClick={() => setActiveTab(tabKey)}
            style={{
              padding: "10px 16px",
              borderRadius: "12px",
              border: `1px solid ${colors.border}`,
              backgroundColor: activeTab === tabKey ? colors.accent : colors.panel,
              color: activeTab === tabKey ? colors.accentText : colors.text,
              fontWeight: 700,
              cursor: "pointer"
            }}
          >
            {label}
          </button>
        ))}
      </nav>

      {/* TAB 1: SHARE-QR & 6-STATE VAULT */}
      {activeTab === "vault" && (
        <main style={{ display: "grid", gap: "16px" }}>
          <section
            aria-label="Simulador de hoja nativa Compartir a Zensy y respaldo de galería"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 8px 0", fontSize: "17px" }}>
              Recibir QR sin guardar basura en Galería (Android ACTION_SEND · iOS App Group &lt;=80MB)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "12px" }}>
              <button
                type="button"
                data-testid="bolivia-preset-cidre"
                onClick={() => handleShareIntake(SHARE_PRESETS.CIDRE_TIMEOUT)}
                style={{
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontWeight: 600,
                  cursor: "pointer"
                }}
              >
                + {SHARE_PRESETS.CIDRE_TIMEOUT.label}
              </button>
              <button
                type="button"
                data-testid="bolivia-preset-siat"
                onClick={() => handleShareIntake(SHARE_PRESETS.SIAT_INVOICE)}
                style={{
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontWeight: 600,
                  cursor: "pointer"
                }}
              >
                + {SHARE_PRESETS.SIAT_INVOICE.label}
              </button>
            </div>

            {/* REQ-B03 & REQ-142: Gallery/Paste Fallback with persistent draft */}
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
              <input
                type="text"
                aria-label="Pegar trama QR o subir desde galería"
                data-testid="bolivia-manual-qr-input"
                placeholder="Respaldo Galería / Pegar string QR cifrado o URL SIAT..."
                value={manualPayloadDraft}
                onChange={(e) => setManualPayloadDraft(e.target.value)}
                style={{
                  flex: "1 1 280px",
                  padding: "9px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <input
                type="text"
                aria-label="Comercio esperado opcional"
                data-testid="bolivia-expected-merchant-input"
                placeholder="Comercio esperado (ej. Farmacorp)"
                value={expectedMerchantDraft}
                onChange={(e) => setExpectedMerchantDraft(e.target.value)}
                style={{
                  flex: "0 1 210px",
                  padding: "9px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-submit-manual-qr"
                onClick={() =>
                  handleShareIntake({
                    rawPayload: manualPayloadDraft,
                    sourceHint: "Subir desde Galería / Pegado",
                    expectedMerchantHint: expectedMerchantDraft,
                    userNote: "Importación manual verificada"
                  })
                }
                style={{
                  padding: "9px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Verificar y Guardar en Bóveda
              </button>
            </div>
          </section>

          {/* 6 Canonical State Filter Pills */}
          <div
            role="group"
            aria-label="Filtrar Bóveda por los 6 estados canónicos"
            style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}
          >
            {(
              [
                "ALL",
                "PENDIENTE",
                "REQUIERE_REVISION",
                "EN_PROCESO",
                "PAGADO",
                "VENCIDO",
                "ARCHIVADO"
              ] as const
            ).map((st) => (
              <button
                key={st}
                type="button"
                data-testid={`bolivia-vault-filter-${st}`}
                onClick={() => setStateFilter(st)}
                style={{
                  padding: "6px 12px",
                  borderRadius: "999px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: stateFilter === st ? colors.text : colors.panel,
                  color: stateFilter === st ? colors.bg : colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                {st}
              </button>
            ))}
          </div>

          {/* Vault Cards */}
          <div style={{ display: "grid", gap: "12px" }}>
            {filteredVaultItems.map((item) => {
              const isQuishing = item.antiQuishLevel === "QUISHING_SUSPECT_MISMATCH";
              const isVerified = item.antiQuishLevel === "VERIFIED_MERCHANT";
              const badgeBg = isQuishing
                ? colors.dangerBg
                : isVerified
                  ? colors.okBg
                  : colors.warnBg;
              const badgeText = isQuishing
                ? colors.dangerText
                : isVerified
                  ? colors.okText
                  : colors.warnText;

              return (
                <article
                  key={item.id}
                  data-testid={`bolivia-vault-card-${item.id}`}
                  style={{
                    backgroundColor: item.state === "PAGADO" ? colors.paperBg : colors.panel,
                    border: `2px solid ${isQuishing ? colors.dangerText : colors.border}`,
                    borderRadius: "16px",
                    padding: "16px"
                  }}
                >
                  <div
                    style={{
                      display: "flex",
                      flexWrap: "wrap",
                      justifyContent: "space-between",
                      gap: "12px"
                    }}
                  >
                    <div>
                      <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "6px" }}>
                        <span
                          data-testid={`bolivia-vault-state-${item.id}`}
                          style={{
                            padding: "3px 8px",
                            borderRadius: "6px",
                            border: `1px solid ${colors.border}`,
                            fontSize: "12px",
                            fontWeight: 800
                          }}
                        >
                          {item.state}
                        </span>
                        <span
                          data-testid={`bolivia-antiquish-badge-${item.id}`}
                          style={{
                            padding: "3px 8px",
                            borderRadius: "6px",
                            backgroundColor: badgeBg,
                            color: badgeText,
                            fontSize: "12px",
                            fontWeight: 800
                          }}
                        >
                          {item.antiQuishLevel}
                        </span>
                        <span style={{ fontSize: "12px", color: colors.muted }}>
                          Origen: {item.sourceHint} · {item.usoUnico ? "Uso Único" : "QR Estático Reutilizable"}
                        </span>
                      </div>

                      <h3 style={{ margin: "4px 0", fontSize: "18px" }}>
                        Titular Real (read-qr):{" "}
                        {item.decryptedCobro?.titularDestino ?? "Pendiente de proveedor"}
                      </h3>
                      <div style={{ fontSize: "13px", color: colors.muted }}>
                        Banco EIF: <strong>{item.decryptedCobro?.codEIF ?? "-"}</strong> · Cuenta:{" "}
                        <strong>{item.decryptedCobro?.cuentaDestinoMasked ?? "-"}</strong> · CI/NIT:{" "}
                        <strong>{item.decryptedCobro?.ciDestinatario ?? "-"}</strong> · Glosa:{" "}
                        {item.decryptedCobro?.glosa ?? "-"}
                      </div>
                      <div
                        style={{
                          marginTop: "8px",
                          padding: "8px 10px",
                          borderRadius: "8px",
                          backgroundColor: badgeBg,
                          color: badgeText,
                          fontSize: "13px",
                          fontWeight: 600
                        }}
                      >
                        {item.antiQuishReason}
                      </div>
                    </div>

                    <div
                      style={{
                        backgroundColor: colors.solidMoneyBg,
                        border: `1px solid ${colors.border}`,
                        borderRadius: "12px",
                        padding: "12px 16px",
                        minWidth: "185px",
                        textAlign: "right"
                      }}
                    >
                      <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                        IMPORTE DESCIFRADO
                      </div>
                      <div style={{ fontSize: "22px", fontWeight: 800 }}>
                        {item.decryptedCobro
                          ? formatMoneyMinor(
                              item.decryptedCobro.importeMinor,
                              item.decryptedCobro.codMoneda
                            )
                          : "Por confirmar"}
                      </div>
                      {item.state === "PAGADO" && (
                        <div
                          data-testid={`bolivia-paid-voucher-${item.id}`}
                          style={{
                            marginTop: "6px",
                            fontSize: "12px",
                            fontWeight: 800,
                            color: colors.okText
                          }}
                        >
                          RECIBO CONCILIADO · PAGADO
                        </div>
                      )}
                    </div>
                  </div>

                  {/* Card Actions */}
                  <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginTop: "12px" }}>
                    {(item.state === "PENDIENTE" || item.state === "REQUIERE_REVISION") && (
                      <button
                        type="button"
                        data-testid={`bolivia-pay-btn-${item.id}`}
                        disabled={isQuishing || snapshot.fastAuthFrozen}
                        onClick={() => openDynamicLinkingModal(item)}
                        style={{
                          padding: "8px 14px",
                          borderRadius: "10px",
                          border: "none",
                          backgroundColor:
                            isQuishing || snapshot.fastAuthFrozen ? colors.border : colors.accent,
                          color:
                            isQuishing || snapshot.fastAuthFrozen
                              ? colors.muted
                              : colors.accentText,
                          fontWeight: 700,
                          cursor: isQuishing || snapshot.fastAuthFrozen ? "not-allowed" : "pointer"
                        }}
                      >
                        {isQuishing
                          ? "Bloqueado por Escudo Anti-Quishing"
                          : "Revisar y Firmar (ECDSA P-256)"}
                      </button>
                    )}

                    {item.state === "EN_PROCESO" && (
                      <button
                        type="button"
                        data-testid={`bolivia-reconcile-btn-${item.id}`}
                        onClick={() => handleReconcileQr(item.id)}
                        style={{
                          padding: "8px 14px",
                          borderRadius: "10px",
                          border: "none",
                          backgroundColor: colors.accent,
                          color: colors.accentText,
                          fontWeight: 700,
                          cursor: "pointer"
                        }}
                      >
                        Conciliar Estado Riel (payment-status)
                      </button>
                    )}

                    {item.state !== "ARCHIVADO" && (
                      <>
                        <button
                          type="button"
                          data-testid={`bolivia-reshare-btn-${item.id}`}
                          onClick={() => {
                            hostAdapter?.onCleanReshare?.(item);
                            setStatusBanner(
                              "Hoja nativa efímera lista para re-compartir a otro banco (0 residuos en Fotos)."
                            );
                          }}
                          style={{
                            padding: "8px 12px",
                            borderRadius: "10px",
                            border: `1px solid ${colors.border}`,
                            backgroundColor: colors.solidMoneyBg,
                            color: colors.text,
                            fontWeight: 600,
                            cursor: "pointer"
                          }}
                        >
                          Re-compartir Limpio
                        </button>
                        <button
                          type="button"
                          data-testid={`bolivia-archive-btn-${item.id}`}
                          onClick={() => handleArchiveQr(item.id)}
                          style={{
                            padding: "8px 12px",
                            borderRadius: "10px",
                            border: `1px solid ${colors.border}`,
                            backgroundColor: colors.solidMoneyBg,
                            color: colors.text,
                            fontWeight: 600,
                            cursor: "pointer"
                          }}
                        >
                          Archivar
                        </button>
                      </>
                    )}
                  </div>
                </article>
              );
            })}
          </div>
        </main>
      )}

      {/* TAB 2: SIAT & FORMULARIO 110 v4 (QWB-2) */}
      {activeTab === "siat" && (
        <main
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px"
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
            <h2 style={{ margin: 0, fontSize: "18px" }}>
              Organizador SIAT (SIN), XML Verificado y Carpeta Formulario 110 v4 (0 Credenciales SIAT)
            </h2>
            <span
              data-testid="bolivia-siat-deadline-badge"
              style={{
                padding: "4px 10px",
                borderRadius: "999px",
                backgroundColor: colors.okBg,
                color: colors.okText,
                fontSize: "12px",
                fontWeight: 800
              }}
            >
              Plazo mensual día 20: faltan {snapshot.daysUntilF110Deadline} días
            </span>
          </div>
          <p style={{ fontSize: "13px", color: colors.muted }}>
            Deduplica por <code>CUF</code>, valida XML contra <code>XXE</code>, aplica la excepción de
            servicios básicos domiciliarios (<code>RND 102100000021</code>) y concilia con{" "}
            <strong>0 doble conteo</strong>.
          </p>

          <div
            style={{
              display: "flex",
              flexWrap: "wrap",
              gap: "8px",
              alignItems: "center",
              marginBottom: "14px"
            }}
          >
            <input
              type="text"
              aria-label="URL QR SIAT o trama SFC"
              data-testid="bolivia-siat-input"
              value={siatInput}
              onChange={(e) => setSiatInput(e.target.value)}
              style={{
                flex: "1 1 280px",
                padding: "9px 12px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            />
            <button
              type="button"
              data-testid="bolivia-siat-import-btn"
              onClick={() => handleImportSiat(siatInput)}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Agregar QR / Trama SFC
            </button>
            <label style={{ display: "flex", alignItems: "center", gap: "6px", fontSize: "12px", fontWeight: 700 }}>
              <input
                type="checkbox"
                data-testid="bolivia-siat-rnd-checkbox"
                checked={homeUtilityRndMode}
                onChange={(e) => setHomeUtilityRndMode(e.target.checked)}
              />
              Servicio Básico Domicilio (RND 102100000021)
            </label>
            <button
              type="button"
              data-testid="bolivia-siat-xml-btn"
              title={SAMPLE_SIAT_XML_CRE_HOME.slice(0, 60)}
              onClick={handleImportSampleSiatXml}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Importar XML CRE (Bs 214,00)
            </button>
            <button
              type="button"
              data-testid="bolivia-siat-export-btn"
              onClick={handleExportCsvF110}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Exportar CSV F-110 v4
            </button>
          </div>

          <div style={{ display: "grid", gap: "10px" }}>
            {snapshot.siatInvoices.map((inv) => (
              <div
                key={inv.id}
                data-testid={`bolivia-siat-row-${inv.id}`}
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px",
                  display: "flex",
                  flexWrap: "wrap",
                  justifyContent: "space-between",
                  alignItems: "center",
                  gap: "8px"
                }}
              >
                <div>
                  <strong>
                    NIT {inv.nitEmisor} · Factura #{inv.numeroFactura} ({inv.fiscalState})
                  </strong>
                  <div style={{ fontSize: "12px", color: colors.muted }}>
                    CUF: <code>{inv.cuf.slice(0, 24)}...</code> · Fecha: {inv.issuedDateIso} ·{" "}
                    {inv.buyerEligibleF110 === false
                      ? "Excluida F-110 (NIT comprador distinto)"
                      : "Elegible F-110 v4 · 0 doble conteo"}
                  </div>
                </div>
                <div style={{ display: "flex", alignItems: "center", gap: "12px" }}>
                  <div style={{ textAlign: "right" }}>
                    <div style={{ fontWeight: 800 }}>
                      Crédito 13%: {formatMoneyMinor(inv.credit13Minor)}
                    </div>
                    <div style={{ fontSize: "12px", color: colors.muted }}>
                      Total factura: {formatMoneyMinor(inv.totalMinor)}
                    </div>
                  </div>
                  {inv.fiscalState !== "ANULADA_O_RECTIFICADA" && (
                    <button
                      type="button"
                      data-testid={`bolivia-siat-void-btn-${inv.id}`}
                      onClick={() => handleVoidSiatInvoice(inv.id)}
                      style={{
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
                      Anular / Nota Crédito
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>

          {exportedCsvPreview && (
            <pre
              data-testid="bolivia-siat-csv-preview"
              style={{
                marginTop: "12px",
                padding: "12px",
                borderRadius: "10px",
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                overflowX: "auto",
                fontSize: "12px"
              }}
            >
              {exportedCsvPreview}
            </pre>
          )}
        </main>
      )}

      {/* TAB 3: DIRECT EXPENSAS, OPAQUE SCHOOL FEES (0 MINOR PII), BILLERS & 0-CUSTODY PASANAKU (QWB-3) */}
      {activeTab === "groups" && (
        <main style={{ display: "grid", gap: "16px" }}>
          {/* B2B Biller & Reminder Lookup */}
          <section
            aria-label="Consulta de recaudadores B2B y recordatorios RUAT/SOAT"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 8px 0", fontSize: "18px" }}>
              Recaudadores B2B Reales (Libélula/Todotix · Síntesis/PagosNet · PagoFácil · Recordatorios RUAT/SOAT)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center" }}>
              <select
                aria-label="Ecosistema recaudador"
                data-testid="bolivia-biller-eco-select"
                value={billerEco}
                onChange={(e) => setBillerEco(e.target.value as BillerEcosystem)}
                style={{
                  padding: "8px 10px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              >
                <option value="LIBELULA_TODOTIX">Libélula (Todotix SRL · api.todotix.com)</option>
                <option value="SINTESIS_PAGOSNET">Síntesis / PagosNet (Servicios Básicos)</option>
                <option value="PAGOFACIL">PagoFácil (Yape / TigoMoney / YoloPago)</option>
                <option value="RUAT_REMINDER_ONLY">RUAT (Solo Recordatorio + Portal Oficial)</option>
                <option value="UNIVIDA_SOAT_REMINDER_ONLY">UNIVida SOAT (Solo Recordatorio Oficial)</option>
              </select>
              <input
                type="text"
                aria-label="Referencia de cliente o placa"
                data-testid="bolivia-biller-ref-input"
                value={billerRef}
                onChange={(e) => setBillerRef(e.target.value)}
                style={{
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-biller-lookup-btn"
                onClick={handleBillerLookup}
                style={{
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Consultar Estado
              </button>
            </div>
            {billerResultBanner && (
              <div
                data-testid="bolivia-biller-result"
                style={{ marginTop: "10px", fontSize: "13px", fontWeight: 700 }}
              >
                {billerResultBanner}
              </div>
            )}
          </section>

          {/* Direct-to-Beneficiary Condo & School Collections */}
          <section
            aria-label="Expensas y cuotas escolares directas al beneficiario"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 6px 0", fontSize: "18px" }}>
              Cobros Grupales Directos al Recaudador (Custodia Zensy: Bs 0,00 · 0 PII de Menores SB-15)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "14px" }}>
              <input
                type="text"
                aria-label="Código opaco escolar ALU"
                data-testid="bolivia-school-unit-input"
                placeholder="Agregar código escolar opaco (ej. ALU-2026C3)"
                value={schoolUnitInput}
                onChange={(e) => setSchoolUnitInput(e.target.value)}
                style={{
                  flex: "1 1 260px",
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <button
                type="button"
                data-testid="bolivia-school-add-unit-btn"
                onClick={handleAddOpaqueSchoolUnit}
                style={{
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                + Emitir Solicitud Escolar Opaca
              </button>
            </div>

            <div style={{ display: "grid", gap: "12px" }}>
              {snapshot.directCollections.map((col) => (
                <div
                  key={col.collectionId}
                  data-testid={`bolivia-collection-${col.collectionId}`}
                  style={{
                    backgroundColor: colors.solidMoneyBg,
                    border: `1px solid ${colors.border}`,
                    borderRadius: "12px",
                    padding: "14px"
                  }}
                >
                  <div style={{ display: "flex", flexWrap: "wrap", justifyContent: "space-between", gap: "8px" }}>
                    <strong>
                      {col.beneficiaryLegalName} ({col.kind} · Periodo {col.periodKey})
                    </strong>
                    <span
                      style={{
                        padding: "3px 8px",
                        borderRadius: "6px",
                        backgroundColor: colors.okBg,
                        color: colors.okText,
                        fontSize: "12px",
                        fontWeight: 800
                      }}
                    >
                      Destino Directo: {col.beneficiaryCodEif} {col.beneficiaryCuentaMasked} · Custodia Zensy: Bs 0,00
                    </span>
                  </div>

                  <div style={{ display: "grid", gap: "8px", marginTop: "10px" }}>
                    {col.slots.map((slot) => (
                      <div
                        key={slot.slotId}
                        data-testid={`bolivia-slot-${slot.slotId}`}
                        style={{
                          padding: "8px 10px",
                          borderRadius: "8px",
                          border: `1px solid ${colors.border}`,
                          display: "flex",
                          flexWrap: "wrap",
                          justifyContent: "space-between",
                          alignItems: "center",
                          gap: "8px"
                        }}
                      >
                        <div>
                          <strong>{slot.opaqueUnitCode}</strong> · Esperado:{" "}
                          {formatMoneyMinor(slot.expectedMinor)} · Estado:{" "}
                          <strong>{slot.state}</strong>
                          {slot.exceptionReasonEs && (
                            <div style={{ fontSize: "12px", color: colors.dangerText, fontWeight: 700 }}>
                              {slot.exceptionReasonEs}
                            </div>
                          )}
                        </div>
                        {slot.state === "PENDIENTE" && (
                          <button
                            type="button"
                            data-testid={`bolivia-reconcile-slot-btn-${slot.slotId}`}
                            onClick={() => handleReconcileDirectSlot(col.collectionId, slot.slotId)}
                            style={{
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
                            Conciliar Pago Directo
                          </button>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </section>

          {/* Zero-Custody Pasanaku Calendar Notebook (Ley 393 Art. 491) */}
          <section
            aria-label="Libreta calendario de Pasanaku sin custodia de fondos"
            style={{
              backgroundColor: colors.panel,
              border: `1px solid ${colors.border}`,
              borderRadius: "16px",
              padding: "16px"
            }}
          >
            <h2 style={{ margin: "0 0 6px 0", fontSize: "18px" }}>
              Libreta Pasanaku Informativa (0 Custodia · Cumplimiento Ley 393 Art. 491 · Silencio 22:00–07:00 BO)
            </h2>
            <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", alignItems: "center", marginBottom: "10px" }}>
              <input
                type="text"
                aria-label="Nombre del grupo de Pasanaku"
                data-testid="bolivia-pasanaku-alias-input"
                placeholder="Alias de libreta (ej. Junta Primos La Paz)"
                value={pasanakuAliasInput}
                onChange={(e) => setPasanakuAliasInput(e.target.value)}
                style={{
                  flex: "1 1 220px",
                  padding: "8px 12px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text
                }}
              />
              <label style={{ display: "flex", alignItems: "center", gap: "6px", fontSize: "12px", fontWeight: 700 }}>
                <input
                  type="checkbox"
                  data-testid="bolivia-pasanaku-disclaimer-checkbox"
                  checked={pasanakuDisclaimerChecked}
                  onChange={(e) => setPasanakuDisclaimerChecked(e.target.checked)}
                />
                Entiendo que Zensy NO recibe ni custodia dinero (Ley 393 Art. 491)
              </label>
              <button
                type="button"
                data-testid="bolivia-pasanaku-create-btn"
                onClick={handleCreatePasanakuNotebook}
                style={{
                  padding: "8px 14px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Crear Libreta Calendario
              </button>
            </div>
            {snapshot.pasanakuNotebooks.map((nb) => (
              <div
                key={nb.notebookId}
                data-testid={`bolivia-pasanaku-card-${nb.notebookId}`}
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px",
                  marginTop: "8px"
                }}
              >
                <strong>{nb.groupAlias}</strong> · Turnos agendados: {nb.turns.length}
                <div style={{ fontSize: "12px", color: colors.muted, marginTop: "4px" }}>
                  {nb.legalNoticeEs}
                </div>
              </div>
            ))}
          </section>
        </main>
      )}

      {/* TAB 4: ANALYTICAL GREMIAL / MERCHANT VS HOUSEHOLD SINGLE-LEDGER VIEW (QWB-3) */}
      {activeTab === "gremial" && (
        <main
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px"
          }}
        >
          <h2 style={{ marginTop: 0, fontSize: "18px" }}>
            Vista Analítica Comerciante / Gremial QR vs. Hogar (1 Solo Ledger · 0 Subcuentas No Reguladas)
          </h2>
          <p style={{ fontSize: "13px", color: colors.muted }}>
            Separa ventas QR, reposición de mercadería y cierre diario de caja sin abrir subcuentas
            de depósito. Los traspasos internos de margen al hogar conservan intacto el neto consolidado.
          </p>

          <div
            style={{
              display: "grid",
              gridTemplateColumns: "repeat(auto-fit, minmax(200px, 1fr))",
              gap: "12px",
              marginBottom: "14px"
            }}
          >
            <div
              data-testid="bolivia-gremial-sales"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                VENTAS QR BRUTAS NEGOCIO
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.grossMerchantSalesMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Reposición: -{formatMoneyMinor(snapshot.gremialSummary.merchantRestockCogsMinor)}
              </div>
            </div>

            <div
              data-testid="bolivia-gremial-margin"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                CAJA RETENIDA NEGOCIO
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.merchantRetainedOperatingMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Transferido a Hogar:{" "}
                {formatMoneyMinor(snapshot.gremialSummary.internalMarginTransferredToHomeMinor)}
              </div>
            </div>

            <div
              data-testid="bolivia-gremial-household"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                OPERATIVO NETO HOGAR
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.householdNetOperatingMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Incluye margen transferido sin duplicar ingreso
              </div>
            </div>

            <div
              data-testid="bolivia-gremial-consolidated"
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "12px"
              }}
            >
              <div style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                NETO CONSOLIDADO (1 SOLO LEDGER)
              </div>
              <div style={{ fontSize: "20px", fontWeight: 800 }}>
                {formatMoneyMinor(snapshot.gremialSummary.consolidatedSingleLedgerNetMinor)}
              </div>
              <div style={{ fontSize: "12px", color: colors.muted }}>
                Invariante ante traspasos internos
              </div>
            </div>
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
            <button
              type="button"
              data-testid="bolivia-gremial-add-sale-btn"
              onClick={() =>
                handleAddGremialMovement("MERCHANT_SALE_QR", 15_000, "Venta QR cobro mostrador")
              }
              style={{
                padding: "8px 14px",
                borderRadius: "10px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              + Registrar Venta QR (Bs 150,00)
            </button>
            <button
              type="button"
              data-testid="bolivia-gremial-xfer-home-btn"
              onClick={() =>
                handleAddGremialMovement(
                  "INTERNAL_MARGIN_TO_HOUSEHOLD",
                  20_000,
                  "Traspaso margen negocio a presupuesto hogar"
                )
              }
              style={{
                padding: "8px 14px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Traspasar Bs 200,00 de Margen al Hogar (Invariante 0 Doble Conteo)
            </button>
          </div>
        </main>
      )}

      {/* TAB 5: SCOPED COPILOT + SUPPORT EVIDENCE VIEW REQ-B27 + AI-OFF PROOF */}
      {activeTab === "assistant" && (
        <main
          style={{
            backgroundColor: colors.panel,
            border: `1px solid ${colors.border}`,
            borderRadius: "16px",
            padding: "16px"
          }}
        >
          <div
            style={{
              display: "flex",
              flexWrap: "wrap",
              justifyContent: "space-between",
              gap: "8px",
              marginBottom: "12px"
            }}
          >
            <div>
              <h2 style={{ margin: 0, fontSize: "18px" }}>
                Copiloto Acotado Zensy Asistente Bolivia (A0 Lectura / A1 Borrador)
              </h2>
              <div style={{ fontSize: "13px", color: colors.muted }}>
                El modelo nunca calcula saldos oficiales ni autoriza pagos. Cuota sesión:{" "}
                <strong data-testid="bolivia-assistant-quota">
                  {snapshot.remainingAiTurns}/{snapshot.maxAiTurns}
                </strong>
              </div>
            </div>
            <button
              type="button"
              data-testid="bolivia-reset-ai-quota-btn"
              onClick={() => handleReset("ai_quota")}
              style={{
                padding: "7px 12px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Restablecer Cuota IA (15/15)
            </button>
          </div>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", marginBottom: "12px" }}>
            {[
              "¿Tengo algún QR sospechoso de quishing?",
              "¿Cuánto llevo acumulado para mi Formulario 110?",
              "¿Cuánto me queda disponible después de mis compromisos QR?"
            ].map((q, idx) => (
              <button
                key={q}
                type="button"
                data-testid={`bolivia-quick-prompt-${idx}`}
                onClick={() => handleAssistantSubmit(q)}
                style={{
                  padding: "6px 10px",
                  borderRadius: "999px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 600,
                  cursor: "pointer"
                }}
              >
                {q}
              </button>
            ))}
          </div>

          <div style={{ display: "flex", gap: "8px", marginBottom: "14px" }}>
            <input
              type="text"
              aria-label="Escribir consulta para Zensy Asistente Bolivia"
              data-testid="bolivia-assistant-input"
              maxLength={280}
              placeholder="Pregunta sobre tus QRs pendientes, alertas ASFI o Formulario 110..."
              value={assistantPrompt}
              onChange={(e) => setAssistantPrompt(e.target.value)}
              style={{
                flex: 1,
                padding: "9px 12px",
                borderRadius: "10px",
                border: `1px solid ${colors.border}`,
                backgroundColor: colors.solidMoneyBg,
                color: colors.text
              }}
            />
            <button
              type="button"
              data-testid="bolivia-assistant-send-btn"
              onClick={() => handleAssistantSubmit()}
              style={{
                padding: "9px 14px",
                borderRadius: "10px",
                border: "none",
                backgroundColor: colors.accent,
                color: colors.accentText,
                fontWeight: 700,
                cursor: "pointer"
              }}
            >
              Consultar
            </button>
          </div>

          <div style={{ display: "grid", gap: "10px" }}>
            {assistantLog.map((entry, idx) => (
              <div
                key={`${entry.prompt}_${idx}`}
                data-testid={`bolivia-assistant-turn-${idx}`}
                style={{
                  backgroundColor: colors.solidMoneyBg,
                  border: `1px solid ${colors.border}`,
                  borderRadius: "12px",
                  padding: "12px"
                }}
              >
                <div style={{ fontSize: "12px", fontWeight: 700, color: colors.muted }}>
                  Tú: {entry.prompt}
                </div>
                <div style={{ marginTop: "6px", fontSize: "14px", fontWeight: 600 }}>
                  {entry.reply}
                </div>
              </div>
            ))}
          </div>
        </main>
      )}

      {/* DETERMINISTIC NATIVE CONFIRMATION MODAL (DYNAMIC LINKING ECDSA P-256) */}
      {challengeModal && challengeModal.item.decryptedCobro && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="bolivia-dl-modal-title"
          data-testid="bolivia-dynamic-linking-modal"
          style={{
            position: "fixed",
            inset: 0,
            backgroundColor: "rgba(9, 13, 22, 0.78)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            padding: "16px",
            zIndex: 50
          }}
        >
          <div
            style={{
              backgroundColor: colors.panel,
              color: colors.text,
              border: `2px solid ${colors.border}`,
              borderRadius: "18px",
              padding: "20px",
              maxWidth: "520px",
              width: "100%"
            }}
          >
            <div style={{ fontSize: "12px", fontWeight: 800, color: colors.muted }}>
              VISTA NATIVA DETERMINÍSTICA · DYNAMIC LINKING (ECDSA P-256)
            </div>
            <h2 id="bolivia-dl-modal-title" style={{ margin: "6px 0 12px 0", fontSize: "20px" }}>
              Autorizar Pago Vinculado al Destinatario
            </h2>

            <div
              style={{
                backgroundColor: colors.solidMoneyBg,
                border: `1px solid ${colors.border}`,
                borderRadius: "12px",
                padding: "14px",
                marginBottom: "12px"
              }}
            >
              <div>
                Titular Verificado:{" "}
                <strong>{challengeModal.item.decryptedCobro.titularDestino}</strong>
              </div>
              <div>
                CI / NIT: <strong>{challengeModal.item.decryptedCobro.ciDestinatario}</strong> ·
                Entidad: <strong>{challengeModal.item.decryptedCobro.codEIF}</strong> (
                {challengeModal.item.decryptedCobro.cuentaDestinoMasked})
              </div>
              <div style={{ fontSize: "22px", fontWeight: 800, marginTop: "8px" }}>
                Importe Exacto:{" "}
                {formatMoneyMinor(
                  challengeModal.item.decryptedCobro.importeMinor,
                  challengeModal.item.decryptedCobro.codMoneda
                )}
              </div>
              <div style={{ fontSize: "11px", color: colors.muted, marginTop: "6px" }}>
                Nonce: <code>{challengeModal.serverNonce}</code> · Digest:{" "}
                <code>{challengeModal.digestPreview}</code>
              </div>
            </div>

            {challengeModal.requiresStepUp && (
              <label
                style={{
                  display: "flex",
                  gap: "8px",
                  alignItems: "center",
                  padding: "10px",
                  borderRadius: "10px",
                  backgroundColor: colors.warnBg,
                  color: colors.warnText,
                  fontSize: "13px",
                  fontWeight: 700,
                  marginBottom: "12px"
                }}
              >
                <input
                  type="checkbox"
                  data-testid="bolivia-stepup-checkbox"
                  checked={stepUpChecked}
                  onChange={(e) => setStepUpChecked(e.target.checked)}
                />
                Confirmo verificación reforzada (monto &gt; Bs 400 o nuevo destinatario)
              </label>
            )}

            <div style={{ display: "flex", justifyContent: "flex-end", gap: "10px" }}>
              <button
                type="button"
                data-testid="bolivia-modal-cancel-btn"
                onClick={() => setChallengeModal(null)}
                style={{
                  padding: "9px 14px",
                  borderRadius: "10px",
                  border: `1px solid ${colors.border}`,
                  backgroundColor: colors.solidMoneyBg,
                  color: colors.text,
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Cancelar
              </button>
              <button
                type="button"
                data-testid="bolivia-modal-sign-btn"
                onClick={() => {
                  void confirmHardwareSignatureAndPay();
                }}
                style={{
                  padding: "9px 16px",
                  borderRadius: "10px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontWeight: 800,
                  cursor: "pointer"
                }}
              >
                Firmar con Huella Hardware (ECDSA P-256)
              </button>
            </div>
          </div>
        </div>
      )}

      {lastSignatureProof && (
        <footer
          data-testid="bolivia-last-signature-proof"
          style={{ marginTop: "14px", fontSize: "12px", color: colors.muted }}
        >
          Última prueba criptográfica P-256 emitida: <code>{lastSignatureProof}</code>
        </footer>
      )}
    </div>
  );
};
