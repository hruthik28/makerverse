# MAKERVERSE UX Flows

**Status:** Design specification for owner review; a standalone prototype exists as a visual/layout reference, while production UI implementation has not started  
**Scope:** Approved V1 product workflows for Paper, Book, and Brick  
**Authority:** PRD, SPEC, Product Decisions, Owner Decisions, and accepted architecture decisions remain authoritative. This document translates them into proposed interaction flows; it does not authorize implementation or resolve feasibility gates.

## Design direction

MAKERVERSE is a workbench for making things. The experience should make the thing being designed the visual center, with controls arranged around the task and its physical output. Keep one shared project shell and familiar validation, materials, instructions, save, and export patterns; let the editor's vocabulary and primary view change by studio.

### Compact visual plan

- **Palette:** Draft Graphite `#263238` for primary text and tool chrome; Blueprint `#176B87` for active controls and selection; Paper White `#FAFAF6` for work surfaces; Board `#E8E7DF` for surrounding canvas; Safety Ochre `#8A5B00` for warnings; Signal Red `#A52727` for blocking errors. These are proposals, not approved brand tokens. Status must also use words/icons/patterns, never color alone.
- **Type:** A legible humanist sans for controls and long-form instruction text; a compact, slightly technical sans for dimensions and part identifiers. Candidate families are deliberately unselected until brand and licensing review. Use tabular numerals for measurements and quantities.
- **Layout:** Left-align navigation, labels, and reading content. Give the drawing/model surface the largest uninterrupted region. Avoid equal-card dashboard grids and persistent inspector clutter.
- **Principles:** The artifact is the hero; controls follow the maker's sequence; every derived result points back to the confirmed configuration; errors identify both the problem and next useful action; paper, book, and brick retain distinct working rhythms inside one coherent shell.

### Workspace layout concepts

**Option A — Open workbench (recommended):** a compact project rail and top action bar frame a broad canvas; task-specific controls live in a left tool strip or contextual panel, with a collapsible right inspector for properties and results.

```text
+---------------- project / studio / save / undo / validate / export ----------------+
| project rail | tools |                 canvas / viewport              | inspector  |
|              |       |                                                 | properties|
|              |       |                                                 | results    |
|              |       |                                                 | materials  |
+--------------+-------+-------------------------------------------------+------------+
| selection / view mode / zoom / keyboard help / status                               |
+------------------------------------------------------------------------------------+
```

**Option B — Guided setup then workbench:** a short, focused setup sequence precedes the same broad editor. This may help first-time users, but should not force experienced users through a wizard when a quick-start template plus editable parameters is clearer.

```text
+----------------------------- project / step / save -------------------------------+
| setup choices and confirmed parameters       | live preview / result              |
| template, dimensions, materials, binding…     |                                     |
| Back / Continue                              |                                     |
+------------------------------------------------------------------------------------+
```

**Review and revision:** Option A better fits iterative editing, visible cross-studio consistency, and the requirement for a sufficiently large canvas. Borrow Option B's progressive disclosure for first-time template and required-parameter setup, but keep it within the same project workspace so the maker can inspect consequences before committing. Avoid turning every capability into a card; use hierarchy, spacing, and grouped controls. Specific colors and type remain provisional until owner review.

## Navigation model

1. **Public entry:** Sign in or create an account; links for verification, password reset, and return to sign in.
2. **Projects:** Dashboard with search, studio filter, sort, create, open, rename, and delete.
3. **Project setup:** Name project, choose Paper/Book/Brick, then browse or request bounded template suggestions and confirm all required inputs.
4. **Project workspace:** A shared shell with studio-specific editor, properties, validation, materials/components, instructions, and export preview.
5. **Account actions:** Sign out, change password, and password reset. Advanced profile management is out of V1.

Studio selection is fixed for a project in the V1 data model; changing studio means creating a project in the desired studio. Do not imply cross-studio conversion.

## Main user journeys

### Registration and first sign-in

1. User enters email and password on Create account.
2. Client validates field shape and password bounds for timely feedback. Server remains authoritative.
3. Submit returns the same acknowledgement (`202`) for new, pending, and already active addresses. UI shows a neutral message to check email, without revealing account existence.
4. User follows the email link. Link GET displays a confirmation step; the one-use token is consumed only by an explicit POST.
5. On success, show verified state and offer Sign in. No session is created before successful verification.
6. If expired or invalid, explain that the link cannot be used and offer a rate-limited resend path without revealing account state.

**Failure/recovery:** Keep form values except password where security policy requires; allow retry after network/server failure; use consistent generic acknowledgement for sensitive account lookup. Password reset requests also use a generic response. Password reset completion uses a single-use, 30-minute token. Password policy: 15–128 Unicode code points and at most 1,024 UTF-8 bytes; allow password managers and paste.

### Returning user and account recovery

1. Sign in with email/password. On success, land on Projects.
2. Invalid credentials use a generic message; preserve email and offer password reset.
3. Reset request displays a generic acknowledgement. Email link opens a reset form; successful reset confirms completion and requires sign-in.
4. Change password is available from account actions and requests the current password. On success, communicate that other sessions are revoked as defined by security policy; the user may need to sign in again.
5. Sign out clears the session and returns to Sign in.

### Create, find, and manage a project

1. Projects opens with recent projects and visible Create project action. On first use, show an explanatory empty state and direct creation path.
2. Create project asks for a name and studio. User chooses Paper, Book, or Brick; unsupported/future studios are not offered as available workflows.
3. Continue to the selected studio's starter screen in the new project workspace.
4. Search by name, filter by studio, and sort by last edited, newest created, or name. Keep current query/filter/sort visible; empty results offer to clear filters or create a project.
5. Open resumes the latest saved revision. Rename updates the project name. Delete requires an explicit confirmation that names the project and explains permanent content deletion plus the approved 30-day content-free create/copy receipt retention.
6. A failed list can offer a read retry. Create and other project mutations use the [same distinct outcome and recovery states](#save-validation-and-concurrency-recovery). Keep the current screen until the result is known. Do not disclose another owner's project.

No folders, tags, nested collections, public sharing, or collaborative editing are in V1.

### Studio setup and template confirmation

1. Show supported starter examples and a Browse templates path. Optionally accept a short description for bounded deterministic keyword/rule suggestions.
2. Present suggestions as recommendations, with a plain-language reason where available. Never silently choose a template or infer important dimensions/materials/components.
3. Ambiguous input asks the user to clarify or browse. Unsupported input explains the supported boundary and offers closest supported alternatives.
4. User selects a template, confirms required parameters, and enters the editor. User can revise these values later.
5. Setup errors are inline and associated with their fields; the first invalid field receives focus after submit.

### Paper Studio journey

1. Choose Cuboid (including square prism), Triangular prism, Square pyramid, or Cube, or open a bundled example. Deferred families are not shown as selectable V1 templates.
2. Confirm dimensions and sheet settings. Paper stock keeps category, GSM, and thickness distinct; supports preset/custom values and optional stock name; sheets include A4/A3/custom size, orientation, and margins.
3. Inspect the linked 3D solid and generated 2D net. Provide view controls for rotate/zoom and a non-drag keyboard alternative. Parameter controls are primary geometry edits; faces are not independently reshaped or removed.
4. Review generated tabs, panel IDs, cut/fold markings, fit, and material estimate. If whole-panel net movement/rotation is supported, expose it only with clear constraints and automatic relationship checks.
5. Validate. Blocking geometry/net/marking/tab/layout/instruction mapping errors stop export; practical concerns such as waste, small features, possible stock suitability, and multi-sheet fit are warnings.
6. Review panel-mapped numbered assembly instructions and materials estimate.
7. Preview PDF or SVG. Multi-sheet SVG downloads as a ZIP with one SVG per sheet and a manifest. Export represents a complete artifact or a clear failure; never present partial output as success.
8. Edit a parameter, observe dependent preview/results update, save, and reopen.

### Book Studio journey

1. Choose A5, A6, or a supported custom size; browse either of at least two bundled examples.
2. Set printed page count (8–64, multiples of four), stock and a validated binding configuration.
3. Choose Saddle-stitch or Pamphlet-stitch. Keep labels, diagrams, materials, and steps distinct: staples and stapling for saddle-stitch; supported hole layout, thread estimate, and sewing for pamphlet-stitch.
4. Review derived leaves, sheets, signatures, page arrangement, required blank pages and positions, cover/spine dimensions, and assumptions. Never silently add/remove pages.
5. Review structured 2D imposition/layout with page identifiers and binding marks; use list/table equivalent.
6. Validate, review materials and ordered instructions, and inspect printable PDF/SVG templates and construction sheets.
7. Export only complete artifacts; blocking findings disable export and warnings remain visible in preview.
8. Change a supported parameter, check dependent outputs, save, and reopen.

### Brick Studio journey

1. Start from an empty building surface or a supported template; at least three working examples are required, with a simple house as the primary example.
2. Browse/search the bundled generic catalogue; select part and color. Product language must not claim compatibility with named commercial systems.
3. Place, select, move, rotate using supported increments, stack, or remove. Grid snapping and explicit numeric/menu controls supplement pointer manipulation.
4. Inspect the 3D model and a structured placements list. Validate supported connection compatibility, collisions, and disconnected sections; do not imply structural-strength or arbitrary mechanical validation.
5. Required part quantities are always available. If the user enters manual inventory, show required, available, and missing by part/color; unknown counts remain explicitly unknown and are not zero.
6. Review numbered construction stages tied to actual placements. Export readable staged PDF instructions and CSV parts list.
7. Edit placements, review derived findings/quantities/stages, save, and reopen.

### Save, validation, and concurrency recovery

- Autosave after a short idle period or editing checkpoint; do not create a revision for every keystroke or drag movement. Keep explicit Save available.
- Use **Unsaved changes** and **Saving…** for local progress, and **Conflict** for a definitive stale-version rejection of that intent. A later conflict while reconciling an unknown earlier delivery does not settle the earlier intent.

| Outcome | Exact visible status and explanation | Available actions |
|---|---|---|
| Confirmed success | **Saved** and “Saved as revision {version}.” for the acknowledged latest local edit. For create/copy show **Project created** or **Project copied** and open only the authorized result. | If there are newer unsaved edits, keep **Unsaved changes** and show which earlier revision committed. A compact replay does not establish that its revision is still head. |
| Confirmed noncommit | **Save failed** and “This save did not complete.” For create/copy use **Create failed** or **Copy failed** only with equivalent evidence. | Keep the draft and explain the corrective action. Offer **Retry** of the same intent only when authoritative evidence and the retry contract allow it. Once no other delivery can commit, a separately confirmed corrected action may make a new intent. |
| Uncertain commit | **Outcome unknown** and “This save may have completed. Check its status before trying again.” For create/copy use “The project may have been created.” or “The copy may have been created.” | **Check status** via owner reconciliation. Show **Retry** only when OR-03 permits an exact same-ID/body/deadline delivery and the safe window is still provable. Disable other retries of that intent. No automatic replacement ID or fresh autosave of the same intent. |

A save is confirmed failed only when the application has authoritative noncommit evidence for the exact original intent and communicates it through the documented response or reconciliation mechanism. Database-fixture knowledge, server test instrumentation, an ordinary 404, expiry, matching fingerprint, or later rejection is not client proof. If internal rollback is known only to the harness, keep **Outcome unknown**. For create/copy, use the owner's operation lookup; for save, use owner-scoped reconciliation and the API's explicit `mutationOutcome: NOT_COMMITTED` only when its proof conditions hold. [API recovery](API_SPECIFICATION.md#authoritative-recovery-evidence).

Project-copy behavior uses the API's sole `POST /projects/{projectId}/copies` route. `{projectId}` identifies the source the user selected; success opens the distinct destination ID returned by the server. The user confirms the selected source and complete typed destination draft before dispatch. Do not present a copy-from-archive action; the Archive only state is read-only.

For recovery-case traceability, the pre-intent acknowledged copy is CPY-01 and its separate lost-acknowledgment reconciliation is CPY-11. OR-02 selected independent target validation under delegation, but ArchiveOnly-source copy remains unavailable until OR-07 establishes supported destination tuples and the relevant capability is activated. CPY-10 is HYPOTHETICAL_TEST_ONLY data for a future evidence-gated branch; it is not current capability.
- Save valid drafts even if construction validation blocks export. Validation and export eligibility never redefine persistence state.
- On application-controlled in-app navigation, closing a project/workspace, or starting another mutation while unknown, show: **“This save may have completed. Leaving does not cancel it. Check its status before starting another save.”** Actions: **Stay**, **Check status**, **Leave**. Stay retains the current view. Check status uses owner-scoped reconciliation and retains the original mutation identity. Leave navigates without canceling the request or changing its outcome; warn that local draft/recovery details may be lost. Do not start another mutation of the same intent or issue a replacement ID. A distinct action is available only after the original outcome is resolved or the user explicitly leaves the unresolved context; it must not be represented as retry/recovery of that intent.
- For page unload, the application may request a native `beforeunload` prompt only while an unknown mutation and recoverable local context remain. Do not promise exact browser wording or that a prompt will appear. Prompt display, suppression, dismissal, refresh, or navigation does not prove commit or noncommit. After reopening, retain **Outcome unknown** unless authoritative evidence resolves it; never infer cancellation.
- If the in-memory identity was lost, do not promise exact retry or mark it failed. Offer read-only owner-scoped checking where possible and keep the outcome uncertain unless evidence resolves it. Never expose the previous owner's context after account switch.
- Under the proposed owner-recovery protocol, every dispatched create/copy/save first has a server-persisted intent. On each authenticated app start and dashboard visit, load the owner's `GET /mutation-recovery` queue; do not rely on memory, session storage, local storage, or a browser tab for discovery. Do not claim this queue exists until the selected policies are reflected in a reviewed physical schema/API and the implementation, authorization and security gates pass.

For paged dashboard/recovery lists, a `400 VALIDATION_FAILED` cursor response follows the API's uniform restart guidance: discard the unusable page cursor, restart that list from page one, and retain the current screen context. Do not display token contents or treat the restart as a mutation retry. Cursor-backed recovery UI remains unavailable until OR-05 and recovery activation are approved and implemented.

For project revision pagination, the protected cursor is bound to the concrete project ID as well as owner, route, filters, sort and page size. If the authenticated owner is authorized for the requested project but submits a cursor minted for another project, the API returns generic `400 VALIDATION_FAILED` at `/cursor`; show the standard expired/invalid-page-cursor message and offer restart from page one. If the requested project is absent or belongs to another owner, ordinary authorization/not-found behavior takes precedence (`404 PROJECT_NOT_FOUND`) and must not reveal cursor or project existence. This is list navigation only; it never changes project state.
- Preserve the stable logical ID for the entire operation: CREATE/COPY use `operationId`; SAVE uses `requestId`. The immutable reservation response echoes that ID inside its typed identity; `intentId` locates the proposed recovery record. `X-Request-Id` equals the RFC `traceId` for one delivery only; each retry receives a new correlation value. Exact retries retain route ID, body, scope and immutable deadline. Never substitute `intentId` or a fresh ID.
- The proposed owner recovery view uses exactly `state=unresolved` or `state=recent`. `unresolved` includes PREPARED, IN_PROGRESS, and OUTCOME_UNKNOWN regardless of age. Under delegated OR-03 there is no RETRYABLE intent state. `recent` includes those nonterminal states plus retained COMMITTED/CLOSED_NOT_COMMITTED records with terminal `stateChangedAt >= E - 30 days`, inclusive. The horizon is selected policy; do not imply the view is implemented. Recent returns 503 if trusted non-regressing PostgreSQL E is unavailable; unresolved reads state without clock classification. Each page is snapshot-consistent, but traversal is live across pages and may reflect state transitions. Restart from page one for a current list; fetch a known `intentId` for current state. Retained terminal records outside the horizon are not guaranteed discoverable by a fresh session without a locator. An empty list or expired receipt never means failure. Reservation replay (`POST /mutation-intents`) returns the same immutable reservation DTO, not a business result; business receipt replay returns the mutation route's stored result.
- Recovery responses use only the complete API-declared `MutationRecoveryItem` union. COMMITTED shows **Saved**, **Project created**, or **Project copied** with the exact returned project/revision reference; PREPARED shows **Prepared — no mutation body accepted**; IN_PROGRESS shows **Processing**; OUTCOME_UNKNOWN shows **Outcome unknown**. Attempt-level NOT_COMMITTED is not represented as terminal intent state. CLOSED_NOT_COMMITTED shows **Save failed**, **Create failed**, or **Copy failed** only from the corresponding complete authoritative item. The `RETRYABLE` intent state is not used under delegated OR-03. Confirmed noncommit is terminal for that intent; no automatic or same-intent retry is offered. A later intentional action is a distinct mutation only after the terminal outcome is established and clearly shown. A reservation replay is not a mutation result; clients fetch the recovery item for current state. An unknown result uses: “This operation may have completed. Check its status before trying again.” A missing/expired/unavailable record uses: “No recoverable operation record is available. This does not establish whether the earlier action completed.” It offers no retry. A distinct intentional mutation after unresolved/expired evidence requires a separate, owner-approved disclosure and is not recovery of the earlier operation.
- Duplicate business delivery while the intent is actively processing presents **Processing** and offers status check only (`409 MUTATION_IN_PROGRESS`); it does not enqueue another attempt. An unresolved intent presents **Outcome unknown** and status check only (`409 MUTATION_OUTCOME_UNRESOLVED`); a missing receipt never enables retry. A terminal intent without a live receipt returns `409 MUTATION_INTENT_CLOSED` and directs the owner to its recovery item. Exact live receipt replay is handled before these state responses and returns the stored compact result. These proposed API behaviors remain gated by OR-01/OR-03 approval.
- For multiple entries, show the server's stable order and only the fields defined by the recovery response. Project deletion leaves no content to open; a committed tombstone is an outcome fact, not a restore action. Do not show another owner's operation data after account switch.
- On stale revision conflict, preserve the local draft and show choices to reload the latest saved state or create a separate project copy from the draft. Do not invent automatic field merging. Explain that reload discards the local draft only after explicit confirmation.
- If another tab/session saves newer state, surface conflict on next write or refresh; never silently overwrite.

### Retained archive without semantic decoder

For the proposed `200 ArchiveOnly` historical non-head response, show **Archive only** and the exact explanation: “The saved archive passed byte and metadata checks. Its meaning cannot be interpreted or edited here.” Make the read-only status visible beside the retained revision. Do not offer edit, copy-from-archive, validate, preview, instructions or export actions from this response. `SchemaUnavailable` uses a distinct unsupported-schema explanation; `HistoricalDecoderUnavailable` indicates an unexpected decoder incident and may offer only a read retry after service recovery. Corrupt/missing archives use the safe integrity error and are not described as verified. Never show these states for the current head.

### Validation, instructions, and export

1. Run deterministic server validation against the confirmed configuration.
2. Summarize counts by severity and state whether the design can be exported. Keep save status visually separate.
3. Selecting a finding focuses the relevant control or design object when possible; also expose a stable textual list with location/context and corrective action. Do not rely on color or canvas highlighting alone.
4. Warnings remain visible in instruction/export review. Blocking errors prevent export and explain what must change.
5. Construction instructions can be reviewed in a readable, ordered view and linked to panels/pages/placements. Provide structured alternatives to visual diagrams.
6. Export preview names the format and content. Start generation only when eligible. Show progress only if the service reports it; otherwise use an honest pending state. Success offers the completed download; failure explains retry and confirms no partial artifact is considered successful.

## Interaction and state conventions

- Keep a persistent project identity, studio name, revision/save status, and primary exit/navigation path in the workspace header.
- Show Undo only if the approved editor implementation supports it; this document does not add an undo-history requirement.
- Preserve the user's selected working view when opening an inspector, validation, or instruction detail. Panel open/closed preference is transient UI state; URL synchronization is a technical choice for implementation, not a product commitment.
- Use buttons for actions and links for navigation. Menus/dialogs have predictable Escape/Enter/Space behavior, focus return, and confirmation for destructive operations.
- Errors identify the affected field/object, cause, and next action. Async status uses polite announcements; blocking errors receive deliberate focus when submitted, not repeated disruptive announcements during editing.
- No functionality is communicated through color alone. Avoid hover-only actions and gesture-only operations.

## Responsive behavior

- **Desktop:** Full workbench with broad canvas, collapsible project rail, contextual tool controls, and right inspector. Canvas receives the largest share of width; inspector can collapse without losing access to its content.
- **Tablet landscape:** Maintain full editing capability. Use collapsible/overlay panels around a large canvas; controls meet touch target expectations and remain reachable without hover. Adapt placement and orientation to available space.
- **Tablet portrait/smaller screens:** Preserve complete core workflows through a single primary work surface plus clearly labeled panel switching or stacked sections. Do not reduce the product to a viewer. Provide non-drag controls for all essential canvas actions. Exact breakpoint behavior awaits prototype and usability review.
- Support browser zoom and text resizing. Prevent horizontal page overflow; allow deliberate, labeled scrolling inside long inspectors/lists. Respect safe areas where full-bleed layouts are used.

## Accessibility expectations

- Target WCAG 2.2 AA; this is a target, not verified conformance.
- Keyboard access to global navigation, project actions, forms, studio controls, canvas selection/operations, panels, dialogs, instructions, and downloads. Visible focus, logical order, no traps; return focus to dialog trigger on close.
- Every pointer/drag interaction essential to completion has a keyboard and tap/click or numeric/menu alternative. 3D/2D canvas must have a structured list/table and actionable textual controls.
- Semantic headings and landmarks, skip link to main content, labels and descriptions, inline field errors, announced save/validation/export updates, and a concise summary of findings.
- AA text/control/focus contrast; pair severity color with text/icon/shape. Do not use red/green alone to explain fit, validity, or inventory.
- Keep focus visible when panels scroll or overlays open. Dialogs contain focus and restore it predictably; do not autofocus on mobile without need.
- Respect reduced-motion preferences. Avoid nonessential animation and provide still/structured alternatives for meaningful motion.
- Use meaningful labels for all icon-only controls; hide decorative icons from assistive technology. Do not announce every viewport frame update.

## Unresolved UX inputs

See [OPEN_QUESTIONS.md](OPEN_QUESTIONS.md), [FEASIBILITY_PLAN.md](FEASIBILITY_PLAN.md), and [OWNER_DECISIONS.md](OWNER_DECISIONS.md). UX details requiring evidence or explicit owner input include supported dimension bounds/units and tolerance; Paper net layout conventions and panel movement affordance; exact Book stock/signature/blank-page/cover assumptions; Brick catalogue contents, grid units, rotations and stage grouping; final API/export bounds; export-generation progress behavior; responsive breakpoints and validated panel arrangement; brand typeface/color approval; account-deletion policy; and retention/storage of best-effort client drafts. No feasibility results document was present at this revision.

## Design handoff boundary

This deliverable specifies intended user behavior and screen requirements only. It does not implement components, styling tokens, studio algorithms, APIs, or production UI. Review and approve these UX documents before a subsequent design-system or frontend implementation step.

Recovery acceptance screens use only the synthetic values in [RECOVERY_ACCEPTANCE_FIXTURES.md](RECOVERY_ACCEPTANCE_FIXTURES.md). OR-02 selected independent destination validation under delegation, but ArchiveOnly-source copy remains unavailable until OR-07 establishes supported tuples and capability activation is verified; show the API-defined unavailable state, preserve the source, and create no destination.
