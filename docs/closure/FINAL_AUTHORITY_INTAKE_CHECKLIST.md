# Final authority intake and operator checklist

Production remains NO_GO. Paper remains in V1 with protected runtime disabled.
This checklist grants no authority to execute hosted operations. The intake tool
performs no hosted operations.

## Receive and verify

1. The security owner independently verifies the public policy, signer keys,
   gate scopes and managed fingerprint using the [managed trust procedure](MANAGED_TRUST_AND_TARGET_AUTHORIZATION.md).
   The evidence submitter must not control the host, pin or receipt store.
2. Obtain signed authority records, each with an intakeScope reference to
   a SHA-256-bound document conforming to ops/readiness/intake-scope.schema.json.
   The signer supplies a unique nonce. The signed record binds the scope,
   evidence, source and registry. Require actual environment, source commit,
   image digest and time window from the deployment authority. Unsigned
   templates are not approvals.
3. Stage sanitized evidence at repository-relative paths in a protected
   review checkout. The policy lists the signed records and public keys.
   Target records also require separately signed execution authorization and
   typed target submission. The intake evidence file contains only signed
   authority records. Evaluate local and derived records separately. The
   candidate source must match the checkout.
4. Use a durable operator-controlled receipt database outside the checkout.
   Protect its directory and backups against submitter writes. Independently
   retain the last accepted journal head outside that directory. Supply 64
   zeroes only for a genuinely new journal. Never reset the head to retry.
   Legacy receipt-only stores require independent reconciliation.
5. Supply a new output path, current baseline evidence and independently
   verified candidate values. The command emits a random challenge and waits
   for the independent time authority to place its signed proof at the given
   path. Press Enter only after the proof is available, within 120 seconds.
   The authority signs the challenge, candidate and a UTC uncertainty interval
   of at most two seconds. There is no local-clock fallback.

   ```text
   python -B ops/readiness/intake_authority.py --trust-policy <public-policy> --trust-sha256 <independent-pin> --evidence <submitted-evidence> --baseline-evidence <current-baseline> --time-proof <signed-time-proof> --environment-id <verified-environment> --source-commit <verified-commit> --image-digest <verified-image-digest> --receipt-db <protected-local-db> --journal-head <independently-retained-head> --output <new-report>
   ```

6. Review the report and journal. VERIFIED_FOR_INTAKE means the records
   validated, not that operations are authorized or dependencies passed.
   Direct transitions identify the submitted receipt. Dependency transitions
   identify their causal receipts and remain distinct from direct approvals.
   Store the new head independently before another intake. The journal commits
   receipts, transitions and the time watermark together. Hash chaining detects
   alteration relative to the independently retained head, including truncation.
   A privileged rewrite cannot be detected using the rewritten database alone.

   ```text
   python -B ops/readiness/receipt_journal.py --database <protected-local-db>
   python -B ops/readiness/authority_contracts.py
   python -B -m unittest discover -s ops/readiness -p "test_*.py"
   ```

   An output failure after receipt creation requires operator review of the
   journal before recovery. Keep original signed records immutable. Evaluate
   the complete reviewed evidence set separately with evaluate.py. The
   evaluator is a read-only preview and does not grant execution authority.

## Receipt and authority contract

The exact gate, signer roles, required checks and supplemental gate mappings
are enumerated in [authority-contracts.json](../../ops/readiness/authority-contracts.json).
A policy key must independently bind keyId, authorityIdentity, RSA modulusHex,
exponent 65537, kinds, gates and roles. The security administrator installs the
managed policy fingerprint under the protected operating-system procedure.
The submitter cannot install or choose the pin. No fingerprint is supplied here.

Each normal signed record requires id, gate, kind, status, decision,
sourceIdentity, registrySha256, verifiedAt, expiresAt, environmentKind set to
target, environmentId, authorityReference, authorityIdentity, keyId, signature,
evidence and intakeScope. Authorization records also require authorizedAction.
Target observations require authorizationReference to a separately signed
same-gate authorization from a different authority and key. Evidence and
intakeScope are repository-relative path and lowercase SHA-256 pairs.
The [scope schema](../../ops/readiness/intake-scope.schema.json) binds source,
commit, image, registry, environment, nonce and window. Signatures use
RSASSA-PKCS1-v1_5 with SHA-256, Base64 encoded, over UTF-8 compact sorted JSON
with the signature field omitted. Duplicate JSON fields are rejected.

Owner decisions use signed-disposition evidence. Target evidence uses the
typed target submission and all contract checks. Paper history requires
original custodian evidence or a product-owner exception with rationale, risk
and compensating controls. A matching source hash alone is insufficient.
Supplemental evidence uses schemaVersion 1, gate, kind, scopeSha256,
authorizationReference and checks. Each check has name, observedAt, path,
sha256 and result PASS. Supplemental records do not directly close gates.
Clock provisioning requires separate lineage approval and custodian authority.
Mailjet delivery requires separate controlled-recipient authorization.
The time authority supplies the [time proof](../../ops/readiness/intake-time-proof.schema.json)
with its own independently pinned role and key. It cannot sign the submitted
authority records in the same intake.

Reject missing pins, untrusted roles, invalid signatures, altered or missing
artifacts, scope or candidate mismatches, stale or premature records, expired
windows, duplicate nonces, replayed receipts, changed checkpoints and uncertain
time. A rejected transaction leaves no partial receipts or transitions.
No receipt enables hosted writes, clock initialization, Paper or deployment.

## Database execution order after separate authorization

1. The database custodian verifies the protected recovery point, isolated
   restore result, project identity, V21 and rollback plan. Capture recovery
   evidence.
2. Obtain separate acceptance-only SSL enforcement authorization, including
   disconnection window and stop conditions. The custodian changes the setting
   only under that authorization. Verify client certificate and hostname,
   runtime-role PostgreSQL TLS and reconnection. Zero sessions is inconclusive.
3. Obtain clock authority approval for lineage, epoch and transition. Obtain
   separate database-custodian authorization for the single-use guarded SQL.
   Verify pristine FENCED state, primary, session affinity, recovery and
   fencing before initialization. A committed transition cannot be reversed
   with a transaction rollback.
4. Verify clock advancement and fail-closed fencing after authorized
   initialization. Obtain scoped acceptance write authorization before
   Book/Brick two-account save, reopen, revision, restore, export and
   isolation checks. Stop on identity, TLS, clock or recovery mismatch.

Use [the TLS procedure](TLS_TRUST_FINALIZATION_20270102.md) and
[the guarded execution pack](ACCEPTANCE_EXECUTION_PACK_20270101.md).
No hosted writes or setting changes are authorized by this checklist.

## Acceptance availability

Read-only browser checks observed Render loading HTTP 503 and later HTTP 200
with a ready response at the health endpoint. This demonstrates recovery at
that moment. The sampled application logs did not establish a current root
cause. No Render configuration or deployment was changed.

## Target and Paper decisions

- OR-05 requires key-custodian authority, signed key status, custody,
  revocation, rotation and failure observations for the running candidate.
- OR-08 requires deployment/security-owner authorization and bounded
  ingress, direct-access, cancellation, saturation, recovery and resource
  observations against all ten approved OD-07 values.
- Paper history requires either a custodian-signed original execution
  association with the original evidence attached, or a product-owner-signed
  formal exception. Include the pinned snapshot, disposition, and the
  structured custody statement plus original bytes, or structured exception.
  The exception must state rationale, risk and compensating controls. Resolve
  the registry discrepancy explicitly. Matching Git bytes alone are insufficient.
- OD-PAPER-05 disposition follows provenance. Separate Paper activation
  authorization also requires target security, clock, recovery, deployment,
  migration, rollback and resource evidence. No activation occurs at intake.
- WP11 requires a build-bound visual owner decision. WP12 requires target
  measurements and the owner's scoped limit disposition. WP14 requires separate
  shared-assistance and shared-workflow scope decisions and subsequent
  implementation verification. Production release requires separate authority.

## Supplemental records

The 23 historical requests include operations outside the 43-gate graph.
Their old source and registry bindings are historical. Obtain fresh scoped
records for the current candidate. The mapping in
ops/readiness/supplemental-authorities.json identifies the affected gates
and required check names. It also separates clock lineage approval from
database-custodian provisioning authorization. Derived resource-policy
comparison is not an independent signed gate.

A supplemental record has one signed evidence reference to a JSON document
with schemaVersion 1, gate, kind, scopeSha256, authorizationReference and
checks. Each check contains name, observedAt, path, sha256 and result PASS.
The named files must contain genuine independently reviewed evidence.
Target records require a separate signed authorization for the same
operation and window. Clock lineage evidence contains lineage, epoch,
transition and authorityReference. The provisioning record references the
lineage approval by record ID and SHA-256. These records do not grant
permission to run an operation on their own.

## Gate dependency map

The following direct dependencies are generated from the current
ops/readiness/requirements.json. The evaluator propagates unsatisfied
dependencies. Local gates use local evidence; owner and target gates require
the corresponding independent signed record and evidence.

| Gate | Kind | Direct dependencies |
| --- | --- | --- |
| paper-four-families-dimensions-and-topology | local | â€” |
| paper-cuts-folds-labels-and-instructions | local | â€” |
| paper-sheet-fit-and-estimates | local | â€” |
| paper-pdf-and-svg-zip | local | â€” |
| paper-save-and-canonical-identity | local | â€” |
| paper-persistence-and-security | local | â€” |
| book-sizes-page-counts-and-signatures | local | â€” |
| book-binding-cover-and-fit | local | â€” |
| book-saved-revision-and-exports | local | â€” |
| brick-catalogue-placements-and-connection-rules | local | â€” |
| brick-inventory-instructions-and-preview | local | â€” |
| brick-saved-identity-history-and-exports | local | â€” |
| registration-verification-and-reset | local | â€” |
| password-csrf-and-authorization | local | â€” |
| cursor-and-key-lifecycle | local | â€” |
| proxy-trust-and-secret-redaction | local | â€” |
| project-revisions-and-recovery | local | â€” |
| schema-and-recovery | local | â€” |
| responsive-and-accessible-workflows | local | â€” |
| limits-and-load | local | â€” |
| evidence-and-release | local | â€” |
| visual-owner | owner | responsive-and-accessible-workflows |
| resource-target | target | limits-and-load |
| od07-owner | owner | resource-target |
| cursor-target | target | â€” |
| proxy-target | target | â€” |
| security-target | target | â€” |
| clock-target | target | â€” |
| recovery-target | target | â€” |
| paper-owner | owner | paper-four-families-dimensions-and-topology, paper-cuts-folds-labels-and-instructions, paper-sheet-fit-and-estimates, paper-pdf-and-svg-zip, paper-save-and-canonical-identity, paper-persistence-and-security, paper-history |
| paper-activation | authorization | paper-owner, cursor-target, security-target, proxy-target, clock-target, recovery-target, deployment-configuration, migration-target, rollback-target, resource-policy-comparison |
| shared-assistance | authorization | â€” |
| shared-workflow | authorization | â€” |
| paper-history | provenance | â€” |
| legacy-data | applicability | â€” |
| release | authorization | paper-four-families-dimensions-and-topology, paper-cuts-folds-labels-and-instructions, paper-sheet-fit-and-estimates, paper-pdf-and-svg-zip, paper-save-and-canonical-identity, paper-persistence-and-security, book-sizes-page-counts-and-signatures, book-binding-cover-and-fit, book-saved-revision-and-exports, brick-catalogue-placements-and-connection-rules, brick-inventory-instructions-and-preview, brick-saved-identity-history-and-exports, registration-verification-and-reset, password-csrf-and-authorization, cursor-and-key-lifecycle, proxy-trust-and-secret-redaction, project-revisions-and-recovery, schema-and-recovery, responsive-and-accessible-workflows, limits-and-load, evidence-and-release, visual-owner, od07-owner, cursor-target, proxy-target, security-target, clock-target, recovery-target, paper-activation, shared-assistance, shared-workflow, paper-history, legacy-data, paper-runtime, shared-assistance-implementation, shared-workflow-implementation, deployment-configuration, migration-target, rollback-target, resource-policy-comparison |
| paper-runtime | local | paper-activation |
| shared-assistance-implementation | local | shared-assistance |
| shared-workflow-implementation | local | shared-workflow |
| deployment-configuration | target | schema-and-recovery |
| migration-target | target | schema-and-recovery |
| rollback-target | target | schema-and-recovery |
| resource-policy-comparison | resource-policy | resource-target, od07-owner |

Registry changes require regeneration of this table and a fresh registry binding.
