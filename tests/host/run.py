#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 AlphaDroid
# SPDX-License-Identifier: Apache-2.0
"""Compile copied registry/fixtures outside the ROM tree; does not test Android rendering.

Usage: python3 tests/host/run.py /path/to/android /path/to/outside-tree-scratch
The tiny Android/Compose stubs are boundary types only; registry behavior is production code.
"""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

root = Path(sys.argv[1]).resolve()
scratch = Path(sys.argv[2]).resolve()
if scratch == root or root in scratch.parents:
    raise SystemExit("Host output must be outside the ROM tree")
scratch.mkdir(parents=True, exist_ok=True)
module = Path(__file__).resolve().parents[2]
jdk = root / "prebuilts/jdk/jdk21/linux-x86"
with tempfile.TemporaryDirectory(prefix="alpha-registry-", dir=scratch) as directory:
    out = Path(directory)
    sources = [
        module / "src/com/alpha/settings/AlphaSettingsSection.kt",
        module / "tests/host/AlphaSettingsRegistryTest.kt",
    ]
    for source in sources:
        shutil.copy2(source, out / source.name)
    for name, body in {
        "Context": "package android.content\nclass Context",
        "StringRes": "package androidx.annotation\nannotation class StringRes",
        "ImageVector": "package androidx.compose.ui.graphics.vector\nclass ImageVector",
    }.items():
        (out / f"{name}.kt").write_text(body + "\n")
    subprocess.run([
        str(root / "external/kotlinc/bin/kotlinc"),
        *map(str, sorted(out.glob("*.kt"))),
        "-jvm-target", "17", "-include-runtime", "-d", str(out / "test.jar"),
    ], cwd=out, env={**os.environ, "JAVA_HOME": str(jdk)}, check=True)
    subprocess.run([str(jdk / "bin/java"), "-jar", str(out / "test.jar")],
                   cwd=out, check=True)
