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
