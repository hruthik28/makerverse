# Independent evidence integrity and reproducibility audit

## Local findings — 2026-12-18

The final sanctioned run exited 0 with 277/277 backend tests and 18/18 Playwright tests passing. Backend failures, errors and skips were zero. PostgreSQL 17.12 validated V1–V18, the upgrade and rollback assertions passed, repeat migration found V18 current, and 9/9 disposable resources were removed. Same- and cross-cluster restores and 14/11 failure-path scenarios passed. The preceding attempt passed 277 backend tests and 17/18 browser tests. Its new mobile assertion exposed a long digest overflowing the Brick revision grid. The grid now wraps the digest and actions. The final run passed the assertion.

## WP14 disposition

The [current manifest](evidence/wp14-20261218-campaign/manifest.json) has 5 scoped local PASS, 5 BLOCKED, 3 NOT AUTHORIZED, and 1 NOT SATISFIED. DEFERRED, FAIL and NOT APPLICABLE each have zero rows. Paper remains NOT SATISFIED. Shared assistance, shared project workflow and shared conflict recovery are NOT AUTHORIZED. Access control, export resources, accessibility/visual, migration recovery and security/release require further evidence. Book PASS covers approved calculation only, with export/display deferred. The [register](evidence/wp14-20261218-campaign/blocker-register.json) covers each non-PASS row once. The schema-v2 validators reject inconsistent counts, identities, references and unauthorized transitions. The manifest returns exit 2. Historical v1 snapshots and the original evidence artifact remain preserved.

## WP12 Linux measurement

Both formats passed in a network-disabled, disposable Linux amd64 container using the existing local JDK 21/Maven image. The image ID and machine-readable measurements are in [measurement.json](evidence/wp12-20261218-integrity/measurement.json). The process used a 1 GiB container limit, read-only source and local Maven dependencies, and a separate forked test JVM per format. The workload checks one sequential and two concurrent exports. The script requires Linux procfs, cgroup v2, JDK 21 and Maven, and emits one JSON record on success. Missing required readings fail the command. A native snapshot was unavailable for both runs. Worker allocation is not measured by this invocation.

Process RSS, JVM heap/nonheap and cgroup current are distinct readings. Cgroup current includes Maven and cache; sampled peaks can miss short spikes. Neither the process measurement nor cgroup current establishes a target container RSS ceiling. OD-07 candidates remain unapproved. Linux shell syntax and script-level success, invalid input, missing tools, invalid versions, failed workload, missing/malformed measurements, interruption and cleanup cases passed. No database was started for the measurement.

## WP11 coverage and provenance

The original 20-route matrix checks initial prototype or entry screens at three widths. The earlier 15 selected captures include several authenticated states and a simulated conflict. The [new 79-capture manifest](evidence/wp11-20261218-integrity/manifest.json) includes 60 route captures and 19 selected states. Added local coverage includes Book invalid dimension and nonfit, an authenticated empty listing, and the current Brick read-only view at phone width with keyboard focus and overflow checks. Existing live journeys cover continuation, details, history, historical selection, save/reopen and downloads. The Paper HTTP journey has no general Paper UI. Shared recovery and assistance remain separately gated. Authentication expiry is exercised in the browser journey, while not every transient or error state has a retained screenshot.

The source-set identity covers backend source/tests, frontend source/tests and selected build files using the ordered relative-path and SHA-256 procedure in `ops/verification/Get-SourceEvidenceIdentity.ps1`. The capture collector records the installed Chromium version and hashes each file. Earlier capture hashes were checked against their own manifests; their supplied build identities cannot independently prove the original runtime environment. Automated axe and keyboard checks and local screenshots do not establish formal visual disposition or WCAG certification.

## Paper crosswalk and security scan

The [Paper crosswalk](PAPER_LOCAL_ACCEPTANCE.md) maps implementation and specific test methods. The focused geometry/derivation/layout/export run passed 27/27. New tests cover multiple tab configurations for all four families and distinguish tab/face from tab/tab rejection. Java2D Area and double coordinates retain the documented close-boundary limitations.

The local signature scan inspected 3,704 text files, including ignored and untracked text and generated evidence. It reported six literal assignments in PostgreSQL integration test classes, all test password constants. No private-key, cloud-key, JWT or credential-URI signatures were reported. The scanner emits paths, line numbers and rule names only. It skipped 666 entries including dependency/build directories, binary files and symlinks, and read zero files unsuccessfully. This is targeted signature triage, with no entropy analysis, credential validation, binary inspection or independent security assurance. Review excluded generated outputs separately if they become distribution inputs.

## Reproduction and limits

Run `pwsh -NoProfile -File ops/verification/Test-WP14Evidence.Tests.ps1` and `Test-WP14Blockers.Tests.ps1` in the same manner. Their 12 and 10 scenarios passed. Run `pwsh -NoProfile -File ops/verification/Test-EvidenceProvenance.ps1` for artifact hashes, protected hashes and local document links. Run `sh ops/measure-brick-export-memory.Tests.sh` and the two format commands described in [OD-07 evidence](OD_07_LOCAL_RESOURCE_EVIDENCE.md) on Linux. The full runner uses the existing Docker safety controls.

Graphify refreshed the code graph and report with 9,144 nodes and 23,899 edges. SQL extraction remains incomplete because the local SQL parser is unavailable. Migration SQL and privilege checks were inspected and tested separately. Graphify skipped non-code documents and images. The graph is a discovery aid and cannot verify authorization or runtime behavior.

OR-05 and OR-08 remain OPEN, OD-PAPER-05 remains NOT SATISFIED, and the production clock remains FENCED. No production deployment, independent security certification, physical validation or release approval is established.
