import importlib.util
import io
import os
from contextlib import redirect_stdout
from pathlib import Path
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("render_deploy", Path(__file__).with_name("render-deploy.py"))
deploy = importlib.util.module_from_spec(spec)
spec.loader.exec_module(deploy)


class RenderDeployTests(unittest.TestCase):
    def setUp(self):
        self.digest = "sha256:" + "a" * 64
        self.image = "ghcr.io/example/app@" + self.digest
        self.env = dict(RENDER_SERVICE_ID="srv-example", MAKERVERSE_RELEASE_SERVICE_ID="srv-example",
                        MAKERVERSE_RENDER_OWNER_ID="own-example", RENDER_API_KEY="test-token",
                        CANDIDATE_COMMIT="b" * 40, CANDIDATE_DIGEST=self.digest,
                        CANDIDATE_IMAGE=self.image, REPOSITORY="example/app", EVIDENCE_REFERENCE="test",
                        MAKERVERSE_RENDER_PREVIOUS_DEPLOY_ID="dep-example",
                        MAKERVERSE_RENDER_PREVIOUS_COMMIT="c" * 40)
        self.service = dict(id="srv-example", ownerId="own-example", type="web_service",
                            suspended="not_suspended", autoDeployTrigger="off", imagePath=self.image)
        self.live = [{"deploy": dict(id="dep-example", status="live", commit=dict(id="c" * 40))}]

    def test_requests_exact_digest_after_authorization_and_live_identity_checks(self):
        with patch.dict(os.environ, self.env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization") as authorize, patch.object(
                deploy, "request", side_effect=[self.service, self.live, {"id": "dep-new"}]) as request, redirect_stdout(io.StringIO()):
            deploy.main()
        authorize.assert_called_once_with("test", "b" * 40, self.digest)
        self.assertEqual(request.call_args_list[-1].args,
                         ("test-token", "services/srv-example/deploys", "POST", {"imageUrl": self.image}))

    def test_rejects_missing_or_mismatched_configuration_before_network(self):
        for change in (dict(RENDER_API_KEY=""), dict(MAKERVERSE_RELEASE_SERVICE_ID="srv-other"),
                       dict(CANDIDATE_IMAGE="ghcr.io/example/app:latest"),
                       dict(CANDIDATE_DIGEST="sha256:bad"), dict(CANDIDATE_COMMIT="bad")):
            with self.subTest(change=change), patch.dict(os.environ, dict(self.env, **change), clear=True), patch.object(
                    deploy, "request") as request:
                with self.assertRaises(SystemExit):
                    deploy.main()
                request.assert_not_called()

    def test_invalid_authorization_never_calls_provider(self):
        with patch.dict(os.environ, self.env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization", side_effect=ValueError), patch.object(
                deploy, "request") as request:
            with self.assertRaises(SystemExit):
                deploy.main()
            request.assert_not_called()

    def test_rejects_changed_service_or_live_deployment(self):
        for change in (dict(id="srv-other"), dict(ownerId="own-other"), dict(repo="git"),
                       dict(imagePath="ghcr.io/other/app:main"), dict(autoDeployTrigger="commit"),
                       dict(suspended="suspended")):
            with self.subTest(change=change), patch.dict(os.environ, self.env, clear=True), patch(
                    "verify_wp14_candidate.verify_release_authorization"), patch.object(
                    deploy, "request", return_value=dict(self.service, **change)) as request:
                with self.assertRaises(SystemExit):
                    deploy.main()
                self.assertEqual(request.call_count, 1)
        with patch.dict(os.environ, self.env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization"), patch.object(
                deploy, "request", side_effect=[self.service, []]) as request:
            with self.assertRaises(SystemExit):
                deploy.main()
            self.assertEqual(request.call_count, 2)

    def test_ambiguous_post_is_not_retried(self):
        with patch.dict(os.environ, self.env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization"), patch.object(
                deploy, "request", side_effect=[self.service, self.live, TimeoutError()]) as request:
            with self.assertRaisesRegex(SystemExit, "outcome unknown"):
                deploy.main()
            self.assertEqual(request.call_count, 3)


if __name__ == "__main__":
    unittest.main()
