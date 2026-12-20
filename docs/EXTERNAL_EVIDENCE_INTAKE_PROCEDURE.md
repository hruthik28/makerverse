# External Evidence Intake Procedure

**Status:** Operational procedure for future submissions. No external evidence is represented as received by this document. It does not authorize OR-08, participant activity, physical experiments, Phase 7, or release.

## 1. Custody and storage boundary

The evidence custodian assigns each submission a globally unique ID `EXT-EVD-YYYYMMDD-NNNN`, using the UTC receipt date and the next unused sequence for that date. Record the ID immediately in the single intake table in [`PHASE_7_MOBILIZATION_PLAN.md`](PHASE_7_MOBILIZATION_PLAN.md#4a-owner-and-external-execution-checklist).

Keep submitted originals in an access-controlled evidence store outside the source repository and outside Git. The custodian must identify the approved storage location and access list before receiving sensitive, personal, consent, or security materials. The repository stores only a redacted intake record, non-sensitive manifests, and verified references to evidence. Do not place credentials, participant contact details, consent forms, raw recordings, private security findings, or production data in repository files.

Preserve the exact received archive or files as read-only originals. Do not rename or normalize original bytes. If a submission requires correction, receive it as a new evidence ID linked to the superseded ID; retain both originals and their manifests. Never overwrite, silently repair, or delete an earlier return. Retention and deletion follow an approved policy; do not invent durations.

## 2. Receipt and provenance record

For every submission, record:

- evidence ID, UTC receipt timestamp and local timezone;
- submitting person or organization (restricted identity record; use an assigned public code in the shared register if needed);
- role, assignment ID, package/protocol version, and exact scope;
- source channel and transfer method, receiving custodian, and custody timestamps;
- original filenames, byte lengths, media types, and SHA-256 hashes; archive hash before extraction and per-file hashes after safe extraction;
- stated source/provenance, authorship, qualifications, conflicts and independence attestations;
- immutable input/reference IDs and hashes, tool/runtime versions, calculation/test commands, and any source/licensing records;
- separate-checker identity, qualifications, conflict disclosure, cases checked, results, and attestations;
- requested decision, limitations, deviations, discrepancies, and links to prior/new versions.

Do not run submitted executables, macros, scripts, or active content during intake. Malware and file-safety inspection must use the approved isolated process and must be recorded separately from evidence acceptance.

## 3. Verification workflow and state model

Maintain one state per submission and one criterion-level outcome per mapped requirement:

1. **Received** — an original bundle is in controlled custody and has an ID; no integrity claim yet.
2. **Integrity checked** — listed hashes match computed hashes and the manifest identifies every received item. A match proves byte identity only.
3. **Provenance checked** — identities/qualifications, source material, independence/conflicts, frozen inputs, and separate-checker record meet the applicable work order. Missing or unauthenticated claims remain explicit.
4. **Structurally complete** — required files and fields are present and the bundle is readable under the declared formats. This is not criterion acceptance.
5. **Criterion reviewed** — each case is mapped to its governing requirement and assessed as PASS, FAIL, BLOCKED, or NOT APPLICABLE with evidence pointers and reviewer rationale.
6. **Accepted for criterion / clarification or remediation required / rejected as unusable** — record a scoped disposition, decision-maker, date, rationale, and any remaining limitation. “Accepted for criterion” applies only to the listed criteria and exact evidence version.

Never promote a bundle to a passed gate based only on receipt, hashes, completeness, a template, or the submitter's conclusion. Preserve discrepancies and failed cases. Any correction is a new immutable intake/version and must be rechecked from the beginning for affected criteria.

## 4. Workstream-specific acceptance checks

### Independent references and feasibility comparisons

- Verify that the author did not use MAKERVERSE prototype code/output as ground truth; expected outputs were frozen and hashed before comparison.
- Verify author and checker are distinct people; review qualification, conflict, independence, and provenance attestations. For Paper, Book, and Brick, reject a single individual presented as both author and independent checker.
- Confirm complete frozen input matrices, assumptions, units/precision, methods/intermediate calculations, tolerances and rationale, expected outputs, negative cases, tool versions, and case-to-requirement map.
- Verify checker coverage against the applicable work order and capture discrepancies. A checker sampling plan is acceptable only where the governing work order permits it and required boundary cases are covered.
- Comparison evidence must identify immutable prototype run/source hashes, reference ID/hash, exact command/tool versions, raw expected/actual outputs, comparator results, per-case status, and deviations. Formal comparison order is Paper → Book → Brick. Physical evidence requires separate authorization and its own intake.

### Security review

- Verify reviewer qualifications, independent identity/provenance, prior authorship, relationship and conflicts, frozen reviewed source/docs hashes, declared review modes, scope, report and finding evidence.
- Label static review, isolated runtime security testing, automated tooling, and penetration testing separately. Do not infer one from another.
- Findings need reproducible evidence, affected component, severity rationale, exploitability/impact, recommendation, disposition, remediation revision, and independent retest where required. No report itself changes OR-08 or OR-09.

### Participant and privacy evidence

- Do not receive or store participant data until the privacy/consent procedure and storage/access controls are approved.
- Keep identity/contact/consent linkage in the restricted store, separate from coded observations. Shared records contain only codes and approved summaries.
- Verify protocol version, eligibility/screening procedure, consent and recording choices, task scripts, coded session records, denominators, deviations, analysis and approved retention/deletion evidence.
- A blank form, recruitment plan, or unapproved consent proposal is not participant evidence.

### Visual references and physical work

- Keep MVR-VIS-01 v1.0 and its exact manifest/disposition separate; it approves only the seven documented captures. A later package has its own ID/version/hash and cannot broaden the old disposition.
- Verify each image's hash, source build/revision, route/state/viewport/browser, capture date, requirement mapping, and owner disposition. Screenshots do not prove functionality, accessibility, or behavior in uncaptured states.
- Physical returns require explicit separate authorization, named operator/observer/safety role, approved workspace/tools/materials, inspection records, raw measurements, photographs, output hashes, builds, deviations/incidents, and acceptance mapping. The sequence is Paper → Book → Brick.

## 5. Intake ledger fields

The linked mobilization register is the single index. Add one row per immutable submission/version with: evidence ID; received date/time; submitter code; workstream/assignment; source/provenance reference; original-store locator (restricted); archive/file hashes; frozen input/reference IDs and hashes; qualification/independence/checker status; required-deliverables status; discrepancy/findings references; per-criterion outcome; verification state; disposition and reviewer/date; supersedes/superseded-by links; and open actions. Keep sensitive identities and storage locators outside the shared repository where required.

## 6. Return path

The owner or designated custodian supplies the controlled intake location/channel and names the receiving custodian before a return is sent. Submit one indexed, version-pinned bundle per assignment using the formats in the applicable work order and [`EXTERNAL_VALIDATION_EXECUTION_PACKAGE.md`](EXTERNAL_VALIDATION_EXECUTION_PACKAGE.md). The custodian sends Codex the evidence ID, redacted manifest, verification-ready file/hash list, allowed access method, and any handling restrictions. Codex checks only evidence it is authorized to access, records criterion-level findings, and requests correction by creating a new linked intake version. No email, contact, appointment, or evidence submission is performed by Codex through this procedure.
