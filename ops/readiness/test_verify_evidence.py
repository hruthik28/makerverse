import datetime as dt
import json
from pathlib import Path
import tempfile
import unittest

from evaluate import sha
from verify_evidence import verify, validate_schema


class ManifestTests(unittest.TestCase):
    def test_schema_downgrade_rejected(self):
        validate_schema(2, 3, True)
        validate_schema(1, 1, False)
        for versions in ((1, 3, True), (1, 1, True), (2, 1, True), (2, 3, False), (2, 99, True)):
            with self.assertRaises(ValueError):
                validate_schema(*versions)

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.package = self.root / 'package'
        self.package.mkdir()
        self.artifact = self.package / 'artifact.txt'
        self.artifact.write_text('observed', encoding='utf-8')
        self.manifest = self.package / 'manifest.json'
        self.data = dict(schemaVersion=1, scope='local-disposable', runId='synthetic',
                         sourceIdentity='source-set-sha256:' + 'a' * 64,
                         createdAt=dt.datetime.now(dt.timezone.utc).isoformat(),
                         runRecord='package/run.json',
                         artifacts=[dict(path='package/artifact.txt', sha256=sha(self.artifact))])

    def check(self):
        self.manifest.write_text(json.dumps(self.data), encoding='utf-8')
        return verify(self.manifest, self.root, require_current=False)

    def test_changed_missing_duplicate_and_escaped_artifacts(self):
        original = self.data['artifacts'][0].copy()
        self.artifact.write_text('changed', encoding='utf-8')
        with self.assertRaises(ValueError): self.check()
        self.artifact.unlink()
        with self.assertRaises(ValueError): self.check()
        self.artifact.write_text('observed', encoding='utf-8')
        self.data['artifacts'].append(original.copy())
        with self.assertRaises(ValueError): self.check()
        self.data['artifacts'] = [dict(path='../outside', sha256='0' * 64)]
        with self.assertRaises(ValueError): self.check()

    def test_invalid_timestamp_and_unlisted_file(self):
        self.data['createdAt'] = 'yesterday'
        with self.assertRaises(ValueError): self.check()
        self.data['createdAt'] = dt.datetime.now(dt.timezone.utc).isoformat()
        (self.package / 'unlisted.txt').write_text('extra', encoding='utf-8')
        with self.assertRaises(ValueError): self.check()
