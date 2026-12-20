# V1 acceptance automation

Run the complete local campaign from the repository root.

```powershell
pwsh -NoProfile -File ops/readiness/Invoke-V1Acceptance.ps1
```

The command uses the approved disposable Docker stack, local Playwright, PostgreSQL, Flyway and the isolated Linux resource harness. It creates a new directory under `docs/evidence/operational-readiness-<run-id>` and temporary runner output under `.local`. It never deploys, activates Paper, changes owner records or performs Git operations. Exit 2 means the local campaign succeeded and release remains blocked. Exit 1 means a check or integrity validation failed. The command does not grant release authority.

```powershell
python -B ops/readiness/verify_evidence.py --manifest <package>/manifest.json
python -B ops/readiness/evaluate.py --output .local/<new-evaluation>
python -B ops/readiness/operations.py
python -B ops/readiness/operations.py --run-record <run.json> --log <regression.log>
python -B ops/readiness/collect_visual.py --run-record <run.json> --log <regression.log> --output <new-directory>
pwsh -NoProfile -File ops/closure-resource/Invoke-LocalResourceEvidence.ps1 -OutputDirectory .local/<new-run> -Repetitions 2
pwsh -NoProfile -File ops/closure/Collect-RedactedSecurityEvidence.ps1 -InputDirectory <redacted-input> -OutputDirectory <new-directory> -ExpectedEnvironmentId <approved-id>
pwsh -NoProfile -File ops/readiness/Invoke-SecurityVerification.ps1
pwsh -NoProfile -File ops/readiness/Test-DisposableCleanup.ps1 -Project <owned-project-id>
```

Use the evaluator for release preflight with `--evidence`, `--local-run` and a new output directory. The default evaluates the pinned baseline. For a new full regression, `prepare_local_evidence.py` creates a new local evidence file from its run record and log. The campaign does this automatically. A resumed regression must match the current source identity and include successful live operational probes.

The selected local regression has a 24-hour automation freshness window. The campaign saves the registry snapshot and generates unapproved decision requests. Each request identifies the gate, dependencies, available evidence and closure requirement. Controlled approvals use the schemas in `ops/readiness`.

The [acceptance model](V1_ACCEPTANCE_MODEL.md) defines trust and statuses. The [traceability](V1_ACCEPTANCE_REQUIREMENTS_TRACEABILITY.md) explains the registry. See [operational readiness](OPERATIONAL_READINESS_AUTOMATION.md) and [continuous assurance](CONTINUOUS_ASSURANCE.md) for coverage and limits.

## Campaign evidence and interruption

The version 3 campaign record adds an automation fingerprint, runtime versions, the environment record hash, exact preflight commands and expected exit codes. It includes a source-bound blocker inventory and historical Paper audit. The `.local` checkpoint records the active stage and cleanup uncertainty during interruption. Preserve failed packages for diagnosis. Resume only a completed, successful, current regression with verified operational probes and cleanup using `-ResumeRegression <regression-directory>`. Other stages run again in a new package. An interrupted regression must be rerun.

Individual checks include `python -B ops/readiness/blocker_inventory.py`, `python -B ops/readiness/verify_migrations.py`, `pwsh -NoProfile -File ops/readiness/Invoke-RecoveryVerification.ps1`, and `pwsh -NoProfile -File ops/readiness/Invoke-SecurityVerification.ps1`. Supply paired run record and log to the migration verifier for live local evidence. Use the visual collector and resource runner above for their respective scopes.

The current pending review record is `docs/closure/visual-review-post-qa.json`. The historical and previous review indexes remain unchanged. Workflow source changes are recorded with their previous hashes. Current captures and runtime metadata are collected into each campaign package. Owner decisions remain pending. See [external closure](V1_EXTERNAL_CLOSURE_PACKAGE.md).
