# MAKERVERSE V1 Architecture

## AI-only acceptance boundary

The hosted application serves a solo user per project with owner-scoped persistence and session isolation. Studio-specific domain engines and the shared platform boundary remain unchanged. The [AI-only assessment](AI_ONLY_ACCEPTANCE_REASSESSMENT.md) evaluates local software evidence and records deployment-dependent controls separately. Paper runtime activation and unapproved shared features remain gated.

## Local implementation checkpoint — 2026-12-19

The [cross-studio audit](CROSS_STUDIO_AUDIT_20261219.md) records the separate studio engines, shared owner-scoped revision boundary, and V19 Book subtype. Runtime and release gates remain governed by the owner decisions.

**Status:** Architecture review draft based on the approved V1 scope and current stack direction. No implementation is authorized by this document.
**Scope:** Hosted V1 with Paper, Book, and Brick studios. Product scope remains governed by [PRD](PRD.md), [SPEC](SPEC.md), and [Product Decisions](PRODUCT_DECISIONS.md).

## Goals and constraints

- Deliver one deployable application with clear platform and studio boundaries.
- Keep Paper, Book, and Brick rules independent while offering reusable studio contracts.
- Make server-side design outputs deterministic from one versioned project configuration.
- Keep PostgreSQL authoritative; permit invalid construction drafts to save.
- Keep initial infrastructure small: one web application, PostgreSQL, and configured email delivery.
- Preserve full V1 workflows and acceptance requirements; this design does not reduce scope.

## Proposed shape

```mermaid
flowchart LR
  User[Desktop or tablet browser]
  UI[React + TypeScript + R3F\nVite-built static app]
  App[Spring Boot modular monolith\nSame-origin REST /api/v1]
  Identity[Identity and access]
  Projects[Project and revision lifecycle]
  StudioAPI[Studio registry and contracts]
  Templates[Bundled templates and examples]
  Validation[Validation and derived-output orchestration]
  Instructions[Instruction plan contract]
  Exports[PDF / SVG / CSV generation]
  Paper[Paper domain module]
  Book[Book domain module]
  Brick[Brick domain module]
  DB[(PostgreSQL)]
  Mail[Configured reset-email delivery]
  Download[Bounded private export buffer\nthen HTTP download]

  User --> UI
  UI -->|HTTPS JSON + secure cookie| App
  App --> Identity
  App --> Projects
  Projects --> StudioAPI
  StudioAPI --> Paper
  StudioAPI --> Book
  StudioAPI --> Brick
  StudioAPI --> Templates
  StudioAPI --> Validation
  Validation --> Instructions
  Exports --> StudioAPI
  Identity --> DB
  Projects --> DB
  Brick --> DB
  Identity --> Mail
  App --> Exports
  Exports --> Download
```

Each studio is a module inside the same Java process and deployable artifact. There are no inter-service calls, message broker, cache, or independent studio databases in V1. Modules communicate through typed application interfaces and domain values, not direct access to another studio's internals.

## Build and runtime topology

Use one repository with a Vite React client (`frontend/`) and a Maven Spring Boot application (`backend/`). `npm ci` installs the locked frontend dependency graph; `npm run build` produces static assets. Maven packages those assets into the Spring Boot artifact. In production, Spring Boot serves the client and `/api/v1` from the same origin, which keeps the browser session and CSRF model simple and avoids credentialed cross-origin deployment. During development, Vite serves the client with hot reload and proxies `/api/v1` to the backend.

```mermaid
flowchart LR
  NPM[npm ci + Vite build] --> Dist[Frontend dist assets]
  Dist --> Maven[Maven package]
  Java[Java 21 source] --> Maven
  Maven --> JAR[Spring Boot executable JAR]
  JAR --> Image[Multi-stage Docker image]
  Image --> App[Application container]
  Flyway[Flyway migration step\nDDL credentials] --> DB[(PostgreSQL)]
  App -->|runtime DML credentials| DB
  App --> Mail[Mail provider]
  Compose[Docker Compose\napp + DB + email capture] -. local workflow .-> App
  Compose -.-> DB
```

Flyway versioned SQL migrations are the only schema-change path. Apply them as an explicit deployment step with a migration identity separate from the application's restricted runtime identity; the app role has no DDL privileges. Local Compose includes the application, PostgreSQL, and safe email capture. A development profile may run Vite separately; the review/release profile exercises the packaged same-origin application. No production hosting provider is selected.

## Module boundaries

| Module | Owns | May depend on |
|---|---|---|
| Identity and security | accounts, credentials, sessions, reset/verification tokens and proposed email outbox, rate-limit policy | platform persistence |
| Project platform | project lifecycle, ownership checks, revisions, concurrency, dashboard metadata | studio contracts; persistence |
| Template assistance | bundled examples/templates, bounded deterministic keyword matching | studio template descriptors |
| Validation and output orchestration | common validation envelope, derived-output coordination, export eligibility | studio contracts |
| Paper Studio | supported solids, face adjacency, net unfolding/layout, tabs, markings, paper estimates, mapped steps | common studio contracts only |
| Book Studio | imposition, signatures, page ordering, binding-specific layouts/materials/steps | common studio contracts only |
| Brick Studio | bundled catalogue, grid placements, connections, collision/disconnection, inventory, stages | common studio contracts only |
| Export | format routing, response headers, temporary generation lifecycle | studio output contracts; PDFBox for PDF |

The common platform also owns request correlation, structured application errors, configuration binding/validation, database access conventions, and operational health. Keep catalogue search, editor interactions, and derivation logic out of the project service.

The shared studio contract should describe capabilities, not attempt to unify studio algorithms. At minimum: studio identifier and configuration schema version; template listing/suggestion; configuration validation; deterministic derived output; editable canonical configuration; export formats; and capability metadata. A new studio must implement this contract without importing Paper/Book/Brick implementation packages. V1 registers only the three approved studios; future studio plans are not implied.

## Request and derivation flow

1. The browser collects edits and sends a complete studio configuration or a documented command with its expected project revision.
2. The API authenticates the session, checks project ownership, validates transport and domain constraints, and invokes the named studio module.
3. The studio returns a canonical derived result containing geometry/layout, validation findings, estimates, instruction stages, and a stable configuration fingerprint. The canonical geometric/model representation is authoritative; the browser's Three.js mesh and 2D rendering are derived views, not a competing geometry authority. Derived values are not independently editable state.
4. The project service persists a new revision transactionally and advances `currentVersion` only when the expected version matches.
5. The browser renders the server result. It may keep transient camera, selection, and unsaved input state locally, but not a competing authoritative geometry algorithm.
6. Export requests name the desired saved revision. The server reloads that immutable configuration, recomputes/validates, then generates the file. A stale or blocked revision cannot produce a misleading file.

Preview calculation may be requested before save to keep editing responsive; it is still computed by the same Java studio rules. Ordinary viewport changes (orbit, zoom, pan, selection, and visibility) are local and do not call the backend. On successful save, the API returns the accepted version and canonical result. The UI marks `Saved` only for the latest client edit acknowledged by the server. A confirmed noncommit leaves the draft unsaved and allows retry only under the documented boundary. Lost acknowledgment is Outcome unknown, with the original identity and owner-scoped recovery. [Save recovery](UX_FLOWS.md#save-validation-and-concurrency-recovery). Revisions are selected through a monotonic project version, so the database does not need a cyclic current-revision foreign key.

When a save conflicts, preserve the client draft and offer two explicit actions: reload the latest saved revision, or create a separate project copy from that draft. There is no automatic field merge. Owner-approved revision policy retains up to 365 days or 100 revisions per project, whichever limit is reached first; enforce the count cap when appending, run age cleanup daily, and never remove the current revision. Preserve exact pinned resources for every retained revision. At the cap, the oldest non-current revision is removed, so active projects may lose history younger than 365 days. Project deletion is permanent after explicit confirmation and hard-deletes project content and retained revisions. The minimum owner-scoped create/copy receipt may remain for 30 days after deletion; an owner-only operation lookup or authorized matching replay can return `410 PROJECT_ID_RETIRED` during retention. Keep the original mutation identity after an ambiguous result. A lookup 404 does not establish noncommit. Keep the fixed delivery deadline and frozen mutation intent. Hard ingress can reject a live repeat delivery, so reconcile through the API's owner-only receipt/read paths. Compact replay skips the resource guard, but expiry-dependent reads, replay and pending commits require the trusted non-regressing database eligibility boundary. [Clock authority](DATA_MODEL.md#database-clock-trust-and-commit-fence). Ambiguous outcomes retain the original ID, body and cutoff. [Copy reconciliation](API_SPECIFICATION.md#copy-reconciliation). Project deletion does not define account or backup retention.

### Project lifecycle

```mermaid
stateDiagram-v2
  [*] --> Draft: create project + initial revision
  Draft --> Draft: edit / preview / autosave checkpoint
  Draft --> Draft: save invalid or incomplete config
  Draft --> Ready: config has no blocking findings
  Ready --> Draft: edit design inputs
  Draft --> Conflict: save expectedVersion is stale
  Ready --> Conflict: save expectedVersion is stale
  Conflict --> Draft: reload latest revision
  Conflict --> Conflict: create separate project copy; source remains unchanged
  Draft --> Deleted: confirm permanent delete
  Ready --> Deleted: confirm permanent delete
  Deleted --> [*]
```

Save state (`Unsaved`, `Saving`, `Saved`, `Failed`, `Conflict`, `Outcome unknown`) is independent of construction validation (`Blocked`, `Warnings`, `Ready`). A well-formed, representable draft may save in any construction-validation state; malformed or out-of-contract requests are rejected. Opening a project always loads the latest successfully saved revision and its editable canonical input; retention never prunes that revision. A current head requires its verified editable decoder. Unexpected loss returns 503 and fences affected revision writes until typed reopen is proven. Only non-head history may reopen as archive text. Saved-input acceptance is independent of optional derivation resources. Exact raw dependencies remain protected. Derived output requires the recorded executable context and export also requires the current saved head at acceptance. See [historical readability and execution](API_SPECIFICATION.md#historical-readability-and-execution).

## Frontend and backend responsibilities

**Browser:** accessible forms, project navigation, transient editor interactions, keyboard/touch alternatives to drag, 2D diagram presentation, 3D camera and selection controls, basic input-format feedback, save status, and file download. Client-side required-field/format feedback is only an interaction aid; studio-domain validation and export eligibility come from the backend. The browser must not decide authoritative material quantities.

**Backend:** authentication and ownership enforcement, validation of all requests, canonical project configuration, all deterministic geometry/construction logic, calculations, server-side validation and warnings, revision control, template matching, instructions, and export generation. Java algorithms are pure where practical and have no Spring or database dependency.

## Geometry decisions

Paper uses deterministic parametric geometry from the supported shape inputs. The Paper engine constructs a stable face graph and generates a 2D net with panel identifiers, fold/cut edges, tabs, and instruction mapping. Geometry is represented in explicit physical units using decimal input converted to a documented internal unit; rounding happens at serialization/export boundaries. Net generation must test connectivity, overlap, usable margins, and consistency with the 3D solid. Failure blocks export and remains saveable as a draft. It does not accept arbitrary meshes or independent face editing.

Book is a 2D imposition and construction-planning domain. It does not need a 3D engine. Page side, leaf, sheet, signature, staple/hole coordinates, cover/spine allowance, and material estimates are derived from explicit configuration and documented assumptions. Binding configurations are versioned rules, not user-authored arbitrary formulas.

OD-27 permits explicit A5/A6 selections in the editor, which resolve to direct trim dimensions before calculation. Custom trim, sheet dimensions, four margins and stock thickness remain explicit. Book uses the shared project identity and revision tables with a Book-only configuration subtype. Local/disposable opt-in controls the Book endpoints. Export reads an owner-scoped current saved revision, validates fit and produces deterministic PDF or a per-physical-sheet SVG ZIP. The approved digital guide asks users to verify duplex orientation on a test sheet. The cover is a separate trimmed sheet without wrap allowance. Book remains isolated from Paper and Brick algorithms.

Brick uses integer grid coordinates and discrete rotation increments. Part definitions include footprint, height, color options, connection surfaces, and supported compatibility rules. Placement and connectivity checks are deterministic; unknown inventory is represented distinctly from zero. No physics, strength, or unrestricted commercial compatibility is claimed.

React Three Fiber/Three.js is justified for interactive Paper solids and Brick structure inspection; it is not used to calculate authoritative geometry. Paper net and Book layouts are presented as accessible 2D vectors/DOM/SVG. Each visual workspace has structured lists and keyboard-accessible numeric/menu operations for essential data and commands.

Each revision records its studio schema and derivation/rule version. Brick also records an immutable catalogue version. Template/example versions are identified in their bundled definitions. Stable face, page/folio, and placement IDs connect the canonical design to validation findings, instruction targets, and export labels. Brick placement identity is scoped to a revision, not globally unique across revision snapshots. The backend must not silently interpret an old saved configuration using changed rules. Use the [historical snapshot union](API_SPECIFICATION.md#wire-types-and-envelopes) for typed or archived reopen and [export gate order](API_SPECIFICATION.md#studio-error-precedence-and-problem-types) for unavailable heads. Keep template intent, copy pins and preview comparison on the [same transition contract](API_SPECIFICATION.md#version-and-resource-transitions).

## Validation and instructions

The shared validation envelope is studio-neutral: stable code, severity (`ERROR` or `WARNING`), message, optional target ID, and correction/limitation. Shared orchestration combines findings but does not implement studio checks. Each studio returns its own findings from pure domain rules. Blocking findings prevent affected exports; warnings remain visible and permit export. Persistence accepts incomplete, invalid, or warning-bearing drafts. Validation is rerun after an authoritative design change and again before export. Brick required quantities can still be aggregated from known placements even when construction connectivity is blocked; unknown inventory stays unknown and never blocks validation or instruction generation.

Instruction generation consumes the same canonical design and derived result as validation and exports. Its shared contract returns ordered steps with stable target IDs, action text, required parts/materials, and diagram/mark references. Paper steps target panel/edge IDs from the net; Book steps target signature, page, fold, staple/hole, and finishing marks; Brick stages reference the exact placements used in that stage and the consolidated part/color quantities. It is not a free-form generative service. Where a design is blocked, do not produce instructions that appear valid; return safe diagnostics instead.

## API and persistence overview

The [studio wire contract](API_SPECIFICATION.md#studio-apis) owns the closed registry, pin transitions and compatibility. The [data model](DATA_MODEL.md#mutation-and-replay-ordering) owns project locks, receipt reservation and consistent historical snapshots. [Resource pin lifecycle](DATA_MODEL.md#resource-pin-lifecycle) governs acceptance/materialization, reference release and reclamation. [Migration and compatibility](DATA_MODEL.md#migration-and-compatibility) owns the persistent write fence and restart sequence. [Configuration Fingerprint](CONFIGURATION_FINGERPRINT.md) owns canonical bytes. See the [remediation plan](OD_R3_OD_R4_REMEDIATION_PLAN.md) for owner, feasibility and verification gates.

The browser calls same-origin REST endpoints over HTTPS using JSON and an HttpOnly session cookie. The API is versioned under `/api/v1`. Saves use optimistic concurrency with `expectedVersion`; exports identify a saved `revisionId` and media type. Errors use one stable envelope with a machine-readable code, safe message, field errors, and trace ID. Full endpoint contracts and status codes are in [API Specification](API_SPECIFICATION.md); relational structures are in [Data Model](DATA_MODEL.md).

## Export and file lifecycle

```mermaid
sequenceDiagram
  actor User
  participant UI as React client
  participant API as Spring REST
  participant Project as Project service
  participant Studio as Studio module
  participant Export as Export module
  User->>UI: Request export for saved revision
  UI->>API: POST /projects/{id}/exports {revisionId, format}
  API->>Project: Authenticate + owner-scope revision lookup
  Project->>Studio: Re-derive with recorded rule/catalogue version
  Studio-->>Project: Derived design + validation + instructions
  Project->>Export: Block on errors; render complete bounded artifact
  Export-->>API: Bytes or controlled failure (before response headers)
  API-->>UI: Download with no-store headers and safe filename
```

PDF, SVG, and CSV are generated synchronously on demand from an immutable saved revision and the same studio result contract used by preview. Validate and generate the complete artifact into a bounded memory buffer or private transient spool before reporting success or sending success headers; only then transfer the completed file over HTTP. On failure, clean up and return an error rather than a partial file. PDFBox is the proposed PDF writer. SVG is escaped deterministic vector XML; Brick CSV follows a fixed UTF-8 schema. V1 adds no object storage, background queue, permanent export record, or public file URL. Enforce request, design, page-count, spool-size, concurrency, and generation-time limits. Paper/Book SVG uses the owner-approved ZIP contract and deterministic names/manifest in [ADR-016](ARCHITECTURE_DECISIONS.md#adr-016-package-multi-sheet-svg-exports-as-a-zip). Candidate numerical limits may be evaluated, but their exact values are not owner-validated and are not final production limits. If prototypes show synchronous work cannot support expected workloads, document the limitation and propose the smallest alternative for approval.

Multi-sheet PDF must include every sheet. SVG ZIPs must include every physical sheet exactly once, with each file represented in manifest order. Never silently return only the first sheet.

## Performance and failure behavior

V1 inputs are intentionally bounded. Keep derivation pure and separately testable; avoid caching until profiling shows need. Recompute only the requested studio result and do not persist redundant derived values. Candidate pagination, request, placement and export limits in the API specification are approved for feasibility evaluation only. Test actual approved workflows and increase restrictive candidates; final production limits require deployment-capacity evidence. Run expensive geometry/export work away from request parsing but within the same process. A timeout is an error, never a partial success. Database transaction failures leave the previous current version intact.

## Deployment and operations

Deploy one Dockerized application and one managed PostgreSQL database behind HTTPS. A reverse proxy/hosting edge terminates TLS and forwards trusted headers. One application instance is sufficient initially; externalized configuration and stateless request handling allow multiple instances later. Email reset delivery is configured externally; local Compose uses a mail-capture service, never a reset bypass. Automated backups and restore procedures are deployment requirements. Backup retention and account deletion are open decisions; permanent project deletion from the live database does not imply immediate removal from backups. No target hosting provider is selected here.

Configuration is externalized and validated at startup: required database/mail settings fail fast with named, secret-free diagnostics; optional settings have documented safe defaults. Use separate local and hosted profiles without weakening security defaults. Logs are structured JSON in hosted deployments and readable console output locally, with timestamp, severity, service version, trace ID, route, result, and duration. Use `ERROR` for failed operations, `WARN` for recoverable limits/security events, `INFO` for lifecycle/security audit events, and `DEBUG` for development diagnostics only. Never log credentials, cookies, reset tokens, request bodies, or exported content. Return a trace ID with safe API errors. Health endpoints expose liveness/readiness only and remain access-controlled at the hosting edge.

## Testing architecture

- **JUnit 5:** pure deterministic algorithm tests per studio; contract tests for `Studio` output; application tests for ownership, save/version transactions, validation, and export eligibility.
- **Frontend unit tests:** form state, save/conflict states, accessible alternatives, typed API error handling, and presentation logic. No test duplicates studio calculations.
- **Playwright:** authenticated end-to-end workflows for all three studios, save/reopen, concurrent conflict recovery, desktop/tablet viewports, keyboard-only interaction, and download contents/headers. Live browser verification is the release evidence for UI/API flows.
- **Feasibility prototypes:** Paper geometry and print-scale PDF/SVG; both Book binding/layout paths and generated output; Brick synthetic-catalog mapping. The 2026-12-10 owner-approved AI-only V1 acceptance model requires documented analytical scenarios, automated software/accessibility checks, and reproducible digital evidence rather than participant observation. Physical print, binding, component availability, and build performance remain unverified; claims dependent on them must be disclosed, restricted, or excluded. None of this authorizes production implementation or physical experiments.
- **Operational checks:** Flyway upgrade from a clean and prior schema, least-privilege runtime database access, backup/restore, email reset flow, and bounded export/cleanup behavior.

The end-to-end release matrix retains the approved scope: four Paper families and 3 examples; A5/A6/custom Book with 8–64 pages and both saddle-stitch and pamphlet-stitch plus at least 2 examples; generic Brick editing, inventory, staged PDF/CSV and at least 3 examples. These architecture choices do not waive any PRD/SPEC acceptance criterion.

These are planned checks, not executed results. No application code, migration, scaffolding, or tests were created in this architecture review.

## Important trade-offs for approval

1. **Authoritative server computation:** adds round trips but prevents the browser, saved state, and exported files from disagreeing.
2. **On-demand synchronous exports:** smallest infrastructure, but the early PDF/geometry prototype must show HTTP generation stays within practical time and memory limits.
3. **Immutable project revisions:** makes conflict detection, auditability, and reproducible exports straightforward, at the cost of more database storage; accepted age/count cleanup bounds storage, while their configured values remain open.
4. **Application-managed email/password auth:** aligns with accepted decisions and avoids a third-party identity dependency, but requires careful session/reset operations.
5. **No permanent file store:** minimizes sensitive-data retention and deployment complexity, but users must download outputs; generated exports are not available later unless regenerated.
6. **Same-origin packaged SPA:** simplifies cookies, CSRF, and deployment, but couples static-client rollout to backend packaging. A separately hosted frontend was not selected because it adds origin/CORS and release coordination without a V1 need.
7. **Flyway deployment step:** keeps DDL credentials out of the web runtime and makes schema history reviewable, but needs a migration stage before app rollout and compatible expand/contract sequencing for future rolling upgrades.

## Open architectural inputs

Resolve the approval items in [Architecture Decisions](ARCHITECTURE_DECISIONS.md) and the product unknowns linked there before implementation. Digital feasibility covers Paper unfolding and output geometry, both Book imposition paths, and Brick catalogue rules against synthetic fixtures; it does not establish physical performance or Brick product fit. The competitor analysis shows strong specialist alternatives in each studio, so no technical choice here establishes differentiation. Apply the AI-only acceptance criteria and complete separate contract, security, operational, visual, and authorization gates before production implementation. No studio scope has been removed.
