"""Seal or verify a local QA evidence directory using a deterministic manifest."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import sys


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def inventory(root):
    entries = []
    for path in sorted(root.rglob("*"), key=lambda p: p.relative_to(root).as_posix()):
        if path.is_symlink():
            raise ValueError(f"Symbolic link is not permitted: {path}")
        if not path.is_file() or path == root / "manifest.json":
            continue
        entries.append({"path": path.relative_to(root).as_posix(),
                        "bytes": path.stat().st_size, "sha256": digest(path)})
    return entries


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", type=Path)
    parser.add_argument("--seal", action="store_true")
    parser.add_argument("--expected-sha256")
    args = parser.parse_args()
    root = args.directory.resolve(strict=True)
    manifest = root / "manifest.json"
    if args.seal:
        content = {"schema": 1, "files": inventory(root)}
        with manifest.open("x", encoding="utf-8", newline="\n") as stream:
            stream.write(json.dumps(content, indent=2, ensure_ascii=False) + "\n")
        print("SEALED", len(content["files"]), "files", digest(manifest))
        return
    if manifest.is_symlink():
        raise ValueError("Manifest must not be a symbolic link")
    if args.expected_sha256 and digest(manifest) != args.expected_sha256.lower():
        raise ValueError("Manifest digest does not match expected value")
    data = json.loads(manifest.read_text(encoding="utf-8"))
    if data.get("schema") != 1:
        raise ValueError("Unsupported manifest schema")
    for entry in data["files"]:
        name = entry["path"]
        p = PurePosixPath(name)
        if p.is_absolute() or ".." in p.parts or "\\" in name or ":" in name or p.as_posix() != name:
            raise ValueError(f"Invalid manifest path: {name}")
    actual = inventory(root)
    if actual != data["files"]:
        raise ValueError("File inventory, size or SHA-256 mismatch")
    print("VERIFIED", len(actual), "files", digest(manifest))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, TypeError) as error:
        print("FAILED:", error, file=sys.stderr)
        sys.exit(1)
