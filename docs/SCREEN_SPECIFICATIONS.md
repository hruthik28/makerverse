# MAKERVERSE Screen Specifications

**Status:** Design specification for owner review; no UI implementation has started  
**Scope:** V1 browser screens and major state variants for Paper, Book, and Brick  
**Source:** Approved product requirements and decisions; unresolved inputs are called out rather than invented.

## Shared application frame

Authenticated screens use a compact top bar for MAKERVERSE/project identity, current studio, save state, and primary project actions. The project dashboard and workspace share a clear route back to Projects. Workspace chrome remains stable across studios; editor tools and canvas content are studio-specific.

Use an artifact-led workbench rather than an admin-dashboard grid. At desktop sizes, reserve the main uninterrupted region for the working artifact. Secondary information belongs in contextual panels, tabs or disclosure sections. The proposal for palette, typography, and layout is in [UX_FLOWS.md](UX_FLOWS.md) and remains subject to owner review.

## Screen inventory

| ID | Screen | Primary purpose | Main entry |
|---|---|---|---|
| A1 | Create account | Register and explain email verification | Public entry |
| A2 | Verify email | Confirm link and complete registration | Email link |
| A3 | Sign in | Authenticate and return to projects | Public entry / sign-out |
| A4 | Request password reset | Request a generic reset acknowledgement | Sign-in link |
| A5 | Set new password | Complete single-use password reset | Email link |
| A6 | Change password | Change credentials in current account | Account menu |
| P1 | Projects dashboard | Find, open, create, rename, delete projects | Successful sign-in |
| P2 | Create project | Name a project and select its studio | Dashboard action |
| W1 | Project starter/setup | Select/browse/confirm template and required inputs | New project / incomplete setup |
| W2 | Unified project workspace | Edit and inspect the current design | Open project |
| W3 | Materials / inventory | Review computed requirements and optional availability | Workspace panel/tab |
| W4 | Validation results | Understand findings and export eligibility | Workspace panel/tab |
| W5 | Construction instructions | Review ordered build steps and linked artifacts | Workspace panel/tab |
| W6 | Export preview | Inspect eligible output and generate/download complete artifact | Workspace export action |
| W7 | Conflict recovery | Resolve stale revision while preserving local draft | Failed optimistic save |

## Account screens

### A1 — Create account

- **Purpose:** Collect email/password and set expectations about verification.
- **Layout/components:** Single-column form with MAKERVERSE identity, Create account heading, email field, password field with visibility toggle, password guidance, primary Create account button, Sign in link, and a concise “check email” follow-up region.
- **Interactions:** Submit; show password requirements; allow paste/password manager; navigate to sign in. Submission stays enabled until request begins, then shows pending state.
- **States:** Initial empty form; client validation errors; submitting; generic accepted state for `202`; network/server failure with retry; rate-limited response with wait guidance. The text must not disclose whether the address already has an account.
- **Responsive:** Narrow, readable form width; usable at zoom and mobile/tablet sizes.
- **Accessibility:** Explicit labels, `email` and `new-password` autocomplete, associated hints/errors, first-error focus, visible focus, password toggle with accessible name and state, polite submission status. Do not disable paste.

### A2 — Verify email

- **Purpose:** Complete email verification without consuming a token on a link preview GET.
- **Layout/components:** Clear link status, brief explanation, explicit Verify email button, resend/request-new-link action where appropriate, and sign-in link after success.
- **Interactions:** GET renders confirmation only; explicit POST consumes token. Resend is rate-limited and returns generic acknowledgement.
- **States:** Ready to verify; submitting; verified; expired/invalid/already-used with next step; network failure and retry. No session before successful verification.
- **Accessibility:** Status heading, button labels describe the action, announcements for async result, no auto-submit.

### A3 — Sign in

- **Purpose:** Start an authenticated session.
- **Layout/components:** Email and password fields, Sign in button, Forgot password link, Create account link, generic error region.
- **Interactions:** Submit and navigate to Projects on success. Preserve email on failure. Sign-in failures remain generic.
- **States:** Initial; invalid credentials; verified-account requirement; throttled/unavailable; submitting; success.
- **Accessibility:** Labels; `username`/`current-password` autocomplete; inline error association; visible focus; first relevant error focus; paste allowed.

### A4 — Request password reset

- **Purpose:** Request an email reset without revealing account existence.
- **Layout/components:** Email field, Send reset link button, return-to-sign-in link, generic acknowledgement region.
- **Interactions:** Submit email; display the same acknowledgement regardless of account state.
- **States:** Empty; invalid format; submitting; generic accepted; rate limited; service/network error with retry.
- **Accessibility:** Email label and autocomplete; polite status; do not move focus to a hidden result.

### A5 — Set new password

- **Purpose:** Set a new password using a single-use 30-minute reset token.
- **Layout/components:** New password and confirmation fields, requirements hint, Save new password button, token status and sign-in path.
- **Interactions:** Submit; on success route to sign-in with confirmation. Invalid/expired token offers a new reset request.
- **States:** Ready; field errors; submitting; success; expired/invalid/used token; generic service failure.
- **Accessibility:** `new-password` autocomplete, associated errors, focus first invalid field, allow paste and password managers.

### A6 — Change password

- **Purpose:** Change current account password.
- **Layout/components:** Current password, new password, confirmation, requirements, Save password button, cancel/close action.
- **Interactions:** Requires current password; successful change revokes existing sessions per security design and gives a clear next sign-in action.
- **States:** Initial; field/server validation; submitting; success; incorrect current password; unavailable.
- **Accessibility:** Correct autocomplete tokens, labels, error associations, focus order and announcement.

## Project management screens

### P1 — Projects dashboard

- **Purpose:** Find and manage owned projects.
- **Layout/components:** Page heading and Create project action; search by name; studio filter; sort selector (last edited, newest created, name); result list/table with name, studio, created and last edited; row actions Open, Rename, Delete; pagination only if approved API contract requires it. Proposed **Needs attention** panel uses explicit unresolved/recent views from the owner-scoped recovery endpoint, with operation status and only returned result metadata. The delegated recent boundary is terminal `stateChangedAt >= E - 30 days`, inclusive; unresolved states remain visible regardless of age. This panel remains a proposal and must not be represented as implemented before schema, API and security verification.
- **Interactions:** Search/filter/sort; open; inline or dialog rename; delete confirmation. Query/filter/sort should remain visible in URL if technically supported without changing API semantics; final URL behavior is an implementation decision.
- **States:** Loading; populated; first-use empty with create invitation; no search/filter results with clear action; list error with retry; proposed recovery-list loading/available/unavailable. Render only the complete API-declared `MutationRecoveryItem` variants. PREPARED is **Prepared — no mutation body accepted**; IN_PROGRESS is **Processing**; OUTCOME_UNKNOWN is **Outcome unknown**; COMMITTED shows its returned result; CLOSED_NOT_COMMITTED may show a confirmed failure; RETRYABLE is not an active state under delegated OR-03. Attempt-level NOT_COMMITTED is never shown as a final intent outcome. A reservation replay is not a mutation result. Missing/expired evidence remains unknown. Pagination limits remain feasibility candidates, not fixed UI requirements.

When a paged-list cursor is rejected with the API's uniform `400 VALIDATION_FAILED`, restart that list from page one and show the resulting list state; do not expose cursor text. This is list navigation, not a mutation retry. The cursor policy and recovery-list activation remain pending OR-05/OR-01/OR-03 approval.
- **Duplicate action behavior:** While IN_PROGRESS or OUTCOME_UNKNOWN, do not present an action that sends another attempt. Explain status checking; map the API's `MUTATION_IN_PROGRESS`, `MUTATION_OUTCOME_UNRESOLVED`, and terminal `MUTATION_INTENT_CLOSED` responses to the states above. No application retry is shown under delegated OR-03.
- **Responsive:** Table can become stacked rows while preserving labels and actions. Touch targets remain usable; avoid hiding essential actions behind hover.
- **Accessibility:** Search label; labeled filter/sort controls; semantic table/list; row actions have project-specific accessible names; live result count; keyboard-operable dialogs/menu.

### P2 — Create project

- **Purpose:** Create a named project in one approved studio.
- **Layout/components:** Project name field; three studio choices with plain-language descriptions (Paper, Book, Brick); primary Create project; Cancel/back.
- **Interactions:** User selects one studio and confirms. Create opens its starter/setup screen. No cross-studio conversion implied.
- **States:** Initial; missing/invalid name; selected studio; submitting; confirmed create failure, **Outcome unknown**, or confirmed creation. Apply the [exact recovery copy and actions](UX_FLOWS.md#save-validation-and-concurrency-recovery). A retired receipt never recreates deleted content.
- **Accessibility:** Studio choice uses labeled radio group; name field label; submit errors; selected state not color-only.

## Shared workspace

### W1 — Project starter and setup

- **Purpose:** Turn a blank project into a confirmed supported design.
- **Layout/components:** Project name and studio identity; supported examples/templates; optional short description input; suggestion list; required studio parameter form; contextual preview when available; Continue to editor.
- **Interactions:** Browse templates or request bounded deterministic suggestions. User confirms every template and required value. Ambiguous text asks for clarification; unsupported requests explain limits and alternatives. No hidden auto-selection.
- **States:** Empty project; template loading; no templates/results; suggestion success; ambiguous/unsupported response; required-field errors; template unavailable; setup service failure; confirmed design.
- **Responsive:** Single-column choices with preview below/alongside; parameter groups remain usable at tablet width.
- **Accessibility:** Semantic choice controls; all required inputs labeled with units; errors associated; keyboard-operable examples and preview has equivalent text.

### W2 — Unified project workspace

- **Purpose:** Make the supported artifact and its derived construction information editable and inspectable from one project.
- **Desktop layout:**
  - **Header:** Projects link; project name; studio label; saved/unsaved/saving/confirmed failure/conflict/**Outcome unknown** status; explicit Save; validation summary; Export.
  - **Project navigation rail:** Setup/design, Materials, Validation, Instructions. Keep narrow/collapsible and give it accessible labels. No folders or multi-project tree.
  - **Tool region:** Studio-specific operations and numeric alternatives.
  - **Canvas/viewport:** Largest region; primary view selector; zoom/fit controls where supported; selection context; nonvisual structured alternative.
  - **Inspector:** Contextual properties and results; collapsible groups for parameters, materials/components, findings, and selection details. Preserve access when collapsed through named panel navigation.
  - **Footer/status row:** Selected object/context, view state, keyboard help, and transient operation result. Avoid duplicating top-level save state with conflicting wording.
- **Core interactions:** Edit supported inputs; inspect derived view; select entities; perform supported operations; open any result panel; save explicitly or rely on checkpoint autosave; route to export preview. State reflects the backend-confirmed revision. Apply the [recovery state contract](UX_FLOWS.md#save-validation-and-concurrency-recovery). For application-controlled in-app navigation while outcome is unknown, use exact warning copy “This save may have completed. Leaving does not cancel it. Check its status before starting another save.” with **Stay**, **Check status**, and **Leave**. Any native browser unload prompt is conditional and browser-controlled; the app promises neither exact wording nor display.
- **Core interactions:** Edit supported inputs; inspect derived view; select entities; perform supported operations; open any result panel; save explicitly or rely on checkpoint autosave; route to export preview. State reflects the backend-confirmed revision. Apply the [recovery state contract](UX_FLOWS.md#save-validation-and-concurrency-recovery), including fresh-session reconciliation from the proposed server queue only after owner approval and implementation. For application-controlled in-app navigation while outcome is unknown, use exact warning copy “This save may have completed. Leaving does not cancel it. Check its status before starting another save.” with **Stay**, **Check status**, and **Leave**. Any native browser unload prompt is conditional and browser-controlled; the app promises neither exact wording nor display.
- A user-confirmed conflict copy uses the single `POST /projects/{projectId}/copies` route, where `{projectId}` is the authorized source and success opens the distinct destination project returned by the server. There is no archive-copy control or singular `/copy` alias.
- **Shared states:** Initial workspace loading; editable; recomputing; saving; saved; confirmed save failure; **Outcome unknown** with owner-scoped **Check status** and conditional same-ID **Retry**; stale revision conflict; validation pending; valid with warnings; blocked; unsupported operation; empty/initial design; recoverable viewport/render failure with structured view fallback; project unavailable/unauthorized with safe not-found treatment. A retained-history `ArchiveOnly` response shows a read-only **Archive only** marker and the [integrity/semantic-limit explanation](UX_FLOWS.md#retained-archive-without-semantic-decoder), with no edit/preview/validation/export action. It is never a current-head state.

Recovery case note: CPY-11 models copy outcome reconciliation after a lost acknowledgment; it does not add a UI action or enable recovery before the proposed API is approved. OR-02 policy is selected under delegation, but ArchiveOnly-source copy remains unavailable until OR-07 tuple evidence and activation; CPY-10 remains synthetic conditional test coverage only.
- **Responsive:** Desktop broad canvas; tablet panels collapse into labeled drawers/switchable sections while retaining full workflows; smaller tablet layout keeps one primary work surface and clear route to all controls. Do not require drag or hover.
- **Accessibility:** Landmarks and skip link; heading hierarchy; canvas descriptive name and concise summary; equivalent lists/tables and operations; keyboard selection/operation alternatives; focus-visible; polite save/validation announcements; errors/findings reachable outside canvas; reduced motion.

#### Paper workspace variant

- **Primary view:** Switch between interactive 3D model and generated 2D net; display panel IDs, cut/fold marks, tabs, and fit/layout. The two views derive from one confirmed model.
- **Tools/properties:** Shape family and model dimensions; paper stock category/name/GSM/thickness; sheet size, orientation, margins; supported net-level whole-panel movement/rotation only if relationship-preserving behavior is feasible and approved. Do not expose face reshaping.
- **Canvas controls:** Rotate/zoom/inspect in 3D; inspect/fit net in 2D; numeric/menu alternatives for view changes and any panel adjustment. Exact controls depend on feasibility evidence.
- **States:** Unsupported family not offered; incomplete dimensions; invalid geometry; net not derivable; overlap/out-of-sheet; multi-sheet fit warning; valid single/multi-sheet result; viewport unavailable with structured panel/net list.

#### Book workspace variant

- **Primary view:** 2D page-imposition/spread layout with page identifiers, fold/binding marks and explicit blank pages. No 3D viewport requirement.
- **Tools/properties:** Finished size (A5/A6/supported custom), printed page count, stock, validated binding configuration. Binding selector always distinguishes Saddle-stitch and Pamphlet-stitch.
- **Context/results:** Leaves, sheets, signatures, blank positions, cover/spine dimensions with visible assumptions, binding-specific materials and instructions.
- **States:** Page count outside 8–64 or not a multiple of four; unsupported size/profile; binding assumptions unavailable; required blank pages shown; calculated layout; blocking finding; warning.

#### Brick workspace variant

- **Primary view:** Interactive 3D assembly on a visible grid with selection and placement feedback; nearby structured placement list.
- **Tools/properties:** Searchable catalogue; part/color selection; placement, move, supported rotation, stacking and removal; numeric/menu alternatives; supported template/empty-surface start.
- **States:** Empty surface; catalogue loading/unavailable; selected part; placement preview; collision; incompatible connection; disconnected component; valid assembly; viewport failure with placement table alternative. Never label validation as structural safety.

### W3 — Materials and inventory

- **Purpose:** Compare derived material/part requirements with available values when the studio supports them.
- **Layout/components:** Structured table/list with item, unit, required amount, available amount, missing amount, and source/assumption where applicable. Paper and Book show deterministic estimates explicitly described as approximate. Brick shows required quantities always and optional entered stock by part/color.
- **Interactions:** Edit supported manual inventory values for Brick; unknown is represented as unknown until entered. No inventory requirement before designing or exporting.
- **States:** Loading; calculated; no materials yet; inventory not entered; known zero; sufficient; shortfall; invalid inventory value; calculation failure.
- **Accessibility:** Semantic table headers; units in labels; unknown distinct in text; status communicated without color.

### W4 — Validation results

- **Purpose:** Explain what is valid, what needs attention, and whether export is currently eligible.
- **Layout/components:** Summary status; error and warning counts; grouped finding list with severity, title, affected field/object, explanation, and next action; Export eligibility statement.
- **Interactions:** Selecting a finding focuses the relevant editor control/object when possible. Provide a text-first route if the canvas cannot focus an object.
- **States:** Not yet checked; checking; no findings; warnings only/export allowed; blocking errors/export unavailable; unsupported input; validation unavailable/stale result. Mark results against the revision they describe.
- **Accessibility:** Severity text/icons; summary announced once; finding links/buttons are keyboard-operable; focus moves only on deliberate user action or failed form submission.

### W5 — Construction instructions

- **Purpose:** Review a complete ordered build plan tied to actual generated panels/pages/placements.
- **Layout/components:** Numbered steps; text action; required materials/tools where defined; diagram or highlighted target; cross-reference identifier; previous/next step or step list. Visual sequence has a structured text equivalent.
- **Interactions:** Navigate steps by keyboard; choose a step to inspect the matching object in workspace when possible. No completion tracking is implied unless approved separately.
- **States:** Loading; available; no valid instructions because design is blocked; stale for current revision; generation failure with retry.
- **Studio variants:** Paper panel-mapped assembly; Book fold/nest/staple or hole/pierce/sew/finish steps; Brick numbered stages tied to placements and parts.
- **Accessibility:** Ordered list semantics; meaningful diagram descriptions; no instruction encoded only by color or spatial highlighting; stable step headings.

### W6 — Export preview

- **Purpose:** Confirm the content and format of a complete artifact before generation/download.
- **Layout/components:** Project/studio/revision identity; format and included files/pages summary; applicable warnings; preview of PDF/SVG/CSV content where available; primary Generate/Download action.
- **Interactions:** Open from workspace. Blocking validation prevents generation. Warnings remain visible. For multi-sheet SVG, disclose ZIP with per-sheet SVGs and manifest. Brick offers staged PDF and CSV. Paper/Book offer printable PDF/SVG and instructions as defined by their contracts.
- **States:** Not eligible with actionable blockers; eligible with warnings; preparing/generating (only claim progress if reported); complete/download available; failed with retry; stale revision requiring refresh; unavailable format explicitly explained.
- **Accessibility:** Format labels and preview descriptions; download action names format; result status announced; ensure file content has accessible text structure where applicable.

### W7 — Save conflict recovery

- **Purpose:** Protect local work when a revision is stale.
- **Layout/components:** Clear conflict explanation, local draft timestamp/state, latest saved revision information that is authorized to this owner, and two explicit choices: Reload latest saved state; Create separate project copy from local draft. Secondary cancel/back keeps the draft.
- **Interactions:** Reload requires confirmation because it discards local draft. Copy preserves draft as a separate project. No automatic merge.
- **States:** Conflict detected; copy in progress, confirmed success, confirmed failure, or **Outcome unknown** with the [same recovery actions](UX_FLOWS.md#save-validation-and-concurrency-recovery); reload confirmation; reload success/failure; local draft unavailable with explicit explanation.
- **Accessibility:** Focus moves into dialog, trap is correctly managed, close returns focus; action labels state consequences; errors announced.

## Destructive-action confirmation

Project deletion uses a modal that identifies the project by name and states that project content/revisions are permanently deleted. It also discloses approved retention of content-free create/copy receipts for 30 days. Primary action is explicitly named Delete project; cancel is the safe default. Dialog closes with Escape unless deletion is in progress; focus returns to the triggering action. Deletion cannot be undone.

## Global responsive and accessibility requirements

- Desktop is primary, but tablets support complete core workflows in landscape and portrait where practical. Do not imply mobile phone parity beyond the required tablet target; ensure public/account forms remain usable at narrow widths.
- At tablet widths, replace persistent dual sidebars with reachable panels or labeled switches while keeping artifact space dominant. Exact breakpoints and panel behavior require design validation.
- All controls have visible focus, keyboard operation, semantic names, and touch-friendly targets. Avoid hover-only tools and drag-only tasks. Browser zoom and text resizing remain usable.
- Use semantic buttons/links/labels/headings/tables; identify async updates with restrained live regions; avoid noisy repeated announcements from canvas updates.
- Meet WCAG 2.2 AA target contrast; pair color with text/icon/pattern; support reduced motion. Canvas/3D includes structured alternatives.
- Long project names, template labels, findings, and item descriptions wrap or truncate accessibly without hiding essential meaning. Units and number formats should be locale-aware in implementation.

## Open decisions and feasibility dependencies

This screen inventory deliberately leaves unresolved details open: exact dimensions and numeric limits; Paper unfolding/layout/print behaviors; Book signature, stock and cover/spine assumptions; Brick catalogue/grid/rotation/connection/stage design; final export limits and whether generation can expose progress; hosting/email availability and failure timing; retention of client recovery drafts; exact viewport breakpoints; final brand type and color. See [UX_FLOWS.md](UX_FLOWS.md), [OPEN_QUESTIONS.md](OPEN_QUESTIONS.md), and [FEASIBILITY_PLAN.md](FEASIBILITY_PLAN.md). The T08–T10 results added on 2026-12-06 are bounded software probes only; they do not resolve these product decisions or close feasibility gates.

## Review boundary

These are proposed screen behaviors for approval and later implementation planning. They do not claim that any screen exists or passes live-browser verification. No design system, algorithm, API, or application code is implemented by this document.

Recovery test fixtures are centralized in [RECOVERY_ACCEPTANCE_FIXTURES.md](RECOVERY_ACCEPTANCE_FIXTURES.md); these are not production data or approved policy values. ArchiveOnly-source copy remains unavailable until feasibility establishes a supported tuple and activation is recorded; it must not render as enabled.

On project revision lists, a cursor reused for another accessible project produces the same page restart treatment as any invalid cursor: retain the screen, clear the page cursor, and offer “Restart from first page”. Do not show the cursor claim, project ID embedded in it, or reason for mismatch. A foreign/inaccessible project continues to show the ordinary not-found state. This cursor-backed behavior remains proposed and unimplemented pending OR-05.
