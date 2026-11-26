# Drop-In Integration Playbook — `Zensy Asistente Bolivia` (`QWB-0..QWB-6` · EN)

## 1. Scope & Architectural Boundary
This package delivers **9 deterministic Kotlin 2.0 modules**, the **`@zensy/share-qr-ui`** Dual-Shell frontend (`< 90 KB` gzip including React, `WCAG 2.2 AA`, `>= 7:1` Sunlight Mode), native **Capacitor 7.4 Android (`ACTION_SEND`) / iOS (`Share Extension <= 80 MB`)** receivers, and `1:1` QA Page Objects so **`Zensy Asistente Bolivia`** mounts cleanly onto existing rails with zero double-counting and zero custody drift.

> **Environment Note**: `BoliviaAiHttpBridgeServer` is strictly a loopback (`127.0.0.1`) single-user sandbox helper. Multi-tenant deployments expose only the authenticated gRPC server behind the corporate gateway.

## 2. Squad-by-Squad Drop-In Guide

### 2.1 Backend Core (`p2p-exchange.backend` + `payment-middleware` + `budget-planner`)
1. **Isolated SQL Schema (`Liquibase`)**:
   - Apply `services/bolivia-ai-service/src/main/resources/db/changelog/001-bolivia-ai-18-tables.sql` into dedicated schema `bolivia_ai` (`0` invasive foreign keys onto `public.*`).
2. **QR Rail Adapter (`QrRailResolutionAndPayPort`)**:
   - Bind `QRPaymentClient.kt` (`POST api/read-qr`, `POST api/pay-qr`, `POST api/payment-status`) mapping `QRProviderQRCobro` 1:1 to `ProviderDecryptedQrCobro` and preserving `50–70 s` `CIDRE/Tesabiz` idempotent reconciliation.
3. **Single-Count Bridge with `budget-planner`**:
   - `PENDIENTE` and `EN_PROCESO` Vault QRs count strictly toward `reservedCommitmentsMinor` and only settle into `postedExpensesMinor` upon provider-confirmed `PAGADO`.

### 2.2 Platform / SRE (`argocd-deploy-non-prod` & Envoy Gateway)
1. **Envoy `GRPCRoute` Method Cap (`<= 8` RPCs per service)**:
   - `packages/bolivia-contracts/src/main/proto/zensy/bolivia/v1/bolivia_ai.proto` exposes **5 consolidated gRPC services** (`<= 8` RPCs each).
2. **`NetworkPolicy` Alignment (Group A / Group B, including DNS)**:
   ```yaml
   apiVersion: networking.k8s.io/v1
   kind: NetworkPolicy
   metadata:
     name: bolivia-ai-service-egress
   spec:
     podSelector:
       matchLabels:
         app: bolivia-ai-service
     policyTypes: ["Ingress", "Egress"]
     ingress:
       - from:
           - namespaceSelector:
               matchLabels:
                 kubernetes.io/metadata.name: envoy-gateway-system
         ports:
           - protocol: TCP
             port: 9090
     egress:
       - to:
           - namespaceSelector:
               matchLabels:
                 kubernetes.io/metadata.name: kube-system
         ports:
           - protocol: UDP
             port: 53
           - protocol: TCP
             port: 53
       - to:
           - namespaceSelector:
               matchLabels:
                 kubernetes.io/metadata.name: payments
             podSelector:
               matchLabels:
                 app: payment-middleware
         ports:
           - protocol: TCP
             port: 8080
       - to:
           - namespaceSelector:
               matchLabels:
                 kubernetes.io/metadata.name: planner
             podSelector:
               matchLabels:
                 app: budget-planner-service
         ports:
           - protocol: TCP
             port: 9090
   ```

### 2.3 Mobile / Web (`p2p-exchange.frontend` Capacitor 7.4) & QA (`AutomatizacionZensy`)
1. **Android (`ZensyShareQrReceiverActivity.kt`)**: register `ACTION_SEND` (`singleTask`) writing encrypted private payloads before WebView mount (`0` gallery copies).
2. **iOS (`ZensyShareExtensionViewController.swift`)**: pure Swift extension using `CGImageSource` downsampling + `Vision` (`<= 80 MB` RAM) via shared `App Group`.
3. **QA Automation**: import `qa/selectors-bolivia-ai.json` and `qa/BoliviaShareQrAppiumPageObjects.java`.

### 2.4 Data / Sovereign MLOps (`QWB-6` · `Gemma 4` + `SB-12` + `SB-14`)
1. **Distillation Hygiene (`RN-B27` + `SB-12`)**: `SovereignGemma4DistillationAndEvalFactory` rejects restricted proprietary LLM outputs, WhatsApp messages, unconsented user traces (enforced against server consent records), and any residual `3+`-digit sequence after `{{metric:m_k}}` tokenization. Destination Hugging Face and Kaggle repositories must be verified `private=True`.
2. **`Shadow Mode` Promotion Gate**: `executeShadowSuiteAgainstCandidate` executes all `>= 300` distinct Golden cases (`>= 98%` required, `0` `NumberCheck` violations) and `>= 120` Adversarial vectors (`100%` block required) before permitting promotion.
3. **Coarse Zone Privacy (`SB-14`)**: `isSafeToPublishCoarseZoneAggregate` enforces macro-zone allowlisting, `k >= 50` users, `>= 5` merchants (`topMerchantShareBps <= 5000`), total suppression of health/school/tax categories, and suppression of `|Δ| < 50` cohort deltas across published periods.

## 3. Pre-Merge Verification Gate
```bash
./gradlew spotlessCheck check --no-daemon
npm run typecheck && npm test && npm run build && npx playwright test
```
