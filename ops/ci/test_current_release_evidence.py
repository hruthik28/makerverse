import unittest

from current_release_evidence import latest_run, merge_local


class FakeAPI:
    def __init__(self, runs, total=None):
        self.runs = runs
        self.total = len(runs) if total is None else total

    def get(self, _):
        return {'total_count': self.total, 'workflow_runs': self.runs}


class EvidenceRenewalTests(unittest.TestCase):
    def test_latest_run_cannot_hide_a_new_failure(self):
        base = dict(head_sha='a' * 40, head_branch='main', event='push',
                    created_at='2026-01-01T00:00:00Z', status='completed',
                    conclusion='success', id=1, run_attempt=1)
        later = dict(base, id=2, conclusion='failure')
        with self.assertRaises(ValueError):
            latest_run(FakeAPI([base, later]), 'ci.yml', 'a' * 40)
        self.assertEqual(latest_run(FakeAPI([base]), 'ci.yml', 'a' * 40), ('1', 1))
        with self.assertRaises(ValueError):
            latest_run(FakeAPI([base], total=2), 'ci.yml', 'a' * 40)

    def test_renewal_preserves_external_records_and_rejects_promotion(self):
        original = dict(records=[dict(id='old', gate='local', scope='local'),
                                 dict(id='target', gate='target', scope='target', status='BLOCKED_EXTERNAL_EVIDENCE')])
        local = dict(id='new', gate='local', scope='local', status='PASS_LOCAL')
        result = merge_local(original, dict(records=[local]))
        self.assertEqual(result['records'][1], original['records'][1])
        self.assertEqual(original['records'][0]['id'], 'old')
        for invalid in (dict(local, scope='target'), dict(local, gate='target'),
                        dict(local, status='PASS_TARGET')):
            with self.assertRaises(ValueError):
                merge_local(original, dict(records=[invalid]))


if __name__ == '__main__':
    unittest.main()
