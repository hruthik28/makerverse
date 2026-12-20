# V1 AI-only final completion matrix

Source `source-set-sha256:5f8a6a15e91300b45668f8fd333bd83123565835105345b3fabb05e3c4f134fd`

[Sealed AI-only assessment](evidence/ai-only-assessment-44b49c23074d45e19f36681432090050/manifest.json) SHA-256 `36bc14c6dbd6b8eeed186d804d4bbb82e44ad47e17916acac8dffddf49bf1271`.

The previous column preserves the canonical legacy evaluation. The current column applies the [AI-only policy](../ops/ai-only/policy.json). Evidence and reasons are recorded in the assessment package.

## All 43 gates

| Gate | Previous | AI-only | Classification | Reason |
| --- | --- | --- | --- | --- |
| book-binding-cover-and-fit | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| book-saved-revision-and-exports | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| book-sizes-page-counts-and-signatures | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| brick-catalogue-placements-and-connection-rules | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| brick-inventory-instructions-and-preview | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| brick-saved-identity-history-and-exports | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | EXTERNAL_INFRASTRUCTURE_DEPENDENT | Trusted clock lineage and fencing require the selected authority and restart observations. |
| cursor-and-key-lifecycle | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | EXTERNAL_INFRASTRUCTURE_DEPENDENT | Actual managed key custody, rotation, revocation and trusted clock observations require the selected infrastructure. |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | EXTERNAL_INFRASTRUCTURE_DEPENDENT | The intended deployment, secret references, mail and dependency configuration require evidence from the selected infrastructure. |
| evidence-and-release | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| legacy-data | NOT_APPLICABLE | NOT_APPLICABLE | NOT_APPLICABLE | The recorded applicability decision excludes the external legacy dataset from V1. |
| limits-and-load | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | Migration compatibility and backup integrity must be observed in the intended isolated environment. |
| od07-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION | PRODUCT_OWNER_DECISION | Production numeric limits and their workflow consequences require the product owner's decision after representative measurements. |
| paper-activation | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED | Separate explicit bounded activation authorization is required after OD-PAPER-05. This request explicitly preserves the gate. |
| paper-cuts-folds-labels-and-instructions | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| paper-four-families-dimensions-and-topology | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| paper-history | NOT_SATISFIED | NOT_SATISFIED | IMPLEMENTED_UNVERIFIED | The historical seventh source hash lacks matching original bytes in the searched scope. Local source evolution cannot establish provenance. |
| paper-owner | BLOCKED_OWNER_DECISION | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | OD-PAPER-05 is a technical readiness assessment. Private and disposable checks pass, while resource, cursor and security evidence remain required. Activation remains separately authorized. |
| paper-pdf-and-svg-zip | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| paper-persistence-and-security | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| paper-runtime | NOT_SATISFIED | NOT_SATISFIED | NOT_AUTHORIZED | The ordinary Paper runtime is gated by readiness and separate activation authorization. |
| paper-save-and-canonical-identity | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| paper-sheet-fit-and-estimates | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| password-csrf-and-authorization | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| project-revisions-and-recovery | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | The actual ingress topology, direct-access denial and forwarded headers require an observed deployment. |
| proxy-trust-and-secret-redaction | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | Local restore checks cannot establish recovery objectives for the selected environment. |
| registration-verification-and-reset | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| release | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED | Production release requires the user's explicit authorization after applicable prerequisites. |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | Comparison requires authenticated representative measurements and separately approved numerical limits. |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | Local synthetic measurements cannot establish representative deployed capacity. |
| responsive-and-accessible-workflows | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | Rollback readiness, irreversible review and measured recovery require isolated environment evidence. |
| schema-and-recovery | PASS_LOCAL | PASS_LOCAL | AI_VERIFIABLE_LOCAL | Current-source canonical local evidence passed. |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT | Internal source review is permitted and recorded. Deployed security controls, key custody and configuration still require environment evidence. No independent human reviewer is required. |
| shared-assistance | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED | Shared means cross-studio template and suggestion behavior. Its scope and parameters still require an explicit product decision. |
| shared-assistance-implementation | NOT_SATISFIED | NOT_SATISFIED | NOT_AUTHORIZED | Implementation awaits the scoped shared-assistance decision. |
| shared-workflow | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED | Shared means cross-studio recovery and deletion. Scope and irreversible deletion policy require explicit authorization. |
| shared-workflow-implementation | NOT_SATISFIED | NOT_SATISFIED | NOT_AUTHORIZED | Implementation awaits the scoped shared-workflow decision. |
| visual-owner | BLOCKED_OWNER_DECISION | PASS_LOCAL | AI_VERIFIABLE_LOCAL | The solo product uses reproducible implemented-state visual, accessibility and responsive checks. Subjective owner sign-off is retired for this criterion. Missing states and physical-device experience remain unverified. |

## All 18 former requests

The current status describes the evidence or decision still needed. Communication tracking has been retired.

| Request | Previous | Current | Classification |
| --- | --- | --- | --- |
| clock-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | EXTERNAL_INFRASTRUCTURE_DEPENDENT |
| cursor-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | EXTERNAL_INFRASTRUCTURE_DEPENDENT |
| deployment-configuration | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | EXTERNAL_INFRASTRUCTURE_DEPENDENT |
| migration-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| od07-owner | BLOCKED_OWNER_DECISION | BLOCKED_OWNER_DECISION | PRODUCT_OWNER_DECISION |
| paper-activation | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED |
| paper-history | NOT_SATISFIED | NOT_SATISFIED | IMPLEMENTED_UNVERIFIED |
| paper-owner | BLOCKED_OWNER_DECISION | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| proxy-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| recovery-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| release | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED |
| resource-policy-comparison | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| resource-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| rollback-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| security-target | BLOCKED_EXTERNAL_EVIDENCE | BLOCKED_EXTERNAL_EVIDENCE | ENVIRONMENT_DEPENDENT |
| shared-assistance | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED |
| shared-workflow | NOT_AUTHORIZED | NOT_AUTHORIZED | NOT_AUTHORIZED |
| visual-owner | BLOCKED_OWNER_DECISION | PASS_LOCAL | AI_VERIFIABLE_LOCAL |
