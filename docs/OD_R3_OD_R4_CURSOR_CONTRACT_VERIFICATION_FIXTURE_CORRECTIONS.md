# OD-R3 / OD-R4 Cursor Contract and Verification Fixture Corrections

**Milestone:** 6.38  
**Status:** Documentation-only correction; no owner decision approved; Phase 7 remains NOT READY and unauthorized.

## Findings and disposition

| Milestone 6.37 finding | Disposition | Normative correction | Verification fixtures |
|---|---|---|---|
| FLT-07 — integrity contract was not reproducible | Addressed at documentation level: the protected claims, canonical bytes, parser rules, semantic binding and uniform failure behavior are explicit. Production integrity algorithm and key lifecycle remain OR-05 choices. | `API_SPECIFICATION.md`, **Pagination / Cursor claims, canonical bytes, and integrity**; `DATA_MODEL.md`, recovery cursor reference; `SECURITY_DESIGN.md`, cursor-key handling. | `RECOVERY_ACCEPTANCE_FIXTURES.md`, `CUR-V1-VALID`, tamper/binding/expiry/key-mismatch vectors. |
| FLT-08 — versioned serialization/compatibility was unspecified | Addressed at documentation level: v1 claim grammar and `MAKERVERSE-CURSOR-CANON-1` bytes are specified; unsupported versions fail uniformly and cannot fall back. Production token framing remains open. | `API_SPECIFICATION.md`, **Cursor claims, canonical bytes, and integrity**. | `CUR-V2-UNKNOWN`, `CUR-V1-MALFORMED`; FLT-08 retains live wrong-owner rejection. |
| FLT-09 — no reproducible verification fixtures | Addressed at documentation level: synthetic key, canonical baseline bytes, expected tags, negative inputs and outcomes are literal; live pagination still captures and reuses the actual response token. | `RECOVERY_ACCEPTANCE_FIXTURES.md`, **FLT-09 live cursor fixture** and **Deterministic cursor verification fixtures (test-only)**; matrix cases FLT-07–FLT-09. | 12 unique `CUR-*` fixtures; see the fixture catalogue and its per-case coverage index. |

The correction does not resolve OR-05 or activate cursor-backed production lists. It separates determinism of protected claims from choices about production signature/MAC, transport framing, deployment key lifecycle, cursor lifetime, and activation.

## Normative contract now explicit

The API requires claims for version, stable route identity, authenticated owner for private routes, normalized effective query, sort/direction, page limit, last keyset tuple, consistency mode, and server-issued UTC-microsecond `issuedAt`/`expiresAt`. Recovery `recent` claims bind the effective `R_recent`; public catalogue traversal binds the selected release. Live pagination has no multi-page snapshot boundary. Authentication, authorization and owner predicates are independently enforced and cannot be replaced by cursor claims.

`MAKERVERSE-CURSOR-CANON-1` specifies compact UTF-8 JSON without BOM or insignificant whitespace, fixed top-level order, recursively scalar-ordered object keys, schema-ordered arrays, exact escaping, no Unicode normalization, canonical UUID/timestamp/integer forms, and rejection of duplicate keys, invalid encodings, unknown fields/types, noncanonical forms and trailing bytes. Defaults are applied before effective query binding. A cursor cannot be moved across route, owner, filter, sort, limit or resource-release context. It can be reused only for the same effective query until its expiry.

Unknown version, malformed/noncanonical bytes, failed integrity verification, expired cursor (`E >= expiresAt`) and mismatched route/owner/query all return the same `400 VALIDATION_FAILED` at `/cursor` with restart guidance. Trusted database time is required when expiry is evaluated; loss of time trust returns generic `503 SERVICE_UNAVAILABLE`, never application-clock fallback. The server chooses the verification algorithm from trusted configuration, not an untrusted token field. A retired or unknown key fails with the same generic cursor error.

## Deterministic test-only vector profile

The catalogue names `MAKERVERSE-CURSOR-TEST-1`, a non-production oracle with public synthetic key bytes `000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f`. The baseline canonical claims are reproduced exactly in `RECOVERY_ACCEPTANCE_FIXTURES.md`; its HMAC-SHA-256 lowercase-hex tag is:

```text
b17e92b7909d5d7b89efc6c96d0125ef6cd98e8a3432e4cc8ea8728a6d847c78
```

The key is intentionally public test material, unsuitable for security, and prohibited from production use. The v2 correctly tagged test input has tag `603abadea89c30d30751a557bdf2a4a7294283740fb0d8a5b9b9f839620b60b4`, after which version dispatch rejects it. The content-tamper input changes only `limit` from 2 to 3 while retaining the baseline tag; its changed-content tag, for reproducibility only, is `1a9d26c22ed4e49f0def9f165ac0d90ee4ee1c57d3d29d55b124b8ef68cda5f7`, so verification must reject the retained baseline tag. These calculations use HMAC-SHA-256 over UTF-8 bytes of the exact compact claim JSON and the literal key bytes. They are expected values, not executed application tests.

The 12 fixture IDs are `CUR-V1-VALID`, `CUR-V1-TAMPER`, `CUR-V1-OWNER`, `CUR-V1-ROUTE`, `CUR-V1-FILTER`, `CUR-V1-SORT`, `CUR-V1-LIMIT`, `CUR-V1-LAST`, `CUR-V2-UNKNOWN`, `CUR-V1-MALFORMED`, `CUR-V1-EXPIRED`, and `CUR-V1-WRONG-KEY`. The catalogue gives each exact input delta/request context, canonical-byte relationship, integrity expectation, and outcome. FLT-07/08/09 are updated only to cite these fixture expectations; no acceptance case ID or original mapping is added or removed. Live API acceptance continues to capture/reuse a server-returned cursor, never this synthetic fixture token.

## Owner decisions and dependencies

- **OR-05 remains Pending.** It still owns production token framing, signing/MAC algorithm, key identifier and custody, rotation/retirement, cursor lifetime, recent-filter policy, recovery-list reuse, page limits and activation. The 15-minute candidate and finite `R_recent` remain unapproved.
- **OR-02 remains Pending.** CPY-10 remains hypothetical test-only data and is not an approval record.
- No other owner status is changed. OR-01–OR-04 remain Pending; OR-06 Conditional; OR-07 Pending evidence; OR-08 Pending; OR-09 Not authorized.
- Cursor implementation/activation remains blocked until OR-05 decisions, detailed contract review, security implementation evidence, and separate readiness gates are satisfied.

## Documents changed

- `docs/API_SPECIFICATION.md` — canonical protected claims, versioning, normalization, encoding, validation and failure behavior.
- `docs/DATA_MODEL.md` — cursor state reference aligned to API; no cursor persistence implied.
- `docs/SECURITY_DESIGN.md` — production/test key separation and live-token test rule.
- `docs/RECOVERY_ACCEPTANCE_FIXTURES.md` — deterministic synthetic vector catalogue, updated FLT cursor fixture references.
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md` — FLT-07–FLT-09 matrix rows cite deterministic fixture coverage.
- `docs/TEST_STRATEGY.md` — separates fixture oracle checks from live returned-token behavior.
- `docs/UX_FLOWS.md` and `docs/SCREEN_SPECIFICATIONS.md` — cursor rejection restart guidance; recovery UI remains gated.
- `docs/RELEASE_CRITERIA.md` — production cursor gate remains OR-05-controlled.
- `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `docs/OWNER_DECISIONS_REQUIRED.md`, `docs/OPEN_QUESTIONS.md`, `docs/IMPLEMENTATION_READINESS.md`, and `docs/PROJECT_STATUS.md` — OR-05 status and milestone references synchronized.
- This correction report.

Historical audit and correction reports are retained unchanged.

## Checks and limits

Documentation checks required for closeout: unique fixture IDs; all 94 acceptance IDs retained; all case fixture references resolve; all 41 original mappings remain in the matrix; FLT-07/08/09 map to cursor fixtures; OR-05 is Pending, OR-02 is Pending and CPY-10 remains hypothetical; protected fingerprint fixture hashes match the recorded Milestone 6.37 and Milestone 6.34-correction baselines; changed-document links/anchors resolve; no code, infrastructure, or Git state changes.

**Historical hash discrepancy:** the earlier Milestone 6.33 report records `CONFIGURATION_FINGERPRINT_VECTORS.json` as `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70723B98E0E4B7565`, while the later Milestone 6.37 audit and Milestone 6.34 correction record `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565`. Current SHA-256 is the latter and matches the latest baseline; `CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` matches `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`. Historical reports were not edited. The independent re-audit should record this prior-baseline discrepancy explicitly; this milestone did not alter either file.

No application, runtime, API, database, browser, rejection, cryptographic implementation, or feasibility tests were run. The fixture expectations do not prove production cryptographic correctness, key management, or runtime cursor behavior. An independent re-audit is required before owner review; Phase 7 remains NOT READY and unauthorized.
