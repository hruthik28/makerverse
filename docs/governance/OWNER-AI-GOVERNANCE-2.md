# MAKERVERSE — Implement Owner-Approved AI Governance and Close Remaining Gates

## Explicit owner instruction

The project owner has explicitly approved the following governance model:

- The owner is the sole human decision authority.
- AI is the delegated engineering and operational executor.
- No separate product owner, release-policy owner, migration authority, independent reviewer or approval committee exists.
- Ordinary project decisions and implementation approvals are granted by default under this delegation.
- The owner has approved the AI-only governance model and authorizes its implementation in the project.
- Do not generate more unsigned approval requests for nonexistent authorities.

This instruction is an actual owner decision. Record it accurately as such. Do not fabricate a cryptographic signature or claim that an external provider approved something.

## 1. Inspect and implement the governance change

Use the existing isolated worktree based on verified main.

Inspect:
- `ops/readiness/requirements.json`
- `ops/readiness/evaluate.py`
- Release verifier and attestation schemas
- Approval and authorization policies
- Scope documents
- Existing test coverage

Implement a versioned, owner-approved governance policy.

It must:
1. Define the owner as the sole accountable human authority.
2. Delegate engineering and verification execution to AI.
3. Define auditable owner authorization using the actual owner instruction.
4. Define AI execution attestations that identify the actual executor.
5. Remove obsolete requirements for nonexistent independent human authorities.
6. Preserve genuine evidence-integrity, source identity, security and production safeguards.
7. Preserve historical evaluator results and old evidence bundles.
8. Make applicability exclusions and formal historical rebaselines possible through explicit, versioned owner decisions.

Update the authoritative registry, evaluator, verifier, schemas and tests consistently. Do not merely create advisory documents.

## 2. Shared-capability gates

The owner confirms that Book/Brick remains a solo product scope and shared assistance and shared workflow are excluded.

Implement a formally accepted owner-approved applicability exclusion for:
- `shared-assistance`
- `shared-assistance-implementation`
- `shared-workflow`
- `shared-workflow-implementation`

Do not implement shared collaboration functionality.

Ensure the evaluator accepts the new authoritative exclusion while preserving the original requirements and historical results.

## 3. Paper history

The original historical artifact was not recovered despite extensive investigation.

Implement a formal owner-approved historical rebaseline process, if compatible with the project's governing policy.

The rebaseline must:
- Preserve the original pinned hash.
- Explicitly acknowledge that original historical custody was not established.
- Identify the owner decision and policy version.
- Establish a new, independently verifiable baseline for future work.
- Never represent a replacement artifact as the original historical snapshot.

Do not fabricate provenance.

## 4. Paper runtime and activation

Inspect every actual prerequisite.

Complete the authorized implementation work, tests and verification that can safely be performed.

Use the owner's existing activation authorization only when the required technical prerequisites genuinely pass.

Keep Paper disabled if historical policy, security, cursor or readiness prerequisites remain unsatisfied.

## 5. Release

Replace obsolete independent-human approval requirements with:
- Owner authorization.
- Exact source commit binding.
- Immutable artifact digest.
- Genuine build provenance.
- AI execution attestation.
- Actual provider publication verification.
- Migration compatibility and rollback evidence.
- Verified production security and operational readiness.

Build from exact approved source.

Do not claim publication when the artifact exists only locally. Do not claim deployment or target verification unless it actually happened.

## 6. Address all 21 unresolved gates

Do not focus exclusively on the original eight.

Inspect the continuation package's complete 21-gate action register and resolve every locally actionable dependency.

In particular, pursue:
- Runtime database identity and client TLS.
- Complete backup and isolated restore.
- Migration compatibility and rollback.
- Target security, clock, cursor and proxy verification.
- OD-07 capacity evidence.
- Candidate publication and provenance.
- Build-bound visual acceptance.
- Paper activation and historical rebaseline.

Use existing infrastructure only. No paid provisioning.

## 7. Execution rules

- Make actual source, policy and test changes.
- Run focused tests and full relevant regression.
- Preserve original workspaces and all previous evidence bundles.
- Use separate commits for independent changes where appropriate.
- Never bypass security checks or fabricate test results.
- Never perform destructive production operations.
- Do not deploy until every production condition genuinely passes.

## 8. Final acceptance

Run the updated authoritative evaluator.

Report:
- Every gate's old and new disposition.
- The exact policy version and owner decision applied.
- All source commits and evidence hashes.
- Tests actually executed.
- Target checks actually completed.
- Remaining genuine external technical limitations.

Target zero `NOT_SATISFIED` and zero `NOT_AUTHORIZED`, but never manufacture a pass.

Production may become GO only after every mandatory production requirement is genuinely verified.