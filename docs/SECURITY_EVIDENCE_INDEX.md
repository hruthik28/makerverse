# Security evidence index

This index separates local checks, hosted CI and target evidence. Production security acceptance remains open.

| Evidence | Scope and limitation |
| --- | --- |
| [Baseline main CI](https://github.com/hruthik28/makerverse/actions/runs/50967622337) | Successful checks for `44282afd6c7ffeead2de5d320192002d5e66b74a`. This predates the campaign fixes. |
| [Local verification](readiness-campaign/verification.json) | Current campaign source checks, including the OSV inventory and npm audit. Local scanner results apply at scan time. |
| [Candidate evidence binding](../ops/ci/candidate_evidence.py) | Validates image identity, revision, successful scan and SBOM hash before publication. Candidate publication remains separately gated. |
| [Image scanner](../ops/ci/scan-image.sh) | Hosted packaged CI scans the built image and uploads sanitized metadata for seven days. Inspect the exact run and retained artifact before relying on it. |
| [Target security handoff](closure/SECURITY_TARGET_HANDOFF.md) | Open ingress, key custody, rotation, clock authority and target security behavior evidence. Local keys and synthetic tests cannot establish target custody. |

The scanner metadata includes the image ID, SBOM digest, scanner version, available database metadata and findings. Raw reports and secret material are excluded. A candidate digest and target attestation require a separately authorized candidate publication and target operation. No such operation occurred here.
