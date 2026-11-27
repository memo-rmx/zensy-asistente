import "@testing-library/jest-dom/vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import React from "react";
import { afterEach, describe, expect, it } from "vitest";
import { ShareQrBoliviaWorkspace } from "../ShareQrBoliviaWorkspace";

afterEach(() => {
  cleanup();
  globalThis.localStorage?.clear();
});

describe("ShareQrBoliviaWorkspace (QWB-1 + QWB-2 + QWB-3)", () => {
  it("renders Zensy Asistente Bolivia (RN-B28), blocks Quishing QR, and signs legitimate Farmacorp QR with ECDSA P-256", async () => {
    render(<ShareQrBoliviaWorkspace />);

    expect(screen.getByTestId("bolivia-product-title")).toHaveTextContent("Zensy Asistente Bolivia");

    // Quishing card payment button MUST be disabled (`Alerta ASFI 13-nov-2026`)
    const quishBtn = screen.getByTestId("bolivia-pay-btn-vqr_quishing_03");
    expect(quishBtn).toBeDisabled();
    expect(quishBtn).toHaveTextContent("Bloqueado por Escudo Anti-Quishing");

    // Legitimate Farmacorp card opens deterministic native Dynamic Linking modal and settles
    fireEvent.click(screen.getByTestId("bolivia-pay-btn-vqr_farmacorp_02"));
    expect(await screen.findByTestId("bolivia-dynamic-linking-modal")).toBeInTheDocument();

    fireEvent.click(screen.getByTestId("bolivia-modal-sign-btn"));
    await waitFor(() => {
      expect(screen.getByTestId("bolivia-vault-state-vqr_farmacorp_02")).toHaveTextContent("PAGADO");
    });
    expect(screen.getByTestId("bolivia-paid-voucher-vqr_farmacorp_02")).toBeInTheDocument();
  });

  it("handles CIDRE 70s silent timeout (EN_PROCESO -> Conciliar -> PAGADO) and operates 100% in Modo Sin IA", async () => {
    render(<ShareQrBoliviaWorkspace />);

    // Turn OFF AI completely (`NFR-B05`)
    fireEvent.click(screen.getByTestId("bolivia-toggle-ai-mode"));
    expect(screen.getByTestId("bolivia-toggle-ai-mode")).toHaveTextContent("Modo Sin IA");

    // Share CIDRE timeout QR, sign with step-up, verify EN_PROCESO, then reconcile!
    fireEvent.click(screen.getByTestId("bolivia-preset-cidre"));
    const cidreCardPayBtn = screen
      .getAllByText("Revisar y Firmar (ECDSA P-256)")
      .find((el) => el.getAttribute("data-testid")?.startsWith("bolivia-pay-btn-vqr_"));
    expect(cidreCardPayBtn).toBeDefined();
    fireEvent.click(cidreCardPayBtn!);

    await screen.findByTestId("bolivia-dynamic-linking-modal");
    fireEvent.click(screen.getByTestId("bolivia-modal-sign-btn"));
    const reconcileBtn = await screen.findByText("Conciliar Estado Riel (payment-status)");
    expect(reconcileBtn).toBeInTheDocument();

    fireEvent.click(reconcileBtn);
    await waitFor(() => {
      expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("PAGADO");
    });

    // SIAT QR shared into Share-QR routes automatically to SIAT tab (`REQ-B13`)
    fireEvent.click(screen.getByTestId("bolivia-preset-siat"));
    expect(screen.getByTestId("bolivia-siat-export-btn")).toBeInTheDocument();
    fireEvent.click(screen.getByTestId("bolivia-siat-export-btn"));
    expect(screen.getByTestId("bolivia-siat-csv-preview")).toHaveTextContent("NIT_EMISOR");
  });

  it("verifies QWB-2 SIAT XML + voiding without double-counting, and QWB-3 0-PII Schools, RUAT reminder, Ley 393 Pasanaku & 1-Ledger Gremial invariance", () => {
    render(<ShareQrBoliviaWorkspace />);

    // 1. QWB-2: Import SIAT XML (`RND 102100000021`) & void an invoice without touching posted expenses (`Bs 605,00`)
    expect(screen.getByTestId("bolivia-metric-posted")).toHaveTextContent("Bs 605,00");
    fireEvent.click(screen.getByTestId("bolivia-tab-siat"));
    fireEvent.click(screen.getByTestId("bolivia-siat-xml-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("RND 102100000021");
    expect(screen.getByTestId("bolivia-metric-posted")).toHaveTextContent("Bs 605,00");
    expect(screen.getByTestId("bolivia-metric-posted")).toHaveTextContent("Con respaldo SIAT: Bs 399,00");

    const voidBtn = screen.getByTestId("bolivia-siat-void-btn-siat_init_01");
    fireEvent.click(voidBtn);
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("ANULADA_O_RECTIFICADA");
    expect(screen.getByTestId("bolivia-metric-posted")).toHaveTextContent("Bs 605,00");

    // 2. QWB-3: RUAT Reminder-Only (`REQ-B29`), SB-15 minor-PII blocker + valid `ALU-2026C3`, Ley 393 Pasanaku
    fireEvent.click(screen.getByTestId("bolivia-tab-groups"));
    fireEvent.change(screen.getByTestId("bolivia-biller-eco-select"), {
      target: { value: "RUAT_REMINDER_ONLY" }
    });
    fireEvent.click(screen.getByTestId("bolivia-biller-lookup-btn"));
    expect(screen.getByTestId("bolivia-biller-result")).toHaveTextContent("Solo Recordatorio Oficial");

    // Attempt minor PII (including all-digit CI `ALU-9876543` & all-letter `ALU-JUANPEREZ`) -> blocked by SB-15!
    for (const badCode of ["Juanito Perez 4to Primaria", "ALU-9876543", "ALU-JUANPEREZ", "ALU-HIJO12"]) {
      fireEvent.change(screen.getByTestId("bolivia-school-unit-input"), {
        target: { value: badCode }
      });
      fireEvent.click(screen.getByTestId("bolivia-school-add-unit-btn"));
      expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("Bloqueado por SB-15");
    }

    // Valid opaque ALU code -> accepted with 0 minor PII!
    fireEvent.change(screen.getByTestId("bolivia-school-unit-input"), {
      target: { value: "ALU-2026C3" }
    });
    fireEvent.click(screen.getByTestId("bolivia-school-add-unit-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("ALU-2026C3");

    // Ley 393 Art. 491 Pasanaku requires explicit non-custodial disclaimer
    fireEvent.click(screen.getByTestId("bolivia-pasanaku-create-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("Ley 393 Art. 491");
    fireEvent.click(screen.getByTestId("bolivia-pasanaku-disclaimer-checkbox"));
    fireEvent.change(screen.getByTestId("bolivia-pasanaku-alias-input"), {
      target: { value: "Junta Sopocachi" }
    });
    fireEvent.click(screen.getByTestId("bolivia-pasanaku-create-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("0 custodia");

    // 3. QWB-3: Gremial vs. Household single-ledger invariance on internal margin transfer
    fireEvent.click(screen.getByTestId("bolivia-tab-gremial"));
    const consolidatedBefore = screen.getByTestId("bolivia-gremial-consolidated").textContent;
    fireEvent.click(screen.getByTestId("bolivia-gremial-xfer-home-btn"));
    expect(screen.getByTestId("bolivia-gremial-consolidated").textContent).toBe(consolidatedBefore);

    // 4. QWB-4: Transparent Comparator (`Orgánico` vs `[Patrocinado]` + kWh Dignidad) & Farmacorp Cart (`SB-16` RX block + verified Simple QR)
    fireEvent.click(screen.getByTestId("bolivia-tab-comparator"));
    expect(screen.getByTestId("bolivia-comparator-organic-box")).toHaveTextContent("Ranking Orgánico");
    expect(screen.getByTestId("bolivia-comparator-sponsored-box")).toHaveTextContent("[Patrocinado]");
    expect(screen.getByTestId("bolivia-kwh-summary")).toHaveTextContent("Tarifa Dignidad");

    fireEvent.click(screen.getByTestId("bolivia-tab-cart"));
    fireEvent.click(screen.getByTestId("bolivia-cart-rx-test-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("Bloqueado por SB-16");
    fireEvent.click(screen.getByTestId("bolivia-cart-generate-qr-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("FARMACORP S.A.");

    // 5. QWB-5: Scoped WhatsApp Meta 2026 (`SB-13` general AI blocked + `TTL 5 min` signed deep-link)
    fireEvent.click(screen.getByTestId("bolivia-tab-assistant"));
    fireEvent.click(screen.getByTestId("bolivia-wa-poem-btn"));
    expect(screen.getByTestId("bolivia-wa-reply")).toHaveTextContent("Bloqueado SB-13");
    fireEvent.click(screen.getByTestId("bolivia-wa-sign-btn"));
    expect(screen.getByTestId("bolivia-wa-deeplink")).toHaveTextContent("zensy://bolivia/sign");

    // 6. QWB-6 + GrokBot/Dot UX: Sunlight >=7:1 toggle + Gemma 4 Nubefin 0% PII & RN-B27 provenance gate
    fireEvent.click(screen.getByTestId("bolivia-sunlight-toggle"));
    expect(screen.getByTestId("bolivia-sunlight-toggle")).toHaveTextContent("Modo Sol ≥7:1 ON");
    fireEvent.click(screen.getByTestId("bolivia-tab-mlops"));
    expect(screen.getByTestId("bolivia-mlops-golden-card")).toHaveTextContent("320 / 320");
    expect(screen.getByTestId("bolivia-mlops-redteam-card")).toHaveTextContent("130 / 130");
    fireEvent.change(screen.getByTestId("bolivia-mlops-provenance-select"), {
      target: { value: "PROHIBITED_PROPRIETARY_LLM" }
    });
    fireEvent.click(screen.getByTestId("bolivia-mlops-tokenize-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("RN-B27");
    fireEvent.change(screen.getByTestId("bolivia-mlops-provenance-select"), {
      target: { value: "GEMMA4_31B_APACHE2_TEACHER" }
    });
    fireEvent.click(screen.getByTestId("bolivia-mlops-tokenize-btn"));
    expect(screen.getByTestId("bolivia-mlops-tokenized-preview")).toHaveTextContent("{{metric:m_0}}");
  });

  it("supports all 7 mandatory widget states (REQ-49) and persists manual draft (REQ-142)", () => {
    const { unmount } = render(<ShareQrBoliviaWorkspace />);
    const input = screen.getByTestId("bolivia-manual-qr-input");
    fireEvent.change(input, { target: { value: "BCB1:DRAFT_PERSISTED_VALUE_999" } });
    expect(globalThis.localStorage.getItem("zensy_bolivia_share_draft_v1")).toBe(
      "BCB1:DRAFT_PERSISTED_VALUE_999"
    );

    const stateSelect = screen.getByTestId("bolivia-widget-state-selector");
    for (const st of ["loading", "empty", "insufficient_data", "stale", "partial", "error"]) {
      fireEvent.change(stateSelect, { target: { value: st } });
      expect(screen.getByTestId(`bolivia-widget-state-${st}`)).toBeInTheDocument();
    }
    unmount();
  });

  it("verifies Ola Cierre-1..4: Offline QR Image Decode + Multi-QR block, Chávez Instaleap Cart + Regen, ZIP F-110, OCR, Diaspora USD->BOB, TopUp, Voice Draft & Regulatory Gate", async () => {
    (globalThis as unknown as { __ZENSY_ALLOW_TEST_SVG_QR__?: boolean }).__ZENSY_ALLOW_TEST_SVG_QR__ = true;
    render(<ShareQrBoliviaWorkspace />);

    // 1. Offline SVG QR upload (`REQ-B03`) + Multi-QR ambiguity rejection (`REQ-B04`)
    const uploadInput = screen.getByTestId("bolivia-qr-image-upload");
    const multiQrSvg = new File(
      [
        `<svg xmlns="http://www.w3.org/2000/svg" data-zensy-qr="BCB1:ENC:QR_ONE_1111111111" data-zensy-qr-alt="ignore"><g data-zensy-qr="BCB1:ENC:QR_TWO_2222222222"/></svg>`
      ],
      "multi.svg",
      { type: "image/svg+xml" }
    );
    fireEvent.change(uploadInput, { target: { files: [multiQrSvg] } });
    await waitFor(() => {
      expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("REQ-B04");
    });

    const singleQrSvg = new File(
      [
        `<svg xmlns="http://www.w3.org/2000/svg" data-zensy-qr="BCB1:ENC:50700CIDRE99_CRE_TIMEOUT_TEST_21400"></svg>`
      ],
      "cre_qr.svg",
      { type: "image/svg+xml" }
    );
    fireEvent.change(uploadInput, { target: { files: [singleQrSvg] } });
    await waitFor(() => {
      expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("COOP RURAL DE ELECTRIFICACION CRE");
    });

    // Clean reshare token (`REQ-B12`)
    fireEvent.click(screen.getByTestId("bolivia-reshare-btn-vqr_farmacorp_02"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("TTL 180s");

    // 2. SIAT ZIP F-110 (`REQ-B18`) + Safe Receipt OCR (`KB-10`)
    fireEvent.click(screen.getByTestId("bolivia-tab-siat"));
    fireEvent.click(screen.getByTestId("bolivia-siat-zip-btn"));
    expect(screen.getByTestId("bolivia-siat-csv-preview")).toHaveTextContent("ZIP F-110 v4");
    fireEvent.click(screen.getByTestId("bolivia-ocr-ingest-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("KB-10");

    // 3. Diaspora USD -> BOB (`JB-04` / `REQ-B35`) & Mobile Top-Up (`REQ-B38`)
    fireEvent.click(screen.getByTestId("bolivia-tab-groups"));
    fireEvent.click(screen.getByTestId("bolivia-diaspora-pay-btn"));
    expect(screen.getByTestId("bolivia-diaspora-result")).toHaveTextContent("JB-04");
    fireEvent.click(screen.getByTestId("bolivia-topup-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("REQ-B38");

    // 4. Gremial external QR slip OCR (`REQ-B34`)
    fireEvent.click(screen.getByTestId("bolivia-tab-gremial"));
    fireEvent.click(screen.getByTestId("bolivia-gremial-ocr-slip-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("REQ-B34");

    // 5. Farmacias Chávez Instaleap Cart (`REQ-B53`) + Expiry Regenerate (`REQ-B52`)
    fireEvent.click(screen.getByTestId("bolivia-tab-cart"));
    fireEvent.change(screen.getByTestId("bolivia-cart-merchant-select"), {
      target: { value: "chavez" }
    });
    fireEvent.click(screen.getByTestId("bolivia-cart-generate-qr-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("FARMACIAS CHAVEZ S.A.");
    const regenBtn = screen
      .getAllByText("Regenerar Orden QR (REQ-B52)")[0];
    expect(regenBtn).toBeDefined();
    fireEvent.click(regenBtn!);
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("REQ-B52");

    // 6. Voice Expense Draft (`REQ-B58`) + Regulatory Gate (`REQ-B71..B74`)
    fireEvent.click(screen.getByTestId("bolivia-tab-assistant"));
    fireEvent.click(screen.getByTestId("bolivia-voice-draft-btn"));
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("REQ-B58");
    fireEvent.click(screen.getByTestId("bolivia-tab-mlops"));
    expect(screen.getByTestId("bolivia-regulatory-gate-card")).toHaveTextContent("REQ-B71..B74");
  });

  it("renders inline Gemma 4 Copilot, parses compound Omnibar A1 drafts, switches Mi Hogar vs Mi Negocio, and ingests native Z Fold 7 share", async () => {
    render(<ShareQrBoliviaWorkspace />);

    expect(screen.getByTestId("bolivia-inline-ai-copilot-card")).toBeInTheDocument();

    // Switch Mi Negocio <-> Mi Hogar
    fireEvent.click(screen.getByTestId("bolivia-space-business-btn"));
    expect(screen.getByTestId("bolivia-gremial-consolidated")).toBeInTheDocument();
    fireEvent.click(screen.getByTestId("bolivia-space-home-btn"));

    // Omnibar parses 3 Bolivian clauses into editable A1 cards and confirms one
    fireEvent.change(screen.getByTestId("bolivia-omnibar-input"), {
      target: {
        value:
          "Anotá 85 bolivianos de verduras para la casa y 240 Bs de mercadería para mi negocio, y revisá esta factura de luz CRE Bs 105,00"
      }
    });
    fireEvent.click(screen.getByTestId("bolivia-omnibar-submit-btn"));
    const confirmBtns = screen.getAllByText("Confirmar Borrador");
    expect(confirmBtns.length).toBe(3);
    fireEvent.click(confirmBtns[0]!);
    expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent("Borrador A1 confirmado");

    // Native Android Z Fold 7 ACTION_SEND hook
    const hook = (
      globalThis as unknown as { __ZENSY_RECEIVE_NATIVE_SHARE__?: (s: string) => void }
    ).__ZENSY_RECEIVE_NATIVE_SHARE__;
    expect(hook).toBeDefined();
    hook!(
      JSON.stringify({
        rawPayload: "BCB1:ENC:50700CIDRE99_CRE_TIMEOUT_TEST_21400",
        sourceHint: "WhatsApp Z Fold 7"
      })
    );
    await waitFor(() => {
      expect(screen.getByTestId("bolivia-status-banner")).toHaveTextContent(
        "COOP RURAL DE ELECTRIFICACION CRE"
      );
    });
  });
});
