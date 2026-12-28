# Deployment plan

**Approval required.** No production infrastructure, candidate publication or deployment is authorized by this document. Release remains blocked in [Release readiness](RELEASE_READINESS.md).

## Hosting and operating requirements

The proposed architecture uses one Java 21 image serving the built frontend and API on the same HTTPS origin, with private PostgreSQL 17. Exports are generated on demand. Durable application state resides in PostgreSQL. Provide bounded temporary space, outbound SMTP and access to the secret store. Use a trusted ingress, DNS, certificate renewal, restricted registry access, monitoring and an on-call operator.

| Provider | Assessment |
| --- | --- |
| Render | Proposed image-backed web service and managed PostgreSQL. Verify private connectivity, certificate trust, migration-job access, backup retention and trusted ingress before selection. |
| Railway | Container and PostgreSQL services with usage-based billing. Verify backup schedules and restore boundaries, private networking and resource limits. |
| AWS ECS/Fargate and RDS | More control over network, identity and recovery. Requires task definitions, registry, load balancer, certificate, DNS, secrets, migration task and monitoring ownership. |

Render lists paid PostgreSQL compute from $6/month and storage from $0.30/GB-month. Its example 2 GB web service is $25/month and 2 GB database compute is $40/month. With 5 GB storage that example is about $66.50/month before other services. It is a planning example, not a capacity guarantee. Railway charges a subscription minimum and resource usage. AWS charges for allocated compute and additional services. Recheck region, prices, backup retention and taxes before approval.

Sources checked 2026-12-20 include [Render pricing](https://render.com/pricing), [Render recovery](https://render.com/articles/how-to-backup-and-restore-postgresql-databases), [Railway pricing](https://docs.railway.com/pricing), [Railway backups](https://docs.railway.com/volumes/backups) and [Fargate pricing](https://aws.amazon.com/fargate/pricing/).

Size the JVM with measured concurrency, password hashing and export workloads. The image limits Java heap to 70% of container memory. Leave room for native memory and the operating system. The default pool is 10 connections per instance. Reserve database capacity for migrations and administration. Establish traffic, latency, recovery and availability objectives before choosing instance sizes.

## Authorized release sequence

1. Obtain approval for provider, region, budget, domain, retention, RPO, RTO, operators and release scope. Preserve separate studio and shared-workflow gates.
2. Configure private database networking, verified TLS, ingress, secret references, backup retention, alert routing and protected GitHub environments. Disable automatic provider deployments. Verify all controls without printing secrets.
3. After publication approval, enable the candidate gate for the approved window and manually dispatch the candidate workflow from main. Record the successful CI run, commit and immutable image digest. Disable the gate afterward.
4. Take a verified recovery point. Rehearse the migration against an isolated restored copy and establish old/new application compatibility. Provision the reviewed runtime and migrator roles with the DBA.
5. Run the approved one-off migration job using the migrator identity. Verify exit status, Flyway history, privileges and compatibility. Stop on failure and follow [Rollback](ROLLBACK_PLAN.md).
6. After explicit deployment approval, temporarily enable the deployment variables and dispatch the protected deployment workflow with the commit, digest and evidence reference. Reviewers must inspect the evidence before approval.
7. Confirm the provider reports the expected digest and ready instances. Run [Production smoke](PRODUCTION_SMOKE_TEST.md), observe for at least 15 minutes and record the owner decision. Remove temporary authorization.

The Render adapter requests an image deployment through a secret hook. It does not provision resources, execute migrations or establish release authority.

## Migration job

With an approved digest and secret-manager injection into the isolated job, an authorized operator may run

```sh
docker run --rm \
  --env MAKERVERSE_DATABASE_URL \
  --env MAKERVERSE_DATABASE_USER \
  --env MAKERVERSE_DATABASE_PASSWORD \
  "$APPROVED_IMAGE" --spring.main.web-application-type=none --makerverse.migrations.run=true
```

Use the migration identity only for this job. The web service uses the restricted runtime identity. Check ordered Flyway history and effective grants. Do not print connection strings. The production web profile rejects migration execution.

## Local packaged verification

Install frontend dependencies and Chromium, then run the disposable harness described in [CI/CD](CI_CD.md). It builds the same image and checks browser smoke, PostgreSQL and recovery. The local HTTP smoke uses a disposable profile; HTTPS, DNS, SMTP and managed-service controls require target evidence.

## Incident diagnostics

Check liveness and readiness separately, then inspect restricted structured logs by request ID. Review database pool saturation, migration status, mail outbox failures and recent changes. Keep credentials, request bodies and tokens out of incident records. Escalate integrity or isolation failures immediately and follow the [Rollback plan](ROLLBACK_PLAN.md).


## Render target binding

The protected image deployment adapter requires `MAKERVERSE_RENDER_SERVICE_ID`,
`RENDER_DEPLOY_HOOK` and `RENDER_API_KEY` in the production environment.
The API credential needs service read access. The adapter verifies the exact
service identity, image repository, disabled auto-deploy and image-backed
configuration before requesting a deploy. Never log the hook or token.

A Git-backed Docker service cannot use this image override. A commit-based
Render build does not establish the scanned image digest. Review the
[production gate campaign](PRODUCTION_GATE_CAMPAIGN.md) and verify recovery
before changing the service backing. Changing backing may trigger deployment.
## V1 scope and release preflight

The current owner decision includes Paper, Book, Brick, Shared Assistance and
Shared Workflow. Build candidate images with
`MAKERVERSE_PRODUCTION_STUDIOS_UI=true` as the candidate workflow specifies.
The target runtime must enable Paper integration and the existing project,
Book, Brick, cursor and export features through protected environment
configuration. Validate database role, migrations, TLS, backups and rollback
against the exact candidate before changing the target. Do not enable these
settings on the live service during preparation. Shared project access is
enforced server-side using current membership.

The existing Render service remains Git-backed with automatic deployment off.
An image candidate alone does not establish that this service can deploy it.
Use the protected provider path only after its identity, publication and
authorization checks pass. No deployment is authorized by this document.
