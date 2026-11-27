#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Deterministic Android 16 (`android-36`) Sovereign APK builder for Samsung Galaxy Z Fold 7.
Remediates `Claude P2-13`: numeric SDK version sorting + CSPRNG keystore password passed via file
(`chmod 600`), never hardcoded or exposed on process argv.
"""

from __future__ import annotations

import hashlib
import os
import pathlib
import re
import secrets
import shutil
import subprocess
import sys
import zipfile

LAB_ROOT = pathlib.Path(__file__).resolve().parents[2]
MOD_ROOT = pathlib.Path(__file__).resolve().parent
SPA_DIST = LAB_ROOT / "apps" / "ia-bolivia-sandbox" / "dist"
BUILD_WORK = MOD_ROOT / "build"
DIST_APK_DIR = MOD_ROOT / "dist-apk"
KEYSTORE_DIR = MOD_ROOT / ".local-keystore"


def find_sdk_root() -> pathlib.Path:
    env_sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if env_sdk and pathlib.Path(env_sdk).exists():
        return pathlib.Path(env_sdk)
    win_default = pathlib.Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk"
    if win_default.exists():
        return win_default
    raise SystemExit("ANDROID_SDK_NOT_FOUND")


def version_tuple(p: pathlib.Path) -> tuple[int, ...]:
    nums = [int(x) for x in re.findall(r"\d+", p.name)]
    return tuple(nums) if nums else (0,)


def run_checked(cmd: list[str], cwd: pathlib.Path | None = None) -> str:
    res = subprocess.run(cmd, cwd=str(cwd) if cwd else None, capture_output=True, text=True)
    if res.returncode != 0:
        raise SystemExit(f"CMD_FAILED ({res.returncode}): {cmd[0]}\nSTDOUT:\n{res.stdout}\nSTDERR:\n{res.stderr}")
    return res.stdout


def main() -> int:
    if not (SPA_DIST / "index.html").exists():
        raise SystemExit(f"Run `npm run build` first; missing {SPA_DIST / 'index.html'}")

    sdk = find_sdk_root()
    platforms = sorted((sdk / "platforms").glob("android-*"), key=version_tuple, reverse=True)
    build_tools = sorted((sdk / "build-tools").glob("*"), key=version_tuple, reverse=True)
    if not platforms or not build_tools:
        raise SystemExit("Missing Android SDK platforms or build-tools")

    android_jar = platforms[0] / "android.jar"
    bt = build_tools[0]
    is_win = os.name == "nt"
    aapt2 = str(bt / ("aapt2.exe" if is_win else "aapt2"))
    d8 = str(bt / ("d8.bat" if is_win else "d8"))
    zipalign = str(bt / ("zipalign.exe" if is_win else "zipalign"))
    apksigner = str(bt / ("apksigner.bat" if is_win else "apksigner"))

    if BUILD_WORK.exists():
        shutil.rmtree(BUILD_WORK)
    for sub in ("compiled_res", "gen_java", "classes", "dex", "assets_stage/public"):
        (BUILD_WORK / sub).mkdir(parents=True, exist_ok=True)
    DIST_APK_DIR.mkdir(parents=True, exist_ok=True)
    KEYSTORE_DIR.mkdir(parents=True, exist_ok=True)

    shutil.copytree(SPA_DIST, BUILD_WORK / "assets_stage" / "public", dirs_exist_ok=True)

    compiled_zip = BUILD_WORK / "compiled_res" / "res.zip"
    run_checked([aapt2, "compile", "--dir", str(MOD_ROOT / "res"), "-o", str(compiled_zip)])

    unsigned_apk = BUILD_WORK / "unsigned.apk"
    run_checked([
        aapt2,
        "link",
        "-I", str(android_jar),
        "--manifest", str(MOD_ROOT / "AndroidManifest.xml"),
        "-A", str(BUILD_WORK / "assets_stage"),
        "--java", str(BUILD_WORK / "gen_java"),
        "-o", str(unsigned_apk),
        str(compiled_zip),
    ])

    java_sources = [str(p) for p in (MOD_ROOT / "src").rglob("*.java")] + [
        str(p) for p in (BUILD_WORK / "gen_java").rglob("*.java")
    ]
    run_checked([
        "javac",
        "--release", "11",
        "-encoding", "UTF-8",
        "-classpath", str(android_jar),
        "-d", str(BUILD_WORK / "classes"),
        *java_sources,
    ])

    class_files = [str(p) for p in (BUILD_WORK / "classes").rglob("*.class")]
    run_checked([
        d8,
        "--lib", str(android_jar),
        "--min-api", "28",
        "--output", str(BUILD_WORK / "dex"),
        *class_files,
    ])

    with zipfile.ZipFile(unsigned_apk, "a") as zf:
        for dex_file in sorted((BUILD_WORK / "dex").glob("*.dex")):
            zf.write(dex_file, arcname=dex_file.name, compress_type=zipfile.ZIP_STORED)

    aligned_apk = BUILD_WORK / "aligned.apk"
    run_checked([zipalign, "-p", "-f", "4", str(unsigned_apk), str(aligned_apk)])

    ks_file = KEYSTORE_DIR / "sovereign_zfold7_lab.p12"
    pw_file = KEYSTORE_DIR / ".ks_pass"
    if not pw_file.exists() or not ks_file.exists():
        if ks_file.exists():
            ks_file.unlink()
        pw_file.write_text(os.environ.get("SOVEREIGN_APK_KS_PASS") or secrets.token_urlsafe(24), encoding="utf-8")
        try:
            os.chmod(pw_file, 0o600)
        except Exception:
            pass
    ks_pass = pw_file.read_text(encoding="utf-8").strip()

    if not ks_file.exists():
        env = os.environ.copy()
        env["KS_TOOL_PW"] = ks_pass
        res = subprocess.run(
            [
                "keytool",
                "-genkeypair",
                "-keystore", str(ks_file),
                "-storetype", "PKCS12",
                "-storepass:env", "KS_TOOL_PW",
                "-keypass:env", "KS_TOOL_PW",
                "-alias", "sovereign_zfold7",
                "-keyalg", "RSA",
                "-keysize", "2048",
                "-validity", "3650",
                "-dname", "CN=Asistente QR Bolivia Lab, OU=Sovereign Mobile, O=Urquizo Lab, C=BO",
            ],
            env=env,
            capture_output=True,
            text=True,
        )
        if res.returncode != 0:
            raise SystemExit(f"KEYTOOL_FAILED: {res.stderr}")

    final_apk = DIST_APK_DIR / "asistente-qr-bolivia-zfold7.apk"
    sign_env = os.environ.copy()
    sign_env["KS_SIGN_PW"] = ks_pass
    sign_res = subprocess.run(
        [
            apksigner,
            "sign",
            "--ks", str(ks_file),
            "--ks-pass", "env:KS_SIGN_PW",
            "--v1-signing-enabled", "true",
            "--v2-signing-enabled", "true",
            "--v3-signing-enabled", "true",
            "--out", str(final_apk),
            str(aligned_apk),
        ],
        env=sign_env,
        capture_output=True,
        text=True,
    )
    if sign_res.returncode != 0:
        raise SystemExit(f"APKSIGNER_FAILED: {sign_res.stderr}")

    verify_out = run_checked([apksigner, "verify", "--verbose", str(final_apk)])
    sha256_hex = hashlib.sha256(final_apk.read_bytes()).hexdigest()
    (DIST_APK_DIR / "asistente-qr-bolivia-zfold7.apk.sha256").write_text(
        f"{sha256_hex}  asistente-qr-bolivia-zfold7.apk\n", encoding="utf-8"
    )
    print(f"APK_BUILT_AND_VERIFIED_OK: {final_apk} ({final_apk.stat().st_size} bytes)")
    print(f"APK_SHA256: {sha256_hex}")
    for line in verify_out.splitlines():
        if "Verified using" in line:
            print(" ", line.strip())
    return 0


if __name__ == "__main__":
    sys.exit(main())
