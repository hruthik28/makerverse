"""Exercise manifest validation without modifying the sealed inventory."""
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

import verify_residual_manifest as verifier


class ManifestTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.directory = self.root / 'evidence'
        self.directory.mkdir()
        (self.directory / 'record.json').write_bytes(b'{}')
        self.patches = patch.multiple(verifier, ROOT=self.root, DIRECTORY=self.directory, FILES=('record.json',))
        self.patches.start()
        self.addCleanup(self.patches.stop)

    def invoke(self, *args):
        with patch.object(sys, 'argv', ['verify_residual_manifest.py', *args]):
            verifier.main()

    def test_create_never_overwrites_existing_seal(self):
        self.invoke('--create')
        manifest = self.directory / 'manifest.json'
        original = manifest.read_bytes()
        with self.assertRaises(FileExistsError):
            self.invoke('--create')
        self.assertEqual(manifest.read_bytes(), original)
        self.invoke()

    def test_duplicate_manifest_keys_are_rejected(self):
        self.invoke('--create')
        manifest = self.directory / 'manifest.json'
        content = manifest.read_text(encoding='utf-8')
        manifest.write_text(content.replace('"schemaVersion": 1,', '"schemaVersion": 2, "schemaVersion": 1,'),
                            encoding='utf-8')
        with self.assertRaises(ValueError):
            self.invoke()

    def test_modified_evidence_is_rejected(self):
        self.invoke('--create')
        (self.directory / 'record.json').write_bytes(b'changed')
        with self.assertRaises(ValueError):
            self.invoke()


if __name__ == '__main__':
    unittest.main()
