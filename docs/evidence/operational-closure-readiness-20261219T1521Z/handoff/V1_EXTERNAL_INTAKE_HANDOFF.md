# V1 external intake handoff

The [request register](v1-external-intake-register.json) covers the 18 outstanding requests. The [criterion matrix](V1_CRITERION_VALIDATION_MATRIX.md) specifies the format and checks for each request. No submission or approval has been received in this campaign. The [intake procedure](../EXTERNAL_EVIDENCE_INTAKE_PROCEDURE.md) governs custody and privacy.

## Receive a redacted bundle

1. Have the custodian assign the evidence ID and retain original bytes in controlled storage. Record the source channel, custody times, reviewer, scope and authority in the restricted ledger. Keep credentials, keys, tokens, personal data, recordings and production data outside the repository.
2. Prepare a separate redacted bundle in an approved staging location. Copy the [blank envelope](intake-envelope.template.json) to `manifest.json`. Set the gate, current source identity, UTC observation and receipt times, authority reference and applicable target identity and execution authorization. Use the UTC receipt date in the evidence ID.
3. List every redacted file with `role`, relative `path`, byte count `bytes` and lowercase `sha256`. Use the roles in the register. For a corrected submission, assign a new ID and link the prior manifest hash in `supersedesManifestSha256`. Preserve both versions.
4. Obtain the manifest digest and expected environment independently through the controlled channel. Inspect redaction and file safety before staging. The staging tool does not scan for secrets or malware.

```powershell
Get-FileHash -Algorithm SHA256 -LiteralPath <redacted-bundle>/manifest.json
python -B ops/external-intake/inspect_submission.py <redacted-bundle> --manifest-sha256 <independently-obtained-digest> --expected-environment <approved-id>
```

Omit `--expected-environment` for non-target requests. Exit 0 means STAGED_UNAUTHENTICATED. The check verifies the envelope, file inventory, hashes, basic bindings and timestamps. It does not authenticate signatures, execute submitted files or accept a criterion. Exit 1 rejects the bundle. Preserve the failure and request a new version.

## Evaluate an authorized submission

The custodian places only approved redacted artifacts at new repository-relative paths. Keep original bytes in controlled custody. Prepare a new evidence file using the existing evaluator contract. Never overwrite the canonical package or edit the gate registry to promote a result.

The authority supplies signed attestations and an independently pinned trust policy. Verify signer authority, scope, expiry and the policy digest through the controlled channel. Target records must bind the target submission, authorized environment and execution reference. Resource comparison needs separate signed target and OD-07 limit attestations. A staged signature field proves nothing by itself.

```powershell
python -B ops/readiness/evaluate.py --evidence <new-evidence.json> --local-run docs/evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602/regression-run.json --trust-policy <approved-policy.json> --trust-sha256 <independently-obtained-digest> --output <new-evaluation-directory>
```

The evaluator checks source and registry identity, artifact hashes, signed authority scope, dependencies and target-specific validators. Exit 1 indicates invalid input, 2 indicates blocked release, and 0 requires the governing release decision. Inspect every gate's `checks` and `closure` fields. A passing staging check grants no authority. If the local run has expired or source identity changed, follow the documented freshness requirements before acceptance.
