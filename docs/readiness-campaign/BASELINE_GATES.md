# Production readiness baseline gate inventory

Source commit `44282afd6c7ffeead2de5d320192002d5e66b74a`.

This inventory records registered criteria and checked artifact hashes. It grants no acceptance or authorization.
Evaluator result: COMPLETED.

| Gate | Kind | Evaluator status | Required closure |
| --- | --- | --- | --- |
| paper-four-families-dimensions-and-topology | local | FAILED | Run complete regression for Paper four families, dimensions and topology. |
| paper-cuts-folds-labels-and-instructions | local | FAILED | Run complete regression for Paper cuts, folds, labels and instructions. |
| paper-sheet-fit-and-estimates | local | FAILED | Run complete regression for Paper sheet fit and estimates. |
| paper-pdf-and-svg-zip | local | FAILED | Run complete regression for Paper PDF and SVG ZIP. |
| paper-save-and-canonical-identity | local | FAILED | Run complete regression for Paper save and canonical identity. |
| paper-persistence-and-security | local | FAILED | Run complete regression for Paper persistence and security. |
| book-sizes-page-counts-and-signatures | local | FAILED | Run complete regression for Book sizes, page counts and signatures. |
| book-binding-cover-and-fit | local | FAILED | Run complete regression for Book binding, cover and fit. |
| book-saved-revision-and-exports | local | FAILED | Run complete regression for Book saved revision and exports. |
| brick-catalogue-placements-and-connection-rules | local | FAILED | Run complete regression for Brick catalogue, placements and connection rules. |
| brick-inventory-instructions-and-preview | local | FAILED | Run complete regression for Brick inventory, instructions and preview. |
| brick-saved-identity-history-and-exports | local | FAILED | Run complete regression for Brick saved identity, history and exports. |
| registration-verification-and-reset | local | FAILED | Run complete regression for Registration, verification and reset. |
| password-csrf-and-authorization | local | FAILED | Run complete regression for Password, CSRF and authorization. |
| cursor-and-key-lifecycle | local | FAILED | Run complete regression for Cursor and key lifecycle. |
| proxy-trust-and-secret-redaction | local | FAILED | Run complete regression for Proxy trust and secret redaction. |
| project-revisions-and-recovery | local | FAILED | Run complete regression for Project revisions and recovery. |
| schema-and-recovery | local | FAILED | Run complete regression for Schema and recovery. |
| responsive-and-accessible-workflows | local | FAILED | Run complete regression for Responsive and accessible workflows. |
| limits-and-load | local | FAILED | Run complete regression for Limits and load. |
| evidence-and-release | local | FAILED | Run complete regression for Evidence and release. |
| visual-owner | owner | BLOCKED_OWNER_DECISION | Record explicit owner visual disposition against reviewed build. |
| resource-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide representative target workload, memory and concurrency measurements. |
| od07-owner | owner | BLOCKED_OWNER_DECISION | Record owner approval of OD-07 numerical limits after target evaluation. |
| cursor-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide target cursor key custody, rotation, revocation and clock evidence. |
| proxy-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide deployed proxy peers, header overwrite, direct access and request-path evidence. |
| security-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide target key custody, security behavior and internal findings disposition. |
| clock-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide approved clock lineage, fencing and restart evidence. |
| recovery-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized isolated restore, RPO/RTO, monitoring and cleanup evidence. |
| paper-owner | owner | BLOCKED_OWNER_DECISION | Record explicit OD-PAPER-05 readiness disposition. |
| paper-activation | authorization | NOT_AUTHORIZED | Obtain separate explicit Paper runtime activation authorization. |
| shared-assistance | authorization | NOT_AUTHORIZED | Obtain scoped owner authorization for shared assistance and verify implementation. |
| shared-workflow | authorization | NOT_AUTHORIZED | Obtain scoped owner authorization for shared recovery and deletion and verify implementation. |
| paper-history | provenance | NOT_SATISFIED | Supply authentic snapshot matching the seventh historical Paper hash. |
| legacy-data | applicability | NOT_APPLICABLE | External legacy dataset is outside current V1 scope under the recorded owner decision. |
| release | authorization | NOT_AUTHORIZED | Obtain separate explicit release authorization after all applicable gates pass. |
| paper-runtime | local | NOT_SATISFIED | Implement and verify separately authorized Paper runtime. |
| shared-assistance-implementation | local | NOT_SATISFIED | Implement and verify authorized shared assistance. |
| shared-workflow-implementation | local | NOT_SATISFIED | Implement and verify authorized shared recovery and deletion. |
| deployment-configuration | target | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized target configuration, secret-reference, dependency health and proxy evidence. |
| migration-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide isolated target migration ordering, compatibility, backup and application verification. |
| rollback-target | target | BLOCKED_EXTERNAL_EVIDENCE | Provide authorized isolated restore or rollback exercise, irreversible-operation review and recovery objectives. |
| resource-policy-comparison | resource-policy | BLOCKED_EXTERNAL_EVIDENCE | Provide authenticated target measurements and approved limits, then verify all measurements against those limits. |
