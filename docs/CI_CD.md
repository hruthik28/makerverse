# CI/CD

## Continuous integration

The `CI` workflow runs on pull requests and pushes to `main`. It installs locked frontend dependencies, runs unit tests and the production build, and audits npm dependencies. The backend runs Maven verification and records its dependency tree. The packaged image scan checks operating-system and Java library vulnerabilities. Optional GitHub dependency review runs on pull requests when the dependency graph is enabled and the repository variable `MAKERVERSE_DEPENDENCY_REVIEW_ENABLED` is true.

The packaged job runs a uniquely named disposable PostgreSQL Compose project, verifies migrations and permissions, runs database-backed backend tests, builds the same-origin image, and executes Playwright against the packaged application. It then builds and scans the production image for high and critical vulnerabilities. Findings fail the scan. Review findings and document approved remediation before publishing.

The disposable harness creates random credentials in process memory and removes its own project and volumes. It requires a GitHub-hosted runner or the explicitly selected local Docker Desktop Linux context. Local execution uses `python -B ops/ci/verify-database.py --local-desktop` after installing frontend dependencies and Chromium. It needs ports 8080 and 8025. Do not point it at a remote engine.

## Candidate publication

The manually dispatched `Publish release candidate` workflow reruns CI and publishes a commit-tagged image to GitHub Container Registry from `main` only. The protected `candidate-publish` environment must be configured with reviewers before use. Record the image digest from the job summary. The tag is for discovery and the digest identifies the artifact.

## Deployment

The manually dispatched `Approved production deployment` workflow is disabled unless repository variables `MAKERVERSE_RELEASE_AUTHORIZED=true` and `MAKERVERSE_DEPLOY_PROVIDER=render` are set. The job also requires the protected `production` environment. Configure required reviewers, prevent self-review where available, and restrict deployment branches to `main`. Verify these settings in GitHub before enabling the workflow.

The workflow checks a successful candidate run, the commit tag, image digest and revision label. It requires an evidence reference. The authorized reviewer must inspect the referenced release, backup and migration evidence before approving the job. The reference itself is not a machine-verified attestation.

The proposed Render adapter sends the immutable image reference to a secret deploy hook. Store `RENDER_DEPLOY_HOOK` in the protected production environment only. Configure the service to pull the matching GHCR repository and disable automatic deployments. The workflow does not provision infrastructure, run migrations or grant release approval. Follow the separately authorized migration step in [Deployment](DEPLOYMENT.md) first.

A successful workflow means Render accepted the request. The operator must confirm rollout and run the protected, manually dispatched smoke workflow. Set the production environment variable `MAKERVERSE_PRODUCTION_ORIGIN` to the approved HTTPS origin. The smoke workflow checks public availability and access boundaries. Full authenticated studio acceptance requires the separate procedure.

## Repository controls

- Require CI checks and reviewed changes through branch protection. Configure dependency graph and dependency review availability in repository settings.
- Limit package publishing and deployment permissions. Protect environment secrets and rotate a compromised hook immediately.
- Keep production authorization false or unset outside the approved release window. Confirm provider settings and named rollback ownership before dispatch.
- GitHub Actions, registry storage, image scans and hosted runners may incur costs or quota use. No paid service has been purchased by this preparation.
