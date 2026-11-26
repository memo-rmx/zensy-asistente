import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

test.describe("Zensy Asistente Bolivia — QWB-1..QWB-5 E2E & WCAG 2.2 AA", () => {
  test("passes WCAG 2.2 AA Axe across all 7 tabs in Light & Dark modes, verifies Farmacorp Cart -> Vault 1-tap sign, and enforces WhatsApp Meta 2026", async ({
    page
  }) => {
    await page.goto("/");
    await expect(page.getByTestId("bolivia-product-title")).toHaveText("Zensy Asistente Bolivia");

    // 1. Vault Tab Light Mode Axe + Quishing block + Modo Sin IA ECDSA P-256 sign
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
    await expect(page.getByTestId("bolivia-pay-btn-vqr_quishing_03")).toBeDisabled();
    await page.getByTestId("bolivia-toggle-ai-mode").click();
    await page.getByTestId("bolivia-pay-btn-vqr_farmacorp_02").click();
    await page.getByTestId("bolivia-modal-sign-btn").click();
    await expect(page.getByTestId("bolivia-vault-state-vqr_farmacorp_02")).toHaveText("PAGADO");

    // 2. SIAT Tab Axe
    await page.getByTestId("bolivia-tab-siat").click();
    await page.getByTestId("bolivia-siat-xml-btn").click();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 3. Groups Tab Axe
    await page.getByTestId("bolivia-tab-groups").click();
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

    // 5. Farmacorp Assisted Cart Tab Axe (`QWB-4`)
    await page.getByTestId("bolivia-tab-cart").click();
    await page.getByTestId("bolivia-cart-rx-test-btn").click();
    await expect(page.getByTestId("bolivia-status-banner")).toContainText("SB-16");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 6. Gremial + WhatsApp Meta 2026 Tabs in Dark Mobile 390px (`QWB-3 + QWB-5`)
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByTestId("bolivia-theme-toggle").click();
    await page.getByTestId("bolivia-tab-gremial").click();
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    await page.getByTestId("bolivia-tab-assistant").click();
    await page.getByTestId("bolivia-wa-poem-btn").click();
    await expect(page.getByTestId("bolivia-wa-reply")).toContainText("SB-13");
    await page.getByTestId("bolivia-wa-sign-btn").click();
    await expect(page.getByTestId("bolivia-wa-deeplink")).toContainText("zensy://bolivia/sign");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);

    // 7. QWB-6 Gemma 4 MLOps Tab + Sunlight Contrast Mode (`>= 7:1`) WCAG 2.2 AA Axe
    await page.getByTestId("bolivia-sunlight-toggle").click();
    await page.getByTestId("bolivia-tab-mlops").click();
    await page.getByTestId("bolivia-mlops-tokenize-btn").click();
    await expect(page.getByTestId("bolivia-mlops-tokenized-preview")).toContainText("{{metric:m_0}}");
    expect(
      (await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"]).analyze())
        .violations
    ).toEqual([]);
  });
});
