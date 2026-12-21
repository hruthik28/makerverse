"""Regression checks for release gates and action pinning."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
WORKFLOWS = ROOT / ".github/workflows"


class WorkflowPolicyTest(unittest.TestCase):
    def test_actions_are_pinned_and_permissions_are_explicit(self):
        for path in WORKFLOWS.glob("*.yml"):
            with self.subTest(workflow=path.name):
                text = path.read_text(encoding="utf-8")
                self.assertIn("permissions:", text)
                self.assertNotIn("pull_request_target", text)
                for target in re.findall(r"\buses:\s*([^\s#]+)", text):
                    if target.startswith("./.github/workflows/"):
                        continue
                    self.assertRegex(target, r"^[\w.-]+/[\w./-]+@[0-9a-f]{40}$")

    def test_release_workflows_require_manual_dispatch_and_protected_environments(self):
        for name, environment in (("candidate.yml", "candidate-publish"),
                                  ("deploy.yml", "production"),
                                  ("production-smoke.yml", "production")):
            with self.subTest(workflow=name):
                text = (WORKFLOWS / name).read_text(encoding="utf-8")
                self.assertIn("workflow_dispatch:", text)
                self.assertNotRegex(text, r"(?m)^  (push|pull_request|schedule):")
                self.assertIn("environment: " + environment, text)
                self.assertIn("github.ref == 'refs/heads/main'", text)
                self.assertIn("vars.MAKERVERSE_", text)

    def test_ci_has_no_deployment_secrets_or_shared_caches(self):
        text = (WORKFLOWS / "ci.yml").read_text(encoding="utf-8")
        self.assertNotIn("secrets.", text)
        self.assertNotRegex(text, r"(?m)^\s+cache:")
        self.assertIn("scan-dependencies.py", text)
        self.assertIn("scan-image.sh", text)
        self.assertEqual(text.count("python3 ops/ci/verify-database.py"), 1)
        self.assertLess(text.index("python3 ops/ci/verify-database.py"), text.index("scan-image.sh"))


if __name__ == "__main__":
    unittest.main()
