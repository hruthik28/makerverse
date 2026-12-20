# MAKERVERSE Product Specification

**Status:** Approved discovery specification; implementation details remain open  
**Date:** 2026-12-01  
**Scope:** V1 behavior and acceptance requirements. This document does not select a final architecture or implementation libraries.

## 1. Terminology and invariants

### 1.1 Shared terms

- **Project:** persisted, user-owned studio configuration and the information needed to reproduce its derived outputs.
- **Authoritative configuration:** the latest user-confirmed parameters and edits from which preview, validation, calculations, instructions, and exports are derived.
- **Blocking error:** a condition that makes a generated construction output unreliable; the relevant export is prevented.
- **Warning:** a limitation or practical concern that does not invalidate the generated output; export may proceed after the warning is shown.
- **Unknown inventory:** no available quantity was supplied. It is not equivalent to zero.

### 1.2 Cross-studio invariants

1. Deterministic inputs produce deterministic design and document outputs.
2. A template suggestion is not a selected design. The user explicitly selects/confirms it and confirms all required parameters.
3. The same authoritative configuration drives all derived views, checks, calculations, and documents.
4. Invalid/unsupported inputs never result in fabricated valid-looking outputs.
5. Persistence success and construction validity are independent states. A valid draft may be saved even when it cannot be exported.
6. Exports use the latest saved/validated configuration and identify blocking errors before generation.
7. No construction-strength, structural-safety, arbitrary material-behavior, or universal compatibility claim is made.

## 2. User and project flows

### 2.1 Account and project flow

1. Register using email and password with the same `202 Accepted` acknowledgement for new, pending, and already-active addresses. A new address receives a one-use 24-hour verification token; create the first authenticated session only after verification. Pending accounts are automatically cleaned up after seven days; users can request a rate-limited resend, which invalidates prior verification tokens. Sign in/out, change password, and request password reset through a one-use 30-minute token.
2. Only authenticated owners can list, read, edit, rename, or delete their projects.
3. Create a project and select Paper, Book, or Brick.
4. Browse templates or request bounded text suggestions; confirm a template and every required input.
5. Edit, inspect, validate, calculate requirements, generate instructions, and export using studio behavior below.
6. Autosave after debounce/checkpoints and allow explicit Save. Reopen the latest backend-persisted version on another browser/device.

### 2.2 Deterministic description suggestions

- Use a small studio-specific keyword/rule interpreter over supported templates/catalogue terms.
- Return zero or more suggestions with enough information for the user to understand the match.
- User must confirm; description matching cannot bypass required fields.
- Ambiguity leads to clarification or template browsing.
- Unsupported request leads to an explicit limitation and supported alternatives.
- Interpretation must be independently testable and must not invoke a paid/unrestricted AI API.

## 3. Paper Studio specification

### 3.1 Supported models and parameters

Initial families:

| Family | Initial parameter intent | Notes |
|---|---|---|
| Cuboid (including square prism) | Supported base width/depth and height | Square prism is the equal-width/depth case; exact bounds/defaults are open. |
| Triangular prism | Supported triangle base dimensions/side parameters and prism length/height | Exact supported triangle configurations are open. |
| Square pyramid | Supported base dimensions and height | Exact parameter constraints are open. |
| Cube | Equal edge length | Kept as a distinct template from cuboid. |

The system derives a 3D representation and deterministic face adjacency for each accepted configuration. Parameters must reject zero/negative and impossible or degenerate geometry. Exact units, minimum/maximum values, and default values are unresolved.

Deferred families: regular pentagonal prism, regular hexagonal prism, triangular pyramid, regular pentagonal pyramid, tetrahedron, octahedron, icosahedron, and dodecahedron. Deferral applies to initial implementation; these remain in the platform roadmap.

### 3.2 3D and net behavior

- Display an interactive 3D model with rotate, zoom, and inspect operations.
- Generate a complete 2D net for supported geometry. It must represent every face with correct dimensions and face adjacency/fold relationships.
- Generate glue tabs on appropriate attachment edges; distinguish cut and fold markings; identify panels consistently.
- Provide net/layout preview and selected paper layout settings.
- Optional whole-panel repositioning/rotation is allowed only if it preserves panel dimensions, connectivity, fold relationships, and assembly mapping. If that cannot be implemented safely, the supported adjustment is paper size/orientation/margins and automatic layout only; this limitation must be explicit.
- 3D remains the authority for geometry. Any supported parameter change invalidates/recomputes all dependent outputs.

### 3.3 Paper stock and sheet configuration

- Sheet presets include A4 and A3; custom width/height are supported.
- Support portrait/landscape and printable margins.
- Stock includes standard paper, cardstock, and other explicitly supported categories.
- Store/display GSM and thickness as separate values. Each supports presets and custom input; custom stock name is optional.
- Selected stock/sheet parameters are part of project state and must be consistent across estimates, template, and project settings.
- Exact presets, units, supported categories, and default values are open questions.

### 3.4 Estimates

For selected sheet size/layout and copy count, report:

- Sheet count required by actual layout.
- Estimated total paper area required.
- Usable area and occupied layout area.
- Utilization percentage and unused area.
- Template copies.
- Suggested additional sheets for cutting/assembly allowance, labeled as an estimate.
- Selected category, GSM, and thickness.
- Whether layout fits printable dimensions.

Use deterministic area and layout calculations. Do not claim exact physical consumption. Optimize net arrangement for waste where it can be done without altering geometry or panel relations.

### 3.5 Validation and export eligibility

Blocking conditions include:

- Missing, invalid, zero/negative, impossible, degenerate, or unsupported model parameters.
- Failure to produce a complete valid net.
- Missing faces, disconnected panels, invalid face connectivity, inconsistent dimensions, or geometry mismatch between solid and net.
- Invalid/missing required cut/fold relationships or attachment/tab generation failure.
- Panel/tab overlap that makes the net unusable, or no layout within printable sheet area.
- Missing/inconsistent assembly-step mapping.

Warnings include:

- Low utilization/high waste, multi-sheet layout, opportunity for fewer sheets.
- Narrow tabs/small panels, small hard-to-handle dimensions.
- Potential stock suitability concerns; suggested allowance; other physical construction factors the system cannot verify.

Validation reruns after relevant edits, identifies affected model/panel where possible, separates error/warning severity, and gives a correction when available. Export is blocked when any blocking error exists and permitted when warnings alone remain. The app does not validate strength, real-world foldability, or detailed material behavior beyond implemented rules.

### 3.6 Instructions and files

- Numbered steps refer to actual panel identifiers and markings from the same net.
- Printable PDF/SVG output uses physical dimensions and the selected paper layout; print scale and line conventions must be verified.
- Include relevant warnings in a report where appropriate.
- Required Paper example projects: at least three.

## 4. Book Studio specification

### 4.1 Configuration

- Under OD-27, users may select A5 (148 × 210 mm) or A6 (105 × 148 mm), or enter custom trim dimensions. Sheet dimensions and all four margins remain explicit. Direct trim and sheet dimensions are 1–1,200 mm inclusive, with at most two fractional digits and a seven-character ASCII decimal token limit. Invalid input is rejected without rounding or truncation. Stock thickness is 0.01–2.00 mm inclusive with at most two fractional digits and defaults to 0.10 mm.
- User enters total printed page count: minimum 8, maximum 64, multiples of 4.
- A printed page is one side of a leaf; a leaf has two sides; one sheet folded once produces two leaves/four printed pages.
- Stock-profile selection remains deferred. The provisional material mass estimate uses 80 g/m².
- User selects Saddle-stitch (stapled) or Pamphlet-stitch (sewn); terms are never interchangeable.

### 4.2 Calculations and layouts

- Calculate physical sheets, leaves, signature count, pages per signature, and page arrangement from page count and supported binding configuration.
- Validate configuration against binding constraints. Explain unsupported combinations.
- Never silently add/remove pages. If imposition requires blank pages, show positions and reason.
- Generate folded-sheet/signature layouts.
- Calculate cover dimensions and spine requirements from documented paper/binding assumptions. Exact thickness accumulation and binding allowances are open questions.
- Recalculate all dependent data after changes to page count, dimensions, stock, or binding.

### 4.3 Binding-specific requirements

**Saddle-stitch (stapled)**

- Nested folded sheets secured at the center fold using staples.
- Supported staple arrangement and positions are predefined and validated.
- Instructions cover folding, nesting, stapling, and cover attachment.
- Material list includes staple requirement.

**Pamphlet-stitch (sewn)**

- Nested folded sheets secured through center fold using thread.
- Supported sewing-hole layouts are predefined and validated.
- Display hole positions and stitching layout.
- Instructions cover hole marking, piercing, sewing, and finishing.
- Material list includes thread and necessary materials.

### 4.4 Outputs and acceptance

- Show page count, leaves, sheets, signature breakdown, layouts, cover/spine, validation, materials, and instructions.
- Provide printable PDF/SVG templates/construction sheets and numbered instructions corresponding to the current configuration.
- At least two Book examples. Both binding styles must have complete working demonstrations.
- Under OD-27, save owner-scoped Book revisions and reopen the current saved head. Local/disposable PDF and SVG ZIP exports use the current saved revision and reject non-fitting layouts. Vector layouts label page and blank slots and binding marks. SVG ZIP follows the shared per-sheet manifest contract. Use exact decimal millimetres without rounding. Verify printer duplex orientation on a test sheet. The cover is a separate trimmed sheet without extra wrap allowance. Physical performance remains unverified.
- Change a parameter and verify dependent outputs update; save/reopen project.
- Exact material/tool list and page visualization are open where not yet specified.

## 5. Brick Studio specification

### 5.1 Catalogue and coordinate rules

- Bundle local generic standardized component definitions; no external catalogue dependency.
- Initial categories: basic rectangular bricks, thin plates, flat tiles, sloped roof bricks, and reliable corner/special-purpose components as feasible.
- Every part defines unique internal identifier, description, dimensions, grid footprint, height, connection information/surfaces, colors, and compatibility/placement rules.
- Use a consistent stud/grid coordinate system and supported rotation increments. Exact grid unit, part dimensions, colors, catalogue size, and rotation increments are open questions.
- Do not claim compatibility with all commercial/proprietary products.

### 5.2 Editing and validation

- Start from empty building surface or a basic house template; at least three working example structures.
- Search/browse parts, place/select/reposition/rotate/remove, snap to grid, stack vertically, and form supported walls/floors/roofs/doors/windows where catalogue parts support them.
- Placement is valid only if connection surfaces/points follow implemented compatibility rules and no unsupported collision occurs.
- Detect collisions and disconnected sections. Invalid placements cannot be represented as valid construction.
- Recalculate 3D state, validation, connectivity, quantities, and instructions after relevant edits.
- No strength calculations, arbitrary mechanical connections, advanced physics, or unrestricted compatibility.

### 5.3 Inventory and outputs

- Required quantities grouped by part identifier and color are always shown.
- Manual optional inventory stores available quantity by supported part and color. User can set/update/clear.
- Compare required/available/missing. Unentered quantity is unknown and must not be reported as zero or missing.
- Inventory is not required for validation, instructions, or export.
- Numbered assembly stages correspond to actual saved model placements and identify parts used at each step.
- Export readable PDF instructions with stage visuals, component IDs/colors/quantities, consolidated parts list, page numbers, and project identification.
- Export CSV with part identifier, description, color, required quantity, and available/missing fields when inventory is provided. Distinguish required from optional inventory values.

## 6. Persistence, security, and save states

- PostgreSQL is the durable source of truth for complete project state, including studio parameters, components, material settings, and all configuration needed to reproduce derived results.
- Access from multiple devices/browsers after sign-in.
- All project operations enforce authenticated ownership. Project identifiers must not permit access to other users' records.
- Passwords use an appropriate modern password hashing algorithm. Session cookies/credentials must be handled securely. Include input validation, rate limiting, and safe auth error behavior.
- Password reset uses time-limited email links and a configured/safe email delivery setup in hosted/local development.
- Autosave is debounced or checkpointed. Explicit Save is available.
- Status values include `Unsaved changes`, `Saving…`, `Saved`, `Save failed`, `Outcome unknown` and `Conflict`. Only authoritative commit evidence for the latest edit permits `Saved`; only evidence of noncommit permits `Save failed`.
- Retain the draft and original mutation identity on an unknown outcome. Reconcile under the owner scope and permit only an eligible exact retry. Refresh or leaving does not prove failure or cancel a commit. Use the [exact wording, actions and navigation warning](UX_FLOWS.md#save-validation-and-concurrency-recovery).
- Version/optimistic concurrency prevents a stale edit from silently replacing a newer saved version. The approved conflict UX offers confirmed reload or a separate copy, with no automatic merge. It does not replace receipt reconciliation.
- Save drafts independently of design validation/export eligibility.
- Guest access is future consideration only.

## 7. Dashboard and navigation

- Search by project name.
- Filter by Paper, Book, Brick.
- Sort by last edited, newest created, project name.
- Show project name, studio, created date, and last-edited date.
- Open, rename, delete; identify signed-in user's own projects; useful empty state and create action.
- No folders, tags, nested groups, or advanced project management.
- Dashboard and core project actions are responsive and keyboard/screen-reader usable.

## 8. Accessibility and responsive behavior

Target WCAG 2.2 AA, without claiming certification/conformance absent evaluation. Requirements are as specified in PRD Section 7 and include keyboard access, focus, semantic labels, contrast, announcements, text alternatives, structured object lists, non-drag editor controls, and touch support.

Desktop is primary, but tablet users must complete full workflows in all studios, including editing and relevant exports. Provide touch-sized targets, responsive panels/toolbars, orientation adaptation, and no hover-only essentials. Representative tablet end-to-end checks and screen-reader/keyboard review are required. Document unaddressed limitations and accessible alternatives.

## 9. Error, warning, and unsupported behavior

- Required fields identify missing/invalid values and explain correction.
- Unsupported template/configuration is not accepted as a valid design.
- Construction blocking errors prevent affected export; warnings are visible and permit export.
- Persistence errors are displayed separately from validation and retain draft work where possible.
- Authentication and ownership failures do not disclose other users' project data.
- Ambiguous descriptions ask for clarification or return the user to browsing.
- Physical concerns outside implemented validation are described as warnings/limitations, not verified claims.

## 10. Test and verification requirements

Before release, planned checks include:

- Deterministic unit tests for Paper solid parameters, face connectivity, net unfolding/layout, tabs, validation, measurements, and instruction mapping.
- Print/export checks for PDF/SVG physical page size, scale, line markings, pagination, and consistency against source configuration.
- Book calculation boundary cases including 8 and 64 pages, multiples-of-four validation, signature/binding configurations, blank page rules, staple/hole placement, and cover/spine assumptions.
- Brick tests for grid snapping, rotations, allowed stacking/connections, collision/disconnection, quantity aggregation by part/color, unknown inventory, staged instructions, CSV fields, and changes after edits.
- API/auth/persistence checks for ownership isolation, password reset/session behavior, confirmed save, confirmed noncommit, Outcome unknown, permitted same-ID retry, and concurrent edits.
- Frontend tests and automated accessibility checks where practical; keyboard-only and screen-reader review of representative workflows.
- Playwright live browser verification of full workflows, project reopen, tablet-sized interactions, and exports before claiming UI/API/release completion.

## 11. Technical direction and discovery-time non-decisions

At discovery, the proposed stack was React/TypeScript, Java 21/Spring Boot, PostgreSQL, Three.js/React Three Fiber where appropriate, PDF/SVG export, JUnit/frontend unit tests/Playwright, and Docker; a modular monolith was preferred. The statement that no final architecture, API contract, schema, geometry algorithm, or authentication/session design had been chosen describes that discovery-time state. Later design documents record current proposals and ADR statuses; they do not make a proposed decision approved. See [Architecture Review](ARCHITECTURE_REVIEW.md) for the authority order. Product behavior and acceptance criteria in this specification remain controlling unless changed by an explicit owner-approved product decision.

**Draft boundary:** transport/schema-invalid requests (malformed JSON, unknown fields, unsupported enum/schema versions, or values outside the documented input contract) are rejected and are not saved. A well-formed, representable configuration that domain validation marks `BLOCKED` or `WARNINGS` remains saveable. Construction validity is not a prerequisite for persistence. The exact numeric input bounds are still open and must be established before the corresponding studio contract is implemented.
