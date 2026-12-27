# QA bug tracker

## Frontend container build context

The current-source build-context check caught the saved-project selection module
being excluded from the frontend image. The allowlist now includes
`src/projects/savedProjectSelection.ts`. The existing build-context check and
the full disposable cross-studio regression passed locally after the fix.
Production was not changed.

| ID | Severity | Status | Reproduction and resolution |
| --- | --- | --- | --- |
| QA-001 | Low | Fixed | Open the application in Chromium with no declared favicon. The browser requested `/favicon.ico` and logged 404. Added an SVG icon and explicit link in `frontend/index.html`. The new Playwright check failed before the fix and passed afterward. |
| QA-002 | Low | Fixed | Sign in and open the disposable live project listing. The header said “Sign in” despite the active session. Live project views now show “Account” and retain account navigation. The accompanying note now describes metadata management. The new Playwright check failed before the fix and passed afterward. |
| QA-003 | High | Fixed | The frontend container exited before Vite started because the build context omitted `src/projects/listingFeature.ts` and other required UI files. Expanded the explicit allowlist and added `frontend/scripts/test-build-context.ps1` to the E2E preflight. The check failed before the fix. The packaged container was rebuilt for verification. |

## Scope gaps

| ID | Disposition | Detail |
| --- | --- | --- |
| QA-G01 | Gated | Paper general runtime and interactive editor/export are not authorized under OD-PAPER-05. Private digital and disposable HTTP tests provide limited evidence. |
| QA-G02 | Gated | Shared template assistance and generic project recovery/deletion remain separately authorized work. Local sample actions and metadata shells do not provide the complete common workflow. |
| QA-G03 | Open evaluation | Physical screen-reader and tablet testing, native browser zoom and full WCAG 2.2 AA evaluation remain outstanding. Automated checks are scoped evidence. |

The startup 502 observed during an app restart and the deliberate database outage were environmental failure probes. No persistent product defect was established from those observations.

## Accessibility closure — 2026-12-19

| ID | Severity | Status | Reproduction and resolution |
| --- | --- | --- | --- |
| QA-004 | Low | Fixed locally | At native 400% zoom, a 1264 px browser content area becomes 316 CSS px. The shared 320 px minimum caused a 320 px document width. Removed the shared minimum from html and body. The native zoom regression now measures the real zoom factor, checks reflow and calculates in both studios. |
 
The tablet test initially hit the real per-identity catalogue rate limit after repeated navigation. Resizing the existing page avoids redundant requests and retains the live API checks. The screenshot harness also initially lacked the Chromium capture permission. Its disposable browser extension now verifies the loopback tab before capture.

QA-G03 remains open for actual assistive-technology and physical-device evaluation. The local native-zoom and emulated-touch evidence is recorded in [QA_REPORT.md](QA_REPORT.md).

The final two-tab concurrent-edit test passed against the real API. A separate screenshot harness failure from Chromium's capture quota was resolved by spacing captures. It was a test-harness issue.

## Current-source automation defects — 2026-12-19

The [remediation report](CURRENT_SOURCE_REMEDIATION_20261219.md) records the browser authentication pacing correction, pending visual review provenance and strict Playwright summary validation. The targeted browser run and canonical local campaign passed. The exact historical rate-limit counters were unavailable. Production controls remain unchanged.

