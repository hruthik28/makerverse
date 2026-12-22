"""Receipt import must fail closed before writing any evidence."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location('prepare', Path(__file__).with_name('prepare_local_evidence.py'))
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class ReceiptTests(unittest.TestCase):
    def test_wrong_digest_and_run_are_rejected(self):
        with tempfile.TemporaryDirectory() as d:
            receipt = Path(d) / 'receipt.json'
            receipt.write_text('{"runId":"123"}', encoding='utf-8')
            out = Path(d) / 'new'
            with self.assertRaisesRegex(ValueError, 'digest mismatch'):
                MODULE.prepare(receipt, '0' * 64, 'invalid', out)
            import hashlib
            digest = hashlib.sha256(receipt.read_bytes()).hexdigest()
            with self.assertRaisesRegex(ValueError, 'URL mismatch'):
                MODULE.prepare(receipt, digest, 'invalid', out)
            self.assertFalse(out.exists())


if __name__ == '__main__':
    unittest.main()
