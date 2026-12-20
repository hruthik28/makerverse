# Deployment plan

**Status — proposed, approval required. No production infrastructure has been created or deployed.** Release remains blocked by the [release readiness record](RELEASE_READINESS.md). Preparing an image or opening a PR grants no release authority.

## Hosting proposal

Use one Java 21 container serving the compiled React application and REST API on the same HTTPS origin, with private PostgreSQL 17. Render is a candidate for a small deployment because it supports prebuilt images and managed PostgreSQL. Selection, region, budget, data residency, domain and operator ownership require owner approval. The optional Render workflow is disabled by default. See [configuration](PRODUCTION_CONFIGURATION.md) and [CI/CD](CI_CD.md).

| Provider | Fit and operational dependencies |
| --- | --- |
| Render | Docker image-backed web service, managed PostgreSQL, TLS and paid backup/PITR options. Verify private networking, database certificate validation, ingress header handling and separate migration-job access before selection. |
| Railway | Container services and PostgreSQL with volume backups. Verify restore isolation, backup schedule, TLS, network controls and usage limits. |
| AWS ECS/Fargate with RDS | More control over private networking, IAM and recovery. Requires an ALB, certificate/DNS, registry, secrets, task definitions, migration task, monitoring and an operator for the additional infrastructure. |

For a preliminary budget, Render advertises web hosting from $7/month and paid PostgreSQL compute from $6/month plus storage from $0.30/GB-month. A 5 GB database and entry web service therefore start around $14.50/month before workspace fees, email, backups, bandwidth, monitoring and taxes. This is a floor, not a capacity recommendation. Budget a larger instance and a second environment after measuring JVM memory, Argon2 concurrency and export workloads. AWS and Railway costs depend on resource usage and region. Recheck prices before approval.

Sources checked 2026-12-20 — [Render Docker hosting](https://render.com/hosting/docker), [Render PostgreSQL](https://render.com/hosting/postgresql), [Render recovery](https://render.com/docs/postgresql-backups), [Railway pricing](https://railway.com/pricing), [Railway backups](https://docs.railway.com/volumes/backups), [AWS Fargate pricing](https://aws.amazon.com/fargate/pricing/), [AWS ECS pricing](https://aws.amazon.com/ecs/pricing/).

## Required resources

- DNS zone and verified hostname, TLS termination with renewal, HTTP-to-HTTPS redirection and a trusted ingress that strips client-supplied identity headers. Restrict direct application access.
- A non-root container with port 8080 or the platform's `PORT`, memory/CPU limits, private temporary space and readiness probes.
- Private persistent PostgreSQL with separate `makerverse_app` and `makerverse_migrator` roles, verified TLS, backup retention and isolated restore capability.
- An SMTP service with authenticated STARTTLS, verified sender and delivery monitoring. Configure independent secrets in the hosting secret store.
- Restricted registry access, protected GitHub environments, an independently authorized migration runner, alert routing, an on-call owner and a log retention policy.

PostgreSQL stores durable application data. Exports are generated on demand and are not retained. Provide bounded private temporary storage if the selected runtime needs it. No application disk or object store is required by the approved design.

## Deployment sequence

1. Obtain written approval of provider, budget, region, release scope, artifact digest, operational owners, data retention, recovery objectives and rollback window. Close applicable [release gates](RELEASE_CRITERIA.md). Paper and shared workflow activation require their separate authorizations.
2. Provision the approved environment through the authorized operator. Configure DNS and TLS, secret references, private database access, backups, monitoring and protected GitHub environments. Verify settings without printing secret values.
3. Run CI and publish an approved candidate using the manual candidate workflow. Record its commit and immutable image digest. Verify the registry image and CI result.
4. Take and verify a pre-migration recovery point. Rehearse the migration and old/new application compatibility in an isolated target. Provision database roles using the reviewed role procedure adapted to the managed service. The local SQL assumes database name `makerverse` and the named roles. Review changes with the DBA before execution.
5. Run the image as a separate one-off migration job with the migrator identity. Inject its database URL, user and password through that job's secret store as `MAKERVERSE_DATABASE_URL`, `MAKERVERSE_DATABASE_USER` and `MAKERVERSE_DATABASE_PASSWORD`. Use arguments `--spring.main.web-application-type=none --makerverse.migrations.run=true`. Wait for exit zero and verify Flyway history and grants. Never give the running web service migration credentials. Record the job result against the digest.
6. After owner approval and evidence review, set the repository authorization variables and dispatch the protected deployment workflow with the commit, digest and evidence reference. The proposed Render adapter requests a deploy of the matching image. Configure the image-backed service and secret hook beforehand, with automatic deploys disabled. A successful hook response only confirms acceptance of the request.
7. Confirm rollout and readiness in the provider dashboard. Run the [production smoke procedure](PRODUCTION_SMOKE_TEST.md) against the approved HTTPS URL. Observe errors, latency and mail delivery for at least 15 minutes. Record evidence and obtain the release decision.
8. On a failure, stop rollout and follow the [rollback plan](ROLLBACK_PLAN.md). Remove the authorization flag after the approved window.

## Migration command

The following command is for an authorized isolated migration job with environment variables injected by the secret manager. The image reference must be the approved digest. Run it only from an approved network with verified database TLS.

```sh
docker run --rm \
  --env MAKERVERSE_DATABASE_URL \
  --env MAKERVERSE_DATABASE_USER \
  --env MAKERVERSE_DATABASE_PASSWORD \
  "$APPROVED_IMAGE" --spring.main.web-application-type=none --makerverse.migrations.run=true
```

Do not enable automatic migrations on the application identity. Check the migration logs in restricted storage and verify the expected versions using `ops/postgres/verify-migrations.sql` with the migration identity. Never include connection strings or credentials in evidence.

## Verification boundary

DNS, certificates, external ingress, managed backups, secret custody and production connectivity require a selected, authorized target. They remain unverified. The default application still contains sample workspaces and gated studio integrations. A full V1 deployment requires the applicable implementation and acceptance decisions.
