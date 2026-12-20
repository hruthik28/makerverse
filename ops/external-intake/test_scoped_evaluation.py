import datetime as dt
from pathlib import Path
import tempfile
import unittest

from evaluate import evaluate, registry_identity, sha
from scoped_evaluation import affected_gates, scoped_evaluate


class ScopedEvaluationTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.now = dt.datetime(2026, 12, 19, 12, tzinfo=dt.timezone.utc)
        self.when = '2026-12-19T11:00:00Z'
        self.identity = 'source-set-sha256:' + 'a' * 64
        self.registry = dict(schemaVersion=1, gates=[
            dict(id='owner', kind='owner', closure='Approval'),
            dict(id='release', kind='authorization', closure='Authorize', dependsOn=['owner']),
            dict(id='other', kind='owner', closure='Review')])
        self.empty = dict(schemaVersion=1, records=[])
        self.baseline = evaluate(self.root, self.registry, self.empty, self.identity, self.now)
        path = self.root / 'review.txt'
        path.write_text('Synthetic test review', encoding='utf-8')
        artifacts = [dict(path=path.name, sha256=sha(path))]
        self.record = dict(id='approval', gate='owner', scope='owner', status='PASS_OWNER_APPROVED',
                           provenance='current', verifiedAt=self.when, sourceIdentity=self.identity,
                           artifacts=artifacts)
        self.attestation = dict(gate='owner', kind='owner', status='PASS_OWNER_APPROVED',
                                sourceIdentity=self.identity, registrySha256=registry_identity(self.registry),
                                verifiedAt=self.when, evidence=artifacts, authorityReference='test-ref',
                                authorityIdentity='test-owner', decision='APPROVED')
        self.trusted = {'approval': (self.attestation, {})}

    def test_scoped_matches_full_evaluation_and_updates_dependencies(self):
        evidence = dict(self.empty, records=[self.record])
        full = evaluate(self.root, self.registry, evidence, self.identity, self.now, self.trusted)
        scoped, affected = scoped_evaluate(self.root, self.registry, evidence, self.identity, self.now,
                                           self.trusted, None, self.baseline, {'owner'})
        self.assertEqual(affected, ['owner', 'release'])
        self.assertEqual(scoped, full)
        self.assertEqual(next(g for g in scoped if g['id'] == 'owner')['status'], 'PASS_OWNER_APPROVED')

    def test_unsigned_record_cannot_pass(self):
        evidence = dict(self.empty, records=[self.record])
        scoped, _ = scoped_evaluate(self.root, self.registry, evidence, self.identity, self.now,
                                    {}, None, self.baseline, {'owner'})
        self.assertEqual(next(g for g in scoped if g['id'] == 'owner')['status'], 'FAILED')

    def test_no_changes_uses_complete_baseline(self):
        result, affected = scoped_evaluate(self.root, self.registry, self.empty, self.identity,
                                            self.now, {}, None, self.baseline, set())
        self.assertEqual(result, self.baseline)
        self.assertEqual(affected, [])
        with self.assertRaises(ValueError):
            scoped_evaluate(self.root, self.registry, self.empty, self.identity, self.now,
                            {}, None, self.baseline[:-1], set())

    def test_dependency_closure_and_unknown_gate(self):
        self.assertEqual(affected_gates(self.registry, {'owner'}), {'owner', 'release'})
        with self.assertRaises(ValueError):
            affected_gates(self.registry, {'unknown'})


if __name__ == '__main__':
    unittest.main()
