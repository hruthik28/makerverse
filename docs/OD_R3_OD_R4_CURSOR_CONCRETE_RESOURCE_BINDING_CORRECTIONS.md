# OD-R3 / OD-R4 Concrete Cursor Resource-Binding Corrections

**Status:** Documentation-only correction. Not owner approval, implementation authorization, runtime evidence, or release readiness.

## Milestone 6.39 finding

The independent audit found that cursor v1 bound the authenticated owner and route template but did not explicitly bind the concrete resource named by a path parameter. A cursor issued for one project’s revision list could therefore be ambiguously reused against another project’s revision list belonging to the same owner. The earlier audit is preserved unchanged at [the Milestone 6.39 report](OD_R3_OD_R4_CURSOR_CONTRACT_VERIFICATION_FIXTURE_INDEPENDENT_REAUDIT.md).

## Normative correction

Cursor v1 now requires a typed `resource` claim serialized inside the integrity-protected canonical UTF-8 claims bytes. `route` is the stable operation identifier; it does not stand in for the concrete resource. The closed mapping is authoritative in [API Specification — Cursor claims, canonical bytes, and integrity](API_SPECIFICATION.md#cursor-claims-canonical-bytes-and-integrity):

| Cursor-backed route | Stable route ID | Protected concrete resource |
|---|---|---|
| `GET /projects` | `projects.list` | `{kind:"owner-project-collection"}` plus authenticated `ownerId` |
| `GET /studios/{studio}/templates` | `studio.templates.list` | `{kind:"studio",studioId:<wire ID>}` |
| `GET /studios/{paper|book}/profiles` | `studio.profiles.list` | `{kind:"studio-profiles",studioId:<wire ID>}` |
| `GET /studios/brick/catalogue` | `brick.catalogue.list` | `{kind:"brick-catalogue-release",releaseVersion:<selected immutable release>}` |
| `GET /projects/{projectId}/revisions` | `project.revisions.list` | `{kind:"project",projectId:<lowercase canonical UUID>}` |
| `GET /mutation-recovery` | `mutation-recovery.list` | `{kind:"owner-mutation-recovery"}` plus authenticated `ownerId` |

For project revisions, ordinary authentication and owner-scoped project authorization run before cursor scope comparison. An absent or foreign project returns the ordinary masked `404 PROJECT_NOT_FOUND`; it does not disclose cursor contents or project existence. If the authenticated owner can access the requested project but the protected `resource.projectId` differs, the response is exactly `400 VALIDATION_FAILED` at `/cursor` with the standard problem response and restart guidance, no page rows, and no state changes. Route/resource/filter/sort/page-size mismatch and malformed, tampered, missing, null, or wrong-type resource claims use the generic cursor response after ordinary authorization. Resource claims never grant access.

V1 requires `resource`; a token lacking it is invalid and has no legacy fallback. Cursor-backed production behavior remains inactive pending OR-05, so this does not assert a migration of live tokens. The resource object has closed per-route fields, canonical identifier types, and no extra members. Snapshot, expiry, ordering, owner predicates, and live-pagination behavior remain as defined in the API; this correction does not change them.

## Fixture and acceptance additions

All twelve existing CUR fixture IDs remain present. The test-only recovery-list baseline now includes `resource:{kind:"owner-mutation-recovery"}` and has a recomputed synthetic test tag. Two new fixtures are added:

- `CUR-V1-PROJECT`: exact canonical claims and synthetic tag for an OWNER_A cursor whose protected resource is P1.
- `CUR-V1-PROJECT-MISMATCH`: the same valid claims/tag presented to accessible same-owner project P_FLT07_B; reject at `/cursor` because the protected `resource.projectId` is P1.

The full canonical claims bytes, key label, tags, values, and outcomes are in [the deterministic cursor fixture section](RECOVERY_ACCEPTANCE_FIXTURES.md#deterministic-cursor-verification-fixtures-test-only). The recovery baseline uses route ID `mutation-recovery.list` and has synthetic test tag `76d4f196434e2b3c4d6de580a6e2d655a8b964d41f9de0e3402ec7880517bf3c`; the project positive control uses route ID `project.revisions.list` and tag `fe2934e9e1c6007b5c5fef50295fefbd0d98d581c6162f876dd0557575460a4f`. The synthetic HMAC material remains public, non-production test data; it selects no production algorithm, framing, key lifecycle, or token lifetime.

New acceptance case `FLT-10` captures a real opaque cursor returned for P1, verifies the same-resource continuation succeeds, and then verifies same-owner reuse against P_FLT07_B returns exactly `400 VALIDATION_FAILED` at `/cursor` with no page data. It maps to both new fixtures and the normative resource-binding clause. The previous 94 case IDs and 41 original scenario mapping rows are retained; the matrix now has 95 unique IDs. The catalogue retains all 12 prior CUR IDs and now has 14. FLT-07/08/09 remain unchanged in identity and retain their prior scenarios.

## Cross-document changes

- [API_SPECIFICATION.md](API_SPECIFICATION.md): required typed claim, route/resource map, canonical resource types, rejection semantics, authorization/error precedence, no legacy fallback.
- [DATA_MODEL.md](DATA_MODEL.md): no cursor persistence; protected concrete resource semantics and project mismatch behavior.
- [SECURITY_DESIGN.md](SECURITY_DESIGN.md): authorization before scope comparison, same-owner 400 versus masked foreign 404, no disclosure.
- [RECOVERY_ACCEPTANCE_FIXTURES.md](RECOVERY_ACCEPTANCE_FIXTURES.md): updated synthetic baseline, CUR-V1-PROJECT and CUR-V1-PROJECT-MISMATCH, FLT-10 setup and fixture index.
- [OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md): FLT-10 matrix row; prior 94 rows retained.
- [TEST_STRATEGY.md](TEST_STRATEGY.md): concrete-resource verification and test-only boundary.
- [UX_FLOWS.md](UX_FLOWS.md) and [SCREEN_SPECIFICATIONS.md](SCREEN_SPECIFICATIONS.md): generic restart behavior without exposing claims.
- [RELEASE_CRITERIA.md](RELEASE_CRITERIA.md): 95-case count and explicit runtime isolation evidence gate.
- [OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md), [OWNER_DECISIONS_REQUIRED.md](OWNER_DECISIONS_REQUIRED.md), [OPEN_QUESTIONS.md](OPEN_QUESTIONS.md), [IMPLEMENTATION_READINESS.md](IMPLEMENTATION_READINESS.md), and [PROJECT_STATUS.md](PROJECT_STATUS.md): milestone and owner/readiness boundaries.

## Owner decisions and readiness

OR-05 remains **Pending**. The normative resource-binding requirement and synthetic fixture profile do not select or approve production token framing, signing/MAC algorithm, key identifier, key storage/custody, rotation, retirement, cursor lifetime, or activation. The public synthetic test key is not secret and must never be used in production.

OR-02 remains **Pending**. `CPY-10` remains hypothetical test-only material and does not activate ArchiveOnly-source copy. No other owner decision state is changed. Phase 7 and OR-08 remain **NOT READY and unauthorized**. A fresh independent documentation re-audit is required after this correction.

## Verification performed

Documentation-level checks performed: preservation of all 94 prior acceptance IDs; uniqueness of FLT-10 and both new fixture IDs; retention of all 12 prior CUR fixture IDs; resolution of all fixture references; preservation of all 41 original scenario rows; explicit concrete-resource rules for all cursor-backed routes; consistency of same-owner mismatch response across API, data model, security, UX, test, release, and tracking documents; OR-05/OR-02 status review; and SHA-256 comparison of both protected fingerprint files with their current recorded baselines.

Protected fingerprint fixture files were not modified. Current SHA-256 values: `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` = `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565`; `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` = `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`.

No application, runtime, browser, cryptographic implementation, rejection, or feasibility tests were run. Calculating the fixture HMAC tag only verifies the literal documented test vector; it does not verify a production cursor implementation or cryptographic security. No application behavior, production isolation, owner approval, or readiness is claimed.

## Changed files

- `docs/API_SPECIFICATION.md`
- `docs/DATA_MODEL.md`
- `docs/SECURITY_DESIGN.md`
- `docs/RECOVERY_ACCEPTANCE_FIXTURES.md`
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`
- `docs/TEST_STRATEGY.md`
- `docs/UX_FLOWS.md`
- `docs/SCREEN_SPECIFICATIONS.md`
- `docs/RELEASE_CRITERIA.md`
- `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`
- `docs/OWNER_DECISIONS_REQUIRED.md`
- `docs/OPEN_QUESTIONS.md`
- `docs/IMPLEMENTATION_READINESS.md`
- `docs/PROJECT_STATUS.md`
- `docs/OD_R3_OD_R4_CURSOR_CONCRETE_RESOURCE_BINDING_CORRECTIONS.md`
