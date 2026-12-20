# V1 external closure watch

## Owner follow-up

Use the [follow-up tracker](V1_OWNER_FOLLOWUP_TRACKER.md) and [operations guide](V1_FOLLOWUP_OPERATIONS.md) to record authorized communications and validate submissions. The [drafts](V1_OWNER_COMMUNICATION_TEMPLATES.md) remain unsent. The tracker leaves formal gate decisions with the governing evaluator. The [verification record](V1_FOLLOWUP_VERIFICATION.md) links the fresh local watch.

The watch runs offline against the pinned canonical campaign and the existing 43-gate registry. It never connects to a target, runs migrations, deploys, releases or activates Paper. Each run creates a new timestamped directory. Retain its manifest digest through the controlled evidence channel.

## Run

```powershell
python -B ops/external-intake/closure_watch.py
python -B ops/external-intake/verify_watch.py <new-package-directory> --sha256 <independently-retained-manifest-digest>
```

Add `--verify-procedures` to run the focused offline validator tests. This requires Python and PowerShell 7.5 or newer. It does not run the application regression campaign. A blocked release is a valid report outcome. A verification error exits nonzero. Use `--output-root .local` for a private local run.

The canonical verifier checks the current workspace against a historical Paper search. If a new historical snapshot changes that search, the watch verifies the pinned canonical inventory and replays the historical gate evaluation at its recorded time. It records this distinction in the report and log. The historical evidence remains unchanged.

## Receive evidence

Only place approved, redacted material in the designated inboxes. Keep original sensitive evidence in controlled custody. Do not add private keys, credentials, raw personal information or recordings to the repository. Obtain the manifest digest, environment identity and execution authorization independently through the custodian. The watch discovers direct bundle directories in `docs/intake/submissions` and `.local/closure-intake`. It discovers manual accessibility bundles separately in `docs/intake/accessibility` and `.local/accessibility-intake`.

Create a repository-relative intake policy from the following structure. The policy digest must come from the independently authorized custodian. Values below are placeholders.

```json
{
  "schemaVersion": 1,
  "sourceIdentity": "<current-source-identity>",
  "submissions": [
    {
      "bundle": "docs/intake/submissions/<bundle-directory>",
      "manifestSha256": "<independently-obtained-sha256>",
      "environmentId": "<approved-environment-or-null>",
      "authorizationReference": "<approved-execution-reference-or-null>"
    }
  ],
  "accessibilitySubmissions": []
}
```

Use JSON null for non-target environment and authorization fields. For accessibility entries use the same four fields with the accessibility inbox path and required environment and authorization. Each gate bundle follows the [intake envelope](V1_EXTERNAL_INTAKE_HANDOFF.md). Historical Paper bundles also include a `custody-record` JSON with `sourceIdentity`, `authorityReference`, `historicalSha256` and `custodyReference`. A replacement references the earlier manifest hash and receipt time must be later. Keep both bundles available. Conflicting versions or duplicate IDs remain open for custodian resolution.

```powershell
python -B ops/external-intake/closure_watch.py --intake-policy <repo-relative-policy> --intake-policy-sha256 <independent-policy-digest> --trust-policy <repo-relative-trust-policy> --trust-sha256 <independent-trust-digest>
```

The [acceptance model](../V1_ACCEPTANCE_MODEL.md) defines the signed record and trust policy. The authority supplies the trusted public keys, scoped signed records and independently pinned policy. The watch verifies signatures through the governing evaluator's trust loader and evaluates only affected gates and dependents. Keep signed references at their original repository-relative redacted paths. Resource comparison requires the signed target and owner records to reference the exact resource manifest and approved limits paths. Copies of those signed records may accompany the comparison bundle.

Unpinned bundles remain discovered. Valid envelopes without verified authority remain staged unauthenticated. Invalid or conflicting bundles are rejected. A matching historical byte hash is reported separately as verified provenance. Manual accessibility records require a sealed inventory with `submission.json` from the [template](manual-accessibility-submission.template.json). They remain unauthenticated pending manual review and never change a formal gate. Record failures and incomplete scenarios. See the [manual protocol](MANUAL_ACCESSIBILITY_PROTOCOL.md).

The watch does not establish the truth of observations by itself. An authorized reviewer must verify the evidence and signer authority through the controlled process. A conditional or rejected owner decision remains open. The watch preserves originals and copies validated bundles into a new package. Retain all earlier packages and custody records.

## Owner decisions

The [unsigned decision drafts](decision-drafts-v1/) cover WP11 visual acceptance, OD-07 limits and OD-PAPER-05 readiness. Complete each criterion in the controlled authority system, record conditions and bind the final reviewed artifacts in a signed attestation. OD-07 requires authenticated target measurements and approved numerical limits for the same environment. Paper readiness grants no runtime activation. Obtain a separate scoped authorization for activation after its prerequisites.

## Collection readiness

Use the [target collection procedures](V1_TARGET_COLLECTION_PROCEDURES.md), [criterion matrix](V1_CRITERION_VALIDATION_MATRIX.md) and [operator checklist](V1_TARGET_INTAKE_CHECKLIST.md). The local checks exercise validators using synthetic fixtures. Target access and execution require separate authorization. No target was contacted for this campaign.
