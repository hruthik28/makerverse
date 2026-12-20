# Owner Visual Reference Delta — MVR-VIS-02 Scope Record

**Package ID:** MVR-VIS-02  
**Version:** 0.1 (scope inventory; superseded by MVR-VIS-02 v1.0)  
**Status:** Scope inventory retained as history. MVR-VIS-02 v1.0 design references are prepared and hash-pinned; owner disposition is pending.  
**Purpose:** Define the missing V1 screen/state design references and later implementation-state captures to submit separately. This document does not expand or revise MVR-VIS-01 v1.0.

## 1. Approval boundary

MVR-VIS-01 v1.0 and its detached manifest/disposition remain frozen. The owner approved only its seven specified captures and states. On 2026-12-10 the owner selected Option B: before Phase 7 entry, clearly labeled design references may cover not-yet-implemented screens/states, provided they are explicitly identified as non-product design artifacts and are not claimed as implementation evidence. After implementation, actual implemented-state visual review and owner disposition remain mandatory before release. This scope record itself contains no image bytes and is not eligible for approval. It does not imply that missing production screens/workflows exist.

Source inventory: [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md) sections A1–A6, P1–P2 and W1–W7; [PRD.md](PRD.md); [UX_FLOWS.md](UX_FLOWS.md). Existing seven-capture limitations are detailed in [MVR-VIS-01](OWNER_VISUAL_REFERENCE_PACKAGE.md) and remain unchanged.

## 2. Missing V1 capture scope

| Ref group | Required screen/state coverage for a future package | Existing MVR-VIS-01 coverage | Future capture evidence required | Current status |
|---|---|---|---|---|
| A1–A6 Account lifecycle | Create account: initial, validation, submitting, generic accepted, rate-limited and server/network error; verify-email success/expired/invalid; sign-in initial/error/rate-limit; reset request generic acknowledgement; set-password valid/expired/invalid; change-password initial/error/success. | None. | Captures only for real implemented states, with route, viewport, build identity and non-sensitive synthetic test state. | Not implemented/captured; do not fabricate or capture real email/account data. |
| P1–P2 Dashboard/create | Dashboard loading/populated/empty/no-results/error; search/filter/sort/pagination or recovery views only if implemented; row action confirmation; create form initial, validation, submission, success/failure. Add missing desktop/tablet/small viewports and responsive/orientation states. | VIS-01–03 are partial: desktop/small dashboard and small create form initial only. | State-by-viewport map, actual test data, route/actions, screenshot hashes; keep runtime/API assertions separate. | Partial; remaining cases not captured. |
| W1 Starter/setup | Browse/suggest/confirm template, required inputs, ambiguous/unsupported request, unavailable template, validation/error and responsive states. | None. | Versioned template/task inputs, route/state/viewport, visible limitations, and test build identity. | Not implemented/captured. |
| W2 Paper workspace | All four approved families (cuboid, triangular prism, square pyramid, cube), editable parameters, connected generated net, validation, materials, instructions, export preview/warnings/failure, save/recovery and responsive states. | VIS-04 shell only. | One row per approved task/state and viewport; actual outputs and hashes when available; independent feasibility results remain separate. | Production workflow not implemented/captured. |
| W2 Book workspace | Both approved binding styles, page/imposition states, blank slots, dimensions/marks, materials, instructions, export preview/warnings/failure, save/recovery and responsive states. | VIS-05 shell only. | State and viewport coverage for both styles, source build and test inputs. | Production workflow not implemented/captured. |
| W2 Brick workspace | Catalogue search/select, placement, rotation, connectivity/collision, inventory unknown vs zero, staging, parts list/PDF/CSV, save/recovery and responsive states. | VIS-06–07 shell-level tablet/small only. | State/viewport coverage with generic approved fixtures; never imply commercial availability from synthetic data. | Production workflow not implemented/captured. |
| W3 Materials/inventory | Loading, available, unknown/missing, stale, empty and error states; distinguish derived amount from user-entered availability. | No distinct captures. | Screens for states only after requirements and functionality are implemented. | Not implemented/captured. |
| W4 Validation | Clean, findings, blocked, unavailable, stale, loading and error states; show eligibility implications without claiming execution when not evaluated. | No distinct captures. | Exact result fixtures and status labels tied to the implemented API response. | Not implemented/captured. |
| W5 Instructions | Ordered steps, linked artifacts, warnings/blocked states, unavailable resource, and responsive navigation. | No distinct captures. | Capture actual instruction result, source revision, and accessible alternatives. | Not implemented/captured. |
| W6 Export preview | Eligible output, multi-sheet, warnings, capacity/format failure, stale revision and download progress/result. | No distinct captures. | Full actual preview and generated artifact metadata; validate content separately from appearance. | Not implemented/captured. |
| W7 Conflict recovery | Stale revision, conflict resolution, local-draft preservation, Outcome unknown, checking status, same-ID retry boundary and recovery result. | No distinct captures. | Synthetic isolated cases; exact user-visible text/action, request/result IDs, server state and route. | Not implemented/captured. |
| Shared chrome and accessibility-visible states | Consistent project/studio/save status; focus/keyboard states, dialogs, responsive navigation, zoom/contrast and nonvisual alternative references. | Partial static layout samples only. | Screenshots plus separate keyboard, screen-reader, contrast, zoom, and responsive test evidence; screenshots alone cannot pass accessibility. | Partial/not captured; accessibility approval separate. |

## 3. Capture and provenance manifest required for version 1.0

For each future reference record: reference ID; governing screen/workflow IDs; state and safe synthetic data; viewport/device class/orientation; source artifact and revision/hash; creation timestamp/timezone; evidence-run ID; file path, byte length and SHA-256; known limitations; and evidence class. For pre-entry design references, label **DESIGN REFERENCE — NOT IMPLEMENTED PRODUCT** on each artifact and in its manifest; identify source and authoring tool, and do not invent a route, runtime state, or build identity. For post-implementation captures, include the exact route/action, browser/version, application source revision and build hash. A hash establishes byte integrity, not visual correctness or behavior.

Create a detached manifest over the exact package document and all image bytes. Never overwrite an earlier version or silently replace an image. A changed capture requires a new package version and manifest; retain the original package and owner disposition. Do not include real credentials, private account details, participant identity, or personal data in capture fixtures.

## 4. Review and disposition criteria

Before pre-entry owner review, the package custodian must verify all manifest hashes, completeness against the applicable A/P/W inventory, provenance for every design artifact, accurate state/viewport metadata, and explicit non-product labeling. The owner then records **Approve / Request changes / Defer** with date, scope, conditions and rationale, limited to the exact package version and manifest hash. Missing, unrepresented, and rejected design states remain open. Pre-entry approval establishes design intent only. Before release, actual implemented-state captures must be reviewed against the shipped build; approval cannot be inherited from MVR-VIS-01 v1.0.

Visual disposition is not participant validation, independent usability review, accessibility certification, security review, feasibility evidence, production acceptance, release, or Phase 7 authorization.

## 5. Next action and dependencies

The separately versioned non-product design-reference package is [MVR-VIS-02 v1.0](MVR-VIS-02/README.md). Its exact file inventory is [`MVR-VIS-02/MANIFEST.sha256`](MVR-VIS-02/MANIFEST.sha256); the detached digest is `4247e5f386955f16a9acc73b6207d6a0424bf7ed11a9fe17c92819d9c4bf4d3e`. The owner disposition remains blank and pending. This does not authorize production implementation. Later implemented-state captures require the actual reviewed build and separate owner disposition before release. Full V1 scope and Paper → Book → Brick feasibility order remain unchanged.
