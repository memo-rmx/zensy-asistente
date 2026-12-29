#!/usr/bin/env python3
"""Auditable API cost ledger with hard budget caps (OpenAI & Anthropic Batch API -50% + Prompt Caching)."""
from __future__ import annotations

import json
import threading
from datetime import datetime, timezone
from pathlib import Path

_LEDGER_LOCK = threading.Lock()

# Batch API (-50%) USD per 1M tokens (conservative upper-bound public rates)
BATCH_PRICING_PER_1M = {
    "gpt-4.1-mini": {"input": 0.20, "cached_input": 0.05, "output": 0.80},
    "gpt-4o-mini": {"input": 0.075, "cached_input": 0.0375, "output": 0.30},
    "gpt-4.1": {"input": 1.00, "cached_input": 0.25, "output": 4.00},
    "claude-3-5-haiku-latest": {"input": 0.40, "cache_write": 0.50, "cache_read": 0.04, "output": 2.00},
    "claude-3-5-haiku-20241022": {"input": 0.40, "cache_write": 0.50, "cache_read": 0.04, "output": 2.00},
    "claude-haiku-4-5-20251001": {"input": 0.50, "cache_write": 0.625, "cache_read": 0.05, "output": 2.50},
    "claude-sonnet-4-6": {"input": 1.50, "cache_write": 1.875, "cache_read": 0.15, "output": 7.50},
    "claude-sonnet-4-20250514": {"input": 1.50, "cache_write": 1.875, "cache_read": 0.15, "output": 7.50},
}


def compute_cost_usd(
    model: str,
    input_tokens: int,
    output_tokens: int,
    cached_read_tokens: int = 0,
    cache_write_tokens: int = 0,
) -> float:
    rates = BATCH_PRICING_PER_1M.get(model)
    if not rates:
        rates = {"input": 1.50, "cached_input": 0.25, "cache_read": 0.15, "cache_write": 1.875, "output": 7.50}
    # For OpenAI, prompt_tokens includes cached_tokens; for Anthropic, input_tokens excludes cache_read & cache_write.
    billable_in = max(0, input_tokens - cached_read_tokens) if "cached_input" in rates else max(0, input_tokens)
    cost = (billable_in / 1_000_000.0) * rates["input"]
    cost += (cached_read_tokens / 1_000_000.0) * rates.get("cache_read", rates.get("cached_input", 0.0))
    cost += (cache_write_tokens / 1_000_000.0) * rates.get("cache_write", rates["input"])
    cost += (output_tokens / 1_000_000.0) * rates["output"]
    return round(cost, 6)


def load_ledger(path: Path) -> dict:
    return json.loads(path.read_text(encoding="utf-8"))


def enforce_budget_cap(ledger_path: Path, provider: str, wave: str, estimated_usd: float) -> None:
    with _LEDGER_LOCK:
        data = load_ledger(ledger_path)
    caps = data["hardCapsUsd"]
    totals = data["totalsUsd"]
    if provider == "openai":
        if totals["openai"] + estimated_usd > caps["openaiTotalMaxUsd"]:
            raise RuntimeError(f"HARD_CAP_EXCEEDED: OpenAI total would exceed USD {caps['openaiTotalMaxUsd']}")
        if wave == "wave0_pilot":
            w_spent = sum(e["costUsd"] for e in data["entries"] if e["provider"] == "openai" and e["wave"] == "wave0_pilot")
            if w_spent + estimated_usd > caps["wave0OpenaiMaxUsd"]:
                raise RuntimeError(f"HARD_CAP_EXCEEDED: Wave 0 OpenAI would exceed USD {caps['wave0OpenaiMaxUsd']}")
        elif wave in ("wave1", "wave1_topup", "wave1_dpo"):
            w_spent = sum(e["costUsd"] for e in data["entries"] if e["provider"] == "openai" and e["wave"].startswith("wave1"))
            if w_spent + estimated_usd > caps["wave1OpenaiMaxUsd"]:
                raise RuntimeError(f"HARD_CAP_EXCEEDED: Wave 1 OpenAI would exceed USD {caps['wave1OpenaiMaxUsd']}")
            if (caps["openaiTotalMaxUsd"] - (totals["openai"] + estimated_usd)) < caps["wave2ReserveOpenaiUsd"]:
                raise RuntimeError(f"HARD_CAP_EXCEEDED: Wave 2 OpenAI reserve USD {caps['wave2ReserveOpenaiUsd']} violated")
    elif provider == "anthropic":
        if totals["anthropic"] + estimated_usd > caps["anthropicTotalMaxUsd"]:
            raise RuntimeError(f"HARD_CAP_EXCEEDED: Anthropic total would exceed USD {caps['anthropicTotalMaxUsd']}")
        if wave == "wave0_pilot":
            w_spent = sum(e["costUsd"] for e in data["entries"] if e["provider"] == "anthropic" and e["wave"] == "wave0_pilot")
            if w_spent + estimated_usd > caps["wave0AnthropicMaxUsd"]:
                raise RuntimeError(f"HARD_CAP_EXCEEDED: Wave 0 Anthropic would exceed USD {caps['wave0AnthropicMaxUsd']}")
        elif wave in ("wave1", "wave1_topup", "wave1_dpo"):
            w_spent = sum(e["costUsd"] for e in data["entries"] if e["provider"] == "anthropic" and e["wave"].startswith("wave1"))
            if w_spent + estimated_usd > caps["wave1AnthropicMaxUsd"]:
                raise RuntimeError(f"HARD_CAP_EXCEEDED: Wave 1 Anthropic would exceed USD {caps['wave1AnthropicMaxUsd']}")
            if (caps["anthropicTotalMaxUsd"] - (totals["anthropic"] + estimated_usd)) < caps["wave2ReserveAnthropicUsd"]:
                raise RuntimeError(f"HARD_CAP_EXCEEDED: Wave 2 Anthropic reserve USD {caps['wave2ReserveAnthropicUsd']} violated")
    else:
        raise ValueError(f"Unknown provider: {provider}")


def record_batch_cost(
    ledger_path: Path,
    *,
    provider: str,
    wave: str,
    stage: str,
    model: str,
    batch_id: str,
    request_count: int,
    input_tokens: int,
    output_tokens: int,
    cached_read_tokens: int = 0,
    cache_write_tokens: int = 0,
) -> dict:
    with _LEDGER_LOCK:
        data = load_ledger(ledger_path)
        cost_usd = compute_cost_usd(
            model=model,
            input_tokens=input_tokens,
            output_tokens=output_tokens,
            cached_read_tokens=cached_read_tokens,
            cache_write_tokens=cache_write_tokens,
        )
        entry = {
            "timestampUtc": datetime.now(timezone.utc).isoformat(),
            "provider": provider,
            "wave": wave,
            "stage": stage,
            "model": model,
            "batchId": batch_id,
            "requestCount": request_count,
            "inputTokens": input_tokens,
            "cachedReadTokens": cached_read_tokens,
            "cacheWriteTokens": cache_write_tokens,
            "outputTokens": output_tokens,
            "costUsd": cost_usd,
        }
        data["entries"].append(entry)
        oa = round(sum(e["costUsd"] for e in data["entries"] if e["provider"] == "openai"), 6)
        an = round(sum(e["costUsd"] for e in data["entries"] if e["provider"] == "anthropic"), 6)
        data["totalsUsd"] = {"openai": oa, "anthropic": an, "combined": round(oa + an, 6)}
        data["remainingUsd"] = {
            "openai": round(data["hardCapsUsd"]["openaiTotalMaxUsd"] - oa, 6),
            "anthropic": round(data["hardCapsUsd"]["anthropicTotalMaxUsd"] - an, 6),
        }
        ledger_path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        return entry
