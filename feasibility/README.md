# Disposable studio feasibility prototypes

This Java 21/Maven reactor is isolated under `feasibility/` and has no production application, Spring, database, persistence, authentication, frontend, API, or deployment dependency. It is authorized only for software-only T08/T09/T10 feasibility probes under the owner decision dated 2026-12-06. It does not authorize physical work, participants, Phase 7, OR-08, production integration, or release.

Candidate features are intentionally bounded: Paper uses a fixed spanning-tree net, convex polygon overlap checks and candidate tab dimensions; Book uses a candidate end-padding blank convention (`0`) and candidate signature capacity; Brick uses a synthetic catalogue, axis-aligned grid bounds and candidate same-class touch connectivity. PDFs are deterministic comparison diagrams, not approved production or print-ready exports. See [the run record](../docs/FEASIBILITY_RESULTS.md) for exact coverage, hashes and limitations.

Create every new evidence run in a never-before-used directory from the repository root. The runner executes Maven verification and then the T08, T09, and T10 artifact commands in priority order. It snapshots source and fixtures before execution, writes artifacts to the unique run directory, and refuses to reuse an existing run ID:

```powershell
$runId = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ') + '-feasibility'
powershell -NoProfile -ExecutionPolicy Bypass -File feasibility/scripts/New-EvidenceRun.ps1 -RunId $runId
```

If a run fails or is interrupted, retain and label that directory as incomplete and choose a fresh run ID for a rerun. Never write new outputs into the historical `feasibility/evidence/T08`, `T09`, or `T10` directories. See the [append-only evidence-run policy](evidence-runs/README.md) and [`FEASIBILITY_RESULTS.md`](../docs/FEASIBILITY_RESULTS.md) for the finalized 2026-12-06 run. JUnit checks establish local invariants and deterministic generation only. Each CLI marks independent reference comparison `BLOCKED` until separately authored expected values have been qualified, reviewed, frozen, and hashed.

Fixtures use explicit candidate values for reproducibility. They do not approve product dimensions, materials, tolerances, binding profiles, catalogue content, grid rules, or production limits. Generated evidence under `feasibility/evidence/` is experimental and must never be substituted for independent expected output.

Current test/artifact disposition and limitations: [`docs/FEASIBILITY_RESULTS.md`](../docs/FEASIBILITY_RESULTS.md).
