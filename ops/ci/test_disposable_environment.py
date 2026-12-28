import importlib.util
from pathlib import Path
import unittest


spec = importlib.util.spec_from_file_location("verify_database", Path(__file__).with_name("verify-database.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class DisposableEnvironmentTests(unittest.TestCase):
    def test_browser_diagnostics_only_include_allowlisted_locations(self):
        report = {"suites": [{"specs": [
            {"file": "/private/book-calculation.spec.ts", "line": 12,
             "tests": [{"status": "unexpected", "title": "private"}]},
            {"file": "/private/secret.ts", "line": 5, "tests": [{"status": "unexpected"}]},
            {"file": "tests/brick-calculation.spec.ts", "line": 8,
             "tests": [{"status": "expected"}]},
        ]}]}
        self.assertEqual(module.failed_browser_locations(report), [("book-calculation.spec.ts", 12)])

    def test_browser_assertions_do_not_expose_error_messages_or_paths(self):
        report = {"suites": [{"specs": [{"tests": [{"status": "unexpected", "results": [
            {"errors": [{"location": {"file": "/private/tests/brick-calculation.spec.ts", "line": 37},
                         "stack": "private token /private/tests/book-calculation.spec.ts:42:1"}]}]}]}]}]}
        self.assertEqual(module.failed_browser_assertions(report),
                         [("book-calculation.spec.ts", 42), ("brick-calculation.spec.ts", 37)])

    def test_host_flags_and_compose_overrides_are_not_inherited(self):
        host = {"MAKERVERSE_PAPER_INTEGRATION_ENABLED": "true", "spring_profiles_active": "production",
                "COMPOSE_PROFILES": "other", "COMPOSE_DISABLE_ENV_FILE": "0", "PATH": "example"}
        self.assertEqual(module.disposable_environment(host), {"PATH": "example", "COMPOSE_DISABLE_ENV_FILE": "1"})
        self.assertEqual(host["COMPOSE_DISABLE_ENV_FILE"], "0")

    def test_browser_scope_requires_generated_project_and_enables_paper_acceptance(self):
        with self.assertRaises(ValueError):
            module.browser_environment({"MAKERVERSE_E2E_PROJECT": "production"})
        original = {"MAKERVERSE_E2E_PROJECT": "makerverse-e2e-" + "a" * 32,
                    "MAKERVERSE_TEST_CURSOR_KEY": "synthetic",
                    "MAKERVERSE_PAPER_INTEGRATION_ENABLED": "true"}
        browser = module.browser_environment(original)
        self.assertEqual(browser["MAKERVERSE_PAPER_INTEGRATION_ENABLED"], "true")
        self.assertEqual(original["MAKERVERSE_PAPER_INTEGRATION_ENABLED"], "true")
        self.assertNotIn("tests/paper-disposable-api.spec.ts", module.BROWSER_SPECS)


if __name__ == "__main__":
    unittest.main()
