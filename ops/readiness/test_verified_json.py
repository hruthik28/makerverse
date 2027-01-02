import hashlib
from pathlib import Path
import tempfile
import unittest

from evaluate import load_verified


class VerifiedJsonTests(unittest.TestCase):
    def test_only_the_exact_pinned_bytes_are_parsed(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "policy.json"
            original = b'{"schemaVersion":2}'
            digest = hashlib.sha256(original).hexdigest()
            path.write_bytes(original)
            self.assertEqual(load_verified(path, digest), {"schemaVersion": 2})
            path.write_bytes(b'{"schemaVersion":3}')
            with self.assertRaises(ValueError):
                load_verified(path, digest)

    def test_pinned_duplicate_fields_are_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "policy.json"
            data = b'{"schemaVersion":2,"schemaVersion":3}'
            path.write_bytes(data)
            with self.assertRaises(ValueError):
                load_verified(path, hashlib.sha256(data).hexdigest())


if __name__ == "__main__":
    unittest.main()
