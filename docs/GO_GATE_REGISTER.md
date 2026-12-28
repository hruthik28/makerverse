# Governing gate register

Generated from the original registry and blocker definitions. The dispositions below
are the sealed historical assessment, bound to `source-set-sha256:1f623b7c9713da3f69c877bb7b51388a80caf8de7529e21213eb1b205993f986`.
They do not establish acceptance for a changed source tree. Run
`python -B ops/go-campaign/readiness.py --output NEW_FILE` for a live original-evaluator
assessment. It grants no approval. The supplemental evaluator has separate requirements.

## paper-four-families-dimensions-and-topology

- Requirement: Paper four families, dimensions and topology
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: paper/PaperSolidGenerator, PaperNetGenerator
- Criterion: Deterministic valid geometry and rejected invalid nets. PASS LOCAL private
- Evidence: Run complete regression for Paper four families, dimensions and topology.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Paper four families, dimensions and topology.
- Verification: Run source-bound regression and original evaluator
- Tests: PaperSolidGeneratorTest, PaperNetGeneratorTest

## paper-cuts-folds-labels-and-instructions

- Requirement: Paper cuts, folds, labels and instructions
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: paper/PaperNetMarkings, PaperAssemblyInstructions
- Criterion: Exact mapping to net. PASS LOCAL private
- Evidence: Run complete regression for Paper cuts, folds, labels and instructions.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Paper cuts, folds, labels and instructions.
- Verification: Run source-bound regression and original evaluator
- Tests: PaperNetMarkingsTest, PaperAssemblyInstructionsTest

## paper-sheet-fit-and-estimates

- Requirement: Paper sheet fit and estimates
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: paper/PaperSheetLayout, PaperNetMeasurements, PaperDesignDerivation
- Criterion: Distinguish invalid from valid nonfit. PASS LOCAL private
- Evidence: Run complete regression for Paper sheet fit and estimates.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Paper sheet fit and estimates.
- Verification: Run source-bound regression and original evaluator
- Tests: PaperSheetLayoutTest, PaperNetMeasurementsTest, PaperDesignDerivationTest

## paper-pdf-and-svg-zip

- Requirement: Paper PDF and SVG ZIP
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: paper/PaperPdfExport, PaperSvgZipExport
- Criterion: Deterministic single-sheet output. PASS LOCAL private; runtime export NOT AUTHORIZED
- Evidence: Run complete regression for Paper PDF and SVG ZIP.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Paper PDF and SVG ZIP.
- Verification: Run source-bound regression and original evaluator
- Tests: PaperPdfExportTest, PaperSvgZipExportTest

## paper-save-and-canonical-identity

- Requirement: Paper save and canonical identity
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: paper/PaperSaveContract, platform/projects/PaperCanonicalizer
- Criterion: Protected canonical vectors and exact input contract. PASS LOCAL
- Evidence: Run complete regression for Paper save and canonical identity.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Paper save and canonical identity.
- Verification: Run source-bound regression and original evaluator
- Tests: PaperSaveContractTest, PaperCanonicalizerTest, PaperRawInputFingerprintTest

## paper-persistence-and-security

- Requirement: Paper persistence and security
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/projects/PaperProjectPersistence, PaperProjectController
- Criterion: Atomic private writes and disposable HTTP. OD-PAPER-05 NOT SATISFIED; general activation gated
- Evidence: Run complete regression for Paper persistence and security.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Paper persistence and security.
- Verification: Run source-bound regression and original evaluator
- Tests: PaperProjectPersistencePostgresIntegrationTest, PaperProjectHttpPostgresIntegrationTest, PaperProjectControllerFeatureFlagTest

## book-sizes-page-counts-and-signatures

- Requirement: Book sizes, page counts and signatures
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: book/BookConfiguration, BookImpositionPlanner
- Criterion: A5/A6/custom and explicit blank slots. PASS LOCAL
- Evidence: Run complete regression for Book sizes, page counts and signatures.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Book sizes, page counts and signatures.
- Verification: Run source-bound regression and original evaluator
- Tests: BookConfigurationTest, BookImpositionPlannerTest

## book-binding-cover-and-fit

- Requirement: Book binding, cover and fit
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: book/BookSheetFitAssessor and binding planners
- Criterion: Separate saddle and pamphlet rules. PASS LOCAL
- Evidence: Run complete regression for Book binding, cover and fit.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Book binding, cover and fit.
- Verification: Run source-bound regression and original evaluator
- Tests: BookBindingReferenceTest, BookSheetFitAssessorTest

## book-saved-revision-and-exports

- Requirement: Book saved revision and exports
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/book/BookCalculationController, book/BookPrintExporter
- Criterion: Save/reopen and current-head PDF/SVG ZIP. PASS LOCAL
- Evidence: Run complete regression for Book saved revision and exports.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Book saved revision and exports.
- Verification: Run source-bound regression and original evaluator
- Tests: BookPrintExporterTest, BookExportWorkloadTest, BookSavedWorkflowPostgresHttpIntegrationTest, book-calculation.spec.ts

## brick-catalogue-placements-and-connection-rules

- Requirement: Brick catalogue, placements and connection rules
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: brick/BrickDesignAnalyzer, BrickCatalogueRelease
- Criterion: Synthetic catalogue and deterministic validation. PASS LOCAL
- Evidence: Run complete regression for Brick catalogue, placements and connection rules.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Brick catalogue, placements and connection rules.
- Verification: Run source-bound regression and original evaluator
- Tests: BrickDesignAnalyzerTest, BrickCalculationProjectionTest

## brick-inventory-instructions-and-preview

- Requirement: Brick inventory, instructions and preview
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: brick/BrickDesignAnalyzer, frontend/src
- Criterion: Consistent quantities, stages and digital preview. PASS LOCAL
- Evidence: Run complete regression for Brick inventory, instructions and preview.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Brick inventory, instructions and preview.
- Verification: Run source-bound regression and original evaluator
- Tests: BrickDesignAnalyzerTest, BrickCalculationProjectionTest, brick-calculation.spec.ts

## brick-saved-identity-history-and-exports

- Requirement: Brick saved identity, history and exports
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/brick/BrickRevisionExportService
- Criterion: Current-head PDF/CSV, historical read-only. PASS LOCAL
- Evidence: Run complete regression for Brick saved identity, history and exports.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Brick saved identity, history and exports.
- Verification: Run source-bound regression and original evaluator
- Tests: BrickRevisionExportServiceTest, BrickCalculationPostgresHttpIntegrationTest, BrickRevisionHistoryFeatureFlagTest, brick-calculation.spec.ts

## registration-verification-and-reset

- Requirement: Registration, verification and reset
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/security, identity
- Criterion: Secure lifecycle and owner session. PASS LOCAL
- Evidence: Run complete regression for Registration, verification and reset.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Registration, verification and reset.
- Verification: Run source-bound regression and original evaluator
- Tests: AuthSessionPostgresHttpIntegrationTest, EmailOutboxMailpitPostgresIntegrationTest, IdentityRetentionPostgresIntegrationTest, auth-flow.spec.ts

## password-csrf-and-authorization

- Requirement: Password, CSRF and authorization
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: identity/PasswordPolicy, platform/security
- Criterion: Enforced boundaries. PASS LOCAL
- Evidence: Run complete regression for Password, CSRF and authorization.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Password, CSRF and authorization.
- Verification: Run source-bound regression and original evaluator
- Tests: Argon2PasswordHasherTest, PasswordPolicyTest, CsrfHttpFlowTest, SecurityBoundaryTest, SameOriginPolicyTest

## cursor-and-key-lifecycle

- Requirement: Cursor and key lifecycle
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/security/CursorTokenCipher, ConfiguredCursorKeyProvider
- Criterion: PASS LOCAL; OR-05 target custody and clock BLOCKED
- Evidence: Run complete regression for Cursor and key lifecycle.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Cursor and key lifecycle.
- Verification: Run source-bound regression and original evaluator
- Tests: CursorTokenCipherTest, CursorClaimsCodecTest, ConfiguredCursorKeyProviderTest, CursorNoncePostgresIntegrationTest, CursorProjectListingPostgresIntegrationTest

## proxy-trust-and-secret-redaction

- Requirement: Proxy trust and secret redaction
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/security/ClientAddressResolver, delivery encryption
- Criterion: PASS LOCAL; OR-08 deployed path and custody BLOCKED
- Evidence: Run complete regression for Proxy trust and secret redaction.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Proxy trust and secret redaction.
- Verification: Run source-bound regression and original evaluator
- Tests: ClientAddressResolverTest, DeliverySecretCipherTest, EncryptionKeyRotationPostgresIntegrationTest

## project-revisions-and-recovery

- Requirement: Project revisions and recovery
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/projects/PaperProjectPersistence, shared persistence
- Criterion: Private mutation contract PASS LOCAL. Shared browser recovery/deletion NOT AUTHORIZED
- Evidence: Run complete regression for Project revisions and recovery.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Project revisions and recovery.
- Verification: Run source-bound regression and original evaluator
- Tests: PaperProjectPersistencePostgresIntegrationTest, ProjectReceiptRetentionJobTest, DatabaseClockWatermarkPostgresIntegrationTest

## schema-and-recovery

- Requirement: Schema and recovery
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: backend/src/main/resources/db/migration, ops recovery scripts
- Criterion: Disposable PASS; target recovery objectives BLOCKED
- Evidence: Run complete regression for Schema and recovery.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Schema and recovery.
- Verification: Run source-bound regression and original evaluator
- Tests: CoreSchemaPostgresIntegrationTest, PostgresMigrationUpgradeIntegrationTest

## responsive-and-accessible-workflows

- Requirement: Responsive and accessible workflows
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: frontend/src, frontend/tests
- Criterion: Automated scoped PASS LOCAL; WP11 owner disposition BLOCKED
- Evidence: Run complete regression for Responsive and accessible workflows.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Responsive and accessible workflows.
- Verification: Run source-bound regression and original evaluator
- Tests: accessibility.spec.ts, prototype.spec.ts, book-calculation.spec.ts, brick-calculation.spec.ts, visual-matrix.spec.ts

## limits-and-load

- Requirement: Limits and load
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: PASS_LOCAL
- Kind: local
- Implementation: platform/brick/BrickRevisionExportService, ops/measure-brick-export-memory.sh
- Criterion: Local reproducibility PASS; OD-07 target capacity and limits BLOCKED
- Evidence: Run complete regression for Limits and load.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Limits and load.
- Verification: Run source-bound regression and original evaluator
- Tests: BrickExportAllocationEvidenceTest, RequestPayloadCandidateTest, BookExportWorkloadTest

## evidence-and-release

- Requirement: Evidence and release
- Source: docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md
- Historical disposition: IMPLEMENTED_UNVERIFIED
- Kind: local
- Implementation: ops/verification, docs/evidence
- Criterion: Local integrity PASS; release NOT AUTHORIZED
- Evidence: Run complete regression for Evidence and release.
- Authority: See governing requirement
- Dependencies: None recorded
- Closure test: Run complete regression for Evidence and release.
- Verification: Run source-bound regression and original evaluator
- Tests: See closure test

## visual-owner

- Requirement: Record an AI visual disposition against the reviewed build under owner governance version 2.
- Source: ops/readiness/requirements.json#visual-owner
- Historical disposition: BLOCKED_OWNER_DECISION
- Kind: owner
- Implementation: Run automated visual checks and review indexed states.
- Criterion: Provide build-bound capture review and a scoped AI execution attestation.
- Evidence: Build-bound visual review with explicit disposition and unresolved findings.
- Authority: Owner delegation under MAKERVERSE-AI-GOVERNANCE-2
- Dependencies: responsive-and-accessible-workflows
- Closure test: Provide build-bound capture review and a scoped AI execution attestation.
- Verification: python -B docs/closure/visual-verify.py
- Tests: See closure test

## resource-target

- Requirement: Measure realistic workflows at 25 concurrent active users on the authorized acceptance target.
- Source: ops/readiness/requirements.json#resource-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Run isolated benchmark and validate submitted measurements.
- Criterion: Provide source-bound load, latency, resource, database, recovery and isolation measurements at 25 active users.
- Evidence: Measured 25-active-user realistic workflow profile and target resource evidence.
- Authority: Authorized environment operator
- Dependencies: limits-and-load
- Closure test: Provide source-bound load, latency, resource, database, recovery and isolation measurements at 25 active users.
- Verification: python -B ops/closure-resource/validate.py <directory>/manifest.json
- Tests: See closure test

## od07-owner

- Requirement: Derive OD-07 numerical limits from measured target evaluation under owner governance version 2.
- Source: ops/readiness/requirements.json#od07-owner
- Historical disposition: BLOCKED_OWNER_DECISION
- Kind: owner
- Implementation: Compare target evidence with candidate limits.
- Criterion: Provide target measurements, derived limits and a scoped AI execution attestation.
- Evidence: Explicit OD-07 decision referencing target measurements and approved limits.
- Authority: Owner delegation under MAKERVERSE-AI-GOVERNANCE-2
- Dependencies: resource-target
- Closure test: Provide target measurements, derived limits and a scoped AI execution attestation.
- Verification: python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>
- Tests: See closure test

## cursor-target

- Requirement: Provide target cursor key custody, rotation, revocation and clock evidence.
- Source: ops/readiness/requirements.json#cursor-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Verify cipher and nonce lifecycle locally.
- Criterion: Provide target cursor key custody, rotation, revocation and clock evidence.
- Evidence: Target key custody, rotation, revocation, retained decryption and clock evidence.
- Authority: Deployment security owner
- Dependencies: None recorded
- Closure test: Provide target cursor key custody, rotation, revocation and clock evidence.
- Verification: pwsh -File ops/closure/Test-SecurityHandoff.ps1 -Directory <directory> -ExpectedEnvironmentId <id>
- Tests: See closure test

## proxy-target

- Requirement: Provide deployed proxy peers, header overwrite, direct access and request-path evidence.
- Source: ops/readiness/requirements.json#proxy-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Run local spoofing and resolver tests.
- Criterion: Provide deployed proxy peers, header overwrite, direct access and request-path evidence.
- Evidence: Reviewed trusted peers, sanitized headers, denied direct access and correlated request path.
- Authority: Deployment security owner
- Dependencies: None recorded
- Closure test: Provide deployed proxy peers, header overwrite, direct access and request-path evidence.
- Verification: pwsh -File ops/closure/Test-SecurityHandoff.ps1 -Directory <directory> -ExpectedEnvironmentId <id>
- Tests: See closure test

## security-target

- Requirement: Provide target key custody, security behavior and internal findings disposition.
- Source: ops/readiness/requirements.json#security-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Review local findings and verify negative cases.
- Criterion: Provide target key custody, security behavior and internal findings disposition.
- Evidence: Redacted target security behavior, custody and internal findings disposition.
- Authority: Deployment security owner
- Dependencies: None recorded
- Closure test: Provide target key custody, security behavior and internal findings disposition.
- Verification: python -B ops/closure/validate-security-review.py <review.json> --environment <id>
- Tests: See closure test

## clock-target

- Requirement: Provide approved clock lineage, fencing and restart evidence.
- Source: ops/readiness/requirements.json#clock-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Verify local clock fencing and failure behavior.
- Criterion: Provide approved clock lineage, fencing and restart evidence.
- Evidence: Approved lineage/epoch, restart, nonregression and unavailable authority fail-closed evidence.
- Authority: Authorized clock authority owner
- Dependencies: None recorded
- Closure test: Provide approved clock lineage, fencing and restart evidence.
- Verification: pwsh -File ops/security/Test-TargetSecurityEvidence.ps1 -ManifestPath <directory>/manifest.json
- Tests: See closure test

## recovery-target

- Requirement: Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence.
- Source: ops/readiness/requirements.json#recovery-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Run disposable backup and cross-cluster tests.
- Criterion: Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence.
- Evidence: Isolated restore, integrity, RPO/RTO, monitoring and cleanup evidence.
- Authority: Authorized environment operator
- Dependencies: None recorded
- Closure test: Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence.
- Verification: pwsh -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <manifest>
- Tests: See closure test

## paper-owner

- Requirement: Record the OD-PAPER-05 technical readiness disposition under owner governance version 2.
- Source: ops/readiness/requirements.json#paper-owner
- Historical disposition: BLOCKED_OWNER_DECISION
- Kind: owner
- Implementation: Verify private geometry, persistence and disposable security.
- Criterion: Verify all Paper prerequisites and record a scoped AI execution attestation.
- Evidence: Criterion-by-criterion readiness decision with evidence references.
- Authority: Owner delegation under MAKERVERSE-AI-GOVERNANCE-2
- Dependencies: paper-four-families-dimensions-and-topology, paper-cuts-folds-labels-and-instructions, paper-sheet-fit-and-estimates, paper-pdf-and-svg-zip, paper-save-and-canonical-identity, paper-persistence-and-security
- Closure test: Verify all Paper prerequisites and record a scoped AI execution attestation.
- Verification: python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>
- Tests: See closure test

## paper-activation

- Requirement: Verify Paper technical readiness and activate only after security and cursor prerequisites pass.
- Source: ops/readiness/requirements.json#paper-activation
- Historical disposition: NOT_AUTHORIZED
- Kind: authorization
- Implementation: Prepare evidence and maintain disabled runtime.
- Criterion: Verify Paper readiness, security and cursor prerequisites and record activation evidence.
- Evidence: Separate explicit scoped activation authorization after prerequisite gates.
- Authority: Owner delegation under MAKERVERSE-AI-GOVERNANCE-2
- Dependencies: paper-owner, cursor-target, security-target, paper-runtime
- Closure test: Verify Paper readiness, security and cursor prerequisites and record activation evidence.
- Verification: python -B ops/readiness/decision_package.py --evaluation <evaluation.json> --output <new-file>
- Tests: See closure test

## shared-assistance

- Requirement: Apply the owner decision including Shared Assistance in V1.
- Source: ops/readiness/requirements.json#shared-assistance
- Historical disposition: NOT_AUTHORIZED
- Kind: authorization
- Implementation: Verify version 3 governance.
- Criterion: Verify the pinned version 3 owner scope decision.
- Evidence: Pinned owner decision.
- Authority: Recorded owner decision version 3
- Dependencies: None recorded
- Closure test: Verify the pinned version 3 owner scope decision.
- Verification: python -B -m unittest discover -s ops/readiness
- Tests: See closure test

## shared-workflow

- Requirement: Apply the owner decision including Shared Workflow in V1.
- Source: ops/readiness/requirements.json#shared-workflow
- Historical disposition: NOT_AUTHORIZED
- Kind: authorization
- Implementation: Verify version 3 governance.
- Criterion: Verify the pinned version 3 owner scope decision.
- Evidence: Pinned owner decision.
- Authority: Recorded owner decision version 3
- Dependencies: None recorded
- Closure test: Verify the pinned version 3 owner scope decision.
- Verification: python -B -m unittest discover -s ops/readiness
- Tests: See closure test

## paper-history

- Requirement: Preserve the pinned historical Paper hash and unestablished custody; verify the separately identified baseline.
- Source: ops/readiness/requirements.json#paper-history
- Historical disposition: NOT_SATISFIED
- Kind: provenance
- Implementation: Search legitimate workspace snapshots and archives.
- Criterion: Verify versioned historical rebaseline without claiming original custody.
- Evidence: Authentic original bytes matching recorded SHA-256, or formally disposition limitation.
- Authority: Evidence custodian
- Dependencies: None recorded
- Closure test: Verify versioned historical rebaseline without claiming original custody.
- Verification: python -B ops/verification/search-paper-provenance.py
- Tests: See closure test

## legacy-data

- Requirement: External legacy dataset is outside current V1 scope under the recorded owner decision.
- Source: ops/readiness/requirements.json#legacy-data
- Historical disposition: NOT_APPLICABLE
- Kind: applicability
- Implementation: Preserve scope decision.
- Criterion: External legacy dataset is outside current V1 scope under the recorded owner decision.
- Evidence: Reassess only if external legacy data enters scope.
- Authority: Owner if scope changes
- Dependencies: None recorded
- Closure test: External legacy dataset is outside current V1 scope under the recorded owner decision.
- Verification: Review docs/OWNER_DECISIONS.md OR-06
- Tests: See closure test

## release

- Requirement: Obtain an explicit owner production grant bound to the exact commit, image digest and service.
- Source: ops/readiness/requirements.json#release
- Historical disposition: NOT_AUTHORIZED
- Kind: authorization
- Implementation: Run preflight and prepare decision request.
- Criterion: Provide the protected source-bound owner grant and AI execution attestation after all applicable gates pass.
- Evidence: All applicable gates passed and explicit release decision.
- Authority: Owner explicit production grant
- Dependencies: paper-four-families-dimensions-and-topology, paper-cuts-folds-labels-and-instructions, paper-sheet-fit-and-estimates, paper-pdf-and-svg-zip, paper-save-and-canonical-identity, paper-persistence-and-security, book-sizes-page-counts-and-signatures, book-binding-cover-and-fit, book-saved-revision-and-exports, brick-catalogue-placements-and-connection-rules, brick-inventory-instructions-and-preview, brick-saved-identity-history-and-exports, registration-verification-and-reset, password-csrf-and-authorization, cursor-and-key-lifecycle, proxy-trust-and-secret-redaction, project-revisions-and-recovery, schema-and-recovery, responsive-and-accessible-workflows, limits-and-load, evidence-and-release, visual-owner, od07-owner, cursor-target, proxy-target, security-target, clock-target, recovery-target, paper-activation, shared-assistance, shared-workflow, paper-history, legacy-data, paper-runtime, shared-assistance-implementation, shared-workflow-implementation, deployment-configuration, migration-target, rollback-target, resource-policy-comparison
- Closure test: Provide the protected source-bound owner grant and AI execution attestation after all applicable gates pass.
- Verification: python -B ops/readiness/evaluate.py --output <new-directory>
- Tests: See closure test

## paper-runtime

- Requirement: Implement and verify the included Paper runtime.
- Source: ops/readiness/requirements.json#paper-runtime
- Historical disposition: NOT_SATISFIED
- Kind: local
- Implementation: Run source-bound integration and browser acceptance.
- Criterion: Verify source-bound Paper UI, API, persistence and real export acceptance.
- Evidence: Source-bound backend, persistence, security and browser acceptance tests.
- Authority: AI implementation and verification
- Dependencies: paper-owner, cursor-and-key-lifecycle, password-csrf-and-authorization
- Closure test: Verify source-bound Paper UI, API, persistence and real export acceptance.
- Verification: powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1 -OperationalProbes
- Tests: PaperCalculationServiceTest, PaperMultiCopyExportTest, PaperProjectHttpPostgresIntegrationTest, paper-calculation.spec.ts

## shared-assistance-implementation

- Requirement: Implement and verify authorized shared assistance.
- Source: ops/readiness/requirements.json#shared-assistance-implementation
- Historical disposition: NOT_SATISFIED
- Kind: local
- Implementation: Run source-bound integration and browser acceptance.
- Criterion: Verify source-bound implementation, authorization, persistence and browser acceptance for shared-assistance-implementation.
- Evidence: Source-bound backend, persistence, security and browser acceptance tests.
- Authority: AI implementation and verification
- Dependencies: shared-assistance
- Closure test: Verify source-bound implementation, authorization, persistence and browser acceptance for shared-assistance-implementation.
- Verification: powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1 -OperationalProbes
- Tests: ProjectCollaborationPostgresIntegrationTest, ProjectCollaborationTransitionTest, shared-project.spec.ts

## shared-workflow-implementation

- Requirement: Implement and verify authorized shared recovery and deletion.
- Source: ops/readiness/requirements.json#shared-workflow-implementation
- Historical disposition: NOT_SATISFIED
- Kind: local
- Implementation: Run source-bound integration and browser acceptance.
- Criterion: Verify source-bound implementation, authorization, persistence and browser acceptance for shared-workflow-implementation.
- Evidence: Source-bound backend, persistence, security and browser acceptance tests.
- Authority: AI implementation and verification
- Dependencies: shared-workflow
- Closure test: Verify source-bound implementation, authorization, persistence and browser acceptance for shared-workflow-implementation.
- Verification: powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1 -OperationalProbes
- Tests: ProjectCollaborationPostgresIntegrationTest, ProjectCollaborationTransitionTest, shared-project.spec.ts

## deployment-configuration

- Requirement: Validate the intended deployment configuration
- Source: ops/readiness/requirements.json#deployment-configuration
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Validate redacted declarations locally.
- Criterion: Provide authorized target configuration, secret-reference, dependency health and proxy evidence.
- Evidence: Authorized target configuration, secret references, dependency health and proxy evidence.
- Authority: Deployment owner
- Dependencies: schema-and-recovery
- Closure test: Provide authorized target configuration, secret-reference, dependency health and proxy evidence.
- Verification: pwsh -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path <redacted-config.json>
- Tests: See closure test

## migration-target

- Requirement: Verify target migration compatibility
- Source: ops/readiness/requirements.json#migration-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Exercise disposable migrations and upgrades.
- Criterion: Provide isolated target migration ordering, compatibility, backup and application verification.
- Evidence: Isolated migration ordering, compatibility, backup and application checks.
- Authority: Authorized environment operator
- Dependencies: schema-and-recovery
- Closure test: Provide isolated target migration ordering, compatibility, backup and application verification.
- Verification: pwsh -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <manifest>
- Tests: See closure test

## rollback-target

- Requirement: Verify target rollback readiness
- Source: ops/readiness/requirements.json#rollback-target
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: target
- Implementation: Verify disposable recovery failure paths.
- Criterion: Provide authorized isolated restore or rollback exercise, irreversible-operation review and recovery objectives.
- Evidence: Isolated restore or rollback, irreversible-operation review and recovery objectives.
- Authority: Authorized environment operator
- Dependencies: schema-and-recovery
- Closure test: Provide authorized isolated restore or rollback exercise, irreversible-operation review and recovery objectives.
- Verification: pwsh -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <manifest>
- Tests: See closure test

## resource-policy-comparison

- Requirement: Compare authenticated target measurements against formally approved OD-07 limits
- Source: ops/readiness/requirements.json#resource-policy-comparison
- Historical disposition: BLOCKED_EXTERNAL_EVIDENCE
- Kind: resource-policy
- Implementation: Compare local measurements as provisional safeguards.
- Criterion: Provide authenticated target measurements and approved limits, then verify all measurements against those limits.
- Evidence: Authenticated target measurements and approved limits with comparison.
- Authority: Owner and environment operator
- Dependencies: resource-target, od07-owner
- Closure test: Provide authenticated target measurements and approved limits, then verify all measurements against those limits.
- Verification: python -B ops/readiness/evaluate_resource_limits.py --help
- Tests: See closure test
