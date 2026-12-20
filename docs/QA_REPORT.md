# MAKERVERSE QA verification

## Scope and disposition

Local verification on 2026-12-19 used the isolated Compose runner, PostgreSQL 17, the Spring application, Vite and Chromium. The owner-approved boundaries in [PAPER_LOCAL_ACCEPTANCE.md](PAPER_LOCAL_ACCEPTANCE.md), [AI_ONLY_COMPLETION_REPORT.md](AI_ONLY_COMPLETION_REPORT.md) and [V1_FINAL_ACCEPTANCE_STATUS.md](V1_FINAL_ACCEPTANCE_STATUS.md) remain in force. V1 release is blocked.

The common workflow is only partially available as a unified product flow. The sample dashboard and Paper workspace are illustrative. The live project shell stores metadata. Book and Brick calculations and saved revisions have separate local views. Paper has private digital and disposable HTTP coverage. Its general runtime, editor and exports remain gated. Shared assistance, generic recovery and deletion are separately gated.

## Results

| Area | Evidence and disposition |
| --- | --- |
| Account | Real browser registration, email verification, sign-out and login passed. The account Playwright journey also covers reset, password change and session revocation. |
| Projects | Created Paper, Book and Brick metadata shells, opened and renamed a shell. Search, listing and stale rename have regression coverage. Shell creation does not start a design. |
| Paper | Private geometry, net, tabs, cut/fold markings, fit, canonical save, ownership and PDF/SVG tests passed in the backend suite. Disposable HTTP create/save passed. A full interactive Paper editor, 3D inspection, unfolding and export flow cannot be verified in the gated UI. |
| Book | Calculated and saved a saddle notebook, downloaded PDF and SVG ZIP, navigated away, reopened, changed thickness and saved revision 2. The suite also covers pamphlet stitch, signature and sheet calculations, marks, fit and invalid inputs. |
| Brick | Searched the catalogue, placed and rotated a part, calculated, saved and downloaded CSV and PDF. Reopened the saved revision. The suite covers demos, collisions, connections, inventory, ownership and revision handling. |
| Failures | Invalid Book precision was marked invalid and empty Brick calculation was disabled. A deliberate disposable PostgreSQL stop produced health HTTP 503 and an unavailable dashboard announcement. Restart restored service and the saved Book revision. Backend tests cover write rollback, lost acknowledgement and concurrent writes. |
| Persistence | Restarted the disposable database and application. Book revision 2 reopened with thickness 0.15 mm and Brick revision 1 reopened with rotation 90°. |
| API | The [local Postman collection](MAKERVERSE_QA.postman_collection.json) passed three Newman requests against the real service. Health 200 with connected database, CSRF bootstrap 200 and unauthenticated session 401. |
| Accessibility | Automated axe checks, keyboard focus, contrast samples, responsive matrix and live touch emulation passed in their tested scope. See [TEST_RESULTS.md](TEST_RESULTS.md) for limits. |

## Findings and limits

The missing favicon caused a browser 404. The live project view displayed “Sign in” even for a signed-in owner. Both were corrected with browser regressions. The frontend container also failed to start because its build context omitted required source files. The explicit allowlist and its regression check were corrected. See [BUG_TRACKER.md](BUG_TRACKER.md).

## Changed files

The UI fixes touch `frontend/index.html`, `frontend/public/favicon.svg`, `frontend/src/App.tsx` and `frontend/tests/prototype.spec.ts`. The container fix touches `frontend/.dockerignore`, `frontend/scripts/test-build-context.ps1` and `frontend/scripts/test-e2e.ps1`. The QA documents and project status record this run.

The browser recorded expected 401 responses for unauthenticated sessions, aborted duplicate development health requests, and a 502 during an app restart. The intentional database outage returned 503. The 502 occurred during stack startup before readiness and the subsequent registration succeeded. These observations do not establish production availability.

No physical print, binding or brick-fit performance was verified. Screen-reader sessions, physical tablet hardware, native browser zoom and formal WCAG conformance evaluation remain unverified. Text-size and touch checks used browser emulation. No release, studio activation or scope change is authorized by this report.

## Accessibility closure — 2026-12-19

The [timestamped evidence package](evidence/qa-accessibility-20261219T132622Z/) records the local Step 12.2 campaign. Chromium native zoom at 200% and 400%, responsive reflow, emulated tablet touch, accessible names and descriptions, keyboard focus, selected axe scans and live status semantics were checked. The shared 320 px minimum was removed after native 400% zoom exposed 4 px of horizontal overflow at a 316 px content width.

A real revoked-session Book export failed with a visible alert. Signing in again allowed reopening and downloading the saved revision. The focused browser run also checked invalid Book dimensions, empty Brick calculation, and the sample dialog focus behavior. The sanctioned regression passed 298 backend tests and 26 Playwright tests. Frontend unit tests and build passed.

The Windows Narrator launch did not expose a targetable window, so spoken announcements remain unverified. Physical tablet testing and a complete WCAG 2.2 AA evaluation remain outstanding. Paper stays within private domain and disposable verification. Formal acceptance and release dispositions are unchanged.

The final live two-tab test also verified that a stale rename returns HTTP 409 and reloading displays the saved revision. All five focused tests passed after spacing native screenshot captures to respect Chromium's capture quota.
