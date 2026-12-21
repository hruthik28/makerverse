"""Verify current source and run sealed historical checks in a temporary snapshot.

Historical evidence and its verifier are optional local inputs. Their absence
leaves provenance unresolved. No evidence is generated or modified in place.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
MANIFEST_SHA256 = "ef10c35223104dba4a774a8fb2cae81458c5b9b6608190f863e6b73c577f47c5"
HISTORICAL_FILES = {
    "backend/src/main/java/com/makerverse/platform/api/RequestTraceFilter.java":
        "a37beb225de159d5f218cc4151f49286c17bc950",
    "backend/src/main/java/com/makerverse/platform/security/SecurityConfiguration.java":
        "8a3d81ea69c255f9ac74f122678772291e364b1c",
    "frontend/package.json": "41cedd42c7603c7486bfff17941cc433347fa1e0",
    "backend/src/main/java/com/makerverse/platform/security/ProductionConfigurationValidator.java": None,
    "backend/src/main/resources/application-production.yml": None,
    "backend/src/test/java/com/makerverse/platform/security/ProductionConfigurationValidatorTest.java": None,
}
SOURCE_FILES = (
    "frontend/package.json", "frontend/package-lock.json", "frontend/playwright.config.ts",
    "frontend/vite.config.ts", "frontend/tsconfig.json", "frontend/.dockerignore",
    "frontend/scripts/test-e2e.ps1", "backend/pom.xml", "compose.yaml",
)
ADDITIONAL_INPUTS = (
    "backend/Dockerfile", "backend/.dockerignore", "ops/readiness/requirements.json",
    "frontend/scripts/verify-demo.mjs", "frontend/scripts/verify-demo-playback.mjs",
)

class HistoricalMaterialUnavailable(FileNotFoundError):
    """A required historical input is absent and cannot be verified."""


class CurrentIdentityMismatch(ValueError):
    """The supplied current-source identity does not match."""


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def source_identity(root):
    paths = [p for folder in ("frontend/src", "frontend/tests", "frontend/unit-tests", "backend/src")
             for p in (root / folder).rglob("*") if p.is_file()]
    paths.extend(root / name for name in SOURCE_FILES)
    digest = hashlib.sha256()
    for path in sorted(paths, key=lambda p: p.relative_to(root).as_posix()):
        digest.update(path.relative_to(root).as_posix().encode() + b"\0")
        digest.update(bytes.fromhex(sha256(path.read_bytes())))
    missing = [name for name in ADDITIONAL_INPUTS if not (root / name).is_file()]
    if missing:
        return {"applicationAndTests": digest.hexdigest(), "additionalInputs": None,
                "missingAdditionalInputs": missing}
    additional = hashlib.sha256()
    for name in ADDITIONAL_INPUTS:
        additional.update(name.encode() + b"\0" + bytes.fromhex(sha256((root / name).read_bytes())))
    return {"applicationAndTests": digest.hexdigest(), "additionalInputs": additional.hexdigest()}


def validate_current(identity, expected):
    if expected is not None:
        if not re.fullmatch(r"[0-9a-f]{64}", expected):
            raise CurrentIdentityMismatch("Expected current fingerprint must be a lowercase SHA-256")
        if identity["applicationAndTests"] != expected:
            raise CurrentIdentityMismatch("Current source identity mismatch")


def verified_prefix(data, entry):
    prefix = data[:entry["bytes"]]
    if len(prefix) != entry["bytes"] or sha256(prefix) != entry["sha256"]:
        raise ValueError("Exact historical status prefix unavailable")
    return prefix


def copy_file(root, destination, name):
    source = root / name
    if not source.resolve().is_relative_to(root.resolve()):
        raise ValueError("Snapshot input outside workspace")
    target = destination / name
    if not target.resolve().is_relative_to(destination.resolve()):
        raise ValueError("Snapshot destination outside workspace")
    if source.is_file():
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target)


def historical_manifest(root):
    for path in (root / "docs/evidence").glob("*/manifest.json"):
        data = path.read_bytes()
        if sha256(data) == MANIFEST_SHA256:
            return path, json.loads(data)
        try:
            candidate = json.loads(data)
        except (ValueError, UnicodeError):
            continue
        if isinstance(candidate, dict) and candidate.get("scope") == "Local non-production fast-track closure":
            raise ValueError("Historical manifest pin mismatch")
    raise HistoricalMaterialUnavailable("PINNED_MANIFEST_UNAVAILABLE")


def verified_blob(data, object_id):
    header = b"blob " + str(len(data)).encode() + b"\0"
    if hashlib.sha1(header + data).hexdigest() != object_id:
        raise ValueError("Historical Git blob identity mismatch")
    return data


def prepare_snapshot(root, destination):
    manifest_path, manifest = historical_manifest(root)
    entries = {e["path"]: e for e in manifest["artifacts"]}
    record_name = (manifest_path.parent / "source-identity.json").relative_to(root).as_posix()
    record = (root / record_name).read_bytes()
    entry = entries[record_name]
    if len(record) != entry["bytes"] or sha256(record) != entry["sha256"]:
        raise ValueError("Historical source record mismatch")
    expected = json.loads(record)
    for name in ("verify_fast_track.py", "test_fast_track.py"):
        if not (root / "ops/non-production" / name).is_file():
            raise HistoricalMaterialUnavailable("HISTORICAL_VERIFIER_UNAVAILABLE")
    names = subprocess.check_output([
        "git", "ls-files", "--cached", "--others", "--exclude-standard", "-z"], cwd=root)
    ignored = subprocess.check_output([
        "git", "ls-files", "--others", "--ignored", "--exclude-standard", "-z",
        "--", "docs", "feasibility/evidence-runs"], cwd=root)
    for raw in (names + ignored).split(b"\0"):
        if raw:
            copy_file(root, destination, raw.decode("utf8", "surrogateescape"))
    for name, object_id in HISTORICAL_FILES.items():
        target = destination / name
        if object_id is None:
            if target.exists():
                target.unlink()
        else:
            data = subprocess.check_output(["git", "cat-file", "blob", object_id], cwd=root)
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(verified_blob(data, object_id))
    status = "docs/PROJECT_STATUS.md"
    (destination / status).write_bytes(verified_prefix((root / status).read_bytes(), entries[status]))
    if source_identity(destination) != expected:
        raise ValueError("Reconstructed historical source identity differs")
    # Exercise the published runner and tests even when checking another workspace.
    for name in ("run_scoped_verification.py", "test_scoped_verification.py"):
        target = destination / "ops/non-production" / name
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(Path(__file__).resolve().parent / name, target)


def verify(root, expected, report):
    phase = "current"
    try:
        current = source_identity(root)
        report["currentSource"] = current
        print(json.dumps({"currentSource": current}, sort_keys=True), flush=True)
        validate_current(current, expected)
        report["currentValidation"] = "PASSED" if expected is not None else "REPORTED"
        phase = "historical"
        with tempfile.TemporaryDirectory(prefix="makerverse-historical-checks-") as directory:
            snapshot = Path(directory)
            prepare_snapshot(root, snapshot)
            report["historicalChecks"] = "RUNNING"
            env = os.environ.copy()
            env.pop("PYTHONPATH", None)
            for command in (
                [sys.executable, "-B", "-m", "unittest", "discover", "-s", "ops/non-production"],
                [sys.executable, "-B", "ops/non-production/verify_fast_track.py"],
            ):
                result = subprocess.run(command, cwd=snapshot, env=env)
                if result.returncode:
                    report.update(historicalStatus="FAILED", historicalChecks="FAILED",
                                  reason="HISTORICAL_CHECK_FAILED")
                    return result.returncode
        report.update(historicalStatus="PASSED", historicalChecks="PASSED")
        print("Historical snapshot checks passed. Current source identity was reported separately.")
        return 0
    except HistoricalMaterialUnavailable as exc:
        report.update(historicalStatus="HISTORICAL_PROVENANCE_UNRESOLVED", reason=str(exc))
        print("HISTORICAL_PROVENANCE_UNRESOLVED:", exc, file=sys.stderr)
    except (OSError, ValueError, KeyError, StopIteration, subprocess.CalledProcessError) as exc:
        if phase == "current":
            report.update(currentValidation="FAILED", reason="CURRENT_SOURCE_ERROR")
            if isinstance(exc, CurrentIdentityMismatch):
                report["reason"] = "CURRENT_IDENTITY_MISMATCH"
        else:
            report.update(historicalStatus="FAILED", reason="HISTORICAL_INTEGRITY_ERROR")
            if report["historicalChecks"] == "RUNNING":
                report["historicalChecks"] = "FAILED"
        print("Verification failed:", exc, file=sys.stderr)
    return 1


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--workspace", type=Path, default=ROOT)
    parser.add_argument("--expected-current", help="Expected application-and-tests SHA-256")
    parser.add_argument("--report-json", type=Path, help="Write a machine-readable result")
    args = parser.parse_args()
    report = {"currentValidation": "NOT_RUN", "historicalStatus": "NOT_RUN",
              "historicalChecks": "NOT_RUN"}
    code = verify(args.workspace.resolve(), args.expected_current, report)
    if args.report_json:
        args.report_json.write_text(json.dumps(report, sort_keys=True) + "\n", encoding="utf8")
    return code


if __name__ == "__main__":
    raise SystemExit(main())
