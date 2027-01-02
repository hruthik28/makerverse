"""Offline authority intake. Records receipts locally; never operates on a target."""
import argparse
from contextlib import closing
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import uuid

from evaluate import (ROOT, evaluate, load, load_verified, registry_identity, safe,
                      source_identity, timestamp, trusted_records)


def digest(value):
    return hashlib.sha256(value.encode("utf-8")).hexdigest()


def candidate_source_matches(commit):
    if not re.fullmatch(r"[0-9a-f]{40}", commit):
        return False
    paths = ["backend/src", "frontend/src", "frontend/tests", "backend/pom.xml",
             "frontend/package.json", "frontend/package-lock.json", "frontend/vite.config.ts",
             "frontend/playwright.config.ts", "frontend/tsconfig.json",
             "frontend/tsconfig.app.json", "frontend/tsconfig.node.json", "compose.yaml"]
    def git(*args):
        return subprocess.run(["git", *args], cwd=ROOT, capture_output=True, timeout=30)
    if git("cat-file", "-e", commit + "^{commit}").returncode:
        return False
    changed = git("diff", "--quiet", commit, "--", *paths)
    untracked = git("ls-files", "--others", "--", *paths)
    return changed.returncode == 0 and untracked.returncode == 0 and not untracked.stdout


def validate_scope(root, record, expected, now, supporting_authorization=False):
    ref = record.get("intakeScope")
    if not isinstance(ref, dict) or set(ref) != {"path", "sha256"} or not re.fullmatch(
            r"[0-9a-f]{64}", str(ref.get("sha256", ""))):
        raise ValueError("Signed intake scope required")
    scope = load_verified(safe(root, ref["path"]), ref["sha256"])
    fields = {"schemaVersion", "recordId", "gate", "kind", "sourceIdentity", "registrySha256",
              "environmentId", "sourceCommit", "imageDigest", "windowStart", "windowEnd", "nonce"}
    if (set(scope) != fields or type(scope["schemaVersion"]) is not int or scope["schemaVersion"] != 1
            or scope["recordId"] != record["id"] or scope["gate"] != record["gate"]
            or scope["kind"] != record["kind"]
            or any(scope[k] != v for k, v in expected.items())
            or record["sourceIdentity"] != expected["sourceIdentity"]
            or record["registrySha256"] != expected["registrySha256"]
            or record.get("environmentKind") != "target"
            or record.get("environmentId") != expected["environmentId"]
            or not isinstance(scope["nonce"], str) or not re.fullmatch(r"[0-9a-f]{32,128}", scope["nonce"])):
        raise ValueError("Intake scope mismatch")
    start, end = timestamp(scope["windowStart"]), timestamp(scope["windowEnd"])
    issued = timestamp(record["verifiedAt"])
    if (not record.get("expiresAt") or not start < end or issued > now
            or timestamp(record["expiresAt"]) < now or issued > end
            or (record["kind"] == "authorization" and
                (issued > start or (now > end and not supporting_authorization)
                 or timestamp(record["expiresAt"]) < end))
            or (record["kind"] == "owner" and now > end)):
        raise ValueError("Expired or invalid authority window")
    return scope


def validate_target_binding(root, record, gate, scope, expected):
    def read(ref):
        return load_verified(safe(root, ref["path"]), ref["sha256"])
    if gate["kind"] != "target":
        return
    if record["kind"] == "authorization":
        if len(record["evidence"]) != 1:
            raise ValueError("One signed execution scope required")
        execution = read(record["evidence"][0])
        if (execution.get("gate") != record["gate"]
                or any(execution.get(k) != expected[k] for k in
                       ("sourceIdentity", "registrySha256", "environmentId", "sourceCommit", "imageDigest"))
                or timestamp(execution["windowStart"]) != timestamp(scope["windowStart"])
                or timestamp(execution["windowEnd"]) != timestamp(scope["windowEnd"])):
            raise ValueError("Execution authorization differs from intake scope")
    else:
        submission = read(record["evidence"][0])
        identities = [a for a in submission["attachments"] if a.get("role") == "target-identity"]
        if len(identities) != 1:
            raise ValueError("One target identity required")
        identity = read(identities[0])
        if any(identity.get(k) != expected[k] for k in
               ("sourceIdentity", "environmentId", "sourceCommit", "imageDigest")):
            raise ValueError("Target identity differs from intake scope")


def record_receipts(database, entries):
    """Atomically reject duplicate IDs, bytes or signer nonces across intake runs."""
    with closing(sqlite3.connect(database, timeout=10)) as db, db:
        db.execute("BEGIN IMMEDIATE")
        db.execute("CREATE TABLE IF NOT EXISTS receipts (id_hash TEXT PRIMARY KEY, "
                   "record_hash TEXT UNIQUE NOT NULL, nonce_hash TEXT UNIQUE NOT NULL)")
        try:
            db.executemany("INSERT INTO receipts VALUES (?, ?, ?)", entries)
        except sqlite3.IntegrityError as error:
            raise ValueError("Replayed authority record or signer nonce") from error


def validate_supplement(root, record, scope, operations, trusted):
    """Verify signed supplemental observations without converting them into gates."""
    operation = operations[record["gate"]]
    if record["kind"] not in operation["kinds"] or len(record["evidence"]) != 1:
        raise ValueError("Invalid supplemental authority kind")
    ref = record["evidence"][0]
    document = load_verified(safe(root, ref["path"]), ref["sha256"])
    fields = {"schemaVersion", "gate", "kind", "scopeSha256", "authorizationReference", "checks"}
    if (set(document) != fields or type(document["schemaVersion"]) is not int or document["schemaVersion"] != 1
            or document["gate"] != record["gate"] or document["kind"] != record["kind"]
            or document["scopeSha256"] != record["intakeScope"]["sha256"]):
        raise ValueError("Supplemental evidence scope mismatch")
    start, end = timestamp(scope["windowStart"]), timestamp(scope["windowEnd"])
    issued = timestamp(record["verifiedAt"])
    if record["kind"] == "authorization":
        if record.get("authorizedAction") != record["gate"] or document["authorizationReference"] is not None:
            raise ValueError("Supplemental authorization mismatch")
    else:
        reference = record.get("authorizationReference")
        if not reference or document["authorizationReference"] != reference or reference not in trusted:
            raise ValueError("Supplemental execution authorization required")
        auth, _ = trusted[reference]
        if (auth["kind"] != "authorization" or auth["gate"] != record["gate"]
                or auth.get("authorizedAction") != record["gate"]
                or timestamp(auth["verifiedAt"]) > start or timestamp(auth["expiresAt"]) < end):
            raise ValueError("Supplemental execution authorization mismatch")
        auth_scope = load_verified(safe(root, auth["intakeScope"]["path"]), auth["intakeScope"]["sha256"])
        if any(auth_scope[k] != scope[k] for k in
               ("environmentId", "sourceIdentity", "registrySha256", "sourceCommit", "imageDigest",
                "windowStart", "windowEnd")):
            raise ValueError("Supplemental execution window mismatch")
    checks = document["checks"]
    expected = operation["authorizationChecks" if record["kind"] == "authorization" else "targetChecks"]
    if not isinstance(checks, list) or len(checks) != len(expected) or {c["name"] for c in checks} != set(expected):
        raise ValueError("Incomplete supplemental evidence")
    for check in checks:
        if set(check) != {"name", "observedAt", "path", "sha256", "result"} or check["result"] != "PASS":
            raise ValueError("Invalid supplemental observation")
        observed = timestamp(check["observedAt"])
        if observed > issued or (record["kind"] == "target" and not start <= observed <= end):
            raise ValueError("Supplemental observation outside window")
        from evaluate import verify_artifact
        verify_artifact(root, {"path": check["path"], "sha256": check["sha256"]})
    if record["gate"] == "clock-lineage-authorization":
        ref = next(c for c in checks if c["name"] == "lineage")
        lineage = load_verified(safe(root, ref["path"]), ref["sha256"])
        if (set(lineage) != {"lineage", "epoch", "transition", "authorityReference"}
                or lineage["authorityReference"] != record["authorityReference"]):
            raise ValueError("Clock lineage authority mismatch")
        values = [uuid.UUID(lineage[k]) for k in ("lineage", "epoch", "transition")]
        if len(set(values)) != 3 or any(v.int == 0 for v in values):
            raise ValueError("Distinct nonzero clock identities required")
    if record["gate"] == "clock-provisioning-authorization":
        ref = next(c for c in checks if c["name"] == "clock-lineage-authorization")
        link = load_verified(safe(root, ref["path"]), ref["sha256"])
        if (set(link) != {"recordId", "recordSha256"} or link["recordId"] not in trusted
                or record.get("authorizationReference") != link["recordId"]):
            raise ValueError("Separate clock lineage approval required")
        authority, entry = trusted[link["recordId"]]
        if (authority["gate"] != "clock-lineage-authorization" or authority["kind"] != "authorization"
                or entry["sha256"] != link["recordSha256"] or timestamp(authority["verifiedAt"]) > issued
                or timestamp(authority["expiresAt"]) < end):
            raise ValueError("Clock lineage approval mismatch")


def validate_intake(root, policy, pin, evidence, registry, expected, now, database):
    trusted = trusted_records(root, policy, pin)
    if not trusted:
        raise ValueError("No independently trusted records")
    gates = {g["id"]: g for g in registry["gates"]}
    operations = load(root / "ops/readiness/supplemental-authorities.json")["operations"]
    if expected["registrySha256"] != registry_identity(registry):
        raise ValueError("Registry identity mismatch")
    submitted = {r["id"]: r for r in evidence["records"]}
    if len(submitted) != len(evidence["records"]):
        raise ValueError("Duplicate submitted record")
    reports = []
    receipts = []
    supplemental = set()
    for rid, (record, entry) in trusted.items():
        gate = gates.get(record["gate"])
        operation = operations.get(record["gate"])
        if not operation and (gate is None or gate["kind"] not in ("owner", "target", "authorization", "provenance")):
            raise ValueError("Unknown or non-authority gate")
        if not operation:
            expected_kind = "owner" if gate["kind"] == "provenance" else gate["kind"]
            if record["kind"] != expected_kind and not (gate["kind"] == "target" and record["kind"] == "authorization"):
                raise ValueError("Authority kind does not match gate")
        supporting = (rid not in submitted and record["kind"] == "authorization"
                      and (bool(operation) or gate["kind"] == "target"))
        scope = validate_scope(root, record, expected, now, supporting)
        if operation:
            supplemental.add(rid)
            validate_supplement(root, record, scope, operations, trusted)
        else:
            validate_target_binding(root, record, gate, scope, expected)
        if record["kind"] == "authorization" and record.get("authorizedAction") != record["gate"]:
            raise ValueError("Authorization action mismatch")
        if rid in submitted:
            item = submitted[rid]
            if item["gate"] != record["gate"] or item.get("artifacts") != record["evidence"]:
                raise ValueError("Submitted evidence differs from signed evidence")
            if operation and (item.get("status") != record["status"] or item.get("scope") != record["kind"]
                    or item.get("sourceIdentity") != record["sourceIdentity"]
                    or item.get("verifiedAt") != record["verifiedAt"] or item.get("provenance") != "current"):
                raise ValueError("Supplemental submission metadata mismatch")
        elif not (record["kind"] == "authorization" and (operation or gate["kind"] == "target")
                  and any(r.get("authorizationReference") == rid for r, _ in trusted.values())):
            raise ValueError("Unreferenced authority record")
        if rid in submitted:
            receipts.append((digest(rid), entry["sha256"], digest(record["keyId"] + ":" + scope["nonce"])))
        reports.append({"id": rid, "gate": record["gate"], "recordSha256": entry["sha256"],
                        "scopeSha256": record["intakeScope"]["sha256"]})
    if not submitted or any(rid not in trusted for rid in submitted):
        raise ValueError("Unsigned submitted evidence")
    regular = {**evidence, "records": [r for r in evidence["records"] if r["id"] not in supplemental]}
    results = evaluate(root, registry, regular, expected["sourceIdentity"], now, trusted)
    by_gate = {r["id"]: r for r in results}
    for item in submitted.values():
        if item["id"] in supplemental:
            continue
        result = by_gate[item["gate"]]
        if ("pinned authority attestation verified" not in result["checks"]
                and "Historical bytes and independently pinned custody disposition verified" not in result["checks"]
                and "Authenticated target measurements satisfy approved OD-07 limits" not in result["checks"]):
            raise ValueError("Submitted record failed gate validation: " + item["gate"])
        if result["status"] == "FAILED":
            raise ValueError("Submitted gate failed: " + item["gate"])
    record_receipts(database, receipts)
    return {"status": "VERIFIED_FOR_INTAKE", "records": reports,
            "gates": [{"id": r["id"], "status": r["status"]} for r in results],
            "notice": "Receipt does not authorize execution or close dependencies."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("trust-policy", "trust-sha256", "evidence", "environment-id", "source-commit",
                 "image-digest", "receipt-db", "output"):
        parser.add_argument("--" + name, required=True)
    args = parser.parse_args()
    try:
        if (not re.fullmatch(r"sha256:[0-9a-f]{64}", args.image_digest)
                or not args.environment_id.strip() or not candidate_source_matches(args.source_commit)):
            raise ValueError("Candidate identity or source mismatch")
        registry = load(ROOT / "ops/readiness/requirements.json")
        expected = dict(sourceIdentity=source_identity(), registrySha256=registry_identity(registry),
                        environmentId=args.environment_id, sourceCommit=args.source_commit,
                        imageDigest=args.image_digest)
        output = Path(args.output)
        if output.exists():
            raise ValueError("Output must be a new file")
        report = validate_intake(ROOT, args.trust_policy, args.trust_sha256,
                                 load(safe(ROOT, args.evidence)), registry, expected,
                                 dt.datetime.now(dt.timezone.utc), args.receipt_db)
        with output.open("x", encoding="utf-8", newline="\n") as stream:
            json.dump(report, stream, indent=2, sort_keys=True)
            stream.write("\n")
        print("VERIFIED_FOR_INTAKE")
        return 0
    except (ValueError, KeyError, TypeError, OSError, sqlite3.Error, subprocess.SubprocessError) as error:
        print("REJECTED:", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
