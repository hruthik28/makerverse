# Paper V1 activation readiness — 2027-01-02

**BLOCKED.** Paper remains in V1. Protected runtime stays disabled and production remains NO_GO. This report describes disposable local verification, not hosted acceptance or owner approval.

## Implementation and verification

- Restored the sanctioned disposable Compose environment by starting the installed Docker Desktop engine. The local engine was stopped and its named pipe unavailable. No hosted infrastructure was changed.
- Fixed the revision SVG download to return a ZIP containing the sheet SVG and a revision-bound manifest. Previously the endpoint returned raw SVG with a ZIP filename. Added a fingerprint and archive regression test.
- Added a real browser journey covering four geometry families, invalid input, save, restore, PDF and SVG ZIP download, logout/login, reopening, refresh and cross-account denial. The existing disposable integration suite also checks transaction, ownership, tamper and recovery behavior.
- Corrected a truncated historical registry SHA-256 to match the pinned manifest. No historical artifact or record was rewritten.
- Strengthened the Paper owner dependency graph and added activation-scope rejection tests.

## Evidence

The [sealed evidence directory](../evidence/paper-final-20270102/) contains the source-bound regression receipt, sanitized result lines, focused checks, provenance audit, 43-gate ledger and SHA-256 manifest. The receipt distinguishes filtered evidence from the uncommitted raw diagnostic log. All results are local or disposable. See the receipt for the exact counts and command.

The retained historical snapshot has SHA-256 `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`. The pinned manifest agrees and the Git object search found one matching blob with no reachable original-path commit. This establishes byte identity, not original execution custody. The custodian must supply execution-to-source evidence or the product owner must sign a formal provenance exception.

## Remaining authority

The [authority matrix](PAPER_V1_AUTHORITY_EXECUTION_20270102.md) identifies the required records and dependencies. The database custodian and clock authority must authorize the scoped recovery, TLS, session-affinity and clock work. The key custodian and deployment/security owner must provide genuine candidate-bound key, ingress, security and resource evidence, including the ten approved limits. The database custodian and deployment operator must provide recovery, migration and rollback evidence. The product owner must decide OD-PAPER-05 against those records, and the deployment owner must separately authorize activation for the exact candidate and window.

No hosted writes, SSL changes, clock initialization, deployment or activation were performed. Local tests do not establish target capacity or historical custody.