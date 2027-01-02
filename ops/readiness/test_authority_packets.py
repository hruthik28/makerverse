import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from verify_authority_packets import verify_manifest


class PacketManifestTests(unittest.TestCase):
    def test_exact_inventory_and_hashes_required(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            artifact = root / "request.md"
            artifact.write_bytes(b"unsigned request")
            manifest = root / "sha256-manifest.json"
            manifest.write_text(json.dumps({artifact.name: hashlib.sha256(artifact.read_bytes()).hexdigest()}),
                                encoding="utf-8")
            self.assertEqual(verify_manifest(root), 1)
            artifact.write_bytes(b"changed request")
            with self.assertRaises(ValueError):
                verify_manifest(root)
            artifact.write_bytes(b"unsigned request")
            (root / "unexpected.md").write_text("extra", encoding="utf-8")
            with self.assertRaises(ValueError):
                verify_manifest(root)
