import unittest

from compare_gate_evaluations import compare, index_gates


class GateComparisonTests(unittest.TestCase):
    def report(self):
        return {'gates': [{'id': f'gate-{n}', 'status': 'PASS_LOCAL'} for n in range(43)]}

    def test_compares_by_id_and_reports_only_real_transitions(self):
        before, after = self.report(), self.report()
        after['gates'].reverse()
        self.assertFalse(any(row['changed'] for row in compare(before, after)))
        after['gates'][0]['status'] = 'BLOCKED_OWNER_DECISION'
        changed = [row for row in compare(before, after) if row['changed']]
        self.assertEqual([(r['id'], r['previous'], r['current']) for r in changed],
                         [('gate-42', 'PASS_LOCAL', 'BLOCKED_OWNER_DECISION')])

    def test_rejects_duplicate_missing_or_different_ids(self):
        invalid = self.report()
        invalid['gates'][0]['id'] = invalid['gates'][1]['id']
        with self.assertRaises(ValueError):
            index_gates(invalid)
        invalid = self.report()
        invalid['gates'].pop()
        with self.assertRaises(ValueError):
            index_gates(invalid)
        other = self.report()
        other['gates'][0]['id'] = 'different'
        with self.assertRaises(ValueError):
            compare(self.report(), other)
