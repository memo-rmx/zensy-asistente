# Especificación Técnica y de Seguridad: Micro-Proxy `read-qr` de Solo Lectura (`Zero-Debit Isolation`)

- **Identificador de Arquitectura**: `ARCH-BO-MICROPROXY-RO-v1.0`
- **Puerto Hexagonal Asociado**: `KB-01` (`TesabizCidreQrPort.decryptQrReadOnly`)
- **Riesgo Transaccional / Movimiento de Fondos**: **`Bs 0,00` por diseño físico** (ausencia total de rutas, credenciales y código de pago/débito)
- **Frontera de Titularidad**: Desacoplamiento limpio entre la plataforma soberana del Asistente/IA (`app` + `bolivia-ai-service` + `Gemma 4`) y el conector de lectura del riel QR.

---

## 1. Problema Técnico que Resuelve

En el ecosistema boliviano (`$imple` / `QR BCB Bolivia`), la imagen o cadena de texto de un código QR bancario viaja **cifrada** bajo el estándar operativo interbancario. A diferencia de los QRs fiscales del `SIN/SIAT` (que son URLs públicas con `nit`, `cuf` y `numero`), **ninguna aplicación móvil puede conocer offline el nombre real del titular, banco destino (`codEIF`), cuenta ni importe** de un QR bancario recibido por WhatsApp sin consultar el endpoint de resolución `POST /api/read-qr`.

Para operar un **demo real en celular físico (`Samsung Galaxy Z Fold 7` / Android)** sin tocar cuentas, saldos ni flujos de pago de producción:
1. La app nativa independiente recibe cualquier QR compartido desde WhatsApp (`ACTION_SEND`) y extrae el `hashQR` en `< 50 ms` con `ML Kit` local.
2. Si el QR es una factura `SIAT` o un fixture sintético, se resuelve `100%` localmente.
3. Si el QR es un código bancario `$imple` cifrado real, el backend consulta el **Micro-Proxy `read-qr` de Solo Lectura**, obtiene el destinatario real para que el **Escudo Anti-Quishing** y el **Copiloto IA (`Gemma 4`)** lo evalúen en vivo, y mantiene cualquier botón de pago en **modo simulación local firmada por huella (`Bs 0,00` movidos)**.

---

## 2. Topología y Aislamiento Físico (`Zero-Debit Guarantee`)

```mermaid
sequenceDiagram
    autonumber
    participant WA as "WhatsApp (Z Fold 7)"
    participant APK as "App Independiente (StrongBox P-256)"
    participant API as "Cloud Run Privado (bolivia-ai-service)"
    participant MPX as "Micro-Proxy Solo-Lectura (Stateless)"
    participant RQR as "Upstream No-Prod / Conector read-qr"

    WA->>APK: ACTION_SEND (imagen/PDF QR)
    APK->>APK: ML Kit extrae rawQr offline (<50 ms) y borra temporal
    APK->>API: POST /api/bolivia/v1/share-qr + Firma Dispositivo P-256
    API->>MPX: POST /internal/v1/read-qr-only (OIDC Audience-Pinned + HMAC)
    Note over MPX: Unica ruta saliente compilada:<br/>POST /api/read-qr (pay-qr NO existe)
    MPX->>RQR: POST /api/read-qr { hashQR }
    RQR-->>MPX: QRProviderQRCobro (titular, codEIF, cuenta, importe)
    MPX->>MPX: Enmascara cuenta (****1234), 0 logs PII, 0 persistencia
    MPX-->>API: SanitizedReadQrDTO (trainingEligible=false)
    API-->>APK: Tarjeta Boveda Verificada + Analisis Copiloto Gemma 4
```

### Garantías Duras de No-Afectación a Producción
1. **Inexistencia física de `pay-qr` en el Micro-Proxy**: el código fuente y binario del micro-proxy compilan **un único cliente HTTP saliente con ruta fija constante `"/api/read-qr"`**. No existen métodos, DTOs ni variables de configuración para `pay-qr`, transferencias, reversas ni conciliaciones de débito.
2. **Separación de Credenciales y Entorno**:
   - El micro-proxy utiliza credenciales de servicio restringidas a lectura en entorno **Staging / Sandbox EIF** (o cuenta técnica sin fondos ni facultad de ordenación de pagos).
   - El backend del asistente nunca recibe las credenciales aguas arriba del riel; solo se comunica con el micro-proxy mediante **Cloud Run IAM (`roles/run.invoker`) + OIDC ID Token con `aud` fijo**.
3. **Aislamiento de Red y Contenedor**:
   - Contenedor `gcr.io/distroless/java21-debian12:nonroot` (`uid 65532`), sistema de archivos raíz de solo lectura (`read-only`), `0` volúmenes montados y `0` conexiones SQL.
   - Egress restringido exclusivamente al `HOST:443` del conector `read-qr` autorizado.

---

## 3. Controles de Seguridad, Cuotas y Privacidad (6 Capas)

| Capa | Control Obligatorio | Parámetro Exacto | Comportamiento ante Fallo (*Fail-Closed*) |
| :--- | :--- | :--- | :--- |
| **1. Dispositivo Autorizado** | *Allowlist* de `deviceKeyId` atestados (`Android StrongBox ECDSA P-256`) | Máx. `3` dispositivos de demo registrados por el titular | `HTTP 403 DEVICE_NOT_ALLOWLISTED_FOR_MICROPROXY` |
| **2. Ventana Anti-Replay** | Firma sobre `SHA-256(epochSec \|\| rawQrSha256 \|\| nonce)` | Desviación máxima `±60 s`, `nonce` único en caché TTL `120 s` | `HTTP 401 REPLAY_OR_CLOCK_SKEW_REJECTED` |
| **3. Rate Limit Estricto** | *Token Bucket* por `deviceKeyId` y global | `5 req/min` y `30 req/día` (evita uso masivo o enumeración) | `HTTP 429 MICROPROXY_DAILY_QUOTA_EXCEEDED` |
| **4. Timeout + Circuit Breaker** | Corte rápido para no degradar UX móvil | Connect `1.500 ms`, Read `3.500 ms`; abre tras `3` fallos por `60 s` | La Bóveda guarda el QR como `PENDIENTE_VERIFICACION_OFFLINE` |
| **5. Minimización PII (`Zero-Log`)** | Enmascaramiento en memoria antes de responder | `cuentaDestino` → `•••• 8877`; `ciDestinatario` enmascarado salvo NIT comercial público; `0` logs de payload | Logs solo emiten `qrHash12`, `status`, `latencyMs` |
| **6. Bloqueo MLOps (`SB-12`)** | Etiqueta inmutable en respuesta | `source="MICROPROXY_READ_ONLY"`, `trainingEligible=false` | `NubefinDatasetExporter` aborta si detecta una traza del micro-proxy |

---

## 4. Contrato JSON del Micro-Proxy (`POST /internal/v1/read-qr-only`)

### Solicitud Interna (`bolivia-ai-service` → `micro-proxy`)
```json
{
  "requestId": "mpx_9f21c8a4e012",
  "attestedDeviceKeyId": "zfold7_strongbox_p256_01",
  "rawQrPayload": "<ciphertext_qr_bcb_base64>",
  "rawQrSha256": "a4f09c82e1d74b11c08a9932f7e1b6c542098ab31c44d8f20193a7b6c5d4e3f2",
  "timestampEpochSec": 1795742400
}
```

### Respuesta Sanitizada (`micro-proxy` → `bolivia-ai-service`)
```json
{
  "requestId": "mpx_9f21c8a4e012",
  "resolved": true,
  "executionMode": "READ_ONLY_ZERO_DEBIT",
  "trainingEligible": false,
  "cobro": {
    "idQR": "QRC-88492011",
    "codMoneda": "BOB",
    "importeMinor": 8650,
    "glosa": "PEDIDO SUCURSAL EQUIPETROL",
    "codEIF": "BMSC",
    "cuentaDestinoMasked": "•••• 8877",
    "cuentaDestinoVerifyHash": "hmac256_91ab44c08f22e190",
    "titularDestino": "FARMACORP S.A.",
    "documentoMasked": "NIT 1028395027",
    "fechaVencimientoIso": "2026-11-27T23:59:59-04:00",
    "usoUnico": true
  }
}
```

> **Nota sobre `cuentaDestinoVerifyHash`**: en lugar de exponer o almacenar el número completo de cuenta bancaria en texto plano, el micro-proxy calcula `HMAC-SHA256(proxySecret, codEIF + ":" + cuentaDestino)` para que el `VerifiedMerchantRegistry` verifique al centavo y cuenta exacta si corresponde a un comercio oficial `4-ojos` (o detecte una rotación/sustitución de cuenta en un ataque de *quishing*) sin persistir jamás la cuenta completa.

---

## 5. Interruptor de Apagado Instantáneo (`Kill-Switch`) y Gobernanza Legal/IP

1. **Apagado en `< 1 s`**: cambiar `MICROPROXY_READ_QR_ENABLED=false` en el servicio Cloud Run desactiva inmediatamente las consultas externas sin romper el APK instalado en el `Galaxy Z Fold 7` (la app continúa operando con QRs `SIAT`, OCR de recibos, notas de voz y fixtures locales).
2. **Separación Limpia de Propiedad Intelectual**:
   - El **Asistente, la UI Adaptativa (`Cover + Foldable`), el Escudo Anti-Quishing, el Organizador `SIAT` y los modelos `Gemma 4`** operan bajo titularidad propia independiente y se comunican únicamente contra la interfaz abstracta `QrReadOnlyDecryptPort`.
   - Cuando la entidad operativa integre el producto en producción, simplemente inyecta su implementación productiva del puerto hexagonal sin reescribir una sola línea del motor ni transferir código propietario no incluido en el acuerdo.
