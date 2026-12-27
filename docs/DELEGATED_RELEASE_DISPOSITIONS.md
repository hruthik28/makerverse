# Delegated release dispositions

These technical decisions apply to the Book and Brick release candidate based
on main `99094dafa4fa5ca08d297834f43e1a4f43b34912`. They record decisions
under the owner's delegated ordinary project authority. They do not provide
the independent signatures required by the release trust policy.

## Capacity

Retain the conservative candidate limits in the
[OD-07 specification](V1_OD07_CAPACITY_SPECIFICATION.md) for evaluation.
Do not approve a production operating envelope until representative target
measurements establish resource headroom, latency, correctness and admission
behavior. Local regression results cannot establish hosted capacity. Stop a
target run on resource exhaustion or unexpected security behavior.

## Visual disposition

The disposable Playwright capture set was reviewed at 390, 900 and 1440 px,
along with selected workflow captures. The sample workspace, project list,
creation form, instructions and export preview remained distinguishable at
those widths. Book and Brick sample views retained their limitation notices.
Accept these sampled layouts for continued technical evaluation. The review
does not establish live-target visual acceptance, physical-device behavior
or assistive-technology conformance.

The local full regression run has SHA-256
`7f52185ecaf013972abf9d3ee85d89a22edaf78965943acfbA29182e0695ec44`
and source identity
`source-set-sha256:1862f77bf439e333cae3db1bf4c42bc2972115cbb51d114e09a5f0e1bf3d9a04`.
The run included the container allowlist correction. Captures are generated
locally by the regression harness and are not production observations.

## Paper and shared workflows

Keep Paper creation and activation disabled until its original provenance,
runtime and authorization requirements pass. Keep shared assistance and
shared workflows outside this release. This follows the
[Book and Brick scope](BOOK_BRICK_RELEASE_SCOPE.md). The original evaluator
dispositions remain unchanged.
