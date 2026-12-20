# WP14 acceptance and evidence procedure
## Gates-exhaustion campaign — 2026-12-18

Validate the [campaign manifest](evidence/wp14-20261218-campaign/manifest.json) and [blocker register](evidence/wp14-20261218-campaign/blocker-register.json) with the commands below, substituting the campaign directory. The register covers nine non-PASS rows, comprising 5 BLOCKED, 3 NOT AUTHORIZED and 1 NOT SATISFIED. The schema-v2 manifest returns exit 2. The validators check structure, scope, hashes and references, not the truth of target evidence or owner approval. The older local manifest and the v1 campaign snapshots remain historical.

WP14 remains in progress. The [release criteria](RELEASE_CRITERIA.md#target-v1-release-gates) and [local evidence crosswalk](PHASE_7_ACCEPTANCE_EVIDENCE.md#v1-release-criterion-crosswalk--local-evidence-only) control the assessment. This procedure does not authorize deployment or release.

## Evidence collection

1. Run the sanctioned disposable regression from the repository root with `.\frontend\scripts\test-e2e.ps1`. Retain sanitized output, the exact source revision identifier, environment, timestamps, test counts/skips, migration and cleanup results. Record frontend build and unit results separately. Record failures as failures.
2. Map each row below to actual evidence. Preserve the original evidence and its SHA-256 in controlled storage. Record a separate owner disposition referencing the exact evidence version. Any skipped, absent, out-of-scope or failed check remains blocked unless the owner has explicitly approved non-applicability.
3. Gather authorized target-equivalent workload, operational recovery, proxy, key custody, clock and deployment evidence using the relevant procedures. Record target results separately from local results. No production access or release is authorized by this procedure.
4. Validate the offline manifest with `.\ops\verification\Test-WP14Evidence.ps1 -ManifestPath <manifest-path>`. Run synthetic tests with `.\ops\verification\Test-WP14Evidence.Tests.ps1`. Requires PowerShell 7.5+. Exit 0 verifies structure, complete row IDs and artifact hashes only. Exit 1 rejects malformed or inconsistent input. Exit 2 indicates a failed or blocked row. Check underlying evidence and owner dispositions manually; a reference string cannot authenticate approval.
5. Submit the complete evidence to the owner for explicit release disposition. Keep release blocked while any required evidence, applicable gate, or authorization is missing.

## Manifest format

The current JSON object has `schemaVersion` 2, `environment` `local-disposable`, `runReference`, `rows` and explicit `counts`. Each row has `id`, `status`, `artifact` (a flat filename beside the manifest), `sha256`, and `dispositionReference`. The validator checks hashes, counts, exactly one row per ID and the current scoped dispositions. PASS, FAIL, BLOCKED, NOT_AUTHORIZED, DEFERRED, NOT_SATISFIED and NOT_APPLICABLE are distinct states. Only the reviewed scope or FAIL is accepted by the current policy. A change in disposition requires review and a corresponding scope update. Use references to controlled evidence, never credentials or raw user data.

For the earlier local run, `docs/evidence/wp14-20261218-local/blocker-register.json` records the next action and source reference for each blocked row. The same command applies to the campaign directory identified above. Run `.\ops\verification\Test-WP14Blockers.Tests.ps1` for synthetic rejection cases. Success establishes register coverage and reference existence only; the linked evidence and owner decisions still require review. Both manifests remain blocked (exit 2).

| ID | Required evidence |
|---|---|
| paper | Four approved digital families, geometry, layout, validation, instructions and artifacts; runtime gate separately evidenced. |
| book | Approved digital calculation, bindings, fit and boundary tests; deferred outputs explicitly scoped. |
| brick | Synthetic catalogue, transformations, validation, inventory, stages, exact saved revision and export. |
| shared-assistance | Approved capability scope and authorization; absent authorization remains blocked. |
| project-workflow | Owner-scoped lifecycle, listing, navigation and applicable feature gates. |
| conflict-recovery | Concurrent saves, replay, uncertain outcome and authorized recovery behavior. |
| retention | Retention boundaries, immutable evidence and fenced clock. |
| stack | Reproducible builds, dependency inventory and deterministic calculations. |
| authentication | Registration, verification, sessions, reset, CSRF and Origin. |
| access-control | Owner isolation, least privilege, encryption, trusted proxy and key lifecycle. |
| export-resources | Complete deterministic artifacts, failure behavior, limits and target workload evidence. |
| accessibility-visual | Automated accessibility, responsive and keyboard tests, implemented-state visual disposition. |
| migration-recovery | Clean/upgrade/rollback/repeat migration, backup/restore, target objectives and operations. |
| security-release | Internal security evidence, applicable external assurance, owner disposition and separate release approval. |

## Local manifest execution — 2026-12-18

The [local criterion manifest](evidence/wp14-20261218-local/manifest.json) passed structural and hash checks and returned exit 2 because nine rows remain blocked. Five rows record scoped local PASS evidence. The pending disposition references do not represent owner approval. The focused validator suite passed 9/9 scenarios, including strict numeric schema version and duplicate JSON field rejection. The validator hardening and synthetic checks ran separately after the full application regression.
