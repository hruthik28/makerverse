# Post-QA V1 acceptance reconciliation

**Release remains blocked. The current deterministic preflight returned FAILED with exit 1.** The evaluator rejected the pinned regression evidence for 21 local gates because its source identity is older. The historical evaluation recorded PASS_LOCAL for those gates. Neither result grants release authority.

## Evidence and scope

Source identity `source-set-sha256:31c08feff52bc4a681453d22641c652bb588970b5f26517e39ee3562cbc055c2`. The [sealed QA manifest](evidence/qa-accessibility-20261219T132622Z/manifest.json) matches the supplied SHA-256 `6dd72651decf49a366c6bd2d7db02d4a0a1348f42b518be3699ee62ee1ac2d06`. Both Python and PowerShell verifiers passed for 99 files. The 262 source files and changed-file inventory were checked against current bytes or the sealed document snapshots. QA evidence is registered as supplementary in the [evidence graph](closure/POST_QA_EVIDENCE_GRAPH.json).

The QA full regression passed 298 backend and 26 browser tests. Its application source stayed fixed, but the test harness changed during and after the full run. The final five focused tests passed. The evaluator requires a complete source-stable regression record and log for local acceptance. The QA run record cannot supply that contract. No regression was rerun in this campaign. An authorized future complete regression with matching before and after identities and operational probes can supply a new local evidence record. Do not relabel the QA run as such.

## Gate reconciliation

Historical status is the sealed external-closure evaluation. Current status is the actual default preflight. The 21 differences are source-evidence failures, not new product failures or formal owner dispositions. No formal gate transition was authorized. Every other gate retains its recorded state.

| Gate | Historical | Current preflight | Reason |
| --- | --- | --- | --- |
| book-binding-cover-and-fit | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| book-saved-revision-and-exports | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| book-sizes-page-counts-and-signatures | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| brick-catalogue-placements-and-connection-rules | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| brick-inventory-instructions-and-preview | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| brick-saved-identity-history-and-exports | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide approved clock lineage, fencing and restart evidence. |
| cursor-and-key-lifecycle | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide target cursor key custody, rotation, revocation and clock evidence. |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized target configuration, secret-reference, dependency health and proxy evidence. |
| evidence-and-release | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| legacy-data | NOT_APPLICABLE | NOT_APPLICABLE | External legacy dataset is outside current V1 scope under the recorded owner decision. |
| limits-and-load | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide isolated target migration ordering, compatibility, backup and application verification. |
| od07-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION | Record owner approval of OD-07 numerical limits after target evaluation. |
| paper-activation | NOT_AUTHORIZED | NOT_AUTHORIZED | Obtain separate explicit Paper runtime activation authorization. |
| paper-cuts-folds-labels-and-instructions | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| paper-four-families-dimensions-and-topology | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| paper-history | NOT_SATISFIED | NOT_SATISFIED | Supply authentic snapshot matching the seventh historical Paper hash. |
| paper-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION | Record explicit OD-PAPER-05 readiness disposition. |
| paper-pdf-and-svg-zip | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| paper-persistence-and-security | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| paper-runtime | NOT_SATISFIED | NOT_SATISFIED | Implement and verify separately authorized Paper runtime. |
| paper-save-and-canonical-identity | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| paper-sheet-fit-and-estimates | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| password-csrf-and-authorization | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| project-revisions-and-recovery | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide deployed proxy peers, header overwrite, direct access and request-path evidence. |
| proxy-trust-and-secret-redaction | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence. |
| registration-verification-and-reset | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| release | NOT_AUTHORIZED | NOT_AUTHORIZED | Obtain separate explicit release authorization after all applicable gates pass. |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide authenticated target measurements and approved limits, then verify all measurements against those limits. |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide representative target workload, memory and concurrency measurements. |
| responsive-and-accessible-workflows | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized isolated restore or rollback exercise, irreversible-operation review and recovery objectives. |
| schema-and-recovery | PASS_LOCAL | FAILED | Pinned regression belongs to an older source identity. The QA campaign provides supplementary evidence but lacks an accepted complete, source-stable regression record. |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | Provide target key custody, security behavior and internal findings disposition. |
| shared-assistance | NOT_AUTHORIZED | NOT_AUTHORIZED | Obtain scoped owner authorization for shared assistance and verify implementation. |
| shared-assistance-implementation | NOT_SATISFIED | NOT_SATISFIED | Implement and verify authorized shared assistance. |
| shared-workflow | NOT_AUTHORIZED | NOT_AUTHORIZED | Obtain scoped owner authorization for shared recovery and deletion and verify implementation. |
| shared-workflow-implementation | NOT_SATISFIED | NOT_SATISFIED | Implement and verify authorized shared recovery and deletion. |
| visual-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION | Record explicit owner visual disposition against reviewed build. |

## Manual and external handoff

The [manual protocol](closure/MANUAL_ACCESSIBILITY_PROTOCOL.md) covers real speech, keyboard, dialogs, announcements, native zoom and physical tablet use. All human-operated scenarios remain NOT EXECUTED. Automated QA provides scoped evidence only.

The [18-request handoff](closure/POST_QA_EXTERNAL_HANDOFF_20261219.md) records required roles, formats, existing preparation and outstanding actions. No owner decisions or target observations were accepted. The historical Paper hash remains unmatched. A limitation decision alone cannot satisfy the current exact-hash provenance check.

## Release preflight and boundaries

The evaluator ran offline and returned exit 1. The 10 external-evidence, 3 owner-decision, 4 authorization, 4 unsatisfied and 1 not-applicable states remain distinct. Production clock authority was never provisioned or contacted. The migration initializes the watermark FENCED and the runtime requires an already provisioned lineage. Paper integration defaults to false and its controller requires the disposable profile. These are source/configuration checks, not observations of a target environment.

[Evidence package](evidence/post-qa-reconciliation-20261219T140054Z/) contains the evaluator output, gate mapping, handoff, protocol, integrity checks and historical byte verification. No target connections, deployment, migrations, Paper activation or Git operations were performed.


## Registered preflight

The existing [acceptance evidence graph](../ops/readiness/evidence.json) now includes a supplementary link to the reconciliation graph. Its authoritative records remain unchanged. The [registered preflight](evidence/post-qa-reconciliation-20261219T140054Z/registered-preflight/evaluation.json) returned exit 1 with the same 43 gate results. The original graph bytes are preserved in the new package. This registration does not make the QA run an accepted complete regression.
