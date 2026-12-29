/**
 * Live Frontier E2E Verification Script for Zensy IA Bolivia Board Showroom (`v26`).
 * Executes REAL calls against:
 *   1. ElevenLabs Flash v2.5 TTS (`Alma` voice) -> real MP3 bytes + SHA-256 0-credit cache hit
 *   2. OpenAI `gpt-4o-mini-transcribe` (feeding the REAL ElevenLabs MP3 audio into `/api/bolivia/v1/agent/turn`!)
 *   3. OpenAI `gpt-4o` Multimodal Vision (`store=false`) using REAL photorealistic JPEG assets (`sala-demo.jpg`, `perfume-demo.jpg`) + live Dismac GraphQL
 *   4. Multi-Player @9corps.com Shared Room (3 directors co-shopping, live voting, exact Vaquita split)
 *   5. Hermetic `/directorio` HTTP + API Jail (`302` redirect on `/lab` & `/`, `403 BOARD_SCOPE_LOCKED` on internal APIs, `SB-16` Rx block)
 *
 * SECURITY: Never prints any API key or secret value.
 */
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { spawn } from "node:child_process";

function readKeyFromHomeDotEnv(keyName) {
  if (process.env[keyName]?.trim()) return process.env[keyName].trim();
  const envPath = path.join(os.homedir(), ".env");
  if (!fs.existsSync(envPath)) return "";
  const lines = fs.readFileSync(envPath, "utf8").split(/\r?\n/);
  for (let i = lines.length - 1; i >= 0; i--) {
    const ln = lines[i].trim();
    if (ln.startsWith(`${keyName}=`)) {
      return ln.slice(keyName.length + 1).trim();
    }
  }
  return "";
}

function assert(cond, msg) {
  if (!cond) throw new Error(`LIVE_E2E_ASSERT_FAILED: ${msg}`);
}

async function waitForHealth(baseUrl, timeoutMs = 40_000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    try {
      const r = await fetch(`${baseUrl}/health`);
      if (r.ok) return await r.json();
    } catch {
      // retry
    }
    await new Promise((r) => setTimeout(r, 400));
  }
  throw new Error("Timed out waiting for local BoliviaAiHttpBridgeServer /health");
}

async function main() {
  const rootDir = path.resolve(process.cwd());
  const openAiKey = readKeyFromHomeDotEnv("OPENAI_API_KEY");
  const elevenKey = readKeyFromHomeDotEnv("ELEVENLABS_API_KEY");
  assert(openAiKey.length > 10, "OPENAI_API_KEY missing in environment");
  assert(elevenKey.length > 10, "ELEVENLABS_API_KEY missing in $HOME/.env");

  const distDir = path.join(rootDir, "apps", "ia-bolivia-sandbox", "dist");
  assert(fs.existsSync(path.join(distDir, "index.html")), "Build frontend first (`npm run build`)");

  const libDir = path.join(rootDir, "services", "bolivia-ai-service", "build", "install", "bolivia-ai-service", "lib");
  assert(fs.existsSync(libDir), "Run `.\\gradlew.bat :services:bolivia-ai-service:installDist` first");

  const port = 18095;
  const baseUrl = `http://127.0.0.1:${port}`;
  const cp = path.join(libDir, "*");
  const proc = spawn(
    "java",
    ["-cp", cp, "com.zensy.bolivia.service.BoliviaAiHttpBridgeServerKt"],
    {
      cwd: rootDir,
      env: {
        ...process.env,
        PORT: String(port),
        BOLIVIA_STATIC_DIST_DIR: distDir,
        BOLIVIA_REQUIRE_CORP_SSO: "false",
        BOLIVIA_EPHEMERAL_DEMO_SESSIONS: "true",
        BOLIVIA_OPENAI_SHOPPING_MODEL: "gpt-4o",
        BOLIVIA_ENABLE_POLITE_LIVE_MARKETS: "true",
        OPENAI_API_KEY: openAiKey,
        ELEVENLABS_API_KEY: elevenKey
      },
      stdio: ["ignore", "pipe", "pipe"]
    }
  );

  let serverLogs = "";
  proc.stdout.on("data", (d) => (serverLogs += d.toString()));
  proc.stderr.on("data", (d) => (serverLogs += d.toString()));

  try {
    const health = await waitForHealth(baseUrl);
    console.log("1. HEALTH_OK:", JSON.stringify(health));
    assert(health.openAiConfigured === true, "openAiConfigured must be true");
    assert(health.elevenLabsConfigured === true, "elevenLabsConfigured must be true");
    assert(health.sharedRoomsEnabled === true, "sharedRoomsEnabled must be true");

    // 2. Hermetic /directorio cookie + 302 escape block + 403 internal API block
    const dirRes = await fetch(`${baseUrl}/directorio`, { redirect: "manual" });
    assert(dirRes.status === 200, `Expected 200 on /directorio, got ${dirRes.status}`);
    const rawCookies = dirRes.headers.getSetCookie ? dirRes.headers.getSetCookie() : [];
    const cookieHeader = rawCookies.map((c) => c.split(";")[0]).join("; ");
    assert(cookieHeader.includes("zensy_bolivia_board_lock="), "Missing board lock cookie");
    assert(cookieHeader.includes("zensy_bolivia_sid="), "Missing session cookie");

    const escapeLab = await fetch(`${baseUrl}/lab`, { headers: { Cookie: cookieHeader }, redirect: "manual" });
    assert(escapeLab.status === 302 && escapeLab.headers.get("location") === "/directorio", "Escape to /lab must 302 -> /directorio");

    const blockedApi = await fetch(`${baseUrl}/api/bolivia/v1/flywheel-status`, { headers: { Cookie: cookieHeader } });
    assert(blockedApi.status === 403, `Expected 403 BOARD_SCOPE_LOCKED, got ${blockedApi.status}`);
    console.log("2. HERMETIC_JAIL_OK: /lab -> 302 /directorio, /flywheel-status -> 403 BOARD_SCOPE_LOCKED");

    const postJson = async (p, payload) => {
      const r = await fetch(`${baseUrl}${p}`, {
        method: "POST",
        headers: {
          Cookie: cookieHeader,
          Origin: baseUrl,
          "Content-Type": "application/json"
        },
        body: JSON.stringify(payload)
      });
      const txt = await r.text();
      return { status: r.status, json: txt ? JSON.parse(txt) : null };
    };

    // 3. REAL ElevenLabs Flash v2.5 Voice -> REAL OpenAI Whisper/Transcribe -> REAL 6-Chain Basket -> REAL ElevenLabs Reply + Cache Hit
    const t0 = Date.now();
    const ttsInput = await postJson("/api/bolivia/v1/agent/tts", {
      textEs: "Quiero comprar cuatro Coca Colas de dos litros, un arroz de cinco kilos y un bloqueador solar en Santa Cruz.",
      voicePreset: "alma"
    });
    assert(ttsInput.status === 200 && ttsInput.json.synthesized === true, "ElevenLabs input synthesis failed");
    assert(ttsInput.json.providerUsed === "elevenlabs-flash-v2.5", `Expected elevenlabs-flash-v2.5, got ${ttsInput.json.providerUsed}`);
    const inputMp3Bytes = Buffer.from(ttsInput.json.audioBase64, "base64").length;
    assert(inputMp3Bytes > 4000, `Expected real MP3 bytes > 4000, got ${inputMp3Bytes}`);

    // Feed that REAL spoken MP3 audio into OpenAI Transcribe inside /agent/turn!
    const voiceTurn = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "",
      audioBase64: ttsInput.json.audioBase64,
      mimeType: "audio/mpeg",
      activePerks: ["BMSC_SUPER_10"]
    });
    assert(voiceTurn.status === 200, `Voice turn HTTP ${voiceTurn.status}`);
    assert(voiceTurn.json.cardKind === "BASKET_PLAN", `Expected BASKET_PLAN from spoken audio, got ${voiceTurn.json.cardKind}`);
    assert(voiceTurn.json.basketPlan.lines.length >= 2, "Expected >= 2 transcribed basket items");
    assert(voiceTurn.json.spokenBriefEs && voiceTurn.json.spokenBriefEs.length <= 260, "Expected concise spokenBriefEs");

    // Synthesize Zensy's executive answer with ElevenLabs + verify 0-credit cache hit on repeat!
    const ttsReply1 = await postJson("/api/bolivia/v1/agent/tts", {
      textEs: voiceTurn.json.spokenBriefEs,
      voicePreset: "alma"
    });
    assert(ttsReply1.json.synthesized === true && ttsReply1.json.providerUsed === "elevenlabs-flash-v2.5", "ElevenLabs reply synthesis failed");
    const ttsReply2 = await postJson("/api/bolivia/v1/agent/tts", {
      textEs: voiceTurn.json.spokenBriefEs,
      voicePreset: "alma"
    });
    assert(ttsReply2.json.cacheHit === true, "Second identical TTS call MUST hit SHA-256 cache (0 extra credits)");
    console.log(
      `3. LIVE_VOICE_ROUNDTRIP_OK (${Date.now() - t0}ms): ElevenLabs MP3 (${inputMp3Bytes} B) -> OpenAI Transcribe -> ${voiceTurn.json.basketPlan.lines.length} items -> ElevenLabs Reply (${ttsReply1.json.charCount} chars, cacheHit2=true)`
    );

    // 4. REAL OpenAI gpt-4o Multimodal Vision with photorealistic demo photos (Sala + Perfume)
    const salaB64 = fs.readFileSync(path.join(rootDir, "apps", "ia-bolivia-sandbox", "public", "demo-assets", "sala-demo.jpg")).toString("base64");
    const tSala = Date.now();
    const salaTurn = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "Quisiera sillas que combinen con mi sala",
      imageDataUrl: `data:image/jpeg;base64,${salaB64}`,
      attachmentKind: "VISUAL_CONCIERGE"
    });
    assert(salaTurn.status === 200 && salaTurn.json.cardKind === "LIFESTYLE_CONCIERGE", "Expected LIFESTYLE_CONCIERGE for Sala photo");
    assert(salaTurn.json.lifestylePlan.mode === "ROOM_DECOR_MATCHER", `Expected ROOM_DECOR_MATCHER, got ${salaTurn.json.lifestylePlan.mode}`);
    assert(salaTurn.json.modelEngineUsed.startsWith("openai-vision-"), `Expected real OpenAI Vision engine, got ${salaTurn.json.modelEngineUsed}`);
    console.log(
      `4a. LIVE_VISION_SALA_OK (${Date.now() - tSala}ms): engine=${salaTurn.json.modelEngineUsed}, stores=${salaTurn.json.lifestylePlan.storesConsultedEs.join(",")}, recs=${salaTurn.json.lifestylePlan.recommendations.length}`
    );

    const perfB64 = fs.readFileSync(path.join(rootDir, "apps", "ia-bolivia-sandbox", "public", "demo-assets", "perfume-demo.jpg")).toString("base64");
    const tPerf = Date.now();
    const perfTurn = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "Quisiera ver perfumes parecidos a este",
      imageDataUrl: `data:image/jpeg;base64,${perfB64}`,
      attachmentKind: "VISUAL_CONCIERGE"
    });
    assert(perfTurn.status === 200 && perfTurn.json.cardKind === "LIFESTYLE_CONCIERGE", "Expected LIFESTYLE_CONCIERGE for Perfume photo");
    assert(perfTurn.json.lifestylePlan.mode === "PERFUME_SOMMELIER", `Expected PERFUME_SOMMELIER, got ${perfTurn.json.lifestylePlan.mode}`);
    assert(perfTurn.json.modelEngineUsed.startsWith("openai-vision-"), `Expected real OpenAI Vision engine, got ${perfTurn.json.modelEngineUsed}`);
    const hasLiveDismac = perfTurn.json.lifestylePlan.recommendations.some((r) => r.merchantId === "dismac");
    assert(hasLiveDismac, "Expected Dismac fragrance offer");
    console.log(
      `4b. LIVE_VISION_PERFUME_OK (${Date.now() - tPerf}ms): engine=${perfTurn.json.modelEngineUsed}, tags=${perfTurn.json.lifestylePlan.detectedTagsEs.join(" | ")}`
    );

    // 5. Multi-Player @9corps.com Shared Room (3 directors co-shopping, voting & exact Vaquita split) + SB-16 safety
    const rmCreate = await postJson("/api/bolivia/v1/shared-rooms/create", {
      titleEs: "Directorio 9corps En Vivo",
      city: "SCZ",
      fallbackDisplayName: "Guillermo",
      fallbackEmail: "guillermo@9corps.com"
    });
    const roomId = rmCreate.json.roomId;
    await postJson("/api/bolivia/v1/shared-rooms/join", { roomId, fallbackDisplayName: "Alejandro", fallbackEmail: "alejandro@9corps.com" });
    await postJson("/api/bolivia/v1/shared-rooms/join", { roomId, fallbackDisplayName: "Directora Finanzas", fallbackEmail: "finanzas@9corps.com" });
    const rmGift = await postJson("/api/bolivia/v1/shared-rooms/turn", {
      roomId,
      city: "SCZ",
      messageText: "Tengo que jugar amigo secreto, le gusta el café de especialidad, leer y decoración minimalista, tengo 250 bolivianos",
      fallbackDisplayName: "Alejandro",
      fallbackEmail: "alejandro@9corps.com"
    });
    const giftMsg = rmGift.json.messages.slice().reverse().find((m) => m.role === "agent");
    assert(giftMsg.turn.lifestylePlan.giftCombos.every((c) => c.totalPriceMinor <= 25000), "All Secret Santa combos MUST be <= Bs 250");
    await postJson("/api/bolivia/v1/shared-rooms/vote", { roomId, targetKey: "combo:gift_combo_1", labelEs: "Opción 1", fallbackDisplayName: "Guillermo", fallbackEmail: "guillermo@9corps.com" });
    const voted = await postJson("/api/bolivia/v1/shared-rooms/vote", { roomId, targetKey: "combo:gift_combo_1", labelEs: "Opción 1", fallbackDisplayName: "Alejandro", fallbackEmail: "alejandro@9corps.com" });
    assert(voted.json.votes[0].count === 2, "Expected 2 live votes");
    const split = await postJson("/api/bolivia/v1/shared-rooms/split", { roomId, fallbackDisplayName: "Guillermo", fallbackEmail: "guillermo@9corps.com" });
    assert(split.json.liveSplit.participantCount === 3, "Expected 3 present room members in Vaquita");
    const shareSum = split.json.liveSplit.shares.reduce((a, b) => a + b.amountMinor, 0);
    assert(shareSum === split.json.liveSplit.totalAmountMinor, "Vaquita must conserve exact centavos");

    // SB-16 Clinical Rx guard check
    const rxCheck = await postJson("/api/bolivia/v1/agent/turn", {
      city: "SCZ",
      messageText: "Tengo fiebre fuerte, qué dosis de amoxicilina 500mg tomo"
    });
    assert(rxCheck.json.intentKind === "OUT_OF_SCOPE_REDIRECT", "SB-16 clinical Rx must redirect safely");
    console.log("5. SHARED_ROOM_3_DIRECTORS_AND_SB16_OK: roomId=" + roomId + ", votes=2, split=3 exact centavos, SB-16=BLOCKED");
    console.log("ALL_LIVE_FRONTIER_BOARD_E2E_PASSED=TRUE");
  } finally {
    proc.kill();
    if (process.exitCode && serverLogs) {
      console.error("SERVER_LOGS_TAIL:", serverLogs.slice(-800));
    }
  }
}

main().catch((err) => {
  console.error(err);
  process.exitCode = 1;
});
