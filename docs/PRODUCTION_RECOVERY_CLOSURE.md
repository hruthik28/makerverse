# Production recovery and release authorization

## Decision

Production remains **NO_GO**. The designated Render service remains the target.
No deployment, database changes, provisioning or paid upgrade was performed.
Book and Brick are in scope, Paper is deferred and shared capabilities remain
outside the release.

## Verified observations

At the start of this campaign, main was
`43d24f843cd594bf0eb5cda35e33e42914429e62`. Its six hosted
workflows passed. The existing Render service was active with automatic
deployment disabled. HTTPS root, liveness and readiness returned 200 with
certificate verification. The first readiness request took approximately
15 seconds. Earlier startup logs showed a roughly 54-second boot and a
graceful shutdown. These observations do not establish the exact cause of the
earlier 502/503 responses.

The Supabase project was healthy. Read-only inspection found database
`postgres`, 22 public tables, successful Flyway history through V19 and
the restricted `makerverse_app` role. The production-specific role was absent.
The inspection connection's TLS state does not prove the application's TLS
state. Provider environment listings exposed names only, so the actual
application database, effective role and secret binding remain unverified.
No user data was queried or changed.

The existing service is Git-backed. The protected deployment adapter requires
an image-backed service with a matching repository and automatic deployments
disabled. A transition may itself deploy and requires a proven recovery path.
No such transition was attempted. The repository exposes no configured
candidate-publish or production environment protections in the available
metadata. Do not enable deployment by bypassing these checks.

## Local recovery rehearsal

The previous source commit was available in Git. A local rebuild reached
readiness against a synthetic PostgreSQL database after current migrations
and schema verification. The previous and current migration files were
identical. Disposable project cleanup passed. The rebuilt image is not the
original deployed artifact and this test does not verify production data
restoration, user workflows, privileges or rollback safety. The reproducible
procedure is in [release authorization verification](RELEASE_AUTHORIZATION_VERIFICATION.md).

## Remaining evidence and actions

| Area | Disposition | Next action |
| --- | --- | --- |
| Availability and ingress | PASS_TARGET for observed HTTPS health only | Verify trusted proxy, direct-origin denial, cookies and CSRF on the actual service. Investigate startup timing if failures recur. |
| Runtime database and secrets | BLOCKED_EXTERNAL_EVIDENCE | Obtain secret-safe runtime identity, connection TLS and effective grants; validate production role and independent key custody. |
| Backup and restore | BLOCKED_EXTERNAL_EVIDENCE | Verify provider backup coverage and retention, then restore into an isolated authorized database and verify ownership, revisions and exports. |
| Migration and rollback | PASS_LOCAL for synthetic startup only | Test the actual prior artifact and proposed artifact against the isolated restored data; establish a tested rollback and recovery point. |
| Artifact and deployment | NOT_SATISFIED | Establish protected candidate publication and immutable registry digest; verify an eligible image-backed service transition and rollback before changing the existing service. |
| Authorization | NOT_AUTHORIZED | Configure independently pinned trusted authorities and protected environments through the authorized process. Obtain source-, digest- and service-bound release and migration attestations. |
| SMTP and monitoring | BLOCKED_EXTERNAL_EVIDENCE | Verify real mail delivery and alert routing, including backup failures, through authorized channels. Metrics alone do not establish alert delivery. |
| OD-07 / WP12 | BLOCKED_EXTERNAL_EVIDENCE | Obtain authorized bounded target measurements and an accountable numerical decision. No target load was run. |
| Accessibility and visual | BLOCKED_EXTERNAL_EVIDENCE | Record actual keyboard, screen-reader and build-bound visual review. Automated checks do not establish manual acceptance. |
| Live Book and Brick | NOT_SATISFIED | After all prerequisites and protected deployment, run authenticated Playwright persistence, export, authorization and restart checks with isolated test data. |
| Paper and shared | NOT_AUTHORIZED | Keep Paper disabled and shared capabilities out of scope. Preserve Paper provenance separately. |

The release verifier checks signed scoped records against independently pinned
policies and recomputes the original evaluator. It does not create approvals
or turn deferred gates into passes. The authoritative original release gate
remains unchanged.
