import hashlib
import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

spec = importlib.util.spec_from_file_location("history", Path(__file__).with_name("audit_paper_history.py"))
history = importlib.util.module_from_spec(spec)
spec.loader.exec_module(history)


class HistoryTests(unittest.TestCase):
    def test_retained_snapshot_requires_exact_bytes_and_git_identity(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path = root / history.RETAINED_PATH
            path.parent.mkdir(parents=True)
            data = b"synthetic retained snapshot"
            path.write_bytes(data)
            digest = hashlib.sha256(data).hexdigest()
            blob = hashlib.sha1(b"blob " + str(len(data)).encode("ascii") + bytes(1) + data).hexdigest()
            self.assertEqual(history.verify_retained_snapshot(root, digest, blob)["custody"], "UNVERIFIED")
            path.write_bytes(data + b"tampered")
            with self.assertRaises(ValueError):
                history.verify_retained_snapshot(root, digest, blob)
            path.write_bytes(data)
            with self.assertRaises(ValueError):
                history.verify_retained_snapshot(root, digest, "0" * 40)
            path.unlink()
            with self.assertRaises(ValueError):
                history.verify_retained_snapshot(root, digest, blob)

    def test_archive_match_requires_exact_bytes(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            data = b"synthetic historical snapshot"
            with zipfile.ZipFile(root / "snapshot.zip", "w") as archive:
                archive.writestr("snapshot/" + history.search.NAME, data)
            old = history.search.EXPECTED
            try:
                history.search.EXPECTED = hashlib.sha256(data).hexdigest()
                self.assertEqual(len(history.search.search(root)["matches"]), 1)
                history.search.EXPECTED = "0" * 64
                self.assertEqual(history.search.search(root)["matches"], [])
            finally:
                history.search.EXPECTED = old
