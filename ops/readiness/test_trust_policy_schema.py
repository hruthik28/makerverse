"""Keep the public trust schema aligned with the mandatory signer-role checks."""
import json
import unittest

from evaluate import ROOT
from authority_contracts import check_role


class TrustPolicySchemaTests(unittest.TestCase):
    def test_policy_schema_requires_the_roles_used_by_intake(self):
        schema = json.loads((ROOT / "ops/readiness/trust-policy.schema.json").read_text(encoding="utf8"))
        key = schema["properties"]["keys"]["items"]
        self.assertIn("roles", key["required"])
        self.assertIn("roles", key["properties"])
        self.assertFalse(key["additionalProperties"])
        self.assertEqual(key["properties"]["roles"]["minItems"], 1)
        self.assertTrue(key["properties"]["roles"]["uniqueItems"])

    def test_repository_policy_and_caller_pin_cannot_override_managed_pin(self):
        import hashlib
        from pathlib import Path
        import tempfile
        from unittest.mock import patch
        from evaluate import trusted_records
        with tempfile.TemporaryDirectory() as directory:
            policy = Path(directory) / "untrusted-policy.json"
            policy.write_text('{"schemaVersion":2}', encoding="utf8")
            caller_pin = hashlib.sha256(policy.read_bytes()).hexdigest()
            with patch("evaluate.read_managed_trust_pin", return_value="0" * 64):
                with self.assertRaisesRegex(ValueError, "Independent managed trust pin mismatch"):
                    trusted_records(Path(directory), policy, caller_pin)
            with patch("evaluate.read_managed_trust_pin", return_value="1" * 64):
                with self.assertRaises(ValueError):
                    trusted_records(Path(directory), policy, "1" * 64)

    def test_schema_role_is_checked_against_gate_contract(self):
        contracts = json.loads((ROOT / "ops/readiness/authority-contracts.json").read_text(encoding="utf8"))["contracts"]
        record = dict(gate="paper-activation", kind="authorization", keyId="synthetic")
        key = dict(keyId="synthetic", roles=["deployment-owner"])
        check_role(record, {"keys": [key]}, contracts)
        key["roles"] = ["product-owner"]
        with self.assertRaises(ValueError):
            check_role(record, {"keys": [key]}, contracts)
        del key["roles"]
        with self.assertRaises(ValueError):
            check_role(record, {"keys": [key]}, contracts)


if __name__ == "__main__":
    unittest.main()
