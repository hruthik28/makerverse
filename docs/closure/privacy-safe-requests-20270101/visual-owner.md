# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## visual-owner

**Responsible role** Product owner

**Requested decision** Decide WP11 implemented-state visual acceptance against MVR-VIS-02.

**Prerequisites and scope** Review the candidate-bound desktop, tablet and mobile captures, including missing and historical states.

**Required evidence** Record each reviewed state, image hash, finding, disposition and scoped owner attestation.

**Stop or rollback** Reject missing or mismatched captures. Keep WP11 pending.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
