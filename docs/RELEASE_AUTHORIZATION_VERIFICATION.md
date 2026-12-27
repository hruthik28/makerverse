# Protected release authorization verification

The deployment workflow requires the protected production environment. Its environment protection and main-only branch policy are checked before evidence verification. The service ID and both independent policy SHA-256 pins must come from protected environment configuration. Workflow-dispatch inputs cannot set these values.

The protected environment supplies base64-encoded release policy and evidence bundle secrets, and a separate base64-encoded V1 trust policy. The release policy has `schemaVersion: 1` and `keys` using the public key shape in `ops/readiness/trust-policy.schema.json`. The release and migration keys must have distinct RSA moduli and authority identities. The V1 policy uses the existing version 2 contract and its independently obtained pin. Its referenced evidence must already be available in the checkout with matching hashes. No raw private evidence should be committed to make a release pass. If the required sanitized evidence is unavailable, the workflow remains blocked.

The release bundle has `schemaVersion: 1`, `release` and `migration` signed records. Each record contains `schemaVersion`, `id`, `keyId`, `authorityIdentity`, `kind`, `gate`, `signature`, `sourceCommit`, `imageDigest`, `environmentId`, `scope`, `decision`, `verifiedAt`, `expiresAt` and `evidence`. The signature uses the existing V1 canonical JSON and RSA verification convention. The release record uses kind `authorization`, gate `release`, decision `APPROVED` and scope `book-and-brick`. Its evidence contains the source identity, registry SHA-256 and complete gate-status map. The verifier independently evaluates the committed current evidence under the pinned V1 policy and requires an exact map match. Only the explicitly listed Paper and shared gates in `book_brick_scope.py` are excluded from the release dependency check. Their original dispositions remain unchanged. The signed release decision is separate from the original evaluator result.

The migration record uses kind `target`, gate `migration-target`, decision `VERIFIED` and the same scope and identity binding. Its evidence contains the required boolean checks, a SHA-256 and base64 bytes of the migration report. The report binds source, image, environment and checks. Both records must be current for at most 24 hours. The independently evaluated migration and rollback gates must also pass. The authorized signers must verify the underlying recovery and migration evidence before signing. The verifier cannot create evidence or authenticate an unconfigured authority.

The protected deploy hook must identify the same Render service as the signed records. The workflow compares the protected service identifiers and retains the Render API check for an image-backed service with matching repository and automatic deployment disabled. The workflow still requires candidate publication, scan verification and protected environment approval. No policy, keys, approvals or target evidence are created by this change. Missing configuration or unsatisfied gates prevents deployment.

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
