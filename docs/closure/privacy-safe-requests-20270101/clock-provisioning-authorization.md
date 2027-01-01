# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## clock-provisioning-authorization

**Responsible role** Database custodian

**Requested decision** Authorize one guarded clock initialization in the acceptance database.

**Prerequisites and scope** Require protected recovery, verified TLS and affinity, a pristine fenced row, and separate clock authority lineage and epoch approval. Limit to 15 minutes.

**Required evidence** Record the authorized transition, before/after row, backup reference and fencing checks.

**Stop or rollback** Stop on uncertain commit or identity mismatch. Have the custodian reconcile before any retry.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
