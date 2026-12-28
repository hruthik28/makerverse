import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from capacity_profile import validate
from evaluate import timestamp


class CapacityProfileTests(unittest.TestCase):
    def test_requires_measured_25_user_workflows_and_bound_artifacts(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            raw = root / 'raw.txt'
            raw.write_text('synthetic test fixture', encoding='utf-8')
            ref = dict(path=raw.name, sha256=hashlib.sha256(raw.read_bytes()).hexdigest())
            evidence = {key: ref for key in ('save', 'retrieval', 'generation', 'exports',
                                             'load', 'database', 'recovery', 'isolation')}
            data = dict(schemaVersion=1, sourceIdentity='test-source', environmentId='test-target',
                authorizationReference='test-auth', observedAt='2026-12-20T00:00:00Z',
                profile='realistic-workflows', activeUsers=25, durationSeconds=10,
                throughput=dict(sustained=2, burst=3), latencyMs=dict(p50=10,p95=20,p99=30),
                errors=0, timeouts=0, cpuPercent=50, memoryPeakBytes=100,
                database=dict(peakConnections=10, connectionLimit=20, saturationObserved=False),
                queue='observed', recoveryVerified=True, isolationVerified=True, evidence=evidence)
            path = root / 'profile.json'
            when = timestamp('2026-12-20T01:00:00Z')
            def check():
                path.write_text(json.dumps(data), encoding='utf-8')
                return validate(root, path, 'test-source', 'test-target', 'test-auth', when, 25)
            self.assertTrue(check())
            for key, value in [('activeUsers', 24), ('isolationVerified', False),
                               ('latencyMs', dict(p50=30,p95=20,p99=10)), ('evidence', {}),
                               ('database', dict(peakConnections=10, connectionLimit=20, saturationObserved=True)),
                               ('database', dict(peakConnections=20, connectionLimit=20, saturationObserved=False)),
                               ('database', dict(peakConnections=21, connectionLimit=20, saturationObserved=False))]:
                original = data[key]
                data[key] = value
                with self.assertRaises(ValueError):
                    check()
                data[key] = original
