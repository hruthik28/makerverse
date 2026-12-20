import importlib.util
from pathlib import Path
import unittest

HERE = Path(__file__).resolve().parent

def module(name):
    spec = importlib.util.spec_from_file_location(name, HERE/(name+'.py'))
    result = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(result)
    return result

measure = module('measure')
dependencies = module('dependencies')

class MeasurementTests(unittest.TestCase):
    def test_nearest_rank(self):
        self.assertEqual(measure.quantiles([4, 1, 3, 2]), {'p50':2,'p95':4,'p99':4})
        self.assertEqual(measure.quantiles([]), {})

    def test_tree_distinguishes_direct_and_transitive(self):
        tree = '+- a:b:jar:1:compile\n|  \\- c:d:jar:2:runtime\n\\- e:f:jar:3:compile\n'
        parsed = dependencies.parse_tree(tree)
        self.assertTrue(parsed[('a:b','1')])
        self.assertFalse(parsed[('c:d','2')])
        self.assertTrue(parsed[('e:f','3')])

    def test_refuses_unowned_database(self):
        with self.assertRaises(ValueError):
            measure.owned_database('production', 'default')

if __name__ == '__main__': unittest.main()
