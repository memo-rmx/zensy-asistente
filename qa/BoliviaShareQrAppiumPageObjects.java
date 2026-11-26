package com.zensy.qa.bolivia.pages;

/**
 * Layer 5 E2E Contract Bridge (`AutomatizacionZensy` Appium 9 / Selenium 4 Page Object).
 * Mirrors `qa/selectors-bolivia-ai.json` 1:1 for `JB-01` (Share-QR + Anti-Quishing + ECDSA P-256)
 * and `JB-02` (SIAT Organizer & Formulario 110 v4).
 */
public final class BoliviaShareQrAppiumPageObjects {

  public static final String WORKSPACE_ROOT = "bolivia-workspace-root";
  public static final String PRODUCT_TITLE = "bolivia-product-title";
  public static final String TOGGLE_AI_MODE_BTN = "bolivia-toggle-ai-mode";
  public static final String FREEZE_KILL_SWITCH_BTN = "bolivia-freeze-kill-switch";
  public static final String RESET_ALL_BTN = "bolivia-reset-all-btn";
  public static final String STATUS_BANNER = "bolivia-status-banner";

  public static final String TAB_VAULT = "bolivia-tab-vault";
  public static final String TAB_SIAT = "bolivia-tab-siat";
  public static final String TAB_ASSISTANT = "bolivia-tab-assistant";

  public static final String PRESET_CIDRE_BTN = "bolivia-preset-cidre";
  public static final String PRESET_SIAT_BTN = "bolivia-preset-siat";
  public static final String MANUAL_QR_INPUT = "bolivia-manual-qr-input";
  public static final String SUBMIT_MANUAL_QR_BTN = "bolivia-submit-manual-qr";

  public static final String DYNAMIC_LINKING_MODAL = "bolivia-dynamic-linking-modal";
  public static final String STEP_UP_CHECKBOX = "bolivia-stepup-checkbox";
  public static final String MODAL_SIGN_BTN = "bolivia-modal-sign-btn";

  public static final String SIAT_IMPORT_BTN = "bolivia-siat-import-btn";
  public static final String SIAT_EXPORT_BTN = "bolivia-siat-export-btn";
  public static final String ASSISTANT_QUOTA_BADGE = "bolivia-assistant-quota";
  public static final String RESET_AI_QUOTA_BTN = "bolivia-reset-ai-quota-btn";

  private BoliviaShareQrAppiumPageObjects() {}

  public static String byTestIdCss(String testId) {
    return "[data-testid='" + testId + "']";
  }
}
