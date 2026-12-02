#!/usr/bin/env python3
"""Fail-closed verifier (`python -O` safe) for Sovereign Gemma 4 dataset bundle, Kaggle metadata, and Notebook AST."""

from __future__ import annotations

import ast
import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATASET_DIR = ROOT / "mlops" / "datasets"
NOTEBOOK_PATH = ROOT / "mlops" / "notebooks" / "zensy_bolivia_gemma4_unsloth_qlora_kaggle_colab.ipynb"
KAGGLE_KERNEL_PATH = ROOT / "mlops" / "kaggle" / "kernel-metadata.json"
KAGGLE_DATASET_PATH = DATASET_DIR / "dataset-metadata.json"

REQUIRED_BUNDLE_FILES = {
    "nubefin_bolivia_sft_train.jsonl",
    "nubefin_bolivia_sft_train.parquet",
    "nubefin_bolivia_golden_320.jsonl",
    "nubefin_bolivia_redteam_130.jsonl",
    "mlops_training_manifest.json",
}

TOKEN_RE = re.compile(r"\{\{metric:m_\d+\}\}")
PUBLIC_STATUTE_RE = re.compile(r"\b(?:Formulario\s+110|F-110|Ley\s+393|siat_f110_monthly_summary|siat_check_120d_validity)\b", re.IGNORECASE)
RESIDUAL_DIGITS_RE = re.compile(r"\d{3,}")
SEPARATED_DIGITS_RE = re.compile(r"(?<!\d)\d(?:[\s.\-]?\d){4,19}(?!\d)")
BOLIVIA_PHONE_RE = re.compile(r"(?<!\d)(?:\+?591[\s.\-]*)?[2-467](?:[\s.\-]?\d){7}(?!\d)")
EMAIL_RE = re.compile(r"[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}")
CUF_RE = re.compile(r"\b[A-Fa-f0-9]{16,128}\b")


def fail(msg: str) -> None:
    raise SystemExit(f"MLOPS_VERIFY_FAILED: {msg}")


def has_sft_report_to_none(trees: list[ast.Module]) -> bool:
    for tree in trees:
        for node in ast.walk(tree):
            if isinstance(node, ast.Call) and getattr(node.func, "id", "") == "SFTConfig":
                for kw in node.keywords:
                    if kw.arg == "report_to" and isinstance(kw.value, ast.Constant) and kw.value.value == "none":
                        return True
    return False


def main() -> int:
    kernel_meta = json.loads(KAGGLE_KERNEL_PATH.read_text(encoding="utf-8"))
    ds_meta = json.loads(KAGGLE_DATASET_PATH.read_text(encoding="utf-8"))
    if kernel_meta.get("is_private") is not True:
        fail("Kaggle kernel must set is_private=true")
    if kernel_meta.get("enable_gpu") is not True:
        fail("Kaggle kernel must set enable_gpu=true")
    if not kernel_meta.get("model_sources"):
        fail("Kaggle kernel must declare mounted model_sources")
    if ds_meta.get("isPrivate") is not True:
        fail("Kaggle dataset-metadata.json in mlops/datasets must set isPrivate=true")

    nb = json.loads(NOTEBOOK_PATH.read_text(encoding="utf-8"))
    if nb.get("nbformat") != 4:
        fail("Invalid nbformat")
    trees: list[ast.Module] = []
    full_code: list[str] = []
    for idx, cell in enumerate(nb.get("cells", [])):
        if cell.get("cell_type") == "code":
            if cell.get("outputs"):
                fail(f"Notebook cell {idx} must not persist outputs")
            src = "".join(cell.get("source", []))
            trees.append(ast.parse(src, filename=f"notebook_cell_{idx}.py"))
            full_code.append(src)
    if not has_sft_report_to_none(trees):
        fail("SFTConfig must pass keyword argument report_to='none' in AST")
    joined = "\n".join(full_code)
    if "gate_token.get('passed') is not True" not in joined or "gate_token.get('dry_run') is not False" not in joined:
        fail("push_verified_private_adapter must enforce passed is True and dry_run is False")
    if "fp16=True" not in joined or "bf16=False" not in joined:
        fail("Notebook must explicitly enforce fp16=True, bf16=False for Kaggle T4 compatibility")
    if "train_on_responses_only" not in joined or "freeze_multimodal_vision_and_audio_towers" not in joined:
        fail("Notebook must enforce assistant-only loss mask and freeze multimodal vision/audio towers")

    manifest = json.loads((DATASET_DIR / "mlops_training_manifest.json").read_text(encoding="utf-8"))
    if not (manifest.get("hfPrivateEnforced") is True and manifest.get("kaggleDatasetPrivateEnforced") is True):
        fail("Manifest privacy flags not enforced")
    if manifest.get("goldenCaseCount") != 320 or manifest.get("adversarialCaseCount") != 130:
        fail("Invalid canonical suite counts in manifest")

    seen_files: set[str] = set()
    for line in (DATASET_DIR / "bundle_checksums.sha256").read_text(encoding="utf-8").strip().splitlines():
        expected_sha, fname = line.strip().split("  ", 1)
        if "/" in fname or "\\" in fname or ".." in fname:
            fail(f"Unsafe filename in bundle_checksums.sha256: {fname}")
        actual_sha = hashlib.sha256((DATASET_DIR / fname).read_bytes()).hexdigest()
        if actual_sha != expected_sha:
            fail(f"Checksum mismatch on {fname}")
        seen_files.add(fname)
    if seen_files != REQUIRED_BUNDLE_FILES:
        fail(f"Bundle checksum file inventory mismatch: {seen_files}")

    parquet_bytes = (DATASET_DIR / "nubefin_bolivia_sft_train.parquet").read_bytes()
    if len(parquet_bytes) < 64 or parquet_bytes[:4] != b"PAR1" or parquet_bytes[-4:] != b"PAR1":
        fail("Invalid Apache Parquet v1 header/trailer magic in nubefin_bolivia_sft_train.parquet")
    footer_len = int.from_bytes(parquet_bytes[-8:-4], "little")
    if footer_len <= 0 or footer_len > len(parquet_bytes) - 12:
        fail("Corrupt Parquet FileMetaData footer length")
    if b"textGemma4Chat" not in parquet_bytes[-8 - footer_len : -8] or b"zeroPiiVerified" not in parquet_bytes[-8 - footer_len : -8]:
        fail("Parquet schema missing textGemma4Chat or zeroPiiVerified column")

    golden_prompts = {
        json.loads(x)["promptEsBo"]
        for x in (DATASET_DIR / "nubefin_bolivia_golden_320.jsonl").read_text(encoding="utf-8").splitlines()
    }
    sft_lines = (DATASET_DIR / "nubefin_bolivia_sft_train.jsonl").read_text(encoding="utf-8").splitlines()
    if len(sft_lines) != 1200:
        fail(f"Expected 1200 SFT lines (24 tools x 50), got {len(sft_lines)}")
    distinct_domains = {json.loads(x).get("domain") for x in sft_lines}
    if len(distinct_domains) != 24:
        fail(f"Expected 24 distinct tool domains in SFT, got {len(distinct_domains)}")

    for i, raw in enumerate(sft_lines, 1):
        rec = json.loads(raw)
        if rec.get("licenseSpdx") != "Apache-2.0" or rec.get("zeroPiiVerified") is not True:
            fail(f"Unverified or non-Apache SFT record at line {i}")
        chat = rec["textGemma4Chat"]
        if hashlib.sha256(chat.encode("utf-8")).hexdigest() != rec.get("recordSha256"):
            fail(f"Per-row recordSha256 mismatch at line {i}")
        for gp in golden_prompts:
            if gp in chat:
                fail(f"Training/eval prompt contamination detected at line {i}")
        stripped = PUBLIC_STATUTE_RE.sub("", TOKEN_RE.sub("", chat))
        if (
            RESIDUAL_DIGITS_RE.search(stripped)
            or SEPARATED_DIGITS_RE.search(stripped)
            or BOLIVIA_PHONE_RE.search(stripped)
            or EMAIL_RE.search(stripped)
            or CUF_RE.search(stripped)
        ):
            fail(f"Residual PII/digits in SFT line {i}")

    print("MLOPS_BUNDLE_AND_NOTEBOOK_VERIFIED_OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
