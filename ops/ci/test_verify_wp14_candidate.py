import hashlib
import json
import unittest

from verify_wp14_candidate import validate, verify_release_authorization


class CandidateVerificationTest(unittest.TestCase):
    def setUp(self):
        self.commit = 'a' * 40
        self.digest = 'sha256:' + 'b' * 64
        self.repo = 'owner/repo'
        self.run = dict(head_sha=self.commit, head_branch='main', event='workflow_dispatch',
                        conclusion='success', path='.github/workflows/candidate.yml')
        self.jobs = dict(total_count=1, jobs=[dict(name='publish', conclusion='success')])
        self.manifest = dict(sourceCommit=self.commit, publishedImage=f'ghcr.io/{self.repo}@{self.digest}',
                             localImageId='sha256:' + 'c' * 64, sbomSha256='d' * 64,
                             scanEvidenceSha256='')
        self.scan = json.dumps(dict(imageId=self.manifest['localImageId'], status='PASSED',
                                    runtimeJarConsistency='PASSED', sbomSha256='d' * 64, findings=[])).encode()
        self.manifest['scanEvidenceSha256'] = hashlib.sha256(self.scan).hexdigest()

    def check(self):
        validate(self.run, self.jobs, self.manifest, self.scan, self.repo, self.commit, self.digest)

    def test_matching_candidate(self):
        self.check()

    def test_rejects_wrong_run(self):
        for key, value in [('head_sha', 'f' * 40), ('head_branch', 'other'), ('event', 'push'),
                           ('conclusion', 'failure'), ('path', '.github/workflows/ci.yml')]:
            with self.subTest(key=key):
                original = self.run[key]
                self.run[key] = value
                with self.assertRaises(ValueError):
                    self.check()
                self.run[key] = original

    def test_rejects_skipped_missing_or_incomplete_publish(self):
        for jobs in [dict(total_count=1, jobs=[dict(name='publish', conclusion='skipped')]),
                     dict(total_count=1, jobs=[]), dict(total_count=0, jobs=[]),
                     dict(total_count=2, jobs=self.jobs['jobs'] * 2)]:
            with self.subTest(jobs=jobs), self.assertRaises(ValueError):
                self.jobs = jobs
                self.check()

    def test_rejects_mismatched_or_incomplete_manifest(self):
        for key, value in [('sourceCommit', 'f' * 40), ('publishedImage', 'ghcr.io/other/repo@' + self.digest),
                           ('localImageId', ''), ('sbomSha256', ''), ('scanEvidenceSha256', '')]:
            with self.subTest(key=key):
                original = self.manifest[key]
                self.manifest[key] = value
                with self.assertRaises(ValueError):
                    self.check()
                self.manifest[key] = original

    def test_release_approval_remains_blocked(self):
        with self.assertRaisesRegex(ValueError, 'not configured'):
            verify_release_authorization('reference', self.commit, self.digest)

    def test_rejects_changed_or_failed_scan(self):
        self.scan += b' '
        with self.assertRaises(ValueError):
            self.check()
        self.scan = json.dumps(dict(imageId=self.manifest['localImageId'], status='FAILED')).encode()
        self.manifest['scanEvidenceSha256'] = hashlib.sha256(self.scan).hexdigest()
        with self.assertRaises(ValueError):
            self.check()


if __name__ == '__main__':
    unittest.main()
