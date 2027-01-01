# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## acceptance-persistence

**Responsible role** Acceptance and deployment owners

**Requested decision** Authorize scoped hosted Book/Brick persistence verification.

**Prerequisites and scope** Require verified TLS, affinity, clock and two controlled accounts, with a window up to 30 minutes.

**Required evidence** Record create, save, reopen, history, restore, export, replay, isolation and retained test data.

**Stop or rollback** Stop on identity drift or failed isolation. Disable scoped writes at window end.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
