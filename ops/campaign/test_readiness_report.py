import json
from pathlib import Path
import shutil
import tempfile
import unittest

import readiness_report as report


class CampaignRecordTests(unittest.TestCase):
    def test_published_record(self):
        report.verify(Path(__file__).resolve().parents[2])

    def test_manifest_rejects_modified_record(self):
        root = Path(__file__).resolve().parents[2]
        with tempfile.TemporaryDirectory() as temp:
            copy = Path(temp)
            for name in (*report.FILES, report.MANIFEST):
                target = copy / name
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(root / name, target)
            (copy / report.FILES[0]).write_bytes(b"modified")
            with self.assertRaisesRegex(ValueError, "Manifest mismatch"):
                report.verify(copy)


if __name__ == "__main__":
    unittest.main()
