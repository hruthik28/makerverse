# QA test results

## Current-source remediation — 2026-12-19

The [canonical campaign](CURRENT_SOURCE_REMEDIATION_20261219.md) passed 299 backend tests, 28 Playwright tests, 13 frontend unit tests and 37 readiness tests. All seven campaign stages passed. The independent manifest verifier passed for 103 artifacts. Release remains blocked.

## Local commands and outcomes

| Check | Result |
| --- | --- |
| `npm run test:e2e` from `frontend` | Final run passed 298 backend tests and 22 Playwright tests, with zero backend failures, errors or skips. The initial run passed 298 backend tests and 21 Playwright tests. |
| `npm run test:unit` from `frontend` | Final run passed 13 across 4 files. |
| `npm run build` from `frontend` | Final TypeScript and Vite production build passed. |
| Newman against `docs/MAKERVERSE_QA.postman_collection.json` | 3 real requests and 3 test scripts passed, exit 0. No mock service was used. |
| Favicon regression | Red with missing icon link, then green with the SVG served. |
| Live account navigation regression | Red with “Sign in” in the live view, then green with “Account”. |
| Frontend Docker context | The original container exited on a missing import. The new allowlist check failed before the fix and passed for all 27 required files afterward. A rebuilt container rendered in Chromium and reported the local application service connected. |

The Postman connector created [MAKERVERSE local QA](https://go.postman.co/collection/37442632-bf371b6b-29a9-45a6-b480-fc0f29cf88dd) in the personal workspace. Newman ran the local collection against loopback. No credentials or session tokens are stored in the collection.

## Coverage by workflow

| Workflow | Result |
| --- | --- |
| Signup, verify, login, logout, reset and session expiry | Passed real account browser journey and PostgreSQL integration. |
| Create, list, search, rename and reopen | Passed for disposable metadata and supported saved Book/Brick revisions. Generic deletion UI and a unified saved design flow remain gated. |
| Paper | Backend digital tests and disposable HTTP create/save passed. Interactive production Paper workflow and its UI exports were not run. |
| Book | Both binding styles, page/signature calculations, cover/spine, sheet layouts, validation and PDF/SVG ZIP covered. Browser save/reopen/edit verified. |
| Brick | Catalogue, placement, rotation, collision/connection findings, inventory, stages, CSV/PDF, saved revisions and ownership covered. Browser save/reopen verified. |
| API and database failures | Real database outage returned 503; dashboard announced unavailability. Database restart restored the saved revision. Integration tests cover failed writes and optimistic concurrency. Some existing browser error-state tests use route interception, alongside real API and PostgreSQL tests. |
| Responsive and accessibility | Playwright checked 1440, 900 and 390 px visual routes, keyboard focus, labels, selected contrast pairs and axe WCAG A/AA tags. Additional live checks at 1440, 1024, 768, 390 and 320 px found no document overflow on live project, Book or Brick pages. Emulated 768 px touch taps worked for Book and Brick. |

## Accessibility limits

The target is WCAG 2.2 AA. Axe and keyboard checks cover selected screens. Setting root text size to 200% on calculated Book and Brick views produced no document overflow at 768 px. This is a text-size simulation. Native browser zoom, real assistive technology, physical touch hardware and all success criteria require further evaluation. No certification is claimed.

## Evidence

The local run logs are in `.local/qa-e2e.log`, `.local/qa-e2e-final.log`, `.local/qa-postman.log`, `.local/qa-frontend-unit.log` and `.local/qa-build.log`. These local logs are untracked and may contain environment details. The runner removes the uniquely named disposable containers, volume and network. Source and test changes are listed in [QA_REPORT.md](QA_REPORT.md).

## Accessibility closure — 2026-12-19

| Command or check | Result |
| --- | --- |
| `npm run test:e2e` from frontend | Exit 0. 298 backend tests, zero failures, errors or skips. 26 Playwright tests passed. Disposable recovery checks passed. |
| `npm run test:unit` from frontend | Exit 0. 13 tests across 4 files passed. |
| `npm run build` from frontend | Exit 0. TypeScript and Vite build passed. |
| `npm run test:e2e:browser -- tests/qa-accessibility-closure.spec.ts --workers=1` from frontend | Focused live checks and evidence capture are recorded in the timestamped package. |
| `npx --offline newman run docs/MAKERVERSE_QA.postman_collection.json --reporters cli,json --reporter-json-export .local/qa-postman-results.json` | Exit 0. Three real requests and three assertions passed. The Postman connector returned the matching local collection. |
| `pwsh -NoProfile -File ops/verification/Get-SourceEvidenceIdentity.ps1` | Final source set 31c08feff52bc4a681453d22641c652bb588970b5f26517e39ee3562cbc055c2. |

The full regression began with the corrected application source. The focused test harness gained evidence capture and a revoked-session scenario during the backend stage, before the browser stage ran. A later screenshot permission adjustment was checked by the focused native-zoom test. No application source changed during the full regression.

Browser logs include expected unauthenticated 401 responses, the invalid Book 400 response and aborted requests during navigation. No page errors were recorded in the focused desktop trace. The revoked-session export was rejected by the real API and recovery passed. Actual screen-reader speech and physical tablet checks remain NOT EXECUTED.

The final focused evidence run passed all 4 tests in 24.8 seconds with exit 0. A separate native screenshot run passed 1 test. The full regression and final focused run cover the same application source.

The final focused run passed 5 tests in 33.9 seconds with exit 0. Two real browser tabs produced a 409 on a stale project rename and reloaded the current name. An earlier combined run passed 4 tests and failed native screenshot capture on Chromium's capture quota. The test harness now spaces captures by 1.1 seconds. The application source was unchanged after the full regression. The fifth test and capture throttling were verified in the final focused run. See logs/focused-verified.log in the evidence package.
