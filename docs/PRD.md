# MAKERVERSE Product Requirements Document

**Status:** Approved product definition with owner-approved AI-only V1 acceptance amendment; production implementation has not started  
**Date:** 2026-12-01; acceptance amendment recorded 2026-12-10  
**Planning note:** The delivery effort estimate is provisional and must be revisited after early Paper geometry and print-export prototypes.

**Acceptance authority:** On 2026-12-10, the owner approved replacing participant observation as a V1 release prerequisite with documented AI-assisted analytical evaluation, synthetic scenarios, automated usability/accessibility checks, and reproducible software verification. The complete decision and traceability are in [OWNER_DECISIONS.md](OWNER_DECISIONS.md#owner-decision--ai-only-v1-acceptance-model--2026-12-10). No physical experiment or Phase 7 implementation is authorized by this amendment.

## 1. Product summary

MAKERVERSE — From Imagination to Construction — is a hosted browser application for turning supported physical-creation ideas into editable designs, deterministic validation results, material or component requirements, construction instructions, and useful exports. It brings those steps together in one application rather than requiring users to combine disconnected design tools, manual calculations, tutorials, and self-made templates.

V1 contains three specialized studios—Paper, Book, and Brick—built around shared project, persistence, validation, instruction, and export capabilities. Paper Studio establishes the end-to-end quality bar. Each studio must produce real, internally consistent results from the same authoritative project configuration; mock screens and hardcoded demonstration outputs do not meet the requirement.

## 2. Users and problem

### Target users

- Hobbyists and DIY makers.
- Students and craft enthusiasts.
- Independent creators.
- Beginners who want guided defaults and clear instructions.
- Experienced hobbyists who need meaningful control over supported dimensions, materials, and components.

V1 is not restricted to professional users and does not claim professional engineering validation.

### User problem

People have ideas for physical creations but lack an integrated way to turn those ideas into accurate, buildable plans. Today, they may need to select and learn several tools, calculate dimensions manually, find tutorials, estimate material needs, make printable templates, and discover assembly steps through trial and error.

MAKERVERSE should reduce that effort for explicitly supported creations. It does not promise arbitrary physical-design generation or unrestricted construction feasibility.

## 3. Product goals

1. Let a user create, configure, inspect, validate, save, reopen, and edit a supported design within its studio.
2. Keep previews, validation, material calculations, instructions, and exports consistent with one confirmed project configuration.
3. Provide usable, deterministic construction outputs rather than a preview-only experience.
4. Give beginners guided, template-first workflows and clear feedback while retaining useful parameter controls for experienced hobbyists.
5. Support the complete core workflow on desktop and tablet browsers.
6. Persist private projects across devices and browsers.
7. Make essential workflows accessible, with WCAG 2.2 AA as the target and honest reporting of any gaps.

## 4. Product principles and constraints

- Standalone application: the core demonstration and workflows run inside MAKERVERSE.
- No companion simulator is required.
- Bundle deterministic templates, examples, and the Brick catalogue.
- Do not require paid AI services. V1 text assistance is bounded keyword/rule matching.
- The user confirms suggested templates and all required parameters. Do not invent important measurements or silently accept assumptions.
- Unsupported requests receive an explanation and supported alternatives; the app must not imply unsupported work is supported.
- Keep algorithms deterministic and testable.
- Do not claim structural strength, engineering safety, arbitrary compatibility, or material behavior that is not implemented and validated.
- Distinguish mathematical/digital correctness from physical performance. Until physically tested, disclose, restrict, or exclude claims that an output prints, folds, binds, fits, connects, or builds successfully in the physical world. This limitation does not silently remove the approved digital workflow scope.
- Do not depend on government data/APIs, PII datasets, external production systems, or online component catalogues.
- No V1 payments, billing, subscriptions, paid tiers, or licensing restrictions. All V1 functionality is available without payment.
- Keep the product extensible for future studios and project organization without implementing speculative infrastructure.

## 5. Full platform vision

The long-term MAKERVERSE vision spans specialized studios for physical creation. The following domains are part of the product vision; only Paper, Book, and Brick have approved V1 scope. Listing a future studio does not approve its detailed requirements, implementation plan, schedule, or release commitment.

1. **Paper Studio — FOLDLAB:** design supported geometric paper models, unfold faces into printable nets, add tabs and markings, and guide assembly.
2. **Book Studio — BOOKCRAFT:** plan handmade books, signatures, imposition, binding layouts, covers, materials, and construction.
3. **Brick Studio:** design brick-based structures with a component catalogue, placement and connection validation, inventory, and building instructions.
4. **Textile Studio — LOOMLAB:** support textile and weaving design.
5. **Woodcraft Studio:** support woodcraft and furniture construction.
6. **Origami Studio:** support origami design.
7. **Flatpack Studio:** support flatpack construction.
8. **Mosaic / Tile Studio:** support mosaic and tile layouts.
9. **Quilt Studio:** support quilt design.
10. **Diorama Studio:** support diorama construction.
11. **Glasscraft Studio:** support glasscraft.
12. **Board-game creation Studio:** support physical board-game creation.

The domains above preserve the established vision only. No detailed future-studio features or implementation plans are approved here. Future studio prioritization remains subject to discovery and user feedback.

## 6. V1 scope

### 5.1 Paper Studio

Paper Studio is the strongest initial workflow. V1 supports four parameterized model families:

- Cuboid, including square prism.
- Triangular prism.
- Square pyramid.
- Cube.

The cuboid and cube remain separate supported choices: a cuboid uses width, depth, and height parameters, while a cube uses one edge parameter. The owner-approved V1 geometry contract uses millimetres. A triangular prism is parameterized by three side lengths `a`, `b`, `c` and prism length, with strict triangle inequalities. A square pyramid has a regular square base and centered vertical apex, parameterized by base edge and vertical height. Faces and panels are generated from these parameters; V1 excludes independent face/panel movement, rotation, removal, or reshaping. Numeric and resource details are specified by OD-PAPER-07 below.

**Owner-approved Paper input limits and resources (OD-PAPER-07):** geometry is 1.0–10,000.0 mm at 0.1 mm precision, with a 16-ASCII-character decimal-token maximum; custom sheet dimensions are 1.0–1,200.0 mm, margins 0–100 mm, custom stock 20–500 g/m² with optional thickness 0.01–5.00 mm, and copies 1–100. The approved immutable profiles are MATERIAL `PAPER_OFFICE_80` v1, `PAPER_CARD_160` v1, `PAPER_CARD_250` v1 and SHEET `ISO_A4` v1 and `ISO_A3` v1, with exact values in [OWNER_DECISIONS.md](OWNER_DECISIONS.md#od-paper-07--complete-paper-save-v1-input-contract--2026-12-11). All MATERIAL/SHEET combinations are supported across all four families. The approved template IDs are `PAPER_CUBE_STARTER`, `PAPER_CUBOID_BOX`, `PAPER_TRIANGULAR_PRISM`, and `PAPER_SQUARE_PYRAMID`, each v1 and pinned to `PAPER_CARD_160` v1 and `ISO_A3` v1. Template baseline dimensions are not approved and must be defined before publication. These decisions specify product behavior but do not claim profile/template records or runtime capability exist.

**Owner-approved digital layout rules (OD-PAPER-08):** fixed connected 2D nets are generated for the four families, with 8 mm tabs, no overlap between tabs and faces or between tabs, and single-sheet fit respecting configured margins. Portrait and landscape sheets and whole-net 90-degree rotation are supported. Independent face rotation and automatic multi-sheet splitting/joining are excluded. Invalid geometry/net input is rejected; a valid net that does not fit remains saveable with blocking `LAYOUT_DOES_NOT_FIT`; zero or negative printable area yields `ZERO_PRINTABLE_AREA`. These rules define deterministic digital layout behavior and do not validate physical material suitability, strength, or real-world assembly.

Users may start from the exact empty draft or optionally select a template/receive deterministic keyword-based template suggestions, then explicitly confirm dimensions and stock/layout settings. Template selection is not required for ordinary SAVE. The confirmed model is the authoritative geometry for the interactive 3D view, generated 2D net, panel identifiers, tabs, cut/fold markings, validation, estimates, instructions, and exports.

Users may rotate, zoom, and inspect the 3D model; inspect the generated net; and change supported sheet settings. Net layout and panel arrangement are generated; V1 has no independent panel transforms. If a reliable net/layout cannot be generated, the app explains the limitation and blocks export.

Other originally proposed Paper families are deferred, not removed from the long-term product vision: regular pentagonal prism, regular hexagonal prism, triangular pyramid, regular pentagonal pyramid, tetrahedron, octahedron, icosahedron, and dodecahedron.

### 5.2 Book Studio

Book Studio supports planning small handmade notebooks, journals, and booklets. OD-27 permits explicit A5 and A6 trim selections and direct custom dimensions. Sheet dimensions and margins remain explicit. Direct trim and sheet dimensions follow OD-21, with 1–1,200 mm inclusive, at most two fractional digits and seven-character positive ASCII decimal tokens. Stock thickness is configurable from 0.01–2.00 mm with a 0.10 mm default. Reject malformed values without rounding.

Users enter total printed page count, from 8 through 64 in multiples of four. The application calculates leaves, physical sheets, signatures, page arrangements, cover/spine dimensions under documented assumptions, and materials. Any required blank pages and their positions are shown; pages are never silently added or removed.

Both binding styles are required and distinct:

- **Saddle-stitch:** folded sheets nested and secured at the center fold with staples. Include staple positions, folding/nesting/stapling/cover guidance, and staples in materials.
- **Pamphlet-stitch:** folded sheets nested and sewn through the center fold with thread. Include supported hole layouts, hole-marking/piercing/sewing/finishing guidance, and thread/material estimates.

Use a small set of predefined, validated binding configurations. Both styles need working calculations, layouts, instructions, and a complete demonstration. Complex hardcover/case binding, perfect binding, and unrestricted custom binding are outside V1.

### 5.3 Brick Studio

Brick Studio supports small generic brick-based structures, with a simple house as the primary end-to-end example. Users may start from an empty building surface or a supported template. V1 includes at least three working demonstration structures.

Use a bundled, curated catalogue of generic standardized parts. Components have identifiers, descriptions, dimensions/grid footprints, height, connection points/surfaces, color options, and supported rules. The initial catalogue is deliberately bounded by implementation feasibility. Do not claim universal compatibility with commercial or proprietary systems.

Users browse/search the catalogue; place, select, move, rotate, stack, and remove parts; and use grid snapping and supported rotation increments. Validation covers implemented connection compatibility, collisions, and disconnected sections. It does not cover arbitrary mechanical behavior or structural strength.

Required part quantities are always available. Optional manual inventory supports available quantities by part and color. Unknown/unentered inventory remains unknown, not zero. Show required, available, and missing quantities when inventory is provided.

Generate numbered construction stages tied to actual placements and export PDF instructions and CSV parts lists.

### 5.4 Shared template assistance

Every studio supports browsing supported templates and bounded deterministic keyword/rule-based suggestions. Suggestions are recommendations only. Users confirm a template and all required dimensions, materials, components, and studio parameters. Ambiguous descriptions request clarification or offer browsing; unsupported requests receive clear limitations and closest supported alternatives. No paid or unrestricted generative AI is required.

### 5.5 Common project workflow

1. Create a project and select a studio.
2. Browse or describe an intended creation to receive bounded suggestions.
3. Confirm a supported template and enter required parameters.
4. Generate/edit the supported design.
5. Preview it in the appropriate 2D/3D workspace.
6. Validate supported constraints and explain errors, warnings, and unsupported cases.
7. Review materials/components and optional inventory comparison.
8. Generate an ordered construction plan.
9. Preview and export the supported templates, lists, diagrams, and instructions.
10. Save automatically or explicitly, reopen, and edit the project.

## 7. Project, account, and hosting requirements

- Hosted web application, usable in desktop browsers and on tablet-sized screens. Tablet supports full core workflows, not a reduced viewer-only product.
- Local execution is for development/testing using the approved local environment and Docker Compose where appropriate. Users do not install development dependencies.
- PostgreSQL is the persistent source of truth for complete studio-specific project state. Browser storage is not authoritative.
- Users register and sign in with email and password; registration uses the same acknowledgement regardless of whether an address is new, pending, or active. New registrations verify email before the first session. Verification tokens expire after 24 hours; pending accounts are automatically cleaned up after seven days; users can request a rate-limited resend. Users can sign out, change password, and reset through a single-use, 30-minute email token.
- Use modern password hashing, secure session handling, validation, rate limiting, safe authentication errors, and strict per-user project ownership checks.
- Password-reset delivery is an infrastructure requirement. Local development must use a safe email capture/test service or configured mail delivery, never an insecure reset bypass.
- Guest projects are a possible future enhancement, not a V1 requirement.
- Dashboard: search by name; filter by studio; sort by last edited, newest created, or project name; display name/studio/creation/last-edited; open, rename, delete; clear empty state; create project action.
- Autosave after short inactivity or editing checkpoints, not every keystroke or drag movement. Provide explicit Save and distinguish local progress, owner-confirmed save, confirmed noncommit, **Outcome unknown** and conflict. Retain drafts where possible. Retry only under the [save and recovery contract](UX_FLOWS.md#save-validation-and-concurrency-recovery), with a navigation warning if recovery context could be lost.
- Persist valid drafts even when construction validation has errors or warnings. Save status is separate from validation and export eligibility.
- Prevent silent concurrent overwrites through versioning or optimistic concurrency. Reopen the latest successfully saved state.
- Folders, tags, nested collections, social login, MFA, complex profile management, separate desktop applications, offline support, and billing are out of V1.

## 8. Accessibility and responsive usability

Target WCAG 2.2 AA across core workflows. This is a target, not a claim of formal certification or verified conformance. Requirements include:

- Keyboard access and predictable focus for navigation, forms, dialogs, menus, toolbars, and project actions; visible focus; appropriate Enter/Space/Escape behavior; no keyboard traps.
- No essential pointer-only or drag-only operation. Provide numeric/menu alternatives for positioning, rotation, and other important editor operations.
- AA text contrast, sufficient control/boundary/focus contrast, and no color-only status communication; usable browser zoom/text resize.
- Semantic controls, labels/instructions/errors associated with inputs, accessible status announcements, and meaningful descriptions for generated content.
- Structured lists/tables for panels, parts, measurements, relationships, validation, and instructions. Dynamic workspace updates must not overwhelm assistive technology.
- Touch targets and responsive editing panels suitable for tablets; no hover-only essential functionality; support relevant tablet orientations.
- Test core flows keyboard-only, check representative screens with at least one commonly used screen reader, and check contrast/focus. Automated accessibility checks are included where practical. Document limitations, especially for 2D/3D interactions.
- Test representative end-to-end workflows at tablet-sized viewports. Document actual browser/interaction limitations. Do not claim formal compliance without evaluation.

## 9. Exports

- **Paper:** PDF/SVG templates and construction instructions. Digital geometry, vector dimensions, labels, line conventions, mapping, and file integrity must be verified. Physical printed scale, fit, folding, and assembly are unverified until physically tested; disclose this limitation and do not claim a physically validated template.
- **Book:** PDF/SVG templates and construction sheets/instructions; digital dimensions and layouts must correspond to the selected book configuration. Physical print and binding behavior are unverified until tested; disclose this and do not claim a physically validated binding plan.
- **Brick:** readable PDF staged instructions with visuals, step components, identifiers/colors/quantities, consolidated parts list, page numbers, and project identification; CSV with component identifier/description/color/required quantity and available/missing quantities only where provided. Unknown values remain unknown.
- Exports reflect the latest saved or validated configuration as applicable and must be usable and consistent with the authoritative design.
- Blocking validation errors prevent export. Warnings permit export and are surfaced; relevant warnings may be included in construction reports.

## 10. Demonstration and acceptance criteria

V1 acceptance is determined by the traceable digital criteria below, automated software verification, and the AI-only evaluation protocol in §11. No external or independent human reviewer, recruited participant, or user study is part of V1 acceptance. Tests use fixed synthetic inputs and may not be represented as user observations. Production implementation and release still require the separate gates and owner authorization recorded outside this PRD.

### Paper demonstration

- Create project; browse or receive a keyword suggestion; select/confirm supported template and parameters.
- Book configuration uses OD-20/OD-21 direct required trim and sheet dimensions with OD-21 validation. Book stock-profile selection remains deferred.
- Inspect the corresponding interactive 3D model.
- Generate a valid connected 2D net with tabs, cut/fold lines, and panel identifiers.
- Review deterministic validation and material estimate (sheets, area, usable/occupied area, utilization, unused area, copies, explicit estimated allowance, stock, and fit).
- Generate panel-mapped numbered assembly steps. Book PDF/SVG export and rounded display measurements are deferred under OD-19.
- Change a supported parameter and verify every dependent output updates; save/reopen intact.

### Book demonstration

- Create/configure a Book using explicit trim width and height; set printed page count and choose a provisional binding type. Stock profiles and named formats remain deferred; Book dimension limits still require an owner decision.
- Demonstrate correct page/leaf/sheet/signature calculations, page arrangement, and visible blank pages if needed.
- Demonstrate both saddle-stitch and pamphlet-stitch calculations, including their respective staple or sewing-hole layout, cover/spine, material list and instructions. Export is deferred under OD-19.
- Change a parameter and verify dependent results update; save/reopen intact.

### Brick demonstration

- Create from empty surface or supported template; browse/search bundled catalogue; place/move/rotate/stack parts with snapping.
- Inspect the 3D structure; validate compatibility, collision, and disconnected sections.
- Show required quantities and optional inventory comparison with unknown quantities preserved.
- Export staged PDF instructions and CSV parts list; edit and verify derived results/exports update; save/reopen intact.

### Shared demonstration requirements

- Minimum bundled examples: three Paper, two Book, and three Brick. Both Book binding styles have a complete example.
- Same project configuration drives previews, validation, calculations, instructions, and exports.
- Unsupported/invalid configurations produce understandable limitations/errors, not fabricated output.
- Main flows are usable with keyboard and at tablet-sized screens.
- Live browser verification of the actual application is required before claiming UI/API/release completion.
- Every normative requirement is traced to automated unit/property, contract, integration, migration, security, or live-browser checks as applicable; all required cases pass on the release candidate, and failures/skips are explicit.
- For each studio, cover valid, invalid, boundary, and adversarial synthetic cases; verify generated PDF/SVG/CSV structure and dimensions, internal mappings, and repeated-output determinism against separately derived mathematical invariants or fixed specification-based expected values, never expected output copied from the candidate implementation.
- Record AI-assisted analytical evaluation inputs, model/tool/version when available, evaluation instructions, findings, limitations, source revision/content digest, exact commands, and evidence hashes. AI results are internal analytical evidence only.
- Automated usability/accessibility checks cover implemented core flows, keyboard access, focus, semantics/names, error/status announcements, supported viewports, contrast checks, and axe findings. WCAG 2.2 AA remains the target; automated results do not certify conformance. Resolve, disclose, or restrict any uncovered accessibility behavior before release.
- User desirability, learnability, market demand, and differentiation are not verified by this evidence model and must not be claimed as validated.
- Registration returns an enumeration-resistant uniform acknowledgement; a new user verifies email before receiving a session. Expired pending registrations are cleaned up automatically, and resend is rate-limited.

## 11. Success measures

The digital workflows above are the release gate. Evaluate them through reproducible software tests and documented AI-assisted analysis of synthetic scenarios covering beginners' likely error paths, ambiguous/unsupported inputs, calculation and export consistency, validation boundaries, and recoverability. Record the scenario set, expected result derived from requirements, observed software result, findings, and hashes. Synthetic analysis does not establish actual user performance, usability preference, market demand, or differentiation; those are explicitly outside V1 acceptance under the 2026-12-10 owner decision. Numeric adoption/conversion targets and monetization are not V1 acceptance measures.

## 12. Risks and dependencies

- **Paper unfolding and layout (critical):** even a bounded family set needs robust face connectivity, valid unfolding, tab placement, overlap/layout detection, and stable panel-to-instruction mapping. A rendered 3D solid is not evidence that a printable net is valid.
- **Physical behavior (critical limitation):** digital file dimensions, pagination, and PDF/SVG agreement can be tested in software; actual print scale, material behavior, fold, binding, fit, and physical connection cannot. No physical tests are authorized by the AI-only acceptance decision. Until physical evidence exists, restrict claims to mathematically specified digital outputs and disclose all physical-performance limits.
- **Three studio breadth:** geometry, imposition/binding rules, and 3D placement/catalogue rules are distinct problem areas.
- **Frontend learning:** 2D/3D editor interaction, responsive tablet controls, and accessible alternatives add effort.
- **Auth and email delivery:** secure session/isolation and password reset require implementation and configured mail delivery.
- **Autosave/concurrency:** backend-confirmed save states and conflict handling across sessions add complexity.
- **Accessibility:** 2D/3D visual editors require equivalent text and keyboard operations; automated checks alone do not establish conformance.
- **Time budget:** actual available hours per week remain unconfirmed. Do not derive calendar dates from the provisional effort estimate until confirmed.

## 13. Out of scope for V1

- Paper families deferred in Section 5.1, arbitrary meshes, arbitrary face editing, and guarantees that every possible unfolding can be generated.
- Complex hardcover/case binding, perfect binding, unrestricted custom binding.
- Universal commercial-brick compatibility, arbitrary mechanical connections, advanced physics, strength calculations, and unrestricted AI-generated structures.
- Unrestricted free-form design across studios.
- External production systems, external parts catalogues, government datasets/APIs, and required paid AI APIs.
- Offline product mode, desktop app, guest-project requirement, project folders/tags, and monetization infrastructure.

## 14. Initial technical direction (discovery baseline)

At product discovery, the proposed direction was React/TypeScript, Java 21/Spring Boot, PostgreSQL, Three.js/React Three Fiber where appropriate, PDF/SVG exports, JUnit/frontend tests/Playwright, Docker, and a modular monolith. This records the discovery baseline, not approval of every later technical proposal. The current design status and source-of-truth hierarchy are in [Architecture Review](ARCHITECTURE_REVIEW.md): product scope and acceptance remain governed here and by SPEC/Product Decisions; technical choices are governed by ADR status, with proposed and provisional decisions still awaiting evidence or owner approval. Do not interpret later design documents as implementation authorization.
