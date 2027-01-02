# Paper V1 external authority operator handoff — 2027-01-02

**Disposition: BLOCKED.** Paper remains in V1. Protected runtime is disabled, production is NO_GO. This package grants no permission and performs no hosted operation.

## Baseline and evidence state

The acceptance branch was verified at 157f8d38fbf291b98fb76db8a59b9924361ac0fb, following implementation b13c82f1bff72dd49cccb515132f453345f7246f. The application source-set identity is source-set-sha256:093df4e07f42a7ef334b0ddf5711a658ff27710100605f7c3a4a410cf061d32f. An actual deployment commit, image digest and environment must be independently supplied for target intake. The evidence commit does not establish a running image.

The [current ledger](../evidence/paper-authority-intake-20270102/gate-ledger.json) contains all 43 gates. The [manifest](../evidence/paper-authority-intake-20270102/sha256-manifest.json) binds the new local checks. The [previous Paper regression](../evidence/paper-final-20270102/sha256-manifest.json) was checked for integrity and reused as historical disposable evidence. It was not rerun. No signed external receipts or independent trust policy, time proof, target observations or owner disposition were supplied for this campaign.

## Authority workstreams

| Workstream | Responsible authority | Evidence received and verified | Still required |
| --- | --- | --- | --- |
| Historical provenance | Evidence custodian or product owner | Pinned manifest and retained snapshot agree; one matching Git blob, no reachable original-path execution association in the searched objects | Original execution-to-source custody and registry reconciliation, or signed formal exception with rationale, risk and compensating controls |
| Database | Database custodian | Historical local verification only | Scoped protected recovery and isolated restore, project/role identity, separately approved SSL window, both TLS legs and session affinity |
| Clock | Clock authority and database custodian | Local guarded implementation and tests only | Signed lineage/epoch/transition authority, separate one-time provisioning approval, then fencing, skew and restart observations |
| OR-05 | Key custodian and security owner | Local fail-closed tests only | Separately authorized candidate-bound cursor custody, active/decrypt-only/revoked/unavailable behavior, nonce uniqueness, rotation and clock evidence |
| OR-08 | Deployment/security owner | Local ingress and resource checks only | Signed target peer/header/direct-access and security observations, bounded resource run and cleanup, all ten policy comparisons |
| Deployment and recovery | Deployment operator and database custodian | Local migration and recovery tests only | Candidate source/image/environment binding, protected recovery, migration compatibility, rollback, RPO/RTO and monitoring |
| OD-PAPER-05 | Product owner | Local geometry, canonical, persistence, export and security results | Signed criterion-by-criterion disposition after provenance and target prerequisites pass |
| Paper activation | Deployment owner | No activation authorization | Separate scoped authorization after all dependencies pass; no activation is performed by intake |

Historical SHA-256 is 3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65. The pinned manifest SHA-256 is 8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c. The earlier statement that the snapshot bytes were missing is superseded by the byte audit. Execution custody is still unresolved. Preserve the original records and snapshot.

## Records and trust

The [security administrator bootstrap package](SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md) specifies the protected runner, role scopes, independent fingerprint check, installation and public-key revocation procedure.

The security administrator independently installs the protected policy pin and verifies signer identity, public keys, role, gate, kind and policy provenance. Follow [managed trust](MANAGED_TRUST_AND_TARGET_AUTHORIZATION.md). The submitter must not control the pin or the journal. No pin is inferred from a submitted policy.

Use [attestation.schema.json](../../ops/readiness/attestation.schema.json), [intake-scope.schema.json](../../ops/readiness/intake-scope.schema.json), [target-submission.schema.json](../../ops/readiness/target-submission.schema.json), [target-observation.schema.json](../../ops/readiness/target-observation.schema.json) and [intake-time-proof.schema.json](../../ops/readiness/intake-time-proof.schema.json). The exact signer roles and check names are in [authority-contracts.json](../../ops/readiness/authority-contracts.json) and [supplemental-authorities.json](../../ops/readiness/supplemental-authorities.json). Bind every artifact by repository-relative path and SHA-256. Bind the source set, registry, actual source commit, image digest, environment, unique signer nonce and UTC window. A target signer and its execution authorizer must be independent. Keep credentials and private keys outside the checkout.

Use the [Paper decision contract](PAPER_OWNER_REVIEW.md) and the exact required gate set in paper_decisions.py. An exception must bind the pinned snapshot and explain the risk and controls. A SATISFIED disposition requires all criterion references and no unresolved conditions. A separate activation scope binds exact routes, limits, rollback and owner disposition. No unsigned template or supplemental receipt closes a gate.

## Controlled order and stop conditions

1. Verify the candidate and isolated environment independently. Check source/image mapping, registry hash, current service readiness and protected recovery evidence. Capture original backup integrity, isolated restore, ownership, privileges, migrations and RPO/RTO. Stop if recovery or identity is uncertain.
2. The database custodian obtains separate acceptance-only SSL authorization after client inventory and disconnection/rollback review. Capture read-only baseline with ops/acceptance/closure-observation-readonly.sql through the approved custodian channel. The custodian alone changes the project setting in the approved window. Recheck application readiness, client verify-full hostname/CA and PostgreSQL runtime-role TLS. Zero sessions is inconclusive. Stop on plaintext, failed reconnection or unknown clients. Any reversal requires the approved rollback decision and another reconnection window.
3. Obtain separately authorized session-affinity observations. Use ops/acceptance/session_affinity.py only in the approved probe window because it uses temporary advisory locks. Capture cleanup and skew. Verify the provider session-mode configuration. Stop on backend switching, uncertain affinity or cleanup failure.
4. The clock authority signs lineage, epoch and transition. The database custodian separately authorizes single-use guarded provisioning only after protected recovery, TLS and affinity pass. Read clock-preflight-readonly.sql and review provision-clock-guarded.sql. Do not execute the latter in this campaign. After separately authorized execution verify monotonic advancement, stale-writer fencing, restart and fail-closed behavior. Stop on a non-pristine state. No automatic reversal of a committed transition.
5. Key and security custodians approve bounded target windows before any OR-05/OR-08 probes. Record real key status, revocation, rotation, nonce behavior, proxy peer identity and sanitized headers, direct-access denial, CSRF, ownership and cleanup. Stop on missing authority, exposure or failed isolation.
6. The deployment operator binds configuration, migration and rollback observations to the same candidate. Run bounded Paper, Book and Brick export workloads only in an authorized isolated target window. Capture sequential/concurrent CSV and PDF correctness and fingerprints, RSS/cgroup memory, deadline/cancellation, saturation and recovery. Check all ten approved OD-07 values in OD07_OWNER_APPROVAL_20261229.md. Existing numerical policy approval does not establish target capacity or satisfy the separate signed candidate-bound owner gate.
7. The product owner reviews OD-PAPER-05 against the verified records. Only after all dependencies pass may the deployment owner separately authorize the exact Paper activation scope. Stop on any missing, stale, contradictory or failed evidence. This campaign does not deploy or activate.

## Read-only intake and journal checks

Run in a protected review checkout. Angle-bracket values are independently supplied operator inputs. No credential values belong in commands or reports. The managed trust owner must provision the pin before intake. The time authority signs the fresh challenge and candidate-bound UTC interval within 120 seconds, with at most two seconds of uncertainty. No local-clock fallback is allowed.

    python -B ops/readiness/authority_contracts.py
    python -B -m unittest discover -s ops/readiness -p "test_*.py"
    python -B ops/readiness/receipt_journal.py --database <protected-journal>
    python -B ops/readiness/intake_authority.py --trust-policy <public-policy> --trust-sha256 <independent-pin> --evidence <submitted-evidence> --baseline-evidence <current-baseline> --time-proof <signed-time-proof> --environment-id <verified-environment> --source-commit <verified-commit> --image-digest <verified-sha256-digest> --receipt-db <protected-journal> --journal-head <independently-retained-head> --output <new-report> --rejection-report <new-protected-rejection-report>
    python -B ops/readiness/evaluate.py --evidence <reviewed-complete-evidence> --trust-policy <public-policy> --trust-sha256 <independent-pin> --output <new-evaluation-directory>

The intake command prompts for a fresh independently signed time proof. The journal head must be independently retained. Use zeroes only for a genuinely new journal. After each accepted receipt, retain the new head independently and use the reviewed complete evidence set for the next evaluation. Supplemental receipts do not directly close gates. Preserve rejection report hashes and the protected original submission. The rejection summary is untrusted and contains hashes, not approvals. If output fails after journal commit, inspect the journal and reconcile before retrying. Do not reset or truncate the journal.

A VERIFIED_FOR_INTAKE result grants no execution authority. The evaluator must still show all applicable prerequisites satisfied. Stop on invalid signatures, unknown roles, mismatched identity, expiry, replay, altered artifacts, journal/checkpoint mismatch or uncertain trusted time.


## OD-07 target comparison

The ten recorded policy values are page default 20, page maximum 100, JSON body 2 MiB, studio configuration 1 MiB, Brick placements 2,000, completed export 50 MiB, Brick guard 10 MiB, export deadline 30 seconds, two concurrent exports per instance, and peak RSS below 70% of container memory. The target operator must capture actual configured and observed values with original observation hashes. The product owner must provide the candidate-bound od07-owner disposition; the existing numerical approval does not establish target capacity.
