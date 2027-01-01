# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## acceptance-session-affinity

**Responsible role** Database custodian

**Requested decision** Authorize the two-session acceptance affinity probe.

**Prerequisites and scope** Verify project, session endpoint, TLS hostname and custodian window.

**Required evidence** Record stable backend sessions across transactions, lock contention and release, plus separate JDBC and PostgreSQL TLS evidence.

**Stop or rollback** Stop if routing changes or lock cleanup is uncertain. Have the custodian inspect affected sessions.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
