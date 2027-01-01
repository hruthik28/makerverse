# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## shared-workflow

**Responsible role** Product owner

**Requested decision** Decide whether to authorize shared revision selection, conflict recovery and permanent deletion.

**Prerequisites and scope** Name studios, retention, ownership, confirmation and recovery policy.

**Required evidence** Provide separate scoped decision with transaction, replay and isolation criteria.

**Stop or rollback** Keep shared routes disabled. Permanent deletion needs an approved recovery policy.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
