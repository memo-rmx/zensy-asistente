import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { execFileSync } from "node:child_process";

const PROJ = path.resolve(import.meta.dirname, "..");
const VOICE_DIR = path.join(PROJ, "assets", "voice");
const BGM_DIR = path.join(PROJ, "assets", "bgm");
const TOOLS_DIR = path.join(PROJ, "tools");

fs.mkdirSync(VOICE_DIR, { recursive: true });
fs.mkdirSync(BGM_DIR, { recursive: true });

function loadDotEnvKey(keyName) {
  const fromProc = (process.env[keyName] || "").trim();
  if (fromProc) return fromProc;
  const envFile = path.join(os.homedir(), ".env");
  if (!fs.existsSync(envFile)) return "";
  const lines = fs.readFileSync(envFile, "utf8").split(/\r?\n/);
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#")) continue;
    const eq = line.indexOf("=");
    if (eq <= 0) continue;
    const k = line.slice(0, eq).trim();
    if (k === keyName) {
      let val = line.slice(eq + 1).trim();
      if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
        val = val.slice(1, -1);
      }
      return val.trim();
    }
  }
  return "";
}

const ELEVEN_KEY = loadDotEnvKey("ELEVENLABS_API_KEY");
if (!ELEVEN_KEY) {
  console.error("ERROR: ELEVENLABS_API_KEY missing in process env and ~/.env.");
  process.exit(2);
}

const VOICE_CANDIDATES = [
  { id: "xOIP6U1wFJZGZqtVhMKY", label: "Marcus (Zensy LatAm Executive)", model: "eleven_multilingual_v2" },
  { id: "NGYAv6uk8AhPMVNpqTUg", label: "Alma (Zensy LatAm Executive)", model: "eleven_multilingual_v2" },
  { id: "SAz9YHcvj6GT2YYXdXww", label: "River (ElevenLabs Multilingual)", model: "eleven_multilingual_v2" }
];

const VOICE_LINES = [
  {
    id: "vo-1",
    scene: "s1-split-hook",
    text: "Hoy el gasto diario en Bolivia se fragmenta entre apps con sobreprecio, zonas castigadas por distancia y pagos QR a ciegas. Zensy une todo en un asistente conectado a tu billetera."
  },
  {
    id: "vo-2",
    scene: "s2-supers-hipervale",
    text: "En despensa y farmacia, compara seis cadenas en vivo por precio real por litro, aplica descuentos bancarios y exprime vales Hipermaxi al noventa y nueve por ciento."
  },
  {
    id: "vo-3",
    scene: "s3-bebidas-zona",
    text: "En bebidas, licorerías y comida, detecta cuándo tu zona o la noche encarecen PedidosYa Market, y despacha desde la sucursal más cercana con Yango o directo sin comisión."
  },
  {
    id: "vo-4",
    scene: "s4-vision-voz-sala",
    text: "Por llamada de voz o con una foto, combina muebles para tu sala, cotiza repuestos y plomero con tarifa cerrada, o abre una sala compartida para votar y dividir gastos sin custodia."
  },
  {
    id: "vo-5",
    scene: "s5-antiquishing",
    text: "Antes de mover un centavo, el Escudo Anti-Quishing valida el NIT y titular bancario oficial, bloqueando al instante cualquier código QR impostor."
  },
  {
    id: "vo-6",
    scene: "s6-zensy-pay-siat",
    text: "Y con un toque, el usuario paga desde su saldo Zensy en bolivianos o dólares con firma criptográfica P doscientos cincuenta y seis y factura electrónica SIAT del trece por ciento."
  },
  {
    id: "vo-7",
    scene: "s7-end-card",
    text: "Zensy Asistente Bolivia. Todo el comercio cotidiano del país, protegido y pagado con Zensy."
  }
];

function probeDurationSec(filePath) {
  const raw = execFileSync(
    "ffprobe",
    ["-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", filePath],
    { encoding: "utf8" }
  ).trim();
  const n = Number(raw);
  if (!Number.isFinite(n) || n <= 0) {
    throw new Error(`Invalid duration from ffprobe for ${filePath}: ${raw}`);
  }
  return Number(n.toFixed(3));
}

let lockedVoice = null;

async function synthesizeElevenLabsLine(line) {
  const rawMp3 = path.join(VOICE_DIR, `${line.id}.raw.mp3`);
  const finalWav = path.join(VOICE_DIR, `${line.id}.wav`);
  const candidates = lockedVoice ? [lockedVoice] : VOICE_CANDIDATES;

  let usedVoice = null;
  let lastErr = "";
  for (const cand of candidates) {
    const resp = await fetch(`https://api.elevenlabs.io/v1/text-to-speech/${cand.id}`, {
      method: "POST",
      headers: {
        "xi-api-key": ELEVEN_KEY,
        Accept: "audio/mpeg",
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        text: line.text,
        model_id: cand.model,
        voice_settings: {
          stability: 0.58,
          similarity_boost: 0.78,
          style: 0.15,
          use_speaker_boost: true
        }
      })
    });
    if (resp.ok) {
      const buf = Buffer.from(await resp.arrayBuffer());
      if (buf.length < 1500) {
        lastErr = `Voice ${cand.label} returned tiny audio (${buf.length} bytes)`;
        continue;
      }
      fs.writeFileSync(rawMp3, buf);
      usedVoice = cand;
      lockedVoice = cand;
      break;
    } else {
      const errText = await resp.text().catch(() => "");
      lastErr = `HTTP ${resp.status} (${cand.label}): ${errText.slice(0, 160)}`;
    }
  }

  if (!usedVoice) {
    throw new Error(`ElevenLabs TTS failed for ${line.id}: ${lastErr}`);
  }

  execFileSync(
    "ffmpeg",
    [
      "-y",
      "-i",
      rawMp3,
      "-af",
      "highpass=f=75,loudnorm=I=-16:TP=-1.5:LRA=11",
      "-ar",
      "44100",
      "-ac",
      "2",
      "-c:a",
      "pcm_s16le",
      finalWav
    ],
    { stdio: "pipe" }
  );
  fs.unlinkSync(rawMp3);

  const durationSec = probeDurationSec(finalWav);
  console.log(`TTS OK: ${line.id} (${usedVoice.label} · ${usedVoice.model}) -> ${durationSec}s`);
  return { ...line, provider: "elevenlabs", voiceLabel: usedVoice.label, model: usedVoice.model, path: `assets/voice/${line.id}.wav`, durationSec };
}

async function downloadAndPrepareBgm(totalVideoSec) {
  const candidates = [
    {
      title: "Soft Corporate",
      creator: "MusicLFiles",
      license: "CC BY 4.0",
      sourceUrl: "https://commons.wikimedia.org/w/index.php?curid=123925096",
      downloadUrl: "https://upload.wikimedia.org/wikipedia/commons/5/5f/Soft_Corporate_by_MusicLFiles.ogg",
      ext: ".ogg",
      trimStartSec: 4.0
    },
    {
      title: "Inspiring Corporate",
      creator: "Soundrider/Dope",
      license: "CC BY 3.0",
      sourceUrl: "https://www.jamendo.com/track/1670484",
      downloadUrl: "https://prod-1.storage.jamendo.com/?trackid=1670484&format=mp32",
      ext: ".mp3",
      trimStartSec: 6.0
    }
  ];

  const finalBgm = path.join(BGM_DIR, "bgm-board.mp3");
  let chosen = null;

  for (const c of candidates) {
    try {
      const resp = await fetch(c.downloadUrl, {
        headers: { "User-Agent": "ZensyDirectorioVideoBuilder/1.0 (+https://zensy.app)" }
      });
      if (!resp.ok) {
        console.warn(`BGM download HTTP ${resp.status} for ${c.title}`);
        continue;
      }
      const buf = Buffer.from(await resp.arrayBuffer());
      if (buf.length < 30_000) {
        console.warn(`BGM too small (${buf.length} bytes) for ${c.title}`);
        continue;
      }
      const rawFile = path.join(BGM_DIR, `bgm-raw${c.ext}`);
      fs.writeFileSync(rawFile, buf);
      const targetDur = Number((totalVideoSec + 1.5).toFixed(2));
      execFileSync(
        "ffmpeg",
        [
          "-y",
          "-ss",
          String(c.trimStartSec),
          "-i",
          rawFile,
          "-t",
          String(targetDur),
          "-af",
          "loudnorm=I=-16:TP=-1.5:LRA=11",
          "-ar",
          "44100",
          "-ac",
          "2",
          "-b:a",
          "192k",
          finalBgm
        ],
        { stdio: "pipe" }
      );
      fs.unlinkSync(rawFile);
      const dur = probeDurationSec(finalBgm);
      chosen = { ...c, path: "assets/bgm/bgm-board.mp3", durationSec: dur };
      console.log(`BGM OK: ${c.title} by ${c.creator} (${c.license}) -> ${dur}s`);
      break;
    } catch (e) {
      console.warn(`BGM error for ${c.title}:`, e.message);
    }
  }

  if (!chosen) {
    throw new Error("All Openverse CC BY BGM downloads failed.");
  }

  const creditsMd = [
    "# Background Music Attribution",
    "",
    `- **Track:** ${chosen.title}`,
    `- **Creator:** ${chosen.creator}`,
    `- **License:** ${chosen.license}`,
    `- **Source:** ${chosen.sourceUrl}`,
    `- **Usage:** Trimmed and loudness-normalized (-16 LUFS) for Zensy Asistente Bolivia Board Video.`,
    ""
  ].join("\n");
  fs.writeFileSync(path.join(BGM_DIR, "CREDITS.md"), creditsMd, "utf8");
  return chosen;
}

async function main() {
  const voiceResults = [];
  for (const line of VOICE_LINES) {
    voiceResults.push(await synthesizeElevenLabsLine(line));
  }

  let cursor = 0;
  const scenes = voiceResults.map((v, idx) => {
    const isEnd = idx === voiceResults.length - 1;
    const voiceOffset = isEnd ? 0.35 : 0.25;
    const postHold = isEnd ? 2.45 : 0.75;
    const sceneDuration = Number((voiceOffset + v.durationSec + postHold).toFixed(2));
    const start = Number(cursor.toFixed(2));
    const voiceStart = Number((start + voiceOffset).toFixed(2));
    const voiceEnd = Number((voiceStart + v.durationSec).toFixed(2));
    cursor = Number((start + sceneDuration).toFixed(2));
    return {
      sceneId: v.scene,
      voiceId: v.id,
      voicePath: v.path,
      provider: v.provider,
      voiceLabel: v.voiceLabel,
      model: v.model,
      start,
      duration: sceneDuration,
      end: cursor,
      voiceStart,
      voiceDuration: v.durationSec,
      voiceEnd
    };
  });

  const totalDuration = Number(cursor.toFixed(2));
  const bgm = await downloadAndPrepareBgm(totalDuration);

  const timings = {
    fps: 30,
    width: 1920,
    height: 1080,
    totalDuration,
    totalFrames: Math.round(totalDuration * 30),
    bgm,
    scenes
  };
  fs.writeFileSync(path.join(TOOLS_DIR, "timings.json"), JSON.stringify(timings, null, 2), "utf8");
  console.log(`AUDIO_PIPELINE_DONE totalDuration=${totalDuration}s (${timings.totalFrames} frames)`);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
