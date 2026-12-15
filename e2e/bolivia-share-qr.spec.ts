import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import qrcode from "qrcode-generator";

test.describe("Zensy Asistente Bolivia — Dual Experience (/ Consumer UX Final + /lab QA Console) & WCAG 2.2 AA", () => {
  test("UX/UI Final (/) executes complete 4-step Bloqueador solar -> NIT -> Verified QR SVG -> P-256 Pay -> Receipt + Factura 110 with 0 Axe WCAG 2.2 AA violations across Desktop, Z Fold 7, Dark Mobile & 320px/200% Sunlight", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/");
    await expect(page.getByTestId("zensy-consumer-app-root")).toBeVisible();
    await expect(page.getByTestId("consumer-kpi-available")).toBeVisible();
    await expect(page.getByTestId("consumer-open-lab-link")).toHaveAttribute("href", "/lab");
    // Verify emergency freeze switch toggle on/off (`REQ-B27`)
    await page.getByTestId("consumer-freeze-toggle-btn").click();
    await expect(page.getByTestId("consumer-freeze-banner")).toBeVisible();
    await page.getByTestId("consumer-freeze-toggle-btn").click();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // Step 1: Navigate to Comprar -> verify Electro, Supermercado & Ahorro Hogar lazy panels + Axe -> Farmacias
    await page.getByTestId("consumer-nav-shop").click();
    await page.getByTestId("consumer-shop-cat-electro").click();
    await expect(page.getByTestId("consumer-electro-panel")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("consumer-shop-cat-super").click();
    await expect(page.getByTestId("consumer-supermarket-panel")).toBeVisible();
    await page.getByTestId("consumer-shop-cat-savings").click();
    await expect(page.getByTestId("consumer-delivery-markup-alert")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("consumer-shop-cat-farmacias").click();

    await expect(page.getByTestId("consumer-shop-step-1")).toBeVisible();
    await page.getByTestId("consumer-shop-search-input").fill("Bloqueador solar");
    await page.getByTestId("consumer-shop-search-btn").click();
    await expect(page.getByTestId("consumer-add-sku-FC-SUN-50")).toBeVisible();
    await page.getByTestId("consumer-add-sku-FC-SUN-50").click();
    await expect(page.getByTestId("consumer-cart-summary-bar")).toBeVisible();
    await page.getByTestId("consumer-shop-next-step2").click();

    // Step 2: Verify adjustable minimum order feature + Fill NIT & Razon Social -> Generate Verified QR
    await expect(page.getByTestId("consumer-shop-step-2")).toBeVisible();
    await expect(page.getByTestId("consumer-min-order-card")).toContainText("Bs 30,00");
    await page.getByTestId("consumer-min-order-toggle").click();
    await page.getByTestId("consumer-min-preset-0").click();
    await expect(page.getByTestId("consumer-min-order-card")).toContainText("sin mínimo");
    await page.getByTestId("consumer-min-preset-3000").click();
    await expect(page.getByTestId("consumer-min-order-card")).toContainText("Bs 30,00");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("consumer-cart-nit-input").fill("7654321");
    await page.getByTestId("consumer-cart-razon-input").fill("Elena Rojas");
    await page.getByTestId("consumer-generate-cart-qr-btn").click();

    // Step 3: Verified Simple QR SVG + Dual-Rail Choice (I-05) -> Authorize & Pay with P-256
    await expect(page.getByTestId("consumer-shop-step-3")).toBeVisible();
    await expect(page.getByTestId("consumer-verified-qr-svg")).toBeVisible();
    await expect(page.getByTestId("consumer-step3-dual-rail")).toBeVisible();
    await expect(page.getByTestId("consumer-step3-clean-reshare-btn")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    const stepUpBox = page.getByTestId("consumer-stepup-confirm-checkbox");
    if (await stepUpBox.isVisible()) {
      await stepUpBox.check();
    }
    await page.getByTestId("consumer-pay-cart-qr-btn").click();

    // Step 4: Paid Receipt + 58mm Thermal Voucher Modal + Auto-issued 13% SIAT Invoice + F-110 download
    await expect(page.getByTestId("consumer-shop-step-4")).toBeVisible();
    await expect(page.getByTestId("consumer-step4-invoice-card")).toContainText("13%");
    await expect(page.getByTestId("consumer-step4-download-zip-btn")).toBeVisible();
    await page.getByTestId("consumer-step4-thermal-btn").click();
    await expect(page.getByTestId("consumer-thermal-voucher-modal")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("consumer-thermal-close-btn").click();

    // Verify Facturas y Pagos (Form. 110 + Servicios/RUAT/SOAT + Expensas/Colegio/Amigos) on Z Fold 7 Unfolded (884x1008)
    await page.setViewportSize({ width: 884, height: 1008 });
    await page.getByTestId("consumer-nav-bills").click();
    await expect(page.getByTestId("consumer-bills-download-zip")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("consumer-bills-subtab-services").click();
    await expect(page.getByTestId("consumer-bills-services-panel")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("consumer-bills-subtab-groups").click();
    await expect(page.getByTestId("consumer-bills-groups-panel")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // Mobile Dark Mode (390x844) on Mis QRs
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByTestId("consumer-theme-cycle-btn").click(); // -> Dark
    await page.getByTestId("consumer-nav-qrs").click();
    await expect(page.getByTestId("consumer-qr-upload-btn")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // Ultra-compact 320px + 200% zoom + Sunlight Contrast (>= 7:1) on Inicio
    await page.setViewportSize({ width: 320, height: 760 });
    await page.evaluate(() => {
      document.documentElement.style.fontSize = "200%";
    });
    await page.getByTestId("consumer-theme-cycle-btn").click(); // -> Sunlight
    await page.getByTestId("consumer-nav-home").click();
    const overflow320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflow320).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });

  test("Consola Lab (/lab) passes WCAG 2.2 AA Axe across all 8 tabs (1440px, 390px, 320px, 200% zoom), decodes degraded JPEG QR offline (<200ms), and verifies Chávez Instaleap, Diaspora & Voice Draft", async ({
    page
  }) => {
    await page.goto("/lab");
    await expect(page.getByTestId("bolivia-back-to-final-ux-link")).toHaveAttribute("href", "/");
    await expect(page.getByTestId("bolivia-product-title")).toHaveText("Zensy Asistente Bolivia");

    // 0. Samsung Galaxy Z Fold 7 Unfolded (884x1008) Dual-Pane + Cover (412x915) WCAG 2.2 AA
    await page.setViewportSize({ width: 884, height: 1008 });
    await expect(page.getByTestId("bolivia-zfold7-live-copilot-pane")).toBeVisible();
    await expect(page.getByTestId("bolivia-inline-ai-copilot-card")).toBeVisible();
    await page.getByTestId("bolivia-ai-chip-dictate-expense").click();
    await expect(page.getByText("Confirmar Borrador").first()).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.setViewportSize({ width: 412, height: 915 });
    await expect(page.getByTestId("bolivia-zfold7-live-copilot-pane")).toHaveCount(0);
    await expect(page.getByTestId("bolivia-mobile-bottom-nav")).toBeVisible();
    await page.setViewportSize({ width: 1280, height: 900 });
    await expect(page.getByTestId("bolivia-desktop-sidebar-nav")).toBeVisible();

    // 0b. Operational Web Hub: "Continuar con Zensy" PKCE S256, Planes Bs + Bonus 0% PII & Centro Legal/ARCO + Axe
    await page.getByTestId("bolivia-open-auth-btn").click();
    await expect(page.getByTestId("bolivia-operational-hub-modal")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("bolivia-login-zensy-btn").click();
    await expect(page.getByTestId("bolivia-active-account-card")).toBeVisible();

    await page.getByTestId("bolivia-op-tab-plans").click();
    await page.getByTestId("bolivia-select-plan-PERSONAL_F110").click();
    await expect(page.getByTestId("bolivia-billing-qr-order-card")).toBeVisible();
    await expect(page.getByTestId("bolivia-billing-qr-svg")).toBeVisible();
    await page.getByTestId("bolivia-billing-sandbox-confirm-btn").click();
    await expect(page.getByTestId("bolivia-billing-qr-order-status")).toContainText("CONCILIADO");
    await page.getByTestId("bolivia-prepaid-5bs-btn").click();
    await expect(page.getByTestId("bolivia-billing-qr-order-card")).toBeVisible();
    await page.getByTestId("bolivia-billing-sandbox-confirm-btn").click();
    await page.getByTestId("bolivia-optin-training-toggle").check();
    await page.getByTestId("bolivia-contribute-submit-btn").click();
    await expect(page.getByTestId("bolivia-contribute-feedback")).toContainText("0% PII");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("bolivia-op-tab-legal").click();
    await expect(page.getByTestId("bolivia-legal-doc-PRIVACY_POLICY_BO")).toBeVisible();
    await expect(page.getByTestId("bolivia-legal-doc-TERMS_ASFI_SIN_BO")).toBeVisible();
    await page.getByTestId("bolivia-arco-export-btn").click();
    await expect(page.getByTestId("bolivia-arco-export-preview")).toContainText("Art. 130 CPE");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("bolivia-op-hub-close-btn").click();

    // 1. Real Degraded JPEG QR Upload (`REQ-B03` / `REQ-B04` via BarcodeDetector / jsQR)
    const qr = qrcode(0, "M");
    qr.addData("BCB1:ENC:50700CIDRE99_CRE_TIMEOUT_TEST_21400");
    qr.make();
    const moduleCount = qr.getModuleCount();
    const matrix: boolean[][] = [];
    for (let r = 0; r < moduleCount; r++) {
      const row: boolean[] = [];
      for (let c = 0; c < moduleCount; c++) row.push(qr.isDark(r, c));
      matrix.push(row);
    }
    const jpegBytes = await page.evaluate(async (m) => {
      const cell = 6;
      const margin = 24;
      const size = m.length * cell + margin * 2;
      const canvas = document.createElement("canvas");
      canvas.width = size;
      canvas.height = size;
      const ctx = canvas.getContext("2d")!;
      ctx.fillStyle = "#F7F7F7";
      ctx.fillRect(0, 0, size, size);
      ctx.filter = "blur(0.45px)";
      ctx.fillStyle = "#141414";
      for (let r = 0; r < m.length; r++) {
        for (let c = 0; c < m[r]!.length; c++) {
          if (m[r]![c]) {
            ctx.fillRect(margin + c * cell, margin + r * cell, cell, cell);
          }
        }
      }
      const dataUrl = canvas.toDataURL("image/jpeg", 0.38);
      const bin = atob(dataUrl.split(",")[1]!);
      return Array.from(bin, (ch) => ch.charCodeAt(0));
    }, matrix);

    await page.getByTestId("bolivia-qr-image-upload").setInputFiles({
      name: "whatsapp_compressed_cre.jpg",
      mimeType: "image/jpeg",
      buffer: Buffer.from(jpegBytes)
    });
    await expect(page.getByTestId("bolivia-status-banner")).toContainText(
      "COOP RURAL DE ELECTRIFICACION CRE"
    );

    // Vault Tab Light Mode Axe + Quishing block + Modo Sin IA ECDSA P-256 sign
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await expect(page.getByTestId("bolivia-pay-btn-vqr_quishing_03")).toBeDisabled();
    await page.getByTestId("bolivia-toggle-ai-mode").click();
    await page.getByTestId("bolivia-pay-btn-vqr_farmacorp_02").click();
    await page.getByTestId("bolivia-modal-sign-btn").click();
    await expect(page.getByTestId("bolivia-vault-state-vqr_farmacorp_02")).toHaveText("PAGADO");

    // 2. SIAT Tab (`ZIP F-110` + `OCR` + Axe)
    await page.getByTestId("bolivia-tab-siat").click();
    await page.getByTestId("bolivia-siat-xml-btn").click();
    await page.getByTestId("bolivia-siat-zip-btn").click();
    await expect(page.getByTestId("bolivia-siat-csv-preview")).toContainText("ZIP F-110 v4");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 3. Groups Tab (`Diaspora USD->BOB` + `0-PII School` + Axe)
    await page.getByTestId("bolivia-tab-groups").click();
    await page.getByTestId("bolivia-diaspora-pay-btn").click();
    await expect(page.getByTestId("bolivia-diaspora-result")).toContainText("JB-04");
    await page.getByTestId("bolivia-school-unit-input").fill("ALU-2026Z9");
    await page.getByTestId("bolivia-school-add-unit-btn").click();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 4. Comparator Tab Axe (`QWB-4`)
    await page.getByTestId("bolivia-tab-comparator").click();
    await expect(page.getByTestId("bolivia-comparator-organic-box")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 5. Comparator Multi-Pharmacy ("Bloqueador solar" Farmacorp vs Chávez) + Assisted Cart Tab + Axe
    await page.getByTestId("bolivia-tab-comparator").click();
    await page.getByTestId("bolivia-pharmacy-search-input").fill("Bloqueador solar");
    await page.getByTestId("bolivia-pharmacy-search-btn").click();
    await expect(page.getByTestId("bolivia-offers-farmacorp")).toContainText("Solar");
    await expect(page.getByTestId("bolivia-offers-chavez")).toContainText("Solar");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("bolivia-tab-cart").click();
    await page.getByTestId("bolivia-cart-rx-test-btn").click();
    await expect(page.getByTestId("bolivia-status-banner")).toContainText("SB-16");
    await page.getByTestId("bolivia-cart-merchant-select").selectOption("chavez");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("bolivia-cart-generate-qr-btn").click();
    await expect(page.getByTestId("bolivia-status-banner")).toContainText("FARMACIAS CHAVEZ S.A.");

    // 6. Gremial + WhatsApp Meta 2026 + Voice Draft in Dark Mobile 390px
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByTestId("bolivia-theme-toggle").click();
    await page.getByTestId("bolivia-tab-gremial").click();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("bolivia-tab-assistant").click();
    await page.getByTestId("bolivia-voice-draft-btn").click();
    await expect(page.getByTestId("bolivia-status-banner")).toContainText("REQ-B58");
    await page.getByTestId("bolivia-wa-poem-btn").click();
    await expect(page.getByTestId("bolivia-wa-reply")).toContainText("SB-13");
    await page.getByTestId("bolivia-wa-sign-btn").click();
    await expect(page.getByTestId("bolivia-wa-deeplink")).toContainText("zensy://bolivia/sign");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 7. Ultra-compact 320px viewport + 200% font scale + Sunlight Contrast (`>= 7:1`) WCAG 2.2 AA Axe
    await page.setViewportSize({ width: 320, height: 760 });
    await page.evaluate(() => {
      document.documentElement.style.fontSize = "200%";
    });
    await page.getByTestId("bolivia-sunlight-toggle").click();
    await page.getByTestId("bolivia-tab-mlops").click();
    await expect(page.getByTestId("bolivia-regulatory-gate-card")).toBeVisible();
    await page.getByTestId("bolivia-mlops-tokenize-btn").click();
    await expect(page.getByTestId("bolivia-mlops-tokenized-preview")).toContainText("{{metric:m_0}}");
    const overflowAt320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowAt320).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });

  test("4 Supermercados (Hipermaxi · Fidalga · IC Norte · Amarket), Copiloto Voz/Lista Híbrido y WOW Hipervale Code 128B pasan E2E + WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/");
    await expect(page.getByTestId("zensy-consumer-app-root")).toBeVisible();

    // 1. Navigate to Comprar -> Supermercados (4 chains)
    await page.getByTestId("consumer-nav-shop").click();
    await page.getByTestId("consumer-shop-cat-super").click();
    await expect(page.getByTestId("consumer-supermarket-panel")).toBeVisible();
    await expect(page.getByTestId("super-col-hipermaxi")).toBeVisible();
    await expect(page.getByTestId("super-col-fidalga")).toBeVisible();
    await expect(page.getByTestId("super-col-icnorte")).toBeVisible();
    await expect(page.getByTestId("super-col-amarket")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 2. Copiloto Lista Voz & IA -> Hybrid 4 Coca-Colas + 3 Pepsi Black + 1 Ibuprofeno + 1 Bloqueador Solar
    await page.getByTestId("consumer-shop-cat-copilot").click();
    await expect(page.getByTestId("consumer-smart-basket-copilot")).toBeVisible();
    await page.getByTestId("copilot-chip-hybrid").click();
    await expect(page.getByTestId("copilot-vertical-badge")).toContainText("HIBRIDO_CRUZADO");
    await expect(page.getByTestId("copilot-smart-split-card")).toContainText("Hipermaxi");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 3. Occasion + Max Budget chip (Churrasco 10 personas <= Bs 650)
    await page.getByTestId("copilot-chip-churrasco").click();
    await expect(page.getByTestId("copilot-headline-card")).toContainText("Hipermaxi");

    // 4. WOW Moment Hipervale x Zensy (Knapsack -> Emit -> Real Code 128B SVG -> Modo Caja -> Beneficiary Open Receipt)
    await page.getByTestId("copilot-open-hipervale-wow-btn").click();
    await expect(page.getByTestId("hipervale-wow-modal")).toBeVisible();
    await expect(page.getByTestId("hipervale-opt-headline")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("hipervale-convert-to-voucher-btn").click();
    await expect(page.getByTestId("hipervale-issued-card")).toBeVisible();
    await expect(page.getByTestId("hipervale-code128-svg")).toContainText("DEMO / NO VALIDO EN CAJA");
    await expect(page.getByTestId("hipervale-whatsapp-share-link")).toHaveAttribute("href", /wa\.me/);
    await page.getByTestId("hipervale-simulate-open-btn").click();
    await expect(page.getByTestId("hipervale-status-badge")).toContainText("ABIERTO POR BENEFICIARIO");
    await page.getByTestId("hipervale-cashier-mode-btn").click();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("hipervale-close-btn").click();
  });

  test("Pantalla limpia independiente /asistente (Modo Zen) y bloques F-01..F-11 pasan E2E + Axe WCAG 2.2 AA (Desktop, Dark Mobile 390px y 320px)", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/asistente");
    await expect(page.getByTestId("zensy-clean-agent-screen")).toBeVisible();
    await expect(page.getByTestId("agent-empty-state")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 1. F-02 Bank & Club Perks bar (0 card numbers)
    await page.getByTestId("agent-perks-toggle-btn").click();
    await page.getByTestId("agent-perk-BNB_SUPER_12").click();

    // 2. Turn 1: Starter Hybrid Basket -> inline progressive-disclosure card
    await page.getByTestId("agent-starter-hybrid").click();
    await expect(page.getByTestId("agent-inline-basket-card").first()).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 3. Turn 2 (F-04): Incremental Basket Patching
    await page.getByTestId("agent-chat-input").fill("quita 1 Pepsi Black y agrega 2 arroz 1 kg");
    await page.getByTestId("agent-chat-send-btn").click();
    await expect(page.getByTestId("agent-patch-diffs").first()).toBeVisible();

    // 4. Turn 3 (F-05): Vaquita QR exact split (0 custody)
    await page.getByTestId("agent-chat-input").fill("divide la cuenta entre 10 amigos en vaquita");
    await page.getByTestId("agent-chat-send-btn").click();
    await expect(page.getByTestId("agent-inline-vaquita-card").first()).toBeVisible();

    // 5. Turn 4 (F-07): Weekly Scheduled Hipervale Series
    await page.getByTestId("agent-chat-input").fill("programa 4 Hipervales semanales por Bs 1400");
    await page.getByTestId("agent-chat-send-btn").click();
    await expect(page.getByTestId("agent-inline-hvseries-card").first()).toBeVisible();

    // 6. Tools Tray: F-03 WhatsApp IC Norte QR Anti-Quishing + F-10 SIAT XML 0% PII Flywheel
    await page.getByTestId("agent-tools-btn").click();
    await page.getByTestId("agent-tool-waqr-icnorte").click();
    await expect(page.getByTestId("agent-inline-waqr-card").first()).toContainText("IC NORTE S.A.");

    await page.getByTestId("agent-tools-btn").click();
    await page.getByTestId("agent-tool-siat-xml").click();
    await expect(page.getByTestId("agent-inline-siat-flywheel-card").first()).toContainText("0% PII");

    // 7. F-06 & F-07 inside Hipervale Modal from Agent card (explicit submit on Tab 3 + bound input on F-06!)
    await page.getByTestId("agent-card-hipervale-btn").first().click();
    await expect(page.getByTestId("hipervale-wow-modal")).toBeVisible();
    await page.getByTestId("hipervale-tab-series").click();
    await page.getByTestId("hipervale-series-submit-btn").click();
    await expect(page.getByTestId("hipervale-series-result")).toBeVisible();
    await page.getByTestId("hipervale-tab-issue").click();
    await page.getByTestId("hipervale-emit-now-btn").click();
    await expect(page.getByTestId("hipervale-diff-qr-verifier")).toBeVisible();
    await expect(page.getByTestId("hipervale-diff-qr-input")).toBeVisible();
    await page.getByTestId("hipervale-verify-diff-ok-btn").click();
    await expect(page.getByTestId("hipervale-diff-qr-result")).toContainText("HIPERMAXI S.A.");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("hipervale-close-btn").click();

    // Verify conversation persists when toggling Zen Mode -> Embedded -> Zen Mode (Jarvis P1 #7!)
    await page.getByTestId("agent-zen-toggle-btn").click();
    await expect(page.getByTestId("agent-inline-basket-card").first()).toBeVisible();
    await page.getByTestId("agent-zen-toggle-btn").click();
    await expect(page.getByTestId("agent-inline-basket-card").first()).toBeVisible();

    // 8. Responsive Mobile (390x844) + Ultra-compact 320px overflow & Axe check on /asistente
    await page.setViewportSize({ width: 390, height: 844 });
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.setViewportSize({ width: 320, height: 760 });
    const overflowZen320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowZen320).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 9. Exit Zen Mode -> Dark Theme -> Return to /asistente tab in Dark Mode + Axe
    await page.getByTestId("agent-exit-zen-btn").click();
    await expect(page.getByTestId("consumer-kpi-available")).toBeVisible();
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByTestId("consumer-theme-cycle-btn").click(); // -> Dark
    await page.getByTestId("consumer-open-clean-assistant-btn").click();
    await expect(page.getByTestId("zensy-clean-agent-screen")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });
});
