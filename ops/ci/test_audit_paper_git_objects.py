import hashlib
import io
import tempfile
from pathlib import Path
import unittest
from unittest.mock import patch

import audit_paper_git_objects as audit


class GitObjectAuditTests(unittest.TestCase):
    def test_exact_blob_bytes_and_framing(self):
        data = b"paper source\r\n"
        expected = hashlib.sha256(data).hexdigest()
        record = b"a" * 40 + b" blob " + str(len(data)).encode() + b"\n" + data + b"\n"
        counts, matches = audit.scan_stream(io.BytesIO(record), expected)
        self.assertEqual(counts, {"blob": 1})
        self.assertEqual(matches, ["a" * 40])
        self.assertEqual(audit.scan_stream(io.BytesIO(record), "0" * 64)[1], [])
        for invalid in (record[:-1], record[:-3], b"bad header\n"):
            with self.assertRaises(ValueError):
                audit.scan_stream(io.BytesIO(invalid), expected)
        with self.assertRaises(ValueError):
            audit.scan_stream(io.BytesIO(record), "0" * 62)

    def test_manifest_pin_rejects_modified_bytes(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            manifest = root / audit.MANIFEST
            manifest.parent.mkdir(parents=True)
            manifest.write_bytes(b"{}")
            with self.assertRaisesRegex(ValueError, "manifest"):
                audit.expected_hash(root)
            data = ('{"inspectedSourceSha256":{"' + audit.SOURCE + '":"' + "a" * 64 + '"}}').encode()
            manifest.write_bytes(data)
            with patch.object(audit, "MANIFEST_SHA256", hashlib.sha256(data).hexdigest()):
                self.assertEqual(audit.expected_hash(root), "a" * 64)


if __name__ == "__main__":
    unittest.main()
