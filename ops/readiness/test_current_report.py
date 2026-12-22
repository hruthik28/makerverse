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
            self.assertTrue(report.verify(historical=True))

    def test_current_verification_rejects_different_source(self):
        if (report.ROOT / report.MANIFEST).exists():
            with patch.object(report, 'source_identity', return_value='source-set-sha256:' + '0' * 64):
                with self.assertRaisesRegex(ValueError, 'identity mismatch'):
                    report.verify()


if __name__ == '__main__':
    unittest.main()
