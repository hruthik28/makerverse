# OD-07 execution boundary design

## Decision and scope

The [protocol review](OD_07_AUTHORIZATION_EVIDENCE_REVIEW.md) refines this
proposal's transaction, fencing, recovery and receipt requirements. Those
requirements govern the proposed protocol where this overview is ambiguous.

This is a proposed design for a separately authorized non-production campaign. It grants no execution authority. The existing `target_capacity.py run` remains disabled. OD-07 is BLOCKED, WP12 is NOT ACCEPTED, and production is NO_GO. No target, collector, credential or infrastructure is supplied. Structural verification is not operational security evidence.

## Trust model

Protect the target, its data and credentials, the approved workload and source identity, the authorization ledger, the evidence and the owner's decision. Assume an operator may replay requests, a collector or dependency may be malicious, a workspace writer may replace files, and a runner may crash or lose connectivity. A compromised host administrator or signing authority can defeat controls within its own trust domain. Independent verification and separation of duties limit the resulting trust claim.

The boundaries are the owner authorization service, trusted execution controller, isolated collector, non-production target, independent telemetry service, and evidence custodian. The collector receives only the scoped capability and writes bounded output to a disposable volume. It cannot sign receipts or access the controller, ledger, telemetry credentials, host filesystem or production network. Target identity and source identity are independently checked by the controller. The target and telemetry service remain separate trust domains.

## Isolation choices

| Approach | Linux | Windows | Decision |
| --- | --- | --- | --- |
| Disposable process | Process group and limits help cleanup; shared user and host access remain. | Job objects help lifetime control; the user token can still access host resources. | Insufficient alone. |
| Restricted container | Namespaces, read-only mounts, dropped capabilities, syscall filtering and cgroups constrain access. Shared kernel and host daemon remain trusted. | Windows containers have different isolation and feature support; process isolation shares the kernel. | Useful defense in depth, insufficient without independently enforced network and identity boundaries. |
| Disposable VM | Dedicated guest kernel and external network controls reduce host exposure. | Hyper-V isolated Windows guest or dedicated VM separates kernels; verify host and guest controls. | Preferred minimum when combined with a trusted controller and external controls. |
| Stronger sandbox | SELinux or AppArmor, seccomp and user namespaces can further restrict the guest. | Restricted tokens, AppContainer where compatible, and job objects can add restrictions. | Validate compatibility and enforcement on the actual platform. Do not assume availability. |

Recommend one disposable VM per authorized execution, with a separate trusted controller, externally enforced egress and independently collected telemetry. Use a restricted process inside the guest. A container may package the collector inside the guest. A shared host process or container alone cannot meet the stated host-credential and compromised-collector threat. Residual risks include hypervisor escape, controller compromise, target misidentification and compromised telemetry. If isolation cannot be verified, refuse execution.

## Enforcement contract

The owner must approve concrete limits before execution. Bind CPU quota, memory, process count, disk, runtime, output and artifact byte caps in the signed policy. The controller enforces a monotonic deadline and aggregate byte accounting while streaming output. Limit concurrent executions per target and globally. Reject missing limits and fail closed on limit violations. Do not change the proposed workload or numerical capacity candidates.

Use a read-only, digest-pinned collector image and source bundle. Verify exact bytes before launch and mount the verified snapshot read-only. No host mounts, container socket, privileged mode or inherited host identity. Use an isolated writable scratch volume with quotas. Reject links, traversal, unexpected files and mutable paths during evidence transfer. Verify hashes on the bytes actually transferred.

Enforce deny-by-default egress outside the guest. Permit only the independently resolved, authorized target identity and approved ports, plus separately justified controller services. Pin approved addresses and validate TLS identity. Prevent DNS rebinding by resolving through a trusted resolver and enforcing destination rules on every connection. Reject redirects to any destination outside the signed scope. Deny metadata endpoints and production networks. Record policy decisions without recording credentials.

On Linux use cgroups and a controller-owned VM lifecycle. On Windows use a Job Object with kill-on-close for guest processes and controller-owned VM termination. On timeout, interruption or loss of lease, stop the whole guest, revoke credentials and collect independent termination and network observations. Destroy scratch storage only after controlled evidence transfer or record its loss. An unverified cleanup is a failure requiring operator investigation. The controller must reconcile orphaned guests after restart.

## Authorization and replay

The proposed signed authorization contains schema version, issuer and key ID, execution ID and random nonce, target identity and permitted operations, source commit and source-set digest, workload, collector, image and policy digests, separate private Paper authorization reference where applicable, validity start and expiry in UTC, limits and an owner approval reference. Use canonical encoding and an approved signature scheme. Verify issuer trust and revocation independently. A signature authenticates the statement and does not consume it.

The trusted service owns a durable ledger with unique issuer and nonce keys and unique execution IDs. In one transaction, validate current authorization and revocation, reserve the execution ID and acquire the target concurrency lease. Only the winning reservation may launch. Persist the reservation before issuing credentials. Never release a consumed nonce for reuse, even after a crash. Record transitions from reserved to running to completed or failed, and mark abandoned reservations interrupted. Use lease fencing to prevent an old controller from continuing after takeover. Require a fresh authorization for a retry. Enforce expiry during execution and revoke the lease and credentials on expiry or cancellation.

The local controller can check signatures, hashes, time and resource configuration. It cannot establish global uniqueness or revocation using local files. The trusted ledger and target lease enforce those properties across runners. Log immutable transition records with execution ID, actor, policy digest, timestamps and outcome. Fail closed when the service is unavailable.

## Credential isolation

Construct the guest environment from an explicit allowlist. Do not inherit host environment, home directories, agent sockets or credential stores. Obtain short-lived, audience-restricted credentials from a separately approved issuer only after reservation. Deliver them through a protected in-memory channel with restricted access, never command arguments, logs or evidence. Scope credentials to the approved non-production target and operations. Revoke or expire them on completion, interruption or authorization withdrawal. The trusted controller holds issuer access outside the guest. Secret scanning and redaction are defense in depth and cannot prove absence of leakage.

## Evidence and custody

Structural evidence establishes schema and byte consistency only. Collector output is untrusted even when internally consistent. An independent telemetry service records target identity, measurement intervals, resource and database observations, errors and recovery. The trusted controller records actual image identity, launch and stop events, enforced policy and cleanup observations. Bind both to the execution ID and authorization digest.

The controller signs a receipt over the authorization and source identities, workload and policy hashes, actual collector digest, UTC start and end, outcome, telemetry references and artifact hashes, and independent cleanup observations. Use a protected signing service with key rotation and revocation. The collector never has the signing key. Verify signatures against independently pinned trust material and check timestamps and revocation. Reject missing, partial, conflicting or expired records. A receipt from a compromised controller is insufficient without independent telemetry and custody.

Transfer bounded, redacted artifacts to a restricted custodian. Record byte hashes, sender and receiver identities, timestamps, access controls and immutable receipt references. Retain failed attempts separately. Verify hashes after transfer and use independent review before capacity evaluation. Only the authorized owner can approve numerical limits. A collector cannot authenticate its own measurements or prove cleanup by asserting success.

## Dependencies and acceptance

Before any implementation or target run, obtain separate approval for the target, isolation platform, identity issuer, ledger, egress enforcement, telemetry, signing and custody services. Validate Windows and Linux controls on their actual platforms, including crash recovery and independent teardown verification. Require independent security review, adversarial tests, representative workload approval and explicit execution authorization. The synthetic matrix in [the validation plan](OD_07_ADVERSARIAL_VALIDATION.md) describes the limits of local evidence. No design or test here accepts WP12 or OD-07.

## Source review

The existing [offline verifier](../ops/release-dependencies/target_capacity.py) rejects `run` before argument processing. Its `authorize` checks signed scope but does not provide a global ledger. Its `verify_snapshot` checks structural consistency and explicitly returns `authorityVerified=False`. The [workload](../ops/release-dependencies/workloads.json) remains proposed. The [runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md) describes the current restrictions. Source identities are recorded in the validation plan.
