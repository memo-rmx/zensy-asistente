import React, { useCallback, useEffect, useRef, useState } from "react";
import { AppetiteBadge, AppetiteGlassLayer, AppetiteIcon, triggerAppetiteHaptic } from "./appetite";

export type ElevenLabsVoicePreset = "alma" | "cristina" | "marcus";

interface CallColors {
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

export interface LiveCallTurnResult {
  replyTextEs: string;
  spokenBriefEs?: string;
}

export interface ZensyLiveCallModalProps {
  open: boolean;
  onClose: () => void;
  city: string;
  isGlass: boolean;
  isMobile: boolean;
  colors: CallColors;
  apiBaseUrl?: string;
  sandboxBearerToken?: string;
  inSharedRoom?: boolean;
  onTriggerRoomSplit?: () => Promise<void> | void;
  onExecuteCallTurn: (opts: {
    text: string;
    displayUserText?: string;
    rawVoiceTranscript?: string;
    audioBase64?: string;
    mimeType?: string;
  }) => Promise<LiveCallTurnResult | null>;
}

const VOICE_PRESETS: Array<{ id: ElevenLabsVoicePreset; label: string; desc: string }> = [
  { id: "alma", label: "Alma", desc: "Ejecutiva" },
  { id: "cristina", label: "Cristina", desc: "Cercana" },
  { id: "marcus", label: "Marcus", desc: "Masculina" }
];

function downsampleToPcm16(float32: Float32Array, inputSampleRate: number, targetSampleRate = 16000): Int16Array {
  if (inputSampleRate === targetSampleRate) {
    const out = new Int16Array(float32.length);
    for (let i = 0; i < float32.length; i++) {
      const s = Math.max(-1, Math.min(1, float32[i] ?? 0));
      out[i] = s < 0 ? Math.round(s * 0x8000) : Math.round(s * 0x7fff);
    }
    return out;
  }
  const ratio = inputSampleRate / targetSampleRate;
  const newLength = Math.max(1, Math.floor(float32.length / ratio));
  const out = new Int16Array(newLength);
  for (let i = 0; i < newLength; i++) {
    const pos = i * ratio;
    const idx = Math.floor(pos);
    const frac = pos - idx;
    const s0 = float32[idx] ?? 0;
    const s1 = float32[Math.min(idx + 1, float32.length - 1)] ?? s0;
    const sample = Math.max(-1, Math.min(1, s0 + (s1 - s0) * frac));
    out[i] = sample < 0 ? Math.round(sample * 0x8000) : Math.round(sample * 0x7fff);
  }
  return out;
}

function int16ToBase64(pcm: Int16Array): string {
  const bytes = new Uint8Array(pcm.buffer, pcm.byteOffset, pcm.byteLength);
  let bin = "";
  const chunkSize = 0x8000;
  for (let i = 0; i < bytes.length; i += chunkSize) {
    bin += String.fromCharCode(...bytes.subarray(i, i + chunkSize));
  }
  return btoa(bin);
}

function base64Pcm16ToFloat32(b64: string): Float32Array {
  const bin = atob(b64);
  const len = Math.floor(bin.length / 2);
  const out = new Float32Array(len);
  for (let i = 0; i < len; i++) {
    const lo = bin.charCodeAt(i * 2);
    const hi = bin.charCodeAt(i * 2 + 1);
    let val = (hi << 8) | lo;
    if (val >= 0x8000) val -= 0x10000;
    out[i] = val / 32768;
  }
  return out;
}

/**
 * Full-Duplex Real-Time Phone Call Card powered by ElevenLabs Conversational AI
 * (`wss://api.elevenlabs.io/v1/convai/conversation`, `scribe_realtime` + `turn_v3` +
 * `eleven_flash_v2_5` + instant barge-in + live `client_tool_call` screen sync).
 * Floating PiP design leaves the chat and shared room cards 100% visible & interactive during the call.
 */
export const ZensyLiveCallModal: React.FC<ZensyLiveCallModalProps> = ({
  open,
  onClose,
  city,
  isGlass,
  isMobile,
  colors,
  apiBaseUrl,
  sandboxBearerToken,
  inSharedRoom = false,
  onTriggerRoomSplit,
  onExecuteCallTurn
}) => {
  const [voicePreset, setVoicePreset] = useState<ElevenLabsVoicePreset>("alma");
  const [callPhase, setCallPhase] = useState<
    "connecting" | "listening" | "speaking" | "tool_running" | "ending" | "error" | "preview"
  >("connecting");
  const [isMuted, setIsMuted] = useState(false);
  const [minimized, setMinimized] = useState(false);
  const [elapsedSec, setElapsedSec] = useState(0);
  const [voiceEnergy, setVoiceEnergy] = useState(0);
  const [providerLabel, setProviderLabel] = useState("ElevenLabs Voz Full-Duplex");
  const [liveUserLine, setLiveUserLine] = useState("");
  const [liveAgentLine, setLiveAgentLine] = useState("Conectando llamada en vivo con Zensy...");
  const [errorDetail, setErrorDetail] = useState("");

  const wsRef = useRef<WebSocket | null>(null);
  const audioCtxRef = useRef<AudioContext | null>(null);
  const processorRef = useRef<ScriptProcessorNode | null>(null);
  const micStreamRef = useRef<MediaStream | null>(null);
  const activeSourcesRef = useRef<Set<AudioBufferSourceNode>>(new Set());
  const nextPlayTimeRef = useRef<number>(0);
  const pendingUserTranscriptRef = useRef<string>("");
  const hangupScheduledRef = useRef<boolean>(false);
  const hangupTimerRef = useRef<number | null>(null);
  const lastUserFarewellRef = useRef<boolean>(false);
  const mutedRef = useRef<boolean>(false);
  mutedRef.current = isMuted;
  const openRef = useRef<boolean>(open);
  openRef.current = open;
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;
  const onExecuteCallTurnRef = useRef(onExecuteCallTurn);
  onExecuteCallTurnRef.current = onExecuteCallTurn;
  const onTriggerRoomSplitRef = useRef(onTriggerRoomSplit);
  onTriggerRoomSplitRef.current = onTriggerRoomSplit;
  const inSharedRoomRef = useRef(inSharedRoom);
  inSharedRoomRef.current = inSharedRoom;

  const stopPlaybackQueue = useCallback(() => {
    activeSourcesRef.current.forEach((src) => {
      try {
        src.stop();
      } catch {
        // ignore
      }
    });
    activeSourcesRef.current.clear();
    if (audioCtxRef.current) {
      nextPlayTimeRef.current = audioCtxRef.current.currentTime;
    }
  }, []);

  const teardownCall = useCallback(() => {
    if (hangupTimerRef.current !== null) {
      window.clearTimeout(hangupTimerRef.current);
      hangupTimerRef.current = null;
    }
    stopPlaybackQueue();
    if (wsRef.current) {
      try {
        wsRef.current.onclose = null;
        wsRef.current.onerror = null;
        wsRef.current.onmessage = null;
        wsRef.current.close();
      } catch {
        // ignore
      }
      wsRef.current = null;
    }
    if (processorRef.current) {
      try {
        processorRef.current.disconnect();
      } catch {
        // ignore
      }
      processorRef.current = null;
    }
    if (micStreamRef.current) {
      micStreamRef.current.getTracks().forEach((t) => t.stop());
      micStreamRef.current = null;
    }
    if (audioCtxRef.current) {
      void audioCtxRef.current.close().catch(() => {});
      audioCtxRef.current = null;
    }
    setVoiceEnergy(0);
  }, [stopPlaybackQueue]);

  const scheduleGracefulAutoHangup = useCallback(
    (closingLine?: string) => {
      if (hangupScheduledRef.current || !openRef.current) return;
      hangupScheduledRef.current = true;
      mutedRef.current = true;
      setCallPhase("ending");
      if (closingLine) {
        setLiveAgentLine(closingLine);
      }
      const startedAt = Date.now();
      const checkDrain = () => {
        if (!openRef.current) return;
        const elapsed = Date.now() - startedAt;
        const ctx = audioCtxRef.current;
        const audioIdle =
          activeSourcesRef.current.size === 0 &&
          (!ctx || nextPlayTimeRef.current <= ctx.currentTime + 0.05);
        if ((elapsed >= 800 && audioIdle) || elapsed >= 4200) {
          triggerAppetiteHaptic("impactLight");
          teardownCall();
          onCloseRef.current();
          return;
        }
        hangupTimerRef.current = window.setTimeout(checkDrain, 120);
      };
      hangupTimerRef.current = window.setTimeout(checkDrain, 800);
    },
    [teardownCall]
  );

  const schedulePcm16Playback = useCallback((audioBase64: string) => {
    const ctx = audioCtxRef.current;
    if (!ctx || !audioBase64) return;
    if (ctx.state === "suspended") {
      void ctx.resume().catch(() => {});
    }
    try {
      const float32 = base64Pcm16ToFloat32(audioBase64);
      if (float32.length === 0) return;
      const buf = ctx.createBuffer(1, float32.length, 16000);
      buf.getChannelData(0).set(float32);
      const src = ctx.createBufferSource();
      src.buffer = buf;
      src.connect(ctx.destination);
      const now = ctx.currentTime;
      const startAt = Math.max(now + 0.02, nextPlayTimeRef.current);
      nextPlayTimeRef.current = startAt + buf.duration;
      activeSourcesRef.current.add(src);
      setCallPhase("speaking");
      src.onended = () => {
        activeSourcesRef.current.delete(src);
        if (activeSourcesRef.current.size === 0 && openRef.current) {
          setCallPhase((cur) => (cur === "speaking" ? "listening" : cur));
        }
      };
      src.start(startAt);
    } catch {
      // ignore malformed chunk
    }
  }, []);

  const connectDuplexSession = useCallback(
    async (preset: ElevenLabsVoicePreset) => {
      teardownCall();
      hangupScheduledRef.current = false;
      lastUserFarewellRef.current = false;
      pendingUserTranscriptRef.current = "";
      setCallPhase("connecting");
      setErrorDetail("");
      setLiveUserLine("");
      setLiveAgentLine("Conectando llamada telefónica en vivo con Zensy...");

      // Offline standalone preview (e.g. Playwright against Vite preview with apiBaseUrl === undefined)
      if (apiBaseUrl === undefined) {
        setCallPhase("preview");
        setProviderLabel("ElevenLabs ConvAI Full-Duplex (vista previa)");
        setLiveAgentLine("Hola, soy Zensy. En vivo me conecto con tu micrófono en manos libres mientras muestro las opciones en pantalla.");
        return;
      }

      if (typeof navigator === "undefined" || !navigator.mediaDevices?.getUserMedia) {
        setCallPhase("error");
        setErrorDetail("Tu navegador no permite acceso al micrófono en esta ventana.");
        return;
      }

      try {
        const headers: Record<string, string> = { "Content-Type": "application/json" };
        if (sandboxBearerToken) headers.Authorization = `Bearer ${sandboxBearerToken}`;

        const [micStream, sessionRes] = await Promise.all([
          navigator.mediaDevices.getUserMedia({
            audio: {
              echoCancellation: true,
              noiseSuppression: true,
              autoGainControl: true,
              channelCount: 1
            }
          }),
          fetch(`${apiBaseUrl}/api/bolivia/v1/agent/convai-session`, {
            method: "POST",
            headers,
            credentials: "same-origin",
            body: JSON.stringify({
              city,
              voicePreset: preset,
              inSharedRoom: inSharedRoomRef.current
            })
          })
        ]);

        if (!openRef.current) {
          micStream.getTracks().forEach((t) => t.stop());
          return;
        }

        if (!sessionRes.ok) {
          micStream.getTracks().forEach((t) => t.stop());
          setCallPhase("error");
          setErrorDetail(`No pudimos iniciar la llamada en el servidor (HTTP ${sessionRes.status}).`);
          return;
        }

        const session = (await sessionRes.json()) as {
          ready?: boolean;
          signedUrl?: string;
          voiceId?: string;
          errorEs?: string;
        };
        if (!session.ready || !session.signedUrl) {
          micStream.getTracks().forEach((t) => t.stop());
          setCallPhase("error");
          setErrorDetail(session.errorEs || "No pudimos abrir el canal de voz con ElevenLabs.");
          return;
        }

        micStreamRef.current = micStream;
        const AudioCtx =
          window.AudioContext ||
          (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
        const ctx = new AudioCtx();
        audioCtxRef.current = ctx;
        if (ctx.state === "suspended") {
          await ctx.resume().catch(() => {});
        }
        nextPlayTimeRef.current = ctx.currentTime;

        const ws = new WebSocket(session.signedUrl);
        wsRef.current = ws;

        ws.onopen = () => {
          if (!openRef.current) {
            ws.close();
            return;
          }
          setProviderLabel("ElevenLabs ConvAI · Full-Duplex en vivo");
          setCallPhase("listening");

          const initMsg: Record<string, unknown> = {
            type: "conversation_initiation_client_data"
          };
          if (preset !== "alma" && session.voiceId) {
            initMsg.conversation_config_override = {
              tts: { voice_id: session.voiceId }
            };
          }
          ws.send(JSON.stringify(initMsg));

          // Continuous full-duplex 16kHz PCM16 capture (zero blob: AudioWorklet CSP issues!)
          const source = ctx.createMediaStreamSource(micStream);
          const processor = ctx.createScriptProcessor(4096, 1, 1);
          const silentSink = ctx.createGain();
          silentSink.gain.value = 0;

          processor.onaudioprocess = (ev) => {
            if (!openRef.current || ws.readyState !== WebSocket.OPEN || mutedRef.current) return;
            const input = ev.inputBuffer.getChannelData(0);
            let sum = 0;
            for (let i = 0; i < input.length; i++) {
              const v = input[i] ?? 0;
              sum += v * v;
            }
            const rms = Math.min(1, Math.sqrt(sum / Math.max(1, input.length)) * 5.5);
            setVoiceEnergy(rms);
            const pcm16 = downsampleToPcm16(input, ctx.sampleRate, 16000);
            ws.send(JSON.stringify({ user_audio_chunk: int16ToBase64(pcm16) }));
          };

          source.connect(processor);
          processor.connect(silentSink);
          silentSink.connect(ctx.destination);
          processorRef.current = processor;
        };

        ws.onmessage = (ev) => {
          if (!openRef.current || typeof ev.data !== "string") return;
          let msg: Record<string, unknown>;
          try {
            msg = JSON.parse(ev.data) as Record<string, unknown>;
          } catch {
            return;
          }
          const type = String(msg.type || "");

          if (type === "ping") {
            const pingEvt = msg.ping_event as { event_id?: number } | undefined;
            if (ws.readyState === WebSocket.OPEN) {
              ws.send(JSON.stringify({ type: "pong", event_id: pingEvt?.event_id }));
            }
            return;
          }

          if (type === "audio") {
            const audioEvt = msg.audio_event as { audio_base_64?: string } | undefined;
            const b64 = audioEvt?.audio_base_64 || (typeof msg.audio === "string" ? msg.audio : "");
            if (b64) schedulePcm16Playback(b64);
            return;
          }

          if (type === "interruption") {
            stopPlaybackQueue();
            setCallPhase("listening");
            return;
          }

          if (type === "user_transcript") {
            const uEvt = msg.user_transcription_event as { user_transcript?: string } | undefined;
            const txt = (uEvt?.user_transcript || "").trim();
            if (txt) {
              setLiveUserLine(txt);
              pendingUserTranscriptRef.current = pendingUserTranscriptRef.current
                ? `${pendingUserTranscriptRef.current} ${txt}`.slice(-480)
                : txt;
              if (
                /\b(cuelga la llamada|colgar llamada|corta la llamada|cortar llamada|cuelga por favor|cuelga zensy)\b/i.test(
                  txt
                )
              ) {
                scheduleGracefulAutoHangup("Colgando llamada. ¡Hasta pronto!");
              } else if (
                /\b(eso es todo|nada m[aá]s gracias|muchas gracias chao|gracias hasta luego|chao|hasta luego|hasta pronto|adi[oó]s)\b/i.test(
                  txt
                )
              ) {
                lastUserFarewellRef.current = true;
              } else {
                lastUserFarewellRef.current = false;
              }
            }
            return;
          }

          if (type === "agent_response") {
            const aEvt = msg.agent_response_event as { agent_response?: string } | undefined;
            const txt = (aEvt?.agent_response || "").trim();
            if (txt) {
              setLiveAgentLine(txt);
              if (
                lastUserFarewellRef.current &&
                /\b(hasta luego|hasta pronto|fue un gusto|excelente d[ií]a|que tengas|adi[oó]s|chao)\b/i.test(
                  txt
                )
              ) {
                scheduleGracefulAutoHangup(txt);
              }
            }
            return;
          }

          if (type === "agent_response_correction") {
            const cEvt = msg.agent_response_correction_event as { corrected_agent_response?: string } | undefined;
            const txt = (cEvt?.corrected_agent_response || "").trim();
            if (txt) setLiveAgentLine(txt);
            return;
          }

          if (type === "client_tool_call") {
            const tc = msg.client_tool_call as
              | {
                  tool_call_id?: string;
                  tool_name?: string;
                  parameters?: Record<string, unknown>;
                }
              | undefined;
            const callId = tc?.tool_call_id || "";
            const toolName = tc?.tool_name || "";
            const params = tc?.parameters || {};
            if (!callId) return;

            void (async () => {
              setCallPhase("tool_running");
              try {
                if (toolName === "finalizar_llamada_zensy") {
                  const bye = String(params.despedida_breve || "").trim();
                  if (ws.readyState === WebSocket.OPEN) {
                    ws.send(
                      JSON.stringify({
                        type: "client_tool_result",
                        tool_call_id: callId,
                        result: "Llamada finalizada automáticamente en la pantalla del usuario.",
                        is_error: false
                      })
                    );
                  }
                  scheduleGracefulAutoHangup(bye || "Llamada finalizada. ¡Hasta pronto!");
                  return;
                }

                if (toolName === "dividir_vaquita_sala") {
                  if (inSharedRoomRef.current && onTriggerRoomSplitRef.current) {
                    await onTriggerRoomSplitRef.current();
                    if (ws.readyState === WebSocket.OPEN) {
                      ws.send(
                        JSON.stringify({
                          type: "client_tool_result",
                          tool_call_id: callId,
                          result: "Vaquita en vivo creada y visible para todos los participantes conectados en la sala compartida (sin custodia ASFI).",
                          is_error: false
                        })
                      );
                    }
                  } else {
                    const ppl = Number(params.personas) || 6;
                    const res = await onExecuteCallTurnRef.current({
                      text: `Divídelo en vaquita entre ${ppl} personas`,
                      displayUserText: `Llamada: Dividir en vaquita (${ppl} personas)`
                    });
                    if (ws.readyState === WebSocket.OPEN) {
                      ws.send(
                        JSON.stringify({
                          type: "client_tool_result",
                          tool_call_id: callId,
                          result: res?.spokenBriefEs || res?.replyTextEs || "Vaquita calculada y visible en pantalla.",
                          is_error: false
                        })
                      );
                    }
                  }
                  return;
                }

                // Default primary tool: consultar_zensy_bolivia -> runs real Kotlin engine & renders cards live!
                const pedido = String(params.pedido_completo || params.query || "").trim();
                const verbatimVoice = pendingUserTranscriptRef.current.trim();
                pendingUserTranscriptRef.current = "";
                const displayLine = verbatimVoice || pedido || "Consulta por llamada en vivo";
                const res = await onExecuteCallTurnRef.current({
                  text: pedido || verbatimVoice || "Comparar lista de compras",
                  rawVoiceTranscript: verbatimVoice,
                  displayUserText: `Llamada en vivo: ${displayLine}`
                });
                const authoritativeResult = res
                  ? `${res.spokenBriefEs || res.replyTextEs} (Las tarjetas interactivas ya están visibles en la pantalla del usuario.)`
                  : "No pude obtener la cotización en este momento.";
                if (ws.readyState === WebSocket.OPEN) {
                  ws.send(
                    JSON.stringify({
                      type: "client_tool_result",
                      tool_call_id: callId,
                      result: authoritativeResult,
                      is_error: !res
                    })
                  );
                }
              } catch {
                if (ws.readyState === WebSocket.OPEN) {
                  ws.send(
                    JSON.stringify({
                      type: "client_tool_result",
                      tool_call_id: callId,
                      result: "Ocurrió un error temporal consultando los comercios; pide al usuario intentar de nuevo.",
                      is_error: true
                    })
                  );
                }
              } finally {
                if (openRef.current && !hangupScheduledRef.current) setCallPhase("listening");
              }
            })();
          }
        };

        ws.onerror = () => {
          if (!openRef.current || hangupScheduledRef.current) return;
          setCallPhase("error");
          setErrorDetail("Se interrumpió la conexión de audio en vivo. Pulsa Reconectar.");
        };

        ws.onclose = (closeEv) => {
          if (!openRef.current || hangupScheduledRef.current) return;
          if (closeEv.code === 1000 || closeEv.code === 1005) {
            scheduleGracefulAutoHangup("Llamada finalizada. ¡Hasta pronto!");
            return;
          }
          setCallPhase("error");
          setErrorDetail(`Llamada finalizada (código ${closeEv.code}). Pulsa Reconectar si deseas continuar.`);
        };
      } catch (err) {
        if (!openRef.current) return;
        setCallPhase("error");
        const name = err instanceof Error ? err.name : "";
        setErrorDetail(
          name === "NotAllowedError"
            ? "Permiso de micrófono bloqueado en tu navegador. Habilita el micrófono y pulsa Reconectar."
            : "No pudimos conectar el micrófono para la llamada en vivo."
        );
      }
    },
    [
      apiBaseUrl,
      city,
      sandboxBearerToken,
      scheduleGracefulAutoHangup,
      schedulePcm16Playback,
      stopPlaybackQueue,
      teardownCall
    ]
  );

  useEffect(() => {
    if (!open) {
      hangupScheduledRef.current = false;
      lastUserFarewellRef.current = false;
      teardownCall();
      setElapsedSec(0);
      setIsMuted(false);
      setMinimized(false);
      return;
    }
    const timer = window.setInterval(() => setElapsedSec((s) => s + 1), 1000);
    void connectDuplexSession(voicePreset);
    return () => {
      window.clearInterval(timer);
      teardownCall();
    };
  }, [open, voicePreset, connectDuplexSession, teardownCall]);

  if (!open) return null;

  const mins = String(Math.floor(elapsedSec / 60)).padStart(2, "0");
  const secs = String(elapsedSec % 60).padStart(2, "0");
  const cardFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.panel, border: `${colors.borderWidth} solid ${colors.border}` };
  const insetFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.subtleBg, border: `${colors.borderWidth} solid ${colors.border}` };
  const pillFallback: React.CSSProperties = isGlass
    ? {}
    : { backgroundColor: colors.solidMoneyBg, border: `${colors.borderWidth} solid ${colors.border}` };

  const statusText =
    callPhase === "connecting"
      ? "Conectando llamada..."
      : callPhase === "ending"
        ? "Finalizando llamada..."
        : callPhase === "speaking"
          ? "Zensy hablando (puedes interrumpir)"
          : callPhase === "tool_running"
            ? `Cotizando en vivo en ${city}...`
            : callPhase === "error"
              ? "Llamada desconectada"
              : callPhase === "preview"
                ? "Vista previa de llamada en vivo"
                : isMuted
                  ? "Micrófono silenciado"
                  : "Escuchándote en vivo · Habla libremente";

  const orbScale = callPhase === "speaking" ? 1.08 : 1 + Math.min(0.16, voiceEnergy * 0.18);

  return (
    <aside
      role="region"
      aria-label="Llamada telefónica en vivo con Asistente Zensy"
      data-testid="zensy-live-call-overlay"
      style={{
        position: "fixed",
        top: isMobile ? "66px" : "74px",
        right: isMobile ? "10px" : "20px",
        left: isMobile ? "10px" : "auto",
        zIndex: 65,
        width: isMobile ? "auto" : minimized ? "300px" : "380px",
        maxWidth: "calc(100vw - 20px)",
        pointerEvents: "auto"
      }}
    >
      <div
        className="ap-glass-card"
        style={{
          ...cardFallback,
          position: "relative",
          borderRadius: "24px",
          padding: minimized ? "12px 14px" : "16px",
          color: colors.text,
          boxShadow: "0 20px 44px -12px rgba(15, 23, 42, 0.34)",
          border: `1.5px solid ${colors.accent}`
        }}
      >
        <AppetiteGlassLayer variant="tinted" borderRadius="24px" />
        <div style={{ position: "relative", zIndex: 1, display: "flex", flexDirection: "column", gap: "11px" }}>
          {/* Top Bar */}
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "8px" }}>
            <div style={{ display: "flex", alignItems: "center", gap: "8px", minWidth: 0 }}>
              <div
                aria-hidden="true"
                style={{
                  width: "36px",
                  height: "36px",
                  borderRadius: "999px",
                  flexShrink: 0,
                  transform: `scale(${orbScale})`,
                  transition: "transform 110ms ease",
                  background:
                    callPhase === "speaking"
                      ? "radial-gradient(circle at 30% 30%, #34D399, #059669)"
                      : callPhase === "error"
                        ? "#991B1B"
                        : "radial-gradient(circle at 30% 30%, #FB7185, #B00048)",
                  display: "flex",
                  alignItems: "center",
                  justifyContent: "center"
                }}
              >
                <AppetiteIcon
                  name={callPhase === "speaking" ? "volume-2" : callPhase === "tool_running" ? "sparkles" : "phone"}
                  size={17}
                  color="#FFFFFF"
                />
              </div>
              <div style={{ display: "flex", flexDirection: "column", minWidth: 0 }}>
                <strong style={{ fontSize: "14px", color: colors.text, lineHeight: 1.2 }}>
                  Llamada Zensy · {mins}:{secs}
                </strong>
                <span style={{ fontSize: "12px", color: colors.muted, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                  {statusText}
                </span>
              </div>
            </div>
            <div style={{ display: "flex", alignItems: "center", gap: "6px" }}>
              <button
                type="button"
                aria-label={minimized ? "Expandir llamada" : "Minimizar llamada"}
                className="ap-glass-pill"
                onClick={() => setMinimized((m) => !m)}
                style={{
                  ...pillFallback,
                  minHeight: "32px",
                  padding: "4px 10px",
                  borderRadius: "999px",
                  color: colors.text,
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                {minimized ? "Abrir" : "Minimizar"}
              </button>
              <button
                type="button"
                data-testid="live-call-hangup-btn"
                aria-label="Colgar llamada"
                onClick={() => {
                  triggerAppetiteHaptic("impactLight");
                  teardownCall();
                  onClose();
                }}
                style={{
                  minHeight: "34px",
                  padding: "5px 12px",
                  borderRadius: "999px",
                  border: "none",
                  backgroundColor: "#B91C1C",
                  color: "#FFFFFF",
                  fontSize: "12px",
                  fontWeight: 700,
                  cursor: "pointer"
                }}
              >
                Colgar
              </button>
            </div>
          </div>

          {!minimized && (
            <>
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "6px", flexWrap: "wrap" }}>
                <span data-testid="live-call-provider-badge" style={{ fontSize: "11px", fontWeight: 700, color: colors.muted }}>
                  {providerLabel}
                </span>
                {inSharedRoom && <AppetiteBadge tone="success">Sala en vivo</AppetiteBadge>}
              </div>

              {/* Voice Selector Pills */}
              <div style={{ display: "flex", flexWrap: "wrap", gap: "6px" }}>
                {VOICE_PRESETS.map((v) => {
                  const active = voicePreset === v.id;
                  return (
                    <button
                      key={v.id}
                      type="button"
                      data-testid={`live-call-voice-${v.id}`}
                      aria-pressed={active}
                      className={active ? undefined : "ap-glass-pill"}
                      onClick={() => setVoicePreset(v.id)}
                      style={{
                        ...(active
                          ? { backgroundColor: colors.accent, color: colors.accentText, border: `1px solid ${colors.accent}` }
                          : { ...pillFallback, color: colors.text }),
                        minHeight: "32px",
                        padding: "4px 10px",
                        borderRadius: "999px",
                        fontSize: "12px",
                        fontWeight: 700,
                        cursor: "pointer"
                      }}
                    >
                      {v.label} · {v.desc}
                    </button>
                  );
                })}
              </div>

              {/* Real-Time Transcript Stream */}
              <div
                data-testid="live-call-subtitle"
                className="ap-glass-inset"
                style={{
                  ...insetFallback,
                  padding: "10px 12px",
                  borderRadius: "14px",
                  display: "flex",
                  flexDirection: "column",
                  gap: "6px",
                  fontSize: "13px",
                  lineHeight: 1.45,
                  color: colors.text
                }}
              >
                {liveUserLine && (
                  <span style={{ color: colors.muted, fontSize: "12px" }}>
                    <strong>Tú:</strong> {liveUserLine}
                  </span>
                )}
                <span>
                  <strong>Zensy:</strong> {liveAgentLine}
                </span>
              </div>

              {errorDetail && (
                <div style={{ fontSize: "12px", fontWeight: 700, color: "#B91C1C" }}>
                  {errorDetail}
                </div>
              )}

              {/* Bottom Controls: Mute / Reconnect */}
              <div style={{ display: "flex", gap: "8px", flexWrap: "wrap" }}>
                <button
                  type="button"
                  data-testid="live-call-mute-btn"
                  className="ap-glass-pill"
                  onClick={() => {
                    triggerAppetiteHaptic("selection");
                    setIsMuted((m) => !m);
                  }}
                  style={{
                    ...pillFallback,
                    flex: 1,
                    minHeight: "38px",
                    padding: "6px 12px",
                    borderRadius: "999px",
                    color: colors.text,
                    fontSize: "13px",
                    fontWeight: 700,
                    cursor: "pointer",
                    display: "inline-flex",
                    alignItems: "center",
                    justifyContent: "center",
                    gap: "6px"
                  }}
                >
                  <AppetiteIcon name={isMuted ? "mic-off" : "mic"} size={15} color={colors.accent} />
                  <span>{isMuted ? "Activar micrófono" : "Silenciar mic"}</span>
                </button>
                {callPhase === "error" && (
                  <button
                    type="button"
                    data-testid="live-call-reconnect-btn"
                    onClick={() => void connectDuplexSession(voicePreset)}
                    style={{
                      flex: 1,
                      minHeight: "38px",
                      padding: "6px 12px",
                      borderRadius: "999px",
                      border: "none",
                      backgroundColor: colors.accent,
                      color: colors.accentText,
                      fontSize: "13px",
                      fontWeight: 700,
                      cursor: "pointer"
                    }}
                  >
                    Reconectar
                  </button>
                )}
              </div>
            </>
          )}
        </div>
      </div>
    </aside>
  );
};
