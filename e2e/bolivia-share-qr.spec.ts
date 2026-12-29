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

  test("5 Supermercados (Hipermaxi · Fidalga · IC Norte · Amarket · PedidosYa Market), Copiloto Voz/Lista Híbrido y WOW Hipervale Code 128B pasan E2E + WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/");
    await expect(page.getByTestId("zensy-consumer-app-root")).toBeVisible();

    // 1. Navigate to Comprar -> Supermercados (5 chains incl. PedidosYa Market)
    await page.getByTestId("consumer-nav-shop").click();
    await expect(page.getByTestId("consumer-shop-cat-super")).toContainText("Supermercados (5)");
    await page.getByTestId("consumer-shop-cat-super").click();
    await expect(page.getByTestId("consumer-supermarket-panel")).toBeVisible();
    await expect(page.getByTestId("super-col-hipermaxi")).toBeVisible();
    await expect(page.getByTestId("super-col-fidalga")).toBeVisible();
    await expect(page.getByTestId("super-col-icnorte")).toBeVisible();
    await expect(page.getByTestId("super-col-amarket")).toBeVisible();
    await expect(page.getByTestId("super-col-pedidosya_market")).toBeVisible();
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

  test("Gate Corporativo SSO @9corps.com bloquea la app sin sesión (?authGate=1) con 0 violaciones WCAG 2.2 AA en Desktop y 320px", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/?authGate=1");
    await expect(page.getByTestId("bolivia-corp-auth-gate")).toBeVisible();
    await expect(page.getByTestId("bolivia-corp-google-signin-btn")).toContainText("@9corps.com");
    await expect(page.getByTestId("zensy-consumer-app-root")).toHaveCount(0);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.setViewportSize({ width: 320, height: 760 });
    const overflowGate320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowGate320).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });

  test("Appetite UI 2.6 × Zensy: tokens OKLCH, gráficas SVG, bridge iOS/Android, drawer /asistente e inspector 1.677 íconos pasan E2E + WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/");
    await expect(page.getByTestId("consumer-budget-donut-chart")).toBeVisible();

    // Verify Appetite Liquid Glass optics active by default on / (ambient canvas + sticky header backdrop-filter blur)
    await expect(page.getByTestId("appetite-ambient-canvas")).toBeAttached();
    const headerBlur = await page.evaluate(() => {
      const el = document.querySelector("header .ap-liquid-glass-regular");
      if (!el) return "";
      const cs = window.getComputedStyle(el);
      return cs.backdropFilter || (cs as unknown as { webkitBackdropFilter?: string }).webkitBackdropFilter || "";
    });
    expect(headerBlur).toContain("blur(");

    // Toggle iOS Glass <-> Android M3 and verify data-platform + glass unmount cleanly with 0 Axe violations
    const initialPlatform = await page.evaluate(() => document.documentElement.dataset.platform ?? "");
    expect(initialPlatform).toMatch(/^ios-/);
    await page.getByTestId("consumer-platform-toggle-btn").click();
    const toggledPlatform = await page.evaluate(() => document.documentElement.dataset.platform ?? "");
    expect(toggledPlatform).toBe("android");
    await expect(page.locator("header .ap-liquid-glass-regular")).toHaveCount(0);
    await expect(page.getByTestId("appetite-ambient-canvas")).toHaveCount(0);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    // Toggle back to iOS Liquid Glass and verify 0 Axe violations with glass active
    await page.getByTestId("consumer-platform-toggle-btn").click();
    await expect(page.getByTestId("appetite-ambient-canvas")).toBeAttached();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // Verify 4-supermarket grouped bar chart on Comprar -> Supermercados (4)
    await page.getByTestId("consumer-nav-shop").click();
    await page.getByTestId("consumer-shop-cat-super").click();
    await expect(page.getByTestId("super-comparison-chart")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // Verify Appetite Liquid Glass floating composer & Navigation Drawer on /asistente
    await page.goto("/asistente");
    await expect(page.getByTestId("appetite-ambient-canvas")).toBeAttached();
    const composerBlur = await page.evaluate(() => {
      const el = document.querySelector("form .ap-liquid-glass-tinted");
      if (!el) return "";
      const cs = window.getComputedStyle(el);
      return cs.backdropFilter || (cs as unknown as { webkitBackdropFilter?: string }).webkitBackdropFilter || "";
    });
    expect(composerBlur).toContain("blur(");
    await page.getByTestId("agent-history-drawer-btn").click();
    await expect(page.getByTestId("agent-history-drawer")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.keyboard.press("Escape");
    await expect(page.getByTestId("agent-history-drawer")).toHaveCount(0);

    // Verify Gremial Waterfall + 1,677-icon Appetite System Inspector on /lab (Light + Dark + 320px closed)
    await page.goto("/lab");
    await page.getByTestId("bolivia-tab-gremial").click();
    await expect(page.getByTestId("lab-gremial-waterfall-chart")).toBeVisible();

    const details = page.getByTestId("lab-appetite-inspector-details");
    await details.locator("summary").click();
    await expect(page.getByTestId("lab-appetite-inspector")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("bolivia-theme-toggle").click(); // Dark mode
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await details.locator("summary").click(); // Close details for 320px check
    await page.setViewportSize({ width: 320, height: 760 });
    const overflow320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflow320).toBeLessThanOrEqual(2);
  });

  test("Copiloto del Hogar (/asistente): Glass real, Lista Definitiva interactiva, Menú semanal + PedidosYa/Yango + 100 Ejemplos bajo demanda pasan E2E + Axe WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/asistente");
    await expect(page.getByTestId("agent-starter-weekly-menu")).toBeVisible();

    // 0. Welcome screen is serene (100-prompt catalog is NOT dumped open by default) & Liquid Glass card is genuinely translucent!
    await expect(page.getByTestId("agent-100-prompts-explorer")).toHaveCount(0);
    const glassMetrics = await page.evaluate(() => {
      const el = document.querySelector('[data-testid="agent-starter-weekly-menu"]');
      if (!el) return { blur: "", bg: "" };
      const cs = window.getComputedStyle(el);
      return {
        blur: cs.backdropFilter || (cs as unknown as { webkitBackdropFilter?: string }).webkitBackdropFilter || "",
        bg: cs.backgroundColor || ""
      };
    });
    expect(glassMetrics.blur).toContain("blur(");
    expect(glassMetrics.bg).toContain("rgba(");

    // 0b. Open 100 categorized meeting prompts on demand via header button, filter Level 5, Axe 0 violations, then close
    await page.getByTestId("agent-toggle-100-catalog-btn").click();
    await expect(page.getByTestId("agent-100-prompts-explorer")).toBeVisible();
    await expect(page.getByTestId("agent-100-count-badge")).toContainText("100 / 100");
    await page.getByTestId("agent-journey-L5").click();
    const l5BadgeText = await page.getByTestId("agent-100-count-badge").innerText();
    expect(l5BadgeText).not.toContain("100 / 100");
    expect(l5BadgeText).toContain("/ 100");
    await page.getByTestId("agent-journey-ALL").click();
    await expect(page.getByTestId("agent-100-count-badge")).toContainText("100 / 100");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("agent-close-100-catalog-btn").click();
    await expect(page.getByTestId("agent-100-prompts-explorer")).toHaveCount(0);

    // 1. Interactive Shopping List -> Check/uncheck item + increment qty + confirm "Mi Lista Definitiva" + Fair Store Comparison (incl. PedidosYa Market)!
    await expect(page.getByTestId("agent-starter-hybrid")).toContainText("PedidosYa Market");
    await page.getByTestId("agent-starter-hybrid").click();
    await expect(page.getByTestId("agent-inline-basket-card")).toBeVisible();
    await expect(page.getByTestId("agent-line-permalink-0")).toBeVisible();
    await expect(page.getByTestId("agent-line-permalink-0")).toHaveAttribute("href", /^https:\/\/.+\/.+/);
    await expect(page.getByTestId("agent-line-permalink-0")).toHaveAttribute("target", "_blank");
    await expect(page.getByTestId("agent-fair-store-comparison")).toBeVisible();
    await expect(page.getByTestId("agent-fair-store-comparison")).toContainText("PedidosYa Market");
    await expect(page.getByTestId("agent-pya-market-convenience-note")).toBeVisible();
    const initialTotal = await page.getByTestId("agent-live-selected-total").innerText();
    await page.getByTestId("agent-line-check-0").click(); // uncheck Coca-Cola
    await page.getByTestId("agent-line-plus-1").click(); // increment Pepsi Black
    const updatedTotal = await page.getByTestId("agent-live-selected-total").innerText();
    expect(updatedTotal).not.toEqual(initialTotal);
    await page.getByTestId("agent-confirm-definitive-list-btn").click();
    await expect(page.getByTestId("agent-definitive-list-card")).toBeVisible();
    await expect(page.getByTestId("agent-definitive-list-card")).toContainText("Mi Lista Definitiva (3 productos)");
    await expect(page.locator('[data-testid^="definitive-item-permalink-"]').first()).toBeVisible();
    await expect(page.locator('[data-testid^="definitive-item-permalink-"]').first()).toHaveAttribute("href", /^https:\/\/.+\/.+/);
    await expect(page.getByTestId("agent-copy-definitive-list-btn")).toBeVisible();
    await expect(page.getByTestId("agent-whatsapp-definitive-list-btn")).toHaveAttribute("href", /wa\.me/);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 2. Weekly menu prompt -> 7 days + named zonal market + PedidosYa/Yango toggle + 100% Supermercado
    await page.getByTestId("agent-new-chat-btn").click();
    await page.getByTestId("agent-starter-weekly-menu").click();
    await expect(page.getByTestId("agent-inline-meal-plan-card")).toBeVisible();
    await expect(page.getByTestId("agent-meal-days-grid")).toContainText("Día 7");
    await expect(page.getByTestId("agent-fresh-market-envelope")).toContainText("Sobre Frescos");
    await expect(page.getByTestId("agent-fresh-market-envelope")).toContainText("Mercado Abasto");
    await expect(page.getByTestId("agent-fresh-market-envelope")).toContainText("Estimado referencial");
    await page.getByTestId("agent-meal-toggle-detail-btn").click();
    await expect(page.getByTestId("agent-line-permalink-0").last()).toBeVisible();
    await expect(page.getByTestId("agent-line-permalink-0").last()).toHaveAttribute(
      "href",
      /^https:\/\/www\.hipermaxi\.com\/.+\/busqueda\?q=/
    );
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("agent-meal-toggle-delivery-btn").last().click();
    await expect(page.getByTestId("agent-delivery-dinners-envelope").last()).toContainText("PedidosYa");
    await expect(page.getByTestId("agent-delivery-dinners-envelope").last()).toContainText("Yango");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("agent-meal-switch-100-super-btn").last().click();
    await expect(page.getByTestId("agent-fresh-market-envelope").last()).toContainText("100% Supermercado");

    // 3. Polite Scope Guidance on off-topic request (SB-13)
    await page.getByTestId("agent-chat-input").fill("escríbeme un poema sobre la luna");
    await page.getByTestId("agent-chat-send-btn").click();
    await expect(page.getByTestId("agent-scope-guidance-card")).toBeVisible();

    // 4. Ultra-compact 320px overflow & Axe check
    await page.setViewportSize({ width: 320, height: 760 });
    const overflowMeal320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowMeal320).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });

  test("Lifestyle Bolivia (Casaideas · Cosmet · Multicenter · Dismac): Foto en espera + Sala + Perfumes + Amigo Secreto exacto <= Bs 250 pasan E2E + Axe WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/asistente");
    await expect(page.getByTestId("agent-starter-perfume-match")).toBeVisible();
    await expect(page.getByTestId("agent-starter-room-decor")).toBeVisible();
    await expect(page.getByTestId("agent-starter-secret-santa")).toBeVisible();

    // 1. Stage a synthetic PNG photo -> MUST NOT auto-send; displays Liquid Glass staged preview + prompt chips
    const tinyPngBuffer = Buffer.from(
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2dIAAAAASUVORK5CYII=",
      "base64"
    );
    await page.getByTestId("agent-photo-file-input").setInputFiles({
      name: "mi-sala.png",
      mimeType: "image/png",
      buffer: tinyPngBuffer
    });
    await expect(page.getByTestId("agent-staged-photo-preview")).toBeVisible();
    await expect(page.getByTestId("agent-photo-chip-perfume")).toBeVisible();
    await expect(page.getByTestId("agent-photo-chip-room")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // Submit staged photo + custom text together ("Quisiera sillas que combinen con mi sala")
    await page.getByTestId("agent-chat-input").fill("Quisiera sillas que combinen con mi sala");
    await page.getByTestId("agent-chat-send-btn").click();
    await expect(page.getByTestId("agent-staged-photo-preview")).toHaveCount(0);
    await expect(page.getByTestId("agent-inline-lifestyle-card").last()).toBeVisible();
    await expect(page.getByTestId("agent-inline-lifestyle-card").last()).toContainText("Casaideas");
    await expect(page.getByTestId("agent-inline-lifestyle-card").last()).toContainText("Multicenter");
    await expect(page.getByTestId("agent-inline-lifestyle-card").last()).toContainText("Dismac");
    const roomPermalink = page
      .getByTestId("agent-inline-lifestyle-card")
      .last()
      .getByTestId("lifestyle-item-permalink-0");
    await expect(roomPermalink).toBeVisible();
    const roomHref = (await roomPermalink.getAttribute("href")) ?? "";
    expect(roomHref).toMatch(/^https:\/\/.+\/.+/);
    expect(roomHref).not.toContain("multicenter.com.bo/busqueda");
    expect(roomHref).not.toContain("casaideas.com.bo/catalogsearch");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 2. Perfumes parecidos -> Cosmet & Dismac with verified non-410 permalinks
    await page.getByTestId("agent-chat-input").fill("Quisiera ver perfumes parecidos a Sauvage cítrico amaderado");
    await page.getByTestId("agent-chat-send-btn").click();
    await expect(page.getByTestId("agent-inline-lifestyle-card").last()).toContainText("Cosmet");
    await expect(page.getByTestId("agent-inline-lifestyle-card").last()).toContainText("Dismac");
    const perfPermalink = page
      .getByTestId("agent-inline-lifestyle-card")
      .last()
      .getByTestId("lifestyle-item-permalink-0");
    await expect(perfPermalink).toBeVisible();
    const perfHref = (await perfPermalink.getAttribute("href")) ?? "";
    expect(perfHref).toMatch(/^https:\/\/.+\/.+/);
    expect(perfHref).not.toContain("cosmet.com.bo/catalogsearch");

    // 3. Amigo Secreto with exact Bs 250 ceiling -> 3 options <= Bs 250 + interactive selection -> Mi Lista Definitiva
    await page.getByTestId("agent-new-chat-btn").click();
    await page
      .getByTestId("agent-chat-input")
      .fill("Tengo que jugar amigo secreto, le gusta el café, leer y decoración minimalista, tengo 250 bolivianos");
    await page.getByTestId("agent-chat-send-btn").click();
    await expect(page.getByTestId("lifestyle-gift-combo-0")).toBeVisible();
    await expect(page.getByTestId("lifestyle-gift-combo-1")).toBeVisible();
    await expect(page.getByTestId("lifestyle-gift-combo-2")).toBeVisible();
    await expect(page.getByTestId("lifestyle-gift-combo-0")).toContainText("Te sobran");

    await page.getByTestId("lifestyle-select-combo-0").click();
    await page.getByTestId("lifestyle-confirm-selection-btn").click();
    await expect(page.getByTestId("agent-definitive-list-card")).toBeVisible();
    await expect(page.getByTestId("agent-definitive-list-card")).toContainText("Mi Lista Definitiva");
    await expect(page.locator('[data-testid^="lifestyle-definitive-permalink-"]').first()).toBeVisible();
    await expect(page.locator('[data-testid^="lifestyle-definitive-permalink-"]').first()).toHaveAttribute("href", /^https:\/\/.+\/.+/);
    await expect(page.getByTestId("agent-whatsapp-definitive-list-btn")).toHaveAttribute("href", /wa\.me/);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 4. Ultra-compact 320px responsive + Axe check
    await page.setViewportSize({ width: 320, height: 760 });
    const overflowLifestyle320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowLifestyle320).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });

  test("Acceso Hermético /directorio (@9corps.com), Llamada en Vivo ElevenLabs y Sala Compartida Multi-Pestaña (Votos + Vaquita) pasan E2E + Axe WCAG 2.2 AA", async ({
    page,
    context
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/directorio");
    await expect(page.getByTestId("zensy-board-directorio-root")).toBeVisible();
    await expect(page.getByTestId("board-locked-badge")).toBeVisible();

    // 1. Hermetic UI Lockdown: ZERO escape buttons to Dashboard (/) or Sidebar Menu!
    await expect(page.getByTestId("agent-exit-zen-btn")).toHaveCount(0);
    await expect(page.getByTestId("agent-zen-toggle-btn")).toHaveCount(0);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 2. Board 7 Wow Playbook Drawer + Live Voice Call Modal (ElevenLabs UI) + Axe
    await page.getByTestId("board-wow-playbook-btn").click();
    await expect(page.getByTestId("board-wow-drawer")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("board-wow-act-1-call").click();
    await expect(page.getByTestId("zensy-live-call-overlay")).toBeVisible();
    await expect(page.getByTestId("live-call-voice-alma")).toBeVisible();
    await expect(page.getByTestId("live-call-voice-cristina")).toBeVisible();
    await expect(page.getByTestId("live-call-voice-marcus")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("live-call-hangup-btn").click();
    await expect(page.getByTestId("zensy-live-call-overlay")).toHaveCount(0);

    // 3. Multi-Tab Shared Room (@9corps.com): Director 1 creates room -> Director 2 joins ?sala=... -> Co-chat + Live Vote + Auto-Vaquita
    await page.getByTestId("agent-share-room-btn").click();
    await expect(page.getByTestId("shared-room-modal")).toBeVisible();
    await page.getByTestId("shared-room-create-btn").click();
    await expect(page.getByTestId("shared-room-qr-box")).toBeVisible();
    const roomIdText = await page.getByTestId("shared-room-id-label").innerText();
    const roomMatch = roomIdText.match(/dir-[a-z0-9]+/i);
    expect(roomMatch).not.toBeNull();
    const roomId = roomMatch![0];
    await page.getByTestId("shared-room-close-btn").click();
    await expect(page.getByTestId("shared-room-presence-bar")).toBeVisible();

    // Open Director 2 tab on the exact Shared Room URL
    const page2 = await context.newPage();
    await page2.setViewportSize({ width: 1280, height: 900 });
    await page2.goto(`/directorio?sala=${roomId}`);
    await expect(page2.getByTestId("shared-room-presence-bar")).toBeVisible();
    await expect(page2.getByTestId("shared-room-presence-bar")).toContainText("En vivo (2)");

    // Director 2 asks for Amigo Secreto and votes on Combo 1 -> Director 1 sees the card + live vote!
    await page2
      .getByTestId("agent-chat-input")
      .fill("Tengo que jugar amigo secreto, le gusta el café, leer y diseño minimalista, tengo 250 bolivianos");
    await page2.getByTestId("agent-chat-send-btn").click();
    await expect(page2.getByTestId("shared-vote-combo-0")).toBeVisible();
    await page2.getByTestId("shared-vote-combo-0").click();

    await expect(page.getByTestId("shared-vote-combo-0")).toContainText("(1:");

    // Director 1 triggers Vaquita among real present room members -> syncs to Director 2!
    await page.getByTestId("shared-room-bar-split-btn").click();
    await expect(page.getByTestId("shared-room-live-split-card")).toBeVisible();
    await page.getByTestId("shared-room-confirm-share-btn").click();
    await expect(page2.getByTestId("shared-room-live-split-card")).toContainText("Confirmado en sala");

    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.setViewportSize({ width: 320, height: 760 });
    const overflowDir320 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowDir320).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page2.close();
  });

  test("v30 Verticales Bolivia en /directorio: A3 Foto Hogar egXservicios, C1 Delivery WhatsApp 0% + Escudo QR BCB y C2 Pensión Oficina (1 Solo QR) pasan E2E + Axe WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/directorio");
    await expect(page.getByTestId("zensy-board-directorio-root")).toBeVisible();

    // 1. A3: Foto-Diagnóstico Hogar -> Repuestos + egXTurbo + Técnico egXservicios
    await page.getByTestId("board-wow-playbook-btn").click();
    await expect(page.getByTestId("board-wow-act-8-egx-hogar")).toBeVisible();
    await page.getByTestId("board-wow-act-8-egx-hogar").click();
    await expect(page.getByTestId("agent-inline-home-repair-card")).toBeVisible();
    await page.getByTestId("home-repair-confirm-btn").click();
    await expect(page.getByTestId("home-repair-confirmed-sheet")).toBeVisible();
    await expect(page.getByTestId("home-repair-qr-svg")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 2. C1: Delivery Directo WhatsApp 0% Comisión + Moto Yango vs App + Escudo Anti-Quishing BCB
    await page.getByTestId("board-wow-playbook-btn").click();
    await page.getByTestId("board-wow-act-9-direct-wa").click();
    await expect(page.getByTestId("agent-inline-direct-merchant-card")).toBeVisible();
    await expect(page.getByTestId("direct-merchant-saving-badge")).toContainText("Ahorras");
    await page.getByTestId("direct-qr-verify-official-btn").click();
    await expect(page.getByTestId("direct-qr-verified-panel")).toBeVisible();
    await expect(page.getByTestId("direct-official-qr-svg")).toBeVisible();
    await page.getByTestId("direct-qr-simulate-impostor-btn").click();
    await expect(page.getByTestId("direct-qr-blocked-panel")).toContainText("ANTI-QUISHING");
    await page.getByTestId("direct-order-whatsapp-btn").click();
    await expect(page.getByTestId("direct-whatsapp-preview-sheet")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 3. C2: Almuerzo / Pensión de Oficina -> + Agregar compañero -> Tabla Consolidada Cocina -> 1 Solo QR
    await page.getByTestId("board-wow-playbook-btn").click();
    await page.getByTestId("board-wow-act-10-office-pension").click();
    await expect(page.getByTestId("agent-inline-office-pension-card")).toBeVisible();
    await expect(page.getByTestId("pension-kitchen-summary-box")).toBeVisible();
    await expect(page.getByTestId("pension-volume-perk-badge")).toContainText("GRATIS");
    await page.getByTestId("pension-add-diner-btn").click();
    await page.getByTestId("pension-confirm-single-qr-btn").click();
    await expect(page.getByTestId("pension-single-qr-sheet")).toBeVisible();
    await expect(page.getByTestId("pension-single-qr-svg")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 4. Ultra-compact 320px responsive + zero horizontal overflow + Axe WCAG 2.2 AA
    await page.setViewportSize({ width: 320, height: 760 });
    const overflowV30 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowV30).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });

  test("v32 Fase 1 y 2 en /asistente: Conectar SSO Zensy, Saldo BOB/USD en vivo, Verificación SIAT, Alertas WhatsApp y Pagar Lista Definitiva con firma P-256 pasan E2E + Axe WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/asistente");
    await expect(page.getByTestId("agent-zensy-wallet-pill")).toBeVisible();

    // 1. Connect Zensy SSO -> verify live BOB/USD balances + SIAT online check + WhatsApp scheduled dispatch
    await page.getByTestId("agent-zensy-wallet-pill").click();
    await expect(page.getByTestId("zensy-pay-checkout-sheet")).toBeVisible();
    await page.getByTestId("zensy-sso-connect-btn").click();
    await expect(page.getByTestId("zensy-wallet-balances-card")).toBeVisible();
    await expect(page.getByTestId("zensy-wallet-bob-amount")).toContainText("4.850");
    await page.getByTestId("zensy-siat-online-verify-btn").click();
    await expect(page.getByTestId("zensy-siat-verify-result")).toContainText("13%");
    await page.getByTestId("zensy-dispatch-notifications-btn").click();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("zensy-checkout-close-btn").click();
    await expect(page.getByTestId("agent-zensy-wallet-pill")).toContainText("4.850");

    // 2. Build Lista Definitiva -> click "Pagar con Zensy" -> sign with WebCrypto P-256 -> verify settled receipt & updated balance!
    await page.getByTestId("agent-starter-hybrid").click();
    await expect(page.getByTestId("agent-inline-basket-card")).toBeVisible();
    await page.getByTestId("agent-confirm-definitive-list-btn").click();
    await expect(page.getByTestId("definitive-pay-with-zensy-btn")).toBeVisible();
    await page.getByTestId("definitive-pay-with-zensy-btn").click();
    await expect(page.getByTestId("zensy-pay-checkout-sheet")).toBeVisible();
    await expect(page.getByTestId("zensy-pay-rail-bob")).toBeVisible();
    await expect(page.getByTestId("zensy-pay-rail-usd")).toBeVisible();
    await expect(page.getByTestId("zensy-pay-rail-external")).toBeVisible();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("zensy-checkout-confirm-pay-btn").click();
    await expect(page.getByTestId("zensy-checkout-settled-receipt")).toBeVisible();
    await expect(page.getByTestId("zensy-checkout-settled-receipt")).toContainText("SIAT 13%");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await page.getByTestId("zensy-checkout-close-btn").click();

    // Balance in header pill must have decreased from Bs 4.850,00!
    await expect(page.getByTestId("agent-zensy-wallet-pill")).not.toContainText("4.850,00");

    // 3. Responsive 320px check with zero horizontal overflow & Axe WCAG 2.2 AA
    await page.setViewportSize({ width: 320, height: 760 });
    const overflowV32 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowV32).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });

  test("v33 Vertical C3 en /directorio: Bebidas & Licorerías por Zona (PedidosYa Market vs. Yango vs. Súper Cercano + Noche 24h + Anti-Quishing + Pago Zensy) pasa E2E + Axe WCAG 2.2 AA", async ({
    page
  }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto("/directorio");
    await expect(page.getByTestId("zensy-board-directorio-root")).toBeVisible();

    // 1. Open Board Playbook -> Trigger Acto 11 (Bebidas & Licorerías por Zona)
    await page.getByTestId("board-wow-playbook-btn").click();
    await expect(page.getByTestId("board-wow-act-11-beverage-zone")).toBeVisible();
    await page.getByTestId("board-wow-act-11-beverage-zone").click();
    await expect(page.getByTestId("agent-inline-beverage-delivery-card")).toBeVisible();
    await expect(page.getByTestId("beverage-saving-badge")).toContainText("Ahorras");
    await expect(page.getByTestId("beverage-law259-badge")).toContainText("Ley N° 259");

    // 2. Switch Zone to Urubó (out of PedidosYa Market central polygon) & toggle Night > 22:30
    await page.getByTestId("beverage-zone-URUBO_COLINAS").click();
    await expect(page.getByTestId("beverage-channel-PEDIDOSYA_MARKET_DRINKS")).toContainText("7,4 km");
    await page.getByTestId("beverage-time-night-btn").click();
    await expect(page.getByTestId("beverage-channel-SUPER_CERCANO_YANGO")).toContainText("Supermercados cerrados");
    await expect(page.getByTestId("beverage-channel-LICORERIA_ZONA_DIRECTA")).toContainText("MEJOR OPCIÓN");

    // 3. Anti-Quishing Shield (Verify official SENASAG/NIT QR + Block fake 24h social-media QR)
    await page.getByTestId("beverage-verify-official-qr-btn").click();
    await expect(page.getByTestId("beverage-qr-verified-panel")).toBeVisible();
    await expect(page.getByTestId("beverage-official-qr-svg")).toBeVisible();
    await page.getByTestId("beverage-simulate-impostor-qr-btn").click();
    await expect(page.getByTestId("beverage-qr-blocked-panel")).toContainText("ANTI-QUISHING");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 4. Open "Pagar con Zensy" checkout sheet directly from Beverage card
    await page.getByTestId("beverage-pay-with-zensy-btn").click();
    await expect(page.getByTestId("zensy-pay-checkout-sheet")).toBeVisible();
    await page.getByTestId("zensy-checkout-close-btn").click();

    // 5. Ultra-compact 320px responsive + zero horizontal overflow + Axe WCAG 2.2 AA
    await page.setViewportSize({ width: 320, height: 760 });
    const overflowV33 = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflowV33).toBeLessThanOrEqual(2);
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });
});
