# V1 final 21-gate closure campaign

## Outcome

The current AI-only evaluator reproduces 43 dispositions across 18 requests. Release remains **BLOCKED**. No gate transition was justified. The [gate-by-gate report](V1_FINAL_GATE_BY_GATE_DISPOSITION.md) records the original requirement, dependency, investigation, remaining action and production effect for each outstanding gate.

| Disposition | Count |
| --- | ---: |
| PASS_LOCAL | 22 |
| BLOCKED_EXTERNAL_EVIDENCE | 11 |
| BLOCKED_OWNER_DECISION | 1 |
| NOT_AUTHORIZED | 4 |
| NOT_SATISFIED | 4 |
| NOT_APPLICABLE | 1 |
| FAILED | 0 |

The 21 reviewed dispositions comprise 20 open gates and one justified applicability exclusion. The previous assessment's final dispositions form the comparison baseline. The historical canonical manifest was checked for byte integrity and run links. Its old evaluation cannot be replayed against current source. The current canonical and residual packages were verified against current identities and the AI-only assessment was replayed.

## Local work and evidence limits

The focused disposable timing probe measured 20 requests per workload and concurrency level. Session and Book calculation requests succeeded at concurrency one and four. Servlet durations and PostgreSQL statement durations were collected separately. Database observations include background activity, overlap under concurrency and logging overhead. They do not establish exclusive per-request application time or hosted capacity.

| Workload | Concurrency | Client p95 ms | Servlet p95 ms | Database statement p95 ms |
| --- | ---: | ---: | ---: | ---: |
| Session | 1 | 30.975 | 17.376 | 0.239 |
| Session | 4 | 54.033 | 45.044 | 23.092 |
| Book calculation | 1 | 28.045 | 19.385 | 0.338 |
| Book calculation | 4 | 34.427 | 28.428 | 1.846 |

The disposable stack used the guarded local runner and its built-in migrations. The runner removed its resources. A subsequent local Docker inventory found no containers, networks or volumes for the identified project. An initial sandbox attempt was denied access to the Docker pipe before creating resources. The successful retry used the local Docker endpoint.

The [residual report](V1_FINAL_RESIDUAL_DEFECT_REPORT.md) remains the source for the 20,000-project query plans, 2,000-placement rendering results, export lifecycle observations, image scans and rebuild comparison. Existing query plans were correct on tested pages. Trial indexes increased write cost and require separate migration approval. Whole-scene translation improved substantially while single edits at 2,000 placements remained about 45 FPS. Disconnect during synchronous generation still lacks cancellation propagation. Worker limits and shutdown cancellation bound the observed risk.

The runtime image scan recorded 26 medium and 4 low findings, including a rejected candidate. Native reachability and deployed exposure remain unproven. The separate build scan recorded 49 medium and 7 low findings. Clean rebuilds matched application JAR hashes and installed package versions. Docker image IDs differed, so bit-for-bit image reproducibility remains unverified.

The host reports Oracle JDK 21.0.8 and Maven 3.9.11. Oracle's [JDK 21 release notes](https://www.oracle.com/java/technologies/javase/21all-relnotes.html) list subsequent security updates. Use a maintained approved JDK for host builds and reassess host patching and licensing before relying on it. No host installation was changed. The pinned container build remains the verified build path.

Automated accessibility and responsive evidence remains in the canonical Playwright campaign. Screen-reader experience and physical-device behavior remain unverified. No formal WCAG certification is claimed. The AI-only model does not require participant observation.

## Remaining authority

The [authorization and target evidence handoff](V1_REMAINING_AUTHORIZATION_AND_TARGET_EVIDENCE.md) specifies the required observations and separate approvals. The [OD-07 decision record](V1_FINAL_CLOSURE_DECISION_RECORD.md) is pending. No production connection, target exercise, deployment, release, Paper activation or change to production settings occurred.

## Sealed campaign and verification

The [campaign manifest](evidence/final-closure-65d521ec147c458f8178730fa1cb4409/manifest.json) has SHA-256 `2b438da7bdc8d44f3714ec7ce1f817e2ec15a753b46ada40809c2e4619406780`. The [check record](evidence/final-closure-65d521ec147c458f8178730fa1cb4409/checks.json) contains ten successful focused checks. The [discovery inventory](evidence/final-closure-65d521ec147c458f8178730fa1cb4409/discovery.json) found no submissions in the designated inboxes or candidate signed records in the searched project documentation. No external source was contacted.

Source identity `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697`. Automation identity `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`.

Verify from the repository root with
```powershell
python -B ops/final-closure/closure.py verify docs/evidence/final-closure-65d521ec147c458f8178730fa1cb4409 --sha256 2b438da7bdc8d44f3714ec7ce1f817e2ec15a753b46ada40809c2e4619406780
```

The canonical regression was already sealed and current. It records 303 backend tests, 28 live Playwright tests and 19 frontend unit tests. The application source did not change during this campaign, so the broad regression was not repeated.

The independent verification command above completed successfully. It checked the campaign inventory and hashes, replayed the current baseline, and confirmed all 43 gates and 18 requests. The focused checks covered intake, target evidence, evaluator, resource, security handoff, security configuration, recovery, migration catalog, historical Paper search and the new closure tests.
