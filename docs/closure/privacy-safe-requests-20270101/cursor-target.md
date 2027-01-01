# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## cursor-target

**Responsible role** Key custodian

**Requested decision** Provide OR-05 key-status authority and revocation evidence.

**Prerequisites and scope** Verify the authority identity, authenticated endpoint, key custody and approved test window.

**Required evidence** Record active, decrypt-only, revoked, unavailable, stale and replay behavior, plus revocation timing and recovery.

**Stop or rollback** Stop on stale responses, missing custody or failed revocation. Disable listing under the approved procedure.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
