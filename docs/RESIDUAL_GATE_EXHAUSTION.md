# Residual gate exhaustion

## Decision

Production remains **NO_GO**. OD-07 remains **BLOCKED**, WP12 **NOT ACCEPTED** and
target execution **DISABLED**. No deployment, target contact, provisioning,
credential configuration, Paper activation or shared capability activation occurred.

The reviewed baseline is `5f173fea349191b7ccc5d7578d93fc3bb5756d1e`.
[PR #18](https://github.com/hruthik28/makerverse/pull/18) was merged and
[main CI](https://github.com/hruthik28/makerverse/actions/runs/50993858975) passed
all five jobs. The [source-bound receipt](current-source-closure/ci-regression.json)
was produced by [CI](https://github.com/hruthik28/makerverse/actions/runs/50989484468)
at `53268e80ce0d8ed81b9e39c29efdd773ff611b1e`. Its source identity matches the
baseline and the current working source. The receipt was within the existing
24-hour limit at evaluation time. Live evaluation must enforce that limit again.

## Historical recovery

The [audit](residual-closure/historical-audit.json) verifies the seven retained
targets against the immutable [recovery matrix](evidence/historical-recovery-fd6a804/recovery-matrix.json).
The five run bundles contain respectively 78/40, 87/46, 87/46, 87/46 and 81/43
run/source entries. The QA bundle contains 99 verified files. The Linux resource
log matches its recorded SHA-256. These are retained local bytes, with the
historical execution custody still unestablished.

All available Git objects, reachable refs and historical reference mentions were
searched. The [GitHub audit](residual-closure/github-audit.json) checked retained
Actions archives and release assets. The search cannot establish the absence of
unavailable external archives or expired artifacts. The seven targets remain
absent from a clean checkout. Raw bundles and historical source snapshots were
not added to the repository. A Git byte match alone cannot establish execution.

## Local integrity and release evidence

The original focused inventory failed its provenance check on seven absent link
targets. Windows checkout line endings also changed two protected vector hashes.
The `.gitattributes` correction preserves their sealed LF bytes. A disposable
checkout was rehydrated with the retained originals only after their pinned
hashes were verified. All 14 unchanged checks then passed without skips, and
the disposable checkout was removed. The [focused receipt](residual-closure/focused-rehydrated.json)
records the commands, source identity, timing and output hashes. This result
requires access to the retained originals and cannot be reproduced from a clean
checkout alone. The original clean-checkout verifier still reports seven links.

The [supplemental evaluation](residual-closure/readiness.json) validates the CI
receipt, the complete focused inventory, freshness and the historical audit
binding. It records `evidence-and-release` as `PASS_LOCAL` for this rehydrated
local integrity scope. The original evaluator and evidence index remain unchanged
and still report `IMPLEMENTED_UNVERIFIED` for that gate. The supplemental result
does not satisfy repository availability or original execution custody. Release
remains `NOT_AUTHORIZED`. The result has 21 `PASS_LOCAL`, 10
`BLOCKED_EXTERNAL_EVIDENCE`, 3 `BLOCKED_OWNER_DECISION`, 4 `NOT_AUTHORIZED`, 4
`NOT_SATISFIED` and 1 `NOT_APPLICABLE`.

Run the checks from the repository root with the retained workspace supplied only
to the local operator. Outputs must be new files in an appropriate local location.

```text
python -B ops/residual-verification/evaluate_residual.py --output <new-report.json>
python -B -m unittest discover -s ops/residual-verification -p "test_*.py"
python -B ops/readiness/build_current_report.py
python -B ops/residual-verification/verify_residual_manifest.py
```

The [residual manifest](residual-closure/manifest.json) binds the new local
evidence files. It does not replace any historical seal.

The optional `--retained-root` argument rechecks the original local bytes. The
focused runner `run_rehydrated_focused.py` requires `--retained-root`, `--audit`
and `--output`. Reissue the sanctioned CI receipt after the freshness window
expires. A new local run cannot prove a historical execution.

## Owner and authorization boundaries

| Gate | Remaining requirement |
| --- | --- |
| `visual-owner` | Accountable owner disposition of the reviewed implemented build. The seven MVR-VIS-01 captures and MVR-VIS-02 design approval do not supply it. |
| `od07-owner` | Representative authenticated target measurements followed by the owner's numerical decision. Candidate limits remain proposals. |
| `paper-owner` | OD-PAPER-05 requires the governing resource and security evidence and an attributable readiness decision. Separate activation remains unauthorized. |
| `paper-activation`, `shared-assistance`, `shared-workflow`, `release` | Each requires its own explicit scoped authorization. Non-production engineering authority does not grant any of these. |
| `paper-history` | The sealed Paper manifest and the 62-character registry value disagree. The matching source exists in one local Git tree reference, with no containing commit found. The [snapshot audit](residual-closure/paper-object-association.json) establishes byte identity only. Original execution custody and a reviewed registry correction remain absent. |
| `paper-runtime`, `shared-assistance-implementation`, `shared-workflow-implementation` | Separately gated implementation remains unapproved. Private domain and disposable tests do not authorize runtime exposure. |

See [owner decisions](OWNER_DECISIONS.md), [requirements](../ops/readiness/requirements.json)
and the [target security handoff](closure/SECURITY_TARGET_HANDOFF.md). The
registry and historical evidence were preserved.

## Security and deployment evidence

The source-bound backend receipt includes cursor claims, cipher, nonce and key
rotation tests, database clock watermark tests, owner-scoped listing, CSRF and
same-origin tests, client-address resolution, production configuration validation,
authentication/session and Mailpit outbox integration. Focused PowerShell checks
cover redacted security configuration, target evidence, recovery and WP14
blockers. These tests establish local behavior. Actual target key custody,
rotation/revocation, trusted clock lineage, fencing, ingress and forwarded-header
sanitization, TLS, SMTP authentication and operational audit custody remain open.

The [hosted verification record](current-source-closure/verification.json) binds
the packaged image scan and SBOM evidence. OSV checked 199 coordinates and the
image scanner reported no findings in the recorded CI run. Disposable CI checked
Flyway migrations and privileges, PostgreSQL backup/restore, cross-cluster
recovery, packaged readiness and browser smoke. The receipt records cleanup. The
local Docker engine was unavailable, so these operations were verified through
the existing hosted receipt. No candidate was published. Target image custody,
deployment configuration, alerts, backup retention, RPO/RTO and rollback remain
unverified. Follow the [operations runbook](PRODUCTION_RUNBOOK.md) and
[rollback plan](ROLLBACK_PLAN.md) after authorization.

## Accessibility and hosting

Seven local Playwright prototype visual/accessibility tests passed with no skips
or retries, including keyboard dialog dismissal/focus restoration, narrow
reflow and axe checks. The [local receipt](residual-closure/local-browser.json)
records the result. Hosted CI also ran authenticated Book and Brick journeys in
the disposable environment. Its 29 browser cases passed. Manual screen-reader,
physical-device and owner visual acceptance remain outstanding. Automated
viewport and touch emulation cannot supply those observations.

The repository proposes Render, with Railway and AWS alternatives in the
[deployment plan](DEPLOYMENT.md). No provider, region, domain, budget, retention,
recovery objectives or on-call owner has been approved. GitHub exposed no
configured environments or release authorization variables in the inspected
metadata. This does not prove a provisioned or authorized target exists. The
protected workflow requires explicit production authorization and a protected
environment. It was not dispatched.

## OD-07 preparation

The [target checklist](residual-closure/OD07_TARGET_CHECKLIST.md) preserves the
existing workload and decision boundaries. All 44 offline OD-07 tests passed
in a native Ubuntu disposable checkout, including POSIX filesystem protections,
authorization replay, expiry, scope mismatch, revocation, fencing and synthetic
failure cases. [The receipt](residual-closure/posix-od07.json) records the result.
These models do not prove actual target isolation, telemetry authenticity or
operational fencing. No load was run against a target.
