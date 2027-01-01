# WP11, WP12 and WP14 review

## WP11 visual acceptance

The [current review index](visual-review-current.json) distinguishes historical
captures from test sources. Its status remains NOT_ACCEPTED. OD-14 approved
design intent only. The owner must review the implemented states against
MVR-VIS-02 and record a scoped disposition with image hashes, viewport,
reviewer, findings and date.

The [hosted read-only capture](../evidence/closure-hosted-browser-20270101.png)
shows the project room, studio entry cards and search controls at 1440×960.
The page labels the view as a prototype preview. It cannot establish
authenticated studio operation. The prior disposable
[mobile rename capture](../evidence/operational-readiness-216f2a030780497095d10039c3a45f37/visual/project-rename-mobile.png)
shows a visible focus ring and save/cancel controls at 390×844. The
[project detail capture](../evidence/operational-readiness-216f2a030780497095d10039c3a45f37/visual/project-detail.png)
shows a project shell with rename available. These captures support review
of the displayed states only. Reconcile the current campaign's captures
before approving the changed candidate. Review error, loading, keyboard,
tablet and desktop states as well. Record missing or rejected states and
their follow-up. Automated checks do not constitute owner acceptance.

## WP12 numerical policy

The [OD-07 record](OD07_OWNER_APPROVAL_20261229.md) records approval of the
ten values below. It does not establish target capacity or WP12 acceptance.
The comparison tool requires candidate-bound target and owner attestations.

| Value | Approved | Verification still required on target |
|---|---|---|
| Page default | 20 | Verify default response and continuation |
| Page maximum | 100 | Verify 100 and rejection of 101 |
| JSON body | 2 MiB | Verify pre-parse rejection and proxy behavior |
| Studio configuration | 1 MiB | Verify supported inputs and rejection above bound |
| Brick placements | 2,000 | Verify supported boundary and rejection above bound |
| Completed export | 50 MiB | Verify approved output bounds and legitimate workflows |
| Brick guard | 10 MiB | Verify Brick output and guard |
| Export deadline | 30 seconds | Measure cancellation and recovery |
| Concurrent exports | 2 per instance | Verify saturation, recovery and isolation |
| Peak RSS | Below 70% of container memory | Measure process peak RSS and container limit separately |

The runtime guards include CursorProjectListingController,
DisposableStudioRequestBoundsFilter, PaperRequestBounds, BrickCalculationController,
DisposableExports, ExportWorkerPool and ExportMemoryBudget. The [resource
handoff](resource.md) defines target workload and collection steps. Local
samples and policy equality do not establish target capacity. Ask the
deployment/security owner for the target window and observations, then ask
the product owner to accept or reject WP12 for the measured environment.

## WP14 shared assistance

No shared assistance scope is authorized. Existing Paper profile pins and
studio-specific calculations are not a shared suggestion service. The
existing Paper, Book and Brick contracts must retain their own validation
and canonical identities. The product owner must name participating studios,
immutable template versions, baseline dimensions, profile pins, bounded
suggestions, ambiguity handling and confirmation behavior.

Conditional estimate for a narrow read-only assistance slice is 5–9
engineering days. Allow 1–2 for contracts and versioned catalogue mapping,
2–3 for studio adapters and authorization, 1–2 for accessible confirmation
and error states, and 1–2 for boundary and browser tests. This assumes
approved inputs and no automatic cross-studio conversion. Additional
catalogue design or new studios require a new estimate. Reject ambiguous,
unsupported or stale inputs. Suggestions must never persist implicitly.
Disable the opt-in to roll back.

## WP14 shared project workflows

No shared workflow scope is authorized. BookProjectPersistence,
BrickProjectPersistence, PaperProjectPersistence, BookMutationCoordinator,
MutationRecoveryStore and ProjectRevisionRetention contain existing
studio-specific or narrow infrastructure behavior. Their presence does not
authorize a generic revision picker, recovery API or permanent deletion.

The product owner must decide the named studios, revision-selection
semantics, conflict and lost-acknowledgement handling, retention, deletion
confirmation and recovery policy. Conditional estimate for a bounded
revision and conflict workflow is 6–10 engineering days, plus 3–5 for
permanent deletion if separately authorized. Allow 2–3 for contracts and
transaction boundaries, 2–4 for adapters and UI, and 2–3 for concurrency,
isolation and browser tests. Deletion adds retention, confirmation and
recovery-policy verification. Existing saved identities and receipts must
remain intact. Disable new routes on rollback and stop deletion if recovery
policy or ownership cannot be established.

Record the two scope decisions separately. A decision to defer leaves the
corresponding implementation unstarted and its release criterion open.
