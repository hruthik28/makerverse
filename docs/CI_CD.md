# CI/CD

## Verification

CI runs on pull requests and pushes to main. The reusable workflow also verifies a manually requested candidate. Jobs use read-only repository access and do not receive deployment secrets. Checkout does not retain credentials. Shared dependency caches are disabled.

- Frontend runs locked installation, unit tests, TypeScript and production build, and npm audit.
- Backend runs Maven verification and records the dependency tree.
- Dependencies resolves all Maven scopes, checks the npm lock inventory and queries OSV for both ecosystems. A matching advisory fails the job. npm audit also checks the npm dependency tree. GitHub Dependency Review checks PR changes using the enabled dependency graph. It fails for high or critical findings across runtime, development and unknown scopes. The independent scan covers the resolved inventory on every run.
- Packaged runs disposable PostgreSQL migrations, privilege checks, clock-aware integration suites, backup and isolated recovery, then browser smoke against the packaged application. It builds and scans a local image and validates a locally generated CycloneDX SBOM. The scanner receives an image archive without Docker socket access. Advisory database downloads require network access.
- Workflow policy tests check action pins, permissions and release gates. The scanner uses the documented clean Trivy 0.69.3 image digest following the upstream supply-chain incident. Update the digest only after reviewing upstream advisories.

The local disposable harness requires Docker Desktop Linux, ports 8080 and 8025, frontend dependencies and Chromium. Run `python -B ops/ci/verify-database.py --local-desktop`. CI uses a GitHub-hosted Docker socket. The harness creates random test credentials in memory and removes its own Compose resources. It is not a production deployment test.

## Publication and deployment

Candidate publication is manual, restricted to main and requires the repository variable `MAKERVERSE_CANDIDATE_PUBLISH_AUTHORIZED=true` and the protected `candidate-publish` environment. Keep the variable unset until the owner approves publication. Configure reviewers and restrict branches before enabling it. Record the commit, image digest and successful run.

Deployment is manual, restricted to main, and requires `MAKERVERSE_RELEASE_AUTHORIZED=true`, `MAKERVERSE_DEPLOY_PROVIDER=render` and the protected `production` environment. These controls are disabled or absent in the inspected repository. Configure required reviewers, prevent self-review where available and restrict branches before authorization. Refer to [Deployment](DEPLOYMENT.md) for migration and evidence review. A hook acceptance does not establish rollout success.

The protected smoke workflow requires an explicitly supplied origin equal to the approved `MAKERVERSE_PRODUCTION_ORIGIN` environment variable. It checks public availability and access boundaries. Follow [Production smoke](PRODUCTION_SMOKE_TEST.md) for authorized account and workflow checks.

## Controls and limits

No normal push or pull request dispatches publication, deployment or production smoke. Do not use pull_request_target with untrusted code. Actions are pinned to full commits. The deployment job checks candidate commit, digest and revision label before requesting the provider rollout. Evidence references still require human review. Protect environment secrets, review workflow changes, require CI on main and disable provider automatic deployments.

GitHub-hosted runners, registry storage, provider services, SMTP and monitoring can incur charges. Publication and deployment remain subject to explicit owner authorization.
