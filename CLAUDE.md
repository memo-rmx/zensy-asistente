# Zensy Asistente Bolivia — Private Lab Monorepo (`ZENSY-BIA-PRD-UNIFIED-v1.1`)

## 1. Mission & Confidentiality Boundary
- **Product Name (Public Copy `RN-B28`)**: **`Zensy Asistente Bolivia`** — never claim *"primera IA financiera boliviana"* in UI/marketing (`ASFI IAN` / `BNB` precedent).
- **Isolation**: Private CTO lab workspace (`zensy-ia-bolivia-lab`), 100% decoupled from `ZensyGlobal/budget-planner` until executive demonstration. Zero personal PII, zero plaintext secrets.
- **Jarvis Execution Policy**: When delegating generation or adversarial audits on Jarvis, use **`codex` CLI** (subscription/OAuth, **never** OpenAI HTTP API) and **`claude` (`Claude Code`) CLI** (subscription/OAuth, **never** Anthropic HTTP API).

## 2. Non-Negotiable Architecture & Regulatory Rules
1. **Encrypted Bolivian QR Reality (`RN-B02`)**: `$imple` / `QR BCB Bolivia` payloads are encrypted (`hashQR`). Stage 1 (`< 200 ms` p95 offline, `0` AI) extracts and hashes (`SHA-256`) the raw string via native `ML Kit` (Android) / `Apple Vision` `<= 80 MB` `App Group` (iOS) / `zxing-wasm` (Web). Stage 2 (`QrRailResolutionAndPayPort`) resolves `QRProviderQRCobro` (`idQR`, `importe`, `codMoneda`, `codEIF`, `cuentaDestino`, `titularDestino`, `ciDestinatario`, `fechaVencimiento`, `usoUnico`, `codigoLectura`) via `payment-middleware` (`Tesabiz/CIDRE` `POST api/read-qr`).
2. **Anti-Quishing Shield (`Alerta ASFI 13-nov-2026`, `REQ-B06`)**: Always surface bank-decrypted `titularDestino + ciDestinatario + codEIF + cuentaDestino` and cross-check against `4-eyes` `VerifiedMerchantRegistry` and known recipients before allowing payment authorization.
3. **6 Canonical Vault States (`REQ-B07`)**: `PENDIENTE`, `REQUIERE_REVISION`, `VENCIDO`, `EN_PROCESO`, `PAGADO` (strictly post-provider/ledger reconciliation), `ARCHIVADO`. Pending QRs are **Commitments**, never double-counted as settled expenses (`RN-B05`).
4. **Hardware `Dynamic Linking` (`ECDSA P-256`, `REQ-B21..23`)**: Every `A2-Gated` payment requires a non-exportable `ECDSA P-256` signature over `SHA-256(canonical_json({v, payerAccountId, idQR, qrRawSha256, importeMinor, codMoneda, codEIF, cuentaDestino, titularDestino, ciDestinatario, orderRef, serverNonce, expiresAtMs, deviceKeyId}))` rendered in a deterministic native confirmation view.
5. **100% AI-Off Resilience (`NFR-B05`)**: Vault, Anti-Quishing verification, SIAT `CUF` organizer, and `ECDSA P-256` payments MUST function `100%` deterministically when AI models are disabled or unreachable.
6. **ASFI / BCB / Ley 393 Red Lines**: Zero fund custody/pooling in *pasanakus* (`Ley 393 Art. 491` — calendar/notebook only); direct-to-beneficiary settlement in condo/school splits (`0` minor PII); single ledger for Merchant vs. Household views; zero health/prescription profiling.
7. **Integer Money & Accessibility**: Strictly `MoneyMinor(Long)` (`int64`, `0` `Double`/`Float`); solid opaque surfaces under money digits (`NFR-34`); `0` `WCAG 2.2 AA` Axe violations.
