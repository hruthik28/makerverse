# MAKERVERSE Owner Decisions Required

**Prepared:** 2026-12-02  
**Status:** OD-R1–OD-R4 were **Approved with edits** on 2026-12-03. OD-R5 was approved and completed on 2026-12-02.  
**Historical scope:** Foundation closure decisions. Its original scope did not authorize application, schema, migration, infrastructure, or studio implementation. OD-17 in [`OWNER_DECISIONS.md`](OWNER_DECISIONS.md) later authorizes staged Phase 7 V1 implementation WP0–WP6 in local/disposable nonproduction environments only.

## Current owner status — 2026-12-13 (OD-17 through OD-22)

OR-09 is **APPROVED** for staged local/nonproduction WP0–WP6 under OD-17. OD-18 additionally authorizes isolated WP09 Book and then WP10 Brick without a Paper runtime dependency. OD-19 through OD-21 define conservative Book inputs and deferred capabilities; OD-22 explicitly approves the authenticated, non-persistent Book calculation boundary and browser workflow. WP09 is **ACCEPTED** for this scope based on the full 195/195 backend and 12/12 Playwright regression, V15/15 migration verification and cleanup; WP10 Brick has started under OD-18. OR-05 and OR-08 remain OPEN; OD-PAPER-05 remains NOT SATISFIED; production clock remains FENCED; production deployment/release remain unauthorized. COPY, cursor-backed listing, templates, account deletion, physical experiments, and Paper runtime/public endpoints remain excluded or gated. The dated status sections below are historical unless explicitly updated here or in `OWNER_DECISIONS.md`.

The [owner decision implementation plan](OWNER_DECISION_IMPLEMENTATION_PLAN.md) records the implementation sequence, verification requirements, and remaining technical choices.

## WP9 acceptance record — authenticated Book calculation workflow — 2026-12-13

OD-19's six conservative dispositions remain approved; OD-20 and OD-21 now define required direct Book trim/sheet dimensions and their exact decimal token contract. The private parser and domain tests implement the approved 1–1,200 mm inclusive range, two fractional-digit maximum, seven-character ASCII token limit, field-addressed rejection, and exact value preservation. Named formats, stock profiles, named binding profiles, PDF/SVG export, and rounded display remain deferred.

The owner supplied that authorization as OD-22. The implementation exposes only an authenticated, CSRF/Origin-protected, non-persistent calculation route and Book client workflow, disabled by default and explicitly enabled in the sanctioned disposable environment. `BookCalculationPostgresHttpIntegrationTest` passed 3/3, `BookCalculationFeatureFlagTest` 1/1, and Playwright verified registration/verification, both bindings, validation, fit, all 450 supported tuples and accessibility. The full run passed backend 195/195 and Playwright 12/12; PostgreSQL 17.12 validated all 15 migrations with V15 current after repeat validation; all 8/8 disposable resources were removed. WP09 is accepted for the OD-19–OD-22 non-persistent V1 scope. It does not include Book persistence, saved revisions, exports deferred under OD-19, production deployment or Paper runtime.

## Current WP2 status: BLOCKED BY OWNER DECISION — Paper material allowance estimate — 2026-12-13

The approved Paper decisions define geometry, profiles, sheets, copies, and OD-PAPER-08 fit behavior, but none defines a formula or input for the SPEC's suggested additional sheets for cutting/assembly allowance. The formula, required inputs, units, rounding, and displayed estimate semantics (including label) are all missing. T08 reports geometric net/print layout evidence only; it does not establish an accepted product allowance policy. Before presenting a material allowance estimate, the owner must define those semantics or explicitly exclude the allowance from V1. Do not infer a percentage, extra-sheet count, or default. This item is **BLOCKED BY OWNER DECISION** and does not block independent WP1 work or other unrelated authorized Phase 7 tasks. No owner decision is recorded or implied by this note.

## Historical owner status — 2026-12-10 (superseded by OD-17)

OR-01–OR-05 are resolved under the explicit owner delegation, with exact choices in [DELEGATED_DECISION_RECORD_2026-12-04.md](DELEGATED_DECISION_RECORD_2026-12-04.md). OR-06 remains Conditional and under applicability investigation; OR-07 remains Pending evidence. The 2026-12-10 OR-08 bounded-review initiation authorization remains recorded, but its external appointment/transfer method is superseded by the later AI-only constraint; the AI-assisted internal review has begun and is incomplete. OR-09 remains Not authorized. This updates factual execution progress only, not OR decision states. Historical status prose below is retained and superseded by this current status and [OWNER_DECISIONS.md](OWNER_DECISIONS.md).

**AI-only delivery reconciliation — 2026-12-10:** The owner AI-only direction prohibits external appointments, outreach, reviewer transfers, participant recruitment, and external reference author/checker roles. The separate, later-in-this-record owner decision approves an AI-only V1 acceptance model and replaces participant observation as a V1 acceptance prerequisite; this does not constitute independent human review or actual-user evidence. Earlier OR-08 and OA mobilization records remain historical context; internal AI-assisted review may proceed but is not independent human review. OR-01–OR-09 status values are unchanged. Physical tests remain unauthorized; physical-dependent claims must be disclosed, restricted, or excluded. Owner visual dispositions and OR-09 authorization remain separate and outstanding where applicable.

## Historical owner external-mobilization dispositions — 2026-12-10 (external method superseded by the later [AI-only direction](OWNER_DECISIONS.md#owner-delivery-model-amendment--ai-only-2026-12-10))

The owner explicitly directed:

- **OA-01 / OR-08 — Authorized, conditional start:** bounded independent security review and controlled sharing of read-only package MVR-EXT-SEC-001 v1.4 are authorized only after the reviewer is qualified and appointed, independence/conflicts are checked, and the exact package hash is acknowledged. Execution remains NOT STARTED; this does not approve reviewed contracts or authorize production/release.
- **OA-02 — Proceed with independent references:** appoint distinct Paper, Book, and Brick authors/checkers and a separate Brick catalogue provenance steward. Reference authoring may run in parallel. Checker dispatch follows acceptance, immutable freeze, and hash verification of its author's reference. Formal acceptance remains Paper → Book → Brick.
- **OA-03 — Proceed with legal/privacy review:** appoint a qualified independent reviewer. Participant recruitment, personal-data collection, and sessions remain prohibited until review and required owner approval are complete.
- **OA-04 — Physical preparation only:** prepare resources and safety preflight; each experiment still requires accepted references, named qualified roles, completed preflight, and a separate recorded go/no-go.
- **OA-05 / OR-06 — Investigate applicability:** identify the legacy-data custodian and obtain verifiable evidence; do not infer applicability or non-applicability.
- **OA-06 / P7-G13 — Option B selected:** clearly labeled, non-product design references for not-yet-implemented screens/states may be dispositioned before Phase 7 entry. MVR-VIS-02 v1.0 is prepared; its detached manifest SHA-256 is `4247e5f386955f16a9acc73b6207d6a0424bf7ed11a9fe17c92819d9c4bf4d3e`. Owner disposition is outstanding. Actual implemented-state visual review remains mandatory before release. MVR-VIS-01 v1.0 remains limited to its exact seven approved captures. This choice alone does not close G13.

At that 2026-12-10 checkpoint no decision changed OR-09. OD-17 later approved the staged local/nonproduction WP0–WP6 scope; production deployment/release and gated capabilities remain unauthorized. The current authority is [OWNER_DECISIONS.md](OWNER_DECISIONS.md).

## How to use this document

**Historical delegated status (2026-12-04):** OR-01–OR-05 were resolved under explicit owner delegation; OR-06 was Conditional; OR-07 Pending evidence; OR-08 Pending independent detailed-contract review; OR-09 Not authorized. The current OR-08 initiation authorization and external-mobilization dispositions are recorded above and in [OWNER_DECISIONS.md](OWNER_DECISIONS.md). **Phase 7 / Milestone 7 remains NOT READY and unauthorized.**

[Owner review package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md) · [Studio feasibility](STUDIO_FEASIBILITY_READINESS.md) · [Independent re-audit checklist](OD_R3_OD_R4_FINAL_REAUDIT_CHECKLIST.md).

The approved product scope remains the complete Paper, Book, and Brick V1, in that priority order. The original 28-calendar-day / approximately 65–85-hour capacity estimate remains a planning constraint and is not evidence that all three studios fit. Existing accepted owner decisions remain authoritative. The proposals below address only the unresolved foundation blockers listed in [OPEN_QUESTIONS.md](OPEN_QUESTIONS.md) and [IMPLEMENTATION_READINESS.md](IMPLEMENTATION_READINESS.md).

The owner response table records the decision status. The approved conditions below govern the supporting proposals, including candidate schemas, error codes, migration details, and fingerprint examples.

## Decision summary and dependencies

| ID | Owner decision | Approved direction | T02–T05 impact |
|---|---|---|---|
| OD-R1 | Local mail capture | Approve Mailpit for local-only capture with isolated Compose networking | Blocks T02 mail smoke; later auth mail-flow tests depend on it |
| OD-R2 | Runtime versions | Pin PostgreSQL 17 by exact supported minor and digest. Adopt Spring Boot 4.2.0 only after compatibility verification passes | Blocks reproducible T02 stack pin and compatibility signoff |
| OD-R3 | Studio API registrations and versions | Approve a closed `PAPER`/`BOOK`/`BRICK` registry with per-studio versioned contracts and explicit unsupported-version outcomes | Blocks T03 typed registration and T05 future studio API models |
| OD-R4 | Editable input persistence and fingerprints | Relational snapshots, immutable revisions, owner-scoped compare-and-append, and server-generated SHA-256 fingerprints | T04 persistence and T03/T05 save integration require finalized contracts. Golden vectors require separate approval |
| OD-R5 | Git source of truth and verification | **Approved:** initialize local Git in the existing project root; preserve files; no remote and no initial commit | Local repository exists; clean-checkout acceptance remains incomplete without an owner-controlled commit |

Finalize OD-R3 field contracts before OD-R4 storage and fingerprint contracts. Mailpit and runtime verification can proceed independently after implementation authorization. Literal clean-checkout verification still requires a separate owner-controlled initial commit. Digital feasibility, AI-only analytical acceptance, visual-reference approval, and separate production implementation approval remain gates; participant observation is not a V1 prerequisite under the 2026-12-10 owner decision.

## Owner approvals — 2026-12-03

The owner approved all four directions with the conditions below. The listed technical details remain prerequisites. Implementation requires separate authorization and task closure requires verification evidence.

### OD-R1 — Local-only Mailpit

- **Approved with edits.** Use Mailpit only for local development capture. Keep SMTP on the Docker Compose network with no published host SMTP port. Bind the UI to loopback and disable relay and forwarding. Keep real user and production email data out of Mailpit.
- **Alternatives.** An in-process fake covers message construction but misses Compose networking and SMTP acceptance. A hosted sandbox adds credentials and external traffic. Mailpit adds one local container and a maintained image pin.
- **Consequences.** Add the pinned service and test wiring to `compose.yaml`, a test-only SMTP probe, and setup instructions in `README.md`. The existing sender, authentication, and hosted delivery scopes are outside this approval.
- **Before adoption and closure.** Pin the exact Mailpit image version and digest and settle the smoke runner. Verify that SMTP has no host exposure. Submit one uniquely identified synthetic message to an `example.invalid` address, confirm exactly one matching capture with the expected recipient and subject, and remove only the test data. Fail on unexpected exposure, timeout, or missing capture. [Implementation and smoke criteria](OWNER_DECISION_IMPLEMENTATION_PLAN.md#od-r1-mailpit-setup-and-smoke-test).

### OD-R2 — PostgreSQL pin and conditional Spring Boot adoption

- **Approved with edits.** Use PostgreSQL 17 after selecting and pinning an exact supported minor version, image digest, and platform. Spring Boot `4.2.0` is the upgrade candidate. Adopt it only after the full compatibility gate passes.
- **Alternatives.** A floating database tag takes updates automatically but cannot reproduce an earlier environment. A pinned image needs deliberate updates. A maintained Boot `4.0.x` patch would reduce upgrade surface but is a separate version choice if compatibility blocks `4.2.0`. A PostgreSQL major upgrade would add a separate migration and recovery exercise.
- **Consequences.** Once pins are resolved, change the database image reference in `compose.yaml` and test the candidate parent in `backend/pom.xml` in a disposable copy. Record the exact image and JVM/Maven versions, review the 4.0 → 4.1 → 4.2 dependency and configuration changes, and retain Java 21. No Flyway SQL change is expected for the version decision.
- **Verification gate.** Require a clean Maven build and the complete backend suite, fresh database initialization, existing-volume compatibility and migration behavior, Flyway history, runtime database privileges, API behavior and error contracts, frontend build, and live Playwright integration. If any check fails, retain the existing Spring Boot version and document the failure. Keep all tests intact. [Compatibility sequence](OWNER_DECISION_IMPLEMENTATION_PLAN.md#od-r2-spring-bootpostgresql-compatibility-verification).

### OD-R3 — Closed, typed studio registry

- **Approved with edits.** Use a closed, typed, versioned registry containing exactly `PAPER`, `BOOK`, and `BRICK`. Never silently substitute an unsupported schema version or upgrade a stored draft. Preserve access to historical revisions when their original derivation version is unavailable. Report unavailable functionality explicitly and leave the recorded derivation version intact. Studio workflows require finalized and reviewed contracts.
- **Alternatives.** An open registry or generic payload makes future additions easier but postpones validation and weakens frontend and persistence typing. Independent endpoints with unrelated conventions give studios autonomy at the cost of duplicated routing and error behavior. The proposed shared boundary keeps version and error handling common while assigning domain rules to each studio.
- **Consequences.** Finalize `API_SPECIFICATION.md`, then add the shared registry and studio-specific contract types, extend the Problem Details mapping and tests, and add frontend types and compatibility mapping for approved routes. Supply the field contracts to OD-R4. No studio algorithm is part of this work.
- **Before implementation.** Finalize route and wire identifiers, discriminator placement, per-studio request and response schemas, field units and constraints, capabilities and supported versions, and draft creation and persistence rules. Freeze unsupported submitted-version and stored-version behavior, including historical access and unavailable derivation. Define the exact error statuses, codes, fields, safe extensions, and disclosure rules. Resolve `schemaVersion` versus `studioSchemaVersion` and review the resulting contracts.
- **Verification.** Require all three typed registrations and representative per-studio fixtures, API tests for the approved version and error matrix including authorization boundaries and trace correlation, typed client tests, and live Playwright checks for routes made available. [Contract implementation details](OWNER_DECISION_IMPLEMENTATION_PLAN.md#od-r3-typed-studio-registry-and-api-contracts).

### OD-R4 — Relational snapshots and canonical fingerprints

- **Approved with edits.** Use relational editable configuration snapshots, immutable project revisions, owner-scoped persistence and access checks, transactional revision creation and project-pointer updates, and server-generated canonical SHA-256 fingerprints.
- **Alternatives.** A mutable single row simplifies updates but loses immutable revision and conflict semantics. A single opaque JSONB snapshot eases shape changes but weakens relational integrity and queryability. Typed tables require reviewed additive migrations and explicit schema evolution. Bounded, versioned JSONB remains available for approved structured fields.
- **Consequences.** Reconcile `DATA_MODEL.md` and the save contract, add an additive Flyway migration after V1, implement JDBC mappings and the transactional repository, and store the 32-byte digest. Keep the digest opaque to frontend callers and leave derived outputs outside persisted editable inputs. Preserve the existing owner-approved retention and conflict recovery policy.
- **Before persistence or fingerprint implementation.** Finalize field-to-storage mappings for all three studios, schema and migration compatibility, canonical bytes, the exact fingerprint envelope and serialization rules, per-studio golden vectors, decimal and unit normalization, Unicode handling, ordered and unordered collection semantics, profile snapshots and template provenance, and rules for rollback, optimistic concurrency, stale writes, and idempotent replay. Resolve V1 row handling, stable keys, null/absent semantics, and the wire fingerprint format as part of those contracts. Canonicalizer implementation requires approved golden vectors and specified tests.
- **Required invariants and evidence.** Identical logical inputs must produce identical canonical bytes and hashes. Failed saves leave no orphaned revision or snapshot. Concurrent saves have deterministic conflict behavior, and stale expected versions produce zero partial writes. Historical editable inputs and resolved provenance remain recoverable. Derived geometry and recomputable outputs stay separate from authoritative editable inputs. Verify these with clean and V1-upgrade Flyway runs, real PostgreSQL isolation, round-trip, concurrency, rollback and replay tests, and byte-for-byte fixtures for all studios.

## Paper SAVE contract — OD-PAPER-07 approved; implementation prerequisites (2026-12-11)

The complete input contract below is owner-approved by [OD-PAPER-07](OWNER_DECISIONS.md#od-paper-07--complete-paper-save-v1-input-contract--2026-12-11). It preserves `PAPER/1`, derivation `PAPER-GEOMETRY-NET-1`, exact empty draft `{"studio":"PAPER"}`, the four approved parameter tuples, and parameter-only editing. The numeric limits and resource identities/values below are approved. V6 creates the profile tables but seeds no Paper profiles; immutable Paper template definitions are not present yet. No template baseline dimensions are approved.

### Approved limits and immutable resource definitions

| Area | Approved V1 decision | Implementation state |
|---|---|---|
| Geometry | `1.0–10,000.0 mm`, precision `0.1 mm`, max 16 ASCII characters per decimal token. Strict triangle inequalities for complete `(a,b,c)`. | Approved; implement exact decimal validation. |
| Sheet and margins | Custom sheet width/height `1.0–1,200.0 mm`; margins `0–100 mm`. Zero printable area gives a blocking finding. | Approved; persist valid drafts and retain blocking finding. |
| Stock and copies | Custom GSM `20–500 g/m²`; optional thickness `0.01–5.00 mm`; copies integer `1–100`. | Approved. |
| Decimal representation | Decimal strings, exact base-10 parsing and existing `MAKERVERSE-CONFIG-CANON-1` normalization; no exponent, rounding or coercion. | Approved; protected fixtures remain unchanged. |
| MATERIAL profiles | `PAPER_OFFICE_80` v1: 80 g/m², thickness unknown; `PAPER_CARD_160` v1: 160 g/m², 0.20 mm; `PAPER_CARD_250` v1: 250 g/m², 0.30 mm. | Definitions approved; database rows not seeded. Office thickness must remain unknown. |
| SHEET profiles | `ISO_A4` v1: 210×297 mm; `ISO_A3` v1: 297×420 mm; each supports portrait and landscape. | Definitions approved; database rows not seeded. |
| Custom stock and compatibility | Require category `PAPER|CARD` and GSM; name/thickness optional. Every approved MATERIAL profile × every approved SHEET profile is allowed for all four families. Actual fit comes from generated layout; non-fit is a blocking finding while SAVE remains allowed. | Approved; no profile is implicitly selected. |
| Templates | `PAPER_CUBE_STARTER`, `PAPER_CUBOID_BOX`, `PAPER_TRIANGULAR_PRISM`, `PAPER_SQUARE_PYRAMID`, all v1; pin each to `PAPER_CARD_160` v1 and `ISO_A3` v1. Dimension-field overrides only. | Identities/pins/override scope approved. Baseline dimensions are not approved and must be defined before instantiation/offer. Template is not mandatory for ordinary SAVE. |
| Editable panel transforms | `layoutAdjustments` rejected in V1; faces/panels are generated. | Approved; no transform input is persisted. |

### Contract behavior retained

`modelFamily` is optional; `dimensions` requires a family; representable partial drafts remain savable and missing construction inputs yield findings. Unknown keys, malformed values, and geometrically impossible input reject. Stock can be omitted or explicitly null for unset; custom sheet dimensions require an explicit `mm` unit. A valid design that does not fit the selected sheet remains savable with a blocking layout finding; export stays blocked. Zero printable area is a blocking finding and does not discard the draft. No values or resources are implicitly defaulted. A profile/template reference is accepted only when its exact immutable version is defined and pinned. Never accept client-supplied resolved snapshots. Resolved profile values and effective template provenance are stored in the revision and included in canonical bytes/fingerprint. Editable decimal spellings normalize under the existing canonicalizer; unit conversion is not performed. Preserve absent versus allowed null, ordered arrays, and protected fingerprint fixtures.

The SAVE request remains `PUT /projects/{projectId}/configuration` with `requestId`, `expectedVersion`, `studioSchemaVersion:1`, `derivationVersion:"PAPER-GEOMETRY-NET-1"`, complete replacement `configuration`, and immutable `Mutation-Not-After` header. Exact replay, template APPLY, expected-version and partial-save semantics remain as already specified in API_SPECIFICATION.md. No geometry or derived output is accepted as editable configuration.

### Remaining prerequisites

There are no remaining owner decisions for the input contract. Create and seed the approved immutable profile definitions before enabling those profile references. Define baseline dimensions, instantiate, and publish each approved template before offering/applying it; those baseline dimensions must not be inferred from the former candidate examples. Ordinary SAVE without a template does not depend on template baselines. This record does not alter OD-PAPER-05, OR-05, OR-09, Phase 7 authorization, or runtime activation.

## OD-R1 — Local mail capture

### Existing approved direction

Mailpit is the approved local capture direction. Hosted SMTP provider and application dispatch decisions remain open. Local capture and its smoke test use synthetic data only.

### Evidence

Mailpit is an SMTP capture server with a web UI and API. Its default ports are SMTP `1025` and UI/API `8025`; its Docker guidance permits other Compose services to connect over the Compose network without publishing SMTP to the host. Its default SMTP listener does not require TLS or authentication, so it must remain isolated to the local Compose network. See [Mailpit Docker documentation](https://mailpit.axllent.org/docs/install/docker/) and [SMTP configuration](https://mailpit.axllent.org/docs/configuration/).

### Proposed decision

Approve Mailpit as the local-only capture service, subject to these settings:

- Add a `mailpit` service to the existing Compose project, using an owner-approved exact stable image tag and verified image digest (never floating `latest`).
- Keep SMTP reachable only by service name on the private Compose network: host `mailpit`, port `1025`. Do **not** publish `1025` to the host.
- Publish the UI/API only on loopback, for example `127.0.0.1:8025:8025`; do not expose it to the LAN or public network.
- Configure future local sender code through environment-based SMTP host/port settings. Do not configure SMTP forwarding/relay, production credentials, or a real provider. No sender configuration is needed until a sender exists.
- Keep Mailpit local-only and use a disposable synthetic recipient such as `capture@example.invalid`. The capture UI/API is for developers and tests; it is not an application feature.
- Use a test-only SMTP probe, preferably JDK networking in a test fixture (or an owner-approved temporary smoke container), to send a synthetic message to `mailpit:1025`; verify it appears through Mailpit's API/UI with expected subject and recipient; then clear the captured message. The test must fail if SMTP is unreachable or the expected message is absent and must never use real addresses.
- Do not add a production email library or application route solely to make this smoke pass. Decide that dependency when the approved email dispatch/outbox work is authorized.

### Recommendation and consequence

The [runtime verification record](RUNTIME_PREREQUISITE_VERIFICATION.md) captures the verified local image pin and isolation and capture smoke results. Hosted SMTP, delivery/outbox, and authentication work require their own decisions and authorization.

## OD-R2 — Spring Boot and PostgreSQL versions

### Existing approved direction and current state

Java 21, Spring Boot, PostgreSQL, Flyway, Spring JDBC, and Compose are approved technology directions. The earlier scaffold used Spring Boot 4.0.0 and PostgreSQL major 17. The main workspace subsequently adopted Spring Boot 4.2.0 and pinned PostgreSQL 17.12 after verification. Production deployment remains a separate gate. [Main workspace adoption](RUNTIME_PREREQUISITE_VERIFICATION.md#main-workspace-adoption).

### Evidence checked on 2026-12-02

- Spring's current project page and release notes show Spring Boot `4.2.0`, released 2026-11-19, as the current stable line. Published system requirements for 4.2.0 require Java 17+ and Maven 3.6.3+; the recorded local Java 21 and Maven 3.9.11 meet those minimums. This confirms toolchain-level compatibility, not compatibility of every MAKERVERSE dependency or a completed migration test. [Spring Boot 4.2.0 release](https://spring.io/blog/2026/11/19/spring-boot-4-2-0-available-now/), [system requirements](https://docs.spring.io/spring-boot/system-requirements.html).
- Spring's support policy specifies a minimum 12-month community support period for a minor release (and longer enterprise support conditions). Boot 4.2.0 is newly released; the existing `4.0.0` pin is an initial release with none of the subsequent 4.0.x fixes. Current 4.0.10 and 4.1.3 patches are also published, illustrating that exact patch selection matters. [Spring support policy](https://spring.io/support-policy/), [Spring release index](https://spring.io/blog/category/releases/).
- PostgreSQL 17 remains community-supported through 2029-11-08. As of this review, the current 17.x minor is 17.12; the PostgreSQL project recommends running the current minor. 17.12 does not require dump/restore from another 17.x release, though its release notes call out specific index/backup considerations. [PostgreSQL version policy](https://www.postgresql.org/support/versioning/), [17.12 release notes](https://www.postgresql.org/docs/17/release-17-12.html).
- The scaffold has already run its local foundation checks against the PostgreSQL 17 major. That is useful project evidence, but does not establish a vendor-certified Boot/PostgreSQL compatibility matrix or production readiness.

### Proposed decision

1. **Spring Boot:** verify `4.2.0` in a disposable copy. Adopt it only after the full compatibility gate in the owner motion passes. Review subsequent maintenance updates separately.
2. **PostgreSQL:** approve major `17` and require an exact supported minor tag plus a verified immutable digest for local and CI image use. The December 2 review identified `17.12` as the candidate. Resolve the tag, digest and target platform before implementation.

### Recommendation and consequence

The December 2 evidence establishes toolchain minimums and upstream support. The project compatibility run required for adoption is still outstanding.

## OD-R3 — Typed studio API registrations, schemas, capabilities, and unknown versions

### Existing approved direction

The API document is explicitly **proposed**, not approved. The product keeps all three studios. Architecture requires separate studio modules behind a shared typed boundary; the backend owns validation, derived results, and version compatibility. Existing API examples already use the identifiers `PAPER`, `BOOK`, and `BRICK`, schema/derivation version fields, and stable error envelopes. Exact request/response schemas, version values, per-studio capabilities, and unknown-schema behavior remain unresolved.

### Contract for review

The [Studio APIs](API_SPECIFICATION.md#studio-apis) carry the remediated registry, wire and compatibility contract. Review the exact transitions, copy recovery and release inputs recorded in the [remediation plan](OD_R3_OD_R4_REMEDIATION_PLAN.md). The approved direction does not enable any studio.

## OD-R4 — Relational input snapshots, revisions, fingerprints, and concurrency

### Existing approved direction

The approved data-model direction is PostgreSQL with relational project/revision records, immutable append-only revisions, owner-scoped access, optimistic compare-and-append, atomic current-version updates, transaction rollback, and server-side fingerprints. V1 contains only core project/revision metadata and a hash; additive migration V6 now implements the approved Paper-only relational mapping but remains unverified against PostgreSQL. OD-PAPER-01–05 (2026-12-11) approve the Paper-only tuple, empty draft and mapping, and confirm OR-04 approval of unchanged canonical vectors; this approval does not cover Book/Brick persistence or runtime activation. Existing ADR-004 approves immutable revisions and conflict recovery by reload or preserving a separate copy; it does not approve automatic merge.

### Contract and fixtures for review

The [data model](DATA_MODEL.md#od-r4-snapshot-mapping-and-transaction-contract) carries the remediated mapping, transactions and migration gates. [Configuration Fingerprint](CONFIGURATION_FINGERPRINT.md) owns canonical bytes and links both fixture sets. Approve the expanded vectors and test assertions before canonicalizer implementation.

## OD-R5 — Git metadata, repository initialization, and clean-checkout verification

### Existing state

The owner explicitly approved initializing Git in `the repository root` with the following exact scope: initialize a local repository in this existing root; preserve every existing file and directory; do not create a GitHub/GitLab repository or configure a remote; do not create an initial commit; do not discard, reset, overwrite, or clean existing work; and treat existing local files as the source of truth. The repository was initialized at this root on branch `master`. Git reports no commits, no remote, and no staged files. `git rev-parse --show-toplevel` returned `the repository root`. A local repository without a commit is not a clean-checkout test source, so the T02 clean-checkout criterion remains incomplete. The `.gitignore` change and its checks are described in [PROJECT_STATUS.md](PROJECT_STATUS.md).

### Approved scope and retained constraints

- Keep the repository local-only and at the existing project root. Do not configure a remote or create an initial commit; those actions require a separate owner decision.
- Preserve all existing files and directory structure. Do not reset, clean, overwrite, delete, or stage existing work as part of this decision.
- `.gitignore` protects local environment/secrets, private keys, databases, dependency trees, build outputs, caches, test reports, and temporary files while allowing `.env.example`, documentation, source, configuration templates, lockfiles, and project assets.
- Existing local files remain the source of truth. A future initial commit is owner-controlled and requires a separate review of the selected files.
- A local repository without a commit is not a clean-checkout test source. Keep T02's literal clean-checkout evidence open until an owner-controlled initial commit exists and tests run from a clean clone/worktree.

### Recommendation and consequence

**Owner decision: approved and executed.** Git was initialized locally in the existing project root on `master`. No remote is configured and no initial commit exists. The branch, root, empty index, clean-checkout limitation, and ignored output checks are recorded in [PROJECT_STATUS.md](PROJECT_STATUS.md). Do not create a remote or commit without a separate owner instruction.

## Task blockers and approval sequence

The [targeted correction record](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md) requires independent re-audit before detailed OR-08 contract approval. The owner later authorized bounded OR-08 review initiation on 2026-12-10 subject to reviewer appointment and package-intake prerequisites; current authority and status are recorded above and in `OWNER_DECISIONS.md`. Current editable reopen, non-regressing eligibility, durable commit fencing and honest recovery remain protocol requirements.

The [final clock/read/recovery corrections](OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md) resolve additional documentation gaps without changing the nine recorded owner states. Trust bounds, retry/receipt policy, copy/pin admission and detailed OD-R3/OD-R4 approval remain pending; acceptance cases are unexecuted.

The [archive response and recovery corrections](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_CORRECTIONS.md) and [targeted correction package](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md) propose owner-scoped mutation intent preparation and fresh-session discovery; neither is approval. Route-specific mutation IDs remain `operationId` for CREATE/COPY and `requestId` for SAVE; `intentId` is a separate server locator. OR-01 must decide recovery scope/UX; OR-03 must select terminal evidence retention relative to receipt TTL, retries, and the proposed finite `R_recent`; OR-05 must decide recovery-list filters/cursor policy. Until approved and implemented, missing context/evidence stays **Outcome unknown**, no new-ID retry is permitted, and no recovery queue may be claimed. OR-01–OR-09 states are unchanged.

The [recovery projection corrections](OD_R3_OD_R4_RECOVERY_PROJECTION_AND_ACCEPTANCE_CORRECTIONS.md) make reservation replay distinct from mutation-result replay and specify proposed recovery DTO states. They do not approve the ledger, endpoints, result retention, filters, or fresh-session queue. All owner decisions retain their recorded statuses.

The [Milestone 6.32 recovery corrections](OD_R3_OD_R4_RECOVERY_DTO_LOOKUP_LIFECYCLE_CORRECTIONS.md) make the proposed public DTO, lookup outcomes, and intent/attempt state boundaries explicit. They do not approve the recovery ledger/API, OR-03 retry, retention, or OR-05 visibility policy. OR-01–OR-09 retain their exact current states; the 91 cases at that Milestone 6.32 record are documentation-defined and unexecuted. The current matrix has 91 preserved IDs plus gated CPY-10; see the Milestone 6.34 correction report.

Review the [read, replay and recovery decisions](OD_R3_OD_R4_READ_REPLAY_RECOVERY_CORRECTIONS.md#owner-decisions-and-evidence). Current editable reopen is an existing release requirement. Recovery protocol details do not approve a clock bound, TTL, retry policy, retention change or Phase 7.

The [6.18 proposals](OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md#owner-decisions-and-remaining-gates) expose the policy decisions on independent copy admission and immutable delivery deadlines. OR-01–OR-09 keep their recorded states. Phase 7 remains NOT READY and unauthorized.

The [targeted corrections](OD_R3_OD_R4_TARGETED_CORRECTIONS.md) revise the proposal under review. Use [OR-01–OR-09](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md) for exact policy questions and tests. OD-R3/OD-R4 direction remains approved with edits and detailed approval remains pending. No receipt TTL, cursor lifetime, copy/pin policy, feasibility threshold or Phase 7 authorization follows from these changes.

| Task | Current documented state | Decisions required to close the affected criterion |
|---|---|---|
| T02 — Development environment | Source-copy builds and Compose health have evidence | Select the Mailpit and PostgreSQL pins, verify local capture and runtime compatibility, and complete literal clean-checkout verification after a separate owner-controlled commit |
| T03 — Backend API foundation | Generic validation and trace correlation have tests. The detailed typed studio API is documented for review | Review the version rules, wire errors, and input/output activation prerequisites. Then verify the authorized implementation. |
| T04 — Persistence foundation | Core project/revision migration exists; owner-scoped studio repositories, relational studio snapshots, and transaction/concurrency tests remain absent | Approve R3 fields and R4 relational/canonical/transaction model; then implement migrations/repositories and run PostgreSQL integration tests. |
| T05 — Frontend foundation | Shell, health API client/tests, and Playwright checks exist; studio/save/conflict API integration is not implemented | R3 is required for typed studio API models; R4 is required for save/revision fingerprints and conflict contract. T05's existing foundation evidence remains valid; no project workflow may be inferred. |

R1 does not unblock authentication implementation by itself. R2 does not resolve product/API or schema decisions. R3/R4 do not pass digital studio acceptance. R5 establishes only an empty local repository; it does not certify clean checkout or establish a remote. The full Paper → Book → Brick scope, 28-calendar-day and 65–85-hour planning baseline, and separate production-implementation approval gate remain unchanged. Participant observation is not a V1 acceptance prerequisite under the later 2026-12-10 owner decision.

## Owner response

| Decision | Owner response | Conditions/selected values |
|---|---|---|
| OD-R1 Mailpit | Approved with edits | Local-only capture with the isolation, pinning, data and smoke requirements above |
| OD-R2 Runtime versions | Approved with edits | PostgreSQL 17 exact minor, digest and platform. Boot 4.2.0 is a verification candidate |
| OD-R3 Studio API contract | Approved with edits | Closed typed registry. Detailed contracts require finalization and review |
| OD-R4 Persistence/fingerprint contract | Approved with edits | Relational snapshots and canonical fingerprints. Detailed contracts and golden vectors remain open |
| OD-R5 Git source of truth | Approved and executed | Existing root only; local repository; no remote; no initial commit; preserve all work |

See the [implementation plan](OWNER_DECISION_IMPLEMENTATION_PLAN.md) for technical prerequisites and acceptance evidence.

The [recovery fixture catalogue](RECOVERY_ACCEPTANCE_FIXTURES.md) adds synthetic test literals only. Milestone 6.36 preserved the prior 92 cases and added CPY-11 for 93; the follow-up adds CPY-12 for 94 total. CPY-04 remains the pre-approval rejection while OR-02 is Pending; CPY-10 is HYPOTHETICAL_TEST_ONLY conditional coverage and does not approve copy/pin/version policy. The original CPY-04 success scenario is represented only conditionally and is not currently authorized. OR-01–OR-09 statuses remain unchanged.

The [Milestone 6.36 correction record](OD_R3_OD_R4_RECOVERY_CURSOR_FIXTURE_COPY_TRACEABILITY_CORRECTIONS.md) documents live opaque-token capture/reuse, exact shared attempt times, complete pagination datasets, separate CPY-11 lost-ack recovery, and primary/supporting mapping changes. A follow-up splits retained operation evidence (CPY-11) from absent/expired evidence (CPY-12), bringing the Milestone 6.38 baseline to 94. Milestone 6.38 adds the deterministic `MAKERVERSE-CURSOR-CANON-1` claim-byte profile and a separate synthetic test-only verification profile. OR-05 remains Pending for production token framing, signing/MAC algorithm, key identifier/custody/rotation/retirement, lifetime and activation; test material is not production policy. This documentation does not approve OR-02, OR-03, OR-05, or OR-08.

Milestone 6.39 cursor correction adds concrete resource identity as an integrity-protected v1 claim, including `projectId` on project revision pagination, and records same-owner cross-project rejection. This closes a documentation-level scoping rule only; it does not change OR-05's production security decisions or activate cursor-backed routes. The matrix now has 95 documentation-defined cases, including FLT-10; OR-05 remains Pending.


## Historical OR decision register snapshot — 2026-12-04 (superseded by the 2026-12-10 current status above)

The owner explicitly delegated ordinary decisions on 2026-12-04. The [delegated decision record](DELEGATED_DECISION_RECORD_2026-12-04.md) is authoritative for OR-01–OR-05 and records their concrete choices and evidence gates. OR-01: Resolved under delegated authority; durable owner-scoped recovery ledger and discovery selected. OR-02: Resolved under delegated authority; independent exact destination tuple validation selected, but studio activation waits for OR-07 evidence. OR-03: Resolved under delegated authority; five-minute deadline horizon, 100 ms maximum time-trust bound, 24-hour SAVE receipt, no application retry, unresolved evidence retained until resolved, terminal evidence minimum 30 days after later terminal transition/receipt expiry, and 30-day inclusive `R_recent` using terminal `stateChangedAt`. OR-04: Resolved under delegated authority; existing canonicalization profile and all 38 positive/17 rejection fixtures unchanged. OR-05: Resolved under delegated authority; AES-256-GCM v1 cursor profile, deployment-managed key, 15-minute lifetime and 90-day rotation selected. Implementation, independent security verification, migration, runtime, feasibility and detailed OR-08 approval remain open.

Historical snapshot as of 2026-12-04: OR-06 was Conditional; OR-07 Pending evidence; OR-08 Pending independent detailed-contract review; OR-09 Not authorized. The 2026-12-10 owner action authorized bounded OR-08 review initiation, but the review is not started and the substantive disposition remains pending. OR-09 remains Not authorized. This record does not authorize Phase 7 or production release.

<a id="separate-scope-decision-t08t10-disposable-feasibility-prototypes"></a>

## Separate scope decision — T08–T10 disposable feasibility prototypes

**Status: APPROVED 2026-12-06 under explicit owner direction.** This is a narrow scope disposition, not a new OR-01–OR-09 decision and not a change to their states. It authorizes disposable T08–T10 feasibility tooling only.

### Governing-record reconciliation

- `IMPLEMENTATION_PLAN.md` §§ Status, 28-day sequence, “Minimum viable milestone: internal feasibility package,” and “Approval boundary” describe T08–T10 as planned feasibility spikes but repeatedly state that the owner’s 2026-12-02 authorization was for shared foundation work only.
- `IMPLEMENTATION_READINESS.md` § Authorization Boundary says the 2026-12-02 owner request explicitly authorized shared foundation only and did not approve studio algorithms.
- `TASK_BREAKDOWN.md` §§ Status and T08–T10 define estimates and acceptance criteria, but task definition is planning, not a recorded scope authorization.
- At the time this authorization question was raised, `FEASIBILITY_PLAN.md` § Status said investigations were proposed and no prototype/benchmark was complete; it allowed isolated prototypes as a method but did not record specific authorization. The current status was subsequently reconciled after the owner's 2026-12-06 approval and execution.
- `DELEGATED_DECISION_RECORD_2026-12-04.md` resolves OR-01–OR-05 policy/design questions and expressly does not certify feasibility or implementation authorization. The later delegated readiness instruction does not explicitly amend the 2026-12-02 foundation-only scope.
- `EXTERNAL_VALIDATION_EXECUTION_PACKAGE.md` is an execution handoff, not an authorization instrument.

The owner's explicit instruction dated 2026-12-06 approves the exact scope below. This supersedes the prior pending status only for disposable T08–T10 software tooling and runs. It does not authorize physical experiments, participant sessions, production studio implementation, Phase 7, OR-08, or release.

### Approved owner decision text — 2026-12-06

> **Decision: T08–T10 isolated feasibility-tooling scope**
>
> I authorize the project team to design, build, run, and document only three disposable command-line feasibility prototypes for T08 Paper, T09 Book, and T10 Brick, within the existing 28-calendar-day / 65–85-hour feasibility/readiness planning baseline and the individual planned estimates below. The prototypes must live outside production application modules and must not be integrated into production routes, persistence, authentication, UI workflows, deployment, or release behavior. They may produce experimental outputs solely for comparison against independently authored expected references frozen before comparison. Unresolved product assumptions must be marked conditional or unverified; this authorization does not approve product parameters, tolerances, catalogue content, binding rules, or production limits. It does not authorize physical experiments, participant sessions, production studio implementation, Phase 7, OR-08, or release. Each of those remains a separate gate and requires its own actual evidence/authorization as applicable.

### Authorized-scope details

| Spike | Inputs and outputs | Planned estimate and assumptions | Exit evidence |
|---|---|---|---|
| **T08 Paper** | Four-family fixtures for Cuboid, Triangular Prism, Square Pyramid, and Cube; at least one valid and one invalid/degenerate/overlap/unprintable case per family for the bounded spike. Each fixture pins units, parameter tuple, precision, stock/sheet candidate, and cut/fold/tab convention. Emit stable face/edge/adjacency data, connected net layout, tab/mark mapping, dimensions, deterministic repeat output, and inspectable PDF/SVG comparison artifacts where feasible. | **10 hours** is the existing low-confidence T08 task estimate. The approved software-only scope assumes bounded pure Java calculations, an available Java 21/Maven workstation, no new service/dependency, and a representative artifact path. Physical printing/building is excluded. Under the 2026-12-10 acceptance amendment, F-01 acceptance is digital; production closure requires all defined four-family digital criteria, while physical-dependent claims remain limited absent physical tests. | Unit/property/golden tests, repeatability hashes, face/connectivity/overlap and mapping assertions, output manifest/hashes, explicit unsupported/failing cases, alternate specification-derived oracle checks, and AI-assisted analysis. No independent human reference is claimed; physical scale/build evidence is not required for this model and is not claimed. |
| **T09 Book** | Frozen page count, trim/stock/profile, blank policy and binding assumptions. Emit page-to-side/sheet/signature order, blanks, staple or hole/sewing marks, material and cover/spine values, plus inspectable imposition artifacts for saddle-stitch and pamphlet-stitch. | **6 hours** is the existing low-confidence T09 task estimate. Assumes bounded calculations and sample/boundary cases at 8 and 64 pages for each binding. Physical printing/binding is excluded. Under the 2026-12-10 acceptance amendment, F-02 digital acceptance covers every supported 8–64 page count in steps of four for each approved profile and binding; physical-dependent behavior remains unverified and claim-limited. | Separate binding-specific tests, each page exactly once, explicit blanks, deterministic output, alternate specification-derived oracle checks, artifact manifest/hashes, and surfaced unresolved inputs. No independent human reference or physical assembly result is claimed. |
| **T10 Brick** | Versioned synthetic generic catalogue and frozen integer-grid placements with units, parts/colors, supported rotations/connections, inventory state, and stage rules. Emit resolved placement/rotation/connectivity/collision findings, BOM, zero-versus-unknown inventory behavior, stable stages, and inspectable PDF/CSV comparison artifacts. | **6 hours** is the existing low-confidence T10 task estimate. Assumes one bounded sample structure plus known negative cases, no commercial catalogue, and no production workflow. Physical component mapping/building and participant/audience studies are excluded. Under the 2026-12-10 acceptance amendment, F-03 digital acceptance covers all required examples and software behaviors; synthetic catalogue data does not establish real-part availability, fit, or market suitability. | Deterministic repeat output, catalogue/placement/rotation/connection tests, collision/disconnection negatives, quantity and stage assertions, artifact manifest/hashes, and AI-assisted software oracles. No independent human reference or physical assembly result is claimed. |

**Shared isolation and method:** use a separate disposable workspace/command line tool, with machine-readable frozen fixtures and one reproducible runner; no application route, database, user/project persistence, auth, browser workflow, production library/module, secrets, or deployment. Keep each prototype independently runnable. Preserve failed cases and output hashes; never replace a frozen reference after observing prototype results. Reference author and checker must disclose relevant qualifications and conflicts, work independently of the prototype author, record source/method/version and assumptions, and freeze/checksum expected results before comparison.

**Dependencies/order:** T01–T03 shared boundary/inputs must be sufficiently settled to identify serialization and test harness conventions. Reference preparation proceeds in parallel with tool work. Execute studio spikes in **Paper → Book → Brick** order; T09 and T10 begin only after the prior spike has been implemented, tested, and its evidence assessed. Output-to-reference comparison remains blocked until independent references are prepared, checked, and frozen. Missing inputs remain unverified rather than guessed. Candidate thresholds are evaluated only, not approved production values.

### Separate permissions (not bundled)

1. **Disposable feasibility tooling:** APPROVED on 2026-12-06, limited to T08–T10 prototype code and software-only runs as defined above.
2. **Physical experiments:** no permission is requested or implied here. Paper printing/builds, Book printing and both binding constructions, and Brick physical component/build observations require a separate explicit decision naming allowed materials/equipment, operator/observer, safety conditions, and evidence handling. Physical runs preserve Paper → Book → Brick.
3. **Production studio implementation:** expressly excluded. It remains gated on revised digital-feasibility acceptance, contract/security/operational review, re-estimation, applicable physical-claim restrictions, and separate implementation authorization. Participant observation is not a V1 prerequisite under the later 2026-12-10 owner decision. This proposal grants no Phase 7, OR-08, physical experiment, or release authority.

### Owner response options and consequences

- **Approve the exact text:** permit only the isolated disposable T08–T10 tooling described above. Physical work and production implementation remain unauthorized; all feasibility and release gates remain open until evidence is actually obtained.
- **Defer:** no prototype code or output comparison starts; independent review/reference/recruitment preparation may continue.
- **Decline:** no T08–T10 prototype is built under this plan; the technical comparison dependency remains blocked and the owner must choose another evidence path or accept the resulting readiness delay without reducing V1 scope.

**Owner response: APPROVED**  **Date: 2026-12-06**  **Conditions:** Exact scope and exclusions above. Physical experiments, participant sessions, production studio implementation, Phase 7, OR-08, and release remain separate and unauthorized.

## AI-only delivery constraint — owner direction recorded 2026-12-10

**Status: APPROVED AS A DELIVERY CONSTRAINT.** The owner’s explicit instruction “Enforce AI-Only Delivery and Complete Phase 7 Readiness” states that the project is solo-owned and that no independent external authors, checkers, reviewers, consultants, organizations, physical-test participants, or recruited users will be used. The execution team is the owner, ChatGPT/Codex, and automated tooling. This instruction supersedes future plans to appoint or contact those external people. It does not make AI output independent human evidence.

The authoritative reconciliation and assurance limits are in [OWNER_DECISIONS.md](OWNER_DECISIONS.md#owner-delivery-model-amendment--ai-only-2026-12-10). Existing OR-01–OR-09 values and OA-01–OA-06 history are preserved. The separate AI-only acceptance decision revises participant observation as a V1 prerequisite and requires physical-dependent claims to be disclosed, restricted, or excluded without physical evidence. Neither decision changes studio scope, physical-test authorization, owner visual decisions, security/privacy obligations, or Phase 7 authorization.

### AI-only acceptance requirement trace — owner-approved revision recorded 2026-12-10

This table maps the owner-approved 2026-12-10 AI-only V1 acceptance model to the governing requirements. Participant observation is no longer a V1 release prerequisite. Synthetic/AI analysis is internal evidence only; physical performance and product fit remain unverified unless their separate requirements are met. The full decision is in [OWNER_DECISIONS.md](OWNER_DECISIONS.md#owner-decision--ai-only-v1-acceptance-model--2026-12-10).

| Requirement | Governing source | AI-only treatment | Classification and status |
|---|---|---|---|
| Paper geometry, face/fold connectivity, overlap, tab collision, sheet fit, PDF structure and deterministic output | `FEASIBILITY_PLAN.md` F-01; `SPEC.md` Paper; `RELEASE_CRITERIA.md` Paper | Separate closed-form geometry checks, geometric collision/fold checks, malformed/boundary fixtures, PDF structural/dimension checks, repeat-hash evidence. T08 has bounded tests for all four families; details and limitations are in `FEASIBILITY_RESULTS.md`. | Replaceable for the software-math portion by automated verification. Current prototype evidence is bounded and does not pass F-01. |
| Paper printed scale, physical folding/assembly and usability of four family builds | `FEASIBILITY_PLAN.md` F-01; `RELEASE_CRITERIA.md` Paper | Software can check vector/PDF dimensions and simulate geometry only. | Not verified without physical tests. Physical experiments remain unauthorized. Any V1 claim dependent on these outcomes must be disclosed, restricted, or excluded; the digital workflow scope is not silently removed. |
| Book page/signature arithmetic, ordering, blanks, marks, dimensions and generated-file consistency | `FEASIBILITY_PLAN.md` F-02; `SPEC.md` Book; `RELEASE_CRITERIA.md` Book | Separate page-slot enumeration, page-count boundary checks, output-schema/structure checks and reproducible artifacts for the bounded prototype. | Replaceable for the software-calculation portion by automated verification. Current prototype conventions remain provisional; F-02 is not passed. |
| Book printing, physical binding behavior and construction of both approved styles | `FEASIBILITY_PLAN.md` F-02; `RELEASE_CRITERIA.md` Book | Software can inspect generated page dimensions and structural layout only. | Not verified without physical tests. Physical experiments remain unauthorized. Binding-performance claims must be disclosed, restricted, or excluded. |
| Brick catalogue schema, dimensions, grid projection/rotation, connectivity/collision, inventory/stage rules and PDF/CSV structure | `FEASIBILITY_PLAN.md` F-03; `SPEC.md` Brick; `RELEASE_CRITERIA.md` Brick | Separate geometry/inventory oracles, malformed catalogue/input tests, deterministic stage/export checks. Current fixtures use synthetic generic parts. | Replaceable for bounded algorithmic rules by automated verification. Synthetic catalogue data cannot prove provenance, availability, real-part mapping, physical fit or customer suitability; F-03 is not passed. |
| Actual component sourcing/mapping and physical Brick assembly | `FEASIBILITY_PLAN.md` F-03; `RELEASE_CRITERIA.md` Brick | AI can verify mapping logic and synthetic examples, not obtain or assemble real parts. | Not verified without physical tests or real-catalogue provenance. Such experiments remain unauthorized. Availability, fit, and compatibility claims must be disclosed, restricted, or excluded. |
| Representative-user task outcomes and differentiation hypotheses | `PRD.md` §11; `DIFFERENTIATION_HYPOTHESES.md`; `RELEASE_CRITERIA.md` | Documented AI-assisted analytical evaluation, fixed synthetic scenarios, automated browser/usability checks, accessibility tests, and reproducible software verification replace participant observation for V1 acceptance. | Owner-approved replacement. It is not user observation or human-independent validation. User desirability, learnability, demand, and market differentiation remain unvalidated and may not be claimed. |
| Keyboard access, focus behavior, semantics, contrast and responsive prototype states | `PRD.md` §7; `SPEC.md` accessibility; `RELEASE_CRITERIA.md` accessibility; `TEST_STRATEGY.md` | Automated axe scans, keyboard-only Playwright flows, role/name assertions, contrast checks and viewport coverage can test implemented prototype states. | Replaceable for the tested browser/software behaviors by automated evidence, with documented coverage limits. This does not certify WCAG conformance or cover missing production screens. |
| Screen-reader review and accessible alternatives for real 2D/3D workflows | `PRD.md` §7; `SPEC.md` accessibility; `RELEASE_CRITERIA.md` accessibility | Automated accessibility-tree, semantics, keyboard, focus, contrast, and scenario checks on implemented flows; record known gaps. | Accessibility remains mandatory. Automation and AI analysis are limited evidence, not certification or a substitute for unsupported assistive-technology behavior; any such gaps must be resolved or explicitly restricted before release under release criteria. |
| Security and privacy of implemented code/data surfaces | `SECURITY_DESIGN.md`; `TEST_STRATEGY.md`; delegated OD-08 | AI-assisted source review, local static/dependency/secret checks, focused regression tests and real-runtime checks where available; report exact tool/scope. | Permitted internal evidence. Not independent human review, penetration testing, legal advice or certification. OR-08 remains incomplete until applicable internal review evidence and findings are dispositioned. |
| Participant-research privacy and consent | `PARTICIPANT_PRIVACY_AND_CONSENT_PROPOSAL.md`; `SECURITY_DESIGN.md` | No recruitment, participant session, or research data collection is part of V1. The historical consent proposal remains inactive. Product-user data minimization, access, retention, deletion, backup, and incident controls remain mandatory and receive internal source/data-flow review. | No legal review or legal advice is claimed. Applicable privacy obligations for product data remain to be met; this owner decision does not waive them. |
| Design-reference disposition | `MVR-VIS-02/README.md`; `MVR-VIS-02/OWNER_DISPOSITION.md`; `SCREEN_SPECIFICATIONS.md`; `PRD.md` | Codex can check manifest hashes and prepare a decision record. | Owner-only. MVR-VIS-01 v1.0 remains approved only for its seven captures; MVR-VIS-02 v1.0 requires explicit owner Approve / Request changes / Defer. |
| Production workload/capacity | `FEASIBILITY_PLAN.md` F-04/F-05; delegated OR-07 | Repeated benchmark tooling can measure current disposable prototypes and software behavior. | Production limits are not inferable because the production APIs, export workflows and target deployment are absent. OR-07 remains Pending evidence. |
| Legacy user-data applicability | OR-06; `DATA_MODEL.md`; `IMPLEMENTATION_PLAN.md` | Repository inspection finds schema migrations but no approved legacy user-data import/conversion workflow in V1. | Not a V1 feature on current scope evidence; this does not prove that no external database exists. OR-06 stays Conditional until the owner identifies an intended data source or records the scope-based N/A disposition. |

### Owner decision recorded — AI-only acceptance model (approved)

The owner approved the AI-only V1 acceptance revision on 2026-12-10. PRD, hypotheses, release, test, feasibility, risk, and readiness records are reconciled to use documented AI-assisted evaluation and reproducible software tests instead of participant observation. No synthetic result may be described as actual-user evidence or independent human validation. Product fit and desirability remain unvalidated.

**Physical-test authorization remains separate:** current T08–T10 authorization is software-only and the AI-only V1 acceptance decision expressly authorizes no physical experiment. Physical-dependent behavior remains unverified and must be disclosed, restricted, or excluded from V1 claims. No physical result is claimed.

MVR-VIS-02 is a separate outstanding owner disposition, not part of the participant-criteria decision: review the exact version 1.0 package and manifest SHA-256 recorded in `PHASE_7_MOBILIZATION_PLAN.md`, then record Approve / Request changes / Defer. OR-09 remains Not authorized unless and until all actual entry gates pass and a separate explicit authorization is recorded.

### Evidence recorded under the constraint

- The immutable run [`20261210T133300Z-ai-oracle-final`](../feasibility/evidence-runs/20261210T133300Z-ai-oracle-final/) records 33 tests passed (T08 13, T09 9, T10 11), 0 failed, 0 skipped; source manifest SHA-256 `7132cfc8789a2eca51ff97e6b56be9316e7c85e0f4cc465f34756b9c4b729069`; run checksum manifest SHA-256 `cd7cdb405a3283016d32207931b29dd9999782aec3ef899bbd2dcb966b5b1489`.
- The strengthened immutable run [`20261210T151000Z-ai-only-strengthened-final`](../feasibility/evidence-runs/20261210T151000Z-ai-only-strengthened-final/) records the expanded Paper/Book/Brick oracles, including PDF scale checks and deterministic property sweeps. Its test count, source hash, and run checksum are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). These checks are internal software evidence only.
- An AI-assisted static security scan was initiated on the repository snapshot but remains without completed review artifacts. It is not recorded as a completed scan, penetration test, or independent review.

### Application to remaining requirements

| Requirement | Allowed AI-only treatment | Current disposition |
|---|---|---|
| Mathematical geometry, page imposition, grid, inventory, and deterministic software behavior | Separate formulas/enumerations, property/metamorphic tests, exact generated artifact checks, repeatable workload harnesses. | Proceed; report assumptions and same-effort authorship. Independent human reference status is not claimed. |
| Security and privacy of implemented repository surfaces | Source-grounded internal review, automated scans/tests, data-flow inventory and findings remediation. | Proceed. No external review or legal certification claim; note tools unavailable or incomplete. |
| Physical print/build/binding/material behavior | Software simulation may cover only mathematical properties and must state limits. | No physical result is established and no physical experiment is authorized. Under the owner-approved 2026-12-10 acceptance model, disclose, restrict, or exclude claims dependent on physical behavior; this is a limitation, not a pass of physical performance. |
| Participant task outcomes | Documented AI-assisted analysis, fixed synthetic scenarios, automated usability/accessibility checks, and reproducible software verification are the approved V1 acceptance model. | Participant observation is not a V1 acceptance prerequisite. This evidence does not establish user preference, product fit, market demand, or independent human validation. |
| Owner visual disposition | Automated comparison may prepare evidence. | MVR-VIS-02 still requires the owner’s disposition; MVR-VIS-01 remains limited to seven captures. |
| Production release/Phase 7 | Automated verification after authorized production implementation. | OR-09 remains Not authorized. No implementation or release is started by this decision. |

No result or gate is passed solely by this decision. Continue repository-resolvable AI verification and keep non-substitutable criteria open. If a binding criterion cannot be satisfied under the no-external-person constraint, report it as a real blocker rather than relabeling it optional or passed.

## Final readiness campaign - outstanding decisions

These requests are unsigned. No choice or authorization has been made by
this campaign. The [gate matrix](FINAL_GATE_MATRIX.json) remains the
authoritative report of the evaluated dispositions.

| Gate | Accountable authority | Decision and consequences |
| --- | --- | --- |
| od07-owner | Resource policy owner | Approve measured numerical limits, request changes and repeat affected measurements, or defer. Lower limits can reject supported workflows; higher limits increase resource exposure. Approval needs authenticated target measurements and explicit workflow consequences. See [OD-07](V1_OD07_DECISION_RECORD.md). |
| paper-owner | Product owner | Record satisfied, changes required or insufficient evidence for each OD-PAPER-05 criterion. Assess subtype, canonical bytes, atomicity, recovery, security, resources and historical custody. A positive readiness decision still needs separate activation authorization. See [Paper review](closure/PAPER_OWNER_REVIEW.md). |
| visual-owner | Accountable visual owner | Approve, reject or defer the exact reviewed build and captures after finding dispositions. Rejection requires correction and another review. Automated comparisons supply no owner approval. See [visual procedure](GO_VISUAL_PROTOTYPE.md). |
| paper-activation | Paper activation authority | Explicitly authorize a bounded environment, routes, limits, rollback and security controls, or keep the runtime disabled. General UI, COPY and exports require their own approved scope. |
| shared-assistance | Product owner | Authorize a bounded versioned template and suggestion scope for named studios, or defer. Specify dimensions, profile pins, confirmation, limits and unsupported inputs. Deferral leaves implementation unauthorized. |
| shared-workflow | Product owner | Authorize bounded shared revision recovery and confirmed deletion for named studios, or defer. Define ownership, version conflicts, retention and replay. Permanent deletion needs an approved recovery policy. |
| release | Release authority | Authorize the exact artifact and environment only after all applicable mandatory gates pass, or defer. Release authorization does not perform deployment. |

The implementation gates `paper-runtime`, `shared-assistance-implementation`
and `shared-workflow-implementation` remain NOT_SATISFIED. Only the
separately authorized engineering owner may implement and verify their
approved scope. Existing private studio workflows confer no shared approval.

The `paper-history` evidence custodian must supply authentic bytes and
custody for the recorded hash. If unavailable, the owner must explicitly
record the discrepancy and its consequences. Such a record does not
silently satisfy the hash requirement.

Hosting and operations owners must separately decide provider, region,
residency, budget, backup retention, recovery objectives, alert ownership
and environment access. See [hosting options](GO_HOSTING_OPTIONS.md).
No provider choice, procurement or production credential is implied.

## Prepare a decision record

For each owner or authorization gate, create a new unsigned worksheet
in a controlled location.

    python -B ops/external-acceptance/decision_worksheet.py --gate GATE_ID --output NEW_WORKSHEET_JSON

Use the exact source identity, artifact and configuration digests, evidence
references, criterion values, rationale, workflow consequences, authority
reference and decision time. Leave the worksheet pending until the actual
authority acts. Submit the separately signed attestation with the independent
trust policy to the original evaluator. The worksheet cannot sign or authorize.
