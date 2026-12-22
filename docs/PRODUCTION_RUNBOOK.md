# Production operations runbook

**NO_GO.** This runbook prepares an authorized operator. It grants no access, deployment, capacity testing or capability activation.

## Before a release

1. Obtain the scoped release authorization and the decisions listed in [Release blockers](RELEASE_BLOCKERS.md). Verify the exact source SHA, immutable image digest, security evidence and migration compatibility.
2. Confirm the target identity, private database, verified TLS, trusted ingress, DNS, certificate renewal, secret-store roles and monitoring ownership. Use the [deployment checklist](DEPLOYMENT_READINESS.md).
3. Verify a recent encrypted backup, retention and an isolated restore against the approved recovery objectives. Record measured recovery times and data boundaries.
4. Confirm feature gates and release scope. Paper runtime and separately gated shared capabilities require their own authorization.

## Observe and respond

Use readiness for traffic admission and liveness for process health. Check database connectivity, pool saturation, error rates, latency, outbox backlog and export failures. Route alerts to the assigned operator. Correlate sanitized logs using request identifiers. Keep tokens, credentials, request bodies and personal data out of incident records.

If readiness fails, stop traffic admission and inspect the current migration state and dependency health. If integrity, isolation or clock authority fails, fence affected operations and escalate to the security and database owners. Preserve sanitized evidence in the approved store.

## Recovery

Follow the [rollback plan](ROLLBACK_PLAN.md) and [cross-cluster recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md). Verify schema compatibility before reverting an image. Restore into an isolated database first, validate ownership and data integrity, and obtain authorization before changing a live connection. Record actual recovery point and elapsed recovery time. Do not reuse old authority or clock lineage without the prescribed fencing procedure.

## Incident closure

Record the incident timeline, affected version, actions and observed results. Recheck health, isolation and audit events before resuming authorized traffic. Escalate any remaining evidence gap through the [security handoff](closure/SECURITY_TARGET_HANDOFF.md).
