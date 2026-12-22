"""The supplemental report cannot establish hosted success from incomplete records."""
import copy
import importlib.util
from pathlib import Path
import unittest
import tempfile
import json
import hashlib

spec = importlib.util.spec_from_file_location('supplemental', Path(__file__).with_name('evaluate_current_supplemental.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class HostedEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.receipt = dict(sourceCommit='a' * 40, runId='123')
        self.sha = 'b' * 64
        jobs = [dict(name=n, conclusion='success', steps=[]) for n in
                ('frontend', 'backend', 'packaged', 'dependencies', 'scoped-verification')]
        jobs[3]['steps'] = [dict(name='Review pull request dependencies', conclusion='success')]
        security = {n: dict(status='PASSED', findings=0, artifactId=i+1, archiveSha256='sha256:' + 'c' * 64)
                    for i, n in enumerate(('image-security-evidence', 'dependency-security-evidence'))}
        self.record = dict(schemaVersion=1, scope='hosted-disposable-ci', sourceCommit='a' * 40,
                           runId='123', runAttempt=1, conclusion='success', receiptSha256=self.sha,
                           jobs=jobs, security=security)

    def test_valid_record(self):
        self.assertTrue(module.validate_hosted(self.record, self.receipt, self.sha))

    def test_manifest_rejects_modified_evidence(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            for name in module.CORE_FILES:
                (root / name).write_bytes(b'{}')
            digest = hashlib.sha256(b'{}').hexdigest()
            (root / 'manifest.json').write_text(json.dumps(dict(schemaVersion=1,
                scope='current-local-verification', files={name: digest for name in module.CORE_FILES})))
            self.assertTrue(module.verify_manifest(root))
            (root / 'audit.json').write_bytes(b'changed')
            with self.assertRaisesRegex(ValueError, 'hash mismatch'):
                module.verify_manifest(root)

    def test_rejects_unbound_or_incomplete_records(self):
        for mutate in (
            lambda r: r.update(sourceCommit='d' * 40),
            lambda r: r.update(receiptSha256='d' * 64),
            lambda r: r['jobs'].pop(),
            lambda r: r['jobs'][3]['steps'].clear(),
            lambda r: r['security']['image-security-evidence'].update(findings=1),
            lambda r: r['security']['image-security-evidence'].update(archiveSha256='sha256:' + 'z' * 64),
        ):
            record = copy.deepcopy(self.record)
            mutate(record)
            with self.assertRaises(ValueError):
                module.validate_hosted(record, self.receipt, self.sha)


if __name__ == '__main__':
    unittest.main()
