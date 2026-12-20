# Paper Studio completion report

## Domain gaps campaign — 2026-12-18

**INCOMPLETE.** Printed labels and material estimates are implemented in the private Paper domain. OD-PAPER-05 remains NOT SATISFIED. No runtime route, editor or export endpoint was activated.

### Printed labels

PDF and SVG ZIP now render vector labels using the existing face IDs, including the triangular prism end faces. A deterministic compact alphabet is drawn within each convex panel. Placement checks the label rectangle against every panel edge, with clearance up to 0.3 mm. The sheet placement transform applies rotation and translation. The SVG renderer accounts for its downward Y axis. Small panels use smaller labels and may be difficult to read.

PDF uses vector rectangles and panel comments. SVG groups carry the panel ID. The PDF structure and SVG ZIP manifest format are unchanged. Export bytes change because labels are included. Configuration canonicalization and fingerprints remain unchanged.

A 25 mm cube on A4 was rendered with pdftoppm and visually inspected. This checks one digital rendering. Physical print scale and legibility remain unverified.

### Material estimates

The private estimate accepts the existing model, sheet, copy count and optional grammage. It requires a fitting layout. Under the approved single-sheet rule, sheets equal copies. No nesting or splitting is assumed.

- Sheet area in mm² equals width times height.
- Printable area in mm² equals width less left and right margins, multiplied by height less top and bottom margins.
- Occupied area in mm² is the sum of panel and tab polygon areas for one net.
- Total area in mm² equals sheet area times copies.
- Unused area in mm² equals total area less occupied area times copies. It includes margins and space around the net.
- Utilization percent equals occupied area divided by printable area times 100.
- Estimated mass in grams equals total area in mm² times GSM divided by 1,000,000. Unknown GSM yields unknown mass.

Geometry uses double coordinates. Decimal area values retain the computed double representation. Percent division uses DECIMAL128. No display rounding is applied. The mass estimates whole sheets before cutting. No kerf, handling allowance, material behavior or strength is modeled.

Non-blocking warnings identify multiple sheets, more than half the printable area unused, and small printed labels. The latter two are informational thresholds, not physical suitability criteria. No stock suitability or physical allowance coefficient is inferred.

### Verification

| Check | Result |
|---|---|
| Focused Maven suite | 37/37, exit 0 |
| Sanctioned regression | 283/283 backend, 18/18 Playwright, exit 0 |
| Paper persistence and HTTP | 22/22 and 10/10 |
| Migration validation | 18 migrations |
| Graphify code refresh | Exit 0 |

The focused suite covers face mapping, containment, small panels, estimate boundaries, invalid layouts, both export formats, canonicalization and save contracts. The full run includes the seven PaperDesignDerivationTest cases. Existing browser checks cover disposable Paper CREATE/SAVE and other enabled screens. Full Paper editor acceptance remains gated.

[Evidence manifest](evidence/paper-domain-gaps-20261218/manifest.json) records commands, timestamps, hashes and local artifact paths. Manifest SHA-256 is `c093c00294a1ace2393e5be3b9ea734738bf794649b057da0a45fc0b7bb043e7`.

### Remaining gaps

User-facing estimate and warning presentation, interactive 3D, export preview, editor save/reopen and demo selection remain gated. Suggested cutting allowance and material suitability rules remain unspecified. Physical printing and assembly remain unverified. No owner decisions, deployment configuration, persistence schema, Book or Brick code were changed.

---

## Previous verification report

# Paper Studio completion report

## Final evidence verification — 2026-12-18

**INCOMPLETE.** Private domain and disposable integration checks pass. OD-PAPER-05 remains NOT SATISFIED. No Paper editor or export runtime was activated.

The previous 279-test run excluded the final demonstration test. Its log records six PaperSaveContractTest cases. The source was modified at 16:17:01 UTC while the run was in progress. The later Surefire XML names demonstrationConfigurationsAreSaveableAndFitTheirSelectedSheet and records seven cases. The old log hash matches the previous report. A complete rerun was necessary.

The new sanctioned run recorded seven save-contract cases and passed 280 backend tests with zero failures, errors or skips. It also passed 18 Playwright tests, 22 Paper PostgreSQL persistence tests and 10 Paper PostgreSQL HTTP tests. Flyway validated 18 migrations. The runner exited 0 and removed the disposable containers, volume and network.

| Check | Result |
|---|---|
| Sanctioned regression, 16:22:57–16:27:45 UTC | Exit 0, 280/280 backend, 18/18 Playwright |
| Focused Paper Maven suite | Exit 0, 58/58 |
| Frontend unit tests | Exit 0, 13/13 |
| TypeScript and production build | Exit 0 |

Exact commands, log hashes and inspected source hashes are in the [evidence manifest](evidence/paper-final-20261218/manifest.json). The logs are local files named in the manifest. Source hashes identify the inspected workspace after execution. The runner does not independently attest the container source hashes.

### Acceptance reconciliation

| Requirement | Evidence and remaining gap |
|---|---|
| Four parametric solids, bounds and triangle validation | Private domain and save-contract tests pass |
| Net topology, connectivity, tabs and overlap | Private tests pass, including malformed nets and fixed-tab overlap cases |
| Cut/fold lines and identifiers | Domain markings and stable face IDs tested. PDF/SVG render line geometry only; printed panel labels are missing from the inspected exporters |
| Instructions | Fold-to-face mapping tested. Complete user-facing assembly workflow remains gated |
| Sheet fit and validation | Single-sheet fit, rotation, margins and blocking nonfit tested. Full utilization, allowance and warning presentation are missing from the inspected Paper domain |
| Materials | Stock and sheet input validation and persistence covered. Complete estimate presentation and material suitability rules remain unimplemented |
| PDF/SVG | Deterministic private vector output and digital page dimensions tested. Physical printing remains unverified |
| Save/reopen | Private persistence, ownership, rollback, replay and canonical vectors tested. Complete editor reopen workflow remains gated |
| Demonstrations | Four named saveable, fitting test configurations. User-facing demo selection remains gated |
| Interactive 3D and previews | Complete Paper editor, camera controls and export preview remain gated |
| Browser acceptance | Authenticated disposable CREATE/SAVE and existing accessibility checks pass. Full Paper editor acceptance remains open |

Floating-point geometry and Java2D intersections limit classification near irrational boundaries. The approved layout contract is single-sheet. No physical strength or foldability is established.

### Book continuation

WP09 is accepted for the OD-22 authenticated, non-persistent calculation workflow. Its domain, client and browser checks ran in the sanctioned regression. OD-19 defers Book PDF/SVG and rounded display. No further independent Book implementation task was identified within the current authorization. No Book, Brick or shared contract changes were made in this verification pass.

### Remaining dependencies

OD-PAPER-05 requires an owner disposition and separate activation authorization. The local results do not change that disposition. Physical print/material evidence remains unverified. Production deployment and release remain separately gated.

---

## Previous campaign report

# Paper Studio completion report

## Campaign disposition — 2026-12-18

**INCOMPLETE — runtime acceptance gated.** The local domain and save-contract work below passed. OD-PAPER-05 remains NOT SATISFIED and separate activation authorization remains outstanding. No Paper editor, runtime route or export endpoint was activated.

## Existing implementation

The private Java module supports cube, cuboid, triangular prism and square pyramid. It derives solids, fixed connected nets, tabs, markings, instructions, measurements, sheet fit and single-sheet PDF/SVG ZIP output. Private persistence and disposable CREATE/SAVE integration already exist.

## New work

- Consolidated project save-layout geometry onto `PaperNetGenerator`, removing the second family-specific net construction path.
- Hardened net validation against missing or duplicate approved tabs, duplicate faces, unsupported face sets and inconsistent bounds.
- Added cross-projection tests for all four families and four named saveable, fitting demonstration configurations in the test suite. These are test fixtures.
- Added regression cases for tampered tabs and bounds.

## Verification

| Command | Result |
|---|---|
| `mvn -B "-Dtest=PaperNetGeneratorTest,PaperSaveContractTest" test` (backend) | 18/18 before the final demo-fixture test |
| `mvn -B "-Dtest=PaperSaveContractTest" test` (backend) | 7/7 including demo fixtures |
| `mvn -B test` (backend, before consolidation) | 278 total, 85 skipped without PostgreSQL, 193 passed |
| `npm run test:unit` (frontend) | 13/13 |
| `npm run build` (frontend) | TypeScript and production build passed |
| `.\frontend\scripts\test-e2e.ps1` | Exit 0, 279/279 backend and 18/18 Playwright, zero backend skips; 18 migrations validated |
| `graphify . --update --code-only --no-viz` | Exit 0; code graph refreshed |

The full regression includes the consolidated production code. The final demo test was added after the regression compiled and passed separately. The disposable Paper HTTP browser test exercises authenticated CREATE/SAVE. The browser suite also checks existing accessibility and responsive screens. It does not establish a live Paper editor workflow.

Regression output is in `.local/paper-campaign-regression.log` and graph refresh output in `.local/paper-graphify-update.log`. Graphify's full semantic update required an unavailable API key. Code-only extraction skipped non-code files and reported missing SQL parsing support. Source and tests were checked directly.

## Acceptance disposition

| Area | Disposition |
|---|---|
| Four families, bounds and triangle validation | Implemented and tested locally |
| Net connectivity, tabs, overlap, markings and instructions | Implemented and tested locally |
| Sheet fit and blocked export | Private single-sheet implementation and tests pass |
| PDF/SVG scale | Digital dimensions tested; physical printing unverified |
| Save/reopen, canonicalization, fingerprints and ownership | Private persistence and disposable HTTP/PostgreSQL regression pass |
| Three complete demos | Four configuration fixtures verified; user-facing demo selection remains gated |
| Interactive 3D, editor, export preview, live save/reopen | Requires separate runtime activation authority |
| Full Paper browser acceptance | Open until runtime authorization and implementation |
| Physical material behavior | Unverified; no strength or foldability guarantee |

## Limits and owner decisions

Geometry uses floating-point coordinates and Java2D intersections. Near irrational boundaries, exact mathematical classification is not guaranteed. No arbitrary mesh unfolding or freeform editing is supported. Single-sheet domain output does not establish multi-sheet workflow acceptance.

The current owner record retains OD-PAPER-05 and separate activation requirements. No owner decision, deployment flag, fingerprint contract or migration was changed. Full Paper acceptance remains open.

Regression log SHA-256 709795951B04B8279A345AF200D4FEF79BAB06F6B137E3C9DDAA859E3D38A8AA. The disposable run included 22/22 Paper persistence and 10/10 Paper HTTP integration tests.


## Evidence integrity

Manifest SHA-256: `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`. All listed log and inspected source hashes were rechecked after documentation updates. The focused log records 58 tests and exit 0.

