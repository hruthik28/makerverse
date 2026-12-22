"""Write allowlisted scanner metadata only. Never copy raw scanner documents."""
import hashlib
import json
from pathlib import Path
import re
import sys
import zipfile


def safe(value, pattern):
    return value if isinstance(value, str) and re.fullmatch(pattern, value) else None


def write(path, document):
    target = Path(path)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(document, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def dependency_report(path, count, findings, status):
    rows = []
    for (ecosystem, name, version), advisory in findings:
        rows.append({
            "ecosystem": safe(ecosystem, r"npm|Maven"),
            "package": safe(name, r"(?:@[A-Za-z0-9_.-]+/)?[A-Za-z0-9_.:+-]{1,200}"),
            "version": safe(version, r"[A-Za-z0-9_.+~-]{1,100}"),
            "advisory": safe(advisory, r"[A-Za-z0-9_-]{1,100}"),
        })
    write(path, {"scanner": "OSV querybatch", "coordinates": count, "status": status, "findings": rows})


def image_report(sbom_path, findings_path, cache_path, image_id, version, jar_path, output):
    raw = Path(sbom_path).read_bytes()
    sbom = json.loads(raw)
    findings = json.loads(Path(findings_path).read_bytes())
    if sbom.get("bomFormat") != "CycloneDX" or not sbom.get("components") or not findings.get("Results"):
        raise ValueError("Incomplete scanner evidence")
    components = []
    for item in sbom["components"]:
        name = safe(item.get("name"), r"[A-Za-z0-9_.:+-]{1,200}")
        if name and name.startswith("tomcat-"):
            components.append({"name": name, "version": safe(item.get("version"), r"[A-Za-z0-9_.+~-]{1,100}")})
    issues = []
    for result in findings["Results"]:
        for item in result.get("Vulnerabilities", []):
            issues.append({
                "id": safe(item.get("VulnerabilityID"), r"[A-Za-z0-9_-]{1,100}"),
                "severity": safe(item.get("Severity"), r"HIGH|CRITICAL"),
                "package": safe(item.get("PkgName"), r"(?:@[A-Za-z0-9_.-]+/)?[A-Za-z0-9_.:+-]{1,200}"),
                "installed": safe(item.get("InstalledVersion"), r"[A-Za-z0-9_.+~:-]{1,100}"),
                "fixed": safe(item.get("FixedVersion"), r"[A-Za-z0-9_.+~:,-]{1,150}"),
            })
    databases = {}
    for name, relative in (("vulnerability", "db/metadata.json"), ("java", "java-db/metadata.json")):
        file = Path(cache_path) / relative
        if file.is_file():
            data = json.loads(file.read_bytes())
            databases[name] = {
                key: safe(str(data[key]), r"[0-9TZ: .+-]{1,50}")
                for key in ("Version", "UpdatedAt", "NextUpdate", "DownloadedAt") if key in data
            }
    with zipfile.ZipFile(jar_path) as jar:
        tomcat_jars = {n.removeprefix("BOOT-INF/lib/") for n in jar.namelist()
                       if n.startswith("BOOT-INF/lib/tomcat-") and n.endswith(".jar")}
    sbom_jars = {f"{c['name']}-{c['version']}.jar" for c in components if c["version"]}
    if not tomcat_jars or tomcat_jars != sbom_jars:
        raise ValueError("Runtime JAR and SBOM Tomcat components differ")
    if not safe(version, r"[0-9]+\.[0-9]+\.[0-9]+") or not safe(image_id, r"sha256:[a-f0-9]{64}"):
        raise ValueError("Missing scanner or image identity")
    write(output, {
        "scanner": "Trivy", "scannerVersion": safe(version, r"[0-9]+\.[0-9]+\.[0-9]+"),
        "imageId": safe(image_id, r"sha256:[a-f0-9]{64}"), "databases": databases,
        "sbomSha256": hashlib.sha256(raw).hexdigest(), "componentCount": len(sbom["components"]),
        "tomcatComponents": components, "runtimeJarConsistency": "PASSED",
        "findings": issues, "status": "FAILED" if issues else "PASSED",
    })


if __name__ == "__main__":
    image_report(*sys.argv[1:])
