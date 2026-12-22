"""Generate an informational gate inventory and verify its published file hashes."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import runpy
import subprocess
import sys

FILES = (
    "docs/PRODUCTION_READINESS_ASSESSMENT.md", "docs/PRODUCTION_RUNBOOK.md",
    "docs/DEPLOYMENT_READINESS.md", "docs/SECURITY_EVIDENCE_INDEX.md",
    "docs/RELEASE_BLOCKERS.md", "docs/PROJECT_STATUS.md",
    "docs/readiness-campaign/BASELINE_GATES.md", "docs/readiness-campaign/baseline.json",
    "docs/readiness-campaign/readiness.json", "docs/readiness-campaign/verification.json",
    "docs/readiness-campaign/visual-captures.json", "docs/readiness-campaign/dependency-security.json",
)
MANIFEST = "docs/readiness-campaign/manifest.json"
HISTORICAL_COMMIT = "3f2ddb5e7bd0c00c529aaa648ea1ce0ae868f267"
MUTABLE_DOCUMENTS = {
    "docs/PRODUCTION_READINESS_ASSESSMENT.md",
    "docs/RELEASE_BLOCKERS.md",
    "docs/PROJECT_STATUS.md",
}


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def write(path, value):
    path.write_bytes((json.dumps(value, indent=2, ensure_ascii=False) + "\n").encode())


def inventory(root):
    sys.path.insert(0, str(root / "ops/readiness"))
    from evaluate import evaluate, load, source_identity

    now = dt.datetime.now(dt.timezone.utc)
    identity = source_identity(root)
    registry = load(root / "ops/readiness/requirements.json")
    evidence = load(root / "ops/readiness/evidence.json")
    results = evaluate(root, registry, evidence, identity, now)
    gates = {g["id"]: g for g in registry["gates"]}
    records = {r["gate"]: r for r in evidence["records"]}
    rows = []
    for result in results:
        gate = gates[result["id"]]
        record = records.get(result["id"], {})
        rows.append({
            "id": result["id"], "criterion": gate.get("criterion", gate["requirement"]),
            "kind": gate["kind"], "status": result["status"],
            "evidenceReferences": record.get("artifacts", []) + ([gate["decision"]] if "decision" in gate else []),
            "evidenceCommit": record.get("commit"), "evidenceSourceIdentity": record.get("sourceIdentity"),
            "evidenceTimestamp": record.get("verifiedAt"), "validation": result["checks"],
            "dependencies": result["dependencies"], "remainingDependency": result["closure"],
            "requiredEnvironment": {"local": "source-bound local verification", "target": "authorized target",
                "resource-policy": "authorized target and owner decision", "owner": "owner decision",
                "authorization": "separately authorized action", "provenance": "historical custody",
                "applicability": "recorded applicability decision"}[gate["kind"]],
            "authorization": "required" if gate["kind"] in ("target", "owner", "authorization", "resource-policy") else "see criterion",
        })
    commit = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
    return {"schemaVersion": 1, "scope": "informational-evaluator-inventory",
            "evaluatedAt": now.isoformat(), "sourceCommit": commit, "sourceIdentity": identity,
            "productionDecision": "NO_GO", "gates": rows}


def manifest(root):
    return {"schemaVersion": 1, "scope": "published-campaign-records",
            "files": {name: digest(root / name) for name in FILES}}


def verify(root):
    data = json.loads((root / MANIFEST).read_bytes())
    if data.get("schemaVersion") != 1 or set(data.get("files", {})) != set(FILES):
        raise ValueError("Unexpected manifest scope")
    for name in FILES:
        path = root / name
        if path.is_symlink() or not path.resolve().is_relative_to(root.resolve()):
            raise ValueError("Manifest mismatch: " + name)
        if digest(path) != data["files"][name]:
            # The campaign sealed these documents at the baseline. Verify their
            # exact historical Git bytes when their current versions advance.
            if name not in MUTABLE_DOCUMENTS:
                raise ValueError("Manifest mismatch: " + name)
            try:
                historical = subprocess.check_output(
                    ["git", "-C", str(root), "show", HISTORICAL_COMMIT + ":" + name],
                    stderr=subprocess.DEVNULL)
            except subprocess.CalledProcessError as error:
                raise ValueError("Manifest mismatch: " + name) from error
            if hashlib.sha256(historical).hexdigest() != data["files"][name]:
                raise ValueError("Manifest mismatch: " + name)
    report = json.loads((root / "docs/readiness-campaign/readiness.json").read_bytes())
    registry = json.loads((root / "ops/readiness/requirements.json").read_bytes())
    if (report["productionDecision"] != "NO_GO" or
            sorted(g["id"] for g in report["gates"]) != sorted(g["id"] for g in registry["gates"])):
        raise ValueError("Gate inventory mismatch")
    visual = json.loads((root / "docs/readiness-campaign/visual-captures.json").read_bytes())
    screens = {"dashboard", "new-project", "auth", "book-entry", "brick-entry"} | {
        f"{studio}-{screen}" for studio in ("paper", "book", "brick")
        for screen in ("workspace", "materials", "validation", "instructions", "export")}
    expected = {f"{screen}-{width}" for screen in screens for width in (390, 900, 1440)}
    captures = visual["captures"]
    if len(captures) != len(expected) or {c["name"] for c in captures} != expected:
        raise ValueError("Visual inventory mismatch")
    if visual["sourceIdentity"] != report["sourceIdentity"]:
        raise ValueError("Visual source identity mismatch")
    verify_png = runpy.run_path(str(root / "docs/closure/visual-verify.py"))["verify_png"]
    for capture in captures:
        name = capture["name"]
        if not re.fullmatch(r"[a-z0-9-]+", name):
            raise ValueError("Invalid capture name")
        path = root / "docs/readiness-campaign/visual" / (name + ".png")
        width = int(name.rsplit("-", 1)[1])
        height = {390: 844, 900: 900, 1440: 960}[width]
        if path.is_symlink() or digest(path) != capture["sha256"]:
            raise ValueError("Capture hash mismatch: " + name)
        verify_png(path, f"{width}x{height}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[2])
    parser.add_argument("--output-root", type=Path)
    parser.add_argument("--generate", action="store_true")
    parser.add_argument("--check-current", action="store_true")
    args = parser.parse_args()
    root = args.root.resolve()
    if args.generate:
        output = (args.output_root or root).resolve()
        write(output / "docs/readiness-campaign/readiness.json", inventory(root))
        write(output / MANIFEST, manifest(output))
    else:
        verify(root)
        if args.check_current:
            sys.path.insert(0, str(root / "ops/readiness"))
            from evaluate import source_identity
            report = json.loads((root / "docs/readiness-campaign/readiness.json").read_bytes())
            if report["sourceIdentity"] != source_identity(root):
                raise ValueError("Current source differs from campaign source")
    print("Campaign record verification passed")


if __name__ == "__main__":
    main()
