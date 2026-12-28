import importlib.util
from pathlib import Path
import unittest


spec = importlib.util.spec_from_file_location("verify_database", Path(__file__).with_name("verify-database.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class DisposableEnvironmentTests(unittest.TestCase):
    def test_host_flags_and_compose_overrides_are_not_inherited(self):
        host = {"MAKERVERSE_PAPER_INTEGRATION_ENABLED": "true", "spring_profiles_active": "production",
                "COMPOSE_PROFILES": "other", "COMPOSE_DISABLE_ENV_FILE": "0", "PATH": "example"}
        self.assertEqual(module.disposable_environment(host), {"PATH": "example", "COMPOSE_DISABLE_ENV_FILE": "1"})
        self.assertEqual(host["COMPOSE_DISABLE_ENV_FILE"], "0")

    def test_browser_scope_requires_generated_project_and_enables_v1_only_there(self):
        with self.assertRaises(ValueError):
            module.browser_environment({"MAKERVERSE_E2E_PROJECT": "production"})
        original = {"MAKERVERSE_E2E_PROJECT": "makerverse-e2e-" + "a" * 32,
                    "MAKERVERSE_TEST_CURSOR_KEY": "synthetic",
                    "MAKERVERSE_PAPER_INTEGRATION_ENABLED": "true"}
        browser = module.browser_environment(original)
        self.assertEqual(browser["MAKERVERSE_PAPER_INTEGRATION_ENABLED"], "true")
        self.assertEqual(browser["MAKERVERSE_V1_STUDIOS_ENABLED"], "true")
        self.assertEqual(original["MAKERVERSE_PAPER_INTEGRATION_ENABLED"], "true")
        self.assertIn("tests/paper-disposable-api.spec.ts", module.BROWSER_SPECS)
        self.assertIn("tests/studio-templates.spec.ts", module.BROWSER_SPECS)


if __name__ == "__main__":
    unittest.main()
