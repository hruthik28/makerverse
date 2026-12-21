import hashlib
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import build_visual_review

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


    def test_current_workflow_changes_do_not_rewrite_history(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            workflow = root / 'workflow.spec.ts'
            workflow.write_bytes(b'new source')
            original = {'status': 'NOT_ACCEPTED', 'items': [
                {'id': 'workflow-a', 'evidence': workflow.name, 'sha256': 'a' * 64,
                 'disposition': 'PENDING'}]}
            sealed = json.dumps(original).encode()
            with patch.object(build_visual_review, 'ROOT', root), \
                 patch.object(build_visual_review, 'pinned_bytes', side_effect=[sealed, b'previous']), \
                 patch.object(build_visual_review, 'source_identity', return_value='current-source'):
                current = build_visual_review.build()
            self.assertEqual(current['items'][0]['sha256'], hashlib.sha256(b'new source').hexdigest())
            self.assertEqual(current['items'][0]['historicalSha256'], 'a' * 64)
            self.assertEqual(current['items'][0]['disposition'], 'PENDING')
            self.assertEqual(json.loads(sealed), original)

    def test_missing_current_reference_fails(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            original = {'items': [{'id': 'workflow-a', 'evidence': 'missing.spec.ts', 'sha256': 'a' * 64}]}
            with patch.object(build_visual_review, 'ROOT', root), \
                 patch.object(build_visual_review, 'pinned_bytes', side_effect=[json.dumps(original).encode(), b'previous']):
                with self.assertRaises(FileNotFoundError):
                    build_visual_review.build()

    def test_missing_historical_image_fails(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            original = {'items': [{'id': 'image-a', 'evidence': 'missing.png', 'sha256': 'a' * 64}]}
            with patch.object(build_visual_review, 'ROOT', root), \
                 patch.object(build_visual_review, 'pinned_bytes', side_effect=[json.dumps(original).encode(), b'previous']):
                with self.assertRaises(FileNotFoundError):
                    build_visual_review.build()


if __name__ == '__main__':
    unittest.main()
