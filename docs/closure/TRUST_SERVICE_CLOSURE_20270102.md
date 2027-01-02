# Acceptance service and trust closure

Production remains **NO_GO**. Paper protected runtime remains disabled.
Hosted writes, SSL changes, clock initialization, deployment and release
were not performed.

## Service diagnosis

Render reports the acceptance web service live on the Free plan with
`/api/v1/health/ready` as its health check. The browser observed a Render
loading 503 and later loaded the landing page. The application log records
startup beginning at 04:25:11 UTC and completing at 04:26:06 UTC, reporting
60.695 seconds. Recent readiness responses in the sampled application logs
were 200. The browser also obtained `{"database":"connected","status":"ok"}`
from the database-backed health endpoint.

This supports a cold-start explanation for the overlapping 503. Render
documents that Free services spin down after inactivity and can take about
one minute to start. The exact platform trigger for every 503 was not
independently established. Older December 30 logs show certificate-file and
database-password failures. Those historical failures do not establish the
cause of the current loading response.

No repository startup defect was established. The infrastructure owner can
review the service lifecycle and availability requirements before authorizing
any operational change. No restart, configuration change or deploy occurred.
See [Render Free services](https://render.com/docs/free),
[cold starts](https://render.com/articles/do-render-apps-sleep-or-have-cold-starts)
and [health checks](https://render.com/docs/health-checks).

## Database observation

The acceptance project reported V21, primary status and a FENCED clock.
The provider observer used TLS. A separate read-only aggregate observed
ten idle sessions for the acceptance runtime role, zero PostgreSQL-facing
TLS sessions and ten plaintext sessions. This is evidence about the
PostgreSQL-facing leg at that observation time. It does not establish the
application-to-pooler TLS policy or session affinity.

The database custodian must investigate the pooler-to-PostgreSQL leg and
authorize any acceptance-only enforcement window after protected recovery
is verified. Verify both legs and actual reconnection after any approved
change. A provider setting alone is insufficient evidence for both legs.
The clock authority and database custodian must separately approve lineage
and guarded initialization. The hosted clock was not changed.

## Trust and gates

The evaluator now requires an independently provisioned administrator-managed
pin in addition to the policy and caller-supplied digest. The managed pin was
unavailable on this host. No trusted policy fingerprint was established.
The [trust procedure](MANAGED_TRUST_AND_TARGET_AUTHORIZATION.md) describes
the required independent security-owner action.

Target attestations require separately signed, candidate-bound execution
windows. Resource comparison requires hash-bound observations for all ten
approved values and verifies the authorized target submission. No target
observations were collected or signed in this pass.

Paper historical bytes remain verified locally. Original execution custody
or a formal owner exception is still required, followed by OD-PAPER-05
disposition and a separate activation authorization. No activation occurred.

## Verification and handoff

The readiness suite passed 61 tests, including the Windows ACL rejection
check. Native disposable PostgreSQL clock and
affinity checks, Paper byte audit and sealed historical verification passed.
The 43-gate evaluator returned BLOCKED. The unchanged application regression
was retained as historical evidence and was not rerun.

See the [evidence manifest](../evidence/trust-service-closure-20270102/manifest.json),
[43-gate ledger](../evidence/trust-service-closure-20270102/gate-ledger.json),
[service diagnosis](../evidence/trust-service-closure-20270102/service-diagnosis.json),
[database observation](../evidence/trust-service-closure-20270102/database-observation.json)
and [trust request](../evidence/trust-service-closure-20270102/trust-anchor-request.json).
The execution-scope and authorization templates are unsigned.
