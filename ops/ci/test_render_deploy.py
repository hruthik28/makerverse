import importlib.util
from pathlib import Path
import unittest
from unittest.mock import patch, MagicMock
import json
import io
from contextlib import redirect_stdout

spec = importlib.util.spec_from_file_location("render_deploy", Path(__file__).with_name("render-deploy.py"))
deploy = importlib.util.module_from_spec(spec)
spec.loader.exec_module(deploy)


class RenderDeployTests(unittest.TestCase):
    def test_hook_is_bound_to_expected_service(self):
        hook = "https://api.render.com/deploy/srv-example?key=secret"
        self.assertEqual(deploy.validate_hook(hook, "srv-example").path, "/deploy/srv-example")
        for expected in ("", "srv-other", "../srv-example"):
            with self.assertRaises(ValueError):
                deploy.validate_hook(hook, expected)

    def test_service_must_be_image_backed_and_match_candidate(self):
        image = "ghcr.io/example/app@sha256:" + "a" * 64
        service = dict(id="srv-example", type="web_service", suspended="not_suspended",
                       autoDeployTrigger="off", imagePath="ghcr.io/example/app:main")
        deploy.validate_service(service, "srv-example", image)
        for changes in (dict(repo="https://github.com/example/app"), dict(imagePath=""),
                        dict(imagePath="ghcr.io/other/app:main"), dict(id="srv-other"),
                        dict(autoDeployTrigger="commit"), dict(suspended="suspended")):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                deploy.validate_service(dict(service, **changes), "srv-example", image)

    def test_main_checks_provider_before_requesting_deploy(self):
        image = "ghcr.io/example/app@sha256:" + "a" * 64
        env = dict(RENDER_DEPLOY_HOOK="https://api.render.com/deploy/srv-example?key=secret",
                   RENDER_SERVICE_ID="srv-example", RENDER_API_KEY="test-token",
                   CANDIDATE_IMAGE=image)
        service = dict(id="srv-example", type="web_service", suspended="not_suspended",
                       autoDeployTrigger="off", imagePath="ghcr.io/example/app:main")
        for eligible in (False, True):
            with self.subTest(eligible=eligible):
                response = MagicMock()
                response.__enter__.return_value = response
                response.status = 200
                response.read.return_value = json.dumps(service if eligible else dict(service, repo="git")).encode()
                opener = MagicMock()
                opener.open.return_value = response
                with patch.dict(deploy.os.environ, env, clear=True), patch.object(
                        deploy.urllib.request, "build_opener", return_value=opener), redirect_stdout(io.StringIO()):
                    if eligible:
                        deploy.main()
                    else:
                        with self.assertRaises(SystemExit):
                            deploy.main()
                self.assertEqual(opener.open.call_count, 2 if eligible else 1)
                request = opener.open.call_args_list[0].args[0]
                self.assertEqual(request.full_url, "https://api.render.com/v1/services/srv-example")
                self.assertEqual(request.get_header("Authorization"), "Bearer test-token")

    def test_missing_api_credential_never_calls_provider(self):
        with patch.dict(deploy.os.environ, {}, clear=True), patch.object(deploy.urllib.request, "build_opener") as opener:
            with self.assertRaises(ValueError):
                deploy.verify_service("srv-example", "ghcr.io/example/app@sha256:" + "a" * 64)
            opener.assert_not_called()

    def test_hook_rejects_overrides_and_untrusted_urls(self):
        for hook in (
            "https://api.render.com/deploy/srv-example?key=secret&imgURL=other",
            "https://api.render.com/deploy/srv-example?key=one&key=two",
            "https://api.render.com/deploy/srv-example?key=",
            "https://api.render.com.evil.test/deploy/srv-example?key=secret",
            "https://api.render.com/deploy/srv-example/extra?key=secret",
            "https://api.render.com/deploy/srv-example?key=secret#fragment",
        ):
            with self.subTest(hook=hook), self.assertRaises(ValueError):
                deploy.validate_hook(hook, "srv-example")


if __name__ == "__main__":
    unittest.main()
