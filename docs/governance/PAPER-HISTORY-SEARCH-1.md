# Historical Paper artifact search

Source commit: `839508b50ec25b72b2a6c9731ce8e4c8a5498020`. Expected SHA-256: `3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65`.
The original manifest records the hash for `backend/src/test/java/com/makerverse/platform/projects/PaperProjectPersistencePostgresIntegrationTest.java`.
Manifest SHA-256: `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`.

**Result: NO AUTHENTIC MATCH FOUND.**
The machine-readable results list named candidates and their actual hashes, retrieval
methods, and source identifiers. A matching filename does not establish authenticity.
Original local files and Git objects were preserved. Downloaded archives were hashed
without retaining their contents.

## Coverage

- Shared local Git object database and full GitHub mirror, including unreachable and
  alternate objects. Blob counts and ref counts are in `local-git-search.json`.
  `git fsck --full --no-reflogs --unreachable` completed successfully.
- GitHub archive results: {"artifact:searched": 354, "workflow-log:searched": 435, "repository-archive:searched": 102}.
- PR bodies, issue comments, review comments and reviews were inspected across
  50 PRs. Recognized attachment links found: 0.
- Local file and archive results: {"searched": 168, "partial-size-limit": 4}. Four OCI
  archives received a separate layer-member search without extraction.
- 22705 local custody/document files examined, with
  59 distinct documents containing the hash.

## Limits and policy

- Generated dependency/build directories, Git internals, symlinks and junctions excluded.
- Outside repository, archives require a Makerverse/Paper/custody path match.
- Archives over 512 MiB, members over 64 MiB, nested archives, and unsupported formats are not fully searched.
- OCI layer members searched separately. Nested JAR contents were not expanded.
- PR attachment search covers recognized GitHub attachment URL forms in PR bodies, issue comments, review comments and reviews.
- GitHub archive search hashes top-level ZIP members; deleted or inaccessible artifacts outside provider retention cannot be recovered by this account.

Historical evidence was inspected as custody information. It cannot satisfy the
current gate without the original bytes. The original evaluator has no formal
exception or rebaseline for this provenance gate. A policy owner would have to
authorize a reviewed policy amendment. No amendment or gate override was made.
Evidence file hashes are in `historical-paper-search-results.json`.
