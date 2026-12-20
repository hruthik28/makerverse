# Current V1 blocker register

Release remains BLOCKED. This companion preserves the [canonical pinned register](BLOCKER_REGISTER.md) and records the current evaluator dispositions. The [request register](v1-external-intake-register.json) covers the 18 external and decision requests.

| Gate | Disposition | Remaining requirement | Responsible role |
| --- | --- | --- | --- |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | Provide approved clock lineage, fencing and restart evidence. | Authorized clock authority owner |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | Provide target cursor key custody, rotation, revocation and clock evidence. | Deployment security owner |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized target configuration, secret-reference, dependency health and proxy evidence. | Deployment owner |
| legacy-data | NOT_APPLICABLE | External legacy dataset is outside current V1 scope under the recorded owner decision. | Owner if scope changes |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | Provide isolated target migration ordering, compatibility, backup and application verification. | Authorized environment operator |
| od07-owner | BLOCKED_OWNER_DECISION | Record owner approval of OD-07 numerical limits after target evaluation. | Owner |
| paper-activation | NOT_AUTHORIZED | Obtain separate explicit Paper runtime activation authorization. | Owner |
| paper-history | NOT_SATISFIED | Supply authentic snapshot matching the seventh historical Paper hash. | Evidence custodian |
| paper-owner | BLOCKED_OWNER_DECISION | Record explicit OD-PAPER-05 readiness disposition. | Owner |
| paper-runtime | NOT_SATISFIED | Implement and verify separately authorized Paper runtime. | Owner then authorized implementation |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | Provide deployed proxy peers, header overwrite, direct access and request-path evidence. | Deployment security owner |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence. | Authorized environment operator |
| release | NOT_AUTHORIZED | Obtain separate explicit release authorization after all applicable gates pass. | Owner |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | Provide authenticated target measurements and approved limits, then verify all measurements against those limits. | Owner and environment operator |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | Provide representative target workload, memory and concurrency measurements. | Authorized environment operator |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized isolated restore or rollback exercise, irreversible-operation review and recovery objectives. | Authorized environment operator |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | Provide target key custody, security behavior and internal findings disposition. | Deployment security owner |
| shared-assistance | NOT_AUTHORIZED | Obtain scoped owner authorization for shared assistance and verify implementation. | Owner |
| shared-assistance-implementation | NOT_SATISFIED | Implement and verify authorized shared assistance. | Owner then authorized implementation |
| shared-workflow | NOT_AUTHORIZED | Obtain scoped owner authorization for shared recovery and deletion and verify implementation. | Owner |
| shared-workflow-implementation | NOT_SATISFIED | Implement and verify authorized shared recovery and deletion. | Owner then authorized implementation |
| visual-owner | BLOCKED_OWNER_DECISION | Record explicit owner visual disposition against reviewed build. | Owner |

The 21 local gates remain PASS_LOCAL. No owner or target approval was received. The OR-06 exclusion remains NOT_APPLICABLE. Use the [criterion matrix](V1_CRITERION_VALIDATION_MATRIX.md) for validation.
