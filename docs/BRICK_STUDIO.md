# Brick Studio

Brick Studio is a local/disposable digital editor for the synthetic `T10-GENERIC-CANDIDATE-1` catalogue. It does not establish commercial compatibility, availability, physical fit, structural strength or safety. The preview and stages describe the digital grid only. No unrestricted description-based generation is supported.

## Catalogue and placement rules

| Identifier | Size in grid units (X × Y × Z) | Colors | Rotations | Connection class |
| --- | --- | --- | --- | --- |
| `unit` | 1 × 1 × 1 | red, blue | 0°, 90°, 180°, 270° | `stud` |
| `plate2` | 2 × 1 × 1 | red | 0°, 90° | `stud` |

These identifiers and rules belong to the synthetic catalogue. The immutable release and its SHA-256 digest are pinned on save. The grid uses signed integer coordinates. Each placement starts at the minimum corner of its axis-aligned bounds. A quarter turn swaps the X and Y extents around that corner. Moving or rotating a placement preserves its identity. Z increases by one grid unit per layer.

The digital connection rule requires matching catalogue connection classes and a shared face with positive area. Edge and corner contact alone do not connect placements. The same rule applies to side contact and vertical stacking. A collision requires positive intersection on all three axes. Touching faces do not collide. Connectivity checks the entire placement graph. These rules do not model physical connectors, forces or stability.

## Quantities and stages

The backend counts placements by identifier and color. An omitted inventory quantity is unknown. An entered zero means no units are available. For known quantities, missing is `max(0, required − available)`. Unknown availability leaves missing unknown. Inventory shortages do not make the geometry invalid.

Stages group placements by ascending Z, starting at stage 1. Within each stage, placement IDs determine order. Each numbered step identifies its part, color, coordinates and rotation. This ordering is a digital presentation sequence and does not prove physical assembly feasibility. Collision or disconnected geometry blocks complete instructions and exports.

## Save and export

The editor calculates through the authenticated Brick boundary. Save explicitly to create an owner-scoped immutable revision. Reopen by project and revision, edit, then save a new revision with the expected current version. Reopening resolves the exact retained catalogue release and checks its integrity. A stale save must not overwrite a newer revision.

Start with an empty design or load the House, Bridge or Tower demonstration. Search the catalogue by component ID. Add a placement, choose its component, color and supported rotation, then enter integer X, Y and Z coordinates. Change Z to stack placements. The isometric preview updates with the placement edits. Select **Calculate Brick design** to check the geometry and quantities. A blocked design can be saved for later correction, but it cannot export instructions or a parts list. Save a ready revision to enable downloads.

The shared export endpoint accepts the current saved revision ID and `PDF` or `CSV`. It checks ownership, revision identity, snapshot integrity and catalogue identity before generating the complete file. The CSV includes required, available and missing quantities, with blank fields for unknown quantities. The PDF includes numbered stages, grid schematics and a consolidated parts list. Both include saved revision identity. Downloading an unsaved edit must never export a different saved state.

## Scope and verification

OD-18, OD-23, OD-24, OD-25 and OD-26 govern the local/disposable scope. The calculation, persistence and export features require explicit disposable opt-in. Production activation and release remain separately gated. See [owner decisions](OWNER_DECISIONS.md), [test strategy](TEST_STRATEGY.md) and [project status](PROJECT_STATUS.md) for evidence and outstanding gates.
