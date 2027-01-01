# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## proxy-target

**Responsible role** Deployment security owner

**Requested decision** Authorize OR-08 ingress and direct-access verification.

**Prerequisites and scope** Verify the deployed service, approved ingress peers and isolated test window.

**Required evidence** Record topology, trusted client address behavior, spoofed-header rejection and direct-access denial.

**Stop or rollback** Stop if direct access or untrusted forwarding is accepted.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
