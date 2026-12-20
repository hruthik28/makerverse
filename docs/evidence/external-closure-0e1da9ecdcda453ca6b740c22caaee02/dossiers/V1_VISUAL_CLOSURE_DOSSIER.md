# WP11 visual closure dossier

**BLOCKED_OWNER_DECISION.** The owner decision OD-14 approved the MVR-VIS-02 v1.0 design intent for manifest SHA-256 `4247e5f386955f16a9acc73b6207d6a0424bf7ed11a9fe17c92819d9c4bf4d3e`. It explicitly leaves implemented-state review outstanding. No implemented-state approval is recorded in the baseline decision request. The responsible decision-maker is the owner through the controlled decision process.

## Review inputs

Use the [baseline manifest](../evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/manifest.json) with SHA-256 `ae9ca87a8b8495400c93f8ff8206b9684a5bf873979dc1969161ef7ab9e1312a` and [visual report](../evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/visual/report.json). The application source identity is `source-set-sha256:35220da7c1c602d551ee002efdae65b5c80d7ee198d17a58b2610b0bebb0dd6e`.

The report indexes 60 current responsive matrix captures and 19 selected authenticated state captures. Each row identifies its image hash and viewport, and metadata includes capture time and browser version. The matrix covers 390×844, 900×900 and 1440×960. Use the report's state names and test references when recording findings. The [current pending review index](visual-review-current.json) also distinguishes historical evidence and test-source references. Historical screenshots do not attest this build.

Review the applicable implemented states against MVR-VIS-02. Inspect navigation and labels, responsive layout and control overlap, keyboard focus and visible feedback, error and recovery states, and Book/Brick save, reopen and scoped exports. Paper prototype and private-domain verification do not establish an ordinary Paper runtime or editor. Keep gated routes disabled. Automated accessibility and screenshot integrity checks provide scoped evidence and do not establish full accessibility certification or subjective acceptance.

## Verification

```powershell
python -B ops/external-closure/verify_baseline.py --references <external-package>/baseline-references.json
python -B docs/closure/visual-verify.py
```

The baseline package verifier returned PASS_LOCAL with 103 artifacts and seven stages during baseline verification. The review-index verifier checks pending evidence references. Preserve original evidence and record any requested recapture in a new package. Check each applicable item and resolve missing or rejected states before seeking acceptance.

## Proposed controlled decision record

This is a blank request template. Populate it only through the authorized owner process. No approval is recorded here.

~~~json
{
  "gate": "visual-owner",
  "requirement": "WP11 / MVR-VIS-02",
  "sourceIdentity": "source-set-sha256:35220da7c1c602d551ee002efdae65b5c80d7ee198d17a58b2610b0bebb0dd6e",
  "manifestSha256": "ae9ca87a8b8495400c93f8ff8206b9684a5bf873979dc1969161ef7ab9e1312a",
  "authorityIdentity": null,
  "authorityReference": null,
  "reviewedAt": null,
  "disposition": null,
  "items": [],
  "rationale": null,
  "conditions": []
}
~~~

For each item record its report or index ID, image path and SHA-256, viewport, workflow, capture time, applicable criterion, finding and accepted/rejected/missing disposition. Mark historical and prototype-only evidence explicitly. The owner records the final decision and any exceptions in the controlled authority system. Submit a signed, scoped owner attestation under the [acceptance model](../V1_ACCEPTANCE_MODEL.md), binding the source, registry and exact evidence hashes. The prior [decision request](../evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/decision-requests.json) remains unapproved.

The external campaign repeated the live disposable browser suite. The comparison in `visual-repeat.json` identifies the original 1440-pixel Brick entry as a transient account-loading capture. The repeat in `visual-repeat/brick-entry-1440.png` shows the settled sign-in state. Other differences include authenticated test data and focus state. No owner disposition follows from byte equality.
