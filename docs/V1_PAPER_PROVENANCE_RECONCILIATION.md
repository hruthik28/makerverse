# Historical Paper provenance reconciliation

## Resolution review

The original manifest and historical difference record agree on the 64-character value. The registry, legacy search scripts and later handoffs use the 62-character value. The precise edit that introduced the omission is not recorded. The saved historical object-search report used the short value, so its negative result cannot verify the correct hash against those objects. No Git operation was performed in this review.

The incremental search found no matching newly created or modified bytes, with no reported read errors. Its timestamp filter can miss files whose timestamps were preserved. The earlier full local byte search remains the evidence for its own scope. The correct original artifact and its provenance remain missing. A reviewed metadata correction is required before the existing provenance validator can accept a genuine snapshot.

OD-PAPER-05 is independent of the historical hash gate in the evaluator’s readiness rule. Its six private criteria pass locally. Resource comparison, cursor and security target evidence remain outstanding. The separate Paper activation gate stays unauthorized.

## Finding

The original [Paper manifest](evidence/paper-final-20261218/manifest.json) records the following SHA-256 for `backend/src/test/java/com/makerverse/platform/projects/PaperProjectPersistencePostgresIntegrationTest.java`.

`3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`

The current registry and campaign attachment contain `3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65`, which has 62 hexadecimal characters. The original manifest and [historical difference record](evidence/acceptance-gates-20261219/paper-source-differences.json) agree on the 64-character value. This is a transcription discrepancy. The current evaluator cannot accept an authentic 64-character snapshot against the malformed registry value.

## Search and chronology

The final search hashed 8,439 local files and 963 archive members, including renamed members. It found no matching original bytes and reported no read errors. The current source hashes to `3ea286d269388dca487c4ba22e465ebf9cc4f7d93dc600830108db1991cda4bd`.

The original manifest SHA-256 is `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`. It was created at 2026-12-18T16:28:59.681338+00:00. Its sanctioned run records the command, start and end times and passing local Paper checks. The later manifest pins the original manifest. All four retained log hashes matched, and the recorded run times precede manifest creation. Its own scope says inspected source hashes were recorded after the run without container source attestation. Raw file SHA-256 matched 23 of 31 inspected source entries and differed for eight. This corroborates byte-level hashing without newline or encoding normalization. A matching hash would establish byte identity. Authenticity and association with the original run still require supporting provenance.

The search excludes credential files, Git internals, dependency directories and linked paths. Archive members larger than 16 MiB are skipped and listed in the search output. Nested archives are not recursively unpacked. No external source was accessed.

## Closure action

Retain the current `paper-history` disposition. Obtain authentic original bytes and provenance if available. Before evaluating them, reconcile the malformed registry value with the original manifest through an explicit, reviewed metadata correction and rebaseline affected automation and evidence. Preserve the historical manifests and failed records. Do not reconstruct bytes or amend the gate criterion to claim a match.

OD-PAPER-05 technical readiness remains blocked on resource comparison, cursor and security evidence. Paper runtime activation requires separate authorization after readiness.

## Source trace and scope

The original value comes from `inspectedSourceSha256` in the [2026-12-18 Paper manifest](evidence/paper-final-20261218/manifest.json). The [difference record](evidence/acceptance-gates-20261219/paper-source-differences.json) agrees. The short value appears in the [historical object-search record](evidence/external-closure-0e1da9ecdcda453ca6b740c22caaee02/git-object-search.json), its [search script](../ops/external-closure/search_git_objects.py), the [legacy file search](../ops/verification/search-paper-provenance.py) and the [current registry](../ops/readiness/requirements.json). The available records do not identify the edit that first omitted two characters.

SHA-256 of raw file bytes, with no text normalization, matches 23 of 31 current inspected files to the original manifest. Eight differ. The original manifest does not attest container source identity or record the original hashing command, so this corroborates the procedure without proving the original implementation. The current source cannot substitute for the missing original.

The incremental search covered 11 newly created or modified files and no new archives after the prior sealed campaign. It found no match or read errors. File timestamps can be preserved on copy, so this search cannot rule out newly introduced files with older timestamps. The prior full working-tree and archive search used the correct hash. The archived object-search result used the short hash. Correct-hash historical objects remain unverified under the current prohibition on Git operations.
