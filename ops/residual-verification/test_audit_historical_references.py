import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from audit_historical_references import contained, retained


def sha(data):
    return hashlib.sha256(data).hexdigest()


class RetainedReferenceTests(unittest.TestCase):
    def test_rejects_unsafe_paths(self):
        with tempfile.TemporaryDirectory() as tmp:
            for path in ('../outside', '/outside', 'C:/outside', 'a/../../outside'):
                with self.subTest(path=path), self.assertRaises(ValueError):
                    contained(Path(tmp), path)

    def test_rejects_changed_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / 'log').write_bytes(b'original')
            ref = dict(target='log', sha256=sha(b'original'))
            self.assertEqual(retained(ref, root)[1], [sha(b'original')])
            (root / 'log').write_bytes(b'changed')
            with self.assertRaises(ValueError):
                retained(ref, root)

    def test_verifies_manifest_and_members(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            bundle = root / 'bundle'
            bundle.mkdir()
            member = b'original'
            (bundle / 'member').write_bytes(member)
            manifest = json.dumps(dict(files=[dict(path='member', bytes=len(member), sha256=sha(member))])).encode()
            (bundle / 'manifest.json').write_bytes(manifest)
            ref = dict(target='bundle', manifestSha256=sha(manifest))
            self.assertEqual(retained(ref, root)[1], [sha(member)])
            (bundle / 'member').write_bytes(b'tampered')
            with self.assertRaises(ValueError):
                retained(ref, root)
            (bundle / 'manifest.json').write_bytes(b'{}')
            with self.assertRaises(ValueError):
                retained(ref, root)


if __name__ == '__main__':
    unittest.main()
