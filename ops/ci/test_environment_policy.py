"""Regression tests for release environment protection checks."""
from pathlib import Path
import runpy
import unittest

protected = runpy.run_path(str(Path(__file__).with_name("verify-environment.py")))["protected"]


class EnvironmentPolicyTest(unittest.TestCase):
    def test_requires_main_only_under_solo_governance(self):
        environment = {
            "protection_rules": [{"type": "required_reviewers", "reviewers": [{}], "prevent_self_review": True}],
            "deployment_branch_policy": {"custom_branch_policies": True},
        }
        policies = {"total_count": 1, "branch_policies": [{"name": "main", "type": "branch"}]}
        self.assertTrue(protected(environment, policies))
        self.assertFalse(protected({}, policies))
        environment["protection_rules"][0]["prevent_self_review"] = False
        self.assertTrue(protected(environment, policies))
        environment["protection_rules"][0]["prevent_self_review"] = True
        policies["branch_policies"][0]["name"] = "*"
        self.assertFalse(protected(environment, policies))
        policies["branch_policies"][0]["name"] = "main"
        environment["deployment_branch_policy"]["custom_branch_policies"] = False
        self.assertFalse(protected(environment, policies))


from test_render_deploy import RenderDeployTests


from test_render_transition import TransitionTests
from test_forward_recovery import ForwardRecoveryTests

import sys




# Run the isolated rehearsal's safety tests without colliding with the CI
# verifier's similarly named module.
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "postgres"))
RecoveryPolicyTest = runpy.run_path(str(Path(__file__).resolve().parents[1] /
                                         "postgres" / "test_forward_recovery.py"))["RecoveryPolicyTest"]

if __name__ == "__main__":
    unittest.main()
