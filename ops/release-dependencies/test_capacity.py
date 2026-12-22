import copy
from datetime import datetime, timedelta, timezone
import hashlib
from pathlib import Path
import tempfile
import unittest
import zipfile

import capacity as c
import provenance as p


def fixture(config):
    start = datetime(2026, 1, 1, tzinfo=timezone.utc)
    identity = 'source-set-sha256:' + 'a'*64
    meta = dict(schemaVersion=1, environmentKind='local-fixture', environmentId='fixture',
                authorizationReference='synthetic', sourceIdentity=identity, artifactSha256='a'*64,
                configurationSha256='b'*64, windowStart=start.isoformat(),
                windowEnd=(start+timedelta(days=7)).isoformat(), cpuCores=4,
                memoryLimitBytes=1000000, databaseIdentity='fixture-db', dataset=config['dataset'],
                telemetryReference='synthetic', representativenessReference='not-target')
    rows = []
    cursor = start
    for repetition in range(config['repetitions']):
        for name, profile in config['profiles'].items():
            for phase, spec in config['phases'].items():
                if phase not in profile.get('phases', config['phases']):
                    continue
                operations = [op for op, weight in profile.get('mixPercent', {name: 100}).items()
                              for _ in range(weight)]
                for i in range(spec['minimumSamples']):
                    at = cursor + timedelta(seconds=spec['seconds'] * i / (spec['minimumSamples']-1))
                    rows.append(dict(runId='run-' + str(repetition), profile=name,
                        operation=operations[(i * 37) % len(operations)], phase=phase, at=at.isoformat(), latencyMs=10,
                        status=profile['expectedStatuses'][i % len(profile['expectedStatuses'])], cpuPercent=20,
                        rssBytes=100, databaseMs=2, responseBytes=10, inFlight=profile['concurrency']))
                cursor += timedelta(seconds=spec['seconds']+1)
    return identity, meta, rows


class CapacityTests(unittest.TestCase):
    def setUp(self):
        self.config = c.read(c.ROOT / 'ops/release-dependencies/workloads.json')
        self.identity, self.meta, self.rows = fixture(self.config)

    def test_summary_and_unexpected_status(self):
        self.rows[0]['status'] = 500
        result = c.summarize(self.meta, self.config, self.rows, self.identity)
        self.assertFalse(result['authorityVerified'])
        self.assertFalse(result['approvedLimits'])
        self.assertEqual(sum(r['expectedStatusFailures'] for r in result['results']), 1)

    def test_rejects_wrong_identity_and_secrets(self):
        for change in ({'sourceIdentity': 'wrong'}, {'password': 'secret'}, {'environmentKind': 'production'},
                       {'authorizationReference': 'token=secret'}, {'windowEnd': self.meta['windowStart']}):
            with self.assertRaises(ValueError):
                c.preflight(dict(self.meta, **change), self.config, self.identity)

    def test_rejects_bad_or_incomplete_observations(self):
        for change in ({'rssBytes': 1000001}, {'latencyMs': -1}, {'at': '2025-01-01T00:00:00Z'},
                       {'status': True}, {'inFlight': 100}, {'cookie': 'secret'}):
            rows = copy.deepcopy(self.rows)
            rows[0].update(change)
            with self.assertRaises(ValueError):
                c.summarize(self.meta, self.config, rows, self.identity)
        with self.assertRaises(ValueError):
            c.summarize(self.meta, self.config, self.rows[1:], self.identity)
        rows = copy.deepcopy(self.rows)
        for row in rows:
            row['at'] = self.meta['windowStart']
        with self.assertRaises(ValueError):
            c.summarize(self.meta, self.config, rows, self.identity)

    def test_duplicate_and_nonfinite_json(self):
        for value in ('{"a":1,"a":2}', '{"a":NaN}'):
            with self.assertRaises(ValueError):
                c.parse(value)
        for value in (True, float('inf'), float('nan'), 10**1000):
            with self.assertRaises(ValueError):
                c.number(value)

    def test_rejects_overlapping_and_reordered_phases(self):
        from datetime import timedelta
        for shift in (-1, -1100):
            rows = copy.deepcopy(self.rows)
            for row in rows:
                if row['runId'] == 'run-0' and row['profile'] == 'book' and row['phase'] == 'steady':
                    at = c.stamp(row['at']) + timedelta(seconds=shift)
                    row['at'] = at.isoformat()
            with self.assertRaises(ValueError):
                c.summarize(self.meta, self.config, rows, self.identity)

    def test_repetitions_and_mixed_workload_are_required(self):
        with self.assertRaises(ValueError):
            c.summarize(self.meta, self.config, [r for r in self.rows if r['runId'] == 'run-0'], self.identity)
        rows = copy.deepcopy(self.rows)
        for row in rows:
            if row['profile'] == 'mixed':
                row['operation'] = 'listing'
        with self.assertRaises(ValueError):
            c.summarize(self.meta, self.config, rows, self.identity)

    def test_provenance_finds_renamed_archive_member(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            data = b'original source fixture'
            with zipfile.ZipFile(root/'snapshot.zip', 'w') as z:
                z.writestr('renamed.txt', data)
            result = p.search(root, hashlib.sha256(data).hexdigest())
            self.assertEqual(result['matches'], ['snapshot.zip!renamed.txt'])
            with self.assertRaises(ValueError):
                p.search(root, 'a'*62)

    def test_provenance_requires_timezone(self):
        with self.assertRaises(ValueError):
            p.timestamp('2026-01-01T00:00:00')
        self.assertIsNotNone(p.timestamp('2026-01-01T00:00:00Z').tzinfo)

    def test_package_replay_rejects_tampering(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.meta['sourceIdentity'] = c.source_identity()
            env, raw = root/'environment.json', root/'observations.jsonl'
            env.write_text(c.json.dumps(self.meta), encoding='utf-8')
            raw.write_text(''.join(c.json.dumps(r)+'\n' for r in self.rows), encoding='utf-8')
            output = root/'package'
            pin = c.report(c.ROOT/'ops/release-dependencies/workloads.json', env, raw, output)
            self.assertTrue(c.verify(output, pin)['verified'])
            (output/'report.json').write_text('{}', encoding='utf-8')
            with self.assertRaises(ValueError):
                c.verify(output, pin)
