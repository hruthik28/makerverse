# WP11 AI-only visual evaluation

## Scope and disposition

This is an internal, AI-assisted analytical evaluation of selected saved screenshots and automated checks. It uses synthetic test states, with no participant observation or independent human review. The [owner decision](OWNER_DECISIONS.md#owner-decision--ai-only-v1-acceptance-model--2026-12-10) preserves separate owner visual disposition. WP11 remains **IN PROGRESS / NOT ACCEPTED**. The [item index](closure/visual-review.json) records pending owner dispositions and the [review instructions](closure/visual-review.md) describe the controlled record. No owner decision is inferred here.

## Method

Codex inspected the stored images listed below against the [MVR-VIS-02 traceability matrix](MVR-VIS-02/STATE_AND_TRACEABILITY.md), looking for readable labels, distinction between sample and calculated data, visible actions, navigation, and overlapping or clipped content. The images are local Playwright captures with synthetic state. This review is selective. It does not establish the usability of all states or all viewports. The [archive verifier](closure/visual-archive-verify.py) checks all 229 archived entries for file size, SHA-256, PNG integrity and source identity format, and checks dimensions where a viewport is known or inferable. Run `python -B docs/closure/visual-archive-verify.py` from the repository root. The [current review verifier](closure/visual-verify.py) checks 89 indexed items with `python -B docs/closure/visual-verify.py`.

The archive comprises five manifests, including repeated captures. Of 229 entries, 19 have a valid recorded viewport, 180 matrix entries have viewport inferred from the filename and test configuration, and 30 selected captures lack recorded viewport metadata. Hashes establish file integrity, and historical source identities are operator-supplied. They do not independently establish the current source or browser version. Full-page image height can exceed viewport height. The three [current Brick captures](evidence/acceptance-gates-20261219/brick-caption/captures.json) apply to the sample caption only. Their source-set identity is recorded in the [campaign manifest](evidence/acceptance-gates-20261219/manifest.json).

| Archive manifest | Entries | Manifest SHA-256 |
|---|---:|---|
| [Campaign](evidence/wp11-20261218-campaign/manifest.json) | 15 | `cc8c665f6d49b2d9a883908856054c04dcb1e6acfefcf4a0ef2cc5ea0cb09633` |
| [Campaign matrix](evidence/wp11-20261218-campaign-matrix/manifest.json) | 60 | `8e89514d937b6fbe59d616a8279885860936c2d6053f7c1418ef223955365482` |
| [Final](evidence/wp11-20261218-final/manifest.json) | 15 | `2a1d029b488a259b0b257ab4244ea834f88491677171ea3766b43ce2706e5daa` |
| [Integrity](evidence/wp11-20261218-integrity/manifest.json) | 79 | `bcec2543a30e6cc0904214623e9da5c2122e26f7150f0e3ef8a56871c7cf3463` |
| [Matrix](evidence/wp11-20261218-matrix/manifest.json) | 60 | `da8d636e5a69658f546cc60cfdf0f533ef92d87b6618eee879ff65f54f4172aa` |

## Selected analytical findings

| Reference and synthetic input | Observed result | Internal assessment and limit |
|---|---|---|
| P1, [dashboard desktop](evidence/wp11-20261218-integrity/dashboard-desktop.png), sample projects | Search, studio and sort controls appear alongside named rows and actions. Prototype status is visible. | Consistent with the sample dashboard intent. Live first-use and filtered states need their own evidence. |
| P1, [authenticated empty listing](evidence/wp11-20261218-integrity/projects-authenticated-empty.png) | Empty state identifies the absence of saved projects and the creation form explains shell-only scope. | Consistent with empty-state intent. One historical capture does not cover every responsive state. |
| P2/W7, [rename conflict](evidence/wp11-20261218-integrity/project-rename-conflict.png), stale rename | Conflict explanation and reload action are visible alongside the entered name. | Feedback is discernible. Capture predates the later focus and styling checks; use the browser journey for interaction evidence. |
| W2 Paper, [390 px sample](evidence/wp11-20261218-integrity/matrix-paper-workspace-390.png) | Sample and uncalculated labels appear above the illustrative net; properties remain reachable through a toggle. | Sample scope is clear. A general Paper workspace remains unrepresented and gated. |
| W2 Book, [900 px sample](evidence/wp11-20261218-integrity/matrix-book-workspace-900.png), [390 px calculation](evidence/wp11-20261218-integrity/book-calculation-390.png) | The sample shows page positions. The calculation form labels units, groups margins and states its temporary scope. | Consistent with calculation intent. The sample does not establish a full persisted Book workspace. |
| W2 Book, [invalid dimension](evidence/wp11-20261218-integrity/book-invalid-dimension.png), [sheet nonfit](evidence/wp11-20261218-integrity/book-sheet-fit-failure.png) | The captured states distinguish an invalid field from a calculated nonfit. The nonfit result includes a long list of slot IDs. | Feedback is present. Long result detail warrants review for readability and narrow-width behavior. Physical fit remains unverified. |
| W2 Brick, [390 px](evidence/acceptance-gates-20261219/brick-caption/brick-caption-390.png), [900 px](evidence/acceptance-gates-20261219/brick-caption/brick-caption-900.png), [1440 px](evidence/acceptance-gates-20261219/brick-caption/brick-caption-1440.png) | Sample structure and not-placed-parts text appear separately from zoom controls. Sample illustration and not-calculated labels remain visible. | Consistent with the corrected sample caption at these widths. The added [browser test](../frontend/tests/visual-matrix.spec.ts) measures caption/control separation. |
| W2/W6 Brick, [current read-only mobile](evidence/wp11-20261218-integrity/brick-current-readonly-mobile.png) | Read-only status, revision identity, download actions and digital-stage limitation are visible. | Consistent with the current-revision view. Historical export remains gated. |

## Coverage and outstanding states

| Screen group | Evidence and synthetic scenarios | Limit |
|---|---|---|
| A1–A6 | [Account journeys](../frontend/tests/auth-flow.spec.ts) cover registration, verification, sign-in and password lifecycle. [Axe checks](../frontend/tests/accessibility.spec.ts) cover selected routes. | No complete state-by-width visual record. |
| P1–P2 | [Project journeys](../frontend/tests/brick-calculation.spec.ts) cover saved listing, creation, rename, conflict and navigation. [Matrix](../frontend/tests/visual-matrix.spec.ts) covers initial dashboard and create screens. | Prototype and authenticated states differ. Loading, error and expired-session checks are partial. |
| W1 | [Screen traceability](MVR-VIS-02/STATE_AND_TRACEABILITY.md) specifies starter and suggestions. | No general starter UI evidence. |
| W2 Paper | Matrix covers sample workspace at 390, 900 and 1440 px. [Disposable API test](../frontend/tests/paper-disposable-api.spec.ts) covers authorized HTTP behavior. | No general Paper runtime UI. |
| W2 Book | [Book journey](../frontend/tests/book-calculation.spec.ts) covers authenticated calculation, invalid input and nonfit. Matrix covers the sample workspace at three widths. | Calculation and sample views leave full workspace states unassessed. |
| W2 Brick | [Brick journey](../frontend/tests/brick-calculation.spec.ts) covers editing, save, reopen and current revision. Matrix covers sample workspace at three widths. | Full live canvas and all interactive states are unassessed. |
| W3–W6 | Matrix captures sample materials, review, instructions and export for each studio at 390, 900 and 1440 px. | Samples cannot establish generated content or complete live export behavior. |
| W7 | Rename conflict screenshot and project journey cover a version conflict. | Shared recovery behavior remains separately gated. |
| Accessibility | [Keyboard and responsive checks](../frontend/tests/prototype.spec.ts), axe scans and matrix overflow checks cover selected states. | Automated checks do not establish screen-reader experience, zoom coverage or WCAG conformance. |

The [item index](closure/visual-review.json) retains explicit pending dispositions. Record owner decisions in the controlled owner record with item ID, source identity, reviewer, time and any requested correction. Missing states remain unassessed. Physical performance, real-user outcomes and independent accessibility certification remain unverified.

## Final run

The sanctioned run passed 20 live Playwright tests, including the new responsive caption separation assertion. The [60 captured states](evidence/ai-only-20261219/visual-matrix/captures.json) record dimensions, hashes and source identity. Browser version was not independently recorded in this run. These synthetic prototype captures do not satisfy owner visual disposition.
