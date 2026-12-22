import copy
import datetime as dt
import unittest
from unittest.mock import patch

import evaluate_residual as evaluator


class ResidualInventoryTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.report = evaluator.load(evaluator.ROOT / evaluator.FOCUSED)
        cls.audit = evaluator.load(evaluator.ROOT / evaluator.AUDIT)
        cls.identity = cls.report['sourceIdentityBeforeRun']
        cls.now = evaluator.timestamp(cls.report['endUtc']) + dt.timedelta(minutes=1)

    def validate(self, report, audit):
        with patch.object(evaluator, 'committed_identities', return_value=(self.identity, 'unused')):
            return evaluator.validate_inventory(evaluator.ROOT, report, audit, self.identity, self.now, 86400)

    def test_complete_inventory(self):
        self.assertTrue(self.validate(self.report, self.audit))

    def test_rejects_incomplete_or_skipped_checks(self):
        for change in ('missing', 'skipped', 'failed', 'hash', 'cleanup'):
            with self.subTest(change=change):
                report = copy.deepcopy(self.report)
                if change == 'missing':
                    report['checks'].pop()
                elif change == 'skipped':
                    report['checks'][0]['skipped'] = 1
                elif change == 'failed':
                    report['checks'][0]['exitCode'] = 1
                elif change == 'hash':
                    report['historicalAuditSha256'] = '0' * 64
                else:
                    report['cleanupVerified'] = False
                with self.assertRaises(ValueError):
                    self.validate(report, self.audit)

    def test_rejects_altered_historical_anchor(self):
        audit = copy.deepcopy(self.audit)
        audit['references'][0]['anchors']['RUN-SHA256SUMS.txt'] = '0' * 64
        with self.assertRaises(ValueError):
            self.validate(self.report, audit)

    def test_rejects_expired_inventory(self):
        with patch.object(evaluator, 'committed_identities', return_value=(self.identity, 'unused')):
            with self.assertRaises(ValueError):
                evaluator.validate_inventory(evaluator.ROOT, self.report, self.audit, self.identity,
                                             self.now + dt.timedelta(days=2), 86400)


if __name__ == '__main__':
    unittest.main()
