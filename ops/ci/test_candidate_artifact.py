import hashlib
import io
from pathlib import Path
import tempfile
import unittest
import zipfile

from candidate_artifact import select, unpack


class CandidateArtifactTests(unittest.TestCase):
    def setUp(self):
        self.run = dict(id=12, head_sha='a' * 40, run_attempt=3)
        self.jobs = dict(total_count=1, jobs=[dict(name='publish', conclusion='success', run_attempt=3,
            started_at='2026-01-01T00:02:00Z', completed_at='2026-01-01T00:03:00Z')])
        self.item = dict(id=9, name='candidate-security-evidence', expired=False,
            created_at='2026-01-01T00:02:30Z', workflow_run=dict(id=12, head_sha='a' * 40),
            digest='sha256:' + 'b' * 64)
        self.old = dict(self.item, id=8, created_at='2026-01-01T00:01:30Z')
        self.listing = dict(total_count=2, artifacts=[self.old, self.item])

    def test_selects_successful_attempt_instead_of_first_named_artifact(self):
        self.assertEqual(select(self.run, self.jobs, self.listing)['id'], 9)

    def test_rejects_ambiguous_expired_or_mismatched_evidence(self):
        for change in (dict(expired=True), dict(workflow_run=dict(id=13, head_sha='a' * 40)),
                       dict(digest=''), dict(created_at='2026-01-01T00:01:00Z')):
            with self.subTest(change=change), self.assertRaises(ValueError):
                select(self.run, self.jobs, dict(total_count=1, artifacts=[dict(self.item, **change)]))
        with self.assertRaises(ValueError):
            select(self.run, self.jobs, dict(total_count=2, artifacts=[self.item, self.item]))
        with self.assertRaises(ValueError):
            select(dict(self.run, run_attempt=4), self.jobs, self.listing)

    def test_archive_digest_and_inventory_are_required(self):
        buf = io.BytesIO()
        with zipfile.ZipFile(buf, 'w') as archive:
            archive.writestr('manifest.json', '{}')
            archive.writestr('image.json', '{}')
        raw = buf.getvalue()
        with tempfile.TemporaryDirectory() as tmp:
            output = Path(tmp) / 'artifact'
            with self.assertRaises(ValueError):
                unpack(self.item, raw, output)
            unpack(dict(self.item, digest='sha256:' + hashlib.sha256(raw).hexdigest()), raw, output)
            self.assertEqual({p.name for p in output.iterdir()}, {'manifest.json', 'image.json'})


if __name__ == '__main__':
    unittest.main()
