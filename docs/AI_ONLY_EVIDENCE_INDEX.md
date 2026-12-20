# AI-only evidence index

## External closure watch

The [sealed watch manifest](evidence/closure-watch-20261219T163253Z-6e415402fa324629b2cda30035eb8a01/manifest.json) and [report](V1_CLOSURE_WATCH_20261219T163253Z.md) record the offline intake review, focused validator checks and unchanged gate dispositions. The manifest SHA-256 is `b9ee2a8bbfe05df4392a4b573d84cf2c2574d7bcb4706ad5530efc16a4b81b08`. The [handoff](closure/V1_CLOSURE_WATCH_HANDOFF.md) describes the next intake.

## External closure readiness

The [current report](V1_EXTERNAL_CLOSURE_READINESS_20261219T1519Z.md) links the request register and handoff procedures. The [sealed preparation manifest](evidence/operational-closure-readiness-20261219T1523Z/manifest.json) records offline checks and the fresh evaluation. No external approval is represented.

## Current-source remediation

The [remediation report](CURRENT_SOURCE_REMEDIATION_20261219.md) links the [canonical manifest](evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602/manifest.json) and [supplemental manifest](evidence/current-source-remediation-20261219T1500Z/manifest.json). The [gate comparison](evidence/current-source-remediation-20261219T1500Z/gate-comparison.json) records all 43 dispositions. Owner and target approvals remain pending.

The [blocker register](closure/BLOCKER_REGISTER.md) tracks unresolved gates. The [prior local manifest](evidence/blocker-resolution-20261219/manifest.json) preserves the earlier regression and resource baseline. Its hashes describe that historical package, including files subsequently updated by this campaign.

## Authoritative records

- [Owner decisions](OWNER_DECISIONS.md) govern authorization.
- [Requirements traceability](AI_ONLY_REQUIREMENTS_TRACEABILITY.md) maps requirements to code and tests.
- [Security review](AI_ONLY_SECURITY_REVIEW.md), [visual review](AI_ONLY_VISUAL_ACCEPTANCE.md) and [resource review](AI_ONLY_RESOURCE_ACCEPTANCE.md) record internal review scope.
- [Paper owner review](closure/PAPER_OWNER_REVIEW.md) records the remaining readiness decision.
- [Historical Paper search](evidence/blocker-resolution-20261219/paper-history.json) records the unresolved seventh hash.

## Final campaign

The [final manifest](evidence/ai-only-20261219/manifest.json) indexes current artifacts. The [regression record](evidence/ai-only-20261219/regression-run.json), [full log](evidence/ai-only-20261219/regression.txt), [focused checks](evidence/ai-only-20261219/focused-checks.json), [Linux run](evidence/ai-only-20261219/linux-resource-run.json), [visual captures](evidence/ai-only-20261219/visual-matrix/captures.json), [cleanup](evidence/ai-only-20261219/cleanup.json) and [graph audit](evidence/ai-only-20261219/graph-audit.json) preserve the evidence.

Run `python -B ops/verification/verify-acceptance-package.py docs/evidence/ai-only-20261219/manifest.json` to verify hashes and disposition counts. Run `python -B ops/verification/verify-ai-traceability.py` to check test-class and document references. Historical manifests contain hashes of mutable source and documentation. Their differences are recorded without rewriting those manifests.

## Local accessibility evidence

[Step 12.2 evidence](evidence/qa-accessibility-20261219T132622Z/) records the native zoom, touch, accessibility and regression checks. Formal gate dispositions remain unchanged.


## Post-QA reconciliation

The [reconciliation](evidence/post-qa-reconciliation-20261219T140054Z/) registers the [QA package](evidence/qa-accessibility-20261219T132622Z/) as supplementary evidence in the [gate graph](closure/POST_QA_EVIDENCE_GRAPH.json). The current evaluator rejected the older pinned local regression identity. No target or owner evidence was accepted.


The supplementary graph is also registered in ops/readiness/evidence.json. Its authoritative records remain unchanged. The registered preflight returned the same gate results.
