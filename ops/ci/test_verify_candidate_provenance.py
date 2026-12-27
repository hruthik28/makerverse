import subprocess
import unittest
from unittest.mock import patch

from verify_candidate_provenance import command, verify

REPO = 'owner/repository'
COMMIT = 'a' * 40
DIGEST = 'sha256:' + 'b' * 64


class CandidateProvenanceTest(unittest.TestCase):
    def test_pins_image_workflow_source_and_runner(self):
        args = command(REPO, COMMIT, DIGEST)
        self.assertIn('oci://ghcr.io/' + REPO + '@' + DIGEST, args)
        self.assertEqual(args[args.index('--signer-workflow') + 1],
                         REPO + '/.github/workflows/candidate.yml')
        self.assertEqual(args[args.index('--source-digest') + 1], COMMIT)
        self.assertEqual(args[args.index('--source-ref') + 1], 'refs/heads/main')
        self.assertIn('--deny-self-hosted-runners', args)

    @patch('verify_candidate_provenance.subprocess.run')
    def test_rejects_invalid_identity_before_invocation(self, run):
        for repo, commit, digest in [('owner/repo:tag', COMMIT, DIGEST),
                                     (REPO, 'main', DIGEST), (REPO, COMMIT, 'latest')]:
            with self.assertRaises(ValueError):
                verify(repo, commit, digest)
        run.assert_not_called()

    @patch('verify_candidate_provenance.subprocess.run', side_effect=subprocess.CalledProcessError(1, 'gh'))
    def test_verification_failure_blocks_deployment(self, run):
        with self.assertRaisesRegex(ValueError, 'provenance verification failed'):
            verify(REPO, COMMIT, DIGEST)
        self.assertTrue(run.call_args.kwargs['check'])


if __name__ == '__main__':
    unittest.main()
