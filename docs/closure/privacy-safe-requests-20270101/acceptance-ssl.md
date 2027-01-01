# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## acceptance-ssl

**Responsible role** Database custodian

**Requested decision** Authorize acceptance-only PostgreSQL SSL enforcement.

**Prerequisites and scope** Verify protected recovery, client inventory, project identity and a window up to 30 minutes.

**Required evidence** Record before/after enforcement, reconnection, JDBC peer verification and PostgreSQL-facing TLS.

**Stop or rollback** Stop on failed reconnection. Custodian controls any reversal.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
