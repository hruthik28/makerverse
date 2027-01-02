import copy
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import threading
import unittest

from evaluate import ROOT, load, sha
from operations import configuration, migrations, operational_log, playwright_summary, validation_migration_counts


def successful_playwright_log(count):
    return '\n'.join(f'  ok  {i} tests\\example.spec.ts:1:1 ÃƒÂ¢Ã¢â€šÂ¬Ã‚Âº test' for i in range(1, count + 1)) + f'\n  {count} passed (1.1m)\n'


class OperationsTests(unittest.TestCase):
    def setUp(self):
        self.config = load(ROOT / 'ops/readiness/local-config.json')

    def test_playwright_summary_requires_complete_success(self):
        for count in (20, 27, 33):
            with self.subTest(count=count):
                self.assertEqual(playwright_summary(successful_playwright_log(count)), count)
        valid = successful_playwright_log(3)
        invalid = [valid.replace('3 passed (1.1m)', '1 failed\n  2 passed (1.1m)'),
                   valid.replace('3 passed (1.1m)', '1 skipped\n  3 passed (1.1m)'),
                   valid.replace('3 passed (1.1m)', '1 interrupted\n  3 passed (1.1m)'),
                   valid.replace('3 passed (1.1m)', '1 flaky\n  3 passed (1.1m)'),
                   valid.replace('  ok  2 tests', '  -  2 tests'),
                   valid.replace('3 passed (1.1m)', '4 passed (1.1m)'),
                   valid.replace('3 passed (1.1m)', '3 passed'),
                   valid.split('  3 passed')[0], '3 passed (1.1m)',
                   valid + '  3 passed (1.1m)\n', '']
        for log in invalid:
            with self.subTest(log=log), self.assertRaises(ValueError):
                playwright_summary(log)
        self.assertEqual(playwright_summary('\x1b[32m' + valid + '\x1b[0m'), 3)

    def test_validation_migration_counts_match_reviewed_catalog(self):
        validation_migration_counts('Successfully validated 21 migrations', 21)
        for text in ('', 'Successfully validated 19 migrations',
                     'Successfully validated 21 migrations\nSuccessfully validated 20 migrations'):
            with self.subTest(text=text), self.assertRaises(ValueError):
                validation_migration_counts(text, 21)

    def test_configuration_rejects_unsafe_values(self):
        configuration(self.config)
        for field, value in [('proxyCidrs', ['0.0.0.0/0']), ('proxyCidrs', ['::/0']),
                             ('proxyCidrs', ['invalid']), ('secretReferences', ['secret-value']),
                             ('clock', 'unfenced'), ('paperRuntime', True)]:
            config = copy.deepcopy(self.config)
            config[field] = value
            with self.subTest(field=field, value=value), self.assertRaises(ValueError):
                configuration(config)

    def test_sql_preflight_requires_every_catalog_version(self):
        import re
        catalog = load(ROOT / 'ops/readiness/migrations.json')
        expected = {re.match(r'V([0-9]+)__', item['file']).group(1) for item in catalog}
        sql = (ROOT / 'ops/postgres/verify-migrations.sql').read_text(encoding='utf-8')
        actual = re.findall(r"\('([0-9]+)'\)", sql)
        self.assertEqual(len(actual), len(set(actual)))
        self.assertEqual(set(actual), expected)

    def test_catalog_rejects_changed_and_missing_migrations(self):
        catalog = load(ROOT / 'ops/readiness/migrations.json')
        migrations(ROOT, catalog)
        changed = copy.deepcopy(catalog)
        changed[0]['sha256'] = '0' * 64
        with self.assertRaises(ValueError):
            migrations(ROOT, changed)
        with self.assertRaises(ValueError):
            migrations(ROOT, catalog[:-1])

    def test_missing_probe_and_changed_log_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            folder = Path(directory)
            log = folder / 'log'
            log.write_text('partial regression', encoding='utf-8')
            from evaluate import source_identity
            identity = source_identity()
            record = dict(exitCode=0, logSha256=sha(log), sourceIdentityBeforeRun=identity,
                          sourceIdentityAfterRun=identity)
            path = folder / 'run.json'
            path.write_text(json.dumps(record), encoding='utf-8')
            with self.assertRaises(ValueError):
                operational_log(ROOT, path, log)
            log.write_text('modified', encoding='utf-8')
            with self.assertRaises(ValueError):
                operational_log(ROOT, path, log)

    def test_bounded_failure_simulations(self):
        # Admission and quota simulations do not exhaust host resources.
        slots = threading.BoundedSemaphore(1)
        self.assertTrue(slots.acquire(blocking=False))
        self.assertFalse(slots.acquire(blocking=False))
        slots.release()
        self.assertTrue(slots.acquire(blocking=False))
        slots.release()
        with tempfile.TemporaryDirectory() as directory:
            file = Path(directory) / 'bounded-output'
            quota = 8
            def write(data):
                if len(data) > quota:
                    raise OSError('simulated disk quota')
                file.write_bytes(data)
            with self.assertRaises(OSError):
                write(b'x' * 9)
            self.assertFalse(file.exists())
            write(b'ok')
            self.assertEqual(file.read_bytes(), b'ok')
        with self.assertRaises(subprocess.TimeoutExpired):
            subprocess.run([sys.executable, '-c', 'import time; time.sleep(2)'],
                           timeout=0.1, capture_output=True, check=True)

    def test_live_probe_requires_application_pool_and_memory_evidence(self):
        from evaluate import source_identity
        identity = source_identity()
        probe = dict(probeVersion=3, liveness=200, readiness=200, database=200,
                     liveWithoutDatabase=200, readyWithoutDatabase=503, readyAfterRestart=200,
                     connectionLimitRejected=True, slowQueryTimedOut=True,
                     applicationPoolBlockedConnections=10, readyUnderPoolExhaustion=500,
                     readyAfterPoolRecovery=200, memoryPressureAllocatedBytes=16777216,
                     memoryCurrentBeforeBytes=100000000, memoryCurrentDuringBytes=116000000,
                     readyUnderMemoryPressure=200, readyAfterMemoryPressure=200)
        with tempfile.TemporaryDirectory() as directory:
            folder = Path(directory)
            log = folder / 'regression.log'
            run = folder / 'run.json'
            markers = (f"Successfully validated {len(load(ROOT / 'ops/readiness/migrations.json'))} migrations\nDisposable backup failure-path tests passed\n"
                       'Disposable cross-cluster failure-path tests passed\nVolume makerverse-e2e-\n'
                       + successful_playwright_log(27))
            def write(data):
                log.write_text(markers + 'OperationalProbe ' + json.dumps(data) + '\n', encoding='utf-8')
                run.write_text(json.dumps(dict(exitCode=0, logSha256=sha(log), sourceIdentityBeforeRun=identity,
                                               sourceIdentityAfterRun=identity)), encoding='utf-8')
            write(probe)
            self.assertEqual(operational_log(ROOT, run, log, require_failure_probes=True), probe)
            for key, value in [('probeVersion', 2), ('applicationPoolBlockedConnections', 9),
                               ('readyUnderPoolExhaustion', 200), ('memoryPressureAllocatedBytes', 0),
                               ('readyAfterMemoryPressure', 503)]:
                with self.subTest(key=key):
                    write(dict(probe, **{key: value}))
                    with self.assertRaises(ValueError):
                        operational_log(ROOT, run, log, require_failure_probes=True)
