# Post-QA external closure handoff

All 18 requests remain unapproved. Existing local preparation is listed for each request. Use the controlled authority process in [the intake dossier](V1_INTAKE_CLOSURE_DOSSIER.md). Target submissions require named environment, bounded authorization, source identity, timestamp, expiry, hashed redacted observations and cleanup. Owner and authorization records require scoped signatures and an independently obtained trust-policy pin.

## clock-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Authorized clock authority owner.

**Requirement** Approved lineage/epoch, restart, nonregression and unavailable authority fail-closed evidence.

**Required evidence** Record lineage, epoch, primary fencing, restart, nonregression and unavailable-authority observations. Production remains fenced.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Security dossier and local watermark tests. Preparation is documented. The required external action remains open.

**Handoff** [SECURITY_TARGET_HANDOFF.md](SECURITY_TARGET_HANDOFF.md). **Validation** `pwsh -File ops/security/Test-TargetSecurityEvidence.ps1 -ManifestPath <directory>/manifest.json`.

## cursor-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Deployment security owner.

**Requirement** Target key custody, rotation, revocation, retained decryption and clock evidence.

**Required evidence** Record key IDs and custodian roles, rotation, retained decrypt, revocation, nonce uniqueness and clock behavior. Never submit key bytes.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Local cursor lifecycle tests and security dossier. Preparation is documented. The required external action remains open.

**Handoff** [SECURITY_TARGET_HANDOFF.md](SECURITY_TARGET_HANDOFF.md). **Validation** `pwsh -File ops/closure/Test-SecurityHandoff.ps1 -Directory <directory> -ExpectedEnvironmentId <id>`.

## deployment-configuration

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Deployment owner.

**Requirement** Authorized target configuration, secret references, dependency health and proxy evidence.

**Required evidence** Supply redacted deployment configuration, secret references, artifact digest, health, proxy, clock and cleanup observations.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Redacted configuration validator and recovery dossier. Preparation is documented. The required external action remains open.

**Handoff** [BLOCKER_REGISTER.md](BLOCKER_REGISTER.md). **Validation** `pwsh -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path <redacted-config.json>`.

## migration-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Authorized environment operator.

**Requirement** Isolated migration ordering, compatibility, backup and application checks.

**Required evidence** Supply backup and migration reports with catalog hash, ordered migration identities, compatibility, irreversible review and cleanup.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Reviewed migration catalog and disposable upgrade tests. Preparation is documented. The required external action remains open.

**Handoff** [BLOCKER_REGISTER.md](BLOCKER_REGISTER.md). **Validation** `pwsh -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <manifest>`.

## od07-owner

**State** BLOCKED_OWNER_DECISION. **Responsible role** Owner.

**Requirement** Explicit OD-07 decision referencing target measurements and approved limits.

**Required evidence** Record approval, revision or rejection of each numerical limit after representative measurements. Bind the decision to the measurement manifest.

**Format and provenance** Signed scoped owner decision with authority identity, source and registry identities, evidence hashes and decision time.

**Local preparation** Resource dossier and local resource-summary.json. Preparation is documented. The required external action remains open.

**Handoff** [resource.md](resource.md). **Validation** `python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>`.

## paper-activation

**State** NOT_AUTHORIZED. **Responsible role** Owner.

**Requirement** Separate explicit scoped activation authorization after prerequisite gates.

**Required evidence** Obtain a separate explicit authorization for the exact runtime scope after readiness and applicable security gates.

**Format and provenance** Separate signed scoped authorization identifying the exact action, prerequisites, authority and evidence hashes.

**Local preparation** Paper owner review and private disposable tests. Preparation is documented. The required external action remains open.

**Handoff** [PAPER_OWNER_REVIEW.md](PAPER_OWNER_REVIEW.md). **Validation** `python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>`.

## paper-history

**State** NOT_SATISFIED. **Responsible role** Evidence custodian.

**Requirement** Authentic original bytes matching recorded SHA-256, or formally disposition limitation.

**Required evidence** Supply authentic original bytes matching 3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65 with custody history. A formal limitation decision alone does not satisfy the current hash validator.

**Format and provenance** Authentic original bytes with custody history and the exact recorded SHA-256, or an explicit owner disposition of the limitation.

**Local preparation** Historical Paper search and pinned hashes. Preparation is documented. The required external action remains open.

**Handoff** [BLOCKER_REGISTER.md](BLOCKER_REGISTER.md). **Validation** `python -B ops/verification/search-paper-provenance.py`.

## paper-owner

**State** BLOCKED_OWNER_DECISION. **Responsible role** Owner.

**Requirement** Criterion-by-criterion readiness decision with evidence references.

**Required evidence** Record the OD-PAPER-05 criterion-by-criterion disposition, including persistence, vectors, recovery, resources and security. Keep activation separate.

**Format and provenance** Signed scoped owner decision with authority identity, source and registry identities, evidence hashes and decision time.

**Local preparation** Paper owner review and private domain regression. Preparation is documented. The required external action remains open.

**Handoff** [PAPER_OWNER_REVIEW.md](PAPER_OWNER_REVIEW.md). **Validation** `python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>`.

## proxy-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Deployment security owner.

**Requirement** Reviewed trusted peers, sanitized headers, denied direct access and correlated request path.

**Required evidence** Record reviewed peer CIDRs, sanitized duplicate headers, direct-access denial and correlated ingress-to-application requests.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Local proxy resolver tests and security dossier. Preparation is documented. The required external action remains open.

**Handoff** [SECURITY_TARGET_HANDOFF.md](SECURITY_TARGET_HANDOFF.md). **Validation** `pwsh -File ops/closure/Test-SecurityHandoff.ps1 -Directory <directory> -ExpectedEnvironmentId <id>`.

## recovery-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Authorized environment operator.

**Requirement** Isolated restore, integrity, RPO/RTO, monitoring and cleanup evidence.

**Required evidence** Supply backup digest, isolated restore, schema and data integrity, ownership, privileges, measured RPO/RTO, monitoring and cleanup.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Disposable cross-cluster restore and recovery dossier. Preparation is documented. The required external action remains open.

**Handoff** [CROSS_CLUSTER_RECOVERY_PROCEDURE.md](CROSS_CLUSTER_RECOVERY_PROCEDURE.md). **Validation** `pwsh -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <manifest>`.

## release

**State** NOT_AUTHORIZED. **Responsible role** Owner.

**Requirement** All applicable gates passed and explicit release decision.

**Required evidence** Obtain separate scoped release authorization only after all applicable prerequisites pass.

**Format and provenance** Separate signed scoped authorization identifying the exact action, prerequisites, authority and evidence hashes.

**Local preparation** Acceptance evaluator and release criteria. Preparation is documented. The required external action remains open.

**Handoff** [RELEASE_CRITERIA.md](RELEASE_CRITERIA.md). **Validation** `python -B ops/readiness/evaluate.py --output <new-directory>`.

## resource-policy-comparison

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Owner and environment operator.

**Requirement** Authenticated target measurements and approved limits with comparison.

**Required evidence** Compare authenticated representative measurements with separately approved limits for the same environment. Record violations and resource accounting.

**Format and provenance** Authenticated target measurements and separately approved limits with a validated same-environment comparison.

**Local preparation** Local benchmark summaries and candidate-limit dossier. Preparation is documented. The required external action remains open.

**Handoff** [BLOCKER_REGISTER.md](BLOCKER_REGISTER.md). **Validation** `python -B ops/readiness/evaluate_resource_limits.py --help`.

## resource-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Authorized environment operator.

**Requirement** Representative target identity, workload, resource accounting and correctness evidence.

**Required evidence** Record environment, representative workload, correctness, latency, memory accounting, concurrency, admission and cleanup.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Local resource collector and repeated synthetic measurements. Preparation is documented. The required external action remains open.

**Handoff** [resource.md](resource.md). **Validation** `python -B ops/closure-resource/validate.py <directory>/manifest.json`.

## rollback-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Authorized environment operator.

**Requirement** Isolated restore or rollback, irreversible-operation review and recovery objectives.

**Required evidence** Supply isolated restore or rollback, irreversible-operation review, measured objectives, monitoring and cleanup.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Disposable failure-path tests and recovery dossier. Preparation is documented. The required external action remains open.

**Handoff** [BLOCKER_REGISTER.md](BLOCKER_REGISTER.md). **Validation** `pwsh -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <manifest>`.

## security-target

**State** BLOCKED_EXTERNAL_EVIDENCE. **Responsible role** Deployment security owner.

**Requirement** Redacted target security behavior, custody and internal findings disposition.

**Required evidence** Record target authentication, sessions, CSRF, ownership, rate limits, privileges, custody and findings disposition with redacted evidence.

**Format and provenance** Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.

**Local preparation** Local security verification and findings dossier. Preparation is documented. The required external action remains open.

**Handoff** [SECURITY_TARGET_HANDOFF.md](SECURITY_TARGET_HANDOFF.md). **Validation** `python -B ops/closure/validate-security-review.py <review.json> --environment <id>`.

## shared-assistance

**State** NOT_AUTHORIZED. **Responsible role** Owner.

**Requirement** Explicit scope and resource contracts, then implement and verify.

**Required evidence** Obtain named studio scope, resource limits and confirmation behavior, then implement and verify only the authorized slice.

**Format and provenance** Separate signed scoped authorization identifying the exact action, prerequisites, authority and evidence hashes.

**Local preparation** Scoped studio contracts and Paper/shared dossier. Preparation is documented. The required external action remains open.

**Handoff** [BLOCKER_REGISTER.md](BLOCKER_REGISTER.md). **Validation** `python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>`.

## shared-workflow

**State** NOT_AUTHORIZED. **Responsible role** Owner.

**Requirement** Scoped authorization followed by implementation and workflow tests.

**Required evidence** Obtain scoped revision selection, conflict recovery, retention and deletion policy, then implement and verify ownership and failure paths.

**Format and provenance** Separate signed scoped authorization identifying the exact action, prerequisites, authority and evidence hashes.

**Local preparation** Private revision protocol and Paper/shared dossier. Preparation is documented. The required external action remains open.

**Handoff** [BLOCKER_REGISTER.md](BLOCKER_REGISTER.md). **Validation** `python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>`.

## visual-owner

**State** BLOCKED_OWNER_DECISION. **Responsible role** Owner.

**Requirement** Build-bound visual review with explicit disposition and unresolved findings.

**Required evidence** Record build, state, viewport, finding and explicit owner disposition for each applicable state. Manual accessibility protocol remains unexecuted.

**Format and provenance** Signed scoped owner decision with authority identity, source and registry identities, evidence hashes and decision time.

**Local preparation** Visual review index, prior captures and new QA accessibility captures. Preparation is documented. The required external action remains open.

**Handoff** [visual-review.md](visual-review.md). **Validation** `python -B docs/closure/visual-verify.py`.

No owner identities, signatures, approvals or target results are supplied by this handoff.
