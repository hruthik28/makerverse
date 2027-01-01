# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## paper-history

**Responsible role** Evidence custodian and product owner

**Requested decision** Resolve the seventh Paper historical provenance criterion.

**Prerequisites and scope** Compare the recovered bytes with the pinned SHA-256 and resolve the conflicting registry reference.

**Required evidence** Supply original execution custody or a formally accepted owner provenance exception with consequences.

**Stop or rollback** A matching Git object alone cannot establish original execution custody.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
