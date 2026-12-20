# MVR-VIS-02 visual design references

**Package:** MVR-VIS-02, version 1.0  
**Evidence class:** Design reference. Not implemented product.  
**Status:** Prepared for owner disposition. No disposition is recorded.  
**Owner decision:** OA-06 Option B, recorded 2026-12-10.  
**Frozen predecessor:** MVR-VIS-01 v1.0 remains unchanged and approved only for its seven listed captures.

This package covers the approved V1 screen inventory in `SCREEN_SPECIFICATIONS.md` and the workflows in `PRD.md` and `UX_FLOWS.md`. It proposes visual hierarchy and representative layouts. It does not add product behavior, routes, API fields, validation rules, geometry, limits, or implementation evidence.

Open `index.html` in a local browser to inspect the static screen atlas. Read `STATE_AND_TRACEABILITY.md` for state coverage, behavior references, responsive expectations, accessibility criteria, and unresolved inputs. Use `OWNER_DISPOSITION.md` to record one decision against the exact detached manifest hash.

Every visual panel is labeled **DESIGN REFERENCE — NOT IMPLEMENTED PRODUCT**. Diagrams and canvas contents are schematic. They do not depict generated or validated studio output. The atlas uses existing design-system tokens only. It does not claim WCAG conformance or owner approval.

## Files

| File | Purpose |
|---|---|
| `index.html` | Static visual atlas for A1–A6, P1–P2, and W1–W7. |
| `STATE_AND_TRACEABILITY.md` | Screen/state coverage, intended behavior, responsive and accessibility checks, and unresolved product inputs. |
| `OWNER_DISPOSITION.md` | Blank owner disposition and change-request records. |
| `MANIFEST.sha256` | Hash inventory for the four package source files above, including this README. |
| `MANIFEST.sha256.digest` | SHA-256 of the exact `MANIFEST.sha256` bytes. |

The detached manifest excludes itself and its digest file. Hashes establish file identity, not correctness, approval, accessibility, feasibility, or implementation.

## Review criteria

The owner reviews the exact version and manifest hash for approved-scope coverage, hierarchy, terminology, state communication, responsive behavior, accessibility-visible expectations, and unresolved product inputs. Record each finding by screen, state, viewport, and requirement. The owner chooses exactly one disposition: **APPROVE**, **REQUEST CHANGES**, or **DEFER**.

Approval would cover only the design references in MVR-VIS-02 v1.0. It would not extend MVR-VIS-01, validate implementation, approve contracts, establish participant validation, pass feasibility or security gates, approve release, or authorize Phase 7. Actual implemented-state review remains required before release.
