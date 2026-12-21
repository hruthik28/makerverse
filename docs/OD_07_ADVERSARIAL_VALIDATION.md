# OD-07 adversarial validation plan

## Scope and evidence

The [boundary design](OD_07_EXECUTION_BOUNDARY.md) is a proposal. The synthetic tests in `ops/release-dependencies/test_od07_boundary_design.py` exercise decisions in a local model using public fixture values and a disposable SQLite ledger. They do not launch a collector, resolve names, contact a target, enforce OS isolation, or establish operational security. The fixture MAC is only a test mechanism. Real signatures, a durable trusted service and independent platform tests remain necessary.

Run from the repository root

~~~sh
python -B -m unittest discover -s ops/release-dependencies -p test_od07_boundary_design.py -v
~~~

## Threat and acceptance matrix

| Threat | Local model | Required independent validation before execution |
| --- | --- | --- |
| Replay or concurrent reservation | Eight contenders, unique nonce and target lease; consumed nonce survives lease release. | Prove transactional uniqueness, fencing, revocation and crash recovery across controllers. |
| Policy, collector, workload or source substitution | Scope mismatch and invalid fixture authentication rejected. | Replace each actual signed object and image between validation and launch; verify immutable snapshots. |
| Credential inheritance | Explicit environment allowlist excludes synthetic host values. | Inspect guest environment, process arguments, mounts, logs and credential expiry on each OS. |
| Unauthorized destination | Model rejects changed address, port and redirect. | Test external firewall, DNS rebinding, TLS identity, metadata access and redirect enforcement. |
| Resource exhaustion | Model rejects output, time and process limit violations. | Exercise bounded output, CPU, memory, process and disk limits on disposable guests. |
| Process-tree escape | Cleanup state requires guest stop, credential revocation and scratch accounting. | Verify termination of descendants and guest on Linux and Windows, including controller loss. |
| Interrupted execution | Interrupted state cannot be accepted as complete. | Kill the controller during reservation, launch, transfer and teardown; reconcile orphaned guests. |
| Partial or mutated evidence | Changed bytes produce different hashes. | Reject incomplete inventories, unsafe paths, mutation during transfer and missing independent telemetry. |
| Forged receipt or fabricated telemetry | Invalid fixture authentication, mismatched telemetry and failed cleanup rejected. | Verify protected signing keys, independent telemetry, trust rotation and revocation. |
| False cleanup claim | Independent cleanup must succeed in the model. | Observe guest termination, credential revocation and network isolation outside the collector. |
| Compromised runner or signing key | No local model establishes trust in a compromised authority. | Separate controller and telemetry trust, revoke compromised keys, quarantine affected receipts and require independent review. |
| Evidence custody | No local model establishes custody. | Verify authenticated transfer, receiver hashes, immutable records and restricted retention. |

Tests of actual enforcement require separate authorization and approved disposable infrastructure. A passing model cannot satisfy OD-07 or WP12.

## Source identity and dependency discovery

The design is based on PR #13 head `a42d5227ce56b5e2cae389fa06ef01f55b290cbe`. SHA-256 values below are of committed Git blob bytes at that head. They identify reviewed source, not execution evidence.

| Source | SHA-256 |
| --- | --- |
| `ops/release-dependencies/target_capacity.py` | `c175536c222407e1dddf863cd621c705be20e81d94e2a3121a88f603cf6a6530` |
| `ops/release-dependencies/workloads.json` | `daea5102d6a039578690921dc2bab8904eb48686a681f793d0b49510c194a389` |
| `ops/release-dependencies/capacity.py` | `f32d864f336054009ae2131d964b062bca9daa74b57fae9abc10f09193ca023d` |
| `ops/release-resolution/coverage.py` | `f8f959a38ca31320eec1528f2d3d9d883e090daec7a36f97b23bbcd081e7c290` |
| `.github/workflows/ci.yml` | `a092c882a65c0d0389f8a736d114cac368ee2b6924eb9e7f71931ed9077f32a9` |

Graphify AST extraction of the three Python source files identified the CLI guard, scope verification and evidence replay paths. Source inspection confirmed `main` rejects `run`, `authorize` checks a signed scope without a global consumption ledger, and `verify_snapshot` returns `authorityVerified=False`. Graph edges are discovery aids, and the source is authoritative. No graph output or private evidence is published.
