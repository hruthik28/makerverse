# Production smoke test

**Run only after explicit deployment approval and confirmation of the expected live digest.** Record the approved origin, digest, time, operator and redacted results. Use synthetic accounts and projects for authorized writes.

## Automated check

The protected manual workflow requires the supplied origin to match the approved `MAKERVERSE_PRODUCTION_ORIGIN`. For an authorized local operator run, install the locked frontend dependencies and Chromium, set `MAKERVERSE_SMOKE_URL` to the approved HTTPS origin and run from `frontend`

```sh
npm ci
npx playwright install chromium
npm run test:smoke
```

The test checks the packaged page, liveness, database readiness, protected project access and rejection of a cross-origin write. Only the disposable CI endpoint may use HTTP. This check does not establish authenticated studio acceptance.

## Authorized acceptance

1. Verify DNS, certificate validity, HTTP redirect and security headers. Inspect secure cookies and CSRF behavior.
2. Register a synthetic account, verify email delivery, sign in and sign out. Check invalid credentials, expiry and password reset through the approved mail channel.
3. Create a project with account A. Confirm account B cannot read, modify or export it.
4. For each separately authorized studio, calculate a supported example, save, reopen in a fresh session, edit and save a revision. Verify conflict handling and export contents. Keep Paper and other gated capabilities disabled without their separate approvals.
5. Verify persistence after an approved restart. Check redacted logs, backup freshness, mail delivery and alert routing.
6. Observe errors, latency and database health for at least 15 minutes. Remove synthetic data through approved product flows and record cleanup.

Record blocked checks explicitly. Follow [Rollback](ROLLBACK_PLAN.md) on failure.
