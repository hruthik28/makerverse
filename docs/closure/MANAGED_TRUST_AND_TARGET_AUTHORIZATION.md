# Managed trust and target authorization

The evaluator refuses caller-supplied policy hashes unless they match a
separately provisioned administrator-managed pin. No pin is supplied by this
repository. The security owner must establish the policy's provenance,
independently approve its public keys and gate scopes, and provision its
SHA-256 through the host's protected configuration process.

The supported pin locations are
`%ProgramData%\\MAKERVERSE\\trust-policy.sha256` on Windows and
`/etc/makerverse/trust-policy.sha256` on Unix. The file contains exactly one
lowercase SHA-256 digest. On Windows the file and parent must be owned by
SYSTEM or Administrators and must not grant write, delete or permission
changes to other principals. On Unix both must be root-owned and not
group/other-writable. The evaluator fails closed when it cannot verify these
conditions. Installation and pin changes require the host security owner's
separate authorization. Do not place a pin in the repository or derive it
from an untrusted policy.

After independent provisioning, supply the public policy path and the same
independently obtained digest to the evaluator. The policy must contain
scoped authority public keys and signed records. Signers use the canonical
UTF-8 encoding defined by `signing_bytes` and the algorithm required by
`ops/readiness/attestation.schema.json`. The signer must retain private keys
outside the repository.

## Target execution authorization

Each target attestation must reference a separately signed authorization
record in the pinned policy. That record uses the target gate as its
`authorizedAction`, binds the same source, registry and environment, and
references one hashed execution-scope document. The scope names the running
source commit, image digest, approved time window, stop conditions and
cleanup reference. The target submission must include a matching
`target-identity` attachment and observations within that window.

The authorization must be signed before the window starts and valid through
its end. The target attestation must also be current and unexpired.
The operator must verify the running source/image mapping and actual
authorization before collecting observations. A structural pass grants no
permission to run a probe.

An unsigned execution-scope template is included in the current handoff.
The policy and pin are independently managed inputs. Their absence leaves
target verification blocked.

## Resource evidence

The resource submission must bind a `resource-manifest` and the signed target
attestation must include that manifest. In addition to workload measurements,
the manifest contains `policyObservations`, with one `file` and `sha256`
reference for each approved OD-07 value. Each referenced JSON records
`schemaVersion`, `policyKey`, `configuredValue`, `observedValue`,
`environmentId`, `sourceIdentity`, `sourceCommit`, `imageDigest`,
`authorizationReference`, `observedAt` and `originalEvidenceSha256`.
The custodian must verify the original observations before signing. The
comparison also checks measured duration, artifact size, placements,
concurrency and RSS against the approved limits.
