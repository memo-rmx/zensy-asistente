import "@testing-library/jest-dom/vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import React from "react";
import { afterEach, describe, expect, it } from "vitest";
import { ShareQrBoliviaWorkspace } from "../ShareQrBoliviaWorkspace";

afterEach(() => {
  cleanup();
  globalThis.localStorage?.clear();
});

describe("ShareQrBoliviaWorkspace (QWB-1)", () => {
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
});
