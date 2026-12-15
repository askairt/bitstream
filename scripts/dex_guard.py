#!/usr/bin/env python3
"""Fail the build when a method breaks the dex register budget.

The player screen is one enormous composable, and at some point it grew past
what ART will verify: the app crashed with a VerifyError on one device and the
main method had to be split into smaller composables. Nothing in the build
catches that, because D8 happily emits a method the verifier later rejects.

This script reads the built dex and fails when any method declares more
argument registers (`ins`) than the JVM/ART limit of 255. It also prints the
methods closest to the limit, so the drift is visible long before it is fatal.
Run it on any APK, dex file or directory of dex files:

    scripts/dex_guard.py app/build/outputs/apk/debug/app-universal-debug.apk
    scripts/dex_guard.py --limit 255 dist/bitstream-<version>-release.apk

`dexdump` comes from the Android SDK build-tools; point DEXDUMP or ANDROID_HOME
at it if it is not on PATH.
"""

from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

# The DEX format stores `ins` (incoming argument registers) per method. 255 is
# the ceiling the verifier accepts; a method past it never runs.
INS_LIMIT = 255

CLASS_RE = re.compile(r"^  Class descriptor  : '(.*?)'")
NAME_RE = re.compile(r"^      name          : '(.*?)'")
INS_RE = re.compile(r"^      ins           : (\d+)")
METHOD_IDS_RE = re.compile(r"^\s*method_ids_size\s*:\s*(\d+)")

# A dex holds at most 65536 method references; D8 splits before that, so a near
# miss is worth reporting but is not a failure.
METHOD_IDS_CEILING = 65536


def find_dexdump() -> str:
    """The newest build-tools dexdump, or whatever the environment names."""
    override = os.environ.get("DEXDUMP")
    if override:
        return override

    roots = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")]
    candidates: list[tuple[tuple[int, ...], Path]] = []
    for root in roots:
        if not root:
            continue
        build_tools = Path(root) / "build-tools"
        if not build_tools.is_dir():
            continue
        for version in build_tools.iterdir():
            tool = version / "dexdump"
            if tool.is_file():
                key = tuple(int(part) for part in re.findall(r"\d+", version.name))
                candidates.append((key, tool))
    if candidates:
        return str(max(candidates)[1])

    on_path = shutil.which("dexdump")
    if on_path:
        return on_path

    sys.exit(
        "dex_guard: no dexdump found. Set DEXDUMP or ANDROID_HOME, or install "
        "build-tools."
    )


def collect_dex(paths: list[str]) -> tuple[list[Path], str | None]:
    """Expand the inputs into a flat list of dex files, extracting from APKs.

    The extraction directory is returned so the caller can delete it: the paths
    stay valid only while it exists.
    """
    dex_files: list[Path] = []
    scratch: str | None = None

    for raw in paths:
        path = Path(raw)
        if path.is_dir():
            dex_files.extend(sorted(path.glob("classes*.dex")))
            continue
        if not path.exists():
            sys.exit(f"dex_guard: {raw} does not exist")

        if zipfile.is_zipfile(path):
            if scratch is None:
                scratch = tempfile.mkdtemp(prefix="dex-guard-")
            with zipfile.ZipFile(path) as archive:
                names = [
                    name
                    for name in archive.namelist()
                    if re.fullmatch(r"classes\d*\.dex", name)
                ]
                # classes.dex, classes2.dex, ... in numeric order.
                names.sort(key=lambda name: int(re.sub(r"\D", "", name) or "1"))
                if not names:
                    sys.exit(f"dex_guard: no classes*.dex inside {raw}")
                for name in names:
                    target = Path(scratch) / f"{path.stem}-{name}"
                    target.write_bytes(archive.read(name))
                    dex_files.append(target)
        else:
            dex_files.append(path)

    if not dex_files:
        sys.exit("dex_guard: nothing to scan")

    return dex_files, scratch


def scan(dex: Path, dexdump: str) -> tuple[list[tuple[int, str, str]], int]:
    """Return the (ins, class, method) rows and the dex method reference count.

    The disassembly contains raw string constants, so the bytes are not always
    valid UTF-8; undecodable bytes are replaced. The output is streamed because a
    single dex disassembles to hundreds of megabytes.
    """
    process = subprocess.Popen(
        [dexdump, "-d", str(dex)],
        stdout=subprocess.PIPE,
        stderr=subprocess.DEVNULL,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    assert process.stdout is not None

    rows: list[tuple[int, str, str]] = []
    method_ids = 0
    klass = "?"
    method = "?"
    for line in process.stdout:
        if (match := METHOD_IDS_RE.match(line)) is not None:
            method_ids = int(match.group(1))
            continue
        if (match := CLASS_RE.match(line)) is not None:
            klass = match.group(1)
            continue
        if (match := NAME_RE.match(line)) is not None:
            method = match.group(1)
            continue
        if (match := INS_RE.match(line)) is not None:
            rows.append((int(match.group(1)), klass, method))
    process.wait()
    if not rows:
        sys.exit(
            f"dex_guard: no methods parsed from {dex} (dexdump exit "
            f"{process.returncode}). The dexdump output format may have changed, "
            "which would make this guard pass silently."
        )
    return rows, method_ids


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inputs", nargs="+", help="APK, dex file or dex directory")
    parser.add_argument(
        "--limit",
        type=int,
        default=INS_LIMIT,
        help=f"fatal ins ceiling (default {INS_LIMIT})",
    )
    parser.add_argument(
        "--warn",
        type=int,
        default=240,
        help="report methods at or above this many registers (default 240)",
    )
    args = parser.parse_args()

    dexdump = find_dexdump()
    dex_files, scratch = collect_dex(args.inputs)

    total_methods = 0
    hottest: list[tuple[int, str, str]] = []
    over_limit: list[tuple[int, str, str]] = []
    crowded: list[tuple[Path, int]] = []

    for dex in dex_files:
        rows, method_ids = scan(dex, dexdump)
        total_methods += len(rows)
        hottest.extend(rows)
        over_limit.extend(row for row in rows if row[0] > args.limit)
        if method_ids >= METHOD_IDS_CEILING - 512:
            crowded.append((dex, method_ids))

    if scratch is not None:
        shutil.rmtree(scratch, ignore_errors=True)

    hottest.sort(key=lambda row: row[0], reverse=True)

    print(
        f"dex guard: {len(args.inputs)} input, {len(dex_files)} dex, "
        f"{total_methods} methods, limit {args.limit} ins"
    )
    for ins, klass, method in hottest[:3]:
        print(f"  closest to the limit: {ins} ins  {klass}.{method}")
    for dex, method_ids in crowded:
        print(
            f"  note: {dex.name} has {method_ids} method references, close to "
            f"the {METHOD_IDS_CEILING} dex ceiling"
        )

    if over_limit:
        print(f"FAIL: {len(over_limit)} method(s) past {args.limit} ins:")
        for ins, klass, method in sorted(over_limit, reverse=True)[:20]:
            print(f"  {ins} ins  {klass}.{method}")
        print(
            "Split the method into smaller ones before shipping: the verifier "
            "rejects it on device."
        )
        return 1

    near = [row for row in hottest if row[0] >= args.warn and row[0] <= args.limit]
    if near:
        print(f"  warning: {len(near)} method(s) at {args.warn}+ ins")
    print("ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
