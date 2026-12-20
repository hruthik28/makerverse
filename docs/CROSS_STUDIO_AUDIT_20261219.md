# Final V1 cross-studio local audit — 2026-12-19

The subsequent [blocker resolution campaign](FINAL_BLOCKER_RESOLUTION_20261219.md) preserves the local Book/Brick PASS and Paper runtime gate. Current closure requirements are tracked in the [blocker register](closure/BLOCKER_REGISTER.md).

## Disposition

Local Book and Brick workflows pass the approved disposable scope. Paper private domain and save-contract checks pass, while OD-PAPER-05 remains **NOT SATISFIED**. Full V1 local acceptance is **NOT SATISFIED**. Production activation, deployment and release are **NOT AUTHORIZED**. This audit does not change owner decisions.

## Studio and platform findings

| Area | Current evidence and boundary |
| --- | --- |
| Paper | Cube, cuboid, triangular prism and square pyramid domain tests pass. Net connectivity, tab/face and tab/tab overlap rejection, markings, panel labels, instruction mapping, sheet fit, PDF and SVG ZIP, estimates and warnings remain private. Save-contract and PostgreSQL adapter tests pass. The disposable HTTP adapter is opt-in. General Paper editor, runtime routes and export endpoints remain gated. |
| Book | OD-27 permits A5, A6 and bounded custom dimensions, 8–64 printed pages in multiples of four, signature capacity, explicit blank slots and four margins. Separate saddle and pamphlet plans retain their marks, thickness and spine rules. Local saved revisions, reopen and current-head PDF/SVG ZIP passed. OD-19 exclusions continue outside the expressly superseded scope. No hardcover, perfect binding or arbitrary profiles were added. |
| Brick | Synthetic catalogue, integer placement and rotation, face compatibility, collision, connectivity, quantities, unknown versus zero inventory, isometric preview, instructions and current-head PDF/CSV passed local tests. Historical selection reads the exact retained revision for read-only viewing. Exports require the current saved revision. No commercial compatibility or physical buildability is established. |
| Shared platform | Authenticated owner-scoped persistence, optimistic concurrency, immutable revisions, canonical snapshots and fingerprints are covered by integration tests. Current export dispatch checks ownership and revision identity. Book and Brick calculation engines remain separate. The shared export HTTP boundary dispatches the authorized Book and Brick formats. No generic recovery, deletion or shared assistance authorization is inferred. |
| Database | Flyway V1–V19 validated, including repeat migration and the sanctioned upgrade/rollback checks. V19 adds the Book subtype and deferred snapshot completeness trigger. Same- and cross-cluster disposable restore checks compare migration history, data, schema and runtime privileges. Catalog comparison has the normalization limits documented in the recovery runbook. |

The audit found malformed matrix metadata in the historical visual evidence collector. Parenthesized PowerShell expressions now preserve the four intended fields. Historical manifests and screenshots remain unchanged. No application source, protected fixtures, migration or owner decision was changed.

## Current verification

The durable run record and SHA-256 are in [the audit manifest](evidence/cross-studio-20261219/manifest.json). The full log remains in the workspace under `.local/cross-studio-20261219-run/regression.log`. The wrapper captured source-set identities before and after the run. They match. This identity covers the files enumerated by the identity script, and does not independently attest the container image.

| Command or check | Result |
| --- | --- |
| `powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1` | 04:03:32.024653Z–04:08:49.773251Z, exit 0. Backend 296/296, 0 failures/errors/skips. Live Playwright 19/19. |
| PostgreSQL integration within runner | Paper persistence 22/22, HTTP 10/10, Book calculation HTTP 3/3 and saved workflow 1/1, Brick HTTP 15/15. V19 validated and repeat migration passed. Backup failure paths 14/14 and cross-cluster failure paths 11/11. Both restore exercises passed. Unique Compose volume and network removed. |
| `npm run test:unit`, `npm run build` in frontend | Exit 0, 13/13 units, TypeScript and Vite production build passed. |
| `pwsh -NoProfile -File ops/verification/Test-EvidenceProvenance.ps1` | Exit 0, 262 artifact entries, 332 local links after documentation updates, 0 failures. |
| `Test-WP14Blockers.Tests.ps1`, `Test-WP14Evidence.Tests.ps1` | Exit 0, 10 and 12 synthetic scenarios respectively. Campaign manifest validation exits 2 for outstanding dispositions. |
| Security and recovery validator test scripts | Exit 0, 10 redacted configuration, 5 target security and 8 recovery synthetic scenarios. These do not verify target evidence. |
| `Find-SecretSignatures.ps1` | Exit 0, 3,790 text files scanned, 700 entries skipped, 0 unreadable, 7 literal-assignment matches in integration-test password constants. No other signature matches. This is limited signature triage. |
| `python -B ops/verification/test_audit_cross_studio_hashes.py` | Exit 0, 3 tests passed. |

## Evidence integrity and chronology

The [hash inventory](evidence/cross-studio-20261219/hash-inventory.json) checks 320 entries. All 229 captures, 42 row artifacts, 8 logs, 3 samples, 6 source hashes and the previous-manifest link matched. Of 31 inspected source hashes in the final Paper manifest, 24 matched and 7 differ from the current source. These are historical source snapshots. The later Paper domain-gaps manifest matches its 6 source hashes. Historical source drift does not invalidate an archived log hash or prove that the old run tested today's source. The current regression supplies separate evidence.

The 279/280/283 Paper-era counts and 291 Book-era count refer to different checkpoints. The 296-test run is current. Historical WP14 Book text describing calculation only predates OD-27. Current Book persistence and export scope follows OD-27. No historical manifest or formal disposition was rewritten.

Graphify code extraction refreshed `graphify-out/graph.json` to 9,635 nodes and 25,369 edges. A query traced Brick revision reads and exports to source and tests. The SQL parser was unavailable for 23 SQL files. SQL was checked through source and PostgreSQL tests. Semantic extraction was not run. The older HTML and graph report remain historical because the update skipped clustering and visualization.

## OD-07 resource evidence

The existing Linux measurement script and failure-path tests ran in a disposable Linux amd64 container with a 1 GiB limit and read-only source mounts. The initial network-disabled attempt failed because the historical image lacked the current Surefire provider. A retry prewarmed Maven dependencies and passed both formats. The retry had network access for dependency retrieval. Script tests passed success, invalid inputs, missing tools, failure, missing/malformed metrics, interruption and cleanup.

| Format | 2,000-placement bytes | Sequential ms | Sampled JVM process peak RSS bytes | Sampled cgroup current bytes |
| --- | ---: | ---: | ---: | ---: |
| CSV | 449 | 1345.794 | 125915136 | 302280704 |
| PDF | 1455012 | 1665.067 | 165040128 | 339066880 |

Each workload also checked two concurrent exports. The full regression measured two concurrent PDF callers at 1776.361 ms. The process high-water mark includes other test work. Native snapshots were unavailable. Cgroup current includes Maven and cache and is sampled. These observations do not establish target-equivalent container RSS, sustained concurrent latency, or the proposed 70% ceiling. The 2,000 placement, 10/50 MiB, 30-second, two-slot, pagination and body limits remain evaluation candidates. Book's 450 synthetic cases reached 68,479 PDF bytes and 24,580 ZIP bytes in this run. Owner approval and target-equivalent evidence remain outstanding.

## Gates

| Gate | Disposition |
| --- | --- |
| OD-PAPER-05 | NOT SATISFIED. Preserve separate runtime activation authorization. |
| OD-19 / OD-22 / OD-27 | Book local saved workflow PASS within OD-27. Earlier restrictions apply outside the approved extension. |
| OD-07 | BLOCKED for final limit approval. Target-equivalent load and memory evidence remain external. |
| OR-05 | OPEN. Local security and cursor checks pass within the disposable boundary. Target assurance and applicable gate evidence remain outstanding. |
| OR-08 | OPEN. Proxy peer restrictions, header overwrite, direct-access restriction, production key custody and independent security disposition require target evidence. Production clock remains FENCED. |
| WP11 | IN PROGRESS, NOT ACCEPTED. Live responsive route matrix and automated accessibility checks pass. Historical screenshots and local browser checks do not establish owner visual disposition or formal accessibility certification. |
| WP12 | IN PROGRESS, NOT ACCEPTED. Current saved-revision Book and Brick exports pass locally. Target resources and broader shared export scope remain open. |
| WP13 | Local security/recovery preparation PASS within tested scope. Target security, operational recovery and independent review remain BLOCKED. |
| WP14 | Evidence integrity checks PASS. The historical campaign matrix has 5 scoped PASS, 5 BLOCKED, 3 NOT AUTHORIZED and 1 NOT SATISFIED. Final acceptance remains BLOCKED. The validator's exit 2 is expected. |
| Production and release | NOT AUTHORIZED. No deployment or activation performed. |

No participant observation is required by the approved AI-only V1 model. Security, privacy, accessibility, integrity and operational evidence remain required. Physical print scale, binding strength and Brick buildability remain unverified.

## Files changed

- `docs/CROSS_STUDIO_AUDIT_20261219.md`
- `docs/PROJECT_STATUS.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/TEST_STRATEGY.md`
- `docs/ARCHITECTURE.md`, `docs/API_SPECIFICATION.md`, `docs/PHASE_7_ACCEPTANCE_EVIDENCE.md`
- `docs/evidence/cross-studio-20261219/` contains the manifest, hash inventory, regression record and Linux measurements
- `ops/verification/Collect-AuditVisualEvidence.ps1`
- `ops/verification/Invoke-CrossStudioRegression.ps1`
- `ops/verification/audit-cross-studio-hashes.py` and `test_audit_cross_studio_hashes.py`
- Graphify regenerated its code graph and extraction caches in `graphify-out/`.
- The runner wrote local logs in `.local/cross-studio-20261219-run/` and refreshed generated build and browser outputs.

No application source, migration, protected fixture or formal owner decision changed. The audit-owned Compose resources and six uniquely tagged images were removed. Shared Docker build caches were left intact.

## Subsequent acceptance-gate campaign

The [2026-12-19 gate exhaustion report](ACCEPTANCE_GATES_EXHAUSTION_20261219.md) records later source fixes and verification. The earlier results above describe the preceding cross-studio audit. V1 remains NOT SATISFIED.
