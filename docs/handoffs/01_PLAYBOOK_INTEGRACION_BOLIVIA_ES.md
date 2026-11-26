# Playbook de Integración Drop-In — `Zensy Asistente Bolivia` (`QWB-0..QWB-6` · ES)

## 1. Propósito y Frontera Arquitectónica
Este paquete entrega los **9 módulos deterministas en Kotlin 2.0**, el paquete UI **`@zensy/share-qr-ui`** (`< 90 KB` gzip incluido React, `WCAG 2.2 AA`, `Modo Sol >= 7:1`), los receptores nativos **Capacitor 7.4 Android (`ACTION_SEND`) / iOS (`Share Extension <= 80 MB`)** y el contrato QA E2E sincronizado `1:1` para conectar **`Zensy Asistente Bolivia`** sobre los rieles existentes sin duplicar lógica ni alterar el ledger central.

> **Nota de entorno**: `BoliviaAiHttpBridgeServer` es exclusivamente un puente local de sandbox (`127.0.0.1`). En entornos multiusuario se expone únicamente el servidor gRPC autenticado por sesión/tenant detrás del gateway corporativo.

## 2. Integración por Escuadra Técnica

### 2.1 Backend Core (`p2p-exchange.backend` + `payment-middleware` + `budget-planner`)
1. **Esquema SQL Aislado (`Liquibase`)**:
   - Ejecutar `services/bolivia-ai-service/src/main/resources/db/changelog/001-bolivia-ai-18-tables.sql` sobre el esquema dedicado `bolivia_ai` (cero llaves foráneas invasivas sobre `public.*`).
2. **Adaptador de Riel QR (`QrRailResolutionAndPayPort`)**:
   - Conectar `QRPaymentClient.kt` (`POST api/read-qr`, `POST api/pay-qr`, `POST api/payment-status`) mapeando `QRProviderQRCobro` 1:1 a `ProviderDecryptedQrCobro`.
   - Mantener la ventana de reconciliación idempotente ante silencios de red (`50–70 s` en `CIDRE/Tesabiz`) antes de habilitar cualquier reintento.
3. **Puente de Conteo Único con `budget-planner`**:
   - Los QRs en `PENDIENTE` / `EN_PROCESO` se proyectan únicamente como `reservedCommitmentsMinor`; solo transicionan a `postedExpensesMinor` tras confirmación final `PAGADO` (`0` doble asiento).

### 2.2 Plataforma / SRE (`argocd-deploy-non-prod` & Envoy Gateway)
1. **Límite de Rutas `GRPCRoute` (`<= 8` métodos por servicio)**:
   - `packages/bolivia-contracts/src/main/proto/zensy/bolivia/v1/bolivia_ai.proto` consolida el dominio en **5 servicios gRPC** (`UniversalQrAndVaultService` `8`, `SiatAndRcIvaOrganizerService` `5`, `HardwareAuthAndGroupConciliationService` `8`, `BoliviaComparatorAndAssistedCartService` `7`, `BoliviaAssistantAndGovernanceService` `6`).
2. **Alineación con `NetworkPolicies` (Grupo A / Grupo B, incluyendo DNS)**:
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

### 2.3 App Móvil / Web (`p2p-exchange.frontend` Capacitor 7.4) & QA (`AutomatizacionZensy`)
1. **Android (`ZensyShareQrReceiverActivity.kt`)**: registrar `ACTION_SEND` con `launchMode="singleTask"`, persistiendo en `filesDir` cifrado antes de montar el WebView (`0` copias en Galería).
2. **iOS (`ZensyShareExtensionViewController.swift`)**: target nativo con `CGImageSourceCreateThumbnailAtIndex` + `VNDetectBarcodesRequest` (`<= 80 MB` RAM) sobre `App Group`.
3. **Contrato QA E2E**: importar `qa/selectors-bolivia-ai.json` y `qa/BoliviaShareQrAppiumPageObjects.java`.

### 2.4 Data / MLOps Soberano (`QWB-6` · `Gemma 4` + `SB-12` + `SB-14`)
1. **Higiene de Destilación (`RN-B27` + `SB-12`)**: `SovereignGemma4DistillationAndEvalFactory` rechaza *fail-closed* trazas de modelos propietarios restringidos, mensajes de WhatsApp, trazas sin consentimiento explícito registrado en servidor y cualquier residuo de `3+` dígitos tras tokenizar `{{metric:m_k}}`. Los repositorios en Hugging Face y Kaggle deben verificarse como `private=True` antes de subir artefactos.
2. **Compuerta `Shadow Mode`**: ningún adaptador `Gemma 4` sale de `Shadow Mode` sin ejecutar las suites completas (`>= 300` Golden con `>= 98%` exactitud, `100%` bloqueo en `>= 120` vectores adversariales y `0` violaciones `NumberCheck`).
3. **Privacidad Zonal (`SB-14`)**: `isSafeToPublishCoarseZoneAggregate` exige macro-zona en lista blanca, `k >= 50` usuarios, `>= 5` comercios (`topMerchantShareBps <= 5000`), supresión total de salud/colegios/tributos y bloqueo de diferencias `|Δ| < 50` entre periodos publicados.

## 3. Verificación Rápida Pre-Merge
```bash
./gradlew spotlessCheck check --no-daemon
npm run typecheck && npm test && npm run build && npx playwright test
```
