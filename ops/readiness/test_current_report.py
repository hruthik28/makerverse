"""Check the published current package when present and its generation guards."""
from pathlib import Path
import unittest
from unittest.mock import patch

import build_current_report as report


class CurrentReportTests(unittest.TestCase):
    def test_run_reference_must_match_receipt(self):
        with patch.object(report, 'load', return_value={'runId': '123'}):
            with self.assertRaisesRegex(ValueError, 'URL mismatch'):
                report.generate('https://github.com/hruthik28/makerverse/actions/runs/456')

    def test_published_package(self):
        index = report.ROOT / report.INDEX
        manifest = report.ROOT / report.MANIFEST
        self.assertEqual(index.exists(), manifest.exists(), 'Incomplete current evidence package')
        if index.exists():
            self.assertTrue(report.verify())


if __name__ == '__main__':
    unittest.main()
