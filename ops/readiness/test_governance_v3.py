import unittest
import json
from governance_v3 import ROOT, project


class ScopeTest(unittest.TestCase):
    def test_no_scope_promotion(self):
        registry = json.loads((ROOT / 'ops/readiness/requirements.json').read_text(encoding='utf-8-sig'))
        gates = [{'id': g['id'], 'status': 'NOT_AUTHORIZED'} for g in registry['gates']]
        result = project({'gates': gates, 'release': 'BLOCKED'})
        self.assertEqual(result['gates'], gates)
        self.assertEqual(result['release'], 'BLOCKED')
        self.assertIn('Paper Studio', result['productScope'])

    def test_incomplete_inventory_rejected(self):
        with self.assertRaises(ValueError):
            project({'gates': []})


if __name__ == '__main__':
    unittest.main()
