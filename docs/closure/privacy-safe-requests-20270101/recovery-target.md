# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## recovery-target

**Responsible role** Database custodian

**Requested decision** Provide a protected acceptance recovery point and isolated restore verification.

**Prerequisites and scope** Verify project identity, retention, approved backup method and isolated restore destination.

**Required evidence** Record protected recovery reference, integrity, restore checks and custody.

**Stop or rollback** Stop on unverified backup, destination or retention. Preserve existing data.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
