# Change publication plan

## Publication status

The workspace reconciliation identified two focused implementation workstreams. Both are published as stacked draft pull requests. The status below records the GitHub state checked on 2026-12-20.

| Pull request | Base | Head SHA | Hosted CI |
| --- | --- | --- | --- |
| [#1 Production CI/CD](https://github.com/hruthik28/makerverse/pull/1) | `main` | `860e9e910e9f422b13c9fd798caa8de311bfaaf1` | [Passed](https://github.com/hruthik28/makerverse/actions/runs/50621163797) |
| [#2 Workspace browser verification](https://github.com/hruthik28/makerverse/pull/2) | `codex/production-ci-cd` | `a44b76d6688c8e143b62ec15bf57c758689dfef4` | [Passed on attempt 2](https://github.com/hruthik28/makerverse/actions/runs/50649749325) |
| [#3 Brick rendering](https://github.com/hruthik28/makerverse/pull/3) | `codex/workspace-browser-verification` | `9e6d0e459c208e4dc6588eedd4e2bdb171f6d8c3` | [Passed on attempt 1](https://github.com/hruthik28/makerverse/actions/runs/50650436916) |

PR #1 is open and ready for review. PRs #2 and #3 are open drafts. All three were mergeable against their declared bases. The frontend, backend, packaged and dependencies jobs passed on the recorded heads, including Dependency Review and security scans. The first dependency job for #2 encountered a Maven Central HTTP 429 and passed on retry.

## Integration order

1. Review PR #1 and obtain owner approval before merging.
2. After #1 merges, retarget #2 to `main`, inspect the resulting diff and recheck CI.
3. After #2 merges, retarget #3 to `main`, inspect the resulting diff and recheck CI.

The stacked heads contain their preceding branches. Merging or retargeting requires the applicable owner decision. Passing CI does not authorize production deployment.

## Scope

PR #2 separates dashboard screenshot baselines, improves the disposable browser runner and includes the required frontend public assets in the Docker build context. PR #3 reuses Brick projections for single-coordinate edits and adds tests and a synthetic benchmark. Each PR has five changed files, with no overlap.

Other workspace changes and historical evidence remain outside these PRs. Further documentation or tooling publication requires its own review. See [workspace reconciliation](WORKSPACE_RECONCILIATION.md) for verification scope and limitations.
