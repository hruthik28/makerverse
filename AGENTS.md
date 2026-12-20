# MAKERVERSE Development Instructions

These instructions apply to all future work in this repository. Read the relevant approved product, architecture, task, test, and release documents before changing anything. Detailed domain requirements belong in those documents, not here.

## Source of truth and scope

- Treat approved project documents and explicit owner decisions as authoritative. Follow `docs/IMPLEMENTATION_PLAN.md`, `docs/TASK_BREAKDOWN.md`, `docs/TEST_STRATEGY.md`, and `docs/RELEASE_CRITERIA.md`; maintain task status and evidence in `docs/PROJECT_STATUS.md`.
- Follow the approved architecture and technology decisions. Do not introduce unapproved libraries, services, infrastructure, or future-roadmap features.
- Do not silently change requirements, scope, or acceptance criteria. Present scope reductions with user-facing consequences for explicit owner approval.
- Escalate contradictions or unresolved architectural choices. Do not make unilateral decisions.
- Keep planning, feasibility experiments, prototypes, readiness work, and production implementation clearly distinguished. Apply each gate to the scope it governs. The owner-approved AI-only V1 acceptance model removes participant observation as a V1 prerequisite; do not reintroduce it. Do not start the separate Phase 7 or studio production work before its applicable gates and explicit authorization.
- Governance hierarchy: Phase 4 is the parallel full-stack implementation phase; Milestone 7 is Backend, Database and Authentication; Step 7.1 is Backend and Database Implementation. These are distinct from the separately named Phase 7 eligibility/release gate. Do not apply Phase 7 release authorization as a prerequisite to Step 7.1 unless an explicit governing clause says so. The owner-approved AI-only V1 acceptance decision removes participant observation as a V1 prerequisite; it does not waive security, privacy, accessibility, integrity, or operational requirements.
- Step 7.1 implementation is limited to its approved backend/database/authentication scope and governing contracts. Complete required pre-implementation design checks for security-sensitive integrations (including the custom Spring Security context integration) within the relevant task sequence; later studio algorithms and Phase 7/release work remain separately gated.

## Implementation practices

- Prefer readable, maintainable, modular code; avoid overengineering hypothetical needs.
- Keep Paper, Book, and Brick algorithms isolated. Make applicable calculations deterministic and independently testable.
- Validate inputs at boundaries and handle errors explicitly. Do not use placeholders for approved requirements.
- Do not commit secrets, credentials, or environment-specific configuration. Never put secrets in source control.
- Update relevant documentation and `docs/PROJECT_STATUS.md` with task status and evidence when work changes.

## Verification and completion

- Add unit tests for geometry, calculations, and business rules; integration tests for APIs and persistence; and Playwright coverage for important user workflows.
- Run relevant tests and required live browser verification before declaring a UI, API, or release task complete. Do not weaken or delete tests merely to make a suite pass.
- Never claim functionality is implemented or verified without evidence. Report changed files, tests executed and results, browser verification where applicable, and remaining limitations.

