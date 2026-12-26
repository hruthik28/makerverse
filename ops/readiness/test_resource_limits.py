import unittest
import datetime as dt
import hashlib
import json
from pathlib import Path
import shutil
import tempfile
from unittest.mock import patch

from evaluate_resource_limits import (compare, validate_comparison, validate_policy_coverage,
                                      validate_policy_identity)


class ResourceLimitTests(unittest.TestCase):
    def test_comparison_rejects_rebound_measurement(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            validator = root / 'ops/closure-resource/validate.py'
            validator.parent.mkdir(parents=True)
            shutil.copyfile(Path(__file__).resolve().parents[1] / 'closure-resource/validate.py', validator)
            def digest(path):
                return hashlib.sha256(path.read_bytes()).hexdigest()
            def write(name, data):
                path = root / name
                path.write_text(json.dumps(data), encoding='utf-8')
                return path
            output = root / 'output'
            output.write_bytes(b'x')
            runs = []
            for fmt in ('CSV', 'PDF'):
                for concurrency in (1, 2):
                    for repeat in range(2):
                        rid = str(len(runs))
                        run = dict.fromkeys(('durationMs', 'cpuMs', 'jvmRssBytes', 'heapBytes', 'nonHeapBytes',
                            'containerLimitBytes', 'containerPeakBytes', 'cgroupPeakBytes', 'artifactBytes'), 1)
                        run.update(runId=rid, format=fmt, placements=2000, concurrency=concurrency,
                                   exitCode=0, cleanupVerified=True, correctnessVerified=True)
                        measurement = write('measurement-' + rid, dict(run, samplingIntervalMs=10, timeoutSeconds=60))
                        correctness = write('correctness-' + rid, dict(verified=True, artifactSha256=digest(output),
                            revisionFingerprint='a'*64, catalogueFingerprint='b'*64))
                        def ref(path):
                            return dict(file=path.name, sha256=digest(path))
                        run.update(output=ref(output), measurement=ref(measurement), correctness=ref(correctness))
                        runs.append(run)
            identity = 'source-set-sha256:' + 'a'*64
            manifest = dict(schemaVersion=1, environmentKind='target-equivalent', environmentId='test',
                observedAt='2026-01-01T00:00:00Z', reviewer='synthetic', configurationReference='test',
                workloadReference='test', memoryAccountingMethod='test', sourceIdentity=identity,
                authorizationReference='test-auth', artifactSha256='b'*64, configurationSha256='c'*64, runs=runs)
            m = write('manifest.json', manifest)
            policy = dict(schemaVersion=1, environmentId='test', artifactSha256='b'*64, configurationSha256='c'*64,
                          limits=dict(durationMs=2, artifactBytes=2, jvmRssBytes=2))
            p = write('policy.json', policy)
            now = dt.datetime(2026, 1, 2, tzinfo=dt.timezone.utc)
            def records():
                def record(path, gate, kind):
                    return (dict(gate=gate, kind=kind, sourceIdentity=identity, registrySha256='d'*64,
                        environmentId='test', authorizationReference='test-auth', verifiedAt='2026-01-01T00:00:00Z',
                        evidence=[dict(path=path.name, sha256=digest(path))]), None)
                return dict(target=record(m, 'resource-target', 'target'), owner=record(p, 'od07-owner', 'owner'))
            with patch('evaluate_resource_limits.ROOT', root):
                def check():
                    return validate_comparison(m, p, records(), 'target', 'owner', identity, now, 'd'*64)
                self.assertEqual(check(), [])
                manifest['sourceIdentity'] = 'source-set-sha256:' + 'e'*64
                write('manifest.json', manifest)
                with self.assertRaisesRegex(ValueError, 'source or authorization'):
                    check()

    def test_rss_must_be_below_the_approved_ceiling(self):
        policy = dict(schemaVersion=1, limits=dict(jvmRssBytes=20))
        self.assertEqual(compare([dict(runId='synthetic', jvmRssBytes=19)], policy), [])
        self.assertEqual(len(compare([dict(runId='synthetic', jvmRssBytes=20)], policy)), 1)

    def test_policy_binds_the_measured_artifact_and_configuration(self):
        data = dict(artifactSha256='a' * 64, configurationSha256='b' * 64)
        validate_policy_identity(data, data.copy())
        for policy in ({}, dict(data, artifactSha256='c' * 64), dict(data, configurationSha256='d' * 64)):
            with self.subTest(policy=policy), self.assertRaises(ValueError):
                validate_policy_identity(data, policy)

    def test_target_comparison_rejects_partial_policy(self):
        for limits in (None, {}, {'durationMs': 20},
                       {'durationMs': 20, 'artifactBytes': 20}):
            with self.subTest(limits=limits), self.assertRaises(ValueError):
                validate_policy_coverage(dict(schemaVersion=1, limits=limits))
        validate_policy_coverage(dict(schemaVersion=1, limits={
            'durationMs': 20, 'artifactBytes': 30, 'jvmRssBytes': 40}))

    def test_approved_policy_comparison(self):
        runs = [dict(runId='synthetic', durationMs=20)]
        self.assertEqual(compare(runs, dict(schemaVersion=1, limits=dict(durationMs=20))), [])
        self.assertEqual(len(compare(runs, dict(schemaVersion=1, limits=dict(durationMs=19)))), 1)

    def test_invalid_policy_and_missing_metrics(self):
        for limits in ({}, {'unknown': 1}, {'durationMs': -1}, {'durationMs': True}):
            with self.subTest(limits=limits), self.assertRaises(ValueError):
                compare([], dict(schemaVersion=1, limits=limits))
        with self.assertRaises(KeyError):
            compare([dict(runId='synthetic')], dict(schemaVersion=1, limits=dict(durationMs=1)))
