# OD-07 authorization and evidence protocol review

## Scope and finding

This follow-up reviews PR #14 at `ffd24043b7c3b038a4e2a9b00b4467c4df1eb968`, based on PR #13 at `a42d5227ce56b5e2cae389fa06ef01f55b290cbe`. It proposes a protocol and tests a simulation. No execution service is implemented. OD-07 remains BLOCKED, WP12 NOT ACCEPTED, target execution DISABLED and production NO_GO.

## Findings

| Severity | Finding in the proposed design | Resolution required before implementation |
| --- | --- | --- |
| High | The earlier design names reservation, consumption and leases without defining their transaction boundary. A crash or duplicate request could reuse authority. | Consume at durable reservation with exclusive target lease in the same transaction. Keep permanent nonce and execution tombstones. |
| High | A lease alone cannot stop a partitioned controller or a guest already holding access. | Fence every privileged operation at an independent enforcement point. Quarantine the target until old access, in-flight work and guest lifetime are independently resolved. |
| High | The design lacks a rollback and split-brain rule for the ledger. A restored backup could reissue a consumed nonce. | Require a single authoritative quorum log and independently anchored committed head. Refuse acquisition on divergence or uncertain failover. |
| High | Receipt ordering, signer roles and replay handling were underspecified. A valid signature could be reused with different artifacts or a false cleanup assertion. | Bind all receipts to one execution and fence, separately authenticate telemetry and infrastructure cleanup, and atomically persist acceptance once. |
| Medium | Clock authority, revocation latency and key rotation were unspecified. | Use ledger time for validity, monotonic deadlines for elapsed time, online revocation checks and independently pinned, versioned trust roots. |
| Medium | The PR #14 tests exercise local decisions and a SQLite race. They cannot establish isolation, actual cleanup or trustworthy measurement. | Keep those claims limited to simulation and require platform and independent authority tests. |

## State machine and transactions

Authorization state and execution state are separate. An authorization starts ISSUED. A successful acquisition atomically records RESERVED, grants the exclusive lease and records LEASED, and marks the authorization CONSUMED. RESERVED is an audit transition inside the transaction and never a launchable externally visible state. Consumption is permanent even when the execution fails. Expiration or revocation blocks any further use and retains the consumed tombstone.

| Transition | Preconditions and durable effect |
| --- | --- |
| Issue | Verify owner approval, scope, unique execution ID and issuer nonce; persist ISSUED with validity and immutable scope digest. |
| Reserve and lease | In one serializable transaction check current trust, revocation, ledger time, scope, unused nonce and target availability. Consume, allocate a strictly increasing target fence and record lease owner and deadline. Commit before issuing any capability. |
| Start | Check current lease and fence at the enforcement point. Persist launch intent and an idempotent guest identity before launch. Record RUNNING only after independently confirmed creation. Ambiguous launch is quarantined. |
| Renew | Compare current owner, execution, fence and unexpired lease in a transaction. Cap renewal at authorization expiry. Reject delayed, stale or revoked renewals. |
| Complete | Validate independent telemetry, cleanup, artifact bytes and receipt against the current run and fence. Persist the receipt and terminal COMPLETED state atomically. Release the target only after verified cleanup. |
| Fail or interrupt | Fence the run, deny further capabilities and retain consumed authority. Record FAILED or INTERRUPTED and quarantine the target until independent cleanup is established. |
| Expire or revoke | Atomically record EXPIRED or REVOKED authorization, invalidate the fence and interrupt any active run. Preserve prior consumption. Deny renewal and launch. |
| Reconcile | Independently establish guest termination, access revocation, drain of in-flight operations and artifact disposition. Release quarantine only after durable evidence. Retry needs a fresh authorization. |

Terminal runs never return to RUNNING. Duplicate requests cannot create a second guest or consume again. A completed receipt remains a historical record, subject to later trust revocation and review. Conflicting state, unknown outcomes and invalid transitions fail closed.

## Fencing and partition behavior

The ledger allocates a monotonically increasing fence per target, bound to execution ID, owner and lease deadline. The trusted launch broker, credential issuer, egress gate and evidence acceptance service must validate the current fence and authorization before each privileged action. A token carried by a controller has no authority by itself. A stale controller cannot renew or publish a result. The enforcement points reject old fences even if messages arrive late.

Fencing cannot undo an already accepted request. Revoke access, stop the guest and establish that in-flight work has drained before granting a new target lease. If this cannot be established, keep the target quarantined. On partition, enforcement points deny new operations when they cannot establish current authority. Bound already issued credentials and local deadlines; measure the residual revocation window and obtain approval for it before any deployment.

The ledger needs a single committed history with quorum and durable, externally anchored log head and epoch. Reject stale replicas, divergent heads and backup rollback. Recovery must reconcile against that independent head and outstanding guests. A restored database without proof of the latest committed head cannot issue leases. The simulation assumes an atomic trusted anchor and transaction. Real failover and anchor consistency remain proof obligations.

## Crash consistency

| Crash point | Retry and evidence disposition |
| --- | --- |
| Before reservation | Retry the same authorization only if the authoritative ledger proves it remains issued and valid. No execution evidence exists. |
| After reservation before lease | Both changes are one transaction. A partial commit is invalid. If commit outcome is unknown, query the authoritative log and quarantine until resolved. |
| After lease before guest creation | Authorization is consumed. Fence and reconcile launch intent and guest inventory. Fresh authorization required for a new attempt. |
| During guest execution | Fence immediately, revoke access, terminate and drain independently. Retain partial artifacts as interrupted. No resume with the old nonce. |
| After guest completion before receipt | Preserve artifacts as unaccepted. Recover only with independent records and an unambiguous still-valid transition, otherwise interrupt and quarantine. |
| After receipt before consumption | Consumption already occurred at reservation. Receipt and completion commit together. An uncertain commit is resolved from the ledger without re-execution. |
| During cleanup | Keep the target quarantined until independently verified stop, revocation and drain. Record failure if verification is unavailable. |
| During evidence transfer | Keep source and destination under controlled custody, verify complete inventory and hashes, and record transfer outcome. Retry transfer only, never collection. |

## Time and revocation

Ledger time determines validity and lease expiry. The trusted service must detect clock rollback and bound clock uncertainty; deny acquisition when time is uncertain. Controller wall clocks are diagnostic. Guest timestamps are untrusted. Monotonic clocks bound elapsed runtime locally and must not be compared across machines. Record trusted start and end times and independently timestamp telemetry.

Revocation and acquisition serialize in the ledger. Revocation winning first denies acquisition. Acquisition winning first is fenced and interrupted by revocation. Delayed messages must recheck current state. Test expiry while running and the worst-case propagation interval at every enforcement point. Loss of connectivity fails closed and initiates teardown.

## Receipt and custody contract

Use a versioned canonical serialization with strict schema, duplicate-key rejection, bounded integers and explicit encoding. Domain-separate authorization, controller receipt, telemetry and infrastructure cleanup signatures. Select an approved asymmetric signature algorithm and pin the trust roots independently. Bind key ID, role and algorithm to the trusted registry. Reject unknown, revoked or out-of-policy keys. Rotation requires authenticated registry updates and an explicit historical verification policy. Quarantine affected receipts on compromise.

The controller signs execution ID, authorization digest, target and fence, source and workload identities, actual collector and policy digests, trusted interval, outcome, artifact inventory hashes, and hashes of independently signed telemetry and cleanup records. Telemetry signs the same execution, fence, target and measured interval with its own observations and artifact binding. Infrastructure independently signs guest termination, access revocation and drain. Guest output may be signed as a statement of origin only. It cannot establish measurement truth or cleanup.

Verify actual transferred bytes against the signed inventory. Reject missing or extra artifacts, wrong scope, stale fences, wrong roles, conflicting time intervals, absent independent telemetry and replayed receipts. Persist acceptance once per execution in the trusted ledger. Retain failed and partial attempts separately. Custody records identify sender, receiver, transfer time, hashes and access controls. Capacity acceptance remains a separate owner decision.

## Compromise matrix

| Compromise | Trust remaining and response |
| --- | --- |
| Collector | Treat all its output as untrusted. Independent telemetry and infrastructure observations remain necessary. Revoke its access, stop the guest and quarantine artifacts. |
| Guest OS | External egress, controller and hypervisor may remain trusted. Reject guest cleanup and time claims. Stop and isolate the guest and investigate its access. |
| Controller | Its receipt alone loses trust. Independently revoke capabilities, quarantine receipts and reconcile against ledger, telemetry and infrastructure records. |
| Ledger | Uniqueness and revocation are no longer assured. Stop all acquisitions, reconcile the independently anchored log and inventory, rotate affected authority and require new approvals. |
| Signing key | Reject affected signatures under the revocation policy. Quarantine the affected time range, rotate roots through an authenticated channel and independently revalidate evidence. |
| Hypervisor | Guest isolation and host-observed cleanup may be false. Isolate the host, revoke access and treat affected measurements as untrusted. Require independent infrastructure investigation. |
| Telemetry provider | Measurements are untrusted even with valid signatures. Quarantine the campaign, investigate and require independent corroboration or a new authorized run. |

## Simulation and proof obligations

The [offline model](../ops/release-dependencies/test_od07_protocol_model.py) uses a serialized in-memory ledger, synthetic clocks and public fixture MAC keys. Its rollback anchor and independent signers are assumptions. It exercises races, fences, revocation, receipt binding and recovery without launching processes or contacting a target. It does not validate distributed consensus, cryptographic deployment, OS isolation or physical cleanup.

Before execution, independently verify serializable durable transactions, failover and rollback resistance, enforcement-point fencing, revocation latency, platform isolation and teardown, credential scope, trusted time, signature and key lifecycle, telemetry independence and custody. Exercise controller and infrastructure failures on separately authorized disposable systems. Obtain explicit target, workload and execution authorization. No numerical capacity decision follows from this review.
