# Historical evidence recovery after PR #11

## Integration and scope

[PR #11](https://github.com/hruthik28/makerverse/pull/11) merged normally at
`fd6a8041ce0d7a79faacb138835bef0330ebcf9c`. Its reviewed head was
`e338f283947906f89a661cf80e3e10c55cb9fcba`. The initial review found
missing regression coverage for changed and missing visual references. Five
focused integrity tests and 42 readiness tests passed after the additional
coverage. All five [PR CI jobs](https://github.com/hruthik28/makerverse/actions/runs/50760079647)
passed. The main [CI run](https://github.com/hruthik28/makerverse/actions/runs/50761475239)
records the integrated checks.

The visual verifier checks the historical index against its original SHA-256
pins and verifies current references independently. It preserves all 89
pending dispositions. Its current-source hashes identify source references
and do not establish new screenshot execution or owner approval.

## Recovery results

The [recovery matrix](evidence/historical-recovery-fd6a804/recovery-matrix.json)
records all seven original targets, the tracked checksum anchors and the
verified local bytes. The original bundles remain in the retained workspace.
They have not been copied into the repository. No historical outputs were
regenerated, and no links were redirected.

| Original target | Local integrity | Provenance limit |
|---|---|---|
| T08–T10 immutable run, 2026-12-06 | 78 run entries and 40 source entries match | Both checksum manifests match tracked historical records |
| QA accessibility run, 2026-12-19 | 99 of 99 files match | Manifest matches the tracked verification record; run and inventory source identities agree |
| T08–T10 run, 2026-12-10 15:13:18 | 87 run entries and 46 source entries match | Both checksum manifests match tracked historical records |
| T08–T10 run, 2026-12-10 15:13:46 | 87 run entries and 46 source entries match | Both checksum manifests match tracked historical records |
| T08–T10 run, 2026-12-10 15:14:12 | 87 run entries and 46 source entries match | Both checksum manifests match tracked historical records |
| AI oracle run, 2026-12-10 13:33:00 | 81 run entries and 43 source entries match | Both checksum manifests match tracked historical records |
| Linux resource log | SHA-256 matches the sealed acceptance-gates manifest | Local measurement only, with no target capacity or owner approval |

The local targets match recorded historical hashes. Independent original
execution custody remains unestablished. The tracked hashes corroborate the
retained bytes and historical observations. They cannot establish who ran
the original commands or whether every historical execution claim was true.

All local Git refs and path history were searched. GitHub searches covered
12 branches, zero tags, 11 PRs and 21 distinct branch or PR tip trees. None
contained the targets. The repository had zero retained Actions artifacts;
its earliest available run postdates the historical campaigns. These searches
cover the available repository records and do not establish the absence of
other external archives.

## Verification on integrated main

The full focused inventory passed every check except
`Test-EvidenceProvenance.ps1`, which still reports seven missing link targets
in a clean repository checkout. Local recovery does not make those targets
available in a clean checkout. Any publication of original bundles requires
review of their contents and an authorized retention decision.

The current visual verifier passed 89 pending references. The scoped current
verification passed. Historical scoped verification remains
`HISTORICAL_PROVENANCE_UNRESOLVED` with
`PINNED_MANIFEST_UNAVAILABLE`. The published prior evidence manifest passed
integrity validation.

The retained fast-track manifest was checked separately against its pinned SHA-256.
Of 58 artifacts, 57 matched exactly and the status document matched its
pinned historical prefix. The read-only historical verifier returned FAIL
on the original workspace because current source and the appended status
document differ from the sealed run. Prior, historical, closure, residual and
provenance seal checks passed. No historical outputs were regenerated.

The evaluator returned `BLOCKED`. The prior complete regression was reused
only after verifying identical evaluator source identity and the original
run-log hash. Its execution remains attributed to the earlier source commit.
The integrated tooling and documentation changes did not alter the evaluator
source scope.

| Evaluator disposition | Count |
|---|---:|
| `PASS_LOCAL` | 20 |
| `IMPLEMENTED_UNVERIFIED` | 1 |
| `BLOCKED_EXTERNAL_EVIDENCE` | 10 |
| `BLOCKED_OWNER_DECISION` | 3 |
| `NOT_AUTHORIZED` | 4 |
| `NOT_SATISFIED` | 4 |
| `NOT_APPLICABLE` | 1 |

`evidence-and-release` remains `IMPLEMENTED_UNVERIFIED`. The original
Paper execution custody and registry discrepancy remain unresolved.

## Evidence and next steps

The [audit manifest](evidence/historical-recovery-fd6a804/manifest.json)
binds the [recovery matrix](evidence/historical-recovery-fd6a804/recovery-matrix.json)
and [verification summary](evidence/historical-recovery-fd6a804/verification-summary.json).
Its SHA-256 is `d04320f7a1f9dd9c7fe787782eb1cdc57e8211d1420dfe2387f714a72f8619c1`.

Retain the original bundles under controlled custody. Review their contents
and obtain authorization before publishing any historical material. If
publication is authorized, verify the original bytes against the pinned
hashes, then rerun the full inventory. Do not create placeholder files.

OD-07 target capacity and numerical approval, OD-PAPER-05 and separate Paper
activation, OR-05 and OR-08 target security, WP14 deployment and recovery,
manual accessibility and physical-device evidence, hosting and operational
ownership, and explicit release authorization remain outstanding.

Production remains `NO_GO`. No deployment, infrastructure provisioning,
production credentials, DNS change, release, or gated capability activation
occurred.
