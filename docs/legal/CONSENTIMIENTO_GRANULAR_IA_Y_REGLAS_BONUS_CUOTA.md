# Consentimiento Informado Granular para Entrenamiento de IA Soberana y Reglas del Programa `Aporta y Suma Turnos`

- **Versión**: `LEGAL-BO-AI-OPTIN-v1.0.0`
- **Carácter**: **`100%` Voluntario, Independiente y Revocable (`Opt-In` explícito, nunca pre-marcado)**
- **Normativa**: **Art. 130 CPE**, **Ley N° 164** (consentimiento previo y expreso) y **Ley N° 453**.

---

## 1. Tu Servicio Funciona Aunque Digas "NO"

Aceptar este documento **NO es obligatorio** para usar **Zensy Asistente Bolivia**, ni para tu Bóveda QR, ni para tu Organizador Formulario 110, ni para ningún plan gratuito o pago. Por defecto, tu cuenta nace con este permiso **DESACTIVADO (`Opt-Out` por defecto)**.

---

## 2. ¿Qué Pasa Si Activas Voluntariamente este Permiso?

Si activas expresamente el interruptor **`Autorizo aportar trazas anonimizadas (0% PII) para entrenar IA boliviana y ganar turnos extra`**:

1. **Qué sí se guarda para entrenamiento propio (`Gemma 4` Soberano)**:
   - Únicamente las **frases o estructuras de gastos, recibos y reportes de alerta QR que tú confirmes o envíes voluntariamente**, **después** de pasar por nuestro **Tokenizador Automático `Nubefin` (`0% PII`)**, el cual sustituye montos por etiquetas neutras (`{{metric:m_0}}`) y elimina nombres propios, números de cuenta, teléfonos, correos, `CUF` y cédulas de identidad.
   - Ejemplo real de lo que ve el dataset:
     - *Lo que tú dictaste*: `"Anotá 85 bolivianos de verduras en cuenta 4010998877 tel 70012345"`
     - *Lo único que se guarda*: `"Anotá {{metric:m_0}} de verduras en cuenta [REDACTED_ID] tel [REDACTED_PHONE]"`
2. **Qué JAMÁS entra al entrenamiento (ni siquiera con este permiso activo)**:
   - Cuentas bancarias, cédulas, `CUF`, nombres de titulares descifrados por `read-qr` ni conversaciones del canal WhatsApp (`SB-12`).
   - Códigos escolares o cualquier referencia a menores de edad (`SB-15`) ni productos médicos/farmacéuticos sensibles (`SB-16`).
   - Salidas generadas por modelos propietarios de terceros (`RN-B27`).

---

## 3. Reglas Transparentes del Programa `Aporta y Suma Turnos` (`Data-for-Quota`)

Como agradecimiento por ayudarnos a que el asistente entienda mejor los modismos, recibos y comercios de Bolivia, cada aporte válido suma turnos gratuitos inmediatos a tu cuota mensual vigente (hasta un máximo de **`+60` turnos extra por mes calendario**):

| Tipo de Aporte Validado | Recompensa Inmediata | Límite Mensual |
| :--- | :---: | :---: |
| **1. Confirmar o corregir un borrador `A1`** (gasto por voz o texto con modismo local) | **`+3` turnos IA** | Hasta `10` aportes (`+30` turnos) |
| **2. Aportar plantilla limpia de recibo/servicio boliviano** (`0% PII` verificado) | **`+10` turnos IA** | Hasta `2` aportes (`+20` turnos) |
| **3. Reportar patrón de estafa / *quishing* QR anonimizado** | **`+10` turnos IA** | Hasta `1` aporte (`+10` turnos) |

### Condiciones Anti-Spam (Protección de Calidad)
- El sistema verifica automáticamente que el aporte **(a)** supere la validación `0% PII`, **(b)** no sea duplicado de otro texto ya enviado (`hash SHA-256` único) y **(c)** contenga una expresión real y coherente (`>= 4` palabras válidas, sin texto basura repetitivo ni contenido copiado de otros chatbots). Los envíos repetidos o sin sentido no descuentan tu saldo, simplemente no acreditan puntos.

---

## 4. Cómo Revocar en 1 Clic (Efecto Retroactivo sobre la Cola)

Puedes apagar el interruptor en cualquier momento desde **`Mi Cuenta y Privacidad`** o **`Planes y Bonus IA`**. Al revocarlo:
1. Cesan de inmediato nuevos registros desde ese segundo.
2. **Se purgan automáticamente todas tus trazas anonimizadas pendientes en la bandeja de salida (`Nubefin Outbox`)** antes del siguiente ciclo de entrenamiento.
3. Conservas todos los turnos que ya hubieras utilizado sin penalización alguna.
