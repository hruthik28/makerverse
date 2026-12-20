# Current-source regression remediation

The single authorized canonical campaign passed local verification. Release remains **BLOCKED**. The command returned 2, the documented result for a successful local campaign with release gates still open.

The [canonical package](evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602/manifest.json) contains the regression log, operational probes, environment, visual captures, evaluator output and cleanup results. Its manifest SHA-256 is `16b925c882e99f9fb78fe0f198e6539a7a07d1c3d13563bf4ca528b482b021a0`. Independent verification passed for 103 artifacts and seven stages. The [supplement](evidence/current-source-remediation-20261219T1500Z/manifest.json) contains the targeted browser log, offline checks, canonical console output and gate comparison. Its manifest SHA-256 is `8d6ae18f607b36a78d209675499934f3b17513db39aac1844eb2e8c11f560138`.

## Findings

- The limiter increments global, source and identity buckets independently. A unit test reproduced rejection on the 31st distinct registration identity from one source and admission from a second source. Browser contexts behind the disposable proxy can share a source. The failed campaign did not capture the actual bucket counters or identify every rejected endpoint, so the precise cause of each historical 429 remains unproven. The browser harness now uses one worker and spaces limited authentication requests per endpoint across contexts. Requests continue to the real API. Production thresholds, security controls and 429 behavior are unchanged.
- The historical keyboard entry records `bff5f89c26763333e335a930d840fdd66e086e076a77f5ec05526c94257c593f` for the test source. The current file has SHA-256 `94faa2b0a4c0d077cef4baf0afb87ca7844adf8b6c30936b2e58ffdf66fdcaf5` before the fixture changes. The new [review record](closure/visual-review-post-qa.json) binds current test references to the frozen source identity. Both earlier indexes and their capture provenance remain intact. All owner dispositions remain pending. Hash reconciliation does not establish owner review.
- The operational validator required the literal `20 passed`. It now checks the actual list reporter result count, sequential test results and a single complete successful summary. Failed, skipped, interrupted, flaky, truncated, missing and ambiguous results are rejected. Operational probes remain mandatory.

## Verification

The focused limiter unit tests passed 4 of 4 with mocked JDBC. The targeted disposable browser run passed 28 of 28 against the real backend and PostgreSQL. The pacing test covers concurrent requests and independent scopes. The validator matrix covers 20, 27 and 33 passes and invalid outcomes. All 37 readiness tests, 14 offline closure checks, the frontend build, 89 pending review entries and 229 historical visual captures passed.

The canonical command `pwsh -NoProfile -File ops/readiness/Invoke-V1Acceptance.ps1` ran once from 14:51:08 to 14:59:53 UTC. It passed 299 backend tests with zero failures, errors or skips, 28 browser tests, 13 frontend unit tests, the build, 19-migration validation and repeat check, 14 backup and 11 cross-cluster failure scenarios, operational probes, resource checks and cleanup. The [operational report](evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602/operations-report.json) records the observed probe values.

The source identity before and after was `source-set-sha256:fd05df240f592a5674e2431adfa4d3bf6cd63bd722051d36b4dca7630ee07c98`. The automation identity before and after was `automation-sha256:fd5a4f92deed9e212177c2948335fdd6cfda1be695c62e8b671c348297053d48`. The campaign generated its local evidence and evaluation using the documented preparation mechanism. No owner or target approval was added.

The runner retained the full regression log and its stage outputs. The closure checker retains subprocess output hashes and summaries for its individual checks, so their complete subprocess output is unavailable.

## Changed files

- `backend/src/test/java/com/makerverse/identity/PersistentRateLimiterTest.java`
- `frontend/playwright.config.ts`
- `frontend/tests/auth-pacing.ts` and `frontend/tests/auth-pacing.spec.ts`
- `frontend/tests/auth-flow.spec.ts`, `book-calculation.spec.ts`, `brick-calculation.spec.ts`, `paper-disposable-api.spec.ts` and `qa-accessibility-closure.spec.ts` in `frontend/tests`
- `ops/readiness/operations.py`, `test_operations.py`, `build_visual_review.py` and `automation_identity.py`
- `docs/closure/visual-verify.py` and new `docs/closure/visual-review-post-qa.json`
- `docs/CURRENT_SOURCE_REMEDIATION_20261219.md`, `docs/CURRENT_SOURCE_REGRESSION_ATTEMPT_20261219.md`, `docs/BUG_TRACKER.md`, `docs/TEST_RESULTS.md`, `docs/PROJECT_STATUS.md`, `docs/AI_ONLY_EVIDENCE_INDEX.md` and `docs/V1_ACCEPTANCE_AUTOMATION.md`
- New canonical and supplemental evidence directories linked above

The source inventory comparison found no removed source files and no other source changes. No production rate limits, formal gate dispositions, owner records, studio scope or Paper activation settings changed. Only the authorized built-in disposable migrations ran. No target connection, deployment, release or Git operation occurred.

## Gate comparison

The before column uses the failed campaign's default preflight. The after column uses the new campaign's generated local evidence. The 21 local gates now pass locally. The remaining 22 dispositions are unchanged.

| Gate | Before | After |
| --- | --- | --- |
| book-binding-cover-and-fit | FAILED | PASS_LOCAL |
| book-saved-revision-and-exports | FAILED | PASS_LOCAL |
| book-sizes-page-counts-and-signatures | FAILED | PASS_LOCAL |
| brick-catalogue-placements-and-connection-rules | FAILED | PASS_LOCAL |
| brick-inventory-instructions-and-preview | FAILED | PASS_LOCAL |
| brick-saved-identity-history-and-exports | FAILED | PASS_LOCAL |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| cursor-and-key-lifecycle | FAILED | PASS_LOCAL |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| evidence-and-release | FAILED | PASS_LOCAL |
| legacy-data | NOT_APPLICABLE | NOT_APPLICABLE |
| limits-and-load | FAILED | PASS_LOCAL |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| od07-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION |
| paper-activation | NOT_AUTHORIZED | NOT_AUTHORIZED |
| paper-cuts-folds-labels-and-instructions | FAILED | PASS_LOCAL |
| paper-four-families-dimensions-and-topology | FAILED | PASS_LOCAL |
| paper-history | NOT_SATISFIED | NOT_SATISFIED |
| paper-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION |
| paper-pdf-and-svg-zip | FAILED | PASS_LOCAL |
| paper-persistence-and-security | FAILED | PASS_LOCAL |
| paper-runtime | NOT_SATISFIED | NOT_SATISFIED |
| paper-save-and-canonical-identity | FAILED | PASS_LOCAL |
| paper-sheet-fit-and-estimates | FAILED | PASS_LOCAL |
| password-csrf-and-authorization | FAILED | PASS_LOCAL |
| project-revisions-and-recovery | FAILED | PASS_LOCAL |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| proxy-trust-and-secret-redaction | FAILED | PASS_LOCAL |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| registration-verification-and-reset | FAILED | PASS_LOCAL |
| release | NOT_AUTHORIZED | NOT_AUTHORIZED |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| responsive-and-accessible-workflows | FAILED | PASS_LOCAL |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| schema-and-recovery | FAILED | PASS_LOCAL |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| shared-assistance | NOT_AUTHORIZED | NOT_AUTHORIZED |
| shared-assistance-implementation | NOT_SATISFIED | NOT_SATISFIED |
| shared-workflow | NOT_AUTHORIZED | NOT_AUTHORIZED |
| shared-workflow-implementation | NOT_SATISFIED | NOT_SATISFIED |
| visual-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION |
