# Remaining acceptance gates — 2026-12-19

## Disposition

**V1 local acceptance remains NOT SATISFIED.** Book and Brick retain their authorized local PASS. Paper private domain checks remain verified and OD-PAPER-05 remains NOT SATISFIED. WP11 and WP12 remain IN PROGRESS / NOT ACCEPTED. WP13 and WP14 retain outstanding target and owner gates. OR-05 and OR-08 remain OPEN. Production release and activation remain NOT AUTHORIZED.

## WP11

The archived 229 capture entries have matching hashes and byte lengths and valid PNG headers. Nineteen entries record a valid viewport, 60 have malformed matrix viewport metadata, and 150 omit viewport metadata. Image widths match recorded viewports or filename widths where available. Full-page image heights can exceed viewport heights. Missing viewport metadata cannot establish the original viewport height. Duplicate images across historical manifests are counted as entries.

Review of the phone-width Brick sample exposed a caption underneath the canvas controls. The caption now sits above the controls. A live browser assertion checks separation at tablet and phone widths. The tablet visual baseline was updated for the demonstrated layout change. [Current captures](evidence/acceptance-gates-20261219/brick-caption/captures.json) record the prototype at 390, 900 and 1440 pixels. The [visual review sheet](evidence/acceptance-gates-20261219/visual-review.md) records remaining coverage and owner decisions needed.

The live regression covers keyboard focus, axe checks, responsive route matrix, and authenticated Book and Brick workflows. Prototype screenshots do not establish live Paper workspace acceptance. Owner implemented-state disposition remains outstanding. No WCAG certification is claimed.

## WP12 and OD-07

The Linux harness now bounds the Maven process with a configurable 1–600 second timeout, defaulting to 180 seconds. Its synthetic shell suite checks invalid timeouts, timed-out process cleanup, interruption, malformed readings and failure paths. This timeout governs the measurement tool only.

Two independent invocations per format ran in a disposable Linux amd64 container with a 1 GiB limit. Source mounts were read-only. Network access was enabled for Maven dependency prewarming. Each invocation used one sequential and two concurrent 2,000-placement exports. Results below are in run order.

| Format | Bytes | Sequential ms | Sampled JVM peak RSS bytes | Sampled cgroup current bytes |
| --- | ---: | --- | --- | --- |
| CSV | 449 | 972.143, 924.996 | 119238656, 121794560 | 325623808, 321261568 |
| PDF | 1455012 | 1146.683, 1120.154 | 157024256, 155721728 | 354451456, 356024320 |

The full regression recorded two concurrent PDF callers at 1546.860 ms. The script reports JVM heap and nonheap separately in the [resource record](evidence/acceptance-gates-20261219/linux-resource.log). JVM high-water values include other test work. Cgroup current includes Maven, other processes and filesystem cache. Sampled values can miss peaks. Native snapshots were unavailable. No target-equivalent load, container RSS ceiling or 70% production threshold has been established. All OD-07 limits remain candidates pending owner disposition and target evidence.

## WP13, OR-05 and OR-08

Source review and tests cover authenticated owner scope, cursor binding and expiry, tampering, nonce uniqueness and rollback, key rotation, direct-peer and trusted-proxy handling, and database-clock fencing. The cursor key provider previously returned wiped key bytes after close. It now rejects reads after close and serializes close with reads. A regression tests active, retained and unknown key IDs after repeated close.

Security and recovery synthetic validators passed. The full regression verified local same- and cross-cluster recovery and failure paths. The signature scan found seven literal assignments in integration-test password constants, with no other signature matches. This is limited triage. Actual proxy peer ranges, edge header stripping and overwrite, direct-access restrictions, key custody and revocation, trusted clock provisioning and independent security disposition remain external. The production clock stays FENCED.

## WP14

The [historical Paper differences](evidence/acceptance-gates-20261219/paper-source-differences.json) classify six files as expected source evolution because their current hashes match the later Paper domain-gaps manifest. The seventh, PaperProjectPersistencePostgresIntegrationTest, lacks a corroborating later per-file snapshot. Its historical source provenance remains missing. Current PostgreSQL tests pass. No historical hash was changed and no incorrect historical hash is proven.

The visual inventory records actual PNG dimensions and metadata limitations. The new package validator checks artifact hashes, path containment, duplicate fields and disposition counts. It verifies package structure and integrity. Owner approval and target evidence require separate review. The historical WP14 campaign retains 5 scoped PASS, 5 BLOCKED, 3 NOT AUTHORIZED and 1 NOT SATISFIED. DEFERRED and FAIL have zero rows.

The preceding cross-studio manifest also hashes mutable audit tools and its report. Those files changed during this campaign. Its original hashes remain historical and should be checked against the recorded run, with current files covered by this package. They are not evidence of unchanged current tools.

## Verification

The final sanctioned regression ran from 04:39:16.455763Z to 04:44:23.841029Z, exit 0. Source identities matched before and after. Backend 297/297, zero failures/errors/skips. Live Playwright 19/19. Flyway V1–V19, repeat migration, PostgreSQL integration, backup and restore passed. Backup and cross-cluster failure paths passed 14 and 11 scenarios. Frontend units passed 13/13 and TypeScript/Vite build passed.

An earlier campaign regression exited 0 while the source identity changed during execution. It is excluded from final verification. The final run above followed the security correction. The first focused visual test failed on the phone-width overlap before the layout was adjusted and the focused test passed.

Focused Maven security tests passed 26/26. Security configuration, target security and recovery validator tests passed 10, 5 and 8 scenarios. WP14 blocker and evidence validator tests passed 10 and 12 scenarios. Python audit and package validator tests passed 7/7. Linux measurement tests and four measurement invocations passed. See the [package manifest](evidence/acceptance-gates-20261219/manifest.json) for hashes and records.

Graphify refreshed the code graph to 9,669 nodes and 25,435 edges. The query of the cursor provider was checked against source. SQL extraction remains unavailable for 23 files, and semantic extraction was not run. Existing graph HTML and report remain historical.

## Changes and cleanup

Application changes are limited to the Brick sample caption layout and cursor key provider close behavior. Tests cover both. The tablet screenshot baseline changed to reflect the corrected layout. Measurement scripts gained timeout and cleanup checks. New visual and package audit tools, tests and capture tooling support evidence review. The acceptance crosswalk now reflects OD-27 Book exports.

The regression runner removed its uniquely scoped Compose resources. Six audit-owned image tags were removed. Disposable measurement containers used automatic removal. Historical manifests, owner decisions, studio algorithms, migrations and protected fingerprint vectors remain unchanged.

### Changed files

- `backend/src/main/java/com/makerverse/platform/security/ConfiguredCursorKeyProvider.java` and its corresponding test
- `frontend/src/App.tsx`, `frontend/src/styles.css`, `frontend/tests/prototype.spec.ts` and the tablet Brick screenshot baseline
- `ops/measure-brick-export-memory.sh` and `ops/measure-brick-export-memory.Tests.sh`
- `ops/verification/audit-cross-studio-hashes.py`, `audit-visual-evidence.py`, `verify-acceptance-package.py`, their new visual and package tests, and `capture-brick-caption.mjs`
- This report, `docs/CROSS_STUDIO_AUDIT_20261219.md`, `docs/PROJECT_STATUS.md`, `docs/PHASE_7_ACCEPTANCE_EVIDENCE.md`, `docs/WP11_VISUAL_EVIDENCE.md`, `docs/OD_07_LOCAL_RESOURCE_EVIDENCE.md` and `docs/LOCAL_SECURITY_CONTROL_CROSSWALK.md`
- `docs/evidence/acceptance-gates-20261219/` contains the current evidence package, review sheet, logs and captures
- Graphify regenerated its code graph and extraction caches. Test and build tools refreshed generated local outputs.

The [verification record](evidence/acceptance-gates-20261219/verification.json) lists commands and outcomes. Precise UTC start and end times were captured for the full regression and resource run. Other focused checks have exit results and counts, with timestamps left unrecorded where unavailable.
