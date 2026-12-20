# MAKERVERSE Product Positioning

**Status:** Gate 2 conditional approval recorded 2026-12-01. This is a working product hypothesis, not a proven market position.
**Research basis:** Approved [PRD](PRD.md), [SPEC](SPEC.md), [Product Decisions](PRODUCT_DECISIONS.md), competitor review, and the user's Gate 2 approval. This document records positioning only; it does not change approved scope.

## Positioning recommendation

Position MAKERVERSE as a **guided planning tool for a clearly bounded set of physical projects**. It should help a beginner configure a supported project, understand what is known and constrained, and produce coordinated construction files and steps. The claim is about a specific workflow and audience, not a first-of-its-kind product or superior geometry engine.

Gate 2 approves this positioning for continued discovery only. It is not proof of demand or commercial differentiation. Configuration-to-output consistency remains the leading hypothesis to test; the three-studio bundle is not a defensible differentiator by itself.

**Draft description:** “MAKERVERSE helps makers plan selected paper models, small hand-bound booklets, and generic brick builds. Configure a supported design, check its documented constraints, and generate matching materials, instructions, and files.”

“Check its documented constraints” must remain distinct from testing whether it is safe, durable, or physically successful. Clearly disclose supported families, generic brick semantics, assumptions, and unresolved physical factors.

## Audience and job

The best initial audience hypothesis is a beginner or casual hobbyist who has a specific, modest project in mind and is more concerned with getting a usable plan than exercising unrestricted design freedom. Secondary users are experienced hobbyists who value quick, deterministic outputs for these exact supported cases. Professional engineers, commercial brick MOC authors, advanced papercraft artists, and full-book production studios are not credible primary targets for V1.

The job is: “Given a supported project and the materials or components I intend to use, help me produce a coherent plan I can inspect, revise, save, and attempt to build.” This is narrower than “turn any idea into anything physical.”

## Competitive frame

| V1 studio | User's effective alternative today | Where specialist alternatives are stronger | Plausible MAKERVERSE value to test |
|---|---|---|---|
| Paper | Pepakura, Blender add-ons, browser mesh unfolders, manual templates | Arbitrary imported meshes, manual cut/join and detailed net editing | Parameterized supported solids whose net, checks, materials, steps and print files stay linked |
| Book | Bookbinder.js, Book Binder, BookletCreator, InDesign, manual imposition | Existing PDF imposition, mature print controls, source-document workflow | Start from physical format/page count/binding choice and derive a beginner-facing plan, estimates and binding-specific steps |
| Brick | BrickLink Studio and LDraw workflow | Part breadth, real catalog/color availability, mature instruction tools and community | Guided bounded generic structures with visible required quantities and accessible first steps; usefulness is unproven without real parts |

Shared login, persistence, and a common interface are useful product properties but weak differentiation on their own. Rule-based suggestions are also not a defensible differentiator. AI-generated mesh tools already exist and do not generally solve the physical validity gap.

## Areas with no credible V1 advantage

- **General CAD/modeling:** FreeCAD, Blender, OpenSCAD, Tinkercad and Fusion provide broader modeling or parametric control. MAKERVERSE should not compete on modeling power.
- **Papercraft breadth:** Pepakura and mesh unfolders accept arbitrary or substantially broader meshes and provide mature manual seam/layout workflows. Four model families are a limitation, not a moat.
- **Booklet imposition:** Existing tools already impose PDFs into signatures, handle page ordering and print settings, and may add fold/sewing marks. MAKERVERSE must provide more than those features to justify another tool.
- **Brick construction:** BrickLink Studio has a broad branded catalog, collision/connectivity checks, custom instruction authoring, BOM, and catalog/marketplace integration. Generic parts are materially less actionable for users with commercial bricks.
- **Fabrication planning:** Slicers already turn models into printer-specific manufacturing instructions and account for machine/material profiles. MAKERVERSE has no approved fabrication studio in V1 and must not imply it replaces slicers or fabrication CAM.
- **AI generation:** Prompt-to-3D is available from commercial tools. MAKERVERSE's bounded rule matching is a smaller, more predictable convenience and should be described accurately, without an AI novelty claim.

## Message hierarchy

1. Name exactly which project types and configurations are supported.
2. Explain the concrete output: editable project, deterministic checks, material/component list, construction steps, and specified PDF/SVG/CSV exports.
3. Demonstrate that editing a parameter updates all dependent outputs.
4. State limits and assumptions beside the relevant output.
5. Make no claims of arbitrary generation, engineering safety, universal compatibility, or verified physical success.

Avoid claims such as “all your making in one place,” “AI turns any idea into a buildable design,” “validated construction,” “compatible with LEGO,” “print-ready” without scale/physical-printer evidence, and “first unified platform.”

## Strategic recommendation

Treat the three-studio bundle as a discovery and retention hypothesis, not the launch value proposition. A credible initial product may be a narrower, demonstrably reliable workflow. Before committing to the full hosted three-studio build, test whether actual users value integrated outputs enough to choose this product over a specialist tool plus a tutorial or spreadsheet. The largest strategic risk is that Book and Paper overlap too closely with free specialist utilities while Brick's generic catalog cannot map to users' physical inventory.

## Gate 2 conditions and scope guard

- Retain Paper, Book, and Brick in approved V1. Do not remove a studio, reduce its scope, or weaken acceptance criteria without explicit user approval.
- Do not claim commercial differentiation, validated demand, or superiority to specialist tools.
- Complete user validation and technical feasibility work before committing to full V1 implementation.
- Use the measurable experiments in [Differentiation Hypotheses](DIFFERENTIATION_HYPOTHESES.md#gate-2-validation-plan) as proposed decision gates. Their thresholds are prospective criteria, not observed results.
- This validation plan is the required input before moving into architecture and implementation planning. Do not commit to complete V1 implementation until user-validation and technical-feasibility evidence has been collected and reviewed. Gate 2 positioning approval does not itself authorize implementation.

