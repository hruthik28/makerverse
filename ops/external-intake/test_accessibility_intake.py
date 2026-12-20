import datetime as dt
import json
from pathlib import Path
import tempfile
import unittest

from inspect_submission import ROOT, digest
from inspect_accessibility import inspect_accessibility


class AccessibilityIntakeTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.folder = Path(self.tmp.name).resolve()
        self.identity = 'source-set-sha256:' + 'a' * 64
        self.now = dt.datetime(2026, 12, 19, 12, tzinfo=dt.timezone.utc)
        self.record = json.loads((ROOT / 'docs/closure/manual-accessibility-submission.template.json').read_text(encoding='utf-8'))
        self.record.update(sourceIdentity=self.identity, buildReference='test-build', environmentId='isolated',
                           authorizationReference='test-auth', evaluatorReference='test-reviewer',
                           sessionUtc='2026-12-19T11:00:00Z')

    def seal(self):
        path = self.folder / 'submission.json'
        path.write_text(json.dumps(self.record), encoding='utf-8')
        files = [dict(path=path.name, bytes=path.stat().st_size, sha256=digest(path))]
        manifest = self.folder / 'manifest.json'
        manifest.write_text(json.dumps(dict(schema=1, files=files)), encoding='utf-8')
        return digest(manifest)

    def check(self, pin):
        return inspect_accessibility(self.folder, pin, self.identity, 'isolated', 'test-auth', self.now)

    def test_unexecuted_record_stays_only_structurally_valid(self):
        result = self.check(self.seal())
        self.assertEqual(result, dict(scenarios=8, criteria=55))

    def test_missing_criteria_and_unsupported_pass_rejected(self):
        self.record['criteria'].pop()
        with self.assertRaises(ValueError):
            self.check(self.seal())
        self.record['criteria'].append(dict(criterion='4.1.3', status='PASS', evidence=[]))
        with self.assertRaises(ValueError):
            self.check(self.seal())

    def test_changed_bytes_and_wrong_authorization_rejected(self):
        pin = self.seal()
        (self.folder / 'submission.json').write_text('{}', encoding='utf-8')
        with self.assertRaises(ValueError):
            self.check(pin)
        self.record['authorizationReference'] = 'other'
        with self.assertRaises(ValueError):
            self.check(self.seal())


if __name__ == '__main__':
    unittest.main()
