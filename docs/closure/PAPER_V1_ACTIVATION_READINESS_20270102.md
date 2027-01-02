# Paper V1 activation readiness

**Decision — BLOCKED.** Paper stays in V1. OD-PAPER-05 is not satisfied,
protected runtime is disabled, and production remains NO_GO. This review grants
no authority and performs no hosted operations.

## Prerequisites

| Gate | Evidence and next action |
| --- | --- |
| Six local Paper gates | Geometry, markings, fit, canonical identity, persistence/security and exports have historical source-bound local evidence. The focused rerun passed 64 tests; 33 PostgreSQL tests were skipped. Run the sanctioned disposable PostgreSQL suite to refresh those skipped checks. |
| paper-history | Retained bytes match the pinned SHA-256 3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65 and Git blob 7909a59be06d8545f607603c247215f5ea52f406. Original execution association and registry reconciliation remain unverified. The evidence custodian must provide signed original execution custody and original evidence, or the product owner must approve a formal exception with rationale, risk and compensating controls. |
| cursor-target / security-target | Deployment security owner authorizes a bounded target review; key custodian and independent security verifier provide candidate-bound custody, revocation, authentication, CSRF and ownership evidence. |
| proxy-target | Deployment security owner supplies actual trusted peer, header sanitization, direct-access denial and request-path observations. |
| clock-target | Database custodian authorizes guarded initialization after separate clock authority lineage/epoch approval, verified recovery, TLS and session affinity. Clock authority provides fencing, restart and unavailable-authority observations. |
| recovery-target | Database custodian and environment operator provide protected backup, isolated restore, integrity, ownership, privilege and RPO/RTO evidence under an approved window. |
| resource-target / resource-policy-comparison / od07-owner | Authorized environment operator measures the actual candidate under bounded sequential and concurrent workloads, cancellation, saturation and recovery. Compare all ten approved OD-07 limits. Local measurements cannot satisfy target capacity. |
| paper-owner / OD-PAPER-05 | Product owner reviews the complete criterion matrix and supplies a signed, evidence-bound disposition. Missing prerequisites keep the gate blocked. |
| deployment-configuration / migration-target / rollback-target | Deployment owner, database custodian and environment operator supply candidate identity, configuration, migration compatibility, rollback and recovery evidence. |
| paper-activation | Deployment owner supplies a separate signed authorization for the exact environment, commit, image, routes, window, limits and rollback. Prerequisite evidence must pass first. No route is enabled by intake. |

## Local changes and verification

The owner gate now requires the target security, clock, recovery and resource
prerequisites documented in the Paper review. Structured owner dispositions
and separate activation scopes are validated by `ops/readiness/paper_decisions.py`.
The activation scope is restricted to explicit Paper routes and binds the
approved limits, rollback and owner disposition receipts. The registry and
blocker inventory now distinguish recovered bytes from execution custody.

The historical audit is read-only and preserves the original manifests.
Original custody and formal exception intake use the existing signed provenance
validator. An exception requires an independently pinned product-owner role.
The [owner review](PAPER_OWNER_REVIEW.md) describes the decision format.

The local browser test exercised Paper previews and SVG download, fold
sequence and 3D view using Chromium. Its session was mocked and no protected
Paper route or hosted persistence was tested. The displayed preview was
inspected. The screenshot and test results are in the
[verification evidence](../evidence/paper-activation-20270102/manifest.json).

Run locally

```text
python -B ops/readiness/audit_paper_history.py
python -B -m unittest discover -s ops/readiness -p "test_*.py"
python -B ops/readiness/authority_contracts.py
```

Use the [controlled intake](FINAL_AUTHORITY_INTAKE_CHECKLIST.md) for genuine
signed records. A successful local validation does not authorize execution.
