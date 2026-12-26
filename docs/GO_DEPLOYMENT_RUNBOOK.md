# Deployment and recovery runbook

## Authority and scope

Production remains NO_GO until the applicable release gates and explicit
authorization are recorded. This runbook does not authorize a deployment,
candidate publication, target exercise or Paper activation. The protected
manual workflows must remain disabled unless their separate approvals exist.

## Preflight

1. Record the approved source commit, immutable candidate image digest,
   scanner/SBOM evidence, migration versions and compatibility review. Verify
   the candidate evidence against the image identity and source revision.
2. Verify the production environment's required reviewers, prevention of
   self-review and main-only deployment branch policy. Confirm the release
   authorization and provider selection through the approved process.
3. Confirm the restricted runtime and migration identities, verified database
   TLS, secret-manager references, HTTPS origin and trusted ingress behavior.
   Never print secret values or connection strings. Keep studio flags gated.
4. Verify a current independently reviewed backup, restore evidence, approved
   recovery objectives and compatible rollback image. Record the incident
   owner and rollback decision authority.
5. Run the authorized migration procedure separately with the restricted
   migrator. Production application startup must not run Flyway automatically.
   Stop if migration compatibility or recovery evidence is uncertain.

## Authorized rollout and observation

Use only the protected deployment workflow with the approved immutable image
and release evidence reference. A successful request does not establish a
successful rollout. Verify the provider's actual running digest and the
approved HTTPS origin. Run the protected production smoke workflow only
after its separate authorization. Observe readiness, error rates, latency,
database pool saturation, outbox failures and backup age. Record timestamps,
safe trace IDs and the decision in controlled evidence storage.

Liveness indicates process availability. Readiness checks database connectivity;
neither verifies access isolation, mail delivery or recovery. Verify those
separately through the approved evidence procedure.

## Rollback and recovery

Stop rollout on failed readiness, authentication, isolation or data integrity.
Restrict traffic if confidentiality or integrity is at risk. Check the previous
image's compatibility with the current schema before requesting a rollback to
its immutable digest. Recheck affected workflows and monitor the recovery.

If compatibility is unknown, stop writes and escalate to the incident owner.
Do not run ad hoc down migrations or restore over the live database. Follow
the [cross-cluster procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) for an
authorized isolated restore. Verify archive integrity, migration history,
data, ownership, effective grants and cleanup. Measure elapsed recovery and
data loss against approved objectives. Obtain separate cutover authorization.

## Evidence boundaries

The [production configuration](PRODUCTION_CONFIGURATION.md) and
[rollback plan](ROLLBACK_PLAN.md) describe required settings and decisions.
Disposable CI proves only the exercised local paths. Target key custody,
ingress, retention, recovery objectives and release authorization require
independent evidence. The [blocker register](PRODUCTION_BLOCKERS.md) remains
authoritative for open gates.

## Deployment evidence guard

The protected workflow checks the successful candidate publication job and its
source and image manifest. Release and migration approval verification is not
implemented. A free-text evidence reference cannot authorize deployment.
The workflow therefore stops before requesting a deployment until an
approved authenticated verifier is implemented and reviewed. Do not remove
the guard or enable production deployment to work around it.
