# Acceptance authority requests — 2027-01-01

These requests are prepared for the responsible authorities. None has been sent or approved by this package. Scope is the isolated acceptance service and project only. The production decision remains NO_GO.

Source identity: `source-set-sha256:47086f6bdab406c5f24288ca430543f7ba9f6e663303b4aac6ab4777cd33f5b2`. Registry SHA-256: `efe5febdf16b933a5e3a9c89a9b5329dac02433d692155e557ed889dda957d99`. The deployed application is `1c36ee312cca2b634372800cfba7688305a06235` on `dep-dcrra92vcj2c7388vck0`; verify its actual image and configuration again before any target operation.

The proposed windows are up to 30 minutes for SSL and scoped Book/Brick writes, 15 minutes for one guarded clock initialization, and 60 minutes for at most two repetitions per approved isolated target workload and format. These are requested limits and require actual authority approval. Mail tests are limited to one verification and one reset for the designated recipient.

Each section below can be forwarded to its named authority. The [response template](external-closure-requests-20270101.json) is unsigned and carries no authorization. For release intake, use the [controlled attestation schema](../../ops/readiness/attestation.schema.json) with an independently pinned, scoped trust policy. Store original evidence in controlled custody, publish only redacted references and hashes. A refusal or incomplete response keeps the gate open.

## Execution order

1. Verify target identity, client inventory, recovery point and restore isolation. Obtain the database custodian's separate SSL window before changing the setting.
2. Reconnect in the approved window and verify both TLS legs and actual session affinity. Obtain clock authority lineage/epoch approval and separate database-custodian authorization for one guarded initialization.
3. Only after TLS and clock verification, obtain scoped Book/Brick write authorization and run two-account persistence, replay, recovery and export checks. Disable the write profile at window end.
4. Independently obtain sender/recipient consent for controlled mail, key custody approval for cursor tests and deployment/security authorization for ingress and resource measurements. Stop on identity drift or failed safety checks.
5. Review WP11 implemented visuals, WP12 target capacity and Paper provenance/readiness. Shared assistance and workflow implementation each require a separate scope decision. Paper activation and production release each require separate authorization.

## visual-owner

**Authority** Product owner.

**Request to send** Please review implemented WP11 states against MVR-VIS-02, including missing and historical captures. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Current visual index and browser captures.

**Evidence required** Build-bound screen/viewport review, findings and signed disposition.

**Risk and stop conditions** Stop on missing states or unresolved critical accessibility findings.

**Rollback or containment** Return rejected states for correction; preserve previous captures.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## od07-owner

**Authority** Product owner.

**Request to send** Please review target capacity against the ten previously approved OD-07 values and decide WP12 applicability. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Authorized representative target measurements.

**Evidence required** Signed candidate/environment-bound capacity disposition; link existing OD07_OWNER_APPROVAL_20261229.md.

**Risk and stop conditions** Stop if any approved workflow exceeds a bound or target evidence is absent.

**Rollback or containment** Retain approved values and revise candidates through a new owner decision.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## resource-target

**Authority** Deployment and environment operator.

**Request to send** Please measure Paper, Book and Brick representative workloads, deadlines, concurrency and recovery on an isolated target. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Approved isolated target and bounded workload window; Paper activation remains disabled.

**Evidence required** Running source/image identity, CPU, cgroup memory and RSS, per-run output correctness, cancellation and two-worker recovery.

**Risk and stop conditions** Stop on identity drift, capacity pressure or failed cancellation.

**Rollback or containment** Cancel load and confirm worker and temporary-resource recovery.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## resource-policy-comparison

**Authority** Product owner and environment operator.

**Request to send** Please compare target observations against approved OD-07 numerical policy. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** resource-target and od07-owner.

**Evidence required** Signed policy comparison with workload and accounting references.

**Risk and stop conditions** Stop if target measurements are incomplete or exceed approved bounds.

**Rollback or containment** Keep release blocked and return the limit decision to the owner.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## cursor-target

**Authority** Key custodian.

**Request to send** Please provide authenticated deployment-managed cursor status authority and verify key lifecycle. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Approved key authority and trusted clock.

**Evidence required** Custody and scoped endpoint identity, ACTIVE/DECRYPT_ONLY/REVOKED/unavailable, nonce uniqueness, clock binding and revocation latency.

**Risk and stop conditions** Stop on stale status, untrusted endpoint or missing custody.

**Rollback or containment** Disable listing and preserve audit evidence; use custodian recovery policy.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## proxy-target

**Authority** Deployment security owner.

**Request to send** Please verify trusted immediate peers, canonical header replacement, duplicate/spoof denial and direct-access blocking. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Approved ingress topology and bounded test window.

**Evidence required** Correlated edge and application observations bound to actual running image and network topology.

**Risk and stop conditions** Stop if direct access is reachable or peer identity is unverified.

**Rollback or containment** Stop probes; retain restricted configuration and investigate.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## security-target

**Authority** Deployment security owner.

**Request to send** Please verify target security controls and disposition of internal findings. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Approved target security scope, proxy-target and cursor-target.

**Evidence required** Authenticated target security observations, key custody and scoped findings disposition.

**Risk and stop conditions** Stop on unexpected access or exposure.

**Rollback or containment** Disable test traffic, retain audit trail and remediate.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## clock-target

**Authority** Clock authority.

**Request to send** Please approve the lineage, epoch, transition identity and fencing policy. A separate database-custodian decision is required before initialization. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Separate clock authority decision and custodian execution authorization after TLS.

**Evidence required** Identity and transition approval, protected recovery point, session affinity, skew, monotonicity, fencing and restart evidence.

**Risk and stop conditions** Stop on ambiguous commit, skew, stale writer or missing recovery.

**Rollback or containment** Keep writes fenced; reconcile durable row before any retry; never restore an older watermark as live authority.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## recovery-target

**Authority** Database custodian.

**Request to send** Please authorize an isolated backup and restore rehearsal with explicit RPO/RTO and retention. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Verified acceptance project and approved recovery destination.

**Evidence required** Protected recovery point, hash, verified isolated restore, grants, data integrity, elapsed time and cleanup.

**Risk and stop conditions** Stop on unknown identity, hash mismatch or nonempty destination.

**Rollback or containment** Preserve source; remove only positively identified disposable resources under retention policy.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## deployment-configuration

**Authority** Deployment owner.

**Request to send** Please verify acceptance-only configuration and dependency health without exposing secrets. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Database custodian SSL decision and separate target ownership verification.

**Evidence required** Running commit/image, secret references by name, TLS on each leg, health, configuration and ingress identity.

**Risk and stop conditions** Stop on production binding, conflicting credentials or failed readiness.

**Rollback or containment** Restore approved acceptance configuration; keep write profiles disabled.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## migration-target

**Authority** Database custodian and environment operator.

**Request to send** Please verify migration ordering and compatibility on the isolated target. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Protected recovery point and authorized scope.

**Evidence required** V21 history, schema/grants, backup reference, compatibility and rollback evidence.

**Risk and stop conditions** Stop on drift or failed preflight; no unapproved migration.

**Rollback or containment** Preserve source and use reviewed isolated recovery procedure.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## rollback-target

**Authority** Environment operator.

**Request to send** Please verify a bounded isolated rollback and recovery procedure. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** recovery-target and approved execution window.

**Evidence required** Candidate-bound rollback observations, irreversible-change review, RPO/RTO and cleanup.

**Risk and stop conditions** Stop if destination or recovery point cannot be independently identified.

**Rollback or containment** Preserve original evidence and source; escalate failed recovery.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## paper-history

**Authority** Evidence custodian and product owner.

**Request to send** Please establish original execution association for the pinned seventh Paper snapshot or document a formal provenance exception. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Pinned SHA-256 3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65.

**Evidence required** Pinned bytes, original execution custody and registry reconciliation or explicit exception with rationale.

**Risk and stop conditions** Stop on missing custody; matching bytes alone do not establish execution provenance.

**Rollback or containment** Preserve original records and keep the historical claim unresolved.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## paper-owner

**Authority** Product owner.

**Request to send** Please decide OD-PAPER-05 criterion by criterion, including the historical disposition. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** paper-history, target security, resource and recovery evidence.

**Evidence required** Signed readiness disposition, evidence hashes, limitations and target security/resource evidence.

**Risk and stop conditions** Stop if any mandatory criterion lacks evidence or formal disposition.

**Rollback or containment** Keep Paper in V1 scope and runtime disabled.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## paper-activation

**Authority** Product owner and deployment owner.

**Request to send** Please separately authorize a bounded Paper activation only after readiness passes. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** paper-owner and all applicable target controls.

**Evidence required** Scoped activation decision, candidate, window, rollback and hosted verification.

**Risk and stop conditions** Stop if OD-PAPER-05 or target controls remain unsatisfied.

**Rollback or containment** Disable Paper runtime and retain evidence; no production release implied.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## shared-assistance

**Authority** Product owner.

**Request to send** Please decide scoped authorization for versioned template browsing and bounded deterministic suggestions. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Separate owner scope approval before implementation.

**Evidence required** Named studios, approved dimensions/profile pins, explicit confirmation, ambiguity handling and resource contract.

**Risk and stop conditions** Stop on implicit writes, unsupported input or cross-owner access.

**Rollback or containment** Withdraw opt-in; retain existing studio contracts.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## shared-workflow

**Authority** Product owner.

**Request to send** Please decide scoped authorization for shared revision selection, conflict recovery and confirmed deletion. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Separate owner scope approval before implementation.

**Evidence required** Named studios, version/receipt rules, retention, irreversible deletion policy and security tests.

**Risk and stop conditions** Stop on ownership mismatch, uncertain deletion or unsafe replay.

**Rollback or containment** Disable new routes; preserve revisions and receipts; irreversible deletion needs approved recovery policy.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## release

**Authority** Release authority.

**Request to send** Please decide production release only after all mandatory gates pass. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** All applicable release criteria and separate release window.

**Evidence required** Candidate-bound complete manifest, operational readiness, recovery, security and explicit signed release scope.

**Risk and stop conditions** Stop on any missing gate or authority.

**Rollback or containment** Use separately approved rollback; keep production NO_GO until authorized.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## acceptance-ssl

**Authority** Database custodian.

**Request to send** Please authorize acceptance-only Supabase SSL enforcement in a disconnect window. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Independent project identity and approved recovery.

**Evidence required** Project ownership, client inventory, protected recovery point, client verify-full and PostgreSQL-facing TLS after reconnect.

**Risk and stop conditions** Stop on shared clients, unverified recovery or failed reconnect.

**Rollback or containment** Custodian controls reversal and reconnect; writes remain disabled.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## acceptance-persistence

**Authority** Acceptance and deployment owners.

**Request to send** Please authorize two controlled Book/Brick test accounts and a bounded write window. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** TLS and guarded clock provisioning verified.

**Evidence required** Scoped authorization, clock/TLS proof, save/reopen, restore, export, isolation, replay and uncertain outcome evidence.

**Risk and stop conditions** Stop on CSRF, ownership, fencing or transaction failure.

**Rollback or containment** Disable write profile, retain receipts; cleanup only approved test data.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## mailjet-delivery

**Authority** Sender custodian and controlled recipient.

**Request to send** Please confirm current Mailjet Free plan and active sender; designate recipient and authorize verification/reset messages. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Controlled recipient consent; secrets remain in Render.

**Evidence required** Provider sender status, actual recipient receipt, token redemption, reset replay denial and old-session revocation.

**Risk and stop conditions** Stop on quota, unexpected recipient or missing receipt.

**Rollback or containment** Stop dispatch tests and revoke test sessions; preserve redacted results.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## acceptance-session-affinity

**Authority** Database custodian.

**Request to send** Please verify actual session affinity and both TLS legs before guarded clock provisioning. Scope is acceptance only. Please return the decision, authority reference, timestamp, conditions and evidence hashes through the controlled authority process.

**Prerequisites** Approved connection topology and protected recovery point.

**Evidence required** Client hostname/certificate verification, pooler-to-PostgreSQL TLS, backend session identity across transactions, lock contention and skew.

**Risk and stop conditions** Stop on transaction pooling, unstable session identity or unverified TLS.

**Rollback or containment** Leave clock fenced and escalate to provider.

**Response recorded** None for this request. Existing decisions remain preserved in the owner record.

## clock-provisioning-authorization

**Authority** Database custodian.

**Request to send** Please separately authorize one guarded clock initialization after the clock authority approves lineage and epoch and the database preflight passes. Limit execution to the acceptance project and a proposed 15-minute window.

**Evidence required** Protected recovery reference, stable session affinity, primary, skew at most 100 ms, exclusive lock and durable initialized row.

**Risk and stop conditions** Stop on ambiguous commit, failed affinity, skew or identity mismatch. Reconcile the durable row without automatic retry.

**Rollback or containment** Keep writes fenced. Never restore an older watermark as live authority.

**Response recorded** None. Use the reviewed [execution pack](ACCEPTANCE_EXECUTION_PACK_20270101.md) after both separate decisions.
