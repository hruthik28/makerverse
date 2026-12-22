"""Regression tests for strict, console-independent Surefire inventories."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('verify_database', Path(__file__).with_name('verify-database.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class SurefireInventoryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name)

    def report(self, filename, name, count=2, failures=0, errors=0, skipped=0, extra=''):
        cases = ''.join('<testcase name="case%d">%s</testcase>' % (i, extra) for i in range(count))
        (self.directory / filename).write_text(
            '<testsuite name="%s" tests="%d" failures="%d" errors="%d" skipped="%d">%s</testsuite>'
            % (name, count, failures, errors, skipped, cases), encoding='utf-8')

    def test_multiple_reports_match_total(self):
        self.report('TEST-A.xml', 'example.ATest')
        self.report('TEST-B.xml', 'example.BTest', count=3)
        self.assertEqual(module.surefire_inventory(self.directory, 5), {'example.ATest': 2, 'example.BTest': 3})
        with self.assertRaises(RuntimeError):
            module.surefire_inventory(self.directory, 6)

    def test_rejects_skips_failures_retries_and_duplicate_suites(self):
        for kwargs in ({'skipped': 1}, {'failures': 1}, {'errors': 1}, {'extra': '<flakyFailure/>'}):
            with self.subTest(kwargs=kwargs):
                self.report('TEST-A.xml', 'example.ATest', **kwargs)
                with self.assertRaises(RuntimeError):
                    module.surefire_inventory(self.directory, 2)
        self.report('TEST-A.xml', 'example.ATest')
        self.report('TEST-B.xml', 'example.ATest')
        with self.assertRaises(RuntimeError):
            module.surefire_inventory(self.directory, 4)

    def test_rejects_missing_and_malformed_reports(self):
        with self.assertRaises(RuntimeError):
            module.surefire_inventory(self.directory, 0)
        (self.directory / 'TEST-bad.xml').write_text('<testsuite>', encoding='utf-8')
        with self.assertRaises(RuntimeError):
            module.surefire_inventory(self.directory, 1)


if __name__ == '__main__':
    unittest.main()
