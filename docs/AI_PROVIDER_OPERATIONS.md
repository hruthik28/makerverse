# AI provider operations

## Release boundary

The designated Render service remains the target. Book and Brick are in scope. Paper and shared workflows remain deferred under the existing policy. Production remains NO_GO until the signed release and migration requirements pass. No provider configuration, paid plan, or live database changes were made during this investigation.

## Build Source adapter correction

The transition adapter now requires a pre-existing image Build Source and
links it using the documented `buildSourceId` service update field. It checks
the workspace, exact digest and existing service links before requesting the
configuration change. It does not create a Build Source or trigger a deploy.
The release workflow still requires its signed authorization and explicit
transition opt-in. The protected variable
`MAKERVERSE_RENDER_IMAGE_BUILD_SOURCE_ID` must identify the verified source.
This is tested with synthetic API responses only. Live linking, provider
permissions, registry access and rollback remain unverified. No provider
configuration was changed by this correction.

## Provider compatibility

The inspected service is Git-backed Docker on the free plan with automatic deployments off. It serves the existing acceptance branch. A read-only HTTPS browser check reached the application and both health endpoints returned 200 after an initial 503 during startup. This establishes availability for the old deployment only.

Render supports an exact Git commit through `POST /v1/services/{id}/deploys` with `commitId`. That rebuild does not prove equality with the scanned published image digest. The governing release verifier requires the image digest, so this route cannot satisfy the current policy. The image override requires an image-backed service and the matching image repository.

The [service update API](https://api-docs.render.com/reference/update-service) documents configuration-only PATCH, followed by an explicit deploy. The [OpenAPI schema](https://api-docs.render.com/openapi/render-public-api-1.json) defines the image object with ownerId and imageUrl. The protected transition adapter prepares that request for the existing service ID and checks its original Git source, owner, free plan, disabled automatic deployment, live deployment and commit. It requires a protected opt-in and revalidates the signed release and migration authorization. The workflow first verifies and pulls the published candidate. It verifies the resulting image binding before requesting deployment. The adapter never creates resources or changes the plan.

The actual Git-to-image transition has not been executed. The provider may reject this combination or retain source fields differently. A failed post-PATCH check stops deployment and requires inspection of the changed configuration. Services read/write and Deploys run permissions are needed for the respective API operations. The connector exposes no PATCH or exact-image deploy operation. No permission probe writes were attempted. Registry access, billing implications and rollback eligibility after a backing change remain unverified. The [rollback API](https://api-docs.render.com/reference/rollback-deploy) reuses an eligible prior artifact and does not restore the database. The [free-plan limitations](https://render.com/docs/free) preclude treating free hosting as a production capacity guarantee.

## Runtime and recovery

The live health endpoint only checks a database query. It cannot identify the application connection. Supabase administrative metadata showed restricted makerverse_app role attributes and effective table grants, but that role has LOGIN and effective TEMP. The production-studios validator requires a separate production login, a NOLOGIN group role and no effective TEMP. Changing the existing grants could disrupt the live service. No such changes were made. Database-side TLS observations cannot establish client-to-pooler TLS. The production validator now checks the URL reported by the actual JDBC connection against its configured, verify-full URL before checking the database, role and effective privileges. It emits no connection details.


## Recovery rehearsal

The preceding campaign reported a read-only application-data export from the designated Supabase project, covering 22 application tables and the cursor sequence. It reported an encrypted artifact with ciphertext SHA-256 `ceeccce2ffb129ba51210b4dfad9579728090b6a08feb0aba018ff7ea0f08a02`. The artifact and its custody were not independently verified from the accessible campaign evidence. The hash alone does not establish the export or a recoverable backup. Treat this as reported evidence pending controlled artifact verification. The reported export excludes provider-managed schemas, configuration and infrastructure. The free plan did not provide a managed backup or PITR recovery point.

The preceding campaign reported a local isolated PostgreSQL 17 restore, row comparisons, foreign-key and 19 Flyway checksum checks, and candidate Book and Brick persistence. Its encrypted artifact and restore transcript were not independently available for verification in this review. These reported checks do not establish PASS_TARGET or satisfy the recovery gate. The campaign reported disposable resource cleanup and no production data modification.

FAIL_LOCAL for rollback workflow compatibility. The rebuilt previous source started against the restored database and could authenticate, but its Book and Brick saved-read endpoints returned 404. Candidate-written data remained in the database. The original deployed artifact was unavailable for the rehearsal. The rebuilt image identity is local and is not proof of the original deployed image digest. A compatible rollback artifact and a repeat rehearsal remain necessary.

## Evidence and gate evaluation

The initial main baseline was `067db107ef0fa3e28ccdeb262980bbf9e8049b9b`. PR #37 was merged after the specified historical commit. The six hosted main workflows passed. Authenticated hosted artifacts and focused checks were used to reevaluate the 43-gate, 60-edge graph. Twenty historical source-identity failures were stale bindings and were checked individually through the retained-reference audit. The baseline supplemental evaluation yielded 21 PASS_LOCAL, 10 BLOCKED_EXTERNAL_EVIDENCE, 3 BLOCKED_OWNER_DECISION, 4 NOT_AUTHORIZED, 4 NOT_SATISFIED and 1 NOT_APPLICABLE. No local result is promoted to PASS_TARGET. The evaluator retains the original graph and scoped policy rules.

The GitHub environments endpoint returned no configured environments. Protected production and candidate-publish environments and independently trusted scoped signatures were unavailable. No signature, approval or provider receipt was fabricated. The protected transition remains disabled unless explicitly configured and authorized.

## Browser and acceptance limits

PASS_TARGET for the existing HTTPS application and health endpoints after startup. Browser observations included keyboard focus visibility and a 390px layout without horizontal overflow. These observations apply to the existing deployment only. PASS_LOCAL for the production-studios browser suite and screenshots against a disposable TLS PostgreSQL instance. Local screenshots do not establish build-bound owner visual acceptance or physical assistive-technology testing.

Actual Render connection identity and client TLS, SMTP delivery, alert delivery, target capacity measurements, trusted ingress and build-bound acceptance remain unproven. No throughput threshold was inferred from local measurements. Production remains NO_GO.

PR #38 advanced main to `869a148ee833ee466abbbc09ba7d3f1417ebabdb` during this campaign. It added authenticated current-main evidence renewal. The PR branch includes that update. Final evaluation must bind to the merged main commit.
