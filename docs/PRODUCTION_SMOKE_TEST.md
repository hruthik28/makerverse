# Production smoke test

**Run only after the owner approves the deployment and the provider reports the approved digest live.** Record the environment, digest, time, operator and redacted results. Use dedicated synthetic accounts and projects for any state-changing checks.

## Automated availability check

Set `MAKERVERSE_SMOKE_URL` to the approved HTTPS origin and run from `frontend` after installing the locked dependencies and Playwright Chromium. The protected `Approved production smoke` workflow can run the same checks using the configured production origin.

```sh
npm ci
npx playwright install chromium
npm run test:smoke
```

The test checks the packaged page, liveness, database readiness, protected project access and rejection of a cross-origin write. It runs without credentials. The local CI exception permits only the isolated `http://127.0.0.1:8080` target. The automated check does not establish authenticated studio acceptance.

## Authorized workflow verification

1. Verify DNS resolves to the approved ingress, HTTPS has a valid certificate and HTTP redirects to HTTPS. Inspect security headers, cookie attributes and the absence of wildcard CORS.
2. Register a synthetic account, confirm the verification email arrives, verify the account, sign in and sign out. Check that invalid credentials and expired sessions fail safely. Verify password reset through the approved mail channel.
3. Create a project with account A. Confirm account B cannot read, change or export it. Test CSRF rejection using the approved security procedure.
4. For each authorized studio, calculate a supported example, save it, reopen it in a fresh session, edit and save a revision. Verify conflict handling and download the supported exports. Check file type, content and completeness. Paper activation and other gated workflows require separate authorization.
5. Confirm persistence across an application restart only in an approved window. Confirm logs contain trace IDs and no credentials, tokens or project content. Check backup freshness, outbox delivery and alert routing.
6. Observe error rates, latency and database health for at least 15 minutes. Remove synthetic test data through approved product flows and record cleanup. Escalate failures using the [rollback plan](ROLLBACK_PLAN.md).

Record blocked checks explicitly. A disabled or unapproved studio cannot receive a passing production acceptance result.
