# Rollback recovery campaign

## Baseline and authority

The campaign started at main `b6471d68bb97e92cb1411d8d46820c4b04a53d15`. PRs #38, #39 and #40 were merged. All six main workflows passed. The release evaluator has 43 gates and 60 dependency edges. Its registry and evaluator remain unchanged by this campaign. The original working tree was preserved.

## Target observations

The designated Render service remains free, Git-backed Docker, with automatic deployment off. Its live deployment is `dep-dcnsbv8ae00c73fm28d0` at `95f65f0bbefb419099b7d079649c5c4e2198ad48`. Provider deployment metadata exposes the commit but no immutable image digest. The registry package listing was forbidden to the available integration. Hosted scan artifacts are reports, not deployable images.

A live Playwright browser opened the HTTPS application. Live, ready and aggregate health returned 200. The existing application explicitly describes temporary calculations and disabled saving and exports. The Book and Brick routes displayed sign-in requirements. An unauthenticated project listing returned 401 and CSRF bootstrap returned 200. The inspected response included CSP, content-type, referrer and frame headers. No HSTS header was observed on the HEAD response. The browser console errors were the expected 401 responses. At 390px the page had no horizontal overflow. These observations apply to the existing deployment only. They do not establish authenticated session, CSRF enforcement, trusted ingress or candidate acceptance.

The designated Supabase project is healthy on PostgreSQL 17.12. Administrative inspection found the restricted `makerverse_app` login with effective TEMP and no administrative role attributes. Its effective public table grants were SELECT 20, INSERT 16, UPDATE 10 and DELETE 5. The dedicated production login was not found. Runtime connection identity and client-to-pooler TLS remain unproven. Render environment key names establish presence only. No values were recorded.

Render documents a configuration PATCH and image-backed deploy by digest. The existing guarded adapter has not been executed against this service. Its in-place conversion, registry access and recovery path remain unverified. No production configuration or database changes were made.

## Decisions under delegated authority

- Retain the current production capacity candidates for evaluation. OD-07 cannot be approved from local measurements because its governing record requires representative target capacity and an attributable approval.
- Keep Paper activation gated. The existing OD-PAPER-05 decision requires its named readiness evidence and explicit activation authorization. Keep shared workflows excluded under the existing scoped policy.
- Perform an independent AI visual review of the clean-main local build. The [review and screenshot hashes](evidence/rollback-visual-b6471d6/review.json) record the scope and findings. These are local observations, without physical assistive-technology testing or owner disposition.

## Protected recovery material

The protected local snapshot and DPAPI key still exist. Their controlled restore is recorded separately in the recovery rehearsal. The application-level export excludes Supabase-managed schemas and provider configuration. The original ciphertext SHA-256 is `ceeccce2ffb129ba51210b4dfad9579728090b6a08feb0aba018ff7ea0f08a02`. Do not commit the ciphertext, private key or database contents. Provider-managed backups and PITR remain unavailable on the inspected free plan.

## Release boundary

Production remains NO_GO until the applicable authorization, target security, recovery and acceptance gates pass. No production deployment, paid upgrade or destructive production operation was performed.

The [baseline ledger and dependency graph](evidence/rollback-visual-b6471d6/gate-ledger.json) record all 43 gate statuses and 60 edges at the verified baseline. Reevaluate against the integrated commit using authenticated hosted evidence.

## Recovery compatibility matrix

| Operation | Historical source | Candidate | Read-only forward recovery |
| --- | --- | --- | --- |
| Production-profile saved Book and Brick reads | 404 from profile exclusion | PASS_LOCAL | PASS_LOCAL |
| Candidate create, update and restart | Not supported by historical profile | PASS_LOCAL | Writes rejected with 503 |
| Read both candidate revisions and export | Unverified for historical artifact | PASS_LOCAL | PASS_LOCAL |
| Interrupted deployment recovery | Original artifact unavailable | Candidate writes retained | PASS_LOCAL on clean and restored data |
| Flyway and data integrity | Historical artifact unverified | 19 checksums verified | 19 checksums verified, both revisions retained |

The SCRAM-isolated [clean](evidence/forward-recovery-clean-scram.json) and [populated](evidence/forward-recovery-populated-scram.json) transcripts record unsigned local results, exact source commits and local Docker configuration IDs. The populated run restored the protected actual application snapshot and checked 22 tables. It retained two Book and two Brick revisions after interruption. The snapshot contained no pre-existing projects, so saved-read coverage is limited to candidate-created revisions. Pre-existing project and configuration fingerprints and foreign keys were rechecked after recovery. Earlier TCP-trust transcripts are superseded and are retained as historical evidence. The new profile rejects business mutations while allowing authenticated reads, exports and necessary session/security writes. Cleanup and outbound dispatch jobs are excluded in that profile. This is forward recovery for interruption or write-path failure. It cannot repair a defective shared read path and does not prove historical-artifact rollback.

The [rehearsal](FORWARD_RECOVERY_REHEARSAL.md) can be repeated on a local isolated Docker engine. The [evidence verifier](FORWARD_RECOVERY.md) requires independently pinned rehearsal evidence and protected published image provenance. Its output grants no release authorization. The local configuration IDs cannot substitute for registry manifest digests.

## Backup automation

PR #41 introduced the [protected streaming backup](PROTECTED_DATABASE_RECOVERY.md), which covers a full logical database dump and synthetic isolated restore. It uses a pinned container and recipient, verified TLS and restricted output custody. No recurring production schedule was activated because an authorized credential and independent retention destination have not been established. The earlier application snapshot remains a separate recovery artifact.

## Remaining blockers

Historical rollback remains unproven, and no original deployed image digest is available. Published recovery and candidate digests, independently trusted rehearsal custody, protected release environments and scoped authorization remain unavailable. The Render transition, runtime database role and client TLS, target migration, trusted ingress, authenticated security and cursor checks, SMTP and alert delivery, representative target capacity and build-bound authorization remain unverified. Local visual review does not resolve the owner visual gate. OD-07 requires representative target measurements and attributable approval. Paper remains disabled and shared workflows remain excluded.

Production remains NO_GO. The release evaluator and its mandatory gates were not weakened. PR #41 advanced main to `10acd712905b4d911c940bd98b6cd0f7c59e13ed` during the campaign. Its protected streaming backup is retained in preference to a duplicate exporter.
