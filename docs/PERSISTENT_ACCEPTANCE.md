# Persistent acceptance environment

## Scope and current state

The `persistent-acceptance` profile enables authenticated Book and Brick
calculations, revision persistence, listing and saved exports. Paper and shared
capabilities remain disabled. The default production image retains its existing
behavior. The acceptance UI is an explicit build option.

The existing Render service and database have not been changed. Its deployed
source is `95f65f0bbefb419099b7d079649c5c4e2198ad48`. The reviewed main baseline
is `757b330036bdb47ec3066a43c63ca1ad8fe5c475`. The deployed image digest,
database resource identity, exclusive ownership and recoverable backup remain
unverified. Public readiness does not establish these properties.

## Configuration

Use an independently verified dedicated PostgreSQL database named
`makerverse_acceptance`. Configure `MAKERVERSE_DATABASE_URL` with a JDBC
PostgreSQL URL using `sslmode=verify-full` and the appropriate trusted CA.
Set `MAKERVERSE_DATABASE_USER` to the dedicated acceptance login and inject
`MAKERVERSE_DATABASE_PASSWORD` through the provider's secret store.
Set `MAKERVERSE_ACCEPTANCE_DATABASE_HOST`,
`MAKERVERSE_ACCEPTANCE_DATABASE_PORT`,
`MAKERVERSE_ACCEPTANCE_DATABASE_NAME` and
`MAKERVERSE_ACCEPTANCE_DATABASE_ROLE` to the independently verified expected
endpoint and identity. These checks cannot establish resource ownership or
backup availability by themselves.

The login must inherit only `makerverse_app`, a restricted NOLOGIN role.
It must not have administrative privileges or membership in other roles.
Use a separate migration identity, `makerverse_migrator`, and distinct
credentials for every environment. Do not reuse production credentials.
The application rejects combined profiles, automatic migrations, enabled Paper,
unexpected database identities and excessive role membership.
It also rejects database or object ownership, direct login ACLs, excess
effective table and sequence privileges, grant options and unapproved
security-definer functions. The check uses PostgreSQL 17 privilege metadata.
It does not establish provider resource isolation or backup custody.

Set `SPRING_PROFILES_ACTIVE=persistent-acceptance` and build with
`--build-arg MAKERVERSE_PERSISTENT_ACCEPTANCE_UI=true`. Configure the HTTPS
origin in `MAKERVERSE_APP_ORIGIN` and `MAKERVERSE_PUBLIC_ORIGIN`.
Configure environment-specific CSRF, outbox, rate-limit and cursor keys,
their identifiers, cursor key creation time, and the independently provisioned
database clock lineage and epoch. Configure the approved TLS SMTP service and
email sender. See `application.yml` for the variable names. Never commit values
or include them in logs. Cursor keys must be current and rotated under the
existing policy. Clock authority requires its own approved provisioning and
custody process.

## Database preparation and recovery

First verify the provider resource, host, database name, role ownership,
isolation, persistence, retention and restore permissions through authorized
provider metadata. Obtain a backup before changing any existing database.
Never run this procedure against an unidentified database.

For a newly verified dedicated database, the provider administrator creates
the restricted canonical roles and separate acceptance login using the
provider's secure credential mechanism. The login inherits `makerverse_app`
only. The guarded `ops/acceptance/reconcile_persistent_roles.sql` applies the
existing privilege model to the named database. It requires an administrator
connection and the explicit psql variable `confirm_database=makerverse_acceptance`.
Run it with `ON_ERROR_STOP` before and after migrations. Review its changes
against the provider's role model before execution. It changes grants and is
intended only for the verified dedicated database.

Run the existing Flyway migration runner once with the separate migration
identity and `--spring.main.web-application-type=none --makerverse.migrations.run=true`.
Use the same verified TLS endpoint. The normal application profile never runs
migrations. Verify migration history and schema privileges with the existing
PostgreSQL checks. Provision the clock through the authorized clock process
after verifying the lineage. The disposable clock script is restricted to
local testing and must not be used to assert target authority.

Capture a provider-supported backup and its integrity metadata. Restore it
into a separate isolated database and verify schema, privileges and data.
Record actual recovery time and data recovery point. Retain the previous
artifact and configuration identity and rehearse application rollback against
the restored copy. Never restore over live data. Stop if migrations are
incompatible with the previous application or recovery cannot be demonstrated.

## Local verification

Run `python -B ops/acceptance/verify_persistent_profile.py --local-desktop`
with Docker Desktop and the frontend dependencies and Chromium installed.
The GitHub-hosted workflow uses `--github`. The script builds a unique local
image, creates disposable TLS PostgreSQL resources, provisions test-only
identities and clock state, exercises authenticated browser saves and exports,
restarts the application, checks reopening and ownership denial, and removes
its resources. It does not contact Render. Test accounts are activated directly
in the disposable database, so this test does not establish real SMTP delivery.

Pass `--screenshots` to retain synthetic project-list, Book and Brick screenshots
and build identity in an ignored local directory. The test also checks these
views with the existing automated accessibility rules. A reviewer should use
the [manual protocol](GO_ACCESSIBILITY_PROTOCOL.md) to check keyboard navigation,
focus order, screen-reader announcements, zoom and device behavior on the
identified build. Record findings and the separate visual decision through the
existing intake. Automated checks and screenshots do not establish manual
approval.

## Separate gates

The four Paper geometry families, topology, markings, tabs, layout,
instructions, private persistence and exports have local software evidence in
the [Paper crosswalk](PAPER_LOCAL_ACCEPTANCE.md). The
[provenance reconciliation](V1_PAPER_PROVENANCE_RECONCILIATION.md) retains the
unresolved historical execution custody and registry discrepancy. This profile
does not activate Paper or shared capabilities. OD-PAPER-05 remains unsatisfied.

The [capacity runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md) and
[resource policy](PRODUCTION_RESOURCE_POLICY.md) define the proposed target
workload and approval boundary. No target workload or resource collection is
authorized by this profile. OD-07 and WP12 remain blocked and unaccepted.
Target security, recovery, manual accessibility, visual acceptance and release
authorization remain outstanding. Production remains NO_GO.

## Deployment and rollback

Record the candidate image digest, source SHA, build options, migration
versions and independently verified environment identity. Deploy only after
the isolation and recovery checks pass. Verify readiness, then run authenticated
Playwright workflows using disposable accounts and test projects. Restart via
the provider's supported mechanism and verify the saved revisions again.
Check a second account cannot read or export them.

If deployment fails, stop traffic to the candidate and restore the previously
verified application artifact and configuration. Check schema compatibility
before restarting. For data recovery, restore to a separate verified database
and obtain authorization for any cutover. A source rebuild alone does not
establish equivalence to the previously deployed image.

## Divergence

The deployed branch and main diverged from
`a32abb41a8e45e9471555ea0f2c638424b8942ce`. The deployed branch added a
bounded hosted calculation UI and Supabase TLS configuration. Main integrated
the evidence hardening and Brick export fix, and retained disposable runtime
gates. Migration files are identical between the two tips. The acceptance
profile provides the separately guarded persistence path without merging the
deployed branch or changing historical migrations.

| Commit | Effect and deployment implications |
| --- | --- |
| `5c0f7ef` | Hardened resource and deployment evidence checks and workflows. No runtime database changes. |
| `440ed9e` | Added hosted Docker TLS certificate and build configuration. No schema changes. |
| `40ded92` | Integrated PR 29, including evidence verification. |
| `598647c` | Accepted a restricted Supabase pooler identity in production validation. |
| `37443ed` | Reported invalid setting names without values. |
| `84e1587` | Added hosted Book/Brick calculation routes and UI. No durable save or export activation. |
| `95f65f0` | Clarified temporary calculation limitations. |
| `1d0bdc3` | Fixed Brick revision comparison and browser download timing. No migration changes. |
| `4f70ed3` | Corrected the historical identity used by a regression test. |
| `0746b08` | Bound retained snapshot validation to its recorded identity. |
| `95a3e8a` | Validated imported receipts with their committed historical tools. |
| `2908b5a` | Reported verified source drift in monitor mode without promoting gates. |
| `757b330` | Integrated PR 30. |

## Divergent commit file inventory
Paths below are the files changed by each non-merge commit. Merge commits incorporate the listed work. Both branches retain their original history.

### `5c0f7efe626d4eb23543e52c9facb9a36286ef0c`
- `.github/workflows/deploy.yml`
- `.github/workflows/readiness-preparation.yml`
- `docs/FIVE_WORKSTREAM_CLOSURE_REVIEW.md`
- `docs/GO_DEPLOYMENT_RUNBOOK.md`
- `docs/OD_07_TARGET_CAPACITY_RUNBOOK.md`
- `docs/PROJECT_STATUS.md`
- `ops/ci/test_candidate_evidence.py`
- `ops/ci/test_verify_wp14_candidate.py`
- `ops/ci/verify_wp14_candidate.py`
- `ops/closure-resource/test_validate.py`
- `ops/closure-resource/validate.py`
- `ops/postgres/test_verify_migrations.py`
- `ops/postgres/verify-migrations.sql`
- `ops/readiness/evaluate_resource_limits.py`
- `ops/readiness/target_submission.py`
- `ops/readiness/test_resource_limits.py`

### `440ed9ef0f0701c8b7fab9f3f854de42eabadf67`
- `.dockerignore`
- `Dockerfile`
- `ops/acceptance/supabase-root-2021.crt`

### `40ded92b120c7e2a6cbfd618be461a782b878086`
Merge commit.

### `598647c362b85e55ed954969817a493b4a62445c`
- `backend/src/main/java/com/makerverse/platform/security/ProductionConfigurationValidator.java`
- `backend/src/test/java/com/makerverse/platform/security/ProductionConfigurationValidatorTest.java`

### `37443ed399bf6122df9661e73883e21c7f88ffe3`
- `backend/src/main/java/com/makerverse/platform/security/ProductionConfigurationValidator.java`
- `backend/src/test/java/com/makerverse/platform/security/ProductionConfigurationValidatorTest.java`

### `84e1587c847fd0465d2258ff0b143a7057e4d287`
- `Dockerfile`
- `backend/src/main/java/com/makerverse/platform/book/BookCalculationController.java`
- `backend/src/main/java/com/makerverse/platform/brick/BrickCalculationController.java`
- `frontend/src/App.tsx`
- `frontend/src/HostedWorkspace.tsx`
- `frontend/src/studios/book/BookCalculationPage.tsx`
- `frontend/src/studios/brick/BrickCalculationPage.tsx`
- `frontend/src/styles.css`
- `frontend/src/vite-env.d.ts`
- `frontend/vite.config.ts`

### `95f65f0bbefb419099b7d079649c5c4e2198ad48`
- `frontend/src/studios/book/BookCalculationPage.tsx`
- `frontend/src/studios/brick/BrickCalculationPage.tsx`

### `1d0bdc3559afe1bb1953addd96f06e43c102dd73`
- `backend/src/main/java/com/makerverse/platform/brick/BrickProjectPersistence.java`
- `backend/src/test/java/com/makerverse/platform/brick/BrickCalculationPostgresHttpIntegrationTest.java`
- `docs/PROJECT_STATUS.md`
- `frontend/src/studios/brick/BrickRevisionViewPanel.tsx`

### `4f70ed3a1a305bf4cf01d2671f0cd0357c85c523`
- `ops/external-acceptance/test_external_acceptance.py`

### `0746b08aeec1863e33ce761a713d60fe217e51e2`
- `ops/external-acceptance/control_center.py`

### `95a3e8afae36030282dd084aa76f15c4facb6db7`
- `ops/external-acceptance/control_center.py`

### `2908b5a7bbc6b09cd37a377e0ab0e5b420bab526`
- `ops/external-acceptance/control_center.py`

### `757b330036bdb47ec3066a43c63ca1ad8fe5c475`
Merge commit.
