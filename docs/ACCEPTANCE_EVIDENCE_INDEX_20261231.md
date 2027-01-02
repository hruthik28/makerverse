# Acceptance evidence index — 2026-12-31

## Completion follow-up — 2027-01-01

The [completion record](evidence/acceptance-completion-20270101.json) covers
focused Book history tests, read-only provider observations and the recovered
Paper snapshot. Verify the [SHA-256 manifest](evidence/acceptance-completion-20270101.sha256).
The [provenance record](closure/PAPER_PROVENANCE_RECOVERY_20270101.md) retains
the distinction between matching bytes and original execution custody.

## Local closure follow-up — 2027-01-01

The [execution pack](closure/ACCEPTANCE_EXECUTION_PACK_20270101.md) contains
the guarded database procedures and controlled email observation steps. The
[verification record](evidence/acceptance-closure-20270101.json) distinguishes
local tests from anonymous browser observations of the unchanged deployment.
The [hash manifest](evidence/acceptance-closure-20270101.sha256) covers this
record and execution pack. Hosted writes and external approvals remain pending.

## Acceptance integration follow-up — 2027-01-01

The follow-up adds separately authorized Book/Brick route registration and a guarded Brick client. The profile remains off in the hosted environment. The [authority handoff](closure/NEXT_ACCEPTANCE_AUTHORITY_HANDOFF.md) records the decisions and stop conditions. The [deployment observation](evidence/acceptance-deployment-20270101.json) distinguishes deployed code from authorized runtime behavior. Historical observations below retain their original scope.

## Pre-authorization verification — 2027-01-01

The [new observation](evidence/acceptance-preauth-20270101.json) and [browser capture](evidence/acceptance-preauth-browser-20270101.png) are sealed by the [SHA-256 manifest](evidence/acceptance-preauth-20270101.sha256). The tested local implementation adds an internal fenced Brick mutation boundary. It is not wired to hosted routes. The live service still runs the previously deployed commit. Anonymous browser checks recovered from an initial Render loading 503 to root and readiness 200, with protected endpoints 401. No hosted writes or messages were sent. See the [owner handoff](closure/FINAL_ACCEPTANCE_OWNER_HANDOFF.md) for decisions and stop conditions.

Production remains **NO_GO**. No Paper runtime activation or production change is authorized. This index records local work and observations separately from hosted acceptance.

## Final blocker verification

The [final observation](evidence/final-blocker-verification-20261231.json) and [browser capture](evidence/hosted-final-blocker-browser-20261231.png) identify the live acceptance candidate and read-only results. The existing JDBC socket had a peer certificate with `verify-full` configured. The database-facing leg still reported no TLS. [Supabase explains](https://supabase.com/kb/troubleshooting/pg-stat-ssl-shows-ssl-false-when-connecting-via-the-connection-pooler-59edc3) that pooler upstream connections can be plaintext when project SSL enforcement is off. The authenticated acceptance project dashboard showed the SSL enforcement switch off. Changing it disconnects clients and requires a custodian-approved window.

The Mailjet sender API returned ACTIVE with the configured credentials. No new mail was sent and mailbox receipt remains unverified. The clock remains FENCED. See the [provisioning handoff](closure/ACCEPTANCE_CLOCK_AND_PERSISTENCE_HANDOFF_20261231.md) for the required authority and scoped hosted tests. The [new hash manifest](evidence/final-blocker-20261231.sha256) seals the observation and browser capture.

## Evidence

| Record | Scope |
|---|---|
| [OD-07 owner approval](closure/OD07_OWNER_APPROVAL_20261229.md) | Owner approved numerical policy values. Target capacity and release approval remain outstanding. |
| [Mailjet staging](evidence/mailjet-acceptance-staging-20261230.json) | Historical Free plan and individual sender confirmation. |
| [Mailjet registration](evidence/mailjet-hosted-registration-20261230.json) | Historical provider delivery status for one controlled registration. Link redemption and password reset were not verified. |
| [Readiness screenshot](evidence/acceptance-readiness-502-20261231.png) | Playwright observation of HTTP 502 on the acceptance readiness endpoint. |
| [Book binding](evidence/local-book-binding-20261231.png) | Local Playwright screenshot using mocked API responses. |
| [Paper preview](evidence/local-paper-preview-20261231.png) | Local Playwright screenshot of the read-only preview. |
| [Local regression](evidence/acceptance-local-regression-20261231.json) | Disposable PostgreSQL, browser, build and CI tooling results. Browser coverage includes explicitly mocked UI checks. |
| [Hosted verification](evidence/hosted-acceptance-20261231.json) | Live deployment identity, anonymous Playwright checks, database observations and limitations. |
| [Hosted Book sign-in](evidence/hosted-book-signin-20261231.png) | Anonymous Book route requires an account. |
| [Hosted Paper preview](evidence/hosted-paper-preview-20261231.png) | Public read-only Paper preview. |
| [Evidence hashes](evidence/acceptance-workflow-20261231.sha256) | SHA-256 of the retained files listed in the manifest. |

## Hosted observations

The earlier deployment `dep-dcq9h8flot8c73fk2iqg` for `3174728c751351073b0c02fd7f183d512fe6032d` returned 502 in the initial unauthenticated Playwright check. Render subsequently deployed commit `6d49e2246ba3211c108aa4644b44f4468424ae39` as `dep-dcr5a4mgekts738s93l0`. The live root, health and readiness now respond successfully. Anonymous session and protected endpoint checks returned 401. Guest browsing and the read-only Paper preview loaded. The Book route requested sign-in. No new hosted account, reset, export, or isolation journey was verified in this run.

Read-only Supabase inspection of `hdvnatsdjsfchpffsyul` found 21 successful versioned migrations, a restricted `makerverse_acceptance_app` login with inherited `makerverse_app` privileges, no owned public tables and no public-table TRUNCATE privilege. After deployment, ten runtime sessions were visible. PostgreSQL reported no TLS on those visible connections. The application started with the production and acceptance profiles, and the production validator requires `sslmode=verify-full`. The client-to-pooler handshake was not independently captured. The clock remained FENCED with no lineage or epoch. No manual database writes or credential changes were made during hosted inspection.

Mailjet currently publishes a Free allowance of 200 messages per day and 6,000 per month. Historical sender and delivery observations are linked above. No new email was sent during this run.

## Local verification

The disposable PostgreSQL backend suite passed 312/312, frontend unit tests 24/24, and the final Playwright suite 41/41. The frontend production build and full application container build passed. CI tooling ran 190 tests with four skips and no failures. Disposable backup and cross-cluster failure-path checks passed 15 and 11 scenarios respectively, followed by restore verification. Browser harness rate limits apply only to the isolated test stack. No hosted runtime flags were changed.

## Gate disposition

- OR-05 remains open. Target cursor security, clock and isolation evidence are incomplete.
- OR-08 remains open. Target resource, deployment and recovery evidence are incomplete.
- OD-PAPER-05 remains unsatisfied. Paper stays read-only in the acceptance UI.
- Shared assistance and conflict review have local client implementations. Shared deletion, cross-studio recovery contracts and hosted acceptance remain unverified.
- Book and Brick persistence controllers remain restricted to the disposable profile. The acceptance database clock has no provisioned lineage or epoch. Hosted writes and restore cannot be verified until the applicable scope and clock authority are approved and provisioned. The default hosted dashboard still labels its sample projects as prototype content.

## Dashboard deployment follow-up — 2027-01-01

[Live observation](evidence/acceptance-deployment-followup-20270101.json), [dashboard screenshot](evidence/acceptance-dashboard-live-20270101.png) and [SHA-256 manifest](evidence/acceptance-deployment-followup-20270101.sha256) bind the anonymous browser check to the deployed acceptance commit. Focused Book browser tests passed locally. Hosted authenticated persistence and target approvals remain pending.

## Hosted closure follow-up — 2027-01-01

[Observation](evidence/hosted-closure-20270101.json) and [SHA-256](evidence/hosted-closure-20270101.sha256) record deployment dep-dcrq0n8m7kps73a8gsag. The dashboard SSL switch is off. The application logged a verified client TLS peer and PostgreSQL-facing TLS false. The zero-session statistics snapshot cannot establish runtime TLS. The new write guard requires both legs and matching role, primary and clock before startup. No hosted writes or approvals were performed.

## Redacted topology observation — 2027-01-01

[Live topology](evidence/hosted-topology-20270101.json) and [hash](evidence/hosted-topology-20270101.sha256) identify a shared session-pooler endpoint. The configured port does not prove session affinity. The client TLS peer was present and verify-full configured, while PostgreSQL-facing TLS was false. [Supabase explains this behavior](https://supabase.com/kb/troubleshooting/pg_stat_ssl-shows-ssl-false-when-connecting-via-the-connection-pooler-59edc3). SSL enforcement remains off and requires custodian authorization.

## TLS and recovery critical path - 2027-01-02

[Observation and test results](evidence/tls-recovery-critical-20270102/observation.json), [gate evaluation](evidence/tls-recovery-critical-20270102/evaluation.json) and [SHA-256 manifest](evidence/tls-recovery-critical-20270102/manifest.json). The live PostgreSQL-facing leg reported plaintext; the historical application log reported a peer certificate with verify-full configured. No custodian authorization was authenticated, and no hosted change or recovery was executed.

## Clock fence recovery follow-up - 2027-01-02

[Source-bound regression](evidence/clock-fence-recovery-20270102/regression-run.json), [read-only observations](evidence/clock-fence-recovery-20270102/observation.json), [gate evaluation](evidence/clock-fence-recovery-20270102/evaluation/evaluation.json) and [SHA-256 manifest](evidence/clock-fence-recovery-20270102/manifest.json). Hosted TLS and authority gates remain blocked.

## Studio recovery and gate reconciliation - 2027-01-02

[Evidence manifest](evidence/shared-recovery-gates-20270102/manifest.json) and
[gate comparison](evidence/shared-recovery-gates-20270102/gate-comparison.json)
bind the local regression to the updated implementation. All 43 statuses match
the previous published evaluation. Owner and target evidence remain pending.

## Remaining gate work - 2027-01-02

[Source-bound local evidence](evidence/remaining-gates-20270102/manifest.json)
and [gate comparison](evidence/remaining-gates-20270102/gate-comparison.json)
record the latest integrated regression. No target or owner approvals were inferred.

## Final local gap closure - 2027-01-02

[Manifest](evidence/final-local-gaps-20270102/manifest.json) and
[remaining gate predicates](evidence/final-local-gaps-20270102/remaining-gates.json)
record the current source-bound results. External approvals remain outstanding.
