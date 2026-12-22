from collections import defaultdict
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import coverage as coverage_check
import resolve as resolution


class CoverageTests(unittest.TestCase):
    # The sealed synthetic package describes its own historical source identity.
    # Keep production validation bound to the current source outside these tests.
    FIXTURE_SOURCE_IDENTITY = 'source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697'

    @classmethod
    def setUpClass(cls):
        identity = patch.object(resolution.c, 'source_identity', return_value=cls.FIXTURE_SOURCE_IDENTITY)
        identity.start()
        cls.addClassCleanup(identity.stop)
        cls.tmp = tempfile.TemporaryDirectory()
        cls.root = Path(cls.tmp.name)
        cls.capacity = resolution.BASE / 'fixture-package'
        cls.pin = resolution.c.digest(cls.capacity / 'manifest.json')
        env = resolution.c.read(cls.capacity / 'environment.json')
        samples = defaultdict(list)
        for row in resolution.c.observations(cls.capacity / 'observations.jsonl'):
            if row['phase'] == 'steady':
                samples[(row['profile'], row['runId'])].append(row)
        runs = sorted({run for _, run in samples})
        used = defaultdict(int)
        traces = []
        for case_id, case in coverage_check.cases().items():
            for run in runs:
                key = (case['profile'], run)
                row = samples[key][used[key]]
                used[key] += 1
                trace = dict(caseId=case_id, sampleSha256=coverage_check.sample_hash(row), runId=run,
                    sourceIdentity=env['sourceIdentity'], environmentId=env['environmentId'],
                    artifactSha256=env['artifactSha256'], observedAt=row['at'], parameters=case['parameters'],
                    status=200, assertions={k: True for k in case['checks']})
                path = cls.root / (case_id + '-' + run + '.json')
                path.write_text(json.dumps(trace), encoding='utf-8')
                traces.append(dict(path=path.name, sha256=resolution.c.digest(path)))
        cls.index = cls.root / 'index.json'
        cls.index.write_text(json.dumps(dict(schemaVersion=1, capacityManifestSha256=cls.pin, traces=traces)),
                             encoding='utf-8')

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def test_complete_fixture_is_untrusted(self):
        result = coverage_check.validate(self.capacity, self.pin, self.index)
        self.assertEqual(result['cases'], len(coverage_check.cases()))
        self.assertFalse(result['authorityVerified'])
        self.assertEqual(result['environmentKind'], 'local-fixture')

    def test_fixture_rejects_different_current_source_identity(self):
        with patch.object(resolution.c, 'source_identity', return_value='source-set-sha256:' + '0' * 64):
            with self.assertRaisesRegex(ValueError, 'Source identity mismatch'):
                coverage_check.validate(self.capacity, self.pin, self.index)

    def test_missing_case_and_traversal_rejected(self):
        data = json.loads(self.index.read_text())
        index = self.root / 'invalid.json'
        for refs in (data['traces'][1:], [dict(path='../escape.json', sha256='a'*64)]):
            index.write_text(json.dumps(dict(data, traces=refs)), encoding='utf-8')
            with self.assertRaises(ValueError):
                coverage_check.validate(self.capacity, self.pin, index)

    def test_tampered_trace_rejected(self):
        data = json.loads(self.index.read_text())
        data['traces'][0]['sha256'] = '0'*64
        index = self.root / 'tampered.json'
        index.write_text(json.dumps(data), encoding='utf-8')
        with self.assertRaises(ValueError):
            coverage_check.validate(self.capacity, self.pin, index)

    def test_wrong_capacity_pin_rejected(self):
        with self.assertRaises(ValueError):
            coverage_check.validate(self.capacity, '0'*64, self.index)

    def test_wrong_variant_rejected_even_with_valid_hash(self):
        data = json.loads(self.index.read_text())
        trace = json.loads((self.root/data['traces'][0]['path']).read_text())
        trace['parameters']['direction'] = 'wrong'
        bad = self.root/'bad-variant.json'
        bad.write_text(json.dumps(trace), encoding='utf-8')
        data['traces'][0] = dict(path=bad.name, sha256=resolution.c.digest(bad))
        index = self.root/'bad-index.json'
        index.write_text(json.dumps(data), encoding='utf-8')
        with self.assertRaises(ValueError):
            coverage_check.validate(self.capacity, self.pin, index)


class ProvenanceTests(unittest.TestCase):
    def test_incremental_search_uses_original_bytes(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root/'renamed.txt').write_bytes(b'authentic fixture')
            expected = coverage_check.hashlib.sha256(b'authentic fixture').hexdigest()
            result = resolution.incremental(root, '2000-01-01T00:00:00Z', expected)
            self.assertEqual(result['matches'], ['renamed.txt'])

    def test_graph_separates_history_from_readiness(self):
        assessment = resolution.c.read(resolution.ASSESS)
        gates = {g['id']: g['after'] for g in assessment['gates']}
        self.assertTrue(all(gates[g] == 'PASS_LOCAL' for g in resolution.PRIVATE))
        self.assertTrue(all(gates[g] != 'PASS_TARGET' for g in resolution.EXTERNAL))
