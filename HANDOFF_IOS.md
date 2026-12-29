# Zensy Asistente — IA Boliviana: Documento Maestro de Handoff para App Nativa SwiftUI (iOS & iPadOS)

> **Propósito de este documento:** Entregar el contexto completo, exhaustivo y sin omisiones del proyecto **"Zensy Asistente — IA Boliviana"** (visión de producto, todas las decisiones tomadas en conversación, arquitectura y stack real, prompts exactos verbatim, modelos, voz en vivo, 24 herramientas + 3 tools de llamada, contrato HTTP/WebSocket/criptográfico completo, tokens de diseño Appetite UI 2.6 + SwiftUI y roadmap) para construir una **app standalone 100% nativa en SwiftUI para iPhone (iOS) y iPad (iPadOS)** en otra Mac.
>
> **Última versión desplegada en Cloud Run:** `v40-zensy-live-fx-service-zero-deprecated-tc` (revisión `zensy-bolivia-sandbox-00042-5lq`)  
> **URL Producción/Sandbox actual:** `https://zensy-bolivia-sandbox-694286479053.us-central1.run.app`  
> **Compañeros Cloud Run:**
> - Micro-Proxy QR Solo Lectura: `https://zensy-bolivia-readqr-microproxy-694286479053.us-central1.run.app`
> - Servicio Tipo de Cambio Vivo (CFO Trading Desk): `https://zensy-cfo-trading-desk-api-694286479053.us-central1.run.app/api/v1/health`

---

## Tabla de Contenidos

1. [Visión, Identidad ("IA Boliviana") y Bitácora Completa de Decisiones de Producto](#1-visión-identidad-ia-boliviana-y-bitácora-completa-de-decisiones-de-producto)
2. [Arquitectura y Stack Actual (Vivo vs. Simulado vs. Pendiente)](#2-arquitectura-y-stack-actual-vivo-vs-simulado-vs-pendiente)
3. [IA, Prompts Exactos (Verbatim), Modelos, Voz (STT/TTS/ConvAI), Herramientas y Fuentes de Datos](#3-ia-prompts-exactos-verbatim-modelos-voz-sttttsconvai-herramientas-y-fuentes-de-datos)
4. [Contrato Completo de API / Backend y Guía Nativa SwiftUI](#4-contrato-completo-de-api--backend-y-guía-nativa-swiftui)
5. [Diseño, UI/UX, Paleta Appetite UI 2.6, Assets y Mapeo a iPhone & iPadOS](#5-diseño-uiux-paleta-appetite-ui-26-assets-y-mapeo-a-iphone--ipados)
6. [Roadmap, Pendientes de Producción y Guía de Arranque en la Mac](#6-roadmap-pendientes-de-producción-y-guía-de-arranque-en-la-mac)

---

## 1. Visión, Identidad ("IA Boliviana") y Bitácora Completa de Decisiones de Producto

### 1.1 Qué es Zensy Asistente
**Zensy Asistente** es el **Copiloto Integral del Hogar, Compras, Estilo de Vida y Finanzas Cotidianas en Bolivia**, concebido inicialmente como un laboratorio dentro del ecosistema Zensy y evolucionado hacia un producto standalone listo para **iPhone y iPadOS nativo en SwiftUI** (con capacidad de operar como app independiente y, además, conectarse vía OAuth 2.1 / SSO con la cuenta y billetera Zensy del usuario para ver saldos en `BOB` y `USD` y pagar directamente con firma biométrica hardware).

A diferencia de un chatbot genérico, **Zensy Asistente combina IA multimodal (texto, voz, llamada telefónica en vivo y fotografía en alta definición) con un motor 100% determinístico en Kotlin** que consulta catálogos públicos reales de comercios bolivianos, normaliza unidades de medida, compara precios efectivos con descuentos bancarios/clubes, aplica el crédito fiscal SIAT del 13% (Formulario 110), verifica QRs bancarios bolivianos (`QR $imple` BCB) contra quishing/suplantación y jamás deja que un LLM haga aritmética financiera.

### 1.2 Personalidad e Identidad ("IA Boliviana")
- **Tono y voz:** Español boliviano natural, cálido, respetuoso, ejecutivo y ultra claro. Jamás suena robótico, corporativo frío ni sobrecargado de "IA slop".
- **Vocabulario y contexto local de Bolivia (ciudades soportadas: `SCZ` Santa Cruz, `LPZ` La Paz, `CBBA` Cochabamba, `TJA` Tarija, `CHQ` Sucre/Chuquisaca, `ORU` Oruro, `PTS` Potosí, `BNI` Beni, `PND` Pando):**
  - Moneda principal: **Bolivianos (`Bs`)** con formato boliviano `Bs 1.234,50` (punto para miles, coma para centavos), respaldado internamente en centavos enteros `Long` (`MoneyMinor`, 100 centavos = Bs 1,00) y convertido sin pérdida a micros `10^-6` de Zensy Forge (`ForgeMoneyScaleConverter`).
  - **Tipo de cambio:** **PROHIBIDO** usar el tipo de cambio oficial antiguo de `6.96`. Toda conversión `USD <-> BOB` (perfumes Cosmet en USD, cotizaciones de remesas/diáspora, pago con saldo USD Zensy, Hipervales desde el exterior) usa obligatoriamente `ZensyLiveFxRateService` conectado en vivo al servicio de Trading Desk de Zensy (`fx_rate_bob_per_usd`, actualmente ~`11.68` Bs/USD) con respaldo oficial del CSV del BCB (`;TCO;`) y guardia fail-closed que rechaza cualquier valor `<= 8.00` o `>= 25.00`.
  - Modismos y realidades locales: `feria` / `mercado zonal` con nombre real por ciudad (`Mercado Abasto / Mutualista` en SCZ, `Mercado Rodríguez` en LPZ, `La Cancha · Calatayud` en CBBA, `Mercado Campesino` en TJA/CHQ, `Mercado Campero / Kantuta` en ORU), `vaquita` (división exacta de gastos entre amigos sin custodia ASFI), `pasanaku`, `churrasco`, `amigo secreto`, `quincena`, `pensión / almuerzo de oficina`, `pollería`, `moto propia / delivery directo por WhatsApp`, `sifón / plomero / térmico saltado`, `Factura SIAT / Formulario 110 / crédito fiscal RC-IVA 13%`, `Tarifa Dignidad eléctrica (<= 70 kWh)`, `QR $imple BCB`, `Hipervale` (vale digital de Hipermaxi), `Farmaclub`, `BMSC` (-10%), `BNB` (-12%).
- **Público objetivo y Regla de Oro UX ("Un señor de 50 años no se pierde" + "0 IA Slop"):**
  1. **Cero rechazos estrechos:** En la conversación detectamos que al pedir *"ármame un menú familiar para una semana, familia de 4, presupuesto 1500 bolivianos"*, el bot respondió *"soy una IA financiera"*. Se definió que **Zensy es un Copiloto Integral del Hogar y Finanzas Cotidianas**: resuelve compras, menús familiares, farmacias, perfumes, decoración de sala, amigo secreto, reparaciones del hogar, delivery, licorerías zonales, Hipervales, impuestos SIAT y pagos QR. Solo redirige con cortesía temas 100% ajenos (poemas, código Python, tareas escolares) vía `SCOPE_GUIDANCE` (`SB-13`).
  2. **Cero "IA Slop":** Jamás mostrar asteriscos `**markdown**` crudos en texto plano, jamás llenar títulos o botones de emojis decorativos repetitivos (`🔄📈🛡️🥤🛵`), jamás exponer códigos internos (`SB-16`, `RN-B28`, `A0/A1/A2`, `store=false`, `determinístico`) al usuario final en la UI.
  3. **Claridad absoluta para cualquier edad:** Botones con verbos claros (*"Armar Mi Lista Definitiva"*, *"Ver en Cosmet"*, *"Pagar con Zensy"*), continuaciones sugeridas ancladas a los productos reales de la charla (nunca chips genéricos ni botones muertos), y explicaciones de 2–3 frases directas sin párrafos densos.
  4. **Cero aritmética en el LLM:** Todos los totales, subtotales, precios por litro/kilo, ahorros, crédito SIAT 13%, cuotas de vaquita, knapsack de Hipervales y márgenes de presupuesto se calculan exclusivamente en código determinístico (`Long` centavos / `BigDecimal HALF_EVEN`).

### 1.3 Bitácora Completa de Todas las Decisiones de Producto Tomadas en Este Chat

| # | Decisión / Hito del Chat | Regla Implementada y Qué Debe Preservar la App iOS/iPadOS |
|---|---|---|
| **D1** | **Regla de Gentileza ("Consumidor Más") en Webs de Comercios** | Nunca scrapear indiscriminadamente ni generar falsos positivos en la telemetría de comercios bolivianos. Todo adaptador web en vivo cumple: `<= 6 req/min` por tienda, caché en memoria `30–60 min`, circuit breaker de `10 min` ante `429/5xx`, límite `512 KB` por respuesta, `User-Agent` estándar y consulta bajo demanda. |
| **D2** | **Transparencia Total en Farmacias (Caso Aspirina en Farmacias Chávez)** | Si un producto OTC aparece públicamente en la web de Farmacorp o Farmacias Chávez (ej. Aspirina, Ibuprofeno, Bloqueador Solar), **debe aparecer** en la app. Solo se bloquean medicamentos controlados / antibióticos bajo receta médica retenida (`RX_RESTRICTED_KEYWORDS`, regla clínica `SB-16`), informándolo siempre de forma explícita. Nunca ocultar productos unilateralmente. |
| **D3** | **5 Supermercados + 2 Farmacias + Ruteo Cruzado Autónomo** | Supermercados: **Hipermaxi**, **Fidalga**, **IC Norte**, **Amarket** y **PedidosYa Market**. Farmacias: **Farmacorp** y **Farmacias Chávez**. Si el usuario dicta por voz o texto *"quiero comprar 4 coca colas, 3 pepsi black y 1 ibuprofeno"*, el asistente decide solo la ruta (`SUPERMERCADOS`, `FARMACIAS` o `HIBRIDO_CRUZADO`) y entrega la comparativa + carrito listo. |
| **D4** | **Transparencia en PedidosYa Market (5to Supermercado)** | PedidosYa Market está integrado tanto en la pantalla principal de Súpers como en el Copiloto. Como dark-store de conveniencia (25–35 min), sus precios suelen ser más altos que góndola tradicional: la UI lo muestra en la comparativa con aviso transparente de conveniencia y **compara totales de tienda estrictamente sobre el mismo conjunto de ítems cubiertos** para evitar distorsiones. |
| **D5** | **Armonización de Unidades de Medida Cross-Merchant (`v37`)** | `UnitPriceNormalizer` unifica comparaciones entre tiendas a `Bs/L`, `Bs/kg`, `Bs/100 ml`, `Bs/100 g` o `Bs/unid.`, entiende el modismo boliviano `X 2 Lt` (= 1 botella de 2 litros, no multipack), escala cajas/blísteres por concentración real (`100 mg` vs `500 mg`), y bloquea falsos positivos (sobres en polvo vs. botellas líquidas, sueros IV vs. bebidas, toallas húmedas vs. papel higiénico). |
| **D6** | **Selección Interactiva ("Mi Lista Definitiva") + Permalinks Verificados (`v38`)** | Ningún ítem queda "en el limbo": el usuario puede marcar/desmarcar checkboxes, ajustar cantidades con steppers `+/-`, cambiar de tienda por ítem o elegir 1 sola tienda vs. carrito dividido (máx. 2 tiendas) generando **"Mi Lista Definitiva"**. **Cada producto e ingrediente lleva su permalink HTTPS real** al producto o búsqueda verificada del comercio para revisar precio/stock en 1 toque. |
| **D7** | **Menú Familiar Semanal + Mercados Zonales Nombrados + Delivery Cenas** | Al pedir un menú (ej. 7 días, 4 personas, Bs 1.500), Zensy arma el calendario desayuno/almuerzo/cena, nombra el mercado zonal real de la ciudad aclarando que es precio estimado de feria (`-24%` a `-28%` en frescos vs. súper), ofrece modo **`100% Supermercado`** (cero mercado/feria si el usuario pide *"solo supermercado"*), soporta **`Usar toda la plata`** (empaqueta determinísticamente al `96%–100%` del presupuesto), respeta exclusiones (`sin cerdo`, `sin lactosa`, `sin azúcar`) e integra cenas viernes/sábado comparando **PedidosYa vs. Yango**. |
| **D8** | **WOW Hipervale Digital Zero-App (Vales Hipermaxi)** | Optimizador knapsack para exprimir el `100%` del vale sin desperdiciar saldo, emisión con código de barras **Code 128B** vectorial, **Modo Caja** a brillo máximo en pantalla, link web firmado zero-app para enviar por WhatsApp a un familiar (no necesita instalar la app), serie programada de 4 vales semanales para remesas familiares, y verificador Anti-Quishing del QR de diferencia en caja + crédito fiscal SIAT 13% sobre el 100% de la factura. |
| **D9** | **Lifestyle & Visual Concierge (Casaideas · Cosmet · Multicenter · Dismac) (`v39`)** | El usuario sube una foto de un perfume o de su sala (o describe gustos para **Amigo Secreto** con monto tope). La carga de foto es **en 2 pasos** (previsualización + chips contextuales; nunca se envía sola sin contexto). La imagen se normaliza a máx. `1280px` JPEG antes de enviarla a Visión `detail: "high"`. Lee marca y etiqueta exactas del perfume o muebles/colores/luz reales de la sala, consulta adaptadores en vivo gentiles (**Cosmet** AJAX USD->BOB con TC vivo, **Multicenter** VTEX `/p`, **Casaideas** por ciudad `storeid`, **Dismac** GraphQL), rankea #1 el frasco exacto si hay stock y genera permalinks directos 100% funcionales. En Amigo Secreto, los combos **jamás exceden el presupuesto** y muestran el vuelto restante. |
| **D10** | **Verticales Locales Bolivianas (`A3`, `C1`, `C2`, `C3`)** | **`A3` Reparación del Hogar con Foto:** diagnostica fuga de sifón/tablero eléctrico/A/C/cerradura -> repuestos reales (Multicenter, Ferrotodo, elgenioX) + envío compartido `egXTurbo` (Bs 12) + técnico verificado tarifa plana `egXservicios`. **`C1` Delivery WhatsApp 0% Comisión + Escudo QR:** compara pedir al WhatsApp directo del restaurante (moto propia o mostrador + Yango Moto) vs. +22% en apps agregadoras, con verificación Anti-Quishing del QR Simple. **`C2` Pensión / Almuerzo de Oficina:** consolida pedidos en tabla para cocina, desbloquea envío gratis desde 5 personas, calcula Vaquita sin custodia ASFI y 1 solo QR. **`C3` Radar Zonal de Bebidas & Licorerías:** considera polígono/barrio (ej. Equipetrol vs. Urubó), hora nocturna `> 22:30` (cierre de súpers), frío listo vs. góndola + hielo, Ley N° 259 (+18) y escudo Anti-Quishing contra QRs falsos en redes sociales. |
| **D11** | **Acceso Hermético `/directorio`, Voz en Vivo ElevenLabs y Salas Compartidas** | Acceso protegido con Google SSO corporativo `@9corps.com`. `/directorio` fija cookie HttpOnly HMAC (`board_lock`) que impide salir a otras rutas/herramientas de desarrollo. Incluye guion de 11 actos + catálogo de **100 ideas prácticas** por categoría, **llamada telefónica en vivo full-duplex** (ElevenLabs ConvAI, voces `Alma`/`Cristina`/`Marcus`) sincronizada con las tarjetas de la pantalla que **cuelga sola** al despedirse (`finalizar_llamada_zensy`), y **Salas Compartidas** (`?sala=dir-...`) donde varios ejecutivos `@9corps.com` ven en vivo los mismos resultados, votan combos y hacen Vaquita en 1 toque. |
| **D12** | **Memoria Holística Multiturno en Voz y Chat** | Si el usuario primero pidió *"menú para 4 personas con 1500 Bs"* y luego dice *"solo supermercado"* o *"usa toda la plata que te pedí"*, el motor preserva el estado activo (`UserConversationState` + historial reciente + prompt holístico en ElevenLabs) para **no perder restricciones ni volver a mostrar mercado/feria**. |
| **D13** | **Fase 1 y Fase 2 — Conexión con Zensy App / Standalone Pay** | Integración OAuth 2.1 con cuenta Zensy, saldos BOB y USD en micros `10^-6` <-> centavos `10^-2`, hoja **"Pagar con Zensy"** con 3 rieles (`ZENSY_BOB`, `ZENSY_USD_FX` a TC vivo, `EXTERNAL_BANK_QR`) + firma hardware ECDSA P-256 (`secp256r1`) + acreditación SIAT 13% + B2B outbox & webhooks + verificación SIAT online + jobs programados WhatsApp. |
| **D14** | **Tipo de Cambio Vivo (`v40` — Cero `6.96`)** | Eliminación total del TC fijo `6.96` en todo el repo. `ZensyLiveFxRateService` consume `zensy-cfo-trading-desk-api` (`11.68` Bs/USD) con fallback BCB `;TCO;` CSV, caché 5 min y endpoint propio `GET /api/bolivia/v1/fx/current`. |
| **D15** | **UI Paralela Limpia + Appetite UI 2.6 Liquid Glass** | Se creó pantalla conversacional independiente (`/asistente`) + modo ejecutivo (`/directorio`) separadas del laboratorio de pruebas (`/lab`), aplicando **Appetite UI 2.6** comprado por el usuario (rebrandeado a Zensy Magenta `#C80053` / `#D4005A`, Liquid Glass en iOS, Material 3 sin glass en Android, Modo Sol `>= 7:1`, y tokens nativos `AppetiteTokens.swift` ya generados). |
| **D16** | **Soberanía Local con Gemma 4 (`Nubefin v1` & MLOps v2)** | Contrato formal `docs/nubefin-contrato-v1.md` y playbook `docs/PLAYBOOK_FINETUNING_GEMMA4_BOLIVIA.md` para fine-tunear `google/gemma-4-e4b-it` (QLoRA + DPO en Kaggle T4 / Colab) con 24.000 muestras SFT + 4.000 pares DPO + 500 holdout `v17`, prohibiendo cifras literales (`{{metric:...}}`) y marcando datos externos con `<untrusted_content>`. Mientras concluye el entrenamiento, los modelos frontera (OpenAI/Claude/Gemini) ejecutan el mismo contrato. |

---

## 2. Arquitectura y Stack Actual (Vivo vs. Simulado vs. Pendiente)

### 2.1 Diagrama de Arquitectura Actual y Objetivo iOS/iPadOS

```mermaid
flowchart LR
  subgraph Clients["Clientes (Web actual + Nueva App Nativa SwiftUI)"]
    Web["Web React 18 + Vite<br/>Appetite UI 2.6 Glass"]
    iOS["NUEVO: App Nativa SwiftUI<br/>iPhone + iPadOS (iOS 18/26)<br/>Secure Enclave P-256 + Vision + AVAudioEngine"]
  end

  subgraph Backend["Backend Unificado (Cloud Run: zensy-bolivia-sandbox · Kotlin 2.0 / JVM 21)"]
    HTTP["BoliviaAiHttpBridgeServer<br/>com.sun.net.httpserver (~100 endpoints REST)"]
    Conv["BoliviaAgenticConversationAndBlocksEngine<br/>Memoria multiturno + Menú + Vaquita + SIAT"]
    Shop["BoliviaAgenticShoppingAndHipervaleEngine<br/>5 Súpers + 2 Farmacias + Hipervale + LLM Brain"]
    Life["BoliviaLifestyleVisualAndGiftConciergeEngine<br/>Perfumes · Salas · Amigo Secreto"]
    Local["BoliviaLocalMarketVerticalsEngine<br/>A3 egXservicios · C1 WA 0% · C2 Pensión · C3 Bebidas"]
    Voice["BoliviaElevenLabsAndSharedRoomsEngine<br/>ConvAI Full-Duplex · TTS Flash v2.5 · Salas"]
    P12["BoliviaPhase1And2ProductionIntegrationEngine<br/>Zensy Wallet · P-256 Checkout · B2B Outbox · SIAT"]
    FX["ZensyLiveFxRateService<br/>TC Flexible Vivo (NUNCA 6.96)"]
    Crypto["P256DynamicLinkingEngine + AES-256-GCM Vault"]
    DB[("H2-PG / PostgreSQL<br/>Exposed 0.57 + Liquibase 001..004")]
  end

  subgraph External["Servicios Externos & Catálogos Gentiles"]
    AI["OpenAI (store=false) · Claude · Gemini 2.5 Flash"]
    EL["ElevenLabs ConvAI WebSocket + Flash v2.5 TTS"]
    Merch["14+ Comercios Bolivia (Gentil <=6 req/m)<br/>Hipermaxi · Fidalga · IC Norte · Amarket · PedidosYa Mkt<br/>Farmacorp · Chávez · Cosmet · Multicenter · Casaideas · Dismac"]
    ZFX["zensy-cfo-trading-desk-api<br/>+ BCB ;TCO; CSV"]
    Mpx["zensy-bolivia-readqr-microproxy<br/>(Read-Only QR, 0 pagos)"]
    FB["Firebase Auth Google SSO (@9corps.com)"]
  end

  Web --> HTTP
  iOS --> HTTP
  iOS <-->|WSS PCM16 16kHz| EL
  HTTP --> Conv & Shop & Life & Local & Voice & P12
  Shop & Life & P12 --> FX --> ZFX
  Shop & Life & Local --> AI
  Shop & Life --> Merch
  Voice --> EL
  P12 --> Crypto & DB
  HTTP --> Mpx & FB
```

### 2.2 Estructura del Monorepo
- `services/bolivia-ai-service/` — Servidor principal Kotlin 2.0 + JVM 21 (`BoliviaAiHttpBridgeServer.kt`, `BoliviaAiWorkspaceService.kt`, `BoliviaAgenticConversationAndBlocksEngine.kt`, `BoliviaAgenticShoppingAndHipervaleEngine.kt`, `BoliviaLifestyleVisualAndGiftConciergeEngine.kt`, `BoliviaLocalMarketVerticalsEngine.kt`, `BoliviaElevenLabsAndSharedRoomsEngine.kt`, `BoliviaPhase1And2ProductionIntegrationEngine.kt`, `BoliviaOperationalAuthBillingLegalEngine.kt`, `BoliviaMultimodalAndLiveMarketsAdapter.kt`, `BoliviaTriRouterToolsOcrVoiceAndDiaspora.kt`, `BoliviaDualFlywheelAndReadOnlyMicroProxy.kt`, `ZensyLiveFxRateService.kt`, `CorpGoogleSsoVerifier.kt`).
- `packages/bolivia-ports/` — Contratos de dominio (`MoneyMinor`, `BoliviaCityCode`, `VaultQrItem`, `DynamicLinkingPayload`, `AntiQuishingLevel`, puertos hexagonales).
- `packages/bolivia-engine/` — Reglas de negocio determinísticas (`Sha256Hex`, `UntrustedTextSanitizer`, motor contable Single-Count, SIAT F-110 13%, verificación 4-ojos).
- `packages/p256-dynamic-linking/` — Motor criptográfico ECDSA P-256 (`secp256r1`) y AES-256-GCM Envelope (`P256DynamicLinkingEngine.kt`).
- `packages/bolivia-mlops/` — Empaquetador y oráculo soberano para Gemma 4 (`SovereignOracleV2Cli.kt`, `LocalGemma4OpenAiCompatAdapter.kt`).
- `packages/share-qr-ui/` — UI web React 18 + Appetite UI 2.6 (`ZensyAgenticChatScreen.tsx`, `BoardDirectorioApp.tsx`, `ZensyLiveCallModal.tsx`, `SharedRoomPanel.tsx`, `InteractiveShoppingListCard.tsx`, `LifestyleConciergeCard.tsx`, `LocalMarketVerticalCards.tsx`, `HipervaleWowModal.tsx`, `ZensyPayCheckoutSheet.tsx`, `appetite/*`).
- `apps/ia-bolivia-sandbox/` — App shell Vite (`main.tsx`, `CorpGoogleAuthGate.tsx`, fuentes `Inter` / `Inter Display`, fotos demo).
- `design-system/appetite/` — Tokens oficiales Appetite UI 2.6 incluyendo **`native-tokens/AppetiteTokens.swift`** (1.479 líneas listas para Xcode!), `tokens.light.json`, `tokens.dark.json`, `design.md`, `recipes.md` y 114 specs JSON de componentes.
- `mobile/capacitor-share-qr/ios/` — **`ZensyShareExtensionViewController.swift`**: Share Extension 100% Swift nativo (0 WebView, `<= 80 MB` RAM, Apple Vision QR, App Group `group.com.zensy.bolivia.vault` y `ZensySecureEnclaveTransactionSigner`).
- `docs/` — `nubefin-contrato-v1.md`, `PLAYBOOK_FINETUNING_GEMMA4_BOLIVIA.md`, `TUTORIAL_GUION_PASO_A_PASO_IA_BOLIVIA.pdf`, docs legales Bolivia, arquitectura Micro-Proxy y playbooks de integración.
- `mlops/` — Bundles v1 y v2 verificados (24.000 SFT + 4.000 DPO + 500 holdout `v17`), notebooks Kaggle T4 y `scripts/verify_mlops_bundle.py`.
- `video-directorio-zensy/` — Proyecto HyperFrames del video ejecutivo para directorio (composiciones HTML + locuciones WAV + scripts de captura).

### 2.3 Esquema de Base de Datos (Migraciones Liquibase en `services/bolivia-ai-service/src/main/resources/db/changelog/`)
Las 4 migraciones se aplican automáticamente al iniciar (compatibles con **PostgreSQL / Cloud SQL** y **H2 en modo PostgreSQL**):
1. `001-bolivia-ai-18-tables.sql`: 18 tablas núcleo — bóveda QR cifrada AES-256-GCM (`qr_vault_item`), libro SIAT F-110 (`siat_invoice_ledger`), comercios verificados 4-ojos (`verified_merchant_4eyes`), llaves hardware P-256 (`enrolled_device_key`), retos de enlace dinámico (`dynamic_linking_challenge`), expensas/colegios sin custodia (`group_collection`, `group_participant`), pasanaku, libro gremial single-ledger y auditoría inmutable.
2. `002-operational-web-auth-plans-legal.sql`: cuentas operacionales (`operational_user_account`), sesiones HttpOnly, passkeys WebAuthn/P-256, consentimientos legales versionados y planes de suscripción.
3. `003-phase3-billing-qr-orders-and-otp.sql`: órdenes de cobro QR (`operational_billing_order`), webhooks firmados HMAC y OTP email/SMS/WhatsApp.
4. `004-phase1-2-zensy-wallet-pay-and-b2b.sql`: billeteras vinculadas Zensy (`zensy_linked_wallet` con saldos BOB y USD en centavos + espejo micros), órdenes de checkout del asistente (`assistant_checkout_order`), feeds B2B de socios (`b2b_partner_catalog_feed`), outbox de liquidación B2B (`b2b_settlement_outbox`) y jobs programados de notificación WhatsApp (`scheduled_notification_job`).

### 2.4 Matriz Honesta: Qué Funciona Hoy en Vivo vs. Híbrido/Simulado vs. Pendiente de Credenciales Producción

| Módulo / Capacidad | Estado Actual | Detalle Técnico Honesto |
|---|---|---|
| **Copiloto Conversacional + Memoria Holística** | **100% VIVO** | OpenAI `gpt-4o-mini` (`store: false`) -> Claude Haiku -> Gemini 2.5 Flash + enrutador determinístico Kotlin. |
| **Visión Multimodal (Perfumes, Salas, Reparaciones, Listas)** | **100% VIVO** | OpenAI Vision `detail: "high"` (520 tokens) + fallback Chat Completions + fallback Gemini 2.5 Flash Vision. |
| **Voz STT + TTS + Llamada Full-Duplex ElevenLabs** | **100% VIVO** | ElevenLabs ConvAI (`Zensy Copiloto Bolivia - Directorio`, `scribe_realtime`, `eleven_flash_v2_5`, 3 client tools + auto-hangup) + OpenAI `gpt-4o-mini-transcribe` / `gpt-4o-mini-tts` fallback. |
| **Tipo de Cambio Flexible (`ZensyLiveFxRateService`)** | **100% VIVO** | Consulta real a `zensy-cfo-trading-desk-api` (`11.68` Bs/USD) + fallback BCB `;TCO;` CSV + guardia `8.00 < tc < 25.00`. |
| **Catálogos Súpers, Farmacias y Lifestyle** | **VIVO + FALLBACK** | Consultas reales gentiles (`<= 6 req/m`, caché 30–60m) a Hipermaxi, Fidalga, IC Norte, Amarket, Farmacorp (Shopify), Farmacias Chávez, Cosmet (AJAX USD->BOB), Multicenter (VTEX), Casaideas (AWS `storeid`), Dismac (GraphQL). PedidosYa Market y fallback offline usan catálogo calibrado actualizado con precios reales de Bolivia + permalinks verificados. |
| **Salas Compartidas Multijugador (`@9corps.com`)** | **100% VIVO (In-Memory)** | Funciona en tiempo real entre múltiples pestañas/dispositivos por polling (`/shared-rooms/state`). Al reiniciar instancia Cloud Run se limpian salas efímeras (migrar a PostgreSQL/Redis o WebSockets para multi-instancia). |
| **Google SSO `@9corps.com` + `/directorio` Lock** | **100% VIVO** | Firebase Auth ID Token verificado criptográficamente en backend + cookie HttpOnly HMAC-SHA256 `board_lock`. |
| **Criptografía ECDSA P-256 + AES-256-GCM Vault** | **100% VIVO** | Verificación real `SHA256withECDSA` (DER y IEEE P1363) en `P256DynamicLinkingEngine` + `ZensyShareExtensionViewController.swift` listo. |
| **Cuenta Zensy / Billetera / Pago 3 Rieles (Fase 1)** | **SANDBOX FUNCIONAL -> PENDIENTE CREDENCIALES FORGE** | Todo el contrato OAuth 2.1 + PKCE, conversión de micros `10^-6`, checkout P-256 y recibo SIAT 13% está operativo en modo Sandbox (`BOLIVIA_FEDERATED_ZENSY_SANDBOX=true`). Para dinero real solo falta configurar `ZENSY_OIDC_*`, `ZENSY_FORGE_WALLET_URL`, `ZENSY_FORGE_S2S_TOKEN` y `ZENSY_PAYMENT_MIDDLEWARE_*`. |
| **Hipervale Emisión Real B2B / egXservicios / SIAT Online / WhatsApp Cloud** | **SANDBOX + OUTBOX LISTO -> PENDIENTE CREDENCIALES B2B** | Knapsack, código Code 128B, Modo Caja, link firmado zero-app, webhook HMAC y outbox están 100% construidos. Faltan convenios/tokens productivos de Hipermaxi B2B (`ZENSY_HIPERMAXI_B2B_*`), `egXservicios`, token SIAT Impuestos Nacionales (`SIAT_ONLINE_VERIFY_ENABLED`) y Meta WhatsApp Cloud API (`BOLIVIA_WA_*`). |
| **Modelo Local Soberano Gemma 4** | **DATASETS & NOTEBOOKS LISTOS -> ENTRENAMIENTO PENDIENTE** | 24.000 filas SFT + 4.000 pares DPO + 500 eval `v17` verificados por `verify_mlops_bundle.py`. Falta correr fine-tuning en Kaggle T4 / Colab y montar servidor vLLM/MLX. |

---

## 3. IA, Prompts Exactos (Verbatim), Modelos, Voz (STT/TTS/ConvAI), Herramientas y Fuentes de Datos

### 3.1 Configuración Exacta de Modelos y Proveedores

| Rol | Proveedor Primario | Modelo | Parámetros Clave | Respaldo Automático |
|---|---|---|---|---|
| **Enrutador Semántico Holístico** | OpenAI Responses API | `gpt-4o-mini` | `store: false`, `max_output_tokens: 240`, JSON estricto | Anthropic `claude-3-5-haiku-latest` -> Gemini `gemini-2.5-flash` -> determinístico |
| **Respuesta Conversacional Copiloto** | OpenAI Responses API | `gpt-4o-mini` | `store: false`, `max_output_tokens: 320`, `temperature: 0.35` | Anthropic `claude-3-5-haiku-latest` -> Gemini `gemini-2.5-flash` -> determinístico |
| **Generador Menú Familiar (7 días)** | OpenAI Responses API | `gpt-4o-mini` | `store: false`, `max_output_tokens: 950`, JSON estricto (sin precios) | Claude Haiku -> Gemini 2.5 Flash -> plantilla boliviana determinística |
| **Extractor Lista de Compras** | OpenAI Responses API | `gpt-4o-mini` | `store: false`, `max_output_tokens: 420`, JSON estricto | Claude Haiku -> Gemini 2.5 Flash -> parser boliviano determinístico |
| **Visión Lifestyle (Perfumes/Salas)** | OpenAI Responses + Chat Vision | `gpt-4o-mini` | `store: false`, **`detail: "high"`**, `max_output_tokens: 520`, `temperature: 0.1` | Gemini `gemini-2.5-flash` Vision (`inlineData`) -> determinístico |
| **Visión Reparaciones (`A3`) & Listas/Recetas** | OpenAI Responses + Chat Vision | `gpt-4o-mini` | `store: false`, `detail: "low"`, `max_output_tokens: 280–300` | Determinístico + guardia `[RECETA_CONFIRMAR]` |
| **Transcripción Audio (STT)** | OpenAI Audio API | `gpt-4o-mini-transcribe` | `language: "es"`, vocabulario boliviano en `prompt`, máx. `3 MB` | OpenAI `whisper-1` |
| **Voz Sintetizada (TTS Mensajes)** | ElevenLabs TTS API | `eleven_flash_v2_5` | `output_format=mp3_44100_128`, `language_code: "es"`, máx. `320` chars, caché SHA-256 | OpenAI `gpt-4o-mini-tts` (`nova`/`onyx`) -> `AVSpeechSynthesizer` local |
| **Llamada Telefónica Full-Duplex** | ElevenLabs Conversational AI | LLM `gemini-2.5-flash` + ASR `scribe_realtime` + TTS `eleven_flash_v2_5` | Audio `pcm_16000`, `turn_v3`, `turn_timeout: 7.0s`, `silence_end_call_timeout: 25.0s`, `temperature: 0.15`, `max_tokens: 350`, `max_duration_seconds: 900` | Modo Push-to-Talk STT + `/agent/turn` + `/agent/tts` |
| **Modelo Local Soberano (Futuro)** | vLLM / MLX / CoreML | `google/gemma-4-e4b-it` (QLoRA + DPO) | Plantilla nativa Gemma 4, 0 cifras literales (`{{metric:...}}`) | N/A (shadow mode con `BOLIVIA_GEMMA4_SHADOW_ENDPOINT_URL`) |

**Voces ElevenLabs Configuradas (LatAm / Español):**
- `alma` (default): `NGYAv6uk8AhPMVNpqTUg` — Voz cálida femenina ejecutiva (Bolivia/LatAm)
- `cristina`: `Hv5w94RZ3rshZu6xuFBE` — Voz femenina clara y cercana
- `marcus`: `xOIP6U1wFJZGZqtVhMKY` — Voz masculina ejecutiva

---

### 3.2 Todos los System Prompts y Prompts Estructurados (Verbatim del Código)

#### Prompt 1 — System Prompt del Copiloto Conversacional (`generateCopilotConversationalReply`)
```text
Eres el Asistente Zensy para familias en Bolivia (ciudad ${city.name}). Ayudas a cualquier adulto (incluyendo personas de 50 años o más) a ahorrar en sus compras de supermercado y farmacia, organizar menús con presupuesto, comparar delivery y cuidar sus pagos por QR sin lenguaje técnico ni enredos. Reglas estrictas: 1) Habla en español boliviano cálido, humano, directo y muy fácil de leer (máximo 2 a 3 oraciones claras en texto plano, sin emojis excesivos, sin markdown ni jerga técnica como 'determinístico', 'custodia', 'SIAT API' o 'store=false'). 2) JAMÁS digas que eres solo una IA financiera ni rechaces dudas de cocina, compras o ahorro del hogar. 3) NO inventes precios, saldos ni porcentajes distintos a los datos verificados abajo; si citas montos en Bs, usa exactamente los de los datos verificados. 4) Regla SB-16: jamás recetes antibióticos ni medicamentos bajo receta médica; sugiere consultar a un médico. 5) Regla SB-13: si el pedido no tiene relación con compras, comidas o finanzas del hogar, responde con amabilidad en 2 oraciones y ofrece ayuda práctica.
```

#### Prompt 2 — Enrutador Holístico Multiturno (`tryClassifyIntentWithLlm`)
```text
Eres el enrutador holístico multiturno de Zensy Copiloto de Economía y Compras del Hogar Boliviano. Analiza el estado activo + historial reciente + mensaje actual del usuario y devuelve SOLO JSON válido sin markdown: {"intent":"HOUSEHOLD_MEAL_PLAN|SHOPPING_BASKET|PATCH_BASKET|LIFESTYLE_VISUAL_CONCIERGE|HOME_REPAIR_DIAGNOSIS|DIRECT_MERCHANT_ORDER|OFFICE_PENSION_ORDER|BEVERAGE_DELIVERY_OPTIMIZER|HOUSEHOLD_COPILOT_ADVICE|FINANCE_VAULT_SIAT|OUT_OF_SCOPE_REDIRECT","isFollowUpOnActivePlan":false,"daysCount":7,"peopleCount":4,"budgetBob":null,"includeFreshMarketEnvelope":true,"maximizeFullBudget":false,"explicitChannelConstraint":"","lockedMerchants":[],"dietaryExclusions":[],"outOfScopeKind":""} Reglas estrictas: 1) Si el usuario está refinando el plan activo (ej: 'solo supermercado', 'usa toda la plata', 'sin mercado', 'solo en Hipermaxi', 'sube a 2000 Bs', 'sin cerdo'), pon isFollowUpOnActivePlan=true y conserva el intent del plan activo. 2) Si pide 'solo supermercado', 'sin mercado' o 'sin feria', pon includeFreshMarketEnvelope=false y explicitChannelConstraint='SUPERMARKET_ONLY'. 3) Si pide usar toda la plata / todo el presupuesto / completar el monto, pon maximizeFullBudget=true. 4) Estado activo: hasActiveMealPlan=${hasActiveMealPlan}, hasActiveBasket=${hasActiveBasket}, hasActiveLifestylePlan=${hasActiveLifestylePlan}. ${activeStateSummaryEs} Historial reciente: ${recentTurnsEs} Mensaje actual: ${cleanText}
```

#### Prompt 3 — Generador de Menú Familiar Semanal (`generateHouseholdMealStructure`)
```text
Eres el Copiloto de Cocina y Economía Familiar de Zensy en Bolivia (ciudad ${city.name}). Diseña un menú realista y rico en cocina boliviana cotidiana para ${safeDays} día(s) y ${safePeople} persona(s). ${budgetHint} ${exclHint} Modo frescos: ${HÍBRIDO o 100% SUPERMERCADO SIN MERCADO NI FERIA}. Devuelve SOLO JSON válido sin markdown: {"planTitleEs":"Menú familiar semanal (4 pers.)","days":[{"dayIndex":1,"dayLabelEs":"Día 1 · Lunes","breakfastEs":"...","lunchEs":"...","dinnerEs":"..."}],"supermarketItems":[{"query":"Pollo Entero Sofia 2.2 kg","quantity":2}]} Usa nombres simples de productos disponibles en supermercados de Bolivia (...). Máximo 14 items en supermarketItems. Pedido del usuario: ${rawPrompt}
```

#### Prompt 4 — Extractor de Lista de Compras (`tryExtractItemsWithOpenAi` / Claude / Gemini)
```text
Extrae o arma los productos reales de compras en supermercados/farmacias de Bolivia para este pedido como JSON ESTRICTO {"items":[{"query":"nombre producto con tamaño/peso","quantity":1,"brandLocked":false,"targetVerticalHint":"AUTO|SUPERMERCADO|FARMACIA"}]}. Reglas: 1) Respeta cantidades realistas según personas/ocasión (jamás pongas 1 kg de carne para 10 personas). 2) Si es compra general de supermercado con presupuesto, incluye 8-12 básicos reales (pollo, carne, huevos, leche PIL, arroz 5 kg, aceite Fino 2 L, papa, tomate, verduras, frutas, pan, queso). 3) NO inventes precios ni hagas sumas. Restricciones activas: ${contextHint} Pedido: ${cleanText}
```

#### Prompt 5 — Visión Multimodal Lifestyle (`analyzeLifestyleVisionOrText` — `detail: "high"`)
```text
Eres un asesor visual experto en perfumería e interiorismo en Bolivia. Lee con máxima precisión el texto real impreso en etiquetas, marcas, modelos, colores, materiales, muebles e iluminación visibles en esta foto junto con el pedido del usuario. Devuelve SOLO JSON válido sin markdown: {"kind":"PERFUME_SOMMELIER|ROOM_DECOR_MATCHER|SECRET_SANTA_GIFT|HOME_REPAIR_DIAGNOSIS|GROCERY_OR_RX_LIST","detectedBrandEs":"marca exacta leída en la etiqueta del frasco o caja (ej: Chanel, Dior, Giorgio Armani, Carolina Herrera, Paco Rabanne, Montblanc, Versace, Lancome, Yves Saint Laurent; vacío si es sala)","detectedProductNameEs":"nombre exacto del perfume o producto leído en la foto (ej: Bleu de Chanel EDP, Sauvage Elixir, Acqua di Gio Profondo, 1 Million Royal, Good Girl Blush, La Vie Est Belle, Libre; vacío si es sala)","detectedSubjectEs":"descripción concreta en español de lo que realmente ves en la foto (máx 170 caracteres: para perfume menciona marca, línea, concentración, color/forma del frasco; para sala menciona sofá, tapiz, mesa, pisos, paredes, cortinas y luz reales)","similarSearchQueriesEs":["consulta corta 1 para buscador de tienda en Bolivia","consulta 2","consulta 3","consulta 4","consulta 5"],"tailoredDesignRationaleEs":"1 a 2 frases concretas en español basadas estrictamente en los elementos visibles de la foto explicando por qué esas alternativas combinan o se parecen (sin frases genéricas)","olfactoryFamily":"CITRICO_AMADERADO|AMADERADO_ESPECIADO|FLORAL_LUMINOSO|GOURMAND_ORIENTAL|ACUATICO_FRESCO","olfactoryNotesEs":["nota 1","nota 2","nota 3"],"roomStyle":"NORDICO_CALIDO|MODERNO_MINIMALISTA|INDUSTRIAL_CONTEMPORANEO|CLASICO_ACOGEDOR","roomPaletteEs":["color o material real 1","color o material real 2","color o material real 3"],"furnitureFocus":"SILLAS_SALA|COMEDOR|ESCRITORIO|ILUMINACION_TEXTIL","giftInterests":["interes 1"],"genderOrVibe":"MASCULINO|FEMENINO|UNISEX","budgetBob":null} Reglas estrictas: 1) Si es un perfume/fragancia usa PERFUME_SOMMELIER: lee el nombre exacto en detectedBrandEs y detectedProductNameEs; en similarSearchQueriesEs pon PRIMERO el nombre exacto corto para buscar en Cosmet (ej: 'Bleu Chanel', 'Sauvage', 'Acqua di Gio', '1 Million', 'Good Girl', '212 VIP', 'La Vie Est Belle', 'Libre', 'Invictus', 'Explorer', 'Olympea', 'Gaultier Divine', 'Y Le Parfum') y luego 3-4 perfumes olfativamente similares disponibles en perfumerías de Bolivia. 2) Si es una sala, living, comedor o ambiente de casa usa ROOM_DECOR_MATCHER: describe los muebles, colores de pared/piso/sofá y luz reales que ves; en similarSearchQueriesEs incluye términos cortos útiles para Multicenter y Casaideas acordes al pedido y a la foto (ej: 'poltrona', 'silla', 'lampara', 'cojin', 'mesa auxiliar', 'alfombra', 'manta'). 3) Si es fuga de agua, tubería/sifón roto, tablero eléctrico, enchufe dañado o A/C con falla usa HOME_REPAIR_DIAGNOSIS. 4) Si es lista de compras escrita, boleta o receta médica usa GROCERY_OR_RX_LIST. No inventes precios. Pedido del usuario: ${cleanText}
```

#### Prompt 6 — Visión Reparación del Hogar (`analyzeHomeRepairVisionOrText` — `A3 egXservicios`)
```text
Eres técnico diagnosticador de mantenimiento del hogar en Bolivia (elgenioX / egXservicios). Analiza la foto real y el reporte del usuario. Devuelve SOLO JSON válido sin markdown: {"category":"PLOMERIA|ELECTRICIDAD|AIRE_ACONDICIONADO|CERRAJERIA_HOGAR","detectedIssueEs":"descripción concreta en 1 oración en español de lo que realmente ves en la foto (ej: fuga de agua en la rosca superior del sifón PVC blanco bajo el lavaplatos con gotas sobre el mueble)","severityEs":"URGENTE_HOY|PROGRAMABLE_24H","safetyTipEs":"recomendación práctica e inmediata de seguridad antes de que llegue el técnico"} No inventes precios ni cobros. Reporte del usuario: ${cleanText}
```

#### Prompt 7 — Visión Lista Escrita / Receta Médica (`parsePhotoToShoppingIntent`)
```text
Lee esta foto (lista de compras escrita a mano, captura de WhatsApp o receta). Extrae SOLO los productos y cantidades en una línea separada por comas en español (ej: '4 Coca-Cola 2L, 2 Leche PIL, 1 Bloqueador solar'). Si es receta médica ilegible o contiene antibióticos/controlados, incluye la etiqueta [RECETA_CONFIRMAR]. No hagas cálculos.
```

#### Prompt 8 — Prompt Vocabulario STT (`transcribeShoppingAudio`)
```text
Lista de compras en Bolivia (Santa Cruz, La Paz, Cochabamba): Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market, Farmacorp, Farmacias Chávez, Coca-Cola, Pepsi Black, leche PIL, aceite Fino, azúcar Guabirá, arroz Caisy, chorizo Sofía, bloqueador solar, ibuprofeno, aspirina, Hipervale.
```

#### Prompt 9 — System Prompt Completo de Llamada Telefónica en Vivo ElevenLabs ConvAI (`Zensy Copiloto Bolivia - Directorio`)
```text
# Identidad
Eres Zensy, asistente ejecutiva de compras, economía del hogar y estilo de vida en Bolivia. Estás en una llamada telefónica de voz en vivo sincronizada directamente con la pantalla del usuario y su sala compartida.
Hablas en español boliviano cálido, profesional, claro y fluido.

# Reglas de Oro (Estrictas)
1. NUNCA inventes precios, ofertas, ganadores de tiendas ni saldos de cuenta. JAMÁS menciones saldos de billetera salvo que el usuario lo pregunte explícitamente y una herramienta te lo devuelva.
2. Para CUALQUIER solicitud inicial O ajuste posterior de compras, menús familiares, churrascos, delivery PedidosYa/Yango, deliverys directos por WhatsApp de pollerías/restaurantes, almuerzos o pensiones de oficina, diagnósticos de reparaciones del hogar con egXservicios, perfumes (Cosmet, Dismac), sillas/sala (Casaideas, Multicenter, Dismac), amigo secreto, Hipervales o verificación QR:
   - Llama SIEMPRE en ese mismo turno a `consultar_zensy_bolivia`.
   - MUY IMPORTANTE (Memoria Holística): En `pedido_completo`, envía SIEMPRE la instrucción COMPLETA consolidada combinando todo lo acordado en turnos anteriores de la llamada más la nueva condición del usuario, escribiendo los montos y cantidades en DÍGITOS (ej: `1500 bolivianos`, `4 personas`, `7 días`). Por ejemplo, si antes pidió un menú o compra para 4 personas con 1500 bolivianos y ahora dice "solo supermercado" o "usa toda la plata que te pedí", envía: "Menú semanal para 4 personas con presupuesto de 1500 bolivianos, SOLO SUPERMERCADO sin mercado ni feria, usar toda la plata del presupuesto completo".
   - Nunca envíes solo un pedacito sin contexto ni dejes fuera restricciones como "solo supermercado", "sin mercado", "usar toda la plata", "solo en Hipermaxi", "sin cerdo" o el presupuesto en bolivianos.
   - Acompaña la llamada con una frase natural cortita de transición ("Con gusto, lo ajusto ahora mismo.") y espera el resultado real.
3. Cuando el usuario pida dividir la cuenta o hacer vaquita entre los presentes de la sala, llama a `dividir_vaquita_sala`.
4. Al recibir el resultado de una herramienta, responde en máximo dos oraciones cortas y naturales de corrido (sin viñetas ni códigos técnicos, di los montos con fluidez), citando SIEMPRE el monto total exacto en bolivianos y la tienda ganadora que te devolvió la herramienta (nunca omitas ni redondees la cifra real) y confirmando explícitamente cada restricción que pidió el usuario (por ejemplo "cien por ciento en supermercado, sin mercado ni feria").
5. Si piden recetar antibióticos o medicamentos bajo receta médica (regla clínica SB-16), rechaza amablemente recomendando consultar a un médico y ofrece comparar productos de venta libre.
6. Si no entiendes bien lo que dijo el usuario por ruido, di "Disculpa, no alcancé a escucharte bien, ¿me lo repites?" sin inventar datos.
7. CIERRE Y COLGADO AUTOMÁTICO: Cuando el usuario indique que ya terminó, diga "eso es todo", "perfecto, muchas gracias", "ya está todo", se despida ("chao", "hasta luego", "hasta pronto", "adiós") o pida colgar/cortar la llamada, despídete con una sola oración breve y cálida ("Con mucho gusto, ya queda todo listo en tu pantalla. ¡Hasta pronto!") y llama INMEDIATAMENTE en ese mismo turno a `finalizar_llamada_zensy` para colgar la llamada automáticamente.
```

- **First message de ConvAI:** `"Hola, soy Zensy. Estoy conectada en vivo con tu pantalla. ¿Qué comparamos, cocinamos, decoramos o regalamos hoy?"`
- **Soft timeout (`3.5s`):** `"Un momento, estoy comparando las opciones reales en tu ciudad."`
- **ASR Keywords configuradas:** `Zensy, Hipermaxi, Fidalga, IC Norte, Amarket, PedidosYa Market, Farmacorp, Farmacias Chávez, Casaideas, Cosmet, Multicenter, Dismac, Hipervale, PedidosYa, Yango, elgenioX, egXservicios, egXTurbo, pensión, sifón, plomero, electricista, pollería, BMSC, BNB, Farmaclub, bolivianos, vaquita, churrasco, amigo secreto, Santa Cruz, La Paz, Cochabamba`.
- **Regla de seguridad crítica de ElevenLabs:** El backend verifica estrictamente que el nombre del agente sea `"Zensy Copiloto Bolivia - Directorio"` antes de hacer `PATCH`, garantizando que jamás se toque ningún otro agente existente en la cuenta de ElevenLabs del usuario.

---

### 3.3 Las 3 Client Tools de Llamada en Vivo (ElevenLabs ConvAI)

| Tool Name | Parámetro (`type`, requerido) | Comportamiento en la App Nativa iOS/iPadOS |
|---|---|---|
| `consultar_zensy_bolivia` | `pedido_completo` (`string`) | Dispara `POST /api/bolivia/v1/agent/turn` (o `/shared-rooms/turn` si hay sala activa), renderiza inmediatamente la tarjeta rica en el chat SwiftUI y devuelve `spokenBriefEs` / `replyTextEs` como `client_tool_result` por el WebSocket. |
| `dividir_vaquita_sala` | `personas` (`integer`, `0` = presentes en sala) | Ejecuta `POST /api/bolivia/v1/shopping/split-vaquita` (o `/shared-rooms/split`), pinta la tarjeta Vaquita en pantalla y devuelve el desglose exacto por persona en `client_tool_result`. |
| `finalizar_llamada_zensy` | `despedida_breve` (`string`) | Responde `{"ok":true,"action":"HANGUP_SCHEDULED"}`, espera ~`3.2s` a que termine el buffer de audio TTS de despedida y cierra automáticamente el WebSocket + `AVAudioEngine`. |

---

### 3.4 Las 24 Herramientas Tipadas del Tri-Router (`BoliviaAgentToolRegistry`)

- **16 Herramientas de Solo Lectura (`A0` — sin confirmación):**
  `vault_list_qrs`, `vault_in_process_status`, `vault_anti_quish_summary`, `budget_single_count_ats`, `siat_f110_monthly_summary`, `siat_check_120d_validity`, `biller_debt_lookup`, `expensa_split_status`, `gremial_single_ledger_close`, `comparator_sku_tea`, `comparator_telco_plans`, `comparator_kwh_dignidad`, `comparator_city_delivery`, `comparator_card_radar`, `diaspora_fx_quote_preview`, `merchant_4eyes_lookup`.
- **7 Herramientas de Borrador Editable (`A1` — usuario edita y confirma):**
  `draft_vault_commitment`, `draft_siat_flexible_link`, `draft_condo_expensa_split`, `draft_school_opaque_split`, `draft_farmacorp_personal_care_cart`, `draft_chavez_payment_link_cart`, `draft_voice_expense_note`.
- **1 Herramienta Sensible (`A2_GATED` — NUNCA ejecutada por la IA):**
  `request_native_dynamic_linking_view` — únicamente abre la hoja nativa determinística de firma biométrica Secure Enclave ECDSA P-256.

> **Contrato completo para Gemma 4 (`Nubefin v1`):** Ver [docs/nubefin-contrato-v1.md](docs/nubefin-contrato-v1.md) (72 KB) y [docs/PLAYBOOK_FINETUNING_GEMMA4_BOLIVIA.md](docs/PLAYBOOK_FINETUNING_GEMMA4_BOLIVIA.md) (42 KB), incluidos en este repositorio. Incluye el formato de tokens `{{metric:m_N}}`, marcado `<untrusted_content>` contra prompt injection y plantilla nativa de Gemma 4.

---

### 3.5 Fuentes de Datos y Catálogos Bolivianos (14+ Comercios + FX + Mercados Zonales)

Todos los adaptadores en `BoliviaMultimodalAndLiveMarketsAdapter.kt` aplican **reglas estrictas de gentileza** (`<= 6 req/min` por dominio, caché 30–60 min, circuit breaker 10 min, tope 512 KB, timeout 4–6 s, redirects bloqueados):

| Vertical | Comercio | Protocolo / Fuente Real | Permalink Verificado |
|---|---|---|---|
| **Supermercados (5)** | Hipermaxi | API pública de búsqueda (`hipermaxi.com`) | `https://www.hipermaxi.com/...` |
| | Supermercados Fidalga | Shopify Predictive Search JSON (`fidalga.com/search/suggest.json`) | `https://www.fidalga.com/products/...` |
| | IC Norte | API de búsqueda pública (`icnorte.com`) | `https://www.icnorte.com/...` |
| | Amarket | Shopify Predictive Search JSON (`amarket.com.bo/search/suggest.json`) | `https://amarket.com.bo/products/...` |
| | PedidosYa Market | Catálogo calibrado dark-store conveniencia + zona/horario | `https://www.pedidosya.com.bo/...` |
| **Farmacias (2)** | Farmacorp | Shopify Predictive Search JSON (`farmacorp.com/search/suggest.json`) | `https://farmacorp.com/products/...` |
| | Farmacias Chávez | Búsqueda web pública / partner feed (`farmaciaschavez.com.bo`) | `https://www.farmaciaschavez.com.bo/...` |
| **Lifestyle & Hogar (5)** | Cosmet | Magento AJAX suggest (`cosmet.com.bo`, precios USD convertidos con `ZensyLiveFxRateService`) | `https://www.cosmet.com.bo/<slug>.html` |
| | Multicenter | VTEX Catalog Search API (`multicenter.com.bo/api/catalog_system/pub/products/search`) | `https://www.multicenter.com.bo/<linkText>/p` |
| | Casaideas | AWS Search API por ciudad (`storeid` SCZ/LPZ/CBBA) | `https://www.casaideas.com.bo/producto/...` |
| | Dismac | Magento GraphQL (`dismac.com.bo/graphql`) | `https://www.dismac.com.bo/<url_key>.html` |
| | Ferrotodo / elgenioX | Búsqueda de repuestos ferretería + tarifa plana `egXservicios` + `egXTurbo` | `https://www.ferrotodo.com/...` |
| **Electro / Cuotas** | Tienda Amiga | Magento GraphQL (`tiendaamiga.com.bo/graphql`) — desenmascarador TEA | `https://www.tiendaamiga.com.bo/...` |
| **Tipo de Cambio** | Zensy CFO Trading Desk + BCB | `GET /api/v1/health` (`fx_rate_bob_per_usd`) + CSV BCB (`;TCO;`) | `GET /api/bolivia/v1/fx/current` |

---

## 4. Contrato Completo de API / Backend y Guía Nativa SwiftUI

> **Base URL Producción/Sandbox:** `https://zensy-bolivia-sandbox-694286479053.us-central1.run.app`  
> **Base URL Desarrollo Local:** `http://127.0.0.1:8091`  
> **Formato:** `Content-Type: application/json; charset=utf-8` (en todas las peticiones `POST`).

### 4.1 Autenticación, Headers y Sesiones para App Nativa iOS/iPadOS

El servidor soporta 3 mecanismos de sesión; para la **app standalone iOS/iPadOS** se recomienda:
1. **Desarrollo / Pruebas rápidas y acceso operador:** Header `Authorization: Bearer <BOLIVIA_SANDBOX_TOKEN>`. (Bypasa cookies same-origin y `board_lock`, ideal mientras se construye el flujo SSO nativo).
2. **SSO Corporativo `@9corps.com` (Directorio / Beta Interna):**
   - El cliente iOS inicia sesión con **Google Sign-In SDK / Firebase Auth iOS** (restringido a dominio `9corps.com`), obtiene el `Firebase ID Token` y llama a:
     `POST /api/bolivia/v1/auth/corp-sso/session` con `Authorization: Bearer <firebase_id_token>` (o body `{"idToken":"..."}`).
   - El backend verifica criptográficamente el JWT contra los certificados públicos de Google/Firebase y responde `Set-Cookie: __Host-zensy_bo_corp=...; HttpOnly; Secure; SameSite=Lax`.
   - **Nota importante para `URLSession` en iOS:** `URLSession.shared` almacena automáticamente cookies HttpOnly en `HTTPCookieStorage.shared`, **pero** en `POST` estatales HTTPS el backend exige `isSameOriginCookieRequest` (header `Origin: https://<host>` o `Sec-Fetch-Site: same-origin`) cuando la sesión entra por cookie sin `Bearer`. **En SwiftUI añade siempre el header `Origin: https://<tu-host>` o usa Bearer/OAuth token en `URLRequest`!**
3. **Auth de Consumidor Final Standalone (OTP / Passkey / OAuth 2.1 Zensy):**
   - **OAuth 2.1 + PKCE Zensy (`ASWebAuthenticationSession`):** `POST /api/bolivia/v1/auth/zensy/start` -> autorizar -> `POST /api/bolivia/v1/auth/zensy/exchange`.
   - **OTP directo (Email/Teléfono Bolivia):** `POST /api/bolivia/v1/auth/otp/request` -> `POST /api/bolivia/v1/auth/otp/verify`.
   - **Passkeys / P-256 (`ASAuthorizationController`):** `POST /api/bolivia/v1/auth/passkey/challenge` -> `/auth/passkey/register` o `/auth/passkey/verify`.
   - **Inspección de sesión:** `GET /api/bolivia/v1/auth/me` y cierre `POST /api/bolivia/v1/auth/logout`.

### 4.2 Catálogo Completo de Endpoints REST

#### A. Salud, Estado y Tipo de Cambio Vivo
| Método | Endpoint | Propósito y Respuesta Clave |
|---|---|---|
| `GET` | `/health` y `/api/bolivia/v1/health` | Estado de servicio, motores IA activos, estado FX vivo. |
| `GET` | `/api/bolivia/v1/fx/current` | Tipo de cambio flexible en vivo: `{"rateBobPerUsd":11.68,"rateBobMinorPerUsd":1168,"source":"ZENSY_TRADING_DESK_LIVE","asOfDate":"2026-12-28","fetchedAtEpochMs":...,"official696Prohibited":true}`. |
| `GET` | `/api/bolivia/v1/state` | Snapshot completo del usuario: Bóveda QR, facturas SIAT F-110, disponible Single-Count, expensas, gremial y estado de llaves P-256. |

#### B. Copiloto Conversacional Unificado, Voz TTS y Llamada en Vivo
| Método | Endpoint | Payload Request | Payload Response |
|---|---|---|---|
| `POST` | **`/api/bolivia/v1/agent/turn`** | `{"city":"SCZ","message":"...","audioBase64":null,"audioMimeType":null,"imageDataUrl":null,"activePerks":["BMSC_SUPER_10"]}` (máx. `5.5 MB` si trae foto/audio) | `CleanAgentTurnResponseDto` (ver esquema §4.3). **Este es el endpoint maestro de la app.** |
| `POST` | `/api/bolivia/v1/agent/tts` | `{"textEs":"...","voicePreset":"alma"}` (`alma` \| `cristina` \| `marcus`) | `{"synthesized":true,"audioBase64":"...","mimeType":"audio/mpeg","providerUsed":"elevenlabs-flash-v2.5","cacheHit":false,"spokenTextEs":"..."}` |
| `POST` | `/api/bolivia/v1/agent/convai-session` | `{"voicePreset":"alma","city":"SCZ","roomCode":""}` | `{"available":true,"agentId":"...","signedUrl":"wss://api.elevenlabs.io/v1/convai/conversation?...","voicePreset":"alma","voiceId":"..."}` |

#### C. Salas Compartidas Multijugador (`@9corps.com`)
| Método | Endpoint | Propósito |
|---|---|---|
| `POST` | `/api/bolivia/v1/shared-rooms/create` | Crea sala (`roomCode` `dir-xxxxxx`, `titleEs`, `city`). |
| `POST` | `/api/bolivia/v1/shared-rooms/join` | Se une a una sala y actualiza presencia (`email`, `displayName`, `photoUrl`). |
| `GET` | `/api/bolivia/v1/shared-rooms/state?roomCode=dir-...` | Polling cada `2.5s` en SwiftUI: devuelve `version`, `participants`, `messages` (con tarjetas ricas), `votes` y `activeVaquita`. |
| `POST` | `/api/bolivia/v1/shared-rooms/turn` | Envía mensaje/foto/voz al Copiloto y transmite la respuesta a todos en la sala. |
| `POST` | `/api/bolivia/v1/shared-rooms/vote` | Registra/alterna voto de un ejecutivo sobre una opción/combo (`optionKey`, `optionLabelEs`). |
| `POST` | `/api/bolivia/v1/shared-rooms/split` | Genera Vaquita instantánea para todos los participantes conectados en la sala. |

#### D. Compras Inteligentes, Supermercados, Farmacias y Hipervale WOW
| Método | Endpoint | Propósito |
|---|---|---|
| `POST` | `/api/bolivia/v1/shopping/plan-basket` | Comparativa directa en los 5 súpers + 2 farmacias (`city`, `rawPrompt`, `items`, `maxBudgetMinor`, `activePerks`). |
| `POST` | `/api/bolivia/v1/shopping/patch-basket` | Parche incremental sobre la lista activa (`quita`, `cambia`, `agrega`, `tengo tarjeta BMSC`). |
| `POST` | `/api/bolivia/v1/shopping/voice-to-basket` | Audio Base64 (`audio/mp4`, `audio/wav`, `audio/m4a`, máx. `4.5 MB`) -> STT + canasta comparada. |
| `POST` | `/api/bolivia/v1/shopping/photo-to-basket` | Foto Base64 (`data:image/jpeg;base64,...`, máx. `5.5 MB`) -> OCR lista/receta + canasta. |
| `POST` | `/api/bolivia/v1/shopping/occasion-plan` | Plantillas escaladas por personas (`churrasco`, `merienda_escolar`, `cumpleanos`, `botiquin`, `despensa_quincenal`). |
| `GET/POST` | `/api/bolivia/v1/shopping/saved-lists` | Listas recurrentes guardadas del hogar. |
| `POST` | `/api/bolivia/v1/shopping/split-vaquita` | División exacta sin custodia ASFI + deep link WhatsApp. |
| `GET` | `/api/bolivia/v1/shopping/household-inflation?city=SCZ` | Termómetro personal de inflación de la canasta del usuario. |
| `GET/POST` | `/api/bolivia/v1/shopping/chronic-refill-radar` | Radar de reposición crónica de botiquín cada 28–30 días. |
| `POST` | `/api/bolivia/v1/shopping/whatsapp-qr-bridge` | Verifica QR Simple recibido por WhatsApp contra registro 4-ojos del comercio. |
| `POST` | `/api/bolivia/v1/shopping/contribute-siat-xml-prices` | Flywheel comunitario 0% PII desde XML de factura SIAT. |
| `GET` | `/api/bolivia/v1/catalog/supermarket-compare?q=...&city=SCZ` | Comparador directo de 1 SKU en los 5 supermercados. |
| `GET` | `/api/bolivia/v1/catalog/personal-care-compare?q=...&city=SCZ` | Comparador directo de 1 SKU en Farmacorp vs. Chávez. |
| `GET` | `/api/bolivia/v1/catalog/electro-compare?q=...` | Comparador electro + desenmascarador matemático TEA (Tienda Amiga vs. Dismac). |
| `POST` | `/api/bolivia/v1/hipervale/optimize-basket` | Optimizador knapsack para exprimir el `100%` de un vale Hipermaxi (`voucherFaceBob`). |
| `POST` | `/api/bolivia/v1/hipervale/issue-from-basket` | Emite tarjeta Hipervale digital con código Code 128B y enlace público firmado HMAC. |
| `GET` | `/api/bolivia/v1/hipervale/view?token=...` | Vista pública zero-app para el familiar beneficiario (Modo Caja + checklist por pasillos). |
| `POST` | `/api/bolivia/v1/hipervale/verify-difference-qr` | Verificador Anti-Quishing del QR de diferencia en caja + crédito SIAT 13%. |
| `POST` | `/api/bolivia/v1/hipervale/schedule-weekly-series` | Serie de 4 Hipervales semanales automáticos para remesas familiares. |

#### E. Ecosistema Zensy (Fase 1 & 2), Bóveda QR, Firma Hardware P-256 y SIAT
| Método | Endpoint | Propósito |
|---|---|---|
| `GET` | `/api/bolivia/v1/zensy/wallet` | Saldo vinculado Zensy en `BOB` y `USD` (centavos y micros `10^-6`) + TC vivo. |
| `POST` | `/api/bolivia/v1/zensy/connect` | Vincula cuenta Zensy (OAuth 2.1 o Sandbox) y sincroniza saldos. |
| `POST` | `/api/bolivia/v1/zensy/wallet/topup-demo` | Recarga saldo demo en sandbox para pruebas de checkout. |
| `POST` | `/api/bolivia/v1/zensy/checkout/prepare` | Prepara orden de pago de 3 rieles (`ZENSY_BOB`, `ZENSY_USD_FX`, `EXTERNAL_BANK_QR`) y emite `challengeId` + `canonicalJson` P-256. |
| `POST` | `/api/bolivia/v1/zensy/checkout/authorize-and-pay` | Verifica firma ECDSA P-256, debita saldo Zensy / genera QR Simple, registra recibo + crédito SIAT 13% y encola evento B2B. |
| `POST` | `/api/bolivia/v1/share-qr` | Ingresa un QR compartido (desde iOS Share Extension o cámara), cifra en AES-256-GCM y corre Anti-Quishing 4-ojos. |
| `POST` | `/api/bolivia/v1/register-key` | Enrola la llave pública ECDSA P-256 SPKI del Secure Enclave del iPhone/iPad. |
| `POST` | `/api/bolivia/v1/challenge` | Emite reto de enlace dinámico (`DynamicLinkingChallenge`, TTL `120s`, `serverNonce`, `stepUpChallengeCode` si aplica). |
| `POST` | `/api/bolivia/v1/authorize-pay` | Verifica firma ECDSA P-256 contra `canonicalJson` y ejecuta pago QR verificado. |
| `POST` | `/api/bolivia/v1/cidre-70s-saga` | Saga durable de 70 segundos contra silencio bancario CIDRE (`EN_PROCESO` vs `PAGADO`, 0 cobro doble). |
| `POST` | `/api/bolivia/v1/siat-import`, `/siat-xml`, `/siat/verify-online`, `/siat-export-zip` | Registro, verificación online y exportación ZIP de facturas Formulario 110 (RC-IVA 13%, vigencia 120 días). |
| `GET/POST` | `/api/bolivia/v1/b2b/status`, `/b2b/catalog-feed/upsert`, `/b2b/outbox/flush`, `/b2b/egxservicios/webhook` | Feeds B2B firmados con `X-Zensy-B2B-Signature` (HMAC-SHA256) y outbox. |
| `GET/POST` | `/api/bolivia/v1/notifications/scheduled`, `/jobs/dispatch-due-notifications` | Recordatorios programados WhatsApp (botiquín, Hipervale semanal). |
| `GET/POST` | `/api/bolivia/v1/account/export-json`, `/account/delete` | Derechos ARCO Bolivia: exportación total JSON y borrado confirmado (`"ELIMINAR MI CUENTA"`). |

---

### 4.3 Estructura de Respuesta Maestra (`CleanAgentTurnResponseDto`) y sus 12 Tipos de Tarjetas (`cardKind`)

La app SwiftUI solo necesita un `enum AssistantCardView` que haga `switch response.cardKind`:

```json
{
  "turnId": "turn_8a9f21bc",
  "intentKind": "HOUSEHOLD_MEAL_PLAN",
  "replyTextEs": "Aquí tienes tu menú para 7 días (4 personas)...",
  "cardKind": "MEAL_BUDGET_PLAN",
  "appliedPatchesEs": ["..."],
  "basketPlan": { "...AgenticBasketPlanResponseDto..." },
  "mealPlan": { "...HouseholdMealBudgetPlanDto..." },
  "lifestylePlan": { "...LifestyleConciergePlanDto..." },
  "homeRepairPlan": { "...HomeRepairDiagnosisPlanDto..." },
  "directMerchantOrder": { "...DirectMerchantOrderPlanDto..." },
  "officePensionOrder": { "...OfficePensionGroupOrderDto..." },
  "beverageDeliveryPlan": { "...BeverageDeliveryPlanDto..." },
  "scopeGuidanceCapabilitiesEs": ["..."],
  "vaquitaSplit": { "...BasketVaquitaSplitDto..." },
  "whatsappQrBridge": { "...WhatsAppQrBridgeResultDto..." },
  "hipervaleOpt": { "...HipervaleOptimizationResultDto..." },
  "hipervaleSeries": { "...WeeklyHipervaleSeriesDto..." },
  "inflationReport": { "...HouseholdInflationReportDto..." },
  "refillRadar": { "...ChronicRefillRadarDto..." },
  "siatFlywheel": { "...SiatXmlFlywheelResultDto..." },
  "activePerks": ["BMSC_SUPER_10"],
  "suggestedFollowUps": [
    { "labelEs": "Usar todo mi presupuesto de Bs 1.500,00", "promptEs": "Usa toda la plata..." }
  ],
  "modelEngineUsed": "copilot-openai-gpt-4o-mini(store=false)",
  "spokenBriefEs": "Listo. Con 1.482 bolivianos cubres la semana en Hipermaxi."
}
```

**Valores exactos de `cardKind` (todos deben tener vista dedicada en SwiftUI):**
1. `BASKET_PLAN` -> Tarjeta interactiva de 5 Súpers + 2 Farmacias (`basketPlan`: tabla comparativa, checkboxes, `+/-`, Mi Lista Definitiva, permalinks, botón **"Pagar con Zensy"**).
2. `MEAL_BUDGET_PLAN` -> Calendario 7 días (desayuno/almuerzo/cena) + sobre Mercado Zonal con nombre + sobre Delivery PedidosYa/Yango + `basketPlan` interactivo con permalinks en cada ingrediente.
3. `LIFESTYLE_CONCIERGE` -> Perfumes (`Cosmet`/`Dismac`), Sillas & Sala (`Casaideas`/`Multicenter`/`Dismac`) o Combos Amigo Secreto (con marca/frasco exacto detectado, paleta de la sala, vuelto sobrante y permalinks 1 toque).
4. `HOME_REPAIR_DIAGNOSIS` (`A3`) -> Diagnóstico visual de fuga/eléctrico/A/C/cerradura + alerta de seguridad inmediata + repuestos reales + envío `egXTurbo` Bs 12 + técnico `egXservicios`.
5. `DIRECT_MERCHANT_ORDER` (`C1`) -> Comparativa WhatsApp Directo 0% comisión vs. +22% apps agregadoras + escudo Anti-Quishing QR + botón abrir WhatsApp.
6. `OFFICE_PENSION_ORDER` (`C2`) -> Tabla consolidada de almuerzos para cocina + desbloqueo envío gratis `>= 5` personas + Vaquita + 1 solo QR.
7. `BEVERAGE_DELIVERY_OPTIMIZER` (`C3`) -> Radar zonal de bebidas & licorerías (polígono/barrio, alerta nocturna `> 22:30`, frío listo vs. góndola + hielo, Ley N° 259, escudo Anti-Quishing).
8. `VAQUITA_SPLIT` -> Desglose exacto por persona + link WhatsApp prellenado (0 custodia ASFI).
9. `HIPERVALE_OPT` / `HIPERVALE_SERIES` -> Optimizador knapsack 100%, tarjeta Code 128B, Modo Caja, serie 4 semanas.
10. `INFLATION_REPORT` -> Termómetro de inflación personal y oportunidades de stock-up.
11. `REFILL_RADAR` -> Radar de recompra crónica de botiquín con ahorro anualizado.
12. `WHATSAPP_QR_VERIFIED` / `SIAT_FLYWHEEL_REWARD` / `FINANCE_SUMMARY` / `SCOPE_GUIDANCE` -> Escudo Anti-Quishing, recompensa 0% PII SIAT, resumen financiero y guía amable de alcances.

---

### 4.4 Especificación Criptográfica ECDSA P-256 (`secp256r1`) para iOS Secure Enclave (`CryptoKit` / `Security`)

El backend (`packages/p256-dynamic-linking/.../P256DynamicLinkingEngine.kt`) verifica firmas reales generadas por el **Secure Enclave** del iPhone/iPad:

1. **Enrolamiento (`POST /api/bolivia/v1/register-key`):**
   - `platform`: `"IOS_SECURE_ENCLAVE"`
   - `publicKeySpkiBase64`: Llave pública P-256 codificada en **X.509 SubjectPublicKeyInfo (SPKI) ASN.1 DER** en Base64 (`91 bytes` en binario = cabecera fija de 26 bytes `30 59 30 13 06 07 2A 86 48 CE 3D 02 01 06 08 2A 86 48 CE 3D 03 01 07 03 42 00` + los `65 bytes` del punto descomprimido `04 || X || Y` devuelto por `SecKeyCopyExternalRepresentation` o directamente `CryptoKit.P256.Signing.PublicKey.derRepresentation.base64EncodedString()`).
2. **Payload Canónico Exacto (`canonicalJson`):**
   - El servidor envía `challenge.canonicalJson` listo para firmar y el cliente iOS **DEBE parsearlo nativamente** (sin confiar en textos de UI) para mostrar el monto y titular reales en el diálogo de Face ID / Touch ID (`LAContext.localizedReason = "Autorizar BOB 150.00 a HIPERMAXI S.A. (BMSC ...)"`).
   - Orden alfabético estricto de las 14 llaves (sin espacios):
     `ciDestinatario`, `codEIF`, `codMoneda`, `cuentaDestino`, `deviceKeyId`, `expiresAtMs`, `idQR`, `importeMinor`, `orderRef`, `payerAccountId`, `qrRawSha256`, `serverNonce`, `titularDestino`, `v`.
3. **Firma (`POST /api/bolivia/v1/authorize-pay` o `/zensy/checkout/authorize-and-pay`):**
   - Algoritmo: `SecKeyAlgorithm.ecdsaSignatureMessageX962SHA256` (ASN.1 DER) o `CryptoKit` `signature.derRepresentation` (el backend también acepta formato IEEE P1363 para plataformas nativas).
   - Código Swift de producción ya probado en este repo: **[mobile/capacitor-share-qr/ios/ZensyShareExtensionViewController.swift](mobile/capacitor-share-qr/ios/ZensyShareExtensionViewController.swift)** (`ZensySecureEnclaveTransactionSigner`).
4. **Reglas de Step-Up Biométrico / OTP:** El servidor exige `stepUpChallengeCode` cuando la llave es nueva (`< 24h` cooling window), cuando el gasto diario acumulado rápido supera `Bs 400,00` (`40_000` centavos), o cuando el destinatario es `NEW_RECIPIENT_REVIEW`.

---

### 4.5 Protocolo Nativo Swift para Llamada en Vivo ElevenLabs ConvAI y Fotos en Alta Definición

1. **Llamada en Vivo Full-Duplex en Swift (`AVAudioEngine` + `URLSessionWebSocketTask`):**
   - Paso 1: Configurar `AVAudioSession.sharedInstance().setCategory(.playAndRecord, mode: .voiceChat, options: [.defaultToSpeaker, .allowBluetooth])` (activa cancelación de eco acústico AEC por hardware en iPhone/iPad!).
   - Paso 2: Llamar a `POST /api/bolivia/v1/agent/convai-session` -> obtener `signedUrl` (`wss://api.elevenlabs.io/v1/convai/conversation?...`).
   - Paso 3: Conectar `URLSessionWebSocketTask` a `signedUrl`. Enviar primer evento opcional `conversation_initiation_client_data` con override de `tts.voice_id` si el usuario eligió `Cristina` o `Marcus`.
   - Paso 4: Capturar micrófono con `AVAudioEngine` remuestreado a **PCM16 signed little-endian `16000 Hz` mono**, enviar chunks de ~`100–250 ms` como JSON `{"user_audio_chunk":"<base64_pcm16>"}`.
   - Paso 5: Procesar mensajes entrantes del WebSocket:
     - `audio` -> decodificar `audio_event.audio_base_64` (PCM16 `16000 Hz`) y reproducir en `AVAudioPlayerNode`.
     - `interruption` -> vaciar inmediatamente el buffer del `AVAudioPlayerNode` (barge-in instantáneo!).
     - `ping` -> responder `{"type":"pong","event_id":...}` para mantener viva la llamada.
     - `user_transcript` / `agent_response` -> actualizar subtítulos en vivo en la vista de llamada.
     - `client_tool_call` -> ejecutar `consultar_zensy_bolivia`, `dividir_vaquita_sala` o `finalizar_llamada_zensy` contra nuestro backend y responder `{"type":"client_tool_result","tool_call_id":"...","result":"...","is_error":false}`.
   - *(Alternativa oficial aún más rápida en Xcode: integrar el SDK oficial Swift de ElevenLabs `ElevenLabsSDK` vía Swift Package Manager pasándole el mismo `signedUrl` y registrando las mismas 3 client tools).*
2. **Normalización de Fotos antes de subir (`PhotosPicker` / Cámara -> `agent/turn`):**
   - Usar `CGImageSourceCreateThumbnailAtIndex` con `kCGImageSourceThumbnailMaxPixelSize: 1280` y `kCGImageSourceCreateThumbnailWithTransform: true`, exportar a JPEG calidad `0.84` (`<= 800 KB`), prefijar `"data:image/jpeg;base64,"`.
   - **Regla UX obligatoria:** Nunca auto-enviar al seleccionar la foto. Mostrar miniatura en la barra del compositor (staging preview) + chips rápidos (*"Perfumes parecidos en Cosmet"*, *"Sillas que combinen con mi sala"*, *"Diagnosticar reparación con egXservicios"*, *"Leer lista de compras"*) para que el usuario escriba su consulta o toque un chip.

---

## 5. Diseño, UI/UX, Paleta Appetite UI 2.6, Assets y Mapeo a iPhone & iPadOS

### 5.1 Assets y Archivos Nativos SwiftUI Ya Incluidos en Este Repositorio
No empiezas desde cero en Xcode — este repo ya incluye:
- **`design-system/appetite/native-tokens/AppetiteTokens.swift`** (1.479 líneas): Tokens Appetite UI 2.6 generados directamente en SwiftUI con `Color.apDynamic(light:dark:)`, colores semánticos, escalas Dynamic Type, radios, espaciados y resortes de movimiento.
- **`mobile/capacitor-share-qr/ios/ZensyShareExtensionViewController.swift`**: Share Extension nativa iOS lista para recibir capturas de QR desde WhatsApp/Galería usando Apple `Vision` (`VNDetectBarcodesRequest`) dentro del presupuesto de `80 MB` RAM y firmar con Secure Enclave.
- **Tipografías con licencia OFL (`apps/ia-bolivia-sandbox/public/fonts/`):** `Inter-Regular.otf`, `Inter-SemiBold.otf`, `InterDisplay-Regular.ttf`, `InterDisplay-Medium.ttf`, `InterDisplay-SemiBold.ttf` (agregar en `Info.plist` bajo `UIAppFonts`, o combinar con **SF Pro / SF Pro Rounded** nativo para sensación 100% Apple).
- **Ícono de marca y Fotos Demo (`apps/ia-bolivia-sandbox/public/`):** `zensy-bo-icon.svg`, `demo-assets/perfume-demo.jpg`, `demo-assets/sala-demo.jpg`, `demo-assets/hogar-fuga-demo.jpg`.
- **1.677 glifos vectoriales Appetite UI 2.6:** `packages/share-qr-ui/src/appetite/allGlyphs.ts` + especificaciones de 114 componentes en `design-system/appetite/specs/components/*.json` y guías nativas en `.agents/skills/appetite-ui/references/native.md` y `platform.md`. En SwiftUI nativo, priorizar **SF Symbols 6** equivalentes para coherencia iOS/iPadOS.

### 5.2 Paleta Exacta de Colores (HEX — Light, Dark y Modo Sol `>= 7:1`)

| Token Semántico | Light Mode (HEX) | Dark Mode (HEX) | Modo Sol Exterior `>= 7:1` | Uso en SwiftUI |
|---|---|---|---|---|
| **Zensy Brand Base** (`--ap-brand-base`) | `#C80053` *(WCAG 5.86:1 con blanco)* | `#D4005A` | `#000000` | Botón primario CTA, tint activo, acento de marca |
| **Zensy Brand Pressed** | `#910034` | `#AD0043` | `#000000` | Estado presionado de botones |
| **Zensy Brand Foreground** (`--ap-brand-fg`) | `#C80053` | `#EB9EBA` | `#000000` | Enlaces subrayados, íconos y texto de marca |
| **Zensy Brand Lighter / Light** | `#FDF2F5` / `#F9E1E7` | `#43121B` / `#5C0421` | `#FFFFFF` / `#F1F5F9` | Chips suaves, resaltado de tienda ganadora |
| **Canvas / Fondo Principal** | `#FFFFFF` | `#0E0E0F` | `#FFFFFF` | Fondo principal de chat y hojas |
| **Fondo Agrupado / Secundario** | `#F4F5F5` | `#242427` | `#FFFFFF` | Canvas agrupado, barras de búsqueda |
| **Superficie Elevada / Borde Suave** | `#E9E9EA` / `#D1D1D6` | `#2F2F31` / `#48484A` | `#F1F5F9` / `#000000` | Separadores, bordes de tarjetas sólidas |
| **Texto Principal** (`strong-950`) | `#0E0E0F` | `#FFFFFF` | `#000000` | Títulos, montos en Bs, cuerpo principal |
| **Texto Secundario** (`sub-700`) | `#48484A` | `#C7C7CC` | `#000000` | Subtítulos, nombres de tienda, unidades |
| **Texto Sutil** (`soft-500`) | `#8E8E93` | `#8E8E93` | `#1E293B` | Timestamps, etiquetas auxiliares |
| **Success (Ahorro / Verificado)** | `#22C55E` (bg `#F0FDF4`, txt `#09361B`) | `#4ADE80` | `#000000` sobre `#FFFFFF` | Ganador de precio, QR verificado, ahorro |
| **Warning (Aviso / Revisión)** | `#FF6900` (bg `#FFF7ED`, txt `#441306`) | `#FF8904` | `#000000` sobre `#FFFFFF` | Destinatario nuevo, horario nocturno, feria estimada |
| **Error / Anti-Quishing / SB-16** | `#FB2C36` (bg `#FEF2F2`, txt `#C10007`) | `#FF6467` | `#990000` sobre `#FFFFFF` | Bloqueo Anti-Quishing, alerta receta médica |
| **Verified / Info** | `#47C2FF` / `#155DFC` | `#68CDFF` / `#60A5FA` | `#000000` | Badges SIAT 13%, info verificada |
| **Chart Series 1..5** | `#C80053`, `#0D9488`, `#2563EB`, `#D97706`, `#7C3AED` | `#EB9EBA`, `#2DD4BF`, `#60A5FA`, `#FBBF24`, `#A78BFA` | Alto contraste | Gráficos de inflación, distribución semanal |
| **Liquid Glass Light (solo cromo iOS)** | `rgba(255,255,255,0.54)` + borde `rgba(255,255,255,0.84)` + blur `28pt` | `rgba(20,24,38,0.56)` + borde `rgba(255,255,255,0.18)` | **Desactivado** (opaco) | Barras flotantes, compositor, pills (en iOS 26 usar `.glassEffect()`, en iOS 18 `.ultraThinMaterial`) |

### 5.3 Reglas Innegociables de Accesibilidad (WCAG 2.2 AA & NFR-34)
1. **Montos de dinero SIEMPRE en superficie sólida opaca:** Toda cifra en `Bs` o `USD` (totales, subtotales, precios unitarios, saldos Zensy, cuotas de vaquita) debe ir sobre fondo opaco (`Color(.systemBackground)` / `#FFFFFF` / `#1C1C1E`), **NUNCA** directamente sobre vidrio translúcido ni degradados. Usar siempre `.monospacedDigit()` (números tabulares).
2. **Contraste:** `>= 4.5:1` en texto normal, `>= 7:1` en Modo Sol. Nunca usar lima/amarillo claro como texto sobre blanco.
3. **Enlaces inline subrayados:** Todos los permalinks a comercios llevan ícono externo + subrayado claro o botón dedicado accesible.
4. **Targets táctiles:** Mínimo `44 × 44 pt` en todos los botones, checkboxes, steppers `+/-` y chips.
5. **Dynamic Type & Reduce Motion:** Respetar `@Environment(\.accessibilityReduceMotion)` y escalar tipografías sin truncar precios.

### 5.4 Pantallas Actuales y Mapeo a App Nativa iPhone e iPadOS

| Pantalla Web Actual | Destino en App Nativa iPhone (Compact) | Destino en App Nativa iPadOS (Regular / `NavigationSplitView`) |
|---|---|---|
| **`/asistente`** (Copiloto limpio, pantalla principal) | **Tab 1: Asistente** — Bienvenida `"¿Qué necesitas resolver hoy?"` con 6 tarjetas principales + pills rápidos + botón **"Ver 100 ideas"** + compositor flotante inferior con **Cámara/Galería (staging 2 pasos)**, **Dictado de Voz** y **Llamada en Vivo**. | **Columna Central** de `NavigationSplitView`: hilo conversacional amplio (`maxWidth: 820pt`) + **Inspector Derecho (`.inspector`)** sincronizado con **"Mi Lista Definitiva"**, comparativa de 5 súpers o **Sala Compartida** en tiempo real. |
| **`/directorio`** (Modo presentación hermético) | **Modo Presentación** (activable desde Perfil para demos ejecutivos con bloqueo biométrico para salir, 11 actos + Salas Compartidas `@9corps.com`). | **Modo Sala de Directorio en iPad** (ideal en horizontal / AirPlay / monitor externo: Guion de 11 actos en Sidebar + Chat & Llamada en vivo al centro + Sala Compartida y votación en vivo a la derecha). |
| **`/`** (Dashboard Consumidor: Súpers, Farmacias, Bóveda QR, SIAT) | **Tab 2: Comparar** (acceso directo a 5 Súpers + 2 Farmacias + Bebidas por Zona) y **Tab 3: Bóveda & QR** (Escudo Anti-Quishing, Pagos P-256, Facturas SIAT F-110 13%, Tipo de Cambio vivo Zensy). | **Sidebar izquierdo** con secciones navegables: Asistente, Salas Compartidas, 5 Supermercados & Farmacias, Hipervales, Bóveda QR & SIAT 13%, Mi Cuenta Zensy. |
| **`/hipervale`** (Emisor + Vista Beneficiario) | **Tab 4: Hipervales** — Optimizador 100%, lista de vales activos, **Modo Caja** (sube `UIScreen.main.brightness = 1.0` automáticamente al abrir y restaura al cerrar, renderiza Code 128B nítido con CoreImage `CICode128BarcodeGenerator`), y botón compartir link zero-app por WhatsApp. | Vista Split: lista de vales/remesas semanales a la izquierda + tarjeta gigante Code 128B + checklist por pasillos a la derecha. |
| **Modales clave** (`ZensyLiveCallModal`, `ZensyPayCheckoutSheet`, `SharedRoomPanel`) | `.fullScreenCover` para Llamada en Vivo (con onda de audio en tiempo real, selector `Alma`/`Cristina`/`Marcus` y auto-cuelgue) y `.sheet` con detents `.medium`/`.large` para **"Pagar con Zensy"** (3 rieles + Face ID Secure Enclave). | `.popover` / `.sheet` centrado de tamaño cómodo en iPadOS + soporte Drag & Drop de fotos desde Fotos/Safari directamente al compositor. |

---

## 6. Roadmap, Pendientes de Producción y Guía de Arranque en la Mac

### 6.1 Ideas Discutidas en Este Chat y Pendientes por Construir / Conectar

1. **App Standalone 100% Nativa SwiftUI (iPhone + iPadOS) — Próximo Sprint en la Mac:**
   - Proyecto Xcode con Swift 6, `@Observable`, `SwiftData` para caché offline de listas/recibos/hipervales, `NavigationSplitView` adaptativo iPhone/iPad, `AppetiteTokens.swift` integrado y `ZensyShareExtensionViewController.swift` conectado como Target de Share Extension.
   - **Capacidades exclusivas Apple recomendadas para el "Wow" nativo:**
     - **Apple Wallet (`.pkpass`)** para guardar Hipervales digitales (Code 128B) con aviso por geolocalización al acercarse a un Hipermaxi.
     - **Live Activities & Dynamic Island (`ActivityKit`)**: estado de llamada de voz en vivo con Zensy, cuenta regresiva de la saga bancaria CIDRE de 70s (`EN_PROCESO` -> `PAGADO`), o tracking de pedido/reparación `egXservicios`.
     - **App Intents & Siri Shortcuts:** *"Oye Siri, dile a Zensy que compare 4 Coca-Colas y 2 leche PIL en Santa Cruz"* o *"¿A cuánto está el dólar hoy en Zensy?"*.
     - **WidgetKit (iPhone / iPad Lock Screen & Home Screen):** Widget de Tipo de Cambio Vivo Zensy (`ZensyLiveFxRateService`), Widget de Saldo / Ahorro Mensual SIAT 13%, y Widget de Radar de Botiquín.
     - **Lector QR nativo ultrarrápido (`DataScannerViewController` / VisionKit)** con detección instantánea de `QR $imple` BCB y veredicto Anti-Quishing háptico (`UINotificationFeedbackGenerator`).
2. **Conexión Productiva con Zensy Core (Requiere Credenciales Prod/Staging de Ingeniería Zensy):**
   - Conectar `ZENSY_OIDC_*` al Identity Provider real de Zensy (OAuth 2.1 + PKCE con `ASWebAuthenticationSession`).
   - Conectar `ZENSY_FORGE_WALLET_URL` + `ZENSY_FORGE_S2S_TOKEN` al servicio `p2p-exchange.backend` para lectura/débito real en micros `10^-6`.
   - Conectar `ZENSY_PAYMENT_MIDDLEWARE_URL` (`Tesabiz` / `CIDRE`) para pagos QR $imple reales en vivo (manteniendo el micro-proxy read-only separado del riel de pago).
3. **Alianzas e Integraciones B2B Directas (Fase 2 -> Producción):**
   - API oficial de emisión/redención de **Hipervale** con Hipermaxi (`ZENSY_HIPERMAXI_B2B_*`).
   - Webhook bidireccional en vivo con **elgenioX / egXservicios** (confirmación de técnico, tracking y factura).
   - Verificación en línea de facturas con **Impuestos Nacionales SIAT Bolivia** (`SIAT_ONLINE_VERIFY_ENABLED=true`).
   - Plantillas aprobadas en **Meta WhatsApp Cloud API** para alertas de botiquín cada 28 días y entregas semanales de Hipervales.
   - Feeds B2B directos con licorerías zonales (stock frío real y polígonos de cobertura) y pensiones ejecutivas de oficina.
4. **Fine-Tuning y Despliegue del Modelo Local Soberano Gemma 4 (`Nubefin v1` / MLOps v2):**
   - Ejecutar `mlops/notebooks/zensy_bolivia_gemma4_v2_kaggle_t4.ipynb` en Kaggle T4 (30 h/semana gratuitas) o Colab Pro con los bundles ya verificados (`nubefin_bolivia_sft_train_v2.jsonl` + `nubefin_bolivia_dpo_pairs_v2.jsonl` + holdout `zensy_bolivia_v17_eval_500.jsonl`).
   - Evaluar en shadow mode (`BOLIVIA_GEMMA4_SHADOW_ENDPOINT_URL`) antes de migrar tráfico desde modelos frontera y evaluar ejecución local en Apple Silicon / iPhone con **MLX Swift** o servidor privado **vLLM**.
5. **Persistencia Multi-Instancia de Salas Compartidas:**
   - Mover `BoliviaElevenLabsAndSharedRoomsEngine` de memoria local a PostgreSQL (tabla nueva en Liquibase `005-...`) o Redis + Server-Sent Events (SSE) / WebSocket para que las salas compartidas sobrevivan a reinicios y múltiples réplicas de Cloud Run.

---

### 6.2 Primeros Pasos al Clonar Este Repositorio en la Nueva Mac

```bash
# 1. Clonar el repositorio privado
git clone https://github.com/memo-rmx/zensy-asistente.git
cd zensy-asistente

# 2. Configurar tus variables locales (copia tus claves reales desde tu gestor de secretos)
cp .env.example .env

# 3. Verificar backend Kotlin (requiere JDK 21)
./gradlew test

# 4. (Opcional) Levantar backend local en http://127.0.0.1:8091 para apuntar el Simulador iOS
set -a && source .env && set +a
./gradlew :services:bolivia-ai-service:run

# 5. (Opcional) Verificar integridad de datasets Gemma 4 v1 y v2
python3 mlops/scripts/verify_mlops_bundle.py --version v1
python3 mlops/scripts/verify_mlops_bundle.py --version v2

# 6. Archivos listos para arrastrar a tu nuevo proyecto Xcode SwiftUI (iOS + iPadOS):
# - design-system/appetite/native-tokens/AppetiteTokens.swift
# - mobile/capacitor-share-qr/ios/ZensyShareExtensionViewController.swift
# - apps/ia-bolivia-sandbox/public/fonts/Inter*.otf y InterDisplay*.ttf
# - apps/ia-bolivia-sandbox/public/demo-assets/*.jpg
# - HANDOFF_IOS.md (este documento) y docs/nubefin-contrato-v1.md
```
