# Security target evidence intake
## Gates-exhaustion campaign — 2026-12-18

The offline redacted-configuration validator now rejects unrestricted /0 proxy ranges and unexpected fields. Its synthetic suite passed 10/10. This is a metadata safeguard and does not establish deployed proxy sanitization, network restrictions, key custody or clock authority. The final full local regression passed 276/276 backend and 18/18 browser tests. OR-05 and OR-08 remain OPEN.

OR-05 and OR-08 remain OPEN. Local tests establish application behavior, including strict proxy address parsing, authenticated encryption and retained-key validation, owner-bound cursors, nonce uniqueness and trusted-clock fencing. They do not establish deployed network topology, key custody or clock authority. Do not place secrets, tokens, raw request data or key material in evidence.

## Required evidence

| Criterion ID | Authoritative source and procedure | Pass condition |
|---|---|---|
| proxy-peers | Export reviewed ingress and network configuration and compare immediate peer ranges with application configuration. | Exact approved peer CIDRs match; no broad fallback. |
| header-sanitization | In an authorized isolated target test, send spoofed and duplicate canonical headers through the edge and inspect redacted results. | Edge strips inbound copies and overwrites exactly one canonical address. |
| direct-access | Obtain network-policy configuration and authorized direct-path negative test results. | Untrusted clients cannot reach the application directly in proxy mode. |
| request-path | Trace the authorized edge-to-app route with redacted request correlation. | Observed immediate peer and routing match the reviewed boundary. |
| key-custody | Obtain secret-store access policy and deployment configuration attestation. | Separate authorized access and stable key IDs evidenced without disclosing keys. |
| key-rotation | Obtain authorized rotation and retirement exercise results. | New writes use active key; retained ciphertext decrypts with previous keys; unavailable keys fail closed. |
| cursor-key-custody | Obtain cursor key provider, nonce allocation and revocation exercise evidence. | Authorized key access, uniqueness and fail-closed revocation verified for the target. |
| clock-authority | Obtain approved clock provisioning and fencing evidence, including restart and unavailable-authority checks. | Trusted lineage and monotonic fence verified; unavailable authority fails closed. Production remains fenced absent separate authorization. |

Each source must identify environment, procedure, observation time, reviewer and evidence location. Follow the existing controlled intake procedure. Target operations require separate authorization; this document grants none.

## Offline submission validation

Run ` .\ops\security\Test-TargetSecurityEvidence.ps1 -ManifestPath <redacted-manifest.json>` from the repository root. The manifest has `schemaVersion: 1`, `environmentId`, and a `criteria` array. Each entry contains `id`, `result` (PASS), `source`, `procedure`, `observedAt` (ISO timestamp with offset), `file` (a sibling redacted txt/json/pdf filename), and `sha256`. Include all eight IDs above once. Store the manifest and redacted files together in the authorized evidence location outside the repository. Do not upload secrets.

Exit 0 means the submission is structurally complete and file hashes match. Exit 1 means reject the submission and investigate. The validator makes no network requests and changes no deployment settings. It cannot establish authenticity, freshness, actual target behavior or owner approval. Review the original evidence and provenance separately; missing or contradictory evidence leaves the gate open. Run synthetic checks with `.\ops\security\Test-TargetSecurityEvidence.Tests.ps1`.

## Redacted configuration declaration check

Run `.\ops\security\Test-RedactedSecurityConfiguration.ps1 -Path <redacted-config.json>`. Supply schemaVersion 1, environmentId, observedAt, proxy (enabled, cidrs array, header, stripAndOverwrite, directAccessBlocked), keys (csrf, outbox, cursor), and clock (state FENCED or PROVISIONED). Each key domain has activeId, decryptOnlyIds and retainedIds arrays. Cursor also has activeCreatedAt and previousDecryptUntil (one timestamp per decrypt-only ID, in matching order). A PROVISIONED clock declaration requires nonzero lineageId and authorityEpoch UUIDs. The synthetic test constructs a complete example without key material.

The check validates IP literal/CIDR syntax, canonical proxy header, declared sanitization and direct-access restriction, key-ID uniqueness and retained-ID availability, cursor key age under 90 days and previous-key window up to 15 minutes, and clock identifier shape. These bounds come from the configured cursor provider and claim lifetime. The offline checker additionally rejects /0 ranges and unknown fields to reduce accidental broad-trust and secret submission risk. Declared time is untrusted and does not substitute for database time. This is a metadata check, not a substitute for startup validation, actual key comparison, network tests, clock fencing or authorization. A FENCED declaration can pass structural validation and remains fenced. Never supply keys, credentials or token values.

Run `.\ops\security\Test-RedactedSecurityConfiguration.Tests.ps1` for synthetic positive and negative scenarios. Exit 1 indicates an inconsistent declaration. Investigate discrepancies against the actual reviewed deployment configuration without disclosing secrets.

The 2026-12-18 synthetic validator suites passed 5 target-submission and 8 redacted-configuration scenarios. Their success establishes structural checks only. No actual target manifest, network path, key custody, revocation or clock authority was supplied or verified.
