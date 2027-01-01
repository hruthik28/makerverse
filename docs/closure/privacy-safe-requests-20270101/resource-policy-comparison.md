# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## resource-policy-comparison

**Responsible role** Product owner and environment operator

**Requested decision** Review the comparison of actual target observations against the ten approved OD-07 values.

**Prerequisites and scope** Require authenticated target results and candidate-bound policy evidence.

**Required evidence** Record strict peak process RSS comparison, all applicable ceilings, exceptions and signed disposition.

**Stop or rollback** Keep WP12 open if a measurement or authority record is missing.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
