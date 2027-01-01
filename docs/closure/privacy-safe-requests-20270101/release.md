# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## release

**Responsible role** Release authority

**Requested decision** Decide production release after all mandatory gates pass.

**Prerequisites and scope** Require independently verified mandatory evidence and a separately scoped release window.

**Required evidence** Provide explicit release authority, candidate identity, monitoring and rollback decisions.

**Stop or rollback** Do not release while any mandatory gate is open.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
