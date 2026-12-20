# WP11 owner review

Use [visual-review.json](visual-review.json) as the item index. Each row identifies the evidence, SHA-256, expected behavior, scope, viewport and a pending disposition. The archive rows refer to historical source identities. The three current Brick caption captures show the corrected sample only. Workflow rows refer to test source and the campaign regression record.

For each item, review the applicable MVR-VIS-02 intent and record its ID, source identity, reviewer, review time, viewport, disposition and any corrections in the controlled owner record. Use the existing owner disposition process. A pending item supplies no approval. For rejected items record the observed issue and affected state. For missing evidence record the gap and required capture.

Historical matrix metadata has 60 malformed viewport fields. The review index derives their viewport from the capture filename and the test configuration. Other historical captures may lack viewport metadata. Full-page screenshot height may exceed the viewport height. Historical captures do not attest the current build.

Coverage includes the Paper, Book and Brick prototype screens, authenticated selected states, current Brick sample caption and named browser workflows. General Paper runtime remains gated. Automated keyboard, focus, axe and overflow checks are partial evidence. They do not supply owner visual disposition or formal accessibility certification.

From the repository root run `python -B docs/closure/visual-verify.py` to check evidence references. The index can be regenerated using `python -B docs/closure/visual-build.py`. Regeneration resets this preparation index to pending. Keep owner decisions in the controlled record.
