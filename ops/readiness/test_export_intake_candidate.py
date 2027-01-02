"""Disposable journal tests. No managed pin or authority is provisioned."""
import hashlib
import json
from pathlib import Path
import tempfile
import time
import unittest

from export_intake_candidate import export_candidate
from receipt_journal import append_receipt, canonical


class CandidateExportTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.db = self.root / "journal.sqlite"
        self.report_path = self.root / "report.json"
        self.candidate = {"schemaVersion": 1, "records": []}
        context = {"earliestUtc": "2027-01-02T12:00:00+00:00", "records": [],
                   "candidateEvidenceSha256": hashlib.sha256(canonical(self.candidate)).hexdigest()}
        journal = append_receipt(self.db, [], [], context, time.monotonic_ns() + 10**10, "0" * 64)
        self.head = journal["sha256"]
        self.report = {"status": "VERIFIED_FOR_INTAKE", "records": [], "transitions": [],
                       "journal": journal, "candidateEvidenceForReview": self.candidate}
        self.save()

    def save(self):
        self.report_path.write_text(json.dumps(self.report), encoding="utf8")

    def export(self, name="candidate.json", head=None):
        export_candidate(self.root, self.report_path, self.db, head or self.head, name)

    def test_export_requires_checkpoint_and_does_not_overwrite(self):
        self.export()
        self.assertEqual(json.loads((self.root / "candidate.json").read_text()), self.candidate)
        with self.assertRaises(FileExistsError):
            self.export()
        with self.assertRaises(ValueError):
            self.export("other.json", "f" * 64)
        with self.assertRaises(ValueError):
            self.export("../outside.json")

    def test_malformed_report_is_rejected(self):
        self.report_path.write_text("[]", encoding="utf8")
        with self.assertRaises(ValueError):
            self.export()
        self.assertFalse((self.root / "candidate.json").exists())

    def test_modified_report_and_candidate_are_rejected(self):
        self.report["candidateEvidenceForReview"] = {"schemaVersion": 1, "records": [{"id": "altered"}]}
        self.save()
        with self.assertRaises(ValueError):
            self.export()
        self.report["candidateEvidenceForReview"] = self.candidate
        self.report["transitions"] = [{"gate": "paper-activation"}]
        self.save()
        with self.assertRaises(ValueError):
            self.export()
        self.assertFalse((self.root / "candidate.json").exists())


if __name__ == "__main__":
    unittest.main()
