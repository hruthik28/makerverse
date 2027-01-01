# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## shared-assistance

**Responsible role** Product owner

**Requested decision** Decide whether to authorize shared template browsing and bounded suggestions.

**Prerequisites and scope** Name studios, immutable versions, baseline dimensions, profile pins and explicit confirmation rules.

**Required evidence** Provide scoped decision, limits, ambiguity behavior and verification criteria.

**Stop or rollback** No implicit writes or cross-studio conversion. Keep shared assistance disabled without approval.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
