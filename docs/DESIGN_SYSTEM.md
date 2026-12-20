# MAKERVERSE Design System

**Status:** Prototype foundation for owner review  
**Scope:** Shared visual language and UI primitives for a navigable prototype  
**Implementation status:** Prototype only. This is not the production design system, product UI, or evidence that any studio function works.

## Visual direction

MAKERVERSE should feel like a well-organized maker's bench: the constructed object occupies the broadest, quietest area; controls read like useful tools; the cut mat supplies the strongest surface texture. Shared chrome is steady across studios, while each studio's work surface changes to fit paper nets, book imposition, or brick placement.

### Design plan

**Palette:** Graphite `#263238`, Draft blue `#176B87`, Stock `#FAFAF6`, Cut mat `#E8EBE3`, Warning ochre `#8A5B00`, and Error garnet `#A52727`. Blue is reserved for primary action/selection; ochre and garnet communicate findings with text and icons as well as color.

**Typography:** Use system-provided Aptos/Segoe UI with a system sans-serif fallback for headings, body, and controls. Measurements and quantities use tabular numerals. Do not load a remote font in this prototype. Type scale: 12, 14, 16, 18, 24, 32, and 40px with a restrained 1.2–1.5 line-height range.

**Layout concept A — open workbench:** A narrow project/tool rail and top command strip frame an uninterrupted, centered work surface. A contextual inspector sits on the right and can collapse. Content is left aligned; the artifact is centered in the canvas.

```text
+---------------------- project / studio / save / export ----------------------+
| project rail | tools |                 working surface            | inspector|
|              |       |                                             | properties|
|              |       |                                             | findings  |
|              |       |                                             | materials |
+--------------+-------+---------------------------------------------+----------+
| selection / view / zoom / prototype status                                     |
+--------------------------------------------------------------------------------+
```

**Layout concept B — guided setup:** A focused parameter form shares the viewport with a live preview, then opens the same workbench. This can orient new makers, but a full-screen wizard would interrupt iteration and hide the artifact.

```text
+-------------------------- project / current step --------------------------+
| template and parameters                 | artifact preview                 |
| confirm values                          |                                   |
+----------------------------------------------------------------------------+
```

**Principles:** The artifact is the visual anchor; meaningful controls stay close to their consequence; save, validation, and export states remain separate; all studio-specific results in this prototype are labeled as sample or unavailable; visual findings always have a structured text equivalent.

### Critique and revision

The familiar blueprint-blue plus technical grid could become a generic CAD dashboard. To keep it specific to MAKERVERSE, the grid is limited to the studio work surface and uses subdued cut-mat marks; the rest of the interface stays paper-white and graphite. Repeated equal cards are replaced by a project list and a continuous editor surface. The warm ochre is functional warning color only. No gradient, all-caps eyebrow labels, decorative monospaced microcopy, or remote-font dependency is used. The distinctive element is the maker's work surface and its studio-specific artifact, not ornamental chrome.

## Tokens

### Color

| Token | Value | Use |
|---|---|---|
| `--color-ink` | `#263238` | Main text, chrome, headings |
| `--color-draft` | `#176B87` | Primary action, links, selected control |
| `--color-draft-hover` | `#10566F` | Hover/pressed primary action |
| `--color-stock` | `#FAFAF6` | Main application and panel surfaces |
| `--color-mat` | `#E8EBE3` | Canvas surround and project navigation |
| `--color-line` | `#CFD6D1` | Boundaries and dividers |
| `--color-muted` | `#536168` | Secondary text |
| `--color-warning` | `#8A5B00` | Warning text and marker |
| `--color-warning-bg` | `#FFF4D7` | Warning surface |
| `--color-error` | `#A52727` | Blocking error text and marker |
| `--color-error-bg` | `#FCE9E7` | Error surface |
| `--color-success` | `#146447` | Informational success state |
| `--color-success-bg` | `#E6F3EC` | Success surface |
| `--color-focus` | `#155EEF` | Focus indicator |

All status colors are paired with visible text, shape/icon, and accessible semantics. Avoid low-contrast status backgrounds for text.

### Type

| Token | Size / line height | Weight | Use |
|---|---|---:|---|
| `--type-display` | 40 / 48px | 600 | Dashboard/workspace title |
| `--type-title` | 32 / 40px | 600 | Section title |
| `--type-heading` | 24 / 32px | 600 | Panel or dialog title |
| `--type-subheading` | 18 / 26px | 600 | Group title |
| `--type-body` | 16 / 24px | 400 | Default reading/control copy |
| `--type-small` | 14 / 20px | 400 | Secondary and list content |
| `--type-caption` | 12 / 16px | 500 | Helper text and compact metadata |

Use `font-variant-numeric: tabular-nums` for dimensions, counts, and timestamps. Keep body text left aligned and line length comfortable. Headings use balanced wrapping.

### Spacing and shape

- **Spacing:** 4, 8, 12, 16, 20, 24, 32, 40, 48, 64px (`--space-1` through `--space-16`). Use 4px as the base rhythm; do not invent one-off spacing without need.
- **Control heights:** compact 32px, default 40px, touch 44px minimum. Multi-line fields grow with content.
- **Radii:** 4px for compact control geometry, 8px standard control/panel, 12px dialog and focused canvas details. Avoid rounding large work surfaces into pills.
- **Elevation:** one restrained `--shadow-dialog` only for overlays; use surface and border contrast instead of card shadows.
- **Borders:** 1px `--color-line`; use 2px where needed to show selected or focus state.

### Responsive breakpoints

| Range | Behavior |
|---|---|
| `>= 1200px` | Full workbench: compact project rail, broad canvas, persistent inspector |
| `768–1199px` | Tablet: collapse the project rail; keep workspace sections in a compact top navigation; expand the inspector beside the canvas from a labeled disclosure |
| `<= 767px` | Small screen: one main surface with explicit panel switching and stacked project rows; controls remain reachable and do not require drag |

These are prototype breakpoints, not a release-validated responsive contract. Tablet workflows remain full-featured; small-screen editor behavior is a prototype demonstration only. At tablet widths the inspector is closed initially to preserve canvas space and is revealed beside the canvas by the “Show workspace properties” control. On smaller screens it opens over the canvas.

## Component patterns

### Buttons

- **Primary:** Draft blue fill, white label; one primary action per region.
- **Secondary:** Stock fill, graphite label, line border.
- **Quiet:** No filled background; used for secondary navigation/tool actions.
- **Destructive:** Error text and clear confirmation for permanent deletion.
- **Disabled:** Distinct disabled appearance and explanatory text when an operation is unavailable in the prototype.
- All buttons use semantic `<button>`, visible hover/active/focus feedback, 40px default height, and 44px minimum for touch-target controls.

### Inputs and dropdowns

- Visible label above the control, concise help/error text below, and required state named in text.
- Use semantic native inputs/selects in the prototype; labels are clickable. Do not rely on placeholders for labels.
- Focus-visible border/ring; invalid state includes text and an icon/marker. Respect keyboard and native select behavior.

### Dialogs and confirmations

- Use semantic dialog behavior with title, short consequence copy, explicit primary/secondary actions, Escape handling, and focus return.
- Project deletion requires explicit confirmation and names the project. The prototype's sample rows are not persisted.

### Navigation and toolbars

- Links navigate; buttons perform actions. Current navigation uses text and a visual marker, not color alone.
- Top command strip contains project identity, studio, prototype status, and access to project list/create/export preview. Tool strip is studio-specific and labeled.
- Icon-only controls require accessible names; essential functionality is never hover-only.

### Side panels and lists

- Inspector sections have clear heading hierarchy and collapse at tablet and smaller sizes. The “Show/Hide workspace properties” disclosure exposes `aria-expanded` and `aria-controls`; the collapsed panel preserves access to its content.
- Use project rows for dashboard browsing. Use structured lists/tables for materials, validation findings, parts, and instructions.

### Cards, notifications, and empty states

- Use cards only for discrete choices or compact summaries; do not convert all page content into a uniform card grid.
- Notifications are concise, actionable, and announced with an appropriate live region. Error copy states what failed and the next available action.
- Empty states explain the missing content and offer an action such as creating a project or clearing a filter.

### Loading, saving, validation, and errors

- Loading and saving labels end with an ellipsis, e.g. “Loading…” and “Saving…”. Prototype interactions do not claim a backend save.
- Save state is independent of validation. The UI displays a persistent “Prototype — changes are local” label; save/export functions that are not implemented are unavailable.
- Validation errors block export only in the real product. Prototype example findings are labeled “Sample finding · not calculated”.
- Warnings use ochre plus text/icon and remain distinct from blocking errors. Success styling is reserved for verified prototype-local actions, not domain operation results.

## Accessibility and interaction

- Target WCAG 2.2 AA; no conformance claim is made without evaluation.
- Semantic landmarks, skip link, sequential headings, button/link distinction, labeled forms, visible focus, keyboard operation, no traps, and clear focus return from dialogs. Prototype checks verify skip-link focus, focus-ring visibility, disclosure keyboard activation, and representative text/control contrast pairs; this is not a complete WCAG audit.
- Canvas and diagram content has a textual summary and structured alternative. No essential interaction is drag-only.
- Status is not color-only. Focus ring is visible against all surfaces. Contrast checks cover representative prototype text/control pairs; they do not establish full-page conformance.
- Respect reduced motion. Transitions list properties; no `transition: all`.
- Long names and descriptions wrap or truncate without obscuring actions. Use locale-aware date formatting in UI lists.

## Prototype boundary

Included behavior is navigation, local project creation/rename/filter/sort, local view/panel selection, and local interface state. No project persistence, geometry generation, material calculations, design validation, instruction generation, server save, or export generation is implemented. Static sample diagrams are illustrations only; construction outputs are not asserted to be correct or buildable.

### Phase 5 readiness check (2026-12-02)

- `npm run build` passed; `npm run test:e2e` passed five Playwright tests.
- Browser checks cover 1440px, 1024px, 900px, and 390px layouts; dashboard/studio navigation, sample-only status, keyboard focus and disclosure activation, 44px minimum touch targets for checked mobile controls, zero console/page errors on primary routes, and representative text/control contrast pairs (all tested pairs at least 4.5:1).
- Desktop dashboard and studio captures plus tablet and small-screen Brick captures were visually inspected. The tablet inspector expands beside the canvas; the small-screen inspector overlays the canvas. Tested sizes have no horizontal page overflow.
- **Readiness:** Suitable as an owner-reviewed visual/layout/component reference for implementation. Not a production implementation, a screen-reader evaluation, a complete WCAG audit, or evidence that studio operations work.
