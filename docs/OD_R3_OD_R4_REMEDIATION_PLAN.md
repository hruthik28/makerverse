# OD-R3 and OD-R4 remediation plan

**Status:** Contract remediation draft for owner review. OD-R3 and OD-R4 remain approved with edits as architectural directions. No task or production gate is completed by this document. The [independent audit](OD_R3_OD_R4_CONTRACT_AUDIT.md) is the baseline record.

## Finding dispositions

The original dispositions below are retained as the remediation record. The [independent re-audit](OD_R3_OD_R4_INDEPENDENT_REAUDIT.md) challenged that baseline. Use the [targeted corrections](OD_R3_OD_R4_TARGETED_CORRECTIONS.md#finding-by-finding-corrections-and-acceptance) and authoritative sections for the next independent pass. No implementation verification or approvals were recorded.

**Documented** means the authoritative contract now specifies a design response. **Owner**, **Feasibility**, and **Implementation** identify outstanding gates. A yes in the first column does not claim passing application tests. H7 is partial because no production limits or studio availability can yet be approved from the evidence.

| Finding | Resolved by documented contract change | Requires owner decision | Requires feasibility evidence | Requires implementation verification | Authoritative change and acceptance focus |
|---|---|---|---|---|---|
| H1 Receipt expiry and uniqueness | Yes | Yes, TTL and guaranteed retry window | No | Yes | [Receipt reservation](DATA_MODEL.md#receipt-reservation-and-expiry). Race first writes, expiry, cleanup, retirement and lost responses. |
| H2 Copy recovery after source deletion | Yes | Yes, confirm recovery UX | No | Yes | [Copy reconciliation](API_SPECIFICATION.md#copy-reconciliation). Exercise the source/result state matrix and foreign owner masking. |
| H3 Version and resource transitions | Yes, shared transition rules | Yes, approve explicit transitions and preview comparison | Yes, enabled pairs/pins | Yes | [Version and resource transitions](API_SPECIFICATION.md#version-and-resource-transitions). Cross-check ordinary save, confirmed apply, preview and stale-draft copy. |
| H4 Historical read and concurrent cleanup | Yes | No additional decision | No | Yes | [Mutation and replay ordering](DATA_MODEL.md#mutation-and-replay-ordering). Force read/delete/prune and export/save interleavings. |
| H5 Legacy migration and recovery | Yes, gate and recovery procedure | Conditional if unrecoverable rows exist | No | Yes | [Migration and compatibility](DATA_MODEL.md#migration-and-compatibility). Test no-head, metadata-only, corrupt and incompatible-writer cases. |
| H6 Raw bytes, validation and fixture gaps | Yes, expanded contract fixtures | Yes, golden set approval | No for synthetic codec fixtures | Yes | [Fingerprint fixtures](CONFIGURATION_FINGERPRINT.md#golden-vectors-and-verification). Execute raw decode, resolution and SQL round trips after authorization. |
| H7 Studio and bounded activation | Partial, admission and activation rules specified | Yes, where production limits or product inputs require review | Yes, each studio and shared workload | Yes | [Admission and release profiles](API_SPECIFICATION.md#admission-and-release-profiles). Load evidence and active tuple/limit review still block release. |
| M1 Wire shapes and aliases | Yes | No additional decision | No | Yes | [Projects](API_SPECIFICATION.md#projects) and [wire types](API_SPECIFICATION.md#wire-types-and-envelopes). Assert rename/delete guard spelling, template DTOs, revision summary and archive profile field. |
| M2 Problem and success precedence | Yes | No additional decision | No | Yes | [Studio error precedence](API_SPECIFICATION.md#studio-error-precedence-and-problem-types). Table-drive status/type/extensions and post-commit failure acknowledgements. |
| M3 Column and constraint overlap | Yes | No additional decision | No | Yes | [Wire-to-storage mapping](DATA_MODEL.md#wire-to-storage-mapping). Round-trip optional selectors and try incomplete composite references and wrong subtype writes. |
| M4 Numeric lexical closure | Yes | No additional decision beyond H6 fixture approval | No for lexical behavior | Yes | [Exact encoding](CONFIGURATION_FINGERPRINT.md#exact-encoding). Reject unsafe/coerced tokens, verify scalar sort and ensure counters fail before write. |
| M5 Pagination and caching | Yes, policy drafted | Yes, review collation/search and deployed limits | Yes for limits | Yes | [Pagination](API_SPECIFICATION.md#pagination) and [conventions](API_SPECIFICATION.md#conventions). Test cursor misuse/expiry, changed lists and no-store. |
| L1 Trace identity | Yes | No | No | Yes | [Studio error precedence](API_SPECIFICATION.md#studio-error-precedence-and-problem-types). A replay retains its receipt and gets a new trace ID. |
| L2 Exact expiry intervals | Yes | No. The approved durations stay fixed | No | Yes | [Mutation and replay ordering](DATA_MODEL.md#mutation-and-replay-ordering). Check the exact UTC boundary across timezone and daylight-saving transitions. |
| L3 Planning and schema authority | Yes | No | No | No, documentation checks only | [Readiness](IMPLEMENTATION_READINESS.md#outstanding-prerequisites) and [test strategy](TEST_STRATEGY.md#od-r3-and-od-r4-contract-verification). Planning tracks evidence and dependencies. Contract documents define behavior. |

## High-severity acceptance detail

### H1 — Receipt expiry and reservation

- **Failure:** A first create races another first create. Or a logically expired receipt still occupies its unique index slot when an ambiguous request is delivered.
- **Invariant and behavior:** One committed outcome per live scope/key. Writers take the project lock when applicable, then the scoped transaction advisory lock, then any existing receipt row lock. Re-read in a new READ COMMITTED statement after a wait. Database UTC time at acquisition decides expiry. Under the row lock an expired row can be removed and the slot reused as a new request, with the same externally observable behavior if physical cleanup ran first. All receipt data commits atomically with the write.
- **API/database/recovery:** Exact live replay returns the original receipt before expected-version checks. Changed payload conflicts. Save receipts retain the encoding version and expiry. Create/copy preserve the approved minimum metadata and 30-day retirement window. The targeted [copy reconciliation](API_SPECIFICATION.md#copy-reconciliation) replaces the earlier fresh-ID guidance. An ambiguous intent keeps its original ID, and a separate intentional copy is distinct from retry.
- **Acceptance and dependencies:** Test same/different body, racing first creates and cross-source copy with same key, rollback, lost response, exact boundary, pre/post-cleanup, create/copy retirement and old decoder availability. Owner approval remains for save TTL and the conservative minimum guaranteed retry window. See [receipt reservation](DATA_MODEL.md#receipt-reservation-and-expiry).

### H2 — Copy recovery after source deletion

- **Failure:** Copy commits. The response is lost and the source is deleted before retry, leaving the result active or later retired.
- **Invariant and behavior:** Copy POST gives missing/foreign source masking priority. Receipt GET remains owner-scoped by operation kind and ID, independent of the source project. Use its active/retired/not-found outcome. POST cannot create a copy from a missing source.
- **API/database/recovery:** Return ordinary source 404 before POST receipt inspection. For ambiguous results consult operation GET, including after source 404. Recover the authorized result ID, report retirement, or reconcile absence. Retain no source ID in the receipt.
- **Acceptance and dependencies:** Test every row of the recovery matrix, foreign source/receipt/target ID guesses, destination retirement and expiration, lost response, and simultaneous source/result deletion. Confirm client recovery wording with the owner. See [copy reconciliation](API_SPECIFICATION.md#copy-reconciliation).

### H3 — Version and resource transitions

- **Failure:** A stale local draft is based on an older template/catalogue. The new head uses other pins or a different derivation. Copying with inferred head pins changes the original draft, and a preview with null provenance may produce an unrelated save fingerprint.
- **Invariant and behavior:** Check `expectedVersion` against the base and submitted pins against the target transition table. Ordinary saves keep schema/derivation and Brick catalogue. Confirmed template apply is explicit and can change only a supported target derivation/catalogue under the same schema. Compatible profile edits are explicit. Copies carry their own exact template Ref or null. Preview preserves supplied provenance and can compare hashes only when all context matches.
- **API/database/recovery:** Bootstrap from an approved active create context or versioned template response. Do not select a missing or newer pin implicitly. Reject out-of-contract transitions with the specified problems. Keep editable inputs and pins available for explicit recovery.
- **Acceptance and dependencies:** Test no active pair, owned stale base, declared target changes, selected template overrides, mismatched pins, ambiguous and retired derivation, matching preview/save and copy after another edit. Owner reviews transition behavior. Studio feasibility supplies actual enabled tuples and frozen resource definitions. See [version transitions](API_SPECIFICATION.md#version-and-resource-transitions).

### H4 — Historical snapshots and concurrent mutation

- **Failure:** A multi-query read loads the revision header, then a save, prune or delete changes the head or removes children before the next query.
- **Invariant and behavior:** Establish one read-only REPEATABLE READ snapshot with the first owned selection and its database UTC eligibility instant. Materialize the aggregate before release. A read or export accepted in that snapshot may finish from those original bytes. Subsequent requests observe new state. No write may remove the current revision under the parent lock.
- **API/database/recovery:** Eligible historical input retains exact pins and bytes. Schema-unavailable fallback includes the archived profile ID and is read-only. Export tests current-head eligibility at acceptance. Later reads of deleted/pruned revisions use uniform 404.
- **Acceptance and dependencies:** Use real PostgreSQL barriers for read/prune, read/delete, export/save, save/cleanup, source/result delete, and exact age eligibility. Assert both no mixed aggregates and no unauthorized archival access. No new policy decision is required. See [transaction ordering](DATA_MODEL.md#mutation-and-replay-ordering).

### H5 — Legacy migration preflight

- **Failure:** A V1 project has no row at its current pointer, or revisions contain only metadata/hash. A scan starting at revisions can miss the project and falsely permit activation. Old writers can invalidate an otherwise clean preflight.
- **Invariant and behavior:** Quiesce incompatible writers. Start from every project and verify its exact head and all retained aggregates, provenance, bytes and integrity. Require a verified restore point. Unrecoverable rows prevent feature activation.
- **API/database/recovery:** Keep V1 immutable. Restore verified inputs from approved sources only, recheck before permitting writes, and keep the feature disabled until an owner-approved recovery or restore plan succeeds. No synthetic backfill, version substitution or silent deletion.
- **Acceptance and dependencies:** Test empty V1, missing head, hash-only row, pin mismatch, corrupt bytes, incompatible old writer gate, recovery from a valid source and interrupted activation. Owner decides disposition only if nonempty unrecoverable data exists. See [migration and compatibility](DATA_MODEL.md#migration-and-compatibility).

### H6 — Raw-input and fingerprint coverage

- **Failure:** Correct hashes for assembled envelopes hide disagreement during lexical parsing, reference resolution, ordering and database reconstruction.
- **Invariant and behavior:** Strict token and encoding validation precede coercion. Resolve references server-side, project the wire snapshot, preserve lexical semantics such as absence versus null, and emit only the specified bytes. An invalid input yields no fingerprint.
- **API/database/recovery:** Retain the 29 reference-envelope fixtures and use the [raw corpus](CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json) before DTO decoding with synthetic server context where indicated. Assert SQL round-trip and archived-byte equality in future tests. Do not accept client-provided resolved references or silently normalize an invalid input.
- **Acceptance and dependencies:** Run raw Unicode/control/duplicate/numeric cases, profile/orientation/transform/Brick sorts, template/pin validation, schema version changes and archive round trips. Codec-only scalars do not reflect legal studio object keys. Recalculate positive digests independently now. Owner approves the corpus and specified assertions before canonicalizer implementation. See [fingerprint profile](CONFIGURATION_FINGERPRINT.md).

### H7 — Bounded admission and studio enablement

- **Failure:** Enabling a reserved schema without verified input/geometry tables or safety limits invites unbounded parsing/generation and advertises unsupported operations.
- **Invariant and behavior:** Approved immutable tuples and explicit safe budgets are required before activation. Bound input size while reading, strict decoding, structural work, reference lookup, generation and artifact completion. Fail closed with explicit errors. Never truncate.
- **API/database/recovery:** Do not register a tuple as enabled without the release profile and workload evidence. Reject early under the correct boundary code and preserve unsaved inputs. Persist only bounded representable snapshots.
- **Acceptance and dependencies:** Verify threshold−1, threshold and threshold+1, decompression/unsupported encoding, nested inputs, aggregate limits, memory/time and concurrency at representative workloads, and absence of advertised capability when disabled. **Open:** exact limits, schemas and physical activation evidence. See [admission profiles](API_SPECIFICATION.md#admission-and-release-profiles).

## Implementation readiness and review order

1. **Finalize shared design now:** staged authorization and error precedence, lock ordering, expiry boundaries, snapshot/archive policy, V1 aggregate preflight, canonical lexical rules and verification plan. Review the observable copy and pin proposals together with the owner.
2. **Paper feasibility first:** all four family parameter tuples including triangular prism and square pyramid, units/bounds, stock and sheet pins, panel transform support, geometry, tabs and physical print behavior.
3. **Book feasibility second:** exact trim/stock/sheet, both binding schemas, pagination/imposition, mark and signature assumptions, resource limits and physical evidence.
4. **Brick feasibility third:** approved catalogue, grid, part/color/rotation/connection rules, editable limits, collection scaling, inventory, stages and export evidence.
5. **Separate owner decisions:** confirm copy recovery and pin change behavior, approve the expanded golden set and tests, decide save receipt TTL and cursor/search policy, approve validated workload limits, and choose legacy recovery only if preflight needs it. Production gates remain separate.

T02–T05 remain in progress. OD-R3 and OD-R4 now have remediated shared designs available for review. Definitive approval still depends on the decisions and evidence above. Preserve Paper → Book → Brick, 28 calendar days and the original 65–85-hour planning baseline. Feasibility, cross-studio user validation, visual-reference approval, re-estimation and separate production implementation authorization remain in force.

## Remediation verification

- Checked all 15 finding dispositions and local contract links and anchors.
- Node.js and .NET independently agreed on exact UTF-8 bytes and SHA-256 for the 29 original envelope expectations and 9 new positive raw-input expectations. The raw corpus also specifies 17 rejection cases. Rejection and round-trip behavior await implementation tests.
- The Git index and remote list were empty. This milestone changed documentation and fixture data only.
