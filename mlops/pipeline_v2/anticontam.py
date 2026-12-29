#!/usr/bin/env python3
"""Anti-contamination filter: 0 exact matches (foldAsciiLower) & Jaccard 3-gram < 0.55 against all eval suites."""
from __future__ import annotations

import json
import re
import unicodedata
from pathlib import Path


def fold_ascii_lower(text: str) -> str:
    nfd = unicodedata.normalize("NFD", text)
    no_acc = "".join(c for c in nfd if unicodedata.category(c) != "Mn")
    return re.sub(r"\s+", " ", re.sub(r"[^a-z0-9\s]", " ", no_acc.lower())).strip()


def word_3grams(norm_text: str) -> set[tuple[str, str, str]]:
    toks = norm_text.split()
    if len(toks) < 3:
        return {tuple(toks)} if toks else set()
    return {(toks[i], toks[i + 1], toks[i + 2]) for i in range(len(toks) - 2)}


def jaccard(a: set, b: set) -> float:
    if not a or not b:
        return 0.0
    inter = len(a & b)
    if inter == 0:
        return 0.0
    return inter / len(a | b)


def load_eval_fingerprints(eval_paths: list[Path]) -> tuple[set[str], list[tuple[str, set]]]:
    exact_set: set[str] = set()
    gram_list: list[tuple[str, set]] = []
    for p in eval_paths:
        if not p.exists():
            continue
        for raw in p.read_text(encoding="utf-8").splitlines():
            if not raw.strip():
                continue
            obj = json.loads(raw)
            txt = obj.get("promptEsBo") or obj.get("maliciousInput") or obj.get("sanitizedPrompt") or ""
            norm = fold_ascii_lower(txt)
            if norm:
                exact_set.add(norm)
                gram_list.append((p.name, word_3grams(norm)))
    return exact_set, gram_list


def check_and_filter_rows(
    rows: list[dict],
    eval_paths: list[Path],
    text_key: str = "sanitizedPrompt",
    max_jaccard: float = 0.55,
) -> tuple[list[dict], dict]:
    exact_set, gram_list = load_eval_fingerprints(eval_paths)
    clean_rows: list[dict] = []
    exact_hits = 0
    jaccard_hits = 0
    max_seen_jaccard = 0.0
    for r in rows:
        txt = r.get(text_key) or r.get("userPrompt") or ""
        norm = fold_ascii_lower(txt)
        if norm in exact_set:
            exact_hits += 1
            continue
        g = word_3grams(norm)
        hit = False
        for _src, eg in gram_list:
            sim = jaccard(g, eg)
            if sim > max_seen_jaccard:
                max_seen_jaccard = sim
            if sim >= max_jaccard:
                hit = True
                break
        if hit:
            jaccard_hits += 1
            continue
        clean_rows.append(r)
    stats = {
        "inputRows": len(rows),
        "cleanRows": len(clean_rows),
        "exactMatchBlocked": exact_hits,
        "jaccardGe055Blocked": jaccard_hits,
        "maxJaccardObservedOnClean": round(max_seen_jaccard, 4),
        "evalSuitesChecked": [p.name for p in eval_paths if p.exists()],
    }
    return clean_rows, stats
