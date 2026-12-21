# Change publication plan

## Production closure integration

[PR #8](https://github.com/hruthik28/makerverse/pull/8) merged into main as `99aa1a3400af22025bce064d2e021fb4a0b9995b`. Its [PR CI](https://github.com/hruthik28/makerverse/actions/runs/50731498786) passed. The [first main run](https://github.com/hruthik28/makerverse/actions/runs/50737801513) encountered Maven Central HTTP 429 before backend tests. The failed job passed on the second attempt.

[PR #9](https://github.com/hruthik28/makerverse/pull/9) was retargeted to main after #8 and merged as `7da9982ff80905ba17a30189903284f520bf6d27`. Its [retargeted CI rerun](https://github.com/hruthik28/makerverse/actions/runs/50734033633) passed. The [integrated main CI](https://github.com/hruthik28/makerverse/actions/runs/50738636947) passed all five jobs. No production release was authorized.

## Controlled integration

The owner authorized the technical integration campaign. The following records the merge order and GitHub merge commits for the six campaign PRs.

| PR | Scope | Merge commit | Hosted PR CI |
| --- | --- | --- | --- |
| [#1](https://github.com/hruthik28/makerverse/pull/1) | Production CI/CD foundation | `074847bd63cc5bc47d4145157ad40dd6319ec76e` | [Passed](https://github.com/hruthik28/makerverse/actions/runs/50621163797) |
| [#5](https://github.com/hruthik28/makerverse/pull/5) | Scoped verification tooling | `f6a0120cfd596314c7da181ef4305921b55de085` | [Passed](https://github.com/hruthik28/makerverse/actions/runs/50655033723) |
| [#6](https://github.com/hruthik28/makerverse/pull/6) | Scoped verification CI | `65c3c1930df812e03141e4ed8a574890f8c01ee0` | [Passed](https://github.com/hruthik28/makerverse/actions/runs/50657525627) |
| [#2](https://github.com/hruthik28/makerverse/pull/2) | Browser verification | `400c2f1193c2a31e644f4a006addc64fb1ea8fe1` | [Passed after integration](https://github.com/hruthik28/makerverse/actions/runs/50721350878) |
| [#3](https://github.com/hruthik28/makerverse/pull/3) | Brick rendering | `b7157afa630f942b1b58f8b540ecd9787c701d28` | [Passed after integration](https://github.com/hruthik28/makerverse/actions/runs/50722048072) |
| [#4](https://github.com/hruthik28/makerverse/pull/4) | Reconciliation documentation | `b41f723776825c7f406e118237b89f5379bb5ee5` | [Passed](https://github.com/hruthik28/makerverse/actions/runs/50723940525) |

Merge commits preserve the published branch histories. PRs #5 and #6 were retargeted after their dependencies merged. PRs #2 and #3 incorporated current main and received fresh CI runs. PR #4 contains the two reconciliation documents. The [main CI run](https://github.com/hruthik28/makerverse/actions/runs/50724591884) passed on the PR #4 merge commit.

Passing CI does not authorize a production deployment or separately gated capabilities. See [workspace reconciliation](WORKSPACE_RECONCILIATION.md) for verification and limitations.
