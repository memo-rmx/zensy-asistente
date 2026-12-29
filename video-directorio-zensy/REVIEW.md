# Review — Video Ejecutivo Directorio «Zensy Asistente Bolivia»

## 1. Decisiones creativas tomadas (e historias no construidas)
- **Dirección construida:** Fusión **Historia A + B** elegida por el usuario (`1920×1080 @ 30 fps`, `86.26 s`, `2.588` fotogramas), combinando la apertura en pantalla partida Antes vs. Después y amplitud comercial multi-vertical de **B** (6 cadenas de supermercados/farmacias + Hipervale 99%, nuevo vertical `v33` Bebidas & Licorerías por Zona en Urubó, Visión Multimodal + `egXservicios`, Llamada de Voz y Sala Compartida `@9corps`) con el cierre transaccional real de **A** (Escudo Anti-Quishing BCB/ASFI + Checkout Zensy `BOB`/`USD FX` firmado con ECDSA P-256 + Crédito Fiscal 13% SIAT Form. 110).
- **Historia no construida:** Opción C (*Radiografía en reversa desde el recibo liquidado hacia la voz*).
- **Estética y fidelidad al producto:** Superficie mineral luminosa `#F2F4F9` de `BoardDirectorioApp` con acento único `#C80053`, fuentes reales del producto (`InterDisplay` 600 y `Inter` 400/600), 6 capturas `2x` HiDPI reales de `/directorio` (`v33`) y fotografías reales de sala y plomería doméstica; cero maquetas inventadas y cero patrones prohibidos (sin vacío oscuro, sin neón, sin grillas repetitivas de 3 tarjetas).

## 2. Qué se midió y qué se inspeccionó visualmente
- **`hyperframes check --json` (revisión `12bd5eb1`):** `0` errores y `0` advertencias en `lint` (8 archivos), `runtime`, `layout` (10 muestras + 23 pruebas de solapamiento), `contrast` (`46/46` WCAG AA aprobados), `craft` (`599` muestras a lo largo de `86.26 s`) y `audio`.
- **Revisión visual (`snapshot --review` + `contact-sheet.jpg`):**
  - P1 corregido en `s2`–`s7`: se eliminaron los 3–5 fotogramas iniciales en blanco en el `t=0` de cada corte iniciando las capas principales con presencia visible desde el fotograma 0.
  - P1 corregido en `s4`: se redujo la altura del contenedor de foto de sala de `360px` a `310px` para dar margen holgado al subtítulo `Casaideas · Multicenter · Dismac · Cosmet`.
  - P1 corregido en `s3`: se cambió el ajuste de `screen-03-bebidas-urubo.png` a `object-fit: contain` para preservar íntegro el encabezado `Urubó · Colinas del Urubó`.
  - P1 corregido en `s6`: se amplió el encuadre del comprobante real liquidado (`scale: 1.14 → 1.22`) hasta el final de la escena eliminando `dead_stretch`.
- **Audio (medido, NO escuchado por oído humano):** Locución en español latinoamericano generada con ElevenLabs (`Marcus · eleven_multilingual_v2`), normalizada a `-16 LUFS / -1.5 dBTP` con `ffmpeg`, y pista instrumental `Soft Corporate` de `MusicLFiles` (`CC BY 4.0`) con ducking automatizado (`0.12–0.14` bajo voz, `0.24–0.32` en transiciones y cierre) más 7 efectos de sonido puntuales sincronizados. El audio final del `.mp4` se verifica numéricamente con `ffprobe` y `hyperframes audio --json`, no por audición humana.

## 3. Plano más mejorable con más tiempo
- `s2-supers-hipervale` podría enriquecerse en una versión v2 incorporando una captura adicional en primer plano del código de barras `Code 128B` del Hipervale emitido junto a la matriz de 6 cadenas.

## 4. Advertencias conservadas a propósito
- Ninguna: `check --json` cerró con `0` errores y `0` advertencias; `s7-end-card` lleva `data-hold="true"` para sostener el cierre y el CTA `/directorio` durante `2.45 s` inmóviles.
