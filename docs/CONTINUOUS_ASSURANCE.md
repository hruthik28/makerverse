# Continuous assurance

Run `pwsh -NoProfile -File ops/readiness/Invoke-V1Acceptance.ps1` on a workstation with the approved local Docker context, PowerShell 7, Python, Node dependencies, Playwright and the pinned Linux benchmark image. The existing stack requires the local test ports to be available. The command creates a unique evidence package and returns 2 when all local checks pass while release is blocked.

Every package records the source identity, run timestamps, environment, commands, exit codes, log references and cleanup. Verify it with `python -B ops/readiness/verify_evidence.py --manifest <package>/manifest.json`. A package is bound to the current source set. Older packages remain historical evidence when source changes. Preserve them and run a new campaign.

The runner executes the existing browser and PostgreSQL regression, resource benchmark, screenshot validation, operations checks, focused validators, release preflight and scoped cleanup verification. No scheduled production action or external publication is configured. An operator can schedule the same command in an isolated local runner with exclusive access to the test ports.

For diagnosis inspect the failed stage log and its run record. A failed campaign remains available for investigation and cannot pass package verification. Local evidence and AI review provide internal assurance. Target evidence and owner approvals require the controlled process in [the acceptance model](V1_ACCEPTANCE_MODEL.md).

## Evidence continuity

The campaign records expected nonzero preflight results explicitly. A checkpoint under `.local` identifies interrupted work and unverified cleanup. Only a completed, current regression may be reused. The new package includes a source-bound blocker inventory, Paper provenance audit, runtime version record and authenticated visual captures. Historical packages remain unchanged. Use a new package after source changes.
