# Supplemental evidence binding repair

## Cause and decision

The legacy supplemental record requires a successful “Review pull request dependencies”
step in the CI run. The step is conditional on a pull request. A main push skips
it even when the dependencies job succeeds. A review from a PR is not a review
of the resulting merge commit. The original evaluator remains authoritative.

Approach A would change the existing CI workflow and its selected tooling
identity. Approach B would need an independently authenticated relationship
between a PR head and the merge result, including any merge changes. We use
approach C. A separate GitHub-supported push workflow runs Dependency Review
on the exact main commit against its first parent. It fails if the push's
previous SHA differs from that parent. A multi-commit push with a different
previous SHA needs separate review and fails closed. No PR receipt substitutes
for the main review. Existing CI and sealed evidence remain unchanged.

## Trust and evidence contract

The [binding schema](../ops/go-campaign/hosted-binding.schema.json) describes
the new record. The verifier retrieves both runs and their artifacts from the
canonical GitHub repository using a read-only token supplied through
`GH_TOKEN` or `GITHUB_TOKEN`. It checks current main, exact push SHA, workflow
IDs and paths, pinned workflow bytes, latest attempts, job and review-step
conclusions, the first-parent binding, and artifact IDs, GitHub archive
digests and member hashes. It compares the actual downloaded CI receipt and
security results with the local evidence. Both runs must be within the
existing 86,400-second window, with no future timestamps. Artifacts must be
unexpired and created within their respective run intervals. A changed record
cannot pass by recomputing a local manifest.

The existing CI validator checks the application source-set and selected
tooling identity. A separate binding-tool identity covers the committed
verifier, control center, supplemental evaluator and review workflow. Working
bytes must match the clean current commit. GitHub API authentication and
repository control are the trust boundary. The JSON schema and SHA-256 values
alone do not authenticate a run. The legacy validator remains available for
retained snapshot integrity only. No target or owner evidence is established.

## Operator procedure

After normal merge, obtain successful CI and Main dependency review runs for
the same current main SHA. Download the sanitized `current-source-regression`
artifact using the authorized GitHub interface. Use a clean checkout and
place new evidence under an ignored repository-local directory such as
`.local/renewal`. Set a read-only token in the process environment using the
approved credential mechanism. Never write it to a file or log.

    python -B ops/go-campaign/github_hosted_binding.py --receipt RECEIPT_JSON --ci-attempt CI_ATTEMPT --review-run REVIEW_RUN_ID --review-attempt REVIEW_ATTEMPT --output NEW_VERIFICATION_JSON

Prepare the local records with `prepare_local_evidence.py` and the verified
receipt digest. Refresh the focused inventory and historical audit using the
existing authorized retained-byte procedure. Preserve historical custody
limitations. Assemble the five files listed by `CORE_FILES` and their manifest
in the new directory. Run the original evaluator independently, then run

    python -B ops/go-campaign/evaluate_current_supplemental.py --directory .local/renewal --verify-github --output NEW_OUTPUT_JSON
    python -B ops/external-acceptance/control_center.py --require-clean --monitor --report-only --evidence .local/renewal/evidence.json --supplemental-directory .local/renewal --verify-github

The authenticated path intentionally refuses offline verification. The default
monitor can report an expired retained snapshot without promoting it. Retain
the full 43-gate comparison and actual run URLs in the campaign record. Do
not commit a new source change solely to refresh evidence.

## Verification and remaining decisions

Offline tests exercise valid cross-run binding and rejected source, tooling,
workflow, event, repository, attempt, job, review, timestamp and artifact
substitutions. Hosted results and a fresh evaluator outcome must be recorded
from the actual merged SHA. Local test success cannot establish either.

Production remains **NO_GO**. OD-07 needs authorized target measurements and
numerical approval. OR-05 and OR-08 need independent security and ingress
evidence. WP14 needs deployment and recovery evidence. Paper custody,
readiness and activation, manual accessibility, visual owner review, hosting
ownership and separate release authorization remain open. No target access,
provisioning, activation or deployment is performed by this repair.
