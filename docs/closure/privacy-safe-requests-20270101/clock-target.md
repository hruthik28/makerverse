# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## clock-target

**Responsible role** Clock authority

**Requested decision** Approve the trusted clock lineage, epoch and transition scope.

**Prerequisites and scope** Require a verified database identity, protected recovery, session affinity and bounded skew.

**Required evidence** Provide distinct approved identifiers, authority reference and restart/fencing criteria.

**Stop or rollback** No initialization follows without separate database-custodian authorization.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
