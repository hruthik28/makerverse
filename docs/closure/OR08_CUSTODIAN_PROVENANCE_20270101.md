# OR-08 custodian provenance

For proxy-target intake, the signed target-identity attachment must include
sourcePolicySha256 and sourceObservationsSha256. These are SHA-256 hashes of
the original policy and telemetry retained in controlled custody. The
custodian must verify the mapping to sanitized ingress-policy and
ingress-observations before setting addressMappingVerified. The validator
checks the fields and signature-bound submission structure. It cannot
authenticate originals or establish the mapping on its own. Keep originals
and address mappings outside the repository.
