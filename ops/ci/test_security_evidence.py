import json
from pathlib import Path
import tempfile
import unittest
import zipfile

from security_evidence import dependency_report, image_report


class SecurityEvidenceTest(unittest.TestCase):
    def test_dependency_output_drops_untrusted_fields(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / "report.json"
            dependency_report(output, 1, [(("Maven", "/private/path", "1.0"), "GHSA-test")], "FAILED")
            report = json.loads(output.read_text())
            self.assertIsNone(report["findings"][0]["package"])
            self.assertNotIn("/private", output.read_text())

    def test_image_checks_jar_against_sbom_and_excludes_raw_details(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            sbom, findings, jar, output = (root / name for name in ("sbom", "findings", "app.jar", "report"))
            sbom.write_text(json.dumps({"bomFormat": "CycloneDX", "components": [
                {"name": "tomcat-embed-core", "version": "11.0.30"}]}))
            findings.write_text(json.dumps({"Results": [{"Target": "/private/path", "Vulnerabilities": [
                {"VulnerabilityID": "CVE-2026-118028", "Severity": "CRITICAL",
                 "PkgName": "tomcat-embed-core", "InstalledVersion": "11.0.27",
                 "FixedVersion": "11.0.29", "Description": "private text"}]}]}))
            with zipfile.ZipFile(jar, "w") as archive:
                archive.writestr("BOOT-INF/lib/tomcat-embed-core-11.0.30.jar", "")
            args = (sbom, findings, root, "sha256:" + "a" * 64, "0.69.3", jar, output)
            image_report(*args)
            report = json.loads(output.read_text())
            self.assertEqual(report["status"], "FAILED")
            self.assertEqual(report["runtimeJarConsistency"], "PASSED")
            self.assertNotIn("private", output.read_text())
            sbom.write_text(json.dumps({"bomFormat": "CycloneDX", "components": [
                {"name": "tomcat-embed-core", "version": "11.0.27"}]}))
            with self.assertRaises(ValueError):
                image_report(*args)


if __name__ == "__main__":
    unittest.main()
