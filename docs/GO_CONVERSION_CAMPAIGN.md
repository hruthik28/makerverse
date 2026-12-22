# Autonomous GO conversion campaign

## Decision

**Production NO_GO.** This campaign prepares and verifies non-production
changes. It grants no target access, numerical approval, release permission,
Paper activation or shared capability authorization.

Baseline main was `710c52ae5667f89a8ca24d462c8a44c98ed6bdfe`.
The [gate register](GO_GATE_REGISTER.md) preserves the original requirements
and historical dispositions. The live report evaluates the working source
against the selected evidence. It cannot issue approvals.

## Workstreams

| Workstream | Local result | Remaining dependency |
| --- | --- | --- |
| Capacity | Corrected phase ordering and invalid numeric handling. Added supplemental boundary inventory. [Preparation](GO_CAPACITY_PREPARATION.md) | Approved isolated execution boundary, authenticated target measurements and owner numerical decision |
| Security | Focused security suite passed. [Target checklist](GO_SECURITY_TARGET_CHECKLIST.md) | OR-05 and OR-08 target custody, ingress, clock, rotation and isolation evidence |
| Deployment | Bounded recovery manifest input and added tests. [Runbook](GO_DEPLOYMENT_RUNBOOK.md) | Approved environment, migration, recovery exercise and operational ownership |
| Paper | Corrected PDF coordinate placement and added regression tests. [Verification](GO_PAPER_VERIFICATION.md) | Original execution custody, owner readiness and separate activation authorization |
| Accessibility | Cross-browser automated checks and synthetic visual comparisons. [Manual protocol](GO_ACCESSIBILITY_PROTOCOL.md), [visual procedure](GO_VISUAL_PROTOTYPE.md) | Manual assistive technology and physical-device evidence, owner visual disposition |
| Evidence | Protected existing output from overwrite and rejected unsafe manifests. Historical verification uses pinned Git bytes. | Fresh source-bound hosted receipt and independently retained historical custody |
| Hosting | [Provider comparison](GO_HOSTING_OPTIONS.md) and inert planning template | Accountable provider, residency, budget, recovery objectives and target authorization |

## Reproduce

From the repository root

```sh
python -B ops/go-campaign/render_register.py --check
python -B -m unittest discover -s ops/go-campaign -p 'test_*.py'
python -B ops/readiness/build_current_report.py --historical
python -B ops/go-campaign/readiness.py --output NEW_REPORT.json
```

The last command is informational. Its exit status does not authorize release.
A source change invalidates old current-source evidence. The original evaluator
and supplemental evaluator must be run separately. Preserve their errors and
never rewrite a sealed record to make either pass.

## Incorporate a new hosted receipt

After a successful packaged CI run, independently verify the GitHub run,
its exact head, job conclusions and artifact origin. Download the sanitized
current-source regression receipt through the authorized GitHub interface.
Obtain its SHA-256 independently and check it against the downloaded bytes.
The following preparation creates a new directory and excludes authority,
historical, unimplemented and offline-validation gates.

```sh
python -B ops/go-campaign/prepare_local_evidence.py --receipt RECEIPT_JSON --sha256 INDEPENDENT_SHA256 --run-url https://github.com/hruthik28/makerverse/actions/runs/RUN_ID --output docs/go-current-evidence/NEW_RUN
python -B ops/readiness/evaluate.py --evidence docs/go-current-evidence/NEW_RUN/evidence.json --output NEW_EVALUATION_DIRECTORY
```

The importer checks source and tooling identity and required test inventories.
Its digest check does not authenticate GitHub by itself. Review the resulting
diff and evidence before publication. The original evaluator returns 2 for
BLOCKED and 1 for FAILED. A local receipt cannot establish target or owner
acceptance. Supplemental historical verification has its own retained-byte and
freshness requirements. See [residual closure](RESIDUAL_GATE_EXHAUSTION.md) for the
existing process and preserve the sealed historical package.

## External execution handoff

For OD-07, obtain written approval for an isolated representative environment,
execution window, workload and independent evidence custody. The existing
runner intentionally refuses `run`. No operational load command is available
until an independently reviewed execution boundary is authorized. Prepare and
validate the inventory using the commands in [capacity preparation](GO_CAPACITY_PREPARATION.md).
For an already collected and independently authorized evidence package, verify
it using the documented target-capacity verifier and independently pinned
manifest and policy hashes in the [target runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md).
Record incomplete and failed attempts. Submit the results for an accountable
numerical decision and resource-policy comparison.

For OR-05 and OR-08, use the security handoff and independently validate
actual ingress, secret custody, clock and key rotation. For WP14, exercise
isolated migration, restore and rollback against approved recovery objectives
using the deployment runbook. Obtain separate authorization before any target
contact. For Paper, preserve original execution custody and resolve the
registry discrepancy through the accountable historical process. A local
matching blob supplies neither execution custody nor repository-path history.

Manual accessibility, physical-device review and owner visual acceptance require
actual reviewers. Paper and shared capabilities require separate authorization
and subsequent implementation and verification. Hosting, DNS, TLS, monitoring,
backup retention and release ownership require an approved target. Production
release requires explicit authorization after all mandatory gates pass.

## Verification boundaries

Hosted packaged CI supplies a source-bound disposable receipt. It does not
supply production measurements, manual evidence or approval. The new
readiness workflow reports current dispositions and runs local checks without
contacting a target. No scheduled job repeatedly probes external systems.
Historical manifests, fingerprints and evaluator rules remain unchanged.

## Verified campaign results

PR [#20](https://github.com/hruthik28/makerverse/pull/20) merged as
`ff53ec3ce4ef6d2a1b9101374cf1d9863dffaac8` after
[CI](https://github.com/hruthik28/makerverse/actions/runs/51052298174).
Its final head was `2593b9ebc4b100e6a60dce4b4dd134310eeb53f1`.

PR [#21](https://github.com/hruthik28/makerverse/pull/21) merged as
`71a122479d7b340bccc535ed05dd453f94c7ff28` after
[CI](https://github.com/hruthik28/makerverse/actions/runs/51052350250),
[readiness](https://github.com/hruthik28/makerverse/actions/runs/51052350557)
and [residual verification](https://github.com/hruthik28/makerverse/actions/runs/51052350178).
Its tested head was `a856251479613f90a942b8f6711589f293b16f79`.
The merged main source and CI tooling identities matched that tested head.

The [source-bound evidence](go-current-evidence/run-51052350250/manifest.json)
records the sanitized hosted receipt, independently checked artifact digests,
14 successful disposable focused checks, and seven retained-byte matches.
The hosted run verified 313 backend cases and 29 browser cases. Dependency
Review passed and the hosted dependency and image scans reported zero findings.
A prior packaged run failed console-based Maven inventory reconciliation.
The exact missing console line was unavailable in the sanitized log.
The corrected runner checks fresh Surefire XML reports against the Maven total.
An earlier build failure exposed only a generic build diagnostic, and its
precise external cause was not established.

The original evaluator returned BLOCKED with 20 PASS_LOCAL, 10
BLOCKED_EXTERNAL_EVIDENCE, 3 BLOCKED_OWNER_DECISION, 4 NOT_AUTHORIZED, 4
NOT_SATISFIED, 1 IMPLEMENTED_UNVERIFIED and 1 NOT_APPLICABLE. The separate
supplemental assessment returned 21 PASS_LOCAL and the same remaining
dispositions. The additional local result reflects the disposable rehydration
checks and retained-byte hashes. It establishes no historical execution
custody or target approval. The sealed legacy supplemental package remains
bound to its historical source and rejects the changed source.

Recheck the new supplemental assessment while evidence is within the
governing freshness window.

```sh
python -B ops/go-campaign/evaluate_current_supplemental.py --directory docs/go-current-evidence/run-51052350250 --output NEW_REPORT.json
```

The committed assessment files are dated snapshots. After expiry, collect a
new authorized hosted receipt and repeat the disposable focused validation.
Do not edit the sealed baseline. The hosted artifact and evidence metadata
contain no retained historical bundles.

## Authorized evidence validation

The commands below validate already collected evidence. Replace placeholders
with independently supplied values in the controlled operator environment.
They do not authorize collection or execute a workload.

```sh
python -B ops/release-dependencies/target_capacity.py plan
python -B ops/release-dependencies/target_capacity.py verify NEW_PRIVATE_DIRECTORY --sha256 INDEPENDENT_MANIFEST_SHA256 --policy TRUST_POLICY_JSON --policy-sha256 INDEPENDENT_POLICY_SHA256
python -B ops/readiness/evaluate_resource_limits.py --manifest TARGET_MANIFEST --limits APPROVED_LIMITS --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_TRUST_SHA256 --target-attestation TARGET_ATTESTATION --limit-attestation LIMIT_ATTESTATION
```

The target runner has no enabled execution command. A separate approved
execution boundary, representative environment, authenticated operator,
workload approval and independent evidence custody are prerequisites. Paper
requires separate permission. Preserve failed and incomplete attempts.

For security and recovery, use the existing validators after the authorized
operator has collected evidence.

```powershell
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory EVIDENCE_DIRECTORY -ExpectedEnvironmentId APPROVED_ENVIRONMENT_ID
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath RECOVERY_MANIFEST
```

Review the governing [target collection plan](V1_TARGET_EVIDENCE_COLLECTION_PLAN.md)
and [security handoff](closure/SECURITY_TARGET_HANDOFF.md) for the exact
attribution, freshness and evidence contract. Recovery objectives, retention,
DNS and TLS, ingress, secret custody, incident ownership and release approval
must be supplied by the accountable parties. Manual accessibility and visual
dispositions require the actual reviewers.
