# PR 1 verification and failure history

The PR remains open and draft. Historical failures below were corrected in later commits. No production workflow was dispatched.

| Run | Commit | Failed job or step | Cause | Fix and regression evidence | Status |
| --- | --- | --- | --- | --- | --- |
| [1](https://github.com/hruthik28/makerverse/actions/runs/50613165671) | `e6e59b08e2da915c5113563eff3b32bac51a3af7` | Backend setup, dependency review, packaged PostgreSQL tests | Invalid setup-java SHA, disabled dependency graph, shared clock test ordering. Packaged tests reported 10 failures and 16 errors. | `8ce4837` corrected Java action pin. `1dbefb1` isolated clock suites. Independent scanning replaces dependency review in this remediation. | Resolved by later checks |
| [2](https://github.com/hruthik28/makerverse/actions/runs/50613381723) | `8ce4837be1f50de240ee5f87f6f7162319c5d533` | Packaged PostgreSQL tests | Shared clock state and provisioning order caused 10 failures and 16 errors. | `260275c` added safe diagnostics. `1dbefb1` isolated the affected suites. | Resolved |
| [3](https://github.com/hruthik28/makerverse/actions/runs/50613782641) | `260275c739969f68a6179d3476352488a2ec1514` | Packaged PostgreSQL tests | Clock watermark tests expected a fenced clock. Paper HTTP and cursor listing tests needed a provisioned clock. Diagnostics identified the three classes. | `1dbefb1` runs ordinary tests first and provisions separately for each dependent suite. | Resolved |
| [4](https://github.com/hruthik28/makerverse/actions/runs/50614333834) | `1dbefb1252f2d2a15bab46087510a75d2b7ec385` | None | All executable jobs passed. Dependency Review was skipped. Node 20 action warnings remained. | Later remediation pins Node 24 actions and adds independent dependency scanning. | Historical pass with limitations |
| [5](https://github.com/hruthik28/makerverse/actions/runs/50614985509) | `3e82f5a3b07af6524b8dba7b7266e274c70a739d` | None | Documentation follow-up passed with the same skipped review and runtime warnings. | This remediation removes shared caches, updates action pins and scans independently. | Historical pass with limitations |

| [6](https://github.com/hruthik28/makerverse/actions/runs/50618549765) | `2ef5a6bf5bb6395e7fc9549c3f3cb2c43f03e38d` | Dependencies workflow lint and packaged image comparison | ShellCheck SC2016 flagged literal Markdown backticks. The image comparison used the manifest identity, which can change when BuildKit generates attestations. All 306 disposable tests and browser smoke passed before the comparison. | Follow-up removes the literal backticks and compares filesystem layers and runtime configuration while retaining build attestations. | Follow-up CI required |

| [7](https://github.com/hruthik28/makerverse/actions/runs/50619187612) | `038d0b851a930248764d951594ab3bcdf46bb0ab` | None | All four jobs passed. | The free dependency graph was then enabled and PR review added. | Historical pass |

## Verification scope

The host Maven run reported 306 tests, 218 passed, 88 skipped, zero failures or errors. [The skip inventory](CI_TEST_SKIP_INVENTORY.md) lists each method and its unmet environment condition. Disposable PostgreSQL runs the same 306 tests in stages with a provisioned clock where required. The host skip is not a production-only gate.

Frontend verification passed 19 unit tests, TypeScript and the production build. npm audit returned zero findings at execution time. The independent OSV check covers the locked npm inventory, including development dependencies, and resolved Maven compile, runtime and test dependencies. It checked 199 unique coordinates without matching advisories at execution time. It depends on OSV coverage and availability. It does not assess build plugin dependencies or license compatibility.

The dependency graph was initially disabled. The repository administrator enabled the free dependency graph and vulnerability alerts. The PR comparison API returned two changed dependencies and no matching vulnerabilities. GitHub Dependency Review now runs on pull requests alongside the independent scan. The public repository reports secret scanning and push protection enabled, with zero open secret-scanning and Dependabot alerts visible to the current account. This does not establish the absence of secrets or vulnerabilities. No paid security features were enabled.

The scanner generates a local CycloneDX SBOM and scans a local image archive. It downloads advisory databases without sending the image inventory to an external scanning service. The image ID and SBOM hash are reported in CI. The SBOM is ephemeral. Registry digests become available only after an approved publication.

Disposable migration tests exercise V1-to-current upgrades and failure on inconsistent legacy data. Backup checks compare data, migration history, schema and privileges within an isolated database and across separate clusters. Browser smoke checks the packaged application over local HTTP. Production HTTPS, DNS, SMTP, managed backups and target acceptance remain unverified.

## Final hosted result

The current PR head and its hosted result are recorded in the PR description after CI completes. The release decision remains blocked pending owner approval and target evidence.
