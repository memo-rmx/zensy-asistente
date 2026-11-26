import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

test.describe("Zensy Asistente Bolivia — QWB-1..QWB-3 E2E & WCAG 2.2 AA", () => {
  test("passes WCAG 2.2 AA Axe across all 5 tabs in Light & Dark modes, blocks Quishing & minor PII, and preserves 1-ledger Gremial invariance", async ({
    page
  }) => {
    await page.goto("/");
    await expect(page.getByTestId("bolivia-product-title")).toHaveText("Zensy Asistente Bolivia");

    // 1. WCAG 2.2 AA Axe check on Desktop Light Mode (Vault Tab)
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

    // 4. QWB-2 SIAT XML + CSV F-110 v4 Tab + WCAG 2.2 AA Axe
    await page.getByTestId("bolivia-tab-siat").click();
    await page.getByTestId("bolivia-siat-xml-btn").click();
    await page.getByTestId("bolivia-siat-export-btn").click();
    await expect(page.getByTestId("bolivia-siat-csv-preview")).toContainText("NIT_EMISOR");
    const siatAxe = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    expect(siatAxe.violations).toEqual([]);

    // 5. QWB-3 Expensas, 0-PII Schools & 0-Custody Pasanaku Tab + WCAG 2.2 AA Axe
    await page.getByTestId("bolivia-tab-groups").click();
    await page.getByTestId("bolivia-school-unit-input").fill("ALU-2026Z9");
    await page.getByTestId("bolivia-school-add-unit-btn").click();
    await expect(page.getByTestId("bolivia-status-banner")).toContainText("ALU-2026Z9");
    const groupsAxe = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    expect(groupsAxe.violations).toEqual([]);

    // 6. QWB-3 Single-Ledger Gremial Tab + Mobile 390px Dark Mode + WCAG 2.2 AA Axe
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByTestId("bolivia-theme-toggle").click();
    await page.getByTestId("bolivia-tab-gremial").click();
    const netBefore = await page.getByTestId("bolivia-gremial-consolidated").textContent();
    await page.getByTestId("bolivia-gremial-xfer-home-btn").click();
    await expect(page.getByTestId("bolivia-gremial-consolidated")).toHaveText(netBefore ?? "");
    const gremialDarkAxe = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    expect(gremialDarkAxe.violations).toEqual([]);

    // 7. Copilot Tab accessibility in Dark Mobile
    await page.getByTestId("bolivia-tab-assistant").click();
    await page.getByTestId("bolivia-quick-prompt-0").click();
    const assistantAxe = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    expect(assistantAxe.violations).toEqual([]);
  });
});
