import unittest

from evaluate_resource_limits import APPROVED_VALUES, approved_values, compare


class ResourceLimitTests(unittest.TestCase):
    def setUp(self):
        self.policy = dict(schemaVersion=2, approvedValues=dict(APPROVED_VALUES))
        self.run = dict(runId='synthetic', durationMs=30000, artifactBytes=10 * 1024**2,
                        placements=2000, concurrency=2, jvmRssBytes=699,
                        containerLimitBytes=1000)

    def test_approved_policy_comparison(self):
        self.assertEqual(compare([self.run], self.policy), [])
        for metric, value in (('durationMs', 30001), ('artifactBytes', 10 * 1024**2 + 1),
                              ('placements', 2001), ('concurrency', 3),
                              ('jvmRssBytes', 700)):
            with self.subTest(metric=metric):
                self.assertEqual(compare([dict(self.run, **{metric: value})], self.policy)[0]['metric'], metric)

    def test_requires_all_ten_exact_approved_values(self):
        for key in APPROVED_VALUES:
            values = dict(APPROVED_VALUES)
            del values[key]
            with self.subTest(missing=key), self.assertRaises(ValueError):
                approved_values(values)
            values[key] = APPROVED_VALUES[key] + 1
            with self.subTest(changed=key), self.assertRaises(ValueError):
                approved_values(values)
        for policy in ({}, dict(schemaVersion=1, limits=dict(durationMs=30000)),
                       dict(schemaVersion=2, approvedValues=dict(APPROVED_VALUES, concurrentExports=True))):
            with self.subTest(policy=policy), self.assertRaises(ValueError):
                compare([self.run], policy)

    def test_rejects_missing_nonfinite_and_empty_measurements(self):
        with self.assertRaises(ValueError):
            compare([], self.policy)
        with self.assertRaises(KeyError):
            compare([dict(runId='missing')], self.policy)
        for value in (float('nan'), float('inf'), 0, True):
            with self.subTest(value=value), self.assertRaises(ValueError):
                compare([dict(self.run, jvmRssBytes=value)], self.policy)


if __name__ == '__main__':
    unittest.main()
