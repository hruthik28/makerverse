# V1 automated assurance review

This is an internal AI-assisted review of the local automation and its evidence. It provides no third-party certification or owner approval.

| Review | Finding and verification |
|---|---|
| Acceptance logic | Local, target, owner and authorization evidence use separate gate kinds. Tests exercise missing records, dependency cycles, expired evidence, unknown statuses and release approval with an unsatisfied dependency. |
| Evidence integrity | Hashes, safe paths, duplicate JSON fields, source identity, timestamps and complete regression counts are checked. Tests modify and remove artifacts and reject duplicate or unlisted entries. Registry snapshots preserve the evaluated gate definitions. |
| Security and authorization | Authority records require an independently supplied policy digest and exact evidence bindings. Malformed decisions and expired attestations are rejected. A digest supplied by the same party that made a claim cannot establish independent authenticity. The controlled authority channel remains essential. |
| Resource evaluation | The local summary reports measurements and throughput. Approved limits are compared only against authenticated target measurements with a separately pinned OD-07 decision. Synthetic tests cover exceeded and malformed limits. No approved limit is supplied. |
| Visual automation | The collector verifies PNG integrity, dimensions, the full screen and viewport inventory, regression identity and capture times. Browser assertions cover axe checks, keyboard focus, overflow and selected control separation. Subjective review remains owner-controlled. Paper images are prototype samples and the private Paper HTTP checks do not authorize a general workspace. |
| Operational readiness | The first outage probe verified readiness recovery. A subsequent connection-limit probe exposed local PostgreSQL authentication behavior. The corrected loopback probe uses an ephemeral credential and was tested in a separately labelled disposable database. The full campaign also tests backup and restore failure paths. Host memory exhaustion and application pool saturation remain outside the live probe. |
| Release gating | Release depends on studio, security, target configuration, migration, rollback, recovery, resource and decision gates. Synthetic tests reject release with missing authorization or unsatisfied dependencies. The current disposition remains BLOCKED. |

The evaluator initially rejected a successful browser run whose duration was expressed in minutes. The parser now accepts the recorded Playwright duration formats and the regression test covers the minute form. The corrected preflight and package verification passed.

The historical seventh Paper source hash was searched in workspace files and archives. No matching snapshot was found. The recorded hash remains unresolved and original evidence is preserved. See the [blocker register](closure/BLOCKER_REGISTER.md) for closure responsibilities.

Graphify was refreshed and its operational and evidence dependency findings were checked against the source. Its SQL extractor was unavailable for 23 SQL files. The migration catalog checks the actual SQL files and the disposable Flyway run validates ordering and checksums. Graph output alone does not establish migration compatibility.

The complete campaign and evidence verifier record actual executions. Target observations, owner decisions, Paper activation and production release remain separately authorized.
