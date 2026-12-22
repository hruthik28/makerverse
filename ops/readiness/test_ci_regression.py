"""Tests for source-bound regression receipts and gate isolation."""
import copy
from pathlib import Path
import unittest
from unittest.mock import patch

import ci_regression as ci
from evaluate import evaluate
import datetime as dt


class ReceiptTests(unittest.TestCase):
    def setUp(self):
        self.identity = 'source-set-sha256:' + 'a' * 64
        cases = sorted(f'{ci.SPECS[i % len(ci.SPECS)]}:{0:020x}-{i:020x}:default' for i in range(24))
        self.record = dict(schemaVersion=1, repository='hruthik28/makerverse', runId='123',
                           sourceCommit='b' * 40, sourceIdentity=self.identity,
                           sourceIdentityAfterRun=self.identity, toolIdentity='c' * 64,
                           startUtc='2026-12-20T00:00:00Z', endUtc='2026-12-20T01:00:00Z',
                           exitCode=0, cleanupVerified=True, stages=list(ci.STAGES),
                           backend={'ordinary': {'pkg.RequiredTest': 300},
                                    'PaperProjectHttpPostgresIntegrationTest': {'pkg.PaperProjectHttpPostgresIntegrationTest': 1},
                                    'CursorProjectListingPostgresIntegrationTest': {'pkg.CursorProjectListingPostgresIntegrationTest': 1}},
                           browser=dict(discovered=cases, passed=cases))
        self.gate = dict(id='local', kind='local', tests=['RequiredTest'],
                         browserTests=['auth-flow.spec.ts'])
        self.patches = [patch.object(ci, 'committed_identities', return_value=(self.identity, 'c' * 64)),
                        patch.object(ci, 'working_tool_identity', return_value='c' * 64)]
        for p in self.patches:
            p.start()
            self.addCleanup(p.stop)

    def test_valid_local_gate(self):
        self.assertTrue(ci.validate(Path('.'), self.record, self.identity, self.gate))

    def test_stale_missing_and_tampered_results_fail(self):
        for field, value in [('sourceIdentity', 'old'), ('sourceIdentityAfterRun', 'old'),
                             ('toolIdentity', 'd' * 64), ('exitCode', 1),
                             ('cleanupVerified', False), ('stages', []), ('backend', {})]:
            with self.subTest(field=field):
                record = copy.deepcopy(self.record)
                record[field] = value
                with self.assertRaises(ValueError):
                    ci.validate(Path('.'), record, self.identity, self.gate)
        record = copy.deepcopy(self.record)
        record['browser']['passed'] = []
        with self.assertRaises(ValueError):
            ci.validate(Path('.'), record, self.identity, self.gate)

    def test_gate_scope_and_required_tests(self):
        for gate in [dict(self.gate, kind='target'), dict(self.gate, kind='owner'),
                     dict(self.gate, implemented=False), dict(self.gate, offlineValidation=True),
                     dict(self.gate, tests=['MissingTest']), dict(self.gate, browserTests=['missing.spec.ts'])]:
            with self.assertRaises(ValueError):
                ci.validate(Path('.'), self.record, self.identity, gate)

    def test_browser_skips_and_retries_fail(self):
        def report(status, results):
            return dict(errors=[], suites=[dict(specs=[
                dict(file=f, id=f'{i:040x}', tests=[dict(projectName='', expectedStatus='passed',
                                                       status=status, results=results)])
                for i, f in enumerate(ci.SPECS)], suites=[])])
        for status, results in [('skipped', []), ('expected', [dict(status='passed', retry=1)])]:
            with self.assertRaises(ValueError):
                ci.browser_cases(report(status, results))


if __name__ == '__main__':
    unittest.main()
