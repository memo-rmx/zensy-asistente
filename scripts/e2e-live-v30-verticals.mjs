/**
 * Live Real-API E2E Verification for v30 Verticals:
 *   - A3: Real GPT-4o Vision on `apps/ia-bolivia-sandbox/public/demo-assets/hogar-fuga-demo.jpg`
 *         (under-sink white PVC P-trap leak -> Multicenter/Ferrotodo/elgenioX parts + egXTurbo + egXservicios)
 *   - C1: Direct WhatsApp 0% Commission + Moto Propia / Yango vs App (+22% markup) + Anti-Quishing QR
 *   - C2: Office Pension Group Order (6 -> 7 colleagues multi-turn, free delivery >=5, 1 single QR)
 * SECURITY: Never logs or prints any API key.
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
  if (!cond) throw new Error(`V30_LIVE_E2E_FAILED: ${msg}`);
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

async function main() {
  const rootDir = path.resolve(process.cwd());
  const openAiKey = readKey("OPENAI_API_KEY");
  assert(openAiKey.length > 10, "Missing OPENAI_API_KEY");

  const distDir = path.join(rootDir, "apps", "ia-bolivia-sandbox", "dist");
  const libDir = path.join(rootDir, "services", "bolivia-ai-service", "build", "install", "bolivia-ai-service", "lib");
  const port = 18099;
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
        OPENAI_API_KEY: openAiKey
      },
      stdio: ["ignore", "pipe", "pipe"]
    }
  );

  try {
    await waitHealth(baseUrl);
    const dirRes = await fetch(`${baseUrl}/directorio`, { redirect: "manual" });
    const rawCookies = dirRes.headers.getSetCookie ? dirRes.headers.getSetCookie() : [];
    const cookieHeader = rawCookies.map((c) => c.split(";")[0]).join("; ");

    const postTurn = async (payload) => {
      const r = await fetch(`${baseUrl}/api/bolivia/v1/agent/turn`, {
        method: "POST",
        headers: { Cookie: cookieHeader, Origin: baseUrl, "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      return { status: r.status, json: JSON.parse(await r.text()) };
    };

    // 1. A3 Real GPT-4o Vision on hogar-fuga-demo.jpg
    const leakPath = path.join(rootDir, "apps", "ia-bolivia-sandbox", "public", "demo-assets", "hogar-fuga-demo.jpg");
    assert(fs.existsSync(leakPath), `Missing ${leakPath}`);
    const leakB64 = fs.readFileSync(leakPath).toString("base64");
    const a3 = await postTurn({
      city: "SCZ",
      messageText: "Se está goteando el sifón debajo de mi lavaplatos, diagnostica la foto y cotízame el repuesto con técnico egXservicios",
      imageDataUrl: `data:image/jpeg;base64,${leakB64}`,
      attachmentKind: "HOME_REPAIR"
    });
    assert(a3.status === 200, `A3 HTTP ${a3.status}`);
    assert(a3.json.cardKind === "HOME_REPAIR_DIAGNOSIS", `Expected HOME_REPAIR_DIAGNOSIS, got ${a3.json.cardKind}`);
    const hp = a3.json.homeRepairPlan;
    assert(hp && String(hp.engineUsed || "").startsWith("openai-vision-"), `Expected live GPT-4o Vision, got '${hp?.engineUsed}'`);
    assert(hp.category === "PLOMERIA", `Expected PLOMERIA, got ${hp.category}`);
    console.log("A3_LIVE_GPT4O_VISION_OK:", {
      engineUsed: hp.engineUsed,
      category: hp.category,
      completeTotalMinor: hp.completeSolutionTotalMinor,
      diagnosisPreview: hp.visualDiagnosisEs.slice(0, 180)
    });

    // 2. C1 Direct WhatsApp 0% Commission + Moto Yango vs App
    const c1 = await postTurn({
      city: "SCZ",
      messageText: "Quiero pedir un combo familiar de pollo a la brasa para 4 por WhatsApp directo sin comisión de app y compararlo con PedidosYa y moto Yango Delivery"
    });
    assert(c1.status === 200 && c1.json.cardKind === "DIRECT_MERCHANT_ORDER", `C1 failed: ${c1.json.cardKind}`);
    assert(c1.json.directMerchantOrder.netSavingVsAppMinor > 2_000, "Expected meaningful saving vs app");
    console.log("C1_DIRECT_WHATSAPP_ARBITRAGE_OK:", {
      merchant: c1.json.directMerchantOrder.merchantDisplayName,
      netSavingVsAppMinor: c1.json.directMerchantOrder.netSavingVsAppMinor,
      winner: c1.json.directMerchantOrder.recommendedChannelId
    });

    // 3. C2 Office Pension Group Order + Multi-turn addition
    const c2a = await postTurn({
      city: "SCZ",
      messageText: "Armemos el pedido de almuerzo de pensión para la oficina, somos 6 compañeros con 1 solo pedido y 1 solo QR"
    });
    assert(c2a.status === 200 && c2a.json.cardKind === "OFFICE_PENSION_ORDER", `C2a failed: ${c2a.json.cardKind}`);
    assert(c2a.json.officePensionOrder.diners.length === 6 && c2a.json.officePensionOrder.freeDeliveryUnlocked === true, "Expected 6 diners & free delivery");

    const c2b = await postTurn({
      city: "SCZ",
      messageText: "Súmame 1 almuerzo dieta pechuga grillé con sopa de maní para Carlos"
    });
    assert(c2b.status === 200 && c2b.json.cardKind === "OFFICE_PENSION_ORDER", `C2b failed: ${c2b.json.cardKind}`);
    assert(c2b.json.officePensionOrder.diners.length === 7, `Expected 7 diners, got ${c2b.json.officePensionOrder.diners.length}`);
    assert(c2b.json.officePensionOrder.diners.some((d) => d.dinerNameEs === "Carlos"), "Expected diner Carlos added");
    console.log("C2_OFFICE_PENSION_SINGLE_QR_OK:", {
      pension: c2b.json.officePensionOrder.pensionDisplayName,
      dinersCount: c2b.json.officePensionOrder.diners.length,
      totalOrderMinor: c2b.json.officePensionOrder.totalOrderMinor
    });

    console.log("ALL_V30_LIVE_E2E_PASSED=TRUE");
  } finally {
    proc.kill();
  }
}

main().catch((err) => {
  console.error(err);
  process.exitCode = 1;
});
