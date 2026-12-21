# Workspace reconciliation

## Integration disposition

The controlled integration merged the production CI/CD foundation, scoped verification tooling and CI, browser verification, and Brick rendering in dependency order. The [publication plan](CHANGE_PUBLICATION_PLAN.md) records the PR links and merge commits. PR #4 records the integration outcome. The six-PR campaign ended at `b41f723776825c7f406e118237b89f5379bb5ee5`.

Production remains **NO_GO**. Integration grants no authority to deploy, publish a release, provision infrastructure or activate Paper or other separately gated capabilities. Target-environment evidence and owner authorization remain required.

## Integrated verification

On the final campaign main at `b41f723776825c7f406e118237b89f5379bb5ee5`, local frontend unit tests passed 21/21, TypeScript and the production build passed, and host Maven verification passed with 88 database-dependent tests skipped. The disposable PostgreSQL run passed 281 ordinary tests and the separate 10-test and 15-test suites with no skips. Migration, privilege, backup, cross-cluster recovery, packaged readiness and browser smoke checks passed. Disposable resources were removed.

The full live Windows Playwright suite passed 28/28, including the separated dashboard baselines. The Brick benchmark checked projection equivalence through 2,000 placements. Its timings cover scene computation and exclude DOM and paint.

## Historical verification

The scoped runner passed current-source validation and rejected an incorrect fingerprint. In a clean checkout, historical status remains **HISTORICAL_PROVENANCE_UNRESOLVED** because the pinned historical manifest is unavailable. Separately, the preserved workspace supplied the historical material for a reconstructed snapshot. Its 18 Python tests and sealed verifier passed. Reconstruction does not establish original execution custody for the Paper artifact. Historical manifests and source identities were unchanged.

## Hosted evidence and limitations

The PR CI runs and dependencies are linked in the publication plan. The final main CI passed all five jobs on attempt 1. Dependency Review and security checks passed on the PR runs. The first main CI run for the browser integration encountered an upstream package repository HTTP 403 during Playwright installation. The first main CI run for Brick reported one CsrfHttpFlowTest failure in the disposable database job. Its [failed job passed on attempt 2](https://github.com/hruthik28/makerverse/actions/runs/50722677579). The local disposable run passed; the hosted log did not identify the failing assertion. The earlier [browser main run](https://github.com/hruthik28/makerverse/actions/runs/50722013590) records the package installation failure.

Automated accessibility checks and local browser tests do not establish manual assistive-technology or physical-device acceptance. The original workspace and private historical evidence remain outside the published changes.

The original workspace preservation check compared 3,709 captured file paths and found no changes. The integration used merge commits and did not deploy, publish a release or activate gated capabilities.
