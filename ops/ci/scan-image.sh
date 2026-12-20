#!/usr/bin/env bash
# Scan a locally built image without giving the scanner the Docker socket.
set -euo pipefail
image="${1:?Provide the local image tag}"
scratch="$(mktemp -d)"
trap 'rm -rf -- "$scratch"' EXIT
scanner="ghcr.io/aquasecurity/trivy@sha256:7228e304ae0f610a1fad937baa463598cadac0c2ac4027cc68f3a8b997115689"
docker image inspect "$image" --format 'Local image ID {{.Id}}'
docker save "$image" -o "$scratch/image.tar"
docker run --rm --read-only --user "$(id -u):$(id -g)" --cap-drop ALL --security-opt no-new-privileges \
  --tmpfs /tmp:rw,nosuid,nodev \
  --mount "type=bind,src=$scratch,dst=/scan" "$scanner" \
  --timeout 15m --cache-dir /scan/cache image --no-progress --input /scan/image.tar --scanners vuln \
  --severity HIGH,CRITICAL --exit-code 0 --format json --output /scan/findings.json
docker run --rm --read-only --user "$(id -u):$(id -g)" --cap-drop ALL --security-opt no-new-privileges \
  --tmpfs /tmp:rw,nosuid,nodev \
  --mount "type=bind,src=$scratch,dst=/scan" "$scanner" \
  --timeout 15m --cache-dir /scan/cache image --no-progress --input /scan/image.tar --scanners vuln \
  --skip-db-update --skip-java-db-update --format cyclonedx --output /scan/sbom.json
python3 - "$scratch/sbom.json" "$scratch/findings.json" <<'PYTHON'
import hashlib
import json
from pathlib import Path
import sys
sbom = Path(sys.argv[1]).read_bytes()
document = json.loads(sbom)
findings = json.loads(Path(sys.argv[2]).read_bytes())
if document.get("bomFormat") != "CycloneDX" or not document.get("components") or not findings.get("Results"):
    raise SystemExit("Incomplete image scan or SBOM.")
issues = [(v.get("VulnerabilityID", "unknown"), v.get("Severity", "UNKNOWN"))
          for result in findings["Results"] for v in result.get("Vulnerabilities", [])]
print("High or critical findings:", len(issues))
for advisory, severity in sorted(set(issues)):
    print(severity, advisory)
print("CycloneDX components:", len(document["components"]))
print("SBOM SHA256:", hashlib.sha256(sbom).hexdigest())
if issues:
    raise SystemExit("High or critical findings require remediation.")
PYTHON
