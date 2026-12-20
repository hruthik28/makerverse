# Owner Visual Reference Review Package

**Package ID:** `MVR-VIS-01`  
**Version:** 1.0  
**Status:** Ready for owner disposition; no disposition recorded  
**Purpose:** Review the exact currently available prototype captures against approved V1 product and screen requirements. This package is a visual-reference discussion artifact, not approval of product contracts, implementation, accessibility conformance, feasibility, or release.

## 1. Review boundary

The source requirements are [PRD.md](PRD.md), [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md), and [UX_FLOWS.md](UX_FLOWS.md). The seven captures below are Playwright prototype screenshots stored under `frontend/test-results/visual/`. They are a partial presentation sample. A capture does not prove that the represented workflow is implemented, connected to production services, or behaves correctly in other states.

The package contains seven identified image files and their SHA-256 digests. The hash pins the image bytes reviewed. If an image is regenerated or edited, create a new package version and hash inventory; do not silently replace a reviewed image under the same package version. Current review status is **not reviewed / no owner decision recorded**.

## 2. Version-pinned reference inventory

| Ref | Artifact | SHA-256 | Viewport class | Screen mapping | What this capture can support | Limits / missing states |
|---|---|---|---|---|---|---|
| VIS-01 | [`dashboard-desktop.png`](../frontend/test-results/visual/dashboard-desktop.png) | `A9ABAD470B2DC481F9F2D8B0A5668CCE0B06A5D77611940E5DCE6697146AC456` | Desktop | P1 Projects dashboard | Layout and information hierarchy discussion for the captured dashboard state | Does not cover loading, empty, no-results, list error, recovery panel, pagination, row-action confirmation, keyboard focus, or authenticated production behavior. |
| VIS-02 | [`dashboard-small.png`](../frontend/test-results/visual/dashboard-small.png) | `38655650602B4C24AA1571A234EBB2223CEFCD4BB15607BBF09F849E7DF8F645` | Small viewport | P1 Projects dashboard | Responsive hierarchy discussion for the captured dashboard state | Does not establish tablet workflow completion, orientation behavior, touch-target compliance, list overflow behavior, or any alternate state. |
| VIS-03 | [`create-project-small.png`](../frontend/test-results/visual/create-project-small.png) | `D1BD48AD47881830F62021563D6B070EF8FB01CB9BE9A7AC8392E9885993CAEB` | Small viewport | P2 Create project | Form and studio-choice presentation discussion for the captured state | Does not establish validation/submission/error states, keyboard/screen-reader behavior, or project-creation API behavior. Desktop/tablet captures are absent. |
| VIS-04 | [`paper-workspace-desktop.png`](../frontend/test-results/visual/paper-workspace-desktop.png) | `64DC9D52047EF046D8C19F6A50FF8F6AE8291C3D58DAF863E1B021D52DE9A0ED` | Desktop | W2 workspace, Paper presentation | Artifact-led workspace composition discussion | Does not establish geometry/net calculations, save/recovery, validation, instructions, materials, export, editing, or the four-family workflow. No tablet/small capture or state variants. |
| VIS-05 | [`book-workspace-desktop.png`](../frontend/test-results/visual/book-workspace-desktop.png) | `BE4DE91A5106D52A67D1E6822D4AA0560A0FCD733F52A57C6B4D466A6D32D5C1` | Desktop | W2 workspace, Book presentation | Artifact-led workspace composition discussion | Does not establish page imposition, either binding workflow, materials, validation, instructions, export, or responsive behavior. No state variants. |
| VIS-06 | [`brick-workspace-tablet.png`](../frontend/test-results/visual/brick-workspace-tablet.png) | `2197B3CB3057CE74E385C972F2CF64E98B20C84BBB664A0D2A8D25EDF9260066` | Tablet | W2 workspace, Brick presentation | Workspace composition discussion at the captured tablet size | Does not establish tablet completion of core workflows, rotation/placement controls, inventory, staging, validation, export, touch behavior, or accessibility. |
| VIS-07 | [`brick-workspace-small.png`](../frontend/test-results/visual/brick-workspace-small.png) | `1B06DA89291C41A5F21CE6C36114F3089C30E7542376DE33A65FDB4D317D9EE2` | Small viewport | W2 workspace, Brick presentation | Responsive composition discussion for the captured screen | Does not establish the complete workflow or other responsive states. |

The source-controlled capture procedure is [`frontend/tests/prototype.spec.ts`](../frontend/tests/prototype.spec.ts), with Chromium and a 1.65.2 Playwright package pinned by [`frontend/playwright.config.ts`](../frontend/playwright.config.ts) and `frontend/package-lock.json`. The exact source-test provenance recoverable from that code is:

| Ref | Source test | Route at capture | Viewport | Captured state |
|---|---|---|---|---|
| VIS-01 | `dashboard filters sample projects and creates a local project in a chosen studio` | `/` | 1440×960 | Seeded dashboard, before filter interaction. |
| VIS-02 | `tablet and small-screen workspace retain a readable canvas and reachable inspector` | `/` | 390×844 | Dashboard returned to after the small-screen Brick workspace. |
| VIS-03 | `tablet and small-screen workspace retain a readable canvas and reachable inspector` | `/#/new` | 390×844 | Create-project form opened from “New project”; before submission. |
| VIS-04 | `studio workspace navigation keeps sample content explicitly nonfunctional` | `/#/workspace/p1/paper` | 1440×960 | Paper sample workspace on initial navigation. |
| VIS-05 | `dashboard filters sample projects and creates a local project in a chosen studio` | `/#/workspace/local-<Date.now()>/book` | 1440×960 | Newly created local-only “Pocket journal” Book workspace; sample review and save/export limitations are visible. The generated local ID is not recoverable from the screenshot. |
| VIS-06 | `tablet and small-screen workspace retain a readable canvas and reachable inspector` | `/#/workspace/p3/brick` | 900×900 | Brick sample workspace with inspector open. |
| VIS-07 | `tablet and small-screen workspace retain a readable canvas and reachable inspector` | `/#/workspace/p3/brick` | 390×844 | Brick sample workspace with inspector open. |

The source proves the route, viewport, and action sequence, but not the actual browser build revision, capture date, runtime-generated local ID, or an archived Playwright trace. Those facts are unavailable and are not inferred. The browser is configured as Chromium; the package version is 1.65.2. The detached [`OWNER_VISUAL_REFERENCE_PACKAGE_MANIFEST.txt`](OWNER_VISUAL_REFERENCE_PACKAGE_MANIFEST.txt) pins this document and all seven image bytes. The manifest digest is the package-manifest value to copy into the owner disposition record; it is intentionally detached to avoid a self-referential hash.

## 3. Requirement map and package gaps

The owner should assess the captures against these approved requirement groups:

| Requirement group | Governing source | Available visual reference | Not represented by this package |
|---|---|---|---|
| Shared application frame, navigation, saved-state hierarchy | `SCREEN_SPECIFICATIONS.md` shared frame and W2; `PRD.md` common project workflow | VIS-01, VIS-04–VIS-07, partial | Sign-in/session states; save pending, confirmed failure, conflict, Outcome unknown; focus/keyboard states; consistent shared frame across all three studios. |
| Account lifecycle | `SCREEN_SPECIFICATIONS.md` A1–A6; `PRD.md` account/security requirements | None | Registration, verification, sign-in, reset, password change, error/rate-limit states. Mark **not captured**. |
| Dashboard and project creation | `SCREEN_SPECIFICATIONS.md` P1–P2; `PRD.md` dashboard/common workflow | VIS-01–VIS-03, partial | Empty/loading/error/no-results states, dialogs, complete responsive coverage, owner-scoped recovery list. |
| Starter/setup | `SCREEN_SPECIFICATIONS.md` W1; `PRD.md` template confirmation and bounded suggestions | None | Supported template browse/suggestion, required inputs, ambiguous/unsupported request, unavailable template, validation and responsive states. Mark **not captured**. |
| Paper workflow | `PRD.md` Paper Studio and export requirements; `SCREEN_SPECIFICATIONS.md` W2–W6 | VIS-04, shell-level only | Cuboid, triangular prism, square pyramid, cube; editable parameters; generated net; validation; materials; instructions; export preview and failure/warning states; tablet states. |
| Book workflow | `PRD.md` Book Studio; `SCREEN_SPECIFICATIONS.md` W2–W6 | VIS-05, shell-level only | Saddle-stitch and pamphlet-stitch; imposition, blanks, dimensions, marks, materials, instructions, exports and their states. |
| Brick workflow | `PRD.md` Brick Studio; `SCREEN_SPECIFICATIONS.md` W2–W6 | VIS-06–VIS-07, shell-level only | Catalogue search, placement/rotation alternatives, connection/collision findings, inventory unknown-vs-zero, staging, parts list/PDF/CSV, errors/warnings. |
| Shared materials/validation/instructions/export/conflict recovery | `SCREEN_SPECIFICATIONS.md` W3–W7 | None as distinct screen/state captures | W3, W4, W5, W6, W7 and their loading, success, blocked, stale, unavailable and recovery states. Mark **not captured**. |
| Accessibility and responsive behavior | `PRD.md` accessibility/responsive requirements; screen-spec accessibility bullets | VIS-02, VIS-03, VIS-06, VIS-07 only as visual samples | Keyboard-only focus, screen-reader output, zoom, contrast, touch targets, orientation, nonvisual alternatives, and automated/manual accessibility evidence. A screenshot cannot establish these. |

The application is currently a presentation prototype for the covered surfaces. Do not label any absent screen or state as visually approved. The full V1 screen inventory is A1–A6, P1–P2 and W1–W7; this seven-capture package is not a complete inventory review.

## 4. Review criteria

For each reference, record findings against the applicable approved screen and product requirements:

1. **Scope and truthfulness:** the screen describes approved V1 behavior and does not imply a feature is implemented when it is only proposed or represented by static prototype data.
2. **Workflow coverage:** the primary action, next step, back/cancel path, and important state are apparent.
3. **Hierarchy and focus:** the artifact or task is primary; project/studio identity, status, controls, and supporting information have a clear order.
4. **Labels and terminology:** names, units, status, errors, and action labels match product contracts; no ambiguous icon-only essential action.
5. **State communication:** saved/unsaved, loading, error, validation, warnings, and recovery states are not conflated. Outcome unknown must not appear as confirmed failure.
6. **Responsive layout:** content and actions remain understandable at the recorded viewport; no essential action is lost or dependent on hover/drag.
7. **Cross-studio consistency:** shared application frame and interaction patterns are coherent while studio controls remain appropriate to each domain.
8. **Accessibility review referrals:** record visible concerns, but assess keyboard, screen-reader, contrast and zoom requirements through separate accessibility procedures. Visual approval does not certify accessibility.
9. **Known omissions:** missing routes, states, and unresolved product conventions are explicitly recorded; do not invent a decision in the review.

Reviewers should attach issue IDs to the package reference and exact screen/state/viewport. For each finding, give requirement reference, observed evidence, impact, requested change or rationale to retain, and disposition. If the capture does not expose enough evidence, mark **Not assessable from this reference**.

## 5. Owner disposition record

Complete one record for this exact package version. An owner decision applies only to package `MVR-VIS-01`, version 1.0 and its seven listed hashes. It does not approve implementation, accessibility conformance, detailed contracts, feasibility, participant validation, release, or Phase 7.

```text
Package ID/version: MVR-VIS-01 / 1.0
Package manifest SHA-256 (see detached manifest file above): ____________________
Owner name/role: ____________________
Decision (choose exactly one): APPROVE / REQUEST CHANGES / DEFER
Decision date and timezone: ____________________
Scope of disposition: ____________________
Conditions or change-request issue IDs: ____________________
Rationale: ____________________
Owner confirmation/reference: ____________________
Recorded by/date: ____________________
```

### Change-request record

```text
Issue ID: ____________________
Reference ID and image SHA-256: ____________________
Requirement/source section: ____________________
Screen/state/viewport: ____________________
Observed issue and evidence: ____________________
Requested change: ____________________
Priority and rationale: ____________________
Owner disposition: ACCEPT / REJECT / DEFER
Disposition rationale/date: ____________________
Replacement package version/hash (if later produced): ____________________
```

### Approval record

No approval is recorded by this document. The approval fields above are intentionally blank. The owner must provide an explicit decision after reviewing the pinned captures and limitations. Silence, prior discussion, test completion, or a populated template does not constitute approval.

## 6. Package custody and next action

The package custodian should preserve all seven original image files unchanged and verify the detached manifest immediately before review. Route/state/viewport provenance above is source-derived; missing runtime revision/date/trace metadata remains a limitation. Add requested replacement captures as a new package version and keep version 1.0 intact.

**Next action:** the owner reviews the seven hash-pinned references, uses the change-request form for specific issues, and returns exactly one disposition in the record above. Missing screen/state captures remain open and must not be represented as approved. No visual-reference approval, participant validation, feasibility pass, OR-08 closure, Phase 7 authorization, or release acceptance is claimed here.
