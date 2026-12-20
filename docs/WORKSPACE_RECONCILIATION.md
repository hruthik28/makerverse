# Workspace reconciliation

## Decision and scope

The reconciliation compared the local workspace with the existing production-preparation branch and separated focused changes from historical material. Production remains **NO_GO**. The reconciliation did not authorize deployment, release, or activation of separately gated capabilities.

The original workspace contained changes beyond the focused PRs. Historical evidence and sealed manifests were preserved locally. This summary excludes private evidence and machine-specific inventories.

## Published work

[PR #1](https://github.com/hruthik28/makerverse/pull/1) remains open and ready for review. [PR #2](https://github.com/hruthik28/makerverse/pull/2) is the draft browser verification workstream based on #1. [PR #3](https://github.com/hruthik28/makerverse/pull/3) is the draft Brick rendering workstream based on #2. The recorded head SHAs, hosted run links and retargeting order are in the [publication plan](CHANGE_PUBLICATION_PLAN.md).

The browser workstream includes separate Windows dashboard baselines and the Docker context correction required for public assets. The Brick workstream preserves full recalculation for nonuniform changes that cannot use the single-coordinate path, and retains the existing uniform translation path.

## Verification scope

Local Windows verification passed 28 live browser tests on each focused branch. The integrated Brick branch also passed six scene tests, 21 frontend unit tests, the production build, two focused Brick browser tests and a synthetic benchmark through 2,000 placements. The earlier dashboard screenshot mismatch was resolved with the browser workstream baselines. The benchmark measures scene computation and excludes DOM and paint.

Hosted CI passed frontend, backend, packaged and dependency jobs for both focused heads. Dependency Review and security scans passed. The packaged jobs exercised disposable database verification and browser smoke. Full Linux dashboard screenshot parity remains unverified. Host-only Maven verification skipped database-dependent tests that require the disposable database stage.

## Historical verification

Two historical Python assertions compared an earlier sealed source identity with the changed current tree. The historical source fingerprint was reproduced from pinned Git objects and verified separately from the current fingerprint. The historical verifier passed on the reconstructed snapshot. The sealed tests and manifests were preserved. Matching the source hash does not establish original execution custody for the Paper artifact.

## Remaining decisions

Review and merge authorization remain separate from successful checks. Production requires target evidence and owner authorization for capacity, security, ingress, recovery and rollback. Paper activation and other separately gated capabilities remain unauthorized. Automated accessibility checks do not establish manual screen-reader or physical-device evidence.
