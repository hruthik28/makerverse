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


## Delegated decisions — 2027-01-02

The user's final-completion directive grants standing authority for technical
and documented product decisions. This record preserves that instruction's
scope. It is not a signed infrastructure, custody, activation or release
attestation.

- WP11: use the approved AI-only implemented-state visual and accessibility
  checks. The current-source canonical captures and browser assertions
  determine the local result. Physical-device and manual screen-reader
  experience remain unverified.
- OD-07: retain the ten numerical policy values recorded in
  [the existing approval](closure/OD07_OWNER_APPROVAL_20261229.md). Do not
  interpret that decision as measured target capacity. Keep the target
  comparison and final disposition pending.
- OD-PAPER-05: retain Paper in V1 and keep protected runtime disabled.
  The registered provenance, clock, recovery, ingress, security, cursor and
  resource evidence remains necessary. A positive readiness result and
  separate bounded activation authorization are required before activation.
- Shared assistance and workflow: preserve the full documented V1 scope.
  Use existing pinned studio contracts, explicit parameter confirmation,
  owner-scoped revision identity and the approved retention/deletion policy.
  The required scoped authorization and verified implementation remain
  outstanding. No cross-studio conversion or silent defaults are approved.
- Production: defer release until all mandatory gates and the separate
  release authorization pass. No deployment or production modification
  follows from this decision record.

These dispositions record the delegated decision direction. They do not
supply independently authenticated authority receipts or promote target gates.
