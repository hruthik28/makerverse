# MAKERVERSE V1 Feasibility Plan

**Status:** T08–T10 disposable software prototypes were authorized by the owner on 2026-12-06. Their bounded implementations, automated tests, and repeatable candidate artifacts are in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). On 2026-12-10 the owner approved AI-only V1 acceptance: participant observation is replaced by synthetic scenarios, AI-assisted analytical evaluation, automated usability/accessibility tests, and reproducible software verification. Physical evidence remains distinct and no physical experiment is authorized. No F-01–F-03 gate is claimed passed.
**Acceptance boundary:** Earlier F-01–F-03 physical-build and participant-study procedures are retained as historical evidence protocols, not V1 acceptance prerequisites under the 2026-12-10 owner decision. Current V1 criteria are the measurable digital behaviors, automated tests, and claim limitations. Do not claim physical performance; disclose, restrict, or exclude dependent claims. These procedures do not grant physical-test or Phase 7 authorization.
**Purpose:** Resolve software correctness and physical-output claim risks before production implementation. This is a readiness/feasibility plan, not application implementation or scope reduction.

## Working rules

- Preserve every approved Paper, Book and Brick feature and acceptance criterion. A failed gate pauses/reworks the design; it does not silently remove the affected studio or feature.
- Use small isolated prototypes and representative data. Do not build authentication, project persistence, deployment, or the full UI merely to test a domain algorithm.
- Record inputs, tool/library versions, hardware/runtime limits, outputs, failures, measurements, and repeatability. Separate digital software evidence from physical-performance evidence and AI analysis from human evidence.
- Thresholds explicitly called **candidate** are authorized for feasibility evaluation only under [OWNER_DECISIONS.md](OWNER_DECISIONS.md); they are not final production limits. Numeric product tolerances, supported dimensions, catalogue content and binding rules require owner input.
- AI-only synthetic acceptance scenarios and evidence format are defined in `DIFFERENTIATION_HYPOTHESES.md`; market/user hypotheses remain unverified and must not be claimed. Passing a software test alone does not authorize production implementation.
- The 2026-12-06 owner authorization covers only disposable T08–T10 command-line prototypes and software-only runs. The 2026-12-10 AI-only acceptance decision does not authorize physical experiments, production integration, Phase 7, OR-08 disposition, production studio implementation, or release. Physical steps below are blocked until separate authorization; no physical result is inferred. See [the recorded scope decision](OWNER_DECISIONS_REQUIRED.md#separate-scope-decision-t08t10-disposable-feasibility-prototypes) and [AI-only acceptance decision](OWNER_DECISIONS.md#owner-decision--ai-only-v1-acceptance-model--2026-12-10).

## Investigation register

### F-01 — Paper unfolding, geometry, print scale and multi-sheet output

**Question:** Can the four approved families produce complete, stable digital nets with correct tabs/markings, labels, instructions and pagination? Physical usability remains unverified unless separately tested.

**Prototype:** Implement an isolated deterministic generator for Cuboid, Triangular Prism, Square Pyramid and Cube. Test two valid configurations per family, including boundary cases once product bounds are approved. Generate 2D nets, labels, tabs, cut/fold conventions, PDF, individual SVG sheets and the owner-approved ZIP bundle. Physical printing and assembly steps in the historical procedure are not authorized and are not part of the current digital acceptance result.

**Measurements and candidate pass criteria:**

- 100% of expected faces appear exactly once; all required face adjacency/fold relations and panel-to-instruction targets are preserved.
- No invalid self-intersection, panel/tab overlap or out-of-printable-area condition is accepted as valid. Each rejected case produces a stable blocking finding.
- Repeated derivation from the same canonical input yields the same fingerprint and output geometry/labels.
- Printed check dimensions are within **±1% at 100% scale**, matching the prospective Paper technical gate in `DIFFERENTIATION_HYPOTHESES.md`; owner may set a stricter target before testing.
- Digital acceptance: all test nets satisfy the stated geometric invariants and all sheets are present with correct vector dimensions in PDF and SVG packaging. Physical print/build behavior remains unverified and must be disclosed/restricted in claims.

**Pause/fail:** Any family produces missing/duplicated faces, incorrect adjacency, an accepted overlap, missing sheet, scale outside tolerance, or a critical build/mapping failure. Fix and rerun affected cases; do not drop a family.

**Owner inputs:** Parameter bounds/units, geometry and collision tolerance, supported net rules, tab/line conventions, multi-sheet joining behavior, print tolerance approval and verification of the owner-approved ZIP packaging/manifest contract.

### F-02 — Book binding paths and imposition

**Question:** Can both Saddle-stitch and Pamphlet-stitch produce correct and distinct page arrangements, signatures, binding marks, materials, instructions and print files?

**Prototype:** Implement isolated calculations/layouts for both bindings using separately derived specification-based reference cases. Cover every valid page count from 8 through 64 in multiples of four for each approved binding profile; include page-count and signature-capacity boundaries. Generate PDF and SVG/ZIP output. Physical print and binding construction steps in the historical procedure are not authorized and are not part of digital acceptance.

**Measurements and candidate pass criteria:**

- Each printed page appears exactly once in the imposition; every required blank is explicitly identified and positioned; no page is silently added or lost.
- Signature sheet counts, page order, staple/hole positions, materials, and cover/spine dimensions match the declared rules and separately derived specification-based expected values for every supported configuration; these are internal software oracles, not independent human references.
- Staple/hole marks remain within their approved fold/trim bounds; printed check dimensions meet the candidate ±1% scale gate used for Paper, unless owner sets another target.
- Saddle-stitch outputs contain staple operations/materials; pamphlet-stitch outputs contain the supported hole pattern, sewing path and thread/material estimate. One method must not be represented as the other.
- Digital acceptance: output slot/page mapping, marks, material calculations, file structure and repeat output pass all specified cases. Physical print/binding behavior remains unverified and must be disclosed/restricted in claims.

**Digital pause/fail:** Any supported page-count/binding combination produces duplicate/missing pages, wrong binding-specific instructions, invalid digital dimensions/marks, incomplete output, or nondeterministic results. A pass in one binding does not waive the other. Physical construction remains unverified and cannot be claimed.

**Owner inputs:** Finished-size bounds, stock units/profiles, signature capacities, blank-page policy, staple/hole patterns, thread allowance, cover/spine formula and visible assumptions.

### F-03 — Brick catalogue, placements and construction stages

**Question:** Can a deliberately bounded generic catalogue support all three required examples and deterministic editing, validation, inventory and stages?

**Prototype:** Build a minimal candidate bundled catalogue against the approved example structures: house plus two other distinct examples. Exercise every proposed orientation and connection class, including deliberate overlap/collision and disconnected-section cases. Generate requirements, stage groupings, PDF diagrams and CSV.

**Measurements and candidate pass criteria:**

- Every placement in a valid example resolves to an approved part, color and orientation; no example requires an unsupported catalogue feature.
- Grid snapping and all approved rotations are deterministic; collision and disconnected components are detected for the full negative-case set.
- Required part/color quantities equal an independent aggregation for every example, including when construction is blocked. Unknown inventory remains distinct from zero.
- Every placement is referenced by exactly one valid stage, and repeated derivation yields the same stage order, fingerprint and exports.
- A synthetic catalogue fixture maps each part identifier to declared dimensions and connection rules; this does not establish real component provenance, availability, physical fit, audience usefulness, or commercial compatibility.

**Pause/fail:** Any required example needs unsupported parts/rules, stage mapping loses or duplicates placements, quantities disagree, or declared digital catalogue constraints are violated. Real catalogue mapping and physical assembly remain unverified; do not claim commercial compatibility or physical fit.

**Owner inputs:** Grid unit/physical scale, exact catalogue and colors, supported rotations, connection rules, collision semantics, stage-order assumptions and CSV format.

### F-04 — PostgreSQL rate-limit correctness, rotation and capacity

**Question:** Can the proposed PostgreSQL bucket table enforce cross-instance limits atomically without unacceptable hot-row contention or pool exhaustion?

**Prototype/benchmark:** On the selected PostgreSQL major and a representative local/container configuration, run two app-worker simulators against one database. Exercise source, identity, user and global scopes; normal and emergency staged dual-key rotation; cleanup; database outage; and simultaneous requests at the target deployment concurrency and twice that load.

**Measurements and candidate pass criteria:**

- For each configured window, exactly the first `N` attempts are admitted and attempt `N+1` is rejected across two workers; no lost increments or double admission.
- During rotation, every request checks both active key versions; mirrored counts are treated as one count, and no active window gets a fresh quota at primary cutover.
- Cleanup removes only expired buckets in bounded batches and is safe to retry.
- Candidate performance gate: rate-limit overhead p95 is no more than 10% of the measured endpoint p95 budget at planned peak; no JDBC pool exhaustion or unbounded lock wait at 2× planned peak. Owner/hosting must provide the planned peak and endpoint budget before this is a final pass criterion.
- When counter storage is unavailable, protected admission fails with the documented generic `503`; no process-local fallback occurs.

**Pause/fail:** Any quota bypass/lost update/key-rotation reset, unsafe cleanup, failure to fail closed, or contention that saturates the application/database pool. Measure whether a narrower edge gate or another minimal shared mechanism is needed; do not add Redis without evidence and approval.

### F-05 — Export memory, runtime, size, cleanup and delivery

**Question:** Can synchronous complete-artifact generation support maximum intended designs within bounded resources and without partial responses?

**Prototype/benchmark:** Generate maximum candidate Paper, Book and Brick exports, including multi-sheet PDF and owner-approved SVG ZIP, staged Brick PDF, and largest CSV. Include invalid/timeout/failure cases and private temporary-spool cleanup. Benchmark on the selected runtime/container class once known.

**Candidate values for feasibility evaluation only (exact numbers not owner-approved; not production limits):** 50 MiB maximum completed artifact, 30-second generation deadline, two concurrent exports per instance, and peak RSS below 70% of the container memory limit at those bounds. Additional API candidates to evaluate are a 2 MiB JSON request, 1 MiB studio configuration, 2,000 Brick placements, and dashboard page default/cap of 20/100. Test actual approved Paper, Book, and Brick workflows; increase any candidate that restricts approved functionality. Do not implement these as final production limits until feasibility and selected-provider capacity establish suitability.

**Measurements and candidate pass criteria:**

- The entire artifact validates before any success status/header is sent; induced failures return a problem response, never a partial download.
- At configured maximums, every accepted physical sheet/page is present; PDF/SVG physical dimensions meet the owner-approved scale tolerance; ZIP manifest lists every sheet and matching dimensions.
- Peak heap/RSS, spool size, generation p50/p95/max, response bytes, concurrent work and cleanup duration remain within approved instance limits at nominal and peak concurrency.
- Temporary outputs are removed after success, failure, timeout, client cancellation and startup recovery; output is never placed in a public web path.
- If any selected candidate bound fails, reduce an unapproved technical limit only with owner review; otherwise propose the smallest architecture change (for example, isolated background generation) with evidence and trade-offs.

**Pause/fail:** Any partial success response, missing sheet, repeatability/print mismatch, resource-bound violation, or incomplete temp-file cleanup.

### F-06 — Spring Security custom opaque-session integration

**Question:** Can the app use Spring Security authorization/CSRF facilities while authenticating from the JDBC-backed `auth_session` table, without `HttpSession` or `JSESSIONID`?

**Prototype:** A narrow local security spike with a custom `SecurityContextRepository` or equivalent supported integration. Resolve the `__Host-MAKERSESSION` token hash each protected request, enforce account/credential version and idle/absolute deadlines, use stable encrypted CSRF tokens, and share session state across two app instances.

**Candidate pass criteria:**

- Valid sessions work on either app instance; unknown, revoked, expired, disabled-account and stale-credential sessions return unauthenticated.
- No raw session token is stored; no `JSESSIONID` or servlet session is created; fixation attempts cannot preserve an anonymous/pre-auth identity after authentication.
- Logout, password reset and password change revoke the specified sessions atomically; concurrent login/reset races cannot create a valid stale session.
- CSRF token is stable across reloads/tabs until rotation; all unsafe routes reject missing token, mismatched token and wrong Origin; password-change rotation causes old token rejection and refresh recovery.
- Verify idle and absolute expiry independently, and verify owner-approved cross-device concurrent sessions.

**Pause/fail:** Any path authenticates from servlet session state, accepts stale/revoked credentials, races successful password reset, leaks token material or bypasses CSRF/Origin. Do not approve auth implementation until resolved.

### F-07 — Automatic pending-account expiry and cleanup

**Question:** Can seven-day pending-account expiry and verification-token expiry/resend be enforced safely with bounded cleanup while account verification is concurrent?

**Prototype/benchmark:** Model pending accounts, 24-hour single-use verification tokens, rate-limited resend, verification redemption, and a seven-day cleanup worker. Exercise races between verification, resend, expiry, and cleanup across two application instances.

**Pass criteria:** A valid verification and cleanup cannot both win; only one token can activate an account; resend invalidates prior tokens; expired pending accounts and their unused tokens/outbox records are removed automatically; cleanup is bounded, idempotent, and reports counts without addresses or tokens.

### F-08 — Durable reset/verification email outbox

**Question:** Can the database outbox survive process interruption while preserving generic acknowledgements and token confidentiality?

**Prototype:** Enqueue token state and encrypted delivery payload in one transaction, crash between enqueue/dispatch/acknowledgement, retry after restart, simulate SMTP failures and key rotation, and verify expiry cleanup.

**Candidate pass criteria:**

- A committed request is eventually retried within configured retry/expiry policy; a rolled-back transaction does not send a token.
- Duplicate dispatch does not permit repeated token redemption; delivery payload is encrypted at rest, never logged, and removed after send/expiry.
- Registration/reset HTTP responses do not reveal account existence; systemic failures produce generic errors and alerts without account-specific response bodies.
- Mail-capture local workflow sends the same token-link structure as hosted delivery; there is no reset bypass.

**Pause/fail:** Token plaintext in database/logs, a process crash silently loses an already committed message, repeated token redemption, or account-dependent acknowledgement.

## Production-only decisions vs local investigation

| Needed for local feasibility work | Required before hosted production |
|---|---|
| Local Docker Compose PostgreSQL and mail-capture service; generated non-production keys; synthetic accounts/data; bounded prototype resource limits. | Hosting provider and topology; public TLS edge; exact trusted proxy/forwarded-header configuration; production secrets and key custody/rotation; SMTP provider and sender domain. |
| No real credentials or user data; local reset/verification mail captured, never bypassed. | Database TLS/private network and connection budgets; backup/restore cadence, retention and deletion propagation; account deletion policy. |
| Run session/rate-limit/export prototypes on measured local resource limits, record environment. | Monitoring/alert ownership, incident response, recovery objectives, log retention and append-only audit requirements. |
| Generate reproducible geometry/print test artifacts and record measurements. | Approved export bounds/concurrency for selected instance size; trusted edge rate controls if any; owner-approved ASVS 5.0.0 Level 1 plus targeted Level 2 verification evidence. |

Production choices must not be guessed from the local Compose environment. Conversely, the absence of a hosting provider does not prevent isolated feasibility prototypes, provided their capacity findings are not represented as production proof.

## Scope controls

- **Prototype/MVP:** test artifacts and experiments only; not a releasable substitute for the V1 product.
- **V1 target:** the complete accepted three-studio scope and current acceptance criteria.
- **Stretch:** future studio vision and unapproved enhancements only.
- Schedule reductions such as a Paper-only launch, fewer approved Paper families, one Book binding, fewer required examples or reduced Brick editing/validation are not pre-approved. Each would change the product proposition and/or fail current acceptance; obtain owner approval and update product docs before planning such a release.

## Evidence record template

For each investigation, record date, owner, commit/artifact identifier (prototype only), environment/hardware, versions, fixture inputs, exact commands/procedure, raw measurements, failures, pass/fail against approved thresholds, limitations and reviewer. Do not mark an investigation complete from a design review or generated mock output alone.
