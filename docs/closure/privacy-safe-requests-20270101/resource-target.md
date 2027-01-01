# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## resource-target

**Responsible role** Deployment and environment operator

**Requested decision** Authorize and collect bounded target resource observations.

**Prerequisites and scope** Verify isolated service identity, approved workload, test window and recovery. Limit to two repetitions per approved workload and format within 60 minutes.

**Required evidence** Provide raw measurements, configuration, workload hashes, cancellation, saturation and cleanup evidence.

**Stop or rollback** Stop on identity drift, unsafe pressure, failed cleanup or window expiry.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
