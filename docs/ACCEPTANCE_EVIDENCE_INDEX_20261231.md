# Acceptance evidence index — 2026-12-31

Production remains **NO_GO**. No Paper runtime activation or production change is authorized. This index records local work and observations separately from hosted acceptance.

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
| [Evidence hashes](evidence/acceptance-workflow-20261231.sha256) | SHA-256 of the retained files listed in the manifest. |

## Hosted observations

The Render acceptance service `srv-dcnrkh0ae00c73fk19hg` reports deployment `dep-dcq9h8flot8c73fk2iqg` for commit `3174728c751351073b0c02fd7f183d512fe6032d`. On 2026-12-31, unauthenticated Playwright navigation to its root and readiness endpoint returned 502. No new hosted account, reset, export, or isolation journey was verified in this run.

Read-only Supabase inspection of `hdvnatsdjsfchpffsyul` found 21 successful versioned migrations, a restricted `makerverse_acceptance_app` login with inherited `makerverse_app` privileges, no owned public tables and no public-table TRUNCATE privilege. No active runtime sessions were visible at inspection time, so current application TLS and transaction behavior remain unverified. The database clock remained fenced. No database writes or credential changes were made.

Mailjet currently publishes a Free allowance of 200 messages per day and 6,000 per month. Historical sender and delivery observations are linked above. No new email was sent during this run.

## Local verification

The disposable PostgreSQL backend suite passed 312/312, frontend unit tests 24/24, and the final Playwright suite 41/41. The frontend production build and full application container build passed. CI tooling ran 190 tests with four skips and no failures. Disposable backup and cross-cluster failure-path checks passed 15 and 11 scenarios respectively, followed by restore verification. Browser harness rate limits apply only to the isolated test stack. No hosted runtime flags were changed.

## Gate disposition

- OR-05 remains open. Target cursor security, clock and isolation evidence are incomplete.
- OR-08 remains open. Target resource, deployment and recovery evidence are incomplete.
- OD-PAPER-05 remains unsatisfied. Paper stays read-only in the acceptance UI.
- Shared assistance and conflict review have local client implementations. Shared deletion, cross-studio recovery contracts and hosted acceptance remain unverified.
