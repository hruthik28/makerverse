import importlib.util
from pathlib import Path
import tempfile
import unittest

import closure


class ClosureTests(unittest.TestCase):
    def test_investigations_cover_exact_nonlocal_inventory(self):
        assessment = closure.load(closure.ROOT / closure.ASSESS / 'assessment.json')
        mapping = closure.load(closure.HERE / 'investigations.json')
        self.assertEqual(set(mapping), {g['id'] for g in assessment['gates'] if g['after'] != 'PASS_LOCAL'})
        self.assertEqual(len(assessment['gates']), 43)
        self.assertEqual(len(assessment['requests']), 18)
        for values in mapping.values():
            self.assertEqual(len(values), 5)
            self.assertTrue(all(values))
            self.assertTrue((closure.ROOT / values[1]).is_file())

    def test_inventory_rejects_mutation_extra_and_traversal(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            p = root / 'evidence.txt'
            p.write_text('original', encoding='utf-8')
            row = dict(path=p.name, bytes=p.stat().st_size, sha256=closure.sha(p))
            manifest = dict(artifacts=[row])
            closure.verify_inventory(root, manifest)
            p.write_text('modified', encoding='utf-8')
            with self.assertRaises(ValueError):
                closure.verify_inventory(root, manifest)
            p.write_text('original', encoding='utf-8')
            extra = root / 'extra'
            extra.write_text('extra', encoding='utf-8')
            with self.assertRaises(ValueError):
                closure.verify_inventory(root, manifest)
            extra.unlink()
            for bad in ('../evidence.txt', str(p)):
                with self.assertRaises(ValueError):
                    closure.verify_inventory(root, dict(artifacts=[dict(row, path=bad)]))

    def test_percentiles_use_nearest_rank(self):
        import latency
        self.assertEqual(latency.percentiles([]), {})
        self.assertEqual(latency.percentiles(list(range(1, 21))), dict(p50=10, p95=19, p99=20))
