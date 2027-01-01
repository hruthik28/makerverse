import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

from verify_backup_archive import verify_archive


class BackupArchiveTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.path = Path(self.directory.name) / "backup.dump"
        self.data = b"PGDMP" + b"synthetic archive bytes" * 1000
        self.path.write_bytes(self.data)
        self.pin = hashlib.sha256(self.data).hexdigest()

    def test_catalogue_receives_archive_from_start_without_restoration(self):
        command = (sys.executable, "-c",
                   "import sys; sys.exit(0 if sys.stdin.buffer.read(5) == b'PGDMP' else 1)")
        result = verify_archive(self.path, self.pin.upper(), command)
        self.assertTrue(result["hashVerified"])
        self.assertTrue(result["catalogueReadable"])
        self.assertFalse(result["restoreVerified"])
        self.assertFalse(result["authorityVerified"])

    def test_rejects_wrong_pin_and_non_custom_archive_before_invoking_tool(self):
        with patch("verify_backup_archive.subprocess.run") as run:
            for pin in ("0" * 64, "not-a-hash"):
                with self.assertRaises(ValueError):
                    verify_archive(self.path, pin)
            self.path.write_bytes(b"not a custom archive")
            with self.assertRaises(ValueError):
                verify_archive(self.path, hashlib.sha256(self.path.read_bytes()).hexdigest())
            run.assert_not_called()

    def test_rejects_unreadable_catalogue_and_changed_file(self):
        with patch("verify_backup_archive.subprocess.run",
                   return_value=subprocess.CompletedProcess([], 1)):
            with self.assertRaises(ValueError):
                verify_archive(self.path, self.pin)
        def mutate(*args, **kwargs):
            self.path.write_bytes(self.data + b"changed")
            return subprocess.CompletedProcess([], 0)
        with patch("verify_backup_archive.subprocess.run", side_effect=mutate):
            with self.assertRaises(ValueError):
                verify_archive(self.path, self.pin)

    def test_rejects_hardlinked_archive(self):
        try:
            os.link(self.path, self.path.with_name("linked.dump"))
        except OSError:
            self.skipTest("Hard links unavailable")
        with self.assertRaises(ValueError):
            verify_archive(self.path, self.pin)


if __name__ == "__main__":
    unittest.main()
