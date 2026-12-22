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
