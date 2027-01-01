# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## security-target

**Responsible role** Deployment security owner

**Requested decision** Provide OR-08 target security verification and findings disposition.

**Prerequisites and scope** Require an authorized isolated service, candidate identity and scoped security checks.

**Required evidence** Record target checks, findings, evidence hashes and authority disposition.

**Stop or rollback** Stop on unapproved exposure or security weakening.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
