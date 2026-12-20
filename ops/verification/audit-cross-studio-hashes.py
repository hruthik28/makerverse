"""Verify recorded evidence hashes without rewriting historical manifests."""
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
results = []


def check(manifest, category, path, expected, size=None):
    resolved = path.resolve()
    if not resolved.is_relative_to(ROOT):
        raise ValueError(f"Path outside repository: {path}")
    actual = hashlib.sha256(resolved.read_bytes()).hexdigest() if resolved.is_file() else None
    status = "missing" if actual is None else "match" if actual.lower() == expected.lower() else "different"
    if status == "match" and size is not None and resolved.stat().st_size != size:
        status = "different-size"
    results.append(dict(manifest=str(manifest.relative_to(ROOT)), category=category,
                        path=str(path.relative_to(ROOT)), status=status, expected=expected, actual=actual))


def main():
    for manifest in sorted((ROOT / "docs/evidence").rglob("manifest*.json")):
        data = json.loads(manifest.read_text(encoding="utf-8-sig"))
        for category in ("logs", "samples", "sourceSha256", "inspectedSourceSha256", "artifactSha256"):
            for path, digest in data.get(category, {}).items():
                check(manifest, category, ROOT / path, digest)
        for capture in data.get("captures", []):
            check(manifest, "capture", manifest.parent / capture["file"], capture["sha256"], capture.get("bytes"))
        for row in data.get("rows", []):
            check(manifest, "artifact", manifest.parent / row["artifact"], row["sha256"])
        if "previousManifest" in data:
            check(manifest, "previousManifest", ROOT / data["previousManifest"], data["previousManifestSha256"])
    print(json.dumps({"checks": results}, indent=2))


if __name__ == "__main__":
    main()
