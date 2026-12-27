# Release ledger at cdef0e1

This snapshot evaluates main `cdef0e1c8388deac0e3a6df366be63755f65c81a` for the Book and Brick release. It records the original 43 gates and 60 dependency edges. The release decision is **NO_GO**. It is an informational snapshot, and cannot authorize deployment.

- [Gate evaluation](evaluation.json) contains each gate, checks and dependencies.
- [Dependency graph](dependencies.dot) contains the same dependency edges in Graphviz format.
- [Hosted binding](hosted-binding.json) identifies the authenticated CI and dependency-review runs and artifact hashes used to renew local evidence.

The evaluator was run on a clean checkout with authenticated current-main evidence renewal. Local evidence paths in the evaluation refer to the ignored working evidence directory and are not portable release attestations. Re-run the protected verification workflow for the exact candidate before any release.

The result was 20 PASS_LOCAL, 10 BLOCKED_EXTERNAL_EVIDENCE, 3 BLOCKED_OWNER_DECISION, 4 NOT_AUTHORIZED, 4 NOT_SATISFIED, 1 IMPLEMENTED_UNVERIFIED and 1 NOT_APPLICABLE. No target gate was promoted from local evidence. Paper and shared workflows retain their governing dispositions.

All six push workflows passed at the source above. The designated Render service still ran source `95f65f0bbefb419099b7d079649c5c4e2198ad48` as a Git-backed Docker service. Its deployment did not expose an immutable registry digest. Live health recovered after a transient gateway error. These observations apply to the existing deployment only.

The protected publication and production environments were absent at inspection. Independent release and migration trust policies and fresh signed target records were not available. Repository administration does not establish those authorities. The [authorization requirements](../../RELEASE_AUTHORIZATION_VERIFICATION.md) remain in force.

The existing application snapshot and local recovery rehearsal provide local recovery evidence. Provider-managed backup retention, full database export, actual runtime database identity and TLS, target migrations, security, delivery, capacity and visual disposition remain unproven. See [rollback recovery](../../ROLLBACK_RECOVERY_CAMPAIGN.md) for evidence boundaries.

Fresh [clean](forward-recovery-clean.json) and [populated](forward-recovery-populated.json) isolated SCRAM rehearsals passed locally. They used the exact cdef0e1 candidate and the recorded read-only forward-recovery source. Nineteen Flyway checksums, foreign keys, candidate writes, restart, authenticated reads and exports, denied recovery writes and cleanup were checked. The protected application snapshot contained no pre-existing projects, so the populated run verified candidate-created Book and Brick revisions. These unsigned results do not establish a full provider backup, a registry digest, historical-artifact rollback or target acceptance.

Graph arrows point from each prerequisite to its dependent gate. All 60 edges were checked against the evaluation JSON.
