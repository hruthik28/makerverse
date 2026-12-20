# V1 acceptance requirements traceability

The [approved requirements crosswalk](AI_ONLY_REQUIREMENTS_TRACEABILITY.md) supplies the detailed criteria and negative cases. The executable [registry](../ops/readiness/requirements.json) maps each gate to its source, test classes, browser suites and dependencies. [Local evidence records](../ops/readiness/evidence.json) bind those gates to the pinned regression. A campaign produces a fresh mapping and evaluated results.

| Gate | Requirement | Verification or disposition |
|---|---|---|
| paper-four-families-dimensions-and-topology | Paper four families, dimensions and topology | PaperSolidGeneratorTest, PaperNetGeneratorTest |
| paper-cuts-folds-labels-and-instructions | Paper cuts, folds, labels and instructions | PaperNetMarkingsTest, PaperAssemblyInstructionsTest |
| paper-sheet-fit-and-estimates | Paper sheet fit and estimates | PaperSheetLayoutTest, PaperNetMeasurementsTest, PaperDesignDerivationTest |
| paper-pdf-and-svg-zip | Paper PDF and SVG ZIP | PaperPdfExportTest, PaperSvgZipExportTest |
| paper-save-and-canonical-identity | Paper save and canonical identity | PaperSaveContractTest, PaperCanonicalizerTest, PaperRawInputFingerprintTest |
| paper-persistence-and-security | Paper persistence and security | PaperProjectPersistencePostgresIntegrationTest, PaperProjectHttpPostgresIntegrationTest, PaperProjectControllerFeatureFlagTest |
| book-sizes-page-counts-and-signatures | Book sizes, page counts and signatures | BookConfigurationTest, BookImpositionPlannerTest |
| book-binding-cover-and-fit | Book binding, cover and fit | BookBindingReferenceTest, BookSheetFitAssessorTest |
| book-saved-revision-and-exports | Book saved revision and exports | BookPrintExporterTest, BookExportWorkloadTest, BookSavedWorkflowPostgresHttpIntegrationTest, book-calculation.spec.ts |
| brick-catalogue-placements-and-connection-rules | Brick catalogue, placements and connection rules | BrickDesignAnalyzerTest, BrickCalculationProjectionTest |
| brick-inventory-instructions-and-preview | Brick inventory, instructions and preview | BrickDesignAnalyzerTest, BrickCalculationProjectionTest, brick-calculation.spec.ts |
| brick-saved-identity-history-and-exports | Brick saved identity, history and exports | BrickRevisionExportServiceTest, BrickCalculationPostgresHttpIntegrationTest, BrickRevisionHistoryFeatureFlagTest, brick-calculation.spec.ts |
| registration-verification-and-reset | Registration, verification and reset | AuthSessionPostgresHttpIntegrationTest, EmailOutboxMailpitPostgresIntegrationTest, IdentityRetentionPostgresIntegrationTest, auth-flow.spec.ts |
| password-csrf-and-authorization | Password, CSRF and authorization | Argon2PasswordHasherTest, PasswordPolicyTest, CsrfHttpFlowTest, SecurityBoundaryTest, SameOriginPolicyTest |
| cursor-and-key-lifecycle | Cursor and key lifecycle | CursorTokenCipherTest, CursorClaimsCodecTest, ConfiguredCursorKeyProviderTest, CursorNoncePostgresIntegrationTest, CursorProjectListingPostgresIntegrationTest |
| proxy-trust-and-secret-redaction | Proxy trust and secret redaction | ClientAddressResolverTest, DeliverySecretCipherTest, EncryptionKeyRotationPostgresIntegrationTest |
| project-revisions-and-recovery | Project revisions and recovery | PaperProjectPersistencePostgresIntegrationTest, ProjectReceiptRetentionJobTest, DatabaseClockWatermarkPostgresIntegrationTest |
| schema-and-recovery | Schema and recovery | CoreSchemaPostgresIntegrationTest, PostgresMigrationUpgradeIntegrationTest |
| responsive-and-accessible-workflows | Responsive and accessible workflows | accessibility.spec.ts, prototype.spec.ts, book-calculation.spec.ts, brick-calculation.spec.ts, visual-matrix.spec.ts |
| limits-and-load | Limits and load | BrickExportAllocationEvidenceTest, RequestPayloadCandidateTest, BookExportWorkloadTest |
| evidence-and-release | Evidence and release | local. Run complete regression for Evidence and release. |
| visual-owner | Record explicit owner visual disposition against reviewed build. | owner. Record explicit owner visual disposition against reviewed build. |
| resource-target | Provide representative target workload, memory and concurrency measurements. | target. Provide representative target workload, memory and concurrency measurements. |
| od07-owner | Record owner approval of OD-07 numerical limits after target evaluation. | owner. Record owner approval of OD-07 numerical limits after target evaluation. |
| cursor-target | Provide target cursor key custody, rotation, revocation and clock evidence. | target. Provide target cursor key custody, rotation, revocation and clock evidence. |
| proxy-target | Provide deployed proxy peers, header overwrite, direct access and request-path evidence. | target. Provide deployed proxy peers, header overwrite, direct access and request-path evidence. |
| security-target | Provide target key custody, security behavior and internal findings disposition. | target. Provide target key custody, security behavior and internal findings disposition. |
| clock-target | Provide approved clock lineage, fencing and restart evidence. | target. Provide approved clock lineage, fencing and restart evidence. |
| recovery-target | Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence. | target. Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence. |
| paper-owner | Record explicit OD-PAPER-05 readiness disposition. | owner. Record explicit OD-PAPER-05 readiness disposition. |
| paper-activation | Obtain separate explicit Paper runtime activation authorization. | authorization. Obtain separate explicit Paper runtime activation authorization. |
| shared-assistance | Obtain scoped owner authorization for shared assistance and verify implementation. | authorization. Obtain scoped owner authorization for shared assistance and verify implementation. |
| shared-workflow | Obtain scoped owner authorization for shared recovery and deletion and verify implementation. | authorization. Obtain scoped owner authorization for shared recovery and deletion and verify implementation. |
| paper-history | Supply authentic snapshot matching the seventh historical Paper hash. | provenance. Supply authentic snapshot matching the seventh historical Paper hash. |
| legacy-data | External legacy dataset is outside current V1 scope under the recorded owner decision. | applicability. External legacy dataset is outside current V1 scope under the recorded owner decision. |
| release | Obtain separate explicit release authorization after all applicable gates pass. | authorization. Obtain separate explicit release authorization after all applicable gates pass. |
| paper-runtime | Implement and verify separately authorized Paper runtime. | local. Implement and verify separately authorized Paper runtime. |
| shared-assistance-implementation | Implement and verify authorized shared assistance. | local. Implement and verify authorized shared assistance. |
| shared-workflow-implementation | Implement and verify authorized shared recovery and deletion. | local. Implement and verify authorized shared recovery and deletion. |
| deployment-configuration | Validate the intended deployment configuration | target. Provide authorized target configuration, secret-reference, dependency health and proxy evidence. |
| migration-target | Verify target migration compatibility | target. Provide isolated target migration ordering, compatibility, backup and application verification. |
| rollback-target | Verify target rollback readiness | target. Provide authorized isolated restore or rollback exercise, irreversible-operation review and recovery objectives. |
| resource-policy-comparison | Compare authenticated target measurements against formally approved OD-07 limits | resource-policy. Provide authenticated target measurements and approved limits, then verify all measurements against those limits. |

The local Paper criteria cover private digital verification. Paper runtime remains gated. Book and Brick retain their verified local scope. Subjective visual acceptance, target resource policy, custody and recovery, scoped shared workflows, historical provenance and release authorization remain separate gates.

The registry contains explicit dependency edges and closure text. The owner decisions remain authoritative for scope. The evaluator treats the recorded OR-06 applicability decision as a bounded exclusion.

## Current blocker inventory

[blockers.json](../ops/readiness/blockers.json) maps external, gated implementation and applicability rows to requirement IDs, authoritative registry entries, dependencies, evidence, authority and verification. The campaign binds the inventory to actual evaluator results. Current visual checks include authenticated layouts at desktop, tablet and narrow widths, with capture metadata and hashes. Subjective disposition remains separate. See [external closure](V1_EXTERNAL_CLOSURE_PACKAGE.md).
