# V1 security closure dossier

## Decision boundary

OR-05 remains open for cursor key custody, rotation, revocation and trusted-clock evidence. OR-08 remains open for the deployed proxy path, canonical header handling, direct-access restrictions and production key custody/configuration. The [owner decisions](../OWNER_DECISIONS.md) authorize local/disposable verification. The AI-only delivery model requires internal evidence and findings disposition, with no independent certification claim.

No authorized target environment, operator, deployment scope or production authority was provided for this campaign. No target was contacted. Production deployment and release require separate authorization. The production clock remains fenced.

The 2026-12-04 delegated OR-05 decision specifies the cursor design and 90-day key policy. It does not establish custody or activation. OR-08 local evidence was accepted on 2026-12-12. OD-17 authorizes staged local/disposable nonproduction work and preserves deployment gates. The 2026-12-10 AI-only amendment supersedes the earlier human reviewer appointment method. No external reviewer appointment is required or authorized by that delivery model.

## Evidence needed

| Scope | Required authorization and observations | Pass condition |
|---|---|---|
| Proxy | Owner-approved isolated target, ingress policy and exact immediate-peer CIDRs, sanitized request correlation | Only approved peers are trusted, inbound canonical headers are stripped and overwritten once, direct access from untrusted networks is denied |
| Key custody | Authorized custodian supplies redacted key IDs, access roles and deployment configuration for CSRF, outbox and cursor | Active and retained identities match policy; no key bytes are collected |
| Rotation and revocation | Authorized isolated exercise with synthetic data, new writes, retained decryption, revoked key rejection and cursor nonce evidence | All observed behaviors match the approved contracts and failed keys fail closed |
| Trusted clock | Explicit authority for isolated lineage/epoch provisioning and failure/restart exercise | Non-regressing boundary and fail-closed unavailable authority demonstrated; production authority remains separate |
| Security behavior | Authorized target authentication, session, reset, CSRF, owner isolation, rate limit, redaction and privilege observations | Every applicable test has expected and observed behavior and no unresolved required findings |

## Collection and intake

Follow the [security target handoff](SECURITY_TARGET_HANDOFF.md). Obtain explicit authorization for the environment and test window before any active exercise. Operators retain original evidence in controlled storage. Supply redacted text or JSON with timestamps, source and procedure references, observed results and SHA-256. Do not include credentials, key material, tokens, personal data or raw headers.

For an already redacted submission, run

```powershell
pwsh -NoProfile -File ops/closure/Collect-RedactedSecurityEvidence.ps1 -InputDirectory <redacted-input> -OutputDirectory <new-output> -ExpectedEnvironmentId <approved-id>
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory <new-output> -ExpectedEnvironmentId <approved-id>
python -B ops/closure/validate-security-review.py <review-directory>/review.json --environment <approved-id>
```

The collector copies only referenced redacted files and records hashes. It rejects common secret signatures and PDFs. Review redaction before collection. Structural validation does not authenticate observations or authorize deployment.

## Signed disposition record

The authorized owner records the following in the controlled decision system. This template is deliberately unfilled and is not a signature.

- Environment and approved scope reference
- Authorization reference and test window
- Evidence manifest SHA-256 and controlled evidence reference
- Review method, findings, remediation and unresolved findings
- OR-05 disposition and rationale
- OR-08 disposition and rationale
- Authorized signer identity, signed timestamp and verifiable signature reference
- Separate deployment/release decision reference if applicable

Verify the signature and signer authority in the controlled system. An unsigned record, mismatched hash, missing evidence or unresolved required finding leaves the affected gate open. The repository validators do not verify signatures.
