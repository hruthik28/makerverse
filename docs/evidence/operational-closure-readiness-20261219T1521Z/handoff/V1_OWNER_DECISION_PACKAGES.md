# V1 owner decision packages

All decisions remain pending. Use the [canonical local evidence](../evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602/manifest.json) and the [18-request register](v1-external-intake-register.json). The authorized owner records decisions in the controlled authority system. These requests grant no implementation, deployment or release authority.

## WP11 visual review

The owner must decide whether the implemented states meet MVR-VIS-02. OD-14 approved design intent only. Review the [79 current captures](../evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602/visual/report.json) and [pending source references](visual-review-post-qa.json) against the identified build. Record each state, viewport, image hash, criterion, finding and disposition. Record missing states and distinguish historical captures and Paper prototypes.

Approval closes the visual criterion only when the governing evidence and required states are satisfied. Rejection or conditional approval leaves affected states open for correction and review. Automated accessibility checks cannot establish subjective visual acceptance. The authorized product owner decides.

## OD-07 resource limits

The owner must approve, revise or reject the candidate limits after reviewing authenticated target measurements. The [resource dossier](V1_RESOURCE_CLOSURE_DOSSIER.md) records local measurements and gaps. The [target procedure](V1_TARGET_COLLECTION_PROCEDURES.md) specifies the collection boundary.

| Candidate | Decision needed |
| --- | --- |
| Listing 20 default and 100 maximum | Confirm supported workflows and target latency at the boundary. |
| JSON 2 MiB and studio configuration 1 MiB | Confirm approved inputs and transport behavior fit. |
| Brick 2,000 placements | Confirm representative designs fit or raise the bound. |
| Artifact 50 MiB proposal and 10 MiB local Brick guard | Decide the applicable limit by scope. Lower limits may reject valid exports. Higher limits increase allocation risk. |
| Generation 30 seconds and two concurrent exports per instance | Review cancellation, admission and recovery under load. |
| Peak RSS below 70% of container memory | Agree the accounting method and compare actual target measurements. Sampled cgroup usage does not establish container RSS. |

The owner records limits, units, scope, environment, evidence hashes, exceptions and rationale. Approval permits comparison against those limits. Any restriction on approved V1 behavior requires the owner to resolve it. Rejection or missing measurements leaves OD-07 and the comparison open. Production activation remains separate.

## OD-PAPER-05 readiness

The owner must assess the [Paper decision matrix](PAPER_OWNER_REVIEW.md) against the [current local campaign](../evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602/manifest.json). Review subtype constraints, canonical bytes and protected vectors, atomic persistence, ownership, recovery, replay, resource bounds, security and PostgreSQL evidence. Disposable HTTP coverage does not establish a general Paper editor or runtime.

Record a disposition and evidence reference for every criterion. Approval establishes readiness only if all required criteria are satisfied. Rejection or unresolved conditions leave readiness NOT_SATISFIED. Any runtime activation requires a separate scoped authorization after prerequisites. No Paper activation follows from this package.

## Controlled record

For each decision record the gate, decision reference, authorized signer and authority scope, UTC time, source and registry identities, evidence paths and hashes, criterion outcomes, rationale, conditions and explicit decision. Use the repository's signed attestation contract for an approval. Record rejections and conditional decisions in the controlled system and retain the gate's open status. Never generate a signature or infer approval from a completed template.
