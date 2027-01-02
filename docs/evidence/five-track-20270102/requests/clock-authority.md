# clock-authority

Unsigned request. No action or approval is implied.

**Responsible authority** Clock authority

**Requested decision** Approve lineage, epoch and transition for the acceptance clock.

**Scope** Clock identity decision only; no database mutation.

## Prerequisites
- Verified database identity, protected recovery, TLS and session affinity
- Agree skew, monotonicity, fencing and restart criteria

## Evidence fields
- databaseIdentityReference
- lineage
- epoch
- transition
- authorityReference
- transitionEvidenceSha256
- recoveryReference
- skewPolicyReference
- decision
- approvedAt
- expiresAt

## Acceptance criteria
- Distinct nonzero identifiers and lineage/epoch binding
- Transition and authority independently verifiable
- Separate database custodian authorization required before initialization

**Stop conditions** Do not initialize on mismatched identity, expired approval or uncertain recovery.

Bind the response to candidate-binding.json. Return a genuine independently verifiable attestation through the trusted authority channel. Keep secrets, personal addresses and original private telemetry outside the repository.
