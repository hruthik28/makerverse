# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## rollback-target

**Responsible role** Environment operator

**Requested decision** Verify the bounded acceptance rollback and recovery procedure.

**Prerequisites and scope** Require a protected recovery point, approved isolated destination and explicit scope.

**Required evidence** Record rollback triggers, isolated restore checks, readiness and cleanup evidence.

**Stop or rollback** Stop on unverified recovery or proposed destructive changes.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
