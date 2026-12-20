# V1 blocker elimination report

## Outcome

The complete authorized local campaign passed. Release remains **BLOCKED**. No gate changed its final status compared with the prior operational-readiness campaign. The work closed local evidence and verification defects while retaining all external and authorization gates.

## Corrections and verification

| Local issue | Correction and verification |
| --- | --- |
| Unsigned or misattributed authority intake | Scoped RSA signatures, pinned policy, environment and action binding, expiry checks and adversarial tests in `ops/readiness/evaluate.py` and `test_evaluate.py`. |
| Target PASS claims without substantive submissions | Gate-specific observations, required evidence, cleanup and specialized validators in `ops/readiness/target_submission.py` and the target schemas and tests. |
| Manifest downgrade and tooling identity gaps | Paired manifest and run schemas, automation fingerprint, version records and interruption checkpoints in `verify_evidence.py`, `automation_identity.py` and `run_campaign.py`. |
| Stale visual review references and limited authenticated states | Preserved the historical index, generated a separate current index and captured responsive authenticated workflows through Playwright. Collector and image integrity tests passed. |
| Application pressure evidence absent | Added bounded live pool saturation and tmpfs memory probes in `Test-DisposableOperations.ps1` and matching checks in `operations.py`. The final disposable run demonstrated failure and recovery. |
| Export output retention and target intake gaps | Added opt-in Linux collection and retained synthetic export outputs with correctness checks. The local benchmark passed. Target execution remains unverified and requires authorization. |
| Historical Paper provenance | Verified the later manifest chain and searched workspace files and archive members. Six later hashes corroborate evolution. The seventh original snapshot remains unavailable. |
| Security evidence parsing | Added duplicate-field, timestamp and configuration validation with negative tests. Focused PowerShell security and recovery checks passed. |

## Gate comparison

Compared with the verified prior package, 0 of 43 gate statuses changed. Local evidence improvements do not grant owner or target acceptance. The [final status](V1_FINAL_ACCEPTANCE_STATUS.md) lists all outstanding inventory rows and their causes.

## Evidence and verification

- Final [manifest](evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/manifest.json) SHA-256 `ae9ca87a8b8495400c93f8ff8206b9684a5bf873979dc1969161ef7ab9e1312a`.
- Source before and after `source-set-sha256:35220da7c1c602d551ee002efdae65b5c80d7ee198d17a58b2610b0bebb0dd6e`.
- Automation before and after `automation-sha256:47081463e0a7cdf5fe39beb735653ff3dcdd35b1fb4ecb65841e0e10a80fc7df`.
- Full regression exit code 0. Seven campaign stages passed. Independent manifest verification exited 0 with PASS_LOCAL.
- 298 backend tests, 20 live browser tests, 13 frontend unit tests, 19 Flyway migrations, 36 readiness tests and 14 focused check commands passed. The resource run retained four local measurement records.
- Cleanup passed for the identified disposable project. A known-signature scan of package text found zero findings. The scanner excludes binary images and does not establish absence of every possible secret.
- The first full campaign failed on missing report links. Subsequent runs withheld acceptance after tooling changed during verification. Their packages remain preserved. The final run used stable tooling.

## Historical baseline

The original [operational-readiness manifest](evidence/operational-readiness-6ea9193e575a41e0a724c03f07f637cd/manifest.json) matched the supplied SHA-256 `25c5914adab3e82dfbbb8bbbe58395d80f22611cd2b333d65bdc9df5c0baca6b` and passed the documented verifier before changes. Its source identity was `source-set-sha256:7e2528da9e6383cd76d8096adeecf3d54c1d90bdf09c4bec5db13975a7f4e919`. It is historical evidence and no longer matches the current source. [Pre-campaign handoff snapshots](evidence/pre-campaign-handoffs-73e56428e41f418eb007c98ba8478544/manifest.json) preserve the prior referenced documents and their hashes.

## Scope and next run

No further locally authorized implementation blocker was identified within the approved scope. Target collection, owner decisions and separately gated Paper and shared implementation remain outstanding. No external certification is claimed. The target collector has focused synthetic tests and has not run on an authorized target environment.

```powershell
pwsh -NoProfile -File ops/readiness/Invoke-V1Acceptance.ps1
```

Exit 2 represents a locally verified campaign with release blocked. Exit 1 represents a failed campaign or integrity check.
