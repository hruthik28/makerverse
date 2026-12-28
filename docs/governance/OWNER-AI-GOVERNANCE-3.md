# MAKERVERSE — OWNER DECISION RECONCILIATION AND AI-ONLY COMPLETION CAMPAIGN

**Execution mode: AI-only, autonomous, implementation-first.**

**Current worktree:**
`H:\Coding\AI\Codex\makerverse\.local\resume-839508b`

**Original repository:**
`H:\Coding\AI\Codex\makerverse`

Do not discard, overwrite or reset existing work.

The owner has already authorized ordinary project decisions, engineering, implementation, testing, integration, release preparation and operational execution. Do not ask for routine approval, repeat owner questionnaires or create approval requirements for nonexistent human authorities.

The owner's latest explicit decisions supersede all previous conflicting governance and scope documents.

---

## 1. Reconcile the authoritative owner decisions

Create a new, versioned, auditable owner-decision amendment.

The authoritative V1 scope is:

1. Book Studio — INCLUDED.
2. Brick Studio — INCLUDED.
3. Paper Studio — INCLUDED.
4. Shared Assistance — INCLUDED.
5. Shared Workflow — INCLUDED.

Explicitly prohibit:
- Excluding Shared Assistance.
- Excluding Shared Workflow.
- Marking their acceptance gates NOT_APPLICABLE.
- Deferring or disabling Paper Studio based on previous owner decisions.
- Treating missing historical Paper artifacts as a reason to exclude Paper from V1.

Preserve the original Paper hash exactly:

`3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65`

Preserve the historical finding that custody of the original artifact is unestablished. Do not invent recovered artifact bytes, signatures, provenance or historical test results.

The owner has accepted Paper as product scope. This is authorization to implement and verify Paper, not an assertion that all technical acceptance gates already pass.

Use a new versioned policy. Preserve historical governance versions, evaluations and evidence. Do not silently rewrite history.

## 2. Correct governance, evaluator and gate registry

Inspect and reconcile:
- `docs/governance/`
- `ops/readiness/requirements.json`
- `ops/readiness/evaluate.py`
- Release verifier and authorization schemas.
- Evidence provenance verification.
- Blocker inventory.
- Decision-package generation.
- Historical comparison tooling.
- Project status and release documentation.
- CI workflows and acceptance tests.

Ensure every V1 capability has explicit implementation and acceptance requirements.

The evaluator must distinguish:
- PASS_LOCAL
- PASS_TARGET
- PASS_OWNER_APPROVED
- BLOCKED_EXTERNAL_EVIDENCE
- NOT_AUTHORIZED
- NOT_SATISFIED
- NOT_APPLICABLE

Do not use NOT_APPLICABLE to hide incomplete implementation.

Owner decisions must have genuine conversation-decision provenance. Do not fabricate cryptographic signatures or pretend an independent human approved them.

Remove obsolete requirements for routine human approval. Retain genuine provider authorization, security and technical requirements.

Add regression tests proving that the four shared-capability gates cannot be silently excluded and Paper cannot silently return to deferred status without a newer explicit owner decision.

## 3. Implement Paper Studio

Paper is a V1 product capability.

Implement and verify:
- Cube.
- Cuboid, including square prism.
- Triangular prism.
- Square pyramid.
- Parameterized geometry.
- Geometry validation.
- Net generation and connectivity.
- Fixed 8 mm tabs.
- Marking and fold/cut instruction mapping.
- Sheet layout and usable overlap.
- SVG and PDF export.
- Multiple-copy layout.
- Invalid geometry and invalid net export blocking.
- Reliable instruction mapping.

Preserve established limits:
- Dimensions: 1–10,000 mm.
- Decimal precision: 0.1 mm.
- Sheet dimensions: 1–1,200 mm.
- Margins: 0–100 mm.
- Stock: 20–500 g/m².
- Thickness: 0.01–5 mm.
- Copies: 1–100.
- 90-degree rotation only.
- Fixed 8 mm tabs.

Do not introduce unrestricted freeform mesh editing.

Do not claim physical strength, material behavior, structural integrity or real-world suitability as verified properties.

Paper exports must be blocked for invalid geometry, disconnected nets, invalid markings, tab failures, unusable sheet layout and unreliable instructions. Other usability or material concerns may be warnings where appropriate.

Test actual exported files, not just endpoint responses or mocked success states.

## 4. Implement Shared Assistance

Implement the actual in-scope Shared Assistance functionality.

Inspect the existing product architecture and requirements first. Implement:
- Appropriate collaboration and assistance workflows.
- Authentication and authorization.
- Project ownership and isolation.
- Access control and revocation.
- Persistent state where required.
- API and frontend integration.
- Failure and recovery behavior.
- Auditability and security.
- Browser-level end-to-end acceptance.

Do not replace the functionality with a generic chatbot, static mockup or documentation-only implementation.

## 5. Implement Shared Workflow

Implement the actual in-scope Shared Workflow functionality.

Verify:
- Workflow creation and persistence.
- State transitions.
- Authorization and ownership.
- Validation and error handling.
- Recovery from interrupted operations.
- Integration with relevant studios.
- API and frontend behavior.
- Browser-level acceptance.
- Security and isolation.

Do not mark the capability complete based on schemas, design documents or mocked workflows.

## 6. Complete Book and Brick acceptance

Book Studio:
- 8–64 pages.
- Page count in multiples of four.
- Saddle-stitch and pamphlet-stitch bindings.
- Reliable PDF/SVG/ZIP output as specified.
- Correct pagination, imposition and instructions.

Brick Studio:
- Generic grid catalogue.
- Inventory unknown must not be interpreted as zero.
- PDF assembly instructions.
- CSV parts output.
- Correct persistence and export behavior.

Do not introduce commercial compatibility, structural strength, buildability or safety claims without actual substantiation.

## 7. Complete automated regression

The previous test results do not establish that the final modified tree passes.

Run all required checks after implementation and scope reconciliation.

At minimum:
- Backend unit and integration tests.
- PostgreSQL-backed tests.
- Frontend unit tests.
- Frontend production build.
- Full Playwright browser suite.
- Studio-specific acceptance tests.
- Shared Assistance tests.
- Shared Workflow tests.
- Paper geometry and export tests.
- Authentication and authorization tests.
- Persistence and project-isolation tests.
- Governance and readiness tests.
- Release-verifier tests.
- CI authorization tests.
- Dependency and security audits.
- Historical evidence provenance tests.
- Full regression suite.

For every test run, record:
- Exact source commit or tree digest.
- Command.
- Exit code.
- Test count.
- Passed, failed and skipped counts.
- Relevant logs and evidence digest.

Run final tests after the last source modification. Never reuse an earlier passing result as evidence for a later source revision.

Fix failures rather than merely documenting them.

## 8. Complete Render, Supabase and Linear integration

Use the existing resources and currently available credentials.

Do not purchase or provision new paid infrastructure.

Render:
- Verify the actual deployed revision.
- Verify the candidate application and its service configuration.
- Test real authenticated application behavior.
- Verify security headers, including HSTS.
- Verify readiness and operational behavior.
- Verify deployment and rollback capability.

Supabase:
- Verify runtime database identity.
- Verify least-privilege permissions.
- Verify TLS.
- Verify database migrations.
- Verify backup completeness.
- Perform an isolated restore test.
- Verify migration rollback and recovery.
- Verify data isolation and persistence.

Linear:
- Verify the existing integration.
- Test permitted issue and workflow operations.
- Verify failure handling and authentication.
- Do not create fictitious acceptance evidence.

Do not mistake HTTP 200, a public landing page or a readiness response for end-to-end product acceptance.

Never expose, print or commit secrets.

Do not modify secrets unnecessarily. Use existing authorized credentials and documented provider APIs.

## 9. Verify 25 concurrent active users

The owner-approved initial acceptance target is 25 concurrent active users.

Execute a realistic test against the available acceptance environment.

Measure:
- Sustained and burst throughput.
- p50, p95 and p99 latency.
- Error and timeout rates.
- CPU and memory utilization.
- Database connection usage.
- Database saturation.
- Queue and background-work behavior where applicable.
- Recovery following load.
- Data integrity and isolation under concurrency.

Exercise meaningful application operations, including saving, retrieval, generation and exports.

Do not substitute synthetic endpoint-only traffic for realistic user workflows.

Record the test environment, source revision, test profile, raw measurements and acceptance decision.

## 10. Release provenance and authorization

Use the existing authorized signing capability and verified public-key identity where available.

Bind release evidence to:
- Exact source commit.
- Exact build.
- Exact image digest.
- Exact target service.
- Exact deployment configuration.
- Actual verification results.

Ensure artifact provenance and immutability are genuine.

The standing owner authorization covers ordinary project execution. Do not ask for another general owner approval.

Do not invent a candidate-specific cryptographic signature, provider permission, deployment approval or immutable publication.

If an external provider genuinely requires an authorization that is not available, identify that exact dependency. Do not bypass it.

## 11. Integration and commit

Once the implementation and verification are complete:

1. Inspect the complete worktree diff.
2. Verify no unrelated user changes were lost.
3. Run formatting, static analysis and all required tests.
4. Commit verified changes locally.
5. Use focused commits where appropriate.
6. Prepare focused pull requests when appropriate.
7. Respect existing branch protection and required checks.
8. Run hosted CI against the exact resulting commit.
9. Re-run the authoritative evaluator against that exact revision.
10. Preserve all previous work and evidence.

Do not reset or force-push protected branches.
Do not merge failing changes.
Do not deploy an unverified candidate.
Do not perform destructive production changes.

A local commit is expected as part of this campaign; do not leave completed engineering uncommitted merely because production remains NO_GO.

## 12. Execution strategy

Work autonomously.

Parallelize independent implementation and test tasks where safe.

Serialize shared-file mutations, database changes, provider operations, deployment actions and release operations.

Use dependency discovery tools where useful, but verify findings against source code.

Do not create another documentation-only campaign.

Do not finish after producing a plan.

Continue through implementation, regression, correction, integration and local commit.

If the Windows environment encounters process or resource exhaustion:
- Stop spawning additional processes.
- Identify the cause.
- Recover safely.
- Resume from the existing worktree.
- Preserve logs and evidence.
- Avoid duplicate long-running jobs.
- Do not abandon the campaign with an unverified status.

Do not ask the owner to repeat decisions already granted.

## 13. Final acceptance report

Report exact results for all nine assessment areas:

1. Governance foundation.
2. Paper historical record.
3. Paper V1 implementation.
4. Shared Assistance.
5. Shared Workflow.
6. Local regression.
7. Live Render.
8. Final evaluator.
9. Commit.

Also report:
- Exact commit SHA.
- Exact versioned policy version.
- Final V1 scope.
- Final gate counts.
- Every remaining blocker.
- All real target evidence.
- All hosted workflow results.
- Whether V1 engineering is closed.
- Whether production is GO or NO_GO.

A feature is not complete because its documentation exists.

A gate is not passed because an owner approved its scope.

A target requirement is not passed without target evidence.

A release is not GO without genuine technical and provider requirements passing.

The objective is:

`V1_ENGINEERING_CLOSED`

and, only when all real release requirements are met:

`PRODUCTION_GO`

Otherwise retain `PRODUCTION_NO_GO`, complete all safe work, and identify only the genuine remaining external dependencies.