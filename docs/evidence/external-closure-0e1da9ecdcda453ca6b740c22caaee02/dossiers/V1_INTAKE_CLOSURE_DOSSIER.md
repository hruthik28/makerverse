# V1 controlled intake closure dossier

## Result and scope

**BLOCKED.** The historical campaign requested 18 decisions or evidence items. Its decision and authority-reference fields are null for all 18. The request file is preparation material and confers no authority.

The inspected JSON files under `docs/evidence`, `docs/closure` and `ops/readiness` contained no authority envelopes with all of `signature`, `keyId` and `authorityIdentity`, and no version 2 trust policy containing keys and records. This is a repository inventory, not a statement about records held in an external authority system. No independent policy pin or target authorization was supplied for this audit. Do not manufacture either.

The [baseline manifest](../evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/manifest.json) matches the supplied SHA-256 `ae9ca87a8b8495400c93f8ff8206b9684a5bf873979dc1969161ef7ab9e1312a`. Its 18 requests reference seven distinct non-evidence documents. The blocker register was updated for this campaign. Its original bytes and the other six references are preserved in the external package's `baseline-references.json` mapping. The baseline verifies using `ops/external-closure/verify_baseline.py` with that mapping.

## Request-by-request disposition

The statuses below are the historical request statuses. Each closure requires current evidence and the applicable authority. The linked [owner register](../OWNER_DECISIONS.md) records earlier bounded decisions. Those decisions retain their stated scope.

| Gate | Historical status | Required source and scope |
| --- | --- | --- |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized target operator verifies lineage, fencing, restart and unavailable authority under the [security handoff](SECURITY_TARGET_HANDOFF.md). |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized target operator verifies custody, rotation, revocation, retained decryption, nonce and clock behavior. |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | Authorized target operator supplies redacted configuration, secret references, health and proxy observations. |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized operator supplies isolated migration ordering and application compatibility, verified backup, irreversible-operation review and cleanup. |
| od07-owner | BLOCKED_OWNER_DECISION | Owner approves the exact numerical limits after target evaluation. OD-07 currently authorizes evaluation of candidates. See [resource handoff](resource.md). |
| paper-activation | NOT_AUTHORIZED | Separate owner authorization identifies the exact Paper runtime scope after readiness and applicable security conditions. |
| paper-history | NOT_SATISFIED | Evidence custodian supplies authentic bytes matching the seventh recorded historical digest. A later snapshot cannot establish that hash. |
| paper-owner | BLOCKED_OWNER_DECISION | Owner records OD-PAPER-05 disposition against the full [Paper matrix](PAPER_OWNER_REVIEW.md). Earlier disposable-only authorization does not activate runtime. |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized target operator verifies trusted peers, header overwrite, direct access and request path. |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized operator verifies isolated restore, integrity, privileges, recovery objectives, monitoring and cleanup. |
| release | NOT_AUTHORIZED | Separate owner release authorization after all applicable gates pass under [release criteria](../RELEASE_CRITERIA.md). |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | Compare authenticated representative target measurements with separately approved OD-07 limits for the same environment. |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized operator supplies representative workload, memory, concurrency, correctness, fingerprints and cleanup evidence. The local collector alone does not prove deployed capacity. |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized operator supplies isolated restore or rollback, irreversible-operation review, recovery objectives, monitoring and cleanup. |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | Authorized operator verifies target security behavior, key custody, privileges and findings disposition. Local security review remains bounded. |
| shared-assistance | NOT_AUTHORIZED | Owner authorizes exact shared assistance scope and resource contracts. Implement and verify only within that scope. |
| shared-workflow | NOT_AUTHORIZED | Owner authorizes exact shared recovery and deletion scope. Implement and verify only within that scope. |
| visual-owner | BLOCKED_OWNER_DECISION | Owner records implemented-state dispositions against identified build, state and viewport. The MVR-VIS-01 approval covers seven captures and MVR-VIS-02 design intent approval covers its pinned design package. |

## Controlled intake

Use [attestation](../../ops/readiness/attestation.schema.json), [trust policy](../../ops/readiness/trust-policy.schema.json), [target submission](../../ops/readiness/target-submission.schema.json) and [observation](../../ops/readiness/target-observation.schema.json). The controlled authority supplies the signed record and the independently obtained policy digest. The policy binds each public key to an authority identity, allowed kinds and exact gates. Never place private keys, credentials, raw personal data or connection strings in the repository.

Sign compact sorted UTF-8 JSON excluding the signature field with RSASSA-PKCS1-v1_5 SHA-256. Bind the source identity, canonical registry digest, decision, verification time and evidence hashes. Authorization records must identify the exact authorized action. Target records must include the target environment, execution authorization reference and authority-selected expiry. The target submission is the first evidence entry and must agree with the signed envelope. Its gate-specific observations bind the same source, environment, authorization and time to hashed redacted underlying evidence. Record cleanup. Observation time must precede verification, verification cannot be in the future, and the attestation must remain within its validity period. Observe any gate-specific age limit.

Use a new output directory for each evaluation. Replace the bracketed values with the authorized inputs. Evidence and local-run paths are repository-relative. The policy digest must come through an independent controlled channel.

```powershell
python -B ops/readiness/evaluate.py --evidence <evidence.json> --local-run <regression-run.json> --trust-policy <policy.json> --trust-sha256 <independently-obtained-digest> --output <new-directory>
python -B ops/readiness/verify_evidence.py --manifest <current-package>/manifest.json
```

The evaluator returns 0 only when the recorded release authorization and dependencies pass, 2 for blocked, and 1 for failed validation. It performs no deployment. A structural pass cannot establish the truth of an observation. Review the underlying evidence and authorization in controlled custody.

## Specialized checks

These commands validate submitted evidence offline. Execution authorization and actual target observations remain separate.

```powershell
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory <security-directory> -ExpectedEnvironmentId <environment-id>
python -B ops/closure/validate-security-review.py <security-directory>/review.json --environment <environment-id>
pwsh -NoProfile -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path <redacted-config.json>
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <recovery-manifest.json>
python -B ops/readiness/verify_migrations.py
python -B ops/closure-resource/validate.py <resource-directory>/manifest.json
python -B ops/readiness/evaluate_resource_limits.py --manifest <resource-directory>/manifest.json --limits <approved-limits.json> --trust-policy <policy.json> --trust-sha256 <independently-obtained-digest> --target-attestation <target-record-id> --limit-attestation <owner-record-id>
python -B ops/verification/search-paper-provenance.py
python -B ops/readiness/audit_paper_history.py
python -B docs/closure/visual-verify.py
```

The evaluator additionally checks migration reports against the reviewed catalog and backup hash, and rollback reports against the backup and catalog. The recovery validator accepts isolated nonproduction manifests. Preserve failed attempts and verify cleanup of positively identified test resources before retrying.

## Verification performed

The baseline and historical reference snapshots passed verification. The focused evaluator and target submission suites passed 13 and 3 tests respectively. These tests use synthetic records and authorize no gate.

```powershell
python -B ops/external-closure/verify_baseline.py --references <external-package>/baseline-references.json
python -B -m unittest discover -s ops/readiness -p test_evaluate.py
python -B -m unittest discover -s ops/readiness -p test_target_submission.py
```
