import hashlib
import json
import unittest
import io
import zipfile
from unittest.mock import patch
from datetime import datetime, timezone

from forward_recovery import validate_receipt, published_artifact, PUBLICATION_SOURCES


class ForwardRecoveryTests(unittest.TestCase):
    def receipt(self):
        return dict(schemaVersion=1, mode="forward", recoveryMode="read-only",
                    candidate=dict(commit="a" * 40, digest="sha256:" + "1" * 64),
                    recovery=dict(commit="b" * 40, digest="sha256:" + "2" * 64),
                    snapshotSha256="3" * 64,
                    checks=dict.fromkeys(("isolatedRestore", "candidateCreateUpdateRestart",
                                         "recoveryReadExports", "dataIntegrity", "migrationCompatibility",
                                         "interruptedDeploymentRecovery", "cleanState", "populatedState",
                                         "businessWritesRejected", "backgroundJobsDisabled"), True))

    def verify(self, receipt, pin=None):
        raw = json.dumps(receipt, sort_keys=True).encode()
        return validate_receipt(raw, pin or hashlib.sha256(raw).hexdigest(),
                                "a" * 40, "sha256:" + "1" * 64, "b" * 40, "sha256:" + "2" * 64)

    def test_published_evidence_is_bound_to_archive_and_main(self):
        buffer = io.BytesIO()
        with zipfile.ZipFile(buffer, "w") as archive:
            archive.writestr("manifest.json", "{}")
            archive.writestr("image.json", "{}")
        data = buffer.getvalue()
        commit = "a" * 40
        run = dict(id=12, run_attempt=1, head_sha=commit, repository={"full_name": "hruthik28/makerverse"},
                   head_repository={"full_name": "hruthik28/makerverse"}, workflow_id=5,
                   status="completed", conclusion="success", run_started_at="2026-01-01T00:00:00Z",
                   updated_at="2026-01-01T00:01:00Z")
        item = dict(id=9, name="candidate-security-evidence", expired=False,
                    created_at="2026-01-01T00:00:30Z", workflow_run={"id": 12, "head_sha": commit},
                    digest="sha256:" + hashlib.sha256(data).hexdigest())
        class API:
            def get(self, path):
                if path.endswith("/attempts/1"):
                    return run
                if path == "/actions/runs/12":
                    return run
                if path.startswith("/actions/workflows/"):
                    return dict(id=5, path=".github/workflows/candidate.yml")
                if path.startswith("/contents/"):
                    name = path.removeprefix("/contents/").split("?")[0]
                    return dict(type="file", sha=PUBLICATION_SOURCES[name])
                if path.startswith("/compare/"):
                    return dict(merge_base_commit={"sha": commit}, status="ahead")
                if "/jobs?" in path:
                    return dict(total_count=1, jobs=[dict(name="publish", status="completed", conclusion="success", run_attempt=1,
                                started_at="2026-01-01T00:00:20Z", completed_at="2026-01-01T00:00:50Z",
                                steps=[dict(name="Verify protected environment", conclusion="success")])])
                if "/artifacts?" in path:
                    return dict(total_count=1, artifacts=[item])
                raise AssertionError(path)
            def archive(self, _):
                return data
        with patch("forward_recovery.validate") as scan:
            published_artifact(API(), "12", commit, "sha256:" + "1" * 64,
                               datetime(2026, 1, 2, tzinfo=timezone.utc))
            scan.assert_called_once()
        class ChangedWorkflow(API):
            def get(self, path):
                if path.startswith("/contents/"):
                    return dict(type="file", sha="0" * 40)
                return super().get(path)
        with self.assertRaises(ValueError):
            published_artifact(ChangedWorkflow(), "12", commit, "sha256:" + "1" * 64,
                               datetime(2026, 1, 2, tzinfo=timezone.utc))
        item["digest"] = "sha256:" + "0" * 64
        with self.assertRaises(ValueError):
            published_artifact(API(), "12", commit, "sha256:" + "1" * 64,
                               datetime(2026, 1, 2, tzinfo=timezone.utc))

    def test_valid_bound_receipt(self):
        self.assertEqual(self.verify(self.receipt())["mode"], "forward")

    def test_rejects_unpinned_or_incomplete_evidence(self):
        with self.assertRaises(ValueError):
            self.verify(self.receipt(), "0" * 64)
        for field in self.receipt()["checks"]:
            receipt = self.receipt()
            receipt["checks"][field] = False
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.verify(receipt)

    def test_rejects_identity_mismatch_and_historical_rollback(self):
        for change in (dict(mode="historical-rollback"), dict(recoveryMode="normal"), dict(snapshotSha256="unknown"),
                       dict(recovery=dict(commit="c" * 40, digest="sha256:" + "2" * 64))):
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.verify(dict(self.receipt(), **change))


if __name__ == "__main__":
    unittest.main()
