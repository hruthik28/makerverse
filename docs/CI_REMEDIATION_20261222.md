# CI remediation — 2026-12-22

## Scope

Main CI [run 48](https://github.com/hruthik28/makerverse/actions/runs/50959981116)
failed at `eb46de1b46b5f5ffb1c74fc5a58c7dd914e9be85`. This change addresses
the Brick export handoff and the two independent reports of the Tomcat advisory.
It does not authorize production use or change any acceptance rule.

## Export lifecycle

The former direct-handoff executor could reject a submission after a future
published its result while both workers were still transitioning to their next
handoff. A controlled test holds both workers in `afterExecute` and reproduces
that rejection. The hosted failure occurred at submission before PDF generation.
The precise worker state in run 48 was not captured.

Admission now has a two-generation limit and a bounded worker handoff queue.
The admission is released when generation exits, including when a cancelled
worker ignores interruption. Queued cancellation and shutdown remove or discard
pending tasks. Tests hold workers at the publication boundary and cover queued
shutdown, overload, timeout and permit recovery. Existing identity and byte
comparisons remain in place. Exports remain in memory.

## Dependency and scanner evidence

Spring Boot 4.2.1 manages the embedded Tomcat core, EL and WebSocket modules at
11.0.30. The resolved runtime JAR contains all three at that version. The
[GitHub advisory](https://github.com/advisories/GHSA-hjgg-fgrg-v37h) and
[Apache security record](https://tomcat.apache.org/security-11.html) identify
11.0.29 as the first fixed 11.0.x release for CVE-2026-118028.
The unchanged OSV policy passed locally with 199 coordinates.

CI retains allowlisted scanner metadata for seven days, including finding
identifiers and package versions, the image ID, SBOM hash, available database
metadata and a Tomcat JAR/SBOM comparison. Raw scanner reports and image files
are not uploaded. Upload failures remain visible as workflow failures. The
image scan and its HIGH/CRITICAL policy remain in force.

## Local verification

Windows, Java 21.0.8, Maven 3.9.11. The focused Maven suite passed five
consecutive invocations. Full `mvn -B -C verify` reported 311 tests,
0 failures, 0 errors and 88 skipped. The final focused suite contained 13 tests.
Frontend unit tests passed 21/21, TypeScript and the production build passed,
and npm audit reported zero vulnerabilities. The scoped and OD-07 model suites
and CI tooling tests passed, with three platform skips in the target-capacity
suite. Migration catalog verification passed for 19 migrations using Git bytes.
The Windows checkout's line endings caused the direct migration hash check to
fail. The direct readiness evaluator also failed on an existing artifact hash
mismatch. No historical bytes or acceptance records were rewritten.

The live standalone prototype Playwright run reported 8 passed, 1 skipped and
1 failed because the real backend was unavailable. The sanctioned disposable
browser runner stopped before creating resources because the Docker Desktop
engine was unavailable. A local image scan, full browser suite, live Flyway
exercise and disposable recovery checks therefore remain unverified locally.
Hosted CI is required for packaged verification and its actual result must be
checked on the PR and integrated main commit.

## Release boundary

OD-07 remains BLOCKED, WP12 NOT ACCEPTED, target execution DISABLED and
production NO_GO. Local tests do not establish target capacity, operational
isolation, key custody, trusted ingress, recovery objectives or release
authorization. Paper activation remains separately gated. See
[production blockers](PRODUCTION_BLOCKERS.md) and
[readiness assessment](PRODUCTION_READINESS_ASSESSMENT.md).
