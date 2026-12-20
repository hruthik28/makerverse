# WP14 local campaign evidence — 2026-12-18

The sanctioned full runner exited 0 with 276/276 backend and 18/18 Playwright tests passed. PostgreSQL 17.12 validated V1–V18, the upgrade and rollback assertion passed, repeat migration found V18 current, and 9/9 disposable resources were removed. Same- and cross-cluster restores and 14/11 failure scenarios passed. These results cover the local disposable environment only.

| ID | Local evidence | Remaining requirement |
|---|---|---|
| paper | PAPER_LOCAL_ACCEPTANCE.md; PaperNetGeneratorTest and PaperProjectHttpPostgresIntegrationTest | General runtime acceptance and separate activation authorization remain absent. |
| book | BookConfigurationTest, BookImpositionPlannerTest, BookSheetFitAssessorTest, BookCalculationPostgresHttpIntegrationTest | PASS for approved nonpersistent calculation only; OD-19 output remains deferred. |
| brick | BrickDesignAnalyzerTest, BrickCalculationPostgresHttpIntegrationTest, BrickRevisionExportServiceTest | PASS for synthetic catalogue and approved current-revision export only. |
| shared-assistance | No general template or suggestion implementation | Separate approved scope and resource contracts required. |
| project-workflow | CursorProjectListingPostgresIntegrationTest, PaperProjectPersistencePostgresIntegrationTest, brick-calculation.spec.ts | Shared recovery and deletion remain separately gated. |
| conflict-recovery | PaperProjectPersistencePostgresIntegrationTest and ProjectReceiptRetentionJobTest | Private recovery is tested; shared browser recovery is separately gated. |
| retention | IdentityRetentionPostgresIntegrationTest, ProjectReceiptRetentionJobTest, DatabaseClockWatermarkPostgresIntegrationTest | PASS for local retention and fencing; production clock remains fenced. |
| stack | Sanctioned builds, ModuleBoundaryTest, frontend unit 13/13 and build | PASS for local build and deterministic checks only. |
| authentication | AuthSessionPostgresHttpIntegrationTest, SecurityBoundaryTest, CsrfHttpFlowTest, auth-flow.spec.ts | PASS for locally tested authentication and session controls. |
| access-control | CoreSchemaPostgresIntegrationTest, EncryptionKeyRotationPostgresIntegrationTest, ClientAddressResolverTest, CursorNoncePostgresIntegrationTest; offline declaration checks | Deployed proxy path, key custody and clock authority remain unverified. |
| export-resources | BrickExportAllocationEvidenceTest, RequestPayloadCandidateTest, OD_07_LOCAL_RESOURCE_EVIDENCE.md | Target workload, container memory and owner disposition remain outstanding. |
| accessibility-visual | Playwright 18/18, axe, keyboard rename assertions, 60-image matrix and three screenshot comparisons | Implemented-state owner disposition remains outstanding; no WCAG certification. |
| migration-recovery | PostgresMigrationUpgradeIntegrationTest and disposable same/cross-cluster restore tests | Target recovery objectives and operational exercise remain outstanding. |
| security-release | LOCAL_SECURITY_CONTROL_CROSSWALK.md and local security/recovery validators | Target security evidence and separate release disposition remain outstanding; no independent assurance. |

PASS applies only to the indicated local scope. No row records owner release approval. See the accompanying blocker register for required next actions.
