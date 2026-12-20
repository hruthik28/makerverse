# Paper Independent Reference Author Work Order

**Status:** Preparation only. No reference outputs, physical results, participant results, or gate pass are claimed. T08 is authorized as an isolated disposable software prototype; this work order does not authorize physical experiments, participant sessions, production integration, Phase 7, OR-08, or release.

**Governing requirements:** [F-01 in the feasibility plan](FEASIBILITY_PLAN.md), [Paper gate in the differentiation hypotheses](DIFFERENTIATION_HYPOTHESES.md), [Paper evidence runsheet](FEASIBILITY_EVIDENCE_RUNSHEETS.md), [V1 Paper scope and acceptance](PRD.md), and [the external validation execution package](EXTERNAL_VALIDATION_EXECUTION_PACKAGE.md). If these documents conflict, stop and report the exact conflict; this work order does not resolve product policy.

## Purpose and independence

Prepare a frozen, independently derived expected-output package for comparison with the isolated T08 candidate. The reference author must not use T08 source, tests, generated files, current `T08`/`T08-repeat` artifacts, or T08-derived measurements to calculate expected answers. The T08 output may be disclosed for comparison only after the independent reference files and their hashes have been frozen. A second reviewer should check the derivation method and selected calculations without relying on T08.

The current T08 probe is explicitly bounded: it uses fixed candidate unfolding trees, candidate tab depth, and a candidate planar convention; it does not establish a general net search, approved material/sheet profile, print-driver scale, or physical buildability. Its four-family outputs are candidate artifacts only. They are not independent ground truth.

## Required author and reviewer

- **Reference author:** a person with demonstrable descriptive geometry / computational geometry and papercraft or technical-drawing experience. They must disclose identity or controlled ID, qualifications, employer/relationship, prior involvement with MAKERVERSE or T08, conflicts, method, tools, and date. They must attest that expected outputs were derived without access to T08 implementation or outputs.
- **Independent checker:** a second person competent to reproduce geometry/topology checks from the frozen inputs and derivation notes. They must disclose their relation to the author and project. The checker is not automatically the owner, participant, or feasibility operator.
- **Feasibility operator:** later runs the frozen candidate and compares it to the already frozen reference; must not edit reference values after seeing a mismatch.
- **Owner:** must resolve the explicitly identified product choices before cases depending on those choices can be designated approved inputs or pass/fail criteria.

## Frozen package to prepare

Create a versioned package with immutable run/reference IDs (for example, `PAP-REF-<date>-<sequence>`; allocate a unique ID rather than reusing an example). Include canonical UTF-8 files, exact units, decimal precision, schema/version, SHA-256 manifest, derivation notes and a change log. Preserve superseded versions; corrections create a new version and never overwrite a frozen package.

### Case coverage and inputs

Cover each V1 family, keeping Cuboid (including supported square prism) distinct from Cube:

1. Cuboid: supported width, depth, height.
2. Triangular prism: prism length, triangular base/altitude or other owner-approved parameterization.
3. Square pyramid: base side and height.
4. Cube: equal-edge size.

For **each family**, provide at least two valid parameter tuples, eight valid tuples total, only after the supported range, units, decimal precision, and boundary definition are supplied by the owner/governing approved product contract. Include a supported-boundary tuple where both the boundary and its meaning are approved. Do not infer minimum/maximum dimensions from T08 fixtures or the ±1% print candidate. The existing `feasibility/fixtures/t08-paper-cases.csv` is a T08 candidate case set, not a complete owner-approved reference package; do not silently promote its values or assumptions.

Add uniquely identified negative cases, with a stated triggering invariant and expected blocking result, for: zero/negative/non-finite dimensions; invalid family-specific parameter relations (including unequal cube edges); degenerate faces/edges; self-intersecting geometry; non-developable or unsupported net request; disconnected adjacency; face-interior overlap; invalid fold pairing/edge length; tab-to-face or tab-to-tab collision; dimensions outside approved bounds; sheet-fit failure; and malformed units/precision. Cases whose expected outcome depends on unspecified product policy must be marked **BLOCKED—OWNER INPUT REQUIRED**, not assigned an invented error or tolerance.

Each row must include case ID, family, canonical input, units, precision, supported-bound status, intended outcome, requirement mapping, and any required owner decision. Keep invalid cases separate from valid reference cases.

## Independent calculations and expected records

The author must provide reproducible derivations and machine-readable expected records, not just pictures or a statement that an output “looks right.” For every valid case, freeze:

- **Solid geometry/topology:** named faces; vertices/edges; face count; edge lengths and relevant angles; face adjacency; adjacency edge identity; dimensions; and closure constraints. For cube/cuboid, verify opposite/equal dimensions and the square-prism subset only where the supported relation is defined. For the triangular prism, explicitly define and verify the triangle construction and all three side-face widths. For the square pyramid, derive slant edge/face dimensions from the declared base/height model. State coordinate convention and precision.
- **Net geometry:** face polygons in a declared 2D coordinate system; panel identifiers; net adjacency graph; fold-edge endpoint pairs and lengths; orientation; cut boundary; and fold reconstruction procedure. Independently fold/reconstruct the adjacency model or provide a second geometric construction that checks each shared edge. Confirm each expected face appears once, fold edges pair once, and the graph is connected. Net admissibility rules and whether alternative valid nets are allowed remain product decisions unless already approved.
- **Overlap and clearance:** a declared geometric method (for example, polygon intersection with boundary-touch semantics stated); results for face interiors and tabs separately; units/precision; and explicit distinction between geometric overlap and any unapproved material/kerf/clearance allowance. Do not invent epsilon or clearance thresholds; use owner-approved precision/tolerance or mark affected comparisons blocked.
- **Folds and tabs:** edge-to-panel assignment; fold/cut/score meaning; tab owner face, target mating edge/face, polygon vertices, depth/shape and orientation; collisions with faces/tabs; whether whole-panel transformations preserve geometry, connectivity and instruction mapping. Exact line styles, tab depth, edge selection, glue allowance, and collision clearance require approved values. Existing T08 candidate 8 mm tab depth is not product policy and must not be used as an approved expected value absent owner disposition.
- **Instruction mapping:** panel IDs and the expected mapping from every construction instruction to the affected panel/edge. The reference must specify what can be checked from the current T08 outputs and separately identify product-level instructions that T08 does not generate.

For each calculation, identify equations/algorithm, intermediate values, rounding stage, tool or manual method and version, and an independent spot-check. Include source references for mathematical conventions where applicable. A matching hash establishes file identity only, not correctness of the calculation.

## Print, sheet-fit and multi-sheet comparison

Before comparison, freeze per-case sheet profile and printable region (paper size, orientation, margins, non-printable region, units, printer/driver where physical printing is later authorized). These values are product/owner inputs; do not infer A4/A3/custom behavior from candidate files.

Reference author deliverables must provide:

1. Physical dimensions of every panel, tab, mark and complete layout; expected SVG/PDF page size and coordinate-to-millimetre transform; explicit 100% scale reference segment(s).
2. A deterministic fit calculation against the declared printable region, including rotation rule if permitted, tab/mark bounds, and the decision whether a case fits one sheet or needs multiple sheets.
3. For multi-sheet cases, frozen sheet count, item-to-sheet assignment, overlap-free joining/cut alignment marks, page order, identifiers, and a manifest whose entries correspond exactly to pages/files. If the product contract has not defined joining conventions or archive/manifest schema, record it as unresolved and do not declare package-level output conformant.
4. A comparison table for dimensions and coordinates with a predeclared precision/tolerance source. The existing ±1% at 100% print scale is a **candidate feasibility criterion** in the governing plan, not a new owner-approved production tolerance. Do not widen it or treat a digital geometry comparison as proof of print scale.

Actual printing, physical assembly, ruler/caliper measurements, photographs, and F-01 completion require separate physical-experiment authorization and operator/equipment. This document supplies no such authorization.

## Freeze, handoff and comparison protocol

Before the author sees candidate output: (1) freeze input/reference versions and environment/method notes; (2) record SHA-256 for every file and the manifest; (3) have the independent checker reproduce selected cases; (4) seal a read-only copy with date, author/checker IDs and provenance; (5) only then provide the candidate artifacts to the operator. Comparison reports must retain expected and actual values side by side, exact deltas, tolerance source, case result (`PASS`, `FAIL`, `BLOCKED`, `INCONCLUSIVE`), artifact hashes and reviewer. A mismatch is recorded, never “fixed” by editing a reference after observation. Any legitimate correction creates a new reference version, explains the defect, and reruns affected cases against both the prior and new records.

## Unresolved product assumptions to surface before relevant comparisons

The author must list, not resolve, at least: supported dimension ranges and units/precision; triangular-prism shape parameterization; interpretation of square-prism cuboid; permitted net trees/alternatives; geometry and overlap tolerance; boundary-touch behavior; material thickness/kerf/score allowances; tab depth, shape, edge selection and collision clearance; cut/fold/score line and label conventions; panel transformations; sheet sizes/orientation/margins/non-printable area; fit/rotation and multi-sheet joining policy; SVG/PDF dimensional conventions and packaging manifest; and whether candidate ±1% is acceptable for the specific experiment. Map each to the governing section or owner decision and mark dependent cases blocked until resolved.

## Deliverables and readiness checklist

The reference author returns:

- Frozen input catalogue for all four families, at least eight valid configurations once bounds are settled, plus individually specified negative/boundary cases.
- Geometry/topology tables, independent net coordinates and fold reconstruction, overlap/tab reports, instruction mapping, and derivation workbook/script or hand-checkable calculation sheets.
- Sheet-fit and single-/multi-sheet reference layouts, expected PDF/SVG dimensions/manifest fields, and print check-dimension list.
- Versioned file manifest with per-file SHA-256, author/tool provenance, independence statement, assumptions, deviations, and blocked decisions.
- Independent checker statement and reproduced spot-check evidence.

The package is ready to hand to the comparison operator only when every case has concrete inputs, an expected result or explicit blocked reason, all relied-on assumptions have an approved source, reference files are frozen and hashed, and independent checking is recorded. This does **not** pass F-01. F-01 remains open until independent comparison, authorized physical print/build evidence for all four families, and required user validation are separately completed and reviewed. Preserve Paper as the first formal studio comparison; Book and Brick reference preparation may proceed in parallel, but formal studio comparison remains Paper → Book → Brick.
