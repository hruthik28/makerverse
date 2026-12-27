import copy
import unittest

import book_brick_scope as scope
import readiness


class ScopeTests(unittest.TestCase):
    def test_governing_inventory_is_preserved(self):
        original = readiness.inventory()
        before = copy.deepcopy(original)
        result = scope.project_scope(original)
        self.assertEqual(original, before)
        self.assertEqual(len(result['gates']), len(original['gates']))
        self.assertEqual([(r['id'], r['authoritativeStatus']) for r in result['gates']],
                         [(r['id'], r['status']) for r in original['gates']])
        rows = {r['id']: r for r in result['gates']}
        self.assertTrue(all(rows[k]['scope'] == 'DEFERRED' for k in scope.PAPER))
        self.assertTrue(all(rows[k]['scope'] == 'OUT_OF_SCOPE' for k in scope.SHARED))
        self.assertEqual(rows['password-csrf-and-authorization']['scope'], 'APPLICABLE')
        self.assertEqual(rows['release']['scope'], 'APPLICABLE')
        self.assertEqual(result['productionDecision'], 'NO_GO')
        self.assertEqual(result['authorization'], 'NOT_GRANTED')

    def test_rejects_duplicate_and_missing_governing_gates(self):
        report = readiness.inventory()
        duplicate = copy.deepcopy(report)
        duplicate['gates'].append(duplicate['gates'][0])
        with self.assertRaises(ValueError):
            scope.project_scope(duplicate)
        missing = copy.deepcopy(report)
        missing['gates'] = [r for r in missing['gates'] if r['id'] != 'paper-history']
        with self.assertRaises(ValueError):
            scope.project_scope(missing)


if __name__ == '__main__':
    unittest.main()
