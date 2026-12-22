# Deployment readiness

**Production remains NO_GO.** No provider, target, budget or deployment is authorized by this document.

## Package and configuration

The Docker image serves the frontend and API on one origin. PostgreSQL 17 is private and stores durable state. The application uses bounded temporary resources for exports. Review the [deployment plan](DEPLOYMENT.md), [production configuration](PRODUCTION_CONFIGURATION.md) and [resource policy](PRODUCTION_RESOURCE_POLICY.md) before selecting a host.

Configure runtime secrets through the target secret store. Supply the database URL with verified TLS, separate runtime and migration identities, HTTPS public origin, trusted ingress peers, active and retained key identifiers and key material, and authenticated STARTTLS mail. The production validator rejects incomplete configuration. Never put secret values in Git, workflow inputs or logs.

Run migrations through the separately privileged migration job. Verify migration history and runtime grants before starting the application. Check readiness, liveness, same-origin behavior, session and CSRF controls. Confirm proxy header sanitization and direct-path denial at the actual ingress.

## Release controls

The candidate workflow is manually dispatched and requires the protected candidate environment and explicit repository authorization. It binds the scanned local image identity and source revision to the published digest and uploads sanitized evidence. The deployment workflow separately checks the protected production environment and authorization. Neither workflow was dispatched by this campaign.

Before any future authorized deployment, verify the exact candidate digest, scan and SBOM evidence, target configuration and approved recovery plan. Follow the [production runbook](PRODUCTION_RUNBOOK.md). Roll back using the [rollback plan](ROLLBACK_PLAN.md) after checking schema compatibility.

## Hosting dependencies

Provide a container runtime, private managed PostgreSQL, registry, secret store, TLS ingress and DNS, outbound authenticated mail, backup storage and monitoring with an on-call owner. The provider comparison and illustrative cost assumptions are in the [deployment plan](DEPLOYMENT.md). Capacity, retention, region and recovery objectives still require target evidence and authorized decisions.
