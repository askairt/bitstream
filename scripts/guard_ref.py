#!/usr/bin/env python3
"""Print the XOR-obfuscated classes*.dex reference digest for an APK.

The digest is what the native guard computes too: sha256 over the concatenation
of the per-dex sha256 digests, taking the dex files in numeric order
(classes.dex, classes2.dex, ...). The result is XOR-encoded with the key that
lives in app/src/main/cpp/guard.cpp so the reference is not stored in plaintext.

Usage: guard_ref.py <apk>
"""
import hashlib
import re
import sys
import zipfile

# Must match kKey in app/src/main/cpp/guard.cpp.
KEY = bytes([
    0x9E, 0x37, 0x79, 0xB9, 0x7F, 0x4A, 0x7C, 0x15, 0x82, 0xE5, 0x22, 0x53,
    0x91, 0x4B, 0x6D, 0xC4, 0x2F, 0xD8, 0x0A, 0x63, 0xB5, 0x71, 0x3E, 0x88,
    0x1C, 0xA9, 0x56, 0xE0, 0x47, 0x92, 0xFD, 0x30,
])

DEX = re.compile(r"^classes(\d*)\.dex$")


def dex_index(name: str) -> int:
    match = DEX.match(name)
    return int(match.group(1) or "1")


def combined_digest(apk: str) -> bytes:
    with zipfile.ZipFile(apk) as z:
        names = sorted((n for n in z.namelist() if DEX.match(n)), key=dex_index)
        if not names:
            raise SystemExit("no classes*.dex found in %s" % apk)
        combined = hashlib.sha256()
        for name in names:
            combined.update(hashlib.sha256(z.read(name)).digest())
        return combined.digest()


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("usage: guard_ref.py <apk>")
    digest = combined_digest(sys.argv[1])
    encoded = bytes(a ^ b for a, b in zip(digest, KEY))
    print(encoded.hex())


if __name__ == "__main__":
    main()
