# Final external acceptance execution package

## Decision and scope

Production remains **NO_GO**. OD-07 remains **BLOCKED**, WP12 **NOT ACCEPTED**,
and target capacity execution **DISABLED**. No production deployment, Paper
activation, provisioning or numerical approval is authorized by this package.

The assessed main baseline is `1357cf305d6ea8b501d9b5e5e4feb0f665886646`.
Its application source identity is
`source-set-sha256:7751b7b05c6fc5eb364baa5eb1e8f8a7ff8bbf54d497ec07ceb62085c6b04303`.
The changes here concern evidence preparation and verification. The source-set
identity covers the files defined by the original evaluator. It does not identify
every repository file or establish an immutable deployed image.

The [43-gate register](external-acceptance-register.json) is a dated assessment
of that baseline. Its original and supplemental dispositions are separate.
The [live control center](../ops/external-acceptance/control_center.py) computes
both again. It uses the original evaluator for closure and reports the
supplemental local assessment independently. Manual accessibility is a separate
review obligation and is not inferred from automated tests.

## Offline preflight

From a clean checkout with Python 3.12, Git and the repository history available

```sh
python -B ops/external-acceptance/control_center.py --require-clean --run-local --monitor --report-only
```

Add `--output NEW_REPORT.json` to write a new report. Existing files are never
overwritten. This command runs local Python checks, verifies the selected evidence
and prints the next action for every open gate. It performs no target requests.
The normal command without `--report-only` returns 2 for NO_GO. Invalid evidence
returns 1. Monitor mode can report a specifically expired retained snapshot
without failing CI. It leaves the decision NO_GO and requires fresh evidence.
Use `--snapshot-integrity` to check retained bytes without claiming freshness.
Use `--check-register` to check the acquisition recipes.

The [original evaluator](../ops/readiness/evaluate.py) governs acceptance.
The [supplemental evaluator](../ops/go-campaign/evaluate_current_supplemental.py)
can establish the additional local focused check only after validating its
receipt and retained-byte inventory. It cannot approve a target or a release.
The dated snapshot contains 20 PASS_LOCAL and one NOT_APPLICABLE under the
original evaluator. Its 22 remaining dispositions comprise 10 external evidence,
3 owner decisions, 4 authorizations, 4 unsatisfied and 1 implemented unverified.
The supplemental snapshot supports one additional local pass for
`evidence-and-release`. That supplemental result does not change the original
registry. The live result may differ when receipts expire.

## Evidence recovered and limits

The [main CI run](https://github.com/hruthik28/makerverse/actions/runs/51057891285)
completed successfully for the exact baseline. The
[reviewed receipt](go-current-evidence/run-51057891285/provenance.json) records
the GitHub artifact IDs, archive digests, receipt digest, job outcomes and
sanitized scan results. The archive digests were checked against GitHub metadata.
The imported receipt is bound to the main commit and source identity. The
pull-request-only Dependency Review step was skipped on this push. The dependency
and image scans reported no findings for their scanned inputs. They do not
establish target exposure or custody.

The [earlier supplemental snapshot](go-current-evidence/run-51052350250/manifest.json)
retains the independently reviewed PR-run evidence, focused checks and historical
reference audit. Its hosted Dependency Review succeeded on the PR run.
The main-push receipt cannot substitute for that PR-only review in the
supplemental contract. The existing [disposable CI](../.github/workflows/ci.yml)
exercises PostgreSQL migrations, backup, restoration, browser workflows and
cleanup. These results support local gates only. No target artifact was identified
in the available repository evidence or GitHub artifact inventory. GitHub
artifacts are short-lived, and absence from the available inventory does not
prove an original event never occurred.

The historical Git object search found one matching Paper blob, no reachable
commit associating it with the recorded path, and a registry/manifest mismatch.
The [Paper verification record](GO_PAPER_VERIFICATION.md) and
[retained-reference audit](go-current-evidence/run-51052350250/audit.json)
remain unresolved for original execution custody. A matching hash cannot prove
execution. Preserve the sealed hashes, registry and raw retained material.
An accountable custodian may provide the original bytes with custody evidence.
The owner may record the limitation through the governing process. An exception
does not replace the exact historical hash required by the current evaluator.
No raw historical bundle is published.

## Controlled intake

Use a dedicated private checkout and ignored `.local` directory for redacted
submissions. The governing evaluator resolves artifact references inside the
checkout. Never commit that directory, credentials, raw logs, key material,
connection strings, personal data or private evidence. An independent authority
must supply the signed records and trust policy through controlled custody.
Obtain the policy SHA-256 from a separate trusted channel. A digest supplied
with an untrusted bundle cannot authenticate its author.

The [attestation schema](../ops/readiness/attestation.schema.json),
[trust policy schema](../ops/readiness/trust-policy.schema.json),
[target submission schema](../ops/readiness/target-submission.schema.json) and
[observation schema](../ops/readiness/target-observation.schema.json) define the
accepted records. Each target record binds source, registry, environment,
authorization reference, observation time, expiry and artifact hashes. The
existing evaluator verifies the scoped RSA signature and required dependencies.
It rejects altered, missing, stale and mismatched records. Keep failed attempts
and supersession history in the controlled evidence system.

```sh
python -B ops/external-acceptance/target_intake.py template --gate cursor-target --output NEW_WORKSHEET.json
python -B ops/external-intake/inspect_submission.py PRIVATE_BUNDLE --manifest-sha256 INDEPENDENT_MANIFEST_PIN --expected-environment ENV_ID
python -B ops/external-acceptance/target_intake.py inspect --evidence .local/acceptance/evidence.json --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_POLICY_PIN --gate cursor-target --environment ENV_ID --authorization-reference AUTH_REF
python -B ops/readiness/evaluate.py --evidence .local/acceptance/evidence.json --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_POLICY_PIN --output NEW_EVALUATION_DIRECTORY
```

Uppercase values are actual operator-supplied references or new paths. The
worksheet starts with NOT_EXECUTED and cannot pass the governing schema.
Staging checks structure. Signed intake establishes attributable scope. The
original evaluator still controls gate disposition. The full evaluator returns
2 while blocked and 1 for rejected evidence.

## OD-07 and WP12

Obtain an independently reviewed isolated execution boundary, a named
representative environment, a bounded window, authorized synthetic data and
workload, separate permission for private Paper evaluation, and an independent
telemetry custodian. Record source and image digests, configuration, topology,
CPU quota, memory limit, JVM and database versions, pool sizes, background load,
dataset and catalogue identities, and cleanup authority. Verify each against
the actual environment before any load. Stop on uncertain identity, expired
permission, unexpected security behavior or failed cleanup.

```sh
python -B ops/release-dependencies/target_capacity.py plan
python -B ops/release-resolution/coverage.py cases
python -B ops/release-dependencies/capacity_boundaries.py
python -B ops/external-acceptance/target_intake.py template --gate resource-target --output NEW_CAPACITY_WORKSHEET.json
```

The proposed workload defines 20,000 projects, 32,000 revisions, two owner
distributions and two independent repetitions. Use its exact profile concurrency
and warmup, steady, burst and soak durations. Include private Paper, Book,
2,000-placement Brick, listing, sessions, CSV/PDF and Book exports, mixed traffic
and excess admission. Capture distinct phases and all failed or interrupted
runs. Collect per-request latency and status, throughput, CPU quota and usage,
service RSS, heap/nonheap, container peak and cgroup accounting, database
connections and pool wait, queue depth, saturation, errors and recovery.
Record cancellation, worker release, partial-output cleanup and correctness.
Record sampling interval and overhead. Retain raw hashes and independent
custody. Infrastructure observations must identify the actual service and
container separately.

The target runner rejects `run` unconditionally. The old export collector also
refuses execution because a flag and reference strings cannot establish an
independent boundary. A separately approved execution integration remains
necessary. Do not replace it with an arbitrary endpoint or use local benchmarks
as target results. The existing offline protocol can verify externally collected
packages and the independently pinned policy.

```sh
python -B ops/release-dependencies/capacity.py preflight --config ops/release-dependencies/workloads.json --environment ENVIRONMENT_JSON
python -B ops/release-dependencies/capacity.py report --config ops/release-dependencies/workloads.json --environment ENVIRONMENT_JSON --observations OBSERVATIONS_JSONL --output NEW_CAPACITY_DIRECTORY
python -B ops/release-dependencies/capacity.py verify CAPACITY_DIRECTORY --sha256 INDEPENDENT_MANIFEST_PIN
python -B ops/release-resolution/coverage.py validate --capacity CAPACITY_DIRECTORY --sha256 INDEPENDENT_MANIFEST_PIN --index TRACE_DIRECTORY/index.json
python -B ops/release-dependencies/target_capacity.py verify PRIVATE_PACKAGE --sha256 INDEPENDENT_PACKAGE_PIN --policy TRUST_POLICY --policy-sha256 INDEPENDENT_POLICY_PIN
python -B ops/closure-resource/validate.py RESOURCE_MANIFEST
python -B ops/readiness/evaluate_resource_limits.py --manifest RESOURCE_MANIFEST --limits APPROVED_LIMITS --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_POLICY_PIN --target-attestation TARGET_ID --limit-attestation OWNER_ID
```

Use the [target runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md) and
[resource policy](PRODUCTION_RESOURCE_POLICY.md) for exact observation and
trace contracts. The existing validator checks expected status, coverage,
phase ordering, hashes and telemetry. Its report is explicitly untrusted.
Record the accountable numerical decision only after reviewing representative
measurements and workflow consequences. Candidates remain candidates.

```sh
python -B ops/external-acceptance/decision_worksheet.py --gate od07-owner --output NEW_OD07_WORKSHEET.json
```

Record page, body, configuration, placement, export size, time, concurrency and
RSS accounting decisions through the signed owner process. Evaluate
`resource-policy-comparison` and WP12 separately after all prerequisites pass.

## OR-05, OR-08 and clock

Use an authorized isolated environment and synthetic accounts. The security
owner verifies secret-store roles and key IDs, rotation, revocation, retained
key decryption, nonce uniqueness, clock lineage, epoch fencing, restart and
failure behavior. Capture effective database privileges and TLS verification.
Verify trusted immediate peers, edge replacement of spoofed and duplicate
forwarded headers, denied direct access, HTTPS request correlation, CSRF,
ownership, rate limits, redaction and findings disposition. Keep key values,
cookies, headers and database credentials out of the package. Record expected
and observed results and hashes for every check.

```sh
python -B ops/external-acceptance/target_intake.py template --gate proxy-target --output NEW_PROXY_WORKSHEET.json
python -B ops/external-acceptance/target_intake.py template --gate security-target --output NEW_SECURITY_WORKSHEET.json
```

The optional [health probe](../ops/external-acceptance/health_probe.py) accepts
only independently signed, expiring `read-only-health-probe` authorization
for the deployment-configuration gate. The signed evidence must bind the
environment, exact HTTPS hostname, pinned addresses, permitted health paths,
window, independent review and egress policy references. The operator must
establish the independently enforced egress policy before execution. The probe
uses certificate verification, pinned addresses, bounded timeouts, no redirects,
no credentials and GET on the allowlisted health paths only. It reports status
codes without response bodies. A valid probe cannot establish security acceptance.
The default invocation performs preflight only.

```sh
python -B ops/external-acceptance/health_probe.py --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_POLICY_PIN --authorization-id SIGNED_AUTH_ID --environment ENV_ID
```

Only the authorized operator may append `--execute` after verifying the
independent egress control and actual authorization. No target probe was run
during this campaign. Capture and independently review results under controlled
custody. The scope record is a separate signed authorization, not a gate
acceptance record. No authorization key or token is generated here.

```powershell
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory REDACTED_DIRECTORY -ExpectedEnvironmentId ENV_ID
pwsh -NoProfile -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path REDACTED_CONFIG
python -B ops/closure/validate-security-review.py REDACTED_REVIEW --environment ENV_ID
```

The [security handoff](closure/SECURITY_TARGET_HANDOFF.md) contains the exact
criterion matrix. The offline collector copies only already redacted, validated
files and generates an integrity index. Provider-specific rotation and network
changes require an authorized platform operator and independent evidence.
Submit cursor, proxy, security and clock gates separately through signed intake.

## WP14 deployment, migration and recovery

Obtain an approved isolated environment, immutable candidate digest, migration
and runtime roles, backup custody, approved RPO/RTO, incident owner and rollback
authority. Verify effective configuration and secret references without values.
Check migration order and application compatibility, including irreversible
operations. Restore a verified backup into a distinct empty destination, compare
schema, history, data, ownership and privileges, measure recovery and data loss,
and verify cleanup. Never restore over a live database. Check the compatible
previous image, health, monitoring and alert routing against the approved plan.
Record incident timeline, escalation and rollback decisions with independent
custody. A cutover or deployment needs separate authorization.

```sh
python -B ops/readiness/verify_migrations.py
python -B ops/external-acceptance/target_intake.py template --gate deployment-configuration --output NEW_DEPLOYMENT_WORKSHEET.json
python -B ops/external-acceptance/target_intake.py template --gate migration-target --output NEW_MIGRATION_WORKSHEET.json
python -B ops/external-acceptance/target_intake.py template --gate rollback-target --output NEW_ROLLBACK_WORKSHEET.json
```

```powershell
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath RECOVERY_MANIFEST
pwsh -NoProfile -File ops/verification/Test-WP14Evidence.ps1 -ManifestPath WP14_LOCAL_MANIFEST
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.Tests.ps1
```

The [recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) and
[deployment runbook](GO_DEPLOYMENT_RUNBOOK.md) govern authorized exercises.
The WP14 local manifest validator checks the existing local scope and cannot
approve target recovery. Signed target submissions for recovery, migration,
rollback and configuration require their respective evidence. Operational
health, monitoring and alert verification require actual authorized platform
observations. The [operations worksheet](../ops/external-acceptance/operations-worksheet.template.json)\nrecords incident, alert, recovery and rollback observations. It is unsigned and\nprovides no acceptance. No production workflow is enabled here.

## Paper and accountable decisions

The [Paper owner review](closure/PAPER_OWNER_REVIEW.md) covers subtype and
constraints, canonical bytes, atomicity, isolation, rollback, replay, security,
HTTP and resources. The historical seventh source hash remains unresolved.
Retain the original manifest and the discrepancy. Six later source identities
support evolution without proving the seventh execution. Request original
custody from the custodian. The governing model requires the recorded historical
hash for provenance; a narrative exception alone cannot satisfy it.

```sh
python -B ops/ci/audit_paper_git_objects.py
python -B ops/verification/search-paper-provenance.py
python -B ops/external-acceptance/decision_worksheet.py --gate paper-owner --output NEW_PAPER_WORKSHEET.json
python -B ops/external-acceptance/decision_worksheet.py --gate paper-activation --output NEW_ACTIVATION_WORKSHEET.json
```

OD-PAPER-05 remains NOT SATISFIED. A readiness decision is separate from
activation. Shared assistance and shared workflow implementation also require
bounded owner authorization and subsequent implementation and verification.
Do not activate any of them here. The worksheets contain no decision or signature.

## Manual accessibility and visual review

Use the [manual protocol](closure/MANUAL_ACCESSIBILITY_PROTOCOL.md) for A01–A08
and the WCAG criterion matrix. Record exact build, source commit, browser,
screen reader, OS, zoom, display scale, input, physical device and orientation.
Run keyboard navigation, project save and recovery, dialog focus, errors,
export, zoom and touch scenarios with synthetic accounts. Record actual speech,
observed behavior, defects and redacted evidence hashes. Test a physical tablet
in portrait and landscape. Failures and unexecuted cases remain open.

```sh
python -B ops/external-acceptance/manual_package.py build-identity --directory frontend/dist --output NEW_BUILD_IDENTITY.json
python -B ops/external-acceptance/manual_package.py manual-template --build-sha256 BUILD_DIGEST --output NEW_MANUAL_WORKSHEET.json
python -B ops/external-acceptance/manual_package.py inspect-manual --directory PRIVATE_MANUAL_BUNDLE --manifest-sha256 INDEPENDENT_PIN --environment ENV_ID --authorization AUTH_REF --build-sha256 BUILD_DIGEST
```

The build identity hashes sorted frontend build paths and their SHA-256 values.
It identifies a local build tree, not an OCI image. The manual validator checks
the existing accessibility intake plus physical orientation and exact build
binding. It reports structural completeness only.

The [visual review package](evidence/final-acceptance-visual/review-pending.json)
links five synthetic screenshots, their [capture manifest](evidence/final-acceptance-visual/manifest.json)
and [build inventory](evidence/final-acceptance-visual/build-identity.json).
The local preview served the built frontend on loopback. The capture and
comparison produced identical image hashes for all five states. The Paper
image is a prototype shell. The dashboard intentionally shows unavailable
service behavior. These images do not demonstrate authenticated workflows or
owner approval. Review each exact image, record findings, reviewer and UTC time,
and obtain a separately signed visual owner decision.

```sh
python -B ops/external-acceptance/verify_visual_snapshot.py
python -B ops/external-acceptance/manual_package.py inspect-visual --review docs/evidence/final-acceptance-visual/review-pending.json --directory docs/evidence/final-acceptance-visual --manifest-sha256 93c1a5659e12f10488072887a11c0e20fcfd422fade6b7b3ce9eaf94c003ccdf --build-sha256 sha256:8aaec6229ce0c2810c50758221501b837b8f8c55d7a85732d5f18c75dd3b4bb6 --source-commit 1357cf305d6ea8b501d9b5e5e4feb0f665886646
```

The pending review returns 2. Copy it to controlled storage for review.
The source-commit option verifies the reviewed application source against
the current source identity. Future source changes require new captures.

To reproduce on a clean isolated checkout, build the frontend and use the
preview configuration from `frontend`. The capture directories must be absent.
Preserve existing results before starting. These commands use loopback only.

```powershell
npm ci
npm run build
$env:MAKERVERSE_VISUAL_MODE = 'capture'
npx playwright test --config=playwright.visual-preview.config.ts
$env:MAKERVERSE_VISUAL_MODE = 'compare'
npx playwright test --config=playwright.visual-preview.config.ts
Remove-Item Env:MAKERVERSE_VISUAL_MODE
```

## Hosting and operational ownership

The [provider comparison](GO_HOSTING_OPTIONS.md) remains a planning assessment.
Render Frankfurt is the initial candidate subject to ingress, custody and
recovery verification. DigitalOcean offers an intermediate operational model.
AWS Frankfurt offers more explicit network and IAM control with greater
operational responsibility. Verify regional service availability and actual
quotes before selection. The [Render recovery documentation](https://render.com/docs/postgresql-backups)
describes plan-dependent three- or seven-day paid recovery windows. The
[DigitalOcean pricing documentation](https://docs.digitalocean.com/products/databases/postgresql/details/pricing/)
distinguishes storage and standby costs. [AWS RDS pricing](https://aws.amazon.com/rds/postgresql/pricing/)
varies by configuration and region.

```sh
python -B ops/external-acceptance/hosting_cost.py --instances 2 --extra-monthly-usd 0
python -B ops/external-acceptance/hosting_cost.py --instances 3 --extra-monthly-usd 100
```

These are illustrative sensitivities, not a capacity recommendation or quote.
The [decision worksheet](../ops/external-acceptance/hosting-decision.template.json)
requires provider, region, residency, budget, database version and connection
budget, TLS, secret custody and rotation, backup retention, independent restore,
RPO/RTO, monitoring and alert owners, on-call staffing, incident command,
rollback authority, DNS and certificate ownership, procurement and provisioning
authorization. The [Render planning template](../ops/go-campaign/hosting/render.yaml.example)
is inert. Complete and review platform-specific controls before any separately
authorized provisioning. No resources, DNS or secrets were configured.

## Final release decision

Refresh the exact source-bound hosted receipt using the
[import procedure](GO_CONVERSION_CAMPAIGN.md). Verify GitHub run provenance,
artifact digests, job outcomes and PR-only checks independently. Revalidate
all collected evidence through the signed intake and original evaluator.
Run the offline preflight and inspect every failed, expired or blocked gate.
Obtain the separate release decision only after all mandatory prerequisites
pass. Record the exact source, immutable candidate, scope and expiry in the
controlled approval system. The evaluator can report readiness for authorized
release. It cannot deploy. Production remains NO_GO until that process and
separate operational authorization are complete.
