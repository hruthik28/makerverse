# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## mailjet-delivery

**Responsible role** Sender custodian and controlled recipient

**Requested decision** Authorize controlled Mailjet registration and reset verification.

**Prerequisites and scope** Sender custodian confirms free-plan sender configuration and a non-personal controlled test destination identified by an opaque reference.

**Required evidence** Record provider acceptance, controlled receipt, token redemption, replay rejection and old-session revocation using redacted references.

**Stop or rollback** No unsolicited messages. Stop if recipient consent or receipt cannot be established.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
