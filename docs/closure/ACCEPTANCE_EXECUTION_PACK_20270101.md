# Acceptance execution pack

Baseline application 292fe156e5e92eb56ad368717c7925498f561e1f, Render service
srv-dcnrkh0ae00c73fk19hg, deployment dep-dcrlrj942hec73aui0r0. These local
changes have not been deployed. Production NO_GO. Paper runtime remains disabled.
This document grants no external authorization.

## Database custodian — SSL window

Confirm project hdvnatsdjsfchpffsyul in the authenticated provider console,
its ownership, backup reference and every client using it. Stop if any client
belongs to another environment. Record the current SSL setting, session counts,
candidate identity, window and custodian approval. Configure the approved
libpq service makerverse_acceptance_custodian outside the repository with
certificate and hostname verification. Obtain credentials through the approved
secure mechanism. Confirm the actual database name before setting
$expectedDatabase. Do not print connection strings or credentials.

From the repository root, in the custodian's authorized session:

```powershell
psql -X "service=makerverse_acceptance_custodian sslmode=verify-full" -v ON_ERROR_STOP=1 -v "expected_database=$expectedDatabase" -f ops/acceptance/preflight-readonly.sql
```

The output is a read-only baseline. The observer TLS flag and PostgreSQL-facing
session flags describe their respective database legs. Zero TLS sessions can
occur when the pooler connects to PostgreSQL without TLS. It does not establish
whether the JDBC client verified the pooler certificate. Confirm the
candidate's redacted acceptance_connection_evidence log has
verifyFullConfigured=true, roleMatches=true, primary=true and clientTls=PEER_CERT_PRESENT.
Inspect all clients with the custodian's statistics privileges. Zero visible
runtime sessions or unknown TLS values are inconclusive.

Only after the custodian authorizes the disconnect window, enable Enforce SSL
for this project in Supabase Database settings. Reconnect the acceptance service
in the approved window and repeat the command and JDBC diagnostic. Require
readiness, new runtime sessions and PostgreSQL-facing TLS=true for all of them.
Retain redacted before/after settings, counts, timestamps and deployment ID.
Stop if readiness or TLS fails. Keep writes stopped. The custodian decides
recovery and any enforcement reversal in a separately approved window.

## Clock authority and database custodian — one-time transition

Verify the session-affine pooler path, primary status, midpoint clock skew at
or below 100 ms, backup reference and exclusion of all writers. Transaction
pooling cannot support the session advisory fence. Confirm lock ownership
across transactions and contention from a second authorized session; release
and close both sessions. Record the named clock authority's distinct lineage,
epoch and transition UUIDs and durable evidence reference. Obtain separate
database-custodian authorization for the privileged transition. No runtime
credential may initialize the row.

```powershell
psql -X "service=makerverse_acceptance_custodian sslmode=verify-full" -v ON_ERROR_STOP=1 -v "expected_database=$expectedDatabase" -f ops/acceptance/clock-preflight-readonly.sql
# Only in the approved window, with values from the approved record:
psql -X "service=makerverse_acceptance_custodian sslmode=verify-full" -v ON_ERROR_STOP=1 -v "expected_database=$expectedDatabase" -v "lineage=$lineage" -v "epoch=$epoch" -v "transition=$transition" -v "evidence=$evidenceReference" -f ops/acceptance/provision-clock-guarded.sql
```

Require a pristine FENCED row before execution. After commit inspect the
durable identity, monotonic watermark, matching runtime authority and stale
writer exclusion. Test mismatches in a disposable environment. Stop on an
uncertain commit, lost session affinity or excess skew. Reconcile the durable
row with the custodian before any further action. Never retry initialization
automatically or restore an older watermark as live authority.

## Acceptance owner — hosted Book and Brick

The owner must authorize the exact candidate, time window, two controlled
accounts, Book/Brick-only writes and test-data retention. The deployment owner
must separately stage the authorized studio profile, approval reference,
matching lineage and epoch, and scoped persistence/export/history flags after
clock provisioning. Startup checks are technical guards and do not authenticate
an approval reference. Keep Paper and cursor listing disabled.

After the owner authorizes execution, use separate clean browser contexts.
Register and verify the two controlled accounts only after sender authorization.
For each studio create a project, save a change, log out and back in, refresh
and reopen, inspect history and restore a previous revision as a new save.
Download the supported exports and hash the actual files. With the second
account, request the first account's project, revision and export and require
denial. Check missing CSRF and foreign Origin rejection. For a lost save
response retry the identical operation identity, payload and deadline and
require the same result; changing the payload with the same identity must fail.
Inspect the resulting revision count. Stop on any isolation or clock failure.
Retain redacted statuses, revisions and artifact hashes. Revoke test sessions;
retain data unless the custodian approves a reviewed cleanup of those IDs.

## Sender custodian — controlled email

Confirm current Mailjet Free plan, active sender, quota and designated recipient.
Obtain permission for verification and reset messages to that recipient. No
mailbox access is requested. Once authorized, from frontend run:

```powershell
node scripts/observe-controlled-mail.mjs --authorized-controlled-recipient
```

The operator uses the designated mailbox manually, redeems the verification
link, requests reset, redeems it once and confirms old sessions are revoked.
The observer records only route labels, statuses and operator-reported receipt.
Provider acceptance alone does not prove delivery. Stop on quota, unexpected
recipient or failed redemption. Never retain links, tokens or credentials.

## Remaining decisions

The key custodian supplies authenticated cursor status authority, key IDs,
revocation policy and custody evidence. Verify active, decrypt-only, revoked,
unavailable and nonce uniqueness against the trusted clock before enabling
listing. The deployment/security owner supplies actual ingress peers, direct
access restrictions, running image identity and a bounded OD-07 workload
window. Capture spoofing, deadline, saturation, memory and recovery evidence
on that target. Local tests cannot close OR-05 or OR-08.

The product owner reviews [the Paper matrix](PAPER_OWNER_REVIEW.md).
The seventh historical snapshot remains unresolved. OD-PAPER-05 is not
satisfied. Separate activation authorization is required after satisfaction.
