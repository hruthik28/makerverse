# Paper provenance and inactive-runtime review

The retained snapshot has SHA-256
`3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`
and Git blob ID `7909a59be06d8545f607603c247215f5ea52f406`.
Both were recomputed from the retained bytes. The original pinned manifest
matches these bytes. The recovered blob alone does not establish execution
custody. The current registry agrees with the pinned manifest; the signed disposition must still include the registry reconciliation reference.

The historical audit's workspace search does not recognize the retained
.snapshot extension as the original Java filename. Its no-match result is
therefore not evidence that the retained bytes are missing. Preserve all
original manifests and the recovered snapshot.

## Technical scope

Paper V1 remains in scope. The existing
`PaperProjectPersistencePostgresIntegrationTest.paperRevisionRejectsTamperedStoredFingerprint`
checks stored fingerprint rejection and foreign ownership in a disposable
database. The `PaperProjectControllerFeatureFlagTest` checks the route gate.
The application defaults `MAKERVERSE_PAPER_INTEGRATION_ENABLED` to false.
Local tests cannot establish target capacity, ingress, key custody or owner
approval.

## Required disposition

The evidence custodian must establish the original execution-to-source
association and document registry reconciliation, or the product owner
must record an explicitly accepted provenance exception under the governing
process. The product owner must separately assess OD-PAPER-05 against target
security and resource evidence. Activation requires a further scoped
authorization. Until then OD-PAPER-05 is NOT SATISFIED, protected runtime
remains disabled, and production remains NO_GO.

## Reproduce the byte check

Run `git hash-object docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot`
and compute SHA-256 on the same file. The existing historical audit can be
run with `python -B ops/readiness/audit_paper_history.py`. This review records
no new owner approval or hosted execution.
