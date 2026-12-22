#!/usr/bin/env bash
# Scan a locally built image without giving the scanner the Docker socket.
set -euo pipefail
image="${1:?Provide the local image tag}"
scratch="$(mktemp -d)"
trap 'rm -rf -- "$scratch"' EXIT
scanner="ghcr.io/aquasecurity/trivy@sha256:7228e304ae0f610a1fad937baa463598cadac0c2ac4027cc68f3a8b997115689"
image_id="$(docker image inspect "$image" --format '{{.Id}}')"
printf 'Local image ID %s\n' "$image_id"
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
scan_status=0
python3 - "$scratch/sbom.json" "$scratch/findings.json" <<'PYTHON' || scan_status=$?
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
if [[ -n "${MAKERVERSE_IMAGE_EVIDENCE:-}" ]]; then
  container=""
  cleanup_container() {
    local cleanup_status=0
    if [[ -n "$container" ]]; then docker rm "$container" >/dev/null || cleanup_status=$?; fi
    rm -rf -- "$scratch" || cleanup_status=$?
    return "$cleanup_status"
  }
  trap cleanup_container EXIT
  evidence_status=0
  scanner_info="$(docker run --rm --read-only --cap-drop ALL --security-opt no-new-privileges "$scanner" --version)" || evidence_status=$?
  scanner_version="$(printf '%s\n' "$scanner_info" | sed -n 's/^Version: \([0-9][0-9.]*\)$/\1/p' | head -n 1)"
  if [[ "$evidence_status" == 0 ]]; then
    container="$(docker create "$image")" || evidence_status=$?
  fi
  if [[ "$evidence_status" == 0 ]]; then
    docker cp "$container:/app/app.jar" "$scratch/app.jar" || evidence_status=$?
  fi
  if [[ "$evidence_status" == 0 ]]; then
    python3 ops/ci/security_evidence.py "$scratch/sbom.json" "$scratch/findings.json" \
      "$scratch/cache" "$image_id" "$scanner_version" "$scratch/app.jar" "$MAKERVERSE_IMAGE_EVIDENCE" || evidence_status=$?
  fi
  if [[ "$evidence_status" != 0 ]]; then
    echo "Sanitized image evidence collection failed." >&2
    if [[ "$scan_status" == 0 ]]; then scan_status=$evidence_status; fi
  fi
  trap - EXIT
  if ! cleanup_container; then
    echo "Image evidence cleanup failed." >&2
    if [[ "$scan_status" == 0 ]]; then scan_status=1; fi
  fi
fi
exit "$scan_status"
