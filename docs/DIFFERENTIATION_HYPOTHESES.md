# MAKERVERSE Differentiation Hypotheses

**Status:** The original participant-based Gate 2 plan below is retained as historical evidence and is not an active V1 prerequisite. On 2026-12-10, the owner approved the AI-only V1 acceptance model in [OWNER_DECISIONS.md](OWNER_DECISIONS.md#owner-decision--ai-only-v1-acceptance-model--2026-12-10). The hypotheses remain unvalidated market/product hypotheses and are not V1 claims.

## Active V1 AI-assisted analytical evaluation

This protocol replaces participant observation for V1 software acceptance. It does not produce human-independent evidence, user preference, market fit, or proof of physical usability. No participant recruitment, interview, session, or research-data collection is permitted under the current delivery model.

For each requirement-linked scenario, the evaluation record must contain: scenario ID; studio/workflow; governing requirement; exact synthetic input and fixture hash; preconditions; expected result derived from the written rule or a separately calculated mathematical invariant; observed application/test result; exact command and tool/runtime versions; source revision or content digest; AI model/version and evaluation instructions when AI analysis is used; run/output hashes; findings and severity; unresolved assumptions; and explicit non-claims. Never derive the expected value by copying candidate output.

Minimum studio scenario coverage:

- **Paper:** all four approved families; valid, invalid and boundary dimensions; face/edge adjacency; connected net; overlap and tab/fold/cut mapping; sheet fit and multi-sheet boundaries; PDF/SVG structure and dimensions; repeat determinism.
- **Book:** both saddle-stitch and pamphlet-stitch; every supported page-count boundary from 8 through 64 in increments of four; page-slot uniqueness/completeness; blanks; ordering/orientation; binding-specific marks; dimensions and PDF/SVG structure.
- **Brick:** every supported part/connection/rotation class and example; grid boundaries; overlap/collision; disconnected structures; inventory known/unknown/zero distinctions; stage coverage/order; PDF/CSV structure and deterministic repeat output.
- **Shared workflows:** ambiguous, unsupported, malformed and adversarial inputs; error/warning comprehension as machine-checked UI content; save/reopen/conflict/recovery once implemented; keyboard/focus/semantics/contrast/responsive behavior; privacy and owner-boundary failure cases.

V1 software acceptance requires every required case in the versioned matrix to have one deterministic expected result and pass on the release candidate; no missing/untested required case; no unresolved critical/high correctness or security finding unless formally dispositioned by the authorized owner; generated artifacts validate and repeated equivalent runs match required semantic values and deterministic hashes. A failure blocks the affected acceptance path and is not fixed by dropping scope. Physical behavior not tested remains disclosed/restricted/excluded from claims as specified by the PRD and release criteria.

### AI evaluation record template

```text
Evaluation ID / version:
Date and timezone:
Studio/workflow and requirement IDs:
Source revision/content digest:
Fixture/scenario IDs and SHA-256:
Expected-result derivation (spec clause/formula/invariant):
Command, environment, tool/runtime/model versions:
AI evaluation instructions and exact input (if used):
Observed test/application result and output hashes:
Findings (severity, evidence, disposition):
Unresolved assumptions and limitations:
Physical/user/independent evidence not established:
Evaluator role: internal AI-assisted analysis; not independent human validation
```

## Market hypothesis status

H1–H8 below remain untested as claims about real people, demand, preference, learning, or differentiation. Software can establish internal consistency, implemented behavior, bounded accessibility properties, and robustness for specified synthetic inputs. It cannot establish that target users want the product, understand its outputs, would prefer it, or can physically use the resulting plans. Do not publish those claims as validated.

## Historical participant research proposal — inactive under current owner decision

The tables and procedures below preserve the original participant-based research design for audit traceability only. They are not current acceptance criteria or authorization to recruit, contact, or collect data. Do not execute or use their participant thresholds as a V1 release gate unless a later owner decision explicitly changes the AI-only delivery model.

| Hypothesis | Why it might matter | Existing counterevidence | How to test / disconfirm |
|---|---|---|---|
| **H1. Configuration-to-output consistency saves beginners meaningful rework.** A parameter edit updates preview, validation, estimates, instructions and exports together. | Users currently may reconcile separate calculators, templates and tutorials. | CAD and specialist tools already keep some model-derived outputs coherent; users may not need multiple output types for a simple project. | Have target users complete matched tasks in MAKERVERSE prototype and their current workflow. Measure errors, time, rework, confidence. Disconfirm if no meaningful reduction or users prefer manual flexibility. |
| **H2. Physical-project inputs are easier than starting from a mesh/PDF.** Dimensions, sheet stock, page count, or requested structure are natural starting points for novices. | Many specialist alternatives assume prepared 3D geometry or authored PDF content. | Templates and tutorials can bridge the gap; novice demand for these exact bounded tasks may be small. | Observe first-time users attempting one representative task from blank start. Disconfirm if users arrive with ready geometry/PDFs or prefer the existing specialist workflow. |
| **H3. Explicit assumptions and blocking checks increase trust without implying safety.** | Physical outputs can fail through unit, layout, binding, connection, or mapping mistakes. | Competitors already have collision, connectivity, page-order, and print checks; our checks cover narrower cases and may miss physical faults. | Inject known invalid cases and interview/observe users. Require correct identification of what is checked vs unchecked. Disconfirm if the checks are misunderstood or fail to prevent common errors. |
| **H4. Guided construction instructions help users finish, not merely export.** | Beginners need the sequence and landmarks, not only a drawing or BOM. | Bookbinder.js and BrickLink Studio already supply marks or step authoring; printed tutorials and communities are abundant. | Run physical build sessions from generated output, record intervention, error, completion, and output corrections. Disconfirm if participants need substantial outside instructions or generated steps do not aid completion. |
| **H5. Hosted save/reopen across devices is valuable for hobby projects.** | Projects may be revised over multiple sessions/devices. | Many alternatives save local projects; some browser tools process locally. Cross-device persistence may add account friction and privacy concern. | Compare task continuation with local-file and hosted-save prototypes; assess use and recovery. Disconfirm if users prefer files or rarely resume. |
| **H6. A generic brick catalog can serve a distinct audience.** | A bounded catalog could enable generic construction planning without proprietary dependencies. | BrickLink Studio/LDraw represent real part identities and physical availability; generic parts may not match what people own or can buy. | Ask users to recreate an actual build using only catalog parts and compare counts/fit to their inventory. Disconfirm if real branded parts are essential to target use. |
| **H7. The cross-studio product has more value than the sum of stand-alone tools.** | Users may make paper models, notebooks, and brick structures and value one project home. | The studios address different crafts; shared navigation is not itself a workflow benefit, and specialist tools are stronger within domains. | Recruit multi-craft users, test each studio and switching/project reuse, then compare preference against a single-studio tool. Disconfirm if target users specialize or do not benefit from shared projects. |
| **H8. Bounded rule-based suggestions reduce blank-page friction.** | A small supported template vocabulary can route requests safely. | Template galleries and search already do this; open prompt-to-3D tools look more capable but cannot guarantee construction behavior. | Compare plain template browsing against suggestion-first onboarding for supported and unsupported prompts. Disconfirm if suggestions add steps, confusion, or false expectations. |

## Priority order

Test H1, H2, H4, and H6 first. H1/H2/H4 test whether the product solves a meaningful job. H6 tests whether Brick can be useful at all with the accepted generic catalog. Test paper geometry and physical-scale exports as an engineering feasibility gate, not as proof of market differentiation. Test H7 only with people who actually work across these crafts; do not infer bundle value from a unified UI.

## Gate 2 validation plan

The experiments below are prerequisites to committing to complete V1 implementation. The numeric thresholds are proposed screening gates for small, formative studies. They do not establish statistical market demand, commercial differentiation, or superiority. Record failures and ambiguous results; do not tune thresholds after seeing results without documenting the reason.

### Common protocol and measures

- Recruit participants matching the stated task audience; record prior experience with relevant alternatives. Do not count team members or product authors as target participants.
- Use a working prototype or paper/procedural prototype sufficient to perform the task. Do not substitute a pitch, feature list, or hypothetical preference question for task observation.
- Give a matched task and same inputs for MAKERVERSE and the named alternative. Counterbalance tool order where practical. Do not train one condition more than the other.
- Record per task: completion (completed, assisted, failed), elapsed active minutes, observed user errors (recoverable and critical separately), help/intervention count, rework iterations, output corrections, and post-task preference with reason. Capture screen/activity notes and final artifacts with participant consent.
- A critical error is an error that would make a generated output materially wrong or misleading for its stated constraints (for example, wrong face/page mapping, wrong physical scale, missing required part connection). Define task-specific critical errors before sessions.
- Report numerator and denominator for every rate, per-participant observations, medians and ranges for time, and missing data. Small samples are qualitative/formative. Do not present percentages as population estimates.

### Experiment gates and prospective criteria

| Experiment | Participants and tasks | Comparison and observations | Proposed success criteria | Failure / pause criteria |
|---|---|---|---|---|
| **Paper: geometry, output, and physical build** | First, generate nets for each of the four approved families (cuboid, triangular prism, square pyramid, cube) at two valid parameter sets each, including supported boundary cases once bounds are defined. Verify face count/adjacency, dimensions, no overlaps, tab/fold/cut mapping, and deterministic regeneration. Then recruit 8 beginner/casual papercraft makers. Each assembles one assigned model from a generated template; across participants cover all four families, with a second representative build for any family showing a failure. | Compare a matched task against an existing template/Pepakura or manual workflow where participants can use it. Print at stated scale, measure a known check dimension with a ruler/caliper, inspect page fit and markings. Log assembly misreads, cuts/folds/gluing errors, assistance, time, reprints and physical corrections. | Technical: all 8 configurations produce complete, non-overlapping nets and correctly mapped outputs; exported check dimension is within ±1% when printed at 100%; all four family artifacts pass a documented physical assembly inspection without a critical geometry/mapping failure. User task: at least 6/8 participants complete their assigned build with no critical instruction-induced error; report median time, rework and preference against the comparator. | Any unsupported/invalid net, scale outside ±1%, or repeated critical assembly error blocks the feasibility gate. User gate fails if fewer than 6/8 complete, if two or more participants encounter the same critical output error, or if no meaningful task advantage is observed. Fix and rerun affected cases; do not drop a family to pass. |
| **Book: complete notebook planning** | Recruit 8 beginner/casual bookbinders or zine makers. Each receives the same A5 or A6 page-count, paper-stock and desired binding brief. Run one saddle-stitch task and one pamphlet-stitch task per participant (order counterbalanced). Produce page/signature plan, blanks if needed, cover/spine dimensions, material list, binding-specific marks and instructions; participants construct at least one output physically, with both bindings represented across the sample. | Compare MAKERVERSE with Bookbinder.js and a manual workflow (paper calculation/template plus tutorial or spreadsheet). Bookbinder.js starts from an authored PDF, so provide the same prepared source PDF where imposition is being compared and separately record the additional planning steps it does not address. Record completion, time, page/order errors, blank-page detection, staple/hole position errors, material/count corrections, assistance and rework. | At least 6/8 complete each binding's planning task without a critical page-order/material/instruction error; generated sheet/cover dimensions and marks match precomputed independent reference checks within the stated tolerance set before testing; at least 5/8 prefer MAKERVERSE for the complete planning task and identify a concrete advantage beyond imposition. | Fail/pause if either binding style has a critical calculation or instruction error, fewer than 6/8 complete either style, or users see no value over Bookbinder.js plus the manual steps. A good result in one style does not waive the other. |
| **Brick: audience and generic-catalog utility** | First identify and recruit a specific candidate audience; initial hypothesis: educators or makerspace facilitators planning simple builds with unbranded/generic standardized components. Recruit 8 people from that audience only if screening confirms they actually plan or teach physical construction. Give each a real task, such as planning a small house or wall from a supplied generic component set and inventory; have them map the plan to available physical pieces or a component-bin list. | Compare with their current workflow (physical sorting/counting, spreadsheet, existing digital tool if used). Record whether catalog terms/dimensions map to actual components, placement/connection mistakes, missing/overcounted parts, time, completion, rework, assistance and willingness to reuse. Ask the participant to show the physical component or bin corresponding to each selected generic part; do not rely on verbal acceptance. | At least 6/8 complete the specified planning task and correctly map at least 90% of required quantities to components they can actually source/use; at least 5/8 say they would use this workflow again for a named recurring task and prefer it to their current method for that task. | Fail/pause if no distinct audience can be recruited with a real generic-parts use case, fewer than 6/8 can map catalog entries to physical supply, or most prefer an existing branded catalog/current workflow. Do not reinterpret generic components as compatible with commercial systems. |
| **Cross-studio: bundle value** | Recruit 8–12 people who have personally completed tasks in at least two of the three crafts in the prior year; distinguish this screened multi-craft group from single-studio users. Have them perform a short realistic task in each studio using consistent project/account concepts, then continue or reopen a project across sessions/studios and compare with separate tools/workspaces. | Observe task completion, cross-studio navigation errors, project continuation, time lost to context switching, preference for one product versus specialist tools, and concrete reuse of shared project/persistence concepts. Ask what they would actually return to do next month. | At least two-thirds of screened multi-craft participants prefer the combined product for a specific repeated workflow, and at least half demonstrate a concrete benefit from shared project handling or saved context (not merely liking a common visual design). Record whether benefits also arise among single-studio users, but do not generalize from them. | Fail the bundle hypothesis if preferences are split/no preference, stated value is only “everything in one place,” or no observed cross-studio/persistence benefit appears. This result does not remove any studio from V1; it means the bundle cannot support a differentiation claim. |

### Decision rule

Advance toward full implementation only after: (1) the Paper technical/physical gate passes for all four families; (2) both Book binding workflows pass their individual gates; (3) a specific Brick audience passes the real-component mapping test; and (4) results identify at least one user segment with a repeatable task advantage. Cross-studio bundle value is separately required before making bundle claims, but a failed bundle experiment does not authorize deleting a V1 studio. Any proposed scope or acceptance change requires explicit user approval.

If a gate fails, preserve the approved scope and criteria while diagnosing whether the cause is prototype quality, task choice, audience fit, or product concept. Do not call a failed studio validated because another studio passed. Repeat only after changes are documented and the failed task can be retested. No positive results are assumed by this plan.

## Smallest useful activities before full implementation

1. **Paper feasibility spike:** Build only a geometry/net/export prototype for the four approved families; test two configurations each, print physical-size check pages, and assemble at least one artifact per family. This is the first technical gate and is narrower than a production studio.
2. **Matched Book task:** Prepare one standard notebook brief and source PDF; run both binding styles through a clickable/procedural MAKERVERSE plan, Bookbinder.js, and a documented manual alternative with 6–8 target users. The critical question is value beyond imposition.
3. **Brick audience screen plus one physical task:** Interview/screen 6–8 candidate educators/makerspace planners, then ask qualified participants to map a generic-catalog plan to actual bins/components. Stop early if no coherent audience or mapping use case emerges.
4. **Cross-studio preference check:** In the same small discovery cohort, screen for multi-craft behavior and show a low-fidelity shared-project workflow. This can test whether the bundle hypothesis deserves more investment; it cannot replace the three studio-specific gates.

These are the smallest useful activities because they test the two core uncertainties—can the outputs work physically, and do the target users prefer them to existing workflows—without building accounts, persistence infrastructure, billing, or the full application.

## Evidence threshold before building full V1

- Users can name a real supported task and describe their current workaround.
- A prototype materially reduces mistakes, rework, or time on a real primary task, and users prefer its outputs to their specialist workflow under the prospective gates above.
- Physical paper output passes actual scale checks and representative builds for all four approved families; both Book bindings pass physical examples; brick users map generic parts to an identified real use case.
- Users understand validation boundaries and do not mistake them for engineering or universal compatibility guarantees.
- Evidence supports at least one clear initial audience and repeatable task advantage; multi-studio bundling alone does not satisfy this threshold.
- User explicitly agrees to any proposed change in studio scope or acceptance criteria. Passing validation does not itself authorize implementation.

