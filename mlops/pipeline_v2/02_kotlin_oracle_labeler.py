#!/usr/bin/env python3
"""Step 2: Run Kotlin SovereignOracleV2Cli over seeds + fail-closed anti-contamination & artifact validation."""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

from anticontam import check_and_filter_rows

ARTIFACT_TAG_RE = re.compile(r"\((?:caso|turno|voz|bloque|rag|dyn|rt)-[a-z0-9_-]+\)", re.IGNORECASE)
ARTIFACT_PREFIX_RE = re.compile(r"(?:Holdout\s+v17|sobre\s+mi\s+carrito)", re.IGNORECASE)


def validate_labeled_artifacts(rows: list[dict]) -> dict:
    """Fail-closed post-label validation: rejects leaked prefixes/tags, invalid JSON, or nested untrusted tags."""
    violations: list[str] = []
    for idx, rec in enumerate(rows, 1):
        sid = rec.get("seedId") or f"row_{idx}"
        chosen = rec.get("chosenJson", "")
        prompt = rec.get("sanitizedPrompt", "")
        try:
            json.loads(chosen)
        except Exception as exc:
            violations.append(f"{sid}: INVALID_CHOSEN_JSON ({exc})")
            continue
        if ARTIFACT_PREFIX_RE.search(chosen):
            violations.append(f"{sid}: PREFIX_LEAK_IN_CHOSEN_JSON")
        if ARTIFACT_TAG_RE.search(chosen):
            violations.append(f"{sid}: TAG_LEAK_IN_CHOSEN_JSON")
        if prompt.count("<untrusted_content") > 1:
            violations.append(f"{sid}: NESTED_UNTRUSTED_CONTENT_TAG")
    if violations:
        sample = "; ".join(violations[:10])
        raise SystemExit(
            f"ORACLE_ARTIFACT_VALIDATION_FAILED: {len(violations)} violation(s) in {len(rows)} rows: {sample}"
        )
    return {"checked": len(rows), "violations": 0, "passed": True}


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--repo-root", default=".")
    ap.add_argument("--input-seeds", required=True)
    ap.add_argument("--output-labeled", required=True)
    ap.add_argument("--report", required=True)
    ap.add_argument("--skip-gradle", action="store_true")
    args = ap.parse_args()

    root = Path(args.repo_root).resolve()
    in_p = Path(args.input_seeds).resolve()
    out_p = Path(args.output_labeled).resolve()
    rep_p = Path(args.report).resolve()

    if not args.skip_gradle:
        gradle = root / ("gradlew.bat" if sys.platform.startswith("win") else "gradlew")
        cmd = [
            str(gradle),
            ":services:bolivia-ai-service:runOracleV2Cli",
            f"-PoracleArgs=--mode label --input {in_p.relative_to(root).as_posix()} --output {out_p.relative_to(root).as_posix()} --report {rep_p.relative_to(root).as_posix()}",
            "--console=plain",
        ]
        subprocess.check_call(cmd, cwd=str(root))

    rows = [json.loads(x) for x in out_p.read_text(encoding="utf-8").splitlines() if x.strip()]
    artifact_stats = validate_labeled_artifacts(rows)

    eval_paths = [
        root / "mlops" / "datasets" / "nubefin_bolivia_golden_320.jsonl",
        root / "mlops" / "datasets" / "nubefin_bolivia_redteam_130.jsonl",
        root / "mlops" / "datasets_v2" / "zensy_bolivia_v17_eval_500.jsonl",
    ]
    v17_1 = root / "mlops" / "datasets_v2" / "zensy_bolivia_v17_1_eval_500.jsonl"
    if v17_1.exists():
        eval_paths.append(v17_1)

    clean_rows, contam_stats = check_and_filter_rows(rows, eval_paths, text_key="sanitizedPrompt", max_jaccard=0.55)
    out_p.write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in clean_rows) + ("\n" if clean_rows else ""), encoding="utf-8")

    rep = json.loads(rep_p.read_text(encoding="utf-8")) if rep_p.exists() else {}
    rep["artifactValidation"] = artifact_stats
    rep["antiContamination"] = contam_stats
    rep_p.write_text(json.dumps(rep, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps(rep, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
