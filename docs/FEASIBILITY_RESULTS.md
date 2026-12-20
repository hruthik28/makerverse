# T08–T10 Disposable Software Feasibility Results

**Current append-only feasibility update — 2026-12-12:** The authorized disposable Paper → Book → Brick prototypes now cover the bounded digital cases below. The immutable run [`20261212T172042Z-feasibility`](../feasibility/evidence-runs/20261212T172042Z-feasibility/) completed `mvn -B -f feasibility/pom.xml verify`, all three CLI artifact generators, and the batched prototype benchmarks. Backend-independent prototype test totals: **58/58 passed, 0 failures, 0 errors, 0 skipped** (T08 26/26, T09 14/14, T10 18/18). The run records JDK 21.0.8, Maven 3.9.11, source-manifest SHA-256 `048c3665eabb4237d13aee999f89987db5977902b4f2fb5e7a58bcfa6fbfb846`, and `RUN-SHA256SUMS.txt` SHA-256 `9d804d875f588e97079dd8f08e554721e1991925319937d6ecef799cfa2e9956`. The read-only run snapshot and artifact hashes are retained; earlier historical runs, including incomplete attempts, remain untouched.

| Studio | Current digital evidence and disposition | Remaining gaps |
|---|---|---|
| T08 Paper / F-01 | Two analytical configurations per each of the four approved families; surface-area formula checks, face/fold/tab invariants, explicit OD-PAPER-08 seam assignments, geometry bounds/precision, exact/inside/outside fit, zero printable area and blocking findings, A4/A3 portrait/landscape fit classification, deterministic 1:1 PDF and SVG ZIP/manifest with instruction targets. CLI produced eight fixture outcomes (four valid, four rejected); four valid fixture outputs fit explicit ISO_A3 v1 with 5 mm margins. **Bounded digital F-01 criteria accepted under OD-09; physical validation remains outside scope.** | OD-09 accepts the AI-generated specification-derived analytical reference cases for digital feasibility. No independent human review or physical print/assembly validation is claimed. Keep the approved single-sheet-only rule; multi-sheet joining is not an authorized Paper behavior. |
| T09 Book / F-02 | Enumerative oracle covers both binding candidates, every 8–64 page count in steps of four, and all 8–64 signature capacities in steps of four; page slots, explicit zero blanks, signature/sheet counts, per-side candidate mark coordinates, synthetic material/cover/spine/thread estimates, candidate instructions, deterministic multi-side PDF and one-SVG-per-physical-sheet ZIP with manifest are tested. CLI generated four fixture cases and materials/instruction files with hashes. **Bounded digital F-02 criteria accepted under OD-10 for provisional V1 software rules.** | OD-10 approves these documented rules as provisional software behavior. Physical material/binding suitability is unverified and no such claim is made. |
| T10 Brick / F-03 | Version-bounded synthetic generic catalogue probe covers required candidate house, bridge and tower structures; independent count oracles check their BOMs, stages cover each placement once, and negative collision/disconnection, incompatible connection classes, rotations, overflow, unknown/zero inventory, deterministic staged PDF and CSV are tested. CLI generated nine cases, including the three structures. **Bounded synthetic digital F-03 criteria accepted under OD-11.** | OD-11 approves the synthetic catalogue and examples for feasibility only. No real-part compatibility, commercial provenance, supply, fit or physical assembly evidence exists. |

This is disposable feasibility evidence only. Under OD-09 through OD-11, the bounded digital F-01, F-02 and F-03 criteria represented in this run are accepted for their stated scopes; the evidence does not establish OR-07 production workload limits, authorize production implementation, make Phase 7 ready, or authorize physical experiments. AI-assisted alternate calculations are internal software checks, not independent human review.

**T08 input-contract correction — 2026-12-12:** The authorized disposable Paper probe now has an explicit general triangular-prism input path: `a`, `b`, `c`, and `prismLengthMm`, with strict triangle inequalities. Its net uses three side rectangles and two triangular ends; an analytical scalene case checks Heron-area surface area, all three side lengths, connected topology, folds, tabs and overlap. Degenerate and impossible triples are rejected. The existing three-value triangle constructor remains only to reproduce the frozen historical fixture. `mvn -o -B -f feasibility/pom.xml -pl t08-paper test` passed **18/18, 0 failures, 0 errors, 0 skipped** (AnalyticalReferenceTest 9/9; PaperGeneratorTest 9/9). This is a focused test result, not a new immutable T08–T10 evidence run; the 2026-12-10 43/43 run and its artifacts remain historical and unchanged. At that focused-test checkpoint F-01 remained open; the later 2026-12-12 58/58 run and OD-09 decision supersede that status. No production Paper behavior is implemented.

**Historical batched AI-assisted software evidence — 2026-12-10:** The current batched benchmark implementation is frozen in three append-only runs: [`20261210T151318Z-feasibility`](../feasibility/evidence-runs/20261210T151318Z-feasibility/), [`20261210T151346Z-feasibility`](../feasibility/evidence-runs/20261210T151346Z-feasibility/), and [`20261210T151412Z-feasibility`](../feasibility/evidence-runs/20261210T151412Z-feasibility/). Each `mvn -B -f feasibility/pom.xml verify` passed 43 tests (T08 17, T09 11, T10 15), 0 failures, 0 skips; each run has 87 verified entries and zero hash mismatches. Source-manifest SHA-256 for all three is `ed65c54713dbef370e0dccbc8b54536cb839420f6061cc49060061e29cb87079`. Run-manifest SHA-256 values are `b69d4aa9a0f84393963e22e7a3fa9f9191d27b8fb097517e4e13c432ac684094`, `3fab2b5e1bbc5411e052210bf73be7a5b47c5bd17949ee4af11b821a3e4afa27`, and `8198337e6ebf998643499be549b9100e6b8c3c5dcb7e183b77ec975c33989279`. The three T08/T09/T10 output-manifest hashes matched across runs. Batched microbenchmarks report elapsed time, average latency, operations/second, current-thread CPU nanoseconds, heap before/after, and maximum observed heap at operation boundaries. Aggregate per-workload median latency ranges across runs: T08 0.125–0.430 ms, T09 0.029–0.066 ms, T10 0.100–38.671 ms; nearest-rank p95 ranges: 0.179–0.600 ms, 0.048–0.087 ms, 0.145–40.940 ms. Corresponding per-workload throughput medians span 2,324–7,999 ops/s, 14,888–33,204 ops/s, and 26–9,618 ops/s. Between-run median-latency CV ranges are 5.7–24.4%, 4.2–27.0%, and 4.9–16.8%. Heap values are process-level observed samples, not operation-attributed peak memory. The probe measures no database, real application workload, or failure recovery; its variance and synthetic inputs cannot establish OR-07 limits. Independent expected-output comparison is still absent, physical validation was not performed, and production use is prohibited. Earlier immutable runs remain unchanged.

**Prior unbatched microbenchmark runs — retained historical evidence:** Runs `20261210T201000Z-ai-only-final`, `20261210T150722Z-feasibility`, and `20261210T150743Z-feasibility` used one-operation samples, exhibited higher noise, and are superseded for current measurement methodology by the batched runs above. Their source/test/artifact records remain immutable; they are not deleted or rewritten. Neither benchmark series measures a database or production workload.

**Historical prototype authorization and baseline details — 2026-12-06:** The original implementation run and per-studio artifact descriptions below record the initial prototype baseline. Their per-module test counts and run commands are historical; the current aggregate verification and batched benchmark evidence are the 2026-12-10 evidence summarized above.  
**Authorization:** Owner approval dated 2026-12-06 for isolated disposable command-line tooling only; see [OWNER_DECISIONS_REQUIRED.md](OWNER_DECISIONS_REQUIRED.md#separate-scope-decision-t08t10-disposable-feasibility-prototypes).  
**Status:** Local prototype tests and repeat-generation checks passed for the bounded cases below. AI-assisted analytical cross-check tests were added on 2026-12-10 and pass, but they are internal software checks, not external or human-independent reference acceptance. No F-01, F-02, or F-03 feasibility gate is passed. Physical experiments, participant sessions, production studio implementation, OR-08, Phase 7, and release remain separate gates.

**Artifact refresh note:** The corrected T08–T10 outputs were regenerated in the existing `T08`, `T09`, `T10` and `*-repeat` output directories. This refreshed those directories in place; pre-correction generated files were not archived in separate immutable directories and cannot be restored from current Git history (the repository has no commits). The current corrected artifacts and hashes are retained below/in manifests and their repeat-run manifests match. This note does not treat old outputs as preserved.

## Environment and method

- Runtime: Java 21 (installed JDK reports 21.0.8); Maven 3.9.11; JUnit Jupiter 5.11.4.
- Workspace: standalone Maven reactor in `feasibility/`, with no dependency on production backend/frontend, persistence, authentication, routes, or deployment.
- Historical aggregate regression command at prototype baseline: `mvn -B -f feasibility/pom.xml verify` — 25 tests total (T08 9, T09 8, T10 8), 0 failures, 0 skipped. The 2026-12-10 aggregate was 43 tests (T08 17, T09 11, T10 15); it is superseded as the latest feasibility run by the 58-test 2026-12-12 evidence recorded above.
- Artifact commands (repository root):

```powershell
& 'java' -cp feasibility/t08-paper/target/classes com.makerverse.feasibility.paper.PaperCli feasibility/fixtures/t08-paper-cases.csv feasibility/evidence/T08
& 'java' -cp feasibility/t09-book/target/classes com.makerverse.feasibility.book.BookCli feasibility/fixtures/t09-book-cases.csv feasibility/evidence/T09
& 'java' -cp feasibility/t10-brick/target/classes com.makerverse.feasibility.brick.BrickCli feasibility/fixtures/t10-brick-catalogue.csv feasibility/fixtures/t10-brick-cases.csv feasibility/evidence/T10
```
- Inputs are synthetic candidate fixtures, not approved product dimensions, binding rules, catalogue content, tolerances, or limits.
- Test suites assert prototype-local geometry/state invariants and repeatability. PDF artifacts were structurally inspected with Poppler `pdfinfo`; this does not check physical output scale. No application, API, database, browser, physical, participant, security, production cryptographic, or feasibility-reference comparison test was run.
- Each CLI writes outputs and SHA-256 manifests and explicitly marks independent references as unavailable. The prototypes' own outputs are not ground truth.

## T08 — Paper

**Historical initial baseline below (superseded by the 2026-12-12 current update above):** bounded planar face/net generation for Cuboid, Triangular Prism, Square Pyramid, and Cube; connected-tree and geometric fold-edge coincidence checks; convex-polygon separating-axis face overlap screening; candidate trapezoid tabs (8 mm candidate depth with corner inset); tab-vs-tab and tab-vs-non-own-face collision screening, reported in the manifest; visible dashed folds and tabs in SVG/PDF; candidate PDF geometry at 1 mm user-space to 1 mm physical page scale; fixture runner rejects expected-invalid inputs.

**Test:** `mvn -B -f feasibility/pom.xml -pl t08-paper test` — 9 tests, 9 passed, 0 failed, 0 skipped. Added false-positive AABB-vs-triangle regression, fold edge coordinate checks for each family, tab collision screening, and fold/tab output checks.

**Fixture/artifact run:** Java 21 CLI over 8 fixture rows (4 valid, 4 invalid) completed. A second run to `feasibility/evidence/T08-repeat/` matched every output and manifest hash in `feasibility/evidence/T08/`.

| Artifact | SHA-256 |
|---|---|
| Input `feasibility/fixtures/t08-paper-cases.csv` | `d639f0b1987a778f712939586ac2980abb6f75c7da8e837a16c285b08f69e8df` |
| `cube-50.svg` | `3fda3a3374506a1ee882cca9c62522968003cd9d651bb18cb906df2ddca1c19a` |
| `cube-50.pdf` | `bc2f8203edca539f25c42d71d8d07bdd7d25fc7f1a7a822e56da2315587d1afb` |
| `cuboid-80x50x30.svg` | `64fae4c92e87fe8504314225d2c2e9e4059da93e358b7a4e5ac5881c579fe501` |
| `cuboid-80x50x30.pdf` | `c5dc4d3bae9f57fd17af8dec22d2463d0df6ce184d6295e2d8b85584d9b08d92` |
| `tri-prism-80x50x43.svg` | `fb970b8e3988d22b550229451e2614ec7229b04df45e42d142bc98b77a9cdb2f` |
| `tri-prism-80x50x43.pdf` | `3b51e8af10ae4cd51faa2aba20c6d1989bd2981377c8cd92ad64154593894b47` |
| `pyramid-60x70.svg` | `cbc441a5da767427ddc525000b15446322bfc9cda0986af7af4df07d7695d1df` |
| `pyramid-60x70.pdf` | `895374126ec4c14190abaa8ee956506e2816e0f7452ceaf98e14d94c8a1f1c94` |

**Historical limitation/status at the initial baseline (superseded by the 2026-12-12 owner decisions and run):** sheet-fit detection, printable-area findings, approved seam/tab mapping and sheet ZIP outputs were not implemented then. The current bounded tests and candidate outputs are summarized above. Physical behavior and independent reference comparison remain unverified; F-01 remains open.

## T09 — Book

**Historical initial baseline below (superseded by the 2026-12-12 current update above):** deterministic signature/page imposition for saddle-stitch and pamphlet-stitch; partial final signatures use explicit candidate `0` blank slots; CSV records page-to-side/sheet/signature plus candidate trim/sheet dimensions and blank policy; first-sheet SVG/PDF inspection artifacts; candidate mark labels; page multiplicity checks; trim/sheet fit and bounded inputs. Blank insertion is a prototype convention, not approved product policy.

**Test:** `mvn -B -f feasibility/pom.xml -pl t09-book test` — 8 tests, 8 passed, 0 failed, 0 skipped. Includes both binding styles for every candidate page count 8–64 in steps of four using 16-page candidate signatures, plus explicit final-signature blank slots and repeatability.

**Fixture/artifact run:** four candidate cases (8 and 64 pages for each style); a second run to `feasibility/evidence/T09-repeat/` matched every output and manifest hash in `feasibility/evidence/T09/`.

| Artifact | SHA-256 |
|---|---|
| Input `feasibility/fixtures/t09-book-cases.csv` | `ee3e7bade0da5f0597e89f41457f3dd6baa60d46b94579c3242eb2a762c0ff95` |
| `8-saddle.csv` | `f8425f0fdd0be70fd5415dd9da848ae82e65f3594b57aca969d3dd5922323730` |
| `64-saddle.csv` | `933263e2a34ee5d8f61cd41a422e84d3e262ca6d390a12ea394759ec3de645e2` |
| `8-pamphlet.csv` | `5b68dad60e058557ab4907f52e2000ceeaa01d8dca4146e1b23e3a2f973adc95` |
| `64-pamphlet.csv` | `0ddfb34417a9b9d0903714c5f506e5f063c31c3cc8479dfd6765a6232cc95059` |

See the per-file CSV/SVG/PDF hashes in [T09 manifest](../feasibility/evidence/T09/manifest.txt).

**Historical limitation/status at the initial baseline (superseded by the 2026-12-12 owner decisions and run):** PDF/SVG contained only first-sheet inspection output. The current run verifies both sides of all sheets, per-physical-sheet SVG ZIP structure, candidate mark coordinates, synthetic geometry-derived material/cover/thread estimates, and candidate instructions. Candidate dimensions/capacities/blank handling and the synthetic stock/formula/mark assumptions are not owner-approved. No physical binding test or accepted reference-output bundle exists. These artifacts are not print-ready; F-02 remains open.

## T10 — Brick

**Historical initial baseline below (superseded by the 2026-12-12 current update above):** synthetic generic catalogue resolution, integer-grid placements, Z-axis quarter-turn footprint rotation, duplicate/unknown/unsupported input rejection, axis-aligned overlap detection, same-class face-touch connectivity, part/color BOM, explicit unknown-versus-zero inventory and shortage classification, stable numeric-stage ordering, deterministic staged PDF, and 18-column CSV with separate bounding-box fields and escaped delimited values.

**Test:** `mvn -B -f feasibility/pom.xml -pl t10-brick test` — 8 tests, 8 passed, 0 failed, 0 skipped. Also verifies rotated catalogue footprints in the staged PDF, one PDF page per stage, valid CSV column count and escaping for comma-containing values.

**Fixture/artifact run:** six cases completed; a second run to `feasibility/evidence/T10-repeat/` matched every output and manifest hash in `feasibility/evidence/T10/`.

| Artifact | SHA-256 |
|---|---|
| Candidate catalogue | `31f9719fa57f1378151c9a23764c0d0ec1c86b649adb891009c49cc82b66c72b` |
| Cases | `664729e8bb63c2fd8a3ec3af47cbc4ee091f7399e1d793da0ae7c171593dee71` |
| `connected-rotation.csv` | `dd026d4cfadcd53a7e885018f8836b55fc8c1c20bd23c4bc2c1ce81de2e003b3` |
| `unknown-stock.csv` | `dbd65aa2ee23b114a8fec8012302ef19ef20044ad6a442b2a7fee1886adf3240` |
| `explicit-zero.csv` | `6e91220066e034ca0b07d7c210c2ef150c9489e1d0b6332018ed6d1f83e57662` |
| `overlap.csv` | `6f5681088fe9daaa62d572d89a2ab777cf65857d99a9067e415d38b92067d108` |
| `disconnected.csv` | `f417b3f703c9e720988300aa132fcc869e1c4d693701352ebd5c20daf93d75be` |
| `rotated-plate.csv` | `0fb83c6e0125be0846a2939b6a6f6a93de6074e36dfe3c325007c22e1fb730f4` |

See the paired PDFs and remaining per-file hashes in [T10 manifest](../feasibility/evidence/T10/manifest.txt).

**Historical limitation/status at the initial baseline (superseded by the 2026-12-12 owner decisions and run):** the fixture had six layouts and no three-example set. The current run adds synthetic house/bridge/tower candidates and checks independent BOM/stage counts. Real/commercial catalogue provenance, physical fit/assembly, and independent reference evidence remain absent. Collision/connectivity still use simplified axis-aligned generic rules; F-03 remains open.

## Immutable evidence-run baseline — 2026-12-06

The finalized append-only baseline is [`20261206T143902Z-immutable`](../feasibility/evidence-runs/20261206T143902Z-immutable/). Its `SOURCE-SHA256SUMS.txt` has SHA-256 `31857a1f6ae1f48124954af6f98f6d0a2f7e24d79d9a649377053388a46ccd43`. `RUN-SHA256SUMS.txt` has SHA-256 `9c7fe4ef85287d0542f16ef67afbdf0ca80d6a0c0dbabed361681568de8c612b`. The directory contains 79 files, including 35 generated artifacts, full UTF-8 command output, source/fixture snapshot, and manifests. The aggregate manifest covers every run file except itself; its hash is recorded above.

Command: `powershell -NoProfile -ExecutionPolicy Bypass -File feasibility/scripts/New-EvidenceRun.ps1 -RunId 20261206T143902Z-immutable`. The runner recorded Java `21.0.8`, Maven `3.9.11`, `mvn -B -f feasibility/pom.xml verify`, and T08 → T09 → T10 CLI invocations. Result: BUILD SUCCESS; 25 tests, 25 passed, 0 failures/errors/skips (T08 9, T09 8, T10 8). The CLIs generated candidate artifacts in this unique run directory. They continue to report reference comparison unavailable; this is reproducibility evidence, not independent comparison or a feasibility pass.

Future runs must use [`New-EvidenceRun.ps1`](../feasibility/scripts/New-EvidenceRun.ps1) and a never-before-used ID. It snapshots inputs before execution, refuses reuse, writes outputs to a new directory, emits SHA-256 manifests, and sets evidence files read-only. [Evidence-run policy](../feasibility/evidence-runs/README.md) clarifies this is overwrite protection and traceability, not privileged-user-proof immutability. Three earlier failed/interrupted attempts from this work are preserved and labeled incomplete in their own directories; none is part of this baseline. The other successful same-day runs are also retained; the final run above is the designated current baseline.

## AI-assisted analytical cross-checks — 2026-12-10

Added test-only cross-checks that use separate calculations from the candidate generators: Paper checks face areas against closed-form family surface-area formulas, fold-edge lengths and boundary-tab counts; Book enumerates page-to-side slots for both binding labels at each four-page count from 8 through 64; Brick rotates footprint corners geometrically and independently checks axis-aligned overlap, face adjacency, connectivity, and unknown inventory semantics. The tests do not import generated prototype files as expected values.

The final evidence run is [`20261210T133300Z-ai-oracle-final`](../feasibility/evidence-runs/20261210T133300Z-ai-oracle-final/). Command: `powershell -NoProfile -ExecutionPolicy Bypass -File feasibility/scripts/New-EvidenceRun.ps1 -RunId 20261210T133300Z-ai-oracle-final`; its runner records `mvn -B -f feasibility/pom.xml verify` and T08 → T09 → T10 CLI generation. Result: **33 tests passed, 0 failed, 0 skipped** (T08 13, T09 9, T10 11). Source manifest SHA-256: `7132cfc8789a2eca51ff97e6b56be9316e7c85e0f4cc465f34756b9c4b729069`; `RUN-SHA256SUMS.txt` SHA-256: `cd7cdb405a3283016d32207931b29dd9999782aec3ef899bbd2dcb966b5b1489`.

Limitations: the same AI-assisted development effort authored both prototypes and these tests. Separation is by calculation method and test code path, not by independent human authorship or review. Book candidate blank-padding policy remains provisional; catalogue, physical behavior, printing scale, materials, user suitability, production limits, and security are not established. These checks supplement local software evidence only. The CLI output continues to report reference comparison BLOCKED; no independent-reference comparison or feasibility gate is closed.

## Historical overall disposition — 2026-12-10 (superseded by the current update above)

All three approved disposable software spikes have runnable code, local automated tests, frozen candidate inputs, deterministic artifact manifests, and explicit limitations. The original 28-calendar-day / 65–85-hour baseline and Paper → Book → Brick order are unchanged; actual time spent was not measured, so these runs do not revise the estimate. The next genuine comparison step requires an independent qualified reference author and checker to freeze expected outputs and provenance before comparison. Physical builds still require separate authorization, materials, operator, observer, and evidence capture. Participant input, owner visual approval, independent security review, release acceptance, OR-08, OR-09, and Phase 7 remain open or unauthorized.
