import datetime
import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('review', Path(__file__).with_name('validate-security-review.py'))
review = importlib.util.module_from_spec(spec)
spec.loader.exec_module(review)


class ReviewTests(unittest.TestCase):
    def test_offline_review(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            evidence = root / 'redacted.txt'
            evidence.write_text('Synthetic fixture only', encoding='utf-8')
            digest = hashlib.sha256(evidence.read_bytes()).hexdigest()
            data = dict(schemaVersion=1, environmentId='test', reviewMethod='ai-internal',
                        reviewReference='synthetic', observedAt='2020-01-01T00:00:00Z',
                        unresolvedRequiredFindings=0,
                        cases=[dict(id=k, result='PASS', file=evidence.name, sha256=digest)
                               for k in sorted(review.REQUIRED)])
            manifest = root / 'manifest.json'
            manifest.write_text(json.dumps(data), encoding='utf-8')
            self.assertEqual(review.validate(manifest, 'test'), len(review.REQUIRED))
            with self.assertRaises(ValueError):
                review.validate(manifest, 'other')
            evidence.write_text('changed', encoding='utf-8')
            with self.assertRaises(ValueError):
                review.validate(manifest, 'test')
            data['unresolvedRequiredFindings'] = 1
            manifest.write_text(json.dumps(data), encoding='utf-8')
            with self.assertRaises(ValueError):
                review.validate(manifest, 'test')
