# Investigación UX/UI Web Operacional (Desktop + Móvil Bolivia) y Contraste Directo con GrokBot (Solo)

**Producto:** `Zensy Asistente Bolivia` — Web Operacional (Navegador Desktop + Móvil PWA)  
**Fecha:** 27 de noviembre de 2026  
**Alcance de investigación:** Estudio propio de ergonomía Fintech LATAM/Bolivia + **contraste directo con `GrokBot` en solitario** (`Job ID: 03bc292f-4060-4372-ac30-f100f55c8061`, ejecutado sin `Dot` y sin `Jarvis`).

---

## 1. Hallazgos Propios: Realidad del Usuario Web y Móvil en Bolivia (2025–2026)

1. **Dos momentos de uso claramente distintos (Desktop vs. Móvil Calle)**:
   - **Móvil (`< 740px`, Android gama media Chrome, 4G variable, sol directo en La Paz / El Alto / Cochabamba / mercados SCZ)**: más del `52%` de los pagos `QR $imple` en Bolivia son menores a `Bs 50`. El usuario necesita **veredicto inmediato en 2 segundos** (*¿Es la cuenta oficial del comercio o es estafa Quishing?*), botones de al menos `48px`, alto contraste (`Modo Sol >= 7:1`), cero animaciones pesadas y carga inicial `< 90 KB` gzip.
   - **Desktop / Laptop (`>= 1024px`, oficina / casa / contador)**: el asalariado boliviano arma su **Formulario 110 v4 (`RC-IVA 13%`)** antes del día `20` revisando facturas electrónicas `SIAT`, y el comerciante/gremial revisa su cierre de ventas QR vs. gastos del hogar y exporta respaldos `CSV / ZIP`. En escritorio, una interfaz de una sola columna desperdicia pantalla; el patrón óptimo (`Wise` / `Stripe` / `Nubank Web`) es **barra lateral izquierda de navegación + área central de trabajo amplia + panel derecho vivo del Copiloto IA**.
2. **Transición de *"Laboratorio Demo"* a *"Producto Web Operacional"***:
   - Un usuario real se confunde o desconfía si en la cabecera principal ve controles internos de ingeniería (`Shell: Sandbox Autónomo`, `Estado UI: Populated`, `Reset Demo`, `8` pestañas numeradas con códigos técnicos).
   - **Solución arquitectónica**: cabecera limpia centrada en el usuario (`Zensy Asistente Bolivia` + aviso claro `Laboratorio Independiente · Bs 0,00 en custodia`, selector `[Mi Hogar | Mi Negocio]`, botón de cuenta **`Continuar con Zensy`** / plan activo, **`Planes en Bs`** y **`Privacidad y Legal`**), agrupando los módulos secundarios y controles de diagnóstico bajo un panel colapsable **`Más módulos y herramientas avanzadas`** que mantiene `100%` accesibles los selectores de QA/E2E sin ensuciar la vista principal.

---

## 2. Informe Recibido de `GrokBot` (100% Solo, sin `Dot` ni `Jarvis`)

> **Fuente verificada:** Respuesta directa de `GrokBot` (`Job ID: 03bc292f-4060-4372-ac30-f100f55c8061`, `2026-11-27 05:47 UTC`):
>
> - **1) Look & Feel:** *"Sobrio y confiable, no 'fintech gringa'. Fondo claro/crema, texto oscuro de alto contraste (sol en calle), 1 color de marca + verde/rojo bolivianos solo para estados. Tipografía del sistema (`0 KB` de fuentes), botones `>= 48px`, español boliviano claro, montos `'Bs 19'`, fechas `dd/mm/aaaa`, iconos SVG inline, cero fotos stock, sin animaciones pesadas."*
> - **2) Layout y Conversión:**
>   - *Móvil (`< 740px`):* *"1 columna, barra/CTA accesible `'Continuar con Zensy'` + opción `'Probar sin registro'`, planes en tarjetas apilables con el plan **Fundador** resaltado, PWA/offline, `< 90 KB` gzip total."*
>   - *Desktop (`>= 1024px`):* *"Paneles divididos: flujo/navegación + vista operativa `F-110 SIAT` paso a paso y cierre gremial (tabla, exportar respaldos) + Copiloto. Planes: `Bs 0` / `Bs 19 (Fundador 9,90)` / `Bs 39 (Fundador 25)`; recarga QR `Bs 5`; bonus de turnos por compartir datos solo con `0% PII` explicado en 1 línea y `opt-in`."*
> - **3) Qué evitar sí o sí en Bolivia:** *"Pedir tarjeta internacional/USD o KYC invasivo al inicio; exigir solo tarjeta (priorizar QR/transferencia); muros de registro antes de probar; textos en inglés o jerga; precios en USD; dark patterns o suscripción con débito automático oculto; captchas pesados; scripts de terceros/tracking; promesas legales o tributarias absolutas (poner 'orientativo, valida en SIAT')."*

---

## 3. Matriz de Contraste y Decisiones de Diseño Adoptadas

| Dimensión | Investigación Propia | Recomendación `GrokBot` (Solo) | Decisión Final Implementada |
| --- | --- | --- | --- |
| **Estética y Superficies** | Superficies sólidas opacas para montos (`NFR-34`), `tabular-nums`, Modo Sol `>= 7:1` y Modo Oscuro OLED | Fondo claro/crema sobrio, `0 KB` web-fonts, SVG inline, `>= 48px` táctil, cero look *"fintech gringa"* | **Adoptado combinado**: paleta sobria marfil/blanco con cifras en superficie 100% opaca, tipografía nativa `tabular-nums`, `0 KB` fuentes externas y Modo Sol/Oscuro en 1 toque |
| **Navegación Desktop vs. Móvil** | Desktop 3 zonas (`Rail + Trabajo + Copiloto`); Z Fold 7 (`>= 740px`) doble panel; Móvil (`< 740px`) barra inferior de 4 accesos | Móvil 1 columna + CTA claro; Desktop paneles divididos con foco en F-110 SIAT y cierre gremial | **Adoptado combinado**: Rail lateral en Desktop (`>= 1024px`), panel dual en Z Fold 7 (`740–1023px`), barra inferior fija de pulgar en Móvil (`< 740px`) y herramientas avanzadas colapsadas |
| **Entrada y Cuentas** | `Continuar con Zensy` (`PropelAuth OIDC + PKCE S256`) + Celular `+591`/Email OTP + Passkey `P-256` | No poner muro de registro inicial; ofrecer `"Continuar con Zensy"` + `"Probar sin registro"` sin pedir tarjeta | **Adoptado combinado**: la web abre lista para probar sin muro forzado, con botón destacado **`Continuar con Zensy`** (`+50` turnos/mes heredados) y acceso OTP/Passkey |
| **Precios, Cobro y Bonus IA** | Unit economics `79%–89%` margen bruto con `Bs 0` (`25` turnos), `Bs 19/9,90` (`250`), `Bs 39/25` (`600`), Pack `Bs 5` (`+80`) | Mostrar precios solo en `Bs`, resaltar `Fundador`, pago por `QR $imple` sin cobro recurrente oculto y bonus `0% PII` en 1 línea | **Adoptado al 100%**: tarjetas claras en `Bs`, cupos `Fundadores 500`, recarga suelta `QR Bs 5` sin renovación automática y caja interactiva **`Aporta y Suma Turnos (0% PII)`** |
| **Blindaje Regulatorio** | Marca `Zensy Asistente Bolivia` + aviso de Laboratorio Independiente (`Bs 0,00` custodia) + 4 políticas SHA-256 | Evitar promesas tributarias absolutas (*"orientativo, valida en SIAT"*) y cero trackers externos | **Adoptado al 100%**: cintillo visible `Laboratorio Independiente · Bs 0,00 custodia · Orientativo SIAT`, `CSP` estricta sin trackers y Centro Legal/ARCO integrado |
