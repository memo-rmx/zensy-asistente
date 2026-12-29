import fs from "node:fs";
import path from "node:path";
import { spawn } from "node:child_process";
import { createRequire } from "node:module";

const PROJ = path.resolve(import.meta.dirname, "..");
const REPO = path.resolve(PROJ, "..");
const SCREENS_DIR = path.join(PROJ, "assets", "screens");
fs.mkdirSync(SCREENS_DIR, { recursive: true });

const require = createRequire(path.join(REPO, "package.json"));
const { chromium } = require("@playwright/test");

const PORT = 18091;
const BASE_URL = `http://127.0.0.1:${PORT}`;
const DIST_DIR = path.join(REPO, "apps", "ia-bolivia-sandbox", "dist");
const LIB_GLOB = path.join(REPO, "services", "bolivia-ai-service", "build", "install", "bolivia-ai-service", "lib", "*");

async function waitForHealth(url, timeoutMs = 25000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    try {
      const r = await fetch(`${url}/health`);
      if (r.ok) return true;
    } catch {
      // still booting
    }
    await new Promise((r) => setTimeout(r, 400));
  }
  throw new Error(`Backend failed to start on ${url} within ${timeoutMs}ms`);
}

async function main() {
  const javaProc = spawn(
    "java",
    [
      "-Xmx512m",
      "-cp",
      LIB_GLOB,
      "com.zensy.bolivia.service.BoliviaAiHttpBridgeServerKt"
    ],
    {
      cwd: REPO,
      env: {
        ...process.env,
        PORT: String(PORT),
        BOLIVIA_BIND_HOST: "127.0.0.1",
        BOLIVIA_STATIC_DIST_DIR: DIST_DIR,
        BOLIVIA_REQUIRE_CORP_SSO: "false",
        BOLIVIA_EPHEMERAL_DEMO_SESSIONS: "false"
      },
      stdio: ["ignore", "pipe", "pipe"]
    }
  );

  javaProc.stderr.on("data", (d) => {
    const s = String(d);
    if (s.includes("Exception") || s.includes("Error")) process.stderr.write(`[jvm] ${s}`);
  });

  let browser;
  try {
    await waitForHealth(BASE_URL);
    console.log(`Live local backend ready on ${BASE_URL}`);

    browser = await chromium.launch({ headless: true });
    const context = await browser.newContext({
      viewport: { width: 1280, height: 860 },
      deviceScaleFactor: 2,
      locale: "es-BO"
    });
    const page = await context.newPage();

    // 1) Open /directorio, connect Zensy SSO Wallet (Bs 4.850,00 · USD 320,00) & open Board Playbook (11)
    await page.goto(`${BASE_URL}/directorio`, { waitUntil: "networkidle" });
    await page.getByTestId("agent-zensy-wallet-pill").waitFor({ state: "visible", timeout: 15000 });
    await page.getByTestId("agent-zensy-wallet-pill").click();
    await page.getByTestId("zensy-sso-connect-btn").click();
    await page.getByTestId("zensy-wallet-balances-card").waitFor({ state: "visible", timeout: 15000 });
    await page.getByTestId("zensy-checkout-close-btn").click();
    await page.waitForTimeout(350);

    // Screenshot 1: /directorio Home with live Zensy Wallet Balance & Playbook Drawer
    await page.getByTestId("board-wow-playbook-btn").click();
    await page.getByTestId("board-wow-drawer").waitFor({ state: "visible" });
    await page.waitForTimeout(250);
    await page.screenshot({
      path: path.join(SCREENS_DIR, "screen-01-directorio-home.png"),
      clip: { x: 180, y: 0, width: 920, height: 680 }
    });
    console.log("Captured screen-01-directorio-home.png");

    // 2) Screenshot 2: Acto 5 — Churrasco 12 personas (6 cadenas + BMSC + Lista Definitiva)
    await page.getByTestId("board-wow-act-5-basket-hipervale").click();
    await page.getByTestId("agent-inline-basket-card").waitFor({ state: "visible", timeout: 20000 });
    await page.waitForTimeout(350);
    const basketCard = page.getByTestId("agent-inline-basket-card").last();
    await basketCard.scrollIntoViewIfNeeded();
    const basketBox = await basketCard.boundingBox();
    await page.screenshot({
      path: path.join(SCREENS_DIR, "screen-02-basket-6cadenas.png"),
      clip: basketBox
        ? {
            x: Math.max(0, basketBox.x - 12),
            y: Math.max(0, basketBox.y - 12),
            width: Math.min(1280, basketBox.width + 24),
            height: Math.min(720, basketBox.height + 24)
          }
        : { x: 220, y: 80, width: 840, height: 680 }
    });
    console.log("Captured screen-02-basket-6cadenas.png");

    // 3) Screenshot 3: Acto 11 — NEW v33 Bebidas & Licorerías por Zona (Urubó selected!)
    await page.getByTestId("agent-new-chat-btn").click();
    await page.getByTestId("board-wow-playbook-btn").click();
    await page.getByTestId("board-wow-act-11-beverage-zone").click();
    await page.getByTestId("agent-inline-beverage-delivery-card").waitFor({ state: "visible", timeout: 20000 });
    await page.getByTestId("beverage-zone-URUBO_COLINAS").click();
    await page.waitForTimeout(350);
    const bevCard = page.getByTestId("agent-inline-beverage-delivery-card").last();
    await bevCard.scrollIntoViewIfNeeded();
    const bevBox = await bevCard.boundingBox();
    await page.screenshot({
      path: path.join(SCREENS_DIR, "screen-03-bebidas-urubo.png"),
      clip: bevBox
        ? {
            x: Math.max(0, bevBox.x - 12),
            y: Math.max(0, bevBox.y - 12),
            width: Math.min(1280, bevBox.width + 24),
            height: Math.min(700, bevBox.height + 24)
          }
        : { x: 220, y: 80, width: 840, height: 680 }
    });
    console.log("Captured screen-03-bebidas-urubo.png");

    // 4) Screenshot 5: Escudo Anti-Quishing Blocked Panel right on the beverage card!
    await page.getByTestId("beverage-simulate-impostor-qr-btn").click();
    await page.getByTestId("beverage-qr-blocked-panel").waitFor({ state: "visible" });
    await page.waitForTimeout(250);
    const blockedPanel = page.getByTestId("beverage-qr-blocked-panel");
    await blockedPanel.scrollIntoViewIfNeeded();
    const blkBox = await blockedPanel.boundingBox();
    await page.screenshot({
      path: path.join(SCREENS_DIR, "screen-05-antiquishing-blocked.png"),
      clip: blkBox
        ? {
            x: Math.max(0, blkBox.x - 18),
            y: Math.max(0, blkBox.y - 86),
            width: Math.min(1280, blkBox.width + 36),
            height: Math.min(480, blkBox.height + 160)
          }
        : { x: 220, y: 180, width: 840, height: 420 }
    });
    console.log("Captured screen-05-antiquishing-blocked.png");

    // 5) Screenshot 6: Real Zensy Pay Checkout Sheet -> Sign P-256 -> LIQUIDADO + SIAT 13%!
    await page.getByTestId("beverage-pay-with-zensy-btn").click();
    await page.getByTestId("zensy-pay-checkout-sheet").waitFor({ state: "visible", timeout: 15000 });
    await page.getByTestId("zensy-checkout-confirm-pay-btn").waitFor({ state: "visible", timeout: 15000 });
    await page.getByTestId("zensy-checkout-confirm-pay-btn").click();
    await page.getByTestId("zensy-checkout-settled-receipt").waitFor({ state: "visible", timeout: 15000 });
    await page.waitForTimeout(350);
    const receiptSheet = page.getByTestId("zensy-pay-checkout-sheet");
    const recBox = await receiptSheet.boundingBox();
    await page.screenshot({
      path: path.join(SCREENS_DIR, "screen-06-zensy-checkout-settled.png"),
      clip: recBox
        ? {
            x: Math.max(0, recBox.x + 250),
            y: Math.max(0, recBox.y + 30),
            width: Math.min(780, recBox.width),
            height: Math.min(760, recBox.height - 60)
          }
        : { x: 260, y: 40, width: 760, height: 760 }
    });
    console.log("Captured screen-06-zensy-checkout-settled.png");
    await page.getByTestId("zensy-checkout-close-btn").click();

    // 6) Screenshot 4: Acto 8 — Foto-Diagnóstico Hogar (elgenioX + egXservicios)
    await page.getByTestId("agent-new-chat-btn").click();
    await page.getByTestId("board-wow-playbook-btn").click();
    await page.getByTestId("board-wow-act-8-egx-hogar").click();
    await page.getByTestId("agent-inline-home-repair-card").waitFor({ state: "visible", timeout: 20000 });
    await page.waitForTimeout(350);
    const repairCard = page.getByTestId("agent-inline-home-repair-card").last();
    await repairCard.scrollIntoViewIfNeeded();
    const repBox = await repairCard.boundingBox();
    await page.screenshot({
      path: path.join(SCREENS_DIR, "screen-04-egx-hogar.png"),
      clip: repBox
        ? {
            x: Math.max(0, repBox.x - 12),
            y: Math.max(0, repBox.y - 12),
            width: Math.min(1280, repBox.width + 24),
            height: Math.min(680, repBox.height + 24)
          }
        : { x: 220, y: 80, width: 840, height: 660 }
    });
    console.log("Captured screen-04-egx-hogar.png");

    console.log("ALL_REAL_SCREENS_CAPTURED_OK");
  } finally {
    if (browser) await browser.close().catch(() => {});
    javaProc.kill("SIGTERM");
  }
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
