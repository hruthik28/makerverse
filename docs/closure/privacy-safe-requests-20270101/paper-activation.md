# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## paper-activation

**Responsible role** Product owner and deployment owner

**Requested decision** Decide separate bounded Paper activation only after OD-PAPER-05 passes.

**Prerequisites and scope** Require genuine OD-PAPER-05 disposition, target evidence and a rollback window.

**Required evidence** Specify approved environment, routes, capabilities, limits and activation authority.

**Stop or rollback** Keep Paper disabled until all prerequisites pass. Disable the new routes if an approved activation fails.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
