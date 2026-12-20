"""Inspect archived PNGs and distinguish full-page size from viewport metadata."""
import hashlib
import json
import re
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def png_dimensions(data):
    if len(data) < 33 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[8:16] != b"\x00\x00\x00\x0dIHDR":
        raise ValueError("Invalid PNG header")
    if zlib.crc32(data[12:29]) != int.from_bytes(data[29:33], "big"):
        raise ValueError("Invalid IHDR checksum")
    width, height = struct.unpack(">II", data[16:24])
    if not width or not height:
        raise ValueError("Empty PNG dimensions")
    return width, height


def main():
    checks = []
    for manifest in sorted((ROOT / "docs/evidence").glob("wp11*/manifest.json")):
        data = json.loads(manifest.read_text(encoding="utf-8-sig"))
        for capture in data["captures"]:
            path = manifest.parent / capture["file"]
            if path.resolve().parent != manifest.parent.resolve():
                raise ValueError("Capture outside manifest directory")
            image = path.read_bytes()
            width, height = png_dimensions(image)
            viewport = re.fullmatch(r"(\d+)x(\d+)", str(capture.get("viewport", "")))
            legacy = re.search(r"-(1440|900|390)\.png$", capture["file"])
            expected_width = int(viewport[1]) if viewport else int(legacy[1]) if legacy else None
            valid = (hashlib.sha256(image).hexdigest().lower() == capture["sha256"].lower()
                     and len(image) == capture["bytes"] and (expected_width is None or expected_width == width)
                     and (not viewport or height >= int(viewport[2])))
            checks.append({"file": str(path.relative_to(ROOT)), "width": width, "height": height,
                           "viewport": capture.get("viewport"), "valid": valid,
                           "metadata": "declared" if viewport else "legacy-width-from-filename" if legacy else "viewport-unrecorded"})
    print(json.dumps({"checks": checks}, indent=2))
    return 0 if checks and all(c["valid"] for c in checks) else 1


if __name__ == "__main__":
    raise SystemExit(main())
