# MAKERVERSE Architecture Decisions

**Status:** ADR-001 through ADR-006, ADR-008, ADR-009, ADR-014, and ADR-016 are accepted; ADR-004 and ADR-006 carry planning/feasibility conditions. ADR-007 is accepted provisionally pending feasibility evidence. ADR-010 through ADR-013 and ADR-015 remain proposed and are not owner-approved. Accepted architecture decisions do not authorize implementation. See [Architecture Review](ARCHITECTURE_REVIEW.md) for source-of-truth order.

## ADR-001: Modular monolith for V1

**Status:** Accepted (approved architectural requirement)

### Context

V1 has three related workflows with different domain algorithms, a shared account/project lifecycle, and a small initial operating footprint. Independent releases and independent scaling are not approved requirements.

### Decision

Use a single Spring Boot deployable with explicit platform, Paper, Book, and Brick modules. Shared orchestration invokes studio interfaces; studio internals are isolated and cannot call one another.

### Alternatives

- **Microservices:** rejected for V1 because independent deployments, scaling, and ownership do not justify network, data consistency, and operations costs.
- **One unstructured application package:** rejected because it couples distinct geometry and construction rules and makes later studio additions harder to isolate.

### Consequences

One deployment and in-process calls simplify transactions and debugging. Module rules need package boundaries and architecture tests; code organization alone does not enforce them. Extract a service only if real scaling, reliability, or team ownership evidence requires it.

## ADR-002: Studios own their deterministic algorithms

**Status:** Accepted (approved architectural requirement)

### Context

Paper unfolding, Book imposition/binding, and Brick placement/connectivity have different domain constraints. A generic geometry engine would hide these differences and is not justified by the approved bounded input sets.

### Decision

Each studio owns configuration validation and deterministic derivation behind a shared, minimal studio contract. Common platform code handles project lifecycle, revisioning, auth, validation envelopes, and export routing; it does not implement studio math.

### Alternatives

- **One shared physical-design engine:** rejected because the approved domains do not share a meaningful geometry/constraint model.
- **Separate executable per studio:** rejected because it adds infrastructure without an operational requirement.

### Consequences

Algorithms can be tested as pure Java units and changed independently. Contract changes require compatibility review across all studios. Results remain deterministic and derived from canonical configuration.

## ADR-003: Backend owns canonical configuration derivation

**Status:** Accepted

### Context

Preview, validation, materials, instructions, persistence, and exports must agree. Browser-only calculations would be difficult to reproduce for exports and other devices.

### Decision

The backend validates and derives authoritative output for preview/save/export. The browser sends configuration edits and renders returned projections. Transient camera, selection, and unsaved form state remain client-side. Ordinary viewport changes such as orbit, zoom, pan, selection, and visibility do not call the backend. During a part drag, the browser may show a temporary pointer-following pose; grid snapping, placement acceptance, collision/connectivity validation, and save state are confirmed by the backend when the edit is committed. Recalculate when authoritative design inputs change or an output needs backend confirmation. Local interaction updates may not represent competing calculations or validation.

### Alternatives

- **Duplicate algorithms in TypeScript and Java:** rejected because numerical and version drift risks inconsistent files.
- **Client-authoritative calculations:** rejected because users can modify the client and saved/exported outputs need a trusted deterministic source.

### Consequences

Authoritative design edits require a backend round trip; avoid round trips for viewport-only interactions. Prototypes must measure edit-to-preview latency. Keep requests bounded and return concise projections. Do not add duplicate frontend calculation or validation logic.

## ADR-004: Immutable, optimistic project revisions

**Status:** Accepted with conditions

### Context

Projects autosave from multiple browsers/devices. Silent last-write-wins overwrites are prohibited; exports must be reproducible from a specific saved state.

### Decision

Each accepted configuration save creates an immutable revision and atomically advances a monotonic `currentVersion` on the project row. Revisions are keyed by `(project_id, version)`. Client writes include `expectedVersion` and a request ID for bounded idempotent replay; mismatches return `409` and preserve both states. Exact retries return a stable receipt for the original saved revision and never claim it is still current; a repeated key with a different payload conflicts. Project IDs are server-generated. Owner-scoped create/copy receipts contain only the owner identifier, operation identity, opaque result project ID, request hash and timestamps; no project content, email, IP, name, or source-project identifier is retained. Keep a receipt while its result project exists; on project deletion retain it for 30 days, then clean it. Before returning `410 PROJECT_ID_RETIRED`, authenticate and verify receipt ownership; never reveal another user's receipt. After expiry, clients do not automatically replay ambiguous operations. Project metadata has a separate `metadataVersion` counter, passed on rename/delete, which also advances when the revision head changes. The user can reload the latest revision or create a separate project copy from the retained local draft. No automatic merge is included. Retain revisions for up to 365 days or 100 revisions per project, whichever limit is reached first. Enforce the count cap while appending a revision by pruning the oldest non-current revision in that transaction; daily bounded cleanup prunes age-expired revisions. The current revision is never removed. Preserve exact pinned derivation/catalogue/profile/template resources for every retained revision. Reaching the cap can remove history younger than 365 days, especially on frequently edited projects. Exports address only the current saved revision at request acceptance, as required by the approved product specification.

### Alternatives

- **In-place update with last-write-wins:** rejected because it can lose edits without notice.
- **Field-level collaborative merge:** deferred; concurrent editing is not an approved V1 collaboration feature.

### Consequences

Conflicts are explicit and reproducible. Revisions are immutable while retained; retention cleanup deletes complete old revision aggregates without modifying the latest saved revision. The UI provides reload or separate-copy recovery and does not silently discard the local draft. Historical restore beyond reopening the latest revision is not a V1 requirement.

## ADR-005: PostgreSQL relational model with versioned studio records

**Status:** Accepted

### Context

Project ownership, account security, revisions, catalogue parts, Brick placements, and inventory have relational constraints. Studio configuration varies by domain and shape family.

### Decision

Use PostgreSQL relational tables for ownership, relationships, revisions, versioned Paper stock/sheet and Book binding profiles, Brick catalogue releases, placements, inventory, shared authentication rate-limit buckets, and queryable fields. Use narrowly bounded, schema-versioned JSONB only where studio-specific configuration or structured design data naturally evolves independently. Validate JSON at application boundaries with allowlists and limits; do not use it in place of relational modelling. Keep derived output out of storage. Use Spring JDBC for explicit transactional writes and queries. Use Flyway with a separate deployment identity; revoke default public grants and restrict the runtime role to required DML, with no DDL privileges. Project isolation is enforced in application authorization, without RLS.

### Alternatives

- **Store entire project as one JSON document:** rejected because it weakens relational constraints and catalogue/inventory relationships.
- **Normalize every variable parameter into EAV rows:** rejected because it obscures type and validation semantics for a small, fixed set of domain shapes.
- **JPA-first:** deferred because immutable aggregate revisions and explicit ownership-scoped SQL are easier to inspect with JDBC at this scale.

### Consequences

Schema evolution is explicit per studio configuration. JSONB fields need application schema validation and schema-version migrations. Composite studio keys prevent a revision from receiving the wrong studio subtype; the application transaction guarantees one subtype row exists before commit. A deferred trigger is a future option if non-application database writers are introduced. Table/constraint details live in [Data Model](DATA_MODEL.md); endpoint/request/error details live in [API Specification](API_SPECIFICATION.md).

## ADR-006: Same-origin REST with secure server-side sessions

**Status:** Accepted with conditions

### Context

The product is a hosted browser app with one backend and no native clients in V1. Accepted product decisions require email/password accounts, secure sessions, ownership isolation, password reset, and rate limits.

### Decision

Expose same-origin versioned REST APIs and use random opaque server-side sessions in a host-only `Secure`, `HttpOnly`, `SameSite` cookie with CSRF and exact Origin defenses. Store only a session-token hash; do not sign the token or create a second `HttpSession`/`JSESSIONID` authentication path. Store the recoverable CSRF token encrypted and hashed with a separate rotatable key. Use Argon2id password hashing through Spring Security and a reviewed provider. The owner-approved session policy is 60 minutes idle and 24 hours absolute; allow cross-device concurrent sessions. Generate 256-bit cryptographically secure random session and CSRF tokens; pre-authentication and single-use reset tokens expire after 30 minutes. Enforce credential-version and verified/enabled-account checks, logout/revocation, password change/reset, shared per-source/per-identity rate limits, and project ownership. The owner-approved password policy and Argon2id floor are in [Security Design](SECURITY_DESIGN.md); final provider/cost is benchmark-gated. Integrate the JDBC-backed opaque session through a custom Spring Security `SecurityContextRepository` or equivalent without servlet-session persistence; verify the integration before implementation. Never store authentication credentials in browser storage. Do not introduce an external identity provider without a concrete technical or security requirement and user approval.

### Alternatives

- **JWT access/refresh tokens:** rejected for V1 because no cross-service/resource-server need justifies token lifecycle and browser storage complexity.
- **Third-party hosted identity:** deferred because accepted decisions prefer application-managed auth absent a compelling reason.

### Consequences

Session storage and email reset become operational responsibilities. Spring Security's custom session-store integration and CSRF rotation require focused implementation review; no Spring Session store is selected. The Argon2 encoder's provider is an explicit dependency. OWASP recommends adaptive password hashing and secure session-cookie attributes; provider version, cookie/CSRF settings, key rotation, and Argon2 parameters require review. See [Security Design](SECURITY_DESIGN.md).

## ADR-007: Generate exports on demand

**Status:** Accepted provisionally; feasibility condition applies

### Context

Required exports are deterministic files derived from saved configurations. V1 has no approved file retention, background processing, or permanent file sharing feature.

### Decision

Recompute the current saved revision that the client names; in one owner-scoped snapshot verify it is still the project head before accepting export. A stale requested revision returns a conflict and is never exported. Block files with blocking validation errors and generate the complete PDF/SVG/CSV synchronously into a bounded memory buffer or private transient spool before reporting success or sending success headers. Transfer only a complete artifact with no-store headers. Do not retain generated files. Acceptance for implementation depends on early geometry, PDF/SVG, print-layout, memory, and response-time feasibility tests. If synchronous generation cannot support expected V1 workloads reliably, document the limit and propose the smallest necessary alternative for approval before changing this architecture.

### Alternatives

- **Object storage plus export records:** deferred until generation time/size or recovery needs justify it.
- **Background job queue:** deferred until synchronous generation cannot meet measured response limits.

### Consequences

No extra service or stored copy; repeated requests recompute. The complete file must be generated into a bounded buffer or private transient spool before success headers are sent, so failures cannot produce partial files. Early prototypes must establish acceptable memory, response-time, and print-fidelity limits before this decision is used to commit to implementation.

## ADR-008: Reuse Three.js only for 3D presentation

**Status:** Accepted (justified use within approved technology direction)

### Context

Paper and Brick require interactive 3D inspection. Book is a 2D imposition workflow; 2D paper nets and accessible structured data should not require a 3D engine.

### Decision

Use React Three Fiber/Three.js for interactive Paper and Brick previews. Use server-derived geometry as input. Use accessible 2D SVG/DOM diagrams for nets, page layouts, and construction sheets.

### Alternatives

- **Use Three.js for every studio/output:** rejected because it adds complexity to Book and does not improve print vectors.
- **Build custom WebGL:** rejected because an existing rendering layer is suitable and custom renderer work has no product value.

### Consequences

3D is a progressive visual aid; essential actions and information remain available through keyboard controls and structured text/list views. Tablet/browser performance and accessibility must be verified.

## Owner decisions and remaining conditions

This section distinguishes decisions already approved by the owner from remaining technical choices, feasibility work, and production operations. It does not change ADR status or authorize implementation. The owner decision register in [OWNER_DECISIONS.md](OWNER_DECISIONS.md) is authoritative for OD-01 through OD-08.

### Owner-approved decisions

- **OD-01:** Uniform `202` registration acknowledgement; email verification before session creation; 24-hour verification token; seven-day automatic pending-account cleanup; rate-limited resend.
- **OD-02:** Retain content-free create/copy receipts for 30 days after project deletion; return `410 PROJECT_ID_RETIRED` on a matching authorized replay; receipts contain no project content or unnecessary personal information.
- **OD-03:** Multi-sheet Paper/Book SVG is an `application/zip` download with deterministic safe filenames and the approved `manifest.json` structure.
- **OD-04:** Passwords are 15–128 Unicode code points and at most 1,024 UTF-8 bytes, with no trimming, normalization, or truncation; Argon2id floor is 19 MiB / 2 iterations / parallelism 1. Final provider/cost is benchmarked.
- **OD-05:** 60-minute idle and 24-hour absolute session expiry; concurrent devices; cryptographically secure 256-bit session/CSRF tokens; 30-minute pre-auth/reset token lifetime; reset tokens are single-use.
- **OD-06:** Retain revisions for up to 365 days and at most 100 per project, whichever limit is reached first; daily cleanup; preserve exact pinned resources for every retained revision and always preserve the latest successfully saved revision.
- **OD-07:** Evaluate the documented pagination, request, placement, and export candidates against actual workflows only. The candidate numbers are not approved production limits.
- **OD-08:** OWASP ASVS 5.0.0 Level 1 application-wide, with targeted Level 2 checks for authentication, sessions, access control, cryptography, and APIs. No certification/compliance claim without evidence.

These policies remain subject to implementation and verification. In particular, reaching the OD-06 revision cap can remove older history before the age window expires; retain the latest revision and communicate the bounded history policy. Approved policy does not mean its implementation has been approved to start or verified.

### Remaining technical choices and feasibility gates

- Select the Argon2id provider and final cost parameters by benchmarking on the intended deployment capacity. The approved minimum remains fixed.
- Verify the custom Spring Security JDBC session integration, CSRF token recovery/key rotation, and revocation behavior before committing to production authentication.
- ADR-013 (PostgreSQL-backed rate limiting) remains proposed. Establish thresholds, bucket-retention and cleanup bounds, atomic key rotation, contention, connection-pool impact, and fail-closed behavior through a measured feasibility test; propose the smallest alternative for review if PostgreSQL is insufficient.
- ADR-015 (encrypted durable authentication email outbox) remains proposed. Decide whether to adopt it and define SMTP provider, payload/key lifecycle, retries, terminal-failure alerting, and delivery ownership before production.
- ADR-010 (same-origin frontend packaging), ADR-011 (Flyway deployment roles), and ADR-012 (derivation-rule/resource pinning) remain proposed. Review them without treating proposals as accepted decisions. In particular, define the derivation implementation compatibility horizon and explicit upgrade process; never silently recompute retained revisions under changed rules.
- Complete the conditional synchronous export feasibility checks for geometry, PDF/SVG generation, print layout and scale, memory, response time, cleanup, and the OD-03 ZIP contract. If synchronous generation fails, document the measured limitation and seek approval for the smallest architecture change.
- Evaluate OD-07 numeric candidates and settle supported geometry, profile, binding, catalogue, request, pagination, placement, and export bounds from product inputs and actual Paper, Book, and Brick workflows. Do not infer unresolved Brick rotations.
- Complete the separate user-validation and technical-feasibility gates before committing to full V1. Passing them does not itself authorize production implementation.
- Select production hosting/topology, trusted proxy and TLS behavior, secret and encryption-key custody/rotation, email delivery, monitoring, incident ownership, account deletion, backup retention, and deletion propagation. Project hard deletion does not resolve account or backup retention.
- Publish canonical configuration-fingerprint golden vectors and verify reset/verification CSRF, Origin, link, and delivery behavior against the approved API/security contracts.

### Approval boundary

The accepted ADRs and OD-01–OD-08 record design decisions only. The 28-day plan is an internal feasibility/readiness phase. Production implementation remains gated on technical-feasibility and user-validation evidence, a reviewed full-V1 estimate, and separate explicit owner approval. Keep other ADRs in their recorded proposed or conditional status until their stated approval/evidence requirements are met.

### ADR-009: Permanently delete projects after confirmation

**Status:** Accepted for V1

#### Context

The approved dashboard supports project deletion. The user confirms that deletion should be permanent and should not be conflated with unresolved account-data retention.

#### Decision

Require explicit confirmation that project deletion is permanent. On confirmation, delete the project and its retained revision/configuration rows. No soft-delete, trash, or restore flow is included in V1. The minimum owner-scoped create/copy receipt is retained for 30 days after deletion to protect replay semantics; the confirmation communicates this limited metadata retention. Account records, authentication events, backups, and account-deletion behavior are governed by a separate retention decision.

#### Consequences

Deletion is irreversible from the application UI. Replay of a retained receipt is authorized against the authenticated owner before returning `410 PROJECT_ID_RETIRED`; receipt fields exclude project content and unnecessary personal data. Backup copies may persist until the separately documented backup-retention policy expires; the UI must not promise immediate removal from backups unless operations can guarantee it.

### ADR-010: Package the Vite client with the Spring Boot application

**Status:** Proposed for architecture review

#### Context

V1 is one hosted browser application with cookie-based sessions, a React/TypeScript frontend, and a Spring Boot REST API. Splitting frontend and backend origins adds CORS, CSRF, cookie-domain, and deployment coordination without an approved need.

#### Decision

Build the client with Vite and npm. In production, package its static output into the Spring Boot artifact and serve the SPA and `/api/v1` from one origin. During development, Vite serves the client and proxies API calls to Spring Boot. Build assets from a committed npm lockfile.

#### Alternatives considered

- **Separate frontend hosting:** rejected for V1 because it creates a second release surface and cross-origin authentication configuration without a product requirement.
- **Serve from a Node production server:** rejected because the client is static and Spring Boot already serves the API; a second runtime is unnecessary.

#### Consequences

One deployable simplifies session cookies and deployment. Frontend and backend roll out together; future independent scaling or separate releases would require revisiting this decision.

### ADR-011: Use Flyway deployment migrations with separate database roles

**Status:** Proposed for architecture review

#### Context

The V1 relational schema, immutable project revisions, and bundled Brick catalogue need controlled evolution. The web application must not possess schema-owner privileges.

#### Decision

Store versioned SQL migrations with the Maven backend and apply them as an explicit Flyway deployment step before activating the matching application artifact. Use a migration role for DDL and seed catalogue versions; use a restricted DML role for the running application. Do not use ORM schema generation or automatic create/update.

#### Alternatives considered

- **Application startup auto-migration with runtime credentials:** rejected because it gives the web process unnecessary DDL privileges and couples request-serving availability to schema changes.
- **Manual SQL outside version control:** rejected because changes lack a reliable reviewed history and consistent local/deployment order.

#### Consequences

The migration stage must run before rollout and handle failure explicitly. Schema changes should be backward-compatible during overlapping deployments; backups and rollback plans remain operational requirements.

### ADR-012: Pin each saved revision to studio derivation rules

**Status:** Proposed for architecture review

#### Context

Recomputing a saved configuration with later geometry, binding, instruction, or catalogue rules may produce different files. Immutable user inputs alone do not guarantee repeatable outputs.

#### Decision

Record the studio configuration schema version and derivation/rule version on each revision. Brick revisions also pin an immutable catalogue release with versioned part/color/orientation definitions. Paper and Book revisions pin selected versioned stock/sheet/binding profile keys and server-resolved snapshots. Stable face, page, and revision-scoped placement identifiers connect validation, instructions, and exports. Never update a released catalogue row in place. Preview/save/copy carry source schema/derivation versions; unsupported versions remain readable but are never silently recalculated with new rules.

#### Alternatives considered

- **Always use current rules/catalogue:** rejected because opening or exporting an old revision could silently change its layout, quantity, or construction instructions.
- **Persist every derived artifact:** deferred because it duplicates large data and risks stale copies; consider only if compatibility/version retention proves impractical.

#### Consequences

The system must retain compatible derivation logic for retained/latest revisions or define an explicit version-migration flow before retiring it. The exact support horizon and upgrade behavior remain open; do not silently fall back to current rules.

### ADR-013: Keep abuse-limit state in PostgreSQL

**Status:** Proposed for security architecture review

#### Context

Authentication and reset flows require independent per-source and per-identity rate limits. Expensive preview, suggestion, and export endpoints also need bounded admission. The V1 architecture already uses PostgreSQL and does not select Redis or another shared state service. A process-local counter cannot consistently enforce limits when requests reach different application instances.

#### Decision

Use a bounded PostgreSQL `rate_limit_bucket` table with atomic counter updates and expiry cleanup for authentication, reset, preview, suggestion, and export admission. Store only keyed HMAC digests for identity, source, user, and global scopes. Keep the HMAC key separate from the CSRF encryption key. Rotate using the staged dual-key protocol in [Data Model](DATA_MODEL.md): all instances must support dual read/update before primary cutover; active old and new counters are treated as one logical counter; remove the old key only after all windows expire and are cleaned. Never store raw email addresses or client IPs in the bucket rows. Apply source/global admission before identity buckets or costly hashing. If the store is unavailable, fail closed with a generic `503` before issuing credentials or starting expensive work. Apply the identity-specific reset limit with the same generic acknowledgement as an accepted request. Source/global abuse thresholds may return `429` only independently of account existence. ADR-013 remains proposed until atomicity, contention, cleanup and provider-capacity feasibility criteria pass.

#### Alternatives considered

- **In-process counters:** rejected as the only limit because counters do not cover requests routed to another application instance and disappear on restart.
- **Redis or a managed rate-limit service:** deferred because V1 has no demonstrated load requiring another service; revisit from measured PostgreSQL contention and abuse-volume evidence.
- **Raw IP/email counters:** rejected because they retain unnecessary personal data and create disclosure risk.

#### Consequences

The database gains a short-lived security table and cleanup task but no additional infrastructure. Atomic counter updates add work to requests and may contend at high volume; establish bounded windows, cleanup, fail-closed behavior, and capacity tests before implementation. The hosting topology and provider capacity must be selected before treating this design as final. Reset completion cannot apply an account limit until a valid token identifies the user; invalid tokens receive a uniform failure after source/global admission. A database-backed outbox is proposed for durable reset/verification delivery; it adds encrypted-token and retention obligations but no queue service. Measure rate-limit and outbox behavior before accepting those designs.

### ADR-014: Use a uniform registration acknowledgement

**Status:** Accepted by owner 2026-12-02

#### Context

The previously approved discovery flow did not specify a uniform registration lifecycle. Owner approval now requires enumeration-resistant uniform acknowledgement and email verification before the first authenticated session; PRD and SPEC have been aligned.

#### Decision

Return identical `202` status and body for new, pending, and active addresses. A new address creates a pending account and verification email; an authenticated session is created only after a one-use verification token is redeemed. Do not return account-dependent session state from the initial registration request. Verification tokens expire after 24 hours. Pending accounts are automatically cleaned up after seven days. Resend is rate-limited and invalidates earlier tokens. GET does not consume a token. Email delivery implementation/provider remains a separate operational decision.

#### Alternatives considered

- **Keep immediate registration and `201`/`409`:** simpler, but reveals account existence.
- **Uniform acknowledgement without verification:** avoids response disclosure only if session creation and side effects are also indistinguishable; duplicate-account handling remains unspecified.

#### Consequences

This adds email verification and pending-account state to the previously approved discovery-era flow. The owner approved this product/API change on 2026-12-02; PRD, SPEC, API and security acceptance criteria now reflect it. Email-outbox implementation remains governed by the separate proposed ADR-015.

### ADR-015: Persist authentication email delivery in a database outbox (proposed)

**Status:** Proposed; provider and operational decisions remain open

#### Context

Password-reset acknowledgement must not reveal account existence or wait on SMTP, while an in-process asynchronous dispatcher can lose accepted messages on a process crash.

#### Decision

Commit token state and an encrypted outbox delivery payload atomically. Dispatch asynchronously with bounded retries, erase ciphertext after delivery or expiry, and alert on terminal delivery failure. Keep only a token hash in reset/verification tables; never log token material. Return a generic acknowledgement after durable enqueue, not after delivery.

#### Alternatives considered

- **In-process executor:** fewer tables and crypto operations, but no durable recovery after process failure.
- **External queue:** adds infrastructure not justified by current V1 evidence.

#### Consequences

The proposal uses PostgreSQL already in the stack, but adds outbox tables, encryption-key lifecycle, retry/cleanup operations and SMTP monitoring. SMTP provider, key custody and operational response remain undecided.

### ADR-016: Package multi-sheet SVG exports as a ZIP

**Status:** Accepted by owner 2026-12-02

#### Context

Paper and Book exports can span sheets; returning only the first SVG would violate accepted output requirements. SVG does not provide a broadly portable multipage print-document contract.

#### Decision

Return one ZIP download for every Paper/Book SVG request, containing a deterministic, physically sized SVG per sheet and a manifest with order, dimensions, units, project and revision. Use safe ASCII names `makerverse-{studio-lowercase}-{projectId-lowercase}-r{revisionVersion}-sheet-{sheetIndex:03}.svg`, beginning at `001`, and `manifest.json` with `formatVersion: 1`, `studio`, `projectId`, `revisionVersion`, `unit`, and ordered `sheets` entries (`index`, `filename`, `width`, `height`, `unit`). The archive is `makerverse-{studio-lowercase}-{projectId-lowercase}-r{revisionVersion}.zip`. Never use a user-supplied project name in archive paths. Generate and validate the complete archive before success headers.

#### Alternatives considered

- **Composite SVG:** one download, but multi-page print behavior varies by viewer.
- **Separate downloads:** standard files, but browser behavior is inconsistent and users must reconcile them.

#### Consequences

SVG requests use `application/zip` for one or many sheets. This user-visible download contract is owner-approved; implementation remains subject to the synchronous export feasibility gate.
