# AI-only V1 product decisions

These choices require the product owner's authority. No decision is recorded by this document. The application continues local verification while they are pending. No external contact, acknowledgement or reminder is required.

## OD-07 resource limits

The implementation enforces local candidate bounds, including two concurrent Brick exports, a 30-second deadline and a 10 MiB artifact limit. [Local measurements](PERFORMANCE_AUDIT.md) cover synthetic workloads. Representative deployed capacity and approved limits remain unverified.

Choose to approve measured limits after representative evidence, revise the limits and retest, or defer production activation. The recommendation is to defer numerical approval until the intended environment is measured. This affects production capacity and workflow bounds.

## Shared assistance scope

Studio-specific calculations exist. Shared template browsing and bounded suggestions require named studios, versioned templates, approved baseline dimensions and confirmation behavior. The [product scope](PRD.md) describes the intended experience, while the [decision register](OWNER_DECISIONS.md) preserves the implementation boundary.

Choose a bounded studio scope with explicit parameters, request a revised proposal, or defer the feature through an explicit scope decision. The recommendation is to approve a narrowly specified slice only when the parameters are settled. Deferral changes the V1 experience and requires a recorded scope decision.

## Shared workflow scope

Studio-specific revision handling exists. Generic recovery and irreversible deletion require a defined scope, concurrency and receipt semantics, retention and deletion policy.

Choose a bounded recovery slice with a separate deletion decision, authorize the full specified scope, or defer through a recorded scope decision. The recommendation is to settle recovery first and retain the deletion gate. Until then, generic workflow implementation remains unauthorized.

## Paper activation

The [private Paper crosswalk](PAPER_LOCAL_ACCEPTANCE.md) and disposable integration tests support technical assessment of OD-PAPER-05. Resource, cursor and security evidence remain outstanding. Choose to keep activation gated or, after readiness is established, explicitly authorize a bounded environment, routes, controls, limits and rollback. The recommendation is to keep activation gated. A readiness result alone grants no runtime authorization.

## Production release

Local regression is verified. Deployment configuration, target security, recovery, capacity, historical provenance and gated scope remain unresolved. Choose to defer release or explicitly authorize a scoped release after applicable prerequisites pass. The recommendation is to defer. No production deployment or release has been authorized.

Record any actual decision through an explicit user instruction with scope and rationale. Preserve its provenance and evaluate its prerequisites. This pack contains no approvals, signatures or invented dates.
