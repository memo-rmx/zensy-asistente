# Política de Privacidad y Protección de Datos Personales (`Zensy Asistente Bolivia`)

- **Versión**: `LEGAL-BO-PRIV-v1.0.0`
- **Fecha de entrada en vigencia**: 27 de noviembre de 2026
- **Ámbito normativo**: Constitución Política del Estado Plurinacional de Bolivia (**Art. 21.2** derecho a la intimidad y privacidad; **Art. 130** *Acción de Protección de Privacidad*), **Ley N° 164** General de Telecomunicaciones, Tecnologías de Información y Comunicación, **Ley N° 453** General de los Derechos de las Usuarias y los Usuarios, y estándares internacionales de privacidad desde el diseño (*Privacy by Design*).

---

## 1. Identidad del Responsable, Contacto y Plazos de Conservación

**Zensy Asistente Bolivia** se opera como un **Laboratorio Tecnológico Independiente de Organización Documental, Prevención Anti-Fraude QR y Asistencia Financiera Informativa** (Domicilio operativo: Santa Cruz de la Sierra, Estado Plurinacional de Bolivia · Canal oficial de privacidad y derechos ARCO: `privacidad-bolivia@zensy-lab.bo`), interoperable mediante protocolos abiertos de identidad federada (`OAuth 2.1 / OpenID Connect`) con el ecosistema Zensy.

Esta plataforma **no es una Entidad de Intermediación Financiera (EIF)**, no capta ahorros del público ni mantiene custodia sobre fondos o cuentas bancarias de las personas usuarias.

**Plazos de conservación**: las sesiones web expiran automáticamente a los `7` días; los retos criptográficos de acceso o firma expiran entre `2` y `5` minutos; los registros de tu Bóveda QR y facturas `SIAT` se conservan únicamente mientras mantengas activa tu cuenta y se eliminan de inmediato cuando ejecutas el borrado en 1 clic.

---

## 2. Datos que Recopilamos (Principio de Minimización Estricta)

Recopilamos únicamente los datos indispensables para prestar el servicio que elijas utilizar:

1. **Datos de Cuenta e Inicio de Sesión**:
   - Si te registras directamente: correo electrónico o número de celular boliviano (`+591`), alias/nombre para mostrar y clave pública criptográfica `ECDSA P-256` de tu llave de acceso de dispositivo (en navegador mediante WebCrypto o en Android nativo mediante *StrongBox*). **Jamás almacenamos tu huella dactilar ni biometría**.
   - Si eliges **"Continuar con Zensy"** (`Log in with Zensy`): recibimos únicamente tu identificador federado opaco (`sub`), nombre verificado, teléfono/correo asociado y nivel general de verificación (`KYC Tier`), mediante flujo seguro `PKCE`. **Nunca recibimos tu contraseña, PIN ni permisos para debitar tu billetera Zensy.**
2. **Datos Operativos de tu Bóveda QR, Facturas `SIAT` y Libro Personal/Gremial**:
   - Cadenas o metadatos de códigos QR que tú decides verificar o guardar en tu Bóveda (cifrados en reposo mediante **`AES-256-GCM`** con autenticación asociada por usuario).
   - Datos públicos fiscales de tus facturas electrónicas (`NIT` emisor, `CUF`, número de factura, fecha e importe) para ayudarte a armar tu **Formulario 110 v4 (`RC-IVA 13%`)**.
   - Apuntes de ingresos/gastos del hogar o de tu negocio gremial y cuotas grupales sin custodia.
3. **Exclusiones Absolutas de Recolección (`Categorías Prohibidas`)**:
   - **Protección de Niñas, Niños y Adolescentes (`SB-15`)**: está técnicamente bloqueado registrar nombres, apellidos, cursos o cédulas de menores de edad en cuotas escolares; solo se admiten códigos alfanuméricos opacos (`ALU-XXXX`).
   - **Privacidad Clínica y Farmacéutica (`SB-16`)**: está bloqueado procesar medicamentos bajo receta médica (`RX`) o diagnósticos de salud.
   - **Basura en Galería (`Zero-Gallery Residue`)**: las imágenes compartidas desde otras aplicaciones se decodifican en memoria volátil y no dejan copias ocultas en tu carrete fotográfico.

---

## 3. Cómo Protegemos tus Datos cuando Usas el Copiloto de Inteligencia Artificial

1. **Sanitización y Tokenización Previa (`0% PII` Saliente)**: antes de consultar proveedores externos de inferencia rápida (`Google Gemini` u `OpenAI`), nuestro motor reemplaza automáticamente montos por marcadores abstractos (`{{metric:m_0}}`) y redacta correos, teléfonos, `CUF`, números de cuenta y cédulas de identidad. Si el filtro detecta cualquier dato personal residual, **bloquea la llamada externa (*fail-closed*)** y responde con reglas locales deterministas.
2. **Retención Cero en Proveedores Externos (`store = false`)**: todas las solicitudes al carril externo rápido viajan con instrucción técnica explícita de **no almacenamiento (`store: false`)**, impidiendo que terceros retengan o entrenen modelos con tus consultas.
3. **Modo Sin IA Siempre Disponible**: puedes desactivar la IA en cualquier momento desde el botón superior **`IA Activa / Modo Sin IA`** sin perder acceso a tu Bóveda QR, Escudo Anti-Quishing ni Organizador `SIAT`.
4. **Entrenamiento Propio `100%` Opcional (`Opt-In` Separado)**: **ningún dato tuyo se utiliza para mejorar nuestros modelos propios (`Gemma 4`) a menos que actives voluntariamente el Consentimiento Granular de IA** en un documento separado y revocable en cualquier instante.

---

## 4. Datos de Terceros en Lecturas `read-qr`

Cuando verificas quién es el destinatario de un código QR antes de pagar (prevención de estafas *quishing*), el Micro-Proxy de Solo Lectura enmascara el número de cuenta (`•••• 8877`) y el documento (`DOC ••••`), calcula únicamente una huella criptográfica irreversible (`HMAC-SHA256`) para verificar comercios oficiales, no guarda registros de texto plano en bitácoras y marca la consulta como **`trainingEligible = false`**.

---

## 5. Tus Derechos Constitucionales (`Art. 130 CPE` / Derechos ARCO) en 1 Clic

En cumplimiento del **Artículo 130 de la Constitución Política del Estado** y la **Ley N° 164**, tienes derecho permanente, gratuito e inmediato desde la sección **`Mi Cuenta y Privacidad`** de la aplicación web a:

1. **Conocer y Descargar (`Portabilidad JSON`)**: descargar en 1 clic una copia íntegra y legible de tus registros, facturas `SIAT`, sesiones activas e historial de consentimientos.
2. **Rectificar y Revocar**: corregir cualquier dato de perfil, cerrar sesiones en otros dispositivos o revocar el consentimiento opcional de IA con efecto inmediato y purga de la cola de entrenamiento.
3. **Eliminar Definitivamente (`Derecho de Cancelación / Borrado Total`)**: borrar en 1 clic tu cuenta, llaves registradas, bóveda QR cifrada y apuntes asociados, sin trabas ni demoras injustificadas.

Consultas o reclamos de privacidad pueden dirigirse en cualquier momento al canal de soporte indicado en **`Mi Cuenta y Privacidad`**.
