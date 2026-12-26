# Verification reproduction

## Scope

Use a clean isolated checkout of the current remote main. The recorded
[matrix](FINAL_GATE_MATRIX.json) is a snapshot at its `evaluatedAt` time.
Evidence expires under the existing 86,400-second policy. A later source
commit or expired run requires a fresh authenticated package. The reporting
tool cannot authorize a gate.

## Baseline and hosted evidence

    git fetch origin main
    git rev-parse origin/main
    git status --porcelain --untracked-files=all
    git rev-parse HEAD

Use a new isolated checkout if HEAD differs or the tree is dirty. Verify
the exact main SHA and the hosted CI and main dependency review runs.
The [binding procedure](SUPPLEMENTAL_EVIDENCE_BINDING_REPAIR.md) describes
the authenticated artifact collection. Supply a read-only GitHub token
through the approved process environment. Never print or store the token.
For the recorded baseline, the CI run is 51919252400 and the review run is
51919252484, both attempt 1. Use the actual IDs for a newer main.

Download the sanitized receipt through the authorized GitHub interface.
Then collect the binding in a new file.

    python -B ops/go-campaign/github_hosted_binding.py --receipt RECEIPT_JSON --ci-attempt CI_ATTEMPT --review-run REVIEW_RUN_ID --review-attempt REVIEW_ATTEMPT --output NEW_BINDING_JSON

Prepare local evidence using the independently checked receipt digest.
The following paths are placeholders. Use ignored repository-local
directories so that the checkout stays clean.

    python -B ops/go-campaign/prepare_local_evidence.py --receipt RECEIPT_JSON --sha256 VERIFIED_SHA256 --run-url https://github.com/hruthik28/makerverse/actions/runs/CI_RUN_ID --output NEW_EVIDENCE_DIRECTORY

Audit the retained historical bytes with the authorized custodian's
local input. This does not establish original execution custody.

    python -B ops/residual-verification/audit_historical_references.py --retained-root RETAINED_ROOT --output NEW_AUDIT_JSON
    python -B ops/residual-verification/run_rehydrated_focused.py --retained-root RETAINED_ROOT --audit NEW_AUDIT_JSON --output NEW_FOCUSED_JSON

Copy the verified audit, focused inventory and binding into the new evidence
directory as `audit.json`, `focused.json` and `verification.json`.
Create a new `manifest.json` with scope `current-local-verification`,
schemaVersion 1 and the SHA-256 of each of the five files named in
`CORE_FILES` in the supplemental evaluator. Preserve historical records.
The audit and focused report must identify the same commit as the receipt.

    python -B ops/readiness/evaluate.py --evidence EVIDENCE_DIRECTORY/evidence.json --output NEW_ORIGINAL_OUTPUT_DIRECTORY
    python -B ops/go-campaign/evaluate_current_supplemental.py --directory EVIDENCE_DIRECTORY --verify-github --output NEW_SUPPLEMENTAL_JSON
    python -B ops/external-acceptance/control_center.py --require-clean --run-local --monitor --report-only --evidence EVIDENCE_DIRECTORY/evidence.json --supplemental-directory EVIDENCE_DIRECTORY --verify-github --output NEW_CONTROL_JSON

The original evaluator returns 2 when blocked and 1 for failed evidence.
The control center returns 0 in report-only mode for a valid NO_GO report.
Inspect the dispositions, not just the process exit code. The supplemental
evaluator cannot promote target or owner gates.

## Local browser and build checks

Use a free loopback port and a local synthetic prototype server. The campaign
used an isolated Playwright configuration on port 52743 because the default
port was occupied. Its API proxy pointed to an unused loopback port. The
standard commands below use the project's default port 5173. Do not reuse
an unknown running server or point the proxy at a target environment.

From `frontend`, with the API target set to an unused loopback port:

    npm ci
    npm run test:unit
    npm run build
    npx playwright install chromium firefox webkit
    npx playwright test --config=playwright.accessibility.config.ts

Set `MAKERVERSE_VISUAL_MODE` to `capture`, run the following command,
then set it to `compare` and run it again. Use fresh output directories.

    npx playwright test --config=playwright.visual-prototype.config.ts

The campaign's local build-tree digest was
`sha256:8aaec6229ce0c2810c50758221501b837b8f8c55d7a85732d5f18c75dd3b4bb6`.
It was computed with Node 26.13.1 and npm 12.2.3. The source-matched synthetic
capture comparison used Chromium 159.0.8154.6. Its manifest SHA-256 was
`41ec58fc536fcf1f728e777d0cd6e0e6cd49db3e12ec0c77911348d265b27f22`.
Capture files remain local. The preview is a prototype and does not establish
owner review of the built artifact.

    python -B ops/external-acceptance/manual_package.py build-identity --directory frontend/dist --output NEW_BUILD_IDENTITY_JSON
    python -B ops/external-acceptance/manual_package.py manual-template --build-sha256 BUILD_DIGEST --output NEW_MANUAL_TEMPLATE_JSON

## Report generation

Run the focused reporting tests and produce a new matrix from the verified
control output, the baseline control output and the authenticated binding.

    python -B -m unittest discover -s ops/final-closure -p 'test_*.py'
    python -B ops/final-closure/build_final_readiness.py --before BEFORE_CONTROL_JSON --control NEW_CONTROL_JSON --binding BINDING_JSON --evidence-package docs/evidence/final-readiness-2336a9c --output NEW_MATRIX_JSON

The report generator checks inventory, source binding and report age.
Its input must come from the authenticated control run. It does not
authenticate GitHub independently or change evaluator results.
The included snapshot is tied to the recorded source commit. For a new
evaluation, retain a new source-bound package and use the corresponding path.
Snapshot hash validation establishes byte integrity only. Use the supplemental
evaluator with GitHub verification to authenticate hosted evidence and check
freshness at the time of evaluation.
