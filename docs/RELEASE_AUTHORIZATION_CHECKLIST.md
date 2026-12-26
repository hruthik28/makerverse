# Release authorization checklist

**Current decision — NO_GO.** This checklist is preparation only.
The [43-gate matrix](FINAL_GATE_MATRIX.json) records the original and
supplemental dispositions. The original evaluator is authoritative.

- [ ] Verify exact source commit, immutable image digest, environment and
  configuration identity. Refresh hosted CI and Dependency Review evidence
  within the existing freshness window.
- [ ] Confirm all applicable local requirements and the original
  evidence-and-release gate. Supplemental local integrity does not grant
  release authorization.
- [ ] Obtain OD-07 target measurements, numerical approval and authenticated
  resource comparison for the same environment.
- [ ] Obtain OR-05 security and key custody, clock lineage and OR-08 ingress
  evidence from independent authorized reviewers.
- [ ] Obtain deployment configuration, migration, backup, restore, rollback,
  monitoring and recovery evidence with approved objectives and owners.
- [ ] Resolve the Paper historical custody discrepancy or retain its blocked
  disposition. Obtain OD-PAPER-05 and separate bounded activation approval
  before any gated implementation.
- [ ] Obtain separate shared assistance and workflow decisions and verify
  only authorized implementations.
- [ ] Obtain manual accessibility evidence and the accountable visual
  disposition for the exact build. Automated checks do not close manual work.
- [ ] Record hosting, operational ownership, cost, residency and recovery
  decisions. Verify the applicable signed evidence and trust policy.
- [ ] Run the original evaluator and review all 43 gates. Resolve every
  mandatory blocker and record any applicable scope decision through the
  governing process.
- [ ] Obtain separate explicit release authorization from the accountable
  owner for the exact artifact, environment and time window.
- [ ] Only after separate authorization, follow the protected deployment and
  smoke-test procedures with an incident owner and rollback authority.

The last two actions remain unapproved. No target contact, provisioning,
deployment, Paper activation or production secret configuration was performed.
See [external evidence](REMAINING_EXTERNAL_EVIDENCE.md) and
[owner decisions](OWNER_DECISIONS_REQUIRED.md).
