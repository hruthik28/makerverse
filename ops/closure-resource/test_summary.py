import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('summary', Path(__file__).with_name('summarize-local.py'))
summary = importlib.util.module_from_spec(spec)
spec.loader.exec_module(summary)


class SummaryTests(unittest.TestCase):
    def test_rejects_incomplete_measurements(self):
        with self.assertRaises(ValueError):
            summary.summarize([])
        with self.assertRaises(ValueError):
            summary.summarize([dict(schemaVersion=2, format='CSV', placements=2000, correctnessVerified=True)])
