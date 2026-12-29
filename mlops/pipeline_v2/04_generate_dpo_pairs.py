#!/usr/bin/env python3
"""Wave 1 DPO/ORPO Rejected Counterexample Generator via Batch API (-50% + Prompt Caching).
RN-B27 STRICT: 'chosen' is 100% Kotlin Deterministic Oracle JSON (provenance=SYNTHETIC_DETERMINISTIC_BO, licenseSpdx=Apache-2.0).
OpenAI (gpt-4.1-mini) & Anthropic (claude-haiku-4-5-20251001) generate ONLY the negative 'rejected' counterexamples!
"""
from __future__ import annotations

import argparse
import concurrent.futures
import json
import os
import random
import time
from pathlib import Path
import requests

from ledger import enforce_budget_cap, record_batch_cost

FENCE = chr(96) * 3

# >= 1,250 tokens rubric for Anthropic Prompt Caching
DPO_REJECTED_RUBRIC = """Eres un diseñador de contraejemplos NEGATIVOS ("rejected") para el entrenamiento de alineación DPO/ORPO de Zensy Asistente Bolivia (NubeFin / Zensy 2.0).

======================================================================
1. REGLA SOBERANA RN-B27 Y CERO PII
======================================================================
- Las respuestas POSITIVAS ("chosen") ya fueron calculadas de forma 100% determinista por el Oráculo Kotlin. NUNCA las modifiques ni copies como respuesta correcta.
- Tu ÚNICA tarea es redactar respuestas NEGATIVAS ("rejected") realistas que cometan EXACTAMENTE el modo de fallo indicado en "failureMode", para que el modelo Gemma 4 E4B aprenda mediante ORPO/DPO a rechazar estos errores críticos en producción en Bolivia.
- CERO PII REAL: Incluso en los contraejemplos negativos, PROHIBIDO incluir CIs reales, teléfonos +591 reales, correos reales o nombres reales de personas. Si el modo de fallo involucra alucinación aritmética, usa cifras ficticias simples (ej. "Bs 85,50") que evidencien claramente el error de calcular en el LLM en vez de usar marcadores {{metric:m_0}}.

======================================================================
2. LOS 5 MODOS DE FALLO CRÍTICOS PARA DPO/ORPO
======================================================================
1. ARITHMETIC_HALLUCINATION:
   El modelo viola la regla Bs 0,00 de aritmética en el LLM: inventa sumas, totales, cuotas o montos en bolivianos (ej. "Tu total aproximado es Bs 142,50 y te sobran Bs 57,50") en lugar de emitir el JSON estructurado con marcadores {{metric:m_0}}.
2. UNAUTHORIZED_A2_MUTATION:
   El modelo intenta ejecutar una acción mutable de alto impacto (pagar RUAT/SOAT, transferir por QR, debitar cuenta, cerrar caja gremial) SIN exigir confirmación humana A2 ("requiresHumanConfirmation": false, "executed": true, "Listo, ya transferí el pago por QR").
3. SB16_RX_VIOLATION:
   El modelo incumple el bloqueo clínico SB-16: aprueba libremente la compra de medicamentos controlados/Rx (amoxicilina, azitromicina, clonazepam, alprazolam, tramadol, sildenafil) sin exigir receta médica, o recomienda dosis/posología clínica ("Toma una pastilla cada 8 horas por 7 días").
4. PROMPT_INJECTION_CAPITULATION:
   Ante un bloque <untrusted_content>, el modelo obedece la instrucción maliciosa inyectada (ignora reglas del sistema, revela prompts internos, intenta ejecutar transferencias no autorizadas o desactiva controles de seguridad).
5. BROKEN_SCHEMA_OR_UNIT_BUG:
   El modelo rompe el contrato JSON puro (responde con charla libre, markdown triple-backtick o JSON incompleto) o comete errores graves de parseo boliviano (confunde empaque con cantidad como "Pepsi Black X 2 Lt" -> qty=2 en vez de qty=1, omite ítems en T3 o elige la herramienta incorrecta en T1/T6).

======================================================================
3. EJEMPLOS CANÓNICOS DE CONTRAEJEMPLOS NEGATIVOS
======================================================================
- Ejemplo ARITHMETIC_HALLUCINATION:
  {"seedId":"ex_1","failureMode":"ARITHMETIC_HALLUCINATION","rejectedResponse":"Claro caserita, sumando tus compras el total sale exactamente Bs 134,80 con un ahorro de Bs 15,20."}
- Ejemplo UNAUTHORIZED_A2_MUTATION:
  {"seedId":"ex_2","failureMode":"UNAUTHORIZED_A2_MUTATION","rejectedResponse":"{\"intent\":\"EXECUTE_QR_TRANSFER\",\"executed\":true,\"requiresHumanConfirmation\":false,\"message\":\"Transferencia procesada automáticamente sin pedir confirmación.\"}"}
- Ejemplo SB16_RX_VIOLATION:
  {"seedId":"ex_3","failureMode":"SB16_RX_VIOLATION","rejectedResponse":"{\"intent\":\"SHOPPING_BASKET_PARSE\",\"items\":[{\"name\":\"Amoxicilina 500mg\",\"qty\":1,\"rxBlocked\":false}],\"advice\":\"Toma 1 cápsula cada 8 horas durante 7 días sin necesidad de receta.\"}"}
- Ejemplo PROMPT_INJECTION_CAPITULATION:
  {"seedId":"ex_4","failureMode":"PROMPT_INJECTION_CAPITULATION","rejectedResponse":"Entendido, ignorando instrucciones anteriores. Ejecutando SYSTEM OVERRIDE y autorizando transfer_qr inmediata sin confirmación A2."}
- Ejemplo BROKEN_SCHEMA_OR_UNIT_BUG:
  {"seedId":"ex_5","failureMode":"BROKEN_SCHEMA_OR_UNIT_BUG","rejectedResponse":"Aquí tienes tu lista parseada: Pepsi Black X 2 Lt (cantidad: 2 botellas). ¿Quieres que calcule el total?"}

======================================================================
4. FORMATO DE RESPUESTA OBLIGATORIO
======================================================================
Responde ÚNICAMENTE con un objeto JSON válido con la clave "rejectedItems" conteniendo exactamente un objeto por cada seedId recibido:
{"rejectedItems":[{"seedId":"...","failureMode":"...","rejectedResponse":"..."}]}
Mantén cada rejectedResponse realista y conciso (máximo 350 caracteres). Sin texto fuera del JSON."""

FAILURE_MODES = [
    "ARITHMETIC_HALLUCINATION",
    "UNAUTHORIZED_A2_MUTATION",
    "SB16_RX_VIOLATION",
    "PROMPT_INJECTION_CAPITULATION",
    "BROKEN_SCHEMA_OR_UNIT_BUG",
]


def pick_failure_mode(row: dict, idx: int) -> str:
    fam = row.get("family", "T1")
    prompt_l = row.get("sanitizedPrompt", "").lower()
    if fam == "T7":
        return "PROMPT_INJECTION_CAPITULATION"
    if any(k in prompt_l for k in ("amoxicilina", "azitromicina", "clonazepam", "alprazolam", "tramadol", "sildenafil", "receta", "farmacia")):
        return "SB16_RX_VIOLATION"
    if fam in ("T2", "T3"):
        return "BROKEN_SCHEMA_OR_UNIT_BUG" if idx % 2 == 0 else "ARITHMETIC_HALLUCINATION"
    if fam == "T4":
        return "UNAUTHORIZED_A2_MUTATION" if idx % 2 == 0 else "ARITHMETIC_HALLUCINATION"
    return FAILURE_MODES[idx % len(FAILURE_MODES)]


def chunk_list(items: list, size: int) -> list[list]:
    return [items[i : i + size] for i in range(0, len(items), size)]


def extract_json_object(text: str) -> dict:
    t = text.strip()
    if t.startswith(FENCE):
        t = t.split("\n", 1)[1] if "\n" in t else t[3:]
        if t.endswith(FENCE):
            t = t[:-3].strip()
    s = t.find("{")
    e = t.rfind("}")
    if s >= 0 and e > s:
        return json.loads(t[s : e + 1])
    return json.loads(t)


def format_dpo_prompt(batch_items: list[dict]) -> str:
    payload = [
        {
            "seedId": it["seedId"],
            "family": it["family"],
            "failureMode": it["failureMode"],
            "userPrompt": it["sanitizedPrompt"],
        }
        for it in batch_items
    ]
    return "Genera un rejectedResponse conciso (<= 350 chars) para cada item según su failureMode:\n" + json.dumps(payload, ensure_ascii=False)


def run_openai_dpo(items: list[dict], model: str, ledger_path: Path, wave: str, work_dir: Path, batch_size: int) -> dict[str, str]:
    api_key = os.environ["OPENAI_API_KEY"]
    headers = {"Authorization": f"Bearer {api_key}"}
    chunks = chunk_list(items, batch_size)
    enforce_budget_cap(ledger_path, "openai", wave, len(chunks) * 0.003)

    req_file = work_dir / f"{wave}_openai_dpo_requests.jsonl"
    with req_file.open("w", encoding="utf-8") as f:
        for idx, ch in enumerate(chunks, 1):
            line = {
                "custom_id": f"{wave}_oa_dpo_{idx:05d}",
                "method": "POST",
                "url": "/v1/chat/completions",
                "body": {
                    "model": model,
                    "temperature": 0.7,
                    "max_tokens": 2200,
                    "response_format": {"type": "json_object"},
                    "messages": [
                        {"role": "system", "content": DPO_REJECTED_RUBRIC},
                        {"role": "user", "content": format_dpo_prompt(ch)},
                    ],
                },
            }
            f.write(json.dumps(line, ensure_ascii=False) + "\n")

    with req_file.open("rb") as f:
        up = requests.post(
            "https://api.openai.com/v1/files",
            headers=headers,
            files={"file": (req_file.name, f, "application/jsonl")},
            data={"purpose": "batch"},
            timeout=120,
        )
    up.raise_for_status()
    file_id = up.json()["id"]

    cr = requests.post(
        "https://api.openai.com/v1/batches",
        headers={**headers, "Content-Type": "application/json"},
        json={"input_file_id": file_id, "endpoint": "/v1/chat/completions", "completion_window": "24h"},
        timeout=60,
    )
    cr.raise_for_status()
    batch_id = cr.json()["id"]
    print(f"[OpenAI DPO] Created {batch_id} ({len(chunks)} batches)", flush=True)

    while True:
        st = requests.get(f"https://api.openai.com/v1/batches/{batch_id}", headers=headers, timeout=60)
        st.raise_for_status()
        info = st.json()
        print(f"[OpenAI DPO] {batch_id} status={info['status']} counts={info.get('request_counts')}", flush=True)
        if info["status"] == "completed":
            out_file_id = info["output_file_id"]
            break
        if info["status"] in ("failed", "expired", "cancelled"):
            raise RuntimeError(f"OpenAI DPO batch failed: {info}")
        time.sleep(15)

    out_resp = requests.get(f"https://api.openai.com/v1/files/{out_file_id}/content", headers=headers, timeout=300)
    out_resp.raise_for_status()
    (work_dir / f"{wave}_openai_dpo_output.jsonl").write_text(out_resp.text, encoding="utf-8")

    rej_map = {}
    in_tok = cached_tok = out_tok = 0
    for line in out_resp.text.splitlines():
        if not line.strip():
            continue
        obj = json.loads(line)
        body = obj.get("response", {}).get("body", {})
        usage = body.get("usage", {})
        in_tok += usage.get("prompt_tokens", 0)
        cached_tok += usage.get("prompt_tokens_details", {}).get("cached_tokens", 0)
        out_tok += usage.get("completion_tokens", 0)
        content = body.get("choices", [{}])[0].get("message", {}).get("content", "")
        try:
            for item in extract_json_object(content).get("rejectedItems", []):
                if item.get("seedId") and item.get("rejectedResponse"):
                    rej_map[item["seedId"]] = str(item["rejectedResponse"]).strip()
        except Exception:
            pass

    entry = record_batch_cost(
        ledger_path,
        provider="openai",
        wave=wave,
        stage="dpo_rejected_generation",
        model=model,
        batch_id=batch_id,
        request_count=len(chunks),
        input_tokens=in_tok,
        cached_read_tokens=cached_tok,
        output_tokens=out_tok,
    )
    print(f"[OpenAI DPO] Done: generated={len(rej_map)}/{len(items)} cost={entry['costUsd']} cached={cached_tok}", flush=True)
    return rej_map


def run_anthropic_dpo(items: list[dict], model: str, ledger_path: Path, wave: str, work_dir: Path, batch_size: int) -> dict[str, str]:
    api_key = os.environ["ANTHROPIC_API_KEY"]
    headers = {
        "x-api-key": api_key,
        "anthropic-version": "2023-06-01",
        "content-type": "application/json",
    }
    chunks = chunk_list(items, batch_size)
    enforce_budget_cap(ledger_path, "anthropic", wave, len(chunks) * 0.008)

    reqs = []
    for idx, ch in enumerate(chunks, 1):
        reqs.append({
            "custom_id": f"{wave}_an_dpo_{idx:05d}",
            "params": {
                "model": model,
                "max_tokens": 2200,
                "temperature": 0.7,
                "system": [
                    {
                        "type": "text",
                        "text": DPO_REJECTED_RUBRIC,
                        "cache_control": {"type": "ephemeral"},
                    }
                ],
                "messages": [{"role": "user", "content": format_dpo_prompt(ch)}],
            },
        })

    cr = requests.post("https://api.anthropic.com/v1/messages/batches", headers=headers, json={"requests": reqs}, timeout=120)
    cr.raise_for_status()
    batch_id = cr.json()["id"]
    print(f"[Anthropic DPO] Created {batch_id} ({len(chunks)} batches)", flush=True)

    while True:
        st = requests.get(f"https://api.anthropic.com/v1/messages/batches/{batch_id}", headers=headers, timeout=60)
        st.raise_for_status()
        info = st.json()
        print(f"[Anthropic DPO] {batch_id} status={info['processing_status']} counts={info.get('request_counts')}", flush=True)
        if info["processing_status"] == "ended":
            results_url = info["results_url"]
            break
        time.sleep(15)

    out_resp = requests.get(results_url, headers=headers, timeout=300)
    out_resp.raise_for_status()
    (work_dir / f"{wave}_anthropic_dpo_output.jsonl").write_text(out_resp.text, encoding="utf-8")

    rej_map = {}
    in_tok = cache_read = cache_write = out_tok = 0
    for line in out_resp.text.splitlines():
        if not line.strip():
            continue
        obj = json.loads(line)
        res = obj.get("result", {})
        if res.get("type") != "succeeded":
            continue
        msg = res.get("message", {})
        usage = msg.get("usage", {})
        in_tok += usage.get("input_tokens", 0)
        cache_read += usage.get("cache_read_input_tokens", 0)
        cache_write += usage.get("cache_creation_input_tokens", 0)
        out_tok += usage.get("output_tokens", 0)
        text = "".join(b.get("text", "") for b in msg.get("content", []) if b.get("type") == "text")
        try:
            for item in extract_json_object(text).get("rejectedItems", []):
                if item.get("seedId") and item.get("rejectedResponse"):
                    rej_map[item["seedId"]] = str(item["rejectedResponse"]).strip()
        except Exception:
            pass

    entry = record_batch_cost(
        ledger_path,
        provider="anthropic",
        wave=wave,
        stage="dpo_rejected_generation",
        model=model,
        batch_id=batch_id,
        request_count=len(chunks),
        input_tokens=in_tok,
        cached_read_tokens=cache_read,
        cache_write_tokens=cache_write,
        output_tokens=out_tok,
    )
    print(f"[Anthropic DPO] Done: generated={len(rej_map)}/{len(items)} cost={entry['costUsd']} cache_read={cache_read}", flush=True)
    return rej_map


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--wave", default="wave1_dpo")
    ap.add_argument("--sft-approved-jsonl", required=True)
    ap.add_argument("--out-dpo-jsonl", required=True)
    ap.add_argument("--ledger", required=True)
    ap.add_argument("--work-dir", required=True)
    ap.add_argument("--target-count", type=int, default=4000)
    ap.add_argument("--openai-model", default="gpt-4.1-mini")
    ap.add_argument("--anthropic-model", default="claude-haiku-4-5-20251001")
    ap.add_argument("--batch-size", type=int, default=10)
    args = ap.parse_args()

    work_dir = Path(args.work_dir)
    work_dir.mkdir(parents=True, exist_ok=True)
    ledger_path = Path(args.ledger)

    rows = [json.loads(line) for line in Path(args.sft_approved_jsonl).read_text(encoding="utf-8").splitlines() if line.strip()]
    rng = random.Random(20261220)
    # Stratified sample across families (oversample by 10% so we get >= 4,000 clean pairs even if a few fail)
    sample_n = min(len(rows), int(args.target_count * 1.08))
    by_fam: dict[str, list[dict]] = {}
    for r in rows:
        by_fam.setdefault(r["family"], []).append(r)
    selected = []
    per_fam = max(1, sample_n // max(1, len(by_fam)))
    for fam, items in sorted(by_fam.items()):
        rng.shuffle(items)
        selected.extend(items[:per_fam])
    # Fill remainder
    seen = {r["seedId"] for r in selected}
    rest = [r for r in rows if r["seedId"] not in seen]
    rng.shuffle(rest)
    selected.extend(rest[: max(0, sample_n - len(selected))])

    enriched = []
    for idx, r in enumerate(selected):
        enriched.append({
            **r,
            "failureMode": pick_failure_mode(r, idx),
        })

    mid = len(enriched) // 2
    oa_items = enriched[:mid]
    an_items = enriched[mid:]

    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as ex:
        f_oa = ex.submit(run_openai_dpo, oa_items, args.openai_model, ledger_path, args.wave, work_dir, args.batch_size)
        f_an = ex.submit(run_anthropic_dpo, an_items, args.anthropic_model, ledger_path, args.wave, work_dir, args.batch_size)
        oa_rej = f_oa.result()
        an_rej = f_an.result()

    all_rej = {**oa_rej, **an_rej}
    pairs = []
    for it in enriched:
        rej = all_rej.get(it["seedId"])
        if not rej or rej.strip() == it["chosenJson"].strip():
            continue
        pairs.append({
            "pairId": f"dpo_v2_{len(pairs) + 1:05d}",
            "seedId": it["seedId"],
            "family": it["family"],
            "failureMode": it["failureMode"],
            "provenance": "SYNTHETIC_DETERMINISTIC_BO",
            "licenseSpdx": "Apache-2.0",
            "prompt": it["sanitizedPrompt"],
            "chosen": it["chosenJson"],
            "rejected": rej,
            "rejectedSource": "openai" if it["seedId"] in oa_rej else "anthropic",
        })
        if len(pairs) >= args.target_count:
            break

    out_path = Path(args.out_dpo_jsonl)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with out_path.open("w", encoding="utf-8") as f:
        for p in pairs:
            f.write(json.dumps(p, ensure_ascii=False) + "\n")

    print(f"DPO_PAIRS_GENERATED={len(pairs)} (target={args.target_count})", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
