# MAKERVERSE V1 Technology Stack

**Status:** Approved technology direction reflected; library choices and runtime versions remain subject to compatibility review before implementation.

## Runtime components

| Technology | Use | Why it is needed / limit |
|---|---|---|
| React | Browser application and interactive editors | Component model fits shared navigation/forms and studio workspaces. Keep client state limited to UI and draft edits; do not add a server-rendering framework without a demonstrated requirement. |
| TypeScript | Frontend language | Typed API and discriminated studio configurations reduce mismatch across three different studio contracts. |
| Vite | Frontend development and production bundling | Fast React/TypeScript dev server and static production build. Proxy `/api/v1` in development; package build output with the backend for same-origin production. |
| React Three Fiber + Three.js | Paper/Brick 3D preview and inspection | A genuine interactive 3D view is required for Paper and Brick; R3F integrates scene rendering with React. It renders API geometry but never owns geometry generation or physical validation. Book stays 2D. |
| Java 21 | Backend runtime | Required direction; records and sealed/discriminated types can express stable domain contracts, with mature testing and deployment support. |
| Spring Boot + Spring MVC | REST application and HTTP runtime | Provides the agreed Java service framework, dependency injection, HTTP routing, configuration, and production packaging. Use MVC; reactive stack is unnecessary for bounded synchronous V1 work. |
| Spring Security | Authentication, authorization, CSRF, session integration | Required for route security, CSRF enforcement, security headers, and password encoder interfaces. Use the approved application-managed opaque-cookie session design backed by `auth_session`; implement a narrow JDBC session adapter and do not enable an independent form-login, remember-me, or `JSESSIONID` path. Calibrate Argon2id against hosting memory and authentication concurrency. |
| Bouncy Castle provider | Argon2id support if Spring Security's `Argon2PasswordEncoder` is selected | Conditional proposed dependency: Spring Security's current encoder requires it. Pin and review its version if selected; an alternative maintained Argon2id provider requires security and compatibility review. |
| Jakarta Bean Validation | Transport validation | Declarative field/range checks at API boundary; domain algorithms still validate independently. |
| PostgreSQL | Primary persistent store | Required relational source of truth for accounts, sessions, reset/verification tokens, proposed transactional auth-email outbox, shared rate-limit buckets, projects, immutable revisions, catalogue and placements. Use foreign keys, checks, transactions, least-privilege database roles, and owner-scoped queries. No Supabase or RLS. |
| Flyway | Database schema lifecycle | Versioned SQL migrations provide a reviewable schema history and controlled deployment ordering. Run with a DDL identity separate from the restricted runtime application identity. |
| Spring JDBC / JDBC template (preferred over ORM) | Data access | Explicit aggregate/revision transactions, owner-scoped project queries, custom session persistence, and atomic PostgreSQL rate-limit counters suit the normalized schema. Use prepared statements, narrow row mappers, and transactions. Do not add JPA/Hibernate unless implementation proves mapping materially reduces complexity. |
| PostgreSQL JDBC driver | Java/PostgreSQL connectivity | Required boundary driver; use supported driver compatible with pinned Java and PostgreSQL versions. |
| Apache PDFBox | Server-generated PDF exports | Covers PDF page/layout drawing for paper/book templates and staged brick instructions without sending source configuration to a third-party service. Keep a thin export adapter so licensing/version changes are isolated. |
| Java standard XML/IO APIs | SVG and CSV export plus ZIP packaging for multi-sheet downloads | Small deterministic vector, tabular and archive outputs do not justify a generation service or extra library. Ensure safe escaping and correct encodings. |
| JUnit 5 | Backend unit and integration tests | Required test direction; use pure algorithm tests plus API/persistence behavior tests. |
| Frontend unit test framework (selection open) | React component and utility tests | Required direction; select one maintained framework during implementation. Keep it separate from browser acceptance tests. |
| Playwright | Live browser end-to-end verification | Required for real desktop/tablet workflows, auth/project persistence, editor operations, and export download checks. |
| Docker + Docker Compose for local development | Reproducible app/database/mail-capture environment | Required packaging direction and local development. Compose can run app, PostgreSQL, and safe email capture; production orchestration remains hosting-specific. |
| Maven | Java build and dependency management | Builds the Spring Boot application, runs Java verification, and packages Vite output in the deployable artifact. Pin dependency and plugin versions through a reviewed dependency-management/BOM approach. Use one backend artifact with package boundaries unless team/module evidence justifies more Maven modules. |
| npm | Frontend dependency and script management | Provides a locked dependency graph and repeatable Vite build. Commit the lockfile; use `npm ci` in reproducible builds. |

## Build and packaging

Use separate `frontend/` and `backend/` source roots in one repository. Production image build stages install Node dependencies from the lockfile, run the Vite build, package the assets with the Java 21 Maven build, and produce a minimal JRE runtime image. The Spring Boot app serves both the SPA and versioned API from one origin. Local Docker Compose runs PostgreSQL, the app, and an email-capture service; the developer profile can run Vite separately and proxy API requests. Flyway runs as an explicit migration stage with DDL credentials, not automatically with the application's runtime database account.

## Explicitly not selected

- No microservices, Kubernetes, message broker, Redis, search cluster, object storage, separate identity provider, paid AI service, or external parts catalogue for V1.
- No JPA by default, no frontend geometry library for authoritative design calculations, and no general-purpose 3D CAD engine.
- No extra state-management library until React-local/module state and a typed API client prove inadequate.
- No permanent generated-file storage unless prototype evidence or an approved recovery requirement changes the export decision.
- No automatic revision merge engine; conflict recovery reloads the latest state or creates a separate project copy from the retained local draft.
- No Supabase, RLS, Stripe, billing, third-party identity provider, JWT browser token, Redis rate-limit service, or user file-upload path.

## Security and verification baseline

Run the React application and `/api/v1` on one production origin; production sends no cross-origin CORS grants. Vite proxies API calls in development. Terminate TLS at the selected trusted edge, trust forwarded headers only from that edge, and issue host-only Secure cookies. Configure Spring Security for the explicit custom session/CSRF contract rather than enabling its unrelated default login/session flows. Use strict request schemas, Jakarta Bean Validation for transport fields, and studio domain validation for authoritative rules. Preserve RFC 9457 `application/problem+json` errors without stack or SQL details.

Use JUnit for password/session/CSRF/authorization/rate-limit/outbox service and repository behavior, frontend unit tests for safe rendering and account-bound draft recovery, and Playwright against the packaged same-origin deployment for registration verification, login, reset, project ownership, logout, exports, and desktop/tablet workflows. Map release security checks to the owner-approved OWASP ASVS 5.0.0 Level 1 application-wide plus targeted Level 2 auth/session/access-control/cryptography/API checks; make no compliance claim without verification evidence. Dependency scanning, license review, a software bill of materials, and minimal non-root container checks belong in release verification. See [Security Design](SECURITY_DESIGN.md).

## Dependency policy

Keep the direct dependency set small. Record license, maintenance status, vulnerability posture, and supported runtime for each added library, including Bouncy Castle. Pin dependencies and generate a software bill of materials as part of implementation/release planning. Do not embed vendor credentials or secrets in source; inject database, SMTP, CSRF encryption, rate-limit HMAC, and proposed outbox encryption keys from the selected hosting secret facility. Use standard Java cryptography APIs for authenticated encryption unless implementation evidence justifies a reviewed library. Update version pins through reviewed changes and rerun unit and browser acceptance checks.

Revision retention is an application maintenance responsibility, not a new infrastructure service: use a configurable age window and per-project revision cap, preserve the latest revision, and delete old revision aggregates in bounded cleanup batches. Project deletion is a confirmed hard delete in live application data. Account deletion, backup retention, and cleanup propagation remain separate unresolved operational decisions.

## Approved security configurations and remaining technical choices

The owner approved identical `202` registration acknowledgement for new, pending and already-active addresses; new accounts verify email before session creation. Verification tokens expire after 24 hours, pending accounts are automatically cleaned up after seven days, and resend is rate-limited. The API and security designs document this lifecycle.

Argon2id remains required. The owner approved the 19 MiB / 2 iteration / parallelism 1 floor and password bounds of 15–128 Unicode code points, at most 1,024 UTF-8 bytes. Do not trim, normalize or truncate; reject malformed Unicode and enforce the same exact code-point and UTF-8 byte policy on every password path. Select provider and final Argon2id cost by deployment benchmarking. Session policy is owner-approved at 60 minutes idle, 24 hours absolute, cross-device concurrent sessions, 256-bit session/CSRF token entropy, and 30-minute pre-authentication/reset token lifetimes. The browser cookie is non-persistent and server deadlines are authoritative.

The custom Spring Security boundary is a proposed `SecurityContextRepository` or equivalent that resolves and validates the opaque JDBC session for each request without using `HttpSession` or issuing `JSESSIONID`. The integration must pass session fixation, cross-instance persistence, CSRF rotation, concurrency, expiry and revocation feasibility checks. A transactional PostgreSQL outbox remains proposed for durable reset/verification delivery; the owner has not approved its implementation/provider/operations. These are design decisions, not implemented behavior.

## Research basis

The Vite, Flyway, Spring Boot packaging/migration, and React Three Fiber roles were checked against current official documentation through Context7: [Vite docs](https://vite.dev/), [Flyway docs](https://documentation.red-gate.com/flyway), [Spring Boot docs](https://docs.spring.io/spring-boot/), [React Three Fiber docs](https://r3f.docs.pmnd.rs/). The React, Three.js, and PDFBox roles are also documented in [React](https://react.dev/), [Three.js](https://threejs.org/docs/), and [PDFBox](https://pdfbox.apache.org/). No API-specific implementation code is specified here.
