# deployment-security

Unsigned request. No action or approval is implied.

**Responsible authority** Deployment/security owner

**Requested decision** Authorize bounded isolated ingress and resource verification and attest observations.

**Scope** OR-08 and WP12 target evidence only; no production probes.

## Prerequisites
- Verify ingress topology, immediate peer restrictions and direct access boundary
- Approve resource window, rollback and candidate identity

## Evidence fields
- environmentId
- sourceCommit
- imageDigest
- authorizationReference
- observedAt
- expiresAt
- sourcePolicySha256
- sourceObservationsSha256
- addressMappingVerified
- ingressEvidenceHashes
- resourceRunHashes
- limitComparisonHash
- cleanupEvidenceSha256

## Acceptance criteria
- Baseline, spoofed/duplicate headers and direct-access denial with correlated edge/app records
- All ten approved numerical values compared to bounded raw observations
- Custodian verifies original-to-sanitized mapping; distinguish local from target

**Stop conditions** Stop on topology drift, direct access, resource breach or cleanup uncertainty.

Bind the response to candidate-binding.json. Return a genuine independently verifiable attestation through the trusted authority channel. Keep secrets, personal addresses and original private telemetry outside the repository.
