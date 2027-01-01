# Sanitized OR-05 and OR-08 intake

Target evidence remains blocked until the authorized custodian verifies the
original observations and signs the source- and environment-bound target
attestation. The offline validator cannot authenticate telemetry by itself.

For cursor-target and proxy-target, include a target-identity attachment with
schemaVersion 1, environmentId, sourceIdentity, sourceCommit, imageDigest,
authorizationReference and observedAt. The custodian must verify the running
image/source mapping independently. The signed target attestation binds the
submission hash and its attachment hashes.

For cursor-target add cursor-observations with the same identity fields and
cases covering every CURSOR_OUTCOMES entry in
ops/readiness/security_observations.py. Each case has id, outcome, observedAt
and an evidence reference with path and sha256. The referenced sanitized JSON
has schemaVersion 1, caseId, environmentId, sourceIdentity, sourceCommit,
imageDigest, authorizationReference, observedAt, outcome, keyReference and
sourceEvidenceSha256. Use an opaque key reference such as key-candidate and
the hash of the custodian-retained original. Never include key bytes, tokens,
credentials or private endpoint details. Verify revocation, replay rejection,
rotation/recovery, nonce uniqueness and clock fencing against original evidence.

For proxy-target add ingress-policy and ingress-observations using the format
in ops/security/verify_ingress_observations.py. Map addresses consistently to
documentation-only ranges and have the custodian verify the private mapping
against the original peer policy and edge/application observations. Set
addressMappingVerified to true on target-identity only after that review.
Retain original addresses and mapping in controlled custody. Do not commit
raw headers, credentials, personal addresses or the mapping.

Run the focused tests with
`python -B -m unittest discover -s ops/readiness -p test_security_observations.py`.
Target submission validation also requires the existing security handoff and
an independently pinned signed attestation. A structural pass confers no
authority to run probes or close a gate.
