# MAKERVERSE V1 final unblocking report

## Outcome

Local verification passed for the current source. Release remains **BLOCKED**. The [completion matrix](V1_FINAL_COMPLETION_MATRIX.md) lists all 43 gate dispositions, the outstanding actions, dependencies, responsible roles and all 18 request states. No external submission or owner decision was accepted. Paper runtime activation and production release remain unauthorized.

## Evidence identity

The [canonical manifest](evidence/operational-readiness-1f5ac00ac3b44eacb1f12c391d959115/manifest.json) has SHA-256 `11c2bfcc6a90259eddec9607e0744427054c688375c0551ac9660f78a797e58e`. Independent verification passed for 103 artifacts and seven campaign stages.

- Source identity `source-set-sha256:5f8a6a15e91300b45668f8fd333bd83123565835105345b3fabb05e3c4f134fd`
- Automation identity `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`
- The source and automation identities match before and after the campaign.
- [Closure watch](evidence/closure-watch-20261219T171657Z-603e46e7698b41938ef0b0d83f9557e7/manifest.json) SHA-256 `ed8f02990254354365ecafd7cdd611a4150d68b21a0222465e110d0fb52a1c3e`. Independent verification passed for 25 artifacts and 43 gates.

The watch found zero submitted bundles, zero manual accessibility submissions and zero candidate signed local records. It recorded zero gate transitions. All nine focused procedure checks passed. The [current intake register](closure/v1-current-intake-register.json) and [follow-up report](closure/v1-current-followup-report.json) preserve the 18 outstanding requests. No sends, contact dates or deadlines were recorded.

## Engineering work and defects

An overlapping frontend CSRF bootstrap could issue two anonymous requests and cache a token inconsistent with the browser cookie. `authClient.ts` now shares the pending bootstrap and rejects results invalidated by a later session change. Two focused tests cover the race and invalidation. The original concurrent test failed before the fix.

The first campaign passed the application regression but failed the historical visual verifier because its source identity was pinned to an older source set. A current-source verifier now checks the preserved historical review and separately requires the current browser capture inventory. A subsequent attempt exposed a missing check inventory export, which was corrected and checked against the recorded results. Both failed attempts remain in their own evidence directories. The final campaign reused the successful, unchanged-source browser regression and reran the remaining stages.

The intake and follow-up tools previously selected the older canonical source. They now use an explicitly pinned current baseline while retaining historical pins. The watch seals the intake tool snapshots and identity. Escalation drafts require recorded sends and remain unsent. The [operations guide](closure/V1_CURRENT_BASELINE_OPERATIONS.md) describes the workflow.

## Verification results

The [regression log](evidence/operational-readiness-1f5ac00ac3b44eacb1f12c391d959115/regression.log) records 299 backend tests with zero failures, errors or skips, 28 passing live Playwright tests, and real PostgreSQL and Flyway verification. The [focused report](evidence/operational-readiness-1f5ac00ac3b44eacb1f12c391d959115/validator-report.json) records 15 passing frontend unit tests, a successful frontend build and the full focused check inventory. The intake suite ran 31 tests with one skip because symlink creation was unavailable on this host.

The browser covered account lifecycle, Book calculations and exports, Brick save and reopen, disposable Paper HTTP integration, concurrent edits, revoked-session recovery, keyboard focus, tablet touch, responsive layouts and native 200% and 400% zoom. Automated axe checks and 79 captured visual states are recorded. Manual screen-reader evaluation, physical-device testing and owner visual acceptance remain outstanding. Formal WCAG conformance is not established.

The [operational probes](evidence/operational-readiness-1f5ac00ac3b44eacb1f12c391d959115/operations-report.json) observed readiness 503 during database loss and pool exhaustion, recovery to 200, connection-limit rejection and slow-query timeout. Disposable cleanup passed. The [reliability audit](RELIABILITY_AUDIT.md) records remaining recovery limits.

The [performance audit](PERFORMANCE_AUDIT.md) records synthetic Paper, Book and Brick measurements. Two isolated local runs per format measured CSV sequential median 983 ms and PDF sequential median 1,148 ms. Concurrent medians were 1,000 ms and 1,310 ms. Target capacity and OD-07 approval remain unverified. The [security audit](SECURITY_AUDIT.md) records reviewed controls and limits. No confirmed Critical or High vulnerability was established locally. Independent security review and current Java advisory coverage remain outstanding.

## Studio disposition

- Paper has locally verified private geometry, layout, markings, estimates, persistence contracts and PDF and SVG ZIP generation. Runtime activation remains gated by OD-PAPER-05 and separate authorization.
- Book has locally verified binding, signature and fit calculations, save and reopen, revision behavior and PDF and SVG ZIP exports.
- Brick has locally verified catalogue identity, placement and connectivity checks, collision and inventory handling, revision history, instructions and saved-revision CSV and PDF exports.

## Remaining decisions and actions

The evaluator recorded 21 PASS_LOCAL, 10 BLOCKED_EXTERNAL_EVIDENCE, 3 BLOCKED_OWNER_DECISION, 4 NOT_AUTHORIZED, 4 NOT_SATISFIED and 1 NOT_APPLICABLE. There were zero FAILED gates. Legacy data applicability remains outside the approved V1 scope.

The owner must decide WP11 visual acceptance, OD-07 resource limits and OD-PAPER-05 Paper readiness. Separate authorization remains necessary for Paper activation, shared assistance, shared workflow and release. The authorized security and deployment owners must provide OR-05, OR-08, cursor, clock and deployment-configuration evidence. Environment operators must provide representative WP12 measurements and WP13/WP14 migration, recovery and rollback observations. The evidence custodian must supply the authentic historical Paper bytes and custody reference. Release authorization follows satisfaction of all applicable prerequisites.

The [18 unsent request drafts](closure/v1-current-request-drafts/) identify the required evidence and authority. The [unsigned decision records](closure/v1-current-unsigned-decisions/) cover visual review, OD-07 and Paper readiness. They grant no approval. Follow the [target collection procedures](closure/V1_TARGET_COLLECTION_PROCEDURES.md) only in an authorized isolated environment.

## Boundaries

No production or target connection, deployment, release, Paper activation, Git operation or new migration was performed. The existing disposable runner applied its built-in local migrations. Historical evidence and the original blocker register were retained. The current matrix clarifies that the three gated implementation items require authorization before local implementation can proceed.
