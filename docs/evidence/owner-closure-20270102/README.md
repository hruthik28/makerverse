# Owner and custodian closure handoff

All records under `unsigned-records` are templates. They contain no signature,
approval, authority identity or target evidence. The user's declaration of
authority does not establish custody or authorize an unscoped operation.
Do not add private keys, credentials or personal contact details here.

## Decision sequence

| Responsible authority | Decision and prerequisites |
| --- | --- |
| Database custodian | Separately approve an acceptance-only SSL enforcement window after protected recovery evidence. Confirm the exact Supabase project, expected disconnect/reconnect impact, verification and stop/rollback conditions. |
| Clock authority | Approve the specific lineage, epoch and transition against verified database identity, recovery, TLS and session affinity. Record the skew and stale-writer policy. |
| Database custodian | Separately authorize one guarded clock initialization after the clock decision and pristine V21 preflight. Stop on uncertain commit and reconcile the durable row before any retry. |
| Acceptance owner | Authorize scoped Book/Brick test accounts, routes, candidate, window and cleanup only after database and clock prerequisites pass. |
| Key custodian | Supply signed candidate-bound cursor custody, key status, revocation, rotation, nonce and failure observations. |
| Deployment/security owner | Authorize and attest isolated ingress and bounded resource observations, including direct-access denial and all ten approved limits. Verify running source/image mapping. |
| Evidence custodian / product owner | Verify original Paper execution custody and reconcile the registry discrepancy, or formally approve a provenance exception. Use the separate disposition format below. |
| Product owner | Decide OD-PAPER-05 after the applicable evidence is reviewed. Paper remains in V1. |
| Product and deployment authority | Decide separate bounded Paper activation only after the prerequisite gates pass. |
| Release authority | Decide release only after every mandatory gate passes. No production action is authorized here. |

Use the existing [execution procedures](../../closure/ACCEPTANCE_CLOCK_AND_PERSISTENCE_HANDOFF_20261231.md)
and [security handoff](../../closure/SECURITY_TARGET_HANDOFF.md) where applicable.
The other unsigned records cover the full registry's owner, target and
authorization decisions. Resource-policy comparison also requires authenticated
target measurements and the approved numerical limits.

## Attributable records

The authorized signer supplies the identity, decision, time, scope, evidence
hashes and actual signature in the controlled authority system. Independently
pin the public trust policy through the approved channel. The evaluator
requires an RSASSA-PKCS1-v1_5 SHA-256 signature over the canonical bytes defined
by `signing_bytes` in `ops/readiness/evaluate.py`. A template with null fields
is invalid and cannot pass a gate. For target records, bind the complete
candidate-specific target submission and its hashed attachments. Record
operational permissions separately with exact environment, window, authority,
stop conditions and recovery scope. A gate attestation does not itself
execute an operation.

For `paper-history`, the signed owner attestation must bind the pinned
snapshot and a disposition JSON as its two evidence entries. The JSON fields
are `schemaVersion`, `disposition`, `historicalSha256`, `gitBlob`,
`sourceIdentity`, `registrySha256`, `authorityReference`, `reviewedAt`,
`registryReconciliationReference`, `originalExecutionEvidenceSha256` and
`exceptionReference`. Use `ORIGINAL_CUSTODY_VERIFIED` with an original
execution evidence hash and a null exception reference, or
`OWNER_EXCEPTION_APPROVED` with an approved exception reference and a null
original execution evidence hash. The signer must be independently authorized
for this gate. The evidence record must reference that attestation through
`custodyAttestation`. Matching bytes alone cannot pass.

Once genuine records arrive, add only redacted evidence references to the
controlled evidence index and run the evaluator with the independently pinned
policy using `--trust-policy` and `--trust-sha256`. Never use a locally
invented key or a hash supplied only by the unverified policy itself.
Stop on identity drift, invalid signature, expired scope, failed recovery,
uncertain database outcome or missing target evidence.
