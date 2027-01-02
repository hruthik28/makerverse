# paper-provenance

Unsigned request. No action or approval is implied.

**Responsible authority** Evidence custodian and product owner

**Requested decision** Attest original execution custody or formally record a provenance exception.

**Scope** OD-PAPER-05 historical provenance only; retain Paper in V1.

## Prerequisites
- Inspect pinned historical manifest, retained snapshot and registry discrepancy
- Verify original execution-to-source association independently

## Evidence fields
- historicalManifestSha256
- retainedSnapshotSha256
- retainedGitBlob
- originalExecutionReference
- custodyEvidenceSha256
- registryReconciliation
- decision
- rationale
- reviewedAt
- authorityReference

## Acceptance criteria
- Exact retained bytes match pinned historical hash
- Original execution custody demonstrated or explicit exception accepted under governing process
- Exception does not authorize runtime activation

**Stop conditions** If custody or exception is absent, retain NOT_SATISFIED.

Bind the response to candidate-binding.json. Return a genuine independently verifiable attestation through the trusted authority channel. Keep secrets, personal addresses and original private telemetry outside the repository.
