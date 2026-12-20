# Phase 7 local acceptance evidence

## Cross-studio evidence — 2026-12-19

See the [audit](CROSS_STUDIO_AUDIT_20261219.md) for current local regression results and unchanged WP11–WP14 dispositions. The historical campaign matrix retains its original scope.

## Paper domain gaps — 2026-12-18

Private PDF/SVG panel labels and single-sheet material estimates are implemented. The sanctioned regression passed 283 backend and 18 Playwright tests. The focused suite passed 37 tests. OD-PAPER-05 remains NOT SATISFIED. See the [completion report](PAPER_COMPLETION_REPORT.md) and [evidence manifest](evidence/paper-domain-gaps-20261218/manifest.json).

## Final Paper evidence verification — 2026-12-18

The earlier 279-test run excluded the final demo test. The complete rerun passed 280/280 backend, 18/18 Playwright, 22/22 Paper persistence and 10/10 Paper HTTP tests. The focused suite passed 58/58, frontend units passed 13/13 and the build passed. The final demo test is included in the rerun. OD-PAPER-05 remains NOT SATISFIED. See the [report](PAPER_COMPLETION_REPORT.md) and [hash manifest](evidence/paper-final-20261218/manifest.json).

## Paper campaign — 2026-12-18

Paper campaign, 2026-12-18. Local regression passed 279 backend and 18 Playwright tests with PostgreSQL. Final fixture test passed separately. Full Paper editor acceptance remains gated. See [completion report](PAPER_COMPLETION_REPORT.md).


## Independent evidence integrity verification — 2026-12-18

The final sanctioned `.\frontend\scripts\test-e2e.ps1` exited 0 with **277/277 backend** and **18/18 Playwright** tests passed. Backend failures, errors and skips were zero. PostgreSQL 17.12 validated V1–V18, upgrade and rollback assertions passed, repeat migration found V18 current, and **9/9** disposable resources were removed. The preceding browser run failed on a mobile Brick digest overflow; the corrected layout passed the final run.

WP14 has 5 scoped PASS, 5 BLOCKED, 3 NOT AUTHORIZED and 1 NOT SATISFIED. Linux CSV/PDF measurements and script failure-path tests passed in an isolated local container. Native snapshots were unavailable and target capacity remains unverified. See the [integrity audit](EVIDENCE_INTEGRITY_AUDIT_20261218.md) for provenance, scan limits and remaining gates. WP11/WP12 remain IN PROGRESS and NOT ACCEPTED. OR-05 and OR-08 remain OPEN, OD-PAPER-05 NOT SATISFIED, and the production clock FENCED.

## Historical gates-exhaustion verification — 2026-12-18 (276/276)

The final sanctioned `.\frontend\scripts\test-e2e.ps1` exited 0. Backend **276/276** passed with 0 failures, errors or skips; Playwright **18/18** passed. PostgreSQL 17.12 validated V1–V18, the upgrade and rollback assertion passed, repeat migration found V18 current, and **9/9** disposable resources were removed. Same- and cross-cluster restores and 14/11 failure-path scenarios passed. Frontend unit tests passed 13/13 and the build passed separately.

The campaign corrected rename keyboard focus and Paper tab-overlap error classification, hardened offline security and WP14 blocker validation, and added separate-format Brick memory workloads. Focused Paper tests passed 26/26; CSV and PDF host checks passed 1/1 each. WP14 blocker scenarios passed 8/8 and offline security declaration scenarios 10/10. Windows did not provide Linux RSS or cgroup readings. The full suite's process-wide PDF sample cannot establish target container capacity.

See [visual evidence](WP11_VISUAL_EVIDENCE.md), [OD-07 measurements](OD_07_LOCAL_RESOURCE_EVIDENCE.md), [Paper evidence](PAPER_LOCAL_ACCEPTANCE.md), and the [WP14 campaign manifest](evidence/wp14-20261218-campaign/manifest.json) and [blocker register](evidence/wp14-20261218-campaign/blocker-register.json).

WP11 and WP12 remain IN PROGRESS and NOT ACCEPTED. The WP14 manifest has nine non-PASS rows, comprising 5 BLOCKED, 3 NOT AUTHORIZED and 1 NOT SATISFIED. OR-05 and OR-08 remain OPEN, OD-PAPER-05 NOT SATISFIED, and the production clock FENCED. No activation, deployment, release, physical validation or independent security assurance is established. The 274/274 checkpoint below is historical.

## WP12 Brick current-revision acceptance index — 2026-12-18

| Requirement | Evidence | Disposition |
|---|---|---|
| Current saved revision and owner | `BrickCalculationPostgresHttpIntegrationTest.savedRevisionExportRequiresExactCurrentRevisionAndIsReadOnlyAndOwnerScoped` | Locally verified; stale head and foreign/missing ownership rejected. Historical export excluded. |
| Snapshot and catalogue integrity | `BrickCalculationPostgresHttpIntegrationTest.corruptSavedSnapshotReturnsProblemWithoutDownloadHeaders`, `savedRevisionConflictIsOptimisticAndUnavailableOrCorruptCatalogueFailsClosed` | Locally verified; no substitute catalogue or partial successful response. |
| CSV/PDF identity and determinism | `BrickRevisionExportServiceTest.bothFormatsAreDeterministicAndCarryTheExactSavedIdentity`, `frontend/tests/brick-calculation.spec.ts` | Locally verified byte repeatability, project/revision and catalogue identity, and browser downloads. |
| Invalid or blocked input | `BrickRevisionExportServiceTest.blockedSavedDesignProducesNoArtifact`, `outputLimitIsEnforcedBeforeAnArtifactIsReturned` | Locally verified rejection before returning an artifact. |
| Resource admission and timeout | `BrickRevisionExportServiceTest.generationCapacityIsBoundedAndTimedOutWorkFailsClosed`, `concurrentLocalCandidateExportsCompleteWithoutChangingArtifacts` | Local capacity and timeout behavior verified. Cancellation is cooperative; no target capacity guarantee. |
| Feature and security boundary | `BrickSavedRevisionExportFeatureFlagTest`, `BrickCalculationPostgresHttpIntegrationTest`, Brick browser journey | Disposable opt-in, authenticated owner, CSRF and Origin checks; no production activation. |
| Cleanup | In-memory exporter service shutdown and scoped runner cleanup | No export temporary files are used. Production resource limits and operational acceptance remain open. |

WP12 remains IN PROGRESS. OD-26 covers Brick current-head export only. Book output remains deferred under OD-19, Paper runtime/export remains gated, and additional shared export infrastructure has no approval. The local evidence does not resolve those exclusions.

## Local Paper and Brick workload observations — 2026-12-18

`PaperLocalWorkloadTest` repeats derivation, layout, PDF and SVG ZIP three times for each synthetic family, checking byte equality. Local full-run output reported Cube 5,586/1,027 bytes and 29.459 ms; Cuboid 5,574/1,028 bytes and 27.372 ms; Triangular Prism 3,928/962 bytes and 22.839 ms; Square Pyramid 3,564/1,089 bytes and 31.023 ms (PDF/ZIP bytes, elapsed for three iterations). A maximum-dimension cuboid remains valid but does not fit the selected sheet and PDF is blocked. This is digital evidence only.

The local Brick 2,000-placement runs produced 449-byte CSV and 1,455,012-byte PDF each. CSV times were 1,897.635, 2,183.913 and 1,299.372 ms; PDF times were 2,489.461, 1,514.949 and 1,313.711 ms. Two simultaneous PDF requests completed in 1,645.202 ms with identical bytes. Linux reported JVM lifetime `VmHWM` of 543,964 KiB in the shared test process. This includes other tests and is neither per-export allocation nor peak container RSS. These synthetic observations do not establish production capacity, a latency distribution or physical suitability. The 2,000-placement, 10 MiB, 30-second and two-slot values remain unapproved candidates; target-equivalent RSS and workload evidence and owner disposition are required.

This crosswalk records implementation evidence and remaining decisions. It does not change any authorization. See the backlog for package criteria and OWNER_DECISIONS.md for controlling decisions.

| Area and criterion | Local implementation and evidence | Disposition and remaining dependency |
|---|---|---|
| WP11 listing, ordering and owner isolation | CursorProjectListingPostgresIntegrationTest and dashboard browser journey | Verified in disposable profile. Cursor provider, clock and deployment evidence remain subject to OR-05. |
| WP11 shell creation, detail and metadata rename | CursorProjectListingPostgresIntegrationTest, PaperProjectPersistencePostgresIntegrationTest, ProjectMetadataRenameFeatureFlagTest and dashboard browser tests | Verified locally. Project creation retries retain the operation ID for an unchanged request. |
| WP11 revision view | BrickCalculationPostgresHttpIntegrationTest and Brick browser journey | Exact Brick revision selection is verified locally. Shared revision/recovery and deletion require separate authorization. |
| WP11 screen and state acceptance | Browser accessibility and navigation tests | Partial. Paper workspace activation, all-studio state coverage and implemented-state owner visual disposition remain outstanding. WP11 IN PROGRESS, NOT ACCEPTED. |
| WP12 saved artifact identity and security | BrickRevisionExportServiceTest, BrickCalculationPostgresHttpIntegrationTest and Brick download browser test | OD-26 current-head Brick PDF/CSV verified locally. Historical export is excluded. |
| WP12 complete formats and capacity | Book and Brick exporters and service boundary tests | Partial. OD-27 permits local Book current-head PDF/SVG ZIP. Paper runtime/export remains gated and broader shared export is unapproved. OD-07 candidates need target workload and owner disposition. |
| WP13 controls | LOCAL_SECURITY_CONTROL_CROSSWALK.md, security and PostgreSQL integration suites | Local controls evidenced. Target proxy path, key custody, monitoring and operational exercises remain unverified. |
| WP13 recovery | verify-disposable-backup.sh and test-disposable-backup.sh | Local restore, public table data digests, schema structure and effective app privileges checked. Constraint expression and partial-index semantic equivalence are not fully checked by the structural comparison. Target recovery objectives and isolated target restore remain open. |
| WP14 regression and migration | Sanctioned runner, PostgresMigrationUpgradeIntegrationTest, Playwright | Local regression and migration checks are recorded in TEST_STRATEGY.md. Full acceptance requires current row-level evidence, target workload, owner visual disposition and release decision. |
| OR-05 cryptography and binding | CursorTokenCipherTest, CursorClaimsCodecTest, ConfiguredCursorKeyProviderTest, CursorNoncePostgresIntegrationTest, CursorProjectListingPostgresIntegrationTest | Local encryption, binding, expiry, nonce allocation and owner-scoped workflow are tested. Target key custody, rotation/revocation and clock authority remain outstanding. No production activation. |
| OR-08 identity and trust | ClientAddressResolverTest, SecurityBoundaryTest, CsrfHttpFlowTest, IdentityRetentionPostgresIntegrationTest, EncryptionKeyRotationPostgresIntegrationTest | Local controls tested. Actual proxy peer CIDRs, header overwrite, direct-access restriction, request path and production key custody/configuration require target evidence. OPEN. |
| OD-PAPER-05 geometry and persistence | Paper solid/net/layout, canonicalization and export unit tests; PaperProjectPersistencePostgresIntegrationTest | Local deterministic geometry and private persistence tested. PaperProjectHttpPostgresIntegrationTest covers only opted-in CREATE/SAVE. |
| OD-PAPER-05 runtime acceptance | PaperProjectControllerFeatureFlagTest and disposable browser HTTP journey | NOT SATISFIED. General Paper UI/runtime, applicable acceptance evidence and separate activation authorization remain outstanding. No physical validation is claimed. |

## Paper and security criterion details

| Criterion | Evidence | Remaining limitation |
|---|---|---|
| Four parameter-based solids and bounds | PaperSolidGeneratorTest, PaperSaveContractTest, PaperCanonicalizerTest | Deterministic calculation and input validation. Independent face editing is excluded. |
| Nets, tabs, markings and instructions | PaperNetGeneratorTest, PaperNetMarkingsTest, PaperAssemblyInstructionsTest | Supported family topology only. No arbitrary surface unfolding or physical buildability claim. |
| Sheet fit and blocking findings | PaperSheetLayoutTest, PaperDesignDerivationTest | Single-sheet orientations and boundaries only. Floating-point geometry does not guarantee mathematical exactness for all irrational boundaries. |
| Printable artifacts | PaperPdfExportTest, PaperSvgZipExportTest | Pure generators are tested. Paper export routes and runtime integration remain excluded. |
| Canonical identity and persistence | PaperRawInputFingerprintTest, PaperProjectPersistencePostgresIntegrationTest | Private persistence and recovery tests cover immutable revisions, ownership, replay and failure handling. |
| Route security | PaperProjectHttpPostgresIntegrationTest, PaperProjectControllerFeatureFlagTest and paper-disposable-api.spec.ts | Only disposable CREATE/SAVE with explicit opt-in. General UI, runtime activation and separate owner disposition remain open. |
| Cursor confidentiality and binding | CursorTokenCipherTest, CursorClaimsCodecTest, CursorTokenVerifierTest, CursorProjectListingPostgresIntegrationTest | Encrypted, bound, expiring tokens are locally verified. A valid cursor can be reused for the same read until expiry. |
| Cursor keys and nonce authority | ConfiguredCursorKeyProviderTest, CursorTokenConfigurationTest, CursorNoncePostgresIntegrationTest, DatabaseClockWatermarkPostgresIntegrationTest | Local configuration and database fencing are tested. Deployment custody, rotation and revocation operations and production clock authority remain unverified. |
| Authentication and proxy trust | AuthSessionPostgresHttpIntegrationTest, CsrfHttpFlowTest, ClientAddressResolverTest | Local direct/proxy policy and spoof rejection are tested. Deployed peer allowlist, stripping and overwrite, direct-access restriction and request-path evidence remain required. |
| Retention and encryption | IdentityRetentionPostgresIntegrationTest, EncryptionKeyRotationPostgresIntegrationTest | Local retention, restart and fail-closed key checks are tested. Production custody and configuration remain external. |

## External evidence intake

### Local OD-07 candidate observations

The 2026-12-18 sanctioned test ran three sequential generations at 2,000 placements using the same synthetic Brick design. CSV was 449 bytes and PDF was 1,455,012 bytes in each run. CSV elapsed times were 1,259, 2,419 and 2,575 ms. PDF elapsed times were 2,495, 3,424 and 2,292 ms. These observations include service work in the test environment. They do not establish target latency distributions, peak RSS, concurrent throughput, or approved production limits. The 10 MiB, 30-second and two-slot settings remain local candidates.

Use EXTERNAL_EVIDENCE_INTAKE_PROCEDURE.md for controlled intake. Record the criterion, authorized environment, exact procedure and version, expected and actual result, date, evidence reference, reviewer or owner disposition, and remaining limitations. Include proxy path and sanitization evidence, key custody and rotation evidence, clock authority, recovery objectives and measured restore, workload/RSS measurements, and implemented-state visual disposition where applicable. Mark absent evidence unverified. No secrets or raw user data belong in this record.

## Final blocker disposition — 2026-12-18

The local catalog comparison now includes CHECK definitions and partial-index predicates. It removes unbounded text/varchar casts from their PostgreSQL deparse before comparing digests, while checking column types and structural metadata separately. A remaining mismatch fails restore verification. This does not prove general SQL equivalence. The two-cluster exercise verifies different system identifiers, restored data, ownership and effective privileges; it does not measure a target recovery objective.

| Criterion | Required and implementation | Local evidence | Target evidence | Disposition and next action |
|---|---|---|---|---|
| WP11 visual hierarchy and responsive navigation | MVR-VIS-02 intent; header, dashboard and studio shells | [Visual comparisons](WP11_VISUAL_EVIDENCE.md), prototype and accessibility browser tests | No owner implemented-state disposition | Partial. Review complete applicable screens and states against the frozen reference. |
| WP11 interaction and studio states | Opted-in project listing, shell, detail, rename and exact Brick revision selection | PostgreSQL and browser journeys; Paper CREATE/SAVE disposable adapter | General Paper workspace remains gated | Partial. Obtain authorization for excluded capabilities and review remaining states. |
| WP12 current Brick export | OD-26 exact current revision, pinned catalogue, complete deterministic CSV/PDF | BrickRevisionExportServiceTest and BrickCalculationPostgresHttpIntegrationTest; browser download | No target workload evidence | Local slice verified. Retain current-only restriction. |
| WP12 other formats and limits | Applicable studio contracts and OD-07 limits | Synthetic repeated and concurrent local measurements; output and timeout tests | Target RSS, workload and owner limit disposition absent | Partial. Book local export is authorized by OD-27. Paper remains gated and broader shared exports unapproved. Obtain target evidence. |
| WP13 security and privacy | Authentication, CSRF/Origin, ownership, least privilege, safe errors, encrypted secrets, retention and trusted clock | Security crosswalk and PostgreSQL tests; offline evidence validators | Deployed proxy path, key custody, rotation and clock authority absent | Partial. Collect authorized redacted target evidence; OR-05 and OR-08 remain OPEN. |
| WP13 recovery and operations | Backup integrity, isolated restore, ownership/grants, bounded cleanup | Real same- and cross-cluster disposable restore, 14 + 11 failure scenarios | Target RPO/RTO, monitoring, incident exercise and access evidence absent | Partial. Execute the separately authorized isolated target procedure and review actual results. |
| WP14 regression and migrations | Full sanctioned workflow and upgrade/rollback | TEST_STRATEGY.md and runner output | Local only | Locally verified. Preserve evidence and repeat when relevant implementation changes. |
| WP14 acceptance and release | Applicable V1 row evidence, accessibility and visual review, workload and formal dispositions | Automated browser and analytical checks; local crosswalk | Complete target workload and owner disposition absent | Not accepted. Reconcile remaining applicable rows and obtain separate release authorization. |
| OD-PAPER-05 | Four supported families, deterministic geometry/net/layout, validation, exports, immutable persistence, security, accessibility and separate runtime decision | Paper domain, canonicalization, persistence, disposable CREATE/SAVE HTTP and browser tests | General Paper UI and runtime acceptance not established | NOT SATISFIED. Keep ordinary runtime inactive and obtain applicable acceptance and separate authorization. |
| OR-05 | Bound, expiring encrypted cursors, nonce uniqueness, owner-scoped query, trusted time and key lifecycle | Cursor cipher/codec/verifier, nonce and listing PostgreSQL tests | Deployment key custody, revocation exercise and clock authority not evidenced | OPEN. Collect target evidence under separate authorization. |
| OR-08 | Auth/session, proxy trust, encryption, retention, logging, privileges and operational controls | [Security crosswalk](LOCAL_SECURITY_CONTROL_CROSSWALK.md), security and PostgreSQL tests | Actual proxy, network path and key custody/configuration not evidenced | OPEN. Review target evidence. Internal review is not independent assurance. |

Production clock remains FENCED. No production deployment, release, general Paper activation, or independent security certification is authorized by these results. The AI-only V1 model does not require participant studies or physical validation; physical performance remains outside the claims.

## Final sanctioned run and workload — 2026-12-18

The final full run passed 267/267 backend, 15/15 Playwright, both real restore exercises, 14 single-cluster and 11 cross-cluster synthetic failure scenarios, and all 18 Flyway migrations with V18 current. Upgrade/rollback and repeat validation passed. Cleanup removed seven containers, one volume and one network. Focused Paper persistence passed 22/22 and CoreSchema 1/1. Earlier runs and measurements above remain historical.

In the final run, three 2,000-placement Brick generations produced 449-byte CSV and 1,455,012-byte PDF. CSV took 2,194.388, 1,959.085 and 1,248.226 ms; PDF took 2,349.619, 1,434.859 and 1,031.623 ms. Two simultaneous PDFs completed in 1,377.966 ms; process lifetime VmHWM was 549,368 KiB. The shared JVM high-water mark includes other tests and does not measure container RSS or per-request memory. Paper three-run PDF/ZIP results were Cube 5,586/1,027 bytes in 35.955 ms, Cuboid 5,574/1,028 in 46.077 ms, Triangular Prism 3,928/962 in 79.947 ms, and Square Pyramid 3,564/1,089 in 45.431 ms. All values are local synthetic observations. No OD-07 candidate is approved by these measurements.

## V1 release-criterion crosswalk — local evidence only

This maps the product and platform rows in [RELEASE_CRITERIA.md](RELEASE_CRITERIA.md#target-v1-release-gates) to the current implementation. A local pass does not close a release gate. The approved AI-only model replaces participant observation and does not establish physical performance.

| Required row | Implemented / local evidence | Target or owner evidence | Disposition / next action |
|---|---|---|---|
| Paper digital workflow | PaperSolidGeneratorTest, PaperNetGeneratorTest, PaperSheetLayoutTest, PaperPdfExportTest, PaperSvgZipExportTest, PaperProjectHttpPostgresIntegrationTest | General runtime and complete workspace acceptance absent | Partial; satisfy OD-PAPER-05 and obtain separate activation authorization. |
| Book digital workflow | BookConfigurationTest, BookImpositionPlannerTest, BookSheetFitAssessorTest, BookCalculationPostgresHttpIntegrationTest | Named formats, saved workflow and output/display contracts deferred or outside current scope | Partial; preserve OD-19 through OD-22 and seek decisions before expanding. |
| Brick digital workflow | BrickDesignAnalyzerTest, BrickCalculationPostgresHttpIntegrationTest, BrickRevisionExportServiceTest | Synthetic catalogue only; target workload limits unapproved | Locally tested approved scope; obtain OD-07 disposition and target evidence. |
| Shared assistance | No approved general template/suggestion implementation | Applicable resource contracts and authorization absent | Gated; obtain separate scope before implementation. |
| Shared project flow | CursorProjectListingPostgresIntegrationTest, PaperProjectPersistencePostgresIntegrationTest, BrickCalculationPostgresHttpIntegrationTest, browser journeys | Shared revision/recovery and deletion remain separately gated; ordinary runtime inactive | Partial; retain existing feature boundaries and obtain authorization for remaining shared flows. |
| Conflict and recovery | Paper persistence and mutation recovery integration tests; Brick exact-revision tests | Full shared browser recovery and failover not evidenced | Partial; obtain scoped authorization and target failover evidence. |
| Retention and deletion | V13–V15 PostgreSQL tests, ProjectReceiptRetentionJobTest, DatabaseClockWatermarkPostgresIntegrationTest | Production clock and backup retention policy remain separate | Local persistence checks passed; production authority stays fenced. |
| Stack and deterministic calculation | Java/Spring/PostgreSQL/Flyway, React/TypeScript, studio tests and full build | Release deployment unverified | Locally verified stack and scoped outputs; target validation remains open. |
| Authentication and session | AuthSessionPostgresHttpIntegrationTest, IdentityRetentionPostgresIntegrationTest, SecurityBoundaryTest and CsrfHttpFlowTest | Deployment password-cost benchmark and mail configuration unverified | Local lifecycle verified; obtain target configuration evidence. |
| Access control and cryptography | CoreSchemaPostgresIntegrationTest, EncryptionKeyRotationPostgresIntegrationTest, CursorNoncePostgresIntegrationTest, ClientAddressResolverTest | Actual proxy path, key custody/rotation and clock authority absent | OR-05 and OR-08 OPEN; collect authorized target evidence. |
| Export resources and integrity | BrickRevisionExportServiceTest, PaperPdfExportTest, PaperSvgZipExportTest | OD-07 target limits and deferred Book output remain unresolved | Partial; evaluate target-equivalent load and obtain owner disposition. |
| Accessibility and visual review | accessibility.spec.ts, auth-flow.spec.ts, book-calculation.spec.ts, WP11_VISUAL_EVIDENCE.md | Complete implemented-state owner review and target release review absent | Partial; review remaining applicable states. Automated checks do not establish WCAG certification. |
| Migration, backup and operations | PostgresMigrationUpgradeIntegrationTest, real disposable restore checks and failure harnesses | Target restore objectives, monitoring, incident and deployment evidence absent | Local migration and restore verified; target exercises require authorization. |
| Security assurance and release | Local security crosswalk and automated regression | Independent review and separate release decision absent | OPEN; no independent certification or release approval claimed. |

### Intermediate verification attempts

The first integrated 267-test full run had one failure and one error in receipt cleanup. The focused 22/22 rerun passed after test isolation and bounded retry of the specific guard rejection following confirmed rollback. A subsequent complete run passed before the strict schema comparison was finalized. The strict comparison attempts exposed mixed line endings and PostgreSQL deparse differences; they cleaned up without running the full suite. The final successful run above includes the normalized strict comparison. No trigger or clock fence was disabled.

## Local criterion disposition — 2026-12-18 campaign

This index supplements the package-specific matrices and the release-criterion crosswalk above. Test references identify local evidence sources. Acceptance of a local slice cannot grant a separately gated capability. The final run result is recorded in PROJECT_STATUS.md and TEST_STRATEGY.md.

| Package | Local evidence and scope | Remaining disposition |
|---|---|---|
| WP00 | OWNER_DECISIONS.md, IMPLEMENTATION_PLAN.md and the versioned API/data contracts record the governing decisions. | Frozen local scope; later changes require explicit decisions. |
| WP01 | ModuleBoundaryTest and studio-specific domain tests check package boundaries. | Local boundaries verified; no cross-studio engine authorized. |
| WP02 | CoreSchemaPostgresIntegrationTest and PostgresMigrationUpgradeIntegrationTest cover privileges, fresh/upgrade and rollback. | Disposable migration evidence only. Production provisioning remains fenced. |
| WP03 | AuthSessionPostgresHttpIntegrationTest, IdentityRetentionPostgresIntegrationTest, EmailOutboxMailpitPostgresIntegrationTest and auth-flow.spec.ts. | Local lifecycle and security evidence; target mail, password cost and deployment configuration remain separate. |
| WP04 | PaperProjectPersistencePostgresIntegrationTest, CursorProjectListingPostgresIntegrationTest and BrickCalculationPostgresHttpIntegrationTest. | Authorized local slices only. Shared recovery/deletion and broader studio lifecycle are separately gated. |
| WP05 | PaperSaveContractTest, PaperRawInputFingerprintTest, BookConfigurationTest and BrickDesignAnalyzerTest. | Typed studio boundaries verified locally; shared assistance and a general studio registry remain outside approval. |
| WP06 | PaperProjectPersistencePostgresIntegrationTest, DatabaseClockWatermarkPostgresIntegrationTest and ProjectReceiptRetentionJobTest. | Private mutation/replay and fenced-clock behavior verified. Shared browser recovery and production clock authority remain gated. |
| WP07 | CursorTokenCipherTest, CursorClaimsCodecTest, CursorTokenVerifierTest, CursorNoncePostgresIntegrationTest and CursorProjectListingPostgresIntegrationTest. | Local listing only. OR-05 remains OPEN for deployment key and clock evidence. |
| WP08 | [Paper local acceptance](PAPER_LOCAL_ACCEPTANCE.md) maps domain, export, persistence and HTTP tests to the digital criteria. | Software evidence is local; OD-PAPER-05 NOT SATISFIED. No general runtime activation or physical validation. |
| WP09 | BookConfigurationTest, BookImpositionPlannerTest, BookSheetFitAssessorTest, BookCalculationPostgresHttpIntegrationTest and book-calculation.spec.ts. | Accepted for the OD-19–OD-22 non-persistent calculation scope. Export/display remain deferred. |
| WP10 | BrickDesignAnalyzerTest, BrickCalculationPostgresHttpIntegrationTest and brick-calculation.spec.ts. | Accepted for OD-18/23/24/25 local scope; synthetic catalogue only. |
| WP11 | [Visual evidence](WP11_VISUAL_EVIDENCE.md), project and Brick browser journeys, and PostgreSQL owner-isolation tests. | Authorized slices verified locally; full implemented-state visual disposition and separately gated workflows remain outstanding. IN PROGRESS. |
| WP12 | BrickRevisionExportServiceTest, BrickExportAllocationEvidenceTest, Book export tests and PostgreSQL workflow tests; [OD-07 measurements](OD_07_LOCAL_RESOURCE_EVIDENCE.md). | Current saved Book and Brick revisions within OD-26/27. Target workload and owner limit disposition remain outstanding. IN PROGRESS. |
| WP13 | [Local security crosswalk](LOCAL_SECURITY_CONTROL_CROSSWALK.md), same/cross-cluster disposable restore and failure-path tests. | Target operations, proxy/key custody and independent assurance remain unverified. IN PROGRESS. |
| WP14 | [Acceptance procedure](WP14_ACCEPTANCE_PROCEDURE.md), offline manifest validator and synthetic tests; local release-criterion crosswalk above. | Target-equivalent evidence, applicable owner dispositions and a separate release decision remain required. IN PROGRESS. |

## Outstanding disposition proposals

These are proposals for owner review and confer no authorization.

| Decision or evidence | Recommended disposition | Consequence while unresolved |
|---|---|---|
| OD-07 numerical limits | Review the candidate package in [OD-07 local evidence](OD_07_LOCAL_RESOURCE_EVIDENCE.md). Retain candidates for target testing, including 10 MiB as the first artifact-cap comparison. | Keep all production limits unapproved until representative workload, container RSS and capacity evidence support an owner decision. |
| WP11 implemented-state visual review | Review the captured local route matrix and authenticated journey captures against MVR-VIS-02. Record specific accepted and rejected states for the reviewed build. | Keep WP11 in progress. Shared recovery/deletion and general Paper runtime remain outside current authorization. |
| OD-PAPER-05 | Retain the current gate and separately review the remaining activation conditions in [Paper evidence](PAPER_LOCAL_ACCEPTANCE.md). | General Paper runtime remains inactive. Disposable HTTP evidence grants no activation. |
| OD-19 and shared exports | Retain the Book deferral and the existing OD-26 Brick-only scope. | No Book output/display or new shared export abstraction is authorized. |
| OR-05 and OR-08 | Obtain deployment-specific key custody/rotation, trusted clock, proxy sanitization and network-path evidence under separate authorization. | Both remain OPEN. Local tests cannot establish deployment controls or independent assurance. |
| WP13/WP14 target acceptance | Obtain target-equivalent workload, recovery, monitoring and operational evidence; record applicable criterion dispositions and a separate release decision. | Keep release blocked and the production clock FENCED. No production deployment or release is authorized. |

## Historical sanctioned campaign — 2026-12-18 (274/274)

That run passed **274/274** backend and **18/18** Playwright tests, with zero backend failures, errors or skips. Flyway validated V1–V18, the V1-to-V18 upgrade and rollback assertion passed, repeat migration found V18 current, and all 9/9 disposable resources were removed. Same- and cross-cluster restore and 14/11 failure-path scenarios passed. See the [local WP14 manifest](evidence/wp14-20261218-local/manifest.json), which intentionally validates as blocked pending target evidence and owner disposition.



# Current blocker tracking — 2026-12-19

The [blocker register](closure/BLOCKER_REGISTER.md) records current gate dispositions and closure criteria. Local evidence does not authorize production activation or release.

