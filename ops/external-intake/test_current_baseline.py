import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from current_baseline import CONFIG, resolve
from followup_drafts import write_escalations


class BaselineTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.name = 'docs/evidence/operational-readiness-' + 'a' * 32
        self.campaign = self.root / self.name
        self.campaign.mkdir(parents=True)
        self.manifest = self.campaign / 'manifest.json'
        self.manifest.write_text(json.dumps({'sourceIdentity': 'source-test'}), encoding='utf-8')
        self.config = self.root / CONFIG
        self.config.parent.mkdir(parents=True)
        self.data = dict(schemaVersion=1, campaign=self.name,
                         manifestSha256=hashlib.sha256(self.manifest.read_bytes()).hexdigest(),
                         sourceIdentity='source-test')

    def save(self):
        self.config.write_text(json.dumps(self.data), encoding='utf-8')

    def test_resolves_only_pinned_campaign(self):
        self.save()
        self.assertEqual(resolve(self.root), (self.campaign, self.data['manifestSha256'], 'source-test'))
        self.manifest.write_text('{}', encoding='utf-8')
        with self.assertRaises(ValueError):
            resolve(self.root)

    def test_rejects_path_traversal_and_source_mismatch(self):
        self.data['campaign'] = '../outside'
        self.save()
        with self.assertRaises(ValueError):
            resolve(self.root)
        self.data.update(campaign=self.name, sourceIdentity='other')
        self.save()
        with self.assertRaises(ValueError):
            resolve(self.root)

    def test_escalation_requires_recorded_send(self):
        output = self.root / 'drafts'
        report = dict(escalationCandidates=['visual-owner'], requests=[dict(id='visual-owner')])
        with self.assertRaises(ValueError):
            write_escalations(report, output)
        self.assertFalse(output.exists())
        report['requests'][0].update(issuedAt='2026-12-01T12:00:00Z', responsibleAuthority='Owner')
        self.assertEqual(write_escalations(report, output), 1)
        self.assertIn('Unsent', (output / 'visual-owner.md').read_text(encoding='utf-8'))


if __name__ == '__main__':
    unittest.main()
