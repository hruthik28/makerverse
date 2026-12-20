# OD-R3 / OD-R4 Clock, Read and Recovery Final Independent Re-audit

## Executive verdict

**NOT READY**

Milestone 6.24 materially improves the watermark, destination decoder and honest-recovery contracts, but the detailed contracts still have correctness and recovery gaps that should be corrected before detailed owner approval:

1. `DEC-13` incorrectly gives `503 CURRENT_DECODER_UNAVAILABLE` for an unsupported submitted target and leaves the archive-only copy response unspecified.
2. `DEC-07` does not identify an exact response variant and HTTP status for verified archive/metadata whose semantic interpretation is unavailable.
3. `DEC-14` combines an unavailable destination decoder and late readback-integrity failure without specifying each outcome separately.
4. Save reconciliation does not define how the exact committed result is established once same-ID replay/receipt recovery is no longer available or the receipt has expired.
5. `REC-08` only restores recovery “where context exists”; durable browser mutation context is explicitly unsettled, so recovery after unload is not assured.

These are contract defects or gaps, distinct from implementation evidence still required for durability, failover, decoders, browser recovery and feasibility. Architectural directions OD-R3 and OD-R4 remain **Approved with edits**; detailed contract approval remains pending. **Phase 7 / Milestone 7 is NOT READY and unauthorized. OR-08 has not started.**

## Reviewer independence and scope

An independent explorer reviewer who did not author Milestone 6.24 inspected the current clauses and acceptance cases and returned findings without editing or creating files. I independently spot-checked the cited normative language, case table, decision statuses, fixtures and repository state before writing this report.

Reviewed the requested documents: `AGENTS.md`; `OD_R3_OD_R4_CLOCK_READ_RECOVERY_INDEPENDENT_REAUDIT.md`; `OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md`; this cycle’s `OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md`; `OD_R3_OD_R4_READ_REPLAY_RECOVERY_INDEPENDENT_REAUDIT.md`; `OD_R3_OD_R4_CONTRACT_AUDIT.md`; `OD_R3_OD_R4_REMEDIATION_PLAN.md`; `DATA_MODEL.md`; `API_SPECIFICATION.md`; `SECURITY_DESIGN.md`; `UX_FLOWS.md`; `SCREEN_SPECIFICATIONS.md`; `TEST_STRATEGY.md`; `RELEASE_CRITERIA.md`; `OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`; `OWNER_DECISIONS_REQUIRED.md`; `OPEN_QUESTIONS.md`; `PROJECT_STATUS.md`; and directly referenced implementation-planning and fingerprint documents. Requested `docs/decisions.md` and `docs/CONTEXT.md` are absent; available decision context is in `OWNER_DECISIONS_REQUIRED.md`, `OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `ARCHITECTURE_DECISIONS.md`, and `OWNER_DECISIONS.md`.

No normative source, prior audit, fixture, implementation or owner decision was edited. This report is the only file created by this audit.

## A. Watermark initialization, monotonicity and uncertain persistence

### Findings

`DATA_MODEL.md` → **Database clock trust and commit fence** defines PostgreSQL-primary UTC microsecond time, a durable per-lineage `E = max(previous durable E, current trusted PostgreSQL sample)`, serialization, persistence before classification, and fail-closed handling when trust or watermark state is missing/unreconciled. It uses the same `E` for receipt expiry and `Mutation-Not-After`; equality closes a deadline. **First-use watermark initialization** adds positive never-initialized lineage evidence, atomic durable marker plus sample, serialized concurrent bootstrap, and prohibits classifying before confirmation. **Uncertain watermark persistence and restart** distinguishes proven control commit/rollback from uncertainty and fences classifications, replay, expiry, and affected writes. **Durable clock-fence ownership** holds fencing through durable commit/confirmed rollback. These clauses close the 6.23 first-use and uncertainty findings at the level of required invariants.

The contract does not specify the concrete authority/evidence format by which provisioning attests “never issued,” proves that the same database lineage has not been restored or forked, or establishes a complete durable control-write outcome after commit acknowledgment loss. It correctly says absence is insufficient and keeps the system fenced, but terms such as “proves” and “verified primary” have no concrete proof procedure or acceptance oracle beyond the invariant. This is an implementation and database operational evidence dependency, and the per-case response oracle is shared rather than fully expressed in each WMR row.

Concurrency, independent persistence and recovery are coherently stated: E advances under a shared serialization authority; the advance is not rolled back with a business mutation; replays and expiry share E; uncertainty holds the fence. No contract path authorizes a fresh application/database sample without initialization/trust checks. Still, without the physical control store/serialization mechanism and recovery proof, the document cannot establish that stale readers, an old writer, database restore or failover cannot bypass the stated fence. Do not treat the prose as implementation proof.

### WMR acceptance-case review

| Case | Independent result | Evidence / remaining limit |
|---|---|---|
| WMR-01 | Specified; implementation evidence required | `DATA_MODEL.md` → First-use watermark initialization says one durable marker/sample and waiters. No concrete attestation storage or serialization implementation exists. |
| WMR-02 | Specified; recovery evidence required | Confirmed rollback may retry only with verified never-initialized evidence. The test must distinguish authoritative proof from an absent row; row states this distinction but has no mechanism. |
| WMR-03 | Specified; implementation evidence required | Uncertain persistence fences all paths and retains identity. Exact durable reconciliation mechanism remains unverified. |
| WMR-04 | Specified; implementation evidence required | Restart requires original control-write reconciliation, not stale E or absent receipt. Process/database recovery behavior is not implemented. |
| WMR-05 | Specified; client-evidence test required | E persists independently of business rollback; harness-only rollback must not show failure. Requires an application-correlated noncommit response to prove the UI branch. |
| WMR-06 | Specified at contract level | Prior closure and max watermark prevent regression around T−1/T/T+1; database concurrency barriers must prove the shared serialized state. |
| WMR-07 | Specified; implementation evidence required | Replay and cleanup share the fence/E. Concurrent lock ordering and interrupted cleanup remain implementation tests. |
| WMR-08 | Conditional on supported database evidence | A complete prefix including lost-ack commits and former-writer fencing is required. No replication configuration or proof method is approved or verified. |
| WMR-09 | Specified fail-closed | Candidate with missing commit or unfenced former writer remains fenced; this does not define a recovery mechanism beyond verified original/complete state. |

**Audit A verdict:** no newly identified rule explicitly permits untrusted eligibility. Documentation is substantially corrected, but durability proof and concrete recovery evidence remain an implementation/operations prerequisite. Promotion is not demonstrated safe by this documentation alone.

## B. Database durability and primary promotion

`DATA_MODEL.md` → **Supported primary promotion** distinguishes durable commit from client/database acknowledgment, explicitly includes commits whose acknowledgment was lost, requires the prior writer to be conclusively fenced, and requires proof of a complete durable prefix covering watermark, receipts and business mutations. It rejects automatic asynchronous promotion that can discard a former-primary commit and states that synchronous acknowledgment alone is insufficient. If lineage completeness or watermark freshness is unproven, replay, expiry and affected writes stay fenced. No actual replication mode is asserted as configured.

This is a conservative admission rule, but “durable WAL/transaction evidence” or a “reviewed replication/durability guarantee” is not yet an operationally testable proof procedure: no cutoff authority, required WAL/LSN evidence, backup/restore point relationship, handling of former-primary local commit ambiguity, or responsible approval evidence is named. WMR-08 assumes the condition can be proven; it does not say how. This is appropriately retained as a database durability/implementation gate, not a reason to assume failover passed. A promoted server being healthy/reachable is explicitly insufficient.

**Audit B verdict:** acceptable fail-closed direction; supported failover model remains unverified and operationally underspecified. No asynchronous data-loss mode may resume service under this contract. Require verified database configuration and rehearsed recovery before enabling clock-dependent paths.

## C. Save evaluation, archive integrity and decoder lifecycle

### Save and evaluation

`API_SPECIFICATION.md` → **Saved and evaluated response semantics** separates persistence from evaluation. `BLOCKED` appears only in evaluated findings; intentionally skipped work uses `SavedInputsOnly`, `compatibility.status: NOT_EVALUATED`, `derived:null`, and no findings; evaluation dependency failure uses an explicit unavailable/temporary variant with `derived:null`, not `BLOCKED` or `NOT_EVALUATED`. Typed reads with `includeDerived=false` do not imply validation, preview or export eligibility. Export rechecks the eligible head and runs required validation.

This is internally clear for skip versus evaluation and dependency failure. Remaining concern is save reconciliation: API **Authoritative recovery evidence** allows history evidence only if it identifies the exact mutation authoritatively, but no mechanism is specified to correlate a save to its committed revision if the receipt has expired, exact replay is closed, or the response is lost after retention. The saved-response shape and save receipt identity are described, but the contract leaves an unresolved original mutation as **Outcome unknown** without defining a recovery path once receipt evidence is unavailable. This is captured in REC-01 below.

### Archive verification

`API_SPECIFICATION.md` → **Historical readability and execution** and **Archive verification without a typed decoder** distinguish archive byte/digest and schema-independent metadata/provenance checks from schema interpretation, editable decoding, and execution. An archive digest is not claimed to prove semantic validity. Current heads cannot receive archive-only success; missing current decoder returns `503 CURRENT_DECODER_UNAVAILABLE`. Deliberately retired/unsupported non-head history returns `SchemaUnavailable`; unexpectedly missing advertised history decoder returns `HistoricalDecoderUnavailable`; corruption/missing required evidence and transient access are distinguished.

**DEC-07 is incomplete:** it requires returning retained archive/metadata when semantic interpretation is unavailable but does not select the response type/status or show how the condition maps to the wire union. The API has `SchemaUnavailable` / `HistoricalDecoderUnavailable` variants for other conditions; it does not state which one is used for metadata preserved without any semantic interpreter. DEC-05/08 do not fully cover this separate state. Consequently callers cannot distinguish it deterministically from unsupported schema, unexpected decoder loss, or integrity failure.

### Current-head and destination decoder safety

`DATA_MODEL.md` → **Current-head decoder compatibility and recovery** / **Destination head admission** and `API_SPECIFICATION.md` → **Destination current-head compatibility** cover project/initial revision creation, copy (current or retained typed source), conflict copy, template-derived creation/replacement, and approved schema transition. They require a compatible decoder across all serving builds before capacity/durable allocation and exact typed readback before commit, with no partial project/head/revision/pin/counter/receipt on late mismatch. The source decoder is needed only to obtain typed inputs; a previously frozen typed payload may originate from history even after source decoder retirement. Archive-only bytes cannot serve as typed copy inputs. This preserves the existing copy model and does not silently change source admission policy.

The destination compatibility invariant is strong enough to prevent an admissible current head being committed without a verified destination decoder, conditional on implementation enforcement. But rejection mapping is inconsistent/incomplete in the acceptance cases: DEC-13 maps unsupported destination schema to decoder-unavailable 503; DEC-14 does not distinguish the pre-commit unavailable decoder from a late integrity/readback mismatch. See the findings below.

## D. Client-visible recovery, unload behavior and all 31 cases

`API_SPECIFICATION.md` → **Authoritative recovery evidence**, `SECURITY_DESIGN.md` → **Input and output controls**, and `UX_FLOWS.md` → **Save, validation, and concurrency recovery** consistently say harness-only rollback is not client proof, preserve the original mutation identity, and reserve **Save failed** for authoritative correlated noncommit evidence. The in-app warning is exact in UX and [W2 workspace](SCREEN_SPECIFICATIONS.md#shared-workspace). **Stay**, **Check status**, and **Leave** consequences are described. Native `beforeunload` text/display is not promised; display, suppression, dismissal or navigation does not prove outcome.

However, `REC-08` says unknown state is restored “where context exists.” `SECURITY_DESIGN.md` says durable browser draft/receipt context requires separate review. The contract neither promises that identity survives page unload nor defines a reliable post-unload path when it does not. If context is lost, the UX preserves uncertainty but cannot perform same-ID reconciliation; no alternative status mechanism is specified for save. This is an explicit recovery boundary, not evidence of cancellation. REC-01 similarly assumes an exact committed save result can be returned by owner reconciliation without defining the post-expiry correlation mechanism.

| Case | Independent result | Finding / test condition |
|---|---|---|
| WMR-01 | Specified; implementation required | Concurrent first use is serialized; verify durable marker and no premature classification. |
| WMR-02 | Specified; implementation required | Confirmed bootstrap rollback versus absent/unresolved initialization must be distinguishable. |
| WMR-03 | Specified; implementation required | Acknowledgment loss fences all dependent operations; verify authoritative control-write reconciliation. |
| WMR-04 | Specified; implementation required | Restart cannot infer rollback from missing row or timeout; verify control identity and prior-writer fencing. |
| WMR-05 | Specified; implementation required | Separate watermark commit from business rollback; client failure only after authoritative response. |
| WMR-06 | Specified; implementation required | Non-regressing boundary covers T−1/T/T+1 and prior closure. |
| WMR-07 | Specified; implementation required | Replay/expiry share E and remain fenced through uncertain control transaction. |
| WMR-08 | Conditional / implementation required | Complete lineage and lost-ack durability need a verified supported primary-promotion mechanism. |
| WMR-09 | Specified fail-closed | Incomplete lineage or unfenced former writer prevents replay, expiry and writes. |
| DEC-01 | Resolved at documentation level | Save skip: `SavedInputsOnly`, `NOT_EVALUATED`, no findings. |
| DEC-02 | Resolved at documentation level | Executed validation may yield `BLOCKED` while persistence remains committed. |
| DEC-03 | Resolved at documentation level | Evaluation failure is a dependency variant, not `BLOCKED` or skipped. |
| DEC-04 | Resolved at documentation level | Typed current GET without derivation remains available despite derivation-only resource failure. |
| DEC-05 | Resolved at documentation level | Verified retired-schema archive is not a semantic/editability claim. |
| DEC-06 | Resolved at documentation level | Missing/corrupt required archive follows integrity error; transient access remains distinct. |
| DEC-07 | **Unresolved** | No exact wire variant/status for verified metadata/archive lacking semantic interpreter. |
| DEC-08 | Resolved at documentation level | Unexpectedly missing advertised historical decoder has distinct archive-only variant. |
| DEC-09 | Resolved at documentation level | Missing current-head decoder returns 503; no archive fallback. |
| DEC-10 | Partially resolved | Decoder precondition/no-side-effect requirement clear; test exact errors and atomicity in implementation. |
| DEC-11 | Partially resolved | Destination tuple/pins/readback and atomic result specified; runtime verification remains. |
| DEC-12 | Resolved at documentation level | Frozen typed historical payload can copy despite later source decoder retirement; destination decoder still required. |
| DEC-13 | **Unresolved / contradictory** | Unsupported target version is not `CURRENT_DECODER_UNAVAILABLE`; archive-only payload outcome is unstated. |
| DEC-14 | **Unresolved** | Distinguish early decoder-unavailable 503 from late readback-integrity failure and its exact response. |
| REC-01 | **Partially resolved** | Correlation is required, but exact save recovery after receipt/replay availability ends is unspecified. |
| REC-02 | Resolved at documentation level | Application communicates authoritative noncommit and no delivery can still commit. |
| REC-03 | Resolved at documentation level | Harness-only rollback retains **Outcome unknown**. |
| REC-04 | Resolved at documentation level | Lost acknowledgment/unknown commit retains original identity and unknown state. |
| REC-05 | Conditional | Same-ID/body replay only when OR-03 makes eligibility provable; implementation test required. |
| REC-06 | Resolved at documentation level | Closed/unclassifiable retry window is not noncommit proof. |
| REC-07 | Resolved at documentation level | Exact in-app warning/actions do not imply cancellation or issue a replacement ID. |
| REC-08 | **Partially resolved** | Browser claims are accurate, but after unload there is no guaranteed durable identity/context for reconciliation. |

The matrix covers all 31 IDs individually. The global test-oracle paragraph in the correction report requires internal DB outcome, application knowledge, wire result, visible state and prohibited side effects to be separately captured. Individual rows still omit some of those fields, but the shared rule applies. This is most consequential for WMR cases where exact generic response and UI state are not row-specific; clarify in test definitions before treating these as executable acceptance tests.

## E. Reassessment of the 15 original OD-R3 / OD-R4 findings

The original audit lists H1–H7, M1–M5 and L1–L3. The 6.23 audit traces all 15 and Milestone 6.24 primarily affects H1, H4, M1/M2, M3 and L2. Contract documentation does not satisfy implementation evidence or independent owner choices.

| ID / severity | Current disposition and exact evidence | Status / remaining dependency |
|---|---|---|
| H1 · High — expiry/uniqueness | `OD_R3_OD_R4_CONTRACT_AUDIT.md` → High; `DATA_MODEL.md` → Receipt reservation and expiry, Database clock trust and commit fence; Milestone 6.23 → A; final corrections → WMR-01–09. | **Partially resolved.** Deterministic cutoff/expiry and fail-closed watermark rules are specified; durable lock/watermark and uncertain-write proof need database tests. OR-03 policy remains. |
| H2 · High — copy recovery after source deletion | Original audit → H2; API → Copy reconciliation; UX → Save, validation, and concurrency recovery; final correction → REC-04–07. | **Resolved at documentation level.** Owner-only create/copy reconciliation and source masking are specified; owner OR-01 and implementation evidence remain. |
| H3 · High — version/resource-pin transitions | Original audit → H3; API → Version and resource transitions, Destination current-head compatibility; Data model → Resource pin lifecycle; final correction → DEC-10–14. | **Partially resolved.** Destination decoder invariant is clearer, but OR-02/OR-07 still govern copy/pin admissions, and DEC-13/14 need correction. |
| H4 · High — historical read consistency/interleavings | Original audit → H4; Data model → Mutation and replay ordering; API → Historical readability and execution; final correction → DEC-05–09. | **Resolved at documentation level; implementation unverified.** Snapshot/read stages and archive boundary are specified; DEC-07 remains a new response gap; PostgreSQL interleaving tests required. |
| H5 · High — legacy migration coverage/recovery | Original audit → H5; Data model → Migration and compatibility; 6.23 assessment → H5. | **Resolved at documentation level; implementation unverified.** Persistent fences, preflight/restart/recovery rules exist; OR-06 only if unrecoverable rows are discovered; PostgreSQL migration/restore evidence remains. |
| H6 · High — raw bytes, validation and fixture gaps | Original audit → H6; API → Nested typed validation; fingerprint docs/fixtures; Test strategy → OD-R3/OD-R4 contract verification. | **Partially resolved.** Mapping and fixture definitions are reviewed, but OR-04 approval, production canonicalizer and all 17 rejection implementation tests remain. |
| H7 · High — feasibility/activation limits | Original audit → H7; API → Admission and release profiles; `STUDIO_FEASIBILITY_READINESS.md`; 6.23 assessment → H7. | **Blocked by feasibility evidence.** Admission rules are documented, but supported tuples, production limits, per-studio feasibility and activation remain unproven (Paper → Book → Brick). |
| M1 · Medium — wire shapes/aliases | Original audit → M1; API → Wire types and envelopes, Saved and evaluated response semantics, Historical readability and execution; DEC-07. | **Partially resolved.** Save variants are clearer; metadata-only archive status/variant remains unspecified. |
| M2 · Medium — problem/success precedence | Original audit → M2; API → Studio error precedence and problem types, Mixed dependency precedence; Test strategy → shared API/persistence checks. | **Resolved at documentation level, subject to fixes.** Ordered gates are explicit; DEC-13/14 contradict or omit exact outcomes; implementation precedence tests remain. |
| M3 · Medium — column/constraint overlap | Original audit → M3; Data model → Wire-to-storage mapping, Numeric storage invariants; 6.23 assessment → M3. | **Resolved at documentation level; implementation unverified.** Relational constraints and snapshots are mapped; persistence round-trip/constraint tests remain. |
| M4 · Medium — numeric lexical closure | Original audit → M4; API → Numeric domains; fingerprint exact encoding and fixtures. | **Resolved at documentation level; owner/test gates remain.** Rejection and encoding implementation tests and OR-04 fixture approval are outstanding. |
| M5 · Medium — pagination/cache semantics | Original audit → M5; API → Pagination and Conventions; owner review OR-05. | **Blocked by owner decision.** Cursor collation/lifetime/custody and moving-list semantics remain OR-05/OR-07 decisions/evidence; this milestone does not alter them. |
| L1 · Low — trace identity | Original audit → L1; API → Studio error precedence and problem types. | **Resolved at documentation level; implementation unverified.** Per-attempt trace IDs and mutation IDs are distinct; verify in service tests. |
| L2 · Low — exact expiry intervals | Original audit → L2; Data model → Database clock trust and commit fence / receipt reservation; WMR-06/07. | **Resolved at documentation level; implementation unverified.** UTC elapsed boundaries and non-regressing E are specified; verify concurrency and precision against PostgreSQL. |
| L3 · Low — planning/schema authority | Original audit → L3; Implementation plan → Current implementation baseline; runtime prerequisite adoption record. | **Unresolved editorial discrepancy.** `IMPLEMENTATION_PLAN.md` still says “Existing runtime pins remain in place until the approved OD-R2 conditions are met” although the adoption record documents Boot 4.2.0 and pinned local images. It is not a production authorization, but remains stale and was outside this audit’s permitted correction scope. |

## F. Cross-document consistency and owner decision boundaries

The API, data model, security, UX, screens, tests and release criteria agree on the principal rules: durable non-regressing E and fail-closed uncertainty; typed current-head reopen; no archive semantic overclaim; `NOT_EVALUATED` only for skipped work; server-communicated noncommit evidence; exact in-app warning; and browser-controlled native prompt wording. The defects in DEC-07/13/14, exact save reconciliation, and post-unload identity prevent a fully deterministic API/client story.

| Owner decision | Verified state | Audit observation |
|---|---|---|
| OR-01 | Pending | Recovery UX and separate action policy remain owner-controlled; current report’s copy does not approve them. |
| OR-02 | Pending | Copy admission, pin/transitions and draft provenance remain unresolved. |
| OR-03 | Pending | Clock trust/bounds, horizon, receipt TTL, retry mode/window and evidence remain unresolved. |
| OR-04 | Pending | Canonical profile/fixture approval remains pending. |
| OR-05 | Pending | Cursor policy remains pending. |
| OR-06 | Conditional | Applies if legacy preflight finds unrecoverable data. |
| OR-07 | Pending evidence | Studio tuples, limits and workload evidence remain open. |
| OR-08 | Pending | Detailed contract approval not granted or started. |
| OR-09 | Not authorized | Separate implementation/readiness authorization remains absent. |

These values match `OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `OWNER_DECISIONS_REQUIRED.md`, and `OPEN_QUESTIONS.md`; proposals and corrections have not been treated as approvals.

## G. Fixtures, evidence and readiness

The fixture files’ current SHA-256 values match those recorded in the previous independent audit:

- `CONFIGURATION_FINGERPRINT_VECTORS.json`: `52be1dabaf3d168384017341c74ab2e137ac34f8286e70788623b98e0e4b7565` (29 envelope vectors).
- `CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json`: `27bcb85fa5ee4678e92951df44b3e74be150decea47da502cce18eaeb1997775` (26 raw cases: 9 additional positive cases and 17 rejection cases).

The combined positive set remains 38; the 17 rejection mappings remain unchanged and unexecuted. This audit did not independently recompute all positive digests or execute implementation rejection tests; matching hashes establish fixture file integrity only. The 31 WMR/DEC/REC cases are documentation requirements, not passed tests. No canonicalizer, database, replication, watermark, decoder, replay, export, browser, recovery or feasibility evidence was obtained.

Separate gates remain: detailed owner approval; verified database durability/promotion configuration; Paper → Book → Brick feasibility; production admission/workload limits; decoder and transaction-fencing implementation tests; export/browser recovery implementation tests; user validation; visual-reference approval; implementation verification; and distinct Phase 7 authorization.

## Remaining corrections and recommended next milestone

Before detailed owner approval, narrowly:

1. Split DEC-13 into distinct responses: unsupported submitted target schema (`400 UNSUPPORTED_CONFIGURATION` per API G7), admissible tuple with unavailable destination decoder (`503 CURRENT_DECODER_UNAVAILABLE`), and archive-only/non-typed copy payload with an explicit existing validation/error response and no side effects.
2. Assign DEC-07 an exact archive-only response variant, HTTP status and code, distinguishable from unsupported schema, unexpectedly missing decoder and corruption.
3. Split DEC-14 into early decoder-unavailable and late readback/integrity failure cases with exact wire status/code and atomic rollback expectations.
4. Define save reconciliation for a lost acknowledgment after receipt/replay evidence is unavailable or expired. If no safe correlation path is approved, state the permanent **Outcome unknown** limitation and prohibit an inference of noncommit or a fresh-ID retry.
5. Define the post-unload recovery boundary: either specify an approved, security-reviewed durable mutation context or explicitly state that if identity is lost the UI can only preserve uncertainty and cannot promise reconciliation/retry. Do not infer durable browser persistence or add it without approval.
6. Make acceptance rows carry exact response/UI outcomes where currently delegated to the shared oracle; WMR-08 additionally needs a named evidence procedure before it can be executed against an approved DB configuration.

Next milestone: targeted documentation corrections limited to these issues, followed by another independent documentation re-audit. Keep all nine owner decision states unchanged. Do not begin OR-08, Phase 7 or Milestone 7.
