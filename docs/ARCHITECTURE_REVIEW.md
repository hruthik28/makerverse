# MAKERVERSE V1 Consolidated Architecture Review

**Status:** Remediation record; proposed architecture remains subject to owner review. This document does not approve the architecture or authorize implementation.
**Updated:** 2026-12-02

## Review scope and source of truth

This read-only review reconciled product scope, architecture, relational model, REST contracts, security, technology choices, ADR statuses, open questions, competitor evidence, and feasibility gates. Documents examined:

- `PRD.md`, `SPEC.md`, `PRODUCT_DECISIONS.md`, `OPEN_QUESTIONS.md`
- `ARCHITECTURE.md`, `DATA_MODEL.md`, `API_SPECIFICATION.md`, `SECURITY_DESIGN.md`, `TECH_STACK.md`, `ARCHITECTURE_DECISIONS.md`
- `COMPETITOR_ANALYSIS.md`, `PRODUCT_POSITIONING.md`, `DIFFERENTIATION_HYPOTHESES.md`

Use this authority order:

1. **Product scope and user-visible acceptance:** approved PRD, SPEC and PRODUCT_DECISIONS. Only an explicit owner-approved product decision can change them.
2. **Technical choices:** accepted ADRs govern only the decisions they explicitly cover and their stated conditions. Provisional ADRs need their evidence gates; proposed ADRs are recommendations, not decisions.
3. **Design contracts:** ARCHITECTURE, DATA_MODEL, API_SPECIFICATION, SECURITY_DESIGN and TECH_STACK describe the proposed solution, except where an accepted ADR controls. A proposed contract does not supersede an approved requirement.
4. **Unknowns and evidence:** OPEN_QUESTIONS and FEASIBILITY_PLAN track unresolved inputs and experiments. DIFFERENTIATION_HYPOTHESES contains separate user-validation gates; passing them does not itself authorize implementation.
5. **Competitor analysis and positioning** are research inputs, not product requirements or verified superiority claims.

PRD §14, SPEC §11 and PD-046 now explicitly retain their discovery-time meaning. Their statements that the technical direction was not a final architecture are not current contradictions: later ADRs record the current status. This preserves the history without treating proposed ADRs as approved.

## Findings and disposition

| Priority | Finding | Documentation disposition | Remaining condition |
|---|---|---|---|
| Critical | Discovery documents said the architecture/API/schema/auth design was undecided while later documents described it. | Clarified status and authority in PRD, SPEC, PRODUCT_DECISIONS and this review. | Owner reviews proposed and conditional decisions; implementation remains unauthorized. |
| Critical | Registration `201`/`409` behavior disclosed address existence. | API/security implement the owner-approved uniform `202`, pending account, email verification, and session only after verification. ADR-014 records the approved lifecycle. | Owner approval was recorded 2026-12-02; PRD/SPEC acceptance has been aligned. Automatic cleanup and delivery still need feasibility/operational evidence. |
| High | HMAC key rotation could create fresh counters if the version changed without checking old digests. | DATA_MODEL and ADR-013 define staged dual-key read/update, mirrored counters and safe retirement. | Atomic implementation, mixed-version rollout and capacity still require a benchmark. |
| High | Process-local reset dispatch could lose accepted email after a crash. | DATA_MODEL, API and SECURITY_DESIGN propose a transactional PostgreSQL outbox with encrypted token payload and bounded retries; ADR-015 records it. | Owner approves operational model; key, SMTP, retry and alert operations remain open. |
| High | Session design depended on a custom Spring Security boundary without a selected integration. | SECURITY_DESIGN, TECH_STACK and ADR-006 specify a proposed JDBC-backed `SecurityContextRepository` or equivalent, with no `HttpSession`/`JSESSIONID`. | Feasibility spike and focused security verification required before auth implementation. |
| High | Project deletion could retain operation identifiers after content deletion. | DATA_MODEL, API and ADR-004 record the approved 30-day content-free receipt exception; ADR-009 hard-deletes project content. | Owner authorization is checked before replay; cleanup and deletion notice must be implemented. |
| High | Revision reopen could be mistaken for a promise that old derived results remain available. | DATA_MODEL/API now distinguish editable inputs (current revision must reopen) from deterministic derived output (available only while pinned versions remain supported). | Owner chooses compatibility horizon before implementation. |
| High | Export “streaming” language conflicted with whole-file buffering; SVG packaging was open. | ARCHITECTURE/API/ADR-007 require complete generation/validation before success headers and then HTTP transfer. ADR-016 records the approved ZIP naming and manifest contract. | Synchronous export feasibility remains open; ZIP packaging is approved. |
| Medium | Draft persistence and request rejection boundaries were unclear. | SPEC/API define malformed/schema-invalid/out-of-contract input as rejected; representable, well-formed construction-blocked drafts remain saveable. | Exact per-studio schema limits remain open. |
| Medium | Fingerprint rules and API pagination/export limits were underspecified. | DATA_MODEL specifies canonicalization inputs; API records owner-approved feasibility-only pagination/request/export candidates and no product-approved export options. | Publish golden vectors before implementation; test candidates against actual workflows before setting production limits. |
| Medium | OPEN_QUESTIONS said no competitor research existed despite a competitor analysis. | OPEN_QUESTIONS and PRODUCT_DECISIONS now link the dated competitor analysis and distinguish it from validated differentiation. | User-validation gates remain unmet. |

No finding is marked technically validated without evidence. No studio scope or acceptance criterion was removed.

## Decision status

### Accepted or conditionally accepted

- ADR-001 modular monolith; ADR-002 independent deterministic studio algorithms; ADR-003 backend-authoritative derivation.
- ADR-004 immutable revisions, optimistic concurrency, reload/copy conflict recovery, no automatic merge, 365-day/100-revision bounded retention, daily cleanup, and current revision preserved. Create/copy receipts remain content-free for 30 days after project deletion with authorized replay.
- ADR-005 relational PostgreSQL, Spring JDBC, constrained/versioned JSONB and Flyway with separate migration identity; no Supabase or RLS.
- ADR-006 same-origin REST, application-managed opaque sessions and Argon2id; approved password/session parameters apply, while provider cost and Spring Security integration remain benchmark-gated.
- ADR-008 Three.js/React Three Fiber for Paper/Brick presentation; Book remains 2D.
- ADR-009 confirmed hard deletion of project content and revisions.
- ADR-007 synchronous on-demand exports is **provisional** pending geometry, PDF/SVG, print, memory and response-time evidence.

### Proposed; owner review or feasibility required

- ADR-010 packaged Vite/Spring Boot same-origin deployment.
- ADR-011 explicit Flyway deployment identity and separate runtime database identity.
- ADR-012 pinned schema/derivation/catalogue/profile/template versions.
- ADR-013 PostgreSQL-backed rate limits with dual-key rotation.

- ADR-015 durable encrypted authentication-email outbox.


Argon2id provider/cost remains benchmark-gated. The owner-approved password bounds, session deadlines, token expiries, verification flow, receipt retention and SVG package contract are recorded in OWNER_DECISIONS.md.

## Owner decision outcome and remaining conditions

The eight owner decisions are recorded in [OWNER_DECISIONS.md](OWNER_DECISIONS.md): registration verification/lifecycle (ADR-014), content-free receipt retention, SVG ZIP packaging (ADR-016), password policy and Argon2id floor, session/token parameters, revision age/count/compatibility, API limit candidates for feasibility only, and ASVS verification scope. ADR-014 and ADR-016 are accepted; ADR-004/006 are updated with approved conditions. API numeric candidates are not production limits. Remaining proposals include ADR-015 durable email outbox and ADR-013 PostgreSQL rate-limit design pending feasibility. Operational choices still open include hosting/proxy, secret/key custody, SMTP provider/operations, account deletion, backup retention, monitoring, and recovery.

No approval changes the three-studio V1 scope. Candidate feasibility limits must be increased if they restrict approved workflows. Project content remains hard-deleted; only the minimum owner-authorized receipt metadata survives for the approved 30-day post-deletion window.
## Scope and schedule

- **Feasibility MVP:** throwaway or retained prototypes that answer technical questions; not a product release or a reduction of V1 acceptance.
- **V1 target:** all approved Paper, Book and Brick functionality, examples, and acceptance criteria remain required.
- **Stretch:** unapproved future studios/capabilities only; no V1 acceptance item is silently moved here.

The original 28-day / 65–85-hour estimate is not a credible claim for the full approved V1; PD-043 explicitly says it is insufficient. The current effort estimate remains provisional pending prototypes and user validation.

Schedule-driven reduction options are **not approved**. A staged Paper-only launch would defer Book and Brick and invalidate the approved three-studio V1; reducing Paper families, dropping either Book binding, shrinking required example counts, or weakening Brick editing/validation would fail corresponding acceptance criteria. The recommended path is to extend/replan after evidence. Any scope reduction requires explicit owner approval and updates to PRD, SPEC, PRODUCT_DECISIONS and the acceptance matrix.

## Remaining risks and required evidence

- Paper geometry, tabs, net/layout reliability, actual print scale, and multi-sheet output.
- Both Book binding paths, page/signature boundaries, cover/spine assumptions and physical instructions.
- Brick catalogue usefulness for a real audience, placement/connection/collision behavior and deterministic stage mapping.
- PostgreSQL limiter atomicity, key rotation, contention, cleanup and target-host capacity.
- Synchronous export memory, execution time, response size, cleanup and concurrency.
- Spring Security custom session integration and reset/email delivery behavior.
- Domain numeric bounds, request schemas, candidate payload/pagination/export limits (numeric values unapproved), fingerprint golden vectors, and exact cleanup scheduling/monitoring. The 365-day/100-revision policy is approved; retained-version resource compatibility is defined.
- Hosting, TLS/trusted proxy, keys/secrets, SMTP, backup and account-deletion retention, monitoring/recovery, and execution/evidence for the approved ASVS verification scope.
- User-validation gates in `DIFFERENTIATION_HYPOTHESES.md`; no competitor evidence alone establishes differentiation.

See [FEASIBILITY_PLAN.md](FEASIBILITY_PLAN.md) for proposed experiments and measurable screening criteria. Exact thresholds marked as proposed require owner/security/product approval before they become acceptance criteria.

## Readiness assessment

- **Architecture review:** the eight decisions in OWNER_DECISIONS are recorded; other ADR and operations proposals remain separately status-labeled.
- **Local feasibility planning:** approved candidate limits may now be evaluated against actual V1 workflows; this is research/prototype work, not application implementation.
- **Full V1 implementation commitment:** not ready until required user-validation and technical-feasibility gates pass. The recorded decisions do not authorize implementation.
- **Production/security readiness:** not ready; hosting, proxy, keys, SMTP, backups, monitoring/recovery and verification evidence remain unresolved. ASVS scope is selected, but it has not been performed.

## Working method and skill/agent report

For this remediation, `$using-superpowers`, `$documentation-and-adrs`, `$supabase-postgres-best-practices`, `$supabase-skill` (inspection only), `$api-engineer` and `$api-documentation` were read and applied to the documentation workflow. Official OWASP password-storage and Spring Security persistence references were consulted for the proposed security boundaries. No Supabase, RLS, Stripe, billing, external identity provider or infrastructure was introduced.

The architect agent role was attempted but failed because its configured model is unsupported in this Codex account. A default-role independent review was used as a fallback; it did not edit files. The `$security-auditor` catalog entry did not have a readable skill file in the available skill roots, and no dedicated Spring Security/OWASP skill file was available. Those skills are not claimed as invoked. No external service plugin was used.
