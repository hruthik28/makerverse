# V1 external criterion validation matrix

Use the [request register](v1-external-intake-register.json) for the exact gate, authority role and current disposition. The following rules supplement the governing evaluator. They do not grant authority or change acceptance criteria.

Every target submission uses the [target schema](../../ops/readiness/target-submission.schema.json) and [observation schema](../../ops/readiness/target-observation.schema.json). Bind the source identity, authorized environment, execution reference and UTC observation time. Each observation names its criterion, expected and observed behavior, result and hashed redacted evidence. Include cleanup. The signed attestation must bind the exact artifact list and independently trusted authority. Reject missing checks, duplicate IDs, mismatched bindings, expired authorization or changed bytes.

Owner and authorization requests use the signed attestation contract in the [acceptance model](../V1_ACCEPTANCE_MODEL.md). Include the source and registry identities, signer, authority reference, decision time and exact evidence hashes. Authorization requires the exact `authorizedAction`. Rejections and conditions remain in the controlled decision record. They do not establish an approved gate.

| Request | Required format and evidence | Validation rule |
| --- | --- | --- |
| clock-target | Target submission, security handoff manifest, lineage and restart observations | Require clock authority, fencing, restart, unavailable authority and cleanup checks. Match environment and authorization. |
| cursor-target | Target submission, security manifest, key lifecycle observations | Require custody, rotation, revocation, retained decryption, nonce uniqueness, clock authority and cleanup. |
| deployment-configuration | Target submission and redacted configuration JSON | Validate configuration, secret references, dependency health, proxy, clock, artifact integrity and cleanup. Match the environment. |
| migration-target | Target submission, backup and migration reports | Require ordering, compatibility, backup integrity, application compatibility, irreversible review and cleanup. Match the reviewed catalog and backup hash. |
| od07-owner | Signed owner attestation and approved limits JSON | Bind the approved limits and environment to the owner decision. Record units and applicable scope. Compare against authenticated target measurements. |
| paper-activation | Signed authorization attestation and scoped activation decision | Require the exact action and satisfied dependencies. Readiness approval alone cannot authorize activation. |
| paper-history | Original historical source bytes and restricted custody record | Compare SHA-256 with the registry's recorded seventh hash. A narrative disposition cannot satisfy the byte-match gate. |
| paper-owner | Signed owner attestation and criterion-level Paper decision | Bind the reviewed evidence and record each required readiness criterion. Unresolved conditions leave readiness open. |
| proxy-target | Target submission, security manifest and correlated ingress observations | Require trusted peers, header sanitization, direct-access denial, request path and cleanup. Match the authorized network identity. |
| recovery-target | Target submission and recovery manifest | Require backup integrity, restore, migration history, schema, data, ownership, privileges, RPO/RTO and cleanup. Validate distinct clusters and approved objectives. |
| release | Signed authorization attestation with exact release action | Require all applicable dependencies and a separate authorized release decision. A local pass grants no release authority. |
| resource-policy-comparison | Resource manifest, approved limits, signed target and owner attestations | Verify both attestation scopes and environment. Compare every measured value against the approved limit using the resource comparison validator. |
| resource-target | Target submission and resource manifest with retained outputs and measurements | Require CSV and PDF sequential and concurrent samples, correctness, fingerprints, memory and cleanup. Validate hashes and repeated runs. Record accounting limitations. |
| rollback-target | Target submission, recovery manifest and rollback report | Require restore, rollback readiness, irreversible review, RPO/RTO, monitoring and cleanup. Match backup and migration catalog hashes. |
| security-target | Target submission, security manifest and security review | Require authentication, reset, CSRF, ownership, rate limits, redaction, privileges, findings, key custody, rotation and cleanup. Required findings must be resolved. |
| shared-assistance | Signed scoped authorization and versioned contract | Require exact action, studio scope, resource contracts and explicit confirmation behavior. Authorization alone cannot pass implementation tests. |
| shared-workflow | Signed scoped authorization and workflow contract | Require exact action, revision and concurrency rules, receipt recovery and permanent deletion policy. Verify implementation separately. |
| visual-owner | Signed owner attestation and build-bound item review | Match image hashes, source, viewport and criterion. Record each required item disposition and unresolved finding. Missing states remain open. |

Use the [target validator](../../ops/readiness/target_submission.py) for exact target check inventories and attachment bindings. Use the [resource comparison validator](../../ops/readiness/evaluate_resource_limits.py) with authenticated records. The evaluator verifies authority and dependencies. Human review must establish that the reported observations and decisions are genuine.
