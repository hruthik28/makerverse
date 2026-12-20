import hashlib
import importlib.util
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("audit", Path(__file__).with_name("audit-cross-studio-hashes.py"))
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)


class HashAuditTests(unittest.TestCase):
    def setUp(self):
        audit.results.clear()
        self.path = Path(__file__).resolve()
        self.digest = hashlib.sha256(self.path.read_bytes()).hexdigest()

    def test_matching_hash_and_size(self):
        audit.check(self.path, "test", self.path, self.digest.upper(), self.path.stat().st_size)
        self.assertEqual(audit.results[-1]["status"], "match")

    def test_different_hash_and_size(self):
        audit.check(self.path, "test", self.path, "0" * 64)
        self.assertEqual(audit.results[-1]["status"], "different")
        audit.check(self.path, "test", self.path, self.digest, self.path.stat().st_size + 1)
        self.assertEqual(audit.results[-1]["status"], "different-size")

    def test_missing_and_outside_root(self):
        audit.check(self.path, "test", self.path.with_name("nonexistent-audit-fixture"), self.digest)
        self.assertEqual(audit.results[-1]["status"], "missing")
        with self.assertRaises(ValueError):
            audit.check(self.path, "test", audit.ROOT.parent, self.digest)


if __name__ == "__main__":
    unittest.main()
