"""Check recorded historical source differences against original manifests and available bytes."""
import hashlib
import importlib.util
import json
from pathlib import Path
from datetime import datetime

ROOT = Path(__file__).resolve().parents[2]
RETAINED_PATH = "docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot"
RETAINED_SHA256 = "3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65"
RETAINED_GIT_BLOB = "7909a59be06d8545f607603c247215f5ea52f406"
spec = importlib.util.spec_from_file_location("search", ROOT / "ops/verification/search-paper-provenance.py")
search = importlib.util.module_from_spec(spec)
spec.loader.exec_module(search)


def verify_retained_snapshot(root, expected_sha256, expected_git_blob):
    """Verify retained bytes without asserting historical execution custody."""
    path = root / RETAINED_PATH
    if not path.is_file():
        raise ValueError("Retained Paper snapshot missing")
    data = path.read_bytes()
    digest = hashlib.sha256(data).hexdigest()
    blob = hashlib.sha1(b"blob " + str(len(data)).encode("ascii") + b"\0" + data).hexdigest()
    if digest != expected_sha256 or blob != expected_git_blob:
        raise ValueError("Retained Paper snapshot integrity mismatch")
    return dict(path=RETAINED_PATH, sha256=digest, gitBlob=blob,
                custody="UNVERIFIED")


def audit(root=ROOT):
    def load(path):
        return json.loads((root / path).read_text(encoding="utf-8-sig"))
    records = load("docs/evidence/acceptance-gates-20261219/paper-source-differences.json")
    later_path = "docs/evidence/paper-domain-gaps-20261218/manifest.json"
    later = load(later_path)
    if (later["previousManifest"] != records[0]["historicalManifest"] or
            hashlib.sha256((root / later["previousManifest"]).read_bytes()).hexdigest() != later["previousManifestSha256"]):
        raise ValueError("Historical manifest chain mismatch")
    findings = []
    for row in records:
        original = load(row["historicalManifest"])
        historical = original["inspectedSourceSha256"][row["path"]]
        if historical != row["historicalSha256"]:
            raise ValueError("Historical manifest disagreement")
        later_hash = later["sourceSha256"].get(row["path"])
        if later_hash != row["laterSha256"]:
            raise ValueError("Later manifest disagreement")
        later_time = datetime.fromisoformat(later["sanctioned"]["endUtc"].replace("Z", "+00:00"))
        original_time = datetime.fromisoformat(original["createdUtc"].replace("Z", "+00:00"))
        if later_time <= original_time:
            raise ValueError("Historical chronology disagreement")
        current = hashlib.sha256((root / row["path"]).read_bytes()).hexdigest()
        snapshot = search.search(root, Path(row["path"]).name, historical)
        findings.append(dict(path=row["path"], historical=historical, current=current,
                             recordedLater=row["laterSha256"],
                             historicalManifest=row["historicalManifest"], historicalCreatedUtc=original["createdUtc"],
                             laterManifest=later_path if later_hash else None,
                             laterManifestSha256=hashlib.sha256((root / later_path).read_bytes()).hexdigest() if later_hash else None,
                             laterRunEndUtc=later["sanctioned"]["endUtc"] if later_hash else None,
                             currentMatchesRecordedLater=current == row["laterSha256"],
                             originalSnapshotMatches=snapshot["matches"], searchErrors=snapshot["errors"],
                             disposition="LATER_HASH_CORROBORATED" if later_hash else "HISTORICAL_SNAPSHOT_UNAVAILABLE"))
    result = search.search(root)
    historical = next(row["historicalSha256"] for row in records
                      if row["path"].endswith("/PaperProjectPersistencePostgresIntegrationTest.java"))
    if historical != RETAINED_SHA256:
        raise ValueError("Retained snapshot differs from pinned historical manifest")
    retained = verify_retained_snapshot(root, historical, RETAINED_GIT_BLOB)
    for finding in findings:
        if finding["path"].endswith("/PaperProjectPersistencePostgresIntegrationTest.java"):
            finding["disposition"] = "RETAINED_BYTES_MATCH_CUSTODY_UNVERIFIED"
    return dict(findings=findings, snapshotSearch=result, retainedSnapshot=retained,
                disposition="RETAINED_BYTES_MATCH_CUSTODY_UNVERIFIED")


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = json.dumps(audit(), indent=2) + "\n"
    if args.output:
        with args.output.open("x", encoding="utf-8") as stream:
            stream.write(result)
    else:
        print(result, end="")
