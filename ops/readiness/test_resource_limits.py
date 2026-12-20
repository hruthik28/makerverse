import unittest

from evaluate_resource_limits import compare


class ResourceLimitTests(unittest.TestCase):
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
