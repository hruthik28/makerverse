import copy
import unittest

from evaluate import ROOT, load
from validate_offline import validate


class OfflineInventoryTests(unittest.TestCase):
    def test_baseline_and_incomplete_or_failed_checks(self):
        report = load(ROOT / 'docs/evidence/ai-only-20261219/focused-checks.json')
        self.assertTrue(validate(report))
        incomplete = copy.deepcopy(report)
        incomplete['checks'].pop()
        with self.assertRaises(ValueError):
            validate(incomplete)
        failed = copy.deepcopy(report)
        failed['checks'][0]['exitCode'] = 1
        with self.assertRaises(ValueError):
            validate(failed)
        mismatch = copy.deepcopy(report)
        mismatch['checks'][0]['command'][-1] = 'unrelated'
        with self.assertRaises(ValueError):
            validate(mismatch)
