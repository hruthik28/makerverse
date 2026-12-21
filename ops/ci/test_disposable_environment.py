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


if __name__ == "__main__":
    unittest.main()
