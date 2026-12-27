# Production gate closure campaign

## Scope and authority

The requester designated the existing Render service as the intended production target and delegated ordinary project decisions. Book and Brick are in scope. Paper activation and shared assistance/workflows remain outside this release. See [release scope](BOOK_BRICK_RELEASE_SCOPE.md). No paid provisioning, data deletion, or unverified deployment is authorized.

The following decisions record project scope. They do not supply signed target evidence or grant unconditional release approval. The governing registry remains [requirements.json](../ops/readiness/requirements.json). Its original authorization and applicability requirements remain in force.

- Visual acceptance remains pending build-bound review and actual manual observations.
- OD-07 numerical approval is deferred until representative target measurements support limits and workflow consequences.
- Paper owner approval and activation are deferred. Preserve the provenance requirement.
- Shared assistance and shared workflows are excluded from this solo release. Their original gates have no applicability disposition mechanism, so their original statuses remain unchanged.
- Release approval is conditional on verified applicable prerequisites. No production deployment has been executed in this campaign.

## Execution plan and dispositions

Baseline is main cfea0e2003ace4573516cb7aea5bdbd911443423, following PR #35. The previous 22-gate ledger was evaluated at PR #34. Original statuses below are retained for traceability. The actions describe remaining evidence, not completed target tests.

| Gate | Prior disposition | Action or decision |
| --- | --- | --- |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | Obtain approved clock lineage, fencing and restart observations on the bound target. |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | Verify key custody, rotation, revocation, nonce uniqueness and expiry against isolated target data. |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | Verify runtime profile, database binding, secrets and ingress. Existing service is Git-backed. |
| evidence-and-release | PASS_LOCAL | Previously passed locally. Recheck only after a relevant regression or source-bound evidence change. |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | Restore a verified backup in isolation and test ordered Flyway migration and compatibility. |
| od07-owner | BLOCKED_OWNER_DECISION | Defer numerical approval until authenticated representative target measurements exist. |
| paper-activation | NOT_AUTHORIZED | Keep disabled for this release. Separate activation requires genuine Paper readiness evidence. |
| paper-history | NOT_SATISFIED | Preserve historical records and obtain original custody evidence before any future Paper activation. |
| paper-owner | BLOCKED_OWNER_DECISION | Defer Paper approval pending provenance and criterion-level evidence. |
| paper-runtime | NOT_SATISFIED | Keep production Paper endpoints inaccessible and creation rejected. |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | Verify ingress peer policy and spoofed-header rejection through an authorized isolated path. |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | Verify backup integrity and isolated restore, record recovery point and duration. |
| release | NOT_AUTHORIZED | Conditional only. Authorize deployment after mandatory target checks and recovery pass. |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | Compare approved OD-07 limits with actual target observations once available. |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | Measure approved bounded workloads and independent telemetry on the target. |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | Verify a previous deployable artifact and compatible schema, then rehearse recovery in isolation. |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | Verify runtime identity, effective grants, auth, CSRF, key custody and redacted configuration. |
| shared-assistance | NOT_AUTHORIZED | Exclude shared assistance from solo release scope. Preserve disabled runtime. |
| shared-assistance-implementation | NOT_SATISFIED | No implementation required for the declared solo scope. Governing gate remains unsatisfied. |
| shared-workflow | NOT_AUTHORIZED | Exclude shared workflows from solo release scope. Preserve disabled runtime. |
| shared-workflow-implementation | NOT_SATISFIED | No implementation required for the declared solo scope. Governing gate remains unsatisfied. |
| visual-owner | BLOCKED_OWNER_DECISION | Record build-bound visual and keyboard review; automated results cannot establish manual screen-reader acceptance. |


## Provider observations

Read-only provider inspection identified the designated Render web service as Git-backed Docker, auto-deploy off, free plan, with deployment dep-dcnsbv8ae00c73fm28d0 at source 95f65f0bbefb419099b7d079649c5c4e2198ad48. Browser requests to the service root and health endpoints returned 502 during this review. Provider logs showed a prior startup and graceful shutdown. The shutdown cause was not confirmed.

Supabase project bnxhamosvkvttubtghut reported healthy PostgreSQL 17.12. Read-only administrator metadata showed 19 successful Flyway entries and restricted role attributes. This does not prove the Render service uses that role or database. No user data was inspected or changed. Backup, isolated restore, runtime identity and rollback remain unverified.

A read-only Render metrics query at five-minute resolution returned two CPU
samples (0.0033–0.0047 CPU) and three memory samples (205–238 MiB) for the
older deployment. HTTP latency, request count and instance-count series were
empty. These idle observations do not establish capacity or OD-07 limits.
The Supabase advisor reported ten mutable function search-path warnings.
The observed security-definer functions had fixed paths. Review the remaining
trigger-function warnings before any migration. No live DDL was executed.

## Deployment path

The existing service is Git-backed. Render documents image overrides for image-backed services only. A Git commit deployment rebuilds from source and does not establish the previously scanned image digest. The deployment adapter now rejects mismatched service hooks, Git-backed services, mismatched image repositories and automatic deployment settings. It requires a protected service ID variable and a read-only Render API credential. These have not been configured here.

Before any rollout, verify a recovery point and isolated restore, identify the actual runtime database role, and establish a compatible rollback. An image-backed transition can itself trigger a deployment. Review the provider's supported transition and recovery path before making that change. No service backing was changed.

References include the [Render deploy API](https://api-docs.render.com/reference/create-deploy) and [prebuilt image deployment guide](https://render.com/docs/deploying-an-image).

## Remaining target verification

Run the approved scoped probes and independently bind observations to source, artifact and environment. Verify SMTP delivery and alert routing using authorized destinations. Perform bounded capacity checks and record actual keyboard and screen-reader coverage. After prerequisites pass, publish the immutable candidate, verify the protected deployment and run live Playwright smoke tests for Book and Brick with Paper disabled. Record failures and recovery actions. Do not treat local checks as target acceptance.
