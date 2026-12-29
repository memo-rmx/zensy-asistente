import React, { useState } from "react";
import { QrCodeSvg } from "./QrCodeSvg";
import { AppetiteBadge, AppetiteGlassLayer, AppetiteIcon, triggerAppetiteHaptic } from "./appetite";
import { formatMoneyMinor } from "./types";

export interface SharedRoomParticipantUi {
  email: string;
  displayName: string;
  initials: string;
  photoUrl?: string | null;
  online: boolean;
  paymentConfirmed?: boolean;
}

export interface SharedRoomVoteGroupUi {
  targetKey: string;
  labelEs: string;
  voterInitials: string[];
  voterNames: string[];
  count: number;
}

export interface SharedRoomParticipantShareUi {
  email: string;
  displayName: string;
  initials: string;
  amountMinor: number;
  confirmedInRoom: boolean;
}

export interface SharedRoomLiveSplitUi {
  titleEs: string;
  totalAmountMinor: number;
  participantCount: number;
  baseShareMinor: number;
  organizerShareMinor: number;
  shares: SharedRoomParticipantShareUi[];
  zeroCustodyNoticeEs: string;
}

export interface SharedRoomSnapshotUi {
  roomId: string;
  titleEs: string;
  city: string;
  sharePath: string;
  revisionSeq: number;
  unchanged?: boolean;
  participants: SharedRoomParticipantUi[];
  votes: SharedRoomVoteGroupUi[];
  activePerks?: string[];
  liveSplit?: SharedRoomLiveSplitUi | null;
}

interface PanelColors {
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
}

export interface SharedRoomModalProps {
  open: boolean;
  onClose: () => void;
  room: SharedRoomSnapshotUi | null;
  creating: boolean;
  isGlass: boolean;
  isMobile: boolean;
  colors: PanelColors;
  onCreateRoom: () => void;
  onTriggerRoomSplit: () => void;
  onLeaveRoom: () => void;
}

export const SharedRoomModal: React.FC<SharedRoomModalProps> = ({
  open,
  onClose,
  room,
  creating,
  isGlass,
  isMobile,
  colors,
  onCreateRoom,
  onTriggerRoomSplit,
  onLeaveRoom
}) => {
  const [copied, setCopied] = useState(false);

  if (!open) return null;

  const fullUrl =
    room && typeof window !== "undefined"
      ? `${window.location.origin}${room.sharePath}`
      : room?.sharePath ?? "";

  const cardFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.panel, border: `${colors.borderWidth} solid ${colors.border}` };
  const insetFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };
  const pillFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.solidMoneyBg, border: `${colors.borderWidth} solid ${colors.border}` };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Sala Compartida en Vivo @9corps.com"
      data-testid="shared-room-modal"
      style={{
        position: "fixed",
        inset: 0,
        zIndex: 68,
        backgroundColor: "rgba(10, 14, 24, 0.54)",
        backdropFilter: "blur(8px)",
        WebkitBackdropFilter: "blur(8px)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: isMobile ? "12px" : "24px"
      }}
    >
      <div
        className="ap-glass-card"
        style={{
          ...cardFallback,
          position: "relative",
          width: "100%",
          maxWidth: "520px",
          borderRadius: "28px",
          padding: isMobile ? "18px" : "24px",
          color: colors.text,
          maxHeight: "90vh",
          overflowY: "auto"
        }}
      >
        <AppetiteGlassLayer variant="tinted" borderRadius="28px" />
        <div style={{ position: "relative", zIndex: 1, display: "flex", flexDirection: "column", gap: "14px" }}>
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px" }}>
            <div>
              <strong style={{ fontSize: "18px", color: colors.text, display: "block" }}>
                Sala Compartida en Vivo (@9corps.com)
              </strong>
              <span style={{ fontSize: "13px", color: colors.muted }}>
                Todos los miembros colaboran sobre la misma lista, votan opciones y dividen la cuenta.
              </span>
            </div>
            <button
              type="button"
              data-testid="shared-room-close-btn"
              className="ap-glass-pill"
              onClick={onClose}
              style={{
                ...pillFallback,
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

          {!room ? (
            <div style={{ display: "flex", flexDirection: "column", gap: "12px" }}>
              <div className="ap-glass-inset" style={{ ...insetFallback, padding: "14px", borderRadius: "16px", fontSize: "14px", color: colors.text, lineHeight: 1.5 }}>
                Al abrir una Sala Compartida, el proyector muestra un código QR. Los demás directores con cuenta <strong>@9corps.com</strong> escanean desde su celular y entran en tiempo real al mismo chat con Zensy.
              </div>
              <button
                type="button"
                disabled={creating}
                data-testid="shared-room-create-btn"
                onClick={onCreateRoom}
                style={{
                  minHeight: "46px",
                  padding: "10px 18px",
                  borderRadius: "999px",
                  border: "none",
                  backgroundColor: colors.accent,
                  color: colors.accentText,
                  fontSize: "15px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                {creating ? "Creando sala compartida..." : "Crear Sala Compartida y generar QR"}
              </button>
            </div>
          ) : (
            <>
              {/* Scannable QR for Projector */}
              <div
                className="ap-glass-inset"
                style={{
                  ...insetFallback,
                  padding: "16px",
                  borderRadius: "20px",
                  display: "flex",
                  flexDirection: "column",
                  alignItems: "center",
                  gap: "10px"
                }}
              >
                <div
                  data-testid="shared-room-qr-box"
                  style={{
                    backgroundColor: "#FFFFFF",
                    padding: "12px",
                    borderRadius: "16px",
                    border: "1px solid rgba(15, 23, 42, 0.12)"
                  }}
                >
                  <QrCodeSvg
                    payload={fullUrl}
                    sizePx={172}
                    ariaLabel={`Código QR para unirse a la sala ${room.roomId}`}
                    testId="shared-room-qr-svg"
                  />
                </div>
                <strong data-testid="shared-room-id-label" style={{ fontSize: "14px", color: colors.text }}>
                  Código de sala: {room.roomId}
                </strong>
                <div style={{ display: "flex", flexWrap: "wrap", gap: "8px", justifyContent: "center" }}>
                  <button
                    type="button"
                    data-testid="shared-room-copy-link-btn"
                    className="ap-glass-pill"
                    onClick={() => {
                      if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                        void navigator.clipboard.writeText(fullUrl);
                      }
                      setCopied(true);
                      setTimeout(() => setCopied(false), 2400);
                    }}
                    style={{
                      ...pillFallback,
                      minHeight: "40px",
                      padding: "6px 14px",
                      borderRadius: "999px",
                      color: colors.text,
                      fontSize: "13px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    {copied ? "Enlace copiado" : "Copiar enlace @9corps.com"}
                  </button>
                  <button
                    type="button"
                    data-testid="shared-room-split-btn"
                    onClick={() => {
                      triggerAppetiteHaptic("impactLight");
                      onTriggerRoomSplit();
                      onClose();
                    }}
                    style={{
                      minHeight: "40px",
                      padding: "6px 16px",
                      borderRadius: "999px",
                      border: "none",
                      backgroundColor: colors.accent,
                      color: colors.accentText,
                      fontSize: "13px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    Dividir cuenta entre los presentes ({room.participants.length})
                  </button>
                </div>
              </div>

              {/* Connected Participants List */}
              <div style={{ display: "flex", flexDirection: "column", gap: "6px" }}>
                <strong style={{ fontSize: "14px", color: colors.text }}>
                  Conectados en esta sala ({room.participants.length})
                </strong>
                <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                  {room.participants.map((p) => (
                    <AppetiteBadge key={p.email} tone={p.online ? "success" : "neutral"}>
                      {p.initials} · {p.displayName}
                    </AppetiteBadge>
                  ))}
                </div>
              </div>

              <button
                type="button"
                data-testid="shared-room-leave-btn"
                className="ap-glass-pill"
                onClick={onLeaveRoom}
                style={{
                  ...pillFallback,
                  minHeight: "38px",
                  padding: "6px 14px",
                  borderRadius: "999px",
                  color: colors.muted,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer",
                  alignSelf: "flex-start"
                }}
              >
                Salir de esta sala compartida
              </button>
            </>
          )}
        </div>
      </div>
    </div>
  );
};

export interface SharedRoomLiveSplitCardProps {
  split: SharedRoomLiveSplitUi;
  isGlass: boolean;
  colors: PanelColors;
  onConfirmMyShare: () => void;
}

export const SharedRoomLiveSplitCard: React.FC<SharedRoomLiveSplitCardProps> = ({
  split,
  isGlass,
  colors,
  onConfirmMyShare
}) => {
  const cardFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.panel, border: `${colors.borderWidth} solid ${colors.border}` };
  const insetFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };

  return (
    <div
      data-testid="shared-room-live-split-card"
      className="ap-glass-card"
      style={{
        ...cardFallback,
        width: "100%",
        padding: "16px 18px",
        borderRadius: "22px",
        display: "flex",
        flexDirection: "column",
        gap: "12px"
      }}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
        <div>
          <strong style={{ fontSize: "16px", color: colors.text, display: "block" }}>
            Vaquita en Vivo de la Sala · {split.titleEs}
          </strong>
          <span style={{ fontSize: "13px", color: colors.muted }}>
            Total {formatMoneyMinor(split.totalAmountMinor)} entre {split.participantCount} personas · Base {formatMoneyMinor(split.baseShareMinor)} c/u
          </span>
        </div>
        <AppetiteBadge tone="success">Bs 0,00 custodia</AppetiteBadge>
      </div>

      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(180px, 1fr))", gap: "8px" }}>
        {split.shares.map((sh) => (
          <div
            key={sh.email}
            className="ap-glass-inset"
            style={{
              ...insetFallback,
              padding: "10px 12px",
              borderRadius: "14px",
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              gap: "8px"
            }}
          >
            <div style={{ display: "flex", flexDirection: "column", minWidth: 0 }}>
              <strong style={{ fontSize: "13px", color: colors.text, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                {sh.displayName}
              </strong>
              <span style={{ fontSize: "12px", fontWeight: 700, color: sh.confirmedInRoom ? colors.okText : colors.muted }}>
                {sh.confirmedInRoom ? "Confirmado en sala" : "Pendiente"}
              </span>
            </div>
            <strong style={{ fontSize: "15px", color: colors.accent }}>
              {formatMoneyMinor(sh.amountMinor)}
            </strong>
          </div>
        ))}
      </div>

      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "8px" }}>
        <span style={{ fontSize: "12px", color: colors.muted, flex: "1 1 240px" }}>
          {split.zeroCustodyNoticeEs}
        </span>
        <button
          type="button"
          data-testid="shared-room-confirm-share-btn"
          onClick={() => {
            triggerAppetiteHaptic("selection");
            onConfirmMyShare();
          }}
          style={{
            minHeight: "40px",
            padding: "8px 16px",
            borderRadius: "999px",
            border: "none",
            backgroundColor: colors.accent,
            color: colors.accentText,
            fontSize: "13px",
            fontWeight: 700,
            cursor: "pointer"
          }}
        >
          Confirmar mi parte en sala
        </button>
      </div>
    </div>
  );
};

export interface BoardWowPlaybookDrawerProps {
  open: boolean;
  onClose: () => void;
  isGlass: boolean;
  isMobile: boolean;
  colors: PanelColors;
  onStartLiveCall: () => void;
  onOpenSharedRoom: () => void;
  onRunPrompt: (prompt: string) => void;
  onLoadSamplePhoto: (kind: "sala" | "perfume" | "hogar") => void;
  onRunSampleWaQr: (impostor: boolean) => void;
}

export const BoardWowPlaybookDrawer: React.FC<BoardWowPlaybookDrawerProps> = ({
  open,
  onClose,
  isGlass,
  isMobile,
  colors,
  onStartLiveCall,
  onOpenSharedRoom,
  onRunPrompt,
  onLoadSamplePhoto,
  onRunSampleWaQr
}) => {
  if (!open) return null;

  const cardFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.panel, border: `${colors.borderWidth} solid ${colors.border}` };
  const insetFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };
  const pillFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.solidMoneyBg, border: `${colors.borderWidth} solid ${colors.border}` };

  const acts = [
    {
      id: "act-1-call",
      badge: "Acto 1 · Voz en Vivo",
      title: "Llamar a Zensy con voz natural y pantalla sincronizada",
      desc: "Habla en altavoz y mira cómo Zensy responde en español latino mientras construye las listas y tarjetas en pantalla.",
      cta: "Abrir llamada en vivo",
      action: () => {
        onClose();
        onStartLiveCall();
      }
    },
    {
      id: "act-2-shared",
      badge: "Acto 2 · Colaborativo @9corps",
      title: "Sala Compartida en Vivo (QR, votación y división de cuenta)",
      desc: "Proyecta el QR para que el equipo entre desde sus celulares, agregue ítems, vote opciones y divida la cuenta.",
      cta: "Abrir Sala Compartida",
      action: () => {
        onClose();
        onOpenSharedRoom();
      }
    },
    {
      id: "act-3-vision-sala",
      badge: "Acto 3 · Visión de Hogar",
      title: "Foto real de Sala: sillas en Casaideas, Multicenter y Dismac",
      desc: "Analiza una fotografía real de sala moderna para combinar colores, madera y presupuesto con opciones listas.",
      cta: "Cargar foto real de Sala",
      action: () => {
        onClose();
        onLoadSamplePhoto("sala");
      }
    },
    {
      id: "act-4-vision-perfume",
      badge: "Acto 4 · Sommelier Visual",
      title: "Foto real de Perfume: equivalentes en Cosmet y Dismac",
      desc: "Identifica la familia olfativa del frasco y cruza alternativas desde accesibles hasta diseñador en Cosmet y Dismac.",
      cta: "Cargar foto real de Perfume",
      action: () => {
        onClose();
        onLoadSamplePhoto("perfume");
      }
    },
    {
      id: "act-5-basket-hipervale",
      badge: "Acto 5 · 7 Cadenas y Hipervale",
      title: "Churrasco para 12 personas y Vale Hipermaxi al 99%",
      desc: "Compara 5 supermercados (incl. PedidosYa Market) y 2 farmacias por Bs/Litro, aplica descuento BMSC y emite un vale digital listo para caja.",
      cta: "Ejecutar Churrasco",
      action: () => {
        onClose();
        onRunPrompt("Churrasco para 12 personas máximo 750 Bs en Santa Cruz con tarjeta BMSC");
      }
    },
    {
      id: "act-6-antiquish",
      badge: "Acto 6 · Escudo BCB / ASFI",
      title: "Bloqueo Anti-Quishing en Vivo ante QR impostor",
      desc: "Verifica la razón social oficial antes de pagar y frena automáticamente un QR fraudulento disfrazado de comercio.",
      cta: "Probar QR Impostor",
      action: () => {
        onClose();
        onRunSampleWaQr(true);
      }
    },
    {
      id: "act-7-skeptic",
      badge: "Acto 7 · Presupuesto Exacto",
      title: "Amigo Secreto cerrado hasta Bs 250 con votación en sala",
      desc: "Propone combos curados sin pasarse ni un boliviano y habilita votación en tiempo real entre los presentes.",
      cta: "Probar Amigo Secreto",
      action: () => {
        onClose();
        onRunPrompt("Tengo que jugar amigo secreto, le gusta el café de especialidad, leer, las plantas y cosas minimalistas para su escritorio, tengo 250 bolivianos");
      }
    },
    {
      id: "act-8-egx-hogar",
      badge: "Acto 8 · elgenioX y egXservicios",
      title: "Foto-Diagnóstico de fuga en casa con repuesto y técnico",
      desc: "Analiza la foto de un sifón goteando, cotiza repuestos exactos con envío rápido y agenda plomero con tarifa cerrada.",
      cta: "Probar Foto Hogar egXservicios",
      action: () => {
        onClose();
        onLoadSamplePhoto("hogar");
      }
    },
    {
      id: "act-9-direct-wa",
      badge: "Acto 9 · Canal Directo 0% Comisión",
      title: "Pollería por WhatsApp directo y moto Yango frente a apps",
      desc: "Compara el menú inflado de apps contra WhatsApp oficial con moto propia o Yango y valida el QR Simple BCB.",
      cta: "Probar Delivery Directo 0%",
      action: () => {
        onClose();
        onRunPrompt("Quiero pedir un combo familiar de pollo a la brasa para 4 por WhatsApp directo sin comisión de app y compararlo con PedidosYa y moto Yango Delivery");
      }
    },
    {
      id: "act-10-office-pension",
      badge: "Acto 10 · Pensión de Oficina",
      title: "Almuerzo de Oficina (6 personas): 1 solo pedido y 1 solo QR",
      desc: "Consolida sopas y segundos para cocina, desbloquea envío gratis desde 5 platos y divide la cuenta sin custodia.",
      cta: "Armar Almuerzo de Oficina",
      action: () => {
        onClose();
        onRunPrompt("Armemos el pedido de almuerzo de pensión para la oficina, somos 6 compañeros con 1 solo pedido y 1 solo QR");
      }
    },
    {
      id: "act-11-beverage-zone",
      badge: "Acto 11 · Bebidas & Licorerías por Zona",
      title: "PedidosYa Market vs. Licorerías en App vs. Yango + Súper Cercano",
      desc: "Resuelve sobreprecios (+24%) y penalizaciones por ubicación (Urubó / Achumani / Tiquipaya), cadena de frío, horario 24h y Anti-Quishing.",
      cta: "Optimizar Bebidas por Zona",
      action: () => {
        onClose();
        onRunPrompt("Quiero pedir bebidas por delivery comparando PedidosYa Market, licorerías, Yango y supermercado cercano según mi zona");
      }
    }
  ];

  return (
    <section
      aria-label="Guion interactivo de 11 demostraciones en vivo para Directorio"
      data-testid="board-wow-drawer"
      className="ap-glass-card"
      style={{
        ...cardFallback,
        width: "100%",
        padding: isMobile ? "14px" : "18px",
        borderRadius: "24px",
        display: "flex",
        flexDirection: "column",
        gap: "12px"
      }}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px", flexWrap: "wrap" }}>
        <div>
          <strong style={{ fontSize: "17px", color: colors.text, display: "block" }}>
            Guion Directorio · 11 Demostraciones en Vivo
          </strong>
          <span style={{ fontSize: "13px", color: colors.muted }}>
            Toca cualquier caso para mostrar en vivo flujos reales de compras, pagos verificados y ahorro en Bolivia.
          </span>
        </div>
        <button
          type="button"
          data-testid="board-wow-close-btn"
          className="ap-glass-pill"
          onClick={onClose}
          style={{
            ...pillFallback,
            minHeight: "36px",
            padding: "4px 12px",
            borderRadius: "999px",
            color: colors.text,
            fontSize: "13px",
            fontWeight: 700,
            cursor: "pointer"
          }}
        >
          Ocultar guion
        </button>
      </div>

      <div
        style={{
          display: "grid",
          gridTemplateColumns: isMobile ? "1fr" : "repeat(2, minmax(0, 1fr))",
          gap: "10px"
        }}
      >
        {acts.map((act) => (
          <div
            key={act.id}
            className="ap-glass-inset"
            style={{
              ...insetFallback,
              padding: "13px 14px",
              borderRadius: "16px",
              display: "flex",
              flexDirection: "column",
              justifyContent: "space-between",
              gap: "8px"
            }}
          >
            <div style={{ display: "flex", flexDirection: "column", gap: "4px" }}>
              <span style={{ fontSize: "11px", fontWeight: 800, color: colors.accent }}>
                {act.badge}
              </span>
              <strong style={{ fontSize: "14px", color: colors.text, lineHeight: 1.3 }}>
                {act.title}
              </strong>
              <span style={{ fontSize: "12px", color: colors.muted, lineHeight: 1.4 }}>
                {act.desc}
              </span>
            </div>
            <button
              type="button"
              data-testid={`board-wow-${act.id}`}
              className="ap-glass-pill"
              onClick={() => {
                triggerAppetiteHaptic("impactLight");
                act.action();
              }}
              style={{
                ...pillFallback,
                minHeight: "38px",
                padding: "6px 14px",
                borderRadius: "999px",
                color: colors.accent,
                fontSize: "13px",
                fontWeight: 700,
                cursor: "pointer",
                alignSelf: "flex-start",
                display: "inline-flex",
                alignItems: "center",
                gap: "6px"
              }}
            >
              <AppetiteIcon name="sparkles" size={14} color={colors.accent} />
              <span>{act.cta}</span>
            </button>
          </div>
        ))}
      </div>
    </section>
  );
};
