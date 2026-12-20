# Release preflight

```powershell
python -B ops/readiness/evaluate.py --output .local/<new-preflight>
```

The evaluator returns 0 for READY_FOR_AUTHORIZED_RELEASE, 2 for BLOCKED and 1 for FAILED. It writes JSON and Markdown to a new directory. The default local evidence leaves release BLOCKED. This command performs no deployment.

Release depends on applicable studio, security, resource, recovery, configuration, integrity and authorization gates. Local regression establishes local verification only. Paper activation, shared workflows and release each require their own explicit authorization. The current registry marks unimplemented gated work unsatisfied. Completing an authorization alone does not implement that work.

For fresh local evidence use the full campaign or provide a generated local evidence file and its matching regression record. Supply independently pinned authority records only through the process in [the acceptance model](V1_ACCEPTANCE_MODEL.md). Each blocked result includes its closure requirement. Missing, stale, mismatched or malformed evidence fails closed.

Target security observations use the [security handoff](closure/SECURITY_TARGET_HANDOFF.md). Target recovery uses the [recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md). Resource evidence uses the [resource handoff](closure/resource.md). The corresponding offline validators check submission structure and hashes. They cannot establish the truth of an observation or grant authorization.

## Controlled authority

Version 2 trust policies require scoped public keys and signed attestations. An independently obtained policy digest and attributable authority identity are required. A local test, unsigned record, mismatched environment, expired authorization or incomplete cleanup cannot authorize release. The generated decision requests remain unapproved. See [external closure](V1_EXTERNAL_CLOSURE_PACKAGE.md).
