"""Check all locked npm and resolved Maven packages against OSV locally orchestrated."""
import json
import os
from pathlib import Path
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[2]


def inventory(root):
    lock = json.loads((root / "frontend/package-lock.json").read_text(encoding="utf-8"))
    if lock.get("lockfileVersion") != 3 or not lock.get("packages"):
        raise ValueError("Expected npm lockfile version 3 with packages.")
    packages = set()
    for path, entry in lock["packages"].items():
        if not path:
            continue
        if entry.get("link") or not entry.get("version"):
            raise ValueError("Unsupported linked or unversioned npm dependency.")
        resolved = urllib.parse.urlsplit(entry.get("resolved", ""))
        if resolved.scheme != "https" or resolved.hostname != "registry.npmjs.org":
            raise ValueError("Only public npm registry dependencies may be queried.")
        name = entry.get("name") or path.rsplit("node_modules/", 1)[-1]
        packages.add(("npm", name, entry["version"]))

    lines = (root / "backend/target/ci-dependencies.txt").read_text(encoding="utf-8").splitlines()
    maven = set()
    for line in lines:
        line = line.strip().split(" -- ", 1)[0]
        parts = line.split(":")
        if len(parts) not in (5, 6) or parts[-1] not in {"compile", "runtime", "test", "provided", "system"}:
            continue
        group, artifact = parts[:2]
        version = parts[-2]
        if not all(re.fullmatch(r"[A-Za-z0-9_.+\-]+", value) for value in (group, artifact, version)):
            raise ValueError("Unsupported Maven coordinate.")
        maven.add(("Maven", group + ":" + artifact, version))
    if not packages or not maven:
        raise ValueError("Dependency inventories must both be nonempty.")
    return sorted(packages | maven)


def query(items):
    payload = {"queries": [{"package": {"ecosystem": eco, "name": name}, "version": version}
                           for eco, name, version in items]}
    request = urllib.request.Request("https://api.osv.dev/v1/querybatch",
                                     data=json.dumps(payload).encode(),
                                     headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(request, timeout=60) as response:
        results = json.load(response)["results"]
    if len(results) != len(items):
        raise ValueError("Incomplete OSV response.")
    if any(result.get("next_page_token") for result in results):
        raise ValueError("OSV response requires pagination. Review the affected packages.")
    return results


def main():
    packages = inventory(ROOT)
    findings = []
    for offset in range(0, len(packages), 100):
        batch = packages[offset:offset + 100]
        for package, result in zip(batch, query(batch)):
            for vulnerability in result.get("vulns", []):
                findings.append((package, vulnerability["id"]))
    print("OSV checked", len(packages), "unique npm and Maven coordinates.")
    for (ecosystem, name, version), advisory in findings:
        print(ecosystem, name, version, advisory)
    if destination := os.environ.get("MAKERVERSE_DEPENDENCY_EVIDENCE"):
        from security_evidence import dependency_report
        dependency_report(destination, len(packages), findings, "FAILED" if findings else "PASSED")
    if findings:
        raise SystemExit("Known advisories require review and remediation.")
    print("No matching advisories returned by OSV at scan time.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, urllib.error.URLError):
        sys.exit("Dependency scan failed or returned incomplete data.")
