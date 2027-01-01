# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## migration-target

**Responsible role** Database custodian and environment operator

**Requested decision** Verify acceptance migration compatibility and history.

**Prerequisites and scope** Confirm project identity and authorized read-only inspection or isolated rehearsal.

**Required evidence** Record V21 history, checksums, failed counts and isolated compatibility evidence.

**Stop or rollback** Do not run hosted migrations without separate authorization.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
