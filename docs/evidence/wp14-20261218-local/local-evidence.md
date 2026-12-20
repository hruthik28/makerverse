# WP14 local criterion evidence — 2026-12-18

This is a local evidence index for the final sanctioned run. PASS denotes the scoped local software criterion only. BLOCKED identifies a requirement that still needs a decision, authorization or target evidence. Neither status constitutes release approval. The disposition references in the manifest point to pending review, not owner approval.

| ID | Local evidence | Limitation and next action |
|---|---|---|
| paper | PaperSolidGeneratorTest, PaperNetGeneratorTest, PaperSheetLayoutTest, PaperPdfExportTest, PaperSvgZipExportTest, PaperProjectHttpPostgresIntegrationTest 10/10 and PaperProjectPersistencePostgresIntegrationTest 22/22 | BLOCKED for general activation. OD-PAPER-05 remains NOT SATISFIED; retain disposable-only scope. |
| book | BookConfigurationTest, BookImpositionPlannerTest, BookSheetFitAssessorTest, BookCalculationPostgresHttpIntegrationTest and book-calculation.spec.ts | PASS for approved nonpersistent calculation. OD-19 output/display remains deferred. |
| brick | BrickDesignAnalyzerTest, BrickCalculationPostgresHttpIntegrationTest 13/13, BrickRevisionExportServiceTest and brick-calculation.spec.ts | PASS for approved synthetic catalogue and current-revision export. No physical compatibility claim. |
| shared-assistance | No general template/suggestion implementation | BLOCKED pending scope authorization and resource contracts. |
| project-workflow | CursorProjectListingPostgresIntegrationTest 15/15, PaperProjectPersistencePostgresIntegrationTest 22/22, brick-calculation.spec.ts | BLOCKED for complete shared lifecycle. Shared recovery and deletion remain separately gated. |
| conflict-recovery | PaperProjectPersistencePostgresIntegrationTest and ProjectReceiptRetentionJobTest | BLOCKED for complete shared browser recovery. Preserve private recovery and clock fencing. |
| retention | IdentityRetentionPostgresIntegrationTest, ProjectReceiptRetentionJobTest and DatabaseClockWatermarkPostgresIntegrationTest | PASS for local retention and fencing tests. Production clock remains FENCED. |
| stack | Sanctioned build and full runner, ModuleBoundaryTest, frontend unit 13/13 and build | PASS for local build and deterministic tests. Target deployment remains outside scope. |
| authentication | AuthSessionPostgresHttpIntegrationTest, SecurityBoundaryTest, CsrfHttpFlowTest and auth-flow.spec.ts | PASS for local auth/session controls. Production mail and configuration remain external. |
| access-control | CoreSchemaPostgresIntegrationTest, EncryptionKeyRotationPostgresIntegrationTest, ClientAddressResolverTest and CursorNoncePostgresIntegrationTest | BLOCKED for deployment proxy-path, key custody and trusted clock evidence. OR-05 and OR-08 remain OPEN. |
| export-resources | BrickExportAllocationEvidenceTest 4/4, BrickRevisionExportServiceTest and RequestPayloadCandidateTest 1/1 | BLOCKED for target workload and owner limits. See OD_07_LOCAL_RESOURCE_EVIDENCE.md. |
| accessibility-visual | Playwright 18/18, automated axe checks, 60-image route matrix and three screenshot comparisons | BLOCKED for complete implemented-state owner disposition. Automated checks do not establish WCAG certification. |
| migration-recovery | PostgresMigrationUpgradeIntegrationTest 1/1, V1–V18 fresh/upgrade/rollback/repeat checks, same- and cross-cluster disposable restore | BLOCKED for target recovery objectives and operational exercise. |
| security-release | LOCAL_SECURITY_CONTROL_CROSSWALK.md, local security and recovery validators | BLOCKED for applicable target security evidence and separate owner release decision. Internal review is not independent assurance. |
