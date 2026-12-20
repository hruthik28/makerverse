# OD-R3 / OD-R4 Cursor Contract and Verification Fixture Independent Re-audit

**Verdict: NOT READY FOR OWNER REVIEW**

## Independence, scope, and limits

The reviewer was not an author or participant in Milestones 6.26, 6.28, 6.30, 6.32, 6.34, 6.36, or 6.38. This review is independently assigned. Git history cannot authenticate authorship: the repository is on `master` with no commit/HEAD, an empty index, and no configured remote. The working tree showed project files as untracked. The requested prior report filename was located as `docs/OD_R3_OD_R4_RECOVERY_CURSOR_FIXTURE_COPY_RECOVERY_INDEPENDENT_REAUDIT.md`.

Reviewed the Milestone 6.38 correction, prior 6.33/6.34/6.37 reports, API specification, data model, security design, recovery fixtures, targeted acceptance matrix and 41-row traceability, test/release criteria, UX/screens, owner review/decision records, open questions, readiness, project status, and the two protected fingerprint files. No implementation, application, API, database, browser/Playwright, crypto implementation, feasibility, or acceptance tests were run. This audit created only this report; it changed no source documents, source code, fixtures, or Git state.

## Findings

### Cursor contract and all 12 CUR fixtures — PASS at documentation level, with a scoping gap

`API_SPECIFICATION.md`, **Cursor claims, canonical bytes, and integrity** (around line 480) defines the claims, effective-query normalization/binding, route and owner context, stable sort and last tuple, version dispatch, canonical encoding, duplicate/unknown/noncanonical input rejection, trusted-time expiry, generic failure, and no fallback decoder. It states that authorization and owner predicates remain independent of claims. Concrete path-resource binding (such as `projectId`) is not defined; see the finding below. `DATA_MODEL.md`, **Mutation recovery cursor reference**, and `SECURITY_DESIGN.md` cursor key handling preserve the non-persistence and production/test separation boundaries.

In `RECOVERY_ACCEPTANCE_FIXTURES.md`, **Deterministic cursor verification fixtures (test-only)**, each of the twelve IDs has a distinct, coherent assertion:

| Fixture | Audited expectation |
|---|---|
| CUR-V1-VALID | Exact baseline claims/tag; exact context accepted before expiry. |
| CUR-V1-TAMPER | Limit altered while retaining old tag; integrity fails before semantics. |
| CUR-V1-OWNER | Valid token under another authenticated owner; generic rejection/no disclosure. |
| CUR-V1-ROUTE | Valid token submitted on another route; generic rejection. |
| CUR-V1-FILTER | Valid token with different effective filter; generic rejection. |
| CUR-V1-SORT | Valid token with different sort; generic rejection. |
| CUR-V1-LIMIT | Valid token with different page limit; generic rejection. |
| CUR-V1-LAST | Last tuple altered while retaining old tag; integrity fails. |
| CUR-V2-UNKNOWN | Correctly tagged v2 input reaches version dispatch and is rejected without fallback. |
| CUR-V1-MALFORMED | Duplicate JSON member is rejected before claims use/canonicalization. |
| CUR-V1-EXPIRED | Trusted time equal to expiry is rejected; application clock is not substituted. |
| CUR-V1-WRONG-KEY | Alternate synthetic key fails verification; no production key policy is implied. |

The baseline compact JSON, synthetic key, and stated HMAC-SHA-256 tags are internally consistent with the documented test profile and its changed-field descriptions. An independent Python calculation of HMAC-SHA-256 over the exact UTF-8 compact JSON and the literal `00..1f` key bytes reproduces the baseline tag `b17e92b7909d5d7b89efc6c96d0125ef6cd98e8a3432e4cc8ea8728a6d847c78`. Binding vectors retain a valid baseline tag and change request context; tamper/last retain the old tag against changed protected bytes. Malformed and unsupported-version paths are separately represented. This is a documentation-level expected-value calculation, not an application or cryptographic implementation test and not validation of production signing.

**[High] Resource binding is underspecified (unresolved):** `API_SPECIFICATION.md`, routes near lines 59–75, declares `GET /projects/{projectId}/revisions?cursor=&limit=`. The cursor claim clause in **Cursor claims, canonical bytes, and integrity** calls `route` a “stable `route` identifier” and requires query/filter identity, sort, and last tuple; it does not define whether `route` is the route template or a concrete resource-qualified identity, nor require path parameters such as `projectId` in `query` or another claim. The general assertion that a cursor cannot cross “query identity” does not define path identity. On the text as written, two projects owned by the same owner use the same route template and can have identical query/sort/limit, so the contract does not rule out reusing the first project's cursor on the second project's revision list. Independent owner checks do not prevent this same-owner cross-resource case. The same ambiguity may affect other path-scoped paged routes. The API must explicitly specify a stable route identity that includes canonical path parameters, or bind each path-scoped resource identifier in the typed claims/query, then add a same-owner cross-project rejection fixture. CUR-V1-ROUTE changes to another route only; it does not test same-route/different-project binding. This gap makes the cursor package not ready for owner review despite the twelve vectors being reproducible.

### FLT-07 / FLT-08 / FLT-09 — PARTIAL pending resource-scope and runtime evidence

The acceptance matrix in `OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`, **Acceptance case matrix**, maps FLT-07 to CUR-V1-VALID and its equal-time two-row traversal; FLT-08 to CUR-V1-OWNER and a live cross-owner cursor rejection; FLT-09 to the ten relevant negative vectors and its three-row transition scenario. `RECOVERY_ACCEPTANCE_FIXTURES.md`, **FLT-09 live cursor fixture**, binds page two to the exact token returned on page one. **FLT-09 exact dataset** and **complete item projections** specify A/B/C rows, transition, list results, and item GET projection. This appropriately separates deterministic unit-level verification data from live API behavior: live acceptance captures/reuses the actual returned opaque value and does not compare it with fabricated production token bytes. However, none of the three acceptance cases has runtime/browser evidence, and current vectors omit the same-owner cross-resource case identified above. Therefore all three are PARTIAL for readiness purposes.

### OR-05, OR-02, CPY-10, Phase 7 — boundaries preserved

The Milestone 6.38 correction and current owner records leave OR-05 Pending for production token framing, integrity algorithm, key identity/custody/rotation, cursor lifetime, policy, and activation. The synthetic public test key cannot be promoted into production. OR-02 remains Pending; `CPY-10` is explicitly `HYPOTHETICAL_TEST_ONLY`, not an owner decision. The API archive-only copy gate and acceptance case CPY-04 continue to reject unavailable ArchiveOnly-source copy while OR-02 is pending; no new capability is activated. `PROJECT_STATUS.md`, `IMPLEMENTATION_READINESS.md`, `RELEASE_CRITERIA.md`, and the owner decision records retain Phase 7 NOT READY/unauthorized and do not mark implementation tests complete.

### Acceptance count and original traceability — structurally consistent

The current matrix retains 94 case IDs, including CPY-11/CPY-12 additions, and the current 41-row mapping remains the primary/supporting mapping recorded after Milestone 6.34. Milestone 6.38 adds no case IDs or original mappings; the 12 CUR fixture IDs are fixture identifiers, not acceptance IDs. I checked the 94 IDs and 41 mapping rows structurally only. I did not semantically re-audit all 94 cases or grade them PASS/PARTIAL/FAIL; no completeness claim about all original assertions follows from these structural checks.

### Protected hashes and historical discrepancy

Recomputed SHA-256 values match the latest baselines in Milestone 6.37 and the Milestone 6.34 correction, and match the current values recorded in the later recovery cursor/copy audit:

| Protected fixture | Current SHA-256 | Latest baseline | Result |
|---|---|---|---|
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` | same | Match |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` | same | Match |

Recomputation method: PowerShell `Get-FileHash -Algorithm SHA256` on each current file. The earlier Milestone 6.33 audit, `OD_R3_OD_R4_RECOVERY_FIXTURE_TRACEABILITY_INDEPENDENT_REAUDIT.md`, records the envelope hash as `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70723B98E0E4B7565`, whereas the later baseline/current digest is `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565`. The current bytes match the later digest, establishing current file integrity against that baseline; they do not establish historical provenance or explain the earlier recorded value. **[Low] Historical hash record discrepancy:** this is evidence of an inconsistent historical record, not by itself evidence of a file change or tampering. Preserve that earlier record unchanged. Raw-input hash has no discrepancy in the cited records. Hash agreement establishes byte identity only.

## Verdict and remaining gates

Milestone 6.38 resolves the deterministic test-vector gap, but the cursor contract does not say whether path-scoped resources are bound. Same-owner, same-route-template reuse across two project revision lists is not explicitly prevented. The affected cursor cases also lack implementation/browser evidence. Accordingly the required overall verdict is **NOT READY FOR OWNER REVIEW**. Focused case counts for this audit: **PASS: 12/12 CUR fixture definitions** (documentation-level input/outcome consistency); **PARTIAL: 3/3 affected acceptance cases (FLT-07/08/09)** (resource-binding gap and no runtime evidence); **FAIL: 0**. The other 91 acceptance IDs were not individually adjudicated; the 94-ID and 41-mapping checks were structural only. This result is not production cryptographic assurance or owner approval.

OR-05 and OR-02 remain Pending, OR-06 Conditional, OR-07 Pending evidence, OR-08 Pending, OR-09 Not authorized, consistent with current owner records. Keep CPY-10 hypothetical and preserve all existing owner states. Phase 7 remains **NOT READY and unauthorized** pending the cursor resource-binding clarification, owner decisions, production security evidence, implementation/API/persistence tests, required live browser verification after authorization, and separate readiness/start authorization. No status or approval is changed by this audit.
