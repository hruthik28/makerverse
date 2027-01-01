# OR-05 and OR-08 target evidence handoff

Status remains OPEN. This package supports authorized evidence collection and offline intake. It grants no access, deployment permission, key custody or independent assurance.

## Preparation

The deployment/security owner identifies the approved isolated environment, reviewer and controlled evidence location. Use the template in `security-target.template.json` as a working copy outside the repository. Replace placeholders only after observing the controls. Do not include secrets, tokens, raw headers, personal data or key material. Retain sensitive originals in the approved evidence system and supply redacted artifacts with traceable references.

## Collection procedures

| Criterion | Procedure | Pass condition |
| --- | --- | --- |
| proxy-peers | Export reviewed ingress peer CIDRs and application allowlist, including network policy version. Compare exact ranges. | Only approved immediate peers are trusted. |
| header-sanitization | In an authorized isolated target, send synthetic duplicate and spoofed canonical address headers through ingress. Record redacted correlated edge and application observations. | Inbound copies stripped and exactly one canonical header overwritten. |
| direct-access | Obtain network policy and perform the approved direct-path negative check from an untrusted test client. | Direct access denied. |
| request-path | Correlate a synthetic request through the approved ingress to its immediate application peer. | Observed route matches reviewed topology. |
| key-custody | Obtain secret-store policy and deployment attestation for the CSRF and outbox domains. Record key IDs and access roles only. | Authorized access and stable IDs evidenced. |
| key-rotation | Use the approved isolated rotation procedure and record new-write, retained-decrypt and revoked/unavailable-key results. | New writes use active IDs, retained ciphertext decrypts and unavailable keys fail closed. |
| cursor-key-custody | Obtain cursor key policy, rotation/revocation evidence and database nonce allocation test results. | Unique nonces, approved custody and fail-closed revocation evidenced. |
| clock-authority | Obtain approved lineage/epoch provisioning and fencing, restart and unavailable-authority test results. | Non-regressing trusted boundary and fail-closed unavailable authority evidenced. Production remains fenced until separate approval. |

Record observed time with offset, environment, source reference and procedure for each criterion. Mark a criterion PASS only after the authorized reviewer verifies the observation. Failures and missing observations remain open.

## Target security behavior and independent review

The authorized security review records authentication/session expiry, reset and verification, CSRF/Origin, cross-owner denial, safe errors, rate limits, redaction and database privilege checks. Attach test IDs, expected/observed results, environment identity, timestamps and redacted evidence hashes. Under the AI-only delivery decision, record internal review scope, findings, remediation verification and explicit disposition. Independent human review and certification are not required or authorized by the current delivery model. Any unresolved required finding keeps the gate open. No local automated test establishes independent certification.

Copy `security-review.template.json` to the approved evidence directory. For each case record the observed behavior and evidence in a redacted sibling file, then record its SHA-256. Findings disposition must identify reviewed scope, findings and remediation evidence. Validate the submission with

```powershell
python -B ops/closure/validate-security-review.py <approved-directory>/review.json --environment <approved-environment-id>
python -B -m unittest discover -s ops/closure -p 'test_*.py'
```

The validator checks completeness and hashes. Review the referenced evidence and the actual findings before disposition. If a future owner decision authorizes an independent review, record its scope, independence, findings and remediation in the controlled review system. The current workflow grants no such authorization.

## Intake and cleanup

Use PowerShell 7.5 or later for the validators. They preserve ISO timestamps as strings through the `ConvertFrom-Json -DateKind String` option. Run `pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.Tests.ps1` for the synthetic offline smoke tests.

Use a directory containing the completed manifest and its sibling redacted evidence files. Calculate hashes using `Get-FileHash -Algorithm SHA256 -LiteralPath <file>`. From the repository root run

```powershell
pwsh -NoProfile -File ops/security/Test-TargetSecurityEvidence.ps1 -ManifestPath <approved-directory>/manifest.json
pwsh -NoProfile -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path <approved-directory>/redacted-config.json
```

For combined intake, place the manifest and configuration in the same approved directory and supply the expected environment identity independently.

```powershell
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory <approved-directory> -ExpectedEnvironmentId <approved-environment-id>
```

The combined check also rejects duplicate manifest fields, unexpected manifest fields and mismatched environment identities. It runs entirely offline. Its success does not establish the truth of a control or reviewer independence.

Exit 0 establishes structural validity only. Exit 1 requires correction or further investigation. Review original provenance and target behavior separately. Preserve evidence under the approved retention policy. Remove only temporary synthetic test resources owned by the authorized exercise. Never delete or rotate production keys as cleanup.


## Offline ingress observation validation

The deployment/security custodian must independently attest the target identity,
permitted peer ranges and expected client addresses. Keep actual addresses and
request identifiers in controlled evidence storage. Collect correlated edge and
application observations for the baseline, spoofed, duplicate-header and direct
access cases under an authorized target window. The unit fixtures in
`ops/security/test_verify_ingress_observations.py` illustrate the required JSON
shape using synthetic addresses.

```powershell
python -B ops/security/verify_ingress_observations.py --policy <controlled-policy.json> --policy-sha256 <custodian-pinned-sha256> --observations <controlled-observations.json>
```

The policy digest must come from the custodian through an independent channel.
The validator checks structure and consistency only. It cannot authenticate
telemetry, establish isolation or close OR-08. Preserve original evidence and
obtain security-owner review. Do not run target probes without the approved
window and scope.
