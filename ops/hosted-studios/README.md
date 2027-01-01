# Controlled Book and Brick acceptance

The runner uses two **existing, verified, controlled** acceptance accounts.
It does not register accounts, send mail, delete projects, enable features or
provision the clock. It creates two projects and retains them. Run only after
the database custodian, clock authority, acceptance owner and deployment owner
have independently satisfied their prerequisites. Paper and cursor listing
remain disabled.

## Preflight

Verify the named Render service and live deployment/commit independently.
Verify protected recovery, both TLS legs, session affinity, clock lineage and
epoch, and the scoped Book/Brick profile and flags. Obtain the acceptance
owner's explicit write window, two designated accounts and retention decision.
Stop if any prerequisite is missing. The runner's checks cannot authenticate
an authority or establish the provider's configuration.

Prepare a non-secret JSON scope record outside Git with these fields:

| Field | Required value |
| --- | --- |
| `schemaVersion` | `1` |
| `origin` | `https://makerverse-acceptance-tls.onrender.com` |
| `serviceId` | `srv-dcnrkh0ae00c73fk19hg` |
| `deploymentId`, `commit` | Independently verified live deployment and full commit |
| `approvalReference` | Reference to the actual scoped authority record |
| `tlsAndClockVerified`, `scopedWritesVerified` | True only after independent verification |
| `startsAt`, `endsAt` | Authorized UTC window, at most four hours |
| `scopes` | `["BOOK", "BRICK"]` |
| `retention` | `retain-test-projects` |
| `accountHashes` | SHA-256 of each designated email after trim and lowercase |

Supply `MAKERVERSE_TEST_OWNER_EMAIL`, `MAKERVERSE_TEST_OWNER_PASSWORD`,
`MAKERVERSE_TEST_OTHER_EMAIL` and `MAKERVERSE_TEST_OTHER_PASSWORD` through
an approved secret-injection mechanism. Do not put credentials in the scope
record, command history, repository or logs. Set
`MAKERVERSE_VERIFIED_DEPLOYMENT_ID` and
`MAKERVERSE_VERIFIED_APPLICATION_COMMIT` to the independently verified
provider values. Set `MAKERVERSE_HOSTED_STUDIOS_EXECUTE=YES` only during the
approved window.

From the repository root, with the existing frontend Playwright dependencies
and Chromium installed:

```text
node --test ops/hosted-studios/guard.test.mjs
node ops/hosted-studios/run.mjs --approved-scope <path-to-approved-scope.json>
```

The runner exercises session login, owner-scoped create and save, concurrent
identical replay, conflicting replay, foreign access denial, missing CSRF,
restoration as a new revision, logout/login, browser reload, history and
current-revision exports. It emits artifact lengths and SHA-256 hashes on
success. It attempts session revocation on failure within the authorized
window. It never deletes projects. Stop on any failure and reconcile retained
projects before another run. The operator must separately verify restart or
redeployment durability and capture provider identity and authorization
evidence. The runner does not initiate a restart or redeployment.
