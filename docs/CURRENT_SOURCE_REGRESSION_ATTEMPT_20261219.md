# Current-source regression attempt

The subsequent [remediation campaign](CURRENT_SOURCE_REMEDIATION_20261219.md) passed local verification. This report and the failed package remain historical records.

**Evidence run INVALID. Release remains BLOCKED.** The canonical local campaign returned exit 1. Source and automation identities matched before and after. The regression failed in Playwright, so the repository refused to prepare current local evidence. No gates were promoted.

## Execution

The command was `pwsh -NoProfile -File ops/readiness/Invoke-V1Acceptance.ps1`. It invoked `Invoke-CrossStudioRegression.ps1 -OperationalProbes`, which ran `frontend/scripts/test-e2e.ps1 -OperationalProbes` once. The run lasted from 14:25:27 to 14:33:54 UTC. No application, test or evaluator source was changed during the run.

The [canonical attempt](evidence/operational-readiness-9f56a9c1137e4c9b85efe2687f3754ea/) contains the complete regression log, stage logs, environment record and cleanup report. Its manifest SHA-256 is `308bc422d77c4392d5bd3c40ae6ee40d2ffcedbdc3e10015b6543354e0f4a40b`. The repository evidence verifier returned exit 1. Byte inventory verification passed for 15 artifacts. The package is an invalid attempt and cannot serve as accepted regression evidence.

| Check | Result |
| --- | --- |
| Backend and PostgreSQL | 298 passed, 0 failures, errors or skips |
| Playwright | 22 passed, 5 failed, exit 1 |
| Frontend units | 13 passed across 4 files, exit 0 |
| TypeScript and Vite build | Exit 0 |
| Flyway | 19 migrations validated and repeat migration checked |
| Backup and cross-cluster failure paths | 14 and 11 scenarios passed |
| Operational probes | Health, database interruption/recovery, connection limit, slow query, pool exhaustion/recovery and bounded memory observations recorded |
| Resource measurements | Stage exit 0 |
| Readiness unit tests | 36 passed, exit 0 |
| Closure checks | Exit 1, visual-index check failed; remaining checks including units and build passed |
| Visual capture and operations validation | Both exit 1 because the regression run failed |
| Evidence preparation | Exit 1, complete current regression required |
| Docker cleanup | Exit 0, owned containers, volumes, networks and images all zero |

The closure runner stores output hashes and summaries for its subprocesses. Full subprocess output is not retained for the unit and build checks. The regression log is retained in full.

## Failures and next actions

Five browser error contexts showed the registration rate-limit message. The client maps HTTP 429 to that message. The tests share the disposable source address, and the default source bucket permits 30 attempts per minute. The exact counter was not captured. Investigate fixture isolation and scheduling in a separately authorized correction, preserving the production limiter and all assertions.

The visual verifier rejected `workflow-keyboard` because the current hash of `frontend/tests/prototype.spec.ts` differs from the hash in the current review index. Reconcile the current index against the reviewed source with provenance and preserve the historical index. The visual owner disposition remains pending.

The operational validator also requires the literal `20 passed` in its log. The current suite contains 27 tests. That check was not reached because the run failed earlier. Review count handling separately without relaxing the required test inventory or operational probes.

## Source stability

Before and after source identity `source-set-sha256:31c08feff52bc4a681453d22641c652bb588970b5f26517e39ee3562cbc055c2`. All 262 source files matched. Automation identity also matched before and after.

## Gate comparison

The new evidence could not be registered. The default evaluator was rerun after the failed attempt and returned FAILED, exit 1. The comparison below uses the prior registered preflight and the new default preflight. There are no legitimate local gate transitions.

| Gate | Before | After |
| --- | --- | --- |
| book-binding-cover-and-fit | FAILED | FAILED |
| book-saved-revision-and-exports | FAILED | FAILED |
| book-sizes-page-counts-and-signatures | FAILED | FAILED |
| brick-catalogue-placements-and-connection-rules | FAILED | FAILED |
| brick-inventory-instructions-and-preview | FAILED | FAILED |
| brick-saved-identity-history-and-exports | FAILED | FAILED |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| cursor-and-key-lifecycle | FAILED | FAILED |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| evidence-and-release | FAILED | FAILED |
| legacy-data | NOT_APPLICABLE | NOT_APPLICABLE |
| limits-and-load | FAILED | FAILED |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| od07-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION |
| paper-activation | NOT_AUTHORIZED | NOT_AUTHORIZED |
| paper-cuts-folds-labels-and-instructions | FAILED | FAILED |
| paper-four-families-dimensions-and-topology | FAILED | FAILED |
| paper-history | NOT_SATISFIED | NOT_SATISFIED |
| paper-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION |
| paper-pdf-and-svg-zip | FAILED | FAILED |
| paper-persistence-and-security | FAILED | FAILED |
| paper-runtime | NOT_SATISFIED | NOT_SATISFIED |
| paper-save-and-canonical-identity | FAILED | FAILED |
| paper-sheet-fit-and-estimates | FAILED | FAILED |
| password-csrf-and-authorization | FAILED | FAILED |
| project-revisions-and-recovery | FAILED | FAILED |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| proxy-trust-and-secret-redaction | FAILED | FAILED |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| registration-verification-and-reset | FAILED | FAILED |
| release | NOT_AUTHORIZED | NOT_AUTHORIZED |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| responsive-and-accessible-workflows | FAILED | FAILED |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| schema-and-recovery | FAILED | FAILED |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE |
| shared-assistance | NOT_AUTHORIZED | NOT_AUTHORIZED |
| shared-assistance-implementation | NOT_SATISFIED | NOT_SATISFIED |
| shared-workflow | NOT_AUTHORIZED | NOT_AUTHORIZED |
| shared-workflow-implementation | NOT_SATISFIED | NOT_SATISFIED |
| visual-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION |

The 21 local gates still fail source applicability. Ten external-evidence gates, three owner-decision gates, four authorization gates, four unsatisfied gates and one not-applicable gate retain their dispositions. The existing 18 external requests remain unchanged. No target connection, deployment, release, Paper runtime activation or Git operation occurred.

## Evidence

The [failure package](current-source-regression-failure-20261219T143555Z/manifest.json) preserves the run metadata, source inventory, comparison, verifier failures and references. The canonical package remains invalid. A new successful campaign requires separate authorization after the identified issues are resolved.
