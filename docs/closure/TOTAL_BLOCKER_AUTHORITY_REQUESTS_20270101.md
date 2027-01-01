# Acceptance authority requests

These requests apply to Render service `srv-dcnrkh0ae00c73fk19hg` and
Supabase project `hdvnatsdjsfchpffsyul` only. The running application is
`3f823169efa8e8bb464ccc5fc9f6975c5e7436df`, deployment
`dep-dcrq3e0m7kps73a8qc5g`. Production remains NO_GO. No decision is
recorded by this document. See the [current register](BLOCKER_REGISTER.md).

## Database custodian — recovery point and SSL window

Please authorize an acceptance-only recovery point and a separate SSL
enforcement window. The Supabase Free dashboard reports no scheduled project
backups. Identify any existing independently controlled backup, its age,
integrity, access and restore evidence. If none exists, authorize a consistent
logical backup to approved encrypted storage and a restore check into a new
isolated nonproduction destination, under the [recovery procedure](../CROSS_CLUSTER_RECOVERY_PROCEDURE.md).
Record the recovery point, hash, tested restore, retention and custodian.
Do not purchase a plan or copy credentials into the repository.

Before enabling Supabase Enforce SSL, verify project ownership, all clients,
the recovery point and the approved disconnect window. Capture the
[read-only snapshot](../../ops/acceptance/closure-observation-readonly.sql)
and Render connection evidence. Enable the setting in the project dashboard
only after approval. Reconnect the acceptance service in the window and verify
readiness, verify-full client TLS and PostgreSQL-facing TLS for new sessions.
Stop on shared clients, failed recovery checks or failed TLS. Keep writes
disabled. Any reversal or further reconnect requires custodian control.

## Clock authority — identity; database custodian — execution

The clock authority must approve distinct lineage, epoch and transition IDs,
an evidence reference and the recovery/fencing policy for this database.
The database custodian must separately authorize one privileged initialization
after verifying the backup, primary, session affinity across transactions,
lock contention, exclusion of stale writers and at most 100 ms midpoint skew.
Use the reviewed commands in the [execution pack](ACCEPTANCE_EXECUTION_PACK_20270101.md).
Verify the committed identity, monotonic advancement and mismatch rejection.
On uncertain commit, stop and reconcile the durable row; never retry
initialization automatically or restore an older watermark as live authority.

## Acceptance owner and deployment owner — Book/Brick only

After TLS and clock verification, authorize two controlled accounts and a
bounded Book/Brick write window for the named candidate, including retention
and cleanup policy. The deployment owner may then stage the separately guarded
studio profile and approved clock identity. Keep Paper and cursor listing off.
Verify save, reopen, logout/login, history, restore, exports, exact replay,
concurrent conflict, lost acknowledgment and cross-account denial. Verify
durability after an authorized restart. Stop on any ownership, CSRF, clock or
transaction failure; remove the write profile and retain audit records.

## Sender custodian — controlled delivery

Confirm Mailjet Free, the active sender and quota for the configured API
account. Designate a recipient and authorize one verification and one reset
test. The recipient confirms receipt and redeems links without sharing tokens.
Verify single use and old-session revocation. Stop on unexpected recipient,
quota failure or missing receipt. Revoke test sessions and retain redacted
statuses only. No payment or mailbox permissions are requested.

## Key custodian — OR-05

Approve the actual status authority, caller access, key identifiers,
revocation propagation, retention and recovery policy. Stage its HTTPS endpoint
and credential through the secret interface only after approval. Verify
ACTIVE, DECRYPT_ONLY, REVOKED, unavailable, nonce uniqueness and clock
mismatch against the approved target. Retain custody and revocation evidence
in the controlled system. Stop on stale or unverified status; keep listing off.
See the [authority contract](../CURSOR_STATUS_AUTHORITY.md).

## Deployment/security owner — OR-08 and target resources

Approve the isolated target, actual running image and source, trusted immediate
peers, direct-access policy and a bounded measurement window. Render reports a
public web service with an all-IPv4 inbound rule. That does not establish a
trusted proxy boundary or private-network denial. Verify actual peers and
header replacement, spoof and duplicate rejection, direct-path denial and
correlated ingress. Measure approved OD-07 workloads, memory, CPU, deadlines,
cancellation and two-worker recovery against the approved limits. Stop on
identity or capacity failure and cancel the load. Retain independent telemetry
and the [target evidence](SECURITY_TARGET_HANDOFF.md). No target load was run.

## Product owner — OD-PAPER-05 and separate activation

Review the [criterion matrix](PAPER_OWNER_REVIEW.md) and
[provenance recovery](PAPER_PROVENANCE_RECOVERY_20270101.md). The recovered
bytes match the pinned manifest, but the original execution association and
registry discrepancy remain unresolved. Recommended disposition is NOT
SATISFIED until the custodian establishes that association or the product
owner formally accepts a documented provenance exception, and all target
security/resource criteria are met. Record the decision, rationale, evidence
hash and remaining conditions in the controlled owner record. The owner
selected a different disposition for discussion; no disposition was supplied
or approved in this record. Activation requires a separate scoped decision
after all criteria pass. Keep Paper disabled until then.

## Release authority — production

Only after all mandatory gates pass, review the final evidence manifest,
production configuration, migrations, monitoring, recovery and regression
results. Obtain separate release authorization naming the candidate and window.
Stop on missing evidence or failed checks. No production operation is authorized
by this request.
