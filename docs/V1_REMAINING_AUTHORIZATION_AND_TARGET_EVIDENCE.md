# Remaining V1 authorization and target evidence

All target work requires an explicitly authorized isolated environment, named operator, bounded window, synthetic data, identified artifact and configuration, and a cleanup plan. Follow the [collection procedures](closure/V1_TARGET_COLLECTION_PROCEDURES.md) and [intake checklist](closure/V1_TARGET_INTAKE_CHECKLIST.md). Preserve failed observations. Submit redacted, signed evidence through the existing intake and authority evaluator. No target access was authorized for this campaign.

## Target evidence

| Gate | Required action |
| --- | --- |
| resource-target | Measure representative workload, latency, errors, memory and concurrency against the selected deployment and record resource quotas and artifact identity. |
| resource-policy-comparison | Compare authenticated measurements with approved OD-07 numbers, including all supported workflows and failure limits. |
| proxy-target | Observe actual ingress peers, forwarded-header replacement, direct-access denial and correlated request paths. |
| cursor-target | Record managed key references, activation, rotation, revocation and clock observations without disclosing key material. |
| clock-target | Record trusted lineage, authority epoch, fencing and restart observations. |
| security-target | Verify target custody, CSRF, outbox and cursor behavior and record internal findings disposition. |
| deployment-configuration | Verify intended artifact, redacted secret references, dependency health, mail and ingress configuration. |
| migration-target | Authorize an isolated migration exercise with ordering, backup integrity, schema and application compatibility checks. |
| recovery-target | Restore to a separate isolated destination and record integrity, monitoring, cleanup and measured RPO/RTO. |
| rollback-target | Exercise isolated recovery, document irreversible operations and measure recovery objectives. |
| paper-owner | Verify private Paper criteria and authenticated resource comparison, cursor and security evidence before recording OD-PAPER-05 readiness. |

The historical Paper snapshot requires authentic original bytes matching the recorded hash. Ask the evidence custodian for the retained snapshot and provenance. If unavailable, record the gap without reconstructing historical evidence.

## Separate authorizations

The following statements are drafts for the authorized owner to complete. None is approved by this report.

- **Paper activation** — After OD-PAPER-05 readiness and required cursor and security evidence, authorize Paper runtime activation for [bounded scope, artifact, environment, conditions and rollback]. Until then, editor entry points and user-facing exports remain fenced.
- **Shared assistance** — Authorize versioned template browsing and bounded suggestions for [named studios], with [dimensions, profiles, limits, confirmation and unsupported-input behavior]. Implement and verify only after approval.
- **Shared workflow** — Authorize revision recovery and permanent deletion for [named studios] under [ownership, version, retention, confirmation, irreversible deletion and recovery policy]. Implement and verify only after approval.
- **Release** — After all applicable gates pass, authorize release of [artifact digest] to [environment] under [window, rollback and operational conditions]. This campaign grants no release authority.

OD-07 numerical approval is recorded separately in the [decision record](V1_FINAL_CLOSURE_DECISION_RECORD.md). OR-06 remains outside V1 under OD-15. Existing Book and Brick local approvals do not extend to cross-studio behavior.
