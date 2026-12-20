import hashlib
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("verify", Path(__file__).with_name("verify-acceptance-package.py"))
validator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(validator)


class PackageTests(unittest.TestCase):
    def test_valid_changed_and_escaping_artifact(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            artifact = root / "evidence.txt"
            artifact.write_bytes(b"evidence")
            data = {"schemaVersion": 1, "artifacts": [{"path": "evidence.txt",
                    "sha256": hashlib.sha256(b"evidence").hexdigest()}],
                    "dispositions": [{"id": "local", "status": "PASS"}],
                    "counts": {state: int(state == "PASS") for state in validator.STATES}}
            manifest = root / "manifest.json"
            manifest.write_text(json.dumps(data), encoding="utf-8")
            self.assertEqual(validator.verify(root, manifest), (1, 1))
            artifact.write_bytes(b"changed")
            with self.assertRaises(ValueError):
                validator.verify(root, manifest)
            data["artifacts"][0]["path"] = "../outside"
            manifest.write_text(json.dumps(data), encoding="utf-8")
            with self.assertRaises(ValueError):
                validator.verify(root, manifest)

    def test_duplicate_fields_rejected(self):
        with self.assertRaises(ValueError):
            json.loads('{"id":1,"id":2}', object_pairs_hook=validator.unique_fields)
