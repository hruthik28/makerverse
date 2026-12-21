import hashlib
from pathlib import Path
import tempfile
import unittest

from visual_review_integrity import pinned_bytes, validate_history


class VisualIntegrityTests(unittest.TestCase):
    def test_only_exact_pinned_bytes_or_matching_crlf_representation(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'index.json'
            path.write_bytes(b'{"a": 1}\n')
            pin = hashlib.sha256(b'{"a": 1}\r\n').hexdigest()
            self.assertEqual(pinned_bytes(path, pin), b'{"a": 1}\r\n')
            path.write_bytes(b'{"a": 2}\n')
            with self.assertRaises(ValueError):
                pinned_bytes(path, pin)

    def test_workflow_history_does_not_claim_current_execution(self):
        original = {'items': [{'id': 'workflow-a', 'sha256': 'a' * 64},
                              {'id': 'image-a', 'sha256': 'b' * 64}]}
        history = {'items': [{'id': 'workflow-a', 'sha256': 'c' * 64, 'historicalSha256': 'a' * 64},
                             {'id': 'image-a', 'sha256': 'b' * 64}]}
        validate_history(original, history)
        history['items'][0]['historicalSha256'] = 'd' * 64
        with self.assertRaises(ValueError):
            validate_history(original, history)
        history['items'][0]['historicalSha256'] = 'a' * 64
        history['items'][1]['sha256'] = 'd' * 64
        with self.assertRaises(ValueError):
            validate_history(original, history)


if __name__ == '__main__':
    unittest.main()
