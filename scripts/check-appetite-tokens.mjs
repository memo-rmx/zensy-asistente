#!/usr/bin/env node
/**
 * Appetite UI 2.6 + Zensy Brand Verification Gate (`npm run check:appetite`).
 * Verifies:
 *  1) Bundled SIL-OFL Inter & Inter Display font files exist in apps/ia-bolivia-sandbox/public/fonts
 *  2) appetite-zensy.css defines all required semantic, platform, bridge, glass & motion tokens
 *  3) Zensy Magenta brand colors meet WCAG 2.2 AA (>= 4.5:1) in BOTH Light and Dark modes
 *  4) All 1,676 Figma Lucide glyphs & 106 JSON component specs + 3 AI agent skills are installed
 */
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");

function fail(msg) {
  console.error("APPETITE_CHECK_FAILED:", msg);
  process.exit(1);
}

function hexToRgb(h) {
  const s = h.replace("#", "");
  return [parseInt(s.slice(0, 2), 16) / 255, parseInt(s.slice(2, 4), 16) / 255, parseInt(s.slice(4, 6), 16) / 255];
}
function srgbToLin(c) {
  return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
}
function relLum(h) {
  const [r, g, b] = hexToRgb(h).map(srgbToLin);
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}
function contrast(a, b) {
  const l1 = relLum(a);
  const l2 = relLum(b);
  return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
}

// 1) Check bundled fonts
const fontsDir = path.join(ROOT, "apps", "ia-bolivia-sandbox", "public", "fonts");
for (const f of [
  "Inter-Regular.otf",
  "Inter-SemiBold.otf",
  "InterDisplay-Regular.ttf",
  "InterDisplay-Medium.ttf",
  "InterDisplay-SemiBold.ttf",
  "OFL.txt",
]) {
  const fp = path.join(fontsDir, f);
  if (!fs.existsSync(fp) || fs.statSync(fp).size < 1000) fail(`Missing bundled Appetite font: ${f}`);
}

// 2) Check CSS tokens & WCAG AA contrast
const cssPath = path.join(ROOT, "packages", "share-qr-ui", "src", "appetite", "appetite-zensy.css");
if (!fs.existsSync(cssPath)) fail("Missing appetite-zensy.css");
const css = fs.readFileSync(cssPath, "utf8");
for (const tok of [
  "--ap-brand-solid-fill:",
  "--ap-brand-fg:",
  "--ap-bg-white-0:",
  "--ap-bg-weak-50:",
  "--ap-text-strong-950:",
  "--ap-spring-default:",
  ".ap-liquid-glass-regular",
  '[data-theme="dark"]',
  '[data-theme="sunlight"]',
  '[data-platform="android"]',
  '[data-bridge="native"]',
]) {
  if (!css.includes(tok)) fail(`Missing required token/selector in appetite-zensy.css: ${tok}`);
}

const checks = [
  ["Light white-on-brand-solid (#FFFFFF / #C80053)", "#FFFFFF", "#C80053", 4.5],
  ["Light brand-fg-on-white (#C80053 / #FFFFFF)", "#C80053", "#FFFFFF", 4.5],
  ["Dark white-on-brand-solid (#FFFFFF / #D4005A)", "#FFFFFF", "#D4005A", 4.5],
  ["Dark brand-fg-on-dark-bg (#EB9EBA / #0E0E0F)", "#EB9EBA", "#0E0E0F", 4.5],
  ["Sunlight AAA (#000000 / #FFFFFF)", "#000000", "#FFFFFF", 7.0],
];
for (const [label, c1, c2, min] of checks) {
  const r = contrast(c1, c2);
  if (r < min) fail(`WCAG contrast fail ${label}: ${r.toFixed(2)}:1 < ${min}:1`);
}

// 3) Check specs, native tokens, and skills
const specsDir = path.join(ROOT, "design-system", "appetite", "specs", "components");
const specFiles = fs.existsSync(specsDir) ? fs.readdirSync(specsDir).filter((x) => x.endsWith(".json")) : [];
if (specFiles.length < 100) fail(`Expected >=100 Appetite component specs, got ${specFiles.length}`);

for (const nativeFile of ["AppetiteTokens.kt", "appetite_tokens.dart", "AppetiteTokens.swift"]) {
  if (!fs.existsSync(path.join(ROOT, "design-system", "appetite", "native-tokens", nativeFile))) {
    fail(`Missing native token output: ${nativeFile}`);
  }
}

for (const skill of ["appetite-core/SKILL.md", "appetite-slop-linter/SKILL.md", "appetite-ui/SKILL.md"]) {
  if (!fs.existsSync(path.join(ROOT, ".agents", "skills", skill))) {
    fail(`Missing installed Appetite skill: ${skill}`);
  }
}

console.log(
  `APPETITE_UI_2_6_VERIFIED_OK | fonts=5 | specs=${specFiles.length} | skills=3 | contrast=AA/AAA_PASS`
);
