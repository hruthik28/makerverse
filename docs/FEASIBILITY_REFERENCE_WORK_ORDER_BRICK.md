# Brick Independent Reference Author Work Order

**Purpose:** Prepare a frozen, independent oracle for the already-authorized disposable T10 Brick feasibility prototype and the later F-03 comparison. This is a work order only. It records no comparison, physical experiment, participant result, or approval. Physical experimentation and production implementation remain separately unauthorized; Phase 7 remains NOT READY.

**Governing sources:** [PRD §5.3 and §8](PRD.md), [F-03 feasibility gate](FEASIBILITY_PLAN.md), [Brick runsheet](FEASIBILITY_EVIDENCE_RUNSHEETS.md), [external validation package §3](EXTERNAL_VALIDATION_EXECUTION_PACKAGE.md), [T10 implementation and limitations](FEASIBILITY_RESULTS.md), and [T10 owner authorization](OWNER_DECISIONS_REQUIRED.md). In case of conflict, the approved PRD and feasibility acceptance criteria govern; this work order does not change them.

## 1. Independence and roles

Appoint a reference author with demonstrated experience in discrete 3D/grid modeling, component/BOM reconciliation, and reproducible engineering calculations. The author must not have implemented T10, authored its expected results from its outputs, or have a financial or delivery interest in passing it. Record identity, qualifications, relevant prior work, conflicts, access to prototype outputs, and an independence declaration. A separate checker must reproduce selected calculations from the frozen inputs and requirements and verify the reference bundle hashes.

The reference author may use the candidate input files as the scenario definition, but must derive expected results independently from the written rules and catalogue data. The author must freeze and hash the oracle bundle before receiving or comparing T10 outputs. Do not use MAKERVERSE outputs, manifests, PDFs, CSVs, tests, or code as ground truth. T10 outputs may be released to the author only after the independently authored reference bundle is timestamped and hashed.

## 2. Frozen scenario inputs and catalogue provenance

Use a versioned, noncommercial, generic catalogue. Freeze the complete catalogue release and a manifest containing SHA-256, author/source, license or creation provenance, units, coordinate convention, grid pitch, footprint dimensions, height, connector/connection classes, supported colors, legal orientations, compatibility rules, and exclusions. Do not identify parts as compatible with a commercial or proprietary system.

The current T10 synthetic catalogue and cases are candidate test data, not independent expected values:

- `feasibility/fixtures/t10-brick-catalogue.csv`
- `feasibility/fixtures/t10-brick-cases.csv`
- `feasibility/evidence/T10/manifest.txt`
- [current prototype results and hashes](FEASIBILITY_RESULTS.md)

Freeze the exact inputs used for each comparison in a separate case bundle. At minimum, include the house and two distinct PRD-approved examples; all supported catalogue identifiers, colors, connection classes, and rotations; valid connected and multi-stage layouts; out-of-grid placement; unsupported identifier and orientation; duplicate identity; collision; disconnection; known-zero stock; unentered/unknown stock; and any supported stack/vertical relation. The T10 sample's two-part catalogue and six layouts are insufficient by themselves to satisfy the three-example acceptance gate. The independent author must not silently invent product parts, audience needs, dimensions, or compatibility.

For each example, record a stable case ID, source/configuration hash, units, grid origin and axes, placement ID, component ID, color, integer coordinates, orientation, stage assignment, inventory record (including the distinction between absent/unknown and explicit zero), and expected validity. A case may use a synthetic catalogue to test deterministic calculations, but state that it cannot establish real availability, usability, physical fit, structural strength, or audience relevance.

## 3. Independent calculations and expected results

The reference bundle must state algorithms and intermediate values sufficiently for a second person to reproduce the result by hand or with a separately authored calculation. Use exact integer/grid arithmetic where the frozen contract permits it; document rounding and boundary conventions where it does not. Do not fill unresolved product policy with an unapproved value.

For every frozen example, produce:

1. **Catalogue resolution:** one row per placement with resolved identifier, description, dimensions, height, color, connector class, supported orientation, transformed footprint, and an explicit unsupported/missing disposition. Unsupported parts or rules are not substituted silently.
2. **Placement and rotation:** independently transform each footprint for every supported quarter-turn (and any other rotation only if an approved rule exists); verify snap/grid coordinates, vertical level, and stable placement identity through move/rotate/remove sequences. Record before/after bounds and the convention for rotations about the placement origin.
3. **Connectivity:** an explicit graph of placement nodes and permitted contacts/edges, with the exact contact rule applied to each edge. Identify connected components, disconnected placements, unsupported connector combinations, and any connection rule that cannot be resolved from approved requirements. Matching connection-class labels alone is not proof unless that rule is explicitly part of the frozen candidate catalogue.
4. **Collision:** independent pairwise occupied-volume or approved footprint intersection checks, including boundary-touch semantics, vertical overlap, rotated extents, and collision pairs. The current prototype's axis-aligned footprint screening is a limited candidate and does not define product collision semantics.
5. **Inventory and bill of materials:** count required quantities by component ID and color from placements; independently recompute after edits and by stage. Represent known zero separately from unknown/unentered inventory. Calculate available, missing, and unknown quantities only according to the governing output contract. Include blocked layouts where required and explain whether required quantities remain reportable.
6. **Staging:** define an independent stage oracle for each of the three examples. List placement IDs exactly once, in deterministic order, with prerequisites satisfied. Record stage number/label, added components, per-stage counts, cumulative state, and the consolidated list. The author must derive the stage sequence from the frozen task and must not copy the T10 ordering.
7. **PDF/CSV projections:** specify every expected CSV row/field, escaping, units, IDs, colors, required and available/missing quantities, stage order, and stable sort keys. For the staged PDF, define expected page count, page/stage association, labels, visual placement/orientation, component identifiers/colors/quantities, consolidated list, page numbers, and project identity. Compare semantic content and geometry to the reference; a byte-for-byte PDF match is not required unless a deterministic serialization contract explicitly says so. Record any non-deterministic PDF metadata separately.

Negative cases must have exact expected classifications and identify whether the structure is rejected, reported as blocked, or still permits a limited BOM. The oracle must not imply a complete or buildable result after a blocking collision, disconnection, unknown part, or unsupported rotation.

## 4. Frozen deliverables and comparison protocol

Before comparison, deliver one immutable reference package containing:

- signed/dated author independence and conflict declaration;
- catalogue provenance and license/noncommercial statement;
- frozen scenario inputs and input manifest;
- requirements-to-case traceability for BRK-CAT-01 through BRK-NEG-07 and F-03;
- calculations, intermediate tables, connection graphs, collision pairs, BOMs, inventory states, and stage oracles;
- expected CSV schema/rows and PDF page/visual-content checklist;
- unresolved assumptions and unsupported cases;
- a `SHA256SUMS` manifest covering every package file.

A separate checker records the cases independently recomputed, discrepancies, and checker identity before the comparison is authorized. Preserve the first frozen bundle unchanged. Corrections create a new version and new hashes with a change log; never overwrite the original oracle or prototype evidence. Then execute comparisons against a separately identified immutable prototype evidence run, record each difference without tuning either side to force a pass, and retain both expected and actual files, commands, tool versions, logs, and hashes. A comparison is **blocked**, not passed, until the oracle and checker requirements are met and the comparison is actually performed.

## 5. Required acceptance mapping

| Existing requirement | Independent reference evidence |
|---|---|
| `BRK-CAT-01` | Resolved catalogue row and exact supported/unsupported result for every placement in all three examples. |
| `BRK-GRID-02` | Expected snapped coordinates, identity preservation, and transformed dimensions for each tested placement action and supported orientation. |
| `BRK-CONN-03` | Independently enumerated contact graph, compatible connections, disconnected components, collision pairs, and invalid connection-class outcomes. |
| `BRK-INV-04` | Independently derived part/color BOMs for valid and blocked layouts, with explicit-zero and unknown-inventory projections. |
| `BRK-STAGE-05` | Stable stage partition and order, prerequisite relation, one-time assignment of all placements, per-stage and cumulative counts. |
| `BRK-OUT-06` | Complete expected CSV rows and staged-PDF content/page checklist derived from inputs and oracle. |
| `BRK-NEG-07` | Exact rejection/block classification for out-of-grid, collision, disconnection, unknown identifier, duplicate identity, and unsupported rotation; expected absence of misleading complete output. |

F-03 passes only if the three distinct examples, all supported catalogue/connection/rotation classes, required negatives, independent quantity calculations, deterministic stages, and PDF/CSV comparisons satisfy the governing acceptance criteria. The separate audience study must show actual mapping from generic entries to real available components; a synthetic catalogue or reference calculation cannot satisfy it.

## 6. Explicit boundaries and unresolved inputs

This work order does not approve catalogue contents, grid dimensions, connection compatibility, collision tolerances, supported vertical stacking, rotation semantics beyond already approved rules, staging policy, commercial interoperability, physical construction, or audience suitability. Mark each such assumption **provisional** until resolved under the governing owner-decision process. Do not broaden T10 or change V1 scope to make an example pass.

No physical assembly, strength/safety claim, actual inventory audit, participant activity, production workflow, application integration, or release is authorized here. Physical F-03 still requires its own authorization, safe workspace, generic parts matching the frozen catalogue, bins/labels, measurement and photo records, operator, observer, and approved procedure. The T10 CLI remains a disposable software probe; its output is not a production BOM or validated construction instruction.

## 7. Handoff checklist

- [ ] Owner separately authorizes any physical experiment before scheduling or building.
- [ ] Independent author and separate checker are named; qualifications, conflicts, and independence evidence are recorded.
- [ ] Three distinct examples and catalogue revision are frozen without prototype-derived expected values.
- [ ] All assumptions and unresolved rules are listed before expected outputs are created.
- [ ] Oracle bundle, traceability, and hashes are independently checked and frozen.
- [ ] Comparison uses a new immutable T10 evidence-run ID; neither prior evidence nor oracle is overwritten.
- [ ] Mismatches and limitations are recorded verbatim; no output/reference tuning to force agreement.
- [ ] Physical supply mapping remains a separate participant/evidence gate.
