# Feasibility evidence runsheets

**Blank templates.** No experiment has been performed or signed off here. Start with the consolidated [External Validation Execution Package](EXTERNAL_VALIDATION_EXECUTION_PACKAGE.md) for roles, sequencing, materials, and handoff requirements. Preserve Paper → Book → Brick, the full V1 scope and the 28-calendar-day / 65–85-hour planning baseline. Phase 7 / Milestone 7 is NOT READY and unauthorized. These records capture evidence; they do not authorize production implementation or change any threshold. [Feasibility plan](FEASIBILITY_PLAN.md) · [Studio feasibility readiness](STUDIO_FEASIBILITY_READINESS.md) · [Test strategy](TEST_STRATEGY.md#domain-test-matrix).

**Current acceptance boundary (2026-12-10):** The owner-approved AI-only V1 acceptance model makes participant-session templates and physical experiment steps below historical/inactive; no recruitment, session, or physical experiment is authorized. V1 acceptance uses digital criteria and reproducible AI-assisted/software evidence. Record any future physical evidence only after a separate explicit authorization. Reviewer/sign-off fields are not evidence of an appointment and must remain blank unless authorized evidence genuinely exists.

## Run record for each experiment

| Field | Fill before or after the run |
|---|---|
| Identification | Run ID, F-ID, studio, date/time zone, operator, reviewer, prototype revision and reproducible command or manual steps |
| Environment | OS, CPU/RAM, runtime/library versions, deployment target and container limits where relevant. For print, record printer, driver, paper, print dialog settings, measurement instrument and resolution. |
| Inputs and references | Fixture IDs and checksums, versioned schema/derivation and resource IDs, reference calculation author and date, candidate versus owner-approved thresholds |
| Case record | Case ID, repeat number, input/reference artifact links, expected result, measured result, tolerance, Pass / Fail / Unverified, raw evidence links |
| Deviations | Exact case and step, observed versus expected, reproducibility, impact and workaround if any, open question, assigned follow-up and linked rerun |
| Sign-off | Operator/date __ · Independent technical reviewer/date __ · Decision and evidence reference __ · Owner review of limits/resources, if applicable __ |

Freeze the expected results, repetitions and tolerances before comparing outputs. Derive software expectations from approved requirements, formulas, enumeration, or explicit synthetic fixtures; do not copy expected values from the candidate output. These are internal oracles, not independent human references. Keep failed runs and missing cases visible. Corrections require a linked rerun. Participant templates below are historical/inactive for V1.

## Historical physical-evidence procedures — inactive for current V1 acceptance

The following Paper, Book, Brick, participant, and physical steps preserve the earlier proposed evidence procedure only. The 2026-12-10 owner decision does not require participant observation and does not authorize physical tests. Current V1 acceptance uses the digital criteria in [STUDIO_FEASIBILITY_READINESS.md](STUDIO_FEASIBILITY_READINESS.md) and AI-only scenario protocol in [DIFFERENTIATION_HYPOTHESES.md](DIFFERENTIATION_HYPOTHESES.md#active-v1-ai-assisted-analytical-evaluation). Do not execute these physical or participant procedures without a later explicit decision. Their thresholds are not active V1 criteria.

## 1. Paper — F-01

**Objective:** Demonstrate repeatable, physically buildable nets, instructions and print outputs for Cuboid, Triangular Prism, Square Pyramid and Cube. [F-01](FEASIBILITY_PLAN.md#f-01--paper-unfolding-geometry-print-scale-and-multi-sheet-output).

| Step | Inputs and procedure | Record and pass criterion |
|---|---|---|
| 1. Reference set | Prepare two valid configurations per family, including agreed boundaries, plus degenerate, overlap and unprintable cases. Record units, precision, net rules, stock/sheet versions, printable areas, tabs and cut/fold conventions. Build an independent face, edge and fold table. | All four families and boundary/negative cases have independently reviewable expected results. Record any missing parameter, joining or transform rule as Unverified. |
| 2. Derivation | Generate nets and instructions from each case repeatedly. Compare face multiplicity, adjacency, orientation, tabs, stable labels, panel targets and output fingerprints. Exercise whole-panel moves only against the candidate mapping rule. | Each expected face appears exactly once. Adjacency and instruction targets match. Preserved geometry and repeatability are demonstrated. Every prohibited intersection, overlap and out-of-area case is blocked with the expected finding. |
| 3. Print and build | Export single- and multi-sheet cases to PDF and SVG ZIP as applicable. Compare sheet sets and manifests. Print at 100%, measure reference dimensions and assemble one model per family using its instructions. | All required sheets and marks are present. Record target length, measured length and signed percent error per dimension. Meet the pre-agreed tolerance (existing candidate ±1%). Four builds complete without critical geometry or instruction-mapping errors. |

**Retain:** Inputs, independent face/edge table, overlap reports and repeat logs, output files and manifests, print settings, measurements and build observations. **Failure/limitations:** Record affected family, sheet, panel or instruction, failure category and rerun ID. **Sign-off:** Operator/date __ · Independent reviewer/date __ · Result/evidence __ · Open limitations __.

## 2. Book — F-02

**Objective:** Verify distinct saddle-stitch and pamphlet-stitch imposition, marks, materials and print construction. [F-02](FEASIBILITY_PLAN.md#f-02--book-binding-paths-and-imposition).

| Step | Inputs and procedure | Record and pass criterion |
|---|---|---|
| 1. Reference set | For each candidate binding profile prepare every valid page count from 8 through 64 in steps of four, signature/capacity edges, explicit blanks, representative trim and stock choices, and invalid counts or marks. Independently calculate page order, cover/spine, signatures, marks and materials. | Independent matrices cover all supported counts per profile, both bindings and their limit and failure cases. Record blank, capacity, mark and thread assumptions with versioned references. |
| 2. Derivation | Compare each sheet side against the reference. Check staple locations for saddle-stitch and sewing path, hole positions and thread for pamphlet-stitch. Check trim/fold boundaries and material estimates. | Every printed page occurs exactly once. Required blanks are explicit and correctly placed. Counts, coordinates, materials, instructions and cover/spine match the independent reference for every supported combination. |
| 3. Print and build | Compare exported PDF and SVG ZIP sheets/manifests. Print at 100%. Construct at least one example of each binding and verify the completed page order and marks. | All sheets and marks are present. Meet the pre-agreed scale tolerance (existing candidate ±1%). Both builds complete without critical planning, instructions or construction errors. |

**Retain:** Profile IDs, reference matrices and calculations, print artifacts and manifests, ruler/caliper measurements, and build notes. **Failure/limitations:** Record binding, case, page or mark, expected and actual values and linked rerun. **Sign-off:** Operator/date __ · Independent reviewer/date __ · Result/evidence __ · Open limitations __.

## 3. Brick — F-03

**Objective:** Verify a bounded generic catalogue and deterministic placement, validation, inventory and construction stages across the three required examples. [F-03](FEASIBILITY_PLAN.md#f-03--brick-catalogue-placements-and-construction-stages).

| Step | Inputs and procedure | Record and pass criterion |
|---|---|---|
| 1. Reference set | Version the candidate catalogue, scale, grid, colors, rotations and connection classes. Prepare the house and two other examples, independent placement/part-color counts and stage oracles. Include every candidate orientation/connection class, unsupported references, collisions, disconnections and explicit zero versus unentered inventory. | All three examples and required negative cases have an independent expected result and can be traced to the candidate catalogue. |
| 2. Derivation | Repeat placement, snapping and rotation checks. Compare collisions and disconnections. Count quantities independently for valid and blocked designs. Verify that stage grouping assigns each valid placement once and in stable order. | Exact counts for every part/color even when construction is blocked. Unknown inventory remains distinct from zero. All supported valid references resolve, required negatives are detected, and stage order and fingerprint repeat. |
| 3. Outputs and audience input | Reconcile staged PDF diagrams and CSV with placement, stage and bill-of-materials references. Reserve catalogue-to-real-supply observations for the separate audience study. | PDF and CSV match the approved output references. Record real-supply mapping uncertainty for the independent study gate. Commercial compatibility is outside the stated claim. |

**Retain:** Catalogue release, geometry/unit assumptions, input placements, reference BOM and stage lists, findings, repeat logs, PDF and CSV. **Failure/limitations:** Record example, placement/part/stage, observed mismatch and rerun ID. **Sign-off:** Operator/date __ · Independent reviewer/date __ · Result/evidence __ · Open limitations __.

## Shared admission, export and release evidence

- **H7 / F-05.** For each studio above use a representative and worst-case export plus limit-minus-one, limit and limit-plus-one cases at agreed candidate bounds. Include malformed and oversized bodies, parallel work, cancellation, timeout, restart and spool cleanup. Record encoded/decoded bytes, depth, token lengths, array and archive sizes, artifact bytes, elapsed times, peak RSS, temp/spool usage, cleanup and any mutations. Pass requires bounded work, documented rejection without mutation, complete artifacts or safe failure, and cleanup without cross-request leakage. Cover Paper/Book multi-sheet PDF and SVG ZIP and Brick staged PDF and CSV. Record environment, proposed bounds and each disposition. Approval of measured limits and of each release tuple are separate. [Admission and release profiles](API_SPECIFICATION.md#admission-and-release-profiles) · [H7 readiness](STUDIO_FEASIBILITY_READINESS.md#h7--admission-rules-production-limits-and-activation).

### H7 / OR-07 execution readiness — preparation only

No workload measurement is claimed as run by this preparation. OD-07 authorizes evaluation of candidate bounds, not their production use. Freeze approved workflow cases, accepted independent references, comparator hashes, the intended runtime/container resource class, test harness version, repetition plan, and acceptance thresholds before any run. Preserve failures and reruns as separate evidence versions.

| Workload family | Required candidate cases/tests | Measurements and state assertions | Missing before execution / disposition |
|---|---|---|---|
| Shared API/admission | Encoded request body at candidate 2 MiB−1 / 2 MiB / 2 MiB+1; typed configuration at candidate 1 MiB−1 / 1 MiB / 1 MiB+1; malformed, deeply nested and oversized inputs; pagination default 20 and maximum candidate 100 with adjacent page-size values. | Encoded/decoded bytes; nesting; token/string/numeric lengths; arrays and aggregate counts; parse/validation/generation time; peak heap/RSS; accepted/rejected status; persisted mutation/receipt/revision count; no partial mutation on rejection. | Actual approved workflow fixtures and independent references; production-intended runtime class; repeat plan and case-to-requirement map. Candidate numeric values remain unapproved until measured and owner-dispositioned. |
| Paper and Book exports | Every accepted reference workflow; representative and worst-case multi-sheet PDF and SVG ZIP; sheet-count/geometry boundary−1, boundary, boundary+1 once bounds are supported; malformed/blocked export; cancellation, timeout and restart. | Input/configuration size, geometry/page/sheet counts, generation/serialization time, artifact/archive bytes, peak heap/RSS, temp/spool bytes, response state, completeness/manifest, persisted state, cancellation/timeout cleanup and no success headers or partial-success artifact on failure. | Paper and Book author/checker bundles; Paper → Book reference comparisons; intended container CPU/memory/temp-storage profile; any product-specific numeric boundary not already approved. |
| Brick exports | Each accepted required example and catalogue release; candidate 2,000-placement−1 / 2,000 / 2,000+1; representative/worst staged PDF and CSV; malformed catalogue/reference and blocked design; cancellation, timeout and restart. | Placement/depth/connector/part/color/stage counts; input and CSV/PDF bytes; render time; peak heap/RSS; temp/spool use; row/order/hash stability; mutation count; cleanup and cross-request isolation. | Provenanced accepted catalogue and Brick author/checker bundle; intended runtime profile; independently established worst-case example. Candidate placement cap remains unapproved. |
| Concurrency and recovery | Candidate two concurrent exports per instance and adjacent concurrency counts; mixed studio requests; cancel one request while another completes; timeout and process restart at controlled stages; retry after a failed/uncertain delivery where contractually applicable. | Per-request latency distributions and resource peaks, queueing, cross-request artifact/state isolation, cancellation completion, recovery state, duplicate-effect check, temporary-file cleanup and restart residue. | Approved workload concurrency model and target instance limits; accepted cases for retries/recovery; operational owner disposition for supported concurrency and timeout values. |

**OD-07 candidate values to evaluate, not approved limits:** default/max page size 20/100; request/configuration bytes 2 MiB/1 MiB; Brick 2,000 placements; completed export 50 MiB; generation deadline 30 seconds; two concurrent exports per instance; peak RSS below 70% of container memory. For each candidate, use the adjacent boundary cases where meaningful and record whether the bound rejects required V1 work. Do not convert a candidate into a production limit by test success alone.

**Pre-run gate:** no F-05 result may be accepted until the corresponding studio's approved digital scenario matrix and specification-derived expected results are frozen, the target runtime/resource profile and repeat plan are recorded, and the expected success/failure/state effects are fixed. Formal digital studio evidence is Paper → Book → Brick. Codex can prepare the matrix and test harness specification now; execution, owner disposition of supported limits, and any production admission policy remain outstanding. The former external author/checker prerequisite is superseded by the 2026-12-10 AI-only acceptance decision.
- **Shared digital acceptance.** Link requirement-specific F-04/F-06–F-08 software evidence and the AI-assisted synthetic scenario record. Record evidence ID, applicable digital criterion, outcome, tool/model and source/run digests, limitations, and unresolved findings. Human participant and external-reviewer fields are historical and do not define V1 gates. [Investigation register](FEASIBILITY_PLAN.md#investigation-register) · [Differentiation hypotheses](DIFFERENTIATION_HYPOTHESES.md).
- **Release handoff fields.** Technical evidence reviewed __ · User and cross-studio evidence reviewed __ · Owner-reviewed exact release tuple and measured limits __ · Visual reference confirmed __ · Full-V1 re-estimate reviewed __ · Separate Phase 7 authorization __.

<a id="participant-session-record-template"></a>
## Participant session record template — not evidence

Use one copy per participant session. Obtain consent before recording and use a participant code, not a name or contact details, in the evidence bundle. Keep raw recordings access-controlled and retain only under the approved research/data-retention policy.

| Field | Record |
|---|---|
| Study / gate | F-01 Paper / F-02 Book / F-03 Brick / F-04 or F-06–F-08 shared; protocol version: __ |
| Participant code / screening | Code: __ · qualifying experience and screen result: __ · consent recorded: yes/no |
| Session | Date/time/timezone: __ · facilitator: __ · device/viewport: __ · prototype/build identifier: __ |
| Task and comparator | Exact task prompt and fixture/reference IDs: __ · comparator/workflow: __ · task order/counterbalance: __ |
| Observation | Completion (completed/assisted/failed): __ · active time: __ · recoverable/critical errors: __ · interventions/help: __ · rework: __ · output corrections: __ |
| User response | Preference and verbatim rationale, if consented: __ · observed recurring use case: __ · missing/declined data: __ |
| Artifacts | Final output IDs/hashes: __ · consented screenshots/activity notes: __ · physical evidence ID where applicable: __ |
| Evaluation | Applicable predeclared threshold: __ · numerator/denominator: __ · per-task result: pass/fail/inconclusive · deviations and follow-up run: __ |
| Review | Analyst/date: __ · independent reviewer/date: __ · evidence location/access class: __ |

Do not count product authors/team members as target participants. Report denominators, per-participant observations, medians/ranges, missing data, and negative outcomes. Small samples are formative and must not be described as population estimates. Existing detailed task scenarios and thresholds in [Differentiation Hypotheses](DIFFERENTIATION_HYPOTHESES.md) govern; this sheet does not revise them.

<a id="owner-visual-reference-review"></a>
## Owner visual-reference review record — not approval

Use only after a concrete reference package exists. The owner must record an explicit decision; an empty or completed template is not visual approval.

| Field | Record |
|---|---|
| Reference package | Exact design/reference version, source link or artifact ID/hash: __ |
| Screens and states reviewed | Screen IDs, desktop/tablet/mobile viewports, loading/empty/error/success states: __ |
| Scope | Approved product areas and explicit exclusions: __ |
| Review evidence | Annotated screenshots/prototype capture IDs: __ · contrast/type/layout/accessibility issues: __ |
| Decision | Approve / request changes / defer: __ · decision date and owner: __ |
| Conditions | Required corrections, accepted deviations, and verification evidence: __ |
| Readiness link | `VISUAL_REFERENCE_APPROVAL` gate ID / release criterion references: __ |

Visual approval remains separate from participant validation, feasibility, accessibility evaluation, and implementation readiness. Do not infer approval from review attendance, an unannotated screenshot, or a prototype build.
