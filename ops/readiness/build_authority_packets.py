"""Build unsigned, offline authority requests from the current gate contracts."""
import argparse
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import subprocess

from authority_contracts import audit
from evaluate import ROOT, load, registry_identity, source_identity
from paper_decisions import OWNER_GATES
from evaluate_resource_limits import APPROVED_VALUES

BASE = "docs/evidence/paper-parallel-closure-20270102"
LEDGER = BASE + "/gate-ledger.json"
BASELINE = "bb32c9a9c6fe91b1f3057b8a13d8545205e74316"
CONTRACTS = "ops/readiness/authority-contracts.json"
SUPPLEMENT = "ops/readiness/supplemental-authorities.json"
REGISTRY = "ops/readiness/requirements.json"
SNAPSHOT = "docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot"
PINNED_MANIFEST = "docs/evidence/paper-final-20261218/manifest.json"
COMMON = [
    LEDGER, BASE + "/verification.json", BASE + "/sha256-manifest.json",
    BASE + "/historical-custody-audit.json", SNAPSHOT, PINNED_MANIFEST,
    CONTRACTS, SUPPLEMENT, REGISTRY,
    "docs/closure/OD07_OWNER_APPROVAL_20261229.md",
    "ops/readiness/attestation.schema.json", "ops/readiness/intake-scope.schema.json",
    "ops/readiness/intake-time-proof.schema.json", "ops/readiness/target-submission.schema.json",
    "ops/readiness/target-observation.schema.json",
    "ops/readiness/trust-policy.schema.json",
    "docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md",
    "docs/closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md",
    "docs/closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md",
]
EXTRA = {
    "visual-owner": ["docs/closure/visual-review-current.json", "docs/WP11_VISUAL_EVIDENCE.md"],
    "paper-owner": ["docs/closure/PAPER_OWNER_REVIEW.md", "ops/readiness/paper_decisions.py"],
    "paper-history": ["docs/closure/PAPER_PROVENANCE_REVIEW_20270101.md"],
    "paper-activation": ["ops/readiness/paper_decisions.py"],
    "resource-target": ["ops/readiness/evaluate_resource_limits.py"],
    "od07-owner": ["ops/readiness/evaluate_resource_limits.py"],
}
DETAILS = {
    "paper-history": "Retain the pinned snapshot and disposition. The snapshot matches the pinned manifest and registry; original execution custody is unverified. Evidence custodian supplies the original execution association and statement plus original evidence, or product owner supplies a formal exception with rationale, risk and compensating controls. Include registryReconciliationReference in either path.",
    "paper-owner": "Supply one paper-readiness-disposition with all criteria in paper_decisions.OWNER_GATES, each bound to the corresponding evaluated record and artifact hash; no unresolved conditions for SATISFIED. This grants no activation.",
    "paper-activation": "Supply a separately signed paper-activation-scope with exact routes, candidate, environment, window, limits, rollback and owner disposition references and stop conditions. All dependencies must pass first. This packet performs no activation.",
    "od07-owner": "Review the ten previously approved numerical limits against authenticated target measurements. Provide the current signed disposition; retain the historical OD-07 approval unchanged.",
    "visual-owner": "Review the bound visual build and accessibility evidence and record the product owner's explicit visual disposition.",
    "shared-assistance": "Record scoped product-owner authorization for shared assistance. Implementation and verification remain separate gates.",
    "shared-workflow": "Record scoped product-owner authorization for shared revision recovery and deletion. Implementation and verification remain separate gates.",
    "release": "Obtain separate release-authority authorization only after all applicable dependencies pass. This request grants no deployment permission.",
    "clock-lineage-authorization": "Clock authority approves lineage, epoch and transition identities. This does not authorize database initialization.",
    "clock-provisioning-authorization": "Database custodian separately authorizes the one-time guarded transition after lineage, TLS, affinity and protected recovery verification. Stop on uncertain commit.",
    "acceptance-ssl": "Database custodian authorizes the acceptance-only disconnect window and recovery; independent database verifier observes both TLS legs and reconnection. No change is authorized by this packet.",
    "acceptance-session-affinity": "Database custodian authorizes the scoped probe; independent verifier records backend affinity, contention, TLS, skew and cleanup.",
    "acceptance-persistence": "Acceptance owner authorizes scoped Book/Brick test accounts only after clock and TLS pass. Independent verifier records save, restore, export, isolation, replay, uncertain outcome and restart.",
    "mailjet-recipient-authorization": "Controlled recipient supplies explicit consent using the approved channel. Do not include mailbox contents or credentials.",
    "mailjet-delivery": "Sender custodian verifies free-plan sender and recipient consent before authorization. Delivery verifier records actual receipt, redemption, replay denial and session revocation. No messages are sent by this package.",
    "intake-time-authority": "Independently sign the fresh challenge in the time-proof schema during the protected intake session. The time signer must be distinct from every record signer. Never pre-sign or use local wall time as authority.",
    "cursor-target": "Provide candidate-bound key custody, rotation, retained-decrypt, revocation, nonce uniqueness and clock observations. Use key references only. The deployment security owner authorizes; the key custodian independently verifies.",
    "proxy-target": "Provide trusted peer policy and ingress observations, header overwrite and direct-origin denial, bound to the actual candidate. Use sanitized address mappings and retain original observations under custodian control.",
    "security-target": "Provide security handoff and review covering sessions, reset, CSRF, ownership, rate limits, redaction, database privileges and key custody. Authorization and verification require distinct identities and keys.",
    "clock-target": "Provide lineage and fencing, restart and unavailable-authority observations after separately authorized provisioning. Database custodian authorizes execution; clock authority verifies the result.",
    "recovery-target": "Provide a protected backup and isolated restore, schema, data, ownership, privilege, RPO/RTO and cleanup evidence. Separate authorization from verification identities.",
    "migration-target": "Provide the reviewed migration catalog, order, compatibility and irreversible-operation review with backup and cleanup evidence. Stop before any unapproved migration.",
    "rollback-target": "Provide isolated restore and rollback readiness, irreversible-operation review, RPO/RTO, monitoring and cleanup. Do not assume migrations can be reversed.",
    "deployment-configuration": "Provide candidate source and image identity, redacted configuration and secret references, dependency health, proxy, clock and artifact integrity observations. Separate authorization and verification identities.",
    "resource-target": "Provide authorized bounded CSV/PDF sequential and concurrent observations, correctness, fingerprints, memory, cancellation and cleanup. Bind the ten OD-07 policy observations to the actual candidate.",
}
ATTACHMENTS = {
    "cursor-target": ["target-identity", "security-manifest", "cursor-observations"],
    "proxy-target": ["target-identity", "security-manifest", "ingress-policy", "ingress-observations"],
    "clock-target": ["security-manifest", "target-identity"],
    "security-target": ["security-manifest", "security-review"],
    "resource-target": ["resource-manifest", "target-identity"],
    "recovery-target": ["recovery-manifest", "target-identity"],
    "migration-target": ["backup-report", "migration-report", "target-identity"],
    "rollback-target": ["recovery-manifest", "rollback-report", "target-identity"],
    "deployment-configuration": ["redacted-config", "target-identity"],
}
DERIVED = {
    "paper-runtime": ["paper-activation"],
    "shared-assistance-implementation": ["shared-assistance"],
    "shared-workflow-implementation": ["shared-workflow"],
    "resource-policy-comparison": ["resource-target", "od07-owner"],
}
STOP = "Stop on missing authorization, identity or hash mismatch, stale time, failed isolation, unsafe rollback, unverified cleanup or any out-of-window observation. Preserve evidence; do not retry an uncertain mutation."

INTAKE = """# Independent authority intake

These are unsigned requests. A request grants no execution, release or
activation permission. Each role packet lists separate decisions. For target
results, obtain the separately signed same-gate authorization first. The
authorization and observation signers must have distinct identities and keys,
even when their role names match. The security administrator independently
controls the verifier, policy pin, journal and trusted time channel.

## Return artifacts

Use the [authority contracts](../../../ops/readiness/authority-contracts.json),
[attestation schema](../../../ops/readiness/attestation.schema.json),
[intake scope schema](../../../ops/readiness/intake-scope.schema.json) and
[target submission schema](../../../ops/readiness/target-submission.schema.json).
Supply the signed record, its hash-bound scope, and original redacted evidence
attachments. Bind the actual source identity, registry, environment, source
commit, image digest, authorized UTC window and unique nonce. Target evidence
must include its candidate identity, authorization reference, checks and
cleanup. Use the specialized contracts in the role packet and
[operations runbook](../../closure/PAPER_AUTHORITY_OPERATIONS_20270102.md).
The protected policy must contain the genuine records and independently
authorized public keys. The administrator verifies identities, role scopes,
fingerprint and access controls through independent channels. Never include
private keys or credentials. An unsigned request or local test is not a receipt.

## Protected journal intake

Follow the [administrator checklist](../../closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md)
for protected paths, independent pin installation and checkpoint verification.
From the protected checkout, the administrator enters approved values locally.
The submitted bundle contains at most one regular record per gate; supporting
authorizations are in the pinned policy. Use the reviewed current evidence
baseline, or the last journal-bound exported candidate for subsequent intake.
The time authority signs the fresh challenge in
[the time-proof schema](../../../ops/readiness/intake-time-proof.schema.json).
The commands write a local protected journal only after validation.

    $python = Read-Host 'Approved Python executable'
    $policy = Read-Host 'Protected public policy path'
    $pin = Read-Host 'Independently verified policy SHA-256'
    $bundle = Read-Host 'Repository-relative submitted bundle'
    $baseline = Read-Host 'Repository-relative reviewed baseline evidence'
    $proof = Read-Host 'Protected fresh time proof path'
    $environment = Read-Host 'Verified environment ID'
    $commit = Read-Host 'Verified source commit'
    $image = Read-Host 'Verified sha256 image digest'
    $journal = Read-Host 'Protected receipt journal path'
    $head = Read-Host 'Independently retained journal head'
    $report = Read-Host 'New protected intake report path'
    $reject = Read-Host 'New protected rejection report path'
    Remove-Item Env:PYTHONPATH, Env:PYTHONHOME, Env:PYTHONSTARTUP -ErrorAction SilentlyContinue
    & $python -s -B ops/readiness/intake_authority.py --trust-policy $policy --trust-sha256 $pin --evidence $bundle --baseline-evidence $baseline --time-proof $proof --environment-id $environment --source-commit $commit --image-digest $image --receipt-db $journal --journal-head $head --output $report --rejection-report $reject
    if ($LASTEXITCODE -ne 0) { throw 'Intake rejected; inspect protected audit before retry' }
    & $python -s -B ops/readiness/receipt_journal.py --database $journal
    if ($LASTEXITCODE -ne 0) { throw 'Journal verification failed' }

Independently retain and compare the new journal head. The time proof must be
fresh and challenge-bound during the interactive intake. If the journal is new,
the independently recorded initial head is 64 zeroes and the file must not
exist. Never reset a journal. On output failure after a commit, stop and
reconcile the journal independently.

    $newHead = Read-Host 'Independently retained new journal head'
    $candidate = Read-Host 'New repository-relative candidate evidence path'
    & $python -s -B ops/readiness/export_intake_candidate.py --report $report --database $journal --journal-head $newHead --output $candidate
    if ($LASTEXITCODE -ne 0) { throw 'Candidate export rejected' }
    $evaluation = Read-Host 'New protected evaluation directory'
    & $python -s -B ops/readiness/evaluate.py --evidence $candidate --trust-policy $policy --trust-sha256 $pin --output $evaluation
    $evaluationExit = $LASTEXITCODE
    if ($evaluationExit -notin @(0,2)) { throw 'Evaluation failed' }

Exit 2 means blocked. Review direct and dependency transitions, preserve
original signed artifacts, journal checkpoints and output hashes. The evaluator
preview uses host time, which must be checked against trusted time. No result
authorizes a hosted operation. Return only redacted evidence via the approved
channel. Supplemental records do not directly advance gates.
"""


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def write_json(path, value):
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")


def build(root, output):
    audit(root)
    registry = load(root / REGISTRY)
    contracts = load(root / CONTRACTS)["contracts"]
    supplemental = load(root / SUPPLEMENT)["operations"]
    ledger = load(root / LEDGER)
    gates = {g["id"]: g for g in registry["gates"]}
    results = {g["id"]: g for g in ledger["gates"]}
    if (set(gates) != set(results) or ledger["sourceIdentity"] != source_identity(root)
            or ledger["registrySha256"] != registry_identity(registry)):
        raise ValueError("Baseline ledger identity mismatch")
    inventory = {}
    def reference(path):
        if path not in inventory:
            file = root / path
            if not file.is_file() or not file.resolve().is_relative_to(root.resolve()):
                raise ValueError("Missing or unsafe evidence reference: " + path)
            # The corrected runbook is published with this packet. All other
            # references retain the exact baseline Git blob bytes.
            if path == "docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md":
                blob = file.read_bytes().replace(b"\r\n", b"\n")
                basis = "published-runbook-lf"
            else:
                blob = subprocess.check_output(["git", "show", BASELINE + ":" + path], cwd=root)
                basis = "baseline-git-blob"
            inventory[path] = {"path": path, "sha256": hashlib.sha256(blob).hexdigest(), "basis": basis}
        return inventory[path]
    for path in COMMON:
        reference(path)

    def dependencies(gid, seen=None):
        seen = set() if seen is None else seen
        if gid in seen or gid not in gates:
            return seen
        seen.add(gid)
        for dep in gates[gid].get("dependsOn", []):
            dependencies(dep, seen)
        return seen

    requests = []
    for gid, contract in contracts.items():
        for kind, roles in contract["roles"].items():
            for role in roles:
                if gid == "paper-history":
                    branch = "ORIGINAL_CUSTODY_VERIFIED" if role == "evidence-custodian" else "OWNER_EXCEPTION_APPROVED"
                else:
                    branch = None
                checks = (supplemental[gid].get(kind + "Checks", []) if gid in supplemental
                          else contract.get("requiredChecks", []) if kind == "target" else [])
                if gid == "paper-owner":
                    checks = sorted(OWNER_GATES)
                elif gid == "od07-owner":
                    checks = list(APPROVED_VALUES)
                elif gid == "paper-history":
                    checks = ["pinned snapshot", "registry reconciliation", branch, "authority reference"]
                elif gid == "paper-activation":
                    checks = ["paper-owner", "od07-owner", "rollback-target", "routes", "window", "stop conditions"]
                elif kind == "authorization" and contract.get("evidenceContract") == "target-submission":
                    checks = ["candidate identity", "environment", "source commit", "image digest",
                              "window start", "window end", "stop conditions", "cleanup reference"]
                affected = supplemental[gid]["gates"] if gid in supplemental else ([gid] if gid in gates else [])
                scope_gates = set().union(*(dependencies(g) for g in affected)) if affected else set()
                refs = sorted(set(COMMON) | set(EXTRA.get(gid, [])) |
                              {p for g in scope_gates for p in results[g]["artifacts"]})
                requests.append(dict(
                    requestId=role + "/" + gid + "/" + kind, role=role, gate=gid, kind=kind,
                    branch=branch, affectedGates=affected, gateStatus=results.get(gid, {}).get("status", "SUPPLEMENTAL"),
                    acceptance=([gates[g]["closure"] for g in affected] if affected else
                                ["Fresh independent challenge-bound time proof"]),
                    checks=checks, attachments=(
                        (["pinned snapshot", "custody disposition", "original execution statement", "original execution evidence"]
                         if branch == "ORIGINAL_CUSTODY_VERIFIED" else
                         ["pinned snapshot", "custody disposition", "formal exception"]) if gid == "paper-history"
                        else list(dict.fromkeys(["target-identity"] + ATTACHMENTS.get(gid, []) +
                                           ["per-check observation attachments"])) if kind == "target" and gid not in supplemental
                        else ["supplemental-observations"] if gid in supplemental and gid != "intake-time-authority"
                        else ["challenge-bound time proof"] if gid == "intake-time-authority"
                        else ["execution-scope document"] if kind == "authorization" and contract.get("evidenceContract") == "target-submission"
                        else [contract.get("evidenceContract", "signed-disposition")]),
                    detail=DETAILS.get(gid, "Provide the scoped " + kind + " record and candidate-bound observations for the listed checks."),
                    dependencies={g: results[g]["status"] for g in sorted(scope_gates - {gid})
                                  if results[g]["status"] not in ("PASS_LOCAL", "NOT_APPLICABLE")},
                    evidence=[reference(p) for p in refs], stop=STOP))
    requests.append(dict(
        requestId="security-administrator/trust-bootstrap", role="security-administrator",
        gate=None, kind="administrative", branch=None, affectedGates=[],
        gateStatus="INTAKE_PREREQUISITE",
        acceptance=["Independent managed trust policy and protected review host"],
        checks=["independent fingerprint", "effective access", "protected verifier", "journal custody"],
        attachments=["administrator approval and ACL record", "independent fingerprint comparison reference",
                     "reviewed verifier identity and protected journal checkpoint"],
        detail="Follow the security bootstrap. Independently verify policy and public-key identities, install the approved pin through the administrator-controlled process and retain the audit record. No gate approval is implied.",
        dependencies={}, evidence=[reference(p) for p in COMMON], stop=STOP))
    by_role = defaultdict(list)
    for request in requests:
        by_role[request["role"]].append(request)
    output.mkdir(parents=True, exist_ok=False)
    (output / "roles").mkdir()
    write_json(output / "evidence-inventory.json", list(inventory.values()))
    write_json(output / "requests.json", {"schemaVersion": 1, "baseline": BASELINE,
               "sourceIdentity": ledger["sourceIdentity"], "registrySha256": ledger["registrySha256"],
               "status": "PREPARED_UNSIGNED", "requests": requests})
    tracker = []
    for gid, gate in gates.items():
        direct = [r for r in requests if r["gate"] == gid]
        related = DERIVED.get(gid, [])
        tracker.append(dict(gate=gid, status=results[gid]["status"], kind=gate["kind"],
                            dependencies=gate.get("dependsOn", []),
                            requests=[r["requestId"] for r in direct],
                            resolveThrough=related, acceptance=gate["closure"],
                            derivedArtifacts=(
                                ["comparison record", "resource manifest", "approved limits document",
                                 "targetAttestation", "limitAttestation"] if gid == "resource-policy-comparison"
                                else ["separately authorized implementation and verification"] if related else []),
                            requestedArtifacts={r["requestId"]: r["attachments"] for r in direct},
                            relatedRequests=[r["requestId"] for r in requests
                                             if gid in r["affectedGates"] and r["gate"] != gid],
                            verification="No new authority record required" if not direct and not related
                            else ("Resource comparison record referencing target and limit attestations; run evaluate_resource_limits.py and protected intake"
                                  if gid == "resource-policy-comparison" else
                                  "Protected intake, journal-bound export and evaluator; see INTAKE.md")))
    write_json(output / "gate-tracker.json", tracker)
    (output / "INTAKE.md").write_text(INTAKE, encoding="utf-8", newline="\n")
    index = ["# Paper authority execution packets", "",
             "Prepared unsigned. No authority has responded. No hosted action is authorized.",
             "Baseline: `" + BASELINE + "`.",
             "Evidence references use baseline Git blob bytes, except the corrected published runbook (LF). "
             "For unsealed Markdown on Windows, use `git show <baseline>:<path>` to verify those bytes.",
             "", "## Authority packets", ""]
    index += ["- [" + role + "](roles/" + role + ".md)" for role in sorted(by_role)]
    index += ["", "## Gate return tracker", "",
              "| Gate | Status | Request or dependency |", "| --- | --- | --- |"]
    for item in tracker:
        route = item["requests"] or item["resolveThrough"]
        index.append("| " + item["gate"] + " | " + item["status"] + " | " +
                     (", ".join(route) or "Historical local evidence / recorded applicability") + " |")
    index += ["", "See [requests.json](requests.json) for separate supplemental operations and "
              "[gate-tracker.json](gate-tracker.json) for dependency mappings. "
              "[INTAKE.md](INTAKE.md) contains the protected return procedure. "
              "Derived resource comparison requires a separately assembled comparison record "
              "referencing the authenticated target and limit attestations. Runtime implementation "
              "gates require separately authorized implementation and verification after scope approval."]
    (output / "INDEX.md").write_text("\n".join(index) + "\n", encoding="utf-8", newline="\n")
    for role, items in sorted(by_role.items()):
        lines = ["# " + role, "", "Unsigned requests. No action or approval is implied.",
                 "Baseline source identity: " + ledger["sourceIdentity"] + ".",
                 "Registry identity: " + ledger["registrySha256"] + ".",
                 "Use [INTAKE.md](../INTAKE.md) for independent verification and journal intake.", ""]
        for item in sorted(items, key=lambda r: r["requestId"]):
            lines += ["## " + (item["gate"] or "Trust bootstrap") + " — " + item["kind"], "",
                      "Request ID: `" + item["requestId"] + "`",
                      "Current status: " + item["gateStatus"],
                      "Affected gates: " + (", ".join(item["affectedGates"]) or "intake only"),
                      "Acceptance: " + "; ".join(item["acceptance"]),
                      "Action: " + item["detail"],
                      "Required checks: " + (", ".join(item["checks"]) or "See the scoped document contract"),
                      "Required attachments: " + (", ".join(item["attachments"]) or "See scoped document contract"),
                      "Stop conditions: " + item["stop"], "", "Verified baseline references:"]
            if item["branch"]:
                lines += ["Disposition path: " + item["branch"]]
            lines += ["- `" + e["path"] + "` — `" + e["sha256"] + "`" for e in item["evidence"]]
            lines += [""]
        (output / "roles" / (role + ".md")).write_text("\n".join(lines).rstrip() + "\n", encoding="utf-8", newline="\n")
    write_json(output / "sha256-manifest.json", {
        p.relative_to(output).as_posix(): digest(p)
        for p in sorted(output.rglob("*")) if p.is_file()
    })
    return requests, tracker


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    requests, tracker = build(ROOT, args.output.resolve())
    print(json.dumps({"requests": len(requests), "gates": len(tracker), "status": "PREPARED_UNSIGNED"}))


if __name__ == "__main__":
    main()
