# Owner provider reconciliation

## Evidence collected 2026-12-28 UTC

These are read-only provider observations for the designated acceptance environment.
They do not establish candidate deployment or end-to-end product acceptance.

### Render

- Service `srv-dcnrkh0ae00c73fk19hg` is `makerverse-acceptance-tls` at
  [the acceptance URL](https://makerverse-acceptance-tls.onrender.com).
- The service API reported one free Docker web service in Singapore, Git repository
  `hruthik28/makerverse`, branch `codex/acceptance-render-tls`, automatic deployment off,
  health path `/api/v1/health/ready`.
- The deployment listing reported live deployment `dep-dcnsbv8ae00c73fm28d0`,
  source commit `95f65f0bbefb419099b7d079649c5c4e2198ad48`. The previous
  deactivated deployment was `84e1587c847fd0465d2258ff0b143a7057e4d287`.
  These are provider source identities, not verified immutable image digests.
- The service configuration is Git-backed. No deployment, configuration change,
  rollback, paid upgrade or replacement service was requested or performed.
- Public browser observations must be recorded separately. A healthy response
  does not prove authentication, persistence, exports, or shared workflow acceptance.

### Supabase

- Project `bnxhamosvkvttubtghut` reported `ACTIVE_HEALTHY`, PostgreSQL 17,
  host `db.bnxhamosvkvttubtghut.supabase.co`.
- Read-only SQL found the Flyway history table, 19 successful entries, zero
  failed entries and latest numeric version 19. The Supabase migration-list
  endpoint returned an empty list. Flyway history and provider migration history
  are distinct records. No migration was applied.
- The `makerverse_app` database role has no superuser, create-database,
  create-role, replication, bypass-RLS or public-schema create privilege.
  Catalog inspection counted 22 public tables, with 20 selectable, 16 insertable,
  10 updatable, 5 deletable and zero truncatable for that role.
- The role had zero visible sessions in the sampled query. The SQL connector
  used an administrative connection. Neither the role catalog nor TLS on that
  connection establishes the actual Render process's role or client TLS.
  The authenticated runtime diagnostic must be exercised on the deployed
  candidate before those requirements can pass.
- No production rows were exported or modified. A complete source-bound
  backup, isolated restore, migration compatibility and rollback rehearsal
  remain separate requirements.

### Linear

- The connected workspace returned team MAKERVERSE (`MAK`). Listing all issues
  including archived issues returned one issue, `MAK-1`, titled
  “Get familiar with Linear”, in Todo. No MAKERVERSE defect report was returned.
- A title search for MAKERVERSE returned zero results. An unsupported filter
  was rejected by the connector, then the supported filter succeeded.
  No issue was created or updated. Read access is verified; write permission
  and workflow transitions remain untested.

## Acceptance boundary

The owner decision includes Paper, Shared Assistance and Shared Workflow.
Their implementation and security tests must establish acceptance independently
of these provider observations. The 25-user target requires realistic authenticated
save, retrieve, generation and export operations with isolation and resource
measurements. Existing acceptance deployment identity differs from the candidate.
Do not report a target capacity pass until the actual candidate and authorized
test environment support those operations.
# Browser observation

Playwright reached the designated Render service. A navigation initially
returned 502. A subsequent readiness fetch returned HTTP 200 with
`{"status":"ready"}`, `X-Content-Type-Options: nosniff` and no visible
`Strict-Transport-Security` response header. This verifies only the observed
public response. Authenticated persistence, shared operations, exports and
candidate acceptance remain unverified on the deployed revision.
