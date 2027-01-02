# product-owner

Unsigned requests. No action or approval is implied.
Baseline source identity: source-set-sha256:093df4e07f42a7ef334b0ddf5711a658ff27710100605f7c3a4a410cf061d32f.
Registry identity: 12c2ad40c15d7fb542551ed9007c682aa622272f7ec6f119d195456ee788dad5.
Use [INTAKE.md](../INTAKE.md) for independent verification and journal intake.

## od07-owner — owner

Request ID: `product-owner/od07-owner/owner`
Current status: BLOCKED_OWNER_DECISION
Affected gates: od07-owner
Acceptance: Record owner approval of OD-07 numerical limits after target evaluation.
Action: Review the ten previously approved numerical limits against authenticated target measurements. Provide the current signed disposition; retain the historical OD-07 approval unchanged.
Required checks: pageDefault, pageMaximum, jsonBodyBytes, studioConfigurationBytes, brickPlacements, completedExportBytes, brickExportBytes, exportDeadlineMs, concurrentExports, peakRssPercentExclusive
Required attachments: signed-disposition
Stop conditions: Stop on missing authorization, identity or hash mismatch, stale time, failed isolation, unsafe rollback, unverified cleanup or any out-of-window observation. Preserve evidence; do not retry an uncertain mutation.

Verified baseline references:
- `docs/closure/OD07_OWNER_APPROVAL_20261229.md` — `383c2027cc241bf593b51495a5c4b2fdbcd97289e9860c48bc762e4770454902`
- `docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md` — `222d4724ad251867529a87ea22efa5730be906543e5dfe68ccb11240486bca94`
- `docs/closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md` — `cbe9e61cfb26dd1f6247215dbfba93c30c14c4b4d8a0ad568fbf4c2d3b6ead64`
- `docs/closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md` — `8c36ce21cbcdee7701afc3c718f7c49fc0bc7ab1dd6c7c4ed3ba38012fbfbecf`
- `docs/evidence/paper-final-20261218/manifest.json` — `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`
- `docs/evidence/paper-final-20270102/regression-run.json` — `e0bd29659bd4049d0524e0db6846a8f490a83d6c66c1f4765bfaeabd18b007f5`
- `docs/evidence/paper-final-20270102/regression.log` — `62eedfc5c7c655d361bd8fa36841d032011cd033432ecbd24d42597e0f94a6a9`
- `docs/evidence/paper-parallel-closure-20270102/gate-ledger.json` — `203d626a7ef9947440dd34152501c9f8df50d7dc2b331bec44fbb46be899b92e`
- `docs/evidence/paper-parallel-closure-20270102/historical-custody-audit.json` — `0888a9f4587f25b55bf9a8ffcaab89d4ad1ee550d6647b6e08ccb105d2585c6e`
- `docs/evidence/paper-parallel-closure-20270102/sha256-manifest.json` — `3a69aa0ab54e100758188e52b7c230d6cca9b602099db2af9385f4c2386bfcad`
- `docs/evidence/paper-parallel-closure-20270102/verification.json` — `e495acfb998bb1a4dc34c911b1796ff5b67a5b621af901b8651fac8999ee1fc0`
- `docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot` — `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`
- `ops/readiness/attestation.schema.json` — `37d574ea873e3b65210e539b2cb4a341398b5198ea5d825371b715251fde34b6`
- `ops/readiness/authority-contracts.json` — `bf34e6215195dac6e742d7af95ab40f386ec0cc685726e7f33d1039693eef34d`
- `ops/readiness/evaluate_resource_limits.py` — `43145b97d66d09986f022697613c1cf9c6e70ff0a47a1d77c077bd4d12aeb894`
- `ops/readiness/intake-scope.schema.json` — `b8acb13a95e3be796d6ba048a78a55b5570dcdb0c647397c8e5553b60d4cae7c`
- `ops/readiness/intake-time-proof.schema.json` — `138d5eee56b88fa3c7bbf6ef007624be955d314ccf83fcdf6ddc921d412f829d`
- `ops/readiness/requirements.json` — `b6fd4833ed09ba1db910817a5dd0bea71f3739fc2e6ca34615d2b3779a2c3aca`
- `ops/readiness/supplemental-authorities.json` — `e6e559546e29bebad48645ed582a3ec4507f0c9506be8624418a4e1de8fff6d6`
- `ops/readiness/target-observation.schema.json` — `15f9a706133f39dcc2bb24ec4b37c888d20dbd01370157e8a463566754fca060`
- `ops/readiness/target-submission.schema.json` — `99bfc2da105cfb6a32820ee3792ab6148969a1560769993bf53d43a7e2c8f2c8`
- `ops/readiness/trust-policy.schema.json` — `746328c8aa108b24b40cd0a6a77b9eb2c65e224d19acc1d9e1d508eee73f314f`

## paper-history — owner

Request ID: `product-owner/paper-history/owner`
Current status: NOT_SATISFIED
Affected gates: paper-history
Acceptance: Verify original Paper execution custody or a formally approved provenance exception.
Action: Retain the pinned snapshot and disposition. The snapshot matches the pinned manifest and registry; original execution custody is unverified. Evidence custodian supplies the original execution association and statement plus original evidence, or product owner supplies a formal exception with rationale, risk and compensating controls. Include registryReconciliationReference in either path.
Required checks: pinned snapshot, registry reconciliation, OWNER_EXCEPTION_APPROVED, authority reference
Required attachments: pinned snapshot, custody disposition, formal exception
Stop conditions: Stop on missing authorization, identity or hash mismatch, stale time, failed isolation, unsafe rollback, unverified cleanup or any out-of-window observation. Preserve evidence; do not retry an uncertain mutation.

Verified baseline references:
Disposition path: OWNER_EXCEPTION_APPROVED
- `docs/closure/OD07_OWNER_APPROVAL_20261229.md` — `383c2027cc241bf593b51495a5c4b2fdbcd97289e9860c48bc762e4770454902`
- `docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md` — `222d4724ad251867529a87ea22efa5730be906543e5dfe68ccb11240486bca94`
- `docs/closure/PAPER_PROVENANCE_REVIEW_20270101.md` — `a6b12eeffa29096bc7dc94d91bc3bdd0327d06b0f6015e77f513e29d6d68a3f6`
- `docs/closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md` — `cbe9e61cfb26dd1f6247215dbfba93c30c14c4b4d8a0ad568fbf4c2d3b6ead64`
- `docs/closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md` — `8c36ce21cbcdee7701afc3c718f7c49fc0bc7ab1dd6c7c4ed3ba38012fbfbecf`
- `docs/evidence/paper-final-20261218/manifest.json` — `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`
- `docs/evidence/paper-parallel-closure-20270102/gate-ledger.json` — `203d626a7ef9947440dd34152501c9f8df50d7dc2b331bec44fbb46be899b92e`
- `docs/evidence/paper-parallel-closure-20270102/historical-custody-audit.json` — `0888a9f4587f25b55bf9a8ffcaab89d4ad1ee550d6647b6e08ccb105d2585c6e`
- `docs/evidence/paper-parallel-closure-20270102/sha256-manifest.json` — `3a69aa0ab54e100758188e52b7c230d6cca9b602099db2af9385f4c2386bfcad`
- `docs/evidence/paper-parallel-closure-20270102/verification.json` — `e495acfb998bb1a4dc34c911b1796ff5b67a5b621af901b8651fac8999ee1fc0`
- `docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot` — `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`
- `ops/readiness/attestation.schema.json` — `37d574ea873e3b65210e539b2cb4a341398b5198ea5d825371b715251fde34b6`
- `ops/readiness/authority-contracts.json` — `bf34e6215195dac6e742d7af95ab40f386ec0cc685726e7f33d1039693eef34d`
- `ops/readiness/intake-scope.schema.json` — `b8acb13a95e3be796d6ba048a78a55b5570dcdb0c647397c8e5553b60d4cae7c`
- `ops/readiness/intake-time-proof.schema.json` — `138d5eee56b88fa3c7bbf6ef007624be955d314ccf83fcdf6ddc921d412f829d`
- `ops/readiness/requirements.json` — `b6fd4833ed09ba1db910817a5dd0bea71f3739fc2e6ca34615d2b3779a2c3aca`
- `ops/readiness/supplemental-authorities.json` — `e6e559546e29bebad48645ed582a3ec4507f0c9506be8624418a4e1de8fff6d6`
- `ops/readiness/target-observation.schema.json` — `15f9a706133f39dcc2bb24ec4b37c888d20dbd01370157e8a463566754fca060`
- `ops/readiness/target-submission.schema.json` — `99bfc2da105cfb6a32820ee3792ab6148969a1560769993bf53d43a7e2c8f2c8`
- `ops/readiness/trust-policy.schema.json` — `746328c8aa108b24b40cd0a6a77b9eb2c65e224d19acc1d9e1d508eee73f314f`

## paper-owner — owner

Request ID: `product-owner/paper-owner/owner`
Current status: BLOCKED_OWNER_DECISION
Affected gates: paper-owner
Acceptance: Record explicit OD-PAPER-05 readiness disposition.
Action: Supply one paper-readiness-disposition with all criteria in paper_decisions.OWNER_GATES, each bound to the corresponding evaluated record and artifact hash; no unresolved conditions for SATISFIED. This grants no activation.
Required checks: clock-target, cursor-target, paper-cuts-folds-labels-and-instructions, paper-four-families-dimensions-and-topology, paper-history, paper-pdf-and-svg-zip, paper-persistence-and-security, paper-save-and-canonical-identity, paper-sheet-fit-and-estimates, proxy-target, recovery-target, resource-policy-comparison, security-target
Required attachments: paper-readiness-disposition
Stop conditions: Stop on missing authorization, identity or hash mismatch, stale time, failed isolation, unsafe rollback, unverified cleanup or any out-of-window observation. Preserve evidence; do not retry an uncertain mutation.

Verified baseline references:
- `docs/closure/OD07_OWNER_APPROVAL_20261229.md` — `383c2027cc241bf593b51495a5c4b2fdbcd97289e9860c48bc762e4770454902`
- `docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md` — `222d4724ad251867529a87ea22efa5730be906543e5dfe68ccb11240486bca94`
- `docs/closure/PAPER_OWNER_REVIEW.md` — `b2a188990f0e428e02589a22de956a7b05eaed8ea03a6b2e0aa1a6442254f40c`
- `docs/closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md` — `cbe9e61cfb26dd1f6247215dbfba93c30c14c4b4d8a0ad568fbf4c2d3b6ead64`
- `docs/closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md` — `8c36ce21cbcdee7701afc3c718f7c49fc0bc7ab1dd6c7c4ed3ba38012fbfbecf`
- `docs/evidence/paper-final-20261218/manifest.json` — `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`
- `docs/evidence/paper-final-20270102/regression-run.json` — `e0bd29659bd4049d0524e0db6846a8f490a83d6c66c1f4765bfaeabd18b007f5`
- `docs/evidence/paper-final-20270102/regression.log` — `62eedfc5c7c655d361bd8fa36841d032011cd033432ecbd24d42597e0f94a6a9`
- `docs/evidence/paper-parallel-closure-20270102/gate-ledger.json` — `203d626a7ef9947440dd34152501c9f8df50d7dc2b331bec44fbb46be899b92e`
- `docs/evidence/paper-parallel-closure-20270102/historical-custody-audit.json` — `0888a9f4587f25b55bf9a8ffcaab89d4ad1ee550d6647b6e08ccb105d2585c6e`
- `docs/evidence/paper-parallel-closure-20270102/sha256-manifest.json` — `3a69aa0ab54e100758188e52b7c230d6cca9b602099db2af9385f4c2386bfcad`
- `docs/evidence/paper-parallel-closure-20270102/verification.json` — `e495acfb998bb1a4dc34c911b1796ff5b67a5b621af901b8651fac8999ee1fc0`
- `docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot` — `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`
- `ops/readiness/attestation.schema.json` — `37d574ea873e3b65210e539b2cb4a341398b5198ea5d825371b715251fde34b6`
- `ops/readiness/authority-contracts.json` — `bf34e6215195dac6e742d7af95ab40f386ec0cc685726e7f33d1039693eef34d`
- `ops/readiness/intake-scope.schema.json` — `b8acb13a95e3be796d6ba048a78a55b5570dcdb0c647397c8e5553b60d4cae7c`
- `ops/readiness/intake-time-proof.schema.json` — `138d5eee56b88fa3c7bbf6ef007624be955d314ccf83fcdf6ddc921d412f829d`
- `ops/readiness/paper_decisions.py` — `8cfc02f483b1dfec4acac55fdf9d5b63cc15c4a09dc1f8e74eaa5629980a0fdc`
- `ops/readiness/requirements.json` — `b6fd4833ed09ba1db910817a5dd0bea71f3739fc2e6ca34615d2b3779a2c3aca`
- `ops/readiness/supplemental-authorities.json` — `e6e559546e29bebad48645ed582a3ec4507f0c9506be8624418a4e1de8fff6d6`
- `ops/readiness/target-observation.schema.json` — `15f9a706133f39dcc2bb24ec4b37c888d20dbd01370157e8a463566754fca060`
- `ops/readiness/target-submission.schema.json` — `99bfc2da105cfb6a32820ee3792ab6148969a1560769993bf53d43a7e2c8f2c8`
- `ops/readiness/trust-policy.schema.json` — `746328c8aa108b24b40cd0a6a77b9eb2c65e224d19acc1d9e1d508eee73f314f`

## shared-assistance — authorization

Request ID: `product-owner/shared-assistance/authorization`
Current status: NOT_AUTHORIZED
Affected gates: shared-assistance
Acceptance: Obtain scoped owner authorization for shared assistance and verify implementation.
Action: Record scoped product-owner authorization for shared assistance. Implementation and verification remain separate gates.
Required checks: See the scoped document contract
Required attachments: signed-disposition
Stop conditions: Stop on missing authorization, identity or hash mismatch, stale time, failed isolation, unsafe rollback, unverified cleanup or any out-of-window observation. Preserve evidence; do not retry an uncertain mutation.

Verified baseline references:
- `docs/closure/OD07_OWNER_APPROVAL_20261229.md` — `383c2027cc241bf593b51495a5c4b2fdbcd97289e9860c48bc762e4770454902`
- `docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md` — `222d4724ad251867529a87ea22efa5730be906543e5dfe68ccb11240486bca94`
- `docs/closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md` — `cbe9e61cfb26dd1f6247215dbfba93c30c14c4b4d8a0ad568fbf4c2d3b6ead64`
- `docs/closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md` — `8c36ce21cbcdee7701afc3c718f7c49fc0bc7ab1dd6c7c4ed3ba38012fbfbecf`
- `docs/evidence/paper-final-20261218/manifest.json` — `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`
- `docs/evidence/paper-parallel-closure-20270102/gate-ledger.json` — `203d626a7ef9947440dd34152501c9f8df50d7dc2b331bec44fbb46be899b92e`
- `docs/evidence/paper-parallel-closure-20270102/historical-custody-audit.json` — `0888a9f4587f25b55bf9a8ffcaab89d4ad1ee550d6647b6e08ccb105d2585c6e`
- `docs/evidence/paper-parallel-closure-20270102/sha256-manifest.json` — `3a69aa0ab54e100758188e52b7c230d6cca9b602099db2af9385f4c2386bfcad`
- `docs/evidence/paper-parallel-closure-20270102/verification.json` — `e495acfb998bb1a4dc34c911b1796ff5b67a5b621af901b8651fac8999ee1fc0`
- `docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot` — `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`
- `ops/readiness/attestation.schema.json` — `37d574ea873e3b65210e539b2cb4a341398b5198ea5d825371b715251fde34b6`
- `ops/readiness/authority-contracts.json` — `bf34e6215195dac6e742d7af95ab40f386ec0cc685726e7f33d1039693eef34d`
- `ops/readiness/intake-scope.schema.json` — `b8acb13a95e3be796d6ba048a78a55b5570dcdb0c647397c8e5553b60d4cae7c`
- `ops/readiness/intake-time-proof.schema.json` — `138d5eee56b88fa3c7bbf6ef007624be955d314ccf83fcdf6ddc921d412f829d`
- `ops/readiness/requirements.json` — `b6fd4833ed09ba1db910817a5dd0bea71f3739fc2e6ca34615d2b3779a2c3aca`
- `ops/readiness/supplemental-authorities.json` — `e6e559546e29bebad48645ed582a3ec4507f0c9506be8624418a4e1de8fff6d6`
- `ops/readiness/target-observation.schema.json` — `15f9a706133f39dcc2bb24ec4b37c888d20dbd01370157e8a463566754fca060`
- `ops/readiness/target-submission.schema.json` — `99bfc2da105cfb6a32820ee3792ab6148969a1560769993bf53d43a7e2c8f2c8`
- `ops/readiness/trust-policy.schema.json` — `746328c8aa108b24b40cd0a6a77b9eb2c65e224d19acc1d9e1d508eee73f314f`

## shared-workflow — authorization

Request ID: `product-owner/shared-workflow/authorization`
Current status: NOT_AUTHORIZED
Affected gates: shared-workflow
Acceptance: Obtain scoped owner authorization for shared recovery and deletion and verify implementation.
Action: Record scoped product-owner authorization for shared revision recovery and deletion. Implementation and verification remain separate gates.
Required checks: See the scoped document contract
Required attachments: signed-disposition
Stop conditions: Stop on missing authorization, identity or hash mismatch, stale time, failed isolation, unsafe rollback, unverified cleanup or any out-of-window observation. Preserve evidence; do not retry an uncertain mutation.

Verified baseline references:
- `docs/closure/OD07_OWNER_APPROVAL_20261229.md` — `383c2027cc241bf593b51495a5c4b2fdbcd97289e9860c48bc762e4770454902`
- `docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md` — `222d4724ad251867529a87ea22efa5730be906543e5dfe68ccb11240486bca94`
- `docs/closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md` — `cbe9e61cfb26dd1f6247215dbfba93c30c14c4b4d8a0ad568fbf4c2d3b6ead64`
- `docs/closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md` — `8c36ce21cbcdee7701afc3c718f7c49fc0bc7ab1dd6c7c4ed3ba38012fbfbecf`
- `docs/evidence/paper-final-20261218/manifest.json` — `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`
- `docs/evidence/paper-parallel-closure-20270102/gate-ledger.json` — `203d626a7ef9947440dd34152501c9f8df50d7dc2b331bec44fbb46be899b92e`
- `docs/evidence/paper-parallel-closure-20270102/historical-custody-audit.json` — `0888a9f4587f25b55bf9a8ffcaab89d4ad1ee550d6647b6e08ccb105d2585c6e`
- `docs/evidence/paper-parallel-closure-20270102/sha256-manifest.json` — `3a69aa0ab54e100758188e52b7c230d6cca9b602099db2af9385f4c2386bfcad`
- `docs/evidence/paper-parallel-closure-20270102/verification.json` — `e495acfb998bb1a4dc34c911b1796ff5b67a5b621af901b8651fac8999ee1fc0`
- `docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot` — `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`
- `ops/readiness/attestation.schema.json` — `37d574ea873e3b65210e539b2cb4a341398b5198ea5d825371b715251fde34b6`
- `ops/readiness/authority-contracts.json` — `bf34e6215195dac6e742d7af95ab40f386ec0cc685726e7f33d1039693eef34d`
- `ops/readiness/intake-scope.schema.json` — `b8acb13a95e3be796d6ba048a78a55b5570dcdb0c647397c8e5553b60d4cae7c`
- `ops/readiness/intake-time-proof.schema.json` — `138d5eee56b88fa3c7bbf6ef007624be955d314ccf83fcdf6ddc921d412f829d`
- `ops/readiness/requirements.json` — `b6fd4833ed09ba1db910817a5dd0bea71f3739fc2e6ca34615d2b3779a2c3aca`
- `ops/readiness/supplemental-authorities.json` — `e6e559546e29bebad48645ed582a3ec4507f0c9506be8624418a4e1de8fff6d6`
- `ops/readiness/target-observation.schema.json` — `15f9a706133f39dcc2bb24ec4b37c888d20dbd01370157e8a463566754fca060`
- `ops/readiness/target-submission.schema.json` — `99bfc2da105cfb6a32820ee3792ab6148969a1560769993bf53d43a7e2c8f2c8`
- `ops/readiness/trust-policy.schema.json` — `746328c8aa108b24b40cd0a6a77b9eb2c65e224d19acc1d9e1d508eee73f314f`

## visual-owner — owner

Request ID: `product-owner/visual-owner/owner`
Current status: BLOCKED_OWNER_DECISION
Affected gates: visual-owner
Acceptance: Record explicit owner visual disposition against reviewed build.
Action: Review the bound visual build and accessibility evidence and record the product owner's explicit visual disposition.
Required checks: See the scoped document contract
Required attachments: signed-disposition
Stop conditions: Stop on missing authorization, identity or hash mismatch, stale time, failed isolation, unsafe rollback, unverified cleanup or any out-of-window observation. Preserve evidence; do not retry an uncertain mutation.

Verified baseline references:
- `docs/WP11_VISUAL_EVIDENCE.md` — `6be8dd734299556fc3b13725bb0e20e9ca0e6f3b133a82fafb2f75be03cf1403`
- `docs/closure/OD07_OWNER_APPROVAL_20261229.md` — `383c2027cc241bf593b51495a5c4b2fdbcd97289e9860c48bc762e4770454902`
- `docs/closure/PAPER_AUTHORITY_OPERATIONS_20270102.md` — `222d4724ad251867529a87ea22efa5730be906543e5dfe68ccb11240486bca94`
- `docs/closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md` — `cbe9e61cfb26dd1f6247215dbfba93c30c14c4b4d8a0ad568fbf4c2d3b6ead64`
- `docs/closure/SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md` — `8c36ce21cbcdee7701afc3c718f7c49fc0bc7ab1dd6c7c4ed3ba38012fbfbecf`
- `docs/closure/visual-review-current.json` — `300f6554741cd5f7773e5722c04ab9bcbd7cfcab7a52056ae97b1802f872914d`
- `docs/evidence/paper-final-20261218/manifest.json` — `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`
- `docs/evidence/paper-final-20270102/regression-run.json` — `e0bd29659bd4049d0524e0db6846a8f490a83d6c66c1f4765bfaeabd18b007f5`
- `docs/evidence/paper-final-20270102/regression.log` — `62eedfc5c7c655d361bd8fa36841d032011cd033432ecbd24d42597e0f94a6a9`
- `docs/evidence/paper-parallel-closure-20270102/gate-ledger.json` — `203d626a7ef9947440dd34152501c9f8df50d7dc2b331bec44fbb46be899b92e`
- `docs/evidence/paper-parallel-closure-20270102/historical-custody-audit.json` — `0888a9f4587f25b55bf9a8ffcaab89d4ad1ee550d6647b6e08ccb105d2585c6e`
- `docs/evidence/paper-parallel-closure-20270102/sha256-manifest.json` — `3a69aa0ab54e100758188e52b7c230d6cca9b602099db2af9385f4c2386bfcad`
- `docs/evidence/paper-parallel-closure-20270102/verification.json` — `e495acfb998bb1a4dc34c911b1796ff5b67a5b621af901b8651fac8999ee1fc0`
- `docs/evidence/paper-provenance-20270101/PaperProjectPersistencePostgresIntegrationTest.java.snapshot` — `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`
- `ops/readiness/attestation.schema.json` — `37d574ea873e3b65210e539b2cb4a341398b5198ea5d825371b715251fde34b6`
- `ops/readiness/authority-contracts.json` — `bf34e6215195dac6e742d7af95ab40f386ec0cc685726e7f33d1039693eef34d`
- `ops/readiness/intake-scope.schema.json` — `b8acb13a95e3be796d6ba048a78a55b5570dcdb0c647397c8e5553b60d4cae7c`
- `ops/readiness/intake-time-proof.schema.json` — `138d5eee56b88fa3c7bbf6ef007624be955d314ccf83fcdf6ddc921d412f829d`
- `ops/readiness/requirements.json` — `b6fd4833ed09ba1db910817a5dd0bea71f3739fc2e6ca34615d2b3779a2c3aca`
- `ops/readiness/supplemental-authorities.json` — `e6e559546e29bebad48645ed582a3ec4507f0c9506be8624418a4e1de8fff6d6`
- `ops/readiness/target-observation.schema.json` — `15f9a706133f39dcc2bb24ec4b37c888d20dbd01370157e8a463566754fca060`
- `ops/readiness/target-submission.schema.json` — `99bfc2da105cfb6a32820ee3792ab6148969a1560769993bf53d43a7e2c8f2c8`
- `ops/readiness/trust-policy.schema.json` — `746328c8aa108b24b40cd0a6a77b9eb2c65e224d19acc1d9e1d508eee73f314f`
