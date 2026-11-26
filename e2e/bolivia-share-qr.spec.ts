import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

test.describe("Zensy Asistente Bolivia — QWB-1 E2E & WCAG 2.2 AA", () => {
  test("passes WCAG 2.2 AA Axe in Light & Dark modes, blocks Quishing, signs Farmacorp QR, and works in Modo Sin IA", async ({
    page
  }) => {
    await page.goto("/");
    await expect(page.getByTestId("bolivia-product-title")).toHaveText("Zensy Asistente Bolivia");

    // 1. WCAG 2.2 AA Axe check on Desktop Light Mode
    const lightAxe = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    expect(lightAxe.violations).toEqual([]);

    // 2. Quishing QR is strictly blocked
    await expect(page.getByTestId("bolivia-pay-btn-vqr_quishing_03")).toBeDisabled();

    // 3. Switch to Modo Sin IA (`NFR-B05`) and complete full ECDSA P-256 Dynamic Linking payment!
    await page.getByTestId("bolivia-toggle-ai-mode").click();
    await expect(page.getByTestId("bolivia-toggle-ai-mode")).toContainText("Modo Sin IA");

    await page.getByTestId("bolivia-pay-btn-vqr_farmacorp_02").click();
    await expect(page.getByTestId("bolivia-dynamic-linking-modal")).toBeVisible();
    await page.getByTestId("bolivia-modal-sign-btn").click();
    await expect(page.getByTestId("bolivia-vault-state-vqr_farmacorp_02")).toHaveText("PAGADO");

    // 4. Switch to Dark Mode and Mobile 390px viewport and re-verify 0 Axe violations!
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByTestId("bolivia-theme-toggle").click();
    const darkMobileAxe = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    expect(darkMobileAxe.violations).toEqual([]);

    // 5. Verify SIAT Tab & Copilot Tab accessibility
    await page.getByTestId("bolivia-tab-siat").click();
    await page.getByTestId("bolivia-siat-export-btn").click();
    await expect(page.getByTestId("bolivia-siat-csv-preview")).toContainText("NIT_EMISOR");

    await page.getByTestId("bolivia-tab-assistant").click();
    await page.getByTestId("bolivia-quick-prompt-0").click();
    const assistantAxe = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    expect(assistantAxe.violations).toEqual([]);
  });
});
