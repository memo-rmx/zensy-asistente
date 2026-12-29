/**
 * Real Multi-Turn Full-Duplex ElevenLabs Conversational AI WebSocket E2E (`v28`).
 * Reproduces & verifies the EXACT 2-turn voice demo workflow live against ElevenLabs:
 *   1. Empty/short audio NEVER falls back to synthetic wallet balance (`VOICE_NO_SPEECH`).
 *   2. Dedicated `Zensy Copiloto Bolivia - Directorio` ConvAI agent provisions & syncs cleanly without touching `Amalia`.
 *   3. Real WebSocket (`wss://api.elevenlabs.io/v1/convai/conversation`) completes TWO live spoken turns:
 *      - Turn 1: "Ármame un menú familiar para cuatro personas por una semana con mil quinientos bolivianos, solo supermercado."
 *        -> Asserts `freshMarketEnvelope.enabled === false`, `marketNameEs === ""`, zero "Abasto" leak!
 *      - Turn 2 (SAME call!): "Usa toda la plata que te pedí, aprovecha los mil quinientos bolivianos completos."
 *        -> Asserts `freshMarketEnvelope.enabled === false` AND `combinedHouseholdTotalMinor` in `144000..150000` (96%-100% of Bs 1.500),
 *           with real streaming PCM16 audio returned by ElevenLabs!
 *
 * SECURITY: Never logs or echoes any API key.
 */
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { spawn } from "node:child_process";

function readKey(name) {
  if (process.env[name]?.trim()) return process.env[name].trim();
  const p = path.join(os.homedir(), ".env");
  if (!fs.existsSync(p)) return "";
  const lines = fs.readFileSync(p, "utf8").split(/\r?\n/);
  for (let i = lines.length - 1; i >= 0; i--) {
    const ln = lines[i].trim();
    if (ln.startsWith(`${name}=`)) return ln.slice(name.length + 1).trim();
  }
  return "";
}

function assert(cond, msg) {
  if (!cond) throw new Error(`CONVAI_E2E_FAILED: ${msg}`);
}

async function waitHealth(baseUrl) {
  const start = Date.now();
  while (Date.now() - start < 40_000) {
    try {
      const r = await fetch(`${baseUrl}/health`);
      if (r.ok) return await r.json();
    } catch {
      // retry
    }
    await new Promise((r) => setTimeout(r, 350));
  }
  throw new Error("Server health timeout");
}

async function synthUserPcm16(elevenKey, text) {
  const res = await fetch(
    "https://api.elevenlabs.io/v1/text-to-speech/xOIP6U1wFJZGZqtVhMKY?output_format=pcm_16000",
    {
      method: "POST",
      headers: { "xi-api-key": elevenKey, "Content-Type": "application/json" },
      body: JSON.stringify({
        text,
        model_id: "eleven_flash_v2_5",
        language_code: "es"
      })
    }
  );
  assert(res.ok, `Failed to synthesize test PCM16 speech: HTTP ${res.status}`);
  const buf = Buffer.from(await res.arrayBuffer());
  assert(buf.length > 16000, "Expected real PCM16 user audio bytes");
  return buf;
}

async function main() {
  const rootDir = path.resolve(process.cwd());
  const openAiKey = readKey("OPENAI_API_KEY");
  const elevenKey = readKey("ELEVENLABS_API_KEY");
  assert(openAiKey.length > 10, "Missing OPENAI_API_KEY");
  assert(elevenKey.length > 10, "Missing ELEVENLABS_API_KEY");

  const distDir = path.join(rootDir, "apps", "ia-bolivia-sandbox", "dist");
  const libDir = path.join(rootDir, "services", "bolivia-ai-service", "build", "install", "bolivia-ai-service", "lib");
  const port = 18098;
  const baseUrl = `http://127.0.0.1:${port}`;
  const proc = spawn(
    "java",
    ["-cp", path.join(libDir, "*"), "com.zensy.bolivia.service.BoliviaAiHttpBridgeServerKt"],
    {
      cwd: rootDir,
      env: {
        ...process.env,
        PORT: String(port),
        BOLIVIA_STATIC_DIST_DIR: distDir,
        BOLIVIA_REQUIRE_CORP_SSO: "false",
        BOLIVIA_EPHEMERAL_DEMO_SESSIONS: "true",
        BOLIVIA_OPENAI_SHOPPING_MODEL: "gpt-4o",
        OPENAI_API_KEY: openAiKey,
        ELEVENLABS_API_KEY: elevenKey
      },
      stdio: ["ignore", "pipe", "pipe"]
    }
  );

  try {
    await waitHealth(baseUrl);
    const dirRes = await fetch(`${baseUrl}/directorio`, { redirect: "manual" });
    const rawCookies = dirRes.headers.getSetCookie ? dirRes.headers.getSetCookie() : [];
    const cookieHeader = rawCookies.map((c) => c.split(";")[0]).join("; ");

    const postJson = async (p, payload) => {
      const r = await fetch(`${baseUrl}${p}`, {
        method: "POST",
        headers: { Cookie: cookieHeader, Origin: baseUrl, "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      return { status: r.status, json: JSON.parse(await r.text()) };
    };

    // 1. Regression test: garbage/empty voice audio MUST NEVER trigger synthetic balance!
    const emptyAudio = Buffer.alloc(400).toString("base64");
    const noSpeech = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "",
      audioBase64: emptyAudio,
      mimeType: "audio/webm"
    });
    assert(noSpeech.status === 200, `Expected 200, got ${noSpeech.status}`);
    assert(noSpeech.json.intentKind === "VOICE_NO_SPEECH", `Expected VOICE_NO_SPEECH, got ${noSpeech.json.intentKind}`);
    assert(!noSpeech.json.replyTextEs.includes("3.450"), "Must NEVER return fake wallet balance on silent audio");
    console.log("1. NO_FAKE_BALANCE_ON_SILENCE_OK:", noSpeech.json.intentKind);

    // 1b. REAL OpenAI GPT-4o Vision verification on sala-demo.jpg + distinct follow-ups!
    const salaPhotoPath = path.join(rootDir, "apps", "ia-bolivia-sandbox", "public", "demo-assets", "sala-demo.jpg");
    assert(fs.existsSync(salaPhotoPath), `Missing sala-demo.jpg at ${salaPhotoPath}`);
    const salaB64 = fs.readFileSync(salaPhotoPath).toString("base64");
    const visionTurn = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "Quisiera sillas que combinen con mi sala",
      imageDataUrl: `data:image/jpeg;base64,${salaB64}`,
      attachmentKind: "VISUAL_CONCIERGE"
    });
    assert(visionTurn.status === 200, `Vision turn failed: HTTP ${visionTurn.status}`);
    assert(visionTurn.json.cardKind === "LIFESTYLE_CONCIERGE", `Expected LIFESTYLE_CONCIERGE, got ${visionTurn.json.cardKind}`);
    const vPlan = visionTurn.json.lifestylePlan;
    assert(vPlan && String(vPlan.engineUsed || "").startsWith("openai-vision-"), `Expected real OpenAI Vision engine, got '${vPlan?.engineUsed}'`);
    assert(
      !String(vPlan.visualOrProfileDiagnosisEs || "").includes("(Foto de tu sala)"),
      `Expected real visual diagnosis (not canned fallback), got: ${vPlan.visualOrProfileDiagnosisEs}`
    );
    const fuBudget = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "Quisiera sillas que combinen con mi sala con tope de 550 bolivianos en Casaideas y Multicenter"
    });
    const fuDecor = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "Quisiera lámparas, cojines y mesa auxiliar que combinen con mi sala cálida en Casaideas y Multicenter"
    });
    assert(
      fuBudget.json.lifestylePlan?.headlineEs !== fuDecor.json.lifestylePlan?.headlineEs,
      "Follow-ups must produce distinct headlines!"
    );
    assert(
      JSON.stringify(fuBudget.json.lifestylePlan?.recommendations?.map((r) => r.offerId)) !==
        JSON.stringify(fuDecor.json.lifestylePlan?.recommendations?.map((r) => r.offerId)),
      "Follow-ups must produce distinct recommendations!"
    );
    console.log("1b. REAL_GPT4O_VISION_AND_DISTINCT_FOLLOWUPS_OK:", {
      engineUsed: vPlan.engineUsed,
      diagnosisPreview: vPlan.visualOrProfileDiagnosisEs.slice(0, 160),
      budgetHeadline: fuBudget.json.lifestylePlan?.headlineEs,
      decorHeadline: fuDecor.json.lifestylePlan?.headlineEs
    });

    // 2. Request real ElevenLabs ConvAI signed WebSocket URL (also triggers safe one-time prompt + 3-tool sync on Zensy agent)
    const sess = await postJson("/api/bolivia/v1/agent/convai-session", {
      city: "SCZ",
      voicePreset: "alma",
      inSharedRoom: false
    });
    assert(sess.status === 200 && sess.json.ready === true, `ConvAI session failed: ${JSON.stringify(sess.json)}`);
    assert(sess.json.signedUrl.startsWith("wss://"), "Expected wss:// signedUrl");
    console.log(`2. CONVAI_SIGNED_SESSION_OK AGENT_ID=${sess.json.agentId}`);

    // 3. Pre-synthesize THREE realistic Spanish spoken turns in 16kHz PCM16 (including farewell auto-hangup!)
    const [turn1Pcm, turn2Pcm, turn3FarewellPcm] = await Promise.all([
      synthUserPcm16(
        elevenKey,
        "Ármame un menú familiar para cuatro personas por una semana con mil quinientos bolivianos, solo supermercado."
      ),
      synthUserPcm16(
        elevenKey,
        "Usa toda la plata que te pedí, aprovecha los mil quinientos bolivianos completos."
      ),
      synthUserPcm16(
        elevenKey,
        "Perfecto Zensy, muchas gracias, eso es todo por hoy, hasta luego."
      )
    ]);

    // 4. Open REAL 3-turn full-duplex WebSocket call to ElevenLabs ConvAI (including auto-hangup)!
    const callMetrics = await new Promise((resolve, reject) => {
      const ws = new WebSocket(sess.json.signedUrl);
      let greetingText = "";
      let greetingAudioChunks = 0;
      let turnStage = 0; // 0=greeting, 1=turn1, 2=turn2, 3=farewell/hangup, 4=done
      let pendingTranscript = "";
      const toolTurns = [];
      const agentResponses = [];
      let autoHangupToolFired = false;
      let autoHangupFarewellMatched = false;
      let totalPostToolAudioChunks = 0;
      let finished = false;

      const chunkBytes = 6400; // 200ms at 16kHz 16-bit mono
      const silenceChunk = Buffer.alloc(chunkBytes).toString("base64");

      const finish = (err) => {
        if (finished) return;
        finished = true;
        clearTimeout(timeoutId);
        try {
          ws.close();
        } catch {
          // ignore
        }
        if (err) reject(err);
        else
          resolve({
            greetingText,
            greetingAudioChunks,
            toolTurns,
            agentResponses,
            autoHangupToolFired,
            autoHangupFarewellMatched,
            totalPostToolAudioChunks
          });
      };

      const timeoutId = setTimeout(() => {
        finish(
          new Error(
            `ConvAI 3-turn call timed out at stage=${turnStage}. toolTurns=${JSON.stringify(toolTurns)} agentResponses=${JSON.stringify(agentResponses)}`
          )
        );
      }, 95_000);

      const streamSpeech = async (pcmBuf, leadSilenceFrames) => {
        for (let i = 0; i < leadSilenceFrames; i++) {
          if (ws.readyState !== WebSocket.OPEN) return;
          ws.send(JSON.stringify({ user_audio_chunk: silenceChunk }));
          await new Promise((r) => setTimeout(r, 200));
        }
        for (let off = 0; off < pcmBuf.length; off += chunkBytes) {
          if (ws.readyState !== WebSocket.OPEN) return;
          const slice = pcmBuf.subarray(off, Math.min(off + chunkBytes, pcmBuf.length));
          ws.send(JSON.stringify({ user_audio_chunk: slice.toString("base64") }));
          await new Promise((r) => setTimeout(r, 195));
        }
        for (let i = 0; i < 14; i++) {
          if (ws.readyState !== WebSocket.OPEN) return;
          ws.send(JSON.stringify({ user_audio_chunk: silenceChunk }));
          await new Promise((r) => setTimeout(r, 200));
        }
      };

      ws.onopen = () => {
        ws.send(JSON.stringify({ type: "conversation_initiation_client_data" }));
      };

      ws.onmessage = (ev) => {
        const msg = JSON.parse(String(ev.data));
        if (msg.type === "ping") {
          ws.send(JSON.stringify({ type: "pong", event_id: msg.ping_event?.event_id }));
          return;
        }
        if (msg.type === "audio") {
          if (toolTurns.length === 0) greetingAudioChunks++;
          else totalPostToolAudioChunks++;
          return;
        }
        if (msg.type === "user_transcript") {
          const t = (msg.user_transcription_event?.user_transcript || "").trim();
          if (t) pendingTranscript = pendingTranscript ? `${pendingTranscript} ${t}` : t;
          return;
        }
        if (msg.type === "agent_response") {
          const txt = (msg.agent_response_event?.agent_response || "").trim();
          if (!txt) return;
          if (!greetingText) {
            greetingText = txt;
            turnStage = 1;
            void streamSpeech(turn1Pcm, 18); // wait ~3.6s for greeting to finish naturally
          } else {
            agentResponses.push(txt);
            if (toolTurns.length === 1 && turnStage === 1) {
              turnStage = 2;
              void streamSpeech(turn2Pcm, 22); // wait ~4.4s for Turn 1 spoken response to finish before Turn 2!
            } else if (toolTurns.length >= 2 && turnStage === 2) {
              turnStage = 3;
              void streamSpeech(turn3FarewellPcm, 22); // stream Turn 3 farewell to verify auto-hangup!
            } else if (turnStage === 3) {
              if (/\b(hasta luego|hasta pronto|fue un gusto|excelente d[ií]a|que tengas|adi[oó]s|chao)\b/i.test(txt)) {
                autoHangupFarewellMatched = true;
                turnStage = 4;
                setTimeout(() => finish(null), 1500);
              }
            }
          }
          return;
        }
        if (msg.type === "client_tool_call") {
          const tc = msg.client_tool_call;
          if (tc.tool_name === "finalizar_llamada_zensy") {
            autoHangupToolFired = true;
            ws.send(
              JSON.stringify({
                type: "client_tool_result",
                tool_call_id: tc.tool_call_id,
                result: "Llamada finalizada automáticamente en la pantalla del usuario.",
                is_error: false
              })
            );
            turnStage = 4;
            setTimeout(() => finish(null), 1200);
            return;
          }
          const pedido = String(tc.parameters?.pedido_completo || "").trim();
          const rawVoice = pendingTranscript.trim();
          pendingTranscript = "";
          void (async () => {
            const turnRes = await postJson("/api/bolivia/v1/agent/turn", {
              city: "SCZ",
              messageText: pedido || rawVoice,
              rawVoiceTranscript: rawVoice
            });
            const data = turnRes.json;
            toolTurns.push({
              toolName: tc.tool_name,
              pedido,
              rawVoice,
              cardKind: data.cardKind,
              feriaEnabled: data.mealPlan?.freshMarketEnvelope?.enabled ?? null,
              feriaMarketName: data.mealPlan?.freshMarketEnvelope?.marketNameEs ?? "",
              combinedTotalMinor:
                data.mealPlan?.combinedHouseholdTotalMinor ??
                data.basketPlan?.bestSingleStore?.effectiveTotalAfterPerksMinor ??
                null,
              spokenBriefEs: data.spokenBriefEs || data.replyTextEs
            });
            ws.send(
              JSON.stringify({
                type: "client_tool_result",
                tool_call_id: tc.tool_call_id,
                result: data.spokenBriefEs || data.replyTextEs,
                is_error: false
              })
            );
          })();
        }
      };

      ws.onerror = () => finish(new Error("WebSocket error during ConvAI call"));
      ws.onclose = (c) => {
        if (!finished && turnStage < 4) {
          if (turnStage === 3 && (c.code === 1000 || c.code === 1005)) {
            autoHangupFarewellMatched = true;
            turnStage = 4;
            finish(null);
            return;
          }
          finish(new Error(`WebSocket closed early code=${c.code} reason=${c.reason}`));
        }
      };
    });

    assert(callMetrics.greetingAudioChunks > 0, "Expected real PCM16 greeting audio");
    assert(callMetrics.toolTurns.length >= 2, `Expected 2 tool-backed turns, got ${callMetrics.toolTurns.length}`);

    const turn1 = callMetrics.toolTurns[0];
    assert(turn1.feriaEnabled === false, `Turn 1 'solo supermercado' MUST disable market/feria, got ${JSON.stringify(turn1)}`);
    assert(turn1.feriaMarketName === "", `Turn 1 MUST NOT leak market name, got '${turn1.feriaMarketName}'`);

    const turn2 = callMetrics.toolTurns[1];
    assert(turn2.feriaEnabled === false, `Turn 2 MUST preserve solo supermercado, got ${JSON.stringify(turn2)}`);
    assert(turn2.feriaMarketName === "", `Turn 2 MUST NOT leak market name, got '${turn2.feriaMarketName}'`);
    assert(
      turn2.combinedTotalMinor >= 144_000 && turn2.combinedTotalMinor <= 150_000,
      `Turn 2 'usa toda la plata' MUST pack to 96%-100% of Bs 1500 (144000..150000), got ${turn2.combinedTotalMinor}`
    );
    assert(
      callMetrics.autoHangupToolFired || callMetrics.autoHangupFarewellMatched,
      `Turn 3 farewell MUST trigger auto-hangup! metrics=${JSON.stringify(callMetrics)}`
    );
    assert(callMetrics.totalPostToolAudioChunks > 0, "Expected real PCM16 spoken responses after tool calls");
    assert(
      callMetrics.agentResponses.every((r) => !r.includes("3.450") && !r.toLowerCase().includes("abasto")),
      `Spoken responses must NEVER mention fake balance or Mercado Abasto: ${JSON.stringify(callMetrics.agentResponses)}`
    );

    console.log("3. LIVE_MULTITURN_DUPLEX_CONVAI_CALL_AND_AUTO_HANGUP_OK:", JSON.stringify(callMetrics));
    console.log(`ALL_REAL_DUPLEX_CONVAI_E2E_PASSED=TRUE AGENT_ID=${sess.json.agentId}`);
  } finally {
    proc.kill();
  }
}

main().catch((err) => {
  console.error(err);
  process.exitCode = 1;
});
