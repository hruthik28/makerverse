# paper-activation

Unsigned request. No action or approval is implied.

**Responsible authority** Product owner and deployment authority

**Requested decision** Consider a separate bounded Paper activation only after all prerequisites pass.

**Scope** No activation is authorized by this request. Protected runtime remains disabled.

## Prerequisites
- Genuine OD-PAPER-05 disposition
- Target security, resource and recovery evidence and separate deployment authority

## Evidence fields
- environmentId
- candidateCommit
- imageDigest
- odPaper05DecisionReference
- targetEvidenceHashes
- approvedRoutes
- resourceLimits
- activationWindow
- rollbackReference
- decision
- authorityReference
- expiresAt

## Acceptance criteria
- All applicable prerequisite gates satisfied
- Explicit route, environment and rollback scope approved
- Production release requires separate authorization

**Stop conditions** Do not activate on missing, expired or inconsistent evidence.

Bind the response to candidate-binding.json. Return a genuine independently verifiable attestation through the trusted authority channel. Keep secrets, personal addresses and original private telemetry outside the repository.
