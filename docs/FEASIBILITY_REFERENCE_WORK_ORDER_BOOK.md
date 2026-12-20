# Book Studio Independent Reference Work Order

**Status:** Ready for assignment to an independent reference author. No reference outputs have been authored, approved, or compared yet. This work order does not authorize physical binding experiments, production implementation, or a feasibility-gate pass.

## Purpose and boundaries

Prepare an independently derived, reproducible oracle for the Book software-feasibility comparison in F-02/T09. Cover both V1 binding styles—saddle-stitch and pamphlet-stitch—and every supported input page count from 8 through 64, inclusive, in increments of four. The approved Book scope and distinction between the two construction methods remain governed by [Product Decisions PD-018–PD-022](PRODUCT_DECISIONS.md) and the [PRD](PRD.md). The prototype is a candidate generator only; it is not a source of expected values.

The independent author must not derive expected values by copying or transforming T09 output. The author prepares the reference from the governing product contract and independently documented calculations. A second qualified checker must reproduce or review the calculations and provenance before expected outputs are frozen. If an owner-controlled convention is unresolved, record the result as provisional and do not use it as a pass/fail oracle until the relevant decision is resolved.

## Roles and independence

- **Reference author:** Book imposition or print-production competence; no authorship of MAKERVERSE T09 calculations or outputs. Disclose employment, financial, personal, and prior-design conflicts.
- **Independent checker:** Recomputes selected boundary and representative cases from the frozen input package; must not be the T09 author and must record discrepancies before any revision.
- **Evidence custodian:** Records source documents, versions, calculation method, raw outputs, approval state, hashes, and change history. The custodian may not silently normalize disagreements.
- **Owner/product decision-maker:** Resolves provisional product conventions. No decision is presumed from this work order.

## Frozen input matrix

Create one machine-readable row for each Cartesian pair:

- Binding: `SADDLE_STITCH`, `PAMPHLET_STITCH`.
- Printed page count: `8, 12, 16, 20, 24, 28, 32, 36, 40, 44, 48, 52, 56, 60, 64`.

Thus the primary matrix has 30 cases. Freeze a canonical input file and a human-readable table with SHA-256 before deriving expected outputs. Each row must state:

- stable case ID, binding, printed page count, page identifiers and their declared reading order;
- trim dimensions, unit, stock/profile identifier and version, grain/orientation assumptions if relevant;
- signature capacity/profile and version, sheet dimensions, printable area and margins;
- binding-specific mark/profile inputs and version;
- any cover, spine, allowance, thread, staple, or hole inputs required by the governing contract;
- provenance for each value and its status: approved, directly specified, or provisional pending owner decision.

Do not fill missing product values with numbers from T09 fixtures. The current prototype fixture uses candidate 148×210 mm trim, 297×210 mm sheet, and candidate 8/16-page capacities; those are not approved profiles. Either obtain approved values from governing records or mark those inputs provisional and separate exploratory results from acceptance evidence.

## Independent calculation and output specification

For every frozen case, independently calculate and publish the following intermediate and final results in a documented decimal/unit convention:

1. **Page and leaf accounting:** The logical page sequence, face/side assignment, leaf and sheet counts, and a bijection showing that every required printed page appears exactly once. Record any required blank slot explicitly; never silently add, delete, or renumber a printed page.
2. **Signature composition:** Signature membership, order, capacity use, partial-signature behavior, and boundaries. Show intermediate arithmetic so the checker can reproduce it.
3. **Imposition:** For every physical sheet, identify each side, position, orientation, and logical page ID. Supply a table plus a vector or diagram representation with coordinate origin, axes, units, and transforms stated.
4. **Binding distinction:** Saddle-stitch reference output must identify nested folded-sheet order and staple operations/mark locations. Pamphlet-stitch reference output must identify the approved hole pattern, sewing path, and thread/material quantities only where the source contract defines those values. Do not treat one method as a relabeling of the other.
5. **Marks and clearances:** Record fold, trim, registration, staple/hole, sewing, and other required marks; include coordinates, tolerances, and bounds checks. If product tolerances or mark patterns are unresolved, report measurements without asserting pass/fail against an invented tolerance.
6. **Dimensions and fit:** Record trim, imposed sheet, cover/spine, margins, and printable-area dimensions with units and source. Identify overflows, rotations, and sheet-fit decisions. Keep candidate values clearly separate from approved acceptance thresholds.
7. **Materials and instructions:** Where the approved contract defines them, independently derive material counts and ordered construction steps with stable page/signature/sheet/mark references. Otherwise mark the projection unavailable pending the named product decision.
8. **Comparison exports:** Provide a complete structured reference table for all sheets and a reviewable vector/PDF representation. Include a manifest tying each artifact to the exact input-row ID, calculation version, source/provenance, author/checker, and digest. Reference files must not be generated by the T09 CLI.

### Blank-slot convention

The requirement is to expose required blank-page positions and never silently alter the entered printed-page count ([Product Decisions PD-018](PRODUCT_DECISIONS.md); [UX Book journey](UX_FLOWS.md)). The prototype's end-padding `0` value is only a candidate convention. Do not declare end-padding, a particular blank identifier, or placement policy authoritative unless the owner-approved contract defines it. The reference author must document the alternatives considered, produce a clearly labelled provisional branch if useful, and identify the owner decision needed before freezing expected outputs. A provisional branch cannot pass the formal comparison.

## Independent provenance and freeze procedure

1. Archive the exact governing requirement revisions and this input matrix before calculation. Record filenames, revision/version if present, and SHA-256.
2. Record reference-author and checker qualifications, independence/conflict declarations, tools and versions, units, decimal/rounding rules, coordinate convention, and calculation steps.
3. Author expected values independently from the prototype. Preserve intermediate worksheets/source and raw exports.
4. Have the checker reproduce all 30 cases or record an explicit justified sampling plan approved for the reference process; independently recalculate minimum/maximum page-count cases and each binding's signature-boundary cases at minimum. Discrepancies remain visible and unresolved until adjudicated.
5. Freeze accepted reference source, input matrix, expected outputs, checker record, and manifest together under a new unique, immutable evidence-run identifier. Hash every file. Do not overwrite a prior run; corrections create a new run linked to the superseded run and explain the delta.
6. Only after a separately authorized comparison run, compare T09 outputs against the frozen oracle. Report each mismatch, exact values, and affected requirement. Do not adjust either side merely to force agreement. Keep software comparison, print checks, and physical bindings as separate evidence.

## Acceptance of the reference package

The independent-reference package is complete for software comparison only when:

- all 30 input cases are present and every value has source/status;
- page permutations, blanks, signature boundaries, both method-specific mark/material projections, and all sheet dimensions are explicit or formally marked blocked by a named unresolved decision;
- the reference is authored without T09-derived expected values and its provenance is reviewable;
- checker evidence covers every case or an approved reproducible coverage plan and the required boundary cases;
- input, calculation source, intermediate values, expected outputs, and manifest are frozen and hash-verified;
- each unapproved assumption is visibly provisional and excluded from pass/fail conclusions.

This package alone does not establish print scale, material behavior, usability, or successful binding. The [Feasibility Plan F-02](FEASIBILITY_PLAN.md) separately requires print measurement and physical construction of at least one example per binding. Those experiments remain unauthorized until separately approved and must be performed and documented by a human operator with the specified materials and evidence. User study and owner visual approval are separate gates.

## Current T09 baseline and limitations

The current T09 CLI covers deterministic candidate imposition for both styles, explicit candidate `0` blank slots, CSV/SVG/PDF outputs, and page multiplicity checks. Its fixture exercises only 8- and 64-page examples for each style; the unit suite covers candidate page counts in increments of four using candidate 16-page signatures. It does not provide independent expected outputs, approved binding profiles, materials/cover/spine calculations, mark coordinates, or print-ready exports. See [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md) and [T09 task scope](TASK_BREAKDOWN.md).

## Handoff checklist

- [ ] Confirm the current approved Book requirements and identify unresolved policy values.
- [ ] Appoint independent author and checker; record qualifications and conflict disclosures.
- [ ] Freeze the 30-row input matrix and hash it before reference generation.
- [ ] Produce complete per-case calculations, outputs, provenance, and manifests.
- [ ] Resolve discrepancies without altering prototype/reference to force a match.
- [ ] Keep provisional conventions, print checks, physical builds, participant evidence, and owner approvals separately classified.

