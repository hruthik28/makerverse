# MAKERVERSE Product Decisions

**Status:** Accepted discovery decisions  
**Date:** 2026-12-01

This record preserves user-approved product decisions. Open implementation choices are tracked in [OPEN_QUESTIONS.md](OPEN_QUESTIONS.md). The statement that it does not select a final architecture describes this product-decision record; it is not a claim that later architecture work does not exist. Current technical status and authority are summarized in [Architecture Review](ARCHITECTURE_REVIEW.md). PD-046 remains the approved technology direction, not approval of every proposed library, deployment, API, schema, or security detail.

## Product direction

| ID | Decision | Status |
|---|---|---|
| PD-001 | MAKERVERSE is a unified physical creation platform that transforms supported ideas into editable designs, constraint feedback, material/component requirements, and practical construction plans. | Accepted |
| PD-002 | V1 includes Paper, Book, and Brick studios; all three must provide genuine end-to-end functionality. | Accepted |
| PD-003 | Paper Studio is the strongest V1 workflow and quality standard. One authoritative design configuration drives preview, validation, calculations, instructions, and exports. | Accepted |
| PD-004 | Beginners receive guided defaults; experienced hobbyists can control supported parameters. V1 is not restricted to professional users. | Accepted |
| PD-005 | Use template-first creation with deterministic keyword/rule-based suggestions. Suggestions do not choose or parameterize a design without user confirmation. No paid AI is required. | Accepted |
| PD-006 | Do not claim structural strength, engineering safety, arbitrary construction feasibility, arbitrary mesh support, universal component compatibility, or physical behavior beyond implemented validation. | Accepted |
| PD-007 | Bundle deterministic demonstration data, templates, examples, and a local generic Brick catalogue. No government datasets/APIs, external production systems, or required external catalogue. | Accepted |
| PD-008 | The app is standalone; no companion simulator, separate desktop product, or independently supported offline mode in V1. | Accepted |
| PD-009 | Preserve the full long-term studio vision: Paper Studio — FOLDLAB (paper-model design and papercraft); Book Studio — BOOKCRAFT (handmade book planning and bookbinding); Brick Studio (brick-based construction); Textile Studio — LOOMLAB (textile and weaving design); Woodcraft Studio (woodcraft and furniture construction); Origami Studio (origami); Flatpack Studio (flatpack construction); Mosaic / Tile Studio (mosaic and tile layouts); Quilt Studio (quilt design); Diorama Studio (diorama construction); Glasscraft Studio (glasscraft); and Board-game creation Studio (physical board-game creation). This is a platform vision, not a V1 commitment or an approved implementation plan for every future studio. Future studios require separate discovery. Keep the platform extensible without implementing speculative studio infrastructure. | Accepted |

## Paper Studio decisions

| ID | Decision | Status |
|---|---|---|
| PD-010 | Initial Paper families are Cuboid (including square prism), Triangular prism, Square pyramid, and Cube. | Accepted |
| PD-011 | Deferred Paper families are Regular pentagonal prism, Regular hexagonal prism, Triangular pyramid, Regular pentagonal pyramid, Tetrahedron, Octahedron, Icosahedron, and Dodecahedron. Deferred families remain on the future expansion roadmap. | Accepted |
| PD-012 | Model parameters, not independently edited faces, are the primary geometry controls. Faces/panels are generated; optional whole-panel net movement/rotation is allowed only if relationships and instruction mapping remain valid. | Accepted |
| PD-013 | The 3D model is the authoritative geometry. Parameter edits update all dependent outputs. | Accepted |
| PD-014 | Paper stock keeps GSM and thickness separate; supports categories, presets/custom values, optional stock name, A4/A3/custom sheets, orientation, and margins. Estimates are deterministic and explicitly approximate. | Accepted |
| PD-015 | Paper validation distinguishes export-blocking errors from warnings. Invalid geometry/net/markings/tabs/layout/instruction mapping block export; practical concerns such as waste, small features, multi-sheet fit, and possible stock suitability warn. | Accepted |
| PD-016 | Paper outputs include printable PDF and SVG templates and panel-mapped numbered instructions. | Accepted |

## Book Studio decisions

PD-017's discovery-era A5/A6/custom-dimension scope is preserved as historical product direction. Its V1 input behavior was narrowed by OD-19 (named formats deferred) and OD-20/OD-21 (required direct dimensions with approved parsing rules). OD-21 approves the Book numeric rules (1–1,200 mm, two fractional digits, seven-character ASCII decimal tokens); this note does not change the original PD-017 record.

| ID | Decision | Status |
|---|---|---|
| PD-017 | Book Studio focuses on small handmade notebooks, journals, and booklets; primary example is a custom A5 notebook. A5/A6 and supported custom dimensions are in scope. | Accepted |
| PD-018 | User enters total printed pages: 8–64, in multiples of four. App derives leaves, sheets, signatures, and page arrangement. Do not silently add/remove pages; show required blank page positions. | Accepted |
| PD-019 | Saddle-stitch means stapled binding of nested folded sheets; pamphlet-stitch means sewn binding of nested folded sheets. Keep terminology and construction methods distinct everywhere. | Accepted |
| PD-020 | Both binding methods require their own validated predefined configurations, calculations, layouts, materials, instructions, and end-to-end demos. | Accepted |
| PD-021 | Complex hardcover/case binding, perfect binding, and unrestricted custom binding are outside V1 unless later feasibility evidence and approval changes scope. | Accepted |
| PD-022 | Book outputs include printable PDF/SVG templates and construction sheets/instructions. | Accepted |

## Brick Studio decisions

| ID | Decision | Status |
|---|---|---|
| PD-023 | Primary example is a small generic brick house; users can start empty or from a basic template. At least three working Brick examples are required. | Accepted |
| PD-024 | Use a curated bundled generic catalogue with IDs, dimensions/grid footprint, height, connection data, colors, and rules. Catalogue breadth is bounded by implementation feasibility. Do not claim universal commercial compatibility. | Accepted |
| PD-025 | Support grid snapping, predefined rotation increments, placement/move/rotate/remove/select, compatible stacking, connection checks, collision checks, and disconnected-section detection. | Accepted |
| PD-026 | Do not provide arbitrary mechanical connection rules, advanced physics, structural strength calculations, or unrestricted AI-generated structures. | Accepted |
| PD-027 | Required inventory is always shown. Manual available inventory is optional; unknown/unentered counts are not zero. Inventory is not a prerequisite for core workflow. | Accepted |
| PD-028 | Brick exports are readable staged PDF instructions and structured CSV parts lists. SVG/3D exchange is not required for V1. | Accepted |

## Platform, storage, and operations decisions

| ID | Decision | Status |
|---|---|---|
| PD-029 | V1 is a hosted browser application; desktop is primary and tablets support full core workflows. Local run is for development/testing only. | Accepted |
| PD-030 | PostgreSQL is the persistent project source of truth. Projects must survive browser/device changes and restore editable studio state. | Accepted |
| PD-031 | Use email-and-password authentication with registration, sign-in/out, password change, time-limited email reset, secure sessions, modern password hashing, rate limiting, validation, and ownership isolation. Prefer application-managed auth absent a compelling reason otherwise. | Accepted |
| PD-032 | Password reset email delivery is a real infrastructure requirement. Local development must use safe email capture/test delivery or configured delivery; no insecure workaround. | Accepted |
| PD-033 | Guest projects are a possible future enhancement but not a V1 requirement. | Accepted |
| PD-034 | Project list supports name search; studio filter; sorting by last edited, newest created, and name; open/rename/delete; basic metadata and empty state. No folders/tags/nesting in V1. | Accepted |
| PD-035 | Autosave is debounced/checkpointed, with explicit Save and visible unsaved/saving/saved/failed states. `Saved` means backend confirmation of latest changes. Provide retry and navigation warning when necessary. | Accepted |
| PD-036 | Persist valid drafts regardless of construction validation state. Save status is independent from construction validation and export eligibility. | Accepted |
| PD-037 | Protect against silent overwrites from concurrent sessions using versioning/optimistic concurrency or an appropriate equivalent. | Accepted |

## Accessibility, examples, and monetization decisions

| ID | Decision | Status |
|---|---|---|
| PD-038 | Target WCAG 2.2 AA for core workflows, including accessible editor alternatives; test keyboard-only operation and a representative screen reader. Do not claim formal certification/conformance without evaluation. | Accepted |
| PD-039 | Tablet supports complete core workflows with touch-friendly controls, responsive panels, orientation adaptation, and no hover-only essential actions. | Accepted |
| PD-040 | Bundle at least 3 Paper examples, 2 Book examples, and 3 Brick examples; both Book bindings have a complete example. | Accepted |
| PD-041 | Monetization is undecided and entirely out of V1. No payments, billing, subscriptions, paid plans, or payment-based restrictions. Revisit after user feedback validates value. | Accepted |
| PD-042 | The complete V1 functionality is usable without payment; persistence/project ownership is independent of future pricing. Avoid speculative billing abstractions. | Accepted |

## Schedule and technical direction decisions

| ID | Decision | Status |
|---|---|---|
| PD-043 | The original 28-day, approximately 65–85-hour challenge is insufficient for the full reliable three-studio V1. The user approves extending the schedule and explicitly reducing the initial Paper family set as above. | Accepted |
| PD-044 | The 200–300 focused-hour estimate is provisional for the constrained three-studio V1, not a committed delivery date. Convert it to calendar duration only using the user's stated 5–10 focused hours/week planning range, and keep that range explicitly non-committal. | Accepted |
| PD-045 | Prototype Paper geometry/unfolding and dimensionally accurate PDF/SVG generation early, before committing to detailed schedule estimates. Treat these as critical technical risks. | Accepted |
| PD-046 | Initial technical direction is React/TypeScript, Java 21/Spring Boot, PostgreSQL, Three.js/React Three Fiber where appropriate, PDF/SVG, JUnit/frontend tests/Playwright, Docker; prefer a modular monolith. This is not a final architecture decision. | Accepted as direction only |
| PD-047 | Implementation is not authorized by this discovery approval. Complete and review the product documents first; do not begin application implementation. | Accepted |
| PD-048 | For planning only, assume approximately 5–10 focused development hours per week while working full-time. Use 5 hours/week as the conservative schedule case; this is an initial estimate, not a fixed commitment. Revisit if actual availability changes. | Accepted |

## User experience and evidence

PD-035's accepted save and retry behavior uses the [recovery state contract](UX_FLOWS.md#save-validation-and-concurrency-recovery). Its failed state applies only to confirmed noncommit. Ambiguous delivery has a distinct Outcome unknown state. Existing decision states remain unchanged.

Target users are hobbyists, DIY makers, students, craft enthusiasts, and independent creators. Their shared problem is the gap between an idea and knowing how to construct it accurately. The product aims to consolidate supported design, validation, materials, instructions, and exports in one app.

Competitor findings are recorded in [COMPETITOR_ANALYSIS.md](COMPETITOR_ANALYSIS.md) and remain research evidence, not approved product requirements or proof of differentiation. The accepted product scope and claims remain governed by this record and the PRD/SPEC; see [Architecture Review](ARCHITECTURE_REVIEW.md) for the document authority order.
