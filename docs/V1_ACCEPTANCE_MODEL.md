# V1 acceptance model

## AI-only solo-user assessment

The [AI-only reassessment](AI_ONLY_ACCEPTANCE_REASSESSMENT.md) defines the current local assessment. It replaces subjective visual sign-off with verified automated evidence and evaluates Paper readiness from its technical criteria. The [completion matrix](V1_AI_ONLY_FINAL_COMPLETION_MATRIX.md) preserves each previous disposition alongside the new one.

The original registry and sealed evaluations remain historical records. Run the [AI-only verification procedure](AI_ONLY_TEST_STRATEGY.md) for the current assessment. Production authorization, environment evidence, scoped feature decisions and Paper activation remain separate. No communication tracking or external reviewer appointment is required.

The [owner decisions](OWNER_DECISIONS.md) and [release criteria](RELEASE_CRITERIA.md) govern scope. AI-only acceptance removes participant observation as a V1 prerequisite. It retains security, privacy, accessibility, integrity and operational requirements.

The registry in `ops/readiness/requirements.json` identifies gates, source requirements, test classes, browser tests, dependencies and closure requirements. Evidence records in `ops/readiness/evidence.json` bind local results to the pinned baseline. A new complete run can supply local evidence through `prepare_local_evidence.py`. The evaluator checks source identity, log hashes, test counts, required test names and timestamps. A local result cannot establish target or owner approval.

| Status | Meaning |
|---|---|
| PASS_LOCAL | Applicable local evidence passed |
| PASS_TARGET | An authenticated target attestation passed |
| PASS_OWNER_APPROVED | A scoped, attributable owner decision or authorization passed |
| IMPLEMENTED_UNVERIFIED | Implementation exists without accepted evidence |
| BLOCKED_EXTERNAL_EVIDENCE | Target evidence remains missing |
| BLOCKED_OWNER_DECISION | Owner disposition remains missing |
| NOT_AUTHORIZED | Separate authorization remains missing |
| NOT_SATISFIED | Required implementation or dependency is unsatisfied |
| NOT_APPLICABLE | A pinned owner scope decision excludes the requirement |
| FAILED | Supplied evidence failed validation |

Dependencies must pass before a successful gate becomes effective. Missing evidence retains the gate's blocked status. Invalid evidence fails closed. The historical Paper hash remains unresolved until a genuine matching snapshot is supplied. The original records remain unchanged.

## Authority intake

Target and owner attestations require an independently obtained trust-policy SHA-256. Supply `--trust-policy <path> --trust-sha256 <digest>` to the evaluator. Policy version 2 contains `schemaVersion`, `records` and `keys`. Records identify repository-relative paths and SHA-256 values. Each key binds a public RSA modulus, exponent 65537, key ID, authority identity and allowed kinds and gates. Each referenced attestation binds its ID, gate, kind, status, source identity, canonical registry SHA-256, verification time, authority reference, decision and exact evidence references. The registry digest is calculated by `registry_identity` using sorted, compact UTF-8 JSON. Target records also identify the target environment and a VERIFIED decision. Owner and authorization records require APPROVED. Optional expiry is enforced. Each record requires a key ID and an RSA PKCS#1 v1.5 SHA-256 signature over sorted compact UTF-8 JSON excluding the signature field. The key must be scoped to the record authority, kind and gate. Authorization records also bind the exact authorized action.

The authority must establish the policy digest through a controlled channel and verify the underlying observations and identity. Hashes alone establish integrity, not authenticity. No production policy or approval is bundled. Do not create an approval by generating a policy and its digest locally. Follow the controlled handoffs and retain redacted evidence only.

Target attestations require an execution authorization reference and expiry. The first evidence artifact is a gate-specific target submission. Its hashed observations bind the environment, source, authorization, time and underlying redacted evidence. The evaluator checks the required gate inventory, cleanup and applicable security, resource, recovery, migration or configuration submissions. See the [external closure package](V1_EXTERNAL_CLOSURE_PACKAGE.md) for intake procedures.

## Human-dependent requirements

| Requirement | Treatment |
|---|---|
| Visual layout and accessibility | Objective browser assertions and capture integrity are locally reproducible. Subjective WP11 disposition remains with the owner. |
| Resource policy | Measurements are reproducible. Representative target workload and OD-07 disposition remain required. |
| Security and recovery | Local tests cover software behavior. Target topology, custody, clock authority and recovery exercises require authorized observations. |
| Paper readiness and activation | Private digital verification is reproducible. OD-PAPER-05 and separate activation authorization remain required. |
| Shared assistance and workflow | Scoped authorization and subsequent implementation verification remain required. |
| Historical provenance | Search available artifacts and verify the original digest. Retain the limitation if no authentic snapshot exists. |
| Release | An explicit separate owner authorization is indispensable. |
| Participant observation | The existing AI-only owner decision removes this prerequisite. Physical performance remains unverified. |
