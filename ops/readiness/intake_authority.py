"""Offline authority intake. Records receipts locally; never operates on a target."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import secrets
import sqlite3
import subprocess
import sys
import time
import uuid

from evaluate import (ROOT, evaluate, load, load_verified, registry_identity, safe,
                      source_identity, timestamp, trusted_records)
from intake_time import trusted_bounds
from receipt_journal import append_receipt, known_receipts, canonical
from authority_contracts import audit, check_role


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


def validate_target_binding(root, record, gate, scope, expected, earliest=None):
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
        if earliest and (timestamp(submission["observedAt"]) > earliest or
                         any(timestamp(c["observedAt"]) > earliest for c in submission["checks"])):
            raise ValueError("Target observation may be in the future")
        identities = [a for a in submission["attachments"] if a.get("role") == "target-identity"]
        if len(identities) != 1:
            raise ValueError("One target identity required")
        identity = read(identities[0])
        if earliest and timestamp(identity["observedAt"]) > earliest:
            raise ValueError("Target identity may be in the future")
        if any(identity.get(k) != expected[k] for k in
               ("sourceIdentity", "environmentId", "sourceCommit", "imageDigest")):
            raise ValueError("Target identity differs from intake scope")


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
                or auth["authorityIdentity"] == record["authorityIdentity"]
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
                or authority["authorityIdentity"] == record["authorityIdentity"]
                or authority["keyId"] == record["keyId"]
                or entry["sha256"] != link["recordSha256"] or timestamp(authority["verifiedAt"]) > issued
                or timestamp(authority["expiresAt"]) < end):
            raise ValueError("Clock lineage approval mismatch")
    if record["gate"] == "mailjet-delivery" and record["kind"] == "authorization":
        ref = next(c for c in checks if c["name"] == "consent")
        link = load_verified(safe(root, ref["path"]), ref["sha256"])
        if (set(link) != {"recordId", "recordSha256"} or link["recordId"] not in trusted
                or record.get("authorizationReference") != link["recordId"]):
            raise ValueError("Separate recipient authorization required")
        authority, entry = trusted[link["recordId"]]
        if (authority["gate"] != "mailjet-recipient-authorization" or authority["kind"] != "authorization"
                or authority["authorityIdentity"] == record["authorityIdentity"]
                or authority["keyId"] == record["keyId"] or entry["sha256"] != link["recordSha256"]
                or timestamp(authority["verifiedAt"]) > issued or timestamp(authority["expiresAt"]) < end):
            raise ValueError("Recipient authorization mismatch")


def validate_intake(root, policy, pin, evidence, registry, expected, now, database,
                    baseline=None, earliest=None, time_proof_hash=None, deadline_ns=None, time_authority=None, journal_head=None):
    if (baseline is None or earliest is None or deadline_ns is None
            or not re.fullmatch(r"[0-9a-f]{64}", time_proof_hash or "")
            or not isinstance(time_authority, dict)
            or any(not re.fullmatch(r"[0-9a-f]{64}", time_authority.get(k, ""))
                   for k in ("authoritySha256", "keyIdSha256"))
            or not re.fullmatch(r"[0-9a-f]{64}", journal_head or "")):
        raise ValueError("Independent time proof and baseline required")
    if earliest > now:
        raise ValueError("Invalid trusted time interval")
    trusted = trusted_records(root, policy, pin)
    if not trusted:
        raise ValueError("No independently trusted records")
    audit(root)
    policy_data = load_verified(Path(policy).resolve(), pin)
    contracts = load(root / "ops/readiness/authority-contracts.json")["contracts"]
    gates = {g["id"]: g for g in registry["gates"]}
    operations = load(root / "ops/readiness/supplemental-authorities.json")["operations"]
    if expected["registrySha256"] != registry_identity(registry):
        raise ValueError("Registry identity mismatch")
    submitted = {r["id"]: r for r in evidence["records"]}
    if len(submitted) != len(evidence["records"]):
        raise ValueError("Duplicate submitted record")
    prior = {r["id"]: r for r in baseline["records"]}
    if len(prior) != len(baseline["records"]) or set(prior) & set(submitted):
        raise ValueError("Duplicate baseline or submitted record")
    known = known_receipts(database)
    for rid, item in prior.items():
        gate = gates.get(item["gate"])
        if gate is None:
            raise ValueError("Unknown baseline gate")
        if gate["kind"] not in ("local", "applicability", "resource-policy"):
            if (rid not in trusted or (digest(rid), trusted[rid][1]["sha256"]) not in known
                    or item["artifacts"] != trusted[rid][0]["evidence"]):
                raise ValueError("Baseline authority receipt not previously verified")
    reports = []
    receipts = []
    supplemental = set()
    for rid, (record, entry) in trusted.items():
        check_role(record, policy_data, contracts)
        if (digest(record["authorityIdentity"]) == time_authority["authoritySha256"]
                or digest(record["keyId"]) == time_authority["keyIdSha256"]):
            raise ValueError("Independent time authority required")
        gate = gates.get(record["gate"])
        operation = operations.get(record["gate"])
        if not operation and (gate is None or gate["kind"] not in ("owner", "target", "authorization", "provenance")):
            raise ValueError("Unknown or non-authority gate")
        if not operation:
            expected_kind = "owner" if gate["kind"] == "provenance" else gate["kind"]
            if record["kind"] != expected_kind and not (gate["kind"] == "target" and record["kind"] == "authorization"):
                raise ValueError("Authority kind does not match gate")
        supporting = (rid not in submitted and rid not in prior and record["kind"] == "authorization"
                      and (bool(operation) or gate["kind"] == "target"))
        if timestamp(record["verifiedAt"]) > earliest:
            raise ValueError("Authority record may be in the future")
        scope = validate_scope(root, record, expected, now, supporting)
        if operation:
            supplemental.add(rid)
            validate_supplement(root, record, scope, operations, trusted)
        else:
            validate_target_binding(root, record, gate, scope, expected, earliest)
            if record["kind"] == "target" and gate["kind"] == "target":
                authorization = trusted.get(record.get("authorizationReference"), (None,))[0]
                if (not authorization or authorization.get("authorityIdentity") == record["authorityIdentity"]
                        or authorization.get("keyId") == record["keyId"]):
                    raise ValueError("Independent target authorization authority required")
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
        elif rid in prior:
            if prior[rid]["gate"] != record["gate"] or prior[rid]["artifacts"] != record["evidence"]:
                raise ValueError("Prior receipt evidence mismatch")
        elif not (record["kind"] == "authorization" and (operation or gate["kind"] == "target")
                  and any(r.get("authorizationReference") == rid for r, _ in trusted.values())):
            raise ValueError("Unreferenced authority record")
        if rid in submitted:
            receipts.append((digest(rid), entry["sha256"], digest(record["keyId"] + ":" + scope["nonce"])))
        reports.append({"id": rid, "gate": record["gate"], "kind": record["kind"],
                        "authorityIdentitySha256": digest(record["authorityIdentity"]),
                        "keyIdSha256": digest(record["keyId"]), "recordSha256": entry["sha256"],
                        "scopeSha256": record["intakeScope"]["sha256"],
                        "evidenceSha256": [a["sha256"] for a in record["evidence"]],
                        "validation": "VERIFIED"})
    if not submitted or any(rid not in trusted for rid in submitted):
        raise ValueError("Unsigned submitted evidence")
    # Replace evidence for the same gate, never for an unrelated gate.
    incoming_gates = {r["gate"] for r in submitted.values() if r["id"] not in supplemental}
    if len(incoming_gates) != sum(r["id"] not in supplemental for r in submitted.values()):
        raise ValueError("Multiple incoming records for one gate")
    old_regular = [r for r in baseline["records"] if r["id"] not in supplemental]
    regular = {**evidence, "records": [r for r in old_regular if r["gate"] not in incoming_gates] +
               [r for r in evidence["records"] if r["id"] not in supplemental]}
    before = evaluate(root, registry, {**baseline, "records": old_regular}, expected["sourceIdentity"], now, trusted)
    results = evaluate(root, registry, regular, expected["sourceIdentity"], now, trusted)
    previous = {r["id"]: r for r in before}
    by_gate = {r["id"]: r for r in results}
    transitions = []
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
        rid = item["id"]
        old = [r for r in old_regular if r["gate"] == item["gate"]]
        transitions.append({"transitionType": "RECEIPT", "gate": item["gate"], "priorDisposition": previous[item["gate"]]["status"],
                            "newDisposition": result["status"], "receiptIdentity": rid,
                            "priorReceiptIdentity": old[0]["id"] if old and old[0]["id"] in trusted else None,
                            "recordSha256": trusted[rid][1]["sha256"],
                            "evidenceSha256": [a["sha256"] for a in item["artifacts"]],
                            "validation": "VERIFIED", "timestampUpperUtc": now.isoformat()})
    # Dependency propagation is recorded separately from a directly authorized gate.
    receipt_by_gate = {t["gate"]: t for t in transitions}
    def causes(gid, seen=None):
        seen = set() if seen is None else seen
        if gid in seen:
            return set()
        seen.add(gid)
        found = {gid} if gid in receipt_by_gate else set()
        for dependency in gates[gid].get("dependsOn", []):
            found |= causes(dependency, seen)
        return found
    for gid in sorted(gates):
        if gid in receipt_by_gate or previous[gid]["status"] == by_gate[gid]["status"]:
            continue
        originating = sorted(causes(gid))
        if not originating:
            raise ValueError("Unattributed dependency transition: " + gid)
        transitions.append({"transitionType": "DEPENDENCY", "gate": gid,
                            "priorDisposition": previous[gid]["status"],
                            "newDisposition": by_gate[gid]["status"],
                            "receiptIdentity": receipt_by_gate[originating[0]]["receiptIdentity"],
                            "causalReceiptIdentities": [receipt_by_gate[g]["receiptIdentity"] for g in originating],
                            "validation": "VERIFIED_DEPENDENCY",
                            "timestampUpperUtc": now.isoformat()})
    candidate_evidence = {"schemaVersion": 1, "records": regular["records"]}
    candidate_hash = hashlib.sha256(canonical(candidate_evidence)).hexdigest()
    context = {**expected, "candidateEvidenceSha256": candidate_hash,
               "earliestUtc": earliest.isoformat(), "latestUtc": now.isoformat(),
               "timeProofSha256": time_proof_hash, "timeAuthority": time_authority, "records": reports,
               "baselineReceipts": {r["gate"]: r["id"] for r in old_regular if r["id"] in trusted}}
    journal = append_receipt(database, receipts, transitions, context, deadline_ns, journal_head)
    return {"status": "VERIFIED_FOR_INTAKE", "records": reports,
            "candidateEvidenceForReview": candidate_evidence,
            "transitions": transitions, "journal": journal,
            "evaluationPreview": [{"id": r["id"], "status": r["status"]} for r in results],
            "notice": "Receipt does not authorize execution or close dependencies."}


def write_rejection_report(path, evidence_path, error, journal_committed=False, root=ROOT):
    """Write an operator-requested, non-overwriting audit of a failed intake.

    Hashes identify untrusted submitted summaries only. They confer no authority.
    Error text can contain paths or untrusted values, so retain its hash and
    expose only a fixed reason category.
    """
    from receipt_journal import canonical
    message = str(error)
    reasons = {
        "Independent managed trust pin mismatch": "TRUST_PIN_MISMATCH",
        "Independent managed pin mismatch": "TRUST_PIN_MISMATCH",
        "Managed trust pin unavailable": "TRUST_PIN_UNAVAILABLE",
        "Invalid authority signature": "INVALID_SIGNATURE",
        "Public key scope mismatch": "SIGNER_SCOPE_MISMATCH",
        "Intake scope mismatch": "SCOPE_MISMATCH",
        "Expired or invalid authority window": "AUTHORITY_WINDOW_INVALID",
        "Receipt journal differs from independently retained checkpoint": "JOURNAL_HEAD_MISMATCH",
        "Replayed authority record or signer nonce": "REPLAY_REJECTED",
        "Time uncertainty or challenge age exceeded": "TIME_PROOF_EXPIRED",
        "Time proof scope or challenge mismatch": "TIME_PROOF_MISMATCH",
    }
    report = {"schemaVersion": 1, "status": "OUTPUT_FAILED_AFTER_JOURNAL_COMMIT" if journal_committed else "REJECTED",
              "reason": reasons.get(message, "VALIDATION_OR_IO_FAILURE"),
              "errorSha256": digest(message), "submittedBundleSha256": None,
              "submittedSummarySha256": []}
    try:
        bundle = safe(root, evidence_path)
        if bundle.is_file() and bundle.stat().st_size <= 16 * 1024 * 1024:
            data = bundle.read_bytes()
            report["submittedBundleSha256"] = hashlib.sha256(data).hexdigest()
            try:
                document = load(bundle)
                if isinstance(document, dict) and isinstance(document.get("records"), list):
                    report["submittedSummarySha256"] = [
                        hashlib.sha256(canonical(record)).hexdigest() for record in document["records"]]
            except (ValueError, TypeError, OSError):
                pass
    except (ValueError, TypeError, OSError):
        pass
    with Path(path).open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(report, stream, indent=2, sort_keys=True)
        stream.write("\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("trust-policy", "trust-sha256", "evidence", "baseline-evidence", "time-proof",
                 "environment-id", "source-commit", "image-digest", "receipt-db", "journal-head", "output"):
        parser.add_argument("--" + name, required=True)
    parser.add_argument("--rejection-report", help="New operator-controlled audit file for failures")
    args = parser.parse_args()
    journal_committed = False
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
        challenge = secrets.token_hex(32)
        started = time.monotonic_ns()
        print("Time authority challenge: " + challenge, file=sys.stderr, flush=True)
        print("Place the independently signed time proof at the designated path, then press Enter.",
              file=sys.stderr, flush=True)
        if not sys.stdin.readline():
            raise ValueError("Interactive time proof required")
        bounds = trusted_bounds(args.trust_policy, args.trust_sha256, args.time_proof,
                                challenge, started, expected)
        report = validate_intake(ROOT, args.trust_policy, args.trust_sha256,
                                 load(safe(ROOT, args.evidence)), registry, expected,
                                 bounds["latest"], args.receipt_db,
                                 baseline=load(safe(ROOT, args.baseline_evidence)),
                                 earliest=bounds["earliest"], time_proof_hash=bounds["proofSha256"],
                                 deadline_ns=bounds["deadlineNs"],
                                 time_authority={k: bounds[k] for k in ("authoritySha256", "keyIdSha256")},
                                 journal_head=args.journal_head)
        journal_committed = True
        with output.open("x", encoding="utf-8", newline="\n") as stream:
            json.dump(report, stream, indent=2, sort_keys=True)
            stream.write("\n")
        print("VERIFIED_FOR_INTAKE")
        return 0
    except (ValueError, KeyError, TypeError, OSError, sqlite3.Error, subprocess.SubprocessError) as error:
        if args.rejection_report:
            try:
                write_rejection_report(args.rejection_report, args.evidence, error, journal_committed)
            except (ValueError, TypeError, OSError):
                print("Could not write rejection audit; preserve operator diagnostics.")
        print("OUTPUT_FAILED_AFTER_JOURNAL_COMMIT" if journal_committed else "REJECTED:", error)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
