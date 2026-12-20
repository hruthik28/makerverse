"""Validate the integrity of a local acceptance evidence package."""
import hashlib
import json
import sys
from pathlib import Path

STATES = {"PASS", "BLOCKED", "NOT_AUTHORIZED", "NOT_SATISFIED", "DEFERRED", "FAIL"}


def unique_fields(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate JSON field")
        result[key] = value
    return result


def verify(root, manifest):
    root = Path(root).resolve()
    data = json.loads(Path(manifest).read_text(encoding="utf-8-sig"), object_pairs_hook=unique_fields)
    if data.get("schemaVersion") != 1 or not data.get("artifacts"):
        raise ValueError("Invalid package schema")
    seen = set()
    for artifact in data["artifacts"]:
        name = artifact["path"]
        path = (root / name).resolve()
        if Path(name).is_absolute() or not path.is_relative_to(root) or path in seen:
            raise ValueError("Invalid or duplicate artifact path")
        seen.add(path)
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != artifact["sha256"].lower():
            raise ValueError(f"Artifact missing or changed: {name}")
    rows = data["dispositions"]
    ids = [row["id"] for row in rows]
    if not rows or len(set(ids)) != len(ids) or any(row["status"] not in STATES for row in rows):
        raise ValueError("Invalid disposition rows")
    counts = {state: sum(row["status"] == state for row in rows) for state in STATES}
    if data["counts"] != counts:
        raise ValueError("Disposition counts do not match")
    return len(seen), len(rows)


if __name__ == "__main__":
    try:
        root = Path(__file__).resolve().parents[2]
        artifacts, rows = verify(root, sys.argv[1])
        print(f"Verified {artifacts} artifacts and {rows} disposition rows")
    except (ValueError, KeyError, OSError, IndexError) as error:
        print(f"Package rejected: {error}", file=sys.stderr)
        sys.exit(1)
