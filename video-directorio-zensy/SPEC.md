GOAL:    Que el Directorio perciba en 86 segundos que Zensy Asistente Bolivia no es un chatbot genérico, sino un riel comercial completo conectado al saldo BOB/USD, seguridad Anti-Quishing y crédito fiscal SIAT 13% de Zensy.
OUTPUT:  HyperFrames, 1920 x 1080, 30 fps
TIME:    86.26 s x 30 fps = 2588 frames (guiado exactamente por la locución ElevenLabs Marcus `eleven_multilingual_v2` en español + 0.75 s respiro por escena y 2.45 s de hold final).
LOOK:    Superficie mineral clara #F2F4F9 (izquierda "Antes" en #E4E7EF con regla divisoria sólida 3px #0E0E12);
         tarjetas de producto reales en #FFFFFF con borde estructural 2px #CBD2E1 y sombra física 0 22px 52px rgba(14,14,18,0.12);
         tinta principal #0E0E12, secundaria #373B4A;
         acento único de marca Zensy #C80053 (racionado a una palabra foco, cursor, botón CTA y marco ganador);
         verde fiscal/verificación #065F46 sobre #DCFCE7; rojo bloqueo Anti-Quishing #991B1B sobre #FEE2E2; ámbar Ley 259 #78350F sobre #FEF3C7;
         display InterDisplay 600 (64–80 px, tracking -0.025em), cuerpo e insignias Inter 400/600 (>= 28 px en toda copia legible, cero texto < 28 px);
         capturas 2x HiDPI reales del producto /directorio (v33) sin maquetas inventadas ni rotación 3D.
OBJECTS: Capturas reales 2x HiDPI de /directorio (screen-01..06.png), fotografías reales de sala y fuga doméstica (sala-demo.jpg, hogar-fuga-demo.jpg), ícono oficial de marca (zensy-bo-icon.svg), cursor vectorial SVG 52px que dispara acciones.
MOTION:  Llegada con cola larga (expo.out / power4.out, 0.45–0.65 s), desplazamientos de ventana y zoom suave (power2.inOut, 3.0–6.0 s), salidas rápidas (power3.in, 0.30–0.40 s);
         stagger de bloques 120–180 ms; titulares completamente inmóviles después de aterrizar; cero rebote en UI y cero CSS transform en nodos animados por GSAP.
SHOTS:
  - s1-split-hook       [0.00s - 13.68s | f0-f410]    Pantalla partida Antes (#E4E7EF, 4 fricciones reales) vs. Zensy (#F2F4F9, Saldo + screen-01-directorio-home.png). Cursor clica Saldo Zensy y barre la división. SFX: click.mp3 @ 12.70s.
  - s2-supers-hipervale [13.68s - 25.64s | f410-f769] 6 cadenas por Bs/Litro + BMSC -10% + Hipervale 99% + screen-02-basket-6cadenas.png ampliada con paneo interno suave. SFX: pop.mp3 @ 18.40s.
  - s3-bebidas-zona     [25.64s - 38.06s | f769-f1142] Vertical estrella v33 Bebidas & Licorerías por Zona: screen-03-bebidas-urubo.png (Urubó: Bs 210,70 Hipermaxi 1,6 km + Auto Yango vs. Bs 302,50 PedidosYa Market 7,4 km vs. Bs 327,50 App Licorería -> Ahorro Bs 116,80 + Bodega 24h). SFX: click-soft.mp3 @ 29.50s.
  - s4-vision-voz-sala  [38.06s - 52.02s | f1142-f1561] Composición editorial asimétrica: sala-demo.jpg (Casaideas/Multicenter/Dismac), hogar-fuga-demo.jpg + screen-04-egx-hogar.png (egXservicios Bs 110), Llamada de Voz en Vivo y Sala Compartida @9corps (Bs 0,00 custodia). SFX: whoosh-short.mp3 @ 38.20s.
  - s5-antiquishing     [52.02s - 63.33s | f1561-f1900] Tarjeta QR sospechoso (CARLOS MAMANI CUENTA PERSONAL) interceptada por screen-05-antiquishing-blocked.png (BLOQUEADO POR ESCUDO ANTI-QUISHING + Ley 259). SFX: impact-bass-1.mp3 @ 55.60s.
  - s6-zensy-pay-siat   [63.33s - 77.01s | f1900-f2310] Payoff: cursor pulsa Pagar con Zensy -> screen-06-zensy-checkout-settled.png (Elena Rojas BOB/USD FX, ECDSA P-256, HIPERMAXI S.A. Bs 210,70, SIAT 13% Bs 27,39 Form. 110, B2B Outbox CONFIRMED). SFX: pop.mp3 @ 70.10s.
  - s7-end-card         [77.01s - 86.26s | f2310-f2588] Lockup de marca con zensy-bo-icon.svg + Zensy Asistente Bolivia + claim + URL /directorio en hold limpio de 2.45 s. SFX: whoosh.mp3 @ 77.15s.
BANNED:  Vacío negro/azul oscuro con tarjetas flotantes, glow/neón/partículas, degradados morados o mesh, 3 tarjetas iguales en fila, texto < 28 px, titulares que derivan o flotan tras aterrizar, maquetas inventadas, logo anclado en una esquina durante las escenas.
QA:      Revisar snapshot --review (contact sheets de inicio/mitad de escena, cortes -0.2s/+0.2s y ancho móvil 360px), check --json (0 errores), ffprobe del MP4 final, hyperframes audio --json y 4 fotogramas decodificados reales del MP4.
