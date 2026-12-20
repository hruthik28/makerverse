# Focused independent re-audit of OD-R3 / OD-R4 clock, read and recovery corrections

## Executive verdict

**NOT READY**

The non-regressing eligibility formula closes the healthy backward-clock example once a valid durable watermark exists. The durable-fence intent, current-head decoder requirement, and owner-scoped **Outcome unknown** flow are materially improved. The package still needs a safe first-use initialization rule and explicit evidence for uncertain watermark publication. The API also promises construction findings on saved drafts in clauses that conflict with the committed `NOT_EVALUATED` response, and recovery cases that assert noncommit need a precise evidence setup.

A separate reviewer who did not author Milestone 6.22 independently inspected the normative text and all 33 cases. The audit reconciles that review with separate fixture and repository checks. It created this report only. [Milestone 6.22 corrections](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#corrected-contract-and-traceability) · [Prior independent blockers](OD_R3_OD_R4_READ_REPLAY_RECOVERY_INDEPENDENT_REAUDIT.md#narrow-correction-list-and-recommended-next-milestone) · [6.20 corrections](OD_R3_OD_R4_READ_REPLAY_RECOVERY_CORRECTIONS.md#three-corrected-contracts) · [6.19 audit](OD_R3_OD_R4_FINAL_INDEPENDENT_REAUDIT.md). **Phase 7 / Milestone 7 remains NOT READY and unauthorized. OR-08 has not begun.**

## A. Clock boundary and commit fence

**Established behavior.** One durable E per authoritative PostgreSQL lineage uses `max(previous durable E, trusted primary sample)`. The clock sample is database time at microsecond precision. An external monitor only determines trust. Advance E before using a classification and independently of business commit. Serialize issuance across workers. Bound an expiry-dependent read to one owner-scoped snapshot and E. A later fresh classification cannot use an older E, although the earlier accepted snapshot may finish later. Guard-free replay rechecks clock trust and the owned operation key under locks. New work re-enters guard → owner → key → row and reclassifies. If a live exact receipt exists, it has precedence even at or after the immutable cutoff, subject to hard ingress and access. No live receipt means eligibility strictly below T, closure at T and above. Receipt expiry and cleanup use the same comparison authority. [Clock and issuance](DATA_MODEL.md#database-clock-trust-and-commit-fence) · [Receipt rules](DATA_MODEL.md#receipt-reservation-and-expiry) · [API boundary](API_SPECIFICATION.md#outcomes-and-exact-time-boundary).

**A1 — First use, loss and rollback evidence remain incomplete.** The contract rejects classification whenever E is missing, and recovery requires a retained E. It does not define a virgin-lineage bootstrap or authenticated marker to distinguish it from loss or restoration of stale control state. A new empty instance cannot issue its first cutoff under the literal rule. Treating empty project/receipt rows as proof of first use would be unsafe after deletion, restore or interrupted initialization. Define one authorized first-use transition on the verified primary, require durable lineage/control metadata independent of business rollback, and reject missing or stale restored E for a previously initialized lineage. The logical location is named, but the persistence/serialization boundary and initialization/recovery evidence are still needed. A physical table is unnecessary in this audit. [Clock and issuance](DATA_MODEL.md#database-clock-trust-and-commit-fence) · [Migration fence](DATA_MODEL.md#migration-and-compatibility).

**A2 — Specify and test uncertain issuance and stale snapshots.** The invariant prohibits exposing a cutoff result before E is durable. For a lost acknowledgment from the independent E write, document how a later worker confirms the committed value or stays fenced. If E advancement is rejected or rolls back, no caller may use or publish it. A business transaction rollback after separately durable issuance does not retract E. Require cases for stale but present restored E and arrange barriers for a reader bound below expiry while another worker crosses expiry. The original accepted snapshot may finish and the later fresh read may not reopen it. Do not hold issuance serialization across business row lock waits. The current tests cover raw rewind and application restart, but leave the control-write failure, cross-worker stale read and first-use setups implicit. [Clock and issuance](DATA_MODEL.md#database-clock-trust-and-commit-fence) · [Clock acceptance](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#clock-acceptance-cases).

**Fence and reconciliation.** The corrected contract serializes invalidation with durable commit or confirmed rollback, rather than a transient application check. Trust loss before locks or locked classification yields 503 without a business result. During pending mutation, invalidation that wins aborts. A durable commit that wins remains authoritative. If the outcome is unknown, keep the affected lineage fenced, never treat a timeout or missing receipt as rollback, and reconcile the original scope. Supported promotion must preserve both acknowledged data and E and fence the old writer. These are coherent safety requirements. They still need actual interruption and authority-handoff evidence. An owner read can prove a live committed result; ordinary absence cannot prove noncommit. Promotion wording names acknowledged commits. Require proof of all potentially effective durable commits, including the original result whose acknowledgment was lost. A candidate with E but without later business WAL is not sufficient. [Durable fence](DATA_MODEL.md#durable-clock-fence-ownership) · [Owner reconciliation](API_SPECIFICATION.md#copy-reconciliation).

## B. Historical decoders, saved reads and mixed dependencies

**Current and archival decoders.** Current heads require verified editable reopen on either read route; a lost compatible decoder produces 503 `CURRENT_DECODER_UNAVAILABLE` and fences affected writes/activation. Retained non-head history uses verified archive fallback for deliberate retirement or unsupported typed schema, or the distinct `HISTORICAL_DECODER_UNAVAILABLE` state for unexpected decoder loss. Required saved corruption is 500; derivation-only loss cannot undo accepted typed input. Release preflight must protect exact bytes and data. The corrected Registry and data model agree on preserving the archive reader while requiring the typed decoder for all current heads. [Registry](API_SPECIFICATION.md#registry-and-compatibility) · [R1–R7](API_SPECIFICATION.md#historical-readability-and-execution) · [Decoder coverage](DATA_MODEL.md#current-head-decoder-compatibility-and-recovery) · [Release product gates](RELEASE_CRITERIA.md#product-and-studio-behavior).

**Saved-input-only GET.** `includeDerived=false` on the two snapshot GETs produces typed input with unchanged fingerprint/provenance and `NOT_EVALUATED` plus `derived:null` after R1–R4. It skips R5/R6 and implies no construction validation, executable availability, preview or export eligibility. A bad current decoder first still gives 503, and history may still take the read-only archive branch. Typed history remains read-only. The data model already separates the authoritative Brick ID-to-code slice from geometry-only resources. For retirement, require archived data and required identity/provenance evidence that can be verified without invoking the retired typed decoder. [Types](API_SPECIFICATION.md#wire-types-and-envelopes) · [Read stages](API_SPECIFICATION.md#historical-readability-and-execution) · [Storage mapping](DATA_MODEL.md#wire-to-storage-mapping).

**Execution precedence.** After owner/membership, stale and format gates where applicable, reject required saved corruption/access or missing current decoder first. Preview and submitted validation reject unsupported schema, invalid input and submitted pin issues before required execution inspection. Within the independently inspected required set, confirmed corrupt/missing bytes precede transient access, unavailable execution, and disabled capability. An inaccessible parent is not proof of corruption. Typed GET preserves 200 inputs with the corresponding variant. Preview/validation and export reject with generic 500 or 503, or the defined availability 409. Export checks dependencies before G9 capacity, has no receipt or durable pin allocation, and releases temporary work on later failure. No precedence conflict was found for the single-fault and independently observable mixed faults when those preconditions hold. [Mixed precedence](API_SPECIFICATION.md#mixed-dependency-precedence) · [G7–G10](API_SPECIFICATION.md#studio-error-precedence-and-problem-types) · [Exports](API_SPECIFICATION.md#export-apis).

**B1 — Unevaluated saves still contradict promised findings.** API Conventions and wire/partial-sheet prose promise that a representable unbuildable save returns `BLOCKED` and specific findings. The closed wire union and acknowledged-write row also permit `NOT_EVALUATED` or a dependency failure with `derived:null`, so no validation findings are present. A unit-only custom-sheet save whose optional evaluation is skipped is a concrete counterexample. Make the finding guarantee conditional on evaluated output, preserving an explicit blocking export after evaluation, or require that the specified findings are available independently of optional derivation. Add that combined case to READ-12 and the partial-sheet tests. [Conventions](API_SPECIFICATION.md#conventions) · [Wire types](API_SPECIFICATION.md#wire-types-and-envelopes) · [Partial sheet](API_SPECIFICATION.md#partial-sheet-settings) · [Acknowledged write](API_SPECIFICATION.md#mixed-dependency-precedence).

**B2 — Make old-schema verification and activation explicit.** For an archived old schema, identify the evidence R3 can verify without its decoder, and the corruption it cannot detect. An archive/hash pair can still match after a relational field drifts. State whether archive-only success requires an independently retained schema verifier or promises archive integrity alone, with its limitations. Also cover a zero-current-head schema still admissible through an active or older create/copy tuple: retirement must prevent new undecodable heads, including mixed serving builds during rollout. Finally, distinguish an unavailable submitted pin (early G7) from an admitted context with a later unavailable executable (mixed-asset precedence). [Read stages](API_SPECIFICATION.md#historical-readability-and-execution) · [Mixed dependencies](API_SPECIFICATION.md#mixed-dependency-precedence) · [Create/copy tuples](API_SPECIFICATION.md#version-and-resource-transitions) · [Decoder compatibility](DATA_MODEL.md#current-head-decoder-compatibility-and-recovery).

## C. User-visible recovery

The core save/create/copy rules now agree. The UX uses **Outcome unknown** and “This save may have completed. Check its status before trying again.” **Check status** stays owner-scoped. **Retry** needs approved OR-03 mode and a provable window for the same ID, body and deadline. A later 404 or failed delivery does not prove noncommit. New edits remain separate and refresh/navigation does not cancel a commit. Confirmed save applies only to the acknowledged edit and must not overwrite a newer local draft. The screen variants and product persistence language distinguish confirmed failure and unknown. [UX states](UX_FLOWS.md#save-validation-and-concurrency-recovery) · [Workspace](SCREEN_SPECIFICATIONS.md#w2--unified-project-workspace) · [Create](SCREEN_SPECIFICATIONS.md#p2--create-project) · [Conflict copy](SCREEN_SPECIFICATIONS.md#w7--save-conflict-recovery) · [API recovery](API_SPECIFICATION.md#copy-reconciliation) · [Security](SECURITY_DESIGN.md#input-and-output-controls) · [Product persistence](SPEC.md#6-persistence-security-and-save-states).

**C1 — Tests must be explicit about positive noncommit proof.** CLK-09, UX-02 and UX-08 assume owner-visible, authoritative noncommit evidence for an original intent. The existing lookup explicitly offers no negative-proof route. Keep the honest condition. Separate a component/presentation test that supplies a proven intent-level noncommit result from an end-to-end case that forces rollback, loses the response, and therefore remains unknown after a 404. If an existing wire path can provide authoritative result under a proven single delivery, name that exact scope and case. Do not treat database inspection known to a test harness as client-visible evidence. [API recovery](API_SPECIFICATION.md#copy-reconciliation) · [UI cases](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#ui-and-recovery-acceptance-cases).

**C2 — Narrow the dashboard’s generic mutation contract.** P1 still lists “mutation pending/success/failure,” while the UX says create and other project mutations use the distinct outcome states. Point dashboard create/copy entry points at the receipt-aware states. Explicitly keep rename/delete on their existing non-receipt paths and define safe read-only follow-up where their result is uncertain. Do not imply a new receipt API or retry behavior for those mutations. [Dashboard](SCREEN_SPECIFICATIONS.md#p1--projects-dashboard) · [Project UX](UX_FLOWS.md#create-find-and-manage-a-project) · [Project routes](API_SPECIFICATION.md#projects) · [Receipt scope](API_SPECIFICATION.md#mutation-identity-and-admission).

**C3 — Native unload cannot promise exact copy.** UX-06 and the UX flow apply the custom warning to browser refresh/close as well as in-app navigation. Browser-controlled unload prompts use user-agent wording and may be suppressed. Require exact copy for app-controlled navigation and the visible in-page recovery state. Test a generic native prompt when available and a safe no-prompt/context-loss path separately. This is a standards-based review, with no browser run. [UX save flow](UX_FLOWS.md#save-validation-and-concurrency-recovery) · [UX-06](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#ui-and-recovery-acceptance-cases) · [HTML Standard unload rules](https://html.spec.whatwg.org/multipage/browsing-the-web.html#the-beforeunloadevent-interface) · [Chrome page lifecycle guidance](https://developer.chrome.com/docs/web-platform/page-lifecycle-api#the-beforeunload-event).

## D. Individual review of all 33 acceptance cases

Sources: [CLK-01–12](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#clock-acceptance-cases), [READ-01–12](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#read-and-dependency-acceptance-cases), and [UX-01–09](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#ui-and-recovery-acceptance-cases). “Specified” means a deterministic expected contract outcome with testable prerequisites. “Clarify” identifies a missing setup, boundary or expectation. All cases remain unexecuted and may use controlled fixture values without approving production values.

| Case | Review of setup, expected result and side effects |
|---|---|
| CLK-01 | **Specified.** Establish prior durable E at T before the second request, provide identical intent and no live receipt. A healthy T−1µs remains closed, without a new receipt. It proves cutoff behavior only. |
| CLK-02 | **Specified.** Use a controlled reviewed-bound fixture, physically retained expired records and repeated within-bound regression. No resurrection, TTL extension or business write. Exercise out-of-bound trust separately as 503. |
| CLK-03 | **Clarify.** Run distinct barriers for effective post-lock E at T−1µs, T and T+1µs, with live/absent/mismatched receipts across both probe and guarded re-entry. Raw sample or arrival time is insufficient. At most one destination. |
| CLK-04 | **Specified.** Invalidate trust before owner/key lock wait. Generic 503 without classification or new durable business effects. |
| CLK-05 | **Specified.** Invalidate after locks but before admission. No inferred live/expired state or new business write. Preserve any earlier independently durable E. |
| CLK-06 | **Specified.** Invalidate while provisional writes/pins exist and before finalization wins. Observe durable rollback for that delivery. Business changes disappear, and E does not. Other deliveries remain separately uncertain. |
| CLK-07 | **Clarify.** Test both serialized winners at durable commit/rollback, then loss of commit connection or authority *after* any application permission. Include older-primary fencing and lineage proof before handoff. No elapsed-time rollback inference. |
| CLK-08 | **Clarify.** Lost HTTP acknowledgment with a durable original result must recover the exact receipt when safely visible. Add promotion where the candidate has E but not the unacknowledged business commit. Keep it fenced until complete lineage is verified. |
| CLK-09 | **Clarify.** Verify database rollback and absence of another commit-capable delivery. That is test-harness proof, separate from client-visible owner evidence. Use the recovery behavior in UX-02/08 when evidence is or is not delivered. |
| CLK-10 | **Specified.** If the previous writer’s durable outcome or authority is unknown, keep fenced and preserve original identity. No handoff, fabricated rollback or replacement write. |
| CLK-11 | **Clarify.** Restoring a proven durable E above the sample is covered. Include stale-but-present E, missing E on an initialized lineage and a never-initialized verified lineage; this case currently supplies no bootstrap oracle. |
| CLK-12 | **Specified.** Test locked replay before vs at expiry and cleanup invalidation before final deletion. Make original cutoff and still-physical/removed row explicit. No TTL extension, recreation or cleanup without durable trust. |
| READ-01 | **Specified.** Confirm saved-input corruption at R3, distinct from an inaccessible execution asset. Generic 500 and no R4–R6 output or persistence. |
| READ-02 | **Specified.** Explicit `includeDerived=false` with valid typed current/history input. 200 `NOT_EVALUATED`; no optional guard, resource check, capacity or valid-output claim. Also assert default-true guard failure gives the typed temporary variant. |
| READ-03 | **Clarify.** Covers expected historical decoder missing vs retired. Add a retired schema whose typed mapping was removed, and specify schema-independent archive/provenance verification, including what corruption can be detected before fallback. |
| READ-04 | **Specified.** All required schema and pin gates pass. Required transient dependency failure wins over missing presentation-only data. Generic 503 without capacity, artifact or construction finding. |
| READ-05 | **Specified.** Valid owned head, format and decoder. G7 transient inaccessible versus confirmed required loss are distinct 503/500, both before full G9 capacity. No receipt, durable pin, spool or partial file. |
| READ-06 | **Specified.** Name the current head through both GET routes, with intact R3 evidence and missing decoder. 503 current decoder, no archive or derivation, affected write/activation fence stays until verified restore. |
| READ-07 | **Specified.** Well-formed unsupported submitted schema with earlier gates passed. G7 400 at `/studioSchemaVersion` ahead of unrelated faults. No dependent lookup or work. |
| READ-08 | **Specified.** Confirm corruption and transient failure on independent resources in either evaluation order. Typed requested GET returns resource-unavailable, export returns 500 before G9. When corruption is hidden behind inaccessible data, do not infer it. |
| READ-09 | **Specified.** Separate transient mandatory Brick identity (503), confirmed identity corruption (500), and intact identity with unavailable geometry (typed 200). No new catalogue identity or wrong typed success. |
| READ-10 | **Specified.** Gate retirement while a current head still requires the tuple. Also test zero current heads but an old tuple still admitted for create/copy during mixed-build rollout. Archive-only access after permitted retirement requires explicitly verifiable archival inputs. No rewrite or archive-only current success. |
| READ-11 | **Clarify.** Single-fault export preserves 409 before exhausted capacity. Add the simultaneous unavailable submitted pin vs known-but-non-executable context and independent corrupt/resource fault so preview and export fault layers are unambiguous. |
| READ-12 | **Clarify.** Acknowledged committed output must remain, with skipped or failed optional responses. Explicitly combine with a known construction-blocked unit-only sheet to settle the conflicting promised findings. No new receipt/revision. |
| UX-01 | **Specified.** Lose actual 200/201 acknowledgment after commit. Show exact unknown copy. Check status owner-only, Retry conditional on the same intent and approved window. |
| UX-02 | **Clarify.** After lost acknowledgment, rollback known only to the harness leaves browser unknown. Use a separate presentation setup that injects authoritative original-intent noncommit and excludes other deliveries, then assert exact failed copy and conditional Retry. |
| UX-03 | **Specified.** Pending, expired, foreign/masked or untrusted-clock lookup never settles an earlier save. Read-only checking and no automatic retry/new key. Do not preapprove a retry window. |
| UX-04 | **Specified.** Supply a hypothetical explicitly enabled mode and provable cutoff. Identical authenticated identity/body/deadline only. Late rejection does not establish prior noncommit. |
| UX-05 | **Specified.** At or after deadline, or no longer provable window, hide/disable Retry. Preserve unknown and safe owner Check status without a replacement ID. |
| UX-06 | **Clarify.** Exact copy on app navigation, browser-owned generic or no prompt on native unload, same-context resume and lost-context outcomes are separate branches. Browser refresh/close cannot be held to exact native prompt copy. |
| UX-07 | **Clarify.** Use a returned create/copy receipt, delayed original acknowledgment, or eligible exact save replay that proves the original intent. Two saves with equal configuration but different IDs can produce the same fingerprint. An owned history GET without correlation cannot by itself resolve that save. Keep latest edits separate. |
| UX-08 | **Clarify.** Name the authoritative evidence path if one exists, or make this a conditional presentation test with evidence injected. Existing owner lookup 404 cannot establish noncommit. After actual lost rollback response, end-to-end browser must remain unknown unless independent evidence reaches it. |
| UX-09 | **Specified.** Inconclusive read preserves unknown within original owner context. Account switch hides it and submits nothing on behalf of that owner. No failed label or new ID. |

## E. Prior blockers, earlier findings and decision boundaries

| Prior blocker | Focused disposition |
|---|---|
| Clock non-regression and durable finalization | **Partial.** Healthy T−1µs cannot reopen after durable E=T. Bootstrap, uncertain E publication, stale restored lineage and unacknowledged durable promotion evidence are incomplete. |
| Read/decoder and dependency behavior | **Partial.** Current editable reopen, explicit skip variant and single/mixed dependency precedence are improved. Unevaluated-save findings contradict the union. Clarify schema-independent archive acceptance, rollback-safe decoder activation for future heads, and submitted-pin versus runtime-execution faults. |
| Outcome unknown and retry | **Partial.** Save/create/copy normative wording now agrees. Dashboard/other-mutation scope, authoritative recovery test setup and exact native-browser warning expectations remain incomplete. |

All original IDs were traced through the previous findings; unresolved prior owner/evidence gates do not become new approvals. [Original audit](OD_R3_OD_R4_CONTRACT_AUDIT.md#findings) · [Previous reassessment](OD_R3_OD_R4_READ_REPLAY_RECOVERY_INDEPENDENT_REAUDIT.md#d-original-findings-and-acceptance-matrix).

| ID | Focused check for regressions or remaining dependency |
|---|---|
| H1 | Durable E closes ordinary regression; first-use and interrupted issuance/lineage outstanding under A. |
| H2 | Owner/source masking and retained receipt contract intact. Honest recovery is improved but end-to-end owner evidence remains conditional. |
| H3 | Independent exact destination tuple admission stays proposed under OR-02/07; original base proof is a separate owner option. [Transitions](API_SPECIFICATION.md#version-and-resource-transitions). |
| H4 | Current typed reopen and guarded dependency work are preserved; check non-head archive verification and read-boundary interleavings under A/B. |
| H5 | Migration fence and verified restart remain. OR-06 only if legacy data is unrecoverable. [Migration](DATA_MODEL.md#migration-and-compatibility). |
| H6 | Nested G7 and all 17 raw rejection mappings stay intact. OR-04 and implementation tests still required. [Nested types](API_SPECIFICATION.md#nested-typed-validation). |
| H7 | No enabled release tuple or production operational numbers inferred. OR-07/feasibility still gate activation. [Admission profiles](API_SPECIFICATION.md#admission-and-release-profiles). |
| M1 | Wire shape clearer, but B1–B2 still affect acknowledged/typed result interpretation. [Wire](API_SPECIFICATION.md#wire-types-and-envelopes). |
| M2 | G1–G10 ordering preserved; distinguish admitted dependency inspection from unavailable submitted pin/disabled executable and add timing/failure barriers. [Ordered gates](API_SPECIFICATION.md#studio-error-precedence-and-problem-types). |
| M3 | Partial-sheet selector/storage and exact identity mapping intact. This audit finds an evaluated-vs-unevaluated response issue, not a change in stored shape. [Storage mapping](DATA_MODEL.md#wire-to-storage-mapping). |
| M4 | Numeric lexemes, exact units and version width/exhaustion unaffected. [Numeric domains](API_SPECIFICATION.md#numeric-domains). |
| M5 | No change to owner-bound cursor ordering/signing. Exact TTL/custody and limits remain open. [Pagination](API_SPECIFICATION.md#pagination). |
| L1 | Per-attempt trace and stable mutation IDs remain distinct. [Request conventions](API_SPECIFICATION.md#request-and-error-conventions). |
| L2 | Exact database deletion event and elapsed expiry intact. Continuous closure enforcement belongs to A. [Operation receipt](DATA_MODEL.md#project_operation_receipt). |
| L3 | Earlier status wording about local runtime pins in the implementation baseline is still stale relative to recorded main workspace adoption. This unchanged editorial discrepancy does not grant production approval. [Current baseline](IMPLEMENTATION_PLAN.md#current-implementation-baseline) · [Adoption record](RUNTIME_PREREQUISITE_VERIFICATION.md#main-workspace-adoption). |

### Nine owner states

The [review package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md), [owner register](OWNER_DECISIONS_REQUIRED.md#task-blockers-and-approval-sequence) and [open questions](OPEN_QUESTIONS.md#remaining-decisions-after-contract-remediation) retain these states. Architectural approval applies to direction, with no detailed contract sign-off.

| ID | State | Exact choice or evidence still required |
|---|---|---|
| OR-01 | Pending | Approve owner-scoped recovery, unknown-state wording/actions and how to initiate a truly separate operation. |
| OR-02 | Pending | Choose independent copy admission or source-base proof, pin/transitions and any unsent draft retention. |
| OR-03 | Pending | Clock trust and tolerances, finite cutoff horizon, save TTL, retry mode/window and evidence. The formula is a contract requirement, not owner approval of bounds. |
| OR-04 | Pending | Approve named canonical profile and unchanged fixtures/oracles. Production encoding and rejection tests remain open. |
| OR-05 | Pending | Exact cursor query, TTL, custody and rotation policy. |
| OR-06 | Conditional | Owner disposition only if irrecoverable legacy data requires verified source, restore or continuation of the fence. |
| OR-07 | Pending evidence | Enabled studio tuples, old-pin selections and measured workload/admission/export budgets. |
| OR-08 | Pending | Named detailed contract approval only after corrections, focused independent review, required approvals and separate readiness gates. It has not begun. |
| OR-09 | Not authorized | Separate readiness and production implementation authorization. |

## F. Evidence and readiness boundaries

- **Fixture integrity:** Compared both files to their prior independent SHA-256 baselines. Envelope `52be1dabaf3d168384017341c74ab2e137ac34f8286e70788623b98e0e4b7565` and raw `27bcb85fa5ee4678e92951df44b3e74be150decea47da502cce18eaeb1997775` match. Node.js 26.13.1 and Python 3.13.5 independently encoded the expected 29 + 9 canonical strings and compared complete UTF-8 hex and SHA-256. All 38 match. This is expectation integrity, not verified production canonicalization. [Encoding](CONFIGURATION_FINGERPRINT.md#exact-encoding) · [Envelopes](CONFIGURATION_FINGERPRINT_VECTORS.json) · [Raw inputs](CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json).
- **Rejection mappings:** Compared all 17 raw IDs, status/code/pointers and scope against the unchanged oracle. Four are G1 and thirteen G7. The unavailable profile is the one 409. The rest are 400. These are definitions only. No production parser or rejection test ran. [Rejection oracle](OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md#rejection-fixture-oracle).
- **Acceptance cases and implementation:** Reviewed every one of the 33 cases individually. They are unexecuted. No application/database/clock/decoder/export/browser behavior was run and no production canonicalizer evidence was obtained. Required future proof includes database interleavings and durable recovery, archive and exact serialization, export admission and browser recovery. [Test strategy](TEST_STRATEGY.md#od-r3-and-od-r4-contract-verification).
- **Feasibility and separate gates:** No feasibility results file exists. Runsheets are templates. Paper geometry and physical print/build, both Book methods/imposition and builds, and Brick catalogue/grid/inventory/stages remain open in that order. Shared admission/workload limits, user and cross-studio validation, visual-reference approval, full-V1 re-estimation, detailed owner approval and production implementation/release evidence remain separate. Preserve the approved 28-day / 65–85-hour planning baseline. [Studio readiness](STUDIO_FEASIBILITY_READINESS.md) · [Runsheets](FEASIBILITY_EVIDENCE_RUNSHEETS.md) · [Readiness gates](IMPLEMENTATION_READINESS.md#explicit-approval-gates) · [Release blocks](RELEASE_CRITERIA.md#blocking-conditions).

## Document snapshot inspected

The repository has no HEAD commit. The file hashes below identify the audit inputs by exact bytes. The requested `docs/decisions.md` and `docs/CONTEXT.md` were absent. The owner, product and architecture decision records supplied their available context.

| Path | SHA-256 |
|---|---|
| `AGENTS.md` | `86d69cf31c716bd82ca5f9732e349cac75db8e67cc3524dd371283f0a53e90c2` |
| `docs/OD_R3_OD_R4_READ_REPLAY_RECOVERY_INDEPENDENT_REAUDIT.md` | `833ec11da984d30357739ea0fa14adc2d36f306a328f5b2286b6778737fd5b88` |
| `docs/OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md` | `2e9caa24139903f46027ee790b1bfcdf562978fac5c26205990e1ab67b235301` |
| `docs/OD_R3_OD_R4_READ_REPLAY_RECOVERY_CORRECTIONS.md` | `2c2fdd3ba763eafdcc915f5f340d0333cf9d2bdcf411674b049a4993fb27f9e4` |
| `docs/OD_R3_OD_R4_FINAL_INDEPENDENT_REAUDIT.md` | `b982bf2da08eb30c4da2e2147d7e5f815159c3dfd89f1a6e8cef0420a95cdc46` |
| `docs/DATA_MODEL.md` | `bee06fa0b774b1ca0783732178cf9964affcde10af0f3d68981c3809d846311d` |
| `docs/API_SPECIFICATION.md` | `16834f02361d4216648a773444378a5109141fb333507fd7fb9986c6c4df13b4` |
| `docs/SECURITY_DESIGN.md` | `db8e78d501c71c6baf53662bfef40246ce84cb234ceec5fd9a49e968610a76a9` |
| `docs/UX_FLOWS.md` | `daf5e7217c6a31b94d007c970687f1927d84486a71722f0f417103140be6d2ee` |
| `docs/SCREEN_SPECIFICATIONS.md` | `c884647fb265615201edfdf41b3c29363629790eff54f6d81c0e8a431de9c7ac` |
| `docs/TEST_STRATEGY.md` | `d7ebb4de53c4a98c7a62c460a18e4dd17c78829f357e0db7695184be807ad2cb` |
| `docs/RELEASE_CRITERIA.md` | `774f28f66461772290732987591d5774bc7e04e9ad923107a97503929e15d4ee` |
| `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md` | `8e2a2660e4a6c6e246117ca070dcab76e93d84ad78821a37a4c7d953227853c2` |
| `docs/OWNER_DECISIONS_REQUIRED.md` | `060c0e6475e9279d996196218b4f9e635c6c18d06219451b00381dac8aa2dcab` |
| `docs/OPEN_QUESTIONS.md` | `1df6376cdbf1f4848d6c82c3d63ff0e8f0147b05d56767f0575cc4efb26609e1` |
| `docs/OWNER_DECISIONS.md` | `044bea2588dd1e4c6110082c01e560c026d03ca2ae81868cf064edaaed93faf9` |
| `docs/PRD.md` | `1dc57cad015c35afb45fb3500ada1d200c5468c204ee76c023943a4ad3041f0a` |
| `docs/SPEC.md` | `bace28231b37420292a1c9816c8ae000f4078d0918a90024b638b38d0bfd7787` |
| `docs/ARCHITECTURE.md` | `e5b324fe1b1119de84f5061ab3ab10ba9943ff921657aed611d726c49b443c16` |
| `docs/PRODUCT_DECISIONS.md` | `d7ce9e0777be755715a1e372726992704da618a08d0d82749a8cbbba6620d4ea` |
| `docs/ARCHITECTURE_DECISIONS.md` | `b819879b76bcaf51b8a388c5a18f9a4827d6cae3294c6c994c3771546b181af9` |
| `docs/STUDIO_FEASIBILITY_READINESS.md` | `9d78621713e6edd2692d955926e53d34af6ae42cd315d8963ed03208a2e7a65a` |
| `docs/FEASIBILITY_EVIDENCE_RUNSHEETS.md` | `927afdadc1b6c7d6e0eceb3e3fe938c4fe1c580ae22024ef4b4f4cd0c3f4d35d` |
| `docs/OD_R3_OD_R4_CONTRACT_AUDIT.md` | `6a8cfbbc69570165945e54cb6ef903f7717ce7cf6c081bcea072d869e67ee9be` |
| `docs/OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md` | `4a6ce6035dc4437069b90c7e17ccc09dd3d824f4dae0484a6da009f427dd1ada` |
| `docs/IMPLEMENTATION_READINESS.md` | `bd48f159d8db64bbffb9575cfb5f8411baa5897c8b2ad37596d021c263c3ecbe` |
| `docs/IMPLEMENTATION_PLAN.md` | `e12773fb838e03635f52e7e4b522087c4c772c0635ca95e1e836f2c872705eea` |
| `docs/PROJECT_STATUS.md` | `a56e1a5f922b719328c913d44b72a171a8fa4be38dfa63465e66377e8241ca1a` |
| `docs/CONFIGURATION_FINGERPRINT.md` | `66703f8645fdd2c3b16f66128d8f8430803b744d043d4c648d6bb2fb7abed780` |
| `docs/RUNTIME_PREREQUISITE_VERIFICATION.md` | `cbe06c30e19527e01f7906a7dd2ee777aa4c3845abd1a5e7ff4458c277d76efa` |
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52be1dabaf3d168384017341c74ab2e137ac34f8286e70788623b98e0e4b7565` |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27bcb85fa5ee4678e92951df44b3e74be150decea47da502cce18eaeb1997775` |

## Narrow correction list and recommended next milestone

1. Specify the verified first-use and previously initialized lineage states, independent watermark issuance failure/uncertainty, and proof that promotion preserves E and every potentially effective durable commit. Add cases for bootstrap, failed/uncertain E write, stale-but-present E, cross-worker accepted vs fresh reads, and durable outcome with a lost acknowledgment.
2. Reconcile evaluated findings with acknowledged `NOT_EVALUATED` saves. Define R3 archive checks that work without the retired typed decoder, require decoder coverage for all still-admissible create/copy tuples, and pin the submitted-pin versus runtime fault boundary. Add the resulting mixed tests.
3. Align dashboard mutation scope and native/in-app leave guidance. Separate proven noncommit presentation tests from real owner lookup scenarios that cannot supply negative proof. Include correlation-negative save history and late old-owner response cases.

**Recommended next milestone:** a contract-and-acceptance-only correction of those findings, followed by a focused independent re-audit. No corrections were performed in this audit. OR-08 must wait for review, required owner approvals and separate readiness gates. **Phase 7 / Milestone 7 remains NOT READY and unauthorized.**
