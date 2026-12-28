"""Receipt import must fail closed before writing any evidence."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location('prepare', Path(__file__).with_name('prepare_local_evidence.py'))
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class ReceiptTests(unittest.TestCase):
    def test_v3_includes_implemented_local_gates_only(self):
        gates = [dict(id='old', kind='local'),
                 dict(id='new', kind='local', implemented=True),
                 dict(id='pending', kind='local', implemented=False),
                 dict(id='focused', kind='local', implemented=True, offlineValidation=True),
                 dict(id='target', kind='target', implemented=True)]
        previous = dict(records=[dict(gate='old', status='PASS_LOCAL')])
        self.assertEqual([g['id'] for g in MODULE.eligible_local_gates(
            dict(schemaVersion=3, gates=gates), previous)], ['old', 'new'])
        self.assertEqual([g['id'] for g in MODULE.eligible_local_gates(
            dict(schemaVersion=2, gates=gates), previous)], ['old'])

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
