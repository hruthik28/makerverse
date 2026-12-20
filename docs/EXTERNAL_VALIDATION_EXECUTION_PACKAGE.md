# External Validation Execution Package

> **Superseded for execution by the owner's AI-only delivery constraint (2026-12-10):** This package and its linked role assignments are preserved as historical preparation records only. Do not dispatch them, appoint external authors/checkers/reviewers, recruit participants, or use them to imply that those roles are active. Automated AI-assisted checks may supplement repository evidence but cannot be described as independent human review, legal approval, physical evidence, or participant validation. Binding physical and actual-user requirements remain unsatisfied; Phase 7 remains NOT READY and unauthorized.

**Status:** External execution planning; no review, experiment, participant session, or physical authorization is claimed. Disposable T08–T10 feasibility tools were explicitly approved on 2026-12-06; independent output comparisons remain blocked until expected references are prepared and frozen.  
**Authority:** Current PRD, approved V1 scope, owner decision register, security design, feasibility plan/runsheets and release criteria. Preserve full V1 scope, Paper → Book → Brick, and the 28-day / 65–85-hour readiness baseline.  
**Phase boundary:** Do not start Phase 7, OR-08 implementation, production feature work, or release. This handoff does not itself authorize work. The owner separately approved disposable T08–T10 feasibility tooling only, as recorded in [OWNER_DECISIONS_REQUIRED.md](OWNER_DECISIONS_REQUIRED.md). Physical experiments and production work remain unauthorized.

Ready-to-send, unsent role-specific drafts are in [PHASE_7_EXTERNAL_OUTREACH_DRAFTS.md](PHASE_7_EXTERNAL_OUTREACH_DRAFTS.md). All returns use [EXTERNAL_EVIDENCE_INTAKE_PROCEDURE.md](EXTERNAL_EVIDENCE_INTAKE_PROCEDURE.md) and the assignment/intake register in [PHASE_7_MOBILIZATION_PLAN.md](PHASE_7_MOBILIZATION_PLAN.md). Codex has not contacted candidates and no appointments are recorded.

This document is the execution index and handoff. Existing normative acceptance criteria remain in [FEASIBILITY_PLAN.md](FEASIBILITY_PLAN.md), [STUDIO_FEASIBILITY_READINESS.md](STUDIO_FEASIBILITY_READINESS.md), [FEASIBILITY_EVIDENCE_RUNSHEETS.md](FEASIBILITY_EVIDENCE_RUNSHEETS.md), [DIFFERENTIATION_HYPOTHESES.md](DIFFERENTIATION_HYPOTHESES.md), [SECURITY_DESIGN.md](SECURITY_DESIGN.md), and [RELEASE_CRITERIA.md](RELEASE_CRITERIA.md). If this index and a governing requirement differ, the governing requirement wins; record the conflict before running and do not improvise a threshold.

## 1. People and decision rights

| Role | Required qualification / responsibility | Must not do |
|---|---|---|
| Independent security reviewer | Experienced application security reviewer with demonstrable web/API security practice, OWASP ASVS assessment experience, and familiarity with Java/Spring, PostgreSQL, session security, and owner-scoped data. Disclose identity, employer/relationship, prior work on MAKERVERSE, and conflicts. Must not have authored the reviewed implementation or Milestones 6.26/6.28/6.30/6.32/6.34/6.36/6.38 or the relevant correction work. | Claim independence from a role label alone; claim penetration testing from static review; make an approval decision for OR-08 or OR-09. |
| Security test operator | Runs only explicitly scoped tests in isolated local/test environments; supplies exact commands, versions, logs, and cleanup evidence. | Use production accounts/data or secrets; expand into destructive testing. |
| Independent calculation/reference author | Produces expected geometry, imposition, part/BOM/stage calculations before seeing product output; provides method, inputs, version/date, and independently checkable result. | Derive expected values from the implementation being assessed. |
| Feasibility operator | Runs the frozen case set, records environment, measurements, output hashes, failures, deviations, and artifacts. | Edit thresholds or omit failing cases after observing results. |
| Physical build observer | Records assembly/binding/build steps and critical errors; should not be the sole designer/operator of the tested instructions. | Convert a successful digital output into a physical pass without construction evidence. |
| Participant facilitator/observer | Screens target users, obtains consent, gives fixed scripts without coaching, records behavior separately from opinion. | Count team/product authors as target users or invent missing observations. |
| Participants | Meet the task-specific experience/use criteria in `DIFFERENTIATION_HYPOTHESES.md`; consent to the agreed data collection. | Be represented by synthetic personas or staff proxies. |
| Owner | Reviews the concrete visual-reference package and records Approve / Request changes / Defer; decides any owner-controlled policy or threshold. | Treat attendance or silence as approval. |
| Release/evidence integrator | Checks completeness, provenance, hashes, criterion mapping, deviations, and gate consequences; Codex can perform this role after evidence is returned. | Rewrite raw evidence or upgrade an inconclusive result to a pass. |

Record each human's role, name or controlled identifier, qualification basis, organization/relationship, independence statement, and date in access-controlled evidence. The shared report may use reviewer/participant codes. Git has no commit history; reviewer authorship cannot be authenticated by repository history alone.

## 2. Independent security review package

### Review scope

Review the current source and contracts as they exist; explicitly record absent features as **not implemented / not testable**, never as passing controls.

**Current baseline boundary:** the Milestone 6.46 application implements the shared foundation and health endpoint; production authentication/session controls, owner-scoped project/revision APIs, recovery/cursor endpoints, and studio workflows are absent. The reviewer can inspect existing configuration, PostgreSQL privilege/migration controls, request tracing, exception handling and browser prototype boundaries, but must list absent production controls as open requirements. Re-review those controls after their separately authorized implementation; this package does not authorize that implementation. The internal static triage performed during preparation is not a substitute for the qualified independent reviewer described here.

- Requirements: `AGENTS.md`; `SECURITY_DESIGN.md`; `API_SPECIFICATION.md`; `DATA_MODEL.md`; `ARCHITECTURE.md`; `RELEASE_CRITERIA.md`; accepted ADRs; current OR-01–OR-09 decision records; recovery/cursor contracts and fixture catalogue.
- Backend: `backend/src/main/**`, `backend/src/test/**`, `backend/pom.xml`, migration SQL, Dockerfile, `backend/.dockerignore`.
- Infrastructure: `compose.yaml`, role-bootstrap/reconciliation scripts, health checks, service bindings, environment-variable flow and image configuration.
- Frontend/browser: `frontend/src/**`, API clients, route guards or absence thereof, error rendering, test configuration and `frontend/scripts/test-e2e.ps1`.
- Evidence/configuration: dependency manifests/lockfiles, test reports, SBOM if present, secret-handling paths, logging, test lifecycle, and relevant launch/deployment docs.

### Required review scenarios and evidence

For each applicable scenario, provide source locations or a reproducible non-destructive test, observed result, impact, and disposition. Mark non-applicable only with a reason.

| ID | Scenario | Evidence expected |
|---|---|---|
| SEC-01 | Authentication/account lifecycle and enumeration parity | Current endpoint/control inventory; negative/positive tests if implemented. Presently production auth is absent, so record as an open implementation gate. |
| SEC-02 | Authorization and owner/project isolation | Route-to-owner-check matrix; same-owner and cross-owner cases for every implemented resource route; masked not-found evidence where required. |
| SEC-03 | Session, CSRF, Origin, reset/verification, logout/revocation | Threat/control matrix and live tests only for implemented paths; list missing controls without inferred success. |
| SEC-04 | Input validation, JSON types, size/depth bounds, output escaping | Boundary test results, code-path references, exact error response, and side-effect assertions. |
| SEC-05 | SQL/persistence, transaction rollback, migration, and least privilege | Prepared-query review; PostgreSQL runtime-role grants; FK/constraint/rollback/migration logs. Milestone 6.46 DB tests are baseline evidence, not independent review. |
| SEC-06 | Error handling, logs, correlation and disclosure | Client response samples and captured redacted logs proving no secrets, SQL, stack details, or foreign resource data leak. |
| SEC-07 | Secrets, keys, configuration, dependency/container supply chain | Secret-flow diagram, image/build-context review, dependency/SBOM findings, base-image and runtime identity checks. |
| SEC-08 | Cursor/recovery security boundary | Contract-level review of resource binding, owner scope, expiry, replay and response masking; note production endpoints/cryptographic activation absent if still so. |
| SEC-09 | Browser/deployment controls | Same-origin/CSP/security-header/CSRF/HTTPS/trusted-proxy review; test only configured local behavior and clearly separate production deployment gaps. |
| SEC-10 | Abuse and resource exhaustion | Threat model and bounded request/export/rate-limit test plan; run load/DoS-like cases only under isolated approved limits. Record OR-07-dependent caps as pending, not selected. |

### Review modes and evidence level

1. **Static review:** source, configuration, dependency, and contract inspection. Deliver reviewed file/revision hashes, checklist, findings, and explicit untested items. It does not establish runtime behavior.
2. **Runtime security testing:** non-destructive tests against a named isolated build/environment, with exact tool versions, commands, test accounts, logs, and cleanup record. It does not by itself constitute penetration testing.
3. **Penetration test:** separately scoped, authorized adversarial assessment by a qualified independent tester, with written target boundaries/rules of engagement, testing window, source/network limits, data-handling terms, and signed report. None has been performed or authorized by this package.

### Finding format and severity

Each finding: `SEC-FINDING-ID`; severity **Critical / High / Medium / Low / Informational**; affected asset and source location; requirement/control; preconditions; reproducible steps/evidence; exploitability; confidentiality/integrity/availability and user impact; scope/affected versions; recommended remediation; regression test expectation; owner; disposition (**Open / Fixed pending verification / Accepted risk by authorized owner / Not applicable with rationale**); verification evidence and date. Reviewer assigns severity and explains rationale; do not convert it mechanically to a release status. Any unresolved Critical/High finding blocks the affected gate; lower findings are triaged against the governing release criterion by the owner. No finding is closed on a code change alone without re-review/test evidence.

**Return package:** reviewer identity and qualifications; independence/conflict statement; scope exclusions; reviewed revision/hash list; mode(s) performed; SEC-01–10 applicability/results; findings register; raw sanitized evidence; executive conclusion; residual risk and required owner decisions. OR-08 remains pending until the designated independent review and required owner review are actually recorded.

## 3. Physical feasibility execution sequence

### Shared run setup

Before each studio run, the operator and independent reference author freeze a protocol version and case manifest. Record the source/fixture IDs and hashes, exact prototype/build revision, tools and versions, OS/hardware, units/precision, candidate vs approved bounds, materials, environment, repeats, and operator/reviewer. Preserve raw files, commands/logs, output hashes, photographs/video where consented, measurements, all failures, and reruns. Use a separate copy of [FEASIBILITY_EVIDENCE_RUNSHEETS.md](FEASIBILITY_EVIDENCE_RUNSHEETS.md) per run. The runsheet is blank evidence capture, not a result.

The isolated T08–T10 disposable prototypes now exist and produce candidate comparison artifacts; see [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). They are not production studio algorithms, and their own outputs are not ground truth. Independent reference comparison remains blocked until references are independently authored, checked, frozen, and hashed. Physical experiments remain unauthorized and unperformed.

### Paper — F-01 (first)

**People/materials:** geometry reference author; feasibility operator; independent reviewer; print operator/build observer; ruler or calibrated caliper; printer with scale control; approved paper/stock and adhesives; scissors/knife and cutting mat; fold/glue tools; safe workspace; camera. Confirm final materials and print tolerances before testing; ±1% print scale is the current candidate criterion, not an owner-approved relaxation.

**Freeze inputs:** Cuboid, Triangular Prism, Square Pyramid, Cube; two valid configurations per family (eight total) with domain-valid and supported boundary cases only once exact tuples/units/bounds are settled. Add degenerate, overlap/self-intersection, disconnected/unfoldable, over-printable-area, malformed unit/precision, and missing/ambiguous tab cases. Do not invent unresolved geometry/domain values: mark those cases blocked until their inputs are approved.

| Case | Action | Expected evidence / pass rule |
|---|---|---|
| PAP-GEO-01 | Independently enumerate faces, edges, vertices, dimensions and adjacency for each of eight valid cases; compare candidate output. | Each required face appears exactly once; dimensions/topology/adjacency match the independent table. Retain calculations and comparison. |
| PAP-NET-02 | Verify each net's fold-edge graph and connectedness; flatten/reconstruct the face adjacency; check orientation and edge pairing. | One connected net; every required adjacency is represented exactly once; reconstruction closes with no unmatched edge. Freeze geometry tolerance before run. |
| PAP-TAB-03 | Check tab presence, target panel, edge assignment, cut/fold separation, collisions and print-safe area. Repeat whole-panel transforms only if allowed by candidate rule. | Every glue tab maps to its intended edge/face; no tab obscures fold/cut/label or leaves printable bounds. Unspecified clearance threshold is recorded as unresolved, not guessed. |
| PAP-NEG-04 | Submit degenerate, invalid overlap/self-intersection, disconnected net, out-of-bounds and unprintable cases. | Each invalid case is rejected with the specified finding; no partial file/build is presented as success. Record exact error and state effects. |
| PAP-DET-05 | Generate each frozen valid input at least twice. | Geometry, labels, instructions, sheets and fingerprints are deterministic for identical input/version; compare exact manifests and hashes. |
| PAP-EXP-06 | Export single/multi-sheet PDF and SVG ZIP; inspect every sheet, IDs, marks, scale, ZIP manifest and page order. | Every required sheet exists once; vectors/marks map to reference; complete artifacts only; archive contents and manifest agree. |
| PAP-PRINT-07 | Print reference/check dimension at 100% with “fit to page” disabled; measure each named dimension and record signed percentage error. | Candidate ±1% scale gate met unless explicitly superseded by an approved threshold; printer/driver/settings and raw measurement are retained. |
| PAP-BUILD-08 | Physically assemble at least one model per family from generated instructions; observer records cuts, folds, adhesive joins, assistance, rework and critical errors. | Four builds complete with no critical geometry or instruction-mapping failure; photo sequence and deviation log retained. |

Paper technical pass requires all eight valid configurations, all required negatives, repeatability, export completeness, candidate print criteria and four builds. No family may be dropped. The separate Paper participant threshold is in Section 5.

### Book — F-02 (after Paper gate)

**People/materials:** independent imposition calculator; operator; reviewer; print operator/bookbinder observer; printer and scale control; approved paper/cover stock; bone folder, ruler/caliper, awl/template, thread/needle for pamphlet stitch, stapler/staples for saddle stitch, cutting tools and camera. Freeze trim/stock/profile assumptions, signature capacity, marks, thread/staple, fold, and any custom-size inputs before comparison.

**Case set:** for each approved binding/profile cover every page count 8, 12, …, 64 (15 values per profile); include signature-capacity edges, explicit blank placement, trim/stock examples, boundary margins, custom dimensions when supported, invalid page counts and impossible marks. Calculate expected page-to-side/sheet/signature order, blanks, cover/spine, marks and materials independently before running outputs.

| Case | Action | Expected evidence / pass rule |
|---|---|---|
| BOOK-REF-01 | Compute independent imposition matrices for every valid count for both binding styles/profiles. | Each source page appears exactly once; inserted blanks are explicit and only where required; signature/sheet counts and cover/spine match assumptions. |
| BOOK-SADDLE-02 | Compare every saddle-stitch output, staple marks, fold/trim boundaries, page order and materials; physically construct at least one. | Correct saddle sequence/marks/materials; no critical page-order, mark, or instruction error. Preserve full-size print and completed bound sample evidence. |
| BOOK-PAMPHLET-03 | Compare every pamphlet-stitch output, sewing path/hole positions, fold/trim and materials; physically sew at least one. | Correct pamphlet page order and sewing path/hole positions; no critical planning/build error. Preserve full-size output and completed sample evidence. |
| BOOK-BOUND-04 | Exercise page-count/signature boundaries, blanks, unsupported stock/trim, invalid marks and custom-size limits. | Valid boundary cases match reference; invalid cases reject safely; no partial export or side effect. |
| BOOK-EXP-05 | Inspect PDF and SVG ZIP sheets/manifests at every frozen profile boundary. | All expected sheets, marks, blanks, page labels and manifest entries present once and in order. |
| BOOK-PRINT-06 | Print at 100%, record check dimensions, scale and trim/fold measurements. | Candidate ±1% scale criterion and frozen pre-run mark tolerances met; otherwise gate stays open. |

Book technical pass requires both styles independently passing; one cannot waive the other. Freeze the independent reference workbook/calculation and checksum before product comparison. The separate participant threshold is in Section 5.

### Brick — F-03 (after Book gate)

**People/materials:** catalogue/data steward; independent placement/BOM reference author; operator; reviewer; target-audience facilitator for separate study; generic components matching the frozen unbranded catalogue, grid mat/ruler/caliper, bins, labels and camera. No commercial brand compatibility claim. Select and version the candidate catalogue with dimensions, connection classes, colors, supported rotations, inventory source, scale and mapping rules before running.

**Examples:** required house plus two distinct V1 demonstration structures selected from the PRD-approved examples; record IDs and freeze their placements. Include valid simple and multi-stage arrangements; every candidate part, color, rotation and connection class; unsupported part/reference; out-of-grid placement; collision; disconnected section; duplicate/removed/moved placement; exact-zero inventory and unentered/unknown inventory.

| Case | Action | Expected evidence / pass rule |
|---|---|---|
| BRK-CAT-01 | Resolve every placement in each of three examples against frozen generic catalogue IDs, dimensions, colors and orientations. | All valid placements resolve; any unsupported requirement is documented and blocks scope rather than silently substituted. |
| BRK-GRID-02 | Place, snap, move, rotate, stack and remove examples across grid boundaries and every supported orientation. | Deterministic coordinates/orientation; repeat run identical; no silent drift or identity duplication. |
| BRK-CONN-03 | Exercise supported connections, collision, disconnected components and invalid connection classes. | Valid connectivity matches independent graph; required collision/disconnected/unsupported conditions are reported. |
| BRK-INV-04 | Compare independent BOM counts for valid and blocked builds; separately set inventory to known zero and not entered. | Required part/color quantities always reconcile; unknown inventory is not treated as zero; blocked design still reports required quantities. |
| BRK-STAGE-05 | Partition each valid example into construction stages, including ordering dependencies. | Every placement assigned exactly once; no missing/duplicate placement; stable stage order and diagrams. |
| BRK-OUT-06 | Compare staged PDF and CSV rows against placements, BOM and stage oracle. | All IDs, counts, stages, labels and order match; no unsupported commercial references. |
| BRK-NEG-07 | Submit out-of-grid, collision, disconnection, unknown catalogue ID and impossible rotation cases. | Exact documented error/result; no misleading complete build/export. |

Brick pass requires all three examples, all supported classes, negatives, independent counts, stable stages and matching PDF/CSV. The separate participant test must map generic parts to real available supplies; verbal plausibility alone fails that check.

### Shared workload F-05

For each studio only after its relevant prototype/output exists, use a representative and worst-case export plus candidate limit−1, limit, and limit+1 cases. Include malformed/oversized input, concurrency, cancellation, timeout, process restart, cleanup, PDF and SVG ZIP for Paper/Book, staged PDF and CSV for Brick. Record encoded/decoded bytes, depth, token lengths, arrays, archive entries/bytes, elapsed time, peak RSS, temporary/spool use, output completeness, state mutation and cleanup. Candidate limits remain proposed until evidence and required owner review. Any exceedance/rejection must be bounded, deterministic, without partial success or cross-request leakage. Link each run to the relevant API admission profile and F-05 acceptance criteria.

## 4. Participant validation

### Recruitment and consent

- Paper: eight beginner/casual papercraft makers; screen for recent making/printing experience; exclude product authors/team members.
- Book: eight beginner/casual bookbinders or zine makers; screen for actual notebook/zine planning or binding activity. Each participant performs both binding tasks in counterbalanced order.
- Brick: eight educators/makerspace facilitators or other single predeclared target audience who actually plan/teach physical construction and can map generic components to real supplies. Select one audience before recruitment; do not blend incompatible segments to reach n=8.
- Cross-studio: 8–12 people who personally completed tasks in at least two crafts during the prior year. Keep multi-craft evidence separate from studio-specific cohorts.

Obtain informed consent before recording. Use coded IDs and approved retention/access controls. No names, contact details, or sensitive raw recordings in shared reports. If recruitment/consent criteria cannot be met, stop and record “not run”; do not substitute colleagues or hypothetical users.

**Privacy/consent prerequisite:** the current repository contains a session-record template but no approved participant information sheet, consent instrument, withdrawal/contact procedure, recording-specific consent text, data-retention/deletion schedule, access-control owner, or incident procedure. A research lead and the person responsible for research privacy must prepare and approve those materials and define contact-data separation before inviting participants or collecting identifiable/recorded data. Until that is in place, screening/task materials may be prepared, but recruitment contact, recording, and participant sessions are **BLOCKED**. Do not treat the template’s consent checkbox as consent or a policy.

### Fixed task scripts

Use the same task brief and inputs for Makerverse and comparator, counterbalance order where practical, and do not train one condition more. Facilitator may repeat the prompt but not solve the task.

1. **Paper:** “Using this supplied shape brief, create a printable model from the assigned family. Prepare it for printing and build it using the provided instructions.” Assign the four families across participants; capture completion, measured dimension, critical face/tab/instruction errors, time, help and rework. Compare to the preselected existing template/Pepakura or documented manual workflow.
2. **Book:** “Plan a notebook from this fixed page-count, trim, stock, and binding brief. Produce page order, sheets/blanks, marks, materials and steps, then construct the assigned sample.” Each participant completes saddle-stitch and pamphlet-stitch tasks; use the same prepared source PDF for the imposition comparison and separately record extra planning Makerverse addresses beyond the comparator.
3. **Brick:** “Plan this small generic house/wall from the supplied unbranded parts and your available inventory. Produce stages and a parts list, then show which actual pieces or bins satisfy each required quantity.” Record direct physical mapping; do not accept verbal-only mapping.
4. **Cross-studio:** “Complete a short task in each of your two familiar crafts, then continue/reopen a shared project or context and compare with your current separate workflows.” Record observed reuse/context benefit, navigation errors, switching costs, preference and named recurring task.

### Measurements, thresholds, and reporting

Capture completion (unassisted/assisted/failed), active time, critical/recoverable errors, help/interventions, rework, corrections, physical evidence, comparator, preference and verbatim rationale only if consented. Predefine critical errors per task; use existing prospective thresholds in `DIFFERENTIATION_HYPOTHESES.md`: Paper at least 6/8 successful with no critical instruction-induced error; Book at least 6/8 for each binding and at least 5/8 prefer with concrete advantage; Brick at least 6/8 complete and ≥90% required quantity mapping plus at least 5/8 named reuse preference; cross-studio at least two-thirds prefer a repeatable workflow and at least half demonstrate concrete shared-context value. These are formative proposed gates, not population estimates or a license to alter approved scope.

For each session return the completed participant session record in [FEASIBILITY_EVIDENCE_RUNSHEETS.md](FEASIBILITY_EVIDENCE_RUNSHEETS.md), consent status (not consent artifact), task/build IDs, final artifact hashes, observer notes, deviations, outcome denominator, and follow-up. For each observed issue assign an ID and record task/step, expected vs observed behavior, critical/recoverable classification, user impact, evidence pointer, recurrence across participants, suspected cause (clearly marked hypothesis), and linked retest. Aggregate medians/ranges and numerator/denominator; show every negative and missing datum. Keep technical, physical and participant evidence distinct.

## 5. Owner visual-reference review

### Package to prepare for the owner

Before scheduling, freeze one candidate package ID and hash containing:

- Current [PRD](PRD.md) approved scope and named user workflows.
- [UX flows](UX_FLOWS.md) and [screen specifications](SCREEN_SPECIFICATIONS.md) with screen/state IDs.
- The exact screen inventory: A1–A6 account screens; P1–P2 project screens; W1–W7 starter/workspace/materials/validation/instructions/export/conflict screens; shared frame and destructive-action confirmation. Mark a screen absent when no concrete screen exists rather than creating a fictitious capture.
- Current standalone prototype build identifier and route list; clearly label prototype-only behavior.
- Captures at required desktop/tablet viewports for each available screen, with empty/loading/error/success states where the prototype supports them. For unsupported production states, label “not implemented”; do not fabricate screenshots.
- A reference-to-acceptance map covering navigation, labeling, information hierarchy, visual hierarchy, keyboard/contrast observations and unresolved design decisions; separate visual review from accessibility conformance.

**Existing capture inventory (limited prototype evidence; only the frozen package scope is approved):** `frontend/test-results/visual/` contains seven captures pinned in MVR-VIS-01 v1.0. Their SHA-256 values are recorded here: `dashboard-desktop.png` `A9ABAD470B2DC481F9F2D8B0A5668CCE0B06A5D77611940E5DCE6697146AC456`; `dashboard-small.png` `38655650602B4C24AA1571A234EBB2223CEFCD4BB15607BBF09F849E7DF8F645`; `create-project-small.png` `D1BD48AD47881830F62021563D6B070EF8FB01CB9BE9A7AC8392E9885993CAEB`; `paper-workspace-desktop.png` `64DC9D52047EF046D8C19F6A50FF8F6AE8291C3D58DAF863E1B021D52DE9A0ED`; `book-workspace-desktop.png` `BE4DE91A5106D52A67D1E6822D4AA0560A0FCD733F52A57C6B4D466A6D32D5C1`; `brick-workspace-tablet.png` `2197B3CB3057CE74E385C972F2CF64E98B20C84BBB664A0D2A8D25EDF9260066`; `brick-workspace-small.png` `1B06DA89291C41A5F21CE6C36114F3089C30E7542376DE33A65FDB4D317D9EE2`. Capture metadata identifies viewport classes; there is no complete state-by-state A1–A6/P1–P2/W1–W7 capture set or annotated acceptance map. The owner approved only these seven captures and their documented states in MVR-VIS-01 v1.0; see the [dated disposition](OWNER_VISUAL_REFERENCE_DISPOSITION_MVR-VIS-01_V1.0.md) and [manifest](OWNER_VISUAL_REFERENCE_PACKAGE_MANIFEST.txt). Missing screens/states remain unapproved; do not extend the limited disposition by inference.

For any future expanded package, the owner reviews the exact artifact version/hash against the approved PRD and screen specifications for workflow coverage, hierarchy/focus, labels and terminology, visual consistency, state coverage, viewport behavior, prototype-vs-production truthfulness, and listed unresolved inputs. Record annotated findings by screen/state/viewport and issue ID. The owner records **Approve / Request changes / Defer**, date, conditions and rationale using the owner visual-reference record in [FEASIBILITY_EVIDENCE_RUNSHEETS.md](FEASIBILITY_EVIDENCE_RUNSHEETS.md). The existing approval is limited to MVR-VIS-01 v1.0's seven documented captures. Approval does not extend to missing screens/states, detailed API contracts, implementation, accessibility certification, feasibility or release. Change requests need an owner-approved disposition before replacing the reviewed reference.

## 6. Sequence and parallel work

| Work | Can proceed in parallel? | Dependency / gate |
|---|---|---|
| Independent security review of existing contracts/source; artifact inventory; security-reviewer qualification and conflict check | Yes, parallel with feasibility reference preparation and participant recruitment preparation | Reviewer must be independent; runtime checks only in scoped isolated environment. Missing implementations are recorded as gaps. |
| Independent geometry/reference calculations and Paper fixture preparation | Yes, parallel with security review | Freeze assumptions and approved inputs before comparison. |
| Paper F-01 technical/output/physical run | First studio gate | Complete all Paper criteria before Book F-02 starts. |
| Book reference preparation | Can overlap late Paper evidence preparation | Do not execute Book product comparison/build gate until Paper gate closes, preserving mandatory sequence. |
| Book F-02 run | After Paper gate | Both binding styles must pass independently. |
| Brick catalogue and independent oracle preparation | Can overlap Book reference work | Candidate catalogue and examples must be frozen; no commercial brand claims. |
| Brick F-03 run | After Book gate | Must follow Paper → Book → Brick. |
| Participant recruitment, screening instrument, consent review, scheduling | Yes, parallel with technical preparation | Sessions only when a sufficient working/procedural prototype and frozen prompts/comparator exist. Studio-specific sessions follow relevant technical output availability. |
| Cross-studio sessions | Preparation can overlap; sessions after two studio tasks are executable | Needs 8–12 qualifying multi-craft participants and observable shared-context task. |
| Owner visual review | Can run parallel after the exact versioned reference package is captured | MVR-VIS-01 v1.0 has a recorded, limited approval for its seven captures. Any expanded V1 visual coverage requires a separate explicit owner disposition. It does not replace participant, technical, accessibility, or security review. |
| Release acceptance and Phase 7 authorization | No | After implementation, all required reviews/evidence, owner decisions, estimates, and release criteria. Not authorized by this package. |

Shared F-05 workload measurement can be prepared in parallel, but runs for each studio require a corresponding executable prototype/export. Maintain Paper → Book → Brick order for studio gate closure.

## 7. Feasibility-prototype dependency and asset audit

### Repository evidence

The repository contains the Spring Boot foundation and React/Vite presentation prototype plus three isolated Java 21/Maven command-line probes under `feasibility/t08-paper`, `feasibility/t09-book`, and `feasibility/t10-brick`. Their synthetic fixtures, candidate SVG/PDF/CSV outputs, manifests, and local tests are linked in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). There are still no production studio algorithms/endpoints, independent reference implementations, frozen expected-output bundles, physical evidence, or participant evidence. The frontend's `App.tsx` and `prototype.spec.ts` remain static illustrations and presentation-state tests, not working studio workflows.

| Studio | Usable current assets | Missing executable output capability |
|---|---|---|
| Paper | T08 emits synthetic face polygons, fold graph and coordinate checks, convex face overlap screening, candidate tabs/tab-collision flags, SVG fold/tab marks, and 1:1-mm candidate PDF for all four family fixture types. | Independent face/edge/net reference; approved stock/sheet and tab rules; printable-area and multi-sheet logic; instruction mapping; true-size print/physical builds. |
| Book | T09 emits candidate imposition for both binding labels, including explicit `0` blank slots in partial final signatures; full CSV and first-sheet SVG/PDF. | Independent full page-side-sheet references; binding mark coordinates, materials/cover/spine rules; approved blank policy; full-sheet export and physical binding. |
| Brick | T10 resolves a synthetic two-part catalogue, integer placements, quarter-turn footprints, overlap/connectivity flags, BOM/inventory, ordered stages, CSV, and one scaled PDF page per stage. | Three independently referenced structures, authored connector geometry and product compatibility, real catalogue/supply mapping, complete approved stage oracle, physical assembly. |

The existing PostgreSQL migration tests and Playwright prototype tests verify platform/schema and presentation-shell behavior. They are not studio calculations, generated-output evidence, or physical feasibility evidence. The protected fingerprint and recovery fixtures are unrelated to studio output generation.

### Independent references and freezing procedure

The repository identifies the need for independent reference calculations but does not identify a named reference author, independent reference implementation, published technical source set, or completed reference artifacts for any studio. A reference must not be derived from MAKERVERSE output or from the implementation under comparison.

Before a comparison, the project owner or validation lead must appoint a reference author who is separate from the prototype implementer. For each case, the author records qualifications/relevant experience, conflicts, the frozen input and assumptions, method, source documents and versions (or independent hand calculation), expected values/output, tolerances and rationale. A second qualified reviewer checks the reference independently. Freeze the manifest and each reference artifact's SHA-256 before running the prototype; preserve corrections as a new version, never overwrite the original. If an owner-controlled assumption is unresolved, mark dependent cases conditional/unavailable; do not convert a candidate value into approved product policy.

**Reference-author work orders:**

| Set | Author must independently provide before comparison | Independent checker must recalculate/verify |
|---|---|---|
| Paper F-01 | For each of the four families, at least two approved-domain valid tuples once units/bounds are frozen, plus boundary and negative cases; stable vertex/face/edge IDs; face adjacency and fold-edge pair tables; expected net coordinates/orientations; tab convention/coordinates; overlap and printable-area result; target dimensions, sheet/print layout and tolerance source. | Recompute face/edge dimensions, graph multiplicity, fold pair lengths/coordinates, intersections, tabs and fit from the frozen input and cited rules without seeing T08 output. Record unsupported or owner-dependent cases as unavailable. |
| Book F-02 | For each approved profile and both binding styles, every valid page count 8–64 in increments of four; complete page→signature→sheet→side→position mapping; explicit blank insertion; trim/sheet orientation; staple or sewing mark coordinates; fold/trim/material and cover/spine calculations where governed; invalid/boundary cases and tolerance source. | Independently derive all imposition rows, page multiplicity, blank positions, mark geometry and supported material calculations. Verify both binding methods separately; do not infer a product blank policy from T09’s candidate end-padding convention. |
| Brick F-03 | A versioned noncommercial generic catalogue with units, footprint/connector geometry, colors, rotations and compatibility; house plus two other distinct approved examples; exact placement transforms, collision/connectivity oracle, part/color BOM, zero-vs-unknown inventory, stage grouping/order, PDF/CSV field and ordering expectations; separate evidence for audience supply mapping. | Recompute each part transform, contact/collision/connectivity, quantity, inventory decision and stage result from the frozen catalogue and layouts. Verify structure examples are distinct and mapping observations are not synthesized from the catalogue. |

For every set, include an input-and-reference manifest (schema/version, units/precision, all source versions, author/checker identities and qualification/conflict attestations, method, tolerance rationale, creation/check dates and timezone, exact command or calculation steps, file hashes). The checker signs the specific frozen manifest. Hash the complete reference package before the candidate comparison; preserve a failed comparison unchanged and version any corrected reference as a superseding package with a rationale. Repository history has no commits, so author separation must be supported by external identity/provenance statements, not inferred from Git.

### Minimum bounded tooling and authorization finding

The approved minimum tooling is implemented as three separate, reproducible command-line probes in `feasibility/`, with frozen synthetic input fixtures, unit tests, generated artifacts and hash manifests. The implementation contains no production app routes, persistence, auth, deployment, production exports, or studio-workflow integration. See `FEASIBILITY_RESULTS.md` for exact capabilities, limitations and current run evidence. Future changes to these probes remain bounded by the 2026-12-06 disposable-tooling authorization.

**Authorization reconciliation:** the pending scope question was explicitly approved by the owner on 2026-12-06. The 2026-12-02 foundation-only authorization remains intact; the later approval adds only disposable T08–T10 software tooling, not physical experiments, production integration, Phase 7, OR-08, or production studio implementation. This handoff is not itself the authorization instrument.

Candidate T08, T09, and T10 software runs are complete in the required Paper → Book → Brick order; latest local test and artifact evidence is in `FEASIBILITY_RESULTS.md`. Next, independent authors and a separate checker must prepare and freeze the per-studio references. Only after the references and applicable separate physical authorization exist may the physical gates run in Paper → Book → Brick order. This does not authorize physical testing, production implementation, OR-08, Phase 7, or release.

## 8. Materials, environments, and return bundle

**Human inputs needed now:** an independent security reviewer; independent reference calculators; a research facilitator; qualified participants; and the owner for visual disposition and any separate physical-experiment authorization. T08–T10 software prototypes are already authorized and their local results are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md); that approval does not grant physical permission. The project owner must arrange access and scheduling; no identities or availability are assumed. An experiment operator and physical observer are needed only after separate physical-experiment permission.

**Physical/environment inputs:** if separately approved, a named safety-responsible operator and observer; written safe tool-handling/workspace procedure; authorized frozen build fixtures; printer and driver with true-size output; ruler/caliper; approved paper/cover stock, cutting/folding/gluing tools and cutting mat; both Book binding tool/material sets (staples and sewing supplies); frozen generic Brick catalogue plus actual unbranded components/bins; camera/measurement sheet; controlled workspace. Record tool inspections and incidents/deviations; stop for unsafe conditions. These safety preparations do not authorize a physical run. For security review, use a test workstation and isolated runtime with no production data or secrets.

Return one indexed bundle per workstream with `index.md`, protocol/version, dates and timezone, people/roles/qualification/independence, environment/tool versions, frozen input/reference IDs and hashes, raw outputs/measurements/logs, all pass/fail/unverified case rows, deviations and rerun links, finding register, owner decisions requested, and explicit limitations. Preserve raw evidence unchanged; add analysis as a separate file. Codex will validate bundle completeness and hashes, map each result to the governing acceptance criterion, reproduce repository-executable checks when explicitly in scope, identify contradictions and gaps, update the authoritative readiness/decision records with actual outcomes, and keep every gate open where evidence is absent, failed, conditional, or unauthenticated.

### Release acceptance evidence bundle

The release lead assembles, but does not self-approve, a final manifest referencing: complete V1 workflow/acceptance results; each studio's passed technical, physical and participant evidence; all test commands/results and skipped cases; migration/backup/restore/operations evidence; ASVS applicability and evidence plus independent review findings/dispositions; accessibility and responsive results; owner visual disposition; final owner decisions; full-scope estimate and schedule impact; deployment/environment and rollback evidence; open risks and explicit release recommendation. Each item records requirement ID, artifact hash/location, responsible reviewer, outcome, date, and limitation. Product owner records the actual release decision separately. Missing, failed, stale, conditional, or unreviewed evidence remains open; completion of the manifest alone is not acceptance.

## 9. Exact next actions

1. Project owner appoints an independent security reviewer meeting Section 1, shares the read-only requirements/source package in Section 2, and obtains scope/conflict agreement before review begins.
2. Appoint qualified independent reference authors and a separate checker; prepare inputs/expected outputs for comparison against the completed bounded T08–T10 candidates. Freeze and hash each reference before comparison; do not derive it from prototype outputs. Any physical run still requires separate permission.
3. In parallel, the research lead can prepare screening/task materials and obtain approval for the missing privacy/consent/retention package. Recruitment contact and sessions must wait until that prerequisite is approved and the relevant task/comparator is executable.
4. Do not schedule a physical gate until the owner separately authorizes it and the safety lead records an approved workspace/tool procedure. If authorized, close Paper F-01 with full raw evidence before running Book F-02; close both Book bindings before Brick F-03. Prepare the Brick reference catalogue while Book references are being finalized; do not claim audience supply mapping until participants and real generic parts are observed.
5. The owner has approved the seven captures in MVR-VIS-01 v1.0 only. For complete V1 visual coverage, prepare hash-pinned references for missing required screens/states and obtain a separate explicit owner disposition; do not extend the existing approval by inference.
6. Return all bundles to Codex for evidence validation and gate update. Do not treat this package or a completed blank form as a passed gate.

No independent security review, physical experiment, participant session, expanded V1 visual disposition, Phase 7 authorization, or release result is claimed here. The limited MVR-VIS-01 v1.0 visual disposition is recorded separately.

## 10. Current execution-ready preparation packages (2026-12-06)

The consolidated status, dependency order, responsible roles, gate closure evidence, and next owner/external actions are maintained in [PHASE_7_MOBILIZATION_PLAN.md](PHASE_7_MOBILIZATION_PLAN.md). This section remains the detailed procedure source; the mobilization plan does not alter its thresholds or permissions.

The following reviewer/author/operator packages are prepared and versioned as repository documents:

- Independent reference work orders: [Paper](FEASIBILITY_REFERENCE_WORK_ORDER_PAPER.md), [Book](FEASIBILITY_REFERENCE_WORK_ORDER_BOOK.md), and [Brick](FEASIBILITY_REFERENCE_WORK_ORDER_BRICK.md). Reference authoring may proceed in parallel. The frozen comparison sequence remains Paper → Book → Brick, and expected outputs must be independently authored and checked before any candidate comparison.
- [Independent security-review handoff](INDEPENDENT_SECURITY_REVIEW_HANDOFF.md) covers qualification, conflict/independence evidence, source and contract scope, scenarios, findings and retest. It distinguishes static assessment, isolated runtime testing, and penetration testing. No review is claimed.
- [Participant privacy and consent proposal](PARTICIPANT_PRIVACY_AND_CONSENT_PROPOSAL.md) is not approved. Owner and legal/privacy review must occur before recruitment, recording, or sessions.
- [Owner visual-reference package](OWNER_VISUAL_REFERENCE_PACKAGE.md) identifies and hashes the seven retained screenshots, maps current coverage, records source-derived route/state/viewport metadata and missing screens, and provides disposition forms. Its detached [manifest](OWNER_VISUAL_REFERENCE_PACKAGE_MANIFEST.txt) pins the package document and image bytes. The owner approved only MVR-VIS-01 v1.0's seven captures; see the [dated disposition](OWNER_VISUAL_REFERENCE_DISPOSITION_MVR-VIS-01_V1.0.md). Full V1 visual coverage remains open.
- The separate [MVR-VIS-02 scope record](OWNER_VISUAL_REFERENCE_PACKAGE_MVR-VIS-02_SCOPE.md) enumerates missing V1 screens/states for a future package. It is scope-only, has no captures, and is not approved.
- The corrected T08–T10 software evidence is preserved in [`20261206T143902Z-immutable`](../feasibility/evidence-runs/20261206T143902Z-immutable/). The append-only process is documented in [`evidence-runs/README.md`](../feasibility/evidence-runs/README.md) and implemented by [`New-EvidenceRun.ps1`](../feasibility/scripts/New-EvidenceRun.ps1). Independent comparisons and physical evidence remain open.

**Execution order:** security review, independent reference preparation, privacy/legal procedure review, and owner visual disposition can be scheduled in parallel. Paper reference and its separately authorized physical gate are first among studio comparisons; Book follows Paper; Brick follows Book. Participant recruitment/sessions wait for an approved consent/privacy procedure and executable comparison tasks. This section adds handoff pointers; it does not grant permission for physical or participant activity.

Ready-to-send, unsent outreach drafts for security, Paper, Book, Brick, and legal/privacy assignments are maintained in [`PHASE_7_EXTERNAL_OUTREACH_DRAFTS.md`](PHASE_7_EXTERNAL_OUTREACH_DRAFTS.md). The owner selects recipients and sends any messages. External returns follow the evidence validation states in [`PHASE_7_MOBILIZATION_PLAN.md#4a-owner-and-external-execution-checklist`](PHASE_7_MOBILIZATION_PLAN.md#4a-owner-and-external-execution-checklist); no appointment, review, research activity, or gate passage is implied by a draft or a received bundle.
