# MVR-VIS-02 state and requirements traceability

**Package:** MVR-VIS-02 v1.0  
**Status:** Prepared for owner disposition. No approval is recorded.  
**Visual artifact:** [`index.html`](index.html)  
**Normative sources:** [PRD](../PRD.md), [screen specifications](../SCREEN_SPECIFICATIONS.md), [UX flows](../UX_FLOWS.md), and [design system](../DESIGN_SYSTEM.md).

This matrix maps every screen in the V1 screen inventory to the reference atlas, required states, interactions, responsive expectations, and accessibility checks. It does not add behavior to the governing requirements. If a requirement leaves a value or behavior open, retain that open status.

## Screen and state coverage

| ID | Atlas section | Required state coverage | Intended behavior and interaction | Responsive and accessibility evidence to review |
|---|---|---|---|---|
| A1 Create account | Account lifecycle | Empty, client errors, submitting, generic accepted (`202`), rate limited, network/server failure | Collect email/password, allow paste/password manager, show generic next step without account enumeration | Narrow form at zoom and small viewport; labels, hints, error association, first-error focus, named password toggle, polite pending/result status |
| A2 Verify email | Account lifecycle | Ready, submitting, verified, expired/invalid/already-used, network failure | GET only presents confirmation; explicit button submits; resend is rate limited and generic; no session before verification | Explicit action and status heading; async result announced; no auto-submit |
| A3 Sign in | Account lifecycle | Initial, invalid credentials, verification required, throttled/unavailable, submitting, success | Preserve email on failure; use generic failure; navigate to projects only after success | Correct autocomplete, labels/errors, focus, paste/password manager support |
| A4 Request password reset | Account lifecycle | Empty, invalid format, submitting, generic accepted, rate limited, service/network error | Return the same acknowledgement regardless of account existence | Labeled email, polite status, visible result and focus behavior |
| A5 Set new password | Account lifecycle | Ready, field errors, submitting, success, invalid/expired/used token, service failure | Use single-use reset token; invalid/expired token offers a new reset request | Associated errors, first-invalid focus, password manager and paste support |
| A6 Change password | Account lifecycle | Initial, validation, submitting, success, incorrect current password, unavailable | Require current password; success communicates session revocation and next sign-in | Labels, autocomplete, keyboard order, async announcement |
| P1 Projects dashboard | Projects | Loading, populated, first-use empty, no search/filter results, list error, recovery panel loading/available/unavailable; sort/filter/search; destructive confirmation; cursor rejection | Owned-project list and project actions; recovery uses only declared `MutationRecoveryItem` states; no duplicate attempt for processing/unknown mutation | Table-to-stacked-row transition; persistent labels/actions, keyboard dialogs, accessible row names and live result count |
| P2 Create project | Projects | Initial, invalid name, selected studio, submitting, confirmed failure, outcome unknown, confirmed creation | Select exactly one studio; no cross-studio conversion; show the documented outcome state | Labeled radio group and name field; errors and selection not conveyed by color alone |
| W1 Project starter/setup | Setup | Empty, loading, no templates/results, suggestion success, ambiguous/unsupported, required-field error, template unavailable, service failure, confirmed setup | User reviews and confirms every suggested template and required value; ambiguous input asks for clarification | Single-column choices on narrow screens; labels include units; preview has equivalent text; controls work by keyboard |
| W2 Paper workspace | Studio workspace | Cuboid, triangular prism, square pyramid, and cube; initial/empty, editable, recomputing, saving/saved/failure/conflict/unknown, unsupported family, incomplete dimensions, invalid geometry, net unavailable, overlap/out-of-sheet, multi-sheet warning, viewport fallback | Show 3D model and 2D net from one confirmed design; whole-panel operations appear only if feasibility and approval allow | Main artifact remains primary; numeric/menu alternatives to canvas controls; structured panel/net list; status announcement |
| W2 Book workspace | Studio workspace | Saddle-stitch and pamphlet-stitch; page count outside 8–64 or not a multiple of four; unsupported profile; unresolved binding assumption; calculated layout, blocking finding, warning; shared save/recovery states | Show page/imposition layout, page IDs, explicit blanks and binding-specific details only when defined | 2D layout with structured page/leaf/sheet listing; binding selector labels both approved styles; controls keyboard operable |
| W2 Brick workspace | Studio workspace | Empty, catalogue loading/unavailable, selected part, placement preview, collision, incompatible connection, disconnected, valid assembly, viewport fallback; shared save/recovery states | Place/move/rotate/remove parts through canvas or structured operations; unknown inventory remains distinct from zero | Grid has text/list alternative; essential actions do not require drag or hover; findings name affected placements |
| W3 Materials/inventory | Materials | Loading, calculated, no design, inventory not entered, known zero, sufficient, shortfall, invalid value, calculation failure | Show derived requirements separately from user-entered availability; unknown is not zero | Semantic table/list with units and source; status not color-only |
| W4 Validation | Validation | Not evaluated, checking, no findings, warnings only, blocking errors, unsupported input, unavailable, stale result | Show findings and export eligibility tied to the revision evaluated; never imply a run occurred when status is `NOT_EVALUATED` | Summary announced once; severity text/icons; finding action keyboard accessible and focus only on deliberate action |
| W5 Instructions | Instructions | Loading, available, design blocked, stale revision, generation failure | Ordered steps link to generated panel/page/placement IDs; no completion tracking unless approved | Ordered-list semantics, text equivalent for diagrams, stable step headings, keyboard navigation |
| W6 Export preview | Export | Ineligible with blockers, eligible with warnings, generating only if progress is reported, complete/download, failure, stale revision, unsupported format | Show project/studio/revision, format and included artifacts before download; never claim a partial result is complete | Accessible preview description and format-specific download name; announce completion/failure |
| W7 Conflict recovery | Recovery | Stale revision conflict, preserved local draft, latest authorized revision, unknown save, status lookup, confirmed result | Offer documented reload or separate project copy for conflict; while outcome is unknown use exact copy and actions in `UX_FLOWS.md`; no new mutation identity | Exact in-app warning, consequence-specific action labels, keyboard dialog behavior, focus return |

## Shared interaction, responsive, and accessibility criteria

- Keep the shared frame stable across studios. Keep the artifact as the main visual focus.
- Show save state, construction validation, and export eligibility as separate facts.
- Use the exact recovery language and response mapping in `UX_FLOWS.md` and the API contract. Do not turn an unknown outcome into a confirmed failure.
- Show ArchiveOnly only for retained non-head history. Do not offer editing, validation, preview, derivation, or export for that state.
- At widths of at least 1200 px, show the full workbench. At 768–1199 px, collapse the project rail and keep the inspector available. At 767 px or less, show one main surface and explicit panel switching. These are design targets from `DESIGN_SYSTEM.md`, not release-validated breakpoints.
- Use semantic headings, landmarks, labels, keyboard focus, status announcements, and nonvisual alternatives. No essential action depends on color, drag, or hover.
- Assess contrast, zoom, keyboard operation, screen-reader output, and responsive behavior with separate methods. The atlas is not accessibility evidence.

## Unresolved inputs retained for owner or feasibility disposition

| Question | Why the atlas does not answer it | Required source/disposition |
|---|---|---|
| Exact Paper dimensions, stock, margins, tabs, net layout, supported operations, and multi-sheet behavior | Geometry and print behavior depend on approved tuples and independent feasibility results. | Paper reference author/checker and F-01/F-05 evidence, then owner disposition where policy remains open. |
| Book blank-page convention, signature capacity, marks, stock, cover/spine, and binding details | The two binding styles are in scope, but several production conventions remain provisional. | Book independent reference for the complete page-count matrix and owner disposition for unresolved product rules. |
| Brick catalogue, connector compatibility, collision meaning, inventory defaults, staging, and supply mapping | Synthetic probe data cannot establish real catalogue provenance or product compatibility. | Brick provenance steward, author/checker, required examples, and owner disposition of unsupported assumptions. |
| Template inventory, suggestion policy, error handling, and supported studio tuples | Do not invent template choices or unsupported behavior. | Approved PRD/contracts and later reference/implementation evidence. |
| Recovery queue activation, retry availability, and cursor activation | Existing contracts keep proposed capabilities behind their owner/security/implementation gates. | Approved recovery/API/security activation records; no design in this package enables them. |
| Exact production service messages, deployment progress, supported limits, or export formats by tuple | A visual reference cannot set API behavior or limits. | API contract and measured OR-07 evidence with owner disposition. |
| Account delivery providers, legal basis, jurisdiction, retention, and privacy contact | Those values require operational and legal review. | Qualified privacy review and recorded owner approval before participant contact or collection. |

## Owner review checklist

For each screen/state, record one of **Approve**, **Request changes**, or **Not assessable**. Check requirement coverage, hierarchy, labels, state distinctions, responsive intent, accessibility-visible expectations, and unresolved inputs. A reviewer must identify the exact screen/state and requirement for every requested change. Do not approve an unrepresented state by inference.
