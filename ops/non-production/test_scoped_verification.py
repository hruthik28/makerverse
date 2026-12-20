"""Boundary tests for the standalone scoped verification runner."""
import hashlib
import contextlib
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import run_scoped_verification as runner


class ScopedVerificationTests(unittest.TestCase):
    def test_accepts_only_the_exact_sealed_prefix(self):
        prefix = b"historical status\n"
        entry = {"bytes": len(prefix), "sha256": hashlib.sha256(prefix).hexdigest()}
        self.assertEqual(runner.verified_prefix(prefix + b"later update", entry), prefix)
        for data in (b"changed status\n", prefix[:-1], b"X" + prefix):
            with self.assertRaises(ValueError):
                runner.verified_prefix(data, entry)
        runner.validate_current({"applicationAndTests": "a" * 64}, "a" * 64)
        for expected in ("b" * 64, "invalid"):
            with self.assertRaises(ValueError):
                runner.validate_current({"applicationAndTests": "a" * 64}, expected)
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "source").write_bytes(b"first")
            with patch.multiple(runner, SOURCE_FILES=("source",), ADDITIONAL_INPUTS=("extra",)):
                identity = runner.source_identity(root)
                self.assertIsNone(identity["additionalInputs"])
                runner.validate_current(identity, identity["applicationAndTests"])
                (root / "source").write_bytes(b"second")
                with self.assertRaisesRegex(ValueError, "identity mismatch"):
                    runner.validate_current(runner.source_identity(root), identity["applicationAndTests"])

    def test_snapshot_rejects_inputs_outside_workspace(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory) / "workspace"
            root.mkdir()
            with self.assertRaisesRegex(ValueError, "outside workspace"):
                runner.copy_file(root, Path(directory) / "snapshot", "../private")
            with self.assertRaises(FileNotFoundError):
                runner.historical_manifest(root)
            with self.assertRaises(FileNotFoundError):
                runner.prepare_snapshot(root, Path(directory) / "snapshot")
        data = b"historical blob"
        object_id = hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()
        self.assertEqual(runner.verified_blob(data, object_id), data)
        with self.assertRaisesRegex(ValueError, "blob identity"):
            runner.verified_blob(data + b"changed", object_id)

    def test_report_distinguishes_unavailable_and_failed_integrity(self):
        current = {"applicationAndTests": "a" * 64}
        for error, status, reason in (
            (runner.HistoricalMaterialUnavailable("PINNED_MANIFEST_UNAVAILABLE"),
             "HISTORICAL_PROVENANCE_UNRESOLVED", "PINNED_MANIFEST_UNAVAILABLE"),
            (ValueError("identity mismatch"), "FAILED", "HISTORICAL_INTEGRITY_ERROR"),
        ):
            report = {"currentValidation": "NOT_RUN", "historicalStatus": "NOT_RUN",
                      "historicalChecks": "NOT_RUN"}
            with patch.object(runner, "source_identity", return_value=current), \
                 patch.object(runner, "prepare_snapshot", side_effect=error), \
                 contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(runner.verify(Path("."), "a" * 64, report), 1)
            self.assertEqual(report["currentValidation"], "PASSED")
            self.assertEqual(report["historicalStatus"], status)
            self.assertEqual(report["historicalChecks"], "NOT_RUN")
            self.assertEqual(report["reason"], reason)
        with tempfile.TemporaryDirectory() as directory:
            manifest = Path(directory) / "docs/evidence/campaign/manifest.json"
            manifest.parent.mkdir(parents=True)
            manifest.write_text('{"scope":"Local non-production fast-track closure"}', encoding="utf8")
            with self.assertRaisesRegex(ValueError, "pin mismatch"):
                runner.historical_manifest(Path(directory))


if __name__ == "__main__":
    unittest.main()
