# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## od07-owner

**Responsible role** Product owner

**Requested decision** Confirm the candidate-bound OD-07 numerical policy and separately decide WP12 after target comparison.

**Prerequisites and scope** Preserve the existing approval of all ten numerical values. Obtain representative target measurements first.

**Required evidence** Provide scoped owner disposition, policy hash and environment identity.

**Stop or rollback** Do not infer capacity approval from the numerical policy.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
