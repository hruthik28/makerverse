# V1 closure watch register

The [original intake register](v1-external-intake-register.json) and [blocker register](V1_CURRENT_BLOCKER_REGISTER.md) remain preserved. This companion records the latest [sealed watch](../evidence/closure-watch-20261219T163253Z-6e415402fa324629b2cda30035eb8a01/manifest.json). Release remains BLOCKED.

| Request | Current disposition | Responsible authority | Required closure |
| --- | --- | --- | --- |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized clock authority owner | Provide approved clock lineage, fencing and restart evidence. |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | Deployment security owner | Provide target cursor key custody, rotation, revocation and clock evidence. |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | Deployment owner | Provide authorized target configuration, secret-reference, dependency health and proxy evidence. |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized environment operator | Provide isolated target migration ordering, compatibility, backup and application verification. |
| od07-owner | BLOCKED_OWNER_DECISION | Owner | Record owner approval of OD-07 numerical limits after target evaluation. |
| paper-activation | NOT_AUTHORIZED | Owner | Obtain separate explicit Paper runtime activation authorization. |
| paper-history | NOT_SATISFIED | Evidence custodian | Supply authentic snapshot matching the seventh historical Paper hash. |
| paper-owner | BLOCKED_OWNER_DECISION | Owner | Record explicit OD-PAPER-05 readiness disposition. |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | Deployment security owner | Provide deployed proxy peers, header overwrite, direct access and request-path evidence. |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized environment operator | Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence. |
| release | NOT_AUTHORIZED | Owner | Obtain separate explicit release authorization after all applicable gates pass. |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | Owner and environment operator | Provide authenticated target measurements and approved limits, then verify all measurements against those limits. |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized environment operator | Provide representative target workload, memory and concurrency measurements. |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized environment operator | Provide authorized isolated restore or rollback exercise, irreversible-operation review and recovery objectives. |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | Deployment security owner | Provide target key custody, security behavior and internal findings disposition. |
| shared-assistance | NOT_AUTHORIZED | Owner | Obtain scoped owner authorization for shared assistance and verify implementation. |
| shared-workflow | NOT_AUTHORIZED | Owner | Obtain scoped owner authorization for shared recovery and deletion and verify implementation. |
| visual-owner | BLOCKED_OWNER_DECISION | Owner | Record explicit owner visual disposition against reviewed build. |

No decisions were received. See the [machine-readable companion](v1-closure-watch-register.json) and [owner drafts](decision-drafts-v1/). Paper activation remains separately unauthorized.
