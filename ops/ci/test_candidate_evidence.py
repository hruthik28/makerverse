import unittest

from candidate_evidence import validate
from test_verify_wp14_candidate import CandidateVerificationTest  # Run with candidate evidence checks.


class CandidateEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.commit = "a" * 40
        self.image = "sha256:" + "b" * 64
        self.evidence = {"imageId": self.image, "status": "PASSED", "runtimeJarConsistency": "PASSED",
                         "sbomSha256": "c" * 64, "findings": []}

    def test_accepts_exact_successful_scan(self):
        validate(self.evidence, self.image, self.commit, self.commit)

    def test_rejects_mismatched_or_failed_evidence(self):
        for key, value in (("imageId", "sha256:" + "d" * 64), ("status", "FAILED"),
                           ("runtimeJarConsistency", "FAILED"), ("sbomSha256", ""),
                           ("findings", [{"id": "CVE-test"}])):
            with self.subTest(key=key), self.assertRaises(ValueError):
                validate(dict(self.evidence, **{key: value}), self.image, self.commit, self.commit)
        with self.assertRaises(ValueError):
            validate(self.evidence, self.image, self.commit, "d" * 40)


if __name__ == "__main__":
    unittest.main()
