# Privacy-safe authority request

This request is unsigned and grants no authorization. Use the trusted
authority channel to return a scoped, independently verifiable decision.
Do not include credentials, personal addresses or private message content.

## paper-owner

**Responsible role** Product owner

**Requested decision** Record the OD-PAPER-05 criterion-by-criterion disposition.

**Prerequisites and scope** Review the canonical Paper V1 evidence, historical custody and target security/resource prerequisites.

**Required evidence** Provide scoped owner findings, evidence hashes, conditions and decision.

**Stop or rollback** Keep protected runtime disabled if criteria are unsatisfied.

Bind the response to the acceptance candidate, registry and evidence hashes.
Use the controlled attestation process for genuine approvals. Record only
redacted evidence references in the repository.

Candidate and evidence identities are recorded in [candidate-binding.json](candidate-binding.json).
