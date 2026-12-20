# Final V1 blocker resolution — 2026-12-19

This campaign records local verification and prepares the remaining authorized handoffs. The [blocker register](closure/BLOCKER_REGISTER.md) is the current tracking record. Owner decisions and release criteria remain authoritative.

## Gate dispositions

Book and Brick pass their local/disposable scopes. Paper is domain verified and OD-PAPER-05 remains NOT SATISFIED. WP11 and WP12 remain IN PROGRESS and NOT ACCEPTED. OR-05 and OR-08 remain OPEN for target evidence. The production clock remains FENCED. WP13 and WP14 require target evidence and applicable owner dispositions. Production deployment and release remain NOT AUTHORIZED.

## Evidence and verification

The interrupted run at 06:05 UTC exited 1073807364 during browser execution. A later attempt at 06:38 UTC failed Docker readiness before creating resources. After starting the local Docker engine, the sanctioned run from 06:39:06 to 06:43:55 UTC exited 0. The earlier 05:58 run passed before the resource-test change and is historical.

The final run passed 297 backend tests with zero failures, errors or skips and 19 live Playwright tests. Flyway validated 19 migrations, including upgrade and repeat checks. PostgreSQL Paper persistence passed 22 tests, Paper HTTP 10, Brick HTTP 15 and Book calculation and saved workflow 3 and 1. Backup and cross-cluster failure scenarios passed 14 and 11. Frontend units passed 13 and the TypeScript/production build passed. Detailed commands, times and outputs are in the [evidence manifest](evidence/blocker-resolution-20261219/manifest.json).

The source identity before and after the final run was `source-set-sha256:363092eb30c14c0b24fe153d6a653d78cc4727d27c1f791438a5c29a10dd83ab`. The change from the earlier `6f40ab1a…` identity is the resource evidence test in `backend/src/test/java/com/makerverse/platform/brick/BrickExportAllocationEvidenceTest.java`. It now compares complete output bytes, records CPU and concurrent duration, and hashes the artifact and catalogue.

## Linux resource results

Two isolated invocations per format each generated one sequential and two concurrent exports for 2,000 synthetic placements. The 1 GiB disposable container ran the shell failure tests and removed its temporary workspace. CSV produced 449 bytes, with sequential times 994.078 and 967.353 ms and concurrent times 1028.444 and 1044.053 ms. PDF produced 1,455,012 bytes, with sequential times 1207.689 and 1152.785 ms and concurrent times 1297.831 and 1180.199 ms. The [raw measurements](evidence/blocker-resolution-20261219/linux-resource.txt) include CPU, sampled RSS, heap, nonheap and cgroup readings. All three outputs in each run matched byte for byte. Different runs use distinct synthetic project identities, so artifact hashes can differ. Catalogue identity was stable.

Native memory snapshots were unavailable and worker allocation was null. The harness records those limitations. Cgroup current includes Maven and cache, and sampling can miss peaks. These local observations do not establish target capacity or approve the proposed 70% ceiling.

## Provenance and cleanup

The seventh historical Paper source hash remains uncorroborated. The workspace and archive search found no matching snapshot. The original record is preserved. The graph audit reports historical source evolution and changed mutable audit/graph artifacts separately. The final package validates current artifacts independently.

The successful runner removed its Compose volume and network. The interrupted run left seven containers, one volume and one network. These were removed after exact project-label verification. Nine image tags belonging to the three recorded campaign projects were removed. Other projects were left untouched. The Linux container used automatic removal and reported temporary workspace removal.

## Handoffs

- [WP11 visual review](closure/visual-review.md) and its indexed evidence await owner disposition.
- [WP12 / OD-07 resource handoff](closure/resource.md) requires representative target measurements and owner limit decisions.
- [Security target handoff](closure/SECURITY_TARGET_HANDOFF.md) covers proxy, custody, clock and security behavior. Target authorization and evidence remain outstanding.
- [Paper owner review](closure/PAPER_OWNER_REVIEW.md) records the complete readiness decision path and preserves the separate activation gate.
- [Recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) requires an authorized isolated target exercise and approved recovery objectives.

## Closure boundary

All locally executable authorized campaign checks completed. The [verification record](evidence/blocker-resolution-20261219/verification.json) summarizes the results, and the [manifest](evidence/blocker-resolution-20261219/manifest.json) records artifact hashes. Run `python -B ops/verification/verify-acceptance-package.py docs/evidence/blocker-resolution-20261219/manifest.json` to verify the package.

Further closure requires the owner visual disposition, representative resource measurements and OD-07 decision, authorized target security and recovery evidence, and the separate Paper and release decisions. Shared assistance and recovery workflows remain outside implementation authorization. No production activation, deployment or release was performed.
