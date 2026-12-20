import json
from pathlib import Path
import tempfile
import unittest
from compare import compare

class CompareTests(unittest.TestCase):
    def test_relative_change_and_environment_guard(self):
        with tempfile.TemporaryDirectory() as d:
            a,b=Path(d)/'a.json',Path(d)/'b.json'
            run=dict(browser='1',viewport='1280x800',headless=True,samplesPerScene=24,
                     results=[dict(mode='single',count=10,frameMs=dict(p95=20))])
            a.write_text(json.dumps(run))
            run['results'][0]['frameMs']['p95']=10
            b.write_text(json.dumps(run))
            self.assertEqual(compare([a],[b])[0]['relativeChange'],-.5)
            run['browser']='2';b.write_text(json.dumps(run))
            with self.assertRaises(ValueError): compare([a],[b])

if __name__=='__main__': unittest.main()
