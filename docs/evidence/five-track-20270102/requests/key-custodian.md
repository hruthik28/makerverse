# key-custodian

Unsigned request. No action or approval is implied.

**Responsible authority** Key custodian

**Requested decision** Attest the candidate-bound cursor key-status authority and custody/revocation evidence.

**Scope** OR-05 only; isolated acceptance candidate, no key disclosure or rotation without separate authority.

## Prerequisites
- Independently pin authority trust policy and running source/image identity
- Authorize a bounded observation window and retain original evidence in controlled custody

## Evidence fields
- authorityReference
- trustPolicySha256
- sourceCommit
- imageDigest
- environmentId
- observedAt
- expiresAt
- keyReference
- custodyEvidenceSha256
- caseEvidenceHashes
- revocationTiming
- cleanupEvidenceSha256

## Acceptance criteria
- Active encrypt, decrypt-only, revoked, unavailable, stale and replayed status
- Rotation/recovery, nonce uniqueness and clock-fenced rejection
- Signed target submission binds all attachments; independently verify original evidence

**Stop conditions** Reject stale, replayed, unsigned or mismatched evidence. Keep listing disabled.

Bind the response to candidate-binding.json. Return a genuine independently verifiable attestation through the trusted authority channel. Keep secrets, personal addresses and original private telemetry outside the repository.
