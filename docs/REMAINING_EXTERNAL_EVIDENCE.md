# Remaining external evidence

The [gate matrix](FINAL_GATE_MATRIX.json) is the complete gate inventory.
Its `requiredTargetChecks` values come from the target validator. All target
work requires separate authorization for a named isolated environment,
operator, time window and controlled evidence storage. None was exercised
in this campaign.

## Shared intake

Use the [collection procedure](closure/V1_TARGET_COLLECTION_PROCEDURES.md)
and [target submission schema](../ops/readiness/target-submission.schema.json).
Record environment and source identity, authorization reference, observation
times, each required check, hashed redacted attachments and verified cleanup.
Retain failed or incomplete observations separately. Obtain the signed
attestation and independently pinned trust policy through the authorized
channel. Never include secrets, keys, raw sessions or personal data.

After actual authorized collection, inspect each submission with

    python -B ops/external-acceptance/target_intake.py inspect --evidence EVIDENCE_JSON --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_PIN --gate GATE_ID --environment ENV_ID --authorization-reference AUTH_REF

The placeholders must come from the actual authority and controlled evidence
package. The original evaluator must also accept the signed records. Structural
validation alone grants no permission.

## Collection queue

| Gate | Accountable party and evidence | Procedure |
| --- | --- | --- |
| resource-target | Authorized environment operator records representative CSV/PDF sequential and concurrent workloads, correctness, fingerprints, memory and cleanup, including configuration and independent telemetry. | [OD-07 runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md) |
| resource-policy-comparison | Resource policy owner compares authenticated measurements against approved numerical values for the same environment. | [OD-07 decision](V1_OD07_DECISION_RECORD.md) |
| cursor-target | Security owner verifies key custody, rotation, revocation, retained decryption, nonce uniqueness and clock authority. | [Security handoff](closure/SECURITY_TARGET_HANDOFF.md) |
| clock-target | Clock authority owner records lineage, epoch fencing, restart and unavailable-authority behavior. | [Security handoff](closure/SECURITY_TARGET_HANDOFF.md) |
| proxy-target | Ingress security owner verifies peer allowlist, header replacement, direct-path denial and correlated request path. | [Security checklist](GO_SECURITY_TARGET_CHECKLIST.md) |
| security-target | Independent security reviewer verifies session, reset, CSRF, ownership, rate limits, privileges, redaction, key lifecycle and findings. | [Security checklist](GO_SECURITY_TARGET_CHECKLIST.md) |
| deployment-configuration | Deployment owner supplies immutable artifact, redacted effective configuration, secret references, dependency health, TLS, proxy and clock evidence. | [Deployment runbook](GO_DEPLOYMENT_RUNBOOK.md) |
| migration-target | Database owner records backup integrity, migration ordering, compatibility and irreversible-operation review on an isolated destination. | [Recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) |
| recovery-target | Recovery operator records separate-cluster restore, schema, data, ownership, privileges, measured RPO/RTO and cleanup. | [Recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) |
| rollback-target | Incident owner verifies compatible previous artifact, isolated restore or rollback, monitoring, objectives and cleanup. | [Deployment runbook](GO_DEPLOYMENT_RUNBOOK.md) |

For resource evidence validate retained manifests with
`python -B ops/closure-resource/validate.py RESOURCE_MANIFEST`. Compare only
after the owner decision using

    python -B ops/readiness/evaluate_resource_limits.py --manifest RESOURCE_MANIFEST --limits APPROVED_LIMITS --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_PIN --target-attestation TARGET_ID --limit-attestation OWNER_ID

The target execution runner remains disabled. Local benchmarks cannot
establish an approved capacity ceiling. Never restore over a live database.

## Historical and manual evidence

The evidence custodian must supply an authentic Paper snapshot matching
the seventh historical hash and its execution custody. Run
`python -B ops/verification/search-paper-provenance.py` for the bounded
local search. Seven retained-byte matches do not resolve custody or the
registry discrepancy. Preserve original records and document any unresolved
gap for the owner.

An independent accessibility reviewer must record actual keyboard,
screen-reader and physical-device sessions for the reviewed build.
Use the [manual protocol](GO_ACCESSIBILITY_PROTOCOL.md) and the existing
manual template. Record browser and assistive technology versions, device,
steps, observations, issues and review identity. Automated axe checks
cannot supply these observations. The visual owner separately reviews
the exact build, capture hashes and findings using the
[visual procedure](GO_VISUAL_PROTOTYPE.md).

Hosting selection requires an approved region, budget, data residency,
availability, recovery objectives, ingress and secret custody, monitoring
and operational ownership. The [provider comparison](GO_HOSTING_OPTIONS.md)
is a planning model. No provider or infrastructure was selected or created.
Record provider-specific quotes and validate controls before any separate
provisioning authorization.
