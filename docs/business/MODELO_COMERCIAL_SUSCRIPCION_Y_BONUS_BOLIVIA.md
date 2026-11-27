# Estudio de Unit Economics, Suscripción Mensual en `Bs`, Promociones y Programa `Data-for-Quota` (`Zensy Asistente Bolivia`)

- **Versión**: `BIZ-BO-PRICING-v1.0`
- **Moneda de Facturación y Cobro**: Bolivianos (`Bs` / `BOB`) vía `QR $imple` interoperable (cero fricción cambiaria USD ni recargos por compras en el exterior).
- **Marca visible**: **Zensy Asistente Bolivia** *(operado como Laboratorio Tecnológico Independiente en interoperabilidad federada con Zensy)*.

---

## 1. Diagnóstico del Usuario Boliviano y Disposición de Pago (2025–2026)

1. **Hábito QR consolidado (`52%` de pagos `< Bs 50`)**: el usuario boliviano paga a diario por `QR $imple` montos de `Bs 5` a `Bs 40` sin fricción, pero **desconfía fuertemente de cargos automáticos recurrentes en tarjeta internacional (`USD 10–20`)** tanto por comisiones bancarias/cupos en dólares como por temor a no poder cancelar.
2. **Ancla de valor tangible inmediato (`RC-IVA 13%` y `Caja Gremial`)**:
   - Un asalariado que presenta su **Formulario 110 v4** recupera el **`13%`** de sus facturas válidas. **Una sola factura olvidada o mal vinculada de `Bs 150` equivale a `Bs 19,50` de impuesto ahorrado** — es decir, el **Plan Personal (`Bs 19/mes`, o `Bs 9,90` Fundador)** se paga solo con **1 factura al mes**.
   - Un comerciante o gremial que evita **1 sola estafa de comprobante QR falso o sustitución Anti-Quishing** ahorra entre `Bs 80` y `Bs 500` en un solo evento.

---

## 2. Costos Unitarios Reales (*Unit Economics*) por Usuario Activo

| Componente Técnico | Costo Real Estimado | Supuesto Conservador (Uso 100% de Cuota) |
| :--- | :--- | :--- |
| **Turno IA Carril Caliente (`Gemini 3.8 Flash` `store=false` / `OpenAI gpt-5-mini`)** | `~Bs 0,0065` por turno (`~380` tok in + `~90` tok out + `thinking=low`) | Baja progresivamente hacia `Bs 0,0008` conforme las `24` tools se auto-gradúan a `Gemma 4 E4B` soberano |
| **Cómputo Cloud Run + SQL + Almacenamiento Bóveda Cifrada** | `~Bs 0,45 / usuario activo / mes` | Contenedor `distroless` compartido + almacenamiento de metadatos sanitizados |
| **Escudo Anti-Quishing, Decodificador QR Offline (`< 200 ms`) y Reglas SIAT** | **`Bs 0,00` marginal** | Ejecución `100%` determinista en cliente/servidor sin consumir tokens LLM |

### Margen Bruto por Plan (Escenario Pesimista: usuario consume el `100%` de su cuota mensual)

| Plan | Precio Regular | Promo Primeros `500` Fundadores (12 meses congelado) | Turnos IA Incluidos | Costo Máximo IA + Infra (`100%` uso) | Margen Bruto (Promo Fundador) | Margen Bruto (Precio Regular) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **1. Plan Base Gratuito** | **`Bs 0 / mes`** | `Bs 0 / mes` | `25` / mes | `Bs 0,61` | Inversión CAC orgánico | Inversión CAC orgánico |
| **2. Plan Personal & F-110** | **`Bs 19 / mes`** *(o `Bs 180 / año`)* | **`Bs 9,90 / mes`** *(o `Bs 99 / año`)* | `250` / mes | `Bs 2,08` | **`79,0%`** (`+Bs 7,82`) | **`89,1%`** (`+Bs 16,92`) |
| **3. Plan Mi Negocio Gremial** | **`Bs 39 / mes`** *(o `Bs 370 / año`)* | **`Bs 25,00 / mes`** *(o `Bs 249 / año`)* | `600` / mes | `Bs 4,35` | **`82,6%`** (`+Bs 20,65`) | **`88,8%`** (`+Bs 34,65`) |
| **Recarga Suelta Prepago QR** | **`Bs 5` por recarga** *(sin suscripción)* | `Bs 5` (`+80` turnos, vigencia `60` días) | `+80` turnos | `Bs 0,55` | **`89,0%`** (`+Bs 4,45`) | **`89,0%`** (`+Bs 4,45`) |

---

## 3. Detalle de Qué Incluye Cada Plan

### A. Plan Gratuito (`Bs 0 / mes`) — *Seguridad Pública y Adquisición Viral*
- **Escudo Anti-Quishing ilimitado** y Bóveda QR de 6 estados (`0` basura en Galería).
- **Modo Sin IA (`100%` determinista) siempre ilimitado**: nunca se bloquea la Bóveda ni la firma con huella aunque se agoten los turnos IA.
- Hasta **`15` facturas SIAT / mes** en el organizador Formulario 110 v4.
- **`25` turnos/borradores IA al mes** + acceso completo al programa **Aporta y Suma Turnos (`Data-for-Quota`)**.

### B. Plan Personal & F-110 (`Bs 19 / mes` · Fundadores `Bs 9,90 / mes`)
- **Facturas SIAT, XML y exportación ZIP para Contador ilimitadas** con alerta proactiva al día 20 y control de ventana de `120` días.
- **Lectura OCR de recibos físicos** (luz `CRE/DELAPAZ/ELFEC`, agua, telecomunicaciones) y recordatorios de servicios/expensas/colegios (`0` PII de menores).
- **`250` turnos/borradores IA al mes** (voz + foto + texto en Omnibarra) y hasta `2` dispositivos activos.

### C. Plan Mi Negocio / Gremial Pro (`Bs 39 / mes` · Fundadores `Bs 25,00 / mes`)
- Todo el Plan Personal + **Cierre Diario `Mi Negocio vs. Mi Hogar` sobre 1 solo libro mayor**.
- Conciliación asistida de comprobantes QR mostrados en mostrador, cuadernos grupales (`Pasanaku 0-custodia` y expensas directas al beneficiario) y exportación contable CSV/ZIP.
- **`600` turnos/borradores IA al mes** y hasta **`3` dispositivos con llave hardware (`StrongBox / Passkey`)**.

---

## 4. Promociones Estratégicas y Palancas de Crecimiento que Multiplican Conversión

1. **Club Primeros `500` Fundadores (`Precio Congelado 12 Meses`)**:
   - Contador público transparente de cupos restantes (`500` plazas iniciales): `Bs 9,90/mes` en Personal (`48%` de descuento) y `Bs 25,00/mes` en Mi Negocio (`36%` de descuento), garantizados por 12 meses continuos mientras mantenga su cuenta activa.
2. **Beneficio Exclusivo `"Continuar con Zensy"` (`Log in with Zensy`)**:
   - Todo usuario que inicie sesión o vincule su identidad verificada de Zensy recibe automáticamente **`+50` turnos IA mensuales de cortesía** + **30 días de prueba del Plan Personal sin tarjeta** (`Bs 0,32` de costo real para nosotros a cambio de CAC `Bs 0` y retención cruzada para Zensy).
3. **Recarga Suelta por QR `$imple` (`Bs 5 = +80 turnos`, Cero Renovación Automática)**:
   - Diseñada específicamente para la idiosincrasia boliviana: si un usuario del Plan Gratuito está el día 19 cerrando su Formulario 110 y necesita más turnos, paga **`Bs 5` con cualquier app bancaria por QR** como quien compra un paquete prepago de megas, sin atarse a un cobro mensual.
4. **Programa *"Aporta Datos Limpios y Suma Turnos"* (`Data-for-Quota` para entrenar `Gemma 4`)**:
   - Permite ganar hasta **`+60` turnos IA adicionales cada mes** (o **1 reset extra de `+25` turnos**) aportando señales estructuradas que entrenan directamente a `Gemma 4` soberano bajo licencia limpia (`Apache-2.0` / `CONSENTED_USER_ANONYMIZED`):
     - **`+3` turnos** por cada borrador `A1` de gasto/voz/recibo **revisado y confirmado** por el humano (`máx. 10/mes = +30 turnos`).
     - **`+10` turnos** por aportar un **formato estructurado nuevo de recibo o glosa comercial boliviana** que pase validación de esquema y sanitización `0% PII` (`máx. 2/mes = +20 turnos`).
     - **`+10` turnos** por **reporte estructurado de intento de *quishing* / estafa QR** (solo patrón de engaño anonimizado, sin datos bancarios crudos, `máx. 1/mes = +10 turnos`).
   - **5 Guardarraíles Anti-Abuso / Anti-Envenenamiento de Dataset**:
     1. Requiere **Consentimiento Granular `Opt-In` activo** (separado de T&C).
     2. Pasa obligatoriamente por el **Tokenizador `{{metric:*}}` (`zeroPiiVerified = true`)**; si contiene CIs, cuentas, teléfonos, correos, datos de menores (`SB-15`) o salud/recetas (`SB-16`), se rechaza antes de guardar.
     3. **Deduplicación criptográfica (`SHA-256` sobre plantilla normalizada)**: subir el mismo texto dos veces otorga `0` puntos.
     4. **Filtro de longitud y entropía léxica mínima** (`>= 4` palabras reales en español/modismos bolivianos; cadenas como `"aaaa 10 bs"` se descartan).
     5. **Nunca acepta textos pegados de otros chatbots ni del canal WhatsApp (`RN-B27` / `SB-12`)**.
5. **Referido Vecinal / Gremial (`Invita a 1 colega`)**:
   - Cuando un comerciante o compañero de oficina se registra con código de referido y verifica su primer QR o factura F-110, ambos reciben **`+30` turnos IA** (`costo real Bs 0,39` por usuario adquirido).
