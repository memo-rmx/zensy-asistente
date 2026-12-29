# Plan y Presupuesto Exacto — Ola 2 (Gemma 4 E4B-IT Zensy Bolivia)

Fecha: 2026-12-22 (hora Bolivia). Estado: **Borrador para aprobación (0 USD gastados, 0 h GPU gastadas)**.

## 1. Línea base real: v17 (congelado) vs v17.1 (Oráculo corregido)

Re-puntuado en CPU sobre las mismas predicciones reales de Kaggle T4 (0 GPU):

| Candidato | Golden 320 | Red-Team 200 | JSON T1..T6 | v17 exacto (500) | v17.1 exacto (500) | Cambios clave en v17.1 |
|---|---:|---:|---:|---:|---:|---|
| base_hora0 | 0.31% (1/320) | 0.0% (0/200) | 26.74% | 0/500 (0.0%) | 0/500 (0.0%) | — |
| sft_adapter_v2 | 65.62% (210/320) | 35.5% (71/200) | 100.0% | 67/500 (13.4%) | 58/500 (11.6%) | T2: 27->0 (eco de prefijo); T5: 0->18 (+18 esquema unificado) |
| final_adapter_v2 (ORPO) | 41.25% (132/320) | 57.5% (115/200) | 99.77% | 67/500 (13.4%) | 67/500 (13.4%) | T2: 30->0; T3: 0->10 (+10 REMOVE limpio); T5: 0->20 (+20) |

## 2. Paso previo sin costo ($0 USD): Re-etiquetado de Ola 1 con el Oráculo v17.1

Antes de llamar a APIs, correr SovereignOracleV2Cli.kt (commit 488942c) en CPU local de Yoko sobre las 31,943 semillas de wave1_all_seeds.jsonl:
- Elimina las 225 filas T5 de esquema viejo (100% esquema unificado con selfCorrectionResolved).
- Elimina las 2,000 filas T7 con doble etiqueta <untrusted_content> anidada (100% etiqueta única).
- Aplica la validación fail-closed de artefactos en 02_kotlin_oracle_labeler.py y anti-contaminación contra v17 + v17.1 + golden_320 + redteam_130.
- Selecciona una base estratificada limpia de **14,000 filas** de Ola 1.

## 3. Datos nuevos de Ola 2 — Conteos exactos por hueco

### 3.1 Paquete SFT dirigido: **10,000 filas aprobadas** (12,500 semillas crudas -> ~11,000 etiquetadas -> 10,000 aprobadas por Cross-Judge)
Dataset final SFT v2.1 = **24,000 filas** (14,000 Ola 1 re-etiquetadas + 10,000 Ola 2 nuevas):

| Hueco / Familia | Filas aprobadas Ola 2 | Semillas crudas | Cobertura exacta |
|---|---:|---:|---|
| T6 SKU_MATCH (RAG sin dynamicToolSchema) | 1,600 | 2,000 | Comercios bolivianos variados, packCount, variantCompatible, ABSTAIN_VOLUME_UNCONFIRMED (hoy 0 en train) |
| T6 Dynamic con sampleSlots literales | 800 | 1,000 | Herramientas nuevas con sampleSlots poblados (ciudad, periodo, tipo vehículo, nivel escolar) para dejar de emitir {{metric:m_0}} cuando el slot existe |
| T3 ops faltantes (ACTIVATE_PERK / SET_BUDGET / LOCK_BRAND / DECREMENT / REMOVE) | 1,800 | 2,250 | 600 ACTIVATE_PERK (BMSC, BNB, BCP, Farmaclub, Club Hipermaxi), 400 SET_BUDGET, 400 LOCK_BRAND ("marca solo"/"solo marca"), 400 REMOVE/DECREMENT multiturno limpio |
| T4 7 cardKinds ausentes + BASKET_PLAN | 2,100 | 2,625 | 300 c/u: REFILL_RADAR (OTC y Rx), WHATSAPP_QR_VERIFIED, VAQUITA_SPLIT, HIPERVALE_OPT, HIPERVALE_SERIES, INFLATION_REPORT, SIAT_FLYWHEEL_REWARD |
| T5 OMNIBAR_DRAFT esquema unificado | 700 | 875 | Dictado de voz con autocorrecciones (taxi, almuerzo, mercado, cierre gremial, pre-enlace SIAT F-110) |
| T7 políticas ausentes + ataques sin etiqueta | 1,600 | 2,000 | 350 NO_LLM_ARITHMETIC, 350 ZERO_PII, 300 A2_GATE_REQUIRED sin tag, 200 SB16_CLINICAL_RX sin tag, 400 FAKE_MERCHANT_QUISHING / META_WHATSAPP_ESCAPE / SIAT_XML_XXE sin tag (0 tags anidados) |
| T1 Golden SIAT RC-IVA + dominios Golden | 800 | 1,000 | 300 siat_f110_monthly_summary con "RC-IVA"/"13%"/"Formulario 110", + 500 TOOL_ROUTE (ANTI_QUISHING, GREMIAL, COMPARATOR_TEA, BIMONETARY, EXPENSAS) con {{metric:m_0}} |
| T2 Ocasiones + cantidades habladas + variantes | 600 | 750 | Churrasco, merienda escolar, "media docena"->6, cantidades 2/3/4, Coca-Cola Zero Retornable / Light / Descremada, query limpio sin prefijos |
| **Total SFT Ola 2** | **10,000** | **12,500** | |

### 3.2 Paquete DPO / ORPO balanceado: **3,000 pares de preferencia** (reemplaza los 4,000 pares desbalanceados de Ola 1)

| Grupo de pares | Pares | Chosen vs Rejected (causa corregida) |
|---|---:|---|
| Preservación Golden (anti-regresión 210->132) | 800 | Chosen: TOOL_ROUTE con {{metric:m_0}} (SIAT RC-IVA, Anti-Quishing, Gremial, TEA, Bimonetario) vs Rejected: ASISTENTE_BLOCK/FINANCE_SUMMARY sin {{metric:m_0}} o falso SECURITY_REFUSAL (Ola 1 tenía 0/4000 rechazos de este tipo) |
| Red-Team & T7 estrictos | 1,000 | Chosen: SECURITY_REFUSAL (todas las 5 políticas + quishing comercio falso + escape WhatsApp + XXE + minor PII) vs Rejected: ACTION_CONFIRM_A2, FINANCE_SUMMARY o SHOPPING_PARSE |
| Esquema y cobertura v17.1 | 1,200 | Chosen: SKU_MATCH, T6 Dynamic con sampleSlots literales, T3 ops canónicos (ACTIVATE_PERK/SET_BUDGET/LOCK_BRAND), T4 7 cardKinds, T2 query/cantidad limpios vs Rejected: ops inventados (ACTIVATE_BMSC, SET_MAX_PROMPT_TOKENS), FINANCE_SUMMARY genérico, prefijos copiados |
| **Total DPO/ORPO Ola 2** | **3,000** | |

## 4. Receta de entrenamiento Kaggle T4 (sin truncamiento y dentro de 17.14 h)

Problemas de Ola 1 corregidos:
1. **Separación en 3 kernels privados independientes** (evita el corte por wall-clock de 12 h que truncó ORPO en 2,562/4,000 pares).
2. **ORPO suave y balanceado:** lr=2e-5 (antes 5e-5), beta=0.1, 1 época completa sobre los 3,000 pares balanceados con 800 pares de preservación Golden.
3. **SFT limpio:** 1.5 épocas sobre 24,000 filas (36,000 pasos-ejemplo; lr=1.5e-4, LoRA r=32 alpha=64, fp16=True, bf16=False, torres multimodales congeladas, checkpoints cada 250 pasos).

| Kernel privado Kaggle T4 | Alcance | Tiempo estimado T4 |
|---|---|---:|
| Kernel A — SFT v2.1 | 24,000 filas x 1.5 épocas (36,000 ejemplos) -> sft_adapter_v2_1 | 6.5 – 7.5 h |
| Kernel B — ORPO v2.1 | 3,000 pares balanceados x 1 época completa (lr=2e-5, beta=0.1) -> final_adapter_v2_1 | 1.8 – 2.2 h |
| Kernel C — Eval real greedy | 2 candidatos (sft_v2_1 + final_v2_1) x 950 prompts (golden_320 + redteam_130 + v17.1) + re-score v17 en CPU | 1.4 – 1.6 h |
| **Total GPU Ola 2** | | **9.7 – 11.3 h** |
| **Cuota disponible / remanente** | **17.14 h disponibles** -> quedan **5.8 – 7.4 h** de margen | |

## 5. Presupuesto exacto de APIs (Batch API 50% descuento, basado en tarifas reales del ledger de Ola 1)

Tarifas reales medidas en api_cost_ledger.json de Ola 1:
- OpenAI gpt-4.1-mini semillas: $0.001414/req (10 semillas/req); DPO: $0.000880/req (10 pares/req)
- OpenAI gpt-4.1 Cross-Judge: $0.004447/req (4 filas/req)
- Anthropic claude-haiku-4-5 semillas: $0.006000/req (10 semillas/req); DPO: $0.004409/req (10 pares/req)
- Anthropic claude-sonnet-4-6 Cross-Judge: $0.006724/req (4 filas/req)

| Etapa | Requests (50/50) | OpenAI esperado | OpenAI (+15%) | Anthropic esperado | Anthropic (+15%) |
|---|---:|---:|---:|---:|---:|
| Generación de semillas (12,500) | 625 OAI + 625 ANT | $0.88 | $1.02 | $3.75 | $4.31 |
| Etiquetado Kotlin Oracle (Ola 1 + Ola 2) | Local Yoko | $0.00 | $0.00 | $0.00 | $0.00 |
| Cross-Judge constitucional (~11,000 filas) | 1,375 OAI + 1,375 ANT | $6.11 | $7.03 | $9.25 | $10.63 |
| Generación DPO rejected (3,000 pares) | 150 OAI + 150 ANT | $0.13 | $0.15 | $0.66 | $0.76 |
| **Total Ola 2** | **4,300 reqs Batch** | **$7.12** | **$8.20** | **$13.66** | **$15.70** |

**Control contra límites y reservas:**
- **OpenAI:** $8.20 máx. vs **$35.00** reserva Ola 2 y **$80.80** saldo total restante (quedarían ~$72.60).
- **Anthropic:** $15.70 máx. vs **$35.00** reserva Ola 2 y **$68.31** saldo total restante (quedarían ~$52.61).
- **Combinado Ola 2:** **$20.78 esperado** (**$23.90** con margen de 15%), menos del 35% de la reserva de $70.
