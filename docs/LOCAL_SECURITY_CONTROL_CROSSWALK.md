# Local security control crosswalk

This WP13/WP14 preparation record covers local source and automated evidence. It does not establish production configuration, independent security assurance or release approval.

| Control | Implementation | Evidence |
|---|---|---|
| Session and credential enforcement | Existing session and authentication security filters | AuthSessionPostgresHttpIntegrationTest, SecurityBoundaryTest and auth-flow.spec.ts |
| CSRF and exact Origin | Existing security filter chain and SameOriginPolicy | CsrfHttpFlowTest, SameOriginPolicyTest and HTTP integration suites |
| Owner isolation | Owner predicates in project, Brick and Paper persistence | CursorProjectListingPostgresIntegrationTest, BrickCalculationPostgresHttpIntegrationTest, PaperProjectHttpPostgresIntegrationTest |
| Least privilege and immutability | Flyway grants and runtime role reconciliation | CoreSchemaPostgresIntegrationTest and PostgresMigrationUpgradeIntegrationTest |
| Encryption and retained keys | Key-ring validation and authenticated encryption | EncryptionKeyRotationPostgresIntegrationTest and cipher unit tests |
| Safe errors and rate limits | ApiExceptionHandler and PersistentRateLimiter | RequestValidationApiTest, ApiExceptionHandlerTest, PersistentRateLimiterTest |
| Trusted time | Database clock fence and cursor verification | DatabaseClockWatermarkPostgresIntegrationTest, CursorTokenVerifierTest |
| Local backup and restore | Sanctioned runner invokes verify-disposable-backup.sh inside the disposable database service | Dump and restore to a uniquely named temporary database, compare migration history, public table data digests, schema structure and effective app privileges, then remove the temporary database and dump |

The restore preserves ownership and grants within the disposable cluster and checks effective app privileges. Structural comparison does not establish semantic equivalence of all CHECK expressions or partial-index predicates. It does not establish production recovery objectives or cross-cluster restoration. The runner's disposable project cleanup remains responsible for the container and volume. No production backup, monitoring, proxy path or key custody is evidenced here.

The earlier 2026-12-18 run compared ordered Flyway history entries and core table counts after restoring; its 11 isolated failure scenarios were superseded by the expanded 12-scenario suite and structural/privilege comparison. The failure scenarios use command substitutes and do not establish production recovery behavior.

## 2026-12-18 local follow-up

The runner exercises a second disposable PostgreSQL cluster, verifies distinct system identifiers, and compares restored data, catalog structure, definitions, ownership and effective privileges. The schema signature normalizes unbounded text/varchar casts in CHECK and index predicate deparsing. Definition mismatches fail the exercise. This is a constrained comparison for the current schema, not proof of arbitrary SQL equivalence. The single-cluster and cross-cluster failure harnesses cover 14 and 11 synthetic scenarios respectively. Target recovery objectives, independent review and actual deployment evidence remain open.

The offline security and recovery evidence validators check submitted structure and declared results. They do not authenticate the evidence or establish real proxy paths, key custody, clock authority or recovery objectives. See SECURITY_TARGET_EVIDENCE.md and CROSS_CLUSTER_RECOVERY_PROCEDURE.md.
# Current local security follow-up — 2026-12-19

The [gate report](ACCEPTANCE_GATES_EXHAUSTION_20261219.md) records the closed cursor-key provider correction and regression results. OR-05 and OR-08 remain OPEN pending target evidence and independent disposition.

