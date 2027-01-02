# Paper authority execution queue

This is an unsigned operator queue. It grants no permission to change a
hosted system. The [machine-readable queue](authority-queue.json) reconciles
40 distinct requests across 16 authority packets and the security bootstrap
packet. Repeated context artifacts are indexed once by path and digest.
Authorization and observation requests remain separate. The two history paths
are alternatives. The existing [intake instructions](../paper-authority-packets-20270102/INTAKE.md)
remain authoritative for signed receipts.

The 21 PASS_LOCAL gates retain their existing evidence. No target or owner
approval was received. The historical OD-07 approval is retained, and the
separate target comparison and current disposition remain outstanding.
The pinned Paper snapshot matches its SHA-256 and Git blob. Its original
execution custody remains unverified.

## Parallel authority queue

| Authority | Work that can start independently | Dependency before execution or disposition |
| --- | --- | --- |
| Security administrator | Independently review public policy, roles, scopes and protected installation | Independent fingerprint channel, protected host and journal; follow the [bootstrap](../../closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md) |
| Time authority | Prepare fresh challenge-bound proof | Live challenge, independently trusted time, 120-second expiry and at most 2 seconds uncertainty |
| Evidence custodian | Seek original execution association and custody statement | If unavailable, leave custody unresolved; product owner may consider the separate exception |
| Product owner | Review WP11 visual evidence, historical provenance and separate shared-scope decisions | OD-07 target disposition needs measured capacity; OD-PAPER-05 needs all criterion evidence |
| Database custodian | Review protected recovery, SSL window, affinity, migration and clock provisioning requests | Each operation needs its own scoped approval and recovery prerequisites |
| Independent database verifier | Prepare independent TLS and affinity observation plan | Custodian-approved window and verified isolated project |
| Clock authority | Review unique lineage, epoch and transition | Separate database-custodian authorization required before single-use provisioning |
| Deployment owner | Review candidate configuration, rollback and later activation scope | Separate activation decision after OD-PAPER-05 and all prerequisites |
| Deployment/security owner | Review ingress, security, cursor and resource windows | Verify real candidate, isolation and approved window before target observations |
| Key custodian | Prepare candidate-bound key-status, revocation and rotation observations | Approved scope, trusted clock and actual key authority; never return key material |
| Environment operator | Prepare bounded workload and rollback observations | Distinct authorized target windows, recovery and cleanup stop conditions |
| Acceptance owner and verifier | Prepare controlled Book/Brick two-account journey | TLS, clock, write profile and explicit write authorization first |
| Sender custodian, controlled recipient and delivery verifier | Prepare sender and recipient decisions separately | Verified sender, explicit recipient and delivery window before sending |
| Release authority | Review release requirements | All mandatory gates and separate release authorization |

The JSON retains each individual role and request ID, including authorization
and target-evidence requests. No message has been sent. Do not use the
acceptance, email or Paper procedures until the relevant authority has actually
approved the operation.

## Commands for authorized operators

These commands are instructions only. Use independently verified non-secret
identifiers and paths from the actual approval. Do not paste credentials into
commands. Stop on candidate, environment, scope, time or recovery mismatch.

### Protected intake

Follow [the administrator checklist](../../closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md)
for the exact challenge, signed time proof, receipt database, independent
journal checkpoint, intake, export and evaluation commands. The managed pin
was unavailable or unverified on this host. Do not substitute a caller pin.
Inspect an existing protected journal with

    python -s -B ops/readiness/receipt_journal.py --database $journal

A valid signature is insufficient without the correct signer role, candidate,
scope, execution window, artifact hashes and journal continuity. Reevaluate
after each accepted batch. Stop on rejection or an uncertain journal commit.

### Database and clock

Only the authorized custodian may use these read-only probes. The affinity
probe uses transient session advisory locks and needs its own approval.
Service configuration and CA must be independently verified for the isolated
acceptance project. The TLS probe observes the PostgreSQL leg as well as the
client connection. Obtain provider evidence for the actual pooler topology.

    python -B ops/acceptance/verify_runtime_tls.py --service $service --host $hostName --database $database --root-cert $caPath --runtime-role $runtimeRole --authorization-reference $tlsApproval --execute-readonly
    python -B ops/acceptance/session_affinity.py --service $service --host $hostName --database $database --authorization-reference $affinityApproval --execute-authorized-probe
    python -B ops/readiness/verify_migrations.py

The last command checks the local catalog only. The custodian must separately
verify target migration history through V21, protected recovery, and
application compatibility. SSL enforcement needs its own approved disconnect
and rollback window. No setting change is performed here.

For clock provisioning use the separately authorized procedure in
[the clock handoff](../../closure/ACCEPTANCE_CLOCK_AND_PERSISTENCE_HANDOFF_20261231.md)
and the guarded SQL. Obtain lineage, epoch and transition approval from the
clock authority first, then separate one-time provisioning authorization from
the database custodian. Stop on uncertain commit; never retry initialization.

### Security and resources

The security owner authorizes the window. The key custodian supplies actual
active, decrypt-only, revoked, unavailable, stale/replay and rotation
observations. Ingress requires real peer, sanitized-header and direct-access
observations from the approved vantage. Validate retained ingress evidence
with the independently verified policy fingerprint

    python -B ops/security/verify_ingress_observations.py --policy $policyPath --policy-sha256 $independentPolicyHash --observations $observationsPath

The environment operator must collect the target resource manifest and raw
measurement artifacts under an approved bounded window. The repository's
`collect_target_resource.py` deliberately disables target collection. Its
local runner and local results cannot establish target capacity. If no
independently approved target measurement driver is available, stop and
request one from the deployment/security owner. Do not use the local image
as target identity.

After signed target and owner records have passed protected intake, compare
the bound resource observations with the approved policy

    python -B ops/readiness/evaluate_resource_limits.py --manifest $manifest --limits $limits --trust-policy $trustPolicyPath --trust-sha256 $managedPin --target-attestation $targetRecordId --limit-attestation $limitRecordId

The ten recorded limits are page default 20, page maximum 100, JSON body
2 MiB, studio configuration 1 MiB, 2,000 Brick placements, completed export
50 MiB, Brick export 10 MiB, 30,000 ms deadline, two concurrent exports and
peak JVM RSS strictly below 70% of the container limit. Check cancellation,
worker saturation, recovery, fingerprints and cleanup as well as the numeric
comparisons. Target evidence and owner disposition remain separate.

### Product and deployment decisions

The JSON contains the 13 actual OD-PAPER-05 criterion IDs and their current
statuses. The product owner must review each bound evidence record, including
historical provenance and target dependencies. No criterion is approved by
this worksheet. If a provenance exception is proposed, use the
[unsigned request](../paper-critical-path-20270102/paper-provenance-exception-request.md).
The deployment owner makes a separate, subsequent activation decision with
candidate, routes, limits, window and rollback. Paper remains disabled.
Release and shared-workflow decisions remain separate.
