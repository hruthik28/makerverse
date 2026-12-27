# Protected release authorization verification

## Render image source provisioning

The protected production workflow can reuse a pre-existing image Build Source
identified by `MAKERVERSE_RENDER_IMAGE_BUILD_SOURCE_ID`. Alternatively, with
`MAKERVERSE_RENDER_TRANSITION_AUTHORIZED=true` and the separate protected
`MAKERVERSE_RENDER_PROVISION_IMAGE_SOURCE=true`, it can provision an unlinked
image source for the verified candidate digest. The source ID variable must be
empty in provisioning mode. These settings do not grant release authority.
The existing signed release and migration checks, published image verification,
service identity, free plan, disabled automatic deployment and previous live
deployment checks remain mandatory.

The adapter lists sources in the designated workspace and reuses only an exact
matching isolated source. Otherwise it requests `POST /v1/build-sources` with
an image URL pinned by digest and no service links, build settings or plan.
It re-reads the source and checks its identity before linking it via the
configuration-only `PATCH /v1/services/{serviceId}`. The adapter itself does
not request a deployment. The subsequent protected workflow can request one
only after its existing authorization checks. A changed live deployment stops
the configuration update. An ambiguous creation response is not retried in the
same execution. A later authorized run can discover the deterministic source
name. Failed operations never delete sources or services automatically.

Render documents image sources as pointing at an existing external image with
no build performed. Build sources consume pipeline minutes while creating
builds, and pre-deploy commands can consume minutes after linking. This path
does not create compute, change a plan or initiate a build. Confirm workspace
billing and registry access before enabling it. Build reuse is in limited early
access and may change. Provider permission, image access, actual in-place
linking and rollback must still be verified on the designated service. No live
provisioning or deployment is established by the local tests.

See [Create a build source](https://api-docs.render.com/reference/create-build-source),
[Update service](https://api-docs.render.com/reference/update-service) and
[Render build reuse](https://render.com/docs/build-reuse). The API key needs
workspace Build Sources read/write access and Services read/write access,
plus the existing deployment permission for the later deploy request.

The deployment workflow requires the protected production environment. Its environment protection and main-only branch policy are checked before evidence verification. The service ID and both independent policy SHA-256 pins must come from protected environment configuration. Workflow-dispatch inputs cannot set these values.

The protected environment supplies base64-encoded release policy and evidence bundle secrets, and a separate base64-encoded V1 trust policy. The release policy has `schemaVersion: 1` and `keys` using the public key shape in `ops/readiness/trust-policy.schema.json`. The release and migration keys must have distinct RSA moduli and authority identities. The V1 policy uses the existing version 2 contract and its independently obtained pin. Its referenced evidence must already be available in the checkout with matching hashes. No raw private evidence should be committed to make a release pass. If the required sanitized evidence is unavailable, the workflow remains blocked.

The release bundle has `schemaVersion: 1`, `release` and `migration` signed records. Each record contains `schemaVersion`, `id`, `keyId`, `authorityIdentity`, `kind`, `gate`, `signature`, `sourceCommit`, `imageDigest`, `environmentId`, `scope`, `decision`, `verifiedAt`, `expiresAt` and `evidence`. The signature uses the existing V1 canonical JSON and RSA verification convention. The release record uses kind `authorization`, gate `release`, decision `APPROVED` and scope `book-and-brick`. Its evidence contains the source identity, registry SHA-256 and complete gate-status map. The verifier independently evaluates the committed current evidence under the pinned V1 policy and requires an exact map match. Only the explicitly listed Paper and shared gates in `book_brick_scope.py` are excluded from the release dependency check. Their original dispositions remain unchanged. The signed release decision is separate from the original evaluator result.

The migration record uses kind `target`, gate `migration-target`, decision `VERIFIED` and the same scope and identity binding. Its evidence contains the required boolean checks, a SHA-256 and base64 bytes of the migration report. The report binds source, image, environment and checks. Both records must be current for at most 24 hours. The independently evaluated migration and rollback gates must also pass. The authorized signers must verify the underlying recovery and migration evidence before signing. The verifier cannot create evidence or authenticate an unconfigured authority.

The protected deploy hook must identify the same Render service as the signed records. The workflow compares the protected service identifiers and retains the Render API check for an image-backed service with matching repository and automatic deployment disabled. The workflow still requires candidate publication, scan verification and protected environment approval. No policy, keys, approvals or target evidence are created by this change. Missing configuration or unsatisfied gates prevents deployment.

## Current-main local evidence

The protected verifier renews eligible local gate records from the latest
successful current-main CI and dependency-review runs. It rechecks the
workflow definitions, run attempts, job results, artifact hashes and source
identity through the existing authenticated GitHub binding. A newer failed or
pending run blocks renewal. The temporary index is kept under the ignored
local directory and removed after verification. Non-local records remain
unchanged. This does not satisfy the separate focused-validation, target,
provenance, owner or release gates.

The verifier still requires genuine independently pinned V1 evidence and
signed release and migration records. An informational supplemental pass
cannot replace the original evaluator's focused-validation requirement.

## Local rollback rehearsal

Build the previous source into a local Docker image with the
`org.opencontainers.image.revision` label set to its full commit. Then run
`python -B ops/postgres/rehearse-previous-source.py --previous-image <local-image-id> --previous-commit <full-commit>`
on Docker Desktop Linux. The script creates a uniquely named disposable
PostgreSQL project, applies current migrations, checks the schema, and checks
the rebuilt previous source's readiness against that database. It removes
only its own disposable resources afterward.

This checks startup and schema compatibility with synthetic data. A rebuilt
image does not establish the historical deployed artifact's identity. This
rehearsal does not prove restoration of production data, full workflow
compatibility, or production rollback safety.
