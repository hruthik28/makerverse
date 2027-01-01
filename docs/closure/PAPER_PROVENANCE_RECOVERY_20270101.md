# Paper historical source recovery

The pinned original Paper manifest identifies SHA-256
`3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`.
The full local Git object audit found one matching blob. Its exact bytes are
preserved in [the recovered snapshot](../evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot).
The Git object ID is `7909a59be06d8545f607603c247215f5ea52f406`.

The snapshot matches the pinned manifest's bytes. The audit found no reachable
commit associating that blob with the recorded source path. The separate
registry hash differs from the pinned manifest. Original execution custody
remains unverified. The evidence custodian must establish the execution
association and resolve the registry discrepancy through the approved process.
Preserve all original manifests. This recovery does not satisfy OD-PAPER-05.

Recheck the snapshot with `Get-FileHash -Algorithm SHA256 -LiteralPath` and
compare with the pinned manifest. Run `python -B ops/ci/audit_paper_git_objects.py`
to inspect the local object store. A fresh clone may not retain the orphan
object, so the recovered snapshot is retained separately.
